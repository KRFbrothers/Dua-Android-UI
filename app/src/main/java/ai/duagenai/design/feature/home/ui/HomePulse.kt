package ai.duagenai.design.feature.home.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuagenAIShapeTokens
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.rememberReduceMotion
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.model.DuaTaskState
import ai.duagenai.design.feature.tasks.ui.DuaTaskAction
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * Dua home's Workspace Pulse (Dua-Duet `HomeScreen`): the header ("WORKSPACE PULSE", or "NEEDS YOU (n)" while a
 * task waits for the owner) with All tasks, then one card per [tasks] entry. A card opens to show what Dua wrote,
 * and its circle starts a queued task, stops a running one or retries a failed one. Nothing shows for no tasks.
 */
@Composable
internal fun HomeWorkspacePulse(
    tasks: List<DuaTask>,
    needsYouCount: Int,
    busyTaskIds: Set<String>,
    onOpenTasks: () -> Unit,
    onAction: ((DuaTask, DuaTaskAction) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    if (tasks.isEmpty()) return
    val spacing = LocalDuaGenAISpacing.current
    val palette = teamilyPalette()
    var expandedId by rememberSaveable { mutableStateOf<String?>(null) }
    Column(
        modifier = modifier.fillMaxWidth().testTag("home_workspace_pulse_section"),
        verticalArrangement = Arrangement.spacedBy(spacing.smd),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (needsYouCount > 0) {
                    stringResource(R.string.home_pulse_needs_you, needsYouCount)
                } else {
                    stringResource(R.string.home_pulse_title)
                },
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textSecondary,
            )
            TextButton(
                onClick = onOpenTasks,
                modifier = Modifier.heightIn(min = LocalDuaGenAISizes.current.touchTarget).testTag("home_pulse_view_all_tasks"),
            ) {
                Text(stringResource(R.string.home_pulse_all_tasks), color = palette.accentText)
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = palette.accentText,
                    modifier = Modifier.size(LocalDuaGenAISizes.current.searchIcon),
                )
            }
        }
        tasks.forEachIndexed { index, task ->
            val expanded = expandedId == task.id
            HomePulseTaskCard(
                task = task,
                expanded = expanded,
                busy = task.id in busyTaskIds,
                onToggle = { expandedId = if (expanded) null else task.id },
                onAction = onAction?.let { handler -> { action: DuaTaskAction -> handler(task, action) } },
                modifier = Modifier.testTag("home_pulse_task_card_$index"),
            )
        }
    }
}

@Composable
private fun HomePulseTaskCard(
    task: DuaTask,
    expanded: Boolean,
    busy: Boolean,
    onToggle: () -> Unit,
    onAction: ((DuaTaskAction) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    val scheme = MaterialTheme.colorScheme
    val reduceMotion = rememberReduceMotion()
    val (glyph, label) = when (task.state) {
        DuaTaskState.Queued -> Icons.Outlined.RadioButtonUnchecked to stringResource(R.string.tasks_status_queued)
        DuaTaskState.Running -> Icons.Outlined.Sync to stringResource(R.string.tasks_status_running)
        DuaTaskState.Completed -> Icons.Outlined.CheckCircle to stringResource(R.string.tasks_status_done)
        DuaTaskState.Failed -> Icons.Outlined.ErrorOutline to stringResource(R.string.tasks_status_failed)
        DuaTaskState.Stopped -> Icons.Outlined.ErrorOutline to stringResource(R.string.tasks_status_stopped)
        DuaTaskState.TimedOut -> Icons.Outlined.ErrorOutline to stringResource(R.string.tasks_status_timed_out)
    }
    val failed = task.state == DuaTaskState.Failed || task.state == DuaTaskState.TimedOut
    val statusTint = when {
        task.state == DuaTaskState.Running -> palette.accentText
        failed -> scheme.error
        else -> palette.textSecondary
    }
    val border by animateColorAsState(
        targetValue = if (expanded) scheme.primary.copy(alpha = 0.52f) else palette.border,
        animationSpec = if (reduceMotion) snap() else tween(durationMillis = 200),
        label = "home_pulse_border",
    )
    val chevron by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = if (reduceMotion) snap() else tween(durationMillis = 200),
        label = "home_pulse_chevron",
    )
    val stateText = stringResource(if (expanded) R.string.home_pulse_expanded else R.string.home_pulse_collapsed)
    Surface(
        onClick = onToggle,
        shape = DuagenAIShapeTokens.pulseCard,
        color = scheme.surface,
        border = BorderStroke(1.dp, border),
        modifier = modifier
            .fillMaxWidth()
            .semantics { stateDescription = stateText }
            .animateContentSize(animationSpec = if (reduceMotion) snap() else tween(durationMillis = 220)),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = spacing.s12, vertical = spacing.md),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                Icon(glyph, contentDescription = null, tint = statusTint, modifier = Modifier.size(sizes.iconBase))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                        Text(
                            text = task.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary,
                            maxLines = if (expanded) 4 else 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            imageVector = Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = palette.textSecondary,
                            modifier = Modifier.size(sizes.searchIcon).rotate(chevron),
                        )
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = statusTint,
                    )
                }
                if (onAction != null) PulseActionCircle(task, busy, onAction)
            }
            if (expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = spacing.s12, end = spacing.s12, bottom = spacing.s12)
                        .testTag("home_pulse_details_${task.id}"),
                    verticalArrangement = Arrangement.spacedBy(spacing.md),
                ) {
                    HorizontalDivider(color = palette.border)
                    val detail = task.error?.takeIf { failed && it.isNotBlank() } ?: task.thoughtsSummary
                    Text(
                        text = detail.ifBlank { task.prompt },
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                    task.steps.take(3).forEach { step ->
                        Text(
                            text = stringResource(R.string.home_pulse_step, step),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/** Start (queued), Stop (running) or Retry (failed or timed out); a done task has none. */
@Composable
private fun PulseActionCircle(task: DuaTask, busy: Boolean, onAction: (DuaTaskAction) -> Unit) {
    val palette = teamilyPalette()
    val sizes = LocalDuaGenAISizes.current
    val running = task.state == DuaTaskState.Running
    val action = when (task.state) {
        DuaTaskState.Queued -> DuaTaskAction.Start
        DuaTaskState.Running -> DuaTaskAction.Cancel
        DuaTaskState.Failed, DuaTaskState.TimedOut -> DuaTaskAction.Retry
        else -> return
    }
    val description = when (action) {
        DuaTaskAction.Start -> stringResource(R.string.home_pulse_start_cd, task.title)
        DuaTaskAction.Cancel -> stringResource(R.string.home_pulse_stop_cd, task.title)
        else -> stringResource(R.string.home_pulse_retry_cd, task.title)
    }
    Surface(
        onClick = { if (!busy) onAction(action) },
        enabled = !busy,
        shape = CircleShape,
        color = if (running) palette.dangerSoft else palette.accentSoft,
        modifier = Modifier
            .size(sizes.touchTarget)
            .testTag("home_pulse_run_${task.id}")
            .semantics { contentDescription = description },
    ) {
        Box(contentAlignment = Alignment.Center) {
            when {
                busy -> CircularProgressIndicator(
                    modifier = Modifier.size(sizes.searchIcon),
                    strokeWidth = 2.dp,
                    color = palette.accentText,
                )
                running -> {
                    CircularProgressIndicator(modifier = Modifier.size(sizes.searchIcon), strokeWidth = 2.dp, color = palette.danger)
                    Icon(Icons.Rounded.Stop, contentDescription = null, tint = palette.danger, modifier = Modifier.size(sizes.iconChevron))
                }
                else -> Icon(
                    imageVector = if (action == DuaTaskAction.Retry) Icons.Rounded.Refresh else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = palette.accentText,
                    modifier = Modifier.size(sizes.iconBase),
                )
            }
        }
    }
}

/**
 * Dua home's smart prompt chips (Dua-Duet `HomeScreen`): one row of up to
 * three prompts under the Pulse, from [buildHomeSmartPrompts]. A tap sends the
 * prompt as the first message of a new Dua thread.
 */
@Composable
internal fun HomeSmartPrompts(
    prompts: List<String>,
    onPrompt: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (prompts.isEmpty()) return
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .testTag("home_smart_prompts"),
        horizontalArrangement = Arrangement.spacedBy(spacing.smd),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        prompts.forEachIndexed { index, prompt ->
            Surface(
                onClick = { onPrompt(prompt) },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier
                    .height(sizes.touchTarget)
                    .widthIn(max = sizes.smartPromptMaxWidth)
                    .semantics { role = Role.Button }
                    .testTag("home_smart_prompt_$index"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = spacing.s14),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = palette.accentText,
                        modifier = Modifier.size(sizes.smartPromptIcon),
                    )
                    Text(
                        text = prompt,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Dua-Duet `buildHomeSmartPrompts`: "Next steps" for the first Pulse task,
 * "Apply" for the first memory, then the fallbacks, at most three and no
 * repeats. Duet's "Review" (a task ready for review) and channel prompts are
 * not here: the app's tasks have no review state and Dua home has no channel.
 */
internal fun buildHomeSmartPrompts(
    taskTitle: String?,
    memoryTitle: String?,
    nextSteps: (String) -> String,
    apply: (String) -> String,
    fallbacks: List<String>,
): List<String> {
    val prompts = mutableListOf<String>()
    taskTitle?.takeIf { it.isNotBlank() }?.let { prompts += nextSteps(truncateCleanWords(it, SMART_PROMPT_TITLE_CHARS)) }
    memoryTitle?.takeIf { it.isNotBlank() }?.let { prompts += apply(truncateCleanWords(it, SMART_PROMPT_TITLE_CHARS)) }
    fallbacks.forEach { if (prompts.size < SMART_PROMPT_MAX && it !in prompts) prompts += it }
    return prompts.distinct().take(SMART_PROMPT_MAX)
}

private const val SMART_PROMPT_MAX = 3
private const val SMART_PROMPT_TITLE_CHARS = 20

/** Dua-Duet `truncateCleanWords`: cuts at a word near [maxChars] and adds an ellipsis. */
internal fun truncateCleanWords(raw: String, maxChars: Int): String {
    val clean = raw.trim()
    if (clean.length <= maxChars) return clean
    val slice = clean.substring(0, maxChars)
    val lastSpace = slice.lastIndexOf(' ')
    val base = if (lastSpace >= 8) slice.substring(0, lastSpace) else slice
    return base.trimEnd(',', '.', '-', ':', ';', ' ') + "…"
}
