package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.core.data.ChatDataSource
import ai.duagenai.design.core.data.MemoryRepository
import ai.duagenai.design.core.data.PendingAgentApproval
import ai.duagenai.design.core.data.RemoteMemoryDataSource
import ai.duagenai.design.core.data.safeChatErrorMessage
import ai.duagenai.design.core.ui.FailureCategory
import ai.duagenai.design.core.ui.FailureCause
import ai.duagenai.design.core.ui.classifyFailure
import ai.duagenai.design.core.ui.failureCauseFor
import ai.duagenai.design.core.ui.formatFailureSnackbar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Classifies [error] using the shared [classifyFailure] mapper and scrubs any detail through
 * [safeChatErrorMessage] so raw secrets, tokens, or stack traces never reach UI surfaces.
 */
internal fun sanitizeToolFailureCause(error: Throwable): FailureCause {
    val classified = classifyFailure(error)
    return classified.copy(detail = safeChatErrorMessage(classified.detail))
}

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
    private val _connectorsFailureCause = MutableStateFlow<FailureCause?>(null)

    /** Categorized failure cause for the most recent [loadConnectors] error, or null when healthy. */
    val connectorsFailureCause: StateFlow<FailureCause?> = _connectorsFailureCause.asStateFlow()

    private val _approvalFailureCauses = MutableStateFlow<Map<String, FailureCause>>(emptyMap())

    /** Categorized failure causes keyed by approval ID for failed [reviewApproval] requests. */
    val approvalFailureCauses: StateFlow<Map<String, FailureCause>> = _approvalFailureCauses.asStateFlow()

    /** Submits an owner Approve or Reject decision for a pending Agent approval card. */
    fun reviewApproval(
        approvalId: String,
        approve: Boolean,
    ) {
        val current = currentState().pendingApprovals.firstOrNull { it.id == approvalId } ?: return
        if (current.submitting || current.resolutionStatus != null) return
        _approvalFailureCauses.value -= approvalId
        updateApproval(approvalId) { it.copy(submitting = true, errorMessage = null) }
        val actualSource = chatDataSource ?: remoteChat()
        scope.launch {
            try {
                val result =
                    withContext(ioDispatcher) {
                        actualSource.submitAgentAction(approvalId = approvalId, approve = approve)
                    }
                _approvalFailureCauses.value -= approvalId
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
            } catch (e: Exception) {
                val cause = sanitizeToolFailureCause(e)
                _approvalFailureCauses.value += (approvalId to cause)
                val fallback =
                    when (cause.category) {
                        FailureCategory.Timeout -> {
                            strings.timeout.ifEmpty { strings.actionFailed.ifEmpty { strings.replyFailed } }
                        }

                        FailureCategory.Auth -> {
                            strings.signInRequired.ifEmpty { strings.actionFailed.ifEmpty { strings.replyFailed } }
                        }

                        else -> {
                            strings.actionFailed.ifEmpty { strings.replyFailed }
                        }
                    }
                val message =
                    if (cause.category == FailureCategory.Timeout && strings.timeout.isNotEmpty()) {
                        strings.timeout
                    } else {
                        formatFailureSnackbar(cause.detail, fallback)
                    }
                updateApproval(approvalId) { it.copy(submitting = false, errorMessage = message) }
            }
        }
    }

    /** The MCP sheet opened (or Retry tapped): loads configured server names and tracks explicit load states. */
    fun loadConnectors() {
        if (sessionToken() == null) {
            _connectorsFailureCause.value = failureCauseFor(FailureCategory.Auth, retryable = false)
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
        _connectorsFailureCause.value = null
        updateState { it.copy(connectorsLoadState = ConnectorsLoadState.Loading) }
        scope.launch {
            val names =
                try {
                    withContext(ioDispatcher) { fetchConnectors() }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _connectorsFailureCause.value = sanitizeToolFailureCause(e)
                    updateState { it.copy(connectorsLoadState = ConnectorsLoadState.Failed) }
                    return@launch
                }
            _connectorsFailureCause.value = null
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
                val cause = sanitizeToolFailureCause(e)
                val msg = formatFailureSnackbar(cause.detail, failedMsg)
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
