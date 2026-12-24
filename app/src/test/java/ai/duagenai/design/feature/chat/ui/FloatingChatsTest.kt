package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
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

/** The floating chat card: X only hides running work, Stop ends it, a tap opens the chat. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class FloatingChatsTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val opened = mutableListOf<String>()
    private val stopped = mutableListOf<String>()
    private val dismissed = mutableListOf<String>()
    private var chats by mutableStateOf(emptyList<FloatingChat>())

    private fun chat(id: String, status: FloatingChatStatus) =
        FloatingChat(chatId = id, conversationId = null, title = "Title $id", status = status, text = "**Hello**")

    private fun show(vararg shown: FloatingChat) {
        chats = shown.toList()
        compose.setContent {
            DuaGenAITheme {
                FloatingChats(
                    chats = chats,
                    onOpen = { opened += it.chatId },
                    onStop = { stopped += it },
                    onDismiss = { dismissed += it }
                )
            }
        }
    }

    @Test
    fun `hiding a running chat leaves a tab that brings the card back`() {
        show(chat("a", FloatingChatStatus.Working))
        compose.onNodeWithContentDescription("Hide card, the work goes on").performClick()
        compose.onNodeWithTag("floating_chat_card").assertDoesNotExist()
        assertEquals(emptyList<String>(), stopped + dismissed)

        compose.onNodeWithContentDescription("Show floating chats: 1, Working")
            .assertWidthIsAtLeast(48.dp)
            .performClick()
        compose.onNodeWithTag("floating_chat_card").assertIsDisplayed()
    }

    @Test
    fun `the card opens the chat and Stop ends its work`() {
        show(chat("a", FloatingChatStatus.NeedsYou))
        compose.onNodeWithTag("floating_chat_card").performClick()
        assertEquals(listOf("a"), opened)
        compose.onNodeWithTag("floating_chat_stop", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Stop").assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(listOf("a"), stopped)
        assertEquals(listOf("a"), opened)
    }

    @Test
    fun `a finished chat has no Stop and X closes its card`() {
        show(chat("a", FloatingChatStatus.Ready))
        compose.onNodeWithText("Stop").assertDoesNotExist()
        compose.onNodeWithContentDescription("Close card").performClick()
        assertEquals(listOf("a"), dismissed)
    }

    @Test
    fun `with two chats the title pill shows the next one`() {
        show(chat("a", FloatingChatStatus.NeedsYou), chat("b", FloatingChatStatus.Working))
        compose.onNodeWithContentDescription("Chat 1 of 2, show the next one").performClick()
        compose.onNodeWithTag("floating_chat_card").performClick()
        assertEquals(listOf("b"), opened)

        compose.runOnIdle { chats = emptyList() }
        compose.onNodeWithTag("floating_chat_card").assertDoesNotExist()
    }
}
