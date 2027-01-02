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
 * Botanical Glass (Light) + Smoked Obsidian Glass (Dark) semantic palette.
 *
 * Raw color tokens live in Color.kt; this file maps them to shared component
 * roles. Screens read the palette through [teamilyPalette] and use theme roles.
 * Light uses Oat Beige (#F3EFE6), white cards and Deep Forest Green;
 * dark uses neutral Smoked Obsidian (#0E0F10) with a small emerald accent.
 * ==========================================================================*/

data class TeamilyPalette(
    val bgCanvas: Color,
    /** Canvas `layer-base`: the layer under the rounded sheet; the top bar sits on it. */
    val bgLayerBase: Color,
    /** Translucent fill of the floating Dua AI composer. */
    val bgGlass: Color,
    /** Reduced-blur fallback fill for floating chrome (88% opacity). */
    val bgGlassSafe: Color,
    /** Reduced-transparency / accessibility fill for floating chrome (96% opacity). */
    val bgGlassA11y: Color,
    val bgSurface: Color,
    /** Fill of a card that sits on the canvas: white in light, one step above [bgSurface] in dark. */
    val cardFill: Color,
    val bgElevated: Color,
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
    val topbarBg: Color,
    /** Agents tab header band: title, tabs and search. */
    val listHeader: Color,
    /** Agents tab canvas below the header divider. */
    val listCanvas: Color,
    /** Agents, team and automation card fill. */
    val listCard: Color,
    /** 1dp edge on [listCard]. */
    val listCardEdge: Color,
    /** Agents tab search pill fill. */
    val searchFill: Color,
    /** Underline under the active Agents sub-tab. */
    val tabIndicator: Color,
    /** The "+N" circle closing a team card's avatar stack, and its label. */
    val stackMore: Color,
    val stackMoreInk: Color,
    /** The soft circle behind an Automations starter template's glyph. */
    val templateIconFill: Color,
    /** Surface fill for the selected Artifact | Memory segment. */
    val segmentOn: Color,
    /** A saved (bookmarked) artifact's filled bookmark. High-contrast amber in light mode. */
    val bookmarkOn: Color,
    /** Tonal track behind the active surface pill in segmented controls. */
    val segmentTrack: Color,
    /** Space Memory canvas, and the round fill behind a memory row's page glyph (none in light). */
    val memoryCanvas: Color,
    /** The Memory shortcut cards' tiles (Profile, Next Actions). */
    val memoryTileProfile: Color,
    val memoryTileActions: Color,
    /** Glyph on a light tile (Next Actions). */
    val memoryTileInkDark: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val border: Color,
    /** Strong divider and component border. */
    val borderStrong: Color,
    val chromeFill: Color,
    val plusFill: Color,
    val plusIcon: Color,
    val navSelected: Color,
    val navSelectedContent: Color,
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
    val accentSoft: Color,
    val accentContrast: Color,
    /** Ink on a solid green card (Today, "Answer ready"). */
    val greenCardInk: Color,
    /** Fill of the owner's own chat message. Its own token, so the dock and badges keep [accentSoft]. */
    val userBubble: Color,
    /** Contrast-safe accent text: forest green in light mode (`#14452F`) and emerald in dark mode (`#52C488`). */
    val accentText: Color,
    val danger: Color,
    val dangerSoft: Color,
    val dangerInk: Color,
    val primarySoft: Color,
    val primaryInk: Color,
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
    /** Ember unread dot on the dock's Space tab. */
    val notificationDot: Color,
    /** `--nv-notification-outline`: the ring around [notificationDot]. */
    val notificationOutline: Color,
)

val TeamilyDarkPalette =
    TeamilyPalette(
        bgLayerBase = DuagenAILayerBaseDark,
        bgGlass = DuagenAIGlassDark,
        bgGlassSafe = DuagenAIGlassSafeDark,
        bgGlassA11y = DuagenAIGlassA11yDark,
        // Smoked Obsidian canvas.
        bgCanvas = DuagenAILayerBaseDark,
        // Neutral-0 card surface, distinct from the canvas.
        bgSurface = DuagenAISurfaceDarkCard,
        cardFill = DuagenAISurfaceDarkMuted,
        // Elevated surface (dark).
        bgElevated = DuagenAISurfaceDarkHigh,
        // Neutral charcoal hairline gradient.
        borderGradient =
            Brush.linearGradient(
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
        topbarBg = DuagenAILayerBaseDark,
        listHeader = DuagenAILayerBaseDark,
        listCanvas = DuagenAILayerBaseDark,
        listCard = DuagenAISurfaceDarkCard,
        listCardEdge = DuagenAISurfaceDarkHighest,
        // Dua-Duet DuaSearchField: DarkSurfaceMuted at 65%.
        searchFill = DuagenAISurfaceDarkMuted.copy(alpha = 0.65f),
        tabIndicator = DuagenAIGreenDarkInk,
        stackMore = DuagenAISurfaceDarkHighest,
        stackMoreInk = DuagenAIInkDark,
        templateIconFill = DuagenAIGreenDarkSoft,
        segmentOn = DuagenAISurfaceDarkCard,
        segmentTrack = DuagenAISurfaceDarkHighest,
        bookmarkOn = Color(0xFFF5B200),
        memoryCanvas = DuagenAILayerBaseDark,
        memoryTileProfile = Color(0xFF3EC0EA),
        memoryTileActions = Color(0xFFF6C945),
        memoryTileInkDark = DuagenAIArtInk,
        textPrimary = DuagenAIInkDark,
        textSecondary = DuagenAIInk2Dark,
        border = DuagenAISurfaceDarkHighest,
        borderStrong = DuagenAILineStrongDark,
        // Filter circle / round icon button fill.
        chromeFill = DuagenAISurfaceDarkHighest,
        // Header add button: emerald fill and dark on-primary glyph.
        plusFill = DuagenAIGreenDark,
        plusIcon = DuagenAIGreenDarkOn,
        // Selected state: neutral charcoal fill and emerald text.
        navSelected = DuagenAIGreenDarkSoft,
        navSelectedContent = DuagenAIGreenDarkInk,
        chromeActive = DuagenAIChromeActiveDarkGlass,
        dockActive = DuagenAIDockActiveDark,
        warning = DuagenAIWarningDark,
        warningSoft = DuagenAIWarningDarkSoft,
        violet = DuagenAIVioletDark,
        actionBlack = DuagenAIActionBlackDark,
        onAction = DuagenAIOnActionDark,
        accent = DuagenAIGreenDark,
        accentHover = DuagenAIGreenDarkInk,
        accentSoft = DuagenAIBrandSoftDark,
        // Dark --action-primary-text.
        accentContrast = DuagenAIGreenDarkOn,
        greenCardInk = DuagenAIGreenOnWarm,
        userBubble = DuagenAIGreenDarkSoft,
        accentText = DuagenAIGreenDarkInk,
        // Dark --nv-error-600 / -50 / -700.
        danger = DuagenAIErrorDark,
        dangerSoft = DuagenAIErrorDarkSoft,
        dangerInk = DuagenAIErrorDarkInk,
        primarySoft = DuagenAIGreenDarkSoft,
        primaryInk = DuagenAIGreenDarkInk,
        tileCyan = Color(0xFF3EC0EA),
        tileYellow = Color(0xFFF6C945),
        tileViolet = Color(0xFF9A7BFF),
        tileMint = DuagenAIArtMint,
        tileInk = DuagenAIArtInk,
        tileBrown = Color(0xFF926343),
        tileRed = Color(0xFFE5484D),
        tileBlue = Color(0xFF2F7FED),
        tilePink = Color(0xFFE84A9B),
        notificationDot = DuagenAIGreenDarkInk,
        notificationOutline = DuagenAISurfaceDarkHighest,
    )

val TeamilyLightPalette =
    TeamilyPalette(
        bgLayerBase = DuagenAICanvas,
        bgGlass = DuagenAIGlass,
        bgGlassSafe = DuagenAIGlassSafe,
        bgGlassA11y = DuagenAIGlassA11y,
        // Warm paper is the screen background; neutral-0 remains the card surface.
        bgCanvas = DuagenAICanvas,
        bgSurface = DuagenAISurface,
        cardFill = DuagenAISurface,
        // Whole-screen backgrounds share the canvas; muted fills use surfaceRecessed.
        bgElevated = DuagenAICanvas,
        // Warm paper-to-clay hairline gradient.
        borderGradient =
            Brush.linearGradient(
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
        topbarBg = DuagenAICanvas,
        listHeader = DuagenAICanvas,
        listCanvas = DuagenAICanvas,
        listCard = DuagenAISurface,
        listCardEdge = DuagenAILine,
        // Muted surface (#E9E4D8) at 65%.
        searchFill = DuagenAIHeroCard.copy(alpha = 0.65f),
        tabIndicator = DuagenAIGreen,
        stackMore = DuagenAIInk2,
        stackMoreInk = Color(0xFFFFFFFF),
        templateIconFill = DuagenAIGreenSoft,
        segmentOn = DuagenAISurface,
        segmentTrack = DuagenAILayerBase,
        bookmarkOn = DuagenAIWarning,
        memoryCanvas = DuagenAICanvas,
        memoryTileProfile = Color(0xFF3EC0EA),
        memoryTileActions = Color(0xFFF6C945),
        memoryTileInkDark = DuagenAIInk,
        textPrimary = DuagenAIInk,
        textSecondary = DuagenAIInk2,
        border = DuagenAILine,
        borderStrong = DuagenAILineStrong,
        // Neutral filter-circle fill.
        chromeFill = DuagenAISurfaceLow,
        // Light add button is a forest green fill with a white on-primary glyph.
        plusFill = DuagenAIGreen,
        plusIcon = DuagenAIGreenOn,
        navSelected = DuagenAIGreenSoft,
        navSelectedContent = DuagenAIGreenInk,
        chromeActive = DuagenAIChromeActive,
        dockActive = DuagenAIDockActive,
        warning = DuagenAIWarning,
        warningSoft = DuagenAIWarningSoft,
        violet = DuagenAIViolet,
        actionBlack = DuagenAIActionBlack,
        onAction = DuagenAIOnActionLight,
        accent = DuagenAIGreen,
        accentHover = DuagenAIMint,
        accentSoft = DuagenAIGreenSoft,
        accentContrast = DuagenAIGreenOn,
        greenCardInk = DuagenAIGreenOn,
        userBubble = DuagenAIUserBubble,
        accentText = DuagenAIGreenInk,
        // --nv-error-600 / -50 / -700.
        danger = DuagenAIError,
        dangerSoft = DuagenAIErrorSoft,
        dangerInk = DuagenAIErrorInk,
        primarySoft = DuagenAIGreenSoft,
        primaryInk = DuagenAIGreenInk,
        tileCyan = Color(0xFF3EC0EA),
        tileYellow = Color(0xFFF6C945),
        tileViolet = Color(0xFF9A7BFF),
        tileMint = DuagenAITileMint,
        tileInk = DuagenAIInk,
        tileBrown = Color(0xFF926343),
        tileRed = Color(0xFFE5484D),
        tileBlue = Color(0xFF2F7FED),
        tilePink = Color(0xFFE84A9B),
        notificationDot = DuagenAIGreen,
        notificationOutline = DuagenAISurface,
    )

/** The solid [fill] of one floating chat state, and the [ink] on it. */
data class FloatingChatTone(
    val fill: Color,
    val ink: Color,
)

/**
 * The floating chat card and its edge tab: the colour tells the state (owner decision
 * 24 Dec 2026). The fills are the same in light and dark, so a state always has one colour.
 */
object FloatingChatColors {
    val working = FloatingChatTone(DuagenAISurfaceDarkHighest, DuagenAIInkDark)
    val needsYou = FloatingChatTone(DuagenAINeedsYou, DuagenAINeedsYouOn)
    val ready: FloatingChatTone
        @Composable get() = FloatingChatTone(DuagenAISuccess, teamilyPalette().greenCardInk)
    val failed = FloatingChatTone(DuagenAIError, DuagenAIErrorOn)

    /** The X, Stop and title pill on the card. */
    val control = DuagenAILayerBaseDark
    val onControl = DuagenAIInkDark
}

/**
 * Today's work on the main chat (owner decision 29 Dec 2026): one forest green card in light and dark.
 * Its ink is white in light and warm in dark.
 */
object TodayPanelColors {
    val fill = DuagenAIGreen
    val ink: Color
        @Composable get() = teamilyPalette().greenCardInk
    val inkMuted = DuagenAIGreenOnMuted
    val line: Color
        @Composable get() = ink.copy(alpha = 0.16f)
    val outline: Color
        @Composable get() = ink.copy(alpha = 0.55f)
}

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

    /** Bottom sheets and the side drawer. */
    val sheet = RoundedCornerShape(28.dp)

    /** Dialog panel corner radius. */
    val dialog = RoundedCornerShape(28.dp)

    /** Modal bottom sheet top-corner radius. */
    val sheetTop = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

    /** Agent action bottom sheet top-corner radius. */
    val actionSheetTop = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)

    /** Grouped settings list: a single row, and the first, middle and last row of a stack. */
    val segmentSingle = RoundedCornerShape(22.dp)
    val segmentFirst = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
    val segmentMiddle = RoundedCornerShape(6.dp)
    val segmentLast = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 22.dp, bottomEnd = 22.dp)

    /** Composer field. Kept at 32dp so the dock and chat bar keep their height. */
    val composer = RoundedCornerShape(32.dp)

    /** `--nv-radius-3xl` 32px. */
    val hero = RoundedCornerShape(32.dp)

    /** 36dp, not the 22dp card token: the tall voice dock with labels keeps a capsule feel. */
    val voiceDock = RoundedCornerShape(36.dp)

    /** Pill-shaped controls and chips. */
    val capsule = RoundedCornerShape(999.dp)
}

/** Icon strokes — `--nv-icon-stroke` 1.75 and `--nv-icon-stroke-strong` 2.25 (active / current). */
object TeamilyStroke {
    val icon: Dp = 1.75.dp
}

/**
 * Motion — `--nv-duration-*`, `--nv-ease-*` and `--nv-spring-standard-ui-*`.
 * Spring: mass 1, stiffness 300, damping 32, i.e. damping ratio
 * 32 / (2 * sqrt(300 * 1)) = 0.9238.
 */
object TeamilyMotion {
    const val DURATION_SMALL = 140
    const val DURATION_LARGE = 320

    // Motion tokens (6 Dec 2026).

    /** `state-change`: a press, a toggle, ease-out. */
    const val DURATION_STATE_CHANGE = 120

    /** `--nv-ease-change` cubic-bezier(.4,.1,.2,1). */
    val easeChange = CubicBezierEasing(0.4f, 0.1f, 0.2f, 1f)
    const val SPRING_STIFFNESS = 300f
    const val SPRING_DAMPING_RATIO = 0.9238f

    fun <T> standardSpring(): SpringSpec<T> = spring(dampingRatio = SPRING_DAMPING_RATIO, stiffness = SPRING_STIFFNESS)

    /**
     * A tween of [durationMillis], or a snap (zero duration) when the user
     * asked the system to reduce motion. Same rule the voice pulse and the
     * press-scale use: skip the animation entirely rather than shorten it.
     */
    fun <T> tweenOrSnap(
        reduceMotion: Boolean,
        durationMillis: Int,
    ): FiniteAnimationSpec<T> = if (reduceMotion) snap() else tween(durationMillis)
}

/**
 * Colours that have no slot on [TeamilyPalette].
 *
 * Screens and the cube read these names. Hex literals stay in this file:
 * the palette and semantic colors stay in [TeamilyPalette]; product marks
 * (create tiles) stay here so a composable never
 * inlines `Color(0x...)`.
 */
object TeamilyMarks {
    /** Opaque white, used for logo paper and button ink. */
    val paper = Color(0xFFFFFFFF)

    /** Opaque black. Vector masks. */
    val ink = Color(0xFF000000)

    val dimDark = DuagenAIInk2Dark
    val hairlineDark = DuagenAISurfaceDarkHighest

    /** Create-tile product colours from the HTML set. */
    val tileWebsite = Color(0xFF4285F4)
    val tileSlides = Color(0xFFF4B400)
    val tileSheet = Color(0xFF0F9D58)
    val tileImage = Color(0xFFAB47BC)
    val tileVideo = Color(0xFFEC407A)
}

/**
 * Colours of the Dua wave-fold orb and its Smart Pill. The orb is a lit glass
 * sphere, so it needs dedicated emerald/mint steps; they live here so
 * `core/ui` never inlines a hex.
 *
 * [pillEdge] is the expanded pill's 1dp border (the theme's strong line),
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

val DuaOrbLightPalette =
    DuaOrbPalette(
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

val DuaOrbDarkPalette =
    DuaOrbPalette(
        deepCore = DuagenAIOrbDeepDark,
        primaryGlass = DuagenAIOrbMidDark,
        luminousHighlight = DuagenAIOrbBrightDark,
        caustic = DuagenAIInkDark,
        dotFront = DuagenAIOrbDotLightDark,
        dotBack = DuagenAIOrbDotSoftDark,
        approvalAccent = DuagenAIGreenDarkInk,
        ringColor = DuagenAIGreenDarkInk,
        pillSepRing = DuagenAILayerBaseDark,
        badgeBorder = DuagenAILayerBaseDark,
        pillEdge = DuagenAILineStrongDark,
        ambientBaseAlpha = 0.30f,
    )

/** The orb palette for the theme in effect, chosen the same way as [teamilyPalette]. */
@Composable
@ReadOnlyComposable
fun duaOrbPalette(): DuaOrbPalette =
    if (MaterialTheme.colorScheme.background.luminance() < 0.5f) {
        DuaOrbDarkPalette
    } else {
        DuaOrbLightPalette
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
    if (MaterialTheme.colorScheme.background.luminance() < 0.5f) {
        TeamilyDarkPalette
    } else {
        TeamilyLightPalette
    }
