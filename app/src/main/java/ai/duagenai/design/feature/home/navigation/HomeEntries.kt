package ai.duagenai.design.feature.home.navigation

import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.core.common.AGENT_CHAT_ID
import ai.duagenai.design.core.common.DUA_AI_TITLE
import ai.duagenai.design.core.data.RemoteTasksDataSource
import ai.duagenai.design.core.data.TaskAttention
import ai.duagenai.design.core.data.TaskOpenRequest
import ai.duagenai.design.core.model.HomeTab
import ai.duagenai.design.core.ui.LocalMainChatChrome
import ai.duagenai.design.core.ui.MainChatChrome
import ai.duagenai.design.core.ui.SharedArtifacts
import ai.duagenai.design.core.ui.SharedSettings
import ai.duagenai.design.feature.home.ui.ChatHistoryRoute
import ai.duagenai.design.feature.home.ui.EverythingHubScreen
import ai.duagenai.design.feature.home.ui.HomeDockFolded
import ai.duagenai.design.feature.home.ui.HomeMode
import ai.duagenai.design.feature.home.ui.HomeRoute
import ai.duagenai.design.feature.home.ui.HomeViewModel
import ai.duagenai.design.feature.home.ui.HubTasksLoad
import ai.duagenai.design.feature.home.ui.MainChatLoad
import ai.duagenai.design.nav.DUA_THREAD_TITLE
import ai.duagenai.design.nav.DuaNavKey
import ai.duagenai.design.nav.DuaNavigator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.lifecycle.HasDefaultViewModelProviderFactory
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey

/** How far the read of the owner's tasks got, and [retry] to read them again. */
private class OwnerTasksRead(
    val load: HubTasksLoad,
    val retry: () -> Unit,
)

/**
 * Reads the owner's tasks into [TaskAttention] each time the calling screen opens (signed in only). Shared by Dua
 * home, for the Sidebar menu's dot, and the Everything Hub, which lists them.
 */
@Composable
private fun rememberOwnerTasksRead(
    sessionKey: String?,
    tasksSource: RemoteTasksDataSource,
): OwnerTasksRead {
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
    val load =
        when {
            sessionKey == null -> HubTasksLoad.SignedOut
            failed -> HubTasksLoad.Failed
            loaded -> HubTasksLoad.Loaded
            else -> HubTasksLoad.Loading
        }
    return OwnerTasksRead(load) { attempt++ }
}

/** A ViewModel store of its own; the saved state (such as a chat's chosen mode) stays with the back stack [entry]. */
private class ShownOnlyOwner(
    entry: ViewModelStoreOwner,
) : ViewModelStoreOwner,
    HasDefaultViewModelProviderFactory {
    private val defaults = entry as? HasDefaultViewModelProviderFactory
    override val viewModelStore = ViewModelStore()
    override val defaultViewModelProviderFactory: ViewModelProvider.Factory =
        defaults?.defaultViewModelProviderFactory ?: ViewModelProvider.NewInstanceFactory()
    override val defaultViewModelCreationExtras: CreationExtras =
        defaults?.defaultViewModelCreationExtras ?: CreationExtras.Empty
}

/**
 * Holds [content]'s ViewModels only while it is on screen. The main chat stays at the bottom of the back stack, so
 * without this it would never count as left, and a reply running in it would have no floating card on other screens.
 */
@Composable
private fun LeftWhenHidden(content: @Composable () -> Unit) {
    val entryOwner = checkNotNull(LocalViewModelStoreOwner.current)
    val owner = remember(entryOwner) { ShownOnlyOwner(entryOwner) }
    DisposableEffect(owner) { onDispose { owner.viewModelStore.clear() } }
    CompositionLocalProvider(LocalViewModelStoreOwner provides owner, content = content)
}

/** Registers the main screen, Chat history and the Everything Hub, the dock's middle tab, which draws the shared [tabDock]. */
internal fun EntryProviderScope<NavKey>.homeEntries(
    navigator: DuaNavigator,
    openDrawer: () -> Unit,
    openSignIn: () -> Unit,
    onSelectTab: (HomeTab) -> Unit,
    tabDock: @Composable () -> Unit,
    /** The Everything chat, the main screen (owner decision 24 Dec 2026); null while signed out or not known yet. */
    mainChat: () -> (@Composable () -> Unit)?,
    /** Why [mainChat] is null, and [onRetryMainChat] to try again. */
    mainChatLoad: () -> MainChatLoad,
    onRetryMainChat: () -> Unit,
    homeViewModel: HomeViewModel,
    artifactsViewModel: SharedArtifacts,
    settingsViewModel: SharedSettings,
    onConversationDeleted: (String) -> Unit,
    /** Null reads the session; a test that has no server says so itself. */
    signedInOverride: Boolean? = null,
) {
    entry<DuaNavKey.Home> {
        val artifactsTabState by artifactsViewModel.uiState.collectAsStateWithLifecycle()
        val settingsState by settingsViewModel.uiState.collectAsStateWithLifecycle()
        // The owner's tasks, read again whenever the main screen opens (signed in only), for the Sidebar menu's dot
        // and today's work on the main chat.
        val sessionKey by TokenStore.sessionKey.collectAsStateWithLifecycle()
        val tasksRead = rememberOwnerTasksRead(sessionKey, remember { RemoteTasksDataSource() })
        val workFailed = tasksRead.load == HubTasksLoad.Failed
        val retryWork by rememberUpdatedState(tasksRead.retry)
        val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()
        val chat = mainChat()
        if (chat != null && homeState.mode == HomeMode.Dua) {
            val chrome =
                remember(openDrawer, tabDock, workFailed) {
                    MainChatChrome(
                        onOpenDrawer = openDrawer,
                        dock = tabDock,
                        foldedDock = { onOpen -> HomeDockFolded(onClick = onOpen) },
                        workFailed = workFailed,
                        onRetryWork = { retryWork() },
                    )
                }
            CompositionLocalProvider(LocalMainChatChrome provides chrome) {
                LeftWhenHidden(chat)
            }
        } else {
            HomeRoute(
                viewModel = homeViewModel,
                onOpenDrawer = openDrawer,
                onSendDuaMessage = { text ->
                    navigator.openNewDuaChat(title = DUA_THREAD_TITLE, initialMessage = text)
                },
                onOpenCreate = { kind -> navigator.navigate(DuaNavKey.Create(kind)) },
                onOpenVoiceLive = { navigator.navigate(DuaNavKey.VoiceLive) },
                onOpenMe = { navigator.navigate(DuaNavKey.Me) },
                onOpenHistory = { navigator.navigate(DuaNavKey.ChatHistory, singleTop = true) },
                signedOut = !(signedInOverride ?: (sessionKey != null)),
                onSelectTab = onSelectTab,
                userPhotoPath = settingsState.profilePhotoPath,
                hasUnreadSpace = artifactsTabState.hasUnreadSpace,
                mainChatLoad = mainChatLoad(),
                onRetryMainChat = onRetryMainChat,
                onOpenDuaAiChat = { navigator.openChat(AGENT_CHAT_ID, DUA_AI_TITLE) },
                onOpenListedChat = { chatId, title -> navigator.openChat(chatId, title) },
                onConversationDeleted = onConversationDeleted,
                onSignIn = openSignIn,
            )
        }
    }
    entry<DuaNavKey.ChatHistory> {
        val sessionKey by TokenStore.sessionKey.collectAsStateWithLifecycle()
        ChatHistoryRoute(
            viewModel = homeViewModel,
            signedOut = !(signedInOverride ?: (sessionKey != null)),
            onBack = navigator::popBack,
            onOpenChat = { chatId, title -> navigator.openChat(chatId, title) },
            onNewChat = { navigator.navigate(DuaNavKey.ChooseAgent, singleTop = true) },
            onSignIn = openSignIn,
            onConversationDeleted = onConversationDeleted,
        )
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
            bottomBar = tabDock,
        )
    }
}
