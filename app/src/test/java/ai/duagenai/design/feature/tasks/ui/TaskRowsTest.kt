package ai.duagenai.design.feature.tasks.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.model.DuaTaskState
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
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

/** Tasks rows and groups (Dua-Duet `TaskRowItem` and `buildTaskSections`). */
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

    @Test
    fun eachStateIsOneGroup() {
        val sorted =
            filterTasks(
                listOf(
                    task("q1", DuaTaskState.Queued, 5),
                    task("f", DuaTaskState.Failed, 1),
                    task("q2", DuaTaskState.Queued, 9),
                ),
                "",
                TasksView.Active,
            )
        val sections = buildTaskSections(sorted)
        assertEquals(listOf("failed", "queued"), sections.map { it.key })
        assertEquals(listOf("q2", "q1"), sections[1].tasks.map { it.id })
        assertEquals(emptyList<TaskSection>(), buildTaskSections(emptyList()))
    }

    @Test
    fun aGroupFoldsAwayAndOpensAgain() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaTasksRoute(load = { listOf(task("q", DuaTaskState.Queued, 1, "Plan the trip")) })
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Queued · 1").assertExists()
        compose.onNodeWithText("Plan the trip").assertExists()
        compose.onNodeWithTag("tasks_group_queued").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithText("Plan the trip").assertDoesNotExist()
        compose.onNodeWithTag("tasks_group_queued").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithText("Plan the trip").assertExists()
    }

    @Test
    fun theRunCircleStartsAQueuedTaskAndContinueMovedIntoTheDetailSheet() {
        val calls = mutableListOf<Pair<String, DuaTaskAction>>()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaTasksRoute(
                    load = {
                        listOf(
                            task("q", DuaTaskState.Queued, 2, "Plan the trip"),
                            task("f", DuaTaskState.Failed, 1, "Mail digest").copy(error = "Mail server timed out"),
                        )
                    },
                    onAction = { t, action ->
                        calls += t.id to action
                        t
                    },
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Start Plan the trip").assertExists()
        compose.onNodeWithTag("task_run_button_q").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithText("· Mail server timed out").assertExists()
        compose.onNodeWithContentDescription("Retry Mail digest").assertExists()
        // Continue is no longer on the row: it lives in the task detail sheet.
        compose.onNodeWithText("Continue").assertDoesNotExist()
        compose.onNodeWithTag("task_row_f").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithTag("task_view_continue_button").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(listOf("q" to DuaTaskAction.Start, "f" to DuaTaskAction.Continue), calls)
    }

    @Test
    fun theRunCircleStopsARunningTaskAndRetriesAFailedOne() {
        val calls = mutableListOf<Pair<String, DuaTaskAction>>()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaTasksRoute(
                    load = {
                        listOf(
                            task("r", DuaTaskState.Running, 2, "Check mails"),
                            task("f", DuaTaskState.Failed, 1, "Draft reply"),
                        )
                    },
                    onAction = { t, action ->
                        calls += t.id to action
                        t
                    },
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Stop Check mails").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Retry Draft reply").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(listOf("r" to DuaTaskAction.Cancel, "f" to DuaTaskAction.Retry), calls)
    }

    @Test
    fun withoutAnActionHandlerATaskHasNoRunCircle() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaTasksRoute(load = { listOf(task("q", DuaTaskState.Queued, 1, "Plan the trip")) })
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Plan the trip").assertExists()
        compose.onNodeWithTag("task_run_button_q").assertDoesNotExist()
    }
}
