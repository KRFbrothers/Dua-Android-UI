package ai.duagenai.design.feature.agents.navigation

import ai.duagenai.design.core.data.ConversationsRepository
import ai.duagenai.design.core.data.ConversationsUiState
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

/** Registers the Agents list and the same list for choosing whom to start a new chat with. */
internal fun EntryProviderScope<NavKey>.agentsEntries(
    navigator: DuaNavigator,
    scope: CoroutineScope,
    openSignIn: () -> Unit,
    agentsViewModel: AgentsViewModel,
    conversationsRepository: ConversationsRepository,
    teamsPane: @Composable (query: String, contentPadding: PaddingValues) -> Unit,
    agentEngineRuntimes: Map<String, EngineRuntime> = emptyMap(),
) {
    // Agents opens an agent's newest chat; Choose an agent, from Chat history, always starts a new one.
    val agentsPage: @Composable (Boolean) -> Unit = { startNew ->
        val openAgent = { agentId: String, title: String ->
            navigator.openAgentChat(
                agentId = agentId,
                title = title,
                conversations =
                    (conversationsRepository.state.value as? ConversationsUiState.Loaded)?.conversations.orEmpty(),
                startNew = startNew,
            )
        }
        AgentsRoute(
            viewModel = agentsViewModel,
            agentEngineRuntimes = agentEngineRuntimes,
            onSignIn = openSignIn,
            onCreateAgent = { navigator.navigate(DuaNavKey.CreateAgent) },
            onOpenSearch = { navigator.navigate(DuaNavKey.Search, singleTop = true) },
            onBack = navigator::popBack,
            onOpenChat = openAgent,
            onOpenReadyMadeChat = { chatId, title ->
                scope.launch { conversationsRepository.refresh() }
                openAgent(chatId, title)
            },
            onManageAgent = { agentId, name ->
                navigator.navigate(DuaNavKey.AgentWorkspace(agentId, name, WorkspaceTabs.HUB))
            },
            onScheduleNavigate = { navigator.navigate(DuaNavKey.Schedule) },
            teamsPane = teamsPane,
        )
    }
    entry<DuaNavKey.Agents> { agentsPage(false) }
    entry<DuaNavKey.ChooseAgent> { agentsPage(true) }
}
