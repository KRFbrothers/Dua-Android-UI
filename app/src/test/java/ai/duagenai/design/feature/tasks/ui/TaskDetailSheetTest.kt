package ai.duagenai.design.feature.tasks.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.model.DuaTaskState
import ai.duagenai.design.core.model.DuaTaskStepState
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The task sheet opened from a Tasks row. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class TaskDetailSheetTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val calls = mutableListOf<Pair<String, DuaTaskAction>>()

    /** Opens [task] from its row, or by request when the default filter hides the row (a finished task). */
    private fun open(
        task: DuaTask,
        byRequest: Boolean = false,
    ) {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaTasksRoute(
                    load = { listOf(task) },
                    onAction = { t, action ->
                        calls += t.id to action
                        t
                    },
                    openTaskRequest = task.id.takeIf { byRequest },
                )
            }
        }
        compose.waitForIdle()
        if (!byRequest) {
            compose.onNodeWithTag("task_row_${task.id}").performSemanticsAction(SemanticsActions.OnClick)
        }
        compose.waitForIdle()
        compose.onNodeWithTag("task_detail_view_sheet").assertExists()
    }

    @Test
    fun aFailedTaskSaysWhyItStoppedListsItsStepsAndRetries() {
        open(
            DuaTask(
                id = "f",
                title = "Mail digest",
                state = DuaTaskState.Failed,
                createdAtMs = System.currentTimeMillis(),
                error = "Mail server timed out",
                prompt = "Summarize today's mail",
                steps = listOf("Read inbox", "Draft digest", "Send it"),
                stepStates =
                    listOf(DuaTaskStepState.Completed, DuaTaskStepState.Failed, DuaTaskStepState.Skipped),
            ),
        )
        compose.onNodeWithText("Summarize today's mail").assertExists()
        compose.onNodeWithText("Why it stopped").assertExists()
        // The steps are always listed, each with its own state.
        compose.onNodeWithTag("task_view_step_0").assertTextEquals("Read inbox", "Done")
        // The failed step is told apart by its red mark, its state for a screen reader, and the reason under it.
        compose
            .onNodeWithTag("task_view_step_1")
            .assertTextEquals("Draft digest")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Failed"))
        compose.onNodeWithText("Mail server timed out").assertExists()
        compose.onNodeWithTag("task_view_step_2").assertTextEquals("Send it", "Skipped")

        compose.onNodeWithTag("task_view_retry_button").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(listOf("f" to DuaTaskAction.Retry), calls)
    }

    @Test
    fun aRunningTaskShowsItsStepAndStopsFromTheSheet() {
        open(
            DuaTask(
                id = "r",
                title = "Draft reply",
                state = DuaTaskState.Running,
                createdAtMs = 1,
                steps = listOf("Read", "Write"),
                stepStates = listOf(DuaTaskStepState.Completed, DuaTaskStepState.Pending),
            ),
        )
        compose.onNodeWithTag("task_view_status").assertTextEquals("Working \u00b7 step 2 of 2")
        compose.onNodeWithTag("task_view_step_1").assertTextEquals("Write", "Working now")
        compose.onNodeWithTag("task_view_retry_button").assertDoesNotExist()
        compose.onNodeWithTag("task_view_stop_button").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(listOf("r" to DuaTaskAction.Cancel), calls)
    }

    @Test
    fun aWaitingTaskStartsOrIsCancelledAndCloseClosesTheSheet() {
        val now = System.currentTimeMillis()
        open(DuaTask(id = "q", title = "Plan the trip", state = DuaTaskState.Queued, createdAtMs = now))
        compose.onNodeWithTag("task_view_start_button").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithTag("task_view_cancel_button").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(listOf("q" to DuaTaskAction.Start, "q" to DuaTaskAction.Cancel), calls)

        compose.onNodeWithTag("task_view_close").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithTag("task_detail_view_sheet").assertDoesNotExist()
    }

    @Test
    fun aCompletedTaskShowsTheDocumentDuaWroteAndCopiesIt() {
        open(
            DuaTask(
                id = "d",
                title = "Trip plan",
                state = DuaTaskState.Completed,
                createdAtMs = 1,
                result = "Day one: the old city.",
            ),
            byRequest = true,
        )
        compose.onNodeWithText("What Dua wrote").assertExists()
        compose.onNodeWithText("Day one: the old city.", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("task_view_copy").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithTag("task_view_copied").assertExists()
    }
}
