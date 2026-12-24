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

/** The first-run tour: Next walks the three steps, Get started and Skip both finish it. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class OnboardingScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var done = 0

    private fun screen() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                OnboardingScreen(onDone = { done++ })
            }
        }
    }

    @Test
    fun nextWalksTheStepsAndGetStartedFinishes() {
        screen()
        compose.onNodeWithText("Specialized AI agents").assertIsDisplayed()
        compose.onNodeWithContentDescription("Step 1 of 3").assertExists()

        compose.onNodeWithTag("onboarding_next").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Voice Live, hands-free").assertIsDisplayed()
        compose.onNodeWithContentDescription("Step 2 of 3").assertExists()

        compose.onNodeWithTag("onboarding_next").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Memory that stays with you").assertIsDisplayed()
        compose.onNodeWithText("Get started").assertIsDisplayed()
        assertEquals("the tour is not done before Get started", 0, done)

        compose.onNodeWithTag("onboarding_next").performClick()
        compose.waitForIdle()
        assertEquals(1, done)
    }

    @Test
    fun skipFinishesFromTheFirstStep() {
        screen()
        compose.onNodeWithTag("onboarding_skip").performClick()
        compose.waitForIdle()
        assertEquals(1, done)
    }
}
