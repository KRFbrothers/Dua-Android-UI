package ai.duagenai.design.feature.tasks.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuagenAIShapeTokens
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.frostedChromeShadow
import ai.duagenai.design.core.designsystem.frostedGlass
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.model.DuaTaskState
import ai.duagenai.design.core.ui.ChatMarkdown
import ai.duagenai.design.core.ui.DuaIcons
import ai.duagenai.design.core.ui.DuaLoadingIndicator
import ai.duagenai.design.core.ui.DuaShimmerStyle
import ai.duagenai.design.core.ui.DuaStatusMessage
import ai.duagenai.design.core.ui.DuaTextShimmer
import ai.duagenai.design.core.ui.TaskStateGlyph
import ai.duagenai.design.core.ui.taskStateLabel
import android.content.ClipData
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * A task opened from its row, as Dua-Duet `TaskDetailViewSheet`: Back, the
 * state pill and More (Copy summary) on top; then the title, the prompt, the
 * run actions (Start, Stop run, Retry, Continue, Open Studio), a "working"
 * shimmer while it runs, the error, what Dua wrote, and the steps.
 *
 * Duet's status menu, Approve, Save to Space, Edit, Delete and the "Reply to
 * task" bar are not here: the app's tasks client (`DuaTasksClient`) has no
 * call for them.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun TaskDetailSheet(
    task: DuaTask,
    nowMs: Long,
    busy: Boolean,
    onAction: ((DuaTaskAction) -> Unit)?,
    onOpenStudio: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val palette = teamilyPalette()
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val running = task.state == DuaTaskState.Running
    var moreMenu by remember { mutableStateOf(false) }
    var copied by remember { mutableStateOf(false) }
    var stepsOpen by rememberSaveable(task.id) { mutableStateOf(false) }
    var resultOpen by rememberSaveable(task.id) { mutableStateOf(true) }
    val written = task.result.ifBlank { task.thoughtsSummary }
    val summary = written.ifBlank { task.prompt }
    val hasStudio = onOpenStudio != null && (task.artifactId != null || !task.artifactUrl.isNullOrBlank())

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState =
            rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            ),
        containerColor = MaterialTheme.colorScheme.background,
        contentColor = palette.textPrimary,
        shape = TeamilyShapes.sheetTop,
        modifier = Modifier.testTag("task_detail_view_sheet"),
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
            // Duet's top bar: Back | state pill | More.
            Row(
                Modifier.fillMaxWidth().padding(horizontal = spacing.homeGutter, vertical = spacing.sm),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val backCd = stringResource(R.string.tasks_detail_close_cd)
                Surface(
                    onClick = onDismiss,
                    shape = CircleShape,
                    color = Color.Transparent,
                    shadowElevation = 0.dp,
                    modifier =
                        Modifier
                            .size(sizes.touchTarget)
                            .frostedChromeShadow(CircleShape)
                            .frostedGlass(CircleShape)
                            .testTag("task_view_back_button")
                            .semantics { contentDescription = backCd },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(DuaIcons.ArrowLeft, contentDescription = null, modifier = Modifier.size(sizes.iconBase))
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = palette.accentSoft,
                    modifier = Modifier.testTag("task_view_state_pill"),
                ) {
                    Row(
                        Modifier.padding(horizontal = spacing.s12, vertical = spacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        TaskStateGlyph(task.state)
                        Text(
                            taskStateLabel(task.state),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.accentText,
                        )
                    }
                }
                Box {
                    val moreCd = stringResource(R.string.tasks_detail_more_cd)
                    Box(
                        Modifier
                            .size(sizes.touchTarget)
                            .clip(CircleShape)
                            .clickable(role = Role.Button) { moreMenu = true }
                            .testTag("task_view_overflow_button")
                            .semantics { contentDescription = moreCd },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(DuaIcons.MoreVertical, contentDescription = null, modifier = Modifier.size(sizes.iconBase))
                    }
                    DropdownMenu(expanded = moreMenu, onDismissRequest = { moreMenu = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.tasks_detail_copy)) },
                            onClick = {
                                val textToCopy =
                                    listOf(task.title, summary)
                                        .filter { it.isNotBlank() }
                                        .distinct()
                                        .joinToString("\n\n")
                                scope.launch {
                                    clipboard.setClipEntry(ClipData.newPlainText(task.title, textToCopy).toClipEntry())
                                }
                                copied = true
                                moreMenu = false
                            },
                            modifier = Modifier.testTag("task_view_copy_summary"),
                        )
                    }
                }
            }

            Column(
                Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = spacing.s20, vertical = spacing.s12),
                verticalArrangement = Arrangement.spacedBy(spacing.s14),
            ) {
                Text(
                    stringResource(R.string.tasks_detail_created, taskAge(task.createdAtMs, nowMs)),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary,
                )
                Text(
                    task.title,
                    style = DuaGenAITextStyles.innerTitle,
                    color = palette.textPrimary,
                    modifier = Modifier.semantics { heading() },
                )
                if (task.prompt.isNotBlank() && task.prompt != task.title) {
                    Text(task.prompt, style = MaterialTheme.typography.bodyLarge, color = palette.textSecondary)
                }
                if (copied) {
                    DuaStatusMessage(
                        text = stringResource(R.string.tasks_detail_copied),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accentText,
                        liveRegionMode = LiveRegionMode.Polite,
                        modifier = Modifier.testTag("task_view_copied"),
                    )
                }

                // Duet's run actions, mapped to the app's task actions.
                if (onAction != null || hasStudio) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(spacing.smd),
                        verticalArrangement = Arrangement.spacedBy(spacing.smd),
                    ) {
                        if (onAction != null) {
                            when (task.state) {
                                DuaTaskState.Queued -> {
                                    TaskSheetPill(
                                        label = stringResource(R.string.tasks_action_start),
                                        icon = DuaIcons.Play,
                                        primary = true,
                                        enabled = !busy,
                                        onClick = { onAction(DuaTaskAction.Start) },
                                        tag = "task_view_start_button",
                                    )
                                }

                                DuaTaskState.Running -> {
                                    TaskSheetPill(
                                        label = stringResource(R.string.tasks_detail_stop),
                                        icon = DuaIcons.Square,
                                        muted = true,
                                        enabled = !busy,
                                        onClick = { onAction(DuaTaskAction.Cancel) },
                                        tag = "task_view_stop_button",
                                    )
                                }

                                DuaTaskState.Failed, DuaTaskState.Stopped, DuaTaskState.TimedOut -> {
                                    TaskSheetPill(
                                        label = stringResource(R.string.tasks_detail_retry),
                                        icon = DuaIcons.RotateCcw,
                                        primary = true,
                                        enabled = !busy,
                                        onClick = { onAction(DuaTaskAction.Retry) },
                                        tag = "task_view_retry_button",
                                    )
                                    TaskSheetPill(
                                        label = stringResource(R.string.tasks_action_continue),
                                        icon = DuaIcons.FastForward,
                                        enabled = !busy,
                                        onClick = { onAction(DuaTaskAction.Continue) },
                                        tag = "task_view_continue_button",
                                    )
                                }

                                DuaTaskState.Completed -> {
                                    Unit
                                }
                            }
                        }
                        if (hasStudio) {
                            TaskSheetPill(
                                label = stringResource(R.string.tasks_action_open_studio),
                                icon = DuaIcons.ExternalLink,
                                enabled = !busy,
                                onClick = { onOpenStudio?.invoke() },
                                tag = "task_view_open_studio_button",
                            )
                        }
                    }
                }

                if (running) {
                    Surface(
                        shape = DuagenAIShapeTokens.row,
                        color = palette.accentSoft,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            Modifier.padding(horizontal = spacing.s14, vertical = spacing.md),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.md),
                        ) {
                            DuaLoadingIndicator(
                                contentDescription = stringResource(R.string.tasks_detail_running_cd),
                                modifier = Modifier.size(sizes.iconChevron),
                                color = palette.accentText,
                                strokeWidth = sizes.strokeThin * 2,
                            )
                            DuaTextShimmer(
                                text = stringResource(R.string.tasks_detail_working),
                                style = DuaShimmerStyle.WarmAccentSweep,
                                textStyle = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }

                if (!task.error.isNullOrBlank()) {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = palette.dangerSoft,
                        modifier = Modifier.fillMaxWidth().testTag("task_view_error"),
                    ) {
                        Column(Modifier.padding(spacing.lg), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                            Text(
                                stringResource(R.string.tasks_detail_failed_title),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.danger,
                            )
                            DuaStatusMessage(
                                text = task.error,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textPrimary,
                                liveRegionMode = LiveRegionMode.Assertive,
                            )
                        }
                    }
                }

                // Duet's deliverable card: what Dua wrote for this task.
                if (written.isNotBlank()) {
                    val readCd =
                        stringResource(
                            if (resultOpen) {
                                R.string.tasks_detail_result_collapse_cd
                            } else {
                                R.string.tasks_detail_result_read_cd
                            },
                        )
                    Surface(
                        onClick = { resultOpen = !resultOpen },
                        shape = DuagenAIShapeTokens.pulseCard,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(sizes.strokeThin, palette.border),
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .testTag("task_view_deliverable_card")
                                .semantics { contentDescription = readCd },
                    ) {
                        Column(Modifier.padding(spacing.lg), verticalArrangement = Arrangement.spacedBy(spacing.smd)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(spacing.smd),
                            ) {
                                Icon(
                                    DuaIcons.FileText,
                                    contentDescription = null,
                                    tint = palette.accentText,
                                    modifier = Modifier.size(sizes.iconChevron),
                                )
                                Text(
                                    stringResource(R.string.tasks_detail_result),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = palette.textPrimary,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(
                                    if (resultOpen) DuaIcons.ChevronUp else DuaIcons.ChevronRight,
                                    contentDescription = null,
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(sizes.iconChevron),
                                )
                            }
                            if (resultOpen && task.result.isNotBlank()) {
                                ChatMarkdown(task.result)
                            } else {
                                Text(
                                    written,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textSecondary,
                                    maxLines = if (resultOpen) Int.MAX_VALUE else 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                // Duet's steps accordion: "3 steps" / "Hide steps".
                if (task.steps.isNotEmpty()) {
                    val showSteps = stepsOpen || running
                    Row(
                        Modifier
                            .heightIn(min = sizes.touchTarget)
                            .clip(MaterialTheme.shapes.medium)
                            .clickable(role = Role.Button) { stepsOpen = !stepsOpen }
                            .testTag("task_view_steps_toggle")
                            .padding(horizontal = spacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        Icon(
                            if (showSteps) DuaIcons.ChevronDown else DuaIcons.ChevronRight,
                            contentDescription = null,
                            tint = palette.textSecondary,
                            modifier = Modifier.size(sizes.iconChevron),
                        )
                        Text(
                            if (showSteps) {
                                stringResource(R.string.tasks_detail_steps_hide)
                            } else {
                                pluralStringResource(R.plurals.tasks_detail_steps, task.steps.size, task.steps.size)
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.textSecondary,
                        )
                    }
                    if (showSteps) {
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(sizes.strokeThin, palette.border),
                            modifier = Modifier.fillMaxWidth().testTag("task_view_steps"),
                        ) {
                            Column(
                                Modifier.padding(spacing.s14),
                                verticalArrangement = Arrangement.spacedBy(spacing.smd),
                            ) {
                                task.steps.forEach { step ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(spacing.md),
                                    ) {
                                        Box(
                                            Modifier
                                                .size(spacing.smd)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary),
                                        )
                                        Text(
                                            step,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = palette.textPrimary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** One 48dp pill in the sheet's action row: green when [primary], quiet when [muted] (Stop run). */
@Composable
private fun TaskSheetPill(
    label: String,
    icon: ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
    tag: String,
    primary: Boolean = false,
    muted: Boolean = false,
) {
    val palette = teamilyPalette()
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val scheme = MaterialTheme.colorScheme
    val (fill: Color, ink: Color) =
        when {
            muted -> scheme.surfaceVariant to palette.textPrimary
            primary -> scheme.primary to scheme.onPrimary
            else -> scheme.surface to palette.textPrimary
        }
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = fill,
        border = if (primary) null else BorderStroke(sizes.strokeThin, palette.border),
        modifier = Modifier.height(sizes.touchTarget).testTag(tag),
    ) {
        Row(
            Modifier.padding(horizontal = spacing.lg),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.smd),
        ) {
            Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(sizes.iconChevron))
            Text(label, style = DuaGenAITextStyles.pillLabel, color = ink)
        }
    }
}
