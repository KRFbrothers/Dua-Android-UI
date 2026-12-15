package ai.duagenai.design.feature.notifications.ui

import ai.duagenai.design.core.model.NotificationItem
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** True when the backend still marks [this] as unread. */
internal val NotificationItem.isUnread: Boolean get() = status.equals("unread", ignoreCase = true)

/** True when [this] was created on [today] (`yyyy-MM-dd`, UTC like the backend's ISO times). */
internal fun NotificationItem.isFrom(today: String): Boolean = createdAt.take(10) == today

/** Today's date as `yyyy-MM-dd` in UTC. */
internal fun utcToday(): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(Date())

/** The inbox chips. The backend gives no run/chat type, so only these two. */
enum class NotificationFilter { All, Unread }
