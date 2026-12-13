package ai.duagenai.design.screens

import ai.duagenai.design.core.ui.DuaTextField
import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.feature.agents.AutomationsSegment
import ai.duagenai.design.feature.agents.triggerMatches
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import ai.duagenai.design.core.designsystem.MaxContentWidth
import ai.duagenai.design.core.ui.minTouchTarget
import ai.duagenai.design.data.AgentItem
import ai.duagenai.design.data.AgentTriggerItem
import ai.duagenai.design.data.WorkflowExecutionItem
import ai.duagenai.design.feature.agents.AutomationsNotice
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import ai.duagenai.design.core.ui.DuaSubScreenTopBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import ai.duagenai.design.core.ui.DuaSwitch
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.DuaChip
import ai.duagenai.design.core.ui.DuaCard
import ai.duagenai.design.core.ui.DuaIconButton
import ai.duagenai.design.core.designsystem.TeamilyShapes
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** What the schedules pane shows for one agent: its triggers, whether one is loading or being saved, and the last outcome. */
data class AgentAutomationsUi(
    val agent: AgentItem,
    val triggers: List<AgentTriggerItem> = emptyList(),
    val loading: Boolean = false,
    val busy: Boolean = false,
    val notice: AutomationsNotice? = null,
    val error: String? = null,
    /** A starter template's prompt: the pane opens on the new-schedule form with it. */
    val draftPrompt: String? = null,
)

/** A ready schedule the owner can pick; times are IST, which is what the backend worker reads. */
internal data class SchedulePreset(val labelRes: Int, val cron: String)

internal val SCHEDULE_PRESETS: List<SchedulePreset> = listOf(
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
internal fun canSaveTrigger(prompt: String, cron: String): Boolean = prompt.isNotBlank() && isValidCronShape(cron)

/**
 * The schedules of one agent (backend `GET/POST/PUT/DELETE /api/agents/:id/triggers`, run with
 * `POST .../run`). It replaces the Agents tab in the same window while open (not a dialog). The list
 * shows each schedule with an on/off switch, Run now, Edit and Delete; Add or Edit opens the editor.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgentAutomationsScreen(
    state: AgentAutomationsUi,
    onBack: () -> Unit,
    onSave: (existing: AgentTriggerItem?, cron: String, prompt: String, enabled: Boolean) -> Unit,
    onToggle: (AgentTriggerItem) -> Unit,
    onRun: (AgentTriggerItem) -> Unit,
    onDelete: (AgentTriggerItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    // "" = list, NEW = a new schedule, otherwise the id of the schedule being edited.
    var editing by rememberSaveable { mutableStateOf(if (state.draftPrompt != null) NEW_TRIGGER else "") }
    var prompt by rememberSaveable { mutableStateOf(state.draftPrompt.orEmpty()) }
    var cron by rememberSaveable { mutableStateOf("") }
    val existing = state.triggers.firstOrNull { it.id == editing }

    BackHandler(onBack = if (editing.isNotEmpty()) ({ editing = "" }) else onBack)

    Scaffold(
        modifier = modifier.testTag("agent_automations"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            DuaSubScreenTopBar(
                title = stringResource(R.string.automation_title, state.agent.name),
                onBack = if (editing.isNotEmpty()) ({ editing = "" }) else onBack,
                backContentDescription = stringResource(R.string.automation_back_cd),
            )
        },
    ) { inner ->
        Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier
                    .widthIn(max = MaxContentWidth)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .imePadding()
                    .padding(horizontal = spacing.gutter, vertical = spacing.sm),
                verticalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                val message = state.error ?: state.notice?.let { stringResource(it.messageRes()) }
                if (message != null) {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (state.error != null) MaterialTheme.colorScheme.error else teamilyPalette().accentText,
                        modifier = Modifier.testTag("automation_message"),
                    )
                }
                if (editing.isNotEmpty()) {
                    // Automation detail: the editor sits in one outlined card.
                    DuaCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(spacing.lg),
                            verticalArrangement = Arrangement.spacedBy(spacing.md),
                        ) {
                            DuaTextField(
                                value = prompt,
                                onValueChange = { prompt = it.take(2000) },
                                minLines = 3,
                                label = { Text(stringResource(R.string.automation_prompt_label)) },
                                modifier = Modifier.fillMaxWidth().testTag("automation_prompt"),
                            )
                            Text(
                                text = stringResource(R.string.automation_schedule_label),
                                style = DuaGenAITextStyles.rowTitle,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                                verticalArrangement = Arrangement.spacedBy(spacing.xs),
                            ) {
                                SCHEDULE_PRESETS.forEach { preset ->
                                    DuaChip(
                                        selected = cron.trim() == preset.cron,
                                        onClick = { cron = preset.cron },
                                        label = stringResource(preset.labelRes),
                                        modifier = Modifier.testTag("automation_preset_${preset.cron.replace(' ', '_')}"),
                                    )
                                }
                            }
                            DuaTextField(
                                value = cron,
                                onValueChange = { cron = it.take(100) },
                                singleLine = true,
                                isError = cron.isNotBlank() && !isValidCronShape(cron),
                                label = { Text(stringResource(R.string.automation_cron_label)) },
                                supportingText = { Text(stringResource(R.string.automation_cron_hint)) },
                                modifier = Modifier.fillMaxWidth().testTag("automation_cron"),
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                                DuaButton(
                                    onClick = {
                                        onSave(existing, cron.trim(), prompt.trim(), existing?.enabled ?: true)
                                        editing = ""
                                    },
                                    enabled = canSaveTrigger(prompt, cron) && !state.busy,
                                    modifier = Modifier.minTouchTarget().testTag("automation_save"),
                                ) { Text(stringResource(R.string.automation_save), style = DuaGenAITextStyles.button) }
                                TextButton(onClick = { editing = "" }, modifier = Modifier.minTouchTarget()) {
                                    Text(stringResource(R.string.automation_cancel), style = DuaGenAITextStyles.button)
                                }
                            }
                        }
                    }
                } else {
                    DuaButton(
                        onClick = {
                            prompt = ""
                            cron = ""
                            editing = NEW_TRIGGER
                        },
                        modifier = Modifier.fillMaxWidth().minTouchTarget().testTag("automation_add"),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(spacing.xs))
                        Text(stringResource(R.string.automation_add), style = DuaGenAITextStyles.button)
                    }
                    when {
                        state.loading -> Text(
                            text = stringResource(R.string.automation_loading),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        state.triggers.isEmpty() -> Text(
                            text = stringResource(R.string.automation_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        else -> state.triggers.forEach { trigger ->
                            TriggerCard(
                                trigger = trigger,
                                busy = state.busy,
                                onToggle = { onToggle(trigger) },
                                onRun = { onRun(trigger) },
                                onEdit = {
                                    prompt = trigger.prompt
                                    cron = trigger.cronExpr.orEmpty()
                                    editing = trigger.id
                                },
                                onDelete = { onDelete(trigger) },
                            )
                        }
                    }
                }
            }
        }
    }
}

private const val NEW_TRIGGER = "new"

private fun AutomationsNotice.messageRes(): Int = when (this) {
    AutomationsNotice.Saved -> R.string.automation_notice_saved
    AutomationsNotice.Deleted -> R.string.automation_notice_deleted
    AutomationsNotice.Ran -> R.string.automation_notice_ran
}

/** One schedule: what it does, when, an on/off switch, and Run now, Edit and Delete. */
@Composable
private fun TriggerCard(
    trigger: AgentTriggerItem,
    busy: Boolean,
    onToggle: () -> Unit,
    onRun: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val presetRes = SCHEDULE_PRESETS.firstOrNull { it.cron == trigger.cronExpr }?.labelRes
    val schedule = presetRes?.let { stringResource(it) } ?: trigger.cronExpr.orEmpty()
    val switchCd = stringResource(R.string.automation_switch_cd, trigger.prompt)
    DuaCard(modifier = Modifier.fillMaxWidth().testTag("automation_${trigger.id}")) {
        Column(Modifier.padding(spacing.lg), verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                    Text(
                        text = trigger.prompt,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Status pill: Active on primaryContainer, Paused on secondaryContainer.
                        Text(
                            text = stringResource(
                                if (trigger.enabled) R.string.automation_status_active else R.string.automation_status_paused,
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (trigger.enabled) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (trigger.enabled) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.secondaryContainer
                                    },
                                )
                                .padding(horizontal = spacing.sm, vertical = spacing.xxs),
                        )
                        Text(
                            text = schedule,
                            style = DuaGenAITextStyles.snippet,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (!trigger.lastRunAt.isNullOrBlank()) {
                        Text(
                            text = stringResource(R.string.automation_last_run, trigger.lastRunAt),
                            style = DuaGenAITextStyles.snippet,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                DuaSwitch(
                    checked = trigger.enabled,
                    onCheckedChange = { onToggle() },
                    enabled = !busy,
                    contentDescription = switchCd,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                DuaButton(onClick = onRun, enabled = !busy, modifier = Modifier.minTouchTarget().testTag("automation_run_${trigger.id}")) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(spacing.xxs))
                    Text(stringResource(R.string.automation_run), style = DuaGenAITextStyles.button)
                }
                TextButton(onClick = onEdit, modifier = Modifier.minTouchTarget().testTag("automation_edit_${trigger.id}")) {
                    Text(stringResource(R.string.automation_edit), style = DuaGenAITextStyles.button)
                }
                TextButton(onClick = onDelete, enabled = !busy, modifier = Modifier.minTouchTarget().testTag("automation_delete_${trigger.id}")) {
                    Text(stringResource(R.string.automation_delete), style = DuaGenAITextStyles.button)
                }
            }
        }
    }
}

/* ---------------------------------------------------------------- Automations sub-tab */

/** What "My Automations" shows: every agent's schedules, or why it has none yet. */
data class MyAutomationsUi(
    /** Null until the first load finishes. */
    val triggers: List<AgentTriggerItem>? = null,
    val loading: Boolean = false,
    val busy: Boolean = false,
    val error: String? = null,
    val workflowRuns: List<WorkflowExecutionItem>? = null,
    val workflowRunsLoading: Boolean = false,
    val workflowRunsError: String? = null,
    val workflowRunBusy: Boolean = false,
)

/** A fixed starter template on the Work or Life chip: glyph, title and the prompt it starts. */
internal data class AutomationTemplate(val icon: ImageVector, val titleRes: Int, val promptRes: Int)

internal val WORK_TEMPLATES: List<AutomationTemplate> = listOf(
    AutomationTemplate(Icons.Outlined.NotificationsNone, R.string.automation_tpl_meeting_title, R.string.automation_tpl_meeting_prompt),
    AutomationTemplate(Icons.AutoMirrored.Outlined.Article, R.string.automation_tpl_brief_title, R.string.automation_tpl_brief_prompt),
    AutomationTemplate(Icons.Outlined.Visibility, R.string.automation_tpl_competitor_title, R.string.automation_tpl_competitor_prompt),
    AutomationTemplate(Icons.Outlined.Science, R.string.automation_tpl_research_title, R.string.automation_tpl_research_prompt),
)

internal val LIFE_TEMPLATES: List<AutomationTemplate> = listOf(
    AutomationTemplate(Icons.Outlined.Newspaper, R.string.automation_tpl_news_title, R.string.automation_tpl_news_prompt),
    AutomationTemplate(Icons.Outlined.FitnessCenter, R.string.automation_tpl_workout_title, R.string.automation_tpl_workout_prompt),
    AutomationTemplate(Icons.AutoMirrored.Outlined.ReceiptLong, R.string.automation_tpl_bills_title, R.string.automation_tpl_bills_prompt),
    AutomationTemplate(Icons.Outlined.Event, R.string.automation_tpl_weekend_title, R.string.automation_tpl_weekend_prompt),
)

/**
 * The Automations sub-tab: My Automations / Work / Life
 * chips over either every agent's schedules (with on/off switches) or the
 * starter templates. Tapping a schedule opens its agent's schedules; tapping a
 * template opens a new schedule with the template's prompt.
 */
@Composable
internal fun AutomationsTabContent(
    agents: List<AgentItem>,
    state: MyAutomationsUi,
    query: String,
    contentPadding: PaddingValues,
    onLoad: () -> Unit,
    onOpenAgent: (AgentItem) -> Unit,
    onToggle: (AgentTriggerItem) -> Unit,
    onStartTemplate: (String) -> Unit,
    modifier: Modifier = Modifier,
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
                val shown = state.triggers?.filter { triggerMatches(it, query) }
                when {
                    state.error != null -> item(key = "error") {
                        ListErrorState(
                            message = state.error,
                            onRetry = onLoad,
                            retryable = true,
                            onSignIn = {},
                            retryContentDescription = stringResource(R.string.automation_retry_cd),
                            signInContentDescription = stringResource(R.string.automation_retry_cd),
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "automations_error",
                        )
                    }
                    shown == null -> item(key = "loading") {
                        ListLoadingState(
                            contentDescription = stringResource(R.string.automation_loading),
                            modifier = Modifier.fillMaxWidth().padding(spacing.lg),
                            testTag = "automations_loading",
                        )
                    }
                    shown.isEmpty() -> item(key = "empty") {
                        Text(
                            text = stringResource(R.string.automations_mine_empty),
                            style = DuaGenAITextStyles.cardBody,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = spacing.xs, vertical = spacing.smd),
                        )
                    }
                    else -> items(shown, key = { it.id }) { trigger ->
                        val agent = agents.firstOrNull { it.id == trigger.agentId }
                        MyAutomationRow(
                            trigger = trigger,
                            agentName = agent?.name.orEmpty(),
                            busy = state.busy,
                            onOpen = { agent?.let(onOpenAgent) },
                            onToggle = { onToggle(trigger) },
                        )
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
                val shownRuns = state.workflowRuns?.filter {
                    needle.isEmpty() ||
                        it.title.contains(needle, ignoreCase = true) ||
                        it.status.contains(needle, ignoreCase = true)
                }
                when {
                    state.workflowRunsError != null -> item(key = "wf_error") {
                        ListErrorState(
                            message = state.workflowRunsError,
                            onRetry = onLoadWorkflowRuns,
                            retryable = true,
                            onSignIn = {},
                            retryContentDescription = stringResource(R.string.automations_runs_retry_cd),
                            signInContentDescription = stringResource(R.string.automations_runs_retry_cd),
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "workflow_runs_error",
                        )
                    }
                    shownRuns == null || state.workflowRunsLoading -> item(key = "wf_loading") {
                        ListLoadingState(
                            contentDescription = stringResource(R.string.automation_loading),
                            modifier = Modifier.fillMaxWidth().padding(spacing.lg),
                            testTag = "workflow_runs_loading",
                        )
                    }
                    shownRuns.isEmpty() -> item(key = "wf_empty") {
                        Text(
                            text = stringResource(R.string.automations_runs_empty),
                            style = DuaGenAITextStyles.cardBody,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = spacing.xs, vertical = spacing.smd),
                        )
                    }
                    else -> items(shownRuns, key = { it.id }) { run ->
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

/** The My Automations / Work / Life / Runs chips: the active one on `navSelected`. */
@Composable
private fun AutomationsSegments(selected: AutomationsSegment, onSelect: (AutomationsSegment) -> Unit) {
    val spacing = LocalDuaGenAISpacing.current
    Row(
        modifier = Modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AutomationsSegment.entries.forEach { option ->
            DuaChip(
                label = stringResource(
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

/** One of the owner's schedules: bolt circle, what it does, when and which agent, and an on/off switch. */
@Composable
private fun MyAutomationRow(
    trigger: AgentTriggerItem,
    agentName: String,
    busy: Boolean,
    onOpen: () -> Unit,
    onToggle: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    val presetRes = SCHEDULE_PRESETS.firstOrNull { it.cron == trigger.cronExpr }?.labelRes
    val schedule = presetRes?.let { stringResource(it) } ?: trigger.cronExpr.orEmpty()
    val meta = if (agentName.isBlank()) schedule else stringResource(R.string.automation_row_meta, schedule, agentName)
    val switchCd = stringResource(R.string.automation_switch_cd, trigger.prompt)
    DuaCard(
        onClick = onOpen,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("my_automation_${trigger.id}"),
    ) {
        Row(
            modifier = Modifier.padding(start = spacing.s14, end = spacing.smd, top = spacing.s14, bottom = spacing.s14),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(sizes.avatarCard - spacing.xs)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurface),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.Bolt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.size(sizes.iconXl),
                )
            }
            Column(
                modifier = Modifier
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
                        Icons.Outlined.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(sizes.iconSection),
                    )
                    Spacer(Modifier.width(spacing.xs))
                    Text(
                        text = meta,
                        style = DuaGenAITextStyles.cardBody,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val nextRun = if (trigger.enabled) nextRunSummary(trigger.cronExpr) else null
                if (nextRun != null) {
                    Text(
                        text = stringResource(R.string.automations_next_run, nextRun),
                        style = DuaGenAITextStyles.meta,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                trigger.lastRunAt?.let { lastRun ->
                    Text(
                        text = stringResource(R.string.automations_last_run, lastRun.take(16).replace('T', ' ')),
                        style = DuaGenAITextStyles.meta,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            DuaSwitch(
                checked = trigger.enabled,
                onCheckedChange = { onToggle() },
                enabled = !busy,
                contentDescription = switchCd,
            )
        }
    }
}

/** One starter template: glyph on `templateIconFill`, title and prompt. Tap starts a schedule with it. */
@Composable
private fun AutomationTemplateRow(template: AutomationTemplate, onPick: (prompt: String) -> Unit) {
    val spacing = LocalDuaGenAISpacing.current
    val prompt = stringResource(template.promptRes)
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    DuaCard(
        onClick = { onPick(prompt) },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("automation_template_${template.titleRes}"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = spacing.s14, vertical = spacing.s14),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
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
        modifier = Modifier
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
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            run.error?.let { err ->
                Text(
                    text = err,
                    style = DuaGenAITextStyles.snippet,
                    color = MaterialTheme.colorScheme.error,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (canCancel || canRetry) {
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    if (canCancel) {
                        TextButton(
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
internal fun nextRunSummary(cronExpr: String?): String? {
    val parts = cronExpr?.trim()?.split(Regex("\\s+")) ?: return null
    if (parts.size != 5) return null
    if (parts[2] != "*" || parts[3] != "*" || parts[4] != "*") return null
    val min = parts[0].toIntOrNull()
    val hour = parts[1].toIntOrNull()
    return when {
        parts[0] == "0" && parts[1] == "*" -> "Next hour (:00)"
        parts[0].startsWith("*/") && parts[1] == "*" -> "Every ${parts[0].drop(2)}m"
        min != null && hour != null && hour in 0..23 && min in 0..59 ->
            String.format(java.util.Locale.US, "%02d:%02d IST", hour, min)
        else -> null
    }
}
