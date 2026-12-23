package ai.duagenai.design.feature.agentprofile.navigation

import ai.duagenai.design.R
import ai.duagenai.design.core.ui.rememberUrlOpener
import ai.duagenai.design.core.model.AgentInstructionItem
import ai.duagenai.design.core.model.AgentTriggerItem
import ai.duagenai.design.core.data.AgentsRepository
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.data.ArtifactsUiState
import ai.duagenai.design.core.data.ChatTranscriptStore
import ai.duagenai.design.core.data.ConversationsRepository
import ai.duagenai.design.core.data.OFFICIAL_AGENT_ID
import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.core.data.WriteResult
import ai.duagenai.design.core.data.isOfficialAgentId
import ai.duagenai.design.feature.agentprofile.ui.AgentWorkspaceDestination
import ai.duagenai.design.feature.agentprofile.ui.DuaAgentProfileScreen
import ai.duagenai.design.feature.agentprofile.ui.DuaAgentSettingsScreen
import ai.duagenai.design.feature.agentprofile.ui.DuaAgentWorkspaceScreen
import ai.duagenai.design.feature.agentprofile.ui.isUserMadeAgent
import ai.duagenai.design.feature.agents.ui.AgentsViewModel
import ai.duagenai.design.feature.artifacts.ui.ArtifactsViewModel
import ai.duagenai.design.feature.home.ui.HomeViewModel
import ai.duagenai.design.feature.settings.ui.SettingsViewModel
import ai.duagenai.design.nav.DuaNavKey
import ai.duagenai.design.nav.DuaNavigator
import ai.duagenai.design.nav.SettingsSections
import ai.duagenai.design.nav.WorkspaceTabs
import ai.duagenai.design.core.common.isOfficialAgentThread
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Registers the agentProfile entries (moved unchanged from AgentEntries.kt). */
internal fun EntryProviderScope<NavKey>.agentProfileEntries(
    navigator: DuaNavigator,
    scope: CoroutineScope,
    transcriptStore: ChatTranscriptStore,
    homeViewModel: HomeViewModel,
    agentsViewModel: AgentsViewModel,
    artifactsViewModel: ArtifactsViewModel,
    settingsViewModel: SettingsViewModel,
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

        var instructions by remember(resolvedAgentId) { mutableStateOf<List<AgentInstructionItem>>(emptyList()) }
        var instructionsLoading by remember(resolvedAgentId) { mutableStateOf(true) }
        var instructionsError by remember(resolvedAgentId) { mutableStateOf<String?>(null) }
        var instructionsAttempt by remember(resolvedAgentId) { mutableIntStateOf(0) }

        var triggers by remember(resolvedAgentId) { mutableStateOf<List<AgentTriggerItem>>(emptyList()) }
        var triggersLoading by remember(resolvedAgentId) { mutableStateOf(true) }
        var triggersError by remember(resolvedAgentId) { mutableStateOf<String?>(null) }
        var triggersAttempt by remember(resolvedAgentId) { mutableIntStateOf(0) }

        var runningTriggerId by remember(resolvedAgentId) { mutableStateOf<String?>(null) }
        var triggerNotice by remember(resolvedAgentId) { mutableStateOf<String?>(null) }

        LaunchedEffect(resolvedAgentId, agentsRepository, instructionsAttempt) {
            instructionsLoading = true
            instructionsError = null
            try {
                instructions = agentsRepository.fetchInstructions(resolvedAgentId)
                instructionsLoading = false
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                instructionsLoading = false
                instructionsError = (e as? ApiError)?.userMessage?.takeIf { it.isNotBlank() } ?: instructionsLoadFailed
            }
        }

        LaunchedEffect(resolvedAgentId, agentsRepository, triggersAttempt) {
            triggersLoading = true
            triggersError = null
            try {
                triggers = agentsRepository.fetchTriggers(resolvedAgentId)
                triggersLoading = false
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                triggersLoading = false
                triggersError = (e as? ApiError)?.userMessage?.takeIf { it.isNotBlank() } ?: triggersLoadFailed
            }
        }

        DuaAgentProfileScreen(
            agentId = id,
            agentName = name,
            onBack = navigator::popBack,
            onOpenWorkspace = { navigator.navigate(DuaNavKey.AgentWorkspace(id, name, WorkspaceTabs.HUB)) },
            onOpenOverview = { navigator.navigate(DuaNavKey.AgentWorkspace(id, name, WorkspaceTabs.OVERVIEW)) },
            onOpenVoiceCall = { navigator.navigate(DuaNavKey.VoiceLive) },
            muted = id in settingsState.mutedAgents,
            onMutedChange = { on -> settingsViewModel.setAgentMuted(id, on) },
            pinned = id in settingsState.pinnedAgents,
            onPinnedChange = { on -> settingsViewModel.setAgentPinned(id, on) },
            skillsList = remoteSkills.orEmpty().filter { it.enabled },
            instructionsList = instructions,
            instructionsLoading = instructionsLoading,
            instructionsError = instructionsError,
            onRetryInstructions = { instructionsAttempt++ },
            triggersList = triggers,
            triggersLoading = triggersLoading,
            triggersError = triggersError,
            onRetryTriggers = { triggersAttempt++ },
            onRunTrigger = { triggerId ->
                if (runningTriggerId == null) {
                    runningTriggerId = triggerId
                    scope.launch {
                        try {
                            agentsRepository.runTrigger(resolvedAgentId, triggerId)
                            runCatching { agentsRepository.fetchTriggers(resolvedAgentId) }
                                .onSuccess { triggers = it }
                            triggerNotice = triggerRunSuccess
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            triggerNotice = triggerRunFailed
                        } finally {
                            runningTriggerId = null
                        }
                    }
                }
            },
            runningTriggerId = runningTriggerId,
            triggerNotice = triggerNotice,
            onConsumeTriggerNotice = { triggerNotice = null },
            replyLanguage = settingsState.replyLanguage,
            onReplyLanguageChange = if (isOfficialAgentId(id)) settingsViewModel::setReplyLanguage else null,
            onAddSkill = { navigator.navigate(DuaNavKey.SettingsSection(SettingsSections.SKILLS)) },
            onClearHistory = {
                transcriptStore.clear(id)
                if (TokenStore.token != null) {
                    scope.launch {
                        runCatching {
                            val list = conversationsRepository.filter(null)
                            val matching = list.filter { conv ->
                                if (isOfficialAgentId(id)) {
                                    isOfficialAgentId(conv.agentId)
                                } else {
                                    conv.agentId == id
                                }
                            }
                            matching.forEach { conv ->
                                conversationsRepository.clearMessages(conv.id)
                                transcriptStore.clear(conv.id)
                                transcriptStore.clear("dua-${conv.id}")
                            }
                        }
                    }
                }
            },
            canDelete = !isOfficialAgentThread(id) &&
                (matchedAgent?.let { !it.isOfficial && !isOfficialAgentId(it.id) && it.editable } ?: isUserMadeAgent(id)),
            avatar = matchedAgent?.avatar,
            canEditLook = matchedAgent?.editable == true,
            onOpenSettings = { navigator.navigate(DuaNavKey.AgentSettings(id, name)) },
            onDelete = {
                scope.launch { agentsRepository.delete(id) }
                transcriptStore.clear(id)
                settingsViewModel.forgetAgent(id)
                navigator.popToHome()
            },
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
        val filteredArtifacts = remember(artifactsLoad, owner) {
            (artifactsLoad as? ArtifactsUiState.Loaded)?.artifacts?.filter { it.agentId == owner }
        }
        // Only this agent's own chats, on the hub and on Overview.
        val ownConversations = remember(homeState.conversations, owner) {
            homeState.conversations.filter { it.agentId == owner }
        }
        DuaAgentWorkspaceScreen(
            conversations = ownConversations,
            onOpenConversation = { chatId, title -> navigator.openChat(chatId, title) },
            agentId = id,
            agentName = name,
            tab = key.tab,
            onBack = navigator::popBack,
            onOpenSettings = if (agent?.editable == true) {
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
                    AgentWorkspaceDestination.Overview ->
                        navigator.navigate(DuaNavKey.AgentWorkspace(id, name, WorkspaceTabs.OVERVIEW))
                    AgentWorkspaceDestination.Artifacts ->
                        navigator.navigate(DuaNavKey.AgentWorkspace(id, name, WorkspaceTabs.ARTIFACTS))
                    AgentWorkspaceDestination.NextActions ->
                        navigator.navigate(DuaNavKey.NextActions(id, name))
                }
            },
        )
    }
    entry<DuaNavKey.AgentSettings> { key ->
        val agentsState by agentsViewModel.uiState.collectAsStateWithLifecycle()
        val owner = if (isOfficialAgentThread(key.agentId)) OFFICIAL_AGENT_ID else key.agentId
        val agent = agentsState.agents.firstOrNull { it.id == key.agentId || it.id == owner }
        DuaAgentSettingsScreen(
            agentId = key.agentId,
            agentName = agent?.name ?: key.name,
            description = agent?.description.orEmpty(),
            avatar = agent?.avatar,
            onBack = navigator::popBack,
            onSave = { name, description, avatar ->
                agent != null &&
                    agentsRepository.update(agent.copy(name = name, description = description, avatar = avatar ?: agent.avatar)) is WriteResult.Success
            },
        )
    }
}
