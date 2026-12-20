package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.SavedMessage
import androidx.activity.ComponentActivity
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasTestTag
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

/** Dua-Duet `AssistantChatCard` action row: Copy, feedback, Regenerate and More pills. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class ChatActionPillsDuetTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun theLatestReplyHasCopyFeedbackRegenerateAndMorePills() {
        val regenerated = mutableListOf<String>()
        val rated = mutableListOf<String>()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ChatScreen(
                    uiState = ChatUiState(
                        chatId = "dua-actions",
                        chatTitle = "Dua AI",
                        messages = listOf(
                            SavedMessage(SavedMessage.USER, "Plan my trip", "10:00"),
                            SavedMessage(SavedMessage.AGENT, "Here is the plan.", "10:00", serverId = "m-1"),
                        ),
                        isOfficialAgent = true,
                    ),
                    draftState = TextFieldState(),
                    snackbarHostState = SnackbarHostState(),
                    onRegenerateMessage = { regenerated += it.text },
                    onRateFeedback = { _, rating -> rated += rating },
                )
            }
        }
        compose.waitForIdle()
        listOf("chat_feedback_copy", "chat_feedback_up", "chat_feedback_down", "chat_feedback_regenerate", "chat_message_more").forEach { tag ->
            assertEquals(tag, 1, compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().size)
        }

        compose.onNodeWithTag("chat_feedback_copy").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithText("Copied", useUnmergedTree = true).assertExists()

        compose.onNodeWithTag("chat_feedback_up").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithTag("chat_feedback_regenerate").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(listOf("up"), rated)
        assertEquals(listOf("Here is the plan."), regenerated)
    }
}
