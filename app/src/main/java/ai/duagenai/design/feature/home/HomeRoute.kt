package ai.duagenai.design.feature.home

import ai.duagenai.design.screens.HomeScreen
import ai.duagenai.design.screens.HomeTab
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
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
    onOpenDuaWorkChat: () -> Unit = {},
    onOpenListedChat: (chatId: String, title: String) -> Unit = { _, _ -> },
    onSendDuaMessage: (String) -> Unit = {},
    onOpenCreate: (String) -> Unit = {},
    onOpenVoiceLive: () -> Unit = {},
    onCreateAgent: () -> Unit = {},
    onNewGroup: () -> Unit = {},
    onPublicProfileSettings: () -> Unit = {},
    profileName: String = "",
    profileUsername: String = "",
    profileAgents: List<String> = emptyList(),
    userAvatar: Painter? = null,
    hasUnreadSpace: Boolean = false,
    userPhotoPath: String? = null,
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
        onOpenDuaWorkChat = onOpenDuaWorkChat,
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
        publicProfileOpen = uiState.publicProfileOpen,
        onPublicProfileOpenChange = viewModel::setPublicProfileOpen,
        onPublicProfileSettings = onPublicProfileSettings,
        profileName = profileName,
        profileUsername = profileUsername,
        profileAgents = profileAgents,
        userAvatar = userAvatar,
        hasUnreadSpace = hasUnreadSpace,
        userPhotoPath = userPhotoPath,
        conversations = uiState.conversations,
        conversationsState = uiState.conversationsState,
        onRetryConversations = viewModel::retry,
        onSignIn = onSignIn,
        isRefreshing = uiState.isRefreshing,
        onRefresh = viewModel::refresh,
    )
}
