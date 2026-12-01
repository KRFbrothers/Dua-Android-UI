package ai.duagenai.design.feature.memory

import ai.duagenai.design.data.MemoryItem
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
)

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

/** True when [item] matches [query] (title, summary or category, case-insensitive). */
internal fun matchesMemoryQuery(item: MemoryItem, query: String): Boolean {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return true
    return item.title.lowercase().contains(q) ||
        item.summary.lowercase().contains(q) ||
        item.category.lowercase().contains(q)
}

internal fun visibleMemories(
    memories: List<MemoryItem>,
    query: String,
    category: MemoryCategory,
): List<MemoryItem> = memories.filter { category.matches(it) && matchesMemoryQuery(it, query) }
