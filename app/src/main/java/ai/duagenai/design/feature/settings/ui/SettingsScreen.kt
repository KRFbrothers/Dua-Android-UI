package ai.duagenai.design.feature.settings.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.auth.SessionWiper
import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.core.data.RemoteAccountDataSource
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuagenAIShapeTokens
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.MaxContentWidth
import ai.duagenai.design.core.designsystem.frostedChromeShadow
import ai.duagenai.design.core.designsystem.frostedGlass
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.ui.DuaAlertDialog
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.DuaIcons
import ai.duagenai.design.core.ui.DuaSearchField
import ai.duagenai.design.core.ui.DuaStatusMessage
import ai.duagenai.design.core.ui.DuaTextField
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/* ============================================================================
 *  Settings — the landing page behind the Sidebar's settings circle.
 *
 *  The owner's "Cards" design (31 Dec 2026): the Back circle, the title and a
 *  search circle over a scrolling page. The profile card is the one way to
 *  Profile; under it [SettingsDirectory] draws every row in groups, with
 *  Sign out and Delete Account last. The search circle swaps the title for
 *  the search field, which looks through every row; Back closes it.
 *
 *  Sign in / Sign out still live here, once.
 * ==========================================================================*/

@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    photoPath: String? = null,
    photoVersion: Long = 0L,
    displayName: String = "",
    accountDataSource: RemoteAccountDataSource = RemoteAccountDataSource(),
    themeModeLabel: String = stringResource(R.string.settings_theme_system_default),
    notificationsLabel: String = stringResource(R.string.notifications_summary, 5, 7),
    onOpenProfile: () -> Unit = {},
    onOpenLogin: (() -> Unit)? = null,
    onBack: () -> Unit = {},
    onOpenRuntimes: () -> Unit = {},
    onOpenSkills: () -> Unit = {},
    onOpenAppearance: () -> Unit = {},
    onOpenNotifications: () -> Unit = {},
    /**
     * Fired after Account → Sign out is confirmed and
     * [RemoteAccountDataSource.logout] has returned (the token is cleared
     * even if the server call fails). The nav host sends the user Home.
     */
    onSignedOut: () -> Unit = {},
    /**
     * When set, the confirmed Sign out control calls this instead of running
     * logout + token clear inline. [SettingsRoute] passes [SettingsViewModel.signOut].
     * Previews and direct tests keep the original inline path via the default.
     */
    onPerformSignOut: (() -> Unit)? = null,
    onReplayOnboarding: (() -> Unit)? = null,
    /** The confirmed Delete Permanently. The dialog stays open while [deletingAccount] and shows [deleteAccountError]. */
    onDeleteAccount: () -> Unit = {},
    deletingAccount: Boolean = false,
    deleteAccountError: String? = null,
    /** Clears [deleteAccountError] when the dialog opens or the confirmation text changes. */
    onClearDeleteAccountError: () -> Unit = {},
    taskCompletionAlerts: Boolean = true,
    onToggleTaskCompletionAlerts: (Boolean) -> Unit = {},
    autoAgent: Boolean = true,
    onToggleAutoAgent: (Boolean) -> Unit = {},
    embeddedLogin: @Composable (onBack: () -> Unit, onAuthenticated: () -> Unit) -> Unit = { _, _ -> },
) {
    val context = LocalContext.current
    val spacing = LocalDuaGenAISpacing.current
    val sessionToken by TokenStore.state.collectAsStateWithLifecycle()
    val signedIn = sessionToken != null
    val scope = rememberCoroutineScope()
    var showEmbeddedLogin by rememberSaveable { mutableStateOf(false) }
    var showDeleteAccount by rememberSaveable { mutableStateOf(false) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    val scroll = rememberScrollState()

    if (showEmbeddedLogin) {
        embeddedLogin(
            { showEmbeddedLogin = false },
            { showEmbeddedLogin = false },
        )
        return
    }

    val closeSearch = {
        searching = false
        query = ""
    }
    BackHandler(enabled = searching, onBack = closeSearch)

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            SettingsTopRow(
                searching = searching,
                query = query,
                onQueryChange = { query = it },
                onOpenSearch = { searching = true },
                onBack = if (searching) closeSearch else onBack,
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
                        .fadeUnderTopRow(MaterialTheme.colorScheme.background)
                        .verticalScroll(scroll)
                        .padding(start = spacing.gutter, end = spacing.gutter, top = spacing.smd, bottom = spacing.xxl),
            ) {
                SettingsDirectory(
                    query = query,
                    displayName = displayName,
                    photoPath = photoPath,
                    photoVersion = photoVersion,
                    themeLabel = themeModeLabel,
                    notificationsLabel = notificationsLabel,
                    onOpenProfile = onOpenProfile,
                    onSignIn = {
                        if (onOpenLogin != null) {
                            onOpenLogin()
                        } else {
                            showEmbeddedLogin = true
                        }
                    },
                    onOpenRuntimes = onOpenRuntimes,
                    onOpenSkills = onOpenSkills,
                    onOpenAppearance = onOpenAppearance,
                    onOpenNotifications = onOpenNotifications,
                    signedIn = signedIn,
                    taskCompletionAlerts = taskCompletionAlerts,
                    onToggleTaskCompletionAlerts = onToggleTaskCompletionAlerts,
                    autoAgent = autoAgent,
                    onToggleAutoAgent = onToggleAutoAgent,
                    onReplayOnboarding = onReplayOnboarding,
                    onSignOut = {
                        if (onPerformSignOut != null) {
                            onPerformSignOut()
                        } else {
                            scope.launch {
                                try {
                                    accountDataSource.logout()
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (_: Exception) {
                                    // Local session and account data are still wiped.
                                }
                                SessionWiper.clearLocalAccountData(context.applicationContext)
                                onSignedOut()
                            }
                        }
                    },
                    onDeleteAccount = {
                        onClearDeleteAccountError()
                        showDeleteAccount = true
                    },
                )
            }
        }
    }

    // Signed out there is no account left to delete, so a finished delete closes its own dialog.
    LaunchedEffect(signedIn) {
        if (!signedIn) showDeleteAccount = false
    }
    if (showDeleteAccount && signedIn) {
        DeleteAccountDialog(
            deleting = deletingAccount,
            error = deleteAccountError,
            onClearError = onClearDeleteAccountError,
            onConfirm = onDeleteAccount,
            onDismiss = { showDeleteAccount = false },
        )
    }
}

/** The Back circle with the title and the search circle, or with the search field while [searching]. */
@Composable
private fun SettingsTopRow(
    searching: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onBack: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = spacing.lg, vertical = spacing.smd),
        horizontalArrangement = Arrangement.spacedBy(spacing.s12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingsHeaderCircle(
            icon = DuaIcons.ArrowLeft,
            contentDescription = stringResource(if (searching) R.string.settings_search_close_cd else R.string.back),
            onClick = onBack,
            tag = "settings_back_button",
        )
        if (searching) {
            val focus = remember { FocusRequester() }
            DuaSearchField(
                query = query,
                onQueryChange = onQueryChange,
                placeholder = stringResource(R.string.settings_search),
                modifier = Modifier.weight(1f),
                inputTestTag = "settings_search_input",
                clearTestTag = "settings_search_clear",
                inputModifier = Modifier.focusRequester(focus),
                outlined = true,
            )
            LaunchedEffect(Unit) { focus.requestFocus() }
        } else {
            Text(
                text = stringResource(R.string.settings_title),
                style = DuaGenAITextStyles.innerTitle,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            SettingsHeaderCircle(
                icon = DuaIcons.Search,
                contentDescription = stringResource(R.string.settings_search_action),
                onClick = onOpenSearch,
                tag = "settings_header_search_button",
            )
        }
    }
}

/** How far the page fades out under the top row; at rest the first card starts below it. */
private val TopRowFade = 8.dp

private fun Modifier.fadeUnderTopRow(canvas: Color): Modifier =
    drawWithContent {
        drawContent()
        val height = TopRowFade.toPx()
        drawRect(
            brush = Brush.verticalGradient(listOf(canvas, canvas.copy(alpha = 0f)), startY = 0f, endY = height),
            size = Size(size.width, height),
        )
    }

/** The words that must be typed before an account can be deleted. The dialog's text names the same words. */
private const val DELETE_ACCOUNT_WORDS = "DELETE MY ACCOUNT"

/** Asks for the typed words, then stays open while the account is deleted, with the reason when it could not be. */
@Composable
private fun DeleteAccountDialog(
    deleting: Boolean,
    error: String?,
    onClearError: () -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    DeleteAccountDialogHost(
        deleting = deleting,
        error = error,
        onClearError = onClearError,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    ) { title, text, confirmButton, dismissButton ->
        DuaAlertDialog(
            onDismissRequest = { if (!deleting) onDismiss() },
            title = title,
            text = text,
            confirmButton = confirmButton,
            dismissButton = dismissButton,
        )
    }
}

/**
 * Everything in the delete dialog but its window. A text field inside a dialog window never goes idle
 * under Robolectric, so tests give their own [container], as they do for the sign-in dialog.
 */
@Composable
internal fun DeleteAccountDialogHost(
    deleting: Boolean,
    error: String?,
    onClearError: () -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    container: @Composable (
        title: @Composable () -> Unit,
        text: @Composable () -> Unit,
        confirmButton: @Composable () -> Unit,
        dismissButton: @Composable () -> Unit,
    ) -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val buttonHeight = Modifier.heightIn(min = LocalDuaGenAISizes.current.touchTarget)
    var typed by rememberSaveable { mutableStateOf("") }
    container(
        { Text(stringResource(R.string.settings_delete_account_confirm_title)) },
        {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(spacing.smd),
            ) {
                Text(
                    text = stringResource(R.string.settings_delete_account_confirm_body),
                    style = DuaGenAITextStyles.supportingText,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                DuaTextField(
                    value = typed,
                    onValueChange = {
                        typed = it
                        if (error != null) onClearError()
                    },
                    singleLine = true,
                    enabled = !deleting,
                    isError = error != null,
                    label = { Text(stringResource(R.string.settings_delete_account_hint)) },
                    modifier = Modifier.fillMaxWidth().testTag("delete_account_confirm_field"),
                )
                if (error != null) {
                    DuaStatusMessage(
                        text = error,
                        style = DuaGenAITextStyles.supportingText,
                        color = MaterialTheme.colorScheme.error,
                        liveRegionMode = LiveRegionMode.Assertive,
                    )
                }
            }
        },
        {
            DuaButton(
                variant = DuaButtonVariant.Destructive,
                enabled = !deleting && typed.trim() == DELETE_ACCOUNT_WORDS,
                onClick = onConfirm,
                modifier = buttonHeight.testTag("delete_account_confirm_button"),
            ) {
                Text(
                    stringResource(
                        if (deleting) {
                            R.string.settings_delete_account_deleting
                        } else {
                            R.string.settings_delete_account_action
                        },
                    ),
                )
            }
        },
        {
            DuaButton(
                variant = DuaButtonVariant.Outline,
                enabled = !deleting,
                onClick = onDismiss,
                modifier = buttonHeight,
            ) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

/** A 48dp frosted sage glass circle in the Settings top row (Dua Warm 5). */
@Composable
private fun SettingsHeaderCircle(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    tag: String,
) {
    val sizes = LocalDuaGenAISizes.current
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Color.Transparent,
        modifier =
            Modifier
                .size(sizes.touchTarget)
                .frostedChromeShadow(CircleShape)
                .frostedGlass(CircleShape)
                .testTag(tag)
                .semantics { this.contentDescription = contentDescription },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
        }
    }
}

/** Dua Warm 5 Settings group card: 20dp surfaceVariant card with 1dp hairline border. */
@Composable
internal fun SettingsDuetCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val palette = teamilyPalette()
    Surface(
        shape = DuagenAIShapeTokens.card,
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(LocalDuaGenAISizes.current.strokeThin, palette.border),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column { content() }
    }
}
