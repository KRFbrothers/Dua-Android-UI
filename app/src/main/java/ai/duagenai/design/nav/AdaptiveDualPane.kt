package ai.duagenai.design.nav

import ai.duagenai.design.core.ui.DRAWER_MAX_WIDTH
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.window.core.layout.WindowSizeClass

/** Test tag of the permanent sidebar rail shown on expanded (Medium+) windows. */
internal const val ADAPTIVE_NAV_RAIL_TAG = "adaptive_nav_rail"

/**
 * True on a Medium or wider window (at least 600dp wide: tablets, unfolded foldables, landscape phones),
 * from the official Material 3 adaptive window size class. Compact phones return false.
 */
@Composable
internal fun rememberExpandedLayout(): Boolean =
    currentWindowAdaptiveInfo()
        .windowSizeClass
        .isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)

private const val ADAPTIVE_RAIL_ID = "adaptive_rail"
private const val ADAPTIVE_HOST_ID = "adaptive_host"

/**
 * Compact windows compose [host] alone, measured and placed exactly as its parent would, so the phone
 * layout is unchanged. Expanded windows place the permanent [rail] on the left and [host] beside it.
 * [host] keeps the same composition slot in both, so the back stack and screen state survive a resize.
 */
@Composable
internal fun AdaptiveDualPane(
    expanded: Boolean,
    rail: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    host: @Composable () -> Unit,
) {
    Layout(
        modifier = modifier,
        content = {
            Box(Modifier.layoutId(ADAPTIVE_HOST_ID)) { host() }
            if (expanded) {
                Box(Modifier.layoutId(ADAPTIVE_RAIL_ID)) { rail() }
            }
        },
    ) { measurables, constraints ->
        val railMeasurable = measurables.firstOrNull { it.layoutId == ADAPTIVE_RAIL_ID }
        val hostMeasurable = measurables.first { it.layoutId == ADAPTIVE_HOST_ID }
        if (railMeasurable == null) {
            val hostPlaceable = hostMeasurable.measure(constraints)
            layout(
                constraints.constrainWidth(hostPlaceable.width),
                constraints.constrainHeight(hostPlaceable.height),
            ) {
                hostPlaceable.place(0, 0)
            }
        } else {
            val railWidth = DRAWER_MAX_WIDTH.roundToPx().coerceAtMost(constraints.maxWidth)
            val railPlaceable =
                railMeasurable.measure(constraints.copy(minWidth = railWidth, maxWidth = railWidth))
            val contentWidth = (constraints.maxWidth - railPlaceable.width).coerceAtLeast(0)
            val hostPlaceable =
                hostMeasurable.measure(constraints.copy(minWidth = contentWidth, maxWidth = contentWidth))
            layout(constraints.maxWidth, constraints.maxHeight) {
                railPlaceable.place(0, 0)
                hostPlaceable.place(railPlaceable.width, 0)
            }
        }
    }
}
