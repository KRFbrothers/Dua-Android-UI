package ai.duagenai.design.feature.nextactions.ui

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

/** Parses markdown bullets from `mem_next_actions` into [NextAction] rows. */
internal fun nextActionsFromMemoryBody(body: String, sourceLabel: String = "Memory"): List<NextAction> {
    if (body.isBlank()) return emptyList()
    val lines = body.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
    var index = 0
    var sectionDue: NextActionDue? = null
    val out = mutableListOf<NextAction>()
    for (line in lines) {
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
            )
            index++
        }
    }
    return out
}
