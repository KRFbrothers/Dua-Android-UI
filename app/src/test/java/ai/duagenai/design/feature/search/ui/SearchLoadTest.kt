package ai.duagenai.design.feature.search.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.ui.ListLoad
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Search says "No matches" only once every list and the server search have answered. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class SearchLoadTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var retries = 0
    private val chat = SearchResult("c1", SearchKind.Chat, "Weekly sync", "Chat")

    private fun search(load: ListLoad, text: String) {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                SearchScreen(results = listOf(chat), load = load, onRetry = { retries++ })
            }
        }
        compose.onNodeWithTag("search_field").performTextInput(text)
        compose.waitForIdle()
    }

    @Test
    fun loadingIsNotNoMatches() {
        search(ListLoad.Loading, "zzz")
        compose.onNodeWithTag("search_loading").assertExists()
        compose.onNodeWithTag("search_empty").assertDoesNotExist()
    }

    @Test
    fun loadingKeepsTheMatchesAlreadyFound() {
        search(ListLoad.Loading, "weekly")
        compose.onNodeWithTag("search_loading").assertDoesNotExist()
        compose.onNodeWithTag("search_section_Chats").assertExists()
    }

    @Test
    fun anErrorStaysAboveTheMatchesAndRetries() {
        search(ListLoad.Failed("Some results could not load."), "weekly")
        compose.onNodeWithTag("search_error").assertExists()
        compose.onNodeWithTag("search_section_Chats").assertExists()
        compose.onNodeWithContentDescription("Retry search").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(1, retries)
    }

    @Test
    fun anErrorWithNoMatchesIsNotNoMatches() {
        search(ListLoad.Failed("Some results could not load."), "zzz")
        compose.onNodeWithTag("search_error").assertExists()
        compose.onNodeWithTag("search_empty").assertDoesNotExist()
    }
}
