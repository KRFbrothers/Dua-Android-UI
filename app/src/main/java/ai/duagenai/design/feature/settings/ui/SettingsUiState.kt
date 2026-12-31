package ai.duagenai.design.feature.settings.ui

import ai.duagenai.design.core.model.EngineRuntime
import ai.duagenai.design.core.model.NotificationSetting
import ai.duagenai.design.core.model.ReadingMode
import ai.duagenai.design.core.model.ThemeMode
import ai.duagenai.design.core.model.defaultNotificationState
import ai.duagenai.design.core.ui.SharedSettingsState
import androidx.compose.runtime.Immutable

/**
 * Immutable snapshot of Settings, Profile, Appearance and
 * Notifications — plus the agent mute/pin sets the agent-profile screen reads.
 */
@Immutable
data class SettingsUiState(
    val themeMode: ThemeMode = ThemeMode.System,
    override val readingMode: ReadingMode = ReadingMode.Default,
    val notifications: Map<NotificationSetting, Boolean> = defaultNotificationState,
    override val profilePhotoPath: String? = null,
    val profilePhotoVersion: Long = 0L,
    val profileLook: String? = null,
    override val replyLanguage: String? = null,
    override val autoAgent: Boolean = true,
    override val duplexBetaEnabled: Boolean = false,
    override val profileName: String = "",
    val profileAbout: String = "",
    override val profileUsername: String = "",
    val profilePhone: String = "",
    val profileLinks: String = "",
    val profileLocation: String = "",
    val profileGender: String = "",
    val profileTags: String = "",
    override val mutedAgents: Set<String> = emptySet(),
    override val pinnedAgents: Set<String> = emptySet(),
    override val agentEngineRuntimes: Map<String, EngineRuntime> = emptyMap(),
    val signedIn: Boolean = false,
    /** True from the confirmed Delete Permanently until the server answers. */
    val deletingAccount: Boolean = false,
    /** Why the last delete failed; the open dialog shows it. */
    val deleteAccountError: String? = null,
) : SharedSettingsState {
    val themeModeLabel: String get() = themeMode.label
    val notificationsLabel: String get() = notificationSummary(notifications)
}

/** One-time snackbar or toast. Never replayed on rotation. */
sealed interface SettingsUiEvent {
    data class ShowMessage(
        val message: String,
    ) : SettingsUiEvent

    data object SignedOut : SettingsUiEvent

    data object AccountDeleted : SettingsUiEvent
}
