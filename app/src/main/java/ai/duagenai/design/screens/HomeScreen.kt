/*
 * `Enum.entries` is still an experimental stdlib API in Kotlin 1.9.24, and this
 * file reads `HomeMode.entries` / `HomeTab.entries` to build the dock.
 * Opting in here is the narrow, honest fix: the API is stable in
 * practice and the alternative (`values()`) allocates a fresh array on every
 * recomposition.
 *
 * A `@file:` annotation must precede the `package` declaration.
 */
@file:OptIn(
    kotlin.ExperimentalStdlibApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class,
)


package ai.duagenai.design.screens

import ai.duagenai.design.core.ui.DuaSheet
import ai.duagenai.design.core.ui.DuaDivider
import java.util.TimeZone
import java.util.Locale
import java.util.Date
import java.text.SimpleDateFormat
import androidx.compose.runtime.compositionLocalOf
import ai.duagenai.design.feature.home.HomeFilter
import ai.duagenai.design.feature.home.visibleHomeConversations
import ai.duagenai.design.data.ConversationItem
import ai.duagenai.design.data.OFFICIAL_AGENT_ID
import ai.duagenai.design.data.ConversationsUiState
import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ai.duagenai.design.feature.chat.ChatAttachment
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.ui.platform.testTag
import ai.duagenai.design.core.designsystem.DemoBadge
import ai.duagenai.design.duaavatar.DuaMark
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import ai.duagenai.design.core.ui.rememberDuaHaptics
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.border
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import ai.duagenai.design.R
import androidx.annotation.StringRes
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.res.stringResource
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarHost
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.TeamilyMarks
import ai.duagenai.design.core.designsystem.TeamilyMotion
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.TeamilyStroke
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.designsystem.rememberReduceMotion
import ai.duagenai.design.core.designsystem.teamilyPressScale
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.fillMaxHeight
import ai.duagenai.design.core.designsystem.MaxContentWidth
import ai.duagenai.design.core.ui.ChatBar
import ai.duagenai.design.core.ui.ComposerPlusSheet
import ai.duagenai.design.core.ui.ComposerSheet
import ai.duagenai.design.core.ui.minTouchTarget
import ai.duagenai.design.core.ui.DuaSearchField
import ai.duagenai.design.core.ui.DuaMeAvatar
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaEmptyIcon
import ai.duagenai.design.core.ui.DuaEmptyState
import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.DuaChip
import ai.duagenai.design.core.ui.DuaAvatar
import ai.duagenai.design.core.ui.DuaCard
import ai.duagenai.design.core.ui.DuaBadgedAvatar
import ai.duagenai.design.core.ui.DuaIconButton
import ai.duagenai.design.core.ui.DuaTitlePill
import ai.duagenai.design.nav.DUA_THREAD_TITLE
import androidx.compose.material3.LocalContentColor
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Notes
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Event
import androidx.compose.ui.graphics.vector.ImageVector

/* ============================================================================
 *  Home — the two modes, per the confirmed product model
 *
 *  Dua Gen AI is one package: Dua, the official Dua AI agent, and its workspace.
 *  The Home UI has two modes:
 *
 *    DUA   = a chatbot. Simple chat, Q&A, no agent work.
 *    AGENT = multitasks, controls other agents, can create new agents.
 *
 *  That model decides what each home surface may contain, and the two
 *  references agree with it:
 *
 *    DUA MODE (reference 1) — deliberately PLAIN
 *      • top bar: circular white hamburger · Dua|Agent toggle · circular white gear
 *      • body: EMPTY. Dua is a chatbot, not an agent host, so there is no chat
 *        list, no search row, no "CHATS" header and no bottom navigation here.
 *        The reference's body is empty and so is this one — nothing is invented
 *        to fill it.
 *      • bottom: one collapsed "Message Dua AI" pill (plus · placeholder · green
 *        voice button). The agent tools (Skills, MCP Tools, the `+` sheet) are
 *        drawn only under a thread, never here.
 *      • NO agent-related entry point of any kind. Not a row, not a badge, not
 *        a tab. Dua does not manage agents.
 *
 *    AGENT MODE (agent-home-reference.jpg — the Teamily chat-list home)
 *      • top bar: 48dp circular user avatar (opens the drawer) · green app
 *        badge + bold "Dua Gen AI" · 48dp circular plus (New chat). NO
 *        Dua | Agent toggle here: the drawer's "Dua" row switches back.
 *      • search row: 48dp circular filter button + full-width "Search" pill
 *      • ONE filled hero card: Dua AI (cardHeroColor);
 *        tapping it opens the Dua AI thread
 *      • canvas rows with no card boxes: "Pinned · 1" → Dua AI ✓, a thin
 *        divider, then "Chats · N"; both section headers collapse
 *      • bottom: floating 5-tab capsule dock (Chats · Agents · Discover ·
 *        Memory · Artifacts) drawn over the list, as in the reference.
 *
 *  Everything visual comes from the kit's own tokens — the green palette, Lato,
 *  the 20dp card radius, the 4dp spacing grid. The mockups' purple (#7C3AED) and
 *  blue (#2563EB) are deliberately absent: this is Dua Gen AI, not the other
 *  product.
 *
 *  CUBES — one rule, no exceptions:
 *      A conversation's cube is a pure function of its stable `chatId`
 *      (`CubeCatalog.forEntity`), so a row keeps its cube across restarts and
 *      reorderings, and it never changes when the user picks a new avatar. The
 *      USER's saved cube (CubeStore) is a different thing entirely and appears
 *      only in the drawer footer / Profile.
 *
 *  WHERE CHATS ARE OPENED FROM
 *      Dua's home is empty. Until a real conversation exists there is nothing
 *      to list anywhere: the drawer's history and Agent home's Chats section
 *      both render the honest empty state. When conversations do exist, the
 *      drawer hands a row's `chatId` and `name` to `onOpenChat`, the nav host
 *      turns them into `chat/{chatId}`, and ChatScreen derives its cube from
 *      the SAME id with the SAME pure function.
 * ==========================================================================*/

/**
 * Which home the shared Home key draws: [Dua] is the Dua AI home (Dua tab),
 * [Agent] is the Chats home (Chats tab). There is no toggle; the dock tab sets it.
 *
 * Held by [HomeViewModel] (persisted by name), not by this screen, so a
 * configuration change does not silently reset it.
 */
enum class HomeMode(val label: String) {
    Dua("Dua"),
    Agent("Work"),
}

data class ChatRow(
    val chatId: String,
    val name: String,
)

/**
 * One conversation in a list (the drawer's history). The type stays while the
 * app ships no fake conversations: both the drawer and Agent home render the
 * honest empty state until a real chat exists to put in a row.
 */

/**
 * The bottom navigation destinations, in the reference's order.
 *
 * [Managed] keeps its identifier and its destination (the agents route) but
 * its visible label is "Agents", as in the reference dock.
 */
enum class HomeTab(@param:StringRes val labelRes: Int) {
    /** The Dua AI home (welcome, composer). Same route as [Chats]; the mode tells them apart. */
    Dua(R.string.home_tab_dua),
    Chats(R.string.home_tab_chats),
    Managed(R.string.home_tab_agents),
    Discover(R.string.home_tab_discover),
    /**
     * The artifact library. Named "Space" to match the reference dock; the
     * screen behind it is still [ArtifactsScreen] and its route is still
     * `artifacts`, so nothing about the content moved.
     */
    Space(R.string.home_tab_space),
}

@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    /** Opens the sidebar drawer. The host owns the drawer state. */
    onOpenDrawer: () -> Unit = {},
    /**
     * Current assistant mode. Hoisted so it survives configuration changes.
     * The app launches into Dua home. The dock's Dua and Chats tabs and the
     * drawer's mode switch change it; the host applies the change.
     */
    mode: HomeMode = HomeMode.Dua,
    /** The Dua top bar's avatar: opens the Me screen. */
    onOpenMe: () -> Unit = {},
    /** The top bar's right button in Agent mode (the plus) — starts a new chat. */
    onNewChat: () -> Unit = {},
    /** Bottom navigation. Only Chats / Managed / Discover have screens. */
    onSelectTab: (HomeTab) -> Unit = {},
    /**
     * Opens Dua AI's thread. Both the hero card and the pinned "Dua AI" row
     * route [AGENT_CHAT_ID] through the same `chat/{chatId}` path.
     */
    onOpenDuaAiChat: () -> Unit = {},
    /**
     * Opens one of the chat rows. Each row already has a stable id; the
     * host uses the same chat route as the drawer history. No rows exist
     * yet — kept as the seam a real chat list will use.
     */
    @Suppress("UNUSED_PARAMETER")
    onOpenListedChat: (chatId: String, title: String) -> Unit = { _, _ -> },
    /**
     * Dua home's composer Send. Receives the trimmed first message; the host
     * opens a NEW Dua thread (fresh chat id) that sends it.
     */
    onSendDuaMessage: (String) -> Unit = {},
    /** Dua home's Attach `+` sheet: a Create tile was tapped (its key). */
    onOpenCreate: (String) -> Unit = {},
    /** Opens full-screen Gemini Live voice session. */
    onOpenVoiceLive: () -> Unit = {},
    /** Dua home's shortcut pills: each opens its screen. */
    onOpenTasks: () -> Unit = {},
    onOpenSchedule: () -> Unit = {},
    onOpenMake: () -> Unit = {},
    onOpenCode: () -> Unit = {},
    onOpenComputers: () -> Unit = {},
    /** Recent-threads "New thread" card. Opens a fresh Dua chat. */
    onNewThread: () -> Unit = {},
    /** Header "+" menu. Every entry must DO something real today. */
    onCreateAgent: () -> Unit = {},
    onNewGroup: () -> Unit = {},
    /** Agent-home conversation search query. Null handler keeps local state. */
    searchQuery: String = "",
    onSearchQueryChange: ((String) -> Unit)? = null,
    /** Agent-home conversation filter. Null handler keeps local state. */
    filter: HomeFilter = HomeFilter.All,
    onFilterChange: ((HomeFilter) -> Unit)? = null,
    /** Filtered conversations supplied by [HomeViewModel]; null filters [conversations] locally. */
    visibleConversations: List<ConversationItem>? = null,
    /**
     * Whether Space has unread updates. There is no real unread source yet, so
     * it defaults to false: no dot, and TalkBack says just "Space".
     */
    hasUnreadSpace: Boolean = false,
    /** The Dua top bar's avatar photo. Null draws the initial or the chosen look. */
    userPhotoPath: String? = null,
    /** The profile name; its first letter is the avatar when there is no photo or look. */
    userName: String = "",
    conversations: List<ConversationItem> = emptyList(),
    /**
     * Load state for the agent-home conversation list and the drawer.
     *
     * Null keeps the previous behaviour for previews and tests that only pass
     * [conversations]: that list is treated as already loaded. The nav host
     * always passes the real [ConversationsUiState] so a first load can show
     * a spinner and a failure can show Retry, instead of looking empty.
     */
    conversationsState: ConversationsUiState? = null,
    /** Retry a failed conversations load. The host re-runs `load()`. */
    onRetryConversations: () -> Unit = {},
    /**
     * Sign-in path for a non-retryable (401/403) conversations failure.
     * The host opens Settings, the same destination Artifacts and Memory use.
     */
    onSignIn: () -> Unit = {},
    /** Pull-to-refresh state and callback for refreshing the agent & conversation list. */
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
) {
    var localSearchQuery by rememberSaveable { mutableStateOf("") }
    var localFilter by rememberSaveable { mutableStateOf(HomeFilter.All) }
    var filterSheetOpen by rememberSaveable { mutableStateOf(false) }
    val activeQuery = if (onSearchQueryChange != null) searchQuery else localSearchQuery
    val activeFilter = if (onFilterChange != null) filter else localFilter
    val updateQuery: (String) -> Unit = { query ->
        if (onSearchQueryChange != null) onSearchQueryChange(query) else localSearchQuery = query
    }
    val updateFilter: (HomeFilter) -> Unit = { selected ->
        if (onFilterChange != null) onFilterChange(selected) else localFilter = selected
    }
    val filterOn = activeFilter != HomeFilter.All
    val hasActiveFilter = activeQuery.isNotBlank() || filterOn

    val palette = teamilyPalette()
    val spacing = LocalDuaGenAISpacing.current
    // Dua home's draft: one short string, so rememberSaveable (rotation-safe).
    val duaDraftState = rememberSaveable(saver = TextFieldState.Saver) { TextFieldState("") }
    val snackbarHostState = remember { SnackbarHostState() }
    val snackbarScope = rememberCoroutineScope()
    val comingSoon = stringResource(R.string.composer_coming_soon)
    val showComingSoon: () -> Unit = {
        snackbarScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(comingSoon)
        }
    }

    val effectiveConversationsState = conversationsState
        ?: ConversationsUiState.Loaded(conversations)
    val loadedConversations = (effectiveConversationsState as? ConversationsUiState.Loaded)?.conversations.orEmpty()
    val displayedConversations = if (visibleConversations != null && onSearchQueryChange != null && onFilterChange != null) {
        visibleConversations
    } else {
        remember(loadedConversations, activeQuery, activeFilter) {
            visibleHomeConversations(loadedConversations, activeQuery, activeFilter)
        }
    }

    // Layered look (canvas, approved 10 Dec 2026), shared by Dua home and Chats
    // home: the top bar sits on the darker base layer, the content in a sheet.
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.bgLayerBase)
            // Keeps the header below the status bar and the camera cutout. The
            // dock still applies its own navigation-bar inset, so the bottom
            // is not padded twice.
            .statusBarsPadding(),
    ) {
        Column(
            Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = MaxContentWidth)
                .fillMaxHeight()
                .fillMaxWidth(),
        ) {

            if (mode == HomeMode.Dua) {
                /* ================= DUA MODE =================
                 * Top bar: menu · Dua AI pill · agents + avatar pill. Dua is a
                 * chatbot: no chat list, no search row. The body is the canvas
                 * home (recent threads, shortcuts, Make, Today, Get things done).
                 * A suggestion sends exactly like the composer — a NEW Dua thread
                 * carrying that text. The five-tab dock sits under the composer. */
                DuaHomeTopBar(
                    onOpenDrawer = onOpenDrawer,
                    onOpenAgents = { onSelectTab(HomeTab.Managed) },
                    onOpenMe = onOpenMe,
                    userPhotoPath = userPhotoPath,
                    userName = userName,
                )
                // Layered look (canvas, approved 10 Dec 2026): the top bar sits on the
                // darker base layer, the content lives in a rounded sheet above it.
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(palette.bgCanvas, TeamilyShapes.sheetTop),
                ) {
                    DuaHomeWelcome(
                        recentThreads = loadedConversations
                            .filter { it.agentId == OFFICIAL_AGENT_ID }
                            .take(DUA_RECENT_THREADS),
                        onOpenThread = onOpenListedChat,
                        onPick = { text -> onSendDuaMessage(text) },
                        onOpenCreate = { key -> onOpenCreate(key) },
                        onOpenTasks = onOpenTasks,
                        onOpenSchedule = onOpenSchedule,
                        onOpenMake = onOpenMake,
                        onOpenCode = onOpenCode,
                        onOpenComputers = onOpenComputers,
                        onOpenVoice = onOpenVoiceLive,
                        onNewThread = onNewThread,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    )
                    Box(
                        Modifier.windowInsetsPadding(
                            WindowInsets.navigationBars.union(WindowInsets.ime),
                        ),
                    ) {
                        Column {
                            val imeOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
                            // Attach / Voice taps explain themselves here.
                            SnackbarHost(snackbarHostState)
                            var sheet by rememberSaveable { mutableStateOf(ComposerSheet.None) }
                            var duaAttachments by remember { mutableStateOf<List<ChatAttachment>>(emptyList()) }
                            val context = LocalContext.current
                            val defaultPhotoName = stringResource(R.string.chat_attachment_photo_default)
                            val defaultVideoName = stringResource(R.string.chat_attachment_video_default)
                            val defaultFileName = stringResource(R.string.chat_attachment_file_default)
                            val cameraPhotoPrefix = stringResource(R.string.chat_attachment_camera_chip)
                            val cameraDeniedMsg = stringResource(R.string.profile_camera_denied)
                            val cameraUnavailableMsg = stringResource(R.string.profile_camera_unavailable)
                            val attachmentReadFailedMsg = stringResource(R.string.chat_attachment_read_failed)
                            fun showDuaSnack(msg: String) {
                                snackbarScope.launch {
                                    snackbarHostState.currentSnackbarData?.dismiss()
                                    snackbarHostState.showSnackbar(msg)
                                }
                            }
                            fun addDuaAttachment(attachment: ChatAttachment) {
                                duaAttachments = duaAttachments.filterNot { it.chipLabel == attachment.chipLabel } + attachment
                            }
                            fun handleDuaPickedUri(uri: Uri?, fallbackName: String, forcedMimePrefix: String? = null) {
                                if (uri == null) return
                                snackbarScope.launch {
                                    val attachment = withContext(Dispatchers.IO) {
                                        readChatAttachmentFromUri(
                                            context = context,
                                            uri = uri,
                                            fallbackName = fallbackName,
                                            forcedMimePrefix = forcedMimePrefix,
                                        )
                                    }
                                    if (attachment != null) {
                                        addDuaAttachment(attachment)
                                    } else {
                                        showDuaSnack(attachmentReadFailedMsg)
                                    }
                                }
                            }
                            val duaDocumentLauncher = rememberLauncherForActivityResult(
                                ActivityResultContracts.OpenDocument(),
                            ) { uri -> handleDuaPickedUri(uri, fallbackName = defaultFileName) }
                            val duaPhotoLauncher = rememberLauncherForActivityResult(
                                ActivityResultContracts.PickVisualMedia(),
                            ) { uri -> handleDuaPickedUri(uri, fallbackName = defaultPhotoName, forcedMimePrefix = "image/") }
                            val duaVideoLauncher = rememberLauncherForActivityResult(
                                ActivityResultContracts.PickVisualMedia(),
                            ) { uri -> handleDuaPickedUri(uri, fallbackName = defaultVideoName, forcedMimePrefix = "video/") }
                            val duaCameraPreviewLauncher = rememberLauncherForActivityResult(
                                ActivityResultContracts.TakePicturePreview(),
                            ) { bitmap ->
                                if (bitmap != null) {
                                    val chipLabel = "$cameraPhotoPrefix (${bitmap.width}\u00d7${bitmap.height}).jpg"
                                    addDuaAttachment(
                                        ChatAttachment(
                                            chipLabel = chipLabel,
                                            promptBlock = "[Attached camera photo: $chipLabel (${bitmap.width}x${bitmap.height} px)]",
                                        ),
                                    )
                                }
                            }
                            val duaCameraPermissionLauncher = rememberLauncherForActivityResult(
                                ActivityResultContracts.RequestPermission(),
                            ) { granted ->
                                if (!granted) {
                                    showDuaSnack(cameraDeniedMsg)
                                    return@rememberLauncherForActivityResult
                                }
                                try {
                                    duaCameraPreviewLauncher.launch(null)
                                } catch (_: ActivityNotFoundException) {
                                    showDuaSnack(cameraUnavailableMsg)
                                } catch (_: Exception) {
                                    showDuaSnack(cameraUnavailableMsg)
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
                                        val existing = duaDraftState.text.toString()
                                        val merged = if (existing.isBlank()) spoken else "$existing $spoken"
                                        duaDraftState.edit { replace(0, length, merged) }
                                    }
                                }
                            }
                            val voiceInputCd = stringResource(R.string.chat_voice_input_cd)
                            ChatBar(
                                state = duaDraftState,
                                hasMessages = false,
                                onSend = {
                                    val text = duaDraftState.text.toString().trim()
                                    val attachmentBlocks = duaAttachments.joinToString("\n\n") { it.promptBlock }
                                    val combined = when {
                                        attachmentBlocks.isEmpty() -> text
                                        text.isEmpty() -> attachmentBlocks
                                        else -> "$attachmentBlocks\n\n$text"
                                    }
                                    if (combined.isNotEmpty()) {
                                        duaDraftState.edit { replace(0, length, "") }
                                        duaAttachments = emptyList()
                                        onSendDuaMessage(combined)
                                    }
                                },
                                placeholder = stringResource(R.string.chat_dua_placeholder),
                                onAttachClick = { sheet = ComposerSheet.Plus },
                                onDictateClick = {
                                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                        putExtra(RecognizerIntent.EXTRA_PROMPT, dictatePrompt)
                                    }
                                    try {
                                        dictateLauncher.launch(intent)
                                    } catch (_: ActivityNotFoundException) {
                                        showDuaSnack(dictateUnavailable)
                                    } catch (_: Exception) {
                                        showDuaSnack(dictateUnavailable)
                                    }
                                },
                                onVoiceMessageClick = onOpenVoiceLive,
                                voiceContentDescription = voiceInputCd,
                                warm = true,
                                contextChips = duaAttachments.map { it.chipLabel },
                                onDismissChip = { label ->
                                    duaAttachments = duaAttachments.filterNot { it.chipLabel == label }
                                },
                                modifier = Modifier.padding(bottom = if (imeOpen) spacing.lg else spacing.xs),
                            )
                            // The five-tab dock, Dua selected. It steps aside while the keyboard is up.
                            if (!imeOpen) {
                                HomeBottomNav(
                                    selected = HomeTab.Dua,
                                    onSelect = onSelectTab,
                                    hasUnreadSpace = hasUnreadSpace,
                                )
                            }
                            if (sheet == ComposerSheet.Plus) {
                                ComposerPlusSheet(
                                    onOpenSkills = {
                                        sheet = ComposerSheet.None
                                        showComingSoon()
                                    },
                                    onOpenMcp = {
                                        sheet = ComposerSheet.None
                                        showComingSoon()
                                    },
                                    onDismiss = { sheet = ComposerSheet.None },
                                    onOpenCreate = { key ->
                                        sheet = ComposerSheet.None
                                        onOpenCreate?.invoke(key)
                                    },
                                    onUpload = {
                                        sheet = ComposerSheet.None
                                        try {
                                            duaDocumentLauncher.launch(arrayOf("*/*"))
                                        } catch (_: Exception) {
                                            showDuaSnack(attachmentReadFailedMsg)
                                        }
                                    },
                                    onPhotos = {
                                        sheet = ComposerSheet.None
                                        try {
                                            duaPhotoLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                        } catch (_: Exception) {
                                            showDuaSnack(attachmentReadFailedMsg)
                                        }
                                    },
                                    onCamera = {
                                        sheet = ComposerSheet.None
                                        val granted = context.checkSelfPermission(Manifest.permission.CAMERA) ==
                                            PackageManager.PERMISSION_GRANTED
                                        if (!granted) {
                                            duaCameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                        } else {
                                            try {
                                                duaCameraPreviewLauncher.launch(null)
                                            } catch (_: Exception) {
                                                showDuaSnack(cameraUnavailableMsg)
                                            }
                                        }
                                    },
                                    onVideos = {
                                        sheet = ComposerSheet.None
                                        try {
                                            duaVideoLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                                        } catch (_: Exception) {
                                            showDuaSnack(attachmentReadFailedMsg)
                                        }
                                    },
                                    onVoiceCall = {
                                        sheet = ComposerSheet.None
                                        onOpenVoiceLive()
                                    },
                                    onAutomate = { sheet = ComposerSheet.None; showComingSoon() },
                                    onContext = { sheet = ComposerSheet.None; showComingSoon() },
                                    onExploreMore = { sheet = ComposerSheet.None; showComingSoon() },
                                    onAllAutomations = { sheet = ComposerSheet.None; showComingSoon() },
                                )
                            }
                        }
                    }
                }
            } else {
                /* ================= AGENT MODE =================
                 * The reference's chat-list home: badge + "Dua Gen AI" · plus, then filter + Search, then the scrolling list (hero
                 * card, Pinned, Chats) with the floating dock drawn OVER it.
                 * No composer. */
                // Chats top bar (canvas `Chats`): filter, search and the green plus in one row.
                // The sidebar opens by a swipe from the left edge (and from Dua home's menu).
                ChatsHomeTopBar(
                    query = activeQuery,
                    onQueryChange = updateQuery,
                    filterActive = filterOn,
                    onOpenFilter = { filterSheetOpen = true },
                    onCreateAgent = onCreateAgent,
                    onNewGroup = onNewGroup,
                    modifier = Modifier.padding(
                        start = spacing.homeGutter,
                        end = spacing.homeGutter,
                        top = spacing.md,
                        bottom = spacing.sm,
                    ),
                )
                // The hero card and the list live in the rounded sheet (canvas `Chats`).
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(palette.bgCanvas, TeamilyShapes.sheetTop),
                ) {
                    // Dua AI hero card is FIXED: remains pinned at top during scroll
                    DuaAiHeroCard(
                        onClick = onOpenDuaAiChat,
                        // Teamily's pinned card is wider than the rows above it:
                        // 8dp from each screen edge, ~20dp under the search pill,
                        // with the Chats header right under it.
                        modifier = Modifier.padding(
                            start = spacing.smd,
                            end = spacing.smd,
                            top = spacing.s12,
                            bottom = spacing.xxs,
                        ),
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    ) {
                        PullToRefreshBox(
                            isRefreshing = isRefreshing,
                            onRefresh = onRefresh,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("home_pull_to_refresh"),
                        ) {
                            AgentHomeList(
                                conversationsState = effectiveConversationsState,
                                filteredConversations = displayedConversations,
                                hasActiveFilter = hasActiveFilter,
                                activeQuery = activeQuery,
                                activeFilter = activeFilter,
                                onClearFilter = {
                                    updateQuery("")
                                    updateFilter(HomeFilter.All)
                                },
                                onOpenListedChat = onOpenListedChat,
                                onStartChat = onNewChat,
                                onRetry = onRetryConversations,
                                onSignIn = onSignIn,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        HomeBottomNav(
                            selected = HomeTab.Chats,
                            onSelect = onSelectTab,
                            hasUnreadSpace = hasUnreadSpace,
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )
                    }
                }
            }
        }
        if (mode == HomeMode.Agent && filterSheetOpen) {
            val sheetState = rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            )
            DuaSheet(
                onDismissRequest = { filterSheetOpen = false },
                sheetState = sheetState,
                containerColor = MaterialTheme.colorScheme.surface,
            ) {
                HomeFilterSheetContent(
                    filter = activeFilter,
                    onFilterChange = updateFilter,
                    onClear = {
                        updateFilter(HomeFilter.All)
                        filterSheetOpen = false
                    },
                    onDone = { filterSheetOpen = false },
                )
            }
        }
    }
}

/**
 * Dua home's top bar (Dua Warm `Main` board): the menu circle, the "Dua AI"
 * name pill with the mascot, and one pill holding the agents shortcut and the
 * user's avatar. The avatar opens Me, which no longer has a dock tab.
 */
@Composable
private fun DuaHomeTopBar(
    onOpenDrawer: () -> Unit,
    onOpenAgents: () -> Unit,
    onOpenMe: () -> Unit,
    userPhotoPath: String?,
    userName: String,
) {
    val sizes = LocalDuaGenAISizes.current
    val spacing = LocalDuaGenAISpacing.current
    val palette = teamilyPalette()
    val scheme = MaterialTheme.colorScheme

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = spacing.homeGutter, end = spacing.homeGutter, top = spacing.md, bottom = spacing.sm),
    ) {
        DuaIconButton(
            onClick = onOpenDrawer,
            contentDescription = stringResource(R.string.home_open_menu_cd),
            modifier = Modifier.align(Alignment.CenterStart),
        ) {
            Icon(Icons.Filled.Menu, contentDescription = null, modifier = Modifier.size(sizes.iconBase))
        }

        // The title pill keeps room clear on both sides for the circle and the right pill.
        DuaTitlePill(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 80.dp),
        ) {
            DuaMark(size = 24.dp)
            Spacer(Modifier.width(spacing.sm))
            Text(
                text = stringResource(R.string.dua_ai_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // The 48dp-high box holds two 48dp touch targets; the 44dp pill is drawn behind them.
        Box(Modifier.align(Alignment.CenterEnd).height(48.dp)) {
            Surface(
                modifier = Modifier.matchParentSize().padding(vertical = spacing.xxs),
                shape = CircleShape,
                color = palette.bgSurface,
                border = BorderStroke(sizes.strokeThin, palette.chromeEdge),
            ) {}
            Row(
                modifier = Modifier.padding(horizontal = spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val agentsCd = stringResource(R.string.home_tab_agents)
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onOpenAgents)
                        .semantics { contentDescription = agentsCd },
                    contentAlignment = Alignment.Center,
                ) {
                    DuaAgentsMark(
                        tint = scheme.onSurface,
                        modifier = Modifier.size(sizes.iconXl),
                    )
                }
                val meCd = stringResource(R.string.home_tab_me)
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onOpenMe)
                        .semantics { contentDescription = meCd },
                    contentAlignment = Alignment.Center,
                ) {
                    DuaMeAvatar(photoPath = userPhotoPath, userName = userName)
                }
            }
        }
    }
}

/* ============================================================================
 *  AGENT HOME — the Teamily chat-list layout (agent-home-reference.jpg)
 *
 *  Header (avatar · badge + "Dua Gen AI" · plus) → filter + Search pill →
 *  ONE filled hero card (Dua AI) → canvas rows with no card boxes
 *  (Pinned · N → Dua AI ✓ + pinned chats, divider, Chats · N → listed chats) →
 *  floating 5-tab dock drawn OVER the list, so the last row sits under it.
 * ==========================================================================*/

/** Official pinned agent identity (Dua AI). Copy in UI reads from `strings.xml`. */
internal const val DUA_AI_TITLE = "Dua AI"
/** Mirrors `R.string.dua_ai_hero_subtitle`; the UI reads the resource. */
internal const val DUA_AI_HERO_SUBTITLE = "The official agent of Dua Gen AI"
internal const val DUA_AI_PINNED_SUBTITLE = "I'm Dua AI \u2014 the official agent of Dua Gen AI"

/**
 * The section header's leading glyph size and `CanvasChatRow`'s horizontal
 * padding used to live here as two `internal val`s. They are now
 * `sizes.iconSection` and `spacing.homeGutter` on the theme scales, so the screen has
 * one source for every measurement instead of a local constant that could drift
 * from the scale. The divider's inset is still derived from the icon size:
 * `gutter + iconSection + xs`.
 */

/**
 * One "Get things done" row. The title is also the prompt a tap sends.
 * Copy lives in `strings.xml` (`dua_home_starter_*_title`).
 */
private data class DuaStarter(
    val icon: ImageVector,
    @StringRes val title: Int,
)

private val DuaStarters = listOf(
    DuaStarter(Icons.Outlined.MailOutline, R.string.dua_home_starter_draft_title),
    DuaStarter(Icons.Outlined.Notes, R.string.dua_home_starter_notes_title),
    DuaStarter(Icons.Outlined.MenuBook, R.string.dua_home_starter_code_title),
    DuaStarter(Icons.Outlined.Lightbulb, R.string.dua_home_starter_brief_title),
)

/**
 * Dua home's sheet (canvas Dua AI home): one card with Recent threads and the
 * shortcut grid, then Make, Today and Get things done. A row tap sends its
 * sentence as a new Dua chat.
 */
@Composable
private fun DuaHomeWelcome(
    recentThreads: List<ConversationItem>,
    onOpenThread: (chatId: String, title: String) -> Unit,
    onPick: (String) -> Unit,
    onOpenCreate: (String) -> Unit,
    onOpenTasks: () -> Unit,
    onOpenSchedule: () -> Unit,
    onOpenMake: () -> Unit,
    onOpenCode: () -> Unit,
    onOpenComputers: () -> Unit,
    onOpenVoice: () -> Unit,
    onNewThread: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    Box(modifier, contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.homeGutter, vertical = spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.xxl),
        ) {
            DuaHomeHero(
                threads = recentThreads,
                onOpenThread = onOpenThread,
                onNewThread = onNewThread,
                onOpenTasks = onOpenTasks,
                onOpenSchedule = onOpenSchedule,
                onOpenMake = onOpenMake,
                onOpenCode = onOpenCode,
                onOpenComputers = onOpenComputers,
                onOpenVoice = onOpenVoice,
            )
            DuaMakeRail(onOpenCreate = onOpenCreate)
            DuaTodayList(onPick = onPick)
            DuaStarterList(onPick = onPick)
        }
    }
}

/**
 * The canvas home card: real Dua threads as a sideways rail, then a two-column
 * grid of Tasks, Schedule, Make, Code, Computers and Try voice.
 */
@Composable
private fun DuaHomeHero(
    threads: List<ConversationItem>,
    onOpenThread: (chatId: String, title: String) -> Unit,
    onNewThread: () -> Unit,
    onOpenTasks: () -> Unit,
    onOpenSchedule: () -> Unit,
    onOpenMake: () -> Unit,
    onOpenCode: () -> Unit,
    onOpenComputers: () -> Unit,
    onOpenVoice: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    DuaCard(Modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.s12),
        ) {
            Text(
                text = stringResource(R.string.dua_home_recent_title),
                style = MaterialTheme.typography.titleSmall,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.semantics { heading() },
            )
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val cardWidth = (maxWidth - spacing.sm) / 2
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    threads.forEach { thread ->
                        DuaThreadCard(
                            thread,
                            width = cardWidth,
                            onClick = { onOpenThread(thread.id, thread.title) },
                        )
                    }
                    DuaNewThreadCard(width = cardWidth, onClick = onNewThread)
                }
            }
            HorizontalDivider(color = scheme.outlineVariant)
            Text(
                text = stringResource(R.string.dua_home_else),
                style = MaterialTheme.typography.titleSmall,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.semantics { heading() },
            )
            DuaShortcutGrid(
                onOpenTasks = onOpenTasks,
                onOpenSchedule = onOpenSchedule,
                onOpenMake = onOpenMake,
                onOpenCode = onOpenCode,
                onOpenComputers = onOpenComputers,
                onOpenVoice = onOpenVoice,
            )
        }
    }
}

@Composable
private fun DuaThreadCard(thread: ConversationItem, width: Dp, onClick: () -> Unit) {
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    val age = threadAgeLabel(thread.lastMessageAt.ifBlank { thread.updatedAt })
    Surface(
        onClick = onClick,
        modifier = Modifier.width(width).heightIn(min = 88.dp),
        shape = TeamilyShapes.lg,
        color = scheme.secondaryContainer,
    ) {
        Column(
            Modifier.padding(spacing.s12),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Outlined.ChatBubbleOutline,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(LocalDuaGenAISizes.current.iconBase),
                )
                if (age.isNotBlank()) {
                    Text(
                        text = age,
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Text(
                text = thread.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = scheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DuaNewThreadCard(width: Dp, onClick: () -> Unit) {
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    val label = stringResource(R.string.dua_home_new_thread)
    Surface(
        onClick = onClick,
        modifier = Modifier.width(width).heightIn(min = 88.dp),
        shape = TeamilyShapes.lg,
        color = scheme.secondaryContainer,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(spacing.s12),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(Icons.Outlined.Add, contentDescription = null, tint = scheme.primary)
            Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = scheme.onSurface)
        }
    }
}

/** Minutes, hours, yesterday, or the existing chat date. Blank when there is no timestamp. */
@Composable
private fun threadAgeLabel(raw: String): String {
    if (raw.isBlank()) return ""
    val iso = raw.replace(Regex("\\.\\d+"), "")
    val at = runCatching { SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US).parse(iso) }.getOrNull()
        ?: return raw
    val now = Date()
    val minutes = ((now.time - at.time) / 60_000L).toInt()
    val zone = TimeZone.getDefault()
    fun day(date: Date) = SimpleDateFormat("yyyyMMdd", Locale.US).apply { timeZone = zone }.format(date)
    return when {
        minutes in 0..59 -> stringResource(R.string.dua_home_thread_minutes, minutes.coerceAtLeast(1))
        minutes in 60..60 * 24 - 1 && day(at) == day(now) ->
            stringResource(R.string.dua_home_thread_hours, minutes / 60)
        day(at) == day(Date(now.time - 24L * 60L * 60L * 1000L)) -> stringResource(R.string.dua_home_thread_yesterday)
        else -> formatChatTime(raw, now, zone)
    }
}

/** Two columns, three rows: Tasks, Schedule, Make, Code, Computers, Try voice. */
@Composable
private fun DuaShortcutGrid(
    onOpenTasks: () -> Unit,
    onOpenSchedule: () -> Unit,
    onOpenMake: () -> Unit,
    onOpenCode: () -> Unit,
    onOpenComputers: () -> Unit,
    onOpenVoice: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val cells = listOf(
        Triple(Icons.Outlined.Checklist, stringResource(R.string.dua_bar_tasks), onOpenTasks),
        Triple(Icons.Outlined.CalendarMonth, stringResource(R.string.schedule_title), onOpenSchedule),
        Triple(Icons.Outlined.AutoAwesome, stringResource(R.string.dua_bar_make), onOpenMake),
        Triple(Icons.Outlined.Code, stringResource(R.string.drawer_dest_code), onOpenCode),
        Triple(Icons.Outlined.DesktopWindows, stringResource(R.string.dua_bar_computers), onOpenComputers),
        Triple(Icons.Outlined.GraphicEq, stringResource(R.string.dua_home_pill_voice), onOpenVoice),
    )
    Column(verticalArrangement = Arrangement.spacedBy(spacing.smd)) {
        cells.chunked(2).forEach { row ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.smd),
            ) {
                row.forEach { (icon, label, onClick) ->
                    DuaShortcutPill(icon, label, onClick, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun DuaShortcutPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sizes = LocalDuaGenAISizes.current
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    val palette = teamilyPalette()
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = sizes.touchTarget),
        shape = CircleShape,
        color = palette.bgSurface,
        border = BorderStroke(sizes.strokeHairline, scheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.lg, vertical = spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.s12),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(sizes.iconBase), tint = MaterialTheme.colorScheme.primary)
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** One "Make something new" card: the Create kind it opens, its accent and copy. */
private data class DuaMakeKind(
    val kind: String,
    val icon: ImageVector,
    val tint: Color,
    @StringRes val label: Int,
    @StringRes val subtitle: Int,
)

private val DuaMakeKinds = listOf(
    DuaMakeKind("document", Icons.Outlined.Description, TeamilyMarks.homeDocument, R.string.quick_actions_document, R.string.dua_home_make_document_sub),
    DuaMakeKind("spreadsheet", Icons.Outlined.TableChart, TeamilyMarks.homeSheet, R.string.dua_home_make_sheet, R.string.dua_home_make_sheet_sub),
    DuaMakeKind("website", Icons.Outlined.Public, TeamilyMarks.homeWeb, R.string.dua_home_make_web, R.string.dua_home_make_web_sub),
    DuaMakeKind("image", Icons.Outlined.Palette, TeamilyMarks.homeDesign, R.string.dua_home_make_design, R.string.dua_home_make_design_sub),
    DuaMakeKind("slides", Icons.Outlined.Dashboard, TeamilyMarks.homeBoard, R.string.dua_home_make_board, R.string.dua_home_make_board_sub),
)

/**
 * "Make something new": a sideways rail of Create kinds. A tap opens the same
 * Create screen as the composer's Attach sheet (`onOpenCreate(kind)`). Design
 * and Whiteboard reuse the image and slides kinds, so they do not fall through
 * to the document form.
 */
@Composable
private fun DuaMakeRail(onOpenCreate: (String) -> Unit) {
    val spacing = LocalDuaGenAISpacing.current
    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
        DuaHomeSectionTitle(
            title = stringResource(R.string.dua_home_make_title),
            meta = stringResource(R.string.dua_home_make_swipe),
        )
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            // Two cards, plus a peek of the next one, so "Swipe" is visible.
            val cardWidth = (maxWidth - spacing.s12) * 0.42f
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(spacing.s12),
            ) {
                DuaMakeKinds.forEach { item ->
                    DuaMakeCard(item, width = cardWidth, onClick = { onOpenCreate(item.kind) })
                }
            }
        }
    }
}

/** The canvas agents mark: four rings and a plus, used in the Dua home top bar. */
@Composable
private fun DuaAgentsMark(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(
            width = TeamilyStroke.icon.toPx(),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )
        val spots = listOf(
            Offset(w * 0.30f, h * 0.30f),
            Offset(w * 0.70f, h * 0.30f),
            Offset(w * 0.30f, h * 0.70f),
            Offset(w * 0.70f, h * 0.70f),
        )
        spots.forEach { center ->
            drawCircle(color = tint, radius = w * 0.11f, center = center, style = stroke)
        }
        val plus = spots[3]
        val arm = w * 0.07f
        drawLine(tint, Offset(plus.x - arm, plus.y), Offset(plus.x + arm, plus.y), stroke.width, StrokeCap.Round)
        drawLine(tint, Offset(plus.x, plus.y - arm), Offset(plus.x, plus.y + arm), stroke.width, StrokeCap.Round)
    }
}

@Composable
private fun DuaMakeCard(item: DuaMakeKind, width: Dp, onClick: () -> Unit) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val scheme = MaterialTheme.colorScheme
    val label = stringResource(item.label)
    DuaCard(
        onClick = onClick,
        modifier = Modifier
            .width(width)
            .drawWithContent {
                drawContent()
                // The accent follows the card's top corners, then stops. A flat bar
                // gets clipped into a straight strip and misses the canvas curve.
                val radius = TeamilyShapes.card.topStart.toPx(size, this)
                val strokePx = sizes.strokeBarThick.toPx()
                val inset = strokePx / 2f
                clipRect(bottom = radius + strokePx) {
                    drawRoundRect(
                        color = item.tint,
                        topLeft = Offset(inset, inset),
                        size = Size(size.width - strokePx, size.height - strokePx),
                        cornerRadius = CornerRadius(
                            (radius - inset).coerceAtLeast(0f),
                            (radius - inset).coerceAtLeast(0f),
                        ),
                        style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }
            },
    ) {
        Column(
            Modifier.padding(spacing.s12),
            verticalArrangement = Arrangement.spacedBy(spacing.s12),
        ) {
            Box(
                modifier = Modifier
                    .size(sizes.avatarList)
                    .clip(TeamilyShapes.md)
                    .background(item.tint.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    item.icon,
                    contentDescription = null,
                    tint = item.tint,
                    modifier = Modifier.size(sizes.iconBase),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(item.subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun DuaHomeSectionTitle(title: String, meta: String? = null) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false).semantics { heading() },
        )
        if (meta != null) {
            Text(
                text = meta,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

/**
 * One "Today" suggestion: an icon and the sentence a tap sends as a new Dua
 * chat. Copy lives in `strings.xml` (`dua_home_today_*`).
 */
private data class DuaTodaySuggestion(val icon: ImageVector, @StringRes val text: Int)

private val DuaTodaySuggestions = listOf(
    DuaTodaySuggestion(Icons.Outlined.Checklist, R.string.dua_home_today_first),
    DuaTodaySuggestion(Icons.Outlined.SwapVert, R.string.dua_home_today_order),
    DuaTodaySuggestion(Icons.Outlined.Notifications, R.string.dua_home_today_remind),
    DuaTodaySuggestion(Icons.Outlined.Event, R.string.dua_home_today_brief),
)

/**
 * "Today": four fixed suggestions. There is no per-day data source yet, so the
 * sentences are the same every day; a tap sends the sentence as a new Dua chat.
 */
@Composable
private fun DuaTodayList(onPick: (String) -> Unit) {
    val spacing = LocalDuaGenAISpacing.current
    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
        DuaHomeSectionTitle(
            title = stringResource(R.string.dua_home_today_title),
            meta = stringResource(R.string.dua_home_today_count),
        )
        DuaTodaySuggestions.forEach { suggestion ->
            val text = stringResource(suggestion.text)
            DuaHomeActionRow(icon = suggestion.icon, text = text, onClick = { onPick(text) })
        }
    }
}

/**
 * "Get things done": four rows. A tap sends the row's title as a new Dua chat.
 */
@Composable
private fun DuaStarterList(onPick: (String) -> Unit) {
    val spacing = LocalDuaGenAISpacing.current
    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
        DuaHomeSectionTitle(title = stringResource(R.string.dua_home_things_title))
        DuaStarters.forEach { starter ->
            val text = stringResource(starter.title)
            DuaHomeActionRow(icon = starter.icon, text = text, onClick = { onPick(text) })
        }
    }
}

/** A Today or Get-things-done row: icon tile, sentence, chevron. */
@Composable
private fun DuaHomeActionRow(icon: ImageVector, text: String, onClick: () -> Unit) {
    val sizes = LocalDuaGenAISizes.current
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .sizeIn(minHeight = sizes.touchTarget)
            .padding(vertical = spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.s12),
    ) {
        Box(
            modifier = Modifier
                .size(sizes.avatarList)
                .clip(TeamilyShapes.md)
                .background(scheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(sizes.iconBase))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = scheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.size(sizes.iconBase),
        )
    }
}

/** How many Dua AI threads the Recent threads rail shows. */
private const val DUA_RECENT_THREADS = 3

/**
 * The Dua Warm filter glyph: three centred bars, longest on top, drawn in
 * [LocalContentColor]. Shared by the Chats and Agents top bars' filter circle.
 */
@Composable
internal fun FilterBarsGlyph() {
    val sizes = LocalDuaGenAISizes.current
    val spacing = LocalDuaGenAISpacing.current
    val ink = LocalContentColor.current
    Column(
        verticalArrangement = Arrangement.spacedBy(spacing.s3),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        listOf(sizes.filterBarLong, sizes.filterBarMid, sizes.filterBarShort).forEach { w ->
            Box(
                modifier = Modifier
                    .width(w)
                    .height(sizes.strokeBar)
                    .clip(CircleShape)
                    .background(ink),
            )
        }
    }
}

/**
 * Chats home's top bar (canvas `Chats`): a 48dp circular filter button, the
 * full-width pill search bar and the green "+" circle in one row. There is no
 * menu circle or name pill here; the sidebar opens by a swipe from the left
 * edge (`gesturesEnabled` in `DuaGenAINavHost`) and from Dua home's menu.
 *
 * FILTER — opens [HomeFilterSheetContent]; the active state (`filter != All`)
 * uses `brandSoft` / `onBrandSoft` and publishes `selected`.
 * SEARCH — live title/preview filter with a 48dp clear button when non-empty.
 * PLUS — opens the Create agent / New group menu.
 */
@Composable
private fun ChatsHomeTopBar(
    modifier: Modifier = Modifier,
    query: String = "",
    onQueryChange: (String) -> Unit = {},
    filterActive: Boolean = false,
    onOpenFilter: () -> Unit = {},
    onCreateAgent: () -> Unit = {},
    onNewGroup: () -> Unit = {},
) {
    val sizes = LocalDuaGenAISizes.current
    val spacing = LocalDuaGenAISpacing.current
    val colors = DuaGenAITheme.colors
    val palette = teamilyPalette()
    val filterCd = stringResource(R.string.filter)
    val searchCd = stringResource(R.string.home_search_placeholder)

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        DuaIconButton(
            onClick = onOpenFilter,
            contentDescription = filterCd,
            selected = filterActive,
        ) {
            FilterBarsGlyph()
        }

        DuaSearchField(
            query = query,
            onQueryChange = onQueryChange,
            placeholder = searchCd,
            modifier = Modifier.weight(1f),
            inputTestTag = "home_search_input",
            clearTestTag = "home_search_clear",
        )

        // The green "+" circle opens the real-action menu.
        var menuOpen by remember { mutableStateOf(false) }
        Box {
            DuaIconButton(
                onClick = { menuOpen = true },
                contentDescription = stringResource(R.string.home_new_chat_cd),
                primary = true,
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(sizes.iconLg))
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.create_agent_title)) },
                    onClick = {
                        menuOpen = false
                        onCreateAgent()
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.menu_new_group)) },
                    onClick = {
                        menuOpen = false
                        onNewGroup()
                    },
                )
            }
        }
    }
}

@Composable
private fun HomeFilterSheetContent(
    filter: HomeFilter,
    onFilterChange: (HomeFilter) -> Unit,
    onClear: () -> Unit,
    onDone: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = MaxContentWidth)
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(bottom = spacing.lg),
        ) {
            Text(
                text = stringResource(R.string.home_filter_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(
                    start = spacing.gutter,
                    end = spacing.gutter,
                    bottom = spacing.sm,
                ),
            )
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = spacing.gutter),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                items(HomeFilter.entries.toList()) { entry ->
                    val label = stringResource(entry.labelRes)
                    val chipCd = stringResource(R.string.home_filter_chip_cd, label)
                    DuaChip(
                        selected = entry == filter,
                        onClick = { onFilterChange(entry) },
                        modifier = Modifier
                            .semantics { contentDescription = chipCd },
                        label = label,
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.gutter, vertical = spacing.sm),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onClear, modifier = Modifier.minTouchTarget()) {
                    Text(
                        text = stringResource(R.string.artifacts_filter_clear),
                        style = DuaGenAITextStyles.button,
                    )
                }
                Spacer(Modifier.width(spacing.xs))
                TextButton(onClick = onDone, modifier = Modifier.minTouchTarget()) {
                    Text(
                        text = stringResource(R.string.artifacts_filter_done),
                        style = DuaGenAITextStyles.button,
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeNoMatch(
    query: String,
    filter: HomeFilter,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val filterLabel = stringResource(filter.labelRes)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_no_match_state"),
    ) {
        Text(
            text = if (query.isNotBlank()) {
                stringResource(R.string.home_no_match_query, query.trim())
            } else {
                stringResource(R.string.home_no_match_filter, filterLabel)
            },
            style = DuaGenAITextStyles.emptyTitle,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(spacing.xs))
        Text(
            text = stringResource(R.string.home_no_match_hint),
            style = DuaGenAITextStyles.emptyBody,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(spacing.lg))
        DuaButton(
            onClick = onClear,
            modifier = Modifier
                .testTag("home_clear_filter_button"),
            variant = DuaButtonVariant.Tonal,
        ) {
            Text(
                text = stringResource(R.string.artifacts_clear_filter_action),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * The ONE filled card on Agent home: the official Dua AI agent.
 *
 * As the the Chats screen screen: a flat `cardHeroColor` tint with the 20dp
 * card corners, no shadow and no border, and the 0.97 press scale. A fixed
 * 75dp tall, 8dp from each screen edge. The 40dp avatar is the default mark
 * with the verified badge.
 */
@Composable
internal fun DuaAiHeroCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sizes = LocalDuaGenAISizes.current
    val spacing = LocalDuaGenAISpacing.current
    val palette = teamilyPalette()
    val interactionSource = remember { MutableInteractionSource() }
    val haptic = LocalHapticFeedback.current
    val heroShape = TeamilyShapes.card
    val heroTitle = stringResource(R.string.dua_ai_title)
    val heroSubtitle = stringResource(R.string.dua_ai_hero_subtitle)
    val heroCd = stringResource(R.string.home_hero_cd, heroTitle, heroSubtitle)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            // A fixed 75dp; this stops the fill growing.
            .heightIn(min = sizes.heroMin, max = sizes.heroMax)
            .testTag("home_hero_card")
            .teamilyPressScale(interactionSource, targetScale = 0.97f)
            .clip(heroShape)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            )
            .semantics {
                contentDescription = heroCd
            },
        shape = heroShape,
        color = palette.cardHeroColor,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = spacing.s14, vertical = spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // The verified check sits next to the name (Fareed, 9 Dec), not on the avatar.
            DuaBadgedAvatar(
                ring = palette.cardHeroColor,
                miniBadge = false,
                size = sizes.avatarList,
            ) {
                DuaMark(size = sizes.avatarList)
            }
            Spacer(Modifier.width(spacing.smd))
            Column(Modifier.weight(1f)) {
                // The card carries the title and the verified check only.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = heroTitle,
                        style = DuaGenAITextStyles.heroTitle,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false).testTag("home_hero_title"),
                    )
                    Spacer(Modifier.width(spacing.xs))
                    VerifiedCheck()
                }
                Spacer(Modifier.height(spacing.xs))
                Text(
                    text = heroSubtitle,
                    style = DuaGenAITextStyles.supportingText,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            // No timestamp: the card has no real last-message time yet, and a
            // fixed sample time ("0:02") would show fake data. Add it back on
            // the title line once the backend sends Dua AI's last message.
        }
    }
}

/**
 * One canvas row — no card box: avatar · title (+ verified ✓) / 1-line
 * subtitle · right-aligned time. 40dp avatar on the 16dp home gutter, 8dp to
 * the text, 76dp row pitch, as in the approved Chats design.
 */
@Composable
private fun CanvasChatRow(
    title: String,
    subtitle: String,
    time: String,
    modifier: Modifier = Modifier,
    verified: Boolean = false,
    onClick: () -> Unit,
    avatar: @Composable () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val interactionSource = remember { MutableInteractionSource() }
    val haptic = LocalHapticFeedback.current
    val rowModifier = modifier
        .fillMaxWidth()
        .teamilyPressScale(interactionSource, targetScale = 0.97f)
        .clickable(
            interactionSource = interactionSource,
            indication = LocalIndication.current,
            role = Role.Button,
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        )
        .padding(horizontal = spacing.homeGutter, vertical = spacing.s14)
    Row(
        modifier = rowModifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        avatar()
        Spacer(Modifier.width(spacing.smd))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        style = DuaGenAITextStyles.chatRowTitle,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (verified) {
                        Spacer(Modifier.width(spacing.xs))
                        VerifiedCheck()
                    }
                }
                if (time.isNotEmpty()) {
                    Spacer(Modifier.width(spacing.sm))
                    Text(
                        text = time,
                        style = DuaGenAITextStyles.chatRowTime,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(spacing.xs))
            Text(
                text = subtitle,
                style = DuaGenAITextStyles.supportingText,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** The dark emerald green verified check with white tick next to "Dua AI", matching Teamily AI. */
@Composable
internal fun VerifiedCheck() {
    val palette = teamilyPalette()
    val sizes = LocalDuaGenAISizes.current
    val verifiedCd = stringResource(R.string.home_verified_cd)
    Canvas(
        Modifier
            // Reference measures 14×13 px (11–12dp). 12dp is the 4dp-grid size.
            .size(sizes.iconVerified)
            .semantics { contentDescription = verifiedCd },
    ) {
        val w = size.width
        val h = size.height
        drawCircle(palette.accent)
        val p = Path().apply {
            moveTo(w * 0.28f, h * 0.52f)
            lineTo(w * 0.44f, h * 0.67f)
            lineTo(w * 0.72f, h * 0.36f)
        }
        drawPath(
            p,
            color = TeamilyMarks.paper,
            style = Stroke(width = sizes.strokeThin.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

private enum class SectionIcon { Pin, Chat }

/**
 * A collapsible section header: icon · "Label · N" · chevron. Tapping it
 * collapses / expands the rows under it; the state is announced.
 */
@Composable
private fun SectionHeader(
    icon: SectionIcon,
    label: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    /** Shows the small "Demo" label after [label] (sample rows). */
    demo: Boolean = false,
) {
    val sizes = LocalDuaGenAISizes.current
    val spacing = LocalDuaGenAISpacing.current
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    val expandedState = stringResource(R.string.home_section_expanded)
    val collapsedState = stringResource(R.string.home_section_collapsed)
    val reduceMotion = rememberReduceMotion()
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 0f else -90f,
        animationSpec = TeamilyMotion.tweenOrSnap(reduceMotion, TeamilyMotion.durationSmall),
        label = "chevron",
    )
    Row(
        modifier = Modifier
            // The whole row is the tap target, not just the ~100dp of content.
            // `fillMaxWidth` comes BEFORE the outer padding so the row spans the
            // list's full width and the padding insets the capsule inside it.
            // The outer inset is the gutter minus the inner `spacing.sm`, so
            // the header's glyph starts on the gutter: the same vertical line
            // as the search row's filter button and the chat rows' avatars.
            .fillMaxWidth()
            .padding(horizontal = spacing.homeGutter - spacing.sm)
            .clip(TeamilyShapes.capsule)
            .clickable(role = Role.Button, onClick = onToggle)
            // 48dp is the Material 3 / WCAG 2.5.8 minimum touch target. The
            // content is only ~16dp tall, so the extra height is absorbed by
            // `verticalAlignment = CenterVertically` and the text stays centred.
            // The vertical padding is 0 so the 48dp is the row's real height and
            // the gap to the rows below does not grow.
            .sizeIn(minHeight = sizes.touchTarget)
            .padding(horizontal = spacing.sm)
            .semantics(mergeDescendants = true) {
                stateDescription = if (expanded) expandedState else collapsedState
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(sizes.iconSection)) {
            val w = size.width
            val h = size.height
            val stroke = Stroke(width = TeamilyStroke.icon.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            when (icon) {
                // A tilted push-pin.
                SectionIcon.Pin -> {
                    val p = Path().apply {
                        moveTo(w * 0.58f, h * 0.10f)
                        lineTo(w * 0.90f, h * 0.42f)
                        lineTo(w * 0.78f, h * 0.48f)
                        lineTo(w * 0.62f, h * 0.66f)
                        lineTo(w * 0.62f, h * 0.80f)
                        lineTo(w * 0.20f, h * 0.38f)
                        lineTo(w * 0.34f, h * 0.38f)
                        lineTo(w * 0.52f, h * 0.22f)
                        close()
                    }
                    drawPath(p, color = ink, style = stroke)
                    drawLine(ink, Offset(w * 0.40f, h * 0.60f), Offset(w * 0.12f, h * 0.88f), stroke.width, StrokeCap.Round)
                }
                // A round speech bubble with a tail.
                SectionIcon.Chat -> {
                    drawCircle(ink, radius = w * 0.40f, center = Offset(w * 0.52f, h * 0.48f), style = stroke)
                    drawLine(ink, Offset(w * 0.22f, h * 0.72f), Offset(w * 0.12f, h * 0.90f), stroke.width, StrokeCap.Round)
                }
            }
        }
        Spacer(Modifier.width(spacing.xs))
        Text(
            text = label,
            style = DuaGenAITextStyles.sectionLabel,
            color = ink,
        )
        if (demo) {
            Spacer(Modifier.width(spacing.xs))
            DemoBadge()
        }
        Spacer(Modifier.width(spacing.xs))
        Canvas(Modifier.size(sizes.iconChevron).rotate(rotation)) {
            val w = size.width
            val h = size.height
            val p = Path().apply {
                moveTo(w * 0.2f, h * 0.38f)
                lineTo(w * 0.5f, h * 0.66f)
                lineTo(w * 0.8f, h * 0.38f)
            }
            drawPath(p, color = ink, style = Stroke(width = TeamilyStroke.icon.toPx(), cap = StrokeCap.Round))
        }
    }
}

/**
 * Agent home's scrolling body: Pinned section (only the user's real pinned
 * chats, hidden when there are none) and Chats section, matching the exact Teamily AI mobile app hierarchy.
 * The Dua AI hero card remains fixed at the top during scroll.
 */
@Composable
private fun AgentHomeList(
    modifier: Modifier = Modifier,
    conversationsState: ConversationsUiState = ConversationsUiState.Loaded(emptyList()),
    filteredConversations: List<ConversationItem> = (conversationsState as? ConversationsUiState.Loaded)?.conversations.orEmpty(),
    hasActiveFilter: Boolean = false,
    activeQuery: String = "",
    activeFilter: HomeFilter = HomeFilter.All,
    onClearFilter: () -> Unit = {},
    onOpenListedChat: (chatId: String, title: String) -> Unit = { _, _ -> },
    /** The empty state's "Start a chat" button. Same action as the header's "+". */
    onStartChat: () -> Unit = {},
    onRetry: () -> Unit = {},
    onSignIn: () -> Unit = {},
) {
    val sizes = LocalDuaGenAISizes.current
    val spacing = LocalDuaGenAISpacing.current
    val palette = teamilyPalette()
    val tapToOpen = stringResource(R.string.home_tap_to_open)
    var pinnedExpanded by rememberSaveable { mutableStateOf(true) }
    var chatsExpanded by rememberSaveable { mutableStateOf(true) }
    val conversations = filteredConversations
    val pinnedChats = remember(conversations) { conversations.filter { it.pinned } }
    val regularChats = remember(conversations) { conversations.filterNot { it.pinned } }

    if (conversationsState is ConversationsUiState.Loading) {
        ListLoadingState(
            contentDescription = stringResource(R.string.conversations_loading_cd),
            modifier = modifier.fillMaxSize(),
            testTag = "home_conversations_loading",
        )
        return
    }
    if (conversationsState is ConversationsUiState.Error) {
        ListErrorState(
            message = conversationsState.message,
            onRetry = onRetry,
            retryable = conversationsState.retryable,
            onSignIn = onSignIn,
            retryContentDescription = stringResource(R.string.conversations_retry_cd),
            signInContentDescription = stringResource(R.string.conversations_sign_in_cd),
            modifier = modifier.fillMaxSize(),
            testTag = "home_conversations_error",
        )
        return
    }

    if (conversations.isEmpty()) {
        // Nothing to scroll. The empty copy sits under the Chats header with
        // one section gap. Centring it in the leftover height left a large
        // blank under the header and parked the message above the dock.
        Column(modifier = modifier.fillMaxWidth()) {
            AgentHomeHeaderBlock(
                pinnedExpanded = pinnedExpanded,
                chatsExpanded = chatsExpanded,
                pinnedChats = emptyList(),
                regularCount = 0,
                onTogglePinned = { pinnedExpanded = !pinnedExpanded },
                onToggleChats = { chatsExpanded = !chatsExpanded },
                onOpenListedChat = onOpenListedChat,
            )
            if (chatsExpanded) {
                val emptyMod = Modifier.padding(
                    start = spacing.homeGutter,
                    end = spacing.homeGutter,
                    top = spacing.lg,
                )
                if (hasActiveFilter) {
                    HomeNoMatch(
                        query = activeQuery,
                        filter = activeFilter,
                        onClear = onClearFilter,
                        modifier = emptyMod,
                    )
                } else {
                    DuaEmptyState(
                        title = stringResource(R.string.agent_no_conversations),
                        body = stringResource(R.string.home_empty_chats_body),
                        modifier = emptyMod.testTag("home_empty_chats_state"),
                        icon = { DuaEmptyIcon(Icons.Rounded.Home) },
                        actionLabel = stringResource(R.string.home_empty_chats_action),
                        onAction = onStartChat,
                    )
                }
            }
        }
    } else {
        val listState = rememberLazyListState()
        val cacheWindow = remember { LazyLayoutCacheWindow(aheadFraction = 0.5f, behindFraction = 0.5f) }
        LazyColumn(
            state = listState,
            cacheWindow = cacheWindow,
            modifier = modifier.fillMaxWidth(),
            contentPadding = PaddingValues(top = spacing.xxs, bottom = spacing.s112),
        ) {
            item {
                AgentHomeHeaderBlock(
                    pinnedExpanded = pinnedExpanded,
                    chatsExpanded = chatsExpanded,
                    pinnedChats = pinnedChats,
                    regularCount = regularChats.size,
                    onTogglePinned = { pinnedExpanded = !pinnedExpanded },
                    onToggleChats = { chatsExpanded = !chatsExpanded },
                    onOpenListedChat = onOpenListedChat,
                )
            }
            if (chatsExpanded) {
                if (regularChats.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = spacing.homeGutter, vertical = spacing.xxl),
                            contentAlignment = Alignment.Center,
                        ) {
                            DuaEmptyState(
                        title = stringResource(R.string.agent_no_conversations),
                        body = stringResource(R.string.home_empty_chats_body),
                        modifier = Modifier.testTag("home_empty_chats_state"),
                        icon = { DuaEmptyIcon(Icons.Rounded.Home) },
                        actionLabel = stringResource(R.string.home_empty_chats_action),
                        onAction = onStartChat,
                    )
                        }
                    }
                } else {
                    items(regularChats.size, key = { regularChats[it].id }) { index ->
                        val item = regularChats[index]
                        CanvasChatRow(
                            title = homeChatRowTitle(item),
                            subtitle = homeChatRowSubtitle(item, tapToOpen),
                            time = formatChatTime(item.lastMessageAt),
                            onClick = { onOpenListedChat(item.id, item.title) },
                        ) {
                            DuaBadgedAvatar(
                                ring = if (palette.borderStrong == null) palette.bgCanvas else TeamilyMarks.paper,
                                miniBadge = false,
                                size = sizes.avatarList,
                            ) {
                                DuaMark(
                                    size = sizes.avatarList,
                                    contentDescription = item.title,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * The Pinned and Chats header block: "Pinned · N" → the user's pinned chats →
 * a thin divider → "Chats · N". The divider is part of the Pinned block, so it
 * is absent when nothing is pinned. Dua AI is not repeated here: it lives on
 * the hero card only, and the Pinned section is drawn only when real pinned
 * chats exist, so its count is always the real one. Shared by the scrolling
 * list and the empty layout so the two cannot drift apart.
 */
@Composable
private fun AgentHomeHeaderBlock(
    pinnedExpanded: Boolean,
    chatsExpanded: Boolean,
    pinnedChats: List<ConversationItem>,
    regularCount: Int,
    onTogglePinned: () -> Unit,
    onToggleChats: () -> Unit,
    onOpenListedChat: (chatId: String, title: String) -> Unit,
) {
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    val spacing = LocalDuaGenAISpacing.current
    val tapToOpen = stringResource(R.string.home_tap_to_open)
    // One root Column: a LazyColumn `item {}` places its content in a single
    // slot, so emitting three siblings here would stack them on top of each
    // other instead of one below the next.
    Column {
        if (pinnedChats.isNotEmpty()) {
            SectionHeader(
                icon = SectionIcon.Pin,
                label = stringResource(R.string.home_section_pinned, pinnedChats.size),
                expanded = pinnedExpanded,
                onToggle = onTogglePinned,
            )
            if (pinnedExpanded) {
                pinnedChats.forEach { item ->
                    CanvasChatRow(
                        title = homeChatRowTitle(item),
                        subtitle = homeChatRowSubtitle(item, tapToOpen),
                        time = formatChatTime(item.lastMessageAt),
                        onClick = { onOpenListedChat(item.id, item.title) },
                    ) {
                        DuaBadgedAvatar(
                            ring = if (palette.borderStrong == null) palette.bgCanvas else TeamilyMarks.paper,
                            miniBadge = false,
                            size = sizes.avatarList,
                        ) {
                            DuaMark(
                                size = sizes.avatarList,
                                contentDescription = item.title,
                            )
                        }
                    }
                }
            }
            // The divider belongs to the Pinned block. With nothing pinned it
            // used to sit alone between the hero card and "Chats · N".
            //
            // Inset is symmetric, on the section header's TEXT edge. The
            // header's glyph starts on the gutter, so:
            //   gutter (16) + icon (13) + xs (4) = 33dp
            val dividerInset = spacing.homeGutter + sizes.iconSection + spacing.xs
            DuaDivider(
                modifier = Modifier
                    .padding(
                        start = dividerInset,
                        end = dividerInset,
                        top = spacing.sm,
                        bottom = spacing.xxs,
                    )
                    .testTag("home_section_divider"),
            )
        }
        SectionHeader(
            icon = SectionIcon.Chat,
            label = stringResource(R.string.home_section_chats, regularCount),
            expanded = chatsExpanded,
            onToggle = onToggleChats,
        )
    }
}

/**
 * The floating bottom dock: a detached capsule (16dp side margin) on
 * `surfaceContainerLow` with a 1dp `outline` rim and no shadow, as in the
 * Dua Warm LabeledBottomBar. Five tabs; the active one sits in a `navTabFill`
 * block with a 1dp outline, every tab uses `onSurface`.
 *
 * Internal so the nav host can hand the SAME dock to the four tab screens
 * (Agents, Discover, Memory, Artifacts) through their `bottomBar` slot.
 */
@Composable
internal fun HomeBottomNav(
    selected: HomeTab?,
    onSelect: (HomeTab) -> Unit,
    modifier: Modifier = Modifier,
    /**
     * Whether Space has unread updates. There is no real unread source yet, so
     * it defaults to false: no dot, and TalkBack says just "Space".
     * The dot sits on the glyph as an overlay, so hiding it changes no size.
     */
    hasUnreadSpace: Boolean = false,
) {
    val sizes = LocalDuaGenAISizes.current
    val spacing = LocalDuaGenAISpacing.current
    val palette = teamilyPalette()

    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier
            .fillMaxWidth()
            // Edge-to-edge: clear the gesture bar, then 4dp. A 12dp margin
            // sat the capsule about 12dp above the Teamily reference.
            .navigationBarsPadding()
            .padding(start = spacing.lg, end = spacing.lg, bottom = spacing.xs),
        // Dua Warm LabeledBottomBar: `surface-card` capsule, hairline border.
        shape = TeamilyShapes.capsule,
        color = palette.bgSurface,
        border = BorderStroke(sizes.strokeThin, scheme.outline),
    ) {
        val haptics = rememberDuaHaptics()
        Row(
            // `selectableGroup()` makes the five tabs one tab list for TalkBack
            // (the HTML preview's role="tablist").
            modifier = Modifier.padding(horizontal = spacing.sm, vertical = spacing.xs).selectableGroup(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HomeTab.entries.forEach { tab ->
                val active = tab == selected
                val tabLabel = stringResource(tab.labelRes)
                val spaceCd = if (hasUnreadSpace) {
                    stringResource(R.string.home_tab_space_updates, tabLabel)
                } else {
                    tabLabel
                }
                // Dua Warm: no colour swap, every tab is `text-primary`; the
                // selected one gets a muted block, an outline and a bold label.
                val tint = scheme.onSurface
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    // The capsule clip lives on a background layer only, so the
                    // Memory dot (which sits just outside the glyph) is not cut
                    // by the selected pill's rounded corner. The ripple is drawn
                    // in that clipped layer, so it keeps the capsule shape.
                    val interaction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .teamilyPressScale(interaction, targetScale = 0.97f)
                            .clickable(interactionSource = interaction, indication = null) {
                                haptics.segmentTick()
                                onSelect(tab)
                            }
                            // 72dp tab. The selected pill is inset 6dp, so it draws at 60dp
                            // (reference 75px) instead of the old ~66dp.
                            .height(sizes.dockTab)
                            .fillMaxWidth()
                            .semantics {
                                role = Role.Tab
                                // `this.` — the parameter `selected` would shadow it.
                                this.selected = active
                                // Matches Teamily mobile app accessibility label.
                                // "New updates" only with a real unread source.
                                if (tab == HomeTab.Space) {
                                    contentDescription = spaceCd
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier
                                .matchParentSize()
                                .padding(horizontal = spacing.xs, vertical = spacing.xs)
                                .clip(TeamilyShapes.capsule)
                                .background(if (active) palette.navTabFill else Color.Transparent)
                                .then(
                                    if (active) {
                                        // `active-border-tab`: text-primary at 55%.
                                        Modifier.border(sizes.strokeThin, scheme.onSurface.copy(alpha = 0.55f), TeamilyShapes.capsule)
                                    } else Modifier,
                                )
                                .indication(interaction, LocalIndication.current),
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxHeight()
                                .padding(horizontal = spacing.xs, vertical = spacing.xs),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Box {
                                TabGlyph(
                                    tab = tab,
                                    tint = tint,
                                    strong = active,
                                )
                                if (tab == HomeTab.Space && hasUnreadSpace) {
                                    // The reference's unread dot: 13.dp pale-green dot (#A2E4B6 fill with 2.dp #141816 outline ring)
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .offset(x = spacing.lg, y = -spacing.s5)
                                            .size(sizes.iconSection)
                                            .clip(CircleShape)
                                            .background(palette.notificationOutline)
                                            .padding(spacing.xxs)
                                            .clip(CircleShape)
                                            .background(palette.notificationDot),
                                    )
                                }
                            }
                            Spacer(Modifier.height(spacing.s3))
                            Text(
                                text = tabLabel,
                                style = DuaGenAITextStyles.navLabel.copy(
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                ),
                                color = tint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * One 24dp glyph per tab. Dua is the default mark and Chats a Material
 * chat-bubble icon; the other three are drawn with [Canvas].
 */
@Composable
private fun TabGlyph(
    tab: HomeTab,
    tint: Color,
    strong: Boolean = false,
) {
    val sizes = LocalDuaGenAISizes.current
    // The Dua tab's glyph is the default mark, drawn untinted at 24dp like every
    // other tab icon, so the selected block holds icon + label.
    if (tab == HomeTab.Dua) {
        DuaMark(size = 24.dp)
        return
    }
    if (tab == HomeTab.Chats) {
        Icon(
            Icons.AutoMirrored.Outlined.Chat,
            contentDescription = null,
            modifier = Modifier.size(sizes.iconLg),
            tint = tint,
        )
        return
    }
    Canvas(Modifier.size(sizes.iconLg)) {
        val w = size.width
        val h = size.height
        // `--nv-icon-stroke` 1.75; the active tab uses `--nv-icon-stroke-strong` 2.25.
        val width = if (strong) TeamilyStroke.iconStrong else TeamilyStroke.icon
        val stroke = Stroke(width = width.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)

        when (tab) {
            // Drawn above (mark and chat bubble). This branch is only for exhaustiveness.
            HomeTab.Dua, HomeTab.Chats -> Unit

            // A robot: antenna, rounded head, two eyes, side ears.
            HomeTab.Managed -> {
                drawLine(tint, Offset(w * 0.5f, h * 0.12f), Offset(w * 0.5f, h * 0.30f), stroke.width, StrokeCap.Round)
                val head = Path().apply {
                    moveTo(w * 0.32f, h * 0.30f)
                    lineTo(w * 0.68f, h * 0.30f)
                    quadraticTo(w * 0.80f, h * 0.30f, w * 0.80f, h * 0.42f)
                    lineTo(w * 0.80f, h * 0.70f)
                    quadraticTo(w * 0.80f, h * 0.82f, w * 0.68f, h * 0.82f)
                    lineTo(w * 0.32f, h * 0.82f)
                    quadraticTo(w * 0.20f, h * 0.82f, w * 0.20f, h * 0.70f)
                    lineTo(w * 0.20f, h * 0.42f)
                    quadraticTo(w * 0.20f, h * 0.30f, w * 0.32f, h * 0.30f)
                    close()
                }
                drawPath(head, color = tint, style = stroke)
                drawLine(tint, Offset(w * 0.40f, h * 0.50f), Offset(w * 0.40f, h * 0.60f), stroke.width, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.60f, h * 0.50f), Offset(w * 0.60f, h * 0.60f), stroke.width, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.08f, h * 0.52f), Offset(w * 0.08f, h * 0.62f), stroke.width, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.92f, h * 0.52f), Offset(w * 0.92f, h * 0.62f), stroke.width, StrokeCap.Round)
            }

            // A compass: ring plus needle.
            HomeTab.Discover -> {
                drawCircle(tint, radius = w * 0.38f, center = Offset(w * 0.5f, h * 0.5f), style = stroke)
                val p = Path().apply {
                    moveTo(w * 0.64f, h * 0.36f)
                    lineTo(w * 0.55f, h * 0.58f)
                    lineTo(w * 0.36f, h * 0.64f)
                    lineTo(w * 0.45f, h * 0.42f)
                    close()
                }
                drawPath(p, color = tint, style = stroke)
            }

            // Three stacked layers, same geometry as the Dua Warm LabeledBottomBar
            // Space glyph (24 grid): a diamond over two chevrons.
            HomeTab.Space -> {
                val u = w / 24f
                val top = Path().apply {
                    moveTo(12f * u, 3f * u)
                    lineTo(21f * u, 8f * u)
                    lineTo(12f * u, 13f * u)
                    lineTo(3f * u, 8f * u)
                    close()
                }
                drawPath(top, color = tint, style = stroke)
                val mid = Path().apply {
                    moveTo(3f * u, 12.5f * u)
                    lineTo(12f * u, 17.5f * u)
                    lineTo(21f * u, 12.5f * u)
                }
                drawPath(mid, color = tint, style = stroke)
                val low = Path().apply {
                    moveTo(3f * u, 16.5f * u)
                    lineTo(12f * u, 21.5f * u)
                    lineTo(21f * u, 16.5f * u)
                }
                drawPath(low, color = tint, style = stroke)
            }
        }
    }
}

/**
 * A list screen's header row: the [title] on the left, optional [actions]
 * (the Space bell), and the green `+` [DuaIconButton], the same button as the
 * Chats header (the Agents screen / "Space"). Used by Agents and Space. Without
 * [onAdd] the `+` is left out (Discover keeps it in its search row).
 */
@Composable
internal fun ListScreenHeader(
    title: String,
    addCd: String? = null,
    onAdd: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = spacing.lg, end = spacing.s12, top = spacing.smd, bottom = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = DuaGenAITextStyles.screenTitle,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
        )
        actions()
        if (onAdd != null && addCd != null) {
            DuaIconButton(onClick = onAdd, contentDescription = addCd, primary = true) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(sizes.iconLg))
            }
        }
    }
}

/**
 * The filter tabs of the Agents, Discover and Me headers (Dua Warm `dw-filters`):
 * the selected label sits on a `surface-muted` 10dp highlight, the rest stay
 * `onSurfaceVariant`. With [fillWidth] the tabs split the row into equal columns.
 */
@Composable
internal fun FilterTabs(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    /** True splits the row into equal columns (the Me profile's tabs). */
    fillWidth: Boolean = false,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.lg)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(spacing.s14),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        labels.forEachIndexed { index, label ->
            val active = index == selectedIndex
            Box(
                modifier = Modifier
                    .then(if (fillWidth) Modifier.weight(1f) else Modifier)
                    .heightIn(min = sizes.touchTarget)
                    .clip(TeamilyShapes.xs)
                    .clickable(role = Role.Button, onClick = { onSelect(index) })
                    .semantics {
                        contentDescription = label
                        this.selected = active
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (active) {
                        MaterialTheme.colorScheme.onBackground
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    modifier = Modifier
                        .background(
                            if (active) palette.navTabFill else Color.Transparent,
                            TeamilyShapes.xs,
                        )
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
    }
}

/**
 * The capsule search field (`surface-card` with a hairline) used by the Agents and
 * Discover headers, plus an optional round sliders button ([showFilter]). The field is a real input: it live-filters
 * the list below.
 */
@Composable
internal fun ListSearchRow(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    showFilter: Boolean,
    filterOpen: Boolean,
    onToggleFilter: () -> Unit,
    filterCd: String = stringResource(R.string.agents_filter_cd),
    /** Drawn after the filter (the Space list / grid toggle). */
    trailing: (@Composable () -> Unit)? = null,
) {
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    val spacing = LocalDuaGenAISpacing.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = spacing.lg,
                end = if (trailing != null) spacing.lg else if (showFilter) spacing.s12 else spacing.lg,
                top = spacing.smd,
                bottom = spacing.s12,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DuaSearchField(
            query = query,
            onQueryChange = onQueryChange,
            placeholder = placeholder,
            modifier = Modifier.weight(1f),
        )
        if (showFilter) {
            Spacer(Modifier.width(spacing.smd))
            // The Dua Warm filter circle: the shared round icon button, tinted
            // while the sort row is open.
            DuaIconButton(onClick = onToggleFilter, contentDescription = filterCd, selected = filterOpen) {
                Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(sizes.iconBase))
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(spacing.xs))
            trailing()
        }
    }
}

/** A small pill: "Team" in primaryContainer for a shared team agent, "Personal" in surfaceVariant. */
@Composable
internal fun AgentKindBadge(team: Boolean, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val spacing = LocalDuaGenAISpacing.current
    Text(
        text = stringResource(if (team) R.string.agent_kind_team else R.string.agent_kind_personal),
        style = MaterialTheme.typography.labelSmall,
        color = if (team) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
        maxLines = 1,
        modifier = modifier
            .background(if (team) scheme.primaryContainer else scheme.surfaceVariant, CircleShape)
            .padding(horizontal = spacing.smd, vertical = spacing.xxs)
            .testTag(if (team) "agent_kind_team" else "agent_kind_personal"),
    )
}

/** The first-load state: a centred spinner, announced to TalkBack. */
@Composable
internal fun ListLoadingState(
    contentDescription: String,
    modifier: Modifier = Modifier,
    testTag: String? = null,
) {
    Box(
        modifier = modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
    }
}

/**
 * The error state: the message plus Retry, or Sign in when a retry cannot help
 * (the same 401/403 rule Artifacts and Memory use).
 */
@Composable
internal fun ListErrorState(
    message: String,
    onRetry: () -> Unit,
    retryContentDescription: String,
    signInContentDescription: String,
    modifier: Modifier = Modifier,
    retryable: Boolean = true,
    onSignIn: () -> Unit = {},
    testTag: String? = null,
) {
    val spacing = LocalDuaGenAISpacing.current
    val actionCd = if (retryable) retryContentDescription else signInContentDescription
    Box(
        modifier = modifier.then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = spacing.gutter),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(spacing.lg))
            DuaButton(
                onClick = if (retryable) onRetry else onSignIn,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .semantics { contentDescription = actionCd },
            ) {
                Text(
                    text = stringResource(
                        if (retryable) R.string.action_retry else R.string.action_sign_in,
                    ),
                    style = DuaGenAITextStyles.button,
                )
            }
        }
    }
}

@Preview(name = "Home Dua — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun HomeDuaLight() = DuaGenAITheme(darkTheme = false) { HomeScreen(mode = HomeMode.Dua) }

@Preview(name = "Home Dua — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun HomeDuaDark() = DuaGenAITheme(darkTheme = true) { HomeScreen(mode = HomeMode.Dua) }

@Preview(name = "Home Agent — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun HomeAgentLight() = DuaGenAITheme(darkTheme = false) {
    HomeScreen(mode = HomeMode.Agent)
}

@Preview(name = "Home Agent — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun HomeAgentDark() = DuaGenAITheme(darkTheme = true) {
    HomeScreen(mode = HomeMode.Agent)
}

@Preview(name = "Home Agent — loading — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun HomeAgentLoadingLight() = DuaGenAITheme(darkTheme = false) {
    HomeScreen(mode = HomeMode.Agent, conversationsState = ConversationsUiState.Loading)
}

@Preview(name = "Home Agent — loading — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun HomeAgentLoadingDark() = DuaGenAITheme(darkTheme = true) {
    HomeScreen(mode = HomeMode.Agent, conversationsState = ConversationsUiState.Loading)
}

@Preview(name = "Home Agent — error — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun HomeAgentErrorLight() = DuaGenAITheme(darkTheme = false) {
    HomeScreen(
        mode = HomeMode.Agent,
        conversationsState = ConversationsUiState.Error("Conversations load nahi ho paye."),
    )
}

@Preview(name = "Home Agent — error — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun HomeAgentErrorDark() = DuaGenAITheme(darkTheme = true) {
    HomeScreen(
        mode = HomeMode.Agent,
        conversationsState = ConversationsUiState.Error("Conversations load nahi ho paye."),
    )
}

/** Ids of chats whose last send failed (see `ChatTranscriptStore.failedChats`). */
internal val LocalFailedChatIds = compositionLocalOf { emptySet<String>() }

@Composable
internal fun chatRowSubtitle(item: ConversationItem, emptyText: String): String =
    if (item.id in LocalFailedChatIds.current) {
        stringResource(R.string.home_last_message_failed)
    } else {
        chatPreviewText(item.lastMessagePreview).ifBlank { emptyText }
    }

/**
 * Every chat started from "+" is saved with the same title, "Dua"
 * ([DUA_THREAD_TITLE]), so the Home list read "Dua, Dua, Dua" and the chats
 * could not be told apart. Such a row shows its message as the title and the
 * agent name ("Dua") under it. Named chats, groups and teams keep their title.
 */
internal fun hasDefaultChatTitle(item: ConversationItem): Boolean {
    if (item.isGroup || item.isFriendGroup) return false
    val title = item.title.trim()
    return title.isEmpty() || title == DUA_THREAD_TITLE || title == "New chat"
}

/** The Home row's title and subtitle, without Compose, so tests can call it. */
internal fun homeChatRowText(item: ConversationItem, failed: Boolean, failedText: String, emptyText: String): Pair<String, String> {
    val preview = chatPreviewText(item.lastMessagePreview)
    val title = item.title.ifBlank { DUA_THREAD_TITLE }
    return when {
        failed -> title to failedText
        hasDefaultChatTitle(item) && preview.isNotBlank() -> preview to DUA_THREAD_TITLE
        else -> title to preview.ifBlank { emptyText }
    }
}

@Composable
private fun homeChatRowTitle(item: ConversationItem): String =
    homeChatRowText(item, item.id in LocalFailedChatIds.current, "", "").first

@Composable
private fun homeChatRowSubtitle(item: ConversationItem, emptyText: String): String =
    homeChatRowText(
        item,
        failed = item.id in LocalFailedChatIds.current,
        failedText = stringResource(R.string.home_last_message_failed),
        emptyText = emptyText,
    ).second

/** The server preview is raw markdown; a list row shows it as one plain line. */
internal fun chatPreviewText(raw: String): String {
    val noBlockMarks = raw.lineSequence().joinToString(" ") { it.trim().replace(Regex("^(#{1,6}|>)\\s+"), "") }
    return formatChatMarkdown(noBlockMarks).text.replace("```", "").replace("**", "").trim()
}

/**
 * Today shows the time, this year the day, older the date. A value that is not
 * an ISO timestamp is shown as it is.
 */
internal fun formatChatTime(
    raw: String,
    now: Date = Date(),
    zone: TimeZone = TimeZone.getDefault(),
): String {
    // SimpleDateFormat (minSdk 24) cannot read microseconds, so drop the fraction.
    val iso = raw.replace(Regex("\\.\\d+"), "")
    val at = runCatching { SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US).parse(iso) }.getOrNull()
        ?: return raw
    fun format(pattern: String, date: Date) =
        SimpleDateFormat(pattern, Locale.US).apply { timeZone = zone }.format(date)
    val pattern = when {
        format("yyyyMMdd", at) == format("yyyyMMdd", now) -> "h:mm a"
        format("yyyy", at) == format("yyyy", now) -> "d MMM"
        else -> "d MMM yyyy"
    }
    return format(pattern, at)
}
