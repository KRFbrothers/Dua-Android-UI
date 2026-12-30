package ai.duagenai.design.core.data

import ai.duagenai.design.core.model.AnsweredBy
import ai.duagenai.design.core.model.SavedMessage
import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/* ============================================================================
 *  ChatTranscriptStore — where a thread's messages LIVE.
 *
 *  WHY THIS FILE EXISTS (audit blocker: "chat transcript in rememberSaveable")
 *  ------------------------------------------------------------------------
 *  `ChatScreen` used to hold the whole message list in `rememberSaveable`. That
 *  puts EVERY message of EVERY visited thread into the Activity's saved-instance
 *  Bundle. A Bundle is a Binder transaction with a ~1 MB budget: a long
 *  conversation — or simply a few threads' worth — overflows it and the process
 *  dies with `TransactionTooLargeException` while backgrounding, which the user
 *  sees as "the app crashes when I switch away".
 *
 *  A transcript is APPLICATION STATE, not UI state. It belongs in something that
 *  is RETAINED across a configuration change and is never serialised into the
 *  Bundle. A [ViewModel] is exactly that: it survives rotation and theme
 *  changes, it is cleared when the host really goes away, and nothing in it is
 *  written to the Bundle.
 *
 *  WHAT STAYS IN rememberSaveable
 *  ------------------------------
 *  Only the DRAFT — one short string per thread. That is the state a user would
 *  actually be upset to lose on rotation, and it is small enough that the Bundle
 *  budget is a non-issue. The typing indicator is transient, so it is plain
 *  `remember`: it must not come back after a rotation, because the coroutine
 *  that would clear it died with the old composition.
 *
 *  THREAD SAFETY
 *  -------------
 *  Every mutation goes through a `MutableStateFlow` update, so two threads
 *  (Agent's and a chat's) appending at once cannot lose a message.
 * ==========================================================================*/

/** Maximum number of chat threads whose text drafts are persisted in SharedPreferences. */
internal const val MAX_PERSISTED_DRAFT_THREADS = 50

/** Maximum character length of a single text draft persisted in SharedPreferences. */
internal const val MAX_PERSISTED_DRAFT_LENGTH = 8_000

/**
 * Unsent composer state for a single chat thread.
 *
 * [text] is persisted in app-private SharedPreferences (bounded and trimmed of blanks)
 * so drafts survive process death. [contextChips] and [pendingAttachments] (including
 * binary [ChatFilePayload] bytes) stay in memory only inside [ChatTranscriptStore] so
 * they survive back navigation and thread switches without serializing files to disk.
 */
data class ChatDraft(
    val text: String = "",
    val contextChips: List<String> = emptyList(),
    val pendingAttachments: Map<String, ChatAttachment> = emptyMap(),
) {
    val isEmpty: Boolean
        get() = text.isEmpty() && contextChips.isEmpty() && pendingAttachments.isEmpty()
}

/** One persisted text draft entry with its last-updated timestamp for LRU eviction. */
data class PersistedChatDraft(
    val text: String,
    val updatedAt: Long,
)

/** Storage delegate for per-thread text drafts. Defaults to in-memory for tests and previews. */
interface ChatDraftPersistence {
    fun readAll(): Map<String, PersistedChatDraft>

    fun writeAll(drafts: Map<String, PersistedChatDraft>)
}

/** In-memory no-op-to-disk delegate used when no Android [Context] is attached. */
class InMemoryChatDraftPersistence(
    initial: Map<String, PersistedChatDraft> = emptyMap(),
) : ChatDraftPersistence {
    private val lock = Any()
    private var stored: Map<String, PersistedChatDraft> = initial.toMap()

    override fun readAll(): Map<String, PersistedChatDraft> = synchronized(lock) { stored }

    override fun writeAll(drafts: Map<String, PersistedChatDraft>) {
        synchronized(lock) { stored = drafts.toMap() }
    }
}

/**
 * Private [SharedPreferences]-backed JSON persistence for unsent text drafts.
 *
 * Stores only text and timestamps (`org.json.JSONObject`), never binary attachment bytes
 * or authentication tokens. Corrupt or truncated JSON recovers cleanly to an empty map.
 */
class SharedPreferencesChatDraftPersistence(
    context: Context,
    private val prefsName: String = PREFS_FILE_NAME,
) : ChatDraftPersistence {
    private val appContext: Context = context.applicationContext ?: context

    private fun prefs(): SharedPreferences = appContext.getSharedPreferences(prefsName, Context.MODE_PRIVATE)

    override fun readAll(): Map<String, PersistedChatDraft> {
        val raw = runCatching { prefs().getString(KEY_DRAFTS_JSON, null) }.getOrNull()
        if (raw.isNullOrBlank()) return emptyMap()
        return parsePersistedDraftsJson(raw)
    }

    // commit = true on Dispatchers.IO guarantees durability before process death.
    override fun writeAll(drafts: Map<String, PersistedChatDraft>) {
        prefs().edit(commit = true) {
            if (drafts.isEmpty()) {
                remove(KEY_DRAFTS_JSON)
            } else {
                putString(KEY_DRAFTS_JSON, encodePersistedDraftsJson(drafts))
            }
        }
    }

    companion object {
        const val PREFS_FILE_NAME = "dua_chat_drafts"
        const val KEY_DRAFTS_JSON = "drafts_json"
    }
}

internal fun encodePersistedDraftsJson(drafts: Map<String, PersistedChatDraft>): String {
    val root = JSONObject()
    for ((chatId, entry) in drafts) {
        if (chatId.isBlank() || entry.text.isBlank()) continue
        root.put(
            chatId,
            JSONObject()
                .put("text", entry.text.take(MAX_PERSISTED_DRAFT_LENGTH))
                .put("updatedAt", entry.updatedAt),
        )
    }
    return root.toString()
}

internal fun parsePersistedDraftsJson(raw: String): Map<String, PersistedChatDraft> =
    runCatching {
        val root = JSONObject(raw)
        val result = LinkedHashMap<String, PersistedChatDraft>()
        val keys = root.keys()
        var fallbackOrder = 0L
        while (keys.hasNext()) {
            val chatId = keys.next()
            if (chatId.isBlank()) continue
            when (val value = root.opt(chatId)) {
                is JSONObject -> {
                    val text = value.optString("text", "")
                    if (text.isNotBlank()) {
                        val updatedAt = value.optLong("updatedAt", ++fallbackOrder)
                        result[chatId] =
                            PersistedChatDraft(
                                text = text.take(MAX_PERSISTED_DRAFT_LENGTH),
                                updatedAt = updatedAt,
                            )
                    }
                }

                is String -> {
                    if (value.isNotBlank()) {
                        result[chatId] =
                            PersistedChatDraft(
                                text = value.take(MAX_PERSISTED_DRAFT_LENGTH),
                                updatedAt = ++fallbackOrder,
                            )
                    }
                }
            }
        }
        enforcePersistedDraftBounds(result)
    }.getOrElse { emptyMap() }

internal fun enforcePersistedDraftBounds(
    drafts: Map<String, PersistedChatDraft>,
    maxThreads: Int = MAX_PERSISTED_DRAFT_THREADS,
    maxLength: Int = MAX_PERSISTED_DRAFT_LENGTH,
): Map<String, PersistedChatDraft> {
    if (drafts.isEmpty() || maxThreads <= 0 || maxLength <= 0) return emptyMap()
    val filtered =
        drafts.entries
            .filter { (chatId, entry) -> chatId.isNotBlank() && entry.text.isNotBlank() }
            .sortedByDescending { it.value.updatedAt }
            .take(maxThreads)
    val bounded = LinkedHashMap<String, PersistedChatDraft>(filtered.size)
    for ((chatId, entry) in filtered) {
        bounded[chatId] =
            if (entry.text.length > maxLength) {
                entry.copy(text = entry.text.take(maxLength))
            } else {
                entry
            }
    }
    return bounded
}

/**
 * The message store for every open thread, keyed by chat id.
 *
 * Created once by the nav host (`viewModel()`) and passed down, so all threads
 * share one retained instance — the same shape as the repositories.
 */
class ChatTranscriptStore(
    private val draftPersistence: ChatDraftPersistence = InMemoryChatDraftPersistence(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
    private val _threads = MutableStateFlow<Map<String, List<SavedMessage>>>(emptyMap())

    /** Every thread's transcript. Read by the screen; written only here. */
    val threads: StateFlow<Map<String, List<SavedMessage>>> = _threads.asStateFlow()

    private val draftLock = Any()
    private val _drafts = MutableStateFlow<Map<String, ChatDraft>>(emptyMap())

    /** Per-chatId unsent composer drafts (text, context chips, and in-memory attachments). */
    val drafts: StateFlow<Map<String, ChatDraft>> = _drafts.asStateFlow()

    private val _draftClearEvents = MutableSharedFlow<String?>(extraBufferCapacity = 16)

    /** Emits a `chatId` when that thread's draft is explicitly cleared, or `null` when all drafts are cleared. */
    val draftClearEvents: SharedFlow<String?> = _draftClearEvents.asSharedFlow()

    private val _threadClearEvents = MutableSharedFlow<String>(extraBufferCapacity = 64)

    /** Emits a `chatId` when that thread was cleared or its chat deleted. */
    val threadClearEvents: SharedFlow<String> = _threadClearEvents.asSharedFlow()

    private val _removedMessages = MutableSharedFlow<Pair<String, SavedMessage>>(extraBufferCapacity = 64)

    /** Emits a `chatId` and the message that was taken out of its thread. */
    val removedMessages: SharedFlow<Pair<String, SavedMessage>> = _removedMessages.asSharedFlow()

    private val _forwardedTexts = MutableSharedFlow<Pair<String, String>>(extraBufferCapacity = 64)

    /** Emits a conversation's id and the text that was just forwarded into it. */
    val forwardedTexts: SharedFlow<Pair<String, String>> = _forwardedTexts.asSharedFlow()

    /** Says that [text] was forwarded into [conversationId]. */
    fun noteForwarded(
        conversationId: String,
        text: String,
    ) {
        _forwardedTexts.tryEmit(conversationId to text)
    }

    private val persistedTimestamps = HashMap<String, Long>()
    private val modifiedDraftChatIds = HashSet<String>()
    private val lastTimestamp = AtomicLong(0L)
    private var clearAllGeneration: Long = 0L

    private val persistenceScope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val persistMutex = Mutex()
    private val persistPending = AtomicBoolean(false)

    @Volatile
    private var activePersistJob: Job? = null
    private val draftsLoadedDeferred = CompletableDeferred<Unit>()

    /** True once the initial persisted drafts have been read from [draftPersistence]. */
    val isDraftsLoaded: Boolean
        get() = draftsLoadedDeferred.isCompleted

    init {
        persistenceScope.launch {
            val loaded = runCatching { draftPersistence.readAll() }.getOrElse { emptyMap() }
            if (loaded.isNotEmpty()) {
                synchronized(draftLock) {
                    if (clearAllGeneration == 0L) {
                        val next = _drafts.value.toMutableMap()
                        var changed = false
                        for ((chatId, persisted) in loaded) {
                            if (chatId in modifiedDraftChatIds) continue
                            if (persisted.text.isBlank()) continue
                            val existing = next[chatId]
                            if (existing == null || existing.text.isEmpty()) {
                                next[chatId] = (existing ?: ChatDraft()).copy(text = persisted.text)
                                persistedTimestamps[chatId] = persisted.updatedAt
                                advanceTimestampAtLeast(persisted.updatedAt)
                                changed = true
                            }
                        }
                        if (changed) {
                            _drafts.value = next
                        }
                    }
                }
            }
            draftsLoadedDeferred.complete(Unit)
        }
    }

    /** Suspends until the initial disk load of persisted text drafts finishes. */
    suspend fun awaitDraftsLoaded() {
        draftsLoadedDeferred.await()
    }

    /** Current cached draft for [chatId], or an empty [ChatDraft]. */
    fun draftFor(chatId: String): ChatDraft = _drafts.value[chatId] ?: ChatDraft()

    /** Updates the unsent composer [text] for [chatId] in memory and schedules IO persistence. */
    fun setDraftText(
        chatId: String,
        text: String,
    ) {
        if (chatId.isBlank()) return
        val normalized = if (text.isBlank()) "" else text
        val shouldPersist =
            synchronized(draftLock) {
                modifiedDraftChatIds += chatId
                val currentMap = _drafts.value
                val existing = currentMap[chatId] ?: ChatDraft()
                if (existing.text == normalized) return@synchronized false
                val updated = existing.copy(text = normalized)
                val next = currentMap.toMutableMap()
                if (updated.isEmpty) {
                    next.remove(chatId)
                } else {
                    next[chatId] = updated
                }
                if (normalized.isEmpty()) {
                    persistedTimestamps.remove(chatId)
                } else {
                    persistedTimestamps[chatId] = nextTimestamp()
                }
                _drafts.value = next
                true
            }
        if (shouldPersist) {
            scheduleDraftPersist()
        }
    }

    /** Updates in-memory [contextChips] and [pendingAttachments] for [chatId]. Never written to disk. */
    fun setDraftAttachments(
        chatId: String,
        contextChips: List<String>,
        pendingAttachments: Map<String, ChatAttachment>,
    ) {
        if (chatId.isBlank()) return
        synchronized(draftLock) {
            val currentMap = _drafts.value
            val existing = currentMap[chatId] ?: ChatDraft()
            val chipsCopy = contextChips.toList()
            val attachmentsCopy = LinkedHashMap(pendingAttachments)
            if (existing.contextChips == chipsCopy && existing.pendingAttachments == attachmentsCopy) return
            val updated =
                existing.copy(
                    contextChips = chipsCopy,
                    pendingAttachments = attachmentsCopy,
                )
            val next = currentMap.toMutableMap()
            if (updated.isEmpty) {
                next.remove(chatId)
            } else {
                next[chatId] = updated
            }
            _drafts.value = next
        }
    }

    /** Clears the unsent text draft, context chips, and pending attachments for [chatId]. */
    fun clearDraft(chatId: String) {
        if (chatId.isBlank()) return
        val shouldPersist =
            synchronized(draftLock) {
                modifiedDraftChatIds += chatId
                val hadPersisted = persistedTimestamps.remove(chatId) != null
                val currentMap = _drafts.value
                val existing = currentMap[chatId]
                val hadText = existing != null && existing.text.isNotEmpty()
                if (existing != null) {
                    _drafts.value = currentMap - chatId
                }
                hadPersisted || hadText
            }
        _draftClearEvents.tryEmit(chatId)
        if (shouldPersist) {
            scheduleDraftPersist()
        }
    }

    /** Clears all cached and persisted drafts (called on sign-out, account deletion, or account switch). */
    fun clearAllDrafts() {
        synchronized(draftLock) {
            clearAllGeneration++
            modifiedDraftChatIds.clear()
            persistedTimestamps.clear()
            _drafts.value = emptyMap()
        }
        _draftClearEvents.tryEmit(null)
        scheduleDraftPersist()
    }

    /** Test helper: waits until initial load and any queued draft persistence writes finish. */
    internal suspend fun flushDraftPersistenceForTest() {
        draftsLoadedDeferred.await()
        while (true) {
            val job = activePersistJob
            if (job != null) {
                job.join()
            }
            if (!persistPending.get() && (activePersistJob == null || activePersistJob?.isActive != true)) {
                return
            }
        }
    }

    private fun nextTimestamp(): Long {
        val now = System.currentTimeMillis()
        return lastTimestamp.updateAndGet { prev -> if (now > prev) now else prev + 1L }
    }

    private fun advanceTimestampAtLeast(value: Long) {
        lastTimestamp.updateAndGet { prev -> if (value > prev) value else prev }
    }

    private fun buildPersistedSnapshot(): Map<String, PersistedChatDraft> =
        synchronized(draftLock) {
            val raw = LinkedHashMap<String, PersistedChatDraft>()
            for ((chatId, draft) in _drafts.value) {
                if (draft.text.isBlank()) continue
                val ts = persistedTimestamps[chatId] ?: nextTimestamp().also { persistedTimestamps[chatId] = it }
                raw[chatId] = PersistedChatDraft(text = draft.text, updatedAt = ts)
            }
            enforcePersistedDraftBounds(raw)
        }

    private fun scheduleDraftPersist() {
        persistPending.set(true)
        val existing = activePersistJob
        if (existing != null && existing.isActive) return
        activePersistJob =
            persistenceScope.launch {
                persistMutex.withLock {
                    draftsLoadedDeferred.await()
                    while (persistPending.getAndSet(false)) {
                        val snapshot = buildPersistedSnapshot()
                        runCatching { draftPersistence.writeAll(snapshot) }
                    }
                }
            }
    }

    override fun onCleared() {
        persistenceScope.cancel()
    }

    companion object {
        /**
         * Builds a [ViewModelProvider.Factory] backed by [SharedPreferencesChatDraftPersistence],
         * falling back to [InMemoryChatDraftPersistence] when [context] cannot provide app prefs
         * (such as Compose previews).
         */
        fun factory(context: Context): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    val appContext = context.applicationContext
                    val persistence: ChatDraftPersistence =
                        if (appContext != null) {
                            runCatching { SharedPreferencesChatDraftPersistence(appContext) }
                                .getOrElse { InMemoryChatDraftPersistence() }
                        } else {
                            InMemoryChatDraftPersistence()
                        }
                    ChatTranscriptStore(draftPersistence = persistence)
                }
            }
    }

    private val planTaskIdsFlow = MutableStateFlow<Map<String, List<String>>>(emptyMap())

    /** Task ids this chat planned, so a reopened thread can load those tasks again. */
    fun planTaskIds(chatId: String): List<String> = planTaskIdsFlow.value[chatId].orEmpty()

    /** Remembers [taskId] for [chatId]. A repeat id is ignored. */
    fun rememberPlanTask(
        chatId: String,
        taskId: String,
    ) {
        if (chatId.isBlank() || taskId.isBlank()) return
        while (true) {
            val current = planTaskIdsFlow.value
            val existing = current[chatId].orEmpty()
            if (taskId in existing) return
            val next = current + (chatId to (existing + taskId))
            if (planTaskIdsFlow.compareAndSet(current, next)) return
        }
    }

    private val _failedChats = MutableStateFlow<Set<String>>(emptySet())

    /** Chats whose last send failed, by chat id and server conversation id. In memory only. */
    val failedChats: StateFlow<Set<String>> = _failedChats.asStateFlow()

    fun setFailed(
        chatId: String,
        failed: Boolean,
    ) {
        val ids = setOfNotNull(chatId, serverConversationId(chatId))
        _failedChats.value = if (failed) _failedChats.value + ids else _failedChats.value - ids
    }

    private val hiddenServerIds = MutableStateFlow<Set<String>>(emptySet())

    /** Server rows a regenerated reply replaced. The server keeps them, so a refresh must not add them back. */
    fun hideServerRows(ids: Collection<String>) {
        hiddenServerIds.update { it + ids }
    }

    /**
     * Seeds [chatId] with [seed] if it has no transcript yet.
     *
     * Called from a `LaunchedEffect`, so the screen can render the seed on its
     * very first frame (a pure read) and only then commit it — mutating state
     * during composition is not allowed.
     */
    fun ensure(
        chatId: String,
        seed: List<SavedMessage>,
    ) {
        _threads.update { current ->
            if (current.containsKey(chatId)) current else current + (chatId to seed)
        }
    }

    /**
     * Sets [chatId] to [messages] only while its transcript is missing or
     * still empty.
     *
     * Used for history fetched from the server: [ensure] cannot do this,
     * because the screen has already seeded the thread (often with an empty
     * list) by the time the fetch returns. A thread that already holds
     * messages — the user sent one while the fetch was running — is left
     * alone rather than overwritten.
     */
    fun replaceIfEmpty(
        chatId: String,
        messages: List<SavedMessage>,
    ) {
        _threads.update { current ->
            if (current[chatId].isNullOrEmpty()) current + (chatId to messages) else current
        }
    }

    private data class MessageMatchKey(
        val who: String,
        val trimmedText: String,
    )

    private data class BackfillResult(
        val messages: List<SavedMessage>,
        val mutableMessages: ArrayList<SavedMessage>?,
        val changed: Boolean,
        val seenIds: MutableSet<String>,
    )

    private fun backfillServerIds(
        existing: List<SavedMessage>,
        fetched: List<SavedMessage>,
        hidden: Set<String>,
    ): BackfillResult {
        val savedIds = HashSet<String>(existing.size)
        var hasUnlinked = false
        for (row in existing) {
            val id = row.serverId
            if (!id.isNullOrBlank()) {
                savedIds.add(id)
            } else {
                hasUnlinked = true
            }
        }
        if (!hasUnlinked) {
            return BackfillResult(
                messages = existing,
                mutableMessages = null,
                changed = false,
                seenIds = savedIds,
            )
        }
        val indexByKey = HashMap<MessageMatchKey, ArrayDeque<Int>>()
        var newestTrimmedText: String? = null
        for (remoteIdx in fetched.indices) {
            val remote = fetched[remoteIdx]
            val remoteId = remote.serverId
            if (remoteId.isNullOrBlank() || remoteId in savedIds || remoteId in hidden) continue
            val trimmed = remote.text.trim()
            if (remoteIdx == fetched.lastIndex) {
                newestTrimmedText = trimmed
            }
            val key = MessageMatchKey(remote.who, trimmed)
            indexByKey.getOrPut(key) { ArrayDeque() }.addLast(remoteIdx)
        }
        var merged: ArrayList<SavedMessage>? = null
        var lastUnlinkedTrimmed: String? = null
        var lastFetchedUsed = false
        for (i in existing.indices) {
            val local = existing[i]
            if (!local.serverId.isNullOrBlank()) continue
            val localTrimmed = local.text.trim()
            if (i == existing.lastIndex) {
                lastUnlinkedTrimmed = localTrimmed
            }
            val queue = indexByKey[MessageMatchKey(local.who, localTrimmed)]
            val matchIndex = queue?.removeFirstOrNull()
            if (matchIndex != null) {
                val matchedId = fetched[matchIndex].serverId!!
                if (matchIndex == fetched.lastIndex) {
                    lastFetchedUsed = true
                }
                if (merged == null) {
                    merged = ArrayList(existing)
                }
                merged[i] = local.copy(serverId = matchedId)
                savedIds.add(matchedId)
            }
        }
        val currentList = merged ?: existing
        val last = currentList.last()
        val newest = fetched.last()
        val newestId = newest.serverId
        if (last.serverId.isNullOrBlank() &&
            last.who == SavedMessage.AGENT &&
            last.text.isNotBlank() &&
            newest.who == SavedMessage.AGENT &&
            !newestId.isNullOrBlank() &&
            newestId !in savedIds &&
            newestId !in hidden &&
            !lastFetchedUsed &&
            newestTrimmedText != null &&
            lastUnlinkedTrimmed != null &&
            newestTrimmedText.startsWith(lastUnlinkedTrimmed)
        ) {
            if (merged == null) {
                merged = ArrayList(existing)
            }
            merged[merged.lastIndex] = last.copy(text = newest.text, serverId = newestId)
            savedIds.add(newestId)
        }
        return BackfillResult(
            messages = merged ?: existing,
            mutableMessages = merged,
            changed = merged != null,
            seenIds = savedIds,
        )
    }

    /**
     * Backfills missing [SavedMessage.serverId] values in [chatId] from a fresh server fetch
     * without overwriting streamed `thinking` text or disrupting in-memory messages. A last reply
     * that was cut off part-way (the chat was left while it streamed) gets the server's full text.
     */
    fun mergeServerMessageIds(
        chatId: String,
        fetched: List<SavedMessage>,
    ) {
        if (fetched.isEmpty()) return
        _threads.update { current ->
            val existing = current[chatId] ?: return@update current
            if (existing.isEmpty()) return@update current + (chatId to fetched)
            val backfill = backfillServerIds(existing, fetched, hiddenServerIds.value)
            if (backfill.changed) current + (chatId to backfill.messages) else current
        }
    }

    /**
     * Adds the server messages that came after [chatId]'s last message, such as a reply that
     * finished once the chat was left. A thread whose last message is not on the server is left
     * alone, because there is no way to tell which server messages come after it.
     */
    fun addMissedMessages(
        chatId: String,
        fetched: List<SavedMessage>,
    ) {
        if (fetched.isEmpty()) return
        _threads.update { current ->
            val existing = current[chatId] ?: return@update current
            if (existing.isEmpty()) return@update current + (chatId to fetched)
            val hidden = hiddenServerIds.value
            val backfill = backfillServerIds(existing, fetched, hidden)
            val lastId = backfill.messages.lastOrNull()?.serverId
            val lastIndex = if (lastId.isNullOrBlank()) -1 else fetched.indexOfFirst { it.serverId == lastId }
            if (lastIndex < 0) {
                return@update if (backfill.changed) current + (chatId to backfill.messages) else current
            }
            var combined: ArrayList<SavedMessage>? = backfill.mutableMessages
            var appended = false
            for (i in (lastIndex + 1) until fetched.size) {
                val msg = fetched[i]
                val id = msg.serverId
                if (!id.isNullOrBlank() && id !in backfill.seenIds && id !in hidden) {
                    if (combined == null) {
                        combined =
                            ArrayList<SavedMessage>(existing.size + (fetched.size - i)).apply {
                                addAll(existing)
                            }
                    }
                    combined.add(msg)
                    appended = true
                }
            }
            if (backfill.changed || appended) current + (chatId to (combined ?: backfill.messages)) else current
        }
    }

    /** Syncs fresh server messages from Supabase Realtime into [chatId], appending new server rows. */
    fun mergeRealtimeMessages(
        chatId: String,
        fetched: List<SavedMessage>,
    ) {
        if (fetched.isEmpty()) return
        _threads.update { current ->
            val existing = current[chatId]
            if (existing.isNullOrEmpty()) return@update current + (chatId to fetched)
            val hidden = hiddenServerIds.value
            val backfill = backfillServerIds(existing, fetched, hidden)
            var combined: ArrayList<SavedMessage>? = backfill.mutableMessages
            var appended = false
            for (i in fetched.indices) {
                val msg = fetched[i]
                val id = msg.serverId
                if (!id.isNullOrBlank() && id !in backfill.seenIds && id !in hidden) {
                    if (combined == null) {
                        combined =
                            ArrayList<SavedMessage>(existing.size + (fetched.size - i)).apply {
                                addAll(existing)
                            }
                    }
                    combined.add(msg)
                    appended = true
                }
            }
            if (backfill.changed || appended) current + (chatId to (combined ?: backfill.messages)) else current
        }
    }

    /** Appends one message to [chatId]. */
    fun append(
        chatId: String,
        message: SavedMessage,
    ) {
        _threads.update { current ->
            val existing = current[chatId].orEmpty()
            current + (chatId to (existing + message))
        }
    }

    /** Removes a message from [chatId], matching [target.serverId] or object equality. */
    fun removeMessage(
        chatId: String,
        target: SavedMessage,
    ) {
        _threads.update { current ->
            val existing = current[chatId] ?: return@update current
            val updated =
                existing.filterNot { row ->
                    if (!target.serverId.isNullOrBlank()) {
                        row.serverId == target.serverId
                    } else {
                        row == target
                    }
                }
            if (updated.size == existing.size) current else current + (chatId to updated)
        }
        _removedMessages.tryEmit(chatId to target)
    }

    /** Marks one server message [messageId] in [chatId] as pinned/unpinned. */
    fun setMessagePinned(
        chatId: String,
        messageId: String,
        pinned: Boolean,
    ) {
        if (messageId.isBlank()) return
        _threads.update { current ->
            val existing = current[chatId] ?: return@update current
            var updated: ArrayList<SavedMessage>? = null
            for (i in existing.indices) {
                val row = existing[i]
                if (row.serverId == messageId && row.pinned != pinned) {
                    if (updated == null) {
                        updated = ArrayList(existing)
                    }
                    updated[i] = row.copy(pinned = pinned)
                }
            }
            if (updated != null) current + (chatId to updated) else current
        }
    }

    /**
     * Reconciles pin flags for synced server messages in [chatId] in a single atomic pass.
     *
     * When [syncedIds] is provided, only rows whose non-blank [SavedMessage.serverId] is in
     * [syncedIds] are updated. When [syncedIds] is null, every row with a non-blank
     * [SavedMessage.serverId] is reconciled against [pinnedIds].
     */
    fun syncPinnedMessages(
        chatId: String,
        pinnedIds: Set<String>,
        syncedIds: Set<String>? = null,
    ) {
        if (syncedIds != null && syncedIds.isEmpty()) return
        _threads.update { current ->
            val existing = current[chatId] ?: return@update current
            var updated: ArrayList<SavedMessage>? = null
            for (i in existing.indices) {
                val row = existing[i]
                val id = row.serverId
                if (id.isNullOrBlank()) continue
                if (syncedIds != null && id !in syncedIds) continue
                val shouldPin = id in pinnedIds
                if (row.pinned != shouldPin) {
                    if (updated == null) {
                        updated = ArrayList(existing)
                    }
                    updated[i] = row.copy(pinned = shouldPin)
                }
            }
            if (updated != null) current + (chatId to updated) else current
        }
    }

    /**
     * Appends a chunk to the active streaming agent message for [agentId], or starts a new
     * message if the last message in the thread is from another role or a different agent.
     */
    fun appendOrUpdateStreaming(
        chatId: String,
        agentId: String?,
        agentName: String?,
        delta: String,
        time: String,
        thinking: String = "",
    ) = appendOrUpdateStreaming(
        chatId = chatId,
        agentId = agentId,
        agentName = agentName,
        delta = delta,
        timeProvider = { time },
        thinking = thinking,
    )

    /**
     * Appends a chunk to the active streaming agent message for [agentId], computing [timeProvider]
     * only when a new message bubble is created.
     */
    fun appendOrUpdateStreaming(
        chatId: String,
        agentId: String?,
        agentName: String?,
        delta: String,
        timeProvider: () -> String,
        thinking: String = "",
    ) {
        _threads.update { current ->
            val existing = current[chatId].orEmpty()
            val last = existing.lastOrNull()
            if (last != null && last.who == SavedMessage.AGENT && last.agentId == agentId) {
                if (delta.isEmpty()) return@update current
                val updatedLast = last.copy(text = last.text + delta)
                current + (chatId to existing.replaceLast(updatedLast))
            } else {
                val newMsg =
                    SavedMessage(
                        who = SavedMessage.AGENT,
                        text = delta,
                        time = timeProvider(),
                        agentId = agentId,
                        agentName = agentName,
                        thinking = thinking,
                        sentAtMs = System.currentTimeMillis(),
                    )
                current + (chatId to existing.appendOne(newMsg))
            }
        }
    }

    /**
     * Adds a Dua AI thought-summary chunk that arrived after the answer began
     * to the thread's last message, when that is the reply of [agentId]
     * (null for Dua AI's own, an id for an agent Dua AI chose).
     */
    fun appendThinking(
        chatId: String,
        delta: String,
        agentId: String? = null,
    ) {
        if (delta.isEmpty()) return
        _threads.update { current ->
            val existing = current[chatId].orEmpty()
            val last = existing.lastOrNull()
            if (last == null || last.who != SavedMessage.AGENT || last.agentId != agentId) {
                current
            } else {
                val updatedLast = last.copy(thinking = last.thinking + delta)
                current + (chatId to existing.replaceLast(updatedLast))
            }
        }
    }

    /** Marks [agentId]'s newest reply after the last user message with what wrote it; no such reply changes nothing. */
    fun setAnsweredBy(
        chatId: String,
        agentId: String?,
        answeredBy: AnsweredBy,
    ) {
        _threads.update { current ->
            val existing = current[chatId].orEmpty()
            val index = existing.indexOfLast { it.who == SavedMessage.AGENT && it.agentId == agentId }
            if (index < 0 || index < existing.indexOfLast { it.who == SavedMessage.USER }) {
                current
            } else {
                val updated = ArrayList(existing).apply { set(index, existing[index].copy(answeredBy = answeredBy)) }
                current + (chatId to updated)
            }
        }
    }

    private fun List<SavedMessage>.replaceLast(updated: SavedMessage): List<SavedMessage> =
        ArrayList<SavedMessage>(size).apply {
            addAll(this@replaceLast)
            set(lastIndex, updated)
        }

    private fun List<SavedMessage>.appendOne(message: SavedMessage): List<SavedMessage> =
        ArrayList<SavedMessage>(size + 1).apply {
            addAll(this@appendOne)
            add(message)
        }

    /**
     * Empties a thread's transcript (the agent profile's "Clear Chat History")
     * and removes any unsent draft for [chatId].
     * The key stays, mapped to an empty list, so [ensure] does not re-seed
     * the sample conversation the next time the thread opens.
     */
    fun clear(chatId: String) {
        _threads.update { current -> current + (chatId to emptyList()) }
        clearDraft(chatId)
        _threadClearEvents.tryEmit(chatId)
    }

    /**
     * Clears all in-memory transcripts, per-thread metadata, and all cached/persisted
     * drafts (called on sign-out, account deletion, or account switch).
     */
    fun clearAll() {
        _threads.value = emptyMap()
        planTaskIdsFlow.value = emptyMap()
        _failedChats.value = emptySet()
        hiddenServerIds.value = emptySet()
        clearAllDrafts()
    }

    /** `MutableStateFlow.update` without pulling in the coroutines `update` ext. */
    private fun MutableStateFlow<Map<String, List<SavedMessage>>>.update(
        transform: (Map<String, List<SavedMessage>>) -> Map<String, List<SavedMessage>>,
    ) {
        while (true) {
            val current = value
            val next = transform(current)
            if (compareAndSet(current, next)) return
        }
    }
}
