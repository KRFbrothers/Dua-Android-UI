package ai.duagenai.design.feature.memory.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.MemoryItem
import androidx.activity.ComponentActivity
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Dua-Duet `MemoryDetailHeader`, `UpdatedTimestampSubbar` and the muted summary card. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class MemoryDetailHeaderTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var backs = 0

    private fun page(memory: MemoryItem) {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                MemoryPageScreen(
                    memory = memory,
                    saving = false,
                    snackbarHostState = SnackbarHostState(),
                    onBack = { backs++ },
                    onSave = {},
                )
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun theHeaderHasBackTheTitleAndTheUpdatedStrip() {
        page(MemoryItem(id = "m1", title = "Sleep", summary = "Asleep by eleven", timestamp = "", category = "note"))
        compose.onNodeWithTag("memory_page_title", useUnmergedTree = true).assertTextEquals("Sleep")
        compose.onNodeWithText("Updated recently", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("memory_page_summary").assertExists()
        compose.onNodeWithTag("memory_back_button").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(1, backs)
    }

    @Test
    fun aPageWithATimeSaysWhenItWasUpdated() {
        val now = System.currentTimeMillis()
        page(
            MemoryItem(
                id = "m2",
                title = "Trip",
                summary = "",
                timestamp = "",
                category = "note",
                updatedAtMs = now - 5 * 60_000L,
            ),
        )
        compose.onNodeWithTag("memory_page_summary").assertDoesNotExist()
        compose.onNodeWithText("Updated 5 min", substring = true, useUnmergedTree = true).assertExists()
    }
}
