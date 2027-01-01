package ai.duagenai.design.feature.tasks.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.data.DuaTaskRunner
import ai.duagenai.design.core.data.TaskAttention
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.model.DuaTaskState
import ai.duagenai.design.core.network.safeUserMessage
import ai.duagenai.design.core.ui.UiText
import android.util.Log
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Everything the All tasks route shows, produced only by [TasksViewModel]. */
data class TasksUiState(
    /** The owner's saved tasks as last loaded (without the signed-out local tasks). */
    val remote: TasksLoad = TasksLoad.Loading,
    /** Tasks added while signed out (or in previews): kept in memory for this visit only. */
    val localTasks: List<DuaTask> = emptyList(),
    val adding: Boolean = false,
    /** Error from the last failed task creation, shown inside the New task sheet until cleared. */
    val addError: UiText? = null,
    /** Bumped each time a task is created so the screen clears its draft and closes the sheet only on success. */
    val addSuccessToken: Int = 0,
    /** A pull to refresh is running; the list stays on screen meanwhile. */
    val refreshing: Boolean = false,
    val busyTaskIds: Set<String> = emptySet(),
    /** Bumped by [TasksViewModel.retry]; the route reloads when it changes. */
    val reloadToken: Int = 0,
) {
    /** What the list shows: the local tasks first, then the saved ones. */
    val shown: TasksLoad
        get() =
            when (val current = remote) {
                is TasksLoad.Loaded -> TasksLoad.Loaded(localTasks + current.tasks)
                else -> current
            }
}

/** One-time messages for the Tasks snackbar. */
sealed interface TasksUiEvent {
    data object Created : TasksUiEvent

    /** [message] is the server's safe sentence, or null to show the generic "Could not update task". */
    data class ActionFailed(
        val message: String?,
    ) : TasksUiEvent

    /** A pull to refresh failed; [message] as in [ActionFailed]. */
    data class RefreshFailed(
        val message: String?,
    ) : TasksUiEvent
}

/**
 * Owns the All tasks state: loading, retry, refresh, signed out, quick-add, row and detail actions, the steps of
 * a running task as they finish, and the dock's [TaskAttention] dot. The route passes the data calls in,
 * so this class never builds a data source itself.
 */
class TasksViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(TasksUiState())
    val uiState: StateFlow<TasksUiState> = _uiState.asStateFlow()

    private val _events = Channel<TasksUiEvent>(Channel.BUFFERED)
    val events: Flow<TasksUiEvent> = _events.receiveAsFlow()

    private var prepared = false
    private var trackAttention = false
    private var loadJob: Job? = null

    /** Sets the first frame before anything is collected, so signed out never flashes the spinner. */
    fun prepareInitial(
        signedOut: Boolean,
        remoteEnabled: Boolean,
    ) {
        if (prepared) return
        prepared = true
        _uiState.update {
            it.copy(
                remote =
                    when {
                        signedOut -> TasksLoad.SignedOut
                        !remoteEnabled -> TasksLoad.Loaded(emptyList())
                        else -> TasksLoad.Loading
                    },
            )
        }
    }

    /**
     * Called by the route when the session, the presence of [load], or [TasksUiState.reloadToken] changes.
     * Signed out: show the sign-in prompt. With [load]: show the spinner, then the list or the failure.
     * Without [load] (previews): leave the list as it is.
     */
    fun sync(
        signedOut: Boolean,
        load: (suspend () -> List<DuaTask>)?,
    ) {
        prepared = true
        loadJob?.cancel()
        trackAttention = !signedOut && load != null
        if (signedOut) {
            _uiState.update { it.copy(remote = TasksLoad.SignedOut) }
            return
        }
        if (load == null) return
        _uiState.update { it.copy(remote = TasksLoad.Loading) }
        loadJob =
            viewModelScope.launch {
                val result =
                    try {
                        TasksLoad.Loaded(load())
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.d(TAG, "Failed to load tasks", e)
                        TasksLoad.Failed(e.safeUserMessage(""))
                    }
                _uiState.update { it.copy(remote = result) }
                if (result is TasksLoad.Loaded) publishAttention(result.tasks)
            }
    }

    /** Try again after a failed load. */
    fun retry() {
        _uiState.update { it.copy(reloadToken = it.reloadToken + 1) }
    }

    /** Pull to refresh: reads the tasks again and keeps the list on screen while it does. */
    fun refresh(load: suspend () -> List<DuaTask>) {
        if (_uiState.value.refreshing || _uiState.value.remote !is TasksLoad.Loaded) return
        loadJob =
            viewModelScope.launch {
                _uiState.update { it.copy(refreshing = true) }
                try {
                    val tasks = load()
                    _uiState.update { it.copy(remote = TasksLoad.Loaded(tasks)) }
                    publishAttention(tasks)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.d(TAG, "Failed to refresh tasks", e)
                    _events.send(TasksUiEvent.RefreshFailed(safeMessage(e)))
                } finally {
                    _uiState.update { it.copy(refreshing = false) }
                }
            }
    }

    /** A running task finished a step, or ended: show it in the list. */
    fun onTaskUpdate(task: DuaTask) {
        _uiState.update { state ->
            val current = state.remote as? TasksLoad.Loaded ?: return@update state
            state.copy(remote = TasksLoad.Loaded(current.tasks.map { if (it.id == task.id) task else it }))
        }
    }

    /** Clears the inline creation error when the New task sheet opens or closes. */
    fun clearAddError() {
        if (_uiState.value.addError != null) {
            _uiState.update { it.copy(addError = null) }
        }
    }

    /** Quick-add. With [create] the task is saved and queued; without it the task stays in memory only. */
    fun add(
        prompt: String,
        create: (suspend (String) -> DuaTask)?,
    ) {
        if (_uiState.value.adding) return
        if (create == null) {
            _uiState.update { state ->
                val local =
                    DuaTask(
                        id = "local-${state.localTasks.size}-${System.nanoTime()}",
                        title = prompt,
                        state = DuaTaskState.Queued,
                        createdAtMs = System.currentTimeMillis(),
                    )
                state.copy(
                    localTasks = listOf(local) + state.localTasks,
                    addError = null,
                    addSuccessToken = state.addSuccessToken + 1,
                )
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(adding = true, addError = null) }
            try {
                val task = create(prompt)
                val current = _uiState.value.remote as? TasksLoad.Loaded
                if (current == null) {
                    // The list never loaded. Read it again, or the new task would look like the only one.
                    _uiState.update { it.copy(addError = null, addSuccessToken = it.addSuccessToken + 1) }
                    retry()
                } else {
                    val tasks = listOf(task) + current.tasks.filterNot { it.id == task.id }
                    _uiState.update {
                        it.copy(
                            remote = TasksLoad.Loaded(tasks),
                            addError = null,
                            addSuccessToken = it.addSuccessToken + 1,
                        )
                    }
                    publishAttention(tasks)
                }
                _events.send(TasksUiEvent.Created)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.d(TAG, "Failed to create task", e)
                val safe = safeMessage(e)
                _uiState.update {
                    it.copy(
                        addError =
                            safe?.let(UiText::DynamicString) ?: UiText.StringResource(R.string.tasks_create_failed),
                    )
                }
                _events.send(TasksUiEvent.ActionFailed(safe))
            } finally {
                _uiState.update { it.copy(adding = false) }
            }
        }
    }

    /** Start, Cancel or Retry on one task; the row shows it busy until the call returns. */
    fun runAction(
        task: DuaTask,
        action: DuaTaskAction,
        handler: suspend (DuaTask, DuaTaskAction) -> DuaTask,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(busyTaskIds = it.busyTaskIds + task.id) }
            try {
                val updated = handler(task, action)
                onTaskUpdate(updated)
                (_uiState.value.remote as? TasksLoad.Loaded)?.let { publishAttention(it.tasks) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.d(TAG, "Task action failed", e)
                _events.send(TasksUiEvent.ActionFailed(safeMessage(e)))
            } finally {
                _uiState.update { it.copy(busyTaskIds = it.busyTaskIds - task.id) }
            }
        }
    }

    /** Every load and action keeps the dock's hub dot in step (signed in only). */
    private fun publishAttention(tasks: List<DuaTask>) {
        if (trackAttention) TaskAttention.update(tasks)
    }

    private fun safeMessage(e: Exception): String? = e.safeUserMessage("").takeIf { it.isNotBlank() }

    companion object {
        private const val TAG = "DuaTasksScreen"

        /** Built inside the feature, so `core/di/AppContainer.kt` gains no import of `feature/tasks`. */
        fun factory(): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { TasksViewModel() }
            }
    }
}

/**
 * Collects [TasksViewModel] and feeds the stateless [DuaTasksScreen].
 * With [load] (the nav host passes `GET /api/tasks`) the list shows the owner's saved
 * Dua AI tasks, with a spinner while loading and Try again on a failure. Without [load] (previews) the
 * list starts empty. Signed-in quick-add calls [onCreateTask], which creates the task and leaves it
 * waiting. The owner starts it from the row. Signed out, quick-add stays in memory for this visit only.
 */
@Composable
fun TasksRoute(
    viewModel: TasksViewModel,
    modifier: Modifier = Modifier,
    load: (suspend () -> List<DuaTask>)? = null,
    onCreateTask: (suspend (String) -> DuaTask)? = null,
    onAction: (suspend (DuaTask, DuaTaskAction) -> DuaTask)? = null,
    /** Tasks that changed while their steps run ([DuaTaskRunner.updates]). */
    taskUpdates: Flow<DuaTask> = emptyFlow(),
    onOpenStudio: ((DuaTask) -> Unit)? = null,
    bottomBar: (@Composable () -> Unit)? = null,
    onBack: () -> Unit = {},
    onSignIn: () -> Unit = {},
    signedOut: Boolean = false,
    openTaskRequest: String? = null,
    onOpenTaskRequestHandled: () -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val fallbackError = stringResource(R.string.tasks_load_error)
    val actionFailed by rememberUpdatedState(stringResource(R.string.tasks_action_failed))
    val addedMsg by rememberUpdatedState(stringResource(R.string.tasks_added))
    val refreshFailed by rememberUpdatedState(fallbackError)
    val currentLoad by rememberUpdatedState(load)
    val remoteEnabled = load != null
    LaunchedEffect(viewModel, signedOut, remoteEnabled, state.reloadToken) {
        viewModel.sync(signedOut, if (remoteEnabled) ({ currentLoad?.invoke() ?: emptyList() }) else null)
    }
    LaunchedEffect(viewModel, taskUpdates) { taskUpdates.collect(viewModel::onTaskUpdate) }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                TasksUiEvent.Created -> snackbar.showSnackbar(addedMsg)
                is TasksUiEvent.ActionFailed -> snackbar.showSnackbar(event.message ?: actionFailed)
                is TasksUiEvent.RefreshFailed -> snackbar.showSnackbar(event.message ?: refreshFailed)
            }
        }
    }
    val shown =
        when (val current = state.shown) {
            is TasksLoad.Failed -> if (current.message.isBlank()) TasksLoad.Failed(fallbackError) else current
            else -> current
        }
    DuaTasksScreen(
        load = shown,
        onRetry = viewModel::retry,
        refreshing = state.refreshing,
        onRefresh = { currentLoad?.let(viewModel::refresh) },
        onBack = onBack,
        onSignIn = onSignIn,
        openTaskRequest = openTaskRequest,
        onOpenTaskRequestHandled = onOpenTaskRequestHandled,
        adding = state.adding,
        addError = state.addError?.asString(),
        addSuccessToken = state.addSuccessToken,
        onClearAddError = viewModel::clearAddError,
        snackbar = snackbar,
        busyTaskIds = state.busyTaskIds,
        onOpenStudio = onOpenStudio,
        bottomBar = bottomBar,
        onTaskAction =
            onAction?.let { handler ->
                { task, action -> viewModel.runAction(task, action, handler) }
            },
        onAdd = { prompt -> viewModel.add(prompt, onCreateTask) },
        modifier = modifier,
    )
}

/**
 * The Tasks screen as the tests call it, backed by a
 * [TasksViewModel] from [TasksViewModel.factory]. The nav entry uses [TasksRoute] directly.
 */
@Composable
fun DuaTasksRoute(
    modifier: Modifier = Modifier,
    load: (suspend () -> List<DuaTask>)? = null,
    onCreateTask: (suspend (String) -> DuaTask)? = null,
    onAction: (suspend (DuaTask, DuaTaskAction) -> DuaTask)? = null,
    /** Tasks that changed while their steps run ([DuaTaskRunner.updates]). */
    taskUpdates: Flow<DuaTask> = emptyFlow(),
    onOpenStudio: ((DuaTask) -> Unit)? = null,
    bottomBar: (@Composable () -> Unit)? = null,
    onBack: () -> Unit = {},
    onSignIn: () -> Unit = {},
    signedOut: Boolean = false,
    openTaskRequest: String? = null,
    onOpenTaskRequestHandled: () -> Unit = {},
) {
    val viewModel: TasksViewModel = viewModel(factory = TasksViewModel.factory())
    remember(viewModel) {
        viewModel.prepareInitial(signedOut, load != null)
        viewModel
    }
    TasksRoute(
        viewModel = viewModel,
        modifier = modifier,
        load = load,
        onCreateTask = onCreateTask,
        onAction = onAction,
        taskUpdates = taskUpdates,
        onOpenStudio = onOpenStudio,
        bottomBar = bottomBar,
        onBack = onBack,
        onSignIn = onSignIn,
        signedOut = signedOut,
        openTaskRequest = openTaskRequest,
        onOpenTaskRequestHandled = onOpenTaskRequestHandled,
    )
}
