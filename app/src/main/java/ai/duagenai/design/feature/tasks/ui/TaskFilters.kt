package ai.duagenai.design.feature.tasks.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.model.DuaTaskState
import ai.duagenai.design.core.ui.DuaSegment
import ai.duagenai.design.core.ui.DuaSegmentedControl
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource

/** All tasks' two halves (owner decision 22 Dec 2026): work still open, and work that is over. */
enum class TasksView { Active, Done }

/** The states under [TasksView.Done]; every other state is Active. */
private val DoneTaskStates = setOf(DuaTaskState.Completed, DuaTaskState.Stopped)

/** What needs the owner first, then work in flight, then finished work. */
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
 * inside a state. A null [view] is both halves together, for the search.
 */
internal fun filterTasks(
    tasks: List<DuaTask>,
    query: String,
    view: TasksView?,
): List<DuaTask> {
    val q = query.trim()
    return tasks
        .filter { task ->
            (view == null || (task.state in DoneTaskStates) == (view == TasksView.Done)) && (
                q.isEmpty() ||
                    task.title.contains(q, ignoreCase = true) ||
                    task.prompt.contains(q, ignoreCase = true) ||
                    task.thoughtsSummary.contains(q, ignoreCase = true) ||
                    task.error.orEmpty().contains(q, ignoreCase = true)
            )
        }.sortedWith(compareBy<DuaTask> { stateRank(it.state) }.thenByDescending { it.createdAtMs })
}

/** Under the All tasks title: Active or Done, across the page. */
@Composable
internal fun TasksViewTabs(
    view: TasksView,
    onViewChange: (TasksView) -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    DuaSegmentedControl(
        segments =
            listOf(
                DuaSegment(stringResource(R.string.tasks_view_active), testTag = "tasks_view_active"),
                DuaSegment(stringResource(R.string.tasks_status_done), testTag = "tasks_view_done"),
            ),
        selectedIndex = view.ordinal,
        onSelect = { onViewChange(TasksView.entries[it]) },
        modifier = Modifier.fillMaxWidth().padding(horizontal = spacing.homeGutter),
    )
}
