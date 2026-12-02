package ai.duagenai.design.feature.artifacts

import kotlinx.coroutines.CancellationException

import ai.duagenai.design.data.ArtifactItem
import ai.duagenai.design.data.ArtifactVersionItem
import ai.duagenai.design.data.ArtifactsRepository
import ai.duagenai.design.data.ArtifactsUiState as ArtifactsLoadState
import ai.duagenai.design.data.SettingsStore
import ai.duagenai.design.data.WriteResult
import ai.duagenai.design.feature.Handle
import ai.duagenai.design.feature.savedStateOrNull
import ai.duagenai.design.screens.ArtifactFilter
import ai.duagenai.design.screens.ArtifactPane
import ai.duagenai.design.screens.ArtifactViewMode
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Artifacts list, pane, search, list/grid, bookmarks, delete/undo, revisions,
 * and the dock's Space-unread flag. Activity-scoped so the dock on every tab
 * can read [ArtifactsUiState.hasUnreadSpace]. [bind] follows Phase 1's
 * per-token repository rebuild.
 */
class ArtifactsViewModel(
    initialRepository: ArtifactsRepository? = null,
    private val settings: SettingsStore? = null,
    savedState: SavedStateHandle? = null,
) : ViewModel() {

    private val saved = Handle(savedState)
    private val _uiState = MutableStateFlow(
        ArtifactsUiState(
            searchQuery = saved.get<String>(KEY_QUERY).orEmpty(),
            filter = saved.get<String>(KEY_FILTER)?.let { name ->
                ArtifactFilter.entries.firstOrNull { it.name == name }
            } ?: ArtifactFilter.All,
            viewMode = saved.get<String>(KEY_VIEW)?.let { name ->
                ArtifactViewMode.entries.firstOrNull { it.name == name }
            } ?: ArtifactViewMode.List,
        ),
    )
    val uiState: StateFlow<ArtifactsUiState> = _uiState.asStateFlow()

    private val _events = Channel<ArtifactsUiEvent>(Channel.BUFFERED)
    val events: Flow<ArtifactsUiEvent> = _events.receiveAsFlow()

    private var bound: ArtifactsRepository? = null
    private var collectJob: Job? = null
    private var pendingRestore: ArtifactItem? = null
    private var pendingUndoFailedMessage: String = ""

    init {
        if (settings != null) {
            viewModelScope.launch {
                combine(settings.bookmarkedArtifacts, settings.seenArtifacts) { bookmarked, seen ->
                    bookmarked to seen
                }.collect { (bookmarked, seen) ->
                    _uiState.update {
                        val artifacts = it.artifacts
                        val all = bookmarkedIdsOf(artifacts, bookmarked)
                        it.copy(
                            bookmarkedIds = all,
                            localBookmarkedIds = bookmarked,
                            visibleArtifacts = visibleArtifacts(artifacts, it.searchQuery, it.filter, all),
                            seenIds = seen,
                            hasUnreadSpace = artifacts.any { item -> item.id !in seen },
                        )
                    }
                }
            }
        }
        initialRepository?.let { bind(it) }
    }

    fun bind(repository: ArtifactsRepository) {
        if (repository === bound) return
        bound = repository
        pendingRestore = null
        collectJob?.cancel()
        collectJob = viewModelScope.launch {
            combine(repository.state, repository.isRefreshing) { state, refreshing ->
                state to refreshing
            }.collect { (state, refreshing) ->
                val artifacts = (state as? ArtifactsLoadState.Loaded)?.artifacts.orEmpty()
                _uiState.update {
                    val bookmarked = bookmarkedIdsOf(artifacts, it.localBookmarkedIds)
                    it.copy(
                        loadState = state,
                        artifacts = artifacts,
                        bookmarkedIds = bookmarked,
                        visibleArtifacts = visibleArtifacts(artifacts, it.searchQuery, it.filter, bookmarked),
                        isRefreshing = refreshing,
                        hasUnreadSpace = artifacts.any { item -> item.id !in it.seenIds },
                    )
                }
            }
        }
    }

    fun setQuery(query: String) {
        saved[KEY_QUERY] = query
        _uiState.update {
            it.copy(
                searchQuery = query,
                visibleArtifacts = visibleArtifacts(it.artifacts, query, it.filter, it.bookmarkedIds),
            )
        }
    }

    fun setFilter(filter: ArtifactFilter) {
        saved[KEY_FILTER] = filter.name
        _uiState.update {
            it.copy(
                filter = filter,
                visibleArtifacts = visibleArtifacts(it.artifacts, it.searchQuery, filter, it.bookmarkedIds),
            )
        }
    }

    fun setViewMode(viewMode: ArtifactViewMode) {
        saved[KEY_VIEW] = viewMode.name
        _uiState.update { it.copy(viewMode = viewMode) }
    }

    fun selectPane(pane: ArtifactPane) {
        _uiState.update { it.copy(selectedPane = pane) }
    }

    fun refresh() {
        val repo = bound ?: return
        viewModelScope.launch { repo.refresh() }
    }

    fun retry() {
        val repo = bound ?: return
        viewModelScope.launch { repo.load() }
    }

    /**
     * Flips one artifact's bookmark. The server copy (`saved`, Artifacts v2) is
     * the source of truth; the device copy in SettingsStore is kept in step so a
     * bookmark made before v2 can also be removed. When the server refuses, the
     * device bookmark is still flipped and a snackbar says the sync failed.
     */
    fun toggleBookmark(id: String, syncFailedMessage: String = "") {
        val next = id !in _uiState.value.bookmarkedIds
        val repo = bound
        viewModelScope.launch {
            settings?.setArtifactBookmarked(id, next)
            if (repo == null) return@launch
            val result = repo.update(id, saved = next)
            if (result is WriteResult.Failure) {
                // No server copy (old server, in-memory demo): the device bookmark
                // is the whole feature, so update the visible set directly.
                if (settings == null) {
                    _uiState.update {
                        val local = if (next) it.localBookmarkedIds + id else it.localBookmarkedIds - id
                        val all = bookmarkedIdsOf(it.artifacts, local)
                        it.copy(
                            localBookmarkedIds = local,
                            bookmarkedIds = all,
                            visibleArtifacts = visibleArtifacts(it.artifacts, it.searchQuery, it.filter, all),
                        )
                    }
                }
                if (syncFailedMessage.isNotEmpty()) {
                    _events.send(ArtifactsUiEvent.ShowSnackbar(syncFailedMessage))
                }
            }
        }
    }

    /** Renames one artifact on the server. A refusal shows its message in a snackbar. */
    fun rename(id: String, title: String) {
        val repo = bound ?: return
        viewModelScope.launch {
            when (val result = repo.update(id, title = title)) {
                is WriteResult.Success -> Unit
                is WriteResult.Failure -> _events.send(ArtifactsUiEvent.ShowSnackbar(result.message, longDuration = true))
            }
        }
    }

    /** Marks every currently loaded artifact as seen (opening the Space tab). */
    fun markLoadedSeen() {
        val store = settings ?: return
        val ids = _uiState.value.artifacts.map { it.id }
        if (ids.isEmpty()) return
        viewModelScope.launch { store.markArtifactsSeen(ids) }
    }

    fun delete(item: ArtifactItem, deletedMessage: String, undoFailedMessage: String) {
        val repo = bound ?: return
        viewModelScope.launch {
            when (val result = repo.delete(item.id)) {
                is WriteResult.Success -> {
                    pendingRestore = item
                    pendingUndoFailedMessage = undoFailedMessage
                    _events.send(ArtifactsUiEvent.Deleted(deletedMessage))
                }
                is WriteResult.Failure -> {
                    _events.send(ArtifactsUiEvent.ShowSnackbar(result.message, longDuration = true))
                    repo.clearWriteError()
                }
            }
        }
    }

    fun undoDelete() {
        val repo = bound ?: return
        val item = pendingRestore ?: return
        pendingRestore = null
        val failed = pendingUndoFailedMessage
        viewModelScope.launch {
            val restored = repo.restore(item)
            if (restored is WriteResult.Failure && failed.isNotEmpty()) {
                _events.send(ArtifactsUiEvent.ShowSnackbar(failed, longDuration = true))
            }
        }
    }

    suspend fun fetchVersions(artifactId: String): List<ArtifactVersionItem> =
        bound?.fetchVersions(artifactId).orEmpty()

    suspend fun reviseArtifact(artifactId: String, instruction: String): Pair<ArtifactItem, ArtifactVersionItem>? =
        bound?.reviseArtifact(artifactId, instruction)

    /** The stored file's short-lived link, or null when it could not be fetched. */
    suspend fun fileUrl(artifactId: String): String? = try {
        bound?.fileUrl(artifactId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    companion object {
        private const val KEY_QUERY = "artifacts_query"
        private const val KEY_FILTER = "artifacts_filter"
        private const val KEY_VIEW = "artifacts_view"
        val REPOSITORY_KEY = object : CreationExtras.Key<ArtifactsRepository> {}
        val SETTINGS_KEY = object : CreationExtras.Key<SettingsStore> {}

        fun create(extras: CreationExtras): ArtifactsViewModel = ArtifactsViewModel(
            initialRepository = extras[REPOSITORY_KEY],
            settings = extras[SETTINGS_KEY],
            savedState = extras.savedStateOrNull(),
        )

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { create(this) }
        }
    }
}
