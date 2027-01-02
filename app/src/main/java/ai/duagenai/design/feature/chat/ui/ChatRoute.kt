package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.DuaGenAIApplication
import ai.duagenai.design.R
import ai.duagenai.design.core.data.ChatChannel
import ai.duagenai.design.core.data.ChatDataSource
import ai.duagenai.design.core.data.ChatTranscriptStore
import ai.duagenai.design.core.data.ConversationsDataSource
import ai.duagenai.design.core.data.SkillsRepository
import ai.duagenai.design.core.data.SpaceSavedEvent
import ai.duagenai.design.core.model.AgentItem
import ai.duagenai.design.core.model.EngineRuntime
import ai.duagenai.design.core.model.ReadingMode
import ai.duagenai.design.core.model.SavedMessage
import ai.duagenai.design.core.model.SkillItem
import ai.duagenai.design.core.ui.QuickSkillsSheet
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.HasDefaultViewModelProviderFactory
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.MutableCreationExtras
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/**
 * The chat destination: obtains the thread's [ChatViewModel], collects its
 * state and one-time events, and renders the stateless [ChatScreen].
 *
 * The parameters are the ones `ChatScreen(chatId = …)` always took, so the nav
 * host and every existing caller pass the same things. The ViewModel comes
 * from `AppContainer.viewModelFactory` when the app is [DuaGenAIApplication],
 * else from [ChatViewModel.Factory] (`@Preview`, a test harness Application).
 * The injected sources ([chatDataSource], [conversationsSource]) reach the
 * ViewModel through [CreationExtras], so a test seam still works.
 *
 * What stays here, not in the ViewModel: the composer draft (a
 * `rememberSaveable` TextFieldState the text field edits directly), the
 * preview-only local skill fallback, and the [SnackbarHostState].
 */
@Composable
fun ChatRoute(
    chatId: String,
    modifier: Modifier = Modifier,
    chatTitle: String = "Webpage Developer",
    isGroup: Boolean = false,
    onBack: () -> Unit = {},
    enabledSkillIds: Set<String> = emptySet(),
    onToggleSkill: ((String) -> Unit)? = null,
    onOpenAgentProfile: (() -> Unit)? = null,
    onOpenCreate: ((String) -> Unit)? = null,
    onOpenVoiceLive: () -> Unit = {},
    onOpenAutomations: () -> Unit = {},
    mentionAgents: List<AgentItem> = emptyList(),
    onOpenAgentCatalog: () -> Unit = {},
    onOpenWorkspace: () -> Unit = {},
    /** Dua AI's reply language from Settings (null follows the user's language); the profile's Chat info sets it. */
    replyLanguage: String? = null,
    /** Settings > "Choose agents automatically". */
    autoAgent: Boolean = true,
    /** Saved default [EngineRuntime] for this agent from SettingsStore. */
    agentDefaultEngineRuntime: EngineRuntime = EngineRuntime.AUTO,
    transcriptStore: ChatTranscriptStore = viewModel(),
    /** Keeps a reply running after this chat is left; the nav host passes the activity's. */
    chatSessions: ChatSessions = viewModel(),
    /** Keeps this session warm in [chatSessions] when left idle (used for the primary Everything chat). */
    retainWhenIdle: Boolean = false,
    chatDataSource: ChatDataSource? = null,
    conversationsSource: ConversationsDataSource? = null,
    onConversationSaved: () -> Unit = {},
    isDuaAiConversation: Boolean = false,
    conversationId: String? = null,
    initialMessage: String? = null,
    isNewThread: Boolean = false,
    /** The agent of an `agent_<uuid>` chat; its first send saves the chat under it. */
    agentId: String? = null,
    seed: List<SavedMessage> = emptyList(),
    dynamicSkills: List<SkillItem>? = null,
    /** Shows the ChatBar skills icon and its Quick Skills sheet in agent threads. */
    skillsRepository: SkillsRepository? = null,
    highlightText: String? = null,
    /** Appearance > Reading Mode: chat body text size and vertical spacing. */
    readingMode: ReadingMode = ReadingMode.Default,
    onSelectReadingMode: ((ReadingMode) -> Unit)? = null,
    onOpenTasks: (() -> Unit)? = null,
    onOpenSpaceSave: ((SpaceSavedEvent) -> Unit)? = null,
    /** Rule-based suggestions for an empty chat; the caller fills them only for Dua AI chats. */
    ruleSuggestions: List<RuleSuggestion> = emptyList(),
    /** The owner's channel this chat belongs to, for its welcome while it is empty; null in every other chat. */
    welcomeChannel: ChatChannel? = null,
    /** Non-null while signed out: opens sign in, which the chat then asks for. */
    onSignIn: (() -> Unit)? = null,
) {
    val strings =
        ChatStrings(
            timeout = stringResource(R.string.chat_request_timeout),
            emptyReply = stringResource(R.string.chat_reply_empty),
            interrupted = stringResource(R.string.chat_reply_interrupted),
            replyFailed = stringResource(R.string.chat_reply_failed),
            defaultConversationTitle = stringResource(R.string.chat_default_title),
            actionFailed = stringResource(R.string.chat_approval_error_generic),
            memoryChip = stringResource(R.string.quick_actions_memory),
            recallChip = stringResource(R.string.quick_actions_recall),
            memorySaved = stringResource(R.string.chat_memory_saved),
            memorySaveFailed = stringResource(R.string.chat_memory_save_failed),
            liveUpdateComplete = stringResource(R.string.notif_live_complete),
            liveUpdateStopped = stringResource(R.string.notif_live_stopped),
            liveUpdateFailed = stringResource(R.string.notif_live_failed),
            feedbackSaved = stringResource(R.string.chat_feedback_saved),
            feedbackFailed = stringResource(R.string.chat_feedback_failed),
            taskCreated = stringResource(R.string.tasks_created),
            taskFailed = stringResource(R.string.tasks_action_failed),
            taskPlanBusy = stringResource(R.string.chat_task_plan_busy),
            taskTooLong = stringResource(R.string.chat_task_too_long),
            voiceNoteBusy = stringResource(R.string.voice_note_busy),
            signInRequired = stringResource(R.string.chat_sign_in_required),
            teamStepDone = stringResource(R.string.chat_team_step_done),
            teamStepFailed = stringResource(R.string.chat_team_step_failed),
            teamStepSkipped = stringResource(R.string.chat_team_step_skipped),
        )
    val context = LocalContext.current
    val app = remember(context) { context.applicationContext as? DuaGenAIApplication }
    val factory =
        remember(app) {
            app?.containerOrNull?.viewModelFactory ?: ChatViewModel.Factory
        }
    val liveUpdateHandler =
        remember(app) {
            val notificationManager = app?.containerOrNull?.notificationManager ?: return@remember null
            object : AgentLiveUpdateHandler {
                override fun isAppInBackground(): Boolean = app.isInBackground

                override fun postLiveUpdate(
                    runId: String,
                    agentName: String,
                    stageLabel: String,
                    progressPercent: Int,
                    isComplete: Boolean,
                    agentId: String?,
                    chatId: String?,
                ) {
                    notificationManager.postAgentLiveUpdate(
                        runId = runId,
                        agentName = agentName,
                        stageLabel = stageLabel,
                        progressPercent = progressPercent,
                        isComplete = isComplete,
                        agentId = agentId,
                        chatId = chatId,
                    )
                }
            }
        }
    val owner = checkNotNull(LocalViewModelStoreOwner.current) { "ChatRoute needs a ViewModelStoreOwner" }
    val defaultExtras =
        if (owner is HasDefaultViewModelProviderFactory) {
            owner.defaultViewModelCreationExtras
        } else {
            CreationExtras.Empty
        }
    // Read only when the ViewModel is first created for this key.
    val extras =
        MutableCreationExtras(defaultExtras).apply {
            set(
                ChatViewModel.ARGS_KEY,
                ChatArgs(
                    chatId = chatId,
                    chatTitle = chatTitle,
                    isGroup = isGroup,
                    isDuaAiConversation = isDuaAiConversation,
                    conversationId = conversationId,
                    initialMessage = initialMessage,
                    seed = seed,
                    isNewThread = isNewThread,
                    agentId = agentId,
                ),
            )
            set(ChatViewModel.TRANSCRIPT_STORE_KEY, transcriptStore)
            set(ChatViewModel.STRINGS_KEY, strings)
            chatDataSource?.let { set(ChatViewModel.CHAT_DATA_SOURCE_KEY, it) }
            conversationsSource?.let { set(ChatViewModel.CONVERSATIONS_SOURCE_KEY, it) }
            liveUpdateHandler?.let { set(ChatViewModel.LIVE_UPDATE_HANDLER_KEY, it) }
            app?.containerOrNull?.memoryRepository?.let { set(ChatViewModel.MEMORY_REPOSITORY_KEY, it) }
            app?.containerOrNull?.conversationsRepository?.let { set(ChatViewModel.CONVERSATIONS_REPOSITORY_KEY, it) }
        }
    val lease: ChatSessionLease =
        viewModel(viewModelStoreOwner = owner, key = "chat-lease:$chatId") {
            ChatSessionLease(chatSessions, chatId, retainWhenIdle)
        }
    val viewModel: ChatViewModel =
        viewModel(
            viewModelStoreOwner = lease.owner,
            key = "chat:$chatId",
            factory = factory,
            extras = extras,
        )
    val realtimeEvents =
        remember(context) {
            (context.applicationContext as? DuaGenAIApplication)?.containerOrNull?.realtimeEvents
        }
    LaunchedEffect(realtimeEvents, viewModel) {
        realtimeEvents?.collect { event ->
            if (event.table == "dua_messages") {
                viewModel.refreshFromRealtime(event.conversationId)
            }
        }
    }
    val quickSkills: QuickSkillsViewModel =
        viewModel(viewModelStoreOwner = owner, key = "quick-skills") {
            QuickSkillsViewModel()
        }
    LaunchedEffect(quickSkills, skillsRepository) { skillsRepository?.let(quickSkills::bind) }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // The reply language is chosen on the agent's profile (Chat info) and kept in Settings.
    LaunchedEffect(replyLanguage) { viewModel.selectReplyLanguage(replyLanguage) }
    LaunchedEffect(autoAgent) { viewModel.setAutoAgent(autoAgent) }
    LaunchedEffect(agentDefaultEngineRuntime) { viewModel.setAgentDefaultEngineRuntime(agentDefaultEngineRuntime) }

    // The composer's draft, keyed on chatId so drafts do not leak between
    // threads. Hydrated from ChatTranscriptStore (in-memory + SharedPreferences)
    // and synced back on edits and disposal so back navigation and process death
    // never lose unsent text.
    val draftState: TextFieldState =
        rememberSaveable(chatId, saver = TextFieldState.Saver) {
            TextFieldState(transcriptStore.draftFor(chatId).text)
        }
    LaunchedEffect(chatId, transcriptStore) {
        transcriptStore.awaitDraftsLoaded()
        val currentText = draftState.text.toString()
        if (currentText.isEmpty()) {
            val persisted = transcriptStore.draftFor(chatId).text
            if (persisted.isNotEmpty()) {
                draftState.edit { replace(0, length, persisted) }
            }
        } else if (currentText != transcriptStore.draftFor(chatId).text) {
            transcriptStore.setDraftText(chatId, currentText)
        }
        snapshotFlow { draftState.text.toString() }
            .drop(1)
            .collect { text ->
                transcriptStore.setDraftText(chatId, text)
            }
    }
    LaunchedEffect(chatId, transcriptStore) {
        transcriptStore.draftClearEvents.collect { clearedId ->
            if ((clearedId == null || clearedId == chatId) && draftState.text.isNotEmpty()) {
                draftState.edit { replace(0, length, "") }
            }
        }
    }
    DisposableEffect(chatId, transcriptStore) {
        onDispose {
            if (transcriptStore.isDraftsLoaded) {
                val latest = draftState.text.toString()
                if (latest != transcriptStore.draftFor(chatId).text) {
                    transcriptStore.setDraftText(chatId, latest)
                }
            }
        }
    }

    // Local fallback for the agent tools when no caller hoists them (previews).
    var localSkills by rememberSaveable { mutableStateOf(enabledSkillIds.toList()) }
    val skills: Set<String> = if (onToggleSkill != null) enabledSkillIds else localSkills.toSet()
    val toggleSkill: (String) -> Unit =
        onToggleSkill ?: { id ->
            localSkills = if (id in localSkills) localSkills - id else localSkills + id
        }
    val currentSkills by rememberUpdatedState(skills)

    // Nav callback, not state: attached while this route is composed.
    val currentOnConversationSaved by rememberUpdatedState(onConversationSaved)
    DisposableEffect(viewModel) {
        chatSessions.attach(chatId, viewModel)
        val onSaved = { currentOnConversationSaved() }
        viewModel.onConversationSaved = onSaved
        // The same chat may have opened again while this screen was still closing.
        onDispose { if (viewModel.onConversationSaved === onSaved) viewModel.onConversationSaved = null }
    }
    LaunchedEffect(viewModel, chatTitle, isGroup, isDuaAiConversation, conversationId, mentionAgents) {
        viewModel.updateArgs(chatTitle, isGroup, isDuaAiConversation, conversationId)
        viewModel.updateMentionAgents(mentionAgents)
    }
    LaunchedEffect(viewModel) {
        viewModel.start(currentSkills, hasDynamicSkills = dynamicSkills != null || skillsRepository != null)
    }

    // One-time events. Each snackbar replaces the one showing, as before.
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is ChatUiEvent.ShowSnackbar -> {
                    scope.launch {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        snackbarHostState.showSnackbar(event.message)
                    }
                }

                is ChatUiEvent.RuleSaved -> {
                    scope.launch {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        snackbarHostState.showSnackbar(resources.getString(R.string.chat_rule_saved, event.rule))
                    }
                }
            }
        }
    }

    ChatScreen(
        uiState = uiState,
        draftState = draftState,
        snackbarHostState = snackbarHostState,
        modifier = modifier,
        onSend = {
            if (viewModel.send(draftState.text.toString(), skills)) {
                draftState.edit { replace(0, length, "") }
            }
        },
        onStop = viewModel::onStop,
        onRetry = { viewModel.retryLastFailed(skills) },
        onRetryHistory = viewModel::reloadHistory,
        onApproveAction = { id -> viewModel.reviewApproval(id, approve = true) },
        onRejectAction = { id -> viewModel.reviewApproval(id, approve = false) },
        onAddContextChip = viewModel::addContextChip,
        onSaveMemoryFact = viewModel::saveMemoryFact,
        onSaveMessageToMemory = viewModel::saveMessageToMemory,
        onDismissMemoryFact = viewModel::dismissMemoryFact,
        onAddAttachment = viewModel::addAttachment,
        onRemoveContextChip = viewModel::removeContextChip,
        onShowSnackbar = viewModel::showSnackbar,
        onSelectMode = viewModel::selectMode,
        onSelectThinkingLevel = viewModel::selectThinkingLevel,
        onSelectEngineRuntime = viewModel::selectEngineRuntime,
        onBack = onBack,
        enabledSkillIds = skills,
        onToggleSkill = toggleSkill,
        onOpenAgentProfile = onOpenAgentProfile,
        onOpenCreate = onOpenCreate,
        onOpenVoiceLive = onOpenVoiceLive,
        onOpenAutomations = onOpenAutomations,
        mentionAgents = mentionAgents,
        onLoadConnectors = viewModel::loadConnectors,
        onOpenAgentCatalog = onOpenAgentCatalog,
        onOpenWorkspace = onOpenWorkspace,
        dynamicSkills = dynamicSkills,
        quickSkillsSheet =
            if (skillsRepository != null) {
                { onDismiss -> QuickSkillsRoute(viewModel = quickSkills, onDismiss = onDismiss) }
            } else {
                null
            },
        highlightText = highlightText,
        readingMode = readingMode,
        onSelectReadingMode = onSelectReadingMode,
        onLoadTaskHistory = viewModel::loadTaskHistory,
        onStartNewTask = { prompt -> viewModel.createTaskPlan(prompt, channelId = welcomeChannel?.id) },
        onStartPlan = viewModel::startTask,
        onCancelPlan = viewModel::cancelPlan,
        onOpenTasks = onOpenTasks,
        ruleSuggestions = ruleSuggestions,
        welcomeChannel = welcomeChannel,
        onOpenSpaceSave = onOpenSpaceSave,
        onQuickReply = { reply -> viewModel.send(reply, skills) },
        onSignIn = onSignIn,
        onRateFeedback = viewModel::submitFeedback,
        onRegenerateMessage = { msg -> viewModel.regenerateReply(msg, skills) },
        onSendVoiceNote = { localPath, fileName, bytes, transcribeFailedMsg ->
            viewModel.sendVoiceNote(localPath, fileName, bytes, skills, transcribeFailedMsg)
            Unit
        },
        onTranscribeVoiceNote = viewModel::transcribeVoiceNote,
        onResolveAudioSource = viewModel::resolvePlayableAudioSource,
        onTogglePinMessage = viewModel::togglePinMessage,
        onDeleteMessage = viewModel::deleteMessage,
        onSaveMessagesToSpace = viewModel::saveMessagesToSpace,
        onLoadForwardTargets = viewModel::loadForwardTargets,
        onForwardMessages = viewModel::forwardMessages,
        onLoadAvailableMemories = viewModel::loadAvailableMemories,
        onAttachMemory = viewModel::attachMemory,
        onDetachMemory = viewModel::detachMemory,
        onEnhancePrompt = viewModel::enhancePrompt,
    )
}

/** Feeds the Quick Skills sheet from [viewModel], and tells it when the sheet opens and closes. */
@Composable
internal fun QuickSkillsRoute(
    viewModel: QuickSkillsViewModel,
    onDismiss: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.open() }
    QuickSkillsSheet(
        state = uiState,
        onDismiss = {
            viewModel.close()
            onDismiss()
        },
        onQueryChange = viewModel::onQueryChange,
        onSelectCategory = viewModel::onCategorySelect,
        onToggleInstalledOnly = viewModel::onToggleInstalledOnly,
        onToggle = viewModel::toggle,
        onSelectSkill = viewModel::selectSkill,
        onDismissDetail = viewModel::dismissDetail,
        onRetryDetail = viewModel::retryDetail,
        onLoadMore = viewModel::loadMore,
        onRetry = viewModel::reload,
    )
}
