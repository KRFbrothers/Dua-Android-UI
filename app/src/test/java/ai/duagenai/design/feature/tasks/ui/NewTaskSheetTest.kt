package ai.duagenai.design.feature.tasks.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.model.DuaTaskState
import ai.duagenai.design.core.network.ApiError
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The New task sheet: title and details become one prompt. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class NewTaskSheetTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun thePromptIsTheTitleThenTheDetails() {
        assertEquals("Book train", newTaskPrompt("  Book train ", "   "))
        assertEquals("Book train\n\nFriday, window seat", newTaskPrompt("Book train", "Friday, window seat"))
    }

    @Test
    fun createSendsThePromptAndIsOffWithoutATitle() {
        val created = mutableListOf<String>()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                NewTaskSheetContent(initialTitle = "", adding = false, onClose = {}, onCreate = { created += it })
            }
        }
        compose.onNodeWithTag("task_create_submit").assertIsNotEnabled()
        compose.onNodeWithTag("task_create_title_input").performTextInput("Book train")
        compose.onNodeWithTag("task_create_summary_input").performTextInput("Friday")
        compose.waitForIdle()
        compose.onNodeWithTag("task_create_submit").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(listOf("Book train\n\nFriday"), created)
    }

    @Test
    fun newTaskSheetContentShowsLoadingAndPreservesInputOnError() {
        var adding by mutableStateOf(false)
        var error by mutableStateOf<String?>(null)
        val created = mutableListOf<String>()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                NewTaskSheetContent(
                    initialTitle = "",
                    adding = adding,
                    error = error,
                    onClose = {},
                    onCreate = {
                        created += it
                        adding = true
                        error = null
                    },
                )
            }
        }
        compose.onNodeWithTag("task_create_title_input").performTextInput("Book flight")
        compose.onNodeWithTag("task_create_summary_input").performTextInput("Window seat")
        compose.onNodeWithTag("task_create_submit").assertIsEnabled().performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()

        // While submitting, spinner shows and submit stays disabled.
        assertEquals(listOf("Book flight\n\nWindow seat"), created)
        compose.onNodeWithTag("task_create_submit").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Creating task").assertExists()

        // On failure, inline error appears and typed inputs stay intact for retry.
        adding = false
        error = "Server unavailable."
        compose.waitForIdle()
        compose.onNodeWithTag("task_create_error").assertExists()
        compose.onNodeWithText("Server unavailable.").assertExists()
        compose.onNodeWithText("Book flight").assertExists()
        compose.onNodeWithText("Window seat").assertExists()

        compose.onNodeWithTag("task_create_submit").assertIsEnabled().performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(2, created.size)
        assertEquals("Book flight\n\nWindow seat", created.last())
    }

    @Test
    fun newTaskSheetWaitsForServerSuccessAndPreservesInputOnFailure() {
        var attempt = 0
        val secondAttempt = CompletableDeferred<DuaTask>()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaTasksRoute(
                    load = { emptyList() },
                    onCreateTask = { prompt ->
                        attempt += 1
                        if (attempt == 1) {
                            throw ApiError(status = 500, retryable = true, userMessage = "Server unavailable.")
                        }
                        secondAttempt.await().copy(title = prompt)
                    },
                )
            }
        }
        compose.waitForIdle()
        // Type into the main-window quick-add bar so NewTaskSheetContent opens pre-filled with initialTitle.
        compose.onNodeWithTag("tasks_add_field").performTextInput("Book flight")
        compose.waitForIdle()
        compose.onNodeWithTag("tasks_new_sheet_button").performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasTestTag("task_create_sheet")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("task_create_submit").assertIsEnabled().performSemanticsAction(SemanticsActions.OnClick)

        // Failure keeps the sheet open with typed value and displays the error.
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasTestTag("task_create_error")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("task_create_error").assertTextEquals("Server unavailable.")
        compose.onNodeWithTag("task_create_sheet").assertExists()

        // Retry stays open with loading indicator until server confirms.
        compose.onNodeWithTag("task_create_submit").assertIsEnabled().performSemanticsAction(SemanticsActions.OnClick)
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasTestTag("task_create_error")).fetchSemanticsNodes().isEmpty()
        }
        compose.onNodeWithTag("task_create_sheet").assertExists()
        compose.onNodeWithTag("task_create_submit").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Creating task").assertExists()

        secondAttempt.complete(
            DuaTask(
                id = "t_new",
                title = "Book flight",
                state = DuaTaskState.Queued,
                createdAtMs = System.currentTimeMillis(),
            ),
        )
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasTestTag("task_create_sheet")).fetchSemanticsNodes().isEmpty()
        }
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasText("Book flight", substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
