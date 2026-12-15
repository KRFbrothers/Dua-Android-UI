package ai.duagenai.design.core.model

/**
 * The cursor state of a paged list (Space Phase 1).
 *
 * @param nextCursor where the next page starts, or null on the last page.
 * @param hasMore true while the server has more rows behind [nextCursor].
 * @param loadingMore true while a next page (or a quiet page-1 reload) is in flight.
 * @param loadMoreError the failure of the last next-page load, shown as an inline
 *   retry row under the rows that did load; null when there is none.
 */
data class PagingState(
    val nextCursor: String? = null,
    val hasMore: Boolean = false,
    val loadingMore: Boolean = false,
    val loadMoreError: String? = null,
)
