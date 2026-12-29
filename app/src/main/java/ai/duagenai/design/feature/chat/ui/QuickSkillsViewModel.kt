package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.data.SKILLS_CATALOG_PAGE_SIZE
import ai.duagenai.design.core.data.SkillsRepository
import ai.duagenai.design.core.data.SkillsUiState
import ai.duagenai.design.core.data.WriteResult
import ai.duagenai.design.core.data.nextCatalogOffset
import ai.duagenai.design.core.model.CatalogPage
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
 * The composer's Quick Skills sheet: paginated catalog, search, category & installed filters,
 * lazy Level-2 detail sheet, and Add / Added pills. It lives as long as its chat, so turning
 * the phone keeps the search and an Add goes on after the sheet is closed.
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
    private var detailJob: Job? = null

    /** A new [repository] is a new account: nothing of the old one stays. */
    fun bind(repository: SkillsRepository) {
        if (repository === this.repository) return
        this.repository = repository
        searchJob?.cancel()
        loadJob?.cancel()
        detailJob?.cancel()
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
        detailJob?.cancel()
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

    /** Selects a category chip ("all" sends no category filter) and reloads page one. */
    fun onCategorySelect(category: String) {
        val normalized = category.trim().lowercase().ifEmpty { ALL_CATEGORY }
        if (normalized == _uiState.value.selectedCategory) return
        searchJob?.cancel()
        _uiState.update { it.copy(selectedCategory = normalized) }
        reload()
    }

    /** Toggles the `installed=true` catalog filter and reloads page one. */
    fun onToggleInstalledOnly() {
        searchJob?.cancel()
        _uiState.update { it.copy(installedOnly = !it.installedOnly) }
        reload()
    }

    /** Loads page one for the current query and filters, dropping any older request. */
    fun reload() {
        val repo = repository ?: return
        loadJob?.cancel()
        val snapshot = _uiState.value
        _uiState.update {
            it.copy(loading = true, loadingMore = false, error = null, moreError = null, toggleError = null)
        }
        loadJob =
            viewModelScope.launch {
                try {
                    val page =
                        repo.fetchCatalog(
                            query = snapshot.query,
                            category = snapshot.selectedCategory,
                            offset = 0,
                            limit = SKILLS_CATALOG_PAGE_SIZE,
                            installed = snapshot.installedOnly,
                        )
                    val deduped = page.skills.distinctBy { it.slug }
                    nextOffset = resolveNextOffset(page, deduped.size)
                    val categories = mergeCategories(page.categories)
                    _uiState.update {
                        it.copy(
                            items = deduped,
                            total = page.total,
                            categories = categories,
                            hasMore = nextOffset != null,
                            loading = false,
                        )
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
        val snapshot = _uiState.value
        if (snapshot.loading || snapshot.loadingMore) return
        _uiState.update { it.copy(loadingMore = true, moreError = null) }
        loadJob =
            viewModelScope.launch {
                try {
                    val page =
                        repo.fetchCatalog(
                            query = snapshot.query,
                            category = snapshot.selectedCategory,
                            offset = offset,
                            limit = SKILLS_CATALOG_PAGE_SIZE,
                            installed = snapshot.installedOnly,
                        )
                    val shown = _uiState.value.items
                    val known = shown.mapTo(HashSet()) { it.slug }
                    val items = shown + page.skills.filterNot { it.slug in known }
                    nextOffset = resolveNextOffset(page, items.size)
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

    /** Lazily fetches `GET /api/skills/catalog/:slug` ONLY when a user taps a skill card. */
    fun selectSkill(slug: String) {
        val repo = repository ?: return
        detailJob?.cancel()
        _uiState.update {
            it.copy(
                selectedSkillSlug = slug,
                selectedSkillDetail = null,
                detailLoading = true,
                detailError = null,
            )
        }
        detailJob =
            viewModelScope.launch {
                try {
                    val detail = repo.fetchCatalogDetail(slug)
                    _uiState.update {
                        if (it.selectedSkillSlug != slug) {
                            it
                        } else {
                            it.copy(selectedSkillDetail = detail, detailLoading = false, detailError = null)
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    ensureActive()
                    _uiState.update {
                        if (it.selectedSkillSlug != slug) {
                            it
                        } else {
                            it.copy(detailLoading = false, detailError = detailLoadError(e))
                        }
                    }
                }
            }
    }

    /** Retries the active lazy skill detail fetch. */
    fun retryDetail() {
        val slug = _uiState.value.selectedSkillSlug ?: return
        selectSkill(slug)
    }

    /** Closes the skill detail sheet and cancels any in-flight detail fetch. */
    fun dismissDetail() {
        detailJob?.cancel()
        _uiState.update {
            it.copy(
                selectedSkillSlug = null,
                selectedSkillDetail = null,
                detailLoading = false,
                detailError = null,
            )
        }
    }

    /** The Add / ✓ Added pill: optimistic update with rollback on error. */
    fun toggle(slug: String) {
        val repo = repository ?: return
        val current = _uiState.value
        if (slug in current.busySlugs) return
        val own = current.installed?.firstOrNull { it.id == slug }
        val previousInstalled = current.isAdded(slug)
        val targetInstalled = if (own != null) !own.enabled else true
        _uiState.update { state ->
            state.copy(
                busySlugs = state.busySlugs + slug,
                toggleError = null,
                items = state.items.map { if (it.slug == slug) it.copy(installed = targetInstalled) else it },
                selectedSkillDetail =
                    state.selectedSkillDetail?.let { detail ->
                        if (detail.skill.slug == slug) {
                            detail.copy(skill = detail.skill.copy(installed = targetInstalled))
                        } else {
                            detail
                        }
                    },
            )
        }
        viewModelScope.launch {
            val result = if (own != null) repo.setEnabled(own, !own.enabled) else repo.install(slug)
            if (repo !== repository) return@launch
            _uiState.update { state ->
                val done = state.copy(busySlugs = state.busySlugs - slug)
                when (result) {
                    is WriteResult.Success -> {
                        done
                    }

                    is WriteResult.Failure -> {
                        done.copy(
                            toggleError = UiText.DynamicString(result.message),
                            items =
                                done.items.map {
                                    if (it.slug == slug) it.copy(installed = previousInstalled) else it
                                },
                            selectedSkillDetail =
                                done.selectedSkillDetail?.let { detail ->
                                    if (detail.skill.slug == slug) {
                                        detail.copy(skill = detail.skill.copy(installed = previousInstalled))
                                    } else {
                                        detail
                                    }
                                },
                        )
                    }
                }
            }
        }
    }

    private fun resolveNextOffset(
        page: CatalogPage,
        loadedCount: Int,
    ): Int? {
        if (!page.hasMore || page.skills.isEmpty()) return null
        return page.nextOffset ?: nextCatalogOffset(
            loaded = loadedCount,
            total = page.total,
            lastPageSize = page.skills.size,
            limit = page.limit.coerceAtLeast(1),
        )
    }

    private fun mergeCategories(serverCategories: List<String>): List<String> {
        if (serverCategories.isEmpty()) return SKILL_CATALOG_CATEGORIES
        return buildList {
            add(ALL_CATEGORY)
            serverCategories.forEach { raw ->
                val normalized = raw.trim().lowercase()
                if (normalized.isNotEmpty() && normalized != ALL_CATEGORY && normalized !in this) {
                    add(normalized)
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

    private fun detailLoadError(e: Exception): UiText =
        if (e is ApiError) {
            UiText.DynamicString(e.userMessage)
        } else {
            UiText.StringResource(R.string.skill_detail_load_failed)
        }

    private companion object {
        val ALL_CATEGORY: String = SKILL_CATALOG_CATEGORIES.first()
    }
}
