package ai.duagenai.design.screens

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.data.MemoryItem
import ai.duagenai.design.data.MemoryRepository
import ai.duagenai.design.data.MemoryUiState
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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

    private fun count(text: String) = compose.onAllNodes(hasText(text)).fetchSemanticsNodes().size

    @Test
    fun `a topic chip filters the list and a new memory carries its badge`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) { MemoryScreen(repository = repository()) }
        }
        waitForText("Launch plan")
        assertEquals(1, count("New"))
        compose.onNodeWithContentDescription("Topic: Health").performClick()
        compose.waitUntil(timeoutMillis = 5_000) { count("Launch plan") == 0 }
        assertEquals(1, count("Sleep"))
        compose.onNodeWithContentDescription("Topic: all").performClick()
        waitForText("Launch plan")
    }

    @Test
    fun `edit page saves the body and tags and returns to the list`() {
        val repo = repository()
        compose.setContent {
            DuaGenAITheme(darkTheme = true) { MemoryScreen(repository = repo) }
        }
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
}
