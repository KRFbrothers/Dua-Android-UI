package ai.duagenai.design.feature.artifacts.ui

import ai.duagenai.design.core.common.Handle
import ai.duagenai.design.core.common.savedStateOrNull
import ai.duagenai.design.core.data.ArtifactsRepository
import ai.duagenai.design.core.data.RemoteFilesDataSource
import ai.duagenai.design.core.data.SettingsStore
import ai.duagenai.design.core.data.WriteResult
import ai.duagenai.design.core.data.artifactTypeAndKindFromMime
import ai.duagenai.design.core.model.ArtifactItem
import ai.duagenai.design.core.model.ArtifactListQuery
import ai.duagenai.design.core.model.ArtifactVersionItem
import ai.duagenai.design.core.model.PagingState
import ai.duagenai.design.core.ui.SharedArtifacts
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ai.duagenai.design.core.data.ArtifactsUiState as ArtifactsLoadState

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
    private val filesDataSource: RemoteFilesDataSource = RemoteFilesDataSource(),
) : ViewModel(),
    SharedArtifacts {
    private val saved = Handle(savedState)
    private val _uiState =
        MutableStateFlow(
            ArtifactsUiState(
                searchQuery = saved.get<String>(KEY_QUERY).orEmpty(),
                filter =
                    saved.get<String>(KEY_FILTER)?.let { name ->
                        ArtifactFilter.entries.firstOrNull { it.name == name }
                    } ?: ArtifactFilter.All,
                viewMode =
                    saved.get<String>(KEY_VIEW)?.let { name ->
                        ArtifactViewMode.entries.firstOrNull { it.name == name }
                    } ?: ArtifactViewMode.List,
                sourceFilter =
                    saved.get<String>(KEY_SOURCE)?.let { name ->
                        ArtifactSourceFilter.entries.firstOrNull { it.name == name }
                    } ?: ArtifactSourceFilter.All,
            ),
        )
    override val uiState: StateFlow<ArtifactsUiState> = _uiState.asStateFlow()

    private val _events = Channel<ArtifactsUiEvent>(Channel.BUFFERED)
    val events: Flow<ArtifactsUiEvent> = _events.receiveAsFlow()

    private var bound: ArtifactsRepository? = null
    private var collectJob: Job? = null
    private var pendingRestore: ArtifactItem? = null
    private var pendingUndoFailedMessage: String = ""
    private var serverQueryJob: Job? = null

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
                            visibleArtifacts =
                                visibleArtifacts(
                                    artifacts,
                                    it.searchQuery,
                                    it.filter,
                                    all,
                                    it.sourceFilter,
                                ),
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
        // The saved search and filters become the server query before the first load.
        repository.setListQuery(listQueryOf(_uiState.value))
        collectJob =
            viewModelScope.launch {
                combine(
                    repository.state,
                    repository.isRefreshing,
                    repository.paging,
                    repository.pendingOpenId,
                ) { state, refreshing, paging, openId ->
                    BoundArtifacts(state, refreshing, paging, openId)
                }.collect { snapshot ->
                    val artifacts = (snapshot.state as? ArtifactsLoadState.Loaded)?.artifacts.orEmpty()
                    _uiState.update {
                        val bookmarked = bookmarkedIdsOf(artifacts, it.localBookmarkedIds)
                        it.copy(
                            loadState = snapshot.state,
                            artifacts = artifacts,
                            bookmarkedIds = bookmarked,
                            visibleArtifacts =
                                visibleArtifacts(
                                    artifacts,
                                    it.searchQuery,
                                    it.filter,
                                    bookmarked,
                                    it.sourceFilter,
                                ),
                            isRefreshing = snapshot.refreshing,
                            paging = snapshot.paging,
                            hasUnreadSpace = artifacts.any { item -> item.id !in it.seenIds },
                            openArtifactId = snapshot.openId,
                        )
                    }
                    if (snapshot.state is ArtifactsLoadState.Loaded) viewModelScope.launch { repository.loadPinned() }
                }
            }
    }

    /** The viewer has opened [id], so a later list refresh does not open it again. */
    fun consumeOpenArtifact(id: String) {
        bound?.consumePendingOpen(id)
    }

    /** Requests that the existing Space viewer open [id] after it is loaded. */
    override fun requestOpenArtifact(id: String) {
        bound?.requestOpen(id)
    }

    fun setQuery(query: String) {
        saved[KEY_QUERY] = query
        _uiState.update {
            it.copy(
                searchQuery = query,
                visibleArtifacts = visibleArtifacts(it.artifacts, query, it.filter, it.bookmarkedIds, it.sourceFilter),
            )
        }
        scheduleServerQuery(debounce = true)
    }

    fun setFilter(filter: ArtifactFilter) {
        saved[KEY_FILTER] = filter.name
        _uiState.update {
            it.copy(
                filter = filter,
                visibleArtifacts =
                    visibleArtifacts(
                        it.artifacts,
                        it.searchQuery,
                        filter,
                        it.bookmarkedIds,
                        it.sourceFilter,
                    ),
            )
        }
        scheduleServerQuery(debounce = false)
    }

    /** The Agent / User source filter. */
    fun setSourceFilter(sourceFilter: ArtifactSourceFilter) {
        saved[KEY_SOURCE] = sourceFilter.name
        _uiState.update {
            it.copy(
                sourceFilter = sourceFilter,
                visibleArtifacts =
                    visibleArtifacts(
                        it.artifacts,
                        it.searchQuery,
                        it.filter,
                        it.bookmarkedIds,
                        sourceFilter,
                    ),
            )
        }
        scheduleServerQuery(debounce = false)
    }

    /**
     * My Artifacts shows this same list, kept to what the agents made. The Canvases tab's own search
     * and filters are put aside first, and [closeMyArtifacts] brings them back.
     */
    fun openMyArtifacts() {
        if (saved.get<List<String>>(KEY_ASIDE) != null) return
        val state = _uiState.value
        saved[KEY_ASIDE] = arrayListOf(state.searchQuery, state.filter.name, state.sourceFilter.name)
        applyFilters("", ArtifactFilter.All, ArtifactSourceFilter.Agent)
    }

    /** Leaves My Artifacts; does nothing when it is not open. */
    fun closeMyArtifacts() {
        val (query, filter, source) = saved.get<List<String>>(KEY_ASIDE) ?: return
        saved.set<List<String>>(KEY_ASIDE, null)
        applyFilters(query, ArtifactFilter.valueOf(filter), ArtifactSourceFilter.valueOf(source))
    }

    private fun applyFilters(
        query: String,
        filter: ArtifactFilter,
        sourceFilter: ArtifactSourceFilter,
    ) {
        saved[KEY_QUERY] = query
        saved[KEY_FILTER] = filter.name
        saved[KEY_SOURCE] = sourceFilter.name
        _uiState.update {
            it.copy(
                searchQuery = query,
                filter = filter,
                sourceFilter = sourceFilter,
                visibleArtifacts = visibleArtifacts(it.artifacts, query, filter, it.bookmarkedIds, sourceFilter),
            )
        }
        scheduleServerQuery(debounce = false)
    }

    /** The bottom-of-list trigger and the Load more button: appends the next page. */
    fun loadMore() {
        val repo = bound ?: return
        viewModelScope.launch { repo.loadNextPage() }
    }

    /** The inline retry row under the loaded rows. */
    fun retryLoadMore() {
        val repo = bound ?: return
        viewModelScope.launch { repo.retryNextPage() }
    }

    /**
     * Pushes search and filters to the repository. A server-side source reloads
     * page 1 (search debounced by [SEARCH_DEBOUNCE_MS], and only from 2
     * characters); an in-memory source needs nothing, the local filter covers it.
     */
    private fun scheduleServerQuery(debounce: Boolean) {
        val repo = bound ?: return
        serverQueryJob?.cancel()
        serverQueryJob =
            viewModelScope.launch {
                if (debounce) delay(SEARCH_DEBOUNCE_MS)
                if (repo.setListQuery(listQueryOf(_uiState.value))) repo.refresh()
            }
    }

    private fun listQueryOf(state: ArtifactsUiState): ArtifactListQuery =
        ArtifactListQuery(
            q =
                state.searchQuery
                    .trim()
                    .takeIf { it.length >= 2 }
                    .orEmpty(),
            type = state.filter.kind,
            source = state.sourceFilter.serverValue,
            bookmarked = if (state.filter == ArtifactFilter.Saved) true else null,
        )

    fun setViewMode(viewMode: ArtifactViewMode) {
        saved[KEY_VIEW] = viewMode.name
        _uiState.update { it.copy(viewMode = viewMode) }
    }

    fun refresh() {
        val repo = bound ?: return
        viewModelScope.launch { repo.refresh() }
    }

    override fun retry() {
        val repo = bound ?: return
        viewModelScope.launch { repo.load() }
    }

    /**
     * Optimistic bookmark: the icon flips at once and the server stores it.
     *
     * A real failure (offline, 5xx) rolls the row back and shows [failedMessage].
     * A server that cannot store bookmarks (an older backend) keeps the bookmark
     * on this device and says so with [syncFailedMessage].
     */
    fun toggleBookmark(
        id: String,
        syncFailedMessage: String = "",
        failedMessage: String = "",
    ) {
        val next = id !in _uiState.value.bookmarkedIds
        val repo = bound
        viewModelScope.launch {
            if (repo == null) {
                setDeviceBookmark(id, next)
                return@launch
            }
            val wasOnDevice = id in _uiState.value.localBookmarkedIds
            // Removing: the device copy goes too, or the icon would stay on.
            if (!next && wasOnDevice) setDeviceBookmark(id, false)
            when (val result = repo.setBookmarked(id, next)) {
                is ArtifactsRepository.BookmarkResult.Saved -> {
                    Unit
                }

                is ArtifactsRepository.BookmarkResult.Unsupported -> {
                    setDeviceBookmark(id, next)
                    if (syncFailedMessage.isNotEmpty()) {
                        _events.send(ArtifactsUiEvent.ShowSnackbar(syncFailedMessage))
                    }
                }

                is ArtifactsRepository.BookmarkResult.Failed -> {
                    if (!next && wasOnDevice) setDeviceBookmark(id, true)
                    val message = failedMessage.ifEmpty { result.message }
                    _events.send(ArtifactsUiEvent.ShowSnackbar(message))
                }
            }
        }
    }

    /** A bookmark kept on this device: SettingsStore when there is one, else the screen state. */
    private suspend fun setDeviceBookmark(
        id: String,
        bookmarked: Boolean,
    ) {
        val store = settings
        if (store != null) {
            store.setArtifactBookmarked(id, bookmarked)
            return
        }
        _uiState.update {
            val local = if (bookmarked) it.localBookmarkedIds + id else it.localBookmarkedIds - id
            val all = bookmarkedIdsOf(it.artifacts, local)
            it.copy(
                localBookmarkedIds = local,
                bookmarkedIds = all,
                visibleArtifacts = visibleArtifacts(it.artifacts, it.searchQuery, it.filter, all, it.sourceFilter),
            )
        }
    }

    /** Renames one artifact on the server. A refusal shows its message in a snackbar. */
    fun rename(
        id: String,
        title: String,
    ) {
        val repo = bound ?: return
        viewModelScope.launch {
            when (val result = repo.patch(id, title = title)) {
                is WriteResult.Success -> {
                    Unit
                }

                is WriteResult.Failure -> {
                    _events
                        .send(ArtifactsUiEvent.ShowSnackbar(result.message, longDuration = true))
                }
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

    fun delete(
        item: ArtifactItem,
        deletedMessage: String,
        undoFailedMessage: String,
    ) {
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

    suspend fun reviseArtifact(
        artifactId: String,
        instruction: String,
    ): Pair<ArtifactItem, ArtifactVersionItem>? = bound?.reviseArtifact(artifactId, instruction)

    suspend fun editArtifact(
        artifactId: String,
        content: String,
    ): Pair<ArtifactItem, ArtifactVersionItem>? = bound?.editArtifact(artifactId, content)

    suspend fun restoreArtifactVersion(
        artifactId: String,
        versionId: String,
    ): Pair<ArtifactItem, ArtifactVersionItem>? = bound?.restoreArtifactVersion(artifactId, versionId)

    /** The stored file's short-lived link, or null when it could not be fetched. */
    suspend fun fileUrl(artifactId: String): String? =
        try {
            bound?.fileUrl(artifactId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }

    /** Uploads a local file up to 50 MB via `/api/files/sign` + signed PUT, then registers an artifact. */
    fun uploadFile(
        name: String,
        mimeType: String,
        sizeBytes: Long,
        bytesLoader: suspend () -> ByteArray?,
        tooLargeMessage: String,
        failureMessage: String,
        successMessage: String,
    ) {
        val repo = bound ?: return
        if (_uiState.value.isUploading) return
        if (sizeBytes > RemoteFilesDataSource.MAX_UPLOAD_BYTES) {
            viewModelScope.launch {
                _events.send(ArtifactsUiEvent.ShowSnackbar(tooLargeMessage, longDuration = true))
            }
            return
        }
        val cleanName = name.trim().ifBlank { "file" }.take(200)
        _uiState.update { it.copy(upload = ArtifactUpload(cleanName)) }
        viewModelScope.launch {
            try {
                val bytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { bytesLoader() }
                if (bytes == null || bytes.isEmpty()) {
                    _events.send(ArtifactsUiEvent.ShowSnackbar(failureMessage, longDuration = true))
                    return@launch
                }
                if (bytes.size.toLong() > RemoteFilesDataSource.MAX_UPLOAD_BYTES) {
                    _events.send(ArtifactsUiEvent.ShowSnackbar(tooLargeMessage, longDuration = true))
                    return@launch
                }
                val cleanMime = mimeType.trim().ifBlank { "application/octet-stream" }
                val signed = filesDataSource.signUpload(cleanName, cleanMime, bytes.size.toLong())
                filesDataSource.uploadSignedBytes(signed.uploadUrl, signed.headers, bytes) { sent ->
                    _uiState.update { it.copy(upload = it.upload?.copy(progress = sent)) }
                }
                val (typeLabel, kindLabel) = artifactTypeAndKindFromMime(signed.mimeType, cleanName)
                val item =
                    ArtifactItem(
                        id =
                            "art_" +
                                java.util.UUID
                                    .randomUUID()
                                    .toString()
                                    .replace("-", "")
                                    .take(24),
                        title = cleanName,
                        type = typeLabel,
                        timestamp = "Just now",
                        sizeBytes = bytes.size.toLong(),
                        kind = kindLabel,
                        filePath = signed.path,
                        mimeType = signed.mimeType,
                    )
                when (val result = repo.add(item)) {
                    is WriteResult.Success -> {
                        _events.send(ArtifactsUiEvent.ShowSnackbar(successMessage))
                    }

                    is WriteResult.Failure -> {
                        _events.send(
                            ArtifactsUiEvent
                                .ShowSnackbar(result.message.ifBlank { failureMessage }, longDuration = true),
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg =
                    (e as? ai.duagenai.design.core.network.ApiError)?.userMessage?.takeIf { it.isNotBlank() }
                        ?: failureMessage
                _events.send(ArtifactsUiEvent.ShowSnackbar(msg, longDuration = true))
            } finally {
                _uiState.update { it.copy(upload = null) }
            }
        }
    }

    companion object {
        private const val KEY_QUERY = "artifacts_query"
        private const val KEY_FILTER = "artifacts_filter"
        private const val KEY_VIEW = "artifacts_view"
        private const val KEY_SOURCE = "artifacts_source"

        /** The Canvases tab's search, type and source while My Artifacts is open. */
        private const val KEY_ASIDE = "artifacts_aside"

        /** How long typing must pause before the search goes to the server. */
        const val SEARCH_DEBOUNCE_MS: Long = 300L
        val REPOSITORY_KEY = object : CreationExtras.Key<ArtifactsRepository> {}
        val SETTINGS_KEY = object : CreationExtras.Key<SettingsStore> {}

        fun create(extras: CreationExtras): ArtifactsViewModel =
            ArtifactsViewModel(
                initialRepository = extras[REPOSITORY_KEY],
                settings = extras[SETTINGS_KEY],
                savedState = extras.savedStateOrNull(),
            )

        val Factory: ViewModelProvider.Factory =
            viewModelFactory {
                initializer { create(this) }
            }
    }
}

private data class BoundArtifacts(
    val state: ArtifactsLoadState,
    val refreshing: Boolean,
    val paging: PagingState,
    val openId: String?,
)
