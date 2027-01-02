package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.core.data.A2uiSurfaceItem
import ai.duagenai.design.core.data.A2uiSurfaceModel
import ai.duagenai.design.core.data.PendingAgentApproval
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.SavedMessage
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Verifies semantic haptics on Chat HITL cards, delete confirmation, floating stop, and A2UI controls. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class ChatHitlHapticsTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private class RecordingHapticFeedback : HapticFeedback {
        val events = mutableListOf<HapticFeedbackType>()

        override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
            events += hapticFeedbackType
        }
    }

    @Test
    fun agentApprovalCardTriggersConfirmAndRejectHaptics() {
        val haptics = RecordingHapticFeedback()
        var approved = 0
        var rejected = 0
        compose.setContent {
            CompositionLocalProvider(LocalHapticFeedback provides haptics) {
                DuaGenAITheme(darkTheme = false) {
                    AgentApprovalCard(
                        approval =
                            PendingAgentApproval(
                                id = "apr-1",
                                tool = "send_email",
                                title = "Send summary email",
                            ),
                        onApprove = { approved += 1 },
                        onReject = { rejected += 1 },
                    )
                }
            }
        }
        compose.onNodeWithTag("chat_approval_approve_apr-1").performClick()
        compose.onNodeWithTag("chat_approval_reject_apr-1").performClick()
        assertEquals(1, approved)
        assertEquals(1, rejected)
        assertEquals(
            listOf(HapticFeedbackType.Confirm, HapticFeedbackType.Reject),
            haptics.events,
        )
    }

    @Test
    fun planCardTriggersConfirmOnStartAndRejectOnCancelAndStop() {
        val haptics = RecordingHapticFeedback()
        var starts = 0
        var cancels = 0
        compose.setContent {
            CompositionLocalProvider(LocalHapticFeedback provides haptics) {
                DuaGenAITheme(darkTheme = false) {
                    Column {
                        PlanCard(
                            card = PlanCardUi("k1", "t1", "Trip", listOf("Step 1"), PlanCardPhase.Ready),
                            onStart = { starts += 1 },
                            onCancel = { cancels += 1 },
                        )
                        PlanCard(
                            card = PlanCardUi("k2", "t2", "Trip", listOf("Step 1"), PlanCardPhase.Running),
                            onStart = {},
                            onCancel = { cancels += 1 },
                        )
                    }
                }
            }
        }
        compose.onNodeWithTag("plan_card_start").performClick()
        compose.onNodeWithTag("plan_card_cancel").performClick()
        compose.onNodeWithTag("plan_card_stop").performClick()
        assertEquals(1, starts)
        assertEquals(2, cancels)
        assertEquals(
            listOf(
                HapticFeedbackType.Confirm,
                HapticFeedbackType.Reject,
                HapticFeedbackType.Reject,
            ),
            haptics.events,
        )
    }

    @Test
    fun memoryFactCardTriggersConfirmOnSaveAndRejectOnDismiss() {
        val haptics = RecordingHapticFeedback()
        var saved = 0
        var dismissed = 0
        compose.setContent {
            CompositionLocalProvider(LocalHapticFeedback provides haptics) {
                DuaGenAITheme(darkTheme = false) {
                    MemoryFactCard(
                        fact = "Owner prefers morning reminders",
                        saving = false,
                        onSave = { saved += 1 },
                        onDismiss = { dismissed += 1 },
                    )
                }
            }
        }
        compose.onNodeWithText("Save").performClick()
        compose.onNodeWithText("Not now").performClick()
        assertEquals(1, saved)
        assertEquals(1, dismissed)
        assertEquals(
            listOf(HapticFeedbackType.Confirm, HapticFeedbackType.Reject),
            haptics.events,
        )
    }

    @Test
    fun deleteMessageConfirmTriggersRejectHaptic() {
        val haptics = RecordingHapticFeedback()
        val message =
            SavedMessage(
                who = SavedMessage.USER,
                text = "Delete this draft",
                time = "10:00",
                serverId = "msg-1",
            )
        var activeActionMessage by mutableStateOf<SavedMessage?>(message)
        var deleted = 0
        compose.setContent {
            CompositionLocalProvider(LocalHapticFeedback provides haptics) {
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
                        onDeleteMessage = { _, _ -> deleted += 1 },
                        onJumpToMessageIndex = {},
                        onForwardMessages = { _, _, _, _, _ -> },
                        onAttachMemory = {},
                        onDetachMemory = {},
                    )
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Delete").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("chat_delete_msg_confirm").performClick()
        compose.waitForIdle()
        assertEquals(1, deleted)
        assertEquals(listOf(HapticFeedbackType.Reject), haptics.events)
    }

    @Test
    fun floatingChatStopTriggersRejectHaptic() {
        val haptics = RecordingHapticFeedback()
        val stopped = mutableListOf<String>()
        compose.setContent {
            CompositionLocalProvider(LocalHapticFeedback provides haptics) {
                DuaGenAITheme(darkTheme = false) {
                    FloatingChats(
                        chats =
                            listOf(
                                FloatingChat(
                                    chatId = "chat-1",
                                    conversationId = null,
                                    title = "Weekly plan",
                                    status = FloatingChatStatus.Working,
                                    text = "Drafting...",
                                ),
                            ),
                        onOpen = {},
                        onStop = { stopped += it },
                        onDismiss = {},
                    )
                }
            }
        }
        compose.onNodeWithTag("floating_chat_stop").performClick()
        assertEquals(listOf("chat-1"), stopped)
        assertEquals(listOf(HapticFeedbackType.Reject), haptics.events)
    }

    @Test
    fun a2uiSurfaceCardTriggersToggleAndConfirmHaptics() {
        val haptics = RecordingHapticFeedback()
        var actionCount = 0
        val surface =
            A2uiSurfaceModel(
                surfaceId = "s1",
                title = "Trip",
                subtitle = null,
                items =
                    listOf(
                        A2uiSurfaceItem.Toggle("t1", "Notify me", null, false),
                        A2uiSurfaceItem.ChecklistItem("c1", "Book train", true),
                        A2uiSurfaceItem.ActionButton("b1", "Confirm", "confirm_trip", null),
                    ),
            )
        compose.setContent {
            CompositionLocalProvider(LocalHapticFeedback provides haptics) {
                DuaGenAITheme(darkTheme = false) {
                    A2uiSurfaceCard(surface = surface, onAction = { actionCount += 1 })
                }
            }
        }
        compose.onNodeWithTag("a2ui_toggle_t1").performClick()
        compose.onNodeWithTag("a2ui_toggle_t1").performClick()
        compose.onNodeWithTag("a2ui_check_c1").performClick()
        compose.onNodeWithTag("a2ui_action_b1").performClick()
        assertEquals(1, actionCount)
        assertEquals(
            listOf(
                HapticFeedbackType.ToggleOn,
                HapticFeedbackType.ToggleOff,
                HapticFeedbackType.ToggleOff,
                HapticFeedbackType.Confirm,
            ),
            haptics.events,
        )
    }
}
