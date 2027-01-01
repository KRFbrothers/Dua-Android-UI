package ai.duagenai.design.feature.tasks.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.model.DuaTaskState
import ai.duagenai.design.core.model.DuaTaskStepState
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Tasks rows and headings: what needs the owner first, plain words, one labelled button. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class TaskRowsTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun task(
        id: String,
        state: DuaTaskState,
        at: Long,
        title: String = "Task $id",
    ) = DuaTask(id = id, title = title, state = state, createdAtMs = at)

    private fun screen(
        vararg tasks: DuaTask,
        busy: Set<String> = emptySet(),
        onTaskAction: ((DuaTask, DuaTaskAction) -> Unit)? = { _, _ -> },
    ) {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaTasksScreen(
                    load = TasksLoad.Loaded(tasks.toList()),
                    onRetry = {},
                    onAdd = {},
                    nowMs = NOW,
                    busyTaskIds = busy,
                    onTaskAction = onTaskAction,
                )
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun whatNeedsTheOwnerComesBeforeWhatIsRunning() {
        val sorted =
            filterTasks(
                listOf(
                    task("r", DuaTaskState.Running, 20),
                    task("q1", DuaTaskState.Queued, 5),
                    task("t", DuaTaskState.TimedOut, 1),
                    task("q2", DuaTaskState.Queued, 9),
                ),
                "",
                TasksView.Active,
            )
        val sections = buildTaskSections(sorted, nowMs = 20)
        assertEquals(listOf("needs_you", "working"), sections.map { it.key })
        assertEquals(listOf("t", "q2", "q1"), sections[0].tasks.map { it.id })
        assertEquals(listOf("r"), sections[1].tasks.map { it.id })
        assertEquals(emptyList<TaskSection>(), buildTaskSections(emptyList(), nowMs = 20))
    }

    @Test
    fun eachRowSaysWhereItStandsInPlainWords() {
        screen(
            task("q", DuaTaskState.Queued, NOW - 3 * HOUR, "Plan the trip"),
            task("f", DuaTaskState.Failed, NOW - 5 * HOUR, "Mail digest")
                .copy(error = "Mail server timed out", endedAtMs = NOW - 12 * MINUTE),
            task("r", DuaTaskState.Running, NOW - 2 * HOUR, "Check mails").copy(
                steps = listOf("Read", "Sort", "Write"),
                stepStates =
                    listOf(DuaTaskStepState.Completed, DuaTaskStepState.Pending, DuaTaskStepState.Pending),
            ),
        )
        compose.onNodeWithText("Needs you").assertExists()
        compose.onNodeWithText("Working now").assertExists()
        compose.onNodeWithText("Waiting \u00b7 added 3h ago").assertExists()
        compose.onNodeWithText("Didn\u2019t finish \u00b7 12m ago").assertExists()
        compose.onNodeWithText("Mail server timed out").assertExists()
        compose.onNodeWithText("Working \u00b7 step 2 of 3").assertExists()
    }

    /** A server row without its end time shows no time, rather than the time it was added. */
    @Test
    fun anUnknownEndTimeIsLeftOut() {
        screen(task("f", DuaTaskState.Failed, NOW - 5 * HOUR))
        compose.onNodeWithText("Didn\u2019t finish").assertExists()
    }

    @Test
    fun eachOpenTaskHasOneLabelledButtonForItsState() {
        val calls = mutableListOf<Pair<String, DuaTaskAction>>()
        screen(
            task("q", DuaTaskState.Queued, NOW - 1 * HOUR, "Plan the trip"),
            task("r", DuaTaskState.Running, NOW - 2 * HOUR, "Check mails"),
            task("t", DuaTaskState.TimedOut, NOW - 3 * HOUR, "Draft reply"),
        ) { task, action -> calls += task.id to action }
        compose.onNodeWithContentDescription("Start Plan the trip").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithContentDescription("Stop Check mails").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithContentDescription("Retry Draft reply").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(
            listOf("q" to DuaTaskAction.Start, "r" to DuaTaskAction.Cancel, "t" to DuaTaskAction.Retry),
            calls,
        )
    }

    @Test
    fun aBusyTaskButtonIsOff() {
        screen(task("q", DuaTaskState.Queued, NOW - HOUR), busy = setOf("q"))
        compose.onNodeWithTag("task_run_button_q").assertIsNotEnabled()
    }

    /** The server refuses Retry on a stopped task, so its row has no button. */
    @Test
    fun aFinishedOrStoppedTaskHasNoButton() {
        screen(task("d", DuaTaskState.Completed, 2), task("s", DuaTaskState.Stopped, 1))
        compose.onNodeWithTag("tasks_view_done").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithTag("task_row_d").assertExists()
        compose.onNodeWithTag("task_row_s").assertExists()
        compose.onNodeWithTag("task_run_button_d").assertDoesNotExist()
        compose.onNodeWithTag("task_run_button_s").assertDoesNotExist()
    }

    @Test
    fun withoutAnActionHandlerATaskHasNoButton() {
        screen(task("q", DuaTaskState.Queued, NOW - HOUR, "Plan the trip"), onTaskAction = null)
        compose.onNodeWithText("Plan the trip").assertExists()
        compose.onNodeWithTag("task_run_button_q").assertDoesNotExist()
    }

    private companion object {
        const val NOW = 1_800_000_000_000L
        const val MINUTE = 60_000L
        const val HOUR = 60 * MINUTE
    }
}
