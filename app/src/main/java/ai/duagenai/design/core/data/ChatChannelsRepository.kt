package ai.duagenai.design.core.data

import ai.duagenai.design.core.network.ApiConfig
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.network.HttpClientProvider
import ai.duagenai.design.core.network.JsonHttpClient
import ai.duagenai.design.core.network.encodePathSegment
import ai.duagenai.design.core.network.optTrimmedString
import ai.duagenai.design.core.network.unwrapList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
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

/** One rule Dua saved for a channel (`dua_chat_channel_rules`); the owner can delete it in Channel info. */
data class ChannelRule(
    val id: String,
    val rule: String,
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

    /** The channel's saved rules, oldest first (at most 50). */
    suspend fun rules(channelId: String): List<ChannelRule> = emptyList()

    /** Deletes one saved rule. */
    suspend fun deleteRule(
        channelId: String,
        ruleId: String,
    ) {}

    /** Deletes the channel with its messages and rules; its tasks, canvases and schedules stay. */
    suspend fun delete(channelId: String): Unit = throw UnsupportedOperationException("Delete channel")
}

class InMemoryChatChannelsDataSource(
    seed: List<ChatChannel> = emptyList(),
    rules: Map<String, List<ChannelRule>> = emptyMap(),
) : ChatChannelsDataSource {
    private val items = seed.toMutableList()
    private val savedRules = rules.mapValues { it.value.toMutableList() }.toMutableMap()

    override suspend fun rules(channelId: String): List<ChannelRule> = savedRules[channelId].orEmpty().toList()

    override suspend fun deleteRule(
        channelId: String,
        ruleId: String,
    ) {
        savedRules[channelId]?.removeAll { it.id == ruleId }
    }

    override suspend fun delete(channelId: String) {
        items.removeAll { it.id == channelId }
        savedRules.remove(channelId)
    }

    override suspend fun fetch(): List<ChatChannel> = items.toList()

    override suspend fun create(channel: NewChatChannel): ChatChannel =
        ChatChannel(
            id =
                java.util.UUID
                    .randomUUID()
                    .toString(),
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
    override suspend fun fetch(): List<ChatChannel> =
        withContext(Dispatchers.IO) {
            parseChatChannels(
                client.requestOrThrow("GET", ApiConfig.url(CHAT_CHANNELS_PATH), label = "Channels request"),
            )
        }

    override suspend fun create(channel: NewChatChannel): ChatChannel =
        withContext(Dispatchers.IO) {
            val body =
                client.requestOrThrow(
                    "POST",
                    ApiConfig.url(CHAT_CHANNELS_PATH),
                    newChannelPayload(channel).toString(),
                    label = "Create channel",
                )
            JSONObject(body).optJSONObject("channel")?.toChatChannel()
                ?: error("Create channel: no channel in the reply")
        }

    override suspend fun rules(channelId: String): List<ChannelRule> =
        withContext(Dispatchers.IO) {
            parseChannelRules(
                client.requestOrThrow("GET", ApiConfig.url(rulesPath(channelId)), label = "Channel rules request"),
            )
        }

    override suspend fun deleteRule(
        channelId: String,
        ruleId: String,
    ) {
        withContext(Dispatchers.IO) {
            client.requestOrThrow(
                "DELETE",
                ApiConfig.url("${rulesPath(channelId)}/${encodePathSegment(ruleId)}"),
                label = "Delete channel rule",
            )
        }
    }

    override suspend fun delete(channelId: String) {
        withContext(Dispatchers.IO) {
            try {
                client.requestOrThrow(
                    "DELETE",
                    ApiConfig.url("/api/conversations/${encodePathSegment(channelId)}"),
                    label = "Delete channel",
                )
            } catch (e: ApiError) {
                // Already gone: an earlier try reached the server but its answer was lost.
                if (e.status != 404) throw e
            }
        }
    }
}

private fun rulesPath(channelId: String) = "$CHAT_CHANNELS_PATH/${encodePathSegment(channelId)}/rules"

internal fun parseChannelRules(body: String): List<ChannelRule> {
    val array = unwrapList(body, "rules", "Channel rules")
    return (0 until array.length()).mapNotNull { index ->
        val row = array.optJSONObject(index) ?: return@mapNotNull null
        val id = row.optTrimmedString("id") ?: return@mapNotNull null
        val rule = row.optTrimmedString("rule") ?: return@mapNotNull null
        ChannelRule(id = id, rule = rule)
    }
}

/** Trimmed and cut to the server limits: title 80, group 40 (blank = none), subtitle 120. */
internal fun newChannelPayload(channel: NewChatChannel): JSONObject =
    JSONObject().apply {
        put("title", channel.title.trim().take(CHANNEL_TITLE_MAX))
        put(
            "group",
            channel.group
                ?.trim()
                ?.take(CHANNEL_GROUP_MAX)
                ?.takeIf { it.isNotEmpty() } ?: JSONObject.NULL,
        )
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
    val id = optTrimmedString("id") ?: return null
    return ChatChannel(
        id = id,
        title = optTrimmedString("title") ?: "",
        group = optTrimmedString("group"),
        icon = optTrimmedString("icon") ?: "chat",
        color = optTrimmedString("color") ?: "clay",
        subtitle = optTrimmedString("subtitle") ?: "",
        everything = optBoolean("everything", false),
    )
}

/**
 * The owner's channels for the Sidebar. Signed out (no [dataSource]) the list stays empty. A failed load keeps
 * the last list, so the Sidebar never blanks on a bad network.
 */
class ChatChannelsRepository(
    private val dataSource: ChatChannelsDataSource?,
) {
    private val _channels = MutableStateFlow<List<ChatChannel>>(emptyList())
    val channels: StateFlow<List<ChatChannel>> = _channels.asStateFlow()

    private val _loadEnded = MutableStateFlow(false)

    /** Whether the last [load] is over, read or failed: an empty list then is not "still loading". */
    val loadEnded: StateFlow<Boolean> = _loadEnded.asStateFlow()

    suspend fun load() {
        val source = dataSource ?: return
        _loadEnded.value = false
        try {
            _channels.value = source.fetch()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Keep the last list; the next open of the Sidebar tries again.
        }
        _loadEnded.value = true
    }

    /** The channel's saved rules, or null when signed out or they could not be read. */
    suspend fun rules(channelId: String): List<ChannelRule>? {
        val source = dataSource ?: return null
        return try {
            source.rules(channelId)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    /** Deletes one saved rule; false when signed out or the server refused. */
    suspend fun deleteRule(
        channelId: String,
        ruleId: String,
    ): Boolean {
        val source = dataSource ?: return false
        return try {
            source.deleteRule(channelId, ruleId)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    /** Deletes the channel and drops it from [channels]; false when signed out or the server refused. */
    suspend fun delete(channelId: String): Boolean {
        val source = dataSource ?: return false
        return try {
            source.delete(channelId)
            _channels.update { channels -> channels.filterNot { it.id == channelId } }
            true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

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
