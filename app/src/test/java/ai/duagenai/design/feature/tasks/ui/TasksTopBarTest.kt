package ai.duagenai.design.feature.tasks.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The All tasks top row: Back, the title and one search circle. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class TasksTopBarTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun backLeavesAndTheOnlyOtherButtonSearchesTheTasks() {
        var backs = 0
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaTasksScreen(
                    load = TasksLoad.Loaded(emptyList()),
                    onRetry = {},
                    onAdd = {},
                    onBack = { backs++ },
                )
            }
        }
        compose.onNodeWithTag("tasks_screen_title").assertTextEquals("All tasks")
        compose.onNodeWithContentDescription("Open menu").assertDoesNotExist()

        compose.onNodeWithTag("tasks_search_open").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("tasks_search_input").assertExists()
        // Back closes the search first, then leaves.
        compose.onNodeWithContentDescription("Back").performClick()
        compose.waitForIdle()
        assertEquals(0, backs)
        compose.onNodeWithTag("tasks_screen_title").assertExists()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.waitForIdle()
        assertEquals(1, backs)
    }

    @Test
    fun signedOutShowsInlineSignInPromptAndInvokesOnSignIn() {
        var signIns = 0
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaTasksScreen(
                    load = TasksLoad.SignedOut,
                    onRetry = {},
                    onAdd = {},
                    onSignIn = { signIns++ },
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("tasks_signed_out").assertExists()
        compose.onNodeWithText("Sign in to see your tasks").assertExists()
        compose.onNodeWithText("No tasks yet").assertDoesNotExist()
        // Nothing here works without a session, so none of it shows.
        compose.onNodeWithTag("tasks_search_open").assertDoesNotExist()
        compose.onNodeWithTag("tasks_view_active").assertDoesNotExist()
        compose.onNodeWithTag("tasks_add_field").assertDoesNotExist()
        compose.onNodeWithTag("tasks_sign_in_button").performClick()
        compose.waitForIdle()
        assertEquals(1, signIns)
    }
}
