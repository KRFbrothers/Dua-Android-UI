package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.auth.SENT_PHOTO_DIR
import ai.duagenai.design.core.data.ChatTranscriptStore
import ai.duagenai.design.core.data.serverConversationId
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.model.SavedMessage
import ai.duagenai.design.core.ui.DuaIcons
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

/** A photo, video or file a sent message names; [line] is its "[Attached photo: ...]" line in the text. */
internal data class SentAttachment(
    val line: String,
    val kind: String,
    val name: String,
)

private val ATTACHED_LINE = Regex("""^\[Attached (photo|video|file): (.+?)(?: \([^()]*\))?(?: #\d+)?\]$""")

/**
 * Takes the attachment lines that [readChatAttachmentFromUri] writes off a message's text, wherever they stand:
 * messages forwarded together are one text. A text file keeps its line, because its content follows it.
 */
internal fun splitSentAttachments(text: String): Pair<List<SentAttachment>, String> {
    val lines = text.lines()
    val found = mutableListOf<SentAttachment>()
    val rest = mutableListOf<String>()
    var inCode = false
    lines.forEachIndexed { index, line ->
        if (line.startsWith("```")) inCode = !inCode
        val match = if (inCode) null else ATTACHED_LINE.find(line)
        if (match == null || lines.getOrNull(index + 1)?.startsWith("```") == true) {
            // The blank line that followed an attachment goes with it.
            if (line.isNotBlank() || rest.lastOrNull()?.isNotBlank() == true || inCode) rest += line
        } else {
            found += SentAttachment(line, match.groupValues[1], match.groupValues[2])
        }
    }
    if (found.isEmpty()) return found to text
    return found to rest.joinToString("\n").trimEnd()
}

private const val MAX_SENT_PHOTOS = 100

/** Long edge of the photo in a message, in pixels. */
private const val SENT_PHOTO_EDGE_PX = 640

/** The largest a photo gets in a message, and the shortest side of a very long or wide one. */
private val SENT_PHOTO_MAX = DpSize(260.dp, 320.dp)
private val SENT_PHOTO_MIN_SIDE = 96.dp

internal fun sentPhotoFile(
    cacheDir: File,
    line: String,
): File {
    val digest = MessageDigest.getInstance("SHA-256").digest(line.toByteArray())
    return File(File(cacheDir, SENT_PHOTO_DIR), digest.joinToString("") { "%02x".format(it) } + ".jpg")
}

/**
 * Keeps a photo's [jpeg] so the message can show it, and returns the line to send for it. That is [line], or
 * [line] with a number when another photo already has the same name and size. The oldest photos go first.
 */
internal fun keepSentPhoto(
    cacheDir: File,
    line: String,
    jpeg: ByteArray,
): String {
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
        file.parentFile
            ?.listFiles { kept -> kept.extension == "jpg" }
            .orEmpty()
            .sortedByDescending { it.lastModified() }
            .drop(MAX_SENT_PHOTOS)
            .forEach(::deleteSentPhoto)
    }
    return ownLine
}

/** Beside a kept photo: the ids of the chats that show it, one per line. */
private fun photoChatsFile(photo: File): File = File(photo.parentFile, photo.nameWithoutExtension + ".chats")

private fun deleteSentPhoto(photo: File) {
    photo.delete()
    photoChatsFile(photo).delete()
}

/** One id for a chat, however it was opened: "dua-<id>" and "<id>" are the same conversation. */
private fun photoChatId(chatId: String): String = serverConversationId(chatId) ?: chatId

/** The photo lines in each open thread, by chat id. */
internal fun sentPhotoLines(threads: Map<String, List<SavedMessage>>): Map<String, Set<String>> {
    val found = mutableMapOf<String, Set<String>>()
    for ((chatId, messages) in threads) {
        val lines =
            messages
                .filter { it.who == SavedMessage.USER && "[Attached photo" in it.text }
                .flatMap { splitSentAttachments(it.text).first }
                .filter { it.kind == "photo" }
                .map { it.line }
        if (lines.isNotEmpty()) found[photoChatId(chatId)] = found[photoChatId(chatId)].orEmpty() + lines
    }
    return found
}

/** Writes down which chats show each kept photo, so a chat deleted later, even unopened, takes its photos along. */
internal fun noteSentPhotoChats(
    cacheDir: File,
    linesByChat: Map<String, Set<String>>,
) {
    for ((chatId, lines) in linesByChat) {
        for (line in lines) {
            val photo = sentPhotoFile(cacheDir, line)
            if (!photo.exists()) continue
            val chats = photoChatsFile(photo)
            val ids = if (chats.exists()) chats.readLines() else emptyList()
            if (chatId !in ids) chats.writeText((ids + chatId).joinToString("\n"))
        }
    }
}

/** Takes [chatId] off its photos, or only off those in [lines], and deletes a photo that no chat shows any more. */
internal fun forgetSentPhotos(
    cacheDir: File,
    chatId: String,
    lines: Set<String>? = null,
) {
    val photos =
        lines?.map { sentPhotoFile(cacheDir, it) }
            ?: File(cacheDir, SENT_PHOTO_DIR).listFiles { kept -> kept.extension == "jpg" }.orEmpty().toList()
    for (photo in photos) {
        val chats = photoChatsFile(photo)
        if (!chats.exists()) continue
        val ids = chats.readLines()
        val left = ids - photoChatId(chatId)
        if (left.isEmpty()) {
            deleteSentPhoto(photo)
        } else if (left != ids) {
            chats.writeText(left.joinToString("\n"))
        }
    }
}

/** Keeps the photos in step with the chats while the app runs: a deleted message or chat loses its photos too. */
internal suspend fun trackSentPhotos(
    cacheDir: File,
    store: ChatTranscriptStore,
) = withContext(Dispatchers.IO) {
    // One at a time: noting and forgetting write the same files.
    val mutex = Mutex()
    launch(start = CoroutineStart.UNDISPATCHED) {
        store.threadClearEvents.collect { chatId ->
            mutex.withLock { runCatching { forgetSentPhotos(cacheDir, chatId) } }
        }
    }
    launch(start = CoroutineStart.UNDISPATCHED) {
        store.removedMessages.collect { (chatId, message) ->
            val removed = sentPhotoLines(mapOf(chatId to listOf(message))).values.flatten().toSet()
            val stillShown = sentPhotoLines(store.threads.value)[photoChatId(chatId)].orEmpty()
            mutex.withLock { runCatching { forgetSentPhotos(cacheDir, chatId, removed - stillShown) } }
        }
    }
    launch(start = CoroutineStart.UNDISPATCHED) {
        // The other chat may stay unopened, so it is written down now that it shows the photo too.
        store.forwardedTexts.collect { (chatId, text) ->
            val message = SavedMessage(SavedMessage.USER, text, "")
            val lines = sentPhotoLines(mapOf(chatId to listOf(message)))
            mutex.withLock { runCatching { noteSentPhotoChats(cacheDir, lines) } }
        }
    }
    store.threads.map(::sentPhotoLines).distinctUntilChanged().collect { lines ->
        mutex.withLock { runCatching { noteSentPhotoChats(cacheDir, lines) } }
    }
}

/** The photo's own shape, as large as [SENT_PHOTO_MAX] allows; only a very long or wide photo is cropped. */
internal fun sentPhotoSize(
    width: Int,
    height: Int,
): DpSize {
    if (width <= 0 || height <= 0) return DpSize(200.dp, 200.dp)
    val scale = minOf(SENT_PHOTO_MAX.width.value / width, SENT_PHOTO_MAX.height.value / height)
    return DpSize(
        (width * scale).dp.coerceAtLeast(SENT_PHOTO_MIN_SIDE),
        (height * scale).dp.coerceAtLeast(SENT_PHOTO_MIN_SIDE),
    )
}

/** How many photos sit in each row of a message with [count] photos; three have their own layout. */
internal fun sentPhotoRows(count: Int): List<Int> =
    when (count) {
        2 -> listOf(2)
        4 -> listOf(2, 2)
        5 -> listOf(2, 3)
        else -> List((count + 2) / 3) { row -> minOf(3, count - row * 3) }
    }

/** Everything a sent message carries: two or more photos share a grid, and the rest follow one by one. */
@Composable
internal fun SentAttachmentList(
    attachments: List<SentAttachment>,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
) {
    val cacheDir = LocalContext.current.cacheDir
    val (photos, others) =
        remember(attachments, cacheDir) {
            attachments.partition { it.kind == "photo" && sentPhotoFile(cacheDir, it.line).exists() }
        }
    if (photos.size < 2) {
        attachments.forEach { SentAttachmentView(it, onClick = onClick, onLongClick = onLongClick) }
        return
    }
    val gap = Arrangement.spacedBy(4.dp)
    val grid = Modifier.widthIn(max = SENT_PHOTO_MAX.width).fillMaxWidth().testTag("chat_photo_grid")
    if (photos.size == 3) {
        Row(grid.aspectRatio(1f), horizontalArrangement = gap) {
            SentAttachmentView(photos[0], Modifier.weight(1f).fillMaxHeight(), photos, onClick, onLongClick)
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = gap) {
                SentAttachmentView(photos[1], Modifier.weight(1f).fillMaxWidth(), photos, onClick, onLongClick)
                SentAttachmentView(photos[2], Modifier.weight(1f).fillMaxWidth(), photos, onClick, onLongClick)
            }
        }
    } else {
        Column(grid, verticalArrangement = gap) {
            var next = 0
            for (inRow in sentPhotoRows(photos.size)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = gap) {
                    for (photo in photos.subList(next, next + inRow)) {
                        val shape = Modifier.weight(1f).aspectRatio(if (photos.size == 2) 0.75f else 1f)
                        SentAttachmentView(photo, shape, photos, onClick, onLongClick)
                    }
                }
                next += inRow
            }
        }
    }
    others.forEach { SentAttachmentView(it, onClick = onClick, onLongClick = onLongClick) }
}

/**
 * The photo itself when this phone still has it, else an icon and the file's name. A tap opens the photo, or runs
 * [onClick] when it is set, as while messages are being selected. In a [grid] it fills the place [modifier]
 * gives it and opens with the others beside it; alone, it keeps its own shape.
 */
@Composable
internal fun SentAttachmentView(
    attachment: SentAttachment,
    modifier: Modifier = Modifier,
    grid: List<SentAttachment> = emptyList(),
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
) {
    val cacheDir = LocalContext.current.cacheDir
    val file =
        remember(attachment, cacheDir) {
            sentPhotoFile(cacheDir, attachment.line).takeIf { attachment.kind == "photo" && it.exists() }
        }
    // Only the file's header is read here, so the photo has its place before it loads and the list does not jump.
    val photoSize =
        remember(file) {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            if (file != null) BitmapFactory.decodeFile(file.path, bounds)
            sentPhotoSize(bounds.outWidth, bounds.outHeight)
        }
    var image by remember(file) { mutableStateOf<ImageBitmap?>(null) }
    var unreadable by remember(file) { mutableStateOf(false) }
    var open by rememberSaveable(attachment.line) { mutableStateOf(false) }
    LaunchedEffect(file) {
        if (file == null) return@LaunchedEffect
        image =
            withContext(Dispatchers.IO) {
                runCatching { decodeAttachmentThumbnail(file.readBytes(), SENT_PHOTO_EDGE_PX) }.getOrNull()
            }
        unreadable = image == null
    }
    if (file != null && (grid.isNotEmpty() || !unreadable)) {
        val label = stringResource(R.string.chat_sent_photo_cd, attachment.name)
        val longClickLabel = stringResource(R.string.chat_message_options_long_click_label)
        Box(
            (if (grid.isNotEmpty()) modifier else modifier.size(photoSize))
                .clip(TeamilyShapes.md)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .combinedClickable(
                    role = Role.Button,
                    onClickLabel = if (onClick == null) stringResource(R.string.chat_photo_open_label) else null,
                    onLongClickLabel = onLongClick?.let { longClickLabel },
                    onLongClick = onLongClick,
                    onClick = onClick ?: { open = true },
                ).testTag("chat_sent_photo")
                .semantics { contentDescription = label },
        ) {
            image?.let {
                Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
        }
        if (open) {
            SentPhotoViewer(grid.ifEmpty { listOf(attachment) }, attachment, image, onClose = { open = false })
        }
        return
    }
    Row(
        modifier = modifier.padding(horizontal = 10.dp, vertical = 6.dp).testTag("chat_sent_file"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector =
                when (attachment.kind) {
                    "photo" -> DuaIcons.Image
                    "video" -> DuaIcons.Film
                    else -> DuaIcons.FileText
                },
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = attachment.name,
            style = DuaGenAITextStyles.meta,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            maxLines = 1,
            overflow = TextOverflow.MiddleEllipsis,
        )
    }
}
