package ai.duagenai.design.feature.nextactions.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.sampleNextActions
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Dua-Duet `NextActionsDetailScreen`: Back circle, action cards and "All caught up". */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class NextActionsDuetTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun backCircleLeavesAndACardTogglesItsTick() {
        var backs = 0
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                NextActionsScreen(actions = sampleNextActions, onBack = { backs++ })
            }
        }
        compose.onNodeWithTag("next_actions_back").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(1, backs)
        compose.onNodeWithTag("next_action_n1").assertIsOff().performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithTag("next_action_n1").assertIsOn()
    }

    @Test
    fun noActionsShowsAllCaughtUp() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) { NextActionsScreen(actions = emptyList()) }
        }
        compose.onNodeWithTag("next_actions_empty").assertExists()
        compose.onNodeWithText("All caught up").assertExists()
        compose.onNodeWithText("Nothing here right now.").assertExists()
    }
}
