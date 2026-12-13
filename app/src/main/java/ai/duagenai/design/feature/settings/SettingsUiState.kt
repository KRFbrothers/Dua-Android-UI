package ai.duagenai.design.feature.settings

import ai.duagenai.design.data.SettingsStore
import ai.duagenai.design.screens.NotificationSetting
import ai.duagenai.design.screens.ThemeMode
import ai.duagenai.design.screens.defaultNotificationState
import ai.duagenai.design.screens.notificationSummary
import androidx.compose.runtime.Immutable
import kotlin.math.round

/**
 * Immutable snapshot of Settings, Profile, Appearance, Notifications and
 * Storage — plus the agent mute/pin sets the agent-profile screen reads.
 */
@Immutable
data class SettingsUiState(
    val themeMode: ThemeMode = ThemeMode.System,
    val storageUsedGb: Double = SettingsStore.DEFAULT_STORAGE_USED_GB,
    val storageTotalGb: Double = SettingsStore.DEFAULT_STORAGE_TOTAL_GB,
    val notifications: Map<NotificationSetting, Boolean> = defaultNotificationState,
    val profilePhotoPath: String? = null,
    val profilePhotoVersion: Long = 0L,
    val profileLook: String? = null,
    val replyLanguage: String? = null,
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
    val storageLabel: String get() = settingsStorageLabel(storageUsedGb, storageTotalGb)
    val notificationsLabel: String get() = notificationSummary(notifications)
}

/** One-time snackbar or toast. Never replayed on rotation. */
sealed interface SettingsUiEvent {
    data class ShowMessage(val message: String) : SettingsUiEvent
    data object SignedOut : SettingsUiEvent
    data object AccountDeleted : SettingsUiEvent
}

/**
 * `3.2` / `15.0` -> `"3.2 GB of 15 GB"` — the Settings row's Storage subtitle.
 * Moved out of [ai.duagenai.design.nav.DuaGenAINavHost] so the ViewModel can
 * expose the same label the row already showed.
 */
internal fun settingsStorageLabel(usedGb: Double, totalGb: Double): String {
    fun fmt(v: Double): String {
        val r = round(v * 10) / 10.0
        return if (r % 1.0 == 0.0) "${r.toInt()} GB" else "$r GB"
    }
    return "${fmt(usedGb)} of ${fmt(totalGb)}"
}
