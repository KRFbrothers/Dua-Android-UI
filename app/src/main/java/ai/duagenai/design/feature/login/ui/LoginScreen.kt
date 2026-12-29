package ai.duagenai.design.feature.login.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.auth.GoogleIdTokenResult
import ai.duagenai.design.core.auth.GoogleSignIn
import ai.duagenai.design.core.data.RemoteAccountDataSource
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.MaxContentWidth
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.ui.DuaAlertDialog
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.DuaIcons
import ai.duagenai.design.core.ui.DuaLoadingIndicator
import ai.duagenai.design.core.ui.DuaMark
import ai.duagenai.design.core.ui.DuaSecureTextField
import ai.duagenai.design.core.ui.DuaStatusMessage
import ai.duagenai.design.core.ui.DuaSubScreenTopBar
import ai.duagenai.design.core.ui.DuaTextButton
import ai.duagenai.design.core.ui.DuaTextField
import android.app.Application
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/**
 * The sign-in screen: feeds [LoginScreen] and the email dialog from [LoginViewModel]. Google's account
 * sheet needs the Activity, so [requestGoogleToken] runs here and only its result goes to the view model.
 */
@Composable
fun LoginRoute(
    modifier: Modifier = Modifier,
    accountDataSource: RemoteAccountDataSource = RemoteAccountDataSource(),
    onBack: () -> Unit = {},
    onAuthenticated: () -> Unit = {},
    requestGoogleToken: suspend (Context) -> GoogleIdTokenResult = GoogleSignIn::requestIdToken,
) {
    val context = LocalContext.current
    val viewModel: LoginViewModel =
        viewModel {
            LoginViewModel(context.applicationContext as Application, accountDataSource)
        }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOnAuthenticated by rememberUpdatedState(onAuthenticated)
    // The token and the password are never put in the saved state, which Android keeps outside the app.
    val tokenInputState = remember { TextFieldState() }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showEmailDialog by rememberSaveable { mutableStateOf(false) }
    val clearedToastText = stringResource(R.string.login_token_cleared_toast)

    LaunchedEffect(uiState.done) {
        if (uiState.done) {
            viewModel.doneTaken()
            showEmailDialog = false
            tokenInputState.clearText()
            currentOnAuthenticated()
        }
    }
    LaunchedEffect(uiState.tokenCleared) {
        if (uiState.tokenCleared) {
            viewModel.tokenClearedShown()
            scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(clearedToastText)
            }
        }
    }
    val signInWithGoogle: () -> Unit = {
        if (viewModel.startGoogle()) {
            scope.launch {
                try {
                    viewModel.signInWithGoogle(requestGoogleToken(context))
                } catch (e: CancellationException) {
                    viewModel.googleStopped(null)
                    throw e
                } catch (e: Exception) {
                    viewModel.googleStopped(e)
                }
            }
        }
    }

    LoginScreen(
        // While the email dialog is open, its messages are shown there.
        uiState = if (showEmailDialog) uiState.copy(error = null) else uiState,
        modifier = modifier,
        tokenInputState = tokenInputState,
        snackbarHostState = snackbarHostState,
        onBack = {
            viewModel.leave()
            onBack()
        },
        onGoogle = signInWithGoogle,
        onEmail = {
            viewModel.clearMessages()
            showEmailDialog = true
        },
        onTokenEdited = viewModel::tokenEdited,
        onSaveToken = viewModel::saveToken,
        onClearToken = viewModel::clearToken,
    )

    if (showEmailDialog) {
        AccountSignInDialog(
            uiState = uiState,
            onDismiss = {
                viewModel.clearMessages()
                showEmailDialog = false
                if (uiState.isSignedIn) onAuthenticated()
            },
            onSubmit = viewModel::signInWithEmail,
            onResetPassword = viewModel::resetPassword,
            onGoogle = signInWithGoogle,
            onEdited = viewModel::clearMessages,
        )
    }
}

/**
 * The sign-in screen as it looks for [uiState]: Google, email, and the developer token under Advanced.
 * It stores nothing and calls no server.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    modifier: Modifier = Modifier,
    uiState: LoginUiState = LoginUiState(),
    tokenInputState: TextFieldState = remember { TextFieldState() },
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onBack: () -> Unit = {},
    onGoogle: () -> Unit = {},
    onEmail: () -> Unit = {},
    onTokenEdited: () -> Unit = {},
    onSaveToken: (String) -> Unit = {},
    onClearToken: () -> Unit = {},
) {
    val clipboard = LocalClipboard.current
    val spacing = LocalDuaGenAISpacing.current
    val currentOnTokenEdited by rememberUpdatedState(onTokenEdited)
    var showTokenPlaintext by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(tokenInputState) {
        snapshotFlow { tokenInputState.text.toString() }
            .drop(1)
            .collect { currentOnTokenEdited() }
    }
    var advancedOpen by rememberSaveable { mutableStateOf(false) }
    val googleBusy = uiState.work == SignInWork.Google
    val scope = rememberCoroutineScope()
    val scroll = rememberScrollState()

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
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(inner)
                    .consumeWindowInsets(inner)
                    .imePadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier =
                    Modifier
                        .widthIn(max = MaxContentWidth)
                        .fillMaxSize()
                        .verticalScroll(scroll),
            ) {
                // The mark on a green tile, the title and line, then Google and email. The
                // developer token waits under Advanced.
                Column(
                    modifier =
                        Modifier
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
                            modifier =
                                Modifier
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
                            onClick = onGoogle,
                            enabled = !googleBusy,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .testTag("login_google_button"),
                        ) {
                            if (googleBusy) {
                                DuaLoadingIndicator(
                                    contentDescription = stringResource(R.string.sign_in_busy),
                                    modifier =
                                        Modifier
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
                            onClick = onEmail,
                            modifier =
                                Modifier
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
                        val googleFailure = uiState.error?.asString()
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
                                imageVector = if (advancedOpen) DuaIcons.ChevronDown else DuaIcons.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                // The developer token: a muted 22dp card, shown under Advanced.
                if (advancedOpen) {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(
                                    horizontal = spacing.gutter,
                                    vertical = spacing.md,
                                ).clip(MaterialTheme.shapes.extraLarge)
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
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .testTag("login_token_input"),
                            errorText = uiState.tokenError?.asString(),
                            errorTestTag = "login_error_text",
                            isRequired = true,
                            textObfuscationMode =
                                if (showTokenPlaintext) {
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
                                    imageVector = DuaIcons.KeyRound,
                                    contentDescription = null,
                                )
                            },
                            trailingIcon = {
                                IconButton(
                                    onClick = { showTokenPlaintext = !showTokenPlaintext },
                                    modifier =
                                        Modifier
                                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                            .testTag("login_token_visibility_toggle"),
                                ) {
                                    Icon(
                                        imageVector =
                                            if (showTokenPlaintext) {
                                                DuaIcons.EyeOff
                                            } else {
                                                DuaIcons.Eye
                                            },
                                        contentDescription =
                                            if (showTokenPlaintext) {
                                                stringResource(R.string.login_token_hide_cd)
                                            } else {
                                                stringResource(R.string.login_token_show_cd)
                                            },
                                    )
                                }
                            },
                        )

                        DuaButton(
                            enabled = !uiState.tokenBusy,
                            onClick = { onSaveToken(tokenInputState.text.toString()) },
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .sizeIn(minHeight = 48.dp)
                                    .testTag("login_submit_button"),
                        ) {
                            Icon(
                                imageVector = DuaIcons.Lock,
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
                                        val clipText =
                                            if (clipData != null && clipData.itemCount > 0) {
                                                clipData
                                                    .getItemAt(0)
                                                    ?.text
                                                    ?.toString()
                                                    .orEmpty()
                                            } else {
                                                ""
                                            }
                                        if (clipText.isNotEmpty()) {
                                            tokenInputState.setTextAndPlaceCursorAtEnd(clipText)
                                            onTokenEdited()
                                        }
                                    }
                                },
                                modifier =
                                    Modifier
                                        .sizeIn(minHeight = 48.dp)
                                        .testTag("login_paste_token_button"),
                            ) {
                                Icon(
                                    imageVector = DuaIcons.ClipboardPaste,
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
                                        onTokenEdited()
                                    },
                                    modifier =
                                        Modifier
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
                            modifier =
                                Modifier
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
                                    imageVector =
                                        if (uiState.tokenPreview != null) {
                                            DuaIcons.CheckCircle2
                                        } else {
                                            DuaIcons.Lock
                                        },
                                    contentDescription = null,
                                    tint =
                                        if (uiState.tokenPreview != null) {
                                            teamilyPalette().accentText
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text =
                                            if (uiState.tokenPreview != null) {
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

                            if (uiState.tokenPreview != null) {
                                Text(
                                    text =
                                        stringResource(
                                            R.string.login_status_header_preview,
                                            uiState.tokenPreview,
                                        ),
                                    style = DuaGenAITextStyles.meta,
                                    color = teamilyPalette().accentText,
                                    modifier = Modifier.testTag("login_masked_header_preview"),
                                )

                                DuaButton(
                                    variant = DuaButtonVariant.Outline,
                                    enabled = !uiState.tokenBusy,
                                    onClick = onClearToken,
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .sizeIn(minHeight = 48.dp)
                                            .testTag("login_clear_token_button"),
                                ) {
                                    Icon(
                                        imageVector = DuaIcons.Trash2,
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
    }
}

/**
 * THE sign-in with email and password, with Google beside it. A refused password stays on screen
 * with the reason; [LoginRoute] closes the dialog after a sign-in.
 */
@Composable
internal fun AccountSignInDialog(
    uiState: LoginUiState,
    onDismiss: () -> Unit,
    onSubmit: (email: String, password: String) -> Unit,
    onResetPassword: (email: String) -> Unit,
    onGoogle: () -> Unit,
    onEdited: () -> Unit,
) {
    SignInDialogHost(
        onDismiss = onDismiss,
        onSubmit = onSubmit,
        busy = uiState.work != null,
        googleBusy = uiState.work == SignInWork.Google,
        error = uiState.error?.asString(),
        infoMessage = uiState.info?.asString(),
        onEdited = onEdited,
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

private val SignInEmailPattern = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")

internal fun isValidSignInEmail(email: String): Boolean {
    val trimmed = email.trim()
    return trimmed.isNotEmpty() && SignInEmailPattern.matches(trimmed)
}

/** The email and password fields, with Google and "Forgot password?" under them. */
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
    val passwordState = remember { TextFieldState(password) }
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
            keyboardOptions =
                KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next,
                ),
            keyboardActions =
                KeyboardActions(
                    onNext = { passwordFocusRequester.requestFocus() },
                ),
        )
        DuaSecureTextField(
            state = passwordState,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .focusRequester(passwordFocusRequester)
                    .testTag("sign_in_password_input"),
            enabled = !busy,
            errorText = error,
            errorTestTag = "sign_in_error",
            isRequired = true,
            label = { Text(stringResource(R.string.sign_in_password_label)) },
            inputTransformation =
                InputTransformation {
                    val newText = asCharSequence().toString()
                    lastEmittedPassword = newText
                    if (newText != currentPassword) {
                        currentOnPasswordChange(newText)
                    }
                },
            textObfuscationMode =
                if (showPassword) {
                    TextObfuscationMode.Visible
                } else {
                    TextObfuscationMode.Hidden
                },
            keyboardOptions =
                KeyboardOptions(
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
                    modifier =
                        Modifier
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("sign_in_password_visibility_toggle"),
                ) {
                    Icon(
                        imageVector =
                            if (showPassword) {
                                DuaIcons.EyeOff
                            } else {
                                DuaIcons.Eye
                            },
                        contentDescription =
                            stringResource(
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
                        modifier =
                            Modifier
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
                modifier =
                    Modifier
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

/**
 * The email dialog without its window. It checks the email's form itself; [busy], [error] and
 * [infoMessage] come from the caller, and [onEdited] says that they are out of date.
 */
@Composable
internal fun SignInDialogHost(
    onDismiss: () -> Unit,
    onSubmit: (email: String, password: String) -> Unit,
    busy: Boolean,
    googleBusy: Boolean,
    error: String?,
    infoMessage: String?,
    onEdited: () -> Unit,
    onResetPassword: ((email: String) -> Unit)? = null,
    onGoogle: (() -> Unit)? = null,
    container: @Composable (
        busy: Boolean,
        title: @Composable () -> Unit,
        text: @Composable () -> Unit,
        confirmButton: @Composable () -> Unit,
        dismissButton: @Composable () -> Unit,
    ) -> Unit,
) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var emailError by rememberSaveable { mutableStateOf<String?>(null) }
    val invalidEmailText = stringResource(R.string.sign_in_email_invalid)

    val submitCredentials = {
        if (!busy && email.isNotBlank() && password.isNotEmpty()) {
            val trimmedEmail = email.trim()
            if (!isValidSignInEmail(trimmedEmail)) {
                emailError = invalidEmailText
                onEdited()
            } else {
                emailError = null
                onSubmit(trimmedEmail, password)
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
                    onEdited()
                },
                password = password,
                onPasswordChange = {
                    password = it
                    emailError = null
                    onEdited()
                },
                error = error,
                infoMessage = infoMessage,
                busy = busy,
                emailError = emailError,
                googleBusy = googleBusy,
                onSubmit = submitCredentials,
                onGoogle =
                    onGoogle?.let { googleAction ->
                        {
                            emailError = null
                            googleAction()
                        }
                    },
                onResetPassword =
                    onResetPassword?.let { resetAction ->
                        {
                            val trimmedEmail = email.trim()
                            if (!isValidSignInEmail(trimmedEmail)) {
                                emailError = invalidEmailText
                                onEdited()
                            } else {
                                emailError = null
                                resetAction(trimmedEmail)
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
