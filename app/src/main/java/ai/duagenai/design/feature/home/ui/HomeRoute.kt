package ai.duagenai.design.feature.home.ui

import ai.duagenai.design.core.model.ArtifactItem
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.feature.tasks.ui.DuaTaskAction
import ai.duagenai.design.R
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * Home destination: collects [HomeViewModel.uiState] and renders [HomeScreen].
 *
 * Navigation, the dock, the profile photo and Space-unread stay with the host
 * (they are not Home business logic). [viewModel] is typically the
 * activity-scoped instance the host also hands the drawer, so mode and the
 * conversation list cannot drift.
 */
@Composable
fun HomeRoute(
    viewModel: HomeViewModel,
    modifier: Modifier = Modifier,
    onOpenDrawer: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenMe: () -> Unit = {},
    onNewChat: () -> Unit = {},
    onSelectTab: (HomeTab) -> Unit = {},
    onOpenDuaAiChat: () -> Unit = {},
    onOpenListedChat: (chatId: String, title: String) -> Unit = { _, _ -> },
    onSendDuaMessage: (String) -> Unit = {},
    onOpenCreate: (String) -> Unit = {},
    onOpenVoiceLive: () -> Unit = {},
    onCreateAgent: () -> Unit = {},
    onNewGroup: () -> Unit = {},
    hasUnreadSpace: Boolean = false,
    hasTasksAttention: Boolean = false,
    pulseTasks: List<DuaTask> = emptyList(),
    pulseNeedsYouCount: Int = 0,
    /** All of the owner's tasks for the Everything Hub's Important list; null falls back to [pulseTasks]. */
    hubTasks: List<DuaTask>? = null,
    hubTasksLoad: HubTasksLoad = HubTasksLoad.Loaded,
    onRetryHubTasks: () -> Unit = {},
    /** The owner's artifacts for the Everything Hub's Artifacts row. */
    hubArtifacts: List<ArtifactItem> = emptyList(),
    onOpenTasks: () -> Unit = {},
    onOpenTask: ((DuaTask) -> Unit)? = null,
    onOpenArtifact: ((String) -> Unit)? = null,
    onOpenSearch: () -> Unit = {},
    onPulseAction: (suspend (DuaTask, DuaTaskAction) -> Unit)? = null,
    smartPromptMemoryTitle: String? = null,
    userPhotoPath: String? = null,
    userName: String = "",
    onSignIn: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val pinFailedMsg = stringResource(R.string.home_chat_pin_failed)
    val deleteFailedMsg = stringResource(R.string.home_chat_delete_failed)
    LaunchedEffect(viewModel) {
        viewModel.events.collect { message -> snackbarHostState.showSnackbar(message) }
    }
    HomeScreen(
        modifier = modifier,
        onOpenDrawer = onOpenDrawer,
        onOpenSettings = onOpenSettings,
        mode = uiState.mode,
        onOpenMe = onOpenMe,
        onNewChat = onNewChat,
        onSelectTab = onSelectTab,
        onOpenDuaAiChat = onOpenDuaAiChat,
        onOpenListedChat = onOpenListedChat,
        onSendDuaMessage = onSendDuaMessage,
        onOpenCreate = onOpenCreate,
        onOpenVoiceLive = onOpenVoiceLive,
        onCreateAgent = onCreateAgent,
        onNewGroup = onNewGroup,
        searchQuery = uiState.searchQuery,
        onSearchQueryChange = viewModel::setSearchQuery,
        filter = uiState.filter,
        onFilterChange = viewModel::setFilter,
        visibleConversations = uiState.visibleConversations,
        hasUnreadSpace = hasUnreadSpace,
        hasTasksAttention = hasTasksAttention,
        pulseTasks = pulseTasks,
        pulseNeedsYouCount = pulseNeedsYouCount,
        hubTasks = hubTasks,
        hubTasksLoad = hubTasksLoad,
        onRetryHubTasks = onRetryHubTasks,
        hubArtifacts = hubArtifacts,
        onOpenTasks = onOpenTasks,
        onOpenTask = onOpenTask,
        onOpenArtifact = onOpenArtifact,
        onOpenSearch = onOpenSearch,
        onPulseAction = onPulseAction,
        smartPromptMemoryTitle = smartPromptMemoryTitle,
        userPhotoPath = userPhotoPath,
        userName = userName,
        conversations = uiState.conversations,
        conversationsState = uiState.conversationsState,
        onRetryConversations = viewModel::retry,
        onSignIn = onSignIn,
        isRefreshing = uiState.isRefreshing,
        onRefresh = viewModel::refresh,
        onTogglePinConversation = { item -> viewModel.togglePin(item, pinFailedMsg) },
        onDeleteConversation = { item -> viewModel.deleteConversation(item, deleteFailedMsg) },
        snackbarHostState = snackbarHostState,
    )
}
