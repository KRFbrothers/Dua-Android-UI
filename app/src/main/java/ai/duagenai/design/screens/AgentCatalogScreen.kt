package ai.duagenai.design.screens

import ai.duagenai.design.R
import androidx.activity.compose.BackHandler
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.ui.MinTouchTarget
import ai.duagenai.design.core.ui.DuaSwitchRow
import ai.duagenai.design.core.ui.duaFieldColors
import ai.duagenai.design.duaavatar.AgentSilhouette
import ai.duagenai.design.duaavatar.AgentSwatch
import ai.duagenai.design.duaavatar.DuaProfileCard
import ai.duagenai.design.duaavatar.DuaProfileColorCard
import ai.duagenai.design.duaavatar.DuaProfilePreview
import ai.duagenai.design.duaavatar.DuaProfileShapeCard
import ai.duagenai.design.data.AgentCatalogItem
import ai.duagenai.design.data.AgentsRepository
import ai.duagenai.design.data.ApiError
import ai.duagenai.design.data.CATALOG_PAGE_SIZE
import ai.duagenai.design.data.CircleProfile
import ai.duagenai.design.data.TEAM_MAX_MEMBERS
import ai.duagenai.design.data.TEAM_TITLE_MAX
import ai.duagenai.design.data.TeamCreateRequest
import ai.duagenai.design.data.TeamTemplate
import ai.duagenai.design.data.WriteResult
import ai.duagenai.design.data.nextCatalogOffset
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.DuaChip
import ai.duagenai.design.core.ui.DuaAvatar
import ai.duagenai.design.core.ui.DuaCard
import ai.duagenai.design.core.ui.DuaIconButton

/* ============================================================================
 *  Agent catalog — ready-made agents over the backend's agent catalog
 *  (`GET /api/agents/catalog`, `GET /api/agents/catalog/:slug`,
 *  `POST /api/agents/install`).
 *
 *  "Chat" installs the agent into the caller's own agents (skipped when it is
 *  already installed, so an edited copy is never overwritten) and then opens
 *  its thread on the shared `chat/{chatId}` route, the same way an agent row
 *  on the Agents tab does. All calls go through [AgentsRepository].
 * ==========================================================================*/

/** Catalog categories, in the order the chip row shows them. "all" sends no filter. */
val AGENT_CATALOG_CATEGORIES: List<String> = listOf(
    "all",
    "productivity",
    "engineering",
    "design",
    "content",
    "marketing",
    "sales",
    "finance",
    "research",
    "education",
    "support",
    "life",
)

private fun agentCategoryLabelRes(category: String): Int = when (category) {
    "productivity" -> R.string.agent_category_productivity
    "engineering" -> R.string.agent_category_engineering
    "design" -> R.string.agent_category_design
    "content" -> R.string.agent_category_content
    "marketing" -> R.string.agent_category_marketing
    "sales" -> R.string.agent_category_sales
    "finance" -> R.string.agent_category_finance
    "research" -> R.string.agent_category_research
    "education" -> R.string.agent_category_education
    "support" -> R.string.agent_category_support
    "life" -> R.string.agent_category_life
    else -> R.string.agent_category_all
}

/** How long the search field waits after the last keystroke before asking the server. */
internal const val AGENT_SEARCH_DEBOUNCE_MS = 300L

/**
 * The catalog list, paging and the busy set for the Chat buttons.
 *
 * Plain Compose state, no ViewModel: it lives as long as the screen that
 * remembers it, and every network call goes through [repository].
 */
@Stable
class AgentCatalogState(
    private val repository: AgentsRepository,
    private val scope: CoroutineScope,
    private val loadFailedText: String,
    private val pageSize: Int = CATALOG_PAGE_SIZE,
) {
    var query by mutableStateOf("")
        private set
    var category by mutableStateOf(AGENT_CATALOG_CATEGORIES.first())
        private set
    var items by mutableStateOf<List<AgentCatalogItem>>(emptyList())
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

    private var nextOffset: Int? = 0
    private var generation = 0
    private var loadJob: Job? = null

    val canLoadMore: Boolean get() = nextOffset != null && !loading && !loadingMore && error == null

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
                items = page.agents
                total = page.total
                nextOffset = nextCatalogOffset(page.agents.size, page.total, page.agents.size, pageSize)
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

    /** Appends the next page, once, if there is one. */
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
                items = items + page.agents.filterNot { it.slug in known }
                total = page.total
                nextOffset = nextCatalogOffset(items.size, page.total, page.agents.size, pageSize)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (gen == generation) message = (e as? ApiError)?.userMessage ?: loadFailedText
            } finally {
                if (gen == generation) loadingMore = false
            }
        }
    }

    /**
     * The Chat button: installs [item] when it is not installed yet, then calls
     * [onReady] with the agent id and name to open its thread. An installed
     * agent opens straight away, so the user's own edits are kept.
     */
    fun startChat(item: AgentCatalogItem, onReady: (id: String, name: String) -> Unit) {
        if (item.installed) {
            onReady(item.slug, item.name)
            return
        }
        if (item.slug in busySlugs) return
        busySlugs = busySlugs + item.slug
        scope.launch {
            try {
                val (agent, result) = repository.install(item.slug)
                when (result) {
                    is WriteResult.Success -> {
                        items = items.map { if (it.slug == item.slug) it.copy(installed = true) else it }
                        onReady(agent?.id ?: item.slug, agent?.name?.ifBlank { null } ?: item.name)
                    }
                    is WriteResult.Failure -> message = result.message
                }
            } finally {
                busySlugs = busySlugs - item.slug
            }
        }
    }
}

/**
 * Remembers an [AgentCatalogState] and re-queries the server
 * [AGENT_SEARCH_DEBOUNCE_MS] after the last keystroke.
 */
@Composable
fun rememberAgentCatalogState(repository: AgentsRepository): AgentCatalogState {
    val scope = rememberCoroutineScope()
    val loadFailed = stringResource(R.string.agent_catalog_load_failed)
    val state = remember(repository) { AgentCatalogState(repository, scope, loadFailed) }
    LaunchedEffect(state) {
        var first = true
        snapshotFlow { state.query }
            .distinctUntilChanged()
            .collect {
                if (!first) delay(AGENT_SEARCH_DEBOUNCE_MS)
                first = false
                state.reload()
            }
    }
    return state
}

/**
 * The full catalog page: search, category chips, agent cards with a Chat
 * button, a Load more row, and a preview sheet with the agent's prompt.
 */
@Composable
fun AgentCatalogScreen(
    repository: AgentsRepository,
    onBack: () -> Unit,
    onOpenChat: (chatId: String, title: String) -> Unit,
    modifier: Modifier = Modifier,
    /** The friend circle for the team create pane (`GET /api/profiles`). Empty by default. */
    loadCircle: suspend () -> List<CircleProfile> = { emptyList() },
    /** The signed-in account id, so the create pane does not offer the creator as a friend. */
    loadAccountId: suspend () -> String? = { null },
) {
    val spacing = LocalDuaGenAISpacing.current
    var showTeams by rememberSaveable { mutableStateOf(false) }
    var createFor by remember { mutableStateOf<TeamTemplate?>(null) }
    createFor?.let { template ->
        TeamCreatePane(
            template = template,
            repository = repository,
            loadCircle = loadCircle,
            loadAccountId = loadAccountId,
            onBack = { createFor = null },
            onCreated = { id, title ->
                createFor = null
                onOpenChat(id, title)
            },
            modifier = modifier,
        )
        return
    }
    val state = rememberAgentCatalogState(repository)
    val snackbar = remember { SnackbarHostState() }
    var detailsFor by remember { mutableStateOf<AgentCatalogItem?>(null) }
    val pendingMessage = state.message
    LaunchedEffect(pendingMessage) {
        if (pendingMessage != null) {
            state.consumeMessage()
            snackbar.showSnackbar(pendingMessage)
        }
    }
    val chat: (AgentCatalogItem) -> Unit = { item ->
        state.startChat(item) { id, name ->
            detailsFor = null
            onOpenChat(id, name)
        }
    }

    Scaffold(
        modifier = modifier.testTag("agent_catalog_screen"),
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
                        contentDescription = stringResource(R.string.agent_catalog_back_cd),
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.agent_catalog_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.agent_catalog_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
    ) { inner ->
        Column(
            modifier = Modifier
                .padding(inner)
                .fillMaxSize(),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = spacing.gutter, vertical = spacing.xs),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                DuaChip(
                    selected = !showTeams,
                    onClick = { showTeams = false },
                    label = stringResource(R.string.agent_catalog_view_agents),
                    modifier = Modifier
                        .testTag("agent_catalog_view_agents"),
                )
                DuaChip(
                    selected = showTeams,
                    onClick = { showTeams = true },
                    label = stringResource(R.string.agent_catalog_view_teams),
                    modifier = Modifier
                        .testTag("agent_catalog_view_teams"),
                )
            }
            if (showTeams) {
                TeamTemplatesList(repository = repository, onCreate = { createFor = it })
                return@Column
            }
            OutlinedTextField(
                value = state.query,
                onValueChange = state::onQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.gutter, vertical = spacing.sm)
                    .testTag("agent_catalog_search"),
                singleLine = true,
                shape = TeamilyShapes.capsule,
                placeholder = { Text(stringResource(R.string.agent_catalog_search_hint)) },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            )
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = spacing.gutter, vertical = spacing.xs),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                items(AGENT_CATALOG_CATEGORIES) { category ->
                    DuaChip(
                        selected = state.category == category,
                        onClick = { state.selectCategory(category) },
                        label = stringResource(agentCategoryLabelRes(category)),
                        modifier = Modifier
                            .testTag("agent_category_$category"),
                    )
                }
            }
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("agent_catalog_list"),
                contentPadding = PaddingValues(
                    start = spacing.gutter,
                    end = spacing.gutter,
                    top = spacing.sm,
                    bottom = spacing.lg,
                ),
                verticalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                when {
                    state.loading && state.items.isEmpty() -> item { AgentCatalogLoadingRow() }
                    state.error != null -> item {
                        AgentCatalogErrorRow(state.error.orEmpty(), onRetry = state::reload)
                    }
                    state.items.isEmpty() -> item { AgentCatalogEmptyRow() }
                }
                items(state.items, key = { it.slug }) { agent ->
                    AgentCatalogCard(
                        agent = agent,
                        busy = agent.slug in state.busySlugs,
                        onDetails = { detailsFor = agent },
                        onChat = { chat(agent) },
                    )
                }
                if (state.loadingMore) {
                    item { AgentCatalogLoadingRow() }
                } else if (state.canLoadMore && state.items.isNotEmpty()) {
                    item {
                        TextButton(
                            onClick = state::loadMore,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = MinTouchTarget)
                                .testTag("agent_catalog_load_more"),
                        ) {
                            Text(stringResource(R.string.agent_catalog_load_more))
                        }
                    }
                }
            }
        }
    }

    detailsFor?.let { agent ->
        AgentCatalogDetailsSheet(
            agent = state.items.firstOrNull { it.slug == agent.slug } ?: agent,
            repository = repository,
            busy = agent.slug in state.busySlugs,
            onChat = chat,
            onDismiss = { detailsFor = null },
        )
    }
}

/**
 * What Create on the team pane sends, or null while Create must stay off: a name of 1 to
 * [TEAM_TITLE_MAX] characters (spaces collapsed), at most [TEAM_MAX_MEMBERS] friends, and a template
 * whose agents are all still in the catalog. The template's agents are sent as chosen by the template.
 */
internal fun teamCreateRequest(template: TeamTemplate, title: String, memberIds: Collection<String>): TeamCreateRequest? {
    val name = title.trim().replace(Regex("\\s+"), " ")
    if (name.isEmpty() || name.length > TEAM_TITLE_MAX) return null
    if (memberIds.size > TEAM_MAX_MEMBERS || !template.creatable) return null
    return TeamCreateRequest(templateSlug = template.slug, title = name, memberIds = memberIds.toList())
}

/** How many agent avatars a team card stacks before the "+N" circle. */
private const val TEAM_STACK_MAX = 4

/** True when [template] matches the search [query] by name, description, category or tag. */
internal fun teamTemplateMatches(template: TeamTemplate, query: String): Boolean {
    val needle = query.trim()
    if (needle.isEmpty()) return true
    return template.name.contains(needle, ignoreCase = true) ||
        template.description.contains(needle, ignoreCase = true) ||
        template.category.contains(needle, ignoreCase = true) ||
        template.tags.any { it.contains(needle, ignoreCase = true) }
}

/**
 * The Teams view: ready-made team templates as Penpot "Agent Teams" cards,
 * each with a Create pill. Shared by the Agents tab's Agent Teams sub-tab and
 * the catalog's Teams view. [query] filters the loaded templates.
 */
@Composable
internal fun TeamTemplatesList(
    repository: AgentsRepository,
    onCreate: (TeamTemplate) -> Unit,
    modifier: Modifier = Modifier,
    query: String = "",
    contentPadding: PaddingValues? = null,
) {
    val spacing = LocalDuaGenAISpacing.current
    val loadFailed = stringResource(R.string.team_templates_load_failed)
    var templates by remember { mutableStateOf<List<TeamTemplate>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    LaunchedEffect(repository, attempt) {
        error = null
        try {
            templates = repository.fetchTeamTemplates()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = (e as? ApiError)?.userMessage ?: loadFailed
        }
    }
    val shown = templates?.filter { teamTemplateMatches(it, query) }
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("team_templates_list"),
        contentPadding = contentPadding
            ?: PaddingValues(start = spacing.gutter, end = spacing.gutter, top = spacing.sm, bottom = spacing.lg),
        verticalArrangement = Arrangement.spacedBy(spacing.s14),
    ) {
        when {
            error != null -> item { AgentCatalogErrorRow(error.orEmpty(), onRetry = { attempt++ }) }
            shown == null -> item { AgentCatalogLoadingRow() }
            shown.isEmpty() -> item {
                Text(
                    text = stringResource(R.string.team_templates_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(spacing.lg),
                )
            }
        }
        items(shown.orEmpty(), key = { it.slug }) { template ->
            TeamTemplateCard(template = template, onCreate = { onCreate(template) })
        }
    }
}

/**
 * One team template card (Penpot Agent Teams board): the category in small
 * capitals over the name, an outlined Create pill, two lines of description,
 * a stack of agent avatars with the agent count, and the template's tags.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TeamTemplateCard(template: TeamTemplate, onCreate: () -> Unit) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    val createCd = stringResource(R.string.team_create_cd, template.name)
    DuaCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("team_template_card_${template.slug}"),
    ) {
        Column(
            modifier = Modifier.padding(start = spacing.s12, end = spacing.smd, top = spacing.smd, bottom = spacing.s12),
            verticalArrangement = Arrangement.spacedBy(spacing.smd),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(top = spacing.xs)) {
                    if (template.category.isNotBlank()) {
                        Text(
                            text = stringResource(agentCategoryLabelRes(template.category)).uppercase(),
                            style = DuaGenAITextStyles.eyebrow,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                    Text(
                        text = template.name,
                        style = DuaGenAITextStyles.cardTitle,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(spacing.smd))
                DuaButton(
                    onClick = onCreate,
                    modifier = Modifier.semantics { contentDescription = createCd },
                    enabled = template.creatable,
                ) {
                    Text(stringResource(R.string.team_create), maxLines = 1)
                }
            }
            if (template.description.isNotBlank()) {
                Text(
                    text = template.description,
                    style = DuaGenAITextStyles.cardBody,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(end = spacing.xs),
                )
            }
            if (template.agents.isNotEmpty()) {
                TeamAgentStack(template)
            }
            if (template.tags.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    template.tags.forEach { tag -> DuaChip(label = tag) }
                }
            }
            if (!template.creatable) {
                Text(
                    text = stringResource(R.string.team_agent_missing),
                    style = DuaGenAITextStyles.cardBody,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

/**
 * Overlapping agent avatars (at most [TEAM_STACK_MAX], then "+N") and, at the
 * end, the people glyph with the agent count. Read by TalkBack as one line
 * naming the agents.
 */
@Composable
private fun TeamAgentStack(template: TeamTemplate) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    val agents = template.agents
    val shown = agents.take(TEAM_STACK_MAX)
    val more = agents.size - shown.size
    val stackCd = stringResource(R.string.team_agents_cd, agents.size, agents.joinToString { it.name })
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { contentDescription = stackCd },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Each circle starts one avatar minus `smd` after the previous one, so
        // they overlap by 8dp; a 1dp `listCard` ring separates them.
        val step = sizes.iconXl - spacing.smd
        Box {
            shown.forEachIndexed { idx, agent ->
                Box(Modifier.padding(start = step * idx)) {
                    DuaAvatar(
                        seed = agent.slug,
                        size = sizes.iconXl,
                        modifier = Modifier.border(sizes.strokeThin, palette.listCard, CircleShape),
                    )
                }
            }
            if (more > 0) {
                Box(
                    modifier = Modifier
                        .padding(start = step * shown.size)
                        .size(sizes.iconXl)
                        .clip(CircleShape)
                        .background(palette.stackMore)
                        .border(sizes.strokeThin, palette.listCard, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.team_agents_more, more),
                        style = DuaGenAITextStyles.meta.copy(fontWeight = FontWeight.Bold),
                        color = palette.stackMoreInk,
                        maxLines = 1,
                    )
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Icon(
            Icons.Outlined.Group,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(sizes.iconBase),
        )
        Spacer(Modifier.width(spacing.xs))
        Text(
            text = agents.size.toString(),
            style = DuaGenAITextStyles.actionLabel,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = spacing.sm),
        )
    }
}

/**
 * The Agents tab's Agent Teams sub-tab: [TeamTemplatesList] filtered by
 * [query], and Create opens [TeamCreatePane] full screen. A team made there
 * opens its chat through [onOpenChat].
 */
@Composable
fun AgentTeamsPane(
    repository: AgentsRepository,
    query: String,
    onOpenChat: (chatId: String, title: String) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues? = null,
    loadCircle: suspend () -> List<CircleProfile> = { emptyList() },
    loadAccountId: suspend () -> String? = { null },
) {
    var createFor by remember { mutableStateOf<TeamTemplate?>(null) }
    TeamTemplatesList(
        repository = repository,
        onCreate = { createFor = it },
        modifier = modifier,
        query = query,
        contentPadding = contentPadding,
    )
    createFor?.let { template ->
        Dialog(
            onDismissRequest = { createFor = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            TeamCreatePane(
                template = template,
                repository = repository,
                loadCircle = loadCircle,
                loadAccountId = loadAccountId,
                onBack = { createFor = null },
                onCreated = { id, title ->
                    createFor = null
                    onOpenChat(id, title)
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/**
 * Creating a team from a template: its name (prefilled), its agents, and friends to add from the
 * circle. It replaces the catalog in the same window (not a dialog); Back closes it. The creator
 * pays for the team's AI replies, so there is no payment choice here.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TeamCreatePane(
    template: TeamTemplate,
    repository: AgentsRepository,
    loadCircle: suspend () -> List<CircleProfile>,
    loadAccountId: suspend () -> String?,
    onBack: () -> Unit,
    onCreated: (chatId: String, title: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val failed = stringResource(R.string.team_create_failed)
    var title by rememberSaveable(template.slug) { mutableStateOf(template.name) }
    var selected by rememberSaveable(template.slug) { mutableStateOf(listOf<String>()) }
    var friends by remember { mutableStateOf<List<CircleProfile>?>(null) }
    var creating by remember { mutableStateOf(false) }
    val request = teamCreateRequest(template, title, selected)

    BackHandler(onBack = onBack)
    LaunchedEffect(template.slug) {
        val me = try {
            loadAccountId()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        val circle = try {
            loadCircle()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
        friends = circle.filter { it.userId != me }
    }

    Scaffold(
        modifier = modifier.testTag("team_create_pane"),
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
                        contentDescription = stringResource(R.string.team_create_back_cd),
                    )
                }
                Text(
                    text = stringResource(R.string.team_create_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                DuaButton(
                    onClick = {
                        val send = request ?: return@DuaButton
                        creating = true
                        scope.launch {
                            val (team, result) = repository.createTeam(send)
                            creating = false
                            if (team != null) {
                                onCreated(team.conversationId, team.title.ifBlank { send.title.orEmpty() })
                            } else {
                                snackbar.showSnackbar((result as? WriteResult.Failure)?.message ?: failed)
                            }
                        }
                    },
                    enabled = request != null && !creating,
                    modifier = Modifier
                        .heightIn(min = MinTouchTarget)
                        .testTag("team_create_submit"),
                ) {
                    if (creating) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Text(stringResource(R.string.team_create), maxLines = 1)
                    }
                }
            }
        },
    ) { inner ->
        Column(
            modifier = Modifier
                .padding(inner)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = spacing.gutter, vertical = spacing.sm),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(TEAM_TITLE_MAX) },
                singleLine = true,
                label = { Text(stringResource(R.string.team_create_name_label)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("team_create_name"),
            )
            Text(
                text = stringResource(R.string.team_create_agents_heading),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            template.agents.forEach { agent ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DuaAvatar(seed = agent.name, size = 40.dp, initials = agentInitials(agent.name))
                    Spacer(Modifier.width(12.dp))
                    Text(agent.name, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                }
            }
            Text(
                text = stringResource(R.string.team_create_friends_heading),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            val circle = friends
            when {
                circle == null -> AgentCatalogLoadingRow()
                circle.isEmpty() -> Text(
                    text = stringResource(R.string.team_create_friends_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                else -> FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    circle.forEach { person ->
                        val name = person.displayName.ifBlank { person.userId.take(8) }
                        val cd = stringResource(R.string.team_create_friend_cd, name)
                        DuaChip(
                            selected = person.userId in selected,
                            onClick = {
                                selected = if (person.userId in selected) selected - person.userId else selected + person.userId
                            },
                            label = name,
                            modifier = Modifier
                                .semantics { contentDescription = cd },
                        )
                    }
                }
            }
            Text(
                text = stringResource(R.string.team_create_billing_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AgentCatalogCard(
    agent: AgentCatalogItem,
    busy: Boolean,
    onDetails: () -> Unit,
    onChat: () -> Unit,
) {
    val detailsCd = stringResource(R.string.agent_catalog_details_cd, agent.name)
    OutlinedCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("agent_catalog_card_${agent.slug}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onDetails)
                .semantics { contentDescription = detailsCd }
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DuaAvatar(seed = agent.name, size = 40.dp, initials = agentInitials(agent.name))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = agent.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = agent.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (agent.category.isNotBlank()) {
                    Text(
                        text = stringResource(agentCategoryLabelRes(agent.category)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            AgentChatButton(name = agent.name, installed = agent.installed, busy = busy, onClick = onChat)
        }
    }
}

/** The Chat action: tonal once the agent is installed. Always at least 48dp tall. */
@Composable
private fun AgentChatButton(
    name: String,
    installed: Boolean,
    busy: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cd = stringResource(R.string.agent_catalog_chat_cd, name)
    val buttonModifier = modifier
        .heightIn(min = MinTouchTarget)
        .semantics { contentDescription = cd }
    val content: @Composable () -> Unit = {
        if (busy) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
        } else {
            Text(stringResource(R.string.agent_catalog_chat), maxLines = 1)
        }
    }
    DuaButton(
        onClick = onClick,
        modifier = buttonModifier,
        variant = if (installed) DuaButtonVariant.Tonal else DuaButtonVariant.Primary,
        enabled = !busy,
    ) {
        content()
    }
}

/** Up to two initials from an agent name ("Code Reviewer" -> "CR"). */
internal fun agentInitials(name: String): String =
    name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.take(2)
        .joinToString("") { it.first().uppercase() }
        .ifEmpty { "?" }

@Composable
private fun AgentCatalogLoadingRow() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
            .testTag("agent_catalog_loading"),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(modifier = Modifier.size(28.dp))
    }
}

@Composable
private fun AgentCatalogErrorRow(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
            .testTag("agent_catalog_error"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
        )
        TextButton(onClick = onRetry, modifier = Modifier.heightIn(min = MinTouchTarget)) {
            Text(stringResource(R.string.agent_catalog_retry))
        }
    }
}

@Composable
private fun AgentCatalogEmptyRow() {
    Text(
        text = stringResource(R.string.agent_catalog_empty),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
            .testTag("agent_catalog_empty"),
    )
}

/** Preview of one catalog agent: description, its system prompt (lazy-loaded) and Chat. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgentCatalogDetailsSheet(
    agent: AgentCatalogItem,
    repository: AgentsRepository,
    busy: Boolean,
    onChat: (AgentCatalogItem) -> Unit,
    onDismiss: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val loadFailed = stringResource(R.string.agent_catalog_details_failed)
    var prompt by remember(agent.slug) { mutableStateOf(agent.systemPrompt) }
    var error by remember(agent.slug) { mutableStateOf<String?>(null) }
    var attempt by remember(agent.slug) { mutableIntStateOf(0) }
    LaunchedEffect(agent.slug, attempt) {
        if (prompt != null) return@LaunchedEffect
        error = null
        try {
            prompt = repository.fetchCatalogAgent(agent.slug).systemPrompt.orEmpty()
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
        modifier = Modifier.testTag("agent_catalog_details_sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = spacing.lg),
        ) {
            // Stitch "Discover Detail": a round close button, then a hero card
            // (avatar, name, version, description) and a prompt card.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.gutter),
                verticalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    DuaIconButton(
                        onClick = onDismiss,
                        contentDescription = stringResource(R.string.agent_catalog_close_cd),
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = null)
                    }
                }
                DuaCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(spacing.lg),
                        verticalArrangement = Arrangement.spacedBy(spacing.md),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            DuaAvatar(seed = agent.name, size = 48.dp, initials = agentInitials(agent.name))
                            Spacer(Modifier.width(spacing.md))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                                Text(
                                    text = agent.name,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (agent.version.isNotBlank()) {
                                    Text(
                                        text = stringResource(R.string.agent_catalog_version, agent.version),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                        Text(
                            text = agent.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                DuaCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(vertical = spacing.lg),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        Text(
                            text = stringResource(R.string.agent_catalog_prompt_heading),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = spacing.lg),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 96.dp, max = 320.dp),
                        ) {
                            val text = prompt
                            when {
                                error != null -> AgentCatalogErrorRow(error.orEmpty(), onRetry = { attempt++ })
                                text == null -> AgentCatalogLoadingRow()
                                else -> Text(
                                    text = text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .verticalScroll(rememberScrollState())
                                        .padding(horizontal = spacing.lg)
                                        .testTag("agent_catalog_details_prompt"),
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.size(spacing.md))
            AgentChatButton(
                name = agent.name,
                installed = agent.installed,
                busy = busy,
                onClick = { onChat(agent) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.gutter),
            )
        }
    }
}

private const val CreateAgentNameMaxChars = 80

/** Create Agent — uses [DuaProfilePreview], [DuaProfileColorCard], and [DuaProfileShapeCard] for avatar look. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateAgentScreen(
    modifier: Modifier = Modifier,
    onCreate: (name: String, silhouette: AgentSilhouette, swatch: AgentSwatch, description: String, prompt: String) -> Unit =
        { _, _, _, _, _ -> },
    onCancel: () -> Unit = {},
    /** Non-null shows "describe it in one line" and writes the agent's prompt with [name] and the description. */
    onGeneratePrompt: (suspend (description: String, name: String) -> String)? = null,
    /**
     * Non-null shows the "Team agent" switch (only the Dua AI owner may make
     * one). With the switch on, Create calls this instead of [onCreate].
     */
    onCreateTeam: ((name: String, silhouette: AgentSilhouette, swatch: AgentSwatch, description: String, prompt: String) -> Unit)? = null,
) {
    val spacing = LocalDuaGenAISpacing.current
    var name by rememberSaveable { mutableStateOf("") }
    var silhouette by rememberSaveable { mutableStateOf(AgentSilhouette.DEFAULT) }
    var swatch by rememberSaveable { mutableStateOf(AgentSwatch.DEFAULT) }
    var description by rememberSaveable { mutableStateOf("") }
    var prompt by rememberSaveable { mutableStateOf("") }
    var team by rememberSaveable { mutableStateOf(false) }
    var generating by remember { mutableStateOf(false) }
    var generateFailed by remember { mutableStateOf(false) }
    val generateScope = rememberCoroutineScope()
    val canCreate = name.trim().isNotEmpty()

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    DuaIconButton(
                        onClick = onCancel,
                        contentDescription = stringResource(R.string.close),
                        modifier = Modifier.padding(start = spacing.xs),
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = null)
                    }
                },
                title = {
                    Text(
                        text = stringResource(R.string.create_agent_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .navigationBarsPadding()
                    .imePadding(),
            ) {
                HorizontalDivider(color = DuaGenAITheme.colors.hairline)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.gutter, vertical = spacing.md),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = onCancel,
                        modifier = Modifier.sizeIn(minHeight = MinTouchTarget),
                    ) {
                        Text(
                            text = stringResource(R.string.look_cancel),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    DuaButton(
                        onClick = {
                            val create = onCreateTeam?.takeIf { team } ?: onCreate
                            create(name.trim(), silhouette, swatch, description.trim(), prompt.trim())
                        },
                        enabled = canCreate,
                        modifier = Modifier
                            .widthIn(min = 140.dp, max = 240.dp)
                            .sizeIn(minHeight = MinTouchTarget),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(spacing.xs))
                        Text(stringResource(R.string.create_agent_action), style = DuaGenAITextStyles.button)
                    }
                }
            }
        },
    ) { inner ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.gutter, vertical = spacing.md),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.create_agent_look_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(spacing.md))

            DuaProfilePreview(
                silhouette = silhouette,
                swatch = swatch,
                onSilhouetteChange = { silhouette = it },
                onSwatchChange = { swatch = it },
            )
            Spacer(Modifier.height(spacing.md))

            DuaProfileColorCard(
                swatch = swatch,
                onSwatchChange = { swatch = it },
            )
            Spacer(Modifier.height(spacing.md))

            DuaProfileCard {
                Text(
                    text = stringResource(R.string.create_agent_name_label),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.replace('\n', ' ').take(CreateAgentNameMaxChars) },
                    modifier = Modifier.fillMaxWidth().testTag("create_agent_name"),
                    singleLine = true,
                    shape = TeamilyShapes.card,
                    colors = duaFieldColors(),
                    placeholder = { Text(stringResource(R.string.create_agent_name_hint)) },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Done,
                    ),
                )

                if (onGeneratePrompt != null) {
                    Spacer(Modifier.height(spacing.md))
                    OutlinedTextField(
                        value = description,
                        onValueChange = {
                            description = it.take(500)
                            if (generateFailed) generateFailed = false
                        },
                        modifier = Modifier.fillMaxWidth().testTag("create_agent_describe"),
                        minLines = 2,
                        shape = TeamilyShapes.card,
                        colors = duaFieldColors(),
                        placeholder = { Text(stringResource(R.string.create_agent_describe_label)) },
                    )
                    Spacer(Modifier.height(spacing.xs))
                    DuaButton(
                        variant = DuaButtonVariant.Outline,
                        onClick = {
                            generating = true
                            generateFailed = false
                            generateScope.launch {
                                try {
                                    prompt = onGeneratePrompt(description.trim(), name.trim())
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (_: Exception) {
                                    generateFailed = true
                                } finally {
                                    generating = false
                                }
                            }
                        },
                        enabled = description.isNotBlank() && !generating,
                        modifier = Modifier.sizeIn(minHeight = MinTouchTarget).testTag("create_agent_generate"),
                    ) {
                        Text(
                            stringResource(if (generating) R.string.create_agent_generating else R.string.create_agent_generate),
                            style = DuaGenAITextStyles.button,
                        )
                    }
                    if (generateFailed) {
                        Text(
                            text = stringResource(R.string.create_agent_generate_failed),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.testTag("create_agent_generate_failed"),
                        )
                    }
                    if (prompt.isNotEmpty()) {
                        Spacer(Modifier.height(spacing.xs))
                        OutlinedTextField(
                            value = prompt,
                            onValueChange = { prompt = it.take(8000) },
                            modifier = Modifier.fillMaxWidth().testTag("create_agent_prompt"),
                            minLines = 4,
                            shape = TeamilyShapes.card,
                            colors = duaFieldColors(),
                            label = { Text(stringResource(R.string.create_agent_prompt_label)) },
                        )
                    }
                }
            }

            if (onCreateTeam != null) {
                Spacer(Modifier.height(spacing.md))
                DuaProfileCard {
                    DuaSwitchRow(
                        title = stringResource(R.string.create_agent_team_title),
                        summary = stringResource(R.string.create_agent_team_summary),
                        checked = team,
                        onCheckedChange = { team = it },
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.testTag("create_agent_team"),
                    )
                }
            }

            Spacer(Modifier.height(spacing.md))
            DuaProfileShapeCard(
                silhouette = silhouette,
                onSilhouetteChange = { silhouette = it },
            )
        }
    }
}

@Preview(name = "Create Agent — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun CreateAgentLight() = DuaGenAITheme(darkTheme = false) { CreateAgentScreen() }

@Preview(name = "Create Agent — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun CreateAgentDark() = DuaGenAITheme(darkTheme = true) { CreateAgentScreen() }
