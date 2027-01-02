package ai.duagenai.design.feature.memory.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.common.formatChatTime
import ai.duagenai.design.core.common.parseIsoTimestamp
import ai.duagenai.design.core.common.threadLocal
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuagenAIShapeTokens
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.model.MemoryItem
import ai.duagenai.design.core.ui.DuaIcons
import ai.duagenai.design.core.ui.SpaceSwipeToDeleteBox
import ai.duagenai.design.core.ui.isLargeText
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** The name a memory goes by: the remembered sentence, or its title on an older row. */
internal val MemoryItem.displayTitle: String
    get() = text.ifBlank { title }

/** More equal opening letters than a row shows: two lines that share this many look like the same line twice. */
private const val SAME_OPENING_CHARS = 60

/** The line under the name, or null when it only says the start of the name again. */
internal val MemoryItem.summaryUnderName: String?
    get() {
        val spaces = Regex("\\s+")
        val name = displayTitle.trim().replace(spaces, " ")
        val line = summary.trim().trimEnd('.', '\u2026').replace(spaces, " ")
        val repeats = name.commonPrefixWith(line).length >= minOf(line.length, SAME_OPENING_CHARS)
        return summary.takeUnless { line.isEmpty() || repeats }
    }

/**
 * One memory as a row: a page icon, the name with "New" at the right, one line of summary, then the
 * date and up to two tags. A tap opens its page, press and hold opens its actions
 * ([memoryActions]), and a swipe to the left asks before it deletes.
 *
 * With large text the icon goes away and the name and the summary take two lines each. The row is
 * opaque, so the swipe's delete panel only shows where the row moved away.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MemoryRow(
    memory: MemoryItem,
    badge: MemoryBadge?,
    onOpen: () -> Unit,
    onLongPress: () -> Unit,
    onForget: () -> Unit,
    onDelete: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    val scheme = MaterialTheme.colorScheme
    val largeText = isLargeText()
    val lines = if (largeText) 2 else 1
    val rowCd = stringResource(R.string.memory_card_cd, memory.title)
    val longClickLabel = stringResource(R.string.memory_options_long_click_label)
    val forgetLabel = stringResource(R.string.memory_forget)
    val deleteLabel = stringResource(R.string.action_delete)
    SpaceSwipeToDeleteBox(onSwipeDelete = onDelete) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(palette.memoryCanvas)
                    .combinedClickable(
                        role = Role.Button,
                        onLongClickLabel = longClickLabel,
                        onClick = onOpen,
                        onLongClick = onLongPress,
                    ).semantics {
                        contentDescription = rowCd
                        customActions =
                            listOf(
                                CustomAccessibilityAction(forgetLabel) {
                                    onForget()
                                    true
                                },
                                CustomAccessibilityAction(deleteLabel) {
                                    onDelete()
                                    true
                                },
                            )
                    }.padding(top = spacing.smd, bottom = spacing.s12),
            horizontalArrangement = Arrangement.spacedBy(spacing.s12),
        ) {
            if (!largeText) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier =
                        Modifier
                            .size(sizes.spaceTile)
                            .clip(CircleShape)
                            .background(scheme.surfaceVariant),
                ) {
                    Icon(
                        DuaIcons.FileText,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(sizes.iconBase),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(spacing.smd),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = memory.displayTitle,
                        style = DuaGenAITextStyles.chatRowName,
                        color = scheme.onSurface,
                        maxLines = lines,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (badge != null) {
                        Text(
                            text =
                                stringResource(
                                    if (badge == MemoryBadge.Updated) {
                                        R.string.memory_badge_updated
                                    } else {
                                        R.string.memory_badge_new
                                    },
                                ),
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.accentText,
                            maxLines = 1,
                        )
                    }
                }
                memory.summaryUnderName?.let { summary ->
                    Text(
                        text = summary,
                        style = DuaGenAITextStyles.supportingText,
                        color = scheme.onSurfaceVariant,
                        maxLines = lines,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = (listOf(memoryTime(memory)) + memory.tags.take(ROW_TAGS).map { "#$it" }).joinToString("  "),
                    style = DuaGenAITextStyles.snippet,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = spacing.xs),
                )
            }
        }
    }
}

/** How many tags a row shows; the page shows them all. */
private const val ROW_TAGS = 2

/** A topic's folding header: "Work · 3". [count] is null while the server has more than is loaded. */
@Composable
internal fun MemoryGroupHeader(
    topic: String,
    count: Int?,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val name = topic.ifBlank { stringResource(R.string.memory_group_other) }
    val cd = stringResource(R.string.memory_topic_cd, name)
    val state =
        stringResource(if (expanded) R.string.memory_menu_expanded else R.string.memory_menu_collapsed)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = sizes.touchTarget)
                .clickable(role = Role.Button, onClick = onToggle)
                .semantics {
                    heading()
                    contentDescription = cd
                    stateDescription = state
                },
        horizontalArrangement = Arrangement.spacedBy(spacing.smd),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            if (expanded) DuaIcons.ChevronDown else DuaIcons.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(sizes.searchIcon),
        )
        Text(
            text = if (count == null) name else stringResource(R.string.memory_group_count, name, count),
            style = DuaGenAITextStyles.listSection,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * The three cards over the memories: My Profile and Next Actions, the pages Dua writes, and My
 * Artifacts, what the agents made. Each says what is behind it, or that nothing is there yet.
 */
@Composable
internal fun MemoryShortcutCards(
    onProfile: () -> Unit,
    onNextActions: () -> Unit,
    /** Null hides My Artifacts. */
    onArtifacts: (() -> Unit)?,
    hasProfile: Boolean,
    openActions: Int,
    hasArtifacts: Boolean,
) {
    val palette = teamilyPalette()
    val nothingYet = stringResource(R.string.memory_card_nothing)
    Column(verticalArrangement = Arrangement.spacedBy(LocalDuaGenAISpacing.current.smd)) {
        MemoryShortcutCard(
            title = stringResource(R.string.memory_card_profile),
            subtitle =
                stringResource(
                    if (hasProfile) R.string.memory_card_profile_sub else R.string.memory_card_profile_empty,
                ),
            icon = DuaIcons.User,
            tile = palette.memoryTileProfile,
            onClick = onProfile,
        )
        MemoryShortcutCard(
            title = stringResource(R.string.memory_card_actions),
            subtitle =
                if (openActions > 0) {
                    pluralStringResource(R.plurals.memory_card_actions_open, openActions, openActions)
                } else {
                    nothingYet
                },
            icon = DuaIcons.Calendar,
            tile = palette.memoryTileActions,
            onClick = onNextActions,
        )
        if (onArtifacts != null) {
            MemoryShortcutCard(
                title = stringResource(R.string.my_artifacts_title),
                subtitle = if (hasArtifacts) stringResource(R.string.memory_card_artifacts_sub) else nothingYet,
                icon = DuaIcons.Package,
                tile = palette.tileViolet,
                onClick = onArtifacts,
            )
        }
    }
}

@Composable
private fun MemoryShortcutCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tile: Color,
    onClick: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    Surface(
        onClick = onClick,
        shape = DuagenAIShapeTokens.card,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(sizes.strokeThin, palette.border),
        modifier = Modifier.fillMaxWidth().semantics { role = Role.Button },
    ) {
        Row(
            modifier =
                Modifier
                    .heightIn(min = sizes.chatRowMin)
                    .padding(horizontal = spacing.s14, vertical = spacing.s12),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.s14),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(sizes.spaceTile)
                        .clip(DuagenAIShapeTokens.iconTile)
                        .background(tile),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = palette.memoryTileInkDark,
                    modifier = Modifier.size(sizes.iconLg),
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = DuaGenAITextStyles.chatRowName,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = DuaGenAITextStyles.supportingText,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** What Copy text and Share send: the name, then the page, or its summary when the page is blank. */
internal fun memoryPlainText(memory: MemoryItem): String =
    listOf(memory.displayTitle, memory.body.ifBlank { memory.summary })
        .filter { it.isNotBlank() }
        .distinct()
        .joinToString("\n\n")

/** What Save as a file writes. */
internal fun memoryMarkdown(page: MemoryItem): String =
    buildString {
        append("# ").append(page.title)
        if (page.topic.isNotBlank()) append("\nTopic: ").append(page.topic)
        if (page.tags.isNotEmpty()) append("\nTags: ").append(page.tags.joinToString(", "))
        val content = page.body.ifBlank { page.summary }
        if (content.isNotBlank()) append("\n\n").append(content)
    }

/** When a memory last changed in milliseconds, or null on a row without server times. */
internal fun memoryChangedAt(memory: MemoryItem): Long? =
    memory.updatedAtMs.takeIf { it > 0 } ?: memory.createdAtMs.takeIf { it > 0 }

/** "12:20 PM" today, then "29 Dec"; the server's own label on a row without server times. */
@Composable
internal fun memoryTime(memory: MemoryItem): String {
    val at = memoryChangedAt(memory)
    return if (at == null) {
        memory.timestamp.ifBlank { stringResource(R.string.memory_timestamp_just_now) }
    } else {
        remember(at) { memoryTimeOf(at) }
    }
}

/** True when [epochMs] is on the same day as [now], on this device's calendar. */
internal fun memoryIsToday(
    epochMs: Long,
    now: Long = System.currentTimeMillis(),
): Boolean {
    val day = Calendar.getInstance().apply { timeInMillis = epochMs }
    val today = Calendar.getInstance().apply { timeInMillis = now }
    return day.get(Calendar.YEAR) == today.get(Calendar.YEAR) &&
        day.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR)
}

internal fun memoryTimeOf(epochMs: Long): String = formatChatTime(MEMORY_ISO_FORMAT.get()!!.format(Date(epochMs)))

private val MEMORY_ISO_FORMAT =
    threadLocal {
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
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
    val kind =
        when (memory.sourceType) {
            "task" -> taskLabel
            "chat" -> chatLabel
            else -> ""
        }
    val label = memory.sourceLabel.trim()
    val source =
        when {
            kind.isNotEmpty() && label.isNotEmpty() -> "$kind \u00b7 $label"
            label.isNotEmpty() -> label
            kind.isNotEmpty() -> kind
            else -> return null
        }
    val date =
        formatMemoryProvenanceDate(memory.createdAt, memory.createdAtMs)
            .ifBlank { memory.timestamp.trim() }
    return if (date.isNotEmpty()) "$source \u00b7 $date" else source
}

private val MEMORY_DATE_ONLY_PARSER = threadLocal { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
private val MEMORY_DATE_OUTPUT_FORMAT = threadLocal { SimpleDateFormat("d MMM yyyy", Locale.US) }

private fun formatMemoryProvenanceDate(
    iso: String?,
    epochMs: Long,
): String {
    val defaultZone = TimeZone.getDefault()
    val date: Date? =
        when {
            !iso.isNullOrBlank() -> {
                parseIsoTimestamp(iso) ?: runCatching {
                    MEMORY_DATE_ONLY_PARSER.get()!!.apply { timeZone = defaultZone }.parse(iso.trim().take(10))
                }.getOrNull()
            }

            epochMs > 0L -> {
                Date(epochMs)
            }

            else -> {
                null
            }
        }
    return date
        ?.let {
            MEMORY_DATE_OUTPUT_FORMAT.get()!!.apply { timeZone = defaultZone }.format(it)
        }.orEmpty()
}
