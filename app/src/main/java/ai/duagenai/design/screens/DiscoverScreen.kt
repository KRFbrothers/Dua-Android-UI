@file:OptIn(kotlin.ExperimentalStdlibApi::class)

package ai.duagenai.design.screens

import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import ai.duagenai.design.core.ui.rememberUrlOpener
import ai.duagenai.design.data.AgentCatalogItem
import ai.duagenai.design.data.AgentsRepository
import ai.duagenai.design.data.ArtifactItem
import ai.duagenai.design.data.ArtifactVersionItem
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.material3.HorizontalDivider
import ai.duagenai.design.R
import androidx.compose.ui.res.stringResource
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.teamilyPalette
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.text.style.TextAlign
import ai.duagenai.design.core.designsystem.MaxContentWidth
import ai.duagenai.design.core.ui.DuaChip
import ai.duagenai.design.core.ui.DuaAvatar
import ai.duagenai.design.core.ui.DuaCard
import ai.duagenai.design.core.ui.DuaIconButton

/** The two Discover sub-tabs (Penpot Discover board). */
enum class DiscoverTab { Following, Feeds }

/**
 * The Discover tab (Penpot Discover board): a header band with the title, the
 * Following / Feeds tabs and a search row with filter and `+`; under it a row
 * of ready-made agents from the agent catalog, then the feed.
 *
 * The backend has no public posts yet (owner's choice, 5 Dec 2026): Feeds
 * shows the owner's own saved artifacts as large cards, and Following says
 * there is nothing to show. Search filters both the agents and the feed; the
 * filter sheet picks an artifact type.
 */
@Composable
fun DiscoverScreen(
    modifier: Modifier = Modifier,
    /** The app's bottom dock. The nav host passes the shared [HomeBottomNav]. */
    bottomBar: @Composable () -> Unit = {},
    /** The owner's artifacts; null while they load. */
    artifacts: List<ArtifactItem>? = emptyList(),
    /** Why the artifacts could not load, or null. */
    artifactsError: String? = null,
    onRetryArtifacts: () -> Unit = {},
    /** The agent catalog behind the agents row; null hides the row (previews). */
    catalogRepository: AgentsRepository? = null,
    /** Opens a thread on the shared chat route (a catalog agent's Chat). */
    onOpenChat: (chatId: String, title: String) -> Unit = { _, _ -> },
    /** The header `+`: starts a new chat, where artifacts are made. */
    onNewChat: () -> Unit = {},
    onFetchVersions: suspend (String) -> List<ArtifactVersionItem> = { emptyList() },
    onRevise: suspend (String, String) -> Pair<ArtifactItem, ArtifactVersionItem>? = { _, _ -> null },
    onFetchFileUrl: suspend (String) -> String? = { null },
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    var tab by rememberSaveable { mutableStateOf(DiscoverTab.Feeds) }
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(ArtifactFilter.All) }
    var categoriesOpen by rememberSaveable { mutableStateOf(false) }
    var openedId by rememberSaveable { mutableStateOf<String?>(null) }
    val urlOpener = rememberUrlOpener()
    val catalog = catalogRepository?.let { rememberAgentCatalogState(it) }
    var profileFor by remember { mutableStateOf<AgentCatalogItem?>(null) }
    LaunchedEffect(query) { catalog?.onQueryChange(query) }

    val feed = remember(artifacts, query, filter) {
        artifacts?.filter { filter.matches(it, bookmarked = it.saved) && matchesArtifactQuery(it, query) }
    }

    Scaffold(
        modifier = modifier,
        containerColor = palette.listCanvas,
        bottomBar = bottomBar,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { inner ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.listHeader)
                    .statusBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(Modifier.widthIn(max = MaxContentWidth).fillMaxWidth()) {
                    // Dua Warm "Discover": the title alone; the green "+" (a new
                    // chat, where artifacts are made) sits in the search row.
                    ListScreenHeader(title = stringResource(R.string.discover_screen_title))
                    FilterTabs(
                        labels = listOf(
                            stringResource(R.string.discover_tab_following),
                            stringResource(R.string.discover_tab_feeds),
                        ),
                        selectedIndex = tab.ordinal,
                        onSelect = { tab = DiscoverTab.entries[it] },
                    )
                    ListSearchRow(
                        query = query,
                        onQueryChange = { query = it },
                        placeholder = stringResource(R.string.discover_search_hint),
                        showFilter = true,
                        filterOpen = categoriesOpen || filter != ArtifactFilter.All,
                        onToggleFilter = { categoriesOpen = !categoriesOpen },
                        filterCd = stringResource(R.string.discover_filter_cd),
                        trailing = {
                            DuaIconButton(
                                onClick = onNewChat,
                                contentDescription = stringResource(R.string.discover_new_cd),
                                primary = true,
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(sizes.iconLg))
                            }
                        },
                    )
                    if (categoriesOpen) {
                        DiscoverCategoryChips(selected = filter, onSelect = { filter = it })
                    }
                }
            }
            HorizontalDivider(thickness = sizes.strokeThin, color = palette.listDivider)

            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                LazyColumn(
                    modifier = Modifier
                        .widthIn(max = MaxContentWidth)
                        .fillMaxSize()
                        .testTag("discover_list"),
                    contentPadding = PaddingValues(top = spacing.lg, bottom = spacing.s108),
                    verticalArrangement = Arrangement.spacedBy(spacing.lg),
                ) {
                    if (catalog != null && catalog.items.isNotEmpty()) {
                        item(key = "agents") {
                            DiscoverAgentsRow(agents = catalog.items, onOpen = { profileFor = it })
                        }
                    }
                    when {
                        tab == DiscoverTab.Following -> item(key = "following_empty") {
                            DiscoverEmpty(
                                title = stringResource(R.string.discover_no_posts_title),
                                body = stringResource(R.string.discover_no_posts_body),
                            )
                        }
                        artifactsError != null -> item(key = "error") {
                            ListErrorState(
                                message = artifactsError,
                                onRetry = onRetryArtifacts,
                                retryContentDescription = stringResource(R.string.discover_retry_cd),
                                signInContentDescription = stringResource(R.string.discover_retry_cd),
                                modifier = Modifier.fillMaxWidth().padding(spacing.lg),
                                testTag = "discover_error",
                            )
                        }
                        feed == null -> item(key = "loading") {
                            ListLoadingState(
                                contentDescription = stringResource(R.string.discover_loading_cd),
                                modifier = Modifier.fillMaxWidth().padding(spacing.xxl),
                                testTag = "discover_loading",
                            )
                        }
                        feed.isEmpty() -> item(key = "feed_empty") {
                            DiscoverEmpty(
                                title = stringResource(R.string.discover_no_posts_title),
                                body = stringResource(
                                    if (artifacts.isNullOrEmpty()) R.string.discover_feed_empty_body
                                    else R.string.discover_no_posts_body,
                                ),
                            )
                        }
                        else -> items(feed, key = { it.id }) { artifact ->
                            DiscoverFeedCard(
                                artifact = artifact,
                                onOpen = { openedId = artifact.id },
                                modifier = Modifier.padding(horizontal = spacing.lg),
                            )
                        }
                    }
                }
            }
        }
    }

    artifacts?.firstOrNull { it.id == openedId }?.let { artifact ->
        ArtifactRevisionSheet(
            artifact = artifact,
            onDismiss = { openedId = null },
            onFetchVersions = { onFetchVersions(artifact.id) },
            onRevise = { instruction -> onRevise(artifact.id, instruction) },
            onOpenFile = if (artifact.filePath != null) {
                { onFetchFileUrl(artifact.id)?.let { urlOpener.open(it) } == true }
            } else null,
        )
    }
    if (catalog != null && catalogRepository != null) {
        profileFor?.let { agent ->
            AgentCatalogDetailsSheet(
                agent = catalog.items.firstOrNull { it.slug == agent.slug } ?: agent,
                repository = catalogRepository,
                busy = agent.slug in catalog.busySlugs,
                onChat = { item ->
                    catalog.startChat(item) { id, name ->
                        profileFor = null
                        onOpenChat(id, name)
                    }
                },
                onDismiss = { profileFor = null },
            )
        }
    }
}

/** The horizontal row of catalog agents: a 60dp pastel avatar over a one-line name. */
@Composable
private fun DiscoverAgentsRow(agents: List<AgentCatalogItem>, onOpen: (AgentCatalogItem) -> Unit) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    LazyRow(
        modifier = Modifier.fillMaxWidth().testTag("discover_agents_row"),
        contentPadding = PaddingValues(horizontal = spacing.s12),
        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        items(agents, key = { it.slug }) { agent ->
            val cd = stringResource(R.string.discover_agent_cd, agent.name)
            Column(
                modifier = Modifier
                    .width(sizes.discoverAgent)
                    .clip(TeamilyShapes.md)
                    .clickable(role = Role.Button, onClick = { onOpen(agent) })
                    .semantics(mergeDescendants = true) { contentDescription = cd }
                    .padding(vertical = spacing.xs),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                DuaAvatar(seed = agent.slug, size = sizes.discoverAvatar)
                Spacer(Modifier.height(spacing.sm))
                Text(
                    text = agent.name,
                    style = DuaGenAITextStyles.chatRowTime,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * One feed card, as the Stitch "Discover" community cards: a [DuaCard] with a
 * 40dp avatar, the title and a "Kind · source" line, the image or the preview,
 * then the type and date as small static chips. The whole card opens the
 * artifact.
 */
@Composable
private fun DiscoverFeedCard(artifact: ArtifactItem, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val cd = stringResource(R.string.artifacts_row_cd, artifact.title, artifact.type)
    val meta = listOf(
        stringResource(discoverKindLabel(artifact)),
        stringResource(if (artifact.source == "chat") R.string.discover_source_chat else R.string.discover_source_saved),
    ).joinToString(" · ")
    DuaCard(
        onClick = onOpen,
        modifier = modifier
            .fillMaxWidth()
            .testTag("discover_card_${artifact.id}")
            .semantics { contentDescription = cd },
    ) {
        Column(
            modifier = Modifier.padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.s12),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DuaAvatar(seed = artifact.id, size = sizes.avatarList)
                Spacer(Modifier.width(spacing.smd))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = artifact.title,
                        style = DuaGenAITextStyles.cardTitle,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (artifact.thumbnailUrl != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(TeamilyShapes.md)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    ArtifactThumbnail(artifact, Modifier.fillMaxSize())
                }
            } else if (artifact.preview.isNotBlank()) {
                Text(
                    text = artifact.preview,
                    style = DuaGenAITextStyles.cardBody,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val tags = listOf(artifact.type, artifact.timestamp).filter { it.isNotBlank() }
            if (tags.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.smd)) {
                    tags.forEach { DuaChip(label = it) }
                }
            }
        }
    }
}

/** The eyebrow name of an artifact's kind (falls back to its type label). */
private fun discoverKindLabel(artifact: ArtifactItem): Int = when (artifact.kind.ifBlank { artifact.type.lowercase() }) {
    "website", "webpage" -> R.string.discover_kind_website
    "document" -> R.string.discover_kind_document
    "image" -> R.string.discover_kind_image
    "code" -> R.string.discover_kind_code
    "data" -> R.string.discover_kind_data
    else -> R.string.discover_kind_other
}

/** "No posts found" and one line under it, centred. */
@Composable
private fun DiscoverEmpty(title: String, body: String) {
    val spacing = LocalDuaGenAISpacing.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.xxxl, vertical = spacing.huge),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = title,
            style = DuaGenAITextStyles.cardTitle,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(spacing.xs))
        Text(
            text = body,
            style = DuaGenAITextStyles.cardBody,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * The Discover category chips, shown under the search row while the filter circle is open: one radio
 * [DuaChip] per artifact type, in a row that scrolls sideways.
 */
@Composable
private fun DiscoverCategoryChips(selected: ArtifactFilter, onSelect: (ArtifactFilter) -> Unit) {
    val spacing = LocalDuaGenAISpacing.current
    LazyRow(
        modifier = Modifier.fillMaxWidth().selectableGroup().testTag("discover_categories"),
        contentPadding = PaddingValues(start = spacing.lg, end = spacing.lg, bottom = spacing.s12),
        horizontalArrangement = Arrangement.spacedBy(spacing.smd),
    ) {
        items(ArtifactFilter.entries, key = { it.name }) { option ->
            DuaChip(
                label = option.label,
                selected = option == selected,
                onClick = { onSelect(option) },
                role = Role.RadioButton,
                modifier = Modifier.testTag("discover_filter_${option.name}"),
            )
        }
    }
}

@Preview(name = "Discover \u2014 light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun DiscoverLight() = DuaGenAITheme(darkTheme = false) { DiscoverScreen() }

@Preview(name = "Discover \u2014 dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun DiscoverDark() = DuaGenAITheme(darkTheme = true) { DiscoverScreen() }
