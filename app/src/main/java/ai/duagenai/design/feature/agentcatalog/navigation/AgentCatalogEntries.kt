package ai.duagenai.design.feature.agentcatalog.navigation

import ai.duagenai.design.core.ui.agentShapeKey
import ai.duagenai.design.core.ui.parseProfileLook
import ai.duagenai.design.core.data.AGENT_KIND_PERSONAL
import ai.duagenai.design.core.data.AGENT_KIND_TEAM
import ai.duagenai.design.core.model.AgentItem
import ai.duagenai.design.core.data.AgentsRepository
import ai.duagenai.design.core.data.ConversationsRepository
import ai.duagenai.design.core.data.canCreateTeamAgents
import ai.duagenai.design.feature.agentcatalog.ui.AgentCatalogScreen
import ai.duagenai.design.feature.agentcatalog.ui.CreateAgentScreen
import ai.duagenai.design.feature.agents.ui.AgentsViewModel
import ai.duagenai.design.feature.me.ui.newMadeAgentId
import ai.duagenai.design.nav.DuaNavKey
import ai.duagenai.design.nav.DuaNavigator
import ai.duagenai.design.nav.ProfileListKinds
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Registers the agentCatalog entries (moved unchanged from AgentEntries.kt). */
internal fun EntryProviderScope<NavKey>.agentCatalogEntries(
    navigator: DuaNavigator,
    scope: CoroutineScope,
    agentsViewModel: AgentsViewModel,
    agentsRepository: AgentsRepository,
    conversationsRepository: ConversationsRepository,
) {
    entry<DuaNavKey.AgentCatalog> {
        AgentCatalogScreen(
            repository = agentsRepository,
            onBack = navigator::popBack,
            onOpenChat = { chatId, title ->
                scope.launch { conversationsRepository.refresh() }
                navigator.replaceTop(DuaNavKey.Chat(chatId, title))
            },
        )
    }
    entry<DuaNavKey.CreateAgent> {
        val agentsState by agentsViewModel.uiState.collectAsStateWithLifecycle()
        val remoteAgents = agentsState.agents
        val createAgent = { team: Boolean ->
            { name: String, avatar: String?, description: String, prompt: String ->
                val (silhouette, swatch) = parseProfileLook(agentShapeKey(avatar))
                scope.launch {
                    agentsRepository.add(
                        AgentItem(
                            id = newMadeAgentId(),
                            name = name,
                            description = description.ifBlank { "Custom Agent ($name)" },
                            systemPrompt = prompt,
                            mode = "agent",
                            avatar = avatar,
                            icon = silhouette.name,
                            color = swatch.name,
                            kind = if (team) AGENT_KIND_TEAM else AGENT_KIND_PERSONAL,
                        ),
                    )
                }
                navigator.replaceTop(DuaNavKey.ProfileList(ProfileListKinds.AGENTS))
            }
        }
        CreateAgentScreen(
            onGeneratePrompt = { description, name -> agentsRepository.generatePrompt(description, name) },
            onCreate = createAgent(false),
            onCreateTeam = if (canCreateTeamAgents(remoteAgents)) createAgent(true) else null,
            onCancel = navigator::popBack,
        )
    }
}
