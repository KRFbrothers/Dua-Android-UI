package ai.duagenai.design.nav

import ai.duagenai.design.R
import ai.duagenai.design.data.AgentsRepository
import ai.duagenai.design.data.ArtifactsRepository
import ai.duagenai.design.data.ChatTranscriptStore
import ai.duagenai.design.data.ConversationsRepository
import ai.duagenai.design.data.RemoteAccountDataSource
import ai.duagenai.design.data.RemoteBriefDataSource
import ai.duagenai.design.data.RemoteBuildApi
import ai.duagenai.design.data.RemoteImagineApi
import ai.duagenai.design.data.RemoteTasksDataSource
import ai.duagenai.design.data.TokenStore
import ai.duagenai.design.feature.agents.AgentsRoute
import ai.duagenai.design.feature.agents.AgentsViewModel
import ai.duagenai.design.feature.artifacts.ArtifactsRoute
import ai.duagenai.design.feature.artifacts.ArtifactsViewModel
import ai.duagenai.design.feature.home.HomeRoute
import ai.duagenai.design.feature.home.HomeViewModel
import ai.duagenai.design.feature.memory.MemoryRoute
import ai.duagenai.design.feature.memory.MemoryViewModel
import ai.duagenai.design.feature.settings.SettingsViewModel
import ai.duagenai.design.screens.AGENT_CHAT_ID
import ai.duagenai.design.screens.AgentTeamsPane
import ai.duagenai.design.screens.CreateKindScreen
import ai.duagenai.design.screens.DUA_AI_TITLE
import ai.duagenai.design.screens.HomeTab
import ai.duagenai.design.screens.PublicProfileScreen
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/**
 * Registers the primary bottom-dock tabs (`Home`, `Agents`,
 * `Artifacts`), `Me` (opened from the avatar, not a tab) plus `Memory`, `Create`, and `Search`.
 *
 * State is collected inside each `entry<...>` composable rather than captured
 * by value when the provider is built, so updates always recompose the entry.
 */
internal fun EntryProviderScope<NavKey>.mainTabEntries(
    navigator: DuaNavigator,
    scope: CoroutineScope,
    openDrawer: () -> Unit,
    openSignIn: () -> Unit,
    tabDock: @Composable () -> Unit,
    onSelectTab: (HomeTab) -> Unit,
    homeViewModel: HomeViewModel,
    agentsViewModel: AgentsViewModel,
    memoryViewModel: MemoryViewModel,
    artifactsViewModel: ArtifactsViewModel,
    settingsViewModel: SettingsViewModel,
    agentsRepository: AgentsRepository,
    artifactsRepository: ArtifactsRepository,
    conversationsRepository: ConversationsRepository,
    accountDataSource: RemoteAccountDataSource,
    transcriptStore: ChatTranscriptStore? = null,
) {
    entry<DuaNavKey.Home> {
        val artifactsTabState by artifactsViewModel.uiState.collectAsStateWithLifecycle()
        val settingsState by settingsViewModel.uiState.collectAsStateWithLifecycle()
        val agentsState by agentsViewModel.uiState.collectAsStateWithLifecycle()
        // Signed in: the Morning brief time and the Today card read the shared schedule list. Signed out: nothing scheduled.
        val homeSessionToken by TokenStore.session.collectAsStateWithLifecycle()
        val homeAgentIds = agentsState.agents.map { it.id }
        LaunchedEffect(homeSessionToken, homeAgentIds) {
            if (homeSessionToken != null) agentsViewModel.ensureSchedulesLoaded()
        }
        val homeTasksSource = remember { RemoteTasksDataSource() }
        val homeBriefSource = remember { RemoteBriefDataSource() }
        HomeRoute(
            useSharedSchedules = homeSessionToken != null,
            sharedTriggers = agentsState.allTriggers,
            sharedSchedulesLoading = homeSessionToken != null && agentsState.allTriggers == null && agentsState.allTriggersError == null,
            sharedSchedulesFailed = homeSessionToken != null && agentsState.allTriggers == null && agentsState.allTriggersError != null,
            loadLatestBrief = if (homeSessionToken != null) {
                { homeBriefSource.fetchLatest() }
            } else {
                null
            },
            // Signed in: the Tasks tile counts tasks still waiting or running. Read only, no model call.
            loadTasks = if (homeSessionToken != null) {
                { homeTasksSource.fetchAll() }
            } else {
                null
            },
            viewModel = homeViewModel,
            onOpenDrawer = openDrawer,
            onOpenSettings = { navigator.navigate(DuaNavKey.Settings) },
            onSendDuaMessage = { text ->
                navigator.openNewDuaChat(title = DUA_THREAD_TITLE, initialMessage = text)
            },
            onOpenCreate = { kind -> navigator.navigate(DuaNavKey.Create(kind)) },
            onOpenVoiceLive = { navigator.navigate(DuaNavKey.VoiceLive) },
            onOpenTasks = { navigator.navigate(DuaNavKey.Tasks) },
            onOpenSchedule = {
                agentsViewModel.openSchedule(null)
                navigator.navigate(DuaNavKey.Schedule)
            },
            onOpenMake = { navigator.navigate(DuaNavKey.Make) },
            onOpenCode = { navigator.navigate(DuaNavKey.Code) },
            onOpenMe = { navigator.navigate(DuaNavKey.Me) },
            onNewChat = { navigator.openNewDuaChat() },
            onSelectTab = onSelectTab,
            userPhotoPath = settingsState.profilePhotoPath,
            userName = settingsState.profileName,
            hasUnreadSpace = artifactsTabState.hasUnreadSpace,
            onOpenDuaAiChat = { navigator.openChat(AGENT_CHAT_ID, DUA_AI_TITLE) },
            onOpenListedChat = { chatId, title -> navigator.openChat(chatId, title) },
            onSignIn = openSignIn,
            onCreateAgent = { navigator.navigate(DuaNavKey.CreateAgent) },
            onNewGroup = { navigator.navigate(DuaNavKey.AgentNewGroup()) },
        )
    }

    entry<DuaNavKey.Agents> {
        AgentsRoute(
            viewModel = agentsViewModel,
            onSignIn = openSignIn,
            onCreateAgent = { navigator.navigate(DuaNavKey.CreateAgent) },
            onOpenSearch = { navigator.navigate(DuaNavKey.Search, singleTop = true) },
            bottomBar = tabDock,
            onOpenChat = { chatId, title -> navigator.openChat(chatId, title) },
            onBrowseCatalog = { navigator.navigate(DuaNavKey.AgentCatalog) },
            catalogRepository = agentsRepository,
            onOpenCatalogChat = { chatId, title ->
                scope.launch { conversationsRepository.refresh() }
                navigator.openChat(chatId, title)
            },
            onScheduleNavigate = { navigator.navigate(DuaNavKey.Schedule) },
            teamsPane = { query, padding ->
                AgentTeamsPane(
                    repository = agentsRepository,
                    query = query,
                    contentPadding = padding,
                    onOpenChat = { chatId, title ->
                        scope.launch { conversationsRepository.refresh() }
                        navigator.openChat(chatId, title)
                    },
                )
            },
        )
    }

    entry<DuaNavKey.Memory> {
        MemoryRoute(
            viewModel = memoryViewModel,
            onSignIn = { navigator.navigate(DuaNavKey.Settings) },
            bottomBar = tabDock,
            onSelectArtifact = navigator::openArtifacts,
            onNew = { navigator.openNewDuaChat() },
            onOpenChat = { chatId, title -> navigator.openChat(chatId, title) },
        )
    }

    entry<DuaNavKey.Artifacts> {
        val memoryState by memoryViewModel.uiState.collectAsStateWithLifecycle()
        ArtifactsRoute(
            viewModel = artifactsViewModel,
            onSignIn = { navigator.navigate(DuaNavKey.Settings) },
            bottomBar = tabDock,
            onNew = { navigator.openNewDuaChat() },
            onOpenNotifications = { navigator.navigate(DuaNavKey.NotificationInbox) },
            onOpenMemory = { navigator.navigate(DuaNavKey.Memory) },
            onOpenChat = { chatId, title -> navigator.openChat(chatId, title) },
            memoryUnreadCount = memoryState.unreadCount,
        )
    }

    entry<DuaNavKey.Me> {
        val agentsState by agentsViewModel.uiState.collectAsStateWithLifecycle()
        val settingsState by settingsViewModel.uiState.collectAsStateWithLifecycle()
        PublicProfileScreen(
            bottomBar = tabDock,
            onOpenSettings = { navigator.navigate(DuaNavKey.Settings) },
            displayName = settingsState.profileName,
            username = settingsState.profileUsername,
            agents = agentsState.agents.map { it.name },
            photoPath = settingsState.profilePhotoPath,
            onEditProfile = { navigator.navigate(DuaNavKey.Profile) },
            onOpenNotifications = { navigator.navigate(DuaNavKey.NotificationInbox) },
        )
    }

    entry<DuaNavKey.Create> { key ->
        val sessionToken by TokenStore.session.collectAsStateWithLifecycle()
        val websiteFailed = stringResource(R.string.create_website_failed)
        val slidesFailed = stringResource(R.string.create_slides_failed)
        CreateKindScreen(
            kind = key.kind,
            onBack = navigator::popBack,
            signedIn = sessionToken != null,
            onBanao = { prompt ->
                when (key.kind) {
                    "website" -> artifactsRepository.createWebsite(prompt, websiteFailed)
                    "slides" -> artifactsRepository.createSlides(prompt, slidesFailed)
                    else -> artifactsRepository.createDocument(prompt)
                }
            },
            onOpenLibrary = { navigator.navigateToTab(HomeTab.Space) },
            onSignIn = { navigator.navigate(DuaNavKey.Settings) },
            imagine = remember(sessionToken) { if (sessionToken != null) RemoteImagineApi() else null },
            build = remember(sessionToken) { if (sessionToken != null) RemoteBuildApi() else null },
        )
    }

}
