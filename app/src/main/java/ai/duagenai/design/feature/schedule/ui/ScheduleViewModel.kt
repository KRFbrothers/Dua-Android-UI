package ai.duagenai.design.feature.schedule.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.model.AgentTriggerItem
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Everything the Schedule route owns, produced only by [ScheduleViewModel]. */
data class ScheduleUiState(
    /** The schedules loaded by [ScheduleViewModel.load] (only used when the route has its own [load]). */
    val load: ScheduleLoad = ScheduleLoad.Demo,
    /** Bumped by [ScheduleViewModel.retry]; the route reloads when it changes. */
    val reloadToken: Int = 0,
) {
    /**
     * What the list shows. With the shared list (the one Home and Automations read) it shows that list,
     * its error, or the spinner. Otherwise it shows the route's own [load].
     */
    fun shown(
        sharedTriggers: List<AgentTriggerItem>?,
        sharedLoading: Boolean,
        sharedError: String?,
    ): ScheduleLoad {
        val sharedMode = sharedTriggers != null || sharedLoading || !sharedError.isNullOrBlank()
        return when {
            !sharedMode -> load
            sharedTriggers != null -> ScheduleLoad.Loaded(sharedTriggers)
            !sharedError.isNullOrBlank() -> ScheduleLoad.Failed(sharedError)
            else -> ScheduleLoad.Loading
        }
    }
}

/** One-time messages for the Schedule snackbar. */
sealed interface ScheduleUiEvent {
    /** Signed out: New schedule only explains that saving needs a sign-in. */
    data object DemoNotice : ScheduleUiEvent

    /** [message] is the server's safe sentence, or null to show the generic "Could not change this schedule". */
    data class ToggleFailed(
        val message: String?,
    ) : ScheduleUiEvent
}

/**
 * Owns the Schedule state: the route's own load, retry, and the optimistic on/off switch that
 * goes back when the server says no. The route passes the data calls in, so this class never
 * builds a data source itself. The shared list stays with the caller's ViewModel.
 */
class ScheduleViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(ScheduleUiState())
    val uiState: StateFlow<ScheduleUiState> = _uiState.asStateFlow()

    private val _events = Channel<ScheduleUiEvent>(Channel.BUFFERED)
    val events: Flow<ScheduleUiEvent> = _events.receiveAsFlow()

    private var prepared = false
    private var loadJob: Job? = null

    /** Sets the first frame before anything is collected: with its own [load] the route starts on the spinner. */
    fun prepareInitial(loadEnabled: Boolean) {
        if (prepared) return
        prepared = true
        if (loadEnabled) _uiState.update { it.copy(load = ScheduleLoad.Loading) }
    }

    /**
     * Called by the route when the presence of its own load, the shared mode, or
     * [ScheduleUiState.reloadToken] changes. Loads only when the route has its own [load] and
     * is not showing the shared list.
     */
    fun load(
        loadEnabled: Boolean,
        sharedMode: Boolean,
        load: suspend () -> List<AgentTriggerItem>,
    ) {
        prepared = true
        loadJob?.cancel()
        if (!loadEnabled || sharedMode) return
        _uiState.update { it.copy(load = ScheduleLoad.Loading) }
        loadJob =
            viewModelScope.launch {
                val result =
                    try {
                        ScheduleLoad.Loaded(load())
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.d(TAG, "Failed to load schedules", e)
                        ScheduleLoad.Failed(e.safeUserMessage(""))
                    }
                _uiState.update { it.copy(load = result) }
            }
    }

    /** Try again after a failed load of the route's own list. */
    fun retry() {
        _uiState.update { it.copy(reloadToken = it.reloadToken + 1) }
    }

    /** New schedule while signed out: show the sign-in notice. */
    fun showDemoNotice() {
        _events.trySend(ScheduleUiEvent.DemoNotice)
    }

    /**
     * A switch on the route's own list: show the new value at once, then save it through [setEnabled].
     * If the server says no, put the row back and tell the user.
     */
    fun setEnabled(
        trigger: AgentTriggerItem,
        on: Boolean,
        setEnabled: suspend (AgentTriggerItem, Boolean) -> AgentTriggerItem,
    ) {
        replace(trigger.copy(enabled = on))
        viewModelScope.launch {
            try {
                replace(setEnabled(trigger, on))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.d(TAG, "Failed to update schedule", e)
                replace(trigger)
                _events.send(ScheduleUiEvent.ToggleFailed(e.safeUserMessage("").takeIf { it.isNotBlank() }))
            }
        }
    }

    private fun replace(trigger: AgentTriggerItem) {
        _uiState.update { state ->
            val current = state.load as? ScheduleLoad.Loaded ?: return@update state
            state.copy(load = ScheduleLoad.Loaded(current.triggers.map { if (it.id == trigger.id) trigger else it }))
        }
    }

    companion object {
        private const val TAG = "DuaScheduleScreen"

        /** Built inside the feature, so `core/di/AppContainer.kt` gains no import of `feature/schedule`. */
        fun factory(): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { ScheduleViewModel() }
            }
    }
}

/**
 * Collects [ScheduleViewModel] and feeds the stateless [DuaScheduleScreen].
 *
 * Signed out ([load] null and no shared list): no saved rows. New schedule shows the notice instead of saving.
 *
 * Signed in with [load]: a switch calls [setEnabled] and puts the row back if the server says no.
 * Signed in with [sharedTriggers]: the same list Home and Automations read, so a change shows everywhere.
 * Create, edit, delete and Run now run when [onSave] is set.
 */
@Composable
fun ScheduleRoute(
    viewModel: ScheduleViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    load: (suspend () -> List<AgentTriggerItem>)? = null,
    setEnabled: (suspend (AgentTriggerItem, Boolean) -> AgentTriggerItem)? = null,
    onNewSchedule: (() -> Unit)? = null,
    sharedTriggers: List<AgentTriggerItem>? = null,
    sharedLoading: Boolean = false,
    sharedError: String? = null,
    onSetEnabled: ((AgentTriggerItem, Boolean) -> Unit)? = null,
    onSave: ((AgentTriggerItem?, String, String, Boolean) -> Unit)? = null,
    onRun: ((AgentTriggerItem) -> Unit)? = null,
    onDelete: ((AgentTriggerItem) -> Unit)? = null,
    busy: Boolean = false,
    saveError: String? = null,
    saveSuccessToken: Int = 0,
    onClearSaveError: () -> Unit = {},
    draftPrompt: String? = null,
    onDraftConsumed: () -> Unit = {},
    onRetryShared: () -> Unit = {},
    banner: String? = null,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val notice by rememberUpdatedState(stringResource(R.string.schedule_demo_notice))
    val loadError = stringResource(R.string.schedule_load_error)
    val toggleError by rememberUpdatedState(stringResource(R.string.schedule_toggle_error))
    val currentLoad by rememberUpdatedState(load)
    val loadEnabled = load != null
    val sharedMode = sharedTriggers != null || sharedLoading || !sharedError.isNullOrBlank()
    LaunchedEffect(viewModel, loadEnabled, sharedMode, state.reloadToken) {
        viewModel.load(loadEnabled, sharedMode) { currentLoad?.invoke() ?: emptyList() }
    }
    val scope = rememberCoroutineScope()
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            val message =
                when (event) {
                    ScheduleUiEvent.DemoNotice -> notice
                    is ScheduleUiEvent.ToggleFailed -> event.message ?: toggleError
                }
            // Each message replaces the one on screen, as the old route did.
            scope.launch {
                snackbar.currentSnackbarData?.dismiss()
                snackbar.showSnackbar(message)
            }
        }
    }
    val shown =
        when (val current = state.shown(sharedTriggers, sharedLoading, sharedError)) {
            is ScheduleLoad.Failed -> {
                if (!sharedMode && current.message.isBlank()) ScheduleLoad.Failed(loadError) else current
            }

            else -> {
                current
            }
        }
    DuaScheduleScreen(
        onBack = onBack,
        onNewSchedule = { onNewSchedule?.invoke() ?: viewModel.showDemoNotice() },
        modifier = modifier,
        snackbar = snackbar,
        load = shown,
        onToggleTrigger = { trigger, on ->
            if (sharedMode) {
                onSetEnabled?.invoke(trigger, on)
            } else {
                setEnabled?.let { save -> viewModel.setEnabled(trigger, on, save) }
            }
        },
        onRetry = { if (sharedMode) onRetryShared() else viewModel.retry() },
        onSave = onSave,
        onRun = onRun,
        onDelete = onDelete,
        busy = busy,
        saveError = saveError,
        saveSuccessToken = saveSuccessToken,
        onClearSaveError = onClearSaveError,
        draftPrompt = draftPrompt,
        onDraftConsumed = onDraftConsumed,
        message = banner,
    )
}

/**
 * The Schedule screen as the existing tests call it: same parameters as before, now backed by a
 * [ScheduleViewModel] from [ScheduleViewModel.factory]. The nav entry uses [ScheduleRoute] directly.
 */
@Composable
fun DuaScheduleRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    load: (suspend () -> List<AgentTriggerItem>)? = null,
    setEnabled: (suspend (AgentTriggerItem, Boolean) -> AgentTriggerItem)? = null,
    onNewSchedule: (() -> Unit)? = null,
    sharedTriggers: List<AgentTriggerItem>? = null,
    sharedLoading: Boolean = false,
    sharedError: String? = null,
    onSetEnabled: ((AgentTriggerItem, Boolean) -> Unit)? = null,
    onSave: ((AgentTriggerItem?, String, String, Boolean) -> Unit)? = null,
    onRun: ((AgentTriggerItem) -> Unit)? = null,
    onDelete: ((AgentTriggerItem) -> Unit)? = null,
    busy: Boolean = false,
    saveError: String? = null,
    saveSuccessToken: Int = 0,
    onClearSaveError: () -> Unit = {},
    draftPrompt: String? = null,
    onDraftConsumed: () -> Unit = {},
    onRetryShared: () -> Unit = {},
    banner: String? = null,
) {
    val viewModel: ScheduleViewModel = viewModel(factory = ScheduleViewModel.factory())
    remember(viewModel) {
        viewModel.prepareInitial(loadEnabled = load != null)
        viewModel
    }
    ScheduleRoute(
        viewModel = viewModel,
        onBack = onBack,
        modifier = modifier,
        load = load,
        setEnabled = setEnabled,
        onNewSchedule = onNewSchedule,
        sharedTriggers = sharedTriggers,
        sharedLoading = sharedLoading,
        sharedError = sharedError,
        onSetEnabled = onSetEnabled,
        onSave = onSave,
        onRun = onRun,
        onDelete = onDelete,
        busy = busy,
        saveError = saveError,
        saveSuccessToken = saveSuccessToken,
        onClearSaveError = onClearSaveError,
        draftPrompt = draftPrompt,
        onDraftConsumed = onDraftConsumed,
        onRetryShared = onRetryShared,
        banner = banner,
    )
}
