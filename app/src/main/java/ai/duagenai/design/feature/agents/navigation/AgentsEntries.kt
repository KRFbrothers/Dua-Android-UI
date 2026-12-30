package ai.duagenai.design.feature.agents.navigation

import ai.duagenai.design.core.data.ConversationsRepository
import ai.duagenai.design.core.model.EngineRuntime
import ai.duagenai.design.feature.agents.ui.AgentsRoute
import ai.duagenai.design.feature.agents.ui.AgentsViewModel
import ai.duagenai.design.nav.DuaNavKey
import ai.duagenai.design.nav.DuaNavigator
import ai.duagenai.design.nav.WorkspaceTabs
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Registers the agents entries (moved unchanged from MainTabEntries.kt). */
internal fun EntryProviderScope<NavKey>.agentsEntries(
    navigator: DuaNavigator,
    scope: CoroutineScope,
    openSignIn: () -> Unit,
    agentsViewModel: AgentsViewModel,
    conversationsRepository: ConversationsRepository,
    teamsPane: @Composable (query: String, contentPadding: PaddingValues) -> Unit,
    agentEngineRuntimes: Map<String, EngineRuntime> = emptyMap(),
) {
    entry<DuaNavKey.Agents> {
        AgentsRoute(
            viewModel = agentsViewModel,
            agentEngineRuntimes = agentEngineRuntimes,
            onSignIn = openSignIn,
            onCreateAgent = { navigator.navigate(DuaNavKey.CreateAgent) },
            onOpenSearch = { navigator.navigate(DuaNavKey.Search, singleTop = true) },
            onBack = navigator::popBack,
            onOpenChat = { chatId, title -> navigator.openChat(chatId, title) },
            onOpenReadyMadeChat = { chatId, title ->
                scope.launch { conversationsRepository.refresh() }
                navigator.openChat(chatId, title)
            },
            onManageAgent = { agentId, name ->
                navigator.navigate(DuaNavKey.AgentWorkspace(agentId, name, WorkspaceTabs.HUB))
            },
            onScheduleNavigate = { navigator.navigate(DuaNavKey.Schedule) },
            teamsPane = teamsPane,
        )
    }
}
