package ai.duagenai.design.feature.memory

import ai.duagenai.design.data.MemoryItem
import ai.duagenai.design.data.MemoryVersion
import ai.duagenai.design.data.NEXT_ACTIONS_MEMORY_ID
import ai.duagenai.design.data.PROFILE_MEMORY_ID
import ai.duagenai.design.data.isGeneratedPage
import ai.duagenai.design.data.MemoryUiState as MemoryLoadState
import ai.duagenai.design.screens.MemoryCategory
import androidx.compose.runtime.Immutable

/**
 * Memory tab state: the list, the search/category views over it, and refresh.
 * Create/delete/undo outcomes travel as [MemoryUiEvent], not as state, so a
 * snackbar never replays after rotation.
 */
@Immutable
data class MemoryUiState(
    val loadState: MemoryLoadState = MemoryLoadState.Loading,
    val memories: List<MemoryItem> = emptyList(),
    val visibleMemories: List<MemoryItem> = emptyList(),
    val isRefreshing: Boolean = false,
    val searchQuery: String = "",
    val category: MemoryCategory = MemoryCategory.All,
    /** The topic chip that is on, or null for every topic. */
    val topic: String? = null,
    /** The topic chips: each non-empty topic with its memory count, most first. */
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
) {
    /** The Profile page the reorganize pass wrote, or null before the first pass. */
    val profilePage: MemoryItem? get() = memories.firstOrNull { it.id == PROFILE_MEMORY_ID }

    /** The Next actions page the reorganize pass wrote, or null before the first pass. */
    val nextActionsPage: MemoryItem? get() = memories.firstOrNull { it.id == NEXT_ACTIONS_MEMORY_ID }

    /** The overview count: every memory except the two generated pages. */
    val pageCount: Int get() = memories.count { !it.isGeneratedPage }
}

/** One topic chip: the topic and how many loaded memories carry it. */
@Immutable
data class MemoryTopicCount(val topic: String, val count: Int)

/** Whether a memory is new or recently changed, for the badge on its card. */
enum class MemoryBadge { New, Updated }

/** How long a memory keeps its New or Updated badge after the change. */
const val MEMORY_BADGE_WINDOW_MS: Long = 24L * 60 * 60 * 1000

/**
 * The badge for [item] at [nowMs]: New when it was created within [windowMs], Updated when it was
 * changed within [windowMs] at least a minute after it was created, otherwise none. A memory from
 * an older backend (times 0) never gets a badge.
 */
fun memoryBadge(item: MemoryItem, nowMs: Long, windowMs: Long = MEMORY_BADGE_WINDOW_MS): MemoryBadge? = when {
    item.createdAtMs > 0 && nowMs - item.createdAtMs in 0..windowMs -> MemoryBadge.New
    item.updatedAtMs > 0 && nowMs - item.updatedAtMs in 0..windowMs &&
        item.updatedAtMs - item.createdAtMs >= 60_000 -> MemoryBadge.Updated
    else -> null
}

/** The topic chips for [memories]: every non-empty topic with its count, most first, then by name. */
fun memoryTopics(memories: List<MemoryItem>): List<MemoryTopicCount> =
    memories.map { it.topic }.filter { it.isNotBlank() }
        .groupingBy { it }.eachCount()
        .map { (topic, count) -> MemoryTopicCount(topic, count) }
        .sortedWith(compareByDescending<MemoryTopicCount> { it.count }.thenBy { it.topic.lowercase() })

/**
 * One-time side effects. A [Deleted] snackbar's Undo is decided by the route
 * (it is the host of [androidx.compose.material3.SnackbarHostState]) and comes
 * back as [MemoryViewModel.undoDelete] — the same contract `deleteWithUndo`
 * had, without the ViewModel holding a snackbar host.
 */
sealed interface MemoryUiEvent {
    data class Deleted(val message: String, val undoLabel: String = "Undo") : MemoryUiEvent
    data class ShowSnackbar(val message: String, val longDuration: Boolean = false) : MemoryUiEvent
}

/** True when [item] matches [query] (title, summary, category, page body, topic or a tag; case-insensitive). */
internal fun matchesMemoryQuery(item: MemoryItem, query: String): Boolean {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return true
    return item.title.lowercase().contains(q) ||
        item.summary.lowercase().contains(q) ||
        item.category.lowercase().contains(q) ||
        item.body.lowercase().contains(q) ||
        item.topic.lowercase().contains(q) ||
        item.tags.any { it.lowercase().contains(q) }
}

internal fun visibleMemories(
    memories: List<MemoryItem>,
    query: String,
    category: MemoryCategory,
    topic: String? = null,
): List<MemoryItem> = memories.filter {
    // The Profile and Next actions pages live in the overview, not in the list.
    !it.isGeneratedPage && category.matches(it) && (topic == null || it.topic == topic) && matchesMemoryQuery(it, query)
}
