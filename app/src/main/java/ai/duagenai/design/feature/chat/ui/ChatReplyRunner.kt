package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.core.common.AGENT_CHAT_ID
import ai.duagenai.design.core.common.nowLabel
import ai.duagenai.design.core.common.shownChatTitle
import ai.duagenai.design.core.data.AnsweredBySink
import ai.duagenai.design.core.data.AutoAgentTurn
import ai.duagenai.design.core.data.ChannelRuleSink
import ai.duagenai.design.core.data.ChatDataSource
import ai.duagenai.design.core.data.ChatFilePayload
import ai.duagenai.design.core.data.ChatProgressEvent
import ai.duagenai.design.core.data.ChatReplyException
import ai.duagenai.design.core.data.ChatTranscriptStore
import ai.duagenai.design.core.data.ConversationsDataSource
import ai.duagenai.design.core.data.OFFICIAL_AGENT_ID
import ai.duagenai.design.core.data.PendingAgentApproval
import ai.duagenai.design.core.data.ReplyRun
import ai.duagenai.design.core.data.ReplySuggestionSink
import ai.duagenai.design.core.data.SpaceSaveSink
import ai.duagenai.design.core.data.SpaceSavedEvent
import ai.duagenai.design.core.data.chatConversationId
import ai.duagenai.design.core.data.chatHistoryBefore
import ai.duagenai.design.core.data.isOfficialAgentId
import ai.duagenai.design.core.data.safeChatErrorMessage
import ai.duagenai.design.core.model.AgentItem
import ai.duagenai.design.core.model.SavedMessage
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.ui.FailureCategory
import ai.duagenai.design.core.ui.FailureCause
import ai.duagenai.design.core.ui.classifyFailure
import ai.duagenai.design.core.ui.failureCauseFor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.EmptyCoroutineContext

/**
 * One reply turn: records the user message, streams the reply through [ChatStreamBuffer] and
 * [ChatStreamingDraft], reports progress and live updates, maps failures, and starts the
 * post-stream backfill. Also remembers the last turn so Retry and Regenerate can resend it.
 *
 * Extracted from [ChatViewModel] without changing behavior, ordering or cancellation semantics.
 */
internal class ChatReplyRunner(
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
    private val chatId: String,
    private val transcriptStore: ChatTranscriptStore,
    private val strings: ChatStrings,
    private val chatDataSource: ChatDataSource?,
    private val conversationsSource: ConversationsDataSource?,
    private val sessionToken: () -> String?,
    private val remoteChat: () -> ChatDataSource,
    private val liveUpdateHandler: AgentLiveUpdateHandler?,
    private val uiState: MutableStateFlow<ChatUiState>,
    private val isOfficialAgent: () -> Boolean,
    private val mentionAgents: () -> List<AgentItem>,
    private val chatTitle: () -> String,
    private val conversationId: () -> String?,
    private val savedConversationId: () -> String?,
    private val streamBuffer: ChatStreamBuffer,
    private val streamingDraft: ChatStreamingDraft,
    private val historySync: ChatHistorySync,
    private val addSpaceSave: (SpaceSavedEvent) -> Unit,
    private val sendEvent: (ChatUiEvent) -> Unit,
    private val setChips: (List<String>) -> Unit,
    private val setFailure: (errorMessage: String?, failedPrompt: String?) -> Unit,
    private val setStreaming: (Boolean) -> Unit,
    private val syncMessages: () -> Unit,
) {
    /** The pending reply, so Stop can cancel it. */
    var replyJob: Job? = null
        private set

    /** The reply the server is writing, as its conversation id and its [ReplyRun] id, so Stop can end it there. */
    private var serverRun: Pair<String, String>? = null

    /**
     * The file bytes of the last sent turn, kept in memory only (too big for the
     * saved-state Bundle) so Retry resends the photo too. Lost on process death:
     * a Retry then sends the text lines only.
     */
    var lastTurnFiles: List<ChatFilePayload> = emptyList()
        private set
    var lastTurnActions: List<String> = emptyList()
        private set
    var lastTurnMemory: String? = null
        private set
    var lastTurnReplacing: SavedMessage? = null
        private set

    fun launchReply(
        text: String,
        recordUser: Boolean,
        skills: Set<String>,
        files: List<ChatFilePayload> = emptyList(),
        contextActions: List<String> = emptyList(),
        userAudioPath: String? = null,
        memory: String? = null,
        /** The reply this turn answers again (Regenerate): it stays until the new text starts, then gives way. */
        replacing: SavedMessage? = null,
    ) {
        // Guarded twice over: blank text, or a reply still in flight.
        if (text.isEmpty() || uiState.value.isStreaming) return
        lastTurnFiles = files
        lastTurnActions = contextActions
        lastTurnMemory = memory
        lastTurnReplacing = replacing
        val official = isOfficialAgent()
        // A Dua AI turn that @mentions one of the user's own agents goes to the
        // Node chat, where that agent answers in this same conversation.
        val viaApi = official && mentionsOtherAgent(text, mentionAgents())
        uiState.update {
            it.copy(
                agentSuggestion = null,
                liveThinking = "",
                liveSteps = emptyList(),
                spaceSaves = emptyList(),
                replySuggestions = emptyList(),
            )
        }
        // What the user saw before this turn, read BEFORE the new bubble is
        // appended. Every thread sends it: neither backend keeps the turns.
        val history =
            chatHistoryBefore(
                transcript =
                    transcriptStore.threads.value[chatId]
                        .orEmpty()
                        .let { shown ->
                            if (replacing == null) shown else shown.takeWhile { it.localId != replacing.localId }
                        },
                text = text,
                alreadyRecorded = !recordUser,
                skipAgentText = AGENT_REPLY,
            )
        if (recordUser) {
            transcriptStore.append(
                chatId,
                SavedMessage(
                    SavedMessage.USER,
                    text,
                    nowLabel(),
                    audioPath = userAudioPath,
                    sentAtMs = System.currentTimeMillis(),
                ),
            )
            syncMessages()
            setChips(emptyList())
            uiState.update { it.copy(attachedMemories = emptyList()) }
        }
        setFailure(null, null)
        setStreaming(true)
        // Offline until there is a session or an injected source.
        val source = chatDataSource
        val useLive = source != null || sessionToken() != null
        val runId = "chat-run-$chatId-${System.nanoTime()}"
        replyJob?.cancel()
        historySync.cancelForNewReply()
        streamingDraft.beginTurn()
        streamBuffer.beginTurn()
        replyJob =
            scope.launch {
                var postedLiveUpdate = false
                var cancelledByUser = false
                var failedRun = false
                // A thread the app made (`dua-<uuid>`, `group_<uuid>`) is created on
                // the server before its first send, so the backend saves every
                // message. Only for a signed-in user on the real source (or an
                // injected test source together with an injected conversations one).
                val serverId =
                    conversationId() ?: savedConversationId()
                        ?: if (useLive && sessionToken() != null &&
                            (source == null || conversationsSource != null)
                        ) {
                            historySync.ensureServerConversation()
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
                val replyRun =
                    ReplyRun(
                        java.util.UUID
                            .randomUUID()
                            .toString(),
                    )
                val stoppable =
                    chatConversationId(serverId, if (official) AGENT_CHAT_ID else chatId)
                        ?.takeIf { sessionToken() != null }
                        ?.let { it to replyRun.id }
                serverRun = stoppable
                try {
                    // Space saves and quick replies of THIS reply come back through their sinks.
                    val replySink =
                        ReplySuggestionSink { replies ->
                            if (official) uiState.update { it.copy(replySuggestions = replies) }
                        }
                    // A rule Dua saved for this channel (`channel_rule_saved`) shows as "Rule saved".
                    val ruleSink = ChannelRuleSink { rule -> if (official) sendEvent(ChatUiEvent.RuleSaved(rule)) }
                    // The agent Dua AI chose for THIS reply (`agent_selected`); its text deltas are untagged like Dua AI's own.
                    var chosenAgent: Pair<String, String>? = null
                    val autoAgent =
                        if (official && !viaApi && uiState.value.autoAgent) {
                            AutoAgentTurn(
                                previousAgentId =
                                    history
                                        .lastOrNull { it.who == SavedMessage.AGENT }
                                        ?.agentId
                                        ?.takeUnless { isOfficialAgentId(it) },
                                onSelected = { id, name -> chosenAgent = id to name },
                            )
                        } else {
                            EmptyCoroutineContext
                        }
                    // What wrote this reply (`answered_by`), just before it ends; its last text is shown first.
                    val answeredSink =
                        AnsweredBySink { agentId, answeredBy ->
                            streamBuffer.flush(includeLiveThinking = true)
                            streamingDraft.applyAnsweredBy(agentId ?: chosenAgent?.first, answeredBy)
                        }
                    withContext(
                        ioDispatcher + SpaceSaveSink { saved -> if (official) addSpaceSave(saved) } + replySink +
                            ruleSink +
                            autoAgent + replyRun + answeredSink,
                    ) {
                        actualSource.streamMessage(
                            // Every Dua AI thread goes to the engine, whose route id
                            // is the home thread's; the transcript stays under chatId.
                            chatId = if (official) AGENT_CHAT_ID else chatId,
                            text = text,
                            skills = skills,
                            history = history,
                            conversationId = serverId,
                            agentMode =
                                if (official &&
                                    !viaApi
                                ) {
                                    ChatModes.wireValue(uiState.value.selectedMode)
                                } else {
                                    null
                                },
                            thinkingLevel =
                                if (official &&
                                    !viaApi
                                ) {
                                    ChatThinkingLevels.wireValue(uiState.value.selectedThinkingLevel)
                                } else {
                                    null
                                },
                            replyLanguage =
                                if (official &&
                                    !viaApi
                                ) {
                                    ChatReplyLanguages.wireValue(uiState.value.replyLanguage)
                                } else {
                                    null
                                },
                            files = files,
                            onSuggestion = { suggestion ->
                                if (official) uiState.update { it.copy(agentSuggestion = suggestion) }
                            },
                            viaApi = viaApi,
                            // Memory / Recall go to Dua AI's engine only; an @mention turn goes to Node.
                            contextActions = if (official && !viaApi) contextActions else emptyList(),
                            memory = memory,
                            runtimeHint =
                                if (official && !viaApi) {
                                    uiState.value.effectiveEngineRuntime.apiValue
                                } else {
                                    null
                                },
                            onMemoryFact = { fact ->
                                if (official) {
                                    uiState.update { state ->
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
                                if (official && agentId == null) streamBuffer.appendThinking(delta, chosenAgent?.first)
                            },
                            onChunk = { agentId, agentName, delta ->
                                toReplace?.let(::removeReplaced)
                                toReplace = null
                                streamedAny = true
                                if (uiState.value.skillProgress != null) {
                                    uiState.update {
                                        if (it.skillProgress != null) it.copy(skillProgress = null) else it
                                    }
                                }
                                streamBuffer.bufferTextChunk(
                                    rawAgentId = agentId,
                                    targetAgentId = agentId ?: chosenAgent?.first,
                                    targetAgentName = if (agentId == null) chosenAgent?.second else agentName,
                                    delta = delta,
                                )
                            },
                            // agent_done is emitted per agent; flush and commit that agent's reply.
                            onAgentDone = { _, _ ->
                                streamBuffer.flush(includeLiveThinking = true)
                                streamingDraft.commitStreamingDraft()
                            },
                            onProgress = { progress ->
                                val isTeamProgress = progress.step.startsWith("team:")
                                val teamStatus =
                                    if (isTeamProgress) {
                                        when (progress.state) {
                                            "done" -> strings.teamStepDone
                                            "failed" -> strings.teamStepFailed
                                            "skipped" -> strings.teamStepSkipped
                                            else -> ""
                                        }
                                    } else {
                                        ""
                                    }
                                val displayedProgress =
                                    if (teamStatus.isNotBlank()) {
                                        progress.copy(label = "${progress.label} · $teamStatus")
                                    } else {
                                        progress
                                    }
                                var updatedStepsCount = 0
                                var doneStepsCount = 0
                                uiState.update { state ->
                                    if (!state.isStreaming) {
                                        state
                                    } else if (displayedProgress.step == "wait" &&
                                        !state.progressStatus.isNullOrBlank()
                                    ) {
                                        updatedStepsCount = state.liveSteps.size
                                        doneStepsCount = state.liveSteps.count { it.state == "done" }
                                        state
                                    } else {
                                        val nextSteps =
                                            if ((official || isTeamProgress) &&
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
                                            skillProgress =
                                                resolveSkillProgress(state.skillProgress, displayedProgress),
                                            liveSteps = nextSteps,
                                        )
                                    }
                                }
                                val handler = liveUpdateHandler
                                val isMultiStep = updatedStepsCount > 1
                                if (!isTeamProgress && handler != null &&
                                    (handler.isAppInBackground() || isMultiStep)
                                ) {
                                    val pct =
                                        if (updatedStepsCount <= 1) {
                                            25
                                        } else {
                                            ((doneStepsCount * 85) / updatedStepsCount).coerceIn(20, 90)
                                        }
                                    postedLiveUpdate = true
                                    handler.postLiveUpdate(
                                        runId = runId,
                                        agentName = shownChatTitle(chatTitle()),
                                        stageLabel = displayedProgress.label,
                                        progressPercent = pct,
                                        isComplete = false,
                                        agentId = if (official) OFFICIAL_AGENT_ID else null,
                                        chatId = chatId,
                                    )
                                }
                            },
                            onApproval = { approval ->
                                streamedAny = true
                                upsertApproval(approval)
                            },
                        )
                    }
                } catch (e: CancellationException) {
                    cancelledByUser = true
                    throw e
                } catch (e: ChatReplyException) {
                    failedRun = true
                    val failure = resolveChatReplyFailure(e, streamedAny = streamedAny, strings = strings)
                    setFailure(failure.message, text.takeIf { failure.cause.retryable })
                } catch (e: ApiError) {
                    failedRun = true
                    val failure = resolveChatReplyFailure(e, streamedAny = streamedAny, strings = strings)
                    setFailure(failure.message, text.takeIf { failure.cause.retryable })
                } catch (e: Exception) {
                    failedRun = true
                    val failure = resolveChatReplyFailure(e, streamedAny = streamedAny, strings = strings)
                    setFailure(failure.message, text.takeIf { failure.cause.retryable })
                } finally {
                    if (serverRun === stoppable) serverRun = null
                    val wasCleared = streamingDraft.wasClearedDuringTurn()
                    if (wasCleared) {
                        streamBuffer.reset()
                        streamingDraft.discardStreamingDraft()
                    } else {
                        streamBuffer.flush(includeLiveThinking = !cancelledByUser && !failedRun)
                        streamingDraft.commitStreamingDraft()
                    }
                    setStreaming(false)
                    if (postedLiveUpdate) {
                        val doneLabel =
                            when {
                                cancelledByUser -> strings.liveUpdateStopped
                                failedRun -> strings.liveUpdateFailed
                                else -> strings.liveUpdateComplete
                            }.ifBlank { chatTitle() }
                        liveUpdateHandler?.postLiveUpdate(
                            runId = runId,
                            agentName = shownChatTitle(chatTitle()),
                            stageLabel = doneLabel,
                            progressPercent = 100,
                            isComplete = true,
                            agentId = if (official) OFFICIAL_AGENT_ID else null,
                            chatId = chatId,
                        )
                    }
                    if (!failedRun && !cancelledByUser && streamedAny && !serverId.isNullOrBlank()) {
                        historySync.startPostStreamBackfill(serverId, text, replacing)
                    }
                }
            }
    }

    private fun removeReplaced(replaced: SavedMessage) {
        val row =
            transcriptStore.threads.value[chatId]
                .orEmpty()
                .firstOrNull { it.localId == replaced.localId } ?: return
        row.serverId?.takeIf { it.isNotBlank() }?.let { transcriptStore.hideServerRows(listOf(it)) }
        transcriptStore.removeMessage(chatId, row)
    }

    private fun upsertStep(
        steps: List<ChatProgressEvent>,
        event: ChatProgressEvent,
    ): List<ChatProgressEvent> {
        val index = steps.indexOfFirst { it.step == event.step }
        return if (index < 0) steps + event else steps.toMutableList().also { it[index] = event }
    }

    private fun upsertApproval(approval: PendingAgentApproval) {
        uiState.update { state ->
            val index = state.pendingApprovals.indexOfFirst { it.id == approval.id }
            val updated =
                if (index >= 0) {
                    state.pendingApprovals.toMutableList().apply { set(index, approval) }
                } else {
                    state.pendingApprovals + approval
                }
            state.copy(pendingApprovals = updated)
        }
    }

    /** Stop: takes the server run (if any) and cancels the pending reply. */
    fun stopReply(): Pair<String, String>? {
        val run = serverRun
        serverRun = null
        replyJob?.cancel()
        replyJob = null
        return run
    }

    /** A cleared thread: cancels the pending reply. */
    fun cancelReplyJob() {
        replyJob?.cancel()
        replyJob = null
    }
}

/** Classified chat reply failure paired with a safe user-facing message from [ChatStrings] or [ApiError]. */
internal data class ChatReplyFailure(
    val message: String,
    val cause: FailureCause,
)

/**
 * Maps a chat reply exception using the shared [classifyFailure] mapper without leaking raw
 * exception messages or tokens. Mid-stream failures ([streamedAny] == true) are always surfaced
 * so partial streamed replies show an inline interrupted-reply notice with explicit recovery actions.
 */
internal fun resolveChatReplyFailure(
    error: Throwable,
    streamedAny: Boolean,
    strings: ChatStrings,
): ChatReplyFailure =
    when (error) {
        is ChatReplyException -> {
            when (error.reason) {
                ChatReplyException.Reason.EMPTY_REPLY -> {
                    ChatReplyFailure(
                        message = strings.emptyReply,
                        cause = failureCauseFor(FailureCategory.Server, retryable = true),
                    )
                }

                ChatReplyException.Reason.INTERRUPTED -> {
                    ChatReplyFailure(
                        message = strings.interrupted,
                        cause = failureCauseFor(FailureCategory.Offline, retryable = true),
                    )
                }
            }
        }

        is ApiError -> {
            val classified = classifyFailure(error)
            val effectiveRetryable = error.retryable && classified.retryable
            val message =
                when {
                    error.timedOut || classified.category == FailureCategory.Timeout -> {
                        strings.timeout
                    }

                    classified.category == FailureCategory.Auth -> {
                        safeChatErrorMessage(error.userMessage)
                            ?: strings.signInRequired.ifEmpty { strings.replyFailed }
                    }

                    else -> {
                        safeChatErrorMessage(error.userMessage)
                            ?: if (streamedAny) strings.interrupted else strings.replyFailed
                    }
                }
            ChatReplyFailure(
                message = message,
                cause = classified.copy(retryable = effectiveRetryable),
            )
        }

        else -> {
            val classified = classifyFailure(error)
            val message =
                when (classified.category) {
                    FailureCategory.Timeout -> strings.timeout
                    FailureCategory.Auth -> strings.signInRequired.ifEmpty { strings.replyFailed }
                    else -> if (streamedAny) strings.interrupted else strings.replyFailed
                }
            ChatReplyFailure(
                message = message,
                cause = classified,
            )
        }
    }
