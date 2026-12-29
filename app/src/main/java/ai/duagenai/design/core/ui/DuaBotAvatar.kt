package ai.duagenai.design.core.ui

import ai.duagenai.design.core.designsystem.DuaBotArt
import ai.duagenai.design.core.model.AgentLook
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp

/**
 * The Dua Bot agent character for one [AgentLook], drawn on a 200 by 200 grid scaled to [size]. The tile
 * behind it is the look's background, so a circle clip (as in `DuaAvatar`) or a rounded square both work.
 */
@Composable
fun DuaBotAvatar(
    look: AgentLook,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(size)) { drawBot(look) }
}

private fun DrawScope.drawBot(look: AgentLook) {
    val u = size.minDimension / 200f

    fun o(
        x: Float,
        y: Float,
    ) = Offset(x * u, y * u)

    fun sz(
        w: Float,
        h: Float,
    ) = Size(w * u, h * u)

    fun stroke(w: Float) = Stroke(width = w * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val ink = DuaBotArt.ink

    fun roundRect(
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        r: Float,
        fill: Color,
        line: Float = 0f,
    ) {
        drawRoundRect(fill, o(x, y), sz(w, h), CornerRadius(r * u))
        if (line > 0f) drawRoundRect(ink, o(x, y), sz(w, h), CornerRadius(r * u), style = stroke(line))
    }

    fun curve(
        x0: Float,
        y0: Float,
        cx: Float,
        cy: Float,
        x1: Float,
        y1: Float,
        width: Float,
    ) {
        val p =
            Path().apply {
                moveTo(x0 * u, y0 * u)
                quadraticTo(cx * u, cy * u, x1 * u, y1 * u)
            }
        drawPath(p, ink, style = stroke(width))
    }

    fun disc(
        cx: Float,
        cy: Float,
        r: Float,
        fill: Color,
    ) = drawCircle(fill, r * u, o(cx, cy))

    drawRect(DuaBotArt.background(look.background))

    // Antenna, ears, head.
    drawLine(ink, o(100f, 34f), o(100f, 50f), strokeWidth = 5f * u, cap = StrokeCap.Round)
    disc(100f, 30f, 7f, DuaBotArt.antenna)
    drawCircle(ink, 7f * u, o(100f, 30f), style = stroke(3.5f))
    roundRect(34f, 82f, 12f, 30f, 6f, ink)
    roundRect(154f, 82f, 12f, 30f, 6f, ink)
    roundRect(46f, 50f, 108f, 94f, 26f, DuaBotArt.head, line = 6f)

    // Eyes and mouth by mood.
    when (look.mood) {
        "wow" -> {
            for (cx in floatArrayOf(78f, 122f)) {
                disc(cx, 92f, 7f, ink)
                disc(cx + 2f, 90f, 2f, DuaBotArt.head)
            }
            drawOval(ink, o(94f, 110f), sz(12f, 16f))
        }

        "calm" -> {
            disc(78f, 92f, 5f, ink)
            disc(122f, 92f, 5f, ink)
            drawLine(ink, o(91f, 118f), o(109f, 118f), strokeWidth = 4f * u, cap = StrokeCap.Round)
        }

        else -> {
            for (cx in floatArrayOf(78f, 122f)) curve(cx - 7f, 92f, cx, 84f, cx + 7f, 92f, 4f)
            curve(88f, 114f, 100f, 130f, 112f, 114f, 4f)
        }
    }

    // Headwear.
    when (look.headwear) {
        "beret" -> {
            val p =
                Path().apply {
                    moveTo(66f * u, 58f * u)
                    quadraticTo(100f * u, 24f * u, 134f * u, 58f * u)
                    close()
                }
            drawPath(p, DuaBotArt.beret)
            drawPath(p, ink, style = stroke(4f))
            disc(100f, 34f, 3.5f, ink)
        }

        "headset" -> {
            drawArc(ink, 180f, 180f, false, o(44f, 40f), sz(112f, 112f), style = stroke(5f))
            roundRect(38f, 94f, 12f, 24f, 6f, DuaBotArt.headset, line = 3.5f)
            roundRect(150f, 94f, 12f, 24f, 6f, DuaBotArt.headset, line = 3.5f)
        }

        "crown" -> {
            val p =
                Path().apply {
                    moveTo(74f * u, 58f * u)
                    lineTo(70f * u, 32f * u)
                    lineTo(86f * u, 46f * u)
                    lineTo(100f * u, 24f * u)
                    lineTo(114f * u, 46f * u)
                    lineTo(130f * u, 32f * u)
                    lineTo(126f * u, 58f * u)
                    close()
                }
            drawPath(p, DuaBotArt.crown)
            drawPath(p, ink, style = stroke(4f))
        }
    }

    // Eyewear.
    when (look.eyewear) {
        "round" -> {
            drawCircle(ink, 13f * u, o(78f, 92f), style = stroke(3.5f))
            drawCircle(ink, 13f * u, o(122f, 92f), style = stroke(3.5f))
            drawLine(ink, o(91f, 92f), o(109f, 92f), strokeWidth = 3.5f * u)
        }

        "shades" -> {
            roundRect(62f, 80f, 32f, 22f, 8f, DuaBotArt.shades)
            roundRect(106f, 80f, 32f, 22f, 8f, DuaBotArt.shades)
            drawLine(ink, o(94f, 88f), o(106f, 88f), strokeWidth = 3.5f * u)
        }
    }

    // Neck.
    roundRect(76f, 144f, 48f, 26f, 8f, ink)

    // Handheld item.
    when (look.item) {
        "coffee" -> {
            roundRect(140f, 128f, 28f, 26f, 5f, DuaBotArt.cup, line = 4f)
            val handle =
                Path().apply {
                    moveTo(168f * u, 134f * u)
                    quadraticTo(180f * u, 134f * u, 180f * u, 143f * u)
                    quadraticTo(180f * u, 152f * u, 168f * u, 152f * u)
                }
            drawPath(handle, ink, style = stroke(4f))
            curve(148f, 122f, 145f, 116f, 148f, 112f, 3f)
            curve(158f, 122f, 155f, 116f, 158f, 112f, 3f)
        }

        "chart" -> {
            roundRect(138f, 126f, 34f, 30f, 5f, DuaBotArt.head, line = 4f)
            drawRect(DuaBotArt.chartBar, o(145f, 140f), sz(5f, 10f))
            drawRect(DuaBotArt.chartBar, o(153f, 134f), sz(5f, 16f))
            drawRect(DuaBotArt.chartBar, o(161f, 137f), sz(5f, 13f))
        }

        "laptop" -> {
            roundRect(132f, 132f, 44f, 28f, 4f, DuaBotArt.head, line = 4f)
            drawLine(DuaBotArt.antenna, o(140f, 142f), o(156f, 142f), strokeWidth = 4f * u, cap = StrokeCap.Round)
            drawLine(DuaBotArt.antenna, o(140f, 150f), o(150f, 150f), strokeWidth = 4f * u, cap = StrokeCap.Round)
        }
    }
}
