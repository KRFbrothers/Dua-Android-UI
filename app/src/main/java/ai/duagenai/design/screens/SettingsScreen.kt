package ai.duagenai.design.screens

import ai.duagenai.design.core.ui.DuaFeatures
import ai.duagenai.design.core.ui.DuaSheet
import ai.duagenai.design.core.ui.DuaAlertDialog
import ai.duagenai.design.core.ui.DuaDivider
import ai.duagenai.design.core.ui.DuaTextField
import ai.duagenai.design.DuaGenAIApplication
import ai.duagenai.design.core.notifications.DuaNotificationManager
import ai.duagenai.design.data.ApiError
import ai.duagenai.design.data.EncryptedTokenStore
import ai.duagenai.design.data.GoogleSignIn
import ai.duagenai.design.data.GoogleSignInException
import ai.duagenai.design.data.RemoteAccountDataSource
import ai.duagenai.design.data.SettingsStore
import ai.duagenai.design.data.TokenStore
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import ai.duagenai.design.data.FriendCircle
import ai.duagenai.design.data.RemoteInvitesDataSource
import ai.duagenai.design.data.SignupResult
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.ui.text.input.KeyboardCapitalization

import ai.duagenai.design.R
import ai.duagenai.design.duaavatar.DuaProfileAvatar
import ai.duagenai.design.duaavatar.LocalProfileLook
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ai.duagenai.design.core.designsystem.DemoBadge
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.MaxContentWidth
import ai.duagenai.design.duaavatar.DuaMark
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.teamilyPalette
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ai.duagenai.design.core.ui.DuaAlertDialog
import ai.duagenai.design.core.ui.DuaAvatar
import ai.duagenai.design.core.ui.DuaSwitchRow
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.DuaCard
import ai.duagenai.design.core.ui.DuaSubScreenTopBar
import ai.duagenai.design.core.ui.DuaIconButton
import ai.duagenai.design.core.ui.DuaTextField
import ai.duagenai.design.core.ui.rememberDuaHaptics
import androidx.compose.ui.text.style.TextOverflow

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
    /** Owner-only friend circle calls; a test passes a fake. */
    invitesDataSource: RemoteInvitesDataSource? = null,
    /** Settings → Friend groups (signed in only). */
    onOpenFriendGroups: () -> Unit = {},
    onReplayOnboarding: (() -> Unit)? = null,
    onDeleteAccount: (() -> Unit)? = null,
    taskCompletionAlerts: Boolean = true,
    onToggleTaskCompletionAlerts: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    val spacing = LocalDuaGenAISpacing.current
    val invites = remember(invitesDataSource) { invitesDataSource ?: RemoteInvitesDataSource() }
    var showFriendCircle by rememberSaveable { mutableStateOf(false) }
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
            DuaSubScreenTopBar(
                title = stringResource(R.string.settings_title),
                onBack = onBack,
                action = {
                    DuaIconButton(
                        onClick = { searchFocus.requestFocus() },
                        contentDescription = stringResource(R.string.settings_search_action),
                        modifier = Modifier.align(Alignment.CenterEnd),
                    ) {
                        Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(20.dp))
                    }
                },
            )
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
                        // The Dua Warm identity card: avatar, name and a chevron;
                        // the whole card opens Profile.
                        DuaCard(
                            onClick = onOpenProfile,
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics(mergeDescendants = true) {
                                    contentDescription = openProfileLabel
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(spacing.lg),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                DuaAvatar(
                                    photoPath = photoPath,
                                    photoVersion = photoVersion,
                                    size = 48.dp,
                                    contentDescription = avatarCd,
                                )
                                Spacer(Modifier.width(spacing.s12))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = headerName,
                                        style = DuaGenAITextStyles.rowTitle.copy(fontWeight = FontWeight.Bold),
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

                        Text(
                            text = stringResource(R.string.settings_section_account),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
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
                                    position = SegmentedItemPosition.First,
                                )
                                SettingsRow(
                                    title = SETTINGS_EDIT_PROFILE_LABEL,
                                    subtitle = stringResource(R.string.settings_edit_profile_subtitle),
                                    icon = Icons.Outlined.Person,
                                    onClick = onOpenProfile,
                                    position = SegmentedItemPosition.Middle,
                                )
                                SettingsRow(
                                    title = stringResource(R.string.settings_token_login_title),
                                    subtitle = stringResource(R.string.settings_token_login_subtitle),
                                    icon = Icons.Outlined.VpnKey,
                                    onClick = openTokenLoginAction,
                                    position = SegmentedItemPosition.Last,
                                    modifier = Modifier.testTag("settings_token_login_row"),
                                )
                            } else {
                                SettingsRow(
                                    title = SETTINGS_EDIT_PROFILE_LABEL,
                                    subtitle = stringResource(R.string.settings_edit_profile_subtitle),
                                    icon = Icons.Outlined.Person,
                                    onClick = onOpenProfile,
                                    position = SegmentedItemPosition.First,
                                )
                                // Friend circle and friend groups are hidden for now (DuaFeatures.friends, 14 Dec 2026).
                                if (DuaFeatures.friends) {
                                    SettingsRow(
                                        title = stringResource(R.string.friend_circle_title),
                                        subtitle = stringResource(R.string.friend_circle_subtitle),
                                        icon = Icons.Outlined.Group,
                                        onClick = { showFriendCircle = true },
                                        position = SegmentedItemPosition.Middle,
                                        modifier = Modifier.testTag("settings_friend_circle_row"),
                                    )
                                    SettingsRow(
                                        title = stringResource(R.string.friend_groups_title),
                                        subtitle = stringResource(R.string.friend_groups_subtitle),
                                        icon = Icons.Outlined.Forum,
                                        onClick = onOpenFriendGroups,
                                        position = SegmentedItemPosition.Middle,
                                        modifier = Modifier.testTag("settings_friend_groups_row"),
                                    )
                                }
                                SettingsRow(
                                    title = stringResource(R.string.settings_token_login_title),
                                    subtitle = stringResource(R.string.settings_token_manage_subtitle),
                                    icon = Icons.Outlined.VpnKey,
                                    onClick = openTokenLoginAction,
                                    position = SegmentedItemPosition.Middle,
                                    modifier = Modifier.testTag("settings_token_login_row"),
                                )
                                SettingsRow(
                                    title = stringResource(R.string.settings_delete_account_title),
                                    subtitle = stringResource(R.string.settings_delete_account_subtitle),
                                    icon = Icons.Outlined.Delete,
                                    onClick = {
                                        deleteConfirmationText = ""
                                        deleteAccountError = null
                                        showDeleteAccount = true
                                    },
                                    position = SegmentedItemPosition.Last,
                                    modifier = Modifier.testTag("settings_delete_account_row"),
                                )
                            }
                        }

                        Text(
                            text = stringResource(R.string.settings_section_about),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = segmentedShape(SegmentedItemPosition.Single),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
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
                            SettingsRow(
                                title = stringResource(R.string.settings_replay_onboarding_title),
                                subtitle = stringResource(R.string.settings_replay_onboarding_subtitle),
                                icon = Icons.Outlined.Info,
                                onClick = onReplayOnboarding,
                                position = SegmentedItemPosition.Single,
                                modifier = Modifier.testTag("settings_replay_onboarding_row"),
                            )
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
    if (showFriendCircle && signedIn) {
        FriendCircleDialog(
            invitesDataSource = invites,
            onDismiss = { showFriendCircle = false },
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
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val spacing = LocalDuaGenAISpacing.current
    val sessionToken by TokenStore.state.collectAsStateWithLifecycle()
    val storedEncryptedToken = remember(sessionToken) {
        EncryptedTokenStore.readToken(context) ?: sessionToken
    }

    var tokenInput by rememberSaveable { mutableStateOf("") }
    var showTokenPlaintext by rememberSaveable { mutableStateOf(false) }
    var validationError by rememberSaveable { mutableStateOf<String?>(null) }
    var showEmailDialog by rememberSaveable { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val scroll = rememberScrollState()

    val emptyErrorText = stringResource(R.string.login_token_error_empty)
    val invalidErrorText = stringResource(R.string.login_token_error_invalid)
    val savedToastText = stringResource(R.string.login_token_saved_toast)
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
                .padding(inner),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = MaxContentWidth)
                    .fillMaxSize()
                    .verticalScroll(scroll),
            ) {
                // the Sign In screen: a primary brand tile, then the centred
                // welcome heading and subtitle on the plain background.
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.gutter, vertical = spacing.lg),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(TeamilyShapes.sheet)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.SmartToy,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                    Spacer(Modifier.height(spacing.md))
                    Text(
                        text = stringResource(R.string.login_screen_heading),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(spacing.xs))
                    Text(
                        text = stringResource(R.string.login_screen_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }

                // The auth card: surface, 1dp outline, 24dp corners.
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = spacing.gutter,
                            vertical = spacing.md,
                        )
                        .clip(TeamilyShapes.sheet)
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline, TeamilyShapes.sheet)
                        .padding(spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(spacing.md),
                ) {
                    Text(
                        text = stringResource(R.string.login_section_token),
                        style = DuaGenAITextStyles.eyebrow,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    DuaTextField(
                        value = tokenInput,
                        onValueChange = {
                            tokenInput = it
                            validationError = null
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("login_token_input"),
                        singleLine = true,
                        isError = validationError != null,
                        visualTransformation = if (showTokenPlaintext) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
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

                    val currentError = validationError
                    if (currentError != null) {
                        Text(
                            text = currentError,
                            style = DuaGenAITextStyles.meta,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.testTag("login_error_text"),
                        )
                    }

                    DuaButton(
                        onClick = {
                            val trimmed = tokenInput.trim()
                            if (trimmed.isEmpty()) {
                                validationError = emptyErrorText
                                return@DuaButton
                            }
                            if (trimmed.any { it == '\r' || it == '\n' }) {
                                validationError = invalidErrorText
                                return@DuaButton
                            }
                            val saved = TokenStore.saveEncryptedToken(context, trimmed)
                            if (saved == null) {
                                validationError = emptyErrorText
                                return@DuaButton
                            }
                            tokenInput = ""
                            validationError = null
                            onAuthenticated()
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
                                val clipText = clipboard.getText()?.text.orEmpty()
                                if (clipText.isNotEmpty()) {
                                    tokenInput = clipText
                                    validationError = null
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

                        if (tokenInput.isNotEmpty()) {
                            TextButton(
                                onClick = {
                                    tokenInput = ""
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
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh, TeamilyShapes.md)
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
                                    MaterialTheme.colorScheme.primary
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
                                onClick = {
                                    TokenStore.clearEncryptedToken(context)
                                    scope.launch {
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

                    Text(
                        text = stringResource(R.string.login_email_divider),
                        style = DuaGenAITextStyles.eyebrow,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    SettingsRow(
                        title = stringResource(R.string.login_email_action),
                        subtitle = stringResource(R.string.settings_sign_in_subtitle),
                        icon = Icons.AutoMirrored.Outlined.Login,
                        onClick = { showEmailDialog = true },
                        position = SegmentedItemPosition.Single,
                        modifier = Modifier.testTag("login_email_row"),
                    )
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

/** Masks a stored token for UI preview while keeping its prefix/suffix identifiable. */
internal fun maskBearerToken(token: String): String {
    val clean = token.trim()
    if (clean.length <= 8) return "••••"
    return "${clean.take(4)}••••${clean.takeLast(4)}"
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
    val confirmEmailText = stringResource(R.string.join_confirm_email)
    val googleFailedText = stringResource(R.string.sign_in_google_failed)
    val googleNotConfiguredText = stringResource(R.string.sign_in_google_not_configured)
    val googleNoAccountText = stringResource(R.string.sign_in_google_no_account)
    SignInDialog(
        onDismiss = onDismiss,
        onGoogle = { inviteCode, onResult ->
            scope.launch {
                try {
                    val google = GoogleSignIn.requestIdToken(context)
                    val token = accountDataSource.googleSignIn(google.idToken, google.rawNonce, inviteCode)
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
                    onDismiss()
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
        },
        onJoin = { email, password, code, onResult ->
            scope.launch {
                try {
                    when (val result = accountDataSource.emailSignup(email, password, code)) {
                        is SignupResult.SignedIn -> {
                            TokenStore.saveEncryptedToken(context, result.token)
                            onDismiss()
                        }
                        is SignupResult.ConfirmEmail -> onResult(null, result.message.ifBlank { confirmEmailText })
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: ApiError) {
                    onResult(e.userMessage, null)
                } catch (_: Exception) {
                    onResult(noConnectionText, null)
                }
            }
        },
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
        onResetPassword = { email, onResult ->
            scope.launch {
                try {
                    accountDataSource.resetPassword(email)
                    onResult(resetSentText)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: ApiError) {
                    onResult(e.userMessage)
                } catch (_: Exception) {
                    onResult(resetFailedText)
                }
            }
        },
    )
}

/**
 * Email and password for [RemoteAccountDataSource.emailLogin].
 *
 * [onSubmit] reports a failure message, or null once the call has succeeded.
 * The dialog closes itself only after success so a refused password stays on
 * screen with the reason.
 */
@Composable
private fun SignInDialog(
    onDismiss: () -> Unit,
    onSubmit: (email: String, password: String, onResult: (String?) -> Unit) -> Unit,
    onResetPassword: ((email: String, onResult: (String?) -> Unit) -> Unit)? = null,
    /**
     * Creates an account with a friend-circle invite code. Reports an error, or
     * an info message (confirm your email) after which the dialog returns to
     * sign-in with the email kept.
     */
    onJoin: ((email: String, password: String, code: String, onResult: (error: String?, info: String?) -> Unit) -> Unit)? = null,
    /**
     * Google sign-in. Gets the invite code typed so far (blank when none) and
     * reports a failure message, or null on success or when the user cancelled.
     * Null hides the button.
     */
    onGoogle: ((inviteCode: String, onResult: (String?) -> Unit) -> Unit)? = null,
) {
    val spacing = LocalDuaGenAISpacing.current
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var joining by rememberSaveable { mutableStateOf(false) }
    var inviteCode by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var infoMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    DuaAlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(stringResource(if (joining) R.string.join_title else R.string.sign_in_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                DuaTextField(
                    value = email,
                    onValueChange = {
                        email = it
                        error = null
                        infoMessage = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy,
                    singleLine = true,
                    label = { Text(stringResource(R.string.sign_in_email_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                )
                DuaTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        error = null
                        infoMessage = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy,
                    singleLine = true,
                    label = { Text(stringResource(R.string.sign_in_password_label)) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                )
                if (joining) {
                    DuaTextField(
                        value = inviteCode,
                        onValueChange = {
                            inviteCode = it.uppercase()
                            error = null
                            infoMessage = null
                        },
                        modifier = Modifier.fillMaxWidth().testTag("invite_code_field"),
                        enabled = !busy,
                        singleLine = true,
                        label = { Text(stringResource(R.string.join_code_label)) },
                        placeholder = { Text(stringResource(R.string.join_code_placeholder)) },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Ascii,
                            capitalization = KeyboardCapitalization.Characters,
                        ),
                    )
                }
                if (onJoin != null) {
                    TextButton(
                        onClick = {
                            joining = !joining
                            error = null
                            infoMessage = null
                        },
                        enabled = !busy,
                        modifier = Modifier.align(Alignment.End).testTag("join_toggle"),
                    ) {
                        Text(
                            stringResource(if (joining) R.string.join_switch_to_sign_in else R.string.join_switch_to_join),
                            style = DuaGenAITextStyles.meta,
                        )
                    }
                }
                if (onGoogle != null) {
                    OutlinedButton(
                        onClick = {
                            busy = true
                            error = null
                            infoMessage = null
                            onGoogle(if (joining) inviteCode else "") { failure ->
                                busy = false
                                error = failure
                            }
                        },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth().testTag("sign_in_google"),
                    ) {
                        Text(stringResource(R.string.sign_in_google))
                    }
                }
                if (!joining && onResetPassword != null && email.isNotBlank()) {
                    TextButton(
                        onClick = {
                            busy = true
                            error = null
                            infoMessage = null
                            onResetPassword(email) { res ->
                                busy = false
                                infoMessage = res
                            }
                        },
                        enabled = !busy,
                        modifier = Modifier.align(Alignment.End),
                    ) {
                        Text(stringResource(R.string.sign_in_forgot_password), style = DuaGenAITextStyles.meta)
                    }
                }
                val info = infoMessage
                if (info != null) {
                    Text(
                        text = info,
                        style = DuaGenAITextStyles.meta,
                        color = teamilyPalette().accentText,
                    )
                }
                val message = error
                if (message != null) {
                    Text(
                        text = message,
                        style = DuaGenAITextStyles.meta,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            DuaButton(
                enabled = !busy && email.isNotBlank() && password.isNotEmpty() && (!joining || inviteCode.isNotBlank()),
                onClick = {
                    busy = true
                    error = null
                    infoMessage = null
                    if (joining && onJoin != null) {
                        onJoin(email, password, inviteCode) { failure, info ->
                            busy = false
                            error = failure
                            infoMessage = info
                            if (info != null) joining = false
                        }
                    } else {
                        onSubmit(email, password) { failure ->
                            busy = false
                            error = failure
                        }
                    }
                },
                modifier = Modifier.testTag("sign_in_confirm"),
            ) {
                Text(
                    stringResource(
                        when {
                            joining && busy -> R.string.join_busy
                            joining -> R.string.join_action
                            busy -> R.string.sign_in_busy
                            else -> R.string.sign_in_title
                        },
                    ),
                )
            }
        },
        dismissButton = {
            DuaButton(variant = DuaButtonVariant.Outline, enabled = !busy, onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

/**
 * The owner's friend circle: create a one-time invite code, share it, and see
 * or remove members. A friend opening it gets the server's 403 message.
 */
@Composable
internal fun FriendCircleDialog(
    invitesDataSource: RemoteInvitesDataSource,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val spacing = LocalDuaGenAISpacing.current
    val scope = rememberCoroutineScope()
    val noConnectionText = stringResource(R.string.sign_in_no_connection)
    val shareTitle = stringResource(R.string.friend_circle_share_title)
    var circle by remember { mutableStateOf<FriendCircle?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(true) }
    var newCode by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingRemove by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    val shareText = newCode?.let { stringResource(R.string.friend_circle_share_text, it) }
    val copiedText = stringResource(R.string.friend_circle_copied)

    fun launchCall(action: suspend () -> Unit) {
        busy = true
        error = null
        scope.launch {
            try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiError) {
                error = e.userMessage
            } catch (e: Exception) {
                error = noConnectionText
            } finally {
                busy = false
            }
        }
    }

    LaunchedEffect(reload) { launchCall { circle = invitesDataSource.load() } }

    DuaAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.friend_circle_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                Text(
                    text = stringResource(R.string.friend_circle_explainer),
                    style = DuaGenAITextStyles.meta,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val code = newCode
                if (code != null) {
                    Text(
                        text = code,
                        style = DuaGenAITextStyles.rowTitle,
                        color = teamilyPalette().accentText,
                        modifier = Modifier.testTag("friend_circle_code"),
                    )
                    Text(
                        text = stringResource(R.string.friend_circle_code_once),
                        style = DuaGenAITextStyles.meta,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                        DuaButton(variant = DuaButtonVariant.Outline, onClick = {
                            val clipboard = context.getSystemService(ClipboardManager::class.java)
                            clipboard?.setPrimaryClip(ClipData.newPlainText(shareTitle, code))
                            android.widget.Toast.makeText(context, copiedText, android.widget.Toast.LENGTH_SHORT).show()
                        }) { Text(stringResource(R.string.friend_circle_copy)) }
                        DuaButton(onClick = {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            }
                            val chooser = Intent.createChooser(send, shareTitle).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            runCatching { context.startActivity(chooser) }
                        }) { Text(stringResource(R.string.friend_circle_share)) }
                    }
                }
                val loaded = circle
                if (loaded != null) {
                    val active = loaded.invites.filter { it.status == "active" }
                    DuaButton(
                        onClick = {
                            launchCall {
                                newCode = invitesDataSource.create().code
                                circle = invitesDataSource.load()
                            }
                        },
                        enabled = !busy && loaded.members.size + active.size < loaded.limit,
                        modifier = Modifier.fillMaxWidth().testTag("friend_circle_create"),
                    ) { Text(stringResource(R.string.friend_circle_create)) }
                    Text(
                        text = stringResource(R.string.friend_circle_members, loaded.members.size, loaded.limit),
                        style = DuaGenAITextStyles.eyebrow,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (loaded.members.isEmpty()) {
                        Text(
                            text = stringResource(R.string.friend_circle_no_members),
                            style = DuaGenAITextStyles.meta,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    loaded.members.forEach { member ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = member.email,
                                style = DuaGenAITextStyles.snippet,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                onClick = { pendingRemove = member.userId },
                                enabled = !busy,
                            ) { Text(stringResource(R.string.friend_circle_remove)) }
                        }
                    }
                    if (active.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.friend_circle_open_invites),
                            style = DuaGenAITextStyles.eyebrow,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    active.forEach { invite ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = stringResource(R.string.friend_circle_invite_expires, invite.expiresAt.take(10)),
                                style = DuaGenAITextStyles.snippet,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                onClick = {
                                    launchCall {
                                        invitesDataSource.revoke(invite.id)
                                        circle = invitesDataSource.load()
                                    }
                                },
                                enabled = !busy,
                            ) { Text(stringResource(R.string.friend_circle_cancel_invite)) }
                        }
                    }
                }
                if (busy) {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
                }
                val message = error
                if (message != null) {
                    Text(
                        text = message,
                        style = DuaGenAITextStyles.meta,
                        color = MaterialTheme.colorScheme.error,
                    )
                    TextButton(onClick = { reload++ }, enabled = !busy) {
                        Text(stringResource(R.string.friend_circle_retry))
                    }
                }
            }
        },
        confirmButton = {
            DuaButton(onClick = onDismiss) { Text(stringResource(R.string.friend_circle_done)) }
        },
    )

    val removing = pendingRemove
    if (removing != null) {
        DuaAlertDialog(
            onDismissRequest = { pendingRemove = null },
            title = { Text(stringResource(R.string.friend_circle_remove_title)) },
            text = { Text(stringResource(R.string.friend_circle_remove_body)) },
            confirmButton = {
                DuaButton(variant = DuaButtonVariant.Destructive, onClick = {
                    pendingRemove = null
                    launchCall {
                        invitesDataSource.removeMember(removing)
                        circle = invitesDataSource.load()
                    }
                }) { Text(stringResource(R.string.friend_circle_remove)) }
            },
            dismissButton = {
                DuaButton(variant = DuaButtonVariant.Outline, onClick = { pendingRemove = null }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

// ---------------------------------------------------------------------------
// Appearance
// ---------------------------------------------------------------------------

/**
 * The three theme choices, in the order the product model lists them.
 *
 * [label] is the exact string the Profile row's subtitle shows, so the row and
 * this screen can never disagree about what "System default" means.
 */
enum class ThemeMode(val label: String) {
    System("System default"),
    Light("Light"),
    Dark("Dark"),
}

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
                Text(
                    text = stringResource(R.string.appearance_section_theme),
                    style = DuaGenAITextStyles.eyebrow,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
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

/**
 * The three notification switches, in the order the product model lists them.
 *
 * [id] is the stable key the host persists against; [label] is what the row
 * shows. Keeping the id separate from the label means a copy change never
 * rewrites a stored preference.
 */
enum class NotificationSetting(val id: String, val label: String) {
    Push("push", "Push notifications"),
    TaskUpdates("task_updates", "Task updates"),
    WeeklySummary("weekly_summary", "Weekly summary"),
}

/** The default state: everything on except the weekly summary. */
val defaultNotificationState: Map<NotificationSetting, Boolean> = mapOf(
    NotificationSetting.Push to true,
    NotificationSetting.TaskUpdates to true,
    NotificationSetting.WeeklySummary to false,
)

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
                Text(
                    text = stringResource(R.string.notifications_section_alerts),
                    style = DuaGenAITextStyles.eyebrow,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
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

internal enum class SegmentedItemPosition {
    Single,
    First,
    Middle,
    Last,
}

internal fun segmentedShape(position: SegmentedItemPosition): RoundedCornerShape = when (position) {
    SegmentedItemPosition.Single -> TeamilyShapes.segmentSingle
    SegmentedItemPosition.First -> TeamilyShapes.segmentFirst
    SegmentedItemPosition.Middle -> TeamilyShapes.segmentMiddle
    SegmentedItemPosition.Last -> TeamilyShapes.segmentLast
}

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
    onOpenAvatarPicker: () -> Unit = {},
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
            onAvatar = {
                showPictureSheet = false
                onOpenAvatarPicker()
            },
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
    onAvatar: () -> Unit,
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
                    position = SegmentedItemPosition.Middle,
                )
                SettingsRow(
                    title = stringResource(R.string.profile_picture_avatar),
                    subtitle = " ",
                    icon = Icons.Outlined.Face,
                    onClick = onAvatar,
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

@Composable
internal fun SettingsRow(
    title: String,
    subtitle: String,
    icon: ImageVector?,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    /** Optional leading slot, drawn before the icon. Used by "Choose cube" to
     *  show the current cube as a thumbnail. */
    leading: (@Composable () -> Unit)? = null,
    /**
     * Whether the row can be tapped.
     *
     * A disabled row is not clickable AND publishes `disabled()` semantics, so a
     * screen reader announces the state instead of the user discovering it by
     * tapping a dead control. Its chevron is hidden too: a row that cannot go
     * anywhere must not advertise that it can.
     */
    enabled: Boolean = true,
    /** Overrides the title colour. [Color.Unspecified] keeps the enabled/disabled ink. */
    titleColor: Color = Color.Unspecified,
    /** Overrides the subtitle colour. [Color.Unspecified] keeps onSurfaceVariant. */
    subtitleColor: Color = Color.Unspecified,
    position: SegmentedItemPosition? = null,
    shape: Shape = if (position != null) segmentedShape(position) else TeamilyShapes.lg,
) {
    // the Settings screen rows: a surface card with a 1dp outline when the row
    // stands alone in a segmented group; transparent inside a grouped card.
    val containerColor = if (position != null) MaterialTheme.colorScheme.surface else Color.Transparent
    val borderStroke = if (position != null) {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    } else {
        null
    }

    Surface(
        shape = shape,
        color = containerColor,
        border = borderStroke,
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onClick != null && enabled) {
                    Modifier.clickable(role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .then(
                if (enabled) {
                    Modifier
                } else {
                    Modifier.semantics(mergeDescendants = true) { disabled() }
                },
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .sizeIn(minHeight = 56.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leading != null) {
                leading()
                Spacer(Modifier.width(16.dp))
            } else if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.Bold,
                    ),
                    color = when {
                        titleColor != Color.Unspecified -> titleColor
                        enabled -> MaterialTheme.colorScheme.onSurface
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
                if (subtitle.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (subtitleColor != Color.Unspecified) {
                            subtitleColor
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
            if (enabled) {
                Spacer(Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.size(20.dp),
                )
            }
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

@Preview(name = "Login — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun LoginLight() = DuaGenAITheme(darkTheme = false) { LoginScreen() }

@Preview(name = "Login — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun LoginDark() = DuaGenAITheme(darkTheme = true) { LoginScreen() }
