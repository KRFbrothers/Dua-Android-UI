package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.SavedMessage
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class ChatMessageRowRecompositionTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun historicalRowsDoNotRecomposeDuringStreamingTokenFlushes() {
        compose.mainClock.autoAdvance = false
        try {
            val histUser =
                SavedMessage(
                    who = SavedMessage.USER,
                    text = "Summarize the quarterly report",
                    time = "09:58",
                    localId = "hist-user-1",
                )
            val histAgent =
                SavedMessage(
                    who = SavedMessage.AGENT,
                    text = "Here is the summary from last quarter.",
                    time = "09:59",
                    serverId = "srv-agent-1",
                    localId = "hist-agent-2",
                )
            val tailBase =
                SavedMessage(
                    who = SavedMessage.AGENT,
                    text = "Streaming chunk 0",
                    time = "10:00",
                    localId = "tail-agent-3",
                )
            var uiState by mutableStateOf(
                ChatUiState(
                    chatId = "dua-recomp-stream",
                    chatTitle = "Dua AI",
                    messages = listOf(histUser, histAgent, tailBase),
                    isStreaming = true,
                    liveThinking = "Thinking step 0",
                    isOfficialAgent = true,
                ),
            )
            val counts = mutableMapOf<String, Int>()
            val draftState = TextFieldState()
            val snackbarHostState = SnackbarHostState()

            compose.setContent {
                DuaGenAITheme(darkTheme = false) {
                    CompositionLocalProvider(
                        LocalChatMessageRowObserver provides { localId ->
                            counts[localId] = (counts[localId] ?: 0) + 1
                        },
                    ) {
                        ChatScreen(
                            uiState = uiState,
                            draftState = draftState,
                            snackbarHostState = snackbarHostState,
                            onRateFeedback = { _, _ -> },
                            onRegenerateMessage = {},
                            onRetry = {},
                        )
                    }
                }
            }

            compose.mainClock.advanceTimeByFrame()
            compose.mainClock.advanceTimeBy(100L)

            assertEquals(1, counts[histUser.localId])
            assertEquals(1, counts[histAgent.localId])
            assertEquals(1, counts[tailBase.localId])

            repeat(5) { step ->
                val chunkIndex = step + 1
                compose.runOnUiThread {
                    uiState =
                        uiState.copy(
                            messages =
                                listOf(
                                    histUser,
                                    histAgent,
                                    tailBase.copy(text = "Streaming chunk $chunkIndex"),
                                ),
                            liveThinking = "Thinking step $chunkIndex",
                        )
                }
                compose.mainClock.advanceTimeBy(40L)
            }

            assertEquals(1, counts[histUser.localId])
            assertEquals(1, counts[histAgent.localId])
            assertEquals(6, counts[tailBase.localId])
            assertTrue(
                compose
                    .onAllNodes(hasText("Streaming chunk 5", substring = true), useUnmergedTree = true)
                    .fetchSemanticsNodes()
                    .isNotEmpty(),
            )
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }

    @Test
    fun voiceNoteControllerIsStableAndRecordingTicksDoNotRecomposeHistoricalRows() {
        compose.mainClock.autoAdvance = false
        try {
            val histUser =
                SavedMessage(
                    who = SavedMessage.USER,
                    text = "Voice note message",
                    time = "09:58",
                    audioPath = "/tmp/voice-1.m4a",
                    localId = "voice-hist-1",
                )
            val histAgent =
                SavedMessage(
                    who = SavedMessage.AGENT,
                    text = "Got your note.",
                    time = "09:59",
                    localId = "voice-hist-2",
                )
            val counts = mutableMapOf<String, Int>()
            val observedControllers = mutableListOf<ChatVoiceNoteController>()
            var parentTick by mutableIntStateOf(0)

            compose.setContent {
                DuaGenAITheme(darkTheme = false) {
                    val voiceNote = rememberChatVoiceNoteController(onShowSnackbar = {})
                    observedControllers.add(voiceNote)
                    val rowActions =
                        remember(voiceNote) {
                            ChatMessageRowActions(
                                onToggleSelected = {},
                                onOpenActions = {},
                                onRateFeedback = { _, _ -> },
                                onRegenerate = {},
                                onCopyMessage = {},
                                onToggleAudio = { path -> voiceNote.toggleAudio(path) { null } },
                                onTranscribeAudio = {},
                                onRetry = {},
                            )
                        }
                    // Force parent recompositions when parentTick changes to prove controller identity stays stable.
                    val ignoredTick = parentTick
                    CompositionLocalProvider(
                        LocalChatMessageRowObserver provides { localId ->
                            counts[localId] = (counts[localId] ?: 0) + 1
                        },
                    ) {
                        Column {
                            if (voiceNote.recordingVoiceNote) {
                                VoiceNoteRecorderBar(
                                    seconds = voiceNote.recordingSeconds + (ignoredTick * 0),
                                    uploading = false,
                                    sendEnabled = true,
                                    readyToSend = false,
                                    onCancel = voiceNote.cancelRecording,
                                    onSend = {},
                                )
                            }
                            ChatMessageRow(
                                msg = histUser,
                                state =
                                    ChatMessageRowState(
                                        index = 0,
                                        isLatest = false,
                                        isStreamingLatest = false,
                                        isSearchMatch = false,
                                        selectionActive = false,
                                        isSelected = false,
                                        showHeader = false,
                                        senderTitle = "Dua AI",
                                        showRetry = false,
                                        feedbackRating = null,
                                        feedbackBusy = false,
                                        isPlayingAudio = voiceNote.playingAudioPath == histUser.audioPath,
                                        audioTranscript = null,
                                        transcribingAudio = false,
                                    ),
                                actions = rowActions,
                            )
                            ChatMessageRow(
                                msg = histAgent,
                                state =
                                    ChatMessageRowState(
                                        index = 1,
                                        isLatest = true,
                                        isStreamingLatest = false,
                                        isSearchMatch = false,
                                        selectionActive = false,
                                        isSelected = false,
                                        showHeader = true,
                                        senderTitle = "Dua AI",
                                        showRetry = false,
                                        feedbackRating = null,
                                        feedbackBusy = false,
                                        isPlayingAudio = false,
                                        audioTranscript = null,
                                        transcribingAudio = false,
                                    ),
                                actions = rowActions,
                            )
                        }
                    }
                }
            }

            compose.mainClock.advanceTimeByFrame()
            assertEquals(1, counts[histUser.localId])
            assertEquals(1, counts[histAgent.localId])
            assertEquals(1, observedControllers.size)

            val initialController = observedControllers.first()
            Snapshot.withMutableSnapshot {
                initialController.recordingVoiceNote = true
            }
            compose.mainClock.advanceTimeByFrame()

            // Advance three 1 Hz recording ticks plus explicit parent recompositions.
            repeat(3) {
                compose.mainClock.advanceTimeBy(1_000L)
                Snapshot.withMutableSnapshot {
                    parentTick += 1
                }
                compose.mainClock.advanceTimeByFrame()
            }

            assertTrue(
                "Expected recordingSeconds to advance across 1 Hz ticks, was ${initialController.recordingSeconds}",
                initialController.recordingSeconds >= 3,
            )
            assertTrue("Expected multiple parent compositions", observedControllers.size > 1)
            observedControllers.forEach { observed ->
                assertSame(initialController, observed)
            }
            assertEquals(1, counts[histUser.localId])
            assertEquals(1, counts[histAgent.localId])
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }

    @Test
    fun retryActionStillTriggersOnFailedUserBubbleWithoutRecomposingOtherRows() {
        val olderAgent =
            SavedMessage(
                who = SavedMessage.AGENT,
                text = "Previous reply",
                time = "09:59",
                localId = "retry-agent-1",
            )
        val failedUser =
            SavedMessage(
                who = SavedMessage.USER,
                text = "Failed prompt",
                time = "10:00",
                localId = "retry-user-2",
            )
        var retryClicks = 0
        val counts = mutableMapOf<String, Int>()
        var uiState by mutableStateOf(
            ChatUiState(
                chatId = "dua-retry-recomp",
                chatTitle = "Dua AI",
                messages = listOf(olderAgent, failedUser),
                errorMessage = "Network error",
                failedPrompt = "Failed prompt",
            ),
        )

        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                CompositionLocalProvider(
                    LocalChatMessageRowObserver provides { localId ->
                        counts[localId] = (counts[localId] ?: 0) + 1
                    },
                ) {
                    ChatScreen(
                        uiState = uiState,
                        draftState = TextFieldState(),
                        snackbarHostState = SnackbarHostState(),
                        onRetry = { retryClicks += 1 },
                    )
                }
            }
        }

        compose.waitForIdle()
        assertEquals(1, counts[olderAgent.localId])
        assertEquals(1, counts[failedUser.localId])

        compose.onNode(hasTestTag("chat_retry_failed"), useUnmergedTree = true).performClick()
        compose.waitForIdle()
        assertEquals(1, retryClicks)

        // Clearing the error only updates the failed user row, leaving the earlier agent row untouched.
        compose.runOnIdle {
            uiState = uiState.copy(errorMessage = null, failedPrompt = null)
        }
        compose.waitForIdle()
        assertEquals(1, counts[olderAgent.localId])
        assertEquals(2, counts[failedUser.localId])
    }

    @Test
    fun decoupledStreamingMessageUpdatesDoNotRecomposeCommittedRowsAndCommitCleanly() {
        compose.mainClock.autoAdvance = false
        try {
            val histUser =
                SavedMessage(
                    who = SavedMessage.USER,
                    text = "Analyze the architecture",
                    time = "09:58",
                    localId = "decoupled-user-1",
                )
            val histAgent =
                SavedMessage(
                    who = SavedMessage.AGENT,
                    text = "Here is the prior analysis.",
                    time = "09:59",
                    serverId = "srv-decoupled-1",
                    localId = "decoupled-agent-2",
                )
            val committedHistory = listOf(histUser, histAgent)
            val draftBase =
                SavedMessage(
                    who = SavedMessage.AGENT,
                    text = "Draft chunk 0",
                    time = "10:00",
                    localId = "decoupled-draft-3",
                )
            var uiState by mutableStateOf(
                ChatUiState(
                    chatId = "dua-decoupled-stream",
                    chatTitle = "Dua AI",
                    messages = committedHistory,
                    streamingMessage = draftBase,
                    isStreaming = true,
                    isOfficialAgent = true,
                ),
            )
            val counts = mutableMapOf<String, Int>()
            val draftState = TextFieldState()
            val snackbarHostState = SnackbarHostState()

            compose.setContent {
                DuaGenAITheme(darkTheme = false) {
                    CompositionLocalProvider(
                        LocalChatMessageRowObserver provides { localId ->
                            counts[localId] = (counts[localId] ?: 0) + 1
                        },
                    ) {
                        ChatScreen(
                            uiState = uiState,
                            draftState = draftState,
                            snackbarHostState = snackbarHostState,
                        )
                    }
                }
            }

            compose.mainClock.advanceTimeByFrame()
            compose.mainClock.advanceTimeBy(100L)

            assertEquals(1, counts[histUser.localId])
            assertEquals(1, counts[histAgent.localId])
            assertEquals(1, counts[draftBase.localId])

            repeat(5) { step ->
                val chunkIndex = step + 1
                compose.runOnUiThread {
                    uiState =
                        uiState.copy(
                            streamingMessage = draftBase.copy(text = "Draft chunk $chunkIndex"),
                        )
                }
                compose.mainClock.advanceTimeBy(40L)
            }

            assertEquals(1, counts[histUser.localId])
            assertEquals(1, counts[histAgent.localId])
            assertEquals(6, counts[draftBase.localId])
            assertTrue(
                compose
                    .onAllNodes(hasText("Draft chunk 5", substring = true), useUnmergedTree = true)
                    .fetchSemanticsNodes()
                    .isNotEmpty(),
            )

            // Commit the streaming draft into messages and clear streamingMessage.
            val committedFinal = draftBase.copy(text = "Draft chunk 5")
            compose.runOnUiThread {
                uiState =
                    uiState.copy(
                        messages = committedHistory + committedFinal,
                        streamingMessage = null,
                        isStreaming = false,
                    )
            }
            compose.mainClock.advanceTimeByFrame()
            compose.mainClock.advanceTimeBy(100L)

            assertTrue(
                compose
                    .onAllNodes(hasText("Draft chunk 5", substring = true), useUnmergedTree = true)
                    .fetchSemanticsNodes()
                    .isNotEmpty(),
            )
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }
}
