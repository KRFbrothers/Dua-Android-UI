package ai.duagenai.design.feature.agents

import ai.duagenai.design.data.AgentsRepository
import ai.duagenai.design.data.AgentsUiState as AgentsLoadState
import ai.duagenai.design.data.SkillsRepository
import ai.duagenai.design.data.SkillsUiState
import ai.duagenai.design.feature.Handle
import ai.duagenai.design.feature.savedStateOrNull
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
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
) : ViewModel() {

    private val saved = Handle(savedState)
    private val _uiState = MutableStateFlow(
        AgentsUiState(
            selectedTab = saved.get<String>(KEY_TAB)?.let { name ->
                AgentsTab.entries.firstOrNull { it.name == name }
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

    init {
        initialAgents?.let { bindAgents(it) }
        initialSkills?.let { bindSkills(it) }
    }

    fun bindAgents(repository: AgentsRepository) {
        if (repository === boundAgents) return
        boundAgents = repository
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
