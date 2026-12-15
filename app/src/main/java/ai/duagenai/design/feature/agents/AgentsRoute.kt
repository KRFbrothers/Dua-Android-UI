package ai.duagenai.design.feature.agents

import ai.duagenai.design.data.AgentsRepository
import ai.duagenai.design.screens.AgentAutomationsUi
import ai.duagenai.design.screens.AgentsScreen
import ai.duagenai.design.screens.MyAutomationsUi
import androidx.compose.foundation.layout.PaddingValues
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
    /** The top bar's search circle: opens Global search. */
    onOpenSearch: () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    onOpenChat: (chatId: String, title: String) -> Unit = { _, _ -> },
    onSignIn: () -> Unit = {},
    /** Non-null shows the row that opens the agent catalog. */
    onBrowseCatalog: (() -> Unit)? = null,
    /** Non-null lists the ready-made catalog agents inside the Agents list; see `AgentsScreen`. */
    catalogRepository: AgentsRepository? = null,
    /** Opens a ready-made agent's chat after Chat installed it. Null uses [onOpenChat]. */
    onOpenCatalogChat: ((chatId: String, title: String) -> Unit)? = null,
    /** Non-null renders the Agent Teams sub-tab; see `AgentsScreen`. */
    teamsPane: (@Composable (query: String, contentPadding: PaddingValues) -> Unit)? = null,
    /** Opens the Schedule screen after [AgentsViewModel.openSchedule] has set the filter. */
    onScheduleNavigate: () -> Unit = {},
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
        onOpenSearch = onOpenSearch,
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
        catalogRepository = catalogRepository,
        onOpenCatalogChat = onOpenCatalogChat,
        automations = uiState.automationsAgentId?.let { id ->
            uiState.agents.firstOrNull { it.id == id }?.let { agent ->
                AgentAutomationsUi(
                    agent = agent,
                    triggers = uiState.triggers,
                    loading = uiState.triggersLoading,
                    busy = uiState.triggerBusy,
                    notice = uiState.automationsNotice,
                    error = uiState.automationsError,
                    draftPrompt = uiState.automationsDraft,
                )
            }
        },
        onOpenSchedule = { agentId ->
            viewModel.openSchedule(agentId)
            onScheduleNavigate()
        },
        onCloseAutomations = viewModel::closeAutomations,
        teamsPane = teamsPane,
        myAutomations = MyAutomationsUi(
            triggers = uiState.allTriggers,
            loading = uiState.allTriggersLoading,
            busy = uiState.triggerBusy,
            error = uiState.allTriggersError,
            workflowRuns = uiState.workflowRuns,
            workflowRunsLoading = uiState.workflowRunsLoading,
            workflowRunsError = uiState.workflowRunsError,
            workflowRunBusy = uiState.workflowRunBusy,
        ),
        onLoadMyAutomations = viewModel::loadAllTriggers,
        onStartTemplate = { prompt ->
            if (viewModel.startTemplate(prompt)) onScheduleNavigate()
        },
        onLoadWorkflowRuns = viewModel::loadWorkflowRuns,
        onCancelWorkflowRun = viewModel::cancelWorkflowRun,
        onRetryWorkflowRun = viewModel::retryWorkflowRun,
    )
}
