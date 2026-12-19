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

/** A channel the owner is creating (`POST /api/chat-channels`); the server checks every limit again. */
data class NewChatChannel(
    val title: String,
    val group: String? = null,
    val icon: String = "chat",
    val color: String = "clay",
    val subtitle: String = "",
)

interface ChatChannelsDataSource {
    /** Everything first, then the groups by name (ungrouped first); the server sorts them. */
    suspend fun fetch(): List<ChatChannel>

    /** Creates one channel (a new Dua AI conversation) and returns it. */
    suspend fun create(channel: NewChatChannel): ChatChannel
}

class InMemoryChatChannelsDataSource(seed: List<ChatChannel> = emptyList()) : ChatChannelsDataSource {
    private val items = seed.toMutableList()

    override suspend fun fetch(): List<ChatChannel> = items.toList()

    override suspend fun create(channel: NewChatChannel): ChatChannel = ChatChannel(
        id = java.util.UUID.randomUUID().toString(),
        title = channel.title,
        group = channel.group,
        icon = channel.icon,
        color = channel.color,
        subtitle = channel.subtitle,
    ).also { items += it }
}

class RemoteChatChannelsDataSource(
    private val client: JsonHttpClient = HttpClientProvider.client,
) : ChatChannelsDataSource {
    override suspend fun fetch(): List<ChatChannel> = withContext(Dispatchers.IO) {
        parseChatChannels(client.requestOrThrow("GET", ApiConfig.url(CHAT_CHANNELS_PATH), label = "Channels request"))
    }

    override suspend fun create(channel: NewChatChannel): ChatChannel = withContext(Dispatchers.IO) {
        val body = client.requestOrThrow(
            "POST",
            ApiConfig.url(CHAT_CHANNELS_PATH),
            newChannelPayload(channel).toString(),
            label = "Create channel",
        )
        JSONObject(body).optJSONObject("channel")?.toChatChannel() ?: error("Create channel: no channel in the reply")
    }
}

/** Trimmed and cut to the server limits: title 80, group 40 (blank = none), subtitle 120. */
internal fun newChannelPayload(channel: NewChatChannel): JSONObject = JSONObject().apply {
    put("title", channel.title.trim().take(CHANNEL_TITLE_MAX))
    put("group", channel.group?.trim()?.take(CHANNEL_GROUP_MAX)?.takeIf { it.isNotEmpty() } ?: JSONObject.NULL)
    put("icon", channel.icon)
    put("color", channel.color)
    put("subtitle", channel.subtitle.trim().take(CHANNEL_SUBTITLE_MAX))
}

const val CHANNEL_TITLE_MAX = 80
const val CHANNEL_GROUP_MAX = 40
const val CHANNEL_SUBTITLE_MAX = 120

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

    /**
     * Creates [channel] and reloads the list. Returns the new channel, or null when signed out or the server
     * refused it (the caller shows one failure message; nothing is half made on the server).
     */
    suspend fun create(channel: NewChatChannel): ChatChannel? {
        val source = dataSource ?: return null
        return try {
            source.create(channel).also { load() }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }
}
