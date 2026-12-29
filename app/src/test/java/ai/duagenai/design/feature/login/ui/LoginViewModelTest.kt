package ai.duagenai.design.feature.login.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.auth.EncryptedTokenStore
import ai.duagenai.design.core.auth.GoogleSignInException
import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.core.data.RemoteAccountDataSource
import ai.duagenai.design.core.network.ApiConfig
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.network.HttpTransport
import ai.duagenai.design.core.network.JsonHttpClient
import ai.duagenai.design.core.ui.UiText
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Sign-in without a screen: what is stored, what a failure says, and what Back ends. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class LoginViewModelTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var savedBaseUrl: String? = null

    @Before
    fun setUp() {
        savedBaseUrl = ApiConfig.overrideBaseUrl
        ApiConfig.overrideBaseUrl = "https://api.example"
        clearSession()
    }

    @After
    fun tearDown() {
        clearSession()
        ApiConfig.overrideBaseUrl = savedBaseUrl
    }

    private fun clearSession() = runBlocking { TokenStore.clearEncryptedToken(compose.activity) }

    private fun viewModelOf(respond: () -> String): LoginViewModel {
        val transport =
            object : HttpTransport {
                override fun execute(
                    method: String,
                    url: String,
                    body: String?,
                    token: String?,
                ): String = respond()
            }
        val client = JsonHttpClient(transport = transport, tokenProvider = { null })
        return LoginViewModel(compose.activity.application, RemoteAccountDataSource(client))
    }

    /** The server call answers on another thread, so the main thread is let run between looks. */
    private fun waitUntil(condition: () -> Boolean) =
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.waitForIdle()
            condition()
        }

    @Test
    fun `an email sign-in stores the session and shows only a masked token`() {
        val vm = viewModelOf { """{"session":{"accessToken":"session-token"}}""" }

        vm.signInWithEmail("owner@example.com", "hunter2")
        assertEquals(SignInWork.Email, vm.uiState.value.work)
        waitUntil { vm.uiState.value.done && vm.uiState.value.work == null }

        assertEquals("session-token", EncryptedTokenStore.readToken(compose.activity))
        waitUntil { vm.uiState.value.isSignedIn }
        assertNull(vm.uiState.value.error)
        assertFalse(
            vm.uiState.value
                .toString()
                .contains("session-token"),
        )
        assertFalse(
            vm.uiState.value
                .toString()
                .contains("hunter2"),
        )
    }

    @Test
    fun `a refused password shows the server's sentence and signs nobody in`() {
        val vm = viewModelOf { throw ApiError(status = 401, retryable = false, userMessage = "Wrong password.") }

        vm.signInWithEmail("owner@example.com", "hunter2")
        waitUntil { vm.uiState.value.work == null }

        assertEquals(UiText.DynamicString("Wrong password."), vm.uiState.value.error)
        assertFalse(vm.uiState.value.done)
        assertNull(TokenStore.token)
    }

    @Test
    fun `going back ends the wait and no late message shows`() {
        val asked = CountDownLatch(1)
        val answer = CountDownLatch(1)
        val answered = CountDownLatch(1)
        val vm =
            viewModelOf {
                asked.countDown()
                answer.await(5, TimeUnit.SECONDS)
                answered.countDown()
                throw ApiError(status = 503, retryable = true, userMessage = "Too late.")
            }
        vm.signInWithEmail("owner@example.com", "hunter2")
        // Back comes while the server is working: a call that has not started yet would never answer.
        assertTrue(asked.await(5, TimeUnit.SECONDS))

        vm.leave()
        assertNull(vm.uiState.value.work)
        answer.countDown()
        assertTrue(answered.await(5, TimeUnit.SECONDS))
        compose.waitForIdle()
        assertNull(vm.uiState.value.error)
        assertFalse(vm.uiState.value.done)
    }

    @Test
    fun `only one Google sign-in runs, and closing its sheet is not an error`() {
        val vm = viewModelOf { "{}" }
        assertTrue(vm.startGoogle())
        assertFalse(vm.startGoogle())

        vm.googleStopped(GoogleSignInException.Cancelled())
        assertNull(vm.uiState.value.work)
        assertNull(vm.uiState.value.error)

        assertTrue(vm.startGoogle())
        vm.googleStopped(GoogleSignInException.NoAccount())
        assertEquals(UiText.StringResource(R.string.sign_in_google_no_account), vm.uiState.value.error)
    }
}
