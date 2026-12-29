package ai.duagenai.design.feature.computers.ui

import ai.duagenai.design.R
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * Collects [ComputersViewModel] and renders the stateless [ComputersScreen].
 * Signed out, no call is made and the screen asks the owner to sign in.
 */
@Composable
fun ComputersRoute(
    viewModel: ComputersViewModel,
    signedIn: Boolean,
    onOpenDrawer: () -> Unit,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
    bottomBar: @Composable () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val pairCode by viewModel.pairCode.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val removedText by rememberUpdatedState(stringResource(R.string.computers_removed))
    val failedText by rememberUpdatedState(stringResource(R.string.computers_action_error))
    // Load from a LaunchedEffect (not init) so Compose tests control timing, like the tab Routes.
    LaunchedEffect(viewModel, signedIn) {
        if (signedIn) viewModel.load() else viewModel.showSignedOut()
    }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            val text =
                when (event) {
                    is ComputersUiEvent.Removed -> removedText
                    is ComputersUiEvent.Failed -> event.message ?: failedText
                }
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(text)
        }
    }
    ComputersScreen(
        uiState = uiState,
        pairCode = pairCode,
        onOpenDrawer = onOpenDrawer,
        onRetry = viewModel::load,
        onCheckAgain = viewModel::load,
        onAdd = viewModel::makePairCode,
        onDismissPairCode = viewModel::dismissPairCode,
        onRemove = viewModel::remove,
        onSignIn = onSignIn,
        modifier = modifier,
        snackbar = snackbar,
        bottomBar = bottomBar,
    )
}
