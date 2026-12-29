package ai.duagenai.design.feature.agents.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.common.SCHEDULE_PRESETS
import ai.duagenai.design.core.common.parseIsoTimestamp
import ai.duagenai.design.core.common.threadLocal
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.MaxContentWidth
import ai.duagenai.design.core.designsystem.TeamilyMonoStyle
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.designsystem.withTabularNumbers
import ai.duagenai.design.core.model.AgentItem
import ai.duagenai.design.core.model.AgentTriggerItem
import ai.duagenai.design.core.model.AutomationsNotice
import ai.duagenai.design.core.model.WorkflowExecutionItem
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaCard
import ai.duagenai.design.core.ui.DuaChip
import ai.duagenai.design.core.ui.DuaIcons
import ai.duagenai.design.core.ui.DuaStatusMessage
import ai.duagenai.design.core.ui.DuaSubScreenTopBar
import ai.duagenai.design.core.ui.DuaTextButton
import ai.duagenai.design.core.ui.ListErrorState
import ai.duagenai.design.core.ui.ListLoadingState
import ai.duagenai.design.core.ui.UiText
import ai.duagenai.design.core.ui.minTouchTarget
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/** What the schedules pane shows for one agent: its triggers, whether one is loading or being saved, and the last outcome. */
data class AgentAutomationsUi(
    val agent: AgentItem,
    val triggers: List<AgentTriggerItem> = emptyList(),
    val loading: Boolean = false,
    val busy: Boolean = false,
    val notice: AutomationsNotice? = null,
    val error: UiText? = null,
    /** A starter template's prompt: the pane opens on the new-schedule form with it. */
    val draftPrompt: String? = null,
)

/**
 * Read-only schedules of one agent. Creating, editing, deleting, switching and
 * Run now happen on the Schedule screen. A row and "Schedule mein kholo" open it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgentAutomationsScreen(
    state: AgentAutomationsUi,
    onBack: () -> Unit,
    onOpenSchedule: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    Scaffold(
        modifier = modifier.testTag("agent_automations"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            DuaSubScreenTopBar(
                title = stringResource(R.string.automation_title, state.agent.name),
                onBack = onBack,
                backContentDescription = stringResource(R.string.automation_back_cd),
            )
        },
    ) { inner ->
        Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier =
                    Modifier
                        .widthIn(max = MaxContentWidth)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .imePadding()
                        .padding(horizontal = spacing.gutter, vertical = spacing.sm),
                verticalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                val message = state.error?.asString() ?: state.notice?.let { stringResource(it.messageRes()) }
                if (message != null) {
                    DuaStatusMessage(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color =
                            if (state.error !=
                                null
                            ) {
                                MaterialTheme.colorScheme.error
                            } else {
                                teamilyPalette().accentText
                            },
                        liveRegionMode =
                            if (state.error !=
                                null
                            ) {
                                LiveRegionMode.Assertive
                            } else {
                                LiveRegionMode.Polite
                            },
                        modifier = Modifier.testTag("automation_message"),
                    )
                }
                DuaButton(
                    onClick = onOpenSchedule,
                    modifier = Modifier.fillMaxWidth().minTouchTarget().testTag("automation_open_schedule"),
                ) {
                    Text(stringResource(R.string.schedule_open_home), style = DuaGenAITextStyles.button)
                }
                when {
                    state.loading -> {
                        DuaStatusMessage(
                            text = stringResource(R.string.automation_loading),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            liveRegionMode = LiveRegionMode.Polite,
                        )
                    }

                    state.triggers.isEmpty() -> {
                        Text(
                            text = stringResource(R.string.automation_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    else -> {
                        state.triggers.forEach { trigger ->
                            ReadOnlyTriggerRow(trigger = trigger, onOpen = onOpenSchedule)
                        }
                    }
                }
            }
        }
    }
}

private fun AutomationsNotice.messageRes(): Int =
    when (this) {
        AutomationsNotice.Saved -> R.string.automation_notice_saved
        AutomationsNotice.Deleted -> R.string.automation_notice_deleted
        AutomationsNotice.Ran -> R.string.automation_notice_ran
    }

/** One schedule, display only. A tap opens it on the Schedule screen. */
@Composable
private fun ReadOnlyTriggerRow(
    trigger: AgentTriggerItem,
    onOpen: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val presetRes = SCHEDULE_PRESETS.firstOrNull { it.cron == trigger.cronExpr }?.labelRes
    val schedule = presetRes?.let { stringResource(it) } ?: trigger.cronExpr.orEmpty()
    DuaCard(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth().testTag("automation_${trigger.id}"),
    ) {
        Column(Modifier.padding(spacing.lg), verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
            Text(
                text = trigger.prompt,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = schedule,
                style =
                    if (presetRes ==
                        null
                    ) {
                        DuaGenAITextStyles.snippet.merge(TeamilyMonoStyle)
                    } else {
                        DuaGenAITextStyles.snippet
                    },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// ---------------------------------------------------------------- Automations sub-tab

/** What "My Automations" shows: every agent's schedules, or why it has none yet. */
data class MyAutomationsUi(
    /** Null until the first load finishes. */
    val triggers: List<AgentTriggerItem>? = null,
    val loading: Boolean = false,
    val busy: Boolean = false,
    val error: UiText? = null,
    val errorRetryable: Boolean = true,
    val workflowRuns: List<WorkflowExecutionItem>? = null,
    val workflowRunsLoading: Boolean = false,
    val workflowRunsError: UiText? = null,
    val workflowRunsErrorRetryable: Boolean = true,
    val workflowRunBusy: Boolean = false,
)

/** A fixed starter template on the Work or Life chip: glyph, title and the prompt it starts. */
internal data class AutomationTemplate(
    val icon: ImageVector,
    val titleRes: Int,
    val promptRes: Int,
)

internal val WORK_TEMPLATES: List<AutomationTemplate> =
    listOf(
        AutomationTemplate(
            DuaIcons.Bell,
            R.string.automation_tpl_meeting_title,
            R.string.automation_tpl_meeting_prompt,
        ),
        AutomationTemplate(
            DuaIcons.FileText,
            R.string.automation_tpl_brief_title,
            R.string.automation_tpl_brief_prompt,
        ),
        AutomationTemplate(
            DuaIcons.Eye,
            R.string.automation_tpl_competitor_title,
            R.string.automation_tpl_competitor_prompt,
        ),
        AutomationTemplate(
            DuaIcons.FlaskConical,
            R.string.automation_tpl_research_title,
            R.string.automation_tpl_research_prompt,
        ),
    )

internal val LIFE_TEMPLATES: List<AutomationTemplate> =
    listOf(
        AutomationTemplate(
            DuaIcons.Newspaper,
            R.string.automation_tpl_news_title,
            R.string.automation_tpl_news_prompt,
        ),
        AutomationTemplate(
            DuaIcons.Dumbbell,
            R.string.automation_tpl_workout_title,
            R.string.automation_tpl_workout_prompt,
        ),
        AutomationTemplate(
            DuaIcons.ReceiptText,
            R.string.automation_tpl_bills_title,
            R.string.automation_tpl_bills_prompt,
        ),
        AutomationTemplate(
            DuaIcons.Calendar,
            R.string.automation_tpl_weekend_title,
            R.string.automation_tpl_weekend_prompt,
        ),
    )

/**
 * The Automations sub-tab: My Automations / Work / Life
 * chips over every agent's schedules (read-only) or the starter templates.
 * A schedule row opens the Schedule screen for that agent. "Schedule mein kholo"
 * opens it for every agent. A template still starts a new schedule with its prompt.
 */
@Composable
internal fun AutomationsTabContent(
    agents: List<AgentItem>,
    state: MyAutomationsUi,
    query: String,
    contentPadding: PaddingValues,
    onLoad: () -> Unit,
    onOpenSchedule: (agentId: String?) -> Unit,
    onStartTemplate: (String) -> Unit,
    modifier: Modifier = Modifier,
    onSignIn: () -> Unit = {},
    onLoadWorkflowRuns: () -> Unit = {},
    onCancelWorkflowRun: (WorkflowExecutionItem) -> Unit = {},
    onRetryWorkflowRun: (WorkflowExecutionItem) -> Unit = {},
) {
    val spacing = LocalDuaGenAISpacing.current
    var segment by rememberSaveable { mutableStateOf(AutomationsSegment.Mine) }
    LaunchedEffect(agents) { onLoad() }
    LaunchedEffect(segment) {
        if (segment == AutomationsSegment.History) onLoadWorkflowRuns()
    }
    LazyColumn(
        modifier = modifier.testTag("automations_tab"),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(spacing.s12),
    ) {
        item(key = "segments") { AutomationsSegments(segment, onSelect = { segment = it }) }
        when (segment) {
            AutomationsSegment.Mine -> {
                item(key = "open_schedule") {
                    DuaButton(
                        onClick = { onOpenSchedule(null) },
                        modifier = Modifier.fillMaxWidth().minTouchTarget().testTag("automations_open_schedule"),
                    ) {
                        Text(stringResource(R.string.schedule_open_home), style = DuaGenAITextStyles.button)
                    }
                }
                val shown = state.triggers?.filter { triggerMatches(it, query) }
                when {
                    state.error != null -> {
                        item(key = "error") {
                            ListErrorState(
                                message = state.error.asString(),
                                onRetry = onLoad,
                                retryable = state.errorRetryable,
                                onSignIn = onSignIn,
                                retryContentDescription = stringResource(R.string.automation_retry_cd),
                                signInContentDescription = stringResource(R.string.action_sign_in),
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "automations_error",
                            )
                        }
                    }

                    shown == null -> {
                        item(key = "loading") {
                            ListLoadingState(
                                contentDescription = stringResource(R.string.automation_loading),
                                modifier = Modifier.fillMaxWidth().padding(spacing.lg),
                                testTag = "automations_loading",
                            )
                        }
                    }

                    shown.isEmpty() -> {
                        item(key = "empty") {
                            Text(
                                text = stringResource(R.string.automations_mine_empty),
                                style = DuaGenAITextStyles.cardBody,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = spacing.xs, vertical = spacing.smd),
                            )
                        }
                    }

                    else -> {
                        items(shown, key = { it.id }) { trigger ->
                            val agent = agents.firstOrNull { it.id == trigger.agentId }
                            MyAutomationRow(
                                trigger = trigger,
                                agentName = agent?.name.orEmpty(),
                                onOpen = { onOpenSchedule(trigger.agentId) },
                            )
                        }
                    }
                }
            }

            AutomationsSegment.Work, AutomationsSegment.Life -> {
                val templates = if (segment == AutomationsSegment.Work) WORK_TEMPLATES else LIFE_TEMPLATES
                items(templates, key = { it.titleRes }) { template ->
                    AutomationTemplateRow(
                        template = template,
                        onPick = onStartTemplate,
                    )
                }
            }

            AutomationsSegment.History -> {
                val needle = query.trim()
                val shownRuns =
                    state.workflowRuns?.filter {
                        needle.isEmpty() ||
                            it.title.contains(needle, ignoreCase = true) ||
                            it.status.contains(needle, ignoreCase = true)
                    }
                when {
                    state.workflowRunsError != null -> {
                        item(key = "wf_error") {
                            ListErrorState(
                                message = state.workflowRunsError.asString(),
                                onRetry = onLoadWorkflowRuns,
                                retryable = state.workflowRunsErrorRetryable,
                                onSignIn = onSignIn,
                                retryContentDescription = stringResource(R.string.automations_runs_retry_cd),
                                signInContentDescription = stringResource(R.string.action_sign_in),
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "workflow_runs_error",
                            )
                        }
                    }

                    shownRuns == null || state.workflowRunsLoading -> {
                        item(key = "wf_loading") {
                            ListLoadingState(
                                contentDescription = stringResource(R.string.automation_loading),
                                modifier = Modifier.fillMaxWidth().padding(spacing.lg),
                                testTag = "workflow_runs_loading",
                            )
                        }
                    }

                    shownRuns.isEmpty() -> {
                        item(key = "wf_empty") {
                            Text(
                                text = stringResource(R.string.automations_runs_empty),
                                style = DuaGenAITextStyles.cardBody,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = spacing.xs, vertical = spacing.smd),
                            )
                        }
                    }

                    else -> {
                        items(shownRuns, key = { it.id }) { run ->
                            WorkflowRunRow(
                                run = run,
                                busy = state.workflowRunBusy,
                                onCancel = { onCancelWorkflowRun(run) },
                                onRetry = { onRetryWorkflowRun(run) },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** The My Automations / Work / Life / Runs chips: the active one on `navSelected`. */
@Composable
private fun AutomationsSegments(
    selected: AutomationsSegment,
    onSelect: (AutomationsSegment) -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    Row(
        modifier = Modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AutomationsSegment.entries.forEach { option ->
            DuaChip(
                label =
                    stringResource(
                        when (option) {
                            AutomationsSegment.Mine -> R.string.automations_seg_mine
                            AutomationsSegment.Work -> R.string.automations_seg_work
                            AutomationsSegment.Life -> R.string.automations_seg_life
                            AutomationsSegment.History -> R.string.automations_seg_history
                        },
                    ),
                selected = option == selected,
                onClick = { onSelect(option) },
                role = Role.Tab,
            )
        }
    }
}

/** One of the owner's schedules: bolt circle, what it does, when and which agent. A tap opens the Schedule screen. */
@Composable
private fun MyAutomationRow(
    trigger: AgentTriggerItem,
    agentName: String,
    onOpen: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val presetRes = SCHEDULE_PRESETS.firstOrNull { it.cron == trigger.cronExpr }?.labelRes
    val schedule = presetRes?.let { stringResource(it) } ?: trigger.cronExpr.orEmpty()
    val meta = if (agentName.isBlank()) schedule else stringResource(R.string.automation_row_meta, schedule, agentName)
    DuaCard(
        onClick = onOpen,
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag("my_automation_${trigger.id}"),
    ) {
        Row(
            modifier =
                Modifier
                    .padding(start = spacing.s14, end = spacing.smd, top = spacing.s14, bottom = spacing.s14),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier =
                    Modifier
                        .size(sizes.avatarCard - spacing.xs)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurface),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    DuaIcons.Zap,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.size(sizes.iconXl),
                )
            }
            Column(
                modifier =
                    Modifier
                        .weight(1f)
                        .padding(horizontal = spacing.s14),
            ) {
                Text(
                    text = trigger.prompt,
                    style = DuaGenAITextStyles.cardTitle,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        DuaIcons.Clock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(sizes.iconSection),
                    )
                    Spacer(Modifier.width(spacing.xs))
                    Text(
                        text = meta,
                        style =
                            if (presetRes ==
                                null
                            ) {
                                DuaGenAITextStyles.cardBody.merge(TeamilyMonoStyle)
                            } else {
                                DuaGenAITextStyles.cardBody
                            },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val nextRun = if (trigger.enabled) nextRunSummary(trigger.cronExpr)?.asString() else null
                if (nextRun != null) {
                    Text(
                        text = stringResource(R.string.automations_next_run, nextRun),
                        style = DuaGenAITextStyles.meta.withTabularNumbers(),
                        color = teamilyPalette().accentText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                trigger.lastRunAt?.let(::formatLastRunAt)?.let { lastRun ->
                    Text(
                        text = stringResource(R.string.automations_last_run, lastRun),
                        style = DuaGenAITextStyles.meta.withTabularNumbers(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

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

/** One starter template: glyph on `templateIconFill`, title and prompt. Tap starts a schedule with it. */
@Composable
private fun AutomationTemplateRow(
    template: AutomationTemplate,
    onPick: (prompt: String) -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val prompt = stringResource(template.promptRes)
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    DuaCard(
        onClick = { onPick(prompt) },
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag("automation_template_${template.titleRes}"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = spacing.s14, vertical = spacing.s14),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier =
                    Modifier
                        .size(sizes.avatarCard - spacing.xs)
                        .clip(CircleShape)
                        .background(palette.templateIconFill),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    template.icon,
                    contentDescription = null,
                    tint = palette.tabIndicator,
                    modifier = Modifier.size(sizes.iconXl),
                )
            }
            Column(Modifier.weight(1f).padding(start = spacing.s14)) {
                Text(
                    text = stringResource(template.titleRes),
                    style = DuaGenAITextStyles.cardTitle,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = prompt,
                    style = DuaGenAITextStyles.cardBody,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun WorkflowRunRow(
    run: WorkflowExecutionItem,
    busy: Boolean,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val status = run.status.lowercase()
    val canCancel = status in setOf("queued", "running", "waiting")
    val canRetry = status in setOf("failed", "cancelled", "stopped", "timed_out")
    DuaCard(
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag("workflow_run_${run.id}"),
    ) {
        Column(
            modifier = Modifier.padding(spacing.s14),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = run.title,
                    style = DuaGenAITextStyles.cardTitle,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = run.status,
                    style = DuaGenAITextStyles.meta,
                    color = teamilyPalette().accentText,
                )
            }
            run.error?.let { err ->
                DuaStatusMessage(
                    text = err,
                    style = DuaGenAITextStyles.snippet,
                    color = MaterialTheme.colorScheme.error,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    liveRegionMode = LiveRegionMode.Polite,
                )
            }
            if (canCancel || canRetry) {
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    if (canCancel) {
                        DuaTextButton(
                            onClick = onCancel,
                            enabled = !busy,
                            modifier = Modifier.minTouchTarget(),
                        ) {
                            Text(stringResource(R.string.automations_run_cancel), style = DuaGenAITextStyles.button)
                        }
                    }
                    if (canRetry) {
                        DuaButton(
                            onClick = onRetry,
                            enabled = !busy,
                            modifier = Modifier.minTouchTarget(),
                        ) {
                            Text(stringResource(R.string.automations_run_retry), style = DuaGenAITextStyles.button)
                        }
                    }
                }
            }
        }
    }
}

/** Computes a compact next-run label from a 5-field cron expression (`min hour dom mon dow`). */
internal fun nextRunSummary(cronExpr: String?): UiText? {
    val parts = cronExpr?.trim()?.split(Regex("\\s+")) ?: return null
    if (parts.size != 5) return null
    if (parts[2] != "*" || parts[3] != "*" || parts[4] != "*") return null
    val min = parts[0].toIntOrNull()
    val hour = parts[1].toIntOrNull()
    return when {
        parts[0] == "0" && parts[1] == "*" -> {
            UiText.StringResource(R.string.automations_next_run_hourly)
        }

        parts[0].startsWith("*/") && parts[1] == "*" -> {
            UiText.StringResource(R.string.automations_next_run_interval, parts[0].drop(2))
        }

        min != null && hour != null && hour in 0..23 && min in 0..59 -> {
            UiText.StringResource(R.string.automations_next_run_daily, hour, min)
        }

        else -> {
            null
        }
    }
}
