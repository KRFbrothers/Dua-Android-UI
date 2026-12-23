package ai.duagenai.design.feature.settings.ui

import ai.duagenai.design.core.ui.DuaAlertDialog
import ai.duagenai.design.core.ui.DuaDivider
import ai.duagenai.design.core.ui.DuaStatusMessage
import ai.duagenai.design.core.ui.DuaTextField
import androidx.compose.ui.semantics.LiveRegionMode
import ai.duagenai.design.core.data.RemoteAccountDataSource
import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.core.designsystem.DuagenAIShapeTokens
import ai.duagenai.design.core.designsystem.frostedChromeShadow
import ai.duagenai.design.core.designsystem.frostedGlassBorder
import ai.duagenai.design.R
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.statusBarsPadding
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.MaxContentWidth
import ai.duagenai.design.core.designsystem.teamilyPalette
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import ai.duagenai.design.core.ui.DuaAvatar
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaButtonVariant
import androidx.compose.ui.text.style.TextOverflow
import ai.duagenai.design.feature.login.ui.AccountSignInDialog
import ai.duagenai.design.feature.login.ui.LoginScreen
import ai.duagenai.design.core.ui.SettingsRow
import ai.duagenai.design.core.ui.DuaIcons

/* ============================================================================
 *  Settings — the landing page behind Dua home's gear.
 *
 *  Soft atmosphere header (existing tokens, no new bitmap) with a large
 *  round avatar and the profile name (or "Not signed in"). Tapping the
 *  header opens Profile. The directory rows and groups are unchanged;
 *  they sit in a rounded surface sheet under the header. The app bar has
 *  a back arrow and a search icon that focuses the existing search field.
 *
 *  Sign in / Sign out still live here, once.
 * ==========================================================================*/

@OptIn(ExperimentalMaterial3Api::class)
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
     * Fired after Profile & Device → Sign out is confirmed and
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
    onDeleteAccount: (() -> Unit)? = null,
    taskCompletionAlerts: Boolean = true,
    onToggleTaskCompletionAlerts: (Boolean) -> Unit = {},
    autoAgent: Boolean = true,
    onToggleAutoAgent: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    val spacing = LocalDuaGenAISpacing.current
    val sessionToken by TokenStore.state.collectAsStateWithLifecycle()
    val signedIn = sessionToken != null
    val scope = rememberCoroutineScope()
    var showSignIn by rememberSaveable { mutableStateOf(false) }
    var showEmbeddedLogin by rememberSaveable { mutableStateOf(false) }
    var showDeleteAccount by rememberSaveable { mutableStateOf(false) }
    var deleteConfirmationText by rememberSaveable { mutableStateOf("") }
    var deletingAccount by remember { mutableStateOf(false) }
    var deleteAccountError by remember { mutableStateOf<String?>(null) }
    val searchFocus = remember { FocusRequester() }
    val scroll = rememberScrollState()

    if (showEmbeddedLogin) {
        LoginScreen(
            accountDataSource = accountDataSource,
            onBack = { showEmbeddedLogin = false },
            onAuthenticated = { showEmbeddedLogin = false },
        )
        return
    }

    val headerName = displayName.ifBlank { stringResource(R.string.profile_not_signed_in) }
    val openProfileLabel = stringResource(R.string.profile_open)
    val avatarCd = if (photoPath != null) {
        stringResource(R.string.profile_photo_cd)
    } else {
        stringResource(R.string.profile_avatar_cd)
    }

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            // The Back circle, the title beside it and the search circle.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = spacing.lg, vertical = spacing.smd),
                horizontalArrangement = Arrangement.spacedBy(spacing.s12),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SettingsHeaderCircle(
                    icon = DuaIcons.Back,
                    contentDescription = stringResource(R.string.back),
                    onClick = onBack,
                    tag = "settings_back_button",
                )
                Text(
                    text = stringResource(R.string.settings_title),
                    style = DuaGenAITextStyles.innerTitle,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                SettingsHeaderCircle(
                    icon = Icons.Filled.Search,
                    contentDescription = stringResource(R.string.settings_search_action),
                    onClick = { searchFocus.requestFocus() },
                    tag = "settings_header_search_button",
                )
            }
        },
    ) { inner ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = MaxContentWidth)
                    .fillMaxSize()
                    .verticalScroll(scroll),
            ) {
                    Column(
                        modifier = Modifier.padding(
                            horizontal = spacing.gutter,
                            vertical = spacing.md,
                        ),
                        verticalArrangement = Arrangement.spacedBy(spacing.md),
                    ) {
                        // Dua-Duet's identity card: a muted 22dp card with the avatar, the name
                        // and a chevron; the whole card opens Profile.
                        Surface(
                            onClick = onOpenProfile,
                            shape = MaterialTheme.shapes.extraLarge,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_profile_card")
                                .semantics(mergeDescendants = true) {
                                    contentDescription = openProfileLabel
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = spacing.lg, vertical = spacing.s14),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                DuaAvatar(
                                    photoPath = photoPath,
                                    photoVersion = photoVersion,
                                    size = 48.dp,
                                    contentDescription = avatarCd,
                                )
                                Spacer(Modifier.width(spacing.s14))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = headerName,
                                        style = DuaGenAITextStyles.cardTitle,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_edit_profile_subtitle),
                                        style = DuaGenAITextStyles.snippet,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Icon(
                                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }

                        // Dua-Duet's Account group: one muted 22dp card, its rows split by hairlines.
                        SettingsDuetCard(Modifier.testTag("settings_account_card")) {
                            val openTokenLoginAction = {
                                if (onOpenLogin != null) {
                                    onOpenLogin()
                                } else {
                                    showEmbeddedLogin = true
                                }
                            }
                            if (!signedIn) {
                                SettingsRow(
                                    title = stringResource(R.string.settings_sign_in_label),
                                    subtitle = stringResource(R.string.settings_sign_in_subtitle),
                                    icon = Icons.AutoMirrored.Outlined.Login,
                                    onClick = { showSignIn = true },
                                )
                                DuaDivider()
                                SettingsRow(
                                    title = stringResource(R.string.settings_edit_profile_label),
                                    subtitle = stringResource(R.string.settings_edit_profile_subtitle),
                                    icon = Icons.Outlined.Person,
                                    onClick = onOpenProfile,
                                )
                                DuaDivider()
                                SettingsRow(
                                    title = stringResource(R.string.settings_token_login_title),
                                    subtitle = stringResource(R.string.settings_token_login_subtitle),
                                    icon = Icons.Outlined.VpnKey,
                                    onClick = openTokenLoginAction,
                                    modifier = Modifier.testTag("settings_token_login_row"),
                                )
                            } else {
                                SettingsRow(
                                    title = stringResource(R.string.settings_edit_profile_label),
                                    subtitle = stringResource(R.string.settings_edit_profile_subtitle),
                                    icon = Icons.Outlined.Person,
                                    onClick = onOpenProfile,
                                )
                                DuaDivider()
                                SettingsRow(
                                    title = stringResource(R.string.settings_token_login_title),
                                    subtitle = stringResource(R.string.settings_token_manage_subtitle),
                                    icon = Icons.Outlined.VpnKey,
                                    onClick = openTokenLoginAction,
                                    modifier = Modifier.testTag("settings_token_login_row"),
                                )
                                DuaDivider()
                                SettingsRow(
                                    title = stringResource(R.string.settings_delete_account_title),
                                    subtitle = stringResource(R.string.settings_delete_account_subtitle),
                                    icon = Icons.Outlined.Delete,
                                    onClick = {
                                        deleteConfirmationText = ""
                                        deleteAccountError = null
                                        showDeleteAccount = true
                                    },
                                    modifier = Modifier.testTag("settings_delete_account_row"),
                                )
                            }
                        }

                        SettingsDuetCard(Modifier.testTag("settings_about_card")) {
                            Column(modifier = Modifier.padding(horizontal = spacing.lg, vertical = spacing.s14)) {
                                Text(
                                    text = stringResource(R.string.settings_about_app_name),
                                    style = DuaGenAITextStyles.rowTitle,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = stringResource(R.string.settings_about_kit),
                                    style = DuaGenAITextStyles.snippet,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (onReplayOnboarding != null) {
                            SettingsDuetCard {
                                SettingsRow(
                                    title = stringResource(R.string.settings_replay_onboarding_title),
                                    subtitle = stringResource(R.string.settings_replay_onboarding_subtitle),
                                    icon = Icons.Outlined.Info,
                                    onClick = onReplayOnboarding,
                                    modifier = Modifier.testTag("settings_replay_onboarding_row"),
                                )
                            }
                        }

                        SettingsDirectory(
                            themeLabel = themeModeLabel,
                            notificationsLabel = notificationsLabel,
                            onOpenRuntimes = onOpenRuntimes,
                            onOpenSkills = onOpenSkills,
                            onOpenAppearance = onOpenAppearance,
                            onOpenNotifications = onOpenNotifications,
                            signedIn = signedIn,
                            taskCompletionAlerts = taskCompletionAlerts,
                            onToggleTaskCompletionAlerts = onToggleTaskCompletionAlerts,
                            autoAgent = autoAgent,
                            onToggleAutoAgent = onToggleAutoAgent,
                            onSignOut = {
                                if (onPerformSignOut != null) {
                                    onPerformSignOut()
                                } else {
                                    scope.launch {
                                        accountDataSource.logout()
                                        TokenStore.clearEncryptedToken(context)
                                        onSignedOut()
                                    }
                                }
                            },
                            searchFocusRequester = searchFocus,
                        )
                    }
            }
        }
    }

    if (showSignIn) {
        AccountSignInDialog(
            accountDataSource = accountDataSource,
            onDismiss = { showSignIn = false },
        )
    }
    if (showDeleteAccount && signedIn) {
        val deleteFailed = stringResource(R.string.settings_delete_account_failed)
        DuaAlertDialog(
            onDismissRequest = { if (!deletingAccount) showDeleteAccount = false },
            title = { Text(stringResource(R.string.settings_delete_account_confirm_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    Text(
                        text = stringResource(R.string.settings_delete_account_confirm_body),
                        style = DuaGenAITextStyles.snippet,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    DuaTextField(
                        value = deleteConfirmationText,
                        onValueChange = {
                            deleteConfirmationText = it
                            deleteAccountError = null
                        },
                        singleLine = true,
                        enabled = !deletingAccount,
                        label = { Text(stringResource(R.string.settings_delete_account_hint)) },
                        modifier = Modifier.fillMaxWidth().testTag("delete_account_confirm_field"),
                    )
                    deleteAccountError?.let {
                        DuaStatusMessage(
                            text = it,
                            style = DuaGenAITextStyles.meta,
                            color = MaterialTheme.colorScheme.error,
                            liveRegionMode = LiveRegionMode.Assertive,
                        )
                    }
                }
            },
            confirmButton = {
                DuaButton(
                    variant = DuaButtonVariant.Destructive,
                    enabled = !deletingAccount && deleteConfirmationText.trim() == "DELETE MY ACCOUNT",
                    onClick = {
                        if (onDeleteAccount != null) {
                            showDeleteAccount = false
                            onDeleteAccount()
                        } else {
                            deletingAccount = true
                            scope.launch {
                                try {
                                    accountDataSource.deleteAccount()
                                    TokenStore.clearEncryptedToken(context)
                                    showDeleteAccount = false
                                    onSignedOut()
                                } catch (e: kotlinx.coroutines.CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    deleteAccountError = e.message?.takeIf { it.isNotBlank() } ?: deleteFailed
                                } finally {
                                    deletingAccount = false
                                }
                            }
                        }
                    },
                    modifier = Modifier.testTag("delete_account_confirm_button"),
                ) {
                    Text(stringResource(R.string.settings_delete_account_action))
                }
            },
            dismissButton = {
                DuaButton(
                    variant = DuaButtonVariant.Outline,
                    enabled = !deletingAccount,
                    onClick = { showDeleteAccount = false },
                ) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

/** A 48dp frosted sage glass circle in the Settings top row (Dua Warm 5). */
@Composable
private fun SettingsHeaderCircle(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    tag: String,
) {
    val palette = teamilyPalette()
    val sizes = LocalDuaGenAISizes.current
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = palette.bgGlass,
        border = frostedGlassBorder(sizes.strokeThin),
        modifier = Modifier
            .size(sizes.touchTarget)
            .frostedChromeShadow(CircleShape)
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
internal fun SettingsDuetCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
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
