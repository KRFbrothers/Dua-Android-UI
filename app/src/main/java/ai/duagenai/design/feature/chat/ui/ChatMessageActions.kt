package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.core.data.ArtifactsDataSource
import ai.duagenai.design.core.data.ChatTranscriptStore
import ai.duagenai.design.core.data.ConversationsDataSource
import ai.duagenai.design.core.data.RemoteArtifactsDataSource
import ai.duagenai.design.core.data.RemoteFilesDataSource
import ai.duagenai.design.core.data.safeChatErrorMessage
import ai.duagenai.design.core.data.serverConversationId
import ai.duagenai.design.core.model.ArtifactItem
import ai.duagenai.design.core.model.SavedMessage
import ai.duagenai.design.core.network.ApiError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Owns per-message and thread-management actions: feedback, pin/unpin, clear history, delete,
 * save to Space, and forward targets/posting.
 *
 * Extracted from [ChatViewModel] without changing behavior or optimistic-update semantics.
 */
internal class ChatMessageActions(
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
    private val chatId: String,
    private val chatTitle: String,
    private val isOfficialAgent: Boolean,
    private val transcriptStore: ChatTranscriptStore,
    private val filesDataSource: RemoteFilesDataSource,
    private val artifactsDataSource: ArtifactsDataSource?,
    private val strings: ChatStrings,
    private val sessionToken: () -> String?,
    private val conversations: () -> ConversationsDataSource,
    private val activeServerConversationId: () -> String?,
    private val lookupDuaAiConversation: suspend () -> String?,
    private val currentState: () -> ChatUiState,
    private val updateState: ((ChatUiState) -> ChatUiState) -> Unit,
    private val syncMessages: () -> Unit,
    private val showSnackbar: (String) -> Unit,
    private val onCancelRealtimeWork: () -> Unit,
    private val onResetClearedThread: () -> Unit,
) {
    /** Submits thumbs up/down (or clears) for one persisted assistant message (`POST /api/messages/:id/feedback`). */
    fun submitFeedback(
        message: SavedMessage,
        targetRating: String,
    ) {
        val messageId = message.serverId?.takeIf { it.isNotBlank() } ?: return
        val snapshot = currentState()
        if (messageId in snapshot.feedbackBusyIds) return
        val currentRating = snapshot.feedbackRatings[messageId]
        val nextRating = if (currentRating == targetRating) null else targetRating
        val wireKind =
            when (nextRating) {
                "up" -> "thumbs_up"
                "down" -> "thumbs_down"
                else -> "thumbs_cleared"
            }
        updateState { state ->
            val nextMap =
                if (nextRating == null) {
                    state.feedbackRatings - messageId
                } else {
                    state.feedbackRatings + (messageId to nextRating)
                }
            state.copy(
                feedbackRatings = nextMap,
                feedbackBusyIds = state.feedbackBusyIds + messageId,
            )
        }
        scope.launch {
            try {
                withContext(ioDispatcher) {
                    conversations().submitMessageFeedback(messageId, wireKind)
                }
                if (strings.feedbackSaved.isNotEmpty() && nextRating != null) {
                    showSnackbar(strings.feedbackSaved)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                updateState { state ->
                    val reverted =
                        if (currentRating == null) {
                            state.feedbackRatings - messageId
                        } else {
                            state.feedbackRatings + (messageId to currentRating)
                        }
                    state.copy(feedbackRatings = reverted)
                }
                val msg =
                    (e as? ApiError)?.let { safeChatErrorMessage(it.userMessage) }
                        ?: strings.feedbackFailed.ifEmpty { strings.replyFailed }
                showSnackbar(msg)
            } finally {
                updateState { state -> state.copy(feedbackBusyIds = state.feedbackBusyIds - messageId) }
            }
        }
    }

    /** Pins or unpins one server message (`PUT /api/conversations/:id/messages/:msgId/pin`). */
    fun togglePinMessage(
        msg: SavedMessage,
        pinFailedMsg: String,
    ) {
        val convId = activeServerConversationId()
        val msgId = msg.serverId
        if (convId.isNullOrBlank() || msgId.isNullOrBlank()) {
            if (pinFailedMsg.isNotEmpty()) showSnackbar(pinFailedMsg)
            return
        }
        val targetPinned = !msg.pinned && currentState().pinnedMessages.none { it.serverId == msgId }
        updateState { it.copy(pinBusyIds = it.pinBusyIds + msgId) }
        scope.launch {
            try {
                withContext(ioDispatcher) { conversations().pinMessage(convId, msgId, targetPinned) }
                transcriptStore.setMessagePinned(chatId, msgId, targetPinned)
                syncMessages()
                updateState { state ->
                    val nextPins =
                        if (targetPinned) {
                            listOf(msg.copy(pinned = true)) + state.pinnedMessages.filterNot { it.serverId == msgId }
                        } else {
                            state.pinnedMessages.filterNot { it.serverId == msgId }
                        }
                    state.copy(pinnedMessages = nextPins)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val err = (e as? ApiError)?.let { safeChatErrorMessage(it.userMessage) } ?: pinFailedMsg
                if (err.isNotEmpty()) showSnackbar(err)
            } finally {
                updateState { it.copy(pinBusyIds = it.pinBusyIds - msgId) }
            }
        }
    }

    /** Clears all messages in this thread (and on the server when signed in with a conversation ID). */
    fun clearChatHistory(clearFailedMsg: String = "") {
        onCancelRealtimeWork()
        if (sessionToken() == null) {
            onResetClearedThread()
            transcriptStore.clear(chatId)
            updateState { it.copy(pinnedMessages = emptyList()) }
            syncMessages()
            return
        }
        scope.launch {
            try {
                val convId =
                    activeServerConversationId()
                        ?: if (isOfficialAgent) lookupDuaAiConversation() else null
                if (convId.isNullOrBlank()) {
                    if (clearFailedMsg.isNotEmpty()) showSnackbar(clearFailedMsg)
                    return@launch
                }
                withContext(ioDispatcher) { conversations().clearMessages(convId) }
                onResetClearedThread()
                transcriptStore.clear(chatId)
                updateState { it.copy(pinnedMessages = emptyList(), historyLoadFailed = false) }
                syncMessages()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val err = (e as? ApiError)?.let { safeChatErrorMessage(it.userMessage) } ?: clearFailedMsg
                if (err.isNotEmpty()) showSnackbar(err)
            }
        }
    }

    /** Deletes a message from this conversation (`DELETE /api/conversations/:id/messages/:msgId`). */
    fun deleteMessage(
        msg: SavedMessage,
        deleteFailedMsg: String,
    ) {
        if (sessionToken() == null) {
            transcriptStore.removeMessage(chatId, msg)
            syncMessages()
            return
        }
        val convId = activeServerConversationId()
        if (convId.isNullOrBlank()) {
            if (deleteFailedMsg.isNotEmpty()) showSnackbar(deleteFailedMsg)
            return
        }
        scope.launch {
            try {
                var msgId = msg.serverId?.takeIf { it.isNotBlank() }
                if (msgId == null) {
                    val threadBefore = transcriptStore.threads.value[chatId].orEmpty()
                    val indexBefore = threadBefore.indexOfFirst { it == msg }
                    val remote = withContext(ioDispatcher) { conversations().fetchMessages(convId) }
                    transcriptStore.mergeServerMessageIds(chatId, remote)
                    syncMessages()
                    val updatedThread = transcriptStore.threads.value[chatId].orEmpty()
                    msgId = if (indexBefore in updatedThread.indices) {
                        updatedThread[indexBefore].serverId?.takeIf { it.isNotBlank() }
                    } else {
                        null
                    } ?: updatedThread
                        .firstOrNull { row ->
                            !row.serverId.isNullOrBlank() &&
                                row.who == msg.who &&
                                row.text.trim() == msg.text.trim()
                        }?.serverId
                }
                if (msgId.isNullOrBlank()) {
                    if (deleteFailedMsg.isNotEmpty()) showSnackbar(deleteFailedMsg)
                    return@launch
                }
                withContext(ioDispatcher) { conversations().deleteMessage(convId, msgId) }
                transcriptStore.removeMessage(chatId, msg.copy(serverId = msgId))
                updateState { state ->
                    state.copy(pinnedMessages = state.pinnedMessages.filterNot { it.serverId == msgId })
                }
                syncMessages()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val err = (e as? ApiError)?.let { safeChatErrorMessage(it.userMessage) } ?: deleteFailedMsg
                if (err.isNotEmpty()) showSnackbar(err)
            }
        }
    }

    /** Saves one or more messages into Space as a document artifact (`POST /api/artifacts`). */
    fun saveMessagesToSpace(
        msgs: List<SavedMessage>,
        savedMsg: String,
        failedMsg: String,
    ) {
        val content = msgs.joinToString("\n\n") { it.text.trim() }.trim()
        if (content.isEmpty()) return
        val source = artifactsDataSource ?: if (sessionToken() != null) RemoteArtifactsDataSource() else null
        if (source == null) {
            if (failedMsg.isNotEmpty()) showSnackbar(failedMsg)
            return
        }
        val title =
            content
                .lineSequence()
                .firstOrNull()
                ?.trim()
                .orEmpty()
                .removePrefix("#")
                .trim()
                .take(60)
                .ifBlank { chatTitle }
        scope.launch {
            try {
                val bytes = content.toByteArray()
                var filePath: String? = null
                var mimeType: String? = null
                if (artifactsDataSource == null && sessionToken() != null) {
                    val safeName =
                        title
                            .lowercase()
                            .replace(Regex("[^a-z0-9]+"), "-")
                            .trim('-')
                            .ifBlank { "chat-note" } + ".md"
                    val signed =
                        withContext(ioDispatcher) {
                            val s = filesDataSource.signUpload(safeName, "text/markdown", bytes.size.toLong())
                            filesDataSource.uploadSignedBytes(s.uploadUrl, s.headers, bytes)
                            s
                        }
                    filePath = signed.path
                    mimeType = signed.mimeType.ifBlank { "text/markdown" }
                }
                val item =
                    ArtifactItem(
                        id =
                            "art_" +
                                java.util.UUID
                                    .randomUUID()
                                    .toString()
                                    .replace("-", "")
                                    .take(24),
                        title = title,
                        type = "Document",
                        timestamp = "Just now",
                        sizeBytes = bytes.size.toLong(),
                        kind = "document",
                        source = "chat",
                        conversationId = activeServerConversationId(),
                        filePath = filePath,
                        mimeType = mimeType,
                        preview = content.take(280),
                    )
                withContext(ioDispatcher) { source.add(item) }
                if (savedMsg.isNotEmpty()) showSnackbar(savedMsg)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val err = (e as? ApiError)?.let { safeChatErrorMessage(it.userMessage) } ?: failedMsg
                if (err.isNotEmpty()) showSnackbar(err)
            }
        }
    }

    /** Loads target conversations for the Forward picker (`GET /api/conversations`). */
    fun loadForwardTargets() {
        val activeId = activeServerConversationId()
        scope.launch {
            try {
                val targets =
                    withContext(ioDispatcher) { conversations().fetch(null) }
                        .filter { serverConversationId(it.id) != activeId && it.id != chatId }
                updateState { it.copy(forwardTargets = targets) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }

    /** Forwards selected message text into [targetConversationId] (`POST /api/conversations/:id/messages`). */
    fun forwardMessages(
        targetConversationId: String,
        msgs: List<SavedMessage>,
        sentMsg: String,
        failedMsg: String,
        oneByOne: Boolean = false,
    ) {
        val parts =
            if (oneByOne && msgs.size > 1) {
                msgs.map { it.text.trim().take(4_000) }.filter { it.isNotEmpty() }
            } else {
                listOfNotNull(
                    msgs
                        .joinToString("\n\n") { it.text.trim() }
                        .trim()
                        .take(4_000)
                        .takeIf { it.isNotEmpty() },
                )
            }
        if (parts.isEmpty()) return
        scope.launch {
            try {
                var allPosted = true
                withContext(ioDispatcher) {
                    for (content in parts) {
                        if (conversations().postConversationMessage(targetConversationId, content) == null) {
                            allPosted = false
                            break
                        }
                        transcriptStore.noteForwarded(targetConversationId, content)
                    }
                }
                if (allPosted) {
                    if (sentMsg.isNotEmpty()) showSnackbar(sentMsg)
                } else {
                    if (failedMsg.isNotEmpty()) showSnackbar(failedMsg)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val err = (e as? ApiError)?.let { safeChatErrorMessage(it.userMessage) } ?: failedMsg
                if (err.isNotEmpty()) showSnackbar(err)
            }
        }
    }
}
