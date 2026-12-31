package ai.duagenai.design.feature.home.ui

import ai.duagenai.design.core.common.Handle
import ai.duagenai.design.core.common.savedStateOrNull
import ai.duagenai.design.core.data.AgentsRepository
import ai.duagenai.design.core.data.AgentsUiState
import ai.duagenai.design.core.data.ConversationsRepository
import ai.duagenai.design.core.data.ConversationsUiState
import ai.duagenai.design.core.data.WriteResult
import ai.duagenai.design.core.model.ConversationItem
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.ui.SharedConversations
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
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
) : ViewModel(),
    SharedConversations {
    private val saved = Handle(savedState)
    private val _uiState =
        MutableStateFlow(
            HomeUiState(
                mode =
                    saved.get<String>(KEY_MODE)?.let { name ->
                        HomeMode.entries.firstOrNull { it.name == name }
                    } ?: HomeMode.Dua,
                searchQuery = saved.get<String>(KEY_QUERY).orEmpty(),
            ),
        )
    override val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val _events = Channel<String>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private var bound: ConversationsRepository? = null
    private var boundAgents: AgentsRepository? = null
    private var collectJob: Job? = null
    private var agentsRefreshJob: Job? = null
    private var searchJob: Job? = null
    private var remoteSearchQuery: String = ""
    private var remoteSearchResults: List<ConversationItem> = emptyList()
    private var conversationsRefreshing = false
    private var agentsRefreshing = false

    init {
        initialRepository?.let { bind(it) }
    }

    private fun mergedConversations(
        base: List<ConversationItem>,
        query: String,
    ): List<ConversationItem> {
        val needle = query.trim()
        if (needle.isEmpty() || remoteSearchQuery != needle || remoteSearchResults.isEmpty()) return base
        val seen = base.mapTo(HashSet()) { it.id }
        val extras = remoteSearchResults.filter { it.id !in seen }
        return if (extras.isEmpty()) base else base + extras
    }

    /**
     * Starts (or restarts) collecting [repository]. No-ops when it is already
     * the bound instance. Loads on every new bind so a sign-in shows that
     * session's rows, not the previous session's cache.
     */
    fun bind(repository: ConversationsRepository) {
        if (repository === bound) return
        bound = repository
        remoteSearchQuery = ""
        remoteSearchResults = emptyList()
        searchJob?.cancel()
        collectJob?.cancel()
        collectJob =
            viewModelScope.launch {
                combine(repository.state, repository.isRefreshing) { state, refreshing ->
                    state to refreshing
                }.collect { (state, refreshing) ->
                    val conversations = (state as? ConversationsUiState.Loaded)?.conversations.orEmpty()
                    _uiState.update {
                        val pool = mergedConversations(conversations, it.searchQuery)
                        it.copy(
                            conversationsState = state,
                            conversations = conversations,
                            visibleConversations = visibleHomeConversations(pool, it.searchQuery, it.agents),
                            isRefreshing = refreshing.also { conversationsRefreshing = it } || agentsRefreshing,
                        )
                    }
                }
            }
    }

    /**
     * The owner's agents: their names and faces are on the chats, and pull-to-refresh reloads
     * them too. Bound separately so a token change swaps this too.
     */
    fun bindAgents(repository: AgentsRepository) {
        if (repository === boundAgents) return
        boundAgents = repository
        // Another session's agents must not name this one's chats.
        _uiState.update { it.copy(agents = emptyList()) }
        agentsRefreshJob?.cancel()
        agentsRefreshJob =
            viewModelScope.launch {
                combine(repository.state, repository.isRefreshing) { state, refreshing ->
                    state to refreshing
                }.collect { (state, refreshing) ->
                    agentsRefreshing = refreshing
                    _uiState.update {
                        val agents =
                            when (state) {
                                is AgentsUiState.Loaded -> state.agents

                                // A failed or running reload keeps the names already shown.
                                else -> it.agents
                            }
                        val pool = mergedConversations(it.conversations, it.searchQuery)
                        it.copy(
                            agents = agents,
                            visibleConversations = visibleHomeConversations(pool, it.searchQuery, agents),
                            isRefreshing = conversationsRefreshing || refreshing,
                        )
                    }
                }
            }
    }

    fun setMode(mode: HomeMode) {
        saved[KEY_MODE] = mode.name
        _uiState.update { it.copy(mode = mode) }
    }

    fun setSearchQuery(query: String) {
        saved[KEY_QUERY] = query
        val needle = query.trim()
        if (needle.isEmpty()) {
            remoteSearchQuery = ""
            remoteSearchResults = emptyList()
        }
        _uiState.update {
            val pool = mergedConversations(it.conversations, query)
            it.copy(
                searchQuery = query,
                visibleConversations = visibleHomeConversations(pool, query, it.agents),
            )
        }
        searchJob?.cancel()
        val repo = bound ?: return
        if (needle.isEmpty()) return
        searchJob =
            viewModelScope.launch {
                delay(SEARCH_DEBOUNCE_MS)
                val remote =
                    try {
                        repo.filter(needle)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        return@launch
                    }
                if (_uiState.value.searchQuery.trim() != needle) return@launch
                remoteSearchQuery = needle
                remoteSearchResults = remote
                _uiState.update {
                    val pool = mergedConversations(it.conversations, it.searchQuery)
                    it.copy(visibleConversations = visibleHomeConversations(pool, it.searchQuery, it.agents))
                }
            }
    }

    /** Chats the server finds for [query], for Chat history; empty when it cannot be asked. */
    suspend fun searchServer(query: String): List<ConversationItem> {
        val repo = bound ?: return emptyList()
        return try {
            repo.filter(query)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun refresh() {
        val repo = bound
        val agents = boundAgents
        if (repo != null) viewModelScope.launch { repo.refresh() }
        if (agents != null) viewModelScope.launch { agents.refresh() }
    }

    override fun retry() {
        val repo = bound ?: return
        viewModelScope.launch { repo.load() }
    }

    fun togglePin(
        item: ConversationItem,
        failureMessage: String,
    ) {
        val repo = bound ?: return
        viewModelScope.launch {
            if (repo.togglePin(item.id, !item.pinned) is WriteResult.Failure) {
                _events.trySend(failureMessage)
            }
        }
    }

    fun deleteConversation(
        item: ConversationItem,
        failureMessage: String,
        onDeleted: () -> Unit = {},
    ) {
        val repo = bound ?: return
        viewModelScope.launch {
            if (repo.delete(item.id) is WriteResult.Failure) {
                _events.trySend(failureMessage)
            } else {
                onDeleted()
            }
        }
    }

    fun renameConversation(
        item: ConversationItem,
        newTitle: String,
        failureMessage: String,
    ) {
        val clean = conversationRenameTitle(newTitle, item.title) ?: return
        val repo = bound ?: return
        viewModelScope.launch {
            try {
                val updated = repo.rename(item.id, clean)
                if (remoteSearchResults.isNotEmpty()) {
                    remoteSearchResults =
                        remoteSearchResults.map {
                            if (it.id == item.id) it.copy(title = updated.title) else it
                        }
                    _uiState.update {
                        val pool = mergedConversations(it.conversations, it.searchQuery)
                        it.copy(visibleConversations = visibleHomeConversations(pool, it.searchQuery, it.agents))
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val message = (e as? ApiError)?.userMessage?.takeIf { it.isNotBlank() } ?: failureMessage
                _events.trySend(message)
            }
        }
    }

    companion object {
        private const val KEY_MODE = "home_mode"
        private const val KEY_QUERY = "home_search_query"
        private const val SEARCH_DEBOUNCE_MS = 300L
        val REPOSITORY_KEY = object : CreationExtras.Key<ConversationsRepository> {}

        fun create(extras: CreationExtras): HomeViewModel =
            HomeViewModel(
                initialRepository = extras[REPOSITORY_KEY],
                savedState = extras.savedStateOrNull(),
            )

        val Factory: ViewModelProvider.Factory =
            viewModelFactory {
                initializer { create(this) }
            }
    }
}
