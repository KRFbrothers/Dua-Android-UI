package ai.duagenai.design.feature.memory.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.common.DuaFeatures
import ai.duagenai.design.core.data.InMemoryMemoryDataSource
import ai.duagenai.design.core.data.MemoryDataSource
import ai.duagenai.design.core.model.MemoryItem
import ai.duagenai.design.core.model.MemoryReorganizeResult
import ai.duagenai.design.core.data.NEXT_ACTIONS_MEMORY_ID
import ai.duagenai.design.core.data.PROFILE_MEMORY_ID
import ai.duagenai.design.core.data.MemoryRepository
import ai.duagenai.design.core.data.MemoryUiState
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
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
 * Memory pages on the Memory tab: topic chips, the New badge, and the page editor, which opens in
 * the same window as the list (not a dialog), so typing into it works under Robolectric.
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
            seed = listOf(
                MemoryItem("a1", "Launch plan", "Q3 launch", "", "Project", topic = "Dua App", createdAtMs = now - 60_000, updatedAtMs = now - 60_000),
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
     * The collapsing Space header is taller at rest, so the Health group with the "Sleep" row
     * starts just below the fold of the 891dp test window. Scroll the list until that row is
     * composed, the way a user scrolls down to it.
     */
    private fun scrollToSleep() {
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasScrollToNodeAction()).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasContentDescription("Memory: Sleep"))
    }

    private fun count(text: String) = compose.onAllNodes(hasText(text)).fetchSemanticsNodes().size

    @Test
    fun `a topic chip filters the list and a new memory carries its badge`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) { MemoryScreen(repository = repository()) }
        }
        waitForText("Launch plan")
        assertEquals(1, count("New"))
        // The topic chips live in the Space filter sheet (approved Space Memory board).
        // The sheet is a second window, so its chips are clicked through their semantics action.
        compose.onNodeWithContentDescription("Filter memories").performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasContentDescription("Topic: Health")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription("Topic: Health").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitUntil(timeoutMillis = 5_000) { count("Launch plan") == 0 }
        assertEquals(1, count("Sleep"))
        compose.onNodeWithContentDescription("Topic: all").performSemanticsAction(SemanticsActions.OnClick)
        waitForText("Launch plan")
    }

    @Test
    fun `edit page saves the body and tags and returns to the list`() {
        val repo = repository()
        compose.setContent {
            DuaGenAITheme(darkTheme = true) { MemoryScreen(repository = repo) }
        }
        scrollToSleep()
        waitForText("Sleep")
        compose.onNodeWithContentDescription("Memory: Sleep").performTouchInput { longClick() }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Edit page Sleep").performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasTestTag("memory_page")).fetchSemanticsNodes().isNotEmpty()
        }

        // Nothing changed yet: Save stays off.
        compose.onNodeWithTag("memory_page_save").assertIsNotEnabled()
        compose.onNodeWithTag("memory_page_tags").performTextReplacement("bad,{tag}")
        compose.onNodeWithTag("memory_page_save").assertIsNotEnabled()
        compose.onNodeWithTag("memory_page_tags").performTextReplacement("sleep, routine")
        compose.onNodeWithTag("memory_page_body").performTextReplacement("Lights out by 11.")
        compose.onNodeWithTag("memory_page_save").assertIsEnabled()
        compose.onNodeWithTag("memory_page_save").performClick()

        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasTestTag("memory_page")).fetchSemanticsNodes().isEmpty()
        }
        waitForText("Page saved")
        val stored = (repo.state.value as MemoryUiState.Loaded).memories.first { it.id == "h1" }
        assertEquals("Lights out by 11.", stored.body)
        assertEquals(listOf("sleep", "routine"), stored.tags)
        assertEquals("Health", stored.topic)
    }

    @Test
    fun `back closes the page without saving`() {
        val repo = repository()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) { MemoryScreen(repository = repo) }
        }
        waitForText("Launch plan")
        compose.onNodeWithContentDescription("Memory: Launch plan").performTouchInput { longClick() }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Edit page Launch plan").performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasTestTag("memory_page")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("memory_page_body").performTextReplacement("Unsaved draft")
        compose.onNodeWithContentDescription("Back to Memory").performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasTestTag("memory_page")).fetchSemanticsNodes().isEmpty()
        }
        assertTrue((repo.state.value as MemoryUiState.Loaded).memories.first { it.id == "a1" }.body.isEmpty())
    }

    @Test
    fun `the overview counts pages, Reorganize writes the profile and a tap opens it`() {
        val inner = InMemoryMemoryDataSource(
            seed = listOf(
                MemoryItem("a1", "Launch plan", "Q3 launch", "", "Project", topic = "Dua App"),
                MemoryItem("h1", "Sleep", "8 hours", "", "Preference", topic = "Health"),
            ),
            loadDelayMs = 0,
        )
        val source = object : MemoryDataSource by inner {
            override suspend fun reorganize(): MemoryReorganizeResult {
                inner.add(MemoryItem(PROFILE_MEMORY_ID, "My profile", "Builds the Dua app.", "", "profile", body = "## Projects\n\n- Dua app"))
                inner.add(MemoryItem(NEXT_ACTIONS_MEMORY_ID, "Next actions", "1 suggestion", "", "next_actions", body = "- Ship step 5"))
                return MemoryReorganizeResult(merged = 1, topicsAssigned = 1)
            }
        }
        compose.setContent {
            DuaGenAITheme(darkTheme = false) { MemoryScreen(repository = MemoryRepository(dataSource = source)) }
        }
        waitForText("Launch plan")
        // Counts, Reorganize and the generated pages sit in the Overview view.
        compose.onNodeWithContentDescription("Overview").performClick()
        waitForText("Pages: 2 · Topics: 2")
        assertEquals(1, count("Reorganize dabao: aapki global memories se profile aur next actions banenge. Group ki baatein isme nahi aati."))

        compose.onNodeWithTag("memory_reorganize").performClick()
        waitForText("Memory reorganized. Duplicates merged: 1, topics fixed: 1.")
        waitForText("Builds the Dua app.")
        // The generated pages sit in the overview only, never as list cards.
        assertEquals(0, compose.onAllNodes(hasContentDescription("Memory: My profile")).fetchSemanticsNodes().size)
        assertEquals(1, count("Pages: 2 · Topics: 2"))

        compose.onNodeWithContentDescription("Open My profile").performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasTestTag("memory_page")).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun `history lists the earlier page and Restore puts it back`() {
        val repo = repository()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) { MemoryScreen(repository = repo) }
        }
        scrollToSleep()
        waitForText("Sleep")
        compose.onNodeWithContentDescription("Memory: Sleep").performTouchInput { longClick() }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Edit page Sleep").performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasTestTag("memory_page")).fetchSemanticsNodes().isNotEmpty()
        }

        // A page with no edits yet has an empty history.
        compose.onNodeWithTag("memory_page_history").performClick()
        waitForText("Abhi koi purana version nahi hai. Page edit karne par pichla version yahan dikhega.")
        compose.onNodeWithContentDescription("Back to page").performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasTestTag("memory_page_body")).fetchSemanticsNodes().isNotEmpty()
        }

        // Save one edit, then reopen the page: the empty first version is in the history.
        compose.onNodeWithTag("memory_page_body").performTextReplacement("Lights out by 11.")
        compose.onNodeWithTag("memory_page_save").performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasTestTag("memory_page")).fetchSemanticsNodes().isEmpty()
        }
        // The list is composed again after the page closes; wait for the row instead of assuming it is there.
        scrollToSleep()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasContentDescription("Memory: Sleep")).fetchSemanticsNodes().isNotEmpty()
        }
        // The "Page saved" snackbar sits over the lower rows (the graph pushed Sleep down); let it go first.
        compose.waitUntil(timeoutMillis = 10_000) { count("Page saved") == 0 }
        compose.onNodeWithContentDescription("Memory: Sleep").performTouchInput { longClick() }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Edit page Sleep").performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasTestTag("memory_page")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("memory_page_history").performClick()
        waitForText("(khaali page)")
        compose.onNodeWithTag("memory_history_restore_1").assertIsEnabled()
        compose.onNodeWithTag("memory_history_restore_1").performClick()

        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasTestTag("memory_page")).fetchSemanticsNodes().isEmpty()
        }
        waitForText("Purana version wapas aa gaya")
        val stored = (repo.state.value as MemoryUiState.Loaded).memories.first { it.id == "h1" }
        assertEquals("", stored.body)
        assertEquals("Health", stored.topic)
    }

    @Test
    fun `the overview draws the graph once there are two pages`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) { MemoryScreen(repository = repository()) }
        }
        waitForText("Launch plan")
        compose.onNodeWithContentDescription("Overview").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("memory_graph").assertExists()
        compose.onNodeWithContentDescription("Memory graph. Pages: 2. Links: 0").assertExists()
    }
}
