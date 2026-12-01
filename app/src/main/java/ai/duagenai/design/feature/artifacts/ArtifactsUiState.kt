package ai.duagenai.design.feature.artifacts

import ai.duagenai.design.data.ArtifactItem
import ai.duagenai.design.data.ArtifactsUiState as ArtifactsLoadState
import ai.duagenai.design.screens.ArtifactFilter
import ai.duagenai.design.screens.ArtifactPane
import ai.duagenai.design.screens.ArtifactViewMode
import ai.duagenai.design.screens.matchesArtifactQuery
import androidx.compose.runtime.Immutable

/**
 * Artifacts (Space) tab state: the list, Artifact|Memory pane, search, type
 * filter, list/grid toggle, bookmarks, and the dock's Space-unread flag.
 * Delete/undo outcomes travel as [ArtifactsUiEvent].
 */
@Immutable
data class ArtifactsUiState(
    val loadState: ArtifactsLoadState = ArtifactsLoadState.Loading,
    val artifacts: List<ArtifactItem> = emptyList(),
    val visibleArtifacts: List<ArtifactItem> = emptyList(),
    val isRefreshing: Boolean = false,
    val selectedPane: ArtifactPane = ArtifactPane.Artifact,
    val searchQuery: String = "",
    val filter: ArtifactFilter = ArtifactFilter.All,
    val viewMode: ArtifactViewMode = ArtifactViewMode.List,
    val bookmarkedIds: Set<String> = emptySet(),
    val seenIds: Set<String> = emptySet(),
    /** Dock Space dot: a loaded artifact the user has not yet looked at. */
    val hasUnreadSpace: Boolean = false,
)

sealed interface ArtifactsUiEvent {
    data class Deleted(val message: String, val undoLabel: String = "Undo") : ArtifactsUiEvent
    data class ShowSnackbar(val message: String, val longDuration: Boolean = false) : ArtifactsUiEvent
}

internal fun visibleArtifacts(
    artifacts: List<ArtifactItem>,
    query: String,
    filter: ArtifactFilter,
): List<ArtifactItem> = artifacts.filter { filter.matches(it) && matchesArtifactQuery(it, query) }
