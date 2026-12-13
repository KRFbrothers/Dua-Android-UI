package ai.duagenai.design.feature.memory

import ai.duagenai.design.data.MemoryItem
import ai.duagenai.design.data.MemoryRepository
import ai.duagenai.design.screens.MemoryScreen
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch

/**
 * Memory destination: collects [MemoryViewModel] state and events, and
 * renders the stateless [MemoryScreen] overload.
 *
 * The `MemoryScreen(repository = …)` entry still exists for previews and for
 * tests that construct the screen directly: it delegates here.
 */
@Composable
fun MemoryRoute(
    viewModel: MemoryViewModel,
    modifier: Modifier = Modifier,
    repository: MemoryRepository? = null,
    onOpenInNewTab: ((String) -> Unit)? = null,
    onShare: ((String, String?) -> Unit)? = null,
    onSignIn: () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    /** The Space header's Artifact cell. */
    onSelectArtifact: () -> Unit = {},
    /** The Space header `+`: starts a new chat. */
    onNew: () -> Unit = {},
    /** Opens a chat (id, title): the detail's "Open source chat". Null hides it. */
    onOpenChat: ((String, String) -> Unit)? = null,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(repository) {
        if (repository != null) {
            viewModel.bind(repository)
            repository.load()
        }
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is MemoryUiEvent.Deleted -> {
                    val result = snackbarHostState.showSnackbar(
                        message = event.message,
                        actionLabel = event.undoLabel,
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) viewModel.undoDelete()
                }
                is MemoryUiEvent.ShowSnackbar -> scope.launch {
                    snackbarHostState.showSnackbar(
                        message = event.message,
                        duration = if (event.longDuration) SnackbarDuration.Long else SnackbarDuration.Short,
                    )
                }
            }
        }
    }
    MemoryScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        modifier = modifier,
        onQueryChange = viewModel::setQuery,
        onCategoryChange = viewModel::setCategory,
        onRefresh = viewModel::refresh,
        onRetry = viewModel::retry,
        onDelete = viewModel::delete,
        onToggleScope = viewModel::toggleScope,
        onShowSnackbar = viewModel::showSnackbar,
        onOpenInNewTab = onOpenInNewTab,
        onShare = onShare,
        onSignIn = onSignIn,
        bottomBar = bottomBar,
        onTopicChange = viewModel::setTopic,
        onOpenPage = { viewModel.openPage(it.id) },
        onClosePage = viewModel::closePage,
        onSavePage = { memory, edit, savedMessage ->
            viewModel.savePage(memory.id, edit.body, edit.tags, edit.topic, savedMessage)
        },
        onReorganize = viewModel::reorganize,
        onOpenHistory = { viewModel.openHistory(it.id) },
        onCloseHistory = viewModel::closeHistory,
        onRestoreVersion = { memory, version, message -> viewModel.restoreVersion(memory.id, version.id, message) },
        onCreatePage = viewModel::createPage,
        onSelectArtifact = onSelectArtifact,
        onNew = onNew,
        onLoadMore = viewModel::loadMore,
        onRetryLoadMore = viewModel::retryLoadMore,
        onMarkRead = { viewModel.markRead(it.id) },
        onMarkAllRead = viewModel::markAllRead,
        onOpenSourceChat = onOpenChat?.let { open ->
            { memory: MemoryItem ->
                val chatId = memory.sourceConversationId
                if (chatId != null) open(chatId, memory.title)
            }
        },
    )
}
