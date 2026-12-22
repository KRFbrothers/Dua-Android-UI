package ai.duagenai.design.feature.nextactions.navigation

import ai.duagenai.design.R
import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.core.data.NEXT_ACTIONS_MEMORY_ID
import ai.duagenai.design.core.data.MemoryUiState
import ai.duagenai.design.feature.memory.ui.MemoryViewModel
import ai.duagenai.design.feature.nextactions.ui.NextActionsScreen
import ai.duagenai.design.feature.nextactions.ui.isServerFiltered
import ai.duagenai.design.feature.nextactions.ui.nextActionBodyWithDone
import ai.duagenai.design.feature.nextactions.ui.nextActionsFromMemoryBody
import ai.duagenai.design.feature.nextactions.ui.nextActionsLoad
import ai.duagenai.design.nav.DuaNavKey
import ai.duagenai.design.nav.DuaNavigator
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey

/** Registers the NextActions entry: the Next actions page Dua keeps in memory, read from [memoryViewModel]. */
internal fun EntryProviderScope<NavKey>.nextActionsEntries(
    navigator: DuaNavigator,
    memoryViewModel: MemoryViewModel,
) {
    entry<DuaNavKey.NextActions> {
        val changedMessage = stringResource(R.string.next_actions_changed)
        val addPrompt = stringResource(R.string.next_actions_add_prompt)
        val sessionToken by TokenStore.session.collectAsStateWithLifecycle()
        val memoryState by memoryViewModel.uiState.collectAsStateWithLifecycle()
        val signedIn = sessionToken != null
        val liveActions = remember(signedIn, memoryState.nextActionsPage) {
            if (!signedIn) {
                emptyList()
            } else {
                memoryState.nextActionsPage?.let { page ->
                    nextActionsFromMemoryBody(page.body.ifBlank { page.summary }, page.title)
                }.orEmpty()
            }
        }
        NextActionsScreen(
            actions = liveActions,
            onDoneChange = { action, done, finished ->
                memoryViewModel.editPageBody(
                    id = NEXT_ACTIONS_MEMORY_ID,
                    changedMessage = changedMessage,
                    edit = { page -> nextActionBodyWithDone(page.body.ifBlank { page.summary }, action, done) },
                    onFinished = finished,
                )
            },
            isSample = false,
            load = nextActionsLoad(
                memory = memoryState,
                signedIn = signedIn,
                signInText = stringResource(R.string.next_actions_sign_in),
                partialText = stringResource(R.string.next_actions_partial),
            ),
            onRetry = {
                when {
                    memoryState.loadState !is MemoryUiState.Loaded -> memoryViewModel.retry()
                    memoryState.isServerFiltered -> {
                        memoryViewModel.setQuery("")
                        memoryViewModel.setTopic(null)
                    }
                    else -> memoryViewModel.retryLoadMore()
                }
            },
            onSignIn = { navigator.navigate(DuaNavKey.Login) },
            onBack = navigator::popBack,
            onAdd = { navigator.openNewDuaChat(initialMessage = addPrompt) },
        )
    }
}
