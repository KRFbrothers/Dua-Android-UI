package ai.duagenai.design.feature.onboarding.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.nav.MainActivity
import android.content.ComponentName
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The single first-run welcome screen, the branded splash and the launcher label. */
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

    private fun assertWelcomeCopy() {
        compose.onNodeWithText("Welcome to Dua Workspace.").performScrollTo().assertIsDisplayed()
        compose
            .onNodeWithText("Every agent, tool, and idea—organized without the noise.")
            .performScrollTo()
            .assertIsDisplayed()
        compose
            .onNodeWithText("Pick up where you left off, or start something new.")
            .performScrollTo()
            .assertIsDisplayed()
        compose.onNodeWithText("Enter Workspace").assertIsDisplayed()
    }

    @Test
    fun signedOutShowsEnterWorkspaceAndSecondarySignInAndTriggersSignIn() {
        screen(isSignedIn = false)
        assertWelcomeCopy()

        compose.onNodeWithText("Sign in").assertIsDisplayed()
        compose.onNodeWithText("Explore first").assertDoesNotExist()
        assertEquals(0, done)
        assertEquals(0, signIn)

        compose.onNodeWithTag("onboarding_sign_in").performClick()
        compose.waitForIdle()
        assertEquals(1, signIn)
        assertEquals(0, done)
    }

    @Test
    fun signedOutEnterWorkspaceTriggersOnDone() {
        screen(isSignedIn = false)
        assertWelcomeCopy()

        compose.onNodeWithTag("onboarding_next").performClick()
        compose.waitForIdle()
        assertEquals(1, done)
        assertEquals(0, signIn)
    }

    @Test
    fun signedInShowsOnlyEnterWorkspaceAndTriggersOnDone() {
        screen(isSignedIn = true)
        assertWelcomeCopy()

        compose.onNodeWithText("Sign in").assertDoesNotExist()
        compose.onNodeWithText("Explore first").assertDoesNotExist()
        assertEquals("onboarding is not done before Enter Workspace", 0, done)

        compose.onNodeWithTag("onboarding_next").performClick()
        compose.waitForIdle()
        assertEquals(1, done)
        assertEquals(0, signIn)
    }

    @Test
    fun splashShowsCenteredTitleAndTagline() {
        compose.setContent {
            DuaGenAITheme(darkTheme = true) {
                SplashContent()
            }
        }

        val splash = compose.onNodeWithTag("splash").fetchSemanticsNode().boundsInRoot
        listOf("Dua Workspace", "Always with you.").forEach { text ->
            val node = compose.onNodeWithText(text)
            node.assertIsDisplayed()
            assertEquals(
                splash.center.x,
                node
                    .fetchSemanticsNode()
                    .boundsInRoot.center.x,
                1f,
            )
        }
    }

    @Test
    fun launcherLabelIsDuaAndApplicationNameIsUnchanged() {
        val context = compose.activity
        val pm = context.packageManager
        val activity = pm.getActivityInfo(ComponentName(context, MainActivity::class.java), 0)
        assertEquals("Dua", activity.loadLabel(pm).toString())
        assertEquals("Dua Gen AI", pm.getApplicationLabel(context.applicationInfo).toString())
        assertEquals("Dua Gen AI", context.getString(R.string.app_name))
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun systemSplashIconsFitTheSafeCircleInLightAndDarkThemes() {
        listOf(Configuration.UI_MODE_NIGHT_NO, Configuration.UI_MODE_NIGHT_YES).forEach { night ->
            val config = Configuration(compose.activity.resources.configuration)
            config.uiMode = (config.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or night
            val context = compose.activity.createConfigurationContext(config)
            val drawable = context.getDrawable(R.drawable.dua_workspace_splash_icon) as BitmapDrawable
            val bitmap: Bitmap = drawable.bitmap.copy(Bitmap.Config.ARGB_8888, false)
            assertEquals(bitmap.width, bitmap.height)
            val cx = (bitmap.width - 1) / 2f
            val cy = (bitmap.height - 1) / 2f
            val safeRadius = bitmap.width / 3f
            var visible = 0
            var outside = 0
            for (y in 0 until bitmap.height) {
                for (x in 0 until bitmap.width) {
                    if ((bitmap.getPixel(x, y) ushr 24) != 0) {
                        visible++
                        val dx = x - cx
                        val dy = y - cy
                        if (dx * dx + dy * dy > safeRadius * safeRadius) outside++
                    }
                }
            }
            assertTrue(visible > 0)
            assertEquals(0, outside)
        }
    }
}
