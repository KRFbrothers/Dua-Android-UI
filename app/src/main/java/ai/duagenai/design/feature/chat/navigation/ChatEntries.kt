package ai.duagenai.design.feature.chat.navigation

import ai.duagenai.design.R
import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.core.common.AGENT_CHAT_PREFIX
import ai.duagenai.design.core.common.DuaFeatures
import ai.duagenai.design.core.common.isAgentChatId
import ai.duagenai.design.core.common.isGroupChatId
import ai.duagenai.design.core.data.ChatChannel
import ai.duagenai.design.core.data.ChatChannelsRepository
import ai.duagenai.design.core.data.ChatTranscriptStore
import ai.duagenai.design.core.data.ConversationsRepository
import ai.duagenai.design.core.data.ConversationsUiState
import ai.duagenai.design.core.data.OFFICIAL_AGENT_ID
import ai.duagenai.design.core.data.SkillsRepository
import ai.duagenai.design.core.data.SpaceSavedEvent
import ai.duagenai.design.core.data.TaskAttention
import ai.duagenai.design.core.data.TaskOpenRequest
import ai.duagenai.design.core.data.isNewDuaChatId
import ai.duagenai.design.core.data.isOfficialAgentId
import ai.duagenai.design.core.data.serverConversationId
import ai.duagenai.design.core.model.AgentsTab
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.model.EngineRuntime
import ai.duagenai.design.core.model.HomeTab
import ai.duagenai.design.core.model.NextActionDue
import ai.duagenai.design.core.model.ReadingMode
import ai.duagenai.design.core.model.nextActionsFromMemoryBody
import ai.duagenai.design.core.ui.ChannelDelete
import ai.duagenai.design.core.ui.ChannelDeleteStep
import ai.duagenai.design.core.ui.ChannelInfoSheet
import ai.duagenai.design.core.ui.ChannelRulesState
import ai.duagenai.design.core.ui.LocalOpenChannel
import ai.duagenai.design.core.ui.LocalThreadAgent
import ai.duagenai.design.core.ui.SharedAgents
import ai.duagenai.design.core.ui.SharedArtifacts
import ai.duagenai.design.core.ui.SharedConversations
import ai.duagenai.design.core.ui.SharedMemory
import ai.duagenai.design.core.ui.SharedSettings
import ai.duagenai.design.core.ui.channelArtifacts
import ai.duagenai.design.feature.chat.ui.ChatRoute
import ai.duagenai.design.feature.chat.ui.ChatSessions
import ai.duagenai.design.feature.chat.ui.ruleSuggestions
import ai.duagenai.design.nav.DuaNavKey
import ai.duagenai.design.nav.DuaNavigator
import ai.duagenai.design.nav.WorkspaceTabs
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Registers the chat pushed on top of another screen. [thread] draws it ([ChatThread]). */
internal fun EntryProviderScope<NavKey>.chatEntries(thread: @Composable (DuaNavKey.Chat) -> Unit) {
    entry<DuaNavKey.Chat> { key -> thread(key) }
}

/** One chat with its Channel info: a pushed [DuaNavKey.Chat], or the Everything chat on the main screen. */
@Composable
internal fun ChatThread(
    key: DuaNavKey.Chat,
    navigator: DuaNavigator,
    scope: CoroutineScope,
    enabledSkillsState: MutableState<String>,
    transcriptStore: ChatTranscriptStore,
    chatSessions: ChatSessions,
    homeViewModel: SharedConversations,
    agentsViewModel: SharedAgents,
    settingsViewModel: SharedSettings,
    artifactsViewModel: SharedArtifacts,
    memoryViewModel: SharedMemory,
    conversationsRepository: ConversationsRepository,
    skillsRepository: SkillsRepository,
    chatChannelsRepository: ChatChannelsRepository,
    /** Goes to the main screen, for a link to the Everything channel. */
    onOpenMainChat: () -> Unit,
    openSignIn: () -> Unit,
    /** Keeps the thread's [ChatViewModel] warm when left idle (primary Everything chat only). */
    retainWhenIdle: Boolean = false,
    /** Null reads the session; a test that has no server says so itself. */
    signedInOverride: Boolean? = null,
    /** A channel's own tasks on its Channel info; the nav host gives it from `feature/tasks`. */
    channelTasks: (@Composable (ChatChannel, onOpenTask: (DuaTask) -> Unit) -> Unit)? = null,
) {
    val chatId = rememberSaveable(key.chatId) { chatSessions.liveChatId(key.chatId) }
    val keyTitle = key.title.ifBlank { stringResource(R.string.chat_default_title) }
    val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()
    val conversationsState = homeState.conversationsState
    val agentsState by agentsViewModel.uiState.collectAsStateWithLifecycle()
    val remoteAgents = agentsState.agents
    val remoteSkills = agentsState.skills
    val settingsState by settingsViewModel.uiState.collectAsStateWithLifecycle()
    val enabledSkillsRaw = enabledSkillsState.value
    val enabledSkills =
        remember(remoteSkills, enabledSkillsRaw) {
            remoteSkills?.filter { it.enabled }?.map { it.id }
                ?: enabledSkillsRaw.split(',').filter { it.isNotEmpty() }
        }
    val enabledSkillIds = remember(enabledSkills) { enabledSkills.toSet() }
    val mentionAgents =
        remember(remoteAgents) {
            remoteAgents.filterNot { it.isOfficial || isOfficialAgentId(it.id) }
        }
    val onOpenSpaceSave: (SpaceSavedEvent) -> Unit =
        remember(artifactsViewModel, memoryViewModel, navigator) {
            { saved ->
                if (saved.target == SpaceSavedEvent.Target.Artifact) {
                    artifactsViewModel.requestOpenArtifact(saved.id)
                    navigator.openArtifacts()
                } else {
                    if (saved.id.isNotBlank()) memoryViewModel.openPage(saved.id)
                    navigator.navigate(DuaNavKey.Memory, singleTop = true)
                }
            }
        }
    // A channel chat (`dua-<conversation id>` of one of the owner's channels): the name pill opens Channel info.
    val chatChannels by chatChannelsRepository.channels.collectAsStateWithLifecycle()
    val channel = chatChannels.firstOrNull { "dua-${it.id}" == chatId }
    // A channel chat is always titled with the channel's name (a notification tap only knows its id).
    val shownTitle = channel?.title ?: keyTitle
    var channelInfoOpen by rememberSaveable(chatId) { mutableStateOf(false) }
    // A channel's page stays open under the task it opened, so Back from the task returns to it.
    val channelInfoShown = channel != null && channelInfoOpen && navigator.currentKey != DuaNavKey.Tasks
    var channelRules by remember(chatId) { mutableStateOf<ChannelRulesState>(ChannelRulesState.Loading) }
    var ruleDeleteFailed by remember(chatId) { mutableStateOf(false) }
    var channelDeleteStep by remember(chatId) { mutableStateOf<ChannelDeleteStep?>(null) }

    fun loadChannelRules(id: String) {
        channelRules = ChannelRulesState.Loading
        scope.launch {
            channelRules = chatChannelsRepository.rules(id)?.let { ChannelRulesState.Loaded(it) }
                ?: ChannelRulesState.Failed
        }
    }
    val currentOnOpenMainChat by rememberUpdatedState(onOpenMainChat)
    // "Open in <channel>" (`dua://channel/<id>` in an Everything reply) opens only a channel the owner has.
    val openChannel: (String) -> Unit =
        remember(chatId, chatChannelsRepository, navigator) {
            { id ->
                chatChannelsRepository.channels.value.firstOrNull { it.id == id }?.let { target ->
                    when {
                        "dua-${target.id}" == chatId -> Unit
                        target.everything -> currentOnOpenMainChat()
                        else -> navigator.openChat(chatId = "dua-${target.id}", title = target.title)
                    }
                }
            }
        }
    val isAgentThread = chatId.startsWith(AGENT_CHAT_PREFIX)
    val conversationAgentId =
        (conversationsState as? ConversationsUiState.Loaded)
            ?.conversations
            ?.firstOrNull { it.id == chatId || (isAgentThread && it.id == serverConversationId(chatId)) }
            ?.agentId
            // A new chat with an agent: the list does not know it yet.
            ?: key.agentId.takeIf { isAgentThread }
    // An agent the owner made shows its own face and name here; Dua AI's chats keep the Dua mark.
    val threadAgent =
        remoteAgents
            .firstOrNull { it.id == chatId || it.id == conversationAgentId }
            ?.takeUnless { it.isOfficial || isOfficialAgentId(it.id) }
    // A new Dua thread from Dua home is a Dua AI chat
    // from its first message, before the list knows its agent.
    val isDuaAiConversation = isNewDuaChatId(chatId) || isOfficialAgentId(conversationAgentId)
    // Rule-based suggestions for an empty Dua AI chat, from tasks and Next Actions already loaded: no model call.
    val ruleTasks by TaskAttention.tasks.collectAsStateWithLifecycle()
    val memoryState by memoryViewModel.uiState.collectAsStateWithLifecycle()
    val nextActionsBody = memoryState.nextActionsPage?.body.orEmpty()
    val emptyChatSuggestions =
        remember(isDuaAiConversation, ruleTasks, nextActionsBody) {
            if (!DuaFeatures.ruleSuggestions || !isDuaAiConversation) {
                emptyList()
            } else {
                val todayActions =
                    nextActionsFromMemoryBody(nextActionsBody)
                        .filter { it.due == NextActionDue.Today && !it.done }
                        .map { it.title }
                ruleSuggestions(ruleTasks, todayActions)
            }
        }
    val signedIn = TokenStore.session.collectAsStateWithLifecycle().value != null
    CompositionLocalProvider(LocalOpenChannel provides openChannel, LocalThreadAgent provides threadAgent) {
        ChatRoute(
            chatId = chatId,
            initialMessage = key.initialMessage?.ifBlank { null },
            isNewThread = key.isNew,
            agentId = conversationAgentId,
            onConversationSaved = { scope.launch { conversationsRepository.refresh() } },
            isDuaAiConversation = isDuaAiConversation,
            ruleSuggestions = emptyChatSuggestions,
            welcomeChannel = channel?.takeUnless { it.everything },
            chatTitle = shownTitle,
            isGroup = isGroupChatId(chatId),
            onBack = navigator::popBack,
            enabledSkillIds = enabledSkillIds,
            onToggleSkill = { id ->
                val match = remoteSkills?.firstOrNull { it.id == id }
                if (match != null) {
                    scope.launch { skillsRepository.setEnabled(match, !match.enabled) }
                } else {
                    val next = if (id in enabledSkills) enabledSkills - id else enabledSkills + id
                    enabledSkillsState.value = next.joinToString(",")
                }
            },
            dynamicSkills = remoteSkills,
            transcriptStore = transcriptStore,
            chatSessions = chatSessions,
            retainWhenIdle = retainWhenIdle,
            onOpenAgentProfile =
                when {
                    channel != null -> {
                        {
                            ruleDeleteFailed = false
                            channelInfoOpen = true
                        }
                    }

                    threadAgent != null -> {
                        { navigator.navigate(DuaNavKey.AgentProfile(threadAgent.id, threadAgent.name)) }
                    }

                    isAgentChatId(chatId) || remoteAgents.any { it.id == chatId } -> {
                        { navigator.navigate(DuaNavKey.AgentProfile(chatId, shownTitle)) }
                    }

                    else -> {
                        null
                    }
                },
            // A channel is a Dua AI conversation, so its 3-dot opens Dua AI's workspace.
            onOpenWorkspace =
                if (channel != null) {
                    { navigator.navigate(DuaNavKey.AgentWorkspace(tab = WorkspaceTabs.HUB)) }
                } else {
                    {
                        navigator.navigate(
                            DuaNavKey.AgentWorkspace(
                                agentId = threadAgent?.id ?: chatId,
                                name = threadAgent?.name ?: shownTitle,
                                tab = WorkspaceTabs.HUB,
                            ),
                        )
                    }
                },
            replyLanguage = settingsState.replyLanguage,
            readingMode = settingsState.readingMode,
            onSelectReadingMode = settingsViewModel::setReadingMode,
            autoAgent = settingsState.autoAgent,
            agentDefaultEngineRuntime =
                settingsState.agentEngineRuntimes[
                    if (isDuaAiConversation) OFFICIAL_AGENT_ID else (threadAgent?.id ?: chatId),
                ] ?: EngineRuntime.AUTO,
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
            mentionAgents = mentionAgents,
            skillsRepository = skillsRepository,
            highlightText = key.highlightText,
            onOpenTasks = { navigator.navigate(DuaNavKey.Tasks) },
            onOpenSpaceSave = onOpenSpaceSave,
            onSignIn = openSignIn.takeUnless { signedInOverride ?: signedIn },
        )
    }
    // Signed in, Channel info also lists the channel's schedules (Dua AI triggers with its conversation).
    LaunchedEffect(channelInfoShown, signedIn) {
        if (channelInfoShown && signedIn) agentsViewModel.ensureSchedulesLoaded()
    }
    LaunchedEffect(channelInfoShown, channel?.id) {
        if (channelInfoShown) channel?.let { loadChannelRules(it.id) }
    }
    if (channel != null && channelInfoShown) {
        val channelSchedules =
            agentsState.allTriggers?.filter { it.conversationId == channel.id }
                ?: if (agentsState.allTriggersError != null) emptyList() else null
        val liveTasks by TaskAttention.tasks.collectAsStateWithLifecycle()
        val artifactsState by artifactsViewModel.uiState.collectAsStateWithLifecycle()
        // Everything's sheet is on the main screen, where the dock also leads back, so it closes.
        val openTasks = {
            channelInfoOpen = !channel.everything
            navigator.navigate(DuaNavKey.Tasks)
        }
        val openTask: (DuaTask) -> Unit = { task ->
            TaskOpenRequest.request(task.id)
            openTasks()
        }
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
            schedules = channelSchedules,
            onManageSchedules =
                if (signedIn) {
                    {
                        channelInfoOpen = false
                        agentsViewModel.openScheduleForChannel(channel.id, channel.title)
                        navigator.navigate(DuaNavKey.Schedule)
                    }
                } else {
                    null
                },
            // Everything lists every task; a channel lists its own.
            tasks = liveTasks.takeIf { channel.everything },
            channelTasks =
                if (channelTasks != null && signedIn && !channel.everything) {
                    { channelTasks(channel, openTask) }
                } else {
                    null
                },
            artifacts = channelArtifacts(channel, artifactsState.artifacts),
            onOpenSearch = {
                channelInfoOpen = false
                navigator.navigate(DuaNavKey.Search)
            },
            onOpenTasks = openTasks,
            onOpenTask = openTask,
            delete =
                ChannelDelete(
                    step = channelDeleteStep,
                    runningSchedules =
                        agentsState.allTriggers?.count { it.conversationId == channel.id && it.enabled },
                    onAsk = { channelDeleteStep = ChannelDeleteStep.Ask },
                    onCancel = { channelDeleteStep = null },
                    onConfirm = {
                        channelDeleteStep = ChannelDeleteStep.Deleting
                        scope.launch {
                            if (chatChannelsRepository.delete(channel.id)) {
                                channelDeleteStep = null
                                channelInfoOpen = false
                                // Leave first: this chat no longer exists. Clearing it also ends its work.
                                currentOnOpenMainChat()
                                transcriptStore.clear(chatId)
                                conversationsRepository.refresh()
                            } else {
                                channelDeleteStep = ChannelDeleteStep.Failed
                            }
                        }
                    },
                ).takeIf { (signedInOverride ?: signedIn) && !channel.everything },
            // "See all" opens every canvas, so only Everything offers it; a channel lists all of its own.
            onOpenArtifacts =
                if (channel.everything) {
                    {
                        channelInfoOpen = false
                        navigator.openArtifacts()
                    }
                } else {
                    null
                },
            onOpenArtifact = { artifact ->
                channelInfoOpen = false
                artifactsViewModel.requestOpenArtifact(artifact.id)
                navigator.openArtifacts()
            },
        )
    }
}
