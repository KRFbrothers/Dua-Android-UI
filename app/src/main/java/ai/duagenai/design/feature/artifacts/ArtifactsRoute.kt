package ai.duagenai.design.feature.artifacts

import ai.duagenai.design.DuaGenAIApplication
import ai.duagenai.design.data.ArtifactItem
import ai.duagenai.design.data.ArtifactsUiState as ArtifactsLoadState
import ai.duagenai.design.data.ConversationItem
import ai.duagenai.design.data.RemoteGroupsDataSource
import ai.duagenai.design.data.TokenStore
import ai.duagenai.design.screens.ArtifactPane
import ai.duagenai.design.screens.ArtifactsScreen
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import ai.duagenai.design.R
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/**
 * Artifacts (Space) destination: collects [ArtifactsViewModel] state and
 * events, marks the list seen (the dock's Space dot), and renders the
 * stateless [ArtifactsScreen] overload.
 *
 * The `ArtifactsScreen(repository = …)` entry still exists for previews and
 * for tests that construct the screen directly: it delegates here.
 */
@Composable
fun ArtifactsRoute(
    viewModel: ArtifactsViewModel,
    modifier: Modifier = Modifier,
    onOpenInNewTab: ((String) -> Unit)? = null,
    onSignIn: () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    /** The Space header `+`: starts a new chat. */
    onNew: () -> Unit = {},
    /** Opens the notifications inbox from the Space bell; null hides the bell. */
    onOpenNotifications: (() -> Unit)? = null,
    onOpenMemory: () -> Unit = {},
    shareGroups: List<ConversationItem> = emptyList(),
    groupsDataSource: RemoteGroupsDataSource? = null,
    /** Opens a chat (id, title): the detail sheet's "Open source chat". Null hides it. */
    onOpenChat: ((String, String) -> Unit)? = null,
    /** Unread memories for the Memory cell of the Space toggle. */
    memoryUnreadCount: Int = 0,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val sessionToken by TokenStore.session.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val bookmarkSyncFailed = stringResource(R.string.artifacts_bookmark_sync_failed)
    val bookmarkFailed = stringResource(R.string.artifacts_bookmark_failed)
    val realtimeUpdatedMsg = stringResource(R.string.realtime_artifacts_updated)
    val context = androidx.compose.ui.platform.LocalContext.current
    val container = remember(context) { (context.applicationContext as? DuaGenAIApplication)?.containerOrNull }
    val realtimeEvents = container?.realtimeEvents
    // Space is owner-only: a friend (ai_access false) sees the owner-only state, never "Sign in".
    val aiAccess by (container?.aiAccess ?: remember { MutableStateFlow<Boolean?>(null) }).collectAsStateWithLifecycle()
    val ownerOnly = aiAccess == false ||
        (uiState.loadState as? ArtifactsLoadState.Error)?.ownerOnly == true
    val currentOwnerOnly by rememberUpdatedState(ownerOnly)
    LaunchedEffect(realtimeEvents) {
        realtimeEvents?.collect { event ->
            // A friend's reload would only answer 403 again.
            if (currentOwnerOnly) return@collect
            if (event.table == "dua_artifacts" || event.table == "dua_artifact_versions") {
                if (event.eventType.equals("SYNC", ignoreCase = true)) {
                    viewModel.refresh()
                } else if (event.eventType.equals("INSERT", ignoreCase = true)) {
                    viewModel.refresh()
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(realtimeUpdatedMsg)
                }
            }
        }
    }
    LaunchedEffect(uiState.artifacts) {
        val ids = uiState.artifacts.map { it.id }
        if (ids.isNotEmpty()) viewModel.markLoadedSeen()
    }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is ArtifactsUiEvent.Deleted -> {
                    val result = snackbarHostState.showSnackbar(
                        message = event.message,
                        actionLabel = event.undoLabel,
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) viewModel.undoDelete()
                }
                is ArtifactsUiEvent.ShowSnackbar -> scope.launch {
                    snackbarHostState.showSnackbar(
                        message = event.message,
                        duration = if (event.longDuration) SnackbarDuration.Long else SnackbarDuration.Short,
                    )
                }
            }
        }
    }
    ArtifactsScreen(
        uiState = if (aiAccess == false) {
            uiState.copy(loadState = ArtifactsLoadState.Error(message = "", retryable = false, ownerOnly = true))
        } else {
            uiState
        },
        snackbarHostState = snackbarHostState,
        modifier = modifier,
        onQueryChange = viewModel::setQuery,
        onFilterChange = viewModel::setFilter,
        onViewModeChange = viewModel::setViewMode,
        onRefresh = viewModel::refresh,
        onRetry = viewModel::retry,
        onDelete = viewModel::delete,
        onToggleBookmark = { id -> viewModel.toggleBookmark(id, bookmarkSyncFailed, bookmarkFailed) },
        onFetchVersions = viewModel::fetchVersions,
        onRevise = viewModel::reviseArtifact,
        onEdit = viewModel::editArtifact,
        onRestoreVersion = viewModel::restoreArtifactVersion,
        onFetchFileUrl = viewModel::fileUrl,
        onUploadFile = if (sessionToken != null) viewModel::uploadFile else null,
        onRename = viewModel::rename,
        onSelectPane = { pane ->
            viewModel.selectPane(pane)
            if (pane == ArtifactPane.Memory) onOpenMemory()
        },
        onOpenInNewTab = onOpenInNewTab,
        onSignIn = onSignIn,
        bottomBar = bottomBar,
        onNew = onNew,
        onOpenNotifications = onOpenNotifications,
        shareGroups = shareGroups,
        groupsDataSource = groupsDataSource,
        onSourceFilterChange = viewModel::setSourceFilter,
        onLoadMore = viewModel::loadMore,
        onRetryLoadMore = viewModel::retryLoadMore,
        onOpenSourceChat = onOpenChat?.let { open ->
            { artifact: ArtifactItem ->
                val chatId = artifact.conversationId
                if (chatId != null) open(chatId, artifact.title)
            }
        },
        memoryUnreadCount = memoryUnreadCount,
        openArtifactId = uiState.openArtifactId,
        onOpenArtifactConsumed = viewModel::consumeOpenArtifact,
    )
}
