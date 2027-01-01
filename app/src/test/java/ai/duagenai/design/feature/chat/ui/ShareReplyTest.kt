package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.SavedMessage
import ai.duagenai.design.core.ui.replyAsPlainText
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** A reply leaves the app as it reads, without the markdown marks other apps would show. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class ShareReplyTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun showMenu(message: SavedMessage) =
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                MessageActionsHost(message)
            }
        }

    @androidx.compose.runtime.Composable
    private fun MessageActionsHost(message: SavedMessage) =
        ChatThreadSheetsHost(
            uiState = ChatUiState(chatId = "c1", chatTitle = "Dua AI", messages = listOf(message)),
            taskHistoryOpen = false,
            onDismissTaskHistory = {},
            actionMessage = message,
            onDismissActionMessage = {},
            pinnedSheetOpen = false,
            onDismissPinnedSheet = {},
            forwardMessagesPending = null,
            onDismissForwardMessages = {},
            attachMemoryOpen = false,
            onDismissAttachMemory = {},
            onStartNewTask = {},
            onOpenTasks = null,
            onCopyMessages = {},
            onTogglePinMessage = { _, _ -> },
            onRateFeedback = { _, _ -> },
            onSaveMessagesToSpace = { _, _, _ -> },
            onSaveMessageToMemory = {},
            onOpenForwardPicker = {},
            onSelectMessageIndex = {},
            onDeleteMessage = { _, _ -> },
            onJumpToMessageIndex = {},
            onForwardMessages = { _, _, _, _, _ -> },
            onAttachMemory = {},
            onDetachMemory = {},
        )

    @Test
    fun marksGoAndWordsStay() {
        assertEquals(
            "Morning\n\n• First: walk\n  • slowly\n1. Write\n\nDone",
            replyAsPlainText("## Morning\n* **First:** walk\n  * *slowly*\n1. Write\n\n---\n\nDone"),
        )
    }

    @Test
    fun codeLinksAndTablesKeepWhatMatters() {
        assertEquals("val a = b ** c", replyAsPlainText("```kotlin\nval a = b ** c\n```"))
        assertEquals("See Docs: https://a.b/c", replyAsPlainText("See [Docs](https://a.b/c)"))
        assertEquals("Day | Place\n1 | Goa", replyAsPlainText("| Day | Place |\n|---|---|\n| 1 | **Goa** |"))
    }

    @Test
    fun shareOpensThePhonesSheetWithTheCleanText() {
        showMenu(SavedMessage(SavedMessage.AGENT, "**Walk** first.", "10:00"))
        compose.onNodeWithText("Share").performClick()
        compose.waitForIdle()
        val chooser = shadowOf(compose.activity).nextStartedActivity
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        @Suppress("DEPRECATION")
        val send = chooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!
        assertEquals(Intent.ACTION_SEND, send.action)
        assertEquals("Walk first.", send.getStringExtra(Intent.EXTRA_TEXT))
    }

    @Test
    fun theUsersOwnMessageHasNoShare() {
        showMenu(SavedMessage(SavedMessage.USER, "Hello", "10:00"))
        compose.onNodeWithText("Copy").assertExists()
        compose.onNodeWithText("Share").assertDoesNotExist()
    }
}
