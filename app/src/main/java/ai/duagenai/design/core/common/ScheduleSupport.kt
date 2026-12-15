package ai.duagenai.design.core.common

import ai.duagenai.design.R
import ai.duagenai.design.core.model.AgentTriggerItem
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource

/** A cron line read back as plain words. The server reads cron in India time (IST). */
sealed interface CronSummary {
    data class Daily(val hour: Int, val minute: Int) : CronSummary
    /** [day] is 0 for Sunday through 6 for Saturday. */
    data class Weekly(val day: Int, val hour: Int, val minute: Int) : CronSummary
    data class Hourly(val minute: Int) : CronSummary
    data class Custom(val expr: String) : CronSummary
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
fun formatClock12(hour: Int, minute: Int): String {
    val suffix = if (hour < 12) "AM" else "PM"
    val h12 = if (hour % 12 == 0) 12 else hour % 12
    return "%d:%02d %s".format(java.util.Locale.US, h12, minute, suffix)
}

/** What the home Morning brief card says about its time. */
sealed interface MorningBriefTime {
    /** Signed in, still loading or the load failed: no time shown. */
    data object Unknown : MorningBriefTime
    /** Signed in, Dua AI has no schedule that reads as a brief. */
    data object NotScheduled : MorningBriefTime
    data class At(val trigger: AgentTriggerItem) : MorningBriefTime
}

/**
 * The schedule that stands for the Morning brief: an enabled Dua AI schedule whose
 * prompt says "brief", or else the earliest enabled every-day schedule. Null when none.
 */
fun pickMorningBrief(triggers: List<AgentTriggerItem>): AgentTriggerItem? {
    val enabled = triggers.filter { it.enabled }
    fun dailyMinute(t: AgentTriggerItem): Int? =
        (describeCron(t.cronExpr) as? CronSummary.Daily)?.let { it.hour * 60 + it.minute }
    enabled.filter { it.prompt.contains("brief", ignoreCase = true) }
        .minByOrNull { dailyMinute(it) ?: Int.MAX_VALUE }
        ?.let { return it }
    return enabled.filter { dailyMinute(it) != null }.minByOrNull { dailyMinute(it)!! }
}

/** What the home Today card shows. */
sealed interface TodaySchedule {
    /** Signed in, Dua AI's schedules are still loading. */
    data object Loading : TodaySchedule
    /** Signed in, the schedules could not be read. */
    data object Failed : TodaySchedule
    /** Signed in: today's schedules, earliest first (may be empty). */
    data class Loaded(val items: List<TodayItem>) : TodaySchedule
}

/** One row on the Today card: a schedule and the clock time it runs today. */
data class TodayItem(val hour: Int, val minute: Int, val trigger: AgentTriggerItem)

/** The Today card keeps the canvas size: three rows at most. */
const val TODAY_MAX_ROWS = 3

/** Today's day as cron counts it: 0 is Sunday, 6 is Saturday. Uses the phone's own date. */
fun todayCronDay(calendar: java.util.Calendar = java.util.Calendar.getInstance()): Int =
    calendar.get(java.util.Calendar.DAY_OF_WEEK) - 1

/**
 * The schedules that run on [todayDay] (0 is Sunday): enabled every-day schedules and
 * enabled weekly ones for that day, earliest first, [TODAY_MAX_ROWS] at most. Hourly and
 * custom cron lines are left out, since one clock time can't stand for them.
 */
fun pickTodaySchedule(triggers: List<AgentTriggerItem>, todayDay: Int): List<TodayItem> =
    triggers.asSequence()
        .filter { it.enabled }
        .mapNotNull { trigger ->
            when (val summary = describeCron(trigger.cronExpr)) {
                is CronSummary.Daily -> TodayItem(summary.hour, summary.minute, trigger)
                is CronSummary.Weekly ->
                    if (summary.day == todayDay) TodayItem(summary.hour, summary.minute, trigger) else null
                else -> null
            }
        }
        .sortedWith(compareBy({ it.hour }, { it.minute }))
        .take(TODAY_MAX_ROWS)
        .toList()

/** "11:00 AM" for an every-day schedule, else the same words the Schedule screen uses. */
@Composable
internal fun briefWhenText(trigger: AgentTriggerItem): String =
    when (val summary = describeCron(trigger.cronExpr)) {
        is CronSummary.Daily -> formatClock12(summary.hour, summary.minute)
        else -> cronSummaryText(trigger.cronExpr)
    }

@Composable
internal fun cronSummaryText(expr: String?): String = when (val summary = describeCron(expr)) {
    null -> stringResource(R.string.schedule_when_none)
    is CronSummary.Daily -> stringResource(R.string.schedule_when_daily, formatClock12(summary.hour, summary.minute))
    is CronSummary.Weekly -> stringResource(
        R.string.schedule_when_weekly,
        stringArrayResourceSafe(R.array.schedule_weekdays, summary.day),
        formatClock12(summary.hour, summary.minute),
    )
    is CronSummary.Hourly -> stringResource(R.string.schedule_when_hourly, "%02d".format(java.util.Locale.US, summary.minute))
    is CronSummary.Custom -> stringResource(R.string.schedule_when_custom, summary.expr)
}

@Composable
private fun stringArrayResourceSafe(id: Int, index: Int): String =
    stringArrayResource(id).getOrElse(index) { "" }
