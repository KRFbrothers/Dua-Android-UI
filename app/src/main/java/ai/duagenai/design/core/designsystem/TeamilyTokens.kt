package ai.duagenai.design.core.designsystem

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/* ============================================================================
 *  `@dua` Warm Paper + Brand Clay tokens (owner decision 18 Dec 2026)
 *
 *  The ONLY place the palette colours live. Screens read them via
 *  [teamilyPalette] and never declare their own `Color(0x...)`.
 *
 *  Source of truth: the `@dua` palette (Warm Paper canvas, Brand Clay, Ember),
 *  raw values in `Color.kt`. Text-safe Clay rule: white text never sits on
 *  Clay #D97757 (3.12:1), so the light primary is #C0502B.
 *    brand   Clay #D97757 · Ember #FFA359 · brandGradient Clay -> Ember
 *    light   canvas #FAF9F5 · card #FFFFFF · muted #ECEAE7 · hairline #E3DACC
 *            accent #C0502B (white 4.75:1) · soft tint #F6E3DB · ink #141413
 *            brand text #9A4122 (6.32:1 on paper, 5.37:1 on the soft tint)
 *    dark    canvas #141413 · surface #1E1E1C / #262624 · hairline #3A3A37
 *            accent #D97757 with ink #141413 (5.9:1) · tint #362219
 *            brand text Ember #FFA359 (9.34:1) · strong border #696964
 *
 *  Compose has no backdrop blur, so the "frosted" dock is the opaque-ish
 *  `bottomnavBg` fill plus a 1dp `borderGradient` edge — no faked blur.
 * ==========================================================================*/

data class TeamilyPalette(
    val bgCanvas: Color,
    /** Canvas `layer-base`: the layer under the rounded sheet; the top bar sits on it. */
    val bgLayerBase: Color,
    /** Translucent fill of the floating Dua AI composer. */
    val bgGlass: Color,
    val bgCanvasTop: Color,
    val bgCanvasBottom: Color,
    val bgCanvasGradient: Brush,
    val bgSurface: Color,
    val surfaceGradient: Brush,
    val bgElevated: Color,
    val cardGradient: Brush,
    val borderGradient: Brush,
    /**
     * Fill of the official agent hero card (Dua AI).
     *
     * Its own token, NOT an alias of [navSelected]: the two used to share the
     * raw soft-tint constant, so a change to the nav pill's selected
     * state would have repainted the hero card too. They are now independent
     * in both themes.
     */
    val cardHeroColor: Color,
    /**
     * Fill of the Tool & Skill Configuration summary card (LiveFlows).
     *
     * Split out of [cardHeroColor] when the home hero card got its own tint:
     * this card is a different surface and must keep rendering exactly as it
     * did, so it holds the soft tint (`DuagenAIClaySoft`).
     */
    val cardSummaryColor: Color,
    /** Soft rim on the official agent hero card: 0.5dp Color(0x18AEBBB1). */
    val heroCardBorder: Color,
    val surfaceRecessed: Color,
    val statusbarBg: Color,
    val topbarBg: Color,
    /** Chat composer and chat header pill fill. */
    val composerBg: Color,
    /** 1dp edge on the chat header pill, the composer and the scroll-down button. */
    val chromeEdge: Color,
    /** The composer's "Auto" agent-mode chip fill. */
    val composerChip: Color,
    /** Agents tab header band: title, tabs and search. */
    val listHeader: Color,
    /** Agents tab canvas below the header divider. */
    val listCanvas: Color,
    /** 1dp line between the Agents header band and the list. */
    val listDivider: Color,
    /** Agents, team and automation card fill. */
    val listCard: Color,
    /** 1dp edge on [listCard]. */
    val listCardEdge: Color,
    /** Agents tab search pill fill. */
    val searchFill: Color,
    /** Outlined pill buttons on list cards ("Chat", "Create") and tag chips: fill. */
    val pillFill: Color,
    /** Underline under the active Agents sub-tab. */
    val tabIndicator: Color,
    /** Pastel circles behind agent avatars, picked per agent. Same in both themes. */
    val avatarTints: List<Color>,
    /** The "+N" circle closing a team card's avatar stack, and its label. */
    val stackMore: Color,
    val stackMoreInk: Color,
    /** The soft circle behind an Automations starter template's glyph. */
    val templateIconFill: Color,
    /** Space header's Artifact | Memory segmented control: selected pill and its 1dp track edge (none in light). */
    val segmentOn: Color,
    val segmentEdge: Color,
    /** A saved (bookmarked) artifact's filled bookmark. Same in both themes. */
    val bookmarkOn: Color,
    /** Space Memory canvas, and the round fill behind a memory row's page glyph (none in light). */
    val memoryCanvas: Color,
    /** The four Memory shortcut cards' tiles (Profile, Next Actions, Artifacts, Meetings). */
    val memoryTileProfile: Color,
    val memoryTileActions: Color,
    val memoryTileArtifacts: Color,
    val memoryTileMeetings: Color,
    /** Glyph on a white-ink tile, and on a light tile (Next Actions; Meetings in dark). */
    val memoryTileInk: Color,
    val memoryTileInkDark: Color,
    /** Memory topic group header (chevron, label, count). */
    val memorySection: Color,
    /** Sidebar divider (above HISTORY). */
    val drawerDivider: Color,
    val bottomnavBg: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val border: Color,
    /** Light `--nv-neutral-300`. The spec gives no dark value, so dark is null. */
    val borderStrong: Color?,
    val chromeFill: Color,
    val plusFill: Color,
    val plusIcon: Color,
    val navSelected: Color,
    val navSelectedContent: Color,
    /** Dua Warm `surface-muted`: fill of the selected tab in the 5-tab dock. */
    val navTabFill: Color,
    /** Dua Warm `action-black` / `on-action`: the Dua AI composer's voice and send circle. */
    val actionBlack: Color,
    val onAction: Color,
    val accent: Color,
    val accentHover: Color,
    val accentPressed: Color,
    val accentSoft: Color,
    val accentContrast: Color,
    /**
     * Brand colour for TEXT (links, badges, status lines), not for fills.
     * Light uses Clay ink #9A4122 (6.32:1 on paper). Dark uses Ember #FFA359
     * (9.34:1 on #141413), because Clay #D97757 text on the light canvas is
     * only 2.96:1, below the 4.5:1 text minimum.
     */
    val accentText: Color,
    val logoMint: Color,
    val gradientStart: Color,
    val gradientEnd: Color,
    val brandGradient: Brush,
    val sendButton: Color,
    val sendButtonIcon: Color,
    val danger: Color,
    val dangerSoft: Color,
    val dangerInk: Color,
    val primarySoft: Color,
    val primaryInk: Color,
    val fieldEdge: Color,
    val tileCyan: Color,
    val tileYellow: Color,
    val tileViolet: Color,
    val tileMint: Color,
    val tileInk: Color,
    /**
     * Create Agent swatch: brown. Same value in light and dark, like the other
     * tiles.
     *
     * `#926343`, not the original `#8B5E3C`: the swatch is a filled dot on the
     * screen canvas, and the old value measured 2.92:1 against the dark canvas
     * of the time, under the 3:1 WCAG 1.4.11 floor for a UI component. This one
     * is 3.59:1 on the dark canvas (`#141413`) and 4.88:1 on the light one (`#FAF9F5`).
     */
    val tileBrown: Color,
    /** Create Agent swatch: red. */
    val tileRed: Color,
    /** Create Agent swatch: blue. */
    val tileBlue: Color,
    /** Create Agent swatch: pink. */
    val tilePink: Color,
    /** `--nv-atmosphere-deep`: the radial glow colour at 8% / 92%. */
    val atmosphereDeep: Color,
    /** Where the glow reaches transparent, as a fraction of the CSS farthest-corner ellipse. */
    val atmosphereStop: Float,
    /** Active Skills / MCP Tools glyph in the composer. Light text-safe Clay; dark Ember. */
    val toolActive: Color,
    /** Unread dot on a dock tab: light text-safe Clay, dark Ember. */
    val notificationDot: Color,
    /** `--nv-notification-outline`: the ring around [notificationDot]. */
    val notificationOutline: Color,
    /** Ring around the agent-home avatar online dot. Reference header #1D2220. */
    val avatarOnlineRing: Color,
    /** `--nv-shadow-resting` colours for glass cards. */
    val restingShadowAmbient: Color,
    val restingShadowSpot: Color,
    /** Brand glow under primary CTAs. Null disables it. */
    val primaryGlowAmbient: Color?,
    val primaryGlowSpot: Color?,
)

val TeamilyDarkPalette = TeamilyPalette(
    bgLayerBase = DuagenAILayerBaseDark,
    bgGlass = DuagenAIGlassDark,
    // `@dua` dark canvas #141413.
    bgCanvas = DuagenAICanvasDark,
    bgCanvasTop = DuagenAICanvasDark,
    bgCanvasBottom = DuagenAICanvasDark,
    bgCanvasGradient = Brush.verticalGradient(
        listOf(DuagenAICanvasDark, DuagenAICanvasDark, DuagenAICanvasDark),
    ),
    // `@dua` dark surface #1E1E1C. Same colour as `listCard` below.
    // Cards are told apart from the #141413 canvas by their hairline border.
    bgSurface = DuagenAISurfaceDarkCard,
    // --nv-glass-2-surface dark
    surfaceGradient = Brush.verticalGradient(
        0f to Color(0xBD2E2D2A),
        0.48f to Color(0xA3222220),
        1f to Color(0x941A1A18),
    ),
    // Elevated surface (dark).
    bgElevated = DuagenAISurfaceDarkHigh,
    // --nv-glass-surface dark
    cardGradient = Brush.verticalGradient(
        listOf(
            Color(0xCC262624),
            Color(0xAD1A1A18),
        ),
    ),
    // Edge dark: #ADADB1 at 0x5C -> #4A4945.
    borderGradient = Brush.linearGradient(
        listOf(
            Color(0x5CADADB1),
            Color(0xFF4A4945),
        ),
    ),
    // Hero pinned card fill (dark): the `@dua` dark tint #362219.
    cardHeroColor = DuagenAIHeroFill,
    // Summary card keeps the value it had before the hero tint split.
    cardSummaryColor = DuagenAIClaySoftDark,
    heroCardBorder = Color(0x18ADADB1),
    // Recessed search field, one step under the canvas.
    surfaceRecessed = Color(0xFF10100F),
    // Header sits on the canvas, so it matches it (no band at the top).
    statusbarBg = DuagenAICanvasDark,
    topbarBg = DuagenAICanvasDark,
    // Chat composer and header pill, approved Chat design.
    composerBg = DuagenAISurfaceDarkCard,
    chromeEdge = Color(0xFF45443F),
    composerChip = DuagenAICanvasDark,
    listHeader = DuagenAISurfaceDarkCard,
    listCanvas = Color(0xFF10100F),
    listDivider = DuagenAISurfaceDarkHighest,
    listCard = DuagenAISurfaceDarkCard,
    listCardEdge = Color(0xFF45443F),
    searchFill = Color(0xFF1A1A18),
    pillFill = DuagenAICanvasDark,
    tabIndicator = DuagenAIEmber,
    stackMore = DuagenAISurfaceDarkHighest,
    stackMoreInk = DuagenAIInkDark,
    templateIconFill = Color(0xFF34322E),
    segmentOn = Color(0xFF45443F),
    segmentEdge = Color(0xFF45443F),
    bookmarkOn = Color(0xFFF5B200),
    memoryCanvas = Color(0xFF1A1A18),
    memoryTileProfile = Color(0xFF00B4D8),
    memoryTileActions = Color(0xFFFFD100),
    memoryTileArtifacts = Color(0xFF9D4EDD),
    memoryTileMeetings = Color(0xFFA2E4B6),
    memoryTileInk = Color(0xFFFFFFFF),
    memoryTileInkDark = Color(0xFF1A1A1A),
    memorySection = DuagenAISecondaryDark,
    drawerDivider = DuagenAISurfaceDarkHighest,
    avatarTints = listOf(Color(0xFFFCE5A6), Color(0xFFCBEBF7), Color(0xFFF7D1DF), Color(0xFFCFE6FB), Color(0xFFF7D6EE), Color(0xFFD7F5E7)),
    // Floating dark dock fill: the `@dua` dark surface.
    bottomnavBg = DuagenAISurfaceDarkCard,
    // `@dua` paper text on ink: 17.5:1.
    textPrimary = DuagenAIInkDark,
    // Secondary text #ADADB1: 7.47:1 on the dark surface.
    textSecondary = DuagenAIInk2Dark,
    // Glass rim dark: #D6D4CE at 0x38.
    border = Color(0x38D6D4CE),
    borderStrong = null,
    // Filter circle / round icon button fill.
    chromeFill = DuagenAISurfaceDarkHighest,
    // Header add button: Clay fill, ink glyph (5.9:1).
    plusFill = DuagenAIClay,
    plusIcon = DuagenAIClayDarkOn,
    // Selected tab bubble #45443F with an Ember label (4.94:1).
    navSelected = Color(0xFF45443F),
    navSelectedContent = DuagenAIEmber,
    navTabFill = DuagenAISurfaceDarkHighest,
    actionBlack = DuagenAIActionBlackDark,
    onAction = DuagenAIActionBlack,
    // Dark primary: Clay #D97757 with an ink label (5.9:1).
    accent = DuagenAIClay,
    accentHover = Color(0xFFF3A27B),
    accentPressed = Color(0xFFFFCEAE),
    accentSoft = DuagenAIClaySoftDark,
    accentContrast = DuagenAIClayDarkOn,
    // Ember text: 9.34:1 on the canvas.
    accentText = DuagenAIEmber,
    logoMint = DuagenAIEmber,
    gradientStart = DuagenAIClay,
    gradientEnd = DuagenAIEmber,
    brandGradient = DuagenAIPrimaryGradient,
    sendButton = DuagenAIClay,
    sendButtonIcon = DuagenAIClayDarkOn,
    // Dark --nv-error-600 / -50 / -700.
    danger = DuagenAIErrorDark,
    dangerSoft = DuagenAIErrorDarkSoft,
    dangerInk = DuagenAIErrorDarkInk,
    primarySoft = DuagenAIClaySoftDark,
    primaryInk = DuagenAIEmber,
    // Field edge: 7.47:1 on the dark surface.
    fieldEdge = DuagenAIInk2Dark,
    tileCyan = Color(0xFF3EC0EA),
    tileYellow = Color(0xFFF6C945),
    tileViolet = Color(0xFF9A7BFF),
    tileMint = Color(0xFF9BE3B8),
    tileInk = Color(0xFF17201B),
    tileBrown = Color(0xFF926343),
    tileRed = Color(0xFFE5484D),
    tileBlue = Color(0xFF2F7FED),
    tilePink = Color(0xFFE84A9B),
    // Atmosphere dark: a #1E1E1C glow at 8% 92%, transparent at 48%.
    atmosphereDeep = DuagenAISurfaceDarkCard,
    atmosphereStop = 0.48f,
    toolActive = DuagenAIEmber,
    notificationDot = DuagenAIEmber,
    // Ring in the canvas colour.
    notificationOutline = DuagenAICanvasDark,
    // Matches the dark header (= canvas).
    avatarOnlineRing = DuagenAICanvasDark,
    restingShadowAmbient = Color(0x55000000),
    restingShadowSpot = Color(0x88000000),
    // Subtle Clay glow under the Send disc / primary CTAs.
    primaryGlowAmbient = Color(0x33D97757),
    primaryGlowSpot = Color(0x66D97757),
)

val TeamilyLightPalette = TeamilyPalette(
    bgLayerBase = DuagenAILayerBase,
    bgGlass = DuagenAIGlass,
    // `@dua` Warm Paper #FAF9F5 is the light screen background; cards stay
    // white (`bgSurface`). Owner decision 18 Dec 2026 (AGENTS.md 6.19).
    bgCanvas = DuagenAISurfaceLow,
    bgCanvasTop = DuagenAISurfaceLow,
    bgCanvasBottom = DuagenAISurfaceLow,
    bgCanvasGradient = Brush.verticalGradient(
        listOf(DuagenAISurfaceLow, DuagenAISurfaceLow),
    ),
    bgSurface = DuagenAISurface,
    surfaceGradient = Brush.verticalGradient(
        0f to Color(0xB8FFFFFF),
        0.48f to Color(0x8AFAF9F5),
        1f to Color(0x7AF1EFEA),
    ),
    bgElevated = DuagenAISurfaceLow,
    cardGradient = Brush.verticalGradient(
        listOf(
            Color(0xBDFDFCFA),
            Color(0x94F3F1EC),
        ),
    ),
    // Edge: #FFF 0% / #EFEBE4 35% / #E3DACC 100%.
    borderGradient = Brush.linearGradient(
        0f to Color(0xFFFFFFFF),
        0.35f to Color(0xFFEFEBE4),
        1f to Color(0xFFE3DACC),
    ),
    // Hero card fill — own token, a shade off `DuagenAIClaySoft` (the nav
    // pill's fill); a shared alias is what used to couple the two surfaces.
    cardHeroColor = DuagenAIHeroCard,
    cardSummaryColor = DuagenAIClaySoft,
    heroCardBorder = Color(0x189A8F7F),
    surfaceRecessed = Color(0xFFF3F1EC),
    // Header sits on the white canvas (Teamily AI, 4 Dec 2026).
    statusbarBg = Color(0xFFFFFFFF),
    topbarBg = Color(0xFFFFFFFF),
    // Chat composer and header pill, approved Chat design.
    composerBg = DuagenAISurfaceLow,
    chromeEdge = DuagenAILine,
    composerChip = Color(0xFFFFFFFF),
    listHeader = DuagenAISurfaceLow,
    listCanvas = DuagenAISurfaceLow,
    listDivider = DuagenAICanvas,
    listCard = Color(0xFFFFFFFF),
    listCardEdge = DuagenAILine,
    searchFill = DuagenAICanvas,
    pillFill = Color(0xFFFFFFFF),
    tabIndicator = DuagenAIClayDeep,
    stackMore = DuagenAIInk2,
    stackMoreInk = Color(0xFFFFFFFF),
    templateIconFill = DuagenAIClaySoft,
    segmentOn = Color(0xFFFFFFFF),
    segmentEdge = Color.Transparent,
    bookmarkOn = Color(0xFFF5B200),
    memoryCanvas = Color(0xFFF3F1EC),
    memoryTileProfile = Color(0xFF00B4D8),
    memoryTileActions = Color(0xFFFFD100),
    memoryTileArtifacts = Color(0xFF9D4EDD),
    memoryTileMeetings = Color(0xFF077C45),
    memoryTileInk = Color(0xFFFFFFFF),
    memoryTileInkDark = Color(0xFF1A1A1A),
    memorySection = DuagenAISecondary,
    drawerDivider = DuagenAICanvas,
    avatarTints = listOf(Color(0xFFFCE5A6), Color(0xFFCBEBF7), Color(0xFFF7D1DF), Color(0xFFCFE6FB), Color(0xFFF7D6EE), Color(0xFFD7F5E7)),
    bottomnavBg = DuagenAISurfaceLow,
    textPrimary = DuagenAIInk,
    textSecondary = DuagenAIInk2,
    border = DuagenAILine,
    borderStrong = Color(0xFFD6CDBE),
    // Filter circle fill: the muted fill.
    chromeFill = DuagenAICanvas,
    // Light add button: text-safe Clay with a white glyph (4.75:1).
    plusFill = DuagenAIClayDeep,
    plusIcon = DuagenAIClayOn,
    navSelected = DuagenAIClaySoft,
    // 5.37:1 on the soft tint.
    navSelectedContent = DuagenAIClayInk,
    navTabFill = DuagenAICanvas,
    actionBlack = DuagenAIActionBlack,
    onAction = DuagenAIOnActionLight,
    // Light primary: text-safe Clay #C0502B, never #D97757 under white.
    accent = DuagenAIClayDeep,
    accentHover = DuagenAIClay,
    accentPressed = DuagenAIClayPressed,
    accentSoft = DuagenAIClaySoft,
    accentContrast = DuagenAIClayOn,
    // Brand text: 6.32:1 on paper, 5.55:1 on the muted fill.
    accentText = DuagenAIClayInk,
    logoMint = DuagenAIEmber,
    gradientStart = DuagenAIClay,
    gradientEnd = DuagenAIEmber,
    brandGradient = DuagenAIPrimaryGradient,
    sendButton = DuagenAIClayDeep,
    sendButtonIcon = DuagenAIClayOn,
    // --nv-error-600 / -50 / -700.
    danger = DuagenAIError,
    dangerSoft = DuagenAIErrorSoft,
    dangerInk = DuagenAIErrorInk,
    primarySoft = DuagenAIClaySoft,
    primaryInk = DuagenAIClayInk,
    fieldEdge = DuagenAILineStrong,
    tileCyan = Color(0xFF3EC0EA),
    tileYellow = Color(0xFFF6C945),
    tileViolet = Color(0xFF9A7BFF),
    tileMint = Color(0xFF9BE3B8),
    tileInk = Color(0xFF17201B),
    tileBrown = Color(0xFF926343),
    tileRed = Color(0xFFE5484D),
    tileBlue = Color(0xFF2F7FED),
    tilePink = Color(0xFFE84A9B),
    // Atmosphere: a #FBEFE9 Clay glow at 8% 92%, transparent at 52%.
    atmosphereDeep = Color(0xFFFBEFE9),
    atmosphereStop = 0.52f,
    // Text-safe Clay; Ember on the muted fill would be too faint.
    toolActive = DuagenAIClayDeep,
    notificationDot = DuagenAIClayDeep,
    // --nv-notification-outline = --nv-neutral-0.
    notificationOutline = Color(0xFFFFFFFF),
    avatarOnlineRing = DuagenAISurfaceLow,
    restingShadowAmbient = Color(0x0A141413),
    restingShadowSpot = Color(0x1F141413),
    // Clay glow under primary CTAs.
    primaryGlowAmbient = Color(0x33BF360C),
    primaryGlowSpot = Color(0x66D97757),
)

/** Corner radii — `--nv-radius-*`. */
object TeamilyShapes {
    /** 4dp — a small tag on a Space artifact row ("Agent", the type). */
    val tag = RoundedCornerShape(4.dp)
    /** `--nv-radius-xs` 8px. */
    val xs = RoundedCornerShape(8.dp)
    /** `--nv-radius-md` 12px. */
    val md = RoundedCornerShape(12.dp)
    /** `--nv-radius-lg` 16px. */
    val lg = RoundedCornerShape(16.dp)
    /** `--nv-radius-xl` 20px — pinned agent, Memory and Artifact cards. */
    val card = RoundedCornerShape(20.dp)
    /** User chat bubble: an 18dp pill, no tail. */
    val userBubble = DuagenAIShapeTokens.chatBubbleMe
    /** Bottom sheets and the side drawer. */
    val sheet = RoundedCornerShape(24.dp)
    /** Dua Warm `radius-sheet` 28dp: the Dialog panel. */
    val dialog = RoundedCornerShape(28.dp)
    /** Dua Warm `radius-sheet` 28dp on the top corners only: the modal bottom Sheet. */
    val sheetTop = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    /** Grouped settings list: a single row, and the first, middle and last row of a stack. */
    val segmentSingle = RoundedCornerShape(24.dp)
    val segmentFirst = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
    val segmentMiddle = RoundedCornerShape(6.dp)
    val segmentLast = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
    /** Composer field. Kept at 32dp so the dock and chat bar keep their height. */
    val composer = RoundedCornerShape(32.dp)
    /** `--nv-radius-3xl` 32px. */
    val hero = RoundedCornerShape(32.dp)
    /** `--nv-radius-pill` — floating bottom navigation dock and its selected pill. */
    val capsule = RoundedCornerShape(999.dp)
}

/** Icon strokes — `--nv-icon-stroke` 1.75 and `--nv-icon-stroke-strong` 2.25 (active / current). */
object TeamilyStroke {
    val icon: Dp = 1.75.dp
    val iconStrong: Dp = 2.25.dp
}

/**
 * Motion — `--nv-duration-*`, `--nv-ease-*` and `--nv-spring-standard-ui-*`.
 * Spring: mass 1, stiffness 300, damping 32, i.e. damping ratio
 * 32 / (2 * sqrt(300 * 1)) = 0.9238.
 */
object TeamilyMotion {
    const val durationExtraSmall = 70
    const val durationSmall = 140
    const val durationBase = 240
    const val durationLarge = 320
    const val durationExtraLarge = 480

    // Motion tokens (6 Dec 2026).
    /** `state-change`: a press, a toggle, ease-out. */
    const val durationStateChange = 120
    /** `tab-switch`: a tab or segment indicator slide. */
    const val durationTabSwitch = 180
    /** `surface-enter`: a sheet or expanding section opening. */
    const val durationSurfaceEnter = 220
    /** `surface-exit`: a sheet or section closing. */
    const val durationSurfaceExit = 150
    /** `cubic-bezier(0.2, 0, 0, 1)`, used by tab-switch and surface-enter. */
    val easeStandard = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    /** `cubic-bezier(0.3, 0, 1, 1)`, used by surface-exit. */
    val easeStandardExit = CubicBezierEasing(0.3f, 0f, 1f, 1f)
    /** `--nv-ease-enter` cubic-bezier(.2,.2,.2,1). */
    val easeEnter = CubicBezierEasing(0.2f, 0.2f, 0.2f, 1f)
    /** `--nv-ease-change` cubic-bezier(.4,.1,.2,1). */
    val easeChange = CubicBezierEasing(0.4f, 0.1f, 0.2f, 1f)
    /** `--nv-ease-exit` cubic-bezier(.6,.1,.7,.7). */
    val easeExit = CubicBezierEasing(0.6f, 0.1f, 0.7f, 0.7f)
    const val springStiffness = 300f
    const val springDampingRatio = 0.9238f
    fun <T> standardSpring(): SpringSpec<T> =
        spring(dampingRatio = springDampingRatio, stiffness = springStiffness)

    /**
     * A tween of [durationMillis], or a snap (zero duration) when the user
     * asked the system to reduce motion. Same rule the voice pulse and the
     * press-scale use: skip the animation entirely rather than shorten it.
     */
    fun <T> tweenOrSnap(reduceMotion: Boolean, durationMillis: Int): FiniteAnimationSpec<T> =
        if (reduceMotion) snap() else tween(durationMillis)
}

/**
 * Colours that have no slot on [TeamilyPalette].
 *
 * Screens and the cube read these names. Hex literals stay in this file:
 * brand Clay and Ember stay on the palette; product marks
 * (Gmail, Slack, Drive, create tiles) stay here so a composable never
 * inlines `Color(0x...)`.
 */
object TeamilyMarks {
    /** Opaque white, used for logo paper and button ink. */
    val paper = Color(0xFFFFFFFF)

    /** Opaque black. Vector masks. */
    val ink = Color(0xFF000000)

    val dimDark = Color(0xFF8A8A86)
    val hairlineDark = Color(0xFF3A3A37)
    val aiFillDark = Color(0xFF362219)
    val wellConnectorsDark = Color(0xFF1B3A5C)
    val wellConnectorsLight = Color(0xFFD7E3F4)
    val wellConnectorsInkDark = Color(0xFF8BB4E0)
    val wellConnectorsInkLight = Color(0xFF1B4A7A)
    val wellMuteDark = Color(0xFF4A3218)
    val wellMuteLight = Color(0xFFF3E6D4)
    val wellMuteInkDark = Color(0xFFE0C08A)
    val wellMuteInkLight = Color(0xFF7A4E18)
    val wellPinDark = Color(0xFF1E2A6A)
    val wellPinLight = Color(0xFFD9DCF6)
    val wellPinInkDark = Color(0xFFA8B0F0)
    val wellPinInkLight = Color(0xFF2A2F7A)
    val needsYouDark = Color(0xFFE0A04A)
    val needsYouLight = Color(0xFFC47A22)
    val scrimDark = Color(0xA8000000)
    val scrimLight = Color(0x99000000)
    val dashedDark = Color(0xFF4A4945)
    val dashedLight = Color(0xFFD6CDBE)

    /** Agent-home search pill 1dp edge. */
    val searchEdge = Color(0xFF3A3A37)

    /** Pale disc behind the hero's bot head. */
    val heroAvatarFill = Color(0xFFF3E8EE)

    /** Group-cluster avatar ring. Same hex as the light online ring. */
    val clusterRing = Color(0xFF141413)

    val assistantSlides = Color(0xFFE07A3D)
    val assistantTravel = Color(0xFF2DD4BF)

    /** Create-tile product colours from the HTML set. */
    val tileWebsite = Color(0xFF4285F4)
    val tileSlides = Color(0xFFF4B400)
    val tileSheet = Color(0xFF0F9D58)
    val tileImage = Color(0xFFAB47BC)
    val tileVideo = Color(0xFFEC407A)
    val tileMusic = Color(0xFF7986CB)
    val tileModel = Color(0xFF4DD0E1)

    val gmail = Color(0xFFEA4335)
    val gmailFold = Color(0xFFC5221F)
    val googleBlue = Color(0xFF4285F4)
    val googleGreen = Color(0xFF34A853)
    val googleYellow = Color(0xFFFBBC05)
    val googleBlueDeep = Color(0xFF1967D2)
    val slackMagenta = Color(0xFFE01E5A)
    val slackCyan = Color(0xFF36C5F0)
    val slackGreen = Color(0xFF2EB67D)
    val slackYellow = Color(0xFFECB22E)
    val supabase = Color(0xFF3ECF8E)
    val microsoft = Color(0xFF0078D4)
    val twitter = Color(0xFF1DA1F2)

    /** "Pro" chip on a create tile. */
    val proBadge = Color(0xFF2E7D32)
}

/**
 * Max width for home, list, settings, and sheet bodies on large screens.
 * Phone widths (390dp) sit below this, so compact appearance is unchanged.
 */
val MaxContentWidth = 840.dp

/**
 * The palette for the theme currently in effect.
 *
 * Follows `DuaGenAITheme(darkTheme = ...)` by reading the active M3 background:
 * a dark background selects [TeamilyDarkPalette], a light one
 * [TeamilyLightPalette]. Previews and the app therefore stay in sync with the
 * existing theme switch instead of introducing a second one.
 */
@Composable
@ReadOnlyComposable
fun teamilyPalette(): TeamilyPalette =
    if (MaterialTheme.colorScheme.background.luminance() < 0.5f) TeamilyDarkPalette
    else TeamilyLightPalette
