package ai.duagenai.design.feature.agents

import ai.duagenai.design.data.AgentItem
import ai.duagenai.design.data.AgentsUiState as AgentsLoadState
import ai.duagenai.design.data.SkillItem
import ai.duagenai.design.data.SkillsUiState
import androidx.compose.runtime.Immutable

/** The three segments of the Agents tab switcher. */
enum class AgentsTab { Agents, Teams, Automations }

/** The order the agent list is shown in. */
enum class AgentsSort { Newest, Name }

/**
 * Agents tab state: the roster, the sub-tab, search/sort, refresh, and skills.
 * Filtering is derived in [AgentsViewModel], never stored
 * as a stale copy of the roster.
 */
@Immutable
data class AgentsUiState(
    val loadState: AgentsLoadState = AgentsLoadState.Loading,
    val agents: List<AgentItem> = emptyList(),
    val visibleAgents: List<AgentItem> = emptyList(),
    val isRefreshing: Boolean = false,
    val selectedTab: AgentsTab = AgentsTab.Agents,
    val searchQuery: String = "",
    val sort: AgentsSort = AgentsSort.Newest,
    val skillsState: SkillsUiState? = null,
    val skills: List<SkillItem>? = null,
)

/** The visible subset of [agents] for [query] and [sort]. */
internal fun visibleAgents(
    agents: List<AgentItem>,
    query: String,
    sort: AgentsSort,
): List<AgentItem> {
    val needle = query.trim()
    val matched = if (needle.isEmpty()) {
        agents
    } else {
        agents.filter { agent ->
            agent.name.contains(needle, ignoreCase = true) ||
                agent.description.contains(needle, ignoreCase = true)
        }
    }
    return when (sort) {
        AgentsSort.Newest -> matched
        AgentsSort.Name -> matched.sortedBy { it.name.lowercase() }
    }
}
