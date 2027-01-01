package ai.duagenai.design.core.common

import ai.duagenai.design.R
import ai.duagenai.design.core.model.AgentTriggerItem
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/** A cron line read back as plain words. The server reads cron in India time (IST). */
sealed interface CronSummary {
    data class Daily(
        val hour: Int,
        val minute: Int,
    ) : CronSummary

    /** [day] is 0 for Sunday through 6 for Saturday. */
    data class Weekly(
        val day: Int,
        val hour: Int,
        val minute: Int,
    ) : CronSummary

    data class Hourly(
        val minute: Int,
    ) : CronSummary

    data class Custom(
        val expr: String,
    ) : CronSummary
}

/**
 * Reads the simple 5-field cron lines the schedules editor makes ("0 11 * * *" is every
 * day at 11:00). Anything else comes back as [CronSummary.Custom]; a blank line is null.
 */
fun describeCron(expr: String?): CronSummary? {
    val text = expr?.trim().orEmpty()
    if (text.isEmpty()) return null
    val parts = text.split(Regex("\\s+"))
    if (parts.size != 5) return CronSummary.Custom(text)
    val (min, hour, dom, month, dow) = parts
    val minute = min.toIntOrNull()?.takeIf { it in 0..59 } ?: return CronSummary.Custom(text)
    if (dom != "*" || month != "*") return CronSummary.Custom(text)
    if (hour == "*") {
        return if (dow == "*") CronSummary.Hourly(minute) else CronSummary.Custom(text)
    }
    val h = hour.toIntOrNull()?.takeIf { it in 0..23 } ?: return CronSummary.Custom(text)
    if (dow == "*") return CronSummary.Daily(h, minute)
    val day = dow.toIntOrNull()?.takeIf { it in 0..7 } ?: return CronSummary.Custom(text)
    return CronSummary.Weekly(day % 7, h, minute)
}

/** "11:00 AM" style clock text, the same shape as the canvas copy. */
fun formatClock12(
    hour: Int,
    minute: Int,
): String {
    val suffix = if (hour < 12) "AM" else "PM"
    val h12 = if (hour % 12 == 0) 12 else hour % 12
    return "%d:%02d %s".format(java.util.Locale.US, h12, minute, suffix)
}

/** "11:00 AM" for an every-day schedule, else the same words the Schedule screen uses. */
@Composable
internal fun briefWhenText(trigger: AgentTriggerItem): String =
    when (val summary = describeCron(trigger.cronExpr)) {
        is CronSummary.Daily -> formatClock12(summary.hour, summary.minute)
        else -> cronSummaryText(trigger.cronExpr)
    }

@Composable
internal fun cronSummaryText(expr: String?): String =
    when (val summary = describeCron(expr)) {
        null -> {
            stringResource(R.string.schedule_when_none)
        }

        is CronSummary.Daily -> {
            stringResource(R.string.schedule_when_daily, formatClock12(summary.hour, summary.minute))
        }

        is CronSummary.Weekly -> {
            stringResource(
                R.string.schedule_when_weekly,
                stringArrayResourceSafe(R.array.schedule_weekdays, summary.day),
                formatClock12(summary.hour, summary.minute),
            )
        }

        is CronSummary.Hourly -> {
            stringResource(R.string.schedule_when_hourly, "%02d".format(java.util.Locale.US, summary.minute))
        }

        is CronSummary.Custom -> {
            stringResource(R.string.schedule_when_custom, summary.expr)
        }
    }

@Composable
private fun stringArrayResourceSafe(
    id: Int,
    index: Int,
): String = stringArrayResource(id).getOrElse(index) { "" }

private val LAST_RUN_AT_FORMAT = threadLocal { SimpleDateFormat("d MMM, h:mm a", Locale.US) }

/**
 * A schedule's last run (a server timestamptz such as `2026-12-14T15:55:00+00:00`) in the phone's
 * time zone, e.g. "14 Dec, 9:25 PM". Null when it is not an ISO timestamp, so no raw value shows.
 * SimpleDateFormat, like [formatChatTime], because java.time needs API 26 and minSdk is 24.
 */
internal fun formatLastRunAt(
    raw: String,
    zone: TimeZone = TimeZone.getDefault(),
): String? {
    val at = parseIsoTimestamp(raw) ?: return null
    return LAST_RUN_AT_FORMAT.get()!!.apply { timeZone = zone }.format(at)
}
