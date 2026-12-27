package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.core.common.chatPreviewText
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.SavedMessage
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.ByteArrayOutputStream
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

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

    private fun jpeg(size: Int): ByteArray = ByteArrayOutputStream().also {
        Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.JPEG, 90, it)
    }.toByteArray()

    private fun show(text: String) {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) { UserBubble(SavedMessage(SavedMessage.USER, text, "9:00")) }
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
    fun `a chat row shows only the name`() {
        assertEquals("328823.jpg Yeh kya hai?", chatPreviewText("$line\n\nYeh kya hai?").replace(Regex(" +"), " "))
    }
}
