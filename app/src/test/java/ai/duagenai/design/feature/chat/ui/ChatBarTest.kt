package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.auth.CAMERA_CAPTURE_DIR
import ai.duagenai.design.core.common.AudioNotePlayer
import ai.duagenai.design.core.common.AudioNoteRecorder
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalGlassSource
import ai.duagenai.design.core.model.AgentItem
import ai.duagenai.design.core.model.MemoryItem
import ai.duagenai.design.core.model.Message
import ai.duagenai.design.core.ui.ChatBar
import android.Manifest
import android.content.Context
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.placeCursorAtEnd
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.input.ImeAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.CoroutineContext
import kotlin.math.sqrt

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class ChatBarTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun imeSendAction_sendsMessageAfterTypingIntoInitiallyEmptyChatBar() {
        var sentText: String? = null
        compose.setContent {
            val state = rememberTextFieldState("")
            DuaGenAITheme(darkTheme = false) {
                ChatBar(
                    state = state,
                    onSend = { sentText = state.text.toString() },
                )
            }
        }

        val field = compose.onNode(hasSetTextAction())
        field.performTextInput("Hello Dua")
        compose.waitForIdle()
        field.performImeAction()
        compose.waitForIdle()

        assertEquals("Hello Dua", sentText)
    }

    @Test
    fun stringOverload_propagatesClearAndExternalResetAndLatestOnSend() {
        var text by mutableStateOf("")
        var lastSent = ""
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ChatBar(
                    value = text,
                    onValueChange = { text = it },
                    onSend = {
                        lastSent = text
                        text = ""
                    },
                )
            }
        }

        val field = compose.onNode(hasSetTextAction())
        field.performTextInput("Draft")
        compose.waitForIdle()
        assertEquals("Draft", text)

        field.performTextClearance()
        compose.waitForIdle()
        assertEquals("", text)

        field.performTextInput("Second message")
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Send message").performClick()
        compose.waitForIdle()

        assertEquals("Second message", lastSent)
        assertEquals("", text)
    }

    /** A draft of several lines grows upwards: Send stays at the bottom of the capsule. */
    @Test
    fun sendStaysAtTheBottomOfATallDraft() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) { ChatBar(state = rememberTextFieldState("1\n2\n3\n4")) }
        }
        compose.waitForIdle()
        val capsule = compose.onNodeWithTag("chat_bar_capsule", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val send = compose.onNodeWithContentDescription("Send message").getUnclippedBoundsInRoot()
        assertTrue((capsule.bottom - capsule.top).value > 80f)
        assertEquals(4f, (capsule.bottom - send.bottom).value, 0.5f)
    }

    @Test
    fun tappingUpperCapsuleArea_focusesTextFieldWithoutTriggeringPhantomButtons() {
        var attachCount = 0
        var dictateCount = 0
        var voiceCount = 0
        compose.setContent {
            val state = rememberTextFieldState("")
            DuaGenAITheme(darkTheme = false) {
                ChatBar(
                    state = state,
                    placeholder = "Message David Park\u2026",
                    onAttachClick = { attachCount++ },
                    onDictateClick = { dictateCount++ },
                    onVoiceMessageClick = { voiceCount++ },
                )
            }
        }

        val fieldNode = compose.onNode(hasSetTextAction())
        val bounds = fieldNode.fetchSemanticsNode().boundsInRoot
        // Tap near the top edge of the text field box (inside the capsule)
        fieldNode.performTouchInput {
            click(Offset(bounds.width * 0.5f, 4f))
        }
        compose.waitForIdle()

        fieldNode.assertIsFocused()
        assertEquals(0, attachCount)
        assertEquals(0, dictateCount)
        assertEquals(0, voiceCount)
    }

    @Test
    fun placeholder_displaysCallerPlaceholderVisiblyWithNonZeroBounds() {
        compose.setContent {
            val state = rememberTextFieldState("")
            DuaGenAITheme(darkTheme = false) {
                ChatBar(
                    state = state,
                    placeholder = "Message David Park\u2026",
                )
            }
        }

        val node = compose.onNodeWithText("Message David Park\u2026")
        val bounds = node.fetchSemanticsNode().boundsInRoot
        assertTrue("Placeholder width must be visible", bounds.width > 0f)
        assertTrue("Placeholder height must be visible", bounds.height > 0f)
    }

    @Test
    fun multiLineText_expandsAndStillSendsViaButton() {
        var sentText: String? = null
        compose.setContent {
            val state = rememberTextFieldState("")
            DuaGenAITheme(darkTheme = false) {
                ChatBar(
                    state = state,
                    onSend = { sentText = state.text.toString() },
                )
            }
        }

        val field = compose.onNode(hasSetTextAction())
        field.performTextInput("First line\nSecond line\nThird line")
        compose.waitForIdle()

        compose.onNodeWithContentDescription("Send message").performClick()
        compose.waitForIdle()

        assertEquals("First line\nSecond line\nThird line", sentText)
    }

    @Test
    fun contextChipDismiss_hasMinimum48dpTouchTargetAndCallsCallback() {
        var dismissed: String? = null
        compose.setContent {
            val state = rememberTextFieldState("")
            DuaGenAITheme(darkTheme = false) {
                ChatBar(
                    state = state,
                    contextChips = listOf("Memory"),
                    onDismissChip = { dismissed = it },
                )
            }
        }

        val min = 48f * compose.density.density - 1f
        val close = compose.onNodeWithContentDescription("Remove Memory")
        val bounds = close.fetchSemanticsNode().boundsInRoot
        assertTrue("Dismiss touch width >= 48dp", bounds.width >= min)
        assertTrue("Dismiss touch height >= 48dp", bounds.height >= min)

        close.performClick()
        compose.waitForIdle()
        assertEquals("Memory", dismissed)
    }

    @Test
    fun attachmentChip_enablesSendEvenWhenTextFieldIsEmpty() {
        var sentCount = 0
        compose.setContent {
            val state = rememberTextFieldState("")
            DuaGenAITheme(darkTheme = false) {
                ChatBar(
                    state = state,
                    contextChips = listOf("report.md"),
                    onSend = { sentCount++ },
                )
            }
        }

        compose.onNodeWithContentDescription("Send message").performClick()
        compose.waitForIdle()
        assertEquals(1, sentCount)
    }

    @Test
    fun chatViewModel_addAttachmentMergesPromptAndClearsAfterSend() {
        val store =
            ai.duagenai.design.core.data
                .ChatTranscriptStore()
        val vm =
            ai.duagenai.design.feature.chat.ui.ChatViewModel(
                args =
                    ai.duagenai.design.feature.chat.ui.ChatArgs(
                        chatId = "chat_attachment_test",
                        chatTitle = "Attachment Test",
                    ),
                transcriptStore = store,
                strings =
                    ai.duagenai.design.feature.chat.ui.ChatStrings(
                        timeout = "timeout",
                        emptyReply = "empty",
                        interrupted = "interrupted",
                        replyFailed = "failed",
                        defaultConversationTitle = "Chat",
                    ),
                sessionToken = { null },
            )

        vm.addAttachment(
            ai.duagenai.design.feature.chat.ui.ChatAttachment(
                chipLabel = "notes.md",
                promptBlock = "[Attached file: notes.md (text/markdown, 18 B)]\n```\n# Release checklist\n```",
            ),
        )
        assertEquals(listOf("notes.md"), vm.uiState.value.contextChips)

        val sent = vm.send("Summarize this file", emptySet())
        assertTrue(sent)
        assertTrue(
            vm.uiState.value.contextChips
                .isEmpty(),
        )

        val recorded = store.threads.value["chat_attachment_test"].orEmpty()
        assertEquals(1, recorded.size)
        assertTrue(recorded.first().text.contains("[Attached file: notes.md"))
        assertTrue(recorded.first().text.contains("# Release checklist"))
        assertTrue(recorded.first().text.endsWith("Summarize this file"))
    }

    /** Dua-Duet composer: one row with `+`, Dictate and Voice; no Emoji. The Skills sparkle comes with text. */
    @Test
    fun duetRow_showsSkillsSparkleAndNoEmoji() {
        var skillsOpened = 0
        compose.setContent {
            val state = rememberTextFieldState("")
            DuaGenAITheme(darkTheme = false) {
                ChatBar(state = state, onSkillsClick = { skillsOpened++ })
            }
        }
        compose.waitForIdle()

        compose.onNodeWithContentDescription("Attach").assertExists()
        compose.onNodeWithContentDescription("Dictate").assertExists()
        compose.onNodeWithContentDescription("Voice message").assertExists()
        compose.onNode(hasSetTextAction()).performTextInput("Plan")
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Open skills").performClick()
        assertEquals(1, skillsOpened)
        assertEquals(0, compose.onAllNodesWithContentDescription("Emoji").fetchSemanticsNodes().size)
    }

    /** The mode and Prompts chips show only while there is text; an empty composer is the capsule alone. */
    @Test
    fun chipsShowOnlyWhileTheFieldHoldsText() {
        compose.setContent {
            val state = rememberTextFieldState("")
            DuaGenAITheme(darkTheme = false) {
                ChatBar(
                    state = state,
                    onSend = { state.edit { replace(0, length, "") } },
                    onSkillsClick = {},
                    onAgentModeClick = {},
                )
            }
        }

        fun chips() =
            listOf("Agent mode", "Open skills")
                .sumOf { compose.onAllNodesWithContentDescription(it).fetchSemanticsNodes().size }
        val field = compose.onNode(hasSetTextAction())
        compose.waitForIdle()
        assertEquals(0, chips())

        field.performTextInput("   ")
        compose.waitForIdle()
        assertEquals("spaces are not text", 0, chips())

        field.performTextInput("Plan")
        compose.waitForIdle()
        assertEquals(2, chips())

        field.performTextClearance()
        compose.waitForIdle()
        assertEquals(0, chips())

        field.performTextInput("Plan")
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Send message").performClick()
        compose.waitForIdle()
        assertEquals("sent", 0, chips())
    }

    @Test
    fun theStreamingLineStaysInsideTheCapsule() = assertStreamingLineInside(draft = "", dark = false)

    /** A taller capsule has rounder ends, so the line needs more room there. */
    @Test
    fun theStreamingLineStaysInsideATallCapsuleInDark() =
        assertStreamingLineInside(draft = List(9) { "line" }.joinToString("\n"), dark = true)

    private fun assertStreamingLineInside(
        draft: String,
        dark: Boolean,
    ) {
        // The line never stops moving, so the clock is stepped by hand.
        compose.mainClock.autoAdvance = false
        compose.setContent {
            DuaGenAITheme(darkTheme = dark) { ChatBar(state = rememberTextFieldState(draft), sending = true) }
        }
        compose.mainClock.advanceTimeBy(1_000)

        fun bounds(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true).getUnclippedBoundsInRoot()
        val capsule = bounds("chat_bar_capsule")
        val line = bounds("chat_bar_streaming_line")
        // How far the round end reaches in from the capsule's side, at the height of the line's top.
        val radius = minOf(capsule.right - capsule.left, capsule.bottom - capsule.top).value / 2
        val above = radius - (line.top - capsule.top).value
        val curve = radius - sqrt(radius * radius - above * above)
        assertTrue(line.top > capsule.top)
        assertTrue("left ${line.left - capsule.left}, curve $curve", (line.left - capsule.left).value > curve)
        assertTrue("right ${capsule.right - line.right}, curve $curve", (capsule.right - line.right).value > curve)
    }

    @Test
    fun underReducedMotion_streamingIndicatorIsStaticAndSettlesInsideCapsule() {
        android.provider.Settings.Global.putFloat(
            compose.activity.contentResolver,
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
            0f,
        )
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ChatBar(state = rememberTextFieldState(""), sending = true)
            }
        }
        // waitForIdle() succeeds only when the wavy infinite animation is replaced by a static bar.
        compose.waitForIdle()
        val capsule = compose.onNodeWithTag("chat_bar_capsule", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val line = compose.onNodeWithTag("chat_bar_streaming_line", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue(line.top > capsule.top)
        assertTrue(line.right > line.left)
        assertTrue(line.bottom > line.top)
    }

    @Test
    fun readChatAttachmentFromUri_readsTextFileAndFormatsMetadata() {
        val tempFile = java.io.File.createTempFile("dua_attach_", ".md", compose.activity.cacheDir)
        try {
            tempFile.writeText("Hello from attached markdown")
            val uri = android.net.Uri.fromFile(tempFile)
            val attachment =
                readChatAttachmentFromUri(
                    context = compose.activity,
                    uri = uri,
                    fallbackName = "fallback.md",
                )
            requireNotNull(attachment)
            assertEquals(tempFile.name, attachment.chipLabel)
            assertTrue(attachment.promptBlock.contains("[Attached file: ${tempFile.name}]"))
            assertTrue(attachment.promptBlock.contains("Hello from attached markdown"))
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun singleLineTyping_doesNotRecomposeChatBar_andNewlineTogglesMultiLine() {
        val state = TextFieldState("a")
        var chipReads = 0
        val countingChips =
            object : AbstractList<String>() {
                override val size: Int = 0

                override fun get(index: Int): String = throw IndexOutOfBoundsException()

                override fun isEmpty(): Boolean {
                    chipReads++
                    return true
                }
            }

        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ChatBar(
                    state = state,
                    contextChips = countingChips,
                )
            }
        }
        compose.waitForIdle()

        val field = compose.onNode(hasSetTextAction())

        fun currentImeAction(): ImeAction = field.fetchSemanticsNode().config[SemanticsProperties.ImeAction]

        val readsAfterInitial = chipReads
        assertTrue("ChatBar should have composed at least once", readsAfterInitial > 0)
        assertEquals(ImeAction.Send, currentImeAction())

        for (ch in listOf('b', 'c', 'd', 'e')) {
            state.edit { append(ch) }
            compose.waitForIdle()
        }
        assertEquals(
            "Routine single-line typing must not recompose ChatBar",
            readsAfterInitial,
            chipReads,
        )
        assertEquals(ImeAction.Send, currentImeAction())

        // Inserting a newline toggles isMultiLine and switches IME action to Default.
        state.edit { append("\nline 2") }
        compose.waitForIdle()
        val readsAfterNewline = chipReads
        assertTrue(
            "Inserting a newline should recompose ChatBar for multiline layout",
            readsAfterNewline > readsAfterInitial,
        )
        assertEquals(ImeAction.Default, currentImeAction())

        for (ch in listOf('!', '?')) {
            state.edit { append(ch) }
            compose.waitForIdle()
        }
        assertEquals(
            "Typing within an already multiline draft must not recompose ChatBar",
            readsAfterNewline,
            chipReads,
        )

        // Deleting the newline restores single-line Send IME action.
        state.edit { replace(0, length, "single again") }
        compose.waitForIdle()
        assertTrue("Removing the newline should recompose ChatBar back to single-line", chipReads > readsAfterNewline)
        assertEquals(ImeAction.Send, currentImeAction())
    }

    @Test
    fun chatScreenBottomBar_doesNotRecomposeOnRoutineTyping_andTogglesMentionPickerAtCap() {
        val draft = TextFieldState("h")
        var bottomBarReads = 0
        val countingMemories =
            object : AbstractList<MemoryItem>() {
                override val size: Int = 0

                override fun get(index: Int): MemoryItem = throw IndexOutOfBoundsException()

                override fun isEmpty(): Boolean {
                    bottomBarReads++
                    return true
                }
            }
        val uiState =
            ChatUiState(
                chatId = "dua-recomp-test",
                chatTitle = "Dua AI",
                isOfficialAgent = true,
                attachedMemories = countingMemories,
            )
        val plainGlass = HazeState(initialBlurEnabled = false)

        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                CompositionLocalProvider(LocalGlassSource provides plainGlass) {
                    ChatScreen(
                        uiState = uiState,
                        draftState = draft,
                        snackbarHostState = SnackbarHostState(),
                        mentionAgents = listOf(AgentItem(id = "writer", name = "Writer")),
                    )
                }
            }
        }
        compose.waitForIdle()

        val readsAfterInitial = bottomBarReads
        assertTrue("bottomBar should have composed at least once", readsAfterInitial > 0)

        for (text in listOf("he", "hel", "hell", "hello", "hello world")) {
            draft.edit {
                replace(0, length, text)
                placeCursorAtEnd()
            }
            compose.waitForIdle()
        }
        assertEquals(
            "Routine typing under the mention cap must not recompose ChatScreen bottomBar",
            readsAfterInitial,
            bottomBarReads,
        )

        draft.edit {
            replace(0, length, "hello @")
            placeCursorAtEnd()
        }
        compose.waitForIdle()
        compose.onNodeWithText("@Writer").assertExists()

        // Crossing the three-mention cap hides MentionSuggestions.
        val readsBeforeCap = bottomBarReads
        draft.edit {
            replace(0, length, "@writer @reviewer @planner @")
            placeCursorAtEnd()
        }
        compose.waitForIdle()
        val readsAtCap = bottomBarReads
        assertTrue("Crossing the three-mention cap should recompose bottomBar", readsAtCap > readsBeforeCap)
        assertEquals(0, compose.onAllNodesWithText("@Writer").fetchSemanticsNodes().size)

        // Dropping back below the cap shows MentionSuggestions again.
        draft.edit {
            replace(0, length, "@writer @reviewer @")
            placeCursorAtEnd()
        }
        compose.waitForIdle()
        assertTrue("Dropping below the three-mention cap should recompose bottomBar", bottomBarReads > readsAtCap)
        compose.onNodeWithText("@Writer").assertExists()
    }

    @Test
    fun imageThumbnailChip_rendersRoundedThumbnailWith48dpRemoveTarget_whileTextChipsStayText() {
        var dismissed: String? = null
        val thumb =
            android.graphics.Bitmap
                .createBitmap(16, 16, android.graphics.Bitmap.Config.ARGB_8888)
                .asImageBitmap()
        compose.setContent {
            val state = rememberTextFieldState("")
            DuaGenAITheme(darkTheme = false) {
                ChatBar(
                    state = state,
                    contextChips = listOf("photo.jpg", "report.pdf", "Memory"),
                    attachmentThumbnails = mapOf("photo.jpg" to thumb),
                    onDismissChip = { dismissed = it },
                )
            }
        }
        compose.waitForIdle()

        compose.onNodeWithTag("chat_attachment_thumbnail", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("report.pdf").assertExists()
        compose.onNodeWithText("Memory").assertExists()

        val min = 48f * compose.density.density - 1f
        val removeThumb = compose.onNodeWithContentDescription("Remove photo.jpg")
        val bounds = removeThumb.fetchSemanticsNode().boundsInRoot
        assertTrue("Thumbnail remove width >= 48dp (was ${bounds.width})", bounds.width >= min)
        assertTrue("Thumbnail remove height >= 48dp (was ${bounds.height})", bounds.height >= min)

        removeThumb.performClick()
        compose.waitForIdle()
        assertEquals("photo.jpg", dismissed)
    }

    @Test
    fun processResolvedAttachment_rejectsOversizedWithoutAddingToQueue() {
        val added = mutableListOf<ChatAttachment>()
        val snackbars = mutableListOf<String>()

        processResolvedAttachment(
            attachment =
                ChatAttachment(
                    chipLabel = "deck.pdf",
                    promptBlock = "[Attached file: deck.pdf]",
                    file = null,
                    tooLarge = true,
                ),
            onAddAttachment = { added += it },
            onShowSnackbar = { snackbars += it },
            attachmentTooLargeMsg = "Files over 3 MB can't be attached",
            attachmentReadFailedMsg = "Couldn't attach that file",
        )
        assertTrue("oversized attachment must not be queued", added.isEmpty())
        assertEquals(listOf("Files over 3 MB can't be attached"), snackbars)

        processResolvedAttachment(
            attachment = null,
            onAddAttachment = { added += it },
            onShowSnackbar = { snackbars += it },
            attachmentTooLargeMsg = "Files over 3 MB can't be attached",
            attachmentReadFailedMsg = "Couldn't attach that file",
        )
        assertTrue(added.isEmpty())
        assertEquals(listOf("Files over 3 MB can't be attached", "Couldn't attach that file"), snackbars)
    }

    @Test
    fun readChatAttachmentFromUri_marksOversizedPdfAsTooLarge() {
        val tempPdf = java.io.File.createTempFile("dua_big_", ".pdf", compose.activity.cacheDir)
        try {
            val chunk = ByteArray(64 * 1024) { 0x25 }
            java.io.FileOutputStream(tempPdf).use { out ->
                var written = 0
                while (written <= MAX_ATTACHMENT_SEND_BYTES) {
                    out.write(chunk)
                    written += chunk.size
                }
            }
            val attachment =
                readChatAttachmentFromUri(
                    context = compose.activity,
                    uri = android.net.Uri.fromFile(tempPdf),
                    fallbackName = "fallback.pdf",
                )
            requireNotNull(attachment)
            assertTrue("PDF over 3 MB must be flagged tooLarge", attachment.tooLarge)
            assertNull("Oversized PDF must not carry file payload", attachment.file)
        } finally {
            tempPdf.delete()
        }
    }

    @Test
    fun cameraCapture_readsFullResPhotoWithThumbnailAndDeletesTempFile() {
        val captureFile = createCameraCaptureFile(compose.activity.cacheDir, prefix = "camera_photo")
        assertTrue(
            "capture file should be created in camera cache subdir",
            captureFile.parentFile?.name == CAMERA_CAPTURE_DIR,
        )
        val bitmap = android.graphics.Bitmap.createBitmap(120, 80, android.graphics.Bitmap.Config.ARGB_8888)
        java.io.FileOutputStream(captureFile).use { out ->
            assertTrue(bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, out))
        }

        val attachment =
            readCameraCaptureAttachment(
                context = compose.activity,
                file = captureFile,
                fallbackName = "camera_photo.jpg",
                uriProvider = { _, f -> android.net.Uri.fromFile(f) },
            )
        assertNotNull("captured photo should resolve to attachment", attachment)
        assertEquals("image/jpeg", attachment?.file?.mimeType)
        assertNotNull("captured photo should decode a preview thumbnail", attachment?.previewImage)
        assertFalse("temporary camera file must be deleted after read", captureFile.exists())

        // Cancel / empty file path also cleans up the temp file.
        val canceledFile = createCameraCaptureFile(compose.activity.cacheDir, prefix = "camera_photo")
        assertTrue(canceledFile.exists())
        val canceledResult =
            readCameraCaptureAttachment(
                context = compose.activity,
                file = canceledFile,
                fallbackName = "camera_photo.jpg",
                uriProvider = { _, f -> android.net.Uri.fromFile(f) },
            )
        assertNull(canceledResult)
        assertFalse("empty temporary camera file must be deleted", canceledFile.exists())
    }

    @Test
    fun voiceNoteController_offloadsMediaAndFileIoAndPreservesSnackbarsAndDispose() {
        lateinit var controllerScope: CoroutineScope
        compose.setContent {
            controllerScope = rememberCoroutineScope()
        }
        compose.waitForIdle()
        Shadows.shadowOf(compose.activity.application).grantPermissions(Manifest.permission.RECORD_AUDIO)
        val ioThreadRef = AtomicReference<Thread>()
        val executor =
            Executors.newSingleThreadExecutor { r ->
                Thread(r, "test-voice-io").also { ioThreadRef.set(it) }
            }
        val ioDispatcher = executor.asCoroutineDispatcher()
        val ioThreads = java.util.Collections.synchronizedList(mutableListOf<Thread>())
        val snackbars = mutableListOf<String>()
        val sentFiles = mutableListOf<Pair<File, ByteArray>>()
        val completionCallbacks = java.util.Collections.synchronizedList(mutableListOf<() -> Unit>())
        var startResult = true
        var stopFile: File? = null
        val cancelCalls = AtomicInteger(0)
        val playerStopCalls = AtomicInteger(0)

        val fakeRecorder =
            object : AudioNoteRecorder(compose.activity.cacheDir) {
                override fun start(context: Context): Boolean {
                    ioThreads += Thread.currentThread()
                    return startResult
                }

                override fun stop(): Pair<File, ByteArray>? {
                    ioThreads += Thread.currentThread()
                    return stopFile?.let { it to byteArrayOf(1, 2, 3) }
                }

                override fun cancel() {
                    ioThreads += Thread.currentThread()
                    cancelCalls.incrementAndGet()
                }
            }
        val fakePlayer =
            object : AudioNotePlayer() {
                override fun play(
                    source: String,
                    onCompleted: () -> Unit,
                ) {
                    ioThreads += Thread.currentThread()
                    completionCallbacks += onCompleted
                }

                override fun stop() {
                    ioThreads += Thread.currentThread()
                    playerStopCalls.incrementAndGet()
                }
            }

        val pendingFile = File.createTempFile("dua_voice_pending_", ".m4a", compose.activity.cacheDir)
        val disposeFile = File.createTempFile("dua_voice_dispose_", ".m4a", compose.activity.cacheDir)
        try {
            val controller =
                ChatVoiceNoteController(
                    recorder = fakeRecorder,
                    player = fakePlayer,
                    context = compose.activity,
                    scope = controllerScope,
                    ioDispatcher = ioDispatcher,
                    voiceRecordFailedMsg = "record failed",
                    voiceTranscribeFailedMsg = "transcribe failed",
                    voiceNoteBusyMsg = "voice busy",
                    onShowSnackbar = { msg ->
                        assertEquals(Looper.getMainLooper().thread, Thread.currentThread())
                        snackbars += msg
                    },
                    requestRecordAudioPermission = {},
                )

            // 1. startRecording runs on ioDispatcher and sets recordingVoiceNote on main.
            controller.startRecording()
            compose.waitUntil(3_000) { controller.recordingVoiceNote }
            assertTrue(
                "expected media I/O on ioDispatcher thread, got ${ioThreads.map { it.name }}",
                ioThreads.isNotEmpty() &&
                    ioThreads.all { it === ioThreadRef.get() && it != Looper.getMainLooper().thread },
            )

            // 2. stopAndSend while busy keeps pendingVoiceNote and shows busy snackbar.
            stopFile = pendingFile
            controller.stopAndSend(true) { f, b -> sentFiles += f to b }
            compose.waitUntil(3_000) { controller.pendingVoiceNote != null && snackbars.contains("voice busy") }
            assertFalse(controller.recordingVoiceNote)
            assertTrue(sentFiles.isEmpty())

            // 3. startRecording deletes stale pendingVoiceNote on ioDispatcher and handles failure snackbar.
            startResult = false
            controller.startRecording()
            compose.waitUntil(3_000) { !pendingFile.exists() && snackbars.contains("record failed") }
            assertFalse(controller.recordingVoiceNote)

            // 4. toggleAudio runs player.play on ioDispatcher and marshals binder-thread onCompleted to main.
            controller.toggleAudio("/tmp/a.m4a") { "/tmp/a.m4a" }
            compose.waitUntil(3_000) { controller.playingAudioPath == "/tmp/a.m4a" && completionCallbacks.size == 1 }
            // Simulate stale completion after switching tracks.
            controller.toggleAudio("/tmp/b.m4a") { "/tmp/b.m4a" }
            compose.waitUntil(3_000) { controller.playingAudioPath == "/tmp/b.m4a" && completionCallbacks.size == 2 }
            val staleCallback = completionCallbacks[0]
            val activeCallback = completionCallbacks[1]
            Thread { staleCallback() }.apply {
                start()
                join()
            }
            compose.waitForIdle()
            assertEquals("/tmp/b.m4a", controller.playingAudioPath)

            Thread { activeCallback() }.apply {
                start()
                join()
            }
            compose.waitUntil(3_000) { controller.playingAudioPath == null }

            // 5. dispose() cleans up on ioDispatcher even after composition scope is canceled.
            controller.pendingVoiceNote = disposeFile to byteArrayOf(9)
            controllerScope.cancel()
            val cancelsBefore = cancelCalls.get()
            val stopsBefore = playerStopCalls.get()
            controller.dispose()
            compose.waitUntil(3_000) {
                cancelCalls.get() > cancelsBefore && playerStopCalls.get() > stopsBefore && !disposeFile.exists()
            }
            assertTrue(
                "all media operations must run on ioDispatcher, got ${ioThreads.map { it.name }}",
                ioThreads.all { it === ioThreadRef.get() && it != Looper.getMainLooper().thread },
            )
        } finally {
            controllerScope.cancel()
            pendingFile.delete()
            disposeFile.delete()
            ioDispatcher.close()
            executor.shutdownNow()
        }
    }

    @Test
    fun rememberChatAttachmentLaunchers_offloadsCameraTempFileIo() {
        Shadows.shadowOf(compose.activity.application).grantPermissions(Manifest.permission.CAMERA)
        val cameraDir = File(compose.activity.cacheDir, CAMERA_CAPTURE_DIR)
        cameraDir.listFiles()?.forEach { it.delete() }

        val executor = Executors.newSingleThreadExecutor { r -> Thread(r, "test-camera-io") }
        val baseDispatcher = executor.asCoroutineDispatcher()
        val ioDispatches = AtomicInteger(0)
        val trackingIo =
            object : CoroutineDispatcher() {
                override fun dispatch(
                    context: CoroutineContext,
                    block: Runnable,
                ) {
                    ioDispatches.incrementAndGet()
                    baseDispatcher.dispatch(context, block)
                }
            }
        val snackbars = mutableListOf<String>()
        lateinit var launchers: ChatAttachmentLaunchers
        try {
            compose.setContent {
                DuaGenAITheme(darkTheme = false) {
                    launchers =
                        rememberChatAttachmentLaunchers(
                            onAddAttachment = {},
                            onShowSnackbar = { snackbars += it },
                            ioDispatcher = trackingIo,
                        )
                }
            }
            compose.waitForIdle()

            launchers.launchCameraCapture()
            compose.waitUntil(3_000) {
                ioDispatches.get() > 0 && (
                    snackbars.isNotEmpty() ||
                        Shadows.shadowOf(compose.activity).peekNextStartedActivity() != null
                )
            }
            assertTrue("camera temp-file preparation must dispatch onto ioDispatcher", ioDispatches.get() > 0)
            if (snackbars.isNotEmpty()) {
                assertEquals(compose.activity.getString(R.string.profile_camera_unavailable), snackbars.first())
                compose.waitUntil(3_000) { cameraDir.listFiles().orEmpty().isEmpty() }
            }
        } finally {
            cameraDir.listFiles()?.forEach { it.delete() }
            baseDispatcher.close()
            executor.shutdownNow()
        }
    }
}
