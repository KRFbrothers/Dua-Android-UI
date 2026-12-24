package ai.duagenai.design.core.ui

import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.VectorPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Builds every Lucide icon once, so a path that cannot be parsed fails here and not on a screen. */
class DuaIconsTest {

    @Test
    fun everyLucideIcon_parsesWithOneStroke() {
        val icons = listOf(
            DuaIcons.Menu,
            DuaIcons.ArrowLeft,
            DuaIcons.Search,
            DuaIcons.Bell,
            DuaIcons.Plus,
            DuaIcons.SlidersHorizontal,
            DuaIcons.Settings,
            DuaIcons.X,
            DuaIcons.ChevronRight,
            DuaIcons.ChevronDown,
            DuaIcons.MoreHorizontal,
            DuaIcons.Home,
            DuaIcons.MessageSquare,
            DuaIcons.CheckSquare,
            DuaIcons.Sparkles,
            DuaIcons.Folder,
            DuaIcons.Bot,
            DuaIcons.Layers,
            DuaIcons.Monitor,
            DuaIcons.Puzzle,
            DuaIcons.SquarePen,
            DuaIcons.ArrowUp,
            DuaIcons.AudioLines,
            DuaIcons.Mic,
            DuaIcons.Paperclip,
            DuaIcons.Square,
            DuaIcons.WandSparkles,
            DuaIcons.Image,
            DuaIcons.Copy,
            DuaIcons.Check,
            DuaIcons.RefreshCw,
            DuaIcons.Share2,
            DuaIcons.Trash2,
            DuaIcons.Pin,
            DuaIcons.ChevronUp,
            DuaIcons.MoreVertical,
            DuaIcons.ExternalLink,
            DuaIcons.LogIn,
            DuaIcons.LogOut,
            DuaIcons.SearchX,
            DuaIcons.User,
            DuaIcons.UserPlus,
            DuaIcons.KeyRound,
            DuaIcons.Wrench,
            DuaIcons.Moon,
            DuaIcons.Info,
            DuaIcons.Code2,
            DuaIcons.Brain,
            DuaIcons.Lightbulb,
            DuaIcons.File,
            DuaIcons.FileText,
            DuaIcons.Link,
            DuaIcons.ListChecks,
            DuaIcons.Play,
            DuaIcons.RotateCcw,
            DuaIcons.FastForward,
            DuaIcons.Clock,
            DuaIcons.Circle,
            DuaIcons.CheckCircle2,
            DuaIcons.AlertCircle,
            DuaIcons.Ban
        )
        assertEquals(icons.size, icons.map { it.name }.toSet().size)
        icons.forEach { icon ->
            assertEquals(icon.name, 24f, icon.viewportWidth, 0f)
            assertEquals(icon.name, 24f, icon.viewportHeight, 0f)
            assertTrue(icon.name, icon.root.size > 0)
            icon.root.forEach { node ->
                val path = node as VectorPath
                assertTrue(icon.name, path.pathData.size > 1)
                assertEquals(icon.name, 1.75f, path.strokeLineWidth, 0f)
                assertEquals(icon.name, StrokeCap.Round, path.strokeLineCap)
                assertEquals(icon.name, StrokeJoin.Round, path.strokeLineJoin)
            }
        }
    }

    @Test
    fun onlyDirectionalIcons_mirrorInRightToLeft() {
        assertTrue(DuaIcons.ArrowLeft.autoMirror)
        assertTrue(DuaIcons.ChevronRight.autoMirror)
        assertFalse(DuaIcons.ArrowUp.autoMirror)
    }
}
