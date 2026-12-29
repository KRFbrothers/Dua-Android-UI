package ai.duagenai.design.feature.chat.ui

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Frame-paced flush interval for coalescing live SSE text and thinking deltas (32–50 ms target). */
internal const val STREAM_FLUSH_INTERVAL_MS = 40L

/**
 * Coalesces incoming SSE text and thought-summary deltas across IO and Main threads and flushes
 * them in strict order on the first chunk of a turn, on agent switches, or on a frame-paced tick.
 *
 * Extracted from [ChatViewModel] without changing concurrency or ordering semantics.
 */
internal class ChatStreamBuffer(
    private val scope: CoroutineScope,
    private val isStreaming: () -> Boolean,
    private val liveCardText: () -> String,
    private val onStartReplyBubble: (bufferedLiveThinking: String) -> String,
    private val onFlushLiveThinking: (chunk: String) -> Unit,
    private val onFlushText: (agentId: String?, agentName: String?, delta: String, initialThinking: String) -> Unit,
    private val onFlushReplyThinking: (delta: String, agentId: String?) -> Unit,
    private val onTranscriptUpdated: () -> Unit,
    private val flushIntervalMs: Long = STREAM_FLUSH_INTERVAL_MS,
) {
    /** True once Dua AI's reply bubble has started; later thoughts go onto that bubble, not the live card. */
    var replyBubbleStarted: Boolean = false
        private set

    /** Synchronizes stream delta buffering and ordered flushes across IO and Main threads. */
    private val lock = Any()
    private val pendingText = StringBuilder()
    private var pendingTextAgentId: String? = null
    private var pendingTextAgentName: String? = null
    private var pendingInitialThinking: String = ""
    private val pendingLiveThinking = StringBuilder()
    private val pendingReplyThinking = StringBuilder()
    private var pendingReplyThinkingAgentId: String? = null
    private var streamFlushJob: Job? = null
    private var hasFlushedCurrentTurn = false

    /** Starts a fresh turn by clearing buffered deltas and resetting [replyBubbleStarted]. */
    fun beginTurn() {
        replyBubbleStarted = false
        reset()
    }

    /**
     * A Dua AI thought-summary chunk: buffered and flushed on a frame-paced cadence to the live
     * Thought card while no answer text has arrived, then to the reply bubble's own card.
     */
    fun appendThinking(
        delta: String,
        agentId: String?,
    ) {
        if (delta.isEmpty()) return
        var flushNow = false
        synchronized(lock) {
            if (!replyBubbleStarted && isStreaming()) {
                pendingLiveThinking.append(delta)
            } else {
                if (pendingReplyThinking.isNotEmpty() && pendingReplyThinkingAgentId != agentId) {
                    flushLocked(includeLiveThinking = true)
                }
                pendingReplyThinkingAgentId = agentId
                pendingReplyThinking.append(delta)
            }
            if (!hasFlushedCurrentTurn) {
                hasFlushedCurrentTurn = true
                flushNow = true
            } else {
                scheduleFlushLocked()
            }
        }
        if (flushNow) {
            flush(includeLiveThinking = true)
        }
    }

    /**
     * Buffers an incoming answer chunk and flushes immediately on the first chunk of a turn,
     * on agent switches, or on the next frame-paced tick.
     */
    fun bufferTextChunk(
        rawAgentId: String?,
        targetAgentId: String?,
        targetAgentName: String?,
        delta: String,
    ) {
        var flushNow = false
        synchronized(lock) {
            if (pendingText.isNotEmpty() && pendingTextAgentId != targetAgentId) {
                flushLocked(includeLiveThinking = true)
            }
            var thoughts = ""
            if (rawAgentId == null && !replyBubbleStarted) {
                val bufferedLive = drain(pendingLiveThinking)
                replyBubbleStarted = true
                thoughts = onStartReplyBubble(bufferedLive)
            } else if (rawAgentId == null) {
                thoughts = liveCardText()
            }
            if (pendingText.isEmpty()) {
                pendingTextAgentId = targetAgentId
                pendingTextAgentName = targetAgentName
                pendingInitialThinking = thoughts
            } else if (thoughts.isNotEmpty() && pendingInitialThinking.isEmpty()) {
                pendingInitialThinking = thoughts
            }
            if (delta.isNotEmpty()) {
                pendingText.append(delta)
            }
            if (!hasFlushedCurrentTurn) {
                hasFlushedCurrentTurn = true
                flushNow = true
            } else {
                scheduleFlushLocked()
            }
        }
        if (flushNow) {
            flush(includeLiveThinking = true)
        }
    }

    /** Cancels any pending flush tick and drops all buffered text and thinking deltas. */
    fun reset() {
        synchronized(lock) {
            streamFlushJob?.cancel()
            streamFlushJob = null
            pendingText.setLength(0)
            pendingTextAgentId = null
            pendingTextAgentName = null
            pendingInitialThinking = ""
            pendingLiveThinking.setLength(0)
            pendingReplyThinking.setLength(0)
            pendingReplyThinkingAgentId = null
            hasFlushedCurrentTurn = false
        }
    }

    /** Flushes any buffered text and thinking deltas in strict order. */
    fun flush(includeLiveThinking: Boolean = true) {
        synchronized(lock) {
            flushLocked(includeLiveThinking)
        }
    }

    private fun scheduleFlushLocked() {
        if (streamFlushJob?.isActive == true) return
        streamFlushJob =
            scope.launch {
                delay(flushIntervalMs)
                flush(includeLiveThinking = true)
            }
    }

    private fun flushLocked(includeLiveThinking: Boolean) {
        streamFlushJob?.cancel()
        streamFlushJob = null

        val liveThinkingChunk = drain(pendingLiveThinking)
        val textChunk = drain(pendingText)
        val textAgentId = pendingTextAgentId
        val textAgentName = pendingTextAgentName
        val initialThinking = pendingInitialThinking
        if (textChunk.isNotEmpty()) {
            pendingTextAgentId = null
            pendingTextAgentName = null
            pendingInitialThinking = ""
        }
        val replyThinkingChunk = drain(pendingReplyThinking)
        val replyThinkingAgentId = pendingReplyThinkingAgentId
        if (replyThinkingChunk.isNotEmpty()) {
            pendingReplyThinkingAgentId = null
        }

        if (includeLiveThinking && liveThinkingChunk.isNotEmpty()) {
            onFlushLiveThinking(liveThinkingChunk)
        }

        var updatedTranscript = false
        if (textChunk.isNotEmpty()) {
            onFlushText(textAgentId, textAgentName, textChunk, initialThinking)
            updatedTranscript = true
        }
        if (replyThinkingChunk.isNotEmpty()) {
            onFlushReplyThinking(replyThinkingChunk, replyThinkingAgentId)
            updatedTranscript = true
        }
        if (updatedTranscript) {
            onTranscriptUpdated()
        }
    }

    private fun drain(builder: StringBuilder): String =
        if (builder.isNotEmpty()) builder.toString().also { builder.setLength(0) } else ""
}
