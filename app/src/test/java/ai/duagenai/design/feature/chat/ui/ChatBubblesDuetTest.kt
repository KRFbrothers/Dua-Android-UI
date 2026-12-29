package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.AgentItem
import ai.duagenai.design.core.model.SavedMessage
import androidx.activity.ComponentActivity
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Dua-Duet `UserChatBubble` (capsule or card) and `AssistantChatCard` (muted card). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class ChatBubblesDuetTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun count(tag: String) =
        compose.onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().size

    @Test
    fun aShortLineIsACapsuleALongOneACardAndTheReplyAMutedCard() {
        val messages =
            listOf(
                SavedMessage(SavedMessage.USER, "Hi Dua", "9:00"),
                SavedMessage(SavedMessage.AGENT, "Hello, how can I help?", "9:00"),
                SavedMessage(SavedMessage.USER, "Plan my week:\nwork, gym and family dinner", "9:01"),
            )
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ChatScreen(
                    uiState = ChatUiState(chatId = "dua-test", chatTitle = "Dua AI", messages = messages),
                    draftState = TextFieldState(),
                    snackbarHostState = SnackbarHostState(),
                )
            }
        }
        compose.waitForIdle()
        assertEquals(1, count("chat_user_pill"))
        assertEquals(1, count("chat_user_card"))
        assertEquals(1, count("chat_agent_bubble"))
    }

    /** The server keeps only the agent's id, so a reopened chat takes the name from the owner's agents. */
    @Test
    fun aReloadedReplyShowsItsAgentsNameNotItsId() {
        val messages =
            listOf(
                SavedMessage(SavedMessage.USER, "Blog likho", "9:00"),
                SavedMessage(
                    SavedMessage.AGENT,
                    "Here is a draft",
                    "9:00",
                    agentId = "writer-1a2b",
                    agentName = "writer-1a2b",
                ),
            )
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ChatScreen(
                    uiState = ChatUiState(chatId = "dua-test", chatTitle = "Dua AI", messages = messages),
                    draftState = TextFieldState(),
                    snackbarHostState = SnackbarHostState(),
                    mentionAgents = listOf(AgentItem(id = "writer-1a2b", name = "Blog Writer")),
                )
            }
        }
        compose.waitForIdle()

        fun shown(text: String) = compose.onAllNodes(hasText(text), useUnmergedTree = true).fetchSemanticsNodes().size
        assertEquals(1, shown("Blog Writer"))
        assertEquals(0, shown("writer-1a2b"))
    }
}
