package ai.duagenai.design.feature.home.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.model.ConversationItem
import ai.duagenai.design.core.data.isOfficialAgentId
import ai.duagenai.design.core.data.ConversationsUiState
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable

/** Agent-home conversation filter choices, applied client-side over loaded rows. */
enum class HomeFilter(@param:StringRes val labelRes: Int) {
    All(R.string.home_filter_all),
    Agents(R.string.home_filter_agents),
    Pinned(R.string.home_filter_pinned),
}

/**
 * Filters [conversations] by [query] (title or last-message preview) and [filter].
 * Shared by [HomeViewModel] and [ai.duagenai.design.feature.home.ui.HomeScreen]'s standalone fallback.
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
        val matchesFilter = when (filter) {
            HomeFilter.All -> true
            HomeFilter.Agents -> true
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
