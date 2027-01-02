package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.core.common.chatPreviewText
import ai.duagenai.design.core.common.isOfficialAgentThread
import ai.duagenai.design.core.data.ArtifactsDataSource
import ai.duagenai.design.core.data.CONTEXT_ACTION_RECALL
import ai.duagenai.design.core.data.CONTEXT_ACTION_REMEMBER
import ai.duagenai.design.core.data.ChatDataSource
import ai.duagenai.design.core.data.ChatTranscriptStore
import ai.duagenai.design.core.data.ConversationsDataSource
import ai.duagenai.design.core.data.ConversationsRepository
import ai.duagenai.design.core.data.DuaTaskRunner
import ai.duagenai.design.core.data.DuaTasksClient
import ai.duagenai.design.core.data.MemoryRepository
import ai.duagenai.design.core.data.OFFICIAL_AGENT_ID
import ai.duagenai.design.core.data.RemoteChatDataSource
import ai.duagenai.design.core.data.RemoteConversationsDataSource
import ai.duagenai.design.core.data.RemoteFilesDataSource
import ai.duagenai.design.core.data.RemoteMemoryDataSource
import ai.duagenai.design.core.data.RemoteSkillsDataSource
import ai.duagenai.design.core.data.RemoteTasksDataSource
import ai.duagenai.design.core.data.SpaceSaveEvents
import ai.duagenai.design.core.data.SpaceSavedEvent
import ai.duagenai.design.core.data.fetchAgentConnectors
import ai.duagenai.design.core.data.isGeneratedPage
import ai.duagenai.design.core.data.isNewDuaChatId
import ai.duagenai.design.core.data.serverConversationId
import ai.duagenai.design.core.model.AgentItem
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.model.EngineRuntime
import ai.duagenai.design.core.model.MemoryItem
import ai.duagenai.design.core.model.SavedMessage
import ai.duagenai.design.core.model.SkillItem
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.ArrayList
import ai.duagenai.design.core.data.MemoryUiState as MemoryLoadState

/**
 * The chat thread's business logic: sending, streaming, Stop, Retry, history
 * loading, conversation persistence, mode and context chips.
 *
 * Moved out of `ChatScreen` (Phase 2) without changing what the user sees:
 * every branch below is the old composable code, with `rememberSaveable`
 * fields now in [SavedStateHandle] and plain `remember` fields in [uiState].
 *
 * Messages are not stored here: [ChatTranscriptStore] stays the single
 * writer of every transcript (shared by all threads), and this ViewModel
 * mirrors this thread's slice into [ChatUiState.messages].
 *
 * @param chatDataSource injected reply source (tests). Null: the live
 *   [RemoteChatDataSource] once a session token exists, else the canned
 *   offline reply.
 * @param conversationsSource injected conversations source (tests). Null:
 *   [RemoteConversationsDataSource].
 */
class ChatViewModel(
    args: ChatArgs,
    private val transcriptStore: ChatTranscriptStore,
    private val strings: ChatStrings,
    private val chatDataSource: ChatDataSource? = null,
    private val conversationsSource: ConversationsDataSource? = null,
    savedState: SavedStateHandle? = null,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val sessionToken: () -> String? = { TokenStore.token },
    private val remoteChat: () -> ChatDataSource = { RemoteChatDataSource() },
    private val remoteConversations: () -> ConversationsDataSource = { RemoteConversationsDataSource() },
    private val fetchRemoteSkills: suspend (
        agentId: String?,
    ) -> List<SkillItem> = { RemoteSkillsDataSource().fetch(it) },
    /** Saves one confirmed memory fact (`POST /api/memories`); tests inject a fake. */
    private val saveMemory: suspend (fact: String) -> Unit = { RemoteMemoryDataSource().add(memoryItemFromFact(it)) },
    /** Reads the configured MCP server names (`GET /api/agent/connectors`); tests inject a fake. */
    private val fetchConnectors: suspend () -> List<String> = { fetchAgentConnectors() },
    private val liveUpdateHandler: AgentLiveUpdateHandler? = null,
    private val tasksDataSource: DuaTasksClient = RemoteTasksDataSource(),
    private val filesDataSource: RemoteFilesDataSource = RemoteFilesDataSource(),
    private val artifactsDataSource: ArtifactsDataSource? = null,
    private val memoryRepository: MemoryRepository? = null,
    private val enhancePromptFn: (suspend (prompt: String, memoryIds: List<String>) -> String)? = null,
    private val conversationsRepository: ConversationsRepository? = null,
    taskRunner: DuaTaskRunner? = null,
) : ViewModel() {
    private val chatId = args.chatId
    private var mentionAgents: List<AgentItem> = emptyList()

    // What `ChatScreen` used to keep in `rememberSaveable`, now in the
    // SavedStateHandle so it still survives process death. Without a handle
    // (a preview harness, a plain unit test) a local map keeps it in memory.
    private val saved: SavedValues = SavedValues(savedState)
    private var chatTitle = args.chatTitle
    private var isDuaAiConversation = args.isDuaAiConversation
    private var conversationId = args.conversationId
    private val initialMessage = args.initialMessage
    private val startedNew = args.isNewThread

    // An incoming first message starts an EMPTY thread and is sent once; it
    // must never sit behind a scripted dialogue.
    private val initialSeed: List<SavedMessage> = if (initialMessage != null) emptyList() else args.seed

    private val isOfficialAgent: Boolean
        get() = isOfficialAgentThread(chatId) || isDuaAiConversation

    /** The server UUID of a thread the app made, once its conversation row exists. */
    private var savedConversationId: String?
        get() = saved[KEY_SAVED_CONVERSATION_ID]
        set(value) {
            saved[KEY_SAVED_CONVERSATION_ID] = value
        }

    /** Nothing is saved yet. After process death the nav key still says new, but the saved row's id does not. */
    private val isNewThread: Boolean
        get() = startedNew && savedConversationId == null

    private val _uiState =
        MutableStateFlow(
            ChatUiState(
                chatId = chatId,
                chatTitle = args.chatTitle,
                isGroup = args.isGroup,
                messages = transcriptStore.threads.value[chatId] ?: initialSeed,
                selectedMode = saved[KEY_MODE] ?: ChatModes.AUTO,
                selectedThinkingLevel = saved.get<String>(KEY_THINKING_LEVEL)?.takeIf { it in ChatThinkingLevels.all },
                selectedEngineRuntime =
                    saved.get<String>(KEY_ENGINE_RUNTIME)?.let { raw ->
                        EngineRuntime.entries.firstOrNull { it.apiValue == raw.trim().lowercase() }
                    },
                replyLanguage = saved.get<String>(KEY_REPLY_LANGUAGE)?.takeIf { it in ChatReplyLanguages.all },
                contextChips =
                    transcriptStore
                        .draftFor(chatId)
                        .contextChips
                        .ifEmpty { saved.get<ArrayList<String>>(KEY_CHIPS)?.toList().orEmpty() },
                attachmentThumbnails =
                    transcriptStore
                        .draftFor(chatId)
                        .let { thumbnailsOf(it.pendingAttachments, it.contextChips) },
                failedPrompt = saved[KEY_RETRY],
                errorMessage = saved[KEY_ERROR],
                isOfficialAgent = isOfficialAgentThread(chatId) || args.isDuaAiConversation,
            ),
        )

    /** The thread's state. The route collects it with `collectAsStateWithLifecycle`. */
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    private val _events = Channel<ChatUiEvent>(Channel.BUFFERED)

    /** One-time side effects; never replayed to a new collector. */
    val events: Flow<ChatUiEvent> = _events.receiveAsFlow()

    /**
     * Called after a new thread was saved on the server, so History can
     * refresh. Set by the route while it is composed (it is a nav callback,
     * not state); null otherwise.
     */
    var onConversationSaved: (() -> Unit)? = null

    /** Dua AI task history, plan creation, start/cancel, and card restoration. */
    private val taskPlans =
        ChatTaskPlans(
            scope = viewModelScope,
            ioDispatcher = ioDispatcher,
            chatId = chatId,
            isOfficialAgent = isOfficialAgent,
            tasksDataSource = tasksDataSource,
            transcriptStore = transcriptStore,
            saved = saved,
            strings = strings,
            sessionToken = sessionToken,
            currentPlanCards = { _uiState.value.planCards },
            updateState = { transform -> _uiState.update(transform) },
            showSnackbar = { message -> _events.trySend(ChatUiEvent.ShowSnackbar(message)) },
            taskRunner = taskRunner,
        )

    /** Voice note upload, transcription, metadata caching, and playback resolution. */
    private val voiceNotes =
        ChatVoiceNotes(
            scope = viewModelScope,
            ioDispatcher = ioDispatcher,
            filesDataSource = filesDataSource,
            strings = strings,
            sessionToken = sessionToken,
            isStreaming = { _uiState.value.isStreaming },
            isVoiceNoteUploading = { _uiState.value.voiceNoteUploading },
            isTranscribing = { path -> path in _uiState.value.transcribingAudioPaths },
            updateState = { transform -> _uiState.update(transform) },
            showSnackbar = { message -> _events.trySend(ChatUiEvent.ShowSnackbar(message)) },
            onLaunchVoiceReply = { turnText, skills, userAudioPath ->
                replyRunner.launchReply(turnText, recordUser = true, skills = skills, userAudioPath = userAudioPath)
            },
        )

    /** Per-message and thread actions: feedback, pin, clear, delete, save to Space, and forward. */
    private val messageActions =
        ChatMessageActions(
            scope = viewModelScope,
            ioDispatcher = ioDispatcher,
            chatId = chatId,
            chatTitle = chatTitle,
            isOfficialAgent = isOfficialAgent,
            transcriptStore = transcriptStore,
            filesDataSource = filesDataSource,
            artifactsDataSource = artifactsDataSource,
            strings = strings,
            sessionToken = sessionToken,
            conversations = ::conversations,
            activeServerConversationId = ::activeServerConversationId,
            lookupDuaAiConversation = { historySync.duaAiConversation(create = false) },
            currentState = { _uiState.value },
            updateState = { transform -> _uiState.update(transform) },
            syncMessages = ::syncMessages,
            showSnackbar = { message -> _events.trySend(ChatUiEvent.ShowSnackbar(message)) },
            onCancelRealtimeWork = {
                historySync.cancelRealtimeWork()
            },
            onResetClearedThread = {
                // Stop a reply still streaming, so it cannot write into the cleared thread.
                streamBuffer.reset()
                streamingDraft.discardStreamingDraft(markCleared = true)
                replyRunner.cancelReplyJob()
                setStreaming(false)
                historySync.cancelBackfill()
                composerDraft.clearPending()
                composerDraft.setChips(emptyList())
            },
        )

    /** Memory-card saving/dismissing, Space save chips, and composer memory attachment. */
    private val chatMemory =
        ChatMemory(
            scope = viewModelScope,
            ioDispatcher = ioDispatcher,
            saveMemory = saveMemory,
            memoryRepository = memoryRepository,
            strings = strings,
            sessionToken = sessionToken,
            currentState = { _uiState.value },
            updateState = { transform -> _uiState.update(transform) },
            showSnackbar = { message -> _events.trySend(ChatUiEvent.ShowSnackbar(message)) },
        )

    private var started = false

    private fun conversations(): ConversationsDataSource = conversationsSource ?: remoteConversations()

    /** The composer's staged file/media attachments and context chips. */
    private val composerDraft =
        ChatComposerDraft(
            chatId = chatId,
            transcriptStore = transcriptStore,
            saved = saved,
            currentState = { _uiState.value },
            updateState = { transform -> _uiState.update(transform) },
        )

    /** History loading, the thread's server conversation, the post-stream backfill, and realtime refreshes. */
    private val historySync =
        ChatHistorySync(
            scope = viewModelScope,
            ioDispatcher = ioDispatcher,
            chatId = chatId,
            transcriptStore = transcriptStore,
            strings = strings,
            chatDataSource = chatDataSource,
            conversationsSource = conversationsSource,
            conversationsRepository = conversationsRepository,
            sessionToken = sessionToken,
            conversations = ::conversations,
            isOfficialAgent = { isOfficialAgent },
            isNewThread = { isNewThread },
            agentId = args.agentId,
            chatTitle = { chatTitle },
            savedConversationId = { savedConversationId },
            setSavedConversationId = { savedConversationId = it },
            onConversationSaved = { onConversationSaved?.invoke() },
            activeServerConversationId = ::activeServerConversationId,
            currentState = { _uiState.value },
            updateState = { transform -> _uiState.update(transform) },
            syncMessages = ::syncMessages,
        )

    /** The reply being streamed into this thread, held outside the transcript until it is committed. */
    private val streamingDraft =
        ChatStreamingDraft(
            chatId = chatId,
            transcriptStore = transcriptStore,
            fallbackMessages = { initialSeed },
            updateState = { transform -> _uiState.update(transform) },
            currentStreamingMessage = { _uiState.value.streamingMessage },
            syncMessages = ::syncMessages,
        )

    /** Coalesces and flushes live SSE text and thought-summary deltas in strict order. */
    private val streamBuffer =
        ChatStreamBuffer(
            scope = viewModelScope,
            isStreaming = { _uiState.value.isStreaming },
            liveCardText = { _uiState.value.liveCardText },
            onStartReplyBubble = { bufferedLive ->
                var thoughts = ""
                _uiState.update { state ->
                    val combinedThinking =
                        if (bufferedLive.isEmpty()) {
                            state.liveThinking
                        } else {
                            state.liveThinking + bufferedLive
                        }
                    thoughts = thoughtCardText(state.liveSteps, combinedThinking)
                    state.copy(liveThinking = "", liveSteps = emptyList(), progressStatus = null, skillProgress = null)
                }
                thoughts
            },
            onFlushLiveThinking = { chunk ->
                _uiState.update { state ->
                    if (state.isStreaming && !isReplyBubbleStarted()) {
                        state.copy(liveThinking = state.liveThinking + chunk)
                    } else {
                        state
                    }
                }
            },
            onFlushText = streamingDraft::onFlushText,
            onFlushReplyThinking = streamingDraft::onFlushReplyThinking,
            onTranscriptUpdated = streamingDraft::publishStreamingDraft,
        )

    private fun isReplyBubbleStarted(): Boolean = streamBuffer.replyBubbleStarted

    /** One reply turn: sending, streaming, progress, failures, and the post-stream backfill. */
    private val replyRunner =
        ChatReplyRunner(
            scope = viewModelScope,
            ioDispatcher = ioDispatcher,
            chatId = chatId,
            transcriptStore = transcriptStore,
            strings = strings,
            chatDataSource = chatDataSource,
            conversationsSource = conversationsSource,
            sessionToken = sessionToken,
            remoteChat = remoteChat,
            liveUpdateHandler = liveUpdateHandler,
            uiState = _uiState,
            isOfficialAgent = { isOfficialAgent },
            mentionAgents = { mentionAgents },
            chatTitle = { chatTitle },
            conversationId = { conversationId },
            savedConversationId = { savedConversationId },
            streamBuffer = streamBuffer,
            streamingDraft = streamingDraft,
            historySync = historySync,
            addSpaceSave = chatMemory::addSpaceSave,
            sendEvent = { event -> _events.trySend(event) },
            setChips = composerDraft::setChips,
            setFailure = ::setFailure,
            setStreaming = ::setStreaming,
            syncMessages = ::syncMessages,
        )

    /** Agent action approvals, the MCP connectors sheet's server list, and Enhance Prompt. */
    private val promptTools =
        ChatPromptTools(
            scope = viewModelScope,
            ioDispatcher = ioDispatcher,
            strings = strings,
            chatDataSource = chatDataSource,
            remoteChat = remoteChat,
            sessionToken = sessionToken,
            fetchConnectors = fetchConnectors,
            memoryRepository = memoryRepository,
            enhancePromptFn = enhancePromptFn,
            currentState = { _uiState.value },
            updateState = { transform -> _uiState.update(transform) },
            sendEvent = { event -> _events.trySend(event) },
        )

    init {
        // Mirror the store: a write from elsewhere (the agent profile's "Clear
        // Chat History") must reach this thread too.
        viewModelScope.launch {
            transcriptStore.threads
                .map { it[chatId] }
                .distinctUntilChanged()
                .collect { syncMessages() }
        }
        viewModelScope.launch {
            transcriptStore.draftClearEvents.collect { clearedId ->
                if (clearedId == null || clearedId == chatId) {
                    composerDraft.onDraftCleared()
                }
            }
        }
        // The thread was cleared or its chat deleted elsewhere: a reply still running must not write into it.
        viewModelScope.launch {
            transcriptStore.threadClearEvents.collect { clearedId ->
                val clearedConversation = serverConversationId(clearedId)
                val isThisThread =
                    clearedId == chatId ||
                        (clearedConversation != null && clearedConversation == activeServerConversationId())
                if (isThisThread && (_uiState.value.isStreaming || _uiState.value.streamingMessage != null)) {
                    streamBuffer.reset()
                    streamingDraft.discardStreamingDraft(markCleared = true)
                    replyRunner.cancelReplyJob()
                    setStreaming(false)
                }
            }
        }
        if (memoryRepository != null) {
            viewModelScope.launch {
                memoryRepository.state.collect { memState ->
                    val list =
                        (memState as? MemoryLoadState.Loaded)
                            ?.memories
                            ?.filterNot { it.isGeneratedPage }
                            .orEmpty()
                    _uiState.update { it.copy(availableMemories = list) }
                }
            }
        }
    }

    // ------------------------------------------------------------ intents

    /**
     * The first-composition work the old `LaunchedEffect(chatId)` blocks did:
     * seed the thread, send a new thread's first message once, or reload a
     * saved thread's history; and fetch the Skills sheet's remote list.
     * Runs once per ViewModel, so a rotation does not repeat it.
     */
    fun start(
        skills: Set<String>,
        hasDynamicSkills: Boolean = false,
    ) {
        if (started) return
        started = true
        transcriptStore.ensure(chatId, initialSeed)
        syncMessages()
        taskPlans.restorePlanCards()
        if (sessionToken() != null && !hasDynamicSkills) {
            viewModelScope.launch {
                try {
                    val fetched =
                        withContext(ioDispatcher) {
                            fetchRemoteSkills(
                                if (isOfficialAgentThread(chatId) ||
                                    isNewDuaChatId(chatId)
                                ) {
                                    OFFICIAL_AGENT_ID
                                } else {
                                    null
                                },
                            )
                        }
                    _uiState.update { it.copy(remoteSkills = fetched) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    android.util.Log.w("ChatViewModel", "Failed to fetch remote skills", e)
                }
            }
        }
        val first = initialMessage?.trim().orEmpty()
        if (first.isNotEmpty() && transcriptStore.threads.value[chatId].isNullOrEmpty()) {
            replyRunner.launchReply(first, recordUser = true, skills = skills)
        } else {
            reloadHistory()
        }
    }

    /** Loads a saved thread's messages: on open, and again from the failed state's Retry. */
    fun reloadHistory() = historySync.reloadHistory()

    /**
     * Sends [text] (already the composer's draft) as a new user turn, merging any
     * attached file/media blocks into the prompt. Allows sending when [text] is
     * blank if at least one [ChatAttachment] is attached.
     * Returns false, doing nothing, when both text and attachments are empty or
     * while a reply is pending; the caller clears the draft only on true.
     */
    fun send(
        text: String,
        skills: Set<String>,
    ): Boolean {
        if (_uiState.value.isStreaming) return false
        val trimmed = text.trim()
        val activeAttachments = composerDraft.activeAttachments(_uiState.value.contextChips)
        if (trimmed.isEmpty() && activeAttachments.isEmpty()) return false
        val attachmentBlocks = activeAttachments.joinToString("\n\n") { it.promptBlock }
        val combined =
            when {
                attachmentBlocks.isEmpty() -> trimmed
                trimmed.isEmpty() -> attachmentBlocks
                else -> "$attachmentBlocks\n\n$trimmed"
            }
        composerDraft.clearPending()
        val chips = _uiState.value.contextChips
        transcriptStore.clearDraft(chatId)
        val actions =
            buildList {
                if (strings.memoryChip.isNotEmpty() && strings.memoryChip in chips) add(CONTEXT_ACTION_REMEMBER)
                if (strings.recallChip.isNotEmpty() && strings.recallChip in chips) add(CONTEXT_ACTION_RECALL)
            }
        val memoryBlock = formatAttachedMemories(_uiState.value.attachedMemories)
        replyRunner.launchReply(
            combined,
            recordUser = true,
            skills = skills,
            files = activeAttachments.mapNotNull { it.file },
            contextActions = actions,
            memory = memoryBlock,
        )
        return true
    }

    /**
     * One tap resends the failed user prompt. That bubble is already in the
     * thread, so Retry does not add a second copy of it.
     */
    fun retryLastFailed(skills: Set<String>) {
        val text = _uiState.value.failedPrompt.orEmpty()
        if (text.isEmpty() || _uiState.value.isStreaming) return
        replyRunner.launchReply(
            text,
            recordUser = false,
            skills = skills,
            files = replyRunner.lastTurnFiles,
            contextActions = replyRunner.lastTurnActions,
            memory = replyRunner.lastTurnMemory,
            replacing = replyRunner.lastTurnReplacing,
        )
    }

    /**
     * Stop: cancel the pending reply and drop the typing indicator. The user's
     * message stays in the thread; Agent simply does not answer it. Nothing is
     * re-sent. The server is told too: closing the connection does not end its work.
     */
    fun onStop() {
        streamBuffer.flush(includeLiveThinking = false)
        streamingDraft.commitStreamingDraft()
        val run = replyRunner.stopReply()
        setStreaming(false)
        if (run != null) stopOnServer(conversationId = run.first, runId = run.second)
        val unresolvedApprovalIds =
            _uiState.value.pendingApprovals
                .filter { it.resolutionStatus == null }
                .map { it.id }
        if (unresolvedApprovalIds.isNotEmpty()) {
            _uiState.update { state ->
                state.copy(
                    pendingApprovals =
                        state.pendingApprovals.map { approval ->
                            if (approval.resolutionStatus == null) {
                                approval.copy(
                                    submitting = false,
                                    resolutionStatus = "rejected",
                                    errorMessage = null,
                                )
                            } else {
                                approval
                            }
                        },
                )
            }
            rejectApprovalsOnServer(unresolvedApprovalIds)
        }
    }

    /** Runs outside [viewModelScope]: Stop on a chat's card closes this ViewModel right after [onStop]. */
    private fun stopOnServer(
        conversationId: String,
        runId: String,
    ) {
        val source = conversations()
        CoroutineScope(ioDispatcher).launch {
            try {
                source.stopReply(conversationId, runId)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // The reply is already stopped here; at worst the server finishes and saves it.
            }
        }
    }

    /** Runs outside [viewModelScope]: Stop on a chat's card closes this ViewModel right after [onStop]. */
    private fun rejectApprovalsOnServer(approvalIds: List<String>) {
        val source = chatDataSource ?: remoteChat()
        CoroutineScope(ioDispatcher).launch {
            for (approvalId in approvalIds) {
                try {
                    source.submitAgentAction(approvalId = approvalId, approve = false)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // The chat is already stopped here; continue rejecting any remaining approvals.
                }
            }
        }
    }

    /**
     * Returns once this thread has nothing left to do: no reply, no voice note on its
     * way and no approval the owner still has to answer. [ChatSessions] waits for it
     * before it closes a chat that was left.
     */
    internal suspend fun awaitWork() {
        while (true) {
            val running =
                listOfNotNull(
                    voiceNotes.activeJob,
                    replyRunner.replyJob,
                    historySync.postStreamBackfillJob,
                ).firstOrNull {
                    it.isActive
                }
            if (running != null) {
                running.join()
                continue
            }
            if (_uiState.value.pendingApprovals.all { it.resolutionStatus != null }) return
            _uiState.first { state -> state.pendingApprovals.all { it.resolutionStatus != null } }
        }
    }

    /** Submits an owner Approve or Reject decision for a pending Agent approval card. */
    fun reviewApproval(
        approvalId: String,
        approve: Boolean,
    ) = promptTools.reviewApproval(approvalId, approve)

    /** The MCP sheet opened (or Retry tapped): loads configured server names and tracks explicit load states. */
    fun loadConnectors() = promptTools.loadConnectors()

    /** "Save to Memory?" card: saves [fact] through `POST /api/memories`, then drops the card. */
    fun saveMemoryFact(fact: String) = chatMemory.saveMemoryFact(fact)

    /** "Save to Memory" action from a reply's More sheet: saves [text] through `POST /api/memories`. */
    fun saveMessageToMemory(text: String) = chatMemory.saveMessageToMemory(text)

    /** "Save to Memory?" card: Not now. Nothing is saved. */
    fun dismissMemoryFact(fact: String) = chatMemory.dismissMemoryFact(fact)

    fun selectMode(mode: String) {
        if (mode !in ChatModes.all) return
        saved[KEY_MODE] = mode
        _uiState.update { it.copy(selectedMode = mode) }
    }

    /**
     * Picks a [ChatThinkingLevels] value, or null to go back to Automatic
     * (the server decides). Persisted on [SavedStateHandle] like [selectMode].
     */
    fun selectThinkingLevel(level: String?) {
        if (level != null && level !in ChatThinkingLevels.all) return
        saved[KEY_THINKING_LEVEL] = level
        _uiState.update { it.copy(selectedThinkingLevel = level) }
    }

    /**
     * Picks a per-chat [EngineRuntime] override, or null to inherit the agent's saved default.
     * Persisted on [SavedStateHandle] like [selectThinkingLevel].
     */
    fun selectEngineRuntime(runtime: EngineRuntime?) {
        saved[KEY_ENGINE_RUNTIME] = runtime?.apiValue
        _uiState.update { it.copy(selectedEngineRuntime = runtime) }
    }

    /** Syncs the agent's saved default [EngineRuntime] from Settings without clearing a per-chat override. */
    fun setAgentDefaultEngineRuntime(runtime: EngineRuntime) {
        _uiState.update { it.copy(agentDefaultEngineRuntime = runtime) }
    }

    /**
     * Picks a [ChatReplyLanguages] value in the chat info drawer, or null to follow the user's language.
     * Persisted on [SavedStateHandle] like [selectThinkingLevel].
     */
    fun selectReplyLanguage(language: String?) {
        if (language != null && language !in ChatReplyLanguages.all) return
        saved[KEY_REPLY_LANGUAGE] = language
        _uiState.update { it.copy(replyLanguage = language) }
    }

    /** Settings > "Choose agents automatically": whether Dua AI may hand a message to one of the owner's agents. */
    fun setAutoAgent(on: Boolean) {
        _uiState.update { it.copy(autoAgent = on) }
    }

    /** Adds a Quick Actions context chip (Memory, Recall) once. */
    fun addContextChip(chip: String) = composerDraft.addContextChip(chip)

    /** Adds or replaces a file/media attachment and its composer chip. Rejects oversized attachments. */
    fun addAttachment(attachment: ChatAttachment) = composerDraft.addAttachment(attachment)

    fun removeContextChip(chip: String) = composerDraft.removeContextChip(chip)

    /** Ensures loaded memories are populated when the user opens Attach Memory. */
    fun loadAvailableMemories() = chatMemory.loadAvailableMemories()

    /** Attaches or updates [memory] in the pending composer memory list. */
    fun attachMemory(memory: MemoryItem) = chatMemory.attachMemory(memory)

    /** Removes an attached memory pill by id before sending. */
    fun detachMemory(memoryId: String) = chatMemory.detachMemory(memoryId)

    /** Rewrites [draft] with global memories (`POST /api/memories/enhance-prompt`). */
    fun enhancePrompt(
        draft: String,
        emptyMsg: String,
        failedMsg: String,
        appliedMsg: String,
        onApply: (String) -> Unit,
    ) = promptTools.enhancePrompt(draft, emptyMsg, failedMsg, appliedMsg, onApply)

    /** Queues a snackbar; the route shows it once. */
    fun showSnackbar(message: String) {
        _events.trySend(ChatUiEvent.ShowSnackbar(message))
    }

    /**
     * Refreshes the caller-owned fields that may change while the thread is
     * open (the nav host learns `isDuaAiConversation` once History loads).
     */
    fun updateArgs(
        chatTitle: String,
        isGroup: Boolean,
        isDuaAiConversation: Boolean,
        conversationId: String?,
    ) {
        this.chatTitle = chatTitle
        this.isDuaAiConversation = isDuaAiConversation
        this.conversationId = conversationId
        _uiState.update {
            it.copy(
                chatTitle = chatTitle,
                isGroup = isGroup,
                isOfficialAgent = isOfficialAgentThread(chatId) || isDuaAiConversation,
            )
        }
    }

    /** Keeps routing aligned with the agents the chat's mention picker offers. */
    fun updateMentionAgents(agents: List<AgentItem>) {
        mentionAgents = agents.toList()
    }

    // ------------------------------------------------------------ internals

    private fun syncMessages() {
        val messages = transcriptStore.threads.value[chatId] ?: initialSeed
        _uiState.update { if (it.messages === messages) it else it.copy(messages = messages) }
    }

    private fun setFailure(
        errorMessage: String?,
        failedPrompt: String?,
    ) {
        saved[KEY_ERROR] = errorMessage
        transcriptStore.setFailed(chatId, errorMessage != null)
        saved[KEY_RETRY] = failedPrompt
        _uiState.update { it.copy(errorMessage = errorMessage, failedPrompt = failedPrompt) }
    }

    private fun setStreaming(value: Boolean) {
        _uiState.update {
            val nextProgress = if (value) it.progressStatus else null
            val nextSkill = if (value) it.skillProgress else null
            val nextThinking = if (value) it.liveThinking else ""
            val nextSteps = if (value) it.liveSteps else emptyList()
            if (it.isStreaming == value && it.progressStatus == nextProgress && it.skillProgress == nextSkill &&
                it.liveThinking == nextThinking && it.liveSteps == nextSteps
            ) {
                it
            } else {
                it.copy(
                    isStreaming = value,
                    progressStatus = nextProgress,
                    skillProgress = nextSkill,
                    liveThinking = nextThinking,
                    liveSteps = nextSteps,
                )
            }
        }
    }

    fun submitFeedback(
        message: SavedMessage,
        targetRating: String,
    ) = messageActions.submitFeedback(message, targetRating)

    /** Marks a reply as regenerated (`POST /api/messages/:id/feedback`) and resends the preceding prompt; the new reply takes its place. */
    fun regenerateReply(
        message: SavedMessage,
        skills: Set<String>,
    ) {
        if (_uiState.value.isStreaming) return
        val msgs = _uiState.value.messages
        val msgIndex = msgs.indexOf(message)
        val prompt =
            msgs
                .take(if (msgIndex >= 0) msgIndex else msgs.size)
                .lastOrNull { it.who == SavedMessage.USER }
                ?.text
                ?.trim()
                .orEmpty()
        if (prompt.isEmpty()) return
        val messageId = message.serverId?.takeIf { it.isNotBlank() }
        if (messageId != null && sessionToken() != null) {
            viewModelScope.launch {
                runCatching {
                    withContext(ioDispatcher) { conversations().submitMessageFeedback(messageId, "regenerate") }
                }
            }
        }
        replyRunner.launchReply(
            prompt,
            recordUser = false,
            skills = skills,
            files = replyRunner.lastTurnFiles,
            contextActions = replyRunner.lastTurnActions,
            replacing = message,
        )
    }

    /** Loads the owner's recent Dua AI tasks for the header Task History drawer (`GET /api/tasks`). */
    fun loadTaskHistory() = taskPlans.loadTaskHistory()

    /**
     * Plans a Dua AI task (`POST /api/tasks`) and shows a plan card. Does not start it.
     * The owner starts it with [startTask] or leaves it with [cancelPlan]. [channelId] ties it to the channel.
     */
    fun createTaskPlan(
        prompt: String,
        channelId: String? = null,
    ) = taskPlans.createTaskPlan(prompt, channelId)

    /** Starts one waiting plan (`POST /api/tasks/:id/start`). A second tap while the first is in flight does nothing. */
    fun startTask(taskId: String) = taskPlans.startTask(taskId)

    /**
     * Cancels a waiting plan (`POST /api/tasks/:id/cancel`). The task stays unstarted.
     * Does not call start.
     */
    fun cancelPlan(taskId: String) = taskPlans.cancelPlan(taskId)

    /** Uploads a recorded `.m4a` voice note via `/api/files/sign` + `/api/files/transcribe` and sends the turn. */
    fun sendVoiceNote(
        localPath: String,
        fileName: String,
        bytes: ByteArray,
        skills: Set<String>,
        transcribeFailedMsg: String,
    ): Boolean = voiceNotes.sendVoiceNote(localPath, fileName, bytes, skills, transcribeFailedMsg)

    /** Calls `POST /api/files/transcribe` for a previously recorded voice note. */
    fun transcribeVoiceNote(
        audioPath: String,
        failedMessage: String,
    ) = voiceNotes.transcribeVoiceNote(audioPath, failedMessage)

    /** Resolves a local file path or a remote signed audio URL for MediaPlayer playback. */
    suspend fun resolvePlayableAudioSource(audioPath: String): String? =
        voiceNotes.resolvePlayableAudioSource(audioPath)

    internal fun activeServerConversationId(): String? =
        serverConversationId(chatId) ?: savedConversationId ?: conversationId

    /** Reloads server messages & pins when a Supabase Realtime event arrives for this thread. */
    fun refreshFromRealtime(targetConversationId: String?) = historySync.refreshFromRealtime(targetConversationId)

    /** Pins or unpins one server message (`PUT /api/conversations/:id/messages/:msgId/pin`). */
    fun togglePinMessage(
        msg: SavedMessage,
        pinFailedMsg: String,
    ) = messageActions.togglePinMessage(msg, pinFailedMsg)

    /** Clears all messages in this thread (and on the server when signed in with a conversation ID). */
    fun clearChatHistory(clearFailedMsg: String = "") = messageActions.clearChatHistory(clearFailedMsg)

    /** Deletes a message from this conversation (`DELETE /api/conversations/:id/messages/:msgId`). */
    fun deleteMessage(
        msg: SavedMessage,
        deleteFailedMsg: String,
    ) = messageActions.deleteMessage(msg, deleteFailedMsg)

    /** Saves one or more messages into Space as a document artifact (`POST /api/artifacts`). */
    fun saveMessagesToSpace(
        msgs: List<SavedMessage>,
        savedMsg: String,
        failedMsg: String,
    ) = messageActions.saveMessagesToSpace(msgs, savedMsg, failedMsg)

    /** Loads target conversations for the Forward picker (`GET /api/conversations`). */
    fun loadForwardTargets() = messageActions.loadForwardTargets()

    /** Forwards selected message text into [targetConversationId] (`POST /api/conversations/:id/messages`). */
    fun forwardMessages(
        targetConversationId: String,
        msgs: List<SavedMessage>,
        sentMsg: String,
        failedMsg: String,
        oneByOne: Boolean = false,
    ) = messageActions.forwardMessages(targetConversationId, msgs, sentMsg, failedMsg, oneByOne)

    companion object {
        private const val KEY_SAVED_CONVERSATION_ID = "chat_saved_conversation_id"
        private const val KEY_MODE = "chat_selected_mode"
        private const val KEY_THINKING_LEVEL = "chat_thinking_level"
        private const val KEY_ENGINE_RUNTIME = "chat_engine_runtime"
        private const val KEY_REPLY_LANGUAGE = "chat_reply_language"
        private const val KEY_ERROR = "chat_error_text"
        private const val KEY_RETRY = "chat_retry_text"

        /** Required: which thread. */
        val ARGS_KEY = object : CreationExtras.Key<ChatArgs> {}

        /** Required: the nav host's shared transcript store. */
        val TRANSCRIPT_STORE_KEY = object : CreationExtras.Key<ChatTranscriptStore> {}

        /** Required: the sentences from `strings.xml`. */
        val STRINGS_KEY = object : CreationExtras.Key<ChatStrings> {}

        /** Optional test seam: an injected reply source. */
        val CHAT_DATA_SOURCE_KEY = object : CreationExtras.Key<ChatDataSource> {}

        /** Optional test seam: an injected conversations source. */
        val CONVERSATIONS_SOURCE_KEY = object : CreationExtras.Key<ConversationsDataSource> {}

        /** Optional Live Update notification bridge. */
        val LIVE_UPDATE_HANDLER_KEY = object : CreationExtras.Key<AgentLiveUpdateHandler> {}

        /** Optional Memory repository for Attach Memory and Enhance Prompt. */
        val MEMORY_REPOSITORY_KEY = object : CreationExtras.Key<MemoryRepository> {}

        /** Optional Conversations repository for reusing cached conversation IDs before hitting the network. */
        val CONVERSATIONS_REPOSITORY_KEY = object : CreationExtras.Key<ConversationsRepository> {}

        /**
         * Builds a [ChatViewModel] from [extras]. Used by
         * `AppContainer.viewModelFactory` and by [Factory].
         */
        fun create(extras: CreationExtras): ChatViewModel {
            val savedState =
                try {
                    extras.createSavedStateHandle()
                } catch (_: IllegalArgumentException) {
                    // A host without a SavedStateRegistryOwner (a preview harness).
                    null
                } catch (_: IllegalStateException) {
                    null
                }
            return ChatViewModel(
                args = requireNotNull(extras[ARGS_KEY]) { "ChatViewModel needs ARGS_KEY" },
                transcriptStore =
                    requireNotNull(extras[TRANSCRIPT_STORE_KEY]) {
                        "ChatViewModel needs TRANSCRIPT_STORE_KEY"
                    },
                strings = requireNotNull(extras[STRINGS_KEY]) { "ChatViewModel needs STRINGS_KEY" },
                chatDataSource = extras[CHAT_DATA_SOURCE_KEY],
                conversationsSource = extras[CONVERSATIONS_SOURCE_KEY],
                savedState = savedState,
                liveUpdateHandler = extras[LIVE_UPDATE_HANDLER_KEY],
                memoryRepository = extras[MEMORY_REPOSITORY_KEY],
                conversationsRepository = extras[CONVERSATIONS_REPOSITORY_KEY],
                taskRunner = DuaTaskRunner.shared,
            )
        }

        /**
         * Fallback factory for hosts without `DuaGenAIApplication` (`@Preview`,
         * a test harness Application). Same construction as the container's.
         */
        val Factory: ViewModelProvider.Factory =
            viewModelFactory {
                initializer { create(this) }
            }
    }
}
