package ai.duagenai.design.feature.settings.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Dua-Duet `SettingsScreen` groups: muted cards under the search pill. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class SettingsGroupsTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun eachGroupIsACardAndTheSearchPillFiltersThem() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) { SettingsScreen() }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("settings_group_aiagentsetup").assertExists()
        compose.onNodeWithTag("settings_group_preferencessecurity").assertExists()
        compose.onNodeWithTag("settings_group_profiledevice").assertExists()

        compose.onNodeWithTag("settings_search_input").performTextInput("appear")
        compose.waitForIdle()
        compose.onNodeWithTag("settings_group_profiledevice").assertExists()
        compose.onNodeWithTag("settings_group_aiagentsetup").assertDoesNotExist()
        compose.onNodeWithTag("settings_group_preferencessecurity").assertDoesNotExist()
    }

    @Test
    fun chooseAgentsAutomaticallyIsASwitchThatStartsOn() {
        val asked = mutableListOf<Boolean>()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) { SettingsScreen(onToggleAutoAgent = { asked += it }) }
        }
        compose.waitForIdle()
        compose
            .onNodeWithText("Choose agents automatically")
            .performScrollTo()
            .assertIsOn()
            .performClick()
        compose.waitForIdle()
        assertEquals(listOf(false), asked)
    }
}
