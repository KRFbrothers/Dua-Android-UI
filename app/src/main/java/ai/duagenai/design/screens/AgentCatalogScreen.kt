package ai.duagenai.design.screens

import ai.duagenai.design.R
import androidx.activity.compose.BackHandler
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.ui.MinTouchTarget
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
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
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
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
                FilterChip(
                    selected = !showTeams,
                    onClick = { showTeams = false },
                    label = { Text(stringResource(R.string.agent_catalog_view_agents)) },
                    modifier = Modifier
                        .heightIn(min = MinTouchTarget)
                        .testTag("agent_catalog_view_agents"),
                )
                FilterChip(
                    selected = showTeams,
                    onClick = { showTeams = true },
                    label = { Text(stringResource(R.string.agent_catalog_view_teams)) },
                    modifier = Modifier
                        .heightIn(min = MinTouchTarget)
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
                    FilterChip(
                        selected = state.category == category,
                        onClick = { state.selectCategory(category) },
                        label = { Text(stringResource(agentCategoryLabelRes(category))) },
                        modifier = Modifier
                            .heightIn(min = MinTouchTarget)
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

/** The Teams view: ready-made team templates, each with its agents and a Create button. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TeamTemplatesList(repository: AgentsRepository, onCreate: (TeamTemplate) -> Unit) {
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
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("team_templates_list"),
        contentPadding = PaddingValues(start = spacing.gutter, end = spacing.gutter, top = spacing.sm, bottom = spacing.lg),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        val list = templates
        when {
            error != null -> item { AgentCatalogErrorRow(error.orEmpty(), onRetry = { attempt++ }) }
            list == null -> item { AgentCatalogLoadingRow() }
            list.isEmpty() -> item {
                Text(
                    text = stringResource(R.string.team_templates_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
        items(list.orEmpty(), key = { it.slug }) { template ->
            val createCd = stringResource(R.string.team_create_cd, template.name)
            OutlinedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("team_template_card_${template.slug}"),
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = template.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            if (template.category.isNotBlank()) {
                                Text(
                                    text = stringResource(agentCategoryLabelRes(template.category)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        Button(
                            onClick = { onCreate(template) },
                            enabled = template.creatable,
                            shape = TeamilyShapes.capsule,
                            modifier = Modifier
                                .heightIn(min = MinTouchTarget)
                                .semantics { contentDescription = createCd },
                        ) {
                            Text(stringResource(R.string.team_create), maxLines = 1)
                        }
                    }
                    if (template.description.isNotBlank()) {
                        Text(
                            text = template.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        template.agents.forEach { agent ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AgentInitialBadge(agent.name)
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = agent.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (agent.available) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                    if (!template.creatable) {
                        Text(
                            text = stringResource(R.string.team_agent_missing),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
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
private fun TeamCreatePane(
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
                Button(
                    onClick = {
                        val send = request ?: return@Button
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
                    shape = TeamilyShapes.capsule,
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
                    AgentInitialBadge(agent.name)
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
                        FilterChip(
                            selected = person.userId in selected,
                            onClick = {
                                selected = if (person.userId in selected) selected - person.userId else selected + person.userId
                            },
                            label = { Text(name) },
                            modifier = Modifier
                                .heightIn(min = MinTouchTarget)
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
            AgentInitialBadge(agent.name)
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
    if (installed) {
        FilledTonalButton(onClick = onClick, enabled = !busy, modifier = buttonModifier, shape = TeamilyShapes.capsule) {
            content()
        }
    } else {
        Button(onClick = onClick, enabled = !busy, modifier = buttonModifier, shape = TeamilyShapes.capsule) {
            content()
        }
    }
}

@Composable
private fun AgentInitialBadge(name: String) {
    Surface(
        shape = TeamilyShapes.capsule,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.size(40.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = agentInitials(name),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
            )
        }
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = spacing.gutter, end = spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AgentInitialBadge(agent.name)
                Spacer(Modifier.width(spacing.md))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = agent.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (agent.version.isNotBlank()) {
                        Text(
                            text = stringResource(R.string.agent_catalog_version, agent.version),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.agent_catalog_close_cd))
                }
            }
            Text(
                text = agent.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = spacing.gutter, vertical = spacing.sm),
            )
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(vertical = spacing.sm),
            )
            Text(
                text = stringResource(R.string.agent_catalog_prompt_heading),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = spacing.gutter),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 96.dp, max = 360.dp),
            ) {
                val text = prompt
                when {
                    error != null -> AgentCatalogErrorRow(error.orEmpty(), onRetry = { attempt++ })
                    text == null -> AgentCatalogLoadingRow()
                    else -> Text(
                        text = text,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = spacing.gutter, vertical = spacing.sm)
                            .testTag("agent_catalog_details_prompt"),
                    )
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
