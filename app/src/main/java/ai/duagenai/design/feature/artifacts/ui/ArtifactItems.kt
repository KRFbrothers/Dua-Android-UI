package ai.duagenai.design.feature.artifacts.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.auth.thumbnailCache
import ai.duagenai.design.core.common.artifactTime
import ai.duagenai.design.core.common.chatPreviewText
import ai.duagenai.design.core.common.formatChatTime
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuagenAIShapeTokens
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.model.ArtifactItem
import ai.duagenai.design.core.ui.DuaDivider
import ai.duagenai.design.core.ui.DuaIcons
import ai.duagenai.design.core.ui.SpaceAction
import ai.duagenai.design.core.ui.artifactContentDescription
import ai.duagenai.design.core.ui.isLargeText
import ai.duagenai.design.core.ui.minTouchTarget
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * One canvas as a row: the type tile or the picture, the title, then what it is and when it was
 * opened or made ("Web page · 29 Dec"), and the pin. A hairline under it, no card.
 *
 * The whole row opens the canvas; press and hold opens its actions ([artifactActions]). With large
 * text the title takes two lines.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ArtifactRow(
    artifact: ArtifactItem,
    bookmarked: Boolean,
    onToggleBookmark: () -> Unit,
    onOpen: () -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    val rowCd = artifactContentDescription(artifact.title, artifact.type, artifact.altText)
    val optionsLongClickLabel = stringResource(R.string.artifacts_options_long_click_label)
    val largeText = isLargeText()

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .background(teamilyPalette().listCanvas),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .combinedClickable(
                        role = Role.Button,
                        onLongClickLabel = optionsLongClickLabel,
                        onClick = onOpen,
                        onLongClick = onLongPress,
                    ).semantics { contentDescription = rowCd }
                    .padding(vertical = spacing.s12),
            verticalAlignment = if (largeText) Alignment.Top else Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.s12),
        ) {
            ArtifactTypeTile(artifact = artifact)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                Text(
                    text = artifact.title,
                    style = DuaGenAITextStyles.chatRowName,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = if (largeText) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                )
                ArtifactMetaLine(artifact = artifact)
            }
            ArtifactBookmarkButton(
                artifact = artifact,
                bookmarked = bookmarked,
                onToggle = onToggleBookmark,
                // The icon ends at the row's edge; its touch box goes past it.
                modifier = Modifier.offset(x = spacing.s14),
            )
        }
        DuaDivider()
    }
}

/**
 * One canvas as a big card, the Previews view and My Artifacts: its picture, or the first words of
 * its text, with the pin on top, then the same title and line as [ArtifactRow].
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ArtifactCard(
    artifact: ArtifactItem,
    bookmarked: Boolean,
    onToggleBookmark: () -> Unit,
    onOpen: () -> Unit,
    onLongPress: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    val scheme = MaterialTheme.colorScheme
    val cardCd = artifactContentDescription(artifact.title, artifact.type, artifact.altText)
    val optionsLongClickLabel = stringResource(R.string.artifacts_options_long_click_label)
    val preview = remember(artifact.preview) { chatPreviewText(artifact.preview) }

    Surface(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(DuagenAIShapeTokens.card)
                .combinedClickable(
                    role = Role.Button,
                    onLongClickLabel = optionsLongClickLabel,
                    onClick = onOpen,
                    onLongClick = onLongPress,
                ).semantics { contentDescription = cardCd },
        shape = DuagenAIShapeTokens.card,
        color = scheme.surface,
        border = BorderStroke(sizes.strokeThin, palette.border),
    ) {
        Column {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(ArtifactPreviewHeight)
                        .background(scheme.surfaceVariant),
            ) {
                if (preview.isNotBlank()) {
                    Text(
                        text = preview,
                        style = DuaGenAITextStyles.chatReply,
                        color = scheme.onSurfaceVariant,
                        overflow = TextOverflow.Ellipsis,
                        // The right side stays clear for the pin.
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .padding(
                                    start = spacing.s20,
                                    top = spacing.s20,
                                    end = sizes.touchTarget + spacing.xxl,
                                    bottom = spacing.lg,
                                ),
                    )
                } else {
                    Icon(
                        imageVector = artifactTypeIcon(artifact),
                        contentDescription = null,
                        tint = palette.accentText,
                        modifier = Modifier.align(Alignment.Center).size(sizes.iconXxl),
                    )
                }
                // A stored or linked picture covers the words once it has loaded.
                ArtifactThumbnail(artifact = artifact, large = true, modifier = Modifier.matchParentSize())
                Surface(
                    shape = CircleShape,
                    color = palette.bgGlassA11y,
                    modifier = Modifier.align(Alignment.TopEnd).padding(spacing.md),
                ) {
                    ArtifactBookmarkButton(
                        artifact = artifact,
                        bookmarked = bookmarked,
                        onToggle = onToggleBookmark,
                    )
                }
            }
            DuaDivider()
            Column(
                modifier = Modifier.padding(horizontal = spacing.lg, vertical = spacing.s12),
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                Text(
                    text = artifact.title,
                    style = DuaGenAITextStyles.chatRowName,
                    color = scheme.onSurface,
                    maxLines = if (isLargeText()) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                )
                ArtifactMetaLine(artifact = artifact)
            }
        }
    }
}

/** A canvas in the Pinned row: its tile and the pin, the title on two lines, then the same line as [ArtifactRow]. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PinnedArtifactTile(
    artifact: ArtifactItem,
    onUnpin: () -> Unit,
    onOpen: () -> Unit,
    onLongPress: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val tileCd = artifactContentDescription(artifact.title, artifact.type, artifact.altText)
    Surface(
        modifier =
            Modifier
                .width(if (isLargeText()) PinnedTileWidthLargeText else PinnedTileWidth)
                .clip(DuagenAIShapeTokens.card)
                .combinedClickable(
                    role = Role.Button,
                    onLongClickLabel = stringResource(R.string.artifacts_options_long_click_label),
                    onClick = onOpen,
                    onLongClick = onLongPress,
                ).semantics { contentDescription = tileCd }
                .testTag("artifact_pinned_tile"),
        shape = DuagenAIShapeTokens.card,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(LocalDuaGenAISizes.current.strokeThin, teamilyPalette().border),
    ) {
        Column(
            modifier = Modifier.padding(spacing.s12),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = spacing.xs),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ArtifactTypeTile(artifact = artifact)
                ArtifactBookmarkButton(artifact = artifact, bookmarked = true, onToggle = onUnpin)
            }
            Text(
                text = artifact.title,
                style = DuaGenAITextStyles.chatRowName,
                color = MaterialTheme.colorScheme.onSurface,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            ArtifactMetaLine(artifact = artifact)
        }
    }
}

/**
 * The top of the Canvases list (owner decision 2 Jan 2027): the pinned canvases as tiles that scroll
 * sideways to the screen's edge, then the "All canvases" label when more canvases follow.
 */
@Composable
internal fun PinnedArtifacts(
    pinned: List<ArtifactItem>,
    moreBelow: Boolean,
    onUnpin: (String) -> Unit,
    onOpen: (String) -> Unit,
    onLongPress: (String) -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    Column(verticalArrangement = Arrangement.spacedBy(spacing.smd)) {
        ArtifactSectionLabel(stringResource(R.string.artifacts_filter_saved))
        LazyRow(
            modifier = Modifier.pastGutter(spacing.gutter).testTag("artifacts_pinned"),
            contentPadding = PaddingValues(horizontal = spacing.gutter),
            horizontalArrangement = Arrangement.spacedBy(spacing.s12),
        ) {
            items(pinned, key = { it.id }) { artifact ->
                PinnedArtifactTile(
                    artifact = artifact,
                    onUnpin = { onUnpin(artifact.id) },
                    onOpen = { onOpen(artifact.id) },
                    onLongPress = { onLongPress(artifact.id) },
                )
            }
        }
        if (moreBelow) ArtifactSectionLabel(stringResource(R.string.artifacts_section_all))
    }
}

@Composable
private fun ArtifactSectionLabel(text: String) {
    Text(
        text = text,
        style = DuaGenAITextStyles.listSection,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(top = LocalDuaGenAISpacing.current.smd).semantics { heading() },
    )
}

/** Draws past the list's own side padding, so a row that scrolls sideways reaches both edges of the screen. */
private fun Modifier.pastGutter(gutter: Dp): Modifier =
    layout { measurable, constraints ->
        val side = gutter.roundToPx()
        val width = constraints.maxWidth + side * 2
        val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
        layout(constraints.maxWidth, placeable.height) { placeable.place(-side, 0) }
    }

private val PinnedTileWidth = 156.dp
private val PinnedTileWidthLargeText = 208.dp

/** The top of a big card. */
private val ArtifactPreviewHeight = 212.dp

/** The pin, in the accent when it is on. It is the server's bookmark (`saved`). */
@Composable
private fun ArtifactBookmarkButton(
    artifact: ArtifactItem,
    bookmarked: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cd =
        stringResource(
            if (bookmarked) R.string.artifacts_bookmark_remove_cd else R.string.artifacts_bookmark_add_cd,
            artifact.title,
        )
    IconButton(
        onClick = onToggle,
        modifier = modifier.minTouchTarget().semantics { contentDescription = cd },
    ) {
        Icon(
            imageVector = if (bookmarked) DuaIcons.PinFilled else DuaIcons.Pin,
            contentDescription = null,
            tint = if (bookmarked) teamilyPalette().accentText else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(LocalDuaGenAISizes.current.iconBase),
        )
    }
}

/** What it is and its date, "Document · 25 Dec": the day it was last opened, else the day it was made. */
@Composable
private fun ArtifactMetaLine(artifact: ArtifactItem) {
    val date =
        remember(artifact.openedAt, artifact.createdAt, artifact.timestamp) {
            artifact.openedAt?.takeIf { it.isNotBlank() }?.let { formatChatTime(it) } ?: artifactTime(artifact)
        }
    Text(
        text =
            listOf(artifactTypeLabel(artifact.type), date)
                .filter { it.isNotBlank() }
                .joinToString(stringResource(R.string.meta_separator)),
        style = DuaGenAITextStyles.supportingText,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = if (isLargeText()) 2 else 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** The server's type in the owner's words: both of its names for a page read "Web page". */
@Composable
internal fun artifactTypeLabel(type: String): String =
    if (type.equals("Webpage", ignoreCase = true) || type.equals("Website", ignoreCase = true)) {
        stringResource(R.string.artifacts_type_web_page)
    } else {
        type
    }

/** The icon of what a canvas is, by the server's fixed kind first and its label second. */
internal fun artifactTypeIcon(artifact: ArtifactItem): ImageVector {
    val type = artifact.type.lowercase()
    return when {
        artifact.kind == "website" || type == "webpage" || type == "website" -> DuaIcons.Globe
        artifact.kind == "slides" || type == "slides" -> DuaIcons.Presentation
        artifact.kind == "image" || type == "image" -> DuaIcons.Image
        artifact.kind == "code" || type == "code" -> DuaIcons.Code2
        type == "video" -> DuaIcons.Video
        type == "link" -> DuaIcons.Link
        else -> DuaIcons.FileText
    }
}

/**
 * The press-and-hold actions of a canvas, for a `SpaceActionSheet`. An action that cannot work for
 * this canvas is left out: Download needs a file, Open source chat a chat.
 */
@Composable
internal fun artifactActions(
    artifact: ArtifactItem,
    bookmarked: Boolean,
    onToggleBookmark: () -> Unit,
    onRename: () -> Unit,
    onShare: () -> Unit,
    onDownload: () -> Unit,
    onVersions: () -> Unit,
    onOpenSourceChat: (() -> Unit)?,
    onDelete: () -> Unit,
): List<SpaceAction> =
    listOfNotNull(
        SpaceAction(
            icon = if (bookmarked) DuaIcons.PinFilled else DuaIcons.Pin,
            label =
                stringResource(
                    if (bookmarked) R.string.artifacts_action_unsave else R.string.artifacts_action_save,
                ),
            tag = "artifact_action_save",
            onClick = onToggleBookmark,
        ),
        SpaceAction(
            icon = DuaIcons.Pencil,
            label = stringResource(R.string.artifacts_action_rename),
            contentDescription = stringResource(R.string.artifacts_rename_cd, artifact.title),
            tag = "artifact_action_rename",
            onClick = onRename,
        ),
        SpaceAction(
            icon = DuaIcons.Share2,
            label = stringResource(R.string.artifacts_action_share),
            contentDescription = stringResource(R.string.artifacts_share_cd, artifact.title),
            tag = "artifact_action_share",
            onClick = onShare,
        ),
        if (artifact.url.isNullOrBlank() && artifact.filePath.isNullOrBlank()) {
            null
        } else {
            SpaceAction(
                icon = DuaIcons.Download,
                label = stringResource(R.string.artifacts_action_download),
                tag = "artifact_action_download",
                onClick = onDownload,
            )
        },
        SpaceAction(
            icon = DuaIcons.History,
            label = stringResource(R.string.artifacts_versions_title),
            tag = "artifact_action_versions",
            onClick = onVersions,
        ),
        onOpenSourceChat?.let {
            SpaceAction(
                icon = DuaIcons.MessageSquare,
                label = stringResource(R.string.space_open_source_chat),
                tag = "artifact_action_source_chat",
                onClick = it,
            )
        },
        SpaceAction(
            icon = DuaIcons.Trash2,
            label = stringResource(R.string.action_delete),
            contentDescription = stringResource(R.string.artifacts_delete_cd, artifact.title),
            tag = "artifact_action_delete",
            destructive = true,
            onClick = onDelete,
        ),
    )

/** Pictures here are small: a body over this is not decoded. */
private const val THUMBNAIL_MAX_BYTES = 5 * 1024 * 1024

/** The short side a row's picture is decoded to, and a big card's, in pixels. */
private const val THUMBNAIL_SMALL_PX = 256
private const val THUMBNAIL_LARGE_PX = 480

/**
 * The artifact's image ([ArtifactItem.thumbnailUrl]), cropped to fill [modifier]. Draws nothing while
 * it loads, when there is no link, or when the download fails, so the type glyph underneath shows.
 * The link is fetched with no credentials: it is a signed Storage link or the image's own https url.
 */
@Composable
internal fun ArtifactThumbnail(
    artifact: ArtifactItem,
    modifier: Modifier = Modifier,
    /** A big card or the whole page: decoded larger than a row's tile, with half the memory per pixel. */
    large: Boolean = false,
    contentScale: ContentScale = ContentScale.Crop,
) {
    val url = artifact.thumbnailUrl ?: return
    val key = (artifact.filePath ?: url) + if (large) "#large" else ""
    var bitmap by remember(key) { mutableStateOf(thumbnailCache.get(key)) }
    LaunchedEffect(key) {
        if (bitmap != null) return@LaunchedEffect
        val loaded = withContext(Dispatchers.IO) { downloadThumbnail(url, large) } ?: return@LaunchedEffect
        thumbnailCache.put(key, loaded)
        bitmap = loaded
    }
    bitmap?.let {
        Image(
            bitmap = it,
            contentDescription = null,
            contentScale = contentScale,
            modifier = modifier.testTag("artifact_thumbnail_${artifact.id}"),
        )
    }
}

/** Downloads and decodes one https image, scaled down for a tile or a [large] card. Null on any failure. */
private fun downloadThumbnail(
    url: String,
    large: Boolean,
): ImageBitmap? {
    if (!url.startsWith("https://")) return null
    return try {
        val connection =
            (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 15_000
                instanceFollowRedirects = false
            }
        try {
            if (connection.responseCode !in 200..299) return null
            val bytes =
                connection.inputStream.use { input ->
                    val out = ByteArrayOutputStream()
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        out.write(buffer, 0, read)
                        if (out.size() > THUMBNAIL_MAX_BYTES) return null
                    }
                    out.toByteArray()
                }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            val side = if (large) THUMBNAIL_LARGE_PX else THUMBNAIL_SMALL_PX
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= side && bounds.outHeight / (sample * 2) >= side) sample *= 2
            val options =
                BitmapFactory.Options().apply {
                    inSampleSize = sample
                    if (large) inPreferredConfig = Bitmap.Config.RGB_565
                }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)?.asImageBitmap()
        } finally {
            connection.disconnect()
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
}

/** The row's 44dp tile: the icon of its type, or its picture once that has loaded. */
@Composable
private fun ArtifactTypeTile(artifact: ArtifactItem) {
    val palette = teamilyPalette()
    val sizes = LocalDuaGenAISizes.current
    Box(
        modifier =
            Modifier
                .size(sizes.spaceTile)
                .clip(DuagenAIShapeTokens.iconTile)
                .background(palette.accentSoft),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = artifactTypeIcon(artifact),
            contentDescription = null,
            tint = palette.accentText,
            modifier = Modifier.size(sizes.iconBase),
        )
        ArtifactThumbnail(artifact = artifact, modifier = Modifier.matchParentSize())
    }
}
