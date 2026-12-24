package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.SavedMessage
import androidx.activity.ComponentActivity
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Dua-Duet `StreamingAssistantCard` while a reply streams, and the thought card with it. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class ChatStreamingDuetTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun aStreamingReplyShowsTheMutedStreamingCardAndTheThoughtCard() {
        compose.mainClock.autoAdvance = false
        try {
            compose.setContent {
                DuaGenAITheme(darkTheme = false) {
                    ChatScreen(
                        uiState = ChatUiState(
                            chatId = "dua-streaming",
                            chatTitle = "Dua AI",
                            messages = listOf(SavedMessage(SavedMessage.USER, "Plan my trip", "10:00")),
                            isStreaming = true,
                            liveThinking = "Comparing two routes.",
                            isOfficialAgent = true,
                        ),
                        draftState = TextFieldState(),
                        snackbarHostState = SnackbarHostState(),
                    )
                }
            }
            compose.mainClock.advanceTimeBy(1_000)
            val streaming = compose.onAllNodes(hasTestTag("chat_streaming_card"), useUnmergedTree = true).fetchSemanticsNodes()
            assertEquals(1, streaming.size)
            val thought = compose.onAllNodes(hasTestTag("chat_thought_card"), useUnmergedTree = true).fetchSemanticsNodes()
            assertEquals(1, thought.size)
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }
}
