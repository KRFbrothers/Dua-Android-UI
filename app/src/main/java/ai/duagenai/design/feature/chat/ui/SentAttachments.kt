package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.TeamilyDarkPalette
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.ui.DuaIcons
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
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

/** Long edge of the opened photo: the kept file is never larger. */
private const val OPEN_PHOTO_EDGE_PX = 1600
private const val MAX_PHOTO_ZOOM = 5f
private const val DOUBLE_TAP_ZOOM = 2.5f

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

/**
 * The photo itself when this phone still has it, else an icon and the file's name. A tap opens the photo, or runs
 * [onClick] when it is set, as while messages are being selected.
 */
@Composable
internal fun SentAttachmentView(
    attachment: SentAttachment,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null
) {
    val cacheDir = LocalContext.current.cacheDir
    val file = remember(attachment, cacheDir) {
        sentPhotoFile(cacheDir, attachment.line).takeIf { attachment.kind == "photo" && it.exists() }
    }
    var image by remember(file) { mutableStateOf<ImageBitmap?>(null) }
    var unreadable by remember(file) { mutableStateOf(false) }
    var open by rememberSaveable(attachment.line) { mutableStateOf(false) }
    LaunchedEffect(file) {
        if (file == null) return@LaunchedEffect
        image = withContext(Dispatchers.IO) {
            runCatching { decodeAttachmentThumbnail(file.readBytes(), SENT_PHOTO_EDGE_PX) }.getOrNull()
        }
        unreadable = image == null
    }
    if (file != null && !unreadable) {
        val label = stringResource(R.string.chat_sent_photo_cd, attachment.name)
        val longClickLabel = stringResource(R.string.chat_message_options_long_click_label)
        Box(
            Modifier
                .size(200.dp)
                .clip(TeamilyShapes.md)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .combinedClickable(
                    role = Role.Button,
                    onClickLabel = if (onClick == null) stringResource(R.string.chat_photo_open_label) else null,
                    onLongClickLabel = onLongClick?.let { longClickLabel },
                    onLongClick = onLongClick,
                    onClick = onClick ?: { open = true }
                )
                .testTag("chat_sent_photo")
                .semantics { contentDescription = label }
        ) {
            image?.let {
                Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
        }
        if (open) SentPhotoViewer(file, attachment.name, preview = image, onClose = { open = false })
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

/** How far the opened photo is zoomed and moved; at [scale] 1 the whole photo shows. */
internal data class PhotoZoom(val scale: Float = 1f, val offset: Offset = Offset.Zero) {

    /** Zooms by [zoom] around [centroid] and moves by [pan], without letting the photo leave a view of [size]. */
    fun moved(centroid: Offset, pan: Offset, zoom: Float, size: Size): PhotoZoom {
        val next = (scale * zoom).coerceIn(1f, MAX_PHOTO_ZOOM)
        val fromCenter = centroid - Offset(size.width / 2, size.height / 2)
        val raw = (offset - fromCenter) * (next / scale) + fromCenter + pan
        val maxX = size.width * (next - 1) / 2
        val maxY = size.height * (next - 1) / 2
        return PhotoZoom(next, Offset(raw.x.coerceIn(-maxX, maxX), raw.y.coerceIn(-maxY, maxY)))
    }
}

/** One photo on the whole screen, always on the dark canvas so its own colours stand out. */
@Composable
private fun SentPhotoViewer(file: File, name: String, preview: ImageBitmap?, onClose: () -> Unit) {
    var image by remember(file) { mutableStateOf(preview) }
    var zoom by remember(file) { mutableStateOf(PhotoZoom()) }
    LaunchedEffect(file) {
        val full = withContext(Dispatchers.IO) {
            runCatching { decodeAttachmentThumbnail(file.readBytes(), OPEN_PHOTO_EDGE_PX) }.getOrNull()
        }
        if (full != null) image = full
    }
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        val view = LocalView.current
        SideEffect {
            val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = false
                isAppearanceLightNavigationBars = false
            }
        }
        // Only the colours: DuaGenAITheme would also leave the chat's status bar with light icons after closing.
        MaterialTheme(colorScheme = DuaGenAITheme.darkScheme(TeamilyDarkPalette)) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .testTag("chat_photo_viewer")
            ) {
                image?.let { bitmap ->
                    Image(
                        bitmap = bitmap,
                        contentDescription = stringResource(R.string.chat_sent_photo_cd, name),
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(file) {
                                detectTapGestures(onDoubleTap = { tap ->
                                    zoom = if (zoom.scale > 1f) {
                                        PhotoZoom()
                                    } else {
                                        zoom.moved(tap, Offset.Zero, DOUBLE_TAP_ZOOM, size.toSize())
                                    }
                                })
                            }
                            .pointerInput(file) {
                                detectTransformGestures { centroid, pan, change, _ ->
                                    zoom = zoom.moved(centroid, pan, change, size.toSize())
                                }
                            }
                            .graphicsLayer {
                                scaleX = zoom.scale
                                scaleY = zoom.scale
                                translationX = zoom.offset.x
                                translationY = zoom.offset.y
                            }
                            .safeDrawingPadding()
                            .padding(top = 72.dp),
                        contentScale = ContentScale.Fit
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .safeDrawingPadding()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    ) {
                        Icon(
                            imageVector = DuaIcons.X,
                            contentDescription = stringResource(R.string.chat_photo_close_cd),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    if (zoom.scale == 1f) {
                        Text(
                            text = name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.MiddleEllipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 12.dp, end = 60.dp)
                        )
                    }
                }
            }
        }
    }
}
