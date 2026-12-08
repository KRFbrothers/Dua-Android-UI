package ai.duagenai.design.nav

import ai.duagenai.design.DuaGenAIApplication
import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.rememberReduceMotion
import ai.duagenai.design.core.ui.DrawerDestination
import ai.duagenai.design.core.ui.DuaAgentSkills
import ai.duagenai.design.core.ui.DuaOrbDefaults
import ai.duagenai.design.core.ui.DuaOrbState
import ai.duagenai.design.core.ui.EmeraldParticleOrb
import ai.duagenai.design.core.ui.SidebarDrawer
import ai.duagenai.design.data.AgentsRepository
import ai.duagenai.design.data.ArtifactItem
import ai.duagenai.design.data.ArtifactsRepository
import ai.duagenai.design.data.ChatTranscriptStore
import ai.duagenai.design.data.ConversationsRepository
import ai.duagenai.design.data.MemoryItem
import ai.duagenai.design.data.MemoryRepository
import ai.duagenai.design.data.RemoteAccountDataSource
import ai.duagenai.design.data.RemoteAgentsDataSource
import ai.duagenai.design.data.RemoteArtifactsDataSource
import ai.duagenai.design.data.RemoteConversationsDataSource
import ai.duagenai.design.data.RemoteGroupsDataSource
import ai.duagenai.design.data.RemoteMemoryDataSource
import ai.duagenai.design.data.RemoteSkillsDataSource
import ai.duagenai.design.data.SettingsStore
import ai.duagenai.design.data.SkillsRepository
import ai.duagenai.design.data.TokenStore
import ai.duagenai.design.feature.agents.AgentsViewModel
import ai.duagenai.design.feature.artifacts.ArtifactsViewModel
import ai.duagenai.design.feature.home.HomeViewModel
import ai.duagenai.design.feature.memory.MemoryViewModel
import ai.duagenai.design.feature.settings.SettingsUiEvent
import ai.duagenai.design.feature.settings.SettingsViewModel
import ai.duagenai.design.screens.AGENT_CHAT_ID
import ai.duagenai.design.screens.APP_LANGUAGES
import ai.duagenai.design.screens.ChatRow
import ai.duagenai.design.screens.DEFAULT_CHANNEL_STATE
import ai.duagenai.design.screens.DEFAULT_CONNECTOR_STATE
import ai.duagenai.design.screens.DUA_AI_TITLE
import ai.duagenai.design.screens.HomeBottomNav
import ai.duagenai.design.screens.HomeMode
import ai.duagenai.design.screens.LocalFailedChatIds
import ai.duagenai.design.screens.ThemeMode
import ai.duagenai.design.screens.decodeChannels
import ai.duagenai.design.screens.decodeConnectors
import ai.duagenai.design.screens.demoArtifacts
import ai.duagenai.design.screens.sampleMemories
import ai.duagenai.design.screens.withMadeAgentIds
import android.widget.Toast
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.HasDefaultViewModelProviderFactory
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.MutableCreationExtras
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import kotlinx.coroutines.launch

/**
 * The app's single Navigation 3 host, wrapped in the sidebar drawer.
 *
 * @param backStack hoisted so tests and deep links can drive or inspect it.
 */
@Composable
@Suppress("ComposableCallWithoutComposePlugin")
fun DuaGenAINavHost(
    modifier: Modifier = Modifier,
    backStack: NavBackStack<NavKey> = rememberNavBackStack(DuaNavKey.Home),
    signedOutArtifacts: List<ArtifactItem> = emptyList(),
    signedOutMemories: List<MemoryItem> = emptyList(),
    conversationsRepositoryOverride: ConversationsRepository? = null,
    accountDataSourceOverride: RemoteAccountDataSource? = null,
    agentsRepositoryOverride: AgentsRepository? = null,
    skillsRepositoryOverride: SkillsRepository? = null,
) {
    val context = LocalContext.current
    val container = remember(context) { (context.applicationContext as? DuaGenAIApplication)?.containerOrNull }
    val settings = remember(context, container) {
        container?.settingsStore ?: SettingsStore(context.applicationContext)
    }
    val accountDataSource = remember(accountDataSourceOverride, container) {
        accountDataSourceOverride ?: container?.accountDataSource ?: RemoteAccountDataSource()
    }
    val groupsDataSource = remember { RemoteGroupsDataSource() }
    val nameSyncFailedText = stringResource(R.string.profile_name_sync_failed)
    val agentTeamDefaultTitle = stringResource(R.string.agent_team_default_title)

    val sessionToken by TokenStore.session.collectAsStateWithLifecycle()
    val artifactsRepository = remember(sessionToken, signedOutArtifacts, container) {
        container?.takeIf { signedOutArtifacts.isEmpty() }?.artifactsRepository ?: ArtifactsRepository(
            dataSource = if (sessionToken != null) RemoteArtifactsDataSource() else null,
            seed = signedOutArtifacts,
        )
    }
    val memoryRepository = remember(sessionToken, signedOutMemories, container) {
        container?.takeIf { signedOutMemories.isEmpty() }?.memoryRepository ?: MemoryRepository(
            dataSource = if (sessionToken != null) RemoteMemoryDataSource() else null,
            seed = signedOutMemories,
        )
    }
    val conversationsRepository = conversationsRepositoryOverride ?: remember(sessionToken, container) {
        container?.conversationsRepository ?: ConversationsRepository(
            dataSource = if (sessionToken != null) RemoteConversationsDataSource() else null,
        )
    }
    val agentsRepository = agentsRepositoryOverride ?: remember(sessionToken, container) {
        container?.agentsRepository ?: AgentsRepository(
            dataSource = if (sessionToken != null) RemoteAgentsDataSource() else null,
        )
    }
    val skillsRepository = skillsRepositoryOverride ?: remember(sessionToken, container) {
        container?.skillsRepository ?: SkillsRepository(
            dataSource = if (sessionToken != null) RemoteSkillsDataSource() else null,
        )
    }

    val tabFactory = remember(context) {
        (context.applicationContext as? DuaGenAIApplication)?.containerOrNull?.viewModelFactory
    }
    val homeViewModel: HomeViewModel = viewModel(factory = tabFactory ?: HomeViewModel.Factory)
    val agentsViewModel: AgentsViewModel = viewModel(factory = tabFactory ?: AgentsViewModel.Factory)
    val memoryViewModel: MemoryViewModel = viewModel(factory = tabFactory ?: MemoryViewModel.Factory)
    val tabOwner = checkNotNull(LocalViewModelStoreOwner.current)
    val tabExtras = MutableCreationExtras(
        if (tabOwner is HasDefaultViewModelProviderFactory) tabOwner.defaultViewModelCreationExtras else CreationExtras.Empty,
    ).apply { set(ArtifactsViewModel.SETTINGS_KEY, settings) }
    val artifactsViewModel: ArtifactsViewModel = viewModel(
        factory = tabFactory ?: ArtifactsViewModel.Factory,
        extras = tabExtras,
    )
    val settingsViewModel: SettingsViewModel = viewModel(factory = tabFactory ?: SettingsViewModel.Factory)
    val transcriptStore: ChatTranscriptStore = viewModel()

    LaunchedEffect(settings, accountDataSource) {
        settingsViewModel.bind(
            settings = settings,
            account = accountDataSource,
            clearSession = { TokenStore.clearEncryptedToken(context.applicationContext) },
            isSignedIn = { TokenStore.isSignedIn },
        )
    }
    LaunchedEffect(conversationsRepository) {
        homeViewModel.bind(conversationsRepository)
        conversationsRepository.load()
    }
    LaunchedEffect(agentsRepository) {
        agentsViewModel.bindAgents(agentsRepository)
        homeViewModel.bindAgents(agentsRepository)
        agentsRepository.load()
    }
    LaunchedEffect(skillsRepository) {
        agentsViewModel.bindSkills(skillsRepository)
        skillsRepository.load()
    }
    LaunchedEffect(artifactsRepository) {
        artifactsViewModel.bind(artifactsRepository)
        artifactsRepository.load()
    }

    val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()
    val conversationsState = homeState.conversationsState
    val conversations = homeState.conversations
    val mode = homeState.mode
    val artifactsTabState by artifactsViewModel.uiState.collectAsStateWithLifecycle()
    val hasUnreadSpace = artifactsTabState.hasUnreadSpace
    val settingsState by settingsViewModel.uiState.collectAsStateWithLifecycle()
    val themeMode = settingsState.themeMode
    val profilePhotoPath = settingsState.profilePhotoPath
    val mutedAgents = settingsState.mutedAgents
    val pinnedAgents = settingsState.pinnedAgents
    val profileName = settingsState.profileName
    val profileUsername = settingsState.profileUsername

    val scope = rememberCoroutineScope()
    val navigator = remember(backStack) { DuaNavigator(backStack) }
    val openSignIn: () -> Unit = { navigator.navigate(DuaNavKey.Settings) }

    LaunchedEffect(settingsViewModel, navigator) {
        settingsViewModel.events.collect { event ->
            when (event) {
                is SettingsUiEvent.ShowMessage ->
                    Toast.makeText(context, event.message, Toast.LENGTH_SHORT).show()
                SettingsUiEvent.SignedOut -> navigator.resetToHome()
            }
        }
    }

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    var enabledSkillsRaw by rememberPersistedString("enabled_skills", DuaAgentSkills.ids.joinToString(","))
    val enabledSkills: List<String> = enabledSkillsRaw.split(',').filter { it.isNotEmpty() }
    val setEnabledSkills: (List<String>) -> Unit = { enabledSkillsRaw = it.joinToString(",") }
    var mcpEnabledRaw by rememberPersistedString("mcp_enabled", "1")
    val mcpEnabled: Boolean = mcpEnabledRaw == "1"

    val selectedTab = navigator.selectedTab
    val tabDock: @Composable () -> Unit = {
        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
            EmeraldParticleOrb(
                state = DuaOrbState.Idle,
                onClick = { navigator.openChat(AGENT_CHAT_ID, DUA_AI_TITLE) },
                onLongClick = { navigator.navigate(DuaNavKey.VoiceLive) },
                size = DuaOrbDefaults.FabSize,
                modifier = Modifier
                    .padding(end = LocalDuaGenAISpacing.current.homeGutter, bottom = LocalDuaGenAISpacing.current.smd)
                    .testTag("tab_orb_fab"),
            )
            HomeBottomNav(
                selected = selectedTab,
                onSelect = navigator::navigateToTab,
                userPhotoPath = profilePhotoPath,
                hasUnreadSpace = hasUnreadSpace,
            )
        }
    }

    var madeAgents by rememberPersistedString("made_agents", "")
    LaunchedEffect(madeAgents) {
        val migrated = withMadeAgentIds(madeAgents)
        if (migrated != madeAgents) madeAgents = migrated
    }
    var connectorState by rememberPersistedString("connector_state", DEFAULT_CONNECTOR_STATE)
    var recentConnectors by rememberPersistedString("recent_connectors", "")
    var channelState by rememberPersistedString("channel_state", DEFAULT_CHANNEL_STATE)
    var languageId by rememberPersistedString("language_id", "en")
    val connectors = decodeConnectors(connectorState)
    val channels = decodeChannels(channelState)
    val languageLabel = APP_LANGUAGES.firstOrNull { it.id == languageId }?.label ?: "English"

    val isDark = when (themeMode) {
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
        ThemeMode.System -> isSystemInDarkTheme()
    }
    val isRobolectric = remember { runCatching { Class.forName("org.robolectric.Robolectric") }.isSuccess }
    val reduceMotion = rememberReduceMotion()
    val noTransitions = isRobolectric || reduceMotion

    DuaGenAITheme(darkTheme = isDark) {
        val layoutDirection = if (languageId == "ar") LayoutDirection.Rtl else LayoutDirection.Ltr
        CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
            ModalNavigationDrawer(
                modifier = modifier,
                drawerState = drawerState,
                gesturesEnabled = drawerState.isOpen ||
                    (mode == HomeMode.Agent && navigator.currentKey == DuaNavKey.Home),
                drawerContent = {
                    SidebarDrawer(
                        signedIn = sessionToken != null,
                        mode = mode,
                        photoPath = profilePhotoPath,
                        history = remember(conversations) { conversations.map { ChatRow(it.id, it.title) } },
                        historyState = conversationsState,
                        onRetryHistory = homeViewModel::retry,
                        onSignIn = openSignIn,
                        onSelect = { destination ->
                            scope.launch { drawerState.close() }
                            when (destination) {
                                DrawerDestination.NewChat -> navigator.resetToHome()
                                DrawerDestination.FriendGroups ->
                                    navigator.navigate(DuaNavKey.FriendGroups, singleTop = true)
                                DrawerDestination.Library,
                                DrawerDestination.Images,
                                DrawerDestination.Computer,
                                DrawerDestination.Videos -> Unit
                            }
                        },
                        onModeChange = { target ->
                            scope.launch { drawerState.close() }
                            homeViewModel.setMode(target)
                            navigator.resetToHome()
                        },
                        onOpenChat = { chatId, title ->
                            scope.launch { drawerState.close() }
                            navigator.openChat(chatId, title)
                        },
                        onOpenProfile = {
                            scope.launch { drawerState.close() }
                            navigator.navigate(DuaNavKey.Settings)
                        },
                        onOpenSearch = {
                            scope.launch { drawerState.close() }
                            navigator.navigate(DuaNavKey.Search, singleTop = true)
                        },
                    )
                },
            ) {
                val failedChatIds by transcriptStore.failedChats.collectAsState()
                CompositionLocalProvider(LocalFailedChatIds provides failedChatIds) {
                    NavDisplay(
                        backStack = backStack,
                        modifier = Modifier.fillMaxSize(),
                        onBack = navigator::popBack,
                        entryDecorators = listOf(
                            rememberSaveableStateHolderNavEntryDecorator(),
                            rememberViewModelStoreNavEntryDecorator(),
                        ),
                        transitionSpec = {
                            if (noTransitions) {
                                EnterTransition.None togetherWith ExitTransition.None
                            } else {
                                (slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(250)) +
                                    fadeIn(animationSpec = tween(250))) togetherWith
                                    (slideOutHorizontally(targetOffsetX = { -it }, animationSpec = tween(250)) +
                                        fadeOut(animationSpec = tween(250)))
                            }
                        },
                        popTransitionSpec = {
                            if (noTransitions) {
                                EnterTransition.None togetherWith ExitTransition.None
                            } else {
                                (slideInHorizontally(initialOffsetX = { -it }, animationSpec = tween(250)) +
                                    fadeIn(animationSpec = tween(250))) togetherWith
                                    (slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(250)) +
                                        fadeOut(animationSpec = tween(250)))
                            }
                        },
                        predictivePopTransitionSpec = {
                            if (noTransitions) {
                                EnterTransition.None togetherWith ExitTransition.None
                            } else {
                                (slideInHorizontally(initialOffsetX = { -it }, animationSpec = tween(250)) +
                                    fadeIn(animationSpec = tween(250))) togetherWith
                                    (slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(250)) +
                                        fadeOut(animationSpec = tween(250)))
                            }
                        },
                        entryProvider = entryProvider {
                            mainTabEntries(
                                navigator = navigator,
                                scope = scope,
                                openDrawer = { scope.launch { drawerState.open() } },
                                openSignIn = openSignIn,
                                tabDock = tabDock,
                                selectedTab = selectedTab,
                                hasUnreadSpace = hasUnreadSpace,
                                sessionToken = sessionToken,
                                profileName = profileName,
                                profileUsername = profileUsername,
                                profilePhotoPath = profilePhotoPath,
                                homeViewModel = homeViewModel,
                                agentsViewModel = agentsViewModel,
                                memoryViewModel = memoryViewModel,
                                artifactsViewModel = artifactsViewModel,
                                agentsRepository = agentsRepository,
                                artifactsRepository = artifactsRepository,
                                memoryRepository = memoryRepository,
                                conversationsRepository = conversationsRepository,
                                groupsDataSource = groupsDataSource,
                                conversationsState = conversationsState,
                            )
                            agentEntries(
                                navigator = navigator,
                                scope = scope,
                                sessionToken = sessionToken,
                                profileName = profileName,
                                agentTeamDefaultTitle = agentTeamDefaultTitle,
                                conversations = conversations,
                                conversationsState = conversationsState,
                                enabledSkills = enabledSkills,
                                setEnabledSkills = setEnabledSkills,
                                mcpEnabled = mcpEnabled,
                                setMcpEnabled = { mcpEnabledRaw = if (it) "1" else "0" },
                                madeAgents = madeAgents,
                                setMadeAgents = { madeAgents = it },
                                mutedAgents = mutedAgents,
                                pinnedAgents = pinnedAgents,
                                transcriptStore = transcriptStore,
                                agentsViewModel = agentsViewModel,
                                artifactsViewModel = artifactsViewModel,
                                settingsViewModel = settingsViewModel,
                                agentsRepository = agentsRepository,
                                conversationsRepository = conversationsRepository,
                                skillsRepository = skillsRepository,
                                groupsDataSource = groupsDataSource,
                            )
                            settingsEntries(
                                navigator = navigator,
                                settingsViewModel = settingsViewModel,
                                accountDataSource = accountDataSource,
                                groupsDataSource = groupsDataSource,
                                conversationsRepository = conversationsRepository,
                                conversationsState = conversationsState,
                                retryConversations = homeViewModel::retry,
                                nameSyncFailedText = nameSyncFailedText,
                                madeAgents = madeAgents,
                                connectors = connectors,
                                onConnectorsChange = { connectorState = it },
                                recentConnectors = recentConnectors,
                                onRecentConnectorsChange = { recentConnectors = it },
                                channels = channels,
                                onChannelsChange = { channelState = it },
                                languageId = languageId,
                                languageLabel = languageLabel,
                                onLanguageChange = { languageId = it },
                                enabledSkills = enabledSkills,
                                setEnabledSkills = setEnabledSkills,
                            )
                        },
                    )
                }
            }
        }
    }
}

@Preview(name = "DuaGenAI nav host — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
@Suppress("ComposableCallWithoutComposePlugin")
private fun DuaGenAINavHostLight() {
    DuaGenAITheme(darkTheme = false) {
        DuaGenAINavHost(
            signedOutArtifacts = demoArtifacts,
            signedOutMemories = sampleMemories,
        )
    }
}

@Preview(name = "DuaGenAI nav host — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
@Suppress("ComposableCallWithoutComposePlugin")
private fun DuaGenAINavHostDark() {
    DuaGenAITheme(darkTheme = true) {
        DuaGenAINavHost(
            signedOutArtifacts = demoArtifacts,
            signedOutMemories = sampleMemories,
        )
    }
}
