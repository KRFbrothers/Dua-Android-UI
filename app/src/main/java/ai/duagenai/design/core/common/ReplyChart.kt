package ai.duagenai.design.core.common

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs

/** The fence language of a chart in a Dua AI reply (Dua-Backend `replyCharts`). */
internal const val REPLY_CHART_LANGUAGE = "dua-chart"

private const val MIN_CHART_POINTS = 2
private const val MAX_CHART_POINTS = 12
private const val MAX_CHART_TABLE_ROWS = 60
private const val MAX_CHART_TITLE = 80
private const val MAX_CHART_LABEL = 40
private const val MAX_CHART_UNIT = 8
private const val MAX_CHART_VALUE = 1e15

/** Three or more backticks, the language, then everything up to the same marker or the end of the text. */
private val REPLY_CHART_FENCE = Regex("(?s)(`{3,})$REPLY_CHART_LANGUAGE\\b(.*?)(?:\\1|\\z)")

private val REPLY_CHART_TITLE = Regex("\"title\"\\s*:\\s*\"([^\"]+)\"")

internal data class ReplyChartPoint(
    val label: String,
    val value: Double,
)

/** One series of a reply's chart: bars, or a line when [isLine]. */
internal data class ReplyChart(
    val isLine: Boolean,
    val title: String,
    val unit: String,
    val points: List<ReplyChartPoint>,
) {
    /** False for a negative number or too many points: those are shown as a table. */
    val isDrawable: Boolean get() = points.size <= MAX_CHART_POINTS && points.none { it.value < 0 }

    /** `₹1,200`, `5 km` or `40%`. */
    fun format(value: Double): String {
        val number =
            NumberFormat
                .getNumberInstance(Locale.US)
                .apply { maximumFractionDigits = if (abs(value) < 1) 4 else 2 }
                .format(value)
        val first = unit.firstOrNull() ?: return number
        return when {
            first.category == CharCategory.CURRENCY_SYMBOL -> unit + number
            first.isLetter() -> "$number $unit"
            else -> number + unit
        }
    }

    /** The chart as plain lines, for the clipboard and TalkBack. */
    fun asText(): String {
        val rows = points.map { "${it.label}: ${format(it.value)}" }
        return (listOf(title).filter { it.isNotEmpty() } + rows).joinToString("\n")
    }

    fun asMarkdownTable(): String {
        fun cell(text: String) = text.replace("|", "\\|")
        val rows = points.joinToString("\n") { "| ${cell(it.label)} | ${cell(format(it.value))} |" }
        return "| ${cell(title)} | |\n|---|---|\n$rows"
    }
}

/** Reads the JSON of a `dua-chart` fence; null when it is not a chart this app can show. */
internal fun parseReplyChart(body: String): ReplyChart? {
    val json =
        try {
            JSONObject(body)
        } catch (_: JSONException) {
            return null
        }
    val isLine =
        when (json.opt("type")) {
            "bar" -> false
            "line" -> true
            else -> return null
        }
    val rows = json.optJSONArray("points") ?: return null
    if (rows.length() !in MIN_CHART_POINTS..MAX_CHART_TABLE_ROWS) return null
    val points = (0 until rows.length()).map { index -> chartPoint(rows.optJSONArray(index)) ?: return null }
    return ReplyChart(
        isLine = isLine,
        title = json.shortString("title", MAX_CHART_TITLE),
        unit = json.shortString("unit", MAX_CHART_UNIT),
        points = points,
    )
}

private fun chartPoint(row: JSONArray?): ReplyChartPoint? {
    val label = (row?.opt(0) as? String)?.oneLine(MAX_CHART_LABEL).orEmpty()
    val value = (row?.opt(1) as? Number)?.toDouble()
    // NaN fails the comparison too.
    return if (label.isNotEmpty() && value != null && abs(value) <= MAX_CHART_VALUE) {
        ReplyChartPoint(label, value)
    } else {
        null
    }
}

private fun JSONObject.shortString(
    key: String,
    limit: Int,
): String = (opt(key) as? String)?.oneLine(limit).orEmpty()

private fun String.oneLine(limit: Int): String = replace(Regex("\\s+"), " ").trim().take(limit)

/** The reply with every chart written as plain lines; a chart that cannot be read stays as it came. */
internal fun replyChartsAsText(raw: String): String =
    REPLY_CHART_FENCE.replace(raw) { match ->
        parseReplyChart(match.groupValues[2])?.asText() ?: match.value
    }

/** The reply with only the title of every chart, for a one-line preview (which may be cut inside the chart). */
internal fun replyChartsAsTitles(raw: String): String =
    REPLY_CHART_FENCE.replace(raw) {
        REPLY_CHART_TITLE
            .find(it.groupValues[2])
            ?.groupValues
            ?.get(1)
            .orEmpty()
    }
