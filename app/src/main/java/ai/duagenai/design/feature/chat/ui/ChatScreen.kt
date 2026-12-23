package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.core.ui.DuaTextButton
import androidx.compose.material.icons.outlined.ErrorOutline
import ai.duagenai.design.core.ui.DuaChip
import ai.duagenai.design.core.ui.DuaDivider
import ai.duagenai.design.core.ui.DuaSegment
import ai.duagenai.design.core.ui.DuaSegmentedControl
import ai.duagenai.design.core.model.MemoryItem
import ai.duagenai.design.core.data.SpaceSavedEvent
import ai.duagenai.design.core.ui.DuaSearchField
import ai.duagenai.design.core.ui.DuaSheet
import ai.duagenai.design.core.ui.DuaTextField
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.gestures.scrollBy
import ai.duagenai.design.core.data.AgentSuggestion
import ai.duagenai.design.core.data.ChatDataSource
import ai.duagenai.design.core.data.ChatTranscriptStore
import ai.duagenai.design.core.data.ConversationsDataSource
import ai.duagenai.design.core.data.PendingAgentApproval
import ai.duagenai.design.core.model.SkillItem
import ai.duagenai.design.core.data.SkillsRepository

import ai.duagenai.design.core.ui.ListErrorState
import ai.duagenai.design.core.ui.ListLoadingState
import ai.duagenai.design.core.ui.LocalThreadAgent
import ai.duagenai.design.core.ui.ThreadMark
import ai.duagenai.design.core.designsystem.TeamilyMonoStyle
import ai.duagenai.design.core.designsystem.withTabularNumbers
import ai.duagenai.design.core.designsystem.DemoBadge
import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ContentResolver
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.util.Base64
import java.io.ByteArrayOutputStream
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardDoubleArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import ai.duagenai.design.feature.voice.ui.AudioNotePlayer
import ai.duagenai.design.feature.voice.ui.AudioNoteRecorder
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.material.icons.outlined.AddTask
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.draw.rotate
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.AutoAwesome
import ai.duagenai.design.core.ui.DuaTextShimmer
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.ExpandMore
import ai.duagenai.design.core.designsystem.TeamilyMotion
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.ui.res.stringResource
import ai.duagenai.design.R
import ai.duagenai.design.core.data.ChatFilePayload
import ai.duagenai.design.core.model.AgentItem
import androidx.compose.ui.text.TextRange
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.LocalGlassSource
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.rememberReduceMotion
import ai.duagenai.design.core.designsystem.DuagenAIShapeTokens
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.ui.AgentModeOption
import ai.duagenai.design.core.ui.ComposerSheet
import ai.duagenai.design.core.ui.UrlOpener
import ai.duagenai.design.core.ui.minTouchTarget
import ai.duagenai.design.core.ui.rememberUrlOpener
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.DuaIconButton
import androidx.compose.ui.draw.scale
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.model.DuaTaskState
import ai.duagenai.design.feature.search.ui.matches
import ai.duagenai.design.core.ui.ChatBar
import ai.duagenai.design.core.ui.rememberDictation
import ai.duagenai.design.core.ui.ComposerPlusSheet
import ai.duagenai.design.core.ui.ComposerSkillsSheet
import ai.duagenai.design.core.ui.ComposerMcpSheet
import ai.duagenai.design.core.ui.ComposerAgentModeSheet
import ai.duagenai.design.core.ui.QuickSkillsSheet
import ai.duagenai.design.core.ui.AgentChatHeaderPill
import ai.duagenai.design.feature.agentprofile.ui.matches
import ai.duagenai.design.core.common.DUA_AI_TITLE
import ai.duagenai.design.core.common.shownChatTitle
import ai.duagenai.design.core.common.AGENT_CHAT_ID
import ai.duagenai.design.core.common.DuaFeatures
import ai.duagenai.design.core.common.chatPreviewText
import ai.duagenai.design.core.common.formatChatMarkdown
import ai.duagenai.design.core.common.isOfficialAgentThread
import ai.duagenai.design.core.model.Message
import ai.duagenai.design.core.model.SavedMessage
import ai.duagenai.design.core.common.MARKDOWN_FENCE
import ai.duagenai.design.core.common.MARKDOWN_HEADING
import ai.duagenai.design.core.common.MARKDOWN_RULE
import ai.duagenai.design.core.common.MARKDOWN_TABLE_CELL
import ai.duagenai.design.core.ui.DuaIcons

/* ============================================================================
 *  Chat — M3 components used:
 *      Scaffold, TopAppBar (with navigationIcon), IconButton, Surface (bubbles),
 *      Icon
 *  Bubbles use the brand's 20dp / 6dp tail shape from DuaGenAIShapeTokens.
 *
 *  The cube in the header and beside every message is THIS CONVERSATION's own
 *  cube, derived from its stable `chatId` with the same `CubeCatalog.forEntity`
 *  mapping Home's chat rows use — so opening a row shows exactly the cube that
 *  row displayed, and picking a new avatar in Profile never touches a thread.
 *  The user's saved cube (CubeStore) appears on Home's top bar and Profile only.
 *
 *  `chatId` is a required parameter: the nav host passes the id of the row that
 *  was tapped, and `onBack` pops to Home.
 *
 *  COMPOSER — the adaptive floating ChatBar
 *  -----------------------------------------
 *  The thread's composer is [ChatBar] (ChatBar.kt):
 *  `+` opens ComposerPlusSheet (Quick Actions), which hands off to
 *  ComposerSkillsSheet / ComposerMcpSheet; Mic triggers speech dictation; the
 *  trailing action morphs between Voice Live, Send, and Stop while Agent's
 *  reply is pending (`agentTyping`).
 *
 *  HEADERS — the two pinned agents
 *  -------------------------------
 *  EVERY agent thread (built-in or made, see [isAgentChatId]) gets the agent
 *  header pill ([AgentChatHeaderPill]): back · avatar + badge · name · Invite.
 *  Avatar / name open that agent's profile, Invite its New Group; the
 *  workspace is one tap further, on the profile's robot action. Dua threads,
 *  people and groups keep the plain top bar with their own cube avatar.
 *
 *  The composer sits in `Scaffold`'s `bottomBar`, so the `inner` padding the
 *  LazyColumn consumes already includes its height — the last message can never
 *  hide underneath it, and the IME inset is handled by the Scaffold too.
 *  The top bar uses the canvas colour, not a transparent fill, so a long
 *  thread cannot scroll through the title.
 *
 *  PER-THREAD STATE
 *  ----------------
 *  `messages` and `draft` are `rememberSaveable` KEYED ON `chatId`. The key is
 *  what makes the state per-thread: a message sent in Agent's thread is stored
 *  under Agent's key, so it can never appear in another conversation, and a
 *  half-typed draft does not leak between threads. The key also means the state
 *  survives rotation and back-navigation.
 * ==========================================================================*/

/**
 * The conversation the @Preview frames render.
 *
 * It is one of Home's chat ids: both screens turn it into a cube
 * with `CubeCatalog.forEntity`, so the row's avatar and this thread's avatar are
 * the same value by construction rather than by agreement.
 *
 * It is used ONLY by the previews. [ChatScreen] has no default `chatId` on
 * purpose — a default would let a caller open "some chat" and silently show the
 * wrong conversation's cube, which is exactly the bug this wiring removes.
 */
const val SAMPLE_CHAT_ID = "chat_webpage_developer"

/** The title Agent's thread shows in its preview top bar. */
const val AGENT_CHAT_TITLE = DUA_AI_TITLE

/** The seed -> stored bridge. `Agent` becomes [SavedMessage.AGENT], else user. */
private fun Message.toSaved(): SavedMessage = SavedMessage(
    who = if (this is Message.Agent) SavedMessage.AGENT else SavedMessage.USER,
    text = text,
    time = time,
)

/**
 * The old canned offline reply. No longer written: a signed-out send now shows the
 * sign-in message instead. Kept only so threads saved by an older build that
 * contain it are still recognised (no feedback bar, shown with the demo badge).
 */
internal const val AGENT_REPLY =
    "Got it — I've picked that up and I'm on it. I'll report back here as soon as it's done."

/** Larger than any thread, so a scroll by it always lands on the end. */
private const val SCROLL_TO_END_PX = 1_000_000f

/** One block of an agent reply. [Text] keeps its raw lines for [formatChatMarkdown]. */
internal sealed interface ChatBlock {
    data class Text(val raw: String) : ChatBlock
    data class Heading(val level: Int, val raw: String) : ChatBlock
    data class Code(val text: String) : ChatBlock
    data class Table(val header: List<String>, val rows: List<List<String>>) : ChatBlock
    data object Rule : ChatBlock
}

private fun tableCells(line: String): List<String> {
    val cells = mutableListOf(StringBuilder())
    var body = line.trim().removePrefix("|")
    if (body.endsWith("|") && !body.endsWith("\\|")) body = body.dropLast(1)
    var index = 0
    while (index < body.length) {
        if (body.startsWith("\\|", index)) {
            cells.last().append('|')
            index += 2
            continue
        }
        if (body[index] == '|') cells.add(StringBuilder()) else cells.last().append(body[index])
        index++
    }
    return cells.map { it.toString().trim() }
}

/**
 * Splits a reply into blocks. Safe on half-streamed text: an unclosed fence
 * runs to the end, and a table stays text until its `|---|` line has arrived.
 */
internal fun parseChatBlocks(raw: String): List<ChatBlock> {
    val lines = raw.replace("\r\n", "\n").split("\n")
    val blocks = mutableListOf<ChatBlock>()
    val pending = mutableListOf<String>()
    fun flush() {
        val text = pending.dropWhile { it.isBlank() }.dropLastWhile { it.isBlank() }.joinToString("\n")
        if (text.isNotEmpty()) blocks += ChatBlock.Text(text)
        pending.clear()
    }
    var i = 0
    while (i < lines.size) {
        val line = lines[i]
        val fence = MARKDOWN_FENCE.matchEntire(line)
        val heading = MARKDOWN_HEADING.matchEntire(line)
        val header = if ('|' in line) tableCells(line) else emptyList()
        val divider = lines.getOrNull(i + 1)?.takeIf { '|' in it }?.let(::tableCells).orEmpty()
        when {
            fence != null -> {
                flush()
                val marker = fence.groupValues[1]
                val body = mutableListOf<String>()
                i++
                while (i < lines.size) {
                    val close = lines[i].trim()
                    if (close.length >= marker.length && close.all { it == marker[0] }) break
                    body += lines[i++]
                }
                i++
                blocks += ChatBlock.Code(body.joinToString("\n"))
            }
            heading != null -> {
                flush()
                blocks += ChatBlock.Heading(heading.groupValues[1].length, heading.groupValues[2])
                i++
            }
            header.isNotEmpty() && header.size == divider.size && divider.all(MARKDOWN_TABLE_CELL::matches) -> {
                flush()
                i += 2
                val rows = mutableListOf<List<String>>()
                while (i < lines.size && lines[i].isNotBlank() && '|' in lines[i]) {
                    val cells = tableCells(lines[i++])
                    rows += List(header.size) { cells.getOrElse(it) { "" } }
                }
                blocks += ChatBlock.Table(header, rows)
            }
            MARKDOWN_RULE.matches(line) -> {
                flush()
                blocks += ChatBlock.Rule
                i++
            }
            else -> {
                pending += line
                i++
            }
        }
    }
    // Nothing but text: show it exactly as it came.
    if (blocks.isEmpty()) return listOf(ChatBlock.Text(raw))
    flush()
    return blocks
}

/** A paragraph ([level] 0, no [marker]) or one list item of a [ChatBlock.Text]; [level] 1 is the outer list. */
internal data class ChatTextPart(val level: Int, val marker: String?, val text: String)

private val LIST_ITEM = Regex("""^([ \t]*)([*\-•]|\d{1,3}[.)])[ \t]+(.*)$""")

/**
 * Splits a text block into paragraphs and list items, so each item is drawn at its own depth. An item is nested
 * when it is at least two spaces deeper than the one above. Text without a list stays one untouched part.
 */
internal fun chatTextParts(raw: String): List<ChatTextPart> {
    val parts = mutableListOf<ChatTextPart>()
    val paragraph = mutableListOf<String>()
    val indents = mutableListOf<Int>()
    var afterItem = false
    fun flush() {
        val text = paragraph.dropWhile { it.isBlank() }.dropLastWhile { it.isBlank() }.joinToString("\n")
        if (text.isNotEmpty()) parts += ChatTextPart(0, null, text)
        paragraph.clear()
    }
    raw.lineSequence().forEach { line ->
        val item = LIST_ITEM.matchEntire(line)
        when {
            item != null -> {
                flush()
                val indent = item.groupValues[1].replace("\t", "    ").length
                while (indents.isNotEmpty() && indent < indents.last() + 2) indents.removeAt(indents.lastIndex)
                indents += indent
                val glyph = item.groupValues[2]
                val marker = when {
                    glyph[0].isDigit() -> glyph
                    indents.size == 1 -> "•"
                    indents.size == 2 -> "◦"
                    else -> "▪"
                }
                parts += ChatTextPart(indents.size, marker, item.groupValues[3])
                afterItem = true
            }
            // An indented line right under an item is the rest of that item.
            afterItem && line.isNotBlank() && line[0].isWhitespace() -> {
                val last = parts.removeAt(parts.lastIndex)
                parts += last.copy(text = last.text + "\n" + line.trim())
            }
            else -> {
                paragraph += line
                afterItem = false
                if (line.isNotBlank()) indents.clear()
            }
        }
    }
    if (parts.isEmpty()) return listOf(ChatTextPart(0, null, raw))
    flush()
    return parts
}

/** Opens a canvas by id for a `dua://canvas/<id>` link in a reply; null where nothing can open it. */
internal val LocalOpenCanvas = staticCompositionLocalOf<((String) -> Unit)?> { null }

/** Opens one of the owner's channels for a `dua://channel/<id>` link in a reply; null where nothing can. */
internal val LocalOpenChannel = staticCompositionLocalOf<((String) -> Unit)?> { null }

/** An agent reply drawn block by block; code and tables scroll sideways on their own. */
@Composable
internal fun ChatMarkdown(raw: String, modifier: Modifier = Modifier, urlOpener: UrlOpener = rememberUrlOpener()) {
    val spacing = LocalDuaGenAISpacing.current
    val linkColor = teamilyPalette().accentText
    val ink = MaterialTheme.colorScheme.onSurface
    val body = DuaGenAITextStyles.chatReply
    val blocks = remember(raw) { parseChatBlocks(raw) }
    val openCanvas = LocalOpenCanvas.current
    val openChannel = LocalOpenChannel.current
    fun inline(text: String) =
        formatChatMarkdown(text, linkColor, onOpenCanvas = openCanvas, onOpenChannel = openChannel) { urlOpener.open(it) }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(spacing.md)) {
        blocks.forEach { block ->
            when (block) {
                is ChatBlock.Text -> Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    remember(block) { chatTextParts(block.raw) }.forEach { part ->
                        val text: @Composable (Modifier) -> Unit = { partModifier ->
                            Text(
                                text = remember(part, linkColor, urlOpener, openCanvas) { inline(part.text) },
                                style = body,
                                color = ink,
                                modifier = partModifier,
                            )
                        }
                        if (part.marker == null) {
                            text(Modifier)
                        } else {
                            // One 16dp step per level, up to four, so deep items keep room for their text.
                            Row(Modifier.padding(start = spacing.lg * (part.level.coerceAtMost(4) - 1))) {
                                Text(
                                    text = part.marker,
                                    style = body,
                                    color = ink,
                                    modifier = Modifier
                                        .widthIn(min = spacing.lg)
                                        .padding(end = spacing.xs)
                                        .alignByBaseline(),
                                )
                                text(Modifier.weight(1f).alignByBaseline())
                            }
                        }
                    }
                }
                is ChatBlock.Heading -> Text(
                    text = remember(block, linkColor, urlOpener, openCanvas) { inline(block.raw) },
                    style = if (block.level <= 2) {
                        MaterialTheme.typography.titleMedium
                    } else {
                        body.copy(fontWeight = FontWeight.Bold)
                    },
                    color = ink,
                    modifier = Modifier.semantics { heading() },
                )
                is ChatBlock.Code -> Surface(
                    shape = TeamilyShapes.xs,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.testTag("chat_code"),
                ) {
                    Text(
                        text = block.text,
                        style = body.merge(TeamilyMonoStyle),
                        color = ink,
                        softWrap = false,
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(spacing.sm),
                    )
                }
                is ChatBlock.Table -> Column(
                    modifier = Modifier
                        .testTag("chat_table")
                        .horizontalScroll(rememberScrollState()),
                ) {
                    (listOf(block.header) + block.rows).forEachIndexed { row, cells ->
                        Row {
                            cells.forEach { cell ->
                                Text(
                                    text = remember(cell, linkColor, urlOpener) { inline(cell) },
                                    style = if (row == 0) body.copy(fontWeight = FontWeight.Bold) else body,
                                    color = ink,
                                    modifier = Modifier
                                        .width(132.dp)
                                        .padding(end = spacing.sm, top = spacing.xs, bottom = spacing.xs),
                                )
                            }
                        }
                        DuaDivider(modifier = Modifier.width(132.dp * cells.size))
                    }
                }
                ChatBlock.Rule -> DuaDivider()
            }
        }
    }
}

/**
 * PREVIEW-ONLY fixture for Agent's thread — the conversation the pinned card
 * opens, written to Agent's role from the product model: the user asks for
 * work, Agent reports what it did across the agents it manages.
 *
 * It seeds nothing in the real app: [ChatScreen] starts every thread empty
 * and only the @Previews pass this list, so a design preview shows a
 * conversation instead of a blank canvas.
 */
private val agentThread = listOf(
    Message.User(
        "I need the Q3 launch handled across our workspace agents.",
        "9:31 AM",
    ),
    Message.Agent(
        "I've split that across three agents. Welcome to your workspace! Task tracking, research, and documentation pipelines are active.",
        "9:31 AM",
    ),
    Message.User("Can you monitor the project goals and keep the team updated?", "9:33 AM"),
    Message.Agent(
        "Workspace monitoring is active. I will track progress and deliver updates directly to this channel.",
        "9:34 AM",
    ),
)

/** PREVIEW-ONLY fixture for an ordinary thread. See [agentThread]. */
private val sampleThread = listOf(
    Message.User(
        "Hello! What tools and capabilities are available in this workspace?",
        "9:38 AM",
    ),
    Message.Agent(
        "Welcome to your workspace agent! You can create documents, websites, code, and automate workflows via the + menu.",
        "9:38 AM",
    ),
    Message.User("Can we integrate our team skills and MCP tools here?", "9:40 AM"),
    Message.Agent(
        "Yes, Skills and MCP Tools are fully integrated and accessible directly from the composer below.",
        "9:41 AM",
    ),
)

@Composable
fun ChatScreen(
    // Required, not defaulted: the caller must say WHICH conversation this is,
    // because the cube is derived from it. A default here would silently show
    // one chat's cube inside another chat's thread.
    chatId: String,
    modifier: Modifier = Modifier,
    chatTitle: String = "Webpage Developer",
    /**
     * Whether this thread is a GROUP the user created (New Group).
     *
     * WHY IT EXISTS: the plain header's subtitle is "Agent · always on", which
     * is a claim about an agent. A group has no agent behind it, so the header
     * was asserting something untrue about the thread it was titling. A group
     * shows a group subtitle instead, and draws no "online" dot.
     */
    isGroup: Boolean = false,
    onBack: () -> Unit = {},
    // The composer's agent tools, hoisted by the nav host so the choice is one
    // app-wide setting, not per thread. Defaults keep every existing caller (and
    // the @Previews) compiling: with no handler the screen keeps its own copy.
    enabledSkillIds: Set<String> = emptySet(),
    onToggleSkill: ((String) -> Unit)? = null,
    // Agent threads only (every agent, built-in or made): non-null swaps the
    // top bar for the agent header pill, whose avatar / name open THIS agent's
    // profile. Null (Dua threads, people, groups) keeps the plain top bar.
    onOpenAgentProfile: (() -> Unit)? = null,
    /** Create tiles in the composer + sheet. */
    onOpenCreate: ((String) -> Unit)? = null,
    /** Opens full-screen Gemini Live voice session. */
    onOpenVoiceLive: () -> Unit = {},
    onOpenAutomations: () -> Unit = {},
    /** Agents the "@" picker offers in the Dua AI thread (Dua AI itself excluded). */
    mentionAgents: List<AgentItem> = emptyList(),
    onOpenAgentCatalog: () -> Unit = {},
    /** The agent header pill's 3-dot button: this agent's workspace. */
    onOpenWorkspace: () -> Unit = {},
    // Where the transcript LIVES. A ViewModel, not `rememberSaveable`: see
    // ChatTranscriptStore for why a whole conversation must never go into the
    // saved-instance Bundle. Hoisted by the nav host so every thread shares one
    // retained store; the default keeps the @Previews working.
    transcriptStore: ChatTranscriptStore = viewModel(),
    // Where a live reply comes from. Null uses [RemoteChatDataSource] once a
    // session token exists, and the canned offline reply when it does not. A
    // test injects a fake; the default keeps every existing caller compiling.
    chatDataSource: ChatDataSource? = null,
    /**
     * Where a new thread's server conversation is created and its history
     * loaded. Null uses [RemoteConversationsDataSource]; tests inject a fake.
     */
    conversationsSource: ConversationsDataSource? = null,
    /** Called after a new thread was saved on the server, so the history list can refresh. */
    onConversationSaved: () -> Unit = {},
    /**
     * True when [chatId] is a saved Dua AI conversation (a server UUID whose
     * `agentId` is `dua-ai`, opened from History). Such a thread is answered
     * by the Dua AI engine like the home Dua AI thread, not by the Node chat.
     */
    isDuaAiConversation: Boolean = false,
    /**
     * The server conversation UUID of this thread, when it has one. Sent to
     * `/api/chat` as `conversation_id` when it is a UUID (see `chatConversationId`);
     * null for a new or unpersisted chat. Data only, nothing on screen uses it.
     */
    conversationId: String? = null,
    /**
     * A NEW thread's first message (Dua home's composer Send). Non-null: the
     * thread starts empty (no seed) and this is sent once, as if typed, so the
     * reply lands here. Ignored once the thread has any message.
     */
    initialMessage: String? = null,
    /**
     * The messages a thread starts with. EMPTY by default: a real conversation
     * has no history until someone says something, so opening any thread shows
     * an honest empty canvas with the composer — not a scripted fake dialogue.
     * Only the @Previews pass [sampleThread] / [agentThread], purely so a
     * design preview shows bubbles instead of a blank page.
     */
    seed: List<Message> = emptyList(),
    dynamicSkills: List<SkillItem>? = null,
    highlightText: String? = null,
) {
    // Backward-compatible entry point: every existing caller (the @Previews,
    // ChatTranscriptStoreTest) keeps this signature. The work happens in
    // ChatRoute, which owns the ChatViewModel and renders the stateless
    // ChatScreen overload below.
    ChatRoute(
        chatId = chatId,
        modifier = modifier,
        chatTitle = chatTitle,
        isGroup = isGroup,
        onBack = onBack,
        enabledSkillIds = enabledSkillIds,
        onToggleSkill = onToggleSkill,
        onOpenAgentProfile = onOpenAgentProfile,
        onOpenCreate = onOpenCreate,
        onOpenVoiceLive = onOpenVoiceLive,
        onOpenAutomations = onOpenAutomations,
        mentionAgents = mentionAgents,
        onOpenAgentCatalog = onOpenAgentCatalog,
        onOpenWorkspace = onOpenWorkspace,
        transcriptStore = transcriptStore,
        chatDataSource = chatDataSource,
        conversationsSource = conversationsSource,
        onConversationSaved = onConversationSaved,
        isDuaAiConversation = isDuaAiConversation,
        conversationId = conversationId,
        initialMessage = initialMessage,
        seed = seed.map { it.toSaved() },
        dynamicSkills = dynamicSkills,
        highlightText = highlightText,
    )
}

/**
 * The chat thread UI, stateless: it draws [uiState] and reports every user
 * intent through a lambda. All chat logic (send, stream, Stop, Retry, history,
 * persistence, chips) lives in `ChatViewModel`; `ChatRoute` connects the two.
 *
 * What it still remembers itself is UI-element state only: the list scroll
 * position, the open composer sheet and the top bar scroll behaviour. The
 * composer draft is passed in as [draftState] because the text field edits it.
 */
@Composable
fun ChatScreen(
    uiState: ChatUiState,
    draftState: TextFieldState,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
    onSend: () -> Unit = {},
    onStop: () -> Unit = {},
    onRetry: () -> Unit = {},
    /** Loads a saved thread again after [ChatUiState.historyLoadFailed]. */
    onRetryHistory: () -> Unit = {},
    onApproveAction: (String) -> Unit = {},
    onRejectAction: (String) -> Unit = {},
    onAddContextChip: (String) -> Unit = {},
    /** "Save to Memory?" card: Save and Not now for one proposed fact. */
    onSaveMemoryFact: (String) -> Unit = {},
    /** "Save to Memory" action inside a reply's More actions sheet. */
    onSaveMessageToMemory: (String) -> Unit = {},
    onDismissMemoryFact: (String) -> Unit = {},
    onAddAttachment: (ChatAttachment) -> Unit = {},
    onRemoveContextChip: (String) -> Unit = {},
    onShowSnackbar: (String) -> Unit = {},
    /** Picks a [ChatModes] value from the Dua AI agent-mode sheet. */
    onSelectMode: (String) -> Unit = {},
    /** Picks a [ChatThinkingLevels] value, or null for Automatic. */
    onSelectThinkingLevel: (String?) -> Unit = {},
    onBack: () -> Unit = {},
    enabledSkillIds: Set<String> = emptySet(),
    onToggleSkill: (String) -> Unit = {},
    onOpenAgentProfile: (() -> Unit)? = null,
    onOpenCreate: ((String) -> Unit)? = null,
    onOpenVoiceLive: () -> Unit = {},
    onOpenAutomations: () -> Unit = {},
    /** Agents the "@" picker offers in the Dua AI thread (Dua AI itself excluded). */
    mentionAgents: List<AgentItem> = emptyList(),
    onOpenAgentCatalog: () -> Unit = {},
    /** The MCP sheet opened: load the configured server names. */
    onLoadConnectors: () -> Unit = {},
    onOpenWorkspace: () -> Unit = {},
    dynamicSkills: List<SkillItem>? = null,
    skillsRepository: SkillsRepository? = null,
    highlightText: String? = null,
    onLoadTaskHistory: () -> Unit = {},
    onStartNewTask: (String) -> Unit = {},
    onStartPlan: (String) -> Unit = {},
    onCancelPlan: (String) -> Unit = {},
    onOpenTasks: (() -> Unit)? = null,
    /** Opens a canvas card under Dua AI's reply: the artifact in Space, or Memory. Null draws the cards without a tap. */
    onOpenSpaceSave: ((SpaceSavedEvent) -> Unit)? = null,
    /** Sends one of Dua AI's quick replies (Duet touch guide 8-9) as the user's next message. */
    onQuickReply: (String) -> Unit = {},
    onRateFeedback: (SavedMessage, String) -> Unit = { _, _ -> },
    onRegenerateMessage: (SavedMessage) -> Unit = {},
    onSendVoiceNote: (localPath: String, fileName: String, bytes: ByteArray, transcribeFailedMsg: String) -> Unit = { _, _, _, _ -> },
    onTranscribeVoiceNote: (audioPath: String, failedMessage: String) -> Unit = { _, _ -> },
    onResolveAudioSource: suspend (audioPath: String) -> String? = { null },
    onTogglePinMessage: (SavedMessage, String) -> Unit = { _, _ -> },
    onDeleteMessage: (SavedMessage, String) -> Unit = { _, _ -> },
    onSaveMessagesToSpace: (List<SavedMessage>, String, String) -> Unit = { _, _, _ -> },
    onLoadForwardTargets: () -> Unit = {},
    onForwardMessages: (String, List<SavedMessage>, String, String, Boolean) -> Unit = { _, _, _, _, _ -> },
    onLoadAvailableMemories: () -> Unit = {},
    onAttachMemory: (MemoryItem) -> Unit = {},
    onDetachMemory: (String) -> Unit = {},
    onEnhancePrompt: (draft: String, emptyMsg: String, failedMsg: String, appliedMsg: String, onApply: (String) -> Unit) -> Unit = { _, _, _, _, _ -> },
) {
    val chatId = uiState.chatId
    val chatTitle = shownChatTitle(uiState.chatTitle, uiState.isGroup)
    val isGroup = uiState.isGroup
    val isOfficialAgent = uiState.isOfficialAgent
    val messages = uiState.messages
    val agentTyping = uiState.isStreaming
    val progressStatus = uiState.progressStatus
    val liveThinking = uiState.liveCardText
    val pendingApprovals = uiState.pendingApprovals
    val contextChips = uiState.contextChips
    val errorText = uiState.errorMessage.orEmpty()
    val retryText = uiState.failedPrompt.orEmpty()
    val showError = uiState.showError
    val remoteSkills = uiState.remoteSkills
    val send: () -> Unit = onSend
    val stop: () -> Unit = onStop
    val retry: () -> Unit = onRetry
    // A failed send is marked on the owner's own message; the reason sits in the banner.
    val lastUserMessage = uiState.messages.lastOrNull { it.who == SavedMessage.USER }
    val retryOnBubble = showError && retryText.isNotEmpty() && lastUserMessage != null
    val skills = enabledSkillIds
    val toggleSkill = onToggleSkill

    val spacing = LocalDuaGenAISpacing.current
    val colors = DuaGenAITheme.colors
    val listState = rememberLazyListState()
    val cacheWindow = remember { LazyLayoutCacheWindow(aheadFraction = 0.5f, behindFraction = 0.5f) }
    val context = LocalContext.current
    val attachmentScope = rememberCoroutineScope()

    // Composer sheets (+ / Skills / MCP).
    var sheet by rememberSaveable(chatId) { mutableStateOf(ComposerSheet.None) }
    var searchOpen by rememberSaveable(chatId) { mutableStateOf(!highlightText.isNullOrBlank()) }
    var inChatQuery by rememberSaveable(chatId) { mutableStateOf(highlightText.orEmpty()) }
    var activeMatchPos by rememberSaveable(chatId) { mutableIntStateOf(0) }
    var taskHistoryOpen by rememberSaveable(chatId) { mutableStateOf(false) }
    var actionMessage by remember { mutableStateOf<SavedMessage?>(null) }
    var selectedIndices by remember(chatId) { mutableStateOf<Set<Int>>(emptySet()) }
    var pinnedSheetOpen by remember { mutableStateOf(false) }
    var attachMemoryOpen by remember { mutableStateOf(false) }
    var forwardMessagesPending by remember { mutableStateOf<List<SavedMessage>?>(null) }
    val copiedMsg = stringResource(R.string.chat_copied)
    val savedToSpaceMsg = stringResource(R.string.chat_saved_to_space)
    val saveSpaceFailedMsg = stringResource(R.string.chat_save_space_failed)
    val pinFailedMsg = stringResource(R.string.chat_pin_failed)
    val deleteFailedMsg = stringResource(R.string.chat_delete_msg_failed)
    val forwardSentMsg = stringResource(R.string.chat_forward_sent)
    val forwardFailedMsg = stringResource(R.string.chat_forward_failed)
    val enhanceEmptyMsg = stringResource(R.string.chat_enhance_empty)
    val enhanceFailedMsg = stringResource(R.string.chat_enhance_failed)
    val enhanceAppliedMsg = stringResource(R.string.chat_enhance_applied)
    val copyMessagesText: (List<SavedMessage>) -> Unit = { list ->
        val plain = list.joinToString("\n\n") { it.text }.trim()
        if (plain.isNotEmpty()) {
            context.getSystemService(android.content.ClipboardManager::class.java)
                ?.setPrimaryClip(android.content.ClipData.newPlainText(copiedMsg, plain))
            onShowSnackbar(copiedMsg)
        }
    }
    val openForwardPicker: (List<SavedMessage>) -> Unit = { list ->
        if (list.isNotEmpty()) {
            onLoadForwardTargets()
            forwardMessagesPending = list
        }
    }
    val searchNeedle = inChatQuery.trim()
    val matchingIndices = remember(messages, searchNeedle) {
        if (searchNeedle.isEmpty()) emptyList()
        else messages.indices.filter { messages[it].text.contains(searchNeedle, ignoreCase = true) }
    }
    val focusedMatchIndex = matchingIndices.getOrNull(
        activeMatchPos.coerceIn(0, (matchingIndices.size - 1).coerceAtLeast(0)),
    )
    val comingSoon = stringResource(R.string.composer_coming_soon)
    val showComingSoon: () -> Unit = { onShowSnackbar(comingSoon) }
    val voiceNoteRecorder = remember(context) {
        val cacheDir = context.cacheDir ?: java.io.File(System.getProperty("java.io.tmpdir") ?: ".")
        AudioNoteRecorder(cacheDir)
    }
    val audioNotePlayer = remember { AudioNotePlayer() }
    var recordingVoiceNote by remember { mutableStateOf(false) }
    var pendingVoiceNote by remember { mutableStateOf<Pair<java.io.File, ByteArray>?>(null) }
    var recordingSeconds by remember { mutableIntStateOf(0) }
    var playingAudioPath by remember { mutableStateOf<String?>(null) }
    val voiceRecordFailedMsg = stringResource(R.string.voice_note_record_failed)
    val voiceTranscribeFailedMsg = stringResource(R.string.voice_note_transcribe_failed)
    val voiceNoteBusyMsg = stringResource(R.string.voice_note_busy)
    val voiceNoteSendEnabled = !uiState.isStreaming && !uiState.voiceNoteUploading
    DisposableEffect(Unit) {
        onDispose {
            voiceNoteRecorder.cancel()
            pendingVoiceNote?.first?.delete()
            pendingVoiceNote = null
            audioNotePlayer.stop()
        }
    }
    LaunchedEffect(recordingVoiceNote) {
        if (recordingVoiceNote) {
            recordingSeconds = 0
            while (true) {
                kotlinx.coroutines.delay(1_000L)
                recordingSeconds += 1
            }
        }
    }
    val voiceNotePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted && voiceNoteRecorder.start(context)) {
            recordingVoiceNote = true
        } else {
            onShowSnackbar(voiceRecordFailedMsg)
        }
    }
    val startVoiceNoteRecording: () -> Unit = {
        pendingVoiceNote?.first?.delete()
        pendingVoiceNote = null
        val granted = context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) {
            if (voiceNoteRecorder.start(context)) {
                recordingVoiceNote = true
            } else {
                onShowSnackbar(voiceRecordFailedMsg)
            }
        } else {
            voiceNotePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
    val agentModeOptions = listOf(
        AgentModeOption(
            ChatModes.AUTO,
            stringResource(R.string.chat_agent_mode_auto),
            stringResource(R.string.chat_agent_mode_auto_summary),
        ),
        AgentModeOption(
            ChatModes.INSTANT,
            stringResource(R.string.chat_agent_mode_instant),
            stringResource(R.string.chat_agent_mode_instant_summary),
        ),
        AgentModeOption(
            ChatModes.AGENTIC,
            stringResource(R.string.chat_agent_mode_agentic),
            stringResource(R.string.chat_agent_mode_agentic_summary),
        ),
    )
    val agentNames = remember(mentionAgents) { mentionAgents.associate { it.id to it.name } }
    val thinkingLevelOptions = listOf(
        AgentModeOption(
            "",
            stringResource(R.string.chat_thinking_level_auto),
            stringResource(R.string.chat_thinking_level_auto_summary),
        ),
        AgentModeOption(
            ChatThinkingLevels.LOW,
            stringResource(R.string.chat_thinking_level_low),
            stringResource(R.string.chat_thinking_level_low_summary),
        ),
        AgentModeOption(
            ChatThinkingLevels.MEDIUM,
            stringResource(R.string.chat_thinking_level_medium),
            stringResource(R.string.chat_thinking_level_medium_summary),
        ),
        AgentModeOption(
            ChatThinkingLevels.HIGH,
            stringResource(R.string.chat_thinking_level_high),
            stringResource(R.string.chat_thinking_level_high_summary),
        ),
    )
    val defaultPhotoName = stringResource(R.string.chat_attachment_photo_default)
    val defaultVideoName = stringResource(R.string.chat_attachment_video_default)
    val defaultFileName = stringResource(R.string.chat_attachment_file_default)
    val cameraPhotoPrefix = stringResource(R.string.chat_attachment_camera_chip)
    val cameraDeniedMsg = stringResource(R.string.profile_camera_denied)
    val cameraUnavailableMsg = stringResource(R.string.profile_camera_unavailable)
    val attachmentReadFailedMsg = stringResource(R.string.chat_attachment_read_failed)
    val attachmentTooLargeMsg = stringResource(R.string.chat_attachment_too_large)

    fun handlePickedUri(uri: Uri?, fallbackName: String, forcedMimePrefix: String? = null) {
        if (uri == null) return
        attachmentScope.launch {
            val attachment = withContext(Dispatchers.IO) {
                readChatAttachmentFromUri(
                    context = context,
                    uri = uri,
                    fallbackName = fallbackName,
                    forcedMimePrefix = forcedMimePrefix,
                )
            }
            if (attachment != null) {
                onAddAttachment(attachment)
                if (attachment.tooLarge) onShowSnackbar(attachmentTooLargeMsg)
            } else {
                onShowSnackbar(attachmentReadFailedMsg)
            }
        }
    }

    val documentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        handlePickedUri(uri, fallbackName = defaultFileName)
    }
    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        handlePickedUri(uri, fallbackName = defaultPhotoName, forcedMimePrefix = "image/")
    }
    val videoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        handlePickedUri(uri, fallbackName = defaultVideoName, forcedMimePrefix = "video/")
    }
    val cameraPreviewLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicturePreview(),
    ) { bitmap ->
        if (bitmap != null) {
            val chipLabel = "$cameraPhotoPrefix (${bitmap.width}\u00d7${bitmap.height}).jpg"
            onAddAttachment(
                ChatAttachment(
                    chipLabel = chipLabel,
                    promptBlock = "[Attached camera photo: $chipLabel (${bitmap.width}x${bitmap.height} px)]",
                    file = jpegPayload(bitmap, chipLabel),
                ),
            )
        }
    }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (!granted) {
            onShowSnackbar(cameraDeniedMsg)
            return@rememberLauncherForActivityResult
        }
        try {
            cameraPreviewLauncher.launch(null)
        } catch (_: ActivityNotFoundException) {
            onShowSnackbar(cameraUnavailableMsg)
        } catch (_: Exception) {
            onShowSnackbar(cameraUnavailableMsg)
        }
    }
    val launchCameraCapture: () -> Unit = {
        val granted = context.checkSelfPermission(Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        } else {
            try {
                cameraPreviewLauncher.launch(null)
            } catch (_: ActivityNotFoundException) {
                onShowSnackbar(cameraUnavailableMsg)
            } catch (_: Exception) {
                onShowSnackbar(cameraUnavailableMsg)
            }
        }
    }
    val launchDocumentPicker: () -> Unit = {
        try {
            documentLauncher.launch(arrayOf("*/*"))
        } catch (_: ActivityNotFoundException) {
            onShowSnackbar(attachmentReadFailedMsg)
        } catch (_: Exception) {
            onShowSnackbar(attachmentReadFailedMsg)
        }
    }
    val launchPhotoPicker: () -> Unit = {
        try {
            photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        } catch (_: ActivityNotFoundException) {
            onShowSnackbar(attachmentReadFailedMsg)
        } catch (_: Exception) {
            onShowSnackbar(attachmentReadFailedMsg)
        }
    }
    val launchVideoPicker: () -> Unit = {
        try {
            videoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
        } catch (_: ActivityNotFoundException) {
            onShowSnackbar(attachmentReadFailedMsg)
        } catch (_: Exception) {
            onShowSnackbar(attachmentReadFailedMsg)
        }
    }

    val dictateUnavailable = stringResource(R.string.voice_dictate_unavailable)
    val handleDictate = rememberDictation(
        onSpoken = { spoken ->
            val existing = draftState.text.toString()
            val merged = if (existing.isBlank()) spoken else "$existing $spoken"
            draftState.edit { replace(0, length, merged) }
        },
        onUnavailable = { onShowSnackbar(dictateUnavailable) },
    )

    // The list is the conversation plus pending approvals, plan cards, error, and active typing/progress row.
    val rows = messages.size +
        pendingApprovals.size +
        uiState.pendingMemoryFacts.size +
        uiState.planCards.size +
        (if (uiState.spaceSaves.isNotEmpty()) 1 else 0) +
        (if (uiState.replySuggestions.isNotEmpty() && !agentTyping) 1 else 0) +
        (if (uiState.agentSuggestion != null && !agentTyping) 1 else 0) +
        (if (showError) 1 else 0) +
        (if (agentTyping) 1 else 0)

    // Keep the newest message in view, but only while the reader is already at
    // the bottom. Keyed on the row count so it fires when a message is added
    // (and when the typing row or the error bubble appears), and on the end of a
    // reply, where the chips can take the typing row's place and leave the count
    // the same. A person who
    // scrolled up stays there until they send, retry, regenerate, create a task, or tap the
    // scroll-down button.
    var followBottom by remember(chatId) { mutableStateOf(true) }
    LaunchedEffect(listState) {
        listState.interactionSource.interactions.collect {
            if (it is DragInteraction.Start) followBottom = false
        }
    }
    LaunchedEffect(listState) {
        snapshotFlow { !listState.isScrollInProgress && !listState.canScrollForward }
            .collect { atBottom -> if (atBottom) followBottom = true }
    }
    // A new plan shows at the end of the thread, even when it was made from an older reply.
    val planning = uiState.planCards.any { it.phase == PlanCardPhase.Planning }
    LaunchedEffect(planning) { if (planning) followBottom = true }
    // A plan card also grows in place, when its steps arrive.
    LaunchedEffect(rows, errorText, agentTyping, uiState.replySuggestions, uiState.agentSuggestion, uiState.planCards) {
        if (rows > 0 && followBottom && highlightText.isNullOrBlank()) {
            listState.animateScrollToItem(rows - 1)
            listState.scrollBy(SCROLL_TO_END_PX)
        }
    }
    LaunchedEffect(focusedMatchIndex, messages.size) {
        if (focusedMatchIndex != null && focusedMatchIndex in messages.indices) {
            followBottom = false
            listState.animateScrollToItem(focusedMatchIndex)
        }
    }
    // A streaming reply grows without adding a row.
    LaunchedEffect(messages.lastOrNull()?.text, liveThinking, progressStatus) {
        if (followBottom && rows > 0) {
            withFrameNanos { }
            listState.scrollBy(SCROLL_TO_END_PX)
        }
    }

    // The chat page: the plain M3 background. Messages scroll behind the glass
    // top bar and composer, each over a soft fade of the same colour.
    val palette = teamilyPalette()
    val canvas = MaterialTheme.colorScheme.background
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    // What the bars' glass blurs. Given to the bars only: the list must not hold glass of its own.
    val glassSource = LocalGlassSource.current ?: rememberHazeState()
    // Duet inline canvas links (`dua://canvas/<id>` in a Dua AI reply) open through onOpenSpaceSave.
    val openCanvas: ((String) -> Unit)? = remember(onOpenSpaceSave) {
        onOpenSpaceSave?.let { open -> { id: String -> open(SpaceSavedEvent(SpaceSavedEvent.Target.Artifact, id, "", "")) } }
    }
    CompositionLocalProvider(LocalOpenCanvas provides openCanvas) {
    Scaffold(
        modifier = modifier
            .nestedScroll(scrollBehavior.nestedScrollConnection)
            .background(canvas),
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            // Every thread (Dua AI, agents, people, groups) uses the same
            // ChatTopBar: Back, name pill, More. Only the name changes. The
            // band is a soft fade, so a message dims as it passes behind the glass.
            CompositionLocalProvider(LocalGlassSource provides glassSource) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .chatBarScrim(
                        canvas = canvas,
                        // The search row's bare text reaches the band's edge, so it stays on solid colour.
                        fadeInside = if (searchOpen) 0.dp else LocalDuaGenAISizes.current.touchTarget + spacing.lg,
                        fadeOutside = spacing.md,
                        solidTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding(),
                    )
                    .testTag("chat_top_bar"),
            ) {
                if (selectedIndices.isNotEmpty()) {
                    MultiSelectMessageBar(
                        count = selectedIndices.size,
                        onCancel = { selectedIndices = emptySet() },
                        onCopy = {
                            val chosen = selectedIndices.sorted().mapNotNull { messages.getOrNull(it) }
                            copyMessagesText(chosen)
                            selectedIndices = emptySet()
                        },
                        onSaveToSpace = {
                            val chosen = selectedIndices.sorted().mapNotNull { messages.getOrNull(it) }
                            onSaveMessagesToSpace(chosen, savedToSpaceMsg, saveSpaceFailedMsg)
                            selectedIndices = emptySet()
                        },
                        onForward = {
                            val chosen = selectedIndices.sorted().mapNotNull { messages.getOrNull(it) }
                            selectedIndices = emptySet()
                            openForwardPicker(chosen)
                        },
                    )
                } else {
                    AgentChatHeaderPill(
                        agentId = chatId,
                        name = chatTitle,
                        onBack = onBack,
                        onOpenProfile = onOpenAgentProfile,
                        onOpenWorkspace = if (onOpenAgentProfile != null) onOpenWorkspace else null,
                        verified = onOpenAgentProfile != null && isOfficialAgentThread(chatId),
                        onToggleSearch = {
                            searchOpen = !searchOpen
                            if (!searchOpen) inChatQuery = ""
                        },
                        onOpenTaskHistory = if (isOfficialAgent) {
                            {
                                taskHistoryOpen = true
                                onLoadTaskHistory()
                            }
                        } else null,
                    )
                    val canvas = uiState.contextCanvas
                    if (isOfficialAgent && canvas != null) {
                        ChatContextHeader(
                            canvas = canvas,
                            status = chatContextStatus(uiState),
                            onOpen = onOpenSpaceSave,
                        )
                    }
                }
                if (searchOpen) {
                    InChatSearchBar(
                        query = inChatQuery,
                        matchCount = matchingIndices.size,
                        activeIndex = activeMatchPos.coerceIn(0, (matchingIndices.size - 1).coerceAtLeast(0)),
                        onQueryChange = {
                            inChatQuery = it
                            activeMatchPos = 0
                        },
                        onPrev = {
                            if (matchingIndices.isNotEmpty()) {
                                activeMatchPos = if (activeMatchPos <= 0) matchingIndices.lastIndex else activeMatchPos - 1
                            }
                        },
                        onNext = {
                            if (matchingIndices.isNotEmpty()) {
                                activeMatchPos = (activeMatchPos + 1) % matchingIndices.size
                            }
                        },
                        onClose = {
                            searchOpen = false
                            inChatQuery = ""
                        },
                    )
                }
                if (uiState.pinnedMessages.isNotEmpty()) {
                    PinnedMessagesBanner(
                        count = uiState.pinnedMessages.size,
                        preview = uiState.pinnedMessages.first().text,
                        onClick = { pinnedSheetOpen = true },
                    )
                }
            }
            }
        },
        // The composer card, over the same soft fade, strongest at the screen or keyboard edge.
        bottomBar = {
            CompositionLocalProvider(LocalGlassSource provides glassSource) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .chatBarScrim(
                        canvas = canvas,
                        fadeInside = LocalDuaGenAISizes.current.touchTarget + spacing.lg,
                        fadeOutside = spacing.md,
                        atBottom = true,
                    )
                    .testTag("chat_bottom_bar")
                    .windowInsetsPadding(
                        WindowInsets.navigationBars.union(WindowInsets.ime),
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (
                    shouldShowMentionSuggestions(
                        isOfficialAgent = isOfficialAgent,
                        isAgentChat = onOpenAgentProfile != null,
                        isGroup = isGroup,
                        mentionPickerEverywhere = DuaFeatures.mentionPickerEverywhere,
                        draft = draftState.text.toString(),
                    )
                ) {
                    MentionSuggestions(
                        agents = mentionAgents,
                        draftState = draftState,
                    )
                }
                if (recordingVoiceNote || pendingVoiceNote != null || uiState.voiceNoteUploading) {
                    VoiceNoteRecorderBar(
                        seconds = recordingSeconds,
                        uploading = uiState.voiceNoteUploading,
                        sendEnabled = voiceNoteSendEnabled,
                        readyToSend = pendingVoiceNote != null && !recordingVoiceNote,
                        onCancel = {
                            recordingVoiceNote = false
                            voiceNoteRecorder.cancel()
                            pendingVoiceNote?.first?.delete()
                            pendingVoiceNote = null
                        },
                        onSend = {
                            val recorded = if (recordingVoiceNote) {
                                recordingVoiceNote = false
                                voiceNoteRecorder.stop()
                            } else {
                                pendingVoiceNote
                            }
                            if (recorded == null) {
                                onShowSnackbar(voiceRecordFailedMsg)
                            } else if (uiState.isStreaming || uiState.voiceNoteUploading) {
                                pendingVoiceNote = recorded
                                onShowSnackbar(voiceNoteBusyMsg)
                            } else {
                                pendingVoiceNote = null
                                val (file, bytes) = recorded
                                followBottom = true
                                onSendVoiceNote(file.absolutePath, file.name, bytes, voiceTranscribeFailedMsg)
                            }
                        },
                    )
                }
                if (uiState.attachedMemories.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = spacing.gutter, vertical = spacing.xs),
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        uiState.attachedMemories.forEach { memory ->
                            DuaChip(
                                label = memory.title,
                                selected = true,
                                onClick = { onDetachMemory(memory.id) },
                            )
                        }
                    }
                }
                val threadAgent = LocalThreadAgent.current
                ChatBar(
                    state = draftState,
                    hasMessages = messages.isNotEmpty(),
                    placeholder = if (threadAgent != null && messages.isEmpty() && !agentTyping) {
                        stringResource(R.string.chat_placeholder_agent, threadAgent.name)
                    } else "",
                    onSend = { followBottom = true; send() },
                    onAttachClick = { sheet = ComposerSheet.Plus },
                    onDictateClick = handleDictate,
                    onVoiceMessageClick = onOpenVoiceLive,
                    sending = agentTyping,
                    onStop = { stop() },
                    contextChips = contextChips,
                    onDismissChip = onRemoveContextChip,
                    // Skills belong to agent threads (Dua AI or a made agent).
                    onSkillsClick = if (
                        skillsRepository != null &&
                        (isOfficialAgent || onOpenAgentProfile != null)
                    ) {
                        { sheet = ComposerSheet.QuickSkills }
                    } else {
                        null
                    },
                    // Dua AI picks Auto / Instant / Agentic (sent as
                    // `agentMode`); other threads have no feature behind it
                    // yet and say so on tap (owner's choice).
                    onAgentModeClick = if (isOfficialAgent) {
                        { sheet = ComposerSheet.AgentMode }
                    } else {
                        showComingSoon
                    },
                    agentModeLabel = agentModeOptions
                        .firstOrNull { it.id == uiState.selectedMode }?.label,
                    onEnhanceClick = if (isOfficialAgent) {
                        {
                            onEnhancePrompt(
                                draftState.text.toString(),
                                enhanceEmptyMsg,
                                enhanceFailedMsg,
                                enhanceAppliedMsg,
                            ) { improved ->
                                draftState.edit { replace(0, length, improved) }
                            }
                        }
                    } else null,
                    enhancingPrompt = uiState.enhancingPrompt,
                    modifier = Modifier.padding(
                        top = spacing.xs,
                        bottom = spacing.smd,
                    ),
                )
            }
            }
        },
    ) { inner ->
        // The list fills the screen and only its content is inset by the bars, so
        // messages scroll behind them but rest clear of them.
        val layoutDirection = LocalLayoutDirection.current
        // The keyboard or a longer draft raises the composer: the end of the thread rises with it.
        LaunchedEffect(inner.calculateBottomPadding()) {
            if (rows > 0 && followBottom && highlightText.isNullOrBlank()) listState.scrollBy(SCROLL_TO_END_PX)
        }
        Box(
            modifier = Modifier
                .padding(
                    start = inner.calculateStartPadding(layoutDirection),
                    end = inner.calculateEndPadding(layoutDirection),
                )
                .fillMaxSize(),
        ) {
            LazyColumn(
                state = listState,
                cacheWindow = cacheWindow,
                modifier = Modifier
                    .fillMaxSize()
                    .hazeSource(glassSource)
                    .testTag("chat_list"),
                // The screen gutter, so avatars and bubbles line up with the
                // top bar and the composer.
                contentPadding = PaddingValues(
                    start = spacing.gutter,
                    end = spacing.gutter,
                    top = inner.calculateTopPadding() + spacing.md,
                    bottom = inner.calculateBottomPadding() + spacing.md,
                ),
                verticalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                if (messages.isEmpty() && pendingApprovals.isEmpty() && uiState.planCards.isEmpty() && !agentTyping) {
                    // An honest empty thread, as Dua-Duet `EmptyChannelCard`: no scripted
                    // opener, the thread's name and a hint, and prompts that send on a tap.
                    // A saved thread says so only once its messages were really looked up.
                    item(key = "chat_empty") {
                        when {
                            uiState.isLoadingHistory -> ListLoadingState(
                                contentDescription = stringResource(R.string.chat_history_loading),
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "chat_history_loading",
                            )
                            uiState.historyLoadFailed -> ListErrorState(
                                message = stringResource(R.string.chat_history_load_failed),
                                onRetry = onRetryHistory,
                                retryContentDescription = stringResource(R.string.chat_history_retry_cd),
                                signInContentDescription = stringResource(R.string.action_sign_in),
                                modifier = Modifier.fillMaxWidth().padding(top = spacing.xxl),
                                testTag = "chat_history_error",
                            )
                            else -> ChatEmptyCard(
                                onPick = { prompt ->
                                    if (!agentTyping) {
                                        draftState.edit { replace(0, length, prompt) }
                                        followBottom = true
                                        send()
                                    }
                                },
                            )
                        }
                    }
                }
                // A reloaded message carries only its agent's id, so the name comes from the owner's agent list.
                val nameOf = { m: SavedMessage -> agentNames[m.agentId] ?: m.agentName }
                itemsIndexed(messages, key = { _, m -> m.localId }) { index, msg ->
                    val isLatest = index == messages.lastIndex
                    val isSearchMatch = index == focusedMatchIndex
                    val selectionActive = selectedIndices.isNotEmpty()
                    val isSelected = index in selectedIndices
                    val toggleSelected = {
                        selectedIndices = if (isSelected) selectedIndices - index else selectedIndices + index
                    }
                    when (msg.who) {
                        SavedMessage.AGENT -> {
                            // Teamily shows the avatar and name once per run of
                            // messages from the same agent.
                            val previous = messages.getOrNull(index - 1)
                            val continues = previous != null &&
                                previous.who == SavedMessage.AGENT &&
                                nameOf(previous) == nameOf(msg)
                            val msgId = msg.serverId
                            AgentBubble(
                                msg,
                                nameOf(msg)?.takeIf { it.isNotBlank() } ?: chatTitle,
                                isLatest = isLatest && !agentTyping,
                                showHeader = !continues,
                                searchHighlighted = isSearchMatch,
                                selected = isSelected,
                                feedbackRating = msgId?.let { uiState.feedbackRatings[it] },
                                feedbackBusy = msgId != null && msgId in uiState.feedbackBusyIds,
                                onFeedback = if (!msgId.isNullOrBlank()) { rating ->
                                    onRateFeedback(msg, rating)
                                } else null,
                                onRegenerate = if (isLatest && !agentTyping && msg.text != AGENT_REPLY) {
                                    { followBottom = true; onRegenerateMessage(msg) }
                                } else null,
                                onMoreClick = {
                                    if (selectionActive) toggleSelected() else actionMessage = msg
                                },
                                onRowClick = if (selectionActive) toggleSelected else null,
                                onCopy = if (selectionActive) null else { { copyMessagesText(listOf(msg)) } },
                            )
                        }
                        else -> UserBubble(
                            msg = msg,
                            isLatest = isLatest,
                            searchHighlighted = isSearchMatch,
                            selected = isSelected,
                            isPlayingAudio = msg.audioPath != null && playingAudioPath == msg.audioPath,
                            audioTranscript = msg.audioPath?.let { uiState.audioTranscripts[it] },
                            transcribingAudio = msg.audioPath != null && msg.audioPath in uiState.transcribingAudioPaths,
                            onToggleAudio = msg.audioPath?.let { path ->
                                {
                                    if (playingAudioPath == path) {
                                        audioNotePlayer.stop()
                                        playingAudioPath = null
                                    } else {
                                        attachmentScope.launch {
                                            val source = onResolveAudioSource(path)
                                            if (source != null) {
                                                playingAudioPath = path
                                                audioNotePlayer.play(source) {
                                                    if (playingAudioPath == path) playingAudioPath = null
                                                }
                                            }
                                        }
                                    }
                                }
                            },
                            onTranscribeAudio = msg.audioPath?.let { path ->
                                { onTranscribeVoiceNote(path, voiceTranscribeFailedMsg) }
                            },
                            onMoreClick = {
                                if (selectionActive) toggleSelected() else actionMessage = msg
                            },
                            onRowClick = if (selectionActive) toggleSelected else null,
                            onRetry = if (retryOnBubble && msg === lastUserMessage) {
                                { followBottom = true; retry() }
                            } else {
                                null
                            },
                        )
                    }
                }
                items(pendingApprovals, key = { it.id }) { approval ->
                    AgentApprovalCard(
                        approval = approval,
                        chatTitle = chatTitle,
                        onApprove = { onApproveAction(approval.id) },
                        onReject = { onRejectAction(approval.id) },
                    )
                }
                items(uiState.pendingMemoryFacts, key = { "memory_$it" }) { fact ->
                    MemoryFactCard(
                        fact = fact,
                        saving = fact in uiState.savingMemoryFacts,
                        onSave = { onSaveMemoryFact(fact) },
                        onDismiss = { onDismissMemoryFact(fact) },
                    )
                }
                items(uiState.planCards, key = { it.key }) { card ->
                    PlanCard(
                        card = card,
                        onStart = { card.taskId?.let(onStartPlan) },
                        onCancel = { card.taskId?.let(onCancelPlan) },
                    )
                }
                if (uiState.spaceSaves.isNotEmpty()) {
                    item(key = "space_saves") {
                        SpaceSavedCards(saves = uiState.spaceSaves, onOpen = onOpenSpaceSave)
                    }
                }
                if (uiState.replySuggestions.isNotEmpty() && !agentTyping) {
                    item(key = "quick_replies") {
                        QuickReplyChips(replies = uiState.replySuggestions, onReply = onQuickReply)
                    }
                }
                val suggestion = uiState.agentSuggestion
                if (suggestion != null && !agentTyping) {
                    item(key = "agent_suggestion") {
                        AgentSuggestionCard(
                            suggestion = suggestion,
                            onClick = {
                                val question = messages.lastOrNull { it.who == SavedMessage.USER }?.text.orEmpty()
                                draftState.edit { replace(0, length, agentMentionDraft(suggestion, question)) }
                            },
                        )
                    }
                }
                if (showError) {
                    item(key = "chat_error") {
                        ChatErrorBubble(
                            message = errorText,
                            chatTitle = chatTitle,
                            onRetry = if (retryText.isNotEmpty() && !retryOnBubble) {
                                { followBottom = true; retry() }
                            } else {
                                null
                            },
                        )
                    }
                }
                if (agentTyping) {
                    item(key = "typing_bubble") { TypingBubble(chatTitle, statusLabel = progressStatus, thinking = liveThinking) }
                }
            }
            // Teamily's round "scroll to bottom" button. It shows once at least
            // two rows sit below the screen, so it never covers a control on
            // the row the person is reading at the bottom edge.
            val showScrollDown by remember {
                derivedStateOf {
                    val info = listState.layoutInfo
                    // A row behind the composer counts as below the screen.
                    val visibleEnd = info.viewportEndOffset - info.afterContentPadding
                    val lastVisible = info.visibleItemsInfo.lastOrNull { it.offset < visibleEnd }?.index
                        ?: return@derivedStateOf false
                    info.totalItemsCount - 1 - lastVisible >= 2
                }
            }
            if (showScrollDown && rows > 0) {
                ScrollToBottomButton(
                    onClick = {
                        followBottom = true
                        attachmentScope.launch {
                            listState.animateScrollToItem(rows - 1)
                            listState.scrollBy(SCROLL_TO_END_PX)
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = spacing.gutter, bottom = inner.calculateBottomPadding() + spacing.smd),
                )
            }
        }
    }
    }

    // The composer's sheets. `+` opens Quick Actions, which hands off to the
    // Skills / MCP sheets rather than duplicating them.
    val automatePrompts = mapOf(
        "meeting_reminder" to stringResource(R.string.quick_actions_prompt_meeting_reminder),
        "daily_brief" to stringResource(R.string.quick_actions_prompt_daily_brief),
        "expert_research" to stringResource(R.string.quick_actions_prompt_expert_research),
        "drive_goal" to stringResource(R.string.quick_actions_prompt_drive_goal),
    )
    val contextLabels = mapOf(
        "memory" to stringResource(R.string.quick_actions_memory),
        "recall" to stringResource(R.string.quick_actions_recall),
    )
    LaunchedEffect(sheet) { if (sheet == ComposerSheet.Mcp) onLoadConnectors() }
    when (sheet) {
        ComposerSheet.Plus -> ComposerPlusSheet(
            onOpenSkills = { sheet = ComposerSheet.Skills },
            onOpenMcp = { sheet = ComposerSheet.Mcp },
            onDismiss = { sheet = ComposerSheet.None },
            onOpenCreate = { key ->
                sheet = ComposerSheet.None
                onOpenCreate?.invoke(key)
            },
            onUpload = {
                sheet = ComposerSheet.None
                launchDocumentPicker()
            },
            onPhotos = {
                sheet = ComposerSheet.None
                launchPhotoPicker()
            },
            onCamera = {
                sheet = ComposerSheet.None
                launchCameraCapture()
            },
            onVideos = {
                sheet = ComposerSheet.None
                launchVideoPicker()
            },
            onVoiceCall = {
                sheet = ComposerSheet.None
                onOpenVoiceLive()
            },
            onVoiceNote = {
                sheet = ComposerSheet.None
                startVoiceNoteRecording()
            },
            onExploreMore = { sheet = ComposerSheet.None; onOpenAgentCatalog() },
            onAllAutomations = { sheet = ComposerSheet.None; onOpenAutomations() },
            onAutomate = { key ->
                sheet = ComposerSheet.None
                val prompt = automatePrompts[key]
                if (prompt != null) {
                    draftState.edit { replace(0, length, prompt) }
                } else {
                    showComingSoon()
                }
            },
            onContext = { key ->
                sheet = ComposerSheet.None
                val chip = contextLabels[key]
                // Memory / Recall reach Dua AI's engine only (`contextActions`); elsewhere they would do nothing.
                if (chip != null && isOfficialAgent) {
                    if (chip !in contextChips) onAddContextChip(chip)
                } else {
                    showComingSoon()
                }
            },
            onAttachMemory = if (isOfficialAgent) {
                {
                    sheet = ComposerSheet.None
                    onLoadAvailableMemories()
                    attachMemoryOpen = true
                }
            } else null,
        )
        ComposerSheet.Skills -> ComposerSkillsSheet(
            enabledSkillIds = skills,
            onToggleSkill = toggleSkill,
            onDismiss = { sheet = ComposerSheet.None },
            skills = dynamicSkills ?: remoteSkills,
        )
        ComposerSheet.QuickSkills -> if (skillsRepository != null) {
            QuickSkillsSheet(
                repository = skillsRepository,
                onDismiss = { sheet = ComposerSheet.None },
            )
        }
        ComposerSheet.Mcp -> ComposerMcpSheet(
            connectors = uiState.connectors.orEmpty(),
            onDismiss = { sheet = ComposerSheet.None },
        )
        ComposerSheet.AgentMode -> ComposerAgentModeSheet(
            options = agentModeOptions,
            selected = uiState.selectedMode,
            onSelect = { mode ->
                sheet = ComposerSheet.None
                onSelectMode(mode)
            },
            onDismiss = { sheet = ComposerSheet.None },
            thinkingOptions = thinkingLevelOptions,
            selectedThinkingLevel = uiState.selectedThinkingLevel,
            onSelectThinkingLevel = onSelectThinkingLevel,
        )
        ComposerSheet.None -> Unit
    }

    if (taskHistoryOpen) {
        ChatTaskHistorySheet(
            tasks = uiState.taskHistory,
            loading = uiState.taskHistoryLoading,
            onDismiss = { taskHistoryOpen = false },
            onStartNewTask = { prompt ->
                onStartNewTask(prompt)
                taskHistoryOpen = false
            },
            onOpenAllTasks = {
                taskHistoryOpen = false
                onOpenTasks?.invoke()
            },
        )
    }

    val sheetTarget = actionMessage
    if (sheetTarget != null) {
        val targetIndex = messages.indexOf(sheetTarget)
        // The sheet holds the reply as it was when More was tapped. While that reply is still being
        // written it cannot be saved or made a task; once it is done, its whole text is used.
        val isReply = sheetTarget.who == SavedMessage.AGENT && sheetTarget.text.isNotBlank() && sheetTarget.text != AGENT_REPLY
        val current = messages.firstOrNull { it.localId == sheetTarget.localId }
        val stillWriting = agentTyping && (current == null || current === messages.last())
        val replyText = current?.text ?: sheetTarget.text
        MessageActionsSheet(
            msg = sheetTarget,
            isPinned = sheetTarget.pinned || (!sheetTarget.serverId.isNullOrBlank() && uiState.pinnedMessages.any { it.serverId == sheetTarget.serverId }),
            pinBusy = !sheetTarget.serverId.isNullOrBlank() && sheetTarget.serverId in uiState.pinBusyIds,
            onDismiss = { actionMessage = null },
            onCopy = {
                copyMessagesText(listOf(sheetTarget))
                actionMessage = null
            },
            onTogglePin = if (!sheetTarget.serverId.isNullOrBlank()) {
                {
                    onTogglePinMessage(sheetTarget, pinFailedMsg)
                    actionMessage = null
                }
            } else null,
            rating = sheetTarget.serverId?.let { uiState.feedbackRatings[it] },
            feedbackBusy = !sheetTarget.serverId.isNullOrBlank() && sheetTarget.serverId in uiState.feedbackBusyIds,
            onFeedback = if (
                sheetTarget.who == SavedMessage.AGENT && !sheetTarget.serverId.isNullOrBlank() && sheetTarget.text != AGENT_REPLY
            ) { rating ->
                onRateFeedback(sheetTarget, rating)
                actionMessage = null
            } else null,
            onSaveToSpace = {
                onSaveMessagesToSpace(listOf(sheetTarget), savedToSpaceMsg, saveSpaceFailedMsg)
                actionMessage = null
            },
            onSaveToMemory = if (isReply && !stillWriting) {
                {
                    actionMessage = null
                    onSaveMessageToMemory(replyText)
                }
            } else null,
            onCreateTask = if (uiState.isOfficialAgent && isReply && !stillWriting) {
                {
                    actionMessage = null
                    onStartNewTask(replyText)
                }
            } else null,
            onForward = {
                actionMessage = null
                openForwardPicker(listOf(sheetTarget))
            },
            onSelect = if (targetIndex >= 0) {
                {
                    selectedIndices = setOf(targetIndex)
                    actionMessage = null
                }
            } else null,
            onDelete = {
                onDeleteMessage(sheetTarget, deleteFailedMsg)
                actionMessage = null
            },
        )
    }

    if (pinnedSheetOpen) {
        PinnedMessagesSheet(
            pinned = uiState.pinnedMessages,
            onDismiss = { pinnedSheetOpen = false },
            onJump = { pinMsg ->
                pinnedSheetOpen = false
                val idx = messages.indexOfFirst { it.serverId == pinMsg.serverId }
                if (idx in messages.indices) {
                    attachmentScope.launch { listState.animateScrollToItem(idx) }
                }
            },
            onUnpin = { pinMsg -> onTogglePinMessage(pinMsg, pinFailedMsg) },
        )
    }

    val forwarding = forwardMessagesPending
    if (forwarding != null) {
        ForwardTargetsSheet(
            targets = uiState.forwardTargets,
            canChooseMode = forwarding.size > 1,
            onDismiss = { forwardMessagesPending = null },
            onPick = { target, combine ->
                forwardMessagesPending = null
                onForwardMessages(target.id, forwarding, forwardSentMsg, forwardFailedMsg, !combine)
            },
        )
    }

    if (attachMemoryOpen) {
        MemoryPickerSheet(
            memories = uiState.availableMemories,
            attachedIds = uiState.attachedMemories.map { it.id }.toSet(),
            onToggleMemory = { memory, attached ->
                if (attached) onDetachMemory(memory.id) else onAttachMemory(memory)
            },
            onDismiss = { attachMemoryOpen = false },
        )
    }
}

/** Maximum characters read from a text attachment so user turns stay within `CHAT_USER_TURN_MAX_CHARS`. */
internal const val MAX_ATTACHMENT_TEXT_CHARS = 4_000

/** Maximum raw bytes read when inspecting a picked document or media URI. */
private const val MAX_ATTACHMENT_READ_BYTES = 32 * 1024

private val TEXT_ATTACHMENT_EXTENSIONS = setOf(
    "txt", "md", "markdown", "json", "csv", "tsv", "xml", "yaml", "yml",
    "html", "htm", "css", "js", "mjs", "ts", "tsx", "jsx", "kt", "kts",
    "java", "py", "sh", "sql", "toml", "ini", "cfg", "log",
)

/**
 * Resolves a picked document/photo/video [uri] into a [ChatAttachment] containing
 * a human-readable chip label and a prompt context block (including UTF-8 text
 * snippet for text/code files, or metadata summary for binary/media files).
 */
internal fun readChatAttachmentFromUri(
    context: Context,
    uri: Uri,
    fallbackName: String,
    forcedMimePrefix: String? = null,
): ChatAttachment? {
    val resolver = context.contentResolver
    var displayName: String? = null
    var sizeBytes: Long? = null
    runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex >= 0 && !cursor.isNull(nameIndex)) {
                    displayName = cursor.getString(nameIndex)?.trim()?.takeIf { it.isNotEmpty() }
                }
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) {
                    sizeBytes = cursor.getLong(sizeIndex).takeIf { it >= 0L }
                }
            }
        }
    }
    val rawName = displayName
        ?: uri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast('\\')?.trim()?.takeIf { it.isNotEmpty() }
        ?: fallbackName
    val safeName = rawName.replace('\n', ' ').replace('\r', ' ').trim().ifEmpty { fallbackName }
    val resolvedMime = resolver.getType(uri)?.trim()?.takeIf { it.isNotEmpty() }
        ?: when {
            forcedMimePrefix == "image/" -> "image/jpeg"
            forcedMimePrefix == "video/" -> "video/mp4"
            else -> null
        }
    val ext = safeName.substringAfterLast('.', "").lowercase()
    val isTextLike = forcedMimePrefix == null && (
        resolvedMime?.startsWith("text/") == true ||
            resolvedMime == "application/json" ||
            resolvedMime == "application/xml" ||
            resolvedMime == "application/javascript" ||
            ext in TEXT_ATTACHMENT_EXTENSIONS
        )

    val textSnippet: String? = if (isTextLike) {
        runCatching {
            resolver.openInputStream(uri)?.use { stream ->
                val buffer = ByteArray(MAX_ATTACHMENT_READ_BYTES)
                var total = 0
                while (total < buffer.size) {
                    val read = stream.read(buffer, total, buffer.size - total)
                    if (read <= 0) break
                    total += read
                }
                if (total == 0) {
                    ""
                } else {
                    val slice = buffer.copyOf(total)
                    // Skip binary files masquerading as text (containing NUL bytes).
                    if (slice.any { it == 0.toByte() }) {
                        null
                    } else {
                        slice.toString(Charsets.UTF_8).take(MAX_ATTACHMENT_TEXT_CHARS).trim()
                    }
                }
            }
        }.getOrNull()
    } else {
        null
    }

    val metaParts = buildList {
        resolvedMime?.let { add(it) }
        sizeBytes?.let { add(formatAttachmentSize(it)) }
    }
    val metaSuffix = if (metaParts.isNotEmpty()) " (${metaParts.joinToString(", ")})" else ""
    val promptBlock = if (!textSnippet.isNullOrBlank()) {
        "[Attached file: $safeName$metaSuffix]\n```\n$textSnippet\n```"
    } else {
        val kind = when {
            forcedMimePrefix == "image/" || resolvedMime?.startsWith("image/") == true -> "photo"
            forcedMimePrefix == "video/" || resolvedMime?.startsWith("video/") == true -> "video"
            else -> "file"
        }
        "[Attached $kind: $safeName$metaSuffix]"
    }
    // Photos, PDFs and videos also carry their bytes so the AI can see them.
    // Photos are re-encoded as a downscaled JPEG (HEIC and huge camera files
    // would not pass the server's type and size checks); PDFs and videos go
    // as they are when they fit [MAX_ATTACHMENT_SEND_BYTES].
    val isImage = forcedMimePrefix == "image/" || resolvedMime?.startsWith("image/") == true
    val isVideo = forcedMimePrefix == "video/" || resolvedMime?.startsWith("video/") == true
    val isPdf = resolvedMime == "application/pdf" || (resolvedMime == null && ext == "pdf")
    val file: ChatFilePayload? = when {
        textSnippet != null -> null
        isImage -> readScaledJpeg(resolver, uri)?.let { bytes ->
            ChatFilePayload(
                name = safeName.substringBeforeLast('.', safeName) + ".jpg",
                mimeType = "image/jpeg",
                base64 = Base64.encodeToString(bytes, Base64.NO_WRAP),
                byteCount = bytes.size,
            )
        }
        isPdf || isVideo -> readBytesUpTo(resolver, uri, MAX_ATTACHMENT_SEND_BYTES)?.let { bytes ->
            ChatFilePayload(
                name = safeName,
                mimeType = if (isPdf) "application/pdf" else resolvedMime ?: "video/mp4",
                base64 = Base64.encodeToString(bytes, Base64.NO_WRAP),
                byteCount = bytes.size,
            )
        }
        else -> null
    }
    return ChatAttachment(
        chipLabel = safeName,
        promptBlock = promptBlock,
        file = file,
        tooLarge = file == null && (isPdf || isVideo) && (sizeBytes ?: 0L) > MAX_ATTACHMENT_SEND_BYTES,
    )
}

/** Largest photo edge sent to the AI, in pixels. */
private const val MAX_IMAGE_EDGE_PX = 1600

/** JPEG quality for photos sent to the AI. */
private const val SENT_JPEG_QUALITY = 85

/** Largest PDF or video sent as bytes (the engine's 3 MB budget, `ENGINE_MAX_FILE_BYTES`). */
internal const val MAX_ATTACHMENT_SEND_BYTES = 3 * 1024 * 1024

/** [bitmap] as a base64 JPEG payload named [name], or null when encoding fails. */
internal fun jpegPayload(bitmap: Bitmap, name: String): ChatFilePayload? {
    return runCatching {
        val out = ByteArrayOutputStream()
        if (!bitmap.compress(Bitmap.CompressFormat.JPEG, SENT_JPEG_QUALITY, out)) return null
        val bytes = out.toByteArray()
        if (bytes.isEmpty()) return null
        ChatFilePayload(name, "image/jpeg", Base64.encodeToString(bytes, Base64.NO_WRAP), bytes.size)
    }.getOrNull()
}

/**
 * The photo at [uri] decoded at most [MAX_IMAGE_EDGE_PX] on its long edge and
 * encoded as JPEG; null when it cannot be decoded. On API 28+ `ImageDecoder`
 * also turns it upright from its EXIF orientation; older phones keep the
 * stored orientation.
 */
private fun readScaledJpeg(resolver: ContentResolver, uri: Uri): ByteArray? {
    return runCatching {
        val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val longEdge = maxOf(info.size.width, info.size.height)
                if (longEdge > MAX_IMAGE_EDGE_PX) {
                    val scale = MAX_IMAGE_EDGE_PX.toFloat() / longEdge
                    decoder.setTargetSize(
                        (info.size.width * scale).toInt().coerceAtLeast(1),
                        (info.size.height * scale).toInt().coerceAtLeast(1),
                    )
                }
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            val longEdge = maxOf(bounds.outWidth, bounds.outHeight)
            if (longEdge <= 0) return null
            var sample = 1
            while (longEdge / (sample * 2) >= MAX_IMAGE_EDGE_PX) sample *= 2
            val decoded = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            } ?: return null
            val edge = maxOf(decoded.width, decoded.height)
            if (edge > MAX_IMAGE_EDGE_PX) {
                val scale = MAX_IMAGE_EDGE_PX.toFloat() / edge
                Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * scale).toInt().coerceAtLeast(1),
                    (decoded.height * scale).toInt().coerceAtLeast(1),
                    true,
                )
            } else {
                decoded
            }
        }
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, SENT_JPEG_QUALITY, out)
        out.toByteArray().takeIf { it.isNotEmpty() }
    }.getOrNull()
}

/** Every byte at [uri] when there are at most [limit], otherwise null. */
private fun readBytesUpTo(resolver: ContentResolver, uri: Uri, limit: Int): ByteArray? {
    return runCatching {
        resolver.openInputStream(uri)?.use { stream ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(64 * 1024)
            var total = 0
            while (true) {
                val read = stream.read(buffer)
                if (read <= 0) break
                total += read
                if (total > limit) return null
                out.write(buffer, 0, read)
            }
            out.toByteArray().takeIf { it.isNotEmpty() }
        }
    }.getOrNull()
}

internal fun formatAttachmentSize(bytes: Long): String = when {
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
    else -> String.format(java.util.Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
}

/**
 * The typing indicator: a small spinner beside the agent's mark and the status label in the
 * shimmer, straight on the canvas.
 */
@Composable
private fun TypingBubble(
    chatTitle: String,
    statusLabel: String? = null,
    thinking: String = "",
) {
    val spacing = LocalDuaGenAISpacing.current
    val activeStatus = statusLabel?.takeIf { it.isNotBlank() }
    val displayLabel = activeStatus ?: stringResource(R.string.chat_thinking)
    val typingCd = if (activeStatus == null) {
        stringResource(R.string.chat_typing_cd)
    } else {
        stringResource(R.string.chat_progress_cd, activeStatus)
    }
    Row(verticalAlignment = Alignment.Top) {
        ThreadMark(
            size = AGENT_AVATAR_SIZE,
            contentDescription = stringResource(R.string.chat_bubble_cd, chatTitle),
        )
        Spacer(Modifier.width(spacing.smd))
        Column {
        // Dua AI's live thought summary sits above the typing pill, open.
        if (thinking.isNotBlank()) {
            ThoughtCard(thought = thinking, isThinkingActive = true)
            Spacer(Modifier.height(spacing.sm))
        }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = AGENT_AVATAR_SIZE)
                    .testTag("chat_streaming_card")
                    .semantics {
                        contentDescription = typingCd
                        liveRegion = LiveRegionMode.Polite
                    },
                horizontalArrangement = Arrangement.spacedBy(spacing.smd),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    color = MaterialTheme.colorScheme.primary,
                    strokeWidth = 2.dp,
                )
                DuaTextShimmer(
                    text = displayLabel,
                    textStyle = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                )
            }
        }
    }
}

/**
 * Dua AI's thought summary (the `thinking` stream events) in the Dua-Duet
 * `AssistantChatCard` "Thinking steps" look: a muted 22dp card with the Clay sparkle and
 * label, open while Dua AI is thinking, closed once the answer starts, and a tap opens or
 * closes it. The body renders through [ChatMarkdown] in a white card with a hairline.
 */
@Composable
private fun ThoughtCard(
    thought: String,
    isThinkingActive: Boolean,
) {
    if (thought.isBlank()) return
    val reduceMotion = rememberReduceMotion()
    var expanded by rememberSaveable { mutableStateOf(isThinkingActive) }
    var userToggled by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(isThinkingActive) {
        if (!userToggled) expanded = isThinkingActive
    }
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = TeamilyMotion.tweenOrSnap(reduceMotion, 220),
        label = "thoughtChevron",
    )
    val pulseAlpha = if (isThinkingActive && !reduceMotion) {
        val pulse = rememberInfiniteTransition(label = "thoughtPulse")
        val alpha by pulse.animateFloat(
            initialValue = 0.45f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(750), RepeatMode.Reverse),
            label = "thoughtPulseAlpha",
        )
        alpha
    } else {
        1f
    }
    Surface(
        modifier = Modifier
            // As wide as the reply card under it.
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .clickable(role = Role.Button) {
                userToggled = true
                expanded = !expanded
            }
            .testTag("chat_thought_card"),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.alpha(pulseAlpha),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = teamilyPalette().accentText,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(
                            if (isThinkingActive) R.string.chat_thinking else R.string.chat_thought_process,
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = teamilyPalette().accentText,
                    )
                }
                Icon(
                    imageVector = Icons.Outlined.ExpandMore,
                    contentDescription = stringResource(
                        if (expanded) R.string.chat_thoughts_collapse_cd else R.string.chat_thoughts_expand_cd,
                    ),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(20.dp)
                        .rotate(chevronRotation),
                )
            }
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(TeamilyMotion.tweenOrSnap(reduceMotion, 220)) +
                    fadeIn(TeamilyMotion.tweenOrSnap(reduceMotion, 180)),
                exit = shrinkVertically(TeamilyMotion.tweenOrSnap(reduceMotion, 200)) +
                    fadeOut(TeamilyMotion.tweenOrSnap(reduceMotion, 150)),
            ) {
                Surface(
                    shape = TeamilyShapes.lg,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, teamilyPalette().border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                ) {
                    SelectionContainer {
                        ChatMarkdown(
                            raw = thought.trim(),
                            modifier = Modifier
                                .padding(12.dp)
                                .testTag("chat_thought_body"),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Inline approval card for an engine write-tool request (`type: "approval"` SSE event).
 * Transitions cleanly from pending Approve/Reject buttons to the settled server outcome.
 */
@Composable
private fun AgentApprovalCard(
    approval: PendingAgentApproval,
    chatTitle: String,
    onApprove: () -> Unit,
    onReject: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    var showDiff by rememberSaveable(approval.id) { mutableStateOf(false) }
    val settled = approval.resolutionStatus != null
    val statusLabel = when (approval.resolutionStatus) {
        "done" -> stringResource(R.string.chat_approval_done)
        "rejected" -> stringResource(R.string.chat_approval_rejected)
        "failed" -> stringResource(R.string.chat_approval_failed)
        else -> stringResource(R.string.chat_approval_badge)
    }
    val statusColor = when (approval.resolutionStatus) {
        "failed" -> MaterialTheme.colorScheme.error
        "rejected" -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> teamilyPalette().accentText
    }
    val border = if (settled) {
        BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    } else {
        BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
    }

    Row(verticalAlignment = Alignment.Top) {
        ThreadMark(
            size = AGENT_AVATAR_SIZE,
            contentDescription = stringResource(R.string.chat_bubble_cd, chatTitle),
        )
        Spacer(Modifier.width(spacing.smd))
        Surface(
            shape = DuaGenAITheme.shapes.agentBubble,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = border,
            modifier = Modifier
                .widthIn(max = 300.dp)
                .testTag("chat_approval_card_${approval.id}")
                .semantics { liveRegion = LiveRegionMode.Polite },
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = statusColor,
                    )
                    if (!settled && approval.expiresInSeconds >= 60) {
                        Text(
                            text = stringResource(
                                R.string.chat_approval_expires_min,
                                approval.expiresInSeconds / 60,
                            ),
                            style = DuaGenAITextStyles.meta,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    text = approval.title,
                    style = DuaGenAITextStyles.chatBody.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                approval.details.forEach { detail ->
                    Text(
                        text = detail,
                        style = DuaGenAITextStyles.meta,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (!approval.diff.isNullOrBlank()) {
                    DuaTextButton(
                        onClick = { showDiff = !showDiff },
                        modifier = Modifier
                            .minTouchTarget()
                            .heightIn(min = 48.dp)
                            .testTag("chat_approval_diff_toggle_${approval.id}"),
                    ) {
                        Text(
                            text = if (showDiff) {
                                stringResource(R.string.chat_approval_hide_diff)
                            } else {
                                stringResource(R.string.chat_approval_show_diff)
                            },
                            style = DuaGenAITextStyles.button,
                        )
                    }
                    if (showDiff) {
                        Surface(
                            shape = TeamilyShapes.xs,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("chat_approval_diff_${approval.id}"),
                        ) {
                            Column(modifier = Modifier.padding(spacing.sm)) {
                                Text(
                                    text = approval.diff,
                                    style = DuaGenAITextStyles.chatBody.merge(TeamilyMonoStyle),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    softWrap = false,
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                )
                                if (approval.diffTruncated) {
                                    Spacer(Modifier.height(spacing.xs))
                                    Text(
                                        text = stringResource(R.string.chat_approval_diff_truncated),
                                        style = DuaGenAITextStyles.meta,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
                if (!approval.resolutionText.isNullOrBlank()) {
                    Text(
                        text = approval.resolutionText,
                        style = DuaGenAITextStyles.chatBody,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    if (!approval.errorMessage.isNullOrBlank()) {
                        Text(
                            text = approval.errorMessage,
                            style = DuaGenAITextStyles.meta,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        DuaButton(
                            variant = DuaButtonVariant.Outline,
                            onClick = onReject,
                            enabled = !approval.submitting,
                            modifier = Modifier
                                .minTouchTarget()
                                .heightIn(min = 48.dp)
                                .testTag("chat_approval_reject_${approval.id}"),
                        ) {
                            Text(
                                text = stringResource(R.string.chat_approval_reject),
                                style = DuaGenAITextStyles.button,
                            )
                        }
                        DuaButton(
                            onClick = onApprove,
                            enabled = !approval.submitting,
                            modifier = Modifier
                                .minTouchTarget()
                                .heightIn(min = 48.dp)
                                .testTag("chat_approval_approve_${approval.id}"),
                        ) {
                            Text(
                                text = if (approval.submitting) {
                                    stringResource(R.string.chat_approval_submitting)
                                } else {
                                    stringResource(R.string.chat_approval_approve)
                                },
                                style = DuaGenAITextStyles.button,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * A failed live turn: a full-width soft error banner with the reason. The retry sits on the
 * message that failed; it moves here only when the thread has no message of the owner's.
 */
@Composable
private fun ChatErrorBubble(
    message: String,
    chatTitle: String,
    onRetry: (() -> Unit)?,
) {
    val spacing = LocalDuaGenAISpacing.current
    val errorCd = stringResource(R.string.chat_bubble_cd, chatTitle)
    Surface(
        shape = TeamilyShapes.lg,
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chat_error_banner")
            .semantics {
                contentDescription = errorCd
                liveRegion = LiveRegionMode.Polite
            },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = spacing.s14, vertical = spacing.smd),
            horizontalArrangement = Arrangement.spacedBy(spacing.smd),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(18.dp),
            )
            Column {
                Text(
                    text = message,
                    style = DuaGenAITextStyles.snippet,
                )
                if (onRetry != null) {
                    DuaTextButton(
                        onClick = onRetry,
                        modifier = Modifier
                            .minTouchTarget()
                            .heightIn(min = 48.dp),
                        contentColor = MaterialTheme.colorScheme.error,
                    ) {
                        Text(
                            text = stringResource(R.string.chat_retry),
                            style = DuaGenAITextStyles.button,
                        )
                    }
                }
            }
        }
    }
}

/**
 * An agent message, following the approved Chat design: a 28dp avatar
 * and the agent's name on top, the message in an outlined surface card under the
 * name. Consecutive messages from the same agent drop the avatar and name
 * ([showHeader] false) and keep the card on the same left edge. An older reply's More sits at
 * the end of the name row, so it takes no row of its own.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AgentBubble(
    msg: SavedMessage,
    title: String,
    isLatest: Boolean = false,
    showHeader: Boolean = true,
    searchHighlighted: Boolean = false,
    selected: Boolean = false,
    feedbackRating: String? = null,
    feedbackBusy: Boolean = false,
    onFeedback: ((String) -> Unit)? = null,
    onRegenerate: (() -> Unit)? = null,
    onMoreClick: (() -> Unit)? = null,
    onRowClick: (() -> Unit)? = null,
    onCopy: (() -> Unit)? = null,
) {
    val spacing = LocalDuaGenAISpacing.current
    val rowClickModifier = if (onRowClick != null || onMoreClick != null) {
        Modifier.combinedClickable(
            onClick = { onRowClick?.invoke() },
            onLongClick = { onMoreClick?.invoke() },
        )
    } else Modifier
    val moreInHeader = showHeader && !isLatest && onMoreClick != null && msg.text.isNotBlank()
    Row(
        modifier = rowClickModifier,
        verticalAlignment = Alignment.Top,
    ) {
        if (showHeader) {
            ThreadMark(
                size = AGENT_AVATAR_SIZE,
                contentDescription = stringResource(R.string.chat_bubble_cd, title),
            )
        } else {
            Spacer(Modifier.width(AGENT_AVATAR_SIZE))
        }
        Spacer(Modifier.width(spacing.smd))
        Column {
            if (showHeader) {
                // Above the card, so all of More's 48dp target is tappable where it overlaps the edge.
                Box(Modifier.fillMaxWidth().zIndex(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(
                            top = spacing.xxs,
                            end = if (moreInHeader) LocalDuaGenAISizes.current.touchTarget else 0.dp,
                        ),
                    )
                    if (moreInHeader && onMoreClick != null) {
                        Box(Modifier.matchParentSize(), contentAlignment = Alignment.CenterEnd) {
                            ChatMoreAction(pinned = msg.pinned, onClick = onMoreClick)
                        }
                    }
                }
                Spacer(Modifier.height(spacing.sm))
            }
            // Dua AI's own reply, or its chosen agent's, keeps its thought summary, closed.
            if (msg.thinking.isNotBlank()) {
                ThoughtCard(thought = msg.thinking, isThinkingActive = false)
                Spacer(Modifier.height(spacing.sm))
            }
            // Dua Warm 5 (`08-chat-active`): 20dp surface card with 1dp hairline border.
            val palette = teamilyPalette()
            val sizes = LocalDuaGenAISizes.current
            Surface(
                shape = DuagenAIShapeTokens.chatBubble,
                color = palette.bgSurface,
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = if (selected || searchHighlighted) {
                    BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                } else {
                    BorderStroke(sizes.strokeThin, palette.border)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("chat_agent_bubble")
                    .then(
                        if (isLatest) Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                        else Modifier,
                    ),
            ) {
                // Parsed once per text, not on every recomposition; selectable
                // so a long press offers the system Copy / Select all toolbar.
                SelectionContainer {
                    ChatMarkdown(
                        raw = msg.text,
                        modifier = Modifier.padding(spacing.lg),
                    )
                }
            }
            if (!moreInHeader && (onFeedback != null || onRegenerate != null || onMoreClick != null) && msg.text.isNotBlank()) {
                MessageFeedbackBar(
                    rating = feedbackRating,
                    busy = feedbackBusy,
                    pinned = msg.pinned,
                    // An older reply keeps only More; its menu has the rest.
                    onFeedback = if (isLatest && msg.text != AGENT_REPLY) onFeedback else null,
                    onRegenerate = onRegenerate,
                    onMoreClick = onMoreClick,
                    onCopy = if (isLatest) onCopy else null,
                )
            }
            // The offline canned reply is not a real answer: say so.
            if (msg.text == AGENT_REPLY) {
                Spacer(Modifier.height(spacing.xs))
                DemoBadge()
            }
        }
    }
}

/**
 * The actions under a reply, as Dua-Duet `AssistantChatCard`'s row, but plain muted icons so the
 * reply stays the focus (owner decision 23 Dec 2026). The latest reply has Copy (a tick once
 * copied), Helpful, Not helpful, Regenerate and More; an older one only [ChatMoreAction], here when
 * it has no name row to hold it. Colour marks a choice only. Save to Space, Save to Memory and
 * Create task live inside the More sheet.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MessageFeedbackBar(
    rating: String?,
    busy: Boolean,
    pinned: Boolean = false,
    onFeedback: ((String) -> Unit)?,
    onRegenerate: (() -> Unit)?,
    onMoreClick: (() -> Unit)? = null,
    onCopy: (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    var copied by remember { mutableStateOf(false) }
    FlowRow {
        if (onCopy != null) {
            ChatActionPill(
                icon = if (copied) Icons.Rounded.Check else Icons.Outlined.ContentCopy,
                contentDescription = stringResource(if (copied) R.string.chat_copied_short else R.string.chat_action_copy),
                tag = "chat_feedback_copy",
                tint = if (copied) teamilyPalette().accentText else scheme.onSurfaceVariant,
                onClick = {
                    onCopy()
                    copied = true
                },
            )
        }
        if (onFeedback != null) {
            ChatActionPill(
                icon = if (rating == "up") Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                contentDescription = stringResource(R.string.chat_feedback_up_cd),
                tag = "chat_feedback_up",
                enabled = !busy,
                tint = if (rating == "up") teamilyPalette().accentText else scheme.onSurfaceVariant,
                onClick = { onFeedback("up") },
            )
            ChatActionPill(
                icon = if (rating == "down") Icons.Filled.ThumbDown else Icons.Outlined.ThumbDown,
                contentDescription = stringResource(R.string.chat_feedback_down_cd),
                tag = "chat_feedback_down",
                enabled = !busy,
                tint = if (rating == "down") scheme.error else scheme.onSurfaceVariant,
                onClick = { onFeedback("down") },
            )
        }
        if (onRegenerate != null) {
            ChatActionPill(
                icon = Icons.Outlined.Refresh,
                contentDescription = stringResource(R.string.chat_feedback_regen_cd),
                tag = "chat_feedback_regenerate",
                enabled = !busy,
                onClick = onRegenerate,
            )
        }
        if (onMoreClick != null) ChatMoreAction(pinned = pinned, onClick = onMoreClick)
    }
}

/** A reply's More: the pin when it is pinned, as in [UserBubble]. */
@Composable
private fun ChatMoreAction(pinned: Boolean, onClick: () -> Unit) {
    ChatActionPill(
        icon = if (pinned) Icons.Outlined.PushPin else Icons.Outlined.MoreVert,
        contentDescription = stringResource(R.string.chat_message_more_cd),
        tag = "chat_message_more",
        tint = if (pinned) teamilyPalette().accentText else MaterialTheme.colorScheme.onSurfaceVariant,
        onClick = onClick,
    )
}

/** One action under a reply: an 18dp icon with no circle in a 48dp target. */
@Composable
private fun ChatActionPill(
    icon: ImageVector,
    contentDescription: String,
    tag: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = Color.Transparent,
        modifier = Modifier
            .requiredSize(LocalDuaGenAISizes.current.touchTarget)
            .testTag(tag)
            .semantics { this.contentDescription = contentDescription },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        }
    }
}

/** Dua-Duet `UserChatBubble` keeps one line under this many characters as a capsule. */
internal const val USER_PILL_MAX_CHARS = 44

/**
 * A user message, as Dua-Duet `UserChatBubble`: the Clay soft fill on the right, a capsule
 * for one short line and a 22dp card for anything longer.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun UserBubble(
    msg: SavedMessage,
    isLatest: Boolean = false,
    searchHighlighted: Boolean = false,
    selected: Boolean = false,
    isPlayingAudio: Boolean = false,
    audioTranscript: String? = null,
    transcribingAudio: Boolean = false,
    onToggleAudio: (() -> Unit)? = null,
    onTranscribeAudio: (() -> Unit)? = null,
    onMoreClick: (() -> Unit)? = null,
    onRowClick: (() -> Unit)? = null,
    onRetry: (() -> Unit)? = null,
) {
    val spacing = LocalDuaGenAISpacing.current
    val interactionModifier = if (onRowClick != null || onMoreClick != null) {
        Modifier.combinedClickable(
            onClick = { onRowClick?.invoke() },
            onLongClick = { onMoreClick?.invoke() },
        )
    } else Modifier
    Row(
        modifier = Modifier.fillMaxWidth().then(interactionModifier),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.Bottom,
    ) {
        if (onMoreClick != null) {
            IconButton(
                onClick = onMoreClick,
                modifier = Modifier.minTouchTarget().testTag("chat_user_message_more"),
            ) {
                Icon(
                    imageVector = if (msg.pinned) Icons.Outlined.PushPin else Icons.Outlined.MoreVert,
                    contentDescription = stringResource(R.string.chat_message_more_cd),
                    tint = if (msg.pinned) teamilyPalette().accentText else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        // Dua Warm 5 (`08-chat-active`): user-bubble fill, capsule for one short line, else 20dp card.
        val shortPill = msg.text.length < USER_PILL_MAX_CHARS && '\n' !in msg.text && msg.audioPath == null
        Column(horizontalAlignment = Alignment.End) {
        Surface(
            shape = if (shortPill) CircleShape else DuagenAIShapeTokens.chatBubble,
            color = MaterialTheme.colorScheme.primaryContainer,
            border = when {
                selected || searchHighlighted -> BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                onRetry != null -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.error)
                else -> null
            },
            modifier = Modifier
                .widthIn(max = 320.dp)
                .testTag(if (shortPill) "chat_user_pill" else "chat_user_card")
                .then(
                    if (isLatest) Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    else Modifier,
                ),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = spacing.lg, vertical = spacing.s12),
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                if (msg.audioPath != null && onToggleAudio != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        IconButton(
                            onClick = onToggleAudio,
                            modifier = Modifier.minTouchTarget().testTag("voice_note_play_toggle"),
                        ) {
                            Icon(
                                imageVector = if (isPlayingAudio) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = stringResource(
                                    if (isPlayingAudio) R.string.voice_note_pause else R.string.voice_note_play,
                                ),
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                        if (onTranscribeAudio != null && audioTranscript.isNullOrBlank()) {
                            DuaTextButton(
                                onClick = onTranscribeAudio,
                                enabled = !transcribingAudio,
                                modifier = Modifier.minTouchTarget(),
                            ) {
                                Text(
                                    text = stringResource(
                                        if (transcribingAudio) R.string.voice_note_transcribing else R.string.voice_note_transcribe,
                                    ),
                                    style = DuaGenAITextStyles.meta,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                    }
                }
                Text(
                    text = msg.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                if (!audioTranscript.isNullOrBlank() && !msg.text.contains(audioTranscript)) {
                    Text(
                        text = audioTranscript,
                        style = DuaGenAITextStyles.meta,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                    )
                }
            }
        }
            if (onRetry != null) {
                DuaTextButton(
                    onClick = onRetry,
                    modifier = Modifier.minTouchTarget().testTag("chat_retry_failed"),
                    contentColor = MaterialTheme.colorScheme.error,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ErrorOutline,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(spacing.xs))
                    Text(
                        text = stringResource(R.string.chat_not_sent_retry),
                        style = DuaGenAITextStyles.snippet.copy(fontWeight = FontWeight.SemiBold),
                    )
                }
            }
        }
    }
}

@Composable
private fun VoiceNoteRecorderBar(
    seconds: Int,
    uploading: Boolean,
    sendEnabled: Boolean,
    readyToSend: Boolean,
    onCancel: () -> Unit,
    onSend: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    val mm = seconds / 60
    val ss = seconds % 60
    val formatted = String.format(java.util.Locale.US, "%02d:%02d", mm, ss)
    Surface(
        shape = TeamilyShapes.card,
        color = scheme.surfaceContainerLow,
        border = BorderStroke(1.dp, scheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.md, vertical = spacing.xs),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.sm, vertical = spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(
                onClick = onCancel,
                enabled = !uploading,
                modifier = Modifier.minTouchTarget(),
            ) {
                Icon(
                    imageVector = DuaIcons.Close,
                    contentDescription = stringResource(R.string.voice_note_cancel_cd),
                    tint = scheme.onSurfaceVariant,
                )
            }
            Text(
                text = when {
                    uploading -> stringResource(R.string.artifacts_uploading)
                    readyToSend -> stringResource(R.string.voice_note_ready, formatted)
                    else -> stringResource(R.string.voice_note_recording, formatted)
                },
                style = DuaGenAITextStyles.rowTitle.withTabularNumbers(),
                color = scheme.onSurface,
            )
            DuaIconButton(
                onClick = onSend,
                primary = true,
                enabled = sendEnabled && !uploading,
                contentDescription = stringResource(R.string.voice_note_send_cd),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ArrowUpward,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

/** The agent avatar beside a message. */
private val AGENT_AVATAR_SIZE = 28.dp

/**
 * A 44dp round button with a double chevron in a 48dp target: jumps to the
 * newest message, as the shared [DuaIconButton].
 */
@Composable
private fun ScrollToBottomButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    DuaIconButton(
        onClick = onClick,
        contentDescription = stringResource(R.string.chat_scroll_bottom_cd),
        modifier = modifier,
    ) {
        Icon(Icons.Rounded.KeyboardDoubleArrowDown, contentDescription = null, modifier = Modifier.size(24.dp))
    }
}

/**
 * How strong [chatBarScrim] is, from clear at its messages' side (0) to its full strength (1). Behind a control's
 * text it is 0.8 or more, so a message is only sensed there. Only the status bar's own strip is solid.
 */
internal val CHAT_BAR_FADE = listOf(0f to 0f, 0.25f to 0.7f, 0.5f to 0.86f, 1f to 0.92f)

/**
 * The scrim behind the chat's top bar, or its composer with [atBottom]: strongest at the screen's or keyboard's edge.
 * It fades along [CHAT_BAR_FADE] from [fadeInside] within the band, one row of controls, to clear [fadeOutside] past
 * it, where the first or last message rests. With no [fadeInside] the whole band is solid. The top [solidTop], the
 * status bar, hides messages fully, so none shows through the clock; that eases into the fade over [fadeOutside].
 */
private fun Modifier.chatBarScrim(
    canvas: Color,
    fadeInside: Dp,
    fadeOutside: Dp,
    atBottom: Boolean = false,
    solidTop: Dp = 0.dp,
): Modifier = drawBehind {
    val solid = if (atBottom) fadeInside.toPx() else size.height - fadeInside.toPx()
    val clear = if (atBottom) -fadeOutside.toPx() else size.height + fadeOutside.toPx()
    val fade = if (fadeInside > 0.dp) CHAT_BAR_FADE else listOf(0f to 0f, 1f to 1f)
    val stops = fade.map { (at, alpha) -> at to canvas.copy(alpha = alpha) }
    drawRect(
        // The stops run from the messages' side, so the gradient does too: upwards behind the top bar.
        brush = Brush.verticalGradient(*stops.toTypedArray(), startY = clear, endY = solid),
        topLeft = Offset(0f, if (atBottom) clear else 0f),
        size = Size(size.width, size.height + fadeOutside.toPx()),
    )
    if (solidTop > 0.dp) {
        val eased = (solidTop + fadeOutside).toPx()
        drawRect(
            brush = Brush.verticalGradient(
                0f to canvas,
                solidTop.toPx() / eased to canvas,
                1f to canvas.copy(alpha = 0f),
                startY = 0f,
                endY = eased,
            ),
            size = Size(size.width, eased),
        )
    }
}

@Composable
private fun InChatSearchBar(
    query: String,
    matchCount: Int,
    activeIndex: Int,
    onQueryChange: (String) -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.gutter, vertical = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        DuaSearchField(
            query = query,
            onQueryChange = onQueryChange,
            placeholder = stringResource(R.string.chat_search_hint),
            modifier = Modifier.weight(1f),
            inputTestTag = "in_chat_search_field",
        )
        if (query.isNotBlank()) {
            Text(
                text = if (matchCount == 0) {
                    stringResource(R.string.chat_search_no_match)
                } else {
                    stringResource(R.string.chat_search_count, activeIndex + 1, matchCount)
                },
                style = DuaGenAITextStyles.meta.withTabularNumbers(),
                color = scheme.onSurfaceVariant,
                maxLines = 1,
            )
            DuaIconButton(onClick = onPrev, contentDescription = stringResource(R.string.chat_search_prev_cd)) {
                Icon(Icons.Outlined.KeyboardArrowUp, contentDescription = null, modifier = Modifier.size(20.dp))
            }
            DuaIconButton(onClick = onNext, contentDescription = stringResource(R.string.chat_search_next_cd)) {
                Icon(DuaIcons.ChevronDown, contentDescription = null, modifier = Modifier.size(20.dp))
            }
        }
        DuaIconButton(onClick = onClose, contentDescription = stringResource(R.string.chat_search_close_cd)) {
            Icon(DuaIcons.Close, contentDescription = null, modifier = Modifier.size(20.dp))
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun ChatTaskHistorySheet(
    tasks: List<DuaTask>,
    loading: Boolean,
    onDismiss: () -> Unit,
    onStartNewTask: (String) -> Unit,
    onOpenAllTasks: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    var draft by rememberSaveable { mutableStateOf("") }
    DuaSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.gutter, vertical = spacing.md)
                .windowInsetsPadding(WindowInsets.navigationBars),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.chat_task_history_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = scheme.onSurface,
                )
                DuaTextButton(
                    onClick = onOpenAllTasks,
                    modifier = Modifier.minTouchTarget().heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.tasks_title), style = DuaGenAITextStyles.button)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DuaTextField(
                    value = draft,
                    onValueChange = { draft = it.take(500) },
                    label = { Text(stringResource(R.string.tasks_add_hint)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                DuaButton(
                    onClick = {
                        val trimmed = draft.trim()
                        if (trimmed.isNotEmpty()) {
                            onStartNewTask(trimmed)
                            draft = ""
                        }
                    },
                    enabled = draft.isNotBlank(),
                    modifier = Modifier.minTouchTarget().heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.tasks_action_new_task), style = DuaGenAITextStyles.button)
                }
            }
            when {
                loading -> Box(Modifier.fillMaxWidth().padding(spacing.lg), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                tasks.isEmpty() -> Text(
                    text = stringResource(R.string.chat_task_history_empty),
                    style = DuaGenAITextStyles.snippet,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = spacing.md),
                )
                else -> Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    tasks.take(6).forEach { task ->
                        Surface(
                            onClick = onOpenAllTasks,
                            shape = TeamilyShapes.md,
                            color = scheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) {
                            Column(Modifier.padding(horizontal = spacing.md, vertical = spacing.sm)) {
                                Text(
                                    text = task.title,
                                    style = DuaGenAITextStyles.chatBody.copy(fontWeight = FontWeight.Medium),
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = taskStatusLabel(task.state),
                                    style = DuaGenAITextStyles.meta,
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun taskStatusLabel(state: DuaTaskState): String = stringResource(
    when (state) {
        DuaTaskState.Queued -> R.string.tasks_status_queued
        DuaTaskState.Running -> R.string.tasks_status_running
        DuaTaskState.Completed -> R.string.tasks_status_done
        DuaTaskState.Failed -> R.string.tasks_status_failed
        DuaTaskState.Stopped -> R.string.tasks_status_stopped
        DuaTaskState.TimedOut -> R.string.tasks_status_timed_out
    },
)

/**
 * An empty thread, as Dua-Duet `EmptyChannelCard`: a muted 22dp card with the Clay sparkle
 * and "No messages yet" (the thread's name stays in the top bar only), a hint, then outlined prompt pills ("Ask for next steps →" and the
 * three starters) that send on a tap. Duet's Thinking High / Low pill is not ported.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChatEmptyCard(
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    val nextSteps = stringResource(R.string.chat_next_steps_prompt)
    val prompts = listOf(
        Triple(stringResource(R.string.chat_next_steps), nextSteps, Icons.Outlined.AutoAwesome),
        Triple(stringResource(R.string.chat_starter_plan_day), stringResource(R.string.chat_starter_plan_day), Icons.Outlined.CalendarToday),
        Triple(stringResource(R.string.chat_starter_draft_reply), stringResource(R.string.chat_starter_draft_reply), Icons.Outlined.EditNote),
        Triple(stringResource(R.string.chat_starter_brainstorm), stringResource(R.string.chat_starter_brainstorm), Icons.Outlined.Lightbulb),
    )
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(sizes.strokeThin, palette.border),
        modifier = modifier
            .fillMaxWidth()
            .testTag("chat_empty_card"),
    ) {
        Column(
            modifier = Modifier.padding(spacing.s20),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.smd),
            ) {
                Icon(
                    Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = palette.accentText,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = stringResource(R.string.chat_empty_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() },
                )
            }
            Text(
                text = stringResource(R.string.chat_empty_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(spacing.smd),
                verticalArrangement = Arrangement.spacedBy(spacing.smd),
            ) {
                prompts.forEachIndexed { index, (label, prompt, icon) ->
                    Surface(
                        onClick = { onPick(prompt) },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(sizes.strokeThin, palette.border),
                        modifier = Modifier
                            .heightIn(min = sizes.touchTarget)
                            .testTag("chat_empty_prompt_$index"),
                    ) {
                        Row(
                            modifier = Modifier
                                .heightIn(min = sizes.touchTarget)
                                .padding(horizontal = spacing.s14),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        ) {
                            Icon(icon, contentDescription = null, tint = palette.accentText, modifier = Modifier.size(16.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Dua AI's suggested agent under its reply (#3, Teamily-style "bring an agent
 * in"). A tap only fills the composer with that agent's @mention and the last
 * question; the user still presses Send, so nothing runs without them.
 */
@Composable
private fun AgentSuggestionCard(
    suggestion: AgentSuggestion,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(R.string.chat_agent_suggestion_ask, suggestion.agentName)
    Surface(
        onClick = onClick,
        shape = TeamilyShapes.card,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = modifier
            .widthIn(max = 320.dp)
            .heightIn(min = 48.dp)
            .semantics { contentDescription = label },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.PersonAdd,
                contentDescription = null,
                tint = teamilyPalette().accentText,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (suggestion.reason.isNotBlank()) {
                    Text(
                        text = suggestion.reason,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * What Dua AI saved to Space in this turn (`space_artifact_saved` /
 * `space_memory_saved`), as canvas cards under its reply (Duet touch guide 7,
 * the artifact link): an icon tile, the title and "Saved to Canvases" or
 * "Saved to Memory". A tap opens it, [onOpen] decides where.
 */
@Composable
private fun SpaceSavedCards(
    saves: List<SpaceSavedEvent>,
    onOpen: ((SpaceSavedEvent) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    Column(
        modifier = modifier
            .widthIn(max = 320.dp)
            .fillMaxWidth()
            .testTag("chat_space_saved"),
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        saves.forEach { saved -> SpaceSavedCard(saved = saved, onOpen = onOpen) }
    }
}

/**
 * The chat's context header (Duet touch guide 5): "Document: Trip plan · Needs input"
 * under the top bar, for the last canvas Dua AI saved here. A tap opens that canvas.
 */
@Composable
private fun ChatContextHeader(
    canvas: SpaceSavedEvent,
    status: ChatContextStatus,
    onOpen: ((SpaceSavedEvent) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val palette = teamilyPalette()
    val spacing = LocalDuaGenAISpacing.current
    val kind = stringResource(
        when (canvas.kind) {
            "code" -> R.string.chat_context_kind_code
            "website", "html" -> R.string.chat_context_kind_website
            "slides" -> R.string.chat_context_kind_slides
            "document" -> R.string.chat_context_kind_document
            else -> R.string.chat_space_card_artifact
        },
    )
    val title = canvas.title.ifBlank { stringResource(R.string.chat_space_card_artifact) }
    val statusLabel = stringResource(
        when (status) {
            ChatContextStatus.Working -> R.string.chat_context_status_working
            ChatContextStatus.NeedsInput -> R.string.chat_context_status_needs_input
            ChatContextStatus.Ready -> R.string.chat_context_status_ready
        },
    )
    val line = stringResource(R.string.chat_context_header, kind, title, statusLabel)
    val openCd = stringResource(R.string.chat_space_card_open_cd, line)
    Surface(
        shape = CircleShape,
        color = scheme.surfaceContainerLow,
        border = BorderStroke(LocalDuaGenAISizes.current.strokeThin, palette.border),
        modifier = modifier
            .padding(horizontal = spacing.homeGutter, vertical = spacing.xs)
            .fillMaxWidth()
            .minTouchTarget()
            .clip(CircleShape)
            .then(if (onOpen != null) Modifier.clickable(role = Role.Button) { onOpen(canvas) } else Modifier)
            .semantics(mergeDescendants = true) { contentDescription = openCd }
            .testTag("chat_context_header"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Box(
                modifier = Modifier
                    .size(spacing.sm)
                    .clip(CircleShape)
                    .background(if (status == ChatContextStatus.NeedsInput) palette.warning else scheme.primary),
            )
            Text(
                text = line,
                style = MaterialTheme.typography.labelLarge,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                contentDescription = null,
                tint = palette.textSecondary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun SpaceSavedCard(saved: SpaceSavedEvent, onOpen: ((SpaceSavedEvent) -> Unit)?) {
    val scheme = MaterialTheme.colorScheme
    val palette = teamilyPalette()
    val spacing = LocalDuaGenAISpacing.current
    val artifact = saved.target == SpaceSavedEvent.Target.Artifact
    val title = saved.title.ifBlank {
        stringResource(if (artifact) R.string.chat_space_card_artifact else R.string.chat_space_card_memory)
    }
    val subtitle = stringResource(
        if (artifact) R.string.chat_space_saved_artifact else R.string.chat_space_saved_memory,
    )
    val openCd = stringResource(R.string.chat_space_card_open_cd, title)
    val icon = when {
        !artifact -> Icons.Outlined.Psychology
        saved.kind == "code" -> Icons.Outlined.Code
        saved.kind == "website" || saved.kind == "html" -> Icons.Outlined.Language
        saved.kind == "slides" -> Icons.Outlined.Slideshow
        else -> Icons.Outlined.Description
    }
    Surface(
        onClick = { onOpen?.invoke(saved) },
        enabled = onOpen != null,
        shape = TeamilyShapes.card,
        color = scheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("chat_space_card_${saved.id}")
            .semantics(mergeDescendants = true) { contentDescription = openCd },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(TeamilyShapes.card)
                    .background(palette.accentSoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = palette.accentText, modifier = Modifier.size(22.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = DuaGenAITextStyles.rowTitle,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            if (onOpen != null) {
                Icon(
                    Icons.AutoMirrored.Outlined.OpenInNew,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

/**
 * Dua AI's quick replies under its answer (Duet touch guide 8-9, engine
 * `reply_suggestions`): one capsule chip per reply, each at least 48dp tall.
 * A tap sends that text as the user's next message.
 */
@Composable
private fun QuickReplyChips(replies: List<String>, onReply: (String) -> Unit, modifier: Modifier = Modifier) {
    val spacing = LocalDuaGenAISpacing.current
    FlowRow(
        modifier = modifier
            .widthIn(max = 320.dp)
            .testTag("chat_quick_replies"),
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        replies.forEach { reply ->
            DuaChip(label = reply, onClick = { onReply(reply) }, role = Role.Button)
        }
    }
}

/**
 * A task plan in the Dua AI chat. Ready shows the steps plus Start and Cancel.
 * Start and Cancel stay at least 48dp. At most [ai.duagenai.design.feature.chat.ui.PLAN_CARD_STEP_LIMIT] steps.
 */
@Composable
internal fun PlanCard(
    card: PlanCardUi,
    onStart: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    val planCd = stringResource(R.string.plan_card_cd)
    val steps = visiblePlanSteps(card.steps)
    val statusRes = when (card.phase) {
        PlanCardPhase.Planning -> R.string.plan_card_planning
        PlanCardPhase.Ready -> if (steps.isEmpty()) R.string.plan_card_no_steps else null
        PlanCardPhase.Running -> R.string.plan_card_running
        PlanCardPhase.Done -> R.string.tasks_status_done
        PlanCardPhase.Failed -> R.string.tasks_status_failed
        PlanCardPhase.Cancelled -> R.string.plan_card_cancelled
    }
    Surface(
        shape = TeamilyShapes.card,
        color = scheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = modifier
            .widthIn(max = 320.dp)
            .fillMaxWidth()
            .testTag("plan_card")
            .semantics { contentDescription = planCd },
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Text(
                text = card.title,
                style = DuaGenAITextStyles.rowTitle,
                color = scheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (card.phase == PlanCardPhase.Planning) {
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp).testTag("plan_card_planning"),
                    color = scheme.primary,
                    strokeWidth = 2.dp,
                )
            }
            if (statusRes != null) {
                Text(
                    text = stringResource(statusRes),
                    style = DuaGenAITextStyles.snippet,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.testTag("plan_card_status"),
                )
            }
            steps.forEachIndexed { index, step ->
                Text(
                    text = stringResource(R.string.plan_card_step, index + 1, step),
                    style = DuaGenAITextStyles.chatBody,
                    color = scheme.onSurface,
                )
            }
            if (card.phase == PlanCardPhase.Ready && card.taskId != null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DuaButton(
                        variant = DuaButtonVariant.Outline,
                        onClick = onCancel,
                        modifier = Modifier
                            .minTouchTarget()
                            .heightIn(min = 48.dp)
                            .testTag("plan_card_cancel"),
                    ) {
                        Text(text = stringResource(R.string.tasks_action_cancel), style = DuaGenAITextStyles.button)
                    }
                    DuaButton(
                        onClick = onStart,
                        modifier = Modifier
                            .minTouchTarget()
                            .heightIn(min = 48.dp)
                            .testTag("plan_card_start"),
                    ) {
                        Text(text = stringResource(R.string.tasks_action_start), style = DuaGenAITextStyles.button)
                    }
                }
            }
        }
    }
}

/**
 * "Save to Memory?" (#4): a fact Dua AI's `remember` tool proposed. Nothing is
 * saved until Save; Not now drops it.
 */
@Composable
private fun MemoryFactCard(
    fact: String,
    saving: Boolean,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    Surface(
        shape = TeamilyShapes.card,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = modifier
            .widthIn(max = 320.dp)
            .testTag("chat_memory_fact"),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Text(
                text = stringResource(R.string.chat_memory_save_title),
                style = DuaGenAITextStyles.meta,
                color = teamilyPalette().accentText,
            )
            Text(
                text = fact,
                style = DuaGenAITextStyles.chatBody,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DuaButton(
                    variant = DuaButtonVariant.Outline,
                    onClick = onDismiss,
                    enabled = !saving,
                    modifier = Modifier
                        .minTouchTarget()
                        .heightIn(min = 48.dp),
                ) {
                    Text(text = stringResource(R.string.chat_memory_not_now), style = DuaGenAITextStyles.button)
                }
                DuaButton(
                    onClick = onSave,
                    enabled = !saving,
                    modifier = Modifier
                        .minTouchTarget()
                        .heightIn(min = 48.dp),
                ) {
                    Text(text = stringResource(R.string.chat_memory_save), style = DuaGenAITextStyles.button)
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Voice Live
// ---------------------------------------------------------------------------

// ---------------------------------------------------------------------------
// Previews
// ---------------------------------------------------------------------------

@Preview(name = "Chat — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun ChatLight() = DuaGenAITheme(darkTheme = false) {
    ChatScreen(chatId = SAMPLE_CHAT_ID, chatTitle = "Webpage Developer", seed = sampleThread)
}

@Preview(name = "Chat — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun ChatDark() = DuaGenAITheme(darkTheme = true) {
    ChatScreen(chatId = SAMPLE_CHAT_ID, chatTitle = "Webpage Developer", seed = sampleThread)
}

@Preview(name = "Agent chat — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun AgentChatLight() = DuaGenAITheme(darkTheme = false) {
    ChatScreen(chatId = AGENT_CHAT_ID, chatTitle = AGENT_CHAT_TITLE, seed = agentThread)
}

@Preview(name = "Agent chat — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun AgentChatDark() = DuaGenAITheme(darkTheme = true) {
    ChatScreen(chatId = AGENT_CHAT_ID, chatTitle = AGENT_CHAT_TITLE, seed = agentThread)
}

@Preview(name = "Chat Empty State — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun ChatEmptyStateLightPreview() = DuaGenAITheme(darkTheme = false) {
    ChatScreen(chatId = SAMPLE_CHAT_ID, chatTitle = "Webpage Developer", seed = emptyList())
}

@Preview(name = "Chat Empty State — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun ChatEmptyStateDarkPreview() = DuaGenAITheme(darkTheme = true) {
    ChatScreen(chatId = SAMPLE_CHAT_ID, chatTitle = "Webpage Developer", seed = emptyList())
}

/**
 * The "@" picker (Dua AI thread): while the cursor sits right after an `@` token, a row of the user's agents whose
 * mention tag starts with what was typed. A tap swaps the token for `@Tag ` so one Send asks that agent.
 */
@Composable
private fun MentionSuggestions(agents: List<AgentItem>, draftState: TextFieldState) {
    val spacing = LocalDuaGenAISpacing.current
    val query = mentionQueryAt(draftState.text.toString(), draftState.selection.start)?.second ?: return
    val tags = agents.map { agentMentionTag(it.name, it.id) }
        .distinct()
        .filter { it.startsWith(query, ignoreCase = true) }
        .take(8)
    if (tags.isEmpty()) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = spacing.gutter),
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        tags.forEach { tag ->
            Surface(
                onClick = {
                    applyAgentMention(draftState.text.toString(), draftState.selection.start, tag)?.let { (next, cursor) ->
                        draftState.edit {
                            replace(0, length, next)
                            selection = TextRange(cursor)
                        }
                    }
                },
                shape = TeamilyShapes.card,
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.minTouchTarget(),
            ) {
                Text(
                    text = stringResource(R.string.chat_mention_tag, tag),
                    style = DuaGenAITextStyles.rowTitle,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.sm),
                )
            }
        }
    }
}

@Composable
private fun MultiSelectMessageBar(
    count: Int,
    onCancel: () -> Unit,
    onCopy: () -> Unit,
    onSaveToSpace: () -> Unit,
    onForward: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    Surface(
        color = scheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .testTag("chat_multiselect_bar"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.sm, vertical = spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onCancel, modifier = Modifier.minTouchTarget()) {
                    Icon(
                        imageVector = DuaIcons.Close,
                        contentDescription = stringResource(R.string.chat_select_cancel_cd),
                    )
                }
                Text(
                    text = androidx.compose.ui.res.pluralStringResource(R.plurals.chat_selected_count, count, count),
                    style = DuaGenAITextStyles.rowTitle.withTabularNumbers(),
                    color = scheme.onSurface,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onCopy, modifier = Modifier.minTouchTarget()) {
                    Icon(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = stringResource(R.string.chat_action_copy),
                    )
                }
                IconButton(onClick = onSaveToSpace, modifier = Modifier.minTouchTarget()) {
                    Icon(
                        imageVector = Icons.Outlined.BookmarkBorder,
                        contentDescription = stringResource(R.string.chat_action_save_space),
                    )
                }
                IconButton(onClick = onForward, modifier = Modifier.minTouchTarget()) {
                    Icon(
                        imageVector = DuaIcons.Send,
                        contentDescription = stringResource(R.string.chat_action_forward),
                    )
                }
            }
        }
    }
}

@Composable
private fun PinnedMessagesBanner(
    count: Int,
    preview: String,
    onClick: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        color = scheme.surfaceContainerLow,
        border = BorderStroke(1.dp, scheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.md, vertical = spacing.xs)
            .minTouchTarget()
            .testTag("chat_pinned_banner"),
        shape = TeamilyShapes.card,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.md, vertical = spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Icon(
                imageVector = Icons.Outlined.PushPin,
                contentDescription = null,
                tint = teamilyPalette().accentText,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = androidx.compose.ui.res.pluralStringResource(
                    R.plurals.chat_pinned_banner,
                    count,
                    count,
                    preview.replace('\n', ' ').trim().take(60),
                ),
                style = DuaGenAITextStyles.meta,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun MessageActionsSheet(
    msg: SavedMessage,
    isPinned: Boolean,
    pinBusy: Boolean,
    onDismiss: () -> Unit,
    onCopy: () -> Unit,
    onTogglePin: (() -> Unit)?,
    rating: String?,
    feedbackBusy: Boolean,
    onFeedback: ((String) -> Unit)?,
    onSaveToSpace: () -> Unit,
    onSaveToMemory: (() -> Unit)? = null,
    onCreateTask: (() -> Unit)? = null,
    onForward: () -> Unit,
    onSelect: (() -> Unit)?,
    onDelete: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    DuaSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.gutter, vertical = spacing.md)
                .windowInsetsPadding(WindowInsets.navigationBars),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            Text(
                text = remember(msg.text) { chatPreviewText(msg.text) },
                style = DuaGenAITextStyles.meta,
                color = scheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = spacing.xs),
            )
            MessageActionRow(
                icon = Icons.Outlined.ContentCopy,
                label = stringResource(R.string.chat_action_copy),
                onClick = onCopy,
            )
            if (onFeedback != null) {
                MessageActionRow(
                    icon = if (rating == "up") Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                    label = stringResource(R.string.chat_feedback_up_cd),
                    tint = if (rating == "up") teamilyPalette().accentText else scheme.onSurface,
                    enabled = !feedbackBusy,
                    onClick = { onFeedback("up") },
                )
                MessageActionRow(
                    icon = if (rating == "down") Icons.Filled.ThumbDown else Icons.Outlined.ThumbDown,
                    label = stringResource(R.string.chat_feedback_down_cd),
                    tint = if (rating == "down") scheme.error else scheme.onSurface,
                    enabled = !feedbackBusy,
                    onClick = { onFeedback("down") },
                )
            }
            if (onTogglePin != null) {
                MessageActionRow(
                    icon = Icons.Outlined.PushPin,
                    label = stringResource(if (isPinned) R.string.chat_action_unpin else R.string.chat_action_pin),
                    enabled = !pinBusy,
                    onClick = onTogglePin,
                )
            }
            MessageActionRow(
                icon = Icons.Outlined.BookmarkBorder,
                label = stringResource(R.string.chat_action_save_space),
                onClick = onSaveToSpace,
            )
            if (onSaveToMemory != null) {
                MessageActionRow(
                    icon = Icons.Outlined.Psychology,
                    label = stringResource(R.string.chat_action_save_memory),
                    onClick = onSaveToMemory,
                )
            }
            if (onCreateTask != null) {
                MessageActionRow(
                    icon = Icons.Outlined.AddTask,
                    label = stringResource(R.string.chat_action_create_task),
                    onClick = onCreateTask,
                )
            }
            MessageActionRow(
                icon = DuaIcons.Send,
                label = stringResource(R.string.chat_action_forward),
                onClick = onForward,
            )
            if (onSelect != null) {
                MessageActionRow(
                    icon = Icons.Outlined.CheckCircle,
                    label = stringResource(R.string.chat_action_select),
                    onClick = onSelect,
                )
            }
            MessageActionRow(
                icon = Icons.Outlined.Delete,
                label = stringResource(R.string.chat_action_delete),
                tint = scheme.error,
                onClick = onDelete,
            )
        }
    }
}

@Composable
private fun MessageActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = TeamilyShapes.card,
        color = Color.Transparent,
        modifier = Modifier.fillMaxWidth().minTouchTarget(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.sm, vertical = spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            Text(text = label, style = DuaGenAITextStyles.rowTitle, color = tint)
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun PinnedMessagesSheet(
    pinned: List<SavedMessage>,
    onDismiss: () -> Unit,
    onJump: (SavedMessage) -> Unit,
    onUnpin: (SavedMessage) -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    DuaSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.gutter, vertical = spacing.md)
                .windowInsetsPadding(WindowInsets.navigationBars),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Text(
                text = stringResource(R.string.chat_pinned_sheet_title),
                style = DuaGenAITextStyles.cardTitle,
                color = scheme.onSurface,
            )
            pinned.forEach { msg ->
                Surface(
                    onClick = { onJump(msg) },
                    shape = TeamilyShapes.card,
                    color = scheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, scheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth().minTouchTarget(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = spacing.md, vertical = spacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = msg.text.replace('\n', ' ').trim(),
                            style = DuaGenAITextStyles.snippet,
                            color = scheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        DuaTextButton(onClick = { onUnpin(msg) }, modifier = Modifier.minTouchTarget()) {
                            Text(stringResource(R.string.chat_action_unpin))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun ForwardTargetsSheet(
    targets: List<ai.duagenai.design.core.model.ConversationItem>,
    canChooseMode: Boolean = false,
    onDismiss: () -> Unit,
    onPick: (ai.duagenai.design.core.model.ConversationItem, Boolean) -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    var combine by remember { mutableStateOf(true) }
    DuaSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.gutter, vertical = spacing.md)
                .windowInsetsPadding(WindowInsets.navigationBars),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Text(
                text = stringResource(R.string.chat_forward_title),
                style = DuaGenAITextStyles.cardTitle,
                color = scheme.onSurface,
            )
            if (canChooseMode) {
                DuaSegmentedControl(
                    segments = listOf(
                        DuaSegment(label = stringResource(R.string.chat_forward_mode_combine)),
                        DuaSegment(label = stringResource(R.string.chat_forward_mode_one_by_one)),
                    ),
                    selectedIndex = if (combine) 0 else 1,
                    onSelect = { combine = it == 0 },
                    role = androidx.compose.ui.semantics.Role.RadioButton,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (targets.isEmpty()) {
                Text(
                    text = stringResource(R.string.chat_forward_empty),
                    style = DuaGenAITextStyles.meta,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = spacing.md),
                )
            } else {
                targets.take(20).forEach { target ->
                    Surface(
                        onClick = { onPick(target, combine) },
                        shape = TeamilyShapes.card,
                        color = scheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, scheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth().minTouchTarget(),
                    ) {
                        Text(
                            text = shownChatTitle(target),
                            style = DuaGenAITextStyles.rowTitle,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.md),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun MemoryPickerSheet(
    memories: List<MemoryItem>,
    attachedIds: Set<String>,
    onToggleMemory: (MemoryItem, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    var query by remember { mutableStateOf("") }
    val filtered = remember(memories, query) {
        val needle = query.trim()
        if (needle.isEmpty()) memories
        else memories.filter {
            it.title.contains(needle, ignoreCase = true) ||
                it.summary.contains(needle, ignoreCase = true) ||
                it.topic.contains(needle, ignoreCase = true)
        }
    }
    DuaSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.gutter, vertical = spacing.md)
                .windowInsetsPadding(WindowInsets.navigationBars),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Text(
                text = stringResource(R.string.chat_attach_memory_title),
                style = DuaGenAITextStyles.cardTitle,
                color = scheme.onSurface,
            )
            DuaSearchField(
                query = query,
                onQueryChange = { query = it },
                placeholder = stringResource(R.string.chat_attach_memory_search),
                modifier = Modifier.fillMaxWidth(),
            )
            if (filtered.isEmpty()) {
                Text(
                    text = stringResource(R.string.chat_attach_memory_empty),
                    style = DuaGenAITextStyles.meta,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = spacing.md),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    items(filtered, key = { it.id }) { memory ->
                        val attached = memory.id in attachedIds
                        Surface(
                            onClick = { onToggleMemory(memory, attached) },
                            shape = TeamilyShapes.card,
                            color = if (attached) scheme.primaryContainer else scheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, if (attached) scheme.primary else scheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth().minTouchTarget().testTag("attach_memory_${memory.id}"),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = spacing.md, vertical = spacing.sm),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = memory.title,
                                        style = DuaGenAITextStyles.rowTitle,
                                        color = scheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val preview = memory.summary.ifBlank { memory.body }
                                    if (preview.isNotBlank()) {
                                        Text(
                                            text = preview,
                                            style = DuaGenAITextStyles.meta,
                                            color = scheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                if (attached) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = teamilyPalette().accentText,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
