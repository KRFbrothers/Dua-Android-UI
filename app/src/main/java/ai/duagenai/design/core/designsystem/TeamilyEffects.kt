package ai.duagenai.design.core.designsystem

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandIn
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

/* ============================================================================
 *  Quiet Luxury effects: resting glass shadow, frosted rim, ambient glow, and
 *  press lift. Every colour comes from [TeamilyPalette].
 * ==========================================================================*/

/**
 * Press/tap lift: scale 1f -> 0.98f (zip `active:scale-[0.98]`) while [interactionSource] is pressed,
 * on the zip's standard UI spring,
 * (Compose equivalent of the web hover lift). When [reduceMotion] is true the
 * element stays at 1f. Defaults to [rememberReduceMotion] so the platform's
 * "Remove animations" setting is honoured automatically.
 */
@Composable
fun Modifier.teamilyPressScale(
    interactionSource: InteractionSource,
    reduceMotion: Boolean = rememberReduceMotion(),
    targetScale: Float = 0.98f
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val target = if (pressed && !reduceMotion) targetScale else 1f
    // `--nv-spring-standard-ui`: stiffness 300, damping 32 (ratio 0.9238).
    val scale by animateFloatAsState(
        targetValue = target,
        animationSpec = if (reduceMotion) snap() else TeamilyMotion.standardSpring(),
        label = "teamilyPressScale"
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * The small "Demo" label on sample data that is not live yet (drawer history,
 * agent home chats, Agents, the plan label and the offline canned
 * reply). A capsule outline in M3 theme roles only (`outlineVariant`
 * edge, `onSurfaceVariant` ink, `labelSmall` Lato), so it adds no new colour
 * and follows light/dark on its own. The text is `R.string.demo_label`.
 */
@Composable
fun DemoBadge(modifier: Modifier = Modifier) {
    androidx.compose.material3.Text(
        text = androidx.compose.ui.res.stringResource(ai.duagenai.design.R.string.demo_label),
        style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
        color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .border(
                width = 1.dp,
                color = androidx.compose.material3.MaterialTheme.colorScheme.outlineVariant,
                shape = TeamilyShapes.capsule
            )
            .padding(horizontal = 6.dp, vertical = 1.dp)
    )
}

private fun readReduceMotion(context: Context): Boolean = try {
    Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f
    ) == 0f
} catch (_: Throwable) {
    false
}

/**
 * True when the user has asked the system to reduce motion.
 *
 * Observes the platform's animator duration scale live via a [ContentObserver],
 * which is what "Remove animations" in Developer options and the accessibility
 * settings both set to 0. Compose's own `LocalMotionDurationScale` is not public
 * API, so the scale is read from the settings provider instead.
 *
 * Callers use it to skip a looping animation entirely rather than to shorten
 * it: a 1.2s loop that runs forever is the thing WCAG 2.2.2 is about, and a
 * faster loop is no better.
 */
@Composable
fun rememberReduceMotion(): Boolean {
    if (LocalInspectionMode.current) return false
    val context = LocalContext.current
    var reduceMotion by remember(context) {
        mutableStateOf(readReduceMotion(context))
    }
    DisposableEffect(context) {
        val resolver = context.contentResolver
        val uri = Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE)
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                reduceMotion = readReduceMotion(context)
            }
        }
        reduceMotion = readReduceMotion(context)
        if (uri != null && resolver != null) {
            resolver.registerContentObserver(uri, false, observer)
        }
        onDispose {
            if (uri != null && resolver != null) {
                resolver.unregisterContentObserver(observer)
            }
        }
    }
    return reduceMotion
}

/**
 * Motion-aware wrapper around [AnimatedVisibility] that defaults [reduceMotion]
 * to [rememberReduceMotion]. When reduced motion is active, [EnterTransition.None]
 * and [ExitTransition.None] are used so content appears and disappears immediately.
 */
@Composable
fun DuaAnimatedVisibility(
    visible: Boolean,
    modifier: Modifier = Modifier,
    enter: EnterTransition = fadeIn() + expandIn(),
    exit: ExitTransition = shrinkOut() + fadeOut(),
    reduceMotion: Boolean = rememberReduceMotion(),
    label: String = "DuaAnimatedVisibility",
    content: @Composable AnimatedVisibilityScope.() -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = if (reduceMotion) EnterTransition.None else enter,
        exit = if (reduceMotion) ExitTransition.None else exit,
        label = label,
        content = content
    )
}

/**
 * [ColumnScope] overload of [DuaAnimatedVisibility] matching Compose's vertical
 * expand/shrink defaults when reduced motion is off and instant swaps when on.
 */
@Composable
fun ColumnScope.DuaAnimatedVisibility(
    visible: Boolean,
    modifier: Modifier = Modifier,
    enter: EnterTransition = fadeIn() + expandVertically(),
    exit: ExitTransition = fadeOut() + shrinkVertically(),
    reduceMotion: Boolean = rememberReduceMotion(),
    label: String = "DuaAnimatedVisibility",
    content: @Composable AnimatedVisibilityScope.() -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = if (reduceMotion) EnterTransition.None else enter,
        exit = if (reduceMotion) ExitTransition.None else exit,
        label = label,
        content = content
    )
}

/**
 * [RowScope] overload of [DuaAnimatedVisibility] matching Compose's horizontal
 * expand/shrink defaults when reduced motion is off and instant swaps when on.
 */
@Composable
fun RowScope.DuaAnimatedVisibility(
    visible: Boolean,
    modifier: Modifier = Modifier,
    enter: EnterTransition = fadeIn() + expandHorizontally(),
    exit: ExitTransition = fadeOut() + shrinkHorizontally(),
    reduceMotion: Boolean = rememberReduceMotion(),
    label: String = "DuaAnimatedVisibility",
    content: @Composable AnimatedVisibilityScope.() -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = if (reduceMotion) EnterTransition.None else enter,
        exit = if (reduceMotion) ExitTransition.None else exit,
        label = label,
        content = content
    )
}

/**
 * The lit rim of every glass surface: bright at the top, a quiet hairline at the sides and a
 * second light at the bottom. Switches automatically with the active theme.
 */
@Composable
fun frostedGlassBorder(
    width: androidx.compose.ui.unit.Dp = LocalDuaGenAISizes.current.strokeThin
): androidx.compose.foundation.BorderStroke {
    val dark = androidx.compose.material3.MaterialTheme.colorScheme.background.luminance() < 0.5f
    val brush = androidx.compose.ui.graphics.Brush.verticalGradient(
        colors = if (dark) {
            listOf(DuagenAIGlassRimStartDark, DuagenAIGlassRimMidDark, DuagenAIGlassRimEndDark)
        } else {
            listOf(DuagenAIGlassRimStart, DuagenAIGlassRimMid, DuagenAIGlassRimEnd)
        }
    )
    return androidx.compose.foundation.BorderStroke(width, brush)
}

/**
 * Soft diffused ambient shadow for floating frosted glass chrome (top bar, composer,
 * bottom dock), tinted per theme (Quiet Luxury).
 */
@Composable
fun Modifier.frostedChromeShadow(
    shape: androidx.compose.ui.graphics.Shape = androidx.compose.foundation.shape.CircleShape,
    elevation: androidx.compose.ui.unit.Dp = LocalDuaGenAISizes.current.chromeShadow
): Modifier {
    val dark = androidx.compose.material3.MaterialTheme.colorScheme.background.luminance() < 0.5f
    val tint = if (dark) DuagenAIChromeShadowDark else DuagenAIChromeShadowLight
    return this.shadow(
        elevation = elevation,
        shape = shape,
        ambientColor = tint,
        spotColor = tint
    )
}

/**
 * The scrolling content (`Modifier.hazeSource`) that [frostedGlass] blurs, or null for plain translucent glass.
 * Provide it only around chrome that floats OVER that content: glass drawn inside its own source crashes.
 */
val LocalGlassSource = compositionLocalOf<HazeState?> { null }

/**
 * Picks the accessible frosted-glass backdrop fill: [TeamilyPalette.bgGlassA11y]
 * when reduced transparency or high contrast is preferred, and [TeamilyPalette.bgGlassSafe]
 * otherwise so secondary text keeps WCAG AA contrast over scrolled content.
 */
internal fun frostedGlassFill(palette: TeamilyPalette, highContrast: Boolean): Color =
    if (highContrast) palette.bgGlassA11y else palette.bgGlassSafe

@Composable
private fun rememberPreferOpaqueGlass(): Boolean {
    val reduceMotion = rememberReduceMotion()
    val context = androidx.compose.ui.platform.LocalContext.current
    val highTextContrast = androidx.compose.runtime.remember(context) {
        runCatching {
            android.provider.Settings.Secure.getInt(
                context.contentResolver,
                "high_text_contrast_enabled",
                0
            ) == 1
        }.getOrDefault(false)
    }
    return reduceMotion || highTextContrast
}

/**
 * The fill of floating glass chrome: [TeamilyPalette.bgGlassSafe] by default, or
 * [TeamilyPalette.bgGlassA11y] when reduced motion or high-contrast text is active,
 * over a blur of what [LocalGlassSource] scrolls behind it. Only the backdrop is blurred, never
 * this element's own text or icons. Without a source, or below Android 12, it uses the same fill
 * without the blur.
 */
@Composable
fun Modifier.frostedGlass(
    shape: androidx.compose.ui.graphics.Shape = androidx.compose.foundation.shape.CircleShape
): Modifier {
    val fill = frostedGlassFill(teamilyPalette(), rememberPreferOpaqueGlass())
    val source = LocalGlassSource.current ?: return this.background(fill, shape)
    return this.clip(shape).hazeEffect(
        state = source,
        style = HazeStyle(
            backgroundColor = androidx.compose.material3.MaterialTheme.colorScheme.background,
            tint = HazeTint(fill),
            blurRadius = LocalDuaGenAISizes.current.glassBlur,
            noiseFactor = 0f,
            fallbackTint = HazeTint(fill)
        )
    )
}

/**
 * Subtle warm champagne radial ambient glow behind hero/top areas (Quiet Luxury).
 *
 * Uses a static radial gradient centered around `(50%, 34%)` that fades smoothly
 * into the canvas, and a smaller warm glow in the bottom start corner that gives the glass dock
 * something to stand out from. Skipped when [reduceMotion] is true so high-contrast / reduced-motion
 * sessions stay flat and distraction-free.
 */
@Composable
fun Modifier.quietLuxuryAmbientGlow(reduceMotion: Boolean = rememberReduceMotion()): Modifier {
    if (reduceMotion) return this
    val dark = androidx.compose.material3.MaterialTheme.colorScheme.background.luminance() < 0.5f
    val glowCenter = if (dark) DuagenAIGlowDark else DuagenAIGlowLight
    val cornerGlow = if (dark) DuagenAICornerGlowDark else DuagenAICornerGlowLight
    val glowEdge = (if (dark) DuagenAILayerBaseDark else DuagenAICanvas).copy(alpha = 0f)
    return this.drawBehind {
        val radius = maxOf(size.width, size.height) * 0.62f
        if (radius > 0f) {
            drawRect(
                brush = androidx.compose.ui.graphics.Brush.radialGradient(
                    colors = listOf(glowCenter, glowEdge),
                    center = androidx.compose.ui.geometry.Offset(size.width * 0.5f, size.height * 0.34f),
                    radius = radius
                )
            )
            drawRect(
                brush = androidx.compose.ui.graphics.Brush.radialGradient(
                    colors = listOf(cornerGlow, cornerGlow.copy(alpha = 0f)),
                    center = androidx.compose.ui.geometry.Offset(size.width * 0.15f, size.height * 0.9f),
                    radius = radius * 0.6f
                )
            )
        }
    }
}
