package ai.duagenai.design.screens

import ai.duagenai.design.core.ui.DuaChip
import ai.duagenai.design.core.ui.DuaDivider
import ai.duagenai.design.core.ui.DuaSegment
import ai.duagenai.design.core.ui.DuaSegmentedControl
import ai.duagenai.design.data.MemoryItem
import ai.duagenai.design.data.SpaceSavedEvent
import ai.duagenai.design.core.ui.DuaSearchField
import ai.duagenai.design.core.ui.DuaSheet
import ai.duagenai.design.core.ui.DuaTextField
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.gestures.scrollBy
import ai.duagenai.design.data.AgentSuggestion
import ai.duagenai.design.data.ChatDataSource
import ai.duagenai.design.data.ChatTranscriptStore
import ai.duagenai.design.data.ConversationsDataSource
import ai.duagenai.design.data.PendingAgentApproval
import ai.duagenai.design.data.RemoteChatDataSource
import ai.duagenai.design.data.RemoteConversationsDataSource
import ai.duagenai.design.data.SkillItem
import ai.duagenai.design.data.SkillsRepository
import ai.duagenai.design.data.TokenStore
import ai.duagenai.design.data.isOfficialAgentId

import ai.duagenai.design.core.ui.DuaMark
import ai.duagenai.design.core.designsystem.DemoBadge
import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.os.Parcel
import android.os.Parcelable
import android.provider.OpenableColumns
import android.util.Base64
import java.io.ByteArrayOutputStream
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardDoubleArrowDown
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import ai.duagenai.design.feature.voice.AudioNotePlayer
import ai.duagenai.design.feature.voice.AudioNoteRecorder
import androidx.compose.runtime.DisposableEffect
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Cameraswitch
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.ClosedCaptionDisabled
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MicOff
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.VideocamOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import ai.duagenai.design.R
import ai.duagenai.design.data.ChatFilePayload
import ai.duagenai.design.feature.chat.ChatAttachment
import ai.duagenai.design.feature.chat.ChatModes
import ai.duagenai.design.feature.chat.ChatThinkingLevels
import ai.duagenai.design.feature.chat.ChatRoute
import ai.duagenai.design.feature.chat.ChatUiState
import ai.duagenai.design.feature.chat.PlanCardPhase
import ai.duagenai.design.feature.chat.PlanCardUi
import ai.duagenai.design.feature.chat.visiblePlanSteps
import ai.duagenai.design.feature.chat.agentMentionDraft
import ai.duagenai.design.feature.chat.agentMentionTag
import ai.duagenai.design.feature.chat.applyAgentMention
import ai.duagenai.design.feature.chat.mentionQueryAt
import ai.duagenai.design.data.AgentItem
import androidx.compose.ui.text.TextRange
import ai.duagenai.design.feature.chat.liveCardText
import ai.duagenai.design.feature.voice.VoiceLiveCameraFacing
import ai.duagenai.design.feature.voice.VoiceLivePhase
import ai.duagenai.design.feature.voice.VoiceLiveUiState
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.TeamilySansFontFamily
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.rememberReduceMotion
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.ui.AgentModeOption
import ai.duagenai.design.core.ui.ChatBar
import ai.duagenai.design.core.ui.ComposerAgentModeSheet
import ai.duagenai.design.core.ui.ComposerMcpSheet
import ai.duagenai.design.core.ui.ComposerPlusSheet
import ai.duagenai.design.core.ui.ComposerSheet
import ai.duagenai.design.core.ui.ComposerSkillsSheet
import ai.duagenai.design.core.ui.UrlOpener
import ai.duagenai.design.core.ui.minTouchTarget
import ai.duagenai.design.core.ui.rememberUrlOpener
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.DuaIconButton
import androidx.compose.ui.draw.scale
import androidx.compose.material3.LocalContentColor
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.model.DuaTaskState
import ai.duagenai.design.feature.search.ui.matches
import ai.duagenai.design.core.ui.QuickSkillsSheet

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
 * It is one of Home's `ChatRow.chatId` values: both screens turn it into a cube
 * with `CubeCatalog.forEntity`, so the row's avatar and this thread's avatar are
 * the same value by construction rather than by agreement.
 *
 * It is used ONLY by the previews. [ChatScreen] has no default `chatId` on
 * purpose — a default would let a caller open "some chat" and silently show the
 * wrong conversation's cube, which is exactly the bug this wiring removes.
 */
const val SAMPLE_CHAT_ID = "chat_webpage_developer"

/**
 * Dua AI's local conversation id.
 *
 * The hero card and the pinned "Dua AI" row on Agent home open this thread. A
 * signed-in send posts `mode: "agent"` and `stream: true` to the engine, with
 * the enabled skill ids. It is a stable id, so `CubeCatalog.forEntity` gives
 * the thread a cube the same way it gives every other thread one.
 */
const val AGENT_CHAT_ID = "chat_agent"

/**
 * True for the single official Dua AI agent thread — whether opened from
 * Home's local route ([AGENT_CHAT_ID]) or from backend agent id `"dua-ai"`.
 */
fun isOfficialAgentThread(chatId: String): Boolean =
    chatId == AGENT_CHAT_ID || isOfficialAgentId(chatId)

/** The title Agent's thread shows in its preview top bar. */
const val AGENT_CHAT_TITLE = DUA_AI_TITLE

sealed interface Message {
    val text: String
    val time: String
    data class Agent(override val text: String, override val time: String) : Message
    data class User(override val text: String, override val time: String) : Message
}

/**
 * One message as the thread STORES it.
 *
 * The seed threads below are `Message` (a sealed type, pleasant to author); the
 * live list is a flat [SavedMessage] because it has to survive
 * `rememberSaveable`, which needs a single Bundle-storable shape rather than a
 * sealed hierarchy. [Message.toSaved] is the one-way bridge, so the seed and the
 * live list can never disagree about what a message is.
 *
 * It is `Parcelable` by hand rather than with `@Parcelize` so the file does not
 * depend on the kotlin-parcelize plugin being applied in the consuming module.
 *
 * [thinking] is Dua AI's streamed thought summary for this reply, shown in the
 * collapsed Thought card. It lives only while the app runs: it is not written
 * to the Parcel and the server does not store it.
 */
data class SavedMessage(
    val who: String,
    val text: String,
    val time: String,
    val agentId: String? = null,
    val agentName: String? = null,
    val thinking: String = "",
    val serverId: String? = null,
    val audioPath: String? = null,
    val pinned: Boolean = false,
    val localId: String = java.util.UUID.randomUUID().toString(),
) : Parcelable {
    override fun describeContents(): Int = 0

    override fun writeToParcel(dest: Parcel, flags: Int) {
        dest.writeString(who)
        dest.writeString(text)
        dest.writeString(time)
        dest.writeString(agentId)
        dest.writeString(agentName)
        dest.writeString(serverId)
        dest.writeString(audioPath)
        dest.writeInt(if (pinned) 1 else 0)
        dest.writeString(localId)
    }

    companion object {
        const val AGENT = "agent"
        const val USER = "user"

        @JvmField
        val CREATOR: Parcelable.Creator<SavedMessage> =
            object : Parcelable.Creator<SavedMessage> {
                override fun createFromParcel(source: Parcel): SavedMessage = SavedMessage(
                    who = source.readString().orEmpty(),
                    text = source.readString().orEmpty(),
                    time = source.readString().orEmpty(),
                    agentId = source.readString(),
                    agentName = source.readString(),
                    serverId = source.readString(),
                    audioPath = source.readString(),
                    pinned = source.readInt() == 1,
                    localId = source.readString() ?: java.util.UUID.randomUUID().toString(),
                )

                override fun newArray(size: Int): Array<SavedMessage?> = arrayOfNulls(size)
            }
    }
}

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


/** The clock label a freshly sent message carries, e.g. "9:41 AM". */
internal fun nowLabel(): String =
    java.text.SimpleDateFormat("h:mm a", java.util.Locale.US).format(java.util.Date())

/** Larger than any thread, so a scroll by it always lands on the end. */
private const val SCROLL_TO_END_PX = 1_000_000f

/**
 * Lightweight chat markdown so an agent reply does not show raw `* **Heading:**`.
 *
 * `**bold**` becomes bold, `` `code` `` becomes monospace, and a line that
 * starts with `* ` or `- ` becomes a `• ` bullet. Anything else is left as text.
 *
 * With [onOpenLink], `[label](https://…)` and bare `https://…` become tappable
 * links. Only https urls do ([UrlOpener.isWebUrl]); any other scheme stays the
 * literal text the server sent.
 */
internal fun formatChatMarkdown(
    raw: String,
    linkColor: Color = Color.Unspecified,
    onOpenLink: ((String) -> Unit)? = null,
): AnnotatedString {
    val normalized = raw.lineSequence().joinToString("\n") { line ->
        val lead = line.takeWhile { it == ' ' || it == '\t' }
        val body = line.substring(lead.length)
        when {
            body.startsWith("* ") -> lead + "• " + body.removePrefix("* ")
            body.startsWith("- ") -> lead + "• " + body.removePrefix("- ")
            else -> line
        }
    }
    return buildAnnotatedString { appendChatInline(normalized, linkColor, onOpenLink) }
}

private fun AnnotatedString.Builder.appendChatInline(
    text: String,
    linkColor: Color,
    onOpenLink: ((String) -> Unit)?,
) {
    fun link(label: String, url: String) {
        val styles = TextLinkStyles(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline))
        withLink(LinkAnnotation.Clickable(url, styles) { onOpenLink?.invoke(url) }) { append(label) }
    }
    var index = 0
    while (index < text.length) {
        if (text.startsWith("**", index)) {
            val end = text.indexOf("**", startIndex = index + 2)
            if (end != -1) {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                    appendChatInline(text.substring(index + 2, end), linkColor, onOpenLink)
                }
                index = end + 2
                continue
            }
        }
        if (text[index] == '`') {
            val end = text.indexOf('`', startIndex = index + 1)
            if (end != -1) {
                withStyle(SpanStyle(fontFamily = FontFamily.Monospace)) {
                    append(text.substring(index + 1, end))
                }
                index = end + 1
                continue
            }
        }
        if (onOpenLink != null && text[index] == '[') {
            val match = MARKDOWN_LINK.find(text, index)?.takeIf { it.range.first == index }
            if (match != null && UrlOpener.isWebUrl(match.groupValues[2])) {
                link(match.groupValues[1], match.groupValues[2])
                index = match.range.last + 1
                continue
            }
        }
        if (onOpenLink != null && text.startsWith("https://", index)) {
            var end = index
            while (end < text.length && !text[end].isWhitespace() && text[end] !in "<>\"`*|[]") end++
            var url = text.substring(index, end).trimEnd('.', ',', ';', ':', '!', '?', '\'')
            // "(see https://a.b/c)": the closing bracket belongs to the sentence.
            while (url.endsWith(')') && url.count { it == ')' } > url.count { it == '(' }) {
                url = url.dropLast(1).trimEnd('.', ',', ';', ':', '!', '?', '\'')
            }
            if (UrlOpener.isWebUrl(url)) {
                link(url, url)
                index += url.length
                continue
            }
        }
        append(text[index])
        index++
    }
}

/** One block of an agent reply. [Text] keeps its raw lines for [formatChatMarkdown]. */
internal sealed interface ChatBlock {
    data class Text(val raw: String) : ChatBlock
    data class Heading(val level: Int, val raw: String) : ChatBlock
    data class Code(val text: String) : ChatBlock
    data class Table(val header: List<String>, val rows: List<List<String>>) : ChatBlock
    data object Rule : ChatBlock
}

private val MARKDOWN_LINK = Regex("""\[([^\[\]\n]+)]\(([^()\s]*(?:\([^()\s]*\)[^()\s]*)*)\)""")
private val MARKDOWN_HEADING = Regex("""^ {0,3}(#{1,6})\s+(.+?)(?:\s+#+)?\s*$""")
private val MARKDOWN_FENCE = Regex("""^\s*(`{3,}|~{3,})([^`]*)$""")
private val MARKDOWN_RULE = Regex("""^ {0,3}(-{3,}|\*{3,}|_{3,})\s*$""")
private val MARKDOWN_TABLE_CELL = Regex("""^:?-+:?$""")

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

/** An agent reply drawn block by block; code and tables scroll sideways on their own. */
@Composable
internal fun ChatMarkdown(raw: String, modifier: Modifier = Modifier, urlOpener: UrlOpener = rememberUrlOpener()) {
    val spacing = LocalDuaGenAISpacing.current
    val linkColor = teamilyPalette().accentText
    val ink = MaterialTheme.colorScheme.onSurface
    val body = DuaGenAITextStyles.chatBody
    val blocks = remember(raw) { parseChatBlocks(raw) }
    fun inline(text: String) = formatChatMarkdown(text, linkColor) { urlOpener.open(it) }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
        blocks.forEach { block ->
            when (block) {
                is ChatBlock.Text -> Text(
                    text = remember(block, linkColor, urlOpener) { inline(block.raw) },
                    style = body,
                    color = ink,
                )
                is ChatBlock.Heading -> Text(
                    text = remember(block, linkColor, urlOpener) { inline(block.raw) },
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
                        style = body.copy(fontFamily = FontFamily.Monospace),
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
    mcpEnabled: Boolean = true,
    onToggleMcp: ((Boolean) -> Unit)? = null,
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
        mcpEnabled = mcpEnabled,
        onToggleMcp = onToggleMcp,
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
    onApproveAction: (String) -> Unit = {},
    onRejectAction: (String) -> Unit = {},
    onAddContextChip: (String) -> Unit = {},
    /** "Save to Memory?" card: Save and Not now for one proposed fact. */
    onSaveMemoryFact: (String) -> Unit = {},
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
    mcpEnabled: Boolean = true,
    onToggleMcp: (Boolean) -> Unit = {},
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
    onOpenSkillLibrary: (() -> Unit)? = null,
    highlightText: String? = null,
    onLoadTaskHistory: () -> Unit = {},
    onStartNewTask: (String) -> Unit = {},
    onStartPlan: (String) -> Unit = {},
    onCancelPlan: (String) -> Unit = {},
    onOpenTasks: (() -> Unit)? = null,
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
    val chatTitle = uiState.chatTitle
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
    val skills = enabledSkillIds
    val toggleSkill = onToggleSkill
    val mcp = mcpEnabled
    val toggleMcp = onToggleMcp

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
    val voiceNoteRecorder = remember(context) { AudioNoteRecorder(context.cacheDir) }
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

    val dictatePrompt = stringResource(R.string.voice_dictate_prompt)
    val dictateUnavailable = stringResource(R.string.voice_dictate_unavailable)
    val dictateLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                val existing = draftState.text.toString()
                val merged = if (existing.isBlank()) spoken else "$existing $spoken"
                draftState.edit { replace(0, length, merged) }
            }
        }
    }
    val handleDictate: () -> Unit = {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, dictatePrompt)
        }
        try {
            dictateLauncher.launch(intent)
        } catch (_: ActivityNotFoundException) {
            onShowSnackbar(dictateUnavailable)
        } catch (_: Exception) {
            onShowSnackbar(dictateUnavailable)
        }
    }

    // The list is the conversation plus pending approvals, error, and active typing/progress row.
    val rows = messages.size +
        pendingApprovals.size +
        uiState.pendingMemoryFacts.size +
        (if (uiState.spaceSaves.isNotEmpty()) 1 else 0) +
        (if (uiState.agentSuggestion != null && !agentTyping) 1 else 0) +
        (if (showError) 1 else 0) +
        (if (agentTyping) 1 else 0)

    // Keep the newest message in view, but only while the reader is already at
    // the bottom. Keyed on the row count so it fires when a message is added
    // (and when the typing row or the error bubble appears). A person who
    // scrolled up stays there until they send, retry, regenerate, or tap the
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
    LaunchedEffect(rows, errorText) {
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

    // The chat page: the plain M3 background. The
    // header band uses the same colour so messages scroll behind an opaque
    // header instead of through the title.
    val palette = teamilyPalette()
    val canvas = MaterialTheme.colorScheme.background
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        modifier = modifier
            .nestedScroll(scrollBehavior.nestedScrollConnection)
            .background(canvas),
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            // Every thread (Dua AI, agents, people, groups) uses the same
            // ChatTopBar: Back, name pill, More. Only the name changes. The
            // band is opaque so the list cannot show through the pill.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(canvas),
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
        },
        // The composer card. The page's own glow sits behind it, so the bar
        // draws no gradient of its own.
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(
                        WindowInsets.navigationBars.union(WindowInsets.ime),
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (isOfficialAgent) {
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
                ChatBar(
                    state = draftState,
                    hasMessages = messages.isNotEmpty(),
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
                        skillsRepository != null && onOpenSkillLibrary != null &&
                        (isOfficialAgent || onOpenAgentProfile != null)
                    ) {
                        { sheet = ComposerSheet.QuickSkills }
                    } else {
                        null
                    },
                    // Dua AI picks Auto / Instant / Agentic (sent as
                    // `agentMode`); other threads and Emoji have no feature
                    // behind them yet and say so on tap (owner's choice).
                    onAgentModeClick = if (isOfficialAgent) {
                        { sheet = ComposerSheet.AgentMode }
                    } else {
                        showComingSoon
                    },
                    agentModeLabel = agentModeOptions
                        .firstOrNull { it.id == uiState.selectedMode }?.label,
                    onEmojiClick = showComingSoon,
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
                    // Dua Warm composer is for Dua AI only.
                    warm = isOfficialAgent,
                    modifier = Modifier.padding(
                        top = spacing.xs,
                        bottom = spacing.smd,
                    ),
                )
            }
        },
    ) { inner ->
        // Padding is outside the list, then the list is clipped to that box.
        // Avatars and bubbles therefore stop at the header and cannot draw
        // behind the floating more button.
        Box(
            modifier = Modifier
                .padding(inner)
                .fillMaxSize(),
        ) {
            LazyColumn(
                state = listState,
                cacheWindow = cacheWindow,
                modifier = Modifier
                    .clipToBounds()
                    .fillMaxSize(),
                // 10dp side inset: agent avatars sit 10dp from the left edge and
                // user bubbles 10dp from the right.
                contentPadding = PaddingValues(
                    horizontal = spacing.md,
                    vertical = spacing.md,
                ),
                verticalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                if (messages.isEmpty() && pendingApprovals.isEmpty() && uiState.planCards.isEmpty() && !agentTyping) {
                    // An honest empty thread: no scripted opener, just a hint that
                    // points at the composer. Centered in the main area.
                    item(key = "chat_empty") {
                        Column(
                            modifier = Modifier
                                .fillParentMaxSize()
                                .padding(horizontal = spacing.lg, vertical = spacing.md),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.chat_empty_title),
                                style = DuaGenAITextStyles.rowTitle,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(Modifier.height(spacing.xs))
                            Text(
                                text = stringResource(R.string.chat_empty_body),
                                style = DuaGenAITextStyles.snippet,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(24.dp))
                            ChatStarterChips(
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
                                previous.agentName == msg.agentName
                            val msgId = msg.serverId
                            AgentBubble(
                                msg,
                                chatTitle,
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
                    item(key = "space_saves") { SpaceSavedChips(saves = uiState.spaceSaves) }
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
                            onRetry = if (retryText.isNotEmpty()) {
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
                    val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: return@derivedStateOf false
                    info.totalItemsCount - 1 - lastVisible >= 2
                }
            }
            if (showScrollDown && rows > 0) {
                ScrollToBottomButton(
                    onClick = {
                        followBottom = true
                        attachmentScope.launch { listState.animateScrollToItem(rows - 1) }
                    },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = spacing.lg - spacing.xxs, bottom = spacing.smd),
                )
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
                onBrowseAll = {
                    sheet = ComposerSheet.None
                    onOpenSkillLibrary?.invoke()
                },
                onDismiss = { sheet = ComposerSheet.None },
            )
        }
        ComposerSheet.Mcp -> ComposerMcpSheet(
            connectors = uiState.connectors.orEmpty(),
            mcpEnabled = mcp,
            onToggleMcp = toggleMcp,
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
            onSaveToSpace = {
                onSaveMessagesToSpace(listOf(sheetTarget), savedToSpaceMsg, saveSpaceFailedMsg)
                actionMessage = null
            },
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
 * The typing indicator — expressive floating pill with M3 1.5 wavy progress indicator
 * and a subtle thinking status label.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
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
        DuaMark(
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
        Surface(
            shape = DuaGenAITheme.shapes.agentBubble,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .widthIn(max = 296.dp)
                .semantics {
                    contentDescription = typingCd
                    liveRegion = LiveRegionMode.Polite
                },
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LinearWavyProgressIndicator(
                    modifier = Modifier
                        .width(44.dp)
                        .height(10.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                )
                Text(
                    text = displayLabel,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Medium,
                    ),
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
 * Dua AI's thought summary (the `thinking` stream events), ported from the
 * zip's `ThoughtAccordionCard`: open while Dua AI is thinking, closed once the
 * answer starts, and a tap opens or closes it. The body renders through
 * [ChatMarkdown], like the answer.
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
            .widthIn(max = 296.dp)
            .fillMaxWidth()
            .clip(TeamilyShapes.lg)
            .clickable(role = Role.Button) {
                userToggled = true
                expanded = !expanded
            }
            .testTag("chat_thought_card"),
        shape = TeamilyShapes.lg,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            1.dp,
            if (isThinkingActive) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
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
                        imageVector = Icons.Outlined.Psychology,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(
                            if (isThinkingActive) R.string.chat_thinking else R.string.chat_thought_process,
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    SelectionContainer {
                        ChatMarkdown(
                            raw = thought.trim(),
                            modifier = Modifier
                                .padding(14.dp)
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
        DuaMark(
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
                    TextButton(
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
                                    style = DuaGenAITextStyles.chatBody.copy(fontFamily = FontFamily.Monospace),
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
 * A failed live turn: a soft error bubble and, when the prompt can be sent
 * again, one Retry control. The hit area stays at least 48dp.
 */
@Composable
private fun ChatErrorBubble(
    message: String,
    chatTitle: String,
    onRetry: (() -> Unit)?,
) {
    val spacing = LocalDuaGenAISpacing.current
    Row(verticalAlignment = Alignment.Top) {
        DuaMark(
            size = AGENT_AVATAR_SIZE,
            contentDescription = stringResource(R.string.chat_bubble_cd, chatTitle),
        )
        Spacer(Modifier.width(spacing.smd))
        Surface(
            shape = DuaGenAITheme.shapes.agentBubble,
            color = MaterialTheme.colorScheme.errorContainer,
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
            modifier = Modifier
                .widthIn(max = 300.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text(
                    text = message,
                    style = DuaGenAITextStyles.chatBody,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
                if (onRetry != null) {
                    TextButton(
                        onClick = onRetry,
                        modifier = Modifier
                            .minTouchTarget()
                            .heightIn(min = 48.dp),
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        ),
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
 * An agent message, following the approved Chat design: a 32dp avatar
 * and the agent's name on top, the message in an outlined surface card under the
 * name. Consecutive messages from the same agent drop the avatar and name
 * ([showHeader] false) and keep the card on the same left edge.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AgentBubble(
    msg: SavedMessage,
    chatTitle: String,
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
) {
    val spacing = LocalDuaGenAISpacing.current
    val effectiveTitle = msg.agentName?.takeIf { it.isNotBlank() } ?: chatTitle
    val rowClickModifier = if (onRowClick != null || onMoreClick != null) {
        Modifier.combinedClickable(
            onClick = { onRowClick?.invoke() },
            onLongClick = { onMoreClick?.invoke() },
        )
    } else Modifier
    Row(
        modifier = rowClickModifier,
        verticalAlignment = Alignment.Top,
    ) {
        if (showHeader) {
            DuaMark(
                size = AGENT_AVATAR_SIZE,
                contentDescription = stringResource(R.string.chat_bubble_cd, effectiveTitle),
            )
        } else {
            Spacer(Modifier.width(AGENT_AVATAR_SIZE))
        }
        Spacer(Modifier.width(spacing.smd))
        Column {
            if (showHeader) {
                Text(
                    text = effectiveTitle,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = spacing.xxs),
                )
                Spacer(Modifier.height(spacing.sm))
            }
            // Dua AI's own reply keeps its thought summary, closed.
            if (msg.agentId == null && msg.thinking.isNotBlank()) {
                ThoughtCard(thought = msg.thinking, isThinkingActive = false)
                Spacer(Modifier.height(spacing.sm))
            }
            Surface(
                shape = DuaGenAITheme.shapes.agentBubble,
                color = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = when {
                    selected || searchHighlighted -> BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                    else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                },
                modifier = Modifier
                    .widthIn(max = 296.dp)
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
                        modifier = Modifier.padding(horizontal = spacing.s12, vertical = spacing.md),
                    )
                }
            }
            if ((onFeedback != null || onRegenerate != null || onMoreClick != null) && msg.text.isNotBlank()) {
                MessageFeedbackBar(
                    rating = feedbackRating,
                    busy = feedbackBusy,
                    pinned = msg.pinned,
                    onFeedback = if (msg.text != AGENT_REPLY) onFeedback else null,
                    onRegenerate = onRegenerate,
                    onMoreClick = onMoreClick,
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

@Composable
private fun MessageFeedbackBar(
    rating: String?,
    busy: Boolean,
    pinned: Boolean = false,
    onFeedback: ((String) -> Unit)?,
    onRegenerate: (() -> Unit)?,
    onMoreClick: (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        if (onFeedback != null) {
            IconButton(
                onClick = { onFeedback("up") },
                enabled = !busy,
                modifier = Modifier.minTouchTarget().testTag("chat_feedback_up"),
            ) {
                Icon(
                    imageVector = if (rating == "up") Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                    contentDescription = stringResource(R.string.chat_feedback_up_cd),
                    tint = if (rating == "up") scheme.primary else scheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
            IconButton(
                onClick = { onFeedback("down") },
                enabled = !busy,
                modifier = Modifier.minTouchTarget().testTag("chat_feedback_down"),
            ) {
                Icon(
                    imageVector = if (rating == "down") Icons.Filled.ThumbDown else Icons.Outlined.ThumbDown,
                    contentDescription = stringResource(R.string.chat_feedback_down_cd),
                    tint = if (rating == "down") scheme.error else scheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        if (onRegenerate != null) {
            IconButton(
                onClick = onRegenerate,
                enabled = !busy,
                modifier = Modifier.minTouchTarget().testTag("chat_feedback_regenerate"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = stringResource(R.string.chat_feedback_regen_cd),
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        if (pinned) {
            Icon(
                imageVector = Icons.Outlined.PushPin,
                contentDescription = stringResource(R.string.chat_action_pin),
                tint = scheme.primary,
                modifier = Modifier.padding(horizontal = 4.dp).size(16.dp),
            )
        }
        if (onMoreClick != null) {
            IconButton(
                onClick = onMoreClick,
                modifier = Modifier.minTouchTarget().testTag("chat_message_more"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.MoreVert,
                    contentDescription = stringResource(R.string.chat_message_more_cd),
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

/**
 * A user message: a primaryContainer 18dp pill on
 * the right, the text and a small sent tick inside it.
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
                    tint = if (msg.pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Surface(
            shape = TeamilyShapes.userBubble,
            color = MaterialTheme.colorScheme.primaryContainer,
            border = if (selected || searchHighlighted) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
            modifier = Modifier
                .widthIn(max = 296.dp)
                .then(
                    if (isLatest) Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    else Modifier,
                ),
        ) {
            Column(
                modifier = Modifier.padding(
                    start = spacing.s12,
                    end = spacing.smd,
                    top = spacing.smd,
                    bottom = spacing.smd,
                ),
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
                            TextButton(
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
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = msg.text,
                        style = DuaGenAITextStyles.chatBody,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(spacing.xs))
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        // Decorative: every saved user message is a sent one.
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                        modifier = Modifier
                            .padding(bottom = spacing.xxs)
                            .size(14.dp),
                    )
                }
                if (!audioTranscript.isNullOrBlank() && !msg.text.contains(audioTranscript)) {
                    Text(
                        text = audioTranscript,
                        style = DuaGenAITextStyles.meta,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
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
                    imageVector = Icons.Filled.Close,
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
                style = DuaGenAITextStyles.rowTitle,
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
private val AGENT_AVATAR_SIZE = 32.dp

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
                style = DuaGenAITextStyles.meta,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
            )
            DuaIconButton(onClick = onPrev, contentDescription = stringResource(R.string.chat_search_prev_cd)) {
                Icon(Icons.Outlined.KeyboardArrowUp, contentDescription = null, modifier = Modifier.size(20.dp))
            }
            DuaIconButton(onClick = onNext, contentDescription = stringResource(R.string.chat_search_next_cd)) {
                Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(20.dp))
            }
        }
        DuaIconButton(onClick = onClose, contentDescription = stringResource(R.string.chat_search_close_cd)) {
            Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(20.dp))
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
                TextButton(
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
 * Three airy floating starter suggestion chips for empty chat threads.
 */
@Composable
private fun ChatStarterChips(
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val starters = listOf(
        stringResource(R.string.chat_starter_plan_day) to Icons.Outlined.CalendarToday,
        stringResource(R.string.chat_starter_draft_reply) to Icons.Outlined.EditNote,
        stringResource(R.string.chat_starter_brainstorm) to Icons.Outlined.Lightbulb,
    )
    val isDark = DuaGenAITheme.isDark
    val chipColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val chipBorder = if (isDark) {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    } else {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    }
    Column(
        modifier = modifier
            .widthIn(max = 320.dp)
            .fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        starters.forEach { (text, icon) ->
            Surface(
                onClick = { onPick(text) },
                shape = TeamilyShapes.card,
                color = chipColor,
                border = chipBorder,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Medium,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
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
                tint = MaterialTheme.colorScheme.primary,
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
 * "Saved to Artifacts" / "Saved to Memory" under Dua AI's reply: what it already
 * saved to Space in this turn (`space_artifact_saved` / `space_memory_saved`).
 * Static [DuaChip] tags, nothing to tap; Space refreshes its own list.
 */
@Composable
private fun SpaceSavedChips(saves: List<SpaceSavedEvent>, modifier: Modifier = Modifier) {
    val spacing = LocalDuaGenAISpacing.current
    FlowRow(
        modifier = modifier
            .widthIn(max = 320.dp)
            .testTag("chat_space_saved"),
        horizontalArrangement = Arrangement.spacedBy(spacing.smd),
        verticalArrangement = Arrangement.spacedBy(spacing.smd),
    ) {
        saves.forEach { saved ->
            val artifact = saved.target == SpaceSavedEvent.Target.Artifact
            val label = when {
                saved.title.isBlank() && artifact -> stringResource(R.string.chat_space_saved_artifact)
                saved.title.isBlank() -> stringResource(R.string.chat_space_saved_memory)
                artifact -> stringResource(R.string.chat_space_saved_artifact_titled, saved.title)
                else -> stringResource(R.string.chat_space_saved_memory_titled, saved.title)
            }
            // The chip's own Text is what TalkBack reads, so no extra description.
            DuaChip(label = label, icon = Icons.Outlined.CheckCircle)
        }
    }
}

/**
 * A task plan in the Dua AI chat. Ready shows the steps plus Start and Cancel.
 * Start and Cancel stay at least 48dp. At most [ai.duagenai.design.feature.chat.PLAN_CARD_STEP_LIMIT] steps.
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

/**
 * Full-screen Voice Live, on the Voice Live screen: a back button and
 * title over the plain background, the pulsing green orb, and the five
 * controls in one outlined capsule at the bottom.
 *
 * Stateless about the call: [uiState] comes from `VoiceLiveViewModel`
 * (feature/voice) through `VoiceLiveRoute`, which also owns the mic and
 * camera grants. Called without them (previews) it renders an idle call.
 */
@Composable
fun VoiceLiveScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    userName: String = "",
    uiState: VoiceLiveUiState = VoiceLiveUiState(),
    signedIn: Boolean = true,
    audioPermission: AudioPermissionState? = null,
    cameraPermissionDenied: Boolean = false,
    onMicMutedChange: (Boolean) -> Unit = {},
    onSpeakerMutedChange: (Boolean) -> Unit = {},
    onCameraToggle: () -> Unit = {},
    onSwitchCamera: () -> Unit = {},
    onStart: () -> Unit = {},
    onReconnect: () -> Unit = {},
    onOpenAppSettings: () -> Unit = {},
) {
    val micPermission = audioPermission ?: rememberAudioPermission().also {
        RequestAudioPermissionOnOpen(it)
    }

    val isMicMuted = uiState.micMuted
    val isCameraOn = uiState.cameraOn
    val isSpeakerMuted = uiState.speakerMuted
    var isCaptionsOn by remember { mutableStateOf(false) }
    val micActive = micPermission.granted && !isMicMuted
    val cameraLive = isCameraOn && uiState.phase == VoiceLivePhase.Live

    val reduceMotion = rememberReduceMotion()
    val pulseScale: Float
    val auraAlpha: Float
    if (reduceMotion) {
        pulseScale = 1f
        auraAlpha = 0.45f
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "VoiceLivePulse")
        pulseScale = infiniteTransition.animateFloat(
            initialValue = 0.88f,
            targetValue = 1.12f,
            animationSpec = infiniteRepeatable(
                animation = tween(1600, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "PulseScale",
        ).value
        auraAlpha = infiniteTransition.animateFloat(
            initialValue = 0.25f,
            targetValue = 0.65f,
            animationSpec = infiniteRepeatable(
                animation = tween(1600, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "AuraAlpha",
        ).value
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Main vertical content
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars),
        ) {
            // Top bar : the round back button and the title on the
            // left, the speaker and captions toggles on the right.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DuaIconButton(onClick = onBack, contentDescription = stringResource(R.string.back)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(20.dp))
                }
                Text(
                    text = stringResource(R.string.voice_live_title),
                    style = DuaGenAITextStyles.rowTitle.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                DuaIconButton(
                    onClick = { onSpeakerMutedChange(!isSpeakerMuted) },
                    contentDescription = stringResource(R.string.voice_live_speaker_cd),
                    selected = !isSpeakerMuted,
                ) {
                    Icon(
                        imageVector = if (isSpeakerMuted) {
                            Icons.AutoMirrored.Outlined.VolumeOff
                        } else {
                            Icons.AutoMirrored.Outlined.VolumeUp
                        },
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                }
                DuaIconButton(
                    onClick = { isCaptionsOn = !isCaptionsOn },
                    contentDescription = stringResource(R.string.voice_live_captions_cd),
                    selected = isCaptionsOn,
                ) {
                    Icon(
                        imageVector = if (isCaptionsOn) {
                            Icons.Outlined.ClosedCaption
                        } else {
                            Icons.Outlined.ClosedCaptionDisabled
                        },
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            // Active-camera indicator: shown while frames are going to Gemini,
            // with the front/back switch and the vision time guard.
            if (cameraLive) {
                VoiceLiveCameraIndicator(
                    facing = uiState.cameraFacing,
                    secondsLeft = uiState.visionSecondsLeft,
                    onSwitchCamera = onSwitchCamera,
                )
            }

            // Center Visualizer & Headline
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                // The Dua Warm voice orb: a pulsing primaryContainer halo round a
                // 112dp primary circle with five equaliser bars, calm when the
                // mic is muted or not yet allowed.
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(160.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .scale(if (micActive) pulseScale else 1f)
                            .alpha(auraAlpha)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                    )
                    Box(
                        modifier = Modifier
                            .size(112.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        val barScale = if (micActive) pulseScale else 0.65f
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            listOf(16.dp, 28.dp, 32.dp, 24.dp, 16.dp).forEachIndexed { i, h ->
                                Box(
                                    modifier = Modifier
                                        .width(4.dp)
                                        .height(h * barScale)
                                        .clip(CircleShape)
                                        .background(
                                            if (i % 2 == 0) {
                                                MaterialTheme.colorScheme.primaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onPrimary
                                            },
                                        ),
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(24.dp))

                // Headline ("Hi Fareed, what's the plan?" or default greeting)
                val headline = if (userName.isNotBlank()) {
                    stringResource(R.string.voice_live_greeting_name, userName)
                } else {
                    stringResource(R.string.voice_live_greeting)
                }

                Text(
                    text = headline,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = TeamilySansFontFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 28.sp,
                        lineHeight = 36.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )

                Spacer(Modifier.height(8.dp))

                // Status indication
                val callProblem = uiState.phase == VoiceLivePhase.Failed || uiState.limitReached
                val statusText = when {
                    !micPermission.granted -> stringResource(R.string.voice_live_mic_permission_needed)
                    !signedIn -> stringResource(R.string.voice_live_sign_in)
                    uiState.limitReached -> stringResource(R.string.voice_live_limit_reached)
                    uiState.phase == VoiceLivePhase.Failed ->
                        uiState.errorMessage ?: stringResource(R.string.voice_live_error)
                    uiState.phase == VoiceLivePhase.Connecting -> stringResource(R.string.voice_live_connecting)
                    uiState.phase == VoiceLivePhase.Ended -> stringResource(R.string.voice_live_ended)
                    uiState.phase == VoiceLivePhase.Idle -> stringResource(R.string.voice_live_ready)
                    isMicMuted -> stringResource(R.string.voice_live_paused)
                    uiState.modelSpeaking -> stringResource(R.string.voice_live_speaking)
                    else -> stringResource(R.string.voice_live_listening)
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = TeamilySansFontFamily,
                    ),
                    color = if (!micActive || callProblem) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("voice_live_status"),
                )

                // The call starts only on this tap, never on its own.
                val canStart = micPermission.granted && signedIn && uiState.phase == VoiceLivePhase.Idle
                if (canStart) {
                    Spacer(Modifier.height(16.dp))
                    DuaButton(
                        onClick = onStart,
                        modifier = Modifier
                            .minTouchTarget()
                            .testTag("voice_live_start_button"),
                    ) {
                        Text(stringResource(R.string.voice_live_start))
                    }
                }

                // 1-tap reconnect after the time guard, a goAway, a drop or a failure.
                val canReconnect = micPermission.granted && signedIn && (
                    uiState.limitReached ||
                        uiState.phase == VoiceLivePhase.Failed ||
                        uiState.phase == VoiceLivePhase.Ended
                    )
                if (canReconnect) {
                    Spacer(Modifier.height(16.dp))
                    DuaButton(
                        variant = DuaButtonVariant.Tonal,
                        onClick = onReconnect,
                        modifier = Modifier
                            .minTouchTarget()
                            .testTag("voice_live_reconnect_button"),
                    ) {
                        Text(stringResource(R.string.voice_live_reconnect))
                    }
                }

                if (cameraPermissionDenied) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.voice_live_camera_permission_needed),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center,
                    )
                    TextButton(
                        onClick = onOpenAppSettings,
                        modifier = Modifier
                            .minTouchTarget()
                            .testTag("voice_live_camera_settings_button"),
                    ) {
                        Text(stringResource(R.string.voice_live_mic_permission_settings))
                    }
                }

                if (!micPermission.granted) {
                    Spacer(Modifier.height(16.dp))
                    Surface(
                        shape = TeamilyShapes.card,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .widthIn(max = 360.dp)
                            .fillMaxWidth()
                            .testTag("voice_live_mic_permission_card"),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.voice_live_mic_permission_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                DuaButton(
                                    variant = DuaButtonVariant.Tonal,
                                    onClick = micPermission.request,
                                    modifier = Modifier
                                        .minTouchTarget()
                                        .testTag("voice_live_allow_mic_button"),
                                ) {
                                    Text(stringResource(R.string.voice_live_mic_permission_allow))
                                }
                                if (micPermission.denied) {
                                    TextButton(
                                        onClick = micPermission.openSettings,
                                        modifier = Modifier
                                            .minTouchTarget()
                                            .testTag("voice_live_mic_settings_button"),
                                    ) {
                                        Text(stringResource(R.string.voice_live_mic_permission_settings))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom control dock : one outlined surface capsule with
            // add, camera, the captions wave, mic and the red end button.
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 16.dp, vertical = 16.dp),
            ) {
                Row(
                    modifier = Modifier.padding(4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // 1. Add context
                    DuaIconButton(
                        onClick = { /* Add context action */ },
                        contentDescription = stringResource(R.string.voice_live_add_cd),
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                    }

                    // 2. Camera toggle
                    DuaIconButton(
                        onClick = onCameraToggle,
                        contentDescription = stringResource(R.string.voice_live_camera_cd),
                        selected = isCameraOn,
                    ) {
                        Icon(
                            if (isCameraOn) Icons.Outlined.Videocam else Icons.Outlined.VideocamOff,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    // 3. The speaking wave: a primaryContainer capsule whose
                    // bars breathe while the mic is live.
                    Box(
                        modifier = Modifier
                            .height(44.dp)
                            .width(88.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        val waveScale = if (micActive) pulseScale else 0.65f
                        val waveColor = if (micActive) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            listOf(12.dp, 20.dp, 15.dp).forEach { h ->
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(h * waveScale)
                                        .clip(CircleShape)
                                        .background(waveColor),
                                )
                            }
                        }
                    }

                    // 4. Mic mute / permission toggle
                    DuaIconButton(
                        onClick = {
                            if (!micPermission.granted) {
                                micPermission.request()
                            } else {
                                onMicMutedChange(!isMicMuted)
                            }
                        },
                        contentDescription = stringResource(R.string.voice_live_mic_cd),
                    ) {
                        Icon(
                            if (!micActive) Icons.Outlined.MicOff else Icons.Outlined.Mic,
                            contentDescription = null,
                            tint = if (!micActive) MaterialTheme.colorScheme.error else LocalContentColor.current,
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    // 5. End: the red circle
                    val endCd = stringResource(R.string.voice_live_end_cd)
                    Box(
                        modifier = Modifier
                            .minTouchTarget()
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.error)
                            .clickable(role = Role.Button, onClick = onBack)
                            .semantics { contentDescription = endCd },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onError,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * "Camera on" pill with the front/back switch. The dot and the label make the
 * camera's state visible at all times while frames leave the phone.
 */
@Composable
private fun VoiceLiveCameraIndicator(
    facing: VoiceLiveCameraFacing,
    secondsLeft: Int?,
    onSwitchCamera: () -> Unit,
) {
    val label = if (facing == VoiceLiveCameraFacing.Front) {
        stringResource(R.string.voice_live_camera_on_front)
    } else {
        stringResource(R.string.voice_live_camera_on_back)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .testTag("voice_live_camera_indicator"),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = TeamilyShapes.sheet,
            color = MaterialTheme.colorScheme.errorContainer,
        ) {
            Row(
                modifier = Modifier.padding(start = 14.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.error),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (secondsLeft != null) {
                        stringResource(
                            R.string.voice_live_camera_time_left,
                            label,
                            secondsLeft / 60,
                            secondsLeft % 60,
                        )
                    } else {
                        label
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
                IconButton(
                    onClick = onSwitchCamera,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("voice_live_switch_camera_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Cameraswitch,
                        contentDescription = stringResource(R.string.voice_live_switch_camera_cd),
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }
        }
    }
}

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

@Preview(name = "Voice Live — Light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun VoiceLiveLightPreview() = DuaGenAITheme(darkTheme = false) {
    VoiceLiveScreen(onBack = {}, userName = "Fareed")
}

@Preview(name = "Voice Live — Dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun VoiceLiveDarkPreview() = DuaGenAITheme(darkTheme = true) {
    VoiceLiveScreen(onBack = {}, userName = "Fareed")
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
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.chat_select_cancel_cd),
                    )
                }
                Text(
                    text = androidx.compose.ui.res.pluralStringResource(R.plurals.chat_selected_count, count, count),
                    style = DuaGenAITextStyles.rowTitle,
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
                        imageVector = Icons.AutoMirrored.Outlined.Send,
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
                tint = scheme.primary,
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
    onSaveToSpace: () -> Unit,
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
                .padding(horizontal = spacing.gutter, vertical = spacing.md)
                .windowInsetsPadding(WindowInsets.navigationBars),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            Text(
                text = msg.text.replace('\n', ' ').trim().take(80),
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
            MessageActionRow(
                icon = Icons.AutoMirrored.Outlined.Send,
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
                        TextButton(onClick = { onUnpin(msg) }, modifier = Modifier.minTouchTarget()) {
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
    targets: List<ai.duagenai.design.data.ConversationItem>,
    canChooseMode: Boolean = false,
    onDismiss: () -> Unit,
    onPick: (ai.duagenai.design.data.ConversationItem, Boolean) -> Unit,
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
                            text = target.title,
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
                                        tint = scheme.primary,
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
