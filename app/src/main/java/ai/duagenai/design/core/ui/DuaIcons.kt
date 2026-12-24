package ai.duagenai.design.core.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.TeamilyMarks
import androidx.annotation.DrawableRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * Single source of truth for shared UI icons in Dua Gen AI.
 *
 * The chrome and chat icons are Lucide 1.96.0 (ISC, text in `assets/licenses/lucide-ISC.txt`):
 * the official 24x24 paths, drawn with a 1.75 round stroke. New code uses these.
 * [Add], [Back], [Close], [Send] and [MoreHoriz] stay Material until the screens
 * that use them move to [Plus], [ArrowLeft], [X], [ArrowUp] and [MoreHorizontal].
 *
 * The lowercase [DrawableRes] values are the Dua Warm vector drawables: render them with
 * `Icon(painterResource(DuaIcons.<name>), ...)` and a theme-role tint.
 */
object DuaIcons {
    val Add: ImageVector = Icons.Outlined.Add
    val Back: ImageVector = Icons.AutoMirrored.Outlined.ArrowBack
    val Close: ImageVector = Icons.Outlined.Close
    val Send: ImageVector = Icons.AutoMirrored.Outlined.Send
    val MoreHoriz: ImageVector = Icons.Outlined.MoreHoriz

    // --- Lucide: Navigation and top bar ---
    val Menu: ImageVector by lazy {
        lucide(
            "Menu",
            "M4 5h16",
            "M4 12h16",
            "M4 19h16"
        )
    }

    val ArrowLeft: ImageVector by lazy {
        lucide(
            "ArrowLeft",
            "m12 19-7-7 7-7",
            "M19 12H5",
            autoMirror = true
        )
    }

    val Search: ImageVector by lazy {
        lucide(
            "Search",
            "m21 21-4.34-4.34",
            "M3 11a8 8 0 1 0 16 0a8 8 0 1 0 -16 0z"
        )
    }

    val Bell: ImageVector by lazy {
        lucide(
            "Bell",
            "M10.268 21a2 2 0 0 0 3.464 0",
            "M3.262 15.326A1 1 0 0 0 4 17h16a1 1 0 0 0 .74-1.673C19.41 13.956 18 12.499 18 8A6 6 0 0 0 6 8" +
                "c0 4.499-1.411 5.956-2.738 7.326"
        )
    }

    val Plus: ImageVector by lazy {
        lucide(
            "Plus",
            "M5 12h14",
            "M12 5v14"
        )
    }

    val SlidersHorizontal: ImageVector by lazy {
        lucide(
            "SlidersHorizontal",
            "M10 5H3",
            "M12 19H3",
            "M14 3v4",
            "M16 17v4",
            "M21 12h-9",
            "M21 19h-5",
            "M21 5h-7",
            "M8 10v4",
            "M8 12H3"
        )
    }

    val Settings: ImageVector by lazy {
        lucide(
            "Settings",
            "M9.671 4.136" +
                "a2.34 2.34 0 0 1 4.659 0 2.34 2.34 0 0 0 3.319 1.915 2.34 2.34 0 0 1 2.33 4.033 2.34 2.34 0 0" +
                " 0 0 3.831 2.34 2.34 0 0 1-2.33 4.033 2.34 2.34 0 0 0-3.319 1.915 2.34 2.34 0 0 1-4.659 0 2.34" +
                " 2.34 0 0 0-3.32-1.915 2.34 2.34 0 0 1-2.33-4.033 2.34 2.34 0 0 0 0-3.831" +
                "A2.34 2.34 0 0 1 6.35 6.051a2.34 2.34 0 0 0 3.319-1.915",
            "M9 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z"
        )
    }

    val X: ImageVector by lazy {
        lucide(
            "X",
            "M18 6 6 18",
            "m6 6 12 12"
        )
    }

    val ChevronRight: ImageVector by lazy {
        lucide(
            "ChevronRight",
            "m9 18 6-6-6-6",
            autoMirror = true
        )
    }

    val ChevronDown: ImageVector by lazy {
        lucide(
            "ChevronDown",
            "m6 9 6 6 6-6"
        )
    }

    val MoreHorizontal: ImageVector by lazy {
        lucide(
            "MoreHorizontal",
            "M11 12a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z",
            "M18 12a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z",
            "M4 12a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z"
        )
    }

    val ChevronUp: ImageVector by lazy {
        lucide(
            "ChevronUp",
            "m18 15-6-6-6 6"
        )
    }

    val MoreVertical: ImageVector by lazy {
        lucide(
            "MoreVertical",
            "M11 12a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z",
            "M11 5a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z",
            "M11 19a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z"
        )
    }

    val ExternalLink: ImageVector by lazy {
        lucide(
            "ExternalLink",
            "M15 3h6v6",
            "M10 14 21 3",
            "M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6",
            autoMirror = true
        )
    }

    val LogIn: ImageVector by lazy {
        lucide(
            "LogIn",
            "m10 17 5-5-5-5",
            "M15 12H3",
            "M15 3h4a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2h-4",
            autoMirror = true
        )
    }

    val LogOut: ImageVector by lazy {
        lucide(
            "LogOut",
            "m16 17 5-5-5-5",
            "M21 12H9",
            "M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4",
            autoMirror = true
        )
    }

    val SearchX: ImageVector by lazy {
        lucide(
            "SearchX",
            "m13.5 8.5-5 5",
            "m8.5 8.5 5 5",
            "M3 11a8 8 0 1 0 16 0a8 8 0 1 0 -16 0z",
            "m21 21-4.3-4.3"
        )
    }

    // --- Lucide: Tabs and drawer ---
    val Home: ImageVector by lazy {
        lucide(
            "Home",
            "M15 21v-8a1 1 0 0 0-1-1h-4a1 1 0 0 0-1 1v8",
            "M3 10a2 2 0 0 1 .709-1.528l7-6a2 2 0 0 1 2.582 0l7 6A2 2 0 0 1 21 10v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z"
        )
    }

    val MessageSquare: ImageVector by lazy {
        lucide(
            "MessageSquare",
            "M22 17a2 2 0 0 1-2 2H6.828a2 2 0 0 0-1.414.586l-2.202 2.202A.71.71 0 0 1 2 21.286V5" +
                "a2 2 0 0 1 2-2h16a2 2 0 0 1 2 2z"
        )
    }

    val CheckSquare: ImageVector by lazy {
        lucide(
            "CheckSquare",
            "M21 10.656V19a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h12.344",
            "m9 11 3 3L22 4"
        )
    }

    val Sparkles: ImageVector by lazy {
        lucide(
            "Sparkles",
            "M11.017 2.814a1 1 0 0 1 1.966 0l1.051 5.558a2 2 0 0 0 1.594 1.594l5.558 1.051a1 1 0 0 1 0 1.966" +
                "l-5.558 1.051a2 2 0 0 0-1.594 1.594l-1.051 5.558a1 1 0 0 1-1.966 0l-1.051-5.558" +
                "a2 2 0 0 0-1.594-1.594l-5.558-1.051a1 1 0 0 1 0-1.966l5.558-1.051a2 2 0 0 0 1.594-1.594z",
            "M20 2v4",
            "M22 4h-4",
            "M2 20a2 2 0 1 0 4 0a2 2 0 1 0 -4 0z"
        )
    }

    val Folder: ImageVector by lazy {
        lucide(
            "Folder",
            "M20 20a2 2 0 0 0 2-2V8a2 2 0 0 0-2-2h-7.9a2 2 0 0 1-1.69-.9L9.6 3.9A2 2 0 0 0 7.93 3H4" +
                "a2 2 0 0 0-2 2v13a2 2 0 0 0 2 2Z"
        )
    }

    val Bot: ImageVector by lazy {
        lucide(
            "Bot",
            "M12 8V4H8",
            "M6 8h12a2 2 0 0 1 2 2v8a2 2 0 0 1 -2 2h-12a2 2 0 0 1 -2 -2v-8a2 2 0 0 1 2 -2z",
            "M2 14h2",
            "M20 14h2",
            "M15 13v2",
            "M9 13v2"
        )
    }

    val Layers: ImageVector by lazy {
        lucide(
            "Layers",
            "M12.83 2.18a2 2 0 0 0-1.66 0L2.6 6.08a1 1 0 0 0 0 1.83l8.58 3.91a2 2 0 0 0 1.66 0l8.58-3.9" +
                "a1 1 0 0 0 0-1.83z",
            "M2 12a1 1 0 0 0 .58.91l8.6 3.91a2 2 0 0 0 1.65 0l8.58-3.9A1 1 0 0 0 22 12",
            "M2 17a1 1 0 0 0 .58.91l8.6 3.91a2 2 0 0 0 1.65 0l8.58-3.9A1 1 0 0 0 22 17"
        )
    }

    val Monitor: ImageVector by lazy {
        lucide(
            "Monitor",
            "M4 3h16a2 2 0 0 1 2 2v10a2 2 0 0 1 -2 2h-16a2 2 0 0 1 -2 -2v-10a2 2 0 0 1 2 -2z",
            "M8 21L16 21",
            "M12 17L12 21"
        )
    }

    val Puzzle: ImageVector by lazy {
        lucide(
            "Puzzle",
            "M15.39 4.39a1 1 0 0 0 1.68-.474 2.5 2.5 0 1 1 3.014 3.015 1 1 0 0 0-.474 1.68l1.683 1.682" +
                "a2.414 2.414 0 0 1 0 3.414L19.61 15.39" +
                "a1 1 0 0 1-1.68-.474 2.5 2.5 0 1 0-3.014 3.015 1 1 0 0 1 .474 1.68l-1.683 1.682" +
                "a2.414 2.414 0 0 1-3.414 0L8.61 19.61" +
                "a1 1 0 0 0-1.68.474 2.5 2.5 0 1 1-3.014-3.015 1 1 0 0 0 .474-1.68l-1.683-1.682" +
                "a2.414 2.414 0 0 1 0-3.414L4.39 8.61" +
                "a1 1 0 0 1 1.68.474 2.5 2.5 0 1 0 3.014-3.015 1 1 0 0 1-.474-1.68l1.683-1.682" +
                "a2.414 2.414 0 0 1 3.414 0z"
        )
    }

    val SquarePen: ImageVector by lazy {
        lucide(
            "SquarePen",
            "M12 3H5a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7",
            "M18.375 2.625a1 1 0 0 1 3 3l-9.013 9.014a2 2 0 0 1-.853.505l-2.873.84a.5.5 0 0 1-.62-.62" +
                "l.84-2.873a2 2 0 0 1 .506-.852z"
        )
    }

    val User: ImageVector by lazy {
        lucide(
            "User",
            "M19 21v-2a4 4 0 0 0-4-4H9a4 4 0 0 0-4 4v2",
            "M8 7a4 4 0 1 0 8 0a4 4 0 1 0 -8 0z"
        )
    }

    val UserPlus: ImageVector by lazy {
        lucide(
            "UserPlus",
            "M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2",
            "M5 7a4 4 0 1 0 8 0a4 4 0 1 0 -8 0z",
            "M19 8L19 14",
            "M22 11L16 11"
        )
    }

    val KeyRound: ImageVector by lazy {
        lucide(
            "KeyRound",
            "M2.586 17.414A2 2 0 0 0 2 18.828V21a1 1 0 0 0 1 1h3a1 1 0 0 0 1-1v-1a1 1 0 0 1 1-1h1" +
                "a1 1 0 0 0 1-1v-1a1 1 0 0 1 1-1h.172a2 2 0 0 0 1.414-.586l.814-.814a6.5 6.5 0 1 0-4-4z",
            "M16 7.5a0.5 0.5 0 1 0 1 0a0.5 0.5 0 1 0 -1 0z"
        )
    }

    val Wrench: ImageVector by lazy {
        lucide(
            "Wrench",
            "M14.7 6.3a1 1 0 0 0 0 1.4l1.6 1.6a1 1 0 0 0 1.4 0l3.106-3.105c.32-.322.863-.22.983.218" +
                "a6 6 0 0 1-8.259 7.057l-7.91 7.91a1 1 0 0 1-2.999-3l7.91-7.91a6 6 0 0 1 7.057-8.259" +
                "c.438.12.54.662.219.984z"
        )
    }

    val Moon: ImageVector by lazy {
        lucide(
            "Moon",
            "M20.985 12.486a9 9 0 1 1-9.473-9.472c.405-.022.617.46.402.803a6 6 0 0 0 8.268 8.268" +
                "c.344-.215.825-.004.803.401"
        )
    }

    val Info: ImageVector by lazy {
        lucide(
            "Info",
            "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z",
            "M12 16v-4",
            "M12 8h.01"
        )
    }

    val Code2: ImageVector by lazy {
        lucide(
            "Code2",
            "m18 16 4-4-4-4",
            "m6 8-4 4 4 4",
            "m14.5 4-5 16"
        )
    }

    // --- Lucide: Chat composer and actions ---
    val ArrowUp: ImageVector by lazy {
        lucide(
            "ArrowUp",
            "m5 12 7-7 7 7",
            "M12 19V5"
        )
    }

    val AudioLines: ImageVector by lazy {
        lucide(
            "AudioLines",
            "M2 10v3",
            "M6 6v11",
            "M10 3v18",
            "M14 8v7",
            "M18 5v13",
            "M22 10v3"
        )
    }

    val Mic: ImageVector by lazy {
        lucide(
            "Mic",
            "M12 19v3",
            "M19 10v2a7 7 0 0 1-14 0v-2",
            "M12 2h0a3 3 0 0 1 3 3v7a3 3 0 0 1 -3 3h-0a3 3 0 0 1 -3 -3v-7a3 3 0 0 1 3 -3z"
        )
    }

    val Paperclip: ImageVector by lazy {
        lucide(
            "Paperclip",
            "m16 6-8.414 8.586a2 2 0 0 0 2.829 2.829l8.414-8.586a4 4 0 1 0-5.657-5.657l-8.379 8.551" +
                "a6 6 0 1 0 8.485 8.485l8.379-8.551"
        )
    }

    val Square: ImageVector by lazy {
        lucide(
            "Square",
            "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-14a2 2 0 0 1 2 -2z"
        )
    }

    val WandSparkles: ImageVector by lazy {
        lucide(
            "WandSparkles",
            "m21.64 3.64-1.28-1.28a1.21 1.21 0 0 0-1.72 0L2.36 18.64a1.21 1.21 0 0 0 0 1.72l1.28 1.28" +
                "a1.2 1.2 0 0 0 1.72 0L21.64 5.36a1.2 1.2 0 0 0 0-1.72",
            "m14 7 3 3",
            "M5 6v4",
            "M19 14v4",
            "M10 2v2",
            "M7 8H3",
            "M21 16h-4",
            "M11 3H9"
        )
    }

    val Image: ImageVector by lazy {
        lucide(
            "Image",
            "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-14a2 2 0 0 1 2 -2z",
            "M7 9a2 2 0 1 0 4 0a2 2 0 1 0 -4 0z",
            "m21 15-3.086-3.086a2 2 0 0 0-2.828 0L6 21"
        )
    }

    val Copy: ImageVector by lazy {
        lucide(
            "Copy",
            "M10 8h10a2 2 0 0 1 2 2v10a2 2 0 0 1 -2 2h-10a2 2 0 0 1 -2 -2v-10a2 2 0 0 1 2 -2z",
            "M4 16c-1.1 0-2-.9-2-2V4c0-1.1.9-2 2-2h10c1.1 0 2 .9 2 2"
        )
    }

    val Check: ImageVector by lazy {
        lucide(
            "Check",
            "M20 6 9 17l-5-5"
        )
    }

    val RefreshCw: ImageVector by lazy {
        lucide(
            "RefreshCw",
            "M3 12a9 9 0 0 1 9-9 9.75 9.75 0 0 1 6.74 2.74L21 8",
            "M21 3v5h-5",
            "M21 12a9 9 0 0 1-9 9 9.75 9.75 0 0 1-6.74-2.74L3 16",
            "M8 16H3v5"
        )
    }

    val Share2: ImageVector by lazy {
        lucide(
            "Share2",
            "M15 5a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z",
            "M3 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z",
            "M15 19a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z",
            "M8.59 13.51L15.42 17.49",
            "M15.41 6.51L8.59 10.49"
        )
    }

    val Trash2: ImageVector by lazy {
        lucide(
            "Trash2",
            "M10 11v6",
            "M14 11v6",
            "M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6",
            "M3 6h18",
            "M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"
        )
    }

    val Pin: ImageVector by lazy {
        lucide(
            "Pin",
            "M12 17v5",
            "M9 10.76a2 2 0 0 1-1.11 1.79l-1.78.9A2 2 0 0 0 5 15.24V16a1 1 0 0 0 1 1h12a1 1 0 0 0 1-1v-.76" +
                "a2 2 0 0 0-1.11-1.79l-1.78-.9A2 2 0 0 1 15 10.76V7a1 1 0 0 1 1-1 2 2 0 0 0 0-4H8" +
                "a2 2 0 0 0 0 4 1 1 0 0 1 1 1z"
        )
    }

    val Brain: ImageVector by lazy {
        lucide(
            "Brain",
            "M12 18V5",
            "M15 13a4.17 4.17 0 0 1-3-4 4.17 4.17 0 0 1-3 4",
            "M17.707 6.294A3 3 0 1 0 12 5a3 3 0 1 0-5.707 1.294",
            "M17.996 5.125a4 4 0 0 1 2.526 5.77",
            "M18 18a4 4 0 0 0 2-7.465",
            "M19.967 17.482a4 4 0 1 1-7.967.517 4 4 0 1 1-7.967-.517",
            "M6 18a4 4 0 0 1-2-7.465",
            "M6.004 5.125a4 4 0 0 0-2.526 5.77"
        )
    }

    val Lightbulb: ImageVector by lazy {
        lucide(
            "Lightbulb",
            "M15 14c.2-1 .7-1.7 1.5-2.5 1-.9 1.5-2.2 1.5-3.5A6 6 0 0 0 6 8c0 1 .2 2.2 1.5 3.5.7.7 1.3 1.5 1.5 2.5",
            "M9 18h6",
            "M10 22h4"
        )
    }

    val File: ImageVector by lazy {
        lucide(
            "File",
            "M6 22a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h8a2.4 2.4 0 0 1 1.704.706l3.588 3.588A2.4 2.4 0 0 1 20 8v12" +
                "a2 2 0 0 1-2 2z",
            "M14 2v5a1 1 0 0 0 1 1h5",
            autoMirror = true
        )
    }

    val FileText: ImageVector by lazy {
        lucide(
            "FileText",
            "M6 22a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h8a2.4 2.4 0 0 1 1.704.706l3.588 3.588A2.4 2.4 0 0 1 20 8v12" +
                "a2 2 0 0 1-2 2z",
            "M14 2v5a1 1 0 0 0 1 1h5",
            "M10 9H8",
            "M16 13H8",
            "M16 17H8"
        )
    }

    val Link: ImageVector by lazy {
        lucide(
            "Link",
            "m11 6 1.5-1.5a5 5 0 0 1 8.415 3.51A5 5 0 0 1 19.5 11.5L18 13",
            "m13 18-1.5 1.5a5 5 0 0 1-8.415-3.51A5 5 0 0 1 4.5 12.5L6 11",
            "m9 15 6-6"
        )
    }

    // --- Lucide: Tasks ---
    val ListChecks: ImageVector by lazy {
        lucide(
            "ListChecks",
            "M13 5h8",
            "M13 12h8",
            "M13 19h8",
            "m3 17 2 2 4-4",
            "m3 7 2 2 4-4"
        )
    }

    val Play: ImageVector by lazy {
        lucide(
            "Play",
            "M5 5a2 2 0 0 1 3.008-1.728l11.997 6.998a2 2 0 0 1 .003 3.458l-12 7A2 2 0 0 1 5 19z"
        )
    }

    val RotateCcw: ImageVector by lazy {
        lucide(
            "RotateCcw",
            "M3 12a9 9 0 1 0 9-9 9.75 9.75 0 0 0-6.74 2.74L3 8",
            "M3 3v5h5"
        )
    }

    val FastForward: ImageVector by lazy {
        lucide(
            "FastForward",
            "M12 6a2 2 0 0 1 3.414-1.414l6 6a2 2 0 0 1 0 2.828l-6 6A2 2 0 0 1 12 18z",
            "M2 6a2 2 0 0 1 3.414-1.414l6 6a2 2 0 0 1 0 2.828l-6 6A2 2 0 0 1 2 18z"
        )
    }

    val Clock: ImageVector by lazy {
        lucide(
            "Clock",
            "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z",
            "M12 6v6l4 2"
        )
    }

    val Circle: ImageVector by lazy {
        lucide(
            "Circle",
            "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z"
        )
    }

    val CheckCircle2: ImageVector by lazy {
        lucide(
            "CheckCircle2",
            "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z",
            "m16 9-5.5 5.5L8 12"
        )
    }

    val AlertCircle: ImageVector by lazy {
        lucide(
            "AlertCircle",
            "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z",
            "M12 8L12 12",
            "M12 16L12.01 16"
        )
    }

    val Ban: ImageVector by lazy {
        lucide(
            "Ban",
            "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z",
            "M4.929 4.929 19.07 19.071"
        )
    }

    // --- Brand Mark (light #182B23 / drawable-night #F7F9F7) ---
    @DrawableRes val headerMark: Int = R.drawable.ic_dua_header_mark

    // --- Topic & Channel Icons (16) ---
    @DrawableRes val topicAllChannels: Int = R.drawable.ic_dua_topic_all_channels
    @DrawableRes val topicBolt: Int = R.drawable.ic_dua_topic_bolt
    @DrawableRes val topicBook: Int = R.drawable.ic_dua_topic_book
    @DrawableRes val topicBriefcase: Int = R.drawable.ic_dua_topic_briefcase
    @DrawableRes val topicCalendar: Int = R.drawable.ic_dua_topic_calendar
    @DrawableRes val topicChecklist: Int = R.drawable.ic_dua_topic_checklist
    @DrawableRes val topicCodeWindow: Int = R.drawable.ic_dua_topic_code_window
    @DrawableRes val topicDollarSign: Int = R.drawable.ic_dua_topic_dollar_sign
    @DrawableRes val topicEmail: Int = R.drawable.ic_dua_topic_email
    @DrawableRes val topicFolder: Int = R.drawable.ic_dua_topic_folder
    @DrawableRes val topicHeart: Int = R.drawable.ic_dua_topic_heart
    @DrawableRes val topicHome: Int = R.drawable.ic_dua_topic_home
    @DrawableRes val topicMascot: Int = R.drawable.ic_dua_topic_mascot
    @DrawableRes val topicMusic: Int = R.drawable.ic_dua_topic_music
    @DrawableRes val topicPalette: Int = R.drawable.ic_dua_topic_palette
    @DrawableRes val topicPlane: Int = R.drawable.ic_dua_topic_plane
}

/** One Lucide icon from its SVG path data. `Icon` tints it, so the stroke colour here is only a mask. */
private fun lucide(name: String, vararg paths: String, autoMirror: Boolean = false): ImageVector {
    val builder = ImageVector.Builder(
        name = "Lucide.$name",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
        autoMirror = autoMirror
    )
    paths.forEach { path ->
        builder.addPath(
            pathData = addPathNodes(path),
            stroke = SolidColor(TeamilyMarks.ink),
            strokeLineWidth = 1.75f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        )
    }
    return builder.build()
}
