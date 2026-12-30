package ai.duagenai.design.core.data

import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.core.common.DUA_AI_TITLE
import ai.duagenai.design.core.common.nowLabel
import ai.duagenai.design.core.common.parseIsoTimestamp
import ai.duagenai.design.core.model.ConversationAgentItem
import ai.duagenai.design.core.model.ConversationItem
import ai.duagenai.design.core.model.SavedMessage
import ai.duagenai.design.core.network.ApiConfig
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.network.HttpClientProvider
import ai.duagenai.design.core.network.JsonHttpClient
import ai.duagenai.design.core.network.encodePathSegment
import ai.duagenai.design.core.network.optNonBlankString
import ai.duagenai.design.core.network.unwrapList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import org.json.JSONObject

sealed interface ConversationsUiState {
    object Loading : ConversationsUiState

    data class Loaded(
        val conversations: List<ConversationItem>,
    ) : ConversationsUiState

    data class Error(
        val message: String,
        val retryable: Boolean = true,
    ) : ConversationsUiState
}

interface ConversationsDataSource : RemoteDataSource<ConversationItem> {
    suspend fun fetch(query: String? = null): List<ConversationItem>

    suspend fun togglePin(
        id: String,
        pinned: Boolean,
    ): ConversationItem

    suspend fun fetchMessages(
        id: String,
        limit: Int = 200,
        before: String? = null,
    ): List<SavedMessage>

    suspend fun fetchAgents(id: String): List<ConversationAgentItem>

    suspend fun addAgent(
        id: String,
        agentId: String,
    ): ConversationAgentItem

    suspend fun removeAgent(
        id: String,
        agentId: String,
    )

    suspend fun submitMessageFeedback(
        messageId: String,
        kind: String,
    ) {}

    suspend fun fetchMessageFeedback(messageId: String): String? = null

    suspend fun fetchPinnedMessages(conversationId: String): List<SavedMessage> = emptyList()

    suspend fun pinMessage(
        conversationId: String,
        messageId: String,
        pinned: Boolean,
    ): Boolean = false

    suspend fun deleteMessage(
        conversationId: String,
        messageId: String,
    ) {}

    suspend fun postConversationMessage(
        conversationId: String,
        content: String,
    ): SavedMessage? = null

    suspend fun rename(
        id: String,
        title: String,
    ): ConversationItem = ConversationItem(id = id, title = title)

    suspend fun clearMessages(conversationId: String) {}

    /** Ends the reply that was sent with [runId] ([ReplyRun]) on the server (`POST /api/conversations/:id/stop`). */
    suspend fun stopReply(
        conversationId: String,
        runId: String,
    ) {}
}

class InMemoryConversationsDataSource(
    seed: List<ConversationItem> = emptyList(),
) : ConversationsDataSource {
    private val items = seed.toMutableList()
    private val messages = mutableMapOf<String, MutableList<SavedMessage>>()
    private val agents = mutableMapOf<String, MutableList<ConversationAgentItem>>()
    private val pinnedMessageIds = mutableMapOf<String, MutableSet<String>>()

    override suspend fun fetch(): List<ConversationItem> = items.toList()

    override suspend fun fetch(query: String?): List<ConversationItem> =
        if (query.isNullOrBlank()) items.toList() else items.filter { it.title.contains(query, ignoreCase = true) }

    override suspend fun add(item: ConversationItem): ConversationItem {
        items.removeAll { it.id == item.id }
        items.add(0, item)
        return item
    }

    override suspend fun delete(id: String) {
        items.removeAll { it.id == id }
        messages.remove(id)
        agents.remove(id)
    }

    override suspend fun togglePin(
        id: String,
        pinned: Boolean,
    ): ConversationItem {
        val index = items.indexOfFirst { it.id == id }
        if (index >= 0) {
            val updated = items[index].copy(pinned = pinned)
            items[index] = updated
            return updated
        }
        val fallback = ConversationItem(id = id, title = "Chat", pinned = pinned)
        items.add(0, fallback)
        return fallback
    }

    override suspend fun fetchMessages(
        id: String,
        limit: Int,
        before: String?,
    ): List<SavedMessage> = messages[id]?.toList().orEmpty()

    override suspend fun fetchAgents(id: String): List<ConversationAgentItem> = agents[id]?.toList().orEmpty()

    override suspend fun addAgent(
        id: String,
        agentId: String,
    ): ConversationAgentItem {
        val agent = ConversationAgentItem(id, agentId, nowLabel())
        agents.getOrPut(id) { mutableListOf() }.add(agent)
        return agent
    }

    override suspend fun removeAgent(
        id: String,
        agentId: String,
    ) {
        agents[id]?.removeAll { it.agentId == agentId }
    }

    override suspend fun fetchPinnedMessages(conversationId: String): List<SavedMessage> {
        val ids = pinnedMessageIds[conversationId].orEmpty()
        return messages[conversationId].orEmpty().filter { it.serverId in ids }.map { it.copy(pinned = true) }
    }

    override suspend fun pinMessage(
        conversationId: String,
        messageId: String,
        pinned: Boolean,
    ): Boolean {
        val set = pinnedMessageIds.getOrPut(conversationId) { mutableSetOf() }
        if (pinned) set += messageId else set -= messageId
        val list = messages[conversationId] ?: return true
        for (i in list.indices) {
            if (list[i].serverId == messageId) list[i] = list[i].copy(pinned = pinned)
        }
        return true
    }

    override suspend fun deleteMessage(
        conversationId: String,
        messageId: String,
    ) {
        pinnedMessageIds[conversationId]?.remove(messageId)
        messages[conversationId]?.removeAll { it.serverId == messageId }
    }

    override suspend fun postConversationMessage(
        conversationId: String,
        content: String,
    ): SavedMessage {
        val msg =
            SavedMessage(
                who = SavedMessage.USER,
                text = content.trim(),
                time = nowLabel(),
                serverId =
                    java.util.UUID
                        .randomUUID()
                        .toString(),
            )
        messages.getOrPut(conversationId) { mutableListOf() }.add(msg)
        return msg
    }

    override suspend fun rename(
        id: String,
        title: String,
    ): ConversationItem {
        val clean = title.trim()
        val index = items.indexOfFirst { it.id == id }
        if (index >= 0) {
            val updated = items[index].copy(title = clean)
            items[index] = updated
            return updated
        }
        val created = ConversationItem(id = id, title = clean)
        items.add(0, created)
        return created
    }

    override suspend fun clearMessages(conversationId: String) {
        messages.remove(conversationId)
        pinnedMessageIds.remove(conversationId)
    }
}

class RemoteConversationsDataSource(
    private val client: JsonHttpClient = HttpClientProvider.client,
) : ConversationsDataSource {
    override suspend fun fetch(): List<ConversationItem> = fetch(null)

    override suspend fun fetch(query: String?): List<ConversationItem> =
        withContext(Dispatchers.IO) {
            val path =
                if (!query.isNullOrBlank()) {
                    "/api/conversations?q=${encodePathSegment(query)}&limit=100"
                } else {
                    "/api/conversations?limit=100"
                }
            val body = client.requestOrThrow("GET", ApiConfig.url(path), label = "Conversations request")
            parseConversations(body)
        }

    override suspend fun add(item: ConversationItem): ConversationItem =
        withContext(Dispatchers.IO) {
            val payload =
                JSONObject()
                    .apply {
                        // The backend accepts only a UUID id (conversations.mjs, conversationRow)
                        // and answers anything else with 400 "Invalid id.". A local
                        // `group_<uuid>` / `dua-<uuid>` thread is saved under its UUID.
                        serverConversationId(item.id)?.let { put("id", it) }
                        put("title", item.title)
                        put("agentId", item.agentId)
                    }.toString()
            val body =
                client
                    .requestOrThrow("POST", ApiConfig.url("/api/conversations"), payload, label = "Create conversation")
            parseSingleConversation(body, fallback = item) ?: item
        }

    override suspend fun delete(id: String) =
        withContext(Dispatchers.IO) {
            client
                .requestOrThrow(
                    "DELETE",
                    ApiConfig.url("/api/conversations/${encodePathSegment(id)}"),
                    label = "Delete conversation",
                )
            Unit
        }

    override suspend fun togglePin(
        id: String,
        pinned: Boolean,
    ): ConversationItem =
        withContext(Dispatchers.IO) {
            val payload = JSONObject().put("pinned", pinned).toString()
            val body =
                client
                    .requestOrThrow(
                        "PUT",
                        ApiConfig.url("/api/conversations/${encodePathSegment(id)}/pin"),
                        payload,
                        label = "Pin conversation",
                    )
            // A bare `{"ok":true}` carries no row; the repository merges only the
            // pinned flag into the row it already shows, so the title is unused.
            parseSingleConversation(body) ?: ConversationItem(id = id, title = "Chat", pinned = pinned)
        }

    override suspend fun fetchMessages(
        id: String,
        limit: Int,
        before: String?,
    ): List<SavedMessage> =
        withContext(Dispatchers.IO) {
            val query =
                buildString {
                    append("?limit=").append(limit)
                    if (!before.isNullOrBlank()) append("&before=").append(encodePathSegment(before))
                }
            val body =
                client
                    .requestOrThrow(
                        "GET",
                        ApiConfig.url("/api/conversations/${encodePathSegment(id)}/messages$query"),
                        label = "Conversation messages",
                    )
            parseMessages(body)
        }

    override suspend fun fetchAgents(id: String): List<ConversationAgentItem> =
        withContext(Dispatchers.IO) {
            val body =
                client
                    .requestOrThrow(
                        "GET",
                        ApiConfig.url("/api/conversations/${encodePathSegment(id)}/agents"),
                        label = "Conversation agents",
                    )
            parseConversationAgents(body)
        }

    override suspend fun addAgent(
        id: String,
        agentId: String,
    ): ConversationAgentItem =
        withContext(Dispatchers.IO) {
            val payload = JSONObject().put("agentId", agentId).toString()
            val body =
                client
                    .requestOrThrow(
                        "POST",
                        ApiConfig.url("/api/conversations/${encodePathSegment(id)}/agents"),
                        payload,
                        label = "Add conversation agent",
                    )
            parseSingleConversationAgent(body) ?: ConversationAgentItem(id, agentId)
        }

    override suspend fun removeAgent(
        id: String,
        agentId: String,
    ) = withContext(Dispatchers.IO) {
        client
            .requestOrThrow(
                "DELETE",
                ApiConfig.url("/api/conversations/${encodePathSegment(id)}/agents/${encodePathSegment(agentId)}"),
                label = "Remove conversation agent",
            )
        Unit
    }

    override suspend fun submitMessageFeedback(
        messageId: String,
        kind: String,
    ) = withContext(Dispatchers.IO) {
        val payload = JSONObject().put("kind", kind).toString()
        client
            .requestOrThrow(
                "POST",
                ApiConfig.url("/api/messages/${encodePathSegment(messageId)}/feedback"),
                payload,
                label = "Feedback",
            )
        Unit
    }

    override suspend fun fetchMessageFeedback(messageId: String): String? =
        withContext(Dispatchers.IO) {
            val body =
                client
                    .requestOrThrow(
                        "GET",
                        ApiConfig.url("/api/messages/${encodePathSegment(messageId)}/feedback"),
                        label = "Feedback",
                    )
            runCatching {
                val rating = JSONObject(body).optString("rating", "")
                rating.takeIf { it == "up" || it == "down" }
            }.getOrNull()
        }

    override suspend fun fetchPinnedMessages(conversationId: String): List<SavedMessage> =
        withContext(Dispatchers.IO) {
            val body =
                client.requestOrThrow(
                    "GET",
                    ApiConfig.url("/api/conversations/${encodePathSegment(conversationId)}/pins"),
                    label = "Pinned messages",
                )
            parseMessages(body)
        }

    override suspend fun pinMessage(
        conversationId: String,
        messageId: String,
        pinned: Boolean,
    ): Boolean =
        withContext(Dispatchers.IO) {
            val payload = JSONObject().put("pinned", pinned).toString()
            val body =
                client.requestOrThrow(
                    "PUT",
                    ApiConfig
                        .url(
                            "/api/conversations/${encodePathSegment(conversationId)}/messages/${encodePathSegment(
                                messageId,
                            )}/pin",
                        ),
                    body = payload,
                    label = "Pin message",
                )
            runCatching { JSONObject(body).optJSONObject("message")?.optBoolean("pinned", pinned) ?: pinned }
                .getOrDefault(pinned)
        }

    override suspend fun deleteMessage(
        conversationId: String,
        messageId: String,
    ) = withContext(Dispatchers.IO) {
        client.requestOrThrow(
            "DELETE",
            ApiConfig.url(
                "/api/conversations/${encodePathSegment(conversationId)}" +
                    "/messages/${encodePathSegment(messageId)}",
            ),
            label = "Delete message",
        )
        Unit
    }

    override suspend fun postConversationMessage(
        conversationId: String,
        content: String,
    ): SavedMessage? =
        withContext(Dispatchers.IO) {
            val payload = JSONObject().put("content", content.trim()).toString()
            val body =
                client.requestOrThrow(
                    "POST",
                    ApiConfig.url("/api/conversations/${encodePathSegment(conversationId)}/messages"),
                    body = payload,
                    label = "Forward message",
                )
            runCatching {
                val obj = JSONObject(body).optJSONObject("message") ?: return@runCatching null
                parseSingleMessageObject(obj)
            }.getOrNull()
        }

    override suspend fun rename(
        id: String,
        title: String,
    ): ConversationItem =
        withContext(Dispatchers.IO) {
            val clean = title.trim()
            val payload = JSONObject().put("title", clean).toString()
            val body =
                client.requestOrThrow(
                    "PUT",
                    ApiConfig.url("/api/conversations/${encodePathSegment(id)}"),
                    body = payload,
                    label = "Rename conversation",
                )
            parseSingleConversation(body) ?: ConversationItem(id = id, title = clean)
        }

    override suspend fun clearMessages(conversationId: String) {
        withContext(Dispatchers.IO) {
            client.requestOrThrow(
                "DELETE",
                ApiConfig.url("/api/conversations/${encodePathSegment(conversationId)}/messages"),
                label = "Clear chat history",
            )
        }
    }

    override suspend fun stopReply(
        conversationId: String,
        runId: String,
    ) {
        withContext(Dispatchers.IO) {
            client.requestOrThrow(
                "POST",
                ApiConfig.url("/api/conversations/${encodePathSegment(conversationId)}/stop"),
                JSONObject().put("runId", runId).toString(),
                label = "Stop reply",
            )
        }
    }
}

fun parseConversations(body: String): List<ConversationItem> {
    val arr = unwrapList(body, "conversations", "Conversations")
    val list = ArrayList<ConversationItem>(arr.length())
    for (i in 0 until arr.length()) {
        val obj = arr.optJSONObject(i) ?: continue
        list +=
            ConversationItem(
                id = obj.optString("id"),
                title = obj.optString("title", "New chat"),
                agentId = obj.optString("agentId", OFFICIAL_AGENT_ID),
                pinned = obj.optBoolean("pinned", false),
                lastMessagePreview = obj.optString("lastMessagePreview", ""),
                lastMessageAt = obj.optString("lastMessageAt", ""),
                createdAt = obj.optString("createdAt", ""),
            )
    }
    return list
}

/**
 * One conversation from a create or pin response, or null when the body holds
 * no conversation (no `id`, e.g. a bare `{"ok":true}`).
 *
 * Returning null is what lets callers use their `?:` fallback. Building a row
 * with `id = ""` instead put a blank-id "New chat" row in the list, and a later
 * tap or DELETE then used the id "".
 *
 * @param fallback the row the client sent, used for any field the server left
 *   out, so a partial response keeps the user's title.
 */
fun parseSingleConversation(
    body: String,
    fallback: ConversationItem? = null,
): ConversationItem? =
    runCatching {
        val root = JSONObject(body)
        val obj = root.optJSONObject("conversation") ?: root
        val id = obj.optNonBlankString("id") ?: return@runCatching null
        ConversationItem(
            id = id,
            title = obj.optNonBlankString("title") ?: fallback?.title ?: "New chat",
            agentId = obj.optNonBlankString("agentId") ?: fallback?.agentId ?: OFFICIAL_AGENT_ID,
            pinned = if (obj.has("pinned")) obj.optBoolean("pinned", false) else fallback?.pinned ?: false,
            lastMessagePreview = obj.optNonBlankString("lastMessagePreview") ?: fallback?.lastMessagePreview.orEmpty(),
            lastMessageAt = obj.optNonBlankString("lastMessageAt") ?: fallback?.lastMessageAt.orEmpty(),
            createdAt = obj.optNonBlankString("createdAt") ?: fallback?.createdAt.orEmpty(),
        )
    }.getOrNull()

fun parseSingleMessageObject(obj: JSONObject): SavedMessage {
    val role = obj.optString("role", "user")
    val content = obj.optString("content", "")
    val createdAt = obj.optString("createdAt", "")
    val agentId = obj.optNonBlankString("agentId")
    val agentName =
        when {
            isOfficialAgentId(agentId) -> DUA_AI_TITLE
            else -> agentId
        }
    val msgId = obj.optNonBlankString("id")
    val who = if (role.equals("user", ignoreCase = true)) SavedMessage.USER else SavedMessage.AGENT
    return SavedMessage(
        who = who,
        text = content,
        time = formatIsoTime(createdAt),
        agentId = agentId,
        agentName = agentName,
        serverId = msgId,
        pinned = obj.optBoolean("pinned", false),
        sentAtMs = parseIsoTimestamp(createdAt)?.time,
    )
}

fun parseMessages(body: String): List<SavedMessage> {
    val arr = unwrapList(body, "messages", "Messages")
    val list = ArrayList<SavedMessage>(arr.length())
    for (i in 0 until arr.length()) {
        val obj = arr.optJSONObject(i) ?: continue
        list += parseSingleMessageObject(obj)
    }
    return list
}

fun parseConversationAgents(body: String): List<ConversationAgentItem> {
    val arr = unwrapList(body, "agents", "Conversation agents")
    val list = ArrayList<ConversationAgentItem>(arr.length())
    for (i in 0 until arr.length()) {
        val obj = arr.optJSONObject(i) ?: continue
        list +=
            ConversationAgentItem(
                conversationId = obj.optString("conversationId"),
                agentId = obj.optString("agentId"),
                addedAt = obj.optString("addedAt"),
            )
    }
    return list
}

fun parseSingleConversationAgent(body: String): ConversationAgentItem? =
    runCatching {
        val root = JSONObject(body)
        val obj = root.optJSONObject("agent") ?: root
        ConversationAgentItem(
            conversationId = obj.optString("conversationId"),
            agentId = obj.optString("agentId"),
            addedAt = obj.optString("addedAt"),
        )
    }.getOrNull()

internal fun formatIsoTime(iso: String): String {
    if (iso.isBlank()) return nowLabel()
    return try {
        if (iso.contains("T") && iso.length >= 16) {
            iso.substringAfter("T").take(5)
        } else {
            iso
        }
    } catch (_: Exception) {
        nowLabel()
    }
}

class ConversationsRepository(
    dataSource: ConversationsDataSource? = null,
) : BaseRemoteRepository<ConversationItem, ConversationsUiState>(
        source =
            dataSource
                ?: (
                    if (TokenStore.token !=
                        null
                    ) {
                        RemoteConversationsDataSource()
                    } else {
                        InMemoryConversationsDataSource()
                    }
                ),
    ) {
    override fun loadingState(): ConversationsUiState = ConversationsUiState.Loading

    override fun loadedState(items: List<ConversationItem>): ConversationsUiState = ConversationsUiState.Loaded(items)

    override fun errorState(
        message: String,
        retryable: Boolean,
    ): ConversationsUiState = ConversationsUiState.Error(message, retryable)

    override fun itemsOf(state: ConversationsUiState): List<ConversationItem>? =
        (state as? ConversationsUiState.Loaded)?.conversations

    override fun withId(
        item: ConversationItem,
        id: String,
    ): ConversationItem = item.copy(id = id)

    override val errorFallback: String = "Could not load conversations."

    val conversationsSource: ConversationsDataSource get() = source as ConversationsDataSource

    suspend fun filter(query: String?): List<ConversationItem> = conversationsSource.fetch(query)

    suspend fun createConversation(
        title: String,
        agentId: String = OFFICIAL_AGENT_ID,
        id: String? = null,
    ): ConversationItem {
        val conv =
            ConversationItem(
                id =
                    id ?: java.util.UUID
                        .randomUUID()
                        .toString(),
                title = title,
                agentId = agentId,
                createdAt = nowLabel(),
            )
        // Use the row the server stored: it may assign its own id, and a later
        // messages fetch or DELETE must use that id, not the client's UUID.
        val stored = conversationsSource.add(conv)
        // Only a loaded list is updated. While it is Loading or in Error,
        // writing Loaded([stored]) would hide the Retry screen and show a
        // one-row list; the next load or refresh picks the new row up.
        mutableState.update { current ->
            val items = itemsOf(current) ?: return@update current
            ConversationsUiState.Loaded(listOf(stored) + items.filter { it.id != stored.id })
        }
        return stored
    }

    suspend fun togglePin(
        id: String,
        pinned: Boolean,
    ): WriteResult {
        // Same rule as [add]: no write while the list is Loading or in Error.
        if (itemsOf(state.value) == null) return WriteResult.Failure(errorFallback)
        return try {
            val updated = conversationsSource.togglePin(id, pinned)
            // Merge only the pinned flag: the response may be a bare
            // `{"ok":true}`, and replacing the row would lose its title.
            mutableState.update { current ->
                val items = itemsOf(current) ?: return@update current
                ConversationsUiState.Loaded(items.map { if (it.id == id) it.copy(pinned = updated.pinned) else it })
            }
            mutableLastWriteError.value = null
            WriteResult.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Never e.message: it can carry the backend host name or a parser
            // error. An ApiError has a curated sentence; anything else gets a
            // fixed pin-specific one.
            val message = if (e is ApiError) e.userMessage else PIN_FAILURE_FALLBACK
            mutableLastWriteError.value = message
            WriteResult.Failure(message)
        }
    }

    private companion object {
        const val PIN_FAILURE_FALLBACK = "Could not update the pin. Try again."
    }

    suspend fun fetchMessages(id: String): List<SavedMessage> = conversationsSource.fetchMessages(id)

    suspend fun fetchAgents(id: String): List<ConversationAgentItem> = conversationsSource.fetchAgents(id)

    suspend fun addAgent(
        id: String,
        agentId: String,
    ): ConversationAgentItem = conversationsSource.addAgent(id, agentId)

    suspend fun removeAgent(
        id: String,
        agentId: String,
    ) = conversationsSource.removeAgent(id, agentId)

    /** Renames a conversation (`PUT /api/conversations/:id`) and updates the cached list row. */
    suspend fun rename(
        id: String,
        title: String,
    ): ConversationItem {
        val updated = conversationsSource.rename(id, title)
        mutableState.update { current ->
            val items = itemsOf(current) ?: return@update current
            ConversationsUiState.Loaded(items.map { if (it.id == id) it.copy(title = updated.title) else it })
        }
        return updated
    }

    /** Clears all server messages for [conversationId] (`DELETE /api/conversations/:id/messages`). */
    suspend fun clearMessages(conversationId: String) {
        conversationsSource.clearMessages(conversationId)
    }
}
