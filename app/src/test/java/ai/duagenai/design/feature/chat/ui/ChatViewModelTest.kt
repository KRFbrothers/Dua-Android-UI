package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.core.common.AGENT_CHAT_ID
import ai.duagenai.design.core.common.DuaFeatures
import ai.duagenai.design.core.data.AgentActionResult
import ai.duagenai.design.core.data.AgentSuggestion
import ai.duagenai.design.core.data.AnsweredBySink
import ai.duagenai.design.core.data.AutoAgentTurn
import ai.duagenai.design.core.data.CONTEXT_ACTION_RECALL
import ai.duagenai.design.core.data.CONTEXT_ACTION_REMEMBER
import ai.duagenai.design.core.data.ChatDataSource
import ai.duagenai.design.core.data.ChatFilePayload
import ai.duagenai.design.core.data.ChatProgressEvent
import ai.duagenai.design.core.data.ChatReplyException
import ai.duagenai.design.core.data.ChatTranscriptStore
import ai.duagenai.design.core.data.ConversationsDataSource
import ai.duagenai.design.core.data.ConversationsRepository
import ai.duagenai.design.core.data.DuaTaskRunner
import ai.duagenai.design.core.data.DuaTasksClient
import ai.duagenai.design.core.data.InMemoryArtifactsDataSource
import ai.duagenai.design.core.data.InMemoryConversationsDataSource
import ai.duagenai.design.core.data.MemoryRepository
import ai.duagenai.design.core.data.OFFICIAL_AGENT_ID
import ai.duagenai.design.core.data.PendingAgentApproval
import ai.duagenai.design.core.data.ReplyRun
import ai.duagenai.design.core.data.SpaceSaveEvents
import ai.duagenai.design.core.data.SpaceSaveSink
import ai.duagenai.design.core.data.SpaceSavedEvent
import ai.duagenai.design.core.model.AgentItem
import ai.duagenai.design.core.model.AnsweredBy
import ai.duagenai.design.core.model.ConversationItem
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.model.DuaTaskState
import ai.duagenai.design.core.model.MemoryItem
import ai.duagenai.design.core.model.SavedMessage
import ai.duagenai.design.core.model.SkillItem
import ai.duagenai.design.core.network.ApiError
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File

private typealias AgentStreamOverride =
    ((String?, String?, String) -> Unit, (String?, String?) -> Unit) -> Unit

/**
 * [ChatViewModel], the chat thread's logic moved out of `ChatScreen` (Phase 2).
 *
 * Pure ViewModel tests: fake [ChatDataSource]s, a real [ChatTranscriptStore],
 * and a [StandardTestDispatcher] for both Main and IO, so every coroutine runs
 * on virtual time. `kotlinx-coroutines-test` comes onto the unit-test
 * classpath through `androidx.compose.ui:ui-test-junit4`; no dependency added.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class ChatViewModelTest {
    private val dispatcher: TestDispatcher = StandardTestDispatcher()
    private val strings =
        ChatStrings(
            timeout = "timeout sentence",
            emptyReply = "empty sentence",
            interrupted = "interrupted sentence",
            replyFailed = "failed sentence",
            defaultConversationTitle = "New chat",
            memoryChip = "Memory",
            recallChip = "Recall",
            memorySaved = "saved sentence",
            memorySaveFailed = "save failed sentence",
            voiceNoteBusy = "voice note busy sentence",
            signInRequired = "sign in sentence",
            taskPlanBusy = "plan busy sentence",
            taskTooLong = "too long sentence",
            teamStepDone = "Done",
            teamStepFailed = "Failed",
            teamStepSkipped = "Skipped",
        )

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    /** Owns every ViewModel a test makes, so [tearDown] can cancel their scopes. */
    private val viewModelStore = ViewModelStore()
    private var created = 0

    @After
    fun tearDown() {
        viewModelStore.clear()
        Dispatchers.resetMain()
    }

    /** A reply source that answers from [reply] and counts every request. */
    private class FakeSource(
        private val reply: suspend (call: Int) -> String,
    ) : ChatDataSource {
        var calls = 0
        var cancelled = 0

        override suspend fun sendMessage(
            chatId: String,
            text: String,
            skills: Set<String>,
            history: List<SavedMessage>,
        ): String {
            calls++
            try {
                return reply(calls)
            } catch (e: CancellationException) {
                cancelled++
                throw e
            }
        }
    }

    private fun viewModel(
        store: ChatTranscriptStore = ChatTranscriptStore(),
        source: ChatDataSource? = null,
        chatId: String = "chat_1",
        initialMessage: String? = null,
        isGroup: Boolean = false,
        saveMemory: suspend (String) -> Unit = { error("saveMemory not expected") },
        fetchConnectors: suspend () -> List<String> = { error("connectors not expected") },
        tasks: DuaTasksClient? = null,
        taskRunner: DuaTaskRunner? = null,
        sessionToken: () -> String? = { null },
        mentionAgents: List<AgentItem> = emptyList(),
    ): ChatViewModel {
        val factory =
            viewModelFactory {
                initializer {
                    ChatViewModel(
                        args =
                            ChatArgs(
                                chatId = chatId,
                                chatTitle = "Planner",
                                isGroup = isGroup,
                                initialMessage = initialMessage,
                            ),
                        transcriptStore = store,
                        strings = strings,
                        chatDataSource = source,
                        ioDispatcher = dispatcher,
                        sessionToken = sessionToken,
                        fetchRemoteSkills = { error("signed out: never fetched") },
                        saveMemory = saveMemory,
                        fetchConnectors = fetchConnectors,
                        tasksDataSource =
                            tasks ?: ai.duagenai.design.core.data
                                .RemoteTasksDataSource(),
                        taskRunner = taskRunner,
                    )
                }
            }
        return ViewModelProvider(viewModelStore, factory)["vm-${created++}", ChatViewModel::class.java].also {
            it.updateMentionAgents(mentionAgents)
        }
    }

    /** A task client that records create, start and cancel and never calls the network. */
    private class FakeTasks(
        private val steps: List<String> = listOf("Research", "Check", "Write"),
    ) : DuaTasksClient {
        val calls = mutableListOf<String>()
        var saved: DuaTask? = null
        var madeIn: String? = null

        override suspend fun fetchAll(): List<DuaTask> = listOfNotNull(saved)

        override suspend fun fetchOne(taskId: String): DuaTask {
            calls += "get:$taskId"
            return saved?.takeIf { it.id == taskId } ?: error("missing $taskId")
        }

        override suspend fun create(
            prompt: String,
            requestId: String,
            conversationId: String?,
        ): DuaTask {
            calls += "create"
            madeIn = conversationId
            return DuaTask(
                id = "task-1",
                title = "Trip plan",
                state = DuaTaskState.Queued,
                createdAtMs = 5L,
                prompt = prompt,
                steps = steps,
            ).also { saved = it }
        }

        override suspend fun start(taskId: String): DuaTask {
            calls += "start:$taskId"
            return saved!!.copy(state = DuaTaskState.Running).also { saved = it }
        }

        override suspend fun cancel(taskId: String): DuaTask {
            calls += "cancel:$taskId"
            return saved!!.copy(state = DuaTaskState.Stopped).also { saved = it }
        }

        override suspend fun continueTask(taskId: String): DuaTask {
            calls += "continue:$taskId"
            return saved!!.copy(state = DuaTaskState.Completed).also { saved = it }
        }

        override suspend fun retry(taskId: String): DuaTask {
            calls += "retry:$taskId"
            return saved!!.copy(state = DuaTaskState.Queued).also { saved = it }
        }
    }

    private fun planViewModel(
        tasks: FakeTasks,
        store: ChatTranscriptStore = ChatTranscriptStore(),
    ): ChatViewModel =
        viewModel(
            store = store,
            chatId = AGENT_CHAT_ID,
            tasks = tasks,
            sessionToken = { "token" },
        )

    @Test
    fun `sending appends the user message and the assistant reply`() =
        runTest(dispatcher) {
            val source = FakeSource { "Here is the plan." }
            val store = ChatTranscriptStore()
            val vm = viewModel(store = store, source = source)

            assertTrue(vm.send("  Plan my week  ", emptySet()))
            assertTrue(vm.uiState.value.isStreaming)
            assertEquals(
                listOf("Plan my week"),
                vm.uiState.value.messages
                    .map { it.text },
            )
            advanceUntilIdle()

            val state = vm.uiState.value
            assertEquals(listOf(SavedMessage.USER, SavedMessage.AGENT), state.messages.map { it.who })
            assertEquals(listOf("Plan my week", "Here is the plan."), state.messages.map { it.text })
            assertFalse(state.isStreaming)
            assertNull(state.errorMessage)
            assertEquals(1, source.calls)
            // The store stays the single writer of the transcript.
            assertEquals(state.messages, store.threads.value["chat_1"])
        }

    @Test
    fun `blank text or a pending reply sends nothing`() =
        runTest(dispatcher) {
            val source = FakeSource { awaitCancellation() }
            val vm = viewModel(source = source)

            assertFalse(vm.send("   ", emptySet()))
            assertTrue(vm.send("first", emptySet()))
            runCurrent()
            assertFalse(vm.send("second", emptySet()))
            runCurrent()

            assertEquals(1, source.calls)
            assertEquals(
                listOf("first"),
                vm.uiState.value.messages
                    .map { it.text },
            )
            vm.onStop()
        }

    @Test
    fun `stop cancels the live stream without a second request`() =
        runTest(dispatcher) {
            val source = FakeSource { awaitCancellation() }
            val vm = viewModel(source = source)

            vm.send("Cancel this one", emptySet())
            runCurrent()
            assertTrue(vm.uiState.value.isStreaming)
            assertEquals(1, source.calls)

            vm.onStop()
            advanceUntilIdle()

            val state = vm.uiState.value
            assertFalse(state.isStreaming)
            assertEquals(1, source.cancelled)
            assertEquals("exactly one request, never re-posted", 1, source.calls)
            assertEquals(listOf("Cancel this one"), state.messages.map { it.text })
            assertNull(state.errorMessage)
            assertNull(state.failedPrompt)
        }

    /** A signed-in saved chat whose reply never ends; [stops] gets each stop request as conversation to run id. */
    private fun endlessReply(
        stops: MutableList<Pair<String, String>>,
        runs: MutableList<String?>,
    ): ChatViewModel {
        val source =
            FakeSource {
                runs += kotlin.coroutines.coroutineContext[ReplyRun]?.id
                awaitCancellation()
            }
        val conversations =
            object : ConversationsDataSource by InMemoryConversationsDataSource() {
                override suspend fun stopReply(
                    conversationId: String,
                    runId: String,
                ) {
                    delay(50)
                    stops += conversationId to runId
                    throw ApiError.forStatus(503, "Stop reply")
                }
            }
        val factory =
            viewModelFactory {
                initializer {
                    ChatViewModel(
                        args = ChatArgs(chatId = STOP_CHAT, chatTitle = "Planner", conversationId = STOP_CHAT),
                        transcriptStore = ChatTranscriptStore(),
                        strings = strings,
                        chatDataSource = source,
                        conversationsSource = conversations,
                        ioDispatcher = dispatcher,
                        sessionToken = { "tok" },
                        fetchRemoteSkills = { emptyList() },
                    )
                }
            }
        return ViewModelProvider(viewModelStore, factory)["vm-stop-${created++}", ChatViewModel::class.java]
    }

    @Test
    fun `stop ends the same reply on the server even when the chat closes right after`() =
        runTest(dispatcher) {
            val stops = mutableListOf<Pair<String, String>>()
            val runs = mutableListOf<String?>()
            val vm = endlessReply(stops, runs)
            vm.send("first", emptySet())
            runCurrent()
            vm.onStop()
            vm.send("second", emptySet())
            runCurrent()
            vm.onStop()
            viewModelStore.clear()
            advanceUntilIdle()

            assertEquals(2, runs.filterNotNull().toSet().size)
            assertEquals(runs.map { STOP_CHAT to it }, stops)
            assertNull(vm.uiState.value.errorMessage)

            // Nothing is running any more: another Stop asks the server for nothing.
            vm.onStop()
            advanceUntilIdle()
            assertEquals(2, stops.size)
        }

    @Test
    fun `closing a chat without Stop sends no stop request`() =
        runTest(dispatcher) {
            val stops = mutableListOf<Pair<String, String>>()
            val runs = mutableListOf<String?>()
            endlessReply(stops, runs).send("first", emptySet())
            runCurrent()
            assertEquals(1, runs.size)
            viewModelStore.clear()
            advanceUntilIdle()

            assertTrue(stops.isEmpty())
        }

    @Test
    fun `stop after a signed-out send leaves only the user message and no canned reply`() =
        runTest(dispatcher) {
            val vm = viewModel(source = null)

            vm.send("Cancel this one", emptySet())
            advanceTimeBy(1)
            vm.onStop()
            advanceTimeBy(5_000)
            advanceUntilIdle()

            assertEquals(
                listOf("Cancel this one"),
                vm.uiState.value.messages
                    .map { it.text },
            )
            assertFalse(vm.uiState.value.isStreaming)
        }

    @Test
    fun `signed out the send shows the sign-in message instead of an agent reply`() =
        runTest(dispatcher) {
            val store = ChatTranscriptStore()
            val vm = viewModel(store = store, source = null)

            vm.send("Book the venue", emptySet())
            advanceUntilIdle()

            val state = vm.uiState.value
            assertEquals(listOf("Book the venue"), state.messages.map { it.text })
            assertEquals("sign in sentence", state.errorMessage)
            assertNull("nothing to retry while signed out", state.failedPrompt)
            assertFalse(state.isStreaming)
            // Not saved as an agent message: the stored thread holds only the user's message.
            assertEquals(listOf("Book the venue"), store.threads.value["chat_1"]?.map { it.text })
            assertTrue(
                store.threads.value["chat_1"]
                    .orEmpty()
                    .none { it.who == SavedMessage.AGENT },
            )
            assertTrue(state.messages.none { it.text == AGENT_REPLY })
        }

    @Test
    fun `a failed reply sets failedPrompt and retry recovers without a duplicate bubble`() =
        runTest(dispatcher) {
            val source =
                FakeSource { call ->
                    if (call == 1) throw ApiError(status = 502, retryable = true, userMessage = "Bad gateway")
                    "Recovered answer"
                }
            val vm = viewModel(source = source)

            vm.send("hello", emptySet())
            advanceUntilIdle()

            var state = vm.uiState.value
            assertEquals("Bad gateway", state.errorMessage)
            assertEquals("hello", state.failedPrompt)
            assertTrue(state.showError)
            assertEquals(listOf("hello"), state.messages.map { it.text })

            vm.retryLastFailed(emptySet())
            advanceUntilIdle()

            state = vm.uiState.value
            assertNull(state.errorMessage)
            assertNull(state.failedPrompt)
            assertFalse(state.showError)
            assertEquals(listOf("hello", "Recovered answer"), state.messages.map { it.text })
            assertEquals(2, source.calls)
        }

    @Test
    fun `a non retryable or timed out failure picks the right sentence`() =
        runTest(dispatcher) {
            val rejected = viewModel(source = FakeSource { throw ApiError(401, false, "Sign in again.") })
            rejected.send("hi", emptySet())
            advanceUntilIdle()
            assertEquals("Sign in again.", rejected.uiState.value.errorMessage)
            assertNull("a 4xx offers no Retry", rejected.uiState.value.failedPrompt)

            val timedOut = viewModel(source = FakeSource { throw ApiError(null, true, "t", timedOut = true) })
            timedOut.send("hi", emptySet())
            advanceUntilIdle()
            assertEquals(strings.timeout, timedOut.uiState.value.errorMessage)
            assertEquals("hi", timedOut.uiState.value.failedPrompt)

            val broken = viewModel(source = FakeSource { throw IllegalStateException("trace token=abc") })
            broken.send("hi", emptySet())
            advanceUntilIdle()
            assertEquals("a raw exception is never shown", strings.replyFailed, broken.uiState.value.errorMessage)
        }

    /** Records the `agentMode` each send passes to the full streaming overload. */
    private class ModeRecordingSource(
        private val fail: Boolean = false,
        private val suggestion: AgentSuggestion? = null,
        private val memoryFact: String? = null,
        private val spaceSaves: List<SpaceSavedEvent> = emptyList(),
        private val streamOverride: AgentStreamOverride? = null,
        /** The agent Dua AI chooses on each send (id to name); null or past the end is Dua AI itself. */
        private val chosenAgents: List<Pair<String, String>?> = emptyList(),
        private val answeredBy: AnsweredBy? = null,
    ) : ChatDataSource {
        val autoTurns = mutableListOf<AutoAgentTurn?>()
        val histories = mutableListOf<List<String>>()
        val actions = mutableListOf<List<String>>()
        val modes = mutableListOf<String?>()
        val thinkingLevels = mutableListOf<String?>()
        val replyLanguages = mutableListOf<String?>()
        val sentFiles = mutableListOf<List<ChatFilePayload>>()
        val viaApiSends = mutableListOf<Boolean>()
        val chatIds = mutableListOf<String>()
        val conversationIds = mutableListOf<String?>()

        override suspend fun sendMessage(
            chatId: String,
            text: String,
            skills: Set<String>,
            history: List<SavedMessage>,
        ): String = "ok"

        override suspend fun streamMessage(
            chatId: String,
            text: String,
            skills: Set<String>,
            history: List<SavedMessage>,
            conversationId: String?,
            onChunk: (agentId: String?, agentName: String?, delta: String) -> Unit,
            onAgentDone: (agentId: String?, agentName: String?) -> Unit,
            onProgress: (ChatProgressEvent) -> Unit,
            onApproval: (PendingAgentApproval) -> Unit,
            agentMode: String?,
            files: List<ChatFilePayload>,
            onSuggestion: (AgentSuggestion) -> Unit,
            viaApi: Boolean,
            contextActions: List<String>,
            onMemoryFact: (String) -> Unit,
            onThinking: (agentId: String?, agentName: String?, delta: String) -> Unit,
            thinkingLevel: String?,
            replyLanguage: String?,
        ): String {
            chatIds += chatId
            conversationIds += conversationId
            modes += agentMode
            thinkingLevels += thinkingLevel
            replyLanguages += replyLanguage
            histories += history.map { it.text }
            sentFiles += listOf(files)
            viaApiSends += viaApi
            actions += contextActions
            if (fail) throw ChatReplyException(ChatReplyException.Reason.EMPTY_REPLY)
            // What RemoteChatDataSource does for an agent_selected event of this reply.
            val turn = kotlin.coroutines.coroutineContext[AutoAgentTurn]
            autoTurns += turn
            chosenAgents.getOrNull(autoTurns.lastIndex)?.let { (id, name) -> turn?.onSelected?.invoke(id, name) }
            if (streamOverride == null) {
                onChunk(null, null, "ok")
            } else {
                streamOverride(onChunk, onAgentDone)
            }
            suggestion?.let(onSuggestion)
            memoryFact?.let(onMemoryFact)
            // What RemoteChatDataSource does for a space_*_saved event of this reply.
            val sink = kotlin.coroutines.coroutineContext[SpaceSaveSink]
            spaceSaves.forEach { sink?.onSaved?.invoke(it) }
            // What RemoteChatDataSource does for the answered_by event of this reply.
            answeredBy?.let {
                kotlin.coroutines.coroutineContext[AnsweredBySink]
                    ?.onAnswered
                    ?.invoke(null, it)
            }
            if (streamOverride == null) onAgentDone(null, null)
            return "ok"
        }
    }

    @Test
    fun `two agent completion events keep streaming active until the stream returns`() =
        runTest(dispatcher) {
            lateinit var vm: ChatViewModel
            val streamingAfterFirstDone = mutableListOf<Boolean>()
            val source =
                ModeRecordingSource(
                    streamOverride = { onChunk, onAgentDone ->
                        onChunk("writer", "Writer", "First reply")
                        onAgentDone("writer", "Writer")
                        streamingAfterFirstDone += vm.uiState.value.isStreaming
                        onChunk("reviewer", "Reviewer", "Second reply")
                        onAgentDone("reviewer", "Reviewer")
                    },
                )
            vm = viewModel(source = source, chatId = AGENT_CHAT_ID)

            assertTrue(vm.send("compare these drafts", emptySet()))
            runCurrent()

            assertEquals(listOf(true), streamingAfterFirstDone)
            assertFalse(vm.uiState.value.isStreaming)
            assertEquals(
                listOf("compare these drafts", "First reply", "Second reply"),
                vm.uiState.value.messages
                    .map { it.text },
            )
        }

    @Test
    fun `Space saves in a Dua AI reply show once as chips and replace the same Save to Memory card`() =
        runTest(dispatcher) {
            val artifact = SpaceSavedEvent(SpaceSavedEvent.Target.Artifact, "art_1", "Trip plan", "document")
            val memory = SpaceSavedEvent(SpaceSavedEvent.Target.Memory, "mem_1", "Likes chai", "memory")
            val source = ModeRecordingSource(memoryFact = "Likes chai", spaceSaves = listOf(artifact, memory, artifact))
            val vm = viewModel(source = source, chatId = AGENT_CHAT_ID)

            vm.send("yaad rakh: mujhe chai pasand hai, aur plan save kar", emptySet())
            advanceUntilIdle()
            assertEquals("one chip per saved id", listOf(artifact, memory), vm.uiState.value.spaceSaves)
            assertTrue(
                "the memory is already saved, so no second Save card",
                vm.uiState.value.pendingMemoryFacts
                    .isEmpty(),
            )
        }

    @Test
    fun `Space save chips are Dua AI only`() =
        runTest(dispatcher) {
            val saved = SpaceSavedEvent(SpaceSavedEvent.Target.Artifact, "art_1", "Plan", "document")
            val vm = viewModel(source = ModeRecordingSource(spaceSaves = listOf(saved)), chatId = "chat_1")
            vm.send("hi", emptySet())
            advanceUntilIdle()
            assertTrue(
                vm.uiState.value.spaceSaves
                    .isEmpty(),
            )
        }

    /** Streams thought summaries around one answer chunk, held at [gate] before the answer. */
    private class ThinkingSource(
        private val gate: kotlinx.coroutines.CompletableDeferred<Unit>,
        private val thoughtAgentId: String? = null,
        private val progress: List<ChatProgressEvent> = emptyList(),
    ) : ChatDataSource {
        override suspend fun sendMessage(
            chatId: String,
            text: String,
            skills: Set<String>,
            history: List<SavedMessage>,
        ): String = "ok"

        override suspend fun streamMessage(
            chatId: String,
            text: String,
            skills: Set<String>,
            history: List<SavedMessage>,
            conversationId: String?,
            onChunk: (agentId: String?, agentName: String?, delta: String) -> Unit,
            onAgentDone: (agentId: String?, agentName: String?) -> Unit,
            onProgress: (ChatProgressEvent) -> Unit,
            onApproval: (PendingAgentApproval) -> Unit,
            agentMode: String?,
            files: List<ChatFilePayload>,
            onSuggestion: (AgentSuggestion) -> Unit,
            viaApi: Boolean,
            contextActions: List<String>,
            onMemoryFact: (String) -> Unit,
            onThinking: (agentId: String?, agentName: String?, delta: String) -> Unit,
            thinkingLevel: String?,
            replyLanguage: String?,
        ): String {
            onThinking(thoughtAgentId, null, "Pehle plan.")
            progress.forEach(onProgress)
            gate.await()
            onChunk(null, null, "Jawab")
            onThinking(thoughtAgentId, null, " Phir check.")
            onAgentDone(null, null)
            return "Jawab"
        }
    }

    @Test
    fun `Dua AI thoughts show live, then move onto the reply bubble`() =
        runTest(dispatcher) {
            val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
            val vm = viewModel(source = ThinkingSource(gate), chatId = AGENT_CHAT_ID)

            vm.send("plan my trip", emptySet())
            runCurrent()
            assertTrue(vm.uiState.value.isStreaming)
            assertEquals("Pehle plan.", vm.uiState.value.liveThinking)

            gate.complete(Unit)
            advanceUntilIdle()
            val state = vm.uiState.value
            assertEquals("", state.liveThinking)
            assertEquals("Jawab", state.messages.last().text)
            assertEquals("Pehle plan. Phir check.", state.messages.last().thinking)
        }

    @Test
    fun `thoughts are dropped outside Dua AI's own reply and cleared by Stop`() =
        runTest(dispatcher) {
            val otherAgent =
                viewModel(
                    source = ThinkingSource(kotlinx.coroutines.CompletableDeferred(Unit), "a1"),
                    chatId = AGENT_CHAT_ID,
                )
            otherAgent.send("hi", emptySet())
            advanceUntilIdle()
            assertEquals(
                "",
                otherAgent.uiState.value.messages
                    .last()
                    .thinking,
            )

            val normalThread = viewModel(source = ThinkingSource(kotlinx.coroutines.CompletableDeferred(Unit)))
            normalThread.send("hi", emptySet())
            advanceUntilIdle()
            assertEquals(
                "",
                normalThread.uiState.value.messages
                    .last()
                    .thinking,
            )

            val stopped =
                viewModel(source = ThinkingSource(kotlinx.coroutines.CompletableDeferred()), chatId = AGENT_CHAT_ID)
            stopped.send("hi", emptySet())
            runCurrent()
            assertEquals("Pehle plan.", stopped.uiState.value.liveThinking)
            stopped.onStop()
            advanceUntilIdle()
            assertEquals("", stopped.uiState.value.liveThinking)
        }

    /**
     * A new Dua thread from Dua home (`dua-<uuid>`) is a Dua AI chat: it goes
     * to the engine route and is saved in its OWN conversation, never in the
     * owner's oldest Dua AI one.
     */
    @Test
    fun `a new Dua thread from home talks to Dua AI in its own conversation`() =
        runTest(dispatcher) {
            val oldDuaAi = "11111111-1111-4111-8111-111111111111"
            val newUuid = "22222222-2222-4222-8222-222222222222"
            val conversations =
                InMemoryConversationsDataSource(
                    listOf(ConversationItem(id = oldDuaAi, title = "Older Dua AI chat", agentId = OFFICIAL_AGENT_ID)),
                )
            val source = ModeRecordingSource()
            val factory =
                viewModelFactory {
                    initializer {
                        ChatViewModel(
                            args = ChatArgs(chatId = "dua-$newUuid", chatTitle = "Dua", isDuaAiConversation = true),
                            transcriptStore = ChatTranscriptStore(),
                            strings = strings,
                            chatDataSource = source,
                            conversationsSource = conversations,
                            ioDispatcher = dispatcher,
                            sessionToken = { "signed-in" },
                            fetchRemoteSkills = { emptyList() },
                            saveMemory = { error("saveMemory not expected") },
                            fetchConnectors = { error("connectors not expected") },
                        )
                    }
                }
            val vm = ViewModelProvider(viewModelStore, factory)["vm-${created++}", ChatViewModel::class.java]
            advanceUntilIdle()

            vm.send("hi", emptySet())
            advanceUntilIdle()

            assertTrue(vm.uiState.value.isOfficialAgent)
            assertEquals(listOf(AGENT_CHAT_ID), source.chatIds)
            assertEquals(listOf<String?>(newUuid), source.conversationIds)
            val rows = conversations.fetch(null as String?)
            assertEquals(OFFICIAL_AGENT_ID, rows.first { it.id == "dua-$newUuid" }.agentId)
            assertEquals(2, rows.size)
        }

    @Test
    fun `a Dua AI send carries the selected mode as agentMode`() =
        runTest(dispatcher) {
            val source = ModeRecordingSource()
            val vm = viewModel(source = source, chatId = AGENT_CHAT_ID)

            vm.send("hi", emptySet())
            advanceUntilIdle()
            vm.selectMode(ChatModes.INSTANT)
            vm.send("quick one", emptySet())
            advanceUntilIdle()
            vm.selectMode(ChatModes.AGENTIC)
            vm.send("plan my trip", emptySet())
            advanceUntilIdle()

            assertEquals(listOf("auto", "instant", "agentic"), source.modes)
            assertEquals(listOf(null, null, null), source.thinkingLevels)
        }

    @Test
    fun `the at picker finds the token at the cursor and swaps it for the agent tag`() {
        assertEquals(6 to "", mentionQueryAt("hello @", 7))
        assertEquals(0 to "Co", mentionQueryAt("@Co", 3))
        assertEquals(4 to "wr", mentionQueryAt("hi, @wr rest", 7))
        assertNull(mentionQueryAt("mail me at a@b", 14))
        assertNull(mentionQueryAt("no token here", 13))
        assertNull(mentionQueryAt("@Writer done", 12))
        assertEquals("CodeHelper", agentMentionTag("Code Helper", "id1"))
        assertEquals("BlogWriter", agentMentionTag("Blog Writer", "blog-writer"))
        assertEquals("hindi-agent", agentMentionTag("नमस्ते", "hindi-agent"))
        assertEquals("id1", agentMentionTag("✨", "id1"))
        assertEquals("hello @CodeHelper " to 18, applyAgentMention("hello @Co", 9, "CodeHelper"))
        assertEquals("@CodeHelper  tail" to 12, applyAgentMention("@Co tail", 3, "CodeHelper"))
        assertNull(applyAgentMention("plain", 5, "CodeHelper"))
    }

    @Test
    fun `a regenerated reply takes the old one's place only once its text starts`() =
        runTest(dispatcher) {
            lateinit var vm: ChatViewModel
            val shownBeforeText = mutableListOf<String>()
            var call = 0
            val source =
                ModeRecordingSource(
                    streamOverride = { onChunk, _ ->
                        call++
                        if (call == 2) throw ChatReplyException(ChatReplyException.Reason.EMPTY_REPLY)
                        shownBeforeText +=
                            vm.uiState.value.messages
                                .last()
                                .text
                        onChunk(null, null, "Reply $call ")
                        onChunk(null, null, "done")
                    },
                )
            vm = viewModel(source = source, chatId = AGENT_CHAT_ID)
            vm.send("plan my day", emptySet())
            advanceUntilIdle()

            // Nothing came back: the old reply is still there, and Retry replaces it.
            vm.regenerateReply(
                vm.uiState.value.messages
                    .last(),
                emptySet(),
            )
            advanceUntilIdle()
            assertEquals(
                listOf("plan my day", "Reply 1 done"),
                vm.uiState.value.messages
                    .map { it.text },
            )
            vm.retryLastFailed(emptySet())
            advanceUntilIdle()

            assertEquals(
                listOf("plan my day", "Reply 3 done"),
                vm.uiState.value.messages
                    .map { it.text },
            )
            assertEquals("Reply 1 done", shownBeforeText.last())
            // The model is asked again without its old answer or a second copy of the prompt.
            assertEquals(listOf<List<String>>(emptyList(), emptyList(), emptyList()), source.histories)
        }

    @Test
    fun `a refresh does not bring back the reply Regenerate replaced`() =
        runTest(dispatcher) {
            val convId = "11111111-1111-4111-8111-111111111121"

            fun row(
                who: String,
                text: String,
                id: String,
            ) = SavedMessage(who, text, "9:00", serverId = id)
            var rows = listOf(row(SavedMessage.USER, "plan my day", "u1"), row(SavedMessage.AGENT, "Old", "a1"))
            val conversations =
                object : ConversationsDataSource by InMemoryConversationsDataSource() {
                    override suspend fun fetchMessages(
                        id: String,
                        limit: Int,
                        before: String?,
                    ) = rows
                }
            val source =
                ModeRecordingSource(
                    streamOverride = { onChunk, _ ->
                        // The server keeps the old reply and saves the prompt again.
                        rows = rows + row(SavedMessage.USER, "plan my day", "u2") + row(SavedMessage.AGENT, "New", "a2")
                        onChunk(null, null, "New")
                    },
                )
            val factory =
                viewModelFactory {
                    initializer {
                        ChatViewModel(
                            args = ChatArgs(chatId = convId, chatTitle = "Planner", conversationId = convId),
                            transcriptStore = ChatTranscriptStore(),
                            strings = strings,
                            chatDataSource = source,
                            conversationsSource = conversations,
                            ioDispatcher = dispatcher,
                            sessionToken = { "tok" },
                            fetchRemoteSkills = { emptyList() },
                        )
                    }
                }
            val vm = ViewModelProvider(viewModelStore, factory)["vm-regen-${created++}", ChatViewModel::class.java]
            vm.start(emptySet())
            advanceUntilIdle()

            vm.regenerateReply(
                vm.uiState.value.messages
                    .last(),
                emptySet(),
            )
            advanceUntilIdle()
            rows = rows + row(SavedMessage.USER, "From the website", "u3")
            vm.refreshFromRealtime(convId)
            advanceUntilIdle()

            assertEquals(
                listOf("u1", "a2", "u3"),
                vm.uiState.value.messages
                    .map { it.serverId },
            )
        }

    @Test
    fun `the agent Dua AI chooses owns the reply and is named on the next send`() =
        runTest(dispatcher) {
            val source = ModeRecordingSource(chosenAgents = listOf("writer" to "Writer", null))
            val vm = viewModel(source = source, chatId = AGENT_CHAT_ID)

            for (text in listOf("blog likho", "aaj kaun sa din hai", "theek hai")) {
                vm.send(text, emptySet())
                advanceUntilIdle()
            }

            val replies =
                vm.uiState.value.messages
                    .filter { it.who == SavedMessage.AGENT }
            assertEquals(
                listOf("writer" to "Writer", null to null, null to null),
                replies.map { it.agentId to it.agentName },
            )
            // The follow-up names the writer; after Dua AI's own reply nothing is named.
            assertEquals(listOf(null, "writer", null), source.autoTurns.map { it!!.previousAgentId })
        }

    @Test
    fun `the auto agent is asked for only in a Dua AI chat with the setting on`() =
        runTest(dispatcher) {
            val source = ModeRecordingSource()
            val agents = listOf(AgentItem(id = "writer", name = "Writer"))
            val dua = viewModel(source = source, chatId = AGENT_CHAT_ID, mentionAgents = agents)
            dua.send("@Writer blog likho", emptySet())
            advanceUntilIdle()
            dua.setAutoAgent(false)
            dua.send("blog likho", emptySet())
            advanceUntilIdle()
            val other = viewModel(source = source, chatId = "chat_1")
            other.send("hi", emptySet())
            advanceUntilIdle()

            assertEquals(listOf(null, null, null), source.autoTurns)
        }

    @Test
    fun `a Dua AI send carries replyLanguage only after the user picks a listed one`() =
        runTest(dispatcher) {
            val source = ModeRecordingSource()
            val vm = viewModel(source = source, chatId = AGENT_CHAT_ID)

            vm.send("hi", emptySet())
            advanceUntilIdle()
            assertNull(vm.uiState.value.replyLanguage)

            vm.selectReplyLanguage("Hindi")
            vm.send("batao", emptySet())
            advanceUntilIdle()
            vm.selectReplyLanguage("Klingon")
            assertEquals("Hindi", vm.uiState.value.replyLanguage)
            vm.selectReplyLanguage(null)
            vm.send("auto again", emptySet())
            advanceUntilIdle()

            assertEquals(listOf(null, "Hindi", null), source.replyLanguages)
        }

    @Test
    fun `a Dua AI send carries thinkingLevel only after the user picks one`() =
        runTest(dispatcher) {
            val source = ModeRecordingSource()
            val vm = viewModel(source = source, chatId = AGENT_CHAT_ID)

            vm.send("hi", emptySet())
            advanceUntilIdle()
            assertNull(vm.uiState.value.selectedThinkingLevel)

            vm.selectThinkingLevel("high")
            vm.send("deep one", emptySet())
            advanceUntilIdle()
            vm.selectThinkingLevel("medium")
            vm.send("balanced", emptySet())
            advanceUntilIdle()
            vm.selectThinkingLevel("low")
            vm.send("quick", emptySet())
            advanceUntilIdle()
            vm.selectThinkingLevel(null)
            vm.send("server decides", emptySet())
            advanceUntilIdle()
            vm.selectThinkingLevel("nope")
            assertNull(vm.uiState.value.selectedThinkingLevel)
            vm.send("still default", emptySet())
            advanceUntilIdle()

            assertEquals(listOf(null, "high", "medium", "low", null, null), source.thinkingLevels)
            assertEquals("high", ChatThinkingLevels.HIGH)
            assertEquals("medium", ChatThinkingLevels.MEDIUM)
            assertEquals("low", ChatThinkingLevels.LOW)
        }

    @Test
    fun `only known agent mentions route a Dua AI turn via the API`() =
        runTest(dispatcher) {
            val source = ModeRecordingSource()
            val agents = listOf(AgentItem(id = "writer", name = "Writer"))
            val vm = viewModel(source = source, chatId = AGENT_CHAT_ID, mentionAgents = agents)

            vm.selectThinkingLevel("high")
            vm.send("@Writer ek blog likho", emptySet())
            advanceUntilIdle()
            vm.send("@DuaAI tum hi batao", emptySet())
            advanceUntilIdle()
            vm.send("@home tum hi batao", emptySet())
            advanceUntilIdle()
            vm.send("mail me at a@b.com", emptySet())
            advanceUntilIdle()

            assertEquals(listOf(true, false, false, false), source.viaApiSends)
            assertEquals(listOf(null, "auto", "auto", "auto"), source.modes)
            assertEquals(listOf(null, "high", "high", "high"), source.thinkingLevels)
        }

    @Test
    fun `a normal thread never routes a mention via the Dua AI switch`() =
        runTest(dispatcher) {
            val source = ModeRecordingSource()
            val vm = viewModel(source = source, chatId = "chat_1")
            vm.send("@Writer hi", emptySet())
            advanceUntilIdle()
            assertEquals(listOf(false), source.viaApiSends)
        }

    @Test
    fun `Dua AI's agent suggestion shows after the reply and clears on the next send`() =
        runTest(dispatcher) {
            val writer = AgentSuggestion("writer", "Writer", "Blog fits")
            val source = ModeRecordingSource(suggestion = writer)
            val vm = viewModel(source = source, chatId = AGENT_CHAT_ID)

            vm.send("ek blog likho", emptySet())
            advanceUntilIdle()
            assertEquals(writer, vm.uiState.value.agentSuggestion)

            val plain = ModeRecordingSource(suggestion = writer)
            val other = viewModel(source = plain, chatId = "chat_1")
            other.send("hi", emptySet())
            advanceUntilIdle()
            assertNull("only a Dua AI thread shows a suggestion", other.uiState.value.agentSuggestion)
        }

    @Test
    fun `a suggestion fills an at mention plus the question`() {
        val writer = AgentSuggestion("code-helper", "Code Helper")
        val agents = listOf(AgentItem(id = "writer", name = "Writer"))
        val blogWriter = listOf(AgentItem(id = "blog-writer_1", name = "Blog Writer"))
        assertEquals("@CodeHelper review this", agentMentionDraft(writer, "  review this "))
        assertEquals("@CodeHelper", agentMentionDraft(writer, ""))
        assertEquals("@x-1", agentMentionDraft(AgentSuggestion("x-1", "✨"), "q").substringBefore(" "))
        assertTrue(mentionsOtherAgent("(@Writer) please", agents))
        assertTrue(mentionsOtherAgent("@writer", agents))
        assertTrue(mentionsOtherAgent("@blogwriter", blogWriter))
        assertTrue(mentionsOtherAgent("@BLOG_WRITER_1", blogWriter))
        assertFalse(mentionsOtherAgent("@home hi", agents))
        assertFalse(mentionsOtherAgent("@dua-ai hi", agents))
        assertFalse(mentionsOtherAgent("mail me at a@b.com", agents))
        assertFalse(mentionsOtherAgent("no mention here", agents))
    }

    @Test
    fun `the mention picker stays available for Dua AI and is opt-in in agent and team chats`() {
        try {
            DuaFeatures.resetForTests()
            assertFalse(
                shouldShowMentionSuggestions(
                    isOfficialAgent = false,
                    isAgentChat = true,
                    isGroup = false,
                    mentionPickerEverywhere = DuaFeatures.mentionPickerEverywhere,
                    draft = "@",
                ),
            )
            assertTrue(
                shouldShowMentionSuggestions(
                    isOfficialAgent = true,
                    isAgentChat = false,
                    isGroup = false,
                    mentionPickerEverywhere = DuaFeatures.mentionPickerEverywhere,
                    draft = "@",
                ),
            )

            DuaFeatures.showAllForTests()
            assertTrue(
                shouldShowMentionSuggestions(
                    isOfficialAgent = false,
                    isAgentChat = true,
                    isGroup = false,
                    mentionPickerEverywhere = DuaFeatures.mentionPickerEverywhere,
                    draft = "@",
                ),
            )
            assertTrue(
                shouldShowMentionSuggestions(
                    isOfficialAgent = false,
                    isAgentChat = false,
                    isGroup = true,
                    mentionPickerEverywhere = DuaFeatures.mentionPickerEverywhere,
                    draft = "@",
                ),
            )
        } finally {
            DuaFeatures.resetForTests()
        }
    }

    @Test
    fun `the mention picker hides after three draft mentions`() {
        assertTrue(
            shouldShowMentionSuggestions(
                isOfficialAgent = true,
                isAgentChat = false,
                isGroup = false,
                mentionPickerEverywhere = false,
                draft = "@writer @reviewer",
            ),
        )
        assertFalse(
            shouldShowMentionSuggestions(
                isOfficialAgent = true,
                isAgentChat = false,
                isGroup = false,
                mentionPickerEverywhere = false,
                draft = "@writer @reviewer @planner @",
            ),
        )
    }

    @Test
    fun `shouldShowMentionSuggestions accepts CharSequence inputs and enforces the three-mention cap`() {
        val draft: CharSequence = StringBuilder("@writer @reviewer @")
        assertTrue(
            shouldShowMentionSuggestions(
                isOfficialAgent = true,
                isAgentChat = false,
                isGroup = false,
                mentionPickerEverywhere = false,
                draft = draft,
            ),
        )

        val atCap = StringBuilder("@writer @reviewer @planner @")
        assertFalse(
            shouldShowMentionSuggestions(
                isOfficialAgent = true,
                isAgentChat = false,
                isGroup = false,
                mentionPickerEverywhere = false,
                draft = atCap,
            ),
        )

        // Removing the third mention brings the same CharSequence back under the cap.
        atCap.replace(atCap.indexOf("@planner "), atCap.length, "@")
        assertTrue(
            shouldShowMentionSuggestions(
                isOfficialAgent = true,
                isAgentChat = false,
                isGroup = false,
                mentionPickerEverywhere = false,
                draft = atCap,
            ),
        )
    }

    @Test
    fun `Memory and Recall chips go out as contextActions on a Dua AI turn and on its Retry`() =
        runTest(dispatcher) {
            val source = ModeRecordingSource(fail = true)
            val vm = viewModel(source = source, chatId = AGENT_CHAT_ID)
            vm.addContextChip("Recall")
            vm.addContextChip("Memory")

            assertTrue(vm.send("mera birthday 5 March hai", emptySet()))
            advanceUntilIdle()
            assertTrue(
                "chips clear on send",
                vm.uiState.value.contextChips
                    .isEmpty(),
            )
            vm.retryLastFailed(emptySet())
            advanceUntilIdle()
            vm.send("ab normal sawaal", emptySet())
            advanceUntilIdle()

            val both = listOf(CONTEXT_ACTION_REMEMBER, CONTEXT_ACTION_RECALL)
            assertEquals(listOf(both, both, emptyList()), source.actions)
        }

    @Test
    fun `an at mention turn and a normal thread never send contextActions`() =
        runTest(dispatcher) {
            val source = ModeRecordingSource()
            val vm =
                viewModel(
                    source = source,
                    chatId = AGENT_CHAT_ID,
                    mentionAgents = listOf(AgentItem(id = "writer", name = "Writer")),
                )
            vm.addContextChip("Memory")
            vm.send("@Writer yaad rakhna", emptySet())
            advanceUntilIdle()
            val other = viewModel(source = source, chatId = "chat_1")
            other.addContextChip("Recall")
            other.send("hi", emptySet())
            advanceUntilIdle()
            assertEquals(listOf(emptyList<String>(), emptyList()), source.actions)
        }

    @Test
    fun `a proposed memory fact waits for Save and Not now drops it`() =
        runTest(dispatcher) {
            val saved = mutableListOf<String>()
            val source = ModeRecordingSource(memoryFact = "Birthday is 5 March")
            val vm = viewModel(source = source, chatId = AGENT_CHAT_ID, saveMemory = { saved += it })
            val events = mutableListOf<ChatUiEvent>()
            val collector = launch { vm.events.collect { events += it } }

            vm.send("mera birthday 5 March hai", emptySet())
            advanceUntilIdle()
            assertEquals(listOf("Birthday is 5 March"), vm.uiState.value.pendingMemoryFacts)
            assertTrue("nothing saved before Save", saved.isEmpty())

            vm.saveMemoryFact("Birthday is 5 March")
            advanceUntilIdle()
            assertEquals(listOf("Birthday is 5 March"), saved)
            assertTrue(
                vm.uiState.value.pendingMemoryFacts
                    .isEmpty(),
            )
            assertEquals(ChatUiEvent.ShowSnackbar("saved sentence"), events.last())

            vm.send("ek aur baat", emptySet())
            advanceUntilIdle()
            vm.dismissMemoryFact("Birthday is 5 March")
            assertTrue(
                vm.uiState.value.pendingMemoryFacts
                    .isEmpty(),
            )
            assertEquals(1, saved.size)
            collector.cancel()
        }

    @Test
    fun `a failed memory save keeps the card and says so`() =
        runTest(dispatcher) {
            val source = ModeRecordingSource(memoryFact = "Likes chai")
            val vm =
                viewModel(source = source, chatId = AGENT_CHAT_ID, saveMemory = { throw IllegalStateException("down") })
            val events = mutableListOf<ChatUiEvent>()
            val collector = launch { vm.events.collect { events += it } }
            vm.send("mujhe chai pasand hai", emptySet())
            advanceUntilIdle()
            vm.saveMemoryFact("Likes chai")
            advanceUntilIdle()
            assertEquals(listOf("Likes chai"), vm.uiState.value.pendingMemoryFacts)
            assertTrue(
                vm.uiState.value.savingMemoryFacts
                    .isEmpty(),
            )
            assertEquals(ChatUiEvent.ShowSnackbar("save failed sentence"), events.last())
            collector.cancel()
        }

    @Test
    fun `the MCP sheet loads connector names once and keeps them`() =
        runTest(dispatcher) {
            var calls = 0
            val vm =
                viewModel(
                    sessionToken = { "tok" },
                    fetchConnectors = {
                        calls++
                        listOf("docs")
                    },
                )
            assertEquals(null, vm.uiState.value.connectors)
            assertEquals(ConnectorsLoadState.Idle, vm.uiState.value.connectorsLoadState)
            vm.loadConnectors()
            assertEquals(ConnectorsLoadState.Loading, vm.uiState.value.connectorsLoadState)
            vm.loadConnectors()
            advanceUntilIdle()
            vm.loadConnectors()
            advanceUntilIdle()
            assertEquals(listOf("docs"), vm.uiState.value.connectors)
            assertEquals(ConnectorsLoadState.Loaded, vm.uiState.value.connectorsLoadState)
            assertEquals(1, calls)
        }

    @Test
    fun `a failed connectors load marks Failed and allows retry`() =
        runTest(dispatcher) {
            var calls = 0
            val vm =
                viewModel(
                    sessionToken = { "tok" },
                    fetchConnectors = {
                        calls++
                        if (calls == 1) throw IllegalStateException("down")
                        listOf("crm")
                    },
                )
            vm.loadConnectors()
            advanceUntilIdle()
            assertEquals(null, vm.uiState.value.connectors)
            assertEquals(ConnectorsLoadState.Failed, vm.uiState.value.connectorsLoadState)
            vm.loadConnectors()
            assertEquals(ConnectorsLoadState.Loading, vm.uiState.value.connectorsLoadState)
            advanceUntilIdle()
            assertEquals(listOf("crm"), vm.uiState.value.connectors)
            assertEquals(ConnectorsLoadState.Loaded, vm.uiState.value.connectorsLoadState)
            assertEquals(2, calls)
        }

    @Test
    fun `a signed-out connectors load marks SignedOut without fetching and loads after sign-in`() =
        runTest(dispatcher) {
            var token: String? = null
            var calls = 0
            val vm =
                viewModel(
                    sessionToken = { token },
                    fetchConnectors = {
                        calls++
                        listOf("docs")
                    },
                )
            vm.loadConnectors()
            advanceUntilIdle()
            assertEquals(null, vm.uiState.value.connectors)
            assertEquals(ConnectorsLoadState.SignedOut, vm.uiState.value.connectorsLoadState)
            assertEquals(0, calls)

            token = "tok"
            vm.loadConnectors()
            advanceUntilIdle()
            assertEquals(listOf("docs"), vm.uiState.value.connectors)
            assertEquals(ConnectorsLoadState.Loaded, vm.uiState.value.connectorsLoadState)
            assertEquals(1, calls)
        }

    @Test
    fun `a memory fact becomes a global fact memory row`() {
        val item = memoryItemFromFact("  Likes chai  ")
        assertTrue(item.id.matches(Regex("^mem_[0-9a-f]{20}$")))
        assertEquals("Likes chai", item.title)
        assertEquals("fact", item.category)
        assertEquals("global", item.scope)
        assertEquals("a short fact needs no page", "", item.body)
    }

    @Test
    fun `a long reply saved to Memory keeps its whole text`() {
        val reply = "word ".repeat(400).trim()
        val item = memoryItemFromFact(reply)
        assertEquals(200, item.title.length)
        assertEquals(reply, item.body)
    }

    @Test
    fun `a formatted reply keeps its lines on the page and is plain in title and summary`() {
        val reply = "## Plan\n- **Book** flights\n- Pack\n```\nif x:\n    go()\n```"
        val item = memoryItemFromFact(reply)
        assertEquals(reply, item.body)
        assertFalse(item.title.contains("\n") || item.title.contains("**"))
        assertEquals(item.title, item.summary)
    }

    @Test
    fun `the summary Dua reads back holds more than the title`() {
        val reply = "word ".repeat(100) + "Hotel Lotus"
        assertTrue(memoryItemFromFact(reply).summary.endsWith("Hotel Lotus"))
        assertEquals(2000, memoryItemFromFact("a".repeat(5000)).summary.length)
    }

    @Test
    fun `saving a reply to Memory reloads the Memory list, a failed save does not`() =
        runTest(dispatcher) {
            val reloads = mutableListOf<SpaceSavedEvent.Target>()
            val collector = launch { SpaceSaveEvents.events.collect { reloads += it.target } }
            advanceUntilIdle()
            viewModel(saveMemory = {
                throw IllegalStateException("down")
            }, sessionToken = { "tok" }).saveMessageToMemory("Book flights")
            advanceUntilIdle()
            assertTrue(reloads.isEmpty())
            viewModel(saveMemory = {}, sessionToken = { "tok" }).saveMessageToMemory("Book flights")
            advanceUntilIdle()
            assertEquals(listOf(SpaceSavedEvent.Target.Memory), reloads)
            collector.cancel()
        }

    @Test
    fun `Save to Memory on a reply saves it and says so`() =
        runTest(dispatcher) {
            val saved = mutableListOf<String>()
            val vm = viewModel(saveMemory = { saved += it }, sessionToken = { "tok" })
            val events = mutableListOf<ChatUiEvent>()
            val collector = launch { vm.events.collect { events += it } }
            vm.saveMessageToMemory("  Book flights  ")
            advanceUntilIdle()
            assertEquals(listOf("Book flights"), saved)
            assertEquals(ChatUiEvent.ShowSnackbar("saved sentence"), events.last())
            collector.cancel()
        }

    @Test
    fun `an attached photo goes out as file bytes and Retry resends it`() =
        runTest(dispatcher) {
            val source = ModeRecordingSource(fail = true)
            val vm = viewModel(source = source, chatId = AGENT_CHAT_ID)
            val photo = ChatFilePayload("cat.jpg", "image/jpeg", "AAAA", 3)
            vm.addAttachment(ChatAttachment("cat.jpg", "[Attached photo: cat.jpg]", file = photo))
            vm.addAttachment(ChatAttachment("notes.txt", "[Attached file: notes.txt]\n```\nhi\n```"))

            assertTrue(vm.send("what is this?", emptySet()))
            advanceUntilIdle()
            vm.retryLastFailed(emptySet())
            advanceUntilIdle()

            // The text file stays inside the prompt; only the photo travels as bytes, on the send and the Retry.
            assertEquals(listOf(listOf(photo), listOf(photo)), source.sentFiles)
        }

    @Test
    fun `oversized attachment never enters contextChips or pendingAttachments`() =
        runTest(dispatcher) {
            val source = ModeRecordingSource()
            val vm = viewModel(source = source, chatId = AGENT_CHAT_ID)
            vm.addAttachment(
                ChatAttachment(
                    chipLabel = "large.pdf",
                    promptBlock = "[Attached file: large.pdf (application/pdf, 5.0 MB)]",
                    file = null,
                    tooLarge = true,
                ),
            )

            assertTrue(
                vm.uiState.value.contextChips
                    .isEmpty(),
            )
            assertTrue(
                vm.uiState.value.attachmentThumbnails
                    .isEmpty(),
            )
            assertFalse("cannot send with no text and rejected oversized attachment", vm.send("", emptySet()))
        }

    @Test
    fun `multi-photo queueing exposes thumbnails and clears them on remove and send`() =
        runTest(dispatcher) {
            val source = ModeRecordingSource()
            val vm = viewModel(source = source, chatId = AGENT_CHAT_ID)
            val photos =
                (1..5).map { idx ->
                    val payload = ChatFilePayload("photo_$idx.jpg", "image/jpeg", "AAAA$idx", 4)
                    ChatAttachment(
                        chipLabel = "photo_$idx.jpg",
                        promptBlock = "[Attached photo: photo_$idx.jpg]",
                        file = payload,
                        previewImage = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888).asImageBitmap(),
                    )
                }
            photos.forEach { vm.addAttachment(it) }
            vm.addAttachment(ChatAttachment("notes.txt", "[Attached file: notes.txt]"))

            assertEquals(
                listOf("photo_1.jpg", "photo_2.jpg", "photo_3.jpg", "photo_4.jpg", "photo_5.jpg", "notes.txt"),
                vm.uiState.value.contextChips,
            )
            assertEquals(
                setOf("photo_1.jpg", "photo_2.jpg", "photo_3.jpg", "photo_4.jpg", "photo_5.jpg"),
                vm.uiState.value.attachmentThumbnails.keys,
            )

            vm.removeContextChip("photo_2.jpg")
            assertFalse("removed photo chip should be absent", "photo_2.jpg" in vm.uiState.value.contextChips)
            assertFalse(
                "removed photo thumbnail should be absent",
                "photo_2.jpg" in vm.uiState.value.attachmentThumbnails,
            )

            assertTrue(vm.send("review these", emptySet()))
            advanceUntilIdle()

            assertTrue(
                "chips clear on send",
                vm.uiState.value.contextChips
                    .isEmpty(),
            )
            assertTrue(
                "thumbnails clear on send",
                vm.uiState.value.attachmentThumbnails
                    .isEmpty(),
            )
            assertEquals(4, source.sentFiles.single().size)
        }

    @Test
    fun `a normal thread never sends agentMode`() =
        runTest(dispatcher) {
            val source = ModeRecordingSource()
            val vm = viewModel(source = source, chatId = "chat_1")
            vm.selectMode(ChatModes.AGENTIC)
            vm.selectThinkingLevel("high")
            vm.send("hello", emptySet())
            advanceUntilIdle()

            assertEquals(listOf<String?>(null), source.modes)
            assertEquals(listOf<String?>(null), source.thinkingLevels)
        }

    @Test
    fun `mode and context chip updates change the ui state`() =
        runTest(dispatcher) {
            val vm = viewModel(source = FakeSource { "ok" })
            assertEquals(ChatModes.AUTO, vm.uiState.value.selectedMode)

            vm.selectMode(ChatModes.AGENTIC)
            assertEquals(ChatModes.AGENTIC, vm.uiState.value.selectedMode)
            vm.selectMode("Turbo")
            assertEquals("an unknown mode is ignored", ChatModes.AGENTIC, vm.uiState.value.selectedMode)

            vm.addContextChip("Memory")
            vm.addContextChip("Memory")
            vm.addContextChip("Recall")
            assertEquals(listOf("Memory", "Recall"), vm.uiState.value.contextChips)
            vm.removeContextChip("Memory")
            assertEquals(listOf("Recall"), vm.uiState.value.contextChips)

            // Sending a turn consumes the chips, as the composer always did.
            vm.send("use my notes", emptySet())
            assertEquals(emptyList<String>(), vm.uiState.value.contextChips)
            advanceUntilIdle()
        }

    @Test
    fun `an initial message is sent exactly once`() =
        runTest(dispatcher) {
            val source = FakeSource { "Welcome" }
            val vm = viewModel(source = source, initialMessage = " hello ")

            vm.start(emptySet())
            vm.start(emptySet())
            advanceUntilIdle()

            assertEquals(1, source.calls)
            assertEquals(
                listOf("hello", "Welcome"),
                vm.uiState.value.messages
                    .map { it.text },
            )
        }

    @Test
    fun `a cleared transcript reaches the open thread`() =
        runTest(dispatcher) {
            val store = ChatTranscriptStore()
            val vm = viewModel(store = store, source = FakeSource { "reply" })
            vm.start(emptySet())
            vm.send("hi", emptySet())
            advanceUntilIdle()
            assertEquals(2, vm.uiState.value.messages.size)

            store.clear("chat_1")
            advanceUntilIdle()
            assertEquals(emptyList<SavedMessage>(), vm.uiState.value.messages)
        }

    @Test
    fun `a snackbar event is delivered once`() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.showSnackbar("Coming soon")
            assertEquals(ChatUiEvent.ShowSnackbar("Coming soon"), vm.events.first())
        }

    @Test
    fun `progress events update progressStatus without losing concrete steps to wait keepalive`() =
        runTest(dispatcher) {
            val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
            val source =
                object : ChatDataSource {
                    override suspend fun sendMessage(
                        chatId: String,
                        text: String,
                        skills: Set<String>,
                        history: List<SavedMessage>,
                    ): String = ""

                    override suspend fun streamMessage(
                        chatId: String,
                        text: String,
                        skills: Set<String>,
                        history: List<SavedMessage>,
                        conversationId: String?,
                        onChunk: (agentId: String?, agentName: String?, delta: String) -> Unit,
                        onAgentDone: (agentId: String?, agentName: String?) -> Unit,
                        onProgress: (ChatProgressEvent) -> Unit,
                        onApproval: (PendingAgentApproval) -> Unit,
                        agentMode: String?,
                        files: List<ChatFilePayload>,
                        onSuggestion: (AgentSuggestion) -> Unit,
                        viaApi: Boolean,
                        contextActions: List<String>,
                        onMemoryFact: (String) -> Unit,
                        onThinking: (agentId: String?, agentName: String?, delta: String) -> Unit,
                        thinkingLevel: String?,
                        replyLanguage: String?,
                    ): String {
                        onProgress(ChatProgressEvent("wait", "Still working…"))
                        onProgress(ChatProgressEvent("plan", "Planning…"))
                        onProgress(ChatProgressEvent("wait", "Still working…"))
                        gate.await()
                        onChunk(null, null, "Done!")
                        onAgentDone(null, null)
                        return "Done!"
                    }
                }
            val vm = viewModel(source = source)
            vm.send("run task", emptySet())
            runCurrent()

            assertTrue(vm.uiState.value.isStreaming)
            assertEquals("Planning…", vm.uiState.value.progressStatus)

            gate.complete(Unit)
            advanceUntilIdle()
            assertFalse(vm.uiState.value.isStreaming)
            assertNull(vm.uiState.value.progressStatus)
            assertEquals(
                listOf("run task", "Done!"),
                vm.uiState.value.messages
                    .map { it.text },
            )
        }

    @Test
    fun `Dua AI tool-loop steps join the Thought card once per step id and move onto the reply`() =
        runTest(dispatcher) {
            val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
            val source =
                object : ChatDataSource {
                    override suspend fun sendMessage(
                        chatId: String,
                        text: String,
                        skills: Set<String>,
                        history: List<SavedMessage>,
                    ): String = ""

                    override suspend fun streamMessage(
                        chatId: String,
                        text: String,
                        skills: Set<String>,
                        history: List<SavedMessage>,
                        conversationId: String?,
                        onChunk: (agentId: String?, agentName: String?, delta: String) -> Unit,
                        onAgentDone: (agentId: String?, agentName: String?) -> Unit,
                        onProgress: (ChatProgressEvent) -> Unit,
                        onApproval: (PendingAgentApproval) -> Unit,
                        agentMode: String?,
                        files: List<ChatFilePayload>,
                        onSuggestion: (AgentSuggestion) -> Unit,
                        viaApi: Boolean,
                        contextActions: List<String>,
                        onMemoryFact: (String) -> Unit,
                        onThinking: (agentId: String?, agentName: String?, delta: String) -> Unit,
                        thinkingLevel: String?,
                        replyLanguage: String?,
                    ): String {
                        onProgress(ChatProgressEvent("wait", "Still working…"))
                        onProgress(ChatProgressEvent("plan", "Planning…"))
                        onProgress(ChatProgressEvent("search", "Searching the web…"))
                        onProgress(ChatProgressEvent("wait", "Still working…"))
                        onProgress(ChatProgressEvent("search", "Searching the web", "done"))
                        onThinking(null, null, "Compare karte hain.")
                        gate.await()
                        onChunk(null, null, "Done!")
                        onAgentDone(null, null)
                        return "Done!"
                    }
                }
            val vm = viewModel(source = source, chatId = AGENT_CHAT_ID)
            vm.send("compare", emptySet())
            runCurrent()

            assertEquals(
                listOf("plan", "search"),
                vm.uiState.value.liveSteps
                    .map { it.step },
            )
            assertEquals(
                "- Planning…\n- Searching the web\n\nCompare karte hain.",
                vm.uiState.value.liveCardText,
            )

            gate.complete(Unit)
            advanceUntilIdle()
            assertTrue(
                vm.uiState.value.liveSteps
                    .isEmpty(),
            )
            assertEquals(
                "- Planning…\n- Searching the web\n\nCompare karte hain.",
                vm.uiState.value.messages
                    .last()
                    .thinking,
            )
        }

    @Test
    fun `team steps update in place in group chats and use localized status labels`() =
        runTest(dispatcher) {
            val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
            val label = "Researcher: Compare launch windows"
            val source =
                ThinkingSource(
                    gate = gate,
                    progress =
                        listOf(
                            ChatProgressEvent("team:agent-a", label, "active"),
                            ChatProgressEvent("team:agent-a", label, "done"),
                        ),
                )
            val vm = viewModel(source = source, chatId = "group:team-chat", isGroup = true)
            vm.send("Compare these options", emptySet())
            runCurrent()

            assertEquals(
                listOf(ChatProgressEvent("team:agent-a", "$label · Done", "done")),
                vm.uiState.value.liveSteps,
            )
            assertEquals("- $label · Done", vm.uiState.value.liveCardText)

            gate.complete(Unit)
            advanceUntilIdle()
            assertEquals(
                "- $label · Done",
                vm.uiState.value.messages
                    .last()
                    .thinking,
            )
        }

    @Test
    fun `approval events render inline and reviewApproval transitions to server outcome`() =
        runTest(dispatcher) {
            var submitted: Pair<String, Boolean>? = null
            val source =
                object : ChatDataSource {
                    override suspend fun sendMessage(
                        chatId: String,
                        text: String,
                        skills: Set<String>,
                        history: List<SavedMessage>,
                    ): String = ""

                    override suspend fun streamMessage(
                        chatId: String,
                        text: String,
                        skills: Set<String>,
                        history: List<SavedMessage>,
                        conversationId: String?,
                        onChunk: (agentId: String?, agentName: String?, delta: String) -> Unit,
                        onAgentDone: (agentId: String?, agentName: String?) -> Unit,
                        onProgress: (ChatProgressEvent) -> Unit,
                        onApproval: (PendingAgentApproval) -> Unit,
                        agentMode: String?,
                        files: List<ChatFilePayload>,
                        onSuggestion: (AgentSuggestion) -> Unit,
                        viaApi: Boolean,
                        contextActions: List<String>,
                        onMemoryFact: (String) -> Unit,
                        onThinking: (agentId: String?, agentName: String?, delta: String) -> Unit,
                        thinkingLevel: String?,
                        replyLanguage: String?,
                    ): String {
                        onApproval(
                            PendingAgentApproval(
                                id = "act_1234567890abcdef",
                                tool = "propose_changes",
                                title = "Edit README.md",
                                details = listOf("repo: KRFbrothers/Dua-Android-UI"),
                            ),
                        )
                        return ""
                    }

                    override suspend fun submitAgentAction(
                        approvalId: String,
                        approve: Boolean,
                    ): AgentActionResult {
                        submitted = approvalId to approve
                        return AgentActionResult(
                            status = "done",
                            text = "Applied update to README.md",
                            tool = "propose_changes",
                        )
                    }
                }
            val vm = viewModel(source = source)
            vm.send("update readme", emptySet())
            advanceUntilIdle()

            val card =
                vm.uiState.value.pendingApprovals
                    .single()
            assertEquals("Edit README.md", card.title)
            assertNull(card.resolutionStatus)

            vm.reviewApproval(card.id, approve = true)
            advanceUntilIdle()

            assertEquals("act_1234567890abcdef" to true, submitted)
            val settled =
                vm.uiState.value.pendingApprovals
                    .single()
            assertFalse(settled.submitting)
            assertEquals("done", settled.resolutionStatus)
            assertEquals("Applied update to README.md", settled.resolutionText)
        }

    @Test
    fun `sendVoiceNote returns false and emits busy snackbar instead of dropping while streaming`() =
        runTest(dispatcher) {
            val gate = kotlinx.coroutines.CompletableDeferred<String>()
            val source = FakeSource { gate.await() }
            val vm = viewModel(source = source)
            assertTrue(vm.send("hold", emptySet()))
            runCurrent()
            assertTrue(vm.uiState.value.isStreaming)

            val accepted =
                vm.sendVoiceNote(
                    localPath = "/tmp/v.m4a",
                    fileName = "v.m4a",
                    bytes = byteArrayOf(1, 2, 3),
                    skills = emptySet(),
                    transcribeFailedMsg = "transcribe failed",
                )
            assertFalse(accepted)
            assertEquals(ChatUiEvent.ShowSnackbar("voice note busy sentence"), vm.events.first())

            gate.complete("done")
            advanceUntilIdle()
        }

    @Test
    fun `togglePinMessage pins and unpins server message and updates pinnedMessages`() =
        runTest(dispatcher) {
            val convId = "11111111-1111-4111-8111-111111111111"
            val store = ChatTranscriptStore()
            val msg =
                SavedMessage(
                    who = SavedMessage.AGENT,
                    text = "Key decision",
                    time = "Now",
                    serverId = "22222222-2222-4222-8222-222222222222",
                )
            store.append("conv-$convId", msg)
            val convSource = InMemoryConversationsDataSource()
            val factory =
                viewModelFactory {
                    initializer {
                        ChatViewModel(
                            args = ChatArgs(chatId = "conv-$convId", chatTitle = "Planner", conversationId = convId),
                            transcriptStore = store,
                            strings = strings,
                            conversationsSource = convSource,
                            ioDispatcher = dispatcher,
                            sessionToken = { "tok" },
                            fetchRemoteSkills = { emptyList() },
                        )
                    }
                }
            val vm = ViewModelProvider(viewModelStore, factory)["vm-pin-${created++}", ChatViewModel::class.java]
            advanceUntilIdle()

            vm.togglePinMessage(msg, "pin failed")
            advanceUntilIdle()

            assertEquals(
                listOf("22222222-2222-4222-8222-222222222222"),
                vm.uiState.value.pinnedMessages
                    .mapNotNull { it.serverId },
            )
            assertTrue(
                vm.uiState.value.messages
                    .single()
                    .pinned,
            )

            vm.togglePinMessage(
                vm.uiState.value.messages
                    .single(),
                "pin failed",
            )
            advanceUntilIdle()

            assertTrue(
                vm.uiState.value.pinnedMessages
                    .isEmpty(),
            )
            assertFalse(
                vm.uiState.value.messages
                    .single()
                    .pinned,
            )
        }

    @Test
    fun `deleteMessage removes server message from store and pinned list`() =
        runTest(dispatcher) {
            val convId = "11111111-1111-4111-8111-111111111112"
            val msgId = "22222222-2222-4222-8222-222222222223"
            val store = ChatTranscriptStore()
            val msg =
                SavedMessage(who = SavedMessage.USER, text = "Delete me", time = "Now", serverId = msgId, pinned = true)
            store.append("conv-$convId", msg)
            val convSource = InMemoryConversationsDataSource()
            convSource.pinMessage(convId, msgId, true)
            val factory =
                viewModelFactory {
                    initializer {
                        ChatViewModel(
                            args = ChatArgs(chatId = "conv-$convId", chatTitle = "Planner", conversationId = convId),
                            transcriptStore = store,
                            strings = strings,
                            conversationsSource = convSource,
                            ioDispatcher = dispatcher,
                            sessionToken = { "tok" },
                            fetchRemoteSkills = { emptyList() },
                        )
                    }
                }
            val vm = ViewModelProvider(viewModelStore, factory)["vm-del-${created++}", ChatViewModel::class.java]
            advanceUntilIdle()

            vm.deleteMessage(msg, "delete failed")
            advanceUntilIdle()

            assertTrue(
                vm.uiState.value.messages
                    .isEmpty(),
            )
            assertTrue(
                vm.uiState.value.pinnedMessages
                    .isEmpty(),
            )
        }

    @Test
    fun `saveMessagesToSpace persists artifact and emits confirmation snackbar`() =
        runTest(dispatcher) {
            val artifacts = InMemoryArtifactsDataSource()
            val factory =
                viewModelFactory {
                    initializer {
                        ChatViewModel(
                            args = ChatArgs(chatId = "chat_space", chatTitle = "Planner"),
                            transcriptStore = ChatTranscriptStore(),
                            strings = strings,
                            ioDispatcher = dispatcher,
                            sessionToken = { "tok" },
                            fetchRemoteSkills = { emptyList() },
                            artifactsDataSource = artifacts,
                        )
                    }
                }
            val vm = ViewModelProvider(viewModelStore, factory)["vm-space-${created++}", ChatViewModel::class.java]
            advanceUntilIdle()

            vm.saveMessagesToSpace(
                msgs = listOf(SavedMessage(SavedMessage.AGENT, "# Launch Checklist\nShip Phase 2B", "Now")),
                savedMsg = "Saved to Space",
                failedMsg = "Save failed",
            )
            advanceUntilIdle()

            val saved = artifacts.fetch()
            assertEquals(1, saved.size)
            assertEquals("Launch Checklist", saved.single().title)
            assertEquals("document", saved.single().kind)
            assertEquals(ChatUiEvent.ShowSnackbar("Saved to Space"), vm.events.first())
        }

    @Test
    fun `loadForwardTargets filters active thread and forwardMessages posts to destination`() =
        runTest(dispatcher) {
            val activeConv = "11111111-1111-4111-8111-111111111113"
            val targetConv = "33333333-3333-4333-8333-333333333333"
            val convSource =
                InMemoryConversationsDataSource(
                    seed =
                        listOf(
                            ConversationItem(id = activeConv, title = "Current"),
                            ConversationItem(id = targetConv, title = "Project Team"),
                        ),
                )
            val factory =
                viewModelFactory {
                    initializer {
                        ChatViewModel(
                            args =
                                ChatArgs(
                                    chatId = "conv-$activeConv",
                                    chatTitle = "Current",
                                    conversationId = activeConv,
                                ),
                            transcriptStore = ChatTranscriptStore(),
                            strings = strings,
                            conversationsSource = convSource,
                            ioDispatcher = dispatcher,
                            sessionToken = { "tok" },
                            fetchRemoteSkills = { emptyList() },
                        )
                    }
                }
            val vm = ViewModelProvider(viewModelStore, factory)["vm-fwd-${created++}", ChatViewModel::class.java]
            advanceUntilIdle()

            vm.loadForwardTargets()
            advanceUntilIdle()

            assertEquals(
                listOf(targetConv),
                vm.uiState.value.forwardTargets
                    .map { it.id },
            )

            vm.forwardMessages(
                targetConversationId = targetConv,
                msgs = listOf(SavedMessage(SavedMessage.AGENT, "Forwarded note", "Now")),
                sentMsg = "Forwarded",
                failedMsg = "Forward failed",
            )
            advanceUntilIdle()

            assertEquals("Forwarded note", convSource.fetchMessages(targetConv).single().text)
            assertEquals(ChatUiEvent.ShowSnackbar("Forwarded"), vm.events.first())
        }

    @Test
    fun `refreshFromRealtime syncs remote messages and pinned flags`() =
        runTest(dispatcher) {
            val convId = "11111111-1111-4111-8111-111111111114"
            val convSource = InMemoryConversationsDataSource()
            val initial = convSource.postConversationMessage(convId, "Initial")
            val factory =
                viewModelFactory {
                    initializer {
                        ChatViewModel(
                            args = ChatArgs(chatId = convId, chatTitle = "Planner", conversationId = convId),
                            transcriptStore = ChatTranscriptStore(),
                            strings = strings,
                            conversationsSource = convSource,
                            ioDispatcher = dispatcher,
                            sessionToken = { "tok" },
                            fetchRemoteSkills = { emptyList() },
                        )
                    }
                }
            val vm = ViewModelProvider(viewModelStore, factory)["vm-rt-${created++}", ChatViewModel::class.java]
            vm.start(emptySet())
            advanceUntilIdle()

            val posted = convSource.postConversationMessage(convId, "Live update")
            convSource.pinMessage(convId, posted.serverId!!, true)
            vm.refreshFromRealtime(convId)
            advanceUntilIdle()

            assertEquals(
                listOf("Initial", "Live update"),
                vm.uiState.value.messages
                    .map { it.text },
            )
            assertEquals(
                listOf(posted.serverId),
                vm.uiState.value.pinnedMessages
                    .mapNotNull { it.serverId },
            )
            assertFalse(
                vm.uiState.value.messages
                    .first { it.serverId == initial.serverId }
                    .pinned,
            )
            assertTrue(
                vm.uiState.value.messages
                    .first { it.serverId == posted.serverId }
                    .pinned,
            )
        }

    @Test
    fun `reopening already-loaded thread refreshes pin flags from server`() =
        runTest(dispatcher) {
            val convId = "11111111-1111-4111-8111-111111111115"
            val convSource = InMemoryConversationsDataSource()
            val msgA = convSource.postConversationMessage(convId, "First message")
            val msgB = convSource.postConversationMessage(convId, "Second message")
            convSource.pinMessage(convId, msgB.serverId!!, true)

            val store = ChatTranscriptStore()
            // Cached thread still holds stale pinned flags (A=true, B=false).
            store.append(convId, msgA.copy(pinned = true))
            store.append(convId, msgB.copy(pinned = false))

            val factory =
                viewModelFactory {
                    initializer {
                        ChatViewModel(
                            args = ChatArgs(chatId = convId, chatTitle = "Planner", conversationId = convId),
                            transcriptStore = store,
                            strings = strings,
                            conversationsSource = convSource,
                            ioDispatcher = dispatcher,
                            sessionToken = { "tok" },
                            fetchRemoteSkills = { emptyList() },
                        )
                    }
                }
            val vm = ViewModelProvider(viewModelStore, factory)["vm-reopen-${created++}", ChatViewModel::class.java]
            vm.start(emptySet())
            advanceUntilIdle()

            assertFalse(
                vm.uiState.value.messages
                    .first { it.serverId == msgA.serverId }
                    .pinned,
            )
            assertTrue(
                vm.uiState.value.messages
                    .first { it.serverId == msgB.serverId }
                    .pinned,
            )
            assertEquals(
                listOf(msgB.serverId),
                vm.uiState.value.pinnedMessages
                    .mapNotNull { it.serverId },
            )
        }

    @Test
    fun `signed-in deleteMessage without serverId backfills via mergeServerMessageIds before server delete`() =
        runTest(dispatcher) {
            val convId = "11111111-1111-4111-8111-111111111116"
            val convSource = InMemoryConversationsDataSource()
            convSource.postConversationMessage(convId, "Hello server")

            val store = ChatTranscriptStore()
            val localMsg = SavedMessage(who = SavedMessage.USER, text = "Hello server", time = "Now", serverId = null)
            store.append("conv-$convId", localMsg)

            val factory =
                viewModelFactory {
                    initializer {
                        ChatViewModel(
                            args = ChatArgs(chatId = "conv-$convId", chatTitle = "Planner", conversationId = convId),
                            transcriptStore = store,
                            strings = strings,
                            conversationsSource = convSource,
                            ioDispatcher = dispatcher,
                            sessionToken = { "tok" },
                            fetchRemoteSkills = { emptyList() },
                        )
                    }
                }
            val vm =
                ViewModelProvider(viewModelStore, factory)[
                    "vm-del-backfill-${created++}",
                    ChatViewModel::class.java,
                ]
            advanceUntilIdle()

            vm.deleteMessage(localMsg, "delete failed")
            advanceUntilIdle()

            assertTrue(
                vm.uiState.value.messages
                    .isEmpty(),
            )
            assertTrue(convSource.fetchMessages(convId).isEmpty())
        }

    @Test
    fun `signed-in deleteMessage keeps message and shows error when serverId or conversationId unavailable`() =
        runTest(dispatcher) {
            val convId = "11111111-1111-4111-8111-111111111117"
            val convSource = InMemoryConversationsDataSource()
            val store = ChatTranscriptStore()
            val unsynced =
                SavedMessage(who = SavedMessage.USER, text = "Only local text", time = "Now", serverId = null)
            store.append("conv-$convId", unsynced)

            val factory =
                viewModelFactory {
                    initializer {
                        ChatViewModel(
                            args = ChatArgs(chatId = "conv-$convId", chatTitle = "Planner", conversationId = convId),
                            transcriptStore = store,
                            strings = strings,
                            conversationsSource = convSource,
                            ioDispatcher = dispatcher,
                            sessionToken = { "tok" },
                            fetchRemoteSkills = { emptyList() },
                        )
                    }
                }
            val vm = ViewModelProvider(viewModelStore, factory)["vm-del-fail-${created++}", ChatViewModel::class.java]
            advanceUntilIdle()

            vm.deleteMessage(unsynced, "delete failed")
            advanceUntilIdle()

            assertEquals(listOf(unsynced), vm.uiState.value.messages)
            assertEquals(ChatUiEvent.ShowSnackbar("delete failed"), vm.events.first())

            // Also signed-in without a server conversationId: keeps message and surfaces error.
            val noConvStore = ChatTranscriptStore()
            noConvStore.append("chat_no_conv", unsynced)
            val noConvFactory =
                viewModelFactory {
                    initializer {
                        ChatViewModel(
                            args = ChatArgs(chatId = "chat_no_conv", chatTitle = "Planner", conversationId = null),
                            transcriptStore = noConvStore,
                            strings = strings,
                            conversationsSource = convSource,
                            ioDispatcher = dispatcher,
                            sessionToken = { "tok" },
                            fetchRemoteSkills = { emptyList() },
                        )
                    }
                }
            val noConvVm =
                ViewModelProvider(viewModelStore, noConvFactory)[
                    "vm-del-noconv-${created++}",
                    ChatViewModel::class.java,
                ]
            advanceUntilIdle()

            noConvVm.deleteMessage(unsynced, "delete failed")
            advanceUntilIdle()

            assertEquals(listOf(unsynced), noConvVm.uiState.value.messages)
            assertEquals(ChatUiEvent.ShowSnackbar("delete failed"), noConvVm.events.first())
        }

    @Test
    fun `clearChatHistory clears server messages when signed in and falls back cleanly when conversationId missing`() =
        runTest(dispatcher) {
            val convId = "11111111-1111-4111-8111-111111111118"
            val convSource = InMemoryConversationsDataSource()
            convSource.postConversationMessage(convId, "Hello server")

            val store = ChatTranscriptStore()
            store.append("conv-$convId", SavedMessage(who = SavedMessage.USER, text = "Hello server", time = "Now"))
            val factory =
                viewModelFactory {
                    initializer {
                        ChatViewModel(
                            args = ChatArgs(chatId = "conv-$convId", chatTitle = "Planner", conversationId = convId),
                            transcriptStore = store,
                            strings = strings,
                            conversationsSource = convSource,
                            ioDispatcher = dispatcher,
                            sessionToken = { "tok" },
                            fetchRemoteSkills = { emptyList() },
                        )
                    }
                }
            val vm = ViewModelProvider(viewModelStore, factory)["vm-clear-ok-${created++}", ChatViewModel::class.java]
            advanceUntilIdle()

            vm.clearChatHistory("clear failed")
            advanceUntilIdle()

            assertTrue(
                vm.uiState.value.messages
                    .isEmpty(),
            )
            assertTrue(convSource.fetchMessages(convId).isEmpty())

            // Signed-in without a server conversationId: keeps local messages and emits error snackbar.
            val missingStore = ChatTranscriptStore()
            val kept = SavedMessage(who = SavedMessage.USER, text = "Keep me", time = "Now")
            missingStore.append("chat_missing_clear", kept)
            val missingFactory =
                viewModelFactory {
                    initializer {
                        ChatViewModel(
                            args =
                                ChatArgs(
                                    chatId = "chat_missing_clear",
                                    chatTitle = "Planner",
                                    conversationId = null,
                                ),
                            transcriptStore = missingStore,
                            strings = strings,
                            conversationsSource = convSource,
                            ioDispatcher = dispatcher,
                            sessionToken = { "tok" },
                            fetchRemoteSkills = { emptyList() },
                        )
                    }
                }
            val missingVm =
                ViewModelProvider(viewModelStore, missingFactory)[
                    "vm-clear-fail-${created++}",
                    ChatViewModel::class.java,
                ]
            advanceUntilIdle()

            missingVm.clearChatHistory("clear failed")
            advanceUntilIdle()

            assertEquals(listOf(kept), missingVm.uiState.value.messages)
            assertEquals(ChatUiEvent.ShowSnackbar("clear failed"), missingVm.events.first())
        }

    @Test
    fun `attachMemory, enhancePrompt, and oneByOne forwardMessages work end to end`() =
        runTest(dispatcher) {
            var sentMemory: String? = null
            val chatSource =
                object : ChatDataSource {
                    override suspend fun sendMessage(
                        chatId: String,
                        text: String,
                        skills: Set<String>,
                        history: List<SavedMessage>,
                    ): String = "ok"

                    override suspend fun streamMessage(
                        chatId: String,
                        text: String,
                        skills: Set<String>,
                        history: List<SavedMessage>,
                        conversationId: String?,
                        onChunk: (String?, String?, String) -> Unit,
                        onAgentDone: (String?, String?) -> Unit,
                        onProgress: (ChatProgressEvent) -> Unit,
                        onApproval: (PendingAgentApproval) -> Unit,
                        agentMode: String?,
                        files: List<ChatFilePayload>,
                        onSuggestion: (AgentSuggestion) -> Unit,
                        viaApi: Boolean,
                        contextActions: List<String>,
                        onMemoryFact: (String) -> Unit,
                        onThinking: (String?, String?, String) -> Unit,
                        thinkingLevel: String?,
                        replyLanguage: String?,
                        memory: String?,
                    ): String {
                        sentMemory = memory
                        onChunk(null, null, "Reply")
                        onAgentDone(null, null)
                        return "Reply"
                    }
                }
            val memRepo =
                MemoryRepository(
                    seed = listOf(MemoryItem("mem_1", "Brand Green", "#087C45", "", "Preference")),
                    loadDelayMs = 0L,
                ).also { it.load() }
            val convSource = InMemoryConversationsDataSource()
            val store = ChatTranscriptStore()
            var enhanceCapturedIds: List<String> = emptyList()
            val factory =
                viewModelFactory {
                    initializer {
                        ChatViewModel(
                            args = ChatArgs(chatId = AGENT_CHAT_ID, chatTitle = "Dua AI", isDuaAiConversation = true),
                            transcriptStore = store,
                            strings = strings,
                            chatDataSource = chatSource,
                            conversationsSource = convSource,
                            ioDispatcher = dispatcher,
                            sessionToken = { "tok" },
                            fetchRemoteSkills = { emptyList() },
                            memoryRepository = memRepo,
                            enhancePromptFn = { prompt, ids ->
                                enhanceCapturedIds = ids
                                "Enhanced: $prompt"
                            },
                        )
                    }
                }
            val vm = ViewModelProvider(viewModelStore, factory)["vm-phase3a-${created++}", ChatViewModel::class.java]
            advanceUntilIdle()

            val attached = MemoryItem("mem_1", "Brand Green", "#087C45", "", "Preference")
            vm.attachMemory(attached)
            assertEquals(listOf(attached), vm.uiState.value.attachedMemories)

            var applied = ""
            vm.enhancePrompt("draw button", "empty", "fail", "applied") { applied = it }
            advanceUntilIdle()
            assertEquals("Enhanced: draw button", applied)
            assertEquals(listOf("mem_1"), enhanceCapturedIds)
            assertEquals(ChatUiEvent.ShowSnackbar("applied"), vm.events.first())

            assertTrue(vm.send("draw button", emptySet()))
            advanceUntilIdle()
            assertTrue(sentMemory?.contains("Brand Green") == true)
            assertTrue(
                vm.uiState.value.attachedMemories
                    .isEmpty(),
            )

            val msg1 = SavedMessage(who = SavedMessage.USER, text = "First note", time = "Now")
            val msg2 = SavedMessage(who = SavedMessage.AGENT, text = "Second note", time = "Now")
            vm.forwardMessages(
                "11111111-1111-4111-8111-111111111119",
                listOf(msg1, msg2),
                "sent",
                "failed",
                oneByOne = true,
            )
            advanceUntilIdle()
            assertEquals(
                listOf("First note", "Second note"),
                convSource.fetchMessages("11111111-1111-4111-8111-111111111119").map { it.text },
            )
        }

    @Test
    fun `creating a plan does not start the task`() =
        runTest(dispatcher) {
            val tasks = FakeTasks()
            val vm = planViewModel(tasks)

            vm.createTaskPlan("  pack for the trip  ")
            advanceUntilIdle()

            assertEquals(listOf("create"), tasks.calls)
            val card =
                vm.uiState.value.planCards
                    .single()
            assertEquals(PlanCardPhase.Ready, card.phase)
            assertEquals("task-1", card.taskId)
            assertEquals(listOf("Research", "Check", "Write"), card.steps)
            assertEquals("pack for the trip", tasks.saved?.prompt)
        }

    /** The server answers 404 for a chat it does not have, so only a channel's id goes with the task. */
    @Test
    fun `a plan is tied to its channel and to no chat outside one`() =
        runTest(dispatcher) {
            val inChannel = FakeTasks()
            planViewModel(inChannel).createTaskPlan("pack", channelId = "c1")
            val outside = FakeTasks()
            planViewModel(outside).createTaskPlan("pack")
            advanceUntilIdle()

            assertEquals(listOf("create"), inChannel.calls)
            assertEquals("c1", inChannel.madeIn)
            assertEquals(listOf("create"), outside.calls)
            assertEquals(null, outside.madeIn)
        }

    @Test
    fun `a task that cannot be planned says why and sends nothing`() =
        runTest(dispatcher) {
            val tasks = FakeTasks()
            val vm = planViewModel(tasks)
            val events = mutableListOf<ChatUiEvent>()
            val collector = launch { vm.events.collect { events += it } }

            vm.createTaskPlan("a".repeat(4001))
            advanceUntilIdle()
            assertEquals(ChatUiEvent.ShowSnackbar("too long sentence"), events.last())
            assertTrue(
                vm.uiState.value.planCards
                    .isEmpty() && tasks.calls.isEmpty(),
            )

            vm.createTaskPlan("pack")
            vm.createTaskPlan("book")
            advanceUntilIdle()
            assertTrue(ChatUiEvent.ShowSnackbar("plan busy sentence") in events)
            assertEquals(listOf("create"), tasks.calls)
            collector.cancel()
        }

    @Test
    fun `creating a task while signed out asks to sign in`() =
        runTest(dispatcher) {
            val tasks = FakeTasks()
            val vm = viewModel(chatId = AGENT_CHAT_ID, tasks = tasks)
            val events = mutableListOf<ChatUiEvent>()
            val collector = launch { vm.events.collect { events += it } }
            vm.createTaskPlan("pack")
            advanceUntilIdle()
            assertEquals(ChatUiEvent.ShowSnackbar("sign in sentence"), events.last())
            assertTrue(tasks.calls.isEmpty())
            collector.cancel()
        }

    @Test
    fun `start runs once when tapped twice`() =
        runTest(dispatcher) {
            val tasks = FakeTasks()
            val vm = planViewModel(tasks)
            vm.createTaskPlan("pack")
            advanceUntilIdle()

            vm.startTask("task-1")
            vm.startTask("task-1")
            advanceUntilIdle()

            assertEquals(listOf("create", "start:task-1"), tasks.calls)
            assertEquals(
                PlanCardPhase.Running,
                vm.uiState.value.planCards
                    .single()
                    .phase,
            )
        }

    @Test
    fun `cancel leaves the task unstarted`() =
        runTest(dispatcher) {
            val tasks = FakeTasks()
            val vm = planViewModel(tasks)
            vm.createTaskPlan("pack")
            advanceUntilIdle()

            vm.cancelPlan("task-1")
            advanceUntilIdle()

            assertEquals(listOf("create", "cancel:task-1"), tasks.calls)
            assertEquals(
                PlanCardPhase.Cancelled,
                vm.uiState.value.planCards
                    .single()
                    .phase,
            )
        }

    @Test
    fun `a plan with no steps stays ready to start`() =
        runTest(dispatcher) {
            val tasks = FakeTasks(steps = emptyList())
            val vm = planViewModel(tasks)
            vm.createTaskPlan("pack")
            advanceUntilIdle()

            val card =
                vm.uiState.value.planCards
                    .single()
            assertEquals(PlanCardPhase.Ready, card.phase)
            assertTrue(card.steps.isEmpty())
            assertEquals(listOf("create"), tasks.calls)
        }

    @Test
    fun `reopening the chat restores the card from the task`() =
        runTest(dispatcher) {
            val tasks = FakeTasks()
            val store = ChatTranscriptStore()
            val first = planViewModel(tasks, store)
            first.createTaskPlan("pack")
            advanceUntilIdle()
            tasks.saved = tasks.saved?.copy(state = DuaTaskState.Completed)

            // A reply source keeps start() off the live history call. The card still reloads from the task id.
            val reopened =
                viewModel(
                    store = store,
                    source = FakeSource { "ok" },
                    chatId = AGENT_CHAT_ID,
                    tasks = tasks,
                    sessionToken = { "token" },
                )
            reopened.start(emptySet())
            advanceUntilIdle()

            val card =
                reopened.uiState.value.planCards
                    .single()
            assertEquals(PlanCardPhase.Done, card.phase)
            assertEquals(listOf("Research", "Check", "Write"), card.steps)
            assertTrue(tasks.calls.none { it.startsWith("start:") })
        }

    /** A signed-in thread whose history comes from [source]. */
    private fun savedThread(
        chatId: String,
        source: ConversationsDataSource,
        isNewThread: Boolean = false,
        store: ChatTranscriptStore = ChatTranscriptStore(),
    ): ChatViewModel {
        val factory =
            viewModelFactory {
                initializer {
                    ChatViewModel(
                        args = ChatArgs(chatId = chatId, chatTitle = "Planner", isNewThread = isNewThread),
                        transcriptStore = store,
                        strings = strings,
                        conversationsSource = source,
                        ioDispatcher = dispatcher,
                        sessionToken = { "tok" },
                        fetchRemoteSkills = { emptyList() },
                    )
                }
            }
        return ViewModelProvider(viewModelStore, factory)["vm-history-${created++}", ChatViewModel::class.java]
    }

    @Test
    fun `a saved thread is loading until its messages arrive`() =
        runTest(dispatcher) {
            val source =
                object : ConversationsDataSource by InMemoryConversationsDataSource() {
                    override suspend fun fetchMessages(
                        id: String,
                        limit: Int,
                        before: String?,
                    ): List<SavedMessage> {
                        delay(4_000)
                        return listOf(SavedMessage(SavedMessage.USER, "plan my day", "9:00", serverId = "u1"))
                    }
                }
            val vm = savedThread("11111111-1111-4111-8111-111111111131", source)
            vm.start(emptySet())
            advanceTimeBy(1_000)
            assertTrue(vm.uiState.value.isLoadingHistory)
            assertTrue(
                vm.uiState.value.messages
                    .isEmpty(),
            )

            advanceUntilIdle()
            assertFalse(vm.uiState.value.isLoadingHistory)
            assertFalse(vm.uiState.value.historyLoadFailed)
            assertEquals(
                listOf("plan my day"),
                vm.uiState.value.messages
                    .map { it.text },
            )
        }

    @Test
    fun `a reply that finished after the chat was left shows when it is opened again`() =
        runTest(dispatcher) {
            val source =
                object : ConversationsDataSource by InMemoryConversationsDataSource() {
                    override suspend fun fetchMessages(
                        id: String,
                        limit: Int,
                        before: String?,
                    ) = listOf(
                        SavedMessage(SavedMessage.USER, "write a story", "9:00", serverId = "u1"),
                        SavedMessage(SavedMessage.AGENT, "Once upon a time", "9:01", serverId = "a1"),
                    )
                }
            val chatId = "11111111-1111-4111-8111-111111111135"
            // What the phone kept when the chat was left: the question alone.
            val store = ChatTranscriptStore()
            store.append(chatId, SavedMessage(SavedMessage.USER, "write a story", "9:00"))
            val vm = savedThread(chatId, source, store = store)
            vm.start(emptySet())
            advanceUntilIdle()
            assertEquals(
                listOf("write a story", "Once upon a time"),
                vm.uiState.value.messages
                    .map { it.text },
            )
        }

    @Test
    fun `a failed history load says so and Retry loads the messages`() =
        runTest(dispatcher) {
            var calls = 0
            val source =
                object : ConversationsDataSource by InMemoryConversationsDataSource() {
                    override suspend fun fetchMessages(
                        id: String,
                        limit: Int,
                        before: String?,
                    ): List<SavedMessage> {
                        if (++calls == 1) throw ApiError.forStatus(503, "Conversations")
                        return listOf(SavedMessage(SavedMessage.USER, "plan my day", "9:00", serverId = "u1"))
                    }
                }
            val vm = savedThread("11111111-1111-4111-8111-111111111132", source)
            vm.start(emptySet())
            advanceUntilIdle()
            assertTrue(vm.uiState.value.historyLoadFailed)
            assertFalse(vm.uiState.value.isLoadingHistory)

            vm.reloadHistory()
            advanceUntilIdle()
            assertFalse(vm.uiState.value.historyLoadFailed)
            assertEquals(
                listOf("plan my day"),
                vm.uiState.value.messages
                    .map { it.text },
            )
        }

    @Test
    fun `a failed lookup of the Dua AI conversation is not shown as an empty chat`() =
        runTest(dispatcher) {
            val source =
                object : ConversationsDataSource by InMemoryConversationsDataSource() {
                    override suspend fun fetch(query: String?): List<ConversationItem> =
                        throw ApiError.forStatus(503, "Conversations")
                }
            val vm = savedThread(AGENT_CHAT_ID, source)
            vm.start(emptySet())
            advanceUntilIdle()
            assertTrue(vm.uiState.value.historyLoadFailed)
        }

    /** Without this the row belonged to nobody, and the server answered without the agent's instructions. */
    @Test
    fun `the first send of a new agent chat saves it under that agent`() =
        runTest(dispatcher) {
            val added = mutableListOf<ConversationItem>()
            val conversations =
                object : ConversationsDataSource by InMemoryConversationsDataSource() {
                    // The server does not know this chat yet.
                    override suspend fun fetchMessages(
                        id: String,
                        limit: Int,
                        before: String?,
                    ): List<SavedMessage> = throw ApiError.forStatus(404, "Messages")

                    override suspend fun add(item: ConversationItem): ConversationItem {
                        added += item
                        return item
                    }
                }

            fun sendIn(
                uuid: String,
                agentId: String?,
            ) {
                val factory =
                    viewModelFactory {
                        initializer {
                            ChatViewModel(
                                args =
                                    ChatArgs(
                                        chatId = "agent_$uuid",
                                        chatTitle = "Writer",
                                        isNewThread = true,
                                        agentId = agentId,
                                    ),
                                transcriptStore = ChatTranscriptStore(),
                                strings = strings,
                                chatDataSource = ModeRecordingSource(),
                                conversationsSource = conversations,
                                ioDispatcher = dispatcher,
                                sessionToken = { "signed-in" },
                                fetchRemoteSkills = { emptyList() },
                            )
                        }
                    }
                val vm = ViewModelProvider(viewModelStore, factory)["vm-agent-${created++}", ChatViewModel::class.java]
                vm.start(emptySet())
                advanceUntilIdle()
                vm.send("Hello", emptySet())
                advanceUntilIdle()
            }

            sendIn("11111111-1111-4111-8111-111111111150", agentId = "writer-agent")
            assertEquals(listOf("writer-agent"), added.map { it.agentId })
            assertEquals("Writer", added.single().title)

            // An agent that is not known yet: nothing is saved under a wrong one.
            sendIn("11111111-1111-4111-8111-111111111151", agentId = null)
            assertEquals(1, added.size)
        }

    @Test
    fun `a thread that was never saved is simply empty`() =
        runTest(dispatcher) {
            fun failing(status: Int) =
                object : ConversationsDataSource by InMemoryConversationsDataSource() {
                    override suspend fun fetchMessages(
                        id: String,
                        limit: Int,
                        before: String?,
                    ): List<SavedMessage> {
                        delay(4_000)
                        throw ApiError.forStatus(status, "Conversations")
                    }
                }
            // The server does not know this id.
            val unknown = savedThread("dua-11111111-1111-4111-8111-111111111133", failing(404))
            // The app made this thread a moment ago: no loading either, whatever the check answers.
            val new = savedThread("dua-11111111-1111-4111-8111-111111111134", failing(503), isNewThread = true)
            unknown.start(emptySet())
            new.start(emptySet())
            advanceTimeBy(1_000)
            assertFalse(new.uiState.value.isLoadingHistory)

            advanceUntilIdle()
            assertFalse(unknown.uiState.value.historyLoadFailed)
            assertFalse(unknown.uiState.value.isLoadingHistory)
            assertFalse(new.uiState.value.historyLoadFailed)
        }

    @Test
    @Suppress("ktlint:standard:max-line-length")
    fun `warm-cache Dua AI thread open skips conversation list, runs messages and pins in 100 ms, and decouples feedback`() =
        runTest(dispatcher) {
            val convId = "11111111-1111-4111-8111-111111111140"
            val repoSource =
                InMemoryConversationsDataSource(
                    seed = listOf(ConversationItem(id = convId, title = "Dua AI", agentId = OFFICIAL_AGENT_ID)),
                )
            val repo = ConversationsRepository(dataSource = repoSource)
            repo.load()
            advanceUntilIdle()

            var listCalls = 0
            val userMsg = SavedMessage(SavedMessage.USER, "Hello", "9:00", serverId = "u-1")
            val agentMsg = SavedMessage(SavedMessage.AGENT, "Hi there", "9:00", serverId = "a-1")
            val source =
                object : ConversationsDataSource by InMemoryConversationsDataSource() {
                    override suspend fun fetch(query: String?): List<ConversationItem> {
                        listCalls++
                        delay(100)
                        return listOf(ConversationItem(id = convId, title = "Dua AI", agentId = OFFICIAL_AGENT_ID))
                    }

                    override suspend fun fetchMessages(
                        id: String,
                        limit: Int,
                        before: String?,
                    ): List<SavedMessage> {
                        delay(100)
                        return listOf(userMsg, agentMsg)
                    }

                    override suspend fun fetchPinnedMessages(conversationId: String): List<SavedMessage> {
                        delay(100)
                        return listOf(agentMsg.copy(pinned = true))
                    }

                    override suspend fun fetchMessageFeedback(messageId: String): String {
                        delay(100)
                        return "up"
                    }
                }
            val factory =
                viewModelFactory {
                    initializer {
                        ChatViewModel(
                            args =
                                ChatArgs(
                                    chatId = AGENT_CHAT_ID,
                                    chatTitle = "Dua Gen AI",
                                    isDuaAiConversation = true,
                                ),
                            transcriptStore = ChatTranscriptStore(),
                            strings = strings,
                            conversationsSource = source,
                            ioDispatcher = dispatcher,
                            sessionToken = { "tok" },
                            fetchRemoteSkills = { emptyList() },
                            conversationsRepository = repo,
                        )
                    }
                }
            val vm = ViewModelProvider(viewModelStore, factory)["vm-warm-open-${created++}", ChatViewModel::class.java]
            val startTime = currentTime
            vm.start(emptySet())
            runCurrent()
            assertTrue(vm.uiState.value.isLoadingHistory)

            // Messages + pins complete in parallel at 100 ms; isLoadingHistory clears before feedback finishes.
            advanceTimeBy(100)
            runCurrent()
            assertEquals(100L, currentTime - startTime)
            assertEquals(0, listCalls)
            assertFalse(vm.uiState.value.isLoadingHistory)
            assertEquals(
                listOf("Hello", "Hi there"),
                vm.uiState.value.messages
                    .map { it.text },
            )
            assertEquals(
                listOf("a-1"),
                vm.uiState.value.pinnedMessages
                    .mapNotNull { it.serverId },
            )
            assertTrue(
                vm.uiState.value.feedbackRatings
                    .isEmpty(),
            )

            // Decoupled feedback finishes at 200 ms and populates feedbackRatings.
            advanceTimeBy(100)
            runCurrent()
            assertEquals("up", vm.uiState.value.feedbackRatings["a-1"])
        }

    @Test
    fun `cold-cache Dua AI thread open completes in 200 ms and isolates pin failures`() =
        runTest(dispatcher) {
            val convId = "11111111-1111-4111-8111-111111111141"
            var listCalls = 0
            val source =
                object : ConversationsDataSource by InMemoryConversationsDataSource() {
                    override suspend fun fetch(query: String?): List<ConversationItem> {
                        listCalls++
                        delay(100)
                        return listOf(ConversationItem(id = convId, title = "Dua AI", agentId = OFFICIAL_AGENT_ID))
                    }

                    override suspend fun fetchMessages(
                        id: String,
                        limit: Int,
                        before: String?,
                    ): List<SavedMessage> {
                        delay(100)
                        return listOf(SavedMessage(SavedMessage.AGENT, "Cold reply", "9:00", serverId = "a-cold"))
                    }

                    override suspend fun fetchPinnedMessages(conversationId: String): List<SavedMessage> {
                        delay(100)
                        throw ApiError.forStatus(500, "Pins")
                    }

                    override suspend fun fetchMessageFeedback(messageId: String): String {
                        delay(100)
                        return "down"
                    }
                }
            val factory =
                viewModelFactory {
                    initializer {
                        ChatViewModel(
                            args =
                                ChatArgs(
                                    chatId = AGENT_CHAT_ID,
                                    chatTitle = "Dua Gen AI",
                                    isDuaAiConversation = true,
                                ),
                            transcriptStore = ChatTranscriptStore(),
                            strings = strings,
                            conversationsSource = source,
                            ioDispatcher = dispatcher,
                            sessionToken = { "tok" },
                            fetchRemoteSkills = { emptyList() },
                        )
                    }
                }
            val vm = ViewModelProvider(viewModelStore, factory)["vm-cold-open-${created++}", ChatViewModel::class.java]
            val startTime = currentTime
            vm.start(emptySet())
            advanceTimeBy(100)
            runCurrent()
            assertTrue(vm.uiState.value.isLoadingHistory)

            // Cold cache: 100 ms conversation lookup + 100 ms parallel messages/pins = 200 ms (down from 400 ms).
            advanceTimeBy(100)
            runCurrent()
            assertEquals(200L, currentTime - startTime)
            assertEquals(1, listCalls)
            assertFalse(vm.uiState.value.isLoadingHistory)
            assertFalse(vm.uiState.value.historyLoadFailed)
            assertEquals(
                listOf("Cold reply"),
                vm.uiState.value.messages
                    .map { it.text },
            )
            assertTrue(
                vm.uiState.value.pinnedMessages
                    .isEmpty(),
            )

            advanceTimeBy(100)
            runCurrent()
            assertEquals("down", vm.uiState.value.feedbackRatings["a-cold"])
        }

    @Test
    fun `restorePlanCards restores 4 tasks in 100 ms and caps 6 tasks at 4 concurrent with deterministic order`() =
        runTest(dispatcher) {
            // Part 1: 4 tasks complete in 1 parallel wave (100 ms instead of 400 ms).
            val store4 = ChatTranscriptStore()
            val ids4 = (1..4).map { "task-w4-$it" }
            ids4.forEach { store4.rememberPlanTask("plan-chat-4", it) }
            val tasks4 =
                object : DuaTasksClient {
                    override suspend fun fetchAll(): List<DuaTask> = emptyList()

                    override suspend fun fetchOne(taskId: String): DuaTask {
                        delay(100)
                        return DuaTask(
                            id = taskId,
                            title = "Title $taskId",
                            state = DuaTaskState.Queued,
                            createdAtMs = 1L,
                            prompt = taskId,
                        )
                    }

                    override suspend fun create(
                        prompt: String,
                        requestId: String,
                        conversationId: String?,
                    ): DuaTask = error("unused")

                    override suspend fun start(taskId: String): DuaTask = error("unused")

                    override suspend fun continueTask(taskId: String): DuaTask = error("unused")

                    override suspend fun cancel(taskId: String): DuaTask = error("unused")

                    override suspend fun retry(taskId: String): DuaTask = error("unused")
                }
            val vm4 = viewModel(store = store4, chatId = "plan-chat-4", tasks = tasks4, sessionToken = { "tok" })
            val start4 = currentTime
            vm4.start(emptySet())
            advanceTimeBy(100)
            runCurrent()
            assertEquals(100L, currentTime - start4)
            assertEquals(
                ids4,
                vm4.uiState.value.planCards
                    .mapNotNull { it.taskId },
            )

            // Part 2: 6 tasks run with max concurrency 4, tolerate one failure, and preserve knownPlanIds order.
            val store6 = ChatTranscriptStore()
            val ids6 = (1..6).map { "task-w6-$it" }
            ids6.forEach { store6.rememberPlanTask("plan-chat-6", it) }
            var inFlight = 0
            var maxInFlight = 0
            val tasks6 =
                object : DuaTasksClient {
                    override suspend fun fetchAll(): List<DuaTask> = emptyList()

                    override suspend fun fetchOne(taskId: String): DuaTask {
                        inFlight++
                        if (inFlight > maxInFlight) maxInFlight = inFlight
                        try {
                            // Vary durations so later tasks finish earlier than earlier ones; order must still be deterministic.
                            val latency = if (taskId == "task-w6-1") 100L else 80L
                            delay(latency)
                            if (taskId == "task-w6-3") throw ApiError.forStatus(500, "Task")
                            return DuaTask(
                                id = taskId,
                                title = "Title $taskId",
                                state = DuaTaskState.Queued,
                                createdAtMs = 1L,
                                prompt = taskId,
                            )
                        } finally {
                            inFlight--
                        }
                    }

                    override suspend fun create(
                        prompt: String,
                        requestId: String,
                        conversationId: String?,
                    ): DuaTask = error("unused")

                    override suspend fun start(taskId: String): DuaTask = error("unused")

                    override suspend fun continueTask(taskId: String): DuaTask = error("unused")

                    override suspend fun cancel(taskId: String): DuaTask = error("unused")

                    override suspend fun retry(taskId: String): DuaTask = error("unused")
                }
            val vm6 = viewModel(store = store6, chatId = "plan-chat-6", tasks = tasks6, sessionToken = { "tok" })
            vm6.start(emptySet())
            advanceUntilIdle()

            assertEquals(4, maxInFlight)
            assertEquals(
                listOf("task-w6-1", "task-w6-2", "task-w6-4", "task-w6-5", "task-w6-6"),
                vm6.uiState.value.planCards
                    .mapNotNull { it.taskId },
            )
        }

    @Test
    @Suppress("ktlint:standard:max-line-length")
    fun `launchReply clears isStreaming at 0 ms before 100 ms backfill returns and cancels stale backfill on new reply or clear`() =
        runTest(dispatcher) {
            val convId = "11111111-1111-4111-8111-111111111142"
            val requestedLimits = mutableListOf<Int>()
            var cancelledBackfills = 0
            var replyCounter = 0
            val conversations =
                object : ConversationsDataSource by InMemoryConversationsDataSource() {
                    override suspend fun fetchMessages(
                        id: String,
                        limit: Int,
                        before: String?,
                    ): List<SavedMessage> {
                        requestedLimits += limit
                        try {
                            delay(100)
                        } catch (e: CancellationException) {
                            cancelledBackfills++
                            throw e
                        }
                        return listOf(
                            SavedMessage(SavedMessage.USER, "Ping $replyCounter", "9:00", serverId = "u-$replyCounter"),
                            SavedMessage(SavedMessage.AGENT, "Pong $replyCounter", "9:00", serverId = "a-$replyCounter"),
                        )
                    }
                }
            val source =
                ModeRecordingSource(
                    streamOverride = { onChunk, _ ->
                        replyCounter++
                        onChunk(null, null, "Pong $replyCounter")
                    },
                )
            val factory =
                viewModelFactory {
                    initializer {
                        ChatViewModel(
                            args = ChatArgs(chatId = convId, chatTitle = "Planner", conversationId = convId),
                            transcriptStore = ChatTranscriptStore(),
                            strings = strings,
                            chatDataSource = source,
                            conversationsSource = conversations,
                            ioDispatcher = dispatcher,
                            sessionToken = { "tok" },
                            fetchRemoteSkills = { emptyList() },
                        )
                    }
                }
            val vm = ViewModelProvider(viewModelStore, factory)["vm-backfill-${created++}", ChatViewModel::class.java]

            // 1) Stream completes immediately -> isStreaming clears at 0 ms while 100 ms backfill is still pending.
            val sendStart = currentTime
            assertTrue(vm.send("Ping 1", emptySet()))
            runCurrent()
            assertEquals(0L, currentTime - sendStart)
            assertFalse(vm.uiState.value.isStreaming)
            assertNull(
                vm.uiState.value.messages
                    .last()
                    .serverId,
            )

            // After 100 ms, background fetch completes with limit=20 and backfills server IDs.
            advanceTimeBy(100)
            runCurrent()
            assertEquals(listOf(20), requestedLimits)
            assertEquals(
                "a-1",
                vm.uiState.value.messages
                    .last()
                    .serverId,
            )

            // 2) Starting a new launchReply while backfill is in flight cancels the stale backfill.
            assertTrue(vm.send("Ping 2", emptySet()))
            runCurrent()
            assertFalse(vm.uiState.value.isStreaming)
            advanceTimeBy(50)
            assertTrue(vm.send("Ping 3", emptySet()))
            runCurrent()
            assertEquals(1, cancelledBackfills)

            // 3) Calling clearChatHistory while backfill is in flight also cancels it.
            advanceTimeBy(50)
            vm.clearChatHistory("clear failed")
            advanceUntilIdle()
            assertEquals(2, cancelledBackfills)
            assertTrue(
                vm.uiState.value.messages
                    .isEmpty(),
            )
        }

    @Test
    fun `refreshFromRealtime runs messages and pins in 100 ms and cancels superseded refresh jobs on burst`() =
        runTest(dispatcher) {
            val convId = "11111111-1111-4111-8111-111111111143"
            var fetchCalls = 0
            var cancelledRefreshes = 0
            val source =
                object : ConversationsDataSource by InMemoryConversationsDataSource() {
                    override suspend fun fetchMessages(
                        id: String,
                        limit: Int,
                        before: String?,
                    ): List<SavedMessage> {
                        val call = ++fetchCalls
                        try {
                            delay(100)
                        } catch (e: CancellationException) {
                            cancelledRefreshes++
                            throw e
                        }
                        return listOf(SavedMessage(SavedMessage.AGENT, "Msg $call", "9:00", serverId = "m-$call"))
                    }

                    override suspend fun fetchPinnedMessages(conversationId: String): List<SavedMessage> {
                        delay(100)
                        return listOf(
                            SavedMessage(
                                SavedMessage.AGENT,
                                "Msg $fetchCalls",
                                "9:00",
                                serverId = "m-$fetchCalls",
                                pinned = true,
                            ),
                        )
                    }
                }
            val factory =
                viewModelFactory {
                    initializer {
                        ChatViewModel(
                            args = ChatArgs(chatId = convId, chatTitle = "Planner", conversationId = convId),
                            transcriptStore = ChatTranscriptStore(),
                            strings = strings,
                            conversationsSource = source,
                            ioDispatcher = dispatcher,
                            sessionToken = { "tok" },
                            fetchRemoteSkills = { emptyList() },
                        )
                    }
                }
            val vm = ViewModelProvider(viewModelStore, factory)["vm-rt-bench-${created++}", ChatViewModel::class.java]

            // Single realtime refresh: messages (100 ms) and pins (100 ms) run concurrently -> 100 ms total.
            val t0 = currentTime
            vm.refreshFromRealtime(convId)
            advanceTimeBy(100)
            runCurrent()
            assertEquals(100L, currentTime - t0)
            assertEquals(
                listOf("Msg 1"),
                vm.uiState.value.messages
                    .map { it.text },
            )
            assertEquals(
                listOf("m-1"),
                vm.uiState.value.pinnedMessages
                    .mapNotNull { it.serverId },
            )

            // Rapid burst of 3 events: first two refreshes are cancelled, only the latest completes.
            vm.refreshFromRealtime(convId)
            runCurrent()
            advanceTimeBy(30)
            vm.refreshFromRealtime(convId)
            runCurrent()
            advanceTimeBy(30)
            vm.refreshFromRealtime(convId)
            advanceUntilIdle()

            assertEquals(2, cancelledRefreshes)
            assertEquals(
                "m-4",
                vm.uiState.value.messages
                    .last()
                    .serverId,
            )
            assertEquals(
                listOf("m-4"),
                vm.uiState.value.pinnedMessages
                    .mapNotNull { it.serverId },
            )
        }

    @Test
    fun `streaming 500 chunks coalesces store updates and uiState emissions by at least 80 percent`() =
        runTest(dispatcher) {
            val totalChunks = 500
            val chunks = List(totalChunks) { idx -> "tok$idx " }
            val expectedText = chunks.joinToString("")
            val store = ChatTranscriptStore()
            val source =
                object : ChatDataSource {
                    override suspend fun sendMessage(
                        chatId: String,
                        text: String,
                        skills: Set<String>,
                        history: List<SavedMessage>,
                    ): String = expectedText

                    override suspend fun streamMessage(
                        chatId: String,
                        text: String,
                        skills: Set<String>,
                        history: List<SavedMessage>,
                        conversationId: String?,
                        onChunk: (agentId: String?, agentName: String?, delta: String) -> Unit,
                        onAgentDone: (agentId: String?, agentName: String?) -> Unit,
                        onProgress: (ChatProgressEvent) -> Unit,
                        onApproval: (PendingAgentApproval) -> Unit,
                        agentMode: String?,
                        files: List<ChatFilePayload>,
                        onSuggestion: (AgentSuggestion) -> Unit,
                        viaApi: Boolean,
                        contextActions: List<String>,
                        onMemoryFact: (String) -> Unit,
                        onThinking: (agentId: String?, agentName: String?, delta: String) -> Unit,
                        thinkingLevel: String?,
                        replyLanguage: String?,
                    ): String {
                        for (chunk in chunks) {
                            onChunk(null, null, chunk)
                            delay(2)
                        }
                        onAgentDone(null, null)
                        return expectedText
                    }
                }
            val vm = viewModel(store = store, source = source, chatId = AGENT_CHAT_ID)
            var uiStateEmissions = 0
            var storeEmissions = 0
            val uiCollector = launch { vm.uiState.collect { uiStateEmissions++ } }
            val storeCollector = launch { store.threads.collect { storeEmissions++ } }
            runCurrent()
            val uiBefore = uiStateEmissions
            val storeBefore = storeEmissions

            assertTrue(vm.send("write a long reply", emptySet()))
            advanceUntilIdle()

            val streamUiEmissions = uiStateEmissions - uiBefore
            val streamStoreEmissions = storeEmissions - storeBefore
            uiCollector.cancel()
            storeCollector.cancel()

            val reductionPct = ((totalChunks - streamUiEmissions).toDouble() / totalChunks) * 100.0
            println(
                "BENCHMARK_STREAM_500: chunks=$totalChunks uiStateEmissions=$streamUiEmissions " +
                    "storeUpdates=$streamStoreEmissions reduction=${"%.1f".format(reductionPct)}%",
            )
            assertEquals(
                expectedText,
                vm.uiState.value.messages
                    .last()
                    .text,
            )
            assertEquals(
                expectedText,
                store.threads.value[AGENT_CHAT_ID]!!
                    .last()
                    .text,
            )
            assertFalse(vm.uiState.value.isStreaming)
            assertTrue(
                "expected >= 80% reduction in uiState emissions (<= 100), got $streamUiEmissions",
                streamUiEmissions <= 100,
            )
            assertTrue(
                "expected >= 80% reduction in store updates (<= 100), got $streamStoreEmissions",
                streamStoreEmissions <= 100,
            )
        }

    @Test
    fun `stopping mid-reply flushes buffered text and thinking deltas before clearing isStreaming`() =
        runTest(dispatcher) {
            val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
            val source =
                object : ChatDataSource {
                    override suspend fun sendMessage(
                        chatId: String,
                        text: String,
                        skills: Set<String>,
                        history: List<SavedMessage>,
                    ): String = ""

                    override suspend fun streamMessage(
                        chatId: String,
                        text: String,
                        skills: Set<String>,
                        history: List<SavedMessage>,
                        conversationId: String?,
                        onChunk: (agentId: String?, agentName: String?, delta: String) -> Unit,
                        onAgentDone: (agentId: String?, agentName: String?) -> Unit,
                        onProgress: (ChatProgressEvent) -> Unit,
                        onApproval: (PendingAgentApproval) -> Unit,
                        agentMode: String?,
                        files: List<ChatFilePayload>,
                        onSuggestion: (AgentSuggestion) -> Unit,
                        viaApi: Boolean,
                        contextActions: List<String>,
                        onMemoryFact: (String) -> Unit,
                        onThinking: (agentId: String?, agentName: String?, delta: String) -> Unit,
                        thinkingLevel: String?,
                        replyLanguage: String?,
                    ): String {
                        onChunk(null, null, "Start ")
                        onChunk(null, null, "buffered-part")
                        onThinking(null, null, "buffered-thought")
                        gate.await()
                        return "Start buffered-part"
                    }
                }
            val vm = viewModel(source = source, chatId = AGENT_CHAT_ID)
            val states = mutableListOf<ChatUiState>()
            val collector = launch { vm.uiState.collect { states += it } }

            vm.send("stop me", emptySet())
            runCurrent()
            // Before the 40ms flush fires, buffered deltas are still pending.
            vm.onStop()
            advanceUntilIdle()
            collector.cancel()

            val finalState = vm.uiState.value
            assertFalse(finalState.isStreaming)
            assertEquals("Start buffered-part", finalState.messages.last().text)
            assertEquals("buffered-thought", finalState.messages.last().thinking)
            val firstNotStreaming = states.drop(1).first { !it.isStreaming }
            assertEquals("Start buffered-part", firstNotStreaming.messages.last().text)
            assertEquals("buffered-thought", firstNotStreaming.messages.last().thinking)
        }

    @Test
    fun `failing mid-reply flushes buffered text and thinking deltas before clearing isStreaming`() =
        runTest(dispatcher) {
            val source =
                object : ChatDataSource {
                    override suspend fun sendMessage(
                        chatId: String,
                        text: String,
                        skills: Set<String>,
                        history: List<SavedMessage>,
                    ): String = ""

                    override suspend fun streamMessage(
                        chatId: String,
                        text: String,
                        skills: Set<String>,
                        history: List<SavedMessage>,
                        conversationId: String?,
                        onChunk: (agentId: String?, agentName: String?, delta: String) -> Unit,
                        onAgentDone: (agentId: String?, agentName: String?) -> Unit,
                        onProgress: (ChatProgressEvent) -> Unit,
                        onApproval: (PendingAgentApproval) -> Unit,
                        agentMode: String?,
                        files: List<ChatFilePayload>,
                        onSuggestion: (AgentSuggestion) -> Unit,
                        viaApi: Boolean,
                        contextActions: List<String>,
                        onMemoryFact: (String) -> Unit,
                        onThinking: (agentId: String?, agentName: String?, delta: String) -> Unit,
                        thinkingLevel: String?,
                        replyLanguage: String?,
                    ): String {
                        onChunk(null, null, "Partial ")
                        onChunk(null, null, "before-drop")
                        onThinking(null, null, "thought-before-drop")
                        throw ChatReplyException(ChatReplyException.Reason.INTERRUPTED)
                    }
                }
            val vm = viewModel(source = source, chatId = AGENT_CHAT_ID)

            vm.send("fail mid stream", emptySet())
            advanceUntilIdle()

            val state = vm.uiState.value
            assertFalse(state.isStreaming)
            assertEquals(strings.interrupted, state.errorMessage)
            assertEquals("Partial before-drop", state.messages.last().text)
            assertEquals("thought-before-drop", state.messages.last().thinking)
        }

    @Test
    fun `agent switch mid-stream flushes previous agent buffer before starting next agent`() =
        runTest(dispatcher) {
            val source =
                ModeRecordingSource(
                    streamOverride = { onChunk, _ ->
                        onChunk("writer", "Writer", "Draft ")
                        onChunk("writer", "Writer", "one")
                        onChunk("reviewer", "Reviewer", "Review ")
                        onChunk("reviewer", "Reviewer", "two")
                    },
                )
            val vm = viewModel(source = source, chatId = AGENT_CHAT_ID)

            vm.send("team reply", emptySet())
            advanceUntilIdle()

            val agentMessages =
                vm.uiState.value.messages
                    .filter { it.who == SavedMessage.AGENT }
            assertEquals(listOf("writer", "reviewer"), agentMessages.map { it.agentId })
            assertEquals(listOf("Draft one", "Review two"), agentMessages.map { it.text })
        }

    @Test
    @Suppress("ktlint:standard:max-line-length")
    fun `realtime event during post-stream backfill is deferred until Regenerate replaced rows are hidden, then replayed`() =
        runTest(dispatcher) {
            val convId = "11111111-1111-4111-8111-111111111144"

            fun row(
                who: String,
                text: String,
                id: String,
            ) = SavedMessage(who, text, "9:00", serverId = id)
            var rows = listOf(row(SavedMessage.USER, "plan my day", "u1"), row(SavedMessage.AGENT, "Old", "a1"))
            val requestedLimits = mutableListOf<Int>()
            val conversations =
                object : ConversationsDataSource by InMemoryConversationsDataSource() {
                    override suspend fun fetchMessages(
                        id: String,
                        limit: Int,
                        before: String?,
                    ): List<SavedMessage> {
                        requestedLimits += limit
                        // The post-stream Regenerate backfill (limit 200) is slow; other fetches return at once.
                        if (limit == 200) delay(100)
                        return rows
                    }
                }
            var regenerating = false
            val source =
                ModeRecordingSource(
                    streamOverride = { onChunk, _ ->
                        if (regenerating) {
                            // The server keeps the old reply and saves the prompt again.
                            rows =
                                rows + row(SavedMessage.USER, "plan my day", "u2") +
                                row(SavedMessage.AGENT, "New", "a2")
                            onChunk(null, null, "New")
                        } else {
                            onChunk(null, null, "Old")
                        }
                    },
                )
            val factory =
                viewModelFactory {
                    initializer {
                        ChatViewModel(
                            args = ChatArgs(chatId = convId, chatTitle = "Planner", conversationId = convId),
                            transcriptStore = ChatTranscriptStore(),
                            strings = strings,
                            chatDataSource = source,
                            conversationsSource = conversations,
                            ioDispatcher = dispatcher,
                            sessionToken = { "tok" },
                            fetchRemoteSkills = { emptyList() },
                        )
                    }
                }
            val vm =
                ViewModelProvider(viewModelStore, factory)[
                    "vm-realtime-gap-${created++}",
                    ChatViewModel::class.java,
                ]
            vm.start(emptySet())
            advanceUntilIdle()
            assertEquals(
                listOf("u1", "a1"),
                vm.uiState.value.messages
                    .map { it.serverId },
            )

            regenerating = true
            vm.regenerateReply(
                vm.uiState.value.messages
                    .last(),
                emptySet(),
            )
            runCurrent()
            // The reply ended and isStreaming cleared, but the 100 ms backfill has not hidden u2 / a1 yet.
            assertFalse(vm.uiState.value.isStreaming)

            // A realtime event lands inside that gap: it must not merge the duplicate prompt or old reply.
            rows = rows + row(SavedMessage.USER, "From the website", "u3")
            vm.refreshFromRealtime(convId)
            advanceTimeBy(50)
            runCurrent()
            assertFalse(
                "duplicate prompt leaked in",
                vm.uiState.value.messages
                    .any { it.serverId == "u2" },
            )
            assertFalse(
                "replaced reply leaked in",
                vm.uiState.value.messages
                    .any { it.serverId == "a1" },
            )

            // Backfill finishes at 100 ms and hides the replaced rows; the deferred refresh then runs and adds u3.
            advanceUntilIdle()
            assertEquals(
                listOf("u1", "a2", "u3"),
                vm.uiState.value.messages
                    .map { it.serverId },
            )
            assertTrue(requestedLimits.contains(200))
        }

    @Test
    fun `realtime refresh already in flight when a reply starts cannot merge during the backfill gap`() =
        runTest(dispatcher) {
            val convId = "11111111-1111-4111-8111-111111111145"

            fun row(
                who: String,
                text: String,
                id: String,
            ) = SavedMessage(who, text, "9:00", serverId = id)
            var rows = listOf(row(SavedMessage.USER, "plan my day", "u1"), row(SavedMessage.AGENT, "Old", "a1"))
            var cancelledFetches = 0
            val conversations =
                object : ConversationsDataSource by InMemoryConversationsDataSource() {
                    override suspend fun fetchMessages(
                        id: String,
                        limit: Int,
                        before: String?,
                    ): List<SavedMessage> {
                        try {
                            delay(100)
                        } catch (e: CancellationException) {
                            cancelledFetches++
                            throw e
                        }
                        return rows
                    }
                }
            var regenerating = false
            val source =
                ModeRecordingSource(
                    streamOverride = { onChunk, _ ->
                        if (regenerating) {
                            rows =
                                rows + row(SavedMessage.USER, "plan my day", "u2") +
                                row(SavedMessage.AGENT, "New", "a2")
                            onChunk(null, null, "New")
                        } else {
                            onChunk(null, null, "Old")
                        }
                    },
                )
            val factory =
                viewModelFactory {
                    initializer {
                        ChatViewModel(
                            args = ChatArgs(chatId = convId, chatTitle = "Planner", conversationId = convId),
                            transcriptStore = ChatTranscriptStore(),
                            strings = strings,
                            chatDataSource = source,
                            conversationsSource = conversations,
                            ioDispatcher = dispatcher,
                            sessionToken = { "tok" },
                            fetchRemoteSkills = { emptyList() },
                        )
                    }
                }
            val vm =
                ViewModelProvider(viewModelStore, factory)[
                    "vm-realtime-inflight-${created++}",
                    ChatViewModel::class.java,
                ]
            vm.start(emptySet())
            advanceUntilIdle()

            // A realtime refresh starts (its fetch takes 100 ms) and Regenerate starts right after it.
            vm.refreshFromRealtime(convId)
            runCurrent()
            regenerating = true
            vm.regenerateReply(
                vm.uiState.value.messages
                    .last(),
                emptySet(),
            )
            advanceUntilIdle()

            assertTrue("the stale realtime fetch should be cancelled by the new reply", cancelledFetches >= 1)
            assertFalse(
                vm.uiState.value.messages
                    .any { it.serverId == "u2" },
            )
            assertFalse(
                vm.uiState.value.messages
                    .any { it.serverId == "a1" },
            )
            assertEquals(
                listOf("u1", "a2"),
                vm.uiState.value.messages
                    .map { it.serverId },
            )
        }

    @Test
    fun `clearChatHistory during a streaming reply stops it so cleared messages do not come back`() =
        runTest(dispatcher) {
            val convId = "11111111-1111-4111-8111-111111111146"
            val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
            var cancelledStreams = 0
            val conversations =
                object : ConversationsDataSource by InMemoryConversationsDataSource() {
                    override suspend fun fetchMessages(
                        id: String,
                        limit: Int,
                        before: String?,
                    ): List<SavedMessage> = listOf(SavedMessage(SavedMessage.USER, "Ping", "9:00", serverId = "u-1"))
                }
            val source =
                object : ChatDataSource {
                    override suspend fun sendMessage(
                        chatId: String,
                        text: String,
                        skills: Set<String>,
                        history: List<SavedMessage>,
                    ): String = "Pong"

                    override suspend fun streamMessage(
                        chatId: String,
                        text: String,
                        skills: Set<String>,
                        history: List<SavedMessage>,
                        conversationId: String?,
                        onChunk: (agentId: String?, agentName: String?, delta: String) -> Unit,
                        onAgentDone: (agentId: String?, agentName: String?) -> Unit,
                        onProgress: (ChatProgressEvent) -> Unit,
                        onApproval: (PendingAgentApproval) -> Unit,
                        agentMode: String?,
                        files: List<ChatFilePayload>,
                        onSuggestion: (AgentSuggestion) -> Unit,
                        viaApi: Boolean,
                        contextActions: List<String>,
                        onMemoryFact: (String) -> Unit,
                        onThinking: (agentId: String?, agentName: String?, delta: String) -> Unit,
                        thinkingLevel: String?,
                        replyLanguage: String?,
                    ): String {
                        onChunk(null, null, "Pong")
                        try {
                            gate.await()
                        } catch (e: CancellationException) {
                            cancelledStreams++
                            throw e
                        }
                        return "Pong"
                    }
                }
            val factory =
                viewModelFactory {
                    initializer {
                        ChatViewModel(
                            args = ChatArgs(chatId = convId, chatTitle = "Planner", conversationId = convId),
                            transcriptStore = ChatTranscriptStore(),
                            strings = strings,
                            chatDataSource = source,
                            conversationsSource = conversations,
                            ioDispatcher = dispatcher,
                            sessionToken = { "tok" },
                            fetchRemoteSkills = { emptyList() },
                        )
                    }
                }
            val vm =
                ViewModelProvider(viewModelStore, factory)[
                    "vm-clear-streaming-${created++}",
                    ChatViewModel::class.java,
                ]
            assertTrue(vm.send("Ping", emptySet()))
            runCurrent()
            assertTrue(vm.uiState.value.isStreaming)

            vm.clearChatHistory("clear failed")
            advanceUntilIdle()
            assertEquals(1, cancelledStreams)
            assertFalse(vm.uiState.value.isStreaming)
            assertTrue(
                vm.uiState.value.messages
                    .isEmpty(),
            )
        }

    @Test
    fun `history load fails cleanly when messages fetch fails while pins are still loading`() =
        runTest(dispatcher) {
            val convId = "11111111-1111-4111-8111-111111111147"
            var pinsCancelled = 0
            val conversations =
                object : ConversationsDataSource by InMemoryConversationsDataSource() {
                    override suspend fun fetchMessages(
                        id: String,
                        limit: Int,
                        before: String?,
                    ): List<SavedMessage> {
                        delay(50)
                        throw ApiError.forStatus(500, "Messages")
                    }

                    override suspend fun fetchPinnedMessages(conversationId: String): List<SavedMessage> {
                        try {
                            delay(200)
                        } catch (e: CancellationException) {
                            pinsCancelled++
                            throw e
                        }
                        return listOf(
                            SavedMessage(SavedMessage.AGENT, "Pinned", "9:00", serverId = "a-pin", pinned = true),
                        )
                    }
                }
            val factory =
                viewModelFactory {
                    initializer {
                        ChatViewModel(
                            args = ChatArgs(chatId = convId, chatTitle = "Planner", conversationId = convId),
                            transcriptStore = ChatTranscriptStore(),
                            strings = strings,
                            conversationsSource = conversations,
                            ioDispatcher = dispatcher,
                            sessionToken = { "tok" },
                            fetchRemoteSkills = { emptyList() },
                        )
                    }
                }
            val vm =
                ViewModelProvider(viewModelStore, factory)[
                    "vm-messages-fail-${created++}",
                    ChatViewModel::class.java,
                ]
            vm.start(emptySet())
            runCurrent()
            assertTrue(vm.uiState.value.isLoadingHistory)

            advanceTimeBy(50)
            runCurrent()
            assertFalse(vm.uiState.value.isLoadingHistory)
            assertTrue(vm.uiState.value.historyLoadFailed)
            assertTrue(
                vm.uiState.value.pinnedMessages
                    .isEmpty(),
            )

            // The slower pins request is cancelled with the failed messages request and never leaks pins later.
            advanceUntilIdle()
            assertEquals(1, pinsCancelled)
            assertFalse(vm.uiState.value.isLoadingHistory)
            assertTrue(vm.uiState.value.historyLoadFailed)
            assertTrue(
                vm.uiState.value.pinnedMessages
                    .isEmpty(),
            )
        }

    @Test
    fun `the daily token limit shows the server message and offers no Retry`() =
        runTest(dispatcher) {
            val message = "Limit poora ho gaya hai.\n\nPlease try again tomorrow."
            val vm =
                viewModel(
                    source = FakeSource { throw ApiError.forStatus(429, "Chat request", message, "token_limit") },
                )

            vm.send("hi", emptySet())
            advanceUntilIdle()

            assertEquals("Limit poora ho gaya hai. Please try again tomorrow.", vm.uiState.value.errorMessage)
            assertNull("a resend cannot work before tomorrow", vm.uiState.value.failedPrompt)
        }

    @Test
    fun `the label lands on the finished reply, also when Dua AI chose another agent`() =
        runTest(dispatcher) {
            for (chosen in listOf(null, "writer" to "Writer")) {
                val source = ModeRecordingSource(chosenAgents = listOf(chosen), answeredBy = AnsweredBy.Agent)
                val vm = viewModel(source = source, chatId = AGENT_CHAT_ID)
                vm.send("hi", emptySet())
                advanceUntilIdle()
                val reply =
                    vm.uiState.value.messages
                        .last()
                assertEquals("ok", reply.text)
                assertEquals(chosen?.first, reply.agentId)
                assertEquals(AnsweredBy.Agent, reply.answeredBy)
            }
        }

    @Test
    fun `a server that does not say who answered leaves the reply without a label`() =
        runTest(dispatcher) {
            val vm = viewModel(source = ModeRecordingSource(), chatId = AGENT_CHAT_ID)
            vm.send("hi", emptySet())
            advanceUntilIdle()
            assertNull(
                vm.uiState.value.messages
                    .last()
                    .answeredBy,
            )
        }

    @Test
    fun `reloadHistory for an official dua thread records savedConversationId so send skips conversation creation`() =
        runTest(dispatcher) {
            val uuid = "66666666-6666-4666-8666-666666666666"
            val chatId = "dua-$uuid"
            var addCalls = 0
            var savedCallbacks = 0
            val existingConversations =
                object : ConversationsDataSource by InMemoryConversationsDataSource() {
                    override suspend fun fetchMessages(
                        id: String,
                        limit: Int,
                        before: String?,
                    ): List<SavedMessage> =
                        listOf(
                            SavedMessage(SavedMessage.USER, "Earlier", "9:00", serverId = "u-1"),
                            SavedMessage(SavedMessage.AGENT, "Earlier reply", "9:01", serverId = "a-1"),
                        )

                    override suspend fun add(item: ConversationItem): ConversationItem {
                        addCalls++
                        return item
                    }
                }
            val source = ModeRecordingSource()
            val factory =
                viewModelFactory {
                    initializer {
                        ChatViewModel(
                            args = ChatArgs(chatId = chatId, chatTitle = "Everything", isDuaAiConversation = true),
                            transcriptStore = ChatTranscriptStore(),
                            strings = strings,
                            chatDataSource = source,
                            conversationsSource = existingConversations,
                            ioDispatcher = dispatcher,
                            sessionToken = { "signed-in" },
                            fetchRemoteSkills = { emptyList() },
                        )
                    }
                }
            val vm =
                ViewModelProvider(viewModelStore, factory)[
                    "vm-official-hydrated-${created++}",
                    ChatViewModel::class.java,
                ]
            vm.onConversationSaved = { savedCallbacks++ }
            vm.start(emptySet(), hasDynamicSkills = true)
            advanceUntilIdle()

            assertEquals(uuid, vm.activeServerConversationId())

            vm.send("Follow up", emptySet())
            advanceUntilIdle()

            assertEquals(0, addCalls)
            assertEquals(0, savedCallbacks)
            assertEquals(listOf<String?>(uuid), source.conversationIds)

            // Contrast: an unsaved dua-<uuid> thread whose history returns 404 still creates the row on first send.
            val unsavedUuid = "77777777-7777-4777-8777-777777777777"
            var unsavedAddCalls = 0
            var unsavedCallbacks = 0
            val unsavedConversations =
                object : ConversationsDataSource by InMemoryConversationsDataSource() {
                    override suspend fun fetchMessages(
                        id: String,
                        limit: Int,
                        before: String?,
                    ): List<SavedMessage> = throw ApiError.forStatus(404, "Messages")

                    override suspend fun add(item: ConversationItem): ConversationItem {
                        unsavedAddCalls++
                        return item
                    }
                }
            val unsavedFactory =
                viewModelFactory {
                    initializer {
                        ChatViewModel(
                            args = ChatArgs(chatId = "dua-$unsavedUuid", chatTitle = "New", isDuaAiConversation = true),
                            transcriptStore = ChatTranscriptStore(),
                            strings = strings,
                            chatDataSource = ModeRecordingSource(),
                            conversationsSource = unsavedConversations,
                            ioDispatcher = dispatcher,
                            sessionToken = { "signed-in" },
                            fetchRemoteSkills = { emptyList() },
                        )
                    }
                }
            val unsavedVm =
                ViewModelProvider(viewModelStore, unsavedFactory)[
                    "vm-official-unsaved-${created++}",
                    ChatViewModel::class.java,
                ]
            unsavedVm.onConversationSaved = { unsavedCallbacks++ }
            unsavedVm.start(emptySet(), hasDynamicSkills = true)
            advanceUntilIdle()

            unsavedVm.send("First message", emptySet())
            advanceUntilIdle()

            assertEquals(1, unsavedAddCalls)
            assertEquals(1, unsavedCallbacks)
        }

    @Test
    fun `start skips fetchRemoteSkills when dynamicSkills is supplied by the caller`() =
        runTest(dispatcher) {
            var fetchCalls = 0
            val skill = SkillItem(id = "web", title = "Web search", summary = "Search", enabled = true)

            fun createVm(): ChatViewModel {
                val factory =
                    viewModelFactory {
                        initializer {
                            ChatViewModel(
                                args = ChatArgs(chatId = AGENT_CHAT_ID, chatTitle = "Dua", isDuaAiConversation = true),
                                transcriptStore = ChatTranscriptStore(),
                                strings = strings,
                                chatDataSource = ModeRecordingSource(),
                                ioDispatcher = dispatcher,
                                sessionToken = { "signed-in" },
                                fetchRemoteSkills = {
                                    fetchCalls++
                                    listOf(skill)
                                },
                            )
                        }
                    }
                return ViewModelProvider(viewModelStore, factory)["vm-skills-${created++}", ChatViewModel::class.java]
            }

            val withDynamic = createVm()
            withDynamic.start(emptySet(), hasDynamicSkills = true)
            advanceUntilIdle()
            assertEquals(0, fetchCalls)
            assertNull(withDynamic.uiState.value.remoteSkills)

            val withoutDynamic = createVm()
            withoutDynamic.start(emptySet(), hasDynamicSkills = false)
            advanceUntilIdle()
            assertEquals(1, fetchCalls)
            assertEquals(listOf(skill), withoutDynamic.uiState.value.remoteSkills)
        }

    @Test
    fun `loadHistory and refreshFromRealtime batch-sync pins on a 500-message thread without no-op reallocation`() =
        runTest(dispatcher) {
            val convId = "11111111-1111-4111-8111-111111111500"
            var serverMessages =
                List(500) { i ->
                    SavedMessage(
                        who = if (i % 2 == 0) SavedMessage.USER else SavedMessage.AGENT,
                        text = "Message $i",
                        time = "10:00",
                        serverId = "msg-$i",
                        pinned = false,
                    )
                }
            var serverPins = serverMessages.filterIndexed { i, _ -> i % 5 == 0 }.map { it.copy(pinned = true) }
            val convSource =
                object : ConversationsDataSource by InMemoryConversationsDataSource() {
                    override suspend fun fetchMessages(
                        id: String,
                        limit: Int,
                        before: String?,
                    ): List<SavedMessage> = serverMessages

                    override suspend fun fetchPinnedMessages(conversationId: String): List<SavedMessage> = serverPins
                }
            val store = ChatTranscriptStore()
            val factory =
                viewModelFactory {
                    initializer {
                        ChatViewModel(
                            args = ChatArgs(chatId = convId, chatTitle = "Planner", conversationId = convId),
                            transcriptStore = store,
                            strings = strings,
                            conversationsSource = convSource,
                            ioDispatcher = dispatcher,
                            sessionToken = { "tok" },
                            fetchRemoteSkills = { emptyList() },
                        )
                    }
                }
            val vm = ViewModelProvider(viewModelStore, factory)["vm-500-${created++}", ChatViewModel::class.java]
            vm.start(emptySet())
            advanceUntilIdle()

            assertEquals(500, vm.uiState.value.messages.size)
            assertEquals(
                100,
                vm.uiState.value.messages
                    .count { it.pinned },
            )
            assertEquals(100, vm.uiState.value.pinnedMessages.size)

            // No-op realtime refresh preserves the exact list reference in ChatTranscriptStore.
            val refAfterLoad = store.threads.value[convId]!!
            vm.refreshFromRealtime(convId)
            advanceUntilIdle()
            org.junit.Assert.assertSame(refAfterLoad, store.threads.value[convId])

            // Realtime update with pin/unpin flips and a new message reconciles accurately.
            val added = SavedMessage(SavedMessage.AGENT, "Message 500", "10:01", serverId = "msg-500")
            serverMessages = serverMessages + added
            serverPins = listOf(serverMessages[1].copy(pinned = true), added.copy(pinned = true))
            vm.refreshFromRealtime(convId)
            advanceUntilIdle()

            assertEquals(501, vm.uiState.value.messages.size)
            assertEquals(
                setOf("msg-1", "msg-500"),
                vm.uiState.value.messages
                    .filter { it.pinned }
                    .map { it.serverId }
                    .toSet(),
            )
            assertEquals(
                setOf("msg-1", "msg-500"),
                vm.uiState.value.pinnedMessages
                    .map { it.serverId }
                    .toSet(),
            )
        }

    @Test
    fun `streaming 500 chunks in 500-message thread emits zero store updates mid-stream and keeps list stable`() =
        runTest(dispatcher) {
            val historyCount = 500
            val totalChunks = 500
            val chunks = List(totalChunks) { idx -> "chunk$idx " }
            val expectedText = chunks.joinToString("")
            val seedHistory =
                List(historyCount) { idx ->
                    SavedMessage(
                        who = if (idx % 2 == 0) SavedMessage.USER else SavedMessage.AGENT,
                        text = "Historical message $idx",
                        time = "09:00",
                    )
                }
            val store = ChatTranscriptStore()
            store.ensure(AGENT_CHAT_ID, seedHistory)

            var storeEmissionsBeforeAgentDone = -1
            var storeEmissions = 0
            val source =
                object : ChatDataSource {
                    override suspend fun sendMessage(
                        chatId: String,
                        text: String,
                        skills: Set<String>,
                        history: List<SavedMessage>,
                    ): String = expectedText

                    override suspend fun streamMessage(
                        chatId: String,
                        text: String,
                        skills: Set<String>,
                        history: List<SavedMessage>,
                        conversationId: String?,
                        onChunk: (agentId: String?, agentName: String?, delta: String) -> Unit,
                        onAgentDone: (agentId: String?, agentName: String?) -> Unit,
                        onProgress: (ChatProgressEvent) -> Unit,
                        onApproval: (PendingAgentApproval) -> Unit,
                        agentMode: String?,
                        files: List<ChatFilePayload>,
                        onSuggestion: (AgentSuggestion) -> Unit,
                        viaApi: Boolean,
                        contextActions: List<String>,
                        onMemoryFact: (String) -> Unit,
                        onThinking: (agentId: String?, agentName: String?, delta: String) -> Unit,
                        thinkingLevel: String?,
                        replyLanguage: String?,
                    ): String {
                        for (chunk in chunks) {
                            onChunk(null, null, chunk)
                            delay(2)
                        }
                        storeEmissionsBeforeAgentDone = storeEmissions
                        onAgentDone(null, null)
                        return expectedText
                    }
                }

            val vm = viewModel(store = store, source = source, chatId = AGENT_CHAT_ID)
            val observedStates = mutableListOf<ChatUiState>()
            val uiCollector = launch { vm.uiState.collect { observedStates += it } }
            val storeCollector = launch { store.threads.collect { storeEmissions++ } }
            runCurrent()
            val storeBeforeSend = storeEmissions

            assertTrue(vm.send("summarize all 500 messages", emptySet()))
            advanceUntilIdle()
            uiCollector.cancel()
            storeCollector.cancel()

            val storeUpdatesDuringStream = storeEmissionsBeforeAgentDone - (storeBeforeSend + 1)
            val storeUpdatesForCommit = storeEmissions - storeEmissionsBeforeAgentDone
            val streamingStates = observedStates.filter { it.isStreaming && it.streamingMessage != null }
            val committedListRef = streamingStates.first().messages

            println(
                "BENCHMARK_LONG_THREAD_STREAM: history=$historyCount chunks=$totalChunks " +
                    "midStreamStoreUpdates=$storeUpdatesDuringStream commitStoreUpdates=$storeUpdatesForCommit " +
                    "streamingDraftEmissions=${streamingStates.size}",
            )

            assertTrue("expected streaming draft emissions while streaming", streamingStates.size >= 2)
            assertEquals(
                "ChatTranscriptStore.threads must emit zero updates mid-stream",
                0,
                storeUpdatesDuringStream,
            )
            assertEquals(
                "ChatTranscriptStore.threads must emit exactly once when the reply commits",
                1,
                storeUpdatesForCommit,
            )
            streamingStates.forEach { state ->
                assertTrue(
                    "ChatUiState.messages must keep the exact same list instance across streaming flushes",
                    state.messages === committedListRef,
                )
            }
            assertNull(vm.uiState.value.streamingMessage)
            assertFalse(vm.uiState.value.isStreaming)
            assertEquals(historyCount + 2, vm.uiState.value.messages.size)
            assertEquals(
                expectedText,
                vm.uiState.value.messages
                    .last()
                    .text,
            )
            assertEquals(
                expectedText,
                store.threads.value[AGENT_CHAT_ID]!!
                    .last()
                    .text,
            )
        }

    @Test
    fun `mid-turn agent switch without onAgentDone commits previous agent draft before starting next`() =
        runTest(dispatcher) {
            val store = ChatTranscriptStore()
            val source =
                ModeRecordingSource(
                    streamOverride = { onChunk, _ ->
                        onChunk("writer", "Writer", "Part 1 ")
                        onChunk("writer", "Writer", "from writer")
                        onChunk("reviewer", "Reviewer", "Part 2 ")
                        onChunk("reviewer", "Reviewer", "from reviewer")
                    },
                )
            val vm = viewModel(store = store, source = source, chatId = AGENT_CHAT_ID)

            assertTrue(vm.send("handoff test", emptySet()))
            advanceUntilIdle()

            assertNull(vm.uiState.value.streamingMessage)
            assertFalse(vm.uiState.value.isStreaming)
            assertEquals(
                listOf("handoff test", "Part 1 from writer", "Part 2 from reviewer"),
                vm.uiState.value.messages
                    .map { it.text },
            )
            assertEquals(
                listOf(null, "writer", "reviewer"),
                vm.uiState.value.messages
                    .map { it.agentId },
            )
            assertEquals(vm.uiState.value.messages, store.threads.value[AGENT_CHAT_ID])
        }

    @Test
    fun `external thread clear during active streaming discards streamingMessage and leaves thread empty`() =
        runTest(dispatcher) {
            val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
            val store = ChatTranscriptStore()
            val source =
                object : ChatDataSource {
                    override suspend fun sendMessage(
                        chatId: String,
                        text: String,
                        skills: Set<String>,
                        history: List<SavedMessage>,
                    ): String = ""

                    override suspend fun streamMessage(
                        chatId: String,
                        text: String,
                        skills: Set<String>,
                        history: List<SavedMessage>,
                        conversationId: String?,
                        onChunk: (agentId: String?, agentName: String?, delta: String) -> Unit,
                        onAgentDone: (agentId: String?, agentName: String?) -> Unit,
                        onProgress: (ChatProgressEvent) -> Unit,
                        onApproval: (PendingAgentApproval) -> Unit,
                        agentMode: String?,
                        files: List<ChatFilePayload>,
                        onSuggestion: (AgentSuggestion) -> Unit,
                        viaApi: Boolean,
                        contextActions: List<String>,
                        onMemoryFact: (String) -> Unit,
                        onThinking: (agentId: String?, agentName: String?, delta: String) -> Unit,
                        thinkingLevel: String?,
                        replyLanguage: String?,
                    ): String {
                        onChunk(null, null, "Partial in-flight draft")
                        gate.await()
                        return "Partial in-flight draft"
                    }
                }
            val vm = viewModel(store = store, source = source, chatId = AGENT_CHAT_ID)

            assertTrue(vm.send("start streaming", emptySet()))
            runCurrent()
            assertTrue(vm.uiState.value.isStreaming)
            assertEquals(
                "Partial in-flight draft",
                vm.uiState.value.streamingMessage
                    ?.text,
            )

            // Simulate agent profile "Clear Chat History" firing externally.
            store.clear(AGENT_CHAT_ID)
            advanceUntilIdle()

            assertFalse(vm.uiState.value.isStreaming)
            assertNull(vm.uiState.value.streamingMessage)
            assertTrue(
                vm.uiState.value.messages
                    .isEmpty(),
            )
            assertTrue(store.threads.value[AGENT_CHAT_ID].isNullOrEmpty())
        }

    @Test
    fun `clearChatHistory during active streaming discards streamingMessage and keeps thread empty`() =
        runTest(dispatcher) {
            val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
            val store = ChatTranscriptStore()
            val source =
                object : ChatDataSource {
                    override suspend fun sendMessage(
                        chatId: String,
                        text: String,
                        skills: Set<String>,
                        history: List<SavedMessage>,
                    ): String = ""

                    override suspend fun streamMessage(
                        chatId: String,
                        text: String,
                        skills: Set<String>,
                        history: List<SavedMessage>,
                        conversationId: String?,
                        onChunk: (agentId: String?, agentName: String?, delta: String) -> Unit,
                        onAgentDone: (agentId: String?, agentName: String?) -> Unit,
                        onProgress: (ChatProgressEvent) -> Unit,
                        onApproval: (PendingAgentApproval) -> Unit,
                        agentMode: String?,
                        files: List<ChatFilePayload>,
                        onSuggestion: (AgentSuggestion) -> Unit,
                        viaApi: Boolean,
                        contextActions: List<String>,
                        onMemoryFact: (String) -> Unit,
                        onThinking: (agentId: String?, agentName: String?, delta: String) -> Unit,
                        thinkingLevel: String?,
                        replyLanguage: String?,
                    ): String {
                        onChunk(null, null, "Draft before local clear")
                        gate.await()
                        return "Draft before local clear"
                    }
                }
            val vm = viewModel(store = store, source = source, chatId = AGENT_CHAT_ID)

            assertTrue(vm.send("clear me locally", emptySet()))
            runCurrent()
            assertTrue(vm.uiState.value.isStreaming)
            assertEquals(
                "Draft before local clear",
                vm.uiState.value.streamingMessage
                    ?.text,
            )

            vm.clearChatHistory()
            advanceUntilIdle()

            assertFalse(vm.uiState.value.isStreaming)
            assertNull(vm.uiState.value.streamingMessage)
            assertTrue(
                vm.uiState.value.messages
                    .isEmpty(),
            )
            assertTrue(store.threads.value[AGENT_CHAT_ID].isNullOrEmpty())
        }

    @Test
    fun `resolvePlayableAudioSource checks local file existence and length on ioDispatcher`() =
        runTest(dispatcher) {
            var ioDispatches = 0
            val trackingIo =
                object : CoroutineDispatcher() {
                    override fun dispatch(
                        context: kotlin.coroutines.CoroutineContext,
                        block: Runnable,
                    ) {
                        ioDispatches++
                        dispatcher.dispatch(context, block)
                    }
                }
            val factory =
                viewModelFactory {
                    initializer {
                        ChatViewModel(
                            args = ChatArgs(chatId = "voice-resolve-chat", chatTitle = "Voice"),
                            transcriptStore = ChatTranscriptStore(),
                            strings = strings,
                            ioDispatcher = trackingIo,
                            sessionToken = { null },
                        )
                    }
                }
            val vm =
                ViewModelProvider(viewModelStore, factory)[
                    "vm-voice-resolve-${created++}",
                    ChatViewModel::class.java,
                ]
            val nonEmpty = File.createTempFile("dua_voice_nonempty_", ".m4a")
            val empty = File.createTempFile("dua_voice_empty_", ".m4a")
            val missingPath = File(nonEmpty.parentFile, "dua_voice_missing_${System.nanoTime()}.m4a").absolutePath
            try {
                nonEmpty.writeBytes(byteArrayOf(1, 2, 3, 4))

                assertEquals(nonEmpty.absolutePath, vm.resolvePlayableAudioSource(nonEmpty.absolutePath))
                assertEquals("local non-empty check must dispatch onto ioDispatcher", 1, ioDispatches)

                assertNull(vm.resolvePlayableAudioSource(empty.absolutePath))
                assertEquals("local empty check must dispatch onto ioDispatcher", 2, ioDispatches)

                assertNull(vm.resolvePlayableAudioSource(missingPath))
                assertEquals("missing local file check must dispatch onto ioDispatcher", 3, ioDispatches)
            } finally {
                nonEmpty.delete()
                empty.delete()
            }
        }

    @Test
    fun `skill progress events transition Searching to Loading and clear on done or cancel`() =
        runTest(dispatcher) {
            val searchingGate = kotlinx.coroutines.CompletableDeferred<Unit>()
            val loadingGate = kotlinx.coroutines.CompletableDeferred<Unit>()
            val doneGate = kotlinx.coroutines.CompletableDeferred<Unit>()
            val source =
                object : ChatDataSource {
                    override suspend fun sendMessage(
                        chatId: String,
                        text: String,
                        skills: Set<String>,
                        history: List<SavedMessage>,
                    ): String = ""

                    override suspend fun streamMessage(
                        chatId: String,
                        text: String,
                        skills: Set<String>,
                        history: List<SavedMessage>,
                        conversationId: String?,
                        onChunk: (agentId: String?, agentName: String?, delta: String) -> Unit,
                        onAgentDone: (agentId: String?, agentName: String?) -> Unit,
                        onProgress: (ChatProgressEvent) -> Unit,
                        onApproval: (PendingAgentApproval) -> Unit,
                        agentMode: String?,
                        files: List<ChatFilePayload>,
                        onSuggestion: (AgentSuggestion) -> Unit,
                        viaApi: Boolean,
                        contextActions: List<String>,
                        onMemoryFact: (String) -> Unit,
                        onThinking: (agentId: String?, agentName: String?, delta: String) -> Unit,
                        thinkingLevel: String?,
                        replyLanguage: String?,
                    ): String {
                        onProgress(ChatProgressEvent("skills", "Dua: Searching skills…", "active"))
                        searchingGate.await()
                        onProgress(ChatProgressEvent("skills", "Dua: Loading skill…", "active"))
                        loadingGate.await()
                        onProgress(ChatProgressEvent("skills", "Dua: done", "done"))
                        doneGate.await()
                        onChunk(null, null, "Skill ready.")
                        onAgentDone(null, null)
                        return "Skill ready."
                    }
                }
            val vm = viewModel(source = source)
            vm.send("Use skill-creator", emptySet())
            runCurrent()
            assertEquals(SkillProgressState.Searching, vm.uiState.value.skillProgress)

            searchingGate.complete(Unit)
            runCurrent()
            assertEquals(SkillProgressState.Loading, vm.uiState.value.skillProgress)

            loadingGate.complete(Unit)
            runCurrent()
            assertNull(vm.uiState.value.skillProgress)

            doneGate.complete(Unit)
            advanceUntilIdle()
            assertNull(vm.uiState.value.skillProgress)

            val cancelGate = kotlinx.coroutines.CompletableDeferred<Unit>()
            val cancelSource =
                object : ChatDataSource {
                    override suspend fun sendMessage(
                        chatId: String,
                        text: String,
                        skills: Set<String>,
                        history: List<SavedMessage>,
                    ): String = ""

                    override suspend fun streamMessage(
                        chatId: String,
                        text: String,
                        skills: Set<String>,
                        history: List<SavedMessage>,
                        conversationId: String?,
                        onChunk: (agentId: String?, agentName: String?, delta: String) -> Unit,
                        onAgentDone: (agentId: String?, agentName: String?) -> Unit,
                        onProgress: (ChatProgressEvent) -> Unit,
                        onApproval: (PendingAgentApproval) -> Unit,
                        agentMode: String?,
                        files: List<ChatFilePayload>,
                        onSuggestion: (AgentSuggestion) -> Unit,
                        viaApi: Boolean,
                        contextActions: List<String>,
                        onMemoryFact: (String) -> Unit,
                        onThinking: (agentId: String?, agentName: String?, delta: String) -> Unit,
                        thinkingLevel: String?,
                        replyLanguage: String?,
                    ): String {
                        onProgress(ChatProgressEvent("skills", "Dua: Searching skills…", "active"))
                        cancelGate.await()
                        return ""
                    }
                }
            val vmCancel = viewModel(source = cancelSource)
            vmCancel.send("Use skill-creator", emptySet())
            runCurrent()
            assertEquals(SkillProgressState.Searching, vmCancel.uiState.value.skillProgress)

            vmCancel.onStop()
            advanceUntilIdle()
            assertFalse(vmCancel.uiState.value.isStreaming)
            assertNull(vmCancel.uiState.value.skillProgress)
        }

    /** The server runs one step for each `continue`, so a started plan needs them to reach its end. */
    @Test
    fun `starting a plan runs its steps and the card follows it to the end`() =
        runTest(dispatcher) {
            val tasks = FakeTasks()
            val vm =
                viewModel(
                    chatId = AGENT_CHAT_ID,
                    tasks = tasks,
                    taskRunner = DuaTaskRunner(tasks, backgroundScope) { "owner" },
                    sessionToken = { "token" },
                )
            vm.createTaskPlan("pack")
            advanceUntilIdle()
            vm.startTask("task-1")
            advanceUntilIdle()
            runCurrent()

            assertEquals(listOf("create", "start:task-1", "continue:task-1"), tasks.calls)
            assertEquals(
                PlanCardPhase.Done,
                vm.uiState.value.planCards
                    .single()
                    .phase,
            )
        }

    @Test
    fun `cancelling a running plan halts DuaTaskRunner and marks card cancelled`() =
        runTest(dispatcher) {
            val continueStarted = CompletableDeferred<Unit>()
            var continueCancelled = false
            val calls = mutableListOf<String>()
            var saved: DuaTask? = null
            val tasks =
                object : DuaTasksClient {
                    override suspend fun fetchAll(): List<DuaTask> = listOfNotNull(saved)

                    override suspend fun fetchOne(taskId: String): DuaTask = saved!!

                    override suspend fun create(
                        prompt: String,
                        requestId: String,
                        conversationId: String?,
                    ): DuaTask {
                        calls += "create"
                        return DuaTask(
                            id = "task-1",
                            title = "Trip plan",
                            state = DuaTaskState.Queued,
                            createdAtMs = 5L,
                            prompt = prompt,
                            steps = listOf("Step 1", "Step 2"),
                        ).also { saved = it }
                    }

                    override suspend fun start(taskId: String): DuaTask {
                        calls += "start:$taskId"
                        return saved!!.copy(state = DuaTaskState.Running).also { saved = it }
                    }

                    override suspend fun cancel(taskId: String): DuaTask {
                        calls += "cancel:$taskId"
                        return saved!!.copy(state = DuaTaskState.Stopped).also { saved = it }
                    }

                    override suspend fun continueTask(taskId: String): DuaTask {
                        calls += "continue:$taskId"
                        continueStarted.complete(Unit)
                        try {
                            awaitCancellation()
                        } catch (e: CancellationException) {
                            continueCancelled = true
                            throw e
                        }
                    }

                    override suspend fun retry(taskId: String): DuaTask = saved!!
                }
            val vm =
                viewModel(
                    chatId = AGENT_CHAT_ID,
                    tasks = tasks,
                    taskRunner = DuaTaskRunner(tasks, backgroundScope) { "owner" },
                    sessionToken = { "token" },
                )
            vm.createTaskPlan("pack")
            advanceUntilIdle()
            vm.startTask("task-1")
            runCurrent()
            continueStarted.await()
            assertEquals(
                PlanCardPhase.Running,
                vm.uiState.value.planCards
                    .single()
                    .phase,
            )

            vm.cancelPlan("task-1")
            advanceUntilIdle()

            assertTrue(continueCancelled)
            assertTrue("cancel:task-1" in calls)
            val card =
                vm.uiState.value.planCards
                    .single()
            assertEquals(PlanCardPhase.Cancelled, card.phase)
            assertFalse(card.busy)
        }

    @Test
    fun `startTask and cancelPlan toggle busy flag ignore duplicates and reset on error`() =
        runTest(dispatcher) {
            var startGate = CompletableDeferred<Unit>()
            var cancelGate = CompletableDeferred<Unit>()
            var failStart = true
            var failCancel = true
            val calls = mutableListOf<String>()
            var saved: DuaTask? = null
            val tasks =
                object : DuaTasksClient {
                    override suspend fun fetchAll(): List<DuaTask> = listOfNotNull(saved)

                    override suspend fun fetchOne(taskId: String): DuaTask = saved!!

                    override suspend fun create(
                        prompt: String,
                        requestId: String,
                        conversationId: String?,
                    ): DuaTask {
                        calls += "create"
                        return DuaTask(
                            id = "task-1",
                            title = "Trip plan",
                            state = DuaTaskState.Queued,
                            createdAtMs = 5L,
                            prompt = prompt,
                            steps = listOf("Step 1"),
                        ).also { saved = it }
                    }

                    override suspend fun start(taskId: String): DuaTask {
                        calls += "start:$taskId"
                        startGate.await()
                        if (failStart) throw IllegalStateException("start failed")
                        return saved!!.copy(state = DuaTaskState.Running).also { saved = it }
                    }

                    override suspend fun cancel(taskId: String): DuaTask {
                        calls += "cancel:$taskId"
                        cancelGate.await()
                        if (failCancel) throw IllegalStateException("cancel failed")
                        return saved!!.copy(state = DuaTaskState.Stopped).also { saved = it }
                    }

                    override suspend fun continueTask(taskId: String): DuaTask = saved!!

                    override suspend fun retry(taskId: String): DuaTask = saved!!
                }
            val vm =
                viewModel(
                    chatId = AGENT_CHAT_ID,
                    tasks = tasks,
                    sessionToken = { "token" },
                )
            vm.createTaskPlan("pack")
            advanceUntilIdle()

            // Start toggles busy = true, ignores duplicate start/cancel, and resets busy = false on error.
            vm.startTask("task-1")
            assertTrue(
                vm.uiState.value.planCards
                    .single()
                    .busy,
            )
            vm.startTask("task-1")
            vm.cancelPlan("task-1")
            runCurrent()
            assertEquals(listOf("create", "start:task-1"), calls)

            startGate.complete(Unit)
            advanceUntilIdle()
            assertFalse(
                vm.uiState.value.planCards
                    .single()
                    .busy,
            )
            assertEquals(
                PlanCardPhase.Ready,
                vm.uiState.value.planCards
                    .single()
                    .phase,
            )

            // Cancel toggles busy = true, ignores duplicate cancel, and resets busy = false on error.
            vm.cancelPlan("task-1")
            assertTrue(
                vm.uiState.value.planCards
                    .single()
                    .busy,
            )
            vm.cancelPlan("task-1")
            runCurrent()
            assertEquals(listOf("create", "start:task-1", "cancel:task-1"), calls)

            cancelGate.complete(Unit)
            advanceUntilIdle()
            assertFalse(
                vm.uiState.value.planCards
                    .single()
                    .busy,
            )
            assertEquals(
                PlanCardPhase.Ready,
                vm.uiState.value.planCards
                    .single()
                    .phase,
            )

            // A subsequent cancel succeeds and resets busy = false.
            failCancel = false
            cancelGate = CompletableDeferred()
            vm.cancelPlan("task-1")
            assertTrue(
                vm.uiState.value.planCards
                    .single()
                    .busy,
            )
            cancelGate.complete(Unit)
            advanceUntilIdle()
            val finalCard =
                vm.uiState.value.planCards
                    .single()
            assertFalse(finalCard.busy)
            assertEquals(PlanCardPhase.Cancelled, finalCard.phase)
        }

    @Test
    fun `onStop rejects all unresolved pending approvals locally and on the server`() =
        runTest(dispatcher) {
            val submitted = mutableListOf<Pair<String, Boolean>>()
            val source =
                object : ChatDataSource {
                    override suspend fun sendMessage(
                        chatId: String,
                        text: String,
                        skills: Set<String>,
                        history: List<SavedMessage>,
                    ): String = "ok"

                    override suspend fun streamMessage(
                        chatId: String,
                        text: String,
                        skills: Set<String>,
                        history: List<SavedMessage>,
                        conversationId: String?,
                        onChunk: (agentId: String?, agentName: String?, delta: String) -> Unit,
                        onAgentDone: (agentId: String?, agentName: String?) -> Unit,
                        onProgress: (ChatProgressEvent) -> Unit,
                        onApproval: (PendingAgentApproval) -> Unit,
                        agentMode: String?,
                        files: List<ChatFilePayload>,
                        onSuggestion: (AgentSuggestion) -> Unit,
                        viaApi: Boolean,
                        contextActions: List<String>,
                        onMemoryFact: (String) -> Unit,
                        onThinking: (agentId: String?, agentName: String?, delta: String) -> Unit,
                        thinkingLevel: String?,
                        replyLanguage: String?,
                    ): String {
                        onApproval(PendingAgentApproval(id = "a1", tool = "github", title = "First"))
                        onApproval(PendingAgentApproval(id = "a2", tool = "github", title = "Second"))
                        onApproval(PendingAgentApproval(id = "a3", tool = "github", title = "Third"))
                        return ""
                    }

                    override suspend fun submitAgentAction(
                        approvalId: String,
                        approve: Boolean,
                    ): AgentActionResult {
                        submitted += approvalId to approve
                        return AgentActionResult(
                            status = if (approve) "done" else "rejected",
                            text = if (approve) "Done" else "Rejected",
                        )
                    }
                }
            val vm = viewModel(chatId = AGENT_CHAT_ID, source = source)
            vm.send("Run actions", emptySet())
            advanceUntilIdle()

            // Resolve a1 first; leave a2 and a3 unresolved.
            vm.reviewApproval("a1", approve = true)
            advanceUntilIdle()
            submitted.clear()

            vm.onStop()
            advanceUntilIdle()

            val statuses =
                vm.uiState.value.pendingApprovals
                    .associate { it.id to it.resolutionStatus }
            assertEquals(mapOf("a1" to "done", "a2" to "rejected", "a3" to "rejected"), statuses)
            assertEquals(listOf("a2" to false, "a3" to false), submitted)
        }
}

private const val STOP_CHAT = "0f8fad5b-d9cb-469f-a165-70867728950e"
