package ai.duagenai.design.feature.artifacts.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.model.ArtifactItem
import ai.duagenai.design.core.model.PagingState
import ai.duagenai.design.core.ui.SharedArtifactsState
import ai.duagenai.design.core.ui.UiText
import androidx.compose.runtime.Immutable
import ai.duagenai.design.core.data.ArtifactsUiState as ArtifactsLoadState

/**
 * Artifacts (Space) tab state: the list, Artifact|Memory pane, search, type
 * filter, list/grid toggle, bookmarks, and the dock's Space-unread flag.
 * Delete/undo outcomes travel as [ArtifactsUiEvent].
 */
@Immutable
data class ArtifactsUiState(
    override val loadState: ArtifactsLoadState = ArtifactsLoadState.Loading,
    override val artifacts: List<ArtifactItem> = emptyList(),
    val visibleArtifacts: List<ArtifactItem> = emptyList(),
    val isRefreshing: Boolean = false,
    override val searchQuery: String = "",
    val filter: ArtifactFilter = ArtifactFilter.All,
    val viewMode: ArtifactViewMode = ArtifactViewMode.List,
    /** Bookmarked ids shown on the rows: server `saved` plus device bookmarks. */
    val bookmarkedIds: Set<String> = emptySet(),
    /** Bookmarks kept on this device only (SettingsStore), before Artifacts v2. */
    val localBookmarkedIds: Set<String> = emptySet(),
    val seenIds: Set<String> = emptySet(),
    /** Dock Space dot: a loaded artifact the user has not yet looked at. */
    override val hasUnreadSpace: Boolean = false,
    /** The Space file upload in progress, or null. */
    val upload: ArtifactUpload? = null,
    /** The Agent / User source filter (Space Phase 1). */
    val sourceFilter: ArtifactSourceFilter = ArtifactSourceFilter.All,
    /** The list's cursor state: more pages, a load-more in flight, or its inline error. */
    val paging: PagingState = PagingState(),
    /** An artifact to open in the existing viewer once it is in [artifacts]. */
    val openArtifactId: String? = null,
) : SharedArtifactsState {
    val isUploading: Boolean
        get() = upload != null

    /** How many filters are on, for the badge on the filter button. */
    override val activeFilterCount: Int
        get() = (if (filter != ArtifactFilter.All) 1 else 0) + (if (sourceFilter != ArtifactSourceFilter.All) 1 else 0)
}

/** A file on its way to Space: its name and the part sent so far, 0 to 1. */
@Immutable
data class ArtifactUpload(
    val name: String,
    val progress: Float = 0f,
)

sealed interface ArtifactsUiEvent {
    data class Deleted(
        val message: String,
        val undoLabel: UiText = UiText.StringResource(R.string.action_undo),
    ) : ArtifactsUiEvent

    data class ShowSnackbar(
        val message: String,
        val longDuration: Boolean = false,
    ) : ArtifactsUiEvent
}

internal fun visibleArtifacts(
    artifacts: List<ArtifactItem>,
    query: String,
    filter: ArtifactFilter,
    bookmarkedIds: Set<String> = emptySet(),
    sourceFilter: ArtifactSourceFilter = ArtifactSourceFilter.All,
): List<ArtifactItem> =
    artifacts.filter {
        filter.matches(it, bookmarked = it.saved || it.id in bookmarkedIds) &&
            sourceFilter.matches(it) &&
            matchesArtifactQuery(it, query)
    }

/**
 * [visible] split into the pinned canvases and the rest. Only the plain List view has a Pinned
 * group: a search, a filter or the Grid view shows one list in its own order, with the pins marked.
 */
internal fun splitPinned(
    visible: List<ArtifactItem>,
    bookmarkedIds: Set<String>,
    plainList: Boolean,
): Pair<List<ArtifactItem>, List<ArtifactItem>> =
    if (plainList) visible.partition { it.saved || it.id in bookmarkedIds } else emptyList<ArtifactItem>() to visible

/**
 * Every bookmarked id: the server's `saved` rows plus bookmarks this device kept
 * before Artifacts v2 (SettingsStore). The union keeps old bookmarks visible.
 */
internal fun bookmarkedIdsOf(
    artifacts: List<ArtifactItem>,
    localIds: Set<String>,
): Set<String> = localIds + artifacts.filter { it.saved }.map { it.id }
