package ai.duagenai.design.feature.tasks.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.model.DuaTaskState
import ai.duagenai.design.core.ui.DuaIcons
import ai.duagenai.design.core.ui.DuaSegment
import ai.duagenai.design.core.ui.DuaSegmentedControl
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

/** All tasks' two halves (owner decision 22 Dec 2026): work still open, and work that is over. */
enum class TasksView { Active, Done }

/** The states under [TasksView.Done]; every other state is Active. */
private val DoneTaskStates = setOf(DuaTaskState.Completed, DuaTaskState.Stopped)

/** Dua-Duet `statusRank`: what needs the owner first, then work in flight, then finished work. */
private fun stateRank(state: DuaTaskState): Int =
    when (state) {
        DuaTaskState.Failed, DuaTaskState.TimedOut -> 0
        DuaTaskState.Queued -> 1
        DuaTaskState.Running -> 2
        DuaTaskState.Completed -> 3
        DuaTaskState.Stopped -> 4
    }

/**
 * Keeps the tasks of [view] whose title, prompt, summary or error holds [query], ordered by state and newest first
 * inside a state.
 */
internal fun filterTasks(
    tasks: List<DuaTask>,
    query: String,
    view: TasksView,
): List<DuaTask> {
    val q = query.trim()
    return tasks
        .filter { task ->
            (task.state in DoneTaskStates) == (view == TasksView.Done) && (
                q.isEmpty() ||
                    task.title.contains(q, ignoreCase = true) ||
                    task.prompt.contains(q, ignoreCase = true) ||
                    task.thoughtsSummary.contains(q, ignoreCase = true) ||
                    task.error.orEmpty().contains(q, ignoreCase = true)
            )
        }.sortedWith(compareBy<DuaTask> { stateRank(it.state) }.thenByDescending { it.createdAtMs })
}

/** Under the All tasks title: Active or Done, the Today chip and the search toggle. */
@Composable
internal fun TasksFilterHeader(
    view: TasksView,
    onViewChange: (TasksView) -> Unit,
    todayOnly: Boolean,
    onTodayOnlyChange: (Boolean) -> Unit,
    searchOpen: Boolean,
    onToggleSearch: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.homeGutter, vertical = spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(spacing.smd),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DuaSegmentedControl(
            segments =
                listOf(
                    DuaSegment(stringResource(R.string.tasks_view_active), testTag = "tasks_view_active"),
                    DuaSegment(stringResource(R.string.tasks_status_done), testTag = "tasks_view_done"),
                ),
            selectedIndex = view.ordinal,
            onSelect = { onViewChange(TasksView.entries[it]) },
            modifier = Modifier.weight(1f),
        )
        FilterChip(
            selected = todayOnly,
            onClick = { onTodayOnlyChange(!todayOnly) },
            label = { Text(stringResource(R.string.tasks_filter_today), style = DuaGenAITextStyles.filterChip) },
            shape = CircleShape,
            colors =
                FilterChipDefaults.filterChipColors(
                    containerColor = palette.bgSurface,
                    labelColor = palette.textPrimary,
                    selectedContainerColor = palette.accentSoft,
                    selectedLabelColor = palette.accentText,
                ),
            border =
                BorderStroke(
                    sizes.strokeThin,
                    if (todayOnly) palette.accentText else palette.borderStrong,
                ),
            modifier = Modifier.heightIn(min = sizes.chipHeight).testTag("tasks_today_chip"),
        )
        val searchCd =
            stringResource(if (searchOpen) R.string.tasks_search_close_cd else R.string.tasks_search_tasks_cd)
        Box(
            modifier =
                Modifier
                    .size(sizes.touchTarget)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onToggleSearch)
                    .semantics { contentDescription = searchCd }
                    .testTag("tasks_search_toggle_button"),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (searchOpen) DuaIcons.X else DuaIcons.Search,
                contentDescription = null,
                tint = palette.textPrimary,
                modifier = Modifier.size(sizes.iconBase),
            )
        }
    }
}
