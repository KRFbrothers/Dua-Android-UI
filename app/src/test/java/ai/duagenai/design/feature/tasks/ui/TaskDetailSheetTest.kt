package ai.duagenai.design.feature.tasks.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.model.DuaTaskState
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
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

/** The Dua-Duet task detail sheet opened from a Tasks row. */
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
    fun aFailedTaskShowsItsErrorWhatDuaWroteAndStepsAndRetries() {
        open(
            DuaTask(
                id = "f",
                title = "Mail digest",
                state = DuaTaskState.Failed,
                createdAtMs = 1,
                error = "Mail server timed out",
                prompt = "Summarize today's mail",
                thoughtsSummary = "Read 12 mails, two need a reply.",
                steps = listOf("Read inbox", "Draft digest"),
            ),
        )
        compose.onNodeWithText("Summarize today's mail").assertExists()
        compose.onNodeWithText("Run failed").assertExists()
        compose.onNodeWithText("What Dua wrote").assertExists()
        compose.onNodeWithText("Read 12 mails, two need a reply.").assertExists()

        compose.onNodeWithText("Read inbox").assertDoesNotExist()
        compose.onNodeWithText("2 steps").assertExists()
        compose.onNodeWithTag("task_view_steps_toggle").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithText("Read inbox").assertExists()
        compose.onNodeWithText("Hide steps").assertExists()

        compose.onNodeWithTag("task_view_retry_button").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(listOf("f" to DuaTaskAction.Retry), calls)
    }

    @Test
    fun aRunningTaskStopsFromTheSheet() {
        open(DuaTask(id = "r", title = "Draft reply", state = DuaTaskState.Running, createdAtMs = 1))
        compose.onNodeWithTag("task_view_state_pill").assertExists()
        compose.onNodeWithTag("task_view_retry_button").assertDoesNotExist()
        compose.onNodeWithTag("task_view_stop_button").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(listOf("r" to DuaTaskAction.Cancel), calls)
    }

    @Test
    fun copySummarySaysItWasCopiedAndBackClosesTheSheet() {
        open(DuaTask(id = "q", title = "Plan the trip", state = DuaTaskState.Queued, createdAtMs = 1))
        compose.onNodeWithTag("task_view_start_button").assertExists()
        compose.onNodeWithTag("task_view_overflow_button").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithTag("task_view_copy_summary").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithTag("task_view_copied").assertExists()

        compose.onNodeWithTag("task_view_back_button").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithTag("task_detail_view_sheet").assertDoesNotExist()
    }

    @Test
    fun aCompletedTaskShowsTheDocumentDuaWrote() {
        open(
            DuaTask(
                id = "d",
                title = "Trip plan",
                state = DuaTaskState.Completed,
                createdAtMs = 1,
                thoughtsSummary = "Research (done)",
                result = "Day one: the old city.",
            ),
            byRequest = true,
        )
        compose.onNodeWithText("Day one: the old city.", useUnmergedTree = true).assertExists()
    }
}
