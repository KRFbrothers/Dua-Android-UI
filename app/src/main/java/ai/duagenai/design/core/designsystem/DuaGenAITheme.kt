package ai.duagenai.design.core.designsystem

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier

/* ============================================================================
 *  DuaGenAITheme — the ONE theme the whole kit reads.
 *
 *  WHY THIS FILE EXISTS
 *  --------------------
 *  Every screen is written against `DuaGenAITheme.colors`,
 *  `DuaGenAITheme.shapes`, `DuaGenAITextStyles`, `LocalDuaGenAISpacing` and a
 *  `DuaGenAITheme(darkTheme = …) { … }` wrapper; this file defines them.
 *
 *  THE SHAPE OF THE API (why an `object` with `operator fun invoke`)
 *  ----------------------------------------------------------------
 *  The screens use the name in TWO ways:
 *
 *      DuaGenAITheme(darkTheme = true) { ProfileScreen() }   // a wrapper
 *      DuaGenAITheme.colors.brandSoft                         // a token lookup
 *
 *  A plain composable function cannot also be an object, and a plain object
 *  cannot be "called" with a trailing lambda. Declaring it as an `object` with
 *  an `operator fun invoke` supports both call shapes, which is exactly what the
 *  call sites need — and it keeps the token lookups static, so a screen cannot
 *  accidentally read another theme's tokens.
 *
 *  WHERE THE COLOURS COME FROM
 *  ---------------------------
 *  Nothing is invented here: every value is read from [TeamilyLightPalette] /
 *  [TeamilyDarkPalette] in `TeamilyTokens.kt`, which carry the design's own
 *  measured values. This file only maps them onto M3's `ColorScheme` plus the
 *  handful of tokens the design uses that M3 has no slot for.
 *
 *  Follows the OS when `darkTheme` is omitted (`isSystemInDarkTheme()`), so a
 *  device-level dark-mode switch works without the app passing anything.
 * ==========================================================================*/

/**
 * The design tokens M3's [androidx.compose.material3.ColorScheme] has no slot
 * for.
 *
 * Read through `DuaGenAITheme.colors`; the values come from the Teamily
 * palettes so light and dark stay in one place.
 */
data class DuaGenAIColors(
    /** Pale brand fill behind a selected chip / brand badge. */
    val brandSoft: Color,
    /** Ink on [brandSoft]. */
    val onBrandSoft: Color,
    /** `--nv-brand-product`: the mint dot / brand accent. */
    val logoMint: Color,
    /** Ink on [logoMint] (the PRO badge). */
    val onLogoMint: Color,
    /** Field / pill fill for the drawer's search row. */
    val field: Color,
    /** The 1dp divider the settings lists draw between rows. */
    val hairline: Color,
)

/**
 * Corner shapes. All of them are rounded rectangles because the design is a
 * rounded M3 language — the numbers are the `--nv-radius-*` steps from
 * `TeamilyTokens.kt`.
 */
data class DuaGenAIShapes(
    /** Cards, menus, list containers — the 22dp card radius. */
    val card: Shape,
    /** Buttons and chips — `--nv-radius-pill`. */
    val pill: Shape,
    /** Bottom sheets — 28dp. */
    val sheet: Shape,
    /** Agent chat bubble: 20dp with the 6dp tail at the bottom start. */
    val agentBubble: Shape,
    /** Small avatar inside a chat bubble (28dp art in a 10dp round). */
    val avatarMessage: Shape,
    /** Avatar in a list row (40dp art in a 12dp round). */
    val avatarList: Shape,
    /** The big Profile avatar (72dp art in an 18dp round). */
    val avatarProfile: Shape,
    /** The rounded stat tile on Dua AI's workspace. */
    val statTile: Shape,
)

/**
 * The spacing scale the screens use for every gap.
 *
 * `gutter` is the screen's own horizontal inset (16dp, on the 4dp grid). The steps are the
 * design reference's own values, not a 4dp ladder: 2, 4, 6, 8, 10, 16, 24.
 *
 * The 8dp step (`smd`) was missing until now, and the gap it fills is real: the
 * app badge and the app name are 8dp apart, the search row sits 8dp below the
 * top bar, and the sort chips are 8dp apart. Every one of those was a literal
 * `8.dp` in a screen, because the scale had no name for it. A scale that cannot
 * express a value the design actually uses does not stop the value being used —
 * it only stops it being named, which is worse.
 *
 * Kept as a data class rather than a file of constants so a screen reads
 * `spacing.md` — one name, one value, no magic numbers.
 */
data class DuaGenAISpacing(
    /**
     * Screen edge inset — 16dp, the app-wide value. It was 14dp, off the 4dp
     * grid (Space audit, 14 Dec 2026); 16dp is the nearest grid step that
     * matches [homeGutter] and the Material 3 compact-window margin.
     */
    val gutter: Dp = 16.dp,
    /**
     * Agent home's own screen edge inset — 16dp, measured from the Teamily AI
     * Chats screen (filter button, plus button, section glyph and row avatars
     * all sit 16dp from the edge). Now the same value as [gutter]; kept as its
     * own name so home can move independently if the reference changes.
     */
    val homeGutter: Dp = 16.dp,
    /** 1dp — a hairline inset, e.g. the ring gap inside a badge. */
    val xxxs: Dp = 1.dp,
    /** 2dp — inside a chip. */
    val xxs: Dp = 2.dp,
    /** 4dp. */
    val xs: Dp = 4.dp,
    /** 6dp. */
    val sm: Dp = 6.dp,
    /** 8dp — between a badge and its label, and between adjacent chips. */
    val smd: Dp = 8.dp,
    /** 10dp. */
    val md: Dp = 10.dp,
    /** 16dp — between sections. */
    val lg: Dp = 16.dp,
    /** 24dp — above the last element on a sheet. */
    val xxl: Dp = 24.dp,
    /** 32dp — a wide inset, e.g. an empty state's side margin. */
    val xxxl: Dp = 32.dp,
    /** 48dp — a very wide inset, e.g. the top bar's title clearance. */
    val huge: Dp = 48.dp,
    /*
     * The t-shirt steps above are the design's own ladder (1/2/4/6/8/10/16/24/
     * 32/48). The values below are gaps the design also uses that fall OUTSIDE
     * that ladder. They are named `sN` for their exact dp so a reader never has
     * to guess what `s12` means, and so the ladder above stays a ladder instead
     * of growing a step for every one-off measurement.
     */
    /** 3dp — the mode toggle's track padding and the filter glyph's bar gap. */
    val s3: Dp = 3.dp,
    /** 5dp — the unread dot's vertical offset. */
    val s5: Dp = 5.dp,
    /** 9dp — gap between the Smart Pill's orb and its label (Dua-Duet `DuaSmartPillFab`). */
    val s9: Dp = 9.dp,
    /** 12dp — the Agents list's row gap and the header's vertical padding. */
    val s12: Dp = 12.dp,
    /** 14dp — an inner inset that happens to equal the gutter but is not one. */
    val s14: Dp = 14.dp,
    /** 15dp — the expanded Smart Pill's end padding (Dua-Duet `DuaSmartPillFab`). */
    val s15: Dp = 15.dp,
    /** 20dp — the Agents tab switcher's gap and a chat row's side padding. */
    val s20: Dp = 20.dp,
    /** 108dp — the Agents list's bottom inset, clearing the floating dock. */
    val s108: Dp = 108.dp,
    /** 112dp — the chat list's bottom inset, clearing the floating dock. */
    val s112: Dp = 112.dp,
    /** 146dp — the bottom inset of a snackbar on Dua home, clearing the composer and the floating dock. */
    val s146: Dp = 146.dp,
)

/** The spacing scale for the current composition. */
val LocalDuaGenAISpacing = staticCompositionLocalOf { DuaGenAISpacing() }

/**
 * The component-size scale — the second half of the same idea.
 *
 * A 40dp avatar is not a gap, and putting it in [DuaGenAISpacing] would make
 * `spacing.avatarList` read as nonsense. Sizes get their own scale so a screen
 * still never writes a bare `40.dp`, but the two scales keep their meanings:
 * [DuaGenAISpacing] is distance BETWEEN things, this is how big a thing IS.
 *
 * Read through `LocalDuaGenAISizes`, exactly like the spacing scale.
 */
data class DuaGenAISizes(
    /* ---- Icons and glyphs ---- */
    /** 11dp — the section header's chevron. */
    val iconChevron: Dp = 11.dp,
    /** 12dp — the verified check. */
    val iconVerified: Dp = 12.dp,
    /** 13dp — a section header's leading glyph and the unread dot. */
    val iconSection: Dp = 13.dp,
    /** 20dp — a top-bar or search-field icon. */
    val iconBase: Dp = 20.dp,
    /** Dua-Duet `DuaSearchField`: 18dp search and clear glyphs. */
    val searchIcon: Dp = 18.dp,
    /** 22dp — a dock tab glyph and a header button's icon. */
    val iconLg: Dp = 22.dp,
    /** 24dp — the Agents filter icon. */
    val iconXl: Dp = 24.dp,
    /** 28dp — the app badge and the Chats tab's mark. */
    val iconXxl: Dp = 28.dp,

    /* ---- Avatars ---- */
    /** 14dp — the mini badge inside a chat avatar. */
    val avatarBadge: Dp = 14.dp,
    /** 17dp — the mini badge on a 40dp avatar. */
    val avatarBadgeSm: Dp = 17.dp,
    /** 18dp — the mini badge on a 46dp avatar. */
    val avatarBadgeLg: Dp = 18.dp,
    /** 40dp — a list card's, a chat row's and the hero card's avatar. */
    val avatarList: Dp = 40.dp,
    /** 48dp — an Agents, team or automation card's leading avatar circle. */
    val avatarCard: Dp = 48.dp,

    /* ---- Controls ---- */
    /** 38dp — a mode-toggle cell and the Agents "Chat" capsule. */
    val controlChip: Dp = 38.dp,
    /** 40dp — an outlined pill button on a list card ("Chat", "Create"), inside a 48dp target. */
    val pillButton: Dp = 40.dp,
    /** 32dp — the selected pill of the Space segmented control and view toggle. */
    val segmentPill: Dp = 36.dp,
    /** 44dp — the drawn track of a segmented control, inside its 48dp touch box. */
    val segmentTrack: Dp = 44.dp,
    /** 40dp — a filter chip and a chat action pill. */
    val chipHeight: Dp = 40.dp,
    /** 72dp — the soft circle on an empty state. */
    val emptyIconCircle: Dp = 72.dp,
    /** 44dp — the type tile of a Space artifact card and a Memory shortcut card. */
    val spaceTile: Dp = 44.dp,
    /** 44dp — a circular header button's visual circle. */
    val controlButton: Dp = 48.dp,
    /** 48dp — the M3 minimum touch target, and a search field's height. */
    val touchTarget: Dp = 48.dp,
    /** 64dp — a list card's minimum height. */
    val listCardMin: Dp = 64.dp,
    /** Dua-Duet `DuaBottomNavigation`: 58dp dock capsule and Agents circle. */
    val dockHeight: Dp = 58.dp,
    /** 14dp — the sparkle in a Dua home smart prompt chip (Dua-Duet `HomeScreen`). */
    val smartPromptIcon: Dp = 14.dp,
    /** 260dp — the widest a Dua home smart prompt chip grows before it ellipsizes. */
    val smartPromptMaxWidth: Dp = 260.dp,
    /** 66dp — the Smart Pill's collapsed orb (Dua home, above the dock). */
    val orbFab: Dp = 66.dp,
    /** 38dp — the orb inside the expanded Smart Pill, next to its label. */
    val orbPill: Dp = 38.dp,
    /** 4dp — the soft lift under floating glass chrome (dock, composer, expanded Smart Pill). */
    val chromeShadow: Dp = 4.dp,
    /** 6dp light / 10dp dark — the expanded Smart Pill's lift (Dua-Duet `DuaSmartPillFab`). */
    val pillShadow: Dp = 6.dp,
    val pillShadowDark: Dp = 10.dp,
    /** Dua-Duet `DuaFloatingTopBar`: 3dp lift under the menu circle. */
    val topBarMenuShadow: Dp = 3.dp,
    /** Dua-Duet `DuaFloatingTopBar`: 34dp live orb in the centre circle. */
    val topBarOrb: Dp = 34.dp,
    /** Dua-Duet `DuaFloatingTopBar`: 38dp profile initial in the right capsule. */
    val topBarAvatar: Dp = 38.dp,
    /** 75dp — the hero card's minimum height (Teamily AI Chats: 75dp). */
    val heroMin: Dp = 75.dp,
    /** 75dp — the hero card's maximum height, so the card is a fixed 75dp. */
    val heroMax: Dp = 75.dp,
    /** 56dp — a top app bar's height (Layout & Spacing). */
    val topAppBar: Dp = 56.dp,
    /** 96dp — bottom padding so scrolling content clears the floating dock. */
    val dockContentPadding: Dp = 96.dp,

    /* ---- Strokes ---- */
    /** 0.5dp — a hairline border or divider. */
    val strokeHairline: Dp = 0.5.dp,
    /** 1dp — a standard border, and the verified tick's stroke. */
    val strokeThin: Dp = 1.dp,
    /** 2dp — a filter glyph bar. */
    val strokeBar: Dp = 2.dp,
    /** 2.5dp — the Agents tab switcher's underline. */
    val strokeBarThick: Dp = 2.5.dp,

    /* ---- Corner radii that are not in [TeamilyShapes] ---- */
    /** 28dp — the Agents search field's radius (a capsule at its 48dp height). */
    val radiusField: Dp = 28.dp,

    /* ---- Elevation ---- */

    /* ---- The filter glyph's three bars, longest on top ---- */
    /** 15dp — the filter glyph's top bar. */
    val filterBarLong: Dp = 15.dp,
    /** 10dp — the filter glyph's middle bar. */
    val filterBarMid: Dp = 10.dp,
    /** 5dp — the filter glyph's bottom bar. */
    val filterBarShort: Dp = 5.dp,
)

/** The component-size scale for the current composition. */
val LocalDuaGenAISizes = staticCompositionLocalOf { DuaGenAISizes() }

/**
 * The kit's type scale.
 *
 * Sizes and weights are the `--nv-type-*` steps from [TeamilyTypography], read
 * back through `MaterialTheme.typography` so a screen picks a ROLE (title, body,
 * caption) rather than a font size. The named styles below are the product's
 * own roles: a screen label, a list row, a bubble, and so on.
 *
 * Every one is `@Composable @ReadOnlyComposable`, so it stays correct when the
 * theme switches — no cached `TextStyle` can outlive the theme it came from.
 */
object DuaGenAITextStyles {

    /** Small all-caps label above a group ("ALERTS", "PRO"). */
    val eyebrow: TextStyle
        @Composable @ReadOnlyComposable get() = MaterialTheme.typography.labelMedium.copy(
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            letterSpacing = 0.8.sp,
        )

    /** The overline above a hero card ("DUA GEN AI"). */
    val kicker: TextStyle
        @Composable @ReadOnlyComposable get() = MaterialTheme.typography.labelMedium.copy(
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            letterSpacing = 0.4.sp,
        )

    /** A tappable row's title. */
    val rowTitle: TextStyle
        @Composable @ReadOnlyComposable get() = MaterialTheme.typography.bodyLarge.copy(
            fontWeight = FontWeight.Bold,
            fontSize = 14.5.sp,
        )

    /** A row's second line / a card's supporting copy. */
    val snippet: TextStyle
        @Composable @ReadOnlyComposable get() = MaterialTheme.typography.bodyMedium.copy(
            fontSize = 13.sp,
            lineHeight = 18.sp,
        )

    /** A timestamp, a count, a helper line. */
    val meta: TextStyle
        @Composable @ReadOnlyComposable get() = MaterialTheme.typography.labelMedium.copy(
            fontSize = 11.sp,
        )

    /** Chat bubble body. */
    val bubble: TextStyle
        @Composable @ReadOnlyComposable get() = MaterialTheme.typography.bodyLarge.copy(
            fontSize = 14.sp,
            lineHeight = 20.sp,
        )

    /**
     * The body inside a sent or received chat bubble: 15/22 regular.
     *
     * Distinct from [bubble] (14/20), which the composer field uses. All three
     * transcript bubbles (agent, user, error) rendered 15/22, so this is a
     * named token for that intended size, not a resize.
     */
    val chatBody: TextStyle
        @Composable @ReadOnlyComposable get() = MaterialTheme.typography.bodyLarge.copy(
            fontSize = 15.sp,
            lineHeight = 22.sp,
        )

    /** Button / chip label. */
    val button: TextStyle
        @Composable @ReadOnlyComposable get() = MaterialTheme.typography.bodyMedium.copy(
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
        )

    /** The Smart Pill's label: labelLarge at 13.5sp SemiBold (Dua-Duet `DuaSmartPillFab`). */
    val smartPill: TextStyle
        @Composable @ReadOnlyComposable get() = MaterialTheme.typography.labelLarge.copy(
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.5.sp,
        )

    /** The label of a pill button ("Chat", "Create"): 14/20 semibold. */
    val pillLabel: TextStyle
        @Composable @ReadOnlyComposable get() = MaterialTheme.typography.labelLarge.copy(
            fontWeight = FontWeight.SemiBold,
        )

    /** The dock's tab label. */
    val navLabel: TextStyle
        @Composable @ReadOnlyComposable get() = MaterialTheme.typography.labelMedium.copy(
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
        )

    /** A big number on a stat tile. */
    val statNumber: TextStyle
        @Composable @ReadOnlyComposable get() = MaterialTheme.typography.headlineMedium.copy(
            fontSize = 20.sp,
        )

    /* ------------------------------------------------------------------
     * The steps the 6-role scale above does not cover.
     *
     * The scale is 24 / 20 / 18 / 16 / 14 / 12. The home screen needs 17.5,
     * 17, 15, 14.5 and 13 as well, and until now it wrote each of those as a
     * literal `fontSize` on a `MaterialTheme.typography` role — eleven times.
     * That is the worst of both worlds: the role's line height and weight are
     * inherited from a size it is not, and the real size is invisible to the
     * theme.
     *
     * Each role below is the exact size, line height, weight and tracking the
     * screen rendered before, so this is a rename, not a redesign. They are
     * named for what they are, not for where they are used, so another screen
     * can pick them up.
     * ------------------------------------------------------------------ */

    /** The app name in the top bar: 20/24 bold, tight tracking. */
    val appTitle: TextStyle
        @Composable @ReadOnlyComposable get() = MaterialTheme.typography.headlineMedium.copy(
            fontSize = 20.sp,
            lineHeight = 24.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.01).em,
        )

    /** A search field's placeholder: 16/22 regular. */
    val searchPlaceholder: TextStyle
        @Composable @ReadOnlyComposable get() = MaterialTheme.typography.bodyMedium.copy(
            fontSize = 16.sp,
        )

    /** The title on the one filled hero card: 17.5/22 bold. */
    val heroTitle: TextStyle
        @Composable @ReadOnlyComposable get() = MaterialTheme.typography.bodyLarge.copy(
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            lineHeight = 22.sp,
        )

    /** A card's or a row's second line: 14/20 regular. */
    val supportingText: TextStyle
        @Composable @ReadOnlyComposable get() = MaterialTheme.typography.bodyMedium.copy(
            fontWeight = FontWeight.Normal,
            fontSize = 14.sp,
            lineHeight = 20.sp,
        )

    /** A chat row's title: 16/22 regular. */
    val chatRowTitle: TextStyle
        @Composable @ReadOnlyComposable get() = MaterialTheme.typography.bodyLarge.copy(
            fontWeight = FontWeight.Normal,
            fontSize = 16.sp,
            lineHeight = 22.sp,
        )

    /**
     * A drawer row's label: 17/26 regular.
     *
     * Starts from bodyLarge so the 26sp line height stays what the drawer
     * already rendered; [chatRowTitle] is 16/22 and would tighten the rows.
     */
    val drawerRow: TextStyle
        @Composable @ReadOnlyComposable get() = MaterialTheme.typography.bodyLarge.copy(
            fontWeight = FontWeight.Normal,
            fontSize = 17.sp,
        )

    /** A chat row's timestamp: 12/22 regular. */
    val chatRowTime: TextStyle
        @Composable @ReadOnlyComposable get() = MaterialTheme.typography.bodyMedium.copy(
            fontWeight = FontWeight.Normal,
            fontSize = 12.sp,
        )

    /** An empty state's heading: 14.5/20 regular. */
    val emptyTitle: TextStyle
        @Composable @ReadOnlyComposable get() = MaterialTheme.typography.bodyMedium.copy(
            fontWeight = FontWeight.Normal,
            fontSize = 14.5.sp,
            lineHeight = 20.sp,
        )

    /** An empty state's body line: 13/18 regular. */
    val emptyBody: TextStyle
        @Composable @ReadOnlyComposable get() = MaterialTheme.typography.bodyMedium.copy(
            fontWeight = FontWeight.Normal,
            fontSize = 13.sp,
            lineHeight = 18.sp,
        )

    /** A list section's label ("Chats · 0"): 12/16 bold. */
    val sectionLabel: TextStyle
        @Composable @ReadOnlyComposable get() = MaterialTheme.typography.bodyMedium.copy(
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            lineHeight = 16.sp,
        )

    /** The title of a dock tab's top bar ("Tasks", "Space", "Agents"): 26/36 regular. */
    val screenTitle: TextStyle
        @Composable @ReadOnlyComposable get() = MaterialTheme.typography.displaySmall.copy(
            fontWeight = FontWeight.Normal,
            fontSize = 26.sp,
            lineHeight = 36.sp,
        )

    /** The title of an inner screen, beside its Back circle ("Settings"): 20/28 semibold. */
    val innerTitle: TextStyle
        @Composable @ReadOnlyComposable get() = MaterialTheme.typography.titleLarge.copy(
            lineHeight = 28.sp,
        )

    /** The Dua home greeting and the hero line of sign-in and onboarding: 26/34 semibold. */
    val heroHeading: TextStyle
        @Composable @ReadOnlyComposable get() = MaterialTheme.typography.displaySmall.copy(
            fontSize = 26.sp,
            lineHeight = 34.sp,
            letterSpacing = 0.sp,
        )

    /** A filter chip's label: 13/18, semibold when selected. */
    val filterChip: TextStyle
        @Composable @ReadOnlyComposable get() = MaterialTheme.typography.bodyMedium.copy(
            fontSize = 13.sp,
            lineHeight = 18.sp,
        )

    /** A segmented control's tab label: 15/26. Weight is set by the caller. */
    val tabLabel: TextStyle
        @Composable @ReadOnlyComposable get() = MaterialTheme.typography.bodyLarge.copy(
            fontSize = 15.sp,
        )

    /**
     * The text a search field actually edits: 15/22.
     *
     * Distinct from [tabLabel] because this call site started from
     * `bodyMedium` (22sp line height) while the bare labels next to it started
     * from `LocalTextStyle`, which MaterialTheme sets to `bodyLarge` (26sp).
     * Keeping one role for both would silently add 4sp of leading to the field.
     */
    val fieldText: TextStyle
        @Composable @ReadOnlyComposable get() = MaterialTheme.typography.bodyMedium.copy(
            fontSize = 15.sp,
        )

    /** A small chip's label: 13.5/26. Weight is set by the caller. */
    val chipLabel: TextStyle
        @Composable @ReadOnlyComposable get() = MaterialTheme.typography.bodyLarge.copy(
            fontSize = 13.5.sp,
        )

    /** A card's title line: 16/26 bold. */
    val cardTitle: TextStyle
        @Composable @ReadOnlyComposable get() = MaterialTheme.typography.bodyLarge.copy(
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
        )

    /** A card's or empty state's body copy: 13.5/19. */
    val cardBody: TextStyle
        @Composable @ReadOnlyComposable get() = MaterialTheme.typography.bodyLarge.copy(
            fontSize = 13.5.sp,
            lineHeight = 19.sp,
        )

    /** A small action label inside a pill: 14/26. Weight is set by the caller. */
    val actionLabel: TextStyle
        @Composable @ReadOnlyComposable get() = MaterialTheme.typography.bodyLarge.copy(
            fontSize = 14.sp,
        )
}

/**
 * The app theme: M3 [MaterialTheme] + the kit's tokens.
 *
 * ```kotlin
 * DuaGenAITheme(darkTheme = true) { DuaGenAINavHost() }
 * ```
 *
 * @param darkTheme which palette to use. Defaults to the OS setting, so a
 *   device dark-mode switch is honoured without the app passing anything.
 */
object DuaGenAITheme {

    /** Corner shapes — the same in light and dark. */
    val shapes: DuaGenAIShapes = DuaGenAIShapes(
        card = TeamilyShapes.card,
        pill = TeamilyShapes.capsule,
        sheet = TeamilyShapes.sheet,
        agentBubble = DuagenAIShapeTokens.chatBubbleAgent,
        avatarMessage = RoundedCornerShape(10.dp),
        avatarList = RoundedCornerShape(12.dp),
        avatarProfile = RoundedCornerShape(18.dp),
        statTile = TeamilyShapes.lg,
    )

    /** The kit's own colour tokens for the theme currently in effect. */
    val colors: DuaGenAIColors
        @Composable @ReadOnlyComposable
        get() = if (isDark) DarkColors else LightColors

    private val LightColors = DuaGenAIColors(
        brandSoft = TeamilyLightPalette.accentSoft,
        onBrandSoft = TeamilyLightPalette.primaryInk,
        logoMint = TeamilyLightPalette.logoMint,
        onLogoMint = TeamilyLightPalette.tileInk,
        field = TeamilyLightPalette.chromeFill,
        hairline = TeamilyLightPalette.border,
    )

    private val DarkColors = DuaGenAIColors(
        brandSoft = TeamilyDarkPalette.accentSoft,
        onBrandSoft = TeamilyDarkPalette.primaryInk,
        logoMint = TeamilyDarkPalette.logoMint,
        onLogoMint = TeamilyDarkPalette.tileInk,
        field = TeamilyDarkPalette.chromeFill,
        hairline = TeamilyDarkPalette.border,
    )

    /**
     * True when the composition is running in the dark palette.
     *
     * Read from the ACTIVE background rather than from the parameter, so a
     * nested `DuaGenAITheme` and its tokens can never disagree.
     */
    val isDark: Boolean
        @Composable @ReadOnlyComposable
        get() = MaterialTheme.colorScheme.background.luminance() < 0.5f

    /** Applies the theme to [content]. */
    @Composable
    operator fun invoke(
        darkTheme: Boolean = isSystemInDarkTheme(),
        content: @Composable () -> Unit,
    ) {
        val palette = if (darkTheme) TeamilyDarkPalette else TeamilyLightPalette
        MaterialExpressiveTheme(
            colorScheme = if (darkTheme) darkScheme(palette) else lightScheme(palette),
            motionScheme = MotionScheme.expressive(),
            typography = TeamilyTypography,
            shapes = DuagenAIMaterialShapes,
        ) {
            val view = LocalView.current
            if (!view.isInEditMode) {
                SideEffect {
                    val window = view.context.findActivity()?.window ?: return@SideEffect
                    // Dark theme: light icons. Light theme: dark icons.
                    val insetsController = WindowCompat.getInsetsController(window, view)
                    insetsController.isAppearanceLightStatusBars = !darkTheme
                    insetsController.isAppearanceLightNavigationBars = !darkTheme
                }
            }
            CompositionLocalProvider(
                LocalDuaGenAISpacing provides DuaGenAISpacing(),
                LocalDuaGenAISizes provides DuaGenAISizes(),
            ) {
                // True edge-to-edge: no opaque status-bar band on top. Each
                // screen's own background / top bar fill draws behind the
                // transparent status bar; the icon colour is set just above.
                content()
            }
        }
    }

    /** The light [TeamilyPalette] mapped onto M3's roles. */
    internal fun lightScheme(p: TeamilyPalette) = lightColorScheme(
        primary = p.accent,
        onPrimary = p.accentContrast,
        primaryContainer = p.accentSoft,
        onPrimaryContainer = p.textPrimary,
        // Secondary, tertiary, surfaceVariant and error follow Dua-Duet
        // `buildLightColorScheme` (ui/theme/Theme.kt).
        secondary = DuagenAIActionBlack,
        onSecondary = DuagenAISurface,
        secondaryContainer = DuagenAILine,
        onSecondaryContainer = p.textPrimary,
        tertiary = DuagenAIInfo,
        onTertiary = DuagenAISurface,
        tertiaryContainer = DuagenAIInfoSoft,
        onTertiaryContainer = DuagenAIInfo,
        background = p.bgCanvas,
        onBackground = p.textPrimary,
        surface = p.bgSurface,
        onSurface = p.textPrimary,
        surfaceVariant = DuagenAIHeroCard,
        onSurfaceVariant = p.textSecondary,
        outline = p.borderStrong ?: p.border,
        outlineVariant = p.border,
        error = p.danger,
        onError = DuagenAIErrorOn,
        errorContainer = p.dangerSoft,
        onErrorContainer = p.danger,
        inverseSurface = p.textPrimary,
        inverseOnSurface = p.bgCanvas,
        // M3 surface roles (dialogs, menus, sheets, nav bars read these).
        // Unset, they fall back to M3's baseline purple-grey tones. Mapped
        // lightest -> darkest from existing palette tokens; no new colors.
        surfaceContainerLowest = p.bgSurface,
        surfaceContainerLow = DuagenAISurfaceLow,
        surfaceContainer = DuagenAILayerBase,
        surfaceContainerHigh = DuagenAILayerBase,
        surfaceContainerHighest = DuagenAIHeroCard,
        surfaceDim = p.bgCanvas,
        surfaceBright = p.bgSurface,
        surfaceTint = p.accent,
        scrim = Color.Black,
    )

    /** The dark [TeamilyPalette] mapped onto M3's roles. */
    internal fun darkScheme(p: TeamilyPalette) = darkColorScheme(
        primary = p.accent,
        onPrimary = p.accentContrast,
        primaryContainer = p.accentSoft,
        onPrimaryContainer = p.textPrimary,
        // Secondary, tertiary, surfaceVariant and error follow Dua-Duet
        // `buildDarkColorScheme` (ui/theme/Theme.kt).
        secondary = DuagenAIActionBlackDark,
        onSecondary = DuagenAIActionBlack,
        secondaryContainer = DuagenAIChromeActiveDark,
        onSecondaryContainer = p.textPrimary,
        tertiary = DuagenAIInfoDark,
        onTertiary = p.bgCanvas,
        tertiaryContainer = DuagenAIInfoDarkSoft,
        onTertiaryContainer = DuagenAIInfoDark,
        background = p.bgCanvas,
        onBackground = p.textPrimary,
        surface = p.bgSurface,
        onSurface = p.textPrimary,
        surfaceVariant = DuagenAISurfaceDarkMuted,
        onSurfaceVariant = p.textSecondary,
        outline = p.borderStrong ?: p.border,
        outlineVariant = p.border,
        error = DuagenAIErrorDark,
        onError = DuagenAIErrorDarkOn,
        errorContainer = DuagenAIErrorDarkSoft,
        onErrorContainer = DuagenAIErrorDarkInk,
        inverseSurface = p.textPrimary,
        inverseOnSurface = p.bgCanvas,
        // M3 surface roles, darkest -> lightest from the warm-charcoal tokens.
        surfaceContainerLowest = p.bgCanvas,
        surfaceContainerLow = p.bgSurface,
        surfaceContainer = p.bgElevated,
        surfaceContainerHigh = p.bgElevated,
        surfaceContainerHighest = DuagenAISurfaceDarkHighest,
        surfaceDim = p.bgCanvas,
        surfaceBright = DuagenAISurfaceDarkHighest,
        surfaceTint = p.accent,
        scrim = Color.Black,
    )
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
