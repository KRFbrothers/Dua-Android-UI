package ai.duagenai.design.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ai.duagenai.design.model.ChatUiMessage
import com.teamily.dua.data.remote.ChatStreamRequest
import com.teamily.dua.data.remote.ConversationSummaryDto
import com.teamily.dua.data.remote.DuaStreamEvent
import com.teamily.dua.data.repository.DuaChatRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

data class DuaChatUiState(
    val activeConversationId: String? = null,
    val messages: List<ChatUiMessage> = emptyList(),
    val conversations: List<ConversationSummaryDto> = emptyList(),
    val isHistoryLoading: Boolean = false,
    val isStreaming: Boolean = false,
    val errorMessage: String? = null,
    val isRetryable: Boolean = false
)

@HiltViewModel
class DuaChatViewModel @Inject constructor(
    private val repository: DuaChatRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(DuaChatUiState())
    val uiState: StateFlow<DuaChatUiState> = _uiState.asStateFlow()

    private var activeStreamJob: Job? = null
    private var lastAttemptedPrompt: String? = null
    private var lastAttemptedThinkingLevel: String = "medium"

    fun sendPrompt(prompt: String, thinkingLevel: String = "medium") {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty()) return

        lastAttemptedPrompt = cleanPrompt
        lastAttemptedThinkingLevel = thinkingLevel

        val userMsg = ChatUiMessage(
            id = UUID.randomUUID().toString(),
            isUser = true,
            answer = cleanPrompt
        )
        val assistantPlaceholderId = UUID.randomUUID().toString()
        val assistantMsg = ChatUiMessage(
            id = assistantPlaceholderId,
            isUser = false,
            isStreaming = true
        )

        _uiState.update { state ->
            state.copy(
                messages = state.messages + userMsg + assistantMsg,
                isStreaming = true,
                errorMessage = null,
                isRetryable = false
            )
        }

        launchStream(
            prompt = cleanPrompt,
            thinkingLevel = thinkingLevel,
            assistantMessageId = assistantPlaceholderId
        )
    }

    fun retryLastPrompt() {
        val promptToRetry = lastAttemptedPrompt ?: return
        if (_uiState.value.isStreaming) return

        val assistantPlaceholderId = UUID.randomUUID().toString()
        val assistantMsg = ChatUiMessage(
            id = assistantPlaceholderId,
            isUser = false,
            isStreaming = true
        )

        _uiState.update { state ->
            val cleanedMessages = if (state.messages.lastOrNull()?.isUser == false) {
                state.messages.dropLast(1)
            } else {
                state.messages
            }
            state.copy(
                messages = cleanedMessages + assistantMsg,
                isStreaming = true,
                errorMessage = null,
                isRetryable = false
            )
        }

        launchStream(
            prompt = promptToRetry,
            thinkingLevel = lastAttemptedThinkingLevel,
            assistantMessageId = assistantPlaceholderId
        )
    }

    fun stopGeneration() {
        activeStreamJob?.cancel()
        _uiState.update { state ->
            state.copy(
                isStreaming = false,
                messages = state.messages.map { it.copy(isStreaming = false) }
            )
        }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null, isRetryable = false) }
    }

    fun refreshConversations() {
        viewModelScope.launch {
            _uiState.update { it.copy(isHistoryLoading = true) }
            repository.getConversations(limit = 30, offset = 0)
                .onSuccess { list ->
                    _uiState.update { it.copy(conversations = list, isHistoryLoading = false) }
                }
                .onFailure {
                    _uiState.update { it.copy(isHistoryLoading = false) }
                }
        }
    }

    fun loadConversation(conversationId: String) {
        activeStreamJob?.cancel()
        viewModelScope.launch {
            _uiState.update { it.copy(isHistoryLoading = true, errorMessage = null) }
            repository.getConversationMessages(conversationId)
                .onSuccess { records ->
                    val mapped = records.map { record ->
                        ChatUiMessage(
                            id = record.id,
                            isUser = record.role == "user",
                            thought = record.thoughtSummary.orEmpty(),
                            answer = record.content,
                            isStreaming = false
                        )
                    }
                    _uiState.update {
                        it.copy(
                            activeConversationId = conversationId,
                            messages = mapped,
                            isHistoryLoading = false,
                            isStreaming = false
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isHistoryLoading = false,
                            errorMessage = error.localizedMessage ?: "Chat history load nahi ho saki.",
                            isRetryable = true
                        )
                    }
                }
        }
    }

    fun startNewChat() {
        activeStreamJob?.cancel()
        _uiState.update {
            it.copy(
                activeConversationId = null,
                messages = emptyList(),
                isStreaming = false,
                errorMessage = null,
                isRetryable = false
            )
        }
    }

    fun deleteConversation(conversationId: String) {
        viewModelScope.launch {
            repository.deleteConversation(conversationId)
                .onSuccess {
                    _uiState.update { state ->
                        val isCurrentDeleted = state.activeConversationId == conversationId
                        state.copy(
                            conversations = state.conversations.filterNot { it.id == conversationId },
                            activeConversationId = if (isCurrentDeleted) null else state.activeConversationId,
                            messages = if (isCurrentDeleted) emptyList() else state.messages
                        )
                    }
                }
        }
    }

    private fun launchStream(
        prompt: String,
        thinkingLevel: String,
        assistantMessageId: String
    ) {
        activeStreamJob?.cancel()
        activeStreamJob = viewModelScope.launch {
            repository.streamChat(
                ChatStreamRequest(
                    prompt = prompt,
                    conversationId = _uiState.value.activeConversationId,
                    thinkingLevel = thinkingLevel
                )
            ).collect { event ->
                when (event) {
                    is DuaStreamEvent.Thought -> appendThoughtChunk(assistantMessageId, event.delta)
                    is DuaStreamEvent.Answer -> appendAnswerChunk(assistantMessageId, event.delta)
                    is DuaStreamEvent.Completed -> {
                        markMessageFinished(assistantMessageId)
                        _uiState.update {
                            it.copy(
                                activeConversationId = event.conversationId ?: it.activeConversationId,
                                isStreaming = false
                            )
                        }
                        refreshConversations()
                    }
                    is DuaStreamEvent.Error -> {
                        _uiState.update { state ->
                            val updatedMessages = state.messages.mapNotNull { msg ->
                                if (msg.id == assistantMessageId) {
                                    if (msg.answer.isBlank() && msg.thought.isBlank()) null
                                    else msg.copy(isStreaming = false)
                                } else msg
                            }
                            state.copy(
                                messages = updatedMessages,
                                isStreaming = false,
                                errorMessage = event.message,
                                isRetryable = event.isRetryable
                            )
                        }
                    }
                }
            }
        }
    }

    private fun appendThoughtChunk(messageId: String, delta: String) {
        _uiState.update { state ->
            state.copy(
                messages = state.messages.map { msg ->
                    if (msg.id == messageId) msg.copy(thought = msg.thought + delta) else msg
                }
            )
        }
    }

    private fun appendAnswerChunk(messageId: String, delta: String) {
        _uiState.update { state ->
            state.copy(
                messages = state.messages.map { msg ->
                    if (msg.id == messageId) msg.copy(answer = msg.answer + delta) else msg
                }
            )
        }
    }

    private fun markMessageFinished(messageId: String) {
        _uiState.update { state ->
            state.copy(
                messages = state.messages.map { msg ->
                    if (msg.id == messageId) msg.copy(isStreaming = false) else msg
                }
            )
        }
    }
}
