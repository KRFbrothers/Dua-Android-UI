package ai.duagenai.design.screens

import ai.duagenai.design.core.ui.DuaAlertDialog
import ai.duagenai.design.core.ui.DuaDivider
import ai.duagenai.design.core.ui.DuaFeatures
import ai.duagenai.design.core.ui.DuaTextField
import ai.duagenai.design.data.AgentInstructionItem
import ai.duagenai.design.data.AgentTriggerItem
import ai.duagenai.design.data.ConversationItem
import ai.duagenai.design.data.OFFICIAL_AGENT_ID
import ai.duagenai.design.data.SkillItem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import ai.duagenai.design.duaavatar.AvatarEditorScreen
import ai.duagenai.design.duaavatar.agentShapeKey
import ai.duagenai.design.duaavatar.toAgentAvatar
import ai.duagenai.design.core.ui.ComposerChatInfoSheet
import ai.duagenai.design.core.ui.replyLanguageOptions
import ai.duagenai.design.core.ui.DuaAvatar
import ai.duagenai.design.core.ui.DuaCard
import ai.duagenai.design.core.ui.DuaSegmentedControl
import ai.duagenai.design.core.ui.DuaSegment
import ai.duagenai.design.core.ui.DuaTitlePill
import ai.duagenai.design.data.AgentLook
import ai.duagenai.design.core.ui.DuaBadgedAvatar
import ai.duagenai.design.core.ui.DuaIconButton
import ai.duagenai.design.core.ui.rememberDuaHaptics
import ai.duagenai.design.core.ui.rememberUrlOpener
import ai.duagenai.design.core.ui.DuaChip
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.data.ArtifactItem
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.material3.Text
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.rememberCoroutineScope
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import kotlinx.coroutines.launch
import ai.duagenai.design.duaavatar.DuaMark
import ai.duagenai.design.R
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.unit.sp
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.TeamilyLightPalette
import ai.duagenai.design.core.designsystem.TeamilyMarks
import ai.duagenai.design.core.designsystem.TeamilyPalette
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.ui.minTouchTarget
import ai.duagenai.design.core.ui.touchTarget48
import ai.duagenai.design.core.ui.DuaSearchField
import ai.duagenai.design.core.ui.DuaSwitch
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaButtonVariant
import androidx.compose.ui.text.input.KeyboardCapitalization

/* ============================================================================
 *  Dua AI — profile & workspace (approved SVG set 01 … 13)
 *
 *  Thirteen frames, nine destinations:
 *      01 / 02 / 04 / 05  DuaAgentProfileScreen    one scrolling list; Skills and
 *                                                   Connectors expand in place
 *      03                 DuaAgentProfileScreen    ⋯ opens the more-sheet
 *                                                   (Share · Clear Chat History)
 *      06                 DuaAgentConnectAppScreen
 *      07                 DuaAgentWorkspaceScreen  Manage: Overview · Live Sites ·
 *                                                   Mail · Artifacts · Agent API
 *      08 … 12            Overview / Artifacts / Agent API / Live Sites / Mail
 *      13                 DuaAgentNewGroupScreen
 *
 *  Every size, offset and colour is the approved SVG's value (390-wide frame,
 *  content y measured from below the status bar). Shared colours come from
 *  TeamilyPalette; the ones the palette has no slot for (icon-well accents,
 *  switch track / thumb, scrim, sheet handle) are listed once in [AgentColors].
 *  Overview's agent id / public URL have no source yet, so they read
 *  "Agent ID: Not set" / "Public URL: Not set" instead of raw placeholders.
 * ==========================================================================*/

// ---------------------------------------------------------------------------
// Colours
// ---------------------------------------------------------------------------

/** The SVG set's colour roles. Built from [TeamilyPalette] wherever it has the value. */
data class AgentColors(
    val ink: Color, val ink2: Color, val dim: Color, val border: Color, val chrome: Color,
    val recessed: Color, val topbar: Color, val body: Color, val hairline: Color,
    val atmosphereDeep: Color, val atmosphereStop: Float,
    val plusFill: Color, val plusIcon: Color, val primaryInk: Color, val dangerInk: Color,
    val aiFill: Color, val aiInk: Color,
    val well: Color, val wellInk: Color, val wellConnectors: Color, val wellConnectorsInk: Color,
    val wellMute: Color, val wellMuteInk: Color, val wellPin: Color, val wellPinInk: Color,
    val scrim: Color, val sheet: Color,
    val button: Color, val buttonInk: Color, val tabIdle: Color, val tabActive: Color,
    val tabUnderline: Color, val focusRing: Color, val dashed: Color, val emptyIconBg: Color,
    val handle: Color, val navSelected: Color, val navSelectedInk: Color, val surface: Color,
    val notionMark: Color, val isDark: Boolean,
    /** The agent badge on an avatar (theme accent; mint in dark) and its glyph ink. */
    val badge: Color, val badgeInk: Color,
)

fun agentColors(p: TeamilyPalette, dark: Boolean): AgentColors = AgentColors(
    ink = p.textPrimary, ink2 = p.textSecondary,
    dim = if (dark) TeamilyMarks.dimDark else p.textSecondary,
    border = p.border, chrome = p.chromeFill, recessed = p.surfaceRecessed,
    topbar = p.topbarBg, body = p.bgElevated,
    hairline = if (dark) TeamilyMarks.hairlineDark else p.border,
    atmosphereDeep = p.atmosphereDeep, atmosphereStop = if (dark) 0.48f else 0.52f,
    plusFill = p.plusFill, plusIcon = p.plusIcon, primaryInk = p.primaryInk, dangerInk = p.dangerInk,
    aiFill = if (dark) TeamilyMarks.aiFillDark else p.primarySoft, aiInk = p.primaryInk,
    well = if (dark) p.navSelected else p.chromeFill,
    wellInk = if (dark) p.primaryInk else p.accent,
    wellConnectors = if (dark) TeamilyMarks.wellConnectorsDark else TeamilyMarks.wellConnectorsLight,
    wellConnectorsInk = if (dark) TeamilyMarks.wellConnectorsInkDark else TeamilyMarks.wellConnectorsInkLight,
    wellMute = if (dark) TeamilyMarks.wellMuteDark else TeamilyMarks.wellMuteLight,
    wellMuteInk = if (dark) TeamilyMarks.wellMuteInkDark else TeamilyMarks.wellMuteInkLight,
    wellPin = if (dark) TeamilyMarks.wellPinDark else TeamilyMarks.wellPinLight,
    wellPinInk = if (dark) TeamilyMarks.wellPinInkDark else TeamilyMarks.wellPinInkLight,
    scrim = if (dark) TeamilyMarks.scrimDark else TeamilyMarks.scrimLight,
    sheet = p.topbarBg, button = p.accent, buttonInk = TeamilyMarks.paper,
    tabIdle = p.textSecondary, tabActive = p.textPrimary, tabUnderline = if (dark) p.logoMint else p.accent,
    focusRing = if (dark) p.accentHover else p.accent,
    dashed = if (dark) TeamilyMarks.dashedDark else (p.borderStrong ?: TeamilyMarks.dashedLight),
    emptyIconBg = p.chromeFill,
    handle = if (dark) p.navSelected else (p.borderStrong ?: TeamilyMarks.dashedLight),
    navSelected = p.navSelected, navSelectedInk = p.navSelectedContent, surface = p.bgSurface,
    notionMark = if (dark) TeamilyMarks.paper else TeamilyMarks.ink, isDark = dark,
    badge = if (dark) p.logoMint else p.accent, badgeInk = p.accentContrast,
)

/** Follows the active theme the same way [teamilyPalette] does (dark palette = light ink). */
@Composable
private fun rememberAgentColors(): AgentColors {
    val p = teamilyPalette()
    return remember(p) { agentColors(p, dark = p.textPrimary.luminance() > 0.5f) }
}

// ---------------------------------------------------------------------------
// Type — Lato family from the theme, sizes / line heights from the SVGs
// ---------------------------------------------------------------------------

@Composable
private fun t(size: Int, line: Int, bold: Boolean = false): TextStyle {
    val fontFamily = MaterialTheme.typography.bodyLarge.fontFamily
    return remember(fontFamily, size, line, bold) {
        TextStyle(
            fontFamily = fontFamily,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            fontSize = size.sp,
            lineHeight = line.sp,
        )
    }
}

// ---------------------------------------------------------------------------
// Icons — the SVG set's 24-unit stroke glyphs (1.75 stroke, round caps / joins)
// ---------------------------------------------------------------------------

private class Part(val d: String, val filled: Boolean = false)

private fun circle(cx: Float, cy: Float, r: Float) =
    "M${cx - r} ${cy}a$r $r 0 1 0 ${2 * r} 0a$r $r 0 1 0 ${-2 * r} 0z"

private fun rrect(x: Float, y: Float, w: Float, h: Float, r: Float) =
    "M${x + r} ${y}h${w - 2 * r}a$r $r 0 0 1 $r ${r}v${h - 2 * r}a$r $r 0 0 1 ${-r} ${r}h${-(w - 2 * r)}a$r $r 0 0 1 ${-r} ${-r}v${-(h - 2 * r)}a$r $r 0 0 1 $r ${-r}z"

private val ICONS: Map<String, List<Part>> = mapOf(
    "back" to listOf(Part("M15 6l-6 6 6 6")),
    "close" to listOf(Part("M6 6l12 12M18 6L6 18")),
    "more" to listOf(Part(circle(6f, 12f, 1.4f), true), Part(circle(12f, 12f, 1.4f), true), Part(circle(18f, 12f, 1.4f), true)),
    "robot" to listOf(Part("M12 3.2v3.4"), Part(rrect(5f, 6.6f, 14f, 12.2f, 2.6f)), Part("M9.4 11.4v2.4M14.6 11.4v2.4M3.2 12.2v2.4M20.8 12.2v2.4")),
    "workspace" to listOf(
        Part(rrect(4f, 6.5f, 16f, 12.5f, 2.2f)),
        Part("M 9 6.5 V 4.5 a 1 1 0 0 1 1 -1 h 4 a 1 1 0 0 1 1 1 v 2"),
        Part("M 4 10.5 h 16"),
        Part("M 10 13.5 v 2.5 M 14 13.5 v 2.5"),
    ),
    "idcard" to listOf(Part(rrect(4f, 5.5f, 16f, 13f, 2.2f)), Part(circle(9.2f, 11.2f, 2.1f)), Part("M13.2 10.2h5.2M13.2 13.4h4.2")),
    "person_plus" to listOf(Part(circle(10f, 8.2f, 3f)), Part("M5.2 18c.4-3.2 2.4-4.8 4.8-4.8S14.4 14.8 14.8 18"), Part("M17.2 10.5v5M14.7 13h5")),
    "search" to listOf(Part(circle(11f, 11f, 6.2f)), Part("M20 20l-3.4-3.4")),
    "phone" to listOf(Part("M 8.2 4.8 h 2.2 l 1.2 3.2 -1.6 1.2 a 11 11 0 0 0 5.6 5.6 l 1.2 -1.6 3.2 1.2 v 2.2 c 0 .9 -.7 1.7 -1.6 1.8 -7.2 .6 -13.2 -5.4 -12.6 -12.6 .1 -.9 .9 -1.6 1.8 -1.6 z")),
    "chev_right" to listOf(Part("M10 6l6 6-6 6")),
    "chev_down" to listOf(Part("M6 9l6 6 6-6")),
    "chev_up" to listOf(Part("M6 15l6-6 6 6")),
    "translate" to listOf(Part("M4.5 6.5h10.5M9.75 6.5V5.2M7.2 6.5c.3 3.4 2.4 6.4 5.4 8"), Part("M12.8 9.2c-.8 2.2-2.4 4.2-4.6 5.6"), Part("M13.6 13.2h6.2M16.7 13.2l-3 6.3M16.7 13.2l3 6.3M14.6 17.4h4.2")),
    "channels" to listOf(Part(circle(12f, 16.6f, 1.5f)), Part("M 8.4 13.4 a 5.2 5.2 0 0 1 7.2 0 M 6.2 10.8 a 8.2 8.2 0 0 1 11.6 0 M 4.2 8.2 a 11 11 0 0 1 15.6 0")),
    "puzzle" to listOf(Part("M 8.2 4.8 h 2.6 c 0 1.5 1.2 2.4 2.4 2.4 S 15.6 6.3 15.6 4.8 h 2.2 A 1.6 1.6 0 0 1 19.4 6.4 v 2.4 c -1.5 0 -2.4 1.1 -2.4 2.3 s .9 2.3 2.4 2.3 v 2.4 a 1.6 1.6 0 0 1 -1.6 1.6 h -2.4 c 0 -1.5 -1.1 -2.4 -2.3 -2.4 s -2.3 .9 -2.3 2.4 H 8.2 A 1.6 1.6 0 0 1 6.6 17.4 v -2.2 c 1.5 0 2.4 -1.2 2.4 -2.4 S 8.1 10.4 6.6 10.4 V 8 A 1.6 1.6 0 0 1 8.2 6.4 z")),
    "link" to listOf(Part("M9.6 13.6l4.8-4.8"), Part("M 11.2 7.2 l 1.4 -1.4 a 3.2 3.2 0 0 1 4.5 4.5 L 15.7 11.7"), Part("M 12.8 16.8 l -1.4 1.4 a 3.2 3.2 0 0 1 -4.5 -4.5 L 8.3 12.3")),
    "bell" to listOf(Part("M 6.5 16.2 V 11 a 5.5 5.5 0 0 1 11 0 v 5.2 l 1.2 1.6 H 5.3 z"), Part("M 10 18.8 a 2 2 0 0 0 4 0")),
    "pin" to listOf(Part("M13.92 2.8l7.2 7.2-2.7 1.35-3.6 4.05v3.15L5.22 9.15h3.15l4.05-3.6z"), Part("M9.6 14.2l-6.3 6.3")),
    "share" to listOf(Part(circle(6.5f, 12f, 2.2f)), Part(circle(17f, 6.8f, 2.2f)), Part(circle(17f, 17.2f, 2.2f)), Part("M8.5 11.1l4.6-3.1M8.5 12.9l4.6 3.1")),
    "pencil" to listOf(Part("M13.2 5.2l5.6 5.6-10.2 10.2H3v-5.6z"), Part("M11.4 7l5.6 5.6")),
    "arrow_up_right" to listOf(Part("M8 16L16 8M9.5 8H16v6.5")),
    "copy" to listOf(Part(rrect(8.2f, 8.2f, 11f, 11f, 1.8f)), Part(rrect(4.8f, 4.8f, 11f, 11f, 1.8f))),
    "mail" to listOf(Part(rrect(3.6f, 6f, 16.8f, 12f, 2f)), Part("M4.4 7.4L12 12.4l7.6-5")),
    "layers" to listOf(Part("M12 3.4l8.6 4.3-8.6 4.3-8.6-4.3z"), Part("M3.4 12.2l8.6 4.3 8.6-4.3M3.4 16.2l8.6 4.3 8.6-4.3")),
    "window" to listOf(Part(rrect(4.2f, 5.2f, 15.6f, 13.6f, 2.2f)), Part("M4.2 9.2h15.6"), Part(circle(7.2f, 7.2f, 0.7f), true)),
    "api" to listOf(Part(circle(12f, 6.2f, 2.1f)), Part(circle(6.2f, 17f, 2.1f)), Part(circle(17.8f, 17f, 2.1f)), Part("M12 8.4v3.2M12 11.6L7.6 15.4M12 11.6l4.4 3.8")),
    "book" to listOf(Part("M5 5.2c1.8-.8 3.8-.8 5.8 0v13.2c-2-.8-4-.8-5.8 0zM13.2 5.2c1.8-.8 3.8-.8 5.8 0v13.2c-2-.8-4-.8-5.8 0z"), Part("M12 5.2v13.2")),
    "bolt" to listOf(Part("M13.2 3.5L6.5 13.2h5.2L10.8 20.5l6.8-9.8h-5.2z")),
    "trash" to listOf(Part("M4.5 7h15M9.5 7V4.8h5V7"), Part("M6.5 7l.9 12.2a1.6 1.6 0 0 0 1.6 1.5h6a1.6 1.6 0 0 0 1.6-1.5L17.5 7"), Part("M10.2 10.8v6M13.8 10.8v6")),
    "eraser" to listOf(Part("M5.2 14.2l6.4-6.4 7.2 7.2-4.2 4.2H8.2z"), Part("M9.4 10l4.8 4.8")),
    "bubble" to listOf(Part("M 5.4 6.2 h 13.2 A 2 2 0 0 1 20.6 8.2 v 6.2 A 2 2 0 0 1 18.6 16.4 h -3.6 v 3.8 l -4.6 -3.8 H 5.4 A 2 2 0 0 1 3.4 14.4 V 8.2 A 2 2 0 0 1 5.4 6.2 z")),
    "braces" to listOf(Part("M 9.2 5.5 H 7.4 A 2 2 0 0 0 5.4 7.5 v 3.2 L 4 12 l 1.4 1.3 v 3.2 a 2 2 0 0 0 2 2 h 1.8"), Part("M 14.8 5.5 h 1.8 a 2 2 0 0 1 2 2 v 3.2 L 20 12 l -1.4 1.3 v 3.2 a 2 2 0 0 1 -2 2 h -1.8")),
    "bars" to listOf(Part("M6 16.8V11.2M12 16.8V6.5M18 16.8V9.2")),
    "check" to listOf(Part("M5.5 12.2l4.2 4.2 8.8-9")),
    "star" to listOf(Part("M12 4.2l2.1 4.4 4.8.6-3.5 3.4.9 4.8L12 15.2 7.7 17.4l.9-4.8-3.5-3.4 4.8-.6z")),
    "glyph" to listOf(Part("M12 2.6l8.1 4.7v9.4L12 21.4 3.9 16.7V7.3z"), Part("M12 12l0-9.4M12 12l-8.1 4.7M12 12l8.1 4.7")),
)

private val iconCache = HashMap<String, ImageVector>()

private fun agentVector(name: String, strokeWidth: Float = 1.75f): ImageVector =
    iconCache.getOrPut("$name@$strokeWidth") {
        val b = ImageVector.Builder(
            name = name, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f,
        )
        for (part in ICONS.getValue(name)) {
            if (part.filled) {
                b.addPath(pathData = addPathNodes(part.d), fill = SolidColor(TeamilyMarks.ink))
            } else {
                b.addPath(
                    pathData = addPathNodes(part.d),
                    stroke = SolidColor(TeamilyMarks.ink),
                    strokeLineWidth = strokeWidth,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }
        }
        b.build()
    }

@Composable
private fun AgentIcon(name: String, size: Dp, tint: Color, modifier: Modifier = Modifier, strokeWidth: Float = 1.75f) {
    Icon(imageVector = agentVector(name, strokeWidth), contentDescription = null, modifier = modifier.size(size), tint = tint)
}

// ---------------------------------------------------------------------------
// Building blocks
// ---------------------------------------------------------------------------

/** Base colour plus the Teamily radial glow at 8% / 92% with the SVG's radii. */
private fun Modifier.agentAtmosphere(base: Color, c: AgentColors): Modifier = this.drawBehind {
    drawRect(base)
    val cx = size.width * 0.08f
    val cy = size.height * 0.92f
    val rx = maxOf(cx, size.width - cx)
    val ry = maxOf(cy, size.height - cy)
    if (rx <= 0f || ry <= 0f) return@drawBehind
    val k = rx / ry
    val brush = Brush.radialGradient(
        0f to c.atmosphereDeep,
        c.atmosphereStop to c.atmosphereDeep.copy(alpha = 0f),
        center = Offset(cx, cy),
        radius = ry,
    )
    scale(scaleX = k, scaleY = 1f, pivot = Offset(cx, cy)) {
        drawRect(brush = brush, topLeft = Offset(cx - cx / k, 0f), size = Size(size.width / k, size.height))
    }
}

// ---------------------------------------------------------------------------
// Per-agent identity — every agent reuses these screens with its id + name
// ---------------------------------------------------------------------------

/** Chat id prefix of an agent the user made with Agent home's Create Agent. */
const val MADE_AGENT_PREFIX = "made_agent_"

/**
 * Built-in agent threads. Groups, people and Dua threads are NOT agents, so
 * they keep the plain chat header. The legacy curated chat ids stay mapped
 * even though nothing lists them any more: a thread opened by one (an old
 * link, a test) keeps the agent header it always had.
 */
internal val BUILT_IN_AGENT_IDS: Set<String> = setOf(
    AGENT_CHAT_ID,
    OFFICIAL_AGENT_ID,
    "chat_webpage_developer",
    "chat_slides_assistant",
    "chat_market_research",
    "chat_accounting_assistant",
)

/** True for an agent's thread (built-in or user-made). */
fun isAgentChatId(chatId: String): Boolean =
    chatId.startsWith(MADE_AGENT_PREFIX) || chatId in BUILT_IN_AGENT_IDS

/**
 * Prefix of a group the user created from New Group.
 *
 * EXPLICIT, not inferred. A group used to be a bare `UUID.randomUUID()`, which
 * meant "is this a group?" could only be answered as "it is not an agent and
 * not a person" — a proxy that silently mislabels the next id format someone
 * introduces. The prefix makes the question answerable in one comparison.
 */
const val GROUP_CHAT_PREFIX = "group_"

/** Whether [chatId] is a group the user created (New Group), not an agent. */
fun isGroupChatId(chatId: String): Boolean = chatId.startsWith(GROUP_CHAT_PREFIX)

/** Only agents the user made can be deleted; built-in agents cannot. */
fun isUserMadeAgent(agentId: String): Boolean = agentId.startsWith(MADE_AGENT_PREFIX)

/** The Activity behind [this] context, unwrapping ContextWrappers; null if none. */
private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** Small green agent badge on an avatar's bottom-right, ringed in [ring]. */
@Composable
private fun AgentBadgeDot(size: Dp, c: AgentColors, ring: Color, modifier: Modifier = Modifier) {
    Box(modifier.size(size + 3.dp).clip(CircleShape).background(ring), contentAlignment = Alignment.Center) {
        Box(Modifier.size(size).clip(CircleShape).background(c.badge), contentAlignment = Alignment.Center) {
            AgentIcon("robot", size * 0.7f, c.badgeInk, strokeWidth = 2f)
        }
    }
}

/**
 * An agent thread's header, following the approved Chat design: ONE
 * 56dp pill, 16dp from the screen edges, `composerBg` fill with a 1dp
 * `chromeEdge` rim. Inside: back · 32dp avatar + bold name (+ verified) ·
 * the 3-dot button. Tapping the avatar or name opens that agent's profile;
 * the 3-dot button opens its workspace. Every control keeps a 48dp target.
 */
@Composable
fun AgentChatHeaderPill(
    agentId: String,
    name: String,
    onBack: () -> Unit,
    onOpenProfile: (() -> Unit)?,
    /** The 3-dot button: this agent's workspace. Null (people, groups) shows no button. */
    onOpenWorkspace: (() -> Unit)?,
    modifier: Modifier = Modifier,
    verified: Boolean = isOfficialAgentThread(agentId),
    onToggleSearch: (() -> Unit)? = null,
    onOpenTaskHistory: (() -> Unit)? = null,
) {
    val palette = teamilyPalette()
    val backLabel = stringResource(R.string.back)
    val profileLabel = stringResource(R.string.agent_open_profile, name)
    val workspaceLabel = stringResource(R.string.agent_action_workspace)
    val ink = MaterialTheme.colorScheme.onSurface

    // Dua Warm ChatTopBar: Back circle, name pill with the mascot, More circle.
    // The `surface-card` pieces carry a hairline; the 44dp visuals sit in 48dp
    // tap targets.
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DuaIconButton(onClick = onBack, contentDescription = backLabel) {
            AgentIcon("back", 24.dp, ink)
        }
        Spacer(Modifier.width(8.dp))
        // Name pill: one tap target that opens the agent's profile. It grows with the
        // name up to the space left of the More button, so a long name is not cut early.
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
        DuaTitlePill(
            onClick = onOpenProfile,
            onClickLabel = profileLabel,
        ) {
            DuaMark(size = 24.dp, contentDescription = stringResource(R.string.cd_avatar, name))
            Spacer(Modifier.width(8.dp))
            Text(
                text = name,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (verified) {
                Spacer(Modifier.width(4.dp))
                VerifiedCheck()
            }
        }
        }
        Spacer(Modifier.width(8.dp))
        if (onToggleSearch != null) {
            DuaIconButton(
                onClick = onToggleSearch,
                contentDescription = stringResource(R.string.chat_search_cd),
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = ink, modifier = Modifier.size(22.dp))
            }
        }
        if (onOpenTaskHistory != null) {
            DuaIconButton(
                onClick = onOpenTaskHistory,
                contentDescription = stringResource(R.string.chat_task_history_cd),
            ) {
                Icon(Icons.Outlined.History, contentDescription = null, tint = ink, modifier = Modifier.size(22.dp))
            }
        }
        // The 3-dot button opens this agent's workspace. Invite (New Group) and
        // Chat info (reply language) live on the agent's profile.
        if (onOpenWorkspace != null) {
            DuaIconButton(onClick = onOpenWorkspace, contentDescription = workspaceLabel) {
                AgentIcon("more", 24.dp, ink)
            }
        }
    }
}

/**
 * Layout-neutral 48dp tap target (review fix): [visual] is drawn exactly as
 * before, the click + its semantics sit on a ≥48dp box centred on it
 * ([touchTarget48]), and the pressed ripple stays clipped to [visual].
 */
@Composable
private fun Modifier.tap48(
    onClick: () -> Unit,
    visual: Modifier,
    label: String? = null,
    shiftUp: Dp = 0.dp,
    enabled: Boolean = true,
): Modifier {
    val src = remember { MutableInteractionSource() }
    return touchTarget48(
        Modifier
            .clickable(enabled = enabled, interactionSource = src, indication = null, onClick = onClick)
            .then(
                if (label != null) {
                    Modifier.semantics {
                        contentDescription = label
                        role = Role.Button
                        if (!enabled) disabled()
                    }
                } else if (!enabled) {
                    Modifier.semantics { disabled() }
                } else {
                    Modifier
                },
            ),
        shiftUp,
    ).then(visual).indication(src, LocalIndication.current)
}

@Composable
private fun Hairline(c: AgentColors) {
    Box(Modifier.fillMaxWidth().height(1.dp).background(c.hairline))
}

/** 56dp app bar. [center] centres icon + title; [close] swaps back for ×. */
@Composable
private fun AgentAppBar(
    title: String,
    c: AgentColors,
    onBack: () -> Unit,
    center: Boolean = false,
    icon: String? = null,
    close: Boolean = false,
    titleColor: Color = c.ink,
    trailing: (@Composable BoxScope.() -> Unit)? = null,
) {
    val backCd = stringResource(R.string.back)
    val closeCd = stringResource(R.string.close)
    Box(Modifier.fillMaxWidth().height(56.dp)) {
        Box(
            Modifier.align(Alignment.CenterStart).padding(start = 4.dp).size(48.dp).clip(CircleShape).clickable(onClick = onBack)
                .semantics { contentDescription = if (close) closeCd else backCd; role = Role.Button },
            contentAlignment = Alignment.Center,
        ) {
            if (close) {
                AgentIcon("close", 24.dp, titleColor)
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = null,
                    tint = titleColor,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        if (center) {
            Row(
                Modifier.align(Alignment.Center),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (icon != null) {
                    Box(Modifier.size(28.dp).clip(CircleShape).background(c.emptyIconBg), contentAlignment = Alignment.Center) {
                        AgentIcon(icon, 18.dp, c.wellInk)
                    }
                }
                Text(title, style = t(18, 24, true), color = titleColor)
            }
        } else {
            Text(title, style = t(18, 24, true), color = titleColor, modifier = Modifier.align(Alignment.CenterStart).padding(start = 56.dp))
        }
        trailing?.invoke(this)
    }
}

/**
 * Top region on the top-bar colour: status-bar inset, app bar, optional
 * subtitle and hairline.
 */
@Composable
private fun AgentTop(
    c: AgentColors,
    subtitle: String? = null,
    hairline: Boolean = true,
    below: (@Composable () -> Unit)? = null,
    bar: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxWidth().background(c.topbar).statusBarsPadding()) {
        if (subtitle != null) {
            Box {
                bar()
                Text(subtitle, style = t(13, 18), color = c.ink2, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 56.dp))
            }
            Spacer(Modifier.height(10.dp))
        } else {
            bar()
        }
        if (hairline) Hairline(c)
        below?.invoke()
    }
}

@Composable
private fun Well(icon: String, fill: Color, ink: Color, modifier: Modifier = Modifier, size: Dp = 36.dp, iconSize: Dp = 20.dp) {
    Box(modifier.size(size).clip(TeamilyShapes.xs).background(fill), contentAlignment = Alignment.Center) {
        AgentIcon(icon, iconSize, ink)
    }
}

/** Tab label with a 48dp minimum touch target and mint underline when selected. */
@Composable
private fun UnderlinedTab(
    content: @Composable () -> Unit,
    c: AgentColors,
    on: Boolean,
    onClick: () -> Unit = {},
) {
    Column(
        modifier = Modifier
            .width(IntrinsicSize.Max)
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .selectable(selected = on, onClick = onClick, role = Role.Tab),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Bottom,
    ) {
        Box(Modifier.padding(bottom = 8.dp)) { content() }
        if (on) {
            Box(Modifier.fillMaxWidth().height(2.5.dp).clip(TeamilyShapes.capsule).background(c.tabUnderline))
        } else {
            Spacer(Modifier.height(2.5.dp))
        }
    }
}

private fun launchAgentShare(
    context: Context,
    shareTitle: String,
    shareText: String,
    shareFailedMsg: String,
    onError: (String) -> Unit,
) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, shareText)
    }
    val chooser = Intent.createChooser(send, shareTitle)
    // Only a non-Activity context needs a new task.
    if (context.findActivity() == null) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (runCatching { context.startActivity(chooser) }.isFailure) {
        onError(shareFailedMsg)
    }
}

// ---------------------------------------------------------------------------
// 01 – 05  Profile
// ---------------------------------------------------------------------------

private enum class Trail { None, ChevRight, ChevDown, ChevUp, Toggle }

/**
 * A Dua Warm settings row: a 48dp `surface-muted` tile with the icon in the brand
 * ink, the label (+ optional secondary line and link), and a chevron or switch.
 * The whole row is one 48dp+ tap target when [onClick] is set; a row with a
 * switch keeps the switch as its own control.
 */
@Composable
private fun ProfileRow(
    c: AgentColors,
    icon: String,
    title: String,
    subtitle: String? = null,
    link: String? = null,
    trail: Trail = Trail.None,
    checked: Boolean = false,
    onToggle: (Boolean) -> Unit = {},
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(Modifier.size(48.dp).clip(TeamilyShapes.md).background(c.recessed), contentAlignment = Alignment.Center) {
            AgentIcon(icon, 24.dp, c.primaryInk)
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = t(16, 24, true), color = c.ink)
            if (subtitle != null) Text(subtitle, style = t(12, 16), color = c.ink2)
            if (link != null) Text(link, style = t(13, 18, true), color = c.primaryInk, modifier = Modifier.padding(top = 4.dp))
        }
        when (trail) {
            Trail.ChevRight, Trail.ChevDown, Trail.ChevUp -> AgentIcon(
                when (trail) {
                    Trail.ChevRight -> "chev_right"
                    Trail.ChevUp -> "chev_up"
                    else -> "chev_down"
                },
                20.dp, c.ink2,
            )
            Trail.Toggle -> DuaSwitch(checked, onToggle, contentDescription = title)
            Trail.None -> Unit
        }
    }
}

/**
 * Agent profile — SVG 01 (top), 02 (scrolled), 03 (more-sheet), 04 (Skills
 * open) and 05 (Connectors open). ONE screen for every agent: [agentId] picks
 * the avatar and [agentName] the title. The `initial*` parameters exist so
 * previews and tests can open each frame directly; the app passes none of them.
 *
 * Action pill (reference order): robot → Agent workspace · id card → Overview
 * (the full profile) · person+ → New Group · ⋯ → more-sheet (Share, Clear Chat
 * History, Delete agent).
 *
 * Mute / Pin are hoisted when the caller passes their handlers (the nav host
 * keeps them per agent); otherwise the screen keeps its own copy (previews).
 */
@Composable
fun DuaAgentProfileScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onOpenWorkspace: () -> Unit = {},
    onOpenNewGroup: () -> Unit = {},
    onOpenConnectApp: () -> Unit = {},
    /** Opens Live Voice. */
    onOpenVoiceCall: () -> Unit = {},
    agentName: String = DUA_AI_TITLE,
    agentId: String = AGENT_CHAT_ID,
    onOpenOverview: () -> Unit = {},
    skillsList: List<SkillItem> = emptyList(),
    /** Dua AI's reply language (null = follow the user's language). */
    replyLanguage: String? = null,
    /** Non-null only on Dua AI: shows the Chat info row (reply language) and saves the choice. */
    onReplyLanguageChange: ((String?) -> Unit)? = null,
    instructionsList: List<AgentInstructionItem> = emptyList(),
    instructionsLoading: Boolean = false,
    instructionsError: String? = null,
    onRetryInstructions: () -> Unit = {},
    triggersList: List<AgentTriggerItem> = emptyList(),
    triggersLoading: Boolean = false,
    triggersError: String? = null,
    onRetryTriggers: () -> Unit = {},
    onAddSkill: () -> Unit = {},
    onRunTrigger: (String) -> Unit = {},
    runningTriggerId: String? = null,
    triggerNotice: String? = null,
    onConsumeTriggerNotice: () -> Unit = {},
    muted: Boolean = false,
    onMutedChange: ((Boolean) -> Unit)? = null,
    pinned: Boolean = false,
    onPinnedChange: ((Boolean) -> Unit)? = null,
    /** Clear Chat History, after the confirm dialog. */
    onClearHistory: () -> Unit = {},
    /** Delete agent, after the confirm dialog. Only called when [canDelete]. */
    canDelete: Boolean = isUserMadeAgent(agentId),
    onDelete: () -> Unit = {},
    initialSkillsExpanded: Boolean = false,
    initialConnectorsExpanded: Boolean = false,
    initialSheetOpen: Boolean = false,
    initialScrollToEnd: Boolean = false,
    scrollState: ScrollState = rememberScrollState(),
    /** The agent's own avatar (`look:` value or small picture). Null on Dua AI keeps its default mark. */
    avatar: String? = null,
    /** True when this account may change the agent's look (an agent it owns, or Dua AI for its owner). */
    canEditLook: Boolean = false,
    /** Opens Agent settings (nickname, description, photo) from the avatar's edit badge. */
    onOpenSettings: () -> Unit = {},
) {
    val c = rememberAgentColors()
    var chatInfoSheet by rememberSaveable { mutableStateOf(false) }
    var skills by rememberSaveable { mutableStateOf(initialSkillsExpanded) }
    var connectors by rememberSaveable { mutableStateOf(initialConnectorsExpanded) }
    var sheet by rememberSaveable { mutableStateOf(initialSheetOpen) }
    // "clear" / "delete" while its confirm dialog is up.
    var confirm by rememberSaveable { mutableStateOf<String?>(null) }
    val toggles = remember { mutableStateMapOf<String, Boolean>() }
    fun on(key: String) = toggles[key] == true
    val isMuted = if (onMutedChange != null) muted else on("mute")
    val setMuted: (Boolean) -> Unit = onMutedChange ?: { toggles["mute"] = it }
    val isPinned = if (onPinnedChange != null) pinned else on("pin")
    val setPinned: (Boolean) -> Unit = onPinnedChange ?: { toggles["pin"] = it }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val shareFailedMsg = stringResource(R.string.agent_share_failed)
    val clearedMsg = stringResource(R.string.agent_history_cleared)
    val shareText = stringResource(R.string.agent_share_text, agentName)
    val shareTitle = stringResource(R.string.agent_share)
    fun toast(msg: String) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(msg)
        }
    }
    if (initialScrollToEnd) LaunchedEffect(Unit) { scrollState.scrollTo(scrollState.maxValue) }
    LaunchedEffect(triggerNotice) {
        val msg = triggerNotice ?: return@LaunchedEffect
        toast(msg)
        onConsumeTriggerNotice()
    }
    val titleInk = if (sheet) c.dim else c.ink

    Box(modifier.fillMaxSize().background(c.body)) {
        Column(Modifier.fillMaxSize()) {
            // Dua Warm top bar: Back circle + name pill (same pieces as the chat header).
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(c.topbar)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DuaIconButton(onClick = onBack, contentDescription = stringResource(R.string.back)) {
                    AgentIcon("back", 24.dp, titleInk)
                }
                Spacer(Modifier.width(8.dp))
                DuaTitlePill(modifier = Modifier.weight(1f, fill = false)) {
                    Text(
                        text = agentName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = titleInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scrollState).navigationBarsPadding()) {
                // Dua Warm AgentProfileScreen header: centred avatar (edit badge when the
                // look can change), name + AI chip, and a muted capsule of four round actions.
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(c.body)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box {
                        val avatarCd = stringResource(R.string.cd_avatar, agentName)
                        if (avatar == null && agentId == AGENT_CHAT_ID) {
                            DuaMark(size = 96.dp, contentDescription = avatarCd)
                        } else {
                            DuaAvatar(
                                seed = agentId,
                                avatar = avatar ?: AgentLook.fromSeed(agentId).encode(),
                                size = 96.dp,
                                modifier = Modifier.semantics { contentDescription = avatarCd },
                            )
                        }
                        if (canEditLook) {
                            DuaIconButton(
                                onClick = onOpenSettings,
                                contentDescription = stringResource(R.string.look_customize),
                                modifier = Modifier.align(Alignment.BottomEnd).offset(x = 8.dp, y = 8.dp),
                            ) {
                                Icon(Icons.Filled.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            agentName,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = titleInk,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Text(
                            stringResource(R.string.agent_ai_badge),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(c.recessed)
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val actions = listOfNotNull<Triple<String, String, () -> Unit>>(
                            Triple("robot", stringResource(R.string.agent_action_workspace), onOpenWorkspace),
                            Triple("idcard", stringResource(R.string.agent_action_full_profile), onOpenOverview),
                            // Hidden (DuaFeatures.createGroup): New Group lists a fixed set of agents.
                            if (DuaFeatures.createGroup) {
                                Triple("person_plus", stringResource(R.string.agent_action_new_group), onOpenNewGroup)
                            } else {
                                null
                            },
                            Triple("more", stringResource(R.string.agent_action_more), { sheet = true }),
                        )
                        for ((icon, label, action) in actions) {
                            Box(
                                Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = action)
                                    .semantics { contentDescription = label },
                                contentAlignment = Alignment.Center,
                            ) { AgentIcon(icon, 24.dp, MaterialTheme.colorScheme.onSurface) }
                        }
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(c.body)
                        .padding(top = 10.dp, bottom = 40.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // One surface-card with hairline; every row is a muted tile + label (Dua Warm AgentProfileScreen).
                    DuaCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                            ProfileRow(c, "phone", stringResource(R.string.agent_voice_call), trail = Trail.ChevRight, onClick = onOpenVoiceCall)
                            // Connect app is a demo with no real connection yet, hidden for now
                            // (DuaFeatures.demoConnectors, owner decision 14 Dec 2026).
                            if (DuaFeatures.demoConnectors) {
                                ProfileRow(
                                    c, "channels", stringResource(R.string.agent_channels),
                                    subtitle = stringResource(R.string.agent_channels_zero_connected),
                                    trail = Trail.ChevRight,
                                    onClick = onOpenConnectApp,
                                )
                            }
                            val skillCount = skillsList.size
                            ProfileRow(
                                c, "puzzle", stringResource(R.string.agent_skills),
                                subtitle = pluralStringResource(R.plurals.agent_skills_active, skillCount, skillCount),
                                trail = if (skills) Trail.ChevUp else Trail.ChevDown, onClick = { skills = !skills },
                            )
                            if (skills) {
                                Column(Modifier.fillMaxWidth().padding(start = 64.dp, top = 4.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (skillsList.isNotEmpty()) {
                                        for (item in skillsList) {
                                            Column {
                                                Text(item.name, style = t(14, 20, true), color = c.ink)
                                                Text(item.description, style = t(12, 16), color = c.ink2, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                    } else {
                                        Column {
                                            Text(stringResource(R.string.agent_skills_empty_title), style = t(14, 20, true), color = c.ink)
                                            Text(stringResource(R.string.agent_skills_empty_body), style = t(12, 16), color = c.ink2, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                    DuaButton(onClick = onAddSkill, modifier = Modifier.fillMaxWidth(), variant = DuaButtonVariant.Outline) { Text(stringResource(R.string.agent_add_skill), maxLines = 1) }
                                }
                            }
                            // Hidden (DuaFeatures.agentConnectorsRow): the row showed a fixed "2 apps connected" and switches that did nothing.
                            if (DuaFeatures.agentConnectorsRow) {
                                ProfileRow(
                                    c, "link", stringResource(R.string.agent_connectors),
                                    subtitle = stringResource(R.string.agent_connectors_connected), trail = if (connectors) Trail.ChevUp else Trail.ChevDown,
                                    onClick = { connectors = !connectors },
                                )
                                if (connectors) {
                                    Column(Modifier.fillMaxWidth().padding(start = 64.dp, top = 4.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        for (name in listOf("GitHub", "Agent")) {
                                            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Text(name, style = t(16, 24), color = c.ink, modifier = Modifier.weight(1f))
                                                DuaSwitch(on(name), { toggles[name] = it }, contentDescription = name)
                                            }
                                        }
                                        if (DuaFeatures.demoConnectors) {
                                            DuaButton(onClick = onOpenConnectApp, modifier = Modifier.fillMaxWidth(), variant = DuaButtonVariant.Outline) { Text(stringResource(R.string.agent_connect_app_button), maxLines = 1) }
                                        }
                                        DuaButton(onClick = onAddSkill, modifier = Modifier.fillMaxWidth(), variant = DuaButtonVariant.Outline) { Text(stringResource(R.string.agent_add_mcp_server_button), maxLines = 1) }
                                    }
                                }
                            }
                            if (onReplyLanguageChange != null) {
                                ProfileRow(
                                    c, "translate", stringResource(R.string.chat_info_title),
                                    subtitle = stringResource(R.string.chat_reply_language) + ": " + (replyLanguage ?: stringResource(R.string.chat_reply_language_auto)),
                                    trail = Trail.ChevRight, onClick = { chatInfoSheet = true },
                                )
                            }
                            ProfileRow(c, "bell", stringResource(R.string.agent_mute), trail = Trail.Toggle, checked = isMuted, onToggle = setMuted)
                            ProfileRow(c, "pin", stringResource(R.string.agent_pin), trail = Trail.Toggle, checked = isPinned, onToggle = setPinned)
                        }
                    }
                    DuaCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ProfileRow(
                                c,
                                "book",
                                stringResource(R.string.agent_instructions_title),
                                subtitle = if (!instructionsLoading && instructionsError == null && instructionsList.isNotEmpty()) {
                                    pluralStringResource(R.plurals.agent_instructions_count, instructionsList.size, instructionsList.size)
                                } else {
                                    null
                                },
                            )
                            when {
                                instructionsLoading -> {
                                    val loadingCd = stringResource(R.string.agent_instructions_loading_cd)
                                    Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(24.dp).semantics { contentDescription = loadingCd },
                                        )
                                    }
                                }
                                instructionsError != null -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(instructionsError, style = t(13, 18), color = c.dangerInk)
                                    DuaButton(onClick = onRetryInstructions, variant = DuaButtonVariant.Outline) {
                                        Text(stringResource(R.string.action_retry), maxLines = 1)
                                    }
                                }
                                instructionsList.isEmpty() -> Text(
                                    stringResource(R.string.agent_instructions_empty),
                                    style = t(13, 18),
                                    color = c.ink2,
                                )
                                else -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    instructionsList.forEachIndexed { index, item ->
                                        if (index > 0) Hairline(c)
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = item.instruction,
                                                style = t(14, 20, item.isActive),
                                                color = if (item.isActive) c.ink else c.ink2,
                                            )
                                            if (!item.isActive) {
                                                Text(
                                                    text = stringResource(R.string.agent_instruction_inactive),
                                                    style = t(12, 16),
                                                    color = c.ink2,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    DuaCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ProfileRow(
                                c,
                                "bolt",
                                stringResource(R.string.agent_triggers_title),
                                subtitle = if (!triggersLoading && triggersError == null && triggersList.isNotEmpty()) {
                                    pluralStringResource(R.plurals.agent_triggers_count, triggersList.size, triggersList.size)
                                } else {
                                    null
                                },
                            )
                            when {
                                triggersLoading -> {
                                    val loadingCd = stringResource(R.string.agent_triggers_loading_cd)
                                    Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(24.dp).semantics { contentDescription = loadingCd },
                                        )
                                    }
                                }
                                triggersError != null -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(triggersError, style = t(13, 18), color = c.dangerInk)
                                    DuaButton(onClick = onRetryTriggers, variant = DuaButtonVariant.Outline) {
                                        Text(stringResource(R.string.action_retry), maxLines = 1)
                                    }
                                }
                                triggersList.isEmpty() -> Text(
                                    stringResource(R.string.agent_triggers_empty),
                                    style = t(13, 18),
                                    color = c.ink2,
                                )
                                else -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    triggersList.forEachIndexed { index, trigger ->
                                        if (index > 0) Hairline(c)
                                        val title = trigger.prompt.ifBlank { stringResource(R.string.schedule_untitled) }
                                        val whenText = briefWhenText(trigger)
                                        val pausedLabel = stringResource(R.string.agent_trigger_paused)
                                        val lastRunLabel = trigger.lastRunAt?.takeIf { it.isNotBlank() }?.let {
                                            stringResource(R.string.automations_last_run, it)
                                        }
                                        val subtitle = buildString {
                                            append(whenText)
                                            if (!trigger.enabled) {
                                                append(" · ")
                                                append(pausedLabel)
                                            }
                                            if (lastRunLabel != null) {
                                                append(" · ")
                                                append(lastRunLabel)
                                            }
                                        }
                                        val runLabel = stringResource(R.string.agent_trigger_run)
                                        val runCd = stringResource(R.string.agent_trigger_run_cd, title)
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    text = title,
                                                    style = t(14, 20, true),
                                                    color = c.ink,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = subtitle,
                                                    style = t(12, 16),
                                                    color = c.ink2,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            DuaButton(
                                                onClick = { onRunTrigger(trigger.id) },
                                                enabled = runningTriggerId == null,
                                                variant = DuaButtonVariant.Outline,
                                                modifier = Modifier
                                                    .testTag("trigger_run_${trigger.id}")
                                                    .semantics { contentDescription = runCd },
                                            ) {
                                                Text(runLabel, maxLines = 1)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (sheet) {
            Box(Modifier.fillMaxSize().background(c.scrim).clickable { sheet = false })
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)).background(c.sheet)
                    .navigationBarsPadding()
                    .padding(bottom = 24.dp),
            ) {
                Box(Modifier.fillMaxWidth().height(32.dp)) {
                    Box(
                        Modifier.align(Alignment.TopCenter).offset(y = 10.dp).size(36.dp, 4.dp)
                            .clip(TeamilyShapes.capsule).background(c.handle),
                    )
                }
                val items = listOf<Triple<String, String, Color>>(
                    Triple("share", stringResource(R.string.agent_share), c.ink),
                    Triple("eraser", stringResource(R.string.agent_clear_history), c.dangerInk),
                    Triple("trash", stringResource(R.string.agent_delete), c.dangerInk),
                )
                items.forEachIndexed { i, (icon, label, ink) ->
                    // Built-in agents cannot be deleted: their Delete row is
                    // shown dimmed and disabled instead of answering a tap.
                    val enabled = i != 2 || canDelete
                    val rowInk = if (enabled) ink else ink.copy(alpha = 0.38f)
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(enabled = enabled, role = Role.Button) {
                            if (!enabled) return@clickable
                            sheet = false
                            when (i) {
                                0 -> launchAgentShare(
                                    context = context,
                                    shareTitle = shareTitle,
                                    shareText = shareText,
                                    shareFailedMsg = shareFailedMsg,
                                    onError = ::toast,
                                )
                                1 -> confirm = "clear"
                                else -> confirm = "delete"
                            }
                        }
                            .padding(horizontal = 24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        AgentIcon(icon, 24.dp, rowInk)
                        Text(label, style = t(16, 24), color = rowInk)
                    }
                }
            }
        }
        if (chatInfoSheet && onReplyLanguageChange != null) {
            ComposerChatInfoSheet(
                options = replyLanguageOptions(),
                selectedLanguage = replyLanguage,
                onSelectLanguage = { language ->
                    chatInfoSheet = false
                    onReplyLanguageChange(language)
                },
                onDismiss = { chatInfoSheet = false },
            )
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp))
    }

    when (confirm) {
        "clear" -> DuaAlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(stringResource(R.string.agent_clear_confirm_title)) },
            text = { Text(stringResource(R.string.agent_clear_confirm_body, agentName)) },
            confirmButton = {
                DuaButton(variant = DuaButtonVariant.Destructive, onClick = {
                    confirm = null
                    onClearHistory()
                    toast(clearedMsg)
                }) { Text(stringResource(R.string.agent_clear_confirm)) }
            },
            dismissButton = {
                DuaButton(variant = DuaButtonVariant.Outline, onClick = { confirm = null }) { Text(stringResource(R.string.profile_cancel)) }
            },
        )
        "delete" -> DuaAlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(stringResource(R.string.agent_delete_confirm_title, agentName)) },
            text = { Text(stringResource(R.string.agent_delete_confirm_body)) },
            confirmButton = {
                DuaButton(variant = DuaButtonVariant.Destructive, onClick = {
                    confirm = null
                    onDelete()
                }) { Text(stringResource(R.string.agent_delete_confirm)) }
            },
            dismissButton = {
                DuaButton(variant = DuaButtonVariant.Outline, onClick = { confirm = null }) { Text(stringResource(R.string.profile_cancel)) }
            },
        )
    }
}

// ---------------------------------------------------------------------------
// 06  Connect App
// ---------------------------------------------------------------------------

private class Brand(val d: String, val fill: Color? = null, val stroke: Color? = null, val alpha: Float = 1f)

private fun brandMarks(key: String, notion: Color): List<Brand> = when (key) {
    "gmail" -> listOf(
        Brand("M 2.2 6.4 c 0 -1 .8 -1.8 1.8 -1.8 h 16 c 1 0 1.8 .8 1.8 1.8 v 11.2 c 0 1 -.8 1.8 -1.8 1.8 h -16 A 1.8 1.8 0 0 1 2.2 17.6 z", TeamilyMarks.gmail),
        Brand("M3 6.2l9 7 9-7v2.2L12 15.6 3 8.4z", TeamilyMarks.paper),
        Brand("M 3 8.2 L 12 15.2 V 19 H 4.2 A 1.2 1.2 0 0 1 3 17.8 z", TeamilyMarks.gmailFold, alpha = 0.35f),
    )
    "calendar" -> listOf(
        Brand(rrect(3f, 3.4f, 18f, 17.2f, 2.4f), TeamilyMarks.paper),
        Brand("M3 3.4h18v5.2H3z", TeamilyMarks.googleBlue),
        Brand(circle(7.2f, 6f, 0.9f), TeamilyMarks.paper),
        Brand(circle(16.8f, 6f, 0.9f), TeamilyMarks.paper),
    )
    "notion" -> listOf(Brand("M6 4.2h3.4L16.2 15V4.2H19V19.8h-3.4L7.8 9v10.8H5V4.2z", notion))
    "sheets" -> listOf(
        Brand(rrect(3.6f, 2.8f, 16.8f, 18.4f, 2f), TeamilyMarks.googleGreen),
        Brand("M7 8.4h10M7 12h10M7 15.6h10M10.4 8.4v10.4", stroke = TeamilyMarks.paper),
    )
    "slack" -> listOf(
        Brand(rrect(9.4f, 2.4f, 5.2f, 8.2f, 2.6f), TeamilyMarks.slackMagenta),
        Brand(rrect(13.4f, 9.4f, 8.2f, 5.2f, 2.6f), TeamilyMarks.slackCyan),
        Brand(rrect(9.4f, 13.4f, 5.2f, 8.2f, 2.6f), TeamilyMarks.slackGreen),
        Brand(rrect(2.4f, 9.4f, 8.2f, 5.2f, 2.6f), TeamilyMarks.slackYellow),
    )
    "supabase" -> listOf(Brand("M14.4 2.6L4.6 13.8h6.2L8.4 21.4 19.4 10H13.2L16.6 2.6z", TeamilyMarks.supabase))
    "outlook" -> listOf(
        Brand(rrect(2.4f, 6f, 19.2f, 12.6f, 1.6f), TeamilyMarks.microsoft),
        Brand("M3.2 7.2L12 13.2l8.8-6", stroke = TeamilyMarks.paper),
    )
    "twitter" -> listOf(
        Brand(
            "M 22 5.8 a 8.2 8.2 0 0 1 -2.36 .65 4.1 4.1 0 0 0 1.8 -2.27 8.2 8.2 0 0 1 -2.6 1 4.1 4.1 0 0 0 -7 3.74 11.65 11.65 0 0 1 -8.45 -4.29 4.1 4.1 0 0 0 1.27 5.48 4.07 4.07 0 0 1 -1.86 -.51 v .05 a 4.1 4.1 0 0 0 3.29 4.02 4.1 4.1 0 0 1 -1.85 .07 4.1 4.1 0 0 0 3.83 2.85 A 8.23 8.23 0 0 1 2 18.4 a 11.62 11.62 0 0 0 6.29 1.84 c 7.55 0 11.68 -6.25 11.68 -11.67 0 -.18 0 -.36 -.01 -.53 A 8.35 8.35 0 0 0 22 5.8 z",
            TeamilyMarks.twitter,
        ),
    )
    "drive" -> listOf(
        Brand("M12 3.2L4.2 16.8h5.4L14.6 9z", TeamilyMarks.googleGreen),
        Brand("M12 3.2L19.8 16.8h-5.4L9.4 9z", TeamilyMarks.googleBlue),
        Brand("M4.2 16.8L7.4 21.2h9.2l3.2-4.4z", TeamilyMarks.googleYellow),
    )
    "docs" -> listOf(
        Brand("M 6 2.8 h 8.2 L 19.2 8 v 13.2 A 1.4 1.4 0 0 1 17.8 22.6 H 6 A 1.4 1.4 0 0 1 4.6 21.2 V 4.2 A 1.4 1.4 0 0 1 6 2.8 z", TeamilyMarks.googleBlue),
        Brand("M14.2 2.8V7.4c0 .5.4.9.9.9h4.1z", TeamilyMarks.googleBlueDeep),
        Brand("M7.6 12.2h8.8M7.6 15.2h8.8M7.6 18.2h6.2", stroke = TeamilyMarks.paper),
    )
    else -> emptyList()
}

/** 32dp surface tile with the app's 24dp brand mark (SVG 06). */
@Composable
private fun AppTile(key: String, c: AgentColors) {
    val vector = remember(key, c.notionMark) {
        val b = ImageVector.Builder(name = key, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        for (m in brandMarks(key, c.notionMark)) {
            if (m.fill != null) b.addPath(pathData = addPathNodes(m.d), fill = SolidColor(m.fill), fillAlpha = m.alpha)
            if (m.stroke != null) {
                b.addPath(
                    pathData = addPathNodes(m.d), stroke = SolidColor(m.stroke),
                    strokeLineWidth = if (key == "outlook") 1.6f else 1.2f,
                    strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
                )
            }
        }
        b.build()
    }
    Box(Modifier.size(32.dp).clip(TeamilyShapes.xs).background(c.surface), contentAlignment = Alignment.Center) {
        Image(painter = rememberVectorPainter(vector), contentDescription = null, modifier = Modifier.size(24.dp))
        if (key == "calendar") {
            Text(stringResource(R.string.agent_calendar_day_mark), style = t(9, 9, true), color = TeamilyMarks.googleBlue, textAlign = TextAlign.Center, modifier = Modifier.offset(y = 3.dp))
        }
    }
}

private val CONNECT_APPS = listOf(
    "gmail" to "Gmail", "calendar" to "Google Calendar", "notion" to "Notion", "sheets" to "Google Sheets",
    "slack" to "Slack", "supabase" to "Supabase", "outlook" to "Outlook", "twitter" to "Twitter",
    "drive" to "Google Drive", "docs" to "Google Docs",
)

/** SVG 06 — Connect App: focused search, ten apps with icon tiles, Manage in Settings. */
@Composable
fun DuaAgentConnectAppScreen(modifier: Modifier = Modifier, onClose: () -> Unit = {}, onConnect: () -> Unit = {}) {
    val c = rememberAgentColors()
    val closeCd = stringResource(R.string.close)
    var query by rememberSaveable { mutableStateOf("") }
    val trimmedQuery = query.trim()
    val shownApps = remember(trimmedQuery) {
        if (trimmedQuery.isEmpty()) {
            CONNECT_APPS
        } else {
            CONNECT_APPS.filter { (_, name) -> name.contains(trimmedQuery, ignoreCase = true) }
        }
    }
    Box(modifier.fillMaxSize().agentAtmosphere(c.topbar, c)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Box(Modifier.fillMaxWidth().height(84.dp)) {
                Text(stringResource(R.string.agent_connect_app_title), style = t(20, 28, true), color = c.ink, modifier = Modifier.align(Alignment.Center))
                Box(
                    Modifier.align(Alignment.CenterEnd).padding(end = 4.dp).size(48.dp).clip(CircleShape).clickable(onClick = onClose)
                        .semantics { contentDescription = closeCd; role = Role.Button },
                    contentAlignment = Alignment.Center,
                ) { AgentIcon("close", 24.dp, c.ink) }
            }
            DuaSearchField(
                query = query,
                onQueryChange = { query = it },
                placeholder = stringResource(R.string.agent_connect_app_search),
                modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
                inputTestTag = "agent_connect_app_search",
                clearTestTag = "agent_connect_app_clear",
            )
            Spacer(Modifier.height(16.dp))
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(bottom = 64.dp),
            ) {
                if (shownApps.isEmpty()) {
                    Text(
                        stringResource(R.string.search_empty),
                        style = t(14, 20),
                        color = c.ink2,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 24.dp),
                    )
                } else {
                    for ((key, name) in shownApps) {
                        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                            AppTile(key, c)
                            Spacer(Modifier.width(10.dp))
                            Text(name, style = t(16, 22), color = c.ink, modifier = Modifier.weight(1f))
                            Box(
                                Modifier.tap48(
                                    onConnect, Modifier.height(32.dp).clip(TeamilyShapes.lg).border(1.25.dp, MaterialTheme.colorScheme.outline, TeamilyShapes.lg),
                                ).padding(horizontal = 14.dp),
                                contentAlignment = Alignment.Center,
                            ) { Text(stringResource(R.string.agent_connect_action), style = t(13, 18, true), color = c.ink) }
                        }
                    }
                }
            }
        }
        Row(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 26.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            AgentIcon("check", 14.dp, c.ink2, Modifier.offset(y = 2.dp))
            Text(stringResource(R.string.agent_manage_in_settings), style = t(13, 16), color = c.ink2)
        }
    }
}

// ---------------------------------------------------------------------------
// Shared list row (07, 08)
// ---------------------------------------------------------------------------

@Composable
private fun ConversationRow(
    c: AgentColors,
    title: String,
    subtitle: String,
    time: String,
    onClick: () -> Unit,
    avatar: @Composable () -> Unit,
) {
    Box(Modifier.fillMaxWidth().height(54.dp).clickable(onClick = onClick)) {
        Box(Modifier.offset(16.dp, 6.dp)) { avatar() }
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 64.dp, end = 16.dp, top = 6.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                title, style = t(14, 18, true), color = c.ink, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Text(time, style = t(11, 14), color = c.ink2)
        }
        Text(
            text = subtitle,
            style = t(12, 16),
            color = c.ink2,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 64.dp, end = 16.dp, bottom = 6.dp)
                .fillMaxWidth(),
        )
    }
}

// ---------------------------------------------------------------------------
// 07  Agent workspace
// ---------------------------------------------------------------------------

enum class AgentWorkspaceDestination { Overview, Channels, LiveSites, Mail, Artifacts, AgentApi, MeetingNotes, NextActions }

/**
 * SVG 07 — Agent workspace matching official Teamily AI app parity.
 * The Manage grid features all 6 tiles; CHAT section displays active team conversations.
 */
@Composable
fun DuaAgentWorkspaceScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onOpen: (AgentWorkspaceDestination) -> Unit = {},
    agentName: String = DUA_AI_TITLE,
    agentId: String = AGENT_CHAT_ID,
    onAgentHome: () -> Unit = onBack,
    conversations: List<ConversationItem> = emptyList(),
    onOpenConversation: (chatId: String, title: String) -> Unit = { _, _ -> },
    tab: String = "hub",
    /** Opens Agent settings from the Overview's "Edit profile". Null disables it. */
    onOpenSettings: (() -> Unit)? = null,
    artifacts: List<ArtifactItem>? = emptyList(),
    artifactsLoadError: String? = null,
    onRetryArtifacts: () -> Unit = {},
    onNewArtifact: () -> Unit = {},
    onOpenArtifact: (ArtifactItem) -> Unit = {},
) {
    val c = rememberAgentColors()
    val haptics = rememberDuaHaptics()
    if (tab != "hub") {
        // API, Live Sites and Mail are demos, hidden for now
        // (DuaFeatures.agentMailApiSites, owner decision 14 Dec 2026).
        val demoTabs = DuaFeatures.agentMailApiSites
        val tabDefs = listOfNotNull(
            "overview" to stringResource(R.string.agent_overview_title),
            "artifacts" to stringResource(R.string.agent_artifacts_title),
            ("api" to stringResource(R.string.agent_workspace_tab_api)).takeIf { demoTabs },
            ("live_sites" to stringResource(R.string.agent_live_sites_title)).takeIf { demoTabs },
            ("mail" to stringResource(R.string.agent_mail_title)).takeIf { demoTabs },
        )
        var activeTab by rememberSaveable(tab) { mutableStateOf(tab) }
        val selectedIndex = tabDefs.indexOfFirst { it.first == activeTab }.coerceAtLeast(0)
        Column(modifier.fillMaxSize().background(c.body)) {
            AgentTop(c, hairline = false) {
                AgentAppBar(stringResource(R.string.agent_workspace_title), c, onBack, center = true) {
                    if (activeTab == "artifacts") {
                        DuaIconButton(
                            onClick = onNewArtifact,
                            contentDescription = stringResource(R.string.agent_artifacts_new),
                            primary = true,
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .padding(end = 12.dp)
                                .testTag("agent_artifacts_new"),
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null)
                        }
                    }
                }
            }
            SecondaryScrollableTabRow(
                selectedTabIndex = selectedIndex,
                containerColor = c.body,
                contentColor = c.primaryInk,
                edgePadding = 16.dp,
                indicator = {
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(selectedIndex, matchContentSize = false),
                        color = c.primaryInk,
                    )
                },
            ) {
                tabDefs.forEachIndexed { index, (tabKey, label) ->
                    val selected = index == selectedIndex
                    Tab(
                        selected = selected,
                        onClick = {
                            haptics.segmentTick()
                            activeTab = tabKey
                        },
                        selectedContentColor = c.primaryInk,
                        unselectedContentColor = c.ink2,
                        text = {
                            Text(
                                text = label,
                                style = t(13, 18, selected),
                            )
                        },
                    )
                }
            }
            when (activeTab) {
                "artifacts" -> DuaAgentArtifactsScreen(
                    modifier = Modifier.weight(1f),
                    onBack = onBack,
                    agentName = agentName,
                    artifacts = artifacts,
                    loadError = artifactsLoadError,
                    onRetry = onRetryArtifacts,
                    onNew = onNewArtifact,
                    onOpen = onOpenArtifact,
                    showTopBar = false,
                )
                "api" -> DuaAgentApiScreen(
                    modifier = Modifier.weight(1f),
                    onBack = onBack,
                    agentName = agentName,
                    showTopBar = false,
                )
                "live_sites" -> DuaAgentLiveSitesScreen(
                    modifier = Modifier.weight(1f),
                    onBack = onBack,
                    agentName = agentName,
                    showTopBar = false,
                )
                "mail" -> DuaAgentMailScreen(
                    modifier = Modifier.weight(1f),
                    onBack = onBack,
                    showTopBar = false,
                )
                else -> DuaAgentOverviewScreen(
                    modifier = Modifier.weight(1f),
                    onBack = onBack,
                    agentName = agentName,
                    agentId = agentId,
                    conversations = conversations,
                    onOpenConversation = onOpenConversation,
                    showTopBar = false,
                    // AgentItem carries no public URL, so this stays null and
                    // "View public profile" renders disabled instead of dead.
                    publicUrl = null,
                    onEditProfile = onOpenSettings,
                    onOpenChannels = if (DuaFeatures.demoConnectors) {
                        { onOpen(AgentWorkspaceDestination.Channels) }
                    } else {
                        null
                    },
                )
            }
        }
        return
    }
    val tapToOpen = stringResource(R.string.home_tap_to_open)
    var query by rememberSaveable { mutableStateOf("") }
    val shown = conversations.filter { query.isBlank() || it.title.contains(query.trim(), ignoreCase = true) }
    Column(modifier.fillMaxSize().background(c.body)) {
        // Dua Warm: Back circle + centred title.
        Box(Modifier.fillMaxWidth().background(c.topbar).statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
            DuaIconButton(onClick = onBack, contentDescription = stringResource(R.string.back), modifier = Modifier.align(Alignment.CenterStart)) {
                AgentIcon("back", 24.dp, c.ink)
            }
            Text(
                stringResource(R.string.agent_workspace_title),
                style = t(18, 24, true), color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.Center).padding(horizontal = 56.dp),
            )
        }
        LazyColumn(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .navigationBarsPadding(),
        ) {
            item(key = "workspace_header") {
            Column {
            Spacer(Modifier.height(10.dp))
            DuaCard(Modifier.padding(horizontal = 16.dp).fillMaxWidth()) {
                Row(
                    Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    DuaMark(size = 44.dp, contentDescription = stringResource(R.string.cd_avatar, agentName))
                    Column {
                        Text(agentName, style = t(16, 22, true), color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Row(
                            Modifier.minTouchTarget().clickable(role = Role.Button, onClick = onAgentHome),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(stringResource(R.string.agent_workspace_home_link), style = t(13, 18, true), color = c.primaryInk)
                            AgentIcon("arrow_up_right", 14.dp, c.primaryInk)
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(stringResource(R.string.agent_workspace_manage), style = t(10, 14, true), color = c.ink2, modifier = Modifier.padding(start = 16.dp))
            Spacer(Modifier.height(5.dp))
            // Demo tiles are hidden for now (DuaFeatures, owner decision 14 Dec 2026).
            val tiles = listOfNotNull(
                Triple("bars", stringResource(R.string.agent_overview_title), AgentWorkspaceDestination.Overview),
                Triple("channels", stringResource(R.string.agent_channels), AgentWorkspaceDestination.Channels)
                    .takeIf { DuaFeatures.demoConnectors },
                Triple("window", stringResource(R.string.agent_live_sites_title), AgentWorkspaceDestination.LiveSites)
                    .takeIf { DuaFeatures.agentMailApiSites },
                Triple("mail", stringResource(R.string.agent_mail_title), AgentWorkspaceDestination.Mail)
                    .takeIf { DuaFeatures.agentMailApiSites },
                Triple("layers", stringResource(R.string.agent_artifacts_title), AgentWorkspaceDestination.Artifacts),
                Triple("api", stringResource(R.string.agent_api_title), AgentWorkspaceDestination.AgentApi)
                    .takeIf { DuaFeatures.agentMailApiSites },
                Triple("book", stringResource(R.string.meeting_notes_title), AgentWorkspaceDestination.MeetingNotes)
                    .takeIf { DuaFeatures.meetings },
                Triple("check", stringResource(R.string.next_actions_title), AgentWorkspaceDestination.NextActions),
            )
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (rowTiles in tiles.chunked(3)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for ((icon, label, dest) in rowTiles) {
                            DuaCard(Modifier.weight(1f), onClick = { onOpen(dest) }) {
                                Column(
                                    Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(horizontal = 4.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
                                ) {
                                    AgentIcon(icon, 24.dp, c.primaryInk)
                                    Text(label, style = t(12, 16, true), color = c.ink, textAlign = TextAlign.Center, maxLines = 2)
                                }
                            }
                        }
                        // Keep tile widths equal on a short last row.
                        repeat(3 - rowTiles.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Text(stringResource(R.string.agent_workspace_chat), style = t(10, 14, true), color = c.ink2)
                Text(
                    conversations.size.toString(), style = t(11, 14), color = c.ink2,
                    modifier = Modifier.align(Alignment.TopEnd),
                )
            }
            Spacer(Modifier.height(5.dp))
            DuaSearchField(
                query = query,
                onQueryChange = { query = it },
                placeholder = stringResource(R.string.home_search_placeholder),
                modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
            )
            Spacer(Modifier.height(6.dp))
            }
            }
            if (shown.isEmpty()) {
                item(key = "workspace_empty") {
                    Text(
                        stringResource(R.string.agent_no_conversations), style = t(14, 20), color = c.ink2,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 20.dp),
                    )
                }
            } else {
                items(shown, key = { it.id }) { row ->
                    ConversationRow(
                        c = c,
                        title = row.title,
                        subtitle = chatRowSubtitle(row, tapToOpen),
                        time = formatChatTime(row.lastMessageAt),
                        onClick = { onOpenConversation(row.id, row.title) },
                        avatar = { DuaMark(size = 40.dp, contentDescription = stringResource(R.string.cd_avatar, row.title)) },
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 08  Overview
// ---------------------------------------------------------------------------

/**
 * SVG 08 — Overview, for any agent: [agentId] picks the avatar and
 * [agentName] fills the card and "Pick up where … left off".
 */
@Composable
fun DuaAgentOverviewScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    agentName: String = DUA_AI_TITLE,
    agentId: String = AGENT_CHAT_ID,
    conversations: List<ConversationItem> = emptyList(),
    onOpenConversation: (chatId: String, title: String) -> Unit = { _, _ -> },
    showTopBar: Boolean = true,
    /**
     * The agent's public URL, when the backend has one. Null (the only value
     * the app can supply today — `AgentItem` carries no URL field) leaves
     * "View public profile" disabled rather than opening a dead end.
     */
    publicUrl: String? = null,
    onShare: (() -> Unit)? = null,
    /** Opens Agent settings (nickname, description, photo). Null disables "Edit profile". */
    onEditProfile: (() -> Unit)? = null,
    onViewPublicProfile: (() -> Unit)? = null,
    /** Opens the agent's Channels screen. Null disables the "Channels" chip. */
    onOpenChannels: (() -> Unit)? = null,
) {
    val description = if (isOfficialAgentThread(agentId)) {
        stringResource(R.string.dua_ai_pinned_subtitle)
    } else {
        stringResource(R.string.agent_overview_description, agentName)
    }
    val tapToOpen = stringResource(R.string.home_tap_to_open)
    val c = rememberAgentColors()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val urlOpener = rememberUrlOpener()
    val shareText = stringResource(R.string.agent_share_text, agentName)
    val shareTitle = stringResource(R.string.agent_share)
    val shareFailedMsg = stringResource(R.string.agent_share_failed)
    // Share is the one action that needs no destination: the platform share
    // sheet is always available, so it is never disabled.
    val handleShare = onShare ?: {
        launchAgentShare(
            context = context,
            shareTitle = shareTitle,
            shareText = shareText,
            shareFailedMsg = shareFailedMsg,
            onError = { msg ->
                scope.launch {
                    snackbar.currentSnackbarData?.dismiss()
                    snackbar.showSnackbar(msg)
                }
            },
        )
    }
    val viewUrl = publicUrl?.takeIf { it.isNotBlank() }
    val canViewPublicProfile = onViewPublicProfile != null || viewUrl != null
    val handleViewPublicProfile: () -> Unit = onViewPublicProfile ?: {
        viewUrl?.let { urlOpener.open(it) }
    }
    val editEnabled = onEditProfile != null
    val channelsEnabled = onOpenChannels != null
    Box(modifier.fillMaxSize().background(c.body)) {
        Column(Modifier.fillMaxSize()) {
            if (showTopBar) {
                AgentTop(c, subtitle = stringResource(R.string.agent_overview_subtitle)) {
                    AgentAppBar(stringResource(R.string.agent_overview_title), c, onBack, center = true, icon = "bars")
                }
            }
            LazyColumn(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .navigationBarsPadding(),
            ) {
                item(key = "overview_header") {
                Column {
                Spacer(Modifier.height(15.dp))
                Box(
                    Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(208.dp).clip(TeamilyShapes.card)
                        .background(c.chrome).border(1.dp, c.border, TeamilyShapes.card),
                ) {
                    DuaMark(size = 52.dp, contentDescription = stringResource(R.string.cd_avatar, agentName), modifier = Modifier.offset(16.dp, 16.dp))
                    Text(stringResource(R.string.agent_overview_id_not_set), style = t(12, 16), color = c.ink2, modifier = Modifier.offset(80.dp, 14.dp))
                    Text(
                        agentName, style = t(18, 26, true), color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.offset(80.dp, 36.dp).padding(end = 96.dp),
                    )
                    Text(
                        description, style = t(14, 20), color = c.ink2, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.offset(y = 80.dp).fillMaxWidth().padding(horizontal = 16.dp),
                    )
                    Row(Modifier.offset(16.dp, 116.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(viewUrl ?: stringResource(R.string.agent_overview_url_not_set), style = t(12, 16), color = c.ink2)
                        AgentIcon("copy", 14.dp, c.ink2, Modifier.offset(y = 1.dp))
                    }
                    Box(
                        // Share sits 8dp above Edit / View public profile, so its 48dp
                        // box grows 2dp more upward and meets theirs without overlap.
                        Modifier.align(Alignment.TopEnd).padding(top = 108.dp, end = 16.dp).tap48(
                            handleShare,
                            Modifier.size(96.dp, 36.dp).clip(TeamilyShapes.capsule).background(c.body)
                                .border(1.dp, c.border, TeamilyShapes.capsule),
                            label = shareTitle,
                            shiftUp = 2.dp,
                        ),
                    ) {
                        AgentIcon("share", 20.dp, c.ink, Modifier.offset(14.dp, 8.dp))
                        Text(stringResource(R.string.agent_share), style = t(14, 20, true), color = c.ink, modifier = Modifier.offset(38.dp, 8.dp))
                    }
                    Row(
                        Modifier.offset(y = 152.dp).fillMaxWidth().padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(Modifier.weight(145.36f)) {
                            Row(
                                Modifier.tap48(
                                    { onEditProfile?.invoke() },
                                    Modifier.fillMaxWidth().height(40.dp).clip(TeamilyShapes.card)
                                        .background(c.button).alpha(if (editEnabled) 1f else 0.38f),
                                    label = stringResource(R.string.agent_overview_edit_profile),
                                    enabled = editEnabled,
                                ),
                                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AgentIcon("pencil", 18.dp, c.buttonInk)
                                Text(stringResource(R.string.agent_overview_edit_profile), style = t(13, 18, true), color = c.buttonInk, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Box(Modifier.weight(170.64f)) {
                            Row(
                                Modifier.tap48(
                                    handleViewPublicProfile,
                                    Modifier.fillMaxWidth().height(40.dp).clip(TeamilyShapes.card)
                                        .border(1.25.dp, c.ink, TeamilyShapes.card).alpha(if (canViewPublicProfile) 1f else 0.38f),
                                    label = stringResource(R.string.agent_overview_view_public_profile),
                                    enabled = canViewPublicProfile,
                                ),
                                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AgentIcon("arrow_up_right", 16.dp, c.ink)
                                Text(stringResource(R.string.agent_overview_view_public_profile), style = t(13, 18, true), color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
                // The heading takes the space LEFT of the chip and wraps there,
                // so a long agent name can never run under "Channels".
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Text(
                        stringResource(R.string.agent_overview_pick_up, agentName), style = t(20, 26, true), color = c.ink,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        Modifier.padding(top = 4.dp).tap48(
                            { onOpenChannels?.invoke() },
                            Modifier.size(112.dp, 36.dp).clip(TeamilyShapes.capsule).background(c.chrome)
                                .border(1.dp, c.border, TeamilyShapes.capsule).alpha(if (channelsEnabled) 1f else 0.38f),
                            label = stringResource(R.string.agent_channels),
                            enabled = channelsEnabled,
                        ),
                    ) {
                        AgentIcon("channels", 20.dp, c.wellInk, Modifier.offset(12.dp, 8.dp))
                        Text(stringResource(R.string.agent_channels), style = t(13, 20, true), color = c.ink, modifier = Modifier.offset(36.dp, 8.dp))
                    }
                }
                Spacer(Modifier.height(8.dp))
                }
                }
                if (conversations.isEmpty()) {
                    item(key = "overview_empty") {
                        Text(
                            stringResource(R.string.agent_no_conversations), style = t(14, 20), color = c.ink2,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 20.dp),
                        )
                    }
                } else {
                    items(conversations, key = { it.id }) { row ->
                        ConversationRow(
                            c = c,
                            title = row.title,
                            subtitle = chatRowSubtitle(row, tapToOpen),
                            time = formatChatTime(row.lastMessageAt),
                            onClick = { onOpenConversation(row.id, row.title) },
                            avatar = { DuaMark(size = 40.dp, contentDescription = stringResource(R.string.cd_avatar, row.title)) },
                        )
                    }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
    }
}

// ---------------------------------------------------------------------------
// 09  Artifacts (empty)
// ---------------------------------------------------------------------------

/** The type chips on an agent's artifacts folder, each with the backend `kind` it keeps. */
enum class AgentArtifactKind(val kind: String?) { All(null), Docs("document"), Code("code"), Web("website"), Images("image") }

/** True when [artifact] belongs under [filter]; an empty `kind` falls back to the type name. */
internal fun AgentArtifactKind.matches(artifact: ArtifactItem): Boolean {
    val wanted = kind ?: return true
    val actual = artifact.kind.ifBlank { artifact.type }.lowercase()
    return actual == wanted
}

/**
 * An agent's artifacts folder: a summary card,
 * type chips and the agent's files in one outlined card. [artifacts] null means
 * still loading; [loadError] shows a retry. [onNew] starts a chat to make one.
 */
@Composable
fun DuaAgentArtifactsScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    agentName: String = DUA_AI_TITLE,
    artifacts: List<ArtifactItem>? = emptyList(),
    loadError: String? = null,
    onRetry: () -> Unit = {},
    onNew: () -> Unit = {},
    onOpen: (ArtifactItem) -> Unit = {},
    showTopBar: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val space = LocalDuaGenAISpacing.current
    var filter by rememberSaveable { mutableStateOf(AgentArtifactKind.All) }
    val all = artifacts.orEmpty()
    val shown = all.filter { filter.matches(it) }
    Column(
        modifier
            .fillMaxSize()
            .background(scheme.background)
            .then(if (showTopBar) Modifier.statusBarsPadding() else Modifier)
            .navigationBarsPadding(),
    ) {
        if (showTopBar) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = space.lg, vertical = space.smd),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DuaIconButton(onClick = onBack, contentDescription = stringResource(R.string.back)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                }
                Text(
                    stringResource(R.string.agent_artifacts_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = scheme.onSurface,
                    modifier = Modifier.weight(1f).padding(horizontal = space.md),
                )
                DuaIconButton(
                    onClick = onNew,
                    contentDescription = stringResource(R.string.agent_artifacts_new),
                    primary = true,
                    modifier = Modifier.testTag("agent_artifacts_new"),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                }
            }
        }
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = space.lg, vertical = space.xs),
            verticalArrangement = Arrangement.spacedBy(space.lg),
        ) {
            DuaCard(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.padding(space.lg),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(space.md),
                ) {
                    Box(
                        Modifier.size(48.dp).background(scheme.primary, TeamilyShapes.md),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Outlined.Inventory2, contentDescription = null, tint = scheme.onPrimary)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(space.xs)) {
                        Text(
                            stringResource(R.string.agent_artifacts_subtitle),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = scheme.onSurface,
                        )
                        Text(
                            pluralStringResource(R.plurals.agent_artifacts_count, all.size, all.size, agentName),
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(space.smd),
            ) {
                AgentArtifactKind.entries.forEach { option ->
                    DuaChip(
                        label = stringResource(
                            when (option) {
                                AgentArtifactKind.All -> R.string.agent_artifacts_filter_all
                                AgentArtifactKind.Docs -> R.string.agent_artifacts_filter_docs
                                AgentArtifactKind.Code -> R.string.agent_artifacts_filter_code
                                AgentArtifactKind.Web -> R.string.agent_artifacts_filter_web
                                AgentArtifactKind.Images -> R.string.agent_artifacts_filter_images
                            },
                        ),
                        selected = filter == option,
                        onClick = { filter = option },
                        role = Role.RadioButton,
                    )
                }
            }
            Text(
                stringResource(R.string.agent_artifacts_files),
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = space.xs),
            )
            when {
                loadError != null -> Column(verticalArrangement = Arrangement.spacedBy(space.smd)) {
                    Text(loadError, style = MaterialTheme.typography.bodyMedium, color = scheme.error)
                    DuaButton(onClick = onRetry, variant = DuaButtonVariant.Outline) {
                        Text(stringResource(R.string.agent_artifacts_retry))
                    }
                }
                artifacts == null -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                shown.isEmpty() -> Text(
                    stringResource(R.string.agent_artifacts_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = space.xs),
                )
                else -> DuaCard(Modifier.fillMaxWidth()) {
                    Column {
                        shown.forEachIndexed { index, artifact ->
                            if (index > 0) DuaDivider()
                            AgentArtifactRow(artifact, onClick = { onOpen(artifact) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AgentArtifactRow(artifact: ArtifactItem, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val space = LocalDuaGenAISpacing.current
    val isDoc = AgentArtifactKind.Docs.matches(artifact)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = space.md, vertical = space.smd)
            .testTag("agent_artifact_${artifact.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(space.md),
    ) {
        Box(
            Modifier
                .size(40.dp)
                .background(if (isDoc) scheme.primaryContainer else scheme.surfaceVariant, TeamilyShapes.md),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                when {
                    isDoc -> Icons.Outlined.Description
                    AgentArtifactKind.Code.matches(artifact) -> Icons.Outlined.Code
                    AgentArtifactKind.Web.matches(artifact) -> Icons.Outlined.Language
                    AgentArtifactKind.Images.matches(artifact) -> Icons.Outlined.Image
                    else -> Icons.Outlined.Inventory2
                },
                contentDescription = null,
                tint = if (isDoc) scheme.primary else scheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                artifact.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                artifact.timestamp,
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
        )
    }
}

// ---------------------------------------------------------------------------
// 10  Agent API
// ---------------------------------------------------------------------------

@Composable
private fun ApiCard(c: AgentColors, icon: String, title: String, body: String, checked: Boolean, onToggle: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(TeamilyShapes.lg)
            .background(c.chrome)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Well(icon, c.well, c.ink)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    title,
                    style = t(15, 22, true),
                    color = c.ink,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AgentIcon("copy", 14.dp, c.ink2)
                    Text(
                        stringResource(if (checked) R.string.agent_api_status_on else R.string.agent_api_status_off),
                        style = t(12, 16),
                        color = if (checked) c.ink else c.ink2,
                    )
                }
            }
            Text(body, style = t(13, 18), color = c.ink2)
        }
        DuaSwitch(checked, onToggle, contentDescription = title)
    }
}

@Composable
private fun AgentApiTabRow(
    apiTabs: List<String>,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    c: AgentColors,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .selectableGroup()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        apiTabs.forEachIndexed { i, tab ->
            val selected = i == selectedTab
            UnderlinedTab(
                content = {
                    Text(
                        tab,
                        style = t(14, 20, selected),
                        color = if (selected) c.tabActive else c.tabIdle,
                    )
                },
                c = c,
                on = selected,
                onClick = { onSelectTab(i) },
            )
        }
    }
}

/** SVG 10 — Agent API, Setup tab. */
@Composable
fun DuaAgentApiScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    agentName: String = DUA_AI_TITLE,
    showTopBar: Boolean = true,
) {
    val c = rememberAgentColors()
    val toggles = remember { mutableStateMapOf<String, Boolean>() }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val apiTabs = listOf(
        stringResource(R.string.agent_api_tab_setup),
        stringResource(R.string.agent_api_tab_conversations),
        stringResource(R.string.agent_api_tab_call_log),
        stringResource(R.string.agent_api_tab_keys),
        stringResource(R.string.agent_api_tab_site_access),
    )
    Column(modifier.fillMaxSize().background(c.body)) {
        if (showTopBar) {
            AgentTop(
                c,
                subtitle = stringResource(R.string.agent_api_subtitle, agentName),
                below = { AgentApiTabRow(apiTabs, selectedTab, { selectedTab = it }, c) },
            ) {
                AgentAppBar(stringResource(R.string.agent_api_title), c, onBack, center = true, icon = "api") {
                    AgentIcon("book", 24.dp, c.ink, Modifier.align(Alignment.CenterEnd).padding(end = 16.dp))
                }
            }
        } else {
            AgentApiTabRow(apiTabs, selectedTab, { selectedTab = it }, c)
            Hairline(c)
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding()) {
            if (selectedTab != 0) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 32.dp, vertical = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Well("api", c.well, c.wellInk, size = 48.dp, iconSize = 24.dp)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        apiTabs.getOrElse(selectedTab) { apiTabs.first() },
                        style = t(18, 26, true),
                        color = c.ink,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        stringResource(R.string.agent_mail_coming_soon),
                        style = t(14, 20),
                        color = c.ink2,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                Spacer(Modifier.height(12.dp))
                Text(
                    stringResource(R.string.agent_api_section_website_title),
                    style = t(18, 26, true),
                    color = c.ink,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    stringResource(R.string.agent_api_section_website_subtitle, agentName),
                    style = t(13, 18),
                    color = c.ink2,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                Spacer(Modifier.height(10.dp))
                ApiCard(
                    c,
                    "bubble",
                    stringResource(R.string.agent_api_card_widget_title),
                    stringResource(R.string.agent_api_card_widget_body),
                    toggles["widget"] == true,
                ) { toggles["widget"] = it }
                Spacer(Modifier.height(20.dp))
                Text(
                    stringResource(R.string.agent_api_section_programs_title),
                    style = t(18, 26, true),
                    color = c.ink,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    stringResource(R.string.agent_api_section_programs_subtitle),
                    style = t(13, 18),
                    color = c.ink2,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                Spacer(Modifier.height(10.dp))
                ApiCard(
                    c,
                    "braces",
                    stringResource(R.string.agent_api_card_rest_title),
                    stringResource(R.string.agent_api_card_rest_body, agentName),
                    toggles["rest"] == true,
                ) { toggles["rest"] = it }
                Spacer(Modifier.height(10.dp))
                ApiCard(
                    c,
                    "robot",
                    stringResource(R.string.agent_api_card_mcp_title),
                    stringResource(R.string.agent_api_card_mcp_body, agentName),
                    toggles["mcp"] == true,
                ) { toggles["mcp"] = it }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 11 / 12  Live Sites (empty), Mail (coming soon)
// ---------------------------------------------------------------------------

/** SVG 11 — Live Sites empty state. */
@Composable
fun DuaAgentLiveSitesScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    agentName: String = DUA_AI_TITLE,
    showTopBar: Boolean = true,
) {
    val c = rememberAgentColors()
    Column(modifier.fillMaxSize().background(c.body)) {
        if (showTopBar) {
            AgentTop(c, subtitle = stringResource(R.string.agent_live_sites_subtitle, agentName)) {
                AgentAppBar(stringResource(R.string.agent_live_sites_title), c, onBack, center = true, icon = "window")
            }
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 32.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                Modifier.size(64.dp).clip(TeamilyShapes.lg).background(c.emptyIconBg),
                contentAlignment = Alignment.Center,
            ) { AgentIcon("window", 28.dp, c.wellInk) }
            Spacer(Modifier.height(16.dp))
            Text(
                stringResource(R.string.agent_live_sites_empty_title),
                style = t(18, 26, true),
                color = c.ink,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.agent_live_sites_empty_body, agentName),
                style = t(14, 20),
                color = c.ink2,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 300.dp),
            )
        }
    }
}

/** SVG 12 — Mail, coming soon on mobile. */
@Composable
fun DuaAgentMailScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    showTopBar: Boolean = true,
) {
    val c = rememberAgentColors()
    Column(modifier.fillMaxSize().background(c.body)) {
        if (showTopBar) {
            AgentTop(c, hairline = false) {
                AgentAppBar(stringResource(R.string.agent_mail_title), c, onBack, center = true, icon = "mail")
            }
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 32.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                Modifier.size(72.dp).clip(CircleShape).background(c.emptyIconBg),
                contentAlignment = Alignment.Center,
            ) { AgentIcon("mail", 28.dp, c.wellInk) }
            Spacer(Modifier.height(20.dp))
            Text(
                stringResource(R.string.agent_mail_coming_soon),
                style = t(20, 28, true),
                color = c.ink,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.agent_mail_subtitle),
                style = t(14, 20),
                color = c.ink2,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                stringResource(R.string.agent_mail_mobile_note),
                style = t(13, 18),
                color = c.ink2,
                textAlign = TextAlign.Center,
            )
        }
    }
}

// ---------------------------------------------------------------------------
// 13  New Group
// ---------------------------------------------------------------------------

private val GROUP_AGENTS = listOf(
    TeamilyLightPalette.tileYellow to "Finance Assistant",
    TeamilyMarks.assistantSlides to "Slides Assistant",
    TeamilyLightPalette.tileCyan to "Webpage Developer",
    TeamilyMarks.assistantTravel to "Travel Planner",
    TeamilyLightPalette.tileMint to "Health Assistant",
)

/**
 * Dua Warm AgentSettingsScreen: edit an agent's photo, nickname and description. Save stays disabled
 * until something changes; [onSave] returns true when it was stored (the caller then goes back).
 */
@Composable
fun DuaAgentSettingsScreen(
    agentId: String,
    agentName: String,
    description: String,
    avatar: String?,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onSave: suspend (name: String, description: String, avatar: String) -> Boolean = { _, _, _ -> true },
) {
    val scheme = MaterialTheme.colorScheme
    val initialLook = avatar ?: AgentLook.fromSeed(agentId).encode()
    var name by rememberSaveable { mutableStateOf(agentName) }
    var about by rememberSaveable { mutableStateOf(description) }
    var look by rememberSaveable { mutableStateOf(initialLook) }
    var lookSheet by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val failedMsg = stringResource(R.string.agent_settings_save_failed)
    val changed = name.trim() != agentName || about.trim() != description || look != initialLook
    val canSave = changed && name.trim().isNotEmpty() && !saving
    Box(modifier.fillMaxSize().background(scheme.background)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
                DuaIconButton(
                    onClick = onBack,
                    contentDescription = stringResource(R.string.back),
                    modifier = Modifier.align(Alignment.CenterStart),
                ) { AgentIcon("back", 24.dp, scheme.onSurface) }
                Text(
                    stringResource(R.string.agent_settings_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = scheme.onBackground,
                )
                DuaButton(
                    onClick = {
                        saving = true
                        scope.launch {
                            val ok = try {
                                onSave(name.trim(), about.trim(), look)
                            } catch (e: kotlinx.coroutines.CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                false
                            }
                            saving = false
                            if (ok) onBack() else snackbar.showSnackbar(failedMsg)
                        }
                    },
                    enabled = canSave,
                    modifier = Modifier.align(Alignment.CenterEnd).sizeIn(minHeight = 48.dp).testTag("agent_settings_save"),
                ) { Text(stringResource(R.string.agent_settings_save)) }
            }
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).imePadding().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val avatarCd = stringResource(R.string.cd_avatar, agentName)
                    Box {
                        if (agentId == AGENT_CHAT_ID && look == initialLook && avatar == null) {
                            DuaMark(size = 96.dp, contentDescription = avatarCd)
                        } else {
                            DuaAvatar(seed = agentId, avatar = look, size = 96.dp, modifier = Modifier.semantics { contentDescription = avatarCd })
                        }
                        DuaIconButton(
                            onClick = { lookSheet = true },
                            contentDescription = stringResource(R.string.agent_settings_change_photo),
                            modifier = Modifier.align(Alignment.BottomEnd).offset(x = 8.dp, y = 8.dp),
                        ) { Icon(Icons.Filled.Edit, contentDescription = null, tint = scheme.onSurface, modifier = Modifier.size(20.dp)) }
                    }
                    TextButton(onClick = { lookSheet = true }, modifier = Modifier.sizeIn(minHeight = 48.dp)) {
                        Text(stringResource(R.string.agent_settings_change_photo), color = scheme.primary)
                    }
                }
                Text(
                    stringResource(R.string.agent_settings_basic_info).uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                )
                Text(stringResource(R.string.agent_settings_nickname), style = MaterialTheme.typography.titleMedium, color = scheme.onSurface)
                DuaTextField(
                    value = name,
                    onValueChange = { name = it.replace('\n', ' ').take(CreateAgentNameMaxChars) },
                    modifier = Modifier.fillMaxWidth().testTag("agent_settings_name"),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                )
                Text(stringResource(R.string.agent_settings_description), style = MaterialTheme.typography.titleMedium, color = scheme.onSurface)
                DuaTextField(
                    value = about,
                    onValueChange = { about = it.take(500) },
                    modifier = Modifier.fillMaxWidth().testTag("agent_settings_description"),
                    minLines = 4,
                )
            }
        }
        if (lookSheet) {
            Dialog(
                onDismissRequest = { lookSheet = false },
                properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
            ) {
                AvatarEditorScreen(
                    initial = agentShapeKey(look) ?: look,
                    botSeed = agentId,
                    onSave = { picked ->
                        lookSheet = false
                        look = toAgentAvatar(picked)
                    },
                    onCancel = { lookSheet = false },
                )
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp))
    }
}

/**
 * Dua Warm AgentNewGroupScreen: Close circle, centred title and Create; the shared segmented control
 * (Custom Group / AI Agent Team); an optional group name; "Selected 1"; and a picker card with search,
 * Agents / Friends tabs and one row per agent.
 */
@Composable
fun DuaAgentNewGroupScreen(
    modifier: Modifier = Modifier,
    onClose: () -> Unit = {},
    /**
     * Called with the name the user typed, trimmed. The field is a real input so a group named
     * "Q4 Planning" is created as "Q4 Planning", not a hardcoded title.
     */
    onCreate: (String) -> Unit = {},
    /** The agent the group starts with ("Selected 1"). */
    agentId: String = AGENT_CHAT_ID,
    agentName: String = DUA_AI_TITLE,
) {
    val scheme = MaterialTheme.colorScheme
    var query by rememberSaveable { mutableStateOf("") }
    // Survives rotation and process death, like every other field on this screen.
    var groupName by rememberSaveable { mutableStateOf("") }
    var isAiTeam by rememberSaveable { mutableStateOf(false) }
    Box(modifier.fillMaxSize().background(scheme.background)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
                DuaIconButton(
                    onClick = onClose,
                    contentDescription = stringResource(R.string.close),
                    modifier = Modifier.align(Alignment.CenterStart),
                ) { AgentIcon("close", 24.dp, scheme.onSurface) }
                Text(
                    stringResource(R.string.agent_new_group_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = scheme.onBackground,
                )
                DuaButton(
                    onClick = { onCreate(groupName.trim()) },
                    modifier = Modifier.align(Alignment.CenterEnd).sizeIn(minHeight = 48.dp),
                ) { Text(stringResource(R.string.agent_new_group_create)) }
            }
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                DuaSegmentedControl(
                    segments = listOf(
                        DuaSegment(stringResource(R.string.agent_new_group_custom)),
                        DuaSegment(stringResource(R.string.agent_new_group_ai_team)),
                    ),
                    selectedIndex = if (isAiTeam) 1 else 0,
                    onSelect = { isAiTeam = it == 1 },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.agent_new_group_name_label), style = MaterialTheme.typography.titleMedium, color = scheme.onSurface)
                    DuaTextField(
                        value = groupName,
                        onValueChange = { groupName = it },
                        modifier = Modifier.weight(1f).testTag("new_group_name"),
                        singleLine = true,
                        placeholder = { Text(stringResource(R.string.agent_new_group_name_hint)) },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { onCreate(groupName.trim()) }),
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.agent_new_group_selected_one), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                    DuaMark(size = 36.dp, contentDescription = stringResource(R.string.cd_avatar, agentName))
                }
                DuaCard(Modifier.fillMaxWidth()) {
                    Column {
                        DuaSearchField(
                            query = query,
                            onQueryChange = { query = it },
                            placeholder = stringResource(R.string.home_search_placeholder),
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp).fillMaxWidth(),
                        )
                        Row(Modifier.fillMaxWidth()) {
                            GroupPickerTab(stringResource(R.string.agent_new_group_tab_agents), GROUP_AGENTS.size.toString(), selected = true, Modifier.weight(1f))
                            GroupPickerTab(stringResource(R.string.agent_new_group_tab_friends), stringResource(R.string.agent_new_group_friends_count), selected = false, Modifier.weight(1f))
                        }
                        for ((fill, name) in GROUP_AGENTS.filter { it.second != agentName && (query.isBlank() || it.second.contains(query.trim(), ignoreCase = true)) }) {
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(Modifier.size(20.dp).border(1.5.dp, scheme.onSurfaceVariant, CircleShape))
                                DuaBadgedAvatar(ring = scheme.surface, miniBadge = true, size = 32.dp, mini = {
                                    Box(Modifier.fillMaxSize().clip(CircleShape).background(TeamilyLightPalette.logoMint), contentAlignment = Alignment.Center) {
                                        AgentIcon("glyph", 9.dp, TeamilyLightPalette.tileInk, strokeWidth = 1.2f)
                                    }
                                }) {
                                    Box(Modifier.fillMaxSize().background(fill), contentAlignment = Alignment.Center) {
                                        AgentIcon("glyph", 17.6.dp, TeamilyLightPalette.tileInk, strokeWidth = 1.5f)
                                    }
                                }
                                Text(name, style = MaterialTheme.typography.titleMedium, color = scheme.onSurface)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** One tab of the New Group picker: label and count, a 2dp brand underline when selected. */
@Composable
private fun GroupPickerTab(label: String, count: String, selected: Boolean, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier.heightIn(min = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                label,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal),
                color = if (selected) scheme.onSurface else scheme.onSurfaceVariant,
            )
            Text(count, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
        }
        Box(Modifier.fillMaxWidth().height(2.dp).background(if (selected) scheme.primary else Color.Transparent))
    }
}

// ---------------------------------------------------------------------------
// Previews — light + dark for each approved SVG (390 × 844)
// ---------------------------------------------------------------------------

@Preview(name = "Agent 01 · Profile — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun Agent01ProfileLight() = DuaGenAITheme(darkTheme = false) { DuaAgentProfileScreen() }

@Preview(name = "Agent 01 · Profile — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun Agent01ProfileDark() = DuaGenAITheme(darkTheme = true) { DuaAgentProfileScreen() }

@Preview(name = "Agent 02 · Profile scrolled — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun Agent02ProfileScrolledLight() = DuaGenAITheme(darkTheme = false) { DuaAgentProfileScreen(initialScrollToEnd = true) }

@Preview(name = "Agent 02 · Profile scrolled — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun Agent02ProfileScrolledDark() = DuaGenAITheme(darkTheme = true) { DuaAgentProfileScreen(initialScrollToEnd = true) }

@Preview(name = "Agent 03 · More sheet — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun Agent03MoreSheetLight() = DuaGenAITheme(darkTheme = false) { DuaAgentProfileScreen(initialSheetOpen = true) }

@Preview(name = "Agent 03 · More sheet — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun Agent03MoreSheetDark() = DuaGenAITheme(darkTheme = true) { DuaAgentProfileScreen(initialSheetOpen = true) }

@Preview(name = "Agent 04 · Skills expanded — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun Agent04SkillsExpandedLight() = DuaGenAITheme(darkTheme = false) { DuaAgentProfileScreen(initialSkillsExpanded = true, initialScrollToEnd = true) }

@Preview(name = "Agent 04 · Skills expanded — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun Agent04SkillsExpandedDark() = DuaGenAITheme(darkTheme = true) { DuaAgentProfileScreen(initialSkillsExpanded = true, initialScrollToEnd = true) }

@Preview(name = "Agent 05 · Connectors expanded — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun Agent05ConnectorsExpandedLight() = DuaGenAITheme(darkTheme = false) { DuaAgentProfileScreen(initialConnectorsExpanded = true, initialScrollToEnd = true) }

@Preview(name = "Agent 05 · Connectors expanded — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun Agent05ConnectorsExpandedDark() = DuaGenAITheme(darkTheme = true) { DuaAgentProfileScreen(initialConnectorsExpanded = true, initialScrollToEnd = true) }

@Preview(name = "Agent 06 · Connect App — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun Agent06ConnectAppLight() = DuaGenAITheme(darkTheme = false) { DuaAgentConnectAppScreen() }

@Preview(name = "Agent 06 · Connect App — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun Agent06ConnectAppDark() = DuaGenAITheme(darkTheme = true) { DuaAgentConnectAppScreen() }

@Preview(name = "Agent 07 · Agent workspace — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun Agent07AgentWorkspaceLight() = DuaGenAITheme(darkTheme = false) { DuaAgentWorkspaceScreen() }

@Preview(name = "Agent 07 · Agent workspace — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun Agent07AgentWorkspaceDark() = DuaGenAITheme(darkTheme = true) { DuaAgentWorkspaceScreen() }

@Preview(name = "Agent 08 · Overview — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun Agent08OverviewLight() = DuaGenAITheme(darkTheme = false) { DuaAgentOverviewScreen() }

@Preview(name = "Agent 08 · Overview — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun Agent08OverviewDark() = DuaGenAITheme(darkTheme = true) { DuaAgentOverviewScreen() }

@Preview(name = "Agent 09 · Artifacts — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun Agent09ArtifactsLight() = DuaGenAITheme(darkTheme = false) { DuaAgentArtifactsScreen() }

@Preview(name = "Agent 09 · Artifacts — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun Agent09ArtifactsDark() = DuaGenAITheme(darkTheme = true) { DuaAgentArtifactsScreen() }

@Preview(name = "Agent 10 · Agent API — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun Agent10AgentApiLight() = DuaGenAITheme(darkTheme = false) { DuaAgentApiScreen() }

@Preview(name = "Agent 10 · Agent API — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun Agent10AgentApiDark() = DuaGenAITheme(darkTheme = true) { DuaAgentApiScreen() }

@Preview(name = "Agent 11 · Live Sites — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun Agent11LiveSitesLight() = DuaGenAITheme(darkTheme = false) { DuaAgentLiveSitesScreen() }

@Preview(name = "Agent 11 · Live Sites — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun Agent11LiveSitesDark() = DuaGenAITheme(darkTheme = true) { DuaAgentLiveSitesScreen() }

@Preview(name = "Agent 12 · Mail — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun Agent12MailLight() = DuaGenAITheme(darkTheme = false) { DuaAgentMailScreen() }

@Preview(name = "Agent 12 · Mail — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun Agent12MailDark() = DuaGenAITheme(darkTheme = true) { DuaAgentMailScreen() }

@Preview(name = "Agent 13 · New Group — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun Agent13NewGroupLight() = DuaGenAITheme(darkTheme = false) { DuaAgentNewGroupScreen() }

@Preview(name = "Agent 13 · New Group — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun Agent13NewGroupDark() = DuaGenAITheme(darkTheme = true) { DuaAgentNewGroupScreen() }

@Preview(name = "AgentChatHeaderPill · short — light", showBackground = true, widthDp = 390)
@Composable
private fun AgentChatHeaderPillShortLightPreview() = DuaGenAITheme(darkTheme = false) {
    AgentChatHeaderPill(
        agentId = "agent_dua",
        name = "Dua",
        onBack = {},
        onOpenProfile = {},
        onOpenWorkspace = {},
    )
}

@Preview(name = "AgentChatHeaderPill · long — dark", showBackground = true, widthDp = 390)
@Composable
private fun AgentChatHeaderPillLongDarkPreview() = DuaGenAITheme(darkTheme = true) {
    AgentChatHeaderPill(
        agentId = "agent_dua",
        name = "Dua Gen AI Enterprise Assistant",
        onBack = {},
        onOpenProfile = {},
        onOpenWorkspace = {},
    )
}

@Preview(name = "tap48 — light", showBackground = true)
@Composable
private fun Tap48Preview() = DuaGenAITheme(darkTheme = false) {
    val c = rememberAgentColors()
    Box(
        modifier = Modifier
            .background(c.body)
            .padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .tap48(
                    onClick = {},
                    visual = Modifier
                        .height(36.dp)
                        .clip(TeamilyShapes.capsule)
                        .background(c.plusFill),
                    label = stringResource(R.string.create_agent_action),
                )
                .padding(horizontal = 18.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                stringResource(R.string.create_agent_action),
                style = t(16, 22, true),
                color = c.plusIcon,
            )
        }
    }
}
