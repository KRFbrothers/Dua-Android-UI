package ai.duagenai.design.core.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.TeamilyPalette
import ai.duagenai.design.core.designsystem.TeamilyStroke
import ai.duagenai.design.core.designsystem.frostedChromeShadow
import ai.duagenai.design.core.designsystem.frostedGlass
import ai.duagenai.design.core.designsystem.teamilyPalette
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/*
 * Dua Warm top-bar pieces shared by the chat header and the Agent home bar:
 * the name pill. Circle buttons are [DuaIconButton] (a 48dp glass circle, green when
 * `primary`).
 */

/**
 * The name pill: 46dp tall inside a 48dp tap target (tappable only when [onClick] is set).
 * [fillWidth] stretches it to its parent, for the sidebar's Search pill.
 * [isHeading] marks a non-interactive pill (`onClick == null`) as a TalkBack heading, matching [DuaSubScreenTopBar].
 */
@Composable
fun DuaTitlePill(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    fillWidth: Boolean = false,
    isHeading: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    val palette = teamilyPalette()
    Box(
        modifier =
            modifier
                .heightIn(min = 48.dp)
                .clip(CircleShape)
                .then(
                    if (onClick != null) {
                        Modifier.clickable(role = Role.Button, onClickLabel = onClickLabel, onClick = onClick)
                    } else if (isHeading) {
                        Modifier.semantics(mergeDescendants = true) { heading() }
                    } else {
                        Modifier
                    },
                ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Surface(
            modifier =
                Modifier
                    .heightIn(min = 46.dp)
                    .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier),
            shape = CircleShape,
            color = palette.bgSurface,
            border = BorderStroke(1.dp, palette.border),
        ) {
            Row(
                modifier =
                    Modifier.padding(
                        start = if (fillWidth) 16.dp else 8.dp,
                        end = 16.dp,
                        top = 6.dp,
                        bottom = 6.dp,
                    ),
                verticalAlignment = Alignment.CenterVertically,
                content = content,
            )
        }
    }
}

/**
 * The design's inner-screen top bar: a Back circle, the 20sp title beside it, and an
 * optional [action] at the end. One bar for every screen that is not a dock tab.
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
    backIcon: ImageVector = DuaIcons.ArrowLeft,
    titleTestTag: String? = null,
    action: (@Composable BoxScope.() -> Unit)? = null,
) {
    val spacing = LocalDuaGenAISpacing.current
    val titleInset = LocalDuaGenAISizes.current.touchTarget + spacing.s12
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = spacing.lg, vertical = spacing.smd),
        contentAlignment = Alignment.CenterStart,
    ) {
        DuaIconButton(
            onClick = onBack,
            contentDescription = backContentDescription,
            modifier =
                Modifier
                    .align(Alignment.CenterStart)
                    .then(if (backTestTag != null) Modifier.testTag(backTestTag) else Modifier),
        ) {
            Icon(
                backIcon,
                contentDescription = null,
                modifier = Modifier.size(LocalDuaGenAISizes.current.iconLg),
            )
        }
        Text(
            text = title,
            style = DuaGenAITextStyles.innerTitle,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier =
                Modifier
                    .padding(start = titleInset, end = if (action != null) titleInset else spacing.xxxs)
                    .semantics { heading() }
                    .then(if (titleTestTag != null) Modifier.testTag(titleTestTag) else Modifier),
        )
        action?.invoke(this)
    }
}

/**
 * Whether a task waits for the owner (Queued, Failed or Timed out). The Everything Hub opens from the
 * Sidebar, so the dot is on the menu circle that opens it and on the Sidebar's Everything row.
 */
val LocalTasksAttention = compositionLocalOf { false }

/** The 9dp dot with its 2dp ring that says something is waiting. */
@Composable
fun DuaAttentionDot(modifier: Modifier = Modifier) {
    val palette = teamilyPalette()
    Spacer(modifier.size(AttentionDotSize).drawBehind { attentionDot(palette, center) })
}

private val AttentionDotSize = 13.dp

private fun DrawScope.attentionDot(
    palette: TeamilyPalette,
    center: Offset,
) {
    val radius = AttentionDotSize.toPx() / 2
    drawCircle(palette.notificationOutline, radius, center)
    drawCircle(palette.notificationDot, radius - 2.dp.toPx(), center)
}

/**
 * The glass menu circle that opens the Sidebar, at the start of a dock tab's
 * top bar. The design draws three lines on Dua home and two on the other tabs
 * ([twoLines]). While a task waits for the owner it has a dot on its edge.
 */
@Composable
fun DuaMenuCircle(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    twoLines: Boolean = false,
) {
    val palette = teamilyPalette()
    val sizes = LocalDuaGenAISizes.current
    val needsOwner = LocalTasksAttention.current
    val openMenu = stringResource(R.string.home_open_menu_cd)
    val menuCd = if (needsOwner) stringResource(R.string.needs_you_cd, openMenu) else openMenu
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Color.Transparent,
        shadowElevation = 0.dp,
        modifier =
            modifier
                .drawWithContent {
                    drawContent()
                    if (needsOwner) {
                        val inset = AttentionDotSize.toPx() / 2
                        attentionDot(palette, Offset(size.width - inset, inset))
                    }
                }.frostedChromeShadow(CircleShape)
                .frostedGlass(CircleShape)
                .size(sizes.touchTarget)
                .semantics { contentDescription = menuCd },
    ) {
        Box(contentAlignment = Alignment.Center) {
            DuaSidebarMenuGlyph(
                tint = palette.textPrimary,
                twoLines = twoLines,
                modifier = Modifier.size(sizes.iconBase),
            )
        }
    }
}

/** The glass capsule at the end of a dock tab's top bar; holds [DuaTopBarCapsuleButton]s. */
@Composable
fun DuaTopBarCapsule(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val sizes = LocalDuaGenAISizes.current
    Surface(
        shape = CircleShape,
        color = Color.Transparent,
        shadowElevation = 0.dp,
        modifier =
            modifier
                .frostedChromeShadow(CircleShape)
                .frostedGlass(CircleShape)
                .heightIn(min = sizes.touchTarget),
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
        modifier =
            modifier
                .size(LocalDuaGenAISizes.current.touchTarget)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/** The owner's initial on `accentSoft` inside the top bar capsule (matches `.monogram` in prototype). */
@Composable
fun DuaProfileMonogram(
    userName: String,
    modifier: Modifier = Modifier,
) {
    val palette = teamilyPalette()
    Box(
        modifier =
            modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(palette.accentSoft),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = Monogram.initial(userName) ?: stringResource(R.string.dua_home_avatar_fallback),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = palette.textPrimary,
        )
    }
}

/** Sidebar menu glyph: `M4 7h16 M4 12h16 M4 17h10`, or `M4 8h16 M4 15h10` with [twoLines]. */
@Composable
private fun DuaSidebarMenuGlyph(
    tint: Color,
    twoLines: Boolean,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier) {
        val strokeWidth = TeamilyStroke.icon.toPx()
        val left = size.width * (4f / 24f)
        val rightFull = size.width * (20f / 24f)
        val rightShort = size.width * (14f / 24f)
        if (twoLines) {
            val top = size.height * (8f / 24f)
            val bottom = size.height * (15f / 24f)
            drawLine(tint, Offset(left, top), Offset(rightFull, top), strokeWidth, StrokeCap.Round)
            drawLine(tint, Offset(left, bottom), Offset(rightShort, bottom), strokeWidth, StrokeCap.Round)
            return@Canvas
        }
        val y1 = size.height * (7f / 24f)
        val y2 = size.height * (12f / 24f)
        val y3 = size.height * (17f / 24f)
        drawLine(tint, Offset(left, y1), Offset(rightFull, y1), strokeWidth, StrokeCap.Round)
        drawLine(tint, Offset(left, y2), Offset(rightFull, y2), strokeWidth, StrokeCap.Round)
        drawLine(tint, Offset(left, y3), Offset(rightShort, y3), strokeWidth, StrokeCap.Round)
    }
}

/** How far a page fades out under its top row; at rest its first line starts below that. */
private val TopRowFade = 8.dp

/** Softens the edge where a page scrolls away under a solid top row, with no visible band. */
internal fun Modifier.fadeUnderTopRow(canvas: Color): Modifier =
    drawWithContent {
        drawContent()
        val height = TopRowFade.toPx()
        drawRect(
            brush = Brush.verticalGradient(listOf(canvas, canvas.copy(alpha = 0f)), startY = 0f, endY = height),
            size = Size(size.width, height),
        )
    }
