package ai.duagenai.design.feature.home

import ai.duagenai.design.R
import ai.duagenai.design.core.ui.DuaFeatures
import ai.duagenai.design.data.ConversationItem
import ai.duagenai.design.data.isOfficialAgentId
import ai.duagenai.design.data.ConversationsUiState
import ai.duagenai.design.screens.HomeMode
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable

/** Agent-home conversation filter choices, applied client-side over loaded rows. */
enum class HomeFilter(@param:StringRes val labelRes: Int) {
    All(R.string.home_filter_all),
    Agents(R.string.home_filter_agents),
    Groups(R.string.home_filter_groups),
    Pinned(R.string.home_filter_pinned),
}

/**
 * The filter chips the Chats sheet offers. "Groups" only lists friend groups,
 * so it hides with the friend circle ([DuaFeatures.friends], owner decision 14 Dec 2026).
 */
internal fun visibleHomeFilters(): List<HomeFilter> =
    HomeFilter.entries.filter { it != HomeFilter.Groups || DuaFeatures.friends }

/**
 * Filters [conversations] by [query] (title or last-message preview) and [filter].
 * Shared by [HomeViewModel] and [ai.duagenai.design.screens.HomeScreen]'s standalone fallback.
 */
internal fun visibleHomeConversations(
    conversations: List<ConversationItem>,
    query: String,
    filter: HomeFilter,
): List<ConversationItem> {
    val needle = query.trim()
    // Dua AI's chats live on its own screen, never in the Chats list.
    return conversations.filter { item ->
        if (isOfficialAgentId(item.agentId)) return@filter false
        // Friend groups and circle DMs are hidden with the friend circle (DuaFeatures.friends).
        if (!DuaFeatures.friends && (item.isFriendGroup || item.isDm)) return@filter false
        val matchesFilter = when (filter) {
            HomeFilter.All -> true
            HomeFilter.Agents -> !item.isFriendGroup
            HomeFilter.Groups -> item.isFriendGroup
            HomeFilter.Pinned -> item.pinned
        }
        val matchesQuery = needle.isEmpty() ||
            item.title.contains(needle, ignoreCase = true) ||
            item.lastMessagePreview.contains(needle, ignoreCase = true)
        matchesFilter && matchesQuery
    }
}

/**
 * Everything Home (and the drawer, which shares the full [conversations] list
 * and [HomeMode]) draws, as one immutable snapshot. Produced only by [HomeViewModel].
 */
@Immutable
data class HomeUiState(
    val mode: HomeMode = HomeMode.Dua,
    val conversationsState: ConversationsUiState = ConversationsUiState.Loading,
    val conversations: List<ConversationItem> = emptyList(),
    val searchQuery: String = "",
    val filter: HomeFilter = HomeFilter.All,
    val visibleConversations: List<ConversationItem> = emptyList(),
    val isRefreshing: Boolean = false,
)
