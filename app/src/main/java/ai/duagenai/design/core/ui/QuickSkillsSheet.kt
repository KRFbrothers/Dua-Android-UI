package ai.duagenai.design.core.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.model.CatalogSkill
import ai.duagenai.design.core.model.CatalogSkillDetail
import ai.duagenai.design.core.model.SkillItem
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.util.Locale

/**
 * What the Quick Skills sheet shows: the paginated catalog, filters, lazy Level-2 detail,
 * and which skills the owner has. `QuickSkillsViewModel` in `feature/chat/ui/` fills it.
 */
@Immutable
data class QuickSkillsUiState(
    val query: String = "",
    val selectedCategory: String = SKILL_CATALOG_CATEGORIES.first(),
    val installedOnly: Boolean = false,
    val categories: List<String> = SKILL_CATALOG_CATEGORIES,
    val items: List<CatalogSkill> = emptyList(),
    val total: Int = 0,
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val error: UiText? = null,
    /** Why the next page failed to load; the rows already loaded stay. */
    val moreError: UiText? = null,
    /** Why the last Add or ✓ Added tap failed; the next tap or reload clears it. */
    val toggleError: UiText? = null,
    val busySlugs: Set<String> = emptySet(),
    /** The caller's own skills (`GET /api/skills`), null until they are loaded. */
    val installed: List<SkillItem>? = null,
    /** Slug of the skill whose lazy Level-2 detail sheet is open, or null when closed. */
    val selectedSkillSlug: String? = null,
    val selectedSkillDetail: CatalogSkillDetail? = null,
    val detailLoading: Boolean = false,
    val detailError: UiText? = null,
) {
    /** Skills that are installed and switched on: the "selected" count. */
    val selectedCount: Int get() = installed?.count { it.enabled } ?: items.count { it.installed }

    val canLoadMore: Boolean get() = hasMore && !loading && !loadingMore && error == null

    fun isAdded(slug: String): Boolean {
        val own = installed?.firstOrNull { it.id == slug }
        return own?.enabled ?: (items.firstOrNull { it.slug == slug }?.installed == true)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickSkillsSheet(
    state: QuickSkillsUiState,
    onDismiss: () -> Unit,
    isReadOnly: Boolean = false,
    onQueryChange: (String) -> Unit = {},
    onSelectCategory: (String) -> Unit = {},
    onToggleInstalledOnly: () -> Unit = {},
    onToggle: (String) -> Unit = {},
    onSelectSkill: (String) -> Unit = {},
    onDismissDetail: () -> Unit = {},
    onRetryDetail: () -> Unit = {},
    onLoadMore: () -> Unit = {},
    onRetry: () -> Unit = {},
) {
    val spacing = LocalDuaGenAISpacing.current
    DuaSheet(
        onDismissRequest = onDismiss,
        sheetState =
            rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            ),
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("quick_skills_sheet"),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = spacing.lg),
        ) {
            Row(
                modifier =
                    Modifier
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
                        text =
                            stringResource(
                                R.string.quick_skills_subtitle,
                                pluralStringResource(
                                    R.plurals.quick_skills_selected,
                                    state.selectedCount,
                                    state.selectedCount,
                                ),
                                pluralStringResource(
                                    R.plurals.quick_skills_total,
                                    state.total,
                                    state.total,
                                ),
                            ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.size(spacing.sm))
            DuaSearchField(
                query = state.query,
                onQueryChange = onQueryChange,
                placeholder = stringResource(R.string.skill_library_search_hint),
                inputTestTag = "skill_search_field",
                modifier = Modifier.padding(horizontal = spacing.gutter),
            )
            Spacer(Modifier.size(spacing.sm))
            CatalogFilterRow(
                categories = state.categories,
                selectedCategory = state.selectedCategory,
                installedOnly = state.installedOnly,
                onSelectCategory = onSelectCategory,
                onToggleInstalledOnly = onToggleInstalledOnly,
            )
            // Above the list, not in it, so it shows however far the list is scrolled.
            state.toggleError?.let { error ->
                Text(
                    text = error.asString(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier =
                        Modifier
                            .padding(start = spacing.gutter, end = spacing.gutter, top = spacing.sm)
                            .semantics { liveRegion = LiveRegionMode.Polite }
                            .testTag("quick_skills_toggle_error"),
                )
            }
            Spacer(Modifier.size(spacing.sm))
            val listState = rememberLazyListState()
            val itemCount by rememberUpdatedState(state.items.size)
            val nearEnd by remember {
                derivedStateOf {
                    val last =
                        listState.layoutInfo.visibleItemsInfo
                            .lastOrNull()
                            ?.index ?: 0
                    last >= itemCount - 3
                }
            }
            LaunchedEffect(nearEnd, state.items.size) {
                if (nearEnd && state.canLoadMore && state.items.isNotEmpty()) onLoadMore()
            }
            LazyColumn(
                state = listState,
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 440.dp),
            ) {
                catalogStatusItems(state, onRetry)
                items(state.items, key = { it.slug }) { skill ->
                    QuickSkillRow(
                        skill = skill,
                        added = state.isAdded(skill.slug),
                        busy = skill.slug in state.busySlugs,
                        readOnly = isReadOnly,
                        onSelect = { onSelectSkill(skill.slug) },
                        onToggle = { onToggle(skill.slug) },
                    )
                }
                if (state.loadingMore) {
                    item { LoadingRow() }
                }
                state.moreError?.let { error ->
                    item { ErrorRow(error.asString(), onRetry = onLoadMore) }
                }
            }
        }
    }

    val detailSlug = state.selectedSkillSlug
    if (detailSlug != null) {
        SkillDetailSheet(
            slug = detailSlug,
            detail = state.selectedSkillDetail,
            loading = state.detailLoading,
            error = state.detailError,
            added = state.isAdded(detailSlug),
            busy = detailSlug in state.busySlugs,
            readOnly = isReadOnly,
            onDismiss = onDismissDetail,
            onRetry = onRetryDetail,
            onToggle = { onToggle(detailSlug) },
        )
    }
}

@Composable
internal fun CatalogFilterRow(
    categories: List<String>,
    selectedCategory: String,
    installedOnly: Boolean,
    onSelectCategory: (String) -> Unit,
    onToggleInstalledOnly: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = spacing.gutter)
                .testTag("skill_catalog_filters"),
        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DuaChip(
            label = stringResource(R.string.skill_catalog_filter_installed),
            selected = installedOnly,
            onClick = onToggleInstalledOnly,
            icon = if (installedOnly) DuaIcons.Check else null,
            modifier = Modifier.testTag("skill_filter_installed"),
        )
        categories.forEach { category ->
            DuaChip(
                label = skillCategoryLabel(category),
                selected = selectedCategory == category,
                onClick = { onSelectCategory(category) },
                modifier = Modifier.testTag("skill_category_$category"),
            )
        }
    }
}

@Composable
internal fun skillCategoryLabel(category: String): String =
    when (category.lowercase(Locale.US)) {
        "all" -> stringResource(R.string.skill_catalog_category_all)
        "productivity" -> stringResource(R.string.skill_catalog_category_productivity)
        "development" -> stringResource(R.string.skill_catalog_category_development)
        "creative" -> stringResource(R.string.skill_catalog_category_creative)
        "business" -> stringResource(R.string.skill_catalog_category_business)
        "document" -> stringResource(R.string.skill_catalog_category_document)
        "communication" -> stringResource(R.string.skill_catalog_category_communication)
        "research" -> stringResource(R.string.skill_catalog_category_research)
        "automation" -> stringResource(R.string.skill_catalog_category_automation)
        else -> category.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }
    }

internal fun androidx.compose.foundation.lazy.LazyListScope.catalogStatusItems(
    state: QuickSkillsUiState,
    onRetry: () -> Unit,
) {
    when {
        state.loading && state.items.isEmpty() -> item { LoadingRow() }
        state.error != null -> item { ErrorRow(state.error.asString(), onRetry = onRetry) }
        state.items.isEmpty() -> item { EmptyRow() }
    }
}

@Composable
internal fun QuickSkillRow(
    skill: CatalogSkill,
    added: Boolean,
    busy: Boolean,
    readOnly: Boolean,
    onSelect: () -> Unit,
    onToggle: () -> Unit,
    maxDescriptionLines: Int = 2,
) {
    val spacing = LocalDuaGenAISpacing.current
    val openCd = stringResource(R.string.skill_detail_open_cd, skill.slug)
    Surface(
        shape = TeamilyShapes.lg,
        color = teamilyPalette().cardFill,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.gutter)
                .testTag("quick_skill_row_${skill.slug}"),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .sizeIn(minHeight = 56.dp)
                    .clickable(role = Role.Button, onClickLabel = openCd, onClick = onSelect)
                    .padding(horizontal = spacing.md, vertical = spacing.sm),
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
                        maxLines = maxDescriptionLines,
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
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SkillDetailSheet(
    slug: String,
    detail: CatalogSkillDetail?,
    loading: Boolean,
    error: UiText?,
    added: Boolean,
    busy: Boolean,
    readOnly: Boolean,
    onDismiss: () -> Unit,
    onRetry: () -> Unit,
    onToggle: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    DuaSheet(
        onDismissRequest = onDismiss,
        sheetState =
            rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            ),
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("skill_detail_sheet"),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = spacing.gutter, vertical = spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            when {
                loading -> {
                    LoadingRow()
                }

                error != null -> {
                    ErrorRow(error.asString(), onRetry = onRetry)
                }

                detail != null -> {
                    val skill = detail.skill
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.md),
                    ) {
                        SkillIcon()
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = skill.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.semantics { heading() },
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = skill.slug,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (detail.version.isNotBlank()) {
                                    Text(
                                        text = stringResource(R.string.skill_detail_version, detail.version),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                    if (skill.description.isNotBlank()) {
                        Text(
                            text = skill.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    if (skill.isOfficial || skill.category.isNotBlank() || skill.tags.isNotEmpty()) {
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        ) {
                            if (skill.isOfficial) {
                                DuaChip(
                                    label = stringResource(R.string.skill_detail_official_badge),
                                    icon = DuaIcons.Sparkles,
                                    selected = true,
                                )
                            }
                            if (skill.category.isNotBlank()) {
                                DuaChip(label = skillCategoryLabel(skill.category))
                            }
                            skill.tags.forEach { tag ->
                                DuaChip(label = tag, icon = DuaIcons.Tag)
                            }
                        }
                    }
                    if (skill.allowedTools.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                            Text(
                                text = stringResource(R.string.skill_detail_allowed_tools),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                            ) {
                                skill.allowedTools.forEach { tool ->
                                    DuaChip(label = tool, icon = DuaIcons.Wrench)
                                }
                            }
                        }
                    }
                    if (detail.bodyMarkdown.isNotBlank()) {
                        Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                            Text(
                                text = stringResource(R.string.skill_detail_instructions),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Surface(
                                shape = TeamilyShapes.md,
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = detail.bodyMarkdown,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(spacing.md),
                                )
                            }
                        }
                    }
                    AddPill(
                        title = slug,
                        added = added,
                        enabled = !readOnly && !busy,
                        compact = false,
                        onClick = onToggle,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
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
    val cd =
        if (added) {
            stringResource(R.string.skill_library_remove_cd, title)
        } else {
            stringResource(R.string.skill_library_add_cd, title)
        }
    val label =
        when {
            added -> stringResource(R.string.skill_library_added)
            compact -> stringResource(R.string.skill_library_add)
            else -> stringResource(R.string.skill_library_add_skill)
        }
    val pillModifier =
        modifier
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
            Icon(DuaIcons.Zap, contentDescription = null, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
internal fun LoadingRow() {
    Box(
        modifier =
            Modifier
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
internal fun ErrorRow(
    message: String,
    onRetry: () -> Unit,
) {
    Column(
        modifier =
            Modifier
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
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(16.dp),
    )
}

/** Catalog categories, in the order the chip row shows them. "all" sends no filter. */
val SKILL_CATALOG_CATEGORIES: List<String> =
    listOf(
        "all",
        "productivity",
        "development",
        "creative",
        "business",
        "document",
        "communication",
        "research",
        "automation",
    )

/** How long the search field waits after the last keystroke before asking the server. */
internal const val SKILL_SEARCH_DEBOUNCE_MS = 300L
