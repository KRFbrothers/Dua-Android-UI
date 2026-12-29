package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.SavedMessage
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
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
                        uiState =
                            ChatUiState(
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
            val streaming =
                compose
                    .onAllNodes(hasTestTag("chat_streaming_card"), useUnmergedTree = true)
                    .fetchSemanticsNodes()
            assertEquals(1, streaming.size)
            val thought =
                compose
                    .onAllNodes(hasTestTag("chat_thought_card"), useUnmergedTree = true)
                    .fetchSemanticsNodes()
            assertEquals(1, thought.size)
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }

    @Test
    fun thoughtCardPulseDoesNotRecomposeMarkdownContentAcrossTwoSecondWindow() {
        var thoughtBodyCompositions = 0
        compose.mainClock.autoAdvance = false
        try {
            compose.setContent {
                DuaGenAITheme(darkTheme = false) {
                    CompositionLocalProvider(
                        LocalThoughtBodyCompositionObserver provides { thoughtBodyCompositions++ },
                    ) {
                        TypingBubble(
                            chatTitle = "Dua AI",
                            thinking = "Comparing **two** routes for the trip.",
                        )
                    }
                }
            }
            compose.mainClock.advanceTimeByFrame()
            val baseline = thoughtBodyCompositions
            assertEquals(1, baseline)

            val stepMs = 50L
            var elapsedMs = 0L
            while (elapsedMs < 2_000L) {
                compose.mainClock.advanceTimeBy(stepMs)
                compose.mainClock.advanceTimeByFrame()
                elapsedMs += stepMs
            }

            val extraRecompositions = thoughtBodyCompositions - baseline
            println("METRIC ThoughtCard markdown extra recompositions over 2000ms: $extraRecompositions")
            assertEquals(
                "ThoughtCard pulse must not recompose markdown content",
                0,
                extraRecompositions,
            )
            val thoughtBody =
                compose
                    .onAllNodes(hasTestTag("chat_thought_body"), useUnmergedTree = true)
                    .fetchSemanticsNodes()
            assertEquals(1, thoughtBody.size)
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }

    @Test
    fun thoughtCardRespectsReduceMotionWithZeroExtraRecompositions() {
        val resolver = compose.activity.contentResolver
        val previous =
            Settings.Global.getFloat(
                resolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            )
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        var thoughtBodyCompositions = 0
        compose.mainClock.autoAdvance = false
        try {
            compose.setContent {
                DuaGenAITheme(darkTheme = false) {
                    CompositionLocalProvider(
                        LocalThoughtBodyCompositionObserver provides { thoughtBodyCompositions++ },
                    ) {
                        TypingBubble(
                            chatTitle = "Dua AI",
                            thinking = "Static thought under reduced motion.",
                        )
                    }
                }
            }
            compose.mainClock.advanceTimeByFrame()
            val baseline = thoughtBodyCompositions
            assertEquals(1, baseline)

            repeat(20) {
                compose.mainClock.advanceTimeBy(100L)
                compose.mainClock.advanceTimeByFrame()
            }

            assertEquals(0, thoughtBodyCompositions - baseline)
            val thoughtBody =
                compose
                    .onAllNodes(hasTestTag("chat_thought_body"), useUnmergedTree = true)
                    .fetchSemanticsNodes()
            assertEquals(1, thoughtBody.size)
        } finally {
            compose.mainClock.autoAdvance = true
            Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, previous)
        }
    }
}
