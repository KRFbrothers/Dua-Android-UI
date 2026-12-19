package ai.duagenai.design.feature.home.navigation

import ai.duagenai.design.core.common.DUA_AI_TITLE
import ai.duagenai.design.core.data.RemoteBriefDataSource
import ai.duagenai.design.core.data.RemoteTasksDataSource
import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.feature.agents.ui.AgentsViewModel
import ai.duagenai.design.feature.artifacts.ui.ArtifactsViewModel
import ai.duagenai.design.feature.home.ui.HomeRoute
import ai.duagenai.design.feature.home.ui.HomeTab
import ai.duagenai.design.feature.home.ui.HomeViewModel
import ai.duagenai.design.feature.settings.ui.SettingsViewModel
import ai.duagenai.design.nav.DUA_THREAD_TITLE
import ai.duagenai.design.nav.DuaNavKey
import ai.duagenai.design.nav.DuaNavigator
import ai.duagenai.design.core.common.AGENT_CHAT_ID
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey

/** Registers the home entries (moved unchanged from MainTabEntries.kt). */
internal fun EntryProviderScope<NavKey>.homeEntries(
    navigator: DuaNavigator,
    openDrawer: () -> Unit,
    openSignIn: () -> Unit,
    onSelectTab: (HomeTab) -> Unit,
    homeViewModel: HomeViewModel,
    agentsViewModel: AgentsViewModel,
    artifactsViewModel: ArtifactsViewModel,
    settingsViewModel: SettingsViewModel,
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
            onOpenSearch = { navigator.navigate(DuaNavKey.Search, singleTop = true) },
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
}
