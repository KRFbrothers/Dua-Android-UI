package ai.duagenai.design.feature.home.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.common.parseIsoTimestamp
import ai.duagenai.design.core.data.ConversationsUiState
import ai.duagenai.design.core.data.isOfficialAgentId
import ai.duagenai.design.core.model.AgentItem
import ai.duagenai.design.core.model.ConversationItem
import ai.duagenai.design.core.ui.SharedConversationsState
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable

/** What Chat history lists. */
enum class HomeFilter(
    @param:StringRes val labelRes: Int,
) {
    All(R.string.home_filter_all),
    Pinned(R.string.home_filter_pinned),
}

/**
 * The owner's agent chats that match [query]: the chat's name, its agent's name or its last message.
 * Dua AI's chats live on its own screen, never in the Chats list. Shared by [HomeViewModel] and [HomeScreen].
 */
internal fun visibleHomeConversations(
    conversations: List<ConversationItem>,
    query: String,
    agents: List<AgentItem> = emptyList(),
): List<ConversationItem> {
    val needle = query.trim()
    val names = agents.associate { it.id to it.name }
    return conversations.filter { item ->
        !isOfficialAgentId(item.agentId) &&
            (
                needle.isEmpty() ||
                    item.title.contains(needle, ignoreCase = true) ||
                    names[item.agentId].orEmpty().contains(needle, ignoreCase = true) ||
                    item.lastMessagePreview.contains(needle, ignoreCase = true)
            )
    }
}

/** When something last happened in the chat, as epoch milliseconds; 0 when the server did not say. */
private fun lastActivity(item: ConversationItem): Long =
    (parseIsoTimestamp(item.lastMessageAt) ?: parseIsoTimestamp(item.createdAt))?.time ?: 0L

/** The newest chat with [agentId], or null when there is none yet. */
internal fun latestAgentChat(
    conversations: List<ConversationItem>,
    agentId: String,
): ConversationItem? = conversations.filter { it.agentId == agentId && !it.isGroup }.maxByOrNull(::lastActivity)

/**
 * One row for each agent in [agentIds]: its newest chat, in the order of [conversations]. A pinned chat, a group, and a
 * chat whose agent is not known (still loading, or deleted) always keep their own row.
 */
internal fun latestAgentChats(
    conversations: List<ConversationItem>,
    agentIds: Set<String>,
): List<ConversationItem> {
    val single = { item: ConversationItem -> !item.isGroup && item.agentId in agentIds }
    val newest =
        conversations
            .filter(single)
            .groupBy { it.agentId }
            .mapNotNull { (_, chats) -> chats.maxByOrNull(::lastActivity)?.id }
            .toSet()
    return conversations.filter { it.pinned || !single(it) || it.id in newest }
}

/** Chat history's rows: every matching chat, pinned ones first, then the newest first. */
internal fun historyChats(
    conversations: List<ConversationItem>,
    query: String,
    filter: HomeFilter,
    agents: List<AgentItem> = emptyList(),
): List<ConversationItem> =
    visibleHomeConversations(conversations, query, agents)
        .filter { filter == HomeFilter.All || it.pinned }
        .map { it to lastActivity(it) }
        .sortedWith(
            compareByDescending<Pair<ConversationItem, Long>> { it.first.pinned }.thenByDescending { it.second },
        ).map { it.first }

/** Maximum length for a user-entered conversation title. */
internal const val MAX_CONVERSATION_TITLE_LENGTH = 120

/**
 * The title Rename would save, or null when Save must stay disabled: the trimmed
 * input must be 1 to [MAX_CONVERSATION_TITLE_LENGTH] characters and differ from
 * the current trimmed title.
 */
internal fun conversationRenameTitle(
    input: String,
    current: String,
): String? {
    val trimmed = input.trim()
    val currentTrimmed = current.trim()
    return trimmed.takeIf { it.isNotEmpty() && it.length <= MAX_CONVERSATION_TITLE_LENGTH && it != currentTrimmed }
}

/**
 * Everything Home (and the drawer, which shares the full [conversations] list
 * and [HomeMode]) draws, as one immutable snapshot. Produced only by [HomeViewModel].
 */
@Immutable
data class HomeUiState(
    val mode: HomeMode = HomeMode.Dua,
    override val conversationsState: ConversationsUiState = ConversationsUiState.Loading,
    override val conversations: List<ConversationItem> = emptyList(),
    val searchQuery: String = "",
    /** The owner's agents, for the name and the face on each chat. */
    val agents: List<AgentItem> = emptyList(),
    val visibleConversations: List<ConversationItem> = emptyList(),
    val isRefreshing: Boolean = false,
) : SharedConversationsState
