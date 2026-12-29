package ai.duagenai.design.feature.agents.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.common.Handle
import ai.duagenai.design.core.common.savedStateOrNull
import ai.duagenai.design.core.data.AgentsRepository
import ai.duagenai.design.core.data.CATALOG_PAGE_SIZE
import ai.duagenai.design.core.data.ConversationsRepository
import ai.duagenai.design.core.data.ConversationsUiState
import ai.duagenai.design.core.data.OFFICIAL_AGENT_ID
import ai.duagenai.design.core.data.RemoteWorkflowsDataSource
import ai.duagenai.design.core.data.SkillsRepository
import ai.duagenai.design.core.data.SkillsUiState
import ai.duagenai.design.core.data.WriteResult
import ai.duagenai.design.core.data.nextCatalogOffset
import ai.duagenai.design.core.model.AgentCatalogItem
import ai.duagenai.design.core.model.AgentTriggerItem
import ai.duagenai.design.core.model.AgentsTab
import ai.duagenai.design.core.model.AutomationsNotice
import ai.duagenai.design.core.model.ScheduleChannel
import ai.duagenai.design.core.model.TeamCreateRequest
import ai.duagenai.design.core.model.WorkflowExecutionItem
import ai.duagenai.design.core.model.visibleAgentsTabs
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.ui.AgentTeamsState
import ai.duagenai.design.core.ui.SharedAgents
import ai.duagenai.design.core.ui.UiText
import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import ai.duagenai.design.core.data.AgentsUiState as AgentsLoadState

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
) : ViewModel(),
    SharedAgents {
    private val saved = Handle(savedState)
    private val _uiState =
        MutableStateFlow(
            AgentsUiState(
                selectedTab =
                    saved.get<String>(KEY_TAB)?.let { name ->
                        // A saved tab that is hidden now (Agent Teams) falls back to Agents.
                        visibleAgentsTabs().firstOrNull { it.name == name }
                    } ?: AgentsTab.Agents,
                searchQuery = saved.get<String>(KEY_QUERY).orEmpty(),
                sort =
                    saved.get<String>(KEY_SORT)?.let { name ->
                        AgentsSort.entries.firstOrNull { it.name == name }
                    } ?: AgentsSort.Recent,
                readyMade = ReadyMadeAgentsState(showing = saved.get<Boolean>(KEY_READY_MADE) ?: false),
            ),
        )
    override val uiState: StateFlow<AgentsUiState> = _uiState.asStateFlow()

    private var boundAgents: AgentsRepository? = null
    private var boundSkills: SkillsRepository? = null
    private var boundConversations: ConversationsRepository? = null
    private var agentsJob: Job? = null
    private var conversationsJob: Job? = null
    private var catalogJob: Job? = null
    private var catalogGeneration = 0L
    private var detailJob: Job? = null
    private var teamsJob: Job? = null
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
        _uiState.update {
            it.copy(
                allTriggers = null,
                allTriggersLoading = false,
                allTriggersError = null,
                allTriggersRetryable = true,
                readyMade = ReadyMadeAgentsState(showing = it.readyMade.showing),
                teams = AgentTeamsState(),
            )
        }
        catalogGeneration++
        catalogJob?.cancel()
        detailJob?.cancel()
        teamsJob?.cancel()
        if (_uiState.value.readyMade.showing) loadReadyMade()
        if (_uiState.value.selectedTab == AgentsTab.Teams) loadTeams()
        agentsJob?.cancel()
        agentsJob =
            viewModelScope.launch {
                combine(repository.state, repository.isRefreshing) { state, refreshing ->
                    state to refreshing
                }.collect { (state, refreshing) ->
                    val agents = (state as? AgentsLoadState.Loaded)?.agents.orEmpty()
                    _uiState.update {
                        // An agent that left the list (deleted) can be added from Ready-made again.
                        val gone =
                            if (state is AgentsLoadState.Loaded) {
                                it.agents.map { agent -> agent.id }.toSet() - agents.map { agent -> agent.id }.toSet()
                            } else {
                                emptySet()
                            }
                        it.copy(
                            loadState = state,
                            agents = agents,
                            visibleAgents = visibleAgents(agents, it.searchQuery, it.sort, it.lastChatAt),
                            isRefreshing = refreshing,
                            readyMade = if (gone.isEmpty()) it.readyMade else it.readyMade.withInstalled(gone, false),
                        )
                    }
                }
            }
    }

    /** Follows the chat list, so the agents chatted with last come first ([AgentsSort.Recent]). */
    fun bindConversations(repository: ConversationsRepository) {
        if (repository === boundConversations) return
        boundConversations = repository
        conversationsJob?.cancel()
        conversationsJob =
            viewModelScope.launch {
                repository.state.collect { state ->
                    val times = lastChatTimes((state as? ConversationsUiState.Loaded)?.conversations.orEmpty())
                    _uiState.update {
                        it.copy(
                            lastChatAt = times,
                            visibleAgents = visibleAgents(it.agents, it.searchQuery, it.sort, times),
                        )
                    }
                }
            }
    }

    /** The "My agents" / "Ready-made" pills. Ready-made loads on first open and keeps loaded pages across toggles. */
    fun showReadyMade(show: Boolean) {
        if (show == _uiState.value.readyMade.showing) return
        saved[KEY_READY_MADE] = show
        _uiState.update { it.copy(readyMade = it.readyMade.copy(showing = show)) }
        if (show && _uiState.value.readyMade.items == null) loadReadyMade()
    }

    /** Loads page one of the ready-made catalog. A list already on screen stays until the new one is here. */
    fun loadReadyMade() {
        val repo = boundAgents ?: return
        val generation = ++catalogGeneration
        catalogJob?.cancel()
        _uiState.update {
            it.copy(
                readyMade =
                    it.readyMade.copy(
                        nextOffset = null,
                        loadingMore = false,
                        error = null,
                        moreError = null,
                    ),
            )
        }
        catalogJob =
            viewModelScope.launch {
                try {
                    val page = repo.fetchCatalog(query = "", category = null, offset = 0)
                    if (generation != catalogGeneration || repo !== boundAgents) return@launch
                    val nextOffset =
                        nextCatalogOffset(
                            loaded = page.agents.size,
                            total = page.total,
                            lastPageSize = page.agents.size,
                            limit = CATALOG_PAGE_SIZE,
                        )
                    _uiState.update {
                        it.copy(
                            readyMade =
                                it.readyMade.copy(
                                    items = page.agents.distinctBy { item -> item.slug },
                                    nextOffset = nextOffset,
                                    loadingMore = false,
                                    moreError = null,
                                ),
                        )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // A dropped request that fails later throws its own error here, not a cancellation.
                    ensureActive()
                    if (generation != catalogGeneration || repo !== boundAgents) return@launch
                    _uiState.update {
                        it.copy(
                            readyMade =
                                it.readyMade.copy(
                                    items = null,
                                    nextOffset = null,
                                    loadingMore = false,
                                    moreError = null,
                                    error = triggerErrorText(e, R.string.agents_ready_made_load_failed),
                                    retryable = (e as? ApiError)?.retryable ?: true,
                                ),
                        )
                    }
                }
            }
    }

    /** Appends the next ready-made catalog page, if there is one. */
    fun loadMoreReadyMade() {
        val repo = boundAgents ?: return
        val ready = _uiState.value.readyMade
        val offset = ready.nextOffset ?: return
        if (!ready.canLoadMore) return
        val generation = catalogGeneration
        _uiState.update {
            it.copy(readyMade = it.readyMade.copy(loadingMore = true, moreError = null))
        }
        catalogJob =
            viewModelScope.launch {
                try {
                    val page = repo.fetchCatalog(query = "", category = null, offset = offset)
                    if (generation != catalogGeneration || repo !== boundAgents) return@launch
                    val nextOffset =
                        nextCatalogOffset(
                            loaded = offset + page.agents.size,
                            total = page.total,
                            lastPageSize = page.agents.size,
                            limit = CATALOG_PAGE_SIZE,
                        )
                    _uiState.update { state ->
                        val existing = state.readyMade.items.orEmpty()
                        val known = existing.mapTo(HashSet()) { it.slug }
                        val merged = existing + page.agents.filterNot { it.slug in known }
                        state.copy(
                            readyMade =
                                state.readyMade.copy(
                                    items = merged,
                                    nextOffset = nextOffset,
                                    loadingMore = false,
                                    moreError = null,
                                ),
                        )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    ensureActive()
                    if (generation != catalogGeneration || repo !== boundAgents) return@launch
                    _uiState.update {
                        it.copy(
                            readyMade =
                                it.readyMade.copy(
                                    loadingMore = false,
                                    moreError = triggerErrorText(e, R.string.agents_ready_made_load_failed),
                                ),
                        )
                    }
                }
            }
    }

    /** Opens the details of [item] and loads its instructions. Also the sheet's Retry. */
    fun openReadyMadeDetail(item: AgentCatalogItem) {
        val repo = boundAgents ?: return
        detailJob?.cancel()
        _uiState.update { it.copy(readyMade = it.readyMade.copy(detail = ReadyMadeDetail(item))) }
        detailJob =
            viewModelScope.launch {
                val loaded =
                    try {
                        ReadyMadeDetail(item, instructions = repo.fetchCatalogAgent(item.slug).systemPrompt.orEmpty())
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        ensureActive()
                        ReadyMadeDetail(
                            item,
                            error = triggerErrorText(e, R.string.agents_ready_made_detail_load_failed),
                        )
                    }
                _uiState.update {
                    // The sheet may show the agent as added by now, so keep its item.
                    val open = it.readyMade.detail ?: return@update it
                    it.copy(readyMade = it.readyMade.copy(detail = loaded.copy(item = open.item)))
                }
            }
    }

    fun closeReadyMadeDetail() {
        detailJob?.cancel()
        _uiState.update { it.copy(readyMade = it.readyMade.copy(detail = null)) }
    }

    /**
     * Adds a ready-made agent to My agents. An agent that is already there is never installed
     * again: the server would overwrite the owner's name, description, mode and instructions.
     */
    fun addReadyMade(item: AgentCatalogItem) {
        val repo = boundAgents ?: return
        val slug = item.slug
        val now = _uiState.value
        val current = now.readyMade.items?.firstOrNull { it.slug == slug } ?: item
        if (slug in now.readyMade.busySlugs || isInMyAgents(current, now.agents)) return
        _uiState.update {
            it.copy(
                readyMade =
                    it.readyMade.copy(
                        busySlugs = it.readyMade.busySlugs + slug,
                        addErrors = it.readyMade.addErrors - slug,
                    ),
            )
        }
        viewModelScope.launch {
            val (_, result) = repo.install(slug)
            if (repo !== boundAgents) return@launch
            _uiState.update {
                val ready = it.readyMade.copy(busySlugs = it.readyMade.busySlugs - slug)
                it.copy(
                    readyMade =
                        when (result) {
                            is WriteResult.Success -> ready.withInstalled(setOf(slug), true)
                            is WriteResult.Failure -> ready.copy(addErrors = ready.addErrors + (slug to result.message))
                        },
                )
            }
        }
    }

    private fun ReadyMadeAgentsState.withInstalled(
        slugs: Set<String>,
        installed: Boolean,
    ): ReadyMadeAgentsState {
        fun mark(item: AgentCatalogItem) = if (item.slug in slugs) item.copy(installed = installed) else item
        return copy(items = items?.map(::mark), detail = detail?.let { it.copy(item = mark(it.item)) })
    }

    /** Loads the team templates. A list already on screen stays until the new one is here. */
    override fun loadTeams() {
        val repo = boundAgents ?: return
        teamsJob?.cancel()
        _uiState.update { it.copy(teams = it.teams.copy(error = null)) }
        teamsJob =
            viewModelScope.launch {
                try {
                    val templates = repo.fetchTeamTemplates()
                    _uiState.update { it.copy(teams = it.teams.copy(templates = templates)) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    ensureActive()
                    val error = triggerErrorText(e, R.string.team_templates_load_failed)
                    _uiState.update { it.copy(teams = it.teams.copy(error = error)) }
                }
            }
    }

    /** Makes a team. It runs here, not in the screen, so turning the phone does not cut it off. */
    override fun createTeam(request: TeamCreateRequest) {
        val repo = boundAgents ?: return
        if (_uiState.value.teams.creating) return
        _uiState.update { it.copy(teams = it.teams.copy(creating = true, createError = null, created = null)) }
        viewModelScope.launch {
            val (team, result) = repo.createTeam(request)
            if (repo !== boundAgents) return@launch
            val error =
                when {
                    team != null -> null
                    result is WriteResult.Failure -> UiText.DynamicString(result.message)
                    else -> UiText.StringResource(R.string.team_create_failed)
                }
            val created = team?.copy(title = team.title.ifBlank { request.title.orEmpty() })
            _uiState.update {
                it.copy(teams = it.teams.copy(creating = false, createError = error, created = created))
            }
            if (team != null) boundConversations?.refresh()
        }
    }

    /** The screen has taken [AgentTeamsState.created]. */
    override fun teamTaken() = _uiState.update { it.copy(teams = it.teams.copy(created = null)) }

    /** The screen has shown [AgentTeamsState.createError], or opened Create again. */
    override fun teamErrorShown() = _uiState.update { it.copy(teams = it.teams.copy(createError = null)) }

    fun bindSkills(repository: SkillsRepository) {
        if (repository === boundSkills) return
        boundSkills = repository
        skillsJob?.cancel()
        skillsJob =
            viewModelScope.launch {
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

    override fun selectTab(tab: AgentsTab) {
        saved[KEY_TAB] = tab.name
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun setQuery(query: String) {
        saved[KEY_QUERY] = query
        _uiState.update {
            it.copy(
                searchQuery = query,
                visibleAgents = visibleAgents(it.agents, query, it.sort, it.lastChatAt),
            )
        }
    }

    fun setSort(sort: AgentsSort) {
        saved[KEY_SORT] = sort.name
        _uiState.update {
            it.copy(
                sort = sort,
                visibleAgents = visibleAgents(it.agents, it.searchQuery, sort, it.lastChatAt),
            )
        }
    }

    /**
     * Opens the schedules of agent [agentId] and loads them. A non-null
     * [draftPrompt] (a starter template) opens the new-schedule form with it.
     */
    fun openAutomations(
        agentId: String,
        draftPrompt: String? = null,
    ) {
        val repo = boundAgents ?: return
        _uiState.update {
            it.copy(
                automationsAgentId = agentId,
                triggers = emptyList(),
                triggersLoading = true,
                triggerBusy = false,
                automationsNotice = null,
                automationsError = null,
                automationsDraft = draftPrompt,
            )
        }
        viewModelScope.launch {
            try {
                val list = repo.fetchTriggers(agentId)
                _uiState.update {
                    if (it.automationsAgentId == agentId) it.copy(triggers = list, triggersLoading = false) else it
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        triggersLoading = false,
                        automationsError = triggerErrorText(e, R.string.automations_schedules_load_failed),
                    )
                }
            }
        }
    }

    fun closeAutomations() {
        val wasLoaded = _uiState.value.allTriggers != null
        _uiState.update {
            it.copy(
                automationsAgentId = null,
                triggers = emptyList(),
                triggersLoading = false,
                triggerBusy = false,
                automationsNotice = null,
                automationsError = null,
                automationsDraft = null,
            )
        }
        // A schedule may have been added, changed or deleted there.
        if (wasLoaded) loadAllTriggers()
    }

    /**
     * Opens the Schedule screen's filter. Null shows every agent's schedules.
     * A non-null [draftPrompt] (a starter template) opens the new-schedule form with it.
     */
    fun openSchedule(
        agentId: String?,
        draftPrompt: String? = null,
    ) {
        _uiState.update { it.copy(scheduleAgentId = agentId, scheduleDraft = draftPrompt, scheduleChannel = null) }
        ensureSchedulesLoaded()
    }

    /**
     * Opens the Schedule screen for one chat channel (from Channel info): only its schedules show, and a
     * new schedule is Dua AI's with the channel's conversation, so the run posts its result in that chat.
     */
    override fun openScheduleForChannel(
        channelId: String,
        title: String,
    ) {
        _uiState.update {
            it.copy(
                scheduleAgentId = OFFICIAL_AGENT_ID,
                scheduleDraft = null,
                scheduleChannel = ScheduleChannel(channelId, title),
            )
        }
        ensureSchedulesLoaded()
    }

    override fun clearScheduleDraft() {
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
    override fun ensureSchedulesLoaded() {
        val ids = scheduleIds()
        if (schedulePendingIds == ids) return
        if (scheduleLoadIds == ids && _uiState.value.allTriggers != null) return
        loadAllTriggers(ids)
    }

    /** Loads every agent's schedules for "My Automations" and the Schedule screen. */
    override fun loadAllTriggers() {
        loadAllTriggers(scheduleIds())
    }

    private fun scheduleIds(): Set<String> = (_uiState.value.agents.map { it.id } + OFFICIAL_AGENT_ID).toSet()

    private fun loadAllTriggers(ids: Set<String>) {
        val repo = boundAgents ?: return
        triggersJob?.cancel()
        schedulePendingIds = ids
        _uiState.update {
            it.copy(
                allTriggersLoading = it.allTriggers == null,
                allTriggersError = null,
                allTriggersRetryable = true,
            )
        }
        triggersJob =
            viewModelScope.launch {
                try {
                    val all =
                        coroutineScope {
                            val semaphore = Semaphore(MAX_CONCURRENT_TRIGGER_FETCHES)
                            ids
                                .map { id ->
                                    async {
                                        semaphore.withPermit {
                                            repo.fetchTriggers(id)
                                        }
                                    }
                                }.awaitAll()
                                .flatten()
                        }
                    schedulePendingIds = null
                    scheduleLoadIds = ids
                    _uiState.update { it.copy(allTriggers = all, allTriggersLoading = false) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    ensureActive()
                    schedulePendingIds = null
                    _uiState.update {
                        it.copy(
                            allTriggersLoading = false,
                            allTriggersError = triggerErrorText(e, R.string.automations_schedules_load_failed),
                            allTriggersRetryable = (e as? ApiError)?.retryable ?: true,
                        )
                    }
                }
            }
    }

    /** Loads workflow execution history (`GET /api/workflow-executions`). */
    fun loadWorkflowRuns() {
        if (ai.duagenai.design.core.auth.TokenStore.token == null) {
            _uiState.update {
                it.copy(
                    workflowRuns = null,
                    workflowRunsLoading = false,
                    workflowRunsError = UiText.StringResource(R.string.automations_runs_sign_in_required),
                    workflowRunsRetryable = false,
                )
            }
            return
        }
        _uiState.update { it.copy(workflowRunsLoading = true, workflowRunsError = null, workflowRunsRetryable = true) }
        viewModelScope.launch {
            try {
                val runs = workflowsSource.fetchExecutions()
                _uiState.update { it.copy(workflowRuns = runs, workflowRunsLoading = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        workflowRunsLoading = false,
                        workflowRunsError = triggerErrorText(e, R.string.automations_workflow_runs_load_failed),
                        workflowRunsRetryable = (e as? ApiError)?.retryable ?: true,
                    )
                }
            }
        }
    }

    fun cancelWorkflowRun(run: WorkflowExecutionItem) =
        workflowRunAction {
            workflowsSource.cancel(run.id, run.attempt)
        }

    fun retryWorkflowRun(run: WorkflowExecutionItem) =
        workflowRunAction {
            workflowsSource.retry(run.id, run.attempt)
        }

    private fun workflowRunAction(op: suspend () -> WorkflowExecutionItem) {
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
                    it.copy(
                        workflowRunBusy = false,
                        workflowRunsError = triggerErrorText(e, R.string.automations_workflow_run_update_failed),
                        workflowRunsRetryable = (e as? ApiError)?.retryable ?: true,
                    )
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
                val saved =
                    repo.updateTrigger(
                        trigger.agentId,
                        trigger.id,
                        trigger.triggerType,
                        trigger.cronExpr,
                        trigger.prompt,
                        trigger.conversationId,
                        !trigger.enabled,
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
                _uiState.update {
                    it.copy(
                        triggerBusy = false,
                        allTriggersError = triggerErrorText(e, R.string.automations_schedule_save_failed),
                        allTriggersRetryable = (e as? ApiError)?.retryable ?: true,
                    )
                }
            }
        }
    }

    /** Adds a schedule ([existing] null) or saves [existing] with the new [cron], [prompt] and [enabled]. */
    override fun saveTrigger(
        existing: AgentTriggerItem?,
        cron: String,
        prompt: String,
        enabled: Boolean,
    ) {
        // A channel's schedule is Dua AI's and carries the channel's conversation.
        val channelId = _uiState.value.scheduleChannel?.id
        val agentId =
            existing?.agentId
                ?: (if (channelId != null) OFFICIAL_AGENT_ID else null)
                ?: _uiState.value.automationsAgentId
                ?: _uiState.value.scheduleAgentId
                ?: OFFICIAL_AGENT_ID
        triggerOp(agentId, AutomationsNotice.Saved, R.string.automations_schedule_save_failed) { repo, id, list ->
            if (existing == null) {
                list + repo.addTrigger(id, "schedule", cron, prompt, channelId, enabled)
            } else {
                list.map {
                    if (it.id == existing.id) {
                        repo.updateTrigger(
                            id,
                            existing.id,
                            existing.triggerType,
                            cron,
                            prompt,
                            existing.conversationId,
                            enabled,
                        )
                    } else {
                        it
                    }
                }
            }
        }
    }

    /** Turns [trigger] on or off. */
    fun toggleTrigger(trigger: AgentTriggerItem) =
        triggerOp(trigger.agentId, AutomationsNotice.Saved, R.string.automations_schedule_save_failed) {
            repo,
            agentId,
            list,
            ->
            list.map {
                if (it.id == trigger.id) {
                    repo.updateTrigger(
                        agentId,
                        trigger.id,
                        trigger.triggerType,
                        trigger.cronExpr,
                        trigger.prompt,
                        trigger.conversationId,
                        !trigger.enabled,
                    )
                } else {
                    it
                }
            }
        }

    /** Sets [trigger] on or off to [enabled]. The Schedule screen's switch calls this. */
    override fun setTriggerEnabled(
        trigger: AgentTriggerItem,
        enabled: Boolean,
    ) = triggerOp(trigger.agentId, AutomationsNotice.Saved, R.string.automations_schedule_save_failed) {
        repo,
        agentId,
        list,
        ->
        list.map {
            if (it.id == trigger.id) {
                repo.updateTrigger(
                    agentId,
                    trigger.id,
                    trigger.triggerType,
                    trigger.cronExpr,
                    trigger.prompt,
                    trigger.conversationId,
                    enabled,
                )
            } else {
                it
            }
        }
    }

    /** Runs [trigger] now and shows its new last-run time. */
    override fun runTrigger(trigger: AgentTriggerItem) =
        triggerOp(trigger.agentId, AutomationsNotice.Ran, R.string.automations_schedule_run_failed) {
            repo,
            agentId,
            list,
            ->
            val ran = repo.runTrigger(agentId, trigger.id)
            list.map { if (it.id == trigger.id) ran else it }
        }

    override fun deleteTrigger(trigger: AgentTriggerItem) =
        triggerOp(trigger.agentId, AutomationsNotice.Deleted, R.string.automations_schedule_delete_failed) {
            repo,
            agentId,
            list,
            ->
            repo.deleteTrigger(agentId, trigger.id)
            list.filter { it.id != trigger.id }
        }

    private fun triggerErrorText(
        e: Exception,
        @StringRes fallbackRes: Int,
    ): UiText =
        (e as? ApiError)?.userMessage?.takeIf { it.isNotBlank() }?.let(UiText::DynamicString)
            ?: UiText.StringResource(fallbackRes)

    /**
     * One schedule change: busy while it runs, then the new list and a notice, or the error text.
     * The per-agent overlay list updates only when it is open for [agentId]. The shared list
     * updates only when it was already loaded, so a Schedule-screen change shows on Home.
     */
    private fun triggerOp(
        agentId: String,
        notice: AutomationsNotice,
        @StringRes fallbackRes: Int,
        op: suspend (AgentsRepository, String, List<AgentTriggerItem>) -> List<AgentTriggerItem>,
    ) {
        val repo = boundAgents ?: return
        if (_uiState.value.triggerBusy) return
        val overlay = _uiState.value.automationsAgentId == agentId
        val source =
            if (overlay) {
                _uiState.value.triggers
            } else {
                _uiState.value.allTriggers
                    .orEmpty()
                    .filter { it.agentId == agentId }
            }
        val hadAll = _uiState.value.allTriggers != null
        _uiState.update { it.copy(triggerBusy = true, automationsNotice = null, automationsError = null) }
        viewModelScope.launch {
            try {
                val next = op(repo, agentId, source)
                _uiState.update { state ->
                    state.copy(
                        triggers = if (state.automationsAgentId == agentId) next else state.triggers,
                        allTriggers =
                            if (hadAll) {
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
                _uiState.update { it.copy(triggerBusy = false, automationsError = triggerErrorText(e, fallbackRes)) }
            }
        }
    }

    fun refresh() {
        val repo = boundAgents ?: return
        viewModelScope.launch { repo.refresh() }
        if (_uiState.value.readyMade.showing) loadReadyMade()
    }

    override fun retry() {
        val agents = boundAgents
        val skills = boundSkills
        if (agents != null) viewModelScope.launch { agents.load() }
        if (skills != null) viewModelScope.launch { skills.load() }
    }

    /** Settings > Skills Retry: loads the skills again and leaves the agent list alone. */
    override fun retrySkills() {
        val skills = boundSkills ?: return
        viewModelScope.launch { skills.load() }
    }

    companion object {
        private const val MAX_CONCURRENT_TRIGGER_FETCHES = 4
        private const val KEY_TAB = "agents_tab"
        private const val KEY_QUERY = "agents_query"
        private const val KEY_SORT = "agents_sort"
        private const val KEY_READY_MADE = "agents_ready_made"
        val AGENTS_REPOSITORY_KEY = object : CreationExtras.Key<AgentsRepository> {}
        val SKILLS_REPOSITORY_KEY = object : CreationExtras.Key<SkillsRepository> {}

        fun create(extras: CreationExtras): AgentsViewModel =
            AgentsViewModel(
                initialAgents = extras[AGENTS_REPOSITORY_KEY],
                initialSkills = extras[SKILLS_REPOSITORY_KEY],
                savedState = extras.savedStateOrNull(),
            )

        val Factory: ViewModelProvider.Factory =
            viewModelFactory {
                initializer { create(this) }
            }
    }
}
