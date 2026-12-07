package ai.duagenai.design.core.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The Dua AI orb (core/ui/DuaOrbFab.kt): states, reduced motion, tap / long press, pill morph. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class DuaOrbFabTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var clicks = 0
    private var longClicks = 0

    private fun orb(state: DuaOrbState, dark: Boolean = false, reducedMotion: Boolean = true, withLong: Boolean = true) {
        compose.setContent {
            DuaGenAITheme(darkTheme = dark) {
                EmeraldParticleOrb(
                    state = state,
                    onClick = { clicks++ },
                    onLongClick = if (withLong) ({ longClicks++ }) else null,
                    reducedMotion = reducedMotion,
                )
            }
        }
    }

    private fun stateIs(text: String) =
        SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, text)

    @Test
    fun idleRendersWithVoiceHint() {
        orb(DuaOrbState.Idle)
        compose.onNodeWithTag("dua_orb").assertIsDisplayed()
            .assertContentDescriptionEquals("Open Dua AI; hold for Voice Live")
            .assert(stateIs("Ask Dua"))
        compose.onNodeWithTag("dua_orb_approval_badge", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun idleWithoutLongPressSaysOpenOnly() {
        orb(DuaOrbState.Idle, withLong = false)
        compose.onNodeWithTag("dua_orb").assertContentDescriptionEquals("Open Dua AI")
    }

    @Test
    fun thinkingRenders() {
        orb(DuaOrbState.Thinking, dark = true)
        compose.onNodeWithTag("dua_orb").assertIsDisplayed().assert(stateIs("Thinking..."))
    }

    @Test
    fun approvalShowsBadgeAndSaysSo() {
        orb(DuaOrbState.Approval)
        compose.onNodeWithTag("dua_orb")
            .assertContentDescriptionEquals("Dua AI needs approval")
            .assert(stateIs("Approval needed"))
        compose.onNodeWithTag("dua_orb_approval_badge", useUnmergedTree = true).assertExists()
    }

    @Test
    fun voiceRenders() {
        orb(DuaOrbState.Voice, dark = true)
        compose.onNodeWithTag("dua_orb").assertIsDisplayed().assert(stateIs("Voice Live"))
    }

    @Test
    fun reducedMotionStaysStableOverTime() {
        orb(DuaOrbState.Thinking, reducedMotion = true)
        compose.mainClock.advanceTimeBy(5_000)
        compose.onNodeWithTag("dua_orb").assertIsDisplayed()
        compose.onNodeWithTag("dua_orb_graphic", useUnmergedTree = true).assertExists()
    }

    @Test
    fun animatedOrbDoesNotHangTheTest() {
        orb(DuaOrbState.Voice, reducedMotion = false)
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithTag("dua_orb").assertIsDisplayed()
    }

    @Test
    fun tapRunsOnClickOnly() {
        orb(DuaOrbState.Idle)
        compose.onNodeWithTag("dua_orb").performClick()
        compose.waitForIdle()
        assertEquals(1, clicks)
        assertEquals(0, longClicks)
    }

    @Test
    fun longPressRunsOnLongClickOnly() {
        orb(DuaOrbState.Idle)
        compose.onNodeWithTag("dua_orb").performTouchInput { longClick() }
        compose.waitForIdle()
        assertEquals(0, clicks)
        assertEquals(1, longClicks)
    }

    @Test
    fun pillMorphsBetweenExpandedAndOrb() {
        var expanded by mutableStateOf(true)
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaSmartPillFab(
                    state = DuaOrbState.Thinking,
                    expanded = expanded,
                    onClick = { clicks++ },
                    onLongClick = { longClicks++ },
                    reducedMotion = true,
                )
            }
        }
        compose.onNodeWithText("Thinking...", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithTag("dua_orb_graphic", useUnmergedTree = true).assertExists()

        expanded = false
        compose.waitForIdle()
        compose.onNodeWithText("Thinking...", useUnmergedTree = true).assertDoesNotExist()
        // The same orb drawing is still there: one slot, no swap.
        compose.onNodeWithTag("dua_orb_graphic", useUnmergedTree = true).assertExists()

        compose.onNodeWithTag("dua_orb_fab").performClick()
        compose.waitForIdle()
        assertEquals(1, clicks)

        expanded = true
        compose.waitForIdle()
        compose.onNodeWithText("Thinking...", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun pillLabelsFollowState() {
        var state by mutableStateOf(DuaOrbState.Idle)
        compose.setContent {
            DuaGenAITheme(darkTheme = true) {
                DuaSmartPillFab(state = state, expanded = true, onClick = {}, reducedMotion = true)
            }
        }
        listOf(
            DuaOrbState.Idle to "Ask Dua",
            DuaOrbState.Thinking to "Thinking...",
            DuaOrbState.Approval to "Approval needed",
            DuaOrbState.Voice to "Voice Live",
        ).forEach { (s, label) ->
            state = s
            compose.waitForIdle()
            compose.onNodeWithText(label, useUnmergedTree = true).assertExists()
        }
    }
}
