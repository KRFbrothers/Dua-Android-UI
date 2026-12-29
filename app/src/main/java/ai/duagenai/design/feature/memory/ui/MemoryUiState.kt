package ai.duagenai.design.feature.memory.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.data.NEXT_ACTIONS_MEMORY_ID
import ai.duagenai.design.core.data.PROFILE_MEMORY_ID
import ai.duagenai.design.core.data.isGeneratedPage
import ai.duagenai.design.core.model.MemoryItem
import ai.duagenai.design.core.model.MemoryVersion
import ai.duagenai.design.core.model.PagingState
import ai.duagenai.design.core.ui.SharedMemoryState
import ai.duagenai.design.core.ui.UiText
import androidx.compose.runtime.Immutable
import ai.duagenai.design.core.data.MemoryUiState as MemoryLoadState

/**
 * Memory tab state: the list, the search/category views over it, and refresh.
 * Create/delete/undo outcomes travel as [MemoryUiEvent], not as state, so a
 * snackbar never replays after rotation.
 */
@Immutable
data class MemoryUiState(
    override val loadState: MemoryLoadState = MemoryLoadState.Loading,
    override val memories: List<MemoryItem> = emptyList(),
    val visibleMemories: List<MemoryItem> = emptyList(),
    override val isRefreshing: Boolean = false,
    override val searchQuery: String = "",
    val category: MemoryCategory = MemoryCategory.All,
    /** The topic chip that is on, or null for every topic. */
    override val topic: String? = null,
    val tag: String? = null,
    val availableTags: List<String> = emptyList(),
    val sortByUpdates: Boolean = false,
    /**
     * The topic chips: each non-empty topic with its memory count, most first. From the server's
     * `GET /api/memories/topics` (every memory) when the source has it, else from the loaded rows.
     */
    val topics: List<MemoryTopicCount> = emptyList(),
    /** The memory whose page is open in the editor, or null. */
    val openPageId: String? = null,
    /** True while a page save is in flight, so Save cannot be tapped twice. */
    val pageSaving: Boolean = false,
    /** True while a reorganize pass runs, so Reorganize cannot be tapped twice. */
    val reorganizing: Boolean = false,
    /** True while the open page shows its edit history instead of the editor. */
    val historyOpen: Boolean = false,
    /** True while the history list is loading. */
    val historyLoading: Boolean = false,
    /** The open page's earlier versions, newest first. */
    val history: List<MemoryVersion> = emptyList(),
    /** True while a restore runs, so Restore cannot be tapped twice. */
    val restoring: Boolean = false,
    /** The list's cursor state: more pages, a load-more in flight, or its inline error. */
    override val paging: PagingState = PagingState(),
    /** Unread memories, for the Memory header and the Space toggle badge. */
    override val unreadCount: Int = 0,
) : SharedMemoryState {
    /** The Profile page the reorganize pass wrote, or null before the first pass. */
    val profilePage: MemoryItem? get() = memories.firstOrNull { it.id == PROFILE_MEMORY_ID }

    /** The Next actions page the reorganize pass wrote, or null before the first pass. */
    override val nextActionsPage: MemoryItem? get() = memories.firstOrNull { it.id == NEXT_ACTIONS_MEMORY_ID }

    /** The overview count: every memory except the two generated pages. */
    val pageCount: Int get() = memories.count { !it.isGeneratedPage }
}

/** One topic chip: the topic and how many memories carry it (server count, or the loaded rows offline). */
@Immutable
data class MemoryTopicCount(
    val topic: String,
    val count: Int,
)

/** Whether a memory is new or recently changed, for the badge on its card. */
enum class MemoryBadge { New, Updated, Unread }

/** How long a memory keeps its New or Updated badge after the change. */
const val MEMORY_BADGE_WINDOW_MS: Long = 24L * 60 * 60 * 1000

/**
 * The badge for [item] at [nowMs]: New when it was created within [windowMs], Updated when it was
 * changed within [windowMs] at least a minute after it was created, otherwise none. A memory from
 * an older backend (times 0) never gets a badge.
 */
fun memoryBadge(
    item: MemoryItem,
    nowMs: Long,
    windowMs: Long = MEMORY_BADGE_WINDOW_MS,
): MemoryBadge? =
    when {
        // The server's read state wins: unread is "• NEW" until opened, and a read
        // memory never shows the time-based New again.
        item.isNew == true -> MemoryBadge.Unread

        item.isNew == null && item.createdAtMs > 0 && nowMs - item.createdAtMs in 0..windowMs -> MemoryBadge.New

        item.updatedAtMs > 0 && nowMs - item.updatedAtMs in 0..windowMs &&
            item.updatedAtMs - item.createdAtMs >= 60_000 -> MemoryBadge.Updated

        else -> null
    }

/** How many pages the graph draws at most, newest first, so it stays readable and cheap to draw. */
const val MEMORY_GRAPH_MAX_NODES: Int = 40

/**
 * The memory graph: each page is a dot, and two dots are joined when their pages share a topic or a
 * tag (compared ignoring case). [edges] are index pairs into [nodes], lower index first. Built from
 * the loaded memories only, so nothing new is stored and `group:<id>` pages already follow the
 * list's own scope rules.
 */
data class MemoryGraph(
    val nodes: List<MemoryItem>,
    val edges: List<Pair<Int, Int>>,
)

/**
 * The graph for [memories]: the newest [maxNodes] pages other than the two generated ones, grouped
 * by topic so linked pages sit near each other. Pages with no topic and no tag still get a dot.
 */
fun memoryGraph(
    memories: List<MemoryItem>,
    maxNodes: Int = MEMORY_GRAPH_MAX_NODES,
): MemoryGraph {
    val nodes =
        memories
            .filter { !it.isGeneratedPage }
            .sortedByDescending { it.updatedAtMs }
            .take(maxNodes)
            .sortedWith(compareBy({ it.topic.lowercase() }, { -it.updatedAtMs }))
    val keys =
        nodes.map { page ->
            buildSet {
                if (page.topic.isNotBlank()) add("topic:" + page.topic.lowercase())
                page.tags.forEach { add("tag:" + it.lowercase()) }
            }
        }
    val edges = ArrayList<Pair<Int, Int>>()
    for (a in nodes.indices) {
        for (b in a + 1 until nodes.size) {
            if (keys[a].any { it in keys[b] }) edges += a to b
        }
    }
    return MemoryGraph(nodes, edges)
}

/** Dot centres on a circle, as fractions (0..1) of the graph's width and height; a single dot sits in the middle. */
fun memoryGraphPositions(count: Int): List<Pair<Float, Float>> =
    if (count <= 1) {
        List(count) { 0.5f to 0.5f }
    } else {
        List(count) { i ->
            val angle = 2.0 * Math.PI * i / count - Math.PI / 2
            (0.5 + 0.42 * Math.cos(angle)).toFloat() to (0.5 + 0.42 * Math.sin(angle)).toFloat()
        }
    }

/** The topic chips for [memories]: every non-empty topic with its count, most first, then by name. */
fun memoryTopics(memories: List<MemoryItem>): List<MemoryTopicCount> =
    memories
        .map { it.topic }
        .filter { it.isNotBlank() }
        .groupingBy { it }
        .eachCount()
        .map { (topic, count) -> MemoryTopicCount(topic, count) }
        .sortedWith(compareByDescending<MemoryTopicCount> { it.count }.thenBy { it.topic.lowercase() })

/**
 * One-time side effects. A [Deleted] snackbar's Undo is decided by the route
 * (it is the host of [androidx.compose.material3.SnackbarHostState]) and comes
 * back as [MemoryViewModel.undoDelete], so the ViewModel holds no snackbar host.
 */
sealed interface MemoryUiEvent {
    data class Deleted(
        val message: String,
        val undoLabel: UiText = UiText.StringResource(R.string.action_undo),
    ) : MemoryUiEvent

    data class ShowSnackbar(
        val message: String,
        val longDuration: Boolean = false,
    ) : MemoryUiEvent
}

/** True when [item] matches [query] (title, summary, category, page body, topic or a tag; case-insensitive). */
internal fun matchesMemoryQuery(
    item: MemoryItem,
    query: String,
): Boolean {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return true
    return item.title.lowercase().contains(q) ||
        item.text.lowercase().contains(q) ||
        item.summary.lowercase().contains(q) ||
        item.category.lowercase().contains(q) ||
        item.sourceLabel.lowercase().contains(q) ||
        item.body.lowercase().contains(q) ||
        item.topic.lowercase().contains(q) ||
        item.tags.any { it.lowercase().contains(q) }
}

/** Non-empty distinct tags across [memories], sorted case-insensitively. */
internal fun availableMemoryTags(memories: List<MemoryItem>): List<String> =
    memories
        .asSequence()
        .filter { !it.isGeneratedPage }
        .flatMap { it.tags.asSequence() }
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinctBy { it.lowercase() }
        .sortedBy { it.lowercase() }
        .toList()

internal fun visibleMemories(
    memories: List<MemoryItem>,
    query: String,
    category: MemoryCategory,
    topic: String? = null,
    tag: String? = null,
    sortByUpdates: Boolean = false,
): List<MemoryItem> {
    val filtered =
        memories.filter {
            // The Profile and Next actions pages live in the overview, not in the list.
            !it.isGeneratedPage &&
                category.matches(it) &&
                (topic == null || it.topic == topic) &&
                (tag == null || it.tags.any { t -> t.equals(tag, ignoreCase = true) }) &&
                matchesMemoryQuery(it, query)
        }
    return if (sortByUpdates) {
        filtered.sortedWith(
            compareByDescending<MemoryItem> { maxOf(it.updatedAtMs, it.createdAtMs) }
                .thenBy { it.title },
        )
    } else {
        filtered
    }
}
