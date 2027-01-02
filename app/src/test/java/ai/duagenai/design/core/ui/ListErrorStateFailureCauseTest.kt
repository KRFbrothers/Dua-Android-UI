package ai.duagenai.design.core.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Verifies [ListErrorState] renders the categorized [FailureCause] and [failureGlyph] in both
 * centered and inline modes while keeping TalkBack live regions and 48dp touch targets.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class ListErrorStateFailureCauseTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val politeLiveRegion =
        SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)

    @Test
    fun centeredListErrorStateDisplaysExplicitCauseGlyphAndRetryButton() {
        var retries = 0
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ListErrorState(
                    message = "Could not load tasks",
                    onRetry = { retries++ },
                    retryContentDescription = "Retry loading tasks",
                    signInContentDescription = "Sign in",
                    testTag = "tasks_error",
                    cause = failureCauseFor(FailureCategory.Timeout),
                )
            }
        }

        compose.onNodeWithTag("tasks_error").assertIsDisplayed().assert(politeLiveRegion)
        compose.onNodeWithTag("list_error_glyph").assertExists()
        compose.onNodeWithText("Could not load tasks").assertIsDisplayed()
        compose
            .onNodeWithTag("list_error_cause")
            .assertIsDisplayed()
        compose
            .onNodeWithText(compose.activity.getString(R.string.failure_cause_timeout))
            .assertIsDisplayed()
        compose
            .onNodeWithContentDescription("Retry loading tasks")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertEquals(1, retries)
    }

    @Test
    fun inlineListErrorStateInfersAuthCauseAndShowsSignInButton() {
        var signIns = 0
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ListErrorState(
                    message = "Session expired, please sign in",
                    onRetry = {},
                    retryContentDescription = "Retry",
                    signInContentDescription = "Sign in to continue",
                    retryable = false,
                    onSignIn = { signIns++ },
                    testTag = "inline_auth_error",
                    inline = true,
                )
            }
        }

        compose.onNodeWithTag("inline_auth_error").assertIsDisplayed().assert(politeLiveRegion)
        compose.onNodeWithTag("list_error_glyph").assertExists()
        compose
            .onNodeWithText(compose.activity.getString(R.string.failure_cause_auth))
            .assertIsDisplayed()
        compose
            .onNodeWithContentDescription("Sign in to continue")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertEquals(1, signIns)
    }
}
