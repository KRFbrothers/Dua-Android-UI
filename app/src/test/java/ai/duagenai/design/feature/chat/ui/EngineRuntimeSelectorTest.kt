package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.core.common.AGENT_CHAT_ID
import ai.duagenai.design.core.data.ChatTranscriptStore
import ai.duagenai.design.core.data.RemoteChatDataSource
import ai.duagenai.design.core.data.SettingsStore
import ai.duagenai.design.core.model.EngineRuntime
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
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

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class EngineRuntimeSelectorTest {
    private val dispatcher = StandardTestDispatcher()
    private val strings =
        ChatStrings(
            timeout = "timeout",
            emptyReply = "empty",
            interrupted = "interrupted",
            replyFailed = "failed",
            defaultConversationTitle = "New chat",
        )

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun makeViewModel(
        savedState: SavedStateHandle = SavedStateHandle(),
        chatId: String = AGENT_CHAT_ID,
    ): ChatViewModel =
        ChatViewModel(
            args = ChatArgs(chatId = chatId, chatTitle = "Dua Gen AI"),
            transcriptStore = ChatTranscriptStore(),
            strings = strings,
            savedState = savedState,
            ioDispatcher = dispatcher,
            sessionToken = { null },
            fetchRemoteSkills = { emptyList() },
        )

    @Test
    fun `EngineRuntime maps cleanly to backend api values`() {
        assertEquals(
            listOf("auto", "langgraph", "mastra", "maf"),
            EngineRuntime.entries.map { it.apiValue },
        )
        assertEquals(EngineRuntime.AUTO, EngineRuntime.fromApiValue(null))
        assertEquals(EngineRuntime.AUTO, EngineRuntime.fromApiValue(""))
        assertEquals(EngineRuntime.AUTO, EngineRuntime.fromApiValue("unknown"))
        assertEquals(EngineRuntime.AUTO, EngineRuntime.fromApiValue("auto"))
        assertEquals(EngineRuntime.LANGGRAPH, EngineRuntime.fromApiValue("  LangGraph "))
        assertEquals(EngineRuntime.MASTRA, EngineRuntime.fromApiValue("MASTRA"))
        assertEquals(EngineRuntime.MAF, EngineRuntime.fromApiValue("maf"))
    }

    @Test
    fun `buildChatPayload includes runtimeHint for valid engine turns`() {
        val source = RemoteChatDataSource()
        EngineRuntime.entries.forEach { runtime ->
            val payload =
                source.buildChatPayload(
                    chatId = AGENT_CHAT_ID,
                    text = "hello",
                    skills = emptySet(),
                    history = emptyList(),
                    stream = true,
                    conversationId = null,
                    runtimeHint = runtime.apiValue,
                )
            if (runtime == EngineRuntime.AUTO) {
                // Any hint switches the reply to Unified SSE v1, so Auto must send none.
                assertFalse(payload.has("runtimeHint"))
            } else {
                assertEquals(runtime.apiValue, payload.getString("runtimeHint"))
            }
        }

        val normalized =
            source.buildChatPayload(
                chatId = AGENT_CHAT_ID,
                text = "hello",
                skills = emptySet(),
                history = emptyList(),
                stream = true,
                conversationId = null,
                runtimeHint = "  Mastra ",
            )
        assertEquals("mastra", normalized.getString("runtimeHint"))

        val invalid =
            source.buildChatPayload(
                chatId = AGENT_CHAT_ID,
                text = "hello",
                skills = emptySet(),
                history = emptyList(),
                stream = true,
                conversationId = null,
                runtimeHint = "bogus",
            )
        assertFalse(invalid.has("runtimeHint"))

        val nonEngine =
            source.buildChatPayload(
                chatId = "chat_plain",
                text = "hello",
                skills = emptySet(),
                history = emptyList(),
                stream = true,
                conversationId = null,
                runtimeHint = "langgraph",
            )
        assertFalse(nonEngine.has("runtimeHint"))

        val viaApi =
            source.buildChatPayload(
                chatId = AGENT_CHAT_ID,
                text = "hello",
                skills = emptySet(),
                history = emptyList(),
                stream = true,
                conversationId = null,
                viaApi = true,
                runtimeHint = "maf",
            )
        assertFalse(viaApi.has("runtimeHint"))
    }

    @Test
    fun `per-chat engine override beats agent default and resets cleanly`() {
        val saved = SavedStateHandle()
        val vm = makeViewModel(savedState = saved)

        // Default untouched state inherits AUTO.
        assertNull(vm.uiState.value.selectedEngineRuntime)
        assertEquals(EngineRuntime.AUTO, vm.uiState.value.effectiveEngineRuntime)

        // Setting agent default flows through when no per-chat override exists.
        vm.setAgentDefaultEngineRuntime(EngineRuntime.LANGGRAPH)
        assertNull(vm.uiState.value.selectedEngineRuntime)
        assertEquals(EngineRuntime.LANGGRAPH, vm.uiState.value.effectiveEngineRuntime)

        // Picking a per-chat override takes precedence over the agent default.
        vm.selectEngineRuntime(EngineRuntime.MAF)
        assertEquals(EngineRuntime.MAF, vm.uiState.value.selectedEngineRuntime)
        assertEquals(EngineRuntime.MAF, vm.uiState.value.effectiveEngineRuntime)
        assertEquals("maf", saved.get<String>("chat_engine_runtime"))

        // Updating the agent default does not clobber the active per-chat override.
        vm.setAgentDefaultEngineRuntime(EngineRuntime.MASTRA)
        assertEquals(EngineRuntime.MAF, vm.uiState.value.effectiveEngineRuntime)

        // Explicit AUTO override still overrides a non-AUTO agent default.
        vm.selectEngineRuntime(EngineRuntime.AUTO)
        assertEquals(EngineRuntime.AUTO, vm.uiState.value.effectiveEngineRuntime)

        // Clearing the override falls back to the agent default.
        vm.selectEngineRuntime(null)
        assertNull(vm.uiState.value.selectedEngineRuntime)
        assertNull(saved.get<String>("chat_engine_runtime"))
        assertEquals(EngineRuntime.MASTRA, vm.uiState.value.effectiveEngineRuntime)
    }

    @Test
    fun `SavedStateHandle restores valid override and ignores invalid values`() {
        val restored = makeViewModel(savedState = SavedStateHandle(mapOf("chat_engine_runtime" to "mastra")))
        restored.setAgentDefaultEngineRuntime(EngineRuntime.LANGGRAPH)
        assertEquals(EngineRuntime.MASTRA, restored.uiState.value.selectedEngineRuntime)
        assertEquals(EngineRuntime.MASTRA, restored.uiState.value.effectiveEngineRuntime)

        val invalid = makeViewModel(savedState = SavedStateHandle(mapOf("chat_engine_runtime" to "invalid")))
        invalid.setAgentDefaultEngineRuntime(EngineRuntime.LANGGRAPH)
        assertNull(invalid.uiState.value.selectedEngineRuntime)
        assertEquals(EngineRuntime.LANGGRAPH, invalid.uiState.value.effectiveEngineRuntime)
    }

    @Test
    fun `SettingsStore encodes and decodes non-AUTO agent defaults`() {
        val encoded =
            SettingsStore.encodeAgentEngineRuntimes(
                mapOf(
                    "dua-ai" to EngineRuntime.LANGGRAPH,
                    "agent_1" to EngineRuntime.MASTRA,
                    "agent_2" to EngineRuntime.AUTO,
                    "   " to EngineRuntime.MAF,
                    "bad=id" to EngineRuntime.MAF,
                    "bad\nid" to EngineRuntime.MAF,
                ),
            )
        assertEquals(setOf("dua-ai=langgraph", "agent_1=mastra"), encoded)

        val decoded =
            SettingsStore.decodeAgentEngineRuntimes(
                encoded + setOf("agent_3=auto", "agent_4=unknown", "missing_sep", "=maf", "agent_5="),
            )
        assertEquals(
            mapOf(
                "dua-ai" to EngineRuntime.LANGGRAPH,
                "agent_1" to EngineRuntime.MASTRA,
            ),
            decoded,
        )
        assertTrue(SettingsStore.decodeAgentEngineRuntimes(emptySet()).isEmpty())
    }
}
