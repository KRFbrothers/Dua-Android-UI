package ai.duagenai.design.core.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Search
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Single source of truth for shared UI icons in Dua Gen AI.
 *
 * Defaults to Material [Icons.Outlined] (with `AutoMirrored` variants for
 * directional glyphs) so navigation bars, headers, sheets and controls share
 * one consistent stroke weight across the app. Filled variants are reserved
 * for active/selected toggle states.
 */
object DuaIcons {
    val Add: ImageVector = Icons.Outlined.Add
    val Back: ImageVector = Icons.AutoMirrored.Outlined.ArrowBack
    val Close: ImageVector = Icons.Outlined.Close
    val ChevronDown: ImageVector = Icons.Outlined.KeyboardArrowDown
    val Send: ImageVector = Icons.AutoMirrored.Outlined.Send
    val Search: ImageVector = Icons.Outlined.Search
    val History: ImageVector = Icons.Outlined.History
    val MoreHoriz: ImageVector = Icons.Outlined.MoreHoriz
}
