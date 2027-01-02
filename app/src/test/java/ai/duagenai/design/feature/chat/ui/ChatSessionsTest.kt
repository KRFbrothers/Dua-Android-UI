package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.core.common.AGENT_CHAT_ID
import ai.duagenai.design.core.data.AgentActionResult
import ai.duagenai.design.core.data.AgentSuggestion
import ai.duagenai.design.core.data.ChatDataSource
import ai.duagenai.design.core.data.ChatFilePayload
import ai.duagenai.design.core.data.ChatProgressEvent
import ai.duagenai.design.core.data.ChatTranscriptStore
import ai.duagenai.design.core.data.ConversationsDataSource
import ai.duagenai.design.core.data.InMemoryConversationsDataSource
import ai.duagenai.design.core.data.PendingAgentApproval
import ai.duagenai.design.core.model.ConversationItem
import ai.duagenai.design.core.model.SavedMessage
import ai.duagenai.design.core.model.SkillItem
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** [ChatSessions]: leaving a chat never ends its reply; Stop, clearing the chat and sign-out do. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class ChatSessionsTest {
    private val dispatcher: TestDispatcher = StandardTestDispatcher()
    private val activityStore = ViewModelStore()
    private val transcripts = ChatTranscriptStore()
    private val gate = CompletableDeferred<Unit>()
    private lateinit var sessions: ChatSessions

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        val factory = viewModelFactory { initializer { ChatSessions() } }
        sessions = ViewModelProvider(activityStore, factory)[ChatSessions::class.java]
    }

    @After
    fun tearDown() {
        activityStore.clear()
        Dispatchers.resetMain()
    }

    /** Answers "Jawab" once [gate] opens, after an optional approval card. */
    private inner class GatedSource(
        private val approval: PendingAgentApproval? = null,
    ) : ChatDataSource {
        override suspend fun sendMessage(
            chatId: String,
            text: String,
            skills: Set<String>,
            history: List<SavedMessage>,
        ): String = "Jawab"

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
            gate.await()
            onChunk(null, null, "Jawab")
            onAgentDone(null, null)
            approval?.let(onApproval)
            return "Jawab"
        }

        override suspend fun submitAgentAction(
            approvalId: String,
            approve: Boolean,
        ): AgentActionResult = AgentActionResult(status = "done", text = "Done")
    }

    /** What `ChatRoute` does when its screen opens. */
    private fun openChat(
        chatId: String,
        source: ChatDataSource = GatedSource(),
        retainWhenIdle: Boolean = false,
        conversationsSource: ConversationsDataSource? = null,
        sessionToken: () -> String? = { null },
        fetchRemoteSkills: suspend (String?) -> List<SkillItem> = { emptyList() },
        hasDynamicSkills: Boolean = false,
        isDuaAiConversation: Boolean = false,
    ): ChatViewModel {
        val owner = sessions.open(chatId, retainWhenIdle)
        val factory =
            viewModelFactory {
                initializer {
                    ChatViewModel(
                        args =
                            ChatArgs(
                                chatId = chatId,
                                chatTitle = "Planner",
                                isDuaAiConversation = isDuaAiConversation,
                            ),
                        transcriptStore = transcripts,
                        strings =
                            ChatStrings(
                                timeout = "timeout",
                                emptyReply = "empty",
                                interrupted = "interrupted",
                                replyFailed = "failed",
                                defaultConversationTitle = "New chat",
                            ),
                        chatDataSource = source,
                        conversationsSource = conversationsSource,
                        ioDispatcher = dispatcher,
                        sessionToken = sessionToken,
                        fetchRemoteSkills = fetchRemoteSkills,
                    )
                }
            }
        return ViewModelProvider(owner.viewModelStore, factory)["chat:$chatId", ChatViewModel::class.java].also {
            sessions.attach(chatId, it)
            it.start(emptySet(), hasDynamicSkills = hasDynamicSkills)
        }
    }

    private fun texts(chatId: String): List<String> =
        transcripts.threads.value[chatId]
            .orEmpty()
            .map { it.text }

    @Test
    fun `a reply goes on after its chat is left, then the chat closes`() =
        runTest(dispatcher) {
            val chat = openChat("chat_1")
            chat.send("Plan my week", emptySet())
            runCurrent()
            sessions.leave("chat_1")
            runCurrent()
            assertTrue(chat.uiState.value.isStreaming)

            gate.complete(Unit)
            advanceUntilIdle()

            assertEquals(listOf("Plan my week", "Jawab"), texts("chat_1"))
            assertNotSame(chat, openChat("chat_1"))
        }

    @Test
    fun `opening the chat again shows the running reply, and Stop ends it`() =
        runTest(dispatcher) {
            val chat = openChat("chat_1")
            chat.send("Plan my week", emptySet())
            runCurrent()
            sessions.leave("chat_1")
            runCurrent()

            val again = openChat("chat_1")
            assertSame(chat, again)
            again.onStop()
            gate.complete(Unit)
            advanceUntilIdle()

            assertFalse(again.uiState.value.isStreaming)
            assertEquals(listOf("Plan my week"), texts("chat_1"))
            // Still on screen, so the end of the work did not close it.
            assertSame(again, openChat("chat_1"))
        }

    @Test
    fun `a chat with nothing to do closes when it is left`() =
        runTest(dispatcher) {
            val chat = openChat("chat_1")
            runCurrent()
            sessions.leave("chat_1")
            runCurrent()

            assertNotSame(chat, openChat("chat_1"))
        }

    @Test
    fun `a new thread's running reply is found under its conversation id`() =
        runTest(dispatcher) {
            val uuid = "0f8fad5b-d9cb-469f-a165-70867728950e"
            val chat = openChat("dua-$uuid")
            chat.send("Plan my week", emptySet())
            runCurrent()
            assertEquals(uuid, sessions.liveChatId(uuid))
            sessions.leave("dua-$uuid")
            runCurrent()
            assertEquals("dua-$uuid", sessions.liveChatId(uuid))
            assertEquals("chat_2", sessions.liveChatId("chat_2"))

            gate.complete(Unit)
            advanceUntilIdle()
            assertEquals(uuid, sessions.liveChatId(uuid))
        }

    @Test
    fun `clearing the thread stops its reply and nothing is written into it`() =
        runTest(dispatcher) {
            val uuid = "0f8fad5b-d9cb-469f-a165-70867728950e"
            val chat = openChat("dua-$uuid")
            chat.send("Plan my week", emptySet())
            runCurrent()
            sessions.leave("dua-$uuid")
            runCurrent()

            // A deleted chat is cleared under its server id.
            transcripts.clear(uuid)
            transcripts.clear("dua-$uuid")
            runCurrent()
            assertFalse(chat.uiState.value.isStreaming)
            gate.complete(Unit)
            advanceUntilIdle()

            assertEquals(emptyList<String>(), texts("dua-$uuid"))
        }

    @Test
    fun `sign-out ends the work of a chat that was left`() =
        runTest(dispatcher) {
            val chat = openChat("chat_1")
            chat.send("Plan my week", emptySet())
            runCurrent()
            sessions.leave("chat_1")
            runCurrent()

            sessions.endAll()
            gate.complete(Unit)
            advanceUntilIdle()

            assertEquals(listOf("Plan my week"), texts("chat_1"))
            assertNotSame(chat, openChat("chat_1"))
        }

    @Test
    fun `an approval nobody answered yet keeps the chat until it is answered`() =
        runTest(dispatcher) {
            val approval = PendingAgentApproval(id = "a1", tool = "github", title = "Create an issue")
            val chat = openChat(AGENT_CHAT_ID, GatedSource(approval))
            chat.send("Create the issue", emptySet())
            runCurrent()
            sessions.leave(AGENT_CHAT_ID)
            gate.complete(Unit)
            advanceUntilIdle()

            val again = openChat(AGENT_CHAT_ID)
            assertSame(chat, again)
            assertEquals(
                listOf("a1"),
                again.uiState.value.pendingApprovals
                    .map { it.id },
            )
            sessions.leave(AGENT_CHAT_ID)
            again.reviewApproval("a1", approve = true)
            advanceUntilIdle()

            assertNotSame(chat, openChat(AGENT_CHAT_ID))
        }

    private fun cards(): List<Pair<String, FloatingChatStatus>> =
        sessions.floatingChats.value.map { it.chatId to it.status }

    @Test
    fun `a chat left mid-reply floats until it is opened again`() =
        runTest(dispatcher) {
            openChat("chat_1").send("Plan my week", emptySet())
            runCurrent()
            assertEquals(emptyList<Any>(), cards())
            sessions.leave("chat_1")
            runCurrent()
            assertEquals(listOf("chat_1" to FloatingChatStatus.Working), cards())
            assertEquals(
                "Planner",
                sessions.floatingChats.value
                    .single()
                    .title,
            )
            assertEquals(
                "",
                sessions.floatingChats.value
                    .single()
                    .progress,
            )

            gate.complete(Unit)
            advanceUntilIdle()
            assertEquals(listOf("chat_1" to FloatingChatStatus.Ready), cards())
            assertEquals(
                "Jawab",
                sessions.floatingChats.value
                    .single()
                    .text,
            )
            assertEquals(
                "Plan my week",
                sessions.floatingChats.value
                    .single()
                    .question,
            )
            assertEquals(
                null,
                sessions.floatingChats.value
                    .single()
                    .progress,
            )

            openChat("chat_1")
            runCurrent()
            assertEquals(emptyList<Any>(), cards())
            sessions.leave("chat_1")
            advanceUntilIdle()
            assertEquals(emptyList<Any>(), cards())
        }

    @Test
    fun `Stop on the card ends the reply and takes the card away`() =
        runTest(dispatcher) {
            openChat("chat_1").send("Plan my week", emptySet())
            runCurrent()
            sessions.leave("chat_1")
            runCurrent()

            sessions.stop("chat_1")
            gate.complete(Unit)
            advanceUntilIdle()

            assertEquals(emptyList<Any>(), cards())
            assertEquals(listOf("Plan my week"), texts("chat_1"))
        }

    @Test
    fun `a waiting approval comes before a finished answer`() =
        runTest(dispatcher) {
            val approval = PendingAgentApproval(id = "a1", tool = "github", title = "Create an issue")
            openChat(AGENT_CHAT_ID, GatedSource(approval)).send("Create the issue", emptySet())
            openChat("chat_1").send("Plan my week", emptySet())
            runCurrent()
            sessions.leave(AGENT_CHAT_ID)
            sessions.leave("chat_1")
            gate.complete(Unit)
            advanceUntilIdle()

            assertEquals(
                listOf(AGENT_CHAT_ID to FloatingChatStatus.NeedsYou, "chat_1" to FloatingChatStatus.Ready),
                cards(),
            )
            sessions.dismiss("chat_1")
            runCurrent()
            assertEquals(listOf(AGENT_CHAT_ID to FloatingChatStatus.NeedsYou), cards())
        }

    @Test
    fun `a deleted chat and a signed-out account leave no card`() =
        runTest(dispatcher) {
            val uuid = "0f8fad5b-d9cb-469f-a165-70867728950e"
            openChat("dua-$uuid").send("Plan my week", emptySet())
            openChat("chat_1").send("Plan my week", emptySet())
            runCurrent()
            sessions.leave("dua-$uuid")
            sessions.leave("chat_1")
            runCurrent()

            sessions.forget(uuid)
            runCurrent()
            assertEquals(listOf("chat_1" to FloatingChatStatus.Working), cards())
            sessions.endAll()
            runCurrent()
            assertEquals(emptyList<Any>(), cards())
        }

    @Test
    fun `a saved chat's card carries its name from the chat list`() {
        val uuid = "0f8fad5b-d9cb-469f-a165-70867728950e"
        val card = FloatingChat("dua-$uuid", uuid, "Dua Gen AI", FloatingChatStatus.Working, "")
        val named =
            listOf(card, card.copy(chatId = "chat_1", title = "Planner"))
                .withConversationTitles(listOf(ConversationItem(id = uuid, title = "Weekly plan")))
        assertEquals(listOf("Weekly plan", "Planner"), named.map { it.title })
    }

    @Test
    fun `conversationTitleIndex indexes non-blank titles and resolves floating chats by map`() {
        val uuid = "0f8fad5b-d9cb-469f-a165-70867728950e"
        val blankUuid = "1f8fad5b-d9cb-469f-a165-70867728950e"
        val index =
            listOf(
                ConversationItem(id = uuid, title = "Weekly plan"),
                ConversationItem(id = uuid, title = "Duplicate ignored"),
                ConversationItem(id = blankUuid, title = "   "),
            ).conversationTitleIndex()
        assertEquals(mapOf(uuid to "Weekly plan"), index)

        val saved = FloatingChat("dua-$uuid", uuid, "Dua Gen AI", FloatingChatStatus.Working, "")
        val blankSaved = FloatingChat("dua-$blankUuid", blankUuid, "Dua Gen AI", FloatingChatStatus.Working, "")
        val local = FloatingChat("chat_1", null, "Planner", FloatingChatStatus.Working, "")
        val cards = listOf(saved, blankSaved, local)
        val named = cards.withConversationTitles(index)
        assertEquals(listOf("Weekly plan", "Dua Gen AI", "Planner"), named.map { it.title })
        assertSame(cards, cards.withConversationTitles(emptyMap()))
    }

    @Test
    fun `a chat still saved as Dua goes by its question on the card`() {
        val card = FloatingChat("chat_1", null, "Dua", FloatingChatStatus.Working, "", question = "Plan my week")
        assertEquals("Plan my week", card.name)
        assertEquals("Dua", card.copy(question = "").name)
        assertEquals("Dua", card.copy(title = "Dua Gen AI", question = "").name)
        assertEquals("Planner", card.copy(title = "Planner").name)
    }

    @Test
    fun `idle retained main chat keeps ViewModel with zero reload requests while streaming still floats`() =
        runTest(dispatcher) {
            val uuid = "3f8fad5b-d9cb-469f-a165-70867728950e"
            val mainChatId = "dua-$uuid"
            var messagesFetches = 0
            var pinsFetches = 0
            var feedbackFetches = 0
            var skillsFetches = 0

            fun totalRequests() = messagesFetches + pinsFetches + feedbackFetches + skillsFetches

            fun resetCounts() {
                messagesFetches = 0
                pinsFetches = 0
                feedbackFetches = 0
                skillsFetches = 0
            }
            val conversations =
                object : ConversationsDataSource by InMemoryConversationsDataSource() {
                    override suspend fun fetchMessages(
                        id: String,
                        limit: Int,
                        before: String?,
                    ): List<SavedMessage> {
                        messagesFetches++
                        return listOf(
                            SavedMessage(SavedMessage.USER, "Hello", "9:00", serverId = "u-1"),
                            SavedMessage(SavedMessage.AGENT, "Hi there", "9:01", serverId = "a-1"),
                        )
                    }

                    override suspend fun fetchPinnedMessages(conversationId: String): List<SavedMessage> {
                        pinsFetches++
                        return emptyList()
                    }

                    override suspend fun fetchMessageFeedback(messageId: String): String? {
                        feedbackFetches++
                        return null
                    }
                }

            // Baseline: a non-retained chat closes on leave and triggers 4 requests when re-opened.
            val nonRetained =
                openChat(
                    chatId = "dua-4f8fad5b-d9cb-469f-a165-70867728950e",
                    retainWhenIdle = false,
                    conversationsSource = conversations,
                    sessionToken = { "tok" },
                    fetchRemoteSkills = {
                        skillsFetches++
                        emptyList()
                    },
                    hasDynamicSkills = false,
                    isDuaAiConversation = true,
                )
            advanceUntilIdle()
            sessions.leave("dua-4f8fad5b-d9cb-469f-a165-70867728950e")
            advanceUntilIdle()
            resetCounts()
            val recreated =
                openChat(
                    chatId = "dua-4f8fad5b-d9cb-469f-a165-70867728950e",
                    retainWhenIdle = false,
                    conversationsSource = conversations,
                    sessionToken = { "tok" },
                    fetchRemoteSkills = {
                        skillsFetches++
                        emptyList()
                    },
                    hasDynamicSkills = false,
                    isDuaAiConversation = true,
                )
            advanceUntilIdle()
            assertNotSame(nonRetained, recreated)
            assertEquals(4, totalRequests())

            // Retained main chat: leaving idle keeps the same ViewModel and triggers 0 requests on return.
            resetCounts()
            val main =
                openChat(
                    chatId = mainChatId,
                    retainWhenIdle = true,
                    conversationsSource = conversations,
                    sessionToken = { "tok" },
                    fetchRemoteSkills = {
                        skillsFetches++
                        emptyList()
                    },
                    hasDynamicSkills = true,
                    isDuaAiConversation = true,
                )
            advanceUntilIdle()
            assertEquals(0, skillsFetches)
            assertEquals(3, totalRequests())

            resetCounts()
            sessions.leave(mainChatId)
            advanceUntilIdle()
            assertEquals(emptyList<Any>(), cards())

            val reopened =
                openChat(
                    chatId = mainChatId,
                    retainWhenIdle = true,
                    conversationsSource = conversations,
                    sessionToken = { "tok" },
                    fetchRemoteSkills = {
                        skillsFetches++
                        emptyList()
                    },
                    hasDynamicSkills = true,
                    isDuaAiConversation = true,
                )
            advanceUntilIdle()
            assertSame(main, reopened)
            assertEquals(0, totalRequests())

            // Leaving the retained main chat while streaming still emits a FloatingChat card.
            reopened.send("Plan my week", emptySet())
            runCurrent()
            sessions.leave(mainChatId)
            runCurrent()
            assertEquals(listOf(mainChatId to FloatingChatStatus.Working), cards())

            gate.complete(Unit)
            advanceUntilIdle()
            assertEquals(listOf(mainChatId to FloatingChatStatus.Ready), cards())

            val returned =
                openChat(
                    chatId = mainChatId,
                    retainWhenIdle = true,
                    conversationsSource = conversations,
                    sessionToken = { "tok" },
                    hasDynamicSkills = true,
                    isDuaAiConversation = true,
                )
            runCurrent()
            assertSame(main, returned)
            assertEquals(emptyList<Any>(), cards())
        }

    @Test
    fun `endAll and forget clear a retained main chat session and destroy its ViewModel`() =
        runTest(dispatcher) {
            val uuid = "5f8fad5b-d9cb-469f-a165-70867728950e"
            val mainChatId = "dua-$uuid"

            val first = openChat(mainChatId, retainWhenIdle = true, isDuaAiConversation = true)
            advanceUntilIdle()
            sessions.leave(mainChatId)
            advanceUntilIdle()
            assertSame(first, openChat(mainChatId, retainWhenIdle = true, isDuaAiConversation = true))

            // forget by server UUID evicts the idle retained session.
            sessions.leave(mainChatId)
            advanceUntilIdle()
            sessions.forget(uuid)
            advanceUntilIdle()
            val afterForgetUuid = openChat(mainChatId, retainWhenIdle = true, isDuaAiConversation = true)
            assertNotSame(first, afterForgetUuid)

            // forget by full chatId evicts the idle retained session.
            sessions.leave(mainChatId)
            advanceUntilIdle()
            sessions.forget(mainChatId)
            advanceUntilIdle()
            val afterForgetId = openChat(mainChatId, retainWhenIdle = true, isDuaAiConversation = true)
            assertNotSame(afterForgetUuid, afterForgetId)

            // endAll (sign-out / account switch) evicts the idle retained session.
            sessions.leave(mainChatId)
            advanceUntilIdle()
            sessions.endAll()
            advanceUntilIdle()
            val afterEndAll = openChat(mainChatId, retainWhenIdle = true, isDuaAiConversation = true)
            assertNotSame(afterForgetId, afterEndAll)
        }

    @Test
    fun `an unresolved approval during streaming shows NeedsYou ahead of Working`() =
        runTest(dispatcher) {
            val approval = PendingAgentApproval(id = "a1", tool = "github", title = "Create an issue")
            val streamingWithApproval =
                object : ChatDataSource {
                    override suspend fun sendMessage(
                        chatId: String,
                        text: String,
                        skills: Set<String>,
                        history: List<SavedMessage>,
                    ): String = "Jawab"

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
                        onApproval(approval)
                        gate.await()
                        return "Jawab"
                    }

                    override suspend fun submitAgentAction(
                        approvalId: String,
                        approve: Boolean,
                    ): AgentActionResult = AgentActionResult(status = "done", text = "Done")
                }

            openChat("chat_1").send("Plan my week", emptySet())
            openChat(AGENT_CHAT_ID, streamingWithApproval).send("Create the issue", emptySet())
            runCurrent()
            sessions.leave("chat_1")
            sessions.leave(AGENT_CHAT_ID)
            runCurrent()

            assertEquals(
                listOf(AGENT_CHAT_ID to FloatingChatStatus.NeedsYou, "chat_1" to FloatingChatStatus.Working),
                cards(),
            )

            gate.complete(Unit)
            advanceUntilIdle()
        }

    @Test
    fun `Stop on a waiting floating card rejects unresolved approvals on the server after ViewModel closes`() =
        runTest(dispatcher) {
            val submitted = mutableListOf<Pair<String, Boolean>>()
            val source =
                object : ChatDataSource {
                    override suspend fun sendMessage(
                        chatId: String,
                        text: String,
                        skills: Set<String>,
                        history: List<SavedMessage>,
                    ): String = "Jawab"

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
                        gate.await()
                        onChunk(null, null, "Waiting")
                        onAgentDone(null, null)
                        onApproval(PendingAgentApproval(id = "a1", tool = "github", title = "Create issue"))
                        onApproval(PendingAgentApproval(id = "a2", tool = "github", title = "Comment"))
                        return "Waiting"
                    }

                    override suspend fun submitAgentAction(
                        approvalId: String,
                        approve: Boolean,
                    ): AgentActionResult {
                        submitted += approvalId to approve
                        return AgentActionResult(status = "rejected", text = "Rejected")
                    }
                }

            val chat = openChat(AGENT_CHAT_ID, source)
            chat.send("Create the issue", emptySet())
            runCurrent()
            sessions.leave(AGENT_CHAT_ID)
            gate.complete(Unit)
            advanceUntilIdle()
            assertEquals(listOf(AGENT_CHAT_ID to FloatingChatStatus.NeedsYou), cards())

            sessions.stop(AGENT_CHAT_ID)
            advanceUntilIdle()

            assertEquals(emptyList<Any>(), cards())
            assertEquals(listOf("a1" to false, "a2" to false), submitted)
            assertNotSame(chat, openChat(AGENT_CHAT_ID, source))
        }
}
