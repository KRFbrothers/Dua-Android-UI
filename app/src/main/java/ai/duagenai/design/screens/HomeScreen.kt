/*
 * `Enum.entries` is still an experimental stdlib API in Kotlin 1.9.24, and this
 * file reads `HomeMode.entries` / `HomeTab.entries` to build the mode switch and
 * the dock. Opting in here is the narrow, honest fix: the API is stable in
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

import ai.duagenai.design.data.AgentItem
import ai.duagenai.design.data.AgentTriggerItem
import ai.duagenai.design.feature.agents.AgentsSort
import ai.duagenai.design.feature.agents.AgentsTab
import ai.duagenai.design.feature.home.HomeFilter
import ai.duagenai.design.feature.home.visibleHomeConversations
import ai.duagenai.design.data.AgentsUiState
import ai.duagenai.design.data.ConversationItem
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ai.duagenai.design.feature.chat.ChatAttachment
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.ui.platform.testTag
import ai.duagenai.design.core.designsystem.DemoBadge
import ai.duagenai.design.core.designsystem.PandaMark
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import ai.duagenai.design.core.ui.rememberUrlOpener
import ai.duagenai.design.data.AgentCatalogItem
import ai.duagenai.design.data.AgentsRepository
import ai.duagenai.design.data.ArtifactItem
import ai.duagenai.design.data.ArtifactVersionItem
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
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
import ai.duagenai.design.core.designsystem.teamilyCanvas
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.designsystem.rememberReduceMotion
import ai.duagenai.design.core.designsystem.teamilyPressScale
import ai.duagenai.design.core.designsystem.teamilyRestingShadow
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.fillMaxHeight
import ai.duagenai.design.core.designsystem.MaxContentWidth
import ai.duagenai.design.core.ui.MinTouchTarget
import ai.duagenai.design.core.ui.ChatBar
import ai.duagenai.design.core.ui.ComposerPlusSheet
import ai.duagenai.design.core.ui.ComposerSheet
import ai.duagenai.design.core.ui.QuickActionChips
import ai.duagenai.design.core.ui.minTouchTarget

/* ============================================================================
 *  Home — the two modes, per the confirmed product model
 *
 *  Dua Gen AI is one package: Dua AI, Dua Work, and Dua Workspace.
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
 *      • bottom: one collapsed "Ask Dua ..." pill (plus · placeholder · green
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
 *      • ONE filled hero card: Dua Work (cardHeroColor);
 *        tapping it opens the Dua Work thread
 *      • canvas rows with no card boxes: "Pinned · 1" → Dua Work ✓, a thin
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
 * The two assistant modes the toggle offers.
 *
 * Persisted by the host (rememberSaveable), not by this screen, so a
 * configuration change does not silently reset the user's choice.
 */
enum class HomeMode(val label: String) {
    Dua("Dua"),
    Agent("Agent"),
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
    Chats(R.string.home_tab_chats),
    Managed(R.string.home_tab_agents),
    Discover(R.string.home_tab_discover),
    /**
     * The artifact library. Named "Space" to match the reference dock; the
     * screen behind it is still [ArtifactsScreen] and its route is still
     * `artifacts`, so nothing about the content moved.
     */
    Space(R.string.home_tab_space),
    /** The user's own profile. Opens the existing `profile` route. */
    Me(R.string.home_tab_me),
}

@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    /** Opens the sidebar drawer. The host owns the drawer state. */
    onOpenDrawer: () -> Unit = {},
    /**
     * Current assistant mode. Hoisted so it survives configuration changes.
     * The app launches into Dua home. Only Dua home draws the Dua | Agent
     * switch; from Agent home the drawer's "Dua" row switches back to Dua.
     */
    mode: HomeMode = HomeMode.Dua,
    onModeChange: (HomeMode) -> Unit = {},
    /** The top bar's right button in Dua mode (the gear). */
    onOpenSettings: () -> Unit = {},
    /** The top bar's right button in Agent mode (the plus) — starts a new chat. */
    onNewChat: () -> Unit = {},
    /** Bottom navigation. Only Chats / Managed / Discover have screens. */
    onSelectTab: (HomeTab) -> Unit = {},
    /**
     * Which bottom-nav item is highlighted. HOISTED, not local: the host owns
     * the selection so it survives a Home recomposition and a configuration
     * change, exactly like [mode]. Defaults to [HomeTab.Chats] — the tab Agent's
     * home has always shown as active.
     */
    selectedTab: HomeTab = HomeTab.Chats,
    /**
     * Opens Dua Work's thread. Both the hero card and the pinned "Dua Work" row
     * route [AGENT_CHAT_ID] through the same `chat/{chatId}` path.
     */
    onOpenDuaWorkChat: () -> Unit = {},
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
    /** Optional public profile overlay state (kept for host/preview compatibility). */
    publicProfileOpen: Boolean = false,
    onPublicProfileOpenChange: ((Boolean) -> Unit)? = null,
    /** Public profile's top-right menu. */
    onPublicProfileSettings: () -> Unit = {},
    /** Public profile's identity: the signed-in user's name and handle. */
    profileName: String = "",
    profileUsername: String = "",
    /** Public profile's AGENTS list: the user's real agents, by name. */
    profileAgents: List<String> = emptyList(),
    /**
     * Whether Space has unread updates. There is no real unread source yet, so
     * it defaults to false: no dot, and TalkBack says just "Space".
     */
    hasUnreadSpace: Boolean = false,
    /**
     * The Me tab's avatar photo. Null draws the panda mark, exactly like the
     * Profile screen's own avatar.
     */
    userPhotoPath: String? = null,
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
    val closeProfile = { onPublicProfileOpenChange?.invoke(false) ?: Unit }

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

    val isLightAgentHome = mode == HomeMode.Agent && palette.borderStrong != null
    Box(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (isLightAgentHome) Modifier.background(palette.bgSurface)
                else Modifier.teamilyCanvas(palette),
            )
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
                 * Top bar: hamburger · Dua|Agent toggle · gear. Dua is a
                 * chatbot: no chat list, no search row, no bottom navigation.
                 * The body is a centred welcome (bot badge, greeting and four
                 * quick starters); a starter sends exactly like the composer —
                 * a NEW Dua thread carrying that text. */
                HomeTopBar(
                    mode = mode,
                    onOpenDrawer = onOpenDrawer,
                    onModeChange = onModeChange,
                    onOpenSettings = onOpenSettings,
                    onNewChat = onNewChat,
                )
                DuaHomeWelcome(
                    onPick = { text -> onSendDuaMessage(text) },
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
                Box(
                    Modifier.windowInsetsPadding(
                        WindowInsets.navigationBars.union(WindowInsets.ime),
                    ),
                ) {
                    Column {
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
                            contextChips = duaAttachments.map { it.chipLabel },
                            onDismissChip = { label ->
                                duaAttachments = duaAttachments.filterNot { it.chipLabel == label }
                            },
                            modifier = Modifier.padding(bottom = spacing.lg),
                        )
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
            } else {
                /* ================= AGENT MODE =================
                 * The reference's chat-list home: badge + "Dua Gen AI" · plus, then filter + Search, then the scrolling list (hero
                 * card, Pinned, Chats) with the floating dock drawn OVER it.
                 * No composer. */
                AgentHomeTopBar(
                    onOpenDrawer = onOpenDrawer,
                    onCreateAgent = onCreateAgent,
                    onNewGroup = onNewGroup,
                )
                SearchRow(
                    query = activeQuery,
                    onQueryChange = updateQuery,
                    filterActive = filterOn,
                    onOpenFilter = { filterSheetOpen = true },
                    modifier = Modifier.padding(
                        start = spacing.homeGutter,
                        end = spacing.homeGutter,
                        top = spacing.xs,
                        bottom = spacing.smd,
                    ),
                )
                // Dua Work hero card is FIXED: remains pinned at top during scroll
                DuaWorkHeroCard(
                    onClick = onOpenDuaWorkChat,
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
                        selected = selectedTab,
                        onSelect = onSelectTab,
                        hasUnreadSpace = hasUnreadSpace,
                        userPhotoPath = userPhotoPath,
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            }
        }
        if (mode == HomeMode.Agent && publicProfileOpen) {
            androidx.activity.compose.BackHandler(onBack = closeProfile)
            PublicProfileScreen(
                displayName = profileName,
                username = profileUsername,
                agents = profileAgents,
                onBack = closeProfile,
                onOpenSettings = onPublicProfileSettings,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (mode == HomeMode.Agent && filterSheetOpen) {
            val sheetState = rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            )
            ModalBottomSheet(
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
 * The top bar.
 *
 * Three elements, vertically centred: a circular white button, the Dua|Agent
 * toggle, and a second circular white button. The two side buttons are 44dp
 * circles with a soft shadow — the reference's "floating chip" look — and the
 * toggle takes the remaining width between them.
 *
 * The right button changes with the mode, as the references show: a gear in Dua
 * mode, a plus in Agent mode. The hamburger's line count differs between the two
 * references (2 lines vs 3); that is a drawing detail of the same control, so one
 * icon serves both rather than two near-identical glyphs.
 */
@Composable
private fun HomeTopBar(
    mode: HomeMode,
    onOpenDrawer: () -> Unit,
    onModeChange: (HomeMode) -> Unit,
    onOpenSettings: () -> Unit,
    onNewChat: () -> Unit,
) {
    val sizes = LocalDuaGenAISizes.current
    val spacing = LocalDuaGenAISpacing.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = spacing.homeGutter,
                end = spacing.homeGutter,
                top = spacing.md,
                bottom = spacing.sm,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        CircleIconButton(
            onClick = onOpenDrawer,
            contentDescription = stringResource(R.string.home_open_menu_cd),
        ) {
            Icon(
                Icons.Filled.Menu,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(sizes.iconBase),
            )
        }

        ModeToggle(
            mode = mode,
            onModeChange = onModeChange,
            modifier = Modifier.weight(1f),
        )

        // Agent mode's "+" (New chat) is the polish's header pill: plusFill
        // with a plusIcon glyph. Dua mode's gear keeps the neutral circle.
        val isPlus = mode == HomeMode.Agent
        CircleIconButton(
            onClick = if (mode == HomeMode.Dua) onOpenSettings else onNewChat,
            contentDescription = if (mode == HomeMode.Dua) {
                stringResource(R.string.settings_title)
            } else {
                stringResource(R.string.home_new_chat_cd)
            },
            fill = if (isPlus) teamilyPalette().plusFill else null,
        ) {
            Icon(
                if (mode == HomeMode.Dua) Icons.Filled.Settings else Icons.Filled.Add,
                contentDescription = null,
                tint = if (isPlus) teamilyPalette().plusIcon
                else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(sizes.iconBase),
            )
        }
    }
}

/**
 * A 44dp circular white button with a soft shadow — the reference's header
 * control. Built from [Surface] so the shadow and the shape come from M3 rather
 * than from a hand-rolled `Modifier.shadow`.
 *
 * [active] is the optional toggle state (the filter button uses it): when true
 * the circle takes the kit's `brandSoft` fill and `onBrandSoft` ink, and the
 * node publishes `selected` semantics so the state is announced, not only drawn.
 *
 * TOUCH TARGET (audit fix #10) — the circle stays 44dp visually, but
 * `minimumInteractiveComponentSize()` raises the touch area to the M3 48dp
 * minimum, so the control is reachable without changing the design.
 */
@Composable
private fun CircleIconButton(
    onClick: () -> Unit,
    contentDescription: String,
    active: Boolean = false,
    /** Optional fill override (the Agent-mode "+" uses `plusFill`). */
    fill: Color? = null,
    content: @Composable () -> Unit,
) {
    val sizes = LocalDuaGenAISizes.current
    val colors = DuaGenAITheme.colors
    val palette = teamilyPalette()
    Surface(
        onClick = onClick,
        // 44dp is the VISUAL size; `minimumInteractiveComponentSize` raises the
        // touch target to the M3 48dp minimum without changing the circle.
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(sizes.controlButton)
            .semantics {
                this.contentDescription = contentDescription
                if (active) selected = true
            },
        shape = CircleShape,
        color = fill ?: if (active) colors.brandSoft else MaterialTheme.colorScheme.surface,
        shadowElevation = palette.restingShadowElevation,
        content = {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                content()
            }
        },
    )
}

/**
 * The Dua | Agent segmented control.
 *
 * A two-cell pill: `surfaceVariant` track, `surface` selected cell, brand ink for
 * the active label. The reference's track is a light grey and the selected cell
 * is white — which is exactly what these two M3 slots resolve to in both themes.
 */
@Composable
private fun ModeToggle(
    mode: HomeMode,
    onModeChange: (HomeMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val sizes = LocalDuaGenAISizes.current
    val spacing = LocalDuaGenAISpacing.current
    val colors = DuaGenAITheme.colors
    val isDark = DuaGenAITheme.isDark
    val trackColor = if (isDark) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.surfaceVariant
    val activePillColor = if (isDark) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surface

    Row(
        modifier = modifier
            .clip(DuaGenAITheme.shapes.pill)
            .background(trackColor)
            .padding(spacing.s3)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
    ) {
        HomeMode.entries.forEach { entry ->
            val active = entry == mode
            val modeCd = stringResource(R.string.home_mode_cd, entry.label)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(DuaGenAITheme.shapes.pill)
                    .background(if (active) activePillColor else Color.Transparent)
                    .clickable { onModeChange(entry) }
                    // A stable, unique label per cell. The visible text is just
                    // "Dua" / "Agent", which also appears in the drawer's nav
                    // list; this makes the control unambiguous to a screen
                    // reader ("Agent mode, selected") and to a test.
                    .semantics {
                        contentDescription = modeCd
                        role = Role.Tab
                        selected = active
                    }
                    .sizeIn(minHeight = sizes.controlChip)
                    // Audit fix #10: the cell is drawn 38dp tall inside the
                    // pill's 3dp padding, which is 44dp — under the M3 minimum.
                    // `minTouchTarget()` raises the tappable box to 48dp; the
                    // pill's own fill and radius are untouched.
                    .minTouchTarget()
                    .padding(horizontal = spacing.md),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = entry.label,
                    style = DuaGenAITextStyles.meta,
                    color = if (active) colors.onBrandSoft
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}





/* ============================================================================
 *  AGENT HOME — the Teamily chat-list layout (agent-home-reference.jpg)
 *
 *  Header (avatar · badge + "Dua Gen AI" · plus) → filter + Search pill →
 *  ONE filled hero card (Dua Work) → canvas rows with no card boxes
 *  (Pinned · N → Dua Work ✓ + pinned chats, divider, Chats · N → listed chats) →
 *  floating 5-tab dock drawn OVER the list, so the last row sits under it.
 * ==========================================================================*/

/** Official pinned agent identity (Dua Work). Copy in UI reads from `strings.xml`. */
internal const val DUA_WORK_TITLE = "Dua Work"
/** Mirrors `R.string.dua_work_hero_subtitle`; the UI reads the resource. */
internal const val DUA_WORK_HERO_SUBTITLE = "[Custom Message]"
internal const val DUA_WORK_PINNED_SUBTITLE = "I'm Dua Work \u2014 the official agent of Dua Gen AI"

/**
 * The section header's leading glyph size and `CanvasChatRow`'s horizontal
 * padding used to live here as two `internal val`s. They are now
 * `sizes.iconSection` and `spacing.homeGutter` on the theme scales, so the screen has
 * one source for every measurement instead of a local constant that could drift
 * from the scale. The divider's inset is still derived from the icon size:
 * `gutter + iconSection + xs`.
 */

/**
 * Agent home's header, 1:1 with Teamily AI: 28dp rounded-square app badge +
 * "Dua Gen AI" centred · 44dp plus inside a 48dp target. There is no avatar
 * and no menu button: the drawer opens with a swipe from the left edge
 * (`gesturesEnabled` in `DuaGenAINavHost`), and TalkBack reaches it through
 * the bar's "Open menu" custom action. No Dua | Agent toggle here — the way
 * back to Dua is the drawer's "Dua" row.
 */
@Composable
private fun AgentHomeTopBar(
    onOpenDrawer: () -> Unit,
    onCreateAgent: () -> Unit,
    onNewGroup: () -> Unit,
) {
    val sizes = LocalDuaGenAISizes.current
    val spacing = LocalDuaGenAISpacing.current
    val palette = teamilyPalette()
    val openMenuCd = stringResource(R.string.home_open_menu_cd)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = spacing.homeGutter, end = spacing.homeGutter, top = spacing.smd, bottom = spacing.sm)
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction(openMenuCd) {
                        onOpenDrawer()
                        true
                    },
                )
            },
    ) {
        // CENTER — badge + app name. The row fills the bar and keeps 48dp clear
        // on both sides, so the title stays centred and a large font stops
        // before the avatar and the plus. 8dp between badge and name is the
        // measured gap, now named `spacing.smd`.
        Row(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .padding(horizontal = spacing.huge),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppBadge(size = sizes.iconXxl)
            Spacer(Modifier.width(spacing.smd))
            Text(
                text = stringResource(R.string.app_name),
                style = DuaGenAITextStyles.appTitle,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // RIGHT — 44dp green circle inside a 48dp hit box. Opens the real-action menu.
        var menuOpen by remember { mutableStateOf(false) }
        val newChatCd = stringResource(R.string.home_new_chat_cd)
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .size(sizes.touchTarget)
                .clickable(role = Role.Button) { menuOpen = true }
                .semantics { contentDescription = newChatCd },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(sizes.controlButton)
                    .teamilyRestingShadow(palette, CircleShape)
                    .clip(CircleShape)
                    .background(palette.plusFill),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Filled.Add,
                    contentDescription = null,
                    tint = palette.plusIcon,
                    modifier = Modifier.size(sizes.iconLg),
                )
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

/**
 * Dua home's body: a centred bot badge, a greeting and four quick starters.
 * Copy lives in `strings.xml` (`dua_home_greeting`, `dua_home_starter_*`).
 */
@Composable
private fun DuaHomeWelcome(
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val sizes = LocalDuaGenAISizes.current
    val spacing = LocalDuaGenAISpacing.current
    val starters = listOf(
        stringResource(R.string.dua_home_starter_explain),
        stringResource(R.string.dua_home_starter_email),
        stringResource(R.string.dua_home_starter_ideas),
        stringResource(R.string.dua_home_starter_plan),
    )
    // Box + centred Column: centred when it fits, scrollable when it does not
    // (small phones, large font scale, keyboard up).
    Box(modifier, contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.homeGutter),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BotBadge(sizes.avatarWelcome)
            Spacer(Modifier.height(spacing.md))
            Text(
                text = stringResource(R.string.dua_home_greeting),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(Modifier.height(spacing.sm))
            QuickActionChips(
                label = null,
                actions = starters,
                onPick = onPick,
                horizontalArrangement = Arrangement.spacedBy(spacing.smd, Alignment.CenterHorizontally),
            )
        }
    }
}

/**
 * The app badge: the panda mark, at [size]. The panda is already a circle
 * with transparent corners, so this does not add a green tile behind it.
 */
@Composable
private fun AppBadge(size: Dp) {
    PandaMark(size = size)
}

/**
 * Agent mode's search row: a 48dp circular filter button and a full-width
 * pill search bar (999dp). Borderless soft grey fills in light theme on the
 * white canvas, matching Teamily AI parity.
 *
 * FILTER — opens [HomeFilterSheetContent]; the active state (`filter != All`)
 * uses `brandSoft` / `onBrandSoft` and publishes `selected`.
 * SEARCH — live title/preview filter with a 48dp clear button when non-empty.
 */
@Composable
private fun SearchRow(
    modifier: Modifier = Modifier,
    query: String = "",
    onQueryChange: (String) -> Unit = {},
    filterActive: Boolean = false,
    onOpenFilter: () -> Unit = {},
) {
    val sizes = LocalDuaGenAISizes.current
    val spacing = LocalDuaGenAISpacing.current
    val colors = DuaGenAITheme.colors
    val palette = teamilyPalette()
    val filterCd = stringResource(R.string.filter)
    val searchCd = stringResource(R.string.home_search_placeholder)
    val clearCd = stringResource(R.string.home_search_clear_cd)

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        Box(
            modifier = Modifier
                .size(sizes.touchTarget)
                .clip(CircleShape)
                .background(if (filterActive) colors.brandSoft else palette.surfaceRecessed)
                .then(
                    if (palette.borderStrong == null) {
                        Modifier.border(
                            width = sizes.strokeThin,
                            color = if (filterActive) colors.brandSoft else palette.border,
                            shape = CircleShape,
                        )
                    } else {
                        Modifier
                    },
                )
                .clickable(role = Role.Button, onClick = onOpenFilter)
                .semantics {
                    contentDescription = filterCd
                    if (filterActive) selected = true
                },
            contentAlignment = Alignment.Center,
        ) {
            // Three centred bars, longest on top — the reference's filter glyph.
            val ink = if (filterActive) colors.onBrandSoft else MaterialTheme.colorScheme.onSurface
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

        Surface(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = sizes.touchTarget),
            shape = TeamilyShapes.capsule,
            color = palette.surfaceRecessed,
            border = if (palette.borderStrong == null) BorderStroke(sizes.strokeThin, palette.border) else null,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = sizes.touchTarget)
                    .padding(
                        start = spacing.md,
                        end = if (query.isNotEmpty()) spacing.xs else spacing.md,
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Filled.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(sizes.iconBase),
                )
                Spacer(Modifier.width(spacing.sm))
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    textStyle = DuaGenAITextStyles.searchPlaceholder.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_search_input")
                        .semantics { contentDescription = searchCd },
                    decorationBox = { innerTextField ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (query.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.home_search_placeholder),
                                    style = DuaGenAITextStyles.searchPlaceholder,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            innerTextField()
                        }
                    },
                )
                if (query.isNotEmpty()) {
                    IconButton(
                        onClick = { onQueryChange("") },
                        modifier = Modifier
                            .minTouchTarget()
                            .testTag("home_search_clear"),
                    ) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = clearCd,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(sizes.iconBase),
                        )
                    }
                }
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
                    FilterChip(
                        selected = entry == filter,
                        onClick = { onFilterChange(entry) },
                        modifier = Modifier
                            .minTouchTarget()
                            .semantics { contentDescription = chipCd },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = DuaGenAITheme.colors.brandSoft,
                            selectedLabelColor = DuaGenAITheme.colors.onBrandSoft,
                        ),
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
        Surface(
            onClick = onClear,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier
                .heightIn(min = sizes.touchTarget)
                .testTag("home_clear_filter_button"),
        ) {
            Box(
                modifier = Modifier.padding(horizontal = spacing.s20),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.artifacts_clear_filter_action),
                    style = DuaGenAITextStyles.actionLabel.copy(
                        fontWeight = FontWeight.Medium,
                    ),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * The ONE filled card on Agent home: the official Dua Work agent.
 *
 * `cardHeroColor` fill, 8dp corners, a soft floating shadow and the 0.97 press
 * scale. A fixed 75dp tall, 8dp from each screen edge, as in Teamily AI and the
 * approved Penpot Chats board. The 40dp avatar is the panda mark.
 */
@Composable
internal fun DuaWorkHeroCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sizes = LocalDuaGenAISizes.current
    val spacing = LocalDuaGenAISpacing.current
    val palette = teamilyPalette()
    val interactionSource = remember { MutableInteractionSource() }
    val haptic = LocalHapticFeedback.current
    val heroShape = TeamilyShapes.xs
    val lightCard = palette.borderStrong != null
    val heroTitle = stringResource(R.string.dua_work_title)
    val heroSubtitle = stringResource(R.string.dua_work_hero_subtitle)
    val heroCd = stringResource(R.string.home_hero_cd, heroTitle, heroSubtitle)
    // Light: soft 4dp shadow. Colors stay the palette's low-alpha tokens.
    // Dark keeps elevation 4dp and the reduced alphas already set below.
    val heroElevation = if (lightCard) palette.restingShadowElevation else sizes.elevationCard
    val heroAmbient = if (lightCard) {
        palette.restingShadowAmbient
    } else {
        palette.restingShadowAmbient.copy(alpha = 0.14f)
    }
    val heroSpot = if (lightCard) {
        palette.restingShadowSpot
    } else {
        palette.restingShadowSpot.copy(alpha = 0.20f)
    }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            // Teamily's card is a fixed 75dp; this stops the fill growing.
            .heightIn(min = sizes.heroMin, max = sizes.heroMax)
            .testTag("home_hero_card")
            .teamilyPressScale(interactionSource, targetScale = 0.97f)
            .shadow(
                elevation = heroElevation,
                shape = heroShape,
                clip = false,
                ambientColor = heroAmbient,
                spotColor = heroSpot,
            )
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
        border = BorderStroke(sizes.strokeHairline, palette.heroCardBorder),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ChatAvatar(
                ring = if (palette.borderStrong == null) palette.cardHeroColor else TeamilyMarks.paper,
                // The reference puts a verified badge on the hero avatar's
                // bottom-end rim, so the official agent reads as verified.
                miniBadge = true,
                size = sizes.avatarList,
                mini = { VerifiedCheck() },
            ) {
                PandaMark(size = sizes.avatarList)
            }
            Spacer(Modifier.width(spacing.smd))
            Column(Modifier.weight(1f)) {
                // The card carries the title only — no trailing label.
                Text(
                    text = heroTitle,
                    style = DuaGenAITextStyles.heroTitle,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("home_hero_title"),
                )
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
            // the title line once the backend sends Dua Work's last message.
        }
    }
}

/**
 * A circular avatar with an optional green mini-badge at its bottom-end.
 * The badge is ringed in [ring] (the surface behind it) so it reads as a badge.
 */
@Composable
private fun ChatAvatar(
    ring: Color,
    miniBadge: Boolean,
    size: Dp,
    mini: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val sizes = LocalDuaGenAISizes.current
    val spacing = LocalDuaGenAISpacing.current
    // The default badge is resolved HERE, not in the parameter list: a default
    // argument cannot read a composition local, so `sizes` is not in scope
    // there. Null means "use the standard badge".
    val badge: @Composable () -> Unit = mini ?: { AppBadge(size = sizes.avatarBadge) }
    val badgeSize = if (size > sizes.controlButton) sizes.avatarBadgeLg else sizes.avatarBadgeSm
    Box(Modifier.size(size + spacing.xs)) {
        Box(Modifier.align(Alignment.TopStart).size(size).clip(CircleShape)) { content() }
        if (miniBadge) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(badgeSize)
                    .clip(CircleShape)
                    .background(ring)
                    .padding(spacing.xxxs),
                contentAlignment = Alignment.Center,
            ) {
                badge()
            }
        }
    }
}

/**
 * Dua welcome avatar: the panda mark.
 */
@Composable
internal fun BotBadge(size: Dp) {
    PandaMark(size = size)
}

/**
 * Dua Work's official row avatar: the panda mark, at [size]. The panda
 * already fills the circle, so this does not add a green disc behind it.
 */
@Composable
internal fun SignalBotBadge(size: Dp) {
    PandaMark(size = size)
}

/**
 * One canvas row — no card box: avatar · title (+ verified ✓) / 1-line
 * subtitle · right-aligned time. 40dp avatar on the 16dp home gutter, 8dp to
 * the text, 76dp row pitch, as in Teamily AI and the Penpot Chats board.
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

@Composable
private fun EmptyChatsMessage(
    onStartChat: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    // Tagged because the drawer renders the same "No conversations yet"
    // string while closed, so a text lookup matches two nodes.
    Column(
        modifier
            .fillMaxWidth()
            .testTag("home_empty_chats_state"),
    ) {
        Text(
            text = stringResource(R.string.agent_no_conversations),
            style = DuaGenAITextStyles.emptyTitle,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(spacing.xs))
        Text(
            text = stringResource(R.string.home_empty_chats_body),
            style = DuaGenAITextStyles.emptyBody,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // The empty state used to be a dead end: it said "Chats you start will
        // appear here" and gave no way to start one. This is the same action
        // the header's "+" already runs (`onNewChat`), so there is one new-chat
        // path in the app, not two.
        Spacer(Modifier.height(spacing.lg))
        Surface(
            onClick = onStartChat,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.heightIn(min = sizes.touchTarget),
        ) {
            Box(
                modifier = Modifier.padding(horizontal = spacing.s20),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.home_empty_chats_action),
                    style = DuaGenAITextStyles.actionLabel.copy(
                        fontWeight = FontWeight.Medium,
                    ),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** The dark emerald green verified check with white tick next to "Dua Work", matching Teamily AI. */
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
 * The Dua Work hero card remains fixed at the top during scroll.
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
                    EmptyChatsMessage(
                        onStartChat = onStartChat,
                        modifier = emptyMod,
                    )
                }
            }
        }
    } else {
        LazyColumn(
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
                            EmptyChatsMessage(onStartChat = onStartChat)
                        }
                    }
                } else {
                    items(regularChats.size, key = { regularChats[it].id }) { index ->
                        val item = regularChats[index]
                        CanvasChatRow(
                            title = item.title,
                            subtitle = item.lastMessagePreview.ifBlank { tapToOpen },
                            time = item.lastMessageAt,
                            onClick = { onOpenListedChat(item.id, item.title) },
                        ) {
                            ChatAvatar(
                                ring = if (palette.borderStrong == null) palette.bgCanvas else TeamilyMarks.paper,
                                miniBadge = false,
                                size = sizes.avatarList,
                            ) {
                                PandaMark(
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
 * is absent when nothing is pinned. Dua Work is not repeated here: it lives on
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
                        title = item.title,
                        subtitle = item.lastMessagePreview.ifBlank { tapToOpen },
                        time = item.lastMessageAt,
                        onClick = { onOpenListedChat(item.id, item.title) },
                    ) {
                        ChatAvatar(
                            ring = if (palette.borderStrong == null) palette.bgCanvas else TeamilyMarks.paper,
                            miniBadge = false,
                            size = sizes.avatarList,
                        ) {
                            PandaMark(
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
            HorizontalDivider(
                modifier = Modifier
                    .padding(
                        start = dividerInset,
                        end = dividerInset,
                        top = spacing.sm,
                        bottom = spacing.xxs,
                    )
                    .testTag("home_section_divider"),
                thickness = sizes.strokeHairline,
                color = palette.border,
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
 * The floating bottom dock: a detached 999dp capsule (16dp side margin, 12dp
 * bottom margin) on `bottomnavBg`, 1dp `borderGradient` rim and a drop
 * shadow. Five tabs; the active one sits in a `navSelected` pill.
 *
 * Internal so the nav host can hand the SAME dock to the four tab screens
 * (Agents, Discover, Memory, Artifacts) through their `bottomBar` slot.
 */
@Composable
internal fun HomeBottomNav(
    selected: HomeTab,
    onSelect: (HomeTab) -> Unit,
    modifier: Modifier = Modifier,
    /**
     * Whether Space has unread updates. There is no real unread source yet, so
     * it defaults to false: no dot, and TalkBack says just "Space".
     * The dot sits on the glyph as an overlay, so hiding it changes no size.
     */
    hasUnreadSpace: Boolean = false,
    /** The Me tab's avatar photo. Null draws the panda mark. */
    userPhotoPath: String? = null,
) {
    val sizes = LocalDuaGenAISizes.current
    val spacing = LocalDuaGenAISpacing.current
    val palette = teamilyPalette()

    val lightDock = palette.borderStrong != null
    // Lower than the shared resting elevation, and tinted by the palette so
    // Light stays glassy. Dark uses the same tokens at a lower alpha.
    val dockElevation = if (lightDock) sizes.elevationDock else sizes.elevationCard
    val dockAmbient = if (lightDock) {
        palette.restingShadowAmbient
    } else {
        palette.restingShadowAmbient.copy(alpha = 0.12f)
    }
    val dockSpot = if (lightDock) {
        palette.restingShadowSpot
    } else {
        palette.restingShadowSpot.copy(alpha = 0.18f)
    }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            // Edge-to-edge: clear the gesture bar, then 4dp. A 12dp margin
            // sat the capsule about 12dp above the Teamily reference.
            .navigationBarsPadding()
            .padding(start = spacing.lg, end = spacing.lg, bottom = spacing.xs)
            .shadow(
                elevation = dockElevation,
                shape = TeamilyShapes.capsule,
                clip = false,
                ambientColor = dockAmbient,
                spotColor = dockSpot,
            ),
        shape = TeamilyShapes.capsule,
        color = palette.bottomnavBg,
        border = BorderStroke(sizes.strokeThin, palette.borderGradient),
    ) {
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
                val tint = if (active) palette.navSelectedContent
                else palette.iconIdle
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    // The capsule clip lives on a background layer only, so the
                    // Memory dot (which sits just outside the glyph) is not cut
                    // by the selected pill's rounded corner. The ripple is drawn
                    // in that clipped layer, so it keeps the capsule shape.
                    val interaction = remember { MutableInteractionSource() }
                    val haptic = LocalHapticFeedback.current
                    Box(
                        modifier = Modifier
                            .teamilyPressScale(interaction, targetScale = 0.97f)
                            .clickable(interactionSource = interaction, indication = null) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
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
                                .padding(horizontal = spacing.xs, vertical = spacing.sm)
                                .clip(TeamilyShapes.capsule)
                                .background(if (active) palette.navSelected else Color.Transparent)
                                .indication(interaction, LocalIndication.current),
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxHeight()
                                .padding(horizontal = spacing.xs, vertical = spacing.sm),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Box {
                                TabGlyph(
                                    tab = tab,
                                    tint = tint,
                                    strong = active,
                                    userPhotoPath = userPhotoPath,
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
 * One 24dp glyph per tab, drawn with [Canvas] (the kit ships
 * `material-icons-core` only). The preview page draws the same five shapes.
 *
 * The Me tab is the exception: it draws the user's own avatar photo in a
 * circle, falling back to the panda mark when no photo is saved.
 */
@Composable
private fun TabGlyph(
    tab: HomeTab,
    tint: Color,
    strong: Boolean = false,
    userPhotoPath: String? = null,
) {
    val sizes = LocalDuaGenAISizes.current
    // The chat list keeps Chats selected. That tab's glyph is the panda
    // mark, drawn untinted at 28dp.
    if (tab == HomeTab.Chats) {
        PandaMark(size = sizes.iconXxl)
        return
    }
    // Me is the user's face, not a drawn glyph: the same avatar the Profile
    // screen shows, at the dock's icon size.
    if (tab == HomeTab.Me) {
        ProfileOrCubeAvatar(
            photoPath = userPhotoPath,
            size = sizes.iconLg,
            contentDescription = "",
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
            // Drawn above as the panda mark. This branch is only for exhaustiveness.
            HomeTab.Chats -> Unit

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

            // Stacked layers: three rounded squares, each offset up and right
            // of the one below, so the stack reads as depth. This is the
            // reference's Space glyph.
            HomeTab.Space -> {
                val side = w * 0.50f
                val radius = w * 0.11f
                // Back to front: the lowest square is drawn first so the
                // nearer ones overlap it.
                for (i in 2 downTo 0) {
                    drawRoundRect(
                        color = tint,
                        topLeft = Offset(w * 0.10f + w * 0.07f * i, h * 0.10f + h * 0.11f * i),
                        size = androidx.compose.ui.geometry.Size(side, side),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius, radius),
                        style = stroke,
                    )
                }
            }

            // Drawn above as the avatar. This branch is only for exhaustiveness.
            HomeTab.Me -> Unit
        }
    }
}

// ---------------------------------------------------------------------------
// Agents & Discover dock tab destinations
// ---------------------------------------------------------------------------

/**
 * The Agents / Discover list card: `TeamilyShapes.card` on `bgSurface`, a 1dp
 * `border` edge and the resting glass shadow, with a leading [avatar], a title
 * and one subtitle line. The whole card is one 48dp+ button for TalkBack.
 */
@Composable
internal fun TeamilyListCard(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    avatar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    val spacing = LocalDuaGenAISpacing.current
    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = sizes.listCardMin)
            .teamilyRestingShadow(palette, TeamilyShapes.card),
        shape = TeamilyShapes.card,
        color = palette.bgSurface,
        border = BorderStroke(sizes.strokeThin, palette.border),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            avatar()
            Spacer(Modifier.width(spacing.md))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = DuaGenAITextStyles.rowTitle,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = DuaGenAITextStyles.snippet,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun AgentsScreen(
    modifier: Modifier = Modifier,
    agents: List<AgentItem> = emptyList(),
    /**
     * Load state for the roster. Null treats [agents] as already loaded, so
     * existing previews and tests keep working. The nav host passes the real
     * [AgentsUiState].
     */
    agentsState: AgentsUiState? = null,
    /** Retry a failed agents load. The host re-runs `load()`. */
    onRetry: () -> Unit = {},
    /** Sign-in path for a non-retryable (401/403) agents failure. */
    onSignIn: () -> Unit = {},
    /** Pull-to-refresh: the list stays visible while this is true. */
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    onCreateAgent: () -> Unit = {},
    /** The app's bottom dock. The nav host passes the shared [HomeBottomNav]. */
    bottomBar: @Composable () -> Unit = {},
    /** Opens the agent's thread on the shared `chat/{chatId}?title=` route. */
    onOpenChat: (chatId: String, title: String) -> Unit = { _, _ -> },
    /**
     * Hoisted sub-tab / search / sort. Null keeps the local `rememberSaveable`
     * copies, so previews and existing callers stay unchanged.
     */
    selectedTab: AgentsTab? = null,
    onSelectTab: ((AgentsTab) -> Unit)? = null,
    query: String? = null,
    onQueryChange: ((String) -> Unit)? = null,
    sort: AgentsSort? = null,
    onSortChange: ((AgentsSort) -> Unit)? = null,
    visibleAgents: List<AgentItem>? = null,
    /** Non-null shows the "Browse ready-made agents" row that opens the agent catalog. */
    onBrowseCatalog: (() -> Unit)? = null,
    /** Non-null shows one agent's schedules in place of the tab; the callbacks below drive it. */
    automations: AgentAutomationsUi? = null,
    /** Non-null makes each agent in the Automations tab open its schedules. */
    onOpenAutomations: ((AgentItem) -> Unit)? = null,
    onCloseAutomations: () -> Unit = {},
    onSaveTrigger: (AgentTriggerItem?, String, String, Boolean) -> Unit = { _, _, _, _ -> },
    onToggleTrigger: (AgentTriggerItem) -> Unit = {},
    onRunTrigger: (AgentTriggerItem) -> Unit = {},
    onDeleteTrigger: (AgentTriggerItem) -> Unit = {},
    /**
     * Non-null renders the Agent Teams sub-tab (team templates with Create)
     * for the current search query and list padding. Null keeps the empty
     * state, so previews and older callers stay unchanged.
     */
    teamsPane: (@Composable (query: String, contentPadding: PaddingValues) -> Unit)? = null,
    /**
     * Non-null (with [onOpenAutomations]) shows the Automations sub-tab:
     * My Automations, and the Work / Life starter templates.
     */
    myAutomations: MyAutomationsUi? = null,
    onLoadMyAutomations: () -> Unit = {},
    onToggleListedTrigger: (AgentTriggerItem) -> Unit = {},
    /** A starter template's prompt: opens a new schedule with it. */
    onStartTemplate: (String) -> Unit = {},
) {
    if (automations != null) {
        AgentAutomationsScreen(
            state = automations,
            onBack = onCloseAutomations,
            onSave = onSaveTrigger,
            onToggle = onToggleTrigger,
            onRun = onRunTrigger,
            onDelete = onDeleteTrigger,
            modifier = modifier,
        )
        return
    }
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    val effectiveAgentsState = agentsState ?: AgentsUiState.Loaded(agents)
    val agents = (effectiveAgentsState as? AgentsUiState.Loaded)?.agents.orEmpty()

    var localTab by rememberSaveable { mutableStateOf(AgentsTab.Agents) }
    var localQuery by rememberSaveable { mutableStateOf("") }
    var localSort by rememberSaveable { mutableStateOf(AgentsSort.Newest) }
    var filterOpen by rememberSaveable { mutableStateOf(false) }
    val selectedTabState = selectedTab ?: localTab
    val selectTab: (AgentsTab) -> Unit = onSelectTab ?: { localTab = it }
    val queryState = query ?: localQuery
    val changeQuery: (String) -> Unit = onQueryChange ?: { localQuery = it }
    val sortState = sort ?: localSort
    val changeSort: (AgentsSort) -> Unit = onSortChange ?: { localSort = it }

    val computedVisible = remember(agents, queryState, sortState) {
        val needle = queryState.trim()
        val matched = if (needle.isEmpty()) {
            agents
        } else {
            agents.filter { agent ->
                agent.name.contains(needle, ignoreCase = true) ||
                    agent.description.contains(needle, ignoreCase = true)
            }
        }
        when (sortState) {
            AgentsSort.Newest -> matched
            AgentsSort.Name -> matched.sortedBy { it.name.lowercase() }
        }
    }
    val visible = visibleAgents ?: computedVisible
    val listPadding = PaddingValues(
        start = spacing.lg,
        end = spacing.lg,
        top = spacing.lg,
        bottom = spacing.s108,
    )

    Scaffold(
        modifier = modifier,
        containerColor = palette.listCanvas,
        bottomBar = bottomBar,
        // The header applies its own `statusBarsPadding()`, so the Scaffold must
        // not add the system-bar inset a second time. IME (and the nav bar when
        // no dock is passed) are applied to the content below, not here.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { inner ->
        val density = LocalDensity.current
        val layoutDirection = LocalLayoutDirection.current
        val bottomPadding = with(density) {
            agentsContentBottomPx(
                imeBottomPx = WindowInsets.ime.getBottom(this),
                navigationBarBottomPx = WindowInsets.navigationBars.getBottom(this),
                scaffoldInnerBottomPx = inner.calculateBottomPadding().roundToPx(),
            ).toDp()
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = inner.calculateStartPadding(layoutDirection),
                    end = inner.calculateEndPadding(layoutDirection),
                    top = inner.calculateTopPadding(),
                    bottom = bottomPadding,
                ),
        ) {
            // The header band (Penpot Agents board): title and +, the three
            // sub-tabs and the search row on `listHeader`, then a 1dp line.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.listHeader)
                    .statusBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(Modifier.widthIn(max = MaxContentWidth).fillMaxWidth()) {
                    ListScreenHeader(
                        title = stringResource(R.string.agents_screen_title),
                        addCd = stringResource(R.string.agents_new_cd),
                        onAdd = onCreateAgent,
                    )
                    UnderlineTabs(
                        labels = listOf(
                            stringResource(R.string.agents_tab_agents),
                            stringResource(R.string.agents_tab_teams),
                            stringResource(R.string.agents_tab_automations),
                        ),
                        selectedIndex = AgentsTab.entries.indexOf(selectedTabState),
                        onSelect = { selectTab(AgentsTab.entries[it]) },
                    )
                    ListSearchRow(
                        query = queryState,
                        onQueryChange = changeQuery,
                        placeholder = stringResource(
                            if (selectedTabState == AgentsTab.Agents) R.string.agents_search_hint
                            else R.string.agents_search_hint_short,
                        ),
                        showFilter = selectedTabState == AgentsTab.Agents,
                        filterOpen = filterOpen,
                        onToggleFilter = { filterOpen = !filterOpen },
                    )
                    if (filterOpen && selectedTabState == AgentsTab.Agents) {
                        AgentsSortChips(
                            selected = sortState,
                            onSelect = {
                                changeSort(it)
                                filterOpen = false
                            },
                        )
                    }
                }
            }
            HorizontalDivider(thickness = sizes.strokeThin, color = palette.listDivider)

            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = onRefresh,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("agents_pull_to_refresh"),
                contentAlignment = Alignment.TopCenter,
            ) {
                Column(Modifier.widthIn(max = MaxContentWidth).fillMaxSize()) {
                    // Team templates do not depend on the agent roster, so the
                    // Agent Teams sub-tab shows them whatever the roster's state.
                    if (selectedTabState == AgentsTab.Teams && teamsPane != null) {
                        Box(Modifier.weight(1f).fillMaxWidth()) {
                            teamsPane(queryState, listPadding)
                        }
                    } else when (val load = effectiveAgentsState) {
                        is AgentsUiState.Loading -> if (selectedTabState == AgentsTab.Agents) {
                            ListLoadingState(
                                contentDescription = stringResource(R.string.agents_loading_cd),
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                testTag = "agents_loading",
                            )
                        } else {
                            AgentsSecondaryTab(selectedTabState, onCreateAgent)
                        }
                        is AgentsUiState.Error -> if (selectedTabState == AgentsTab.Agents) {
                            ListErrorState(
                                message = load.message,
                                onRetry = onRetry,
                                retryable = load.retryable,
                                onSignIn = onSignIn,
                                retryContentDescription = stringResource(R.string.agents_retry_cd),
                                signInContentDescription = stringResource(R.string.agents_sign_in_cd),
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                testTag = "agents_error",
                            )
                        } else {
                            AgentsSecondaryTab(selectedTabState, onCreateAgent)
                        }
                        is AgentsUiState.Loaded -> when (selectedTabState) {
                            AgentsTab.Agents -> {
                                if (onBrowseCatalog != null) {
                                    AgentCatalogEntryRow(onClick = onBrowseCatalog)
                                }
                                if (visible.isEmpty()) {
                                    AgentsEmptyState(
                                        modifier = Modifier.weight(1f),
                                        title = stringResource(
                                            if (agents.isEmpty()) R.string.public_profile_no_agents
                                            else R.string.agents_no_results_title,
                                        ),
                                        body = stringResource(
                                            if (agents.isEmpty()) R.string.agents_empty_body
                                            else R.string.agents_no_results_body,
                                        ),
                                        actionLabel = if (agents.isEmpty()) {
                                            stringResource(R.string.agents_empty_action)
                                        } else {
                                            null
                                        },
                                        onAction = onCreateAgent,
                                    )
                                } else {
                                    LazyColumn(
                                        modifier = Modifier.weight(1f).fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(spacing.s14),
                                        contentPadding = listPadding,
                                    ) {
                                        items(visible.size, key = { visible[it].id }) { idx ->
                                            val agent = visible[idx]
                                            AgentCard(
                                                agent = agent,
                                                onChat = { onOpenChat(agent.id, agent.name) },
                                            )
                                        }
                                    }
                                }
                            }

                            AgentsTab.Teams -> AgentsEmptyState(
                                modifier = Modifier.weight(1f),
                                title = stringResource(R.string.agents_teams_empty_title),
                                body = stringResource(R.string.agents_teams_empty_body),
                                actionLabel = stringResource(R.string.agents_teams_action),
                                onAction = onCreateAgent,
                            )

                            AgentsTab.Automations -> if (onOpenAutomations != null && myAutomations != null && agents.isNotEmpty()) {
                                AutomationsTabContent(
                                    agents = agents,
                                    state = myAutomations,
                                    query = queryState,
                                    contentPadding = listPadding,
                                    onLoad = onLoadMyAutomations,
                                    onOpenAgent = onOpenAutomations,
                                    onToggle = onToggleListedTrigger,
                                    onStartTemplate = onStartTemplate,
                                    modifier = Modifier.weight(1f).fillMaxWidth(),
                                )
                            } else {
                                AgentsEmptyState(
                                    modifier = Modifier.weight(1f),
                                    title = stringResource(R.string.agents_automations_empty_title),
                                    body = stringResource(R.string.agents_automations_empty_body),
                                    actionLabel = stringResource(R.string.agents_automations_action),
                                    onAction = onCreateAgent,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The row on the Agents tab that opens the agent catalog. At least 48dp tall. */
@Composable
private fun AgentCatalogEntryRow(onClick: () -> Unit) {
    val spacing = LocalDuaGenAISpacing.current
    val cd = stringResource(R.string.agent_catalog_browse_cd)
    Surface(
        shape = TeamilyShapes.md,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.lg, vertical = spacing.xs)
            .heightIn(min = MinTouchTarget)
            .clip(TeamilyShapes.md)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = cd }
            .testTag("agents_browse_catalog"),
    ) {
        Column(Modifier.padding(horizontal = spacing.lg, vertical = spacing.md)) {
            Text(
                text = stringResource(R.string.agent_catalog_browse_title),
                style = DuaGenAITextStyles.rowTitle,
            )
            Text(
                text = stringResource(R.string.agent_catalog_browse_body),
                style = DuaGenAITextStyles.snippet,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}

/**
 * Bottom inset for the Agents search field and list.
 *
 * [AgentsScreen] zeroes [Scaffold] system-bar insets so the header can apply
 * `statusBarsPadding()` itself. The dock already consumes the navigation bar,
 * so stacking IME padding on top of the Scaffold inner bottom would leave a
 * gap above the keyboard. Taking the largest of the IME, the navigation bar
 * (for previews or a missing dock) and the Scaffold inner bottom lifts the
 * search field and the last list items above the keyboard without that gap.
 */
internal fun agentsContentBottomPx(
    imeBottomPx: Int,
    navigationBarBottomPx: Int,
    scaffoldInnerBottomPx: Int,
): Int = maxOf(imeBottomPx, navigationBarBottomPx, scaffoldInnerBottomPx)

/**
 * A list screen's header row: the [title] on the left, optional [actions]
 * (the Space bell), and the filled green `+` (`plusFill` / `plusIcon`, the same
 * button as the Chats header). The circle is 44dp inside a 48dp touch target.
 * Used by Agents and Space.
 */
@Composable
internal fun ListScreenHeader(
    title: String,
    addCd: String,
    onAdd: () -> Unit,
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
        Box(
            modifier = Modifier
                .size(sizes.touchTarget)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onAdd)
                .semantics { contentDescription = addCd },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(sizes.controlButton)
                    .teamilyRestingShadow(palette, CircleShape)
                    .clip(CircleShape)
                    .background(palette.plusFill),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.Add,
                    contentDescription = null,
                    tint = palette.plusIcon,
                    modifier = Modifier.size(sizes.iconLg),
                )
            }
        }
    }
}

/**
 * The underline tab switcher used by the Agents and Discover headers. The
 * active label is bold with a `tabIndicator` bar as wide as the label; the
 * inactive ones stay `onSurfaceVariant` with a transparent bar so the row
 * never shifts.
 */
@Composable
internal fun UnderlineTabs(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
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
            Column(
                modifier = Modifier
                    .width(IntrinsicSize.Max)
                    .heightIn(min = sizes.touchTarget)
                    .clickable(role = Role.Button, onClick = { onSelect(index) })
                    .semantics {
                        contentDescription = label
                        this.selected = active
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = label,
                    style = DuaGenAITextStyles.tabLabel.copy(
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    ),
                    color = if (active) {
                        MaterialTheme.colorScheme.onBackground
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                )
                Spacer(Modifier.height(spacing.xs))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(sizes.strokeBarThick)
                        .clip(CircleShape)
                        .background(if (active) palette.tabIndicator else Color.Transparent),
                )
            }
        }
    }
}

/**
 * The filled capsule search field (`searchFill`) used by the Agents and
 * Discover headers, plus an optional bare sliders button ([showFilter]) and
 * an optional bare `+` ([onAdd]). The field is a real input: it live-filters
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
    onAdd: (() -> Unit)? = null,
    addCd: String = "",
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
                end = if (trailing != null) spacing.lg else if (showFilter || onAdd != null) spacing.s12 else spacing.lg,
                top = spacing.smd,
                bottom = spacing.s12,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            modifier = Modifier
                .weight(1f)
                .height(sizes.touchTarget),
            shape = TeamilyShapes.capsule,
            color = palette.searchFill,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = spacing.lg),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(sizes.iconXl),
                )
                Spacer(Modifier.width(spacing.smd))
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = DuaGenAITextStyles.fieldText.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    modifier = Modifier
                        .weight(1f)
                        .semantics { contentDescription = placeholder },
                    decorationBox = { innerTextField ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (query.isEmpty()) {
                                Text(
                                    text = placeholder,
                                    style = DuaGenAITextStyles.fieldText,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            innerTextField()
                        }
                    },
                )
            }
        }
        if (showFilter) {
            Spacer(Modifier.width(spacing.smd))
            Box(
                modifier = Modifier
                    .size(sizes.touchTarget)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onToggleFilter)
                    .semantics {
                        contentDescription = filterCd
                        if (filterOpen) selected = true
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.Tune,
                    contentDescription = null,
                    tint = if (filterOpen) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    modifier = Modifier.size(sizes.iconXl),
                )
            }
        }
        if (onAdd != null) {
            Box(
                modifier = Modifier
                    .size(sizes.touchTarget)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onAdd)
                    .semantics { contentDescription = addCd },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.Add,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(sizes.iconXl),
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(spacing.xs))
            trailing()
        }
    }
}

/** The sort chips the filter button reveals. */
@Composable
private fun AgentsSortChips(
    selected: AgentsSort,
    onSelect: (AgentsSort) -> Unit,
) {
    val sizes = LocalDuaGenAISizes.current
    val spacing = LocalDuaGenAISpacing.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = spacing.lg, end = spacing.lg, bottom = spacing.smd),
        horizontalArrangement = Arrangement.spacedBy(spacing.smd),
    ) {
        AgentsSort.entries.forEach { option ->
            val active = option == selected
            val label = when (option) {
                AgentsSort.Newest -> stringResource(R.string.agents_sort_newest)
                AgentsSort.Name -> stringResource(R.string.agents_sort_name)
            }
            Surface(
                onClick = { onSelect(option) },
                shape = CircleShape,
                color = if (active) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                border = BorderStroke(sizes.strokeThin, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.heightIn(min = sizes.touchTarget),
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = spacing.lg),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = DuaGenAITextStyles.chipLabel.copy(
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        ),
                        color = if (active) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * An agent's avatar: a pastel `avatarTints` circle, picked from [seed] so one
 * agent keeps its colour, with the outlined robot glyph in `tileInk`.
 */
@Composable
internal fun AgentTintAvatar(seed: String, size: Dp, modifier: Modifier = Modifier) {
    val palette = teamilyPalette()
    val tints = palette.avatarTints
    val tint = tints[Math.floorMod(seed.hashCode(), tints.size)]
    // [modifier] comes last so a ring (`border`) draws over the tint.
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(tint)
            .then(modifier),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Outlined.SmartToy,
            contentDescription = null,
            tint = palette.tileInk,
            modifier = Modifier.size(size * 0.45f),
        )
    }
}

/**
 * One agent card (Penpot Agents board): `listCard` with a 1dp `listCardEdge`,
 * a 48dp pastel avatar, the name and a two-line description, and an outlined
 * "Chat" pill (40dp inside a 48dp target).
 */
@Composable
private fun AgentCard(
    agent: AgentItem,
    onChat: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    val chatCd = stringResource(R.string.agents_chat_cd, agent.name)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = TeamilyShapes.lg,
        color = palette.listCard,
        border = BorderStroke(sizes.strokeThin, palette.listCardEdge),
    ) {
        Row(
            modifier = Modifier.padding(start = spacing.s14, end = spacing.smd, top = spacing.lg, bottom = spacing.lg),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AgentTintAvatar(
                seed = agent.id,
                size = sizes.avatarCard,
                modifier = Modifier.semantics { contentDescription = agent.name },
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = spacing.s12),
            ) {
                Text(
                    text = agent.name,
                    style = DuaGenAITextStyles.cardTitle,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = agent.description.ifBlank { stringResource(R.string.agents_mode_label, agent.mode) },
                    style = DuaGenAITextStyles.cardBody,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            ListPillButton(
                label = stringResource(R.string.agents_chat_action),
                onClick = onChat,
                contentDescription = chatCd,
            )
        }
    }
}

/**
 * The outlined pill on a list card ("Chat", "Create"): `pillFill` with a 1dp
 * `pillEdge`, 40dp tall inside a 48dp touch target.
 */
@Composable
internal fun ListPillButton(
    label: String,
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    Box(
        modifier = modifier
            .heightIn(min = sizes.touchTarget)
            .clip(TeamilyShapes.capsule)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = TeamilyShapes.capsule,
            color = palette.pillFill,
            border = BorderStroke(sizes.strokeThin, palette.pillEdge),
            modifier = Modifier.height(sizes.pillButton),
        ) {
            Box(
                modifier = Modifier.padding(horizontal = spacing.lg),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = DuaGenAITextStyles.actionLabel.copy(fontWeight = FontWeight.SemiBold),
                    color = if (enabled) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * A centred empty state: a title, one supporting line and an optional quick
 * action. Used by the empty agent list and by the Teams / Automations tabs.
 */
@Composable
private fun AgentsEmptyState(
    title: String,
    body: String,
    actionLabel: String?,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.xxxl, vertical = spacing.huge),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = title,
            style = DuaGenAITextStyles.cardTitle,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(spacing.sm))
        Text(
            text = body,
            style = DuaGenAITextStyles.cardBody,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (actionLabel != null) {
            Spacer(Modifier.height(spacing.lg))
            Surface(
                onClick = onAction,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.heightIn(min = sizes.touchTarget),
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = spacing.s20),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = actionLabel,
                        style = DuaGenAITextStyles.actionLabel.copy(
                            fontWeight = FontWeight.Medium,
                        ),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** The two Discover sub-tabs (Penpot Discover board). */
enum class DiscoverTab { Following, Feeds }

/**
 * The Discover tab (Penpot Discover board): a header band with the title, the
 * Following / Feeds tabs and a search row with filter and `+`; under it a row
 * of ready-made agents from the agent catalog, then the feed.
 *
 * The backend has no public posts yet (owner's choice, 5 Dec 2026): Feeds
 * shows the owner's own saved artifacts as large cards, and Following says
 * there is nothing to show. Search filters both the agents and the feed; the
 * filter sheet picks an artifact type.
 */
@Composable
fun DiscoverScreen(
    modifier: Modifier = Modifier,
    /** The app's bottom dock. The nav host passes the shared [HomeBottomNav]. */
    bottomBar: @Composable () -> Unit = {},
    /** The owner's artifacts; null while they load. */
    artifacts: List<ArtifactItem>? = emptyList(),
    /** Why the artifacts could not load, or null. */
    artifactsError: String? = null,
    onRetryArtifacts: () -> Unit = {},
    /** The agent catalog behind the agents row; null hides the row (previews). */
    catalogRepository: AgentsRepository? = null,
    /** Opens a thread on the shared chat route (a catalog agent's Chat). */
    onOpenChat: (chatId: String, title: String) -> Unit = { _, _ -> },
    /** The header `+`: starts a new chat, where artifacts are made. */
    onNewChat: () -> Unit = {},
    onFetchVersions: suspend (String) -> List<ArtifactVersionItem> = { emptyList() },
    onRevise: suspend (String, String) -> Pair<ArtifactItem, ArtifactVersionItem>? = { _, _ -> null },
    onFetchFileUrl: suspend (String) -> String? = { null },
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    var tab by rememberSaveable { mutableStateOf(DiscoverTab.Feeds) }
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(ArtifactFilter.All) }
    var filterOpen by rememberSaveable { mutableStateOf(false) }
    var openedId by rememberSaveable { mutableStateOf<String?>(null) }
    val urlOpener = rememberUrlOpener()
    val catalog = catalogRepository?.let { rememberAgentCatalogState(it) }
    var profileFor by remember { mutableStateOf<AgentCatalogItem?>(null) }
    LaunchedEffect(query) { catalog?.onQueryChange(query) }

    val feed = remember(artifacts, query, filter) {
        artifacts?.filter { filter.matches(it, bookmarked = it.saved) && matchesArtifactQuery(it, query) }
    }

    Scaffold(
        modifier = modifier,
        containerColor = palette.listCanvas,
        bottomBar = bottomBar,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { inner ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.listHeader)
                    .statusBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(Modifier.widthIn(max = MaxContentWidth).fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.discover_screen_title),
                        style = DuaGenAITextStyles.screenTitle,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier
                            .padding(start = spacing.lg, end = spacing.lg, top = spacing.lg, bottom = spacing.s12)
                            .heightIn(min = sizes.controlButton)
                            .semantics { heading() },
                    )
                    UnderlineTabs(
                        labels = listOf(
                            stringResource(R.string.discover_tab_following),
                            stringResource(R.string.discover_tab_feeds),
                        ),
                        selectedIndex = tab.ordinal,
                        onSelect = { tab = DiscoverTab.entries[it] },
                    )
                    ListSearchRow(
                        query = query,
                        onQueryChange = { query = it },
                        placeholder = stringResource(R.string.discover_search_hint),
                        showFilter = true,
                        filterOpen = filter != ArtifactFilter.All,
                        onToggleFilter = { filterOpen = true },
                        filterCd = stringResource(R.string.discover_filter_cd),
                        onAdd = onNewChat,
                        addCd = stringResource(R.string.discover_new_cd),
                    )
                }
            }
            HorizontalDivider(thickness = sizes.strokeThin, color = palette.listDivider)

            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                LazyColumn(
                    modifier = Modifier
                        .widthIn(max = MaxContentWidth)
                        .fillMaxSize()
                        .testTag("discover_list"),
                    contentPadding = PaddingValues(top = spacing.lg, bottom = spacing.s108),
                    verticalArrangement = Arrangement.spacedBy(spacing.lg),
                ) {
                    if (catalog != null && catalog.items.isNotEmpty()) {
                        item(key = "agents") {
                            DiscoverAgentsRow(agents = catalog.items, onOpen = { profileFor = it })
                        }
                    }
                    when {
                        tab == DiscoverTab.Following -> item(key = "following_empty") {
                            DiscoverEmpty(
                                title = stringResource(R.string.discover_no_posts_title),
                                body = stringResource(R.string.discover_no_posts_body),
                            )
                        }
                        artifactsError != null -> item(key = "error") {
                            ListErrorState(
                                message = artifactsError,
                                onRetry = onRetryArtifacts,
                                retryContentDescription = stringResource(R.string.discover_retry_cd),
                                signInContentDescription = stringResource(R.string.discover_retry_cd),
                                modifier = Modifier.fillMaxWidth().padding(spacing.lg),
                                testTag = "discover_error",
                            )
                        }
                        feed == null -> item(key = "loading") {
                            ListLoadingState(
                                contentDescription = stringResource(R.string.discover_loading_cd),
                                modifier = Modifier.fillMaxWidth().padding(spacing.xxl),
                                testTag = "discover_loading",
                            )
                        }
                        feed.isEmpty() -> item(key = "feed_empty") {
                            DiscoverEmpty(
                                title = stringResource(R.string.discover_no_posts_title),
                                body = stringResource(
                                    if (artifacts.isNullOrEmpty()) R.string.discover_feed_empty_body
                                    else R.string.discover_no_posts_body,
                                ),
                            )
                        }
                        else -> items(feed, key = { it.id }) { artifact ->
                            DiscoverFeedCard(
                                artifact = artifact,
                                onOpen = { openedId = artifact.id },
                                modifier = Modifier.padding(horizontal = spacing.lg),
                            )
                        }
                    }
                }
            }
        }
    }

    if (filterOpen) {
        ModalBottomSheet(onDismissRequest = { filterOpen = false }) {
            DiscoverFilterSheet(
                selected = filter,
                onSelect = {
                    filter = it
                    filterOpen = false
                },
            )
        }
    }
    artifacts?.firstOrNull { it.id == openedId }?.let { artifact ->
        ArtifactRevisionSheet(
            artifact = artifact,
            onDismiss = { openedId = null },
            onFetchVersions = { onFetchVersions(artifact.id) },
            onRevise = { instruction -> onRevise(artifact.id, instruction) },
            onOpenFile = if (artifact.filePath != null) {
                { onFetchFileUrl(artifact.id)?.let { urlOpener.open(it) } == true }
            } else null,
        )
    }
    if (catalog != null && catalogRepository != null) {
        profileFor?.let { agent ->
            AgentCatalogDetailsSheet(
                agent = catalog.items.firstOrNull { it.slug == agent.slug } ?: agent,
                repository = catalogRepository,
                busy = agent.slug in catalog.busySlugs,
                onChat = { item ->
                    catalog.startChat(item) { id, name ->
                        profileFor = null
                        onOpenChat(id, name)
                    }
                },
                onDismiss = { profileFor = null },
            )
        }
    }
}

/** The horizontal row of catalog agents: a 60dp pastel avatar over a one-line name. */
@Composable
private fun DiscoverAgentsRow(agents: List<AgentCatalogItem>, onOpen: (AgentCatalogItem) -> Unit) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    LazyRow(
        modifier = Modifier.fillMaxWidth().testTag("discover_agents_row"),
        contentPadding = PaddingValues(horizontal = spacing.s12),
        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        items(agents, key = { it.slug }) { agent ->
            val cd = stringResource(R.string.discover_agent_cd, agent.name)
            Column(
                modifier = Modifier
                    .width(sizes.discoverAgent)
                    .clip(TeamilyShapes.md)
                    .clickable(role = Role.Button, onClick = { onOpen(agent) })
                    .semantics(mergeDescendants = true) { contentDescription = cd }
                    .padding(vertical = spacing.xs),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                AgentTintAvatar(seed = agent.slug, size = sizes.discoverAvatar)
                Spacer(Modifier.height(spacing.sm))
                Text(
                    text = agent.name,
                    style = DuaGenAITextStyles.chatRowTime,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * One feed card: a three-colour stripe, the dark hero with the type eyebrow,
 * the title, the preview (or the image) and the date and type, then the title
 * again on the card's light footer. The whole card opens the artifact.
 */
@Composable
private fun DiscoverFeedCard(artifact: ArtifactItem, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    val cd = stringResource(R.string.artifacts_row_cd, artifact.title, artifact.type)
    val eyebrow = listOf(
        stringResource(discoverKindLabel(artifact)),
        stringResource(if (artifact.source == "chat") R.string.discover_source_chat else R.string.discover_source_saved),
    ).joinToString(" · ").uppercase()
    Surface(
        onClick = onOpen,
        modifier = modifier
            .fillMaxWidth()
            .testTag("discover_card_${artifact.id}")
            .semantics { contentDescription = cd },
        shape = TeamilyShapes.lg,
        color = palette.listCard,
        border = BorderStroke(sizes.strokeThin, palette.listCardEdge),
    ) {
        Column {
            Row(Modifier.fillMaxWidth().height(sizes.strokeBarThick + sizes.strokeBar)) {
                Box(Modifier.weight(1f).fillMaxHeight().background(palette.signalGreen))
                Box(Modifier.weight(1f).fillMaxHeight().background(palette.feedAccent))
                Box(Modifier.weight(2f).fillMaxHeight().background(palette.tileRed))
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.feedHero)
                    .padding(horizontal = spacing.s20, vertical = spacing.xxl),
                verticalArrangement = Arrangement.spacedBy(spacing.lg),
            ) {
                Row(
                    modifier = Modifier
                        .clip(TeamilyShapes.capsule)
                        .background(palette.feedAccentSoft)
                        .border(sizes.strokeThin, palette.feedAccent.copy(alpha = 0.4f), TeamilyShapes.capsule)
                        .padding(horizontal = spacing.s12, vertical = spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(spacing.smd).clip(CircleShape).background(palette.feedAccent))
                    Spacer(Modifier.width(spacing.smd))
                    Text(
                        text = eyebrow,
                        style = DuaGenAITextStyles.eyebrow,
                        color = palette.feedAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = artifact.title,
                    style = DuaGenAITextStyles.feedTitle,
                    color = palette.feedHeroText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (artifact.thumbnailUrl != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(TeamilyShapes.md)
                            .background(palette.feedAccentSoft),
                    ) {
                        ArtifactThumbnail(artifact, Modifier.fillMaxSize())
                    }
                } else if (artifact.preview.isNotBlank()) {
                    Text(
                        text = artifact.preview,
                        style = DuaGenAITextStyles.cardBody,
                        color = palette.feedHeroMuted,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.lg)) {
                    if (artifact.timestamp.isNotBlank()) {
                        DiscoverMeta(stringResource(R.string.discover_meta_date), artifact.timestamp)
                    }
                    if (artifact.type.isNotBlank()) {
                        DiscoverMeta(stringResource(R.string.discover_meta_type), artifact.type)
                    }
                }
            }
            Text(
                text = artifact.title,
                style = DuaGenAITextStyles.cardTitle,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = spacing.lg, vertical = spacing.s12),
            )
        }
    }
}

/** A small label over a bold value, on the feed card's hero. */
@Composable
private fun DiscoverMeta(label: String, value: String) {
    val palette = teamilyPalette()
    Column {
        Text(text = label.uppercase(), style = DuaGenAITextStyles.meta, color = palette.feedHeroMuted, maxLines = 1)
        Text(
            text = value,
            style = DuaGenAITextStyles.actionLabel.copy(fontWeight = FontWeight.Bold),
            color = palette.feedHeroText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The eyebrow name of an artifact's kind (falls back to its type label). */
private fun discoverKindLabel(artifact: ArtifactItem): Int = when (artifact.kind.ifBlank { artifact.type.lowercase() }) {
    "website", "webpage" -> R.string.discover_kind_website
    "document" -> R.string.discover_kind_document
    "image" -> R.string.discover_kind_image
    "code" -> R.string.discover_kind_code
    "data" -> R.string.discover_kind_data
    else -> R.string.discover_kind_other
}

/** "No posts found" and one line under it, centred. */
@Composable
private fun DiscoverEmpty(title: String, body: String) {
    val spacing = LocalDuaGenAISpacing.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.xxxl, vertical = spacing.huge),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = title,
            style = DuaGenAITextStyles.cardTitle,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(spacing.xs))
        Text(
            text = body,
            style = DuaGenAITextStyles.cardBody,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** The Filters sheet: "Category" and one chip per artifact type; the active chip on `navSelected`. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DiscoverFilterSheet(selected: ArtifactFilter, onSelect: (ArtifactFilter) -> Unit) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = spacing.xxl, end = spacing.xxl, bottom = spacing.xxxl),
        verticalArrangement = Arrangement.spacedBy(spacing.s12),
    ) {
        Text(
            text = stringResource(R.string.discover_filters_title),
            style = DuaGenAITextStyles.screenTitle,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = stringResource(R.string.discover_filters_category),
            style = DuaGenAITextStyles.chipLabel.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
            modifier = Modifier.selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            ArtifactFilter.entries.forEach { option ->
                val active = option == selected
                Box(
                    modifier = Modifier
                        .heightIn(min = sizes.touchTarget)
                        .clip(TeamilyShapes.capsule)
                        .selectable(selected = active, role = Role.RadioButton, onClick = { onSelect(option) })
                        .testTag("discover_filter_${option.name}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .height(sizes.pillButton)
                            .clip(TeamilyShapes.capsule)
                            .background(if (active) palette.navSelected else Color.Transparent)
                            .padding(horizontal = spacing.s14),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = option.label,
                            style = DuaGenAITextStyles.tabLabel.copy(fontWeight = FontWeight.SemiBold),
                            color = if (active) palette.navSelectedContent else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.AgentsSecondaryTab(selectedTab: AgentsTab, onCreateAgent: () -> Unit) {
    when (selectedTab) {
        AgentsTab.Agents -> Unit
        AgentsTab.Teams -> AgentsEmptyState(
            modifier = Modifier.weight(1f),
            title = stringResource(R.string.agents_teams_empty_title),
            body = stringResource(R.string.agents_teams_empty_body),
            actionLabel = stringResource(R.string.agents_teams_action),
            onAction = onCreateAgent,
        )
        AgentsTab.Automations -> AgentsEmptyState(
            modifier = Modifier.weight(1f),
            title = stringResource(R.string.agents_automations_empty_title),
            body = stringResource(R.string.agents_automations_empty_body),
            actionLabel = stringResource(R.string.agents_automations_action),
            onAction = onCreateAgent,
        )
    }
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
            Button(
                onClick = if (retryable) onRetry else onSignIn,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .semantics { contentDescription = actionCd },
                shape = DuaGenAITheme.shapes.pill,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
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

@Preview(name = "Agents \u2014 light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun AgentsLight() = DuaGenAITheme(darkTheme = false) {
    AgentsScreen(agents = previewAgents)
}

@Preview(name = "Agents \u2014 dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun AgentsDark() = DuaGenAITheme(darkTheme = true) {
    AgentsScreen(agents = previewAgents)
}

/** Sample rows for the Agents previews only; never rendered in the app. */
private val previewAgents = listOf(
    AgentItem(
        id = "preview-content-creator",
        name = "Content Creator",
        description = "Writes posts, captions and long-form drafts in your voice.",
    ),
    AgentItem(
        id = "preview-image-prompt",
        name = "Image Prompt Engineer",
        description = "Turns a rough idea into a precise image prompt.",
    ),
    AgentItem(
        id = "preview-visual-storyteller",
        name = "Visual Storyteller",
        description = "Builds a shot list and a storyboard from a brief.",
    ),
    AgentItem(
        id = "preview-short-video",
        name = "Short-Video Editing",
        description = "Cuts a long clip into short vertical edits.",
    ),
    AgentItem(
        id = "preview-frontend",
        name = "Frontend Developer",
        description = "Scaffolds screens and components from a spec.",
    ),
)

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

@Preview(name = "Agents — loading — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun AgentsLoadingLight() = DuaGenAITheme(darkTheme = false) {
    AgentsScreen(agentsState = AgentsUiState.Loading)
}

@Preview(name = "Agents — loading — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun AgentsLoadingDark() = DuaGenAITheme(darkTheme = true) {
    AgentsScreen(agentsState = AgentsUiState.Loading)
}

@Preview(name = "Agents — error — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun AgentsErrorLight() = DuaGenAITheme(darkTheme = false) {
    AgentsScreen(agentsState = AgentsUiState.Error("Agents load nahi ho paye."))
}

@Preview(name = "Agents — error — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun AgentsErrorDark() = DuaGenAITheme(darkTheme = true) {
    AgentsScreen(agentsState = AgentsUiState.Error("Agents load nahi ho paye."))
}

@Preview(name = "Discover \u2014 light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun DiscoverLight() = DuaGenAITheme(darkTheme = false) { DiscoverScreen() }

@Preview(name = "Discover \u2014 dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun DiscoverDark() = DuaGenAITheme(darkTheme = true) { DiscoverScreen() }