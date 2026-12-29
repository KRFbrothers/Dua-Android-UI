package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.core.auth.clearSentPhotos
import ai.duagenai.design.core.common.chatPreviewText
import ai.duagenai.design.core.data.ChatTranscriptStore
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.SavedMessage
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.io.File

/** A sent photo shows as a picture, never as its "[Attached photo: ...]" line. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SentAttachmentsTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val line = "[Attached photo: 328823.jpg (image/jpeg, 444 KB)]"

    @After
    fun tearDown() = clearSentPhotos(compose.activity.cacheDir)

    private fun jpeg(size: Int): ByteArray =
        ByteArrayOutputStream()
            .also {
                Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.JPEG, 90, it)
            }.toByteArray()

    private fun show(
        text: String,
        onRowClick: (() -> Unit)? = null,
    ) {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                UserBubble(SavedMessage(SavedMessage.USER, text, "9:00"), onRowClick = onRowClick)
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun `the lines at the start become attachments and the rest stays text`() {
        val pdf = "[Attached file: My plan (final).pdf (application/pdf, 1.2 MB)]"
        val (found, text) = splitSentAttachments("$line\n\n$pdf\n\nYeh kya hai?\nBatao")
        assertEquals(listOf("photo" to "328823.jpg", "file" to "My plan (final).pdf"), found.map { it.kind to it.name })
        assertEquals("Yeh kya hai?\nBatao", text)
    }

    @Test
    fun `a text file and an ordinary message stay as they are`() {
        val file = "[Attached file: notes.md (text/markdown, 18 B)]\n```\n# Release\n```"
        assertEquals(emptyList<SentAttachment>() to file, splitSentAttachments(file))
        assertEquals(emptyList<SentAttachment>() to "Hi $line", splitSentAttachments("Hi $line"))
    }

    @Test
    fun `another photo with the same name and size gets its own line`() {
        val dir = compose.activity.cacheDir
        assertEquals(line, keepSentPhoto(dir, line, jpeg(8)))
        assertEquals(line, keepSentPhoto(dir, line, jpeg(8)))
        val second = keepSentPhoto(dir, line, jpeg(64))
        assertNotEquals(line, second)
        assertEquals("328823.jpg", splitSentAttachments(second).first.single().name)
    }

    @Test
    fun `a photo this phone has shows as a picture with its text below`() {
        assertTrue(keepSentPhoto(compose.activity.cacheDir, line, jpeg(64)) == line)
        show("$line\n\nYeh kya hai?")
        compose.onNodeWithTag("chat_sent_photo").assertExists()
        compose.onNodeWithContentDescription("Sent photo, 328823.jpg").assertExists()
        compose.onNodeWithText("Yeh kya hai?").assertExists()
        compose.onNodeWithText("[Attached", substring = true).assertDoesNotExist()
    }

    @Test
    fun `a photo this phone does not have shows its name`() {
        show(line)
        compose.onNodeWithText("328823.jpg").assertExists()
        compose.onNodeWithTag("chat_sent_photo").assertDoesNotExist()
        compose.onNodeWithText("[Attached", substring = true).assertDoesNotExist()
    }

    @Test
    fun `a photo keeps its own shape and only a very long one is cropped`() {
        assertEquals(DpSize(180.dp, 320.dp), sentPhotoSize(900, 1600))
        assertEquals(DpSize(260.dp, 130.dp), sentPhotoSize(1600, 800))
        assertEquals(DpSize(260.dp, 260.dp), sentPhotoSize(64, 64))
        assertEquals(DpSize(96.dp, 320.dp), sentPhotoSize(100, 1600))
        assertEquals(DpSize(200.dp, 200.dp), sentPhotoSize(-1, -1))
    }

    /** Keeps [count] photos, sends them in one message and returns where each one is drawn. */
    private fun showPhotos(count: Int): List<Rect> {
        val lines = (1..count).map { "[Attached photo: p$it.jpg (image/jpeg, 1 KB)]" }
        lines.forEach { keepSentPhoto(compose.activity.cacheDir, it, jpeg(64)) }
        show(lines.joinToString("\n\n"))
        return compose.onAllNodesWithTag("chat_sent_photo").fetchSemanticsNodes().map { it.boundsInRoot }
    }

    @Test
    fun `two photos sit side by side`() {
        val (first, second) = showPhotos(2)
        compose.onNodeWithTag("chat_photo_grid").assertExists()
        assertEquals(first.top, second.top, 1f)
        assertTrue(first.right < second.left)
    }

    @Test
    fun `three photos are one tall and two beside it`() {
        val (first, second, third) = showPhotos(3)
        assertTrue(first.right < second.left)
        assertEquals(second.left, third.left, 1f)
        assertTrue(second.bottom < third.top)
        assertEquals(first.bottom, third.bottom, 1f)
    }

    @Test
    fun `five photos are two above three`() {
        val cells = showPhotos(5)
        assertEquals(5, cells.size)
        assertEquals(listOf(2, 3), cells.groupBy { it.top }.values.map { it.size })
        assertEquals(listOf(listOf(2), listOf(2, 2), listOf(3, 3, 1)), listOf(2, 4, 7).map(::sentPhotoRows))
    }

    @Test
    fun `one photo makes no grid and a lost one shows its name`() {
        keepSentPhoto(compose.activity.cacheDir, line, jpeg(64))
        show("$line\n\n[Attached photo: lost.jpg (image/jpeg, 1 KB)]")
        compose.onNodeWithTag("chat_photo_grid").assertDoesNotExist()
        compose.onNodeWithTag("chat_sent_photo").assertExists()
        compose.onNodeWithText("lost.jpg").assertExists()
    }

    @Test
    fun `a tap opens the photo and Close goes back to the chat`() {
        keepSentPhoto(compose.activity.cacheDir, line, jpeg(64))
        show(line)
        compose.onNodeWithTag("chat_sent_photo").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("chat_photo_viewer").assertExists()
        compose.onNodeWithText("328823.jpg").assertExists()
        compose.onNodeWithContentDescription("Close photo").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("chat_photo_viewer").assertDoesNotExist()
    }

    @Test
    fun `an open photo stays open while a reply scrolls its message away`() {
        keepSentPhoto(compose.activity.cacheDir, line, jpeg(64))
        val list = LazyListState()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                LazyColumn(state = list) {
                    item { UserBubble(SavedMessage(SavedMessage.USER, line, "9:00")) }
                    items(20) { Spacer(Modifier.height(600.dp)) }
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("chat_sent_photo").performClick()
        compose.waitForIdle()
        compose.runOnIdle { list.requestScrollToItem(15) }
        compose.waitForIdle()
        assertEquals(15, list.firstVisibleItemIndex)
        compose.onNodeWithTag("chat_photo_viewer").assertExists()
        compose.onNodeWithContentDescription("Close photo").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("chat_photo_viewer").assertDoesNotExist()
        compose.onNodeWithTag("chat_sent_photo").assertDoesNotExist()
    }

    @Test
    fun `a swipe shows the next photo of the message`() {
        showPhotos(3)
        compose.onAllNodesWithTag("chat_sent_photo")[1].performClick()
        compose.waitForIdle()
        compose.onNodeWithText("2 / 3").assertExists()
        compose.onNodeWithTag("chat_photo_viewer").performTouchInput { swipeLeft() }
        compose.waitForIdle()
        compose.onNodeWithText("3 / 3").assertExists()
        compose.onNodeWithText("p3.jpg").assertExists()
    }

    @Test
    fun `Share hands the photo to the share sheet`() {
        keepSentPhoto(compose.activity.cacheDir, line, jpeg(64))
        show(line)
        compose.onNodeWithTag("chat_sent_photo").performClick()
        compose.onNodeWithContentDescription("Share photo").performClick()
        compose.waitForIdle()
        val chooser = shadowOf(compose.activity).nextStartedActivity
        val send = IntentCompat.getParcelableExtra(chooser, Intent.EXTRA_INTENT, Intent::class.java)!!
        val uri = IntentCompat.getParcelableExtra(send, Intent.EXTRA_STREAM, Uri::class.java)!!
        assertEquals("image/jpeg", send.type)
        assertEquals("content", uri.scheme)
        assertTrue(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
    }

    @Test
    fun `Save writes the photo to the gallery`() {
        val photo = File(compose.activity.cacheDir, "save.jpg").apply { writeBytes(jpeg(64)) }
        assertTrue(savePhotoToGallery(compose.activity.contentResolver, photo, "328823.png"))
        assertFalse(savePhotoToGallery(compose.activity.contentResolver, File("missing.jpg"), "missing.jpg"))
    }

    @Test
    fun `messages forwarded as one text show their photos and keep their words`() {
        val second = "[Attached photo: b.jpg (image/jpeg, 1 KB)]"
        val (found, text) = splitSentAttachments("$line\n\nPehli\n\n$second\n\nDoosri")
        assertEquals(listOf(line, second), found.map { it.line })
        assertEquals("Pehli\n\nDoosri", text)
        val code = "$line\n\n```\n$second\n```"
        assertEquals("```\n$second\n```", splitSentAttachments(code).second)
    }

    @Test
    fun `a forwarded photo stays when the first message is deleted`() {
        val dir = compose.activity.cacheDir
        val store = ChatTranscriptStore()
        val scope = CoroutineScope(Dispatchers.IO)
        val message = SavedMessage(SavedMessage.USER, line, "9:00")
        keepSentPhoto(dir, line, jpeg(8))
        store.append("one", message)

        fun chats() =
            File(dir, "sent_photos")
                .listFiles()
                .orEmpty()
                .filter { it.extension == "chats" }
                .flatMap { it.readLines() }
        scope.launch { trackSentPhotos(dir, store) }
        try {
            compose.waitUntil(10_000) { chats() == listOf("one") }
            store.noteForwarded("two", line)
            compose.waitUntil(10_000) { chats() == listOf("one", "two") }
            store.removeMessage("one", message)
            compose.waitUntil(10_000) { chats() == listOf("two") }
            assertEquals(1, photos())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `while messages are being selected a tap selects and opens nothing`() {
        var taps = 0
        keepSentPhoto(compose.activity.cacheDir, line, jpeg(64))
        show(line, onRowClick = { taps++ })
        compose.onNodeWithTag("chat_sent_photo").performClick()
        compose.waitForIdle()
        assertEquals(1, taps)
        compose.onNodeWithTag("chat_photo_viewer").assertDoesNotExist()
    }

    @Test
    fun `zoom stays between the whole photo and five times and never leaves the view`() {
        val view = Size(400f, 800f)
        val center = Offset(200f, 400f)
        val big = PhotoZoom().moved(center, Offset.Zero, 9f, view)
        assertEquals(5f, big.scale)
        assertEquals(Offset(800f, 1600f), big.moved(center, Offset(9000f, 9000f), 1f, view).offset)
        assertEquals(PhotoZoom(), big.moved(center, Offset(50f, 50f), 0.01f, view))
        assertEquals(Offset(200f, 400f), PhotoZoom().moved(Offset.Zero, Offset.Zero, 2f, view).offset)
    }

    private fun photos(): Int =
        File(compose.activity.cacheDir, "sent_photos").listFiles().orEmpty().count { it.extension == "jpg" }

    @Test
    fun `a photo goes with the last chat that shows it`() {
        val dir = compose.activity.cacheDir
        val second = "[Attached photo: b.jpg (image/jpeg, 1 KB)]"
        keepSentPhoto(dir, line, jpeg(8))
        keepSentPhoto(dir, second, jpeg(64))
        noteSentPhotoChats(dir, mapOf("one" to setOf(line, second), "two" to setOf(line)))
        forgetSentPhotos(dir, "one")
        assertEquals(1, photos())
        forgetSentPhotos(dir, "two")
        assertEquals(0, photos())
    }

    @Test
    fun `deleting a message or its chat deletes the photo`() {
        val dir = compose.activity.cacheDir
        val store = ChatTranscriptStore()
        val scope = CoroutineScope(Dispatchers.IO)
        val id = "3f2b8c1e-5a4d-4e6f-9b7a-1c2d3e4f5a6b"
        val message = SavedMessage(SavedMessage.USER, "$line\n\nYeh kya hai?", "9:00")
        val second = SavedMessage(SavedMessage.USER, "[Attached photo: b.jpg (image/jpeg, 1 KB)]", "9:01")
        keepSentPhoto(dir, line, jpeg(8))
        keepSentPhoto(dir, second.text, jpeg(64))
        store.append("dua-$id", message)
        store.append("dua-$id", second)
        scope.launch { trackSentPhotos(dir, store) }
        try {
            compose.waitUntil(10_000) {
                File(dir, "sent_photos").listFiles().orEmpty().count { it.extension == "chats" && it.length() > 0 } == 2
            }
            store.removeMessage("dua-$id", message)
            compose.waitUntil(10_000) { photos() == 1 }
            store.clear(id)
            compose.waitUntil(10_000) { photos() == 0 }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `a chat row shows only the name`() {
        assertEquals("328823.jpg Yeh kya hai?", chatPreviewText("$line\n\nYeh kya hai?").replace(Regex(" +"), " "))
    }
}
