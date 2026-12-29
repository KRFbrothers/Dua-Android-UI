package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.SavedMessage
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Deleting a chat message from MessageActionsSheet dismisses the sheet and requires DuaAlertDialog confirmation. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class ChatMessageDeleteDialogTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun deleteActionDismissesSheetAndConfirmsBeforeDeleting() {
        val message =
            SavedMessage(
                who = SavedMessage.USER,
                text = "Draft the Q3 roadmap summary",
                time = "10:00",
                serverId = "msg-1",
            )
        var activeActionMessage by mutableStateOf<SavedMessage?>(message)
        val deleted = mutableListOf<SavedMessage>()

        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ChatThreadSheetsHost(
                    uiState =
                        ChatUiState(
                            chatId = "c1",
                            chatTitle = "Dua AI",
                            messages = listOf(message),
                        ),
                    taskHistoryOpen = false,
                    onDismissTaskHistory = {},
                    actionMessage = activeActionMessage,
                    onDismissActionMessage = { activeActionMessage = null },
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
                    onDeleteMessage = { msg, _ -> deleted += msg },
                    onJumpToMessageIndex = {},
                    onForwardMessages = { _, _, _, _, _ -> },
                    onAttachMemory = {},
                    onDetachMemory = {},
                )
            }
        }
        compose.waitForIdle()

        // Tap Delete in MessageActionsSheet: sheet dismisses, confirmation dialog opens, delete not called yet.
        compose.onNodeWithText("Delete").performClick()
        compose.waitForIdle()
        assertNull(activeActionMessage)
        assertEquals(emptyList<SavedMessage>(), deleted)
        compose.onNodeWithText("Delete message?").assertExists()
        compose.onNodeWithText("\u201cDraft the Q3 roadmap summary\u201d will be deleted permanently.").assertExists()

        // Cancel leaves state unchanged.
        compose.onNodeWithTag("chat_delete_msg_cancel").performClick()
        compose.waitForIdle()
        assertEquals(emptyList<SavedMessage>(), deleted)
        compose.onNodeWithText("Delete message?").assertDoesNotExist()

        // Re-open action sheet, tap Delete, then Confirm.
        activeActionMessage = message
        compose.waitForIdle()
        compose.onNodeWithText("Delete").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("chat_delete_msg_confirm").performClick()
        compose.waitForIdle()
        assertEquals(listOf(message), deleted)
    }

    @Test
    fun blankMessageUsesFallbackDeleteBody() {
        val blankMessage =
            SavedMessage(
                who = SavedMessage.USER,
                text = "   ",
                time = "10:02",
                serverId = "msg-2",
            )
        var activeActionMessage by mutableStateOf<SavedMessage?>(blankMessage)

        compose.setContent {
            DuaGenAITheme(darkTheme = true) {
                ChatThreadSheetsHost(
                    uiState =
                        ChatUiState(
                            chatId = "c1",
                            chatTitle = "Dua AI",
                            messages = listOf(blankMessage),
                        ),
                    taskHistoryOpen = false,
                    onDismissTaskHistory = {},
                    actionMessage = activeActionMessage,
                    onDismissActionMessage = { activeActionMessage = null },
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
            }
        }
        compose.waitForIdle()

        compose.onNodeWithText("Delete").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Delete message?").assertExists()
        compose.onNodeWithText("This message will be deleted permanently.").assertExists()
    }
}
