package ai.duagenai.design.feature.computers.ui

import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.feature.computers.data.ComputerItem
import ai.duagenai.design.feature.computers.data.ComputersRepository
import ai.duagenai.design.feature.computers.data.PairCode
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The owner's linked computers: list, Check again, Add (a one-time pair code) and Remove.
 * Talks only to [ComputersRepository]; it never reads files on a computer.
 */
class ComputersViewModel(
    private val repository: ComputersRepository,
    private val clock: () -> Long = System::currentTimeMillis,
) : ViewModel() {
    private val _uiState = MutableStateFlow<ComputersUiState>(ComputersUiState.Loading)
    val uiState: StateFlow<ComputersUiState> = _uiState.asStateFlow()

    /** The code to show in the Add dialog, or null when the dialog is closed. */
    private val _pairCode = MutableStateFlow<PairCode?>(null)
    val pairCode: StateFlow<PairCode?> = _pairCode.asStateFlow()

    private val _events = Channel<ComputersUiEvent>(Channel.BUFFERED)
    val events: Flow<ComputersUiEvent> = _events.receiveAsFlow()

    private var loadJob: Job? = null

    /** Signed out: drop any list and make no call. */
    fun showSignedOut() {
        loadJob?.cancel()
        _pairCode.value = null
        _uiState.value = ComputersUiState.SignedOut
    }

    /** Called by [ComputersRoute], by Retry and by Check again. */
    fun load() {
        loadJob?.cancel()
        if (_uiState.value !is ComputersUiState.Success) _uiState.value = ComputersUiState.Loading
        loadJob =
            viewModelScope.launch {
                _uiState.value =
                    try {
                        ComputersUiState.Success(repository.load(), checkedAtMillis = clock())
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        // A dropped request that fails later throws its own error here, not a cancellation.
                        ensureActive()
                        ComputersUiState.Error(safeMessage(e))
                    }
            }
    }

    /** Add a computer: asks the server for a one-time code and opens the dialog with it. */
    fun makePairCode() {
        if (!markBusy()) return
        viewModelScope.launch {
            try {
                _pairCode.value = repository.newPairCode()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.send(ComputersUiEvent.Failed(safeMessage(e)))
            } finally {
                clearBusy()
            }
        }
    }

    /** Closes the Add dialog and checks the list again, since the computer may have linked. */
    fun dismissPairCode() {
        if (_pairCode.value == null) return
        _pairCode.value = null
        load()
    }

    /** Unlinks [computer]. Its helper stops on its next heartbeat. */
    fun remove(computer: ComputerItem) {
        if (!markBusy()) return
        viewModelScope.launch {
            try {
                repository.remove(computer.id)
                _uiState.update { state ->
                    if (state is ComputersUiState.Success) {
                        state.copy(computers = state.computers.filterNot { it.id == computer.id })
                    } else {
                        state
                    }
                }
                _events.send(ComputersUiEvent.Removed(computer.name))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.send(ComputersUiEvent.Failed(safeMessage(e)))
            } finally {
                clearBusy()
            }
        }
    }

    /** True when the list is showing and nothing else is running; then marks it busy. */
    private fun markBusy(): Boolean {
        val state = _uiState.value
        if (state !is ComputersUiState.Success || state.busy) return false
        _uiState.value = state.copy(busy = true)
        return true
    }

    private fun clearBusy() {
        _uiState.update { if (it is ComputersUiState.Success) it.copy(busy = false) else it }
    }

    /** Only [ApiError] carries a sentence that is safe to show. */
    private fun safeMessage(e: Exception): String? = (e as? ApiError)?.userMessage?.takeIf { it.isNotBlank() }

    companion object {
        val REPOSITORY_KEY = object : CreationExtras.Key<ComputersRepository> {}

        fun create(extras: CreationExtras): ComputersViewModel =
            ComputersViewModel(
                repository = extras[REPOSITORY_KEY] ?: ComputersRepository(),
            )

        val Factory: ViewModelProvider.Factory =
            viewModelFactory {
                initializer { create(this) }
            }
    }
}
