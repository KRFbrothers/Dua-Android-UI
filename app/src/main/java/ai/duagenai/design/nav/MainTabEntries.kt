package ai.duagenai.design.nav

import ai.duagenai.design.R
import ai.duagenai.design.core.ui.DuaFeatures
import ai.duagenai.design.core.ui.rememberUrlOpener
import ai.duagenai.design.data.AgentsRepository
import ai.duagenai.design.data.ArtifactsRepository
import ai.duagenai.design.data.ArtifactsUiState
import ai.duagenai.design.data.ChatTranscriptStore
import ai.duagenai.design.data.ConversationsRepository
import ai.duagenai.design.data.ConversationsUiState
import ai.duagenai.design.data.RemoteAccountDataSource
import ai.duagenai.design.data.RemoteBriefDataSource
import ai.duagenai.design.data.RemoteBuildApi
import ai.duagenai.design.data.RemoteGroupsDataSource
import ai.duagenai.design.data.RemoteImagineApi
import ai.duagenai.design.data.RemoteTasksDataSource
import ai.duagenai.design.data.createTaskWithoutStarting
import ai.duagenai.design.data.TokenStore
import ai.duagenai.design.feature.agents.AgentsRoute
import ai.duagenai.design.feature.agents.AgentsViewModel
import ai.duagenai.design.feature.agents.AutomationsNotice
import ai.duagenai.design.feature.artifacts.ArtifactsRoute
import ai.duagenai.design.feature.artifacts.ArtifactsViewModel
import ai.duagenai.design.feature.home.HomeRoute
import ai.duagenai.design.feature.home.HomeViewModel
import ai.duagenai.design.feature.memory.MemoryRoute
import ai.duagenai.design.feature.memory.MemoryViewModel
import ai.duagenai.design.feature.settings.SettingsViewModel
import ai.duagenai.design.screens.DuaCodeRoute
import ai.duagenai.design.screens.DuaScheduleRoute
import ai.duagenai.design.screens.DuaComputersRoute
import ai.duagenai.design.screens.DuaMakeScreen
import ai.duagenai.design.screens.DuaTaskAction
import ai.duagenai.design.screens.DuaTasksRoute
import ai.duagenai.design.screens.MakeTemplates
import ai.duagenai.design.screens.AGENT_CHAT_ID
import ai.duagenai.design.screens.AgentCatalogScreen
import ai.duagenai.design.screens.AgentTeamsPane
import ai.duagenai.design.screens.CreateKindScreen
import ai.duagenai.design.screens.DUA_AI_TITLE
import ai.duagenai.design.screens.DiscoverScreen
import ai.duagenai.design.screens.HomeTab
import ai.duagenai.design.screens.PublicProfileScreen
import ai.duagenai.design.screens.SearchCommand
import ai.duagenai.design.screens.SearchKind
import ai.duagenai.design.screens.SearchResult
import ai.duagenai.design.screens.SearchScope
import ai.duagenai.design.screens.searchScopes
import ai.duagenai.design.screens.SearchScreen
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Registers the primary bottom-dock tabs (`Home`, `Agents`, `Discover`,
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
    groupsDataSource: RemoteGroupsDataSource,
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
            onOpenComputers = { navigator.navigate(DuaNavKey.Computers) },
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
                    loadCircle = { groupsDataSource.circle() },
                    loadAccountId = { groupsDataSource.accountId() },
                )
            },
        )
    }

    entry<DuaNavKey.Discover> {
        // The key stays registered so a saved back stack still resolves.
        // While Discover is hidden, that restore shows the catalog, not a blank page.
        if (!DuaFeatures.discoverTab) {
            AgentCatalogScreen(
                repository = agentsRepository,
                onBack = navigator::popBack,
                onOpenChat = { chatId, title ->
                    scope.launch { conversationsRepository.refresh() }
                    navigator.replaceTop(DuaNavKey.Chat(chatId, title))
                },
                loadCircle = { groupsDataSource.circle() },
                loadAccountId = { groupsDataSource.accountId() },
            )
        } else {
            val artifactsState by artifactsViewModel.uiState.collectAsStateWithLifecycle()
            val artifactsLoad = artifactsState.loadState
            DiscoverScreen(
                bottomBar = tabDock,
                artifacts = (artifactsLoad as? ArtifactsUiState.Loaded)?.artifacts,
                artifactsError = (artifactsLoad as? ArtifactsUiState.Error)?.message,
                onRetryArtifacts = artifactsViewModel::retry,
                catalogRepository = agentsRepository,
                onOpenChat = { chatId, title -> navigator.openChat(chatId, title) },
                onNewChat = { navigator.openNewDuaChat() },
                onOpenSearch = { navigator.navigate(DuaNavKey.Search, singleTop = true) },
                onFetchVersions = artifactsViewModel::fetchVersions,
                onRevise = artifactsViewModel::reviseArtifact,
                onFetchFileUrl = artifactsViewModel::fileUrl,
            )
        }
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
        val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()
        val conversationsState = homeState.conversationsState
        val memoryState by memoryViewModel.uiState.collectAsStateWithLifecycle()
        ArtifactsRoute(
            viewModel = artifactsViewModel,
            onSignIn = { navigator.navigate(DuaNavKey.Settings) },
            bottomBar = tabDock,
            onNew = { navigator.openNewDuaChat() },
            onOpenNotifications = { navigator.navigate(DuaNavKey.NotificationInbox) },
            onOpenMemory = { navigator.navigate(DuaNavKey.Memory) },
            // Friend groups are hidden for now (DuaFeatures.friends), so Share to a group stays off.
            shareGroups = if (!DuaFeatures.friends) emptyList() else (conversationsState as? ConversationsUiState.Loaded)
                ?.conversations?.filter { it.isFriendGroup }.orEmpty(),
            groupsDataSource = groupsDataSource,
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
            onOpenContacts = { navigator.navigate(DuaNavKey.FriendGroups) },
            onOpenNotifications = { navigator.navigate(DuaNavKey.NotificationInbox) },
            onOpenFriends = { navigator.navigate(DuaNavKey.Friends) },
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

    entry<DuaNavKey.Make> {
        val artifactsState by artifactsViewModel.uiState.collectAsStateWithLifecycle()
        val artifacts = (artifactsState.loadState as? ArtifactsUiState.Loaded)?.artifacts.orEmpty()
        val urlOpener = rememberUrlOpener()
        val newArtifactPrompt = stringResource(R.string.agent_artifacts_new_prompt)
        val templatePrompts = MakeTemplates.associate { it.id to stringResource(it.promptRes) }
        DuaMakeScreen(
            artifacts = artifacts,
            onBack = navigator::popBack,
            onTemplate = { template -> navigator.openNewDuaChat(initialMessage = templatePrompts[template.id]) },
            onArtifact = { artifact ->
                val chatId = artifact.conversationId
                if (!urlOpener.open(artifact.url) && chatId != null) {
                    navigator.openChat(chatId, artifact.title)
                }
            },
            onNewArtifact = { navigator.openNewDuaChat(initialMessage = newArtifactPrompt) },
        )
    }

    entry<DuaNavKey.Computers> {
        DuaComputersRoute(onBack = navigator::popBack)
    }

    entry<DuaNavKey.Code> {
        DuaCodeRoute(onBack = navigator::popBack)
    }

    entry<DuaNavKey.Schedule> {
        // Signed in: the shared schedule list (every agent, or the one Automations opened).
        // Signed out: no call, and the screen stays empty.
        val sessionToken by TokenStore.session.collectAsStateWithLifecycle()
        val agentsState by agentsViewModel.uiState.collectAsStateWithLifecycle()
        val signedIn = sessionToken != null
        val scheduleAgentIds = agentsState.agents.map { it.id }
        LaunchedEffect(sessionToken, scheduleAgentIds) {
            if (signedIn) agentsViewModel.ensureSchedulesLoaded()
        }
        val all = agentsState.allTriggers
        val filterId = agentsState.scheduleAgentId
        val shown = when {
            all == null -> null
            filterId == null -> all
            else -> all.filter { it.agentId == filterId }
        }
        val banner = agentsState.automationsError ?: when (agentsState.automationsNotice) {
            AutomationsNotice.Saved -> stringResource(R.string.automation_notice_saved)
            AutomationsNotice.Deleted -> stringResource(R.string.automation_notice_deleted)
            AutomationsNotice.Ran -> stringResource(R.string.automation_notice_ran)
            null -> null
        }
        DuaScheduleRoute(
            onBack = navigator::popBack,
            sharedTriggers = if (signedIn) shown else null,
            sharedLoading = signedIn && shown == null && agentsState.allTriggersError == null,
            sharedError = if (signedIn && shown == null) agentsState.allTriggersError else null,
            onSetEnabled = if (signedIn) agentsViewModel::setTriggerEnabled else null,
            onSave = if (signedIn) agentsViewModel::saveTrigger else null,
            onRun = if (signedIn) agentsViewModel::runTrigger else null,
            onDelete = if (signedIn) agentsViewModel::deleteTrigger else null,
            busy = agentsState.triggerBusy,
            draftPrompt = agentsState.scheduleDraft,
            onDraftConsumed = agentsViewModel::clearScheduleDraft,
            onRetryShared = agentsViewModel::loadAllTriggers,
            banner = banner,
        )
    }

    entry<DuaNavKey.Tasks> {
        // Signed in: the owner's saved tasks from `/api/tasks*`. Signed out: no call, the list starts empty.
        val sessionToken by TokenStore.session.collectAsStateWithLifecycle()
        val tasksSource = remember { RemoteTasksDataSource() }
        val urlOpener = rememberUrlOpener()
        DuaTasksRoute(
            onBack = navigator::popBack,
            load = if (sessionToken != null) tasksSource::fetchAll else null,
            onCreateTask = if (sessionToken != null) { prompt ->
                createTaskWithoutStarting(tasksSource, prompt)
            } else null,
            onAction = if (sessionToken != null) { task, action ->
                when (action) {
                    DuaTaskAction.Start -> tasksSource.start(task.id)
                    DuaTaskAction.Continue -> tasksSource.continueTask(task.id)
                    DuaTaskAction.Cancel -> tasksSource.cancel(task.id)
                    DuaTaskAction.Retry -> tasksSource.retry(task.id)
                }
            } else null,
            onOpenStudio = { task ->
                if (!urlOpener.open(task.artifactUrl)) {
                    navigator.navigate(DuaNavKey.Artifacts, singleTop = true)
                }
            },
        )
    }

    entry<DuaNavKey.Search> {
        val chatMeta = stringResource(R.string.search_meta_chat)
        val agentMeta = stringResource(R.string.search_meta_agent)
        val spaceMeta = stringResource(R.string.search_meta_space)
        val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()
        val agentsState by agentsViewModel.uiState.collectAsStateWithLifecycle()
        val artifactsState by artifactsViewModel.uiState.collectAsStateWithLifecycle()
        val threads = transcriptStore?.threads?.collectAsStateWithLifecycle()?.value.orEmpty()
        var remoteConversations by remember { mutableStateOf<List<ai.duagenai.design.data.ConversationItem>>(emptyList()) }
        var searchJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
        val conversations = remember(homeState.conversations, remoteConversations) {
            val seen = homeState.conversations.mapTo(HashSet()) { it.id }
            homeState.conversations + remoteConversations.filter { it.id !in seen }
        }
        val remoteAgents = agentsState.agents
        val artifacts = (artifactsState.loadState as? ArtifactsUiState.Loaded)
            ?.artifacts.orEmpty()
        val results = remember(conversations, remoteAgents, artifacts, threads, chatMeta, agentMeta, spaceMeta) {
            val conversationTitles = conversations.associate { it.id to it.title }
            val messageHits = threads.entries.flatMap { (threadId, msgs) ->
                val title = conversationTitles[threadId] ?: chatMeta
                msgs.mapIndexedNotNull { idx, msg ->
                    val text = msg.text.trim()
                    if (text.isEmpty()) return@mapIndexedNotNull null
                    SearchResult(
                        id = "msg_${threadId}_$idx",
                        kind = SearchKind.Chat,
                        title = title,
                        meta = text.take(140),
                        scopes = setOf(SearchScope.Messages, SearchScope.Chats),
                        conversationId = threadId,
                        highlightText = text.take(80),
                    )
                }
            }
            conversations.map { SearchResult(it.id, SearchKind.Chat, it.title, it.lastMessagePreview.ifBlank { chatMeta }) } +
                messageHits +
                remoteAgents.map { SearchResult(it.id, SearchKind.Agent, it.name, it.description.ifBlank { agentMeta }) } +
                artifacts.map {
                    SearchResult(
                        id = it.id,
                        kind = SearchKind.Space,
                        title = it.title,
                        meta = spaceMeta.format(it.kind.ifBlank { it.type }),
                        scopes = it.searchScopes(),
                        badge = it.title.substringAfterLast('.', "").takeIf { ext -> ext.length in 1..4 }
                            ?.uppercase().orEmpty(),
                    )
                }
        }
        val urlOpener = rememberUrlOpener()
        SearchScreen(
            results = results,
            onBack = navigator::popBack,
            onQueryChange = { q ->
                searchJob?.cancel()
                val trimmed = q.trim()
                if (trimmed.isNotEmpty() && TokenStore.token != null) {
                    searchJob = scope.launch {
                        kotlinx.coroutines.delay(250L)
                        remoteConversations = runCatching { conversationsRepository.filter(trimmed) }.getOrDefault(emptyList())
                    }
                }
            },
            onCommand = { command ->
                when (command) {
                    SearchCommand.NewChat -> navigator.openNewDuaChat()
                    SearchCommand.VoiceLive -> navigator.navigate(DuaNavKey.VoiceLive)
                    SearchCommand.CreateAgent -> navigator.navigate(DuaNavKey.CreateAgent)
                }
            },
            onOpen = { result ->
                when (result.kind) {
                    SearchKind.Chat -> navigator.openChat(
                        chatId = result.conversationId ?: result.id,
                        title = result.title,
                        highlightText = result.highlightText,
                    )
                    SearchKind.Agent -> navigator.openChat(result.id, result.title)
                    SearchKind.Space -> if (!urlOpener.open(artifacts.firstOrNull { it.id == result.id }?.url)) {
                        navigator.navigate(DuaNavKey.Artifacts, singleTop = true)
                    }
                }
            },
        )
    }
}
