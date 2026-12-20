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
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.designsystem.teamilyPressScale
import ai.duagenai.design.core.ui.DuaSmartOrbState
import ai.duagenai.design.core.ui.ChatBar
import ai.duagenai.design.core.ui.rememberDictation
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.ui.graphics.Brush
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.TaskAlt
import ai.duagenai.design.core.ui.Monogram
import ai.duagenai.design.core.designsystem.DuagenAITileMint
import ai.duagenai.design.core.designsystem.DuagenAIInk
import ai.duagenai.design.core.ui.DuaSmartPillFab
import ai.duagenai.design.core.ui.DuaAlertDialog
import ai.duagenai.design.core.ui.DuaBadgedAvatar
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.DuaChip
import ai.duagenai.design.core.ui.DuaDivider
import ai.duagenai.design.core.ui.DuaEmptyIcon
import ai.duagenai.design.core.ui.DuaEmptyState
import ai.duagenai.design.core.common.DuaFeatures
import ai.duagenai.design.core.ui.DuaIconButton
import ai.duagenai.design.core.ui.DuaSearchField
import ai.duagenai.design.core.ui.DuaSheet
import ai.duagenai.design.core.ui.minTouchTarget
import ai.duagenai.design.core.ui.rememberDuaHaptics
import ai.duagenai.design.core.model.ConversationItem
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.feature.tasks.ui.DuaTaskAction
import ai.duagenai.design.core.data.ConversationsUiState
import ai.duagenai.design.core.ui.DuaMark
import ai.duagenai.design.nav.DUA_THREAD_TITLE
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
import androidx.compose.material.icons.filled.Add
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
 *  Everything visual comes from the kit's own tokens — Brand Clay and Ember, Inter,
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
    /** How many tasks wait for the owner; above 0 the Pulse header reads "NEEDS YOU (n)". */
    pulseNeedsYouCount: Int = 0,
    /** The Pulse's All tasks opens the Tasks tab. */
    onOpenTasks: () -> Unit = {},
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

    // Layered look (canvas): Dua mode uses `bgCanvas` (#F6F8F5 / #1D2120) under a
    // `bgSurface` (#FFFFFF / #282E2C) sheet per `Main.dc.html`; Agent mode keeps
    // `bgLayerBase` under `bgCanvas`.
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(if (mode == HomeMode.Dua) palette.bgCanvas else palette.bgLayerBase)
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
                /* ================= DUA MODE (Duet touch guide) =================
                 * Top bar: menu circle (sidebar) · Dua pill (opens Dua AI) ·
                 * [Agents | profile → Settings]. Centre: Smart Pill orb,
                 * greeting and tagline, with the composer and dock at the bottom. */
                DuaHomeTopBar(
                    userName = userName,
                    onOpenDrawer = onOpenDrawer,
                    onOpenDuaAi = onOpenDuaAiChat,
                    onOpenAgents = { onSelectTab(HomeTab.Managed) },
                    onOpenSettings = onOpenSettings,
                )
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    var pulseBusy by remember { mutableStateOf<Set<String>>(emptySet()) }
                    val pulseFailed = stringResource(R.string.tasks_action_failed)
                    val res = LocalResources.current
                    val firstPulseTitle = pulseTasks.firstOrNull()?.title
                    val smartPrompts = remember(firstPulseTitle, smartPromptMemoryTitle, res) {
                        buildHomeSmartPrompts(
                            taskTitle = firstPulseTitle,
                            memoryTitle = smartPromptMemoryTitle,
                            nextSteps = { res.getString(R.string.home_prompt_next_steps, it) },
                            apply = { res.getString(R.string.home_prompt_apply, it) },
                            fallbacks = listOf(
                                res.getString(R.string.home_prompt_plan_today),
                                res.getString(R.string.home_prompt_notes_to_tasks),
                                res.getString(R.string.home_prompt_review_memory),
                            ),
                        )
                    }
                    DuaHomeCenter(
                        userName = userName,
                        onOpenDuaAi = onOpenDuaAiChat,
                        onOpenVoiceLive = onOpenVoiceLive,
                        modifier = Modifier.fillMaxSize(),
                        pulse = {
                            HomeWorkspacePulse(
                                tasks = pulseTasks,
                                needsYouCount = pulseNeedsYouCount,
                                busyTaskIds = pulseBusy,
                                onOpenTasks = onOpenTasks,
                                onAction = if (onPulseAction != null) {
                                    { task, action ->
                                        renameScope.launch {
                                            pulseBusy = pulseBusy + task.id
                                            try {
                                                onPulseAction(task, action)
                                            } catch (e: kotlinx.coroutines.CancellationException) {
                                                throw e
                                            } catch (e: Exception) {
                                                snackbarHostState.showSnackbar(e.message?.takeIf { it.isNotBlank() } ?: pulseFailed)
                                            } finally {
                                                pulseBusy = pulseBusy - task.id
                                            }
                                        }
                                    }
                                } else null,
                                modifier = Modifier.padding(top = LocalDuaGenAISpacing.current.sm),
                            )
                        },
                        hasPulse = pulseTasks.isNotEmpty(),
                        prompts = {
                            HomeSmartPrompts(
                                prompts = smartPrompts,
                                onPrompt = onSendDuaMessage,
                                modifier = Modifier.padding(top = LocalDuaGenAISpacing.current.xs),
                            )
                        },
                    )
                    // Dua-Duet: the quick composer sits on a canvas scrim right
                    // above the dock. Send starts a new Dua thread with the text.
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            // ChatBar keeps itself above the keyboard
                            // (imePadding); the dock hides while it is open.
                            .fillMaxWidth(),
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(spacing.s20)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, palette.bgCanvas.copy(alpha = 0.97f)),
                                    ),
                                ),
                        )
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .background(palette.bgCanvas.copy(alpha = 0.97f)),
                        ) {
                            DuaHomeComposer(
                                onSend = onSendDuaMessage,
                                onAttach = onOpenDuaAiChat,
                                onOpenVoiceLive = onOpenVoiceLive,
                                snackbarHostState = snackbarHostState,
                                modifier = Modifier.padding(horizontal = spacing.sm),
                            )
                            HomeBottomNav(
                                selected = HomeTab.Dua,
                                onSelect = onSelectTab,
                                hasUnreadSpace = hasUnreadSpace,
                                hasTasksAttention = hasTasksAttention,
                            )
                        }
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
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(palette.bgCanvas, TeamilyShapes.sheetTop),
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
                    HomeBottomNav(
                        selected = HomeTab.Chats,
                        onSelect = onSelectTab,
                        hasUnreadSpace = hasUnreadSpace,
                        hasTasksAttention = hasTasksAttention,
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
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
                .padding(bottom = spacing.s112),
        )
    }
}

/**
 * Dua home's top bar, as the owner's Duet touch guide: the menu circle opens
 * the sidebar (1), the centre pill with the Dua mark opens Dua AI (2), and the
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
    val edge = BorderStroke(sizes.strokeThin, palette.border)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.homeGutter, vertical = spacing.s12),
    ) {
        val menuCd = stringResource(R.string.home_open_menu_cd)
        Surface(
            onClick = onOpenDrawer,
            shape = CircleShape,
            color = palette.bgGlass,
            border = edge,
            shadowElevation = sizes.topBarMenuShadow,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .size(sizes.touchTarget)
                .semantics { contentDescription = menuCd },
        ) {
            Box(contentAlignment = Alignment.Center) {
                DuaSidebarMenuGlyph(tint = ink, modifier = Modifier.size(sizes.iconBase))
            }
        }

        val pillCd = stringResource(R.string.dua_home_pill_cd)
        Surface(
            onClick = onOpenDuaAi,
            shape = CircleShape,
            color = palette.bgGlass,
            border = edge,
            shadowElevation = sizes.chromeShadow,
            modifier = Modifier
                .align(Alignment.Center)
                .heightIn(min = sizes.touchTarget)
                .testTag("dua_home_top_pill")
                .semantics(mergeDescendants = true) { contentDescription = pillCd },
        ) {
            Row(
                modifier = Modifier.padding(start = spacing.xs, end = spacing.md),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                Box(Modifier.size(sizes.touchTarget), contentAlignment = Alignment.Center) {
                    DuaMark(size = sizes.iconLg)
                }
                Text(
                    text = stringResource(R.string.dua_ai_title),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = ink,
                )
            }
        }

        Surface(
            shape = CircleShape,
            color = palette.bgGlass,
            border = edge,
            shadowElevation = sizes.chromeShadow,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .heightIn(min = sizes.touchTarget),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = spacing.xxs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DuaTopBarCapsuleButton(
                    contentDescription = stringResource(R.string.home_tab_agents),
                    onClick = onOpenAgents,
                    modifier = Modifier.testTag("dua_home_top_agents"),
                ) {
                    Icon(Icons.Outlined.SmartToy, contentDescription = null, tint = ink, modifier = Modifier.size(sizes.iconBase))
                }
                DuaTopBarCapsuleButton(
                    contentDescription = stringResource(R.string.dua_home_settings_cd),
                    onClick = onOpenSettings,
                ) {
                    Box(
                        modifier = Modifier
                            .size(sizes.topBarAvatar)
                            .clip(CircleShape)
                            .background(DuagenAITileMint)
                            .border(sizes.strokeThin, palette.border, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = Monogram.initial(userName) ?: stringResource(R.string.dua_home_avatar_fallback),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = DuagenAIInk,
                        )
                    }
                }
            }
        }
    }
}

/** One 48dp circular tap target inside the top bar's right capsule. */
@Composable
private fun DuaTopBarCapsuleButton(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .size(LocalDuaGenAISizes.current.touchTarget)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/** Two-line sidebar glyph matching `Main.dc.html` (`M4 8h16M4 15h10`). */
@Composable
private fun DuaSidebarMenuGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val strokeWidth = TeamilyStroke.icon.toPx()
        val left = size.width * (4f / 24f)
        val topRight = size.width * (20f / 24f)
        val bottomRight = size.width * (14f / 24f)
        val y1 = size.height * (8f / 24f)
        val y2 = size.height * (15f / 24f)
        drawLine(tint, Offset(left, y1), Offset(topRight, y1), strokeWidth, StrokeCap.Round)
        drawLine(tint, Offset(left, y2), Offset(bottomRight, y2), strokeWidth, StrokeCap.Round)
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
 * Dua home's centre, as Dua-Duet `HomeScreen`: the Smart Pill orb above the
 * greeting and the tagline, centred on the canvas. Tap opens Dua AI, hold opens
 * Voice Live. Bottom padding clears the floating dock.
 */
@Composable
private fun DuaHomeCenter(
    userName: String,
    onOpenDuaAi: () -> Unit,
    onOpenVoiceLive: () -> Unit,
    modifier: Modifier = Modifier,
    /** The Workspace Pulse under the tagline; with [hasPulse] the centre starts at the top, as in Dua-Duet. */
    pulse: @Composable () -> Unit = {},
    hasPulse: Boolean = false,
    /** Dua-Duet's smart prompt chips, right under the Pulse. */
    prompts: @Composable () -> Unit = {},
) {
    val spacing = LocalDuaGenAISpacing.current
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
    BoxWithConstraints(modifier = modifier.testTag("dua_home_center")) {
        val viewport = maxHeight
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = viewport)
                .navigationBarsPadding()
                .padding(horizontal = spacing.s20)
                // Clears the composer and the dock below it.
                .padding(bottom = spacing.s112 + LocalDuaGenAISizes.current.dockHeight),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = if (hasPulse) Arrangement.Top else Arrangement.Center,
        ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = DuaHomeCenterMaxWidth),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.smd),
        ) {
            DuaSmartPillFab(
                state = DuaSmartOrbState.IDLE,
                isCollapsed = true,
                onTap = onOpenDuaAi,
                onLongPressVoice = onOpenVoiceLive,
                modifier = Modifier.testTag("home_smart_pill_orb"),
            )
            Text(
                text = greeting,
                style = MaterialTheme.typography.displaySmall,
                color = palette.textPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .testTag("home_greeting_title")
                    .semantics { heading() },
            )
            Text(
                text = stringResource(R.string.dua_home_tagline),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
                textAlign = TextAlign.Center,
            )
            pulse()
            prompts()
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
 * full-width pill search bar and the Brand Clay "+" circle in one row. There is no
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

        // The Brand Clay "+" circle opens the real-action menu.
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
 * out as the owner's Duet touch guide: a 58dp frosted capsule with icon-only
 * Chats, Tasks and Canvases tabs, and Agents chats as its own 58dp circle
 * beside it. The tabs keep their names for TalkBack; the
 * selected tab sits on a `secondaryContainer` pill (Dua-Duet `chromeActive`).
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
    val edge = BorderStroke(sizes.strokeThin, palette.border)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = spacing.homeGutter, vertical = spacing.s12),
        horizontalArrangement = Arrangement.spacedBy(spacing.s12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = CircleShape,
            color = palette.bgGlass,
            border = edge,
            shadowElevation = sizes.chromeShadow,
            modifier = Modifier
                .weight(1f)
                .height(sizes.dockHeight),
        ) {
            Row(
                // One tab list for TalkBack: the Agents chats circle joins it below.
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.sm)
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
                            .height(sizes.touchTarget)
                            .teamilyPressScale(interaction, targetScale = 0.97f)
                            .clip(CircleShape)
                            .background(if (active) scheme.secondaryContainer else Color.Transparent)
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
                        Box {
                            DockGlyph(
                                tab = tab,
                                active = active,
                                tint = if (active) palette.textPrimary else palette.textSecondary,
                            )
                            if (showDot) {
                                // Ember dot with a theme-surface outline.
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
                .size(sizes.dockHeight)
                .shadow(sizes.chromeShadow, CircleShape)
                .clip(CircleShape)
                .background(if (agentsActive) palette.accentSoft else palette.bgSurface)
                .border(
                    sizes.strokeThin,
                    if (agentsActive) palette.accent.copy(alpha = 0.45f) else palette.border,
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
                },
            contentAlignment = Alignment.Center,
        ) {
            DockGlyph(
                tab = HomeTab.Chats,
                active = agentsActive,
                tint = if (agentsActive) palette.accentText else palette.textSecondary,
            )
        }
    }
}

/**
 * One 22dp dock glyph, as the Duet touch guide: a chat bubble for Chats, a
 * check for Tasks, layers for Canvases and two bubbles for Agents chats.
 */
@Composable
private fun DockGlyph(tab: HomeTab, active: Boolean, tint: Color) {
    val iconSize = LocalDuaGenAISizes.current.iconLg
    val icon = when (tab) {
        HomeTab.Dua -> if (active) Icons.Rounded.ChatBubble else Icons.Outlined.ChatBubbleOutline
        HomeTab.Tasks -> Icons.Outlined.TaskAlt
        HomeTab.Space -> Icons.Outlined.Layers
        HomeTab.Chats -> Icons.Outlined.Forum
        HomeTab.Managed -> Icons.Outlined.SmartToy
    }
    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(iconSize))
}

@Preview(name = "Home Dua — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun HomeDuaLight() = DuaGenAITheme(darkTheme = false) { HomeScreen(mode = HomeMode.Dua, userName = "Fareed") }

@Preview(name = "Home Dua — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun HomeDuaDark() = DuaGenAITheme(darkTheme = true) { HomeScreen(mode = HomeMode.Dua, userName = "Fareed") }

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
