package ai.duagenai.design.feature.notifications.ui

import ai.duagenai.design.core.common.parseIsoTimestamp
import ai.duagenai.design.core.common.threadLocal
import ai.duagenai.design.core.data.formatIsoTime
import ai.duagenai.design.core.model.NotificationItem
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private val NOTIFICATION_DAY_FORMAT = threadLocal { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
private val NOTIFICATION_TIME_FORMAT = threadLocal { SimpleDateFormat("h:mm a", Locale.US) }

/**
 * True until the owner reads [this]. The backend stores the delivery state (`sent`, `pending`,
 * `failed`) until then and writes `read` after `PUT /api/notifications/{id}/read`.
 */
internal val NotificationItem.isUnread: Boolean get() = !status.equals("read", ignoreCase = true)

/** Calendar date (`yyyy-MM-dd`) of [createdAt] in [zone], falling back to the raw date prefix. */
internal fun NotificationItem.localDay(zone: TimeZone = TimeZone.getDefault()): String {
    val parsed = parseIsoTimestamp(createdAt) ?: return createdAt.take(10)
    return NOTIFICATION_DAY_FORMAT.get()!!.apply { timeZone = zone }.format(parsed)
}

/** True when [this] was created on [today] (`yyyy-MM-dd`) in [zone]. */
internal fun NotificationItem.isFrom(
    today: String,
    zone: TimeZone = TimeZone.getDefault(),
): Boolean = localDay(zone) == today

/** Today's date as `yyyy-MM-dd` in [zone] (defaults to the device's local timezone). */
internal fun localToday(
    now: Date = Date(),
    zone: TimeZone = TimeZone.getDefault(),
): String = NOTIFICATION_DAY_FORMAT.get()!!.apply { timeZone = zone }.format(now)

/**
 * Formats a notification's ISO-8601 [createdAt] in [zone]: clock time (`h:mm a`) when [isToday],
 * or local calendar date (`yyyy-MM-dd`) for earlier days. Falls back gracefully if unparseable.
 */
internal fun formatNotificationTime(
    createdAt: String,
    isToday: Boolean,
    zone: TimeZone = TimeZone.getDefault(),
): String {
    val parsed = parseIsoTimestamp(createdAt)
    if (parsed == null) {
        return if (isToday) formatIsoTime(createdAt) else createdAt.take(10)
    }
    val formatter = if (isToday) NOTIFICATION_TIME_FORMAT.get()!! else NOTIFICATION_DAY_FORMAT.get()!!
    return formatter.apply { timeZone = zone }.format(parsed)
}

/** The inbox chips. The backend gives no run/chat type, so only these two. */
enum class NotificationFilter { All, Unread }
