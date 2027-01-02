package ai.duagenai.design.core.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.common.artifactTime
import ai.duagenai.design.core.common.cronSummaryText
import ai.duagenai.design.core.data.ChannelRule
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.TeamilyMonoStyle
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.model.AgentTriggerItem
import ai.duagenai.design.core.model.ArtifactItem
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.model.DuaTaskState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp

@Composable
internal fun ImportantTaskItem(
    task: DuaTask,
    onClick: () -> Unit,
) {
    val palette = teamilyPalette()
    val spacing = LocalDuaGenAISpacing.current
    val status = hubTaskStatus(task.state, palette)
    val statusRes =
        when (task.state) {
            DuaTaskState.Queued -> R.string.channel_hub_status_queued
            DuaTaskState.Running -> R.string.channel_hub_status_running
            DuaTaskState.Failed -> R.string.channel_hub_status_failed
            DuaTaskState.TimedOut -> R.string.channel_hub_status_timed_out
            DuaTaskState.Completed -> R.string.channel_hub_status_ready
            DuaTaskState.Stopped -> R.string.channel_hub_status_stopped
        }
    val caption =
        task.error?.takeIf { it.isNotBlank() }
            ?: task.thoughtsSummary.takeIf { it.isNotBlank() }
            ?: task.prompt
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(vertical = 4.dp)
                .testTag("channel_hub_task_${task.id}"),
        horizontalArrangement = Arrangement.spacedBy(spacing.s12),
        verticalAlignment = Alignment.Top,
    ) {
        HubTaskStateIcon(task.state)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(spacing.smd),
        ) {
            Text(
                text = task.title,
                style = MaterialTheme.typography.titleSmall,
                color = palette.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.smd),
            ) {
                Surface(
                    shape = CircleShape,
                    color = status.fill,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .size(6.dp)
                                    .background(status.ink, CircleShape),
                        )
                        Text(
                            text = stringResource(statusRes),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = status.ink,
                        )
                    }
                }
                if (task.steps.isNotEmpty()) {
                    Text(
                        text = task.steps.first(),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (caption.isNotBlank()) {
                Surface(
                    shape = TeamilyShapes.md,
                    color = palette.bgSurface,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(spacing.md),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = task.title,
                            style = DuaGenAITextStyles.snippet,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = caption,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ArtifactMiniCard(
    artifact: ArtifactItem,
    onClick: () -> Unit,
) {
    val palette = teamilyPalette()
    val spacing = LocalDuaGenAISpacing.current
    val tag =
        artifact.kind
            .ifBlank { artifact.type }
            .uppercase()
            .take(12)
    Column(
        modifier =
            Modifier
                .width(156.dp)
                .clickable(role = Role.Button, onClick = onClick)
                .testTag("channel_hub_artifact_${artifact.id}"),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Surface(
            shape = TeamilyShapes.md,
            color = palette.bgSurface,
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier.fillMaxWidth().height(96.dp),
        ) {
            Column(
                modifier = Modifier.padding(spacing.md),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(
                    shape = MaterialTheme.shapes.extraSmall,
                    color = palette.accentSoft,
                ) {
                    Text(
                        text = tag,
                        style = MaterialTheme.typography.bodySmall.merge(TeamilyMonoStyle),
                        fontWeight = FontWeight.Medium,
                        color = palette.accentText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                if (artifact.preview.isNotBlank()) {
                    Text(
                        text = artifact.preview,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = palette.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = artifact.title,
            style = MaterialTheme.typography.titleSmall,
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text =
                listOf(artifact.type, artifactTime(artifact))
                    .filter { it.isNotBlank() }
                    .joinToString(stringResource(R.string.meta_separator)),
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** One schedule of the channel: what Dua does, when, and whether it is on. */
@Composable
internal fun ScheduleRow(trigger: AgentTriggerItem) {
    val spacing = LocalDuaGenAISpacing.current
    val palette = teamilyPalette()
    Box(Modifier.fillMaxWidth().testTag("channel_schedule_${trigger.id}")) {
        Row(
            modifier = Modifier.padding(horizontal = spacing.lg, vertical = spacing.s12),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.smd),
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = trigger.prompt.trim().ifEmpty { stringResource(R.string.schedule_untitled) },
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = cronSummaryText(trigger.cronExpr),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                )
            }
            Surface(
                shape = CircleShape,
                color = if (trigger.enabled) palette.accentSoft else MaterialTheme.colorScheme.surfaceVariant,
            ) {
                Text(
                    text =
                        stringResource(
                            if (trigger.enabled) {
                                R.string.automation_status_active
                            } else {
                                R.string.automation_status_paused
                            },
                        ),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (trigger.enabled) palette.accentText else palette.textSecondary,
                    modifier = Modifier.padding(horizontal = spacing.smd, vertical = spacing.xxs),
                )
            }
        }
    }
}

/** One saved rule: its text in a hairline card, and Delete. */
@Composable
internal fun RuleRow(
    rule: ChannelRule,
    onDelete: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val palette = teamilyPalette()
    Box(Modifier.fillMaxWidth().testTag("channel_rule_${rule.id}")) {
        Row(
            modifier = Modifier.padding(start = spacing.lg, top = spacing.xs, bottom = spacing.xs, end = spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = rule.rule,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textPrimary,
                modifier = Modifier.weight(1f).padding(vertical = spacing.smd),
            )
            IconButton(onClick = onDelete, modifier = Modifier.testTag("channel_rule_delete_${rule.id}")) {
                Icon(
                    DuaIcons.Trash2,
                    contentDescription = stringResource(R.string.channel_info_delete_rule_cd, rule.rule),
                    tint = palette.textSecondary,
                )
            }
        }
    }
}

enum class ChannelDeleteStep { Ask, Deleting, Failed }

/** "Delete channel" at the foot of Channel info. [step] is null while its dialog is closed. */
data class ChannelDelete(
    val step: ChannelDeleteStep?,
    /** The channel's schedules that go on without it, or null while they are not known. */
    val runningSchedules: Int?,
    val onAsk: () -> Unit,
    val onCancel: () -> Unit,
    val onConfirm: () -> Unit,
)

@Composable
internal fun DeleteChannelButton(onClick: () -> Unit) {
    val danger = MaterialTheme.colorScheme.error
    OutlinedButton(
        onClick = onClick,
        shape = CircleShape,
        border = BorderStroke(1.dp, teamilyPalette().borderStrong),
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = LocalDuaGenAISizes.current.touchTarget)
                .testTag("channel_delete"),
    ) {
        Icon(DuaIcons.Trash2, contentDescription = null, tint = danger, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(LocalDuaGenAISpacing.current.sm))
        Text(
            text = stringResource(R.string.channel_delete),
            style = MaterialTheme.typography.labelLarge,
            color = danger,
        )
    }
}

/** Says what goes, what stays and what keeps running. It stays open while deleting and after a failure. */
@Composable
internal fun DeleteChannelDialog(
    channelTitle: String,
    delete: ChannelDelete,
) {
    val step = delete.step ?: return
    val deleting = step == ChannelDeleteStep.Deleting
    val scheme = MaterialTheme.colorScheme
    DuaAlertDialog(
        onDismissRequest = { if (!deleting) delete.onCancel() },
        title = { Text(stringResource(R.string.channel_delete_title, channelTitle)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(LocalDuaGenAISpacing.current.smd)) {
                Text(stringResource(R.string.channel_delete_body))
                if (delete.runningSchedules != 0) {
                    // Not known yet: say it for the general case, never that there are none.
                    val count = delete.runningSchedules
                    val keepRunning =
                        if (count == null) {
                            stringResource(R.string.channel_delete_schedules_unknown)
                        } else {
                            pluralStringResource(R.plurals.channel_delete_schedules, count, count)
                        }
                    val howToStop = pluralStringResource(R.plurals.channel_delete_schedules_stop, count ?: 2)
                    Text(
                        text =
                            buildAnnotatedString {
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(keepRunning) }
                                append(" ")
                                append(howToStop)
                            },
                        color = scheme.onSurface,
                        modifier = Modifier.testTag("channel_delete_schedules"),
                    )
                }
                if (step == ChannelDeleteStep.Failed) {
                    Row(horizontalArrangement = Arrangement.spacedBy(LocalDuaGenAISpacing.current.sm)) {
                        Icon(
                            DuaIcons.AlertCircle,
                            contentDescription = null,
                            tint = scheme.error,
                            modifier = Modifier.size(20.dp),
                        )
                        DuaStatusMessage(
                            text = stringResource(R.string.channel_delete_failed),
                            color = scheme.error,
                            liveRegionMode = LiveRegionMode.Assertive,
                            modifier = Modifier.testTag("channel_delete_failed"),
                        )
                    }
                }
            }
        },
        confirmButton = {
            DuaButton(
                variant = DuaButtonVariant.Destructive,
                enabled = !deleting,
                onClick = delete.onConfirm,
                modifier = Modifier.testTag("channel_delete_confirm"),
            ) {
                Text(
                    stringResource(
                        when (step) {
                            ChannelDeleteStep.Ask -> R.string.action_delete
                            ChannelDeleteStep.Deleting -> R.string.channel_delete_working
                            ChannelDeleteStep.Failed -> R.string.channel_delete_try_again
                        },
                    ),
                )
            }
        },
        dismissButton = {
            DuaButton(
                variant = DuaButtonVariant.Outline,
                enabled = !deleting,
                onClick = delete.onCancel,
                modifier = Modifier.testTag("channel_delete_cancel"),
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
