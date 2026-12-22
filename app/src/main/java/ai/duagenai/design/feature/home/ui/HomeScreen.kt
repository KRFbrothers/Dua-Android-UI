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


package ai.duagenai.design.feature.home.ui

import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import android.content.Intent
import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.MaxContentWidth
import ai.duagenai.design.core.designsystem.TeamilyMarks
import ai.duagenai.design.core.designsystem.TeamilyMotion
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.TeamilyStroke
import ai.duagenai.design.core.designsystem.rememberReduceMotion
import ai.duagenai.design.core.designsystem.frostedChromeShadow
import ai.duagenai.design.core.designsystem.frostedGlassBorder
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.designsystem.teamilyPressScale
import ai.duagenai.design.core.ui.DuaSmartOrbState
import ai.duagenai.design.core.ui.DuaWaveFoldOrb
import ai.duagenai.design.core.ui.HUB_ARTIFACT_LIMIT
import ai.duagenai.design.core.ui.HubResolvedSection
import ai.duagenai.design.core.ui.HubTaskStateIcon
import ai.duagenai.design.core.ui.hubTaskStatus
import ai.duagenai.design.core.ui.hubOpenTasks
import ai.duagenai.design.core.ui.hubResolvedTasks
import ai.duagenai.design.core.ui.ChatBar
import ai.duagenai.design.core.ui.DuaDivider
import ai.duagenai.design.core.ui.rememberDictation
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.ui.graphics.Brush
import ai.duagenai.design.core.data.taskNeedsOwner
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.runtime.derivedStateOf
import ai.duagenai.design.core.ui.Monogram
import ai.duagenai.design.core.ui.DuaMenuCircle
import ai.duagenai.design.core.ui.DuaProfileMonogram
import ai.duagenai.design.core.ui.DuaTopBarCapsule
import ai.duagenai.design.core.ui.DuaTopBarCapsuleButton
import ai.duagenai.design.core.designsystem.DuagenAITileMint
import ai.duagenai.design.core.designsystem.DuagenAIInk
import ai.duagenai.design.core.ui.DuaAlertDialog
import ai.duagenai.design.core.ui.DuaBadgedAvatar
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.DuaChip
import ai.duagenai.design.core.ui.DuaEmptyIcon
import ai.duagenai.design.core.ui.DuaEmptyState
import ai.duagenai.design.core.common.DuaFeatures
import ai.duagenai.design.core.ui.DuaIconButton
import ai.duagenai.design.core.ui.DuaSearchField
import ai.duagenai.design.core.ui.DuaSheet
import ai.duagenai.design.core.ui.minTouchTarget
import ai.duagenai.design.core.ui.rememberDuaHaptics
import ai.duagenai.design.core.model.ConversationItem
import ai.duagenai.design.core.model.ArtifactItem
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.feature.tasks.ui.DuaTaskAction
import ai.duagenai.design.core.data.ConversationsUiState
import ai.duagenai.design.core.ui.DuaMark
import ai.duagenai.design.nav.DUA_THREAD_TITLE
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import java.util.Calendar
import ai.duagenai.design.core.common.formatChatTime
import ai.duagenai.design.core.ui.FilterBarsGlyph
import ai.duagenai.design.core.ui.ListErrorState
import ai.duagenai.design.core.ui.ListLoadingState
import ai.duagenai.design.core.ui.VerifiedCheck
import ai.duagenai.design.core.common.LocalFailedChatIds
import ai.duagenai.design.core.common.chatPreviewText
import ai.duagenai.design.core.ui.DuaIcons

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
 *      • bottom: one collapsed "Message Dua AI" pill (plus · placeholder · action
 *        orb). The agent tools (Skills, MCP Tools, the `+` sheet) are
 *        drawn only under a thread, never here.
 *      • NO agent-related entry point of any kind. Not a row, not a badge, not
 *        a tab. Dua does not manage agents.
 *
 *    AGENT MODE (agent-home-reference.jpg — the Teamily chat-list home)
 *      • top bar: 48dp circular user avatar (opens the drawer) · brand app
 *        badge + bold "Dua Gen AI" · 48dp circular plus (New chat). NO
 *        Dua | Agent toggle here: the drawer's "Dua" row switches back.
 *      • search row: 48dp circular filter button + full-width "Search" pill
 *      • ONE filled hero card: Dua AI (cardHeroColor);
 *        tapping it opens the Dua AI thread
 *      • canvas rows with no card boxes: "Pinned · 1" → Dua AI ✓, a thin
 *        divider, then "Chats · N"; both section headers collapse
 *      • bottom: floating capsule dock drawn over the list, as in the reference.
 *
 *  Everything visual comes from the kit's own tokens — Dua Green, Lato,
 *  the 22dp card radius, the 4dp spacing grid. The mockups' purple (#7C3AED) and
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

/**
 * One conversation in a list (the drawer's history). The type stays while the
 * app ships no fake conversations: both the drawer and Agent home render the
 * honest empty state until a real chat exists to put in a row.
 */

/**
 * The home destinations, laid out as the owner's Duet touch guide (mind map,
 * 19 Dec 2026): the dock capsule holds Chats ([Dua]), [Tasks] and Canvases
 * ([Space]); the dock circle is Agents chats ([Chats]); [Managed] (Agents) is
 * the robot button in the Dua home top bar, not a dock tab.
 */
enum class HomeTab(@param:StringRes val labelRes: Int) {
    /** The Dua AI home (greeting, composer), labelled "Chats". Same route as [Chats]; the mode tells them apart. */
    Dua(R.string.home_tab_dua),
    /** The Tasks screen (`DuaNavKey.Tasks`). */
    Tasks(R.string.home_tab_tasks),
    /**
     * The artifact library, labelled "Canvases" in the dock; the screen
     * behind it is still [ArtifactsScreen] and its route is still `artifacts`.
     */
    Space(R.string.home_tab_space),
    /** The agent chats list, labelled "Agents chats": the dock's circle. */
    Chats(R.string.home_tab_chats),
    /** The Agents screen, opened from the top bar's robot button. */
    Managed(R.string.home_tab_agents),
}

@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    /** Opens the sidebar drawer. The host owns the drawer state. */
    onOpenDrawer: () -> Unit = {},
    /** Opens Settings from Dua home's top-right settings circle. */
    onOpenSettings: () -> Unit = {},
    /**
     * Current assistant mode. Hoisted so it survives configuration changes.
     * The app launches into Dua home. The dock's Dua and Chats tabs and the
     * drawer's mode switch change it; the host applies the change.
     */
    mode: HomeMode = HomeMode.Dua,
    /** Kept for backward compatibility; Me opens from the Sidebar footer. */
    @Suppress("UNUSED_PARAMETER")
    onOpenMe: () -> Unit = {},
    /** Empty Chats list: "Start a chat" opens a new Dua thread. */
    onNewChat: () -> Unit = {},
    /** Bottom navigation. Only Chats / Managed / Space have screens. */
    onSelectTab: (HomeTab) -> Unit = {},
    /**
     * Opens Dua AI's thread. Used by the Smart Pill orb tap on Dua home and
     * the hero card in Chats mode.
     */
    onOpenDuaAiChat: () -> Unit = {},
    /**
     * Opens one of the chat rows. Each row already has a stable id; the
     * host uses the same chat route as the drawer history.
     */
    @Suppress("UNUSED_PARAMETER")
    onOpenListedChat: (chatId: String, title: String) -> Unit = { _, _ -> },
    /** Dua home's composer: starts a new Dua thread with the typed prompt. */
    onSendDuaMessage: (String) -> Unit = {},
    @Suppress("UNUSED_PARAMETER")
    onOpenCreate: (String) -> Unit = {},
    /** Holding the Smart Pill orb on Dua home opens Voice Live. */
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
    /**
     * Whether Space has unread updates. There is no real unread source yet, so
     * it defaults to false: no dot, and TalkBack says just "Space".
     */
    hasUnreadSpace: Boolean = false,
    /** Whether a task waits for the owner ([ai.duagenai.design.core.data.TaskAttention]): a dot on Tasks. */
    hasTasksAttention: Boolean = false,
    /** Dua home's Workspace Pulse: at most two open tasks ([ai.duagenai.design.core.data.pulseTasks]). */
    pulseTasks: List<DuaTask> = emptyList(),
    /** How many tasks wait for the owner; above 0 the line under the greeting reads "2 tasks need you". */
    pulseNeedsYouCount: Int = 0,
    /**
     * The Everything Hub's Important list: the owner's tasks, of which the hub lists every open one (not Completed or
     * Stopped), like the Channel Hub. Null (tests, previews) falls back to [pulseTasks].
     */
    hubTasks: List<DuaTask>? = null,
    /** Whether [hubTasks] has been read, so the hub never says "Nothing urgent" about a list it could not load. */
    hubTasksLoad: HubTasksLoad = HubTasksLoad.Loaded,
    /** Reads the hub's tasks again after a failure. */
    onRetryHubTasks: () -> Unit = {},
    /** The Everything Hub's Artifacts row: the owner's artifacts, newest first as the Space list returns them. */
    hubArtifacts: List<ArtifactItem> = emptyList(),
    /** The Pulse's and the Everything Hub's All tasks opens the Tasks tab. */
    onOpenTasks: () -> Unit = {},
    /** A task tapped in the Everything Hub opens in its detail sheet; null falls back to [onOpenTasks]. */
    onOpenTask: ((DuaTask) -> Unit)? = null,
    /** An artifact card tapped in the Everything Hub opens that artifact, by id; null opens the Space tab. */
    onOpenArtifact: ((String) -> Unit)? = null,
    /** The Everything Hub's search circle opens Global search. */
    onOpenSearch: () -> Unit = {},
    /** Start, Stop or Retry from a Pulse card; null (signed out) shows no circle. A failure shows a snackbar. */
    onPulseAction: (suspend (DuaTask, DuaTaskAction) -> Unit)? = null,
    /** The first memory's title, for the "Apply" smart prompt chip; null leaves it out. */
    smartPromptMemoryTitle: String? = null,
    @Suppress("UNUSED_PARAMETER")
    userPhotoPath: String? = null,
    /** The profile name; its first word fills the Dua home greeting when present. */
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
    onTogglePinConversation: (ConversationItem) -> Unit = {},
    onDeleteConversation: (ConversationItem) -> Unit = {},
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    var localSearchQuery by rememberSaveable { mutableStateOf("") }
    var localFilter by rememberSaveable { mutableStateOf(HomeFilter.All) }
    var filterSheetOpen by rememberSaveable { mutableStateOf(false) }
    var pendingDeleteId by rememberSaveable { mutableStateOf<String?>(null) }
    // Rename has no backend route yet (owner decision: show "Jaldi aa raha hai").
    val renameSoonMessage = stringResource(R.string.composer_coming_soon)
    val renameScope = rememberCoroutineScope()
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

    // Layered look (canvas): Dua mode uses `bgCanvas` (#F2F1EC / #1D2120) under a
    // `bgSurface` (#FFFFFF / #282E2C) sheet per `Main.dc.html`; Agent mode keeps
    // `bgLayerBase` under `bgCanvas`.
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.bgCanvas)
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
                /* ================= DUA MODE (Dua Warm 5 + Frosted Sage Glass) =================
                 * The greeting and one line into the Everything Hub, between the floating frosted top bar and
                 * the bottom composer + dock.
                 * Tap the top-center 50dp Dua Orb to open Everything Hub (01_home_dua_mode_light). */
                var showEverythingHub by rememberSaveable { mutableStateOf(false) }
                // The hub is an overlay, not a nav entry, so the phone's Back has to close it here.
                BackHandler(enabled = showEverythingHub) { showEverythingHub = false }
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("dua_home_center"),
                ) {
                    DuaHomeCenter(
                        userName = userName,
                        needsYouCount = pulseNeedsYouCount,
                        onOpenHub = { showEverythingHub = true },
                        modifier = Modifier.fillMaxSize(),
                    )
                    // Floating frosted top scrim (matches 01_home_dua_mode_light --top-scrim).
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    0f to palette.bgCanvas.copy(alpha = 0.90f),
                                    0.52f to palette.bgCanvas.copy(alpha = 0.56f),
                                    0.84f to palette.bgCanvas.copy(alpha = 0.14f),
                                    1f to Color.Transparent,
                                ),
                            )
                            .padding(bottom = spacing.s12),
                    ) {
                        DuaHomeTopBar(
                            userName = userName,
                            onOpenDrawer = onOpenDrawer,
                            onOpenDuaAi = { showEverythingHub = true },
                            onOpenAgents = { onSelectTab(HomeTab.Managed) },
                            onOpenSettings = onOpenSettings,
                        )
                    }
                    // Floating frosted bottom scrim (matches 01_home_dua_mode_light --bottom-scrim).
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    0f to Color.Transparent,
                                    0.35f to palette.bgCanvas.copy(alpha = 0.30f),
                                    1f to palette.bgCanvas.copy(alpha = 0.82f),
                                ),
                            )
                            .padding(top = spacing.s12),
                    ) {
                        DuaHomeComposer(
                            onSend = onSendDuaMessage,
                            onAttach = onOpenDuaAiChat,
                            onOpenVoiceLive = onOpenVoiceLive,
                            snackbarHostState = snackbarHostState,
                            modifier = Modifier.padding(horizontal = spacing.sm),
                        )
                        Spacer(Modifier.height(4.dp))
                        HomeBottomNav(
                            selected = HomeTab.Dua,
                            onSelect = onSelectTab,
                            hasUnreadSpace = hasUnreadSpace,
                            hasTasksAttention = hasTasksAttention,
                        )
                    }
                    androidx.compose.animation.AnimatedVisibility(
                        visible = showEverythingHub,
                        enter = androidx.compose.animation.slideInHorizontally(initialOffsetX = { it }) +
                            androidx.compose.animation.fadeIn(),
                        exit = androidx.compose.animation.slideOutHorizontally(targetOffsetX = { it }) +
                            androidx.compose.animation.fadeOut(),
                    ) {
                        val hubOpenTasks = remember(hubTasks, pulseTasks) {
                            hubTasks?.let(::everythingHubOpenTasks) ?: pulseTasks
                        }
                        // Resolved tasks come only from the owner's hub tasks; the Pulse fallback has open tasks only.
                        val hubResolvedTasks = remember(hubTasks) {
                            hubTasks?.let(::hubResolvedTasks).orEmpty()
                        }
                        val metaSeparator = stringResource(R.string.meta_separator)
                        val hubArtifactCards = remember(hubArtifacts, metaSeparator) {
                            hubArtifacts.take(HUB_ARTIFACT_LIMIT).map { it.toEverythingHubArtifact(metaSeparator) }
                        }
                        EverythingHubOverlay(
                            tasks = remember(hubOpenTasks) { hubOpenTasks.filter(::taskNeedsOwner) },
                            openCount = hubOpenTasks.size,
                            tasksLoad = hubTasksLoad,
                            onRetryTasks = onRetryHubTasks,
                            resolvedTasks = hubResolvedTasks,
                            artifacts = hubArtifactCards,
                            onBack = { showEverythingHub = false },
                            onOpenTasks = {
                                showEverythingHub = false
                                onOpenTasks()
                            },
                            onOpenTask = { task ->
                                showEverythingHub = false
                                if (onOpenTask != null) onOpenTask(task) else onOpenTasks()
                            },
                            onOpenArtifact = { id ->
                                showEverythingHub = false
                                if (onOpenArtifact != null) onOpenArtifact(id) else onSelectTab(HomeTab.Space)
                            },
                            onOpenSearch = {
                                showEverythingHub = false
                                onOpenSearch()
                            },
                            onOpenSpace = {
                                showEverythingHub = false
                                onSelectTab(HomeTab.Space)
                            },
                            onOpenAgents = {
                                showEverythingHub = false
                                onSelectTab(HomeTab.Managed)
                            },
                            onAsk = { prompt ->
                                showEverythingHub = false
                                onSendDuaMessage(prompt)
                            },
                            onOpenVoiceLive = {
                                showEverythingHub = false
                                onOpenVoiceLive()
                            },
                        )
                    }
                }
            } else {
                /* ================= AGENT MODE =================
                 * The reference's chat-list home: badge + "Dua Gen AI" · plus, then filter + Search, then the scrolling list (hero
                 * card, Pinned, Chats) with the floating dock drawn OVER it.
                 * No composer. */
                // Chats top bar (canvas `Chats`): filter, search and the Brand Clay plus in one row.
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
                // Dock smoothly hides on scroll down and returns on scroll up (01-home-dua).
                var dockVisible by remember { mutableStateOf(true) }
                val dockScrollConnection = remember {
                    object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
                        override fun onPreScroll(
                            available: androidx.compose.ui.geometry.Offset,
                            source: androidx.compose.ui.input.nestedscroll.NestedScrollSource,
                        ): androidx.compose.ui.geometry.Offset {
                            if (available.y < -8f) dockVisible = false
                            else if (available.y > 8f) dockVisible = true
                            return androidx.compose.ui.geometry.Offset.Zero
                        }
                    }
                }
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(palette.bgCanvas)
                        .nestedScroll(dockScrollConnection),
                ) {
                    PullToRefreshBox(
                        isRefreshing = isRefreshing,
                        onRefresh = onRefresh,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("home_pull_to_refresh"),
                    ) {
                        AgentHomeList(
                            onOpenDuaAiChat = onOpenDuaAiChat,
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
                            onTogglePinConversation = onTogglePinConversation,
                            onRequestDeleteConversation = { item -> pendingDeleteId = item.id },
                            onRequestRenameConversation = {
                                renameScope.launch { snackbarHostState.showSnackbar(renameSoonMessage) }
                            },
                            onStartChat = onNewChat,
                            onRetry = onRetryConversations,
                            onSignIn = onSignIn,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    // Subtle bottom scrim behind floating frosted dock
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(104.dp)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, palette.bgCanvas.copy(alpha = 0.92f)),
                                ),
                            ),
                    )
                    androidx.compose.animation.AnimatedVisibility(
                        visible = dockVisible,
                        enter = androidx.compose.animation.slideInVertically(initialOffsetY = { it }) +
                            androidx.compose.animation.fadeIn(),
                        exit = androidx.compose.animation.slideOutVertically(targetOffsetY = { it }) +
                            androidx.compose.animation.fadeOut(),
                        modifier = Modifier.align(Alignment.BottomCenter),
                    ) {
                        HomeBottomNav(
                            selected = HomeTab.Chats,
                            onSelect = onSelectTab,
                            hasUnreadSpace = hasUnreadSpace,
                            hasTasksAttention = hasTasksAttention,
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
        val pendingDelete = loadedConversations.firstOrNull { it.id == pendingDeleteId }
        pendingDelete?.let { item ->
            DuaAlertDialog(
                onDismissRequest = { pendingDeleteId = null },
                title = { Text(stringResource(R.string.home_chat_delete_title)) },
                text = { Text(stringResource(R.string.home_chat_delete_body, homeChatRowTitle(item))) },
                confirmButton = {
                    DuaButton(
                        variant = DuaButtonVariant.Destructive,
                        onClick = {
                            pendingDeleteId = null
                            onDeleteConversation(item)
                        },
                    ) {
                        Text(stringResource(R.string.action_delete))
                    }
                },
                dismissButton = {
                    DuaButton(variant = DuaButtonVariant.Outline, onClick = { pendingDeleteId = null }) {
                        Text(stringResource(R.string.cancel))
                    }
                },
            )
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                // Dua home has the composer above the dock, so its snackbars sit higher.
                .padding(bottom = if (mode == HomeMode.Dua) spacing.s146 else spacing.s112),
        )
    }
}

/**
 * Dua home's top bar, as the owner's Duet touch guide: the menu circle opens
 * the sidebar (1), the centre orb opens the Everything Hub (2), and the
 * right capsule holds Agents (3) and the profile, which opens Settings (4).
 */
@Composable
private fun DuaHomeTopBar(
    userName: String,
    onOpenDrawer: () -> Unit,
    onOpenDuaAi: () -> Unit,
    onOpenAgents: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val palette = teamilyPalette()
    val sizes = LocalDuaGenAISizes.current
    val spacing = LocalDuaGenAISpacing.current
    val ink = palette.textPrimary

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.homeGutter, vertical = spacing.s12),
    ) {
        DuaMenuCircle(
            onClick = onOpenDrawer,
            modifier = Modifier.align(Alignment.CenterStart),
        )

        val pillCd = stringResource(R.string.everything_hub_open)
        // Standalone floating 50dp Dua Orb button matching 01_home_dua_mode_light/code.html (.top-orb-btn).
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(52.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onOpenDuaAi)
                .testTag("dua_home_top_pill")
                .semantics(mergeDescendants = true) { contentDescription = pillCd },
            contentAlignment = Alignment.Center,
        ) {
            DuaWaveFoldOrb(
                orbSize = 50.dp,
                state = DuaSmartOrbState.IDLE,
                showAmbientHalo = true,
                isCompact = false,
            )
        }

        DuaTopBarCapsule(modifier = Modifier.align(Alignment.CenterEnd)) {
            DuaTopBarCapsuleButton(
                contentDescription = stringResource(R.string.home_tab_agents),
                onClick = onOpenAgents,
                modifier = Modifier.testTag("dua_home_top_agents"),
            ) {
                PrototypeAgentsGlyph(tint = ink, modifier = Modifier.size(sizes.iconBase))
            }
            DuaTopBarCapsuleButton(
                contentDescription = stringResource(R.string.dua_home_settings_cd),
                onClick = onOpenSettings,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(palette.chromeActive),
            ) {
                DuaProfileMonogram(userName = userName)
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
 *  floating dock drawn OVER the list, so the last row sits under it.
 * ==========================================================================*/

/**
 * Dua home's centre: the greeting, then one line into the Everything Hub. With tasks waiting for the owner the
 * line says how many ("2 tasks need you"); otherwise it is the hub's name under the tagline, so the hub never
 * hides behind the orb alone. Bottom padding clears the composer and the floating dock.
 */
@Composable
private fun DuaHomeCenter(
    userName: String,
    /** Tasks waiting for the owner; 0 also while they load or failed to load, so the line never guesses. */
    needsYouCount: Int,
    onOpenHub: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    val hour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val firstName = userName.trim().substringBefore(' ').takeIf { it.isNotBlank() }
    val greeting = when (hour) {
        in 5..11 -> if (firstName != null) {
            stringResource(R.string.dua_home_greeting_morning_named, firstName)
        } else {
            stringResource(R.string.dua_home_greeting_morning)
        }
        in 12..16 -> if (firstName != null) {
            stringResource(R.string.dua_home_greeting_afternoon_named, firstName)
        } else {
            stringResource(R.string.dua_home_greeting_afternoon)
        }
        else -> if (firstName != null) {
            stringResource(R.string.dua_home_greeting_evening_named, firstName)
        } else {
            stringResource(R.string.dua_home_greeting_evening)
        }
    }
    // BoxWithConstraints so the column can be at least the viewport tall and
    // centre its content, while still scrolling on a short screen.
    BoxWithConstraints(modifier = modifier) {
        val viewport = maxHeight
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = viewport)
                .navigationBarsPadding()
                .padding(horizontal = spacing.homeGutter)
                // Clears the floating 52dp top orb bar and the floating composer + dock.
                .padding(
                    top = 80.dp,
                    bottom = 152.dp,
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = DuaHomeCenterMaxWidth),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                Text(
                    text = greeting,
                    style = DuaGenAITextStyles.heroHeading,
                    color = palette.textPrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .testTag("home_greeting_title")
                        .semantics { heading() },
                )
                val needsYou = needsYouCount > 0
                if (!needsYou) {
                    Text(
                        text = stringResource(R.string.dua_home_tagline),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = spacing.sm),
                    )
                }
                Spacer(Modifier.height(spacing.xs))
                val ink = if (needsYou) palette.accentText else palette.textPrimary
                Surface(
                    onClick = onOpenHub,
                    shape = CircleShape,
                    color = if (needsYou) palette.accentSoft else palette.bgSurface,
                    border = BorderStroke(sizes.strokeThin, palette.borderStrong ?: palette.border),
                    modifier = Modifier
                        .heightIn(min = sizes.touchTarget)
                        .testTag("home_open_hub"),
                ) {
                    Row(
                        modifier = Modifier
                            .heightIn(min = sizes.touchTarget)
                            .padding(start = spacing.s20, end = spacing.s12),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        Text(
                            text = if (needsYou) {
                                pluralStringResource(R.plurals.dua_home_needs_you, needsYouCount, needsYouCount)
                            } else {
                                stringResource(R.string.everything_hub_open)
                            },
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = ink,
                        )
                        Icon(
                            imageVector = Icons.Outlined.KeyboardArrowRight,
                            contentDescription = null,
                            tint = ink,
                            modifier = Modifier.size(sizes.iconBase),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Dua home's quick composer (Dua-Duet `HomeScreen`): the shared [ChatBar] with
 * the "Message Dua" hint. Send hands the text to [onSend] and clears the
 * field; `+` opens Dua AI, where the attach sheet lives; Dictate fills the
 * field by voice; the empty-field Voice button opens Voice Live.
 */
@Composable
private fun DuaHomeComposer(
    onSend: (String) -> Unit,
    onAttach: () -> Unit,
    onOpenVoiceLive: () -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val draft = rememberTextFieldState()
    val scope = rememberCoroutineScope()
    val dictateUnavailable = stringResource(R.string.voice_dictate_unavailable)
    val dictate = rememberDictation(
        onSpoken = { spoken ->
            val existing = draft.text.toString()
            val merged = if (existing.isBlank()) spoken else "$existing $spoken"
            draft.edit { replace(0, length, merged) }
        },
        onUnavailable = { scope.launch { snackbarHostState.showSnackbar(dictateUnavailable) } },
    )
    ChatBar(
        state = draft,
        placeholder = stringResource(R.string.dua_home_composer_hint),
        onSend = {
            val text = draft.text.toString().trim()
            if (text.isNotEmpty()) {
                draft.edit { replace(0, length, "") }
                onSend(text)
            }
        },
        onAttachClick = onAttach,
        onDictateClick = dictate,
        onVoiceMessageClick = onOpenVoiceLive,
        modifier = modifier.testTag("dua_home_composer"),
    )
}

/** Dua-Duet `HomeScreen`: the centre column is at most 520dp wide. */
private val DuaHomeCenterMaxWidth = 520.dp

/**
 * Chats home's top bar (canvas `Chats`): a 48dp circular filter button, the
 * full-width pill search bar and the Dua Green "+" circle in one row. There is no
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
            outlined = true,
        )

        // The Dua Green "+" circle opens the real-action menu.
        var menuOpen by remember { mutableStateOf(false) }
        Box {
            DuaIconButton(
                onClick = { menuOpen = true },
                contentDescription = stringResource(R.string.home_new_chat_cd),
                primary = true,
            ) {
                Icon(DuaIcons.Add, contentDescription = null, modifier = Modifier.size(sizes.iconLg))
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.create_agent_title)) },
                    onClick = {
                        menuOpen = false
                        onCreateAgent()
                    },
                )
                // Hidden (DuaFeatures.createGroup): New Group lists a fixed set of agents.
                if (DuaFeatures.createGroup) {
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
                items(HomeFilter.entries) { entry ->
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
        border = BorderStroke(sizes.strokeThin, palette.border),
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
    onLongClick: (() -> Unit)? = null,
    avatar: @Composable () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val interactionSource = remember { MutableInteractionSource() }
    val haptic = LocalHapticFeedback.current
    val baseModifier = modifier
        .fillMaxWidth()
        .teamilyPressScale(interactionSource, targetScale = 0.97f)
    val clickModifier = if (onLongClick != null) {
        baseModifier.combinedClickable(
            interactionSource = interactionSource,
            indication = LocalIndication.current,
            role = Role.Button,
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
            onLongClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onLongClick()
            },
        )
    } else {
        baseModifier.clickable(
            interactionSource = interactionSource,
            indication = LocalIndication.current,
            role = Role.Button,
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        )
    }
    val rowModifier = clickModifier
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
 * Agent home's scrolling body: Dua AI hero card, Pinned section (only the user's
 * real pinned chats, hidden when there are none) and Chats section. The hero
 * card scrolls with the list when the user scrolls up.
 */
@Composable
private fun AgentHomeList(
    modifier: Modifier = Modifier,
    onOpenDuaAiChat: () -> Unit = {},
    conversationsState: ConversationsUiState = ConversationsUiState.Loaded(emptyList()),
    filteredConversations: List<ConversationItem> = (conversationsState as? ConversationsUiState.Loaded)?.conversations.orEmpty(),
    hasActiveFilter: Boolean = false,
    activeQuery: String = "",
    activeFilter: HomeFilter = HomeFilter.All,
    onClearFilter: () -> Unit = {},
    onOpenListedChat: (chatId: String, title: String) -> Unit = { _, _ -> },
    onTogglePinConversation: (ConversationItem) -> Unit = {},
    onRequestDeleteConversation: (ConversationItem) -> Unit = {},
    onRequestRenameConversation: (ConversationItem) -> Unit = {},
    /** The empty state's "Start a chat" button. Opens a new Dua thread. */
    onStartChat: () -> Unit = {},
    onRetry: () -> Unit = {},
    onSignIn: () -> Unit = {},
) {
    val sizes = LocalDuaGenAISizes.current
    val spacing = LocalDuaGenAISpacing.current
    val tapToOpen = stringResource(R.string.home_tap_to_open)
    var pinnedExpanded by rememberSaveable { mutableStateOf(true) }
    var chatsExpanded by rememberSaveable { mutableStateOf(true) }
    val conversations = filteredConversations
    val pinnedChats = remember(conversations) { conversations.filter { it.pinned } }
    val regularChats = remember(conversations) { conversations.filterNot { it.pinned } }
    val heroModifier = Modifier.padding(
        start = spacing.smd,
        end = spacing.smd,
        top = spacing.s12,
        bottom = spacing.xxs,
    )

    if (conversationsState is ConversationsUiState.Loading) {
        Column(modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            DuaAiHeroCard(onClick = onOpenDuaAiChat, modifier = heroModifier)
            ListLoadingState(
                contentDescription = stringResource(R.string.conversations_loading_cd),
                modifier = Modifier.weight(1f).fillMaxWidth(),
                testTag = "home_conversations_loading",
            )
        }
        return
    }
    if (conversationsState is ConversationsUiState.Error) {
        Column(modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            DuaAiHeroCard(onClick = onOpenDuaAiChat, modifier = heroModifier)
            ListErrorState(
                message = conversationsState.message,
                onRetry = onRetry,
                retryable = conversationsState.retryable,
                onSignIn = onSignIn,
                retryContentDescription = stringResource(R.string.conversations_retry_cd),
                signInContentDescription = stringResource(R.string.conversations_sign_in_cd),
                modifier = Modifier.weight(1f).fillMaxWidth(),
                testTag = "home_conversations_error",
            )
        }
        return
    }

    if (conversations.isEmpty()) {
        // Nothing to scroll past the empty message, though the whole sheet
        // scrolls cleanly for pull-to-refresh and clear of the dock.
        Column(
            modifier = modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = spacing.s112),
        ) {
            DuaAiHeroCard(onClick = onOpenDuaAiChat, modifier = heroModifier)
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
                        icon = {
                            PrototypeDoubleChatGlyph(
                                tint = teamilyPalette().accentText,
                                filled = false,
                                modifier = Modifier.size(sizes.iconXxl),
                            )
                        },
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
            contentPadding = PaddingValues(bottom = spacing.s112),
        ) {
            item(key = "home_hero_card") {
                DuaAiHeroCard(onClick = onOpenDuaAiChat, modifier = heroModifier)
            }
            item(key = "home_section_headers") {
                AgentHomeHeaderBlock(
                    pinnedExpanded = pinnedExpanded,
                    chatsExpanded = chatsExpanded,
                    pinnedChats = pinnedChats,
                    regularCount = regularChats.size,
                    onTogglePinned = { pinnedExpanded = !pinnedExpanded },
                    onToggleChats = { chatsExpanded = !chatsExpanded },
                    onOpenListedChat = onOpenListedChat,
                    onTogglePinConversation = onTogglePinConversation,
                    onRequestDeleteConversation = onRequestDeleteConversation,
                    onRequestRenameConversation = onRequestRenameConversation,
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
                        ListedConversationRow(
                            item = item,
                            subtitle = homeChatRowSubtitle(item, tapToOpen),
                            onOpen = { onOpenListedChat(item.id, item.title) },
                            onTogglePin = { onTogglePinConversation(item) },
                            onRequestDelete = { onRequestDeleteConversation(item) },
                            onRequestRename = { onRequestRenameConversation(item) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ListedConversationRow(
    item: ConversationItem,
    subtitle: String,
    onOpen: () -> Unit,
    onTogglePin: () -> Unit,
    onRequestDelete: () -> Unit,
    onRequestRename: () -> Unit = {},
) {
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    val context = LocalContext.current
    val shareChooserTitle = stringResource(R.string.home_chat_share_chooser)
    val shareTitle = homeChatRowTitle(item)
    var menuOpen by remember { mutableStateOf(false) }
    Box {
        CanvasChatRow(
            title = homeChatRowTitle(item),
            subtitle = subtitle,
            time = formatChatTime(item.lastMessageAt),
            onClick = onOpen,
            onLongClick = { menuOpen = true },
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
        DropdownMenu(
            expanded = menuOpen,
            onDismissRequest = { menuOpen = false },
        ) {
            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(
                            if (item.pinned) R.string.home_chat_unpin else R.string.home_chat_pin,
                        ),
                    )
                },
                onClick = {
                    menuOpen = false
                    onTogglePin()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.home_chat_share)) },
                onClick = {
                    menuOpen = false
                    // The platform share sheet: the chat's title and its latest line.
                    val body = if (subtitle.isBlank()) shareTitle else "$shareTitle\n\n$subtitle"
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, body)
                    }
                    context.startActivity(Intent.createChooser(send, shareChooserTitle))
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.home_chat_rename)) },
                trailingIcon = {
                    Text(
                        stringResource(R.string.drawer_soon_tag),
                        style = DuaGenAITextStyles.meta,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                onClick = {
                    menuOpen = false
                    onRequestRename()
                },
            )
            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(R.string.home_chat_delete),
                        color = MaterialTheme.colorScheme.error,
                    )
                },
                onClick = {
                    menuOpen = false
                    onRequestDelete()
                },
            )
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
    onTogglePinConversation: (ConversationItem) -> Unit = {},
    onRequestDeleteConversation: (ConversationItem) -> Unit = {},
    onRequestRenameConversation: (ConversationItem) -> Unit = {},
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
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
                    ListedConversationRow(
                        item = item,
                        subtitle = homeChatRowSubtitle(item, tapToOpen),
                        onOpen = { onOpenListedChat(item.id, item.title) },
                        onTogglePin = { onTogglePinConversation(item) },
                        onRequestDelete = { onRequestDeleteConversation(item) },
                            onRequestRename = { onRequestRenameConversation(item) },
                    )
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

/** Test tag of the dock button for [tab] (Dua-Duet tags its dock tabs the same way). */
internal fun homeDockTag(tab: HomeTab): String = "home_dock_${tab.name.lowercase()}"

/**
 * The floating bottom dock, shaped as Dua-Duet `DuaBottomNavigation` and laid
 * out as the owner's Duet touch guide: a 58dp frosted capsule with the
 * Chats, Tasks and Canvases tabs, and Agents chats as its own 58dp pill
 * beside it. Each tab shows its name under the glyph ([DockTabContent]) and keeps it for
 * TalkBack; the selected tab has a filled glyph in the accent ink on a `dockActive` pill.
 *
 * Internal so the nav host can hand the SAME dock to the tab screens
 * (Agents, Memory, Artifacts) through their `bottomBar` slot.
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
    /**
     * Whether a task waits for the owner (Queued, Failed or Timed out): the same
     * dot on Tasks, and TalkBack says "Tasks, Needs you".
     */
    hasTasksAttention: Boolean = false,
) {
    val sizes = LocalDuaGenAISizes.current
    val spacing = LocalDuaGenAISpacing.current
    val palette = teamilyPalette()
    if (WindowInsets.ime.getBottom(LocalDensity.current) > 0) return

    val scheme = MaterialTheme.colorScheme
    val haptics = rememberDuaHaptics()
    val dockEdge = BorderStroke(sizes.strokeThin, palette.border)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = spacing.homeGutter, end = spacing.homeGutter, top = spacing.sm, bottom = spacing.s12),
        horizontalArrangement = Arrangement.spacedBy(spacing.smd),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = CircleShape,
            color = palette.bgGlass,
            border = dockEdge,
            shadowElevation = 0.dp,
            modifier = Modifier
                .weight(1f)
                .height(sizes.dockHeight)
                .frostedChromeShadow(CircleShape),
        ) {
            Row(
                // One tab list for TalkBack: the Agents chats circle joins it below.
                // Concentric 6dp inset inside the outer pill so the active capsule shares its curve.
                modifier = Modifier
                    .fillMaxSize()
                    .padding(6.dp)
                    .selectableGroup(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                for (tab in listOf(HomeTab.Dua, HomeTab.Tasks, HomeTab.Space)) {
                    val active = tab == selected
                    val tabLabel = stringResource(tab.labelRes)
                    val showDot = (tab == HomeTab.Space && hasUnreadSpace) || (tab == HomeTab.Tasks && hasTasksAttention)
                    val cd = when {
                        tab == HomeTab.Space && hasUnreadSpace -> stringResource(R.string.home_tab_space_updates, tabLabel)
                        tab == HomeTab.Tasks && hasTasksAttention -> stringResource(R.string.home_tab_tasks_attention, tabLabel)
                        else -> tabLabel
                    }
                    val interaction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .teamilyPressScale(interaction, targetScale = 0.97f)
                            .clip(CircleShape)
                            .background(if (active) palette.dockActive else Color.Transparent)
                            .clickable(interactionSource = interaction, indication = LocalIndication.current) {
                                haptics.segmentTick()
                                onSelect(tab)
                            }
                            .testTag(homeDockTag(tab))
                            .semantics {
                                role = Role.Tab
                                this.selected = active
                                contentDescription = cd
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        DockTabContent(
                            tab = tab,
                            label = tabLabel,
                            active = active,
                            tint = if (active) palette.accentText else palette.textSecondary,
                        ) {
                            if (showDot) {
                                // A 9dp accent dot with a 2dp theme-surface ring.
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .testTag(homeDockTag(tab) + "_dot")
                                        .offset(x = spacing.xs, y = -spacing.xs)
                                        .size(sizes.iconSection)
                                        .clip(CircleShape)
                                        .background(palette.notificationOutline)
                                        .padding(spacing.xxs)
                                        .clip(CircleShape)
                                        .background(palette.notificationDot),
                                )
                            }
                        }
                    }
                }
            }
        }

        val agentsActive = selected == HomeTab.Chats
        val agentsLabel = stringResource(HomeTab.Chats.labelRes)
        // A Box, not Surface(onClick): Surface would stamp Role.Button on the
        // node, and Agents chats is one of the dock's tabs.
        Box(
            modifier = Modifier
                .height(sizes.dockHeight)
                .widthIn(min = sizes.dockHeight)
                .frostedChromeShadow(CircleShape)
                .clip(CircleShape)
                .background(if (agentsActive) palette.accentSoft else palette.bgGlass)
                .border(
                    if (agentsActive) BorderStroke(sizes.strokeThin, palette.accent.copy(alpha = 0.45f)) else dockEdge,
                    CircleShape,
                )
                .clickable {
                    haptics.segmentTick()
                    onSelect(HomeTab.Chats)
                }
                .testTag(homeDockTag(HomeTab.Chats))
                .semantics {
                    role = Role.Tab
                    this.selected = agentsActive
                    contentDescription = agentsLabel
                }
                .padding(horizontal = spacing.s12),
            contentAlignment = Alignment.Center,
        ) {
            DockTabContent(
                tab = HomeTab.Chats,
                label = agentsLabel,
                active = agentsActive,
                tint = if (agentsActive) palette.accentText else palette.textSecondary,
            )
        }
    }
}

/** The largest font scale at which a glyph and its label still fit the 58dp dock; above it only the glyph shows. */
private const val DOCK_LABEL_MAX_FONT_SCALE = 1.3f

/** A dock tab's glyph over its name. The tab node already carries the name, so the label adds no semantics. */
@Composable
private fun DockTabContent(
    tab: HomeTab,
    label: String,
    active: Boolean,
    tint: Color,
    /** Drawn over the glyph: the unread or attention dot. */
    badge: @Composable BoxScope.() -> Unit = {},
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box {
            DockGlyph(tab = tab, active = active, tint = tint)
            badge()
        }
        if (LocalDensity.current.fontScale <= DOCK_LABEL_MAX_FONT_SCALE) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clearAndSetSemantics {},
            )
        }
    }
}

/**
 * One 22dp dock glyph matching `01_home_dua_mode_light/code.html` SVG paths exactly:
 * smooth chat bubble (Chats), 2-check + dot checklist (Tasks), 3 stacked layers (Space),
 * and overlapping rounded speech bubbles (Agents chats). The [active] glyph is filled.
 */
@Composable
private fun DockGlyph(tab: HomeTab, active: Boolean, tint: Color) {
    val iconSize = LocalDuaGenAISizes.current.iconLg
    val mod = Modifier.size(iconSize)
    when (tab) {
        HomeTab.Dua -> PrototypeChatBubbleGlyph(tint = tint, filled = active, modifier = mod)
        HomeTab.Tasks -> PrototypeTasksChecklistGlyph(tint = tint, filled = active, modifier = mod)
        HomeTab.Space -> PrototypeLayersGlyph(tint = tint, filled = active, modifier = mod)
        HomeTab.Chats -> PrototypeDoubleChatGlyph(tint = tint, filled = active, modifier = mod)
        HomeTab.Managed -> PrototypeAgentsGlyph(tint = tint, modifier = mod)
    }
}

@Composable
private fun PrototypeAgentsGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        val stroke = androidx.compose.ui.graphics.drawscope.Stroke(
            width = 1.75f * sx,
            cap = androidx.compose.ui.graphics.StrokeCap.Round,
            join = androidx.compose.ui.graphics.StrokeJoin.Round,
        )
        drawRoundRect(
            color = tint,
            topLeft = androidx.compose.ui.geometry.Offset(5f * sx, 8f * sy),
            size = androidx.compose.ui.geometry.Size(14f * sx, 11f * sy),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(3f * sx, 3f * sy),
            style = stroke,
        )
        drawLine(
            color = tint,
            start = androidx.compose.ui.geometry.Offset(12f * sx, 4f * sy),
            end = androidx.compose.ui.geometry.Offset(12f * sx, 8f * sy),
            strokeWidth = 1.75f * sx,
            cap = androidx.compose.ui.graphics.StrokeCap.Round,
        )
        drawCircle(tint, radius = 1.2f * sx, center = androidx.compose.ui.geometry.Offset(12f * sx, 3.5f * sy))
        drawCircle(tint, radius = 1.1f * sx, center = androidx.compose.ui.geometry.Offset(9.5f * sx, 13.5f * sy))
        drawCircle(tint, radius = 1.1f * sx, center = androidx.compose.ui.geometry.Offset(14.5f * sx, 13.5f * sy))
    }
}

@Composable
private fun PrototypeChatBubbleGlyph(tint: Color, filled: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(12f * sx, 3f * sy)
            cubicTo(7.03f * sx, 3f * sy, 3f * sx, 6.69f * sy, 3f * sx, 11.25f * sy)
            cubicTo(3f * sx, 13.27f * sy, 3.79f * sx, 15.12f * sy, 5.1f * sx, 16.55f * sy)
            cubicTo(4.84f * sx, 17.93f * sy, 4.21f * sx, 19.21f * sy, 3.53f * sx, 20.03f * sy)
            cubicTo(3.36f * sx, 20.23f * sy, 3.51f * sx, 20.53f * sy, 3.77f * sx, 20.5f * sy)
            cubicTo(5.55f * sx, 20.31f * sy, 7.2f * sx, 19.64f * sy, 8.46f * sx, 18.86f * sy)
            cubicTo(9.57f * sx, 19.24f * sy, 10.76f * sx, 19.45f * sy, 12f * sx, 19.45f * sy)
            cubicTo(16.97f * sx, 19.45f * sy, 21f * sx, 15.76f * sy, 21f * sx, 11.25f * sy)
            cubicTo(21f * sx, 6.69f * sy, 16.97f * sx, 3f * sy, 12f * sx, 3f * sy)
            close()
        }
        if (filled) {
            drawPath(path = path, color = tint)
        } else {
            drawPath(
                path = path,
                color = tint,
                style = androidx.compose.ui.graphics.drawscope.Stroke(
                    width = 1.75f * sx,
                    cap = androidx.compose.ui.graphics.StrokeCap.Round,
                    join = androidx.compose.ui.graphics.StrokeJoin.Round,
                ),
            )
        }
    }
}

@Composable
private fun PrototypeTasksChecklistGlyph(tint: Color, filled: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        // Lines have no inside to fill, so the selected checklist is drawn heavier.
        val sw = (if (filled) 2.5f else 1.75f) * sx
        val stroke = androidx.compose.ui.graphics.drawscope.Stroke(
            width = sw,
            cap = androidx.compose.ui.graphics.StrokeCap.Round,
            join = androidx.compose.ui.graphics.StrokeJoin.Round,
        )
        drawLine(tint, androidx.compose.ui.geometry.Offset(9.5f * sx, 6.5f * sy), androidx.compose.ui.geometry.Offset(19.5f * sx, 6.5f * sy), sw, androidx.compose.ui.graphics.StrokeCap.Round)
        drawLine(tint, androidx.compose.ui.geometry.Offset(9.5f * sx, 12f * sy), androidx.compose.ui.geometry.Offset(19.5f * sx, 12f * sy), sw, androidx.compose.ui.graphics.StrokeCap.Round)
        drawLine(tint, androidx.compose.ui.geometry.Offset(9.5f * sx, 17.5f * sy), androidx.compose.ui.geometry.Offset(19.5f * sx, 17.5f * sy), sw, androidx.compose.ui.graphics.StrokeCap.Round)
        val checks = androidx.compose.ui.graphics.Path().apply {
            moveTo(3.5f * sx, 6.5f * sy)
            lineTo(4.9f * sx, 7.9f * sy)
            lineTo(7.5f * sx, 5.1f * sy)
            moveTo(3.5f * sx, 12f * sy)
            lineTo(4.9f * sx, 13.4f * sy)
            lineTo(7.5f * sx, 10.6f * sy)
        }
        drawPath(checks, color = tint, style = stroke)
        drawCircle(tint, radius = 1.2f * sx, center = androidx.compose.ui.geometry.Offset(5f * sx, 17.5f * sy))
    }
}

@Composable
private fun PrototypeLayersGlyph(tint: Color, filled: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        val stroke = androidx.compose.ui.graphics.drawscope.Stroke(
            width = 1.75f * sx,
            cap = androidx.compose.ui.graphics.StrokeCap.Round,
            join = androidx.compose.ui.graphics.StrokeJoin.Round,
        )
        val top = androidx.compose.ui.graphics.Path().apply {
            moveTo(12f * sx, 3f * sy)
            lineTo(21f * sx, 7.5f * sy)
            lineTo(12f * sx, 12f * sy)
            lineTo(3f * sx, 7.5f * sy)
            close()
        }
        val mid = androidx.compose.ui.graphics.Path().apply {
            moveTo(3f * sx, 12f * sy)
            lineTo(12f * sx, 16.5f * sy)
            lineTo(21f * sx, 12f * sy)
        }
        val bot = androidx.compose.ui.graphics.Path().apply {
            moveTo(3f * sx, 16.5f * sy)
            lineTo(12f * sx, 21f * sy)
            lineTo(21f * sx, 16.5f * sy)
        }
        if (filled) drawPath(top, color = tint)
        drawPath(top, color = tint, style = stroke)
        drawPath(mid, color = tint, style = stroke)
        drawPath(bot, color = tint, style = stroke)
    }
}

@Composable
private fun PrototypeDoubleChatGlyph(tint: Color, filled: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        val stroke = androidx.compose.ui.graphics.drawscope.Stroke(
            width = 1.75f * sx,
            cap = androidx.compose.ui.graphics.StrokeCap.Round,
            join = androidx.compose.ui.graphics.StrokeJoin.Round,
        )
        val back = androidx.compose.ui.graphics.Path().apply {
            moveTo(10.2f * sx, 8.2f * sy)
            cubicTo(10.2f * sx, 5.4f * sy, 12.6f * sx, 3.2f * sy, 15.6f * sx, 3.2f * sy)
            cubicTo(18.6f * sx, 3.2f * sy, 21f * sx, 5.4f * sy, 21f * sx, 8.2f * sy)
            cubicTo(21f * sx, 9.6f * sy, 20.4f * sx, 10.8f * sy, 19.4f * sx, 11.7f * sy)
            lineTo(20.1f * sx, 13.6f * sy)
            lineTo(17.9f * sx, 12.9f * sy)
            cubicTo(17.2f * sx, 13.1f * sy, 16.4f * sx, 13.2f * sy, 15.6f * sx, 13.2f * sy)
        }
        val front = androidx.compose.ui.graphics.Path().apply {
            moveTo(9.5f * sx, 8.5f * sy)
            cubicTo(5.9f * sx, 8.5f * sy, 3f * sx, 11.1f * sy, 3f * sx, 14.3f * sy)
            cubicTo(3f * sx, 15.9f * sy, 3.7f * sx, 17.3f * sy, 4.8f * sx, 18.3f * sy)
            lineTo(4f * sx, 20.8f * sy)
            lineTo(6.8f * sx, 19.9f * sy)
            cubicTo(7.6f * sx, 20.1f * sy, 8.5f * sx, 20.2f * sy, 9.5f * sx, 20.2f * sy)
            cubicTo(13.1f * sx, 20.2f * sy, 16f * sx, 17.6f * sy, 16f * sx, 14.3f * sy)
            cubicTo(16f * sx, 11.1f * sy, 13.1f * sx, 8.5f * sy, 9.5f * sx, 8.5f * sy)
            close()
        }
        drawPath(back, color = tint, style = stroke)
        if (filled) drawPath(front, color = tint)
        drawPath(front, color = tint, style = stroke)
    }
}

/** The Everything Hub's open tasks, ordered like the Channel Hub by the shared [hubOpenTasks]. */
internal fun everythingHubOpenTasks(tasks: List<DuaTask>): List<DuaTask> = hubOpenTasks(tasks)

/** Maps a live artifact to the Everything Hub's preview card, with the Channel Hub's tag and meta. */
private fun ArtifactItem.toEverythingHubArtifact(metaSeparator: String): EverythingHubArtifact = EverythingHubArtifact(
    id = id,
    tag = kind.ifBlank { type }.uppercase().take(12),
    caption = preview.lineSequence().firstOrNull { it.isNotBlank() }?.trim().orEmpty(),
    subCaption = "",
    title = title,
    meta = type + (if (timestamp.isNotBlank()) metaSeparator else "") + timestamp,
)

private data class EverythingHubArtifact(
    val id: String,
    val tag: String,
    val caption: String,
    val subCaption: String,
    val title: String,
    val meta: String,
)

/**
 * Everything Hub view matching `01_home_dua_mode_light/code.html` (`.view-hub`):
 * frosted Back/Search circles, scroll-morphing Dua Orb + "Everything" title,
 * collapsible Important section (the top tasks that need the owner) with status pills & mini doc preview cards,
 * All tasks shortcut with the open count, horizontal Canvases row, Agents card,
 * and bottom "Ask about Everything" composer.
 */
@Composable
private fun EverythingHubOverlay(
    /** The tasks that need the owner, most urgent first; the first [HUB_IMPORTANT_LIMIT] are listed. */
    tasks: List<DuaTask>,
    /** Every open task, for the All tasks row. */
    openCount: Int,
    onBack: () -> Unit,
    onOpenTasks: () -> Unit,
    onOpenTask: (DuaTask) -> Unit,
    onOpenArtifact: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSpace: () -> Unit,
    onOpenAgents: () -> Unit,
    onAsk: (String) -> Unit,
    onOpenVoiceLive: () -> Unit,
    modifier: Modifier = Modifier,
    artifacts: List<EverythingHubArtifact> = emptyList(),
    /** Completed tasks for the Resolved section, shared with the Channel Hub; empty hides the section. */
    resolvedTasks: List<DuaTask> = emptyList(),
    tasksLoad: HubTasksLoad = HubTasksLoad.Loaded,
    onRetryTasks: () -> Unit = {},
) {
    val palette = teamilyPalette()
    val sizes = LocalDuaGenAISizes.current
    val spacing = LocalDuaGenAISpacing.current
    val scrollState = rememberScrollState()
    var importantExpanded by remember { mutableStateOf(true) }
    var query by remember { mutableStateOf("") }
    val sendQuery = {
        val trimmed = query.trim()
        if (trimmed.isNotEmpty()) {
            query = ""
            onAsk(trimmed)
        }
    }

    // Continuous 0..1 collapse progress matching .morph-header in code.html.
    val collapsePx = with(androidx.compose.ui.platform.LocalDensity.current) { 110.dp.toPx() }
    val collapse by remember(collapsePx) {
        derivedStateOf { (scrollState.value / collapsePx).coerceIn(0f, 1f) }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.bgCanvas)
            .testTag("everything_hub_overlay"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .navigationBarsPadding()
                .padding(horizontal = spacing.homeGutter)
                .padding(top = 186.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(spacing.s20),
        ) {
            // Important · N accordion
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = sizes.touchTarget)
                        .clickable { importantExpanded = !importantExpanded },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.channel_hub_important),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                    )
                    // No count for a list that is not read yet: "0" would be a guess.
                    if (tasksLoad == HubTasksLoad.Loaded || tasks.isNotEmpty()) {
                        Text(
                            text = "· ${tasks.size}",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textSecondary,
                        )
                    }
                    Icon(
                        imageVector = if (importantExpanded) Icons.Outlined.KeyboardArrowDown else Icons.Outlined.KeyboardArrowRight,
                        contentDescription = null,
                        tint = palette.textSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                androidx.compose.animation.AnimatedVisibility(visible = importantExpanded) {
                    if (tasks.isEmpty() && tasksLoad == HubTasksLoad.Loading) {
                        ListLoadingState(
                            contentDescription = stringResource(R.string.everything_hub_tasks_loading),
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "everything_hub_tasks_loading",
                        )
                    } else if (tasks.isEmpty() && tasksLoad == HubTasksLoad.Loaded) {
                        Text(
                            text = stringResource(R.string.everything_hub_important_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary,
                            modifier = Modifier.padding(top = spacing.xs),
                        )
                    } else {
                        Column(
                            modifier = Modifier.padding(top = spacing.xs),
                            verticalArrangement = Arrangement.spacedBy(spacing.md),
                        ) {
                            // Tasks from an earlier load stay below the error.
                            if (tasksLoad == HubTasksLoad.Failed) {
                                ListErrorState(
                                    message = stringResource(R.string.tasks_load_error),
                                    onRetry = onRetryTasks,
                                    retryContentDescription = stringResource(R.string.everything_hub_tasks_retry_cd),
                                    signInContentDescription = stringResource(R.string.action_sign_in),
                                    modifier = Modifier.fillMaxWidth(),
                                    testTag = "everything_hub_tasks_error",
                                )
                            }
                            tasks.take(HUB_IMPORTANT_LIMIT).forEach { task ->
                                EverythingHubTaskRow(
                                    task = task,
                                    onClick = { onOpenTask(task) },
                                )
                            }
                        }
                    }
                }
            }

            // All tasks row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = sizes.touchTarget)
                    .clickable(onClick = onOpenTasks),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.channel_hub_all_tasks),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                )
                Text(
                    // No number until the list is read, as in the Important header.
                    text = if (tasksLoad == HubTasksLoad.Loaded || openCount > 0) {
                        pluralStringResource(R.plurals.everything_hub_open_count, openCount, openCount)
                    } else {
                        stringResource(R.string.everything_hub_open_tasks)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                )
            }

            // Collapsible Resolved · N section, the same shared section as the Channel Hub
            HubResolvedSection(
                tasks = resolvedTasks,
                onTaskClick = onOpenTask,
                headerTag = "everything_hub_resolved_section",
                itemTagPrefix = "everything_hub_resolved_",
            )

            // Canvases header + horizontal card row (.artifacts-row)
            Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = sizes.touchTarget)
                        .clickable(onClick = onOpenSpace),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.channel_hub_artifacts),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                    )
                    Text(
                        text = stringResource(R.string.everything_hub_see_all),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                    )
                }
                if (artifacts.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(spacing.s12),
                        contentPadding = PaddingValues(end = spacing.xs),
                    ) {
                        items(artifacts, key = { it.id }) { item ->
                            EverythingHubArtifactCard(
                                artifact = item,
                                onClick = { onOpenArtifact(item.id) },
                            )
                        }
                    }
                }
            }

            // Agents card (.settings-group)
            Surface(
                shape = TeamilyShapes.card,
                color = palette.bgSurface,
                border = BorderStroke(sizes.strokeThin, palette.border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clickable(onClick = onOpenAgents)
                        .padding(horizontal = spacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.s12),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.SmartToy,
                            contentDescription = null,
                            tint = palette.textPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.home_tab_agents),
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                            color = palette.textPrimary,
                        )
                    }
                    Icon(
                        imageVector = Icons.Outlined.KeyboardArrowRight,
                        contentDescription = null,
                        tint = palette.textSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        // Top floating scrim + Back/Search circles + shared-element morphing Orb/Title -> frosted pill
        val hubScope = rememberCoroutineScope()
        val density = androidx.compose.ui.platform.LocalDensity.current
        val pillAlpha = ((collapse - 0.35f) / 0.65f).coerceIn(0f, 1f)
        val pillScale = 0.92f + 0.08f * pillAlpha
        val orbTxPx = with(density) { (-44f * collapse).dp.toPx() }
        val orbTyPx = with(density) { (-54f * collapse).dp.toPx() }
        val titleTxPx = with(density) { (16f * collapse).dp.toPx() }
        val titleTyPx = with(density) { (-112f * collapse).dp.toPx() }
        val morphOrbSize = androidx.compose.ui.unit.lerp(78.dp, 28.dp, collapse)
        val morphTitleScale = 1f - 0.32f * collapse

        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(176.dp)
                .background(
                    Brush.verticalGradient(
                        0f to palette.bgCanvas.copy(alpha = 0.90f),
                        0.55f to palette.bgCanvas.copy(alpha = 0.56f),
                        0.85f to palette.bgCanvas.copy(alpha = 0.14f),
                        1f to Color.Transparent,
                    ),
                ),
        ) {
            // Back and Search frosted circles (always pinned on top corners)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.homeGutter, vertical = spacing.s12),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    onClick = onBack,
                    shape = CircleShape,
                    color = palette.bgGlass,
                    border = frostedGlassBorder(sizes.strokeThin),
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .frostedChromeShadow(CircleShape)
                        .size(sizes.touchTarget),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.everything_hub_back_cd),
                            tint = palette.textPrimary,
                            modifier = Modifier.size(sizes.iconBase),
                        )
                    }
                }
                Surface(
                    onClick = onOpenSearch,
                    shape = CircleShape,
                    color = palette.bgGlass,
                    border = frostedGlassBorder(sizes.strokeThin),
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .frostedChromeShadow(CircleShape)
                        .size(sizes.touchTarget),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = stringResource(R.string.everything_hub_search_cd),
                            tint = palette.textPrimary,
                            modifier = Modifier.size(sizes.iconBase),
                        )
                    }
                }
            }

            // Collapsed frosted center pill background (fades in between Back & Search)
            if (pillAlpha > 0.01f) {
                Surface(
                    onClick = { hubScope.launch { scrollState.animateScrollTo(0) } },
                    shape = CircleShape,
                    color = palette.bgGlass,
                    border = frostedGlassBorder(sizes.strokeThin),
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = spacing.s12)
                        .width(152.dp)
                        .height(sizes.touchTarget)
                        .frostedChromeShadow(CircleShape)
                        .graphicsLayer {
                            alpha = pillAlpha
                            scaleX = pillScale
                            scaleY = pillScale
                        },
                ) {}
            }

            // Single shared-element Dua Orb: centered 78dp -> 28dp left inside pill
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 51.dp)
                    .size(78.dp)
                    .graphicsLayer {
                        translationX = orbTxPx
                        translationY = orbTyPx
                    },
                contentAlignment = Alignment.Center,
            ) {
                DuaWaveFoldOrb(
                    orbSize = morphOrbSize,
                    state = DuaSmartOrbState.IDLE,
                    showAmbientHalo = collapse < 0.5f,
                    isCompact = collapse >= 0.5f,
                )
            }

            // Single shared-element "Everything" title: centered large -> compact right of orb in pill
            Text(
                text = stringResource(R.string.everything_hub_title),
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 132.dp)
                    .graphicsLayer {
                        translationX = titleTxPx
                        translationY = titleTyPx
                        scaleX = morphTitleScale
                        scaleY = morphTitleScale
                    },
            )
        }

        // Bottom frosted "Ask about Everything" composer
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.35f to palette.bgCanvas.copy(alpha = 0.30f),
                        1f to palette.bgCanvas.copy(alpha = 0.82f),
                    ),
                )
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = spacing.homeGutter, vertical = spacing.s12),
        ) {
            Surface(
                shape = CircleShape,
                color = palette.bgGlass,
                border = frostedGlassBorder(sizes.strokeThin),
                shadowElevation = 0.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .frostedChromeShadow(CircleShape),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = spacing.s12, end = spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    DuaWaveFoldOrb(
                        orbSize = 34.dp,
                        state = DuaSmartOrbState.IDLE,
                        showAmbientHalo = false,
                        isCompact = true,
                    )
                    androidx.compose.foundation.text.BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = palette.textPrimary),
                        cursorBrush = SolidColor(palette.accentText),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { sendQuery() }),
                        modifier = Modifier.weight(1f),
                        decorationBox = { inner ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (query.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.everything_hub_ask_hint),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = palette.textSecondary,
                                    )
                                }
                                inner()
                            }
                        },
                    )
                    Box(
                        modifier = Modifier
                            .size(sizes.touchTarget)
                            .clip(CircleShape)
                            .clickable(role = Role.Button) {
                                if (query.isBlank()) onOpenVoiceLive() else sendQuery()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (query.isBlank()) Icons.Outlined.Mic else Icons.AutoMirrored.Outlined.Send,
                            contentDescription = stringResource(
                                if (query.isBlank()) R.string.everything_hub_voice_cd else R.string.chat_send_cd,
                            ),
                            tint = palette.textPrimary,
                            modifier = Modifier.size(sizes.iconBase),
                        )
                    }
                }
            }
        }
    }
}

@Preview(name = "Home Dua — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun HomeDuaLight() = DuaGenAITheme(darkTheme = false) { HomeScreen(mode = HomeMode.Dua, userName = "Fareed") }

@Preview(name = "Home Dua — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun HomeDuaDark() = DuaGenAITheme(darkTheme = true) { HomeScreen(mode = HomeMode.Dua, userName = "Fareed") }

private fun previewEverythingHubTasks(): List<DuaTask> = listOf(
    DuaTask(
        id = "p1",
        title = "Review all Dua app screens on the canvas",
        state = ai.duagenai.design.core.model.DuaTaskState.Running,
        createdAtMs = 0L,
        thoughtsSummary = "48 screens audited across Light & Warm Dark modes with frosted sage chrome.",
    ),
    DuaTask(
        id = "p2",
        title = "Verify Dua Warm 5 token contrast ratios",
        state = ai.duagenai.design.core.model.DuaTaskState.Queued,
        createdAtMs = 0L,
        thoughtsSummary = "Primary #087C45, accent ink #066A3B / #A2E4B6 checked against WCAG AA.",
    ),
    DuaTask(
        id = "p3",
        title = "Polish frosted dock & top bar rim gradients",
        state = ai.duagenai.design.core.model.DuaTaskState.Completed,
        createdAtMs = 0L,
        thoughtsSummary = "145-degree specular rim border and ambient shadow applied cleanly.",
    ),
    DuaTask(
        id = "p4",
        title = "Sync header mark SVG across light and dark",
        state = ai.duagenai.design.core.model.DuaTaskState.Queued,
        createdAtMs = 0L,
        thoughtsSummary = "Light #182B23 and Dark #F7F9F7 assets ready in Stitch export.",
    ),
    DuaTask(
        id = "p5",
        title = "Audit Tasks, Agents Chats, and Space screens",
        state = ai.duagenai.design.core.model.DuaTaskState.Queued,
        createdAtMs = 0L,
        thoughtsSummary = "Compare layout spacing, card radii, and search fields against prototype.",
    ),
)

/** How far the read of the Everything Hub's tasks got. */
enum class HubTasksLoad { Loading, Loaded, Failed }

/** How many tasks that need the owner the Everything Hub lists; All tasks has the rest. */
private const val HUB_IMPORTANT_LIMIT = 3

@Composable
private fun EverythingHubTaskRow(
    task: DuaTask,
    onClick: () -> Unit,
) {
    val palette = teamilyPalette()
    val status = hubTaskStatus(task.state, palette)
    val stateLabel = when (task.state) {
        ai.duagenai.design.core.model.DuaTaskState.Running -> stringResource(R.string.everything_hub_state_running)
        ai.duagenai.design.core.model.DuaTaskState.Queued -> stringResource(R.string.everything_hub_state_queued)
        ai.duagenai.design.core.model.DuaTaskState.Completed -> stringResource(R.string.everything_hub_state_completed)
        ai.duagenai.design.core.model.DuaTaskState.Failed -> stringResource(R.string.everything_hub_state_failed)
        ai.duagenai.design.core.model.DuaTaskState.Stopped -> stringResource(R.string.everything_hub_state_stopped)
        ai.duagenai.design.core.model.DuaTaskState.TimedOut -> stringResource(R.string.everything_hub_state_timed_out)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        // The state's icon and colour, so a failed task never looks like a healthy one.
        HubTaskStateIcon(task.state, Modifier.padding(top = 2.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text(
                text = task.title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            // Inline status pill (.status-pill-inline)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(status.fill)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(status.ink),
                    )
                    Text(
                        text = stateLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = status.ink,
                    )
                }
            }
            // Mini doc preview card (.mini-doc-preview)
            val detail = task.error ?: task.thoughtsSummary.takeIf { it.isNotBlank() }
            if (!detail.isNullOrBlank()) {
                Surface(
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
                    color = palette.bgSurface,
                    border = BorderStroke(LocalDuaGenAISizes.current.strokeThin, palette.border),
                    modifier = Modifier
                        .padding(top = 3.dp)
                        .widthIn(max = 264.dp),
                ) {
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun EverythingHubArtifactCard(
    artifact: EverythingHubArtifact,
    onClick: () -> Unit,
) {
    val palette = teamilyPalette()
    Column(
        modifier = Modifier
            .width(156.dp)
            .clickable(onClick = onClick),
    ) {
        Surface(
            shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
            color = palette.bgSurface,
            border = BorderStroke(LocalDuaGenAISizes.current.strokeThin, palette.borderStrong ?: palette.border),
            modifier = Modifier
                .fillMaxWidth()
                .height(96.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(
                    modifier = Modifier
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                        .background(palette.accentSoft)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = artifact.tag,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.accentText,
                        maxLines = 1,
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = artifact.caption,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = artifact.subCaption,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = artifact.title,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = artifact.meta,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun previewEverythingHubArtifacts(): List<EverythingHubArtifact> = listOf(
    EverythingHubArtifact(
        id = "a1",
        tag = "UI · 48",
        caption = "Light + Warm Dark",
        subCaption = "Frosted chrome",
        title = "Dua app design",
        meta = "Design · 4 hr ago",
    ),
    EverythingHubArtifact(
        id = "a2",
        tag = "SHEET",
        caption = "Token matrix",
        subCaption = "WCAG AA verified",
        title = "Dua token sheet",
        meta = "Sheet · 1 wk ago",
    ),
    EverythingHubArtifact(
        id = "a3",
        tag = "SPEC",
        caption = "Dua Warm 5",
        subCaption = "Lato + JetBrains",
        title = "Design spec",
        meta = "Doc · 2 d ago",
    ),
)

@Preview(name = "Everything Hub — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun EverythingHubLight() = DuaGenAITheme(darkTheme = false) {
    val tasks = previewEverythingHubTasks()
    EverythingHubOverlay(
        tasks = tasks,
        openCount = tasks.size,
        onOpenTask = {},
        onOpenArtifact = {},
        onOpenSearch = {},
        artifacts = previewEverythingHubArtifacts(),
        onBack = {},
        onOpenTasks = {},
        onOpenSpace = {},
        onOpenAgents = {},
        onAsk = {},
        onOpenVoiceLive = {},
    )
}

@Preview(name = "Everything Hub — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun EverythingHubDark() = DuaGenAITheme(darkTheme = true) {
    val tasks = previewEverythingHubTasks()
    EverythingHubOverlay(
        tasks = tasks,
        openCount = tasks.size,
        onOpenTask = {},
        onOpenArtifact = {},
        onOpenSearch = {},
        artifacts = previewEverythingHubArtifacts(),
        onBack = {},
        onOpenTasks = {},
        onOpenSpace = {},
        onOpenAgents = {},
        onAsk = {},
        onOpenVoiceLive = {},
    )
}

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

private val previewAgentConversations = listOf(
    ConversationItem(
        id = "c1",
        title = "Weekend trip planner",
        agentId = "travel-agent",
        pinned = true,
        lastMessagePreview = "Saved the itinerary and train options to Space.",
        lastMessageAt = "2m",
    ),
    ConversationItem(
        id = "c2",
        title = "Release notes draft",
        agentId = "writer-agent",
        lastMessagePreview = "Summarized PRs merged since v1.0.",
        lastMessageAt = "1h",
    ),
    ConversationItem(
        id = "c3",
        title = "Design token audit",
        agentId = "design-agent",
        lastMessagePreview = "Checked frosted glass rim opacity across light & dark.",
        lastMessageAt = "Yesterday",
    ),
)

@Preview(name = "Home Agent — populated — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun HomeAgentPopulatedLight() = DuaGenAITheme(darkTheme = false) {
    HomeScreen(
        mode = HomeMode.Agent,
        conversationsState = ConversationsUiState.Loaded(previewAgentConversations),
    )
}

@Preview(name = "Home Agent — populated — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun HomeAgentPopulatedDark() = DuaGenAITheme(darkTheme = true) {
    HomeScreen(
        mode = HomeMode.Agent,
        conversationsState = ConversationsUiState.Loaded(previewAgentConversations),
    )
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

/**
 * Every chat started from "+" is saved with the same title, "Dua"
 * ([DUA_THREAD_TITLE]), so the Home list read "Dua, Dua, Dua" and the chats
 * could not be told apart. Such a row shows its message as the title and the
 * agent name ("Dua") under it. Named chats, groups and teams keep their title.
 */
internal fun hasDefaultChatTitle(item: ConversationItem): Boolean {
    if (item.isGroup) return false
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

@Preview(name = "Dua Home Center — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun DuaHomeCenterPreview() = DuaGenAITheme(darkTheme = false) {
    DuaHomeCenter(
        userName = "Fareed",
        needsYouCount = 2,
        onOpenHub = {},
    )
}
