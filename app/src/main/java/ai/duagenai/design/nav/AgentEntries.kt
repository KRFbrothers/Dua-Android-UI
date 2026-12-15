package ai.duagenai.design.nav

import ai.duagenai.design.duaavatar.agentShapeKey
import ai.duagenai.design.duaavatar.parseProfileLook
import ai.duagenai.design.R
import ai.duagenai.design.core.ui.DuaFeatures
import ai.duagenai.design.core.ui.rememberUrlOpener
import ai.duagenai.design.duaavatar.AgentSilhouette
import ai.duagenai.design.duaavatar.AgentSwatch
import ai.duagenai.design.screens.CreateAgentScreen
import ai.duagenai.design.data.AGENT_KIND_PERSONAL
import ai.duagenai.design.data.AGENT_KIND_TEAM
import ai.duagenai.design.data.AgentItem
import ai.duagenai.design.data.AgentsRepository
import ai.duagenai.design.data.ArtifactsUiState
import ai.duagenai.design.data.ChatTranscriptStore
import ai.duagenai.design.data.ConversationItem
import ai.duagenai.design.data.ConversationsRepository
import ai.duagenai.design.data.ConversationsUiState
import ai.duagenai.design.data.OFFICIAL_AGENT_ID
import ai.duagenai.design.data.RemoteFilesDataSource
import ai.duagenai.design.data.RemoteGroupsDataSource
import ai.duagenai.design.data.SkillsRepository
import ai.duagenai.design.data.TokenStore
import ai.duagenai.design.data.WriteResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ai.duagenai.design.data.canCreateTeamAgents
import ai.duagenai.design.data.isNewDuaChatId
import ai.duagenai.design.data.isOfficialAgentId
import ai.duagenai.design.feature.agents.AgentsTab
import ai.duagenai.design.feature.agents.AgentsViewModel
import ai.duagenai.design.feature.artifacts.ArtifactsViewModel
import ai.duagenai.design.feature.chat.ChatRoute
import ai.duagenai.design.feature.home.HomeViewModel
import ai.duagenai.design.feature.memory.MemoryViewModel
import ai.duagenai.design.feature.settings.SettingsViewModel
import ai.duagenai.design.feature.voice.VoiceLiveRoute
import ai.duagenai.design.screens.AgentCatalogScreen
import ai.duagenai.design.screens.AgentWorkspaceDestination
import ai.duagenai.design.screens.DuaAgentConnectAppScreen
import ai.duagenai.design.screens.DuaAgentNewGroupScreen
import ai.duagenai.design.screens.DuaAgentSettingsScreen
import ai.duagenai.design.screens.DuaAgentProfileScreen
import ai.duagenai.design.screens.DuaAgentWorkspaceScreen
import ai.duagenai.design.screens.FriendGroupScreen
import ai.duagenai.design.screens.GROUP_CHAT_PREFIX
import ai.duagenai.design.screens.HomeTab
import ai.duagenai.design.screens.MeetingNotesScreen
import ai.duagenai.design.screens.NextActionsScreen
import ai.duagenai.design.screens.SkillLibraryScreen
import ai.duagenai.design.screens.isAgentChatId
import ai.duagenai.design.screens.isGroupChatId
import ai.duagenai.design.screens.isOfficialAgentThread
import ai.duagenai.design.screens.isUserMadeAgent
import ai.duagenai.design.screens.madeAgentLine
import ai.duagenai.design.screens.meetingClock
import ai.duagenai.design.screens.meetingNoteFromTranscript
import ai.duagenai.design.screens.nextActionsFromMemoryBody
import ai.duagenai.design.screens.plusLine
import ai.duagenai.design.screens.sampleMeetingNote
import ai.duagenai.design.screens.sampleNextActions
import ai.duagenai.design.screens.withMadeAgentIds
import ai.duagenai.design.screens.withoutMadeAgent
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
    madeAgentsState: MutableState<String>,
    transcriptStore: ChatTranscriptStore,
    homeViewModel: HomeViewModel,
    agentsViewModel: AgentsViewModel,
    artifactsViewModel: ArtifactsViewModel,
    settingsViewModel: SettingsViewModel,
    memoryViewModel: MemoryViewModel? = null,
    agentsRepository: AgentsRepository,
    conversationsRepository: ConversationsRepository,
    skillsRepository: SkillsRepository,
    groupsDataSource: RemoteGroupsDataSource,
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
        val enabledSkills = enabledSkillsState.value.split(',').filter { it.isNotEmpty() }
        val mcpEnabled = mcpEnabledState.value == "1"
        val friendThread = (conversationsState as? ConversationsUiState.Loaded)
            ?.conversations?.firstOrNull { it.id == chatId }?.takeIf { it.isFriendGroup || it.isDm }
        if (friendThread != null) {
            FriendGroupScreen(
                conversationId = chatId,
                title = friendThread.title,
                dataSource = groupsDataSource,
                onBack = navigator::popBack,
                onLeft = {
                    scope.launch { conversationsRepository.refresh() }
                    navigator.popBack()
                },
                isDirectMessage = friendThread.isDm,
                onOpenDm = { dm ->
                    scope.launch { conversationsRepository.refresh() }
                    navigator.openChat(dm.id, dm.title)
                },
            )
        } else {
            ChatRoute(
                chatId = chatId,
                initialMessage = key.initialMessage?.ifBlank { null },
                onConversationSaved = { scope.launch { conversationsRepository.refresh() } },
                // A new Dua thread from Dua home or Discover is a Dua AI chat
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
                    val next = if (id in enabledSkills) enabledSkills - id else enabledSkills + id
                    enabledSkillsState.value = next.joinToString(",")
                },
                mcpEnabled = mcpEnabled,
                onToggleMcp = { mcpEnabledState.value = if (it) "1" else "0" },
                dynamicSkills = remoteSkills,
                transcriptStore = transcriptStore,
                onOpenAgentProfile = if (isAgentChatId(chatId)) {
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
                onOpenDiscover = {
                    if (DuaFeatures.discoverTab) {
                        navigator.navigateToTab(HomeTab.Discover)
                    } else {
                        navigator.navigate(DuaNavKey.AgentCatalog)
                    }
                },
                mentionAgents = remoteAgents.filterNot { it.isOfficial || isOfficialAgentId(it.id) },
                skillsRepository = skillsRepository,
                onOpenSkillLibrary = { navigator.navigate(DuaNavKey.SkillLibrary()) },
                highlightText = key.highlightText,
                onOpenTasks = { navigator.navigate(DuaNavKey.Tasks) },
            )
        }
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

    entry<DuaNavKey.SkillLibrary> { key ->
        SkillLibraryScreen(
            repository = skillsRepository,
            isReadOnly = key.readOnly,
            onBack = navigator::popBack,
        )
    }

    entry<DuaNavKey.AgentCatalog> {
        AgentCatalogScreen(
            repository = agentsRepository,
            onBack = navigator::popBack,
            onOpenChat = { chatId, title ->
                scope.launch { conversationsRepository.refresh() }
                navigator.replaceTop(DuaNavKey.Chat(chatId, title))
            },
            loadCircle = { groupsDataSource.circle() },
            loadAccountId = { groupsDataSource.accountId() },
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
                            id = "agent_${java.util.UUID.randomUUID()}",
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
                madeAgentsState.value = plusLine(
                    withMadeAgentIds(madeAgentsState.value),
                    madeAgentLine(name, silhouette.name, swatch.name),
                )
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

    entry<DuaNavKey.AgentProfile> { key ->
        val id = key.agentId
        val name = key.name
        val agentsState by agentsViewModel.uiState.collectAsStateWithLifecycle()
        val settingsState by settingsViewModel.uiState.collectAsStateWithLifecycle()
        val remoteAgents = agentsState.agents
        val remoteSkills = agentsState.skills
        DuaAgentProfileScreen(
            agentId = id,
            agentName = name,
            onBack = navigator::popBack,
            onOpenWorkspace = { navigator.navigate(DuaNavKey.AgentWorkspace(id, name, WorkspaceTabs.HUB)) },
            onOpenOverview = { navigator.navigate(DuaNavKey.AgentWorkspace(id, name, WorkspaceTabs.OVERVIEW)) },
            onOpenNewGroup = { navigator.navigate(DuaNavKey.AgentNewGroup(id, name)) },
            onOpenConnectApp = { navigator.navigate(DuaNavKey.AgentConnectApp(id, name)) },
            onOpenVoiceCall = { navigator.navigate(DuaNavKey.VoiceLive) },
            muted = id in settingsState.mutedAgents,
            onMutedChange = { on -> settingsViewModel.setAgentMuted(id, on) },
            pinned = id in settingsState.pinnedAgents,
            onPinnedChange = { on -> settingsViewModel.setAgentPinned(id, on) },
            skillsList = remoteSkills.orEmpty(),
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
            canDelete = isUserMadeAgent(id) && remoteAgents.firstOrNull { it.id == id }?.editable != false,
            avatar = remoteAgents.firstOrNull { it.id == id }?.let { if (it.isOfficial) it.avatar else it.avatarOrDefault },
            canEditLook = remoteAgents.firstOrNull { it.id == id }?.editable == true,
            onOpenSettings = { navigator.navigate(DuaNavKey.AgentSettings(id, name)) },
            onDelete = {
                scope.launch { agentsRepository.delete(id) }
                madeAgentsState.value = withoutMadeAgent(madeAgentsState.value, id)
                transcriptStore.clear(id)
                settingsViewModel.forgetAgent(id)
                navigator.popToHome()
            },
        )
    }

    entry<DuaNavKey.AgentConnectApp> {
        DuaAgentConnectAppScreen(
            onClose = navigator::popBack,
            onConnect = { navigator.navigate(DuaNavKey.SettingsSection(SettingsSections.CONNECTORS)) },
        )
    }

    entry<DuaNavKey.AgentWorkspace> { key ->
        val id = key.agentId
        val name = key.name
        val owner = if (isOfficialAgentThread(id)) OFFICIAL_AGENT_ID else id
        val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()
        val artifactsState by artifactsViewModel.uiState.collectAsStateWithLifecycle()
        val artifactsLoad = artifactsState.loadState
        val urlOpener = rememberUrlOpener()
        val newArtifactPrompt = stringResource(R.string.agent_artifacts_new_prompt)
        val filteredArtifacts = remember(artifactsLoad, owner) {
            (artifactsLoad as? ArtifactsUiState.Loaded)?.artifacts?.filter { it.agentId == owner }
        }
        DuaAgentWorkspaceScreen(
            conversations = homeState.conversations,
            onOpenConversation = { chatId, title -> navigator.openChat(chatId, title) },
            agentId = id,
            agentName = name,
            tab = key.tab,
            onBack = navigator::popBack,
            onOpenSettings = { navigator.navigate(DuaNavKey.AgentSettings(id, name)) },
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
                    AgentWorkspaceDestination.AgentApi ->
                        navigator.navigate(DuaNavKey.AgentWorkspace(id, name, WorkspaceTabs.API))
                    AgentWorkspaceDestination.LiveSites ->
                        navigator.navigate(DuaNavKey.AgentWorkspace(id, name, WorkspaceTabs.LIVE_SITES))
                    AgentWorkspaceDestination.Mail ->
                        navigator.navigate(DuaNavKey.AgentWorkspace(id, name, WorkspaceTabs.MAIL))
                    AgentWorkspaceDestination.Channels ->
                        navigator.navigate(DuaNavKey.AgentConnectApp(id, name))
                    AgentWorkspaceDestination.MeetingNotes ->
                        navigator.navigate(DuaNavKey.MeetingNotes(id, name))
                    AgentWorkspaceDestination.NextActions ->
                        navigator.navigate(DuaNavKey.NextActions(id, name))
                }
            },
        )
    }

    entry<DuaNavKey.AgentSettings> { key ->
        val agentsState by agentsViewModel.uiState.collectAsStateWithLifecycle()
        val agent = agentsState.agents.firstOrNull { it.id == key.agentId }
        DuaAgentSettingsScreen(
            agentId = key.agentId,
            agentName = agent?.name ?: key.name,
            description = agent?.description.orEmpty(),
            avatar = agent?.let { if (it.isOfficial) it.avatar else it.avatarOrDefault },
            onBack = navigator::popBack,
            onSave = { name, description, look ->
                agent != null &&
                    agentsRepository.update(agent.copy(name = name, description = description, avatar = look)) is WriteResult.Success
            },
        )
    }

    entry<DuaNavKey.AgentNewGroup> { key ->
        DuaAgentNewGroupScreen(
            agentId = key.agentId,
            agentName = key.name,
            onClose = navigator::popBack,
            onCreate = { typedName ->
                val title = typedName.ifBlank { agentTeamDefaultTitle }
                val newGroupId = GROUP_CHAT_PREFIX + java.util.UUID.randomUUID().toString()
                scope.launch {
                    conversationsRepository.add(
                        ConversationItem(
                            id = newGroupId,
                            title = title,
                            isGroup = true,
                        ),
                    )
                }
                navigator.replaceTop(DuaNavKey.Chat(newGroupId, title))
            },
        )
    }

    entry<DuaNavKey.MeetingNotes> {
        val sessionToken by TokenStore.session.collectAsStateWithLifecycle()
        val askTemplate = stringResource(R.string.meeting_notes_ask_prompt, "__TITLE__")
        val recordedTitle = stringResource(R.string.meeting_notes_recorded_title)
        val recordedMetaTemplate = stringResource(R.string.meeting_notes_recorded_meta)
        val filesDataSource = remember { RemoteFilesDataSource() }
        MeetingNotesScreen(
            note = sampleMeetingNote,
            onBack = navigator::popBack,
            onAskDua = { active ->
                val basePrompt = askTemplate.replace("__TITLE__", active.title)
                val prompt = if (active.isSample) {
                    basePrompt
                } else {
                    val notes = active.highlights.joinToString("\n") { "- ${it.text}" }
                    if (notes.isBlank()) basePrompt else "$basePrompt\n\n$notes"
                }
                navigator.openNewDuaChat(initialMessage = prompt)
            },
            onRecordTranscribeAndSummarize = if (sessionToken != null) {
                { localPath, fileName, bytes, durationSeconds ->
                    withContext(Dispatchers.IO) {
                        val signed = filesDataSource.signUpload(fileName, "audio/mp4", bytes.size.toLong())
                        filesDataSource.uploadSignedBytes(signed.uploadUrl, signed.headers, bytes)
                        val transcript = filesDataSource.transcribeAudio(
                            signed.path,
                            fileName,
                            signed.mimeType,
                            bytes.size.toLong(),
                        )
                        meetingNoteFromTranscript(
                            transcript = transcript,
                            durationSeconds = durationSeconds,
                            title = recordedTitle,
                            meta = String.format(recordedMetaTemplate, meetingClock(durationSeconds)),
                            audioPath = localPath,
                        )
                    }
                }
            } else null,
        )
    }

    entry<DuaNavKey.NextActions> {
        val addPrompt = stringResource(R.string.next_actions_add_prompt)
        val sessionToken by TokenStore.session.collectAsStateWithLifecycle()
        val memoryState = memoryViewModel?.uiState?.collectAsStateWithLifecycle()?.value
        val signedIn = sessionToken != null
        val liveActions = remember(signedIn, memoryState?.nextActionsPage) {
            if (!signedIn) {
                sampleNextActions
            } else {
                memoryState?.nextActionsPage?.let { page ->
                    nextActionsFromMemoryBody(page.body.ifBlank { page.summary }, page.title)
                }.orEmpty()
            }
        }
        NextActionsScreen(
            actions = liveActions,
            isSample = !signedIn,
            onBack = navigator::popBack,
            onAdd = { navigator.openNewDuaChat(initialMessage = addPrompt) },
        )
    }
}
