package ai.duagenai.design.feature.settings.navigation

import androidx.compose.runtime.Composable
import ai.duagenai.design.core.data.RemoteAccountDataSource
import ai.duagenai.design.feature.artifacts.ui.ArtifactsViewModel
import ai.duagenai.design.feature.agents.ui.AgentsViewModel
import ai.duagenai.design.feature.home.ui.HomeViewModel
import ai.duagenai.design.core.model.profileAgentRows
import ai.duagenai.design.core.model.profileArtifactRows
import ai.duagenai.design.core.model.profileChatRows
import ai.duagenai.design.feature.settings.ui.ProfileRoute
import ai.duagenai.design.feature.settings.ui.SettingsRoute
import ai.duagenai.design.feature.settings.ui.SettingsViewModel
import ai.duagenai.design.nav.DuaNavKey
import ai.duagenai.design.nav.DuaNavigator
import ai.duagenai.design.nav.ProfileListKinds
import ai.duagenai.design.nav.SettingsSections
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey

/** Registers the settingsScreen entries (moved unchanged from SettingsEntries.kt). */
internal fun EntryProviderScope<NavKey>.settingsScreenEntries(
    navigator: DuaNavigator,
    agentsViewModel: AgentsViewModel,
    homeViewModel: HomeViewModel,
    artifactsViewModel: ArtifactsViewModel,
    settingsViewModel: SettingsViewModel,
    accountDataSource: RemoteAccountDataSource,
    nameSyncFailedText: String,
    embeddedLogin: @Composable (onBack: () -> Unit, onAuthenticated: () -> Unit) -> Unit = { _, _ -> },
) {
    entry<DuaNavKey.Settings> {
        SettingsRoute(
            viewModel = settingsViewModel,
            accountDataSource = accountDataSource,
            onOpenProfile = { navigator.navigate(DuaNavKey.Profile) },
            onOpenLogin = { navigator.navigate(DuaNavKey.Login, singleTop = true) },
            onBack = navigator::popBack,
            onOpenRuntimes = { navigator.navigate(DuaNavKey.SettingsSection(SettingsSections.RUNTIMES)) },
            onOpenSkills = { navigator.navigate(DuaNavKey.SettingsSection(SettingsSections.SKILLS)) },
            onOpenAppearance = { navigator.navigate(DuaNavKey.SettingsSection(SettingsSections.APPEARANCE)) },
            onOpenNotifications = { navigator.navigate(DuaNavKey.SettingsSection(SettingsSections.NOTIFICATIONS)) },
            embeddedLogin = embeddedLogin,
        )
    }
    entry<DuaNavKey.Profile> {
        val agentsState by agentsViewModel.uiState.collectAsStateWithLifecycle()
        val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()
        val artifactsState by artifactsViewModel.uiState.collectAsStateWithLifecycle()
        ProfileRoute(
            viewModel = settingsViewModel,
            nameSyncFailedMessage = nameSyncFailedText,
            onBack = navigator::popBack,
            chatCount = profileChatRows(homeState.conversations).size,
            agentCount = profileAgentRows(agentsState.agents).size,
            artifactCount = profileArtifactRows(artifactsState.artifacts).size,
            onOpenChats = { navigator.navigate(DuaNavKey.ProfileList(ProfileListKinds.CHATS)) },
            onOpenAgents = { navigator.navigate(DuaNavKey.ProfileList(ProfileListKinds.AGENTS)) },
            onOpenArtifacts = { navigator.navigate(DuaNavKey.ProfileList(ProfileListKinds.ARTIFACTS)) },
        )
    }
}
