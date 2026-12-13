package ai.duagenai.design.feature.settings

import ai.duagenai.design.R
import ai.duagenai.design.screens.AppearanceScreen
import ai.duagenai.design.screens.NotificationSetting
import ai.duagenai.design.screens.NotificationsScreen
import ai.duagenai.design.screens.ProfileScreen
import ai.duagenai.design.screens.SettingsScreen
import ai.duagenai.design.screens.StorageScreen
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ai.duagenai.design.data.RemoteAccountDataSource
import ai.duagenai.design.data.RemoteInvitesDataSource

/**
 * Thin wrapper: collects [SettingsViewModel.uiState] and feeds the existing
 * [SettingsScreen]. Navigation callbacks stay with the nav host.
 */
@Composable
fun SettingsRoute(
    viewModel: SettingsViewModel,
    modifier: Modifier = Modifier,
    accountDataSource: RemoteAccountDataSource? = null,
    connectorSummary: String = "2/5",
    languageLabel: String = "English",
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
    onOpenFriendGroups: () -> Unit = {},
    invitesDataSource: RemoteInvitesDataSource? = null,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val deleteFailedMsg = stringResource(R.string.settings_delete_account_failed)
    SettingsScreen(
        modifier = modifier,
        photoPath = uiState.profilePhotoPath,
        photoVersion = uiState.profilePhotoVersion,
        displayName = uiState.profileName,
        accountDataSource = accountDataSource ?: RemoteAccountDataSource(),
        connectorSummary = connectorSummary,
        languageLabel = languageLabel,
        themeModeLabel = uiState.themeModeLabel,
        storageLabel = uiState.storageLabel,
        notificationsLabel = uiState.notificationsLabel,
        onOpenProfile = onOpenProfile,
        onOpenLogin = onOpenLogin,
        onBack = onBack,
        onOpenConnectors = onOpenConnectors,
        onOpenRuntimes = onOpenRuntimes,
        onOpenSkills = onOpenSkills,
        onOpenLanguage = onOpenLanguage,
        onOpenChannels = onOpenChannels,
        onOpenAgentApi = onOpenAgentApi,
        onOpenAppearance = onOpenAppearance,
        onOpenStorage = onOpenStorage,
        onOpenNotifications = onOpenNotifications,
        onOpenFriendGroups = onOpenFriendGroups,
        invitesDataSource = invitesDataSource,
        onPerformSignOut = { viewModel.signOut() },
        onReplayOnboarding = viewModel::replayOnboarding,
        onDeleteAccount = { viewModel.deleteAccount(deleteFailedMsg) },
        taskCompletionAlerts = uiState.notifications[NotificationSetting.TaskUpdates] != false,
        onToggleTaskCompletionAlerts = { enabled ->
            viewModel.setNotification(NotificationSetting.TaskUpdates, enabled)
        },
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
fun StorageRoute(
    viewModel: SettingsViewModel,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    StorageScreen(
        modifier = modifier,
        usedGb = uiState.storageUsedGb,
        totalGb = uiState.storageTotalGb,
        onClearCache = viewModel::clearCache,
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
    onOpenAvatarPicker: () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    ProfileScreen(
        modifier = modifier,
        photoPath = uiState.profilePhotoPath,
        photoVersion = uiState.profilePhotoVersion,
        displayName = uiState.profileName,
        about = uiState.profileAbout,
        username = uiState.profileUsername,
        phone = uiState.profilePhone,
        links = uiState.profileLinks,
        onBack = onBack,
        onPhotoChosen = { bitmap: Bitmap -> viewModel.saveProfilePhoto(bitmap) },
        onPhotoUriChosen = { uri -> viewModel.saveProfilePhotoFromUri(uri) },
        onClearPhoto = viewModel::clearProfilePhoto,
        onSaveName = { value -> viewModel.setProfileName(value, nameSyncFailedMessage) },
        onSaveAbout = viewModel::setProfileAbout,
        onSaveUsername = viewModel::setProfileUsername,
        onSavePhone = viewModel::setProfilePhone,
        onSaveLinks = viewModel::setProfileLinks,
        signedIn = uiState.signedIn,
        chatCount = chatCount,
        agentCount = agentCount,
        artifactCount = artifactCount,
        onOpenChats = onOpenChats,
        onOpenAgents = onOpenAgents,
        onOpenArtifacts = onOpenArtifacts,
        hasLook = uiState.profileLook != null,
        onOpenAvatarPicker = onOpenAvatarPicker,
        bottomBar = bottomBar,
    )
}
