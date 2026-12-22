package ai.duagenai.design.feature.me.navigation

import ai.duagenai.design.feature.agents.ui.AgentsViewModel
import ai.duagenai.design.feature.me.ui.PublicProfileScreen
import ai.duagenai.design.feature.settings.ui.SettingsViewModel
import ai.duagenai.design.nav.DuaNavKey
import ai.duagenai.design.nav.DuaNavigator
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey

/** Registers the me entries (moved unchanged from MainTabEntries.kt). */
internal fun EntryProviderScope<NavKey>.meEntries(
    navigator: DuaNavigator,
    agentsViewModel: AgentsViewModel,
    settingsViewModel: SettingsViewModel,
) {
    entry<DuaNavKey.Me> {
        val agentsState by agentsViewModel.uiState.collectAsStateWithLifecycle()
        val settingsState by settingsViewModel.uiState.collectAsStateWithLifecycle()
        PublicProfileScreen(
            onBack = navigator::popBack,
            onOpenSettings = { navigator.navigate(DuaNavKey.Settings) },
            displayName = settingsState.profileName,
            username = settingsState.profileUsername,
            agents = agentsState.agents.map { it.name },
            photoPath = settingsState.profilePhotoPath,
            onEditProfile = { navigator.navigate(DuaNavKey.Profile) },
            onOpenNotifications = { navigator.navigate(DuaNavKey.NotificationInbox) },
        )
    }
}
