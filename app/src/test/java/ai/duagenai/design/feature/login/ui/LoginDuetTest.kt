package ai.duagenai.design.feature.login.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Dua-Duet `AuthScreen` on the sign-in screen: mark, title, feature card and the Clay sign-in pill. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class LoginDuetTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun theSignInScreenShowsTheHeroAndBothSignInPills() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) { LoginScreen() }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("login_logo").assertIsDisplayed()
        compose.onNodeWithText("Sign in to Dua").assertIsDisplayed()
        compose.onNodeWithTag("login_google_button").assertIsDisplayed()
        // The API token form stays closed until it is asked for.
        compose.onNodeWithTag("login_token_input").assertDoesNotExist()

        // The pill is a real button. Opening the email dialog is not asserted here: the Dua
        // mark blinks forever, so the dialog window never settles under Robolectric.
        compose.onNodeWithTag("login_email_button")
            .assertIsDisplayed()
            .assert(SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick))
            .assertTextEquals("Continue with Email")
    }

    @Test
    fun togglingTokenVisibilityPreservesEnteredTokenAndErrorState() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) { LoginScreen() }
        }
        compose.onNodeWithTag("login_advanced_toggle").performScrollTo().performClick()
        compose.waitForIdle()

        compose.onNodeWithTag("login_token_input")
            .performScrollTo()
            .performTextInput("bad\ntoken")
        compose.onNodeWithTag("login_submit_button").performScrollTo().performClick()
        compose.waitForIdle()

        compose.onNodeWithTag("login_error_text").assertIsDisplayed()
        val maskedConfig = compose.onNodeWithTag("login_token_input").fetchSemanticsNode().config
        assertTrue(SemanticsProperties.Password in maskedConfig)
        assertEquals("\u2022".repeat(9), maskedConfig[SemanticsProperties.EditableText].text)

        compose.onNodeWithTag("login_token_visibility_toggle").performScrollTo().performClick()
        compose.waitForIdle()

        compose.onNodeWithTag("login_error_text").assertIsDisplayed()
        val plainConfig = compose.onNodeWithTag("login_token_input").fetchSemanticsNode().config
        assertEquals("bad\ntoken", plainConfig[SemanticsProperties.EditableText].text)

        compose.onNodeWithTag("login_token_visibility_toggle").performScrollTo().performClick()
        compose.waitForIdle()

        compose.onNodeWithTag("login_error_text").assertIsDisplayed()
        val remaskedConfig = compose.onNodeWithTag("login_token_input").fetchSemanticsNode().config
        assertEquals("\u2022".repeat(9), remaskedConfig[SemanticsProperties.EditableText].text)
    }
}
