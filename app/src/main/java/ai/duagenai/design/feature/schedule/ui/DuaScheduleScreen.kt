package ai.duagenai.design.feature.schedule.ui

import ai.duagenai.design.core.network.safeUserMessage
import ai.duagenai.design.core.ui.DuaLoadingIndicator
import android.util.Log
import ai.duagenai.design.core.ui.DuaStatusMessage
import ai.duagenai.design.core.ui.DuaTextButton
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.material.icons.outlined.Schedule
import ai.duagenai.design.core.ui.DuaEmptyState
import ai.duagenai.design.core.ui.DuaEmptyIcon
import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.MaxContentWidth
import ai.duagenai.design.core.designsystem.TeamilyMonoStyle
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.ui.DuaAlertDialog
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.DuaCard
import ai.duagenai.design.core.ui.DuaChip
import ai.duagenai.design.core.ui.DuaDivider
import ai.duagenai.design.core.ui.DuaIconButton
import ai.duagenai.design.core.ui.DuaSwitchRow
import ai.duagenai.design.core.ui.DuaTextField
import ai.duagenai.design.core.ui.minTouchTarget
import ai.duagenai.design.core.model.AgentTriggerItem
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import ai.duagenai.design.core.common.cronSummaryText
import ai.duagenai.design.core.common.SCHEDULE_PRESETS
import ai.duagenai.design.core.common.canSaveTrigger
import ai.duagenai.design.core.common.isValidCronShape
import ai.duagenai.design.core.ui.DuaIcons

/**
 * What the Schedule screen shows. [Demo] is signed out: no saved rows.
 * The other three are the signed-in owner's Dua AI schedules from `GET /api/agents/dua-ai/triggers`.
 */
sealed interface ScheduleLoad {
    data object Demo : ScheduleLoad
    data object Loading : ScheduleLoad
    data class Failed(val message: String) : ScheduleLoad
    data class Loaded(val triggers: List<AgentTriggerItem>) : ScheduleLoad
}

private const val NEW_TRIGGER = "new"

/**
 * Schedule screen: Back and the title, then Upcoming.
 * Signed out ([ScheduleLoad.Demo]) shows the empty line. Signed in shows the rows.
 * Create, edit, delete and Run now live here when [onSave] is set. The editor is the
 * one that used to sit on Agents > Automations.
 */
@Composable
fun DuaScheduleScreen(
    onBack: () -> Unit,
    onNewSchedule: () -> Unit,
    modifier: Modifier = Modifier,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
    load: ScheduleLoad = ScheduleLoad.Demo,
    onToggleTrigger: (AgentTriggerItem, Boolean) -> Unit = { _, _ -> },
    onRetry: () -> Unit = {},
    onSave: ((existing: AgentTriggerItem?, cron: String, prompt: String, enabled: Boolean) -> Unit)? = null,
    onRun: ((AgentTriggerItem) -> Unit)? = null,
    onDelete: ((AgentTriggerItem) -> Unit)? = null,
    busy: Boolean = false,
    draftPrompt: String? = null,
    onDraftConsumed: () -> Unit = {},
    message: String? = null,
) {
    val spacing = LocalDuaGenAISpacing.current
    val palette = teamilyPalette()
    val scheme = MaterialTheme.colorScheme
    val canEdit = onSave != null
    var editing by rememberSaveable { mutableStateOf("") }
    var prompt by rememberSaveable { mutableStateOf("") }
    var cron by rememberSaveable { mutableStateOf("") }
    var pendingDeleteId by rememberSaveable { mutableStateOf<String?>(null) }
    val triggers = (load as? ScheduleLoad.Loaded)?.triggers.orEmpty()
    val existing = triggers.firstOrNull { it.id == editing }
    LaunchedEffect(draftPrompt) {
        if (!draftPrompt.isNullOrBlank() && canEdit) {
            prompt = draftPrompt.take(2000)
            cron = ""
            editing = NEW_TRIGGER
            onDraftConsumed()
        }
    }
    val closeEditor: () -> Unit = { editing = "" }
    BackHandler(enabled = editing.isNotEmpty(), onBack = closeEditor)
    val goBack: () -> Unit = if (editing.isNotEmpty()) closeEditor else onBack
    val newSchedule: () -> Unit = {
        if (canEdit) {
            prompt = ""
            cron = ""
            editing = NEW_TRIGGER
        } else {
            onNewSchedule()
        }
    }
    Box(modifier.fillMaxSize().background(palette.bgCanvas)) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                Modifier
                    .widthIn(max = MaxContentWidth)
                    .fillMaxWidth()
                    .padding(horizontal = spacing.lg, vertical = spacing.smd),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DuaIconButton(
                    onClick = goBack,
                    contentDescription = stringResource(R.string.back),
                ) {
                    Icon(DuaIcons.Back, contentDescription = null, tint = scheme.onSurface)
                }
                Text(
                    stringResource(R.string.schedule_title),
                    style = DuaGenAITextStyles.innerTitle,
                    color = scheme.onBackground,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = spacing.s12)
                        .semantics { heading() },
                )
                if (editing.isEmpty()) {
                    DuaIconButton(
                        onClick = newSchedule,
                        contentDescription = stringResource(R.string.schedule_new),
                        primary = true,
                        modifier = Modifier.testTag("schedule_new"),
                    ) {
                        Icon(DuaIcons.Add, contentDescription = null)
                    }
                }
            }
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .navigationBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    Modifier
                        .widthIn(max = MaxContentWidth)
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .imePadding()
                        .padding(horizontal = spacing.lg, vertical = spacing.s12)
                        .testTag("schedule_list"),
                    verticalArrangement = Arrangement.spacedBy(spacing.s12),
                ) {
                    if (triggers.isNotEmpty()) {
                        Text(
                            stringResource(R.string.schedule_upcoming).uppercase(),
                            style = DuaGenAITextStyles.eyebrow,
                            color = scheme.onSurfaceVariant,
                            modifier = Modifier.semantics { heading() },
                        )
                    }
                    if (message != null) {
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                            modifier = Modifier.testTag("schedule_message"),
                        )
                    }
                    if (editing.isNotEmpty() && canEdit) {
                        if (editing == NEW_TRIGGER) {
                            Text(
                                stringResource(R.string.automation_add),
                                style = DuaGenAITextStyles.rowTitle,
                                color = scheme.onSurface,
                            )
                        }
                        ScheduleTriggerEditor(
                            prompt = prompt,
                            cron = cron,
                            busy = busy,
                            onPrompt = { prompt = it.take(2000) },
                            onCron = { cron = it.take(100) },
                            onSave = {
                                onSave?.invoke(existing, cron.trim(), prompt.trim(), existing?.enabled ?: true)
                                editing = ""
                            },
                            onCancel = closeEditor,
                        )
                    } else when (load) {
                        ScheduleLoad.Demo -> ScheduleEmpty(newSchedule)
                        ScheduleLoad.Loading -> Box(Modifier.fillMaxWidth().padding(spacing.lg), contentAlignment = Alignment.Center) {
                            DuaLoadingIndicator(
                                contentDescription = stringResource(R.string.schedule_loading_cd),
                                modifier = Modifier.testTag("schedule_loading"),
                            )
                        }
                        is ScheduleLoad.Failed -> Column(
                            Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            DuaStatusMessage(
                                text = load.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = scheme.onSurfaceVariant,
                                liveRegionMode = LiveRegionMode.Assertive,
                            )
                            DuaTextButton(onClick = onRetry, modifier = Modifier.sizeIn(minHeight = 48.dp)) {
                                Text(stringResource(R.string.schedule_retry), color = teamilyPalette().accentText)
                            }
                        }
                        is ScheduleLoad.Loaded -> if (load.triggers.isEmpty()) {
                            ScheduleEmpty(newSchedule)
                        } else {
                            load.triggers.forEach { trigger ->
                                DuaCard(Modifier.fillMaxWidth()) {
                                    if (canEdit) {
                                        ScheduleTriggerCard(
                                            trigger = trigger,
                                            busy = busy,
                                            onToggle = { onToggleTrigger(trigger, !trigger.enabled) },
                                            onRun = onRun?.let { run -> { run(trigger) } },
                                            onEdit = {
                                                prompt = trigger.prompt
                                                cron = trigger.cronExpr.orEmpty()
                                                editing = trigger.id
                                            },
                                            onDelete = onDelete?.let { { pendingDeleteId = trigger.id } },
                                        )
                                    } else {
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
                    if (editing.isEmpty()) {
                        Text(
                            stringResource(if (load == ScheduleLoad.Demo) R.string.schedule_demo_notice else R.string.schedule_live_notice),
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(spacing.lg))
    }

    triggers.firstOrNull { it.id == pendingDeleteId }?.let { trigger ->
        val title = trigger.prompt.trim().ifEmpty { stringResource(R.string.schedule_untitled) }
        DuaAlertDialog(
            onDismissRequest = { pendingDeleteId = null },
            title = { Text(stringResource(R.string.schedule_delete_title)) },
            text = { Text(stringResource(R.string.schedule_delete_body, title)) },
            confirmButton = {
                DuaButton(
                    variant = DuaButtonVariant.Destructive,
                    onClick = {
                        pendingDeleteId = null
                        onDelete?.invoke(trigger)
                    },
                    modifier = Modifier.testTag("schedule_delete_confirm"),
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                DuaButton(
                    variant = DuaButtonVariant.Outline,
                    onClick = { pendingDeleteId = null },
                    modifier = Modifier.testTag("schedule_delete_cancel"),
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

/** No schedules yet: the clock, what a schedule does and New schedule. */
@Composable
private fun ScheduleEmpty(onNew: () -> Unit) {
    DuaEmptyState(
        title = stringResource(R.string.schedule_empty),
        body = stringResource(R.string.schedule_empty_body),
        actionLabel = stringResource(R.string.schedule_new),
        onAction = onNew,
        icon = { DuaEmptyIcon(Icons.Outlined.Schedule) },
        modifier = Modifier.testTag("schedule_empty"),
    )
}

/** The new-schedule form: prompt, preset chips and the five-field cron line. */
@Composable
private fun ScheduleTriggerEditor(
    prompt: String,
    cron: String,
    busy: Boolean,
    onPrompt: (String) -> Unit,
    onCron: (String) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    DuaCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            DuaTextField(
                value = prompt,
                onValueChange = onPrompt,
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
                        onClick = { onCron(preset.cron) },
                        label = stringResource(preset.labelRes),
                        modifier = Modifier.testTag("automation_preset_${preset.cron.replace(' ', '_')}"),
                    )
                }
            }
            DuaTextField(
                value = cron,
                onValueChange = onCron,
                textStyle = MaterialTheme.typography.bodyLarge.merge(TeamilyMonoStyle),
                singleLine = true,
                isError = cron.isNotBlank() && !isValidCronShape(cron),
                label = { Text(stringResource(R.string.automation_cron_label)) },
                supportingText = { Text(stringResource(R.string.automation_cron_hint)) },
                modifier = Modifier.fillMaxWidth().testTag("automation_cron"),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                DuaButton(
                    onClick = onSave,
                    enabled = canSaveTrigger(prompt, cron) && !busy,
                    modifier = Modifier.minTouchTarget().testTag("automation_save"),
                ) { Text(stringResource(R.string.automation_save), style = DuaGenAITextStyles.button) }
                DuaTextButton(onClick = onCancel, modifier = Modifier.minTouchTarget()) {
                    Text(stringResource(R.string.automation_cancel), style = DuaGenAITextStyles.button)
                }
            }
        }
    }
}

/**
 * One schedule on the Schedule screen: the on/off row, then Run now, Edit and Delete.
 * The title row matches [DuaSwitchRow] so the switch stays one toggleable node.
 */
@Composable
private fun ScheduleTriggerCard(
    trigger: AgentTriggerItem,
    busy: Boolean,
    onToggle: () -> Unit,
    onRun: (() -> Unit)?,
    onEdit: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    val spacing = LocalDuaGenAISpacing.current
    val title = trigger.prompt.trim().ifEmpty { stringResource(R.string.schedule_untitled) }
    Column(Modifier.fillMaxWidth().testTag("automation_${trigger.id}")) {
        DuaSwitchRow(
            title = title,
            summary = cronSummaryText(trigger.cronExpr),
            checked = trigger.enabled,
            onCheckedChange = { if (!busy) onToggle() },
        )
        DuaDivider(Modifier.padding(horizontal = spacing.lg))
        // Text actions; the switch above already says on or off.
        val action = DuaGenAITextStyles.filterChip.copy(fontWeight = FontWeight.SemiBold)
        Row(
            Modifier.padding(horizontal = spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onRun != null) {
                DuaTextButton(
                    onClick = onRun,
                    enabled = !busy,
                    modifier = Modifier.minTouchTarget().testTag("automation_run_${trigger.id}"),
                ) {
                    Text(stringResource(R.string.automation_run), style = action, color = teamilyPalette().accentText)
                }
            }
            DuaTextButton(onClick = onEdit, modifier = Modifier.minTouchTarget().testTag("automation_edit_${trigger.id}")) {
                Text(stringResource(R.string.automation_edit), style = action, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (onDelete != null) {
                DuaTextButton(
                    onClick = onDelete,
                    enabled = !busy,
                    modifier = Modifier.minTouchTarget().testTag("automation_delete_${trigger.id}"),
                ) {
                    Text(
                        stringResource(R.string.automation_delete),
                        style = action,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
        if (!trigger.lastRunAt.isNullOrBlank()) {
            Text(
                text = stringResource(R.string.automation_last_run, trigger.lastRunAt),
                style = DuaGenAITextStyles.snippet,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = spacing.lg, end = spacing.lg, bottom = spacing.s12),
            )
        }
    }
}

/**
 * Signed out ([load] null and no shared list): no saved rows. New schedule shows the notice instead of saving.
 *
 * Signed in with [load]: a switch calls [setEnabled] and puts the row back if the server says no.
 * Signed in with [sharedTriggers]: the same list Home and Automations read, so a change shows everywhere.
 * Create, edit, delete and Run now run when [onSave] is set.
 */
@Composable
fun DuaScheduleRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    load: (suspend () -> List<AgentTriggerItem>)? = null,
    setEnabled: (suspend (AgentTriggerItem, Boolean) -> AgentTriggerItem)? = null,
    onNewSchedule: (() -> Unit)? = null,
    sharedTriggers: List<AgentTriggerItem>? = null,
    sharedLoading: Boolean = false,
    sharedError: String? = null,
    onSetEnabled: ((AgentTriggerItem, Boolean) -> Unit)? = null,
    onSave: ((AgentTriggerItem?, String, String, Boolean) -> Unit)? = null,
    onRun: ((AgentTriggerItem) -> Unit)? = null,
    onDelete: ((AgentTriggerItem) -> Unit)? = null,
    busy: Boolean = false,
    draftPrompt: String? = null,
    onDraftConsumed: () -> Unit = {},
    onRetryShared: () -> Unit = {},
    banner: String? = null,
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
    val shared = sharedTriggers
    val errorText = sharedError
    val sharedMode = shared != null || sharedLoading || !errorText.isNullOrBlank()
    if (load != null && !sharedMode) {
        LaunchedEffect(reloads) {
            state = ScheduleLoad.Loading
            state = try {
                ScheduleLoad.Loaded(load())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.d("DuaScheduleScreen", "Failed to load schedules", e)
                ScheduleLoad.Failed(e.safeUserMessage(loadError))
            }
        }
    }
    fun replace(trigger: AgentTriggerItem) {
        val current = state as? ScheduleLoad.Loaded ?: return
        state = ScheduleLoad.Loaded(current.triggers.map { if (it.id == trigger.id) trigger else it })
    }
    val shown = when {
        !sharedMode -> state
        shared != null -> ScheduleLoad.Loaded(shared)
        !errorText.isNullOrBlank() -> ScheduleLoad.Failed(errorText)
        else -> ScheduleLoad.Loading
    }
    DuaScheduleScreen(
        onBack = onBack,
        onNewSchedule = { onNewSchedule?.invoke() ?: show(notice) },
        modifier = modifier,
        snackbar = snackbar,
        load = shown,
        onToggleTrigger = { trigger, on ->
            if (sharedMode) {
                onSetEnabled?.invoke(trigger, on)
            } else {
                val save = setEnabled
                if (save != null) {
                    replace(trigger.copy(enabled = on))
                    scope.launch {
                        try {
                            replace(save(trigger, on))
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Log.d("DuaScheduleScreen", "Failed to update schedule", e)
                            replace(trigger)
                            show(e.safeUserMessage(toggleError))
                        }
                    }
                }
            }
        },
        onRetry = { if (sharedMode) onRetryShared() else reloads++ },
        onSave = onSave,
        onRun = onRun,
        onDelete = onDelete,
        busy = busy,
        draftPrompt = draftPrompt,
        onDraftConsumed = onDraftConsumed,
        message = banner,
    )
}

@Preview(showBackground = true)
@Composable
private fun DuaScheduleScreenPreview() {
    DuaGenAITheme(darkTheme = false) {
        DuaScheduleScreen(onBack = {}, onNewSchedule = {})
    }
}
