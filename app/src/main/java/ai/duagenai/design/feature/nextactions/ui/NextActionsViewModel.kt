package ai.duagenai.design.feature.nextactions.ui

import ai.duagenai.design.core.model.NextAction
import ai.duagenai.design.core.ui.ListLoad
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** What Retry does on Next Actions, picked from the memory state the list is read from. */
enum class NextActionsRetry {
    /** The memories themselves did not load: load them again. */
    ReloadMemories,

    /** A memory search or topic hides the page: clear both. */
    ClearMemoryFilter,

    /** More memory pages are left, or loading one failed: load the next page. */
    LoadMoreMemories,
}

/** Everything the Next Actions route owns, produced only by [NextActionsViewModel]. */
data class NextActionsUiState(
    /** The actions on the `mem_next_actions` page; empty while signed out. */
    val actions: List<NextAction> = emptyList(),
    /** Loading, loaded, or failed (with Sign in when signed out), from `nextActionsLoad`. */
    val load: ListLoad = ListLoad.Loaded,
    /** What Retry does right now. */
    val retry: NextActionsRetry = NextActionsRetry.ReloadMemories,
)

/**
 * Owns the Next Actions state: the actions read from the memory page, where the list stands
 * (loading, failed, signed out) and what Retry does. The page itself lives in the Memory
 * ViewModel, so the route passes in what it reads from there and the memory calls Retry runs;
 * this class never holds that ViewModel. The filter chip stays in [NextActionsScreen], which keeps
 * it across a rotation or process death with `rememberSaveable`, and so do the ticks still being
 * saved and the snackbar for a failed save.
 */
class NextActionsViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(NextActionsUiState())
    val uiState: StateFlow<NextActionsUiState> = _uiState.asStateFlow()

    /**
     * The route's latest reading of the memory page. [memoryLoaded] is false while the memories are
     * loading or failed; [serverFiltered] is true when a memory search or topic narrows them.
     */
    fun show(
        actions: List<NextAction>,
        load: ListLoad,
        memoryLoaded: Boolean,
        serverFiltered: Boolean,
    ) {
        val retry =
            when {
                !memoryLoaded -> NextActionsRetry.ReloadMemories
                serverFiltered -> NextActionsRetry.ClearMemoryFilter
                else -> NextActionsRetry.LoadMoreMemories
            }
        val next = NextActionsUiState(actions = actions, load = load, retry = retry)
        if (_uiState.value != next) _uiState.value = next
    }

    /** Retry, as the old entry did it: reload the memories, clear the memory filter, or load more. */
    fun retry(
        reloadMemories: () -> Unit,
        clearMemoryFilter: () -> Unit,
        loadMoreMemories: () -> Unit,
    ) {
        when (_uiState.value.retry) {
            NextActionsRetry.ReloadMemories -> reloadMemories()
            NextActionsRetry.ClearMemoryFilter -> clearMemoryFilter()
            NextActionsRetry.LoadMoreMemories -> loadMoreMemories()
        }
    }

    companion object {
        /** Built inside the feature, so `core/di/AppContainer.kt` gains no import of `feature/nextactions`. */
        fun factory(): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { NextActionsViewModel() }
            }
    }
}

/**
 * Collects [NextActionsViewModel] and feeds the stateless [NextActionsScreen]. The caller reads the
 * memory page and passes the [actions] and [load] it gives, plus what Retry may call.
 */
@Composable
fun NextActionsRoute(
    viewModel: NextActionsViewModel,
    actions: List<NextAction>,
    load: ListLoad,
    memoryLoaded: Boolean,
    serverFiltered: Boolean,
    onReloadMemories: () -> Unit,
    onClearMemoryFilter: () -> Unit,
    onLoadMoreMemories: () -> Unit,
    modifier: Modifier = Modifier,
    isSample: Boolean = false,
    onSignIn: () -> Unit = {},
    onBack: () -> Unit = {},
    onAdd: () -> Unit = {},
    onDoneChange: (NextAction, Boolean, (String?) -> Unit) -> Unit = { _, _, _ -> },
) {
    SideEffect { viewModel.show(actions, load, memoryLoaded, serverFiltered) }
    // Collected so the route follows the ViewModel; the screen shows this frame's own reading.
    viewModel.uiState.collectAsStateWithLifecycle()
    NextActionsScreen(
        actions = actions,
        modifier = modifier,
        isSample = isSample,
        load = load,
        onRetry = { viewModel.retry(onReloadMemories, onClearMemoryFilter, onLoadMoreMemories) },
        onSignIn = onSignIn,
        onBack = onBack,
        onAdd = onAdd,
        onDoneChange = onDoneChange,
    )
}
