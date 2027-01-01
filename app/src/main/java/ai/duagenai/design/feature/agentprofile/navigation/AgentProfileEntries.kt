package ai.duagenai.design.feature.agentprofile.navigation

import ai.duagenai.design.R
import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.core.common.AGENT_CHAT_PREFIX
import ai.duagenai.design.core.common.isOfficialAgentThread
import ai.duagenai.design.core.data.AgentsRepository
import ai.duagenai.design.core.data.ArtifactsUiState
import ai.duagenai.design.core.data.ChatTranscriptStore
import ai.duagenai.design.core.data.ConversationsRepository
import ai.duagenai.design.core.data.OFFICIAL_AGENT_ID
import ai.duagenai.design.core.data.WriteResult
import ai.duagenai.design.core.data.isOfficialAgentId
import ai.duagenai.design.core.model.EngineRuntime
import ai.duagenai.design.core.ui.SharedAgents
import ai.duagenai.design.core.ui.SharedArtifacts
import ai.duagenai.design.core.ui.SharedConversations
import ai.duagenai.design.core.ui.SharedSettings
import ai.duagenai.design.core.ui.rememberUrlOpener
import ai.duagenai.design.feature.agentprofile.ui.AgentProfileMessages
import ai.duagenai.design.feature.agentprofile.ui.AgentProfileRoute
import ai.duagenai.design.feature.agentprofile.ui.AgentProfileViewModel
import ai.duagenai.design.feature.agentprofile.ui.AgentWorkspaceDestination
import ai.duagenai.design.feature.agentprofile.ui.DuaAgentSettingsScreen
import ai.duagenai.design.feature.agentprofile.ui.DuaAgentWorkspaceScreen
import ai.duagenai.design.feature.agentprofile.ui.isUserMadeAgent
import ai.duagenai.design.nav.DuaNavKey
import ai.duagenai.design.nav.DuaNavigator
import ai.duagenai.design.nav.SettingsSections
import ai.duagenai.design.nav.WorkspaceTabs
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.CoroutineScope

/** Registers the agentProfile entries (moved unchanged from AgentEntries.kt). */
internal fun EntryProviderScope<NavKey>.agentProfileEntries(
    navigator: DuaNavigator,
    scope: CoroutineScope,
    transcriptStore: ChatTranscriptStore,
    homeViewModel: SharedConversations,
    agentsViewModel: SharedAgents,
    artifactsViewModel: SharedArtifacts,
    settingsViewModel: SharedSettings,
    agentsRepository: AgentsRepository,
    conversationsRepository: ConversationsRepository,
) {
    entry<DuaNavKey.AgentProfile> { key ->
        val id = key.agentId
        val resolvedAgentId = if (isOfficialAgentThread(id)) OFFICIAL_AGENT_ID else id
        val agentsState by agentsViewModel.uiState.collectAsStateWithLifecycle()
        val settingsState by settingsViewModel.uiState.collectAsStateWithLifecycle()
        val remoteAgents = agentsState.agents
        val remoteSkills = agentsState.skills
        val matchedAgent = remoteAgents.firstOrNull { it.id == id || it.id == resolvedAgentId }
        // The saved name, so a rename shows here at once.
        val name = matchedAgent?.name ?: key.name
        val instructionsLoadFailed = stringResource(R.string.agent_instructions_load_failed)
        val triggersLoadFailed = stringResource(R.string.agent_triggers_load_failed)
        val triggerRunSuccess = stringResource(R.string.agent_trigger_run_success)
        val triggerRunFailed = stringResource(R.string.agent_trigger_run_failed)
        val historyCleared = stringResource(R.string.agent_history_cleared)
        val clearHistoryFailed = stringResource(R.string.agent_clear_history_failed)
        val deleteAgentFailed = stringResource(R.string.agent_delete_failed)

        val profileViewModel: AgentProfileViewModel = viewModel(factory = AgentProfileViewModel.factory())
        AgentProfileRoute(
            viewModel = profileViewModel,
            agentId = id,
            resolvedAgentId = resolvedAgentId,
            agentName = name,
            messages =
                AgentProfileMessages(
                    instructionsLoadFailed = instructionsLoadFailed,
                    triggersLoadFailed = triggersLoadFailed,
                    triggerRunSuccess = triggerRunSuccess,
                    triggerRunFailed = triggerRunFailed,
                    historyCleared = historyCleared,
                    clearHistoryFailed = clearHistoryFailed,
                    deleteAgentFailed = deleteAgentFailed,
                ),
            signedIn = { TokenStore.token != null },
            fetchInstructions = agentsRepository::fetchInstructions,
            fetchTriggers = agentsRepository::fetchTriggers,
            runTrigger = { agentId, triggerId -> agentsRepository.runTrigger(agentId, triggerId) },
            clearLocalHistory = { transcriptStore.clear(id) },
            clearHistory = {
                clearAgentHistory(
                    agentId = id,
                    resolvedAgentId = resolvedAgentId,
                    conversationsRepository = conversationsRepository,
                    transcriptStore = transcriptStore,
                )
            },
            deleteAgent = {
                deleteAgent(
                    agentId = id,
                    agentsRepository = agentsRepository,
                    transcriptStore = transcriptStore,
                    forgetAgent = settingsViewModel::forgetAgent,
                    popToHome = navigator::popToHome,
                )
            },
            actionScope = scope,
            muted = id in settingsState.mutedAgents,
            onMutedChange = { on -> settingsViewModel.setAgentMuted(id, on) },
            pinned = id in settingsState.pinnedAgents,
            onPinnedChange = { on -> settingsViewModel.setAgentPinned(id, on) },
            skillsList = remoteSkills.orEmpty().filter { it.enabled },
            systemPrompt = matchedAgent?.systemPrompt.orEmpty(),
            replyLanguage = settingsState.replyLanguage,
            onReplyLanguageChange = if (isOfficialAgentId(id)) settingsViewModel::setReplyLanguage else null,
            canDelete =
                !isOfficialAgentThread(id) &&
                    (
                        matchedAgent?.let {
                            !it.isOfficial && !isOfficialAgentId(it.id) && it.editable
                        } ?: isUserMadeAgent(id)
                    ),
            avatar = matchedAgent?.avatar,
            canEditLook = matchedAgent?.editable == true,
            onBack = navigator::popBack,
            onOpenWorkspace = { navigator.navigate(DuaNavKey.AgentWorkspace(id, name, WorkspaceTabs.HUB)) },
            onOpenOverview = { navigator.navigate(DuaNavKey.AgentWorkspace(id, name, WorkspaceTabs.OVERVIEW)) },
            onOpenVoiceCall = { navigator.navigate(DuaNavKey.VoiceLive) },
            onAddSkill = { navigator.navigate(DuaNavKey.SettingsSection(SettingsSections.SKILLS)) },
            onOpenSettings = { navigator.navigate(DuaNavKey.AgentSettings(id, name)) },
        )
    }
    entry<DuaNavKey.AgentWorkspace> { key ->
        val id = key.agentId
        val owner = if (isOfficialAgentThread(id)) OFFICIAL_AGENT_ID else id
        val agentsState by agentsViewModel.uiState.collectAsStateWithLifecycle()
        val agent = agentsState.agents.firstOrNull { it.id == id || it.id == owner }
        val name = agent?.name ?: key.name
        val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()
        val artifactsState by artifactsViewModel.uiState.collectAsStateWithLifecycle()
        val artifactsLoad = artifactsState.loadState
        val urlOpener = rememberUrlOpener()
        val newArtifactPrompt = stringResource(R.string.agent_artifacts_new_prompt)
        val filteredArtifacts =
            remember(artifactsLoad, owner) {
                (artifactsLoad as? ArtifactsUiState.Loaded)?.artifacts?.filter { it.agentId == owner }
            }
        // Only this agent's own chats, on the hub and on Overview.
        val ownConversations =
            remember(homeState.conversations, owner) {
                homeState.conversations.filter { it.agentId == owner }
            }
        DuaAgentWorkspaceScreen(
            conversations = ownConversations,
            onOpenConversation = { chatId, title -> navigator.openChat(chatId, title) },
            agentId = id,
            agentName = name,
            tab = key.tab,
            onBack = navigator::popBack,
            onOpenSettings =
                if (agent?.editable == true) {
                    { navigator.navigate(DuaNavKey.AgentSettings(id, name)) }
                } else {
                    null
                },
            avatar = agent?.avatar,
            artifacts = filteredArtifacts,
            artifactsLoadError = (artifactsLoad as? ArtifactsUiState.Error)?.message,
            onRetryArtifacts = artifactsViewModel::retry,
            onNewArtifact = { navigator.openNewDuaChat(initialMessage = newArtifactPrompt) },
            onOpenArtifact = { artifact ->
                val chatId = artifact.conversationId
                if (!urlOpener.open(artifact.url) && chatId != null) {
                    navigator.openChat(chatId, artifact.title)
                }
            },
            onOpen = { dest ->
                when (dest) {
                    AgentWorkspaceDestination.Overview -> {
                        navigator.navigate(DuaNavKey.AgentWorkspace(id, name, WorkspaceTabs.OVERVIEW))
                    }

                    AgentWorkspaceDestination.Artifacts -> {
                        navigator.navigate(DuaNavKey.AgentWorkspace(id, name, WorkspaceTabs.ARTIFACTS))
                    }

                    AgentWorkspaceDestination.NextActions -> {
                        navigator.navigate(DuaNavKey.NextActions(id, name))
                    }
                }
            },
        )
    }
    entry<DuaNavKey.AgentSettings> { key ->
        val agentsState by agentsViewModel.uiState.collectAsStateWithLifecycle()
        val settingsState by settingsViewModel.uiState.collectAsStateWithLifecycle()
        val owner = if (isOfficialAgentThread(key.agentId)) OFFICIAL_AGENT_ID else key.agentId
        val agent = agentsState.agents.firstOrNull { it.id == key.agentId || it.id == owner }
        val runtimeKey = agent?.id ?: owner
        val savedRuntime =
            settingsState.agentEngineRuntimes[runtimeKey]
                ?: EngineRuntime.AUTO
        DuaAgentSettingsScreen(
            agentId = key.agentId,
            agentName = agent?.name ?: key.name,
            description = agent?.description.orEmpty(),
            systemPrompt = agent?.systemPrompt.orEmpty(),
            avatar = agent?.avatar,
            engineRuntime = savedRuntime,
            onSaveEngineRuntime = { runtime -> settingsViewModel.setAgentEngineRuntime(runtimeKey, runtime) },
            onBack = navigator::popBack,
            onSave = { name, description, systemPrompt, avatar ->
                agent != null &&
                    agentsRepository.update(
                        agent.copy(
                            name = name,
                            description = description,
                            systemPrompt = systemPrompt,
                            avatar = avatar ?: agent.avatar,
                        ),
                    ) is WriteResult.Success
            },
        )
    }
}

/**
 * Clears server messages for all conversations belonging to [agentId] before wiping
 * any local transcripts so a network error never leaves local state wiped while server
 * history still exists.
 */
internal suspend fun clearAgentHistory(
    agentId: String,
    resolvedAgentId: String,
    conversationsRepository: ConversationsRepository,
    transcriptStore: ChatTranscriptStore,
) {
    val list = conversationsRepository.filter(null)
    val matching =
        list.filter { conv ->
            if (isOfficialAgentId(resolvedAgentId)) {
                isOfficialAgentId(conv.agentId)
            } else {
                conv.agentId == agentId
            }
        }
    matching.forEach { conv ->
        conversationsRepository.clearMessages(conv.id)
    }
    transcriptStore.clear(agentId)
    matching.forEach { conv ->
        transcriptStore.clear(conv.id)
        transcriptStore.clear("dua-${conv.id}")
        transcriptStore.clear("$AGENT_CHAT_PREFIX${conv.id}")
    }
}

/**
 * Deletes [agentId] on the server and clears local state + navigates home only when
 * the server confirms [WriteResult.Success].
 */
internal suspend fun deleteAgent(
    agentId: String,
    agentsRepository: AgentsRepository,
    transcriptStore: ChatTranscriptStore,
    forgetAgent: (String) -> Unit,
    popToHome: () -> Unit,
): WriteResult {
    val result = agentsRepository.delete(agentId)
    if (result is WriteResult.Success) {
        transcriptStore.clear(agentId)
        forgetAgent(agentId)
        popToHome()
    }
    return result
}
