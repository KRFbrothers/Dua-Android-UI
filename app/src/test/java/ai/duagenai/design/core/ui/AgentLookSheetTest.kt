package ai.duagenai.design.core.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.data.AgentLook
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The Customize look sheet (core/ui/AgentLookSheet.kt): pick, Save look, Cancel and Clear. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class AgentLookSheetTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var saved: AgentLook? = null
    private var dismissed = 0

    private fun open(initial: AgentLook = AgentLook()) {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                AgentLookSheet(
                    agentName = "Research",
                    initial = initial,
                    onSave = { saved = it },
                    onDismiss = { dismissed++ },
                )
            }
        }
        compose.waitForIdle()
    }

    /** Fires the node's click action directly: the sheet slides in, so a touch at its centre can miss mid-animation. */
    private fun tap(text: String) {
        compose.onNodeWithText(text).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }

    @Test
    fun `the sheet names the agent and starts on the presets`() {
        open()
        compose.onNodeWithText("Customize Research").assertIsDisplayed()
        compose.onNodeWithText("Developer").assertIsDisplayed()
    }

    @Test
    fun `picking a preset then Save look hands back that look`() {
        open()
        tap("Developer")
        tap("Save look")
        assertEquals(AgentLook.PRESETS.first { it.first == "developer" }.second, saved)
    }

    @Test
    fun `a piece from another tab changes only that piece`() {
        open(AgentLook("calm", "pink", "none", "none", "none"))
        tap("Headwear")
        tap("Crown")
        tap("Save look")
        assertEquals(AgentLook("calm", "pink", "crown", "none", "none"), saved)
    }

    @Test
    fun `Clear takes every piece off but keeps the background`() {
        open(AgentLook("wow", "lilac", "crown", "shades", "chart"))
        tap("Clear")
        tap("Save look")
        assertEquals(AgentLook(background = "lilac"), saved)
    }

    @Test
    fun `Cancel saves nothing`() {
        open()
        tap("Developer")
        tap("Cancel")
        assertNull(saved)
        assertEquals(1, dismissed)
    }
}
