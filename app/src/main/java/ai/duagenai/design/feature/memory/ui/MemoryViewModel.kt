package ai.duagenai.design.feature.memory.ui

import ai.duagenai.design.core.common.Handle
import ai.duagenai.design.core.common.savedStateOrNull
import ai.duagenai.design.core.data.MemoryRepository
import ai.duagenai.design.core.data.WriteResult
import ai.duagenai.design.core.model.MemoryItem
import ai.duagenai.design.core.model.MemoryListQuery
import ai.duagenai.design.core.model.MemoryReorganizeResult
import ai.duagenai.design.core.ui.FailureCause
import ai.duagenai.design.core.ui.SharedMemory
import ai.duagenai.design.core.ui.classifyFailureMessage
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import ai.duagenai.design.core.data.MemoryUiState as MemoryLoadState

/**
 * Memory list, search/category filter, refresh, and create/delete/undo.
 * [bind] follows Phase 1's per-token repository rebuild.
 */
class MemoryViewModel(
    initialRepository: MemoryRepository? = null,
    savedState: SavedStateHandle? = null,
) : ViewModel(),
    SharedMemory {
    private val saved = Handle(savedState)
    private val _uiState =
        MutableStateFlow(
            MemoryUiState(
                searchQuery = saved.get<String>(KEY_QUERY).orEmpty(),
                category =
                    saved.get<String>(KEY_CATEGORY)?.let { name ->
                        MemoryCategory.entries.firstOrNull { it.name == name }
                    } ?: MemoryCategory.All,
                topic = saved.get<String>(KEY_TOPIC),
                tag = saved.get<String>(KEY_TAG),
                sortByUpdates = saved.get<Boolean>(KEY_UPDATES) ?: false,
                openPageId = saved.get<String>(KEY_PAGE),
            ),
        )
    override val uiState: StateFlow<MemoryUiState> = _uiState.asStateFlow()

    private val _events = Channel<MemoryUiEvent>(Channel.BUFFERED)
    val events: Flow<MemoryUiEvent> = _events.receiveAsFlow()

    private var bound: MemoryRepository? = null
    private var collectJob: Job? = null
    private var pendingRestore: MemoryItem? = null
    private var serverQueryJob: Job? = null
    private val pageEdits = Mutex()
    private var pendingRetryMutation: (() -> Unit)? = null
    private var pendingFailureSnackbar: Boolean = false

    /** Categorized cause of the current [MemoryLoadState.Error], or null when not in error. */
    val loadFailureCause: FailureCause?
        get() =
            (_uiState.value.loadState as? MemoryLoadState.Error)?.let { error ->
                classifyFailureMessage(error.message, retryable = error.retryable)
            }

    /** Categorized cause of the last failed memory mutation, cleared on the next success. */
    var lastFailureCause: FailureCause? = null
        private set

    /** True when the last failed mutation can be retried by an explicit user tap. */
    val canRetryLastMutation: Boolean
        get() = pendingRetryMutation != null

    /** Consumes the pending failure-snackbar flag so [MemoryRoute] attaches Retry only to failures. */
    fun consumeMutationFailureSnackbar(): Boolean {
        val pending = pendingFailureSnackbar
        pendingFailureSnackbar = false
        return pending
    }

    /** Re-runs the last retryable failed mutation after an explicit user tap on Retry. */
    fun retryLastMutation() {
        val retry = pendingRetryMutation ?: return
        pendingRetryMutation = null
        retry()
    }

    init {
        initialRepository?.let { bind(it) }
    }

    fun bind(repository: MemoryRepository) {
        if (repository === bound) return
        bound = repository
        pendingRestore = null
        clearMutationFailure()
        collectJob?.cancel()
        repository.setListQuery(listQueryOf(_uiState.value))
        collectJob =
            viewModelScope.launch {
                combine(
                    repository.state,
                    repository.isRefreshing,
                    repository.paging,
                    repository.unreadCount,
                    repository.topics,
                ) { state, refreshing, paging, unread, serverTopics ->
                    MemoryRepoSnapshot(state, refreshing, paging, unread, serverTopics)
                }.collect { (state, refreshing, paging, unread, serverTopics) ->
                    val memories = (state as? MemoryLoadState.Loaded)?.memories.orEmpty()
                    val topicBefore = _uiState.value.topic
                    _uiState.update {
                        // The server's GET /api/memories/topics counts every memory, not only the
                        // loaded page; a source without it (in-memory) counts the loaded rows.
                        val topics =
                            serverTopics?.map { (topic, count) -> MemoryTopicCount(topic, count) }
                                ?: memoryTopics(memories)
                        // A topic chip whose last memory is gone turns itself off rather than hiding everything.
                        val topic =
                            it.topic?.takeIf { selected ->
                                state !is MemoryLoadState.Loaded || topics.any { t -> t.topic == selected }
                            }
                        val tags = availableMemoryTags(memories)
                        val tag = it.tag?.takeIf { selected -> state !is MemoryLoadState.Loaded || selected in tags }
                        it.copy(
                            loadState = state,
                            memories = memories,
                            topics = topics,
                            topic = topic,
                            availableTags = tags,
                            tag = tag,
                            visibleMemories =
                                visibleMemories(
                                    memories,
                                    it.searchQuery,
                                    it.category,
                                    topic,
                                    tag,
                                    it.sortByUpdates,
                                ),
                            isRefreshing = refreshing,
                            paging = paging,
                            unreadCount = unread,
                        )
                    }
                    if (topicBefore != null && _uiState.value.topic == null) {
                        // The chip turned itself off: the server filter goes too.
                        saved.set<String>(KEY_TOPIC, null)
                        reloadForListQuery()
                    }
                }
            }
        viewModelScope.launch { repository.loadTopics() }
    }

    /** Page 1 again when the server-side query changed (topic chip, or a chip that turned off). */
    private fun reloadForListQuery() {
        val repo = bound ?: return
        viewModelScope.launch {
            if (repo.setListQuery(listQueryOf(_uiState.value))) repo.refresh()
        }
    }

    override fun setQuery(query: String) {
        saved[KEY_QUERY] = query
        _uiState.update {
            it.copy(
                searchQuery = query,
                visibleMemories = visibleMemories(it.memories, query, it.category, it.topic, it.tag, it.sortByUpdates),
            )
        }
        scheduleServerQuery()
    }

    /** The bottom-of-list trigger and the Load more button: appends the next page. */
    fun loadMore() {
        val repo = bound ?: return
        viewModelScope.launch { repo.loadNextPage() }
    }

    /** The inline retry row under the loaded rows. */
    override fun retryLoadMore() {
        val repo = bound ?: return
        viewModelScope.launch { repo.retryNextPage() }
    }

    /**
     * Opening a memory: clears its NEW badge and the unread count at once. A
     * failure rolls both back (in the repository) and shows [failedMessage], or
     * the error's own message when none is given.
     */
    fun markRead(
        id: String,
        failedMessage: String = "",
    ) {
        val repo = bound ?: return
        viewModelScope.launch {
            val result = repo.markRead(id)
            if (result is WriteResult.Failure) {
                recordMutationFailure(result.message) { markRead(id, failedMessage) }
                _events.send(MemoryUiEvent.ShowSnackbar(failedMessage.ifEmpty { result.message }))
            }
        }
    }

    /** The Memory header's "Mark all memories read". A failure rolls back and shows a snackbar. */
    fun markAllRead(failedMessage: String = "") {
        val repo = bound ?: return
        viewModelScope.launch {
            val result = repo.markAllRead()
            if (result is WriteResult.Failure) {
                recordMutationFailure(result.message) { markAllRead(failedMessage) }
                _events.send(MemoryUiEvent.ShowSnackbar(failedMessage.ifEmpty { result.message }))
            } else {
                clearMutationFailure()
            }
        }
    }

    /** Debounced server search from 2 characters; an in-memory source needs no reload. */
    private fun scheduleServerQuery() {
        val repo = bound ?: return
        serverQueryJob?.cancel()
        serverQueryJob =
            viewModelScope.launch {
                delay(SEARCH_DEBOUNCE_MS)
                if (repo.setListQuery(listQueryOf(_uiState.value))) repo.refresh()
            }
    }

    private fun listQueryOf(state: MemoryUiState): MemoryListQuery =
        MemoryListQuery(
            q =
                state.searchQuery
                    .trim()
                    .takeIf { it.length >= 2 }
                    .orEmpty(),
            topic = state.topic?.takeIf { it.isNotBlank() },
        )

    fun setCategory(category: MemoryCategory) {
        saved[KEY_CATEGORY] = category.name
        _uiState.update {
            it.copy(
                category = category,
                visibleMemories =
                    visibleMemories(
                        it.memories,
                        it.searchQuery,
                        category,
                        it.topic,
                        it.tag,
                        it.sortByUpdates,
                    ),
            )
        }
    }

    /**
     * Turns a topic chip on, or every topic back on with null. A server source
     * reloads page 1 with `?topic=`, so the list (and Load more) covers every
     * memory of that topic, not only the rows already loaded.
     */
    override fun setTopic(topic: String?) {
        saved[KEY_TOPIC] = topic
        _uiState.update {
            it.copy(
                topic = topic,
                visibleMemories =
                    visibleMemories(
                        it.memories,
                        it.searchQuery,
                        it.category,
                        topic,
                        it.tag,
                        it.sortByUpdates,
                    ),
            )
        }
        reloadForListQuery()
    }

    /** Turns a tag chip on, or clears it with null. */
    fun setTag(tag: String?) {
        saved[KEY_TAG] = tag
        _uiState.update {
            it.copy(
                tag = tag,
                visibleMemories =
                    visibleMemories(
                        it.memories,
                        it.searchQuery,
                        it.category,
                        it.topic,
                        tag,
                        it.sortByUpdates,
                    ),
            )
        }
    }

    /** Toggles chronological Updates sorting across visible memories. */
    fun setSortByUpdates(sortByUpdates: Boolean) {
        saved[KEY_UPDATES] = sortByUpdates
        _uiState.update {
            it.copy(
                sortByUpdates = sortByUpdates,
                visibleMemories =
                    visibleMemories(
                        it.memories,
                        it.searchQuery,
                        it.category,
                        it.topic,
                        it.tag,
                        sortByUpdates,
                    ),
            )
        }
    }

    /** Opens the page editor for [id]; [markReadFailed] is the snackbar if marking it read fails. */
    override fun openPage(
        id: String,
        markReadFailed: String,
    ) {
        saved[KEY_PAGE] = id
        _uiState.update { it.copy(openPageId = id) }
        markRead(id, markReadFailed)
    }

    /** Closes the page editor without saving. */
    fun closePage() {
        saved.set<String>(KEY_PAGE, null)
        _uiState.update { it.copy(openPageId = null, pageSaving = false, historyOpen = false, history = emptyList()) }
    }

    /** Shows the edit history of page [id] in place of the editor and loads it. */
    fun openHistory(id: String) {
        val repo = bound ?: return
        _uiState.update { it.copy(historyOpen = true, historyLoading = true, history = emptyList()) }
        viewModelScope.launch {
            val (versions, result) = repo.versions(id)
            _uiState.update { it.copy(historyLoading = false, history = versions.orEmpty()) }
            if (result is WriteResult.Failure) {
                recordMutationFailure(result.message) { openHistory(id) }
                _events
                    .send(MemoryUiEvent.ShowSnackbar(result.message, longDuration = true))
            } else {
                clearMutationFailure()
            }
        }
    }

    /** Back from the history to the page editor. */
    fun closeHistory() {
        _uiState.update { it.copy(historyOpen = false, historyLoading = false, history = emptyList()) }
    }

    /**
     * Puts version [versionId] back on page [id]. Success closes the page like Save does and shows
     * [restoredMessage]; the replaced page becomes the newest version, so this can be undone the same
     * way. A failure keeps the history open and shows the reason.
     */
    fun restoreVersion(
        id: String,
        versionId: Long,
        restoredMessage: String,
    ) {
        val repo = bound ?: return
        if (_uiState.value.restoring) return
        _uiState.update { it.copy(restoring = true) }
        viewModelScope.launch {
            when (val result = repo.restoreVersion(id, versionId)) {
                is WriteResult.Success -> {
                    clearMutationFailure()
                    saved.set<String>(KEY_PAGE, null)
                    _uiState.update {
                        it.copy(restoring = false, openPageId = null, historyOpen = false, history = emptyList())
                    }
                    _events.send(MemoryUiEvent.ShowSnackbar(restoredMessage))
                }

                is WriteResult.Failure -> {
                    _uiState.update { it.copy(restoring = false) }
                    recordMutationFailure(result.message) { restoreVersion(id, versionId, restoredMessage) }
                    _events.send(MemoryUiEvent.ShowSnackbar(result.message, longDuration = true))
                }
            }
        }
    }

    /**
     * Saves the open page. Success closes the editor and shows [savedMessage]; a failure keeps the
     * editor open (nothing typed is lost) and shows the reason.
     */
    fun savePage(
        id: String,
        body: String,
        tags: List<String>,
        topic: String,
        savedMessage: String,
    ) {
        val repo = bound ?: return
        if (_uiState.value.pageSaving) return
        _uiState.update { it.copy(pageSaving = true) }
        viewModelScope.launch {
            when (val result = repo.updatePage(id, body = body, tags = tags, topic = topic)) {
                is WriteResult.Success -> {
                    clearMutationFailure()
                    saved.set<String>(KEY_PAGE, null)
                    _uiState.update { it.copy(openPageId = null, pageSaving = false) }
                    _events.send(MemoryUiEvent.ShowSnackbar(savedMessage))
                    // A page edit can change its topic, so the chip counts follow.
                    repo.loadTopics()
                }

                is WriteResult.Failure -> {
                    _uiState.update { it.copy(pageSaving = false) }
                    recordMutationFailure(result.message) { savePage(id, body, tags, topic, savedMessage) }
                    _events.send(MemoryUiEvent.ShowSnackbar(result.message, longDuration = true))
                }
            }
        }
    }

    /**
     * Saves one small change to page [id]'s body, such as a ticked next action. [edit] gets the page
     * as last stored and returns the new body, or null when the change no longer fits it. Edits run
     * one after another, so two quick ticks both stay. [onFinished] gets null once saved, else the
     * reason: [changedMessage] or the server's.
     */
    override fun editPageBody(
        id: String,
        changedMessage: String,
        edit: (MemoryItem) -> String?,
        onFinished: (String?) -> Unit,
    ) {
        val repo = bound ?: return onFinished(changedMessage)
        viewModelScope.launch {
            val error =
                pageEdits.withLock {
                    val page = (repo.state.value as? MemoryLoadState.Loaded)?.memories?.firstOrNull { it.id == id }
                    when (val body = page?.let(edit)) {
                        null -> changedMessage
                        else -> (repo.updatePage(id, body = body) as? WriteResult.Failure)?.message
                    }
                }
            onFinished(error)
        }
    }

    /**
     * Runs one reorganize pass. Success reloads the list and shows [doneMessage] for what the pass
     * did; a failure shows the reason. A second tap while it runs does nothing.
     */
    fun reorganize(doneMessage: (MemoryReorganizeResult) -> String) {
        val repo = bound ?: return
        if (_uiState.value.reorganizing) return
        _uiState.update { it.copy(reorganizing = true) }
        viewModelScope.launch {
            val (result, write) =
                try {
                    repo.reorganize()
                } finally {
                    _uiState.update { it.copy(reorganizing = false) }
                }
            when (write) {
                is WriteResult.Success -> {
                    clearMutationFailure()
                    _events.send(MemoryUiEvent.ShowSnackbar(doneMessage(result ?: MemoryReorganizeResult())))
                    // Reorganize renames and assigns topics.
                    repo.loadTopics()
                }

                is WriteResult.Failure -> {
                    recordMutationFailure(write.message) { reorganize(doneMessage) }
                    _events.send(MemoryUiEvent.ShowSnackbar(write.message, longDuration = true))
                }
            }
        }
    }

    fun refresh() {
        val repo = bound ?: return
        viewModelScope.launch {
            repo.refresh()
            repo.loadTopics()
        }
    }

    override fun retry() {
        val repo = bound ?: return
        viewModelScope.launch {
            repo.load()
            repo.loadTopics()
        }
    }

    /** Adds a memory (no create form on the screen today; used by tests and callers). */
    fun add(item: MemoryItem) {
        val repo = bound ?: return
        viewModelScope.launch { repo.add(item) }
    }

    /** Clears the inline creation error when the create sheet is dismissed or reopened. */
    fun clearCreatePageError() {
        if (_uiState.value.createPageError != null) {
            _uiState.update { it.copy(createPageError = null) }
        }
    }

    /** Creates a new memory page (`POST /api/memories`) from the Memory screen `+` dialog. */
    fun createPage(
        title: String,
        topic: String,
        body: String,
        failureMessage: String,
    ) {
        val repo = bound ?: return
        if (_uiState.value.creatingPage) return
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return
        val item =
            MemoryItem(
                id =
                    "mem_" +
                        java.util.UUID
                            .randomUUID()
                            .toString()
                            .replace("-", "")
                            .take(20),
                title = cleanTitle,
                summary =
                    body
                        .trim()
                        .lineSequence()
                        .firstOrNull()
                        .orEmpty()
                        .take(120)
                        .ifBlank { cleanTitle },
                timestamp = "",
                category = "Note",
                body = body.trim(),
                topic = topic.trim(),
                createdAtMs = System.currentTimeMillis(),
            )
        _uiState.update { it.copy(creatingPage = true, createPageError = null) }
        viewModelScope.launch {
            val result =
                try {
                    repo.add(item)
                } finally {
                    _uiState.update { it.copy(creatingPage = false) }
                }
            when (result) {
                is WriteResult.Success -> {
                    _uiState.update {
                        it.copy(
                            createPageError = null,
                            createPageSuccessToken = it.createPageSuccessToken + 1,
                        )
                    }
                    val created = (repo.state.value as? MemoryLoadState.Loaded)?.memories?.firstOrNull()
                    if (created != null) openPage(created.id)
                }

                is WriteResult.Failure -> {
                    val message = result.message.ifBlank { failureMessage }
                    _uiState.update { it.copy(createPageError = message) }
                }
            }
        }
    }

    /**
     * Deletes [item] after the screen's confirmation dialog. A success emits
     * [MemoryUiEvent.Deleted] so the route can offer Undo; a failure emits a
     * snackbar and no undo.
     */
    fun delete(
        item: MemoryItem,
        deletedMessage: String,
        undoFailedMessage: String,
    ) {
        val repo = bound ?: return
        viewModelScope.launch {
            when (val result = repo.delete(item.id)) {
                is WriteResult.Success -> {
                    clearMutationFailure()
                    pendingRestore = item
                    pendingUndoFailedMessage = undoFailedMessage
                    _events.send(MemoryUiEvent.Deleted(deletedMessage))
                    repo.loadTopics()
                }

                is WriteResult.Failure -> {
                    recordMutationFailure(result.message) { delete(item, deletedMessage, undoFailedMessage) }
                    _events.send(MemoryUiEvent.ShowSnackbar(result.message, longDuration = true))
                    repo.clearWriteError()
                }
            }
        }
    }

    /**
     * Marks [item] forgotten after confirmation ("Dua ye bhool jayega"). No Undo
     * snackbar is offered because Forget suppresses re-extraction as well.
     */
    fun forget(
        item: MemoryItem,
        forgottenMessage: String,
        failedMessage: String,
    ) {
        val repo = bound ?: return
        viewModelScope.launch {
            when (val result = repo.forget(item.id)) {
                is WriteResult.Success -> {
                    clearMutationFailure()
                    if (pendingRestore?.id == item.id) pendingRestore = null
                    _events.send(MemoryUiEvent.ShowSnackbar(forgottenMessage))
                    repo.loadTopics()
                }

                is WriteResult.Failure -> {
                    recordMutationFailure(result.message.ifBlank { failedMessage }) {
                        forget(item, forgottenMessage, failedMessage)
                    }
                    _events
                        .send(MemoryUiEvent.ShowSnackbar(result.message.ifBlank { failedMessage }, longDuration = true))
                    repo.clearWriteError()
                }
            }
        }
    }

    private var pendingUndoFailedMessage: String = ""

    /** Restores the last successfully deleted item, if any. */
    fun undoDelete() {
        val repo = bound ?: return
        val item = pendingRestore ?: return
        pendingRestore = null
        val failed = pendingUndoFailedMessage
        viewModelScope.launch {
            val restored = repo.restore(item)
            if (restored is WriteResult.Failure && failed.isNotEmpty()) {
                recordMutationFailure(restored.message.ifBlank { failed }) {
                    pendingRestore = item
                    pendingUndoFailedMessage = failed
                    undoDelete()
                }
                _events.send(MemoryUiEvent.ShowSnackbar(failed, longDuration = true))
            } else if (restored is WriteResult.Success) {
                clearMutationFailure()
            }
        }
    }

    fun showSnackbar(message: String) {
        pendingFailureSnackbar = false
        _events.trySend(MemoryUiEvent.ShowSnackbar(message))
    }

    private fun recordMutationFailure(
        message: String,
        retryAction: (() -> Unit)?,
    ) {
        val cause = classifyFailureMessage(message)
        lastFailureCause = cause
        pendingRetryMutation = if (cause.retryable) retryAction else null
        pendingFailureSnackbar = true
    }

    private fun clearMutationFailure() {
        lastFailureCause = null
        pendingRetryMutation = null
        pendingFailureSnackbar = false
    }

    companion object {
        private const val KEY_QUERY = "memory_query"
        private const val KEY_CATEGORY = "memory_category"
        private const val KEY_TOPIC = "memory_topic"
        private const val KEY_TAG = "memory_tag"
        private const val KEY_UPDATES = "memory_updates"
        private const val KEY_PAGE = "memory_open_page"

        /** How long typing must pause before the search goes to the server. */
        const val SEARCH_DEBOUNCE_MS: Long = 300L
        val REPOSITORY_KEY = object : CreationExtras.Key<MemoryRepository> {}

        fun create(extras: CreationExtras): MemoryViewModel =
            MemoryViewModel(
                initialRepository = extras[REPOSITORY_KEY],
                savedState = extras.savedStateOrNull(),
            )

        val Factory: ViewModelProvider.Factory =
            viewModelFactory {
                initializer { create(this) }
            }
    }
}

/** One emission of the repository flows the Memory tab follows. */
private data class MemoryRepoSnapshot(
    val state: MemoryLoadState,
    val refreshing: Boolean,
    val paging: ai.duagenai.design.core.model.PagingState,
    val unread: Int,
    val serverTopics: List<Pair<String, Int>>?,
)
