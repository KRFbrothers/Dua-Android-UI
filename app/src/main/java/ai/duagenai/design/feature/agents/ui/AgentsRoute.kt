package ai.duagenai.design.feature.agents.ui

import ai.duagenai.design.core.model.EngineRuntime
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
    agentEngineRuntimes: Map<String, EngineRuntime> = emptyMap(),
    onCreateAgent: () -> Unit = {},
    /** The top bar's search circle: opens Global search. */
    onOpenSearch: () -> Unit = {},
    onBack: () -> Unit = {},
    onOpenChat: (chatId: String, title: String) -> Unit = { _, _ -> },
    /** A card's Manage circle: opens that agent's workspace. */
    onManageAgent: (agentId: String, name: String) -> Unit = { _, _ -> },
    onSignIn: () -> Unit = {},
    /** Chat on a ready-made agent that is in My agents. */
    onOpenReadyMadeChat: (chatId: String, title: String) -> Unit = onOpenChat,
    /** Non-null renders the Agent Teams sub-tab; see `AgentsScreen`. */
    teamsPane: (@Composable (query: String, contentPadding: PaddingValues) -> Unit)? = null,
    /** Opens the Schedule screen after [AgentsViewModel.openSchedule] has set the filter. */
    onScheduleNavigate: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    AgentsScreen(
        modifier = modifier,
        agents = uiState.agents,
        agentEngineRuntimes = agentEngineRuntimes,
        agentsState = uiState.loadState,
        onRetry = viewModel::retry,
        onSignIn = onSignIn,
        isRefreshing = uiState.isRefreshing,
        onRefresh = viewModel::refresh,
        onCreateAgent = onCreateAgent,
        onOpenSearch = onOpenSearch,
        onBack = onBack,
        onOpenChat = onOpenChat,
        onManageAgent = onManageAgent,
        selectedTab = uiState.selectedTab,
        onSelectTab = viewModel::selectTab,
        query = uiState.searchQuery,
        onQueryChange = viewModel::setQuery,
        sort = uiState.sort,
        onSortChange = viewModel::setSort,
        visibleAgents = uiState.visibleAgents,
        readyMade = uiState.readyMade,
        readyMadeActions =
            ReadyMadeActions(
                onShow = viewModel::showReadyMade,
                onRetry = viewModel::loadReadyMade,
                onLoadMore = viewModel::loadMoreReadyMade,
                onOpenDetail = viewModel::openReadyMadeDetail,
                onCloseDetail = viewModel::closeReadyMadeDetail,
                onAdd = viewModel::addReadyMade,
                onChat = { agentId, name ->
                    viewModel.closeReadyMadeDetail()
                    // The owner may have renamed the agent after adding it.
                    onOpenReadyMadeChat(agentId, uiState.agents.firstOrNull { it.id == agentId }?.name ?: name)
                },
            ),
        automations =
            uiState.automationsAgentId?.let { id ->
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
        myAutomations =
            MyAutomationsUi(
                triggers = uiState.allTriggers,
                loading = uiState.allTriggersLoading,
                busy = uiState.triggerBusy,
                error = uiState.allTriggersError,
                errorRetryable = uiState.allTriggersRetryable,
                workflowRuns = uiState.workflowRuns,
                workflowRunsLoading = uiState.workflowRunsLoading,
                workflowRunsError = uiState.workflowRunsError,
                workflowRunsErrorRetryable = uiState.workflowRunsRetryable,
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
