package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.ui.DuaIcons
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A photo, video or file a sent message names; [line] is its "[Attached photo: ...]" line in the text. */
internal data class SentAttachment(val line: String, val kind: String, val name: String)

private val ATTACHED_LINE = Regex("""^\[Attached (photo|video|file): (.+?)(?: \([^()]*\))?(?: #\d+)?\]$""")

/**
 * Takes the attachment lines that [readChatAttachmentFromUri] puts at the start of a message off its text.
 * A text file keeps its line, because its content follows it.
 */
internal fun splitSentAttachments(text: String): Pair<List<SentAttachment>, String> {
    val lines = text.lines()
    val found = mutableListOf<SentAttachment>()
    var next = 0
    while (next < lines.size) {
        val match = ATTACHED_LINE.find(lines[next]) ?: break
        if (lines.getOrNull(next + 1)?.startsWith("```") == true) break
        found += SentAttachment(lines[next], match.groupValues[1], match.groupValues[2])
        next++
        while (next < lines.size && lines[next].isBlank()) next++
    }
    if (found.isEmpty()) return found to text
    return found to lines.drop(next).joinToString("\n")
}

/** Photos the owner attached, kept only on this phone: the server saves a message's text, not its photo. */
private const val SENT_PHOTO_DIR = "sent_photos"
private const val MAX_SENT_PHOTOS = 100

/** Long edge of the photo in a message, in pixels. */
private const val SENT_PHOTO_EDGE_PX = 640

private fun sentPhotoFile(cacheDir: File, line: String): File {
    val digest = MessageDigest.getInstance("SHA-256").digest(line.toByteArray())
    return File(File(cacheDir, SENT_PHOTO_DIR), digest.joinToString("") { "%02x".format(it) } + ".jpg")
}

/**
 * Keeps a photo's [jpeg] so the message can show it, and returns the line to send for it. That is [line], or
 * [line] with a number when another photo already has the same name and size. The oldest photos go first.
 */
internal fun keepSentPhoto(cacheDir: File, line: String, jpeg: ByteArray): String {
    var number = 1
    var ownLine = line
    while (true) {
        val kept = sentPhotoFile(cacheDir, ownLine)
        if (!kept.exists() || (kept.length() == jpeg.size.toLong() && kept.readBytes().contentEquals(jpeg))) break
        number++
        ownLine = line.removeSuffix("]") + " #$number]"
    }
    runCatching {
        val file = sentPhotoFile(cacheDir, ownLine)
        file.parentFile?.mkdirs()
        file.writeBytes(jpeg)
        file.parentFile?.listFiles().orEmpty()
            .sortedByDescending { it.lastModified() }
            .drop(MAX_SENT_PHOTOS)
            .forEach { it.delete() }
    }
    return ownLine
}

/** Removes every kept photo, for sign-out. */
internal fun clearSentPhotos(cacheDir: File) {
    File(cacheDir, SENT_PHOTO_DIR).deleteRecursively()
}

/** The photo itself when this phone still has it, else an icon and the file's name. */
@Composable
internal fun SentAttachmentView(attachment: SentAttachment) {
    val cacheDir = LocalContext.current.cacheDir
    val file = remember(attachment, cacheDir) {
        sentPhotoFile(cacheDir, attachment.line).takeIf { attachment.kind == "photo" && it.exists() }
    }
    var image by remember(file) { mutableStateOf<ImageBitmap?>(null) }
    var unreadable by remember(file) { mutableStateOf(false) }
    LaunchedEffect(file) {
        if (file == null) return@LaunchedEffect
        image = withContext(Dispatchers.IO) {
            runCatching { decodeAttachmentThumbnail(file.readBytes(), SENT_PHOTO_EDGE_PX) }.getOrNull()
        }
        unreadable = image == null
    }
    if (file != null && !unreadable) {
        val label = stringResource(R.string.chat_sent_photo_cd, attachment.name)
        Box(
            Modifier
                .size(200.dp)
                .clip(TeamilyShapes.md)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .testTag("chat_sent_photo")
                .semantics { contentDescription = label }
        ) {
            image?.let {
                Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
        }
        return
    }
    Row(
        modifier = Modifier.testTag("chat_sent_file"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = when (attachment.kind) {
                "photo" -> DuaIcons.Image
                "video" -> DuaIcons.Film
                else -> DuaIcons.FileText
            },
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = attachment.name,
            style = DuaGenAITextStyles.meta,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            maxLines = 1,
            overflow = TextOverflow.MiddleEllipsis
        )
    }
}
