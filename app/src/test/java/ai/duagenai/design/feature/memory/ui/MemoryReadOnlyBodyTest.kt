package ai.duagenai.design.feature.memory.ui

import ai.duagenai.design.core.data.NEXT_ACTIONS_MEMORY_ID
import ai.duagenai.design.core.data.PROFILE_MEMORY_ID
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.MemoryItem
import androidx.activity.ComponentActivity
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The pages Dua writes are read, not edited: each part is a heading with its points. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class MemoryReadOnlyBodyTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun page(memory: MemoryItem) {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                MemoryPageScreen(
                    memory = memory,
                    saving = false,
                    snackbarHostState = SnackbarHostState(),
                    onBack = {},
                    onSave = {},
                )
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun sectionsSplitAtHeadingsAndBulletsReadAsDots() {
        val sections = memoryPageSections("Owner of Dua.\n\n## Projects\n\n- Dua app\n* Website\n\n## Empty\n")
        assertEquals(
            listOf(
                MemoryPageSection(null, "Owner of Dua."),
                MemoryPageSection("Projects", "• Dua app\n• Website"),
                MemoryPageSection("Empty", ""),
            ),
            sections,
        )
        assertEquals(emptyList<MemoryPageSection>(), memoryPageSections("  \n"))
    }

    @Test
    fun theProfilePageShowsTitledBlocksAndNoEditor() {
        page(
            MemoryItem(
                PROFILE_MEMORY_ID,
                "My profile",
                "Builds the Dua app.",
                "",
                "profile",
                body = "## Projects\n\n- Dua app",
            ),
        )
        compose.onNodeWithTag("memory_page_readonly").assertExists()
        compose.onNodeWithText("Projects").assertExists()
        compose.onNodeWithText("• Dua app").assertExists()
        compose.onNodeWithTag("memory_page_body").assertDoesNotExist()
        compose.onNodeWithTag("memory_page_save").assertDoesNotExist()
    }

    @Test
    fun aBlankNextActionsPageShowsTheEmptyCard() {
        page(MemoryItem(NEXT_ACTIONS_MEMORY_ID, "Next actions", "", "", "next_actions"))
        compose.onNodeWithTag("memory_page_empty").assertExists()
        compose.onNodeWithText("This page is empty").assertExists()
    }

    @Test
    fun anOrdinaryMemoryKeepsTheEditor() {
        page(MemoryItem("m1", "Sleep", "", "", "note", body = "Lights out by 11."))
        compose.onNodeWithTag("memory_page_body").assertExists()
        compose.onNodeWithTag("memory_page_readonly").assertDoesNotExist()
    }
}
