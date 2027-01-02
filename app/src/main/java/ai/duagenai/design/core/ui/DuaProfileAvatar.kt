package ai.duagenai.design.core.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.TeamilyLightPalette
import ai.duagenai.design.core.designsystem.TeamilyMarks
import ai.duagenai.design.core.designsystem.TeamilyMotion
import ai.duagenai.design.core.designsystem.TeamilyPalette
import ai.duagenai.design.core.designsystem.rememberReduceMotion
import ai.duagenai.design.core.designsystem.teamilyPalette
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.Cubic
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.circle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** The eye ink for the profile silhouette on a light body. */
private val AvatarInk = TeamilyLightPalette.tileInk

/** Luminance cutoff above which [SilhouetteAvatar] draws dark eyes instead of white. */
private const val AVATAR_EYE_LUMINANCE_CUTOFF = 0.30f

/** Picks dark or white eyes for a silhouette filled with [fill] to preserve >= 3:1 contrast. */
internal fun silhouetteEyeColor(fill: Color): Color =
    if (fill.luminance() > AVATAR_EYE_LUMINANCE_CUTOFF) AvatarInk else TeamilyMarks.paper

/** A padded [DuaCard] section container. */
@Composable
fun DuaProfileCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    DuaCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
            content = content,
        )
    }
}

/* ============================================================================
 *  Profile silhouettes
 *
 *  Fifteen rounded shapes, built once with graphics-shapes so any two can be
 *  morphed into each other. Every shape is laid out on a unit radius around
 *  (0, 0); drawing re-centres it from its bounds, so a wide pill and a round
 *  circle both sit in the middle of the avatar.
 * ==========================================================================*/

/** The saved shape and colour avatar (`Silhouette.Swatch`), or null for none. */
val LocalProfileLook = compositionLocalOf<String?> { null }

/** Prefix of a shape and colour avatar on an agent (`shape:Pebble.Mint`); the backend stores it as is. */
const val AGENT_SHAPE_PREFIX = "shape:"

/** The shape and colour key inside a stored agent avatar, or null when it is not a shape avatar. */
fun agentShapeKey(avatar: String?): String? =
    avatar?.takeIf { it.startsWith(AGENT_SHAPE_PREFIX) }?.removePrefix(AGENT_SHAPE_PREFIX)

/** Splits a stored avatar back into its shape and colour. */
fun parseProfileLook(look: String?): Pair<AgentSilhouette, AgentSwatch> {
    val parts = look.orEmpty().split('.')
    return AgentSilhouette.fromKey(parts.getOrNull(0)) to AgentSwatch.fromKey(parts.getOrNull(1))
}

/** The user's own avatar for [look]: the chosen shape filled with the chosen colour. */
@Composable
fun DuaProfileAvatar(
    look: String,
    size: Dp,
    contentDescription: String?,
    modifier: Modifier = Modifier,
) {
    val (silhouette, swatch) = parseProfileLook(look)
    SilhouetteAvatar(
        silhouette = silhouette,
        fill = swatch.color(teamilyPalette()),
        size = size,
        shape = RectangleShape,
        contentDescription = contentDescription,
        showEyes = true,
        animateMorph = false,
        modifier = modifier,
    )
}

/**
 * The official Dua Warm 5 header brand mark (`ic_dua_header_mark`, Light `#182B23` /
 * Warm Dark `#F7F9F7`). Decorative unless [contentDescription] is set.
 */
@Composable
fun DuaMark(
    size: Dp,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    tint: Color = teamilyPalette().textPrimary,
) {
    Icon(
        painter = painterResource(DuaIcons.headerMark),
        contentDescription = contentDescription,
        tint = tint,
        modifier = modifier.size(size),
    )
}

/** The 15 shapes the profile picker offers, in grid order. */
enum class AgentSilhouette(
    val label: String,
) {
    Circle("Circle"),
    Teardrop("Teardrop"),
    Tile("Tile"),
    Starburst("Starburst"),
    Cloud("Cloud"),
    Pebble("Pebble"),
    Badge("Badge"),
    Clover("Clover"),
    Pill("Pill"),
    Triangle("Triangle"),
    Hexagon("Hexagon"),
    Star("Star"),
    Flower("Flower"),
    Diamond("Diamond"),
    Sunburst("Sunburst"),
    ;

    /** The graphics-shapes polygon. Built lazily, once per process. */
    internal val polygon: RoundedPolygon by lazy { buildSilhouette(this) }

    companion object {
        /** The default shape preselected by the profile picker. */
        val DEFAULT: AgentSilhouette = Circle

        /**
         * Names stored before Teardrop, Starburst, Badge and Pill were renamed.
         * The key is the enum name (`Drop.Mint`), and each of these still draws
         * the polygon the user picked.
         */
        private val LEGACY_KEYS: Map<String, AgentSilhouette> =
            mapOf(
                "Drop" to Teardrop,
                "Sparkle" to Starburst,
                "Scallop" to Badge,
                "Bean" to Pill,
            )

        /** Parses a stored key, including a pre-rename one, falling back to [DEFAULT]. */
        fun fromKey(key: String?): AgentSilhouette =
            entries.firstOrNull { it.name == key } ?: LEGACY_KEYS[key] ?: DEFAULT
    }
}

/**
 * The profile colour swatches: the five frozen tile tokens plus the four
 * named avatar tokens. Colours are resolved from [TeamilyPalette], so no
 * screen ever holds a raw hex.
 */
enum class AgentSwatch(
    val label: String,
) {
    Mono("Mono"),
    Mint("Mint"),
    Cyan("Cyan"),
    Yellow("Yellow"),
    Violet("Violet"),
    Ink("Ink"),
    Brown("Brown"),
    Red("Red"),
    Blue("Blue"),
    Pink("Pink"),
    ;

    /** This swatch's colour in [palette]. */
    fun color(palette: TeamilyPalette): Color =
        when (this) {
            Mono -> palette.actionBlack
            Mint -> palette.tileMint
            Cyan -> palette.tileCyan
            Yellow -> palette.tileYellow
            Violet -> palette.tileViolet
            Ink -> palette.tileInk
            Brown -> palette.tileBrown
            Red -> palette.tileRed
            Blue -> palette.tileBlue
            Pink -> palette.tilePink
        }

    companion object {
        /** The default colour preselected by the profile picker. */
        val DEFAULT: AgentSwatch = Mono

        /** Parses a stored key, falling back to [DEFAULT]. */
        fun fromKey(key: String?): AgentSwatch = entries.firstOrNull { it.name == key } ?: DEFAULT
    }
}

/** Vertices on a unit circle, starting at [startDeg], radius per vertex. */
private fun ring(
    count: Int,
    startDeg: Float,
    radius: (Int) -> Float,
): FloatArray {
    val out = FloatArray(count * 2)
    for (i in 0 until count) {
        val a = (startDeg + 360f * i / count) * (PI / 180.0)
        out[i * 2] = (radius(i) * cos(a)).toFloat()
        out[i * 2 + 1] = (radius(i) * sin(a)).toFloat()
    }
    return out
}

/** A regular polygon with soft corners, the first vertex at [startDeg]. */
private fun softPolygon(
    sides: Int,
    rounding: Float,
    startDeg: Float = -90f,
): RoundedPolygon =
    RoundedPolygon(
        vertices = ring(sides, startDeg) { 1f },
        rounding = CornerRounding(rounding, 0.6f),
    )

/** A star: [points] outer tips alternating with inner valleys at [inner]. */
private fun softStar(
    points: Int,
    inner: Float,
    tipRounding: Float,
    valleyRounding: Float,
    startDeg: Float = -90f,
): RoundedPolygon {
    val tip = CornerRounding(tipRounding, 0.6f)
    val valley = CornerRounding(valleyRounding, 0.6f)
    return RoundedPolygon(
        vertices = ring(points * 2, startDeg) { if (it % 2 == 0) 1f else inner },
        perVertexRounding = List(points * 2) { if (it % 2 == 0) tip else valley },
    )
}

private fun buildSilhouette(s: AgentSilhouette): RoundedPolygon =
    when (s) {
        AgentSilhouette.Circle -> {
            RoundedPolygon.circle(numVertices = 8)
        }

        AgentSilhouette.Teardrop -> {
            RoundedPolygon(
                vertices = ring(3, -90f) { 1f },
                perVertexRounding =
                    listOf(
                        CornerRounding(0.2f, 0.6f),
                        CornerRounding(0.85f, 0.6f),
                        CornerRounding(0.85f, 0.6f),
                    ),
            )
        }

        AgentSilhouette.Tile -> {
            softPolygon(sides = 4, rounding = 0.3f, startDeg = -35f)
        }

        AgentSilhouette.Starburst -> {
            softStar(points = 4, inner = 0.5f, tipRounding = 0.25f, valleyRounding = 0.2f)
        }

        AgentSilhouette.Cloud -> {
            softStar(points = 3, inner = 0.68f, tipRounding = 0.6f, valleyRounding = 0.15f)
        }

        AgentSilhouette.Pebble -> {
            softPolygon(sides = 5, rounding = 0.5f)
        }

        AgentSilhouette.Badge -> {
            softStar(points = 10, inner = 0.84f, tipRounding = 0.16f, valleyRounding = 0.06f)
        }

        AgentSilhouette.Clover -> {
            softStar(points = 4, inner = 0.52f, tipRounding = 0.5f, valleyRounding = 0.12f, startDeg = -45f)
        }

        AgentSilhouette.Pill -> {
            RoundedPolygon(
                vertices = floatArrayOf(1f, -0.7f, 1f, 0.7f, -1f, 0.7f, -1f, -0.7f),
                rounding = CornerRounding(0.65f, 0.6f),
            )
        }

        AgentSilhouette.Triangle -> {
            softPolygon(sides = 3, rounding = 0.3f, startDeg = 0f)
        }

        AgentSilhouette.Hexagon -> {
            softPolygon(sides = 6, rounding = 0.25f)
        }

        AgentSilhouette.Star -> {
            softStar(points = 5, inner = 0.55f, tipRounding = 0.15f, valleyRounding = 0.08f)
        }

        AgentSilhouette.Flower -> {
            softStar(points = 6, inner = 0.72f, tipRounding = 0.35f, valleyRounding = 0.1f)
        }

        AgentSilhouette.Diamond -> {
            softPolygon(sides = 4, rounding = 0.2f)
        }

        AgentSilhouette.Sunburst -> {
            softStar(points = 12, inner = 0.8f, tipRounding = 0.08f, valleyRounding = 0.04f)
        }
    }

/** Populates [out] with graphics-shapes cubics, scaled and offset. */
private fun List<Cubic>.writeToPath(
    out: Path,
    scale: Float,
    dx: Float,
    dy: Float,
): Path {
    out.rewind()
    if (isEmpty()) return out
    val first = first()
    out.moveTo(first.anchor0X * scale + dx, first.anchor0Y * scale + dy)
    for (c in this) {
        out.cubicTo(
            c.control0X * scale + dx,
            c.control0Y * scale + dy,
            c.control1X * scale + dx,
            c.control1Y * scale + dy,
            c.anchor1X * scale + dx,
            c.anchor1Y * scale + dy,
        )
    }
    out.close()
    return out
}

/** Blink: eyes open most of the cycle, closed for a brief beat. */
private const val BLINK_CYCLE_MS = 3600

/**
 * The profile avatar: a silhouette in [fill], optionally with blinking eyes,
 * morphing between shapes when [animateMorph] is on.
 */
@Composable
internal fun SilhouetteAvatar(
    silhouette: AgentSilhouette,
    fill: Color,
    size: Dp,
    shape: Shape,
    contentDescription: String?,
    showEyes: Boolean,
    animateMorph: Boolean,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = rememberReduceMotion()
    val shouldAnimateMorph = animateMorph && !reduceMotion
    var from by remember { mutableStateOf(silhouette) }
    var to by remember { mutableStateOf(silhouette) }
    val progress = remember { Animatable(1f) }
    LaunchedEffect(silhouette, shouldAnimateMorph) {
        if (!shouldAnimateMorph) {
            from = silhouette
            to = silhouette
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        if (silhouette == to) return@LaunchedEffect
        from = to
        to = silhouette
        progress.snapTo(0f)
        progress.animateTo(
            1f,
            tween(TeamilyMotion.DURATION_LARGE, easing = TeamilyMotion.easeChange),
        )
    }
    val drawnFrom = if (shouldAnimateMorph) from else silhouette
    val drawnTo = if (shouldAnimateMorph) to else silhouette
    val isStatic = drawnFrom == drawnTo
    val morph =
        remember(drawnFrom, drawnTo) {
            if (isStatic) null else Morph(drawnFrom.polygon, drawnTo.polygon)
        }
    val bounds =
        remember(drawnFrom, drawnTo, morph) {
            morph?.calculateBounds() ?: drawnTo.polygon.calculateBounds()
        }
    val cachedPath = remember { Path() }

    val color =
        if (shouldAnimateMorph) {
            animateColorAsState(
                fill,
                tween(TeamilyMotion.DURATION_LARGE, easing = TeamilyMotion.easeChange),
                label = "agentFill",
            ).value
        } else {
            fill
        }

    val semanticsMod =
        if (contentDescription != null) {
            Modifier.semantics { this.contentDescription = contentDescription }
        } else {
            Modifier.clearAndSetSemantics { }
        }

    Box(
        modifier =
            modifier
                .size(size)
                .clip(shape)
                .then(semanticsMod),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cubics = morph?.asCubics(progress.value) ?: drawnTo.polygon.cubics
            val w = bounds[2] - bounds[0]
            val h = bounds[3] - bounds[1]
            if (w <= 0f || h <= 0f) return@Canvas
            val box = this.size.minDimension * 0.84f
            val scale = box / maxOf(w, h)
            val dx = this.size.width / 2f - (bounds[0] + w / 2f) * scale
            val dy = this.size.height / 2f - (bounds[1] + h / 2f) * scale
            drawPath(cubics.writeToPath(cachedPath, scale, dx, dy), color = color)
        }

        if (showEyes) {
            val blinkState: State<Float> =
                if (!reduceMotion) {
                    rememberInfiniteTransition(label = "agentBlink").animateFloat(
                        initialValue = 1f,
                        targetValue = 1f,
                        animationSpec =
                            infiniteRepeatable(
                                keyframes {
                                    durationMillis = BLINK_CYCLE_MS
                                    1f at BLINK_CYCLE_MS - 300
                                    0.1f at BLINK_CYCLE_MS - 180
                                    1f at BLINK_CYCLE_MS - 60
                                },
                            ),
                        label = "agentBlinkScale",
                    )
                } else {
                    remember { mutableFloatStateOf(1f) }
                }
            val eyeColor = silhouetteEyeColor(color)
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawEyes(eyeColor, blinkState.value)
            }
        }
    }
}

/**
 * Two capsule eyes, tilted and looking up and to the right, squashed by
 * [blink]. The pair leans 20 degrees and sits a little above and right of
 * the centre so the silhouette seems to glance away.
 */
private fun DrawScope.drawEyes(
    color: Color,
    blink: Float,
) {
    val d = this.size.minDimension
    val eyeW = d * 0.09f
    val eyeH = d * 0.21f * blink
    val gap = d * 0.1f
    val cx = this.size.width / 2f + d * 0.07f
    val cy = this.size.height / 2f - d * 0.07f
    val eyeSize = Size(eyeW, eyeH)
    val radius = CornerRadius(eyeW / 2f)
    rotate(degrees = -20f, pivot = Offset(cx, cy)) {
        drawRoundRect(
            color = color,
            topLeft = Offset(cx - gap - eyeW / 2f, cy - eyeH / 2f),
            size = eyeSize,
            cornerRadius = radius,
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(cx + gap - eyeW / 2f, cy - eyeH / 2f),
            size = eyeSize,
            cornerRadius = radius,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun SilhouetteAvatarPreview() =
    DuaGenAITheme {
        SilhouetteAvatar(
            silhouette = AgentSilhouette.DEFAULT,
            fill = AgentSwatch.DEFAULT.color(teamilyPalette()),
            size = 132.dp,
            shape = RectangleShape,
            contentDescription =
                stringResource(
                    R.string.create_agent_preview_cd,
                    AgentSilhouette.DEFAULT.label,
                    AgentSwatch.DEFAULT.label,
                ),
            showEyes = true,
            animateMorph = false,
        )
    }
