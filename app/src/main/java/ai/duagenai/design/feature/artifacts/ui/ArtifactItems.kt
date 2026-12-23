package ai.duagenai.design.feature.artifacts.ui

import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.shape.CircleShape
import ai.duagenai.design.core.common.artifactTime
import ai.duagenai.design.core.ui.MinTouchTarget
import ai.duagenai.design.core.ui.DuaDivider
import ai.duagenai.design.core.ui.artifactContentDescription
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.platform.testTag
import ai.duagenai.design.core.model.ArtifactItem
import androidx.compose.ui.text.font.FontWeight
import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuagenAIShapeTokens
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.frostedChromeShadow
import ai.duagenai.design.core.designsystem.frostedGlassBorder
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.TeamilyStroke
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.ui.minTouchTarget

/**
 * One artifact as a ROW — the reference's list anatomy.
 *
 * A plain row with a hairline under it (Dua-Duet `ArtifactListRow`): the 44dp type tile, the
 * title, the source and type badges with the date, then the bookmark button. The whole row
 * is the tap target (well above 48dp) and a long-press opens the context menu,
 * so the row is not an inert surface that swallows taps.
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
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    val rowCd = artifactContentDescription(artifact.title, artifact.type, artifact.altText)
    val optionsLongClickLabel = stringResource(R.string.artifacts_options_long_click_label)

    // Dua-Duet `ArtifactListRow` (owner, 19 Dec 2026): a plain row on the canvas with a hairline
    // under it, the 44dp type tile, the title, the meta line and the bookmark circle.
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.bgCanvas),
    ) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                role = Role.Button,
                onLongClickLabel = optionsLongClickLabel,
                onClick = onOpen,
                onLongClick = onLongPress,
            )
            .semantics {
                contentDescription = rowCd
            }
            .padding(vertical = spacing.s12),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.s12),
    ) {
        ArtifactTypeTile(artifact = artifact)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            Text(
                text = artifact.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            // The meta line: the source and type badges, then the date.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                ArtifactMetaBadge(
                    text = stringResource(
                        if (artifact.source == "chat") R.string.artifacts_tag_agent else R.string.artifacts_tag_user,
                    ),
                    container = MaterialTheme.colorScheme.surfaceVariant,
                    ink = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (artifact.type.isNotBlank()) {
                    ArtifactMetaBadge(
                        text = artifact.type,
                        container = palette.accentSoft,
                        ink = palette.accentText,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
                val time = remember(artifact.createdAt, artifact.timestamp) { artifactTime(artifact) }
                if (time.isNotBlank()) {
                    Text(
                        text = time,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
            }
        }
        val addBookmarkCd = stringResource(R.string.artifacts_bookmark_add_cd, artifact.title)
        val removeBookmarkCd = stringResource(R.string.artifacts_bookmark_remove_cd, artifact.title)
        IconButton(
            onClick = onToggleBookmark,
            modifier = Modifier
                .minTouchTarget()
                .semantics {
                    contentDescription = if (bookmarked) {
                        removeBookmarkCd
                    } else {
                        addBookmarkCd
                    }
                },
        ) {
            Icon(
                imageVector = if (bookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                contentDescription = null,
                tint = if (bookmarked) palette.bookmarkOn else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(sizes.iconBase),
            )
        }
    }
    HorizontalDivider(color = palette.border)
    }
}

/**
 * One artifact row, wrapped in a swipe-to-delete gesture.
 *
 * Dragging the row from end to start reveals an error-tinted panel with a delete
 * glyph, and completing the swipe opens the SAME confirmation dialog the
 * long-press opens. The box is told never to settle dismissed
 * (`confirmValueChange` returns false), so the row springs back and the dialog
 * owns the decision — no ghost row, no jump, and nothing is destroyed by a
 * stray swipe.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SwipeToDeleteArtifactRow(
    artifact: ArtifactItem,
    bookmarked: Boolean,
    onToggleBookmark: () -> Unit,
    menuOpen: Boolean,
    onLongPress: () -> Unit,
    onMenuDismiss: () -> Unit,
    onOpen: () -> Unit,
    onOpenInNewTab: () -> Unit,
    onRevise: () -> Unit = {},
    onRename: () -> Unit = {},
    onShare: () -> Unit = {},
    onDownload: () -> Unit = {},
    onDelete: () -> Unit,
    onSwipeDelete: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) onSwipeDelete()
            // Never settle dismissed: the confirmation dialog decides, and the
            // row must not leave a ghost behind.
            false
        },
    )

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = true,
        backgroundContent = {
            // Only while the card moves, so no red edge shows round its corners at rest.
            if (dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(TeamilyShapes.card)
                        .background(MaterialTheme.colorScheme.errorContainer),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    DeleteGlyph(
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier
                            .padding(end = spacing.md)
                            .size(24.dp),
                    )
                }
            }
        },
    ) {
        // The row and its context menu share a Box, so the menu anchors to the
        // ROW the user pressed rather than to the screen.
        Box {
            ArtifactRow(
                artifact = artifact,
                bookmarked = bookmarked,
                onToggleBookmark = onToggleBookmark,
                onOpen = onOpen,
                onLongPress = onLongPress,
            )
            ArtifactContextMenu(
                artifact = artifact,
                expanded = menuOpen,
                onDismiss = onMenuDismiss,
                onOpen = onOpen,
                onOpenInNewTab = onOpenInNewTab,
                onRevise = onRevise,
                onRename = onRename,
                onShare = onShare,
                onDownload = onDownload,
                onDelete = onDelete,
            )
        }
    }
}

/**
 * One artifact as a CARD — the grid mode's cell.
 *
 * The same information as [ArtifactRow], laid out as a square tile with the type
 * glyph, the title, the type chip and the timestamp. Kept because the view
 * toggle offers it; the list is the default, as in the reference.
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
    val hairline = BorderStroke(sizes.strokeThin, palette.border)

    // Dua Warm 5 grid card: 20dp surface card with 1dp hairline border, 120dp top with type tile
    // (or thumbnail) and a frosted bookmark circle.
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(DuagenAIShapeTokens.card)
            .combinedClickable(
                role = Role.Button,
                onLongClickLabel = optionsLongClickLabel,
                onClick = onOpen,
                onLongClick = onLongPress,
            )
            .semantics {
                contentDescription = cardCd
            },
        shape = DuagenAIShapeTokens.card,
        color = scheme.surfaceVariant,
        border = hairline,
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(ArtifactGridTopHeight),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = DuagenAIShapeTokens.iconTile,
                    color = scheme.surface,
                    border = hairline,
                    modifier = Modifier.size(ArtifactGridTileSize),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        ArtifactTypeGlyph(
                            type = artifact.type,
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(sizes.iconXxl),
                        )
                    }
                }
                // A stored or linked image covers the tile once it has loaded.
                ArtifactThumbnail(artifact = artifact, modifier = Modifier.matchParentSize())
                val addBookmarkCd = stringResource(R.string.artifacts_bookmark_add_cd, artifact.title)
                val removeBookmarkCd = stringResource(R.string.artifacts_bookmark_remove_cd, artifact.title)
                Surface(
                    onClick = onToggleBookmark,
                    shape = CircleShape,
                    color = palette.bgGlassSafe,
                    border = frostedGlassBorder(sizes.strokeThin),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(spacing.md)
                        .size(MinTouchTarget)
                        .frostedChromeShadow(CircleShape)
                        .semantics {
                            contentDescription = if (bookmarked) removeBookmarkCd else addBookmarkCd
                        },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (bookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                            contentDescription = null,
                            tint = if (bookmarked) palette.bookmarkOn else scheme.onSurfaceVariant,
                            modifier = Modifier.size(sizes.iconBase),
                        )
                    }
                }
            }
            Column(
                modifier = Modifier.padding(spacing.s14),
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                Text(
                    text = artifact.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val time = remember(artifact.createdAt, artifact.timestamp) { artifactTime(artifact) }
                Text(
                    text = listOf(artifact.type, artifact.preview.ifBlank { time })
                        .filter { it.isNotBlank() }
                        .joinToString(stringResource(R.string.meta_separator)),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Dua-Duet grid card: a 120dp top holding a 64dp type tile. */
private val ArtifactGridTopHeight = 120.dp
private val ArtifactGridTileSize = 64.dp

/** One artifact card, wrapped in the same swipe-to-delete gesture as the row. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SwipeToDeleteArtifactCard(
    artifact: ArtifactItem,
    bookmarked: Boolean,
    onToggleBookmark: () -> Unit,
    menuOpen: Boolean,
    onLongPress: () -> Unit,
    onMenuDismiss: () -> Unit,
    onOpen: () -> Unit,
    onOpenInNewTab: () -> Unit,
    onRevise: () -> Unit = {},
    onRename: () -> Unit = {},
    onShare: () -> Unit = {},
    onDownload: () -> Unit = {},
    onDelete: () -> Unit,
    onSwipeDelete: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) onSwipeDelete()
            false
        },
    )

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = true,
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(DuaGenAITheme.shapes.card)
                    .background(MaterialTheme.colorScheme.errorContainer),
                contentAlignment = Alignment.CenterEnd,
            ) {
                DeleteGlyph(
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier
                        .padding(end = spacing.md)
                        .size(24.dp),
                )
            }
        },
    ) {
        Box {
            ArtifactCard(
                artifact = artifact,
                bookmarked = bookmarked,
                onToggleBookmark = onToggleBookmark,
                onOpen = onOpen,
                onLongPress = onLongPress,
            )
            ArtifactContextMenu(
                artifact = artifact,
                expanded = menuOpen,
                onDismiss = onMenuDismiss,
                onOpen = onOpen,
                onOpenInNewTab = onOpenInNewTab,
                onRevise = onRevise,
                onRename = onRename,
                onShare = onShare,
                onDownload = onDownload,
                onDelete = onDelete,
            )
        }
    }
}

/**
 * The long-press context menu.
 *
 * Four actions, in Material 3's order — non-destructive first, destructive last
 * behind a divider:
 *   • Open             -> closes the menu (the row is already the subject)
 *   • Open in new tab  -> opens the artifact's URL; DISABLED when it has none
 *   • Revisions        -> opens the version-history sheet
 *   • ── divider ──
 *   • Delete           -> opens the SAME confirmation the swipe opens
 *
 * Every item is a 48dp touch target, and each disabled item publishes
 * `disabled()` semantics so a screen reader announces it as unavailable.
 */
@Composable
internal fun ArtifactContextMenu(
    artifact: ArtifactItem,
    expanded: Boolean,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onOpenInNewTab: () -> Unit,
    onRevise: () -> Unit = {},
    onRename: () -> Unit = {},
    onShare: () -> Unit = {},
    onDownload: () -> Unit = {},
    onDelete: () -> Unit,
) {
    // The URL is the item's own precondition: no URL, no enabled action.
    val hasUrl = !artifact.url.isNullOrBlank()
    val hasFile = hasUrl || !artifact.filePath.isNullOrBlank()
    val openCd = stringResource(R.string.artifacts_open_cd, artifact.title)
    val openNewTabCd = stringResource(R.string.artifacts_open_new_tab_cd, artifact.title)
    val revisionsCd = stringResource(R.string.artifacts_revisions_cd, artifact.title)
    val renameCd = stringResource(R.string.artifacts_rename_cd, artifact.title)
    val shareCd = stringResource(R.string.artifacts_share_cd, artifact.title)
    val deleteCd = stringResource(R.string.artifacts_delete_cd, artifact.title)

    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        DropdownMenuItem(
            text = {
                Text(
                    text = stringResource(R.string.artifacts_action_open),
                    style = DuaGenAITextStyles.rowTitle,
                )
            },
            onClick = onOpen,
            modifier = Modifier
                .minTouchTarget()
                .semantics { contentDescription = openCd },
        )
        DropdownMenuItem(
            text = {
                Text(
                    text = stringResource(R.string.artifacts_action_rename),
                    style = DuaGenAITextStyles.rowTitle,
                )
            },
            onClick = onRename,
            modifier = Modifier
                .minTouchTarget()
                .semantics { contentDescription = renameCd },
        )
        // Open in new tab. Enabled only when there is a URL to open — otherwise
        // it is a real disabled item with a helper line, not a tap that does
        // nothing.
        DropdownMenuItem(
            text = {
                Column {
                    Text(
                        text = stringResource(R.string.artifacts_open_in_new_tab),
                        style = DuaGenAITextStyles.rowTitle,
                        color = if (hasUrl) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                    if (!hasUrl) {
                        Text(
                            text = stringResource(R.string.artifacts_no_link),
                            style = DuaGenAITextStyles.meta,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            onClick = onOpenInNewTab,
            enabled = hasUrl,
            modifier = Modifier
                .minTouchTarget()
                .semantics {
                    contentDescription = openNewTabCd
                    if (!hasUrl) disabled()
                },
        )
        DropdownMenuItem(
            text = {
                Text(
                    text = stringResource(R.string.artifacts_revisions_action),
                    style = DuaGenAITextStyles.rowTitle,
                )
            },
            onClick = onRevise,
            modifier = Modifier
                .minTouchTarget()
                .semantics { contentDescription = revisionsCd },
        )
        DropdownMenuItem(
            text = {
                Text(
                    text = stringResource(R.string.artifacts_action_share),
                    style = DuaGenAITextStyles.rowTitle,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            },
            onClick = onShare,
            modifier = Modifier
                .minTouchTarget()
                .semantics {
                    contentDescription = shareCd
                },
        )
        DropdownMenuItem(
            text = {
                Text(
                    text = stringResource(R.string.artifacts_action_download),
                    style = DuaGenAITextStyles.rowTitle,
                    color = if (hasFile) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            },
            onClick = onDownload,
            enabled = hasFile,
            modifier = Modifier
                .minTouchTarget()
                .semantics {
                    if (!hasFile) disabled()
                },
        )
        // The destructive action is separated from the safe ones, per M3.
        DuaDivider()
        DropdownMenuItem(
            text = {
                Text(
                    text = stringResource(R.string.action_delete),
                    style = DuaGenAITextStyles.rowTitle,
                    color = MaterialTheme.colorScheme.error,
                )
            },
            onClick = onDelete,
            modifier = Modifier
                .minTouchTarget()
                .semantics { contentDescription = deleteCd },
        )
    }
}

/**
 * The swipe panel's delete glyph: a bin with a lid, drawn with [Canvas].
 *
 * Same reason as the other glyphs — the kit ships `material-icons-core` only.
 * It takes a `tint`, never a literal colour.
 */
@Composable
private fun DeleteGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val bar = TeamilyStroke.icon.toPx()
        // Lid.
        drawLine(color = tint, start = Offset(w * 0.16f, h * 0.28f), end = Offset(w * 0.84f, h * 0.28f), strokeWidth = bar, cap = StrokeCap.Round)
        // Handle.
        drawLine(color = tint, start = Offset(w * 0.40f, h * 0.28f), end = Offset(w * 0.40f, h * 0.16f), strokeWidth = bar, cap = StrokeCap.Round)
        drawLine(color = tint, start = Offset(w * 0.60f, h * 0.28f), end = Offset(w * 0.60f, h * 0.16f), strokeWidth = bar, cap = StrokeCap.Round)
        drawLine(color = tint, start = Offset(w * 0.40f, h * 0.16f), end = Offset(w * 0.60f, h * 0.16f), strokeWidth = bar, cap = StrokeCap.Round)
        // Body.
        val p = Path().apply {
            moveTo(w * 0.24f, h * 0.28f)
            lineTo(w * 0.30f, h * 0.86f)
            lineTo(w * 0.70f, h * 0.86f)
            lineTo(w * 0.76f, h * 0.28f)
        }
        drawPath(path = p, color = tint, style = Stroke(width = bar, cap = StrokeCap.Round, join = StrokeJoin.Round))
        // Two ribs.
        drawLine(color = tint, start = Offset(w * 0.42f, h * 0.42f), end = Offset(w * 0.44f, h * 0.72f), strokeWidth = bar, cap = StrokeCap.Round)
        drawLine(color = tint, start = Offset(w * 0.58f, h * 0.42f), end = Offset(w * 0.56f, h * 0.72f), strokeWidth = bar, cap = StrokeCap.Round)
    }
}

/**
 * A small glyph for an artifact's type.
 *
 * Drawn with [Canvas] for the same reason as `MemoryGlyph` — the kit ships
 * `material-icons-core` only, which has no per-type glyphs. Each type gets a
 * simple stroke shape so the tile reads at a glance.
 */
@Composable
private fun ArtifactTypeGlyph(type: String, tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = Stroke(width = TeamilyStroke.icon.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = size.width
        val h = size.height

        when (type) {
            // Image: a framed picture with a sun and a mountain.
            "Image" -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.12f, h * 0.12f),
                    size = Size(w * 0.76f, h * 0.76f),
                    cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
                    style = stroke,
                )
                drawCircle(color = tint, radius = w * 0.08f, center = Offset(w * 0.34f, h * 0.34f), style = stroke)
                val p = Path().apply {
                    moveTo(w * 0.22f, h * 0.72f)
                    lineTo(w * 0.44f, h * 0.50f)
                    lineTo(w * 0.60f, h * 0.66f)
                    lineTo(w * 0.72f, h * 0.54f)
                    lineTo(w * 0.84f, h * 0.72f)
                }
                drawPath(path = p, color = tint, style = stroke)
            }
            // Video: a rounded rectangle with a play triangle.
            "Video" -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.10f, h * 0.22f),
                    size = Size(w * 0.80f, h * 0.56f),
                    cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
                    style = stroke,
                )
                val p = Path().apply {
                    moveTo(w * 0.42f, h * 0.36f)
                    lineTo(w * 0.66f, h * 0.50f)
                    lineTo(w * 0.42f, h * 0.64f)
                    close()
                }
                drawPath(path = p, color = tint, style = stroke)
            }
            // Webpage: a browser window with a title bar and two lines.
            "Webpage" -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.10f, h * 0.14f),
                    size = Size(w * 0.80f, h * 0.72f),
                    cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
                    style = stroke,
                )
                drawLine(color = tint, start = Offset(w * 0.10f, h * 0.30f), end = Offset(w * 0.90f, h * 0.30f), strokeWidth = TeamilyStroke.icon.toPx(), cap = StrokeCap.Round)
                drawLine(color = tint, start = Offset(w * 0.24f, h * 0.46f), end = Offset(w * 0.76f, h * 0.46f), strokeWidth = TeamilyStroke.icon.toPx(), cap = StrokeCap.Round)
                drawLine(color = tint, start = Offset(w * 0.24f, h * 0.60f), end = Offset(w * 0.60f, h * 0.60f), strokeWidth = TeamilyStroke.icon.toPx(), cap = StrokeCap.Round)
            }
            // Document (default): a page with folded corner and two lines.
            else -> {
                val p = Path().apply {
                    moveTo(w * 0.30f, h * 0.12f)
                    lineTo(w * 0.70f, h * 0.12f)
                    lineTo(w * 0.88f, h * 0.30f)
                    lineTo(w * 0.88f, h * 0.88f)
                    lineTo(w * 0.12f, h * 0.88f)
                    lineTo(w * 0.12f, h * 0.12f)
                    close()
                }
                drawPath(path = p, color = tint, style = stroke)
                drawLine(color = tint, start = Offset(w * 0.30f, h * 0.30f), end = Offset(w * 0.70f, h * 0.30f), strokeWidth = TeamilyStroke.icon.toPx(), cap = StrokeCap.Round)
                drawLine(color = tint, start = Offset(w * 0.30f, h * 0.44f), end = Offset(w * 0.70f, h * 0.44f), strokeWidth = TeamilyStroke.icon.toPx(), cap = StrokeCap.Round)
                drawLine(color = tint, start = Offset(w * 0.30f, h * 0.58f), end = Offset(w * 0.70f, h * 0.58f), strokeWidth = TeamilyStroke.icon.toPx(), cap = StrokeCap.Round)
            }
        }
    }
}

/** Decoded card images by artifact (file path or link), so scrolling back does not download again. */
private val thumbnailCache = LruCache<String, ImageBitmap>(48)

/** Thumbnails are small: a body over this is not decoded. */
private const val THUMBNAIL_MAX_BYTES = 5 * 1024 * 1024

/**
 * The artifact's image ([ArtifactItem.thumbnailUrl]), cropped to fill [modifier]. Draws nothing while
 * it loads, when there is no link, or when the download fails, so the type glyph underneath shows.
 * The link is fetched with no credentials: it is a signed Storage link or the image's own https url.
 */
@Composable
internal fun ArtifactThumbnail(artifact: ArtifactItem, modifier: Modifier = Modifier) {
    val url = artifact.thumbnailUrl ?: return
    val key = artifact.filePath ?: url
    var bitmap by remember(key) { mutableStateOf(thumbnailCache.get(key)) }
    LaunchedEffect(key) {
        if (bitmap != null) return@LaunchedEffect
        val loaded = withContext(Dispatchers.IO) { downloadThumbnail(url) } ?: return@LaunchedEffect
        thumbnailCache.put(key, loaded)
        bitmap = loaded
    }
    bitmap?.let {
        Image(
            bitmap = it,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier.testTag("artifact_thumbnail_${artifact.id}"),
        )
    }
}

/** Downloads and decodes one https image, scaled down to about 256px. Null on any failure. */
private fun downloadThumbnail(url: String): ImageBitmap? {
    if (!url.startsWith("https://")) return null
    return try {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 15_000
            instanceFollowRedirects = false
        }
        try {
            if (connection.responseCode !in 200..299) return null
            val bytes = connection.inputStream.use { input ->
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
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= 256 && bounds.outHeight / (sample * 2) >= 256) sample *= 2
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
                ?.asImageBitmap()
        } finally {
            connection.disconnect()
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
}

/** A small 4dp badge on a row's meta line: the source, or the type. */
@Composable
private fun ArtifactMetaBadge(text: String, container: Color, ink: Color, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
        color = ink,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .clip(MaterialTheme.shapes.extraSmall)
            .background(container)
            .padding(horizontal = LocalDuaGenAISpacing.current.sm),
    )
}

/** The row's 44dp type tile: the type's letter on its own soft tint, or the stored picture. */
@Composable
private fun ArtifactTypeTile(artifact: ArtifactItem) {
    val palette = teamilyPalette()
    val scheme = MaterialTheme.colorScheme
    val (container, ink) = when (artifact.type) {
        ArtifactFilter.Webpage.label, ArtifactFilter.Link.label -> scheme.tertiaryContainer to scheme.onTertiaryContainer
        ArtifactFilter.Slides.label -> palette.warningSoft to palette.warning
        ArtifactFilter.Image.label, ArtifactFilter.Video.label -> scheme.surfaceVariant to palette.violet
        else -> palette.accentSoft to palette.accentText
    }
    Box(
        modifier = Modifier
            .size(LocalDuaGenAISizes.current.spaceTile)
            .clip(DuagenAIShapeTokens.iconTile)
            .background(container),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (artifact.type == ArtifactFilter.Code.label) "</>" else artifact.type.take(1).uppercase(),
            style = DuaGenAITextStyles.cardTitle,
            color = ink,
        )
        // A stored or linked image covers the letter once it has loaded.
        ArtifactThumbnail(artifact = artifact, modifier = Modifier.matchParentSize())
    }
}
