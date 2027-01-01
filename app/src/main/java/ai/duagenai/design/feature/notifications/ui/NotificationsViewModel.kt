package ai.duagenai.design.feature.notifications.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.model.NotificationItem
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.network.safeUserMessage
import android.util.Log
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.TimeZone

/** Everything the notifications inbox route owns, produced only by [NotificationsViewModel]. */
data class NotificationsUiState(
    /** The notifications as last loaded; null while loading or after a failed load. */
    val items: List<NotificationItem>? = null,
    /**
     * The failed load's safe sentence, "" when there is none (the route then shows the generic
     * "Could not load notifications."), or null when the load did not fail.
     */
    val error: String? = null,
    val filter: NotificationFilter = NotificationFilter.All,
    /** Bumped by [NotificationsViewModel.retry]; the route reloads when it changes. */
    val reloadToken: Int = 0,
)

/** One-time messages for the notifications inbox snackbar. */
sealed interface NotificationsUiEvent {
    /**
     * Marking read failed. [message] is the server's safe sentence, or null to show the generic
     * "Could not update notification. Try again."
     */
    data class MarkReadFailed(
        val message: String?,
    ) : NotificationsUiEvent
}

/**
 * Owns the notifications inbox state: loading, retry, the All / Unread filter, and the optimistic
 * mark-read (a tapped row or mark-all-read) that puts failed rows back. The route passes the data
 * calls in, so this class never builds a data source itself.
 */
class NotificationsViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(NotificationsUiState())
    val uiState: StateFlow<NotificationsUiState> = _uiState.asStateFlow()

    private val _events = Channel<NotificationsUiEvent>(Channel.BUFFERED)
    val events: Flow<NotificationsUiEvent> = _events.receiveAsFlow()

    private var loadJob: Job? = null

    /** Shows the spinner, then the list or the failure. Called by the route on start and after [retry]. */
    fun load(load: suspend () -> List<NotificationItem>) {
        loadJob?.cancel()
        _uiState.update { it.copy(items = null, error = null) }
        loadJob =
            viewModelScope.launch {
                try {
                    val loaded = load()
                    _uiState.update { it.copy(items = loaded, error = null) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.d(TAG, "Failed to load notifications", e)
                    _uiState.update { it.copy(items = null, error = e.safeUserMessage("")) }
                }
            }
    }

    /** Try again after a failed load. */
    fun retry() {
        _uiState.update { it.copy(reloadToken = it.reloadToken + 1) }
    }

    fun setFilter(filter: NotificationFilter) {
        _uiState.update { it.copy(filter = filter) }
    }

    /** Mark-all-read: every unread row, if the list is loaded. */
    fun markAllRead(
        markScope: CoroutineScope,
        markRead: suspend (String) -> Boolean,
    ) {
        val ids =
            _uiState.value.items
                ?.filter { it.isUnread }
                ?.map { it.id }
                ?.toSet() ?: return
        markReadLocally(ids, markScope, markRead)
    }

    /**
     * Turns [ids] read at once, then calls [markRead] for each on [markScope]. Rows the server did not
     * mark go back to their old status and the user is told. [markScope] is the caller's, so a read
     * call still finishes when a tap leaves the inbox.
     */
    fun markReadLocally(
        ids: Set<String>,
        markScope: CoroutineScope,
        markRead: suspend (String) -> Boolean,
    ) {
        val currentItems = _uiState.value.items ?: return
        val previousStatuses =
            currentItems
                .filter { it.id in ids }
                .associate { it.id to it.status }
        if (previousStatuses.isEmpty()) return
        _uiState.update { state ->
            state.copy(items = state.items?.map { if (it.id in previousStatuses) it.copy(status = "read") else it })
        }
        markScope.launch {
            val failedIds = mutableMapOf<String, String>()
            var failureMessage: String? = null
            var failed = false
            for ((id, previousStatus) in previousStatuses) {
                val succeeded =
                    try {
                        markRead(id)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        if (!failed) {
                            failureMessage = (e as? ApiError)?.userMessage?.takeIf { it.isNotBlank() }
                        }
                        false
                    }
                if (!succeeded) {
                    failedIds[id] = previousStatus
                    failed = true
                }
            }
            if (failedIds.isNotEmpty()) {
                _uiState.update { state ->
                    state.copy(
                        items =
                            state.items?.map { item ->
                                failedIds[item.id]?.let { previousStatus -> item.copy(status = previousStatus) } ?: item
                            },
                    )
                }
                _events.send(NotificationsUiEvent.MarkReadFailed(failureMessage))
            }
        }
    }

    companion object {
        private const val TAG = "NotificationsInboxScreen"

        /** Built inside the feature, so `core/di/AppContainer.kt` gains no import of `feature/notifications`. */
        fun factory(): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { NotificationsViewModel() }
            }
    }
}

/**
 * Collects [NotificationsViewModel] and feeds the stateless [NotificationsInboxScreen].
 *
 * [load] is `GET /api/notifications`; [markRead] is `PUT /api/notifications/{id}/read`.
 * [openAction] gives what a tap on a row opens, or null when the notification names no chat.
 * [markScope] must outlive this screen when a tap leaves it, so the read call still finishes.
 */
@Composable
fun NotificationsRoute(
    viewModel: NotificationsViewModel,
    load: suspend () -> List<NotificationItem>,
    modifier: Modifier = Modifier,
    markRead: suspend (String) -> Boolean = { true },
    onBack: () -> Unit = {},
    zone: TimeZone = TimeZone.getDefault(),
    today: String = localToday(zone = zone),
    openAction: (NotificationItem) -> (() -> Unit)? = { null },
    markScope: CoroutineScope = rememberCoroutineScope(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val fallbackError = stringResource(R.string.space_notifications_error)
    val markReadFailed by rememberUpdatedState(stringResource(R.string.notifications_mark_read_failed))
    val currentLoad by rememberUpdatedState(load)
    val currentMarkRead by rememberUpdatedState(markRead)
    LaunchedEffect(viewModel, state.reloadToken) {
        viewModel.load { currentLoad() }
    }
    val snackbarScope = rememberCoroutineScope()
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is NotificationsUiEvent.MarkReadFailed -> {
                    val message = event.message ?: markReadFailed
                    // Each message replaces the one on screen, as the old screen did.
                    snackbarScope.launch {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        snackbarHostState.showSnackbar(message)
                    }
                }
            }
        }
    }
    NotificationsInboxScreen(
        items = state.items,
        error = state.error?.let { it.ifBlank { fallbackError } },
        filter = state.filter,
        snackbarHostState = snackbarHostState,
        onFilterChange = viewModel::setFilter,
        onRetry = viewModel::retry,
        onMarkAllRead = { viewModel.markAllRead(markScope) { currentMarkRead(it) } },
        onMarkRead = { id -> viewModel.markReadLocally(setOf(id), markScope) { currentMarkRead(it) } },
        modifier = modifier,
        onBack = onBack,
        zone = zone,
        today = today,
        openAction = openAction,
    )
}

/**
 * The notifications inbox as the existing tests call it: same parameters as before, now backed by a
 * [NotificationsViewModel] from [NotificationsViewModel.factory]. The nav entry uses [NotificationsRoute] directly.
 */
@Composable
fun NotificationsInboxScreen(
    load: suspend () -> List<NotificationItem>,
    modifier: Modifier = Modifier,
    markRead: suspend (String) -> Boolean = { true },
    onBack: () -> Unit = {},
    zone: TimeZone = TimeZone.getDefault(),
    today: String = localToday(zone = zone),
    openAction: (NotificationItem) -> (() -> Unit)? = { null },
    markScope: CoroutineScope = rememberCoroutineScope(),
) {
    val viewModel: NotificationsViewModel = viewModel(factory = NotificationsViewModel.factory())
    NotificationsRoute(
        viewModel = viewModel,
        load = load,
        modifier = modifier,
        markRead = markRead,
        onBack = onBack,
        zone = zone,
        today = today,
        openAction = openAction,
        markScope = markScope,
    )
}
