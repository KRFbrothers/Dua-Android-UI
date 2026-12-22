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
 * Dua Warm 5 + Frosted Glass semantic palette.
 *
 * Raw color tokens live in Color.kt; this file maps them to shared component
 * roles. Screens read the palette through [teamilyPalette] and use theme roles.
 * Light uses soft sage-white canvas and neutral surfaces; dark uses warm dark
 * slate-green with emerald highlights. Floating chrome uses translucent glass.
 * ==========================================================================*/

data class TeamilyPalette(
    val bgCanvas: Color,
    /** Canvas `layer-base`: the layer under the rounded sheet; the top bar sits on it. */
    val bgLayerBase: Color,
    /** Translucent fill of the floating Dua AI composer. */
    val bgGlass: Color,
    /** Reduced-blur fallback fill for floating chrome (92% opacity). */
    val bgGlassSafe: Color,
    /** Reduced-transparency / accessibility fill for floating chrome (96% opacity). */
    val bgGlassA11y: Color,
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
     * raw `DuagenAIGreenSoft` constant, so a change to the nav pill's selected
     * state would have repainted the hero card too. They are now independent
     * in both themes.
     */
    val cardHeroColor: Color,
    /**
     * Fill of the Tool & Skill Configuration summary card (LiveFlows).
     *
     * Separate from [cardHeroColor] so summary and hero surfaces can use their
     * own Brand Soft and neutral fills.
     */
    val cardSummaryColor: Color,
    /** Soft neutral rim on the official agent hero card. */
    val heroCardBorder: Color,
    val surfaceRecessed: Color,
    val statusbarBg: Color,
    val topbarBg: Color,
    /** Chat composer and chat header pill fill. */
    val composerBg: Color,
    /** 1dp edge on the chat header pill, the composer and the scroll-down button. */
    val chromeEdge: Color,
    /** The composer's "Auto" agent-mode chip fill. */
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
    /** Surface fill for the selected Artifact | Memory segment. */
    val segmentOn: Color,
    val segmentEdge: Color,
    /** A saved (bookmarked) artifact's filled bookmark. Same in both themes. */
    val bookmarkOn: Color,
    /** Tonal track behind the active surface pill in segmented controls. */
    val segmentTrack: Color,
    /** Space Memory canvas, and the round fill behind a memory row's page glyph (none in light). */
    val memoryCanvas: Color,
    /** The Memory shortcut cards' tiles (Profile, Next Actions, Meetings). */
    val memoryTileProfile: Color,
    val memoryTileActions: Color,
    val memoryTileMeetings: Color,
    /** Glyph on a light tile (Next Actions; Meetings in dark). */
    val memoryTileInkDark: Color,
    /** Sidebar divider (above HISTORY). */
    val drawerDivider: Color,
    val bottomnavBg: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val border: Color,
    /** Strong divider and component border. */
    val borderStrong: Color?,
    val chromeFill: Color,
    val plusFill: Color,
    val plusIcon: Color,
    val navSelected: Color,
    val navSelectedContent: Color,
    /** Neutral muted fill for selected surfaces outside the floating dock. */
    val navTabFill: Color,
    /** Brand-tinted active pill for the floating dock. */
    val chromeActive: Color,
    /** Fill of the selected tab inside the floating dock. */
    val dockActive: Color,
    /** `status-amber`: needs input, due soon, a saved star. */
    val warning: Color,
    val warningSoft: Color,
    /** The violet of an image artifact's letter tile. */
    val violet: Color,
    /** Action orb fill; paired with [onAction] for send and voice controls. */
    val actionBlack: Color,
    val onAction: Color,
    val accent: Color,
    val accentHover: Color,
    val accentPressed: Color,
    val accentSoft: Color,
    val accentContrast: Color,
    /** Contrast-safe Brand Clay text in light mode and Ember text in dark mode. */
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
    /** Create Agent swatch: brown. Same value in light and dark. */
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
    /** Active Skills / MCP Tools glyph in the composer. */
    val toolActive: Color,
    /** Ember unread dot on the dock's Space tab. */
    val notificationDot: Color,
    /** `--nv-notification-outline`: the ring around [notificationDot]. */
    val notificationOutline: Color,
    /** Ring around the agent-home avatar online dot. */
    val avatarOnlineRing: Color,
    /** `--nv-shadow-resting` colours for glass cards. */
    val restingShadowAmbient: Color,
    val restingShadowSpot: Color,
    /** Brand Clay/Ember glow. Null disables it. */
    val primaryGlowAmbient: Color?,
    val primaryGlowSpot: Color?,
)

val TeamilyDarkPalette = TeamilyPalette(
    bgLayerBase = DuagenAILayerBaseDark,
    bgGlass = DuagenAIGlassDark,
    bgGlassSafe = DuagenAIGlassSafeDark,
    bgGlassA11y = DuagenAIGlassA11yDark,
    // Warm charcoal canvas.
    bgCanvas = DuagenAILayerBaseDark,
    bgCanvasTop = DuagenAILayerBaseDark,
    bgCanvasBottom = DuagenAILayerBaseDark,
    bgCanvasGradient = Brush.verticalGradient(
        listOf(DuagenAILayerBaseDark, DuagenAILayerBaseDark, DuagenAILayerBaseDark),
    ),
    // Neutral-0 card surface, distinct from the warm charcoal canvas.
    bgSurface = DuagenAISurfaceDarkCard,
    // --nv-glass-2-surface dark
    surfaceGradient = Brush.verticalGradient(
        0f to DuagenAISurfaceDarkHigh.copy(alpha = 0.74f),
        0.48f to DuagenAISurfaceDarkCard.copy(alpha = 0.64f),
        1f to DuagenAILayerBaseDark.copy(alpha = 0.58f),
    ),
    // Elevated surface (dark).
    bgElevated = DuagenAISurfaceDarkHigh,
    // --nv-glass-surface dark
    cardGradient = Brush.verticalGradient(
        listOf(
            DuagenAISurfaceDarkHigh.copy(alpha = 0.8f),
            DuagenAISurfaceDarkCard.copy(alpha = 0.68f),
        ),
    ),
    // Warm charcoal hairline gradient.
    borderGradient = Brush.linearGradient(
        listOf(
            DuagenAISurfaceDarkHighest.copy(alpha = 0.36f),
            DuagenAISurfaceDarkHighest,
        ),
    ),
    // Hero card uses the requested dark neutral-100 fill.
    cardHeroColor = DuagenAIHeroFill,
    // Summary card uses the dark Brand Soft tonal fill.
    cardSummaryColor = DuagenAIBrandSoftDark,
    heroCardBorder = DuagenAISurfaceDarkHighest.copy(alpha = 0.1f),
    surfaceRecessed = DuagenAISurfaceDarkHigh,
    // Header sits on the canvas, so it matches it (no band at the top).
    statusbarBg = DuagenAILayerBaseDark,
    topbarBg = DuagenAILayerBaseDark,
    // Chat composer and header pill, approved Chat design.
    composerBg = DuagenAIGlassDark,
    chromeEdge = DuagenAISurfaceDarkHighest,
    listHeader = DuagenAILayerBaseDark,
    listCanvas = DuagenAILayerBaseDark,
    listDivider = DuagenAISurfaceDarkHigh,
    listCard = DuagenAISurfaceDarkCard,
    listCardEdge = DuagenAISurfaceDarkHighest,
    // Dua-Duet DuaSearchField: DarkSurfaceMuted at 78%.
    searchFill = DuagenAISurfaceDarkMuted.copy(alpha = 0.78f),
    pillFill = DuagenAISurfaceDarkCard,
    tabIndicator = DuagenAIGreenDarkInk,
    stackMore = DuagenAISurfaceDarkHighest,
    stackMoreInk = DuagenAIInkDark,
    templateIconFill = DuagenAIGreenDarkSoft,
    segmentOn = DuagenAISurfaceDarkCard,
    segmentEdge = DuagenAISurfaceDarkHighest,
    segmentTrack = DuagenAISurfaceDarkHighest,
    bookmarkOn = Color(0xFFF5B200),
    memoryCanvas = DuagenAILayerBaseDark,
    memoryTileProfile = Color(0xFF3EC0EA),
    memoryTileActions = Color(0xFFF6C945),
    memoryTileMeetings = DuagenAIGreenDark,
    memoryTileInkDark = DuagenAIInk,
    drawerDivider = DuagenAISurfaceDarkHighest,
    avatarTints = listOf(Color(0xFFFCE5A6), Color(0xFFCBEBF7), Color(0xFFF7D1DF), Color(0xFFCFE6FB), Color(0xFFF7D6EE), Color(0xFFD7F5E7)),
    bottomnavBg = DuagenAIGlassDark,
    textPrimary = DuagenAIInkDark,
    textSecondary = DuagenAIInk2Dark,
    border = DuagenAISurfaceDarkHighest,
    borderStrong = DuagenAILineStrongDark,
    // Filter circle / round icon button fill.
    chromeFill = DuagenAISurfaceDarkHighest,
    // Header add button: Brand Clay fill and Brand Ink glyph.
    plusFill = DuagenAIGreenDark,
    plusIcon = DuagenAIGreenDarkOn,
    // Selected state uses Brand Soft Dark and Ember text.
    navSelected = DuagenAIGreenDarkSoft,
    navSelectedContent = DuagenAIGreenDarkInk,
    navTabFill = DuagenAISurfaceDarkHighest,
    chromeActive = DuagenAIChromeActiveDarkGlass,
    dockActive = DuagenAIGreenDarkSoft,
    warning = DuagenAIWarningDark,
    warningSoft = DuagenAIWarningDarkSoft,
    violet = DuagenAIVioletDark,
    actionBlack = DuagenAIActionBlackDark,
    onAction = DuagenAIActionBlack,
    accent = DuagenAIGreenDark,
    // Ember hover and text roles.
    accentHover = DuagenAIMint,
    accentPressed = DuagenAIGreenDarkInk,
    accentSoft = DuagenAIBrandSoftDark,
    // Dark --action-primary-text.
    accentContrast = DuagenAIGreenDarkOn,
    accentText = DuagenAIGreenDarkInk,
    // --nv-brand-product / --nv-signal
    logoMint = DuagenAIMint,
    gradientStart = DuagenAIGreenDark,
    gradientEnd = DuagenAIMint,
    brandGradient = DuagenAIPrimaryGradient,
    sendButton = DuagenAIGreenDark,
    sendButtonIcon = DuagenAIGreenDarkOn,
    // Dark --nv-error-600 / -50 / -700.
    danger = DuagenAIErrorDark,
    dangerSoft = DuagenAIErrorDarkSoft,
    dangerInk = DuagenAIErrorDarkInk,
    primarySoft = DuagenAIGreenDarkSoft,
    primaryInk = DuagenAIGreenDarkInk,
    // Dark --nv-field-edge.
    fieldEdge = DuagenAISurfaceDarkHighest,
    tileCyan = Color(0xFF3EC0EA),
    tileYellow = Color(0xFFF6C945),
    tileViolet = Color(0xFF9A7BFF),
    tileMint = DuagenAITileMint,
    tileInk = DuagenAIActionBlack,
    tileBrown = Color(0xFF926343),
    tileRed = Color(0xFFE5484D),
    tileBlue = Color(0xFF2F7FED),
    tilePink = Color(0xFFE84A9B),
    // Warm Brand Soft Dark atmosphere.
    atmosphereDeep = DuagenAIBrandSoftDark,
    atmosphereStop = 0.48f,
    toolActive = DuagenAIGreenDark,
    notificationDot = DuagenAIGreenDarkInk,
    notificationOutline = DuagenAISurfaceDarkHighest,
    // Matches the dark header (= canvas).
    avatarOnlineRing = DuagenAILayerBaseDark,
    restingShadowAmbient = Color(0x55000000),
    restingShadowSpot = Color(0x88000000),
    // Subtle Brand Clay ambient glow under primary actions.
    primaryGlowAmbient = DuagenAIGreenDark.copy(alpha = 0.2f),
    primaryGlowSpot = DuagenAIGreenDark.copy(alpha = 0.4f),
)

val TeamilyLightPalette = TeamilyPalette(
    bgLayerBase = DuagenAILayerBase,
    bgGlass = DuagenAIGlass,
    bgGlassSafe = DuagenAIGlassSafe,
    bgGlassA11y = DuagenAIGlassA11y,
    // Warm paper is the screen background; neutral-0 remains the card surface.
    bgCanvas = DuagenAICanvas,
    bgCanvasTop = DuagenAICanvas,
    bgCanvasBottom = DuagenAICanvas,
    bgCanvasGradient = Brush.verticalGradient(
        listOf(DuagenAICanvas, DuagenAICanvas),
    ),
    bgSurface = DuagenAISurface,
    surfaceGradient = Brush.verticalGradient(
        0f to Color(0xB8FFFFFF),
        0.48f to DuagenAISurfaceLow.copy(alpha = 0.54f),
        1f to DuagenAILayerBase.copy(alpha = 0.48f),
    ),
    bgElevated = DuagenAISurfaceLow,
    cardGradient = Brush.verticalGradient(
        listOf(
            DuagenAISurface.copy(alpha = 0.74f),
            DuagenAISurfaceLow.copy(alpha = 0.58f),
        ),
    ),
    // Warm paper-to-clay hairline gradient.
    borderGradient = Brush.linearGradient(
        0f to Color(0xFFFFFFFF),
        0.35f to DuagenAILine,
        1f to DuagenAILineStrong,
    ),
    // Hero card fill — own token. Was `DuagenAIGreenSoft`, which is also the
    // nav pill's fill; that alias is what coupled the two surfaces.
    cardHeroColor = DuagenAIHeroCard,
    // Summary card uses the light Brand Soft tonal fill.
    cardSummaryColor = DuagenAIGreenSoft,
    heroCardBorder = DuagenAILine.copy(alpha = 0.1f),
    surfaceRecessed = DuagenAISurfaceLow,
    // Header sits directly on the warm paper canvas.
    statusbarBg = DuagenAICanvas,
    topbarBg = DuagenAICanvas,
    // Frosted chat composer and header pill.
    composerBg = DuagenAIGlass,
    chromeEdge = DuagenAILine,
    listHeader = DuagenAICanvas,
    listCanvas = DuagenAICanvas,
    listDivider = DuagenAILine,
    listCard = DuagenAISurface,
    listCardEdge = DuagenAILine,
    // Muted surface (#EEF2EF) at 78%.
    searchFill = DuagenAIHeroCard.copy(alpha = 0.78f),
    pillFill = DuagenAISurface,
    tabIndicator = DuagenAIGreen,
    stackMore = DuagenAIInk2,
    stackMoreInk = Color(0xFFFFFFFF),
    templateIconFill = DuagenAIGreenSoft,
    segmentOn = DuagenAISurface,
    segmentEdge = Color.Transparent,
    segmentTrack = DuagenAILayerBase,
    bookmarkOn = Color(0xFFF5B200),
    memoryCanvas = DuagenAICanvas,
    memoryTileProfile = Color(0xFF3EC0EA),
    memoryTileActions = Color(0xFFF6C945),
    memoryTileMeetings = DuagenAIGreen,
    memoryTileInkDark = DuagenAIInk,
    drawerDivider = DuagenAILine,
    avatarTints = listOf(Color(0xFFFCE5A6), Color(0xFFCBEBF7), Color(0xFFF7D1DF), Color(0xFFCFE6FB), Color(0xFFF7D6EE), Color(0xFFD7F5E7)),
    bottomnavBg = DuagenAIGlass,
    textPrimary = DuagenAIInk,
    textSecondary = DuagenAIInk2,
    border = DuagenAILine,
    borderStrong = DuagenAILineStrong,
    // Neutral filter-circle fill.
    chromeFill = DuagenAISurfaceLow,
    // Light add button is Brand Clay with Brand Ink.
    plusFill = DuagenAIGreen,
    plusIcon = DuagenAIGreenOn,
    navSelected = DuagenAIGreenSoft,
    navSelectedContent = DuagenAIGreenInk,
    navTabFill = DuagenAISurfaceLow,
    chromeActive = DuagenAIChromeActive,
    dockActive = DuagenAIDockActive,
    warning = DuagenAIWarning,
    warningSoft = DuagenAIWarningSoft,
    violet = DuagenAIViolet,
    actionBlack = DuagenAIActionBlack,
    onAction = DuagenAIOnActionLight,
    accent = DuagenAIGreen,
    accentHover = DuagenAIMint,
    accentPressed = DuagenAIGreenInk,
    accentSoft = DuagenAIGreenSoft,
    accentContrast = DuagenAIGreenOn,
    accentText = DuagenAIGreenInk,
    logoMint = DuagenAIMint,
    gradientStart = DuagenAIGreen,
    gradientEnd = DuagenAIMint,
    brandGradient = DuagenAIPrimaryGradient,
    sendButton = DuagenAIGreen,
    sendButtonIcon = DuagenAIGreenOn,
    // --nv-error-600 / -50 / -700.
    danger = DuagenAIError,
    dangerSoft = DuagenAIErrorSoft,
    dangerInk = DuagenAIErrorInk,
    primarySoft = DuagenAIGreenSoft,
    primaryInk = DuagenAIGreenInk,
    fieldEdge = DuagenAILineStrong,
    tileCyan = Color(0xFF3EC0EA),
    tileYellow = Color(0xFFF6C945),
    tileViolet = Color(0xFF9A7BFF),
    tileMint = DuagenAITileMint,
    tileInk = DuagenAIActionBlack,
    tileBrown = Color(0xFF926343),
    tileRed = Color(0xFFE5484D),
    tileBlue = Color(0xFF2F7FED),
    tilePink = Color(0xFFE84A9B),
    // Soft Brand Clay atmosphere tint.
    atmosphereDeep = DuagenAIGreenSoft,
    atmosphereStop = 0.52f,
    toolActive = DuagenAIGreenInk,
    notificationDot = DuagenAIGreen,
    notificationOutline = DuagenAISurface,
    avatarOnlineRing = DuagenAICanvas,
    restingShadowAmbient = Color(0x0A000000),
    restingShadowSpot = Color(0x1F000000),
    // Subtle Brand Clay ambient glow under primary actions.
    primaryGlowAmbient = DuagenAIGreen.copy(alpha = 0.2f),
    primaryGlowSpot = DuagenAIGreen.copy(alpha = 0.4f),
)

/** Shared component corner radii. */
object TeamilyShapes {
    /** 4dp — a small tag on a Space artifact row ("Agent", the type). */
    val tag = RoundedCornerShape(4.dp)
    /** `--nv-radius-xs` 8px. */
    val xs = RoundedCornerShape(8.dp)
    /** `--nv-radius-md` 12px. */
    val md = RoundedCornerShape(12.dp)
    /** `--nv-radius-lg` 16px. */
    val lg = RoundedCornerShape(16.dp)
    /** The card radius, 22dp — pinned agent, Memory and Artifact cards. */
    val card = DuagenAIShapeTokens.card
    /** User chat bubble: an 18dp pill, no tail. */
    val userBubble = DuagenAIShapeTokens.chatBubbleMe
    /** Bottom sheets and the side drawer. */
    val sheet = RoundedCornerShape(28.dp)
    /** Dialog panel corner radius. */
    val dialog = RoundedCornerShape(28.dp)
    /** Modal bottom sheet top-corner radius. */
    val sheetTop = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    /** Grouped settings list: a single row, and the first, middle and last row of a stack. */
    val segmentSingle = RoundedCornerShape(22.dp)
    val segmentFirst = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
    val segmentMiddle = RoundedCornerShape(6.dp)
    val segmentLast = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 22.dp, bottomEnd = 22.dp)
    /** Composer field. Kept at 32dp so the dock and chat bar keep their height. */
    val composer = RoundedCornerShape(32.dp)
    /** `--nv-radius-3xl` 32px. */
    val hero = RoundedCornerShape(32.dp)
    /** Pill-shaped controls and chips. */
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
 * Brand Clay, Ember, and semantic colors stay in the palette; product marks
 * (Gmail, Slack, Drive, create tiles) stay here so a composable never
 * inlines `Color(0x...)`.
 */
object TeamilyMarks {
    /** Opaque white, used for logo paper and button ink. */
    val paper = Color(0xFFFFFFFF)

    /** Opaque black. Vector masks. */
    val ink = Color(0xFF000000)

    val dimDark = Color(0xFF8A958E)
    val hairlineDark = Color(0xFF343A36)
    val aiFillDark = Color(0xFF224735)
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
    val dashedDark = Color(0xFF4B5750)
    val dashedLight = Color(0xFFC9D5CD)

    /** Agent-home search pill 1dp edge. */
    val searchEdge = Color(0xFF323A36)

    /** Pale disc behind the hero's bot head. */
    val heroAvatarFill = Color(0xFFF3E8EE)

    /** Group-cluster avatar ring. Same hex as the light online ring. */
    val clusterRing = Color(0xFF1D2220)

    val assistantSlides = Color(0xFFE07A3D)
    val assistantTravel = Color(0xFF2DD4BF)

    /** Dua home "Make something new" accents from the canvas home. */
    val homeDocument = Color(0xFF2563B8)
    val homeSheet = Color(0xFF167A52)
    val homeWeb = Color(0xFF5B45C0)
    val homeDesign = Color(0xFFB8431F)
    val homeBoard = Color(0xFFA8690A)

    /** Create-tile product colours from the HTML set. */
    val tileWebsite = Color(0xFF4285F4)
    val tileSlides = Color(0xFFF4B400)
    val tileSheet = Color(0xFF0F9D58)
    val tileImage = Color(0xFFAB47BC)
    val tileVideo = Color(0xFFEC407A)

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
 * Colours of the Dua wave-fold orb and its Smart Pill. The orb is a lit glass
 * sphere, so it needs dedicated emerald/mint steps; they live here so
 * `core/ui` never inlines a hex.
 *
 * [pillEdge] is the expanded pill's 1dp border (#7A867E in both themes),
 * meeting the WCAG 1.4.11 UI non-text floor.
 */
data class DuaOrbPalette(
    val deepCore: Color,
    val primaryGlass: Color,
    val luminousHighlight: Color,
    val caustic: Color,
    val dotFront: Color,
    val dotBack: Color,
    val approvalAccent: Color,
    val ringColor: Color,
    val pillSepRing: Color,
    val badgeBorder: Color,
    val pillEdge: Color,
    val ambientBaseAlpha: Float,
)

val DuaOrbLightPalette = DuaOrbPalette(
    deepCore = DuagenAIOrbDeep,
    primaryGlass = DuagenAIOrbMid,
    luminousHighlight = DuagenAIOrbBright,
    caustic = DuagenAICanvas,
    dotFront = DuagenAIOrbDotLight,
    dotBack = DuagenAIOrbDotSoft,
    approvalAccent = DuagenAIGreenInk,
    ringColor = DuagenAIGreenInk,
    pillSepRing = DuagenAICanvas,
    badgeBorder = DuagenAICanvas,
    pillEdge = DuagenAILineStrong,
    ambientBaseAlpha = 0.18f,
)

val DuaOrbDarkPalette = DuaOrbPalette(
    deepCore = DuagenAIOrbDeepDark,
    primaryGlass = DuagenAIOrbMidDark,
    luminousHighlight = DuagenAIOrbBrightDark,
    caustic = DuagenAIInkDark,
    dotFront = DuagenAIOrbDotLightDark,
    dotBack = DuagenAIOrbDotSoftDark,
    approvalAccent = DuagenAIMint,
    ringColor = DuagenAIMint,
    pillSepRing = DuagenAIActionBlack,
    badgeBorder = DuagenAIActionBlack,
    pillEdge = DuagenAILineStrongDark,
    ambientBaseAlpha = 0.30f,
)

/** The orb palette for the theme in effect, chosen the same way as [teamilyPalette]. */
@Composable
@ReadOnlyComposable
fun duaOrbPalette(): DuaOrbPalette =
    if (MaterialTheme.colorScheme.background.luminance() < 0.5f) DuaOrbDarkPalette
    else DuaOrbLightPalette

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
