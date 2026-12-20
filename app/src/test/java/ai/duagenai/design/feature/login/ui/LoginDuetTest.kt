package ai.duagenai.design.feature.login.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Dua-Duet `AuthScreen` on the sign-in screen: mark, title, feature card and the Clay pill. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class LoginDuetTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun theSignInScreenShowsTheDuetHeroAndThePillOpensEmailSignIn() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) { LoginScreen() }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("login_logo").assertIsDisplayed()
        compose.onNodeWithText("Welcome to Dua").assertIsDisplayed()
        compose.onNodeWithTag("login_features").assertIsDisplayed()
        compose.onNodeWithText("Private to you").assertIsDisplayed()

        // The Dua mark blinks forever, so drive the clock by hand once the dialog opens.
        compose.mainClock.autoAdvance = false
        try {
            compose.onNodeWithTag("login_email_button").performSemanticsAction(SemanticsActions.OnClick)
            compose.mainClock.advanceTimeBy(1_000)
            compose.onNodeWithTag("sign_in_confirm").assertExists()
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }
}
