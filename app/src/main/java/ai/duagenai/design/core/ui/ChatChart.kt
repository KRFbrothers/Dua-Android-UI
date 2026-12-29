package ai.duagenai.design.core.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.common.REPLY_CHART_LANGUAGE
import ai.duagenai.design.core.common.ReplyChart
import ai.duagenai.design.core.common.parseReplyChart
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.teamilyPalette
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp

private val ChartBarShape = RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp)
private val ChartTextMaxWidth = 112.dp
private val ChartLineHeight = 160.dp

/**
 * A fenced block of a reply: Dua AI's `dua-chart` fence as a chart card, any other as a [CodeBlock]. A chart still
 * being written (or cut by Stop) is one quiet line, and one that cannot be read stays visible as code.
 */
@Composable
internal fun ChatFence(
    block: ChatBlock.Code,
    body: TextStyle,
    ink: Color,
) {
    if (block.language != REPLY_CHART_LANGUAGE) {
        CodeBlock(block = block, body = body, ink = ink)
        return
    }
    val chart = remember(block.text) { parseReplyChart(block.text) }
    when {
        chart != null && chart.isDrawable -> {
            ChatChartCard(chart)
        }

        chart != null -> {
            ChatMarkdown(raw = remember(chart) { chart.asMarkdownTable() })
        }

        block.text.trimEnd().endsWith("}") -> {
            CodeBlock(block = block, body = body, ink = ink)
        }

        else -> {
            Text(
                text = stringResource(R.string.chat_chart_incomplete),
                style = MaterialTheme.typography.bodyMedium,
                color = teamilyPalette().textSecondary,
                modifier = Modifier.testTag("chat_chart_incomplete"),
            )
        }
    }
}

/** One series in the accent colour, in a card with a hairline (owner-approved mock-up, 24 Dec 2026). */
@Composable
private fun ChatChartCard(chart: ReplyChart) {
    val spacing = LocalDuaGenAISpacing.current
    val palette = teamilyPalette()
    Surface(
        shape = TeamilyShapes.lg,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(LocalDuaGenAISizes.current.strokeThin, palette.border),
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag("chat_chart"),
    ) {
        Column(
            modifier = Modifier.padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.smd),
        ) {
            if (chart.title.isNotEmpty()) {
                Text(
                    text = chart.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary,
                    modifier = Modifier.semantics { heading() },
                )
            }
            if (chart.isLine) ChartLine(chart) else ChartBars(chart)
        }
    }
}

/** A row per point: its name, a bar from zero, its number. */
@Composable
private fun ChartBars(chart: ReplyChart) {
    val spacing = LocalDuaGenAISpacing.current
    val palette = teamilyPalette()
    val labelStyle = MaterialTheme.typography.bodyMedium
    val valueStyle = labelStyle.copy(fontWeight = FontWeight.SemiBold)
    val measurer = rememberTextMeasurer(cacheSize = 32)
    val density = LocalDensity.current
    val max = chart.points.maxOf { it.value }

    // One width for every row, so the bars start and end on the same lines.
    fun columnWidth(
        texts: List<String>,
        style: TextStyle,
    ) = with(density) {
        (texts.maxOf { measurer.measure(it, style, maxLines = 1).size.width } + 1).toDp()
    }.coerceAtMost(ChartTextMaxWidth)

    val labelWidth = columnWidth(chart.points.map { it.label }, labelStyle)
    val valueWidth = columnWidth(chart.points.map { chart.format(it.value) }, valueStyle)
    chart.points.forEach { point ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.s12),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {},
        ) {
            Text(
                text = point.label,
                style = labelStyle,
                color = palette.textSecondary,
                modifier = Modifier.width(labelWidth),
            )
            Box(Modifier.weight(1f)) {
                if (point.value > 0) {
                    Box(
                        Modifier
                            .fillMaxWidth((point.value / max).toFloat().coerceAtLeast(0.01f))
                            .height(14.dp)
                            .background(palette.accent, ChartBarShape),
                    )
                }
            }
            Text(
                text = chart.format(point.value),
                style = valueStyle,
                color = palette.textPrimary,
                textAlign = TextAlign.End,
                modifier = Modifier.width(valueWidth),
            )
        }
    }
}

/**
 * The points as a line from zero. Only the highest, the last and the lowest number are written, and a text that
 * would run into another is left out; TalkBack and Copy give every number.
 */
@Composable
private fun ChartLine(chart: ReplyChart) {
    val palette = teamilyPalette()
    val measurer = rememberTextMeasurer(cacheSize = 32)
    val axisStyle = MaterialTheme.typography.labelMedium.copy(color = palette.textSecondary)
    val valueStyle =
        MaterialTheme.typography.labelMedium.copy(
            color = palette.textPrimary,
            fontWeight = FontWeight.SemiBold,
        )
    val surface = MaterialTheme.colorScheme.surface
    val description = remember(chart) { chart.asText() }
    Canvas(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(ChartLineHeight)
                .testTag("chat_chart_line")
                .semantics { contentDescription = description },
    ) {
        val textLimit = Constraints(maxWidth = (size.width / 3).toInt().coerceAtLeast(1))

        fun measure(
            text: String,
            style: TextStyle,
        ) = measurer.measure(
            text = text,
            style = style,
            overflow = TextOverflow.Ellipsis,
            maxLines = 1,
            constraints = textLimit,
        )

        val gap = 6.dp.toPx()
        val inset = 14.dp.toPx()
        val values = chart.points.map { it.value }
        val names = chart.points.map { measure(it.label, axisStyle) }
        val top = measure(chart.format(values.max()), valueStyle).size.height + gap * 2
        val floor = size.height - names.maxOf { it.size.height } - gap
        val max = values.max().takeIf { it > 0 } ?: 1.0
        val dots =
            values.mapIndexed { index, value ->
                Offset(
                    x = inset + index * (size.width - inset * 2) / values.lastIndex,
                    y = floor - (value / max).toFloat() * (floor - top),
                )
            }

        drawLine(palette.border, Offset(0f, floor), Offset(size.width, floor), strokeWidth = 1.dp.toPx())
        val line =
            Path().apply {
                moveTo(dots.first().x, dots.first().y)
                dots.drop(1).forEach { lineTo(it.x, it.y) }
            }
        drawPath(line, palette.accent, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))

        val taken = mutableListOf<Rect>()

        fun textBox(
            width: Int,
            height: Int,
            centerX: Float,
            y: Float,
        ): Rect? {
            val left = (centerX - width / 2f).coerceIn(0f, (size.width - width).coerceAtLeast(0f))
            val box = Rect(Offset(left, y), Size(width.toFloat(), height.toFloat()))
            return box.takeIf { taken.none(box.inflate(gap / 2)::overlaps) }?.also { taken += it }
        }
        // The first and last names matter most, the others fill in where there is room.
        (listOf(names.lastIndex, 0) + (1 until names.lastIndex)).forEach { index ->
            val name = names[index]
            textBox(name.size.width, name.size.height, dots[index].x, floor + gap)
                ?.let { drawText(name, topLeft = it.topLeft) }
        }
        val marked = listOf(values.indexOf(values.max()), values.lastIndex, values.indexOf(values.min())).distinct()
        marked.forEach { index ->
            val dot = dots[index]
            drawCircle(surface, radius = 6.dp.toPx(), center = dot)
            drawCircle(palette.accent, radius = 4.dp.toPx(), center = dot)
            val number = measure(chart.format(values[index]), valueStyle)
            textBox(number.size.width, number.size.height, dot.x, dot.y - number.size.height - gap * 1.5f)
                ?.let { drawText(number, topLeft = it.topLeft) }
        }
    }
}
