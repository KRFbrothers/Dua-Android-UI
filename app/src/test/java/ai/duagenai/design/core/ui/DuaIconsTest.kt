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
        val icons =
            listOf(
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
                DuaIcons.Ban,
                DuaIcons.Users,
                DuaIcons.Download,
                DuaIcons.Eye,
                DuaIcons.EyeOff,
                DuaIcons.Lock,
                DuaIcons.CheckCheck,
                DuaIcons.ChevronsDown,
                DuaIcons.List,
                DuaIcons.LayoutGrid,
                DuaIcons.Network,
                DuaIcons.WifiOff,
                DuaIcons.Phone,
                DuaIcons.AtSign,
                DuaIcons.MapPin,
                DuaIcons.Tag,
                DuaIcons.Globe,
                DuaIcons.Calendar,
                DuaIcons.Zap,
                DuaIcons.Pencil,
                DuaIcons.Bookmark,
                DuaIcons.BookmarkFilled,
                DuaIcons.ThumbsUp,
                DuaIcons.ThumbsUpFilled,
                DuaIcons.ThumbsDown,
                DuaIcons.ThumbsDownFilled,
                DuaIcons.ClipboardPaste,
                DuaIcons.CloudUpload,
                DuaIcons.Images,
                DuaIcons.Camera,
                DuaIcons.Film,
                DuaIcons.Presentation,
                DuaIcons.Package,
                DuaIcons.BookOpen,
                DuaIcons.Newspaper,
                DuaIcons.ReceiptText,
                DuaIcons.Microscope,
                DuaIcons.FlaskConical,
                DuaIcons.Target,
                DuaIcons.Dumbbell,
                DuaIcons.ListPlus,
                DuaIcons.Pause,
                DuaIcons.MicOff,
                DuaIcons.Volume2,
                DuaIcons.VolumeX,
                DuaIcons.Captions,
                DuaIcons.CaptionsOff,
                DuaIcons.Video,
                DuaIcons.VideoOff,
                DuaIcons.SwitchCamera,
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

    @Test
    fun onlyFilledIcons_haveAFill() {
        val pairs =
            listOf(
                DuaIcons.Bookmark to DuaIcons.BookmarkFilled,
                DuaIcons.ThumbsUp to DuaIcons.ThumbsUpFilled,
                DuaIcons.ThumbsDown to DuaIcons.ThumbsDownFilled,
            )
        pairs.forEach { (outline, filled) ->
            assertTrue(outline.name, outline.root.all { (it as VectorPath).fill == null })
            assertTrue(filled.name, filled.root.all { (it as VectorPath).fill != null })
        }
    }
}
