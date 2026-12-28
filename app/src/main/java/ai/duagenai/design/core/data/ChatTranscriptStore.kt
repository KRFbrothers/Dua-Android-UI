package ai.duagenai.design.core.data

import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.core.common.GROUP_CHAT_PREFIX
import ai.duagenai.design.core.common.isOfficialAgentThread
import ai.duagenai.design.core.model.AnsweredBy
import ai.duagenai.design.core.model.SavedMessage
import ai.duagenai.design.core.network.ApiConfig
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.network.CHAT_READ_TIMEOUT_MS
import ai.duagenai.design.core.network.HttpClientProvider
import ai.duagenai.design.core.network.JsonHttpClient
import ai.duagenai.design.core.network.SessionRefresher
import ai.duagenai.design.core.network.UrlConnectionTransport
import ai.duagenai.design.core.network.optNonBlankString
import ai.duagenai.design.core.network.optTrimmedString
import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.core.content.edit
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.ensureActive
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
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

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
    val pendingAttachments: Map<String, ChatAttachment> = emptyMap()
) {
    val isEmpty: Boolean
        get() = text.isEmpty() && contextChips.isEmpty() && pendingAttachments.isEmpty()
}

/** One persisted text draft entry with its last-updated timestamp for LRU eviction. */
data class PersistedChatDraft(val text: String, val updatedAt: Long)

/** Storage delegate for per-thread text drafts. Defaults to in-memory for tests and previews. */
interface ChatDraftPersistence {
    fun readAll(): Map<String, PersistedChatDraft>

    fun writeAll(drafts: Map<String, PersistedChatDraft>)
}

/** In-memory no-op-to-disk delegate used when no Android [Context] is attached. */
class InMemoryChatDraftPersistence(initial: Map<String, PersistedChatDraft> = emptyMap()) : ChatDraftPersistence {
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
class SharedPreferencesChatDraftPersistence(context: Context, private val prefsName: String = PREFS_FILE_NAME) :
    ChatDraftPersistence {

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
                .put("updatedAt", entry.updatedAt)
        )
    }
    return root.toString()
}

internal fun parsePersistedDraftsJson(raw: String): Map<String, PersistedChatDraft> = runCatching {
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
                    result[chatId] = PersistedChatDraft(
                        text = text.take(MAX_PERSISTED_DRAFT_LENGTH),
                        updatedAt = updatedAt
                    )
                }
            }

            is String -> {
                if (value.isNotBlank()) {
                    result[chatId] = PersistedChatDraft(
                        text = value.take(MAX_PERSISTED_DRAFT_LENGTH),
                        updatedAt = ++fallbackOrder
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
    maxLength: Int = MAX_PERSISTED_DRAFT_LENGTH
): Map<String, PersistedChatDraft> {
    if (drafts.isEmpty() || maxThreads <= 0 || maxLength <= 0) return emptyMap()
    val filtered = drafts.entries
        .filter { (chatId, entry) -> chatId.isNotBlank() && entry.text.isNotBlank() }
        .sortedByDescending { it.value.updatedAt }
        .take(maxThreads)
    val bounded = LinkedHashMap<String, PersistedChatDraft>(filtered.size)
    for ((chatId, entry) in filtered) {
        bounded[chatId] = if (entry.text.length > maxLength) {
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
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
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
    fun noteForwarded(conversationId: String, text: String) {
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
    fun setDraftText(chatId: String, text: String) {
        if (chatId.isBlank()) return
        val normalized = if (text.isBlank()) "" else text
        val shouldPersist = synchronized(draftLock) {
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
        pendingAttachments: Map<String, ChatAttachment>
    ) {
        if (chatId.isBlank()) return
        synchronized(draftLock) {
            val currentMap = _drafts.value
            val existing = currentMap[chatId] ?: ChatDraft()
            val chipsCopy = contextChips.toList()
            val attachmentsCopy = LinkedHashMap(pendingAttachments)
            if (existing.contextChips == chipsCopy && existing.pendingAttachments == attachmentsCopy) return
            val updated = existing.copy(
                contextChips = chipsCopy,
                pendingAttachments = attachmentsCopy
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
        val shouldPersist = synchronized(draftLock) {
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

    private fun buildPersistedSnapshot(): Map<String, PersistedChatDraft> = synchronized(draftLock) {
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
        activePersistJob = persistenceScope.launch {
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
        fun factory(context: Context): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val appContext = context.applicationContext
                val persistence: ChatDraftPersistence = if (appContext != null) {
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
    fun rememberPlanTask(chatId: String, taskId: String) {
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

    fun setFailed(chatId: String, failed: Boolean) {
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
    fun ensure(chatId: String, seed: List<SavedMessage>) {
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
    fun replaceIfEmpty(chatId: String, messages: List<SavedMessage>) {
        _threads.update { current ->
            if (current[chatId].isNullOrEmpty()) current + (chatId to messages) else current
        }
    }

    private data class MessageMatchKey(val who: String, val trimmedText: String)

    private data class BackfillResult(
        val messages: List<SavedMessage>,
        val mutableMessages: ArrayList<SavedMessage>?,
        val changed: Boolean,
        val seenIds: MutableSet<String>
    )

    private fun backfillServerIds(
        existing: List<SavedMessage>,
        fetched: List<SavedMessage>,
        hidden: Set<String>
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
                seenIds = savedIds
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
            seenIds = savedIds
        )
    }

    /**
     * Backfills missing [SavedMessage.serverId] values in [chatId] from a fresh server fetch
     * without overwriting streamed `thinking` text or disrupting in-memory messages. A last reply
     * that was cut off part-way (the chat was left while it streamed) gets the server's full text.
     */
    fun mergeServerMessageIds(chatId: String, fetched: List<SavedMessage>) {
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
    fun addMissedMessages(chatId: String, fetched: List<SavedMessage>) {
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
                        combined = ArrayList<SavedMessage>(existing.size + (fetched.size - i)).apply {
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
    fun mergeRealtimeMessages(chatId: String, fetched: List<SavedMessage>) {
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
                        combined = ArrayList<SavedMessage>(existing.size + (fetched.size - i)).apply {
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
    fun append(chatId: String, message: SavedMessage) {
        _threads.update { current ->
            val existing = current[chatId].orEmpty()
            current + (chatId to (existing + message))
        }
    }

    /** Removes a message from [chatId], matching [target.serverId] or object equality. */
    fun removeMessage(chatId: String, target: SavedMessage) {
        _threads.update { current ->
            val existing = current[chatId] ?: return@update current
            val updated = existing.filterNot { row ->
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
    fun setMessagePinned(chatId: String, messageId: String, pinned: Boolean) {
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
    fun syncPinnedMessages(chatId: String, pinnedIds: Set<String>, syncedIds: Set<String>? = null) {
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
        thinking: String = ""
    ) = appendOrUpdateStreaming(
        chatId = chatId,
        agentId = agentId,
        agentName = agentName,
        delta = delta,
        timeProvider = { time },
        thinking = thinking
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
        thinking: String = ""
    ) {
        _threads.update { current ->
            val existing = current[chatId].orEmpty()
            val last = existing.lastOrNull()
            if (last != null && last.who == SavedMessage.AGENT && last.agentId == agentId) {
                if (delta.isEmpty()) return@update current
                val updatedLast = last.copy(text = last.text + delta)
                current + (chatId to existing.replaceLast(updatedLast))
            } else {
                val newMsg = SavedMessage(
                    who = SavedMessage.AGENT,
                    text = delta,
                    time = timeProvider(),
                    agentId = agentId,
                    agentName = agentName,
                    thinking = thinking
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
    fun appendThinking(chatId: String, delta: String, agentId: String? = null) {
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
    fun setAnsweredBy(chatId: String, agentId: String?, answeredBy: AnsweredBy) {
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
        transform: (Map<String, List<SavedMessage>>) -> Map<String, List<SavedMessage>>
    ) {
        while (true) {
            val current = value
            val next = transform(current)
            if (compareAndSet(current, next)) return
        }
    }
}

/* ============================================================================
 *  Live chat — one turn against dua-backend.
 *
 *  A normal thread goes to the Node API (`mode: "auto"`, `stream: false`).
 *  Dua AI ([AGENT_CHAT_ID] / [OFFICIAL_AGENT_ID]) goes to the Python engine
 *  (`mode: "agent"`, `stream: true`) with the enabled skill ids. The screen
 *  stays on the canned offline reply until a session token exists, unless a
 *  caller injects a source.
 * ==========================================================================*/

/*
 * Sends one user turn and returns the assistant text.
 *
 * @param skills the enabled Dua AI skill ids. A normal thread ignores them.
 * @param history the turns the user saw BEFORE [text], oldest first. Only the
 *   Dua AI engine thread sends them (see [chatHistoryTurns]); a normal Node
 *   thread ignores them, so its payload is unchanged. Defaults to empty.
 *
 * The overloads that take a `conversationId` are what the chat screen calls.
 * Their default bodies drop the id and delegate to the original methods, so a
 * fake source that overrides only the original methods keeps working.
 */

/** Live SSE progress update emitted by the agent engine (`type: "progress"`). */
data class ChatProgressEvent(val step: String, val label: String, val state: String = "active")

/**
 * One of the user's own agents that Dua AI suggests for this request
 * (engine `type: "agent_suggestion"`, Dua-Backend `agent_suggest.py`). Nothing
 * is called until the user taps it; the tap fills an @mention into the composer.
 */
data class AgentSuggestion(val agentId: String, val agentName: String, val reason: String = "")

/**
 * Something Dua AI saved to Space during a reply (engine `space_artifact_saved` /
 * `space_memory_saved`, Dua-Backend `sse.mjs` `TYPES` and `agent_tools.py`
 * `save_to_space`): `{ "type", "id", "title_or_topic", "kind" }`. It is already
 * stored; the chat only confirms it and Space refreshes its list.
 */
data class SpaceSavedEvent(
    val target: Target,
    val id: String,
    /** The artifact title, or the memory's topic or title; may be empty. */
    val title: String = "",
    /** The artifact kind (`document`, `code`, ...) or `memory`. */
    val kind: String = ""
) {
    enum class Target { Artifact, Memory }
}

/**
 * App-wide stream of [SpaceSavedEvent]s, so the Artifacts and Memory
 * repositories refresh without the chat knowing about them
 * (`DefaultAppContainer` collects it). Never replays an old save.
 */
object SpaceSaveEvents {
    private val _events = MutableSharedFlow<SpaceSavedEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<SpaceSavedEvent> = _events.asSharedFlow()

    fun emit(event: SpaceSavedEvent) {
        _events.tryEmit(event)
    }
}

/**
 * The chat turn's own listener for [SpaceSavedEvent]s, carried in the
 * coroutine context of the `streamMessage` call. [RemoteChatDataSource] hands
 * every save of THIS reply to it, so the confirmation chip lands in the thread
 * that asked, without another parameter on [ChatDataSource.streamMessage].
 */
class SpaceSaveSink(val onSaved: (SpaceSavedEvent) -> Unit) : AbstractCoroutineContextElement(SpaceSaveSink) {
    companion object Key : CoroutineContext.Key<SpaceSaveSink>
}

/**
 * The chat turn's listener for a rule Dua saved for this channel (engine `channel_rule_saved`
 * `{ "type", "id", "rule", "channelId" }`, Dua-Backend `agent_tools.py` `save_channel_rule`), carried
 * in the coroutine context like [SpaceSaveSink]. Only a Dua AI engine turn asks for it (`channelRules: true`).
 */
class ChannelRuleSink(val onSaved: (rule: String) -> Unit) : AbstractCoroutineContextElement(ChannelRuleSink) {
    companion object Key : CoroutineContext.Key<ChannelRuleSink>
}

/**
 * The chat turn's listener for Dua AI's quick replies (engine `type: "reply_suggestions"`,
 * Dua-Backend `reply_suggest.py`), carried in the coroutine context of the `streamMessage` call
 * like [SpaceSaveSink]. Only a Dua AI engine turn asks for them (`replySuggestions: true`).
 */
class ReplySuggestionSink(val onReplies: (List<String>) -> Unit) :
    AbstractCoroutineContextElement(ReplySuggestionSink) {
    companion object Key : CoroutineContext.Key<ReplySuggestionSink>
}

/**
 * Lets Dua AI hand this turn to one of the owner's own agents (engine `agentAuto: true`, Dua-Backend
 * `agent_suggest.py`), carried in the coroutine context of the `streamMessage` call like [SpaceSaveSink].
 * Without it the engine answers as Dua AI, and the request body is unchanged.
 *
 * @param previousAgentId the agent that wrote the last reply, so a follow-up can stay with it; null after Dua AI.
 * @param onSelected called before the first text when an agent answers (engine `type: "agent_selected"`).
 *   The text deltas that follow carry no agent of their own.
 */
class AutoAgentTurn(val previousAgentId: String?, val onSelected: (agentId: String, agentName: String) -> Unit) :
    AbstractCoroutineContextElement(AutoAgentTurn) {
    companion object Key : CoroutineContext.Key<AutoAgentTurn>
}

/**
 * The chat turn's listener for what wrote the reply (`answered_by`, Dua-Backend `API_CONTRACT.md` "Who answered"),
 * carried in the coroutine context of the `streamMessage` call like [SpaceSaveSink]. An older server, an error or
 * a stopped reply sends nothing. `agentId` is set only on a tagged reply (a group chat or an @mention).
 */
class AnsweredBySink(val onAnswered: (agentId: String?, answeredBy: AnsweredBy) -> Unit) :
    AbstractCoroutineContextElement(AnsweredBySink) {
    companion object Key : CoroutineContext.Key<AnsweredBySink>
}

/**
 * Names this reply for the server (Dua-Backend `runId`, a UUID), so that Stop can end it there
 * ([ConversationsDataSource.stopReply]). Carried in the coroutine context of the `streamMessage` call.
 */
class ReplyRun(val id: String) : AbstractCoroutineContextElement(ReplyRun) {
    companion object Key : CoroutineContext.Key<ReplyRun>
}

/**
 * Pending owner confirmation emitted by the agent engine (`type: "approval"`).
 * Kept immutable so Compose renders each card cleanly and transitions it in-place
 * once `POST /api/agent/action` returns.
 */
data class PendingAgentApproval(
    val id: String,
    val tool: String,
    val title: String,
    val details: List<String> = emptyList(),
    val expiresInSeconds: Int = 900,
    val diff: String? = null,
    val diffTruncated: Boolean = false,
    val submitting: Boolean = false,
    val resolutionStatus: String? = null,
    val resolutionText: String? = null,
    val errorMessage: String? = null
)

/** Outcome returned by `POST /api/agent/action` (`status`: `"done"`, `"failed"`, or `"rejected"`). */
data class AgentActionResult(val status: String, val text: String, val tool: String = "")

/**
 * One file's bytes for the AI, already base64 (no line breaks).
 *
 * Sent as a top-level `attachments` entry `{ name, mimeType, data }`: the
 * Node API (`attachmentParts` in Dua-Backend `attachments.mjs`) and the
 * engine (`decode_attachments` in `app.py`) both read that shape.
 * [toString] never prints [base64].
 */
data class ChatFilePayload(val name: String, val mimeType: String, val base64: String, val byteCount: Int) {
    override fun toString(): String = "ChatFilePayload(name=$name, mimeType=$mimeType, bytes=$byteCount)"
}

/**
 * A file, photo, video or camera capture attached to the composer before send.
 *
 * Kept in `core/data` so [ChatTranscriptStore] can cache staged attachments per `chatId`
 * in memory across back navigation and thread switches without depending on `feature/chat`.
 * Binary [file] bytes are never serialized to `SharedPreferences`.
 *
 * @property chipLabel the unique chip text shown in `ChatBar.contextChips`.
 * @property promptBlock the text/metadata block merged into the outgoing user turn.
 * @property file the photo, PDF or video bytes the AI reads, or null for a
 *   text file (already inside [promptBlock]) or a file too big to send.
 * @property tooLarge true when the file was too big to send; only its name goes.
 * @property previewImage a photo's small picture for its composer chip, kept in memory only.
 */
@Immutable
data class ChatAttachment(
    val chipLabel: String,
    val promptBlock: String,
    val file: ChatFilePayload? = null,
    val tooLarge: Boolean = false,
    val previewImage: ImageBitmap? = null
)

/** Node `/api/chat` limits (Dua-Backend `attachmentParts`): 3 files, 2 MB total, JPEG/PNG/WebP/PDF. */
internal const val API_MAX_FILES = 3
internal const val API_MAX_FILE_BYTES = 2 * 1024 * 1024
private val API_FILE_TYPES = setOf("image/jpeg", "image/png", "image/webp", "application/pdf")

/**
 * Engine limits for Dua AI: the gateway body is 5 MiB and base64 adds a
 * third, so 3 MB of raw bytes in total; images, PDF, audio and video.
 */
internal const val ENGINE_MAX_FILES = 5
internal const val ENGINE_MAX_FILE_BYTES = 3 * 1024 * 1024
private val ENGINE_FILE_PREFIXES = listOf("image/", "application/pdf", "audio/", "video/")

/**
 * The [files] one request may carry, in order, inside the target's count,
 * byte and type limits. A file that does not fit is left out (its text line
 * is still in the turn), so one big file never fails the whole message.
 */
internal fun sendableFiles(files: List<ChatFilePayload>, engine: Boolean): List<ChatFilePayload> {
    val maxFiles = if (engine) ENGINE_MAX_FILES else API_MAX_FILES
    val maxBytes = if (engine) ENGINE_MAX_FILE_BYTES else API_MAX_FILE_BYTES
    var total = 0
    val result = mutableListOf<ChatFilePayload>()
    for (file in files) {
        val typeOk = if (engine) {
            ENGINE_FILE_PREFIXES.any { file.mimeType.startsWith(it) }
        } else {
            file.mimeType in API_FILE_TYPES
        }
        if (!typeOk || file.base64.isEmpty() || file.byteCount <= 0) continue
        if (result.size >= maxFiles || total + file.byteCount > maxBytes) continue
        total += file.byteCount
        result += file
    }
    return result
}

interface ChatDataSource {
    suspend fun sendMessage(
        chatId: String,
        text: String,
        skills: Set<String>,
        history: List<SavedMessage> = emptyList()
    ): String

    /**
     * [sendMessage] for a thread with a persisted conversation.
     *
     * @param conversationId the server conversation UUID of this thread, or null
     *   for a new or unpersisted chat. [RemoteChatDataSource] sends it to the
     *   Python engine as `conversation_id`; the default drops it.
     */
    suspend fun sendMessage(
        chatId: String,
        text: String,
        skills: Set<String>,
        history: List<SavedMessage> = emptyList(),
        conversationId: String?
    ): String = sendMessage(chatId, text, skills, history)

    suspend fun streamMessage(
        chatId: String,
        text: String,
        skills: Set<String>,
        history: List<SavedMessage> = emptyList(),
        onChunk: (agentId: String?, agentName: String?, delta: String) -> Unit = { _, _, _ -> },
        onAgentDone: (agentId: String?, agentName: String?) -> Unit = { _, _ -> }
    ): String {
        val reply = sendMessage(chatId, text, skills, history)
        onChunk(null, null, reply)
        onAgentDone(null, null)
        return reply
    }

    /** [streamMessage] with the thread's conversation UUID; see the [sendMessage] overload. */
    suspend fun streamMessage(
        chatId: String,
        text: String,
        skills: Set<String>,
        history: List<SavedMessage> = emptyList(),
        conversationId: String?,
        onChunk: (agentId: String?, agentName: String?, delta: String) -> Unit = { _, _, _ -> },
        onAgentDone: (agentId: String?, agentName: String?) -> Unit = { _, _ -> }
    ): String = streamMessage(chatId, text, skills, history, onChunk, onAgentDone)

    /**
     * [streamMessage] also surfacing structured `progress` and `approval` SSE events.
     *
     * @param agentMode Dua AI's composer mode as the engine's `agentMode`
     *   (`auto`, `instant`, `agentic`), or null to leave it out. Only a Dua AI
     *   thread sends it; the default drops it.
     * @param files photos, PDFs and videos for this turn; [sendableFiles]
     *   picks what the target accepts. The default drops them.
     * @param onSuggestion Dua AI's suggested agent (`agent_suggestion`), if any.
     * @param viaApi true sends a Dua AI thread's turn to the Node `/api/chat`
     *   instead of the agent gateway: a turn that @mentions one of the user's
     *   own agents, which only the Node conversation chat resolves.
     * @param contextActions the composer's Memory / Recall taps for this turn,
     *   as the engine's `contextActions` (`remember`, `recall`); engine body only.
     * @param onMemoryFact a fact Dua AI's `remember` tool proposes (`memory`
     *   event). Nothing is saved until the user confirms it.
     * @param onThinking a Dua AI thought-summary chunk (`thinking` event),
     *   shown in the chat's Thought card; never part of the answer text.
     * @param thinkingLevel Dua AI's composer thinking level as the engine's
     *   `thinkingLevel` (`low`, `medium`, `high`), or null to leave it out
     *   so the server decides. Only a Dua AI engine turn sends it.
     * @param replyLanguage the chat info drawer's "Reply language" as the
     *   engine's `replyLanguage` (one of [REPLY_LANGUAGES]), or null
     *   to leave it out. Only a Dua AI engine turn sends it.
     */
    suspend fun streamMessage(
        chatId: String,
        text: String,
        skills: Set<String>,
        history: List<SavedMessage> = emptyList(),
        conversationId: String?,
        onChunk: (agentId: String?, agentName: String?, delta: String) -> Unit = { _, _, _ -> },
        onAgentDone: (agentId: String?, agentName: String?) -> Unit = { _, _ -> },
        onProgress: (ChatProgressEvent) -> Unit = {},
        onApproval: (PendingAgentApproval) -> Unit = {},
        agentMode: String? = null,
        files: List<ChatFilePayload> = emptyList(),
        onSuggestion: (AgentSuggestion) -> Unit = {},
        viaApi: Boolean = false,
        contextActions: List<String> = emptyList(),
        onMemoryFact: (String) -> Unit = {},
        onThinking: (agentId: String?, agentName: String?, delta: String) -> Unit = { _, _, _ -> },
        thinkingLevel: String? = null,
        replyLanguage: String? = null
    ): String = streamMessage(chatId, text, skills, history, conversationId, onChunk, onAgentDone)

    /** [streamMessage] with explicit attached memory notes passed in the request `memory` field. */
    suspend fun streamMessage(
        chatId: String,
        text: String,
        skills: Set<String>,
        history: List<SavedMessage>,
        conversationId: String?,
        onChunk: (agentId: String?, agentName: String?, delta: String) -> Unit,
        onAgentDone: (agentId: String?, agentName: String?) -> Unit,
        onProgress: (ChatProgressEvent) -> Unit,
        onApproval: (PendingAgentApproval) -> Unit,
        agentMode: String?,
        files: List<ChatFilePayload>,
        onSuggestion: (AgentSuggestion) -> Unit,
        viaApi: Boolean,
        contextActions: List<String>,
        onMemoryFact: (String) -> Unit,
        onThinking: (agentId: String?, agentName: String?, delta: String) -> Unit,
        thinkingLevel: String?,
        replyLanguage: String?,
        memory: String?
    ): String = streamMessage(
        chatId = chatId,
        text = text,
        skills = skills,
        history = history,
        conversationId = conversationId,
        onChunk = onChunk,
        onAgentDone = onAgentDone,
        onProgress = onProgress,
        onApproval = onApproval,
        agentMode = agentMode,
        files = files,
        onSuggestion = onSuggestion,
        viaApi = viaApi,
        contextActions = contextActions,
        onMemoryFact = onMemoryFact,
        onThinking = onThinking,
        thinkingLevel = thinkingLevel,
        replyLanguage = replyLanguage
    )

    /** Submits an approve/reject decision for a pending Agent approval (`POST /api/agent/action`). */
    suspend fun submitAgentAction(approvalId: String, approve: Boolean): AgentActionResult =
        throw UnsupportedOperationException("Agent approvals are unavailable offline.")
}

/**
 * A reply that failed without an HTTP or server error to show: the stream
 * ended with no text, or broke in a way that is not an [ApiError].
 *
 * The data layer has no `Context`, so it carries a [reason] and the chat
 * screen picks the sentence from `strings.xml` (`chat_reply_empty`,
 * `chat_reply_interrupted`). The exception message is the reason name only,
 * never a server body, a stack trace or a token.
 */
class ChatReplyException(val reason: Reason, cause: Throwable? = null) : Exception(reason.name, cause) {
    enum class Reason {
        /** The server finished (or closed the stream) without any answer text. */
        EMPTY_REPLY,

        /** The stream broke with a failure that is neither HTTP nor network. */
        INTERRUPTED
    }
}

/**
 * The live `POST /api/chat` source.
 *
 * @param client where the request goes. Defaults to a client that reads
 *   [TokenStore] and waits [CHAT_READ_TIMEOUT_MS] (3 minutes). A long document
 *   or agent turn on Cloud Run outlives the old 2 minute read, and that
 *   timeout looked like a dead connection. A test injects a fake-transport client.
 *
 * ONE request per turn. `POST /api/chat` is never sent a second time by this
 * class: once the request left the phone the server may already be running
 * the model and tools, so a blind re-post after a server error, a read
 * timeout or a dropped socket could double the cost and the actions. The only
 * non-stream fallback is parsing the SAME response when the server answered
 * with plain JSON instead of SSE; anything else surfaces as an error and the
 * user decides with the chat screen's manual Retry.
 */
class RemoteChatDataSource(
    private val client: JsonHttpClient = JsonHttpClient(
        transport = UrlConnectionTransport(readTimeoutMs = CHAT_READ_TIMEOUT_MS),
        label = "Chat request",
        tokenProvider = TokenStore.provider,
        sessionRefresher = SessionRefresher { failed -> TokenStore.refreshSession(failed) },
        isOnline = { HttpClientProvider.isOnline() }
    )
) : ChatDataSource {

    override suspend fun sendMessage(
        chatId: String,
        text: String,
        skills: Set<String>,
        history: List<SavedMessage>
    ): String = sendMessage(chatId, text, skills, history, conversationId = null)

    override suspend fun sendMessage(
        chatId: String,
        text: String,
        skills: Set<String>,
        history: List<SavedMessage>,
        conversationId: String?
    ): String = withContext(Dispatchers.IO) {
        val isEngine = isOfficialAgentThread(chatId)
        val url = if (isEngine) ApiConfig.url(AGENT_GATEWAY_PATH) else ApiConfig.url("/api/chat")
        val payload =
            buildChatPayload(chatId, text, skills, history, stream = isEngine, conversationId = conversationId)
        val body = client.requestOrThrow("POST", url, payload.toString(), label = "Chat request")
        if (isEngine) parseAgentReply(body) else plainChatText(body)
    }

    override suspend fun streamMessage(
        chatId: String,
        text: String,
        skills: Set<String>,
        history: List<SavedMessage>,
        onChunk: (agentId: String?, agentName: String?, delta: String) -> Unit,
        onAgentDone: (agentId: String?, agentName: String?) -> Unit
    ): String = streamMessage(
        chatId,
        text,
        skills,
        history,
        conversationId = null,
        onChunk = onChunk,
        onAgentDone = onAgentDone
    )

    override suspend fun streamMessage(
        chatId: String,
        text: String,
        skills: Set<String>,
        history: List<SavedMessage>,
        conversationId: String?,
        onChunk: (agentId: String?, agentName: String?, delta: String) -> Unit,
        onAgentDone: (agentId: String?, agentName: String?) -> Unit
    ): String = streamMessage(
        chatId = chatId,
        text = text,
        skills = skills,
        history = history,
        conversationId = conversationId,
        onChunk = onChunk,
        onAgentDone = onAgentDone,
        onProgress = {},
        onApproval = {},
        agentMode = null,
        files = emptyList(),
        onSuggestion = {},
        viaApi = false,
        contextActions = emptyList(),
        onMemoryFact = {},
        onThinking = { _, _, _ -> },
        thinkingLevel = null,
        replyLanguage = null
    )

    override suspend fun streamMessage(
        chatId: String,
        text: String,
        skills: Set<String>,
        history: List<SavedMessage>,
        conversationId: String?,
        onChunk: (agentId: String?, agentName: String?, delta: String) -> Unit,
        onAgentDone: (agentId: String?, agentName: String?) -> Unit,
        onProgress: (ChatProgressEvent) -> Unit,
        onApproval: (PendingAgentApproval) -> Unit,
        agentMode: String?,
        files: List<ChatFilePayload>,
        onSuggestion: (AgentSuggestion) -> Unit,
        viaApi: Boolean,
        contextActions: List<String>,
        onMemoryFact: (String) -> Unit,
        onThinking: (agentId: String?, agentName: String?, delta: String) -> Unit,
        thinkingLevel: String?,
        replyLanguage: String?
    ): String = streamMessage(
        chatId = chatId,
        text = text,
        skills = skills,
        history = history,
        conversationId = conversationId,
        onChunk = onChunk,
        onAgentDone = onAgentDone,
        onProgress = onProgress,
        onApproval = onApproval,
        agentMode = agentMode,
        files = files,
        onSuggestion = onSuggestion,
        viaApi = viaApi,
        contextActions = contextActions,
        onMemoryFact = onMemoryFact,
        onThinking = onThinking,
        thinkingLevel = thinkingLevel,
        replyLanguage = replyLanguage,
        memory = null
    )

    override suspend fun streamMessage(
        chatId: String,
        text: String,
        skills: Set<String>,
        history: List<SavedMessage>,
        conversationId: String?,
        onChunk: (agentId: String?, agentName: String?, delta: String) -> Unit,
        onAgentDone: (agentId: String?, agentName: String?) -> Unit,
        onProgress: (ChatProgressEvent) -> Unit,
        onApproval: (PendingAgentApproval) -> Unit,
        agentMode: String?,
        files: List<ChatFilePayload>,
        onSuggestion: (AgentSuggestion) -> Unit,
        viaApi: Boolean,
        contextActions: List<String>,
        onMemoryFact: (String) -> Unit,
        onThinking: (agentId: String?, agentName: String?, delta: String) -> Unit,
        thinkingLevel: String?,
        replyLanguage: String?,
        memory: String?
    ): String = withContext(Dispatchers.IO) {
        val isEngine = isOfficialAgentThread(chatId) && !viaApi
        val autoAgent = coroutineContext[AutoAgentTurn]
        val payload = buildChatPayload(
            chatId, text, skills, history, stream = true, conversationId = conversationId, agentMode = agentMode,
            files = files, viaApi = viaApi, contextActions = contextActions, thinkingLevel = thinkingLevel,
            replyLanguage = replyLanguage, memory = memory, autoAgent = autoAgent
        )
        // The server finds the run by its conversation, so a turn without one has nothing to stop there.
        coroutineContext[ReplyRun]?.takeIf { payload.has("conversation_id") }?.let { payload.put("runId", it.id) }
        val url = if (isEngine) ApiConfig.url(AGENT_GATEWAY_PATH) else ApiConfig.url("/api/chat")
        val spaceSink = coroutineContext[SpaceSaveSink]
        val replySink = coroutineContext[ReplySuggestionSink]
        val ruleSink = coroutineContext[ChannelRuleSink]
        val answeredSink = coroutineContext[AnsweredBySink]

        // The server's own `event: error` (always the LAST event of a failed
        // reply) is kept by the parser and thrown after the stream ends, so the
        // partial text already shown stays and the UI gets the server's message.
        val parser = ChatStreamParser(
            onText = onChunk,
            onAgentDone = onAgentDone,
            onProgress = onProgress,
            onApproval = onApproval,
            onSuggestion = onSuggestion,
            onMemoryFact = onMemoryFact,
            onThinking = onThinking,
            onSpaceSaved = { saved ->
                SpaceSaveEvents.emit(saved)
                spaceSink?.onSaved?.invoke(saved)
            },
            onReplySuggestions = { replies -> replySink?.onReplies?.invoke(replies) },
            onChannelRuleSaved = { rule -> ruleSink?.onSaved?.invoke(rule) },
            onAgentSelected = { id, name -> autoAgent?.onSelected?.invoke(id, name) },
            onAnsweredBy = { agentId, answeredBy -> answeredSink?.onAnswered?.invoke(agentId, answeredBy) }
        )

        try {
            client.stream("POST", url, payload.toString(), label = "Chat request") { line ->
                // The read loop is blocking and never checks for cancellation
                // on its own. Check before every line, so Stop (or leaving the
                // screen) ends the stream: no more deltas reach the UI, and the
                // transport's `finally` disconnects so the server stops too.
                ensureActive()
                parser.accept(line)
            }
        } catch (e: CancellationException) {
            // A cancelled stream is not a failed stream (screen left, scope
            // cleared): rethrow it untouched.
            throw e
        } catch (e: ApiError) {
            // HTTP status, network drop or read timeout. NO second POST: the
            // server may already be running this turn. A server error event
            // that arrived before the drop wins, since it says more.
            parser.error?.let { throw it }
            throw e.scrubbedForChat()
        } catch (e: Exception) {
            parser.error?.let { throw it }
            throw ChatReplyException(ChatReplyException.Reason.INTERRUPTED, e)
        }

        parser.finish()
    }

    override suspend fun submitAgentAction(approvalId: String, approve: Boolean): AgentActionResult =
        withContext(Dispatchers.IO) {
            val id = approvalId.trim()
            if (id.isEmpty()) throw ApiError.forMalformedResponse("Agent action")
            val payload = JSONObject()
                .put("id", id)
                .put("decision", if (approve) "approve" else "reject")
                .toString()
            val body = try {
                client.requestOrThrow("POST", ApiConfig.engineUrl(AGENT_ACTION_PATH), payload, label = "Agent action")
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiError) {
                throw e.scrubbedForChat()
            }
            val obj = runCatching { JSONObject(body) }.getOrNull()
                ?: throw ApiError.forMalformedResponse("Agent action")
            val status = obj.optString("status").trim()
            val text = obj.optString("text").trim()
            if (status !in VALID_ACTION_STATUSES || text.isEmpty()) {
                throw ApiError.forMalformedResponse("Agent action")
            }
            AgentActionResult(
                status = status,
                text = text,
                tool = obj.optString("tool").trim()
            )
        }

    private fun buildChatPayload(
        chatId: String,
        text: String,
        skills: Set<String>,
        history: List<SavedMessage>,
        stream: Boolean,
        conversationId: String?,
        agentMode: String? = null,
        files: List<ChatFilePayload> = emptyList(),
        viaApi: Boolean = false,
        contextActions: List<String> = emptyList(),
        thinkingLevel: String? = null,
        replyLanguage: String? = null,
        memory: String? = null,
        autoAgent: AutoAgentTurn? = null
    ): JSONObject {
        val isEngine = isOfficialAgentThread(chatId) && !viaApi
        // The prior turns go first on both processes: neither backend loads the
        // earlier turns from storage, so a request without them has no memory of
        // the thread.
        val messages = chatHistoryTurns(history)
        messages.put(
            JSONObject()
                .put("role", "user")
                .put("text", text)
        )
        val payload = JSONObject()
            .put("model", "Dua")
            .put("mode", if (isEngine) "agent" else "auto")
            .put("stream", stream)
            .put("messages", messages)

        // Both processes accept `conversation_id` only as a UUID and answer
        // anything else with 400 "Invalid conversation_id." (Node:
        // `UUID` in apps/api/src/core/conversations.mjs; engine: API_CONTRACT.md).
        // So only a real conversation UUID goes out, the caller's
        // [conversationId] first. A new or local thread (`chat_…`, `dua-<uuid>`,
        // `group_<uuid>`, `made_agent_…`) omits the key instead of failing.
        chatConversationId(conversationId, chatId)?.let { payload.put("conversation_id", it) }

        // The newest turn's photos/PDFs/videos: the same `{ name, mimeType, data }`
        // shape on both processes, filtered to what that process accepts.
        val sendable = sendableFiles(files, engine = isEngine)
        if (sendable.isNotEmpty()) {
            val list = JSONArray()
            sendable.forEach { file ->
                list.put(
                    JSONObject()
                        .put("name", file.name)
                        .put("mimeType", file.mimeType)
                        .put("data", file.base64)
                )
            }
            payload.put("attachments", list)
        }

        if (isEngine) {
            payload.put("skills", skillIds(skills))
            // Dua-Backend engine `agentMode` (Agent mode only); an older engine ignores it.
            agentMode?.let { payload.put("agentMode", it) }
            // Dua-Backend engine `thinkingLevel` (`low`/`medium`/`high`); omitted so the server decides.
            if (thinkingLevel in THINKING_LEVELS) payload.put("thinkingLevel", thinkingLevel)
            // Dua-Backend engine `replyLanguage` (a fixed list); omitted so the reply follows the user's language.
            if (replyLanguage in REPLY_LANGUAGES) payload.put("replyLanguage", replyLanguage)
            // Dua-Backend engine `contextActions` (Memory / Recall chips); an older engine ignores it.
            val actions = contextActions.filter { it in CONTEXT_ACTIONS }.distinct()
            if (actions.isNotEmpty()) payload.put("contextActions", JSONArray(actions))
            // Dua-Backend engine `replySuggestions` (Duet quick replies, `reply_suggest.py`); an older engine ignores it.
            if (stream) payload.put("replySuggestions", true)
            // Dua-Backend engine `agentAuto` and `previousAgentId` (`agent_suggest.py`); an older engine ignores them.
            if (stream && autoAgent != null) {
                payload.put("agentAuto", true)
                autoAgent.previousAgentId?.let { payload.put("previousAgentId", it) }
            }
            // Dua-Backend engine `canvasLinks`: the app opens `dua://canvas/<id>` itself (Duet inline link).
            payload.put("canvasLinks", true)
            // Dua-Backend engine `answeredBy`: the label under the reply (`answered_by`); an older engine ignores it.
            payload.put("answeredBy", true)
            // Dua-Backend engine `replyCharts`: the app draws a `dua-chart` fence itself (`ChatFence`).
            payload.put("replyCharts", true)
            // Dua-Backend engine `channelRules` (a `channel_rule_saved` event after a saved rule) and
            // `channelLinks` (the app opens `dua://channel/<id>` itself); both only matter in a channel chat.
            payload.put("channelRules", true)
            payload.put("channelLinks", true)
        }
        val cleanMemory = memory?.trim()?.take(2800)?.takeIf { it.isNotEmpty() }
        if (cleanMemory != null) payload.put("memory", cleanMemory)
        return payload
    }
}

/**
 * Dua AI's chat route: the Node API's agent gateway, not the engine.
 *
 * dua-api checks the session, owner access policy, and the daily quota
 * there, then forwards the same body to the Python engine's `/api/chat`
 * (Dua-Backend `handleNativeAgentChat` in `service-handler.mjs`).
 */
internal const val AGENT_GATEWAY_PATH: String = "/api/agent/chat"

/** Names of the MCP servers the engine operator configured (Dua-Backend `GET /api/agent/connectors`). */
internal const val AGENT_CONNECTORS_PATH: String = "/api/agent/connectors"

/** Fetches the configured MCP server names for the composer's MCP sheet. Names only, no URLs. */
suspend fun fetchAgentConnectors(client: JsonHttpClient = HttpClientProvider.client): List<String> =
    withContext(Dispatchers.IO) {
        parseConnectorNames(
            client.requestOrThrow("GET", ApiConfig.url(AGENT_CONNECTORS_PATH), label = "Connectors request")
        )
    }

/** `{ "connectors": [{ "name": … }] }` to the names, skipping blanks; bad JSON is an empty list. */
internal fun parseConnectorNames(raw: String): List<String> = try {
    val rows = JSONObject(raw).optJSONArray("connectors") ?: JSONArray()
    (0 until rows.length()).mapNotNull { rows.optJSONObject(it)?.optString("name")?.trim()?.takeIf(String::isNotEmpty) }
} catch (_: org.json.JSONException) {
    emptyList()
}

/** The engine's `contextActions` values (Dua-Backend `CONTEXT_ACTIONS`): the Memory and Recall chips. */
const val CONTEXT_ACTION_REMEMBER: String = "remember"
const val CONTEXT_ACTION_RECALL: String = "recall"
internal val CONTEXT_ACTIONS: Set<String> = setOf(CONTEXT_ACTION_REMEMBER, CONTEXT_ACTION_RECALL)

/** Engine `replyLanguage` values (Dua-Backend `REPLY_LANGUAGES` in `app.py`): a fixed list, never free text. */
internal val REPLY_LANGUAGES: List<String> = listOf(
    "English", "Hindi", "Hinglish", "Urdu", "Bengali", "Arabic", "Spanish", "French",
    "German", "Portuguese", "Russian", "Turkish", "Indonesian", "Chinese", "Japanese", "Korean"
)

/** Engine `thinkingLevel` values (Dua-Backend `THINKING_LEVELS`). */
internal val THINKING_LEVELS: Set<String> = setOf("low", "medium", "high")

/** Engine route for approving or rejecting one pending Agent write action (`POST /api/agent/action`). */
internal const val AGENT_ACTION_PATH: String = "/api/agent/action"

private val VALID_ACTION_STATUSES = setOf("done", "failed", "rejected")
private const val MAX_APPROVAL_DETAIL_LINES = 12
private const val DEFAULT_APPROVAL_EXPIRES_S = 900

private val CONVERSATION_UUID =
    Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")

/*
 * The `conversation_id` for a `/api/chat` request (Node API or Python engine),
 * or null to omit it.
 *
 * [conversationId] (the caller's active thread UUID) wins; otherwise the
 * [chatId] is used when it is itself a UUID. Null, blank and non-UUID values
 * (local route ids such as `chat_agent`, `dua-ai`, `dua-<uuid>`,
 * `group_<uuid>`, `made_agent_…`) give null, and the key is omitted.
 */

/** Route-id prefixes the app gives a thread it creates locally, each followed by a UUID. */
private val LOCAL_CONVERSATION_PREFIXES = listOf("dua-", GROUP_CHAT_PREFIX)

/**
 * The server conversation UUID that belongs to [chatId], or null when there is none.
 *
 * - a UUID [chatId] (a conversation from the server list) is its own id;
 * - a thread the app made (`dua-<uuid>` from Home, `group_<uuid>` from New
 *   Group) keeps the UUID after its prefix, so it is saved on the server under
 *   that UUID while the route id keeps its prefix for the UI;
 * - anything else (`chat_…`, `dua-ai`, `made_agent_…`) has none.
 *
 * Only for creating or loading the server row. A request sends this id as
 * `conversation_id` only once the row exists ([chatConversationId] never
 * strips a prefix), because the backend rejects an unknown conversation.
 */
fun serverConversationId(chatId: String): String? {
    val id = chatId.trim()
    if (CONVERSATION_UUID.matches(id)) return id
    for (prefix in LOCAL_CONVERSATION_PREFIXES) {
        if (id.startsWith(prefix)) {
            val rest = id.removePrefix(prefix)
            if (CONVERSATION_UUID.matches(rest)) return rest
        }
    }
    return null
}

/**
 * True for a new Dua thread the app made from Dua home
 * (`newDuaChatId()` in `nav/DuaNavKeys.kt`: `dua-` plus a full UUID). Such a
 * thread talks to Dua AI from its first message, before the conversation list
 * knows its agent. `dua-ai` (the agent id), `chat_…` and `dua-helper` are not.
 */
fun isNewDuaChatId(chatId: String): Boolean {
    val id = chatId.trim()
    return id.startsWith(NEW_DUA_CHAT_PREFIX) && CONVERSATION_UUID.matches(id.removePrefix(NEW_DUA_CHAT_PREFIX))
}

private const val NEW_DUA_CHAT_PREFIX = "dua-"

internal fun chatConversationId(conversationId: String?, chatId: String): String? =
    listOfNotNull(conversationId?.trim(), chatId.trim())
        .firstOrNull { CONVERSATION_UUID.matches(it) }

/** At most this many prior turns go to the engine with a Dua AI message. */
internal const val CHAT_HISTORY_MAX_TURNS = 20

/** Longest prior user turn the Node API accepts. */
internal const val CHAT_USER_TURN_MAX_CHARS = 8_000

/** The prior turns' combined text is capped here; the oldest are dropped first. */
internal const val CHAT_HISTORY_MAX_CHARS = 24_000

/**
 * The engine `messages` turns for [history] (oldest first), WITHOUT the new
 * user turn — the caller appends that last, so it is always the final item.
 *
 * - [SavedMessage.USER] -> `"user"`, [SavedMessage.AGENT] -> `"model"` (the
 *   only roles the engine accepts, `apps/ai-engine/app.py` `build_contents`).
 *   Any other `who` is skipped.
 * - Blank text is skipped.
 * - Keeps the newest [CHAT_HISTORY_MAX_TURNS] turns whose combined text fits
 *   [CHAT_HISTORY_MAX_CHARS]; older turns are dropped first.
 *
 * Two user turns in a row (a failed reply) are fine: the engine merges
 * same-role neighbours and drops a leading model turn itself.
 */
internal fun chatHistoryTurns(history: List<SavedMessage>): JSONArray {
    val usable = history.mapNotNull { message ->
        val role = when (message.who) {
            SavedMessage.USER -> "user"
            SavedMessage.AGENT -> "model"
            else -> return@mapNotNull null
        }
        // The Node API refuses a user turn over 8000 characters.
        if (message.text.isBlank()) {
            null
        } else {
            role to
                (if (role == "user") message.text.take(CHAT_USER_TURN_MAX_CHARS) else message.text)
        }
    }
    val kept = ArrayDeque<Pair<String, String>>()
    var chars = 0
    for (turn in usable.asReversed()) {
        if (kept.size >= CHAT_HISTORY_MAX_TURNS) break
        if (chars + turn.second.length > CHAT_HISTORY_MAX_CHARS) break
        chars += turn.second.length
        kept.addFirst(turn)
    }
    val array = JSONArray()
    kept.forEach { (role, text) -> array.put(JSONObject().put("role", role).put("text", text)) }
    return array
}

/**
 * The turns the user saw before [text], for the next Dua AI request.
 *
 * [transcript] is the thread as it is in the store when the reply starts.
 * - A normal send ([alreadyRecorded] = false) reads the store BEFORE the new
 *   user bubble is appended, so nothing needs dropping.
 * - A Retry ([alreadyRecorded] = true) finds the failed user bubble already at
 *   the end; it is dropped here so the engine never gets that turn twice.
 * - Agent messages whose text is [skipAgentText] (the offline canned reply)
 *   were never a real answer, so they are left out.
 */
internal fun chatHistoryBefore(
    transcript: List<SavedMessage>,
    text: String,
    alreadyRecorded: Boolean,
    skipAgentText: String? = null
): List<SavedMessage> {
    val last = transcript.lastOrNull()
    val prior = if (alreadyRecorded && last != null && last.who == SavedMessage.USER && last.text == text) {
        transcript.dropLast(1)
    } else {
        transcript
    }
    return if (skipAgentText == null) {
        prior
    } else {
        prior.filterNot { it.who == SavedMessage.AGENT && it.text == skipAgentText }
    }
}

/**
 * Skill ids in a deterministic sorted order so the request body stays comparable.
 */
private fun skillIds(enabled: Set<String>): JSONArray = JSONArray().apply { enabled.sorted().forEach { put(it) } }

private val TEAM_STEP_STATUSES = setOf("done", "failed", "skipped")

/**
 * Reads one chat reply, SSE or plain JSON, line by line.
 *
 * SSE lines of the form `data: {"type":"text","delta":"..."}` are concatenated.
 * `delta` is the field the servers actually send (see the backend's
 * `apps/api/src/core/sse.mjs` wire-format comment and the engine's
 * `app.py` `sse({"type": "text", "delta": ...})`). `text` is still accepted as a
 * fallback so an older server that used that key keeps working.
 *
 * Errors: an `event: error` block, a `{"type":"error",...}` payload, or a
 * payload with no `type` but an `error` field all become [error]
 * (see [streamErrorOf]). After the first error the rest of the stream is
 * ignored.
 *
 * A body with no `data:` line is the server answering with plain JSON instead
 * of SSE (`{"text":"..."}` or `{"error":"..."}`); [finish] parses that same
 * body. Nothing here ever sends a request.
 * Team `team_plan` and `team_step` events become keyed progress events for the
 * live Thought card; malformed items are ignored.
 */
internal class ChatStreamParser(
    private val onText: (agentId: String?, agentName: String?, delta: String) -> Unit = { _, _, _ -> },
    private val onAgentDone: (agentId: String?, agentName: String?) -> Unit = { _, _ -> },
    private val onProgress: (ChatProgressEvent) -> Unit = {},
    private val onApproval: (PendingAgentApproval) -> Unit = {},
    private val onSuggestion: (AgentSuggestion) -> Unit = {},
    private val onMemoryFact: (String) -> Unit = {},
    private val onThinking: (agentId: String?, agentName: String?, delta: String) -> Unit = { _, _, _ -> },
    private val onSpaceSaved: (SpaceSavedEvent) -> Unit = {},
    private val onReplySuggestions: (List<String>) -> Unit = {},
    private val onChannelRuleSaved: (rule: String) -> Unit = {},
    private val onAgentSelected: (agentId: String, agentName: String) -> Unit = { _, _ -> },
    private val onAnsweredBy: (agentId: String?, answeredBy: AnsweredBy) -> Unit = { _, _ -> }
) {
    /** The server's error, once one arrived. */
    var error: ApiError? = null
        private set

    private val text = StringBuilder()
    private val plainBody = StringBuilder()
    private var sawData = false
    private var sawDone = false
    private var sawApproval = false
    private var event: String? = null
    private val teamPlanLabels = mutableMapOf<String, String>()

    fun accept(rawLine: String) {
        if (error != null) return
        val line = rawLine.trim()
        when {
            line.isEmpty() -> {
                // A blank line ends an SSE event block.
                event = null
                if (!sawData) plainBody.append('\n')
            }

            line.startsWith(":") -> Unit // heartbeat / comment

            line.startsWith("event:") -> event = line.removePrefix("event:").trim()

            line.startsWith("data:") -> {
                sawData = true
                onData(line.removePrefix("data:").trim())
            }

            !sawData && plainBody.length < PLAIN_BODY_MAX_CHARS -> plainBody.append(line).append('\n')
        }
    }

    private fun onData(payload: String) {
        if (payload.isEmpty()) return
        if (payload == "[DONE]") {
            sawDone = true
            return
        }
        val obj = runCatching { JSONObject(payload) }.getOrNull()
        if (obj == null) {
            // `event: error` with a plain-text body: still an error.
            if (event == "error") error = streamErrorOf(JSONObject().put("message", payload))
            return
        }
        val declared = obj.optString("type")
        val type = when {
            declared == "error" || event == "error" -> "error"
            declared.isEmpty() && obj.has("error") && !obj.isNull("error") -> "error"
            declared.isEmpty() -> event.orEmpty()
            else -> declared
        }
        val agentId = obj.optNonBlankString("agentId")
        val agentName = obj.optNonBlankString("agentName")
        when (type) {
            "text" -> {
                val delta = obj.optString("delta").ifEmpty { obj.optString("text") }
                if (delta.isNotEmpty()) {
                    text.append(delta)
                    onText(agentId, agentName, delta)
                }
            }

            // A thought summary: shown in the Thought card, never added to the answer.
            "thinking" -> {
                val delta = obj.optString("delta").ifEmpty { obj.optString("text") }
                if (delta.isNotEmpty()) onThinking(agentId, agentName, delta)
            }

            "progress" -> {
                val label = obj.optString("label").trim()
                if (label.isNotEmpty()) {
                    val step = obj.optString("step").trim()
                    val state = obj.optString("state").trim().ifEmpty { "active" }
                    onProgress(ChatProgressEvent(step = step, label = label, state = state))
                }
            }

            "team_plan" -> parseTeamPlan(obj)

            "team_step" -> parseTeamStep(obj)

            "approval" -> parseApprovalEvent(obj)?.let { approval ->
                sawApproval = true
                onApproval(approval)
            }

            "agent_suggestion" -> {
                if (agentId != null && agentName != null) {
                    onSuggestion(
                        AgentSuggestion(agentId, agentName, obj.optString("reason").trim().take(SUGGESTION_REASON_MAX))
                    )
                }
            }

            "agent_selected" -> if (agentId != null && agentName != null) onAgentSelected(agentId, agentName)

            "memory" -> obj.optString("fact").trim().take(MEMORY_FACT_MAX).takeIf { it.isNotEmpty() }?.let(onMemoryFact)

            "space_artifact_saved", "space_memory_saved" -> parseSpaceSaved(type, obj)?.let(onSpaceSaved)

            "channel_rule_saved" -> if (obj.optString("id").isNotBlank()) {
                obj.optTrimmedString("rule")?.take(CHANNEL_RULE_SHOWN_MAX)?.let(onChannelRuleSaved)
            }

            "reply_suggestions" -> parseReplySuggestions(obj).takeIf { it.isNotEmpty() }?.let(onReplySuggestions)

            "answered_by" -> parseAnsweredBy(obj)?.let { onAnsweredBy(agentId, it) }

            "agent_done" -> onAgentDone(agentId, agentName)

            "done" -> {
                sawDone = true
                onAgentDone(agentId, agentName)
            }

            "error" -> error = streamErrorOf(obj)
        }
    }

    private fun parseTeamPlan(obj: JSONObject) {
        if (obj.teamString("route") !in setOf("single", "team")) return
        val plan = obj.optJSONArray("plan") ?: return
        for (index in 0 until plan.length()) {
            val item = plan.optJSONObject(index) ?: continue
            val agentId = item.teamString("agentId") ?: continue
            val agentName = item.teamString("agentName") ?: continue
            val task = item.teamString("task") ?: continue
            val label = "$agentName: ${task.take(120)}"
            teamPlanLabels[agentId] = label
            onProgress(ChatProgressEvent(step = "team:$agentId", label = label, state = "active"))
        }
    }

    private fun parseTeamStep(obj: JSONObject) {
        val agentId = obj.teamString("agentId") ?: return
        if (obj.teamString("agentName") == null) return
        val state = obj.teamString("status")?.takeIf { it in TEAM_STEP_STATUSES } ?: return
        val label = teamPlanLabels[agentId] ?: return
        onProgress(ChatProgressEvent(step = "team:$agentId", label = label, state = state))
    }

    private fun JSONObject.teamString(key: String): String? = if (opt(key) is String) optTrimmedString(key) else null

    /* A Space save event with a usable id, else null (nothing to confirm). */

    /** At most three distinct, trimmed, single-line quick replies of at most 40 characters. */
    private fun parseReplySuggestions(obj: JSONObject): List<String> {
        val raw = obj.optJSONArray("replies") ?: return emptyList()
        val replies = mutableListOf<String>()
        for (i in 0 until raw.length()) {
            val value = raw.opt(i) as? String ?: continue
            val text = value.split(Regex("\\s+")).filter { it.isNotEmpty() }.joinToString(" ")
            if (text.isEmpty() || text.length > REPLY_SUGGESTION_LENGTH_MAX) continue
            if (replies.any { it.equals(text, ignoreCase = true) }) continue
            replies += text
            if (replies.size == REPLY_SUGGESTIONS_MAX) break
        }
        return replies
    }

    /** Null for a kind this app does not know, or sub-agents without a name: no label is better than a wrong one. */
    private fun parseAnsweredBy(obj: JSONObject): AnsweredBy? = when (obj.optString("kind")) {
        "normal" -> AnsweredBy.Normal

        "agent" -> AnsweredBy.Agent

        "sub_agents" -> {
            val raw = obj.optJSONArray("agents") ?: JSONArray()
            (0 until raw.length())
                .mapNotNull { (raw.opt(it) as? String)?.trim()?.take(ANSWERED_BY_NAME_MAX)?.ifEmpty { null } }
                .takeIf { it.isNotEmpty() }
                ?.let { AnsweredBy.SubAgents(it) }
        }

        else -> null
    }

    private fun parseSpaceSaved(type: String, obj: JSONObject): SpaceSavedEvent? {
        val id = obj.optTrimmedString("id") ?: return null
        return SpaceSavedEvent(
            target = if (type ==
                "space_artifact_saved"
            ) {
                SpaceSavedEvent.Target.Artifact
            } else {
                SpaceSavedEvent.Target.Memory
            },
            id = id,
            title = obj.optTrimmedString("title_or_topic").orEmpty().take(SPACE_SAVED_TITLE_MAX),
            kind = obj.optTrimmedString("kind").orEmpty()
        )
    }

    private fun parseApprovalEvent(obj: JSONObject): PendingAgentApproval? {
        val id = obj.optString("id").trim()
        val title = obj.optString("title").trim()
        if (id.isEmpty() || title.isEmpty()) return null
        val tool = obj.optString("tool").trim()
        val detailsArray = obj.optJSONArray("details")
        val details = buildList {
            if (detailsArray != null) {
                for (index in 0 until minOf(detailsArray.length(), MAX_APPROVAL_DETAIL_LINES)) {
                    val item = detailsArray.optString(index).trim()
                    if (item.isNotEmpty()) add(item)
                }
            }
        }
        val expiresIn = obj.optInt("expiresIn", DEFAULT_APPROVAL_EXPIRES_S).coerceAtLeast(0)
        val diff = if (obj.has("diff") && !obj.isNull("diff")) {
            obj.optString("diff").takeIf { it.isNotEmpty() }
        } else {
            null
        }
        val diffTruncated = obj.optBoolean("diffTruncated", false)
        return PendingAgentApproval(
            id = id,
            tool = tool,
            title = title,
            details = details,
            expiresInSeconds = expiresIn,
            diff = diff,
            diffTruncated = diffTruncated
        )
    }

    /**
     * The whole reply, or a throw.
     *
     * - a server error event: that [ApiError] (partial text stays shown);
     * - no `data:` line: the same body parsed as plain JSON;
     * - SSE with no answer text (and no approval card): [ChatReplyException]
     *   `EMPTY_REPLY`, never an empty success.
     */
    fun finish(): String {
        error?.let { throw it }
        if (!sawData) {
            val reply = plainReply(plainBody.toString())
            onText(null, null, reply)
            onAgentDone(null, null)
            return reply
        }
        if (text.isEmpty() && !sawApproval) throw ChatReplyException(ChatReplyException.Reason.EMPTY_REPLY)
        return text.toString()
    }

    /** A non-SSE body: `{"text":"..."}`, or `{"error":"..."}` from the server. */
    private fun plainReply(body: String): String {
        val trimmed = body.trim()
        if (trimmed.isEmpty()) throw ChatReplyException(ChatReplyException.Reason.EMPTY_REPLY)
        val obj = runCatching { JSONObject(trimmed) }.getOrNull()
            ?: throw ApiError.forMalformedResponse("Chat request")
        if (obj.optString("type") == "error" || (obj.has("error") && !obj.isNull("error"))) {
            throw streamErrorOf(obj)
        }
        val reply = obj.optString("text")
        if (reply.isBlank()) throw ChatReplyException(ChatReplyException.Reason.EMPTY_REPLY)
        return reply
    }

    private companion object {
        /** A plain JSON reply larger than this is not a chat reply. */
        const val PLAIN_BODY_MAX_CHARS = 1_000_000

        /** Most quick replies kept, and the longest one; the engine caps them at 3 and 40 too. */
        const val REPLY_SUGGESTIONS_MAX = 3
        const val REPLY_SUGGESTION_LENGTH_MAX = 40

        /** Longest suggestion reason kept; the engine caps it at 160 too. */
        const val SUGGESTION_REASON_MAX = 160

        /** Longest proposed memory fact kept; the engine's `remember` caps it at 200 too. */
        const val MEMORY_FACT_MAX = 200

        /** Longest sub-agent name kept for the reply's label. */
        const val ANSWERED_BY_NAME_MAX = 100

        /** Longest Space save title kept for the chat chip. */
        const val SPACE_SAVED_TITLE_MAX = 200

        /** The longest saved channel rule the "Rule saved" line shows. */
        const val CHANNEL_RULE_SHOWN_MAX = 120
    }
}

/**
 * Reads an agent reply from a whole response body (see [ChatStreamParser]).
 * A body with no `data:` line is treated as a plain `{"text":"..."}` JSON
 * response, which is what the engine returns when streaming did not happen.
 */
internal fun parseAgentReply(body: String): String {
    val parser = ChatStreamParser()
    body.lineSequence().forEach(parser::accept)
    return parser.finish()
}

/**
 * Turns a server `event: error` into an [ApiError] the chat screen can show.
 *
 * Both servers send `{"type":"error","message":"...","status":502}` (Node:
 * `apps/api/src/core/sse.mjs`, `providers.mjs`; engine: `chat/routes.py`).
 * `error` is accepted as a fallback key, as a string or as an object with its
 * own `message`. The message goes through [safeChatErrorMessage]; an unsafe or
 * missing one falls back to the curated sentence for the status. The `code`
 * goes along, so a `token_limit` error is not retryable.
 */
internal fun streamErrorOf(event: JSONObject): ApiError {
    val nested = event.optJSONObject("error")?.optString("message")
    val candidates = listOfNotNull(
        event.optString("message"),
        nested,
        if (nested == null) event.optString("error") else null
    )
    val code = event.optNonBlankString("code")
    val message = candidates.firstNotNullOfOrNull { safeChatErrorMessage(ApiError.oneLineLimitMessage(it, code)) }
    val status = event.optInt("status", 0).takeIf { it in 400..599 }
    return if (status != null) {
        ApiError.forStatus(status, "Chat request", message, code)
    } else {
        ApiError.forMalformedResponse("Chat request", message)
    }
}

/** A server error message shown in the chat is cut to this many characters. */
internal const val CHAT_ERROR_MESSAGE_MAX_CHARS = 160

private val STACK_TRACE_HINTS = listOf(
    Regex("Traceback \\(most recent call last\\)"),
    Regex("\\bat [\\w$.<>]+\\("), // JVM / JS frame: `at foo.Bar(`
    Regex("File \"[^\"]*\", line \\d+"), // Python frame
    Regex("\\.(kt|java|py|js|mjs|ts):\\d+"),
    Regex("\\b\\w*(Exception|Error)\\s*:"), // `ValueError: ...`, `java.io.IOException: ...`
    Regex("node_modules|site-packages")
)

private val SECRET_HINTS = listOf(
    Regex("(?i)\\bbearer\\s+\\S+"),
    Regex("(?i)\\b(api[_-]?key|access[_-]?token|refresh[_-]?token|token|secret|password|authorization)\\s*[=:]"),
    Regex("eyJ[\\w-]{8,}\\.[\\w-]{8,}"), // JWT
    Regex("\\b(sk|pk|rk|ghp|gho|ghs|ghu|github_pat|xox[abprs])[-_][A-Za-z0-9_-]{8,}"),
    Regex("\\bAIza[0-9A-Za-z_-]{20,}"),
    Regex("[A-Za-z0-9+/_=-]{32,}") // any long opaque key-like run
)

/**
 * A server error message that is safe to put in a chat bubble, or null.
 *
 * Rejected (so the caller uses its curated sentence instead): blank, the
 * literal `null`, multi-line text, anything that looks like a stack trace,
 * and anything that looks like a token or key. A long message is cut to
 * [CHAT_ERROR_MESSAGE_MAX_CHARS] with an ellipsis.
 */
internal fun safeChatErrorMessage(raw: String?): String? {
    val text = raw?.trim() ?: return null
    if (text.isEmpty() || text == "null") return null
    if (text.any { it == '\n' || it == '\r' || it == '\t' }) return null
    if (STACK_TRACE_HINTS.any { it.containsMatchIn(text) }) return null
    if (SECRET_HINTS.any { it.containsMatchIn(text) }) return null
    return if (text.length > CHAT_ERROR_MESSAGE_MAX_CHARS) {
        text.take(CHAT_ERROR_MESSAGE_MAX_CHARS - 1).trimEnd() + "\u2026"
    } else {
        text
    }
}

/**
 * This error with a message that passed [safeChatErrorMessage]. An HTTP error
 * body that fails the check is replaced by the curated sentence for the same
 * status, so the chat never renders a raw trace or a token.
 */
internal fun ApiError.scrubbedForChat(): ApiError {
    if (safeChatErrorMessage(userMessage) == userMessage) return this
    val curated = status?.let { ApiError.forStatus(it, "Chat request", serverCode = code).userMessage }
        ?: if (timedOut) {
            ApiError.forReadTimeout("Chat request").userMessage
        } else {
            ApiError.forNetworkFailure("Chat request").userMessage
        }
    return copy(userMessage = curated)
}

/**
 * Reads `{"text":"..."}`. A body that is not that object is a malformed reply.
 *
 * Same rules as `ChatStreamParser.plainReply`: a 200 that carries
 * `{"error":"..."}` is the server's error, not an empty answer, and a reply
 * with no text is [ChatReplyException.Reason.EMPTY_REPLY]. Returning "" used
 * to put an empty agent bubble in the thread with no error and no Retry.
 */
private fun plainChatText(body: String): String {
    val trimmed = body.trim()
    if (trimmed.isEmpty()) throw ApiError.forMalformedResponse("Chat request")
    val obj = try {
        JSONObject(trimmed)
    } catch (e: org.json.JSONException) {
        throw ApiError.forMalformedResponse("Chat request")
    }
    if (obj.optString("type") == "error" || (obj.has("error") && !obj.isNull("error"))) {
        throw streamErrorOf(obj)
    }
    val reply = obj.optString("text")
    if (reply.isBlank()) throw ChatReplyException(ChatReplyException.Reason.EMPTY_REPLY)
    return reply
}
