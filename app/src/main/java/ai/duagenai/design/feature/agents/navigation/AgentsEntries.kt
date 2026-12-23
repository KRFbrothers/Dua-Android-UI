package ai.duagenai.design.feature.agents.navigation

import ai.duagenai.design.core.data.AgentsRepository
import ai.duagenai.design.core.data.ConversationsRepository
import ai.duagenai.design.feature.agentcatalog.ui.AgentTeamsPane
import ai.duagenai.design.feature.agents.ui.AgentsRoute
import ai.duagenai.design.feature.agents.ui.AgentsViewModel
import ai.duagenai.design.nav.DuaNavKey
import ai.duagenai.design.nav.WorkspaceTabs
import ai.duagenai.design.nav.DuaNavigator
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
    agentsRepository: AgentsRepository,
    conversationsRepository: ConversationsRepository,
) {
    entry<DuaNavKey.Agents> {
        AgentsRoute(
            viewModel = agentsViewModel,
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
            teamsPane = { query, padding ->
                AgentTeamsPane(
                    repository = agentsRepository,
                    query = query,
                    contentPadding = padding,
                    onOpenChat = { chatId, title ->
                        scope.launch { conversationsRepository.refresh() }
                        navigator.openChat(chatId, title)
                    },
                )
            },
        )
    }
}
