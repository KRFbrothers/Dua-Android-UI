package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.core.common.MARKDOWN_FENCE
import ai.duagenai.design.core.common.MARKDOWN_HEADING
import ai.duagenai.design.core.common.MARKDOWN_RULE
import ai.duagenai.design.core.common.MARKDOWN_TABLE_CELL
import ai.duagenai.design.core.common.formatChatMarkdown
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.TeamilyMonoStyle
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.ui.DuaDivider
import ai.duagenai.design.core.ui.UrlOpener
import ai.duagenai.design.core.ui.rememberUrlOpener
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** One block of an agent reply. [Text] keeps its raw lines for [formatChatMarkdown]. */
internal sealed interface ChatBlock {
    data class Text(val raw: String) : ChatBlock
    data class Heading(val level: Int, val raw: String) : ChatBlock
    data class Code(val text: String) : ChatBlock
    data class Table(val header: List<String>, val rows: List<List<String>>) : ChatBlock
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

/**
 * Splits a reply into blocks. Safe on half-streamed text: an unclosed fence
 * runs to the end, and a table stays text until its `|---|` line has arrived.
 */
internal fun parseChatBlocks(raw: String): List<ChatBlock> {
    val lines = raw.replace("\r\n", "\n").split("\n")
    val blocks = mutableListOf<ChatBlock>()
    val pending = mutableListOf<String>()
    fun flush() {
        val text = pending.dropWhile { it.isBlank() }.dropLastWhile { it.isBlank() }.joinToString("\n")
        if (text.isNotEmpty()) blocks += ChatBlock.Text(text)
        pending.clear()
    }
    var i = 0
    while (i < lines.size) {
        val line = lines[i]
        val fence = MARKDOWN_FENCE.matchEntire(line)
        val heading = MARKDOWN_HEADING.matchEntire(line)
        val header = if ('|' in line) tableCells(line) else emptyList()
        val divider = lines.getOrNull(i + 1)?.takeIf { '|' in it }?.let(::tableCells).orEmpty()
        when {
            fence != null -> {
                flush()
                val marker = fence.groupValues[1]
                val body = mutableListOf<String>()
                i++
                while (i < lines.size) {
                    val close = lines[i].trim()
                    if (close.length >= marker.length && close.all { it == marker[0] }) break
                    body += lines[i++]
                }
                i++
                blocks += ChatBlock.Code(body.joinToString("\n"))
            }
            heading != null -> {
                flush()
                blocks += ChatBlock.Heading(heading.groupValues[1].length, heading.groupValues[2])
                i++
            }
            header.isNotEmpty() && header.size == divider.size && divider.all(MARKDOWN_TABLE_CELL::matches) -> {
                flush()
                i += 2
                val rows = mutableListOf<List<String>>()
                while (i < lines.size && lines[i].isNotBlank() && '|' in lines[i]) {
                    val cells = tableCells(lines[i++])
                    rows += List(header.size) { cells.getOrElse(it) { "" } }
                }
                blocks += ChatBlock.Table(header, rows)
            }
            MARKDOWN_RULE.matches(line) -> {
                flush()
                blocks += ChatBlock.Rule
                i++
            }
            else -> {
                pending += line
                i++
            }
        }
    }
    // Nothing but text: show it exactly as it came.
    if (blocks.isEmpty()) return listOf(ChatBlock.Text(raw))
    flush()
    return blocks
}

/** A paragraph ([level] 0, no [marker]) or one list item of a [ChatBlock.Text]; [level] 1 is the outer list. */
internal data class ChatTextPart(val level: Int, val marker: String?, val text: String)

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
                val marker = when {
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
internal val LocalOpenCanvas = staticCompositionLocalOf<((String) -> Unit)?> { null }

/** Opens one of the owner's channels for a `dua://channel/<id>` link in a reply; null where nothing can. */
internal val LocalOpenChannel = staticCompositionLocalOf<((String) -> Unit)?> { null }

/** An agent reply drawn block by block; code and tables scroll sideways on their own. */
@Composable
internal fun ChatMarkdown(raw: String, modifier: Modifier = Modifier, urlOpener: UrlOpener = rememberUrlOpener()) {
    val spacing = LocalDuaGenAISpacing.current
    val linkColor = teamilyPalette().accentText
    val ink = MaterialTheme.colorScheme.onSurface
    val body = DuaGenAITextStyles.chatReply
    val blocks = remember(raw) { parseChatBlocks(raw) }
    val openCanvas = LocalOpenCanvas.current
    val openChannel = LocalOpenChannel.current
    fun inline(text: String) =
        formatChatMarkdown(text, linkColor, onOpenCanvas = openCanvas, onOpenChannel = openChannel) { urlOpener.open(it) }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(spacing.md)) {
        blocks.forEach { block ->
            when (block) {
                is ChatBlock.Text -> Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    remember(block) { chatTextParts(block.raw) }.forEach { part ->
                        val text: @Composable (Modifier) -> Unit = { partModifier ->
                            Text(
                                text = remember(part, linkColor, urlOpener, openCanvas) { inline(part.text) },
                                style = body,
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
                                    style = body,
                                    color = ink,
                                    modifier = Modifier
                                        .widthIn(min = spacing.lg)
                                        .padding(end = spacing.xs)
                                        .alignByBaseline(),
                                )
                                text(Modifier.weight(1f).alignByBaseline())
                            }
                        }
                    }
                }
                is ChatBlock.Heading -> Text(
                    text = remember(block, linkColor, urlOpener, openCanvas) { inline(block.raw) },
                    style = if (block.level <= 2) {
                        MaterialTheme.typography.titleMedium
                    } else {
                        body.copy(fontWeight = FontWeight.Bold)
                    },
                    color = ink,
                    modifier = Modifier.semantics { heading() },
                )
                is ChatBlock.Code -> Surface(
                    shape = TeamilyShapes.xs,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.testTag("chat_code"),
                ) {
                    Text(
                        text = block.text,
                        style = body.merge(TeamilyMonoStyle),
                        color = ink,
                        softWrap = false,
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(spacing.sm),
                    )
                }
                is ChatBlock.Table -> Column(
                    modifier = Modifier
                        .testTag("chat_table")
                        .horizontalScroll(rememberScrollState()),
                ) {
                    (listOf(block.header) + block.rows).forEachIndexed { row, cells ->
                        Row {
                            cells.forEach { cell ->
                                Text(
                                    text = remember(cell, linkColor, urlOpener) { inline(cell) },
                                    style = if (row == 0) body.copy(fontWeight = FontWeight.Bold) else body,
                                    color = ink,
                                    modifier = Modifier
                                        .width(132.dp)
                                        .padding(end = spacing.sm, top = spacing.xs, bottom = spacing.xs),
                                )
                            }
                        }
                        DuaDivider(modifier = Modifier.width(132.dp * cells.size))
                    }
                }
                ChatBlock.Rule -> DuaDivider()
            }
        }
    }
}
