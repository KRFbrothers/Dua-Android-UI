package ai.duagenai.design.core.common

import ai.duagenai.design.core.data.isOfficialAgentId
import ai.duagenai.design.core.designsystem.TeamilyMonoFontFamily
import ai.duagenai.design.core.ui.UrlOpener
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle

/**
 * Dua AI's local conversation id.
 *
 * The hero card and the pinned "Dua AI" row on Agent home open this thread. A
 * signed-in send posts `mode: "agent"` and `stream: true` to the engine, with
 * the enabled skill ids. It is a stable id, so `CubeCatalog.forEntity` gives
 * the thread a cube the same way it gives every other thread one.
 */
const val AGENT_CHAT_ID = "chat_agent"

/**
 * True for the single official Dua AI agent thread — whether opened from
 * Home's local route ([AGENT_CHAT_ID]) or from backend agent id `"dua-ai"`.
 */
fun isOfficialAgentThread(chatId: String): Boolean = chatId == AGENT_CHAT_ID || isOfficialAgentId(chatId)

private val NOW_LABEL_FORMAT: ThreadLocal<java.text.SimpleDateFormat> =
    ThreadLocal.withInitial { java.text.SimpleDateFormat("h:mm a", java.util.Locale.US) }

/** The clock label a freshly sent message carries, e.g. "9:41 AM". */
internal fun nowLabel(): String {
    val format = NOW_LABEL_FORMAT.get()!!
    format.timeZone = java.util.TimeZone.getDefault()
    return format.format(java.util.Date())
}

/**
 * Lightweight chat markdown so an agent reply does not show raw `* **Heading:**`.
 *
 * `**bold**` becomes bold, `*italic*` italic, `` `code` `` becomes monospace, and a line that
 * starts with `* ` or `- ` becomes a `• ` bullet. Anything else is left as text.
 *
 * With [onOpenLink], `[label](https://…)` and bare `https://…` become tappable
 * links. Only https urls do ([UrlOpener.isWebUrl]); any other scheme stays the
 * literal text the server sent.
 *
 * `[title](dua://canvas/<id>)` (Duet inline link, Dua-Backend `canvasLinks`) becomes a link that
 * calls [onOpenCanvas] with the id; without [onOpenCanvas] only the title shows.
 * `[Open in <channel>](dua://channel/<id>)` (Dua-Backend `channelLinks`) does the same through [onOpenChannel].
 */
internal fun formatChatMarkdown(
    raw: String,
    linkColor: Color = Color.Unspecified,
    onOpenCanvas: ((String) -> Unit)? = null,
    onOpenChannel: ((String) -> Unit)? = null,
    onOpenLink: ((String) -> Unit)? = null,
): AnnotatedString {
    val normalized = normalizeChatBullets(raw)
    return buildAnnotatedString { appendChatInline(normalized, linkColor, onOpenLink, onOpenCanvas, onOpenChannel) }
}

/**
 * Plain-text equivalent of [formatChatMarkdown] without allocating Compose
 * [AnnotatedString], [SpanStyle], or [LinkAnnotation] objects.
 */
internal fun stripChatMarkdown(raw: String): String {
    val normalized = normalizeChatBullets(raw)
    return buildString(normalized.length) { appendChatInlinePlain(normalized) }
}

private fun normalizeChatBullets(raw: String): String =
    raw.lineSequence().joinToString("\n") { line ->
        val lead = line.takeWhile { it == ' ' || it == '\t' }
        val body = line.substring(lead.length)
        when {
            body.startsWith("* ") -> lead + "• " + body.removePrefix("* ")
            body.startsWith("- ") -> lead + "• " + body.removePrefix("- ")
            else -> line
        }
    }

private fun StringBuilder.appendChatInlinePlain(text: String) {
    var index = 0
    while (index < text.length) {
        if (text.startsWith("**", index)) {
            val end = text.indexOf("**", startIndex = index + 2)
            if (end != -1) {
                appendChatInlinePlain(text.substring(index + 2, end))
                index = end + 2
                continue
            }
        }
        if (text[index] == '*') {
            val end = italicEnd(text, index)
            if (end != -1) {
                appendChatInlinePlain(text.substring(index + 1, end))
                index = end + 1
                continue
            }
        }
        if (text[index] == '`') {
            val end = text.indexOf('`', startIndex = index + 1)
            if (end != -1) {
                append(text, index + 1, end)
                index = end + 1
                continue
            }
        }
        if (text[index] == '[') {
            val match = MARKDOWN_LINK.find(text, index)?.takeIf { it.range.first == index }
            val url = match?.groupValues?.get(2)
            if (match != null && url != null && (canvasIdOf(url) != null || channelIdOf(url) != null)) {
                append(match.groupValues[1])
                index = match.range.last + 1
                continue
            }
        }
        append(text[index])
        index++
    }
}

private fun AnnotatedString.Builder.appendChatInline(
    text: String,
    linkColor: Color,
    onOpenLink: ((String) -> Unit)?,
    onOpenCanvas: ((String) -> Unit)? = null,
    onOpenChannel: ((String) -> Unit)? = null,
) {
    val styles = TextLinkStyles(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline))

    fun link(
        label: String,
        url: String,
    ) {
        withLink(LinkAnnotation.Clickable(url, styles) { onOpenLink?.invoke(url) }) { append(label) }
    }
    var index = 0
    while (index < text.length) {
        if (text.startsWith("**", index)) {
            val end = text.indexOf("**", startIndex = index + 2)
            if (end != -1) {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                    appendChatInline(text.substring(index + 2, end), linkColor, onOpenLink, onOpenCanvas, onOpenChannel)
                }
                index = end + 2
                continue
            }
        }
        if (text[index] == '*') {
            val end = italicEnd(text, index)
            if (end != -1) {
                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                    appendChatInline(text.substring(index + 1, end), linkColor, onOpenLink, onOpenCanvas, onOpenChannel)
                }
                index = end + 1
                continue
            }
        }
        if (text[index] == '`') {
            val end = text.indexOf('`', startIndex = index + 1)
            if (end != -1) {
                withStyle(SpanStyle(fontFamily = TeamilyMonoFontFamily)) {
                    append(text.substring(index + 1, end))
                }
                index = end + 1
                continue
            }
        }
        if (text[index] == '[') {
            val match = MARKDOWN_LINK.matchAt(text, index)
            if (match != null) {
                val label = match.groupValues[1]
                val target = match.groupValues[2]
                val canvasId = canvasIdOf(target)
                val channelId = if (canvasId == null) channelIdOf(target) else null
                when {
                    canvasId != null || channelId != null -> {
                        val open: (() -> Unit)? =
                            when {
                                canvasId != null -> onOpenCanvas?.let { { it(canvasId) } }
                                channelId != null -> onOpenChannel?.let { { it(channelId) } }
                                else -> null
                            }
                        if (open != null) {
                            withLink(LinkAnnotation.Clickable(target, styles) { open() }) { append(label) }
                        } else {
                            append(label)
                        }
                        index = match.range.last + 1
                        continue
                    }

                    onOpenLink != null && UrlOpener.isWebUrl(target) -> {
                        link(label, target)
                        index = match.range.last + 1
                        continue
                    }
                }
            }
        }
        if (onOpenLink != null && text.startsWith("https://", index)) {
            var end = index
            while (end < text.length && !text[end].isWhitespace() && text[end] !in "<>\"`*|[]") end++
            var url = text.substring(index, end).trimEnd('.', ',', ';', ':', '!', '?', '\'')
            // "(see https://a.b/c)": the closing bracket belongs to the sentence.
            while (url.endsWith(')') && url.count { it == ')' } > url.count { it == '(' }) {
                url = url.dropLast(1).trimEnd('.', ',', ';', ':', '!', '?', '\'')
            }
            if (UrlOpener.isWebUrl(url)) {
                link(url, url)
                index += url.length
                continue
            }
        }
        append(text[index])
        index++
    }
}

/**
 * The closing `*` of the `*italic*` that opens at [start], or -1 when that star is plain text. Both stars must
 * hug their words on one line, with no letter or digit outside them, so `2 * 3`, `2*3*4` and `*.kt` stay as typed.
 */
private fun italicEnd(
    text: String,
    start: Int,
): Int {
    val before = text.getOrNull(start - 1)
    val first = text.getOrNull(start + 1)
    if (before != null && !before.isWhitespace() && before !in "([{\"'“‘") return -1
    if (first == null || first.isWhitespace() || first == '*' || first == '.') return -1
    var i = start + 1
    while (i < text.length && text[i] != '\n') {
        if (text[i] != '*') {
            i++
            continue
        }
        var runEnd = i
        while (runEnd < text.length && text[runEnd] == '*') runEnd++
        // A run of two or more stars is bold, not the end of the italic.
        val after = text.getOrNull(runEnd)
        if (runEnd - i == 1 && !text[i - 1].isWhitespace() && (after == null || !after.isLetterOrDigit())) return i
        i = runEnd
    }
    return -1
}

/** The id in `dua://canvas/<id>`, or null for any other url or a malformed id. */
internal fun canvasIdOf(url: String): String? =
    url.removePrefix(CANVAS_LINK_PREFIX).takeIf { url.startsWith(CANVAS_LINK_PREFIX) && CANVAS_ID.matches(it) }

internal const val CANVAS_LINK_PREFIX = "dua://canvas/"

/** The conversation id in `dua://channel/<id>` (Dua-Backend `channelLinks`), or null for any other url. */
internal fun channelIdOf(url: String): String? =
    url.removePrefix(CHANNEL_LINK_PREFIX).takeIf { url.startsWith(CHANNEL_LINK_PREFIX) && CHANNEL_ID.matches(it) }

internal const val CHANNEL_LINK_PREFIX = "dua://channel/"
private val CHANNEL_ID = Regex("[0-9A-Fa-f]{8}-[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4}-[0-9A-Fa-f]{12}")
private val CANVAS_ID = Regex("[A-Za-z0-9_-]{1,80}")

internal val MARKDOWN_LINK = Regex("""\[([^\[\]\n]+)]\(([^()\s]*(?:\([^()\s]*\)[^()\s]*)*)\)""")
internal val MARKDOWN_HEADING = Regex("""^ {0,3}(#{1,6})\s+(.+?)(?:\s+#+)?\s*$""")
internal val MARKDOWN_FENCE = Regex("""^\s*(`{3,}|~{3,})([^`]*)$""")
internal val MARKDOWN_RULE = Regex("""^ {0,3}(-{3,}|\*{3,}|_{3,})\s*$""")
internal val MARKDOWN_TABLE_CELL = Regex("""^:?-+:?$""")
