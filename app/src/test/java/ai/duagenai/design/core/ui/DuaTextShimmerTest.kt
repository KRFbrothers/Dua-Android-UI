package ai.duagenai.design.core.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertSame
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The shimmer label ported from Dua-Duet keeps its text and is a polite live region. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class DuaTextShimmerTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val politeLiveRegion =
        SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)

    @Test
    fun `sweep label shows its text as a polite live region`() {
        compose.setContent { DuaGenAITheme { DuaTextShimmer(text = LABEL) } }
        compose.onNodeWithText(LABEL).assert(politeLiveRegion)
    }

    @Test
    fun `under reduced motion sweep skips infinite transition and keeps polite live region`() {
        Settings.Global.putFloat(
            compose.activity.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            0f,
        )
        compose.setContent { DuaGenAITheme { DuaTextShimmer(text = LABEL) } }
        // waitForIdle() only completes if no infinite animation is running.
        compose.waitForIdle()
        compose.onNodeWithText(LABEL).assert(politeLiveRegion)
    }

    @Test
    fun `under reduced motion CrossFadeWhisper holds first phrase statically`() {
        Settings.Global.putFloat(
            compose.activity.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            0f,
        )
        compose.mainClock.autoAdvance = false
        compose.setContent {
            DuaGenAITheme {
                DuaTextShimmer(
                    text = LABEL,
                    style = DuaShimmerStyle.CrossFadeWhisper,
                    whisperPhrases = listOf(PHRASE_ONE, PHRASE_TWO),
                    whisperIntervalMillis = 500L,
                )
            }
        }
        compose.mainClock.advanceTimeBy(6_000L)
        compose.onNodeWithText(PHRASE_ONE).assert(politeLiveRegion)
        compose.onNodeWithText(PHRASE_TWO).assertDoesNotExist()
    }

    @Test
    fun `when reduced motion is off CrossFadeWhisper rotates phrases`() {
        Settings.Global.putFloat(
            compose.activity.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        )
        compose.mainClock.autoAdvance = false
        compose.setContent {
            DuaGenAITheme {
                DuaTextShimmer(
                    text = LABEL,
                    style = DuaShimmerStyle.CrossFadeWhisper,
                    whisperPhrases = listOf(PHRASE_ONE, PHRASE_TWO),
                    whisperIntervalMillis = 500L,
                )
            }
        }
        compose.mainClock.advanceTimeBy(100L)
        compose.onNodeWithText(PHRASE_ONE).assertExists()

        compose.mainClock.advanceTimeBy(600L)
        compose.onNodeWithText(PHRASE_TWO).assertExists()
    }

    @Test
    fun `duaTextShimmer modifier returns receiver unchanged at full opacity under reduced motion`() {
        val base: Modifier = Modifier
        val result =
            base.duaTextShimmer(
                progress = mutableFloatStateOf(0.5f),
                highlightColor = Color.Unspecified,
                highlightAlpha = 0.85f,
                reduceMotion = true,
                enabled = true,
            )
        assertSame(base, result)
    }

    private companion object {
        const val LABEL = "Thinking"
        const val PHRASE_ONE = "Reading context"
        const val PHRASE_TWO = "Drafting reply"
    }
}
