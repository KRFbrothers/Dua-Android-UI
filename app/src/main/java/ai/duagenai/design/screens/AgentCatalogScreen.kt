package ai.duagenai.design.screens

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.ui.MinTouchTarget
import ai.duagenai.design.data.AgentCatalogItem
import ai.duagenai.design.data.AgentsRepository
import ai.duagenai.design.data.ApiError
import ai.duagenai.design.data.CATALOG_PAGE_SIZE
import ai.duagenai.design.data.WriteResult
import ai.duagenai.design.data.nextCatalogOffset
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
) {
    val spacing = LocalDuaGenAISpacing.current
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
