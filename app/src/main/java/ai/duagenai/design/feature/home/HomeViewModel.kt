package ai.duagenai.design.feature.home

import ai.duagenai.design.data.AgentsRepository
import ai.duagenai.design.data.ConversationsRepository
import ai.duagenai.design.data.ConversationsUiState
import ai.duagenai.design.data.TokenStore
import ai.duagenai.design.screens.HomeMode
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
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
import ai.duagenai.design.feature.Handle
import ai.duagenai.design.feature.savedStateOrNull
import kotlinx.coroutines.launch

/**
 * Home's conversation list, refresh, and Dua/Agent mode. The drawer reads the
 * same instance (activity-scoped) so a mode change or a history retry cannot
 * disagree with Home.
 *
 * [bind] must be called with the host's current [ConversationsRepository]:
 * Phase 1 rebuilds that repository when the session token changes, and this
 * ViewModel must never keep the previous session's instance.
 */
class HomeViewModel(
    initialRepository: ConversationsRepository? = null,
    savedState: SavedStateHandle? = null,
) : ViewModel() {

    private val saved = Handle(savedState)
    private val _uiState = MutableStateFlow(
        HomeUiState(
            mode = saved.get<String>(KEY_MODE)?.let { name ->
                HomeMode.entries.firstOrNull { it.name == name }
            } ?: HomeMode.Dua,
            publicProfileOpen = saved.get<Boolean>(KEY_PROFILE) ?: false,
        ),
    )
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private var bound: ConversationsRepository? = null
    private var boundAgents: AgentsRepository? = null
    private var collectJob: Job? = null
    private var agentsRefreshJob: Job? = null
    private var conversationsRefreshing = false
    private var agentsRefreshing = false

    init {
        initialRepository?.let { bind(it) }
    }

    /**
     * Starts (or restarts) collecting [repository]. No-ops when it is already
     * the bound instance. Loads on every new bind so a sign-in shows that
     * session's rows, not the previous session's cache.
     */
    fun bind(repository: ConversationsRepository) {
        if (repository === bound) return
        bound = repository
        collectJob?.cancel()
        collectJob = viewModelScope.launch {
            combine(repository.state, repository.isRefreshing) { state, refreshing ->
                state to refreshing
            }.collect { (state, refreshing) ->
                _uiState.update {
                    it.copy(
                        conversationsState = state,
                        conversations = (state as? ConversationsUiState.Loaded)?.conversations.orEmpty(),
                        isRefreshing = refreshing.also { conversationsRefreshing = it } || agentsRefreshing,
                    )
                }
            }
        }
    }

    /**
     * Agent home's pull-to-refresh also reloads the agents roster (the previous
     * host behaviour). Bound separately so a token change swaps this too.
     */
    fun bindAgents(repository: AgentsRepository) {
        if (repository === boundAgents) return
        boundAgents = repository
        agentsRefreshJob?.cancel()
        agentsRefreshJob = viewModelScope.launch {
            repository.isRefreshing.collect { refreshing ->
                agentsRefreshing = refreshing
                _uiState.update { it.copy(isRefreshing = conversationsRefreshing || refreshing) }
            }
        }
    }

    fun setMode(mode: HomeMode) {
        saved[KEY_MODE] = mode.name
        _uiState.update { it.copy(mode = mode) }
    }

    fun setPublicProfileOpen(open: Boolean) {
        saved[KEY_PROFILE] = open
        _uiState.update { it.copy(publicProfileOpen = open) }
    }

    fun refresh() {
        val repo = bound
        val agents = boundAgents
        if (repo != null) viewModelScope.launch { repo.refresh() }
        if (agents != null) viewModelScope.launch { agents.refresh() }
    }

    fun retry() {
        val repo = bound ?: return
        viewModelScope.launch { repo.load() }
    }

    companion object {
        private const val KEY_MODE = "home_mode"
        private const val KEY_PROFILE = "home_public_profile"
        val REPOSITORY_KEY = object : CreationExtras.Key<ConversationsRepository> {}

        fun create(extras: CreationExtras): HomeViewModel = HomeViewModel(
            initialRepository = extras[REPOSITORY_KEY],
            savedState = extras.savedStateOrNull(),
        )

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { create(this) }
        }
    }
}
