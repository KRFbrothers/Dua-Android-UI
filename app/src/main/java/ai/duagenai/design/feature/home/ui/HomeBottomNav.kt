package ai.duagenai.design.feature.home.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.frostedChromeShadow
import ai.duagenai.design.core.designsystem.frostedGlass
import ai.duagenai.design.core.designsystem.rememberReduceMotion
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.designsystem.teamilyPressScale
import ai.duagenai.design.core.model.HomeTab
import ai.duagenai.design.core.ui.DuaAttentionDot
import ai.duagenai.design.core.ui.rememberDuaHaptics
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** Test tag of the dock button for [tab] (Dua-Duet tags its dock tabs the same way). */
internal fun homeDockTag(tab: HomeTab): String = "home_dock_${tab.name.lowercase()}"

/**
 * The floating bottom dock, shaped as Dua-Duet `DuaBottomNavigation` and laid
 * out as the owner decided on 28 Dec 2026: a 60dp frosted capsule with the
 * Chats, Agents chats and Space tabs, and Computers as its own 60dp circle
 * beside it; the Everything Hub opens from the Sidebar. The tabs
 * are icons only (owner decision 22 Dec 2026) and keep their names for TalkBack;
 * the selected tab has a filled glyph on a quiet `dockActive` pill with a soft hairline ring.
 *
 * Internal so the nav host can hand the SAME dock to the tab screens
 * (Agents, Memory, Artifacts) through their `bottomBar` slot.
 */
@Composable
internal fun HomeBottomNav(
    selected: HomeTab?,
    onSelect: (HomeTab) -> Unit,
    modifier: Modifier = Modifier,
    /**
     * Whether Space has unread updates. There is no real unread source yet, so
     * it defaults to false: no dot, and TalkBack says just "Space".
     * The dot sits on the glyph as an overlay, so hiding it changes no size.
     */
    hasUnreadSpace: Boolean = false,
) {
    val sizes = LocalDuaGenAISizes.current
    val spacing = LocalDuaGenAISpacing.current
    val palette = teamilyPalette()
    if (WindowInsets.ime.getBottom(LocalDensity.current) > 0) return

    val haptics = rememberDuaHaptics()
    // Soft oat hairline instead of harsh borderStrong so the active pill blends with frosted glass.
    val selectedRing = Modifier.border(sizes.strokeThin, palette.border, CircleShape)
    Row(
        // One tab list for TalkBack: the three tabs in the pill and the Computers circle.
        modifier =
            modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = spacing.homeGutter, end = spacing.homeGutter, top = spacing.sm, bottom = spacing.s12)
                .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(spacing.smd),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = CircleShape,
            color = Color.Transparent,
            shadowElevation = 0.dp,
            modifier =
                Modifier
                    .weight(1f)
                    .height(sizes.dockHeight)
                    .frostedChromeShadow(CircleShape)
                    .frostedGlass(CircleShape),
        ) {
            Row(
                // Concentric 6dp inset inside the outer pill so the active capsule shares its curve.
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                for (tab in listOf(HomeTab.Dua, HomeTab.Chats, HomeTab.Space)) {
                    val active = tab == selected
                    val tabLabel = stringResource(tab.labelRes)
                    val showDot = tab == HomeTab.Space && hasUnreadSpace
                    val cd = if (showDot) stringResource(R.string.home_tab_space_updates, tabLabel) else tabLabel
                    val interaction = remember { MutableInteractionSource() }
                    Box(
                        modifier =
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .teamilyPressScale(interaction, rememberReduceMotion())
                                .clip(CircleShape)
                                .background(if (active) palette.dockActive else Color.Transparent)
                                .then(if (active) selectedRing else Modifier)
                                .clickable(interactionSource = interaction, indication = LocalIndication.current) {
                                    haptics.segmentTick()
                                    onSelect(tab)
                                }.testTag(homeDockTag(tab))
                                .semantics {
                                    role = Role.Tab
                                    this.selected = active
                                    contentDescription = cd
                                },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box {
                            DockGlyph(
                                tab = tab,
                                active = active,
                                tint = if (active) palette.accentText else palette.textSecondary,
                            )
                            if (showDot) {
                                DuaAttentionDot(
                                    Modifier
                                        .align(Alignment.TopEnd)
                                        .testTag(homeDockTag(tab) + "_dot")
                                        .offset(x = spacing.xs, y = -spacing.xs),
                                )
                            }
                        }
                    }
                }
            }
        }

        val computersActive = selected == HomeTab.Computers
        val computersLabel = stringResource(HomeTab.Computers.labelRes)
        val computersInteraction = remember { MutableInteractionSource() }
        // A Box, not Surface(onClick): Surface would stamp Role.Button on the
        // node, and Computers is one of the dock's tabs.
        Box(
            modifier =
                Modifier
                    .size(sizes.dockHeight)
                    .teamilyPressScale(computersInteraction, rememberReduceMotion())
                    .frostedChromeShadow(CircleShape)
                    .clip(CircleShape)
                    .then(
                        if (computersActive) {
                            Modifier.background(palette.dockActive).then(selectedRing)
                        } else {
                            Modifier.frostedGlass(CircleShape)
                        },
                    ).clickable(interactionSource = computersInteraction, indication = LocalIndication.current) {
                        haptics.segmentTick()
                        onSelect(HomeTab.Computers)
                    }.testTag(homeDockTag(HomeTab.Computers))
                    .semantics {
                        role = Role.Tab
                        this.selected = computersActive
                        contentDescription = computersLabel
                    },
            contentAlignment = Alignment.Center,
        ) {
            DockGlyph(
                tab = HomeTab.Computers,
                active = computersActive,
                tint = if (computersActive) palette.accentText else palette.textSecondary,
            )
        }
    }
}

/** The dock folded into one circle with the Chats glyph, while older messages are read; a tap opens the dock again. */
@Composable
internal fun HomeDockFolded(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val haptics = rememberDuaHaptics()
    val openCd = stringResource(R.string.home_dock_open_cd)
    Box(
        modifier =
            modifier
                .size(LocalDuaGenAISizes.current.dockHeight)
                .teamilyPressScale(interaction, rememberReduceMotion())
                .frostedChromeShadow(CircleShape)
                .clip(CircleShape)
                .frostedGlass(CircleShape)
                .clickable(
                    interactionSource = interaction,
                    indication = LocalIndication.current,
                    role = Role.Button,
                ) {
                    haptics.segmentTick()
                    onClick()
                }.testTag("home_dock_folded")
                .semantics { contentDescription = openCd },
        contentAlignment = Alignment.Center,
    ) {
        DockGlyph(tab = HomeTab.Dua, active = false, tint = teamilyPalette().textPrimary)
    }
}

/**
 * One 22dp dock glyph matching the `01_home_dua_mode_light/code.html` SVG paths:
 * smooth chat bubble (Chats), overlapping rounded speech bubbles (Agents chats), 3 stacked layers (Space)
 * and a computer screen (Computers). The [active] glyph is filled.
 */
@Composable
private fun DockGlyph(
    tab: HomeTab,
    active: Boolean,
    tint: Color,
) {
    val iconSize = LocalDuaGenAISizes.current.iconLg
    val mod = Modifier.size(iconSize)
    when (tab) {
        HomeTab.Dua -> PrototypeChatBubbleGlyph(tint = tint, filled = active, modifier = mod)
        HomeTab.Space -> PrototypeLayersGlyph(tint = tint, filled = active, modifier = mod)
        HomeTab.Chats -> PrototypeDoubleChatGlyph(tint = tint, filled = active, modifier = mod)
        HomeTab.Computers -> PrototypeMonitorGlyph(tint = tint, filled = active, modifier = mod)
        HomeTab.Managed -> PrototypeAgentsGlyph(tint = tint, modifier = mod)
    }
}

@Composable
internal fun PrototypeAgentsGlyph(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        val stroke =
            androidx.compose.ui.graphics.drawscope.Stroke(
                width = 1.75f * sx,
                cap = androidx.compose.ui.graphics.StrokeCap.Round,
                join = androidx.compose.ui.graphics.StrokeJoin.Round,
            )
        drawRoundRect(
            color = tint,
            topLeft =
                androidx.compose.ui.geometry
                    .Offset(5f * sx, 8f * sy),
            size =
                androidx.compose.ui.geometry
                    .Size(14f * sx, 11f * sy),
            cornerRadius =
                androidx.compose.ui.geometry
                    .CornerRadius(3f * sx, 3f * sy),
            style = stroke,
        )
        drawLine(
            color = tint,
            start =
                androidx.compose.ui.geometry
                    .Offset(12f * sx, 4f * sy),
            end =
                androidx.compose.ui.geometry
                    .Offset(12f * sx, 8f * sy),
            strokeWidth = 1.75f * sx,
            cap = androidx.compose.ui.graphics.StrokeCap.Round,
        )
        drawCircle(
            tint,
            radius = 1.2f * sx,
            center =
                androidx.compose.ui.geometry
                    .Offset(12f * sx, 3.5f * sy),
        )
        drawCircle(
            tint,
            radius = 1.1f * sx,
            center =
                androidx.compose.ui.geometry
                    .Offset(9.5f * sx, 13.5f * sy),
        )
        drawCircle(
            tint,
            radius = 1.1f * sx,
            center =
                androidx.compose.ui.geometry
                    .Offset(14.5f * sx, 13.5f * sy),
        )
    }
}

@Composable
private fun PrototypeChatBubbleGlyph(
    tint: Color,
    filled: Boolean,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        val path =
            androidx.compose.ui.graphics.Path().apply {
                moveTo(12f * sx, 3f * sy)
                cubicTo(7.03f * sx, 3f * sy, 3f * sx, 6.69f * sy, 3f * sx, 11.25f * sy)
                cubicTo(3f * sx, 13.27f * sy, 3.79f * sx, 15.12f * sy, 5.1f * sx, 16.55f * sy)
                cubicTo(4.84f * sx, 17.93f * sy, 4.21f * sx, 19.21f * sy, 3.53f * sx, 20.03f * sy)
                cubicTo(3.36f * sx, 20.23f * sy, 3.51f * sx, 20.53f * sy, 3.77f * sx, 20.5f * sy)
                cubicTo(5.55f * sx, 20.31f * sy, 7.2f * sx, 19.64f * sy, 8.46f * sx, 18.86f * sy)
                cubicTo(9.57f * sx, 19.24f * sy, 10.76f * sx, 19.45f * sy, 12f * sx, 19.45f * sy)
                cubicTo(16.97f * sx, 19.45f * sy, 21f * sx, 15.76f * sy, 21f * sx, 11.25f * sy)
                cubicTo(21f * sx, 6.69f * sy, 16.97f * sx, 3f * sy, 12f * sx, 3f * sy)
                close()
            }
        if (filled) {
            drawPath(path = path, color = tint)
        } else {
            drawPath(
                path = path,
                color = tint,
                style =
                    androidx.compose.ui.graphics.drawscope.Stroke(
                        width = 1.75f * sx,
                        cap = androidx.compose.ui.graphics.StrokeCap.Round,
                        join = androidx.compose.ui.graphics.StrokeJoin.Round,
                    ),
            )
        }
    }
}

/** A computer screen on its stand, the shape of [ai.duagenai.design.core.ui.DuaIcons.Monitor]. */
@Composable
private fun PrototypeMonitorGlyph(
    tint: Color,
    filled: Boolean,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier) {
        val unit = size.width / 24f
        val stroke = Stroke(width = 1.75f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val stand =
            Path().apply {
                moveTo(8f * unit, 21f * unit)
                lineTo(16f * unit, 21f * unit)
                moveTo(12f * unit, 17f * unit)
                lineTo(12f * unit, 21f * unit)
            }
        val topLeft = Offset(2f * unit, 3f * unit)
        val screen = Size(20f * unit, 14f * unit)
        val corner = CornerRadius(2f * unit)
        if (filled) drawRoundRect(tint, topLeft, screen, corner)
        drawRoundRect(tint, topLeft, screen, corner, style = stroke)
        drawPath(stand, color = tint, style = stroke)
    }
}

@Composable
private fun PrototypeLayersGlyph(
    tint: Color,
    filled: Boolean,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        val stroke =
            androidx.compose.ui.graphics.drawscope.Stroke(
                width = 1.75f * sx,
                cap = androidx.compose.ui.graphics.StrokeCap.Round,
                join = androidx.compose.ui.graphics.StrokeJoin.Round,
            )
        val top =
            androidx.compose.ui.graphics.Path().apply {
                moveTo(12f * sx, 3f * sy)
                lineTo(21f * sx, 7.5f * sy)
                lineTo(12f * sx, 12f * sy)
                lineTo(3f * sx, 7.5f * sy)
                close()
            }
        val mid =
            androidx.compose.ui.graphics.Path().apply {
                moveTo(3f * sx, 12f * sy)
                lineTo(12f * sx, 16.5f * sy)
                lineTo(21f * sx, 12f * sy)
            }
        val bot =
            androidx.compose.ui.graphics.Path().apply {
                moveTo(3f * sx, 16.5f * sy)
                lineTo(12f * sx, 21f * sy)
                lineTo(21f * sx, 16.5f * sy)
            }
        if (filled) drawPath(top, color = tint)
        drawPath(top, color = tint, style = stroke)
        drawPath(mid, color = tint, style = stroke)
        drawPath(bot, color = tint, style = stroke)
    }
}

@Composable
internal fun PrototypeDoubleChatGlyph(
    tint: Color,
    filled: Boolean,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        val stroke =
            androidx.compose.ui.graphics.drawscope.Stroke(
                width = 1.75f * sx,
                cap = androidx.compose.ui.graphics.StrokeCap.Round,
                join = androidx.compose.ui.graphics.StrokeJoin.Round,
            )
        val back =
            androidx.compose.ui.graphics.Path().apply {
                moveTo(10.2f * sx, 8.2f * sy)
                cubicTo(10.2f * sx, 5.4f * sy, 12.6f * sx, 3.2f * sy, 15.6f * sx, 3.2f * sy)
                cubicTo(18.6f * sx, 3.2f * sy, 21f * sx, 5.4f * sy, 21f * sx, 8.2f * sy)
                cubicTo(21f * sx, 9.6f * sy, 20.4f * sx, 10.8f * sy, 19.4f * sx, 11.7f * sy)
                lineTo(20.1f * sx, 13.6f * sy)
                lineTo(17.9f * sx, 12.9f * sy)
                cubicTo(17.2f * sx, 13.1f * sy, 16.4f * sx, 13.2f * sy, 15.6f * sx, 13.2f * sy)
            }
        val front =
            androidx.compose.ui.graphics.Path().apply {
                moveTo(9.5f * sx, 8.5f * sy)
                cubicTo(5.9f * sx, 8.5f * sy, 3f * sx, 11.1f * sy, 3f * sx, 14.3f * sy)
                cubicTo(3f * sx, 15.9f * sy, 3.7f * sx, 17.3f * sy, 4.8f * sx, 18.3f * sy)
                lineTo(4f * sx, 20.8f * sy)
                lineTo(6.8f * sx, 19.9f * sy)
                cubicTo(7.6f * sx, 20.1f * sy, 8.5f * sx, 20.2f * sy, 9.5f * sx, 20.2f * sy)
                cubicTo(13.1f * sx, 20.2f * sy, 16f * sx, 17.6f * sy, 16f * sx, 14.3f * sy)
                cubicTo(16f * sx, 11.1f * sy, 13.1f * sx, 8.5f * sy, 9.5f * sx, 8.5f * sy)
                close()
            }
        drawPath(back, color = tint, style = stroke)
        if (filled) drawPath(front, color = tint)
        drawPath(front, color = tint, style = stroke)
    }
}
