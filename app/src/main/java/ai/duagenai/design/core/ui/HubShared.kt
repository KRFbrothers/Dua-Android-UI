package ai.duagenai.design.core.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.TeamilyPalette
import ai.duagenai.design.core.designsystem.TeamilySansFontFamily
import ai.duagenai.design.core.designsystem.rememberReduceMotion
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.model.DuaTaskState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Shared building blocks of the two Everything Hubs: the Home Everything Hub (EverythingHubOverlay in
// feature/home/ui/HomeScreen.kt) and the Channel Hub (ChannelInfoContent in core/ui/ChannelInfoSheet.kt).

/** How many artifact cards a hub's horizontal Artifacts row shows. */
internal const val HUB_ARTIFACT_LIMIT = 10

/** How many resolved tasks a hub's Resolved section lists. */
private const val HUB_RESOLVED_LIMIT = 3

// The Channel Hub's 7-step size scale (12 / 13 / 14 / 15 / 16 / 17 / 26.sp), shared with the resolved rows.
internal val HubSize12 = 12.sp
internal val HubSize14 = 14.sp
internal val HubSize15 = 15.sp

/** A hub's open tasks: not Completed or Stopped, Failed or Timed out first, then Running, then the rest; newest first. */
internal fun hubOpenTasks(tasks: List<DuaTask>): List<DuaTask> =
    tasks.filter { it.state != DuaTaskState.Completed && it.state != DuaTaskState.Stopped }
        .sortedWith(
            compareBy<DuaTask> {
                when (it.state) {
                    DuaTaskState.Failed, DuaTaskState.TimedOut -> 0
                    DuaTaskState.Running -> 1
                    else -> 2
                }
            }.thenByDescending { it.createdAtMs },
        )

/** A hub's resolved tasks: Completed only, newest first. */
internal fun hubResolvedTasks(tasks: List<DuaTask>): List<DuaTask> =
    tasks.filter { it.state == DuaTaskState.Completed }
        .sortedByDescending { it.createdAtMs }

/** The icon and pill colours of one task state in both hubs. */
internal data class HubTaskStatus(val icon: ImageVector, val ink: Color, val fill: Color)

/** Green only for a task that runs or is done; red for Failed, amber for Timed out, neutral for the rest. */
internal fun hubTaskStatus(state: DuaTaskState, palette: TeamilyPalette): HubTaskStatus = when (state) {
    DuaTaskState.Running -> HubTaskStatus(Icons.Outlined.Sync, palette.accentText, palette.accentSoft)
    DuaTaskState.Completed -> HubTaskStatus(Icons.Outlined.CheckCircle, palette.accentText, palette.accentSoft)
    DuaTaskState.Failed -> HubTaskStatus(Icons.Outlined.ErrorOutline, palette.dangerInk, palette.dangerSoft)
    DuaTaskState.TimedOut -> HubTaskStatus(Icons.Outlined.Schedule, palette.warning, palette.warningSoft)
    DuaTaskState.Queued -> HubTaskStatus(Icons.Outlined.RadioButtonUnchecked, palette.textSecondary, palette.surfaceRecessed)
    DuaTaskState.Stopped -> HubTaskStatus(Icons.Outlined.Block, palette.textSecondary, palette.surfaceRecessed)
}

/** The 20dp state icon that leads a hub's task row; the pill beside it says the state in words. */
@Composable
internal fun HubTaskStateIcon(state: DuaTaskState, modifier: Modifier = Modifier) {
    val status = hubTaskStatus(state, teamilyPalette())
    Icon(
        imageVector = status.icon,
        contentDescription = null,
        tint = status.ink,
        modifier = modifier.size(LocalDuaGenAISizes.current.iconBase).testTag("hub_task_state_${state.name.lowercase()}"),
    )
}

/**
 * The collapsible "Resolved · N" section both hubs draw under All tasks: a 48dp header that expands or
 * collapses the list, then up to [HUB_RESOLVED_LIMIT] resolved tasks. Draws nothing when [tasks] is empty.
 * [headerTag] and [itemTagPrefix] keep each hub's own test tags.
 */
@Composable
internal fun HubResolvedSection(
    tasks: List<DuaTask>,
    onTaskClick: (DuaTask) -> Unit,
    headerTag: String,
    itemTagPrefix: String,
) {
    if (tasks.isEmpty()) return
    val palette = teamilyPalette()
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val reduceMotion = rememberReduceMotion()
    var expanded by remember { mutableStateOf(true) }
    val toggleLabel = stringResource(
        if (expanded) R.string.channel_hub_collapse_resolved_cd else R.string.channel_hub_expand_resolved_cd,
    )
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = sizes.touchTarget)
                .clickable(role = Role.Button, onClickLabel = toggleLabel) { expanded = !expanded }
                .semantics { heading() }
                .testTag(headerTag),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.smd),
        ) {
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = palette.textPrimary)) {
                        append(stringResource(R.string.channel_hub_resolved))
                    }
                    withStyle(SpanStyle(fontWeight = FontWeight.Medium, color = palette.textSecondary)) {
                        append(stringResource(R.string.meta_separator))
                        append(tasks.size.toString())
                    }
                },
                fontFamily = TeamilySansFontFamily,
                fontSize = HubSize15,
            )
            Icon(
                imageVector = if (expanded) Icons.Outlined.ExpandMore else Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = toggleLabel,
                tint = palette.textSecondary,
                modifier = Modifier.size(sizes.iconBase),
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = if (reduceMotion) fadeIn(tween(0)) else expandVertically() + fadeIn(),
            exit = if (reduceMotion) fadeOut(tween(0)) else shrinkVertically() + fadeOut(),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.smd)) {
                tasks.take(HUB_RESOLVED_LIMIT).forEach { task ->
                    HubResolvedTaskRow(
                        task = task,
                        onClick = { onTaskClick(task) },
                        modifier = Modifier.testTag(itemTagPrefix + task.id),
                    )
                }
            }
        }
    }
}

/** One resolved task row: a check circle, the title, and its summary or prompt; at least 48dp tall. */
@Composable
private fun HubResolvedTaskRow(
    task: DuaTask,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = teamilyPalette()
    val meta = task.thoughtsSummary.takeIf { it.isNotBlank() } ?: task.prompt
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(LocalDuaGenAISpacing.current.s12),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = Icons.Outlined.CheckCircle,
            contentDescription = null,
            tint = palette.accentText,
            modifier = Modifier.size(LocalDuaGenAISizes.current.iconBase),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = task.title,
                fontFamily = TeamilySansFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = HubSize14,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (meta.isNotBlank()) {
                Text(
                    text = meta,
                    fontFamily = TeamilySansFontFamily,
                    fontSize = HubSize12,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
