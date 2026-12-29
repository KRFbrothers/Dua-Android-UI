package ai.duagenai.design.core.ui

import ai.duagenai.design.core.designsystem.duaOrbPalette
import ai.duagenai.design.core.designsystem.rememberReduceMotion
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/** What the Dua orb is doing. Home drives [IDLE] only today; the others are ready for chat. */
enum class DuaSmartOrbState { IDLE, THINKING, APPROVAL, VOICE }

private const val TWO_PI_F = (PI * 2.0).toFloat()
private const val WRAP_LIMIT_F = TWO_PI_F * 100f
private const val TILT_Z_RAD = (20.0 * PI / 180.0).toFloat()
private val COS_TILT_Z = cos(TILT_Z_RAD)
private val SIN_TILT_Z = sin(TILT_Z_RAD)
private const val STRANDS = 15
private const val PTS_PER_STRAND = 12
private const val DOT_COUNT = STRANDS * PTS_PER_STRAND // 180

private class OrbLatticeBuffers {
    val baseU = FloatArray(DOT_COUNT)
    val baseV = FloatArray(DOT_COUNT)
    val baseCosL = FloatArray(DOT_COUNT)
    val baseX = FloatArray(DOT_COUNT)
    val baseY = FloatArray(DOT_COUNT)
    val baseZ = FloatArray(DOT_COUNT)
    val projX = FloatArray(DOT_COUNT)
    val projY = FloatArray(DOT_COUNT)
    val projZ = FloatArray(DOT_COUNT)
    val sortIdx = IntArray(DOT_COUNT)

    init {
        var idx = 0
        for (s in 0 until STRANDS) {
            val uBase = (s.toFloat() / STRANDS) * TWO_PI_F
            for (p in 0 until PTS_PER_STRAND) {
                val frac = (p + 0.5f) / PTS_PER_STRAND
                val v = frac * 2f - 1f
                val lat = v * (72.0 * PI / 180.0).toFloat()
                val cosL = cos(lat)
                val sinL = sin(lat)
                val u = uBase + (p % 2) * (PI.toFloat() / STRANDS)
                baseU[idx] = u
                baseV[idx] = v
                baseCosL[idx] = cosL
                baseX[idx] = cos(u) * cosL
                baseY[idx] = sinL
                baseZ[idx] = sin(u) * cosL
                sortIdx[idx] = idx
                idx++
            }
        }
    }

    fun insertionSortByZ() {
        for (i in 1 until DOT_COUNT) {
            val key = sortIdx[i]
            val kz = projZ[key]
            var j = i - 1
            while (j >= 0 && projZ[sortIdx[j]] > kz) {
                sortIdx[j + 1] = sortIdx[j]
                j--
            }
            sortIdx[j + 1] = key
        }
    }
}

private const val REST_PHASE = 0.55f

private fun smoothstep(
    e0: Float,
    e1: Float,
    x: Float,
): Float {
    val t = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/**
 * The Dua orb: 180 dots that morph between a sphere and a wave fold, drawn in
 * [drawWithCache]. Colours come only from [duaOrbPalette] (Dua Warm 5).
 *
 * The frame loop writes [mutableFloatStateOf] values that are read in the draw
 * phase only, so the orb animates without recomposition or per-frame
 * allocation. It uses [withInfiniteAnimationFrameNanos] so Compose tests stop
 * it instead of waiting on it forever, and it stands still under
 * [rememberReduceMotion].
 */
@Composable
fun DuaWaveFoldOrb(
    orbSize: Dp,
    modifier: Modifier = Modifier,
    state: DuaSmartOrbState = DuaSmartOrbState.IDLE,
    showAmbientHalo: Boolean = true,
    showApprovalBadge: Boolean = false,
    onApprovalPill: Boolean = false,
    isCompact: Boolean = false,
    holdProgress: Float = 0f,
    micRms: Float = 0f,
) {
    val palette = duaOrbPalette()
    val paletteState = rememberUpdatedState(palette)
    val reduceMotion = rememberReduceMotion()

    val lattice = remember { OrbLatticeBuffers() }
    val phaseState = remember { mutableFloatStateOf(REST_PHASE) }
    val morphCycleState = remember { mutableFloatStateOf(0.15f) }
    val smoothFoldState = remember { mutableFloatStateOf(0f) }
    val smoothSpeedState = remember { mutableFloatStateOf(0.72f) }
    val approvalWState = remember { mutableFloatStateOf(if (state == DuaSmartOrbState.APPROVAL) 1f else 0f) }
    val voiceWState = remember { mutableFloatStateOf(if (state == DuaSmartOrbState.VOICE) 1f else 0f) }
    val thinkingWState = remember { mutableFloatStateOf(if (state == DuaSmartOrbState.THINKING) 1f else 0f) }
    val smoothMicRmsState = remember { mutableFloatStateOf(0f) }

    val currentState by rememberUpdatedState(state)
    val currentHoldProgress by rememberUpdatedState(holdProgress)
    val currentExternalMicRms by rememberUpdatedState(micRms)

    LaunchedEffect(reduceMotion, state) {
        if (reduceMotion) {
            // Still pose: no spin, no fold, the state weight set at once.
            phaseState.floatValue = REST_PHASE
            smoothFoldState.floatValue = 0f
            approvalWState.floatValue = if (state == DuaSmartOrbState.APPROVAL) 1f else 0f
            voiceWState.floatValue = if (state == DuaSmartOrbState.VOICE) 1f else 0f
            thinkingWState.floatValue = if (state == DuaSmartOrbState.THINKING) 1f else 0f
            return@LaunchedEffect
        }

        var lastNanos = 0L
        while (true) {
            withInfiniteAnimationFrameNanos { frameNanos ->
                if (lastNanos == 0L) {
                    lastNanos = frameNanos
                    return@withInfiniteAnimationFrameNanos
                }
                val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastNanos = frameNanos
                if (dt <= 0f) return@withInfiniteAnimationFrameNanos

                val activeState = currentState
                val targetSpeed =
                    when (activeState) {
                        DuaSmartOrbState.THINKING -> 1.85f
                        DuaSmartOrbState.APPROVAL -> 1.05f
                        DuaSmartOrbState.VOICE -> 1.45f
                        DuaSmartOrbState.IDLE -> 0.72f
                    }
                smoothSpeedState.floatValue += (targetSpeed - smoothSpeedState.floatValue) * min(1f, dt * 7f)
                val spd = smoothSpeedState.floatValue

                val nextPhase = (phaseState.floatValue + dt * spd) % WRAP_LIMIT_F
                phaseState.floatValue = nextPhase
                val nextCycle = (morphCycleState.floatValue + dt * 0.12f * spd) % 1f
                morphCycleState.floatValue = nextCycle

                val lr = min(1f, dt * 8f)
                approvalWState.floatValue +=
                    ((if (activeState == DuaSmartOrbState.APPROVAL) 1f else 0f) - approvalWState.floatValue) * lr
                voiceWState.floatValue +=
                    ((if (activeState == DuaSmartOrbState.VOICE) 1f else 0f) - voiceWState.floatValue) * lr
                thinkingWState.floatValue +=
                    ((if (activeState == DuaSmartOrbState.THINKING) 1f else 0f) - thinkingWState.floatValue) * lr

                // Auto loop: sphere, fold, back to sphere.
                val targetFold = smoothstep(0.24f, 0.46f, nextCycle) * (1f - smoothstep(0.66f, 0.88f, nextCycle))
                smoothFoldState.floatValue += (targetFold - smoothFoldState.floatValue) * min(1f, dt * 7f)

                // Voice follows a live mic level when one is passed (Dua-Duet
                // `micRms`), else it breathes on a synthetic speech curve.
                val targetRms =
                    if (activeState == DuaSmartOrbState.VOICE) {
                        if (currentExternalMicRms > 0.01f) {
                            currentExternalMicRms.coerceIn(0f, 1f)
                        } else {
                            val baseSpeech =
                                max(0f, sin(nextPhase * 4.5f)) * 0.55f +
                                    max(0f, sin(nextPhase * 7.2f + 1.1f)) * 0.30f + 0.15f
                            (baseSpeech * 0.55f).coerceIn(0f, 1f)
                        }
                    } else {
                        0f
                    }
                smoothMicRmsState.floatValue += (targetRms - smoothMicRmsState.floatValue) * 0.22f
            }
        }
    }

    Spacer(
        modifier =
            modifier
                .size(orbSize)
                .drawWithCache {
                    val activePalette = paletteState.value
                    val side = min(size.width, size.height)
                    val cx = size.width * 0.5f
                    val cy = size.height * 0.5f
                    val orbR = side * (if (showAmbientHalo) 0.34f else 0.42f)

                    val baseBrush =
                        Brush.linearGradient(
                            colorStops =
                                arrayOf(
                                    0.0f to activePalette.deepCore,
                                    0.54f to activePalette.primaryGlass,
                                    1.0f to activePalette.luminousHighlight,
                                ),
                            start = Offset(cx - orbR * 0.86f, cy + orbR * 0.80f),
                            end = Offset(cx + orbR * 0.86f, cy - orbR * 0.84f),
                        )

                    val fresnelBrush =
                        Brush.radialGradient(
                            colorStops =
                                arrayOf(
                                    0.0f to Color.Transparent,
                                    0.82f to Color.Transparent,
                                    0.93f to activePalette.caustic.copy(alpha = 0.18f),
                                    1.0f to activePalette.caustic.copy(alpha = 0.50f),
                                ),
                            center = Offset(cx, cy),
                            radius = orbR,
                        )

                    val causticCenter = Offset(cx, cy + orbR * 0.96f)
                    val causticBrush =
                        Brush.radialGradient(
                            colorStops =
                                arrayOf(
                                    0.0f to activePalette.caustic.copy(alpha = 0.34f),
                                    0.55f to activePalette.caustic.copy(alpha = 0.08f),
                                    1.0f to Color.Transparent,
                                ),
                            center = causticCenter,
                            radius = orbR * 0.42f,
                        )

                    val softboxRadius = orbR * 0.24f
                    val softboxBrush =
                        Brush.radialGradient(
                            colorStops =
                                arrayOf(
                                    0.0f to activePalette.caustic.copy(alpha = 0.60f),
                                    0.55f to activePalette.caustic.copy(alpha = 0.12f),
                                    1.0f to Color.Transparent,
                                ),
                            center = Offset.Zero,
                            radius = softboxRadius,
                        )

                    val rimBrush =
                        Brush.linearGradient(
                            colorStops =
                                arrayOf(
                                    0.0f to activePalette.caustic.copy(alpha = 0.90f),
                                    0.45f to activePalette.luminousHighlight.copy(alpha = 0.44f),
                                    1.0f to activePalette.caustic.copy(alpha = 0.84f),
                                ),
                            start = Offset(cx - orbR, cy - orbR),
                            end = Offset(cx + orbR, cy + orbR),
                        )

                    val softHaloAlpha = activePalette.ambientBaseAlpha * 0.55f
                    val haloBrush =
                        Brush.radialGradient(
                            colorStops =
                                arrayOf(
                                    0.0f to activePalette.primaryGlass.copy(alpha = softHaloAlpha),
                                    0.58f to activePalette.primaryGlass.copy(alpha = softHaloAlpha * 0.85f),
                                    0.84f to activePalette.luminousHighlight.copy(alpha = softHaloAlpha * 0.25f),
                                    1.0f to Color.Transparent,
                                ),
                            center = Offset(cx, cy),
                            radius = orbR * 1.28f,
                        )

                    val orbClipPath =
                        Path().apply {
                            addOval(
                                Rect(
                                    left = cx - orbR,
                                    top = cy - orbR,
                                    right = cx + orbR,
                                    bottom = cy + orbR,
                                ),
                            )
                        }

                    val rimStrokeWidth = max(1.25.dp.toPx(), orbR * 0.036f)
                    val stateRingStrokeWidth = max(1.5.dp.toPx(), orbR * 0.032f)
                    val voiceStrokeWidth = 1.6.dp.toPx()
                    val sepStrokeWidth = 1.6.dp.toPx()
                    val holdStrokeWidth = 2.dp.toPx()
                    val dotFloor = if (isCompact) 0.55.dp.toPx() else 0.72.dp.toPx()
                    val dotCap = 1.45.dp.toPx()
                    val baseDotPx = max(dotFloor, min(dotCap, orbR * (if (isCompact) 0.030f else 0.024f)))
                    val specularR = max(0.85.dp.toPx(), orbR * 0.028f)
                    val badgeR = max(4.dp.toPx(), orbR * 0.20f)
                    val badgeBorderExtra = 1.6.dp.toPx()
                    val sepRingOffset = 1.2.dp.toPx()

                    onDrawBehind {
                        if (orbR <= 1f) return@onDrawBehind

                        val phase = phaseState.floatValue
                        val foldW = smoothFoldState.floatValue
                        val aW = approvalWState.floatValue
                        val vW = voiceWState.floatValue
                        val tW = thinkingWState.floatValue
                        val holdP = currentHoldProgress.coerceIn(0f, 1f)
                        val activeMicRms = smoothMicRmsState.floatValue

                        // 1. Unclipped Ambient Halo
                        if (showAmbientHalo) {
                            val haloPulse =
                                if (reduceMotion) {
                                    1f
                                } else {
                                    1f + (0.03f + vW * activeMicRms * 0.04f) * sin(phase * 2.0f)
                                }
                            withTransform({
                                scale(haloPulse, haloPulse, pivot = Offset(cx, cy))
                            }) {
                                drawCircle(
                                    brush = haloBrush,
                                    radius = orbR * 1.34f,
                                    center = Offset(cx, cy),
                                )
                            }
                        }

                        // 2. Voice Breathing Outer Pulse Ring
                        if (vW > 0.01f) {
                            val rPulse = if (reduceMotion) 0.4f else (sin(phase * 3.0f) + 1f) * 0.5f
                            val vExp =
                                if (showAmbientHalo) {
                                    1.12f + rPulse * (0.12f + activeMicRms * 0.08f)
                                } else {
                                    1.05f + rPulse * 0.05f
                                }
                            drawCircle(
                                color =
                                    activePalette.luminousHighlight
                                        .copy(alpha = (0.78f * (1f - rPulse * 0.42f) * vW).coerceIn(0f, 1f)),
                                radius = orbR * vExp,
                                center = Offset(cx, cy),
                                style = Stroke(width = voiceStrokeWidth),
                            )
                        }

                        // 3. Clipped Crystal-Clear Sphere Interior
                        clipPath(orbClipPath) {
                            drawCircle(
                                brush = baseBrush,
                                radius = orbR,
                                center = Offset(cx, cy),
                            )
                            // Fresnel rim + bottom caustic drawn UNDER dots
                            drawCircle(
                                brush = fresnelBrush,
                                radius = orbR,
                                center = Offset(cx, cy),
                            )
                            drawCircle(
                                brush = causticBrush,
                                radius = orbR * 0.42f,
                                center = causticCenter,
                            )

                            // 4. 180 Crisp Pinpoints — Continuous Sphere <-> 3D Wave Fold Morph
                            val yaw = phase
                            val pitch = 0.34f + (if (reduceMotion) 0f else tW * 0.14f * sin(phase * 1.6f))
                            val cosY = cos(yaw)
                            val sinY = sin(yaw)
                            val cosX = cos(pitch)
                            val sinX = sin(pitch)

                            val sphereScale = orbR * 0.54f
                            val sphereW = 1f - foldW
                            val rmsScale =
                                if (reduceMotion) {
                                    1f
                                } else {
                                    1f + vW * (0.04f + activeMicRms * 0.09f) * sin(phase * 3.2f)
                                }

                            for (i in 0 until DOT_COUNT) {
                                val idx = lattice.sortIdx[i]
                                val u = lattice.baseU[idx]
                                val v = lattice.baseV[idx]
                                val cosL = lattice.baseCosL[idx]

                                val sx = lattice.baseX[idx]
                                val sy = lattice.baseY[idx]
                                val sz = lattice.baseZ[idx]

                                val twist = v * 2.15f + phase * 0.85f
                                val pinch = 0.28f + 0.68f * abs(sin(v * PI.toFloat() * 0.82f))
                                val fx = (cos(u + twist) * pinch * 0.96f + 0.14f * sin(v * 3.0f + phase)) * 1.06f
                                val fy = (v * 0.86f + 0.12f * cos(u * 2.0f - phase) * cosL) * 1.06f
                                val fz = (sin(u + twist) * pinch * 0.82f) * 1.06f

                                val px = (sx * sphereW + fx * foldW) * rmsScale
                                val py = (sy * sphereW + fy * foldW) * rmsScale
                                val pz = (sz * sphereW + fz * foldW) * rmsScale

                                val x1 = px * cosY - pz * sinY
                                val z1 = px * sinY + pz * cosY
                                val y2 = py * cosX - z1 * sinX
                                val z2 = py * sinX + z1 * cosX
                                val x3 = x1 * COS_TILT_Z - y2 * SIN_TILT_Z
                                val y3 = x1 * SIN_TILT_Z + y2 * COS_TILT_Z

                                val persp = 3.0f / (3.0f - z2 * 0.58f)
                                lattice.projX[idx] = cx + x3 * sphereScale * persp
                                lattice.projY[idx] = cy + y3 * sphereScale * persp
                                lattice.projZ[idx] = z2
                            }
                            lattice.insertionSortByZ()

                            for (j in 0 until DOT_COUNT) {
                                val dIdx = lattice.sortIdx[j]
                                val pzDot = lattice.projZ[dIdx]
                                val depth = ((pzDot + 1.05f) / 2.1f).coerceIn(0f, 1f)
                                val smooth = depth * depth * (3f - 2f * depth)
                                val dotR = baseDotPx * (0.48f + 0.52f * smooth)
                                val dotAlpha = (0.10f + 0.78f * smooth.pow(1.15f)).coerceIn(0f, 1f)
                                val dotColor = lerp(activePalette.dotBack, activePalette.dotFront, smooth)

                                drawCircle(
                                    color = dotColor.copy(alpha = dotAlpha),
                                    radius = dotR,
                                    center = Offset(lattice.projX[dIdx], lattice.projY[dIdx]),
                                )
                            }

                            // 5. Subtle -16 deg Studio Softbox Reflection + Pinpoint Specular
                            withTransform({
                                translate(left = cx - orbR * 0.20f, top = cy - orbR * 0.68f)
                                rotate(degrees = -16f, pivot = Offset.Zero)
                                scale(scaleX = 1.36f, scaleY = 0.42f, pivot = Offset.Zero)
                            }) {
                                drawCircle(
                                    brush = softboxBrush,
                                    radius = softboxRadius,
                                    center = Offset.Zero,
                                )
                            }

                            drawCircle(
                                color = activePalette.caustic.copy(alpha = 0.70f),
                                radius = specularR,
                                center = Offset(cx - orbR * 0.38f, cy - orbR * 0.54f),
                            )
                        }

                        // 6. Crisp Fresnel Rim Stroke (+ Separation Ring on Expanded Approval Pill)
                        drawCircle(
                            brush = rimBrush,
                            radius = orbR - rimStrokeWidth * 0.5f,
                            center = Offset(cx, cy),
                            style = Stroke(width = rimStrokeWidth),
                        )

                        if (onApprovalPill && aW > 0.15f) {
                            drawCircle(
                                color = activePalette.pillSepRing.copy(alpha = (0.92f * aW).coerceIn(0f, 1f)),
                                radius = orbR + sepRingOffset,
                                center = Offset(cx, cy),
                                style = Stroke(width = sepStrokeWidth),
                            )
                        }

                        // 7. Distinct State Rings Outside Clip
                        if (tW > 0.02f) {
                            val tR = orbR * if (showAmbientHalo) 1.14f else 1.07f
                            val tStartDeg = if (reduceMotion) -51.5f else ((phase * 2.0f) * 180f / PI.toFloat())
                            val sweepDeg = (1.55f * 180f / PI.toFloat())
                            drawArc(
                                color = activePalette.ringColor.copy(alpha = (0.88f * tW).coerceIn(0f, 1f)),
                                startAngle = tStartDeg,
                                sweepAngle = sweepDeg,
                                useCenter = false,
                                topLeft = Offset(cx - tR, cy - tR),
                                size = Size(tR * 2f, tR * 2f),
                                style = Stroke(width = stateRingStrokeWidth, cap = StrokeCap.Round),
                            )
                        }

                        if (aW > 0.02f && showAmbientHalo) {
                            val aR = orbR * 1.18f
                            val aBaseDeg = if (reduceMotion) 0f else (phase * 180f / PI.toFloat())
                            val aPulse =
                                if (reduceMotion) {
                                    0.85f
                                } else {
                                    0.58f + 0.32f * (0.5f + 0.5f * sin(phase * 2f))
                                }
                            val aRingColor = activePalette.ringColor.copy(alpha = (aPulse * aW).coerceIn(0f, 1f))
                            val segOffsetDeg = (0.16f * 180f / PI.toFloat())
                            val segSweepDeg = 90f - segOffsetDeg * 2f
                            val topLeft = Offset(cx - aR, cy - aR)
                            val arcSize = Size(aR * 2f, aR * 2f)
                            for (seg in 0 until 4) {
                                drawArc(
                                    color = aRingColor,
                                    startAngle = aBaseDeg + seg * 90f + segOffsetDeg,
                                    sweepAngle = segSweepDeg,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = Stroke(width = stateRingStrokeWidth, cap = StrokeCap.Round),
                                )
                            }
                        }

                        // 8. 450ms Long-Press Circular Sweep Progress Ring
                        if (holdP > 0.03f) {
                            val holdR = orbR * if (showAmbientHalo) 1.15f else 1.06f
                            drawArc(
                                color = activePalette.caustic.copy(alpha = 0.94f),
                                startAngle = -90f,
                                sweepAngle = 360f * holdP,
                                useCenter = false,
                                topLeft = Offset(cx - holdR, cy - holdR),
                                size = Size(holdR * 2f, holdR * 2f),
                                style = Stroke(width = holdStrokeWidth, cap = StrokeCap.Round),
                            )
                        }

                        // 9. Top-End Approval Badge Dot (Collapsed Orb)
                        if (showApprovalBadge && aW > 0.01f) {
                            val bx = cx + orbR * 0.68f
                            val by = cy - orbR * 0.68f
                            drawCircle(
                                color = activePalette.badgeBorder.copy(alpha = aW),
                                radius = badgeR + badgeBorderExtra,
                                center = Offset(bx, by),
                            )
                            drawCircle(
                                color = activePalette.approvalAccent.copy(alpha = aW),
                                radius = badgeR,
                                center = Offset(bx, by),
                            )
                        }
                    }
                },
    )
}
