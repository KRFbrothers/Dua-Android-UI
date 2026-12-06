package ai.duagenai.design.screens

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Search: quick commands, scope chips, typed filtering and opening a result. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class SearchScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val results = listOf(
        SearchResult("c1", SearchKind.Chat, "Roadmap planning", "Chat"),
        SearchResult("a1", SearchKind.Agent, "Research helper", "Agent"),
        SearchResult("s1", SearchKind.Space, "Launch brief", "Space · document"),
    )
    private val commands = mutableListOf<SearchCommand>()
    private val opened = mutableListOf<SearchResult>()

    private fun screen() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                SearchScreen(results = results, onCommand = { commands += it }, onOpen = { opened += it })
            }
        }
    }

    @Test
    fun showsQuickCommandsAndEveryRecentItem() {
        screen()
        compose.onNodeWithText("Quick Commands").assertIsDisplayed()
        compose.onNodeWithText("Recent").assertIsDisplayed()
        results.forEach { compose.onNodeWithText(it.title).performScrollTo().assertIsDisplayed() }
        compose.onNodeWithTag("search_cmd_VoiceLive").performScrollTo().performClick()
        assertEquals(listOf(SearchCommand.VoiceLive), commands)
    }

    @Test
    fun agentsChipKeepsOnlyAgents() {
        screen()
        compose.onNodeWithText("Agents").performClick()
        compose.onNodeWithText("Research helper").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Roadmap planning").assertDoesNotExist()
        compose.onNodeWithText("Launch brief").assertDoesNotExist()
    }

    @Test
    fun typingFiltersAndHidesQuickCommands() {
        screen()
        compose.onNodeWithTag("search_field").performTextInput("launch")
        compose.onNodeWithText("Quick Commands").assertDoesNotExist()
        compose.onNodeWithText("Results").assertIsDisplayed()
        compose.onNodeWithTag("search_result_Space_s1").performScrollTo().performClick()
        assertEquals(listOf("s1"), opened.map { it.id })
        compose.onNodeWithTag("search_field").performTextInput("zzz")
        compose.onNodeWithTag("search_empty").assertIsDisplayed()
    }

    @Test
    fun matchesChecksScopeAndText() {
        val chat = results[0]
        assertTrue(chat.matches("", SearchScope.All))
        assertTrue(chat.matches("ROADMAP", SearchScope.Chats))
        assertFalse(chat.matches("roadmap", SearchScope.Agents))
        assertFalse(chat.matches("brief", SearchScope.All))
    }
}
