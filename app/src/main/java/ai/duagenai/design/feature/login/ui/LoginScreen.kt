package ai.duagenai.design.feature.login.ui

import ai.duagenai.design.core.ui.DuaLoadingIndicator
import ai.duagenai.design.core.ui.DuaStatusMessage
import ai.duagenai.design.core.ui.DuaTextButton
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import ai.duagenai.design.core.ui.DuaAlertDialog
import ai.duagenai.design.core.ui.DuaSecureTextField
import ai.duagenai.design.core.ui.DuaTextField
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.auth.EncryptedTokenStore
import ai.duagenai.design.core.auth.GoogleSignIn
import ai.duagenai.design.core.auth.GoogleSignInException
import ai.duagenai.design.core.data.RemoteAccountDataSource
import ai.duagenai.design.core.data.SettingsStore
import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.R
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Surface
import ai.duagenai.design.core.ui.DuaMark
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.MaxContentWidth
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.teamilyPalette
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.DuaSubScreenTopBar
import ai.duagenai.design.core.common.maskBearerToken

/**
 * Login screen UI that accepts a user bearer token, validates and normalises
 * it, and stores it encrypted (AndroidKeyStore AES-GCM, [EncryptedTokenStore]) via
 * [TokenStore.saveEncryptedToken] so that all future [JsonHttpClient] API
 * requests include `Authorization: Bearer <token>`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    modifier: Modifier = Modifier,
    accountDataSource: RemoteAccountDataSource = RemoteAccountDataSource(),
    onBack: () -> Unit = {},
    onAuthenticated: () -> Unit = {},
    googleSignInAction: (((String?) -> Unit) -> Unit)? = null,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val spacing = LocalDuaGenAISpacing.current
    val sessionToken by TokenStore.state.collectAsStateWithLifecycle()
    var fallbackPersistedToken by remember(sessionToken) { mutableStateOf<String?>(null) }
    LaunchedEffect(context, sessionToken) {
        if (sessionToken == null) {
            fallbackPersistedToken = withContext(TokenStore.ioDispatcher) {
                EncryptedTokenStore.readToken(context.applicationContext)
            }
        }
    }
    val storedEncryptedToken = sessionToken ?: fallbackPersistedToken

    val tokenInputState = rememberTextFieldState()
    var showTokenPlaintext by rememberSaveable { mutableStateOf(false) }
    var validationError by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(tokenInputState) {
        snapshotFlow { tokenInputState.text.toString() }
            .drop(1)
            .collect { validationError = null }
    }
    var showEmailDialog by rememberSaveable { mutableStateOf(false) }
    var advancedOpen by rememberSaveable { mutableStateOf(false) }
    var googleBusy by remember { mutableStateOf(false) }
    var googleError by rememberSaveable { mutableStateOf<String?>(null) }
    var tokenActionBusy by remember { mutableStateOf(false) }
    val defaultGoogleSignIn = rememberGoogleSignIn(accountDataSource, onSignedIn = onAuthenticated)
    val signInWithGoogle = googleSignInAction ?: defaultGoogleSignIn

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val scroll = rememberScrollState()

    val emptyErrorText = stringResource(R.string.login_token_error_empty)
    val invalidErrorText = stringResource(R.string.login_token_error_invalid)
    val clearedToastText = stringResource(R.string.login_token_cleared_toast)

    Scaffold(
        modifier = modifier.testTag("login_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            DuaSubScreenTopBar(
                title = stringResource(R.string.login_screen_title),
                onBack = onBack,
                backTestTag = "login_back_button",
            )
        },
    ) { inner ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
                .consumeWindowInsets(inner)
                .imePadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = MaxContentWidth)
                    .fillMaxSize()
                    .verticalScroll(scroll),
            ) {
                // The mark on a green tile, the title and line, then Google and email. The
                // developer token waits under Advanced.
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.gutter)
                        .padding(top = 96.dp, bottom = spacing.lg),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(spacing.s20),
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(64.dp).testTag("login_logo"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            DuaMark(size = 36.dp, tint = MaterialTheme.colorScheme.onPrimary)
                        }
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(spacing.smd),
                    ) {
                        Text(
                            text = stringResource(R.string.login_screen_heading),
                            style = DuaGenAITextStyles.heroHeading,
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .testTag("login_heading")
                                .semantics { heading() },
                        )
                        Text(
                            text = stringResource(R.string.login_screen_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.widthIn(max = 280.dp),
                        )
                    }
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(top = spacing.s20),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(spacing.s12),
                    ) {
                        DuaButton(
                            onClick = {
                                googleBusy = true
                                googleError = null
                                signInWithGoogle { failure ->
                                    googleBusy = false
                                    googleError = failure
                                }
                            },
                            enabled = !googleBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("login_google_button"),
                        ) {
                            if (googleBusy) {
                                DuaLoadingIndicator(
                                    contentDescription = stringResource(R.string.sign_in_busy),
                                    modifier = Modifier
                                        .size(18.dp)
                                        .testTag("login_google_loading"),
                                    color = teamilyPalette().accentText,
                                    strokeWidth = 2.dp,
                                )
                                Spacer(Modifier.width(spacing.sm))
                                Text(
                                    text = stringResource(R.string.sign_in_busy),
                                    style = DuaGenAITextStyles.cardTitle,
                                    textAlign = TextAlign.Center,
                                )
                            } else {
                                Text(
                                    text = stringResource(R.string.sign_in_google),
                                    style = DuaGenAITextStyles.cardTitle,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                        DuaButton(
                            variant = DuaButtonVariant.Outline,
                            onClick = { showEmailDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("login_email_button"),
                        ) {
                            Text(
                                text = stringResource(R.string.login_email_action),
                                style = DuaGenAITextStyles.cardTitle,
                                textAlign = TextAlign.Center,
                            )
                        }
                        val googleFailure = googleError
                        if (googleFailure != null) {
                            DuaStatusMessage(
                                text = googleFailure,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Center,
                                liveRegionMode = LiveRegionMode.Assertive,
                                modifier = Modifier.testTag("login_google_error"),
                            )
                        }
                        DuaTextButton(
                            onClick = { advancedOpen = !advancedOpen },
                            modifier = Modifier.sizeIn(minHeight = 48.dp).testTag("login_advanced_toggle"),
                        ) {
                            Text(
                                text = stringResource(R.string.login_advanced),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Icon(
                                imageVector = if (advancedOpen) Icons.Filled.KeyboardArrowDown else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                // The developer token: a muted 22dp card, shown under Advanced.
                if (advancedOpen) Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = spacing.gutter,
                            vertical = spacing.md,
                        )
                        .clip(MaterialTheme.shapes.extraLarge)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(spacing.md),
                ) {
                    Text(
                        text = stringResource(R.string.login_section_token),
                        style = DuaGenAITextStyles.eyebrow,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.semantics { heading() },
                    )

                    DuaSecureTextField(
                        state = tokenInputState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("login_token_input"),
                        errorText = validationError,
                        errorTestTag = "login_error_text",
                        isRequired = true,
                        textObfuscationMode = if (showTokenPlaintext) {
                            TextObfuscationMode.Visible
                        } else {
                            TextObfuscationMode.Hidden
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        label = {
                            Text(text = stringResource(R.string.login_token_label))
                        },
                        placeholder = {
                            Text(text = stringResource(R.string.login_token_placeholder))
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.VpnKey,
                                contentDescription = null,
                            )
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = { showTokenPlaintext = !showTokenPlaintext },
                                modifier = Modifier
                                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                    .testTag("login_token_visibility_toggle"),
                            ) {
                                Icon(
                                    imageVector = if (showTokenPlaintext) {
                                        Icons.Outlined.VisibilityOff
                                    } else {
                                        Icons.Outlined.Visibility
                                    },
                                    contentDescription = if (showTokenPlaintext) {
                                        stringResource(R.string.login_token_hide_cd)
                                    } else {
                                        stringResource(R.string.login_token_show_cd)
                                    },
                                )
                            }
                        },
                    )

                    DuaButton(
                        enabled = !tokenActionBusy,
                        onClick = {
                            if (tokenActionBusy) return@DuaButton
                            val trimmed = tokenInputState.text.toString().trim()
                            if (trimmed.isEmpty()) {
                                validationError = emptyErrorText
                                return@DuaButton
                            }
                            if (trimmed.any { it == '\r' || it == '\n' }) {
                                validationError = invalidErrorText
                                return@DuaButton
                            }
                            tokenActionBusy = true
                            scope.launch {
                                try {
                                    val saved = TokenStore.saveEncryptedToken(context, trimmed)
                                    if (saved == null) {
                                        validationError = emptyErrorText
                                    } else {
                                        tokenInputState.clearText()
                                        validationError = null
                                        onAuthenticated()
                                    }
                                } catch (e: CancellationException) {
                                    throw e
                                } finally {
                                    tokenActionBusy = false
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .sizeIn(minHeight = 48.dp)
                            .testTag("login_submit_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(spacing.xs))
                        Text(
                            text = stringResource(R.string.login_token_save_action),
                            style = DuaGenAITextStyles.button,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        DuaButton(
                            variant = DuaButtonVariant.Outline,
                            onClick = {
                                scope.launch {
                                    val clipData = clipboard.getClipEntry()?.clipData
                                    val clipText = if (clipData != null && clipData.itemCount > 0) {
                                        clipData.getItemAt(0)?.text?.toString().orEmpty()
                                    } else {
                                        ""
                                    }
                                    if (clipText.isNotEmpty()) {
                                        tokenInputState.setTextAndPlaceCursorAtEnd(clipText)
                                        validationError = null
                                    }
                                }
                            },
                            modifier = Modifier
                                .sizeIn(minHeight = 48.dp)
                                .testTag("login_paste_token_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ContentPaste,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(spacing.xs))
                            Text(
                                text = stringResource(R.string.login_token_paste),
                                style = DuaGenAITextStyles.button,
                            )
                        }

                        if (tokenInputState.text.isNotEmpty()) {
                            DuaTextButton(
                                onClick = {
                                    tokenInputState.clearText()
                                    validationError = null
                                },
                                modifier = Modifier
                                    .sizeIn(minHeight = 48.dp)
                                    .testTag("login_clear_field_button"),
                            ) {
                                Text(
                                    text = stringResource(R.string.login_token_clear_field),
                                    style = DuaGenAITextStyles.button,
                                )
                            }
                        }
                    }

                    Text(
                        text = stringResource(R.string.login_token_helper),
                        style = DuaGenAITextStyles.snippet,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Text(
                        text = stringResource(R.string.login_status_section),
                        style = DuaGenAITextStyles.eyebrow,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.semantics { heading() },
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface, TeamilyShapes.md)
                            .padding(spacing.md)
                            .testTag("login_status_card"),
                        verticalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        ) {
                            Icon(
                                imageVector = if (storedEncryptedToken != null) {
                                    Icons.Outlined.CheckCircle
                                } else {
                                    Icons.Outlined.Lock
                                },
                                contentDescription = null,
                                tint = if (storedEncryptedToken != null) {
                                    teamilyPalette().accentText
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = if (storedEncryptedToken != null) {
                                        stringResource(R.string.login_status_active)
                                    } else {
                                        stringResource(R.string.login_status_inactive)
                                    },
                                    style = DuaGenAITextStyles.rowTitle,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = stringResource(R.string.login_status_scheme),
                                    style = DuaGenAITextStyles.snippet,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        if (storedEncryptedToken != null) {
                            Text(
                                text = stringResource(
                                    R.string.login_status_header_preview,
                                    maskBearerToken(storedEncryptedToken),
                                ),
                                style = DuaGenAITextStyles.meta,
                                color = teamilyPalette().accentText,
                                modifier = Modifier.testTag("login_masked_header_preview"),
                            )

                            DuaButton(
                                variant = DuaButtonVariant.Outline,
                                enabled = !tokenActionBusy,
                                onClick = {
                                    if (tokenActionBusy) return@DuaButton
                                    tokenActionBusy = true
                                    scope.launch {
                                        try {
                                            TokenStore.clearEncryptedToken(context)
                                        } catch (e: CancellationException) {
                                            throw e
                                        } finally {
                                            tokenActionBusy = false
                                        }
                                        snackbarHostState.currentSnackbarData?.dismiss()
                                        snackbarHostState.showSnackbar(clearedToastText)
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .sizeIn(minHeight = 48.dp)
                                    .testTag("login_clear_token_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Delete,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(spacing.xs))
                                Text(
                                    text = stringResource(R.string.login_clear_stored_token),
                                    style = DuaGenAITextStyles.button,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEmailDialog) {
        AccountSignInDialog(
            accountDataSource = accountDataSource,
            onDismiss = {
                showEmailDialog = false
                if (TokenStore.isSignedIn) {
                    onAuthenticated()
                }
            },
        )
    }
}

/**
 * Google sign-in, shared by [LoginScreen] and [AccountSignInDialog]. The returned call reports
 * a failure message, or null when the user cancelled; [onSignedIn] runs on success.
 */
@Composable
private fun rememberGoogleSignIn(
    accountDataSource: RemoteAccountDataSource,
    onSignedIn: () -> Unit,
): ((String?) -> Unit) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val noConnectionText = stringResource(R.string.sign_in_no_connection)
    val googleFailedText = stringResource(R.string.sign_in_google_failed)
    val googleNotConfiguredText = stringResource(R.string.sign_in_google_not_configured)
    val googleNoAccountText = stringResource(R.string.sign_in_google_no_account)
    return { onResult ->
        scope.launch {
            try {
                val google = GoogleSignIn.requestIdToken(context)
                val token = accountDataSource.googleSignIn(google.idToken, google.rawNonce)
                TokenStore.saveEncryptedToken(context, token)
                // Google sign-in: the Google picture becomes the profile photo and keeps
                // syncing (see SettingsViewModel.refreshGooglePhoto) until a photo or look is chosen.
                val photoUrl = google.photoUrl
                if (photoUrl != null) {
                    val store = SettingsStore(context.applicationContext)
                    GoogleSignIn.downloadPhoto(photoUrl)?.let {
                        store.saveProfilePhoto(it)
                        store.setGooglePhotoUrl(photoUrl)
                    }
                }
                onSignedIn()
            } catch (e: CancellationException) {
                throw e
            } catch (e: GoogleSignInException.Cancelled) {
                onResult(null)
            } catch (e: GoogleSignInException.NoAccount) {
                onResult(googleNoAccountText)
            } catch (e: GoogleSignInException.NotConfigured) {
                onResult(googleNotConfiguredText)
            } catch (e: GoogleSignInException) {
                onResult(googleFailedText)
            } catch (e: ApiError) {
                onResult(e.userMessage)
            } catch (_: Exception) {
                onResult(noConnectionText)
            }
        }
    }
}

/**
 * THE sign-in: email and password against [RemoteAccountDataSource.emailLogin].
 *
 * Settings → Sign in is the one sign-in path. It closes itself after a
 * successful login.
 */
@Composable
internal fun AccountSignInDialog(
    accountDataSource: RemoteAccountDataSource,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val noConnectionText = stringResource(R.string.sign_in_no_connection)
    val resetSentText = stringResource(R.string.sign_in_reset_sent)
    val resetFailedText = stringResource(R.string.sign_in_reset_failed)
    SignInDialog(
        onDismiss = onDismiss,
        onGoogle = rememberGoogleSignIn(accountDataSource, onSignedIn = onDismiss),
        onSubmit = { email, password, onResult ->
            scope.launch {
                try {
                    val token = accountDataSource.emailLogin(email, password)
                    TokenStore.saveEncryptedToken(context, token)
                    onDismiss()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: ApiError) {
                    onResult(e.userMessage)
                } catch (_: Exception) {
                    onResult(noConnectionText)
                }
            }
        },
        onResetPassword = { email, onSuccess, onFailure ->
            scope.launch {
                try {
                    accountDataSource.resetPassword(email)
                    onSuccess(resetSentText)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: ApiError) {
                    onFailure(e.userMessage)
                } catch (_: Exception) {
                    onFailure(resetFailedText)
                }
            }
        },
    )
}

private val SignInEmailPattern = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")

internal fun isValidSignInEmail(email: String): Boolean {
    val trimmed = email.trim()
    return trimmed.isNotEmpty() && SignInEmailPattern.matches(trimmed)
}

/**
 * Email and password for [RemoteAccountDataSource.emailLogin].
 *
 * [onSubmit] reports a failure message, or null once the call has succeeded.
 * The dialog closes itself only after success so a refused password stays on
 * screen with the reason.
 */
@Composable
internal fun SignInDialogFields(
    email: String,
    onEmailChange: (String) -> Unit,
    password: String,
    onPasswordChange: (String) -> Unit,
    error: String?,
    infoMessage: String?,
    busy: Boolean,
    emailError: String? = null,
    googleBusy: Boolean = false,
    onSubmit: (() -> Unit)? = null,
    onGoogle: (() -> Unit)? = null,
    onResetPassword: (() -> Unit)? = null,
) {
    val spacing = LocalDuaGenAISpacing.current
    var showPassword by rememberSaveable { mutableStateOf(false) }
    val passwordFocusRequester = remember { FocusRequester() }
    val passwordState = rememberTextFieldState(initialText = password)
    val currentPassword by rememberUpdatedState(password)
    val currentOnPasswordChange by rememberUpdatedState(onPasswordChange)
    var lastEmittedPassword by remember { mutableStateOf(password) }
    LaunchedEffect(password) {
        if (password != lastEmittedPassword && passwordState.text.toString() != password) {
            passwordState.setTextAndPlaceCursorAtEnd(password)
        }
        lastEmittedPassword = password
    }
    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
        DuaTextField(
            value = email,
            onValueChange = onEmailChange,
            modifier = Modifier.fillMaxWidth().testTag("sign_in_email_input"),
            enabled = !busy,
            singleLine = true,
            isError = emailError != null || error != null,
            errorText = emailError,
            errorTestTag = "sign_in_email_error",
            isRequired = true,
            label = { Text(stringResource(R.string.sign_in_email_label)) },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next,
            ),
            keyboardActions = KeyboardActions(
                onNext = { passwordFocusRequester.requestFocus() },
            ),
        )
        DuaSecureTextField(
            state = passwordState,
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(passwordFocusRequester)
                .testTag("sign_in_password_input"),
            enabled = !busy,
            errorText = error,
            errorTestTag = "sign_in_error",
            isRequired = true,
            label = { Text(stringResource(R.string.sign_in_password_label)) },
            inputTransformation = InputTransformation {
                val newText = asCharSequence().toString()
                lastEmittedPassword = newText
                if (newText != currentPassword) {
                    currentOnPasswordChange(newText)
                }
            },
            textObfuscationMode = if (showPassword) {
                TextObfuscationMode.Visible
            } else {
                TextObfuscationMode.Hidden
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done,
            ),
            onKeyboardAction = {
                if (!busy && email.isNotBlank() && password.isNotEmpty()) {
                    onSubmit?.invoke()
                }
            },
            trailingIcon = {
                IconButton(
                    onClick = { showPassword = !showPassword },
                    enabled = !busy,
                    modifier = Modifier
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("sign_in_password_visibility_toggle"),
                ) {
                    Icon(
                        imageVector = if (showPassword) {
                            Icons.Outlined.VisibilityOff
                        } else {
                            Icons.Outlined.Visibility
                        },
                        contentDescription = stringResource(
                            if (showPassword) {
                                R.string.sign_in_password_hide_cd
                            } else {
                                R.string.sign_in_password_show_cd
                            },
                        ),
                    )
                }
            },
        )
        if (onGoogle != null) {
            OutlinedButton(
                onClick = onGoogle,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().testTag("sign_in_google"),
            ) {
                if (googleBusy) {
                    DuaLoadingIndicator(
                        contentDescription = stringResource(R.string.sign_in_busy),
                        modifier = Modifier
                            .size(18.dp)
                            .testTag("sign_in_google_loading"),
                        color = teamilyPalette().accentText,
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(spacing.sm))
                    Text(stringResource(R.string.sign_in_busy))
                } else {
                    Text(stringResource(R.string.sign_in_google))
                }
            }
        }
        if (onResetPassword != null && email.isNotBlank()) {
            DuaTextButton(
                onClick = onResetPassword,
                enabled = !busy,
                modifier = Modifier
                    .align(Alignment.End)
                    .testTag("sign_in_forgot_password"),
            ) {
                Text(stringResource(R.string.sign_in_forgot_password), style = DuaGenAITextStyles.meta)
            }
        }
        if (infoMessage != null) {
            DuaStatusMessage(
                text = infoMessage,
                style = DuaGenAITextStyles.meta,
                color = teamilyPalette().accentText,
                liveRegionMode = LiveRegionMode.Polite,
                modifier = Modifier.testTag("sign_in_info_message"),
            )
        }
    }
}

@Composable
internal fun SignInDialog(
    onDismiss: () -> Unit,
    onSubmit: (email: String, password: String, onResult: (String?) -> Unit) -> Unit,
    onResetPassword: ((email: String, onSuccess: (String) -> Unit, onFailure: (String) -> Unit) -> Unit)? = null,
    /**
     * Google sign-in reports a failure message, or null on success or when the
     * user cancelled. Null hides the button.
     */
    onGoogle: (((String?) -> Unit) -> Unit)? = null,
) {
    SignInDialogHost(
        onDismiss = onDismiss,
        onSubmit = onSubmit,
        onResetPassword = onResetPassword,
        onGoogle = onGoogle,
    ) { busy, title, text, confirmButton, dismissButton ->
        DuaAlertDialog(
            onDismissRequest = { if (!busy) onDismiss() },
            title = title,
            text = text,
            confirmButton = confirmButton,
            dismissButton = dismissButton,
        )
    }
}

@Composable
internal fun SignInDialogHost(
    onDismiss: () -> Unit,
    onSubmit: (email: String, password: String, onResult: (String?) -> Unit) -> Unit,
    onResetPassword: ((email: String, onSuccess: (String) -> Unit, onFailure: (String) -> Unit) -> Unit)? = null,
    onGoogle: (((String?) -> Unit) -> Unit)? = null,
    container: @Composable (
        busy: Boolean,
        title: @Composable () -> Unit,
        text: @Composable () -> Unit,
        confirmButton: @Composable () -> Unit,
        dismissButton: @Composable () -> Unit,
    ) -> Unit,
) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var emailError by rememberSaveable { mutableStateOf<String?>(null) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var infoMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var googleBusy by remember { mutableStateOf(false) }
    val invalidEmailText = stringResource(R.string.sign_in_email_invalid)

    val submitCredentials = {
        if (!busy && email.isNotBlank() && password.isNotEmpty()) {
            val trimmedEmail = email.trim()
            if (!isValidSignInEmail(trimmedEmail)) {
                emailError = invalidEmailText
                error = null
                infoMessage = null
            } else {
                busy = true
                googleBusy = false
                emailError = null
                error = null
                infoMessage = null
                onSubmit(trimmedEmail, password) { failure ->
                    busy = false
                    error = failure
                }
            }
        }
    }

    container(
        busy,
        { Text(stringResource(R.string.sign_in_title)) },
        {
            SignInDialogFields(
                email = email,
                onEmailChange = {
                    email = it
                    emailError = null
                    error = null
                    infoMessage = null
                },
                password = password,
                onPasswordChange = {
                    password = it
                    emailError = null
                    error = null
                    infoMessage = null
                },
                error = error,
                infoMessage = infoMessage,
                busy = busy,
                emailError = emailError,
                googleBusy = googleBusy,
                onSubmit = submitCredentials,
                onGoogle = onGoogle?.let { googleAction ->
                    {
                        busy = true
                        googleBusy = true
                        emailError = null
                        error = null
                        infoMessage = null
                        googleAction { failure ->
                            busy = false
                            googleBusy = false
                            error = failure
                        }
                    }
                },
                onResetPassword = onResetPassword?.let { resetAction ->
                    {
                        val trimmedEmail = email.trim()
                        if (!isValidSignInEmail(trimmedEmail)) {
                            emailError = invalidEmailText
                            error = null
                            infoMessage = null
                        } else {
                            busy = true
                            googleBusy = false
                            emailError = null
                            error = null
                            infoMessage = null
                            resetAction(
                                trimmedEmail,
                                { successMessage ->
                                    busy = false
                                    infoMessage = successMessage
                                },
                                { failureMessage ->
                                    busy = false
                                    error = failureMessage
                                },
                            )
                        }
                    }
                },
            )
        },
        {
            DuaButton(
                enabled = !busy && email.isNotBlank() && password.isNotEmpty(),
                onClick = submitCredentials,
                modifier = Modifier.testTag("sign_in_confirm"),
            ) {
                Text(stringResource(if (busy) R.string.sign_in_busy else R.string.sign_in_title))
            }
        },
        {
            DuaButton(variant = DuaButtonVariant.Outline, enabled = !busy, onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Preview(name = "Login — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun LoginLight() = DuaGenAITheme(darkTheme = false) { LoginScreen() }

@Preview(name = "Login — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun LoginDark() = DuaGenAITheme(darkTheme = true) { LoginScreen() }
