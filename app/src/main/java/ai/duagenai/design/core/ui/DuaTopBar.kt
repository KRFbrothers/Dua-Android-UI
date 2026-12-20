package ai.duagenai.design.core.ui

import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.TeamilyStroke
import ai.duagenai.design.core.designsystem.DuagenAITileMint
import ai.duagenai.design.core.designsystem.DuagenAIInk
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * Dua Warm top-bar pieces shared by the chat header and the Agent home bar:
 * the name pill. Circle buttons are [DuaIconButton] (44dp `surface-card` circle with a
 * hairline inside a 48dp tap target, green when `primary`).
 */

/**
 * The name pill: 44dp tall inside a 48dp tap target (tappable only when [onClick] is set).
 * [fillWidth] stretches it to its parent, for the sidebar's Search pill.
 */
@Composable
fun DuaTitlePill(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    fillWidth: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    val palette = teamilyPalette()
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(role = Role.Button, onClickLabel = onClickLabel, onClick = onClick)
                } else Modifier,
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Surface(
            modifier = Modifier.height(44.dp).then(if (fillWidth) Modifier.fillMaxWidth() else Modifier),
            shape = CircleShape,
            color = palette.bgSurface,
            border = BorderStroke(1.dp, palette.chromeEdge),
        ) {
            Row(
                modifier = Modifier.padding(start = if (fillWidth) 16.dp else 10.dp, end = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = content,
            )
        }
    }
}

/**
 * Dua Warm sub-screen top bar (canvas `SettingsSubScreen`): a Back circle on the
 * left, the title centred, an optional [action] on the right. One bar for every
 * screen pushed from Settings, replacing the Material `TopAppBar`.
 */
@Composable
fun DuaSubScreenTopBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    backTestTag: String? = null,
    /** What TalkBack reads and a test finds on the Back circle. */
    backContentDescription: String = stringResource(R.string.back),
    /** The glyph in the left circle: Back by default, Close (X) for a screen that is dismissed. */
    backIcon: ImageVector = Icons.AutoMirrored.Filled.ArrowBack,
    action: (@Composable BoxScope.() -> Unit)? = null,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        DuaIconButton(
            onClick = onBack,
            contentDescription = backContentDescription,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .then(if (backTestTag != null) Modifier.testTag(backTestTag) else Modifier),
        ) {
            Icon(backIcon, contentDescription = null, modifier = Modifier.size(24.dp))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 240.dp),
        )
        action?.invoke(this)
    }
}

/**
 * Scroll-driven collapsing state for tab screen headers (Agents, Space).
 *
 * At rest (`collapseOffsetPx == 0`), the top bar shows only its action buttons and
 * the large title sits below it above the sheet. Scrolling up collapses the large
 * title first and moves the title into the top bar; scrolling back to the top
 * expands the large title again before pull-to-refresh triggers.
 */
@Stable
class DuaCollapsingHeaderState {
    var maxCollapsePx by mutableFloatStateOf(0f)
        private set
    var collapseOffsetPx by mutableFloatStateOf(0f)
        private set

    val collapseFraction: Float
        get() = if (maxCollapsePx <= 0f) 0f else (collapseOffsetPx / maxCollapsePx).coerceIn(0f, 1f)

    /** True once the large title has mostly scrolled away and the top-bar title should take over. */
    val showCollapsedTitle: Boolean
        get() = maxCollapsePx > 0f && collapseFraction >= 0.6f

    val expandedAlpha: Float
        get() = (1f - (collapseFraction / 0.7f)).coerceIn(0f, 1f)

    internal fun updateMaxCollapsePx(heightPx: Float) {
        if (heightPx != maxCollapsePx) {
            maxCollapsePx = heightPx
            if (collapseOffsetPx > heightPx) {
                collapseOffsetPx = heightPx
            }
        }
    }

    fun reset() {
        collapseOffsetPx = 0f
    }

    val nestedScrollConnection: NestedScrollConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (available.y < 0f && maxCollapsePx > 0f) {
                val prev = collapseOffsetPx
                val next = (prev - available.y).coerceIn(0f, maxCollapsePx)
                val consumedY = prev - next
                if (consumedY != 0f) {
                    collapseOffsetPx = next
                    return Offset(0f, consumedY)
                }
            }
            return Offset.Zero
        }

        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            if (available.y > 0f && maxCollapsePx > 0f) {
                val prev = collapseOffsetPx
                val next = (prev - available.y).coerceIn(0f, maxCollapsePx)
                val consumedY = prev - next
                if (consumedY != 0f) {
                    collapseOffsetPx = next
                    return Offset(0f, consumedY)
                }
            }
            return Offset.Zero
        }
    }
}

@Composable
fun rememberDuaCollapsingHeaderState(): DuaCollapsingHeaderState = remember {
    DuaCollapsingHeaderState()
}

/**
 * Top bar for collapsing tab screens: action buttons stay pinned on the left and
 * right, while [title] is hidden at rest and appears in the bar only when [state]
 * is collapsed.
 */
@Composable
fun DuaCollapsingTopBar(
    title: String,
    state: DuaCollapsingHeaderState,
    modifier: Modifier = Modifier,
    leftActions: (@Composable RowScope.() -> Unit)? = null,
    rightActions: @Composable RowScope.() -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = spacing.homeGutter, end = spacing.homeGutter, top = spacing.md, bottom = spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        if (leftActions != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                content = leftActions,
            )
        }
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = if (leftActions != null) Alignment.Center else Alignment.CenterStart,
        ) {
            if (state.showCollapsedTitle) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() },
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            content = rightActions,
        )
    }
}

/**
 * Large title slot placed below [DuaCollapsingTopBar] above the scrolling sheet.
 * Shrinks and slides up as [state] collapses.
 */
@Composable
fun DuaCollapsingLargeTitle(
    title: String,
    state: DuaCollapsingHeaderState,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clipToBounds()
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                state.updateMaxCollapsePx(placeable.height.toFloat())
                val visibleHeight = (placeable.height - state.collapseOffsetPx.roundToInt()).coerceAtLeast(0)
                layout(placeable.width, visibleHeight) {
                    placeable.placeRelative(0, -state.collapseOffsetPx.roundToInt())
                }
            }
            .graphicsLayer { alpha = state.expandedAlpha },
    ) {
        Text(
            text = title,
            style = DuaGenAITextStyles.screenTitle,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = spacing.homeGutter, end = spacing.homeGutter, top = spacing.xs, bottom = spacing.md)
                .then(
                    if (state.showCollapsedTitle) {
                        Modifier.clearAndSetSemantics {}
                    } else {
                        Modifier.semantics { heading() }
                    },
                ),
        )
    }
}

/**
 * The glass menu circle that opens the Sidebar, at the start of a dock tab's
 * top bar (Dua-Duet `HomeScreen` and `TasksScreen`).
 */
@Composable
fun DuaMenuCircle(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val palette = teamilyPalette()
    val sizes = LocalDuaGenAISizes.current
    val menuCd = stringResource(R.string.home_open_menu_cd)
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = palette.bgGlass,
        border = BorderStroke(sizes.strokeThin, palette.border),
        shadowElevation = sizes.topBarMenuShadow,
        modifier = modifier
            .size(sizes.touchTarget)
            .semantics { contentDescription = menuCd },
    ) {
        Box(contentAlignment = Alignment.Center) {
            DuaSidebarMenuGlyph(tint = palette.textPrimary, modifier = Modifier.size(sizes.iconBase))
        }
    }
}

/** The glass capsule at the end of a dock tab's top bar; holds [DuaTopBarCapsuleButton]s. */
@Composable
fun DuaTopBarCapsule(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    val palette = teamilyPalette()
    val sizes = LocalDuaGenAISizes.current
    Surface(
        shape = CircleShape,
        color = palette.bgGlass,
        border = BorderStroke(sizes.strokeThin, palette.border),
        shadowElevation = sizes.chromeShadow,
        modifier = modifier.heightIn(min = sizes.touchTarget),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = LocalDuaGenAISpacing.current.xxs),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

/** One 48dp circular tap target inside the top bar's right capsule. */
@Composable
fun DuaTopBarCapsuleButton(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .size(LocalDuaGenAISizes.current.touchTarget)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/** The owner's initial on the Mint tile, the profile button in a top bar capsule. */
@Composable
fun DuaProfileMonogram(userName: String, modifier: Modifier = Modifier) {
    val palette = teamilyPalette()
    val sizes = LocalDuaGenAISizes.current
    Box(
        modifier = modifier
            .size(sizes.topBarAvatar)
            .clip(CircleShape)
            .background(DuagenAITileMint)
            .border(sizes.strokeThin, palette.border, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = Monogram.initial(userName) ?: stringResource(R.string.dua_home_avatar_fallback),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = DuagenAIInk,
        )
    }
}

/** Two-line sidebar glyph matching `Main.dc.html` (`M4 8h16M4 15h10`). */
@Composable
private fun DuaSidebarMenuGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val strokeWidth = TeamilyStroke.icon.toPx()
        val left = size.width * (4f / 24f)
        val topRight = size.width * (20f / 24f)
        val bottomRight = size.width * (14f / 24f)
        val y1 = size.height * (8f / 24f)
        val y2 = size.height * (15f / 24f)
        drawLine(tint, Offset(left, y1), Offset(topRight, y1), strokeWidth, StrokeCap.Round)
        drawLine(tint, Offset(left, y2), Offset(bottomRight, y2), strokeWidth, StrokeCap.Round)
    }
}
