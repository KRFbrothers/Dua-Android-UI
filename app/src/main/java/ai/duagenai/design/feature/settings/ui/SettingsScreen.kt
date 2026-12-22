package ai.duagenai.design.feature.settings.ui

import ai.duagenai.design.core.ui.DuaSheet
import ai.duagenai.design.core.ui.DuaAlertDialog
import ai.duagenai.design.core.ui.DuaDivider
import ai.duagenai.design.core.ui.DuaTextField
import ai.duagenai.design.DuaGenAIApplication
import ai.duagenai.design.core.notifications.DuaNotificationManager
import ai.duagenai.design.core.data.RemoteAccountDataSource
import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.core.common.DuaFeatures
import ai.duagenai.design.core.designsystem.DuagenAIShapeTokens
import ai.duagenai.design.core.designsystem.frostedChromeShadow
import ai.duagenai.design.core.designsystem.frostedGlassBorder

import ai.duagenai.design.R
import android.Manifest
import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.statusBarsPadding
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import androidx.compose.ui.semantics.heading
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ai.duagenai.design.core.designsystem.DemoBadge
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.MaxContentWidth
import ai.duagenai.design.core.designsystem.teamilyPalette
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import ai.duagenai.design.core.ui.DuaAvatar
import ai.duagenai.design.core.ui.DuaSwitchRow
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.DuaCard
import ai.duagenai.design.core.ui.DuaSubScreenTopBar
import ai.duagenai.design.core.ui.rememberDuaHaptics
import androidx.compose.ui.text.style.TextOverflow
import ai.duagenai.design.feature.login.ui.AccountSignInDialog
import ai.duagenai.design.feature.login.ui.LoginScreen
import ai.duagenai.design.core.ui.SegmentedItemPosition
import ai.duagenai.design.core.ui.SettingsRow
import ai.duagenai.design.core.model.NotificationSetting
import ai.duagenai.design.core.model.ThemeMode
import ai.duagenai.design.core.model.defaultNotificationState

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

/** The label of the account-edit control (opens Profile). */
const val SETTINGS_EDIT_PROFILE_LABEL = "Edit profile"

/** The label of the sign-in control. */
const val SETTINGS_SIGN_IN_LABEL = "Sign in"

/** The label of the one sign-out control (Settings → Profile & Device). */
const val SETTINGS_SIGN_OUT_LABEL = "Sign out"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    photoPath: String? = null,
    photoVersion: Long = 0L,
    displayName: String = "",
    accountDataSource: RemoteAccountDataSource = RemoteAccountDataSource(),
    connectorSummary: String = "2/5",
    languageLabel: String = "English",
    themeModeLabel: String = "System default",
    storageLabel: String = "3.2 GB of 15 GB",
    notificationsLabel: String = "5 of 7 on",
    onOpenProfile: () -> Unit = {},
    onOpenLogin: (() -> Unit)? = null,
    onBack: () -> Unit = {},
    onOpenConnectors: () -> Unit = {},
    onOpenRuntimes: () -> Unit = {},
    onOpenSkills: () -> Unit = {},
    onOpenLanguage: () -> Unit = {},
    onOpenChannels: () -> Unit = {},
    onOpenAgentApi: () -> Unit = {},
    onOpenAppearance: () -> Unit = {},
    onOpenStorage: () -> Unit = {},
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
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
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
                                    title = SETTINGS_SIGN_IN_LABEL,
                                    subtitle = stringResource(R.string.settings_sign_in_subtitle),
                                    icon = Icons.AutoMirrored.Outlined.Login,
                                    onClick = { showSignIn = true },
                                )
                                DuaDivider()
                                SettingsRow(
                                    title = SETTINGS_EDIT_PROFILE_LABEL,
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
                                    title = SETTINGS_EDIT_PROFILE_LABEL,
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
                            connectorSummary = connectorSummary,
                            languageLabel = languageLabel,
                            themeLabel = themeModeLabel,
                            storageLabel = storageLabel,
                            notificationsLabel = notificationsLabel,
                            onOpenConnectors = onOpenConnectors,
                            onOpenRuntimes = onOpenRuntimes,
                            onOpenSkills = onOpenSkills,
                            onOpenLanguage = onOpenLanguage,
                            onOpenChannels = onOpenChannels,
                            onOpenAgentApi = onOpenAgentApi,
                            onOpenAppearance = onOpenAppearance,
                            onOpenStorage = onOpenStorage,
                            onOpenNotifications = onOpenNotifications,
                            signedIn = signedIn,
                            taskCompletionAlerts = taskCompletionAlerts,
                            onToggleTaskCompletionAlerts = onToggleTaskCompletionAlerts,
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
                        Text(it, style = DuaGenAITextStyles.meta, color = MaterialTheme.colorScheme.error)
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

// ---------------------------------------------------------------------------
// Appearance
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceScreen(
    modifier: Modifier = Modifier,
    selected: ThemeMode = ThemeMode.System,
    onSelect: (ThemeMode) -> Unit = {},
    onBack: () -> Unit = {},
) {
    val spacing = LocalDuaGenAISpacing.current
    val colors = DuaGenAITheme.colors

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            DuaSubScreenTopBar(
                title = stringResource(R.string.appearance_title),
                onBack = onBack,
            )
        },
    ) { inner ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner),
            contentAlignment = Alignment.TopCenter,
        ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = MaxContentWidth)
                .fillMaxSize(),
            contentPadding = PaddingValues(
                start = spacing.gutter,
                end = spacing.gutter,
                top = spacing.sm,
                bottom = spacing.xxl,
            ),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = DuaGenAITheme.shapes.card,
                    color = MaterialTheme.colorScheme.surface,
                ) {
                    Column(Modifier.selectableGroup()) {
                        ThemeMode.values().forEachIndexed { index, mode ->
                            if (index > 0) DuaDivider()
                            ThemeRow(
                                mode = mode,
                                selected = mode == selected,
                                onClick = { onSelect(mode) },
                            )
                        }
                    }
                }
            }
            item {
                Text(
                    text = stringResource(R.string.appearance_system_hint),
                    style = DuaGenAITextStyles.snippet,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        }
    }
}

/**
 * One theme choice.
 *
 * The whole row is the touch target (48dp+), not just the radio, so a tap
 * anywhere on the row selects it — the same affordance the Profile rows have.
 */
@Composable
private fun ThemeRow(
    mode: ThemeMode,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .sizeIn(minHeight = 48.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = spacing.md, vertical = spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
        )
        Spacer(Modifier.width(spacing.sm))
        Text(
            text = mode.label,
            style = DuaGenAITextStyles.rowTitle,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

// ---------------------------------------------------------------------------
// Notifications
// ---------------------------------------------------------------------------

/** `"5 of 7 on"`-style summary, derived from the SAME map the switches read. */
fun notificationSummary(state: Map<NotificationSetting, Boolean>): String {
    val on = NotificationSetting.values().count { state[it] == true }
    return "$on of ${NotificationSetting.values().size} on"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    modifier: Modifier = Modifier,
    enabled: Map<NotificationSetting, Boolean> = defaultNotificationState,
    onToggle: (NotificationSetting, Boolean) -> Unit = { _, _ -> },
    onBack: () -> Unit = {},
    onSendTestNotification: (() -> Unit)? = null,
) {
    val spacing = LocalDuaGenAISpacing.current
    val colors = DuaGenAITheme.colors
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val notificationManager = remember(context) {
        (context.applicationContext as? DuaGenAIApplication)?.containerOrNull?.notificationManager
            ?: DuaNotificationManager(context.applicationContext ?: context)
    }
    val testSentMsg = stringResource(R.string.notifications_test_sent)
    val testPermissionMsg = stringResource(R.string.notifications_test_permission_needed)
    val testDisabledMsg = stringResource(R.string.notifications_test_disabled_hint)

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            DuaSubScreenTopBar(
                title = stringResource(R.string.notifications_title),
                onBack = onBack,
            )
        },
    ) { inner ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner),
            contentAlignment = Alignment.TopCenter,
        ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = MaxContentWidth)
                .fillMaxSize(),
            contentPadding = PaddingValues(
                start = spacing.gutter,
                end = spacing.gutter,
                top = spacing.sm,
                bottom = spacing.xxl,
            ),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = DuaGenAITheme.shapes.card,
                    color = MaterialTheme.colorScheme.surface,
                ) {
                    val haptics = rememberDuaHaptics()
                    Column {
                        NotificationSetting.values().forEachIndexed { index, setting ->
                            if (index > 0) DuaDivider()
                            DuaSwitchRow(
                                title = setting.label,
                                checked = enabled[setting] == true,
                                onCheckedChange = { checked ->
                                    haptics.toggle(checked)
                                    onToggle(setting, checked)
                                },
                                contentPadding = PaddingValues(horizontal = spacing.md, vertical = spacing.sm),
                            )
                        }
                    }
                }
            }
            item {
                Text(
                    text = notificationSummary(enabled),
                    style = DuaGenAITextStyles.snippet,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item {
                DuaCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(spacing.lg),
                        verticalArrangement = Arrangement.spacedBy(spacing.smd),
                    ) {
                        DuaButton(
                            variant = DuaButtonVariant.Outline,
                            onClick = {
                                if (onSendTestNotification != null) {
                                    onSendTestNotification()
                                } else {
                                    val msg = when {
                                        !notificationManager.hasNotificationPermission() -> testPermissionMsg
                                        notificationManager.runTestNotificationDemo(notifications = enabled) -> testSentMsg
                                        else -> testDisabledMsg
                                    }
                                    scope.launch {
                                        snackbarHostState.currentSnackbarData?.dismiss()
                                        snackbarHostState.showSnackbar(msg)
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("notifications_test_button"),
                        ) {
                            Text(
                                text = stringResource(R.string.notifications_test_button),
                                style = DuaGenAITextStyles.button,
                            )
                        }
                        Text(
                            text = stringResource(R.string.notifications_test_summary),
                            style = DuaGenAITextStyles.snippet,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        }
    }
}

// ---------------------------------------------------------------------------
// Storage
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StorageScreen(
    modifier: Modifier = Modifier,
    usedGb: Double = 3.2,
    totalGb: Double = 15.0,
    onClearCache: () -> Unit = {},
    onBack: () -> Unit = {},
) {
    val spacing = LocalDuaGenAISpacing.current
    val colors = DuaGenAITheme.colors

    // Confirmation dialog: rememberSaveable so a rotation or resize keeps it open.
    var confirming by rememberSaveable { mutableStateOf(false) }

    val fraction = if (totalGb > 0) (usedGb / totalGb).toFloat().coerceIn(0f, 1f) else 0f

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            DuaSubScreenTopBar(
                title = stringResource(R.string.storage_title),
                onBack = onBack,
            )
        },
    ) { inner ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner),
            contentAlignment = Alignment.TopCenter,
        ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = MaxContentWidth)
                .fillMaxSize(),
            contentPadding = PaddingValues(
                start = spacing.gutter,
                end = spacing.gutter,
                top = spacing.sm,
                bottom = spacing.xxl,
            ),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = DuaGenAITheme.shapes.card,
                    color = MaterialTheme.colorScheme.surface,
                ) {
                    Column(Modifier.padding(spacing.lg)) {
                        Text(
                            text = stringResource(R.string.storage_used_label),
                            style = DuaGenAITextStyles.eyebrow,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(spacing.xxs))
                        Text(
                            text = stringResource(R.string.storage_used_of_total, formatGb(usedGb), formatGb(totalGb)),
                            style = DuaGenAITextStyles.statNumber,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(spacing.md))
                        LinearProgressIndicator(
                            progress = { fraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(DuaGenAITheme.shapes.pill),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = colors.brandSoft,
                        )
                        Spacer(Modifier.height(spacing.sm))
                        Text(
                            text = stringResource(R.string.storage_percent_used, (fraction * 100).toInt()),
                            style = DuaGenAITextStyles.meta,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            item {
                DuaButton(
                    variant = DuaButtonVariant.Outline,
                    onClick = { confirming = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.settings_clear_cache), style = DuaGenAITextStyles.button)
                }
            }
            item {
                Text(
                    text = stringResource(R.string.storage_clear_cache_body),
                    style = DuaGenAITextStyles.snippet,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        }
    }

    if (confirming) {
        DuaAlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text(stringResource(R.string.settings_clear_cache_title)) },
            text = {
                Text(stringResource(R.string.settings_clear_cache_body))
            },
            confirmButton = {
                DuaButton(
                    onClick = {
                        confirming = false
                        onClearCache()
                    },
                ) {
                    Text(stringResource(R.string.settings_clear))
                }
            },
            dismissButton = {
                DuaButton(variant = DuaButtonVariant.Outline, onClick = { confirming = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

/** `3.2` -> `"3.2 GB"`, `15.0` -> `"15 GB"` — the same shape the row subtitle uses. */
private fun formatGb(value: Double): String {
    val rounded = Math.round(value * 10) / 10.0
    return if (rounded % 1.0 == 0.0) "${rounded.toInt()} GB" else "$rounded GB"
}

// ---------------------------------------------------------------------------
// Profile & shared Settings rows
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    modifier: Modifier = Modifier,
    photoPath: String? = null,
    photoVersion: Long = 0L,
    displayName: String = "",
    about: String = "",
    username: String = "",
    phone: String = "",
    links: String = "",
    onBack: () -> Unit = {},
    onPhotoChosen: (Bitmap) -> Unit = {},
    /**
     * A Photo Picker result. The caller decodes and saves it off the main
     * thread (SettingsStore.saveProfilePhotoFromUri) and returns false when
     * the image could not be read.
     */
    onPhotoUriChosen: suspend (Uri) -> Boolean = { true },
    onClearPhoto: () -> Unit = {},
    hasLook: Boolean = false,
    onSaveName: (String) -> Unit = {},
    onSaveAbout: (String) -> Unit = {},
    onSaveUsername: (String) -> Unit = {},
    onSavePhone: (String) -> Unit = {},
    onSaveLinks: (String) -> Unit = {},
    location: String = "",
    gender: String = "",
    tags: String = "",
    onSaveLocation: (String) -> Unit = {},
    onSaveGender: (String) -> Unit = {},
    onSaveTags: (String) -> Unit = {},
    /** Drives the plan pill only (FREE vs PRO). Sign in lives on Settings. */
    signedIn: Boolean = false,
    chatCount: Int = 128,
    agentCount: Int = 4,
    artifactCount: Int = 37,
    onOpenChats: () -> Unit = {},
    onOpenAgents: () -> Unit = {},
    onOpenArtifacts: () -> Unit = {},
    /** The app's bottom dock. The nav host passes the shared [HomeBottomNav]. */
    bottomBar: @Composable () -> Unit = {},
) {
    val spacing = LocalDuaGenAISpacing.current
    val colors = DuaGenAITheme.colors
    val context = LocalContext.current
    var showPictureSheet by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val cameraDeniedMsg = stringResource(R.string.profile_camera_denied)
    val cameraMissingMsg = stringResource(R.string.profile_camera_unavailable)
    val photoFailedMsg = stringResource(R.string.profile_photo_failed)
    fun toast(msg: String) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(msg)
        }
    }

    val photoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicturePreview(),
    ) { bitmap ->
        if (bitmap != null) {
            onPhotoChosen(bitmap)
            showPictureSheet = false
        }
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (!granted) {
            toast(cameraDeniedMsg)
            return@rememberLauncherForActivityResult
        }
        try {
            photoLauncher.launch(null)
        } catch (_: ActivityNotFoundException) {
            toast(cameraMissingMsg)
        }
    }
    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        showPictureSheet = false
        scope.launch {
            if (!onPhotoUriChosen(uri)) toast(photoFailedMsg)
        }
    }

    fun launchCamera() {
        val granted = context.checkSelfPermission(Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
            return
        }
        try {
            photoLauncher.launch(null)
        } catch (_: ActivityNotFoundException) {
            toast(cameraMissingMsg)
        }
    }

    val notSet = stringResource(R.string.profile_not_set)
    val reserveUsername = stringResource(R.string.profile_reserve_username)

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = bottomBar,
        topBar = {
            DuaSubScreenTopBar(
                title = stringResource(R.string.profile_title),
                onBack = onBack,
            )
        },
    ) { inner ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner),
            contentPadding = PaddingValues(
                start = spacing.gutter,
                end = spacing.gutter,
                bottom = spacing.xxl,
            ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            item {
                Box(
                    modifier = Modifier
                        .padding(top = spacing.md)
                        .size(148.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    DuaAvatar(
                        photoPath = photoPath,
                        photoVersion = photoVersion,
                        size = 120.dp,
                        contentDescription = if (photoPath != null) {
                            stringResource(R.string.profile_photo_cd)
                        } else {
                            stringResource(R.string.profile_avatar_cd)
                        },
                    )
                    SmallFloatingActionButton(
                        onClick = { showPictureSheet = true },
                        modifier = Modifier.align(Alignment.BottomEnd),
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ) {
                        Icon(
                            Icons.Filled.PhotoCamera,
                            contentDescription = stringResource(R.string.profile_change_picture),
                        )
                    }
                }
            }
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    val nameValue = displayName.ifBlank { notSet }
                    SettingsRow(
                        title = stringResource(R.string.profile_field_name),
                        subtitle = nameValue,
                        icon = Icons.Outlined.Person,
                        onClick = { editing = "name" },
                        position = SegmentedItemPosition.First,
                    )
                    SettingsRow(
                        title = stringResource(R.string.profile_field_about),
                        subtitle = about.ifBlank { notSet },
                        icon = Icons.Outlined.Info,
                        onClick = { editing = "about" },
                        position = SegmentedItemPosition.Middle,
                    )
                    val usernameEmpty = username.isBlank()
                    SettingsRow(
                        title = stringResource(R.string.profile_field_username),
                        subtitle = if (usernameEmpty) reserveUsername else username,
                        icon = Icons.Outlined.AlternateEmail,
                        onClick = { editing = "username" },
                        subtitleColor = if (usernameEmpty) {
                            teamilyPalette().accentText
                        } else {
                            Color.Unspecified
                        },
                        position = SegmentedItemPosition.Middle,
                    )
                    SettingsRow(
                        title = stringResource(R.string.profile_field_phone),
                        subtitle = phone.ifBlank { notSet },
                        icon = Icons.Outlined.Phone,
                        onClick = { editing = "phone" },
                        position = SegmentedItemPosition.Middle,
                    )
                    SettingsRow(
                        title = stringResource(R.string.profile_field_links),
                        subtitle = links.ifBlank { notSet },
                        icon = Icons.Outlined.Link,
                        onClick = { editing = "links" },
                        position = SegmentedItemPosition.Middle,
                    )
                    SettingsRow(
                        title = stringResource(R.string.profile_field_location),
                        subtitle = location.ifBlank { notSet },
                        icon = Icons.Outlined.Place,
                        onClick = { editing = "location" },
                        position = SegmentedItemPosition.Middle,
                    )
                    SettingsRow(
                        title = stringResource(R.string.profile_field_gender),
                        subtitle = gender.ifBlank { notSet },
                        icon = Icons.Outlined.Person,
                        onClick = { editing = "gender" },
                        position = SegmentedItemPosition.Middle,
                    )
                    SettingsRow(
                        title = stringResource(R.string.profile_field_tags),
                        subtitle = tags.ifBlank { stringResource(R.string.profile_tags_hint) },
                        icon = Icons.Outlined.Label,
                        onClick = { editing = "tags" },
                        position = SegmentedItemPosition.Last,
                    )
                }
            }
            if (DuaFeatures.profilePlanPill) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .clip(DuaGenAITheme.shapes.pill)
                                .background(colors.logoMint)
                                .padding(horizontal = 10.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = stringResource(if (signedIn) R.string.profile_plan_pro else R.string.profile_plan_free),
                                style = DuaGenAITextStyles.eyebrow,
                                color = colors.onLogoMint,
                            )
                        }
                        Spacer(Modifier.width(spacing.xs))
                        DemoBadge()
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.md)) {
                    StatTile(chatCount.toString(), stringResource(R.string.profile_stat_chats), Modifier.weight(1f), onOpenChats)
                    StatTile(agentCount.toString(), stringResource(R.string.profile_stat_agents), Modifier.weight(1f), onOpenAgents)
                    StatTile(artifactCount.toString(), stringResource(R.string.profile_stat_artifacts), Modifier.weight(1f), onOpenArtifacts)
                }
            }
        }
    }

    if (showPictureSheet) {
        ProfilePictureSheet(
            hasPhoto = photoPath != null || hasLook,
            onDismiss = { showPictureSheet = false },
            onCamera = { launchCamera() },
            onGallery = {
                galleryLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                )
            },
            onDelete = {
                onClearPhoto()
                showPictureSheet = false
            },
        )
    }

    val field = editing
    if (field != null) {
        val (title, value, type, save) = when (field) {
            "about" -> FieldEdit(
                stringResource(R.string.profile_field_about), about,
                KeyboardType.Text, onSaveAbout,
            )
            "username" -> FieldEdit(
                stringResource(R.string.profile_field_username), username,
                KeyboardType.Text, onSaveUsername,
            )
            "phone" -> FieldEdit(
                stringResource(R.string.profile_field_phone), phone,
                KeyboardType.Phone, onSavePhone,
            )
            "links" -> FieldEdit(
                stringResource(R.string.profile_field_links), links,
                KeyboardType.Uri, onSaveLinks,
            )
            "location" -> FieldEdit(
                stringResource(R.string.profile_field_location), location,
                KeyboardType.Text, onSaveLocation,
            )
            "gender" -> FieldEdit(
                stringResource(R.string.profile_field_gender), gender,
                KeyboardType.Text, onSaveGender,
            )
            "tags" -> FieldEdit(
                stringResource(R.string.profile_field_tags), tags,
                KeyboardType.Text, onSaveTags,
            )
            else -> FieldEdit(
                stringResource(R.string.profile_field_name), displayName,
                KeyboardType.Text, onSaveName,
            )
        }
        ProfileFieldDialog(
            title = title,
            initial = value,
            keyboardType = type,
            onDismiss = { editing = null },
            onSave = { next ->
                save(next)
                editing = null
            },
        )
    }
}

private data class FieldEdit(
    val title: String,
    val value: String,
    val keyboardType: KeyboardType,
    val save: (String) -> Unit,
)

@Composable
private fun ProfileFieldDialog(
    title: String,
    initial: String,
    keyboardType: KeyboardType,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var text by rememberSaveable(initial) { mutableStateOf(initial) }
    DuaAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            DuaTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            )
        },
        confirmButton = {
            DuaButton(onClick = { onSave(text) }) {
                Text(stringResource(R.string.profile_save))
            }
        },
        dismissButton = {
            DuaButton(variant = DuaButtonVariant.Outline, onClick = onDismiss) {
                Text(stringResource(R.string.profile_cancel))
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ProfilePictureSheet(
    hasPhoto: Boolean,
    onDismiss: () -> Unit,
    onCamera: () -> Unit,
    onGallery: () -> Unit,
    onDelete: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    DuaSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        ),
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = spacing.xxl),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = stringResource(R.string.profile_picture_close),
                    )
                }
                Text(
                    text = stringResource(R.string.profile_picture_sheet_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                )
                IconButton(onClick = onDelete, enabled = hasPhoto) {
                    Icon(
                        Icons.Outlined.Delete,
                        contentDescription = stringResource(R.string.profile_picture_delete),
                    )
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.gutter),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                SettingsRow(
                    title = stringResource(R.string.profile_picture_camera),
                    subtitle = " ",
                    icon = Icons.Outlined.PhotoCamera,
                    onClick = onCamera,
                    position = SegmentedItemPosition.First,
                )
                SettingsRow(
                    title = stringResource(R.string.profile_picture_gallery),
                    subtitle = " ",
                    icon = Icons.Outlined.Image,
                    onClick = onGallery,
                    position = SegmentedItemPosition.Last,
                )
            }
        }
    }
}

@Composable
private fun StatTile(
    number: String,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
) {
    val spacing = LocalDuaGenAISpacing.current
    Surface(
        modifier = modifier.clickable(role = Role.Button, onClick = onClick),
        shape = DuaGenAITheme.shapes.statTile,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier.padding(vertical = spacing.md),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = number,
                style = DuaGenAITextStyles.statNumber,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = label,
                style = DuaGenAITextStyles.kicker,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Previews
// ---------------------------------------------------------------------------

@Preview(name = "Settings \u2014 light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun SettingsLight() = DuaGenAITheme(darkTheme = false) { SettingsScreen() }

@Preview(name = "Settings \u2014 dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun SettingsDark() = DuaGenAITheme(darkTheme = true) { SettingsScreen() }

@Preview(name = "Profile — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun ProfileLight() = DuaGenAITheme(darkTheme = false) { ProfileScreen() }

@Preview(name = "Profile — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun ProfileDark() = DuaGenAITheme(darkTheme = true) { ProfileScreen() }

@Preview(name = "Appearance — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun AppearanceLight() = DuaGenAITheme(darkTheme = false) { AppearanceScreen() }

@Preview(name = "Appearance — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun AppearanceDark() = DuaGenAITheme(darkTheme = true) { AppearanceScreen() }

@Preview(name = "Notifications — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun NotificationsLight() = DuaGenAITheme(darkTheme = false) { NotificationsScreen() }

@Preview(name = "Notifications — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun NotificationsDark() = DuaGenAITheme(darkTheme = true) { NotificationsScreen() }

@Preview(name = "Storage — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun StorageLight() = DuaGenAITheme(darkTheme = false) { StorageScreen() }

@Preview(name = "Storage — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun StorageDark() = DuaGenAITheme(darkTheme = true) { StorageScreen() }
