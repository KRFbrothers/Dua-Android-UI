package ai.duagenai.design.core.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.model.DuaTaskState
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource

internal fun taskStateIcon(state: DuaTaskState): ImageVector =
    when (state) {
        DuaTaskState.Queued -> DuaIcons.Circle
        DuaTaskState.Running -> DuaIcons.RefreshCw
        DuaTaskState.Completed -> DuaIcons.CheckCircle2
        DuaTaskState.Failed -> DuaIcons.AlertCircle
        DuaTaskState.Stopped -> DuaIcons.Ban
        DuaTaskState.TimedOut -> DuaIcons.AlertCircle
    }

/** A task state's name ("Queued", "Done"...). */
@Composable
internal fun taskStateLabel(state: DuaTaskState): String =
    stringResource(
        when (state) {
            DuaTaskState.Queued -> R.string.tasks_status_queued
            DuaTaskState.Running -> R.string.tasks_status_running
            DuaTaskState.Completed -> R.string.tasks_status_done
            DuaTaskState.Failed -> R.string.tasks_status_failed
            DuaTaskState.Stopped -> R.string.tasks_status_stopped
            DuaTaskState.TimedOut -> R.string.tasks_status_timed_out
        },
    )

/** Dua-Duet `TaskStatusGlyph`: the state's icon at chip size, read out by the label beside it. */
@Composable
internal fun TaskStateGlyph(state: DuaTaskState) {
    Icon(
        taskStateIcon(state),
        contentDescription = null,
        tint = teamilyPalette().accentText,
        modifier = Modifier.size(LocalDuaGenAISizes.current.iconChevron),
    )
}
