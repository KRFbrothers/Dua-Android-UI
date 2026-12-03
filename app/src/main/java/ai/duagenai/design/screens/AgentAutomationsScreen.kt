package ai.duagenai.design.screens

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.MaxContentWidth
import ai.duagenai.design.core.ui.minTouchTarget
import ai.duagenai.design.data.AgentItem
import ai.duagenai.design.data.AgentTriggerItem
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
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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

/** What the schedules pane shows for one agent: its triggers, whether one is loading or being saved, and the last outcome. */
data class AgentAutomationsUi(
    val agent: AgentItem,
    val triggers: List<AgentTriggerItem> = emptyList(),
    val loading: Boolean = false,
    val busy: Boolean = false,
    val notice: AutomationsNotice? = null,
    val error: String? = null,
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
    var editing by rememberSaveable { mutableStateOf("") }
    var prompt by rememberSaveable { mutableStateOf("") }
    var cron by rememberSaveable { mutableStateOf("") }
    val existing = state.triggers.firstOrNull { it.id == editing }

    BackHandler(onBack = if (editing.isNotEmpty()) ({ editing = "" }) else onBack)

    Scaffold(
        modifier = modifier.testTag("agent_automations"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.automation_title, state.agent.name),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = if (editing.isNotEmpty()) ({ editing = "" }) else onBack,
                        modifier = Modifier.minTouchTarget(),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.automation_back_cd),
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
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
                        color = if (state.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("automation_message"),
                    )
                }
                if (editing.isNotEmpty()) {
                    OutlinedTextField(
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
                            FilterChip(
                                selected = cron.trim() == preset.cron,
                                onClick = { cron = preset.cron },
                                label = { Text(stringResource(preset.labelRes)) },
                                modifier = Modifier.testTag("automation_preset_${preset.cron.replace(' ', '_')}"),
                            )
                        }
                    }
                    OutlinedTextField(
                        value = cron,
                        onValueChange = { cron = it.take(100) },
                        singleLine = true,
                        isError = cron.isNotBlank() && !isValidCronShape(cron),
                        label = { Text(stringResource(R.string.automation_cron_label)) },
                        supportingText = { Text(stringResource(R.string.automation_cron_hint)) },
                        modifier = Modifier.fillMaxWidth().testTag("automation_cron"),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                        Button(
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
                } else {
                    Button(
                        onClick = {
                            prompt = ""
                            cron = ""
                            editing = NEW_TRIGGER
                        },
                        modifier = Modifier.minTouchTarget().testTag("automation_add"),
                    ) { Text(stringResource(R.string.automation_add), style = DuaGenAITextStyles.button) }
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
    OutlinedCard(modifier = Modifier.fillMaxWidth().testTag("automation_${trigger.id}")) {
        Column(Modifier.padding(spacing.md), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = trigger.prompt,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = schedule,
                        style = DuaGenAITextStyles.snippet,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (!trigger.lastRunAt.isNullOrBlank()) {
                        Text(
                            text = stringResource(R.string.automation_last_run, trigger.lastRunAt),
                            style = DuaGenAITextStyles.snippet,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Switch(
                    checked = trigger.enabled,
                    onCheckedChange = { onToggle() },
                    enabled = !busy,
                    modifier = Modifier.minTouchTarget().semantics { contentDescription = switchCd },
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                OutlinedButton(onClick = onRun, enabled = !busy, modifier = Modifier.minTouchTarget().testTag("automation_run_${trigger.id}")) {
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

/** One agent in the Automations tab: tap to open its schedules. */
@Composable
internal fun AgentAutomationRow(agent: AgentItem, onOpen: () -> Unit) {
    val spacing = LocalDuaGenAISpacing.current
    val cd = stringResource(R.string.automation_open_cd, agent.name)
    OutlinedCard(
        onClick = onOpen,
        modifier = Modifier
            .fillMaxWidth()
            .minTouchTarget()
            .testTag("automation_agent_${agent.id}")
            .semantics { contentDescription = cd },
    ) {
        Column(Modifier.padding(spacing.md)) {
            Text(
                text = agent.name,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(R.string.automation_row_hint),
                style = DuaGenAITextStyles.snippet,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
