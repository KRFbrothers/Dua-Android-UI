package ai.duagenai.design.core.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.data.CATALOG_PAGE_SIZE
import ai.duagenai.design.core.model.CatalogSkill
import ai.duagenai.design.core.model.SkillItem
import ai.duagenai.design.core.data.SkillsRepository
import ai.duagenai.design.core.data.SkillsUiState
import ai.duagenai.design.core.data.WriteResult
import ai.duagenai.design.core.data.nextCatalogOffset
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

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
    /** Why the last Add or ✓ Added tap failed; the next tap or reload clears it. */
    var toggleError by mutableStateOf<String?>(null)
        private set

    /** Why the next page failed to load; the rows already loaded stay. */
    var moreError by mutableStateOf<String?>(null)
        private set

    /** The caller's own skills (`GET /api/skills`), fed from the repository. */
    var installed by mutableStateOf<List<SkillItem>?>(null)
        internal set

    private var nextOffset: Int? = 0
    private var generation = 0
    private var loadJob: Job? = null

    /** Skills that are installed and switched on: the "selected" count. */
    val selectedCount: Int get() = installed?.count { it.enabled } ?: items.count { it.installed }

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

    /** Loads page one for the current query and category, dropping any older request. */
    fun reload() {
        loadJob?.cancel()
        val gen = ++generation
        loading = true
        loadingMore = false
        error = null
        moreError = null
        toggleError = null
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
        moreError = null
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
                if (gen == generation) moreError = (e as? ApiError)?.userMessage ?: loadFailedText
            } finally {
                if (gen == generation) loadingMore = false
            }
        }
    }

    /** The Add / ✓ Added pill: off, back on, or a fresh install. */
    fun toggle(slug: String) {
        if (slug in busySlugs) return
        busySlugs = busySlugs + slug
        toggleError = null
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
                    is WriteResult.Failure -> toggleError = result.message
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickSkillsSheet(
    repository: SkillsRepository,
    onDismiss: () -> Unit,
    isReadOnly: Boolean = false,
) {
    val state = rememberSkillCatalogState(repository)
    val spacing = LocalDuaGenAISpacing.current
    DuaSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        ),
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
                        modifier = Modifier.semantics { heading() },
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
            }
            Spacer(Modifier.size(spacing.sm))
            DuaSearchField(
                query = state.query,
                onQueryChange = state::onQueryChange,
                placeholder = stringResource(R.string.skill_library_search_hint),
                inputTestTag = "skill_search_field",
                modifier = Modifier.padding(horizontal = spacing.gutter),
            )
            // Above the list, not in it, so it shows however far the list is scrolled.
            state.toggleError?.let { error ->
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier
                        .padding(start = spacing.gutter, end = spacing.gutter, top = spacing.sm)
                        .semantics { liveRegion = LiveRegionMode.Polite }
                        .testTag("quick_skills_toggle_error"),
                )
            }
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
                state.moreError?.let { error ->
                    item { ErrorRow(error, onRetry = state::loadMore) }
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

/**
 * The Add / ✓ Added action. Compact ("Add") in the Quick sheet, full
 * ("+ Add Skill") on a card and in Details. Always at least 48dp tall.
 */
@Composable
internal fun AddPill(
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
    DuaButton(
        onClick = onClick,
        modifier = pillModifier,
        variant = if (added) DuaButtonVariant.Tonal else DuaButtonVariant.Outline,
        enabled = enabled,
    ) {
        Text(label, maxLines = 1)
    }
}

@Composable
internal fun SkillIcon() {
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
internal fun LoadingRow() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        DuaLoadingIndicator(
            contentDescription = stringResource(R.string.skills_loading),
            modifier = Modifier.size(28.dp),
        )
    }
}

@Composable
internal fun ErrorRow(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        DuaStatusMessage(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
            liveRegionMode = LiveRegionMode.Assertive,
        )
        DuaTextButton(onClick = onRetry, modifier = Modifier.heightIn(min = MinTouchTarget)) {
            Text(stringResource(R.string.skill_library_retry))
        }
    }
}

@Composable
internal fun EmptyRow() {
    Text(
        text = stringResource(R.string.skill_library_empty),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
    )
}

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

/** How long the search field waits after the last keystroke before asking the server. */
internal const val SKILL_SEARCH_DEBOUNCE_MS = 300L
