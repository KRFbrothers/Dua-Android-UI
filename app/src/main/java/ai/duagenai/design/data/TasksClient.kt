package ai.duagenai.design.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/* ============================================================================
 *  Dua AI tasks: the `/api/tasks*` contract
 *
 *  CONTRACT OF RECORD
 *  ------------------
 *  `API_CONTRACT.md` in KRFbrothers/Dua-Backend, section "Dua AI tasks":
 *  `GET /api/tasks` -> `{ tasks: [task] }`, `POST /api/tasks` with
 *  `{ prompt, requestId }` -> `{ task }`, `POST /api/tasks/:id/start` -> `{ task }`.
 *  `X-Dua-Native: 1`, the bearer token and the no-redirect rule come from the
 *  shared [JsonHttpClient].
 * ==========================================================================*/

/** What a task is doing, from the contract's `lifecycleStatus`. */
enum class DuaTaskState {
    Queued,
    Running,
    Completed,
    Failed,
    Stopped,
    TimedOut,
    ;

    companion object {
        fun fromWire(value: String?): DuaTaskState = when (value) {
            "running" -> Running
            "completed" -> Completed
            "failed" -> Failed
            "stopped" -> Stopped
            "timed_out" -> TimedOut
            else -> Queued
        }
    }
}

/** One Dua AI task, reduced to what the Tasks screen shows. */
data class DuaTask(
    val id: String,
    val title: String,
    val prompt: String,
    val state: DuaTaskState,
    val createdAtMs: Long,
    val error: String? = null,
) {
    companion object {
        fun parse(json: JSONObject): DuaTask {
            val prompt = json.optString("prompt")
            return DuaTask(
                id = json.getString("id"),
                title = json.optString("title").ifBlank { prompt },
                prompt = prompt,
                state = DuaTaskState.fromWire(json.optString("lifecycleStatus")),
                createdAtMs = json.optLong("createdAtMs"),
                error = json.optString("error").takeIf { it.isNotBlank() && it != "null" },
            )
        }

        fun parseList(body: String): List<DuaTask> {
            val array = JSONObject(body).optJSONArray("tasks") ?: return emptyList()
            return (0 until array.length()).mapNotNull { array.optJSONObject(it)?.let(::parse) }
        }

        fun parseOne(body: String): DuaTask = parse(JSONObject(body).getJSONObject("task"))
    }
}

interface TasksApi {
    suspend fun list(): List<DuaTask>

    /** Plans a new task from [prompt]; [requestId] makes a retried create safe. */
    suspend fun create(prompt: String, requestId: String): DuaTask

    suspend fun start(id: String): DuaTask
}

class RemoteTasksApi(
    private val http: JsonHttpClient = HttpClientProvider.client,
    private val urlOf: (String) -> String = ApiConfig::url,
) : TasksApi {

    override suspend fun list(): List<DuaTask> = withContext(Dispatchers.IO) {
        DuaTask.parseList(http.requestOrThrow("GET", urlOf("/api/tasks"), label = "Tasks"))
    }

    override suspend fun create(prompt: String, requestId: String): DuaTask = withContext(Dispatchers.IO) {
        val body = JSONObject().put("prompt", prompt).put("requestId", requestId).toString()
        DuaTask.parseOne(http.requestOrThrow("POST", urlOf("/api/tasks"), body, label = "Tasks"))
    }

    override suspend fun start(id: String): DuaTask = withContext(Dispatchers.IO) {
        DuaTask.parseOne(http.requestOrThrow("POST", urlOf("/api/tasks/${encodePathSegment(id)}/start"), "{}", label = "Tasks"))
    }
}
