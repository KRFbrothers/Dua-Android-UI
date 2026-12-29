package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.TeamilyDarkPalette
import ai.duagenai.design.core.ui.DuaIcons
import android.content.ClipData
import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LocalPinnableContainer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Long edge of the opened photo: the kept file is never larger. */
private const val OPEN_PHOTO_EDGE_PX = 1600
private const val MAX_PHOTO_ZOOM = 5f
private const val DOUBLE_TAP_ZOOM = 2.5f

/** The album Save puts photos in, under Pictures. */
private const val GALLERY_ALBUM = "Dua Gen AI"

/** How far the opened photo is zoomed and moved; at [scale] 1 the whole photo shows. */
internal data class PhotoZoom(
    val scale: Float = 1f,
    val offset: Offset = Offset.Zero,
) {
    /** Zooms by [zoom] around [centroid] and moves by [pan], without letting the photo leave a view of [size]. */
    fun moved(
        centroid: Offset,
        pan: Offset,
        zoom: Float,
        size: Size,
    ): PhotoZoom {
        val next = (scale * zoom).coerceIn(1f, MAX_PHOTO_ZOOM)
        val fromCenter = centroid - Offset(size.width / 2, size.height / 2)
        val raw = (offset - fromCenter) * (next / scale) + fromCenter + pan
        val maxX = size.width * (next - 1) / 2
        val maxY = size.height * (next - 1) / 2
        return PhotoZoom(next, Offset(raw.x.coerceIn(-maxX, maxX), raw.y.coerceIn(-maxY, maxY)))
    }
}

/** Copies [photo] into the phone's gallery. Only Android 10 and later allow it without asking for a permission. */
@RequiresApi(Build.VERSION_CODES.Q)
internal fun savePhotoToGallery(
    resolver: ContentResolver,
    photo: File,
    name: String,
): Boolean {
    val values =
        ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name.substringBeforeLast('.') + ".jpg")
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/$GALLERY_ALBUM")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
    val uri =
        runCatching { resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) }.getOrNull()
            ?: return false
    return runCatching {
        checkNotNull(resolver.openOutputStream(uri)).use { out -> photo.inputStream().use { it.copyTo(out) } }
        resolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
    }.onFailure { runCatching { resolver.delete(uri, null, null) } }.isSuccess
}

/** Opens the phone's share sheet with [photo]; false when it cannot. */
private fun sharePhoto(
    context: Context,
    photo: File,
    name: String,
    title: String,
): Boolean =
    runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photo, name)
        val send =
            Intent(Intent.ACTION_SEND).apply {
                type = "image/jpeg"
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newRawUri(name, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        context.startActivity(Intent.createChooser(send, title))
    }.isSuccess

/**
 * A message's photos on the whole screen, [first] in front and the others a swipe away. Always on the dark canvas so
 * their own colours stand out.
 */
@Composable
internal fun SentPhotoViewer(
    photos: List<SentAttachment>,
    first: SentAttachment,
    preview: ImageBitmap?,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val pager = rememberPagerState(initialPage = photos.indexOf(first).coerceAtLeast(0)) { photos.size }
    var zoom by remember(pager.currentPage) { mutableStateOf(PhotoZoom()) }
    val photo = photos[pager.currentPage]
    val file = sentPhotoFile(context.cacheDir, photo.line)
    val shareTitle = stringResource(R.string.chat_photo_share_cd)
    val shareFailed = stringResource(R.string.agent_share_failed)
    val saved = stringResource(R.string.chat_photo_saved)
    val saveFailed = stringResource(R.string.chat_photo_save_failed)
    // The photo opens from a row of the chat list. A reply can scroll that row away, which would close the photo.
    val row = LocalPinnableContainer.current
    DisposableEffect(row) {
        val pin = row?.pin()
        onDispose { pin?.release() }
    }
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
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
                    .testTag("chat_photo_viewer"),
            ) {
                HorizontalPager(pager, Modifier.fillMaxSize(), userScrollEnabled = zoom.scale == 1f) { page ->
                    OpenPhoto(
                        photo = photos[page],
                        preview = preview.takeIf { photos[page] == first },
                        zoom = { if (page == pager.currentPage) zoom else PhotoZoom() },
                        onZoom = { if (page == pager.currentPage) zoom = it },
                    )
                }
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .safeDrawingPadding()
                            .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ViewerButton(DuaIcons.X, stringResource(R.string.chat_photo_close_cd), onClose)
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        if (zoom.scale == 1f) {
                            Text(
                                text = photo.name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.MiddleEllipsis,
                            )
                            if (photos.size > 1) {
                                Text(
                                    stringResource(R.string.chat_photo_position, pager.currentPage + 1, photos.size),
                                    style = DuaGenAITextStyles.meta,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        ViewerButton(DuaIcons.Download, stringResource(R.string.chat_photo_save_cd)) {
                            scope.launch {
                                val done =
                                    withContext(Dispatchers.IO) {
                                        savePhotoToGallery(context.contentResolver, file, photo.name)
                                    }
                                snackbar.showSnackbar(if (done) saved else saveFailed)
                            }
                        }
                    }
                    ViewerButton(DuaIcons.Share2, shareTitle) {
                        if (!sharePhoto(context, file, photo.name, shareTitle)) {
                            scope.launch { snackbar.showSnackbar(shareFailed) }
                        }
                    }
                }
                SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).safeDrawingPadding())
            }
        }
    }
}

@Composable
private fun ViewerButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        modifier =
            Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Icon(icon, label, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSurface)
    }
}

/** One page: the whole photo, with pinch, drag and double-tap zoom. */
@Composable
private fun OpenPhoto(
    photo: SentAttachment,
    preview: ImageBitmap?,
    zoom: () -> PhotoZoom,
    onZoom: (PhotoZoom) -> Unit,
) {
    val cacheDir = LocalContext.current.cacheDir
    val currentZoom by rememberUpdatedState(zoom)
    val currentOnZoom by rememberUpdatedState(onZoom)
    var image by remember(photo) { mutableStateOf(preview) }
    LaunchedEffect(photo) {
        val full =
            withContext(Dispatchers.IO) {
                val file = sentPhotoFile(cacheDir, photo.line)
                runCatching { decodeAttachmentThumbnail(file.readBytes(), OPEN_PHOTO_EDGE_PX) }.getOrNull()
            }
        if (full != null) image = full
    }
    val bitmap = image ?: return
    Image(
        bitmap = bitmap,
        contentDescription = stringResource(R.string.chat_sent_photo_cd, photo.name),
        modifier =
            Modifier
                .fillMaxSize()
                .pointerInput(photo) {
                    detectTapGestures(onDoubleTap = { tap ->
                        val now = currentZoom()
                        currentOnZoom(
                            if (now.scale >
                                1f
                            ) {
                                PhotoZoom()
                            } else {
                                now.moved(tap, Offset.Zero, DOUBLE_TAP_ZOOM, size.toSize())
                            },
                        )
                    })
                }.pointerInput(photo) {
                    // One finger on a photo that is not zoomed is left alone, so it swipes to the next photo.
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        var dragged = Offset.Zero
                        do {
                            val event = awaitPointerEvent()
                            val fingers = event.changes.count { it.pressed }
                            val centroid = event.calculateCentroid(useCurrent = false)
                            val pan = event.calculatePan()
                            dragged += pan
                            val moves =
                                fingers > 1 ||
                                    (currentZoom().scale > 1f && dragged.getDistance() > viewConfiguration.touchSlop)
                            if (moves && centroid != Offset.Unspecified) {
                                currentOnZoom(currentZoom().moved(centroid, pan, event.calculateZoom(), size.toSize()))
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        } while (fingers > 0)
                    }
                }.graphicsLayer {
                    val now = zoom()
                    scaleX = now.scale
                    scaleY = now.scale
                    translationX = now.offset.x
                    translationY = now.offset.y
                }.safeDrawingPadding()
                .padding(top = 72.dp),
        contentScale = ContentScale.Fit,
    )
}
