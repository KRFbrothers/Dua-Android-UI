package ai.duagenai.design.feature.nextactions.ui

import ai.duagenai.design.core.ui.ListLoad
import ai.duagenai.design.core.ui.listLoad
import ai.duagenai.design.core.ui.SharedMemoryState

/**
 * Where the Next Actions list stands. It is a page inside the loaded memories, so a missing page
 * counts as "none" only when every memory is loaded: with a memory search or topic on, or more
 * pages to load, it is [partialText] with Retry instead.
 */
internal fun nextActionsLoad(
    memory: SharedMemoryState,
    signedIn: Boolean,
    signInText: String,
    partialText: String,
): ListLoad {
    if (!signedIn) return ListLoad.Failed(signInText, retryable = false)
    if (memory.nextActionsPage != null) return ListLoad.Loaded
    val load = memory.loadState.listLoad()
    val paging = memory.paging
    return when {
        load != ListLoad.Loaded -> load
        memory.isRefreshing || paging.loadingMore -> ListLoad.Loading
        memory.isServerFiltered || paging.hasMore || paging.loadMoreError != null -> ListLoad.Failed(partialText)
        else -> ListLoad.Loaded
    }
}

/** True when a memory search (2 letters or more) or a topic chip narrows the loaded memories. */
internal val SharedMemoryState.isServerFiltered: Boolean
    get() = searchQuery.trim().length >= 2 || topic != null
