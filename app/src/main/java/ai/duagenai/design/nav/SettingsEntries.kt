package ai.duagenai.design.nav

import ai.duagenai.design.data.RemoteAccountDataSource
import ai.duagenai.design.data.SkillsRepository
import ai.duagenai.design.feature.agents.AgentsViewModel
import ai.duagenai.design.feature.settings.ProfileRoute
import ai.duagenai.design.feature.settings.SettingsRoute
import ai.duagenai.design.feature.settings.SettingsViewModel
import ai.duagenai.design.screens.AGENT_CHAT_ID
import ai.duagenai.design.feature.settings.ui.APP_LANGUAGES
import ai.duagenai.design.screens.DUA_AI_TITLE
import ai.duagenai.design.screens.LoginScreen
import ai.duagenai.design.feature.settings.ui.decodeConnectors
import ai.duagenai.design.feature.me.ui.profileAgentRows
import ai.duagenai.design.feature.me.ui.profileArtifactRows
import ai.duagenai.design.feature.me.ui.profileChatRows
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey

/**
 * Registers Settings, Profile, ProfileList, SettingsSection sub-pages and Login
 * entries. NotificationInbox lives in `feature/notifications/navigation`.
 *
 * State is read inside each `entry<...>` composable so updates propagate to
 * entries already on the back stack.
 */
internal fun EntryProviderScope<NavKey>.settingsEntries(
    navigator: DuaNavigator,
    agentsViewModel: AgentsViewModel,
    settingsViewModel: SettingsViewModel,
    accountDataSource: RemoteAccountDataSource,
    skillsRepository: SkillsRepository,
    nameSyncFailedText: String,
    connectorState: MutableState<String>,
    recentConnectorsState: MutableState<String>,
    channelState: MutableState<String>,
    languageIdState: MutableState<String>,
    enabledSkillsState: MutableState<String>,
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
        ProfileRoute(
            viewModel = settingsViewModel,
            nameSyncFailedMessage = nameSyncFailedText,
            onBack = navigator::popBack,
            chatCount = profileChatRows().size,
            agentCount = profileAgentRows(agentsState.agents).size,
            artifactCount = profileArtifactRows().size,
            onOpenChats = { navigator.navigate(DuaNavKey.ProfileList(ProfileListKinds.CHATS)) },
            onOpenAgents = { navigator.navigate(DuaNavKey.ProfileList(ProfileListKinds.AGENTS)) },
            onOpenArtifacts = { navigator.navigate(DuaNavKey.ProfileList(ProfileListKinds.ARTIFACTS)) },
            onOpenAvatarPicker = { navigator.navigate(DuaNavKey.AvatarPicker) },
        )
    }

    entry<DuaNavKey.Login> {
        LoginScreen(
            onBack = navigator::popBack,
            onAuthenticated = navigator::popBack,
        )
    }
}
