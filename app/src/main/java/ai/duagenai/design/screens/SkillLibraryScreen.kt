package ai.duagenai.design.screens

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.ui.MinTouchTarget
import ai.duagenai.design.data.ApiError
import ai.duagenai.design.data.CATALOG_PAGE_SIZE
import ai.duagenai.design.data.CatalogSkill
import ai.duagenai.design.data.ParsedSkillMarkdown
import ai.duagenai.design.data.SkillItem
import ai.duagenai.design.data.SkillsRepository
import ai.duagenai.design.data.SkillsUiState
import ai.duagenai.design.data.WriteResult
import ai.duagenai.design.data.nextCatalogOffset
import ai.duagenai.design.data.parseSkillMarkdown
import ai.duagenai.design.data.skillSlugOf
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/* ============================================================================
 *  Skill Library — three parts over the backend's skill endpoints.
 *
 *   1. QuickSkillsSheet   — opened from the ChatBar skills icon: search plus
 *                           compact rows with an Add / ✓ Added pill.
 *   2. SkillLibraryScreen — the full page: Browse / Upload / Create / Installed.
 *   3. SkillDetailsSheet  — lazy-loads one entry's `bodyMd` and renders it with
 *                           the chat's own Markdown formatter ([formatChatMarkdown]).
 *
 *  Data goes through [SkillsRepository] only (catalog, install, CRUD, generate),
 *  which uses the shared JsonHttpClient, so every call carries X-Dua-Native: 1.
 *
 *  "✓ Added" means the caller has the skill installed AND enabled. Tapping it
 *  turns the skill off (`PUT /api/skills/:id`, `enabled: false`); tapping Add
 *  turns an installed-but-off skill back on, or installs a new one
 *  (`POST /api/skills/install`).
 * ==========================================================================*/

/** Catalog categories, in the order the chip row shows them. "all" sends no filter. */
val SKILL_CATALOG_CATEGORIES: List<String> = listOf(
    "all",
    "productivity",
    "development",
    "creative",
    "business",
    "document",
    "communication",
    "research",
)

private fun categoryLabelRes(category: String): Int = when (category) {
    "productivity" -> R.string.skill_category_productivity
    "development" -> R.string.skill_category_development
    "creative" -> R.string.skill_category_creative
    "business" -> R.string.skill_category_business
    "document" -> R.string.skill_category_document
    "communication" -> R.string.skill_category_communication
    "research" -> R.string.skill_category_research
    else -> R.string.skill_category_all
}

/** The four Skill Library tabs. */
enum class SkillLibraryTab { Browse, Upload, Create, Installed }

/** How long the search field waits after the last keystroke before asking the server. */
internal const val SKILL_SEARCH_DEBOUNCE_MS = 300L

/**
 * The catalog list plus install state, shared by the Quick Skills sheet and the
 * Skill Library so both show the same rows and the same ✓ Added state.
 *
 * Plain Compose state, no ViewModel: it lives as long as the screen or sheet
 * that remembers it, and every network call goes through [repository].
 */
@Stable
class SkillCatalogState(
    private val repository: SkillsRepository,
    private val scope: CoroutineScope,
    private val loadFailedText: String,
    private val pageSize: Int = CATALOG_PAGE_SIZE,
) {
    var query by mutableStateOf("")
        private set
    var category by mutableStateOf(SKILL_CATALOG_CATEGORIES.first())
        private set
    var items by mutableStateOf<List<CatalogSkill>>(emptyList())
        private set
    var total by mutableIntStateOf(0)
        private set
    var loading by mutableStateOf(false)
        private set
    var loadingMore by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var busySlugs by mutableStateOf<Set<String>>(emptySet())
        private set
    /** A one-shot message for the snackbar, cleared by [consumeMessage]. */
    var message by mutableStateOf<String?>(null)
        private set

    /** The caller's own skills (`GET /api/skills`), fed from the repository. */
    var installed by mutableStateOf<List<SkillItem>?>(null)
        internal set

    private var nextOffset: Int? = 0
    private var generation = 0
    private var loadJob: Job? = null

    /** Skills that are installed and switched on: the "selected" count. */
    val selectedCount: Int get() = installed?.count { it.enabled } ?: items.count { it.installed }

    /** Installed rows, enabled or not: the Installed tab's count. */
    val installedCount: Int get() = installed?.size ?: items.count { it.installed }

    val canLoadMore: Boolean get() = nextOffset != null && !loading && !loadingMore && error == null

    fun isAdded(slug: String): Boolean {
        val own = installed
        return if (own != null) {
            own.firstOrNull { it.id == slug }?.enabled == true
        } else {
            items.firstOrNull { it.slug == slug }?.installed == true
        }
    }

    fun onQueryChange(value: String) {
        query = value
    }

    fun selectCategory(value: String) {
        if (value == category) return
        category = value
        reload()
    }

    fun consumeMessage() {
        message = null
    }

    /** Loads page one for the current query and category, dropping any older request. */
    fun reload() {
        loadJob?.cancel()
        val gen = ++generation
        loading = true
        loadingMore = false
        error = null
        loadJob = scope.launch {
            try {
                val page = repository.fetchCatalog(query, category, offset = 0, limit = pageSize)
                if (gen != generation) return@launch
                items = page.skills
                total = page.total
                nextOffset = nextCatalogOffset(page.skills.size, page.total, page.skills.size, pageSize)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (gen == generation) {
                    items = emptyList()
                    total = 0
                    nextOffset = null
                    error = (e as? ApiError)?.userMessage ?: loadFailedText
                }
            } finally {
                if (gen == generation) loading = false
            }
        }
    }

    /** Appends the next page of [pageSize] rows, once, if there is one. */
    fun loadMore() {
        val offset = nextOffset ?: return
        if (loading || loadingMore) return
        val gen = generation
        loadingMore = true
        loadJob = scope.launch {
            try {
                val page = repository.fetchCatalog(query, category, offset = offset, limit = pageSize)
                if (gen != generation) return@launch
                val known = items.mapTo(HashSet()) { it.slug }
                items = items + page.skills.filterNot { it.slug in known }
                total = page.total
                nextOffset = nextCatalogOffset(items.size, page.total, page.skills.size, pageSize)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (gen == generation) message = (e as? ApiError)?.userMessage ?: loadFailedText
            } finally {
                if (gen == generation) loadingMore = false
            }
        }
    }

    /** The Add / ✓ Added pill: off, back on, or a fresh install. */
    fun toggle(slug: String) {
        if (slug in busySlugs) return
        busySlugs = busySlugs + slug
        scope.launch {
            try {
                val own = installed?.firstOrNull { it.id == slug }
                val result = when {
                    own != null -> repository.setEnabled(own, !own.enabled)
                    else -> repository.install(slug)
                }
                when (result) {
                    is WriteResult.Success -> {
                        items = items.map { if (it.slug == slug) it.copy(installed = true) else it }
                    }
                    is WriteResult.Failure -> message = result.message
                }
            } finally {
                busySlugs = busySlugs - slug
            }
        }
    }
}

/**
 * Remembers a [SkillCatalogState], keeps its installed list in step with
 * [repository], and re-queries the server [SKILL_SEARCH_DEBOUNCE_MS] after the
 * last keystroke.
 */
@Composable
fun rememberSkillCatalogState(repository: SkillsRepository): SkillCatalogState {
    val scope = rememberCoroutineScope()
    val loadFailed = stringResource(R.string.skill_library_load_failed)
    val state = remember(repository) { SkillCatalogState(repository, scope, loadFailed) }
    LaunchedEffect(repository) {
        repository.state.collect { s -> state.installed = (s as? SkillsUiState.Loaded)?.skills }
    }
    LaunchedEffect(state) {
        if (repository.state.value !is SkillsUiState.Loaded) repository.load(showLoading = false)
    }
    LaunchedEffect(state) {
        var first = true
        snapshotFlow { state.query }
            .distinctUntilChanged()
            .collect {
                if (!first) delay(SKILL_SEARCH_DEBOUNCE_MS)
                first = false
                state.reload()
            }
    }
    return state
}

/* ============================================================================
 *  Part 1 — Quick Skills sheet
 * ==========================================================================*/

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickSkillsSheet(
    repository: SkillsRepository,
    onBrowseAll: () -> Unit,
    onDismiss: () -> Unit,
    isReadOnly: Boolean = false,
) {
    val state = rememberSkillCatalogState(repository)
    val spacing = LocalDuaGenAISpacing.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("quick_skills_sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = spacing.lg),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.gutter),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.quick_skills_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(
                            R.string.quick_skills_subtitle,
                            pluralStringResource(R.plurals.quick_skills_selected, state.selectedCount, state.selectedCount),
                            pluralStringResource(R.plurals.quick_skills_total, state.total, state.total),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(
                    onClick = onBrowseAll,
                    modifier = Modifier
                        .heightIn(min = MinTouchTarget)
                        .testTag("quick_skills_browse_all"),
                ) {
                    Text(stringResource(R.string.quick_skills_browse_all))
                }
            }
            Spacer(Modifier.size(spacing.sm))
            SkillSearchField(
                value = state.query,
                onValueChange = state::onQueryChange,
                modifier = Modifier.padding(horizontal = spacing.gutter),
            )
            Spacer(Modifier.size(spacing.sm))
            val listState = rememberLazyListState()
            val nearEnd by remember {
                derivedStateOf {
                    val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                    last >= state.items.size - 3
                }
            }
            LaunchedEffect(nearEnd, state.items.size) {
                if (nearEnd && state.canLoadMore && state.items.isNotEmpty()) state.loadMore()
            }
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp),
            ) {
                catalogStatusItems(state)
                items(state.items, key = { it.slug }) { skill ->
                    QuickSkillRow(
                        skill = skill,
                        added = state.isAdded(skill.slug),
                        busy = skill.slug in state.busySlugs,
                        readOnly = isReadOnly,
                        onToggle = { state.toggle(skill.slug) },
                    )
                }
                if (state.loadingMore) {
                    item { LoadingRow() }
                }
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.catalogStatusItems(state: SkillCatalogState) {
    when {
        state.loading && state.items.isEmpty() -> item { LoadingRow() }
        state.error != null -> item { ErrorRow(state.error.orEmpty(), onRetry = state::reload) }
        state.items.isEmpty() -> item { EmptyRow() }
    }
}

@Composable
private fun QuickSkillRow(
    skill: CatalogSkill,
    added: Boolean,
    busy: Boolean,
    readOnly: Boolean,
    onToggle: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .sizeIn(minHeight = 56.dp)
            .padding(horizontal = spacing.gutter, vertical = spacing.xs)
            .testTag("quick_skill_row_${skill.slug}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SkillIcon()
        Spacer(Modifier.width(spacing.md))
        Column(Modifier.weight(1f)) {
            Text(
                text = skill.slug,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (skill.description.isNotBlank()) {
                Text(
                    text = skill.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(spacing.sm))
        AddPill(
            title = skill.slug,
            added = added,
            enabled = !readOnly && !busy,
            compact = true,
            onClick = onToggle,
        )
    }
}

/* ============================================================================
 *  Part 2 — Skill Library screen
 * ==========================================================================*/

/**
 * The full Skill Library.
 *
 * @param isReadOnly true while viewing a friend's agent: a view-only banner is
 *   shown and Add, Upload, Create, the Installed switches and Delete are off.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SkillLibraryScreen(
    repository: SkillsRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    isReadOnly: Boolean = false,
    initialTab: SkillLibraryTab = SkillLibraryTab.Browse,
) {
    val spacing = LocalDuaGenAISpacing.current
    val state = rememberSkillCatalogState(repository)
    val snackbar = remember { SnackbarHostState() }
    var tab by rememberSaveable { mutableStateOf(initialTab) }
    var detailsFor by remember { mutableStateOf<CatalogSkill?>(null) }
    val pendingMessage = state.message
    LaunchedEffect(pendingMessage) {
        if (pendingMessage != null) {
            state.consumeMessage()
            snackbar.showSnackbar(pendingMessage)
        }
    }
    val scope = rememberCoroutineScope()
    val showMessage: (String) -> Unit = { text -> scope.launch { snackbar.showSnackbar(text) } }

    Scaffold(
        modifier = modifier.testTag("skill_library_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = spacing.sm, end = spacing.gutter),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = stringResource(R.string.skill_library_back_cd),
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.skill_library_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.skill_library_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        bottomBar = {
            Column(Modifier.navigationBarsPadding()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.gutter, vertical = spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(
                            R.string.skill_library_footer,
                            pluralStringResource(R.plurals.skill_library_available, state.total, state.total),
                            pluralStringResource(R.plurals.skill_library_installed_count, state.installedCount, state.installedCount),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = onBack,
                        modifier = Modifier.heightIn(min = MinTouchTarget),
                    ) {
                        Text(stringResource(R.string.skill_library_done))
                    }
                }
            }
        },
    ) { inner ->
        Column(
            modifier = Modifier
                .padding(inner)
                .fillMaxSize(),
        ) {
            if (isReadOnly) {
                ReadOnlyBanner(Modifier.padding(horizontal = spacing.gutter, vertical = spacing.sm))
            }
            SkillTabPill(
                selected = tab,
                installedCount = state.installedCount,
                onSelect = { tab = it },
                modifier = Modifier.padding(horizontal = spacing.gutter, vertical = spacing.sm),
            )
            when (tab) {
                SkillLibraryTab.Browse -> BrowseTab(
                    state = state,
                    readOnly = isReadOnly,
                    onDetails = { detailsFor = it },
                )
                SkillLibraryTab.Upload -> UploadTab(
                    repository = repository,
                    readOnly = isReadOnly,
                    onMessage = showMessage,
                )
                SkillLibraryTab.Create -> CreateTab(
                    repository = repository,
                    readOnly = isReadOnly,
                    onMessage = showMessage,
                )
                SkillLibraryTab.Installed -> InstalledTab(
                    repository = repository,
                    installed = state.installed,
                    readOnly = isReadOnly,
                    onMessage = showMessage,
                )
            }
        }
    }

    detailsFor?.let { skill ->
        SkillDetailsSheet(
            skill = skill,
            repository = repository,
            added = state.isAdded(skill.slug),
            busy = skill.slug in state.busySlugs,
            isReadOnly = isReadOnly,
            onToggle = { state.toggle(skill.slug) },
            onDismiss = { detailsFor = null },
        )
    }
}

@Composable
private fun ReadOnlyBanner(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("skill_library_read_only_banner"),
        shape = TeamilyShapes.md,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.Info, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.skill_library_read_only_banner),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun SkillTabPill(
    selected: SkillLibraryTab,
    installedCount: Int,
    onSelect: (SkillLibraryTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = TeamilyShapes.capsule,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            modifier = Modifier
                .padding(4.dp)
                .selectableGroup(),
        ) {
            SkillLibraryTab.entries.forEach { tab ->
                val label = when (tab) {
                    SkillLibraryTab.Browse -> stringResource(R.string.skill_library_tab_browse)
                    SkillLibraryTab.Upload -> stringResource(R.string.skill_library_tab_upload)
                    SkillLibraryTab.Create -> stringResource(R.string.skill_library_tab_create)
                    SkillLibraryTab.Installed -> stringResource(R.string.skill_library_tab_installed, installedCount)
                }
                val isSelected = tab == selected
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .sizeIn(minHeight = MinTouchTarget)
                        .selectable(selected = isSelected, role = Role.Tab, onClick = { onSelect(tab) })
                        .testTag("skill_tab_${tab.name.lowercase()}"),
                    shape = TeamilyShapes.capsule,
                    color = if (isSelected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.sizeIn(minHeight = MinTouchTarget)) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SkillSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .fillMaxWidth()
            .testTag("skill_search_field"),
        singleLine = true,
        shape = TeamilyShapes.capsule,
        placeholder = { Text(stringResource(R.string.skill_library_search_hint)) },
        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
    )
}

@Composable
private fun BrowseTab(
    state: SkillCatalogState,
    readOnly: Boolean,
    onDetails: (CatalogSkill) -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    Column(Modifier.fillMaxSize()) {
        SkillSearchField(
            value = state.query,
            onValueChange = state::onQueryChange,
            modifier = Modifier.padding(horizontal = spacing.gutter),
        )
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = spacing.gutter, vertical = spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            items(SKILL_CATALOG_CATEGORIES) { category ->
                FilterChip(
                    selected = state.category == category,
                    onClick = { state.selectCategory(category) },
                    label = { Text(stringResource(categoryLabelRes(category))) },
                    modifier = Modifier
                        .heightIn(min = MinTouchTarget)
                        .testTag("skill_category_$category"),
                )
            }
        }
        val gridState = rememberLazyGridState()
        val nearEnd by remember {
            derivedStateOf {
                val last = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                last >= state.items.size - 4
            }
        }
        LaunchedEffect(nearEnd, state.items.size) {
            if (nearEnd && state.canLoadMore && state.items.isNotEmpty()) state.loadMore()
        }
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Adaptive(minSize = 160.dp),
            modifier = Modifier
                .fillMaxSize()
                .testTag("skill_browse_grid"),
            contentPadding = PaddingValues(horizontal = spacing.gutter, vertical = spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            when {
                state.loading && state.items.isEmpty() ->
                    item(span = { GridItemSpan(maxLineSpan) }) { LoadingRow() }
                state.error != null ->
                    item(span = { GridItemSpan(maxLineSpan) }) { ErrorRow(state.error.orEmpty(), onRetry = state::reload) }
                state.items.isEmpty() ->
                    item(span = { GridItemSpan(maxLineSpan) }) { EmptyRow() }
            }
            items(state.items, key = { it.slug }) { skill ->
                SkillCard(
                    skill = skill,
                    added = state.isAdded(skill.slug),
                    busy = skill.slug in state.busySlugs,
                    readOnly = readOnly,
                    onDetails = { onDetails(skill) },
                    onToggle = { state.toggle(skill.slug) },
                )
            }
            if (state.loadingMore) {
                item(span = { GridItemSpan(maxLineSpan) }) { LoadingRow() }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SkillCard(
    skill: CatalogSkill,
    added: Boolean,
    busy: Boolean,
    readOnly: Boolean,
    onDetails: () -> Unit,
    onToggle: () -> Unit,
) {
    OutlinedCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("skill_card_${skill.slug}"),
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SkillIcon()
                Spacer(Modifier.width(8.dp))
                Text(
                    text = skill.slug,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.size(8.dp))
            Text(
                text = skill.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                minLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.size(8.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val detailsCd = stringResource(R.string.skill_library_details_cd, skill.slug)
                TextButton(
                    onClick = onDetails,
                    modifier = Modifier
                        .heightIn(min = MinTouchTarget)
                        .semantics { contentDescription = detailsCd },
                ) {
                    Icon(Icons.AutoMirrored.Outlined.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.skill_library_details))
                }
                AddPill(
                    title = skill.slug,
                    added = added,
                    enabled = !readOnly && !busy,
                    compact = false,
                    onClick = onToggle,
                )
            }
        }
    }
}

/**
 * The Add / ✓ Added action. Compact ("Add") in the Quick sheet, full
 * ("+ Add Skill") on a card and in Details. Always at least 48dp tall.
 */
@Composable
private fun AddPill(
    title: String,
    added: Boolean,
    enabled: Boolean,
    compact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cd = if (added) {
        stringResource(R.string.skill_library_remove_cd, title)
    } else {
        stringResource(R.string.skill_library_add_cd, title)
    }
    val label = when {
        added -> stringResource(R.string.skill_library_added)
        compact -> stringResource(R.string.skill_library_add)
        else -> stringResource(R.string.skill_library_add_skill)
    }
    val pillModifier = modifier
        .heightIn(min = MinTouchTarget)
        .semantics { contentDescription = cd }
    if (added) {
        FilledTonalButton(onClick = onClick, enabled = enabled, modifier = pillModifier, shape = TeamilyShapes.capsule) {
            Text(label, maxLines = 1)
        }
    } else {
        OutlinedButton(onClick = onClick, enabled = enabled, modifier = pillModifier, shape = TeamilyShapes.capsule) {
            Text(label, maxLines = 1)
        }
    }
}

@Composable
private fun SkillIcon() {
    Surface(
        shape = TeamilyShapes.capsule,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.size(32.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun LoadingRow() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(modifier = Modifier.size(28.dp))
    }
}

@Composable
private fun ErrorRow(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
        )
        TextButton(onClick = onRetry, modifier = Modifier.heightIn(min = MinTouchTarget)) {
            Text(stringResource(R.string.skill_library_retry))
        }
    }
}

@Composable
private fun EmptyRow() {
    Text(
        text = stringResource(R.string.skill_library_empty),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
    )
}

/* ---------------------------------------------------------------- Upload */

/** The most a skill file may hold: the backend's 64 KB body limit. */
private const val MAX_SKILL_FILE_BYTES = 60 * 1024

@Composable
private fun UploadTab(
    repository: SkillsRepository,
    readOnly: Boolean,
    onMessage: (String) -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var parsed by remember { mutableStateOf<ParsedSkillMarkdown?>(null) }
    var saving by remember { mutableStateOf(false) }
    val readFailed = stringResource(R.string.skill_library_upload_read_failed)
    val invalid = stringResource(R.string.skill_library_upload_invalid)
    val saved = stringResource(R.string.skill_library_saved)
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        val bytes = stream.readBytes()
                        if (bytes.size > MAX_SKILL_FILE_BYTES) null else bytes.toString(Charsets.UTF_8)
                    }
                }.getOrNull()
            }
            if (text == null) {
                parsed = null
                onMessage(readFailed)
                return@launch
            }
            val result = parseSkillMarkdown(text)
            if (skillSlugOf(result.name).isEmpty()) {
                parsed = null
                onMessage(invalid)
            } else {
                parsed = result
            }
        }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = spacing.gutter, vertical = spacing.sm),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        Text(
            text = stringResource(R.string.skill_library_upload_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(
            onClick = { picker.launch(arrayOf("text/markdown", "text/x-markdown", "text/plain")) },
            enabled = !readOnly,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MinTouchTarget)
                .testTag("skill_upload_pick"),
        ) {
            Icon(Icons.Outlined.UploadFile, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.skill_library_upload_pick))
        }
        parsed?.let { skill ->
            SkillPreviewCard(title = skill.name, summary = skill.description, body = skill.body)
            Button(
                onClick = {
                    saving = true
                    scope.launch {
                        val result = repository.add(
                            SkillItem(
                                id = skillSlugOf(skill.name),
                                title = skill.name,
                                summary = skill.description,
                                body = skill.body,
                            ),
                        )
                        saving = false
                        when (result) {
                            is WriteResult.Success -> {
                                parsed = null
                                onMessage(saved)
                            }
                            is WriteResult.Failure -> onMessage(result.message)
                        }
                    }
                },
                enabled = !readOnly && !saving,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MinTouchTarget),
            ) {
                Text(stringResource(R.string.skill_library_save))
            }
        }
    }
}

@Composable
private fun SkillPreviewCard(title: String, summary: String, body: String) {
    OutlinedCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("skill_preview_card"),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = stringResource(R.string.skill_library_preview_title),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (summary.isNotBlank()) {
                Text(text = summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text(
                text = formatChatMarkdown(body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

/* ---------------------------------------------------------------- Create */

@Composable
private fun CreateTab(
    repository: SkillsRepository,
    readOnly: Boolean,
    onMessage: (String) -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scope = rememberCoroutineScope()
    var title by rememberSaveable { mutableStateOf("") }
    var prompt by rememberSaveable { mutableStateOf("") }
    var generating by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf<SkillItem?>(null) }
    val failed = stringResource(R.string.skill_library_generate_failed)
    val saved = stringResource(R.string.skill_library_saved)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = spacing.gutter, vertical = spacing.sm),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        OutlinedTextField(
            value = title,
            onValueChange = { title = it.take(100) },
            enabled = !readOnly,
            singleLine = true,
            placeholder = { Text(stringResource(R.string.skill_library_create_title_hint)) },
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = prompt,
            onValueChange = { prompt = it.take(2000) },
            enabled = !readOnly,
            minLines = 3,
            placeholder = { Text(stringResource(R.string.skill_library_create_hint)) },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("skill_create_prompt"),
        )
        Button(
            onClick = {
                generating = true
                scope.launch {
                    try {
                        val skill = repository.generateSkill(prompt.trim(), title.trim())
                        draft = skill.copy(id = skillSlugOf(skill.title.ifBlank { title }))
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        onMessage((e as? ApiError)?.userMessage ?: failed)
                    } finally {
                        generating = false
                    }
                }
            },
            enabled = !readOnly && !generating && prompt.isNotBlank(),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MinTouchTarget)
                .testTag("skill_generate"),
        ) {
            Icon(Icons.Outlined.AutoAwesome, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(
                if (generating) stringResource(R.string.skill_library_generating)
                else stringResource(R.string.skill_library_generate),
            )
        }
        draft?.let { skill ->
            SkillPreviewCard(title = skill.title, summary = skill.summary, body = skill.body)
            Button(
                onClick = {
                    saving = true
                    scope.launch {
                        val result = repository.add(skill)
                        saving = false
                        when (result) {
                            is WriteResult.Success -> {
                                draft = null
                                prompt = ""
                                title = ""
                                onMessage(saved)
                            }
                            is WriteResult.Failure -> onMessage(result.message)
                        }
                    }
                },
                enabled = !readOnly && !saving && skill.id.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MinTouchTarget),
            ) {
                Text(stringResource(R.string.skill_library_save))
            }
        }
    }
}

/* ---------------------------------------------------------------- Installed */

@Composable
private fun InstalledTab(
    repository: SkillsRepository,
    installed: List<SkillItem>?,
    readOnly: Boolean,
    onMessage: (String) -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scope = rememberCoroutineScope()
    val repoState by repository.state.collectAsState()
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("skill_installed_list"),
        contentPadding = PaddingValues(vertical = spacing.sm),
    ) {
        when {
            installed == null && repoState is SkillsUiState.Error -> item {
                ErrorRow(
                    (repoState as SkillsUiState.Error).message,
                    onRetry = { scope.launch { repository.load() } },
                )
            }
            installed == null -> item { LoadingRow() }
            installed.isEmpty() -> item {
                Text(
                    text = stringResource(R.string.skill_library_installed_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(spacing.gutter),
                )
            }
            else -> items(installed, key = { it.id }) { skill ->
                InstalledRow(
                    skill = skill,
                    readOnly = readOnly,
                    onToggle = { on ->
                        scope.launch {
                            val result = repository.setEnabled(skill, on)
                            if (result is WriteResult.Failure) onMessage(result.message)
                        }
                    },
                    onDelete = {
                        scope.launch {
                            val result = repository.delete(skill.id)
                            if (result is WriteResult.Failure) onMessage(result.message)
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun InstalledRow(
    skill: SkillItem,
    readOnly: Boolean,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val toggleCd = stringResource(R.string.skill_library_toggle_cd, skill.title.ifBlank { skill.id })
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .sizeIn(minHeight = 56.dp)
            .padding(start = spacing.gutter, end = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .sizeIn(minHeight = MinTouchTarget)
                .toggleable(
                    value = skill.enabled,
                    enabled = !readOnly,
                    role = Role.Switch,
                    onValueChange = onToggle,
                )
                .semantics { contentDescription = toggleCd },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = skill.title.ifBlank { skill.id },
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val sub = if (skill.isStarter) stringResource(R.string.skill_library_starter) else skill.summary
                if (sub.isNotBlank()) {
                    Text(
                        text = sub,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Switch(checked = skill.enabled, onCheckedChange = null, enabled = !readOnly)
        }
        if (!readOnly && !skill.isStarter) {
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Outlined.DeleteOutline,
                    contentDescription = stringResource(R.string.skill_library_delete_cd, skill.title.ifBlank { skill.id }),
                )
            }
        } else {
            Spacer(Modifier.width(MinTouchTarget))
        }
    }
}

/* ============================================================================
 *  Part 3 — Skill Details sheet
 * ==========================================================================*/

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SkillDetailsSheet(
    skill: CatalogSkill,
    repository: SkillsRepository,
    added: Boolean,
    busy: Boolean,
    isReadOnly: Boolean,
    onToggle: () -> Unit,
    onDismiss: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val loadFailed = stringResource(R.string.skill_details_load_failed)
    var body by remember(skill.slug) { mutableStateOf(skill.bodyMd) }
    var version by remember(skill.slug) { mutableStateOf(skill.version) }
    var error by remember(skill.slug) { mutableStateOf<String?>(null) }
    var attempt by remember(skill.slug) { mutableIntStateOf(0) }
    LaunchedEffect(skill.slug, attempt) {
        if (body != null) return@LaunchedEffect
        error = null
        try {
            val full = repository.fetchCatalogSkill(skill.slug)
            body = full.bodyMd.orEmpty()
            if (full.version.isNotBlank()) version = full.version
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = (e as? ApiError)?.userMessage ?: loadFailed
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("skill_details_sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = spacing.lg),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = spacing.gutter, end = spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SkillIcon()
                Spacer(Modifier.width(spacing.md))
                Text(
                    text = skill.slug,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (version.isNotBlank()) {
                    Spacer(Modifier.width(spacing.sm))
                    Surface(
                        shape = TeamilyShapes.capsule,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ) {
                        Text(
                            text = stringResource(R.string.skill_details_version, version),
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.skill_details_close_cd))
                }
            }
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(vertical = spacing.sm),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = 480.dp),
            ) {
                val text = body
                when {
                    error != null -> ErrorRow(error.orEmpty(), onRetry = { attempt++ })
                    text == null -> LoadingRow()
                    else -> Text(
                        text = formatChatMarkdown(text),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = spacing.gutter)
                            .testTag("skill_details_body"),
                    )
                }
            }
            if (!isReadOnly) {
                Spacer(Modifier.size(spacing.md))
                AddPill(
                    title = skill.slug,
                    added = added,
                    enabled = !busy,
                    compact = false,
                    onClick = onToggle,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.gutter),
                )
            }
        }
    }
}
