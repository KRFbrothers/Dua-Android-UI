package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.core.common.AGENT_CHAT_ID
import ai.duagenai.design.core.data.ChatDataSource
import ai.duagenai.design.core.data.ChatReplyException
import ai.duagenai.design.core.data.ChatTranscriptStore
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.SavedMessage
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.network.LocalIsOnline
import ai.duagenai.design.core.ui.FailureCategory
import androidx.activity.ComponentActivity
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.IOException
import java.net.SocketTimeoutException

/**
 * Verifies Batch 2 structured chat failure causes, mid-stream error surfacing after
 * `streamedAny == true`, and explicit user-initiated recovery actions (Retry, Edit prompt, Sign in).
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class ChatFailureRecoveryTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val dispatcher = StandardTestDispatcher()
    private val viewModelStore = ViewModelStore()
    private val strings =
        ChatStrings(
            timeout = "The reply took too long. Tap Retry.",
            emptyReply = "Dua sent an empty reply. Tap Retry.",
            interrupted =
                "The reply stopped before it finished due to a connection interruption. " +
                    "Tap Retry or edit your prompt.",
            replyFailed =
                "Dua could not finish this reply due to a connection or server error. " +
                    "Tap Retry or edit your prompt.",
            defaultConversationTitle = "New chat",
            signInRequired = "Sign in from Settings to send messages.",
        )

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
        Dispatchers.resetMain()
    }

    @Test
    fun resolveChatReplyFailureClassifiesGenericAndMidStreamExceptionsWithoutLeakingRawText() {
        val midStreamIo =
            resolveChatReplyFailure(
                error = IOException("socket reset token=secret"),
                streamedAny = true,
                strings = strings,
            )
        assertEquals(FailureCategory.Offline, midStreamIo.cause.category)
        assertEquals(strings.interrupted, midStreamIo.message)
        assertTrue(midStreamIo.cause.retryable)

        val midStreamUnknown =
            resolveChatReplyFailure(
                error = IllegalStateException("internal stack token=abc"),
                streamedAny = true,
                strings = strings,
            )
        assertEquals(FailureCategory.Unknown, midStreamUnknown.cause.category)
        assertEquals(strings.interrupted, midStreamUnknown.message)
        assertFalse(midStreamUnknown.message.contains("token=abc"))
        assertTrue(midStreamUnknown.cause.retryable)

        val timeout =
            resolveChatReplyFailure(
                error = SocketTimeoutException("read timed out"),
                streamedAny = true,
                strings = strings,
            )
        assertEquals(FailureCategory.Timeout, timeout.cause.category)
        assertEquals(strings.timeout, timeout.message)
        assertTrue(timeout.cause.retryable)

        val auth =
            resolveChatReplyFailure(
                error = SecurityException("bearer rejected"),
                streamedAny = false,
                strings = strings,
            )
        assertEquals(FailureCategory.Auth, auth.cause.category)
        assertEquals(strings.signInRequired, auth.message)
        assertFalse(auth.cause.retryable)

        val apiAuth =
            resolveChatReplyFailure(
                error = ApiError.forStatus(401, "Chat"),
                streamedAny = true,
                strings = strings,
            )
        assertEquals(FailureCategory.Auth, apiAuth.cause.category)
        assertFalse(apiAuth.cause.retryable)

        val interrupted =
            resolveChatReplyFailure(
                error = ChatReplyException(ChatReplyException.Reason.INTERRUPTED),
                streamedAny = true,
                strings = strings,
            )
        assertEquals(strings.interrupted, interrupted.message)
        assertTrue(interrupted.cause.retryable)
    }

    @Test
    fun midStreamGenericExceptionPreservesPartialTextAndRequiresExplicitRetry() =
        runTest(dispatcher) {
            var calls = 0
            val source =
                object : ChatDataSource {
                    override suspend fun sendMessage(
                        chatId: String,
                        text: String,
                        skills: Set<String>,
                        history: List<SavedMessage>,
                    ): String = error("unused")

                    override suspend fun streamMessage(
                        chatId: String,
                        text: String,
                        skills: Set<String>,
                        history: List<SavedMessage>,
                        onChunk: (agentId: String?, agentName: String?, delta: String) -> Unit,
                        onAgentDone: (agentId: String?, agentName: String?) -> Unit,
                    ): String {
                        calls += 1
                        if (calls == 1) {
                            onChunk(null, null, "Partial answer ")
                            throw IOException("connection dropped mid-stream")
                        }
                        onChunk(null, null, "Full recovered answer")
                        onAgentDone(null, null)
                        return "Full recovered answer"
                    }
                }
            val factory =
                viewModelFactory {
                    initializer {
                        ChatViewModel(
                            args = ChatArgs(chatId = AGENT_CHAT_ID, chatTitle = "Dua"),
                            transcriptStore = ChatTranscriptStore(),
                            strings = strings,
                            chatDataSource = source,
                            ioDispatcher = dispatcher,
                            sessionToken = { "token" },
                            fetchRemoteSkills = { emptyList() },
                        )
                    }
                }
            val vm = ViewModelProvider(viewModelStore, factory)["mid-stream-vm", ChatViewModel::class.java]

            vm.send("Summarize my week", emptySet())
            advanceUntilIdle()

            val failed = vm.uiState.value
            assertFalse(failed.isStreaming)
            assertEquals(1, calls)
            assertEquals(strings.interrupted, failed.errorMessage)
            assertEquals("Summarize my week", failed.failedPrompt)
            assertEquals("Partial answer ", failed.messages.last().text)

            // Explicit user-initiated retry recovers without duplicating the user bubble.
            vm.retryLastFailed(emptySet())
            advanceUntilIdle()

            val recovered = vm.uiState.value
            assertEquals(2, calls)
            assertNull(recovered.errorMessage)
            assertNull(recovered.failedPrompt)
            assertEquals("Full recovered answer", recovered.messages.last().text)
            assertEquals(1, recovered.messages.count { it.who == SavedMessage.USER })
        }

    @Test
    fun failedSendShowsErrorBannerWithRetryAndEditPromptWithoutAutoSending() {
        val draftState = TextFieldState()
        var retryClicks = 0
        var sendClicks = 0
        val userMsg = SavedMessage(SavedMessage.USER, "Draft my standup update", "10:00")
        val state =
            ChatUiState(
                chatId = AGENT_CHAT_ID,
                chatTitle = "Dua",
                messages = listOf(userMsg),
                errorMessage = "The reply took too long. Tap Retry.",
                failedPrompt = "Draft my standup update",
            )

        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                CompositionLocalProvider(LocalIsOnline provides true) {
                    ChatScreen(
                        uiState = state,
                        draftState = draftState,
                        snackbarHostState = SnackbarHostState(),
                        onSend = { sendClicks += 1 },
                        onRetry = { retryClicks += 1 },
                    )
                }
            }
        }
        compose.waitForIdle()

        compose.onNodeWithTag("chat_error_banner").assertIsDisplayed()
        compose.onNodeWithText("Message not sent", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("The reply took too long. Tap Retry.", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithTag("chat_error_retry").assertIsDisplayed()
        compose.onNodeWithTag("chat_error_edit_prompt").assertIsDisplayed()

        compose.onNodeWithTag("chat_error_edit_prompt").performClick()
        compose.waitForIdle()
        assertEquals("Draft my standup update", draftState.text.toString())
        assertEquals(0, sendClicks)
        assertEquals(0, retryClicks)

        compose.onNodeWithTag("chat_error_retry").performClick()
        compose.waitForIdle()
        assertEquals(1, retryClicks)
    }

    @Test
    fun interruptedMidStreamReplyShowsInterruptedNoticeAndRecoveryWithoutMarkingUserBubbleUnsent() {
        val draftState = TextFieldState()
        val userMsg = SavedMessage(SavedMessage.USER, "Explain the roadmap", "10:00")
        val partialReply = SavedMessage(SavedMessage.AGENT, "Here is phase one...", "10:01")
        val state =
            ChatUiState(
                chatId = AGENT_CHAT_ID,
                chatTitle = "Dua",
                messages = listOf(userMsg, partialReply),
                errorMessage = strings.interrupted,
                failedPrompt = "Explain the roadmap",
            )

        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                CompositionLocalProvider(LocalIsOnline provides true) {
                    ChatScreen(
                        uiState = state,
                        draftState = draftState,
                        snackbarHostState = SnackbarHostState(),
                    )
                }
            }
        }
        compose.waitForIdle()

        compose.onNodeWithTag("chat_error_banner").assertIsDisplayed()
        compose.onNodeWithText("Reply interrupted", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithTag("chat_error_retry").assertIsDisplayed()
        compose.onNodeWithTag("chat_error_edit_prompt").assertIsDisplayed()
        assertEquals(
            0,
            compose.onAllNodesWithTag("chat_retry_failed", useUnmergedTree = true).fetchSemanticsNodes().size,
        )
    }

    @Test
    fun authFailureShowsSignInAndEditPromptInsteadOfRetry() {
        val draftState = TextFieldState()
        var signInClicks = 0
        val userMsg = SavedMessage(SavedMessage.USER, "Check my calendar", "10:00")
        val state =
            ChatUiState(
                chatId = AGENT_CHAT_ID,
                chatTitle = "Dua",
                messages = listOf(userMsg),
                errorMessage = "Sign in from Settings to send messages.",
                failedPrompt = null,
            )

        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                CompositionLocalProvider(LocalIsOnline provides true) {
                    ChatScreen(
                        uiState = state,
                        draftState = draftState,
                        snackbarHostState = SnackbarHostState(),
                        onSignIn = { signInClicks += 1 },
                    )
                }
            }
        }
        compose.waitForIdle()

        compose.onNodeWithTag("chat_error_banner").assertIsDisplayed()
        compose.onNodeWithTag("chat_error_reconnect").assertIsDisplayed()
        compose.onNodeWithTag("chat_error_edit_prompt").assertIsDisplayed()
        assertEquals(
            0,
            compose.onAllNodesWithTag("chat_error_retry", useUnmergedTree = true).fetchSemanticsNodes().size,
        )

        compose.onNodeWithTag("chat_error_reconnect").performClick()
        compose.waitForIdle()
        assertEquals(1, signInClicks)
    }
}
