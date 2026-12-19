package ai.duagenai.design.core.data

import ai.duagenai.design.core.network.ApiConfig
import ai.duagenai.design.core.network.HttpClientProvider
import ai.duagenai.design.core.network.JsonHttpClient
import ai.duagenai.design.core.network.unwrapList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * One chat channel (Dua-Backend `GET /api/chat-channels`, migration 202701020001).
 *
 * A channel is one of the owner's Dua AI conversations: [id] is its conversation UUID. Channels are topic
 * folders that share one memory; the [everything] channel takes any request. [icon] and [color] are keys
 * the app maps to its own icons and design tokens, never stored colours.
 */
data class ChatChannel(
    val id: String,
    val title: String,
    val group: String? = null,
    val icon: String = "chat",
    val color: String = "clay",
    val subtitle: String = "",
    val everything: Boolean = false,
)

interface ChatChannelsDataSource {
    /** Everything first, then the groups by name (ungrouped first); the server sorts them. */
    suspend fun fetch(): List<ChatChannel>
}

class InMemoryChatChannelsDataSource(private val seed: List<ChatChannel> = emptyList()) : ChatChannelsDataSource {
    override suspend fun fetch(): List<ChatChannel> = seed
}

class RemoteChatChannelsDataSource(
    private val client: JsonHttpClient = HttpClientProvider.client,
) : ChatChannelsDataSource {
    override suspend fun fetch(): List<ChatChannel> = withContext(Dispatchers.IO) {
        parseChatChannels(client.requestOrThrow("GET", ApiConfig.url(CHAT_CHANNELS_PATH), label = "Channels request"))
    }
}

internal const val CHAT_CHANNELS_PATH = "/api/chat-channels"

internal fun parseChatChannels(body: String): List<ChatChannel> {
    val array = unwrapList(body, "channels", "Channels")
    return (0 until array.length()).mapNotNull { index -> array.optJSONObject(index)?.toChatChannel() }
}

private fun JSONObject.toChatChannel(): ChatChannel? {
    val id = optString("id").trim().takeIf { it.isNotEmpty() && it != "null" } ?: return null
    fun text(key: String) = optString(key).trim().takeIf { it.isNotEmpty() && it != "null" }
    return ChatChannel(
        id = id,
        title = text("title") ?: "",
        group = text("group"),
        icon = text("icon") ?: "chat",
        color = text("color") ?: "clay",
        subtitle = text("subtitle") ?: "",
        everything = optBoolean("everything", false),
    )
}

/**
 * The owner's channels for the Sidebar. Signed out (no [dataSource]) the list stays empty. A failed load keeps
 * the last list, so the Sidebar never blanks on a bad network.
 */
class ChatChannelsRepository(private val dataSource: ChatChannelsDataSource?) {
    private val _channels = MutableStateFlow<List<ChatChannel>>(emptyList())
    val channels: StateFlow<List<ChatChannel>> = _channels.asStateFlow()

    suspend fun load() {
        val source = dataSource ?: return
        try {
            _channels.value = source.fetch()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Keep the last list; the next open of the Sidebar tries again.
        }
    }
}
