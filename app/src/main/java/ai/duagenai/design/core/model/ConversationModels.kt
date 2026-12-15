package ai.duagenai.design.core.model

import ai.duagenai.design.core.data.Identifiable
import ai.duagenai.design.core.data.OFFICIAL_AGENT_ID

data class ConversationItem(
    override val id: String,
    val title: String,
    val agentId: String = OFFICIAL_AGENT_ID,
    val pinned: Boolean = false,
    val isGroup: Boolean = false,
    val lastMessagePreview: String = "",
    val lastMessageAt: String = "",
    val createdAt: String = "",
    val updatedAt: String = "",
) : Identifiable {
    fun toChatRow(): ChatRow = ChatRow(chatId = id, name = title)
}

data class ConversationAgentItem(
    val conversationId: String,
    val agentId: String,
    val addedAt: String = "",
)
