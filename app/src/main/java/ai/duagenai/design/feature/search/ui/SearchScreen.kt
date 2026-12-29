package ai.duagenai.design.feature.search.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.common.DUA_AI_TITLE
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.MaxContentWidth
import ai.duagenai.design.core.designsystem.TeamilyPalette
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.model.ArtifactItem
import ai.duagenai.design.core.model.DuaTaskState
import ai.duagenai.design.core.ui.AgentAvatar
import ai.duagenai.design.core.ui.DuaEmptyIcon
import ai.duagenai.design.core.ui.DuaIcons
import ai.duagenai.design.core.ui.DuaSearchField
import ai.duagenai.design.core.ui.DuaTextButton
import ai.duagenai.design.core.ui.ListLoad
import ai.duagenai.design.core.ui.ListLoadStatus
import ai.duagenai.design.core.ui.TaskStateGlyph
import ai.duagenai.design.core.ui.minTouchTarget
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import java.util.EnumMap

/** What a search result is: a chat, an agent, a Space artifact, a task or a memory. */
enum class SearchKind { Chat, Agent, Space, Task, Memory }

/**
 * The tabs under the search field (canvas `GlobalSearchAll`): All, Chats,
 * Agents, Artifacts, Files, Docs, Media, Links. The All tab shows the ones in
 * [allOrder] as cards.
 */
enum class SearchScope { All, Chats, Messages, Tasks, Agents, Memory, Artifacts, Files, Docs, Media, Links }

/**
 * The All tab's cards, top to bottom. Files, Docs, Media and Links are left out: each of their results
 * is an artifact too, so the All tab would show it twice. Their pills still filter to them.
 */
private val allOrder =
    listOf(
        SearchScope.Tasks,
        SearchScope.Agents,
        SearchScope.Chats,
        SearchScope.Messages,
        SearchScope.Memory,
        SearchScope.Artifacts,
    )

/** How many rows a section on the All tab shows before "View all". */
private const val ALL_PREVIEW_ROWS = 3

/** How many rows Recent shows before a word is typed. */
private const val RECENT_ROWS = 8

/** Dua-Duet's leading circle and avatar size on a result row. */
private val SEARCH_LEADING_SIZE = 34.dp

/**
 * One row the Search screen can show. [meta] is the grey line under the title.
 * [scopes] are the tabs it appears on; by default the one tab of its [kind].
 * [badge] is the short file type on an artifact tile (`MD`, `ZIP`), or empty.
 */
data class SearchResult(
    val id: String,
    val kind: SearchKind,
    val title: String,
    val meta: String = "",
    val scopes: Set<SearchScope> = setOf(kind.defaultScope()),
    val badge: String = "",
    val conversationId: String? = null,
    val highlightText: String? = null,
    /** A task's state, for its glyph on the row; null for every other kind. */
    val taskState: DuaTaskState? = null,
    /** An agent's saved avatar, if it has one; null for every other kind. */
    val avatar: String? = null,
)

private fun SearchKind.defaultScope(): SearchScope =
    when (this) {
        SearchKind.Chat -> SearchScope.Chats
        SearchKind.Agent -> SearchScope.Agents
        SearchKind.Space -> SearchScope.Artifacts
        SearchKind.Task -> SearchScope.Tasks
        SearchKind.Memory -> SearchScope.Memory
    }

/**
 * The search tabs a Space artifact shows on: always Artifacts, plus Files when
 * it has a stored file, Docs for a document, Media for an image or video, and
 * Links for a link.
 */
internal fun ArtifactItem.searchScopes(): Set<SearchScope> =
    buildSet {
        add(SearchScope.Artifacts)
        if (filePath != null) add(SearchScope.Files)
        if (kind == "document" || type == "Document") add(SearchScope.Docs)
        if (kind == "image" || type == "Image" || type == "Video") add(SearchScope.Media)
        if (type == "Link") add(SearchScope.Links)
    }

/** True when [trimmedQuery] is empty or appears in this result's title or meta. */
internal fun SearchResult.matchesText(trimmedQuery: String): Boolean =
    trimmedQuery.isEmpty() ||
        title.contains(trimmedQuery, ignoreCase = true) ||
        meta.contains(trimmedQuery, ignoreCase = true)

/** True when this result is in [scope] and its title or meta contains [query]. */
internal fun SearchResult.matches(
    query: String,
    scope: SearchScope,
): Boolean {
    val inScope = scope == SearchScope.All || scope in scopes
    return inScope && matchesText(query.trim())
}

/** Result of a single pass over search items: text-matched rows and per-scope match counts. */
internal data class SearchFilterPass(
    val textMatched: List<SearchResult>,
    val counts: Map<SearchScope, Int>,
)

/**
 * Filters [results] by [trimmedQuery] and counts matches across all [SearchScope] entries in one pass.
 * When [trimmedQuery] is empty, skips scanning by reusing [results] and returning an empty count map.
 */
internal fun filterAndCountSearchResults(
    results: List<SearchResult>,
    trimmedQuery: String,
): SearchFilterPass {
    if (trimmedQuery.isEmpty()) {
        return SearchFilterPass(textMatched = results, counts = emptyMap())
    }
    val matched = ArrayList<SearchResult>()
    val rawCounts = IntArray(SearchScope.entries.size)
    val allOrdinal = SearchScope.All.ordinal
    for (result in results) {
        if (!result.matchesText(trimmedQuery)) continue
        matched.add(result)
        rawCounts[allOrdinal]++
        for (itemScope in result.scopes) {
            if (itemScope != SearchScope.All) {
                rawCounts[itemScope.ordinal]++
            }
        }
    }
    val counts = EnumMap<SearchScope, Int>(SearchScope::class.java)
    for (option in SearchScope.entries) {
        counts[option] = rawCounts[option.ordinal]
    }
    return SearchFilterPass(textMatched = matched, counts = counts)
}

/**
 * Groups [shown] into non-empty `(section, items)` pairs following [allOrder] in one pass.
 * Multi-scope items appear in every matching section in [allOrder], preserving original order.
 */
internal fun groupAllSections(shown: List<SearchResult>): List<Pair<SearchScope, List<SearchResult>>> {
    if (shown.isEmpty()) return emptyList()
    val buckets = arrayOfNulls<ArrayList<SearchResult>>(SearchScope.entries.size)
    for (section in allOrder) {
        buckets[section.ordinal] = ArrayList()
    }
    for (result in shown) {
        for (itemScope in result.scopes) {
            buckets[itemScope.ordinal]?.add(result)
        }
    }
    return buildList(allOrder.size) {
        for (section in allOrder) {
            val items = buckets[section.ordinal]
            if (!items.isNullOrEmpty()) {
                add(section to items)
            }
        }
    }
}

/**
 * Builds stable `LazyColumn` keys for [items]. Unique `(kind, id)` pairs use `"${kind.name}_${id}"`;
 * duplicate pairs get a deterministic unique suffix so `LazyColumn` never throws on key collisions.
 */
internal fun searchItemKeys(items: List<SearchResult>): List<String> {
    if (items.isEmpty()) return emptyList()
    val used = HashSet<String>(items.size)
    return ArrayList<String>(items.size).apply {
        for (item in items) {
            val base = "${item.kind.name}_${item.id}"
            var candidate = base
            var suffix = 1
            while (!used.add(candidate)) {
                candidate = "$base#$suffix"
                suffix++
            }
            add(candidate)
        }
    }
}

/** The Quick actions rows. */
enum class SearchCommand { NewChat, VoiceLive, CreateAgent }

/**
 * Global search, drawn as Dua-Duet `GlobalSearchSheet`: the header, the field
 * and the scope pills, then the results as Duet section headers
 * ("QUICK ACTIONS (3)") and rows. An empty field shows Quick actions and
 * the first [RECENT_ROWS] chats, agents and artifacts as Recent.
 * A typed query on All shows up to three rows per kind with "View all", which opens that scope; the matched text is highlighted. No match shows
 * Duet's empty state with Show all and Clear search. Filtering is local over
 * [results], which the caller builds from chats, agents, Space artifacts,
 * tasks and memories. While [load] is not Loaded an empty list shows the loading
 * or error state, never "No matches"; an error also stays above partial results.
 */
@Composable
fun SearchScreen(
    results: List<SearchResult>,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onCommand: (SearchCommand) -> Unit = {},
    onOpen: (SearchResult) -> Unit = {},
    onQueryChange: ((String) -> Unit)? = null,
    load: ListLoad = ListLoad.Loaded,
    onRetry: () -> Unit = {},
    onSignIn: () -> Unit = {},
) {
    val space = LocalDuaGenAISpacing.current
    val palette = teamilyPalette()
    var query by rememberSaveable { mutableStateOf("") }
    var scope by rememberSaveable { mutableStateOf(SearchScope.All) }
    val activeScope = scope
    val q = query.trim()
    val idle = q.isEmpty() && activeScope == SearchScope.All
    val filterPass = remember(results, q) { filterAndCountSearchResults(results, q) }
    val textMatched = filterPass.textMatched
    val counts = filterPass.counts
    val shown =
        remember(textMatched, activeScope) {
            if (activeScope == SearchScope.All) textMatched else textMatched.filter { activeScope in it.scopes }
        }
    val allSections =
        remember(shown, activeScope, idle) {
            if (activeScope == SearchScope.All && !idle) groupAllSections(shown) else emptyList()
        }
    val shownWithKeys =
        remember(shown, activeScope) {
            if (activeScope != SearchScope.All) {
                val keys = searchItemKeys(shown)
                shown.mapIndexed { index, item -> keys[index] to item }
            } else {
                emptyList()
            }
        }
    // Tasks, memories and single messages wait for a word or their pill, as Duet keeps them out of the idle list.
    val recent =
        remember(results) {
            results
                .filter {
                    it.kind != SearchKind.Task && it.kind != SearchKind.Memory && SearchScope.Messages !in it.scopes
                }.take(RECENT_ROWS)
        }
    // Back from an opened result or a rotation: the field keeps its text, so its search runs again.
    LaunchedEffect(Unit) { if (query.isNotBlank()) onQueryChange?.invoke(query) }

    Column(
        modifier
            .fillMaxSize()
            .background(palette.bgLayerBase)
            .statusBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Dua-Duet `GlobalSearchSheet`: the sheet holds the header, the field, the scope pills and the results.
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(top = space.md)
                .background(MaterialTheme.colorScheme.surface, TeamilyShapes.sheetTop)
                .navigationBarsPadding()
                .testTag("global_search_sheet"),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                Modifier
                    .widthIn(max = MaxContentWidth)
                    .fillMaxSize(),
            ) {
                SearchSheetHeader(
                    matches = if (q.isEmpty() || (shown.isEmpty() && load != ListLoad.Loaded)) null else shown.size,
                    onClose = onBack,
                )
                DuaSearchField(
                    query = query,
                    onQueryChange = {
                        query = it
                        onQueryChange?.invoke(it)
                    },
                    placeholder = stringResource(R.string.search_placeholder),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = space.lg),
                    inputTestTag = "search_field",
                )
                SearchScopePills(
                    selected = activeScope,
                    counts = counts,
                    onSelect = { scope = it },
                )
                // The idle list and the All tab are short, so each is one item; a single tab can be long and draws row by row.
                LazyColumn(
                    modifier = Modifier.fillMaxSize().testTag("search_list"),
                    contentPadding = PaddingValues(start = space.lg, end = space.lg, bottom = space.xxl),
                    verticalArrangement = Arrangement.spacedBy(space.smd),
                ) {
                    if (load is ListLoad.Failed ||
                        (load == ListLoad.Loading && (if (idle) recent else shown).isEmpty())
                    ) {
                        item {
                            ListLoadStatus(
                                load = load,
                                loadingText = stringResource(R.string.search_loading),
                                retryContentDescription = stringResource(R.string.search_retry_cd),
                                onRetry = onRetry,
                                onSignIn = onSignIn,
                                tag = "search",
                            )
                        }
                    }
                    when {
                        idle -> {
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(space.smd)) {
                                    SearchSectionHeader(
                                        title = stringResource(R.string.search_quick_commands),
                                        count = SearchCommand.entries.size,
                                        modifier = Modifier.testTag("search_section_Commands"),
                                    )
                                    SearchCommand.entries.forEach { command ->
                                        SearchCommandRow(command, onClick = { onCommand(command) })
                                    }
                                    if (recent.isNotEmpty()) {
                                        SearchSectionHeader(
                                            title = stringResource(R.string.search_recent),
                                            count = recent.size,
                                            modifier = Modifier.testTag("search_section_Recent"),
                                        )
                                        recent.forEach { result ->
                                            SearchRow(result, query = "", onClick = { onOpen(result) })
                                        }
                                    }
                                }
                            }
                        }

                        shown.isEmpty() -> {
                            if (load == ListLoad.Loaded) {
                                item {
                                    SearchEmpty(
                                        query = q,
                                        onShowAll =
                                            if (activeScope !=
                                                SearchScope.All
                                            ) {
                                                ({ scope = SearchScope.All })
                                            } else {
                                                null
                                            },
                                        onClear =
                                            if (q.isNotEmpty()) {
                                                (
                                                    {
                                                        query = ""
                                                        onQueryChange?.invoke("")
                                                    }
                                                )
                                            } else {
                                                null
                                            },
                                    )
                                }
                            }
                        }

                        activeScope == SearchScope.All -> {
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(space.smd)) {
                                    allSections.forEach { (section, inSection) ->
                                        // One Column per section, so its tag covers the header and its rows.
                                        Column(
                                            Modifier.fillMaxWidth().testTag("search_section_${section.name}"),
                                            verticalArrangement = Arrangement.spacedBy(space.sm),
                                        ) {
                                            SearchSectionHeader(
                                                title = scopeLabel(section),
                                                count = inSection.size,
                                                onViewAll = { scope = section },
                                            )
                                            inSection.take(ALL_PREVIEW_ROWS).forEach { result ->
                                                SearchRow(result, q, rowIcon(section), onClick = { onOpen(result) })
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        else -> {
                            item { SearchSectionHeader(title = scopeLabel(activeScope), count = shownWithKeys.size) }
                            items(shownWithKeys, key = { it.first }) { (_, result) ->
                                SearchRow(result, q, rowIcon(activeScope), onClick = { onOpen(result) })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun scopeLabel(scope: SearchScope): String =
    stringResource(
        when (scope) {
            SearchScope.All -> R.string.search_scope_all
            SearchScope.Chats -> R.string.search_scope_chats
            SearchScope.Messages -> R.string.search_scope_messages
            SearchScope.Tasks -> R.string.search_scope_tasks
            SearchScope.Agents -> R.string.search_scope_agents
            SearchScope.Memory -> R.string.search_scope_memory
            SearchScope.Artifacts -> R.string.search_scope_artifacts
            SearchScope.Files -> R.string.search_scope_files
            SearchScope.Docs -> R.string.search_scope_docs
            SearchScope.Media -> R.string.search_scope_media
            SearchScope.Links -> R.string.search_scope_links
        },
    )

/** The row icon for a tab; null lets [SearchRow] pick from the result's kind. */
private fun rowIcon(scope: SearchScope): ImageVector? =
    when (scope) {
        SearchScope.Files -> DuaIcons.File
        SearchScope.Docs -> DuaIcons.FileText
        SearchScope.Media -> DuaIcons.Image
        SearchScope.Links -> DuaIcons.Link
        else -> null
    }

/**
 * Dua-Duet `GlobalSearchSheet` header: "Search & Commands", the line under it
 * ("Jump anywhere across your workspace", or the match count once a word is
 * typed) and the Close circle, which leaves search.
 */
@Composable
private fun SearchSheetHeader(
    matches: Int?,
    onClose: () -> Unit,
) {
    val space = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = space.s20, end = space.sm, top = space.s12, bottom = space.smd),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.search_title),
                style = DuaGenAITextStyles.innerTitle,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() }.testTag("global_search_title"),
            )
            Text(
                if (matches == null) {
                    stringResource(R.string.search_subtitle)
                } else {
                    pluralStringResource(R.plurals.search_match_count, matches, matches)
                },
                style = MaterialTheme.typography.labelMedium,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("global_search_subtitle"),
            )
        }
        val closeCd = stringResource(R.string.search_close_cd)
        Box(
            Modifier
                .size(sizes.touchTarget)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onClose)
                .testTag("global_search_close_button")
                .semantics { contentDescription = closeCd },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                DuaIcons.X,
                contentDescription = null,
                tint = palette.textSecondary,
                modifier = Modifier.size(sizes.iconBase),
            )
        }
    }
}

/**
 * One 40dp pill per [SearchScope] in a 48dp touch target, the picked one in ink on
 * canvas; once a word is typed each pill but All shows its match count.
 */
@Composable
private fun SearchScopePills(
    selected: SearchScope,
    counts: Map<SearchScope, Int>,
    onSelect: (SearchScope) -> Unit,
) {
    val space = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    val scheme = MaterialTheme.colorScheme
    // A scrolling Row, not a LazyRow: every pill stays in the semantics tree for TalkBack.
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .selectableGroup()
            .padding(horizontal = space.lg, vertical = space.xs)
            .testTag("search_tabs"),
        horizontalArrangement = Arrangement.spacedBy(space.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SearchScope.entries.forEach { option ->
            val isSelected = option == selected
            val count = counts[option]?.takeIf { option != SearchScope.All && it > 0 }
            Surface(
                shape = CircleShape,
                color = if (isSelected) palette.textPrimary else scheme.surface,
                border = BorderStroke(sizes.strokeThin, if (isSelected) palette.textPrimary else palette.borderStrong),
                modifier =
                    Modifier
                        .minTouchTarget()
                        .heightIn(min = sizes.chipHeight)
                        .clip(CircleShape)
                        .selectable(
                            selected = isSelected,
                            role = Role.Tab,
                            onClick = { onSelect(option) },
                        ).testTag("global_search_scope_${option.name.lowercase()}"),
            ) {
                Row(
                    Modifier.padding(horizontal = space.s14),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(space.xs),
                ) {
                    Text(
                        scopeLabel(option),
                        style =
                            DuaGenAITextStyles.filterChip.copy(
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            ),
                        color = if (isSelected) palette.bgCanvas else palette.textPrimary,
                        maxLines = 1,
                    )
                    if (count != null) {
                        Text(
                            count.toString(),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isSelected) palette.bgCanvas else palette.textSecondary,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Dua-Duet `GlobalSearchSectionHeader`: the section name in capitals with its
 * count ("CHATS (3)"), and "View all", which opens that scope, on the All tab.
 */
@Composable
private fun SearchSectionHeader(
    title: String,
    count: Int,
    modifier: Modifier = Modifier,
    onViewAll: (() -> Unit)? = null,
) {
    val space = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = sizes.touchTarget)
            .padding(top = space.md, start = space.xs, end = space.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.search_section_header, title.uppercase(), count),
            style = DuaGenAITextStyles.eyebrow,
            color = palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        if (onViewAll != null) {
            Text(
                stringResource(R.string.search_view_all),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = palette.accentText,
                modifier =
                    Modifier
                        .heightIn(min = sizes.touchTarget)
                        .clip(TeamilyShapes.md)
                        .clickable(role = Role.Button, onClick = onViewAll)
                        .padding(horizontal = space.smd, vertical = space.md),
            )
        }
    }
}

/** A Quick actions row: Dua-Duet `QuickCommandItem` drawn as a [SearchRowShell] with the soft green circle. */
@Composable
private fun SearchCommandRow(
    command: SearchCommand,
    onClick: () -> Unit,
) {
    val palette = teamilyPalette()
    val (icon, label, hint) =
        when (command) {
            SearchCommand.NewChat -> {
                Triple(
                    DuaIcons.MessageSquare,
                    R.string.search_cmd_new_chat,
                    R.string.search_cmd_new_chat_hint,
                )
            }

            SearchCommand.VoiceLive -> {
                Triple(DuaIcons.Mic, R.string.search_cmd_voice, R.string.search_cmd_voice_hint)
            }

            SearchCommand.CreateAgent -> {
                Triple(
                    DuaIcons.UserPlus,
                    R.string.search_cmd_agent,
                    R.string.search_cmd_agent_hint,
                )
            }
        }
    SearchRowShell(
        title = AnnotatedString(stringResource(label)),
        subtitle = AnnotatedString(stringResource(hint)),
        onClick = onClick,
        modifier = Modifier.testTag("search_cmd_${command.name}"),
        leading = { LeadingCircle(icon, tint = palette.accentText, background = palette.accentSoft) },
    )
}

/** One result as a Dua-Duet `GlobalSearchRow`: the agent's avatar or the kind's icon, the title and the grey meta line. */
@Composable
private fun SearchRow(
    result: SearchResult,
    query: String,
    icon: ImageVector? = null,
    onClick: () -> Unit,
) {
    SearchRowShell(
        title = highlight(result.title, query),
        subtitle = if (result.meta.isBlank()) null else highlightSnippet(result.meta, query),
        badge = result.badge.takeIf { it.isNotBlank() },
        onClick = onClick,
        modifier = Modifier.testTag("search_result_${result.kind.name}_${result.id}"),
        leading = {
            val state = result.taskState
            if (result.kind == SearchKind.Agent && icon == null) {
                AgentAvatar(result.id, result.avatar, size = SEARCH_LEADING_SIZE, contentDescription = null)
            } else if (state != null) {
                // Dua-Duet: a task's row leads with its state glyph in the muted circle.
                Box(
                    Modifier
                        .size(SEARCH_LEADING_SIZE)
                        .clip(CircleShape)
                        .background(teamilyPalette().surfaceRecessed),
                    contentAlignment = Alignment.Center,
                ) {
                    TaskStateGlyph(state)
                }
            } else {
                LeadingCircle(
                    icon ?: when (result.kind) {
                        SearchKind.Chat -> DuaIcons.MessageSquare
                        SearchKind.Agent -> DuaIcons.UserPlus
                        SearchKind.Space -> DuaIcons.FileText
                        SearchKind.Task -> DuaIcons.ListChecks
                        SearchKind.Memory -> DuaIcons.Lightbulb
                    },
                )
            }
        },
    )
}

/**
 * Dua-Duet `GlobalSearchRow`: a 16dp-rounded row on the canvas with a hairline,
 * the leading circle, the title and subtitle, an optional badge and a chevron.
 */
@Composable
private fun SearchRowShell(
    title: AnnotatedString,
    subtitle: AnnotatedString?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badge: String? = null,
    trailingIcon: ImageVector = DuaIcons.ChevronRight,
    leading: @Composable () -> Unit,
) {
    val space = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    Surface(
        onClick = onClick,
        shape = TeamilyShapes.lg,
        color = palette.bgCanvas,
        border = BorderStroke(sizes.strokeThin, palette.border),
        modifier = modifier.fillMaxWidth().heightIn(min = 60.dp),
    ) {
        Row(
            Modifier.padding(horizontal = space.s12, vertical = space.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(space.s12),
        ) {
            leading()
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = DuaGenAITextStyles.pillLabel,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle != null) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (badge != null) {
                Surface(shape = TeamilyShapes.capsule, color = palette.surfaceRecessed) {
                    Text(
                        badge,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textSecondary,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = space.smd, vertical = space.xs),
                    )
                }
            }
            Icon(
                trailingIcon,
                contentDescription = null,
                tint = palette.textSecondary,
                modifier = Modifier.size(sizes.iconChevron),
            )
        }
    }
}

/** Dua-Duet's 34dp leading circle behind an 18dp icon. */
@Composable
private fun LeadingCircle(
    icon: ImageVector,
    tint: Color = teamilyPalette().textPrimary,
    background: Color = teamilyPalette().surfaceRecessed,
) {
    Box(
        Modifier
            .size(SEARCH_LEADING_SIZE)
            .clip(CircleShape)
            .background(background),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
    }
}

/**
 * Dua-Duet empty state: a muted circle with the search-off icon, "No matches
 * for …" (or "Nothing here yet"), a hint, and Show all / Clear search.
 */
@Composable
private fun SearchEmpty(
    query: String,
    onShowAll: (() -> Unit)?,
    onClear: (() -> Unit)?,
) {
    val space = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = space.xxl, vertical = 40.dp)
            .testTag("search_empty"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(space.md),
    ) {
        Surface(
            shape = CircleShape,
            color = palette.accentSoft,
            modifier = Modifier.size(sizes.emptyIconCircle),
        ) {
            Box(contentAlignment = Alignment.Center) { DuaEmptyIcon(DuaIcons.SearchX) }
        }
        Text(
            if (query.isEmpty()) {
                stringResource(R.string.search_empty_none)
            } else {
                stringResource(
                    R.string.search_empty_for,
                    query,
                )
            },
            style = DuaGenAITextStyles.innerTitle,
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            stringResource(R.string.search_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textSecondary,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(space.smd)) {
            if (onShowAll != null) {
                DuaTextButton(
                    onClick = onShowAll,
                    modifier = Modifier.heightIn(min = sizes.touchTarget).testTag("search_empty_show_all"),
                ) {
                    Text(stringResource(R.string.search_show_all), color = palette.accentText)
                }
            }
            if (onClear != null) {
                DuaTextButton(
                    onClick = onClear,
                    modifier = Modifier.heightIn(min = sizes.touchTarget).testTag("search_empty_clear"),
                ) {
                    Text(stringResource(R.string.search_clear), color = palette.accentText)
                }
            }
        }
    }
}

/** Characters of leading context kept before a late match in a single-line result snippet. */
internal const val SEARCH_SNIPPET_LEADING_CONTEXT = 24

/**
 * Highlight style for matched search terms: WCAG AA accent ink
 * on the soft accent surface with semi-bold emphasis, using theme tokens only.
 */
internal fun searchHighlightSpanStyle(palette: TeamilyPalette): SpanStyle =
    SpanStyle(
        color = palette.accentText,
        background = palette.accentSoft,
        fontWeight = FontWeight.SemiBold,
    )

/**
 * [text] with every case-insensitive match of [query] highlighted using theme tokens.
 * A blank query returns the text unchanged.
 */
@Composable
private fun highlight(
    text: String,
    query: String,
): AnnotatedString {
    val mark = searchHighlightSpanStyle(teamilyPalette())
    return highlightMatches(text, query, mark)
}

/**
 * Result snippet with a match-centered window (when the first match appears late in [text])
 * and every case-insensitive occurrence of [query] highlighted using theme tokens.
 */
@Composable
private fun highlightSnippet(
    text: String,
    query: String,
): AnnotatedString {
    val mark = searchHighlightSpanStyle(teamilyPalette())
    return highlightSnippet(text, query, mark)
}

/**
 * Returns a window of [text] starting near the first case-insensitive match of [query]
 * when the match starts far enough in that single-line ellipsis would otherwise clip it.
 */
internal fun snippetAroundMatch(
    text: String,
    query: String,
    leadingContext: Int = SEARCH_SNIPPET_LEADING_CONTEXT,
): String {
    val q = query.trim()
    if (q.isEmpty()) return text
    val at = text.indexOf(q, ignoreCase = true)
    if (at <= leadingContext) return text
    var start = (at - leadingContext).coerceAtLeast(0)
    val nextSpace = text.indexOf(' ', startIndex = start)
    if (nextSpace in start until at && nextSpace - start <= 10) {
        start = nextSpace + 1
    }
    val slice = text.substring(start).trimStart()
    return if (slice.isEmpty()) text else "\u2026$slice"
}

/** Pure snippet windowing + highlighting helper, kept separate so it can be unit tested. */
internal fun highlightSnippet(
    text: String,
    query: String,
    style: SpanStyle,
    leadingContext: Int = SEARCH_SNIPPET_LEADING_CONTEXT,
): AnnotatedString = highlightMatches(snippetAroundMatch(text, query, leadingContext), query, style)

/** Pure part of [highlight], kept separate so it can be unit tested. */
internal fun highlightMatches(
    text: String,
    query: String,
    style: SpanStyle,
): AnnotatedString {
    val q = query.trim()
    if (q.isEmpty()) return AnnotatedString(text)
    return buildAnnotatedString {
        var start = 0
        while (true) {
            val at = text.indexOf(q, start, ignoreCase = true)
            if (at < 0) break
            append(text.substring(start, at))
            withStyle(style) { append(text.substring(at, at + q.length)) }
            start = at + q.length
        }
        append(text.substring(start))
    }
}

@Preview(showBackground = true)
@Composable
private fun SearchScreenPreview() {
    DuaGenAITheme(darkTheme = false) {
        SearchScreen(
            results =
                listOf(
                    SearchResult("c1", SearchKind.Chat, "Roadmap planning", "Chat"),
                    SearchResult("a1", SearchKind.Agent, DUA_AI_TITLE, "Agent"),
                    SearchResult("s1", SearchKind.Space, "Launch brief", "Space · document", badge = "MD"),
                ),
        )
    }
}
