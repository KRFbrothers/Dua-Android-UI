@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package ai.duagenai.design.feature.memory.ui

import androidx.compose.material3.IconButton
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.filled.MoreVert
import ai.duagenai.design.core.common.ISO_FRACTIONAL_SECONDS_REGEX
import ai.duagenai.design.core.ui.DuaDivider
import ai.duagenai.design.core.model.MemoryItem
import ai.duagenai.design.feature.memory.ui.MemoryUiState as MemoryTabState
import ai.duagenai.design.R
import androidx.compose.ui.res.pluralStringResource
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import ai.duagenai.design.core.designsystem.DuagenAIShapeTokens
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import androidx.compose.foundation.border
import androidx.compose.material.icons.outlined.CalendarToday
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.semantics.selected
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.TeamilyStroke
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.ui.minTouchTarget
import ai.duagenai.design.core.ui.DuaChip

/**
 * One memory row, wrapped in a swipe-to-delete gesture and carrying a long-press
 * context menu.
 *
 * SWIPE — dragging the row from end to start reveals an error-tinted panel with a
 * delete glyph, and completing the swipe opens the delete confirmation. The box
 * is told never to settle dismissed (`confirmValueChange` returns false), so the
 * row springs back and the dialog owns the decision — no ghost row, no jump, and
 * nothing is destroyed by a stray swipe.
 *
 * LONG-PRESS (this fix) — pressing and holding the row opens a Material 3
 * [DropdownMenu] anchored to it, with two actions: Open and Delete, the
 * destructive one last behind a divider. This is the SAME pattern the Artifacts
 * grid uses, so the two surfaces read alike. The menu's Delete sets the same
 * `pendingDelete` the swipe sets, so both gestures share ONE confirmation and one
 * repository call — no duplicate delete logic.
 *
 * Both gestures only exist inside the loaded, non-empty branch, so they are
 * automatically unavailable while loading or in error. They wrap the ROW rather
 * than the list, so they keep working over a filtered/searched list.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
internal fun SwipeToDeleteMemoryRow(
    memory: MemoryItem,
    badge: MemoryBadge?,
    onEditPage: () -> Unit,
    onSwipeDelete: () -> Unit,
    menuOpen: Boolean,
    onOpenMenu: () -> Unit,
    onMenuDismiss: () -> Unit,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
    onForget: () -> Unit,
    onToggleScope: () -> Unit,
    onOpenDetail: () -> Unit,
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
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(DuaGenAITheme.shapes.card)
                    .background(MaterialTheme.colorScheme.errorContainer),
                contentAlignment = Alignment.CenterEnd,
            ) {
                MemoryDeleteGlyph(
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier
                        .padding(end = spacing.md)
                        .size(24.dp),
                )
            }
        },
    ) {
        MemoryCard(
            memory = memory,
            badge = badge,
            menuOpen = menuOpen,
            onOpenMenu = onOpenMenu,
            onMenuDismiss = onMenuDismiss,
            onOpen = onOpen,
            onEditPage = onEditPage,
            onToggleScope = onToggleScope,
            onForget = onForget,
            onDelete = onDelete,
            // A plain tap opens the DETAIL dialog — the same surface the
            // menu's URL-less "Open" falls back to. It is the one place the
            // "Open source" button lives, so a memory with a URL is reachable
            // by tap as well as by menu.
            onClick = onOpenDetail,
        )
    }
}

/**
 * The long-press context menu (this fix).
 *
 * Actions:
 *   • Open           -> hands the memory's URL to the SHARED [UrlOpener]
 *   • Toggle Scope   -> switch between Global and Group
 *   • ── divider ──
 *   • Delete         -> opens the SAME confirmation the swipe opens
 */
@Composable
private fun MemoryContextMenu(
    memory: MemoryItem,
    expanded: Boolean,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
    onForget: () -> Unit = {},
    onToggleScope: () -> Unit = {},
    onEditPage: () -> Unit = {},
) {
    val openCd = stringResource(R.string.memory_open_cd, memory.title)
    val editPageCd = stringResource(R.string.memory_edit_page_cd, memory.title)
    val deleteCd = stringResource(R.string.memory_delete_cd, memory.title)
    val forgetMenuCd = stringResource(R.string.memory_forget_menu_cd, memory.title)
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.memory_open), style = DuaGenAITextStyles.rowTitle) },
            onClick = onOpen,
            modifier = Modifier
                .minTouchTarget()
                .semantics { contentDescription = openCd },
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.memory_action_edit_page), style = DuaGenAITextStyles.rowTitle) },
            onClick = onEditPage,
            modifier = Modifier
                .minTouchTarget()
                .semantics { contentDescription = editPageCd },
        )
        val scopeLabel = stringResource(
            if (memory.scope.startsWith("group")) R.string.memory_scope_make_global
            else R.string.memory_scope_make_group,
        )
        val scopeCd = stringResource(R.string.memory_scope_cd, scopeLabel, memory.title)
        DropdownMenuItem(
            text = { Text(scopeLabel, style = DuaGenAITextStyles.rowTitle) },
            onClick = {
                onToggleScope()
                onDismiss()
            },
            modifier = Modifier
                .minTouchTarget()
                .semantics { contentDescription = scopeCd },
        )
        // The destructive action is separated from the safe one, per M3.
        DuaDivider()
        DropdownMenuItem(
            text = {
                Text(
                    text = stringResource(R.string.memory_forget),
                    style = DuaGenAITextStyles.rowTitle,
                    color = MaterialTheme.colorScheme.error,
                )
            },
            onClick = onForget,
            modifier = Modifier
                .minTouchTarget()
                .semantics { contentDescription = forgetMenuCd },
        )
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
 * Same reason as [MemoryGlyph] — the kit ships `material-icons-core` only. It
 * takes a `tint`, never a literal colour.
 */
@Composable
private fun MemoryDeleteGlyph(tint: Color, modifier: Modifier = Modifier) {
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
 * One memory card (Dua-Duet `MemorySpaceItemCard`): the kind tile, the New / Updated
 * mark and the title, the summary, how Dua knows it, a meta line with the time and
 * the tags, and Forget. Opaque, so the swipe's delete panel only shows where the
 * card moved away.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MemoryCard(
    memory: MemoryItem,
    badge: MemoryBadge?,
    menuOpen: Boolean,
    onOpenMenu: () -> Unit,
    onMenuDismiss: () -> Unit,
    onOpen: () -> Unit,
    onEditPage: () -> Unit,
    onToggleScope: () -> Unit,
    onForget: () -> Unit,
    onDelete: () -> Unit,
    onClick: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    val displayTitle = memory.text.ifBlank { memory.title }
    val cardCd = stringResource(R.string.memory_card_cd, memory.title)
    val optionsLongClickLabel = stringResource(R.string.memory_options_long_click_label)
    val moreCd = stringResource(R.string.memory_more_cd, displayTitle)
    val menuExpandedState = stringResource(R.string.memory_menu_expanded)
    val menuCollapsedState = stringResource(R.string.memory_menu_collapsed)
    val openLabel = stringResource(R.string.memory_open)
    val editPageLabel = stringResource(R.string.memory_action_edit_page)
    val scopeLabel = stringResource(
        if (memory.scope.startsWith("group")) R.string.memory_scope_make_global
        else R.string.memory_scope_make_group,
    )
    val forgetLabel = stringResource(R.string.memory_forget)
    val deleteLabel = stringResource(R.string.action_delete)
    val chatSourceLabel = stringResource(R.string.memory_source_chat)
    val taskSourceLabel = stringResource(R.string.memory_source_task)
    val provenanceSummary = remember(memory.sourceType, memory.sourceLabel, memory.createdAt, memory.createdAtMs, memory.timestamp, chatSourceLabel, taskSourceLabel) {
        memoryProvenanceSummary(memory, chatLabel = chatSourceLabel, taskLabel = taskSourceLabel)
    }

    // A 22dp card with a hairline: the 36dp letter tile, the title and the More button (Open,
    // Edit, Forget, Delete), then two lines of summary, how Dua knows it and the meta line.
    Surface(
        shape = DuaGenAITheme.shapes.card,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(sizes.strokeThin, palette.border),
        modifier = Modifier
            .fillMaxWidth()
            .clip(DuaGenAITheme.shapes.card)
            .combinedClickable(
                role = Role.Button,
                onLongClickLabel = optionsLongClickLabel,
                onClick = onClick,
                onLongClick = onOpenMenu,
            )
            // A stable handle for the swipe gesture and screen reader custom actions: the card's
            // own text is several nodes, so a test (and a screen reader) needs one node that IS
            // the card.
            .semantics {
                contentDescription = cardCd
                customActions = listOf(
                    CustomAccessibilityAction(openLabel) { onOpen(); true },
                    CustomAccessibilityAction(editPageLabel) { onEditPage(); true },
                    CustomAccessibilityAction(scopeLabel) { onToggleScope(); true },
                    CustomAccessibilityAction(forgetLabel) { onForget(); true },
                    CustomAccessibilityAction(deleteLabel) { onDelete(); true },
                )
            },
    ) {
    Column(
        modifier = Modifier.padding(start = spacing.s12, top = spacing.xs, end = spacing.xs, bottom = spacing.s12),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(MemoryKindTileSize)
                    .clip(DuagenAIShapeTokens.iconTile)
                    .background(palette.accentSoft),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = displayTitle.trim().take(1).uppercase(),
                    style = DuaGenAITextStyles.cardTitle,
                    color = palette.accentText,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(spacing.xxs),
            ) {
                if (badge != null) {
                    Surface(
                        shape = DuagenAIShapeTokens.statusBadge,
                        color = palette.accentSoft,
                    ) {
                        Text(
                            text = stringResource(
                                when (badge) {
                                    MemoryBadge.Unread -> R.string.memory_badge_unread
                                    MemoryBadge.New -> R.string.memory_badge_new
                                    MemoryBadge.Updated -> R.string.memory_badge_updated
                                },
                            ),
                            style = DuaGenAITextStyles.eyebrow,
                            color = palette.accentText,
                            modifier = Modifier.padding(horizontal = spacing.sm, vertical = 2.dp),
                        )
                    }
                }
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box {
                IconButton(
                    onClick = onOpenMenu,
                    modifier = Modifier
                        .minTouchTarget()
                        .semantics {
                            contentDescription = moreCd
                            stateDescription = if (menuOpen) menuExpandedState else menuCollapsedState
                        }
                        .testTag("memory_more_${memory.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(sizes.iconBase),
                    )
                }
                MemoryContextMenu(
                    memory = memory,
                    expanded = menuOpen,
                    onDismiss = onMenuDismiss,
                    onOpen = onOpen,
                    onDelete = onDelete,
                    onForget = onForget,
                    onToggleScope = onToggleScope,
                    onEditPage = onEditPage,
                )
            }
        }
        if (memory.summary.isNotBlank() && memory.summary != displayTitle) {
            Text(
                text = memory.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (provenanceSummary != null) {
            Text(
                text = stringResource(R.string.memory_how_dua_knows, provenanceSummary),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("memory_provenance_${memory.id}"),
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Category, time and tags as separate labels on one line.
            listOf(memory.category, memoryUpdatedLabel(memory))
                .plus(memory.tags.map { "#$it" })
                .filter { it.isNotBlank() }
                .forEachIndexed { index, label ->
                    if (index > 0) {
                        Text(
                            text = stringResource(R.string.meta_separator),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
        }
    }
    }
}

/** The memory card's 36dp letter tile and the shortcut cards' 38dp tile. */
private val MemoryKindTileSize = 36.dp
private val MemoryShortcutTileSize = 38.dp

/**
 * The two Memory shortcut cards, side by side: My Profile and Next Actions open
 * the pages the Reorganize pass writes.
 */
@Composable
internal fun MemoryShortcutCards(
    onProfile: () -> Unit,
    onNextActions: () -> Unit,
    openActions: Int,
) {
    val spacing = LocalDuaGenAISpacing.current
    val palette = teamilyPalette()
    Row(horizontalArrangement = Arrangement.spacedBy(spacing.smd)) {
        MemoryShortcutCard(
            title = stringResource(R.string.memory_card_profile),
            subtitle = stringResource(R.string.memory_card_profile_sub),
            tile = palette.memoryTileProfile,
            onClick = onProfile,
            modifier = Modifier.weight(1f),
        ) { ink ->
            Text(
                text = stringResource(R.string.memory_card_profile).take(1),
                style = DuaGenAITextStyles.cardTitle,
                color = ink,
            )
        }
        MemoryShortcutCard(
            title = stringResource(R.string.memory_card_actions),
            subtitle = if (openActions > 0) {
                pluralStringResource(R.plurals.memory_card_actions_open, openActions, openActions)
            } else {
                stringResource(R.string.memory_card_actions_sub)
            },
            tile = palette.memoryTileActions,
            onClick = onNextActions,
            modifier = Modifier.weight(1f),
        ) { ink ->
            Icon(
                imageVector = Icons.Outlined.CalendarToday,
                contentDescription = null,
                tint = ink,
                modifier = Modifier.size(LocalDuaGenAISizes.current.iconBase),
            )
        }
    }
}

@Composable
private fun MemoryShortcutCard(
    title: String,
    subtitle: String,
    tile: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    glyph: @Composable (ink: Color) -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    Surface(
        onClick = onClick,
        shape = DuagenAIShapeTokens.card,
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(sizes.strokeThin, palette.border),
        modifier = modifier.semantics { contentDescription = title },
    ) {
        Row(
            modifier = Modifier.padding(spacing.s12),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.smd),
        ) {
            Box(
                modifier = Modifier
                    .size(MemoryShortcutTileSize)
                    .clip(DuagenAIShapeTokens.iconTile)
                    .background(tile),
                contentAlignment = Alignment.Center,
            ) {
                glyph(palette.memoryTileInkDark)
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = DuaGenAITextStyles.pillLabel,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** The topic chips over the list: All, then one per topic. The filter sheet holds the rest. */
@Composable
internal fun MemoryTopicStrip(uiState: MemoryTabState, onTopicChange: (String?) -> Unit) {
    val spacing = LocalDuaGenAISpacing.current
    val allTopicsCd = stringResource(R.string.memory_topics_all_cd)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .testTag("memory_topic_strip"),
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        DuaChip(
            selected = uiState.topic == null,
            onClick = { onTopicChange(null) },
            modifier = Modifier.semantics { contentDescription = allTopicsCd },
            label = stringResource(R.string.memory_topics_all),
        )
        uiState.topics.forEach { entry ->
            val topicCd = stringResource(R.string.memory_topic_cd, entry.topic)
            DuaChip(
                selected = uiState.topic == entry.topic,
                onClick = { onTopicChange(if (uiState.topic == entry.topic) null else entry.topic) },
                modifier = Modifier.semantics { contentDescription = topicCd },
                label = entry.topic,
            )
        }
    }
}

/** The Memory filter sheet: category chips, the order and the tags. */
internal fun memoryMarkdown(page: MemoryItem): String = buildString {
    append("# ").append(page.title)
    if (page.topic.isNotBlank()) append("\nTopic: ").append(page.topic)
    if (page.tags.isNotEmpty()) append("\nTags: ").append(page.tags.joinToString(", "))
    val content = page.body.ifBlank { page.summary }
    if (content.isNotBlank()) append("\n\n").append(content)
}

/** A memory's time as "5 min ago" from the server row time, else the server's own label. */
@Composable
private fun memoryUpdatedLabel(memory: MemoryItem): String {
    val time = memoryRelativeTime(memory)
    val known = memory.updatedAtMs > 0 || memory.createdAtMs > 0
    return if (known) stringResource(R.string.memory_updated_at, time) else time
}

/** The time alone, as a short relative label. */
@Composable
internal fun memoryRelativeTime(memory: MemoryItem): String {
    val at = memory.updatedAtMs.takeIf { it > 0 } ?: memory.createdAtMs.takeIf { it > 0 }
        ?: return memory.timestamp.ifBlank { stringResource(R.string.memory_timestamp_just_now) }
    return android.text.format.DateUtils.getRelativeTimeSpanString(
        at,
        System.currentTimeMillis(),
        android.text.format.DateUtils.MINUTE_IN_MILLIS,
    ).toString()
}

/**
 * Formats "how Dua knows this" (`<source> · <date>`) when the backend sent provenance fields,
 * or null on older backends without `source_type` / `source_label` so the line stays hidden.
 */
internal fun memoryProvenanceSummary(
    memory: MemoryItem,
    chatLabel: String = "Chat",
    taskLabel: String = "Task",
): String? {
    val kind = when (memory.sourceType) {
        "task" -> taskLabel
        "chat" -> chatLabel
        else -> ""
    }
    val label = memory.sourceLabel.trim()
    val source = when {
        kind.isNotEmpty() && label.isNotEmpty() -> "$kind \u00b7 $label"
        label.isNotEmpty() -> label
        kind.isNotEmpty() -> kind
        else -> return null
    }
    val date = formatMemoryProvenanceDate(memory.createdAt, memory.createdAtMs)
        .ifBlank { memory.timestamp.trim() }
    return if (date.isNotEmpty()) "$source \u00b7 $date" else source
}

private val MEMORY_UTC_TIME_ZONE: TimeZone = TimeZone.getTimeZone("UTC")
private val MEMORY_ISO_PARSER = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US)
}
private val MEMORY_DATE_ONLY_PARSER = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
}
private val MEMORY_DATE_OUTPUT_FORMAT = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("d MMM yyyy", Locale.US)
}

private fun formatMemoryProvenanceDate(iso: String?, epochMs: Long): String {
    val defaultZone = TimeZone.getDefault()
    val date: Date? = when {
        !iso.isNullOrBlank() -> {
            val trimmed = iso.trim()
            // minSdk 24 SimpleDateFormat cannot parse fractional seconds, so strip them.
            val normalized = trimmed.replace(ISO_FRACTIONAL_SECONDS_REGEX, "").let {
                if (it.endsWith("Z")) it.dropLast(1) + "+00:00" else it
            }
            runCatching {
                MEMORY_ISO_PARSER.get()!!.apply { timeZone = MEMORY_UTC_TIME_ZONE }.parse(normalized)
            }.getOrNull() ?: runCatching {
                MEMORY_DATE_ONLY_PARSER.get()!!.apply { timeZone = defaultZone }.parse(trimmed.take(10))
            }.getOrNull()
        }
        epochMs > 0L -> Date(epochMs)
        else -> null
    }
    return date?.let {
        MEMORY_DATE_OUTPUT_FORMAT.get()!!.apply { timeZone = defaultZone }.format(it)
    }.orEmpty()
}
