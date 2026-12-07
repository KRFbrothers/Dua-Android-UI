package ai.duagenai.design.screens

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.ui.DuaOrbState
import androidx.activity.ComponentActivity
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

/** Agent home's Dua AI orb FAB: tap opens Dua AI, long press opens Voice Live. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class HomeScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var duaAiOpens = 0
    private var voiceOpens = 0

    private fun home(dark: Boolean, orbState: DuaOrbState = DuaOrbState.Idle, orbExpanded: Boolean = false) {
        compose.setContent {
            DuaGenAITheme(darkTheme = dark) {
                HomeScreen(
                    mode = HomeMode.Agent,
                    onOpenDuaAiChat = { duaAiOpens++ },
                    onOpenVoiceLive = { voiceOpens++ },
                    orbState = orbState,
                    orbExpanded = orbExpanded,
                )
            }
        }
    }

    @Test
    fun tapOnOrbOpensDuaAi() {
        home(dark = false)
        compose.onNodeWithTag("home_orb_fab").assertIsDisplayed().performClick()
        compose.waitForIdle()
        assertEquals(1, duaAiOpens)
        assertEquals(0, voiceOpens)
    }

    @Test
    fun longPressOnOrbOpensVoiceLive() {
        home(dark = false)
        compose.onNodeWithTag("home_orb_fab").performTouchInput { longClick() }
        compose.waitForIdle()
        assertEquals(0, duaAiOpens)
        assertEquals(1, voiceOpens)
    }

    @Test
    fun rendersInLightMode() {
        home(dark = false)
        compose.onNodeWithTag("home_hero_card").assertIsDisplayed()
        compose.onNodeWithTag("home_orb_fab").assertIsDisplayed()
    }

    @Test
    fun rendersInDarkModeWithExpandedPill() {
        home(dark = true, orbState = DuaOrbState.Thinking, orbExpanded = true)
        compose.onNodeWithTag("home_hero_card").assertIsDisplayed()
        compose.onNodeWithTag("home_orb_fab").assertIsDisplayed()
        compose.onNodeWithText("Thinking...", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun duaModeHasNoOrb() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) { HomeScreen(mode = HomeMode.Dua) }
        }
        compose.onNodeWithTag("home_orb_fab").assertDoesNotExist()
    }
}
