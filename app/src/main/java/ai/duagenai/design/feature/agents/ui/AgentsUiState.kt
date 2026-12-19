package ai.duagenai.design.feature.agents.ui

import ai.duagenai.design.core.common.DuaFeatures
import ai.duagenai.design.core.model.AgentItem
import ai.duagenai.design.core.model.AgentTriggerItem
import ai.duagenai.design.core.data.AgentsUiState as AgentsLoadState
import ai.duagenai.design.core.model.SkillItem
import ai.duagenai.design.core.data.SkillsUiState
import ai.duagenai.design.core.model.WorkflowExecutionItem
import androidx.compose.runtime.Immutable

/** The three segments of the Agents tab switcher. */
enum class AgentsTab { Agents, Teams, Automations }

/** The Agents sub-tabs shown right now, in order. Teams is left out while [DuaFeatures.agentTeamsTab] is off. */
fun visibleAgentsTabs(): List<AgentsTab> =
    AgentsTab.entries.filter { it != AgentsTab.Teams || DuaFeatures.agentTeamsTab }

/** What the schedules pane last did, shown as a short line until the next action. */
enum class AutomationsNotice { Saved, Deleted, Ran }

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
    /** The agent whose schedules are open, or null. */
    val automationsAgentId: String? = null,
    val triggers: List<AgentTriggerItem> = emptyList(),
    val triggersLoading: Boolean = false,
    /** True while a schedule change is in flight, so a second tap does nothing. */
    val triggerBusy: Boolean = false,
    val automationsNotice: AutomationsNotice? = null,
    val automationsError: String? = null,
    /** A starter template's prompt to open the new-schedule form with, or null. */
    val automationsDraft: String? = null,
    /**
     * Schedule screen filter. Null shows every agent's schedules.
     * Set when Automations opens one agent's schedules.
     */
    val scheduleAgentId: String? = null,
    /** Template prompt the Schedule screen should open the new-schedule form with. */
    val scheduleDraft: String? = null,
    /**
     * The channel the Schedule screen was opened for from Channel info, or null. Then the screen shows only
     * that channel's schedules, and a new one is Dua AI's and posts its result into the channel's chat.
     */
    val scheduleChannel: ScheduleChannel? = null,
    /** Every agent's schedules for "My Automations"; null until first loaded. */
    val allTriggers: List<AgentTriggerItem>? = null,
    val allTriggersLoading: Boolean = false,
    val allTriggersError: String? = null,
    /** Workflow execution runs from `GET /api/workflow-executions`. */
    val workflowRuns: List<WorkflowExecutionItem>? = null,
    val workflowRunsLoading: Boolean = false,
    val workflowRunsError: String? = null,
    val workflowRunBusy: Boolean = false,
)

/** The four chips of the Automations sub-tab. */
enum class AutomationsSegment { Mine, Work, Life, History }

/** True when [trigger] matches the search [query] by its prompt. */
internal fun triggerMatches(trigger: AgentTriggerItem, query: String): Boolean {
    val needle = query.trim()
    return needle.isEmpty() || trigger.prompt.contains(needle, ignoreCase = true)
}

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

/** A chat channel the Schedule screen is scoped to: its conversation [id] and [title]. */
data class ScheduleChannel(val id: String, val title: String)
