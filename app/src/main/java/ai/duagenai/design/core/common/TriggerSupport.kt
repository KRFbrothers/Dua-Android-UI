package ai.duagenai.design.core.common

import ai.duagenai.design.R
import androidx.compose.foundation.layout.size

/** A ready schedule the owner can pick; times are IST, which is what the backend worker reads. */
internal data class SchedulePreset(
    val labelRes: Int,
    val cron: String,
)

internal val SCHEDULE_PRESETS: List<SchedulePreset> =
    listOf(
        SchedulePreset(R.string.automation_sched_daily_8, "0 8 * * *"),
        SchedulePreset(R.string.automation_sched_daily_18, "0 18 * * *"),
        SchedulePreset(R.string.automation_sched_hourly, "0 * * * *"),
        SchedulePreset(R.string.automation_sched_monday_9, "0 9 * * 1"),
    )

/** True when [cron] has the five fields the worker reads and fits the server's 100 character limit. */
internal fun isValidCronShape(cron: String): Boolean {
    val text = cron.trim()
    return text.length <= 100 && text.split(Regex("\\s+")).size == 5
}

/** True when a schedule can be saved: it has something to do and a schedule of the right shape. */
internal fun canSaveTrigger(
    prompt: String,
    cron: String,
): Boolean = prompt.isNotBlank() && isValidCronShape(cron)
