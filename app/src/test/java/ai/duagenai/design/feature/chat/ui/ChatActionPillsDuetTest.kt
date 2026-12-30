package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.AnsweredBy
import ai.duagenai.design.core.model.SavedMessage
import androidx.activity.ComponentActivity
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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

    /** An older message, or one still being written, opens its menu this way. */
    private fun pressAndHold(text: String) {
        compose.onNodeWithText(text).performSemanticsAction(SemanticsActions.OnLongClick)
    }

    @Test
    fun theLatestReplyHasCopyFeedbackRegenerateAndMorePills() {
        val regenerated = mutableListOf<String>()
        val rated = mutableListOf<String>()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ChatScreen(
                    uiState =
                        ChatUiState(
                            chatId = "dua-actions",
                            chatTitle = "Dua AI",
                            messages =
                                listOf(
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
        listOf(
            "chat_feedback_copy",
            "chat_feedback_up",
            "chat_feedback_down",
            "chat_feedback_regenerate",
            "chat_message_more",
        ).forEach { tag ->
            assertEquals(tag, 1, compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().size)
        }

        compose.onNodeWithTag("chat_feedback_copy").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithTag("chat_feedback_copy").assertContentDescriptionEquals("Copied")

        compose.onNodeWithTag("chat_feedback_up").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithTag("chat_feedback_regenerate").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(listOf("up"), rated)
        assertEquals(listOf("Here is the plan."), regenerated)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w360dp-h800dp")
    fun aPinnedReplyKeepsAllFiveActionsOnOneLineOnANarrowPhone() {
        showUnnamedChat()
        val tops =
            listOf(
                "chat_feedback_copy",
                "chat_feedback_up",
                "chat_feedback_down",
                "chat_feedback_regenerate",
                "chat_message_more",
            ).map {
                compose
                    .onNodeWithTag(it)
                    .fetchSemanticsNode()
                    .boundsInRoot.top
            }
        assertEquals(tops.toString(), 1, tops.toSet().size)
    }

    @Test
    fun anOlderReplyHasNoActionsAndIsRatedFromItsMenu() {
        val rated = mutableListOf<String>()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ChatScreen(
                    uiState =
                        ChatUiState(
                            chatId = "dua-actions",
                            chatTitle = "Dua AI",
                            messages =
                                listOf(
                                    SavedMessage(SavedMessage.AGENT, "Older reply", "10:00", serverId = "m-1"),
                                    SavedMessage(SavedMessage.USER, "And now?", "10:01"),
                                    SavedMessage(SavedMessage.AGENT, "Newest reply", "10:01", serverId = "m-2"),
                                ),
                            isOfficialAgent = true,
                        ),
                    draftState = TextFieldState(),
                    snackbarHostState = SnackbarHostState(),
                    onRateFeedback = { msg, rating -> rated += "${msg.serverId}:$rating" },
                )
            }
        }
        compose.waitForIdle()
        listOf(
            "chat_feedback_copy",
            "chat_feedback_up",
            "chat_feedback_down",
            "chat_feedback_regenerate",
        ).forEach { tag ->
            assertEquals(tag, 1, compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().size)
        }
        assertEquals(1, compose.onAllNodes(hasTestTag("chat_message_more")).fetchSemanticsNodes().size)

        pressAndHold("Older reply")
        compose.waitForIdle()
        compose.onNodeWithText("Not helpful").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(listOf("m-1:down"), rated)
    }

    @Test
    fun anOlderRepliesMenuShowsItsPlainText() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ChatScreen(
                    uiState =
                        ChatUiState(
                            chatId = "dua-actions",
                            chatTitle = "Dua AI",
                            messages =
                                listOf(
                                    SavedMessage(
                                        SavedMessage.AGENT,
                                        "**TL;DR:** use `GROUP BY`",
                                        "10:00",
                                        serverId = "m-1",
                                    ),
                                    SavedMessage(SavedMessage.USER, "And now?", "10:01"),
                                ),
                            isOfficialAgent = true,
                        ),
                    draftState = TextFieldState(),
                    snackbarHostState = SnackbarHostState(),
                )
            }
        }
        compose.waitForIdle()
        assertEquals(0, compose.onAllNodes(hasTestTag("chat_message_more")).fetchSemanticsNodes().size)
        pressAndHold("TL;DR: use GROUP BY")
        compose.waitForIdle()
        assertEquals(0, compose.onAllNodesWithText("**", substring = true).fetchSemanticsNodes().size)
        assertTrue(compose.onAllNodesWithText("TL;DR: use GROUP BY").fetchSemanticsNodes().isNotEmpty())
    }

    @Test
    fun anUnnamedChatIsTitledDuaWithItsCheck() {
        showUnnamedChat()
        assertEquals(1, compose.onAllNodesWithText("Dua", useUnmergedTree = true).fetchSemanticsNodes().size)
        compose.onNodeWithContentDescription("Verified", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun aChatSavedUnderDuasOldNameIsTitledDua() {
        showUnnamedChat(title = "Dua Gen AI")
        assertEquals(1, compose.onAllNodesWithText("Dua", useUnmergedTree = true).fetchSemanticsNodes().size)
        assertEquals(0, compose.onAllNodesWithText("Dua Gen AI", useUnmergedTree = true).fetchSemanticsNodes().size)
    }

    @Test
    fun officialReplyMoreSheetOffersSaveToMemoryAndCreateTaskWithTheReplyAsWritten() {
        val savedMemories = mutableListOf<String>()
        val createdTasks = mutableListOf<String>()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ChatScreen(
                    uiState =
                        ChatUiState(
                            chatId = "dua-actions",
                            chatTitle = "Dua AI",
                            messages =
                                listOf(
                                    SavedMessage(
                                        SavedMessage.AGENT,
                                        "**Book flights** before Friday",
                                        "10:00",
                                        serverId = "m-1",
                                    ),
                                ),
                            isOfficialAgent = true,
                        ),
                    draftState = TextFieldState(),
                    snackbarHostState = SnackbarHostState(),
                    onSaveMessageToMemory = { savedMemories += it },
                    onStartNewTask = { createdTasks += it },
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("chat_message_more").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithText("Save to Memory").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()

        compose.onNodeWithTag("chat_message_more").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithText("Create task").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()

        assertEquals(listOf("**Book flights** before Friday"), savedMemories)
        assertEquals(listOf("**Book flights** before Friday"), createdTasks)
    }

    @Test
    fun aReplyStillBeingWrittenOffersNeitherSaveToMemoryNorCreateTask() {
        // The typing row shimmers without end, so the clock is stepped by hand.
        compose.mainClock.autoAdvance = false
        try {
            compose.setContent {
                DuaGenAITheme(darkTheme = false) {
                    ChatScreen(
                        uiState =
                            ChatUiState(
                                chatId = "dua-actions",
                                chatTitle = "Dua AI",
                                messages =
                                    listOf(
                                        SavedMessage(SavedMessage.AGENT, "First half", "10:00", serverId = "m-1"),
                                    ),
                                isOfficialAgent = true,
                                isStreaming = true,
                            ),
                        draftState = TextFieldState(),
                        snackbarHostState = SnackbarHostState(),
                    )
                }
            }
            compose.mainClock.advanceTimeBy(1_000)
            pressAndHold("First half")
            compose.mainClock.advanceTimeBy(1_000)
            assertEquals(1, compose.onAllNodesWithText("Save to Space").fetchSemanticsNodes().size)
            assertEquals(0, compose.onAllNodesWithText("Save to Memory").fetchSemanticsNodes().size)
            assertEquals(0, compose.onAllNodesWithText("Create task").fetchSemanticsNodes().size)
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }

    @Test
    fun nonOfficialReplyMoreSheetHidesCreateTaskButKeepsSaveToMemory() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ChatScreen(
                    uiState =
                        ChatUiState(
                            chatId = "agent-123",
                            chatTitle = "Researcher",
                            messages =
                                listOf(
                                    SavedMessage(SavedMessage.AGENT, "Summary notes", "10:00", serverId = "m-1"),
                                ),
                            isOfficialAgent = false,
                        ),
                    draftState = TextFieldState(),
                    snackbarHostState = SnackbarHostState(),
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("chat_message_more").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(1, compose.onAllNodesWithText("Save to Memory").fetchSemanticsNodes().size)
        assertEquals(0, compose.onAllNodesWithText("Create task").fetchSemanticsNodes().size)
    }

    /** A new Dua chat, saved with the default title "Dua", with one pinned reply. */
    private fun showUnnamedChat(title: String = "Dua") {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ChatScreen(
                    uiState =
                        ChatUiState(
                            chatId = "dua-actions",
                            chatTitle = title,
                            messages =
                                listOf(
                                    SavedMessage(SavedMessage.USER, "Plan my trip", "10:00"),
                                    SavedMessage(
                                        SavedMessage.AGENT,
                                        "Here is the plan.",
                                        "10:00",
                                        serverId = "m-1",
                                        pinned = true,
                                    ),
                                ),
                            isOfficialAgent = true,
                        ),
                    draftState = TextFieldState(),
                    snackbarHostState = SnackbarHostState(),
                )
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun theLatestReplyShowsWhatWroteItAtTheRightEnd() {
        showAnswered(AnsweredBy.Agent)
        compose.onNodeWithTag("chat_answered_by").assertTextEquals("Agent").assertHasNoClickAction()
        val label = compose.onNodeWithTag("chat_answered_by").fetchSemanticsNode().boundsInRoot
        val card = compose.onNodeWithTag("chat_plain_reply", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val more = compose.onNodeWithTag("chat_message_more").fetchSemanticsNode().boundsInRoot
        assertEquals("right edge", card.right, label.right, 1f)
        assertEquals("same row as the icons", more.center.y, label.center.y, 1f)
    }

    @Test
    fun subAgentsOpenTheirNamesOnATap() {
        showAnswered(AnsweredBy.SubAgents(listOf("Research", "Code")))
        compose.onNodeWithTag("chat_answered_by").assertTextEquals("2 sub-agents")
        compose.onNodeWithText("Research").assertDoesNotExist()
        compose.onNodeWithTag("chat_answered_by").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithText("Research").assertExists()
        compose.onNodeWithText("Code").assertExists()
        compose.onNodeWithTag("chat_answered_by").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithText("Research").assertDoesNotExist()
    }

    @Test
    @Config(sdk = [34], qualifiers = "w360dp-h800dp")
    fun onANarrowPhoneTheIconsStayOnOneLineAndTheWholeLabelStaysOnTheRight() {
        showAnswered(AnsweredBy.SubAgents(listOf("Research", "Code")))
        val tops =
            listOf(
                "chat_feedback_copy",
                "chat_feedback_up",
                "chat_feedback_down",
                "chat_feedback_regenerate",
                "chat_message_more",
            ).map {
                compose
                    .onNodeWithTag(it)
                    .fetchSemanticsNode()
                    .boundsInRoot.top
            }
        assertEquals(tops.toString(), 1, tops.toSet().size)
        val label = compose.onNodeWithTag("chat_answered_by").fetchSemanticsNode()
        val card = compose.onNodeWithTag("chat_plain_reply", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertEquals("right edge", card.right, label.boundsInRoot.right, 1f)
        assertTrue("not cut", label.boundsInRoot.left >= card.left)
        assertTrue("48dp target", label.size.height / compose.density.density >= 47.5f)
    }

    @Test
    fun aReplyTheServerDidNotExplainHasNoLabel() {
        showAnswered(null)
        compose.onNodeWithTag("chat_answered_by").assertDoesNotExist()
    }

    private fun showAnswered(answeredBy: AnsweredBy?) {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ChatScreen(
                    uiState =
                        ChatUiState(
                            chatId = "dua-actions",
                            chatTitle = "Dua AI",
                            messages =
                                listOf(
                                    SavedMessage(SavedMessage.USER, "Plan my trip", "10:00"),
                                    SavedMessage(
                                        SavedMessage.AGENT,
                                        "Here is the plan.",
                                        "10:00",
                                        serverId = "m-1",
                                        answeredBy = answeredBy,
                                    ),
                                ),
                            isOfficialAgent = true,
                        ),
                    draftState = TextFieldState(),
                    snackbarHostState = SnackbarHostState(),
                )
            }
        }
        compose.waitForIdle()
    }
}
