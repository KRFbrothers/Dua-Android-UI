package ai.duagenai.design.feature.agents.ui

import ai.duagenai.design.core.common.DuaFeatures
import ai.duagenai.design.core.data.SkillsUiState
import ai.duagenai.design.core.model.AgentCatalogItem
import ai.duagenai.design.core.model.AgentItem
import ai.duagenai.design.core.model.AgentTriggerItem
import ai.duagenai.design.core.model.AgentsTab
import ai.duagenai.design.core.model.AutomationsNotice
import ai.duagenai.design.core.model.ConversationItem
import ai.duagenai.design.core.model.CreatedTeam
import ai.duagenai.design.core.model.ScheduleChannel
import ai.duagenai.design.core.model.SkillItem
import ai.duagenai.design.core.model.TeamTemplate
import ai.duagenai.design.core.model.WorkflowExecutionItem
import ai.duagenai.design.core.ui.AgentTeamsState
import ai.duagenai.design.core.ui.SharedAgentsState
import ai.duagenai.design.core.ui.UiText
import androidx.compose.runtime.Immutable
import ai.duagenai.design.core.data.AgentsUiState as AgentsLoadState

/** The order the agent list is shown in. */
enum class AgentsSort { Recent, Newest, Name }

/** The details sheet of one ready-made agent. [instructions] is null until loaded. */
@Immutable
data class ReadyMadeDetail(
    val item: AgentCatalogItem,
    val instructions: String? = null,
    val error: UiText? = null,
)

/** The Ready-made list of the Agents sub-tab. [items] is null until the first load ends. */
@Immutable
data class ReadyMadeAgentsState(
    /** True while the "Ready-made" pill is selected. */
    val showing: Boolean = false,
    val items: List<AgentCatalogItem>? = null,
    val nextOffset: Int? = null,
    val loadingMore: Boolean = false,
    val error: UiText? = null,
    /** Why the next page failed to load; the rows already loaded stay. */
    val moreError: UiText? = null,
    val retryable: Boolean = true,
    /** Slugs being added right now. */
    val busySlugs: Set<String> = emptySet(),
    /** Why the last Add of a slug failed. */
    val addErrors: Map<String, String> = emptyMap(),
    val detail: ReadyMadeDetail? = null,
) {
    val canLoadMore: Boolean get() = nextOffset != null && !loadingMore && error == null && items != null
}

/**
 * Agents tab state: the roster, the sub-tab, search/sort, refresh, and skills.
 * Filtering is derived in [AgentsViewModel], never stored
 * as a stale copy of the roster.
 */
@Immutable
data class AgentsUiState(
    override val loadState: AgentsLoadState = AgentsLoadState.Loading,
    override val agents: List<AgentItem> = emptyList(),
    val visibleAgents: List<AgentItem> = emptyList(),
    val isRefreshing: Boolean = false,
    val selectedTab: AgentsTab = AgentsTab.Agents,
    val searchQuery: String = "",
    val sort: AgentsSort = AgentsSort.Recent,
    /** Agent id to the time of its newest chat, for [AgentsSort.Recent]. */
    val lastChatAt: Map<String, String> = emptyMap(),
    val readyMade: ReadyMadeAgentsState = ReadyMadeAgentsState(),
    override val teams: AgentTeamsState = AgentTeamsState(),
    override val skillsState: SkillsUiState? = null,
    override val skills: List<SkillItem>? = null,
    /** The agent whose schedules are open, or null. */
    val automationsAgentId: String? = null,
    val triggers: List<AgentTriggerItem> = emptyList(),
    val triggersLoading: Boolean = false,
    /** True while a schedule change is in flight, so a second tap does nothing. */
    override val triggerBusy: Boolean = false,
    override val automationsNotice: AutomationsNotice? = null,
    override val automationsError: UiText? = null,
    /** A starter template's prompt to open the new-schedule form with, or null. */
    val automationsDraft: String? = null,
    /**
     * Schedule screen filter. Null shows every agent's schedules.
     * Set when Automations opens one agent's schedules.
     */
    override val scheduleAgentId: String? = null,
    /** Template prompt the Schedule screen should open the new-schedule form with. */
    override val scheduleDraft: String? = null,
    /**
     * The channel the Schedule screen was opened for from Channel info, or null. Then the screen shows only
     * that channel's schedules, and a new one is Dua AI's and posts its result into the channel's chat.
     */
    override val scheduleChannel: ScheduleChannel? = null,
    /** Every agent's schedules for "My Automations"; null until first loaded. */
    override val allTriggers: List<AgentTriggerItem>? = null,
    val allTriggersLoading: Boolean = false,
    override val allTriggersError: UiText? = null,
    val allTriggersRetryable: Boolean = true,
    /** Workflow execution runs from `GET /api/workflow-executions`. */
    val workflowRuns: List<WorkflowExecutionItem>? = null,
    val workflowRunsLoading: Boolean = false,
    val workflowRunsError: UiText? = null,
    val workflowRunsRetryable: Boolean = true,
    val workflowRunBusy: Boolean = false,
) : SharedAgentsState

/** The four chips of the Automations sub-tab. */
enum class AutomationsSegment { Mine, Work, Life, History }

/** True when [trigger] matches the search [query] by its prompt. */
internal fun triggerMatches(
    trigger: AgentTriggerItem,
    query: String,
): Boolean {
    val needle = query.trim()
    return needle.isEmpty() || trigger.prompt.contains(needle, ignoreCase = true)
}

/** Server times only (ISO, so text order is time order); a chat without one does not count. */
private val IsoDate = Regex("""^\d{4}-\d{2}-\d{2}.*""")

/** Each agent's newest chat time. */
internal fun lastChatTimes(conversations: List<ConversationItem>): Map<String, String> =
    conversations
        .filter { IsoDate.matches(it.lastMessageAt) }
        .groupBy { it.agentId }
        .mapValues { (_, chats) -> chats.maxOf { it.lastMessageAt } }

/** True when [item] is already one of the owner's agents: by the server's flag or by the loaded list. */
internal fun isInMyAgents(
    item: AgentCatalogItem,
    agents: List<AgentItem>,
): Boolean = item.installed || agents.any { it.id == item.slug }

/** The ready-made agents whose name or description has [query]. */
internal fun visibleReadyMade(
    items: List<AgentCatalogItem>,
    query: String,
): List<AgentCatalogItem> {
    val needle = query.trim()
    return items.filter {
        it.name.contains(needle, ignoreCase = true) || it.description.contains(needle, ignoreCase = true)
    }
}

/** The visible subset of [agents] for [query] and [sort]. */
internal fun visibleAgents(
    agents: List<AgentItem>,
    query: String,
    sort: AgentsSort,
    lastChatAt: Map<String, String> = emptyMap(),
): List<AgentItem> {
    val needle = query.trim()
    val matched =
        if (needle.isEmpty()) {
            agents
        } else {
            agents.filter { agent ->
                agent.name.contains(needle, ignoreCase = true) ||
                    agent.description.contains(needle, ignoreCase = true)
            }
        }
    return when (sort) {
        // The sort is stable, so agents without a chat keep the server's order after the others.
        AgentsSort.Recent -> matched.sortedByDescending { lastChatAt[it.id].orEmpty() }

        AgentsSort.Newest -> matched

        AgentsSort.Name -> matched.sortedBy { it.name.lowercase() }
    }
}
