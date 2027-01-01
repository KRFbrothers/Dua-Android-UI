package ai.duagenai.design.core.data

import ai.duagenai.design.core.model.AnsweredBy
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.network.optNonBlankString
import ai.duagenai.design.core.network.optTrimmedString
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject

private val TEAM_STEP_STATUSES = setOf("done", "failed", "skipped")

/**
 * Reads one chat reply, SSE or plain JSON, line by line.
 *
 * SSE lines of the form `data: {"type":"text","delta":"..."}` are concatenated.
 * `delta` is the field the servers actually send (see the backend's
 * `apps/api/src/core/sse.mjs` wire-format comment and the engine's
 * `app.py` `sse({"type": "text", "delta": ...})`). `text` is still accepted as a
 * fallback so an older server that used that key keeps working.
 *
 * Errors: an `event: error` block, a `{"type":"error",...}` payload, or a
 * payload with no `type` but an `error` field all become [error]
 * (see [streamErrorOf]). After the first error the rest of the stream is
 * ignored.
 *
 * A body with no `data:` line is the server answering with plain JSON instead
 * of SSE (`{"text":"..."}` or `{"error":"..."}`); [finish] parses that same
 * body. Nothing here ever sends a request.
 * Team `team_plan` and `team_step` events become keyed progress events for the
 * live Thought card; malformed items are ignored.
 */
internal class ChatStreamParser(
    private val onText: (agentId: String?, agentName: String?, delta: String) -> Unit = { _, _, _ -> },
    private val onAgentDone: (agentId: String?, agentName: String?) -> Unit = { _, _ -> },
    private val onProgress: (ChatProgressEvent) -> Unit = {},
    private val onApproval: (PendingAgentApproval) -> Unit = {},
    private val onSuggestion: (AgentSuggestion) -> Unit = {},
    private val onMemoryFact: (String) -> Unit = {},
    private val onThinking: (agentId: String?, agentName: String?, delta: String) -> Unit = { _, _, _ -> },
    private val onSpaceSaved: (SpaceSavedEvent) -> Unit = {},
    private val onReplySuggestions: (List<String>) -> Unit = {},
    private val onChannelRuleSaved: (rule: String) -> Unit = {},
    private val onAgentSelected: (agentId: String, agentName: String) -> Unit = { _, _ -> },
    private val onAnsweredBy: (agentId: String?, answeredBy: AnsweredBy) -> Unit = { _, _ -> },
    private val onA2uiSurface: (A2uiSurfaceModel) -> Unit = {},
) {
    /** The server's error, once one arrived. */
    var error: ApiError? = null
        private set

    private val text = StringBuilder()
    private val plainBody = StringBuilder()
    private var sawData = false
    private var sawDone = false
    private var sawApproval = false
    private var sawA2uiSurface = false
    private var event: String? = null
    private val teamPlanLabels = mutableMapOf<String, String>()

    fun accept(rawLine: String) {
        if (error != null) return
        val line = rawLine.trim()
        when {
            line.isEmpty() -> {
                // A blank line ends an SSE event block.
                event = null
                if (!sawData) plainBody.append('\n')
            }

            line.startsWith(":") -> {
                Unit // heartbeat / comment
            }

            line.startsWith("event:") -> {
                event = line.removePrefix("event:").trim()
            }

            line.startsWith("data:") -> {
                sawData = true
                onData(line.removePrefix("data:").trim())
            }

            !sawData && plainBody.length < PLAIN_BODY_MAX_CHARS -> {
                plainBody.append(line).append('\n')
            }
        }
    }

    private fun onData(payload: String) {
        if (payload.isEmpty()) return
        if (payload == "[DONE]") {
            sawDone = true
            return
        }
        val obj = runCatching { JSONObject(payload) }.getOrNull()?.let(::fromSseV1)
        if (obj == null) {
            // `event: error` with a plain-text body: still an error.
            if (event == "error") error = streamErrorOf(JSONObject().put("message", payload))
            return
        }
        val declared = obj.optString("type")
        val type =
            when {
                declared == "error" || event == "error" -> "error"
                declared.isEmpty() && obj.has("error") && !obj.isNull("error") -> "error"
                declared.isEmpty() -> event.orEmpty()
                else -> declared
            }
        val agentId = obj.optNonBlankString("agentId")
        val agentName = obj.optNonBlankString("agentName")
        when (type) {
            "text" -> {
                val delta = obj.optString("delta").ifEmpty { obj.optString("text") }
                if (delta.isNotEmpty()) {
                    text.append(delta)
                    onText(agentId, agentName, delta)
                }
            }

            // A thought summary: shown in the Thought card, never added to the answer.
            "thinking" -> {
                val delta = obj.optString("delta").ifEmpty { obj.optString("text") }
                if (delta.isNotEmpty()) onThinking(agentId, agentName, delta)
            }

            "progress" -> {
                val label = obj.optString("label").trim()
                if (label.isNotEmpty()) {
                    val step = obj.optString("step").trim()
                    val state = obj.optString("state").trim().ifEmpty { "active" }
                    onProgress(ChatProgressEvent(step = step, label = label, state = state))
                }
            }

            "team_plan" -> {
                parseTeamPlan(obj)
            }

            "team_step" -> {
                parseTeamStep(obj)
            }

            "a2ui_surface" -> {
                parseA2uiSurface(obj)?.let {
                    sawA2uiSurface = true
                    onA2uiSurface(it)
                }
            }

            "approval" -> {
                parseApprovalEvent(obj)?.let { approval ->
                    sawApproval = true
                    onApproval(approval)
                }
            }

            "agent_suggestion" -> {
                if (agentId != null && agentName != null) {
                    onSuggestion(
                        AgentSuggestion(agentId, agentName, obj.optString("reason").trim().take(SUGGESTION_REASON_MAX)),
                    )
                }
            }

            "agent_selected" -> {
                if (agentId != null && agentName != null) onAgentSelected(agentId, agentName)
            }

            "memory" -> {
                obj
                    .optString("fact")
                    .trim()
                    .take(MEMORY_FACT_MAX)
                    .takeIf { it.isNotEmpty() }
                    ?.let(onMemoryFact)
            }

            "space_artifact_saved", "space_memory_saved" -> {
                parseSpaceSaved(type, obj)?.let(onSpaceSaved)
            }

            "channel_rule_saved" -> {
                if (obj.optString("id").isNotBlank()) {
                    obj.optTrimmedString("rule")?.take(CHANNEL_RULE_SHOWN_MAX)?.let(onChannelRuleSaved)
                }
            }

            "reply_suggestions" -> {
                parseReplySuggestions(obj).takeIf { it.isNotEmpty() }?.let(onReplySuggestions)
            }

            "answered_by" -> {
                parseAnsweredBy(obj)?.let { onAnsweredBy(agentId, it) }
            }

            "agent_done" -> {
                onAgentDone(agentId, agentName)
            }

            "done" -> {
                sawDone = true
                onAgentDone(agentId, agentName)
            }

            "error" -> {
                error = streamErrorOf(obj)
            }
        }
    }

    /**
     * A Unified SSE v1 event (`{"v":1,"type":"delta","payload":{...}}`, Dua-Backend `formatV1Event` in
     * `apps/api/src/core/sse.mjs`) as the flat event [onData] reads; any other event is returned as it is.
     * The server answers in v1 when the request names a runtime.
     */
    private fun fromSseV1(obj: JSONObject): JSONObject {
        val payload = obj.optJSONObject("payload")?.takeIf { obj.optInt("v") == 1 } ?: return obj
        return when (val type = obj.optString("type")) {
            "delta" -> {
                JSONObject()
                    .put("type", if (payload.optBoolean("isThought")) "thinking" else "text")
                    .put("delta", payload.optString("text"))
            }

            "status" -> {
                JSONObject()
                    .put("type", "progress")
                    .put("step", payload.optString("phase"))
                    .put("label", payload.optString("label"))
                    .put("state", payload.optString("state"))
            }

            "approval_required" -> {
                JSONObject()
                    .put("type", "approval")
                    .put("id", payload.optString("approvalId"))
                    .put("tool", payload.optString("action"))
                    .put("title", payload.optString("summary").ifBlank { payload.optString("action") })
            }

            "error" -> {
                payload.put("type", type)
            }

            else -> {
                JSONObject().put("type", type)
            }
        }
    }

    /**
     * An A2UI v0.9 pilot surface: surfaceId, title, optional subtitle, and items from the strict
     * catalog (toggle, checklist_item, action_button). Null when the surface itself is unusable.
     * Unknown item types and malformed items are dropped; lists and strings are capped.
     */
    private fun parseA2uiSurface(obj: JSONObject): A2uiSurfaceModel? {
        val surfaceId = obj.a2uiString("surfaceId", A2UI_ID_MAX) ?: return null
        val title = obj.a2uiString("title", A2UI_TITLE_MAX) ?: return null
        val subtitle = obj.a2uiString("subtitle", A2UI_TEXT_MAX)
        val raw = obj.optJSONArray("items") ?: JSONArray()
        val items = mutableListOf<A2uiSurfaceItem>()
        val seen = mutableSetOf<String>()
        for (index in 0 until minOf(raw.length(), A2UI_ITEMS_SCAN_MAX)) {
            if (items.size == A2UI_ITEMS_MAX) break
            val item = raw.optJSONObject(index) ?: continue
            val id = item.a2uiString("id", A2UI_ID_MAX) ?: continue
            val label = item.a2uiString("label", A2UI_TEXT_MAX) ?: continue
            val checked = (item.opt("checked") as? Boolean) ?: false
            val parsed: A2uiSurfaceItem =
                when (item.opt("type") as? String) {
                    "toggle" -> {
                        A2uiSurfaceItem.Toggle(id, label, item.a2uiString("subtitle", A2UI_TEXT_MAX), checked)
                    }

                    "checklist_item" -> {
                        A2uiSurfaceItem.ChecklistItem(id, label, checked)
                    }

                    "action_button" -> {
                        val actionName = item.a2uiString("actionName", A2UI_ID_MAX) ?: continue
                        A2uiSurfaceItem.ActionButton(id, label, actionName, item.a2uiPayload())
                    }

                    else -> {
                        continue
                    }
                }
            if (seen.add(id)) items += parsed
        }
        return A2uiSurfaceModel(surfaceId = surfaceId, title = title, subtitle = subtitle, items = items)
    }

    private fun JSONObject.a2uiString(
        key: String,
        max: Int,
    ): String? = (opt(key) as? String)?.trim()?.take(max)?.ifEmpty { null }

    /** The action payload as an opaque JSON string, dropped when missing or longer than [A2UI_PAYLOAD_MAX]. */
    private fun JSONObject.a2uiPayload(): String? {
        val value = opt("payload") ?: return null
        if (value == JSONObject.NULL) return null
        val text = if (value is String) value else value.toString()
        return text.takeIf { it.length <= A2UI_PAYLOAD_MAX }
    }

    private fun parseTeamPlan(obj: JSONObject) {
        if (obj.teamString("route") !in setOf("single", "team")) return
        val plan = obj.optJSONArray("plan") ?: return
        for (index in 0 until plan.length()) {
            val item = plan.optJSONObject(index) ?: continue
            val agentId = item.teamString("agentId") ?: continue
            val agentName = item.teamString("agentName") ?: continue
            val task = item.teamString("task") ?: continue
            val label = "$agentName: ${task.take(120)}"
            teamPlanLabels[agentId] = label
            onProgress(ChatProgressEvent(step = "team:$agentId", label = label, state = "active"))
        }
    }

    private fun parseTeamStep(obj: JSONObject) {
        val agentId = obj.teamString("agentId") ?: return
        if (obj.teamString("agentName") == null) return
        val state = obj.teamString("status")?.takeIf { it in TEAM_STEP_STATUSES } ?: return
        val label = teamPlanLabels[agentId] ?: return
        onProgress(ChatProgressEvent(step = "team:$agentId", label = label, state = state))
    }

    private fun JSONObject.teamString(key: String): String? = if (opt(key) is String) optTrimmedString(key) else null

    // A Space save event with a usable id, else null (nothing to confirm).

    /** At most three distinct, trimmed, single-line quick replies of at most 40 characters. */
    private fun parseReplySuggestions(obj: JSONObject): List<String> {
        val raw = obj.optJSONArray("replies") ?: return emptyList()
        val replies = mutableListOf<String>()
        for (i in 0 until raw.length()) {
            val value = raw.opt(i) as? String ?: continue
            val text = value.split(Regex("\\s+")).filter { it.isNotEmpty() }.joinToString(" ")
            if (text.isEmpty() || text.length > REPLY_SUGGESTION_LENGTH_MAX) continue
            if (replies.any { it.equals(text, ignoreCase = true) }) continue
            replies += text
            if (replies.size == REPLY_SUGGESTIONS_MAX) break
        }
        return replies
    }

    /** Null for a kind this app does not know, or sub-agents without a name: no label is better than a wrong one. */
    private fun parseAnsweredBy(obj: JSONObject): AnsweredBy? =
        when (obj.optString("kind")) {
            "normal" -> {
                AnsweredBy.Normal
            }

            "agent" -> {
                AnsweredBy.Agent
            }

            "sub_agents" -> {
                val raw = obj.optJSONArray("agents") ?: JSONArray()
                (0 until raw.length())
                    .mapNotNull { (raw.opt(it) as? String)?.trim()?.take(ANSWERED_BY_NAME_MAX)?.ifEmpty { null } }
                    .takeIf { it.isNotEmpty() }
                    ?.let { AnsweredBy.SubAgents(it) }
            }

            else -> {
                null
            }
        }

    private fun parseSpaceSaved(
        type: String,
        obj: JSONObject,
    ): SpaceSavedEvent? {
        val id = obj.optTrimmedString("id") ?: return null
        return SpaceSavedEvent(
            target =
                if (type ==
                    "space_artifact_saved"
                ) {
                    SpaceSavedEvent.Target.Artifact
                } else {
                    SpaceSavedEvent.Target.Memory
                },
            id = id,
            title = obj.optTrimmedString("title_or_topic").orEmpty().take(SPACE_SAVED_TITLE_MAX),
            kind = obj.optTrimmedString("kind").orEmpty(),
        )
    }

    private fun parseApprovalEvent(obj: JSONObject): PendingAgentApproval? {
        val id = obj.optString("id").trim()
        val title = obj.optString("title").trim()
        if (id.isEmpty() || title.isEmpty()) return null
        val tool = obj.optString("tool").trim()
        val detailsArray = obj.optJSONArray("details")
        val details =
            buildList {
                if (detailsArray != null) {
                    for (index in 0 until minOf(detailsArray.length(), MAX_APPROVAL_DETAIL_LINES)) {
                        val item = detailsArray.optString(index).trim()
                        if (item.isNotEmpty()) add(item)
                    }
                }
            }
        val expiresIn = obj.optInt("expiresIn", DEFAULT_APPROVAL_EXPIRES_S).coerceAtLeast(0)
        val diff =
            if (obj.has("diff") && !obj.isNull("diff")) {
                obj.optString("diff").takeIf { it.isNotEmpty() }
            } else {
                null
            }
        val diffTruncated = obj.optBoolean("diffTruncated", false)
        return PendingAgentApproval(
            id = id,
            tool = tool,
            title = title,
            details = details,
            expiresInSeconds = expiresIn,
            diff = diff,
            diffTruncated = diffTruncated,
        )
    }

    /**
     * The whole reply, or a throw.
     *
     * - a server error event: that [ApiError] (partial text stays shown);
     * - no `data:` line: the same body parsed as plain JSON;
     * - SSE with no answer text (and no approval card): [ChatReplyException]
     *   `EMPTY_REPLY`, never an empty success.
     */
    fun finish(): String {
        error?.let { throw it }
        if (!sawData) {
            val reply = plainReply(plainBody.toString())
            onText(null, null, reply)
            onAgentDone(null, null)
            return reply
        }
        if (text.isEmpty() && !sawApproval && !sawA2uiSurface) {
            throw ChatReplyException(ChatReplyException.Reason.EMPTY_REPLY)
        }
        return text.toString()
    }

    /** A non-SSE body: `{"text":"..."}`, or `{"error":"..."}` from the server. */
    private fun plainReply(body: String): String {
        val trimmed = body.trim()
        if (trimmed.isEmpty()) throw ChatReplyException(ChatReplyException.Reason.EMPTY_REPLY)
        val obj =
            runCatching { JSONObject(trimmed) }.getOrNull()
                ?: throw ApiError.forMalformedResponse("Chat request")
        if (obj.optString("type") == "error" || (obj.has("error") && !obj.isNull("error"))) {
            throw streamErrorOf(obj)
        }
        val reply = obj.optString("text")
        if (reply.isBlank()) throw ChatReplyException(ChatReplyException.Reason.EMPTY_REPLY)
        return reply
    }

    private companion object {
        /** A plain JSON reply larger than this is not a chat reply. */
        const val PLAIN_BODY_MAX_CHARS = 1_000_000

        /** Most quick replies kept, and the longest one; the engine caps them at 3 and 40 too. */
        const val REPLY_SUGGESTIONS_MAX = 3
        const val REPLY_SUGGESTION_LENGTH_MAX = 40

        /** Longest suggestion reason kept; the engine caps it at 160 too. */
        const val SUGGESTION_REASON_MAX = 160

        /** Longest proposed memory fact kept; the engine's `remember` caps it at 200 too. */
        const val MEMORY_FACT_MAX = 200

        /** Longest sub-agent name kept for the reply's label. */
        const val ANSWERED_BY_NAME_MAX = 100

        /** Longest Space save title kept for the chat chip. */
        const val SPACE_SAVED_TITLE_MAX = 200

        /** The longest saved channel rule the "Rule saved" line shows. */
        const val CHANNEL_RULE_SHOWN_MAX = 120
    }
}

/**
 * Reads an agent reply from a whole response body (see [ChatStreamParser]).
 * A body with no `data:` line is treated as a plain `{"text":"..."}` JSON
 * response, which is what the engine returns when streaming did not happen.
 */
internal fun parseAgentReply(body: String): String {
    val parser = ChatStreamParser()
    body.lineSequence().forEach(parser::accept)
    return parser.finish()
}

/**
 * Turns a server `event: error` into an [ApiError] the chat screen can show.
 *
 * Both servers send `{"type":"error","message":"...","status":502}` (Node:
 * `apps/api/src/core/sse.mjs`, `providers.mjs`; engine: `chat/routes.py`).
 * `error` is accepted as a fallback key, as a string or as an object with its
 * own `message`. The message goes through [safeChatErrorMessage]; an unsafe or
 * missing one falls back to the curated sentence for the status. The `code`
 * goes along, so a `token_limit` error is not retryable.
 */
internal fun streamErrorOf(event: JSONObject): ApiError {
    val nested = event.optJSONObject("error")?.optString("message")
    val candidates =
        listOfNotNull(
            event.optString("message"),
            nested,
            if (nested == null) event.optString("error") else null,
        )
    val code = event.optNonBlankString("code")
    val message = candidates.firstNotNullOfOrNull { safeChatErrorMessage(ApiError.oneLineLimitMessage(it, code)) }
    val status = event.optInt("status", 0).takeIf { it in 400..599 }
    return if (status != null) {
        ApiError.forStatus(status, "Chat request", message, code)
    } else {
        ApiError.forMalformedResponse("Chat request", message)
    }
}

/** A server error message shown in the chat is cut to this many characters. */
internal const val CHAT_ERROR_MESSAGE_MAX_CHARS = 160

private val STACK_TRACE_HINTS =
    listOf(
        Regex("Traceback \\(most recent call last\\)"),
        Regex("\\bat [\\w$.<>]+\\("), // JVM / JS frame: `at foo.Bar(`
        Regex("File \"[^\"]*\", line \\d+"), // Python frame
        Regex("\\.(kt|java|py|js|mjs|ts):\\d+"),
        Regex("\\b\\w*(Exception|Error)\\s*:"), // `ValueError: ...`, `java.io.IOException: ...`
        Regex("node_modules|site-packages"),
    )

private val SECRET_HINTS =
    listOf(
        Regex("(?i)\\bbearer\\s+\\S+"),
        Regex("(?i)\\b(api[_-]?key|access[_-]?token|refresh[_-]?token|token|secret|password|authorization)\\s*[=:]"),
        Regex("eyJ[\\w-]{8,}\\.[\\w-]{8,}"), // JWT
        Regex("\\b(sk|pk|rk|ghp|gho|ghs|ghu|github_pat|xox[abprs])[-_][A-Za-z0-9_-]{8,}"),
        Regex("\\bAIza[0-9A-Za-z_-]{20,}"),
        Regex("[A-Za-z0-9+/_=-]{32,}"), // any long opaque key-like run
    )

/**
 * A server error message that is safe to put in a chat bubble, or null.
 *
 * Rejected (so the caller uses its curated sentence instead): blank, the
 * literal `null`, multi-line text, anything that looks like a stack trace,
 * and anything that looks like a token or key. A long message is cut to
 * [CHAT_ERROR_MESSAGE_MAX_CHARS] with an ellipsis.
 */
internal fun safeChatErrorMessage(raw: String?): String? {
    val text = raw?.trim() ?: return null
    if (text.isEmpty() || text == "null") return null
    if (text.any { it == '\n' || it == '\r' || it == '\t' }) return null
    if (STACK_TRACE_HINTS.any { it.containsMatchIn(text) }) return null
    if (SECRET_HINTS.any { it.containsMatchIn(text) }) return null
    return if (text.length > CHAT_ERROR_MESSAGE_MAX_CHARS) {
        text.take(CHAT_ERROR_MESSAGE_MAX_CHARS - 1).trimEnd() + "\u2026"
    } else {
        text
    }
}

/**
 * This error with a message that passed [safeChatErrorMessage]. An HTTP error
 * body that fails the check is replaced by the curated sentence for the same
 * status, so the chat never renders a raw trace or a token.
 */
internal fun ApiError.scrubbedForChat(): ApiError {
    if (safeChatErrorMessage(userMessage) == userMessage) return this
    val curated =
        status?.let { ApiError.forStatus(it, "Chat request", serverCode = code).userMessage }
            ?: if (timedOut) {
                ApiError.forReadTimeout("Chat request").userMessage
            } else {
                ApiError.forNetworkFailure("Chat request").userMessage
            }
    return copy(userMessage = curated)
}

/**
 * Reads `{"text":"..."}`. A body that is not that object is a malformed reply.
 *
 * Same rules as `ChatStreamParser.plainReply`: a 200 that carries
 * `{"error":"..."}` is the server's error, not an empty answer, and a reply
 * with no text is [ChatReplyException.Reason.EMPTY_REPLY]. Returning "" used
 * to put an empty agent bubble in the thread with no error and no Retry.
 */
internal fun plainChatText(body: String): String {
    val trimmed = body.trim()
    if (trimmed.isEmpty()) throw ApiError.forMalformedResponse("Chat request")
    val obj =
        try {
            JSONObject(trimmed)
        } catch (e: org.json.JSONException) {
            throw ApiError.forMalformedResponse("Chat request")
        }
    if (obj.optString("type") == "error" || (obj.has("error") && !obj.isNull("error"))) {
        throw streamErrorOf(obj)
    }
    val reply = obj.optString("text")
    if (reply.isBlank()) throw ChatReplyException(ChatReplyException.Reason.EMPTY_REPLY)
    return reply
}

/** Most items one A2UI surface shows. */
internal const val A2UI_ITEMS_MAX = 12
private const val A2UI_ITEMS_SCAN_MAX = 48
private const val A2UI_ID_MAX = 64
private const val A2UI_TITLE_MAX = 120
private const val A2UI_TEXT_MAX = 200
private const val A2UI_PAYLOAD_MAX = 2_000

/** Most chats whose A2UI surfaces are kept in memory. */
private const val A2UI_CHATS_MAX = 20

/** Most surfaces kept per chat. */
private const val A2UI_SURFACES_PER_CHAT_MAX = 3

/** One item of an [A2uiSurfaceModel], from the strict pilot catalog. */
internal sealed interface A2uiSurfaceItem {
    val id: String
    val label: String

    data class Toggle(
        override val id: String,
        override val label: String,
        val subtitle: String?,
        val checked: Boolean,
    ) : A2uiSurfaceItem

    data class ChecklistItem(
        override val id: String,
        override val label: String,
        val checked: Boolean,
    ) : A2uiSurfaceItem

    data class ActionButton(
        override val id: String,
        override val label: String,
        val actionName: String,
        val payload: String?,
    ) : A2uiSurfaceItem
}

/** A bounded A2UI action card for one chat. */
internal data class A2uiSurfaceModel(
    val surfaceId: String,
    val title: String,
    val subtitle: String?,
    val items: List<A2uiSurfaceItem>,
)

/**
 * The A2UI surfaces each chat received, in memory only. [RemoteChatDataSource] stores a reply's
 * surfaces under its chat id, and the chat's trailing cards show that chat's surfaces.
 */
internal object A2uiSurfaceStore {
    private val surfaces = kotlinx.coroutines.flow.MutableStateFlow<Map<String, List<A2uiSurfaceModel>>>(emptyMap())

    val all: kotlinx.coroutines.flow.StateFlow<Map<String, List<A2uiSurfaceModel>>> = surfaces

    fun put(
        chatId: String,
        surface: A2uiSurfaceModel,
    ) {
        surfaces.update { current ->
            val kept = current[chatId].orEmpty().filterNot { it.surfaceId == surface.surfaceId }
            val updated = LinkedHashMap(current)
            // The most recently updated chat moves to the end; the first entries are the oldest.
            updated.remove(chatId)
            updated[chatId] = (kept + surface).takeLast(A2UI_SURFACES_PER_CHAT_MAX)
            while (updated.size > A2UI_CHATS_MAX) {
                updated.remove(updated.keys.first())
            }
            updated
        }
    }

    /** Drops one chat's surfaces, when its thread is cleared or deleted. */
    fun remove(chatId: String) {
        surfaces.update { current -> if (chatId in current) current - chatId else current }
    }

    fun clear() {
        surfaces.value = emptyMap()
    }
}
