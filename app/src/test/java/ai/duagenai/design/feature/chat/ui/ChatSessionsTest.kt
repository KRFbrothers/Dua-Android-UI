package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.core.common.AGENT_CHAT_ID
import ai.duagenai.design.core.data.AgentActionResult
import ai.duagenai.design.core.data.AgentSuggestion
import ai.duagenai.design.core.data.ChatDataSource
import ai.duagenai.design.core.data.ChatFilePayload
import ai.duagenai.design.core.data.ChatProgressEvent
import ai.duagenai.design.core.data.ChatTranscriptStore
import ai.duagenai.design.core.data.PendingAgentApproval
import ai.duagenai.design.core.model.ConversationItem
import ai.duagenai.design.core.model.SavedMessage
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
    private inner class GatedSource(private val approval: PendingAgentApproval? = null) : ChatDataSource {
        override suspend fun sendMessage(
            chatId: String,
            text: String,
            skills: Set<String>,
            history: List<SavedMessage>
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
            replyLanguage: String?
        ): String {
            gate.await()
            onChunk(null, null, "Jawab")
            onAgentDone(null, null)
            approval?.let(onApproval)
            return "Jawab"
        }

        override suspend fun submitAgentAction(approvalId: String, approve: Boolean): AgentActionResult =
            AgentActionResult(status = "done", text = "Done")
    }

    /** What `ChatRoute` does when its screen opens. */
    private fun openChat(chatId: String, source: ChatDataSource = GatedSource()): ChatViewModel {
        val owner = sessions.open(chatId)
        val factory = viewModelFactory {
            initializer {
                ChatViewModel(
                    args = ChatArgs(chatId = chatId, chatTitle = "Planner"),
                    transcriptStore = transcripts,
                    strings = ChatStrings(
                        timeout = "timeout",
                        emptyReply = "empty",
                        interrupted = "interrupted",
                        replyFailed = "failed",
                        defaultConversationTitle = "New chat"
                    ),
                    chatDataSource = source,
                    ioDispatcher = dispatcher,
                    sessionToken = { null }
                )
            }
        }
        return ViewModelProvider(owner.viewModelStore, factory)["chat:$chatId", ChatViewModel::class.java].also {
            sessions.attach(chatId, it)
            it.start(emptySet())
        }
    }

    private fun texts(chatId: String): List<String> = transcripts.threads.value[chatId].orEmpty().map { it.text }

    @Test
    fun `a reply goes on after its chat is left, then the chat closes`() = runTest(dispatcher) {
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
    fun `opening the chat again shows the running reply, and Stop ends it`() = runTest(dispatcher) {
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
    fun `a chat with nothing to do closes when it is left`() = runTest(dispatcher) {
        val chat = openChat("chat_1")
        runCurrent()
        sessions.leave("chat_1")
        runCurrent()

        assertNotSame(chat, openChat("chat_1"))
    }

    @Test
    fun `a new thread's running reply is found under its conversation id`() = runTest(dispatcher) {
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
    fun `clearing the thread stops its reply and nothing is written into it`() = runTest(dispatcher) {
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
    fun `sign-out ends the work of a chat that was left`() = runTest(dispatcher) {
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
    fun `an approval nobody answered yet keeps the chat until it is answered`() = runTest(dispatcher) {
        val approval = PendingAgentApproval(id = "a1", tool = "github", title = "Create an issue")
        val chat = openChat(AGENT_CHAT_ID, GatedSource(approval))
        chat.send("Create the issue", emptySet())
        runCurrent()
        sessions.leave(AGENT_CHAT_ID)
        gate.complete(Unit)
        advanceUntilIdle()

        val again = openChat(AGENT_CHAT_ID)
        assertSame(chat, again)
        assertEquals(listOf("a1"), again.uiState.value.pendingApprovals.map { it.id })
        sessions.leave(AGENT_CHAT_ID)
        again.reviewApproval("a1", approve = true)
        advanceUntilIdle()

        assertNotSame(chat, openChat(AGENT_CHAT_ID))
    }

    private fun cards(): List<Pair<String, FloatingChatStatus>> =
        sessions.floatingChats.value.map { it.chatId to it.status }

    @Test
    fun `a chat left mid-reply floats until it is opened again`() = runTest(dispatcher) {
        openChat("chat_1").send("Plan my week", emptySet())
        runCurrent()
        assertEquals(emptyList<Any>(), cards())
        sessions.leave("chat_1")
        runCurrent()
        assertEquals(listOf("chat_1" to FloatingChatStatus.Working), cards())
        assertEquals("Planner", sessions.floatingChats.value.single().title)
        assertEquals("", sessions.floatingChats.value.single().progress)

        gate.complete(Unit)
        advanceUntilIdle()
        assertEquals(listOf("chat_1" to FloatingChatStatus.Ready), cards())
        assertEquals("Jawab", sessions.floatingChats.value.single().text)
        assertEquals("Plan my week", sessions.floatingChats.value.single().question)
        assertEquals(null, sessions.floatingChats.value.single().progress)

        openChat("chat_1")
        runCurrent()
        assertEquals(emptyList<Any>(), cards())
        sessions.leave("chat_1")
        advanceUntilIdle()
        assertEquals(emptyList<Any>(), cards())
    }

    @Test
    fun `Stop on the card ends the reply and takes the card away`() = runTest(dispatcher) {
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
    fun `a waiting approval comes before a finished answer`() = runTest(dispatcher) {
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
            cards()
        )
        sessions.dismiss("chat_1")
        runCurrent()
        assertEquals(listOf(AGENT_CHAT_ID to FloatingChatStatus.NeedsYou), cards())
    }

    @Test
    fun `a deleted chat and a signed-out account leave no card`() = runTest(dispatcher) {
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
        val named = listOf(card, card.copy(chatId = "chat_1", title = "Planner"))
            .withConversationTitles(listOf(ConversationItem(id = uuid, title = "Weekly plan")))
        assertEquals(listOf("Weekly plan", "Planner"), named.map { it.title })
    }

    @Test
    fun `conversationTitleIndex indexes non-blank titles and resolves floating chats in O(1)`() {
        val uuid = "0f8fad5b-d9cb-469f-a165-70867728950e"
        val blankUuid = "1f8fad5b-d9cb-469f-a165-70867728950e"
        val index = listOf(
            ConversationItem(id = uuid, title = "Weekly plan"),
            ConversationItem(id = uuid, title = "Duplicate ignored"),
            ConversationItem(id = blankUuid, title = "   ")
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
        assertEquals("Dua Gen AI", card.copy(question = "").name)
        assertEquals("Planner", card.copy(title = "Planner").name)
    }
}
