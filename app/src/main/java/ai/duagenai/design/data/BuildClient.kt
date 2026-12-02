package ai.duagenai.design.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/* ============================================================================
 *  Build Studio: repo chat, change proposals, and the confirmed pull request
 *
 *  CONTRACT OF RECORD: `API_CONTRACT.md` in KRFbrothers/Dua-Backend, "Chat,
 *  search, GitHub read" (`POST /api/chat` with `mode: "build"`, `POST
 *  /api/build/pr`) and the `proposal` SSE event documented in `sse.mjs`.
 *
 *  The model never writes to GitHub. It may send one `proposal` event; only the
 *  owner's Create PR tap ([BuildApi.createPullRequest]) opens a draft pull
 *  request, and the server never merges. Build is owner-only: a friend gets 403.
 * ==========================================================================*/

/** One file in a proposal. [content] is absent for a delete; [baseSha] for a create. */
data class BuildFileChange(
    val path: String,
    val action: String,
    val content: String?,
    val baseSha: String?,
    val additions: Int,
    val deletions: Int,
)

/** The `proposal` SSE event. Nothing in it has been written anywhere yet. */
data class BuildProposal(
    val id: String,
    val repository: String,
    val baseBranch: String,
    val branch: String,
    val title: String,
    val summary: String,
    val files: List<BuildFileChange>,
)

/** `POST /api/build/pr` result. */
data class BuildPullRequest(val url: String, val number: Int, val existing: Boolean)

/** What one Build chat turn produced. */
data class BuildReply(val text: String, val proposal: BuildProposal?)

interface BuildApi {
    suspend fun ask(repository: String, request: String): BuildReply
    suspend fun createPullRequest(proposal: BuildProposal, title: String): BuildPullRequest

    companion object {
        const val MAX_REQUEST_CHARS = 4000
        private val REPOSITORY = Regex("^[A-Za-z0-9._-]+/[A-Za-z0-9._-]+$")

        /** `owner/name`, the only shape the server accepts. */
        fun isValidRepository(value: String): Boolean = REPOSITORY.matches(value.trim())
    }
}

private const val BUILD_LABEL = "Build"

/** Parses the `proposal` event payload; null when it is not a usable proposal. */
fun parseBuildProposal(obj: JSONObject): BuildProposal? {
    val id = obj.optString("id", "")
    val repository = obj.optString("repository", "")
    val branch = obj.optString("branch", "")
    val title = obj.optString("title", "")
    val filesJson = obj.optJSONArray("files") ?: return null
    if (id.isBlank() || repository.isBlank() || branch.isBlank() || title.isBlank() || filesJson.length() == 0) return null
    val files = buildList {
        for (i in 0 until filesJson.length()) {
            val f = filesJson.optJSONObject(i) ?: return null
            val path = f.optString("path", "")
            val action = f.optString("action", "")
            if (path.isBlank() || action !in setOf("create", "update", "delete")) return null
            add(
                BuildFileChange(
                    path = path,
                    action = action,
                    content = if (f.has("content") && !f.isNull("content")) f.optString("content") else null,
                    baseSha = f.optString("baseSha", "").ifBlank { null },
                    additions = f.optInt("additions", 0),
                    deletions = f.optInt("deletions", 0),
                ),
            )
        }
    }
    return BuildProposal(
        id = id,
        repository = repository,
        baseBranch = obj.optString("baseBranch", ""),
        branch = branch,
        title = title,
        summary = obj.optString("summary", ""),
        files = files,
    )
}

/**
 * Reads the chat SSE lines of one Build reply: joins `text` deltas, keeps the
 * last `proposal`, and turns an `error` event into an [ApiError].
 */
class BuildStreamReader {
    private val text = StringBuilder()
    private var proposal: BuildProposal? = null

    fun feed(line: String) {
        if (!line.startsWith("data:")) return
        val obj = try {
            JSONObject(line.removePrefix("data:").trim())
        } catch (_: JSONException) {
            return
        }
        when (obj.optString("type")) {
            "text" -> text.append(obj.optString("delta").ifEmpty { obj.optString("text") })
            "proposal" -> proposal = parseBuildProposal(obj) ?: proposal
            "error" -> throw ApiError.forMalformedResponse(BUILD_LABEL, obj.optString("message", "").ifBlank { null })
        }
    }

    fun result(): BuildReply = BuildReply(text.toString().trim(), proposal)
}

/** Body of `POST /api/build/pr`: exactly the keys the server allows. */
fun buildPullRequestBody(proposal: BuildProposal, title: String): String {
    val files = JSONArray()
    for (f in proposal.files) {
        val item = JSONObject().put("path", f.path).put("action", f.action)
        if (f.action != "delete" && f.content != null) item.put("content", f.content)
        if (f.baseSha != null) item.put("baseSha", f.baseSha)
        files.put(item)
    }
    return JSONObject()
        .put("repository", proposal.repository)
        .put("proposalId", proposal.id)
        .put("title", title.trim())
        .put("summary", proposal.summary)
        .put("branch", proposal.branch)
        .put("files", files)
        .toString()
}

fun parseBuildPullRequest(body: String): BuildPullRequest {
    val root = try {
        JSONObject(body.trim())
    } catch (_: JSONException) {
        throw ApiError.forMalformedResponse(BUILD_LABEL)
    }
    val url = root.optString("url", "")
    if (!root.optBoolean("ok", false) || !url.startsWith("https://")) throw ApiError.forMalformedResponse(BUILD_LABEL)
    return BuildPullRequest(url = url, number = root.optInt("number", 0), existing = root.optBoolean("existing", false))
}

class RemoteBuildApi(
    private val http: JsonHttpClient = HttpClientProvider.client,
    private val urlOf: (String) -> String = ApiConfig::url,
) : BuildApi {

    override suspend fun ask(repository: String, request: String): BuildReply = withContext(Dispatchers.IO) {
        val message = JSONObject().put("role", "user").put("text", request)
        val payload = JSONObject()
            .put("model", "Dua")
            .put("mode", "build")
            .put("repository", repository.trim())
            .put("stream", true)
            .put("messages", JSONArray().put(message))
        val reader = BuildStreamReader()
        http.stream("POST", urlOf("/api/chat"), payload.toString(), label = BUILD_LABEL) { reader.feed(it) }
        reader.result()
    }

    override suspend fun createPullRequest(proposal: BuildProposal, title: String): BuildPullRequest =
        withContext(Dispatchers.IO) {
            parseBuildPullRequest(
                http.requestOrThrow("POST", urlOf("/api/build/pr"), buildPullRequestBody(proposal, title), label = BUILD_LABEL),
            )
        }
}
