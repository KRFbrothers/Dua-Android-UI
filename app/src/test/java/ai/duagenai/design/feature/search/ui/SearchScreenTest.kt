package ai.duagenai.design.feature.search.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.common.DuaFeatures
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.text.SpanStyle
import ai.duagenai.design.core.model.ArtifactItem
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import ai.duagenai.design.feature.agentprofile.ui.matches

/** Search: quick commands, scope chips, typed filtering and opening a result. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class SearchScreenTest {

    // These tests exercise parts hidden for now in the app (owner decision 14 Dec 2026),
    // so every hidden part is shown here; DuaFeaturesTest checks the app defaults.
    @Before
    fun showHiddenParts() = DuaFeatures.showAllForTests()

    @After
    fun resetHiddenParts() = DuaFeatures.resetForTests()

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
        compose.onNodeWithText("QUICK ACTIONS (3)").assertIsDisplayed()
        // The taller Dua-Duet header pushes Recent below the default test screen's fold.
        compose.onNodeWithText("RECENT (3)").performScrollTo().assertIsDisplayed()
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
        compose.onNodeWithTag("search_section_Commands").assertDoesNotExist()
        compose.onNodeWithTag("search_section_Artifacts").assertIsDisplayed()
        compose.onNodeWithTag("search_result_Space_s1").performScrollTo().performClick()
        assertEquals(listOf("s1"), opened.map { it.id })
        compose.onNodeWithTag("search_field").performTextInput("zzz")
        compose.onNodeWithTag("search_empty").assertIsDisplayed()
    }

    /** A document is in Artifacts, Files and Docs; the All tab still shows it once. */
    @Test
    fun theAllTabShowsACanvasOnce() {
        val doc = SearchResult(
            "d1", SearchKind.Space, "Notes",
            scopes = setOf(SearchScope.Artifacts, SearchScope.Files, SearchScope.Docs),
        )
        compose.setContent { DuaGenAITheme(darkTheme = false) { SearchScreen(results = listOf(doc)) } }
        compose.onNodeWithTag("search_field").performTextInput("not")
        compose.onNodeWithTag("search_section_Artifacts").assertIsDisplayed()
        compose.onNodeWithTag("search_section_Files").assertDoesNotExist()
        compose.onNodeWithTag("search_section_Docs").assertDoesNotExist()
    }

    @Test
    fun matchesChecksScopeAndText() {
        val chat = results[0]
        assertTrue(chat.matches("", SearchScope.All))
        assertTrue(chat.matches("ROADMAP", SearchScope.Chats))
        assertFalse(chat.matches("roadmap", SearchScope.Agents))
        assertFalse(chat.matches("brief", SearchScope.All))
    }

    @Test
    fun viewAllOpensThatKindsTab() {
        screen()
        compose.onNodeWithTag("search_field").performTextInput("r")
        compose.onNodeWithTag("search_section_Agents").assertIsDisplayed()
        compose.onNode(hasText("View all") and hasAnyAncestor(hasTestTag("search_section_Agents")))
            .performScrollTo().performClick()
        compose.onNodeWithTag("search_section_Agents").assertDoesNotExist()
        compose.onNodeWithText("Research helper").assertIsDisplayed()
        compose.onNodeWithText("Roadmap planning").assertDoesNotExist()
    }

    @Test
    fun artifactScopesFollowFileAndKind() {
        fun item(type: String, kind: String = "", filePath: String? = null) =
            ArtifactItem(id = "x", title = "t", type = type, timestamp = "", sizeBytes = 0, kind = kind, filePath = filePath)
        assertEquals(setOf(SearchScope.Artifacts), item("Webpage", kind = "website").searchScopes())
        assertEquals(
            setOf(SearchScope.Artifacts, SearchScope.Files, SearchScope.Docs),
            item("Document", kind = "document", filePath = "u/a.md").searchScopes(),
        )
        assertEquals(setOf(SearchScope.Artifacts, SearchScope.Media), item("Image", kind = "image").searchScopes())
        assertEquals(setOf(SearchScope.Artifacts, SearchScope.Links), item("Link").searchScopes())
        val doc = SearchResult("d1", SearchKind.Space, "Notes", scopes = setOf(SearchScope.Artifacts, SearchScope.Docs))
        assertTrue(doc.matches("notes", SearchScope.Docs))
        assertFalse(doc.matches("notes", SearchScope.Media))
    }

    @Test
    fun highlightMarksEveryCaseInsensitiveMatch() {
        val mark = SpanStyle(background = Color.Green)
        val text = highlightMatches("MCP setup for mcp", "mcp", mark)
        assertEquals("MCP setup for mcp", text.text)
        assertEquals(listOf(0 to 3, 14 to 17), text.spanStyles.map { it.start to it.end })
        assertTrue(highlightMatches("abc", " ", mark).spanStyles.isEmpty())
    }
}
