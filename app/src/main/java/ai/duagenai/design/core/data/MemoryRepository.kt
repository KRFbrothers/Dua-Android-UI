package ai.duagenai.design.core.data

import ai.duagenai.design.core.model.MemoryItem
import ai.duagenai.design.core.model.MemoryListQuery
import ai.duagenai.design.core.model.MemoryReorganizeResult
import ai.duagenai.design.core.model.MemoryVersion
import ai.duagenai.design.core.network.ApiConfig
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.network.CursorPage
import ai.duagenai.design.core.network.HttpClientProvider
import ai.duagenai.design.core.network.JsonHttpClient
import ai.duagenai.design.core.network.encodePathSegment
import ai.duagenai.design.core.network.optNonBlankString
import ai.duagenai.design.core.network.optStringList
import ai.duagenai.design.core.network.parseCursorPage
import ai.duagenai.design.core.network.unwrapList
import ai.duagenai.design.core.network.withQuery
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/* ============================================================================
 *  Memory — the data source
 *
 *  The Memory screen used to take a plain `List<MemoryItem>` parameter. It now
 *  reads from this repository instead, so the screen holds no data of its own
 *  and pull-to-refresh has a `load()` to re-run.
 *
 *  WHY A REPOSITORY AND NOT A VIEW-MODEL
 *  -------------------------------------
 *  Exactly the same reasoning as [ArtifactsRepository]: the kit has no
 *  view-model layer and no DI framework, so this is a plain class the nav host
 *  creates once and passes down, exposing its state as a [StateFlow]
 *  (kotlinx.coroutines, already a dependency). No new library.
 *
 *  THE DATA SOURCE SEAM
 *  --------------------
 *  The repository talks to a [MemoryDataSource], and there are two
 *  implementations — [InMemoryMemoryDataSource] (the demo set, the default) and
 *  [RemoteMemoryDataSource] (a real HTTP source reading its endpoint from
 *  [MemoryConfig]). Swapping the demo for a backend is a one-line change at the
 *  construction site; the screen only ever sees [MemoryUiState].
 *
 *  PULL-TO-REFRESH
 *  ---------------
 *  [refresh] re-runs [load] WITHOUT going through [MemoryUiState.Loading], so
 *  the list stays on screen under the indicator — the same contract
 *  [ArtifactsRepository.refresh] has. [isRefreshing] carries the in-flight
 *  signal, and [loadCount] is the observable proof the gesture reached here.
 * ==========================================================================*/

/**
 * How many memories one page asks for: the backend maximum (50), because the
 * Memory tab groups by topic and builds its overview from the loaded rows.
 */
const val MEMORIES_PAGE_SIZE: Int = 50

/**
 * Parses `GET /api/memories/topics` (`{ "topics": [ { "topic": "Dua App", "count": 2 } ] }`) into
 * (topic, count) pairs in the server's order (most first, then by name). `""` (memories with no
 * topic) and non-positive counts are left out, because they are not a chip. Throws when the body
 * is not that shape.
 */
fun parseMemoryTopics(body: String): List<Pair<String, Int>> {
    val array =
        runCatching { JSONObject(body.trim()).getJSONArray("topics") }.getOrNull()
            ?: throw ApiError.forMalformedResponse("Memory topics")
    val out = ArrayList<Pair<String, Int>>(array.length())
    for (i in 0 until array.length()) {
        val o = array.optJSONObject(i) ?: continue
        val topic = if (o.isNull("topic")) "" else o.optString("topic", "")
        val count = o.optInt("count", 0)
        if (topic.isNotBlank() && count > 0) out += topic to count
    }
    return out
}

/**
 * The memory page limits, the same numbers the backend enforces
 * (`MEMORY_BODY_MAX`, `MEMORY_TAGS_MAX`, `MEMORY_TOPIC_MAX` in `artifacts-memories.mjs`).
 */
object MemoryPageRules {
    const val BODY_MAX: Int = 20_000
    const val TAGS_MAX: Int = 10
    const val TAG_MAX: Int = 30
    const val TOPIC_MAX: Int = 40

    /** One tag: starts with a letter or digit; then letters, combining marks, digits, space, `_`, `.`, `-`. */
    internal val TAG = Regex("^[\\p{L}\\p{N}][\\p{L}\\p{M}\\p{N} _.-]{0,29}$")
}

/**
 * Tags typed as one comma-separated line, cleaned the way the server cleans them: each one
 * trimmed with inner spaces collapsed, blanks skipped, case-insensitive duplicates dropped (the
 * first spelling wins). Returns null when a tag breaks the rule or there are more than
 * [MemoryPageRules.TAGS_MAX], so the editor can keep Save off.
 */
fun parseMemoryTags(input: String): List<String>? {
    val out = ArrayList<String>()
    val seen = HashSet<String>()
    for (raw in input.split(',')) {
        val tag = raw.trim().replace(Regex("\\s+"), " ")
        if (tag.isEmpty()) continue
        if (!MemoryPageRules.TAG.matches(tag)) return null
        if (seen.add(tag.lowercase())) out += tag
    }
    return if (out.size > MemoryPageRules.TAGS_MAX) null else out
}

/** A topic as the server stores it: trimmed, inner spaces collapsed, at most [MemoryPageRules.TOPIC_MAX]. */
fun cleanMemoryTopic(input: String): String =
    input
        .trim()
        .replace(Regex("\\s+"), " ")
        .take(MemoryPageRules.TOPIC_MAX)
        .trim()

/** The two pages the reorganize pass writes (backend `memory-reorganize.mjs`), built from global memories only. */
const val PROFILE_MEMORY_ID: String = "mem_profile"
const val NEXT_ACTIONS_MEMORY_ID: String = "mem_next_actions"

/** True for the Profile and Next actions pages, which the Memory tab shows in its overview, not the list. */
val MemoryItem.isGeneratedPage: Boolean
    get() = id == PROFILE_MEMORY_ID || id == NEXT_ACTIONS_MEMORY_ID

/** Parses the reorganize answer; throws a malformed-response error when it is not a JSON object. */
fun parseMemoryReorganize(body: String): MemoryReorganizeResult {
    val o =
        runCatching { JSONObject(body.trim()) }.getOrNull()
            ?: throw ApiError.forMalformedResponse("Memory reorganize")
    return MemoryReorganizeResult(
        merged = o.optInt("merged", 0),
        deleted = o.optInt("deleted", 0),
        topicsRenamed = o.optInt("topicsRenamed", 0),
        topicsAssigned = o.optInt("topicsAssigned", 0),
        aiSkipped = o.optBoolean("aiSkipped", false),
    )
}

/** Parses `{ "versions": [...] }`, newest first as the server sends it; throws when it is not that shape. */
fun parseMemoryVersions(body: String): List<MemoryVersion> {
    val array =
        runCatching { JSONObject(body.trim()).getJSONArray("versions") }.getOrNull()
            ?: throw ApiError.forMalformedResponse("Memory history")
    val out = ArrayList<MemoryVersion>(array.length())
    for (i in 0 until array.length()) {
        val o = array.optJSONObject(i) ?: continue
        val id = o.optLong("id", 0L).takeIf { it > 0 } ?: continue
        val page = withMemoryPageFields(MemoryItem(id.toString(), "", "", "", ""), o)
        out +=
            MemoryVersion(
                id = id,
                title = o.optString("title", ""),
                summary = o.optString("summary", ""),
                body = page.body,
                tags = page.tags,
                topic = page.topic,
                editedAtMs = o.optLong("editedAtMs", 0L),
            )
    }
    return out
}

/** Reads the memory-page and provenance fields of a server memory object onto [base]. */
internal fun withMemoryPageFields(
    base: MemoryItem,
    o: JSONObject,
): MemoryItem {
    val tags = o.optJSONArray("tags")?.optStringList() ?: base.tags
    val rawText = o.optNonBlankString("text")
    val rawSourceType =
        when {
            o.has("source_type") && !o.isNull("source_type") -> o.optString("source_type", "")
            o.has("sourceType") && !o.isNull("sourceType") -> o.optString("sourceType", "")
            else -> null
        }?.takeIf { it == "chat" || it == "task" } ?: base.sourceType
    val rawSourceLabel =
        when {
            o.has("source_label") && !o.isNull("source_label") -> o.optString("source_label", "")
            o.has("sourceLabel") && !o.isNull("sourceLabel") -> o.optString("sourceLabel", "")
            else -> base.sourceLabel
        }.let { if (it == "null") "" else it }
    val rawCreatedAt =
        when {
            o.has("created_at") && !o.isNull("created_at") -> o.optNonBlankString("created_at")
            o.has("createdAt") && !o.isNull("createdAt") -> o.optNonBlankString("createdAt")
            else -> base.createdAt
        }
    return base.copy(
        title = if (base.title.isBlank() || base.title == "Untitled memory") rawText ?: base.title else base.title,
        text = rawText ?: base.text,
        sourceType = rawSourceType,
        sourceLabel = rawSourceLabel,
        createdAt = rawCreatedAt,
        forgotten =
            if (o.has("forgotten") &&
                !o.isNull("forgotten")
            ) {
                o.optBoolean("forgotten", false)
            } else {
                base.forgotten
            },
        body = if (o.has("body") && !o.isNull("body")) o.optString("body", "") else base.body,
        tags = tags,
        topic = if (o.has("topic") && !o.isNull("topic")) o.optString("topic", "") else base.topic,
        createdAtMs = o.optLong("createdAtMs", base.createdAtMs),
        updatedAtMs = o.optLong("updatedAtMs", base.updatedAtMs),
        importance =
            if (o.has("importance") &&
                !o.isNull("importance")
            ) {
                o.optInt("importance", base.importance)
            } else {
                base.importance
            },
        readAt =
            if (o.has("readAt")) {
                o.optNonBlankString("readAt")
            } else {
                base.readAt
            },
        isNew = if (o.has("is_new") && !o.isNull("is_new")) o.optBoolean("is_new", false) else base.isNew,
    )
}

/**
 * What the Memory screen can be showing.
 *
 * A sealed interface rather than a bag of booleans, so "loading AND loaded" is
 * not representable — the screen renders exactly one of these.
 */
sealed interface MemoryUiState {
    /** The first load is in flight. */
    object Loading : MemoryUiState

    /** The load finished. [memories] may be empty — that is the empty state. */
    data class Loaded(
        val memories: List<MemoryItem>,
    ) : MemoryUiState

    /** The load failed. [message] is shown with a Retry action. */
    data class Error(
        val message: String,
        /**
         * Whether trying again could plausibly succeed.
         *
         * A 401/403 is false: the request goes out anonymous again and fails
         * identically, so offering "Retry" for it was a dead button. The screen
         * shows "Sign in" instead.
         */
        val retryable: Boolean = true,
        /**
         * True when the server answered 403 because Space is the Dua AI owner's
         * only (a non-owner account, `ai_access` false). Signing in again cannot
         * help, so the screen shows the owner-only empty state, not "Sign in".
         */
        val ownerOnly: Boolean = false,
    ) : MemoryUiState
}

/**
 * The one place the memory backend's address is defined.
 *
 * A screen must never hardcode a URL, and neither should the repository: the
 * endpoint lives here so a developer pointing the app at a real service changes
 * exactly one constant. The value is a clearly-named placeholder — there is no
 * live service behind it yet — which is why the default data source is the
 * in-memory one.
 */
object MemoryConfig {
    /**
     * The API host.
     *
     * NOT defined here any more: the host is a property of the backend, not of
     * this feature, so it lives in [ApiConfig] and both Memory and Artifacts read
     * it. Pointing the app at a real service is one edit there, not one per
     * feature.
     */
    val BASE_URL: String get() = ApiConfig.BASE_URL

    /**
     * The path the memory list is served from, relative to [BASE_URL].
     *
     * `/api/memories` — the live service mounts its routes under `/api`.
     */
    const val MEMORY_PATH: String = "/api/memories"

    /** The full list endpoint. */
    val memoriesUrl: String get() = ApiConfig.url(MEMORY_PATH)
}

/**
 * The seam between the repository and wherever the memories actually live.
 *
 * Every method is `suspend` and may throw: the repository turns a thrown
 * exception into [MemoryUiState.Error], so a data source only has to report
 * failure, not model it.
 */
interface MemoryDataSource : RemoteDataSource<MemoryItem> {
    /** Fetches the full list. Throws on network / parse failure. */
    override suspend fun fetch(): List<MemoryItem>

    suspend fun fetch(scope: String? = null): List<MemoryItem> = fetch()

    /**
     * Inserts [item] and returns what the SERVER stored.
     *
     * Returning the stored item (not Unit) is the fix for a real data-loss bug:
     * the POST response was discarded, so the server-assigned `id` and
     * `timestamp` were thrown away and the screen kept showing the client's
     * guess. A later DELETE then used an id the server had never issued.
     */
    override suspend fun add(item: MemoryItem): MemoryItem

    /** Removes the memory with [id]. Throws on failure. */
    override suspend fun delete(id: String)

    /**
     * Marks [id] forgotten (`POST /api/memories/:id/forget`) so prompts skip it and
     * auto-extraction never re-saves it. Falls back to [delete] when unimplemented.
     */
    suspend fun forget(id: String) = delete(id)

    suspend fun updateScope(
        id: String,
        scope: String,
        sourceConversationId: String? = null,
    ): MemoryItem =
        MemoryItem(id, "Memory", "", "", "Preference", scope = scope, sourceConversationId = sourceConversationId)

    /**
     * Saves the memory page: only the non-null fields are sent, and the stored memory comes back.
     * A source with no page support says so rather than pretending to save.
     */
    suspend fun updatePage(
        id: String,
        body: String? = null,
        tags: List<String>? = null,
        topic: String? = null,
    ): MemoryItem =
        throw ApiError(status = 503, retryable = false, userMessage = "Memory pages are not available here.")

    /**
     * One reorganize pass on the server: duplicates merged, topics regrouped, and the Profile and
     * Next actions pages rewritten. A source without a server says so rather than pretending.
     */
    suspend fun reorganize(): MemoryReorganizeResult =
        throw ApiError(status = 503, retryable = false, userMessage = "Memory reorganize is not available here.")

    /** Earlier versions of the page [id], newest first. A source without history says so. */
    suspend fun versions(id: String): List<MemoryVersion> =
        throw ApiError(status = 503, retryable = false, userMessage = "Memory history is not available here.")

    /** Puts version [versionId] of page [id] back and returns the stored memory. */
    suspend fun restoreVersion(
        id: String,
        versionId: Long,
    ): MemoryItem =
        throw ApiError(status = 503, retryable = false, userMessage = "Memory history is not available here.")

    /** True when [getMemories] searches and filters on the server, so a query change reloads page 1. */
    val supportsServerQuery: Boolean get() = false

    /**
     * One page of `GET /api/memories?limit=&cursor=&q=&unread=`, with the
     * server's `unread_count`. The default is the whole [fetch] as one last page.
     */
    suspend fun getMemories(
        q: String? = null,
        unread: Boolean? = null,
        cursor: String? = null,
        limit: Int = MEMORIES_PAGE_SIZE,
        topic: String? = null,
    ): CursorPage<MemoryItem> = CursorPage(fetch())

    /**
     * `GET /api/memories/topics`: every topic of the caller's memories with its count, most
     * first. Null when the source has no such list (the in-memory source), so the Memory tab
     * counts the loaded rows instead.
     */
    suspend fun getMemoryTopics(): List<Pair<String, Int>>? = null

    /** `POST /api/memories/:id/read`: the stored row, or null when the source keeps no read state. */
    suspend fun markMemoryRead(id: String): MemoryItem? = null

    /** `POST /api/memories/read-all`: how many memories were marked read. */
    suspend fun markAllMemoriesRead(): Int = 0

    /** `POST /api/memories/enhance-prompt`: improves [prompt] using global memories. */
    suspend fun enhancePrompt(
        prompt: String,
        memoryIds: List<String> = emptyList(),
    ): String = prompt.trim()
}

/**
 * The in-memory data source — the demo set, and the default.
 *
 * @param seed the initial list. Defaults to EMPTY: a production build must never
 *   ship fake rows. [sampleMemories] is a preview/test fixture and is passed
 *   explicitly by the `@Preview` functions and the tests that need data.
 * @param failOnLoad when true, [fetch] throws — the hook the error-state test
 *   uses.
 * @param loadDelayMs how long [fetch] takes. Non-zero so the Loading state is
 *   observable; a test can pass 0 to skip the wait.
 */
class InMemoryMemoryDataSource(
    seed: List<MemoryItem> = emptyList(),
    private val failOnLoad: Boolean = false,
    private val loadDelayMs: Long = 350L,
) : MemoryDataSource {
    private val items: MutableList<MemoryItem> = seed.toMutableList()
    private val history: MutableMap<String, MutableList<MemoryVersion>> = mutableMapOf()
    private var nextVersionId = 1L

    /** Keeps [old] as the newest version, the way the backend trigger does. */
    private fun keep(old: MemoryItem) {
        val list = history.getOrPut(old.id) { mutableListOf() }
        list
            .add(
                0,
                MemoryVersion(nextVersionId++, old.title, old.summary, old.body, old.tags, old.topic, old.updatedAtMs),
            )
        while (list.size > 30) list.removeAt(list.lastIndex)
    }

    override suspend fun fetch(): List<MemoryItem> {
        if (loadDelayMs > 0) delay(loadDelayMs)
        if (failOnLoad) throw IllegalStateException("Could not load memories.")
        return items.toList()
    }

    override suspend fun add(item: MemoryItem): MemoryItem {
        items.add(0, item)
        return item
    }

    override suspend fun delete(id: String) {
        items.removeAll { it.id == id }
    }

    override suspend fun updatePage(
        id: String,
        body: String?,
        tags: List<String>?,
        topic: String?,
    ): MemoryItem {
        val at = items.indexOfFirst { it.id == id }
        if (at < 0) throw ApiError(status = 404, retryable = false, userMessage = "Memory not found.")
        val current = items[at]
        val updated =
            current.copy(
                body = body ?: current.body,
                tags = tags ?: current.tags,
                topic = topic ?: current.topic,
                updatedAtMs = System.currentTimeMillis(),
            )
        if (updated.body != current.body || updated.tags != current.tags ||
            updated.topic != current.topic
        ) {
            keep(current)
        }
        items[at] = updated
        return updated
    }

    override suspend fun versions(id: String): List<MemoryVersion> = history[id].orEmpty().toList()

    override suspend fun restoreVersion(
        id: String,
        versionId: Long,
    ): MemoryItem {
        val at = items.indexOfFirst { it.id == id }
        val version = history[id]?.firstOrNull { it.id == versionId }
        if (at < 0 ||
            version == null
        ) {
            throw ApiError(status = 404, retryable = false, userMessage = "Version not found.")
        }
        val current = items[at]
        keep(current)
        val restored =
            current.copy(
                title = version.title,
                summary = version.summary,
                body = version.body,
                tags = version.tags,
                topic = version.topic,
                updatedAtMs = System.currentTimeMillis(),
            )
        items[at] = restored
        return restored
    }

    override suspend fun markMemoryRead(id: String): MemoryItem? {
        val at = items.indexOfFirst { it.id == id }
        if (at < 0) return null
        val read = items[at].copy(isNew = false)
        items[at] = read
        return read
    }

    override suspend fun markAllMemoriesRead(): Int {
        var updated = 0
        for (i in items.indices) {
            if (items[i].isNew == true) {
                items[i] = items[i].copy(isNew = false)
                updated++
            }
        }
        return updated
    }
}

/**
 * The real HTTP data source.
 *
 * The HTTP mechanics live in the shared [JsonHttpClient] — this class keeps only
 * what is genuinely its own: the endpoint ([MemoryConfig], never a literal here)
 * and the JSON shape. `org.json` is already on the platform, so wiring a backend
 * adds no library.
 */
class RemoteMemoryDataSource(
    private val baseUrl: String = MemoryConfig.memoriesUrl,
    /**
     * The shared HTTP client. Public read-only so a test can prove both remote
     * sources default to the ONE [HttpClientProvider] instance; still injectable
     * so a test can pass a fake-transport client.
     */
    val client: JsonHttpClient = HttpClientProvider.client,
) : MemoryDataSource {
    override suspend fun fetch(): List<MemoryItem> = fetch(null)

    override suspend fun fetch(scope: String?): List<MemoryItem> =
        withContext(Dispatchers.IO) {
            val url =
                if (!scope.isNullOrBlank()) {
                    "$baseUrl?scope=${encodePathSegment(scope)}"
                } else {
                    baseUrl
                }
            parseMemories(client.requestOrThrow("GET", url, label = "Memory request"))
        }

    override suspend fun updateScope(
        id: String,
        scope: String,
        sourceConversationId: String?,
    ): MemoryItem =
        withContext(Dispatchers.IO) {
            val payload =
                JSONObject()
                    .apply {
                        put("scope", scope)
                        if (sourceConversationId != null) {
                            put("sourceConversationId", sourceConversationId)
                        } else {
                            put("sourceConversationId", JSONObject.NULL)
                        }
                    }.toString()
            val response =
                client
                    .requestOrThrow("PUT", "$baseUrl/${encodePathSegment(id)}", payload, label = "Memory scope update")
            parseMemoryOrFallback(
                response,
                MemoryItem(
                    id,
                    "Memory",
                    "",
                    "",
                    "Preference",
                    scope = scope,
                    sourceConversationId = sourceConversationId,
                ),
            )
        }

    override suspend fun add(item: MemoryItem): MemoryItem =
        withContext(Dispatchers.IO) {
            val payload =
                JSONObject()
                    .apply {
                        put("id", item.id)
                        put("title", item.title)
                        put("summary", item.summary)
                        put("timestamp", item.timestamp)
                        put("category", item.category)
                        put("url", item.url ?: JSONObject.NULL)
                        put("scope", item.scope)
                        if (item.sourceConversationId != null) {
                            put("sourceConversationId", item.sourceConversationId)
                        }
                        // Memory page fields only when set, so an older backend still accepts the request.
                        if (item.body.isNotEmpty()) put("body", item.body)
                        if (item.tags.isNotEmpty()) put("tags", JSONArray(item.tags))
                        if (item.topic.isNotEmpty()) put("topic", item.topic)
                    }.toString()
            val response = client.requestOrThrow("POST", baseUrl, payload, label = "Memory request")
            parseMemoryOrFallback(response, item)
        }

    override suspend fun updatePage(
        id: String,
        body: String?,
        tags: List<String>?,
        topic: String?,
    ): MemoryItem =
        withContext(Dispatchers.IO) {
            val payload =
                JSONObject()
                    .apply {
                        if (body != null) put("body", body)
                        if (tags != null) put("tags", JSONArray(tags))
                        if (topic != null) put("topic", topic)
                    }.toString()
            val response =
                client.requestOrThrow("PUT", "$baseUrl/${encodePathSegment(id)}", payload, label = "Memory page update")
            val root = runCatching { JSONObject(response.trim()) }.getOrNull()
            val o =
                root?.optJSONObject("memory")
                    ?: throw ApiError(
                        status = 502,
                        retryable = true,
                        userMessage = "Could not read the answer to the page save. Try again.",
                    )
            parseMemoryOrFallback(o.toString(), MemoryItem(id, "Memory", "", "", "Note"))
        }

    override val supportsServerQuery: Boolean get() = true

    override suspend fun getMemories(
        q: String?,
        unread: Boolean?,
        cursor: String?,
        limit: Int,
        topic: String?,
    ): CursorPage<MemoryItem> =
        withContext(Dispatchers.IO) {
            val url =
                withQuery(
                    baseUrl,
                    listOf(
                        "limit" to limit.coerceIn(1, 50).toString(),
                        "cursor" to cursor,
                        "q" to q?.trim()?.takeIf { it.length >= 2 },
                        "unread" to unread?.toString(),
                        // A chip is a server topic, already trimmed; an empty one is "every topic".
                        "topic" to topic?.takeIf { it.isNotBlank() },
                    ),
                )
            parseCursorPage(
                client.requestOrThrow("GET", url, label = "Memory request"),
                key = "memories",
                label = "Memory request",
            ) { parseMemoryObject(it) }
        }

    override suspend fun getMemoryTopics(): List<Pair<String, Int>> =
        withContext(Dispatchers.IO) {
            parseMemoryTopics(client.requestOrThrow("GET", "$baseUrl/topics", label = "Memory topics"))
        }

    override suspend fun markMemoryRead(id: String): MemoryItem? =
        withContext(Dispatchers.IO) {
            val response =
                client.requestOrThrow("POST", "$baseUrl/${encodePathSegment(id)}/read", "{}", label = "Memory request")
            val o =
                runCatching { JSONObject(response.trim()) }.getOrNull()?.optJSONObject("memory")
                    ?: return@withContext null
            parseMemoryObject(o)
        }

    override suspend fun markAllMemoriesRead(): Int =
        withContext(Dispatchers.IO) {
            val response = client.requestOrThrow("POST", "$baseUrl/read-all", "{}", label = "Memory request")
            runCatching { JSONObject(response.trim()).optInt("updated", 0) }.getOrDefault(0)
        }

    /** One memory object of a list or a single-row answer, or null without a usable id. */
    private fun parseMemoryObject(o: JSONObject): MemoryItem? {
        val id = o.optString("id", "").takeIf { it.isNotBlank() } ?: return null
        return withMemoryPageFields(
            MemoryItem(
                id = id,
                title = o.optString("title", "").ifBlank { "Untitled memory" },
                summary = o.optString("summary", ""),
                timestamp = o.optString("timestamp", ""),
                category = o.optString("category", "").ifBlank { "Note" },
                url = o.optNonBlankString("url"),
                scope = o.optString("scope", "global"),
                sourceConversationId = o.optNonBlankString("sourceConversationId"),
            ),
            o,
        )
    }

    override suspend fun reorganize(): MemoryReorganizeResult =
        withContext(Dispatchers.IO) {
            parseMemoryReorganize(
                client.requestOrThrow("POST", "$baseUrl/reorganize", "{}", label = "Memory reorganize"),
            )
        }

    override suspend fun versions(id: String): List<MemoryVersion> =
        withContext(Dispatchers.IO) {
            parseMemoryVersions(
                client.requestOrThrow("GET", "$baseUrl/${encodePathSegment(id)}/versions", label = "Memory history"),
            )
        }

    override suspend fun restoreVersion(
        id: String,
        versionId: Long,
    ): MemoryItem =
        withContext(Dispatchers.IO) {
            val payload = JSONObject().put("versionId", versionId).toString()
            val response =
                client
                    .requestOrThrow(
                        "POST",
                        "$baseUrl/${encodePathSegment(id)}/restore",
                        payload,
                        label = "Memory restore",
                    )
            val root = runCatching { JSONObject(response.trim()) }.getOrNull()
            val o =
                root?.optJSONObject("memory")
                    ?: throw ApiError(
                        status = 502,
                        retryable = true,
                        userMessage = "Could not read the answer to the restore. Try again.",
                    )
            parseMemoryOrFallback(o.toString(), MemoryItem(id, "Memory", "", "", "Note"))
        }

    override suspend fun enhancePrompt(
        prompt: String,
        memoryIds: List<String>,
    ): String =
        withContext(Dispatchers.IO) {
            val payload =
                JSONObject()
                    .apply {
                        put("prompt", prompt.trim())
                        if (memoryIds.isNotEmpty()) put("memoryIds", org.json.JSONArray(memoryIds.take(10)))
                    }.toString()
            val response =
                client.requestOrThrow("POST", "$baseUrl/enhance-prompt", payload, label = "Memory prompt enhance")
            val root = runCatching { JSONObject(response.trim()) }.getOrNull()
            root?.optString("enhancedPrompt", "")?.trim()?.takeIf { it.isNotEmpty() }
                ?: throw ApiError.forMalformedResponse("Memory prompt enhance")
        }

    override suspend fun forget(id: String) =
        withContext(Dispatchers.IO) {
            try {
                client.requestOrThrow(
                    "POST",
                    "$baseUrl/${encodePathSegment(id)}/forget",
                    "{}",
                    label = "Memory forget",
                )
                Unit
            } catch (e: ApiError) {
                // Backward compatibility: older backend versions have no /forget route and answer 404/405/501.
                if (e.status == 404 || e.status == 405 || e.status == 501) {
                    delete(id)
                } else {
                    throw e
                }
            }
        }

    override suspend fun delete(id: String) =
        withContext(Dispatchers.IO) {
            client.requestOrThrow(
                "DELETE",
                "$baseUrl/${encodePathSegment(id)}",
                label = "Memory request",
            )
            Unit
        }

    /** Parses the list payload. Throws on malformed JSON. */
    private fun parseMemories(body: String): List<MemoryItem> {
        val array = unwrapList(body, key = "memories", label = "Memory request")
        val out = ArrayList<MemoryItem>(array.length())
        for (i in 0 until array.length()) {
            val o = array.optJSONObject(i) ?: continue
            val id = o.optString("id", "").takeIf { it.isNotBlank() } ?: continue
            out +=
                MemoryItem(
                    id = id,
                    title = o.optString("title", "").ifBlank { "Untitled memory" },
                    summary = o.optString("summary", ""),
                    timestamp = o.optString("timestamp", ""),
                    category = o.optString("category", "").ifBlank { "Note" },
                    url = o.optString("url", "").takeIf { it.isNotBlank() },
                    scope = o.optString("scope", "global"),
                    sourceConversationId = o.optNonBlankString("sourceConversationId"),
                ).let { withMemoryPageFields(it, o) }
        }
        return out
    }

    /**
     * Parses the POST response into the stored item, falling back to [sent].
     */
    private fun parseMemoryOrFallback(
        body: String,
        sent: MemoryItem,
    ): MemoryItem {
        val text = body.trim()
        if (!text.startsWith("{")) return sent
        val root = runCatching { JSONObject(text) }.getOrNull() ?: return sent
        val o = root.optJSONObject("memory") ?: root
        val id = o.optString("id", "").takeIf { it.isNotBlank() } ?: return sent
        return MemoryItem(
            id = id,
            title = o.optString("title", "").ifBlank { sent.title },
            summary = o.optString("summary", "").ifBlank { sent.summary },
            timestamp = o.optString("timestamp", "").ifBlank { sent.timestamp },
            category = o.optString("category", "").ifBlank { sent.category },
            url = o.optString("url", "").takeIf { it.isNotBlank() } ?: sent.url,
            scope = o.optString("scope", sent.scope),
            sourceConversationId = o.optNonBlankString("sourceConversationId") ?: sent.sourceConversationId,
        ).let { withMemoryPageFields(it.copy(body = sent.body, tags = sent.tags, topic = sent.topic), o) }
    }
}

/**
 * The Memory data source facade the screen talks to.
 *
 * It owns the [MemoryUiState] and the pull-to-refresh flag, and forwards every
 * load to a [MemoryDataSource]. The screen never sees the data source, so
 * swapping [InMemoryMemoryDataSource] for [RemoteMemoryDataSource] changes
 * nothing above this class.
 *
 * @param dataSource where the memories actually come from. Defaults to the
 *   in-memory source, which starts EMPTY — a production build must never ship
 *   fake rows.
 * @param seed / @param failOnLoad / @param loadDelayMs configure the in-memory
 *   source when [dataSource] is left at its default.
 */
class MemoryRepository(
    dataSource: MemoryDataSource? = null,
    seed: List<MemoryItem> = emptyList(),
    failOnLoad: Boolean = false,
    loadDelayMs: Long = 350L,
) : BaseRemoteRepository<MemoryItem, MemoryUiState>(
        source =
            dataSource ?: InMemoryMemoryDataSource(
                seed = seed,
                failOnLoad = failOnLoad,
                loadDelayMs = loadDelayMs,
            ),
    ) {
    /** The state shown while the first load is in flight. */
    override fun loadingState(): MemoryUiState = MemoryUiState.Loading

    /** The state wrapping the fetched list (may be empty — the empty state). */
    override fun loadedState(items: List<MemoryItem>): MemoryUiState = MemoryUiState.Loaded(items)

    /** The state wrapping a failure message, shown with a Retry action. */
    override fun errorState(
        message: String,
        retryable: Boolean,
    ): MemoryUiState = MemoryUiState.Error(message, retryable)

    /** A 403 is the owner-only answer (Space Phase 1): the screen shows that, not "Sign in". */
    override fun errorStateFor(e: Exception): MemoryUiState =
        MemoryUiState.Error(loadFailureMessage(e), isRetryable(e), ownerOnly = e.isOwnerOnlyDenial)

    /** The loaded list inside [state], or null while loading / in error. */
    override fun itemsOf(state: MemoryUiState): List<MemoryItem>? = (state as? MemoryUiState.Loaded)?.memories

    /** A copy of [item] carrying [id] — the undo path's new identity. */
    override fun withId(
        item: MemoryItem,
        id: String,
    ): MemoryItem = item.copy(id = id)

    /** The message used when an exception carries none of its own. */
    override val errorFallback: String = "Could not load memories."

    /** Shown when a new memory could not be saved. */
    override val addFailureFallback: String = "Could not save the memory."

    /** Shown when a memory could not be deleted. */
    override val deleteFailureFallback: String = "Could not delete the memory."

    /**
     * Forgets the memory with [id] via [MemoryDataSource.forget] (`POST /api/memories/:id/forget`,
     * falling back to `DELETE` on older servers), then removes it from the loaded list.
     */
    suspend fun forget(id: String): WriteResult {
        val current = mutableState.value
        val items = itemsOf(current) ?: return WriteResult.Failure(errorFallback)
        val target = items.firstOrNull { it.id == id }
        return try {
            (source as MemoryDataSource).forget(id)
            mutableState.value = loadedState(items.filterNot { it.id == id })
            if (target?.isNew == true) {
                _unreadCount.value = (_unreadCount.value - 1).coerceAtLeast(0)
            }
            WriteResult.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            WriteResult.Failure(writeFailureMessage(e, deleting = true))
        }
    }

    // ---- Space Phase 1: cursor pages, server search / unread filter, read state.

    /** The server-side list query. Set through [setListQuery]. */
    @Volatile
    var listQuery: MemoryListQuery = MemoryListQuery()
        private set

    /** Sets the list query; true when the source filters on the server, so page 1 must reload. */
    fun setListQuery(query: MemoryListQuery): Boolean {
        if (query == listQuery) return false
        listQuery = query
        val serverFilters = (source as MemoryDataSource).supportsServerQuery
        if (serverFilters) invalidateFirstPageQuery()
        return serverFilters
    }

    private val _unreadCount = MutableStateFlow(0)

    /** Unread memories: the server's `unread_count`, else the loaded rows with `is_new`. */
    val unreadCount: StateFlow<Int> = _unreadCount.asStateFlow()

    override suspend fun fetchPage(cursor: String?): CursorPage<MemoryItem> =
        (source as MemoryDataSource).getMemories(
            q = listQuery.q.trim().takeIf { it.length >= 2 },
            unread = listQuery.unread,
            cursor = cursor,
            limit = MEMORIES_PAGE_SIZE,
            topic = listQuery.topic,
        )

    private val _topics = MutableStateFlow<List<Pair<String, Int>>?>(null)

    /**
     * The server's topic chips (`GET /api/memories/topics`): every topic with its count, most
     * first. Null until [loadTopics] succeeded once, or when the source has no topic list; the
     * Memory tab then counts the loaded rows.
     */
    val topics: StateFlow<List<Pair<String, Int>>?> = _topics.asStateFlow()

    /**
     * Reloads [topics]. Best effort: a failure keeps the last list (the chips are a filter, not
     * the content), so it never turns the Memory list into an error.
     */
    suspend fun loadTopics() {
        try {
            (source as MemoryDataSource).getMemoryTopics()?.let { _topics.value = it }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Keep the chips that are already on screen.
        }
    }

    override fun onPageLoaded(
        page: CursorPage<MemoryItem>,
        first: Boolean,
    ) {
        val server = page.unreadCount
        _unreadCount.value =
            when {
                server != null -> server
                first -> page.items.count { it.isNew == true }
                else -> _unreadCount.value + page.items.count { it.isNew == true }
            }
    }

    /** Shown when marking memories read failed and the error carries no message of its own. */
    val markReadFailureFallback: String = "Could not mark memories as read."

    /**
     * Opening a memory: `isNew` clears and the unread count drops at once, then
     * `POST /api/memories/:id/read` stores it. A failure rolls both back (the row
     * is NEW again and the count goes back up), so the screen never shows a read
     * state the server does not have; the caller shows the returned message.
     */
    suspend fun markRead(id: String): WriteResult {
        val current = itemsOf(mutableState.value) ?: return WriteResult.Success
        val target = current.firstOrNull { it.id == id } ?: return WriteResult.Success
        if (target.isNew != true) return WriteResult.Success
        mutableState.value = loadedState(current.map { if (it.id == id) it.copy(isNew = false) else it })
        _unreadCount.value = (_unreadCount.value - 1).coerceAtLeast(0)
        return try {
            val stored = (source as MemoryDataSource).markMemoryRead(id)
            val readAt = stored?.readAt
            if (readAt != null) {
                itemsOf(mutableState.value)?.let { list ->
                    mutableState.value =
                        loadedState(list.map { if (it.id == id) it.copy(readAt = readAt, isNew = false) else it })
                }
            }
            WriteResult.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            itemsOf(mutableState.value)?.let { list ->
                mutableState.value =
                    loadedState(list.map { if (it.id == id && it.isNew == false) it.copy(isNew = true) else it })
            }
            _unreadCount.value = _unreadCount.value + 1
            WriteResult.Failure((e as? ApiError)?.userMessage?.takeIf { it.isNotBlank() } ?: markReadFailureFallback)
        }
    }

    /**
     * "Mark all memories read": every loaded row clears and the count goes to 0 at
     * once, then `POST /api/memories/read-all`. A failure rolls both back.
     */
    suspend fun markAllRead(): WriteResult {
        val current = itemsOf(mutableState.value) ?: return WriteResult.Failure(errorFallback)
        val unreadIds = current.filter { it.isNew == true }.mapTo(HashSet()) { it.id }
        val countBefore = _unreadCount.value
        if (unreadIds.isEmpty() && countBefore == 0) return WriteResult.Success
        mutableState.value = loadedState(current.map { if (it.id in unreadIds) it.copy(isNew = false) else it })
        _unreadCount.value = 0
        return try {
            (source as MemoryDataSource).markAllMemoriesRead()
            WriteResult.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            itemsOf(mutableState.value)?.let { list ->
                mutableState.value = loadedState(list.map { if (it.id in unreadIds) it.copy(isNew = true) else it })
            }
            _unreadCount.value = countBefore
            WriteResult.Failure((e as? ApiError)?.userMessage?.takeIf { it.isNotBlank() } ?: markReadFailureFallback)
        }
    }

    /** Shown when a memory page could not be saved and the error carries no message of its own. */
    val pageSaveFailureFallback: String = "Could not save the memory page."

    /**
     * Saves the memory page ([body], [tags], [topic]; null leaves a field unchanged) and replaces
     * the row in the loaded list with what the server stored. Checks the same limits as the server
     * first, so a bad edit fails here with a clear message instead of a 400.
     */
    suspend fun updatePage(
        id: String,
        body: String? = null,
        tags: List<String>? = null,
        topic: String? = null,
    ): WriteResult {
        if (body != null && body.length > MemoryPageRules.BODY_MAX) {
            return WriteResult.Failure("A page can have at most ${MemoryPageRules.BODY_MAX} characters.")
        }
        if (tags != null && (tags.size > MemoryPageRules.TAGS_MAX || tags.any { !MemoryPageRules.TAG.matches(it) })) {
            return WriteResult
                .Failure(
                    "Check the tags: at most ${MemoryPageRules.TAGS_MAX}, up to ${MemoryPageRules.TAG_MAX} characters each.",
                )
        }
        if (topic != null && topic.trim().length > MemoryPageRules.TOPIC_MAX) {
            return WriteResult.Failure("Keep the topic within ${MemoryPageRules.TOPIC_MAX} characters.")
        }
        return try {
            val updated = (source as MemoryDataSource).updatePage(id, body, tags, topic?.let(::cleanMemoryTopic))
            val current = (state.value as? MemoryUiState.Loaded)?.memories
            if (current !=
                null
            ) {
                mutableState.value = MemoryUiState.Loaded(current.map { if (it.id == id) updated else it })
            }
            WriteResult.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: ApiError) {
            WriteResult.Failure(e.userMessage.ifBlank { pageSaveFailureFallback })
        } catch (e: Exception) {
            WriteResult.Failure(pageSaveFailureFallback)
        }
    }

    /** Shown when a reorganize pass failed and the error carries no message of its own. */
    val reorganizeFailureFallback: String = "Could not reorganize memory."

    /**
     * Runs one reorganize pass, then reloads the list so merged, regrouped and generated pages
     * show. Returns what the pass did, or a [WriteResult.Failure] with the reason.
     */
    suspend fun reorganize(): Pair<MemoryReorganizeResult?, WriteResult> =
        try {
            val result = (source as MemoryDataSource).reorganize()
            refresh()
            result to WriteResult.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: ApiError) {
            null to WriteResult.Failure(e.userMessage.ifBlank { reorganizeFailureFallback })
        } catch (e: Exception) {
            null to WriteResult.Failure(reorganizeFailureFallback)
        }

    /** Shown when the page history could not be loaded or a version could not be restored. */
    val historyFailureFallback: String = "Could not load memory history."
    val restoreFailureFallback: String = "Could not restore the earlier version."

    /** Earlier versions of page [id], newest first, or a [WriteResult.Failure] with the reason. */
    suspend fun versions(id: String): Pair<List<MemoryVersion>?, WriteResult> =
        try {
            (source as MemoryDataSource).versions(id) to WriteResult.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: ApiError) {
            null to WriteResult.Failure(e.userMessage.ifBlank { historyFailureFallback })
        } catch (e: Exception) {
            null to WriteResult.Failure(historyFailureFallback)
        }

    /** Puts version [versionId] back on page [id] and replaces the row in the loaded list. */
    suspend fun restoreVersion(
        id: String,
        versionId: Long,
    ): WriteResult =
        try {
            val restored = (source as MemoryDataSource).restoreVersion(id, versionId)
            val current = (state.value as? MemoryUiState.Loaded)?.memories
            if (current !=
                null
            ) {
                mutableState.value = MemoryUiState.Loaded(current.map { if (it.id == id) restored else it })
            }
            WriteResult.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: ApiError) {
            WriteResult.Failure(e.userMessage.ifBlank { restoreFailureFallback })
        } catch (e: Exception) {
            WriteResult.Failure(restoreFailureFallback)
        }

    /** Enhances [prompt] using the owner's saved global memories (`POST /api/memories/enhance-prompt`). */
    suspend fun enhancePrompt(
        prompt: String,
        memoryIds: List<String> = emptyList(),
    ): String = (source as MemoryDataSource).enhancePrompt(prompt, memoryIds)

    suspend fun toggleScope(
        id: String,
        currentScope: String,
    ): WriteResult {
        val newScope = if (currentScope.startsWith("group")) "global" else "group"
        return try {
            val updated =
                (source as? RemoteMemoryDataSource)?.updateScope(id, newScope)
                    ?: (source as? MemoryDataSource)?.updateScope(id, newScope)
            if (updated != null) {
                val current = (state.value as? MemoryUiState.Loaded)?.memories.orEmpty()
                val next = current.map { if (it.id == id) updated else it }
                mutableState.value = MemoryUiState.Loaded(next)
            }
            WriteResult.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            WriteResult.Failure(e.message ?: "Failed to update memory scope.")
        }
    }
}
