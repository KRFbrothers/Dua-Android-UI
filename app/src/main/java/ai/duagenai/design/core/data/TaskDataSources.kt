package ai.duagenai.design.core.data

import ai.duagenai.design.core.common.chatPreviewText
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.model.DuaTaskState
import ai.duagenai.design.core.model.DuaTaskStepState
import ai.duagenai.design.core.model.WorkflowExecutionItem
import ai.duagenai.design.core.network.ApiConfig
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.network.HttpClientProvider
import ai.duagenai.design.core.network.JsonHttpClient
import ai.duagenai.design.core.network.encodePathSegment
import ai.duagenai.design.core.network.optNonBlankString
import ai.duagenai.design.core.network.optTrimmedString
import ai.duagenai.design.core.network.unwrapList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Reads `GET /api/tasks` (`{ "tasks": [ task ] }`, newest 30 by update time) into Tasks screen rows.
 *
 * The row state comes from `lifecycleStatus` (`queued`, `running`, `completed`, `failed`, `stopped`,
 * `timed_out`), the six values `API_CONTRACT.md` lists under Dua AI tasks. A row without one falls
 * back to the legacy `status` (`waiting`, `running`, `completed`, `failed`, `cancelled`). A row with
 * no `id` is skipped. The title falls back to the prompt when the plan gave none,
 * and is plain text: the server may copy it from a reply's Markdown.
 */
internal fun parseDuaTasks(body: String): List<DuaTask> {
    val arr = unwrapList(body, "tasks", "Tasks")
    val out = ArrayList<DuaTask>(arr.length())
    for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        parseDuaTaskObject(o)?.let { out += it }
    }
    return out
}

internal fun parseSingleDuaTask(body: String): DuaTask? =
    runCatching {
        val root = JSONObject(body)
        val o = root.optJSONObject("task") ?: root
        parseDuaTaskObject(o)
    }.getOrNull()

private fun parseDuaTaskObject(o: JSONObject): DuaTask? {
    val id = o.optNonBlankString("id") ?: return null
    val title =
        o.optNonBlankString("title")
            ?: o.optNonBlankString("prompt")
            ?: return null
    val lifecycle = o.optNonBlankString("lifecycleStatus")
    val statusStr = lifecycle ?: o.optString("status", "")
    val state =
        when (statusStr) {
            "queued", "waiting" -> DuaTaskState.Queued
            "running", "approval_needed" -> DuaTaskState.Running
            "completed" -> DuaTaskState.Completed
            "stopped", "cancelled" -> DuaTaskState.Stopped
            "timed_out" -> DuaTaskState.TimedOut
            else -> DuaTaskState.Failed
        }
    val artifactObj = o.optJSONObject("artifact")
    val artifactId = artifactObj?.optNonBlankString("id")
    val artifactUrl = artifactObj?.optNonBlankString("url")
    val stepsArr = o.optJSONArray("steps")
    val stepTitles = ArrayList<String>()
    val stepStates = ArrayList<DuaTaskStepState>()
    val stepOutputs = ArrayList<String>()
    val thoughts =
        if (stepsArr != null && stepsArr.length() > 0) {
            (0 until stepsArr.length())
                .mapNotNull { idx ->
                    val stepObj = stepsArr.optJSONObject(idx) ?: return@mapNotNull null
                    val stepTitle = stepObj.optString("title").ifBlank { stepObj.optString("agent") }
                    if (stepTitle.isBlank()) return@mapNotNull null
                    stepTitles += stepTitle
                    stepOutputs += stepObj.optTrimmedString("output").orEmpty()
                    val stepStatus = stepObj.optString("status")
                    stepStates +=
                        when (stepStatus) {
                            "completed" -> DuaTaskStepState.Completed
                            "failed" -> DuaTaskStepState.Failed
                            "skipped" -> DuaTaskStepState.Skipped
                            else -> DuaTaskStepState.Pending
                        }
                    if (stepStatus.isNotBlank()) "$stepTitle ($stepStatus)" else stepTitle
                }.joinToString(" · ")
        } else {
            ""
        }
    return DuaTask(
        id = id,
        title = chatPreviewText(title).ifBlank { title },
        state = state,
        createdAtMs = o.optLong("createdAtMs", 0L),
        error = o.optNonBlankString("error"),
        prompt = o.optString("prompt", title).ifBlank { title },
        artifactId = artifactId,
        artifactUrl = artifactUrl,
        thoughtsSummary = thoughts,
        steps = stepTitles,
        stepStates = stepStates,
        stepOutputs = stepOutputs,
        result = artifactObj?.optTrimmedString("text").orEmpty(),
        startedAtMs = o.optLong("startedAtMs", 0L),
        endedAtMs = o.optLong("finishedAtMs", 0L).takeIf { it > 0L } ?: o.optLong("stoppedAtMs", 0L),
        conversationId = o.optNonBlankString("conversationId"),
    )
}

/**
 * The task calls the chat plan card and the Tasks screen share.
 * [create] plans a waiting task; its conversationId is the channel it is made in, which the server must know (else 404).
 * [start] is a separate call that only marks it running: each [continueTask]
 * then runs one step ([DuaTaskRunner] makes those calls). [retry] puts a failed task back to waiting.
 */
interface DuaTasksClient {
    suspend fun fetchAll(): List<DuaTask>

    suspend fun fetchOne(taskId: String): DuaTask

    suspend fun create(
        prompt: String,
        requestId: String =
            java.util.UUID
                .randomUUID()
                .toString(),
        conversationId: String? = null,
    ): DuaTask

    suspend fun start(taskId: String): DuaTask

    suspend fun continueTask(taskId: String): DuaTask

    suspend fun cancel(taskId: String): DuaTask

    suspend fun retry(taskId: String): DuaTask
}

/**
 * A task another screen asked All tasks to open on its page, such as a
 * task tapped in Global search (Dua-Duet `GlobalSearchSheet` `onOpenTask`). The
 * Tasks screen opens it once the task is loaded and then calls [consume].
 */
object TaskOpenRequest {
    private val _taskId = MutableStateFlow<String?>(null)
    val taskId: StateFlow<String?> = _taskId.asStateFlow()

    fun request(taskId: String) {
        _taskId.value = taskId
    }

    fun consume() {
        _taskId.value = null
    }
}

/**
 * Whether the owner has a task to act on, for the dot on the Sidebar's
 * menu circle and its Everything row (owner decision 28 Dec 2026): one waiting to be started
 * ([DuaTaskState.Queued]) or one that failed or timed out and wants a Retry.
 * The nav host fills it on sign-in and the Tasks screen after every load and action.
 */
object TaskAttention {
    private val _needsOwner = MutableStateFlow(false)
    val needsOwner: StateFlow<Boolean> = _needsOwner.asStateFlow()

    /** The owner's tasks from the last load, for Dua home, the Everything Hub, search and channel info. */
    private val _tasks = MutableStateFlow<List<DuaTask>>(emptyList())
    val tasks: StateFlow<List<DuaTask>> = _tasks.asStateFlow()

    /** Whether [tasks] has been read since sign-in: an empty list means "no tasks" only when this is true. */
    private val _loaded = MutableStateFlow(false)
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    fun update(tasks: List<DuaTask>) {
        _tasks.value = tasks
        _loaded.value = true
        _needsOwner.value = tasks.any(::taskNeedsOwner)
    }

    /** Puts one changed task into the last load, so every screen that reads [tasks] follows a running task. */
    fun replace(task: DuaTask) {
        if (_loaded.value) update(_tasks.value.map { if (it.id == task.id) task else it })
    }

    fun clear() {
        _tasks.value = emptyList()
        _loaded.value = false
        _needsOwner.value = false
    }
}

/** A task the owner has to start, or retry after a failure or a timeout. */
fun taskNeedsOwner(task: DuaTask): Boolean =
    task.state == DuaTaskState.Queued || task.state == DuaTaskState.Failed || task.state == DuaTaskState.TimedOut

/**
 * Creates a waiting task and does not start it.
 * Chat quick-add and the Tasks screen quick-add both use this.
 */
internal suspend fun createTaskWithoutStarting(
    tasks: DuaTasksClient,
    prompt: String,
    conversationId: String? = null,
): DuaTask = tasks.create(prompt, conversationId = conversationId)

/**
 * Full lifecycle client for `/api/tasks*` (`GET`, `POST`, `start`, `continue`, `cancel`, `retry`).
 */
class RemoteTasksDataSource(
    private val client: JsonHttpClient = HttpClientProvider.client,
) : DuaTasksClient {
    override suspend fun fetchAll(): List<DuaTask> =
        withContext(Dispatchers.IO) {
            parseDuaTasks(client.requestOrThrow("GET", ApiConfig.url("/api/tasks"), label = "Tasks"))
        }

    override suspend fun fetchOne(taskId: String): DuaTask =
        withContext(Dispatchers.IO) {
            val body =
                client.requestOrThrow(
                    "GET",
                    ApiConfig.url("/api/tasks/${encodePathSegment(taskId)}"),
                    label = "Task",
                )
            parseSingleDuaTask(body) ?: throw ApiError.forMalformedResponse("Task")
        }

    override suspend fun create(
        prompt: String,
        requestId: String,
        conversationId: String?,
    ): DuaTask =
        withContext(Dispatchers.IO) {
            val payload =
                JSONObject()
                    .put("prompt", prompt.trim())
                    .put("team", JSONObject.NULL)
                    .put("requestId", requestId)
                    .apply { conversationId?.let { put("conversationId", it) } }
                    .toString()
            val body = client.requestOrThrow("POST", ApiConfig.url("/api/tasks"), body = payload, label = "Create task")
            parseSingleDuaTask(body) ?: throw ApiError.forMalformedResponse("Create task")
        }

    override suspend fun start(taskId: String): DuaTask = action(taskId, "start", "Start task")

    override suspend fun continueTask(taskId: String): DuaTask = action(taskId, "continue", "Continue task")

    override suspend fun cancel(taskId: String): DuaTask = action(taskId, "cancel", "Cancel task")

    override suspend fun retry(taskId: String): DuaTask = action(taskId, "retry", "Retry task")

    private suspend fun action(
        taskId: String,
        suffix: String,
        label: String,
    ): DuaTask =
        withContext(Dispatchers.IO) {
            val body =
                client.requestOrThrow(
                    "POST",
                    ApiConfig.url("/api/tasks/${encodePathSegment(taskId)}/$suffix"),
                    body = "{}",
                    label = label,
                )
            parseSingleDuaTask(body) ?: throw ApiError.forMalformedResponse(label)
        }
}

internal fun parseWorkflowExecutionObject(obj: JSONObject): WorkflowExecutionItem? {
    val id = obj.optString("id", "").trim()
    if (id.isEmpty()) return null
    val rawTitle = obj.optString("title", "").trim()
    val wfId = obj.optString("workflowId", obj.optString("workflow_id", "")).trim()
    return WorkflowExecutionItem(
        id = id,
        workflowId = wfId,
        title = rawTitle.ifBlank { wfId.ifBlank { "Workflow run" } },
        status = obj.optString("status", "queued").trim().ifBlank { "queued" },
        attempt = obj.optInt("attempt", 1).coerceAtLeast(1),
        cancelRequested = obj.optBoolean("cancelRequested", obj.optBoolean("cancel_requested", false)),
        createdAt = obj.optString("createdAt", obj.optString("created_at", "")).trim(),
        updatedAt = obj.optString("updatedAt", obj.optString("updated_at", "")).trim(),
        finishedAt = obj.optNonBlankString("finishedAt") ?: obj.optNonBlankString("finished_at"),
        error = obj.optNonBlankString("error"),
    )
}

/** Parses `GET /api/workflow-executions` `{ "runs": [...] }`. */
fun parseWorkflowExecutions(body: String): List<WorkflowExecutionItem> {
    val arr =
        runCatching { JSONObject(body.trim()).optJSONArray("runs") }.getOrNull()
            ?: throw ApiError.forMalformedResponse("Workflows")
    val out = ArrayList<WorkflowExecutionItem>(arr.length())
    for (i in 0 until arr.length()) {
        arr.optJSONObject(i)?.let(::parseWorkflowExecutionObject)?.let { out += it }
    }
    return out
}

/** Parses `{ "run": { ... } }` from workflow execution control routes. */
fun parseSingleWorkflowExecution(body: String): WorkflowExecutionItem? =
    runCatching {
        val root = JSONObject(body.trim())
        parseWorkflowExecutionObject(root.optJSONObject("run") ?: root)
    }.getOrNull()

/** Client for `/api/workflow-executions` list, cancel, and retry routes. */
class RemoteWorkflowsDataSource(
    private val client: JsonHttpClient = HttpClientProvider.client,
) {
    suspend fun fetchExecutions(workflowId: String? = null): List<WorkflowExecutionItem> =
        withContext(Dispatchers.IO) {
            val suffix =
                workflowId?.takeIf { it.isNotBlank() }?.let { "?workflowId=${encodePathSegment(it)}" }.orEmpty()
            val body =
                client.requestOrThrow("GET", ApiConfig.url("/api/workflow-executions$suffix"), label = "Workflows")
            parseWorkflowExecutions(body)
        }

    suspend fun cancel(
        runId: String,
        expectedAttempt: Int,
    ): WorkflowExecutionItem = control(runId, "cancel", expectedAttempt, "Cancel workflow")

    suspend fun retry(
        runId: String,
        expectedAttempt: Int,
    ): WorkflowExecutionItem = control(runId, "retry", expectedAttempt, "Retry workflow")

    private suspend fun control(
        runId: String,
        action: String,
        expectedAttempt: Int,
        label: String,
    ): WorkflowExecutionItem =
        withContext(Dispatchers.IO) {
            val body =
                client.requestOrThrow(
                    "POST",
                    ApiConfig.url("/api/workflow-executions/${encodePathSegment(runId)}/$action"),
                    body = JSONObject().put("expectedAttempt", expectedAttempt.coerceAtLeast(1)).toString(),
                    label = label,
                )
            parseSingleWorkflowExecution(body) ?: throw ApiError.forMalformedResponse(label)
        }
}
