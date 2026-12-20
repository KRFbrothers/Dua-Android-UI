package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import androidx.activity.ComponentActivity
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createAndroidComposeRule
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
}
