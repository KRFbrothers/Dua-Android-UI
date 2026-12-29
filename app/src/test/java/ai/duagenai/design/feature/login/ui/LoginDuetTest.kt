package ai.duagenai.design.feature.login.ui

import ai.duagenai.design.core.auth.GoogleIdTokenResult
import ai.duagenai.design.core.auth.GoogleSignInException
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CompletableDeferred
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

    @Composable
    private fun TestSignInDialogHost(
        darkTheme: Boolean = false,
        onDismiss: () -> Unit = {},
        onSubmit: (email: String, password: String, onResult: (String?) -> Unit) -> Unit = { _, _, _ -> },
        onResetPassword: ((email: String, onSuccess: (String) -> Unit, onFailure: (String) -> Unit) -> Unit)? = null,
        onGoogle: (((String?) -> Unit) -> Unit)? = null,
    ) {
        // Stands in for the view model: a call is busy until the test reports its result.
        var work by remember { mutableStateOf<SignInWork?>(null) }
        var error by remember { mutableStateOf<String?>(null) }
        var info by remember { mutableStateOf<String?>(null) }
        val started = { next: SignInWork ->
            work = next
            error = null
            info = null
        }
        val finished = { failure: String? ->
            work = null
            error = failure
        }
        DuaGenAITheme(darkTheme = darkTheme) {
            SignInDialogHost(
                onDismiss = onDismiss,
                onSubmit = { email, password ->
                    started(SignInWork.Email)
                    onSubmit(email, password, finished)
                },
                busy = work != null,
                googleBusy = work == SignInWork.Google,
                error = error,
                infoMessage = info,
                onEdited = {
                    error = null
                    info = null
                },
                onResetPassword =
                    onResetPassword?.let { reset ->
                        { email ->
                            started(SignInWork.PasswordReset)
                            reset(
                                email,
                                { message ->
                                    work = null
                                    info = message
                                },
                                finished,
                            )
                        }
                    },
                onGoogle =
                    onGoogle?.let { google ->
                        {
                            started(SignInWork.Google)
                            google(finished)
                        }
                    },
            ) { _, title, text, confirmButton, dismissButton ->
                Column {
                    title()
                    text()
                    Row {
                        dismissButton()
                        confirmButton()
                    }
                }
            }
        }
    }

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
        compose
            .onNodeWithTag("login_email_button")
            .assertIsDisplayed()
            .assert(SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick))
            .assertTextEquals("Continue with Email")
    }

    @Test
    fun signInDialog_routesResetFailureToAssertiveErrorAndSuccessToInfoMessage() {
        var shouldFail = true
        compose.setContent {
            TestSignInDialogHost(
                onResetPassword = { _, onSuccess, onFailure ->
                    if (shouldFail) {
                        onFailure("Password reset failed.")
                    } else {
                        onSuccess("Password reset email sent.")
                    }
                },
            )
        }
        compose.waitForIdle()

        compose.onNodeWithTag("sign_in_email_input").performTextInput("user@example.com")
        compose.onNodeWithTag("sign_in_forgot_password").performClick()
        compose.waitForIdle()

        compose
            .onNodeWithTag("sign_in_error", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextEquals("Password reset failed.")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Assertive))
        compose.onNodeWithTag("sign_in_info_message").assertDoesNotExist()

        // Editing email clears the stale error before retrying.
        shouldFail = false
        compose.onNodeWithTag("sign_in_email_input").performTextClearance()
        compose.onNodeWithTag("sign_in_email_input").performTextInput("user@example.com")
        compose.waitForIdle()
        compose.onNodeWithTag("sign_in_error", useUnmergedTree = true).assertDoesNotExist()

        compose.onNodeWithTag("sign_in_forgot_password").performClick()
        compose.waitForIdle()

        compose
            .onNodeWithTag("sign_in_info_message")
            .assertIsDisplayed()
            .assertTextEquals("Password reset email sent.")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        compose.onNodeWithTag("sign_in_error", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun signInDialog_passwordVisibilityToggleRevealsAndHidesPassword() {
        compose.setContent {
            TestSignInDialogHost()
        }
        compose.waitForIdle()

        val passwordField = compose.onNodeWithTag("sign_in_password_input")
        val toggle = compose.onNodeWithTag("sign_in_password_visibility_toggle")
        passwordField.performTextInput("secret123")
        compose.waitForIdle()

        toggle
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .assertContentDescriptionEquals("Show password")
        passwordField.assert(
            SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("•••••••••")),
        )

        toggle.performClick()
        compose.waitForIdle()

        toggle.assertContentDescriptionEquals("Hide password")
        passwordField.assert(
            SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("secret123")),
        )

        toggle.performClick()
        compose.waitForIdle()

        toggle.assertContentDescriptionEquals("Show password")
        passwordField.assert(
            SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("•••••••••")),
        )
    }

    @Test
    fun signInDialog_imeNextMovesFocusToPasswordAndImeDoneSubmits() {
        val submissions = mutableListOf<Pair<String, String>>()
        var pendingResult: ((String?) -> Unit)? = null
        compose.setContent {
            TestSignInDialogHost(
                onSubmit = { email, password, onResult ->
                    submissions += email to password
                    pendingResult = onResult
                },
            )
        }
        compose.waitForIdle()

        val emailField = compose.onNodeWithTag("sign_in_email_input")
        val passwordField = compose.onNodeWithTag("sign_in_password_input")

        emailField.performTextInput("  user@example.com  ")
        emailField.performImeAction()
        compose.waitForIdle()

        passwordField.assertIsFocused()

        // Blank password ignores IME Done.
        passwordField.performImeAction()
        compose.waitForIdle()
        assertEquals(0, submissions.size)

        passwordField.performTextInput("hunter2")
        passwordField.performImeAction()
        compose.waitForIdle()
        assertEquals(listOf("user@example.com" to "hunter2"), submissions)

        // While busy, password field is disabled and IME Done cannot re-submit.
        passwordField.assertIsNotEnabled()
        passwordField.performSemanticsAction(SemanticsActions.OnImeAction)
        compose.waitForIdle()
        assertEquals(1, submissions.size)

        pendingResult?.invoke(null)
        compose.waitForIdle()
    }

    @Test
    fun signInDialog_invalidEmailShowsInlineErrorAndBlocksActions() {
        var submitCalls = 0
        var resetCalls = 0
        compose.setContent {
            TestSignInDialogHost(
                onSubmit = { _, _, _ -> submitCalls++ },
                onResetPassword = { _, _, _ -> resetCalls++ },
            )
        }
        compose.waitForIdle()

        val emailField = compose.onNodeWithTag("sign_in_email_input")
        val passwordField = compose.onNodeWithTag("sign_in_password_input")

        emailField.performTextInput("not-an-email")
        passwordField.performTextInput("hunter2")
        compose.onNodeWithTag("sign_in_confirm").performClick()
        compose.waitForIdle()

        assertEquals(0, submitCalls)
        compose
            .onNodeWithTag("sign_in_email_error", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextEquals("Enter a valid email address.")
        emailField.assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Error))

        compose.onNodeWithTag("sign_in_forgot_password").performClick()
        compose.waitForIdle()
        assertEquals(0, resetCalls)
        compose.onNodeWithTag("sign_in_email_error", useUnmergedTree = true).assertIsDisplayed()

        emailField.performTextClearance()
        emailField.performTextInput("valid@example.com")
        compose.waitForIdle()
        compose.onNodeWithTag("sign_in_email_error", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun loginScreen_googleButtonShowsInlineLoadingIndicatorWhileBusy() {
        val google = CompletableDeferred<GoogleIdTokenResult>()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                LoginRoute(requestGoogleToken = { google.await() })
            }
        }
        compose.waitForIdle()

        compose.onNodeWithTag("login_google_button").performClick()
        compose.waitForIdle()

        compose
            .onNodeWithTag("login_google_button")
            .assertIsNotEnabled()
            .assertTextContains("Signing in…")
        compose
            .onNodeWithTag("login_google_loading", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertContentDescriptionEquals("Signing in…")

        compose.runOnUiThread { google.completeExceptionally(GoogleSignInException.Cancelled()) }
        compose.waitForIdle()

        compose.onNodeWithTag("login_google_loading", useUnmergedTree = true).assertDoesNotExist()
        compose
            .onNodeWithTag("login_google_button")
            .assertIsEnabled()
            .assertTextContains("Continue with Google")
    }

    @Test
    fun signInDialog_googleButtonShowsInlineLoadingIndicatorOnlyForGoogleSignIn() {
        var finishGoogle: ((String?) -> Unit)? = null
        compose.setContent {
            TestSignInDialogHost(
                darkTheme = true,
                onGoogle = { onResult -> finishGoogle = onResult },
            )
        }
        compose.waitForIdle()

        compose.onNodeWithTag("sign_in_google").performClick()
        compose.waitForIdle()

        compose
            .onNodeWithTag("sign_in_google")
            .assertIsNotEnabled()
            .assertTextContains("Signing in…")
        compose
            .onNodeWithTag("sign_in_google_loading", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertContentDescriptionEquals("Signing in…")

        compose.runOnUiThread { finishGoogle?.invoke(null) }
        compose.waitForIdle()

        compose.onNodeWithTag("sign_in_google_loading", useUnmergedTree = true).assertDoesNotExist()
        compose
            .onNodeWithTag("sign_in_google")
            .assertIsEnabled()
            .assertTextContains("Continue with Google")
    }

    @Test
    fun togglingTokenVisibilityPreservesEnteredTokenAndErrorState() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) { LoginRoute() }
        }
        compose.onNodeWithTag("login_advanced_toggle").performScrollTo().performClick()
        compose.waitForIdle()

        compose
            .onNodeWithTag("login_token_input")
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

    @Test
    fun theSavedStateKeepsTheEmailButNotThePassword() {
        val restorer = StateRestorationTester(compose)
        restorer.setContent { TestSignInDialogHost() }
        compose.onNodeWithTag("sign_in_email_input").performTextInput("me@example.com")
        compose.onNodeWithTag("sign_in_password_input").performTextInput("secret123")
        compose.onNodeWithTag("sign_in_confirm").assertIsEnabled()

        restorer.emulateSavedInstanceStateRestore()

        compose.onNodeWithTag("sign_in_email_input").assertTextContains("me@example.com")
        val password = compose.onNodeWithTag("sign_in_password_input").fetchSemanticsNode().config
        assertEquals("", password[SemanticsProperties.EditableText].text)
        compose.onNodeWithTag("sign_in_confirm").assertIsNotEnabled()
    }

    @Test
    fun theSavedStateDoesNotKeepTheToken() {
        val restorer = StateRestorationTester(compose)
        restorer.setContent {
            DuaGenAITheme(darkTheme = false) { LoginRoute() }
        }
        compose.onNodeWithTag("login_advanced_toggle").performScrollTo().performClick()
        compose.onNodeWithTag("login_token_input").performScrollTo().performTextInput("token1234")

        restorer.emulateSavedInstanceStateRestore()

        // Advanced is still open, with an empty box.
        val token = compose.onNodeWithTag("login_token_input").fetchSemanticsNode().config
        assertEquals("", token[SemanticsProperties.EditableText].text)
    }
}
