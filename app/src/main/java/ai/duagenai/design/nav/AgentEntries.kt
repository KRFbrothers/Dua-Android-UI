package ai.duagenai.design.nav

import ai.duagenai.design.R
import ai.duagenai.design.data.AgentsRepository
import ai.duagenai.design.data.ChatTranscriptStore
import ai.duagenai.design.data.ConversationsRepository
import ai.duagenai.design.data.ConversationsUiState
import ai.duagenai.design.data.SkillsRepository
import ai.duagenai.design.data.TokenStore
import ai.duagenai.design.data.isNewDuaChatId
import ai.duagenai.design.data.isOfficialAgentId
import ai.duagenai.design.feature.agents.ui.AgentsTab
import ai.duagenai.design.feature.agents.ui.AgentsViewModel
import ai.duagenai.design.feature.artifacts.ui.ArtifactsViewModel
import ai.duagenai.design.feature.chat.ChatRoute
import ai.duagenai.design.feature.home.ui.HomeViewModel
import ai.duagenai.design.feature.settings.ui.SettingsViewModel
import ai.duagenai.design.feature.voice.VoiceLiveRoute
import ai.duagenai.design.feature.home.ui.HomeTab
import ai.duagenai.design.feature.agentprofile.ui.isAgentChatId
import ai.duagenai.design.feature.agentprofile.ui.isGroupChatId
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Registers chat, voice live, skills, agent creation/catalog, and all agent
 * profile / workspace / collaboration entries.
 *
 * Reactive flows and [MutableState] holders are read inside each `entry<...>`
 * composable so mutations recompose the destination without re-creating entries.
 */
internal fun EntryProviderScope<NavKey>.agentEntries(
    navigator: DuaNavigator,
    scope: CoroutineScope,
    agentTeamDefaultTitle: String,
    enabledSkillsState: MutableState<String>,
    mcpEnabledState: MutableState<String>,
    transcriptStore: ChatTranscriptStore,
    homeViewModel: HomeViewModel,
    agentsViewModel: AgentsViewModel,
    artifactsViewModel: ArtifactsViewModel,
    settingsViewModel: SettingsViewModel,
    agentsRepository: AgentsRepository,
    conversationsRepository: ConversationsRepository,
    skillsRepository: SkillsRepository,
) {
    entry<DuaNavKey.Chat> { key ->
        val chatId = key.chatId
        val shownTitle = key.title.ifBlank { stringResource(R.string.chat_default_title) }
        val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()
        val conversationsState = homeState.conversationsState
        val agentsState by agentsViewModel.uiState.collectAsStateWithLifecycle()
        val remoteAgents = agentsState.agents
        val remoteSkills = agentsState.skills
        val settingsState by settingsViewModel.uiState.collectAsStateWithLifecycle()
        val enabledSkills = remoteSkills?.filter { it.enabled }?.map { it.id }
            ?: enabledSkillsState.value.split(',').filter { it.isNotEmpty() }
        val mcpEnabled = mcpEnabledState.value == "1"
        ChatRoute(
            chatId = chatId,
            initialMessage = key.initialMessage?.ifBlank { null },
            onConversationSaved = { scope.launch { conversationsRepository.refresh() } },
            // A new Dua thread from Dua home is a Dua AI chat
            // from its first message, before the list knows its agent.
            isDuaAiConversation = isNewDuaChatId(chatId) || isOfficialAgentId(
                (conversationsState as? ConversationsUiState.Loaded)
                    ?.conversations?.firstOrNull { it.id == chatId }?.agentId,
            ),
            chatTitle = shownTitle,
            isGroup = isGroupChatId(chatId),
            onBack = navigator::popBack,
            enabledSkillIds = enabledSkills.toSet(),
            onToggleSkill = { id ->
                val match = remoteSkills?.firstOrNull { it.id == id }
                if (match != null) {
                    scope.launch { skillsRepository.setEnabled(match, !match.enabled) }
                } else {
                    val next = if (id in enabledSkills) enabledSkills - id else enabledSkills + id
                    enabledSkillsState.value = next.joinToString(",")
                }
            },
            mcpEnabled = mcpEnabled,
            onToggleMcp = { mcpEnabledState.value = if (it) "1" else "0" },
            dynamicSkills = remoteSkills,
            transcriptStore = transcriptStore,
            onOpenAgentProfile = if (isAgentChatId(chatId) || remoteAgents.any { it.id == chatId }) {
                { navigator.navigate(DuaNavKey.AgentProfile(chatId, shownTitle)) }
            } else {
                null
            },
            onOpenWorkspace = { navigator.navigate(DuaNavKey.AgentWorkspace(chatId, shownTitle, WorkspaceTabs.HUB)) },
            replyLanguage = settingsState.replyLanguage,
            onOpenCreate = { kind -> navigator.navigate(DuaNavKey.Create(kind)) },
            onOpenVoiceLive = { navigator.navigate(DuaNavKey.VoiceLive) },
            onOpenAutomations = {
                agentsViewModel.selectTab(AgentsTab.Automations)
                navigator.navigateToTab(HomeTab.Managed)
            },
            onOpenAgentCatalog = { navigator.navigate(DuaNavKey.AgentCatalog) },
            mentionAgents = remoteAgents.filterNot { it.isOfficial || isOfficialAgentId(it.id) },
            skillsRepository = skillsRepository,
            onOpenSkillLibrary = { navigator.navigate(DuaNavKey.SkillLibrary()) },
            highlightText = key.highlightText,
            onOpenTasks = { navigator.navigate(DuaNavKey.Tasks) },
        )
    }

    entry<DuaNavKey.VoiceLive> {
        val sessionToken by TokenStore.session.collectAsStateWithLifecycle()
        val settingsState by settingsViewModel.uiState.collectAsStateWithLifecycle()
        VoiceLiveRoute(
            onBack = navigator::popBack,
            signedIn = sessionToken != null,
            userName = settingsState.profileName,
        )
    }

    // The Meeting notes screen was deleted. The key and entry stay so a saved back
    // stack that holds MeetingNotes still resolves; it just goes straight back.
    entry<DuaNavKey.MeetingNotes> {
        LaunchedEffect(Unit) { navigator.popBack() }
    }

    // The Computers screen was deleted. The key and entry stay so a saved back
    // stack that holds Computers still resolves; it just goes straight back.
    entry<DuaNavKey.Computers> {
        LaunchedEffect(Unit) { navigator.popBack() }
    }
}
