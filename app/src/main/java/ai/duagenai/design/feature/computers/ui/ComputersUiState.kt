package ai.duagenai.design.feature.computers.ui

import ai.duagenai.design.feature.computers.data.ComputerItem
import androidx.compose.runtime.Immutable

/** Everything the Computers screen can be. Produced only by [ComputersViewModel]. */
@Immutable
sealed interface ComputersUiState {
    /** No session: nothing is loaded and the screen asks the owner to sign in. */
    data object SignedOut : ComputersUiState

    data object Loading : ComputersUiState

    /**
     * [checkedAtMillis] is the phone's clock when the list arrived. [busy] is true while
     * a pair code is being made or a computer removed, so the buttons do not fire twice.
     */
    data class Success(
        val computers: List<ComputerItem>,
        val checkedAtMillis: Long,
        val busy: Boolean = false,
    ) : ComputersUiState

    /** [message] is the server's safe message, or null; the screen falls back to a string resource. */
    data class Error(
        val message: String?,
    ) : ComputersUiState
}

/** One-time messages the screen shows in its snackbar. */
sealed interface ComputersUiEvent {
    data class Removed(
        val name: String,
    ) : ComputersUiEvent

    /** [message] is the server's safe message, or null for the screen's own sentence. */
    data class Failed(
        val message: String?,
    ) : ComputersUiEvent
}
