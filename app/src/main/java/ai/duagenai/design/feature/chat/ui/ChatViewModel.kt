package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.core.common.AGENT_CHAT_ID
import ai.duagenai.design.core.common.chatPreviewText
import ai.duagenai.design.core.common.isOfficialAgentThread
import ai.duagenai.design.core.common.nowLabel
import ai.duagenai.design.core.common.shownChatTitle
import ai.duagenai.design.core.data.ArtifactsDataSource
import ai.duagenai.design.core.data.AutoAgentTurn
import ai.duagenai.design.core.data.CONTEXT_ACTION_RECALL
import ai.duagenai.design.core.data.CONTEXT_ACTION_REMEMBER
import ai.duagenai.design.core.data.ChannelRuleSink
import ai.duagenai.design.core.data.ChatDataSource
import ai.duagenai.design.core.data.ChatFilePayload
import ai.duagenai.design.core.data.ChatProgressEvent
import ai.duagenai.design.core.data.ChatReplyException
import ai.duagenai.design.core.data.ChatTranscriptStore
import ai.duagenai.design.core.data.ConversationsDataSource
import ai.duagenai.design.core.data.ConversationsRepository
import ai.duagenai.design.core.data.ConversationsUiState
import ai.duagenai.design.core.data.DuaTasksClient
import ai.duagenai.design.core.data.MemoryPageRules
import ai.duagenai.design.core.data.MemoryRepository
import ai.duagenai.design.core.data.MemoryUiState as MemoryLoadState
import ai.duagenai.design.core.data.OFFICIAL_AGENT_ID
import ai.duagenai.design.core.data.PendingAgentApproval
import ai.duagenai.design.core.data.RemoteArtifactsDataSource
import ai.duagenai.design.core.data.RemoteChatDataSource
import ai.duagenai.design.core.data.RemoteConversationsDataSource
import ai.duagenai.design.core.data.RemoteFilesDataSource
import ai.duagenai.design.core.data.RemoteMemoryDataSource
import ai.duagenai.design.core.data.RemoteSkillsDataSource
import ai.duagenai.design.core.data.RemoteTasksDataSource
import ai.duagenai.design.core.data.ReplyRun
import ai.duagenai.design.core.data.ReplySuggestionSink
import ai.duagenai.design.core.data.SpaceSaveEvents
import ai.duagenai.design.core.data.SpaceSaveSink
import ai.duagenai.design.core.data.SpaceSavedEvent
import ai.duagenai.design.core.data.chatConversationId
import ai.duagenai.design.core.data.chatHistoryBefore
import ai.duagenai.design.core.data.createTaskWithoutStarting
import ai.duagenai.design.core.data.fetchAgentConnectors
import ai.duagenai.design.core.data.isGeneratedPage
import ai.duagenai.design.core.data.isNewDuaChatId
import ai.duagenai.design.core.data.isOfficialAgentId
import ai.duagenai.design.core.data.safeChatErrorMessage
import ai.duagenai.design.core.data.serverConversationId
import ai.duagenai.design.core.model.AgentItem
import ai.duagenai.design.core.model.ArtifactItem
import ai.duagenai.design.core.model.ConversationItem
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.model.MemoryItem
import ai.duagenai.design.core.model.SavedMessage
import ai.duagenai.design.core.model.SkillItem
import ai.duagenai.design.core.network.ApiError
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import java.util.ArrayList
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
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
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/**
 * Which thread a [ChatViewModel] serves. Fixed for the ViewModel's life except
 * the fields [ChatViewModel.updateArgs] refreshes.
 *
 * @param seed the messages a thread starts with; previews only. Ignored when
 *   [initialMessage] is set (a new thread starts empty).
 * @param isNewThread the app just made this thread, so an empty one is really
 *   empty: its history check shows no loading or error.
 */
data class ChatArgs(
    val chatId: String,
    val chatTitle: String,
    val isGroup: Boolean = false,
    val isDuaAiConversation: Boolean = false,
    val conversationId: String? = null,
    val initialMessage: String? = null,
    val seed: List<SavedMessage> = emptyList(),
    val isNewThread: Boolean = false
)

/**
 * The user-facing sentences the ViewModel needs, resolved from `strings.xml`
 * by the route (a ViewModel holds no `Context`). Nothing here is a literal.
 */
data class ChatStrings(
    val timeout: String,
    val emptyReply: String,
    val interrupted: String,
    val replyFailed: String,
    val defaultConversationTitle: String,
    val actionFailed: String = "",
    /** The Memory and Recall chip labels, as the composer shows them (`quick_actions_memory` / `_recall`). */
    val memoryChip: String = "",
    val recallChip: String = "",
    /** Snackbars after a "Save to Memory?" card's Save. */
    val memorySaved: String = "",
    val memorySaveFailed: String = "",
    val liveUpdateComplete: String = "",
    val liveUpdateStopped: String = "",
    val liveUpdateFailed: String = "",
    val feedbackSaved: String = "",
    val feedbackFailed: String = "",
    val taskCreated: String = "",
    val taskFailed: String = "",
    /** Create task was refused before a request: another plan is being made, or the text is too long. */
    val taskPlanBusy: String = "",
    val taskTooLong: String = "",
    val voiceNoteBusy: String = "",
    /** Shown when a message is sent while signed out (no fake agent reply). */
    val signInRequired: String = "",
    val teamStepDone: String = "",
    val teamStepFailed: String = "",
    val teamStepSkipped: String = ""
)

/**
 * Bridge between [ChatViewModel] and Android OS Live Updates so ViewModels stay
 * decoupled from `Context` and `NotificationManager`.
 */
interface AgentLiveUpdateHandler {
    fun isAppInBackground(): Boolean

    fun postLiveUpdate(
        runId: String,
        agentName: String,
        stageLabel: String,
        progressPercent: Int,
        isComplete: Boolean,
        agentId: String?,
        chatId: String?
    )
}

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
        agentId: String?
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
    private val conversationsRepository: ConversationsRepository? = null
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

    private val _uiState = MutableStateFlow(
        ChatUiState(
            chatId = chatId,
            chatTitle = args.chatTitle,
            isGroup = args.isGroup,
            messages = transcriptStore.threads.value[chatId] ?: initialSeed,
            selectedMode = saved[KEY_MODE] ?: ChatModes.AUTO,
            selectedThinkingLevel = saved.get<String>(KEY_THINKING_LEVEL)?.takeIf { it in ChatThinkingLevels.all },
            replyLanguage = saved.get<String>(KEY_REPLY_LANGUAGE)?.takeIf { it in ChatReplyLanguages.all },
            contextChips = transcriptStore.draftFor(chatId).contextChips
                .ifEmpty { saved.get<ArrayList<String>>(KEY_CHIPS)?.toList().orEmpty() },
            attachmentThumbnails = transcriptStore.draftFor(chatId)
                .let { thumbnailsOf(it.pendingAttachments, it.contextChips) },
            failedPrompt = saved[KEY_RETRY],
            errorMessage = saved[KEY_ERROR],
            isOfficialAgent = isOfficialAgentThread(chatId) || args.isDuaAiConversation
        )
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

    /** Task ids whose start or cancel call is already in flight. A second tap does nothing. */
    private val startingTaskIds = HashSet<String>()
    private val cancellingTaskIds = HashSet<String>()

    /** The pending reply, so Stop can cancel it. */
    private var replyJob: Job? = null

    /** The reply the server is writing, as its conversation id and its [ReplyRun] id, so Stop can end it there. */
    private var serverRun: Pair<String, String>? = null

    /** A voice note being uploaded; its turn is sent when it ends. */
    private var voiceNoteJob: Job? = null

    /** Background post-stream server message ID backfill; cancelled on new reply or clear. */
    private var postStreamBackfillJob: Job? = null

    /** Active realtime sync job; cancelled and replaced when a newer event arrives for this thread. */
    private var realtimeRefreshJob: Job? = null

    /**
     * A realtime event that arrived while [postStreamBackfillJob] was still running. It is
     * replayed once the backfill has merged server IDs and hidden Regenerate's replaced rows.
     */
    private var pendingRealtimeRefresh = false
    private var pendingRealtimeConversationId: String? = null

    /** Decoupled message feedback lookup triggered after history loads. */
    private var feedbackJob: Job? = null

    /** True once Dua AI's reply bubble has started; later thoughts go onto that bubble, not the live card. */
    private var replyBubbleStarted = false
    private var started = false

    /** Synchronizes stream delta buffering and ordered flushes across IO and Main threads. */
    private val streamBufferLock = Any()
    private val pendingText = StringBuilder()
    private var pendingTextAgentId: String? = null
    private var pendingTextAgentName: String? = null
    private var pendingInitialThinking: String = ""
    private val pendingLiveThinking = StringBuilder()
    private val pendingReplyThinking = StringBuilder()
    private var pendingReplyThinkingAgentId: String? = null
    private var streamFlushJob: Job? = null
    private var hasFlushedCurrentTurn = false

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
                    pendingAttachments.clear()
                    if (_uiState.value.contextChips.isNotEmpty()) {
                        saved[KEY_CHIPS] = ArrayList<String>()
                        _uiState.update { it.copy(contextChips = emptyList(), attachmentThumbnails = emptyMap()) }
                    }
                }
            }
        }
        // The thread was cleared or its chat deleted elsewhere: a reply still running must not write into it.
        viewModelScope.launch {
            transcriptStore.threadClearEvents.collect { clearedId ->
                val clearedConversation = serverConversationId(clearedId)
                val isThisThread = clearedId == chatId ||
                    (clearedConversation != null && clearedConversation == activeServerConversationId())
                if (isThisThread && _uiState.value.isStreaming) {
                    resetStreamBuffers()
                    replyJob?.cancel()
                    replyJob = null
                    setStreaming(false)
                }
            }
        }
        if (memoryRepository != null) {
            viewModelScope.launch {
                memoryRepository.state.collect { memState ->
                    val list = (memState as? MemoryLoadState.Loaded)?.memories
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
    fun start(skills: Set<String>) {
        if (started) return
        started = true
        transcriptStore.ensure(chatId, initialSeed)
        syncMessages()
        restorePlanCards()
        if (sessionToken() != null) {
            viewModelScope.launch {
                try {
                    val fetched = withContext(ioDispatcher) {
                        fetchRemoteSkills(
                            if (isOfficialAgentThread(chatId) || isNewDuaChatId(chatId)) OFFICIAL_AGENT_ID else null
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
            launchReply(first, recordUser = true, skills = skills)
        } else {
            reloadHistory()
        }
    }

    /** Loads a saved thread's messages: on open, and again from the failed state's Retry. */
    fun reloadHistory() {
        if (_uiState.value.isLoadingHistory) return
        if (sessionToken() != null && isOfficialAgent &&
            (chatDataSource == null || conversationsSource != null)
        ) {
            // Dua AI: reload the saved thread from its server conversation.
            loadHistory(serverIdOf = { duaAiConversation(create = false) })
        } else if (sessionToken() != null && !isOfficialAgent && serverConversationId(chatId) != null) {
            // A local `dua-<uuid>` / `group_<uuid>` thread reads its server UUID.
            loadHistory(
                serverIdOf = { serverConversationId(chatId) },
                // The row exists, so the next send can carry its id.
                onFetched = { serverId -> if (serverId != chatId) savedConversationId = serverId }
            )
        }
    }

    /** Pending attachments keyed by their chip label in [ChatUiState.contextChips]. */
    private val pendingAttachments = LinkedHashMap<String, ChatAttachment>(
        transcriptStore.draftFor(chatId).pendingAttachments
    )

    /**
     * The file bytes of the last sent turn, kept in memory only (too big for the
     * saved-state Bundle) so Retry resends the photo too. Lost on process death:
     * a Retry then sends the text lines only.
     */
    private var lastTurnFiles: List<ChatFilePayload> = emptyList()
    private var lastTurnActions: List<String> = emptyList()
    private var lastTurnMemory: String? = null
    private var lastTurnReplacing: SavedMessage? = null
    private val uploadedAudioMeta = HashMap<String, Triple<String, String, Long>>()

    /**
     * Sends [text] (already the composer's draft) as a new user turn, merging any
     * attached file/media blocks into the prompt. Allows sending when [text] is
     * blank if at least one [ChatAttachment] is attached.
     * Returns false, doing nothing, when both text and attachments are empty or
     * while a reply is pending; the caller clears the draft only on true.
     */
    fun send(text: String, skills: Set<String>): Boolean {
        if (_uiState.value.isStreaming) return false
        val trimmed = text.trim()
        val activeAttachments = _uiState.value.contextChips.mapNotNull { pendingAttachments[it] }
        if (trimmed.isEmpty() && activeAttachments.isEmpty()) return false
        val attachmentBlocks = activeAttachments.joinToString("\n\n") { it.promptBlock }
        val combined = when {
            attachmentBlocks.isEmpty() -> trimmed
            trimmed.isEmpty() -> attachmentBlocks
            else -> "$attachmentBlocks\n\n$trimmed"
        }
        pendingAttachments.clear()
        val chips = _uiState.value.contextChips
        transcriptStore.clearDraft(chatId)
        val actions = buildList {
            if (strings.memoryChip.isNotEmpty() && strings.memoryChip in chips) add(CONTEXT_ACTION_REMEMBER)
            if (strings.recallChip.isNotEmpty() && strings.recallChip in chips) add(CONTEXT_ACTION_RECALL)
        }
        val memoryBlock = formatAttachedMemories(_uiState.value.attachedMemories)
        launchReply(
            combined,
            recordUser = true,
            skills = skills,
            files = activeAttachments.mapNotNull { it.file },
            contextActions = actions,
            memory = memoryBlock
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
        launchReply(
            text,
            recordUser = false,
            skills = skills,
            files = lastTurnFiles,
            contextActions = lastTurnActions,
            memory = lastTurnMemory,
            replacing = lastTurnReplacing
        )
    }

    /**
     * Stop: cancel the pending reply and drop the typing indicator. The user's
     * message stays in the thread; Agent simply does not answer it. Nothing is
     * re-sent. The server is told too: closing the connection does not end its work.
     */
    fun onStop() {
        flushPendingStreamDeltas(includeLiveThinking = false)
        val run = serverRun
        serverRun = null
        replyJob?.cancel()
        replyJob = null
        setStreaming(false)
        if (run != null) stopOnServer(conversationId = run.first, runId = run.second)
    }

    /** Runs outside [viewModelScope]: Stop on a chat's card closes this ViewModel right after [onStop]. */
    private fun stopOnServer(conversationId: String, runId: String) {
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

    /**
     * Returns once this thread has nothing left to do: no reply, no voice note on its
     * way and no approval the owner still has to answer. [ChatSessions] waits for it
     * before it closes a chat that was left.
     */
    internal suspend fun awaitWork() {
        while (true) {
            val running = listOfNotNull(voiceNoteJob, replyJob, postStreamBackfillJob).firstOrNull { it.isActive }
            if (running != null) {
                running.join()
                continue
            }
            if (_uiState.value.pendingApprovals.all { it.resolutionStatus != null }) return
            _uiState.first { state -> state.pendingApprovals.all { it.resolutionStatus != null } }
        }
    }

    /** Submits an owner Approve or Reject decision for a pending Agent approval card. */
    fun reviewApproval(approvalId: String, approve: Boolean) {
        val current = _uiState.value.pendingApprovals.firstOrNull { it.id == approvalId } ?: return
        if (current.submitting || current.resolutionStatus != null) return
        updateApproval(approvalId) { it.copy(submitting = true, errorMessage = null) }
        val actualSource = chatDataSource ?: remoteChat()
        viewModelScope.launch {
            try {
                val result = withContext(ioDispatcher) {
                    actualSource.submitAgentAction(approvalId = approvalId, approve = approve)
                }
                updateApproval(approvalId) {
                    it.copy(
                        submitting = false,
                        resolutionStatus = result.status,
                        resolutionText = result.text,
                        errorMessage = null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiError) {
                val message = if (e.timedOut) {
                    strings.timeout
                } else {
                    safeChatErrorMessage(e.userMessage)
                        ?: strings.actionFailed.ifEmpty { strings.replyFailed }
                }
                updateApproval(approvalId) { it.copy(submitting = false, errorMessage = message) }
            } catch (_: Exception) {
                updateApproval(approvalId) {
                    it.copy(
                        submitting = false,
                        errorMessage = strings.actionFailed.ifEmpty { strings.replyFailed }
                    )
                }
            }
        }
    }

    /** The MCP sheet opened (or Retry tapped): loads configured server names and tracks explicit load states. */
    fun loadConnectors() {
        if (sessionToken() == null) {
            _uiState.update {
                it.copy(
                    connectors = null,
                    connectorsLoadState = ConnectorsLoadState.SignedOut
                )
            }
            return
        }
        val current = _uiState.value.connectorsLoadState
        if (current == ConnectorsLoadState.Loading || current == ConnectorsLoadState.Loaded) return
        _uiState.update { it.copy(connectorsLoadState = ConnectorsLoadState.Loading) }
        viewModelScope.launch {
            val names = try {
                withContext(ioDispatcher) { fetchConnectors() }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update { it.copy(connectorsLoadState = ConnectorsLoadState.Failed) }
                return@launch
            }
            _uiState.update {
                it.copy(
                    connectors = names,
                    connectorsLoadState = ConnectorsLoadState.Loaded
                )
            }
        }
    }

    /** "Save to Memory?" card: saves [fact] through `POST /api/memories`, then drops the card. */
    fun saveMemoryFact(fact: String) {
        if (fact !in _uiState.value.pendingMemoryFacts || fact in _uiState.value.savingMemoryFacts) return
        _uiState.update { it.copy(savingMemoryFacts = it.savingMemoryFacts + fact) }
        viewModelScope.launch {
            val saved = try {
                saveToMemory(fact)
                true
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            }
            _uiState.update { state ->
                state.copy(
                    pendingMemoryFacts = if (saved) state.pendingMemoryFacts - fact else state.pendingMemoryFacts,
                    savingMemoryFacts = state.savingMemoryFacts - fact
                )
            }
            val message = if (saved) strings.memorySaved else strings.memorySaveFailed
            if (message.isNotEmpty()) _events.trySend(ChatUiEvent.ShowSnackbar(message))
        }
    }

    /** Saves [text], then tells the shared Memory list to reload, so the new memory shows there at once. */
    private suspend fun saveToMemory(text: String) {
        withContext(ioDispatcher) { saveMemory(text) }
        SpaceSaveEvents.emit(SpaceSavedEvent(SpaceSavedEvent.Target.Memory, id = ""))
    }

    /** "Save to Memory" action from a reply's More sheet: saves [text] through `POST /api/memories`. */
    fun saveMessageToMemory(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        if (sessionToken() == null) {
            if (strings.signInRequired.isNotEmpty()) _events.trySend(ChatUiEvent.ShowSnackbar(strings.signInRequired))
            return
        }
        viewModelScope.launch {
            val saved = try {
                saveToMemory(trimmed)
                true
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            }
            val message = if (saved) strings.memorySaved else strings.memorySaveFailed
            if (message.isNotEmpty()) _events.trySend(ChatUiEvent.ShowSnackbar(message))
        }
    }

    /**
     * Dua AI already saved something to Space in this reply: show its "Saved to
     * Artifacts/Memory" chip once (by id). A "Save to Memory?" card for the same
     * fact is dropped, so one save never asks twice.
     */
    private fun addSpaceSave(saved: SpaceSavedEvent) {
        // The newest canvas becomes the chat's context header.
        if (saved.target == SpaceSavedEvent.Target.Artifact) _uiState.update { it.copy(contextCanvas = saved) }
        _uiState.update { state ->
            if (state.spaceSaves.any { it.target == saved.target && it.id == saved.id }) {
                state
            } else {
                val title = saved.title.trim()
                state.copy(
                    spaceSaves = state.spaceSaves + saved,
                    pendingMemoryFacts = if (saved.target == SpaceSavedEvent.Target.Memory && title.isNotEmpty()) {
                        state.pendingMemoryFacts.filterNot { it.trim().equals(title, ignoreCase = true) }
                    } else {
                        state.pendingMemoryFacts
                    }
                )
            }
        }
    }

    /** "Save to Memory?" card: Not now. Nothing is saved. */
    fun dismissMemoryFact(fact: String) {
        _uiState.update { it.copy(pendingMemoryFacts = it.pendingMemoryFacts - fact) }
    }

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
    fun addContextChip(chip: String) {
        if (chip in _uiState.value.contextChips) return
        setChips(_uiState.value.contextChips + chip)
    }

    /** Adds or replaces a file/media attachment and its composer chip. Rejects oversized attachments. */
    fun addAttachment(attachment: ChatAttachment) {
        if (attachment.tooLarge) return
        val label = attachment.chipLabel.trim()
        if (label.isEmpty()) return
        pendingAttachments[label] = attachment
        val nextChips = if (label in _uiState.value.contextChips) {
            _uiState.value.contextChips
        } else {
            _uiState.value.contextChips + label
        }
        setChips(nextChips)
    }

    fun removeContextChip(chip: String) {
        pendingAttachments.remove(chip)
        setChips(_uiState.value.contextChips - chip)
    }

    /** Ensures loaded memories are populated when the user opens Attach Memory. */
    fun loadAvailableMemories() {
        val repo = memoryRepository ?: return
        if (sessionToken() == null) return
        viewModelScope.launch {
            runCatching { repo.load(showLoading = false) }
        }
    }

    /** Attaches or updates [memory] in the pending composer memory list. */
    fun attachMemory(memory: MemoryItem) {
        _uiState.update { state ->
            if (state.attachedMemories.any { it.id == memory.id } || state.attachedMemories.size >= 10) {
                state
            } else {
                state.copy(attachedMemories = state.attachedMemories + memory)
            }
        }
    }

    /** Removes an attached memory pill by id before sending. */
    fun detachMemory(memoryId: String) {
        _uiState.update { state ->
            state.copy(attachedMemories = state.attachedMemories.filterNot { it.id == memoryId })
        }
    }

    /** Rewrites [draft] with global memories (`POST /api/memories/enhance-prompt`). */
    fun enhancePrompt(
        draft: String,
        emptyMsg: String,
        failedMsg: String,
        appliedMsg: String,
        onApply: (String) -> Unit
    ) {
        val trimmed = draft.trim()
        if (trimmed.isEmpty()) {
            if (emptyMsg.isNotEmpty()) _events.trySend(ChatUiEvent.ShowSnackbar(emptyMsg))
            return
        }
        if (_uiState.value.enhancingPrompt || _uiState.value.isStreaming) return
        val memoryIds = _uiState.value.attachedMemories.map { it.id }
        _uiState.update { it.copy(enhancingPrompt = true) }
        viewModelScope.launch {
            try {
                val enhanced = withContext(ioDispatcher) {
                    enhancePromptFn?.invoke(trimmed, memoryIds)
                        ?: memoryRepository?.enhancePrompt(trimmed, memoryIds)
                        ?: RemoteMemoryDataSource().enhancePrompt(trimmed, memoryIds)
                }
                if (enhanced.isNotBlank()) {
                    onApply(enhanced)
                    if (appliedMsg.isNotEmpty()) _events.trySend(ChatUiEvent.ShowSnackbar(appliedMsg))
                } else if (failedMsg.isNotEmpty()) {
                    _events.trySend(ChatUiEvent.ShowSnackbar(failedMsg))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = (e as? ApiError)?.let { safeChatErrorMessage(it.userMessage) } ?: failedMsg
                if (msg.isNotEmpty()) _events.trySend(ChatUiEvent.ShowSnackbar(msg))
            } finally {
                _uiState.update { it.copy(enhancingPrompt = false) }
            }
        }
    }

    /** Queues a snackbar; the route shows it once. */
    fun showSnackbar(message: String) {
        _events.trySend(ChatUiEvent.ShowSnackbar(message))
    }

    /**
     * Refreshes the caller-owned fields that may change while the thread is
     * open (the nav host learns `isDuaAiConversation` once History loads).
     */
    fun updateArgs(chatTitle: String, isGroup: Boolean, isDuaAiConversation: Boolean, conversationId: String?) {
        this.chatTitle = chatTitle
        this.isDuaAiConversation = isDuaAiConversation
        this.conversationId = conversationId
        _uiState.update {
            it.copy(
                chatTitle = chatTitle,
                isGroup = isGroup,
                isOfficialAgent = isOfficialAgentThread(chatId) || isDuaAiConversation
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

    /** The preview pictures of the staged photos among [chips], keyed by chip label. */
    private fun thumbnailsOf(attachments: Map<String, ChatAttachment>, chips: List<String>): Map<String, ImageBitmap> =
        chips.mapNotNull { chip -> attachments[chip]?.previewImage?.let { chip to it } }.toMap()

    private fun setChips(chips: List<String>) {
        saved[KEY_CHIPS] = ArrayList(chips)
        transcriptStore.setDraftAttachments(chatId, chips, pendingAttachments)
        _uiState.update {
            it.copy(contextChips = chips, attachmentThumbnails = thumbnailsOf(pendingAttachments, chips))
        }
    }

    private fun setFailure(errorMessage: String?, failedPrompt: String?) {
        saved[KEY_ERROR] = errorMessage
        transcriptStore.setFailed(chatId, errorMessage != null)
        saved[KEY_RETRY] = failedPrompt
        _uiState.update { it.copy(errorMessage = errorMessage, failedPrompt = failedPrompt) }
    }

    private fun setStreaming(value: Boolean) {
        _uiState.update {
            val nextProgress = if (value) it.progressStatus else null
            val nextThinking = if (value) it.liveThinking else ""
            val nextSteps = if (value) it.liveSteps else emptyList()
            if (it.isStreaming == value && it.progressStatus == nextProgress && it.liveThinking == nextThinking &&
                it.liveSteps == nextSteps
            ) {
                it
            } else {
                it.copy(
                    isStreaming = value,
                    progressStatus = nextProgress,
                    liveThinking = nextThinking,
                    liveSteps = nextSteps
                )
            }
        }
    }

    /**
     * A Dua AI thought-summary chunk: buffered and flushed on a frame-paced cadence to the live
     * Thought card while no answer text has arrived, then to the reply bubble's own card.
     */
    private fun appendThinking(delta: String, agentId: String?) {
        if (delta.isEmpty()) return
        var flushNow = false
        synchronized(streamBufferLock) {
            if (!replyBubbleStarted && _uiState.value.isStreaming) {
                pendingLiveThinking.append(delta)
            } else {
                if (pendingReplyThinking.isNotEmpty() && pendingReplyThinkingAgentId != agentId) {
                    flushPendingStreamDeltasLocked(includeLiveThinking = true)
                }
                pendingReplyThinkingAgentId = agentId
                pendingReplyThinking.append(delta)
            }
            if (!hasFlushedCurrentTurn) {
                hasFlushedCurrentTurn = true
                flushNow = true
            } else {
                scheduleStreamFlushLocked()
            }
        }
        if (flushNow) {
            flushPendingStreamDeltas(includeLiveThinking = true)
        }
    }

    /**
     * Buffers an incoming answer chunk and flushes immediately on the first chunk of a turn,
     * on agent switches, or on the next frame-paced tick.
     */
    private fun bufferTextChunk(rawAgentId: String?, targetAgentId: String?, targetAgentName: String?, delta: String) {
        var flushNow = false
        synchronized(streamBufferLock) {
            if (pendingText.isNotEmpty() && pendingTextAgentId != targetAgentId) {
                flushPendingStreamDeltasLocked(includeLiveThinking = true)
            }
            var thoughts = ""
            if (rawAgentId == null && !replyBubbleStarted) {
                val bufferedLive = if (pendingLiveThinking.isNotEmpty()) {
                    pendingLiveThinking.toString().also { pendingLiveThinking.setLength(0) }
                } else {
                    ""
                }
                replyBubbleStarted = true
                _uiState.update { state ->
                    val combinedThinking = if (bufferedLive.isEmpty()) {
                        state.liveThinking
                    } else {
                        state.liveThinking +
                            bufferedLive
                    }
                    thoughts = thoughtCardText(state.liveSteps, combinedThinking)
                    state.copy(liveThinking = "", liveSteps = emptyList(), progressStatus = null)
                }
            } else if (rawAgentId == null) {
                thoughts = _uiState.value.liveCardText
            }
            if (pendingText.isEmpty()) {
                pendingTextAgentId = targetAgentId
                pendingTextAgentName = targetAgentName
                pendingInitialThinking = thoughts
            } else if (thoughts.isNotEmpty() && pendingInitialThinking.isEmpty()) {
                pendingInitialThinking = thoughts
            }
            if (delta.isNotEmpty()) {
                pendingText.append(delta)
            }
            if (!hasFlushedCurrentTurn) {
                hasFlushedCurrentTurn = true
                flushNow = true
            } else {
                scheduleStreamFlushLocked()
            }
        }
        if (flushNow) {
            flushPendingStreamDeltas(includeLiveThinking = true)
        }
    }

    private fun scheduleStreamFlushLocked() {
        if (streamFlushJob?.isActive == true) return
        streamFlushJob = viewModelScope.launch {
            delay(STREAM_FLUSH_INTERVAL_MS)
            flushPendingStreamDeltas(includeLiveThinking = true)
        }
    }

    private fun resetStreamBuffers() {
        synchronized(streamBufferLock) {
            streamFlushJob?.cancel()
            streamFlushJob = null
            pendingText.setLength(0)
            pendingTextAgentId = null
            pendingTextAgentName = null
            pendingInitialThinking = ""
            pendingLiveThinking.setLength(0)
            pendingReplyThinking.setLength(0)
            pendingReplyThinkingAgentId = null
            hasFlushedCurrentTurn = false
        }
    }

    /** Flushes any buffered text and thinking deltas in strict order. */
    private fun flushPendingStreamDeltas(includeLiveThinking: Boolean = true) {
        synchronized(streamBufferLock) {
            flushPendingStreamDeltasLocked(includeLiveThinking)
        }
    }

    private fun flushPendingStreamDeltasLocked(includeLiveThinking: Boolean) {
        streamFlushJob?.cancel()
        streamFlushJob = null

        val liveThinkingChunk = if (pendingLiveThinking.isNotEmpty()) {
            pendingLiveThinking.toString().also { pendingLiveThinking.setLength(0) }
        } else {
            ""
        }
        val textChunk = if (pendingText.isNotEmpty()) {
            pendingText.toString().also { pendingText.setLength(0) }
        } else {
            ""
        }
        val textAgentId = pendingTextAgentId
        val textAgentName = pendingTextAgentName
        val initialThinking = pendingInitialThinking
        if (textChunk.isNotEmpty()) {
            pendingTextAgentId = null
            pendingTextAgentName = null
            pendingInitialThinking = ""
        }
        val replyThinkingChunk = if (pendingReplyThinking.isNotEmpty()) {
            pendingReplyThinking.toString().also { pendingReplyThinking.setLength(0) }
        } else {
            ""
        }
        val replyThinkingAgentId = pendingReplyThinkingAgentId
        if (replyThinkingChunk.isNotEmpty()) {
            pendingReplyThinkingAgentId = null
        }

        if (includeLiveThinking && liveThinkingChunk.isNotEmpty()) {
            _uiState.update { state ->
                if (state.isStreaming && !replyBubbleStarted) {
                    state.copy(liveThinking = state.liveThinking + liveThinkingChunk)
                } else {
                    state
                }
            }
        }

        var updatedTranscript = false
        if (textChunk.isNotEmpty()) {
            transcriptStore.appendOrUpdateStreaming(
                chatId = chatId,
                agentId = textAgentId,
                agentName = textAgentName,
                delta = textChunk,
                timeProvider = ::nowLabel,
                thinking = initialThinking
            )
            updatedTranscript = true
        }
        if (replyThinkingChunk.isNotEmpty()) {
            transcriptStore.appendThinking(chatId, replyThinkingChunk, replyThinkingAgentId)
            updatedTranscript = true
        }
        if (updatedTranscript) {
            syncMessages()
        }
    }

    /** One entry per step id: a later event (e.g. its `done` label) replaces the earlier one in place. */
    private fun upsertStep(steps: List<ChatProgressEvent>, event: ChatProgressEvent): List<ChatProgressEvent> {
        val index = steps.indexOfFirst { it.step == event.step }
        return if (index < 0) steps + event else steps.toMutableList().also { it[index] = event }
    }

    private fun updateApproval(approvalId: String, transform: (PendingAgentApproval) -> PendingAgentApproval) {
        _uiState.update { state ->
            state.copy(
                pendingApprovals = state.pendingApprovals.map { item ->
                    if (item.id == approvalId) transform(item) else item
                }
            )
        }
    }

    private fun upsertApproval(approval: PendingAgentApproval) {
        _uiState.update { state ->
            val index = state.pendingApprovals.indexOfFirst { it.id == approval.id }
            val updated = if (index >= 0) {
                state.pendingApprovals.toMutableList().apply { set(index, approval) }
            } else {
                state.pendingApprovals + approval
            }
            state.copy(pendingApprovals = updated)
        }
    }

    private fun conversations(): ConversationsDataSource = conversationsSource ?: remoteConversations()

    private fun loadHistory(serverIdOf: suspend () -> String?, onFetched: (String) -> Unit = {}) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingHistory = !isNewThread, historyLoadFailed = false) }
            try {
                val serverId = serverIdOf() ?: return@launch
                val (saved, pins) = coroutineScope {
                    val messagesDeferred = async(ioDispatcher) { conversations().fetchMessages(serverId) }
                    val pinsDeferred = async(ioDispatcher) {
                        runCatching { conversations().fetchPinnedMessages(serverId) }
                            .onFailure { if (it is CancellationException) throw it }
                            .getOrDefault(emptyList())
                    }
                    messagesDeferred.await() to pinsDeferred.await()
                }
                val pinIds = pins.mapNotNull { it.serverId }.toSet()
                val enriched = if (pinIds.isEmpty()) {
                    saved
                } else {
                    saved.map { msg ->
                        if (msg.serverId != null && msg.serverId in pinIds) msg.copy(pinned = true) else msg
                    }
                }
                onFetched(serverId)
                // Not `ensure`: the thread was already seeded, so `ensure`
                // would drop the fetched history.
                if (enriched.isNotEmpty()) transcriptStore.replaceIfEmpty(chatId, enriched)
                // The chat may have been left while a reply was on its way: the
                // phone's copy then ends at the question. Not during a new turn.
                if (!_uiState.value.isStreaming) transcriptStore.addMissedMessages(chatId, enriched)
                saved.forEach { msg ->
                    msg.serverId?.let { id -> transcriptStore.setMessagePinned(chatId, id, id in pinIds) }
                }
                syncMessages()
                _uiState.update { it.copy(pinnedMessages = pins) }
                val latestAgentMsgId = saved.lastOrNull { it.who == SavedMessage.AGENT }?.serverId
                if (!latestAgentMsgId.isNullOrBlank()) {
                    feedbackJob?.cancel()
                    feedbackJob = viewModelScope.launch {
                        val existingRating = runCatching {
                            withContext(ioDispatcher) { conversations().fetchMessageFeedback(latestAgentMsgId) }
                        }.onFailure { if (it is CancellationException) throw it }.getOrNull()
                        if (existingRating != null) {
                            _uiState.update {
                                it.copy(feedbackRatings = it.feedbackRatings + (latestAgentMsgId to existingRating))
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // A 404 is a thread that was never saved: it really is empty.
                val neverSaved = (e as? ApiError)?.status == 404
                _uiState.update { it.copy(historyLoadFailed = !isNewThread && !neverSaved) }
            } finally {
                _uiState.update { it.copy(isLoadingHistory = false) }
            }
        }
    }

    /**
     * The server conversation of the one Dua AI thread: the owner's existing
     * `dua-ai` conversation, or (when [create]) a new one. Its UUID goes to
     * the engine as `conversation_id`, which makes the engine save the turn in
     * `dua_messages`. With [create], null on any failure: the chat still works,
     * the turn is just not saved. Without it a failed lookup is thrown, so it is
     * not mistaken for "no conversation".
     */
    private suspend fun findOrCreateDuaAiConversation(create: Boolean): String? = try {
        savedConversationId?.takeIf { serverConversationId(it) == it }?.let { return it }
        val cached = (conversationsRepository?.state?.value as? ConversationsUiState.Loaded)
            ?.conversations
            ?.firstOrNull { isOfficialAgentId(it.agentId) && serverConversationId(it.id) == it.id }
        if (cached != null) {
            serverConversationId(cached.id)?.also { savedConversationId = it }?.let { return it }
        }
        val found = withContext(ioDispatcher) {
            val conversations = conversations()
            conversations.fetch(null as String?)
                .firstOrNull { isOfficialAgentId(it.agentId) && serverConversationId(it.id) == it.id }
                ?.let { it to false }
                ?: if (create) {
                    conversations.add(
                        ConversationItem(
                            id = java.util.UUID.randomUUID().toString(),
                            title = chatTitle.trim().take(200).ifBlank { strings.defaultConversationTitle },
                            agentId = OFFICIAL_AGENT_ID
                        )
                    ) to true
                } else {
                    null
                }
        }
        found?.let { (item, created) ->
            serverConversationId(item.id)?.also {
                savedConversationId = it
                if (created) onConversationSaved?.invoke()
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        if (!create) throw e
        null
    }

    private suspend fun duaAiConversation(create: Boolean): String? {
        // A Dua AI conversation opened from History already is its server row.
        serverConversationId(chatId)?.takeIf { it == chatId }?.let {
            savedConversationId = it
            return it
        }
        // A new Dua thread (`dua-<uuid>`) keeps its own conversation, never
        // the oldest Dua AI one.
        if (isNewDuaChatId(chatId)) return newDuaThreadConversation(create)
        return findOrCreateDuaAiConversation(create)
    }

    /**
     * The server conversation of a new Dua thread, saved under the UUID in its
     * `dua-<uuid>` id with agent `dua-ai`. Without [create] it only names that
     * UUID, so History can load a row that may exist; the next send creates
     * it (idempotent: the backend returns the existing row for a repeated id).
     */
    private suspend fun newDuaThreadConversation(create: Boolean): String? {
        if (!create) return serverConversationId(chatId)
        return try {
            val stored = withContext(ioDispatcher) {
                conversations().add(
                    ConversationItem(
                        id = chatId,
                        title = chatTitle.trim().take(200).ifBlank { strings.defaultConversationTitle },
                        agentId = OFFICIAL_AGENT_ID
                    )
                )
            }
            serverConversationId(stored.id)?.also {
                savedConversationId = it
                onConversationSaved?.invoke()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Creates this thread's server conversation (idempotent: the backend
     * returns the existing row for a repeated id) and returns its UUID, or
     * null when the thread has no server id or the save failed.
     */
    private suspend fun ensureServerConversation(): String? {
        if (isOfficialAgent) return duaAiConversation(create = true)
        val localId = serverConversationId(chatId) ?: return null
        if (localId == chatId) return null
        return try {
            val stored = withContext(ioDispatcher) {
                conversations().add(
                    ConversationItem(
                        id = chatId,
                        title = chatTitle.trim().take(200).ifBlank { strings.defaultConversationTitle }
                    )
                )
            }
            serverConversationId(stored.id)?.also {
                savedConversationId = it
                onConversationSaved?.invoke()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    private fun launchReply(
        text: String,
        recordUser: Boolean,
        skills: Set<String>,
        files: List<ChatFilePayload> = emptyList(),
        contextActions: List<String> = emptyList(),
        userAudioPath: String? = null,
        memory: String? = null,
        /** The reply this turn answers again (Regenerate): it stays until the new text starts, then gives way. */
        replacing: SavedMessage? = null
    ) {
        // Guarded twice over: blank text, or a reply still in flight.
        if (text.isEmpty() || _uiState.value.isStreaming) return
        lastTurnFiles = files
        lastTurnActions = contextActions
        lastTurnMemory = memory
        lastTurnReplacing = replacing
        val official = isOfficialAgent
        // A Dua AI turn that @mentions one of the user's own agents goes to the
        // Node chat, where that agent answers in this same conversation.
        val viaApi = official && mentionsOtherAgent(text, mentionAgents)
        _uiState.update {
            it.copy(
                agentSuggestion = null,
                liveThinking = "",
                liveSteps = emptyList(),
                spaceSaves = emptyList(),
                replySuggestions = emptyList()
            )
        }
        // What the user saw before this turn, read BEFORE the new bubble is
        // appended. Every thread sends it: neither backend keeps the turns.
        val history = chatHistoryBefore(
            transcript = transcriptStore.threads.value[chatId].orEmpty()
                .let { shown -> if (replacing == null) shown else shown.takeWhile { it.localId != replacing.localId } },
            text = text,
            alreadyRecorded = !recordUser,
            skipAgentText = AGENT_REPLY
        )
        if (recordUser) {
            transcriptStore.append(chatId, SavedMessage(SavedMessage.USER, text, nowLabel(), audioPath = userAudioPath))
            syncMessages()
            setChips(emptyList())
            _uiState.update { it.copy(attachedMemories = emptyList()) }
        }
        setFailure(null, null)
        setStreaming(true)
        // Offline until there is a session or an injected source.
        val source = chatDataSource
        val useLive = source != null || sessionToken() != null
        val runId = "chat-run-$chatId-${System.nanoTime()}"
        replyJob?.cancel()
        postStreamBackfillJob?.cancel()
        postStreamBackfillJob = null
        // A refresh started before this turn must not land after it and merge stale rows.
        realtimeRefreshJob?.cancel()
        realtimeRefreshJob = null
        replyBubbleStarted = false
        resetStreamBuffers()
        replyJob = viewModelScope.launch {
            var postedLiveUpdate = false
            var cancelledByUser = false
            var failedRun = false
            // A thread the app made (`dua-<uuid>`, `group_<uuid>`) is created on
            // the server before its first send, so the backend saves every
            // message. Only for a signed-in user on the real source (or an
            // injected test source together with an injected conversations one).
            val serverId = conversationId ?: savedConversationId
                ?: if (useLive && sessionToken() != null &&
                    (source == null || conversationsSource != null)
                ) {
                    ensureServerConversation()
                } else {
                    null
                }
            if (!useLive) {
                // Signed out: there is no agent to answer. Say so plainly. This is the
                // error line, not an agent message, so nothing is written to the transcript.
                setStreaming(false)
                setFailure(strings.signInRequired.ifEmpty { strings.replyFailed }, null)
                return@launch
            }
            val actualSource = source ?: remoteChat()
            var streamedAny = false
            var toReplace = replacing
            val replyRun = ReplyRun(java.util.UUID.randomUUID().toString())
            val stoppable = chatConversationId(serverId, if (official) AGENT_CHAT_ID else chatId)
                ?.takeIf { sessionToken() != null }?.let { it to replyRun.id }
            serverRun = stoppable
            try {
                // Space saves and quick replies of THIS reply come back through their sinks.
                val replySink = ReplySuggestionSink { replies ->
                    if (official) _uiState.update { it.copy(replySuggestions = replies) }
                }
                // A rule Dua saved for this channel (`channel_rule_saved`) shows as "Rule saved".
                val ruleSink = ChannelRuleSink { rule -> if (official) _events.trySend(ChatUiEvent.RuleSaved(rule)) }
                // The agent Dua AI chose for THIS reply (`agent_selected`); its text deltas are untagged like Dua AI's own.
                var chosenAgent: Pair<String, String>? = null
                val autoAgent = if (official && !viaApi && _uiState.value.autoAgent) {
                    AutoAgentTurn(
                        previousAgentId = history.lastOrNull { it.who == SavedMessage.AGENT }?.agentId
                            ?.takeUnless { isOfficialAgentId(it) },
                        onSelected = { id, name -> chosenAgent = id to name }
                    )
                } else {
                    EmptyCoroutineContext
                }
                withContext(
                    ioDispatcher + SpaceSaveSink { saved -> if (official) addSpaceSave(saved) } + replySink + ruleSink +
                        autoAgent + replyRun
                ) {
                    actualSource.streamMessage(
                        // Every Dua AI thread goes to the engine, whose route id
                        // is the home thread's; the transcript stays under chatId.
                        chatId = if (official) AGENT_CHAT_ID else chatId,
                        text = text,
                        skills = skills,
                        history = history,
                        conversationId = serverId,
                        agentMode = if (official && !viaApi) ChatModes.wireValue(_uiState.value.selectedMode) else null,
                        thinkingLevel = if (official &&
                            !viaApi
                        ) {
                            ChatThinkingLevels.wireValue(_uiState.value.selectedThinkingLevel)
                        } else {
                            null
                        },
                        replyLanguage = if (official &&
                            !viaApi
                        ) {
                            ChatReplyLanguages.wireValue(_uiState.value.replyLanguage)
                        } else {
                            null
                        },
                        files = files,
                        onSuggestion = { suggestion ->
                            if (official) _uiState.update { it.copy(agentSuggestion = suggestion) }
                        },
                        viaApi = viaApi,
                        // Memory / Recall go to Dua AI's engine only; an @mention turn goes to Node.
                        contextActions = if (official && !viaApi) contextActions else emptyList(),
                        memory = memory,
                        onMemoryFact = { fact ->
                            if (official) {
                                _uiState.update { state ->
                                    if (fact in state.pendingMemoryFacts) {
                                        state
                                    } else {
                                        state.copy(pendingMemoryFacts = state.pendingMemoryFacts + fact)
                                    }
                                }
                            }
                        },
                        // Thought summaries: Dua AI's own run only (agentId null), also when a chosen agent answers.
                        onThinking = { agentId, _, delta ->
                            if (official && agentId == null) appendThinking(delta, chosenAgent?.first)
                        },
                        onChunk = { agentId, agentName, delta ->
                            toReplace?.let(::removeReplaced)
                            toReplace = null
                            streamedAny = true
                            bufferTextChunk(
                                rawAgentId = agentId,
                                targetAgentId = agentId ?: chosenAgent?.first,
                                targetAgentName = if (agentId == null) chosenAgent?.second else agentName,
                                delta = delta
                            )
                        },
                        // agent_done is emitted per agent; flush any buffered text for that agent while streaming stays active.
                        onAgentDone = { _, _ -> flushPendingStreamDeltas(includeLiveThinking = true) },
                        onProgress = { progress ->
                            val isTeamProgress = progress.step.startsWith("team:")
                            val teamStatus = if (isTeamProgress) {
                                when (progress.state) {
                                    "done" -> strings.teamStepDone
                                    "failed" -> strings.teamStepFailed
                                    "skipped" -> strings.teamStepSkipped
                                    else -> ""
                                }
                            } else {
                                ""
                            }
                            val displayedProgress = if (teamStatus.isNotBlank()) {
                                progress.copy(label = "${progress.label} · $teamStatus")
                            } else {
                                progress
                            }
                            var updatedStepsCount = 0
                            var doneStepsCount = 0
                            _uiState.update { state ->
                                if (!state.isStreaming) {
                                    state
                                } else if (displayedProgress.step == "wait" && !state.progressStatus.isNullOrBlank()) {
                                    updatedStepsCount = state.liveSteps.size
                                    doneStepsCount = state.liveSteps.count { it.state == "done" }
                                    state
                                } else {
                                    val nextSteps = if ((official || isTeamProgress) &&
                                        displayedProgress.step != "wait"
                                    ) {
                                        upsertStep(state.liveSteps, displayedProgress)
                                    } else {
                                        state.liveSteps
                                    }
                                    updatedStepsCount = nextSteps.size
                                    doneStepsCount = nextSteps.count { it.state == "done" }
                                    state.copy(
                                        progressStatus = displayedProgress.label,
                                        liveSteps = nextSteps
                                    )
                                }
                            }
                            val handler = liveUpdateHandler
                            val isMultiStep = updatedStepsCount > 1
                            if (!isTeamProgress && handler != null && (handler.isAppInBackground() || isMultiStep)) {
                                val pct = if (updatedStepsCount <= 1) {
                                    25
                                } else {
                                    ((doneStepsCount * 85) / updatedStepsCount).coerceIn(20, 90)
                                }
                                postedLiveUpdate = true
                                handler.postLiveUpdate(
                                    runId = runId,
                                    agentName = shownChatTitle(chatTitle),
                                    stageLabel = displayedProgress.label,
                                    progressPercent = pct,
                                    isComplete = false,
                                    agentId = if (official) OFFICIAL_AGENT_ID else null,
                                    chatId = chatId
                                )
                            }
                        },
                        onApproval = { approval ->
                            streamedAny = true
                            upsertApproval(approval)
                        }
                    )
                }
            } catch (e: CancellationException) {
                cancelledByUser = true
                throw e
            } catch (e: ChatReplyException) {
                failedRun = true
                // An empty or broken stream is a failed reply, never an empty
                // success. Retry only when nothing was shown.
                setFailure(
                    errorMessage = when (e.reason) {
                        ChatReplyException.Reason.EMPTY_REPLY -> strings.emptyReply
                        ChatReplyException.Reason.INTERRUPTED -> strings.interrupted
                    },
                    failedPrompt = text.takeIf { !streamedAny }
                )
            } catch (e: ApiError) {
                failedRun = true
                // The server's message even after a partial reply (the partial
                // text stays); a trace- or token-like one becomes the generic
                // sentence. Retry only when nothing arrived.
                setFailure(
                    errorMessage = if (e.timedOut) {
                        strings.timeout
                    } else {
                        safeChatErrorMessage(e.userMessage) ?: strings.replyFailed
                    },
                    failedPrompt = text.takeIf { e.retryable && !streamedAny }
                )
            } catch (_: Exception) {
                failedRun = true
                // A raw exception message can hold a trace or a token, so it is
                // never shown; the generic strings.xml sentence is.
                if (!streamedAny) setFailure(strings.replyFailed, text)
            } finally {
                if (serverRun === stoppable) serverRun = null
                flushPendingStreamDeltas(includeLiveThinking = !cancelledByUser && !failedRun)
                setStreaming(false)
                if (postedLiveUpdate) {
                    val doneLabel = when {
                        cancelledByUser -> strings.liveUpdateStopped
                        failedRun -> strings.liveUpdateFailed
                        else -> strings.liveUpdateComplete
                    }.ifBlank { chatTitle }
                    liveUpdateHandler?.postLiveUpdate(
                        runId = runId,
                        agentName = shownChatTitle(chatTitle),
                        stageLabel = doneLabel,
                        progressPercent = 100,
                        isComplete = true,
                        agentId = if (official) OFFICIAL_AGENT_ID else null,
                        chatId = chatId
                    )
                }
                if (!failedRun && !cancelledByUser && streamedAny && !serverId.isNullOrBlank()) {
                    val backfillLimit = if (replacing != null) {
                        POST_STREAM_REPLACE_FETCH_LIMIT
                    } else {
                        POST_STREAM_BACKFILL_LIMIT
                    }
                    postStreamBackfillJob?.cancel()
                    // Realtime refreshes wait for this backfill (see [refreshFromRealtime]).
                    realtimeRefreshJob?.cancel()
                    realtimeRefreshJob = null
                    postStreamBackfillJob = viewModelScope.launch {
                        try {
                            val saved = withContext(ioDispatcher) {
                                conversations().fetchMessages(serverId, limit = backfillLimit)
                            }
                            // Cleared meanwhile (for example from the agent profile): do not bring it back.
                            if (!transcriptStore.threads.value[chatId].isNullOrEmpty()) {
                                transcriptStore.mergeServerMessageIds(chatId, saved)
                                if (replacing != null) hideReplacedRows(saved, prompt = text, replaced = replacing)
                                syncMessages()
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                        } finally {
                            // This backfill is done: stop counting it as active before replaying.
                            val self = coroutineContext[Job]
                            if (postStreamBackfillJob === self) postStreamBackfillJob = null
                            replayPendingRealtimeRefresh(self)
                        }
                    }
                }
            }
        }
    }

    /** Submits thumbs up/down (or clears) for one persisted assistant message (`POST /api/messages/:id/feedback`). */
    fun submitFeedback(message: SavedMessage, targetRating: String) {
        val messageId = message.serverId?.takeIf { it.isNotBlank() } ?: return
        if (messageId in _uiState.value.feedbackBusyIds) return
        val currentRating = _uiState.value.feedbackRatings[messageId]
        val nextRating = if (currentRating == targetRating) null else targetRating
        val wireKind = when (nextRating) {
            "up" -> "thumbs_up"
            "down" -> "thumbs_down"
            else -> "thumbs_cleared"
        }
        _uiState.update { state ->
            val nextMap = if (nextRating ==
                null
            ) {
                state.feedbackRatings - messageId
            } else {
                state.feedbackRatings + (messageId to nextRating)
            }
            state.copy(
                feedbackRatings = nextMap,
                feedbackBusyIds = state.feedbackBusyIds + messageId
            )
        }
        viewModelScope.launch {
            try {
                withContext(ioDispatcher) {
                    conversations().submitMessageFeedback(messageId, wireKind)
                }
                if (strings.feedbackSaved.isNotEmpty() && nextRating != null) {
                    _events.trySend(ChatUiEvent.ShowSnackbar(strings.feedbackSaved))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { state ->
                    val reverted = if (currentRating ==
                        null
                    ) {
                        state.feedbackRatings - messageId
                    } else {
                        state.feedbackRatings + (messageId to currentRating)
                    }
                    state.copy(feedbackRatings = reverted)
                }
                val msg = (e as? ApiError)?.let { safeChatErrorMessage(it.userMessage) }
                    ?: strings.feedbackFailed.ifEmpty { strings.replyFailed }
                _events.trySend(ChatUiEvent.ShowSnackbar(msg))
            } finally {
                _uiState.update { state -> state.copy(feedbackBusyIds = state.feedbackBusyIds - messageId) }
            }
        }
    }

    /** Takes the regenerated reply out of the thread; found by its local id, since a refresh may have given it a server id. */
    private fun removeReplaced(replaced: SavedMessage) {
        val row =
            transcriptStore.threads.value[chatId].orEmpty().firstOrNull { it.localId == replaced.localId } ?: return
        row.serverId?.takeIf { it.isNotBlank() }?.let { transcriptStore.hideServerRows(listOf(it)) }
        transcriptStore.removeMessage(chatId, row)
    }

    /** The server saved the prompt a second time and kept the old reply: neither belongs in the open thread. */
    private fun hideReplacedRows(saved: List<SavedMessage>, prompt: String, replaced: SavedMessage) {
        val shown = transcriptStore.threads.value[chatId].orEmpty().mapNotNull { it.serverId }.toSet()
        transcriptStore.hideServerRows(
            saved.filter { row ->
                row.serverId !in shown && when (row.who) {
                    SavedMessage.USER -> row.text.trim() == prompt.trim()
                    else -> row.text.trim() == replaced.text.trim()
                }
            }.mapNotNull { it.serverId }
        )
    }

    /** Marks a reply as regenerated (`POST /api/messages/:id/feedback`) and resends the preceding prompt; the new reply takes its place. */
    fun regenerateReply(message: SavedMessage, skills: Set<String>) {
        if (_uiState.value.isStreaming) return
        val msgs = _uiState.value.messages
        val msgIndex = msgs.indexOf(message)
        val prompt = msgs.take(if (msgIndex >= 0) msgIndex else msgs.size)
            .lastOrNull { it.who == SavedMessage.USER }?.text?.trim().orEmpty()
        if (prompt.isEmpty()) return
        val messageId = message.serverId?.takeIf { it.isNotBlank() }
        if (messageId != null && sessionToken() != null) {
            viewModelScope.launch {
                runCatching {
                    withContext(ioDispatcher) { conversations().submitMessageFeedback(messageId, "regenerate") }
                }
            }
        }
        launchReply(
            prompt,
            recordUser = false,
            skills = skills,
            files = lastTurnFiles,
            contextActions = lastTurnActions,
            replacing = message
        )
    }

    /** Loads the owner's recent Dua AI tasks for the header Task History drawer (`GET /api/tasks`). */
    fun loadTaskHistory() {
        if (sessionToken() == null) return
        _uiState.update { it.copy(taskHistoryLoading = true) }
        viewModelScope.launch {
            try {
                val tasks = withContext(ioDispatcher) { tasksDataSource.fetchAll() }
                _uiState.update { it.copy(taskHistory = tasks, taskHistoryLoading = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update { it.copy(taskHistoryLoading = false) }
            }
        }
    }

    /**
     * Plans a Dua AI task (`POST /api/tasks`) and shows a plan card. Does not start it.
     * The owner starts it with [startTask] or leaves it with [cancelPlan].
     */
    fun createTaskPlan(prompt: String) {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty() || !isOfficialAgent) return
        val refused = when {
            sessionToken() == null -> strings.signInRequired
            trimmed.length > TASK_PROMPT_MAX -> strings.taskTooLong
            _uiState.value.planCards.any { it.phase == PlanCardPhase.Planning } -> strings.taskPlanBusy
            else -> null
        }
        if (refused != null) {
            if (refused.isNotEmpty()) _events.trySend(ChatUiEvent.ShowSnackbar(refused))
            return
        }
        val key = java.util.UUID.randomUUID().toString()
        _uiState.update { state ->
            state.copy(
                planCards = state.planCards + PlanCardUi(
                    key = key,
                    taskId = null,
                    title = chatPreviewText(trimmed).ifBlank { trimmed },
                    steps = emptyList(),
                    phase = PlanCardPhase.Planning
                )
            )
        }
        viewModelScope.launch {
            try {
                val created = withContext(ioDispatcher) { createTaskWithoutStarting(tasksDataSource, trimmed) }
                rememberPlanId(created.id)
                _uiState.update { state ->
                    state.copy(
                        planCards = state.planCards.map { card ->
                            if (card.key == key) planCardFromTask(created, key = key) else card
                        },
                        taskHistory = listOf(created) + state.taskHistory.filterNot { it.id == created.id }
                    )
                }
                if (strings.taskCreated.isNotEmpty()) _events.trySend(ChatUiEvent.ShowSnackbar(strings.taskCreated))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { state -> state.copy(planCards = state.planCards.filterNot { it.key == key }) }
                val msg = (e as? ApiError)?.let { safeChatErrorMessage(it.userMessage) }
                    ?: strings.taskFailed.ifEmpty { strings.replyFailed }
                _events.trySend(ChatUiEvent.ShowSnackbar(msg))
            }
        }
    }

    /** Starts one waiting plan (`POST /api/tasks/:id/start`). A second tap while the first is in flight does nothing. */
    fun startTask(taskId: String) {
        if (taskId.isBlank() || sessionToken() == null || !isOfficialAgent) return
        val card = _uiState.value.planCards.firstOrNull { it.taskId == taskId } ?: return
        if (card.phase != PlanCardPhase.Ready) return
        if (taskId in cancellingTaskIds) return
        if (!startingTaskIds.add(taskId)) return
        viewModelScope.launch {
            try {
                val started = withContext(ioDispatcher) { tasksDataSource.start(taskId) }
                applyTaskToCards(started)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = (e as? ApiError)?.let { safeChatErrorMessage(it.userMessage) }
                    ?: strings.taskFailed.ifEmpty { strings.replyFailed }
                _events.trySend(ChatUiEvent.ShowSnackbar(msg))
            } finally {
                startingTaskIds.remove(taskId)
            }
        }
    }

    /**
     * Cancels a waiting plan (`POST /api/tasks/:id/cancel`). The task stays unstarted.
     * Does not call start.
     */
    fun cancelPlan(taskId: String) {
        if (taskId.isBlank() || sessionToken() == null || !isOfficialAgent) return
        val card = _uiState.value.planCards.firstOrNull { it.taskId == taskId } ?: return
        if (card.phase != PlanCardPhase.Ready) return
        if (taskId in startingTaskIds) return
        if (!cancellingTaskIds.add(taskId)) return
        viewModelScope.launch {
            try {
                val cancelled = withContext(ioDispatcher) { tasksDataSource.cancel(taskId) }
                applyTaskToCards(cancelled)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = (e as? ApiError)?.let { safeChatErrorMessage(it.userMessage) }
                    ?: strings.taskFailed.ifEmpty { strings.replyFailed }
                _events.trySend(ChatUiEvent.ShowSnackbar(msg))
            } finally {
                cancellingTaskIds.remove(taskId)
            }
        }
    }

    private fun rememberPlanId(taskId: String) {
        transcriptStore.rememberPlanTask(chatId, taskId)
        val current = saved.get<ArrayList<String>>(KEY_PLAN_IDS) ?: arrayListOf()
        if (taskId !in current) saved[KEY_PLAN_IDS] = ArrayList(current + taskId)
    }

    private fun knownPlanIds(): List<String> {
        val stored = saved.get<ArrayList<String>>(KEY_PLAN_IDS).orEmpty()
        return (transcriptStore.planTaskIds(chatId) + stored).distinct()
    }

    /** Reloads this chat's plan cards from the saved task rows, so a reopened chat shows the real status. */
    private fun restorePlanCards() {
        val ids = knownPlanIds()
        if (ids.isEmpty() || sessionToken() == null) return
        viewModelScope.launch {
            try {
                val semaphore = Semaphore(PLAN_CARD_RESTORE_CONCURRENCY)
                val tasks = coroutineScope {
                    ids.map { id ->
                        async(ioDispatcher) {
                            semaphore.withPermit {
                                runCatching { tasksDataSource.fetchOne(id) }
                                    .onFailure { if (it is CancellationException) throw it }
                                    .getOrNull()
                            }
                        }
                    }.awaitAll().filterNotNull()
                }
                if (tasks.isEmpty()) return@launch
                _uiState.update { state -> state.copy(planCards = mergePlanCards(state.planCards, tasks)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w("ChatViewModel", "Failed to restore plan cards", e)
            }
        }
    }

    private fun applyTaskToCards(task: DuaTask) {
        _uiState.update { state ->
            state.copy(
                planCards = state.planCards.map { card ->
                    if (card.taskId == task.id) planCardFromTask(task, key = card.key) else card
                },
                taskHistory = state.taskHistory.map { if (it.id == task.id) task else it }
            )
        }
    }

    private fun mergePlanCards(current: List<PlanCardUi>, tasks: List<DuaTask>): List<PlanCardUi> {
        val fresh = tasks.associateBy { it.id }
        val updated = current.map { card ->
            val task = card.taskId?.let { fresh[it] }
            if (task == null) card else planCardFromTask(task, key = card.key)
        }
        val seen = updated.mapNotNull { it.taskId }.toSet()
        return updated + tasks.filter { it.id !in seen }.map { planCardFromTask(it) }
    }

    /** Uploads a recorded `.m4a` voice note via `/api/files/sign` + `/api/files/transcribe` and sends the turn. */
    fun sendVoiceNote(
        localPath: String,
        fileName: String,
        bytes: ByteArray,
        skills: Set<String>,
        transcribeFailedMsg: String
    ): Boolean {
        if (_uiState.value.isStreaming || _uiState.value.voiceNoteUploading) {
            val busyMsg = strings.voiceNoteBusy.ifEmpty { transcribeFailedMsg }
            if (busyMsg.isNotEmpty()) _events.trySend(ChatUiEvent.ShowSnackbar(busyMsg))
            return false
        }
        if (bytes.isEmpty()) {
            if (transcribeFailedMsg.isNotEmpty()) _events.trySend(ChatUiEvent.ShowSnackbar(transcribeFailedMsg))
            return false
        }
        if (sessionToken() == null) {
            launchReply("[Voice note]", recordUser = true, skills = skills, userAudioPath = localPath)
            return true
        }
        _uiState.update { it.copy(voiceNoteUploading = true) }
        voiceNoteJob = viewModelScope.launch {
            var transcript = ""
            try {
                val signed = withContext(ioDispatcher) {
                    val s = filesDataSource.signUpload(fileName, "audio/mp4", bytes.size.toLong())
                    filesDataSource.uploadSignedBytes(s.uploadUrl, s.headers, bytes)
                    s
                }
                uploadedAudioMeta[localPath] = Triple(signed.path, signed.mimeType, bytes.size.toLong())
                transcript = runCatching {
                    withContext(ioDispatcher) {
                        filesDataSource.transcribeAudio(signed.path, fileName, signed.mimeType, bytes.size.toLong())
                    }
                }.getOrDefault("")
                if (transcript.isNotBlank()) {
                    _uiState.update { it.copy(audioTranscripts = it.audioTranscripts + (localPath to transcript)) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (transcribeFailedMsg.isNotEmpty()) _events.trySend(ChatUiEvent.ShowSnackbar(transcribeFailedMsg))
            } finally {
                _uiState.update { it.copy(voiceNoteUploading = false) }
            }
            val turnText = if (transcript.isNotBlank()) "[Voice note]\n$transcript" else "[Voice note]"
            launchReply(turnText, recordUser = true, skills = skills, userAudioPath = localPath)
        }
        return true
    }

    /** Calls `POST /api/files/transcribe` for a previously recorded voice note. */
    fun transcribeVoiceNote(audioPath: String, failedMessage: String) {
        if (audioPath in _uiState.value.transcribingAudioPaths || sessionToken() == null) return
        _uiState.update { it.copy(transcribingAudioPaths = it.transcribingAudioPaths + audioPath) }
        viewModelScope.launch {
            try {
                val meta = uploadedAudioMeta[audioPath] ?: run {
                    val file = java.io.File(audioPath)
                    val bytes = withContext(ioDispatcher) { if (file.exists()) file.readBytes() else null }
                        ?: throw ApiError.forMalformedResponse("Audio transcription")
                    val signed = withContext(ioDispatcher) {
                        val s =
                            filesDataSource.signUpload(
                                file.name.ifBlank { "voice_note.m4a" },
                                "audio/mp4",
                                bytes.size.toLong()
                            )
                        filesDataSource.uploadSignedBytes(s.uploadUrl, s.headers, bytes)
                        s
                    }
                    Triple(signed.path, signed.mimeType, bytes.size.toLong()).also {
                        uploadedAudioMeta[audioPath] = it
                    }
                }
                val transcript = withContext(ioDispatcher) {
                    filesDataSource.transcribeAudio(meta.first, "voice_note.m4a", meta.second, meta.third)
                }
                if (transcript.isNotBlank()) {
                    _uiState.update { it.copy(audioTranscripts = it.audioTranscripts + (audioPath to transcript)) }
                } else {
                    _events.trySend(ChatUiEvent.ShowSnackbar(failedMessage))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = (e as? ApiError)?.let { safeChatErrorMessage(it.userMessage) } ?: failedMessage
                _events.trySend(ChatUiEvent.ShowSnackbar(msg))
            } finally {
                _uiState.update { it.copy(transcribingAudioPaths = it.transcribingAudioPaths - audioPath) }
            }
        }
    }

    /** Resolves a local file path or a remote signed audio URL for MediaPlayer playback. */
    suspend fun resolvePlayableAudioSource(audioPath: String): String? {
        val local = java.io.File(audioPath)
        if (local.exists() && local.length() > 0L) return local.absolutePath
        val bucketPath = uploadedAudioMeta[audioPath]?.first ?: audioPath
        if (sessionToken() == null || !bucketPath.contains('/')) return null
        return runCatching { withContext(ioDispatcher) { filesDataSource.signedDownloadUrl(bucketPath) } }.getOrNull()
    }

    internal fun activeServerConversationId(): String? =
        serverConversationId(chatId) ?: savedConversationId ?: conversationId

    /** Reloads server messages & pins when a Supabase Realtime event arrives for this thread. */
    fun refreshFromRealtime(targetConversationId: String?) {
        val convId = activeServerConversationId() ?: return
        if (!targetConversationId.isNullOrBlank() && !targetConversationId.equals(convId, ignoreCase = true)) return
        if (sessionToken() == null || _uiState.value.isStreaming) return
        // Between the end of a reply and the end of its backfill the replaced rows of a
        // Regenerate are not hidden yet, so a merge now could add them back. Replay later.
        if (postStreamBackfillJob?.isActive == true) {
            pendingRealtimeRefresh = true
            pendingRealtimeConversationId = targetConversationId
            return
        }
        realtimeRefreshJob?.cancel()
        realtimeRefreshJob = viewModelScope.launch {
            try {
                val (remote, pins) = coroutineScope {
                    val messagesDeferred = async(ioDispatcher) { conversations().fetchMessages(convId) }
                    val pinsDeferred = async(ioDispatcher) {
                        runCatching { conversations().fetchPinnedMessages(convId) }
                            .onFailure { if (it is CancellationException) throw it }
                            .getOrNull()
                    }
                    messagesDeferred.await() to pinsDeferred.await()
                }
                transcriptStore.mergeRealtimeMessages(chatId, remote)
                if (pins != null) {
                    val pinIds = pins.mapNotNull { it.serverId }.toSet()
                    remote.forEach { r ->
                        r.serverId?.let { id -> transcriptStore.setMessagePinned(chatId, id, id in pinIds) }
                    }
                    _uiState.update { it.copy(pinnedMessages = pins) }
                }
                syncMessages()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }

    /** Runs the one realtime refresh deferred while the post-stream backfill was running, if it is still safe. */
    private fun replayPendingRealtimeRefresh(finished: Job?) {
        if (!pendingRealtimeRefresh) return
        val target = pendingRealtimeConversationId
        pendingRealtimeRefresh = false
        pendingRealtimeConversationId = null
        // A newer backfill took over: it replays the event when it finishes.
        val active = postStreamBackfillJob
        if (active != null && active !== finished && active.isActive) {
            pendingRealtimeRefresh = true
            pendingRealtimeConversationId = target
            return
        }
        if (_uiState.value.isStreaming) return
        if (transcriptStore.threads.value[chatId].isNullOrEmpty()) return
        refreshFromRealtime(target)
    }

    /** Pins or unpins one server message (`PUT /api/conversations/:id/messages/:msgId/pin`). */
    fun togglePinMessage(msg: SavedMessage, pinFailedMsg: String) {
        val convId = activeServerConversationId()
        val msgId = msg.serverId
        if (convId.isNullOrBlank() || msgId.isNullOrBlank()) {
            if (pinFailedMsg.isNotEmpty()) _events.trySend(ChatUiEvent.ShowSnackbar(pinFailedMsg))
            return
        }
        val targetPinned = !msg.pinned && _uiState.value.pinnedMessages.none { it.serverId == msgId }
        _uiState.update { it.copy(pinBusyIds = it.pinBusyIds + msgId) }
        viewModelScope.launch {
            try {
                withContext(ioDispatcher) { conversations().pinMessage(convId, msgId, targetPinned) }
                transcriptStore.setMessagePinned(chatId, msgId, targetPinned)
                syncMessages()
                _uiState.update { state ->
                    val nextPins = if (targetPinned) {
                        listOf(msg.copy(pinned = true)) + state.pinnedMessages.filterNot { it.serverId == msgId }
                    } else {
                        state.pinnedMessages.filterNot { it.serverId == msgId }
                    }
                    state.copy(pinnedMessages = nextPins)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val err = (e as? ApiError)?.let { safeChatErrorMessage(it.userMessage) } ?: pinFailedMsg
                if (err.isNotEmpty()) _events.trySend(ChatUiEvent.ShowSnackbar(err))
            } finally {
                _uiState.update { it.copy(pinBusyIds = it.pinBusyIds - msgId) }
            }
        }
    }

    /** Clears all messages in this thread (and on the server when signed in with a conversation ID). */
    fun clearChatHistory(clearFailedMsg: String = "") {
        postStreamBackfillJob?.cancel()
        postStreamBackfillJob = null
        realtimeRefreshJob?.cancel()
        realtimeRefreshJob = null
        pendingRealtimeRefresh = false
        pendingRealtimeConversationId = null
        if (sessionToken() == null) {
            // Stop a reply still streaming, so it cannot write into the cleared thread.
            replyJob?.cancel()
            pendingAttachments.clear()
            setChips(emptyList())
            transcriptStore.clear(chatId)
            _uiState.update { it.copy(pinnedMessages = emptyList()) }
            syncMessages()
            return
        }
        viewModelScope.launch {
            try {
                val convId = activeServerConversationId()
                    ?: if (isOfficialAgent) duaAiConversation(create = false) else null
                if (convId.isNullOrBlank()) {
                    if (clearFailedMsg.isNotEmpty()) _events.trySend(ChatUiEvent.ShowSnackbar(clearFailedMsg))
                    return@launch
                }
                withContext(ioDispatcher) { conversations().clearMessages(convId) }
                // Stop a reply still streaming, so it cannot write into the cleared thread.
                replyJob?.cancel()
                postStreamBackfillJob?.cancel()
                pendingAttachments.clear()
                setChips(emptyList())
                transcriptStore.clear(chatId)
                _uiState.update { it.copy(pinnedMessages = emptyList(), historyLoadFailed = false) }
                syncMessages()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val err = (e as? ApiError)?.let { safeChatErrorMessage(it.userMessage) } ?: clearFailedMsg
                if (err.isNotEmpty()) _events.trySend(ChatUiEvent.ShowSnackbar(err))
            }
        }
    }

    /** Deletes a message from this conversation (`DELETE /api/conversations/:id/messages/:msgId`). */
    fun deleteMessage(msg: SavedMessage, deleteFailedMsg: String) {
        if (sessionToken() == null) {
            transcriptStore.removeMessage(chatId, msg)
            syncMessages()
            return
        }
        val convId = activeServerConversationId()
        if (convId.isNullOrBlank()) {
            if (deleteFailedMsg.isNotEmpty()) _events.trySend(ChatUiEvent.ShowSnackbar(deleteFailedMsg))
            return
        }
        viewModelScope.launch {
            try {
                var msgId = msg.serverId?.takeIf { it.isNotBlank() }
                if (msgId == null) {
                    val threadBefore = transcriptStore.threads.value[chatId].orEmpty()
                    val indexBefore = threadBefore.indexOfFirst { it == msg }
                    val remote = withContext(ioDispatcher) { conversations().fetchMessages(convId) }
                    transcriptStore.mergeServerMessageIds(chatId, remote)
                    syncMessages()
                    val updatedThread = transcriptStore.threads.value[chatId].orEmpty()
                    msgId = if (indexBefore in updatedThread.indices) {
                        updatedThread[indexBefore].serverId?.takeIf { it.isNotBlank() }
                    } else {
                        null
                    } ?: updatedThread.firstOrNull { row ->
                        !row.serverId.isNullOrBlank() &&
                            row.who == msg.who &&
                            row.text.trim() == msg.text.trim()
                    }?.serverId
                }
                if (msgId.isNullOrBlank()) {
                    if (deleteFailedMsg.isNotEmpty()) _events.trySend(ChatUiEvent.ShowSnackbar(deleteFailedMsg))
                    return@launch
                }
                withContext(ioDispatcher) { conversations().deleteMessage(convId, msgId) }
                transcriptStore.removeMessage(chatId, msg.copy(serverId = msgId))
                _uiState.update { state ->
                    state.copy(pinnedMessages = state.pinnedMessages.filterNot { it.serverId == msgId })
                }
                syncMessages()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val err = (e as? ApiError)?.let { safeChatErrorMessage(it.userMessage) } ?: deleteFailedMsg
                if (err.isNotEmpty()) _events.trySend(ChatUiEvent.ShowSnackbar(err))
            }
        }
    }

    /** Saves one or more messages into Space as a document artifact (`POST /api/artifacts`). */
    fun saveMessagesToSpace(msgs: List<SavedMessage>, savedMsg: String, failedMsg: String) {
        val content = msgs.joinToString("\n\n") { it.text.trim() }.trim()
        if (content.isEmpty()) return
        val source = artifactsDataSource ?: if (sessionToken() != null) RemoteArtifactsDataSource() else null
        if (source == null) {
            if (failedMsg.isNotEmpty()) _events.trySend(ChatUiEvent.ShowSnackbar(failedMsg))
            return
        }
        val title = content.lineSequence().firstOrNull()?.trim().orEmpty()
            .removePrefix("#").trim().take(60).ifBlank { chatTitle }
        viewModelScope.launch {
            try {
                val bytes = content.toByteArray()
                var filePath: String? = null
                var mimeType: String? = null
                if (artifactsDataSource == null && sessionToken() != null) {
                    val safeName = title.lowercase()
                        .replace(Regex("[^a-z0-9]+"), "-")
                        .trim('-')
                        .ifBlank { "chat-note" } + ".md"
                    val signed = withContext(ioDispatcher) {
                        val s = filesDataSource.signUpload(safeName, "text/markdown", bytes.size.toLong())
                        filesDataSource.uploadSignedBytes(s.uploadUrl, s.headers, bytes)
                        s
                    }
                    filePath = signed.path
                    mimeType = signed.mimeType.ifBlank { "text/markdown" }
                }
                val item = ArtifactItem(
                    id = "art_" + java.util.UUID.randomUUID().toString().replace("-", "").take(24),
                    title = title,
                    type = "Document",
                    timestamp = "Just now",
                    sizeBytes = bytes.size.toLong(),
                    kind = "document",
                    source = "chat",
                    conversationId = activeServerConversationId(),
                    filePath = filePath,
                    mimeType = mimeType,
                    preview = content.take(280)
                )
                withContext(ioDispatcher) { source.add(item) }
                if (savedMsg.isNotEmpty()) _events.trySend(ChatUiEvent.ShowSnackbar(savedMsg))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val err = (e as? ApiError)?.let { safeChatErrorMessage(it.userMessage) } ?: failedMsg
                if (err.isNotEmpty()) _events.trySend(ChatUiEvent.ShowSnackbar(err))
            }
        }
    }

    /** Loads target conversations for the Forward picker (`GET /api/conversations`). */
    fun loadForwardTargets() {
        val activeId = activeServerConversationId()
        viewModelScope.launch {
            try {
                val targets = withContext(ioDispatcher) { conversations().fetch(null) }
                    .filter { serverConversationId(it.id) != activeId && it.id != chatId }
                _uiState.update { it.copy(forwardTargets = targets) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }

    /** Forwards selected message text into [targetConversationId] (`POST /api/conversations/:id/messages`). */
    fun forwardMessages(
        targetConversationId: String,
        msgs: List<SavedMessage>,
        sentMsg: String,
        failedMsg: String,
        oneByOne: Boolean = false
    ) {
        val parts = if (oneByOne && msgs.size > 1) {
            msgs.map { it.text.trim().take(4_000) }.filter { it.isNotEmpty() }
        } else {
            listOfNotNull(msgs.joinToString("\n\n") { it.text.trim() }.trim().take(4_000).takeIf { it.isNotEmpty() })
        }
        if (parts.isEmpty()) return
        viewModelScope.launch {
            try {
                var allPosted = true
                withContext(ioDispatcher) {
                    for (content in parts) {
                        if (conversations().postConversationMessage(targetConversationId, content) == null) {
                            allPosted = false
                            break
                        }
                    }
                }
                if (allPosted) {
                    if (sentMsg.isNotEmpty()) _events.trySend(ChatUiEvent.ShowSnackbar(sentMsg))
                } else {
                    if (failedMsg.isNotEmpty()) _events.trySend(ChatUiEvent.ShowSnackbar(failedMsg))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val err = (e as? ApiError)?.let { safeChatErrorMessage(it.userMessage) } ?: failedMsg
                if (err.isNotEmpty()) _events.trySend(ChatUiEvent.ShowSnackbar(err))
            }
        }
    }

    companion object {
        private const val KEY_SAVED_CONVERSATION_ID = "chat_saved_conversation_id"
        private const val KEY_MODE = "chat_selected_mode"
        private const val KEY_THINKING_LEVEL = "chat_thinking_level"
        private const val KEY_REPLY_LANGUAGE = "chat_reply_language"
        private const val KEY_CHIPS = "chat_context_chips"
        private const val KEY_ERROR = "chat_error_text"
        private const val KEY_RETRY = "chat_retry_text"
        private const val KEY_PLAN_IDS = "chat_plan_task_ids"
        private const val PLAN_CARD_RESTORE_CONCURRENCY = 4
        private const val POST_STREAM_BACKFILL_LIMIT = 20
        private const val POST_STREAM_REPLACE_FETCH_LIMIT = 200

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
            val savedState = try {
                extras.createSavedStateHandle()
            } catch (_: IllegalArgumentException) {
                // A host without a SavedStateRegistryOwner (a preview harness).
                null
            } catch (_: IllegalStateException) {
                null
            }
            return ChatViewModel(
                args = requireNotNull(extras[ARGS_KEY]) { "ChatViewModel needs ARGS_KEY" },
                transcriptStore = requireNotNull(extras[TRANSCRIPT_STORE_KEY]) {
                    "ChatViewModel needs TRANSCRIPT_STORE_KEY"
                },
                strings = requireNotNull(extras[STRINGS_KEY]) { "ChatViewModel needs STRINGS_KEY" },
                chatDataSource = extras[CHAT_DATA_SOURCE_KEY],
                conversationsSource = extras[CONVERSATIONS_SOURCE_KEY],
                savedState = savedState,
                liveUpdateHandler = extras[LIVE_UPDATE_HANDLER_KEY],
                memoryRepository = extras[MEMORY_REPOSITORY_KEY],
                conversationsRepository = extras[CONVERSATIONS_REPOSITORY_KEY]
            )
        }

        /**
         * Fallback factory for hosts without `DuaGenAIApplication` (`@Preview`,
         * a test harness Application). Same construction as the container's.
         */
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { create(this) }
        }
    }
}

/** [SavedStateHandle] when there is one, else an in-memory map. */
private class SavedValues(private val handle: SavedStateHandle?) {
    private val local = HashMap<String, Any?>()

    @Suppress("UNCHECKED_CAST")
    operator fun <T> get(key: String): T? = if (handle != null) handle[key] else local[key] as T?

    operator fun <T> set(key: String, value: T?) {
        if (handle != null) handle[key] = value else local[key] = value
    }
}

/** Frame-paced flush interval for coalescing live SSE text and thinking deltas (32–50 ms target). */
internal const val STREAM_FLUSH_INTERVAL_MS = 40L

/** Dua-Backend's limits: a memory's title and summary (`artifacts-memories.mjs`), a task's prompt (`tasks.mjs`). */
private const val MEMORY_TITLE_MAX = 200
private const val MEMORY_SUMMARY_MAX = 2000
private const val TASK_PROMPT_MAX = 4000

/**
 * The memory row a confirmed "Save to Memory?" fact becomes: the same shape as
 * Dua-Backend's auto-extracted memories (`mem_` id, category `fact`, global). Title
 * and summary are plain text, and the only parts Dua reads back in a chat. A longer or formatted
 * text, such as a whole reply, is also kept as it was written on the memory's page.
 */
internal fun memoryItemFromFact(fact: String): MemoryItem {
    val full = fact.trim()
    val plain = chatPreviewText(full).ifBlank { full }
    val title = plain.take(MEMORY_TITLE_MAX)
    return MemoryItem(
        id = "mem_" + java.util.UUID.randomUUID().toString().replace("-", "").take(20),
        title = title,
        summary = plain.take(MEMORY_SUMMARY_MAX),
        timestamp = "Just now",
        category = "fact",
        body = if (full != title) full.take(MemoryPageRules.BODY_MAX) else ""
    )
}

internal fun formatAttachedMemories(memories: List<MemoryItem>): String? {
    if (memories.isEmpty()) return null
    return memories.joinToString("\n") { item ->
        val detail = item.summary.ifBlank { item.body }.trim().take(200)
        if (detail.isNotBlank() && !detail.equals(item.title, ignoreCase = true)) {
            "- [${item.category}] ${item.title}: $detail"
        } else {
            "- [${item.category}] ${item.title}"
        }
    }.take(2800).takeIf { it.isNotBlank() }
}
