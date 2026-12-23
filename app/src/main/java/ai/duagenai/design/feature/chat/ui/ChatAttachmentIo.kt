package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.data.ChatFilePayload
import ai.duagenai.design.feature.voice.ui.AudioNotePlayer
import ai.duagenai.design.feature.voice.ui.AudioNoteRecorder
import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ContentResolver
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Maximum characters read from a text attachment so user turns stay within `CHAT_USER_TURN_MAX_CHARS`. */
internal const val MAX_ATTACHMENT_TEXT_CHARS = 4_000

/** Maximum raw bytes read when inspecting a picked document or media URI. */
private const val MAX_ATTACHMENT_READ_BYTES = 32 * 1024

private val TEXT_ATTACHMENT_EXTENSIONS = setOf(
    "txt", "md", "markdown", "json", "csv", "tsv", "xml", "yaml", "yml",
    "html", "htm", "css", "js", "mjs", "ts", "tsx", "jsx", "kt", "kts",
    "java", "py", "sh", "sql", "toml", "ini", "cfg", "log",
)

/**
 * Resolves a picked document/photo/video [uri] into a [ChatAttachment] containing
 * a human-readable chip label and a prompt context block (including UTF-8 text
 * snippet for text/code files, or metadata summary for binary/media files).
 */
internal fun readChatAttachmentFromUri(
    context: Context,
    uri: Uri,
    fallbackName: String,
    forcedMimePrefix: String? = null,
): ChatAttachment? {
    val resolver = context.contentResolver
    var displayName: String? = null
    var sizeBytes: Long? = null
    runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex >= 0 && !cursor.isNull(nameIndex)) {
                    displayName = cursor.getString(nameIndex)?.trim()?.takeIf { it.isNotEmpty() }
                }
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) {
                    sizeBytes = cursor.getLong(sizeIndex).takeIf { it >= 0L }
                }
            }
        }
    }
    val rawName = displayName
        ?: uri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast('\\')?.trim()?.takeIf { it.isNotEmpty() }
        ?: fallbackName
    val safeName = rawName.replace('\n', ' ').replace('\r', ' ').trim().ifEmpty { fallbackName }
    val resolvedMime = resolver.getType(uri)?.trim()?.takeIf { it.isNotEmpty() }
        ?: when {
            forcedMimePrefix == "image/" -> "image/jpeg"
            forcedMimePrefix == "video/" -> "video/mp4"
            else -> null
        }
    val ext = safeName.substringAfterLast('.', "").lowercase()
    val isTextLike = forcedMimePrefix == null && (
        resolvedMime?.startsWith("text/") == true ||
            resolvedMime == "application/json" ||
            resolvedMime == "application/xml" ||
            resolvedMime == "application/javascript" ||
            ext in TEXT_ATTACHMENT_EXTENSIONS
        )

    val textSnippet: String? = if (isTextLike) {
        runCatching {
            resolver.openInputStream(uri)?.use { stream ->
                val buffer = ByteArray(MAX_ATTACHMENT_READ_BYTES)
                var total = 0
                while (total < buffer.size) {
                    val read = stream.read(buffer, total, buffer.size - total)
                    if (read <= 0) break
                    total += read
                }
                if (total == 0) {
                    ""
                } else {
                    val slice = buffer.copyOf(total)
                    // Skip binary files masquerading as text (containing NUL bytes).
                    if (slice.any { it == 0.toByte() }) {
                        null
                    } else {
                        slice.toString(Charsets.UTF_8).take(MAX_ATTACHMENT_TEXT_CHARS).trim()
                    }
                }
            }
        }.getOrNull()
    } else {
        null
    }

    val metaParts = buildList {
        resolvedMime?.let { add(it) }
        sizeBytes?.let { add(formatAttachmentSize(it)) }
    }
    val metaSuffix = if (metaParts.isNotEmpty()) " (${metaParts.joinToString(", ")})" else ""
    val promptBlock = if (!textSnippet.isNullOrBlank()) {
        "[Attached file: $safeName$metaSuffix]\n```\n$textSnippet\n```"
    } else {
        val kind = when {
            forcedMimePrefix == "image/" || resolvedMime?.startsWith("image/") == true -> "photo"
            forcedMimePrefix == "video/" || resolvedMime?.startsWith("video/") == true -> "video"
            else -> "file"
        }
        "[Attached $kind: $safeName$metaSuffix]"
    }
    // Photos, PDFs and videos also carry their bytes so the AI can see them.
    // Photos are re-encoded as a downscaled JPEG (HEIC and huge camera files
    // would not pass the server's type and size checks); PDFs and videos go
    // as they are when they fit [MAX_ATTACHMENT_SEND_BYTES].
    val isImage = forcedMimePrefix == "image/" || resolvedMime?.startsWith("image/") == true
    val isVideo = forcedMimePrefix == "video/" || resolvedMime?.startsWith("video/") == true
    val isPdf = resolvedMime == "application/pdf" || (resolvedMime == null && ext == "pdf")
    val file: ChatFilePayload? = when {
        textSnippet != null -> null
        isImage -> readScaledJpeg(resolver, uri)?.let { bytes ->
            ChatFilePayload(
                name = safeName.substringBeforeLast('.', safeName) + ".jpg",
                mimeType = "image/jpeg",
                base64 = Base64.encodeToString(bytes, Base64.NO_WRAP),
                byteCount = bytes.size,
            )
        }
        isPdf || isVideo -> readBytesUpTo(resolver, uri, MAX_ATTACHMENT_SEND_BYTES)?.let { bytes ->
            ChatFilePayload(
                name = safeName,
                mimeType = if (isPdf) "application/pdf" else resolvedMime ?: "video/mp4",
                base64 = Base64.encodeToString(bytes, Base64.NO_WRAP),
                byteCount = bytes.size,
            )
        }
        else -> null
    }
    return ChatAttachment(
        chipLabel = safeName,
        promptBlock = promptBlock,
        file = file,
        tooLarge = file == null && (isPdf || isVideo) && (sizeBytes ?: 0L) > MAX_ATTACHMENT_SEND_BYTES,
    )
}

/** Largest photo edge sent to the AI, in pixels. */
private const val MAX_IMAGE_EDGE_PX = 1600

/** JPEG quality for photos sent to the AI. */
private const val SENT_JPEG_QUALITY = 85

/** Largest PDF or video sent as bytes (the engine's 3 MB budget, `ENGINE_MAX_FILE_BYTES`). */
internal const val MAX_ATTACHMENT_SEND_BYTES = 3 * 1024 * 1024

/** [bitmap] as a base64 JPEG payload named [name], or null when encoding fails. */
internal fun jpegPayload(bitmap: Bitmap, name: String): ChatFilePayload? {
    return runCatching {
        val out = ByteArrayOutputStream()
        if (!bitmap.compress(Bitmap.CompressFormat.JPEG, SENT_JPEG_QUALITY, out)) return null
        val bytes = out.toByteArray()
        if (bytes.isEmpty()) return null
        ChatFilePayload(name, "image/jpeg", Base64.encodeToString(bytes, Base64.NO_WRAP), bytes.size)
    }.getOrNull()
}

/**
 * The photo at [uri] decoded at most [MAX_IMAGE_EDGE_PX] on its long edge and
 * encoded as JPEG; null when it cannot be decoded. On API 28+ `ImageDecoder`
 * also turns it upright from its EXIF orientation; older phones keep the
 * stored orientation.
 */
private fun readScaledJpeg(resolver: ContentResolver, uri: Uri): ByteArray? {
    return runCatching {
        val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val longEdge = maxOf(info.size.width, info.size.height)
                if (longEdge > MAX_IMAGE_EDGE_PX) {
                    val scale = MAX_IMAGE_EDGE_PX.toFloat() / longEdge
                    decoder.setTargetSize(
                        (info.size.width * scale).toInt().coerceAtLeast(1),
                        (info.size.height * scale).toInt().coerceAtLeast(1),
                    )
                }
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            val longEdge = maxOf(bounds.outWidth, bounds.outHeight)
            if (longEdge <= 0) return null
            var sample = 1
            while (longEdge / (sample * 2) >= MAX_IMAGE_EDGE_PX) sample *= 2
            val decoded = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            } ?: return null
            val edge = maxOf(decoded.width, decoded.height)
            if (edge > MAX_IMAGE_EDGE_PX) {
                val scale = MAX_IMAGE_EDGE_PX.toFloat() / edge
                Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * scale).toInt().coerceAtLeast(1),
                    (decoded.height * scale).toInt().coerceAtLeast(1),
                    true,
                )
            } else {
                decoded
            }
        }
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, SENT_JPEG_QUALITY, out)
        out.toByteArray().takeIf { it.isNotEmpty() }
    }.getOrNull()
}

/** Every byte at [uri] when there are at most [limit], otherwise null. */
private fun readBytesUpTo(resolver: ContentResolver, uri: Uri, limit: Int): ByteArray? {
    return runCatching {
        resolver.openInputStream(uri)?.use { stream ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(64 * 1024)
            var total = 0
            while (true) {
                val read = stream.read(buffer)
                if (read <= 0) break
                total += read
                if (total > limit) return null
                out.write(buffer, 0, read)
            }
            out.toByteArray().takeIf { it.isNotEmpty() }
        }
    }.getOrNull()
}

internal fun formatAttachmentSize(bytes: Long): String = when {
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
    else -> String.format(java.util.Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
}

internal class ChatAttachmentLaunchers(
    val launchDocumentPicker: () -> Unit,
    val launchPhotoPicker: () -> Unit,
    val launchVideoPicker: () -> Unit,
    val launchCameraCapture: () -> Unit,
)

@Composable
internal fun rememberChatAttachmentLaunchers(
    onAddAttachment: (ChatAttachment) -> Unit,
    onShowSnackbar: (String) -> Unit,
): ChatAttachmentLaunchers {
    val context = LocalContext.current
    val attachmentScope = rememberCoroutineScope()
    val defaultPhotoName = stringResource(R.string.chat_attachment_photo_default)
    val defaultVideoName = stringResource(R.string.chat_attachment_video_default)
    val defaultFileName = stringResource(R.string.chat_attachment_file_default)
    val cameraPhotoPrefix = stringResource(R.string.chat_attachment_camera_chip)
    val cameraDeniedMsg = stringResource(R.string.profile_camera_denied)
    val cameraUnavailableMsg = stringResource(R.string.profile_camera_unavailable)
    val attachmentReadFailedMsg = stringResource(R.string.chat_attachment_read_failed)
    val attachmentTooLargeMsg = stringResource(R.string.chat_attachment_too_large)

    fun handlePickedUri(uri: Uri?, fallbackName: String, forcedMimePrefix: String? = null) {
        if (uri == null) return
        attachmentScope.launch {
            val attachment = withContext(Dispatchers.IO) {
                readChatAttachmentFromUri(
                    context = context,
                    uri = uri,
                    fallbackName = fallbackName,
                    forcedMimePrefix = forcedMimePrefix,
                )
            }
            if (attachment != null) {
                onAddAttachment(attachment)
                if (attachment.tooLarge) onShowSnackbar(attachmentTooLargeMsg)
            } else {
                onShowSnackbar(attachmentReadFailedMsg)
            }
        }
    }

    val documentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        handlePickedUri(uri, fallbackName = defaultFileName)
    }
    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        handlePickedUri(uri, fallbackName = defaultPhotoName, forcedMimePrefix = "image/")
    }
    val videoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        handlePickedUri(uri, fallbackName = defaultVideoName, forcedMimePrefix = "video/")
    }
    val cameraPreviewLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicturePreview(),
    ) { bitmap ->
        if (bitmap != null) {
            val chipLabel = "$cameraPhotoPrefix (${bitmap.width}\u00d7${bitmap.height}).jpg"
            onAddAttachment(
                ChatAttachment(
                    chipLabel = chipLabel,
                    promptBlock = "[Attached camera photo: $chipLabel (${bitmap.width}x${bitmap.height} px)]",
                    file = jpegPayload(bitmap, chipLabel),
                ),
            )
        }
    }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (!granted) {
            onShowSnackbar(cameraDeniedMsg)
            return@rememberLauncherForActivityResult
        }
        try {
            cameraPreviewLauncher.launch(null)
        } catch (_: ActivityNotFoundException) {
            onShowSnackbar(cameraUnavailableMsg)
        } catch (_: Exception) {
            onShowSnackbar(cameraUnavailableMsg)
        }
    }
    return ChatAttachmentLaunchers(
        launchDocumentPicker = {
            try {
                documentLauncher.launch(arrayOf("*/*"))
            } catch (_: ActivityNotFoundException) {
                onShowSnackbar(attachmentReadFailedMsg)
            } catch (_: Exception) {
                onShowSnackbar(attachmentReadFailedMsg)
            }
        },
        launchPhotoPicker = {
            try {
                photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            } catch (_: ActivityNotFoundException) {
                onShowSnackbar(attachmentReadFailedMsg)
            } catch (_: Exception) {
                onShowSnackbar(attachmentReadFailedMsg)
            }
        },
        launchVideoPicker = {
            try {
                videoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
            } catch (_: ActivityNotFoundException) {
                onShowSnackbar(attachmentReadFailedMsg)
            } catch (_: Exception) {
                onShowSnackbar(attachmentReadFailedMsg)
            }
        },
        launchCameraCapture = {
            val granted = context.checkSelfPermission(Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
            if (!granted) {
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            } else {
                try {
                    cameraPreviewLauncher.launch(null)
                } catch (_: ActivityNotFoundException) {
                    onShowSnackbar(cameraUnavailableMsg)
                } catch (_: Exception) {
                    onShowSnackbar(cameraUnavailableMsg)
                }
            }
        },
    )
}

internal class ChatVoiceNoteController(
    val recorder: AudioNoteRecorder,
    val player: AudioNotePlayer,
    val recordingVoiceNote: Boolean,
    val pendingVoiceNote: Pair<java.io.File, ByteArray>?,
    val recordingSeconds: Int,
    val playingAudioPath: String?,
    val voiceRecordFailedMsg: String,
    val voiceTranscribeFailedMsg: String,
    val voiceNoteBusyMsg: String,
    val startRecording: () -> Unit,
    val cancelRecording: () -> Unit,
    val stopAndSend: (isBusy: Boolean, onSent: (java.io.File, ByteArray) -> Unit) -> Unit,
    val toggleAudio: (path: String, resolveSource: suspend (String) -> String?) -> Unit,
)

@Composable
internal fun rememberChatVoiceNoteController(
    onShowSnackbar: (String) -> Unit,
): ChatVoiceNoteController {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val voiceNoteRecorder = remember(context) {
        val cacheDir = context.cacheDir ?: java.io.File(System.getProperty("java.io.tmpdir") ?: ".")
        AudioNoteRecorder(cacheDir)
    }
    val audioNotePlayer = remember { AudioNotePlayer() }
    var recordingVoiceNote by remember { mutableStateOf(false) }
    var pendingVoiceNote by remember { mutableStateOf<Pair<java.io.File, ByteArray>?>(null) }
    var recordingSeconds by remember { mutableIntStateOf(0) }
    var playingAudioPath by remember { mutableStateOf<String?>(null) }
    val voiceRecordFailedMsg = stringResource(R.string.voice_note_record_failed)
    val voiceTranscribeFailedMsg = stringResource(R.string.voice_note_transcribe_failed)
    val voiceNoteBusyMsg = stringResource(R.string.voice_note_busy)

    DisposableEffect(Unit) {
        onDispose {
            voiceNoteRecorder.cancel()
            pendingVoiceNote?.first?.delete()
            pendingVoiceNote = null
            audioNotePlayer.stop()
        }
    }
    LaunchedEffect(recordingVoiceNote) {
        if (recordingVoiceNote) {
            recordingSeconds = 0
            while (true) {
                kotlinx.coroutines.delay(1_000L)
                recordingSeconds += 1
            }
        }
    }
    val voiceNotePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted && voiceNoteRecorder.start(context)) {
            recordingVoiceNote = true
        } else {
            onShowSnackbar(voiceRecordFailedMsg)
        }
    }
    return ChatVoiceNoteController(
        recorder = voiceNoteRecorder,
        player = audioNotePlayer,
        recordingVoiceNote = recordingVoiceNote,
        pendingVoiceNote = pendingVoiceNote,
        recordingSeconds = recordingSeconds,
        playingAudioPath = playingAudioPath,
        voiceRecordFailedMsg = voiceRecordFailedMsg,
        voiceTranscribeFailedMsg = voiceTranscribeFailedMsg,
        voiceNoteBusyMsg = voiceNoteBusyMsg,
        startRecording = {
            pendingVoiceNote?.first?.delete()
            pendingVoiceNote = null
            val granted = context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
            if (granted) {
                if (voiceNoteRecorder.start(context)) {
                    recordingVoiceNote = true
                } else {
                    onShowSnackbar(voiceRecordFailedMsg)
                }
            } else {
                voiceNotePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        },
        cancelRecording = {
            recordingVoiceNote = false
            voiceNoteRecorder.cancel()
            pendingVoiceNote?.first?.delete()
            pendingVoiceNote = null
        },
        stopAndSend = { isBusy, onSent ->
            val recorded = if (recordingVoiceNote) {
                recordingVoiceNote = false
                voiceNoteRecorder.stop()
            } else {
                pendingVoiceNote
            }
            if (recorded == null) {
                onShowSnackbar(voiceRecordFailedMsg)
            } else if (isBusy) {
                pendingVoiceNote = recorded
                onShowSnackbar(voiceNoteBusyMsg)
            } else {
                pendingVoiceNote = null
                val (file, bytes) = recorded
                onSent(file, bytes)
            }
        },
        toggleAudio = { path, resolveSource ->
            if (playingAudioPath == path) {
                audioNotePlayer.stop()
                playingAudioPath = null
            } else {
                scope.launch {
                    val source = resolveSource(path)
                    if (source != null) {
                        playingAudioPath = path
                        audioNotePlayer.play(source) {
                            if (playingAudioPath == path) playingAudioPath = null
                        }
                    }
                }
            }
        },
    )
}
