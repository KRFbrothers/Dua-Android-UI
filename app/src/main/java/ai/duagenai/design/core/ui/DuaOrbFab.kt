package ai.duagenai.design.core.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.DuagenAIGreen
import ai.duagenai.design.core.designsystem.DuagenAIGreenInk
import ai.duagenai.design.core.designsystem.DuagenAIInk
import ai.duagenai.design.core.designsystem.DuagenAIMint
import ai.duagenai.design.core.designsystem.DuagenAITeal
import ai.duagenai.design.core.designsystem.DuagenAIWarning
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.rememberReduceMotion
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/* ============================================================================
 *  Dua AI orb FAB
 *
 *  A small "living" entry point to Dua AI: a 3D particle sphere drawn with
 *  Canvas only (no image, no shader, no library). Tap opens Dua AI, a long
 *  press opens Voice Live.
 *
 *  Every colour comes from the design tokens in core/designsystem or from
 *  MaterialTheme.colorScheme (AGENTS.md 6.12): no hex literal and no fixed
 *  white or black in this file. Every string comes
 *  from strings.xml (6.14). Every clickable keeps a 48dp target (6.13).
 * ==========================================================================*/

/** What the orb is telling the user right now. */
enum class DuaOrbState { Idle, Thinking, Approval, Voice }

/** The orb's resolved colours. Build one with [DuaOrbDefaults.colors]. */
@Immutable
data class DuaOrbColors(
    /** Lit side of the glass body (DuagenAIGreen into DuagenAIMint). */
    val emerald: Color,
    /** Shaded side of the glass body, the contact shadow and the ambient occlusion. */
    val deep: Color,
    /** Particles, rim, halo and Voice rings. */
    val mint: Color,
    /** Slow nebula drifting behind the particles. */
    val teal: Color,
    /** Approval tint: halo, big particles and nebula lean towards it. */
    val amber: Color,
    /** Near particles and the glossy highlight. */
    val light: Color,
    /** Approval badge dot and its border. */
    val badge: Color,
    val badgeBorder: Color,
    /** Expanded pill: gradient start / end, the Approval pair, and the label. */
    val pillStart: Color,
    val pillEnd: Color,
    val pillApprovalStart: Color,
    val pillApprovalEnd: Color,
    val pillContent: Color,
    val pillApprovalContent: Color,
)

object DuaOrbDefaults {
    /** Standalone orb. */
    val Size: Dp = 64.dp

    /** [DuaSmartPillFab] when collapsed. */
    val FabSize: Dp = 60.dp

    /** The orb inside the expanded pill. The pill row itself keeps 48dp. */
    val MiniSize: Dp = 32.dp

    /** Approval badge dot. */
    val BadgeSize: Dp = 14.dp

    /** Dots on the Fibonacci sphere. */
    const val ParticleCount: Int = 140

    /**
     * Colours from the design tokens, as approved in the design canvas
     * (7 Dec 2026): a DuagenAIGreen glass sphere, DuagenAIMint particles and
     * rim, a DuagenAITeal nebula and the DuagenAIWarning approval tint. The
     * orb looks the same in light and dark, so nothing here depends on the
     * theme except the badge border, which follows the surface.
     */
    @Composable
    fun colors(): DuaOrbColors {
        val scheme = MaterialTheme.colorScheme
        val white = scheme.onPrimary
        return DuaOrbColors(
            emerald = DuagenAIGreen,
            deep = lerp(DuagenAIGreenInk, DuagenAIInk, 0.75f),
            mint = DuagenAIMint,
            teal = DuagenAITeal,
            amber = DuagenAIWarning,
            light = white,
            badge = DuagenAIWarning,
            badgeBorder = scheme.surface,
            // Dua Warm "Ask Dua" pill: flat accent-brand fill, white label.
            pillStart = DuagenAIGreen,
            pillEnd = DuagenAIGreen,
            pillApprovalStart = lerp(DuagenAIWarning, white, 0.55f),
            pillApprovalEnd = lerp(DuagenAIWarning, white, 0.2f),
            pillContent = white,
            pillApprovalContent = DuagenAIInk,
        )
    }
}

/**
 * The 3D particle cloud: [ParticleCount][DuaOrbDefaults.ParticleCount] points
 * on a Fibonacci sphere (golden-angle spiral, even spacing), plus the scratch
 * arrays the draw pass projects into, so a frame allocates nothing. Every
 * ninth point is drawn larger.
 */
private class OrbCloud(count: Int) {
    val x = FloatArray(count)
    val y = FloatArray(count)
    val z = FloatArray(count)
    val big = BooleanArray(count)
    val sx = FloatArray(count)
    val sy = FloatArray(count)
    val sz = FloatArray(count)
    val order = IntArray(count) { it }

    init {
        val golden = (PI * (3.0 - sqrt(5.0))).toFloat()
        for (i in 0 until count) {
            val yy = 1f - i / (count - 1f).coerceAtLeast(1f) * 2f
            val ring = sqrt((1f - yy * yy).coerceAtLeast(0f))
            val theta = golden * i
            x[i] = cos(theta) * ring
            y[i] = yy
            z[i] = sin(theta) * ring
            big[i] = i % 9 == 0
        }
    }

    /** Back to front. The order from the last frame is nearly sorted, so this is cheap. */
    fun sortByDepth() {
        for (i in 1 until order.size) {
            val key = order[i]
            val depth = sz[key]
            var j = i - 1
            while (j >= 0 && sz[order[j]] > depth) {
                order[j + 1] = order[j]
                j--
            }
            order[j + 1] = key
        }
    }
}

/** Phase speed (radians per second) for each state. */
private fun DuaOrbState.spin(): Float = when (this) {
    DuaOrbState.Idle -> 0.75f
    DuaOrbState.Thinking -> 1.85f
    DuaOrbState.Approval -> 0.95f
    DuaOrbState.Voice -> 1.35f
}

/** The pill label, also used as the orb's accessibility state. */
@Composable
private fun DuaOrbState.label(): String = when (this) {
    DuaOrbState.Idle -> stringResource(R.string.orb_pill_ask_dua)
    DuaOrbState.Thinking -> stringResource(R.string.chat_thinking)
    DuaOrbState.Approval -> stringResource(R.string.chat_approval_badge)
    DuaOrbState.Voice -> stringResource(R.string.voice_live_title)
}

/**
 * The drawing alone: no click, no semantics. [DuaSmartPillFab] keeps this in
 * one composition slot, so its clock (and the sphere's angle) survives an
 * expand / collapse without a phase jump.
 *
 * [halo] is 1 for the standalone orb (halo, contact shadow, Voice rings) and
 * 0 inside the expanded pill, where the sphere fills more of its box.
 */
@Composable
fun EmeraldParticleOrbGraphic(
    state: DuaOrbState,
    modifier: Modifier = Modifier,
    reducedMotion: Boolean = false,
    colors: DuaOrbColors = DuaOrbDefaults.colors(),
    halo: Float = 1f,
) {
    val cloud = remember { OrbCloud(DuaOrbDefaults.ParticleCount) }
    val reduce = reducedMotion || rememberReduceMotion()
    val currentState by rememberUpdatedState(state)
    // The orb's clock and the three eased state mixes (Approval, Voice,
    // Thinking), integrated frame by frame so a state change alters the speed
    // and the look smoothly, never the position.
    var phase by remember { mutableFloatStateOf(0.6f) }
    var speed by remember { mutableFloatStateOf(state.spin()) }
    var mixA by remember { mutableFloatStateOf(if (state == DuaOrbState.Approval) 1f else 0f) }
    var mixV by remember { mutableFloatStateOf(if (state == DuaOrbState.Voice) 1f else 0f) }
    var mixT by remember { mutableFloatStateOf(if (state == DuaOrbState.Thinking) 1f else 0f) }

    if (reduce) {
        LaunchedEffect(state) {
            mixA = if (state == DuaOrbState.Approval) 1f else 0f
            mixV = if (state == DuaOrbState.Voice) 1f else 0f
            mixT = if (state == DuaOrbState.Thinking) 1f else 0f
        }
    } else {
        LaunchedEffect(Unit) {
            var last = -1L
            while (true) {
                // The infinite-animation variant: Compose tests install a
                // policy that stops it, so UI tests stay idle.
                withInfiniteAnimationFrameNanos { now ->
                    if (last >= 0) {
                        val dt = ((now - last) / 1_000_000_000f).coerceIn(0f, 0.1f)
                        val s = currentState
                        speed += (s.spin() - speed) * (1f - exp(-dt * 3.5f))
                        phase += dt * speed
                        val k = 1f - 0.002f.pow(dt)
                        mixA += ((if (s == DuaOrbState.Approval) 1f else 0f) - mixA) * k
                        mixV += ((if (s == DuaOrbState.Voice) 1f else 0f) - mixV) * k
                        mixT += ((if (s == DuaOrbState.Thinking) 1f else 0f) - mixT) * k
                    }
                    last = now
                }
            }
        }
    }

    Canvas(modifier.testTag("dua_orb_graphic")) {
        drawOrb(cloud, colors, phase, mixA, mixV, mixT, halo)
    }
}

private fun DrawScope.drawOrb(
    cloud: OrbCloud,
    colors: DuaOrbColors,
    t: Float,
    mixA: Float,
    mixV: Float,
    mixT: Float,
    halo: Float,
) {
    val c = center
    val r = size.minDimension * (0.47f - 0.13f * halo)
    val accent = lerp(colors.mint, colors.amber, mixA * 0.85f)
    val inner = lerp(colors.teal, colors.amber, mixA * 0.35f)

    // 1. Contact shadow, ambient halo and Voice ripples (orb only).
    if (halo > 0.01f) {
        val shadowCenter = Offset(c.x, c.y + r * 1.02f)
        withTransform({ scale(1f, 0.28f, pivot = shadowCenter) }) {
            drawCircle(
                brush = Brush.radialGradient(
                    0f to colors.deep.copy(alpha = 0.22f * halo),
                    1f to colors.deep.copy(alpha = 0f),
                    center = shadowCenter,
                    radius = r * 0.9f,
                ),
                radius = r * 0.9f,
                center = shadowCenter,
            )
        }
        val breathe = 1f + (0.035f + 0.05f * mixV + 0.03f * mixT) * sin(t * (2f + 2f * mixV))
        val haloR = r * 1.45f * breathe
        val haloA = (0.30f + 0.15f * mixV) * halo
        drawCircle(
            brush = Brush.radialGradient(
                0f to accent.copy(alpha = haloA),
                (r * 0.85f / haloR).coerceIn(0.01f, 0.99f) to accent.copy(alpha = haloA),
                1f to accent.copy(alpha = 0f),
                center = c,
                radius = haloR,
            ),
            radius = haloR,
            center = c,
        )
        if (mixV > 0.01f) {
            for (k in 0..1) {
                val ph = (t * 0.55f + k * 0.5f) % 1f
                drawCircle(
                    color = colors.mint.copy(alpha = (1f - ph) * 0.45f * mixV * halo),
                    radius = r * (1.04f + ph * 0.38f),
                    center = c,
                    style = Stroke(width = 1.5.dp.toPx()),
                )
            }
        }
    }

    // 2. Glass body: lit from the top-start, deep at the bottom-end.
    drawCircle(
        brush = Brush.radialGradient(
            0f to lerp(colors.emerald, colors.mint, 0.55f),
            0.45f to colors.emerald,
            1f to colors.deep,
            center = Offset(c.x - r * 0.38f, c.y - r * 0.45f),
            radius = r * 1.55f,
        ),
        radius = r,
        center = c,
    )

    // 3. Inner nebula drifting slowly behind the particles.
    val nebula = Offset(c.x + cos(t * 0.7f) * r * 0.18f, c.y + sin(t * 0.9f) * r * 0.14f)
    drawCircle(
        brush = Brush.radialGradient(
            0f to inner.copy(alpha = 0.55f),
            1f to inner.copy(alpha = 0f),
            center = nebula,
            radius = r * 0.75f,
        ),
        radius = r * 0.75f,
        center = nebula,
    )

    // 4. Particles: spin round Y, tumble round X, wave, project, sort back to
    //    front, then size and fade by depth.
    val reach = r * 0.5f
    val cy = cos(t)
    val sy = sin(t)
    val tilt = 0.28f + sin(t) * 0.20f
    val cx = cos(tilt)
    val sx = sin(tilt)
    val amp = (0.35f + 0.65f * sin(t)) * (0.115f + 0.075f * mixV)
    for (i in cloud.x.indices) {
        val wave = 1f +
            amp * sin(cloud.y[i] * 2.9f + t * 2f) * cos(cloud.x[i] * 2.6f - t * 2f) +
            amp * 0.45f * sin(cloud.z[i] * 3.1f + t * 3f)
        val px = cloud.x[i] * wave
        val py = cloud.y[i] * wave
        val pz = cloud.z[i] * wave
        val x1 = px * cy - pz * sy
        val z1 = px * sy + pz * cy
        val y2 = py * cx - z1 * sx
        val z2 = py * sx + z1 * cx
        val persp = 2.85f / (2.85f - z2)
        cloud.sx[i] = c.x + x1 * reach * persp
        cloud.sy[i] = c.y + y2 * reach * persp
        cloud.sz[i] = z2
    }
    cloud.sortByDepth()
    val base = max(0.9.dp.toPx(), r * 0.028f)
    for (n in cloud.order.indices) {
        val i = cloud.order[n]
        val dep = ((cloud.sz[i] + 1.1f) / 2.2f).coerceIn(0f, 1f) // 0 back .. 1 front
        var tone = lerp(colors.mint, colors.light, 0.55f + 0.45f * dep)
        if (mixA > 0.01f && cloud.big[i]) tone = lerp(tone, colors.amber, mixA * 0.8f)
        drawCircle(
            color = tone.copy(alpha = 0.28f + 0.72f * dep),
            radius = base * (0.45f + 0.85f * dep) * (if (cloud.big[i]) 1.35f else 1f),
            center = Offset(cloud.sx[i], cloud.sy[i]),
        )
    }

    // 5. Ambient occlusion at the edge, and the Fresnel edge glow.
    drawCircle(
        brush = Brush.radialGradient(
            0f to colors.deep.copy(alpha = 0f),
            0.57f to colors.deep.copy(alpha = 0f),
            1f to colors.deep.copy(alpha = 0.45f),
            center = c,
            radius = r * 1.05f,
        ),
        radius = r,
        center = c,
    )
    drawCircle(
        brush = Brush.radialGradient(
            0.78f to accent.copy(alpha = 0f),
            1f to accent.copy(alpha = 0.3f),
            center = c,
            radius = r,
        ),
        radius = r,
        center = c,
    )

    // 6. Glossy highlight: a tilted, flattened white sheen near the top-start.
    withTransform({
        translate(c.x - r * 0.28f, c.y - r * 0.55f)
        rotate(degrees = -28.65f, pivot = Offset.Zero)
        scale(1.7f, 0.6f, pivot = Offset.Zero)
    }) {
        drawCircle(
            brush = Brush.radialGradient(
                0f to colors.light.copy(alpha = 0.85f),
                0.35f to colors.light.copy(alpha = 0.55f),
                0.7f to colors.light.copy(alpha = 0.12f),
                1f to colors.light.copy(alpha = 0f),
                center = Offset.Zero,
                radius = r * 0.38f,
            ),
            radius = r * 0.38f,
            center = Offset.Zero,
        )
    }

    // 7. Rim: a crisp mint ring with a brighter lit arc on the top-start.
    val lw = max(1.2.dp.toPx(), r * 0.045f)
    val ringR = r - lw / 2f
    drawCircle(
        color = accent.copy(alpha = 0.95f),
        radius = ringR,
        center = c,
        style = Stroke(width = lw),
    )
    drawArc(
        color = colors.light.copy(alpha = 0.55f),
        startAngle = 189f,
        sweepAngle = 72f,
        useCenter = false,
        topLeft = Offset(c.x - ringR, c.y - ringR),
        size = Size(ringR * 2f, ringR * 2f),
        style = Stroke(width = lw * 0.6f),
    )
}

/** The orb drawing plus the Approval badge, sized by [orbSize]. */
@Composable
private fun OrbBody(
    state: DuaOrbState,
    orbSize: Dp,
    reducedMotion: Boolean,
    colors: DuaOrbColors,
    halo: Float = 1f,
) {
    Box(Modifier.size(orbSize)) {
        EmeraldParticleOrbGraphic(
            state = state,
            reducedMotion = reducedMotion,
            colors = colors,
            halo = halo,
            modifier = Modifier.fillMaxSize(),
        )
        if (state == DuaOrbState.Approval) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .size(DuaOrbDefaults.BadgeSize)
                    .clip(CircleShape)
                    .background(colors.badge)
                    .border(LocalDuaGenAISizes.current.strokeBar, colors.badgeBorder, CircleShape)
                    .testTag("dua_orb_approval_badge"),
            )
        }
    }
}

/** The words TalkBack reads for the orb, resolved once per composition. */
@Immutable
private class OrbA11y(val description: String, val state: String, val longClickLabel: String?)

@Composable
private fun rememberOrbA11y(state: DuaOrbState, hasLongClick: Boolean): OrbA11y {
    val description = when {
        state == DuaOrbState.Approval -> stringResource(R.string.orb_approval_pending_cd)
        hasLongClick -> stringResource(R.string.orb_long_press_voice_cd)
        else -> stringResource(R.string.orb_open_dua_ai_cd)
    }
    val stateText = state.label()
    val longClickLabel = if (hasLongClick) stringResource(R.string.voice_live_title) else null
    return remember(description, stateText, longClickLabel) { OrbA11y(description, stateText, longClickLabel) }
}

/** Tap, long press, haptics and one description for the whole control. */
private fun Modifier.orbClickable(
    a11y: OrbA11y,
    haptic: HapticFeedback,
    interaction: MutableInteractionSource,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    rippleRadius: Dp,
    bounded: Boolean,
): Modifier = this
    .semantics(mergeDescendants = true) {
        contentDescription = a11y.description
        stateDescription = a11y.state
    }
    .combinedClickable(
        interactionSource = interaction,
        indication = ripple(bounded = bounded, radius = rippleRadius),
        role = Role.Button,
        onLongClickLabel = a11y.longClickLabel,
        onLongClick = onLongClick?.let { longClick ->
            {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                longClick()
            }
        },
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
    )

/**
 * The standalone orb button: [size] (64dp by default, never under 48dp).
 * Tap runs [onClick]; a long press runs [onLongClick] when it is given.
 */
@Composable
fun EmeraldParticleOrb(
    state: DuaOrbState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    size: Dp = DuaOrbDefaults.Size,
    reducedMotion: Boolean = false,
    colors: DuaOrbColors = DuaOrbDefaults.colors(),
) {
    val target = if (size < MinTouchTarget) MinTouchTarget else size
    val a11y = rememberOrbA11y(state, hasLongClick = onLongClick != null)
    val haptic = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .sizeIn(minWidth = MinTouchTarget, minHeight = MinTouchTarget)
            .size(target)
            .orbClickable(a11y, haptic, interaction, onClick, onLongClick, rippleRadius = target / 2, bounded = false)
            .testTag("dua_orb"),
        contentAlignment = Alignment.Center,
    ) {
        OrbBody(state = state, orbSize = size, reducedMotion = reducedMotion, colors = colors)
    }
}

/**
 * The FAB. Collapsed: a 60dp orb. Expanded: a mini orb plus a live status
 * pill ("Dua AI", "Thinking...", "Approval needed", "Voice Live").
 *
 * The orb drawing stays in ONE composition slot in both shapes; only its
 * size animates and the label slides in beside it, so the particles never
 * restart when [expanded] flips.
 */
@Composable
fun DuaSmartPillFab(
    state: DuaOrbState,
    expanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    reducedMotion: Boolean = false,
    colors: DuaOrbColors = DuaOrbDefaults.colors(),
) {
    val spacing = LocalDuaGenAISpacing.current
    val a11y = rememberOrbA11y(state, hasLongClick = onLongClick != null)
    val haptic = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val orbSize by animateDpAsState(
        targetValue = if (expanded) DuaOrbDefaults.MiniSize else DuaOrbDefaults.FabSize,
        label = "duaOrbSize",
    )
    // The halo and shadow fade out inside the pill and back in when it collapses.
    val halo by animateFloatAsState(targetValue = if (expanded) 0f else 1f, label = "duaOrbHalo")
    val pillAlpha by animateFloatAsState(targetValue = if (expanded) 1f else 0f, label = "duaOrbPill")
    val approval = state == DuaOrbState.Approval
    val pillBrush = Brush.horizontalGradient(
        if (approval) listOf(colors.pillApprovalStart, colors.pillApprovalEnd)
        else listOf(colors.pillStart, colors.pillEnd),
    )
    Row(
        modifier = modifier
            .animateContentSize()
            .heightIn(min = MinTouchTarget)
            .clip(CircleShape)
            .background(brush = pillBrush, shape = CircleShape, alpha = pillAlpha)
            .orbClickable(
                a11y,
                haptic,
                interaction,
                onClick,
                onLongClick,
                rippleRadius = DuaOrbDefaults.FabSize / 2,
                bounded = true,
            )
            .sizeIn(minWidth = MinTouchTarget, minHeight = MinTouchTarget)
            .padding(
                start = if (expanded) spacing.xs else 0.dp,
                end = if (expanded) spacing.lg else 0.dp,
            )
            .testTag("dua_orb_fab"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start,
    ) {
        OrbBody(state = state, orbSize = orbSize, reducedMotion = reducedMotion, colors = colors, halo = halo)
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn() + expandHorizontally(),
            exit = fadeOut() + shrinkHorizontally(),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.width(spacing.smd))
                Text(
                    text = state.label(),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (approval) colors.pillApprovalContent else colors.pillContent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("dua_orb_pill_label"),
                )
            }
        }
    }
}

/* ------------------------------ Previews ------------------------------ */

@Composable
private fun OrbPreviewSheet() {
    val spacing = LocalDuaGenAISpacing.current
    Column(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.background)
            .padding(spacing.lg),
        verticalArrangement = Arrangement.spacedBy(spacing.s12),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.s12)) {
            DuaOrbState.entries.forEach { state ->
                EmeraldParticleOrb(state = state, onClick = {}, onLongClick = {})
            }
        }
        DuaSmartPillFab(state = DuaOrbState.Thinking, expanded = true, onClick = {})
        DuaSmartPillFab(state = DuaOrbState.Approval, expanded = true, onClick = {})
        DuaSmartPillFab(state = DuaOrbState.Idle, expanded = false, onClick = {})
    }
}

@Preview(name = "Dua orb · Light", showBackground = true)
@Composable
private fun DuaOrbLightPreview() = DuaGenAITheme(darkTheme = false) { OrbPreviewSheet() }

@Preview(name = "Dua orb · Dark", showBackground = true)
@Composable
private fun DuaOrbDarkPreview() = DuaGenAITheme(darkTheme = true) { OrbPreviewSheet() }
