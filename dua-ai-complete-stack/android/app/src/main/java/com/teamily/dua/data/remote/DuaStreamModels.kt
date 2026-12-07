package com.teamily.dua.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ChatStreamRequest(
    val prompt: String,
    @SerialName("conversation_id") val conversationId: String? = null,
    @SerialName("thinking_level") val thinkingLevel: String = "medium",
    @SerialName("model_override") val modelOverride: String? = null
)

@Serializable
data class SseChunkPayload(
    val text: String = "",
    val code: Int? = null,
    val message: String? = null,
    @SerialName("conversation_id") val conversationId: String? = null
)

sealed interface DuaStreamEvent {
    data class Thought(val delta: String) : DuaStreamEvent
    data class Answer(val delta: String) : DuaStreamEvent
    data class Completed(val conversationId: String? = null) : DuaStreamEvent
    data class Error(
        val message: String,
        val isRateLimited: Boolean = false,
        val isRetryable: Boolean = true
    ) : DuaStreamEvent
}

@Serializable
data class ConversationSummaryDto(
    val id: String,
    val title: String? = "New Chat",
    @SerialName("created_at") val createdAt: String,
    @SerialName("updated_at") val updatedAt: String
)

@Serializable
data class ConversationListResponseDto(
    val conversations: List<ConversationSummaryDto>
)

@Serializable
data class MessageRecordDto(
    val id: String,
    @SerialName("conversation_id") val conversationId: String,
    val role: String,
    val content: String,
    @SerialName("thought_summary") val thoughtSummary: String? = null,
    @SerialName("model_used") val modelUsed: String? = null,
    @SerialName("created_at") val createdAt: String
)

@Serializable
data class MessageListResponseDto(
    @SerialName("conversation_id") val conversationId: String,
    val messages: List<MessageRecordDto>
)
