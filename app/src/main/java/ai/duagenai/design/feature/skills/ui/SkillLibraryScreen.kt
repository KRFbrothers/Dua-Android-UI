package ai.duagenai.design.feature.skills.ui

import androidx.compose.ui.text.style.TextAlign
import ai.duagenai.design.core.ui.DuaSubScreenTopBar
import ai.duagenai.design.core.ui.DuaSheet
import ai.duagenai.design.core.ui.DuaDivider
import ai.duagenai.design.core.ui.DuaTextField
import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.ui.MinTouchTarget
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.model.CatalogSkill
import ai.duagenai.design.core.model.ParsedSkillMarkdown
import ai.duagenai.design.core.model.SkillItem
import ai.duagenai.design.core.data.SkillsRepository
import ai.duagenai.design.core.data.SkillsUiState
import ai.duagenai.design.core.data.WriteResult
import ai.duagenai.design.core.data.parseSkillMarkdown
import ai.duagenai.design.core.data.skillSlugOf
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ai.duagenai.design.core.ui.DuaSearchField
import ai.duagenai.design.core.ui.DuaSwitch
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.DuaChip
import ai.duagenai.design.core.ui.DuaSegment
import ai.duagenai.design.core.ui.DuaSegmentedControl
import ai.duagenai.design.core.ui.AddPill
import ai.duagenai.design.core.ui.EmptyRow
import ai.duagenai.design.core.ui.ErrorRow
import ai.duagenai.design.core.ui.LoadingRow
import ai.duagenai.design.core.ui.SkillCatalogState
import ai.duagenai.design.core.ui.SkillIcon
import ai.duagenai.design.core.ui.rememberSkillCatalogState
import ai.duagenai.design.core.common.formatChatMarkdown
import ai.duagenai.design.core.ui.SKILL_CATALOG_CATEGORIES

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

/* ============================================================================
 *  Part 1 — Quick Skills sheet
 * ==========================================================================*/

/* ============================================================================
 *  Part 2 — Skill Library screen
 * ==========================================================================*/

/**
 * The full Skill Library.
 *
 * @param isReadOnly true while viewing a read-only agent: a view-only banner is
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
            Column {
                DuaSubScreenTopBar(
                    title = stringResource(R.string.skill_library_title),
                    onBack = onBack,
                    backContentDescription = stringResource(R.string.skill_library_back_cd),
                )
                Text(
                    text = stringResource(R.string.skill_library_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.gutter),
                )
            }
        },
        bottomBar = {
            Column(Modifier.navigationBarsPadding()) {
                DuaDivider()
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
                    DuaButton(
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
    val segments = SkillLibraryTab.entries.map { tab ->
        DuaSegment(
            label = when (tab) {
                SkillLibraryTab.Browse -> stringResource(R.string.skill_library_tab_browse)
                SkillLibraryTab.Upload -> stringResource(R.string.skill_library_tab_upload)
                SkillLibraryTab.Create -> stringResource(R.string.skill_library_tab_create)
                SkillLibraryTab.Installed -> stringResource(R.string.skill_library_tab_installed, installedCount)
            },
            testTag = "skill_tab_${tab.name.lowercase()}",
        )
    }
    DuaSegmentedControl(
        segments = segments,
        selectedIndex = SkillLibraryTab.entries.indexOf(selected),
        onSelect = { onSelect(SkillLibraryTab.entries[it]) },
        modifier = modifier.fillMaxWidth(),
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
        DuaSearchField(
            query = state.query,
            onQueryChange = state::onQueryChange,
            placeholder = stringResource(R.string.skill_library_search_hint),
            inputTestTag = "skill_search_field",
            modifier = Modifier.padding(horizontal = spacing.gutter),
        )
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = spacing.gutter, vertical = spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            items(SKILL_CATALOG_CATEGORIES) { category ->
                DuaChip(
                    selected = state.category == category,
                    onClick = { state.selectCategory(category) },
                    label = stringResource(categoryLabelRes(category)),
                    modifier = Modifier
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
        DuaButton(
            variant = DuaButtonVariant.Outline,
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
            DuaButton(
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
            DuaDivider()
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
        DuaTextField(
            value = title,
            onValueChange = { title = it.take(100) },
            enabled = !readOnly,
            singleLine = true,
            placeholder = { Text(stringResource(R.string.skill_library_create_title_hint)) },
            modifier = Modifier.fillMaxWidth(),
        )
        DuaTextField(
            value = prompt,
            onValueChange = { prompt = it.take(2000) },
            enabled = !readOnly,
            minLines = 3,
            placeholder = { Text(stringResource(R.string.skill_library_create_hint)) },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("skill_create_prompt"),
        )
        DuaButton(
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
            DuaButton(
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
            DuaSwitch(checked = skill.enabled, onCheckedChange = null, enabled = !readOnly)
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
    DuaSheet(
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
            DuaDivider(modifier = Modifier.padding(vertical = spacing.sm))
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
