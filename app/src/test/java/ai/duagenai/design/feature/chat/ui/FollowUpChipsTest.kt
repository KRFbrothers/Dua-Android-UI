package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.SavedMessage
import androidx.activity.ComponentActivity
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** One-tap follow-ups under Dua's last reply, only when Dua sent no quick replies of its own. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class FollowUpChipsTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val sent = mutableListOf<String>()

    private fun chat(reply: String) =
        ChatUiState(
            chatId = "dua-follow-ups",
            chatTitle = "Trip planner",
            isOfficialAgent = true,
            messages =
                listOf(
                    SavedMessage(SavedMessage.USER, "Plan my morning", "10:00"),
                    SavedMessage(SavedMessage.AGENT, reply, "10:00"),
                ),
        )

    private fun show(state: ChatUiState) =
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ChatScreen(
                    uiState = state,
                    draftState = TextFieldState(),
                    snackbarHostState = SnackbarHostState(),
                    onQuickReply = { sent += it },
                )
            }
        }

    @Test
    fun aTapUnderALongReplySendsTheFollowUp() {
        show(chat("Walk, then write three tasks. ".repeat(12).trim()))
        compose.onNodeWithText("Make it shorter").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(listOf("Make it shorter, in the same language."), sent) }
    }

    @Test
    fun aShortReplyIsNotOfferedShorter() {
        show(chat("Walk first."))
        compose.onNodeWithText("Explain simply").assertIsDisplayed()
        compose.onNodeWithText("Make it shorter").assertDoesNotExist()
    }

    @Test
    fun duasOwnQuickRepliesTakeTheirPlace() {
        show(chat("Goa or Manali?").copy(replySuggestions = listOf("Goa", "Manali")))
        compose.onNodeWithTag("chat_quick_replies").assertExists()
        compose.onNodeWithTag("chat_follow_ups").assertDoesNotExist()
    }

    @Test
    fun theyWaitForAFinishedReplyFromDua() {
        val done = chat("Walk first.")
        assertTrue(done.offersFollowUps())
        assertFalse(done.copy(isStreaming = true).offersFollowUps())
        assertFalse(done.copy(errorMessage = "No connection").offersFollowUps())
        assertFalse(done.copy(isOfficialAgent = false).offersFollowUps())
        assertFalse(done.copy(messages = done.messages.dropLast(1)).offersFollowUps())
    }
}
