package ai.duagenai.design.feature.agents.ui

import ai.duagenai.design.core.model.AgentTriggerItem
import ai.duagenai.design.core.data.AgentsRepository
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.data.OFFICIAL_AGENT_ID
import ai.duagenai.design.core.data.AgentsUiState as AgentsLoadState
import ai.duagenai.design.core.data.RemoteWorkflowsDataSource
import ai.duagenai.design.core.data.SkillsRepository
import ai.duagenai.design.core.data.SkillsUiState
import ai.duagenai.design.core.model.WorkflowExecutionItem
import ai.duagenai.design.core.common.Handle
import ai.duagenai.design.core.common.savedStateOrNull
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Agents roster, sub-tab, search/sort, refresh, and skills. Activity-scoped so
 * Home's public-profile agent names and this tab cannot disagree.
 *
 * [bind] follows Phase 1's per-token repository rebuild.
 */
class AgentsViewModel(
    initialAgents: AgentsRepository? = null,
    initialSkills: SkillsRepository? = null,
    savedState: SavedStateHandle? = null,
    private val workflowsSource: RemoteWorkflowsDataSource = RemoteWorkflowsDataSource(),
) : ViewModel() {

    private val saved = Handle(savedState)
    private val _uiState = MutableStateFlow(
        AgentsUiState(
            selectedTab = saved.get<String>(KEY_TAB)?.let { name ->
                // A saved tab that is hidden now (Agent Teams) falls back to Agents.
                visibleAgentsTabs().firstOrNull { it.name == name }
            } ?: AgentsTab.Agents,
            searchQuery = saved.get<String>(KEY_QUERY).orEmpty(),
            sort = saved.get<String>(KEY_SORT)?.let { name ->
                AgentsSort.entries.firstOrNull { it.name == name }
            } ?: AgentsSort.Newest,
        ),
    )
    val uiState: StateFlow<AgentsUiState> = _uiState.asStateFlow()

    private var boundAgents: AgentsRepository? = null
    private var boundSkills: SkillsRepository? = null
    private var agentsJob: Job? = null
    private var skillsJob: Job? = null
    private var triggersJob: Job? = null
    /** Agent ids of the last successful shared schedule load. Null until that load succeeds. */
    private var scheduleLoadIds: Set<String>? = null
    /** Agent ids of the shared schedule load that is running now. */
    private var schedulePendingIds: Set<String>? = null

    init {
        initialAgents?.let { bindAgents(it) }
        initialSkills?.let { bindSkills(it) }
    }

    fun bindAgents(repository: AgentsRepository) {
        if (repository === boundAgents) return
        boundAgents = repository
        triggersJob?.cancel()
        scheduleLoadIds = null
        schedulePendingIds = null
        _uiState.update { it.copy(allTriggers = null, allTriggersLoading = false, allTriggersError = null) }
        agentsJob?.cancel()
        agentsJob = viewModelScope.launch {
            combine(repository.state, repository.isRefreshing) { state, refreshing ->
                state to refreshing
            }.collect { (state, refreshing) ->
                val agents = (state as? AgentsLoadState.Loaded)?.agents.orEmpty()
                _uiState.update {
                    it.copy(
                        loadState = state,
                        agents = agents,
                        visibleAgents = visibleAgents(agents, it.searchQuery, it.sort),
                        isRefreshing = refreshing,
                    )
                }
            }
        }
    }

    fun bindSkills(repository: SkillsRepository) {
        if (repository === boundSkills) return
        boundSkills = repository
        skillsJob?.cancel()
        skillsJob = viewModelScope.launch {
            repository.state.collect { state ->
                _uiState.update {
                    it.copy(
                        skillsState = state,
                        skills = (state as? SkillsUiState.Loaded)?.skills,
                    )
                }
            }
        }
    }

    fun selectTab(tab: AgentsTab) {
        saved[KEY_TAB] = tab.name
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun setQuery(query: String) {
        saved[KEY_QUERY] = query
        _uiState.update {
            it.copy(
                searchQuery = query,
                visibleAgents = visibleAgents(it.agents, query, it.sort),
            )
        }
    }

    fun setSort(sort: AgentsSort) {
        saved[KEY_SORT] = sort.name
        _uiState.update {
            it.copy(
                sort = sort,
                visibleAgents = visibleAgents(it.agents, it.searchQuery, sort),
            )
        }
    }

    /**
     * Opens the schedules of agent [agentId] and loads them. A non-null
     * [draftPrompt] (a starter template) opens the new-schedule form with it.
     */
    fun openAutomations(agentId: String, draftPrompt: String? = null) {
        val repo = boundAgents ?: return
        _uiState.update {
            it.copy(
                automationsAgentId = agentId, triggers = emptyList(), triggersLoading = true,
                triggerBusy = false, automationsNotice = null, automationsError = null,
                automationsDraft = draftPrompt,
            )
        }
        viewModelScope.launch {
            try {
                val list = repo.fetchTriggers(agentId)
                _uiState.update { if (it.automationsAgentId == agentId) it.copy(triggers = list, triggersLoading = false) else it }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(triggersLoading = false, automationsError = triggerErrorText(e, "Schedules load nahi ho paye."))
                }
            }
        }
    }

    fun closeAutomations() {
        val wasLoaded = _uiState.value.allTriggers != null
        _uiState.update {
            it.copy(automationsAgentId = null, triggers = emptyList(), triggersLoading = false, triggerBusy = false,
                automationsNotice = null, automationsError = null, automationsDraft = null)
        }
        // A schedule may have been added, changed or deleted there.
        if (wasLoaded) loadAllTriggers()
    }

    /**
     * Opens the Schedule screen's filter. Null shows every agent's schedules.
     * A non-null [draftPrompt] (a starter template) opens the new-schedule form with it.
     */
    fun openSchedule(agentId: String?, draftPrompt: String? = null) {
        _uiState.update { it.copy(scheduleAgentId = agentId, scheduleDraft = draftPrompt, scheduleChannel = null) }
        ensureSchedulesLoaded()
    }

    /**
     * Opens the Schedule screen for one chat channel (from Channel info): only its schedules show, and a
     * new schedule is Dua AI's with the channel's conversation, so the run posts its result in that chat.
     */
    fun openScheduleForChannel(channelId: String, title: String) {
        _uiState.update {
            it.copy(scheduleAgentId = OFFICIAL_AGENT_ID, scheduleDraft = null, scheduleChannel = ScheduleChannel(channelId, title))
        }
        ensureSchedulesLoaded()
    }

    fun clearScheduleDraft() {
        _uiState.update { it.copy(scheduleDraft = null) }
    }

    /**
     * A starter template: points the Schedule screen at the official Dua AI agent
     * (or the first agent) and opens the new-schedule form with [prompt].
     * Returns false when there is no agent to attach the schedule to.
     */
    fun startTemplate(prompt: String): Boolean {
        val agents = _uiState.value.agents
        val target = agents.firstOrNull { it.isOfficial } ?: agents.firstOrNull() ?: return false
        openSchedule(target.id, draftPrompt = prompt)
        return true
    }

    /**
     * Loads every agent's schedules once per roster, including Dua AI even when
     * the roster has not listed it yet. A later call with the same ids does nothing.
     */
    fun ensureSchedulesLoaded() {
        val ids = scheduleIds()
        if (schedulePendingIds == ids) return
        if (scheduleLoadIds == ids && _uiState.value.allTriggers != null) return
        loadAllTriggers(ids)
    }

    /** Loads every agent's schedules for "My Automations" and the Schedule screen. */
    fun loadAllTriggers() {
        loadAllTriggers(scheduleIds())
    }

    private fun scheduleIds(): Set<String> =
        (_uiState.value.agents.map { it.id } + OFFICIAL_AGENT_ID).toSet()

    private fun loadAllTriggers(ids: Set<String>) {
        val repo = boundAgents ?: return
        triggersJob?.cancel()
        schedulePendingIds = ids
        _uiState.update {
            it.copy(
                allTriggersLoading = it.allTriggers == null,
                allTriggersError = null,
            )
        }
        triggersJob = viewModelScope.launch {
            try {
                val all = ids.flatMap { repo.fetchTriggers(it) }
                schedulePendingIds = null
                scheduleLoadIds = ids
                _uiState.update { it.copy(allTriggers = all, allTriggersLoading = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                schedulePendingIds = null
                _uiState.update {
                    it.copy(allTriggersLoading = false, allTriggersError = triggerErrorText(e, "Schedules load nahi ho paye."))
                }
            }
        }
    }

    /** Loads workflow execution history (`GET /api/workflow-executions`). */
    fun loadWorkflowRuns() {
        if (ai.duagenai.design.core.auth.TokenStore.token == null) {
            _uiState.update { it.copy(workflowRuns = emptyList(), workflowRunsLoading = false, workflowRunsError = null) }
            return
        }
        _uiState.update { it.copy(workflowRunsLoading = true, workflowRunsError = null) }
        viewModelScope.launch {
            try {
                val runs = workflowsSource.fetchExecutions()
                _uiState.update { it.copy(workflowRuns = runs, workflowRunsLoading = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(workflowRunsLoading = false, workflowRunsError = triggerErrorText(e, "Workflow runs load nahi ho paye."))
                }
            }
        }
    }

    fun cancelWorkflowRun(run: WorkflowExecutionItem) = workflowRunAction(run) {
        workflowsSource.cancel(run.id, run.attempt)
    }

    fun retryWorkflowRun(run: WorkflowExecutionItem) = workflowRunAction(run) {
        workflowsSource.retry(run.id, run.attempt)
    }

    private fun workflowRunAction(
        run: WorkflowExecutionItem,
        op: suspend () -> WorkflowExecutionItem,
    ) {
        if (_uiState.value.workflowRunBusy) return
        _uiState.update { it.copy(workflowRunBusy = true, workflowRunsError = null) }
        viewModelScope.launch {
            try {
                val updated = op()
                _uiState.update { state ->
                    state.copy(
                        workflowRunBusy = false,
                        workflowRuns = state.workflowRuns?.map { if (it.id == updated.id) updated else it },
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(workflowRunBusy = false, workflowRunsError = triggerErrorText(e, "Workflow run update nahi ho paya."))
                }
            }
        }
    }

    /** Turns one "My Automations" schedule on or off, in place. */
    fun toggleListedTrigger(trigger: AgentTriggerItem) {
        val repo = boundAgents ?: return
        if (_uiState.value.triggerBusy) return
        _uiState.update { it.copy(triggerBusy = true, allTriggersError = null) }
        viewModelScope.launch {
            try {
                val saved = repo.updateTrigger(
                    trigger.agentId, trigger.id, trigger.triggerType, trigger.cronExpr,
                    trigger.prompt, trigger.conversationId, !trigger.enabled,
                )
                _uiState.update { state ->
                    state.copy(
                        triggerBusy = false,
                        allTriggers = state.allTriggers?.map { if (it.id == trigger.id) saved else it },
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(triggerBusy = false, allTriggersError = triggerErrorText(e, "Schedule save nahi ho paya.")) }
            }
        }
    }

    /** Adds a schedule ([existing] null) or saves [existing] with the new [cron], [prompt] and [enabled]. */
    fun saveTrigger(existing: AgentTriggerItem?, cron: String, prompt: String, enabled: Boolean) {
        // A channel's schedule is Dua AI's and carries the channel's conversation.
        val channelId = _uiState.value.scheduleChannel?.id
        val agentId = existing?.agentId
            ?: (if (channelId != null) OFFICIAL_AGENT_ID else null)
            ?: _uiState.value.automationsAgentId
            ?: _uiState.value.scheduleAgentId
            ?: OFFICIAL_AGENT_ID
        triggerOp(agentId, AutomationsNotice.Saved, "Schedule save nahi ho paya.") { repo, id, list ->
            if (existing == null) {
                list + repo.addTrigger(id, "schedule", cron, prompt, channelId, enabled)
            } else {
                list.map {
                    if (it.id == existing.id) {
                        repo.updateTrigger(id, existing.id, existing.triggerType, cron, prompt, existing.conversationId, enabled)
                    } else it
                }
            }
        }
    }

    /** Turns [trigger] on or off. */
    fun toggleTrigger(trigger: AgentTriggerItem) =
        triggerOp(trigger.agentId, AutomationsNotice.Saved, "Schedule save nahi ho paya.") { repo, agentId, list ->
            list.map {
                if (it.id == trigger.id) {
                    repo.updateTrigger(agentId, trigger.id, trigger.triggerType, trigger.cronExpr, trigger.prompt, trigger.conversationId, !trigger.enabled)
                } else it
            }
        }

    /** Sets [trigger] on or off to [enabled]. The Schedule screen's switch calls this. */
    fun setTriggerEnabled(trigger: AgentTriggerItem, enabled: Boolean) =
        triggerOp(trigger.agentId, AutomationsNotice.Saved, "Schedule save nahi ho paya.") { repo, agentId, list ->
            list.map {
                if (it.id == trigger.id) {
                    repo.updateTrigger(agentId, trigger.id, trigger.triggerType, trigger.cronExpr, trigger.prompt, trigger.conversationId, enabled)
                } else it
            }
        }

    /** Runs [trigger] now and shows its new last-run time. */
    fun runTrigger(trigger: AgentTriggerItem) =
        triggerOp(trigger.agentId, AutomationsNotice.Ran, "Run shuru nahi ho paya.") { repo, agentId, list ->
            val ran = repo.runTrigger(agentId, trigger.id)
            list.map { if (it.id == trigger.id) ran else it }
        }

    fun deleteTrigger(trigger: AgentTriggerItem) =
        triggerOp(trigger.agentId, AutomationsNotice.Deleted, "Schedule delete nahi ho paya.") { repo, agentId, list ->
            repo.deleteTrigger(agentId, trigger.id)
            list.filter { it.id != trigger.id }
        }

    private fun triggerErrorText(e: Exception, fallback: String): String =
        (e as? ApiError)?.userMessage?.takeIf { it.isNotBlank() } ?: fallback

    /**
     * One schedule change: busy while it runs, then the new list and a notice, or the error text.
     * The per-agent overlay list updates only when it is open for [agentId]. The shared list
     * updates only when it was already loaded, so a Schedule-screen change shows on Home.
     */
    private fun triggerOp(
        agentId: String,
        notice: AutomationsNotice,
        fallback: String,
        op: suspend (AgentsRepository, String, List<AgentTriggerItem>) -> List<AgentTriggerItem>,
    ) {
        val repo = boundAgents ?: return
        if (_uiState.value.triggerBusy) return
        val overlay = _uiState.value.automationsAgentId == agentId
        val source = if (overlay) {
            _uiState.value.triggers
        } else {
            _uiState.value.allTriggers.orEmpty().filter { it.agentId == agentId }
        }
        val hadAll = _uiState.value.allTriggers != null
        _uiState.update { it.copy(triggerBusy = true, automationsNotice = null, automationsError = null) }
        viewModelScope.launch {
            try {
                val next = op(repo, agentId, source)
                _uiState.update { state ->
                    state.copy(
                        triggers = if (state.automationsAgentId == agentId) next else state.triggers,
                        allTriggers = if (hadAll) {
                            state.allTriggers.orEmpty().filter { it.agentId != agentId } + next
                        } else {
                            state.allTriggers
                        },
                        triggerBusy = false,
                        automationsNotice = notice,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(triggerBusy = false, automationsError = triggerErrorText(e, fallback)) }
            }
        }
    }

    fun refresh() {
        val repo = boundAgents ?: return
        viewModelScope.launch { repo.refresh() }
    }

    fun retry() {
        val agents = boundAgents
        val skills = boundSkills
        if (agents != null) viewModelScope.launch { agents.load() }
        if (skills != null) viewModelScope.launch { skills.load() }
    }

    /** Settings > Skills Retry: loads the skills again and leaves the agent list alone. */
    fun retrySkills() {
        val skills = boundSkills ?: return
        viewModelScope.launch { skills.load() }
    }

    companion object {
        private const val KEY_TAB = "agents_tab"
        private const val KEY_QUERY = "agents_query"
        private const val KEY_SORT = "agents_sort"
        val AGENTS_REPOSITORY_KEY = object : CreationExtras.Key<AgentsRepository> {}
        val SKILLS_REPOSITORY_KEY = object : CreationExtras.Key<SkillsRepository> {}

        fun create(extras: CreationExtras): AgentsViewModel = AgentsViewModel(
            initialAgents = extras[AGENTS_REPOSITORY_KEY],
            initialSkills = extras[SKILLS_REPOSITORY_KEY],
            savedState = extras.savedStateOrNull(),
        )

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { create(this) }
        }
    }
}
