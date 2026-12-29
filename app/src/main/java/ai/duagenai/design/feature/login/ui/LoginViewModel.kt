package ai.duagenai.design.feature.login.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.auth.EncryptedTokenStore
import ai.duagenai.design.core.auth.GoogleIdTokenResult
import ai.duagenai.design.core.auth.GoogleSignIn
import ai.duagenai.design.core.auth.GoogleSignInException
import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.core.common.maskBearerToken
import ai.duagenai.design.core.data.RemoteAccountDataSource
import ai.duagenai.design.core.data.SettingsStore
import ai.duagenai.design.core.di.appSettingsStore
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.ui.UiText
import android.app.Application
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What the sign-in screen is waiting for. */
enum class SignInWork { Google, Email, PasswordReset }

/** The sign-in screen. It never holds a password or a whole token. */
@Immutable
data class LoginUiState(
    val work: SignInWork? = null,
    val error: UiText? = null,
    val info: UiText? = null,
    /** A sign-in has just succeeded, until the screen has taken it. */
    val done: Boolean = false,
    val isSignedIn: Boolean = false,
    /** The stored token with its middle hidden, null when there is none. */
    val tokenPreview: String? = null,
    val tokenBusy: Boolean = false,
    val tokenError: UiText? = null,
    /** The stored token has just been cleared, until the screen has said so. */
    val tokenCleared: Boolean = false,
)

/**
 * Signs in with Google, with email and password, or with a developer token, and saves the session
 * through [TokenStore]. The work goes on when the phone is turned; [leave] ends it.
 */
class LoginViewModel(
    private val app: Application,
    private val account: RemoteAccountDataSource,
    /** Test seam; production uses the [ai.duagenai.design.core.di.AppContainer] store. */
    private val settingsStore: SettingsStore? = null,
) : ViewModel() {
    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    private var signInJob: Job? = null
    private var tokenJob: Job? = null

    init {
        viewModelScope.launch {
            TokenStore.state.collectLatest { token ->
                _uiState.update { it.copy(isSignedIn = token != null, tokenPreview = token?.let(::maskBearerToken)) }
                if (token == null) {
                    val stored = withContext(TokenStore.ioDispatcher) { EncryptedTokenStore.readToken(app) }
                    _uiState.update { it.copy(tokenPreview = stored?.let(::maskBearerToken)) }
                }
            }
        }
    }

    /** Google's account sheet is about to open. False when a sign-in is already running. */
    fun startGoogle(): Boolean = start(SignInWork.Google)

    /** Google's sheet closed without an account; [cause] is null when the screen went away. */
    fun googleStopped(cause: Exception?) {
        if (_uiState.value.work != SignInWork.Google) return
        val error =
            when (cause) {
                null, is GoogleSignInException.Cancelled -> null
                is GoogleSignInException.NoAccount -> R.string.sign_in_google_no_account
                is GoogleSignInException.NotConfigured -> R.string.sign_in_google_not_configured
                is GoogleSignInException -> R.string.sign_in_google_failed
                else -> R.string.sign_in_no_connection
            }
        _uiState.update { it.copy(work = null, error = error?.let { id -> UiText.StringResource(id) }) }
    }

    /** Google's sheet gave [google]: exchanges it for a session. Follows [startGoogle]. */
    fun signInWithGoogle(google: GoogleIdTokenResult) =
        finish(R.string.sign_in_no_connection) {
            val token = account.googleSignIn(google.idToken, google.rawNonce)
            TokenStore.saveEncryptedToken(app, token)
            // Google sign-in: the Google picture becomes the profile photo and keeps
            // syncing (see SettingsViewModel.refreshGooglePhoto) until a photo or look is chosen.
            val photoUrl = google.photoUrl
            if (photoUrl != null) {
                val store = settingsStore ?: app.appSettingsStore()
                GoogleSignIn.downloadPhoto(photoUrl)?.let {
                    store.saveProfilePhoto(it)
                    store.setGooglePhotoUrl(photoUrl)
                }
            }
            _uiState.update { it.copy(done = true) }
        }

    fun signInWithEmail(
        email: String,
        password: String,
    ) {
        if (!start(SignInWork.Email)) return
        finish(R.string.sign_in_no_connection) {
            val token = account.emailLogin(email, password)
            TokenStore.saveEncryptedToken(app, token)
            _uiState.update { it.copy(done = true) }
        }
    }

    fun resetPassword(email: String) {
        if (!start(SignInWork.PasswordReset)) return
        finish(R.string.sign_in_reset_failed) {
            account.resetPassword(email)
            _uiState.update { it.copy(info = UiText.StringResource(R.string.sign_in_reset_sent)) }
        }
    }

    /** Saves the developer token from the Advanced form. */
    fun saveToken(value: String) {
        if (_uiState.value.tokenBusy) return
        val trimmed = value.trim()
        if (trimmed.isEmpty()) {
            _uiState.update { it.copy(tokenError = UiText.StringResource(R.string.login_token_error_empty)) }
            return
        }
        if (trimmed.any { it == '\r' || it == '\n' }) {
            _uiState.update { it.copy(tokenError = UiText.StringResource(R.string.login_token_error_invalid)) }
            return
        }
        _uiState.update { it.copy(tokenBusy = true) }
        tokenJob =
            viewModelScope.launch {
                try {
                    if (TokenStore.saveEncryptedToken(app, trimmed) == null) {
                        _uiState.update {
                            it.copy(tokenError = UiText.StringResource(R.string.login_token_error_empty))
                        }
                    } else {
                        _uiState.update { it.copy(tokenError = null, done = true) }
                    }
                } finally {
                    _uiState.update { it.copy(tokenBusy = false) }
                }
            }
    }

    fun clearToken() {
        if (_uiState.value.tokenBusy) return
        _uiState.update { it.copy(tokenBusy = true) }
        tokenJob =
            viewModelScope.launch {
                try {
                    TokenStore.clearEncryptedToken(app)
                    _uiState.update { it.copy(tokenCleared = true) }
                } finally {
                    _uiState.update { it.copy(tokenBusy = false) }
                }
            }
    }

    fun tokenEdited() = _uiState.update { it.copy(tokenError = null) }

    /** The email or password was edited, or its dialog was opened or closed. */
    fun clearMessages() = _uiState.update { it.copy(error = null, info = null) }

    fun doneTaken() = _uiState.update { it.copy(done = false) }

    fun tokenClearedShown() = _uiState.update { it.copy(tokenCleared = false) }

    /** The owner went back: nothing goes on, and the next visit starts clean. */
    fun leave() {
        signInJob?.cancel()
        tokenJob?.cancel()
        _uiState.update { LoginUiState(isSignedIn = it.isSignedIn, tokenPreview = it.tokenPreview) }
    }

    private fun start(work: SignInWork): Boolean {
        if (_uiState.value.work != null) return false
        _uiState.update { it.copy(work = work, error = null, info = null) }
        return true
    }

    /** Runs [block]; a failure shows the server's sentence, or [fallback] when there is none. */
    private fun finish(
        @StringRes fallback: Int,
        block: suspend () -> Unit,
    ) {
        signInJob =
            viewModelScope.launch {
                try {
                    block()
                    _uiState.update { it.copy(work = null) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // A call that fails after [leave] still throws its own error here, not a cancellation.
                    ensureActive()
                    val error =
                        if (e is ApiError) {
                            UiText.DynamicString(e.userMessage)
                        } else {
                            UiText
                                .StringResource(fallback)
                        }
                    _uiState.update { it.copy(work = null, error = error) }
                }
            }
    }
}
