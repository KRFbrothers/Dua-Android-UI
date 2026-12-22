package ai.duagenai.design.core.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

// ===========================================================================
//  DuagenAI — Shape.kt
//  ---------------------------------------------------------------------------
//  Sirf woh shapes jo M3 ke 5 slots me fit nahi hote (chat bubble tail).
//
//  M3 ke 5 slots `DuagenAIMaterialShapes` mein hain (Dua-Duet `DuaShapes`),
//  aur `DuaGenAITheme` unhe `MaterialTheme.shapes` banata hai. Baaki custom
//  shapes `TeamilyShapes` (TeamilyTokens.kt) mein hain.
// ===========================================================================

/**
 * M3 shape slots aligned with `dua_warm_5_design_system.md`:
 * xs 6dp / sm 7dp / md 12dp / lg 20dp / xl 22dp (the design's card radius).
 */
val DuagenAIMaterialShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(7.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(22.dp),
)

/**
 * Custom shape tokens outside the 5 M3 slots (`dua_warm_5_design_system.md`).
 */
object DuagenAIShapeTokens {

    // --- Dua Warm 5 named radii --------------------------------------------
    /** Inline code chips: 6dp. */
    val inlineCode = RoundedCornerShape(6.dp)

    /** Status badges: 7dp. */
    val statusBadge = RoundedCornerShape(7.dp)

    /** Icon tiles and thumbnails: 12dp. */
    val iconTile = RoundedCornerShape(12.dp)

    /** Standard cards: 22dp (`--radius-card`). */
    val card = RoundedCornerShape(22.dp)

    /** Result rows in Global search and schedule rows in Channel info: 16dp. */
    val row = RoundedCornerShape(16.dp)

    /** Code blocks and form fields: 14dp (`--radius-code`). */
    val field = RoundedCornerShape(14.dp)

    /** Chat bubbles (both user and assistant): 20dp. */
    val chatBubble = RoundedCornerShape(20.dp)

    /** Bottom sheet top corners: 28dp (`--radius-sheet`). */
    val sheetTop = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

    // --- Chat bubbles (legacy aliases) -------------------------------------
    val chatBubbleMe = RoundedCornerShape(20.dp)

    val chatBubbleAgent = RoundedCornerShape(20.dp)

    // --- Task detail sheet -------------------------------------------------
    // The "What Dua wrote" card: the card radius.
    val pulseCard = card
}
