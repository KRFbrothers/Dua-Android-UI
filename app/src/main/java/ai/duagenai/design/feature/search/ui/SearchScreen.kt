package ai.duagenai.design.feature.search.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.MaxContentWidth
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.ui.DuaAvatar
import ai.duagenai.design.core.ui.DuaCard
import ai.duagenai.design.core.ui.DuaDivider
import ai.duagenai.design.core.ui.DuaEmptyIcon
import ai.duagenai.design.core.ui.DuaEmptyState
import ai.duagenai.design.core.ui.DuaIconButton
import ai.duagenai.design.core.ui.DuaSearchField
import ai.duagenai.design.core.model.ArtifactItem
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

/** What a search result is: a chat, an agent or a Space artifact. */
enum class SearchKind { Chat, Agent, Space }

/**
 * The tabs under the search field (canvas `GlobalSearchAll`): All, Chats,
 * Agents, Artifacts, Files, Docs, Media, Links. Every tab but [All] is also a
 * card on the All tab, in [allOrder].
 */
enum class SearchScope { All, Chats, Messages, Agents, Artifacts, Files, Docs, Media, Links }

/** The All tab's cards, top to bottom, as the canvas orders them. */
private val allOrder = listOf(
    SearchScope.Agents,
    SearchScope.Chats,
    SearchScope.Messages,
    SearchScope.Artifacts,
    SearchScope.Files,
    SearchScope.Docs,
    SearchScope.Media,
    SearchScope.Links,
)

/** How many rows a card on the All tab shows before "View all". */
private const val ALL_PREVIEW_ROWS = 3

/** How many artifact tiles the All tab's Artifacts card shows. */
private const val ALL_PREVIEW_TILES = 6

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
)

private fun SearchKind.defaultScope(): SearchScope = when (this) {
    SearchKind.Chat -> SearchScope.Chats
    SearchKind.Agent -> SearchScope.Agents
    SearchKind.Space -> SearchScope.Artifacts
}

/**
 * The search tabs a Space artifact shows on: always Artifacts, plus Files when
 * it has a stored file, Docs for a document, Media for an image or video, and
 * Links for a link.
 */
internal fun ArtifactItem.searchScopes(): Set<SearchScope> = buildSet {
    add(SearchScope.Artifacts)
    if (filePath != null) add(SearchScope.Files)
    if (kind == "document" || type == "Document") add(SearchScope.Docs)
    if (kind == "image" || type == "Image" || type == "Video") add(SearchScope.Media)
    if (type == "Link") add(SearchScope.Links)
}

/** True when this result is in [scope] and its title or meta contains [query]. */
internal fun SearchResult.matches(query: String, scope: SearchScope): Boolean {
    val inScope = scope == SearchScope.All || scope in scopes
    val q = query.trim()
    return inScope && (q.isEmpty() || title.contains(q, ignoreCase = true) || meta.contains(q, ignoreCase = true))
}

/** The quick commands card's rows. */
enum class SearchCommand { NewChat, VoiceLive, CreateAgent }

/**
 * Global search (canvas `SearchScreen`, `GlobalSearchAll`, `GlobalSearchArtifacts`,
 * `GlobalSearchMedia`, `GlobalSearchLinks`). Layered look: the Back circle and
 * the search field sit on the base layer; the tabs and the result cards sit in
 * a rounded sheet. An empty field shows Quick Commands and Recent. A typed
 * query on All shows one card per kind with "View all", which opens that tab;
 * the matched text is highlighted. Filtering is local over [results], which the
 * caller builds from chats, agents and Space artifacts.
 */
@Composable
fun SearchScreen(
    results: List<SearchResult>,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onCommand: (SearchCommand) -> Unit = {},
    onOpen: (SearchResult) -> Unit = {},
    onQueryChange: ((String) -> Unit)? = null,
) {
    val space = LocalDuaGenAISpacing.current
    val palette = teamilyPalette()
    var query by rememberSaveable { mutableStateOf("") }
    var scope by rememberSaveable { mutableStateOf(SearchScope.All) }
    val q = query.trim()
    val shown = results.filter { it.matches(q, scope) }

    Column(
        modifier
            .fillMaxSize()
            .background(palette.bgLayerBase)
            .statusBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Base layer: Back + "Search everything".
        Row(
            Modifier
                .widthIn(max = MaxContentWidth)
                .fillMaxWidth()
                .padding(start = space.homeGutter, end = space.homeGutter, top = space.md, bottom = space.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(space.sm),
        ) {
            DuaIconButton(onClick = onBack, contentDescription = stringResource(R.string.back)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(24.dp))
            }
            DuaSearchField(
                query = query,
                onQueryChange = {
                    query = it
                    onQueryChange?.invoke(it)
                },
                placeholder = stringResource(R.string.search_placeholder),
                modifier = Modifier.weight(1f),
                inputTestTag = "search_field",
            )
        }

        // Rounded sheet: tabs, then the cards.
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(palette.bgCanvas, TeamilyShapes.sheetTop)
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                Modifier
                    .widthIn(max = MaxContentWidth)
                    .fillMaxSize(),
            ) {
                SearchTabs(selected = scope, onSelect = { scope = it })
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = space.lg, vertical = space.s12),
                    verticalArrangement = Arrangement.spacedBy(space.s12),
                ) {
                    when {
                        q.isEmpty() && scope == SearchScope.All -> {
                            QuickCommandsCard(onCommand)
                            if (results.isNotEmpty()) {
                                SearchCard(title = stringResource(R.string.search_recent)) {
                                    results.forEachIndexed { index, result ->
                                        if (index > 0) DuaDivider()
                                        SearchRow(result, query = "", onClick = { onOpen(result) })
                                    }
                                }
                            }
                        }
                        shown.isEmpty() -> DuaEmptyState(
                            title = stringResource(R.string.search_empty),
                            body = stringResource(R.string.search_empty_body),
                            icon = { DuaEmptyIcon(Icons.Rounded.Search) },
                            modifier = Modifier.fillMaxWidth().testTag("search_empty"),
                        )
                        scope == SearchScope.All -> allOrder.forEach { section ->
                            val inSection = shown.filter { section in it.scopes }
                            if (inSection.isNotEmpty()) {
                                SearchCard(
                                    title = scopeLabel(section),
                                    onViewAll = { scope = section },
                                    modifier = Modifier.testTag("search_section_${section.name}"),
                                ) {
                                    if (section == SearchScope.Artifacts) {
                                        ArtifactTiles(inSection.take(ALL_PREVIEW_TILES), q, onOpen)
                                    } else {
                                        inSection.take(ALL_PREVIEW_ROWS).forEachIndexed { index, result ->
                                            if (index > 0) DuaDivider()
                                            SearchRow(result, q, rowIcon(section), onClick = { onOpen(result) })
                                        }
                                    }
                                }
                            }
                        }
                        else -> SearchCard(title = scopeLabel(scope)) {
                            shown.forEachIndexed { index, result ->
                                if (index > 0) DuaDivider()
                                SearchRow(result, q, rowIcon(scope), onClick = { onOpen(result) })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun scopeLabel(scope: SearchScope): String = stringResource(
    when (scope) {
        SearchScope.All -> R.string.search_scope_all
        SearchScope.Chats -> R.string.search_scope_chats
        SearchScope.Messages -> R.string.search_scope_messages
        SearchScope.Agents -> R.string.search_scope_agents
        SearchScope.Artifacts -> R.string.search_scope_artifacts
        SearchScope.Files -> R.string.search_scope_files
        SearchScope.Docs -> R.string.search_scope_docs
        SearchScope.Media -> R.string.search_scope_media
        SearchScope.Links -> R.string.search_scope_links
    },
)

/** The row icon for a tab; null lets [SearchRow] pick from the result's kind. */
private fun rowIcon(scope: SearchScope): ImageVector? = when (scope) {
    SearchScope.Files -> Icons.Outlined.InsertDriveFile
    SearchScope.Docs -> Icons.Outlined.Description
    SearchScope.Media -> Icons.Outlined.Image
    SearchScope.Links -> Icons.Outlined.Link
    else -> null
}

/** Canvas `gs-tabs`: text tabs with a green underline, scrolling sideways. */
@Composable
private fun SearchTabs(selected: SearchScope, onSelect: (SearchScope) -> Unit) {
    val palette = teamilyPalette()
    val scheme = MaterialTheme.colorScheme
    SecondaryScrollableTabRow(
        selectedTabIndex = selected.ordinal,
        containerColor = Color.Transparent,
        contentColor = scheme.onSurface,
        edgePadding = LocalDuaGenAISpacing.current.lg,
        indicator = {
            TabRowDefaults.SecondaryIndicator(
                modifier = Modifier.tabIndicatorOffset(selected.ordinal, matchContentSize = false),
                color = palette.tabIndicator,
            )
        },
        divider = { DuaDivider() },
        modifier = Modifier.testTag("search_tabs"),
    ) {
        SearchScope.entries.forEach { option ->
            val isSelected = option == selected
            Tab(
                selected = isSelected,
                onClick = { onSelect(option) },
                selectedContentColor = scheme.onSurface,
                unselectedContentColor = scheme.onSurfaceVariant,
                text = {
                    Text(
                        scopeLabel(option),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    )
                },
            )
        }
    }
}

/** Canvas `gs-card`: a titled card, with "View all" on the All tab. */
@Composable
private fun SearchCard(
    title: String,
    modifier: Modifier = Modifier,
    onViewAll: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val space = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    DuaCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = space.lg, end = space.lg, top = space.s12, bottom = space.xs)) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 36.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = scheme.onSurface,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                if (onViewAll != null) {
                    Row(
                        Modifier
                            .heightIn(min = 48.dp)
                            .clickable(role = Role.Button, onClick = onViewAll)
                            .padding(start = space.sm),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            stringResource(R.string.search_view_all),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = teamilyPalette().accentText,
                        )
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = teamilyPalette().accentText,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
            DuaDivider()
            content()
        }
    }
}

@Composable
private fun QuickCommandsCard(onCommand: (SearchCommand) -> Unit) {
    SearchCard(title = stringResource(R.string.search_quick_commands)) {
        SearchCommand.entries.forEachIndexed { index, command ->
            if (index > 0) DuaDivider()
            val (icon, label, shortcut) = when (command) {
                SearchCommand.NewChat -> Triple(Icons.Outlined.ChatBubbleOutline, R.string.search_cmd_new_chat, "/chat")
                SearchCommand.VoiceLive -> Triple(Icons.Outlined.Mic, R.string.search_cmd_voice, "/voice")
                SearchCommand.CreateAgent -> Triple(Icons.Outlined.PersonAdd, R.string.search_cmd_agent, "/agent")
            }
            RowShell(
                onClick = { onCommand(command) },
                modifier = Modifier.testTag("search_cmd_${command.name}"),
                leading = { IconBox(icon) },
            ) {
                Text(
                    stringResource(label),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    shortcut,
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Canvas `gs-row`: a 40dp icon box or avatar, the title and the grey meta line. */
@Composable
private fun SearchRow(
    result: SearchResult,
    query: String,
    icon: ImageVector? = null,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    RowShell(
        onClick = onClick,
        modifier = Modifier.testTag("search_result_${result.kind.name}_${result.id}"),
        leading = {
            if (result.kind == SearchKind.Agent && icon == null) {
                DuaAvatar(size = 40.dp, seed = result.title)
            } else {
                IconBox(
                    icon ?: when (result.kind) {
                        SearchKind.Chat -> Icons.Outlined.ChatBubbleOutline
                        SearchKind.Agent -> Icons.Outlined.PersonAdd
                        SearchKind.Space -> Icons.Outlined.Description
                    },
                )
            }
        },
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                highlight(result.title, query),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (result.meta.isNotBlank()) {
                Text(
                    highlight(result.meta, query),
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun RowShell(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: @Composable () -> Unit,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    val space = LocalDuaGenAISpacing.current
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = space.smd),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(space.s12),
    ) {
        leading()
        content()
    }
}

/** Canvas `gs-ic`: a 40dp rounded box behind a 20dp icon. */
@Composable
private fun IconBox(icon: ImageVector) {
    Box(
        Modifier
            .size(40.dp)
            .background(teamilyPalette().surfaceRecessed, TeamilyShapes.md),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
    }
}

/** Canvas `gs-h` / `gs-tile`: the All tab's artifacts as a sideways row of tiles. */
@Composable
private fun ArtifactTiles(items: List<SearchResult>, query: String, onOpen: (SearchResult) -> Unit) {
    val space = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    val palette = teamilyPalette()
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(top = space.s12, bottom = space.smd),
        horizontalArrangement = Arrangement.spacedBy(space.md),
    ) {
        items.forEach { result ->
            Column(
                Modifier
                    .width(128.dp)
                    .clickable(role = Role.Button, onClick = { onOpen(result) })
                    .testTag("search_result_${result.kind.name}_${result.id}"),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(84.dp)
                        .background(palette.surfaceRecessed, TeamilyShapes.lg),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Outlined.Description,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(26.dp),
                    )
                    if (result.badge.isNotBlank()) {
                        Surface(
                            shape = TeamilyShapes.capsule,
                            color = palette.bgSurface,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(space.sm),
                        ) {
                            Text(
                                result.badge,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = scheme.onSurface,
                                modifier = Modifier.padding(horizontal = space.sm),
                            )
                        }
                    }
                }
                Text(
                    highlight(result.title, query),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = space.sm),
                )
                if (result.meta.isNotBlank()) {
                    Text(
                        result.meta,
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * [text] with every case-insensitive match of [query] on the user-bubble green
 * (canvas `mark`). A blank query returns the text unchanged.
 */
@Composable
private fun highlight(text: String, query: String): AnnotatedString {
    val mark = SpanStyle(background = MaterialTheme.colorScheme.primaryContainer)
    return highlightMatches(text, query, mark)
}

/** Pure part of [highlight], kept separate so it can be unit tested. */
internal fun highlightMatches(text: String, query: String, style: SpanStyle): AnnotatedString {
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
            results = listOf(
                SearchResult("c1", SearchKind.Chat, "Roadmap planning", "Chat"),
                SearchResult("a1", SearchKind.Agent, "Dua AI", "Agent"),
                SearchResult("s1", SearchKind.Space, "Launch brief", "Space · document", badge = "MD"),
            ),
        )
    }
}
