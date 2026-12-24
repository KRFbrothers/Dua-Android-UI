package ai.duagenai.design.feature.home.navigation

import ai.duagenai.design.R
import ai.duagenai.design.core.common.DUA_AI_TITLE
import ai.duagenai.design.core.data.fetchAgentConnectors
import ai.duagenai.design.core.ui.ComposerMcpSheet
import ai.duagenai.design.feature.agents.ui.AgentsViewModel
import ai.duagenai.design.feature.artifacts.ui.ArtifactsViewModel
import ai.duagenai.design.feature.home.ui.EverythingHubScreen
import ai.duagenai.design.feature.home.ui.HomeRoute
import ai.duagenai.design.feature.home.ui.HomeTab
import ai.duagenai.design.feature.home.ui.HomeViewModel
import ai.duagenai.design.feature.home.ui.HubTasksLoad
import ai.duagenai.design.feature.settings.ui.SettingsViewModel
import ai.duagenai.design.nav.DUA_THREAD_TITLE
import ai.duagenai.design.nav.DuaNavKey
import ai.duagenai.design.nav.DuaNavigator
import ai.duagenai.design.core.common.AGENT_CHAT_ID
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import ai.duagenai.design.core.data.TaskAttention
import ai.duagenai.design.core.data.TaskOpenRequest
import ai.duagenai.design.core.data.RemoteTasksDataSource
import ai.duagenai.design.core.data.taskNeedsOwner
import ai.duagenai.design.core.auth.TokenStore
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey

/** How far the read of the owner's tasks got, and [retry] to read them again. */
private class OwnerTasksRead(val load: HubTasksLoad, val retry: () -> Unit)

/**
 * Reads the owner's tasks into [TaskAttention] each time the calling screen opens (signed in only). Shared by Dua
 * home, which counts the ones that need the owner, and the Everything Hub, which lists them.
 */
@Composable
private fun rememberOwnerTasksRead(sessionKey: String?, tasksSource: RemoteTasksDataSource): OwnerTasksRead {
    val loaded by TaskAttention.loaded.collectAsStateWithLifecycle()
    var failed by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    LaunchedEffect(sessionKey, attempt) {
        failed = false
        if (sessionKey != null) {
            try {
                TaskAttention.update(tasksSource.fetchAll())
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                // Keep the last tasks; the Everything Hub and All tasks show the error and Retry.
                failed = true
            }
        }
    }
    val load = when {
        sessionKey == null -> HubTasksLoad.SignedOut
        failed -> HubTasksLoad.Failed
        loaded -> HubTasksLoad.Loaded
        else -> HubTasksLoad.Loading
    }
    return OwnerTasksRead(load) { attempt++ }
}

/**
 * Dua home's Plugins: the same read-only sheet as the chat's Connectors, with the servers read when it opens.
 * It says so while they load, when the read fails and when signed out, instead of "None configured".
 */
@Composable
private fun PluginsSheet(signedIn: Boolean, onDismiss: () -> Unit) {
    var connectors by remember { mutableStateOf<List<String>?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(signedIn) {
        if (!signedIn) return@LaunchedEffect
        failed = false
        try {
            connectors = fetchAgentConnectors()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            failed = true
        }
    }
    ComposerMcpSheet(
        title = stringResource(R.string.home_plugins),
        connectors = connectors.orEmpty(),
        emptyNote = stringResource(
            when {
                !signedIn -> R.string.plugins_sign_in
                failed -> R.string.plugins_load_failed
                connectors == null -> R.string.plugins_loading
                else -> R.string.mcp_none_configured
            },
        ),
        onDismiss = onDismiss,
    )
}

/** Registers Dua home and the Everything Hub, the dock's middle tab, which draws the shared [tabDock]. */
internal fun EntryProviderScope<NavKey>.homeEntries(
    navigator: DuaNavigator,
    openDrawer: () -> Unit,
    openSignIn: () -> Unit,
    onSelectTab: (HomeTab) -> Unit,
    tabDock: @Composable () -> Unit,
    homeViewModel: HomeViewModel,
    agentsViewModel: AgentsViewModel,
    artifactsViewModel: ArtifactsViewModel,
    settingsViewModel: SettingsViewModel,
    onConversationDeleted: (String) -> Unit,
) {
    entry<DuaNavKey.Home> {
        val artifactsTabState by artifactsViewModel.uiState.collectAsStateWithLifecycle()
        val settingsState by settingsViewModel.uiState.collectAsStateWithLifecycle()
        val tasksAttention by TaskAttention.needsOwner.collectAsStateWithLifecycle()
        // The owner's tasks, read again whenever Dua home opens (signed in only), for the "tasks need you" line.
        val sessionKey by TokenStore.sessionKey.collectAsStateWithLifecycle()
        val signedIn = sessionKey != null
        val allTasks by TaskAttention.tasks.collectAsStateWithLifecycle()
        rememberOwnerTasksRead(sessionKey, remember { RemoteTasksDataSource() })
        var pluginsOpen by rememberSaveable { mutableStateOf(false) }
        HomeRoute(
            viewModel = homeViewModel,
            onOpenDrawer = openDrawer,
            onOpenSettings = { navigator.navigate(DuaNavKey.Settings) },
            onSendDuaMessage = { text ->
                navigator.openNewDuaChat(title = DUA_THREAD_TITLE, initialMessage = text)
            },
            onOpenCreate = { kind -> navigator.navigate(DuaNavKey.Create(kind)) },
            onOpenVoiceLive = { navigator.navigate(DuaNavKey.VoiceLive) },
            onOpenMe = { navigator.navigate(DuaNavKey.Me) },
            onNewChat = { navigator.openNewDuaChat() },
            onSelectTab = onSelectTab,
            userPhotoPath = settingsState.profilePhotoPath,
            userName = settingsState.profileName,
            hasUnreadSpace = artifactsTabState.hasUnreadSpace,
            hasTasksAttention = tasksAttention,
            needsYouCount = if (signedIn) allTasks.count(::taskNeedsOwner) else 0,
            onOpenDuaAiChat = { navigator.openChat(AGENT_CHAT_ID, DUA_AI_TITLE) },
            onOpenListedChat = { chatId, title -> navigator.openChat(chatId, title) },
            onConversationDeleted = onConversationDeleted,
            onSignIn = openSignIn,
            onOpenPlugins = { pluginsOpen = true },
        )
        if (pluginsOpen) PluginsSheet(signedIn = signedIn, onDismiss = { pluginsOpen = false })
    }
    entry<DuaNavKey.Hub> {
        val artifactsTabState by artifactsViewModel.uiState.collectAsStateWithLifecycle()
        val sessionKey by TokenStore.sessionKey.collectAsStateWithLifecycle()
        val signedIn = sessionKey != null
        val allTasks by TaskAttention.tasks.collectAsStateWithLifecycle()
        val tasksRead = rememberOwnerTasksRead(sessionKey, remember { RemoteTasksDataSource() })
        EverythingHubScreen(
            tasks = if (signedIn) allTasks else emptyList(),
            tasksLoad = tasksRead.load,
            onRetryTasks = tasksRead.retry,
            onSignIn = openSignIn,
            artifacts = if (signedIn) artifactsTabState.artifacts else emptyList(),
            onBack = navigator::popBack,
            // Pushed on top of the hub, so Back returns here.
            onOpenTasks = { navigator.navigate(DuaNavKey.Tasks, singleTop = true) },
            onOpenTask = { task ->
                TaskOpenRequest.request(task.id)
                navigator.navigate(DuaNavKey.Tasks, singleTop = true)
            },
            onOpenArtifact = { id ->
                artifactsViewModel.requestOpenArtifact(id)
                onSelectTab(HomeTab.Space)
            },
            onOpenSearch = { navigator.navigate(DuaNavKey.Search, singleTop = true) },
            onOpenSpace = { onSelectTab(HomeTab.Space) },
            onOpenAgents = { onSelectTab(HomeTab.Managed) },
            onAsk = { text -> navigator.openNewDuaChat(title = DUA_THREAD_TITLE, initialMessage = text) },
            onAttach = { navigator.openChat(AGENT_CHAT_ID, DUA_AI_TITLE) },
            onOpenVoiceLive = { navigator.navigate(DuaNavKey.VoiceLive) },
            bottomBar = tabDock
        )
    }
}
