package ai.duagenai.design.feature.tasks.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuagenAIShapeTokens
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.model.DuaTaskState
import ai.duagenai.design.core.model.DuaTaskStepState
import ai.duagenai.design.core.ui.ChatMarkdown
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.DuaIcons
import ai.duagenai.design.core.ui.DuaSheet
import ai.duagenai.design.core.ui.DuaStatusMessage
import android.content.ClipData
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.launch

/**
 * A task opened from its row (owner decision 31 Dec 2026): where it stands, the title and the prompt, then what fits
 * that state: Start and Cancel task, Stop, why it stopped with Retry, or what Dua wrote with Copy. The steps, each
 * with its own state, are always listed under it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TaskDetailSheet(
    task: DuaTask,
    nowMs: Long,
    busy: Boolean,
    onAction: ((DuaTaskAction) -> Unit)?,
    onOpenStudio: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    val hasStudio = task.artifactId != null || !task.artifactUrl.isNullOrBlank()
    DuaSheet(
        onDismissRequest = onDismiss,
        sheetState =
            rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            ),
        modifier = Modifier.testTag("task_detail_view_sheet"),
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
            TaskSheetTopRow(task, nowMs, onDismiss)
            Column(
                Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = spacing.s20)
                    .padding(bottom = spacing.xxl),
            ) {
                Text(
                    task.title,
                    style = DuaGenAITextStyles.innerTitle,
                    color = scheme.onSurface,
                    modifier = Modifier.semantics { heading() },
                )
                if (task.prompt.isNotBlank() && task.prompt != task.title) {
                    Text(
                        task.prompt,
                        style = DuaGenAITextStyles.chatReply,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = spacing.sm),
                    )
                }
                Column(
                    Modifier.padding(top = spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(spacing.lg),
                ) {
                    if (task.didNotFinish() && !task.error.isNullOrBlank()) TaskErrorCard(task.error)
                    if (onAction != null) TaskSheetActions(task, busy, onAction)
                    if (task.result.isNotBlank()) TaskResultCard(task)
                    if (onOpenStudio != null && hasStudio) {
                        DuaButton(
                            onClick = onOpenStudio,
                            variant = DuaButtonVariant.Outline,
                            modifier = Modifier.fillMaxWidth().testTag("task_view_open_studio_button"),
                        ) {
                            Text(stringResource(R.string.tasks_action_open_studio))
                        }
                    }
                }
                if (task.steps.isNotEmpty()) TaskSteps(task)
            }
        }
    }
}

/** Where the task stands, with its icon, and Close at the end of the row. */
@Composable
private fun TaskSheetTopRow(
    task: DuaTask,
    nowMs: Long,
    onDismiss: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val tint = taskRowTint(task.state)
    val line = taskStatusLine(task, nowMs)
    val started =
        if (task.state == DuaTaskState.Running && task.startedAtMs > 0L) {
            stringResource(R.string.tasks_line_started, line, taskAgo(task.startedAtMs, nowMs))
        } else {
            line
        }
    Row(
        Modifier.fillMaxWidth().padding(start = spacing.s20, end = spacing.smd),
        horizontalArrangement = Arrangement.spacedBy(spacing.smd),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            taskRowIcon(task.state),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(sizes.searchIcon),
        )
        Text(
            started,
            style = DuaGenAITextStyles.pillLabel,
            color = tint,
            modifier = Modifier.weight(1f).testTag("task_view_status"),
        )
        Box(
            Modifier
                .size(sizes.touchTarget)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onDismiss)
                .testTag("task_view_close"),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                DuaIcons.X,
                contentDescription = stringResource(R.string.tasks_detail_close_cd),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(sizes.iconBase),
            )
        }
    }
}

/** What the owner can do with the task now. A completed or stopped task has nothing here. */
@Composable
private fun TaskSheetActions(
    task: DuaTask,
    busy: Boolean,
    onAction: (DuaTaskAction) -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    when (task.state) {
        DuaTaskState.Queued -> {
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.smd)) {
                TaskSheetButton(R.string.tasks_action_start, "task_view_start_button", busy, Modifier.weight(1f)) {
                    onAction(DuaTaskAction.Start)
                }
                TaskSheetButton(
                    R.string.tasks_action_cancel_task,
                    "task_view_cancel_button",
                    busy,
                    Modifier.weight(1f),
                    DuaButtonVariant.Outline,
                ) {
                    onAction(DuaTaskAction.Cancel)
                }
            }
        }

        DuaTaskState.Running -> {
            TaskSheetButton(
                R.string.tasks_action_stop,
                "task_view_stop_button",
                busy,
                variant = DuaButtonVariant.Outline,
            ) {
                onAction(DuaTaskAction.Cancel)
            }
        }

        DuaTaskState.Failed, DuaTaskState.TimedOut -> {
            TaskSheetButton(R.string.tasks_detail_retry, "task_view_retry_button", busy) {
                onAction(DuaTaskAction.Retry)
            }
        }

        DuaTaskState.Completed, DuaTaskState.Stopped -> {
            Unit
        }
    }
}

@Composable
private fun TaskSheetButton(
    @StringRes label: Int,
    tag: String,
    busy: Boolean,
    modifier: Modifier = Modifier,
    variant: DuaButtonVariant = DuaButtonVariant.Primary,
    onClick: () -> Unit,
) {
    DuaButton(
        onClick = onClick,
        enabled = !busy,
        variant = variant,
        modifier = modifier.fillMaxWidth().heightIn(min = LocalDuaGenAISizes.current.touchTarget).testTag(tag),
    ) {
        Text(stringResource(label), textAlign = TextAlign.Center)
    }
}

@Composable
private fun TaskErrorCard(error: String) {
    val palette = teamilyPalette()
    val spacing = LocalDuaGenAISpacing.current
    Surface(
        shape = DuagenAIShapeTokens.field,
        color = palette.dangerSoft,
        modifier = Modifier.fillMaxWidth().testTag("task_view_error"),
    ) {
        Column(
            Modifier.padding(horizontal = spacing.lg, vertical = spacing.s14),
            verticalArrangement = Arrangement.spacedBy(spacing.xxs),
        ) {
            Text(
                stringResource(R.string.tasks_detail_failed_title),
                style = DuaGenAITextStyles.pillLabel,
                color = palette.dangerInk,
            )
            DuaStatusMessage(
                text = error,
                style = DuaGenAITextStyles.chatRowTitle,
                color = palette.textPrimary,
                liveRegionMode = LiveRegionMode.Assertive,
            )
        }
    }
}

/** The finished document, with Copy. */
@Composable
private fun TaskResultCard(task: DuaTask) {
    val palette = teamilyPalette()
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val scheme = MaterialTheme.colorScheme
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var copied by remember(task.id) { mutableStateOf(false) }
    Surface(
        shape = DuagenAIShapeTokens.card,
        color = scheme.surfaceVariant,
        border = BorderStroke(sizes.strokeThin, palette.border),
        modifier = Modifier.fillMaxWidth().testTag("task_view_deliverable_card"),
    ) {
        Column(Modifier.padding(start = spacing.lg, top = spacing.xs, end = spacing.xs, bottom = spacing.lg)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.tasks_detail_result),
                    style = DuaGenAITextStyles.pillLabel,
                    color = scheme.onSurface,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                Box(
                    Modifier
                        .size(sizes.touchTarget)
                        .clip(CircleShape)
                        .clickable(role = Role.Button) {
                            scope.launch {
                                clipboard.setClipEntry(ClipData.newPlainText(task.title, task.result).toClipEntry())
                                copied = true
                            }
                        }.testTag("task_view_copy"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (copied) DuaIcons.Check else DuaIcons.Copy,
                        contentDescription = stringResource(R.string.tasks_detail_copy),
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(sizes.iconBase),
                    )
                }
            }
            if (copied) {
                DuaStatusMessage(
                    text = stringResource(R.string.tasks_detail_copied),
                    style = DuaGenAITextStyles.snippet,
                    color = palette.accentText,
                    modifier = Modifier.testTag("task_view_copied"),
                )
            }
            ChatMarkdown(task.result, Modifier.padding(end = spacing.s12))
        }
    }
}

/** Every step of the plan with its state. */
@Composable
private fun TaskSteps(task: DuaTask) {
    val palette = teamilyPalette()
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val scheme = MaterialTheme.colorScheme
    val working = if (task.state == DuaTaskState.Running) currentStep(task) else -1
    Column(Modifier.fillMaxWidth().padding(top = spacing.s20).testTag("task_view_steps")) {
        Text(
            stringResource(R.string.tasks_detail_steps_title),
            style = DuaGenAITextStyles.listSection,
            color = scheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = spacing.xs).semantics { heading() },
        )
        task.steps.forEachIndexed { index, step ->
            val state = task.stepStates.getOrElse(index) { DuaTaskStepState.Pending }
            val (icon, tint, label) =
                when {
                    index == working -> {
                        Triple(DuaIcons.RefreshCw, palette.accentText, R.string.tasks_step_working)
                    }

                    state == DuaTaskStepState.Completed -> {
                        Triple(DuaIcons.CheckCircle2, palette.accentText, R.string.tasks_status_done)
                    }

                    state == DuaTaskStepState.Failed -> {
                        Triple(DuaIcons.AlertCircle, palette.danger, R.string.tasks_status_failed)
                    }

                    state == DuaTaskStepState.Skipped -> {
                        Triple(DuaIcons.Ban, palette.textSecondary, R.string.tasks_step_skipped)
                    }

                    else -> {
                        Triple(DuaIcons.Circle, palette.borderStrong, R.string.tasks_step_pending)
                    }
                }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = spacing.sm)
                    .semantics(mergeDescendants = true) {}
                    .testTag("task_view_step_$index"),
                horizontalArrangement = Arrangement.spacedBy(spacing.s12),
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(sizes.iconBase))
                Text(
                    step,
                    style = DuaGenAITextStyles.chatRowTitle,
                    color = scheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    stringResource(label),
                    style = DuaGenAITextStyles.snippet,
                    color = if (state == DuaTaskStepState.Failed) palette.danger else scheme.onSurfaceVariant,
                )
            }
        }
    }
}
