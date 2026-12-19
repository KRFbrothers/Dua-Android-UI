package ai.duagenai.design.core.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import androidx.activity.ComponentActivity
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * The Smart Pill ported from the Dua-Duet prototype: labels from strings.xml,
 * a 48dp minimum target, tap vs 450ms hold-to-voice, and drag cancel.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class DuaSmartPillFabTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var taps = 0
    private var voices = 0
    private var holdCancels = 0

    private fun pill(
        state: DuaSmartOrbState = DuaSmartOrbState.IDLE,
        collapsed: Boolean = true,
        approvals: Int = 1,
        darkTheme: Boolean = false,
    ) {
        compose.setContent {
            DuaGenAITheme(darkTheme = darkTheme) {
                DuaSmartPillFab(
                    state = state,
                    isCollapsed = collapsed,
                    pendingApprovals = approvals,
                    onTap = { taps++ },
                    onLongPressVoice = { voices++ },
                    onHoldCancelled = { holdCancels++ },
                    modifier = Modifier.testTag(TAG),
                )
            }
        }
        compose.waitForIdle()
    }

    private fun str(id: Int, vararg args: Any) = compose.activity.getString(id, *args)

    @Test
    fun `collapsed orb reads Ask Dua and keeps a 48dp target`() {
        pill()
        compose.onNodeWithTag(TAG)
            .assertHasClickAction()
            .assertContentDescriptionEquals(str(R.string.smart_pill_cd, str(R.string.smart_pill_ask)))
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun `tap opens chat and not voice`() {
        pill()
        compose.onNodeWithTag(TAG).performClick()
        compose.waitForIdle()
        assertEquals(1, taps)
        assertEquals(0, voices)
    }

    @Test
    fun `holding past 450ms opens voice and not chat`() {
        pill()
        compose.onNodeWithTag(TAG).performTouchInput {
            down(center)
            advanceEventTime(HOLD_VOICE_DURATION_MS + 150)
            up()
        }
        compose.waitForIdle()
        assertEquals(1, voices)
        assertEquals(0, taps)
    }

    @Test
    fun `dragging past the slop cancels both tap and voice`() {
        pill()
        compose.onNodeWithTag(TAG).performTouchInput {
            down(center)
            moveBy(Offset(0f, 24.dp.toPx()))
            up()
        }
        compose.waitForIdle()
        assertEquals(0, taps)
        assertEquals(0, voices)
        assertEquals(1, holdCancels)
    }

    @Test
    fun `TalkBack long click opens voice without a timed hold`() {
        pill()
        compose.onNodeWithTag(TAG).performSemanticsAction(SemanticsActions.OnLongClick)
        compose.waitForIdle()
        assertEquals(1, voices)
        assertEquals(0, taps)
    }

    @Test
    fun `expanded pill shows each state label from strings`() {
        pill(state = DuaSmartOrbState.APPROVAL, collapsed = false, approvals = 2, darkTheme = true)
        val label = compose.activity.resources.getQuantityString(R.plurals.smart_pill_approvals, 2, 2)
        compose.onNodeWithText(label, useUnmergedTree = true).assertExists()
        compose.onNodeWithTag(TAG)
            .assertContentDescriptionEquals(str(R.string.smart_pill_cd, label))
    }

    @Test
    fun `expanded Thinking label comes from strings`() {
        pill(state = DuaSmartOrbState.THINKING, collapsed = false)
        compose.onNodeWithText(str(R.string.smart_pill_thinking), useUnmergedTree = true).assertExists()
    }

    private companion object {
        const val TAG = "smart_pill"
    }
}
