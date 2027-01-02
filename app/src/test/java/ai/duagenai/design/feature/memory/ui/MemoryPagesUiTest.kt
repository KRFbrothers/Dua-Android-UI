package ai.duagenai.design.feature.memory.ui

import ai.duagenai.design.core.common.DuaFeatures
import ai.duagenai.design.core.data.InMemoryMemoryDataSource
import ai.duagenai.design.core.data.MemoryDataSource
import ai.duagenai.design.core.data.MemoryRepository
import ai.duagenai.design.core.data.MemoryUiState
import ai.duagenai.design.core.data.NEXT_ACTIONS_MEMORY_ID
import ai.duagenai.design.core.data.PROFILE_MEMORY_ID
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.TeamilyPalette
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.model.MemoryItem
import ai.duagenai.design.core.model.MemoryReorganizeResult
import androidx.activity.ComponentActivity
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * The Memory tab: folding topics, the New mark, the graph, and a memory's page, which opens in the
 * same window as the list (not a dialog), so typing into it works under Robolectric.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class MemoryPagesUiTest {
    // These tests exercise parts hidden for now in the app (owner decision 14 Dec 2026),
    // so every hidden part is shown here; DuaFeaturesTest checks the app defaults.
    @Before
    fun showHiddenParts() = DuaFeatures.showAllForTests()

    @After
    fun resetHiddenParts() = DuaFeatures.resetForTests()

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun repository(): MemoryRepository {
        val now = System.currentTimeMillis()
        return MemoryRepository(
            seed =
                listOf(
                    MemoryItem(
                        "a1",
                        "Launch plan",
                        "Q3 launch",
                        "",
                        "Project",
                        topic = "Dua App",
                        createdAtMs = now - 60_000,
                        updatedAtMs = now - 60_000,
                    ),
                    MemoryItem("h1", "Sleep", "8 hours", "", "Preference", topic = "Health"),
                ),
            loadDelayMs = 0,
        )
    }

    private fun waitForText(text: String) {
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    /**
     * The three cards and the topic headers push the "Sleep" row down. Scroll the list until that row
     * is composed, the way a user scrolls down to it.
     */
    private fun scrollToSleep() {
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasScrollToNodeAction()).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasContentDescription("Memory: Sleep"))
    }

    private fun waitForTag(tag: String) {
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun waitForPageClosed() {
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasTestTag("memory_page")).fetchSemanticsNodes().isEmpty()
        }
    }

    /** Picks [tag] in the open page's 3-dot menu. */
    private fun pickInMenu(tag: String) {
        compose.onNodeWithTag("memory_page_menu").performClick()
        waitForTag(tag)
        compose.onNodeWithTag(tag).performClick()
        compose.waitForIdle()
    }

    private fun count(text: String) = compose.onAllNodes(hasText(text)).fetchSemanticsNodes().size

    @Test
    fun `a topic folds away and a new memory carries its mark`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) { MemoryScreen(repository = repository()) }
        }
        waitForText("Launch plan")
        assertEquals(1, count("• New"))
        // The header says how many memories its topic has.
        waitForText("Dua App · 1")
        val header = compose.onNodeWithContentDescription("Topic: Dua App")
        header.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Expanded"))
        header.performSemanticsAction(SemanticsActions.OnClick)
        compose.waitUntil(timeoutMillis = 5_000) { count("Launch plan") == 0 }
        header.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Collapsed"))
        // The other topic stays as it was.
        assertEquals(1, count("Sleep"))
        header.performSemanticsAction(SemanticsActions.OnClick)
        waitForText("Launch plan")
    }

    @Test
    fun `a tap opens the page, which saves the body and tags and returns to the list`() {
        val repo = repository()
        compose.setContent {
            DuaGenAITheme(darkTheme = true) { MemoryScreen(repository = repo) }
        }
        scrollToSleep()
        waitForText("Sleep")
        compose.onNodeWithContentDescription("Memory: Sleep").performClick()
        waitForTag("memory_page")

        // Nothing changed yet: Save stays off.
        compose.onNodeWithTag("memory_page_save").assertIsNotEnabled()
        // The tags are pills until one is tapped.
        compose.onNodeWithTag("memory_page_add_tag").performClick()
        compose.onNodeWithTag("memory_page_tags").performTextReplacement("bad,{tag}")
        compose.onNodeWithTag("memory_page_save").assertIsNotEnabled()
        compose.onNodeWithTag("memory_page_tags").performTextReplacement("sleep, routine")
        compose.onNodeWithTag("memory_page_body").performTextReplacement("Lights out by 11.")
        compose.onNodeWithTag("memory_page_save").assertIsEnabled()
        compose.onNodeWithTag("memory_page_save").performClick()

        waitForPageClosed()
        waitForText("Page saved")
        val stored = (repo.state.value as MemoryUiState.Loaded).memories.first { it.id == "h1" }
        assertEquals("Lights out by 11.", stored.body)
        assertEquals(listOf("sleep", "routine"), stored.tags)
        assertEquals("Health", stored.topic)
    }

    @Test
    fun `back prompts before discarding unsaved edits and navigates immediately when clean`() {
        val repo = repository()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) { MemoryScreen(repository = repo) }
        }
        waitForText("Launch plan")
        compose.onNodeWithContentDescription("Memory: Launch plan").performClick()
        waitForTag("memory_page")

        // Clean page: top bar Back closes immediately without a dialog.
        compose.onNodeWithContentDescription("Back to Memory").performClick()
        waitForPageClosed()
        compose.onNodeWithText("Discard unsaved changes?").assertDoesNotExist()

        // Reopen and edit body: top bar Back prompts; Keep editing stays with edits intact.
        compose.onNodeWithContentDescription("Memory: Launch plan").performClick()
        waitForTag("memory_page")
        compose.onNodeWithTag("memory_page_body").performTextReplacement("Unsaved draft")
        compose.onNodeWithContentDescription("Back to Memory").performClick()
        waitForText("Discard unsaved changes?")
        compose.onNodeWithTag("memory_discard_keep_editing").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Discard unsaved changes?").assertDoesNotExist()
        compose.onNodeWithTag("memory_page").assertExists()
        compose.onNodeWithText("Unsaved draft").assertExists()

        // System Back while dirty also prompts; Discard closes without saving.
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        waitForText("Discard unsaved changes?")
        compose.onNodeWithTag("memory_discard_confirm").performClick()
        waitForPageClosed()
        assertTrue(
            (repo.state.value as MemoryUiState.Loaded)
                .memories
                .first { it.id == "a1" }
                .body
                .isEmpty(),
        )
    }

    @Test
    fun `My Profile starts empty and Update writes it`() {
        val inner =
            InMemoryMemoryDataSource(
                seed =
                    listOf(
                        MemoryItem("a1", "Launch plan", "Q3 launch", "", "Project", topic = "Dua App"),
                        MemoryItem("h1", "Sleep", "8 hours", "", "Preference", topic = "Health"),
                    ),
                loadDelayMs = 0,
            )
        val source =
            object : MemoryDataSource by inner {
                override suspend fun reorganize(): MemoryReorganizeResult {
                    inner
                        .add(
                            MemoryItem(
                                PROFILE_MEMORY_ID,
                                "My profile",
                                "Builds the Dua app.",
                                "",
                                "profile",
                                body = "## Projects\n\n- Dua app",
                            ),
                        )
                    inner
                        .add(
                            MemoryItem(
                                NEXT_ACTIONS_MEMORY_ID,
                                "Next actions",
                                "1 suggestion",
                                "",
                                "next_actions",
                                body = "- Ship step 5",
                            ),
                        )
                    return MemoryReorganizeResult(merged = 1, topicsAssigned = 1)
                }
            }
        compose.setContent {
            DuaGenAITheme(darkTheme = false) { MemoryScreen(repository = MemoryRepository(dataSource = source)) }
        }
        waitForText("Launch plan")
        // Nothing is written yet, so the card opens an empty page that offers Update.
        assertEquals(1, count("Dua writes this after a few chats"))
        compose.onNodeWithText("My Profile").performClick()
        waitForTag("memory_page_empty")

        compose.onNodeWithTag("memory_reorganize").performClick()
        waitForText("Updated. Duplicates merged: 1, topics fixed: 1.")
        waitForText("• Dua app")
        compose.onNodeWithContentDescription("Back to Memory").performClick()
        waitForPageClosed()
        waitForText("Launch plan")
        // The card has its page now, and the page Dua wrote is never a row in the list.
        assertEquals(1, count("What Dua knows about you"))
        assertEquals(1, count("1 open"))
        assertEquals(0, compose.onAllNodes(hasContentDescription("Memory: My profile")).fetchSemanticsNodes().size)
    }

    @Test
    fun `history lists the earlier page and Restore puts it back`() {
        val repo = repository()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) { MemoryScreen(repository = repo) }
        }
        scrollToSleep()
        waitForText("Sleep")
        compose.onNodeWithContentDescription("Memory: Sleep").performClick()
        waitForTag("memory_page")

        // A page with no edits yet has an empty history.
        pickInMenu("memory_action_history")
        waitForText("No earlier versions yet. When you edit the page, the previous version will show up here.")
        compose.onNodeWithContentDescription("Back to page").performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasTestTag("memory_page_body")).fetchSemanticsNodes().isNotEmpty()
        }

        // Save one edit, then reopen the page: the empty first version is in the history.
        compose.onNodeWithTag("memory_page_body").performTextReplacement("Lights out by 11.")
        compose.onNodeWithTag("memory_page_save").performClick()
        waitForPageClosed()
        // The list is composed again after the page closes; wait for the row instead of assuming it is there.
        scrollToSleep()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasContentDescription("Memory: Sleep")).fetchSemanticsNodes().isNotEmpty()
        }
        // The "Page saved" snackbar sits over the lower rows; let it go first.
        compose.waitUntil(timeoutMillis = 10_000) { count("Page saved") == 0 }
        compose.onNodeWithContentDescription("Memory: Sleep").performClick()
        waitForTag("memory_page")
        pickInMenu("memory_action_history")
        waitForText("(empty page)")
        compose.onNodeWithTag("memory_history_restore_1").assertIsEnabled()
        compose.onNodeWithTag("memory_history_restore_1").performClick()

        waitForPageClosed()
        waitForText("Earlier version restored")
        val stored = (repo.state.value as MemoryUiState.Loaded).memories.first { it.id == "h1" }
        assertEquals("", stored.body)
        assertEquals("Health", stored.topic)
    }

    @Test
    fun `the graph draws every page and says when nothing is linked`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) { MemoryScreen(repository = repository()) }
        }
        waitForText("Launch plan")
        compose.onNodeWithContentDescription("Graph view").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("memory_graph").assertExists()
        compose.onNodeWithContentDescription("Memory graph. Pages: 2. Links: 0").assertExists()
        waitForText("Nothing is linked yet. Give two memories the same topic or tag to see a line.")
        // The graph has no filter of its own.
        compose.onNodeWithContentDescription("Filter memories").assertDoesNotExist()
    }

    @Test
    fun `graph nodes expose button semantics with connection counts and open pages via OnClick`() {
        val repo =
            MemoryRepository(
                seed =
                    listOf(
                        MemoryItem("a1", "Launch plan", "Q3 launch", "", "Project", topic = "Dua App"),
                        MemoryItem("a2", "Beta checklist", "Ship checklist", "", "Project", topic = "Dua App"),
                        MemoryItem("h1", "Sleep", "8 hours", "", "Preference", topic = "Health"),
                    ),
                loadDelayMs = 0,
            )
        compose.setContent {
            DuaGenAITheme(darkTheme = false) { MemoryScreen(repository = repo) }
        }
        waitForText("Launch plan")
        compose.onNodeWithContentDescription("Graph view").performClick()
        compose.waitForIdle()

        compose.onNodeWithTag("memory_graph_legend").assertIsDisplayed()
        compose
            .onNodeWithTag("memory_graph_node_a1")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assert(hasContentDescription("Launch plan, topic Dua App, 1 connection. Open memory page"))
        compose
            .onNodeWithTag("memory_graph_node_h1")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assert(hasContentDescription("Sleep, topic Health, 0 connections. Open memory page"))

        compose.onNodeWithTag("memory_graph_node_a1").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasTestTag("memory_page")).fetchSemanticsNodes().isNotEmpty()
        }
        waitForText("Launch plan")
    }

    @Test
    fun `a graph with many pages keeps a button for each and zooms`() {
        val denseSeed =
            (0 until 26).map { i ->
                MemoryItem(
                    id = "m$i",
                    title = "Memory page $i",
                    summary = "Summary $i",
                    timestamp = "Today",
                    category = "Note",
                    topic = if (i < 2) "Shared" else "Topic $i",
                )
            }
        val repo = MemoryRepository(seed = denseSeed, loadDelayMs = 0)
        compose.setContent {
            DuaGenAITheme(darkTheme = false) { MemoryScreen(repository = repo) }
        }
        waitForText("Memory page 0")
        compose.onNodeWithContentDescription("Graph view").performClick()
        compose.waitForIdle()

        compose.onNodeWithTag("memory_graph").assertExists()
        compose.onNodeWithContentDescription("Memory graph. Pages: 26. Links: 1").assertExists()
        compose
            .onNodeWithTag("memory_graph_node_m25")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assert(hasContentDescription("Memory page 25, topic Topic 25, 0 connections. Open memory page"))

        // Zoom in stops at its limit, and Reset makes it work again.
        repeat(6) {
            compose.onNodeWithTag("memory_graph_zoom_in").performSemanticsAction(SemanticsActions.OnClick)
            compose.waitForIdle()
        }
        compose.onNodeWithTag("memory_graph_zoom_in").assertIsNotEnabled()
        compose.onNodeWithTag("memory_graph_reset").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("memory_graph_zoom_in").assertIsEnabled()

        compose.onNodeWithTag("memory_graph_node_m0").performSemanticsAction(SemanticsActions.OnClick)
        waitForTag("memory_page")
        waitForText("Memory page 0")
    }

    @Test
    fun `graphTopicColors meet WCAG AA non-text contrast in light theme`() =
        assertGraphTopicColorsContrast(darkTheme = false)

    @Test
    fun `graphTopicColors meet WCAG AA non-text contrast in dark theme`() =
        assertGraphTopicColorsContrast(darkTheme = true)

    private fun assertGraphTopicColorsContrast(darkTheme: Boolean) {
        val nodes =
            listOf(
                MemoryItem("t1", "Alpha", "Summary", "", "Note", topic = "Work"),
                MemoryItem("t2", "Beta", "Summary", "", "Note", topic = "Health"),
                MemoryItem("t3", "Gamma", "Summary", "", "Note", topic = "Ideas"),
                MemoryItem("t4", "Delta", "Summary", "", "Note", topic = "Finance"),
            )
        var capturedLegend: List<Pair<String, Color>>? = null
        var capturedScheme: ColorScheme? = null
        var capturedPalette: TeamilyPalette? = null
        compose.setContent {
            DuaGenAITheme(darkTheme = darkTheme) {
                capturedScheme = MaterialTheme.colorScheme
                capturedPalette = teamilyPalette()
                capturedLegend = graphTopicColors(nodes).first
            }
        }
        compose.waitForIdle()
        val legend = requireNotNull(capturedLegend)
        val colorScheme = requireNotNull(capturedScheme)
        val palette = requireNotNull(capturedPalette)
        assertEquals("darkTheme=$darkTheme expects 4 topic colors", 4, legend.size)
        assertEquals(
            "darkTheme=$darkTheme topic colors stay distinct",
            4,
            legend.map { it.second }.distinct().size,
        )
        for ((topic, color) in legend) {
            val canvasContrast = contrastRatio(color, palette.memoryCanvas)
            assertTrue(
                "darkTheme=$darkTheme topic=$topic canvas contrast=$canvasContrast below 3.0:1",
                canvasContrast >= 3.0f,
            )
            val surfaceContrast = contrastRatio(color, colorScheme.surface)
            assertTrue(
                "darkTheme=$darkTheme topic=$topic surface contrast=$surfaceContrast below 3.0:1",
                surfaceContrast >= 3.0f,
            )
        }
    }

    private fun contrastRatio(
        first: Color,
        second: Color,
    ): Float {
        val (low, high) = listOf(first.luminance(), second.luminance()).sorted()
        return (high + 0.05f) / (low + 0.05f)
    }
}
