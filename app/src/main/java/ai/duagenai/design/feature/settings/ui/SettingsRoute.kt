package ai.duagenai.design.feature.settings.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.data.RemoteAccountDataSource
import ai.duagenai.design.core.model.NotificationSetting
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * Thin wrapper: collects [SettingsViewModel.uiState] and feeds the existing
 * [SettingsScreen]. Navigation callbacks stay with the nav host.
 */
@Composable
fun SettingsRoute(
    viewModel: SettingsViewModel,
    modifier: Modifier = Modifier,
    accountDataSource: RemoteAccountDataSource? = null,
    onOpenProfile: () -> Unit = {},
    onOpenLogin: (() -> Unit)? = null,
    onBack: () -> Unit = {},
    onOpenRuntimes: () -> Unit = {},
    onOpenSkills: () -> Unit = {},
    onOpenAppearance: () -> Unit = {},
    onOpenNotifications: () -> Unit = {},
    embeddedLogin: @Composable (onBack: () -> Unit, onAuthenticated: () -> Unit) -> Unit = { _, _ -> },
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val deleteFailedMsg = stringResource(R.string.settings_delete_account_failed)
    SettingsScreen(
        modifier = modifier,
        photoPath = uiState.profilePhotoPath,
        photoVersion = uiState.profilePhotoVersion,
        displayName = uiState.profileName,
        accountDataSource = accountDataSource ?: RemoteAccountDataSource(),
        themeModeLabel = uiState.themeModeLabel,
        notificationsLabel = notificationSummaryText(uiState.notifications),
        onOpenProfile = onOpenProfile,
        onOpenLogin = onOpenLogin,
        onBack = onBack,
        onOpenRuntimes = onOpenRuntimes,
        onOpenSkills = onOpenSkills,
        onOpenAppearance = onOpenAppearance,
        onOpenNotifications = onOpenNotifications,
        onPerformSignOut = { viewModel.signOut() },
        onReplayOnboarding = viewModel::replayOnboarding,
        onDeleteAccount = { viewModel.deleteAccount(deleteFailedMsg) },
        deletingAccount = uiState.deletingAccount,
        deleteAccountError = uiState.deleteAccountError,
        onClearDeleteAccountError = viewModel::clearDeleteAccountError,
        taskCompletionAlerts = uiState.notifications[NotificationSetting.TaskUpdates] != false,
        onToggleTaskCompletionAlerts = { enabled ->
            viewModel.setNotification(NotificationSetting.TaskUpdates, enabled)
        },
        autoAgent = uiState.autoAgent,
        onToggleAutoAgent = viewModel::setAutoAgent,
        embeddedLogin = embeddedLogin,
    )
}

@Composable
fun AppearanceRoute(
    viewModel: SettingsViewModel,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    AppearanceScreen(
        modifier = modifier,
        selected = uiState.themeMode,
        onSelect = viewModel::setThemeMode,
        readingMode = uiState.readingMode,
        onReadingModeSelect = viewModel::setReadingMode,
        onBack = onBack,
    )
}

@Composable
fun NotificationsRoute(
    viewModel: SettingsViewModel,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    NotificationsScreen(
        modifier = modifier,
        enabled = uiState.notifications,
        onToggle = viewModel::setNotification,
        onBack = onBack,
    )
}

@Composable
fun ProfileRoute(
    viewModel: SettingsViewModel,
    modifier: Modifier = Modifier,
    nameSyncFailedMessage: String,
    onBack: () -> Unit = {},
    chatCount: Int = 0,
    agentCount: Int = 0,
    artifactCount: Int = 0,
    onOpenChats: () -> Unit = {},
    onOpenAgents: () -> Unit = {},
    onOpenArtifacts: () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val syncFailedMessage = stringResource(R.string.profile_sync_failed)
    ProfileScreen(
        modifier = modifier,
        photoPath = uiState.profilePhotoPath,
        photoVersion = uiState.profilePhotoVersion,
        displayName = uiState.profileName,
        about = uiState.profileAbout,
        username = uiState.profileUsername,
        phone = uiState.profilePhone,
        links = uiState.profileLinks,
        location = uiState.profileLocation,
        gender = uiState.profileGender,
        tags = uiState.profileTags,
        onBack = onBack,
        onPhotoChosen = { bitmap: Bitmap -> viewModel.saveProfilePhoto(bitmap) },
        onPhotoUriChosen = { uri -> viewModel.saveProfilePhotoFromUri(uri) },
        onClearPhoto = viewModel::clearProfilePhoto,
        onSaveName = { value -> viewModel.setProfileName(value, nameSyncFailedMessage) },
        onSaveAbout = { value -> viewModel.setProfileAbout(value, syncFailedMessage) },
        onSaveUsername = { value -> viewModel.setProfileUsername(value, syncFailedMessage) },
        onSavePhone = { value -> viewModel.setProfilePhone(value, syncFailedMessage) },
        onSaveLinks = { value -> viewModel.setProfileLinks(value, syncFailedMessage) },
        onSaveLocation = { value -> viewModel.setProfileLocation(value, syncFailedMessage) },
        onSaveGender = { value -> viewModel.setProfileGender(value, syncFailedMessage) },
        onSaveTags = { value -> viewModel.setProfileTags(value, syncFailedMessage) },
        signedIn = uiState.signedIn,
        chatCount = chatCount,
        agentCount = agentCount,
        artifactCount = artifactCount,
        onOpenChats = onOpenChats,
        onOpenAgents = onOpenAgents,
        onOpenArtifacts = onOpenArtifacts,
        hasLook = uiState.profileLook != null,
        bottomBar = bottomBar,
    )
}
