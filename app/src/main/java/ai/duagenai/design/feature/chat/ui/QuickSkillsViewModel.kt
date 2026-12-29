package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.data.CATALOG_PAGE_SIZE
import ai.duagenai.design.core.data.SkillsRepository
import ai.duagenai.design.core.data.SkillsUiState
import ai.duagenai.design.core.data.WriteResult
import ai.duagenai.design.core.data.nextCatalogOffset
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.ui.QuickSkillsUiState
import ai.duagenai.design.core.ui.SKILL_CATALOG_CATEGORIES
import ai.duagenai.design.core.ui.SKILL_SEARCH_DEBOUNCE_MS
import ai.duagenai.design.core.ui.UiText
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The composer's Quick Skills sheet: the catalog, its search and the Add pills. It lives as long as
 * its chat, so turning the phone keeps the search and an Add goes on after the sheet is closed.
 */
class QuickSkillsViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(QuickSkillsUiState())
    val uiState: StateFlow<QuickSkillsUiState> = _uiState.asStateFlow()

    private var repository: SkillsRepository? = null
    private var isOpen = false
    private var nextOffset: Int? = null
    private var installedJob: Job? = null
    private var searchJob: Job? = null
    private var loadJob: Job? = null

    /** A new [repository] is a new account: nothing of the old one stays. */
    fun bind(repository: SkillsRepository) {
        if (repository === this.repository) return
        this.repository = repository
        searchJob?.cancel()
        loadJob?.cancel()
        installedJob?.cancel()
        nextOffset = null
        _uiState.value = QuickSkillsUiState()
        installedJob =
            viewModelScope.launch {
                repository.state.collect { state ->
                    _uiState.update { it.copy(installed = (state as? SkillsUiState.Loaded)?.skills) }
                }
            }
        if (isOpen) loadAll(repository)
    }

    /** The sheet is on screen. Called again for the same opening (a turned phone), it does nothing. */
    fun open() {
        if (isOpen) return
        isOpen = true
        repository?.let { loadAll(it) }
    }

    /** The sheet was closed: the next opening starts with an empty search. A running Add goes on. */
    fun close() {
        isOpen = false
        searchJob?.cancel()
        loadJob?.cancel()
        nextOffset = null
        _uiState.update { QuickSkillsUiState(installed = it.installed, busySlugs = it.busySlugs) }
    }

    /** Asks the server [SKILL_SEARCH_DEBOUNCE_MS] after the last keystroke. */
    fun onQueryChange(value: String) {
        if (value == _uiState.value.query) return
        _uiState.update { it.copy(query = value) }
        searchJob?.cancel()
        searchJob =
            viewModelScope.launch {
                delay(SKILL_SEARCH_DEBOUNCE_MS)
                reload()
            }
    }

    /** Loads page one for the current query, dropping any older request. */
    fun reload() {
        val repo = repository ?: return
        loadJob?.cancel()
        _uiState.update {
            it.copy(loading = true, loadingMore = false, error = null, moreError = null, toggleError = null)
        }
        loadJob =
            viewModelScope.launch {
                try {
                    val page = repo.fetchCatalog(_uiState.value.query, CATEGORY, offset = 0)
                    nextOffset = nextCatalogOffset(page.skills.size, page.total, page.skills.size, CATALOG_PAGE_SIZE)
                    _uiState.update {
                        it.copy(items = page.skills, total = page.total, hasMore = nextOffset != null, loading = false)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // A dropped request that fails later throws its own error here, not a cancellation.
                    ensureActive()
                    nextOffset = null
                    _uiState.update {
                        it.copy(items = emptyList(), total = 0, hasMore = false, loading = false, error = loadError(e))
                    }
                }
            }
    }

    /** Appends the next page, once, if there is one. */
    fun loadMore() {
        val repo = repository ?: return
        val offset = nextOffset ?: return
        if (_uiState.value.loading || _uiState.value.loadingMore) return
        _uiState.update { it.copy(loadingMore = true, moreError = null) }
        loadJob =
            viewModelScope.launch {
                try {
                    val page = repo.fetchCatalog(_uiState.value.query, CATEGORY, offset = offset)
                    val shown = _uiState.value.items
                    val known = shown.mapTo(HashSet()) { it.slug }
                    val items = shown + page.skills.filterNot { it.slug in known }
                    nextOffset = nextCatalogOffset(items.size, page.total, page.skills.size, CATALOG_PAGE_SIZE)
                    _uiState.update {
                        it.copy(items = items, total = page.total, hasMore = nextOffset != null, loadingMore = false)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    ensureActive()
                    _uiState.update { it.copy(loadingMore = false, moreError = loadError(e)) }
                }
            }
    }

    /** The Add / ✓ Added pill: off, back on, or a fresh install. */
    fun toggle(slug: String) {
        val repo = repository ?: return
        if (slug in _uiState.value.busySlugs) return
        _uiState.update { it.copy(busySlugs = it.busySlugs + slug, toggleError = null) }
        viewModelScope.launch {
            val own = _uiState.value.installed?.firstOrNull { it.id == slug }
            val result = if (own != null) repo.setEnabled(own, !own.enabled) else repo.install(slug)
            if (repo !== repository) return@launch
            _uiState.update { state ->
                val done = state.copy(busySlugs = state.busySlugs - slug)
                when (result) {
                    is WriteResult.Success -> {
                        done.copy(
                            items = done.items.map { if (it.slug == slug) it.copy(installed = true) else it },
                        )
                    }

                    is WriteResult.Failure -> {
                        done.copy(toggleError = UiText.DynamicString(result.message))
                    }
                }
            }
        }
    }

    private fun loadAll(repo: SkillsRepository) {
        if (repo.state.value !is SkillsUiState.Loaded) viewModelScope.launch { repo.load(showLoading = false) }
        reload()
    }

    private fun loadError(e: Exception): UiText =
        if (e is ApiError) {
            UiText.DynamicString(e.userMessage)
        } else {
            UiText.StringResource(R.string.skill_library_load_failed)
        }

    private companion object {
        /** The sheet has no category chips: "all" sends no filter. */
        val CATEGORY: String = SKILL_CATALOG_CATEGORIES.first()
    }
}
