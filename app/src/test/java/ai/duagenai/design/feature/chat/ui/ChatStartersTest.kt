package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import androidx.activity.ComponentActivity
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** An empty chat offers first messages that send on a tap, once its saved messages were really looked up. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class ChatStartersTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun anEmptyChatOffersFourStartersAndATapSendsOne() {
        val sent = mutableListOf<String>()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ChatScreen(
                    uiState = ChatUiState(chatId = "dua-empty", chatTitle = "Trip planner"),
                    draftState = TextFieldState(),
                    snackbarHostState = SnackbarHostState(),
                    onQuickReply = { sent += it },
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("chat_starters").assertExists()
        compose.onNodeWithText("Start with one of these", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Ask for next steps", useUnmergedTree = true).assertExists()

        compose.onNodeWithTag("chat_starter_0").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(listOf("Summarize my priorities and suggest next steps."), sent)
    }

    @Test
    fun ruleSuggestionsTakeThePlaceOfTheStartersAndSendTheirPrompt() {
        val sent = mutableListOf<String>()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ChatScreen(
                    uiState = ChatUiState(chatId = "dua-empty", chatTitle = "Dua Gen AI"),
                    draftState = TextFieldState(),
                    snackbarHostState = SnackbarHostState(),
                    ruleSuggestions =
                        listOf(
                            RuleSuggestion(RuleSuggestionKind.RetryTask, "Weekly report"),
                            RuleSuggestion(RuleSuggestionKind.TodayAction, "Call the bank"),
                        ),
                    onQuickReply = { sent += it },
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Retry: Weekly report", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Today: Call the bank", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Ask for next steps", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("chat_starter_2").assertDoesNotExist()

        compose.onNodeWithTag("chat_starter_0").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(
            listOf("My task \"Weekly report\" did not finish. Help me find out why and try it again."),
            sent,
        )
    }

    @Test
    fun aSavedThreadShowsLoadingThenAnErrorWithRetryInsteadOfTheStarters() {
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
        compose.onNodeWithTag("chat_starters").assertDoesNotExist()

        state = state.copy(isLoadingHistory = false, historyLoadFailed = true)
        compose.waitForIdle()
        compose.onNodeWithTag("chat_history_loading").assertDoesNotExist()
        compose.onNodeWithTag("chat_starters").assertDoesNotExist()
        compose.onNodeWithText("This chat could not load.", useUnmergedTree = true).assertExists()
        compose
            .onNodeWithContentDescription("Retry loading this chat")
            .performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(1, retries)
    }

    @Test
    fun signedOutTheChatAsksForSignInAndNothingCanBeTyped() {
        var signIns = 0
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ChatScreen(
                    uiState = ChatUiState(chatId = "dua-saved", chatTitle = "Trip planner", isOfficialAgent = true),
                    draftState = TextFieldState(),
                    snackbarHostState = SnackbarHostState(),
                    onOpenAgentProfile = {},
                    onSignIn = { signIns++ },
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Sign in to use this chat").assertExists()
        val layouts = mutableListOf<TextLayoutResult>()
        compose
            .onNodeWithText("Your messages show here once you sign in.")
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertEquals(
            16.sp,
            layouts
                .single()
                .layoutInput.style.fontSize,
        )
        compose.onNodeWithTag("chat_starters").assertDoesNotExist()
        compose.onNodeWithText("Sign in to send messages", useUnmergedTree = true).assertExists()
        compose.onNodeWithContentDescription("Attach").assertIsNotEnabled()
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.chat_search_cd)).assertDoesNotExist()
        compose
            .onNodeWithContentDescription(compose.activity.getString(R.string.tasks_detail_more_cd))
            .assertDoesNotExist()
        compose.onNodeWithTag("chat_sign_in").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(1, signIns)
    }
}
