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

/** The Tasks tab's Dua-Duet `TasksScreen` top bar: menu, title, and Search / Space / profile. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class TasksTopBarTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun eachTopBarButtonOpensItsPlaceAndBackReplacesTheMenu() {
        val opened = mutableListOf<String>()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaTasksScreen(
                    load = TasksLoad.Loaded(emptyList()),
                    filter = TasksFilter.All,
                    onFilterChange = {},
                    onRetry = {},
                    onAdd = {},
                    onBack = { opened += "back" },
                    onOpenSearch = { opened += "search" },
                    onOpenSettings = { opened += "settings" },
                    userName = "Fareed Khan",
                )
            }
        }
        compose.onNodeWithTag("tasks_screen_title").assertTextEquals("All tasks")
        compose.onNodeWithContentDescription("Open menu").assertDoesNotExist()
        compose.onNodeWithText("F").assertExists()

        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithTag("tasks_global_search_button").performClick()
        compose.onNodeWithTag("tasks_profile_button").performClick()
        compose.waitForIdle()
        assertEquals(listOf("back", "search", "settings"), opened)
    }

    @Test
    fun signedOutShowsInlineSignInPromptAndInvokesOnSignIn() {
        var signIns = 0
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaTasksScreen(
                    load = TasksLoad.SignedOut,
                    filter = TasksFilter.All,
                    onFilterChange = {},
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
        compose.onNodeWithTag("tasks_sign_in_button").performClick()
        compose.waitForIdle()
        assertEquals(1, signIns)
    }
}
