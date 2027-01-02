package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.SavedMessage
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The accent line while a reply streams, and the thought card with it. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class ChatStreamingDuetTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun aStreamingReplyShowsItsLineAndTheThoughtCard() {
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

    @Test
    fun skillProgressChipPulseDoesNotRecomposeAcrossTwoSecondWindow() {
        var chipCompositions = 0
        compose.mainClock.autoAdvance = false
        try {
            compose.setContent {
                DuaGenAITheme(darkTheme = false) {
                    CompositionLocalProvider(
                        LocalSkillProgressChipCompositionObserver provides { chipCompositions++ },
                    ) {
                        TypingBubble(
                            skillProgress = SkillProgressState.Searching,
                        )
                    }
                }
            }
            compose.mainClock.advanceTimeByFrame()
            val baseline = chipCompositions
            assertEquals(1, baseline)

            val stepMs = 50L
            var elapsedMs = 0L
            while (elapsedMs < 2_000L) {
                compose.mainClock.advanceTimeBy(stepMs)
                compose.mainClock.advanceTimeByFrame()
                elapsedMs += stepMs
            }

            assertEquals(
                "SkillProgressChip pulse must not recompose during animation frames",
                0,
                chipCompositions - baseline,
            )
            val chipNode =
                compose
                    .onAllNodes(hasTestTag("chat_skill_progress_chip"), useUnmergedTree = true)
                    .fetchSemanticsNodes()
                    .single()
            assertEquals(
                LiveRegionMode.Polite,
                chipNode.config.getOrNull(SemanticsProperties.LiveRegion),
            )
            assertEquals(
                listOf(compose.activity.getString(R.string.chat_skill_searching)),
                chipNode.config.getOrNull(SemanticsProperties.ContentDescription),
            )
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }

    @Test
    fun skillProgressChipRespectsReduceMotionAndLoadingSemantics() {
        val resolver = compose.activity.contentResolver
        val previous =
            Settings.Global.getFloat(
                resolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            )
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        var chipCompositions = 0
        compose.mainClock.autoAdvance = false
        try {
            compose.setContent {
                DuaGenAITheme(darkTheme = false) {
                    CompositionLocalProvider(
                        LocalSkillProgressChipCompositionObserver provides { chipCompositions++ },
                    ) {
                        TypingBubble(
                            skillProgress = SkillProgressState.Loading,
                        )
                    }
                }
            }
            compose.mainClock.advanceTimeByFrame()
            val baseline = chipCompositions
            assertEquals(1, baseline)

            repeat(20) {
                compose.mainClock.advanceTimeBy(100L)
                compose.mainClock.advanceTimeByFrame()
            }

            assertEquals(0, chipCompositions - baseline)
            val chipNode =
                compose
                    .onAllNodes(hasTestTag("chat_skill_progress_chip"), useUnmergedTree = true)
                    .fetchSemanticsNodes()
                    .single()
            assertEquals(
                LiveRegionMode.Polite,
                chipNode.config.getOrNull(SemanticsProperties.LiveRegion),
            )
            assertEquals(
                listOf(compose.activity.getString(R.string.chat_skill_loading)),
                chipNode.config.getOrNull(SemanticsProperties.ContentDescription),
            )
        } finally {
            compose.mainClock.autoAdvance = true
            Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, previous)
        }
    }

    @Test
    fun thoughtCardChevronToggleDoesNotRecomposeDuringAnimation() {
        var thoughtCardCompositions = 0
        compose.mainClock.autoAdvance = false
        try {
            compose.setContent {
                DuaGenAITheme(darkTheme = false) {
                    CompositionLocalProvider(
                        LocalThoughtCardCompositionObserver provides { thoughtCardCompositions++ },
                    ) {
                        TypingBubble(
                            thinking = "Comparing two routes for the trip.",
                        )
                    }
                }
            }
            compose.mainClock.advanceTimeByFrame()
            val baseline = thoughtCardCompositions
            assertEquals(1, baseline)
            assertEquals(
                1,
                compose
                    .onAllNodes(
                        hasContentDescription(compose.activity.getString(R.string.chat_thoughts_collapse_cd)),
                        useUnmergedTree = true,
                    ).fetchSemanticsNodes()
                    .size,
            )

            compose.onNodeWithTag("chat_thought_card").performClick()
            compose.mainClock.advanceTimeByFrame()
            val afterCollapse = thoughtCardCompositions
            assertEquals(baseline + 1, afterCollapse)

            repeat(12) {
                compose.mainClock.advanceTimeBy(50L)
                compose.mainClock.advanceTimeByFrame()
            }
            assertEquals(
                "ThoughtCard chevron collapse animation must not recompose ThoughtCard",
                0,
                thoughtCardCompositions - afterCollapse,
            )
            assertEquals(
                1,
                compose
                    .onAllNodes(
                        hasContentDescription(compose.activity.getString(R.string.chat_thoughts_expand_cd)),
                        useUnmergedTree = true,
                    ).fetchSemanticsNodes()
                    .size,
            )

            compose.onNodeWithTag("chat_thought_card").performClick()
            compose.mainClock.advanceTimeByFrame()
            val afterExpand = thoughtCardCompositions
            assertEquals(afterCollapse + 1, afterExpand)

            repeat(12) {
                compose.mainClock.advanceTimeBy(50L)
                compose.mainClock.advanceTimeByFrame()
            }
            assertEquals(
                "ThoughtCard chevron expand animation must not recompose ThoughtCard",
                0,
                thoughtCardCompositions - afterExpand,
            )
            assertEquals(
                1,
                compose
                    .onAllNodes(
                        hasContentDescription(compose.activity.getString(R.string.chat_thoughts_collapse_cd)),
                        useUnmergedTree = true,
                    ).fetchSemanticsNodes()
                    .size,
            )
            assertEquals(
                1,
                compose
                    .onAllNodes(hasTestTag("chat_thought_body"), useUnmergedTree = true)
                    .fetchSemanticsNodes()
                    .size,
            )
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }

    @Test
    fun thoughtCardToggleSnapsUnderReduceMotion() {
        val resolver = compose.activity.contentResolver
        val previous =
            Settings.Global.getFloat(
                resolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            )
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        var thoughtCardCompositions = 0
        compose.mainClock.autoAdvance = false
        try {
            compose.setContent {
                DuaGenAITheme(darkTheme = false) {
                    CompositionLocalProvider(
                        LocalThoughtCardCompositionObserver provides { thoughtCardCompositions++ },
                    ) {
                        TypingBubble(
                            thinking = "Static thought under reduced motion.",
                        )
                    }
                }
            }
            compose.mainClock.advanceTimeByFrame()
            val baseline = thoughtCardCompositions
            assertEquals(1, baseline)

            compose.onNodeWithTag("chat_thought_card").performClick()
            compose.mainClock.advanceTimeByFrame()
            compose.mainClock.advanceTimeByFrame()
            val afterSnap = thoughtCardCompositions
            assertEquals(baseline + 1, afterSnap)
            assertEquals(
                0,
                compose
                    .onAllNodes(hasTestTag("chat_thought_body"), useUnmergedTree = true)
                    .fetchSemanticsNodes()
                    .size,
            )
            assertEquals(
                1,
                compose
                    .onAllNodes(
                        hasContentDescription(compose.activity.getString(R.string.chat_thoughts_expand_cd)),
                        useUnmergedTree = true,
                    ).fetchSemanticsNodes()
                    .size,
            )

            repeat(10) {
                compose.mainClock.advanceTimeBy(50L)
                compose.mainClock.advanceTimeByFrame()
            }
            assertEquals(0, thoughtCardCompositions - afterSnap)
        } finally {
            compose.mainClock.autoAdvance = true
            Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, previous)
        }
    }
}
