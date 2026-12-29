package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.auth.CAMERA_CAPTURE_DIR
import ai.duagenai.design.core.common.AudioNotePlayer
import ai.duagenai.design.core.common.AudioNoteRecorder
import ai.duagenai.design.core.data.ChatFilePayload
import ai.duagenai.design.core.data.ENGINE_MAX_FILES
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.FileProvider
import androidx.core.graphics.scale
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

/** Maximum characters read from a text attachment so user turns stay within `CHAT_USER_TURN_MAX_CHARS`. */
internal const val MAX_ATTACHMENT_TEXT_CHARS = 4_000

/** Maximum raw bytes read when inspecting a picked document or media URI. */
private const val MAX_ATTACHMENT_READ_BYTES = 32 * 1024

private val TEXT_ATTACHMENT_EXTENSIONS =
    setOf(
        "txt",
        "md",
        "markdown",
        "json",
        "csv",
        "tsv",
        "xml",
        "yaml",
        "yml",
        "html",
        "htm",
        "css",
        "js",
        "mjs",
        "ts",
        "tsx",
        "jsx",
        "kt",
        "kts",
        "java",
        "py",
        "sh",
        "sql",
        "toml",
        "ini",
        "cfg",
        "log",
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
        resolver
            .query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null,
            )?.use { cursor ->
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
    val rawName =
        displayName
            ?: uri.lastPathSegment
                ?.substringAfterLast('/')
                ?.substringAfterLast('\\')
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
            ?: fallbackName
    val safeName =
        rawName
            .replace('\n', ' ')
            .replace('\r', ' ')
            .trim()
            .ifEmpty { fallbackName }
    val resolvedMime =
        resolver.getType(uri)?.trim()?.takeIf { it.isNotEmpty() }
            ?: when {
                forcedMimePrefix == "image/" -> "image/jpeg"
                forcedMimePrefix == "video/" -> "video/mp4"
                else -> null
            }
    val ext = safeName.substringAfterLast('.', "").lowercase()
    val isTextLike =
        forcedMimePrefix == null && (
            resolvedMime?.startsWith("text/") == true ||
                resolvedMime == "application/json" ||
                resolvedMime == "application/xml" ||
                resolvedMime == "application/javascript" ||
                ext in TEXT_ATTACHMENT_EXTENSIONS
        )

    val textSnippet: String? =
        if (isTextLike) {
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

    val metaParts =
        buildList {
            resolvedMime?.let { add(it) }
            sizeBytes?.let { add(formatAttachmentSize(it)) }
        }
    val metaSuffix = if (metaParts.isNotEmpty()) " (${metaParts.joinToString(", ")})" else ""
    var promptBlock =
        if (!textSnippet.isNullOrBlank()) {
            "[Attached file: $safeName$metaSuffix]\n```\n$textSnippet\n```"
        } else {
            val kind =
                when {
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
    var exceededByteLimit = (isPdf || isVideo) && (sizeBytes ?: 0L) > MAX_ATTACHMENT_SEND_BYTES
    var previewImage: ImageBitmap? = null
    val file: ChatFilePayload? =
        when {
            textSnippet != null -> {
                null
            }

            isImage -> {
                readScaledJpeg(resolver, uri)?.let { bytes ->
                    previewImage = decodeAttachmentThumbnail(bytes)
                    promptBlock = keepSentPhoto(context.cacheDir, promptBlock, bytes)
                    ChatFilePayload(
                        name = safeName.substringBeforeLast('.', safeName) + ".jpg",
                        mimeType = "image/jpeg",
                        base64 = Base64.encodeToString(bytes, Base64.NO_WRAP),
                        byteCount = bytes.size,
                    )
                }
            }

            isPdf || isVideo -> {
                if (exceededByteLimit) {
                    null
                } else {
                    when (val readResult = readBytesUpTo(resolver, uri, MAX_ATTACHMENT_SEND_BYTES)) {
                        is ReadBytesResult.Success -> {
                            ChatFilePayload(
                                name = safeName,
                                mimeType = if (isPdf) "application/pdf" else resolvedMime ?: "video/mp4",
                                base64 = Base64.encodeToString(readResult.bytes, Base64.NO_WRAP),
                                byteCount = readResult.bytes.size,
                            )
                        }

                        ReadBytesResult.TooLarge -> {
                            exceededByteLimit = true
                            null
                        }

                        ReadBytesResult.Failed -> {
                            null
                        }
                    }
                }
            }

            else -> {
                null
            }
        }
    return ChatAttachment(
        chipLabel = safeName,
        promptBlock = promptBlock,
        file = file,
        tooLarge = file == null && (isPdf || isVideo) && exceededByteLimit,
        previewImage = previewImage,
    )
}

/** Largest edge (in pixels) for lightweight composer thumbnail previews. */
internal const val THUMBNAIL_MAX_EDGE_PX = 192

/** Largest photo edge sent to the AI, in pixels. */
private const val MAX_IMAGE_EDGE_PX = 1600

/** JPEG quality for photos sent to the AI. */
private const val SENT_JPEG_QUALITY = 85

/** Largest PDF or video sent as bytes (the engine's 3 MB budget, `ENGINE_MAX_FILE_BYTES`). */
internal const val MAX_ATTACHMENT_SEND_BYTES = 3 * 1024 * 1024

/** Creates a temporary JPEG file under `<cacheDir>/camera/` for `ActivityResultContracts.TakePicture`. */
internal fun createCameraCaptureFile(
    cacheDir: File,
    prefix: String = "camera_photo",
): File {
    val dir = File(cacheDir, CAMERA_CAPTURE_DIR).apply { mkdirs() }
    val safePrefix =
        prefix
            .filter { it.isLetterOrDigit() || it == '_' || it == '-' }
            .ifEmpty { "camera_photo" }
            .padEnd(3, '_')
    return File.createTempFile("${safePrefix}_", ".jpg", dir)
}

/** Resolves the `FileProvider` content URI for a temporary camera capture [file]. */
internal fun cameraCaptureUri(
    context: Context,
    file: File,
): Uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

/** Deletes a temporary camera capture file, ignoring I/O errors. */
internal fun deleteCameraCaptureFile(file: File?) {
    if (file != null) {
        runCatching { file.delete() }
    }
}

/**
 * Reads a captured camera photo from [file] via `readChatAttachmentFromUri` (which applies
 * EXIF orientation and 1600 px downscaling via [readScaledJpeg]) and always deletes [file].
 */
internal fun readCameraCaptureAttachment(
    context: Context,
    file: File,
    fallbackName: String,
    uriProvider: (Context, File) -> Uri = ::cameraCaptureUri,
): ChatAttachment? {
    return try {
        if (!file.exists() || file.length() <= 0L) return null
        val uri = uriProvider(context, file)
        val attachment =
            readChatAttachmentFromUri(
                context = context,
                uri = uri,
                fallbackName = fallbackName,
                forcedMimePrefix = "image/",
            )
        attachment?.takeIf { it.file != null }
    } finally {
        deleteCameraCaptureFile(file)
    }
}

/**
 * Decodes a lightweight Compose [ImageBitmap] thumbnail from encoded image [bytes],
 * subsampling so the long edge stays near [maxEdgePx] to keep composer memory low.
 */
internal fun decodeAttachmentThumbnail(
    bytes: ByteArray,
    maxEdgePx: Int = THUMBNAIL_MAX_EDGE_PX,
): ImageBitmap? {
    if (bytes.isEmpty() || maxEdgePx <= 0) return null
    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val longEdge = maxOf(bounds.outWidth, bounds.outHeight)
        if (longEdge <= 0) return null
        var sample = 1
        while (longEdge / (sample * 2) >= maxEdgePx) sample *= 2
        val decoded =
            BitmapFactory.decodeByteArray(
                bytes,
                0,
                bytes.size,
                BitmapFactory.Options().apply { inSampleSize = sample },
            ) ?: return null
        decoded.asImageBitmap()
    }.getOrNull()
}

/** Routes a resolved [ChatAttachment] to either the ViewModel queue or an error/size-limit snackbar. */
internal fun processResolvedAttachment(
    attachment: ChatAttachment?,
    onAddAttachment: (ChatAttachment) -> Unit,
    onShowSnackbar: (String) -> Unit,
    attachmentTooLargeMsg: String,
    attachmentReadFailedMsg: String,
) {
    when {
        attachment == null -> onShowSnackbar(attachmentReadFailedMsg)
        attachment.tooLarge -> onShowSnackbar(attachmentTooLargeMsg)
        else -> onAddAttachment(attachment)
    }
}

/**
 * The photo at [uri] decoded at most [MAX_IMAGE_EDGE_PX] on its long edge and
 * encoded as JPEG; null when it cannot be decoded. On API 28+ `ImageDecoder`
 * also turns it upright from its EXIF orientation; older phones keep the
 * stored orientation.
 */
private fun readScaledJpeg(
    resolver: ContentResolver,
    uri: Uri,
): ByteArray? {
    return runCatching {
        val bitmap =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                runCatching {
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
                }.getOrNull() ?: decodeScaledBitmapFallback(resolver, uri)
            } else {
                decodeScaledBitmapFallback(resolver, uri)
            } ?: return null
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, SENT_JPEG_QUALITY, out)
        out.toByteArray().takeIf { it.isNotEmpty() }
    }.getOrNull()
}

private fun decodeScaledBitmapFallback(
    resolver: ContentResolver,
    uri: Uri,
): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    val longEdge = maxOf(bounds.outWidth, bounds.outHeight)
    if (longEdge <= 0) return null
    var sample = 1
    while (longEdge / (sample * 2) >= MAX_IMAGE_EDGE_PX) sample *= 2
    val decoded =
        resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return null
    val edge = maxOf(decoded.width, decoded.height)
    return if (edge > MAX_IMAGE_EDGE_PX) {
        val scale = MAX_IMAGE_EDGE_PX.toFloat() / edge
        decoded.scale(
            (decoded.width * scale).toInt().coerceAtLeast(1),
            (decoded.height * scale).toInt().coerceAtLeast(1),
        )
    } else {
        decoded
    }
}

private sealed interface ReadBytesResult {
    data class Success(
        val bytes: ByteArray,
    ) : ReadBytesResult

    data object TooLarge : ReadBytesResult

    data object Failed : ReadBytesResult
}

/** Every byte at [uri] when there are at most [limit], [ReadBytesResult.TooLarge] if exceeded, or [ReadBytesResult.Failed]. */
private fun readBytesUpTo(
    resolver: ContentResolver,
    uri: Uri,
    limit: Int,
): ReadBytesResult {
    return runCatching {
        resolver.openInputStream(uri)?.use { stream ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(64 * 1024)
            var total = 0
            while (true) {
                val read = stream.read(buffer)
                if (read <= 0) break
                total += read
                if (total > limit) return ReadBytesResult.TooLarge
                out.write(buffer, 0, read)
            }
            val bytes = out.toByteArray()
            if (bytes.isNotEmpty()) ReadBytesResult.Success(bytes) else ReadBytesResult.Failed
        } ?: ReadBytesResult.Failed
    }.getOrElse { ReadBytesResult.Failed }
}

internal fun formatAttachmentSize(bytes: Long): String =
    when {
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
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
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

    var pendingCameraPath by rememberSaveable { mutableStateOf<String?>(null) }

    fun handlePickedUris(
        uris: List<Uri>,
        fallbackName: String,
        forcedMimePrefix: String? = null,
    ) {
        if (uris.isEmpty()) return
        attachmentScope.launch {
            for (uri in uris) {
                val attachment =
                    withContext(ioDispatcher) {
                        readChatAttachmentFromUri(
                            context = context,
                            uri = uri,
                            fallbackName = fallbackName,
                            forcedMimePrefix = forcedMimePrefix,
                        )
                    }
                processResolvedAttachment(
                    attachment = attachment,
                    onAddAttachment = onAddAttachment,
                    onShowSnackbar = onShowSnackbar,
                    attachmentTooLargeMsg = attachmentTooLargeMsg,
                    attachmentReadFailedMsg = attachmentReadFailedMsg,
                )
            }
        }
    }

    fun handlePickedUri(
        uri: Uri?,
        fallbackName: String,
        forcedMimePrefix: String? = null,
    ) {
        if (uri == null) return
        handlePickedUris(listOf(uri), fallbackName = fallbackName, forcedMimePrefix = forcedMimePrefix)
    }

    val documentLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.OpenDocument(),
        ) { uri ->
            handlePickedUri(uri, fallbackName = defaultFileName)
        }
    val photoPickerLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.PickMultipleVisualMedia(maxItems = ENGINE_MAX_FILES),
        ) { uris ->
            handlePickedUris(uris, fallbackName = defaultPhotoName, forcedMimePrefix = "image/")
        }
    val videoPickerLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.PickVisualMedia(),
        ) { uri ->
            handlePickedUri(uri, fallbackName = defaultVideoName, forcedMimePrefix = "video/")
        }
    val cameraLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.TakePicture(),
        ) { captured ->
            val file = pendingCameraPath?.let(::File)
            pendingCameraPath = null
            if (!captured || file == null) {
                if (file != null) {
                    attachmentScope.launch(ioDispatcher) {
                        deleteCameraCaptureFile(file)
                    }
                }
                return@rememberLauncherForActivityResult
            }
            attachmentScope.launch {
                val attachment =
                    withContext(ioDispatcher) {
                        readCameraCaptureAttachment(
                            context = context,
                            file = file,
                            fallbackName = "$cameraPhotoPrefix.jpg",
                        )
                    }
                processResolvedAttachment(
                    attachment = attachment,
                    onAddAttachment = onAddAttachment,
                    onShowSnackbar = onShowSnackbar,
                    attachmentTooLargeMsg = attachmentTooLargeMsg,
                    attachmentReadFailedMsg = attachmentReadFailedMsg,
                )
            }
        }

    fun launchFullResCamera() {
        val staleFile = pendingCameraPath?.let(::File)
        pendingCameraPath = null
        attachmentScope.launch {
            val prepared =
                withContext(ioDispatcher) {
                    deleteCameraCaptureFile(staleFile)
                    val cacheDir = context.cacheDir ?: File(System.getProperty("java.io.tmpdir") ?: ".")
                    var captureFile: File? = null
                    try {
                        val file = createCameraCaptureFile(cacheDir, prefix = cameraPhotoPrefix)
                        captureFile = file
                        val outputUri = cameraCaptureUri(context, file)
                        file to outputUri
                    } catch (_: Exception) {
                        deleteCameraCaptureFile(captureFile)
                        null
                    }
                }
            if (prepared == null) {
                onShowSnackbar(cameraUnavailableMsg)
                return@launch
            }
            val (file, outputUri) = prepared
            val superseded = pendingCameraPath?.let(::File)
            if (superseded != null) {
                attachmentScope.launch(ioDispatcher) { deleteCameraCaptureFile(superseded) }
            }
            pendingCameraPath = file.absolutePath
            try {
                cameraLauncher.launch(outputUri)
            } catch (_: ActivityNotFoundException) {
                pendingCameraPath = null
                attachmentScope.launch(ioDispatcher) { deleteCameraCaptureFile(file) }
                onShowSnackbar(cameraUnavailableMsg)
            } catch (_: Exception) {
                pendingCameraPath = null
                attachmentScope.launch(ioDispatcher) { deleteCameraCaptureFile(file) }
                onShowSnackbar(cameraUnavailableMsg)
            }
        }
    }

    val cameraPermissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission(),
        ) { granted ->
            if (!granted) {
                onShowSnackbar(cameraDeniedMsg)
                return@rememberLauncherForActivityResult
            }
            launchFullResCamera()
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
            val granted =
                context.checkSelfPermission(Manifest.permission.CAMERA) ==
                    PackageManager.PERMISSION_GRANTED
            if (!granted) {
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            } else {
                launchFullResCamera()
            }
        },
    )
}

@Stable
internal class ChatVoiceNoteController(
    val recorder: AudioNoteRecorder,
    val player: AudioNotePlayer,
    private val context: Context,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    voiceRecordFailedMsg: String,
    voiceTranscribeFailedMsg: String,
    voiceNoteBusyMsg: String,
    onShowSnackbar: (String) -> Unit,
    requestRecordAudioPermission: () -> Unit,
) {
    private val recorderMutex = Mutex()
    private val playerMutex = Mutex()
    private val cleanupScope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private var recorderGeneration = 0L
    private var playbackToken = 0L
    private var disposed = false

    var recordingVoiceNote by mutableStateOf(false)
        internal set
    var pendingVoiceNote by mutableStateOf<Pair<File, ByteArray>?>(null)
        internal set
    var recordingSeconds by mutableIntStateOf(0)
        internal set
    var playingAudioPath by mutableStateOf<String?>(null)
        internal set

    var voiceRecordFailedMsg: String = voiceRecordFailedMsg
        internal set
    var voiceTranscribeFailedMsg: String = voiceTranscribeFailedMsg
        internal set
    var voiceNoteBusyMsg: String = voiceNoteBusyMsg
        internal set
    internal var onShowSnackbar: (String) -> Unit = onShowSnackbar
    internal var requestRecordAudioPermission: () -> Unit = requestRecordAudioPermission

    private fun startRecorderAsync(stalePending: File?) {
        val gen = ++recorderGeneration
        scope.launch {
            val started =
                recorderMutex.withLock {
                    withContext(ioDispatcher) {
                        runCatching { stalePending?.delete() }
                        if (disposed || gen != recorderGeneration) false else recorder.start(context)
                    }
                }
            if (disposed || gen != recorderGeneration) return@launch
            if (started) {
                recordingVoiceNote = true
            } else {
                onShowSnackbar(voiceRecordFailedMsg)
            }
        }
    }

    val startRecording: () -> Unit = {
        val stalePending = pendingVoiceNote?.first
        pendingVoiceNote = null
        val granted =
            context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        if (granted) {
            startRecorderAsync(stalePending)
        } else {
            if (stalePending != null) {
                cleanupScope.launch {
                    recorderMutex.withLock {
                        runCatching { stalePending.delete() }
                    }
                }
            }
            this.requestRecordAudioPermission()
        }
    }

    val cancelRecording: () -> Unit = {
        recordingVoiceNote = false
        val stalePending = pendingVoiceNote?.first
        pendingVoiceNote = null
        ++recorderGeneration
        cleanupScope.launch {
            recorderMutex.withLock {
                recorder.cancel()
                runCatching { stalePending?.delete() }
            }
        }
    }

    val stopAndSend: (isBusy: Boolean, onSent: (File, ByteArray) -> Unit) -> Unit = { isBusy, onSent ->
        if (recordingVoiceNote) {
            recordingVoiceNote = false
            val gen = ++recorderGeneration
            scope.launch {
                val recorded =
                    recorderMutex.withLock {
                        withContext(ioDispatcher) {
                            recorder.stop()
                        }
                    }
                if (disposed || gen != recorderGeneration) {
                    if (recorded != null) {
                        cleanupScope.launch {
                            recorderMutex.withLock {
                                runCatching { recorded.first.delete() }
                            }
                        }
                    }
                    return@launch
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
            }
        } else {
            val recorded = pendingVoiceNote
            if (recorded == null) {
                this.onShowSnackbar(this.voiceRecordFailedMsg)
            } else if (isBusy) {
                this.onShowSnackbar(this.voiceNoteBusyMsg)
            } else {
                pendingVoiceNote = null
                val (file, bytes) = recorded
                onSent(file, bytes)
            }
        }
    }

    val toggleAudio: (path: String, resolveSource: suspend (String) -> String?) -> Unit = { path, resolveSource ->
        if (playingAudioPath == path) {
            val token = ++playbackToken
            playingAudioPath = null
            cleanupScope.launch {
                playerMutex.withLock {
                    if (token == playbackToken || disposed) {
                        player.stop()
                    }
                }
            }
        } else {
            val token = ++playbackToken
            scope.launch {
                val source = resolveSource(path)
                if (disposed || token != playbackToken || source == null) return@launch
                playingAudioPath = path
                playerMutex.withLock {
                    withContext(ioDispatcher) {
                        if (!disposed && token == playbackToken) {
                            player.play(source) {
                                scope.launch {
                                    if (!disposed && token == playbackToken && playingAudioPath == path) {
                                        playingAudioPath = null
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    internal fun onPermissionResult(granted: Boolean) {
        if (!granted) {
            onShowSnackbar(voiceRecordFailedMsg)
            return
        }
        startRecorderAsync(stalePending = null)
    }

    internal fun dispose() {
        disposed = true
        ++recorderGeneration
        ++playbackToken
        recordingVoiceNote = false
        playingAudioPath = null
        val stalePending = pendingVoiceNote?.first
        pendingVoiceNote = null
        cleanupScope.launch {
            recorderMutex.withLock {
                recorder.cancel()
                runCatching { stalePending?.delete() }
            }
        }
        cleanupScope.launch {
            playerMutex.withLock {
                player.stop()
            }
        }
    }
}

@Composable
internal fun rememberChatVoiceNoteController(
    onShowSnackbar: (String) -> Unit,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
): ChatVoiceNoteController {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val voiceRecordFailedMsg = stringResource(R.string.voice_note_record_failed)
    val voiceTranscribeFailedMsg = stringResource(R.string.voice_note_transcribe_failed)
    val voiceNoteBusyMsg = stringResource(R.string.voice_note_busy)

    val controller =
        remember(context, scope, ioDispatcher) {
            val cacheDir = context.cacheDir ?: File(System.getProperty("java.io.tmpdir") ?: ".")
            ChatVoiceNoteController(
                recorder = AudioNoteRecorder(cacheDir),
                player = AudioNotePlayer(),
                context = context,
                scope = scope,
                ioDispatcher = ioDispatcher,
                voiceRecordFailedMsg = voiceRecordFailedMsg,
                voiceTranscribeFailedMsg = voiceTranscribeFailedMsg,
                voiceNoteBusyMsg = voiceNoteBusyMsg,
                onShowSnackbar = onShowSnackbar,
                requestRecordAudioPermission = {},
            )
        }

    val voiceNotePermissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission(),
        ) { granted ->
            controller.onPermissionResult(granted)
        }

    controller.voiceRecordFailedMsg = voiceRecordFailedMsg
    controller.voiceTranscribeFailedMsg = voiceTranscribeFailedMsg
    controller.voiceNoteBusyMsg = voiceNoteBusyMsg
    controller.onShowSnackbar = onShowSnackbar
    controller.requestRecordAudioPermission = {
        voiceNotePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    DisposableEffect(controller) {
        onDispose {
            controller.dispose()
        }
    }
    LaunchedEffect(controller, controller.recordingVoiceNote) {
        if (controller.recordingVoiceNote) {
            controller.recordingSeconds = 0
            while (true) {
                kotlinx.coroutines.delay(1_000L)
                controller.recordingSeconds += 1
            }
        }
    }
    return controller
}
