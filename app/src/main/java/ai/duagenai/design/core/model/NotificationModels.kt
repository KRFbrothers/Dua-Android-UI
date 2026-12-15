package ai.duagenai.design.core.model

data class NotificationItem(
    val id: String,
    val title: String,
    val body: String,
    val status: String = "unread",
    val createdAt: String = "",
)
