package ai.duagenai.design.core.model

import ai.duagenai.design.core.common.DuaFeatures

/** The three segments of the Agents tab switcher. */
enum class AgentsTab { Agents, Teams, Automations }

/** The Agents sub-tabs shown right now, in order. Teams is left out while [DuaFeatures.agentTeamsTab] is off. */
fun visibleAgentsTabs(): List<AgentsTab> =
    AgentsTab.entries.filter { it != AgentsTab.Teams || DuaFeatures.agentTeamsTab }

/** What the schedules pane last did, shown as a short line until the next action. */
enum class AutomationsNotice { Saved, Deleted, Ran }
