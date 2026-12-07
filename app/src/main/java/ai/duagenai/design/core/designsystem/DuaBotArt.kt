package ai.duagenai.design.core.designsystem

import androidx.compose.ui.graphics.Color

/**
 * Colours of the Dua Bot agent character. The art is drawn the same in light and dark mode: a white head on
 * a pastel tile, so these are fixed values, not theme-driven. Only the drawing in `core/ui/DuaBotAvatar.kt`
 * reads them.
 */
object DuaBotArt {
    val ink = Color(0xFF1D2120)
    val head = Color(0xFFFFFFFF)
    val antenna = Color(0xFF087C45)
    val beret = Color(0xFFE8528E)
    val crown = Color(0xFFF7C948)
    val headset = Color(0xFF2EBE6E)
    val cup = Color(0xFFFFF3C4)
    val chartBar = Color(0xFFF28C28)
    val shades = Color(0xFF1D2120)

    /** Background tint per `AgentLook.BACKGROUNDS` key. */
    fun background(key: String): Color = when (key) {
        "pink" -> Color(0xFFFCE4EC)
        "cyan" -> Color(0xFFD6F5F7)
        "cream" -> Color(0xFFFFF1D6)
        "lilac" -> Color(0xFFE9E3FA)
        "sky" -> Color(0xFFD9ECFB)
        else -> Color(0xFFDDF3E5)
    }
}
