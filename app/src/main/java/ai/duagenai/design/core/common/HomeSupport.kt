package ai.duagenai.design.core.common

import ai.duagenai.design.core.model.ArtifactItem
import ai.duagenai.design.core.model.ConversationItem
import ai.duagenai.design.nav.DUA_THREAD_TITLE
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import androidx.compose.runtime.compositionLocalOf

/**
 * The official agent's shown name (owner decision 23 Dec 2026; it was "Dua AI", which code comments still say).
 * Copy in UI reads from `strings.xml`.
 */
internal const val DUA_AI_TITLE = "Dua Gen AI"

/**
 * The name a screen shows for a chat. A chat with no name of its own is saved as "Dua" ([DUA_THREAD_TITLE]) and
 * reads [DUA_AI_TITLE] everywhere; the saved title does not change. A group keeps the name it was given.
 */
internal fun shownChatTitle(title: String, isGroup: Boolean = false): String =
    if (!isGroup && title.trim() == DUA_THREAD_TITLE) DUA_AI_TITLE else title

internal fun shownChatTitle(item: ConversationItem): String = shownChatTitle(item.title, item.isGroup)

/** Mirrors `R.string.dua_ai_hero_subtitle`; the UI reads the resource. */
internal const val DUA_AI_HERO_SUBTITLE = "The official agent of Dua"
internal const val DUA_AI_PINNED_SUBTITLE = "I'm Dua Gen AI \u2014 the official agent of Dua"

/**
 * Today shows the time, this year the day, older the date. A value that is not
 * an ISO timestamp is shown as it is.
 */
internal fun formatChatTime(
    raw: String,
    now: Date = Date(),
    zone: TimeZone = TimeZone.getDefault(),
): String {
    // SimpleDateFormat (minSdk 24) cannot read microseconds, so drop the fraction.
    val iso = raw.replace(Regex("\\.\\d+"), "")
    val at = runCatching { SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US).parse(iso) }.getOrNull()
        ?: return raw
    fun format(pattern: String, date: Date) =
        SimpleDateFormat(pattern, Locale.US).apply { timeZone = zone }.format(date)
    val pattern = when {
        format("yyyyMMdd", at) == format("yyyyMMdd", now) -> "h:mm a"
        format("yyyy", at) == format("yyyy", now) -> "d MMM"
        else -> "d MMM yyyy"
    }
    return format(pattern, at)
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
    if (artifact.createdAt.isNotBlank()) formatChatTime(artifact.createdAt, now, zone)
    else artifact.timestamp.takeUnless { it.equals("Just now", ignoreCase = true) }.orEmpty()

/** Ids of chats whose last send failed (see `ChatTranscriptStore.failedChats`). */
internal val LocalFailedChatIds = compositionLocalOf { emptySet<String>() }

/** The server preview is raw markdown; a list row shows it as one plain line. */
internal fun chatPreviewText(raw: String): String {
    val noBlockMarks = raw.lineSequence().joinToString(" ") { it.trim().replace(Regex("^(#{1,6}|>)\\s+"), "") }
    return formatChatMarkdown(noBlockMarks).text.replace("```", "").replace("**", "").trim()
}
