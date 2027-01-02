package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.data.AgentActionResult
import ai.duagenai.design.core.data.AgentSuggestion
import ai.duagenai.design.core.data.ChatDataSource
import ai.duagenai.design.core.data.ChatFilePayload
import ai.duagenai.design.core.data.ChatProgressEvent
import ai.duagenai.design.core.data.ChatTranscriptStore
import ai.duagenai.design.core.data.ConversationsRepository
import ai.duagenai.design.core.data.InMemoryConversationsDataSource
import ai.duagenai.design.core.data.PendingAgentApproval
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.ConversationItem
import ai.duagenai.design.core.model.SavedMessage
import ai.duagenai.design.core.ui.DuaIcons
import ai.duagenai.design.feature.home.ui.HomeMode
import ai.duagenai.design.feature.home.ui.HomeViewModel
import ai.duagenai.design.nav.DuaNavKey
import ai.duagenai.design.nav.FloatingChatsOverlay
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.util.concurrent.TimeUnit

/** The floating chat card: X only hides running work, Stop ends it, a tap opens the chat. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class FloatingChatsTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val opened = mutableListOf<String>()
    private val stopped = mutableListOf<String>()
    private val dismissed = mutableListOf<String>()
    private var chats by mutableStateOf(emptyList<FloatingChat>())

    private fun chat(
        id: String,
        status: FloatingChatStatus,
    ) = FloatingChat(chatId = id, conversationId = null, title = "Title $id", status = status, text = "**Hello**")

    private fun show(vararg shown: FloatingChat) {
        chats = shown.toList()
        compose.setContent {
            DuaGenAITheme {
                FloatingChats(
                    chats = chats,
                    onOpen = { opened += it.chatId },
                    onStop = { stopped += it },
                    onDismiss = { dismissed += it },
                )
            }
        }
    }

    @Test
    fun `hiding a running chat leaves a tab that brings the card back`() {
        show(chat("a", FloatingChatStatus.Working))
        compose.onNodeWithContentDescription("Hide card, the work goes on").performClick()
        compose.onNodeWithTag("floating_chat_card").assertDoesNotExist()
        assertEquals(emptyList<String>(), stopped + dismissed)

        compose
            .onNodeWithContentDescription("Show floating chats: 1, Working")
            .assertWidthIsAtLeast(48.dp)
            .performClick()
        compose.onNodeWithTag("floating_chat_card").assertIsDisplayed()
    }

    @Test
    fun `each floating chat status maps to a distinct tab icon and compact label`() {
        val icons = FloatingChatStatus.entries.map { it.tabIcon() }
        assertEquals(icons.size, icons.distinct().size)
        assertEquals(DuaIcons.RefreshCw, FloatingChatStatus.Working.tabIcon())
        assertEquals(DuaIcons.Bell, FloatingChatStatus.NeedsYou.tabIcon())
        assertEquals(DuaIcons.CheckCircle2, FloatingChatStatus.Ready.tabIcon())
        assertEquals(DuaIcons.AlertCircle, FloatingChatStatus.Failed.tabIcon())

        assertEquals(R.string.floating_chat_working, FloatingChatStatus.Working.tabLabelRes())
        assertEquals(R.string.floating_chat_needs_you, FloatingChatStatus.NeedsYou.tabLabelRes())
        assertEquals(R.string.floating_chat_tab_ready, FloatingChatStatus.Ready.tabLabelRes())
        assertEquals(R.string.floating_chat_tab_failed, FloatingChatStatus.Failed.tabLabelRes())
    }

    @Test
    fun `the card opens the chat and Stop ends its work`() {
        show(chat("a", FloatingChatStatus.NeedsYou))
        compose.onNodeWithTag("floating_chat_card").performClick()
        assertEquals(listOf("a"), opened)
        compose.onNodeWithTag("floating_chat_stop", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Stop").assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(listOf("a"), stopped)
        assertEquals(listOf("a"), opened)
    }

    @Test
    fun `a finished chat has no Stop and X closes its card`() {
        show(chat("a", FloatingChatStatus.Ready))
        compose.onNodeWithText("Stop").assertDoesNotExist()
        compose.onNodeWithContentDescription("Close card").performClick()
        assertEquals(listOf("a"), dismissed)
    }

    @Test
    fun `a chat saved as Dua goes by its question, and the card says what it is doing`() {
        val dua =
            chat("a", FloatingChatStatus.Working)
                .copy(title = "Dua", question = "Plan my week", progress = "Improving answer...")
        show(dua)
        compose.onNodeWithText("Plan my week").assertIsDisplayed()
        compose.onNodeWithText("Improving answer...").assertIsDisplayed()

        compose.runOnIdle { chats = listOf(dua.copy(progress = "")) }
        compose.onNodeWithText("Thinking...").assertIsDisplayed()
        compose.runOnIdle { chats = listOf(dua.copy(progress = null)) }
        compose.onNodeWithText("Thinking...").assertDoesNotExist()
    }

    @Test
    fun `a long answer ends above the name`() {
        show(chat("a", FloatingChatStatus.Ready).copy(text = "A long line of the answer. ".repeat(60)))
        val text = compose.onNodeWithTag("floating_chat_text", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val name = compose.onNodeWithTag("floating_chat_name", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue("$text, $name", text.bottom < name.top)
    }

    @Test
    fun `with two chats the title pill shows the next one`() {
        show(chat("a", FloatingChatStatus.NeedsYou), chat("b", FloatingChatStatus.Working))
        compose.onNodeWithContentDescription("Chat 1 of 2, show the next one").performClick()
        compose.onNodeWithTag("floating_chat_card").performClick()
        assertEquals(listOf("b"), opened)

        compose.runOnIdle { chats = emptyList() }
        compose.onNodeWithTag("floating_chat_card").assertDoesNotExist()
    }

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h891dp")
    fun `floating chat streaming and home updates do not recompose NavDisplay content`() {
        val uuid = "0f8fad5b-d9cb-469f-a165-70867728950e"
        val chatId = "dua-$uuid"
        val repo =
            ConversationsRepository(
                dataSource =
                    InMemoryConversationsDataSource(
                        seed = listOf(ConversationItem(id = uuid, title = "Weekly plan")),
                    ),
            )
        runBlocking { repo.load() }

        val sessionsStore = ViewModelStore()
        val homeViewModel =
            ViewModelProvider(
                sessionsStore,
                viewModelFactory { initializer { HomeViewModel(initialRepository = repo) } },
            )[HomeViewModel::class.java]
        val chatSessions =
            ViewModelProvider(
                sessionsStore,
                viewModelFactory { initializer { ChatSessions() } },
            )[ChatSessions::class.java]
        val transcripts = ChatTranscriptStore()
        val chunks = Channel<String>(Channel.UNLIMITED)
        val streamingSource =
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
                    val built = StringBuilder()
                    for (delta in chunks) {
                        built.append(delta)
                        onChunk(null, null, delta)
                    }
                    onAgentDone(null, null)
                    return built.toString()
                }

                override suspend fun submitAgentAction(
                    approvalId: String,
                    approve: Boolean,
                ): AgentActionResult = AgentActionResult(status = "done", text = "Done")
            }

        val chatOwner = chatSessions.open(chatId)
        val chatVm =
            ViewModelProvider(
                chatOwner.viewModelStore,
                viewModelFactory {
                    initializer {
                        ChatViewModel(
                            args = ChatArgs(chatId = chatId, chatTitle = "Dua Gen AI"),
                            transcriptStore = transcripts,
                            strings =
                                ChatStrings(
                                    timeout = "timeout",
                                    emptyReply = "empty",
                                    interrupted = "interrupted",
                                    replyFailed = "failed",
                                    defaultConversationTitle = "New chat",
                                ),
                            chatDataSource = streamingSource,
                            ioDispatcher = Dispatchers.Main.immediate,
                            sessionToken = { null },
                        )
                    }
                },
            )["chat:$chatId", ChatViewModel::class.java]
        chatSessions.attach(chatId, chatVm)
        chatVm.start(emptySet())

        var hostBoxRecompositions = 0
        var navDisplayContentRecompositions = 0

        try {
            compose.setContent {
                DuaGenAITheme(darkTheme = false) {
                    val backStack = rememberNavBackStack(DuaNavKey.Home)
                    Box(modifier = Modifier.fillMaxSize()) {
                        SideEffect { hostBoxRecompositions++ }
                        NavDisplay(
                            backStack = backStack,
                            modifier = Modifier.fillMaxSize(),
                            onBack = {},
                            entryProvider =
                                entryProvider {
                                    entry<DuaNavKey.Home> {
                                        SideEffect { navDisplayContentRecompositions++ }
                                        Text("NavDisplay content")
                                    }
                                },
                        )
                        FloatingChatsOverlay(
                            chatSessions = chatSessions,
                            conversationsRepository = repo,
                            mainChatId = null,
                            onOpenMainChat = {},
                            onOpenChat = { _, _ -> },
                            modifier = Modifier.align(Alignment.BottomEnd),
                        )
                    }
                }
            }
            compose.waitForIdle()
            compose.onNodeWithText("NavDisplay content").assertIsDisplayed()

            val baselineHostBox = hostBoxRecompositions
            val baselineNavContent = navDisplayContentRecompositions
            assertTrue(baselineNavContent > 0)

            compose.runOnIdle { chatVm.send("Plan my week", emptySet()) }
            compose.waitUntil(timeoutMillis = 5_000) { chatVm.uiState.value.isStreaming }
            compose.runOnIdle { chatSessions.leave(chatId) }
            compose.waitUntil(timeoutMillis = 5_000) {
                chatSessions.floatingChats.value
                    .singleOrNull()
                    ?.chatId == chatId
            }
            compose.waitForIdle()
            compose.onNodeWithText("Weekly plan").assertIsDisplayed()
            compose.onNodeWithText("Thinking...").assertIsDisplayed()
            assertEquals(baselineHostBox, hostBoxRecompositions)
            assertEquals(baselineNavContent, navDisplayContentRecompositions)

            chunks.trySend("First chunk")
            compose.waitUntil(timeoutMillis = 5_000) {
                ShadowLooper.idleMainLooper()
                chatSessions.floatingChats.value
                    .singleOrNull()
                    ?.text == "First chunk"
            }
            compose.waitForIdle()
            compose.onNodeWithText("Thinking...").assertDoesNotExist()

            chunks.trySend(" + second chunk")
            compose.runOnIdle {
                ShadowLooper.idleMainLooper(50L, TimeUnit.MILLISECONDS)
            }
            compose.waitUntil(timeoutMillis = 5_000) {
                ShadowLooper.idleMainLooper(50L, TimeUnit.MILLISECONDS)
                chatSessions.floatingChats.value
                    .singleOrNull()
                    ?.text == "First chunk + second chunk"
            }
            compose.waitForIdle()
            assertEquals(baselineHostBox, hostBoxRecompositions)
            assertEquals(baselineNavContent, navDisplayContentRecompositions)

            compose.runOnIdle {
                homeViewModel.setSearchQuery("plan")
                homeViewModel.setMode(HomeMode.Agent)
            }
            compose.waitForIdle()
            assertEquals(baselineHostBox, hostBoxRecompositions)
            assertEquals(baselineNavContent, navDisplayContentRecompositions)

            runBlocking { repo.rename(uuid, "Updated weekly plan") }
            compose.waitUntil(timeoutMillis = 5_000) {
                compose.onAllNodesWithText("Updated weekly plan").fetchSemanticsNodes().isNotEmpty()
            }
            compose.waitForIdle()
            compose.onNodeWithText("Updated weekly plan").assertIsDisplayed()
            assertEquals(baselineHostBox, hostBoxRecompositions)
            assertEquals(baselineNavContent, navDisplayContentRecompositions)
        } finally {
            chunks.close()
            compose.runOnIdle { chatSessions.stop(chatId) }
            sessionsStore.clear()
        }
    }
}
