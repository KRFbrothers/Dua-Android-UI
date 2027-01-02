package ai.duagenai.design.feature.memory.ui

import ai.duagenai.design.DuaGenAIApplication
import ai.duagenai.design.R
import ai.duagenai.design.core.data.MemoryRepository
import ai.duagenai.design.core.model.MemoryItem
import ai.duagenai.design.core.ui.formatFailureSnackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import ai.duagenai.design.core.data.MemoryUiState as MemoryLoadState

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
    /** The `+` sheet's Make with Dua: starts a new chat. */
    onNew: () -> Unit = {},
    /** A template picked in the `+` sheet: starts a new chat with its prompt. Null hides the templates. */
    onTemplate: ((String) -> Unit)? = null,
    /** The header's menu circle: opens the Sidebar. */
    onOpenDrawer: (() -> Unit)? = null,
    /** Opens a chat (id, title): the "Open source chat" action. Null hides it. */
    onOpenChat: ((String, String) -> Unit)? = null,
    /** Opens the Next Actions screen from its card. */
    onOpenNextActions: (() -> Unit)? = null,
    /** Opens My Artifacts from its card. Null hides the card. */
    onOpenMyArtifacts: (() -> Unit)? = null,
    /** False once it is known that there is nothing in My Artifacts yet. */
    hasArtifacts: Boolean = true,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // Space is owner-only: a non-owner (ai_access false) sees the owner-only state, never "Sign in".
    val context = LocalContext.current
    val resources = LocalResources.current
    val container = remember(context) { (context.applicationContext as? DuaGenAIApplication)?.containerOrNull }
    val aiAccess by (container?.aiAccess ?: remember { MutableStateFlow<Boolean?>(null) }).collectAsStateWithLifecycle()
    val markReadFailed = stringResource(R.string.memory_mark_read_failed)
    val retryLabel = stringResource(R.string.action_retry)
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
                    val result =
                        snackbarHostState.showSnackbar(
                            message = event.message,
                            actionLabel = event.undoLabel.asString(context),
                            duration = SnackbarDuration.Short,
                        )
                    if (result == SnackbarResult.ActionPerformed) viewModel.undoDelete()
                }

                is MemoryUiEvent.ShowSnackbar -> {
                    val isFailure = viewModel.consumeMutationFailureSnackbar()
                    val canRetry = isFailure && viewModel.canRetryLastMutation
                    val causeMessage =
                        if (isFailure) viewModel.lastFailureCause?.let { resources.getString(it.messageRes) } else null
                    val message =
                        if (isFailure) {
                            formatFailureSnackbar(event.message, causeMessage ?: event.message)
                        } else {
                            event.message
                        }
                    scope.launch {
                        val result =
                            snackbarHostState.showSnackbar(
                                message = message,
                                actionLabel = if (canRetry) retryLabel else null,
                                duration =
                                    if (event.longDuration || canRetry) {
                                        SnackbarDuration.Long
                                    } else {
                                        SnackbarDuration.Short
                                    },
                            )
                        if (canRetry && result == SnackbarResult.ActionPerformed) {
                            viewModel.retryLastMutation()
                        }
                    }
                }
            }
        }
    }
    MemoryScreen(
        uiState =
            if (aiAccess == false) {
                uiState.copy(loadState = MemoryLoadState.Error(message = "", retryable = false, ownerOnly = true))
            } else {
                uiState
            },
        snackbarHostState = snackbarHostState,
        modifier = modifier,
        onQueryChange = viewModel::setQuery,
        onCategoryChange = viewModel::setCategory,
        onRefresh = viewModel::refresh,
        onRetry = viewModel::retry,
        onDelete = viewModel::delete,
        onForget = viewModel::forget,
        onShowSnackbar = viewModel::showSnackbar,
        onOpenInNewTab = onOpenInNewTab,
        onShare = onShare,
        onSignIn = onSignIn,
        bottomBar = bottomBar,
        onTopicChange = viewModel::setTopic,
        onTagChange = viewModel::setTag,
        onSortByUpdatesChange = viewModel::setSortByUpdates,
        onOpenPage = { viewModel.openPage(it.id, markReadFailed) },
        onClosePage = viewModel::closePage,
        onSavePage = { memory, edit, savedMessage ->
            viewModel.savePage(memory.id, edit.body, edit.tags, edit.topic, savedMessage)
        },
        onReorganize = viewModel::reorganize,
        onOpenHistory = { viewModel.openHistory(it.id) },
        onCloseHistory = viewModel::closeHistory,
        onRestoreVersion = { memory, version, message -> viewModel.restoreVersion(memory.id, version.id, message) },
        onCreatePage = viewModel::createPage,
        onClearCreatePageError = viewModel::clearCreatePageError,
        onSelectArtifact = onSelectArtifact,
        onNew = onNew,
        onTemplate = onTemplate,
        onOpenDrawer = onOpenDrawer,
        onLoadMore = viewModel::loadMore,
        onRetryLoadMore = viewModel::retryLoadMore,
        onMarkAllRead = viewModel::markAllRead,
        onOpenSourceChat =
            onOpenChat?.let { open ->
                { memory: MemoryItem ->
                    val chatId = memory.sourceConversationId
                    if (chatId != null) open(chatId, memory.title)
                }
            },
        onOpenNextActions = onOpenNextActions,
        onOpenMyArtifacts = onOpenMyArtifacts,
        hasArtifacts = hasArtifacts,
    )
}
