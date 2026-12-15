package ai.duagenai.design.feature.nextactions.navigation

import ai.duagenai.design.R
import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.feature.memory.ui.MemoryViewModel
import ai.duagenai.design.feature.nextactions.ui.NextActionsScreen
import ai.duagenai.design.feature.nextactions.ui.nextActionsFromMemoryBody
import ai.duagenai.design.feature.nextactions.ui.sampleNextActions
import ai.duagenai.design.nav.DuaNavKey
import ai.duagenai.design.nav.DuaNavigator
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey

/**
 * Registers the NextActions entry (moved unchanged from `nav/AgentEntries.kt`).
 * [memoryViewModel] keeps the same default (`null`) it had on `agentEntries`.
 */
internal fun EntryProviderScope<NavKey>.nextActionsEntries(
    navigator: DuaNavigator,
    memoryViewModel: MemoryViewModel? = null,
) {
    entry<DuaNavKey.NextActions> {
        val addPrompt = stringResource(R.string.next_actions_add_prompt)
        val sessionToken by TokenStore.session.collectAsStateWithLifecycle()
        val memoryState = memoryViewModel?.uiState?.collectAsStateWithLifecycle()?.value
        val signedIn = sessionToken != null
        val liveActions = remember(signedIn, memoryState?.nextActionsPage) {
            if (!signedIn) {
                sampleNextActions
            } else {
                memoryState?.nextActionsPage?.let { page ->
                    nextActionsFromMemoryBody(page.body.ifBlank { page.summary }, page.title)
                }.orEmpty()
            }
        }
        NextActionsScreen(
            actions = liveActions,
            isSample = !signedIn,
            onBack = navigator::popBack,
            onAdd = { navigator.openNewDuaChat(initialMessage = addPrompt) },
        )
    }
}
