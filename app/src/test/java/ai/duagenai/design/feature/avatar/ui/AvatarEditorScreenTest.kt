package ai.duagenai.design.feature.avatar.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.ui.AgentSilhouette
import ai.duagenai.design.core.ui.AgentSwatch
import ai.duagenai.design.core.ui.profileLookKey
import ai.duagenai.design.core.model.AgentLook
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The Avatar editor (feature/avatar/ui/AvatarEditorScreen.kt) on its Dua Bot tab: pick, Done, Back and Clear. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class AvatarEditorScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var saved: String? = null
    private var cancelled = 0

    private fun open(initial: AgentLook = AgentLook(), tabs: List<AvatarEditorTab> = listOf(AvatarEditorTab.Bot)) {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                AvatarEditorScreen(
                    tabs = tabs,
                    initial = initial.encode(),
                    botSeed = "research",
                    onSave = { saved = it },
                    onCancel = { cancelled++ },
                )
            }
        }
        compose.waitForIdle()
    }

    private fun tap(text: String) {
        compose.onNodeWithText(text).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }

    @Test
    fun `the editor is titled Avatar and starts on the presets`() {
        open()
        compose.onNodeWithText("Avatar").assertIsDisplayed()
        compose.onNodeWithText("Developer").assertIsDisplayed()
    }

    @Test
    fun `picking a preset then Done hands back that look`() {
        open()
        tap("Developer")
        tap("Done")
        assertEquals(AgentLook.PRESETS.first { it.first == "developer" }.second.encode(), saved)
    }

    @Test
    fun `a piece from another tab changes only that piece`() {
        open(AgentLook("calm", "pink", "none", "none", "none"))
        tap("Headwear")
        tap("Crown")
        tap("Done")
        assertEquals(AgentLook("calm", "pink", "crown", "none", "none").encode(), saved)
    }

    @Test
    fun `Clear takes every piece off but keeps the background`() {
        open(AgentLook("wow", "lilac", "crown", "shades", "chart"))
        tap("Clear")
        tap("Done")
        assertEquals(AgentLook(background = "lilac").encode(), saved)
    }

    @Test
    fun `with both tabs the Shapes tab saves a shape and colour key`() {
        open(tabs = AvatarEditorTab.entries)
        tap("Shapes")
        tap("Done")
        assertEquals(profileLookKey(AgentSilhouette.DEFAULT, AgentSwatch.DEFAULT), saved)
    }

    @Test
    fun `Back saves nothing`() {
        open()
        tap("Developer")
        compose.onNodeWithContentDescription("Back").performClick()
        compose.waitForIdle()
        assertNull(saved)
        assertEquals(1, cancelled)
    }
}
