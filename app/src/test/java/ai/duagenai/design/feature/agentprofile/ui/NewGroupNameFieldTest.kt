package ai.duagenai.design.feature.agentprofile.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * The New Group name field is a real input.
 *
 * The defect this file pins: the field was a bordered `Box` holding the
 * placeholder string. It could not be focused, typed into, or cleared, so the
 * name a user thought they were entering never existed — and the caller
 * hardcoded `title = "Agent Team"` because there was nothing to pass.
 *
 * These tests type into the field and read the name back out of `onCreate`,
 * which is the only way to prove the value actually travels.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class NewGroupNameFieldTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun screen(onCreate: (String) -> Unit = {}) {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaAgentNewGroupScreen(onCreate = onCreate)
            }
        }
    }

    /** The placeholder is a hint, not the value: it must not be submitted. */
    @Test
    fun thePlaceholderIsNotTheGroupName() {
        var created: String? = null
        screen { created = it }

        compose.onNodeWithText("Enter group name (Optional)").assertIsDisplayed()
        compose.onNodeWithText("Create").performClick()
        compose.waitForIdle()

        assertEquals("an untouched field submits an empty name", "", created)
    }

    /** Typing reaches the field, and the typed name reaches onCreate. */
    @Test
    fun aTypedNameIsSubmitted() {
        var created: String? = null
        screen { created = it }

        compose.onNodeWithText("Enter group name (Optional)").performTextInput("Q4 Planning")
        compose.waitForIdle()
        compose.onNodeWithText("Create").performClick()
        compose.waitForIdle()

        assertEquals("Q4 Planning", created)
    }

    /** The placeholder disappears once there is text, because it is a hint. */
    @Test
    fun thePlaceholderGoesAwayWhenTheFieldHasText() {
        screen()

        compose.onNodeWithText("Enter group name (Optional)").performTextInput("Q4 Planning")
        compose.waitForIdle()

        compose.onNodeWithText("Q4 Planning").assertIsDisplayed()
        assertTrue(
            "the hint must not sit on top of the typed value",
            compose.onAllNodesWithText("Enter group name (Optional)").fetchSemanticsNodes().isEmpty(),
        )
    }

    /** Surrounding whitespace is trimmed before the name is used. */
    @Test
    fun theSubmittedNameIsTrimmed() {
        var created: String? = null
        screen { created = it }

        compose.onNodeWithText("Enter group name (Optional)").performTextInput("  Q4 Planning  ")
        compose.waitForIdle()
        compose.onNodeWithText("Create").performClick()
        compose.waitForIdle()

        assertEquals("Q4 Planning", created)
    }
}
