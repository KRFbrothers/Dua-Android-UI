package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.core.common.AGENT_CHAT_PREFIX
import ai.duagenai.design.core.data.ChatDataSource
import ai.duagenai.design.core.data.ChatTranscriptStore
import ai.duagenai.design.core.data.ConversationsDataSource
import ai.duagenai.design.core.data.ConversationsRepository
import ai.duagenai.design.core.data.ConversationsUiState
import ai.duagenai.design.core.data.OFFICIAL_AGENT_ID
import ai.duagenai.design.core.data.isNewDuaChatId
import ai.duagenai.design.core.data.isOfficialAgentId
import ai.duagenai.design.core.data.serverConversationId
import ai.duagenai.design.core.model.ConversationItem
import ai.duagenai.design.core.model.SavedMessage
import ai.duagenai.design.core.network.ApiError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

/**
 * History loading, the thread's server conversation (lookup and creation), the post-stream
 * server-id backfill, and Supabase Realtime refreshes.
 *
 * Extracted from [ChatViewModel] without changing behavior or cancellation semantics.
 */
internal class ChatHistorySync(
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
    private val chatId: String,
    private val transcriptStore: ChatTranscriptStore,
    private val strings: ChatStrings,
    private val chatDataSource: ChatDataSource?,
    private val conversationsSource: ConversationsDataSource?,
    private val conversationsRepository: ConversationsRepository?,
    private val sessionToken: () -> String?,
    private val conversations: () -> ConversationsDataSource,
    private val isOfficialAgent: () -> Boolean,
    private val isNewThread: () -> Boolean,
    /** The owner's agent an `agent_<uuid>` chat is with. */
    private val agentId: String?,
    private val chatTitle: () -> String,
    private val activeServerConversationId: () -> String?,
    private val savedConversationId: () -> String?,
    private val setSavedConversationId: (String?) -> Unit,
    private val onConversationSaved: () -> Unit,
    private val currentState: () -> ChatUiState,
    private val updateState: ((ChatUiState) -> ChatUiState) -> Unit,
    private val syncMessages: () -> Unit,
) {
    /** Background post-stream server message ID backfill; cancelled on new reply or clear. */
    var postStreamBackfillJob: Job? = null
        private set

    /** Active realtime sync job; cancelled and replaced when a newer event arrives for this thread. */
    private var realtimeRefreshJob: Job? = null

    /**
     * A realtime event that arrived while [postStreamBackfillJob] was still running. It is
     * replayed once the backfill has merged server IDs and hidden Regenerate's replaced rows.
     */
    private var pendingRealtimeRefresh = false
    private var pendingRealtimeConversationId: String? = null

    /** Decoupled message feedback lookup triggered after history loads. */
    private var feedbackJob: Job? = null

    fun reloadHistory() {
        if (currentState().isLoadingHistory) return
        if (sessionToken() != null && isOfficialAgent() &&
            (chatDataSource == null || conversationsSource != null)
        ) {
            // Dua AI: reload the saved thread from its server conversation.
            loadHistory(
                serverIdOf = { duaAiConversation(create = false) },
                // The row exists, so the next send can carry its id.
                onFetched = { serverId -> setSavedConversationId(serverId) },
            )
        } else if (sessionToken() != null && !isOfficialAgent() && serverConversationId(chatId) != null) {
            // A local `dua-<uuid>` / `group_<uuid>` thread reads its server UUID.
            loadHistory(
                serverIdOf = { serverConversationId(chatId) },
                // The row exists, so the next send can carry its id.
                onFetched = { serverId -> if (serverId != chatId) setSavedConversationId(serverId) },
            )
        }
    }

    private fun loadHistory(
        serverIdOf: suspend () -> String?,
        onFetched: (String) -> Unit = {},
    ) {
        scope.launch {
            updateState { it.copy(isLoadingHistory = !isNewThread(), historyLoadFailed = false) }
            try {
                val serverId = serverIdOf() ?: return@launch
                val (saved, pins) =
                    coroutineScope {
                        val messagesDeferred = async(ioDispatcher) { conversations().fetchMessages(serverId) }
                        val pinsDeferred =
                            async(ioDispatcher) {
                                runCatching { conversations().fetchPinnedMessages(serverId) }
                                    .onFailure { if (it is CancellationException) throw it }
                                    .getOrDefault(emptyList())
                            }
                        messagesDeferred.await() to pinsDeferred.await()
                    }
                val pinIds = pins.mapNotNull { it.serverId }.toSet()
                val enriched =
                    if (pinIds.isEmpty()) {
                        saved
                    } else {
                        saved.map { msg ->
                            if (msg.serverId != null && msg.serverId in pinIds) msg.copy(pinned = true) else msg
                        }
                    }
                onFetched(serverId)
                // Not `ensure`: the thread was already seeded, so `ensure`
                // would drop the fetched history.
                if (enriched.isNotEmpty()) transcriptStore.replaceIfEmpty(chatId, enriched)
                // The chat may have been left while a reply was on its way: the
                // phone's copy then ends at the question. Not during a new turn.
                if (!currentState().isStreaming) transcriptStore.addMissedMessages(chatId, enriched)
                val syncedIds =
                    buildSet(saved.size) {
                        for (msg in saved) {
                            val id = msg.serverId
                            if (!id.isNullOrBlank()) add(id)
                        }
                    }
                transcriptStore.syncPinnedMessages(chatId, pinnedIds = pinIds, syncedIds = syncedIds)
                syncMessages()
                updateState { it.copy(pinnedMessages = pins) }
                val latestAgentMsgId = saved.lastOrNull { it.who == SavedMessage.AGENT }?.serverId
                if (!latestAgentMsgId.isNullOrBlank()) {
                    feedbackJob?.cancel()
                    feedbackJob =
                        scope.launch {
                            val existingRating =
                                runCatching {
                                    withContext(ioDispatcher) { conversations().fetchMessageFeedback(latestAgentMsgId) }
                                }.onFailure { if (it is CancellationException) throw it }.getOrNull()
                            if (existingRating != null) {
                                updateState {
                                    it.copy(feedbackRatings = it.feedbackRatings + (latestAgentMsgId to existingRating))
                                }
                            }
                        }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // A 404 is a thread that was never saved: it really is empty.
                val neverSaved = (e as? ApiError)?.status == 404
                updateState { it.copy(historyLoadFailed = !isNewThread() && !neverSaved) }
            } finally {
                updateState { it.copy(isLoadingHistory = false) }
            }
        }
    }

    /**
     * The server conversation of the one Dua AI thread: the owner's existing
     * `dua-ai` conversation, or (when [create]) a new one. Its UUID goes to
     * the engine as `conversation_id`, which makes the engine save the turn in
     * `dua_messages`. With [create], null on any failure: the chat still works,
     * the turn is just not saved. Without it a failed lookup is thrown, so it is
     * not mistaken for "no conversation".
     */
    private suspend fun findOrCreateDuaAiConversation(create: Boolean): String? =
        try {
            savedConversationId()?.takeIf { serverConversationId(it) == it }?.let { return it }
            val cached =
                (conversationsRepository?.state?.value as? ConversationsUiState.Loaded)
                    ?.conversations
                    ?.firstOrNull { isOfficialAgentId(it.agentId) && serverConversationId(it.id) == it.id }
            if (cached != null) {
                serverConversationId(cached.id)?.also { setSavedConversationId(it) }?.let { return it }
            }
            val found =
                withContext(ioDispatcher) {
                    val conversations = conversations()
                    conversations
                        .fetch(null as String?)
                        .firstOrNull { isOfficialAgentId(it.agentId) && serverConversationId(it.id) == it.id }
                        ?.let { it to false }
                        ?: if (create) {
                            conversations.add(
                                ConversationItem(
                                    id =
                                        java.util.UUID
                                            .randomUUID()
                                            .toString(),
                                    title =
                                        chatTitle().trim().take(200).ifBlank {
                                            strings.defaultConversationTitle
                                        },
                                    agentId = OFFICIAL_AGENT_ID,
                                ),
                            ) to true
                        } else {
                            null
                        }
                }
            found?.let { (item, created) ->
                serverConversationId(item.id)?.also {
                    setSavedConversationId(it)
                    if (created) onConversationSaved()
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!create) throw e
            null
        }

    suspend fun duaAiConversation(create: Boolean): String? {
        // A Dua AI conversation opened from History already is its server row.
        serverConversationId(chatId)?.takeIf { it == chatId }?.let {
            setSavedConversationId(it)
            return it
        }
        // A new Dua thread (`dua-<uuid>`) keeps its own conversation, never
        // the oldest Dua AI one.
        if (isNewDuaChatId(chatId)) return newDuaThreadConversation(create)
        return findOrCreateDuaAiConversation(create)
    }

    /**
     * The server conversation of a new Dua thread, saved under the UUID in its
     * `dua-<uuid>` id with agent `dua-ai`. Without [create] it only names that
     * UUID, so History can load a row that may exist; the next send creates
     * it (idempotent: the backend returns the existing row for a repeated id).
     */
    private suspend fun newDuaThreadConversation(create: Boolean): String? {
        if (!create) return serverConversationId(chatId)
        return try {
            val stored =
                withContext(ioDispatcher) {
                    conversations().add(
                        ConversationItem(
                            id = chatId,
                            title = chatTitle().trim().take(200).ifBlank { strings.defaultConversationTitle },
                            agentId = OFFICIAL_AGENT_ID,
                        ),
                    )
                }
            serverConversationId(stored.id)?.also {
                setSavedConversationId(it)
                onConversationSaved()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Creates this thread's server conversation (idempotent: the backend
     * returns the existing row for a repeated id) and returns its UUID, or
     * null when the thread has no server id or the save failed.
     */
    suspend fun ensureServerConversation(): String? {
        if (isOfficialAgent()) return duaAiConversation(create = true)
        val localId = serverConversationId(chatId) ?: return null
        if (localId == chatId) return null
        // Without its agent the row would be saved as somebody else's chat.
        val chatAgentId = if (chatId.startsWith(AGENT_CHAT_PREFIX)) agentId ?: return null else OFFICIAL_AGENT_ID
        return try {
            val stored =
                withContext(ioDispatcher) {
                    conversations().add(
                        ConversationItem(
                            id = chatId,
                            title = chatTitle().trim().take(200).ifBlank { strings.defaultConversationTitle },
                            agentId = chatAgentId,
                        ),
                    )
                }
            serverConversationId(stored.id)?.also {
                setSavedConversationId(it)
                onConversationSaved()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    fun refreshFromRealtime(targetConversationId: String?) {
        val convId = activeServerConversationId() ?: return
        if (!targetConversationId.isNullOrBlank() && !targetConversationId.equals(convId, ignoreCase = true)) return
        if (sessionToken() == null || currentState().isStreaming) return
        // Between the end of a reply and the end of its backfill the replaced rows of a
        // Regenerate are not hidden yet, so a merge now could add them back. Replay later.
        if (postStreamBackfillJob?.isActive == true) {
            pendingRealtimeRefresh = true
            pendingRealtimeConversationId = targetConversationId
            return
        }
        realtimeRefreshJob?.cancel()
        realtimeRefreshJob =
            scope.launch {
                try {
                    val (remote, pins) =
                        coroutineScope {
                            val messagesDeferred = async(ioDispatcher) { conversations().fetchMessages(convId) }
                            val pinsDeferred =
                                async(ioDispatcher) {
                                    runCatching { conversations().fetchPinnedMessages(convId) }
                                        .onFailure { if (it is CancellationException) throw it }
                                        .getOrNull()
                                }
                            messagesDeferred.await() to pinsDeferred.await()
                        }
                    transcriptStore.mergeRealtimeMessages(chatId, remote)
                    if (pins != null) {
                        val pinIds = pins.mapNotNull { it.serverId }.toSet()
                        val syncedIds =
                            buildSet(remote.size) {
                                for (r in remote) {
                                    val id = r.serverId
                                    if (!id.isNullOrBlank()) add(id)
                                }
                            }
                        transcriptStore.syncPinnedMessages(chatId, pinnedIds = pinIds, syncedIds = syncedIds)
                        updateState { it.copy(pinnedMessages = pins) }
                    }
                    syncMessages()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                }
            }
    }

    /** Runs the one realtime refresh deferred while the post-stream backfill was running, if it is still safe. */
    private fun replayPendingRealtimeRefresh(finished: Job?) {
        if (!pendingRealtimeRefresh) return
        val target = pendingRealtimeConversationId
        pendingRealtimeRefresh = false
        pendingRealtimeConversationId = null
        // A newer backfill took over: it replays the event when it finishes.
        val active = postStreamBackfillJob
        if (active != null && active !== finished && active.isActive) {
            pendingRealtimeRefresh = true
            pendingRealtimeConversationId = target
            return
        }
        if (currentState().isStreaming) return
        if (transcriptStore.threads.value[chatId].isNullOrEmpty()) return
        refreshFromRealtime(target)
    }

    /** A new reply starts: a backfill or realtime refresh from before it must not land after it. */
    fun cancelForNewReply() {
        postStreamBackfillJob?.cancel()
        postStreamBackfillJob = null
        // A refresh started before this turn must not land after it and merge stale rows.
        realtimeRefreshJob?.cancel()
        realtimeRefreshJob = null
    }

    /** The thread was cleared: stop the backfill and any realtime refresh, and drop a deferred one. */
    fun cancelRealtimeWork() {
        postStreamBackfillJob?.cancel()
        postStreamBackfillJob = null
        realtimeRefreshJob?.cancel()
        realtimeRefreshJob = null
        pendingRealtimeRefresh = false
        pendingRealtimeConversationId = null
    }

    /** The thread was reset after a clear: stop a backfill still running. */
    fun cancelBackfill() {
        postStreamBackfillJob?.cancel()
    }

    /** After a successful streamed reply: fetch the server rows to merge their ids (and hide Regenerate's replaced rows). */
    fun startPostStreamBackfill(
        serverId: String,
        text: String,
        replacing: SavedMessage?,
    ) {
        val backfillLimit =
            if (replacing != null) {
                POST_STREAM_REPLACE_FETCH_LIMIT
            } else {
                POST_STREAM_BACKFILL_LIMIT
            }
        postStreamBackfillJob?.cancel()
        // Realtime refreshes wait for this backfill (see [refreshFromRealtime]).
        realtimeRefreshJob?.cancel()
        realtimeRefreshJob = null
        postStreamBackfillJob =
            scope.launch {
                try {
                    val saved =
                        withContext(ioDispatcher) {
                            conversations().fetchMessages(serverId, limit = backfillLimit)
                        }
                    // Cleared meanwhile (for example from the agent profile): do not bring it back.
                    if (!transcriptStore.threads.value[chatId].isNullOrEmpty()) {
                        transcriptStore.mergeServerMessageIds(chatId, saved)
                        if (replacing != null) hideReplacedRows(saved, prompt = text, replaced = replacing)
                        syncMessages()
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                } finally {
                    // This backfill is done: stop counting it as active before replaying.
                    val self = coroutineContext[Job]
                    if (postStreamBackfillJob === self) postStreamBackfillJob = null
                    replayPendingRealtimeRefresh(self)
                }
            }
    }

    /** The server saved the prompt a second time and kept the old reply: neither belongs in the open thread. */
    private fun hideReplacedRows(
        saved: List<SavedMessage>,
        prompt: String,
        replaced: SavedMessage,
    ) {
        val shown =
            transcriptStore.threads.value[chatId]
                .orEmpty()
                .mapNotNull { it.serverId }
                .toSet()
        transcriptStore.hideServerRows(
            saved
                .filter { row ->
                    row.serverId !in shown &&
                        when (row.who) {
                            SavedMessage.USER -> row.text.trim() == prompt.trim()
                            else -> row.text.trim() == replaced.text.trim()
                        }
                }.mapNotNull { it.serverId },
        )
    }

    private companion object {
        const val POST_STREAM_BACKFILL_LIMIT = 20
        const val POST_STREAM_REPLACE_FETCH_LIMIT = 200
    }
}
