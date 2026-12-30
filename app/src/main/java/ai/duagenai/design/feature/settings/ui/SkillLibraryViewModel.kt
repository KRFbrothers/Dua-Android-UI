package ai.duagenai.design.feature.settings.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.data.PLUGINS_PAGE_SIZE
import ai.duagenai.design.core.data.SKILLS_CATALOG_PAGE_SIZE
import ai.duagenai.design.core.data.SkillGenerateResult
import ai.duagenai.design.core.data.SkillImportResult
import ai.duagenai.design.core.data.SkillsRepository
import ai.duagenai.design.core.data.SkillsUiState
import ai.duagenai.design.core.data.WriteResult
import ai.duagenai.design.core.data.nextCatalogOffset
import ai.duagenai.design.core.model.CatalogPage
import ai.duagenai.design.core.model.GeneratedSkillDraft
import ai.duagenai.design.core.model.PluginCategory
import ai.duagenai.design.core.model.PluginItem
import ai.duagenai.design.core.model.PluginPage
import ai.duagenai.design.core.model.PluginType
import ai.duagenai.design.core.model.SkillItem
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.ui.QuickSkillsUiState
import ai.duagenai.design.core.ui.SKILL_CATALOG_CATEGORIES
import ai.duagenai.design.core.ui.SKILL_SEARCH_DEBOUNCE_MS
import ai.duagenai.design.core.ui.UiText
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

/** Whether `GET /api/plugins` answered. Until it does, and when it cannot, the skill catalog stays on screen. */
enum class PluginsAvailability {
    Unknown,
    Available,
    Unavailable,
}

/** Plugins Hub state inside the Skill Library's Browse tab. */
@Immutable
data class PluginsHubUiState(
    val availability: PluginsAvailability = PluginsAvailability.Unknown,
    val items: List<PluginItem> = emptyList(),
    val featured: List<PluginItem> = emptyList(),
    val category: PluginCategory = PluginCategory.All,
    val query: String = "",
    val connectedCount: Int = 0,
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val error: UiText? = null,
    val moreError: UiText? = null,
    val toggleError: UiText? = null,
    val busyIds: Set<String> = emptySet(),
    val selectedId: String? = null,
    val marqueePlaying: Boolean = true,
) {
    val selected: PluginItem?
        get() = selectedId?.let { id -> items.firstOrNull { it.id == id } ?: featured.firstOrNull { it.id == id } }
}

enum class SkillLibraryTab {
    Browse,
    Upload,
    Create,
}

@Immutable
data class SkillLibraryUiState(
    val selectedTab: SkillLibraryTab = SkillLibraryTab.Browse,
    val browse: QuickSkillsUiState = QuickSkillsUiState(),
    val githubUrl: String = "",
    val importBusy: Boolean = false,
    val importStatus: UiText? = null,
    val importIsError: Boolean = false,
    val createPrompt: String = "",
    val createBusy: Boolean = false,
    val generatedDraft: GeneratedSkillDraft? = null,
    val saveBusy: Boolean = false,
    val createStatus: UiText? = null,
    val createIsError: Boolean = false,
    val plugins: PluginsHubUiState = PluginsHubUiState(),
)

/**
 * State holder for the 3-tab Skill Library screen (Browse, Upload, Create).
 * Reuses [QuickSkillsUiState] and [SkillsRepository] for the paginated 3-level catalog,
 * and wires Upload (`POST /api/skills/import`) and Create (`POST /api/skills/generate` + save/chat fallback).
 */
class SkillLibraryViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(SkillLibraryUiState())
    val uiState: StateFlow<SkillLibraryUiState> = _uiState.asStateFlow()

    private var repository: SkillsRepository? = null
    private var nextOffset: Int? = null
    private var installedJob: Job? = null
    private var searchJob: Job? = null
    private var loadJob: Job? = null
    private var detailJob: Job? = null

    fun bind(repository: SkillsRepository) {
        if (repository === this.repository) return
        this.repository = repository
        searchJob?.cancel()
        loadJob?.cancel()
        detailJob?.cancel()
        installedJob?.cancel()
        nextOffset = null
        _uiState.value = SkillLibraryUiState()
        installedJob =
            viewModelScope.launch {
                repository.state.collect { state ->
                    _uiState.update { current ->
                        current.copy(
                            browse = current.browse.copy(installed = (state as? SkillsUiState.Loaded)?.skills),
                        )
                    }
                }
            }
        if (repository.state.value !is SkillsUiState.Loaded) {
            viewModelScope.launch { repository.load(showLoading = false) }
        }
        reload()
        startPluginsCollector(repository)
    }

    fun selectTab(tab: SkillLibraryTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun onQueryChange(value: String) {
        if (value == _uiState.value.browse.query) return
        _uiState.update { it.copy(browse = it.browse.copy(query = value)) }
        searchJob?.cancel()
        searchJob =
            viewModelScope.launch {
                delay(SKILL_SEARCH_DEBOUNCE_MS)
                reload()
            }
    }

    fun onCategorySelect(category: String) {
        val normalized = category.trim().lowercase(Locale.US).ifEmpty { ALL_CATEGORY }
        if (normalized == _uiState.value.browse.selectedCategory) return
        searchJob?.cancel()
        _uiState.update { it.copy(browse = it.browse.copy(selectedCategory = normalized)) }
        reload()
    }

    fun onToggleInstalledOnly() {
        searchJob?.cancel()
        _uiState.update { it.copy(browse = it.browse.copy(installedOnly = !it.browse.installedOnly)) }
        reload()
    }

    fun reload() {
        val repo = repository ?: return
        loadJob?.cancel()
        val snapshot = _uiState.value.browse
        _uiState.update { current ->
            current.copy(
                browse =
                    current.browse.copy(
                        loading = true,
                        loadingMore = false,
                        error = null,
                        moreError = null,
                        toggleError = null,
                    ),
            )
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
                    _uiState.update { current ->
                        current.copy(
                            browse =
                                current.browse.copy(
                                    items = deduped,
                                    total = page.total,
                                    categories = categories,
                                    hasMore = nextOffset != null,
                                    loading = false,
                                ),
                        )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    ensureActive()
                    nextOffset = null
                    _uiState.update { current ->
                        current.copy(
                            browse =
                                current.browse.copy(
                                    items = emptyList(),
                                    total = 0,
                                    hasMore = false,
                                    loading = false,
                                    error = loadError(e),
                                ),
                        )
                    }
                }
            }
    }

    fun loadMore() {
        val repo = repository ?: return
        val offset = nextOffset ?: return
        val snapshot = _uiState.value.browse
        if (snapshot.loading || snapshot.loadingMore) return
        _uiState.update { it.copy(browse = it.browse.copy(loadingMore = true, moreError = null)) }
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
                    val shown = _uiState.value.browse.items
                    val known = shown.mapTo(HashSet()) { it.slug }
                    val items = shown + page.skills.filterNot { it.slug in known }
                    nextOffset = resolveNextOffset(page, items.size)
                    _uiState.update { current ->
                        current.copy(
                            browse =
                                current.browse.copy(
                                    items = items,
                                    total = page.total,
                                    hasMore = nextOffset != null,
                                    loadingMore = false,
                                ),
                        )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    ensureActive()
                    _uiState.update { current ->
                        current.copy(browse = current.browse.copy(loadingMore = false, moreError = loadError(e)))
                    }
                }
            }
    }

    fun selectSkill(slug: String) {
        val repo = repository ?: return
        detailJob?.cancel()
        _uiState.update { current ->
            current.copy(
                browse =
                    current.browse.copy(
                        selectedSkillSlug = slug,
                        selectedSkillDetail = null,
                        detailLoading = true,
                        detailError = null,
                    ),
            )
        }
        detailJob =
            viewModelScope.launch {
                try {
                    val detail = repo.fetchCatalogDetail(slug)
                    _uiState.update { current ->
                        if (current.browse.selectedSkillSlug != slug) {
                            current
                        } else {
                            current.copy(
                                browse =
                                    current.browse.copy(
                                        selectedSkillDetail = detail,
                                        detailLoading = false,
                                        detailError = null,
                                    ),
                            )
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    ensureActive()
                    _uiState.update { current ->
                        if (current.browse.selectedSkillSlug != slug) {
                            current
                        } else {
                            current.copy(
                                browse =
                                    current.browse.copy(
                                        detailLoading = false,
                                        detailError = detailLoadError(e),
                                    ),
                            )
                        }
                    }
                }
            }
    }

    fun retryDetail() {
        val slug = _uiState.value.browse.selectedSkillSlug ?: return
        selectSkill(slug)
    }

    fun dismissDetail() {
        detailJob?.cancel()
        _uiState.update { current ->
            current.copy(
                browse =
                    current.browse.copy(
                        selectedSkillSlug = null,
                        selectedSkillDetail = null,
                        detailLoading = false,
                        detailError = null,
                    ),
            )
        }
    }

    fun toggle(slug: String) {
        val repo = repository ?: return
        val currentBrowse = _uiState.value.browse
        if (slug in currentBrowse.busySlugs) return
        val own = currentBrowse.installed?.firstOrNull { it.id == slug }
        val previousInstalled = currentBrowse.isAdded(slug)
        val targetInstalled = if (own != null) !own.enabled else true
        _uiState.update { state ->
            state.copy(
                browse =
                    state.browse.copy(
                        busySlugs = state.browse.busySlugs + slug,
                        toggleError = null,
                        items =
                            state.browse.items.map {
                                if (it.slug == slug) it.copy(installed = targetInstalled) else it
                            },
                        selectedSkillDetail =
                            state.browse.selectedSkillDetail?.let { detail ->
                                if (detail.skill.slug == slug) {
                                    detail.copy(skill = detail.skill.copy(installed = targetInstalled))
                                } else {
                                    detail
                                }
                            },
                    ),
            )
        }
        viewModelScope.launch {
            val result = if (own != null) repo.setEnabled(own, !own.enabled) else repo.install(slug)
            if (repo !== repository) return@launch
            _uiState.update { state ->
                val done = state.browse.copy(busySlugs = state.browse.busySlugs - slug)
                val nextBrowse =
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
                state.copy(browse = nextBrowse)
            }
        }
    }

    fun onGitHubUrlChange(value: String) {
        _uiState.update { it.copy(githubUrl = value, importStatus = null, importIsError = false) }
    }

    fun importFromGitHub() {
        val repo = repository ?: return
        if (_uiState.value.importBusy) return
        val url = _uiState.value.githubUrl.trim()
        if (!isValidGitHubRepoUrl(url)) {
            _uiState.update {
                it.copy(
                    importStatus = UiText.StringResource(R.string.skill_library_github_invalid),
                    importIsError = true,
                )
            }
            return
        }
        _uiState.update { it.copy(importBusy = true, importStatus = null, importIsError = false) }
        viewModelScope.launch {
            val result = repo.importFromGitHub(url)
            if (repo !== repository) return@launch
            applyImportResult(result, clearUrl = result is SkillImportResult.Success)
        }
    }

    fun importPackage(
        fileName: String,
        contentBase64: String,
        mimeType: String,
    ) {
        val repo = repository ?: return
        if (_uiState.value.importBusy) return
        _uiState.update { it.copy(importBusy = true, importStatus = null, importIsError = false) }
        viewModelScope.launch {
            val result = repo.importPackage(fileName = fileName, contentBase64 = contentBase64, mimeType = mimeType)
            if (repo !== repository) return@launch
            applyImportResult(result, clearUrl = false)
        }
    }

    fun onPackageReadError() {
        _uiState.update {
            it.copy(
                importBusy = false,
                importStatus = UiText.StringResource(R.string.skill_library_upload_read_failed),
                importIsError = true,
            )
        }
    }

    fun onCreatePromptChange(value: String) {
        _uiState.update { it.copy(createPrompt = value, createStatus = null, createIsError = false) }
    }

    fun applyTemplate(prompt: String) {
        _uiState.update {
            it.copy(
                createPrompt = prompt,
                generatedDraft = null,
                createStatus = null,
                createIsError = false,
            )
        }
    }

    fun generateSkill(onFallbackToChat: ((String) -> Unit)? = null) {
        val repo = repository ?: return
        if (_uiState.value.createBusy) return
        val prompt = _uiState.value.createPrompt.trim()
        if (prompt.isEmpty()) return
        _uiState.update {
            it.copy(createBusy = true, generatedDraft = null, createStatus = null, createIsError = false)
        }
        viewModelScope.launch {
            val result = repo.generateSkill(description = prompt)
            if (repo !== repository) return@launch
            when (result) {
                is SkillGenerateResult.Success -> {
                    _uiState.update {
                        it.copy(
                            createBusy = false,
                            generatedDraft = result.draft,
                            createStatus = UiText.StringResource(R.string.skill_library_generate_ready),
                            createIsError = false,
                        )
                    }
                }

                is SkillGenerateResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            createBusy = false,
                            createStatus = UiText.StringResource(R.string.skill_library_generate_failed),
                            createIsError = true,
                        )
                    }
                    onFallbackToChat?.invoke(skillCreatorChatPrompt(prompt))
                }
            }
        }
    }

    fun saveGeneratedDraft() {
        val repo = repository ?: return
        val draft = _uiState.value.generatedDraft ?: return
        if (_uiState.value.saveBusy) return
        _uiState.update { it.copy(saveBusy = true, createStatus = null, createIsError = false) }
        viewModelScope.launch {
            val item =
                SkillItem(
                    id = slugifySkillTitle(draft.title),
                    title = draft.title,
                    summary = draft.summary,
                    body = draft.body,
                    enabled = true,
                )
            val result = repo.add(item)
            if (repo !== repository) return@launch
            when (result) {
                is WriteResult.Success -> {
                    _uiState.update {
                        it.copy(
                            saveBusy = false,
                            generatedDraft = null,
                            createPrompt = "",
                            createStatus = UiText.StringResource(R.string.skill_library_save_success),
                            createIsError = false,
                        )
                    }
                }

                is WriteResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            saveBusy = false,
                            createStatus = UiText.StringResource(R.string.skill_library_save_failed),
                            createIsError = true,
                        )
                    }
                }
            }
        }
    }

    private fun applyImportResult(
        result: SkillImportResult,
        clearUrl: Boolean,
    ) {
        when (result) {
            is SkillImportResult.Success -> {
                _uiState.update {
                    it.copy(
                        importBusy = false,
                        githubUrl = if (clearUrl) "" else it.githubUrl,
                        importStatus = UiText.StringResource(R.string.skill_library_import_success),
                        importIsError = false,
                    )
                }
            }

            is SkillImportResult.NotAvailable -> {
                _uiState.update {
                    it.copy(
                        importBusy = false,
                        importStatus = UiText.StringResource(R.string.skill_library_import_not_available),
                        importIsError = true,
                    )
                }
            }

            is SkillImportResult.Failure -> {
                _uiState.update {
                    it.copy(
                        importBusy = false,
                        importStatus = UiText.StringResource(R.string.skill_library_import_failed),
                        importIsError = true,
                    )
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
                val normalized = raw.trim().lowercase(Locale.US)
                if (normalized.isNotEmpty() && normalized != ALL_CATEGORY && normalized !in this) {
                    add(normalized)
                }
            }
        }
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

    private data class PluginsRequest(
        val category: PluginCategory,
        val query: String,
        val debounced: Boolean,
        val tick: Int,
    )

    private val pluginsRequests = MutableStateFlow(PluginsRequest(PluginCategory.All, "", debounced = false, tick = 0))
    private var pluginsCollectorJob: Job? = null
    private var pluginsMoreJob: Job? = null
    private var pluginsNextOffset: Int? = null
    private var pluginsGeneration = 0

    /**
     * One collector drives every Plugins Hub list load: typing waits [SKILL_SEARCH_DEBOUNCE_MS],
     * chip and retry changes load at once, a newer request cancels the older one, and the same
     * category and query never load twice. The first request is the initial load, so bind fires it once.
     */
    @OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
    private fun startPluginsCollector(repo: SkillsRepository) {
        pluginsCollectorJob?.cancel()
        pluginsMoreJob?.cancel()
        pluginsRequests.value = PluginsRequest(PluginCategory.All, "", debounced = false, tick = 0)
        pluginsCollectorJob =
            viewModelScope.launch {
                pluginsRequests
                    .debounce { request -> if (request.debounced) SKILL_SEARCH_DEBOUNCE_MS else 0L }
                    .distinctUntilChanged { old, new ->
                        old.category == new.category && old.query == new.query && old.tick == new.tick
                    }.flatMapLatest { request -> flow { emit(request to fetchPlugins(repo, request)) } }
                    .collect { (request, result) -> applyPluginsResult(repo, request, result) }
            }
    }

    private suspend fun fetchPlugins(
        repo: SkillsRepository,
        request: PluginsRequest,
    ): Result<PluginPage> =
        try {
            Result.success(
                repo.listPlugins(
                    category = request.category,
                    query = request.query,
                    limit = PLUGINS_PAGE_SIZE,
                    offset = 0,
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            Result.failure(e)
        }

    private fun applyPluginsResult(
        repo: SkillsRepository,
        request: PluginsRequest,
        result: Result<PluginPage>,
    ) {
        if (repo !== repository) return
        pluginsGeneration++
        pluginsMoreJob?.cancel()
        val page = result.getOrNull()
        if (page != null) {
            pluginsNextOffset = if (page.hasMore) page.nextOffset ?: (page.offset + page.items.size) else null
            val deduped = page.items.distinctBy { it.id }
            val unfiltered = request.category == PluginCategory.All && request.query.isBlank()
            _uiState.update { current ->
                val hub = current.plugins
                current.copy(
                    plugins =
                        hub.copy(
                            availability = PluginsAvailability.Available,
                            items = deduped,
                            featured = if (unfiltered || hub.featured.isEmpty()) deduped else hub.featured,
                            connectedCount = if (unfiltered) page.connectedCount else hub.connectedCount,
                            loading = false,
                            loadingMore = false,
                            hasMore = pluginsNextOffset != null,
                            error = null,
                            moreError = null,
                        ),
                )
            }
            return
        }
        val error = result.exceptionOrNull()
        val status = (error as? ApiError)?.status
        pluginsNextOffset = null
        _uiState.update { current ->
            val hub = current.plugins
            if (status in PLUGINS_UNAVAILABLE_STATUSES || hub.availability != PluginsAvailability.Available) {
                current.copy(
                    plugins =
                        hub.copy(
                            availability = PluginsAvailability.Unavailable,
                            loading = false,
                            loadingMore = false,
                            hasMore = false,
                        ),
                )
            } else {
                current.copy(
                    plugins =
                        hub.copy(
                            items = emptyList(),
                            loading = false,
                            loadingMore = false,
                            hasMore = false,
                            error = pluginsError(error),
                        ),
                )
            }
        }
    }

    fun onPluginQueryChange(value: String) {
        if (value == _uiState.value.plugins.query) return
        _uiState.update { it.copy(plugins = it.plugins.copy(query = value)) }
        pluginsRequests.update { it.copy(query = value.trim(), debounced = true) }
    }

    fun onPluginCategorySelect(category: PluginCategory) {
        if (category == _uiState.value.plugins.category) return
        _uiState.update { it.copy(plugins = it.plugins.copy(category = category, loading = true)) }
        pluginsRequests.update { it.copy(category = category, debounced = false) }
    }

    /** The "<N> connected" pill: switches to the Connected filter, or back to All when it is already on. */
    fun onConnectedPillClick() {
        val current = _uiState.value.plugins.category
        onPluginCategorySelect(
            if (current == PluginCategory.Connected) PluginCategory.All else PluginCategory.Connected,
        )
    }

    fun retryPlugins() {
        _uiState.update { it.copy(plugins = it.plugins.copy(loading = true, error = null)) }
        pluginsRequests.update { it.copy(debounced = false, tick = it.tick + 1) }
    }

    fun loadMorePlugins() {
        val repo = repository ?: return
        val hub = _uiState.value.plugins
        val offset = pluginsNextOffset ?: return
        if (hub.loading || hub.loadingMore || !hub.hasMore) return
        val generation = pluginsGeneration
        _uiState.update { it.copy(plugins = it.plugins.copy(loadingMore = true, moreError = null)) }
        pluginsMoreJob =
            viewModelScope.launch {
                try {
                    val page =
                        repo.listPlugins(
                            category = hub.category,
                            query = hub.query,
                            limit = PLUGINS_PAGE_SIZE,
                            offset = offset,
                        )
                    if (repo !== repository || generation != pluginsGeneration) return@launch
                    val shown = _uiState.value.plugins.items
                    val known = shown.mapTo(HashSet()) { it.id }
                    val items = shown + page.items.filterNot { it.id in known }
                    pluginsNextOffset =
                        if (page.hasMore && page.items.isNotEmpty()) {
                            page.nextOffset ?: (page.offset + page.items.size)
                        } else {
                            null
                        }
                    _uiState.update { current ->
                        current.copy(
                            plugins =
                                current.plugins.copy(
                                    items = items,
                                    hasMore = pluginsNextOffset != null,
                                    loadingMore = false,
                                ),
                        )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    currentCoroutineContext().ensureActive()
                    if (generation != pluginsGeneration) return@launch
                    _uiState.update { current ->
                        current.copy(plugins = current.plugins.copy(loadingMore = false, moreError = pluginsError(e)))
                    }
                }
            }
    }

    fun selectPlugin(id: String) {
        _uiState.update { it.copy(plugins = it.plugins.copy(selectedId = id)) }
    }

    fun dismissPlugin() {
        _uiState.update { it.copy(plugins = it.plugins.copy(selectedId = null)) }
    }

    fun toggleMarquee() {
        _uiState.update { it.copy(plugins = it.plugins.copy(marqueePlaying = !it.plugins.marqueePlaying)) }
    }

    fun shuffleFeatured() {
        _uiState.update { current ->
            val featured = current.plugins.featured
            if (featured.size < 2) return@update current
            var shuffled = featured.shuffled()
            var attempts = 0
            while (shuffled == featured && attempts < 5) {
                shuffled = featured.shuffled()
                attempts++
            }
            current.copy(plugins = current.plugins.copy(featured = shuffled))
        }
    }

    /** Optimistic on/off for a pack or connector; rolls back and shows why when the server refuses. */
    fun togglePlugin(id: String) {
        val repo = repository ?: return
        val hub = _uiState.value.plugins
        if (id in hub.busyIds) return
        val target = hub.items.firstOrNull { it.id == id } ?: hub.featured.firstOrNull { it.id == id } ?: return
        val desired = !target.connected
        _uiState.update { current ->
            current.copy(
                plugins =
                    current.plugins
                        .copy(busyIds = current.plugins.busyIds + id, toggleError = null)
                        .withPluginConnected(id, desired),
            )
        }
        viewModelScope.launch {
            try {
                val result = repo.togglePlugin(id = id, enabled = desired)
                if (repo !== repository) return@launch
                val confirmed = result.plugin?.connected ?: result.enabled
                _uiState.update { current ->
                    current.copy(
                        plugins =
                            current.plugins
                                .copy(busyIds = current.plugins.busyIds - id)
                                .withPluginConnected(id, confirmed, result.plugin),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
                if (repo !== repository) return@launch
                val message =
                    if ((e as? ApiError)?.status == 503 && target.type == PluginType.Connector) {
                        UiText.StringResource(R.string.plugins_hub_toggle_paused)
                    } else if (e is ApiError) {
                        UiText.DynamicString(e.userMessage)
                    } else {
                        UiText.StringResource(R.string.plugins_hub_toggle_failed)
                    }
                _uiState.update { current ->
                    current.copy(
                        plugins =
                            current.plugins
                                .copy(busyIds = current.plugins.busyIds - id, toggleError = message)
                                .withPluginConnected(id, target.connected),
                    )
                }
            }
        }
    }

    private fun PluginsHubUiState.withPluginConnected(
        id: String,
        connected: Boolean,
        fresh: PluginItem? = null,
    ): PluginsHubUiState {
        val before = (items.firstOrNull { it.id == id } ?: featured.firstOrNull { it.id == id })?.connected

        fun update(item: PluginItem): PluginItem =
            if (item.id != id) {
                item
            } else {
                (fresh ?: item).copy(connected = connected)
            }
        val delta =
            when {
                before == null || before == connected -> 0
                connected -> 1
                else -> -1
            }
        return copy(
            items = items.map(::update),
            featured = featured.map(::update),
            connectedCount = (connectedCount + delta).coerceAtLeast(0),
        )
    }

    private fun pluginsError(e: Throwable?): UiText =
        if (e is ApiError) {
            UiText.DynamicString(e.userMessage)
        } else {
            UiText.StringResource(R.string.plugins_hub_load_failed)
        }

    companion object {
        private const val ALL_CATEGORY = "all"
        private val PLUGINS_UNAVAILABLE_STATUSES = setOf(404, 501, 503)
        private val GITHUB_REPO_PATTERN = Regex("""^https://github\.com/[^/\s]+/[^/\s]+/?$""")
        private val NON_SLUG_CHARS = Regex("[^a-z0-9]+")

        internal fun isValidGitHubRepoUrl(url: String): Boolean = GITHUB_REPO_PATTERN.matches(url.trim())

        internal fun skillCreatorChatPrompt(prompt: String): String =
            "Mujhe ek nayi skill banani hai, skill-creator use karo: ${prompt.trim()}"

        internal fun slugifySkillTitle(title: String): String =
            title
                .trim()
                .lowercase(Locale.US)
                .replace(NON_SLUG_CHARS, "-")
                .trim('-')
                .ifEmpty { "custom-skill" }
    }
}
