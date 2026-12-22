package ai.duagenai.design.feature.nextactions.ui

import ai.duagenai.design.core.ui.ListLoad
import ai.duagenai.design.core.ui.listLoad
import ai.duagenai.design.feature.memory.ui.MemoryUiState

/** When a next action is due. */
enum class NextActionDue { Today, Upcoming }

/** One next action: what to do, its source line, when it is due, and who does it. */
data class NextAction(
    val id: String,
    val title: String,
    val source: String,
    val due: NextActionDue,
    val byAgent: Boolean,
    val done: Boolean = false,
    /** Its line in the memory page, so a tick is saved on that line; -1 for a sample. */
    val line: Int = -1,
)

/** The filter chips above the list. */
enum class NextActionFilter { All, DueToday, AgentTasks }

/** True when [action] passes [filter]. */
internal fun NextAction.matches(filter: NextActionFilter): Boolean = when (filter) {
    NextActionFilter.All -> true
    NextActionFilter.DueToday -> due == NextActionDue.Today
    NextActionFilter.AgentTasks -> byAgent
}

/**
 * The sample actions the Next Actions screen shows while there is no actions
 * API. The screen labels them "Sample", so they never pass for the user's own.
 */
val sampleNextActions = listOf(
    NextAction("n1", "Review release edge-case tests", "PR Triage · Due 5:00 PM", NextActionDue.Today, byAgent = true),
    NextAction("n2", "Approve the roadmap milestone draft", "Dua · Due Today", NextActionDue.Today, byAgent = false),
    NextAction("n3", "Audit dark mode contrast tokens", "Design Review · Tomorrow", NextActionDue.Upcoming, byAgent = true),
    NextAction("n4", "Sync repo indexing rules", "Agents · Completed", NextActionDue.Upcoming, byAgent = true, done = true),
)

/**
 * Where the Next Actions list stands. It is a page inside the loaded memories, so a missing page
 * counts as "none" only when every memory is loaded: with a memory search or topic on, or more
 * pages to load, it is [partialText] with Retry instead.
 */
internal fun nextActionsLoad(
    memory: MemoryUiState,
    signedIn: Boolean,
    signInText: String,
    partialText: String,
): ListLoad {
    if (!signedIn) return ListLoad.Failed(signInText, retryable = false)
    if (memory.nextActionsPage != null) return ListLoad.Loaded
    val load = memory.loadState.listLoad()
    val paging = memory.paging
    return when {
        load != ListLoad.Loaded -> load
        memory.isRefreshing || paging.loadingMore -> ListLoad.Loading
        memory.isServerFiltered || paging.hasMore || paging.loadMoreError != null -> ListLoad.Failed(partialText)
        else -> ListLoad.Loaded
    }
}

/** True when a memory search (2 letters or more) or a topic chip narrows the loaded memories. */
internal val MemoryUiState.isServerFiltered: Boolean
    get() = searchQuery.trim().length >= 2 || topic != null

/** Parses markdown bullets from `mem_next_actions` into [NextAction] rows. */
internal fun nextActionsFromMemoryBody(body: String, sourceLabel: String = "Memory"): List<NextAction> {
    if (body.isBlank()) return emptyList()
    var index = 0
    var sectionDue: NextActionDue? = null
    val out = mutableListOf<NextAction>()
    for ((lineIndex, raw) in body.lines().withIndex()) {
        val line = raw.trim()
        if (line.startsWith("#")) {
            val heading = line.trimStart('#').trim().lowercase()
            sectionDue = when {
                heading.contains("upcoming") || heading.contains("later") || heading.contains("tomorrow") ->
                    NextActionDue.Upcoming
                heading.contains("today") -> NextActionDue.Today
                else -> sectionDue
            }
            continue
        }
        val cleaned = when {
            line.startsWith("- ") || line.startsWith("* ") -> line.drop(2).trim()
            line.matches(Regex("^\\d+[.)]\\s+.*")) -> line.replaceFirst(Regex("^\\d+[.)]\\s+"), "").trim()
            else -> continue
        }
        val done = cleaned.startsWith("[x]", ignoreCase = true)
        val rawText = cleaned
            .removePrefix("[x]").removePrefix("[X]").removePrefix("[ ]")
            .trim()
        val agentSuffix = when {
            // Written by the server, which still calls the agent "Dua AI"; both names count.
            rawText.endsWith("(Dua AI)", ignoreCase = true) -> rawText.length - "(Dua AI)".length
            rawText.endsWith("(Dua Gen AI)", ignoreCase = true) -> rawText.length - "(Dua Gen AI)".length
            rawText.endsWith("(agent)", ignoreCase = true) -> rawText.length - "(agent)".length
            else -> -1
        }
        val byAgent = agentSuffix >= 0
        val title = if (byAgent) rawText.substring(0, agentSuffix).trim() else rawText
        if (title.isNotEmpty()) {
            out += NextAction(
                id = "mem_na_$index",
                title = title,
                source = sourceLabel,
                due = sectionDue ?: if (index < 3) NextActionDue.Today else NextActionDue.Upcoming,
                byAgent = byAgent,
                done = done,
                line = lineIndex,
            )
            index++
        }
    }
    return out
}

/** A list marker with its indent, an optional tick box, then the text. */
private val ACTION_LINE = Regex("^(\\s*(?:[-*]|\\d+[.)])\\s+)(?:\\[[xX ]\\]\\s*)?(.*)$")

/**
 * [body] with [action]'s line ticked (`[x]`) or not, every other line as it was; null when the
 * page changed and that line no longer holds [action].
 */
internal fun nextActionBodyWithDone(body: String, action: NextAction, done: Boolean): String? {
    val same = nextActionsFromMemoryBody(body).any { it.line == action.line && it.title == action.title }
    if (!same) return null
    val lines = body.lines().toMutableList()
    val (marker, text) = ACTION_LINE.find(lines[action.line])?.destructured ?: return null
    lines[action.line] = marker + (if (done) "[x] " else "[ ] ") + text
    return lines.joinToString("\n")
}
