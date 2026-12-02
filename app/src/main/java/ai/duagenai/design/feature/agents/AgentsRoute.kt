package ai.duagenai.design.feature.agents

import ai.duagenai.design.screens.AgentAutomationsUi
import ai.duagenai.design.screens.AgentsScreen
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * Agents destination: collects [AgentsViewModel.uiState] and renders
 * [AgentsScreen]. IME/keyboard inset math stays inside the screen (#167).
 */
@Composable
fun AgentsRoute(
    viewModel: AgentsViewModel,
    modifier: Modifier = Modifier,
    onCreateAgent: () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    onOpenChat: (chatId: String, title: String) -> Unit = { _, _ -> },
    onSignIn: () -> Unit = {},
    /** Non-null shows the row that opens the agent catalog. */
    onBrowseCatalog: (() -> Unit)? = null,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    AgentsScreen(
        modifier = modifier,
        agents = uiState.agents,
        agentsState = uiState.loadState,
        onRetry = viewModel::retry,
        onSignIn = onSignIn,
        isRefreshing = uiState.isRefreshing,
        onRefresh = viewModel::refresh,
        onCreateAgent = onCreateAgent,
        bottomBar = bottomBar,
        onOpenChat = onOpenChat,
        selectedTab = uiState.selectedTab,
        onSelectTab = viewModel::selectTab,
        query = uiState.searchQuery,
        onQueryChange = viewModel::setQuery,
        sort = uiState.sort,
        onSortChange = viewModel::setSort,
        visibleAgents = uiState.visibleAgents,
        onBrowseCatalog = onBrowseCatalog,
        automations = uiState.automationsAgentId?.let { id ->
            uiState.agents.firstOrNull { it.id == id }?.let { agent ->
                AgentAutomationsUi(
                    agent = agent,
                    triggers = uiState.triggers,
                    loading = uiState.triggersLoading,
                    busy = uiState.triggerBusy,
                    notice = uiState.automationsNotice,
                    error = uiState.automationsError,
                )
            }
        },
        onOpenAutomations = { viewModel.openAutomations(it.id) },
        onCloseAutomations = viewModel::closeAutomations,
        onSaveTrigger = viewModel::saveTrigger,
        onToggleTrigger = viewModel::toggleTrigger,
        onRunTrigger = viewModel::runTrigger,
        onDeleteTrigger = viewModel::deleteTrigger,
    )
}
