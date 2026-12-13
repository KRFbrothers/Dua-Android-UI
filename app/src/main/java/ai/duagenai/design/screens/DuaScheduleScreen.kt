package ai.duagenai.design.screens

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.MaxContentWidth
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaCard
import ai.duagenai.design.core.ui.DuaDivider
import ai.duagenai.design.core.ui.DuaIconButton
import ai.duagenai.design.core.ui.DuaSwitchRow
import ai.duagenai.design.data.AgentTriggerItem
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** One demo row on the Schedule screen. Copy lives in `strings.xml`. */
data class DuaScheduleItem(
    val id: String,
    @StringRes val titleRes: Int,
    @StringRes val whenRes: Int,
    val enabled: Boolean,
)

/** The three schedules on the canvas Schedule screen. They are demo copy, not saved alarms. */
val DuaScheduleDemoItems = listOf(
    DuaScheduleItem("weekly", R.string.schedule_weekly_title, R.string.schedule_weekly_when, enabled = true),
    DuaScheduleItem("morning", R.string.schedule_morning_title, R.string.schedule_morning_when, enabled = true),
    DuaScheduleItem("backup", R.string.schedule_backup_title, R.string.schedule_backup_when, enabled = false),
)

/**
 * What the Schedule screen shows. [Demo] is the canvas copy (signed out). The other
 * three are the signed-in owner's Dua AI schedules from `GET /api/agents/dua-ai/triggers`.
 */
sealed interface ScheduleLoad {
    data object Demo : ScheduleLoad
    data object Loading : ScheduleLoad
    data class Failed(val message: String) : ScheduleLoad
    data class Loaded(val triggers: List<AgentTriggerItem>) : ScheduleLoad
}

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
    /** Signed out: the canvas demo time. */
    data object Demo : MorningBriefTime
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
    /** Signed out: the canvas demo rows. */
    data object Demo : TodaySchedule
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
private fun cronSummaryText(expr: String?): String = when (val summary = describeCron(expr)) {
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

/**
 * Canvas Schedule screen: Back and the title on the base layer, then a rounded sheet with
 * Upcoming, a switch on each row, a primary New schedule button, and the demo notice.
 * A switch moves on this screen only. The caller decides what that tap means.
 */
@Composable
fun DuaScheduleScreen(
    onBack: () -> Unit,
    onToggle: (DuaScheduleItem) -> Unit,
    onNewSchedule: () -> Unit,
    modifier: Modifier = Modifier,
    items: List<DuaScheduleItem> = DuaScheduleDemoItems,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
    load: ScheduleLoad = ScheduleLoad.Demo,
    onToggleTrigger: (AgentTriggerItem, Boolean) -> Unit = { _, _ -> },
    onRetry: () -> Unit = {},
) {
    val spacing = LocalDuaGenAISpacing.current
    val palette = teamilyPalette()
    val scheme = MaterialTheme.colorScheme
    Box(modifier.fillMaxSize().background(palette.bgLayerBase)) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier
                    .widthIn(max = MaxContentWidth)
                    .fillMaxWidth()
                    .padding(horizontal = spacing.lg, vertical = spacing.sm),
                contentAlignment = Alignment.Center,
            ) {
                DuaIconButton(
                    onClick = onBack,
                    contentDescription = stringResource(R.string.back),
                    modifier = Modifier.align(Alignment.CenterStart),
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = scheme.onSurface)
                }
                Text(
                    stringResource(R.string.schedule_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = scheme.onBackground,
                )
            }
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(palette.bgCanvas, TeamilyShapes.sheetTop)
                    .navigationBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    Modifier
                        .widthIn(max = MaxContentWidth)
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = spacing.lg, vertical = spacing.s12)
                        .testTag("schedule_list"),
                    verticalArrangement = Arrangement.spacedBy(spacing.s12),
                ) {
                    Text(
                        stringResource(R.string.schedule_upcoming),
                        style = DuaGenAITextStyles.eyebrow,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.semantics { heading() },
                    )
                    when (load) {
                        ScheduleLoad.Demo -> DuaCard(Modifier.fillMaxWidth()) {
                            Column {
                                items.forEachIndexed { index, item ->
                                    if (index > 0) DuaDivider()
                                    ScheduleSwitchRow(item, onToggle = { onToggle(item) })
                                }
                            }
                        }
                        ScheduleLoad.Loading -> Box(Modifier.fillMaxWidth().padding(spacing.lg), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(Modifier.testTag("schedule_loading"))
                        }
                        is ScheduleLoad.Failed -> Column(
                            Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(load.message, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                            TextButton(onClick = onRetry, modifier = Modifier.sizeIn(minHeight = 48.dp)) {
                                Text(stringResource(R.string.schedule_retry), color = scheme.primary)
                            }
                        }
                        is ScheduleLoad.Loaded -> if (load.triggers.isEmpty()) {
                            Text(
                                stringResource(R.string.schedule_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = scheme.onSurfaceVariant,
                                modifier = Modifier.testTag("schedule_empty"),
                            )
                        } else {
                            DuaCard(Modifier.fillMaxWidth()) {
                                Column {
                                    load.triggers.forEachIndexed { index, trigger ->
                                        if (index > 0) DuaDivider()
                                        DuaSwitchRow(
                                            title = trigger.prompt.trim().ifEmpty { stringResource(R.string.schedule_untitled) },
                                            summary = cronSummaryText(trigger.cronExpr),
                                            checked = trigger.enabled,
                                            onCheckedChange = { onToggleTrigger(trigger, it) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                    DuaButton(
                        onClick = onNewSchedule,
                        modifier = Modifier.fillMaxWidth().testTag("schedule_new"),
                    ) {
                        Text(stringResource(R.string.schedule_new))
                    }
                    Text(
                        stringResource(if (load == ScheduleLoad.Demo) R.string.schedule_demo_notice else R.string.schedule_live_notice),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(spacing.lg))
    }
}

@Composable
private fun ScheduleSwitchRow(item: DuaScheduleItem, onToggle: () -> Unit) {
    var enabled by rememberSaveable(item.id) { mutableStateOf(item.enabled) }
    DuaSwitchRow(
        title = stringResource(item.titleRes),
        summary = stringResource(item.whenRes),
        checked = enabled,
        onCheckedChange = {
            enabled = it
            onToggle()
        },
    )
}

/**
 * Signed out ([load] null): demo only. The canvas says what Dua AI can schedule is not
 * recorded, so a switch and New schedule show that notice instead of saving a schedule.
 *
 * Signed in: [load] reads the owner's Dua AI schedules, a switch calls [setEnabled] and
 * puts the row back if the server says no, and New schedule runs [onNewSchedule].
 */
@Composable
fun DuaScheduleRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    load: (suspend () -> List<AgentTriggerItem>)? = null,
    setEnabled: (suspend (AgentTriggerItem, Boolean) -> AgentTriggerItem)? = null,
    onNewSchedule: (() -> Unit)? = null,
) {
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val notice = stringResource(R.string.schedule_demo_notice)
    val loadError = stringResource(R.string.schedule_load_error)
    val toggleError = stringResource(R.string.schedule_toggle_error)
    val show: (String) -> Unit = { message ->
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(message)
        }
    }
    var state by remember { mutableStateOf<ScheduleLoad>(if (load == null) ScheduleLoad.Demo else ScheduleLoad.Loading) }
    var reloads by remember { mutableIntStateOf(0) }
    if (load != null) {
        LaunchedEffect(reloads) {
            state = ScheduleLoad.Loading
            state = try {
                ScheduleLoad.Loaded(load())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ScheduleLoad.Failed(e.message?.takeIf { it.isNotBlank() } ?: loadError)
            }
        }
    }
    fun replace(trigger: AgentTriggerItem) {
        val current = state as? ScheduleLoad.Loaded ?: return
        state = ScheduleLoad.Loaded(current.triggers.map { if (it.id == trigger.id) trigger else it })
    }
    DuaScheduleScreen(
        onBack = onBack,
        onToggle = { show(notice) },
        onNewSchedule = { onNewSchedule?.invoke() ?: show(notice) },
        modifier = modifier,
        snackbar = snackbar,
        load = state,
        onToggleTrigger = { trigger, on ->
            val save = setEnabled
            if (save != null) {
                replace(trigger.copy(enabled = on))
                scope.launch {
                    try {
                        replace(save(trigger, on))
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        replace(trigger)
                        show(e.message?.takeIf { it.isNotBlank() } ?: toggleError)
                    }
                }
            }
        },
        onRetry = { reloads++ },
    )
}

@Preview(showBackground = true)
@Composable
private fun DuaScheduleScreenPreview() {
    DuaGenAITheme(darkTheme = false) {
        DuaScheduleScreen(onBack = {}, onToggle = {}, onNewSchedule = {})
    }
}
