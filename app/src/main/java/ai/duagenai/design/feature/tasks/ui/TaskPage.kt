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
import ai.duagenai.design.core.model.withoutCheckerVerdict
import ai.duagenai.design.core.ui.ChatMarkdown
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.DuaIconButton
import ai.duagenai.design.core.ui.DuaIcons
import ai.duagenai.design.core.ui.DuaLoadingIndicator
import ai.duagenai.design.core.ui.DuaStatusMessage
import ai.duagenai.design.core.ui.FailureCategory
import ai.duagenai.design.core.ui.FailureCause
import ai.duagenai.design.core.ui.classifyFailureMessage
import ai.duagenai.design.core.ui.failureCauseFor
import ai.duagenai.design.core.ui.failureGlyph
import ai.duagenai.design.core.ui.minTouchTarget
import ai.duagenai.design.core.ui.rememberDuaHaptics
import ai.duagenai.design.core.ui.replyAsPlainText
import ai.duagenai.design.core.ui.taskErrorText
import android.content.ClipData
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.launch

/** Classifies why [task] failed or timed out using the shared [classifyFailureMessage] mapper. */
internal fun taskFailureCause(task: DuaTask): FailureCause {
    val cleanError =
        task.error
            ?.let(::withoutCheckerVerdict)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
    val classified =
        if (cleanError != null) {
            classifyFailureMessage(cleanError, retryable = true)
        } else {
            failureCauseFor(
                category =
                    if (task.state ==
                        DuaTaskState.TimedOut
                    ) {
                        FailureCategory.Timeout
                    } else {
                        FailureCategory.Unknown
                    },
                retryable = true,
            )
        }
    return if (task.state == DuaTaskState.TimedOut && classified.category == FailureCategory.Unknown) {
        failureCauseFor(FailureCategory.Timeout, detail = classified.detail, retryable = true)
    } else {
        classified
    }
}

/**
 * A task on its own page (owner decision 2 Jan 2027): Back, the title, the prompt and where it stands, then a panel with
 * its steps on one line, what each step found, why it stopped or what Dua wrote, and the buttons that fit its state
 * under it. It covers the list and the dock.
 */
@Composable
internal fun TaskPage(
    task: DuaTask,
    nowMs: Long,
    busy: Boolean,
    onAction: ((DuaTaskAction) -> Unit)?,
    onOpenStudio: (() -> Unit)?,
    onDismiss: () -> Unit,
    onEditAndRetry: ((DuaTask) -> Unit)? = null,
    onReconnect: (() -> Unit)? = null,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val scheme = MaterialTheme.colorScheme
    val hasStudio = task.artifactId != null || !task.artifactUrl.isNullOrBlank()
    val hasActions = onAction != null && task.state != DuaTaskState.Completed && task.state != DuaTaskState.Stopped
    BackHandler(onBack = onDismiss)
    // The panel's colour is behind everything, so a short task has no second colour under its last step.
    Surface(
        color = scheme.surface,
        modifier = Modifier.fillMaxSize().testTag("task_detail_view_sheet"),
    ) {
        Column(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(scheme.background)
                    .statusBarsPadding()
                    .padding(horizontal = spacing.homeGutter, vertical = spacing.smd),
            ) {
                DuaIconButton(
                    onClick = onDismiss,
                    contentDescription = stringResource(R.string.back),
                    modifier = Modifier.testTag("task_view_close"),
                ) {
                    Icon(DuaIcons.ArrowLeft, contentDescription = null, modifier = Modifier.size(sizes.iconLg))
                }
            }
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
                TaskPageHead(task, nowMs)
                Box(Modifier.fillMaxWidth().background(scheme.background)) {
                    Surface(
                        shape = DuagenAIShapeTokens.sheetTop,
                        color = scheme.surface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            Modifier
                                .padding(
                                    start = spacing.s20,
                                    top = spacing.xxl,
                                    end = spacing.s20,
                                    bottom = spacing.xxl,
                                ).then(if (hasActions) Modifier else Modifier.navigationBarsPadding()),
                            verticalArrangement = Arrangement.spacedBy(spacing.lg),
                        ) {
                            val stoppedAt = task.stepStates.indexOf(DuaTaskStepState.Failed)
                            val failureCause = if (task.didNotFinish()) taskFailureCause(task) else null
                            if (failureCause != null && stoppedAt !in task.steps.indices) {
                                TaskErrorCard(
                                    cause = failureCause,
                                    error = task.error?.let { taskErrorText(it) }.orEmpty(),
                                )
                            }
                            if (task.steps.isNotEmpty()) TaskSteps(task, failureCause)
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
                    }
                }
            }
            if (onAction != null && hasActions) {
                Box(
                    Modifier
                        .navigationBarsPadding()
                        .padding(horizontal = spacing.s20, vertical = spacing.s12),
                ) {
                    TaskPageActions(
                        task = task,
                        busy = busy,
                        onAction = onAction,
                        onEditAndRetry = onEditAndRetry,
                        onReconnect = onReconnect,
                        onDismiss = onDismiss,
                    )
                }
            }
        }
    }
}

/** The title, the prompt when it says more, and where the task stands. */
@Composable
private fun TaskPageHead(
    task: DuaTask,
    nowMs: Long,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    val line = taskStatusLine(task, nowMs)
    val started =
        if (task.state == DuaTaskState.Running && task.startedAtMs > 0L) {
            stringResource(R.string.tasks_line_started, line, taskAgo(task.startedAtMs, nowMs))
        } else {
            line
        }
    Column(
        Modifier
            .fillMaxWidth()
            .background(scheme.background)
            .padding(start = spacing.s20, top = spacing.s12, end = spacing.s20, bottom = spacing.xxl),
        verticalArrangement = Arrangement.spacedBy(spacing.smd),
    ) {
        Text(
            task.title,
            style = DuaGenAITextStyles.heroHeading,
            color = scheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        if (task.prompt.isNotBlank() && task.prompt != task.title) {
            Text(task.prompt, style = DuaGenAITextStyles.chatReply, color = scheme.onSurfaceVariant)
        }
        Text(
            started,
            style = DuaGenAITextStyles.pillLabel,
            color = taskRowTint(task.state),
            modifier = Modifier.testTag("task_view_status"),
        )
    }
}

/** What the owner can do with the task now. A completed or stopped task has nothing here. */
@Composable
private fun TaskPageActions(
    task: DuaTask,
    busy: Boolean,
    onAction: (DuaTaskAction) -> Unit,
    onEditAndRetry: ((DuaTask) -> Unit)? = null,
    onReconnect: (() -> Unit)? = null,
    onDismiss: () -> Unit = {},
) {
    val spacing = LocalDuaGenAISpacing.current
    val haptics = rememberDuaHaptics()
    when (task.state) {
        DuaTaskState.Queued -> {
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.smd)) {
                TaskPageButton(R.string.tasks_action_start, "task_view_start_button", busy, Modifier.weight(1f)) {
                    haptics.confirm()
                    onAction(DuaTaskAction.Start)
                }
                TaskPageButton(
                    R.string.tasks_action_cancel_task,
                    "task_view_cancel_button",
                    busy,
                    Modifier.weight(1f),
                    DuaButtonVariant.Outline,
                ) {
                    haptics.reject()
                    onAction(DuaTaskAction.Cancel)
                }
            }
        }

        DuaTaskState.Running -> {
            TaskPageButton(
                R.string.tasks_action_stop,
                "task_view_stop_button",
                busy,
                variant = DuaButtonVariant.Outline,
            ) {
                haptics.reject()
                onAction(DuaTaskAction.Cancel)
            }
        }

        DuaTaskState.Failed, DuaTaskState.TimedOut -> {
            val cause = taskFailureCause(task)
            val isAuthFailure = cause.category == FailureCategory.Auth
            val isConnectorFailure = isAuthFailure && task.error.orEmpty().contains("connector", ignoreCase = true)
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.smd)) {
                if (isAuthFailure) {
                    TaskPageButton(
                        label =
                            if (isConnectorFailure) {
                                R.string.tasks_detail_reconnect
                            } else {
                                R.string.action_sign_in
                            },
                        tag = "task_view_auth_recovery_button",
                        busy = busy,
                        modifier = Modifier.weight(1f),
                        icon = if (isConnectorFailure) DuaIcons.RefreshCw else DuaIcons.LogIn,
                    ) {
                        haptics.confirm()
                        onReconnect?.invoke() ?: onDismiss()
                    }
                    TaskPageButton(
                        label = R.string.tasks_detail_retry,
                        tag = "task_view_retry_button",
                        busy = busy,
                        modifier = Modifier.weight(1f),
                        variant = DuaButtonVariant.Outline,
                        icon = DuaIcons.RefreshCw,
                    ) {
                        haptics.confirm()
                        onAction(DuaTaskAction.Retry)
                    }
                } else {
                    TaskPageButton(
                        label = R.string.tasks_detail_retry,
                        tag = "task_view_retry_button",
                        busy = busy,
                        modifier = Modifier.weight(1f),
                        icon = DuaIcons.RefreshCw,
                    ) {
                        haptics.confirm()
                        onAction(DuaTaskAction.Retry)
                    }
                    TaskPageButton(
                        label = R.string.tasks_detail_edit_retry,
                        tag = "task_view_edit_retry_button",
                        busy = busy,
                        modifier = Modifier.weight(1f),
                        variant = DuaButtonVariant.Outline,
                        icon = DuaIcons.SquarePen,
                    ) {
                        haptics.confirm()
                        onEditAndRetry?.invoke(task) ?: onDismiss()
                    }
                }
            }
        }

        DuaTaskState.Completed, DuaTaskState.Stopped -> {
            Unit
        }
    }
}

@Composable
private fun TaskPageButton(
    @StringRes label: Int,
    tag: String,
    busy: Boolean,
    modifier: Modifier = Modifier,
    variant: DuaButtonVariant = DuaButtonVariant.Primary,
    icon: ImageVector? = null,
    onClick: () -> Unit,
) {
    DuaButton(
        onClick = onClick,
        enabled = !busy,
        variant = variant,
        modifier =
            modifier
                .fillMaxWidth()
                .minTouchTarget()
                .heightIn(min = LocalDuaGenAISizes.current.touchTarget)
                .testTag(tag),
    ) {
        if (icon != null) {
            Icon(
                icon,
                contentDescription = null,
                modifier =
                    Modifier
                        .padding(end = LocalDuaGenAISpacing.current.smd)
                        .size(LocalDuaGenAISizes.current.searchIcon),
            )
        }
        Text(stringResource(label), textAlign = TextAlign.Center)
    }
}

@Composable
private fun TaskErrorCard(
    cause: FailureCause,
    error: String,
) {
    val palette = teamilyPalette()
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val causeText = stringResource(cause.messageRes)
    val cleanError = error.trim()
    val showDetail = cleanError.isNotEmpty() && !cleanError.equals(causeText, ignoreCase = true)
    Surface(
        shape = DuagenAIShapeTokens.field,
        color = palette.dangerSoft,
        modifier = Modifier.fillMaxWidth().testTag("task_view_error"),
    ) {
        Column(
            Modifier.padding(horizontal = spacing.lg, vertical = spacing.s14),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = failureGlyph(cause.category),
                    contentDescription = null,
                    tint = palette.dangerInk,
                    modifier = Modifier.size(sizes.iconBase).testTag("task_view_error_glyph"),
                )
                Text(
                    stringResource(R.string.tasks_detail_failed_title),
                    style = DuaGenAITextStyles.pillLabel,
                    color = palette.dangerInk,
                )
            }
            DuaStatusMessage(
                text = if (showDetail) cleanError else causeText,
                style = DuaGenAITextStyles.chatRowTitle,
                color = palette.textPrimary,
                liveRegionMode = LiveRegionMode.Assertive,
            )
            if (showDetail) {
                Text(
                    text = causeText,
                    style = DuaGenAITextStyles.supportingText,
                    color = palette.dangerInk,
                    modifier = Modifier.testTag("task_view_error_cause"),
                )
            }
        }
    }
}

/** The finished document, with Copy and Share. Both give the text without markdown marks. */
@Composable
private fun TaskResultCard(task: DuaTask) {
    val palette = teamilyPalette()
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val scheme = MaterialTheme.colorScheme
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val shareTitle = stringResource(R.string.tasks_detail_share)
    var copied by remember(task.id) { mutableStateOf(false) }
    Surface(
        shape = DuagenAIShapeTokens.card,
        color = scheme.background,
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
                                val text = replyAsPlainText(task.result)
                                clipboard.setClipEntry(ClipData.newPlainText(task.title, text).toClipEntry())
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
                Box(
                    Modifier
                        .size(sizes.touchTarget)
                        .clip(CircleShape)
                        .clickable(role = Role.Button) {
                            val send =
                                Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, replyAsPlainText(task.result))
                                }
                            context.startActivity(Intent.createChooser(send, shareTitle))
                        }.testTag("task_view_share"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        DuaIcons.Share2,
                        contentDescription = shareTitle,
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

/**
 * The steps on one line. A finished task folds the ones before its last step behind "2 earlier steps", as what Dua
 * wrote is what it is opened for.
 */
@Composable
private fun TaskSteps(
    task: DuaTask,
    failureCause: FailureCause? = null,
) {
    val working = if (task.state == DuaTaskState.Running) currentStep(task) else -1
    val last = task.steps.lastIndex
    val folds = task.state == DuaTaskState.Completed && last > 0
    var unfolded by rememberSaveable(task.id) { mutableStateOf(false) }
    val failedIndex = task.stepStates.indexOf(DuaTaskStepState.Failed)
    Column(Modifier.fillMaxWidth().testTag("task_view_steps")) {
        if (folds) EarlierStepsRow(count = last, unfolded = unfolded, onToggle = { unfolded = !unfolded })
        task.steps.forEachIndexed { index, step ->
            if (folds && !unfolded && index < last) return@forEachIndexed
            val state = task.stepStates.getOrElse(index) { DuaTaskStepState.Pending }
            // The last step of a finished task is the document, which has its own card under the steps.
            val output =
                task.stepOutputs
                    .getOrNull(index)
                    .orEmpty()
                    .takeUnless { index == last && task.result.isNotBlank() }
                    .orEmpty()
            val stepCause = failureCause?.takeIf { task.didNotFinish() && index == failedIndex }
            TaskStep(
                index = index,
                title = step,
                state = state,
                working = index == working,
                isLast = index == last,
                output = output,
                error =
                    taskErrorText(
                        task.error
                            .orEmpty()
                            .takeIf { task.didNotFinish() && index == failedIndex }
                            .orEmpty(),
                    ),
                failureCause = stepCause,
            )
        }
    }
}

/** "2 earlier steps" or "Hide steps" on a finished task. */
@Composable
private fun EarlierStepsRow(
    count: Int,
    unfolded: Boolean,
    onToggle: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = sizes.touchTarget)
            .clickable(role = Role.Button, onClick = onToggle)
            .testTag("task_view_earlier_steps"),
        horizontalArrangement = Arrangement.spacedBy(spacing.s14),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(sizes.iconXl), contentAlignment = Alignment.Center) {
            Icon(
                if (unfolded) DuaIcons.ChevronDown else DuaIcons.ChevronRight,
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(sizes.iconBase),
            )
        }
        Text(
            if (unfolded) {
                stringResource(R.string.tasks_steps_hide)
            } else {
                pluralStringResource(R.plurals.tasks_steps_earlier, count, count)
            },
            style = DuaGenAITextStyles.chatRowTitle,
            color = scheme.onSurfaceVariant,
        )
    }
}

/**
 * One step: its dot on the line, its title, and what it found in two lines, which a tap opens in full. A step with
 * nothing to show says its state in words; one that failed says why under it.
 */
@Composable
private fun TaskStep(
    index: Int,
    title: String,
    state: DuaTaskStepState,
    working: Boolean,
    isLast: Boolean,
    output: String,
    error: String,
    failureCause: FailureCause? = null,
) {
    val palette = teamilyPalette()
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val scheme = MaterialTheme.colorScheme
    val dot = sizes.iconXl
    var open by rememberSaveable(index) { mutableStateOf(false) }
    val hasText = output.isNotBlank()
    val preview = remember(output) { replyAsPlainText(output).replace(blankRuns, " ").trim() }
    var previewCut by remember(output) { mutableStateOf(false) }
    // Only a step with more than its preview opens: cut text, or line breaks, marks or a link the preview leaves out.
    val opensText = hasText && (open || previewCut || preview != output.trim())
    val label = stringResource(taskStepLabel(state, working))
    val tapLabel = stringResource(if (open) R.string.tasks_step_less else R.string.tasks_step_more)
    val quiet = !working && (state == DuaTaskStepState.Pending || state == DuaTaskStepState.Skipped)
    val lineColor = palette.borderStrong
    Row(
        Modifier
            .fillMaxWidth()
            .drawBehind {
                if (isLast) return@drawBehind
                val fromEdge = dot.toPx() / 2
                val x = if (layoutDirection == LayoutDirection.Ltr) fromEdge else size.width - fromEdge
                val gap = spacing.xs.toPx()
                drawLine(
                    color = lineColor,
                    start = Offset(x, dot.toPx() + gap),
                    end = Offset(x, size.height - gap),
                    strokeWidth = spacing.xxs.toPx(),
                )
            },
        horizontalArrangement = Arrangement.spacedBy(spacing.s14),
    ) {
        StepDot(state, working)
        Column(Modifier.weight(1f).then(if (isLast) Modifier else Modifier.padding(bottom = spacing.xxl))) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .then(
                        if (opensText) {
                            Modifier
                                .heightIn(min = sizes.touchTarget)
                                .clickable(
                                    role = Role.Button,
                                    onClickLabel = tapLabel,
                                    onClick = { open = !open },
                                )
                        } else {
                            Modifier.semantics(mergeDescendants = true) {}
                        },
                    ).testTag("task_view_step_$index"),
                horizontalArrangement = Arrangement.spacedBy(spacing.smd),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    // The label is heard where it is not written: a dot alone says it to the eye only.
                    val saysState = error.isNotBlank() || hasText
                    Text(
                        title,
                        style = if (quiet) DuaGenAITextStyles.chatRowTitle else DuaGenAITextStyles.heroTitle,
                        color = if (quiet) scheme.onSurfaceVariant else scheme.onSurface,
                        modifier = if (saysState) Modifier.semantics { stateDescription = label } else Modifier,
                    )
                    if (hasText && !open) {
                        Text(
                            preview,
                            style = DuaGenAITextStyles.supportingText,
                            color = scheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            onTextLayout = { previewCut = it.hasVisualOverflow },
                        )
                    } else if (!saysState) {
                        Text(
                            label,
                            style = DuaGenAITextStyles.snippet,
                            color =
                                when {
                                    working -> palette.accentText
                                    state == DuaTaskStepState.Failed -> palette.danger
                                    else -> scheme.onSurfaceVariant
                                },
                        )
                    }
                }
                if (opensText) {
                    Icon(
                        if (open) DuaIcons.ChevronUp else DuaIcons.ChevronDown,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(sizes.iconBase),
                    )
                }
            }
            if (opensText && open) ChatMarkdown(output, Modifier.testTag("task_view_step_text_$index"))
            if (error.isNotBlank() || failureCause != null) {
                val causeText = failureCause?.let { stringResource(it.messageRes) }.orEmpty()
                val cleanError = error.trim()
                val showDetail = cleanError.isNotEmpty() && !cleanError.equals(causeText, ignoreCase = true)
                Column(Modifier.testTag("task_view_error"), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (failureCause != null) {
                            Icon(
                                imageVector = failureGlyph(failureCause.category),
                                contentDescription = null,
                                tint = palette.danger,
                                modifier = Modifier.size(sizes.iconBase).testTag("task_view_error_glyph"),
                            )
                        }
                        Text(
                            stringResource(R.string.tasks_detail_failed_title),
                            style = DuaGenAITextStyles.snippet,
                            color = palette.danger,
                        )
                    }
                    DuaStatusMessage(
                        text = if (showDetail) cleanError else causeText,
                        style = DuaGenAITextStyles.supportingText,
                        color = scheme.onSurfaceVariant,
                        liveRegionMode = LiveRegionMode.Assertive,
                    )
                    if (showDetail && causeText.isNotEmpty()) {
                        Text(
                            text = causeText,
                            style = DuaGenAITextStyles.snippet,
                            color = palette.danger,
                            modifier = Modifier.testTag("task_view_error_cause"),
                        )
                    }
                }
            }
        }
    }
}

/** A tick, a turning ring, an exclamation mark, or an empty ring for a step that has not run. */
@Composable
private fun StepDot(
    state: DuaTaskStepState,
    working: Boolean,
) {
    val palette = teamilyPalette()
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val scheme = MaterialTheme.colorScheme
    val circle = Modifier.size(sizes.iconXl)
    when {
        working -> {
            DuaLoadingIndicator(
                contentDescription = stringResource(R.string.tasks_step_working),
                modifier = circle,
                color = palette.accentText,
                strokeWidth = spacing.s3,
                trackColor = palette.accentSoft,
            )
        }

        state == DuaTaskStepState.Completed -> {
            Box(circle.background(scheme.primary, CircleShape), contentAlignment = Alignment.Center) {
                Icon(
                    DuaIcons.Check,
                    contentDescription = null,
                    tint = scheme.onPrimary,
                    modifier = Modifier.size(sizes.avatarBadge),
                )
            }
        }

        state == DuaTaskStepState.Failed -> {
            Icon(DuaIcons.AlertCircle, contentDescription = null, tint = palette.danger, modifier = circle)
        }

        else -> {
            Box(circle.border(spacing.xxs, palette.borderStrong, CircleShape))
        }
    }
}

/** What a step is doing, in words. */
@StringRes
private fun taskStepLabel(
    state: DuaTaskStepState,
    working: Boolean,
): Int =
    when {
        working -> R.string.tasks_step_working
        state == DuaTaskStepState.Completed -> R.string.tasks_status_done
        state == DuaTaskStepState.Failed -> R.string.tasks_status_failed
        state == DuaTaskStepState.Skipped -> R.string.tasks_step_skipped
        else -> R.string.tasks_step_pending
    }

private val blankRuns = Regex("\\s+")
