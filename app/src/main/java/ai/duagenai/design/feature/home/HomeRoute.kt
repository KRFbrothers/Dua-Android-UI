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
    onNewChat: () -> Unit = {},
    onSelectTab: (HomeTab) -> Unit = {},
    selectedTab: HomeTab = HomeTab.Chats,
    onOpenDuaAiChat: () -> Unit = {},
    onOpenListedChat: (chatId: String, title: String) -> Unit = { _, _ -> },
    onSendDuaMessage: (String) -> Unit = {},
    onOpenCreate: (String) -> Unit = {},
    onOpenVoiceLive: () -> Unit = {},
    onOpenTasks: () -> Unit = {},
    onOpenMake: () -> Unit = {},
    onOpenComputers: () -> Unit = {},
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
        mode = uiState.mode,
        onModeChange = viewModel::setMode,
        onOpenSettings = onOpenSettings,
        onNewChat = onNewChat,
        onSelectTab = onSelectTab,
        selectedTab = selectedTab,
        onOpenDuaAiChat = onOpenDuaAiChat,
        onOpenListedChat = onOpenListedChat,
        onSendDuaMessage = onSendDuaMessage,
        onOpenCreate = onOpenCreate,
        onOpenVoiceLive = onOpenVoiceLive,
        onOpenTasks = onOpenTasks,
        onOpenMake = onOpenMake,
        onOpenComputers = onOpenComputers,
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
