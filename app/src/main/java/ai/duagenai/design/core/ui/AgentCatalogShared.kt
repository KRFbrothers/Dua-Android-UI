package ai.duagenai.design.core.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.model.AgentCatalogItem
import ai.duagenai.design.core.data.AgentsRepository
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.data.CATALOG_PAGE_SIZE
import ai.duagenai.design.core.data.WriteResult
import ai.duagenai.design.core.data.nextCatalogOffset
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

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

@Composable
internal fun AgentCatalogLoadingRow() {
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
internal fun AgentCatalogErrorRow(message: String, onRetry: () -> Unit) {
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
