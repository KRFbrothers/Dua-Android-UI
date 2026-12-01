package ai.duagenai.design.feature.home

import ai.duagenai.design.data.ConversationItem
import ai.duagenai.design.data.ConversationsUiState
import ai.duagenai.design.screens.HomeMode
import androidx.compose.runtime.Immutable

/**
 * Everything Home (and the drawer, which shares the conversation list and
 * [HomeMode]) draws, as one immutable snapshot. Produced only by
 * [HomeViewModel].
 *
 * There is no conversation search query: Agent home's search pill is a
 * presentational, disabled placeholder ([ai.duagenai.design.screens.SearchRow]),
 * so this state does not invent a filter the UI never had.
 */
@Immutable
data class HomeUiState(
    val mode: HomeMode = HomeMode.Dua,
    val conversationsState: ConversationsUiState = ConversationsUiState.Loading,
    val conversations: List<ConversationItem> = emptyList(),
    val isRefreshing: Boolean = false,
    /** Agent-home filter: when true, Home is covered by the public profile. */
    val publicProfileOpen: Boolean = false,
)
