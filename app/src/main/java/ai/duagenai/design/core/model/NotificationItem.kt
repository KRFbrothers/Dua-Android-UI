package ai.duagenai.design.core.model

data class NotificationItem(
    val id: String,
    val title: String,
    val body: String,
    val status: String = "unread",
    val createdAt: String = "",
    /** The chat the notification belongs to (a schedule run posts its result there), or null. */
    val conversationId: String? = null,
    /** The agent that posted it, or null. */
    val agentId: String? = null,
)
