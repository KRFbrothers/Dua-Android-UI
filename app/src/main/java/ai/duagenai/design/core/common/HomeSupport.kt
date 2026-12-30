package ai.duagenai.design.core.common

import ai.duagenai.design.core.model.ArtifactItem
import ai.duagenai.design.core.model.ConversationItem
import ai.duagenai.design.nav.DUA_THREAD_TITLE
import androidx.compose.runtime.compositionLocalOf
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * The official agent's shown name (owner decision 30 Dec 2026; code comments still say "Dua AI").
 * Copy in UI reads from `strings.xml`.
 */
internal const val DUA_AI_TITLE = "Dua"

/** Its name until 30 Dec 2026. Chats and notes saved before then still hold it, so it is read but never shown. */
internal const val DUA_AI_OLD_TITLE = "Dua Gen AI"

/** A chat's name on screen: one saved under Dua's old name reads [DUA_AI_TITLE]. A group keeps its name. */
internal fun shownChatTitle(
    title: String,
    isGroup: Boolean = false,
): String = if (!isGroup && title.trim() == DUA_AI_OLD_TITLE) DUA_AI_TITLE else title

internal fun shownChatTitle(item: ConversationItem): String = shownChatTitle(item.title, item.isGroup)

private val DEFAULT_CHAT_TITLES = setOf(DUA_THREAD_TITLE, DUA_AI_OLD_TITLE, "New chat")

/** The chat still has the title every new one is saved with, so its title does not tell it apart. */
internal fun hasDefaultChatTitle(
    title: String,
    isGroup: Boolean = false,
): Boolean =
    !isGroup && title.trim().let { it.isEmpty() || it in DEFAULT_CHAT_TITLES }

/** Mirrors `R.string.dua_ai_hero_subtitle`; the UI reads the resource. */
internal const val DUA_AI_HERO_SUBTITLE = "The official agent of Dua"
internal const val DUA_AI_PINNED_SUBTITLE = "I'm Dua \u2014 the official agent"

internal val ISO_FRACTIONAL_SECONDS_REGEX = Regex("\\.\\d+")
private val PREVIEW_BLOCK_MARK_REGEX = Regex("^(#{1,6}|>)\\s+")

/** Heading marks and dividers inside a line. A single # stays there: it can be plain text, as in "room # 5". */
private val PREVIEW_INLINE_MARK_REGEX = Regex("(?<!\\S)(#{2,6}|-{3,})(?!\\S)\\s*")

/** The line a sent photo, video or file leaves in the message text; a row shows only the name. */
private val PREVIEW_ATTACHED_REGEX = Regex("\\[Attached \\w+: ([^\\]]+?)(?: \\([^()]*\\))?(?: #\\d+)?\\]")
private val UTC_TIME_ZONE: TimeZone = TimeZone.getTimeZone("UTC")

// Avoid ThreadLocal.withInitial (API 26) because minSdk is 24 without desugaring.
internal fun <T> threadLocal(initial: () -> T): ThreadLocal<T> =
    object : ThreadLocal<T>() {
        override fun initialValue(): T = initial()
    }

private val CHAT_ISO_PARSER = threadLocal { SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US) }
private val CHAT_TIME_TODAY_FORMAT = threadLocal { SimpleDateFormat("h:mm a", Locale.US) }
private val CHAT_TIME_THIS_YEAR_FORMAT = threadLocal { SimpleDateFormat("d MMM", Locale.US) }
private val CHAT_TIME_OLDER_FORMAT = threadLocal { SimpleDateFormat("d MMM yyyy", Locale.US) }
private val CHAT_TIME_CALENDAR = threadLocal { Calendar.getInstance(Locale.US) }

/**
 * Parses an ISO-8601 timestamp on minSdk 24 using a shared [ThreadLocal] [SimpleDateFormat].
 * Trims surrounding whitespace, strips fractional seconds, and normalizes a trailing `Z` to `+00:00`.
 */
internal fun parseIsoTimestamp(raw: String): Date? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    // SimpleDateFormat (minSdk 24) cannot read microseconds, so drop the fraction.
    val normalized =
        trimmed.replace(ISO_FRACTIONAL_SECONDS_REGEX, "").let {
            if (it.endsWith("Z")) it.dropLast(1) + "+00:00" else it
        }
    val parser = CHAT_ISO_PARSER.get()!!
    parser.timeZone = UTC_TIME_ZONE
    return runCatching { parser.parse(normalized) }.getOrNull()
}

/**
 * Today shows the time, this year the day, older the date. A value that is not
 * an ISO timestamp is shown as it is.
 */
internal fun formatChatTime(
    raw: String,
    now: Date = Date(),
    zone: TimeZone = TimeZone.getDefault(),
): String {
    val at = parseIsoTimestamp(raw) ?: return raw
    val cal = CHAT_TIME_CALENDAR.get()!!
    cal.timeZone = zone
    cal.time = now
    val nowEra = cal.get(Calendar.ERA)
    val nowYear = cal.get(Calendar.YEAR)
    val nowDay = cal.get(Calendar.DAY_OF_YEAR)
    cal.time = at
    val sameYear = cal.get(Calendar.ERA) == nowEra && cal.get(Calendar.YEAR) == nowYear
    val formatter =
        when {
            sameYear && cal.get(Calendar.DAY_OF_YEAR) == nowDay -> CHAT_TIME_TODAY_FORMAT.get()!!
            sameYear -> CHAT_TIME_THIS_YEAR_FORMAT.get()!!
            else -> CHAT_TIME_OLDER_FORMAT.get()!!
        }
    formatter.timeZone = zone
    return formatter.format(at)
}

/**
 * When a canvas was made, from the server's row time. Its stored label is only the fallback, and not
 * when it is "Just now": that word is saved with the canvas and never changes, so it is wrong a minute later.
 */
internal fun artifactTime(
    artifact: ArtifactItem,
    now: Date = Date(),
    zone: TimeZone = TimeZone.getDefault(),
): String =
    if (artifact.createdAt.isNotBlank()) {
        formatChatTime(artifact.createdAt, now, zone)
    } else {
        artifact.timestamp.takeUnless { it.equals("Just now", ignoreCase = true) }.orEmpty()
    }

/** Ids of chats whose last send failed (see `ChatTranscriptStore.failedChats`). */
internal val LocalFailedChatIds = compositionLocalOf { emptySet<String>() }

/**
 * The server preview is raw markdown; a list row shows it as one plain line. The server may already have
 * joined the lines, so heading marks and dividers go from the middle too.
 */
internal fun chatPreviewText(raw: String): String {
    val noBlockMarks =
        replyChartsAsTitles(raw)
            .lineSequence()
            .joinToString(" ") { it.trim().replace(PREVIEW_BLOCK_MARK_REGEX, "") }
            .replace(PREVIEW_INLINE_MARK_REGEX, "")
            .replace(PREVIEW_ATTACHED_REGEX, "$1")
    return stripChatMarkdown(noBlockMarks).replace("```", "").replace("**", "").trim()
}
