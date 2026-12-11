package ai.duagenai.design.core.designsystem

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.border
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/* ============================================================================
 *  Teamily 1:1 spec effects (sections 3 and 8): resting
 *  glass shadow, primary green glow and press lift. Every colour comes from
 *  [TeamilyPalette]; screens apply these modifiers instead of raw values.
 * ==========================================================================*/

/**
 * Press/tap lift: scale 1f -> 0.98f (zip `active:scale-[0.98]`) while [interactionSource] is pressed,
 * on the zip's standard UI spring,
 * (Compose equivalent of the web hover lift). When [reduceMotion] is true the
 * element stays at 1f. Pass [rememberReduceMotion] here so the platform's
 * "Remove animations" setting is honoured.
 */
@Composable
fun Modifier.teamilyPressScale(
    interactionSource: InteractionSource,
    reduceMotion: Boolean = false,
    targetScale: Float = 0.97f,
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val target = if (pressed && !reduceMotion) targetScale else 1f
    // `--nv-spring-standard-ui`: stiffness 300, damping 32 (ratio 0.9238).
    val scale by animateFloatAsState(
        targetValue = target,
        animationSpec = TeamilyMotion.standardSpring(),
        label = "teamilyPressScale",
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * The small "Demo" label on sample data that is not live yet (drawer history,
 * agent home chats, Agents, Discover, the plan label and the offline canned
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
                shape = TeamilyShapes.capsule,
            )
            .padding(horizontal = 6.dp, vertical = 1.dp),
    )
}

/**
 * True when the user has asked the system to reduce motion.
 *
 * Reads the platform's animator duration scale, which is what "Remove
 * animations" in Developer options and the accessibility settings both set to
 * 0. Compose's own `LocalMotionDurationScale` is not public API, so the scale
 * is read from the settings provider instead.
 *
 * Callers use it to skip a looping animation entirely rather than to shorten
 * it: a 1.2s loop that runs forever is the thing WCAG 2.2.2 is about, and a
 * faster loop is no better.
 */
@Composable
fun rememberReduceMotion(): Boolean {
    val context = androidx.compose.ui.platform.LocalContext.current
    return androidx.compose.runtime.remember(context) {
        android.provider.Settings.Global.getFloat(
            context.contentResolver,
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
    }
}
