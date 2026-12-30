package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.core.common.nowLabel
import ai.duagenai.design.core.data.ChatTranscriptStore
import ai.duagenai.design.core.model.AnsweredBy
import ai.duagenai.design.core.model.SavedMessage

/**
 * The reply being streamed into this thread, held outside the transcript until it is committed.
 *
 * Extracted from [ChatViewModel] without changing behavior or locking semantics.
 */
internal class ChatStreamingDraft(
    private val chatId: String,
    private val transcriptStore: ChatTranscriptStore,
    private val fallbackMessages: () -> List<SavedMessage>,
    private val updateState: ((ChatUiState) -> ChatUiState) -> Unit,
    private val currentStreamingMessage: () -> SavedMessage?,
    private val syncMessages: () -> Unit,
) {
    /** Synchronizes the in-flight streaming draft buffers across IO and Main threads. */
    private val streamingDraftLock = Any()
    private val streamingDraftText = StringBuilder()
    private val streamingDraftThinking = StringBuilder()
    private var streamingDraftLocalId: String? = null
    private var streamingDraftAgentId: String? = null
    private var streamingDraftAgentName: String? = null
    private var streamingDraftTime: String = ""
    private var streamingDraftSentAtMs: Long? = null
    private var streamingDraftAnsweredBy: AnsweredBy? = null
    private var clearedDuringTurn = false

    /** [ChatStreamBuffer.onFlushText]: appends a text delta, committing the previous agent's draft on a switch. */
    fun onFlushText(
        agentId: String?,
        agentName: String?,
        delta: String,
        initialThinking: String,
    ) {
        var previousCommitted: SavedMessage? = null
        var nextDraft: SavedMessage? = null
        synchronized(streamingDraftLock) {
            if (!clearedDuringTurn) {
                if (streamingDraftLocalId != null && streamingDraftAgentId != agentId) {
                    previousCommitted = buildStreamingDraftLocked()
                    clearStreamingDraftLocked()
                }
                if (streamingDraftLocalId == null) {
                    streamingDraftLocalId =
                        java.util.UUID
                            .randomUUID()
                            .toString()
                    streamingDraftAgentId = agentId
                    streamingDraftAgentName = agentName
                    streamingDraftTime = nowLabel()
                    streamingDraftSentAtMs = System.currentTimeMillis()
                    streamingDraftAnsweredBy = null
                    streamingDraftText.setLength(0)
                    streamingDraftThinking.setLength(0)
                    if (initialThinking.isNotEmpty()) {
                        streamingDraftThinking.append(initialThinking)
                    }
                }
                streamingDraftText.append(delta)
                if (previousCommitted != null) {
                    nextDraft = buildStreamingDraftLocked()
                }
            }
        }
        previousCommitted?.let { committed ->
            transcriptStore.append(chatId, committed)
            val updatedMessages = transcriptStore.threads.value[chatId] ?: fallbackMessages()
            updateState { state ->
                state.copy(messages = updatedMessages, streamingMessage = nextDraft)
            }
        }
    }

    /** [ChatStreamBuffer.onFlushReplyThinking]: appends a thought delta to the draft, or to the store. */
    fun onFlushReplyThinking(
        delta: String,
        agentId: String?,
    ) {
        var fallbackToStore = false
        synchronized(streamingDraftLock) {
            if (!clearedDuringTurn) {
                if (streamingDraftLocalId != null) {
                    if (streamingDraftAgentId == agentId) {
                        streamingDraftThinking.append(delta)
                    }
                } else {
                    fallbackToStore = true
                }
            }
        }
        if (fallbackToStore) {
            transcriptStore.appendThinking(chatId, delta, agentId)
            syncMessages()
        }
    }

    private fun buildStreamingDraftLocked(): SavedMessage =
        SavedMessage(
            who = SavedMessage.AGENT,
            text = streamingDraftText.toString(),
            time = streamingDraftTime,
            agentId = streamingDraftAgentId,
            agentName = streamingDraftAgentName,
            thinking = streamingDraftThinking.toString(),
            localId = requireNotNull(streamingDraftLocalId),
            answeredBy = streamingDraftAnsweredBy,
            sentAtMs = streamingDraftSentAtMs,
        )

    private fun clearStreamingDraftLocked() {
        streamingDraftLocalId = null
        streamingDraftAgentId = null
        streamingDraftAgentName = null
        streamingDraftTime = ""
        streamingDraftSentAtMs = null
        streamingDraftAnsweredBy = null
        streamingDraftText.setLength(0)
        streamingDraftThinking.setLength(0)
    }

    private fun snapshotStreamingDraft(): SavedMessage? =
        synchronized(streamingDraftLock) {
            if (clearedDuringTurn || streamingDraftLocalId == null) null else buildStreamingDraftLocked()
        }

    fun publishStreamingDraft() {
        val draft = snapshotStreamingDraft()
        updateState { state ->
            if (state.streamingMessage == draft) state else state.copy(streamingMessage = draft)
        }
    }

    fun commitStreamingDraft() {
        val committed =
            synchronized(streamingDraftLock) {
                if (clearedDuringTurn || streamingDraftLocalId == null) {
                    clearStreamingDraftLocked()
                    null
                } else {
                    buildStreamingDraftLocked().also { clearStreamingDraftLocked() }
                }
            }
        if (committed != null) {
            transcriptStore.append(chatId, committed)
            val updatedMessages = transcriptStore.threads.value[chatId] ?: fallbackMessages()
            updateState { state ->
                if (state.messages === updatedMessages && state.streamingMessage == null) {
                    state
                } else {
                    state.copy(messages = updatedMessages, streamingMessage = null)
                }
            }
        } else if (currentStreamingMessage() != null) {
            updateState { state ->
                if (state.streamingMessage == null) state else state.copy(streamingMessage = null)
            }
        }
    }

    fun discardStreamingDraft(markCleared: Boolean = false) {
        synchronized(streamingDraftLock) {
            if (markCleared) clearedDuringTurn = true
            clearStreamingDraftLocked()
        }
        updateState { state ->
            if (state.streamingMessage == null) state else state.copy(streamingMessage = null)
        }
    }

    fun applyAnsweredBy(
        agentId: String?,
        answeredBy: AnsweredBy,
    ) {
        var updatedDraft: SavedMessage? = null
        val handledInDraft =
            synchronized(streamingDraftLock) {
                if (!clearedDuringTurn && streamingDraftLocalId != null && streamingDraftAgentId == agentId) {
                    streamingDraftAnsweredBy = answeredBy
                    updatedDraft = buildStreamingDraftLocked()
                    true
                } else {
                    false
                }
            }
        if (handledInDraft) {
            updateState { state ->
                if (state.streamingMessage == updatedDraft) state else state.copy(streamingMessage = updatedDraft)
            }
        } else {
            transcriptStore.setAnsweredBy(chatId, agentId, answeredBy)
        }
    }

    /** A new turn starts: the thread is no longer marked cleared and any old draft is dropped. */
    fun beginTurn() {
        synchronized(streamingDraftLock) {
            clearedDuringTurn = false
            clearStreamingDraftLocked()
        }
    }

    /** True when the thread was cleared while this turn was streaming. */
    fun wasClearedDuringTurn(): Boolean = synchronized(streamingDraftLock) { clearedDuringTurn }
}
