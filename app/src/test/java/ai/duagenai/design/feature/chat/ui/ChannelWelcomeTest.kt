package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.core.data.ChatChannel
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.SavedMessage
import androidx.activity.ComponentActivity
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** An empty channel says hello, shows its purpose and offers one button that asks Dua for fitting tasks. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class ChannelWelcomeTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val sent = mutableListOf<String>()

    private fun show(
        channel: ChatChannel?,
        messages: List<SavedMessage> = emptyList(),
    ) {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ChatScreen(
                    uiState = ChatUiState(chatId = "dua-c1", chatTitle = "goa-trip", messages = messages),
                    draftState = TextFieldState(),
                    snackbarHostState = SnackbarHostState(),
                    ruleSuggestions = listOf(RuleSuggestion(RuleSuggestionKind.RetryTask, "Weekly report")),
                    welcomeChannel = channel,
                    onQuickReply = { sent += it },
                )
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun anEmptyChannelShowsItsPurposeAndTheButtonSendsIt() {
        show(ChatChannel(id = "c1", title = "goa-trip", subtitle = "Plan a family trip"))

        compose.onNodeWithText("Hello! This is goa-trip").assertIsDisplayed()
        compose.onNodeWithText("Plan a family trip").assertIsDisplayed()
        compose.onNodeWithTag("chat_starters").assertDoesNotExist()
        assertEquals(emptyList<String>(), sent)

        compose.onNodeWithTag("channel_welcome_suggest").assertHeightIsAtLeast(48.dp).performClick()
        compose.waitForIdle()
        assertEquals(
            listOf(
                "Suggest three tasks you can do for me in the channel \"goa-trip\". " +
                    "Its purpose: Plan a family trip. Then ask me which one to start.",
            ),
            sent,
        )
    }

    @Test
    fun aChannelWithNoPurposeLeavesThatPartOut() {
        show(ChatChannel(id = "c1", title = "goa-trip"))

        compose.onNodeWithTag("channel_welcome_purpose").assertDoesNotExist()
        compose.onNodeWithTag("channel_welcome_suggest").performClick()
        compose.waitForIdle()
        assertEquals(
            listOf(
                "Suggest three tasks you can do for me in the channel \"goa-trip\". Then ask me which one to start.",
            ),
            sent,
        )
    }

    @Test
    fun aChannelWithMessagesHasNoWelcome() {
        show(
            ChatChannel(id = "c1", title = "goa-trip"),
            messages = listOf(SavedMessage(SavedMessage.USER, "Hello", "10:00")),
        )
        compose.onNodeWithTag("channel_welcome").assertDoesNotExist()
    }

    @Test
    fun aChatThatIsNoChannelKeepsItsStarters() {
        show(channel = null)
        compose.onNodeWithTag("channel_welcome").assertDoesNotExist()
        compose.onNodeWithTag("chat_starters").assertExists()
    }
}
