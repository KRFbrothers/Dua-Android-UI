package ai.duagenai.design.feature.home.ui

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
    onOpenPlugins: () -> Unit = {},
    hasUnreadSpace: Boolean = false,
    hasTasksAttention: Boolean = false,
    needsYouCount: Int = 0,
    userPhotoPath: String? = null,
    userName: String = "",
    onSignIn: () -> Unit = {},
    /** The server deleted this conversation; a reply still running in it must stop. */
    onConversationDeleted: (String) -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val pinFailedMsg = stringResource(R.string.home_chat_pin_failed)
    val deleteFailedMsg = stringResource(R.string.home_chat_delete_failed)
    val renameFailedMsg = stringResource(R.string.home_chat_rename_failed)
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
        onOpenPlugins = onOpenPlugins,
        searchQuery = uiState.searchQuery,
        onSearchQueryChange = viewModel::setSearchQuery,
        filter = uiState.filter,
        onFilterChange = viewModel::setFilter,
        visibleConversations = uiState.visibleConversations,
        hasUnreadSpace = hasUnreadSpace,
        hasTasksAttention = hasTasksAttention,
        needsYouCount = needsYouCount,
        userPhotoPath = userPhotoPath,
        userName = userName,
        conversations = uiState.conversations,
        conversationsState = uiState.conversationsState,
        onRetryConversations = viewModel::retry,
        onSignIn = onSignIn,
        isRefreshing = uiState.isRefreshing,
        onRefresh = viewModel::refresh,
        onTogglePinConversation = { item -> viewModel.togglePin(item, pinFailedMsg) },
        onDeleteConversation = { item ->
            viewModel.deleteConversation(item, deleteFailedMsg) { onConversationDeleted(item.id) }
        },
        onRenameConversation = { item, newTitle -> viewModel.renameConversation(item, newTitle, renameFailedMsg) },
        snackbarHostState = snackbarHostState,
    )
}
