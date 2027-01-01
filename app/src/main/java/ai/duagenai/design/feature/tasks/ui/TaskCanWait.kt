package ai.duagenai.design.feature.tasks.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaCard
import ai.duagenai.design.core.ui.DuaIcons
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics

/** From this age on, a task that needs the owner moves from "Needs you" to "Can wait" (owner decision 2 Jan 2027). */
internal const val CAN_WAIT_AFTER_MS = 3 * 24 * 60 * 60_000L

/**
 * Whether the task has sat untouched for [CAN_WAIT_AFTER_MS]: since it ended, or since it was added when it has no end
 * time. A task with no time at all is never old, so it cannot be hidden by mistake.
 */
internal fun DuaTask.canWait(nowMs: Long): Boolean {
    val since = endedAtMs.takeIf { it > 0L } ?: createdAtMs
    return since > 0L && nowMs - since >= CAN_WAIT_AFTER_MS
}

/** "Can wait · 4": the one heading of All tasks that folds. */
@Composable
internal fun CanWaitHeader(
    count: Int,
    open: Boolean,
    onToggle: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    val toggleLabel = stringResource(if (open) R.string.tasks_can_wait_hide_cd else R.string.tasks_can_wait_show_cd)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = spacing.sm)
            .heightIn(min = sizes.touchTarget)
            .clickable(role = Role.Button, onClickLabel = toggleLabel, onClick = onToggle)
            .padding(horizontal = spacing.homeGutter)
            .semantics { heading() }
            .testTag("tasks_can_wait_header"),
        horizontalArrangement = Arrangement.spacedBy(spacing.smd),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.tasks_section_can_wait) + stringResource(R.string.meta_separator) + count,
            style = DuaGenAITextStyles.listSection,
            color = ink,
        )
        Icon(
            if (open) DuaIcons.ChevronDown else DuaIcons.ChevronRight,
            contentDescription = null,
            tint = ink,
            modifier = Modifier.size(sizes.iconBase),
        )
    }
}

/** Stands in for "Needs you" when only older tasks wait: says where they are, and [onShow] opens them. */
@Composable
internal fun NothingNewCard(
    olderCount: Int,
    onShow: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    DuaCard(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.homeGutter)
            .padding(top = spacing.s14, bottom = spacing.xs)
            .testTag("tasks_nothing_new"),
    ) {
        Column(Modifier.padding(spacing.s20), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
            Text(
                stringResource(R.string.tasks_nothing_new_title),
                style = DuaGenAITextStyles.innerTitle,
                color = scheme.onSurface,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                pluralStringResource(R.plurals.tasks_nothing_new_older, olderCount, olderCount),
                style = DuaGenAITextStyles.chatReply,
                color = scheme.onSurfaceVariant,
            )
            DuaButton(
                onClick = onShow,
                modifier =
                    Modifier
                        .padding(top = spacing.s12)
                        .heightIn(min = LocalDuaGenAISizes.current.touchTarget)
                        .testTag("tasks_see_them"),
            ) {
                Text(stringResource(R.string.tasks_see_them), style = DuaGenAITextStyles.cardTitle)
            }
        }
    }
}
