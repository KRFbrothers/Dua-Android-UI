package ai.duagenai.design.feature.settings.navigation

import ai.duagenai.design.core.data.RemoteAccountDataSource
import ai.duagenai.design.feature.artifacts.ui.ArtifactsViewModel
import ai.duagenai.design.feature.agents.ui.AgentsViewModel
import ai.duagenai.design.feature.home.ui.HomeViewModel
import ai.duagenai.design.feature.me.ui.profileAgentRows
import ai.duagenai.design.feature.me.ui.profileArtifactRows
import ai.duagenai.design.feature.me.ui.profileChatRows
import ai.duagenai.design.feature.settings.ui.APP_LANGUAGES
import ai.duagenai.design.feature.settings.ui.ProfileRoute
import ai.duagenai.design.feature.settings.ui.SettingsRoute
import ai.duagenai.design.feature.settings.ui.SettingsViewModel
import ai.duagenai.design.feature.settings.ui.decodeConnectors
import ai.duagenai.design.nav.DuaNavKey
import ai.duagenai.design.nav.DuaNavigator
import ai.duagenai.design.nav.ProfileListKinds
import ai.duagenai.design.nav.SettingsSections
import ai.duagenai.design.nav.WorkspaceTabs
import ai.duagenai.design.core.common.AGENT_CHAT_ID
import ai.duagenai.design.core.common.DUA_AI_TITLE
import androidx.compose.runtime.MutableState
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
    connectorState: MutableState<String>,
    languageIdState: MutableState<String>,
) {
    entry<DuaNavKey.Settings> {
        val connectors = decodeConnectors(connectorState.value)
        val languageId = languageIdState.value
        val languageLabel = APP_LANGUAGES.firstOrNull { it.id == languageId }?.label ?: "English"
        SettingsRoute(
            viewModel = settingsViewModel,
            accountDataSource = accountDataSource,
            connectorSummary = "${connectors.count { it.connected }}/${connectors.size}",
            languageLabel = languageLabel,
            onOpenProfile = { navigator.navigate(DuaNavKey.Profile) },
            onOpenLogin = { navigator.navigate(DuaNavKey.Login) },
            onBack = navigator::popBack,
            onOpenConnectors = { navigator.navigate(DuaNavKey.SettingsSection(SettingsSections.CONNECTORS)) },
            onOpenRuntimes = { navigator.navigate(DuaNavKey.SettingsSection(SettingsSections.RUNTIMES)) },
            onOpenSkills = { navigator.navigate(DuaNavKey.SettingsSection(SettingsSections.SKILLS)) },
            onOpenLanguage = { navigator.navigate(DuaNavKey.SettingsSection(SettingsSections.LANGUAGE)) },
            onOpenChannels = { navigator.navigate(DuaNavKey.SettingsSection(SettingsSections.CHANNELS)) },
            onOpenAgentApi = {
                navigator.navigate(DuaNavKey.AgentWorkspace(AGENT_CHAT_ID, DUA_AI_TITLE, WorkspaceTabs.API))
            },
            onOpenAppearance = { navigator.navigate(DuaNavKey.SettingsSection(SettingsSections.APPEARANCE)) },
            onOpenStorage = { navigator.navigate(DuaNavKey.SettingsSection(SettingsSections.STORAGE)) },
            onOpenNotifications = { navigator.navigate(DuaNavKey.SettingsSection(SettingsSections.NOTIFICATIONS)) },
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
            onOpenAvatarPicker = { navigator.navigate(DuaNavKey.AvatarPicker) },
        )
    }
}
