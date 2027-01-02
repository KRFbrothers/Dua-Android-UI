package ai.duagenai.design.feature.tasks.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.model.DuaTaskState
import ai.duagenai.design.core.model.DuaTaskStepState
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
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
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A task on its own page: its steps on one line, what each found, and what Dua wrote. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class TaskPageTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun open(task: DuaTask) {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaTasksRoute(load = { listOf(task) }, openTaskRequest = task.id)
            }
        }
        compose.waitForIdle()
    }

    private fun tap(tag: String) {
        compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }

    private fun back() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    private val finished =
        DuaTask(
            id = "d",
            title = "Trip plan",
            state = DuaTaskState.Completed,
            createdAtMs = 1,
            steps = listOf("Research", "Check the research", "Write the document"),
            stepStates = List(3) { DuaTaskStepState.Completed },
            stepOutputs = listOf("**Goa** is warm.", "All good.", "Day one: the **old** city."),
            result = "Day one: the **old** city.",
        )

    @Test
    fun aFinishedTaskFoldsItsEarlierSteps() {
        open(finished)
        compose.onNodeWithTag("task_view_earlier_steps").assertTextEquals("2 earlier steps")
        compose.onNodeWithTag("task_view_step_0").assertDoesNotExist()
        // The last step is the document, so its text stands once, in the card.
        compose.onNodeWithTag("task_view_step_2").assertTextEquals("Write the document", "Done")

        tap("task_view_earlier_steps")
        compose.onNodeWithTag("task_view_earlier_steps").assertTextEquals("Hide steps")
        compose.onNodeWithTag("task_view_step_0").assertTextEquals("Research", "Goa is warm.")
        compose.onNodeWithTag("task_view_step_1").assertTextEquals("Check the research", "All good.")
    }

    @Test
    fun aTapOnAStepOpensAllItWrote() {
        open(finished)
        tap("task_view_earlier_steps")
        compose.onNodeWithTag("task_view_step_text_0").assertDoesNotExist()
        tap("task_view_step_0")
        compose.onNodeWithTag("task_view_step_text_0").assertExists()
        compose.onNodeWithTag("task_view_step_0").assertTextEquals("Research")
        tap("task_view_step_0")
        compose.onNodeWithTag("task_view_step_text_0").assertDoesNotExist()
    }

    @Test
    fun shareSendsWhatDuaWroteWithoutMarks() {
        open(finished)
        tap("task_view_share")
        val chooser = shadowOf(compose.activity).nextStartedActivity
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        @Suppress("DEPRECATION")
        val send = chooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!
        assertEquals(Intent.ACTION_SEND, send.action)
        assertEquals("Day one: the old city.", send.getStringExtra(Intent.EXTRA_TEXT))
    }

    @Test
    fun backClosesThePageAndNotTheList() {
        val now = System.currentTimeMillis()
        val waiting = DuaTask(id = "q", title = "Plan the trip", state = DuaTaskState.Queued, createdAtMs = now)
        var left = 0
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaTasksRoute(load = { listOf(waiting) }, onBack = { left++ })
            }
        }
        compose.waitForIdle()
        tap("task_row_q")
        compose.onNodeWithTag("task_detail_view_sheet").assertExists()
        back()
        assertEquals(0, left)
        compose.onNodeWithTag("task_detail_view_sheet").assertDoesNotExist()
        compose.onNodeWithTag("tasks_screen_title").assertExists()
    }

    /** Opened from Everything, Global search or a channel, so Back goes there and not to All tasks. */
    @Test
    fun backFromATaskAnotherScreenOpenedLeavesAllTasks() {
        var left = 0
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaTasksRoute(load = { listOf(finished) }, openTaskRequest = finished.id, onBack = { left++ })
            }
        }
        compose.waitForIdle()
        back()
        assertEquals(1, left)
        // The page stays until the screen is gone, so the list never shows.
        compose.onNodeWithTag("task_detail_view_sheet").assertExists()
    }

    @Test
    fun aStepThatAlreadyShowsAllItWroteHasNothingToOpen() {
        open(finished)
        tap("task_view_earlier_steps")
        compose.onNodeWithTag("task_view_step_1").assertTextEquals("Check the research", "All good.")
        compose.onNodeWithTag("task_view_step_1").assertHasNoClickAction()
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun aStepWhosePreviewIsCutOpens() {
        val long = List(60) { "word" }.joinToString(" ")
        open(finished.copy(stepOutputs = listOf(long, "All good.", "Day one: the **old** city.")))
        tap("task_view_earlier_steps")
        compose.onNodeWithTag("task_view_step_0").assertHasClickAction()
        compose.onNodeWithTag("task_view_step_1").assertHasNoClickAction()
        tap("task_view_step_0")
        compose.onNodeWithTag("task_view_step_text_0").assertExists()
        // Still there to close it again.
        tap("task_view_step_0")
        compose.onNodeWithTag("task_view_step_text_0").assertDoesNotExist()
    }

    @Test
    fun aTaskThatStoppedBeforeAnyStepFailedStillSaysWhy() {
        open(
            DuaTask(
                id = "t",
                title = "Trip plan",
                state = DuaTaskState.TimedOut,
                createdAtMs = System.currentTimeMillis(),
                error = "It ran out of time.",
                steps = listOf("Research"),
                stepStates = listOf(DuaTaskStepState.Pending),
            ),
        )
        compose.onNodeWithTag("task_view_error").assertExists()
        compose.onNodeWithText("It ran out of time.").assertExists()
        compose.onNodeWithTag("task_view_step_0").assertTextEquals("Research", "Not started")
    }
}
