package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.core.data.ChatDataSource
import ai.duagenai.design.core.data.MemoryRepository
import ai.duagenai.design.core.data.PendingAgentApproval
import ai.duagenai.design.core.data.RemoteMemoryDataSource
import ai.duagenai.design.core.data.safeChatErrorMessage
import ai.duagenai.design.core.network.ApiError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Agent action approvals, the MCP connectors sheet's server list, and Enhance Prompt.
 *
 * Extracted from [ChatViewModel] without changing behavior.
 */
internal class ChatPromptTools(
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
    private val strings: ChatStrings,
    private val chatDataSource: ChatDataSource?,
    private val remoteChat: () -> ChatDataSource,
    private val sessionToken: () -> String?,
    private val fetchConnectors: suspend () -> List<String>,
    private val memoryRepository: MemoryRepository?,
    private val enhancePromptFn: (suspend (prompt: String, memoryIds: List<String>) -> String)?,
    private val currentState: () -> ChatUiState,
    private val updateState: ((ChatUiState) -> ChatUiState) -> Unit,
    private val sendEvent: (ChatUiEvent) -> Unit,
) {
    /** Submits an owner Approve or Reject decision for a pending Agent approval card. */
    fun reviewApproval(
        approvalId: String,
        approve: Boolean,
    ) {
        val current = currentState().pendingApprovals.firstOrNull { it.id == approvalId } ?: return
        if (current.submitting || current.resolutionStatus != null) return
        updateApproval(approvalId) { it.copy(submitting = true, errorMessage = null) }
        val actualSource = chatDataSource ?: remoteChat()
        scope.launch {
            try {
                val result =
                    withContext(ioDispatcher) {
                        actualSource.submitAgentAction(approvalId = approvalId, approve = approve)
                    }
                updateApproval(approvalId) {
                    it.copy(
                        submitting = false,
                        resolutionStatus = result.status,
                        resolutionText = result.text,
                        errorMessage = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiError) {
                val message =
                    if (e.timedOut) {
                        strings.timeout
                    } else {
                        safeChatErrorMessage(e.userMessage)
                            ?: strings.actionFailed.ifEmpty { strings.replyFailed }
                    }
                updateApproval(approvalId) { it.copy(submitting = false, errorMessage = message) }
            } catch (_: Exception) {
                updateApproval(approvalId) {
                    it.copy(
                        submitting = false,
                        errorMessage = strings.actionFailed.ifEmpty { strings.replyFailed },
                    )
                }
            }
        }
    }

    /** The MCP sheet opened (or Retry tapped): loads configured server names and tracks explicit load states. */
    fun loadConnectors() {
        if (sessionToken() == null) {
            updateState {
                it.copy(
                    connectors = null,
                    connectorsLoadState = ConnectorsLoadState.SignedOut,
                )
            }
            return
        }
        val current = currentState().connectorsLoadState
        if (current == ConnectorsLoadState.Loading || current == ConnectorsLoadState.Loaded) return
        updateState { it.copy(connectorsLoadState = ConnectorsLoadState.Loading) }
        scope.launch {
            val names =
                try {
                    withContext(ioDispatcher) { fetchConnectors() }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    updateState { it.copy(connectorsLoadState = ConnectorsLoadState.Failed) }
                    return@launch
                }
            updateState {
                it.copy(
                    connectors = names,
                    connectorsLoadState = ConnectorsLoadState.Loaded,
                )
            }
        }
    }

    /** Rewrites [draft] with global memories (`POST /api/memories/enhance-prompt`). */
    fun enhancePrompt(
        draft: String,
        emptyMsg: String,
        failedMsg: String,
        appliedMsg: String,
        onApply: (String) -> Unit,
    ) {
        val trimmed = draft.trim()
        if (trimmed.isEmpty()) {
            if (emptyMsg.isNotEmpty()) sendEvent(ChatUiEvent.ShowSnackbar(emptyMsg))
            return
        }
        if (currentState().enhancingPrompt || currentState().isStreaming) return
        val memoryIds = currentState().attachedMemories.map { it.id }
        updateState { it.copy(enhancingPrompt = true) }
        scope.launch {
            try {
                val enhanced =
                    withContext(ioDispatcher) {
                        enhancePromptFn?.invoke(trimmed, memoryIds)
                            ?: memoryRepository?.enhancePrompt(trimmed, memoryIds)
                            ?: RemoteMemoryDataSource().enhancePrompt(trimmed, memoryIds)
                    }
                if (enhanced.isNotBlank()) {
                    onApply(enhanced)
                    if (appliedMsg.isNotEmpty()) sendEvent(ChatUiEvent.ShowSnackbar(appliedMsg))
                } else if (failedMsg.isNotEmpty()) {
                    sendEvent(ChatUiEvent.ShowSnackbar(failedMsg))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = (e as? ApiError)?.let { safeChatErrorMessage(it.userMessage) } ?: failedMsg
                if (msg.isNotEmpty()) sendEvent(ChatUiEvent.ShowSnackbar(msg))
            } finally {
                updateState { it.copy(enhancingPrompt = false) }
            }
        }
    }

    private fun updateApproval(
        approvalId: String,
        transform: (PendingAgentApproval) -> PendingAgentApproval,
    ) {
        updateState { state ->
            state.copy(
                pendingApprovals =
                    state.pendingApprovals.map { item ->
                        if (item.id == approvalId) transform(item) else item
                    },
            )
        }
    }
}
