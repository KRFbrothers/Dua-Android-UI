package ai.duagenai.design.feature.chat.navigation

import ai.duagenai.design.R
import ai.duagenai.design.core.data.ChatChannelsRepository
import ai.duagenai.design.core.data.ChatTranscriptStore
import ai.duagenai.design.core.ui.ChannelInfoSheet
import ai.duagenai.design.core.ui.ChannelRulesState
import ai.duagenai.design.core.data.isNewDuaChatId
import ai.duagenai.design.core.data.ConversationsRepository
import ai.duagenai.design.core.data.ConversationsUiState
import ai.duagenai.design.core.data.SkillsRepository
import ai.duagenai.design.core.data.isOfficialAgentId
import ai.duagenai.design.feature.agentprofile.ui.isAgentChatId
import ai.duagenai.design.feature.agentprofile.ui.isGroupChatId
import ai.duagenai.design.feature.agents.ui.AgentsTab
import ai.duagenai.design.core.data.SpaceSavedEvent
import ai.duagenai.design.feature.agents.ui.AgentsViewModel
import ai.duagenai.design.feature.artifacts.ui.ArtifactsViewModel
import ai.duagenai.design.feature.chat.ui.ChatRoute
import ai.duagenai.design.feature.chat.ui.LocalOpenChannel
import ai.duagenai.design.feature.home.ui.HomeTab
import ai.duagenai.design.feature.home.ui.HomeViewModel
import ai.duagenai.design.feature.settings.ui.SettingsViewModel
import ai.duagenai.design.nav.DuaNavKey
import ai.duagenai.design.nav.DuaNavigator
import ai.duagenai.design.nav.WorkspaceTabs
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Registers the chat entries (moved unchanged from AgentEntries.kt). */
internal fun EntryProviderScope<NavKey>.chatEntries(
    navigator: DuaNavigator,
    scope: CoroutineScope,
    enabledSkillsState: MutableState<String>,
    mcpEnabledState: MutableState<String>,
    transcriptStore: ChatTranscriptStore,
    homeViewModel: HomeViewModel,
    agentsViewModel: AgentsViewModel,
    settingsViewModel: SettingsViewModel,
    artifactsViewModel: ArtifactsViewModel,
    conversationsRepository: ConversationsRepository,
    skillsRepository: SkillsRepository,
    chatChannelsRepository: ChatChannelsRepository,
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
        // A channel chat (`dua-<conversation id>` of one of the owner's channels): the name pill opens Channel info.
        val chatChannels by chatChannelsRepository.channels.collectAsStateWithLifecycle()
        val channel = chatChannels.firstOrNull { "dua-${it.id}" == chatId }
        var channelInfoOpen by remember(chatId) { mutableStateOf(false) }
        var channelRules by remember(chatId) { mutableStateOf<ChannelRulesState>(ChannelRulesState.Loading) }
        var ruleDeleteFailed by remember(chatId) { mutableStateOf(false) }
        fun loadChannelRules(id: String) {
            channelRules = ChannelRulesState.Loading
            scope.launch {
                channelRules = chatChannelsRepository.rules(id)?.let { ChannelRulesState.Loaded(it) }
                    ?: ChannelRulesState.Failed
            }
        }
        // "Open in <channel>" (`dua://channel/<id>` in an Everything reply) opens only a channel the owner has.
        val openChannel: (String) -> Unit = { id ->
            chatChannels.firstOrNull { it.id == id }?.let { target ->
                if ("dua-${target.id}" != chatId) navigator.openChat(chatId = "dua-${target.id}", title = target.title)
            }
        }
        CompositionLocalProvider(LocalOpenChannel provides openChannel) {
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
            onOpenAgentProfile = when {
                channel != null -> {
                    {
                        ruleDeleteFailed = false
                        channelInfoOpen = true
                        loadChannelRules(channel.id)
                    }
                }
                isAgentChatId(chatId) || remoteAgents.any { it.id == chatId } -> {
                    { navigator.navigate(DuaNavKey.AgentProfile(chatId, shownTitle)) }
                }
                else -> null
            },
            // A channel is a Dua AI conversation, so its 3-dot opens Dua AI's workspace.
            onOpenWorkspace = if (channel != null) {
                { navigator.navigate(DuaNavKey.AgentWorkspace(tab = WorkspaceTabs.HUB)) }
            } else {
                { navigator.navigate(DuaNavKey.AgentWorkspace(chatId, shownTitle, WorkspaceTabs.HUB)) }
            },
            replyLanguage = settingsState.replyLanguage,
            onOpenCreate = { kind -> navigator.navigate(DuaNavKey.Create(kind)) },
            onOpenVoiceLive = { navigator.navigate(DuaNavKey.VoiceLive) },
            onOpenAutomations = {
                agentsViewModel.selectTab(AgentsTab.Automations)
                navigator.navigateToTab(HomeTab.Managed)
            },
            // The agent catalog was removed (owner, 19 Dec 2026, Dua-Duet audit): Explore more
            // opens the Agents tab.
            onOpenAgentCatalog = {
                agentsViewModel.selectTab(AgentsTab.Agents)
                navigator.navigateToTab(HomeTab.Managed)
            },
            mentionAgents = remoteAgents.filterNot { it.isOfficial || isOfficialAgentId(it.id) },
            skillsRepository = skillsRepository,
            onOpenSkillLibrary = { navigator.navigate(DuaNavKey.SkillLibrary()) },
            highlightText = key.highlightText,
            onOpenTasks = { navigator.navigate(DuaNavKey.Tasks) },
            onOpenSpaceSave = { saved ->
                if (saved.target == SpaceSavedEvent.Target.Artifact) {
                    artifactsViewModel.requestOpenArtifact(saved.id)
                    navigator.openArtifacts()
                } else {
                    navigator.navigate(DuaNavKey.Memory, singleTop = true)
                }
            },
        )
        }
        if (channel != null && channelInfoOpen) {
            ChannelInfoSheet(
                channel = channel,
                rules = channelRules,
                deleteFailed = ruleDeleteFailed,
                onDeleteRule = { rule ->
                    val before = channelRules
                    ruleDeleteFailed = false
                    (before as? ChannelRulesState.Loaded)?.let { loaded ->
                        channelRules = ChannelRulesState.Loaded(loaded.rules - rule)
                    }
                    scope.launch {
                        if (!chatChannelsRepository.deleteRule(channel.id, rule.id)) {
                            channelRules = before
                            ruleDeleteFailed = true
                        }
                    }
                },
                onRetry = { loadChannelRules(channel.id) },
                onDismiss = { channelInfoOpen = false },
            )
        }
    }
}
