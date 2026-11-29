package ai.duagenai.design.screens

import ai.duagenai.design.data.ApiError
import ai.duagenai.design.data.RemoteAccountDataSource
import ai.duagenai.design.data.SettingsStore
import ai.duagenai.design.data.TokenStore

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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ai.duagenai.design.theme.DemoBadge
import ai.duagenai.design.theme.DuaGenAITheme
import ai.duagenai.design.theme.DuaGenAITextStyles
import ai.duagenai.design.theme.LocalDuaGenAISpacing
import ai.duagenai.design.theme.MaxContentWidth
import ai.duagenai.design.theme.PandaMark
import ai.duagenai.design.theme.teamilyCanvas
import ai.duagenai.design.theme.teamilyPalette
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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

/** Legacy helper — no longer shown; Edit profile is now the way into Profile. */
const val SETTINGS_ACCOUNT_HELPER = "Account editing is not available in this build."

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
) {
    val spacing = LocalDuaGenAISpacing.current
    val palette = teamilyPalette()
    val sessionToken by TokenStore.state.collectAsStateWithLifecycle()
    val signedIn = sessionToken != null
    val scope = rememberCoroutineScope()
    var showSignIn by rememberSaveable { mutableStateOf(false) }
    val searchFocus = remember { FocusRequester() }
    val scroll = rememberScrollState()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    val headerName = displayName.ifBlank { stringResource(R.string.profile_not_signed_in) }
    val openProfileLabel = stringResource(R.string.profile_open)
    val avatarCd = if (photoPath != null) {
        stringResource(R.string.profile_photo_cd)
    } else {
        stringResource(R.string.profile_avatar_cd)
    }

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { searchFocus.requestFocus() }) {
                        Icon(
                            Icons.Filled.Search,
                            contentDescription = stringResource(R.string.settings_search_action),
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                },
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = palette.atmosphereBase,
                    scrolledContainerColor = palette.atmosphereBase,
                ),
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .teamilyCanvas(palette)
                        .padding(horizontal = spacing.gutter, vertical = spacing.lg),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Column(
                        modifier = Modifier
                            .semantics(mergeDescendants = true) {
                                contentDescription = openProfileLabel
                            }
                            .clickable(role = Role.Button, onClick = onOpenProfile),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        ProfileOrCubeAvatar(
                            photoPath = photoPath,
                            photoVersion = photoVersion,
                            size = 96.dp,
                            contentDescription = avatarCd,
                        )
                        Spacer(Modifier.height(spacing.md))
                        Text(
                            text = headerName,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                    color = MaterialTheme.colorScheme.surface,
                ) {
                    Column(
                        modifier = Modifier.padding(
                            horizontal = spacing.gutter,
                            vertical = spacing.md,
                        ),
                        verticalArrangement = Arrangement.spacedBy(spacing.md),
                    ) {
                        Text(
                            text = stringResource(R.string.settings_section_account),
                            style = DuaGenAITextStyles.eyebrow,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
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
                                    position = SegmentedItemPosition.Last,
                                )
                            } else {
                                SettingsRow(
                                    title = SETTINGS_EDIT_PROFILE_LABEL,
                                    subtitle = stringResource(R.string.settings_edit_profile_subtitle),
                                    icon = Icons.Outlined.Person,
                                    onClick = onOpenProfile,
                                    position = SegmentedItemPosition.Single,
                                )
                            }
                        }

                        Text(
                            text = stringResource(R.string.settings_section_about),
                            style = DuaGenAITextStyles.eyebrow,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        val isDark = DuaGenAITheme.isDark
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = segmentedShape(SegmentedItemPosition.Single),
                            color = if (isDark) {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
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
                            onSignOut = {
                                scope.launch {
                                    accountDataSource.logout()
                                    onSignedOut()
                                }
                            },
                            searchFocusRequester = searchFocus,
                        )
                    }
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
    val scope = rememberCoroutineScope()
    SignInDialog(
        onDismiss = onDismiss,
        onSubmit = { email, password, onResult ->
            scope.launch {
                try {
                    accountDataSource.emailLogin(email, password)
                    onDismiss()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: ApiError) {
                    onResult(e.userMessage)
                } catch (e: Exception) {
                    onResult(e.message?.takeIf { it.isNotBlank() } ?: "Sign in: no connection.")
                }
            }
        },
        onResetPassword = { email, onResult ->
            scope.launch {
                try {
                    accountDataSource.resetPassword(email)
                    onResult("Password reset email sent.")
                } catch (e: Exception) {
                    onResult(e.message ?: "Password reset failed.")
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
) {
    val spacing = LocalDuaGenAISpacing.current
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var infoMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Sign in") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                OutlinedTextField(
                    value = email,
                    onValueChange = {
                        email = it
                        error = null
                        infoMessage = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy,
                    singleLine = true,
                    label = { Text("Email") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        error = null
                        infoMessage = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy,
                    singleLine = true,
                    label = { Text("Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                )
                if (onResetPassword != null && email.isNotBlank()) {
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
                        Text("Forgot password?", style = DuaGenAITextStyles.meta)
                    }
                }
                val info = infoMessage
                if (info != null) {
                    Text(
                        text = info,
                        style = DuaGenAITextStyles.meta,
                        color = MaterialTheme.colorScheme.primary,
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
            TextButton(
                enabled = !busy && email.isNotBlank() && password.isNotEmpty(),
                onClick = {
                    busy = true
                    error = null
                    infoMessage = null
                    onSubmit(email, password) { failure ->
                        busy = false
                        error = failure
                    }
                },
            ) {
                Text(if (busy) "Signing in\u2026" else "Sign in")
            }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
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
    selected: ThemeMode = ThemeMode.System,
    onSelect: (ThemeMode) -> Unit = {},
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    val colors = DuaGenAITheme.colors

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Appearance",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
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
                    text = "THEME",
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
                            if (index > 0) HorizontalDivider(color = colors.hairline)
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
                    text = "System default follows your device's light / dark setting.",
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
    enabled: Map<NotificationSetting, Boolean> = defaultNotificationState,
    onToggle: (NotificationSetting, Boolean) -> Unit = { _, _ -> },
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    val colors = DuaGenAITheme.colors

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Notifications",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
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
                    text = "ALERTS",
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
                    Column {
                        NotificationSetting.values().forEachIndexed { index, setting ->
                            if (index > 0) HorizontalDivider(color = colors.hairline)
                            NotificationRow(
                                setting = setting,
                                checked = enabled[setting] == true,
                                onCheckedChange = { onToggle(setting, it) },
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
        }
        }
    }
}

/**
 * One notification switch.
 *
 * The whole row is the touch target (48dp+), not just the switch, so a tap
 * anywhere on the row toggles it — the same affordance the Profile rows have.
 */
@Composable
private fun NotificationRow(
    setting: NotificationSetting,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .sizeIn(minHeight = 48.dp)
            .padding(horizontal = spacing.md, vertical = spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = setting.label,
            style = DuaGenAITextStyles.rowTitle,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(spacing.sm))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

// ---------------------------------------------------------------------------
// Storage
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StorageScreen(
    usedGb: Double = 3.2,
    totalGb: Double = 15.0,
    onClearCache: () -> Unit = {},
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier,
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
            TopAppBar(
                title = {
                    Text(
                        text = "Storage",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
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
                            text = "USED",
                            style = DuaGenAITextStyles.eyebrow,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(spacing.xxs))
                        Text(
                            text = "${formatGb(usedGb)} of ${formatGb(totalGb)}",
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
                            text = "${(fraction * 100).toInt()}% used",
                            style = DuaGenAITextStyles.meta,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            item {
                OutlinedButton(
                    onClick = { confirming = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = DuaGenAITheme.shapes.pill,
                ) {
                    Text("Clear cache", style = DuaGenAITextStyles.button)
                }
            }
            item {
                Text(
                    text = "Clearing the cache removes temporary files. Your chats, memories and artifacts are not affected.",
                    style = DuaGenAITextStyles.snippet,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        }
    }

    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text("Clear cache?") },
            text = {
                Text("This frees up temporary files. Your chats, memories and artifacts stay put.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirming = false
                        onClearCache()
                    },
                ) {
                    Text("Clear")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirming = false }) {
                    Text("Cancel")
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
    SegmentedItemPosition.Single -> RoundedCornerShape(20.dp)
    SegmentedItemPosition.First -> RoundedCornerShape(
        topStart = 20.dp,
        topEnd = 20.dp,
        bottomStart = 6.dp,
        bottomEnd = 6.dp,
    )
    SegmentedItemPosition.Middle -> RoundedCornerShape(6.dp)
    SegmentedItemPosition.Last -> RoundedCornerShape(
        topStart = 6.dp,
        topEnd = 6.dp,
        bottomStart = 20.dp,
        bottomEnd = 20.dp,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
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
    onSaveName: (String) -> Unit = {},
    onSaveAbout: (String) -> Unit = {},
    onSaveUsername: (String) -> Unit = {},
    onSavePhone: (String) -> Unit = {},
    onSaveLinks: (String) -> Unit = {},
    /** Drives the plan pill only (FREE vs PRO). Sign in lives on Settings. */
    signedIn: Boolean = false,
    chatCount: Int = 128,
    agentCount: Int = 4,
    artifactCount: Int = 37,
    onOpenChats: () -> Unit = {},
    onOpenAgents: () -> Unit = {},
    onOpenArtifacts: () -> Unit = {},
    modifier: Modifier = Modifier,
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
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.profile_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                },
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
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
                    ProfileOrCubeAvatar(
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
                            MaterialTheme.colorScheme.primary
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
            hasPhoto = photoPath != null,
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
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(text) }) {
                Text(stringResource(R.string.profile_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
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
    ModalBottomSheet(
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

/**
 * The Profile / Settings avatar: the locally saved photo when one exists,
 * otherwise the panda mark.
 */
@Composable
internal fun ProfileOrCubeAvatar(
    photoPath: String?,
    size: Dp,
    contentDescription: String,
    modifier: Modifier = Modifier,
    /** Bumped on every photo save/clear, so a replaced file always reloads. */
    photoVersion: Long = 0L,
) {
    // Decoded off the main thread and downsampled (never full size in
    // composition). Keyed on path AND version: a new photo always reloads.
    val photo by produceState<Bitmap?>(initialValue = null, photoPath, photoVersion) {
        value = photoPath?.let { path ->
            withContext(Dispatchers.IO) { SettingsStore.decodeSampledFile(path) }
        }
    }
    val bitmap = photo
    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = contentDescription,
            modifier = modifier
                .size(size)
                .clip(CircleShape),
            contentScale = ContentScale.Crop,
        )
    } else {
        PandaMark(
            size = size,
            contentDescription = contentDescription,
            modifier = modifier,
        )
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
    shape: Shape = if (position != null) segmentedShape(position) else RoundedCornerShape(16.dp),
    modifier: Modifier = Modifier,
) {
    val isDark = DuaGenAITheme.isDark
    val containerColor = if (position != null) {
        if (isDark) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MaterialTheme.colorScheme.surface
        }
    } else {
        Color.Transparent
    }
    val borderStroke = if (position != null) {
        BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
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
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(Modifier.width(16.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.Medium,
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
@Preview(name = "Settings \u2014 light \u2014 tablet", showBackground = true, widthDp = 800, heightDp = 1280)
@Preview(name = "Settings \u2014 light \u2014 foldable", showBackground = true, widthDp = 673, heightDp = 841)
@Composable
private fun SettingsLight() = DuaGenAITheme(darkTheme = false) { SettingsScreen() }

@Preview(name = "Settings \u2014 dark", showBackground = true, widthDp = 390, heightDp = 844)
@Preview(name = "Settings \u2014 dark \u2014 tablet", showBackground = true, widthDp = 800, heightDp = 1280)
@Preview(name = "Settings \u2014 dark \u2014 foldable", showBackground = true, widthDp = 673, heightDp = 841)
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
