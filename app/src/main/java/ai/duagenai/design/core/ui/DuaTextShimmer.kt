package ai.duagenai.design.core.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.rememberReduceMotion
import ai.duagenai.design.core.designsystem.teamilyPalette
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Text shimmer for AI status labels, ported from Dua-Duet
 * `ui/components/DuaTextShimmer.kt`. It uses this app's
 * [rememberReduceMotion] and theme tokens instead of Dua-Duet's copies.
 */
enum class DuaShimmerStyle {
    /** Muted base ink with a narrow accent sweep from the active Dua Warm 5 palette. */
    WarmAccentSweep,

    /** Muted base ink with a crisp high-contrast ink sweep. */
    EditorialGhost,

    /** No travelling gradient: phrases cross-fade in place. */
    CrossFadeWhisper,
}

enum class DuaShimmerPace(
    val durationMillis: Int,
) {
    BALANCED(2000),
}

/** The sweep band is at least this wide, so short labels still show it. */
private val MIN_BAND_WIDTH = 48.dp

/** Minimum opacity preserved under reduced motion so secondary text stays above WCAG AA contrast. */
internal const val SHIMMER_REDUCE_MOTION_MIN_ALPHA = 1.0f

/**
 * Draw-phase shimmer. [progress] is read only while drawing, so streaming text
 * never recomposes per frame. Under reduced motion the sweep is dropped and the
 * text stays at full opacity ([SHIMMER_REDUCE_MOTION_MIN_ALPHA]) to preserve contrast.
 */
fun Modifier.duaTextShimmer(
    progress: State<Float>,
    highlightColor: Color,
    highlightAlpha: Float,
    reduceMotion: Boolean,
    enabled: Boolean = true,
): Modifier {
    if (!enabled || reduceMotion) return this

    return this
        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithCache {
            val bandWidth = maxOf(size.width * 0.55f, MIN_BAND_WIDTH.toPx())
            val peakColor = highlightColor.copy(alpha = highlightAlpha)
            val edgeColor = highlightColor.copy(alpha = 0f)
            val brush =
                Brush.linearGradient(
                    colorStops = arrayOf(0.0f to edgeColor, 0.5f to peakColor, 1.0f to edgeColor),
                    start = Offset(0f, 0f),
                    end = Offset(bandWidth, size.height * 0.35f),
                    tileMode = TileMode.Clamp,
                )

            onDrawWithContent {
                drawContent()
                if (size.width <= 0f || size.height <= 0f) return@onDrawWithContent
                val p = if (layoutDirection == LayoutDirection.Rtl) 1f - progress.value else progress.value
                val tx = -bandWidth + (size.width + bandWidth) * p
                translate(left = tx) {
                    drawRect(
                        brush = brush,
                        topLeft = Offset(-tx, 0f),
                        size = size,
                        blendMode = BlendMode.SrcAtop,
                    )
                }
            }
        }
}

/**
 * A status label with a [DuaShimmerStyle] effect. Base ink defaults to
 * `onSurfaceVariant`; the accent sweep defaults to `teamilyPalette().accentText`
 * to keep AA legibility in both light and dark modes. The label is a polite live region.
 */
@Composable
fun DuaTextShimmer(
    text: String,
    modifier: Modifier = Modifier,
    style: DuaShimmerStyle = DuaShimmerStyle.WarmAccentSweep,
    pace: DuaShimmerPace = DuaShimmerPace.BALANCED,
    textStyle: TextStyle = MaterialTheme.typography.bodySmall,
    baseColor: Color? = null,
    highlightColor: Color? = null,
    active: Boolean = true,
    maxLines: Int = 1,
    whisperPhrases: List<String> = emptyList(),
    whisperIntervalMillis: Long = 2500L,
) {
    val reduceMotion = rememberReduceMotion()
    val colorScheme = MaterialTheme.colorScheme
    val isDark = DuaGenAITheme.isDark

    val resolvedBaseColor = baseColor ?: colorScheme.onSurfaceVariant
    val resolvedHighlightColor =
        highlightColor ?: when (style) {
            DuaShimmerStyle.WarmAccentSweep -> teamilyPalette().accentText
            DuaShimmerStyle.EditorialGhost -> colorScheme.onBackground
            DuaShimmerStyle.CrossFadeWhisper -> resolvedBaseColor
        }
    val highlightAlpha = if (isDark) 0.95f else 0.85f

    val runSweep = active && !reduceMotion && style != DuaShimmerStyle.CrossFadeWhisper
    val progressState: State<Float> =
        if (runSweep) {
            val infiniteTransition = rememberInfiniteTransition(label = "dua_text_shimmer")
            infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec =
                    infiniteRepeatable(
                        animation = tween(durationMillis = pace.durationMillis, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Restart,
                    ),
                label = "dua_shimmer_progress",
            )
        } else {
            remember { mutableFloatStateOf(0f) }
        }

    val displayPhrases =
        remember(text, whisperPhrases) {
            if (whisperPhrases.isNotEmpty()) whisperPhrases else listOf(text)
        }

    if (style == DuaShimmerStyle.CrossFadeWhisper && active && displayPhrases.size > 1 && !reduceMotion) {
        var currentIndex by remember(displayPhrases) { mutableIntStateOf(0) }
        LaunchedEffect(displayPhrases, whisperIntervalMillis) {
            while (true) {
                delay(whisperIntervalMillis)
                currentIndex = (currentIndex + 1) % displayPhrases.size
            }
        }
        AnimatedContent(
            targetState = displayPhrases[currentIndex],
            modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
            transitionSpec = {
                (fadeIn(tween(180)) + slideInVertically(tween(180)) { it / 4 }) togetherWith
                    (fadeOut(tween(150)) + slideOutVertically(tween(150)) { -it / 4 })
            },
            label = "dua_whisper_crossfade",
        ) { phrase ->
            Text(
                text = phrase,
                style = textStyle,
                color = resolvedBaseColor,
                maxLines = maxLines,
                overflow = TextOverflow.Ellipsis,
            )
        }
        return
    }

    val staticText = if (style == DuaShimmerStyle.CrossFadeWhisper) displayPhrases.first() else text
    Text(
        text = staticText,
        style = textStyle,
        color = resolvedBaseColor,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier =
            modifier
                .semantics { liveRegion = LiveRegionMode.Polite }
                .duaTextShimmer(
                    progress = progressState,
                    highlightColor = resolvedHighlightColor,
                    highlightAlpha = highlightAlpha,
                    reduceMotion = reduceMotion,
                    enabled = runSweep,
                ),
    )
}
