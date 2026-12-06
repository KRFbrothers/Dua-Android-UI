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
 *  Teamily-grade Forest-Slate glass tokens (Dua Gen AI v01)
 *
 *  The ONLY place the forest-slate polish colours live. Screens read them via
 *  [teamilyPalette] and never declare their own `Color(0x...)`.
 *
 *  Source of truth: the `--nv-*` tokens of teamily.zip (styles-T3LtfMsY.css,
 *  `:root[data-ui="2.0"]` and `.dark`). Where the earlier pasted 1:1 spec
 *  disagreed with the zip, the zip value is used.
 *    brand   logoMint #42D982 · signalGreen #00D95A · accent #087C45
 *            accentHover #118A51 · accentPressed #066A3B · accentSoft #EEF8F2
 *            brandGradient = DuagenAIPrimaryGradient (green #087C45 -> mint #42D982)
 *    light   atmosphere: #E8F3EC ellipse at 8% 92%, transparent at 52%, over #FAFBFA
 *            bgElevated #F6F8F5 · chromeFill #EEF2EF · composerBg #F8FAF7
 *            border #DDE6E0 · borderStrong #C9D5CD · textPrimary #182B23
 *            borderGradient (--nv-edge) 145deg #FFF 0% / #E8EDE9 35% / #CFD9D2 100%
 *    dark    measured on the real Teamily AI app, 4 Dec 2026 (rulebook v0.6):
 *            canvas #1D2120 (#242B27 glow at 8% 92%, transparent at 48%)
 *            bgSurface #1A231E · bottomnavBg #1F2521 · composerBg #1F2521 · cardHero #1E3A2B
 *            border / rim #D1DAD3 @ 0x38 · borderGradient (--nv-edge) #AEBBB1 @ 0x5C -> #4B5750
 *            primary fill = brandGradient #0B8249 -> #087C45, white glyph, subtle glow
 *            bubbleUser #1E4632 · bubbleAgent #232B27
 *
 *  Compose has no backdrop blur, so the "frosted" dock is the opaque-ish
 *  `bottomnavBg` fill plus a 1dp `borderGradient` edge — no faked blur.
 * ==========================================================================*/

data class TeamilyPalette(
    val bgCanvas: Color,
    val bgCanvasTop: Color,
    val bgCanvasBottom: Color,
    val bgCanvasGradient: Brush,
    val bgSurface: Color,
    val surfaceGradient: Brush,
    val bgElevated: Color,
    val cardGradient: Brush,
    val borderGradient: Brush,
    /**
     * Fill of the official agent hero card (Dua Work).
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
     * Split out of [cardHeroColor] when the home hero card got its own tint:
     * this card is a different surface and must keep rendering exactly as it
     * did, so it holds the old `DuagenAIGreenSoft` value.
     */
    val cardSummaryColor: Color,
    /** Soft rim on the official agent hero card: 0.5dp Color(0x18AEBBB1). */
    val heroCardBorder: Color,
    val surfaceRecessed: Color,
    val statusbarBg: Color,
    val topbarBg: Color,
    /** Chat composer and chat header pill fill (Penpot Chat board, 4 Dec 2026). */
    val composerBg: Color,
    /** 1dp edge on the chat header pill, the composer and the scroll-down button. */
    val chromeEdge: Color,
    /** The composer's "Auto" agent-mode chip fill. */
    val composerChip: Color,
    /** Agents tab header band: title, tabs and search (Penpot Agents board, 4 Dec 2026). */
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
    /** Outlined pill buttons on list cards: 1dp edge. */
    val pillEdge: Color,
    /** Underline under the active Agents sub-tab. */
    val tabIndicator: Color,
    /** Pastel circles behind agent avatars, picked per agent. Same in both themes. */
    val avatarTints: List<Color>,
    /** The "+N" circle closing a team card's avatar stack, and its label. */
    val stackMore: Color,
    val stackMoreInk: Color,
    /** The soft circle behind an Automations starter template's glyph. */
    val templateIconFill: Color,
    /** Discover feed card: the dark hero panel and its text (same in both themes). */
    val feedHero: Color,
    val feedHeroText: Color,
    val feedHeroMuted: Color,
    /** The amber eyebrow dot and label on a feed card, and the eyebrow pill's fill. */
    val feedAccent: Color,
    val feedAccentSoft: Color,
    /** Space header's Artifact | Memory segmented control: selected pill and its 1dp track edge (none in light). */
    val segmentOn: Color,
    val segmentEdge: Color,
    /** Space artifact rows: the green "Agent" tag, and the neutral type tag's fill. */
    val tagAgentFill: Color,
    val tagAgentInk: Color,
    val tagFill: Color,
    /** Space artifact rows: soft type tiles and their glyph tint (web pages / everything else). */
    val artifactTileWeb: Color,
    val artifactIconWeb: Color,
    val artifactTileDoc: Color,
    val artifactIconDoc: Color,
    /** A saved (bookmarked) artifact's filled bookmark. Same in both themes. */
    val bookmarkOn: Color,
    /** Space Memory canvas, and the round fill behind a memory row's page glyph (none in light). */
    val memoryCanvas: Color,
    val memoryDocCircle: Color,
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
    /** Sidebar: active Dua | Work segment and the Chat pill, and their ink. */
    val drawerPill: Color,
    val drawerPillInk: Color,
    /** Sidebar footer avatar circle and its person glyph. */
    val drawerAvatar: Color,
    val drawerAvatarInk: Color,
    /** Sidebar dividers (above HISTORY and above the footer). */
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
    val iconIdle: Color,
    val accent: Color,
    val accentHover: Color,
    val accentPressed: Color,
    val accentSoft: Color,
    val accentContrast: Color,
    val logoMint: Color,
    val signalGreen: Color,
    val gradientStart: Color,
    val gradientEnd: Color,
    val brandGradient: Brush,
    val bubbleUser: Color,
    val bubbleUserText: Color,
    val bubbleAgent: Color,
    val bubbleAgentText: Color,
    val sendButton: Color,
    val sendButtonIcon: Color,
    val chatCanvas: Color,
    val chatGlow: Color,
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
     * (`#1D2120`), under the 3:1 WCAG 1.4.11 floor for a UI component. This one
     * is 3.17:1 on dark and 4.55:1 on the light canvas (`#EEF2EF`).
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
    /** The solid colour under the glow in `--nv-atmosphere`. */
    val atmosphereBase: Color,
    /** Where the glow reaches transparent, as a fraction of the CSS farthest-corner ellipse. */
    val atmosphereStop: Float,
    /** Active Skills / MCP Tools glyph in the composer. Light `--nv-green-700`; dark keeps logoMint. */
    val toolActive: Color,
    /** Unread dot on the dock's Memory tab (measured on agent-home-reference.jpg: #A2E4B6 = dark `--nv-green-700`). */
    val notificationDot: Color,
    /** `--nv-notification-outline`: the ring around [notificationDot]. */
    val notificationOutline: Color,
    /** Ring around the agent-home avatar online dot. Reference header #1D2220. */
    val avatarOnlineRing: Color,
    /** `--nv-shadow-resting` for glass cards. */
    val restingShadowElevation: Dp,
    val restingShadowAmbient: Color,
    val restingShadowSpot: Color,
    /** `--nv-primary-shadow-hover` green glow. Null disables it. */
    val primaryGlowAmbient: Color?,
    val primaryGlowSpot: Color?,
)

val TeamilyDarkPalette = TeamilyPalette(
    // Dark canvas: warm dark slate Color(0xFF1D2120) (RGB 29, 33, 32) matching Teamily AI.
    bgCanvas = Color(0xFF1D2120),
    bgCanvasTop = Color(0xFF1D2120),
    bgCanvasBottom = Color(0xFF1D2120),
    bgCanvasGradient = Brush.verticalGradient(
        listOf(Color(0xFF1D2120), Color(0xFF1D2120), Color(0xFF1D2120)),
    ),
    // Dark card surface, Stitch DESIGN.md dark `surface` #1A231E (owner choice,
    // 6 Dec 2026). Cards are told apart from the #1D2120 canvas by their
    // hairline border, as in the Stitch screens.
    bgSurface = Color(0xFF1A231E),
    // --nv-glass-2-surface dark
    surfaceGradient = Brush.verticalGradient(
        0f to Color(0xBD2F3932),
        0.48f to Color(0xA3232C26),
        1f to Color(0x941B231E),
    ),
    // Elevated surface (dark).
    bgElevated = DuagenAISurfaceDarkHigh,
    // --nv-glass-surface dark
    cardGradient = Brush.verticalGradient(
        listOf(
            Color(0xCC29322C),
            Color(0xAD1D2520),
        ),
    ),
    // --nv-edge dark: linear-gradient(145deg, #aebbb15c, #4b5750)
    borderGradient = Brush.linearGradient(
        listOf(
            Color(0x5CAEBBB1),
            Color(0xFF4B5750),
        ),
    ),
    // Hero pinned card fill (dark) — 1:1 with the Teamily AI reference (#253D30).
    cardHeroColor = DuagenAIHeroFill,
    // Summary card keeps the value it had before the hero tint split.
    cardSummaryColor = Color(0xFF1E3A2B),
    heroCardBorder = Color(0x18AEBBB1),
    // Live measured recessed search field: #181C1B (R=24, G=28, B=27)
    surfaceRecessed = Color(0xFF181C1B),
    // Header sits on the canvas, so it matches it (no band at the top).
    statusbarBg = Color(0xFF1D2120),
    topbarBg = Color(0xFF1D2120),
    // Chat composer and header pill, approved Penpot Chat board (4 Dec 2026).
    composerBg = Color(0xFF1F2521),
    chromeEdge = Color(0xFF454B47),
    composerChip = Color(0xFF1D2120),
    listHeader = Color(0xFF1F2521),
    listCanvas = Color(0xFF171C18),
    listDivider = Color(0xFF404642),
    listCard = Color(0xFF282E2C),
    listCardEdge = Color(0xFF465048),
    searchFill = Color(0xFF1A1F1B),
    pillFill = Color(0xFF1D2120),
    pillEdge = Color(0xFF465149),
    tabIndicator = DuagenAIGreenDarkInk,
    stackMore = Color(0xFF323B36),
    stackMoreInk = DuagenAIInkDark,
    templateIconFill = Color(0xFF3E4842),
    feedHero = Color(0xFF070302),
    feedHeroText = Color(0xFFFFFFFF),
    feedHeroMuted = Color(0xFF9EA3AE),
    feedAccent = Color(0xFFF4A723),
    feedAccentSoft = Color(0xFF2A1C07),
    segmentOn = Color(0xFF424C44),
    segmentEdge = Color(0xFF424743),
    tagAgentFill = Color(0xFF545A56),
    tagAgentInk = Color(0xFFF7F9F6),
    tagFill = Color(0xFF323B36),
    artifactTileWeb = Color(0xFF22273B),
    artifactIconWeb = Color(0xFF8B8BF0),
    artifactTileDoc = Color(0xFF1F2A3A),
    artifactIconDoc = Color(0xFF7AA7F5),
    bookmarkOn = Color(0xFFF5B200),
    memoryCanvas = Color(0xFF1B201C),
    memoryDocCircle = Color(0xFF323B36),
    memoryTileProfile = Color(0xFF00B4D8),
    memoryTileActions = Color(0xFFFFD100),
    memoryTileArtifacts = Color(0xFF9D4EDD),
    memoryTileMeetings = Color(0xFFA2E4B6),
    memoryTileInk = Color(0xFFFFFFFF),
    memoryTileInkDark = Color(0xFF1A1A1A),
    memorySection = Color(0xFFB5C1B7),
    drawerPill = Color(0xFFCBE7D1),
    drawerPillInk = Color(0xFF14301F),
    drawerAvatar = Color(0xFF253D30),
    drawerAvatarInk = Color(0xFFCBE7D1),
    drawerDivider = Color(0xFF323B36),
    avatarTints = listOf(Color(0xFFFCE5A6), Color(0xFFCBEBF7), Color(0xFFF7D1DF), Color(0xFFCFE6FB), Color(0xFFF7D6EE), Color(0xFFD7F5E7)),
    // Floating dark dock fill, measured on the real Teamily AI app (4 Dec 2026): #1F2521.
    bottomnavBg = Color(0xFF1F2521),
    // Live measured primary text: #F7F9F7 (R=247, G=249, B=247)
    textPrimary = DuagenAIInkDark,
    // Section labels on the home list, sampled 8 Nov 2026: #B4BFB8
    textSecondary = DuagenAIInk2Dark,
    // --nv-glass-rim dark: #d1dad338
    border = Color(0x38D1DAD3),
    borderStrong = null,
    // Filter circle / round icon button fill.
    chromeFill = DuagenAISurfaceDarkHighest,
    // Header add button. Fill #CBE7D2, glyph #17201B.
    plusFill = DuagenAIGreenDark,
    plusIcon = DuagenAIGreenDarkOn,
    // Selected tab bubble #545A56, label #F7F9F7. Idle icons #EDF1ED.
    navSelected = Color(0xFF545A56),
    // Selected tab label is a pale green on the real Teamily AI app (4 Dec 2026), not white.
    navSelectedContent = Color(0xFFC1F0CE),
    iconIdle = Color(0xFFEDF1ED),
    accent = DuagenAIGreen,
    // Dark --nv-green-600 / -800 / -50 (same ramp steps as the light values).
    accentHover = Color(0xFF91D9A8),
    accentPressed = Color(0xFFC0F0CD),
    accentSoft = DuagenAIBrandSoftDark,
    // Dark --action-primary-text.
    accentContrast = Color(0xFF17201B),
    // --nv-brand-product / --nv-signal
    logoMint = DuagenAIMint,
    signalGreen = Color(0xFF00D95A),
    gradientStart = DuagenAIGreen,
    gradientEnd = DuagenAIMint,
    brandGradient = DuagenAIPrimaryGradient,
    // Chat bubbles, approved Penpot Chat board (4 Dec 2026).
    bubbleUser = Color(0xFF1E4632),
    bubbleUserText = Color(0xFFF7F9F6),
    bubbleAgent = Color(0xFF232B27),
    bubbleAgentText = DuagenAIInkDark,
    sendButton = DuagenAIGreen,
    sendButtonIcon = DuagenAIGreenOn,
    // Blank chat page. Right side stays #171C19. Lower left lifts to #222926.
    chatCanvas = Color(0xFF171C19),
    chatGlow = Color(0xFF222926),
    // Dark --nv-error-600 / -50 / -700.
    danger = DuagenAIErrorDark,
    dangerSoft = DuagenAIErrorDarkSoft,
    dangerInk = DuagenAIErrorDarkInk,
    primarySoft = DuagenAIGreenDarkSoft,
    primaryInk = DuagenAIGreenDarkInk,
    // Dark --nv-field-edge.
    fieldEdge = Color(0xFFAEBBB1),
    tileCyan = Color(0xFF3EC0EA),
    tileYellow = Color(0xFFF6C945),
    tileViolet = Color(0xFF9A7BFF),
    tileMint = Color(0xFF9BE3B8),
    tileInk = Color(0xFF17201B),
    tileBrown = Color(0xFF926343),
    tileRed = Color(0xFFE5484D),
    tileBlue = Color(0xFF2F7FED),
    tilePink = Color(0xFFE84A9B),
    // --nv-atmosphere dark: radial-gradient(ellipse at 8% 92%, #242b27 0, transparent 48%), #171c19
    atmosphereDeep = Color(0xFF242B27),
    atmosphereBase = Color(0xFF1D2120),
    atmosphereStop = 0.48f,
    toolActive = Color(0xFF42D982),
    notificationDot = Color(0xFFA2E4B6),
    // Dark --nv-notification-outline = #141816 ring.
    notificationOutline = Color(0xFF141816),
    // Matches the dark header (= canvas).
    avatarOnlineRing = Color(0xFF1D2120),
    restingShadowElevation = 6.dp,
    restingShadowAmbient = Color(0x55000000),
    restingShadowSpot = Color(0x88000000),
    // Subtle emerald ambient glow under the Send disc / primary CTAs.
    primaryGlowAmbient = Color(0x33087C45),
    primaryGlowSpot = Color(0x66087C45),
)

val TeamilyLightPalette = TeamilyPalette(
    // HTML phone `--canvas` (#EEF2EF). Cards stay white (`bgSurface`).
    // The real Teamily AI app paints its light screens pure white (measured
    // 4 Dec 2026, rulebook v0.6), not the old #EEF2EF canvas.
    bgCanvas = Color(0xFFFFFFFF),
    bgCanvasTop = Color(0xFFFFFFFF),
    bgCanvasBottom = Color(0xFFFFFFFF),
    bgCanvasGradient = Brush.verticalGradient(
        listOf(Color(0xFFFFFFFF), Color(0xFFFFFFFF)),
    ),
    bgSurface = DuagenAISurface,
    surfaceGradient = Brush.verticalGradient(
        0f to Color(0xB8FFFFFF),
        0.48f to Color(0x8AF7FBF9),
        1f to Color(0x7AECF3EF),
    ),
    bgElevated = DuagenAISurfaceLow,
    cardGradient = Brush.verticalGradient(
        listOf(
            Color(0xBDFAFCFB),
            Color(0x94F0F5F3),
        ),
    ),
    // --nv-edge: linear-gradient(145deg, #fff 0%, #e8ede9 35%, #cfd9d2 100%)
    borderGradient = Brush.linearGradient(
        0f to Color(0xFFFFFFFF),
        0.35f to Color(0xFFE8EDE9),
        1f to Color(0xFFCFD9D2),
    ),
    // Hero card fill — own token. Was `DuagenAIGreenSoft`, which is also the
    // nav pill's fill; that alias is what coupled the two surfaces.
    cardHeroColor = DuagenAIHeroCard,
    // Summary card keeps the value it had before the hero tint split.
    cardSummaryColor = DuagenAIGreenSoft,
    heroCardBorder = Color(0x18AEBBB1),
    surfaceRecessed = Color(0xFFF2F4F3),
    // Header sits on the white canvas (Teamily AI, 4 Dec 2026).
    statusbarBg = Color(0xFFFFFFFF),
    topbarBg = Color(0xFFFFFFFF),
    // Chat composer and header pill, approved Penpot Chat board (4 Dec 2026).
    composerBg = Color(0xFFF8FAF7),
    chromeEdge = Color(0xFFE6ECE8),
    composerChip = Color(0xFFFFFFFF),
    listHeader = Color(0xFFF8FAF7),
    listCanvas = Color(0xFFF9FBFA),
    listDivider = Color(0xFFEDF2EE),
    listCard = Color(0xFFFFFFFF),
    listCardEdge = Color(0xFFE3EAE6),
    searchFill = Color(0xFFEAEFEB),
    pillFill = Color(0xFFFFFFFF),
    pillEdge = Color(0xFFD2DBD8),
    tabIndicator = DuagenAIGreen,
    stackMore = DuagenAIInk2,
    stackMoreInk = Color(0xFFFFFFFF),
    templateIconFill = Color(0xFFEDF8F2),
    feedHero = Color(0xFF070302),
    feedHeroText = Color(0xFFFFFFFF),
    feedHeroMuted = Color(0xFF9EA3AE),
    feedAccent = Color(0xFFF4A723),
    feedAccentSoft = Color(0xFF2A1C07),
    segmentOn = Color(0xFFFFFFFF),
    segmentEdge = Color.Transparent,
    tagAgentFill = Color(0xFFDDF3E6),
    tagAgentInk = Color(0xFF087C45),
    tagFill = Color(0xFFEDF2EE),
    artifactTileWeb = Color(0xFFEEF2FE),
    artifactIconWeb = Color(0xFF5B5BD6),
    artifactTileDoc = Color(0xFFEEF5FE),
    artifactIconDoc = Color(0xFF3B82F6),
    bookmarkOn = Color(0xFFF5B200),
    memoryCanvas = Color(0xFFF3F7F6),
    memoryDocCircle = Color.Transparent,
    memoryTileProfile = Color(0xFF00B4D8),
    memoryTileActions = Color(0xFFFFD100),
    memoryTileArtifacts = Color(0xFF9D4EDD),
    memoryTileMeetings = Color(0xFF077C45),
    memoryTileInk = Color(0xFFFFFFFF),
    memoryTileInkDark = Color(0xFF1A1A1A),
    memorySection = Color(0xFF5C6B64),
    drawerPill = Color(0xFF077C45),
    drawerPillInk = Color(0xFFFFFFFF),
    drawerAvatar = Color(0xFFDDF3E6),
    drawerAvatarInk = Color(0xFF077C45),
    drawerDivider = Color(0xFFEDF2EE),
    avatarTints = listOf(Color(0xFFFCE5A6), Color(0xFFCBEBF7), Color(0xFFF7D1DF), Color(0xFFCFE6FB), Color(0xFFF7D6EE), Color(0xFFD7F5E7)),
    bottomnavBg = Color(0xFFF8FAF7),
    textPrimary = DuagenAIInk,
    textSecondary = DuagenAIInk2,
    border = DuagenAILine,
    borderStrong = Color(0xFFCBD4CE),
    // Filter circle fill, measured on Teamily AI (4 Dec 2026).
    chromeFill = Color(0xFFEDF2EE),
    // Light add button is solid green #0A8048 with a white glyph.
    plusFill = DuagenAIGreen,
    plusIcon = DuagenAIGreenOn,
    navSelected = DuagenAIGreenSoft,
    navSelectedContent = DuagenAIGreenInk,
    iconIdle = Color(0xFF26372E),
    accent = DuagenAIGreen,
    accentHover = Color(0xFF118A51),
    accentPressed = DuagenAIGreenInk,
    accentSoft = DuagenAIGreenSoft,
    accentContrast = DuagenAIGreenOn,
    logoMint = DuagenAIMint,
    signalGreen = Color(0xFF00D95A),
    gradientStart = DuagenAIGreen,
    gradientEnd = DuagenAIMint,
    brandGradient = DuagenAIPrimaryGradient,
    // Chat bubbles, approved Penpot Chat board (4 Dec 2026): soft green user
    // bubble with dark ink, white agent card.
    bubbleUser = Color(0xFFC3E6D0),
    bubbleUserText = Color(0xFF152A21),
    bubbleAgent = Color(0xFFFFFFFF),
    bubbleAgentText = DuagenAIInk,
    sendButton = DuagenAIGreen,
    sendButtonIcon = DuagenAIGreenOn,
    // Chat page: near-white with a soft green glow at the lower left.
    chatCanvas = Color(0xFFFBFBFB),
    chatGlow = Color(0xFFEBF4EF),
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
    tileMint = Color(0xFF9BE3B8),
    tileInk = Color(0xFF17201B),
    tileBrown = Color(0xFF926343),
    tileRed = Color(0xFFE5484D),
    tileBlue = Color(0xFF2F7FED),
    tilePink = Color(0xFFE84A9B),
    // --nv-atmosphere: radial-gradient(ellipse at 8% 92%, #e8f3ec 0, transparent 52%), #fafbfa
    atmosphereDeep = Color(0xFFE8F3EC),
    atmosphereBase = Color(0xFFEEF2EF),
    atmosphereStop = 0.52f,
    // --nv-green-700 (light --text-brand / active ink); #42D982 on #EEF2EF is 1.62:1.
    toolActive = DuagenAIGreen,
    notificationDot = DuagenAIGreen,
    // --nv-notification-outline = --nv-neutral-0.
    notificationOutline = Color(0xFFFFFFFF),
    avatarOnlineRing = Color(0xFFEEF2EF),
    restingShadowElevation = 4.dp,
    restingShadowAmbient = Color(0x0A284735),
    restingShadowSpot = Color(0x1F284735),
    // --nv-primary-shadow-hover: #06482a33 ambient, #087c4566 spot
    primaryGlowAmbient = Color(0x3306482A),
    primaryGlowSpot = Color(0x66087C45),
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
    /** User chat bubble: an 18dp pill, no tail (Penpot Chat board). */
    val userBubble = DuagenAIShapeTokens.chatBubbleMe
    /** Bottom sheets and the side drawer. */
    val sheet = RoundedCornerShape(24.dp)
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

    // Stitch DESIGN.md motion tokens (6 Dec 2026).
    /** `state-change`: a press, a toggle, ease-out. */
    const val durationStateChange = 120
    /** `tab-switch`: a tab or segment indicator slide. */
    const val durationTabSwitch = 180
    /** `surface-enter`: a sheet or expanding section opening. */
    const val durationSurfaceEnter = 220
    /** `surface-exit`: a sheet or section closing. */
    const val durationSurfaceExit = 150
    /** Stitch `cubic-bezier(0.2, 0, 0, 1)`, used by tab-switch and surface-enter. */
    val easeStandard = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    /** Stitch `cubic-bezier(0.3, 0, 1, 1)`, used by surface-exit. */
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
 * brand green, mint, and signal green stay on the palette; product marks
 * (Gmail, Slack, Drive, create tiles) stay here so a composable never
 * inlines `Color(0x...)`.
 */
object TeamilyMarks {
    /** Opaque white, used for logo paper and button ink. */
    val paper = Color(0xFFFFFFFF)

    /** Opaque black. Vector masks and text on [TeamilyPalette.signalGreen]. */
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
    val trackDark = Color(0xFF3A423D)
    val thumbDark = Color(0xFFD1DAD3)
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
