package ai.duagenai.design.core.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.common.MARKDOWN_FENCE
import ai.duagenai.design.core.common.MARKDOWN_HEADING
import ai.duagenai.design.core.common.MARKDOWN_LINK
import ai.duagenai.design.core.common.MARKDOWN_RULE
import ai.duagenai.design.core.common.MARKDOWN_TABLE_CELL
import ai.duagenai.design.core.common.formatChatMarkdown
import ai.duagenai.design.core.common.replyChartsAsText
import ai.duagenai.design.core.common.stripChatMarkdown
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.LocalReadingMode
import ai.duagenai.design.core.designsystem.TeamilyMonoStyle
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.readingModeMetrics
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.model.ReadingMode
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** One block of an agent reply. [Text] keeps its raw lines for [formatChatMarkdown]. */
internal sealed interface ChatBlock {
    data class Text(
        val raw: String,
    ) : ChatBlock

    data class Heading(
        val level: Int,
        val raw: String,
    ) : ChatBlock

    data class Code(
        val text: String,
        val language: String = "",
    ) : ChatBlock

    data class Table(
        val header: List<String>,
        val rows: List<List<String>>,
    ) : ChatBlock

    data object Rule : ChatBlock
}

private fun tableCells(line: String): List<String> {
    val cells = mutableListOf(StringBuilder())
    var body = line.trim().removePrefix("|")
    if (body.endsWith("|") && !body.endsWith("\\|")) body = body.dropLast(1)
    var index = 0
    while (index < body.length) {
        if (body.startsWith("\\|", index)) {
            cells.last().append('|')
            index += 2
            continue
        }
        if (body[index] == '|') cells.add(StringBuilder()) else cells.last().append(body[index])
        index++
    }
    return cells.map { it.toString().trim() }
}

private data class LineSlice(
    val text: String,
    val startOffset: Int,
    val nextLineOffset: Int,
    val hasNewline: Boolean,
)

private fun splitLinesWithOffsets(text: String): List<LineSlice> {
    val result = ArrayList<LineSlice>()
    var pos = 0
    while (true) {
        val nl = text.indexOf('\n', pos)
        if (nl == -1) {
            result.add(LineSlice(text.substring(pos), pos, text.length, hasNewline = false))
            break
        }
        val lineEnd = if (nl > pos && text[nl - 1] == '\r') nl - 1 else nl
        result.add(LineSlice(text.substring(pos, lineEnd), pos, nl + 1, hasNewline = true))
        pos = nl + 1
    }
    return result
}

private fun firstNonSpaceChar(line: String): Char? {
    for (ch in line) {
        if (ch != ' ' && ch != '\t') return ch
    }
    return null
}

/**
 * Caches finalized leading [ChatBlock]s across streaming appends so only the active
 * trailing block is re-parsed as new tokens arrive.
 */
internal class ChatBlockCache {
    private var cachedRaw: String? = null
    private var committedLength: Int = 0
    private var committedBlocks: List<ChatBlock> = emptyList()
    private var lastBlocks: List<ChatBlock> = emptyList()

    fun parse(raw: String): List<ChatBlock> {
        val previousRaw = cachedRaw
        if (previousRaw != null && raw == previousRaw) return lastBlocks

        val canReuse =
            previousRaw != null &&
                committedLength > 0 &&
                raw.length >= committedLength &&
                raw.regionMatches(0, previousRaw, 0, committedLength)

        if (!canReuse) {
            committedLength = 0
            committedBlocks = emptyList()
        }

        val tail = if (committedLength == 0) raw else raw.substring(committedLength)
        val hasCommitted = committedBlocks.isNotEmpty()
        val lines = splitLinesWithOffsets(tail)
        val newCommitted = mutableListOf<ChatBlock>()
        var newCommittedOffset = 0
        val trailing = mutableListOf<ChatBlock>()
        val pending = mutableListOf<String>()

        fun flushPending(target: MutableList<ChatBlock>) {
            val text = pending.dropWhile { it.isBlank() }.dropLastWhile { it.isBlank() }.joinToString("\n")
            if (text.isNotEmpty()) target += ChatBlock.Text(text)
            pending.clear()
        }

        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            val lineText = line.text
            val leadChar = firstNonSpaceChar(lineText)
            val fence = if (leadChar == '`' || leadChar == '~') MARKDOWN_FENCE.matchEntire(lineText) else null
            val heading = if (fence == null && leadChar == '#') MARKDOWN_HEADING.matchEntire(lineText) else null
            val header = if (fence == null && heading == null && '|' in lineText) tableCells(lineText) else emptyList()
            val divider =
                if (header.isNotEmpty()) {
                    lines
                        .getOrNull(i + 1)
                        ?.text
                        ?.takeIf { '|' in it }
                        ?.let(::tableCells)
                        .orEmpty()
                } else {
                    emptyList()
                }
            when {
                fence != null -> {
                    val marker = fence.groupValues[1]
                    val language = fence.groupValues[2].trim().takeWhile { !it.isWhitespace() }
                    val body = mutableListOf<String>()
                    var j = i + 1
                    while (j < lines.size) {
                        val close = lines[j].text.trim()
                        if (close.length >= marker.length && close.all { it == marker[0] }) break
                        body += lines[j++].text
                    }
                    val finalized = j < lines.size && lines[j].hasNewline
                    val codeBlock = ChatBlock.Code(body.joinToString("\n"), language)
                    if (finalized && trailing.isEmpty()) {
                        flushPending(newCommitted)
                        newCommitted += codeBlock
                        newCommittedOffset = lines[j].nextLineOffset
                    } else {
                        flushPending(trailing)
                        trailing += codeBlock
                    }
                    i = j + 1
                }

                heading != null -> {
                    val block = ChatBlock.Heading(heading.groupValues[1].length, heading.groupValues[2])
                    if (line.hasNewline && trailing.isEmpty()) {
                        flushPending(newCommitted)
                        newCommitted += block
                        newCommittedOffset = line.nextLineOffset
                    } else {
                        flushPending(trailing)
                        trailing += block
                    }
                    i++
                }

                header.isNotEmpty() && header.size == divider.size && divider.all(MARKDOWN_TABLE_CELL::matches) -> {
                    var j = i + 2
                    val rows = mutableListOf<List<String>>()
                    while (j < lines.size && lines[j].text.isNotBlank() && '|' in lines[j].text) {
                        val cells = tableCells(lines[j++].text)
                        rows += List(header.size) { cells.getOrElse(it) { "" } }
                    }
                    val finalized = j < lines.size && lines[j].hasNewline
                    val block = ChatBlock.Table(header, rows)
                    if (finalized && trailing.isEmpty()) {
                        flushPending(newCommitted)
                        newCommitted += block
                        newCommittedOffset = lines[j].startOffset
                    } else {
                        flushPending(trailing)
                        trailing += block
                    }
                    i = j
                }

                (leadChar == '-' || leadChar == '*' || leadChar == '_') && MARKDOWN_RULE.matches(lineText) -> {
                    if (line.hasNewline && trailing.isEmpty()) {
                        flushPending(newCommitted)
                        newCommitted += ChatBlock.Rule
                        newCommittedOffset = line.nextLineOffset
                    } else {
                        flushPending(trailing)
                        trailing += ChatBlock.Rule
                    }
                    i++
                }

                else -> {
                    pending += lineText
                    i++
                }
            }
        }

        // Nothing but text: show it exactly as it came.
        if (!hasCommitted && newCommitted.isEmpty() && trailing.isEmpty()) {
            val single = listOf(ChatBlock.Text(raw))
            cachedRaw = raw
            lastBlocks = single
            return single
        }

        flushPending(trailing)
        if (newCommitted.isNotEmpty()) {
            committedBlocks = committedBlocks + newCommitted
            committedLength += newCommittedOffset
        }
        val combined = if (trailing.isEmpty()) committedBlocks else committedBlocks + trailing
        cachedRaw = raw
        lastBlocks = combined
        return combined
    }
}

/**
 * Splits a reply into blocks. Safe on half-streamed text: an unclosed fence
 * runs to the end, and a table stays text until its `|---|` line has arrived.
 */
internal fun parseChatBlocks(raw: String): List<ChatBlock> = ChatBlockCache().parse(raw)

/**
 * A reply as it reads, for Copy and Share: no `#`, `**` or fences, which other apps show as they are. Code keeps
 * every character, a link keeps its address, and a table gives one line per row.
 */
internal fun replyAsPlainText(raw: String): String =
    parseChatBlocks(replyChartsAsText(raw))
        .mapNotNull { block ->
            when (block) {
                is ChatBlock.Text -> plainInline(block.raw)
                is ChatBlock.Heading -> plainInline(block.raw)
                is ChatBlock.Code -> block.text
                is ChatBlock.Table -> (listOf(block.header) + block.rows).joinToString("\n") { plainRow(it) }
                ChatBlock.Rule -> null
            }
        }.joinToString("\n\n")
        .trim()

private fun plainRow(cells: List<String>): String = cells.joinToString(" | ") { plainInline(it) }

private fun plainInline(text: String): String =
    stripChatMarkdown(
        MARKDOWN_LINK.replace(text) { match ->
            val (label, url) = match.destructured
            when {
                !url.startsWith("https://") -> match.value
                label == url -> url
                else -> "$label: $url"
            }
        },
    )

/** One web page a reply names at its end; [id] is the number the reply uses for it, as in "[1]". */
internal data class ReplySource(
    val id: String,
    val title: String,
    val url: String,
)

private const val SOURCES_MARK = "\n\nSources:\n"
private val SOURCE_ENTRY = Regex("""\[(\d{1,3})]([^\n]*)\n(\S+)""")

/**
 * Takes the "Sources:" list that the server adds at the end of a web reply off its text. A list that is still
 * arriving, or that has a link the app would not open, stays in the text.
 */
internal fun splitReplySources(raw: String): Pair<String, List<ReplySource>> {
    val untouched = raw to emptyList<ReplySource>()
    val start = raw.lastIndexOf(SOURCES_MARK)
    if (start == -1) return untouched
    val sources =
        raw.substring(start + SOURCES_MARK.length).trim().split("\n\n").map { entry ->
            val (id, title, url) = SOURCE_ENTRY.matchEntire(entry.trim())?.destructured ?: return untouched
            if (!UrlOpener.isWebUrl(url)) return untouched
            ReplySource(id, title.trim().ifEmpty { url.substringAfter("://").substringBefore('/') }, url)
        }
    return raw.substring(0, start).trimEnd() to sources
}

/** A paragraph ([level] 0, no [marker]) or one list item of a [ChatBlock.Text]; [level] 1 is the outer list. */
internal data class ChatTextPart(
    val level: Int,
    val marker: String?,
    val text: String,
)

private val LIST_ITEM = Regex("""^([ \t]*)([*\-•]|\d{1,3}[.)])[ \t]+(.*)$""")

/**
 * Splits a text block into paragraphs and list items, so each item is drawn at its own depth. An item is nested
 * when it is at least two spaces deeper than the one above. Text without a list stays one untouched part.
 */
internal fun chatTextParts(raw: String): List<ChatTextPart> {
    val parts = mutableListOf<ChatTextPart>()
    val paragraph = mutableListOf<String>()
    val indents = mutableListOf<Int>()
    var afterItem = false

    fun flush() {
        val text = paragraph.dropWhile { it.isBlank() }.dropLastWhile { it.isBlank() }.joinToString("\n")
        if (text.isNotEmpty()) parts += ChatTextPart(0, null, text)
        paragraph.clear()
    }
    raw.lineSequence().forEach { line ->
        val item = LIST_ITEM.matchEntire(line)
        when {
            item != null -> {
                flush()
                val indent = item.groupValues[1].replace("\t", "    ").length
                while (indents.isNotEmpty() && indent < indents.last() + 2) indents.removeAt(indents.lastIndex)
                indents += indent
                val glyph = item.groupValues[2]
                val marker =
                    when {
                        glyph[0].isDigit() -> glyph
                        indents.size == 1 -> "•"
                        indents.size == 2 -> "◦"
                        else -> "▪"
                    }
                parts += ChatTextPart(indents.size, marker, item.groupValues[3])
                afterItem = true
            }

            // An indented line right under an item is the rest of that item.
            afterItem && line.isNotBlank() && line[0].isWhitespace() -> {
                val last = parts.removeAt(parts.lastIndex)
                parts += last.copy(text = last.text + "\n" + line.trim())
            }

            else -> {
                paragraph += line
                afterItem = false
                if (line.isNotBlank()) indents.clear()
            }
        }
    }
    if (parts.isEmpty()) return listOf(ChatTextPart(0, null, raw))
    flush()
    return parts
}

/** Opens a canvas by id for a `dua://canvas/<id>` link in a reply; null where nothing can open it. */
internal val LocalOpenCanvas = compositionLocalOf<((String) -> Unit)?> { null }

/** Opens one of the owner's channels for a `dua://channel/<id>` link in a reply; null where nothing can. */
internal val LocalOpenChannel = compositionLocalOf<((String) -> Unit)?> { null }

/** An agent reply drawn block by block; code and tables scroll sideways on their own. */
@Composable
internal fun ChatMarkdown(
    raw: String,
    modifier: Modifier = Modifier,
    urlOpener: UrlOpener = rememberUrlOpener(),
) {
    val spacing = LocalDuaGenAISpacing.current
    val linkColor = teamilyPalette().accentText
    val ink = MaterialTheme.colorScheme.onSurface
    val reading = readingModeMetrics(LocalReadingMode.current)
    val body = DuaGenAITextStyles.chatReply
    val readingBody = if (LocalReadingMode.current == ReadingMode.Balanced) body else reading.replyBody
    val blockCache = remember { ChatBlockCache() }
    val (reply, sources) = remember(raw) { splitReplySources(raw) }
    val blocks = remember(reply) { blockCache.parse(reply) }
    val openCanvas = LocalOpenCanvas.current
    val openChannel = LocalOpenChannel.current
    val hasCanvasHandler = openCanvas != null
    val hasChannelHandler = openChannel != null
    val currentOpenCanvas by rememberUpdatedState(openCanvas)
    val currentOpenChannel by rememberUpdatedState(openChannel)
    val currentUrlOpener by rememberUpdatedState(urlOpener)
    val stableOpenCanvas: ((String) -> Unit)? =
        remember(hasCanvasHandler) {
            if (hasCanvasHandler) { id -> currentOpenCanvas?.invoke(id) } else null
        }
    val stableOpenChannel: ((String) -> Unit)? =
        remember(hasChannelHandler) {
            if (hasChannelHandler) { id -> currentOpenChannel?.invoke(id) } else null
        }
    val stableOpenUrl: (String) -> Unit =
        remember {
            { url -> currentUrlOpener.open(url) }
        }

    fun inline(text: String) =
        formatChatMarkdown(
            text,
            linkColor,
            onOpenCanvas = stableOpenCanvas,
            onOpenChannel = stableOpenChannel,
            onOpenLink = stableOpenUrl,
        )
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(reading.blockGap)) {
        blocks.forEach { block ->
            when (block) {
                is ChatBlock.Text -> {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                        remember(block) { chatTextParts(block.raw) }.forEach { part ->
                            val text: @Composable (Modifier) -> Unit = { partModifier ->
                                Text(
                                    text =
                                        remember(part, linkColor, hasCanvasHandler, hasChannelHandler) {
                                            inline(part.text)
                                        },
                                    style = readingBody,
                                    color = ink,
                                    modifier = partModifier,
                                )
                            }
                            if (part.marker == null) {
                                text(Modifier)
                            } else {
                                // One 16dp step per level, up to four, so deep items keep room for their text.
                                Row(Modifier.padding(start = spacing.lg * (part.level.coerceAtMost(4) - 1))) {
                                    Text(
                                        text = part.marker,
                                        style = readingBody,
                                        color = ink,
                                        modifier =
                                            Modifier
                                                .widthIn(min = spacing.lg)
                                                .padding(end = spacing.xs)
                                                .alignByBaseline(),
                                    )
                                    text(Modifier.weight(1f).alignByBaseline())
                                }
                            }
                        }
                    }
                }

                is ChatBlock.Heading -> {
                    Text(
                        text = remember(block, linkColor, hasCanvasHandler, hasChannelHandler) { inline(block.raw) },
                        style =
                            if (block.level <= 2) {
                                MaterialTheme.typography.titleMedium
                            } else {
                                readingBody.copy(fontWeight = FontWeight.Bold)
                            },
                        color = ink,
                        modifier = Modifier.semantics { heading() },
                    )
                }

                is ChatBlock.Code -> {
                    ChatFence(block = block, body = readingBody, ink = ink)
                }

                is ChatBlock.Table -> {
                    Column(
                        modifier =
                            Modifier
                                .testTag("chat_table")
                                .horizontalScroll(rememberScrollState()),
                    ) {
                        (listOf(block.header) + block.rows).forEachIndexed { row, cells ->
                            Row {
                                cells.forEach { cell ->
                                    Text(
                                        text =
                                            remember(cell, linkColor, hasCanvasHandler, hasChannelHandler) {
                                                inline(cell)
                                            },
                                        style =
                                            if (row == 0) {
                                                readingBody.copy(fontWeight = FontWeight.Bold)
                                            } else {
                                                readingBody
                                            },
                                        color = ink,
                                        modifier =
                                            Modifier
                                                .width(132.dp)
                                                .padding(end = spacing.sm, top = spacing.xs, bottom = spacing.xs),
                                    )
                                }
                            }
                            DuaDivider(modifier = Modifier.width(132.dp * cells.size))
                        }
                    }
                }

                ChatBlock.Rule -> {
                    DuaDivider()
                }
            }
        }
        if (sources.isNotEmpty()) ReplySources(sources, onOpen = stableOpenUrl)
    }
}

/** The pages a reply used, as small chips with the page's name in place of its long link. */
@Composable
private fun ReplySources(
    sources: List<ReplySource>,
    onOpen: (String) -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val accent = teamilyPalette().accentText
    val openLabel = stringResource(R.string.chat_source_open)
    DisableSelection {
        Column {
            Text(
                text = stringResource(R.string.chat_sources),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { heading() },
            )
            // Each chip is drawn 36dp high in a 48dp touch target, so the rows need no gap of their own.
            FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.smd)) {
                sources.forEach { source ->
                    val label = stringResource(R.string.chat_source_cd, source.id, source.title)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.smd),
                        modifier =
                            Modifier
                                .testTag("chat_source")
                                .minTouchTarget()
                                .clip(TeamilyShapes.capsule)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .clickable(role = Role.Button, onClickLabel = openLabel) { onOpen(source.url) }
                                .semantics(mergeDescendants = true) { contentDescription = label }
                                .heightIn(min = 36.dp)
                                .padding(horizontal = spacing.s14),
                    ) {
                        Icon(
                            imageVector = DuaIcons.Globe,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "${source.id} ${source.title}",
                            style = MaterialTheme.typography.labelLarge,
                            color = accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun CodeBlock(
    block: ChatBlock.Code,
    body: TextStyle,
    ink: Color,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val codeCopy = rememberCodeCopy(block.text)
    val copied = codeCopy.copied
    var fullScreen by rememberSaveable { mutableStateOf(false) }
    val languageLabel = block.language.ifBlank { stringResource(R.string.chat_code_fallback_label) }
    val copyActionLabel = stringResource(if (copied) R.string.chat_copied_short else R.string.chat_action_copy)
    val copyCd = stringResource(if (copied) R.string.chat_copied_short else R.string.chat_code_copy_cd)
    val actionTint = if (copied) teamilyPalette().accentText else MaterialTheme.colorScheme.onSurfaceVariant

    if (fullScreen) CodeViewer(languageLabel, block.text) { fullScreen = false }
    Surface(
        shape = TeamilyShapes.xs,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag("chat_code"),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            DisableSelection {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(start = spacing.sm, end = spacing.xs),
                ) {
                    Text(
                        text = languageLabel,
                        style = MaterialTheme.typography.labelMedium.merge(TeamilyMonoStyle),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier =
                            Modifier
                                .weight(1f, fill = false)
                                .padding(vertical = spacing.xs)
                                .testTag("chat_code_language"),
                    )
                    Row {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.xs, Alignment.CenterHorizontally),
                            modifier =
                                Modifier
                                    .testTag("chat_code_copy")
                                    .minTouchTarget()
                                    .defaultMinSize(minWidth = MinTouchTarget, minHeight = MinTouchTarget)
                                    .clip(TeamilyShapes.xs)
                                    .clickable(
                                        role = Role.Button,
                                        onClickLabel = copyCd,
                                        onClick = codeCopy.copy,
                                    ).semantics(mergeDescendants = true) {
                                        contentDescription = copyCd
                                    }.padding(horizontal = spacing.smd, vertical = spacing.xs),
                        ) {
                            Icon(
                                imageVector = if (copied) DuaIcons.Check else DuaIcons.Copy,
                                contentDescription = null,
                                tint = actionTint,
                                modifier = Modifier.size(sizes.searchIcon),
                            )
                            Text(
                                text = copyActionLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = actionTint,
                                maxLines = 1,
                            )
                        }
                        Box(
                            Modifier
                                .size(MinTouchTarget)
                                .clip(TeamilyShapes.xs)
                                .clickable(role = Role.Button) { fullScreen = true }
                                .testTag("chat_code_open"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                DuaIcons.Maximize2,
                                contentDescription = stringResource(R.string.chat_code_open_cd),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(sizes.searchIcon),
                            )
                        }
                    }
                }
            }
            DuaDivider()
            Text(
                text = block.text,
                style = body.merge(TeamilyMonoStyle),
                color = ink,
                softWrap = false,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(spacing.sm),
            )
        }
    }
}
