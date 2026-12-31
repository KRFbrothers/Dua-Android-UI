package ai.duagenai.design.nav

import ai.duagenai.design.DuaGenAIApplication
import ai.duagenai.design.R
import ai.duagenai.design.core.auth.SessionWiper
import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.core.common.LocalFailedChatIds
import ai.duagenai.design.core.data.A2uiSurfaceStore
import ai.duagenai.design.core.data.AgentsRepository
import ai.duagenai.design.core.data.ArtifactsRepository
import ai.duagenai.design.core.data.ChatChannelsRepository
import ai.duagenai.design.core.data.ChatTranscriptStore
import ai.duagenai.design.core.data.ConversationsRepository
import ai.duagenai.design.core.data.ConversationsUiState
import ai.duagenai.design.core.data.MemoryRepository
import ai.duagenai.design.core.data.RemoteAccountDataSource
import ai.duagenai.design.core.data.RemoteAgentsDataSource
import ai.duagenai.design.core.data.RemoteArtifactsDataSource
import ai.duagenai.design.core.data.RemoteChatChannelsDataSource
import ai.duagenai.design.core.data.RemoteConversationsDataSource
import ai.duagenai.design.core.data.RemoteMemoryDataSource
import ai.duagenai.design.core.data.RemoteSkillsDataSource
import ai.duagenai.design.core.data.SkillsRepository
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.MaxContentWidth
import ai.duagenai.design.core.designsystem.frostedGlass
import ai.duagenai.design.core.designsystem.rememberReduceMotion
import ai.duagenai.design.core.di.appSettingsStore
import ai.duagenai.design.core.model.ArtifactItem
import ai.duagenai.design.core.model.HomeTab
import ai.duagenai.design.core.model.MemoryItem
import ai.duagenai.design.core.model.ThemeMode
import ai.duagenai.design.core.network.LocalIsOnline
import ai.duagenai.design.core.network.NetworkMonitor
import ai.duagenai.design.core.ui.DRAWER_MAX_WIDTH
import ai.duagenai.design.core.ui.DrawerDestination
import ai.duagenai.design.core.ui.DuaTextButton
import ai.duagenai.design.core.ui.LocalProfileLook
import ai.duagenai.design.core.ui.LocalTasksAttention
import ai.duagenai.design.core.ui.NewChannelDialog
import ai.duagenai.design.core.ui.OfflineStatusBanner
import ai.duagenai.design.core.ui.SidebarDrawer
import ai.duagenai.design.core.ui.SidebarHost
import ai.duagenai.design.core.ui.demoArtifacts
import ai.duagenai.design.core.ui.minTouchTarget
import ai.duagenai.design.core.ui.sampleMemories
import ai.duagenai.design.feature.agentcatalog.navigation.agentCatalogEntries
import ai.duagenai.design.feature.agentcatalog.ui.AgentTeamsPane
import ai.duagenai.design.feature.agentprofile.navigation.agentProfileEntries
import ai.duagenai.design.feature.agents.navigation.agentsEntries
import ai.duagenai.design.feature.agents.ui.AgentsViewModel
import ai.duagenai.design.feature.artifacts.navigation.artifactsEntries
import ai.duagenai.design.feature.artifacts.ui.ArtifactsViewModel
import ai.duagenai.design.feature.avatar.navigation.avatarEntries
import ai.duagenai.design.feature.chat.navigation.ChatThread
import ai.duagenai.design.feature.chat.navigation.chatEntries
import ai.duagenai.design.feature.chat.ui.ChatSessions
import ai.duagenai.design.feature.chat.ui.FloatingChats
import ai.duagenai.design.feature.chat.ui.conversationTitleIndex
import ai.duagenai.design.feature.chat.ui.trackSentPhotos
import ai.duagenai.design.feature.chat.ui.withConversationTitles
import ai.duagenai.design.feature.code.navigation.codeEntries
import ai.duagenai.design.feature.computers.navigation.computersEntries
import ai.duagenai.design.feature.computers.ui.ComputersViewModel
import ai.duagenai.design.feature.create.navigation.createEntries
import ai.duagenai.design.feature.home.navigation.homeEntries
import ai.duagenai.design.feature.home.ui.HomeBottomNav
import ai.duagenai.design.feature.home.ui.HomeMode
import ai.duagenai.design.feature.home.ui.HomeViewModel
import ai.duagenai.design.feature.login.navigation.loginEntries
import ai.duagenai.design.feature.login.ui.LoginRoute
import ai.duagenai.design.feature.make.navigation.makeEntries
import ai.duagenai.design.feature.me.navigation.meEntries
import ai.duagenai.design.feature.me.navigation.profileListEntries
import ai.duagenai.design.feature.memory.navigation.memoryEntries
import ai.duagenai.design.feature.memory.ui.MemoryViewModel
import ai.duagenai.design.feature.nextactions.navigation.nextActionsEntries
import ai.duagenai.design.feature.notifications.navigation.notificationsEntries
import ai.duagenai.design.feature.schedule.navigation.scheduleEntries
import ai.duagenai.design.feature.search.navigation.searchEntries
import ai.duagenai.design.feature.settings.navigation.settingsScreenEntries
import ai.duagenai.design.feature.settings.navigation.settingsSectionsEntries
import ai.duagenai.design.feature.settings.ui.SettingsUiEvent
import ai.duagenai.design.feature.settings.ui.SettingsViewModel
import ai.duagenai.design.feature.skills.navigation.skillsEntries
import ai.duagenai.design.feature.tasks.navigation.tasksEntries
import ai.duagenai.design.feature.voice.navigation.voiceEntries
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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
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
import androidx.window.core.layout.WindowSizeClass
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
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
    chatChannelsRepositoryOverride: ChatChannelsRepository? = null,
    /** Whether a pushed chat counts as signed in, for a test with no server; null reads the session. */
    chatSignedInOverride: Boolean? = null,
    networkMonitorOverride: NetworkMonitor? = null,
    pendingNavTarget: DuaNavKey? = null,
    onConsumeNavTarget: () -> Unit = {},
    shellViewModel: AppShellViewModel? = null,
) {
    val context = LocalContext.current
    val container = remember(context) { (context.applicationContext as? DuaGenAIApplication)?.containerOrNull }
    val activeNetworkMonitor = networkMonitorOverride ?: container?.networkMonitor
    val isOnline by activeNetworkMonitor?.isOnline?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(true) }
    val settings =
        remember(context, container) {
            container?.settingsStore ?: context.appSettingsStore()
        }
    val accountDataSource =
        remember(accountDataSourceOverride, container) {
            accountDataSourceOverride ?: container?.accountDataSource ?: RemoteAccountDataSource()
        }
    val nameSyncFailedText = stringResource(R.string.profile_name_sync_failed)

    val sessionKey by TokenStore.sessionKey.collectAsStateWithLifecycle()
    val artifactsRepository =
        remember(sessionKey, signedOutArtifacts, container) {
            container?.takeIf { signedOutArtifacts.isEmpty() }?.artifactsRepository ?: ArtifactsRepository(
                dataSource = if (sessionKey != null) RemoteArtifactsDataSource() else null,
                seed = signedOutArtifacts,
            )
        }
    val memoryRepository =
        remember(sessionKey, signedOutMemories, container) {
            container?.takeIf { signedOutMemories.isEmpty() }?.memoryRepository ?: MemoryRepository(
                dataSource = if (sessionKey != null) RemoteMemoryDataSource() else null,
                seed = signedOutMemories,
            )
        }
    val conversationsRepository =
        conversationsRepositoryOverride ?: remember(sessionKey, container) {
            container?.conversationsRepository ?: ConversationsRepository(
                dataSource = if (sessionKey != null) RemoteConversationsDataSource() else null,
            )
        }
    val agentsRepository =
        agentsRepositoryOverride ?: remember(sessionKey, container) {
            container?.agentsRepository ?: AgentsRepository(
                dataSource = if (sessionKey != null) RemoteAgentsDataSource() else null,
            )
        }
    val skillsRepository =
        skillsRepositoryOverride ?: remember(sessionKey, container) {
            container?.skillsRepository ?: SkillsRepository(
                dataSource = if (sessionKey != null) RemoteSkillsDataSource() else null,
            )
        }

    val tabFactory =
        remember(context) {
            (context.applicationContext as? DuaGenAIApplication)?.containerOrNull?.viewModelFactory
        }
    val homeViewModel: HomeViewModel = viewModel(factory = tabFactory ?: HomeViewModel.Factory)
    val agentsViewModel: AgentsViewModel = viewModel(factory = tabFactory ?: AgentsViewModel.Factory)
    val memoryViewModel: MemoryViewModel = viewModel(factory = tabFactory ?: MemoryViewModel.Factory)
    val tabOwner = checkNotNull(LocalViewModelStoreOwner.current)
    val tabExtras =
        MutableCreationExtras(
            if (tabOwner is HasDefaultViewModelProviderFactory) {
                tabOwner.defaultViewModelCreationExtras
            } else {
                CreationExtras.Empty
            },
        ).apply { set(ArtifactsViewModel.SETTINGS_KEY, settings) }
    val artifactsViewModel: ArtifactsViewModel =
        viewModel(
            factory = tabFactory ?: ArtifactsViewModel.Factory,
            extras = tabExtras,
        )
    val settingsViewModel: SettingsViewModel = viewModel(factory = tabFactory ?: SettingsViewModel.Factory)
    val computersViewModel: ComputersViewModel = viewModel(factory = tabFactory ?: ComputersViewModel.Factory)
    val transcriptStore: ChatTranscriptStore = viewModel(factory = tabFactory ?: ChatTranscriptStore.factory(context))
    val chatSessions: ChatSessions = viewModel()
    val resolvedShellViewModel: AppShellViewModel =
        shellViewModel ?: viewModel(factory = tabFactory ?: AppShellViewModel.Factory)
    val shellState by resolvedShellViewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(resolvedShellViewModel, isOnline, sessionKey, container) {
        resolvedShellViewModel.onConnectivityChanged(
            isOnline = isOnline,
            sessionKey = sessionKey,
            onForegroundResume = { container?.notifyForegroundResume() },
        )
    }
    LaunchedEffect(transcriptStore, chatSessions) {
        transcriptStore.threadClearEvents.collect {
            chatSessions.forget(it)
            A2uiSurfaceStore.remove(it)
        }
    }
    LaunchedEffect(transcriptStore) { trackSentPhotos(context.cacheDir, transcriptStore) }
    // The Everything channel's id, kept so the main screen opens at once and offline.
    val savedMainChannel = rememberPersistedString("main_channel", "")
    val enabledSkillsState = rememberPersistedString("enabled_skills", "")
    val clearLocalUiState: () -> Unit = {
        savedMainChannel.value = ""
        enabledSkillsState.value = ""
        A2uiSurfaceStore.clear()
    }
    val wipeLocalAccountData: suspend (Boolean) -> Unit = { clearToken ->
        SessionWiper.clearLocalAccountData(
            context = context.applicationContext,
            settingsStore = settings,
            transcriptStore = transcriptStore,
            chatSessions = chatSessions,
            clearToken = clearToken,
        )
    }
    LaunchedEffect(resolvedShellViewModel, settings, accountDataSource) {
        settingsViewModel.bind(
            settings = settings,
            account = accountDataSource,
            clearSession = {
                resolvedShellViewModel.clearAccountSession(
                    clearToken = true,
                    clearLocalUiState = clearLocalUiState,
                    wipeLocalAccountData = wipeLocalAccountData,
                )
            },
            isSignedIn = { TokenStore.isSignedIn },
        )
    }
    // Handles account-switch / sign-out cleanup, session-expired dismissal, and the Everything Hub tasks dot.
    LaunchedEffect(resolvedShellViewModel, sessionKey) {
        resolvedShellViewModel.onSessionChanged(
            sessionKey = sessionKey,
            clearLocalUiState = clearLocalUiState,
            wipeLocalAccountData = wipeLocalAccountData,
        )
    }
    LaunchedEffect(conversationsRepository) {
        homeViewModel.bind(conversationsRepository)
        agentsViewModel.bindConversations(conversationsRepository)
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
    LaunchedEffect(memoryRepository) {
        memoryViewModel.bind(memoryRepository)
        memoryRepository.load()
    }

    val settingsState by settingsViewModel.uiState.collectAsStateWithLifecycle()
    val themeMode = settingsState.themeMode

    val scope = rememberCoroutineScope()
    val navigator = remember(backStack) { DuaNavigator(backStack) }
    val openSignIn: () -> Unit = { navigator.navigate(DuaNavKey.Login, singleTop = true) }
    val sessionExpiredMessage = stringResource(R.string.session_expired_message)
    val signInActionLabel = stringResource(R.string.action_sign_in)
    val sessionSnackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(resolvedShellViewModel, container, settingsState.notifications, settingsState.mutedAgents) {
        resolvedShellViewModel.syncNotificationPreferences(
            notificationManager = container?.notificationManager,
            notifications = settingsState.notifications,
            mutedAgentIds = settingsState.mutedAgents,
        )
    }

    LaunchedEffect(pendingNavTarget, navigator) {
        val target = pendingNavTarget ?: return@LaunchedEffect
        navigator.navigate(target, singleTop = true)
        onConsumeNavTarget()
    }

    LaunchedEffect(settingsViewModel, navigator) {
        settingsViewModel.events.collect { event ->
            when (event) {
                is SettingsUiEvent.ShowMessage -> {
                    Toast.makeText(context, event.message, Toast.LENGTH_SHORT).show()
                }

                SettingsUiEvent.SignedOut,
                SettingsUiEvent.AccountDeleted,
                -> {
                    transcriptStore.clearAll()
                    navigator.resetToHome()
                }
            }
        }
    }

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    LaunchedEffect(resolvedShellViewModel, sessionSnackbarHostState, navigator, drawerState) {
        var snackbarJob: Job? = null
        resolvedShellViewModel.events.collect { event ->
            when (event) {
                AppShellEvent.ShowSessionExpired -> {
                    snackbarJob?.cancel()
                    sessionSnackbarHostState.currentSnackbarData?.dismiss()
                    snackbarJob =
                        launch {
                            val result =
                                sessionSnackbarHostState.showSnackbar(
                                    message = sessionExpiredMessage,
                                    actionLabel = signInActionLabel,
                                    duration = SnackbarDuration.Long,
                                )
                            resolvedShellViewModel.onSessionExpiredDismissed()
                            if (result == SnackbarResult.ActionPerformed) {
                                openSignIn()
                            }
                        }
                }

                AppShellEvent.DismissSessionExpired -> {
                    snackbarJob?.cancel()
                    sessionSnackbarHostState.currentSnackbarData?.dismiss()
                }

                is AppShellEvent.OpenChannel -> {
                    launch {
                        drawerState.close()
                        navigator.resetToHome()
                        navigator.openChat(chatId = "dua-${event.channel.id}", title = event.channel.title)
                    }
                }
            }
        }
    }
    // Chat channels for the Sidebar (Dua-Backend `GET /api/chat-channels`): read on sign-in and on every open.
    val chatChannelsRepository =
        remember(sessionKey, chatChannelsRepositoryOverride, container) {
            chatChannelsRepositoryOverride ?: container?.chatChannelsRepository ?: ChatChannelsRepository(
                dataSource = if (sessionKey != null) RemoteChatChannelsDataSource() else null,
            )
        }
    val chatChannels by chatChannelsRepository.channels.collectAsStateWithLifecycle()
    // The main screen is the Everything chat (owner decision 24 Dec 2026).
    val everythingChannel = chatChannels.firstOrNull { it.everything }
    LaunchedEffect(everythingChannel?.id) {
        everythingChannel?.let { savedMainChannel.value = it.id }
    }
    val defaultEverythingTitle = stringResource(R.string.drawer_everything_title)
    val mainChatKey =
        resolvedShellViewModel.resolveMainChatKey(
            channels = chatChannels,
            savedMainChannelId = savedMainChannel.value,
            sessionKey = sessionKey,
            defaultTitle = defaultEverythingTitle,
        )
    val channelsLoadEnded by chatChannelsRepository.loadEnded.collectAsStateWithLifecycle()
    val mainChatLoad =
        resolvedShellViewModel.resolveMainChatLoad(
            sessionKey = sessionKey,
            channelsLoadEnded = channelsLoadEnded,
        )
    LaunchedEffect(chatChannelsRepository, drawerState.isOpen) {
        if (drawerState.isOpen || chatChannels.isEmpty()) chatChannelsRepository.load()
    }

    // Dua and Chats share the Home route; the mode tells them apart, so the dock
    // and the Dua top bar set it before they navigate.
    val selectTab: (HomeTab) -> Unit = { tab ->
        when (tab) {
            HomeTab.Dua -> homeViewModel.setMode(HomeMode.Dua)
            HomeTab.Chats -> homeViewModel.setMode(HomeMode.Agent)
            else -> Unit
        }
        navigator.navigateToTab(tab)
    }

    val tabDock: @Composable () -> Unit = {
        // Read here, not captured: an entry keeps an old dock while the back stack stays the same.
        val dockHome by homeViewModel.uiState.collectAsStateWithLifecycle()
        val artifactsTabState by artifactsViewModel.uiState.collectAsStateWithLifecycle()
        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
            HomeBottomNav(
                selected = navigator.selectedTab(dockHome.mode),
                onSelect = selectTab,
                hasUnreadSpace = artifactsTabState.hasUnreadSpace,
            )
        }
    }

    val chatThread: @Composable (DuaNavKey.Chat, Boolean) -> Unit = { key, retainWhenIdle ->
        ChatThread(
            key = key,
            navigator = navigator,
            scope = scope,
            enabledSkillsState = enabledSkillsState,
            transcriptStore = transcriptStore,
            chatSessions = chatSessions,
            homeViewModel = homeViewModel,
            agentsViewModel = agentsViewModel,
            settingsViewModel = settingsViewModel,
            artifactsViewModel = artifactsViewModel,
            memoryViewModel = memoryViewModel,
            conversationsRepository = conversationsRepository,
            skillsRepository = skillsRepository,
            chatChannelsRepository = chatChannelsRepository,
            onOpenMainChat = { selectTab(HomeTab.Dua) },
            openSignIn = openSignIn,
            retainWhenIdle = retainWhenIdle,
            signedInOverride = chatSignedInOverride,
        )
    }
    val mainChat: (@Composable () -> Unit)? =
        mainChatKey?.let { key ->
            @Composable { chatThread(key, true) }
        }
    // Navigation 3 keeps an entry until the back stack changes, so the main screen reads these as state:
    // the channels arrive after its entry is made.
    val currentMainChat by rememberUpdatedState(mainChat)
    val currentMainChatLoad by rememberUpdatedState(mainChatLoad)
    val currentChannelsRepository by rememberUpdatedState(chatChannelsRepository)

    val isDark =
        when (themeMode) {
            ThemeMode.Light -> false
            ThemeMode.Dark -> true
            ThemeMode.System -> isSystemInDarkTheme()
        }
    val reduceMotion = rememberReduceMotion()
    val tasksAttention by resolvedShellViewModel.tasksAttention.collectAsStateWithLifecycle()

    DuaGenAITheme(darkTheme = isDark) {
        CompositionLocalProvider(
            LocalLayoutDirection provides LayoutDirection.Ltr,
            LocalProfileLook provides settingsState.profileLook,
            LocalTasksAttention provides tasksAttention,
            LocalIsOnline provides isOnline,
        ) {
            val expandedLayout = rememberExpandedLayout()
            val expandedLayoutState = rememberUpdatedState(expandedLayout)
            // On a large screen the sidebar is the permanent rail, so the menu buttons do not open the drawer.
            val openSidebar: () -> Unit = {
                if (!expandedLayoutState.value) scope.launch { drawerState.open() }
            }
            // Also close it on the way back to compact: the drawer anchors change with the pane width, which
            // could otherwise leave the phone drawer open over the screen.
            var previousExpandedLayout by remember { mutableStateOf(expandedLayout) }
            LaunchedEffect(expandedLayout) {
                if (previousExpandedLayout != expandedLayout && drawerState.isOpen) {
                    drawerState.snapTo(DrawerValue.Closed)
                }
                previousExpandedLayout = expandedLayout
            }
            // The same Sidebar list fills the phone drawer and the large-screen rail.
            val sidebarContent: @Composable () -> Unit = {
                SidebarDrawer(
                    signedIn = sessionKey != null,
                    userName = settingsState.profileName,
                    userPhotoPath = settingsState.profilePhotoPath,
                    channels = chatChannels,
                    channelsLoadEnded = channelsLoadEnded,
                    onOpenChannel = { channel ->
                        scope.launch { drawerState.close() }
                        // A channel is a Dua AI conversation: `dua-<uuid>` opens it as a Dua thread with
                        // its saved history (isNewDuaChatId, serverConversationId).
                        navigator.resetToHome()
                        navigator.openChat(chatId = "dua-${channel.id}", title = channel.title)
                    },
                    onNewChannel = resolvedShellViewModel::openNewChannelDialog,
                    onRetryChannels = { scope.launch { chatChannelsRepository.load() } },
                    onSignIn = {
                        scope.launch { drawerState.close() }
                        openSignIn()
                    },
                    onOpenEverything = {
                        scope.launch { drawerState.close() }
                        // Straight above Home, like a dock tab, so Back returns Home.
                        navigator.popToHome()
                        navigator.navigate(DuaNavKey.Hub, singleTop = true)
                    },
                    onSelect = { destination ->
                        scope.launch { drawerState.close() }
                        when (destination) {
                            DrawerDestination.NewChat -> {
                                navigator.resetToHome()
                                navigator.openNewDuaChat()
                            }

                            DrawerDestination.NextActions -> {
                                navigator.navigate(DuaNavKey.NextActions(), singleTop = true)
                            }

                            DrawerDestination.Schedule -> {
                                // Every schedule, not the agent's or channel's that was open last.
                                agentsViewModel.openSchedule(agentId = null)
                                navigator.navigate(DuaNavKey.Schedule, singleTop = true)
                            }

                            DrawerDestination.Notifications -> {
                                navigator.navigate(DuaNavKey.NotificationInbox, singleTop = true)
                            }

                            DrawerDestination.Make -> {
                                navigator.navigate(DuaNavKey.Make, singleTop = true)
                            }

                            DrawerDestination.Me -> {
                                navigator.navigate(DuaNavKey.Me, singleTop = true)
                            }
                        }
                    },
                    onOpenProfile = {
                        scope.launch { drawerState.close() }
                        navigator.navigate(DuaNavKey.Settings)
                    },
                )
            }
            // Once for both layouts: the phone drawer and the wide-screen rail open the same dialog.
            if (shellState.newChannelOpen) {
                NewChannelDialog(
                    onDismiss = resolvedShellViewModel::dismissNewChannelDialog,
                    saving = shellState.newChannelSaving,
                    failed = shellState.newChannelFailed,
                    onCreate = { draft ->
                        resolvedShellViewModel.createChannel(chatChannelsRepository, draft)
                    },
                )
            }
            AdaptiveDualPane(
                expanded = expandedLayout,
                modifier = modifier,
                rail = {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxHeight()
                                .width(DRAWER_MAX_WIDTH)
                                .frostedGlass(RectangleShape)
                                .testTag(ADAPTIVE_NAV_RAIL_TAG),
                    ) {
                        sidebarContent()
                    }
                },
            ) {
                SidebarHost(
                    drawerState = drawerState,
                    gesturesEnabled =
                        !expandedLayout && (drawerState.isOpen || navigator.currentKey == DuaNavKey.Home),
                    drawerContent = if (expandedLayout) ({}) else sidebarContent,
                ) {
                    val failedChatIds by transcriptStore.failedChats.collectAsStateWithLifecycle()
                    val spacing = LocalDuaGenAISpacing.current
                    CompositionLocalProvider(LocalFailedChatIds provides failedChatIds) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            // Large screens cap the reading/chat column at MaxContentWidth and centre it; a phone is
                            // narrower than the cap, and the compact branch keeps the original modifiers exactly.
                            Box(
                                modifier =
                                    if (expandedLayout) {
                                        Modifier
                                            .widthIn(max = MaxContentWidth)
                                            .fillMaxSize()
                                    } else {
                                        Modifier.fillMaxSize()
                                    },
                            ) {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    OfflineStatusBanner(
                                        visible = !LocalIsOnline.current,
                                        reduceMotion = reduceMotion,
                                    )
                                    NavDisplay(
                                        backStack = backStack,
                                        modifier =
                                            Modifier
                                                .weight(1f)
                                                .fillMaxWidth(),
                                        onBack = navigator::popBack,
                                        entryDecorators =
                                            listOf(
                                                rememberSaveableStateHolderNavEntryDecorator(),
                                                rememberViewModelStoreNavEntryDecorator(),
                                            ),
                                        transitionSpec = {
                                            if (reduceMotion) {
                                                EnterTransition.None togetherWith ExitTransition.None
                                            } else {
                                                (
                                                    slideInHorizontally(
                                                        initialOffsetX = { it },
                                                        animationSpec = tween(250),
                                                    ) +
                                                        fadeIn(animationSpec = tween(250))
                                                ) togetherWith
                                                    (
                                                        slideOutHorizontally(
                                                            targetOffsetX = { -it },
                                                            animationSpec = tween(250),
                                                        ) +
                                                            fadeOut(animationSpec = tween(250))
                                                    )
                                            }
                                        },
                                        popTransitionSpec = {
                                            if (reduceMotion) {
                                                EnterTransition.None togetherWith ExitTransition.None
                                            } else {
                                                (
                                                    slideInHorizontally(
                                                        initialOffsetX = { -it },
                                                        animationSpec = tween(250),
                                                    ) +
                                                        fadeIn(animationSpec = tween(250))
                                                ) togetherWith
                                                    (
                                                        slideOutHorizontally(
                                                            targetOffsetX = { it },
                                                            animationSpec = tween(250),
                                                        ) +
                                                            fadeOut(animationSpec = tween(250))
                                                    )
                                            }
                                        },
                                        predictivePopTransitionSpec = {
                                            if (reduceMotion) {
                                                EnterTransition.None togetherWith ExitTransition.None
                                            } else {
                                                (
                                                    slideInHorizontally(
                                                        initialOffsetX = { -it },
                                                        animationSpec = tween(250),
                                                    ) +
                                                        fadeIn(animationSpec = tween(250))
                                                ) togetherWith
                                                    (
                                                        slideOutHorizontally(
                                                            targetOffsetX = { it },
                                                            animationSpec = tween(250),
                                                        ) +
                                                            fadeOut(animationSpec = tween(250))
                                                    )
                                            }
                                        },
                                        entryProvider =
                                            entryProvider {
                                                homeEntries(
                                                    navigator = navigator,
                                                    openDrawer = openSidebar,
                                                    openSignIn = openSignIn,
                                                    onSelectTab = selectTab,
                                                    tabDock = tabDock,
                                                    mainChat = { currentMainChat },
                                                    mainChatLoad = { currentMainChatLoad },
                                                    onRetryMainChat = {
                                                        scope.launch { currentChannelsRepository.load() }
                                                    },
                                                    homeViewModel = homeViewModel,
                                                    artifactsViewModel = artifactsViewModel,
                                                    settingsViewModel = settingsViewModel,
                                                    onConversationDeleted = transcriptStore::clear,
                                                )
                                                agentsEntries(
                                                    navigator = navigator,
                                                    scope = scope,
                                                    openSignIn = openSignIn,
                                                    agentsViewModel = agentsViewModel,
                                                    conversationsRepository = conversationsRepository,
                                                    agentEngineRuntimes = settingsState.agentEngineRuntimes,
                                                    teamsPane = { query, padding ->
                                                        AgentTeamsPane(
                                                            viewModel = agentsViewModel,
                                                            query = query,
                                                            onOpenChat = { chatId, title ->
                                                                navigator.openChat(chatId, title)
                                                            },
                                                            contentPadding = padding,
                                                        )
                                                    },
                                                )
                                                artifactsEntries(
                                                    navigator = navigator,
                                                    tabDock = tabDock,
                                                    memoryViewModel = memoryViewModel,
                                                    artifactsViewModel = artifactsViewModel,
                                                    openDrawer = openSidebar,
                                                    openSignIn = openSignIn,
                                                )
                                                memoryEntries(
                                                    navigator = navigator,
                                                    tabDock = tabDock,
                                                    openDrawer = openSidebar,
                                                    memoryViewModel = memoryViewModel,
                                                    openSignIn = openSignIn,
                                                )
                                                meEntries(
                                                    navigator = navigator,
                                                    settingsViewModel = settingsViewModel,
                                                )
                                                createEntries(
                                                    navigator = navigator,
                                                    artifactsRepository = artifactsRepository,
                                                    openSignIn = openSignIn,
                                                )
                                                searchEntries(
                                                    navigator = navigator,
                                                    scope = scope,
                                                    homeViewModel = homeViewModel,
                                                    agentsViewModel = agentsViewModel,
                                                    artifactsViewModel = artifactsViewModel,
                                                    memoryViewModel = memoryViewModel,
                                                    conversationsRepository = conversationsRepository,
                                                    transcriptStore = transcriptStore,
                                                )
                                                scheduleEntries(
                                                    navigator = navigator,
                                                    agentsViewModel = agentsViewModel,
                                                )
                                                tasksEntries(
                                                    navigator = navigator,
                                                    tabDock = tabDock,
                                                    userName = settingsState.profileName,
                                                    openSignIn = openSignIn,
                                                )
                                                computersEntries(
                                                    viewModel = computersViewModel,
                                                    navigator = navigator,
                                                    openDrawer = openSidebar,
                                                    tabDock = tabDock,
                                                    openSignIn = openSignIn,
                                                )
                                                agentEntries(
                                                    navigator = navigator,
                                                )
                                                chatEntries { key -> chatThread(key, false) }
                                                voiceEntries(
                                                    navigator = navigator,
                                                    settingsViewModel = settingsViewModel,
                                                    transcriptStore = transcriptStore,
                                                )
                                                agentProfileEntries(
                                                    navigator = navigator,
                                                    scope = scope,
                                                    transcriptStore = transcriptStore,
                                                    homeViewModel = homeViewModel,
                                                    agentsViewModel = agentsViewModel,
                                                    artifactsViewModel = artifactsViewModel,
                                                    settingsViewModel = settingsViewModel,
                                                    agentsRepository = agentsRepository,
                                                    conversationsRepository = conversationsRepository,
                                                )
                                                agentCatalogEntries(
                                                    navigator = navigator,
                                                    scope = scope,
                                                    agentsViewModel = agentsViewModel,
                                                    agentsRepository = agentsRepository,
                                                )
                                                skillsEntries(navigator = navigator)
                                                settingsScreenEntries(
                                                    navigator = navigator,
                                                    agentsViewModel = agentsViewModel,
                                                    homeViewModel = homeViewModel,
                                                    artifactsViewModel = artifactsViewModel,
                                                    settingsViewModel = settingsViewModel,
                                                    accountDataSource = accountDataSource,
                                                    nameSyncFailedText = nameSyncFailedText,
                                                    embeddedLogin = { onBack, onAuthenticated ->
                                                        LoginRoute(
                                                            accountDataSource = accountDataSource,
                                                            onBack = onBack,
                                                            onAuthenticated = onAuthenticated,
                                                        )
                                                    },
                                                )
                                                loginEntries(
                                                    navigator = navigator,
                                                )
                                                settingsSectionsEntries(
                                                    navigator = navigator,
                                                    agentsViewModel = agentsViewModel,
                                                    settingsViewModel = settingsViewModel,
                                                    skillsRepository = skillsRepository,
                                                    enabledSkillsState = enabledSkillsState,
                                                )
                                                profileListEntries(
                                                    navigator = navigator,
                                                    agentsViewModel = agentsViewModel,
                                                    homeViewModel = homeViewModel,
                                                    artifactsViewModel = artifactsViewModel,
                                                )
                                                codeEntries(
                                                    navigator = navigator,
                                                )
                                                makeEntries(
                                                    navigator = navigator,
                                                    artifactsViewModel = artifactsViewModel,
                                                )
                                                nextActionsEntries(
                                                    navigator = navigator,
                                                    memoryViewModel = memoryViewModel,
                                                )
                                                notificationsEntries(
                                                    accountDataSource = accountDataSource,
                                                    navigator = navigator,
                                                    homeViewModel = homeViewModel,
                                                    scope = scope,
                                                )
                                                avatarEntries(navigator = navigator)
                                            },
                                    )
                                }
                                FloatingChatsOverlay(
                                    chatSessions = chatSessions,
                                    conversationsRepository = conversationsRepository,
                                    mainChatId = mainChatKey?.chatId,
                                    onOpenMainChat = { selectTab(HomeTab.Dua) },
                                    onOpenChat = {
                                        chatId,
                                        title,
                                        ->
                                        navigator.openChat(chatId = chatId, title = title)
                                    },
                                    modifier = Modifier.align(Alignment.BottomEnd),
                                )
                                SnackbarHost(
                                    hostState = sessionSnackbarHostState,
                                    modifier =
                                        Modifier
                                            .align(Alignment.BottomCenter)
                                            .navigationBarsPadding()
                                            .padding(spacing.lg)
                                            .testTag("session_expired_snackbar"),
                                ) { data ->
                                    Snackbar(
                                        action =
                                            data.visuals.actionLabel?.let { label ->
                                                {
                                                    DuaTextButton(
                                                        onClick = { data.performAction() },
                                                        contentColor = SnackbarDefaults.actionColor,
                                                        modifier =
                                                            Modifier
                                                                .minTouchTarget()
                                                                .testTag("session_expired_sign_in"),
                                                    ) {
                                                        Text(label)
                                                    }
                                                }
                                            },
                                    ) {
                                        Text(data.visuals.message)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun FloatingChatsOverlay(
    chatSessions: ChatSessions,
    conversationsRepository: ConversationsRepository,
    mainChatId: String?,
    onOpenMainChat: () -> Unit,
    onOpenChat: (chatId: String, title: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val floatingChats by chatSessions.floatingChats.collectAsStateWithLifecycle()
    val conversationTitles by remember(conversationsRepository) {
        conversationTitlesFlow(conversationsRepository)
    }.collectAsStateWithLifecycle(initialValue = emptyMap())
    val namedFloatingChats =
        remember(floatingChats, conversationTitles) {
            floatingChats.withConversationTitles(conversationTitles)
        }
    FloatingChats(
        chats = namedFloatingChats,
        onOpen = {
            if (it.chatId == mainChatId) {
                onOpenMainChat()
            } else {
                onOpenChat(it.chatId, it.title)
            }
        },
        onStop = chatSessions::stop,
        onDismiss = chatSessions::dismiss,
        modifier = modifier,
    )
}

private fun conversationTitlesFlow(conversationsRepository: ConversationsRepository): Flow<Map<String, String>> =
    conversationsRepository.state
        .map { state ->
            (state as? ConversationsUiState.Loaded)
                ?.conversations
                .orEmpty()
                .conversationTitleIndex()
        }.distinctUntilChanged()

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

/** Test tag of the permanent sidebar rail shown on expanded (Medium+) windows. */
internal const val ADAPTIVE_NAV_RAIL_TAG = "adaptive_nav_rail"

/**
 * True on a Medium or wider window (at least 600dp wide: tablets, unfolded foldables, landscape phones),
 * from the official Material 3 adaptive window size class. Compact phones return false.
 */
@Composable
private fun rememberExpandedLayout(): Boolean =
    currentWindowAdaptiveInfo()
        .windowSizeClass
        .isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)

private const val ADAPTIVE_RAIL_ID = "adaptive_rail"
private const val ADAPTIVE_HOST_ID = "adaptive_host"

/**
 * Compact windows compose [host] alone, measured and placed exactly as its parent would, so the phone
 * layout is unchanged. Expanded windows place the permanent [rail] on the left and [host] beside it.
 * [host] keeps the same composition slot in both, so the back stack and screen state survive a resize.
 */
@Composable
private fun AdaptiveDualPane(
    expanded: Boolean,
    rail: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    host: @Composable () -> Unit,
) {
    Layout(
        modifier = modifier,
        content = {
            Box(Modifier.layoutId(ADAPTIVE_HOST_ID)) { host() }
            if (expanded) {
                Box(Modifier.layoutId(ADAPTIVE_RAIL_ID)) { rail() }
            }
        },
    ) { measurables, constraints ->
        val railMeasurable = measurables.firstOrNull { it.layoutId == ADAPTIVE_RAIL_ID }
        val hostMeasurable = measurables.first { it.layoutId == ADAPTIVE_HOST_ID }
        if (railMeasurable == null) {
            val hostPlaceable = hostMeasurable.measure(constraints)
            layout(
                constraints.constrainWidth(hostPlaceable.width),
                constraints.constrainHeight(hostPlaceable.height),
            ) {
                hostPlaceable.place(0, 0)
            }
        } else {
            val railWidth = DRAWER_MAX_WIDTH.roundToPx().coerceAtMost(constraints.maxWidth)
            val railPlaceable =
                railMeasurable.measure(constraints.copy(minWidth = railWidth, maxWidth = railWidth))
            val contentWidth = (constraints.maxWidth - railPlaceable.width).coerceAtLeast(0)
            val hostPlaceable =
                hostMeasurable.measure(constraints.copy(minWidth = contentWidth, maxWidth = contentWidth))
            layout(constraints.maxWidth, constraints.maxHeight) {
                railPlaceable.place(0, 0)
                hostPlaceable.place(railPlaceable.width, 0)
            }
        }
    }
}
