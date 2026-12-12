package ai.duagenai.design.feature.home

import ai.duagenai.design.screens.HomeScreen
import ai.duagenai.design.screens.HomeTab
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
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
    onOpenTasks: () -> Unit = {},
    onOpenSchedule: () -> Unit = {},
    onOpenMake: () -> Unit = {},
    onOpenCode: () -> Unit = {},
    onOpenComputers: () -> Unit = {},
    onNewThread: () -> Unit = {},
    onCreateAgent: () -> Unit = {},
    onNewGroup: () -> Unit = {},
    hasUnreadSpace: Boolean = false,
    userPhotoPath: String? = null,
    userName: String = "",
    onSignIn: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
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
        onOpenTasks = onOpenTasks,
        onOpenSchedule = onOpenSchedule,
        onOpenMake = onOpenMake,
        onOpenCode = onOpenCode,
        onOpenComputers = onOpenComputers,
        onNewThread = onNewThread,
        onCreateAgent = onCreateAgent,
        onNewGroup = onNewGroup,
        searchQuery = uiState.searchQuery,
        onSearchQueryChange = viewModel::setSearchQuery,
        filter = uiState.filter,
        onFilterChange = viewModel::setFilter,
        visibleConversations = uiState.visibleConversations,
        hasUnreadSpace = hasUnreadSpace,
        userPhotoPath = userPhotoPath,
        userName = userName,
        conversations = uiState.conversations,
        conversationsState = uiState.conversationsState,
        onRetryConversations = viewModel::retry,
        onSignIn = onSignIn,
        isRefreshing = uiState.isRefreshing,
        onRefresh = viewModel::refresh,
    )
}
