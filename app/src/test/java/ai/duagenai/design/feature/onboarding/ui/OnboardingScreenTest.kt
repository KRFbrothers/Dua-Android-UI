package ai.duagenai.design.feature.onboarding.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The first-run tour: signed-out step 3 offers Sign in + Explore first; signed-in keeps Get started. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class OnboardingScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var done = 0
    private var signIn = 0

    private fun screen(isSignedIn: Boolean = false) {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                OnboardingScreen(
                    isSignedIn = isSignedIn,
                    onDone = { done++ },
                    onSignIn = { signIn++ },
                )
            }
        }
    }

    private fun advanceToFinalStep() {
        compose.onNodeWithText("Specialized AI agents").assertIsDisplayed()
        compose.onNodeWithContentDescription("Step 1 of 3").assertExists()

        compose.onNodeWithTag("onboarding_next").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Voice Live, hands-free").assertIsDisplayed()
        compose.onNodeWithContentDescription("Step 2 of 3").assertExists()

        compose.onNodeWithTag("onboarding_next").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Memory that stays with you").assertIsDisplayed()
    }

    @Test
    fun signedOutFinalStepShowsSignInAndExploreFirstAndTriggersSignIn() {
        screen(isSignedIn = false)
        advanceToFinalStep()

        compose.onNodeWithText("Sign in").assertIsDisplayed()
        compose.onNodeWithText("Explore first").assertIsDisplayed()
        compose.onNodeWithText("Get started").assertDoesNotExist()
        assertEquals(0, done)
        assertEquals(0, signIn)

        compose.onNodeWithTag("onboarding_sign_in").performClick()
        compose.waitForIdle()
        assertEquals(1, signIn)
        assertEquals(0, done)
    }

    @Test
    fun signedOutFinalStepExploreFirstTriggersOnDone() {
        screen(isSignedIn = false)
        advanceToFinalStep()

        compose.onNodeWithTag("onboarding_explore_first").performClick()
        compose.waitForIdle()
        assertEquals(1, done)
        assertEquals(0, signIn)
    }

    @Test
    fun signedInFinalStepShowsOnlyGetStartedAndTriggersOnDone() {
        screen(isSignedIn = true)
        advanceToFinalStep()

        compose.onNodeWithText("Get started").assertIsDisplayed()
        compose.onNodeWithText("Sign in").assertDoesNotExist()
        compose.onNodeWithText("Explore first").assertDoesNotExist()
        assertEquals("the tour is not done before Get started", 0, done)

        compose.onNodeWithTag("onboarding_next").performClick()
        compose.waitForIdle()
        assertEquals(1, done)
        assertEquals(0, signIn)
    }

    @Test
    fun skipFinishesFromTheFirstStep() {
        screen(isSignedIn = false)
        compose.onNodeWithTag("onboarding_skip").performClick()
        compose.waitForIdle()
        assertEquals(1, done)
        assertEquals(0, signIn)
    }
}
