package ai.duagenai.design.core.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.TeamilyMarks
import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * Single source of truth for shared UI icons in Dua.
 *
 * Every [ImageVector] here is a Lucide 1.96.0 icon (ISC, text in `assets/licenses/lucide-ISC.txt`):
 * the official 24x24 paths, drawn with a 1.75 round stroke. The app has no other icon library.
 * Lucide has no filled icons, so the `Filled` ones are the same paths with a fill, for a switched-on state.
 *
 * The lowercase [DrawableRes] values are the Dua Warm vector drawables: render them with
 * `Icon(painterResource(DuaIcons.<name>), ...)` and a theme-role tint.
 */
object DuaIcons {
    // --- Lucide: Navigation and top bar ---
    val ArrowLeft: ImageVector by lazy {
        lucide(
            "ArrowLeft",
            "m12 19-7-7 7-7",
            "M19 12H5",
            autoMirror = true,
        )
    }

    val Search: ImageVector by lazy {
        lucide(
            "Search",
            "m21 21-4.34-4.34",
            "M3 11a8 8 0 1 0 16 0a8 8 0 1 0 -16 0z",
        )
    }

    val Bell: ImageVector by lazy {
        lucide(
            "Bell",
            "M10.268 21a2 2 0 0 0 3.464 0",
            "M3.262 15.326A1 1 0 0 0 4 17h16a1 1 0 0 0 .74-1.673C19.41 13.956 18 12.499 18 8A6 6 0 0 0 6 8" +
                "c0 4.499-1.411 5.956-2.738 7.326",
        )
    }

    val Plus: ImageVector by lazy {
        lucide(
            "Plus",
            "M5 12h14",
            "M12 5v14",
        )
    }

    val Minus: ImageVector by lazy {
        lucide(
            "Minus",
            "M5 12h14",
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
            "M8 12H3",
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
            "M9 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z",
        )
    }

    val X: ImageVector by lazy {
        lucide(
            "X",
            "M18 6 6 18",
            "m6 6 12 12",
        )
    }

    val ChevronRight: ImageVector by lazy {
        lucide(
            "ChevronRight",
            "m9 18 6-6-6-6",
            autoMirror = true,
        )
    }

    val ChevronDown: ImageVector by lazy {
        lucide(
            "ChevronDown",
            "m6 9 6 6 6-6",
        )
    }

    val MoreHorizontal: ImageVector by lazy {
        lucide(
            "MoreHorizontal",
            "M11 12a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z",
            "M18 12a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z",
            "M4 12a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z",
        )
    }

    val ChevronUp: ImageVector by lazy {
        lucide(
            "ChevronUp",
            "m18 15-6-6-6 6",
        )
    }

    val MoreVertical: ImageVector by lazy {
        lucide(
            "MoreVertical",
            "M11 12a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z",
            "M11 5a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z",
            "M11 19a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z",
        )
    }

    val ExternalLink: ImageVector by lazy {
        lucide(
            "ExternalLink",
            "M15 3h6v6",
            "M10 14 21 3",
            "M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6",
            autoMirror = true,
        )
    }

    val LogIn: ImageVector by lazy {
        lucide(
            "LogIn",
            "m10 17 5-5-5-5",
            "M15 12H3",
            "M15 3h4a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2h-4",
            autoMirror = true,
        )
    }

    val LogOut: ImageVector by lazy {
        lucide(
            "LogOut",
            "m16 17 5-5-5-5",
            "M21 12H9",
            "M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4",
            autoMirror = true,
        )
    }

    val SearchX: ImageVector by lazy {
        lucide(
            "SearchX",
            "m13.5 8.5-5 5",
            "m8.5 8.5 5 5",
            "M3 11a8 8 0 1 0 16 0a8 8 0 1 0 -16 0z",
            "m21 21-4.3-4.3",
        )
    }

    val Users: ImageVector by lazy {
        lucide(
            "Users",
            "M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2",
            "M16 3.128a4 4 0 0 1 0 7.744",
            "M22 21v-2a4 4 0 0 0-3-3.87",
            "M5 7a4 4 0 1 0 8 0a4 4 0 1 0 -8 0z",
        )
    }

    val Download: ImageVector by lazy {
        lucide(
            "Download",
            "M12 15V3",
            "M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4",
            "m7 10 5 5 5-5",
        )
    }

    val Eye: ImageVector by lazy {
        lucide(
            "Eye",
            "M2.062 12.348a1 1 0 0 1 0-.696 10.75 10.75 0 0 1 19.876 0 1 1 0 0 1 0 .696 10.75 10.75 0 0 1-19.876 0",
            "M9 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z",
        )
    }

    val EyeOff: ImageVector by lazy {
        lucide(
            "EyeOff",
            "M10.733 5.076a10.744 10.744 0 0 1 11.205 6.575 1 1 0 0 1 0 .696 10.8 10.8 0 0 1-1.444 2.49",
            "M14.084 14.158a3 3 0 0 1-4.242-4.242",
            "M17.479 17.499a10.75 10.75 0 0 1-15.417-5.151 1 1 0 0 1 0-.696 10.75 10.75 0 0 1 4.446-5.143",
            "m2 2 20 20",
        )
    }

    val Lock: ImageVector by lazy {
        lucide(
            "Lock",
            "M5 11h14a2 2 0 0 1 2 2v7a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-7a2 2 0 0 1 2 -2z",
            "M7 11V7a5 5 0 0 1 10 0v4",
        )
    }

    val CheckCheck: ImageVector by lazy {
        lucide(
            "CheckCheck",
            "M18 6 7 17l-5-5",
            "m22 10-7.5 7.5L13 16",
        )
    }

    val ChevronsDown: ImageVector by lazy {
        lucide(
            "ChevronsDown",
            "m7 6 5 5 5-5",
            "m7 13 5 5 5-5",
        )
    }

    val List: ImageVector by lazy {
        lucide(
            "List",
            "M3 5h.01",
            "M3 12h.01",
            "M3 19h.01",
            "M8 5h13",
            "M8 12h13",
            "M8 19h13",
            autoMirror = true,
        )
    }

    val LayoutGrid: ImageVector by lazy {
        lucide(
            "LayoutGrid",
            "M4 3h5a1 1 0 0 1 1 1v5a1 1 0 0 1 -1 1h-5a1 1 0 0 1 -1 -1v-5a1 1 0 0 1 1 -1z",
            "M15 3h5a1 1 0 0 1 1 1v5a1 1 0 0 1 -1 1h-5a1 1 0 0 1 -1 -1v-5a1 1 0 0 1 1 -1z",
            "M15 14h5a1 1 0 0 1 1 1v5a1 1 0 0 1 -1 1h-5a1 1 0 0 1 -1 -1v-5a1 1 0 0 1 1 -1z",
            "M4 14h5a1 1 0 0 1 1 1v5a1 1 0 0 1 -1 1h-5a1 1 0 0 1 -1 -1v-5a1 1 0 0 1 1 -1z",
        )
    }

    val Network: ImageVector by lazy {
        lucide(
            "Network",
            "M17 16h4a1 1 0 0 1 1 1v4a1 1 0 0 1 -1 1h-4a1 1 0 0 1 -1 -1v-4a1 1 0 0 1 1 -1z",
            "M3 16h4a1 1 0 0 1 1 1v4a1 1 0 0 1 -1 1h-4a1 1 0 0 1 -1 -1v-4a1 1 0 0 1 1 -1z",
            "M10 2h4a1 1 0 0 1 1 1v4a1 1 0 0 1 -1 1h-4a1 1 0 0 1 -1 -1v-4a1 1 0 0 1 1 -1z",
            "M5 16v-3a1 1 0 0 1 1-1h12a1 1 0 0 1 1 1v3",
            "M12 12V8",
        )
    }

    val WifiOff: ImageVector by lazy {
        lucide(
            "WifiOff",
            "M12 20h.01",
            "M8.5 16.429a5 5 0 0 1 7 0",
            "M5 12.859a10 10 0 0 1 5.17-2.69",
            "M19 12.859a10 10 0 0 0-2.007-1.523",
            "M2 8.82a15 15 0 0 1 4.177-2.643",
            "M22 8.82a15 15 0 0 0-11.288-3.764",
            "m2 2 20 20",
        )
    }

    // --- Lucide: Tabs and drawer ---
    val MessageSquare: ImageVector by lazy {
        lucide(
            "MessageSquare",
            "M22 17a2 2 0 0 1-2 2H6.828a2 2 0 0 0-1.414.586l-2.202 2.202A.71.71 0 0 1 2 21.286V5" +
                "a2 2 0 0 1 2-2h16a2 2 0 0 1 2 2z",
        )
    }

    val CheckSquare: ImageVector by lazy {
        lucide(
            "CheckSquare",
            "M21 10.656V19a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h12.344",
            "m9 11 3 3L22 4",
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
            "M2 20a2 2 0 1 0 4 0a2 2 0 1 0 -4 0z",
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
            "M9 13v2",
        )
    }

    val Layers: ImageVector by lazy {
        lucide(
            "Layers",
            "M12.83 2.18a2 2 0 0 0-1.66 0L2.6 6.08a1 1 0 0 0 0 1.83l8.58 3.91a2 2 0 0 0 1.66 0l8.58-3.9" +
                "a1 1 0 0 0 0-1.83z",
            "M2 12a1 1 0 0 0 .58.91l8.6 3.91a2 2 0 0 0 1.65 0l8.58-3.9A1 1 0 0 0 22 12",
            "M2 17a1 1 0 0 0 .58.91l8.6 3.91a2 2 0 0 0 1.65 0l8.58-3.9A1 1 0 0 0 22 17",
        )
    }

    val Monitor: ImageVector by lazy {
        lucide(
            "Monitor",
            "M4 3h16a2 2 0 0 1 2 2v10a2 2 0 0 1 -2 2h-16a2 2 0 0 1 -2 -2v-10a2 2 0 0 1 2 -2z",
            "M8 21L16 21",
            "M12 17L12 21",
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
                "a2.414 2.414 0 0 1 3.414 0z",
        )
    }

    val SquarePen: ImageVector by lazy {
        lucide(
            "SquarePen",
            "M12 3H5a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7",
            "M18.375 2.625a1 1 0 0 1 3 3l-9.013 9.014a2 2 0 0 1-.853.505l-2.873.84a.5.5 0 0 1-.62-.62" +
                "l.84-2.873a2 2 0 0 1 .506-.852z",
        )
    }

    val User: ImageVector by lazy {
        lucide(
            "User",
            "M19 21v-2a4 4 0 0 0-4-4H9a4 4 0 0 0-4 4v2",
            "M8 7a4 4 0 1 0 8 0a4 4 0 1 0 -8 0z",
        )
    }

    val UserPlus: ImageVector by lazy {
        lucide(
            "UserPlus",
            "M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2",
            "M5 7a4 4 0 1 0 8 0a4 4 0 1 0 -8 0z",
            "M19 8L19 14",
            "M22 11L16 11",
        )
    }

    val KeyRound: ImageVector by lazy {
        lucide(
            "KeyRound",
            "M2.586 17.414A2 2 0 0 0 2 18.828V21a1 1 0 0 0 1 1h3a1 1 0 0 0 1-1v-1a1 1 0 0 1 1-1h1" +
                "a1 1 0 0 0 1-1v-1a1 1 0 0 1 1-1h.172a2 2 0 0 0 1.414-.586l.814-.814a6.5 6.5 0 1 0-4-4z",
            "M16 7.5a0.5 0.5 0 1 0 1 0a0.5 0.5 0 1 0 -1 0z",
        )
    }

    val Wrench: ImageVector by lazy {
        lucide(
            "Wrench",
            "M14.7 6.3a1 1 0 0 0 0 1.4l1.6 1.6a1 1 0 0 0 1.4 0l3.106-3.105c.32-.322.863-.22.983.218" +
                "a6 6 0 0 1-8.259 7.057l-7.91 7.91a1 1 0 0 1-2.999-3l7.91-7.91a6 6 0 0 1 7.057-8.259" +
                "c.438.12.54.662.219.984z",
        )
    }

    val Moon: ImageVector by lazy {
        lucide(
            "Moon",
            "M20.985 12.486a9 9 0 1 1-9.473-9.472c.405-.022.617.46.402.803a6 6 0 0 0 8.268 8.268" +
                "c.344-.215.825-.004.803.401",
        )
    }

    val Info: ImageVector by lazy {
        lucide(
            "Info",
            "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z",
            "M12 16v-4",
            "M12 8h.01",
        )
    }

    val Code2: ImageVector by lazy {
        lucide(
            "Code2",
            "m18 16 4-4-4-4",
            "m6 8-4 4 4 4",
            "m14.5 4-5 16",
        )
    }

    val Phone: ImageVector by lazy {
        lucide(
            "Phone",
            "M13.832 16.568a1 1 0 0 0 1.213-.303l.355-.465A2 2 0 0 1 17 15h3a2 2 0 0 1 2 2v3a2 2 0 0 1-2 2" +
                "A18 18 0 0 1 2 4a2 2 0 0 1 2-2h3a2 2 0 0 1 2 2v3a2 2 0 0 1-.8 1.6l-.468.351" +
                "a1 1 0 0 0-.292 1.233 14 14 0 0 0 6.392 6.384",
        )
    }

    val AtSign: ImageVector by lazy {
        lucide(
            "AtSign",
            "M8 12a4 4 0 1 0 8 0a4 4 0 1 0 -8 0z",
            "M16 8v5a3 3 0 0 0 6 0v-1a10 10 0 1 0-4 8",
        )
    }

    val MapPin: ImageVector by lazy {
        lucide(
            "MapPin",
            "M20 10c0 4.993-5.539 10.193-7.399 11.799a1 1 0 0 1-1.202 0C9.539 20.193 4 14.993 4 10a8 8 0 0 1 16 0",
            "M9 10a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z",
        )
    }

    val Tag: ImageVector by lazy {
        lucide(
            "Tag",
            "M12.586 2.586A2 2 0 0 0 11.172 2H4a2 2 0 0 0-2 2v7.172a2 2 0 0 0 .586 1.414l8.704 8.704" +
                "a2.426 2.426 0 0 0 3.42 0l6.58-6.58a2.426 2.426 0 0 0 0-3.42z",
            "M7 7.5a0.5 0.5 0 1 0 1 0a0.5 0.5 0 1 0 -1 0z",
            autoMirror = true,
        )
    }

    val Globe: ImageVector by lazy {
        lucide(
            "Globe",
            "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z",
            "M12 2a14.5 14.5 0 0 0 0 20 14.5 14.5 0 0 0 0-20",
            "M2 12h20",
        )
    }

    val Calendar: ImageVector by lazy {
        lucide(
            "Calendar",
            "M8 2v3",
            "M16 2v3",
            "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-14a2 2 0 0 1 2 -2z",
            "M3 9h18",
        )
    }

    // --- Lucide: Chat composer and actions ---
    val ArrowUp: ImageVector by lazy {
        lucide(
            "ArrowUp",
            "m5 12 7-7 7 7",
            "M12 19V5",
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
            "M22 10v3",
        )
    }

    val Mic: ImageVector by lazy {
        lucide(
            "Mic",
            "M12 19v3",
            "M19 10v2a7 7 0 0 1-14 0v-2",
            "M12 2h0a3 3 0 0 1 3 3v7a3 3 0 0 1 -3 3h-0a3 3 0 0 1 -3 -3v-7a3 3 0 0 1 3 -3z",
        )
    }

    val Paperclip: ImageVector by lazy {
        lucide(
            "Paperclip",
            "m16 6-8.414 8.586a2 2 0 0 0 2.829 2.829l8.414-8.586a4 4 0 1 0-5.657-5.657l-8.379 8.551" +
                "a6 6 0 1 0 8.485 8.485l8.379-8.551",
        )
    }

    val Square: ImageVector by lazy {
        lucide(
            "Square",
            "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-14a2 2 0 0 1 2 -2z",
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
            "M11 3H9",
        )
    }

    val Image: ImageVector by lazy {
        lucide(
            "Image",
            "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-14a2 2 0 0 1 2 -2z",
            "M7 9a2 2 0 1 0 4 0a2 2 0 1 0 -4 0z",
            "m21 15-3.086-3.086a2 2 0 0 0-2.828 0L6 21",
        )
    }

    val Copy: ImageVector by lazy {
        lucide(
            "Copy",
            "M10 8h10a2 2 0 0 1 2 2v10a2 2 0 0 1 -2 2h-10a2 2 0 0 1 -2 -2v-10a2 2 0 0 1 2 -2z",
            "M4 16c-1.1 0-2-.9-2-2V4c0-1.1.9-2 2-2h10c1.1 0 2 .9 2 2",
        )
    }

    val Maximize2: ImageVector by lazy {
        lucide(
            "Maximize2",
            "M15 3h6v6",
            "m21 3-7 7",
            "m3 21 7-7",
            "M9 21H3v-6",
        )
    }

    val WrapText: ImageVector by lazy {
        lucide(
            "WrapText",
            "m16 16-3 3 3 3",
            "M3 12h14.5a1 1 0 0 1 0 7H13",
            "M3 19h6",
            "M3 5h18",
        )
    }

    val Check: ImageVector by lazy {
        lucide(
            "Check",
            "M20 6 9 17l-5-5",
        )
    }

    val RefreshCw: ImageVector by lazy {
        lucide(
            "RefreshCw",
            "M3 12a9 9 0 0 1 9-9 9.75 9.75 0 0 1 6.74 2.74L21 8",
            "M21 3v5h-5",
            "M21 12a9 9 0 0 1-9 9 9.75 9.75 0 0 1-6.74-2.74L3 16",
            "M8 16H3v5",
        )
    }

    val Share2: ImageVector by lazy {
        lucide(
            "Share2",
            "M15 5a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z",
            "M3 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z",
            "M15 19a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z",
            "M8.59 13.51L15.42 17.49",
            "M15.41 6.51L8.59 10.49",
        )
    }

    val Trash2: ImageVector by lazy {
        lucide(
            "Trash2",
            "M10 11v6",
            "M14 11v6",
            "M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6",
            "M3 6h18",
            "M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2",
        )
    }

    val History: ImageVector by lazy {
        lucide(
            "History",
            "M3 12a9 9 0 1 0 9-9 9.75 9.75 0 0 0-6.74 2.74L3 8",
            "M3 3v5h5",
            "M12 7v5l4 2",
        )
    }

    val Funnel: ImageVector by lazy {
        lucide(
            "Funnel",
            "M10 20a1 1 0 0 0 .553.895l2 1A1 1 0 0 0 14 21v-7a2 2 0 0 1 .517-1.341L21.74 4.67" +
                "A1 1 0 0 0 21 3H3a1 1 0 0 0-.742 1.67l7.225 7.989A2 2 0 0 1 10 14z",
        )
    }

    private val pinPaths =
        arrayOf(
            "M12 17v5",
            "M9 10.76a2 2 0 0 1-1.11 1.79l-1.78.9A2 2 0 0 0 5 15.24V16a1 1 0 0 0 1 1h12a1 1 0 0 0 1-1v-.76" +
                "a2 2 0 0 0-1.11-1.79l-1.78-.9A2 2 0 0 1 15 10.76V7a1 1 0 0 1 1-1 2 2 0 0 0 0-4H8" +
                "a2 2 0 0 0 0 4 1 1 0 0 1 1 1z",
        )

    val Pin: ImageVector by lazy { lucide("Pin", *pinPaths) }

    /** [Pin] when it is switched on. */
    val PinFilled: ImageVector by lazy { lucide("PinFilled", *pinPaths, filled = true) }

    val Calculator: ImageVector by lazy {
        lucide(
            "Calculator",
            "M6 2h12a2 2 0 0 1 2 2v16a2 2 0 0 1 -2 2h-12a2 2 0 0 1 -2 -2v-16a2 2 0 0 1 2 -2z",
            "M8 6h8",
            "M16 14v4",
            "M16 10h.01",
            "M12 10h.01",
            "M8 10h.01",
            "M12 14h.01",
            "M8 14h.01",
            "M12 18h.01",
            "M8 18h.01",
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
            "M6.004 5.125a4 4 0 0 0-2.526 5.77",
        )
    }

    val Cpu: ImageVector by lazy {
        lucide(
            "Cpu",
            "M12 20v2",
            "M12 2v2",
            "M17 20v2",
            "M17 2v2",
            "M2 12h2",
            "M2 17h2",
            "M2 7h2",
            "M20 12h2",
            "M20 17h2",
            "M20 7h2",
            "M7 20v2",
            "M7 2v2",
            "M6 4h12a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2z",
            "M9 8h6a1 1 0 0 1 1 1v6a1 1 0 0 1-1 1H9a1 1 0 0 1-1-1V9a1 1 0 0 1 1-1z",
        )
    }

    val Lightbulb: ImageVector by lazy {
        lucide(
            "Lightbulb",
            "M15 14c.2-1 .7-1.7 1.5-2.5 1-.9 1.5-2.2 1.5-3.5A6 6 0 0 0 6 8c0 1 .2 2.2 1.5 3.5.7.7 1.3 1.5 1.5 2.5",
            "M9 18h6",
            "M10 22h4",
        )
    }

    val File: ImageVector by lazy {
        lucide(
            "File",
            "M6 22a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h8a2.4 2.4 0 0 1 1.704.706l3.588 3.588A2.4 2.4 0 0 1 20 8v12" +
                "a2 2 0 0 1-2 2z",
            "M14 2v5a1 1 0 0 0 1 1h5",
            autoMirror = true,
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
            "M16 17H8",
        )
    }

    val Link: ImageVector by lazy {
        lucide(
            "Link",
            "m11 6 1.5-1.5a5 5 0 0 1 8.415 3.51A5 5 0 0 1 19.5 11.5L18 13",
            "m13 18-1.5 1.5a5 5 0 0 1-8.415-3.51A5 5 0 0 1 4.5 12.5L6 11",
            "m9 15 6-6",
        )
    }

    val Zap: ImageVector by lazy {
        lucide(
            "Zap",
            "M15.914 4a1.5 1.5 0 0 0-2.474-1.561l-9 9A1.5 1.5 0 0 0 5.5 14h4.002a.5.5 0 0 1 .471.666" +
                "L8.086 20a1.5 1.5 0 0 0 2.475 1.56l9-9A1.5 1.5 0 0 0 18.5 10h-3.997a.5.5 0 0 1-.472-.667z",
        )
    }

    val Pencil: ImageVector by lazy {
        lucide(
            "Pencil",
            "M21.174 6.812a1 1 0 0 0-3.986-3.987L3.842 16.174a2 2 0 0 0-.5.83l-1.321 4.352" +
                "a.5.5 0 0 0 .623.622l4.353-1.32a2 2 0 0 0 .83-.497z",
            "m15 5 4 4",
        )
    }

    private val bookmarkPaths =
        arrayOf(
            "M17 3a2 2 0 0 1 2 2v15a1 1 0 0 1-1.496.868l-4.512-2.578a2 2 0 0 0-1.984 0l-4.512 2.578" +
                "A1 1 0 0 1 5 20V5a2 2 0 0 1 2-2z",
        )

    val Bookmark: ImageVector by lazy { lucide("Bookmark", *bookmarkPaths) }

    /** [Bookmark] when it is switched on. */
    val BookmarkFilled: ImageVector by lazy { lucide("BookmarkFilled", *bookmarkPaths, filled = true) }

    private val thumbsUpPaths =
        arrayOf(
            "M15 5.88 14 10h5.83a2 2 0 0 1 1.92 2.56l-2.33 8A2 2 0 0 1 17.5 22H4a2 2 0 0 1-2-2v-8" +
                "a2 2 0 0 1 2-2h2.76a2 2 0 0 0 1.79-1.11L12 2a3.13 3.13 0 0 1 3 3.88",
            "M7 10v12",
        )

    val ThumbsUp: ImageVector by lazy { lucide("ThumbsUp", *thumbsUpPaths) }

    /** [ThumbsUp] when it is switched on. */
    val ThumbsUpFilled: ImageVector by lazy { lucide("ThumbsUpFilled", *thumbsUpPaths, filled = true) }

    private val thumbsDownPaths =
        arrayOf(
            "M9 18.12 10 14H4.17a2 2 0 0 1-1.92-2.56l2.33-8A2 2 0 0 1 6.5 2H20a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2" +
                "h-2.76a2 2 0 0 0-1.79 1.11L12 22a3.13 3.13 0 0 1-3-3.88",
            "M17 14V2",
        )

    val ThumbsDown: ImageVector by lazy { lucide("ThumbsDown", *thumbsDownPaths) }

    /** [ThumbsDown] when it is switched on. */
    val ThumbsDownFilled: ImageVector by lazy { lucide("ThumbsDownFilled", *thumbsDownPaths, filled = true) }

    val ClipboardPaste: ImageVector by lazy {
        lucide(
            "ClipboardPaste",
            "M12 14h8",
            "M16 4h2a2 2 0 0 1 2 2v2.37",
            "m17 17 3-3-3-3",
            "M8 4H6a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-.37",
            "M9 2h6a1 1 0 0 1 1 1v2a1 1 0 0 1 -1 1h-6a1 1 0 0 1 -1 -1v-2a1 1 0 0 1 1 -1z",
        )
    }

    val CloudUpload: ImageVector by lazy {
        lucide(
            "CloudUpload",
            "M12 13v8",
            "M5 16.75A7 7 0 1 1 15.71 9h1.79a4.5 4.5 0 0 1 1.5 8.742",
            "m9 16 3-3 3 3",
        )
    }

    val Images: ImageVector by lazy {
        lucide(
            "Images",
            "m22 11-1.296-1.296a2.4 2.4 0 0 0-3.408 0L11 16",
            "M4 8a2 2 0 0 0-2 2v10a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2",
            "M12 7a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z",
            "M10 2h10a2 2 0 0 1 2 2v10a2 2 0 0 1 -2 2h-10a2 2 0 0 1 -2 -2v-10a2 2 0 0 1 2 -2z",
        )
    }

    val Camera: ImageVector by lazy {
        lucide(
            "Camera",
            "M13.997 4a2 2 0 0 1 1.76 1.05l.486.9A2 2 0 0 0 18.003 7H20a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H4" +
                "a2 2 0 0 1-2-2V9a2 2 0 0 1 2-2h1.997a2 2 0 0 0 1.759-1.048l.489-.904A2 2 0 0 1 10.004 4z",
            "M9 13a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z",
        )
    }

    val Film: ImageVector by lazy {
        lucide(
            "Film",
            "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-14a2 2 0 0 1 2 -2z",
            "M7 3v18",
            "M3 7.5h4",
            "M3 12h18",
            "M3 16.5h4",
            "M17 3v18",
            "M17 7.5h4",
            "M17 16.5h4",
        )
    }

    val Presentation: ImageVector by lazy {
        lucide(
            "Presentation",
            "M2 3h20",
            "M21 3v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V3",
            "m7 21 5-5 5 5",
        )
    }

    val Package: ImageVector by lazy {
        lucide(
            "Package",
            "M11 21.73a2 2 0 0 0 2 0l7-4A2 2 0 0 0 21 16V8a2 2 0 0 0-1-1.73l-7-4a2 2 0 0 0-2 0l-7 4" +
                "A2 2 0 0 0 3 8v8a2 2 0 0 0 1 1.73z",
            "M12 22V12",
            "M3.29 7L12 12L20.71 7",
            "m7.5 4.27 9 5.15",
        )
    }

    val BookOpen: ImageVector by lazy {
        lucide(
            "BookOpen",
            "M12 5v16",
            "M20.001 19A2 2 0 0 0 22 17V5a2 2 0 0 0-1.999-2L16 3.002A5 5 0 0 0 12 5a5 5 0 0 0-4-2H4" +
                "a2 2 0 0 0-2 2v12a2 2 0 0 0 1.999 2H8a5 5 0 0 1 4 2 5 5 0 0 1 4-2z",
            autoMirror = true,
        )
    }

    val Newspaper: ImageVector by lazy {
        lucide(
            "Newspaper",
            "M15 18h-5",
            "M18 14h-8",
            "M4 22h16a2 2 0 0 0 2-2V4a2 2 0 0 0-2-2H8a2 2 0 0 0-2 2v16a2 2 0 0 1-4 0v-9a2 2 0 0 1 2-2h2",
            "M11 6h6a1 1 0 0 1 1 1v2a1 1 0 0 1 -1 1h-6a1 1 0 0 1 -1 -1v-2a1 1 0 0 1 1 -1z",
        )
    }

    val ReceiptText: ImageVector by lazy {
        lucide(
            "ReceiptText",
            "M13 16H8",
            "M14 8H8",
            "M16 12H8",
            "M4 3a1 1 0 0 1 1-1 1.3 1.3 0 0 1 .7.2l.933.6a1.3 1.3 0 0 0 1.4 0l.934-.6a1.3 1.3 0 0 1 1.4 0" +
                "l.933.6a1.3 1.3 0 0 0 1.4 0l.933-.6a1.3 1.3 0 0 1 1.4 0l.934.6a1.3 1.3 0 0 0 1.4 0l.933-.6" +
                "A1.3 1.3 0 0 1 19 2a1 1 0 0 1 1 1v18a1 1 0 0 1-1 1 1.3 1.3 0 0 1-.7-.2l-.933-.6" +
                "a1.3 1.3 0 0 0-1.4 0l-.934.6a1.3 1.3 0 0 1-1.4 0l-.933-.6a1.3 1.3 0 0 0-1.4 0l-.933.6" +
                "a1.3 1.3 0 0 1-1.4 0l-.934-.6a1.3 1.3 0 0 0-1.4 0l-.933.6a1.3 1.3 0 0 1-.7.2 1 1 0 0 1-1-1z",
            autoMirror = true,
        )
    }

    val Microscope: ImageVector by lazy {
        lucide(
            "Microscope",
            "M6 18h8",
            "M3 22h18",
            "M14 22a7 7 0 1 0 0-14h-1",
            "M9 14h2",
            "M9 12a2 2 0 0 1-2-2V6h6v4a2 2 0 0 1-2 2Z",
            "M12 6V3a1 1 0 0 0-1-1H9a1 1 0 0 0-1 1v3",
        )
    }

    val FlaskConical: ImageVector by lazy {
        lucide(
            "FlaskConical",
            "M14 2v6a2 2 0 0 0 .245.96l5.51 10.08A2 2 0 0 1 18 22H6a2 2 0 0 1-1.755-2.96l5.51-10.08A2 2 0 0 0 10 8V2",
            "M6.453 15h11.094",
            "M8.5 2h7",
        )
    }

    val Target: ImageVector by lazy {
        lucide(
            "Target",
            "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z",
            "M6 12a6 6 0 1 0 12 0a6 6 0 1 0 -12 0z",
            "M10 12a2 2 0 1 0 4 0a2 2 0 1 0 -4 0z",
        )
    }

    val Dumbbell: ImageVector by lazy {
        lucide(
            "Dumbbell",
            "M17.596 12.768a2 2 0 1 0 2.829-2.829l-1.768-1.767a2 2 0 0 0 2.828-2.829l-2.828-2.828" +
                "a2 2 0 0 0-2.829 2.828l-1.767-1.768a2 2 0 1 0-2.829 2.829z",
            "m2.5 21.5 1.4-1.4",
            "m20.1 3.9 1.4-1.4",
            "M5.343 21.485a2 2 0 1 0 2.829-2.828l1.767 1.768a2 2 0 1 0 2.829-2.829l-6.364-6.364" +
                "a2 2 0 1 0-2.829 2.829l1.768 1.767a2 2 0 0 0-2.828 2.829z",
            "m9.6 14.4 4.8-4.8",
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
            "m3 7 2 2 4-4",
        )
    }

    val Play: ImageVector by lazy {
        lucide(
            "Play",
            "M5 5a2 2 0 0 1 3.008-1.728l11.997 6.998a2 2 0 0 1 .003 3.458l-12 7A2 2 0 0 1 5 19z",
        )
    }

    val RotateCcw: ImageVector by lazy {
        lucide(
            "RotateCcw",
            "M3 12a9 9 0 1 0 9-9 9.75 9.75 0 0 0-6.74 2.74L3 8",
            "M3 3v5h5",
        )
    }

    val Clock: ImageVector by lazy {
        lucide(
            "Clock",
            "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z",
            "M12 6v6l4 2",
        )
    }

    val Circle: ImageVector by lazy {
        lucide(
            "Circle",
            "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z",
        )
    }

    val CheckCircle2: ImageVector by lazy {
        lucide(
            "CheckCircle2",
            "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z",
            "m16 9-5.5 5.5L8 12",
        )
    }

    val AlertCircle: ImageVector by lazy {
        lucide(
            "AlertCircle",
            "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z",
            "M12 8L12 12",
            "M12 16L12.01 16",
        )
    }

    val Ban: ImageVector by lazy {
        lucide(
            "Ban",
            "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z",
            "M4.929 4.929 19.07 19.071",
        )
    }

    val ListPlus: ImageVector by lazy {
        lucide(
            "ListPlus",
            "M16 5H3",
            "M11 12H3",
            "M16 19H3",
            "M18 9v6",
            "M21 12h-6",
        )
    }

    // --- Lucide: Voice and media ---
    val Pause: ImageVector by lazy {
        lucide(
            "Pause",
            "M15 3h3a1 1 0 0 1 1 1v16a1 1 0 0 1 -1 1h-3a1 1 0 0 1 -1 -1v-16a1 1 0 0 1 1 -1z",
            "M6 3h3a1 1 0 0 1 1 1v16a1 1 0 0 1 -1 1h-3a1 1 0 0 1 -1 -1v-16a1 1 0 0 1 1 -1z",
        )
    }

    val MicOff: ImageVector by lazy {
        lucide(
            "MicOff",
            "M12 19v3",
            "M15 9.34V5a3 3 0 0 0-5.68-1.33",
            "M16.95 16.95A7 7 0 0 1 5 12v-2",
            "M18.89 13.23A7 7 0 0 0 19 12v-2",
            "m2 2 20 20",
            "M9 9v3a3 3 0 0 0 5.12 2.12",
        )
    }

    val Volume2: ImageVector by lazy {
        lucide(
            "Volume2",
            "M11 4.702a.705.705 0 0 0-1.203-.498L6.413 7.587A1.4 1.4 0 0 1 5.416 8H3a1 1 0 0 0-1 1v6" +
                "a1 1 0 0 0 1 1h2.416a1.4 1.4 0 0 1 .997.413l3.383 3.384A.705.705 0 0 0 11 19.298z",
            "M16 9a5 5 0 0 1 0 6",
            "M19.364 18.364a9 9 0 0 0 0-12.728",
            autoMirror = true,
        )
    }

    val VolumeX: ImageVector by lazy {
        lucide(
            "VolumeX",
            "M11 4.702a.7.7 0 0 0-1.203-.498L6.413 7.587A1.4 1.4 0 0 1 5.416 8H3a1 1 0 0 0-1 1v6" +
                "a1 1 0 0 0 1 1h2.416a1.4 1.4 0 0 1 .997.413l3.383 3.384A.7.7 0 0 0 11 19.298z",
            "m16.5 14.5 5-5",
            "m16.5 9.5 5 5",
            autoMirror = true,
        )
    }

    val Captions: ImageVector by lazy {
        lucide(
            "Captions",
            "M5 5h14a2 2 0 0 1 2 2v10a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-10a2 2 0 0 1 2 -2z",
            "M7 15h4m4 0h2M7 11h2m4 0h4",
        )
    }

    val CaptionsOff: ImageVector by lazy {
        lucide(
            "CaptionsOff",
            "M10.5 5H19a2 2 0 0 1 2 2v8.5",
            "M17 11h-.5",
            "M19 19H5a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2",
            "m2 2 20 20",
            "M7 11h4",
            "M7 15h2.5",
        )
    }

    val Video: ImageVector by lazy {
        lucide(
            "Video",
            "m16 13 5.223 3.482a.5.5 0 0 0 .777-.416V7.87a.5.5 0 0 0-.752-.432L16 10.5",
            "M4 6h10a2 2 0 0 1 2 2v8a2 2 0 0 1 -2 2h-10a2 2 0 0 1 -2 -2v-8a2 2 0 0 1 2 -2z",
        )
    }

    val VideoOff: ImageVector by lazy {
        lucide(
            "VideoOff",
            "M10.66 6H14a2 2 0 0 1 2 2v2.5l5.248-3.062A.5.5 0 0 1 22 7.87v8.196",
            "M16 16a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h2",
            "m2 2 20 20",
        )
    }

    val SwitchCamera: ImageVector by lazy {
        lucide(
            "SwitchCamera",
            "M11 19H4a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2h5",
            "M13 5h7a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2h-5",
            "M9 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z",
            "m18 22-3-3 3-3",
            "m6 2 3 3-3 3",
        )
    }

    val Shuffle: ImageVector by lazy {
        lucide(
            "Shuffle",
            "m18 14 4 4-4 4",
            "m18 2 4 4-4 4",
            "M2 18h1.973a4 4 0 0 0 3.3-1.7l5.454-8.6a4 4 0 0 1 3.3-1.7H22",
            "M2 6h1.972a4 4 0 0 1 3.6 2.2",
            "M22 18h-6.041a4 4 0 0 1-3.3-1.8l-.359-.45",
        )
    }

    val Plug: ImageVector by lazy {
        lucide(
            "Plug",
            "M12 22v-5",
            "M15 8V2",
            "M17 8a1 1 0 0 1 1 1v4a4 4 0 0 1-4 4h-4a4 4 0 0 1-4-4V9a1 1 0 0 1 1-1z",
            "M9 8V2",
        )
    }

    val Palette: ImageVector by lazy {
        lucide(
            "Palette",
            "M12 22a1 1 0 0 1 0-20 10 9 0 0 1 10 9 5 5 0 0 1-5 5h-2.25a1.75 1.75 0 0 0-1.4 2.8l.3.4" +
                "a1.75 1.75 0 0 1-1.4 2.8z",
            "M13 6.5a0.5 0.5 0 1 0 1 0a0.5 0.5 0 1 0 -1 0z",
            "M17 10.5a0.5 0.5 0 1 0 1 0a0.5 0.5 0 1 0 -1 0z",
            "M6 12.5a0.5 0.5 0 1 0 1 0a0.5 0.5 0 1 0 -1 0z",
            "M8 7.5a0.5 0.5 0 1 0 1 0a0.5 0.5 0 1 0 -1 0z",
        )
    }

    val Hammer: ImageVector by lazy {
        lucide(
            "Hammer",
            "m15 12-9.373 9.373a1 1 0 0 1-3.001-3L12 9",
            "m18 15 4-4",
            "m21.5 11.5-1.914-1.914A2 2 0 0 1 19 8.172v-.344a2 2 0 0 0-.586-1.414l-1.657-1.657" +
                "A6 6 0 0 0 12.516 3H9l1.243 1.243A6 6 0 0 1 12 8.485V10l2 2h1.172a2 2 0 0 1 1.414.586L18.5 14.5",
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
private fun lucide(
    name: String,
    vararg paths: String,
    autoMirror: Boolean = false,
    filled: Boolean = false,
): ImageVector {
    val ink = SolidColor(TeamilyMarks.ink)
    val builder =
        ImageVector.Builder(
            name = "Lucide.$name",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
            autoMirror = autoMirror,
        )
    paths.forEach { path ->
        builder.addPath(
            pathData = addPathNodes(path),
            fill = if (filled) ink else null,
            stroke = ink,
            strokeLineWidth = 1.75f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }
    return builder.build()
}
