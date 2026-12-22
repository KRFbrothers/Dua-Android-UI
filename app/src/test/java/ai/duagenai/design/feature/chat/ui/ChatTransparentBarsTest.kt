package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.SavedMessage
import androidx.activity.ComponentActivity
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Messages scroll behind the chat's transparent bars, but come to rest clear of them. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class ChatTransparentBarsTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun open(messages: List<SavedMessage>) {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ChatScreen(
                    uiState = ChatUiState(
                        chatId = "dua-bars",
                        chatTitle = "Dua AI",
                        messages = messages,
                        isOfficialAgent = true,
                    ),
                    draftState = TextFieldState(),
                    snackbarHostState = SnackbarHostState(),
                )
            }
        }
        compose.waitForIdle()
    }

    private fun tagged(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true).getUnclippedBoundsInRoot()

    @Test
    fun theListReachesBehindBothBars() {
        open(listOf(SavedMessage(SavedMessage.USER, "Plan my trip", "10:00")))
        val root = compose.onRoot().getUnclippedBoundsInRoot()
        assertEquals(root.top.value, tagged("chat_list").top.value, 0.6f)
        assertEquals(root.bottom.value, tagged("chat_list").bottom.value, 0.6f)
    }

    @Test
    fun theFirstMessageRestsBelowTheTopBar() {
        open(listOf(SavedMessage(SavedMessage.USER, "Plan my trip", "10:00")))
        assertTrue(tagged("chat_user_pill").top >= tagged("chat_top_bar").bottom)
    }

    @Test
    fun theLastMessageRestsAboveTheComposer() {
        open((1..30).map { SavedMessage(SavedMessage.USER, "Message $it", "10:00") })
        val last = compose.onNodeWithText("Message 30", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue(last.bottom <= tagged("chat_bottom_bar").top)
    }
}
