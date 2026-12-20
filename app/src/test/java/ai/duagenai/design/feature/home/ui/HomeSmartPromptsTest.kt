package ai.duagenai.design.feature.home.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.model.DuaTaskState
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Dua home's smart prompt chips (Dua-Duet `HomeScreen` and `buildHomeSmartPrompts`). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class HomeSmartPromptsTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val fallbacks = listOf("Plan today's top 3 priorities", "Turn recent notes into tasks", "Review pinned Memory Space")

    private fun build(task: String?, memory: String?) = buildHomeSmartPrompts(
        taskTitle = task,
        memoryTitle = memory,
        nextSteps = { "Next steps: \"$it\"" },
        apply = { "Apply \"$it\"" },
        fallbacks = fallbacks,
    )

    @Test
    fun aTaskAndAMemoryComeFirstThenOneFallback() {
        assertEquals(
            listOf("Next steps: \"Draft reply\"", "Apply \"Morning routine\"", "Plan today's top 3 priorities"),
            build("Draft reply", "Morning routine"),
        )
    }

    @Test
    fun withNothingOpenTheThreeFallbacksShow() {
        assertEquals(fallbacks, build(null, null))
        assertEquals(fallbacks, build("  ", ""))
    }

    @Test
    fun aLongTitleIsCutAtAWord() {
        assertEquals("Summarize the…", truncateCleanWords("Summarize the weekly sales report", 20))
        assertEquals("Short title", truncateCleanWords("  Short title ", 20))
    }

    @Test
    fun tappingAChipSendsItsPromptToANewDuaThread() {
        val sent = mutableListOf<String>()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(
                    mode = HomeMode.Dua,
                    pulseTasks = listOf(DuaTask(id = "q", title = "Draft reply", state = DuaTaskState.Queued, createdAtMs = 1)),
                    smartPromptMemoryTitle = "Morning routine",
                    onSendDuaMessage = { sent += it },
                )
            }
        }
        compose.onNodeWithText("Apply \"Morning routine\"").assertExists()
        compose.onNodeWithText("Plan today's top 3 priorities").assertExists()
        compose.onNodeWithTag("home_smart_prompt_0").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(listOf("Next steps: \"Draft reply\""), sent)
    }

    @Test
    fun signedOutHomeShowsTheFallbackChips() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(mode = HomeMode.Dua)
            }
        }
        compose.onNodeWithTag("home_smart_prompts").assertExists()
        fallbacks.forEach { compose.onNodeWithText(it).assertExists() }
    }
}
