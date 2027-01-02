package ai.duagenai.design.core.model

/** What a task is doing. */
enum class DuaTaskState { Queued, Running, Completed, Failed, Stopped, TimedOut }

/** What one step of a task is doing. */
enum class DuaTaskStepState { Pending, Completed, Failed, Skipped }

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
    /** The state of each step in [steps], in the same order. */
    val stepStates: List<DuaTaskStepState> = emptyList(),
    /** What each step in [steps] wrote (markdown), in the same order. Blank until the step completes. */
    val stepOutputs: List<String> = emptyList(),
    /** The finished document (`artifact.text`, markdown). Blank until the task completes. */
    val result: String = "",
    /** When the task was started, or 0 while it has not run. */
    val startedAtMs: Long = 0L,
    /** When the task completed, failed or was stopped, or 0 while it is open. */
    val endedAtMs: Long = 0L,
    /** The chat (channel) the task was made in, or null: made outside one, or saved before the server kept it. */
    val conversationId: String? = null,
)

private val CheckerVerdict = Regex("^\\s*verdict:\\s*fail\\b[.:]?", RegexOption.IGNORE_CASE)

/** True when [error] is the answer of the engine's Checker step, whose first line is always "VERDICT: fail". */
internal fun isCheckerFailure(error: String): Boolean = CheckerVerdict.containsMatchIn(error)

/** What the Checker wrote after its verdict, blank when it gave no reason; any other error is unchanged. */
internal fun withoutCheckerVerdict(error: String): String = error.replace(CheckerVerdict, "").trim()
