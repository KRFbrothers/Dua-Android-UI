package ai.duagenai.design.core.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

// ===========================================================================
//  DuagenAI — Shape.kt
//  ---------------------------------------------------------------------------
//  Sirf woh shapes jo M3 ke 5 slots me fit nahi hote (chat bubble tail).
//
//  M3 ka `Shapes` object yahan nahi hai: `DuaGenAITheme` `MaterialTheme.shapes`
//  ko `TeamilyShapes` se override karta hai (DuaGenAITheme.kt:285), isliye ek
//  doosra `Shapes` object sirf confusion tha, koi component use nahi karta tha.
//  Wahi baat baaki custom tokens par bhi lagu thi (card, composer, fab, avatar,
//  sheetTop, pill, thumbnail, imagePreview): sab ke sab zero call sites the.
//  Jo do actually use hote hain, wahi yahan bache hain.
// ===========================================================================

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
    // Approved Penpot Chat board (4 Dec 2026), 1:1 with Teamily AI: no tail.
    // User ka bubble ek 18dp pill hai.
    val chatBubbleMe = RoundedCornerShape(18.dp)

    // Agent ka message ek 24dp outlined card hai (Stitch "Dua Agent Chat").
    val chatBubbleAgent = RoundedCornerShape(24.dp)
}
