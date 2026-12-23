package ai.duagenai.design.feature.settings.ui

import ai.duagenai.design.core.model.NotificationSetting
import ai.duagenai.design.core.model.ThemeMode
import ai.duagenai.design.core.model.defaultNotificationState
import androidx.compose.runtime.Immutable

/**
 * Immutable snapshot of Settings, Profile, Appearance and
 * Notifications — plus the agent mute/pin sets the agent-profile screen reads.
 */
@Immutable
data class SettingsUiState(
    val themeMode: ThemeMode = ThemeMode.System,
    val notifications: Map<NotificationSetting, Boolean> = defaultNotificationState,
    val profilePhotoPath: String? = null,
    val profilePhotoVersion: Long = 0L,
    val profileLook: String? = null,
    val replyLanguage: String? = null,
    val autoAgent: Boolean = true,
    val profileName: String = "",
    val profileAbout: String = "",
    val profileUsername: String = "",
    val profilePhone: String = "",
    val profileLinks: String = "",
    val profileLocation: String = "",
    val profileGender: String = "",
    val profileTags: String = "",
    val mutedAgents: Set<String> = emptySet(),
    val pinnedAgents: Set<String> = emptySet(),
    val signedIn: Boolean = false,
) {
    val themeModeLabel: String get() = themeMode.label
    val notificationsLabel: String get() = notificationSummary(notifications)
}

/** One-time snackbar or toast. Never replayed on rotation. */
sealed interface SettingsUiEvent {
    data class ShowMessage(val message: String) : SettingsUiEvent
    data object SignedOut : SettingsUiEvent
    data object AccountDeleted : SettingsUiEvent
}
