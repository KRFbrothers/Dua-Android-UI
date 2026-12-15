package ai.duagenai.design.nav

import ai.duagenai.design.data.ConversationsRepository
import ai.duagenai.design.data.ConversationsUiState
import ai.duagenai.design.data.RemoteAccountDataSource
import ai.duagenai.design.data.RemoteGroupsDataSource
import ai.duagenai.design.data.SkillsRepository
import ai.duagenai.design.data.TokenStore
import ai.duagenai.design.duaavatar.AvatarEditorScreen
import ai.duagenai.design.feature.agents.AgentsViewModel
import ai.duagenai.design.feature.home.HomeViewModel
import ai.duagenai.design.feature.settings.AppearanceRoute
import ai.duagenai.design.feature.settings.NotificationsRoute
import ai.duagenai.design.feature.settings.ProfileRoute
import ai.duagenai.design.feature.settings.SettingsRoute
import ai.duagenai.design.feature.settings.SettingsViewModel
import ai.duagenai.design.feature.settings.StorageRoute
import ai.duagenai.design.screens.AGENT_CHAT_ID
import ai.duagenai.design.screens.APP_LANGUAGES
import ai.duagenai.design.screens.AddConnectorScreen
import ai.duagenai.design.screens.CatalogApp
import ai.duagenai.design.screens.ChannelsScreen
import ai.duagenai.design.screens.ConnectorRow
import ai.duagenai.design.screens.ConnectorsScreen
import ai.duagenai.design.screens.DUA_AI_TITLE
import ai.duagenai.design.screens.FriendGroupsScreen
import ai.duagenai.design.screens.FriendsListScreen
import ai.duagenai.design.screens.LanguageScreen
import ai.duagenai.design.screens.LoginScreen
import ai.duagenai.design.screens.NotificationsInboxScreen
import ai.duagenai.design.screens.ProfileListScreen
import ai.duagenai.design.screens.RuntimesScreen
import ai.duagenai.design.screens.SkillConfigScreen
import ai.duagenai.design.screens.decodeChannels
import ai.duagenai.design.screens.decodeConnectors
import ai.duagenai.design.screens.encodeChannels
import ai.duagenai.design.screens.encodeConnectors
import ai.duagenai.design.screens.linesOf
import ai.duagenai.design.screens.profileAgentRows
import ai.duagenai.design.screens.profileArtifactRows
import ai.duagenai.design.screens.profileChatRows
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.launch

/**
 * Registers Settings, Profile, ProfileList, SettingsSection sub-pages, Login,
 * FriendGroups, and NotificationInbox entries.
 *
 * State is read inside each `entry<...>` composable so updates propagate to
 * entries already on the back stack.
 */
internal fun EntryProviderScope<NavKey>.settingsEntries(
    navigator: DuaNavigator,
    homeViewModel: HomeViewModel,
    agentsViewModel: AgentsViewModel,
    settingsViewModel: SettingsViewModel,
    accountDataSource: RemoteAccountDataSource,
    groupsDataSource: RemoteGroupsDataSource,
    conversationsRepository: ConversationsRepository,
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
            onOpenFriendGroups = { navigator.navigate(DuaNavKey.FriendGroups) },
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

    entry<DuaNavKey.AvatarPicker> {
        val state by settingsViewModel.uiState.collectAsStateWithLifecycle()
        AvatarEditorScreen(
            initial = state.profileLook,
            onSave = { value ->
                settingsViewModel.saveProfileLook(value)
                navigator.popBack()
            },
            onCancel = navigator::popBack,
        )
    }

    entry<DuaNavKey.ProfileList> { key ->
        when (key.kind) {
            ProfileListKinds.CHATS -> ProfileListScreen(
                title = "Chats",
                rows = profileChatRows(),
                onBack = navigator::popBack,
                onOpenRow = { row -> navigator.openChat(row.id, row.title) },
            )
            ProfileListKinds.AGENTS -> {
                val agentsState by agentsViewModel.uiState.collectAsStateWithLifecycle()
                ProfileListScreen(
                    title = "Agents",
                    rows = profileAgentRows(agentsState.agents),
                    onBack = navigator::popBack,
                    onOpenRow = { row -> navigator.openChat(row.id, row.title) },
                )
            }
            else -> ProfileListScreen(
                title = "Artifacts",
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
            SettingsSections.CONNECTORS -> {
                val connectors = decodeConnectors(connectorState.value)
                ConnectorsScreen(
                    rows = connectors,
                    onChange = { connectorState.value = encodeConnectors(it) },
                    onAdd = { navigator.navigate(DuaNavKey.SettingsSection(SettingsSections.ADD_CONNECTOR)) },
                    onBack = navigator::popBack,
                )
            }
            SettingsSections.ADD_CONNECTOR -> {
                val connectors = decodeConnectors(connectorState.value)
                val recent = recentConnectorsState.value
                AddConnectorScreen(
                    already = connectors.map { it.key }.toSet(),
                    recentKeys = linesOf(recent),
                    onAdd = { app: CatalogApp ->
                        if (connectors.none { it.key == app.key }) {
                            connectorState.value = encodeConnectors(
                                connectors + ConnectorRow(app.key, app.label, app.subtitle, true),
                            )
                        }
                        val next = listOf(app.key) + linesOf(recent).filter { it != app.key }
                        recentConnectorsState.value = next.take(10).joinToString("\n")
                    },
                    onBack = navigator::popBack,
                )
            }
            SettingsSections.RUNTIMES -> RuntimesScreen(onBack = navigator::popBack)
            SettingsSections.LANGUAGE -> LanguageScreen(
                selectedId = languageIdState.value,
                onSelect = { languageIdState.value = it },
                onBack = navigator::popBack,
            )
            SettingsSections.CHANNELS -> ChannelsScreen(
                rows = decodeChannels(channelState.value),
                onChange = { channelState.value = encodeChannels(it) },
                onBack = navigator::popBack,
            )
            SettingsSections.SKILLS -> {
                val scope = rememberCoroutineScope()
                val agentsState by agentsViewModel.uiState.collectAsStateWithLifecycle()
                val remoteSkills = agentsState.skills
                val enabledSkills = remoteSkills?.filter { it.enabled }?.map { it.id }
                    ?: enabledSkillsState.value.split(',').filter { it.isNotEmpty() }
                SkillConfigScreen(
                    skills = remoteSkills.orEmpty(),
                    enabledIds = enabledSkills.toSet(),
                    onToggle = { id ->
                        val match = remoteSkills?.firstOrNull { it.id == id }
                        if (match != null) {
                            scope.launch { skillsRepository.setEnabled(match, !match.enabled) }
                        } else {
                            val next = if (id in enabledSkills) enabledSkills - id else enabledSkills + id
                            enabledSkillsState.value = next.joinToString(",")
                        }
                    },
                    onBack = navigator::popBack,
                )
            }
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
        val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()
        val conversationsState = homeState.conversationsState
        FriendGroupsScreen(
            groups = (conversationsState as? ConversationsUiState.Loaded)
                ?.conversations?.filter { it.isFriendGroup }.orEmpty(),
            loading = conversationsState is ConversationsUiState.Loading,
            loadError = (conversationsState as? ConversationsUiState.Error)?.message,
            onRetry = homeViewModel::retry,
            onBack = navigator::popBack,
            onOpenGroup = { group -> navigator.openChat(group.id, group.title) },
            onCreateGroup = { name ->
                val group = groupsDataSource.create(name)
                conversationsRepository.refresh()
                group
            },
        )
    }

    entry<DuaNavKey.Friends> {
        val sessionToken by TokenStore.session.collectAsStateWithLifecycle()
        val friendsScope = rememberCoroutineScope()
        FriendsListScreen(
            dataSource = groupsDataSource,
            signedIn = sessionToken != null,
            onBack = navigator::popBack,
            onConversationSaved = { friendsScope.launch { conversationsRepository.refresh() } },
            onOpenDm = { dm -> navigator.openChat(dm.id, dm.title) },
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
