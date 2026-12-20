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
 * M3 ke 5 shape slots, Dua-Duet `DuaShapes` (ui/theme/Theme.kt) jaise:
 * 4 / 6 / 10 / 16 / 22dp. `DuaGenAITheme` inhe `MaterialTheme.shapes` banata hai.
 */
val DuagenAIMaterialShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp),
)

/**
 * DuagenAI ke custom shape tokens — M3 slots se bahar wale cases.
 *
 * Ye `MaterialTheme.shapes` ka hissa nahi hain (M3 me unki jagah nahi hai),
 * isliye inhe directly reference karo:
 *
 *     Surface(shape = DuagenAIShapeTokens.chatBubbleMe) { ... }
 */
object DuagenAIShapeTokens {

    // --- Chat bubbles ------------------------------------------------------
    // Approved Chat design: no tail.
    // User ka bubble ek 18dp pill hai.
    val chatBubbleMe = RoundedCornerShape(18.dp)

    // Agent ka message ek 24dp outlined card hai.
    val chatBubbleAgent = RoundedCornerShape(24.dp)

    // --- Dua home ----------------------------------------------------------
    // Workspace Pulse task card (Dua-Duet `HomePulseTaskCard`): 18dp corners.
    val pulseCard = RoundedCornerShape(18.dp)
}
