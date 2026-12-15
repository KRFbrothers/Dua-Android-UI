package ai.duagenai.design.core.model

/** What a task is doing. */
enum class DuaTaskState { Queued, Running, Completed, Failed, Stopped, TimedOut }

/** One row of the Tasks screen. Backed by `/api/tasks*` when signed in, or in-memory in previews. */
data class DuaTask(
    val id: String,
    val title: String,
    val state: DuaTaskState,
    val createdAtMs: Long,
    val error: String? = null,
    val prompt: String = title,
    val artifactId: String? = null,
    val artifactUrl: String? = null,
    val thoughtsSummary: String = "",
    /** Step titles from `steps` on the task. Empty when the plan named none. */
    val steps: List<String> = emptyList(),
)

/** Tasks still waiting or running, the count the home Tasks tile shows. */
fun countOpenTasks(tasks: List<DuaTask>): Int =
    tasks.count { it.state == DuaTaskState.Queued || it.state == DuaTaskState.Running }
