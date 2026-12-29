package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import androidx.activity.ComponentActivity
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Dua-Duet `EmptyChannelCard` on an empty thread: name, hint and prompts that send. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class ChatEmptyCardDuetTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun anEmptyThreadShowsTheCardAndAPromptSendsItsText() {
        val draft = TextFieldState()
        var sends = 0
        var sentText = ""
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ChatScreen(
                    uiState = ChatUiState(chatId = "dua-empty", chatTitle = "Trip planner"),
                    draftState = draft,
                    snackbarHostState = SnackbarHostState(),
                    onSend = {
                        sends++
                        sentText = draft.text.toString()
                    },
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("chat_empty_card").assertExists()
        compose.onNodeWithText("No messages yet", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Ask for next steps →", useUnmergedTree = true).assertExists()

        compose.onNodeWithTag("chat_empty_prompt_0").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(1, sends)
        assertEquals("Summarize my priorities and suggest next steps.", sentText)
    }

    @Test
    fun ruleSuggestionsTakeThePlaceOfTheStartersAndSendTheirPrompt() {
        val draft = TextFieldState()
        var sentText = ""
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ChatScreen(
                    uiState = ChatUiState(chatId = "dua-empty", chatTitle = "Dua Gen AI"),
                    draftState = draft,
                    snackbarHostState = SnackbarHostState(),
                    ruleSuggestions =
                        listOf(
                            RuleSuggestion(RuleSuggestionKind.RetryTask, "Weekly report"),
                            RuleSuggestion(RuleSuggestionKind.TodayAction, "Call the bank"),
                        ),
                    onSend = { sentText = draft.text.toString() },
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Retry: Weekly report", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Today: Call the bank", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Ask for next steps →", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("chat_empty_prompt_2").assertDoesNotExist()

        compose.onNodeWithTag("chat_empty_prompt_0").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals("My task \"Weekly report\" did not finish. Help me find out why and try it again.", sentText)
    }

    @Test
    fun aSavedThreadShowsLoadingThenAnErrorWithRetryInsteadOfTheCard() {
        var state by mutableStateOf(
            ChatUiState(chatId = "dua-saved", chatTitle = "Trip planner", isLoadingHistory = true),
        )
        var retries = 0
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ChatScreen(
                    uiState = state,
                    draftState = TextFieldState(),
                    snackbarHostState = SnackbarHostState(),
                    onRetryHistory = { retries++ },
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("chat_history_loading").assertExists()
        compose.onNodeWithTag("chat_empty_card").assertDoesNotExist()

        state = state.copy(isLoadingHistory = false, historyLoadFailed = true)
        compose.waitForIdle()
        compose.onNodeWithTag("chat_history_loading").assertDoesNotExist()
        compose.onNodeWithTag("chat_empty_card").assertDoesNotExist()
        compose.onNodeWithText("This chat could not load.", useUnmergedTree = true).assertExists()
        compose
            .onNodeWithContentDescription("Retry loading this chat")
            .performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(1, retries)
    }
}
