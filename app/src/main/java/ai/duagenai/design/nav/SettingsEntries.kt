package ai.duagenai.design.nav

import ai.duagenai.design.data.ConversationsRepository
import ai.duagenai.design.data.ConversationsUiState
import ai.duagenai.design.data.RemoteAccountDataSource
import ai.duagenai.design.data.RemoteGroupsDataSource
import ai.duagenai.design.feature.settings.AppearanceRoute
import ai.duagenai.design.feature.settings.NotificationsRoute
import ai.duagenai.design.feature.settings.ProfileRoute
import ai.duagenai.design.feature.settings.SettingsRoute
import ai.duagenai.design.feature.settings.SettingsViewModel
import ai.duagenai.design.feature.settings.StorageRoute
import ai.duagenai.design.screens.AGENT_CHAT_ID
import ai.duagenai.design.screens.AddConnectorScreen
import ai.duagenai.design.screens.CatalogApp
import ai.duagenai.design.screens.ChannelRow
import ai.duagenai.design.screens.ChannelsScreen
import ai.duagenai.design.screens.ConnectorRow
import ai.duagenai.design.screens.ConnectorsScreen
import ai.duagenai.design.screens.DUA_AI_TITLE
import ai.duagenai.design.screens.FriendGroupsScreen
import ai.duagenai.design.screens.LanguageScreen
import ai.duagenai.design.screens.LoginScreen
import ai.duagenai.design.screens.NotificationsInboxScreen
import ai.duagenai.design.screens.ProfileListScreen
import ai.duagenai.design.screens.RuntimesScreen
import ai.duagenai.design.screens.SkillConfigScreen
import ai.duagenai.design.screens.encodeChannels
import ai.duagenai.design.screens.encodeConnectors
import ai.duagenai.design.screens.linesOf
import ai.duagenai.design.screens.profileAgentRows
import ai.duagenai.design.screens.profileArtifactRows
import ai.duagenai.design.screens.profileChatRows
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey

/**
 * Registers Settings, Profile, ProfileList, SettingsSection sub-pages, Login,
 * FriendGroups, and NotificationInbox entries.
 */
internal fun EntryProviderScope<NavKey>.settingsEntries(
    navigator: DuaNavigator,
    settingsViewModel: SettingsViewModel,
    accountDataSource: RemoteAccountDataSource,
    groupsDataSource: RemoteGroupsDataSource,
    conversationsRepository: ConversationsRepository,
    conversationsState: ConversationsUiState,
    retryConversations: () -> Unit,
    nameSyncFailedText: String,
    madeAgents: String,
    connectors: List<ConnectorRow>,
    onConnectorsChange: (String) -> Unit,
    recentConnectors: String,
    onRecentConnectorsChange: (String) -> Unit,
    channels: List<ChannelRow>,
    onChannelsChange: (String) -> Unit,
    languageId: String,
    languageLabel: String,
    onLanguageChange: (String) -> Unit,
    enabledSkills: List<String>,
    setEnabledSkills: (List<String>) -> Unit,
) {
    entry<DuaNavKey.Settings> {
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
            onOpenFriendGroups = { navigator.navigate(DuaNavKey.FriendGroups) },
            onOpenAppearance = { navigator.navigate(DuaNavKey.SettingsSection(SettingsSections.APPEARANCE)) },
            onOpenStorage = { navigator.navigate(DuaNavKey.SettingsSection(SettingsSections.STORAGE)) },
            onOpenNotifications = { navigator.navigate(DuaNavKey.SettingsSection(SettingsSections.NOTIFICATIONS)) },
        )
    }

    entry<DuaNavKey.Profile> {
        ProfileRoute(
            viewModel = settingsViewModel,
            nameSyncFailedMessage = nameSyncFailedText,
            onBack = navigator::popBack,
            chatCount = profileChatRows().size,
            agentCount = profileAgentRows(linesOf(madeAgents)).size,
            artifactCount = profileArtifactRows().size,
            onOpenChats = { navigator.navigate(DuaNavKey.ProfileList(ProfileListKinds.CHATS)) },
            onOpenAgents = { navigator.navigate(DuaNavKey.ProfileList(ProfileListKinds.AGENTS)) },
            onOpenArtifacts = { navigator.navigate(DuaNavKey.ProfileList(ProfileListKinds.ARTIFACTS)) },
        )
    }

    entry<DuaNavKey.ProfileList> { key ->
        when (key.kind) {
            ProfileListKinds.CHATS -> ProfileListScreen(
                title = "Chats",
                kicker = "Conversations",
                rows = profileChatRows(),
                onBack = navigator::popBack,
                onOpenRow = { row -> navigator.openChat(row.id, row.title) },
            )
            ProfileListKinds.AGENTS -> ProfileListScreen(
                title = "Agents",
                kicker = "Your agents",
                rows = profileAgentRows(linesOf(madeAgents)),
                onBack = navigator::popBack,
                onOpenRow = { row -> navigator.openChat(row.id, row.title) },
            )
            else -> ProfileListScreen(
                title = "Artifacts",
                kicker = "Saved outputs",
                rows = profileArtifactRows(),
                onBack = navigator::popBack,
                onOpenRow = { _ -> },
            )
        }
    }

    entry<DuaNavKey.SettingsSection> { key ->
        when (key.section) {
            SettingsSections.APPEARANCE -> AppearanceRoute(
                viewModel = settingsViewModel,
                onBack = navigator::popBack,
            )
            SettingsSections.STORAGE -> StorageRoute(
                viewModel = settingsViewModel,
                onBack = navigator::popBack,
            )
            SettingsSections.NOTIFICATIONS -> NotificationsRoute(
                viewModel = settingsViewModel,
                onBack = navigator::popBack,
            )
            SettingsSections.CONNECTORS -> ConnectorsScreen(
                rows = connectors,
                onChange = { onConnectorsChange(encodeConnectors(it)) },
                onAdd = { navigator.navigate(DuaNavKey.SettingsSection(SettingsSections.ADD_CONNECTOR)) },
                onBack = navigator::popBack,
            )
            SettingsSections.ADD_CONNECTOR -> AddConnectorScreen(
                already = connectors.map { it.key }.toSet(),
                recentKeys = linesOf(recentConnectors),
                onAdd = { app: CatalogApp ->
                    if (connectors.none { it.key == app.key }) {
                        onConnectorsChange(
                            encodeConnectors(
                                connectors + ConnectorRow(app.key, app.label, app.subtitle, true),
                            ),
                        )
                    }
                    val next = listOf(app.key) + linesOf(recentConnectors).filter { it != app.key }
                    onRecentConnectorsChange(next.take(10).joinToString("\n"))
                },
                onBack = navigator::popBack,
            )
            SettingsSections.RUNTIMES -> RuntimesScreen(onBack = navigator::popBack)
            SettingsSections.LANGUAGE -> LanguageScreen(
                selectedId = languageId,
                onSelect = onLanguageChange,
                onBack = navigator::popBack,
            )
            SettingsSections.CHANNELS -> ChannelsScreen(
                rows = channels,
                onChange = { onChannelsChange(encodeChannels(it)) },
                onBack = navigator::popBack,
            )
            SettingsSections.SKILLS -> SkillConfigScreen(
                enabledIds = enabledSkills.toSet(),
                onToggle = { id ->
                    setEnabledSkills(if (id in enabledSkills) enabledSkills - id else enabledSkills + id)
                },
                onBack = navigator::popBack,
            )
            else -> Unit
        }
    }

    entry<DuaNavKey.Login> {
        LoginScreen(
            onBack = navigator::popBack,
            onAuthenticated = navigator::popBack,
        )
    }

    entry<DuaNavKey.FriendGroups> {
        FriendGroupsScreen(
            groups = (conversationsState as? ConversationsUiState.Loaded)
                ?.conversations?.filter { it.isFriendGroup }.orEmpty(),
            loading = conversationsState is ConversationsUiState.Loading,
            loadError = (conversationsState as? ConversationsUiState.Error)?.message,
            onRetry = retryConversations,
            onBack = navigator::popBack,
            onOpenGroup = { group -> navigator.openChat(group.id, group.title) },
            onCreateGroup = { name ->
                val group = groupsDataSource.create(name)
                conversationsRepository.refresh()
                group
            },
        )
    }

    entry<DuaNavKey.NotificationInbox> {
        NotificationsInboxScreen(
            load = accountDataSource::fetchNotifications,
            markRead = accountDataSource::markNotificationRead,
            onBack = navigator::popBack,
        )
    }
}
