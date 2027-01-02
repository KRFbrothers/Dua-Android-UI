package ai.duagenai.design.core.data

import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.core.common.AGENT_CHAT_PREFIX
import ai.duagenai.design.core.common.GROUP_CHAT_PREFIX
import ai.duagenai.design.core.common.isOfficialAgentThread
import ai.duagenai.design.core.model.AnsweredBy
import ai.duagenai.design.core.model.EngineRuntime
import ai.duagenai.design.core.model.SavedMessage
import ai.duagenai.design.core.network.ApiConfig
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.network.CHAT_READ_TIMEOUT_MS
import ai.duagenai.design.core.network.HttpClientProvider
import ai.duagenai.design.core.network.JsonHttpClient
import ai.duagenai.design.core.network.SessionRefresher
import ai.duagenai.design.core.network.UrlConnectionTransport
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext

/* ============================================================================
 *  Live chat — one turn against dua-backend.
 *
 *  A normal thread goes to the Node API (`mode: "auto"`, `stream: false`).
 *  Dua AI ([AGENT_CHAT_ID] / [OFFICIAL_AGENT_ID]) goes to the Python engine
 *  (`mode: "agent"`, `stream: true`) with the enabled skill ids. The screen
 *  stays on the canned offline reply until a session token exists, unless a
 *  caller injects a source.
 *
 *  Sends one user turn and returns the assistant text.
 *
 *  @param skills the enabled Dua AI skill ids. A normal thread ignores them.
 *  @param history the turns the user saw BEFORE [text], oldest first. Only the
 *    Dua AI engine thread sends them (see [chatHistoryTurns]); a normal Node
 *    thread ignores them, so its payload is unchanged. Defaults to empty.
 *
 *  The overloads that take a `conversationId` are what the chat screen calls.
 *  Their default bodies drop the id and delegate to the original methods, so a
 *  fake source that overrides only the original methods keeps working.
 * ==========================================================================*/

/** Live SSE progress update emitted by the agent engine (`type: "progress"`). */
data class ChatProgressEvent(
    val step: String,
    val label: String,
    val state: String = "active",
)

/**
 * One of the user's own agents that Dua AI suggests for this request
 * (engine `type: "agent_suggestion"`, Dua-Backend `agent_suggest.py`). Nothing
 * is called until the user taps it; the tap fills an @mention into the composer.
 */
data class AgentSuggestion(
    val agentId: String,
    val agentName: String,
    val reason: String = "",
)

/**
 * Something Dua AI saved to Space during a reply (engine `space_artifact_saved` /
 * `space_memory_saved`, Dua-Backend `sse.mjs` `TYPES` and `agent_tools.py`
 * `save_to_space`): `{ "type", "id", "title_or_topic", "kind" }`. It is already
 * stored; the chat only confirms it and Space refreshes its list.
 */
data class SpaceSavedEvent(
    val target: Target,
    val id: String,
    /** The artifact title, or the memory's topic or title; may be empty. */
    val title: String = "",
    /** The artifact kind (`document`, `code`, ...) or `memory`. */
    val kind: String = "",
) {
    enum class Target { Artifact, Memory }
}

/**
 * App-wide stream of [SpaceSavedEvent]s, so the Artifacts and Memory
 * repositories refresh without the chat knowing about them
 * (`DefaultAppContainer` collects it). Never replays an old save.
 */
object SpaceSaveEvents {
    private val _events = MutableSharedFlow<SpaceSavedEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<SpaceSavedEvent> = _events.asSharedFlow()

    fun emit(event: SpaceSavedEvent) {
        _events.tryEmit(event)
    }
}

/**
 * The chat turn's own listener for [SpaceSavedEvent]s, carried in the
 * coroutine context of the `streamMessage` call. [RemoteChatDataSource] hands
 * every save of THIS reply to it, so the confirmation chip lands in the thread
 * that asked, without another parameter on [ChatDataSource.streamMessage].
 */
class SpaceSaveSink(
    val onSaved: (SpaceSavedEvent) -> Unit,
) : AbstractCoroutineContextElement(SpaceSaveSink) {
    companion object Key : CoroutineContext.Key<SpaceSaveSink>
}

/**
 * The chat turn's listener for a rule Dua saved for this channel (engine `channel_rule_saved`
 * `{ "type", "id", "rule", "channelId" }`, Dua-Backend `agent_tools.py` `save_channel_rule`), carried
 * in the coroutine context like [SpaceSaveSink]. Only a Dua AI engine turn asks for it (`channelRules: true`).
 */
class ChannelRuleSink(
    val onSaved: (rule: String) -> Unit,
) : AbstractCoroutineContextElement(ChannelRuleSink) {
    companion object Key : CoroutineContext.Key<ChannelRuleSink>
}

/**
 * The chat turn's listener for Dua AI's quick replies (engine `type: "reply_suggestions"`,
 * Dua-Backend `reply_suggest.py`), carried in the coroutine context of the `streamMessage` call
 * like [SpaceSaveSink]. Only a Dua AI engine turn asks for them (`replySuggestions: true`).
 */
class ReplySuggestionSink(
    val onReplies: (List<String>) -> Unit,
) : AbstractCoroutineContextElement(ReplySuggestionSink) {
    companion object Key : CoroutineContext.Key<ReplySuggestionSink>
}

/**
 * Lets Dua AI hand this turn to one of the owner's own agents (engine `agentAuto: true`, Dua-Backend
 * `agent_suggest.py`), carried in the coroutine context of the `streamMessage` call like [SpaceSaveSink].
 * Without it the engine answers as Dua AI, and the request body is unchanged.
 *
 * @param previousAgentId the agent that wrote the last reply, so a follow-up can stay with it; null after Dua AI.
 * @param onSelected called before the first text when an agent answers (engine `type: "agent_selected"`).
 *   The text deltas that follow carry no agent of their own.
 */
class AutoAgentTurn(
    val previousAgentId: String?,
    val onSelected: (agentId: String, agentName: String) -> Unit,
) : AbstractCoroutineContextElement(AutoAgentTurn) {
    companion object Key : CoroutineContext.Key<AutoAgentTurn>
}

/**
 * The chat turn's listener for what wrote the reply (`answered_by`, Dua-Backend `API_CONTRACT.md` "Who answered"),
 * carried in the coroutine context of the `streamMessage` call like [SpaceSaveSink]. An older server, an error or
 * a stopped reply sends nothing. `agentId` is set only on a tagged reply (a group chat or an @mention).
 */
class AnsweredBySink(
    val onAnswered: (agentId: String?, answeredBy: AnsweredBy) -> Unit,
) : AbstractCoroutineContextElement(AnsweredBySink) {
    companion object Key : CoroutineContext.Key<AnsweredBySink>
}

/**
 * Names this reply for the server (Dua-Backend `runId`, a UUID), so that Stop can end it there
 * ([ConversationsDataSource.stopReply]). Carried in the coroutine context of the `streamMessage` call.
 */
class ReplyRun(
    val id: String,
) : AbstractCoroutineContextElement(ReplyRun) {
    companion object Key : CoroutineContext.Key<ReplyRun>
}

/**
 * Pending owner confirmation emitted by the agent engine (`type: "approval"`).
 * Kept immutable so Compose renders each card cleanly and transitions it in-place
 * once `POST /api/agent/action` returns.
 */
data class PendingAgentApproval(
    val id: String,
    val tool: String,
    val title: String,
    val details: List<String> = emptyList(),
    val expiresInSeconds: Int = 900,
    val diff: String? = null,
    val diffTruncated: Boolean = false,
    val submitting: Boolean = false,
    val resolutionStatus: String? = null,
    val resolutionText: String? = null,
    val errorMessage: String? = null,
)

/** Outcome returned by `POST /api/agent/action` (`status`: `"done"`, `"failed"`, or `"rejected"`). */
data class AgentActionResult(
    val status: String,
    val text: String,
    val tool: String = "",
)

/**
 * One file's bytes for the AI, already base64 (no line breaks).
 *
 * Sent as a top-level `attachments` entry `{ name, mimeType, data }`: the
 * Node API (`attachmentParts` in Dua-Backend `attachments.mjs`) and the
 * engine (`decode_attachments` in `app.py`) both read that shape.
 * [toString] never prints [base64].
 */
data class ChatFilePayload(
    val name: String,
    val mimeType: String,
    val base64: String,
    val byteCount: Int,
) {
    override fun toString(): String = "ChatFilePayload(name=$name, mimeType=$mimeType, bytes=$byteCount)"
}

/**
 * A file, photo, video or camera capture attached to the composer before send.
 *
 * Kept in `core/data` so [ChatTranscriptStore] can cache staged attachments per `chatId`
 * in memory across back navigation and thread switches without depending on `feature/chat`.
 * Binary [file] bytes are never serialized to `SharedPreferences`.
 *
 * @property chipLabel the unique chip text shown in `ChatBar.contextChips`.
 * @property promptBlock the text/metadata block merged into the outgoing user turn.
 * @property file the photo, PDF or video bytes the AI reads, or null for a
 *   text file (already inside [promptBlock]) or a file too big to send.
 * @property tooLarge true when the file was too big to send; only its name goes.
 * @property previewImage a photo's small picture for its composer chip, kept in memory only.
 */
@Immutable
data class ChatAttachment(
    val chipLabel: String,
    val promptBlock: String,
    val file: ChatFilePayload? = null,
    val tooLarge: Boolean = false,
    val previewImage: ImageBitmap? = null,
)

/** Node `/api/chat` limits (Dua-Backend `attachmentParts`): 3 files, 2 MB total, JPEG/PNG/WebP/PDF. */
internal const val API_MAX_FILES = 3
internal const val API_MAX_FILE_BYTES = 2 * 1024 * 1024
private val API_FILE_TYPES = setOf("image/jpeg", "image/png", "image/webp", "application/pdf")

/**
 * Engine limits for Dua AI: the gateway body is 5 MiB and base64 adds a
 * third, so 3 MB of raw bytes in total; images, PDF, audio and video.
 */
internal const val ENGINE_MAX_FILES = 5
internal const val ENGINE_MAX_FILE_BYTES = 3 * 1024 * 1024
private val ENGINE_FILE_PREFIXES = listOf("image/", "application/pdf", "audio/", "video/")

/**
 * The [files] one request may carry, in order, inside the target's count,
 * byte and type limits. A file that does not fit is left out (its text line
 * is still in the turn), so one big file never fails the whole message.
 */
internal fun sendableFiles(
    files: List<ChatFilePayload>,
    engine: Boolean,
): List<ChatFilePayload> {
    val maxFiles = if (engine) ENGINE_MAX_FILES else API_MAX_FILES
    val maxBytes = if (engine) ENGINE_MAX_FILE_BYTES else API_MAX_FILE_BYTES
    var total = 0
    val result = mutableListOf<ChatFilePayload>()
    for (file in files) {
        val typeOk =
            if (engine) {
                ENGINE_FILE_PREFIXES.any { file.mimeType.startsWith(it) }
            } else {
                file.mimeType in API_FILE_TYPES
            }
        if (!typeOk || file.base64.isEmpty() || file.byteCount <= 0) continue
        if (result.size >= maxFiles || total + file.byteCount > maxBytes) continue
        total += file.byteCount
        result += file
    }
    return result
}

interface ChatDataSource {
    suspend fun sendMessage(
        chatId: String,
        text: String,
        skills: Set<String>,
        history: List<SavedMessage> = emptyList(),
    ): String

    /**
     * [sendMessage] for a thread with a persisted conversation.
     *
     * @param conversationId the server conversation UUID of this thread, or null
     *   for a new or unpersisted chat. [RemoteChatDataSource] sends it to the
     *   Python engine as `conversation_id`; the default drops it.
     */
    suspend fun sendMessage(
        chatId: String,
        text: String,
        skills: Set<String>,
        history: List<SavedMessage> = emptyList(),
        conversationId: String?,
    ): String = sendMessage(chatId, text, skills, history)

    suspend fun streamMessage(
        chatId: String,
        text: String,
        skills: Set<String>,
        history: List<SavedMessage> = emptyList(),
        onChunk: (agentId: String?, agentName: String?, delta: String) -> Unit = { _, _, _ -> },
        onAgentDone: (agentId: String?, agentName: String?) -> Unit = { _, _ -> },
    ): String {
        val reply = sendMessage(chatId, text, skills, history)
        onChunk(null, null, reply)
        onAgentDone(null, null)
        return reply
    }

    /** [streamMessage] with the thread's conversation UUID; see the [sendMessage] overload. */
    suspend fun streamMessage(
        chatId: String,
        text: String,
        skills: Set<String>,
        history: List<SavedMessage> = emptyList(),
        conversationId: String?,
        onChunk: (agentId: String?, agentName: String?, delta: String) -> Unit = { _, _, _ -> },
        onAgentDone: (agentId: String?, agentName: String?) -> Unit = { _, _ -> },
    ): String = streamMessage(chatId, text, skills, history, onChunk, onAgentDone)

    /**
     * [streamMessage] also surfacing structured `progress` and `approval` SSE events.
     *
     * @param agentMode Dua AI's composer mode as the engine's `agentMode`
     *   (`auto`, `instant`, `agentic`), or null to leave it out. Only a Dua AI
     *   thread sends it; the default drops it.
     * @param files photos, PDFs and videos for this turn; [sendableFiles]
     *   picks what the target accepts. The default drops them.
     * @param onSuggestion Dua AI's suggested agent (`agent_suggestion`), if any.
     * @param viaApi true sends a Dua AI thread's turn to the Node `/api/chat`
     *   instead of the agent gateway: a turn that @mentions one of the user's
     *   own agents, which only the Node conversation chat resolves.
     * @param contextActions the composer's Memory / Recall taps for this turn,
     *   as the engine's `contextActions` (`remember`, `recall`); engine body only.
     * @param onMemoryFact a fact Dua AI's `remember` tool proposes (`memory`
     *   event). Nothing is saved until the user confirms it.
     * @param onThinking a Dua AI thought-summary chunk (`thinking` event),
     *   shown in the chat's Thought card; never part of the answer text.
     * @param thinkingLevel Dua AI's composer thinking level as the engine's
     *   `thinkingLevel` (`low`, `medium`, `high`), or null to leave it out
     *   so the server decides. Only a Dua AI engine turn sends it.
     * @param replyLanguage the chat info drawer's "Reply language" as the
     *   engine's `replyLanguage` (one of [REPLY_LANGUAGES]), or null
     *   to leave it out. Only a Dua AI engine turn sends it.
     */
    suspend fun streamMessage(
        chatId: String,
        text: String,
        skills: Set<String>,
        history: List<SavedMessage> = emptyList(),
        conversationId: String?,
        onChunk: (agentId: String?, agentName: String?, delta: String) -> Unit = { _, _, _ -> },
        onAgentDone: (agentId: String?, agentName: String?) -> Unit = { _, _ -> },
        onProgress: (ChatProgressEvent) -> Unit = {},
        onApproval: (PendingAgentApproval) -> Unit = {},
        agentMode: String? = null,
        files: List<ChatFilePayload> = emptyList(),
        onSuggestion: (AgentSuggestion) -> Unit = {},
        viaApi: Boolean = false,
        contextActions: List<String> = emptyList(),
        onMemoryFact: (String) -> Unit = {},
        onThinking: (agentId: String?, agentName: String?, delta: String) -> Unit = { _, _, _ -> },
        thinkingLevel: String? = null,
        replyLanguage: String? = null,
    ): String = streamMessage(chatId, text, skills, history, conversationId, onChunk, onAgentDone)

    /** [streamMessage] with explicit attached memory notes passed in the request `memory` field. */
    suspend fun streamMessage(
        chatId: String,
        text: String,
        skills: Set<String>,
        history: List<SavedMessage>,
        conversationId: String?,
        onChunk: (agentId: String?, agentName: String?, delta: String) -> Unit,
        onAgentDone: (agentId: String?, agentName: String?) -> Unit,
        onProgress: (ChatProgressEvent) -> Unit,
        onApproval: (PendingAgentApproval) -> Unit,
        agentMode: String?,
        files: List<ChatFilePayload>,
        onSuggestion: (AgentSuggestion) -> Unit,
        viaApi: Boolean,
        contextActions: List<String>,
        onMemoryFact: (String) -> Unit,
        onThinking: (agentId: String?, agentName: String?, delta: String) -> Unit,
        thinkingLevel: String?,
        replyLanguage: String?,
        memory: String?,
    ): String =
        streamMessage(
            chatId = chatId,
            text = text,
            skills = skills,
            history = history,
            conversationId = conversationId,
            onChunk = onChunk,
            onAgentDone = onAgentDone,
            onProgress = onProgress,
            onApproval = onApproval,
            agentMode = agentMode,
            files = files,
            onSuggestion = onSuggestion,
            viaApi = viaApi,
            contextActions = contextActions,
            onMemoryFact = onMemoryFact,
            onThinking = onThinking,
            thinkingLevel = thinkingLevel,
            replyLanguage = replyLanguage,
        )

    /** [streamMessage] with an optional backend [runtimeHint] (`auto`, `langgraph`, `mastra`, `maf`). */
    suspend fun streamMessage(
        chatId: String,
        text: String,
        skills: Set<String>,
        history: List<SavedMessage>,
        conversationId: String?,
        onChunk: (agentId: String?, agentName: String?, delta: String) -> Unit,
        onAgentDone: (agentId: String?, agentName: String?) -> Unit,
        onProgress: (ChatProgressEvent) -> Unit,
        onApproval: (PendingAgentApproval) -> Unit,
        agentMode: String?,
        files: List<ChatFilePayload>,
        onSuggestion: (AgentSuggestion) -> Unit,
        viaApi: Boolean,
        contextActions: List<String>,
        onMemoryFact: (String) -> Unit,
        onThinking: (agentId: String?, agentName: String?, delta: String) -> Unit,
        thinkingLevel: String?,
        replyLanguage: String?,
        memory: String?,
        runtimeHint: String?,
    ): String =
        streamMessage(
            chatId = chatId,
            text = text,
            skills = skills,
            history = history,
            conversationId = conversationId,
            onChunk = onChunk,
            onAgentDone = onAgentDone,
            onProgress = onProgress,
            onApproval = onApproval,
            agentMode = agentMode,
            files = files,
            onSuggestion = onSuggestion,
            viaApi = viaApi,
            contextActions = contextActions,
            onMemoryFact = onMemoryFact,
            onThinking = onThinking,
            thinkingLevel = thinkingLevel,
            replyLanguage = replyLanguage,
            memory = memory,
        )

    /** Submits an approve/reject decision for a pending Agent approval (`POST /api/agent/action`). */
    suspend fun submitAgentAction(
        approvalId: String,
        approve: Boolean,
    ): AgentActionResult = throw UnsupportedOperationException("Agent approvals are unavailable offline.")
}

/**
 * A reply that failed without an HTTP or server error to show: the stream
 * ended with no text, or broke in a way that is not an [ApiError].
 *
 * The data layer has no `Context`, so it carries a [reason] and the chat
 * screen picks the sentence from `strings.xml` (`chat_reply_empty`,
 * `chat_reply_interrupted`). The exception message is the reason name only,
 * never a server body, a stack trace or a token.
 */
class ChatReplyException(
    val reason: Reason,
    cause: Throwable? = null,
) : Exception(reason.name, cause) {
    enum class Reason {
        /** The server finished (or closed the stream) without any answer text. */
        EMPTY_REPLY,

        /** The stream broke with a failure that is neither HTTP nor network. */
        INTERRUPTED,
    }
}

/**
 * The live `POST /api/chat` source.
 *
 * @param client where the request goes. Defaults to a client that reads
 *   [TokenStore] and waits [CHAT_READ_TIMEOUT_MS] (3 minutes). A long document
 *   or agent turn on Cloud Run outlives the old 2 minute read, and that
 *   timeout looked like a dead connection. A test injects a fake-transport client.
 *
 * ONE request per turn. `POST /api/chat` is never sent a second time by this
 * class: once the request left the phone the server may already be running
 * the model and tools, so a blind re-post after a server error, a read
 * timeout or a dropped socket could double the cost and the actions. The only
 * non-stream fallback is parsing the SAME response when the server answered
 * with plain JSON instead of SSE; anything else surfaces as an error and the
 * user decides with the chat screen's manual Retry.
 */
class RemoteChatDataSource(
    private val client: JsonHttpClient =
        JsonHttpClient(
            transport = UrlConnectionTransport(readTimeoutMs = CHAT_READ_TIMEOUT_MS),
            label = "Chat request",
            tokenProvider = TokenStore.provider,
            sessionRefresher = SessionRefresher { failed -> TokenStore.refreshSession(failed) },
            isOnline = { HttpClientProvider.isOnline() },
        ),
) : ChatDataSource {
    override suspend fun sendMessage(
        chatId: String,
        text: String,
        skills: Set<String>,
        history: List<SavedMessage>,
    ): String = sendMessage(chatId, text, skills, history, conversationId = null)

    override suspend fun sendMessage(
        chatId: String,
        text: String,
        skills: Set<String>,
        history: List<SavedMessage>,
        conversationId: String?,
    ): String =
        withContext(Dispatchers.IO) {
            val isEngine = isOfficialAgentThread(chatId)
            val url = if (isEngine) ApiConfig.url(AGENT_GATEWAY_PATH) else ApiConfig.url("/api/chat")
            val payload =
                buildChatPayload(chatId, text, skills, history, stream = isEngine, conversationId = conversationId)
            val body = client.requestOrThrow("POST", url, payload.toString(), label = "Chat request")
            if (isEngine) parseAgentReply(body) else plainChatText(body)
        }

    override suspend fun streamMessage(
        chatId: String,
        text: String,
        skills: Set<String>,
        history: List<SavedMessage>,
        onChunk: (agentId: String?, agentName: String?, delta: String) -> Unit,
        onAgentDone: (agentId: String?, agentName: String?) -> Unit,
    ): String =
        streamMessage(
            chatId,
            text,
            skills,
            history,
            conversationId = null,
            onChunk = onChunk,
            onAgentDone = onAgentDone,
        )

    override suspend fun streamMessage(
        chatId: String,
        text: String,
        skills: Set<String>,
        history: List<SavedMessage>,
        conversationId: String?,
        onChunk: (agentId: String?, agentName: String?, delta: String) -> Unit,
        onAgentDone: (agentId: String?, agentName: String?) -> Unit,
    ): String =
        streamMessage(
            chatId = chatId,
            text = text,
            skills = skills,
            history = history,
            conversationId = conversationId,
            onChunk = onChunk,
            onAgentDone = onAgentDone,
            onProgress = {},
            onApproval = {},
            agentMode = null,
            files = emptyList(),
            onSuggestion = {},
            viaApi = false,
            contextActions = emptyList(),
            onMemoryFact = {},
            onThinking = { _, _, _ -> },
            thinkingLevel = null,
            replyLanguage = null,
        )

    override suspend fun streamMessage(
        chatId: String,
        text: String,
        skills: Set<String>,
        history: List<SavedMessage>,
        conversationId: String?,
        onChunk: (agentId: String?, agentName: String?, delta: String) -> Unit,
        onAgentDone: (agentId: String?, agentName: String?) -> Unit,
        onProgress: (ChatProgressEvent) -> Unit,
        onApproval: (PendingAgentApproval) -> Unit,
        agentMode: String?,
        files: List<ChatFilePayload>,
        onSuggestion: (AgentSuggestion) -> Unit,
        viaApi: Boolean,
        contextActions: List<String>,
        onMemoryFact: (String) -> Unit,
        onThinking: (agentId: String?, agentName: String?, delta: String) -> Unit,
        thinkingLevel: String?,
        replyLanguage: String?,
    ): String =
        streamMessage(
            chatId = chatId,
            text = text,
            skills = skills,
            history = history,
            conversationId = conversationId,
            onChunk = onChunk,
            onAgentDone = onAgentDone,
            onProgress = onProgress,
            onApproval = onApproval,
            agentMode = agentMode,
            files = files,
            onSuggestion = onSuggestion,
            viaApi = viaApi,
            contextActions = contextActions,
            onMemoryFact = onMemoryFact,
            onThinking = onThinking,
            thinkingLevel = thinkingLevel,
            replyLanguage = replyLanguage,
            memory = null,
        )

    override suspend fun streamMessage(
        chatId: String,
        text: String,
        skills: Set<String>,
        history: List<SavedMessage>,
        conversationId: String?,
        onChunk: (agentId: String?, agentName: String?, delta: String) -> Unit,
        onAgentDone: (agentId: String?, agentName: String?) -> Unit,
        onProgress: (ChatProgressEvent) -> Unit,
        onApproval: (PendingAgentApproval) -> Unit,
        agentMode: String?,
        files: List<ChatFilePayload>,
        onSuggestion: (AgentSuggestion) -> Unit,
        viaApi: Boolean,
        contextActions: List<String>,
        onMemoryFact: (String) -> Unit,
        onThinking: (agentId: String?, agentName: String?, delta: String) -> Unit,
        thinkingLevel: String?,
        replyLanguage: String?,
        memory: String?,
    ): String =
        streamMessage(
            chatId = chatId,
            text = text,
            skills = skills,
            history = history,
            conversationId = conversationId,
            onChunk = onChunk,
            onAgentDone = onAgentDone,
            onProgress = onProgress,
            onApproval = onApproval,
            agentMode = agentMode,
            files = files,
            onSuggestion = onSuggestion,
            viaApi = viaApi,
            contextActions = contextActions,
            onMemoryFact = onMemoryFact,
            onThinking = onThinking,
            thinkingLevel = thinkingLevel,
            replyLanguage = replyLanguage,
            memory = memory,
            runtimeHint = null,
        )

    override suspend fun streamMessage(
        chatId: String,
        text: String,
        skills: Set<String>,
        history: List<SavedMessage>,
        conversationId: String?,
        onChunk: (agentId: String?, agentName: String?, delta: String) -> Unit,
        onAgentDone: (agentId: String?, agentName: String?) -> Unit,
        onProgress: (ChatProgressEvent) -> Unit,
        onApproval: (PendingAgentApproval) -> Unit,
        agentMode: String?,
        files: List<ChatFilePayload>,
        onSuggestion: (AgentSuggestion) -> Unit,
        viaApi: Boolean,
        contextActions: List<String>,
        onMemoryFact: (String) -> Unit,
        onThinking: (agentId: String?, agentName: String?, delta: String) -> Unit,
        thinkingLevel: String?,
        replyLanguage: String?,
        memory: String?,
        runtimeHint: String?,
    ): String =
        withContext(Dispatchers.IO) {
            val isEngine = isOfficialAgentThread(chatId) && !viaApi
            val autoAgent = coroutineContext[AutoAgentTurn]
            val payload =
                buildChatPayload(
                    chatId,
                    text,
                    skills,
                    history,
                    stream = true,
                    conversationId = conversationId,
                    agentMode = agentMode,
                    files = files,
                    viaApi = viaApi,
                    contextActions = contextActions,
                    thinkingLevel = thinkingLevel,
                    replyLanguage = replyLanguage,
                    memory = memory,
                    autoAgent = autoAgent,
                    runtimeHint = runtimeHint,
                )
            // The server finds the run by its conversation, so a turn without one has nothing to stop there.
            coroutineContext[ReplyRun]?.takeIf { payload.has("conversation_id") }?.let { payload.put("runId", it.id) }
            val url = if (isEngine) ApiConfig.url(AGENT_GATEWAY_PATH) else ApiConfig.url("/api/chat")
            val spaceSink = coroutineContext[SpaceSaveSink]
            val replySink = coroutineContext[ReplySuggestionSink]
            val ruleSink = coroutineContext[ChannelRuleSink]
            val answeredSink = coroutineContext[AnsweredBySink]

            // The server's own `event: error` (always the LAST event of a failed
            // reply) is kept by the parser and thrown after the stream ends, so the
            // partial text already shown stays and the UI gets the server's message.
            val parser =
                ChatStreamParser(
                    onText = onChunk,
                    onAgentDone = onAgentDone,
                    onProgress = onProgress,
                    onApproval = onApproval,
                    onSuggestion = onSuggestion,
                    onMemoryFact = onMemoryFact,
                    onThinking = onThinking,
                    onSpaceSaved = { saved ->
                        SpaceSaveEvents.emit(saved)
                        spaceSink?.onSaved?.invoke(saved)
                    },
                    onReplySuggestions = { replies -> replySink?.onReplies?.invoke(replies) },
                    onChannelRuleSaved = { rule -> ruleSink?.onSaved?.invoke(rule) },
                    onAgentSelected = { id, name -> autoAgent?.onSelected?.invoke(id, name) },
                    onAnsweredBy = { agentId, answeredBy -> answeredSink?.onAnswered?.invoke(agentId, answeredBy) },
                    onA2uiSurface = { surface -> A2uiSurfaceStore.put(chatId, surface) },
                )

            try {
                client.stream("POST", url, payload.toString(), label = "Chat request") { line ->
                    // The read loop is blocking and never checks for cancellation
                    // on its own. Check before every line, so Stop (or leaving the
                    // screen) ends the stream: no more deltas reach the UI, and the
                    // transport's `finally` disconnects so the server stops too.
                    ensureActive()
                    parser.accept(line)
                }
            } catch (e: CancellationException) {
                // A cancelled stream is not a failed stream (screen left, scope
                // cleared): rethrow it untouched.
                throw e
            } catch (e: ApiError) {
                // HTTP status, network drop or read timeout. NO second POST: the
                // server may already be running this turn. A server error event
                // that arrived before the drop wins, since it says more.
                parser.error?.let { throw it }
                throw e.scrubbedForChat()
            } catch (e: Exception) {
                parser.error?.let { throw it }
                throw ChatReplyException(ChatReplyException.Reason.INTERRUPTED, e)
            }

            parser.finish()
        }

    override suspend fun submitAgentAction(
        approvalId: String,
        approve: Boolean,
    ): AgentActionResult =
        withContext(Dispatchers.IO) {
            val id = approvalId.trim()
            if (id.isEmpty()) throw ApiError.forMalformedResponse("Agent action")
            val payload =
                JSONObject()
                    .put("id", id)
                    .put("decision", if (approve) "approve" else "reject")
                    .toString()
            val body =
                try {
                    client
                        .requestOrThrow("POST", ApiConfig.engineUrl(AGENT_ACTION_PATH), payload, label = "Agent action")
                } catch (e: CancellationException) {
                    throw e
                } catch (e: ApiError) {
                    throw e.scrubbedForChat()
                }
            val obj =
                runCatching { JSONObject(body) }.getOrNull()
                    ?: throw ApiError.forMalformedResponse("Agent action")
            val status = obj.optString("status").trim()
            val text = obj.optString("text").trim()
            if (status !in VALID_ACTION_STATUSES || text.isEmpty()) {
                throw ApiError.forMalformedResponse("Agent action")
            }
            AgentActionResult(
                status = status,
                text = text,
                tool = obj.optString("tool").trim(),
            )
        }

    internal fun buildChatPayload(
        chatId: String,
        text: String,
        skills: Set<String>,
        history: List<SavedMessage>,
        stream: Boolean,
        conversationId: String?,
        agentMode: String? = null,
        files: List<ChatFilePayload> = emptyList(),
        viaApi: Boolean = false,
        contextActions: List<String> = emptyList(),
        thinkingLevel: String? = null,
        replyLanguage: String? = null,
        memory: String? = null,
        autoAgent: AutoAgentTurn? = null,
        runtimeHint: String? = null,
    ): JSONObject {
        val isEngine = isOfficialAgentThread(chatId) && !viaApi
        // The prior turns go first on both processes: neither backend loads the
        // earlier turns from storage, so a request without them has no memory of
        // the thread.
        val messages = chatHistoryTurns(history)
        messages.put(
            JSONObject()
                .put("role", "user")
                .put("text", text),
        )
        val payload =
            JSONObject()
                .put("model", "Dua")
                .put("mode", if (isEngine) "agent" else "auto")
                .put("stream", stream)
                .put("messages", messages)

        // Both processes accept `conversation_id` only as a UUID and answer
        // anything else with 400 "Invalid conversation_id." (Node:
        // `UUID` in apps/api/src/core/conversations.mjs; engine: API_CONTRACT.md).
        // So only a real conversation UUID goes out, the caller's
        // [conversationId] first. A new or local thread (`chat_…`, `dua-<uuid>`,
        // `group_<uuid>`, `made_agent_…`) omits the key instead of failing.
        chatConversationId(conversationId, chatId)?.let { payload.put("conversation_id", it) }

        // The newest turn's photos/PDFs/videos: the same `{ name, mimeType, data }`
        // shape on both processes, filtered to what that process accepts.
        val sendable = sendableFiles(files, engine = isEngine)
        if (sendable.isNotEmpty()) {
            val list = JSONArray()
            sendable.forEach { file ->
                list.put(
                    JSONObject()
                        .put("name", file.name)
                        .put("mimeType", file.mimeType)
                        .put("data", file.base64),
                )
            }
            payload.put("attachments", list)
        }

        if (isEngine) {
            payload.put("skills", skillIds(skills))
            // Dua-Backend engine `agentMode` (Agent mode only); an older engine ignores it.
            agentMode?.let { payload.put("agentMode", it) }
            // Dua-Backend engine `thinkingLevel` (`low`/`medium`/`high`); omitted so the server decides.
            if (thinkingLevel in THINKING_LEVELS) payload.put("thinkingLevel", thinkingLevel)
            // Dua-Backend runtime selector (`langgraph`/`mastra`/`maf`); falls back to ADK if off. Auto is left out:
            // any hint switches the reply to Unified SSE v1, which has no sources, images or approval diff.
            val runtime = EngineRuntime.fromApiValue(runtimeHint)
            if (runtime != EngineRuntime.AUTO) payload.put("runtimeHint", runtime.apiValue)
            // Dua-Backend engine `replyLanguage` (a fixed list); omitted so the reply follows the user's language.
            if (replyLanguage in REPLY_LANGUAGES) payload.put("replyLanguage", replyLanguage)
            // Dua-Backend engine `contextActions` (Memory / Recall chips); an older engine ignores it.
            val actions = contextActions.filter { it in CONTEXT_ACTIONS }.distinct()
            if (actions.isNotEmpty()) payload.put("contextActions", JSONArray(actions))
            // Dua-Backend engine `replySuggestions` (Duet quick replies, `reply_suggest.py`); an older engine ignores it.
            if (stream) payload.put("replySuggestions", true)
            // Dua-Backend engine `agentAuto` and `previousAgentId` (`agent_suggest.py`); an older engine ignores them.
            if (stream && autoAgent != null) {
                payload.put("agentAuto", true)
                autoAgent.previousAgentId?.let { payload.put("previousAgentId", it) }
            }
            // Dua-Backend engine `canvasLinks`: the app opens `dua://canvas/<id>` itself (Duet inline link).
            payload.put("canvasLinks", true)
            // Dua-Backend engine `answeredBy`: the label under the reply (`answered_by`); an older engine ignores it.
            payload.put("answeredBy", true)
            // Dua-Backend engine `replyCharts`: the app draws a `dua-chart` fence itself (`ChatFence`).
            payload.put("replyCharts", true)
            // Dua-Backend engine `channelRules` (a `channel_rule_saved` event after a saved rule) and
            // `channelLinks` (the app opens `dua://channel/<id>` itself); both only matter in a channel chat.
            payload.put("channelRules", true)
            payload.put("channelLinks", true)
        }
        val cleanMemory = memory?.trim()?.take(2800)?.takeIf { it.isNotEmpty() }
        if (cleanMemory != null) payload.put("memory", cleanMemory)
        return payload
    }
}

/**
 * Dua AI's chat route: the Node API's agent gateway, not the engine.
 *
 * dua-api checks the session, owner access policy, and the daily quota
 * there, then forwards the same body to the Python engine's `/api/chat`
 * (Dua-Backend `handleNativeAgentChat` in `service-handler.mjs`).
 */
internal const val AGENT_GATEWAY_PATH: String = "/api/agent/chat"

/** Names of the MCP servers the engine operator configured (Dua-Backend `GET /api/agent/connectors`). */
internal const val AGENT_CONNECTORS_PATH: String = "/api/agent/connectors"

/** Fetches the configured MCP server names for the composer's MCP sheet. Names only, no URLs. */
suspend fun fetchAgentConnectors(client: JsonHttpClient = HttpClientProvider.client): List<String> =
    withContext(Dispatchers.IO) {
        parseConnectorNames(
            client.requestOrThrow("GET", ApiConfig.url(AGENT_CONNECTORS_PATH), label = "Connectors request"),
        )
    }

/** `{ "connectors": [{ "name": … }] }` to the names, skipping blanks; bad JSON is an empty list. */
internal fun parseConnectorNames(raw: String): List<String> =
    try {
        val rows = JSONObject(raw).optJSONArray("connectors") ?: JSONArray()
        (0 until rows.length()).mapNotNull {
            rows
                .optJSONObject(it)
                ?.optString("name")
                ?.trim()
                ?.takeIf(String::isNotEmpty)
        }
    } catch (_: org.json.JSONException) {
        emptyList()
    }

/** Real OAuth 2.0 app connectors (Dua-Backend `GET /api/connectors`). */
internal const val APP_CONNECTORS_PATH: String = "/api/connectors"

/** One app connector row returned by `GET /api/connectors` (never includes tokens). */
data class AppConnectorItem(
    val id: String,
    val name: String,
    val summary: String,
    val provider: String,
    val status: String,
    val configured: Boolean,
    val connected: Boolean,
    val enabled: Boolean,
    val accountLabel: String = "",
)

/** Fetches the 9 app connectors and their live connection status from `dua-api`. */
suspend fun fetchAppConnectors(client: JsonHttpClient = HttpClientProvider.client): List<AppConnectorItem> =
    withContext(Dispatchers.IO) {
        parseAppConnectors(
            client.requestOrThrow("GET", ApiConfig.url(APP_CONNECTORS_PATH), label = "App connectors request"),
        )
    }

/** Starts OAuth 2.0 for an app (`POST /api/connectors/:appId/connect`) and returns the browser `auth_url`. */
suspend fun startAppConnectorOAuth(
    appId: String,
    client: JsonHttpClient = HttpClientProvider.client,
): String =
    withContext(Dispatchers.IO) {
        val raw =
            client.requestOrThrow(
                method = "POST",
                url = ApiConfig.url("$APP_CONNECTORS_PATH/$appId/connect"),
                body = JSONObject().put("return_url", "duagenai://connectors").toString(),
                label = "Connect app request",
            )
        JSONObject(raw).optString("auth_url").trim()
    }

/** Disconnects an app (`POST /api/connectors/:appId/disconnect`). */
suspend fun disconnectAppConnector(
    appId: String,
    client: JsonHttpClient = HttpClientProvider.client,
): Boolean =
    withContext(Dispatchers.IO) {
        val raw =
            client.requestOrThrow(
                method = "POST",
                url = ApiConfig.url("$APP_CONNECTORS_PATH/$appId/disconnect"),
                body = "{}",
                label = "Disconnect app request",
            )
        JSONObject(raw).optBoolean("ok", false)
    }

/** Parses `{ "connectors": [...] }` from `GET /api/connectors`; bad JSON yields an empty list. */
internal fun parseAppConnectors(raw: String): List<AppConnectorItem> =
    try {
        val rows = JSONObject(raw).optJSONArray("connectors") ?: JSONArray()
        (0 until rows.length()).mapNotNull { index ->
            val obj = rows.optJSONObject(index) ?: return@mapNotNull null
            val id = obj.optString("id").trim().takeIf(String::isNotEmpty) ?: return@mapNotNull null
            AppConnectorItem(
                id = id,
                name = obj.optString("name").trim().ifEmpty { id },
                summary = obj.optString("summary").trim(),
                provider = obj.optString("provider").trim(),
                status = obj.optString("status").trim(),
                configured = obj.optBoolean("configured", false),
                connected = obj.optBoolean("connected", false),
                enabled = obj.optBoolean("enabled", false),
                accountLabel = obj.optString("account_label").trim(),
            )
        }
    } catch (_: org.json.JSONException) {
        emptyList()
    }

/** The engine's `contextActions` values (Dua-Backend `CONTEXT_ACTIONS`): the Memory and Recall chips. */
const val CONTEXT_ACTION_REMEMBER: String = "remember"
const val CONTEXT_ACTION_RECALL: String = "recall"
internal val CONTEXT_ACTIONS: Set<String> = setOf(CONTEXT_ACTION_REMEMBER, CONTEXT_ACTION_RECALL)

/** Engine `replyLanguage` values (Dua-Backend `REPLY_LANGUAGES` in `app.py`): a fixed list, never free text. */
internal val REPLY_LANGUAGES: List<String> =
    listOf(
        "English",
        "Hindi",
        "Hinglish",
        "Urdu",
        "Bengali",
        "Arabic",
        "Spanish",
        "French",
        "German",
        "Portuguese",
        "Russian",
        "Turkish",
        "Indonesian",
        "Chinese",
        "Japanese",
        "Korean",
    )

/** Engine `thinkingLevel` values (Dua-Backend `THINKING_LEVELS`). */
internal val THINKING_LEVELS: Set<String> = setOf("low", "medium", "high")

/** Engine route for approving or rejecting one pending Agent write action (`POST /api/agent/action`). */
internal const val AGENT_ACTION_PATH: String = "/api/agent/action"

private val VALID_ACTION_STATUSES = setOf("done", "failed", "rejected")
internal const val MAX_APPROVAL_DETAIL_LINES = 12
internal const val DEFAULT_APPROVAL_EXPIRES_S = 900

private val CONVERSATION_UUID =
    Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")

/*
 * The `conversation_id` for a `/api/chat` request (Node API or Python engine),
 * or null to omit it.
 *
 * [conversationId] (the caller's active thread UUID) wins; otherwise the
 * [chatId] is used when it is itself a UUID. Null, blank and non-UUID values
 * (local route ids such as `chat_agent`, `dua-ai`, `dua-<uuid>`,
 * `group_<uuid>`, `made_agent_…`) give null, and the key is omitted.
 */

/** Route-id prefixes the app gives a thread it creates locally, each followed by a UUID. */
private val LOCAL_CONVERSATION_PREFIXES = listOf("dua-", GROUP_CHAT_PREFIX, AGENT_CHAT_PREFIX)

/**
 * The server conversation UUID that belongs to [chatId], or null when there is none.
 *
 * - a UUID [chatId] (a conversation from the server list) is its own id;
 * - a thread the app made (`dua-<uuid>` from Home, `group_<uuid>` from New
 *   Group, `agent_<uuid>` with one of the owner's agents) keeps the UUID after its prefix, so it is saved on the server under
 *   that UUID while the route id keeps its prefix for the UI;
 * - anything else (`chat_…`, `dua-ai`, `made_agent_…`) has none.
 *
 * Only for creating or loading the server row. A request sends this id as
 * `conversation_id` only once the row exists ([chatConversationId] never
 * strips a prefix), because the backend rejects an unknown conversation.
 */
fun serverConversationId(chatId: String): String? {
    val id = chatId.trim()
    if (CONVERSATION_UUID.matches(id)) return id
    for (prefix in LOCAL_CONVERSATION_PREFIXES) {
        if (id.startsWith(prefix)) {
            val rest = id.removePrefix(prefix)
            if (CONVERSATION_UUID.matches(rest)) return rest
        }
    }
    return null
}

/**
 * True for a new Dua thread the app made from Dua home
 * (`newDuaChatId()` in `nav/DuaNavKeys.kt`: `dua-` plus a full UUID). Such a
 * thread talks to Dua AI from its first message, before the conversation list
 * knows its agent. `dua-ai` (the agent id), `chat_…` and `dua-helper` are not.
 */
fun isNewDuaChatId(chatId: String): Boolean {
    val id = chatId.trim()
    return id.startsWith(NEW_DUA_CHAT_PREFIX) && CONVERSATION_UUID.matches(id.removePrefix(NEW_DUA_CHAT_PREFIX))
}

private const val NEW_DUA_CHAT_PREFIX = "dua-"

internal fun chatConversationId(
    conversationId: String?,
    chatId: String,
): String? =
    listOfNotNull(conversationId?.trim(), chatId.trim())
        .firstOrNull { CONVERSATION_UUID.matches(it) }

/** At most this many prior turns go to the engine with a Dua AI message. */
internal const val CHAT_HISTORY_MAX_TURNS = 20

/** Longest prior user turn the Node API accepts. */
internal const val CHAT_USER_TURN_MAX_CHARS = 8_000

/** The prior turns' combined text is capped here; the oldest are dropped first. */
internal const val CHAT_HISTORY_MAX_CHARS = 24_000

/**
 * The engine `messages` turns for [history] (oldest first), WITHOUT the new
 * user turn — the caller appends that last, so it is always the final item.
 *
 * - [SavedMessage.USER] -> `"user"`, [SavedMessage.AGENT] -> `"model"` (the
 *   only roles the engine accepts, `apps/ai-engine/app.py` `build_contents`).
 *   Any other `who` is skipped.
 * - Blank text is skipped.
 * - Keeps the newest [CHAT_HISTORY_MAX_TURNS] turns whose combined text fits
 *   [CHAT_HISTORY_MAX_CHARS]; older turns are dropped first.
 *
 * Two user turns in a row (a failed reply) are fine: the engine merges
 * same-role neighbours and drops a leading model turn itself.
 */
internal fun chatHistoryTurns(history: List<SavedMessage>): JSONArray {
    val usable =
        history.mapNotNull { message ->
            val role =
                when (message.who) {
                    SavedMessage.USER -> "user"
                    SavedMessage.AGENT -> "model"
                    else -> return@mapNotNull null
                }
            // The Node API refuses a user turn over 8000 characters.
            if (message.text.isBlank()) {
                null
            } else {
                role to
                    (if (role == "user") message.text.take(CHAT_USER_TURN_MAX_CHARS) else message.text)
            }
        }
    val kept = ArrayDeque<Pair<String, String>>()
    var chars = 0
    for (turn in usable.asReversed()) {
        if (kept.size >= CHAT_HISTORY_MAX_TURNS) break
        if (chars + turn.second.length > CHAT_HISTORY_MAX_CHARS) break
        chars += turn.second.length
        kept.addFirst(turn)
    }
    val array = JSONArray()
    kept.forEach { (role, text) -> array.put(JSONObject().put("role", role).put("text", text)) }
    return array
}

/**
 * The turns the user saw before [text], for the next Dua AI request.
 *
 * [transcript] is the thread as it is in the store when the reply starts.
 * - A normal send ([alreadyRecorded] = false) reads the store BEFORE the new
 *   user bubble is appended, so nothing needs dropping.
 * - A Retry ([alreadyRecorded] = true) finds the failed user bubble already at
 *   the end; it is dropped here so the engine never gets that turn twice.
 * - Agent messages whose text is [skipAgentText] (the offline canned reply)
 *   were never a real answer, so they are left out.
 */
internal fun chatHistoryBefore(
    transcript: List<SavedMessage>,
    text: String,
    alreadyRecorded: Boolean,
    skipAgentText: String? = null,
): List<SavedMessage> {
    val last = transcript.lastOrNull()
    val prior =
        if (alreadyRecorded && last != null && last.who == SavedMessage.USER && last.text == text) {
            transcript.dropLast(1)
        } else {
            transcript
        }
    return if (skipAgentText == null) {
        prior
    } else {
        prior.filterNot { it.who == SavedMessage.AGENT && it.text == skipAgentText }
    }
}

/**
 * Skill ids in a deterministic sorted order so the request body stays comparable.
 */
private fun skillIds(enabled: Set<String>): JSONArray = JSONArray().apply { enabled.sorted().forEach { put(it) } }
