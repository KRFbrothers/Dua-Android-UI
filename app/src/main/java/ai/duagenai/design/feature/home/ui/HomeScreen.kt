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

import ai.duagenai.design.R
import ai.duagenai.design.core.data.ConversationsUiState
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.MaxContentWidth
import ai.duagenai.design.core.designsystem.quietLuxuryAmbientGlow
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.model.ConversationItem
import ai.duagenai.design.core.ui.ChatBar
import ai.duagenai.design.core.ui.DuaAlertDialog
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.DuaIcons
import ai.duagenai.design.core.ui.DuaMenuCircle
import ai.duagenai.design.core.ui.DuaProfileMonogram
import ai.duagenai.design.core.ui.DuaSheet
import ai.duagenai.design.core.ui.DuaTextField
import ai.duagenai.design.core.ui.DuaTopBarCapsule
import ai.duagenai.design.core.ui.DuaTopBarCapsuleButton
import ai.duagenai.design.core.ui.minTouchTarget
import ai.duagenai.design.core.ui.rememberDictation
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import java.util.Calendar
import kotlinx.coroutines.launch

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
 * The home destinations (owner decision 22 Dec 2026): the dock capsule holds
 * Chats ([Dua]), the Everything Hub ([Hub], where the Tasks tab was) and
 * [Space]; the dock circle is Agents chats ([Chats]); [Managed] (Agents) is
 * the robot button in the Agents chats top bar, not a dock tab.
 */
enum class HomeTab(@param:StringRes val labelRes: Int) {
    /** The Dua AI home (greeting, composer), labelled "Chats". Same route as [Chats]; the mode tells them apart. */
    Dua(R.string.home_tab_dua),
    /** The Everything Hub ([EverythingHubScreen]); all task work starts here, and All tasks opens on top of it. */
    Hub(R.string.everything_hub_open),
    /** Space, with its Canvases and Memory panes; its route is still `artifacts`. */
    Space(R.string.home_tab_space),
    /** The agent chats list, labelled "Agents chats": the dock's circle. */
    Chats(R.string.home_tab_chats),
    /** The Agents screen, opened from the Agents chats top bar's robot button. */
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
    /** Dua home's plugin button: the connected servers and built-in tools. */
    onOpenPlugins: () -> Unit = {},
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
    /** Whether a task waits for the owner ([ai.duagenai.design.core.data.TaskAttention]): a dot on the Everything Hub. */
    hasTasksAttention: Boolean = false,
    /** How many tasks wait for the owner; above 0 the line under the greeting reads "2 tasks need you". */
    needsYouCount: Int = 0,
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
    onRenameConversation: (ConversationItem, String) -> Unit = { _, _ -> },
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    var localSearchQuery by rememberSaveable { mutableStateOf("") }
    var localFilter by rememberSaveable { mutableStateOf(HomeFilter.All) }
    var filterSheetOpen by rememberSaveable { mutableStateOf(false) }
    var pendingDeleteId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingRenameId by rememberSaveable { mutableStateOf<String?>(null) }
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
                 * The line and the dock's middle icon open the hub. */
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth().quietLuxuryAmbientGlow()
                        .testTag("dua_home_center"),
                ) {
                    DuaHomeCenter(
                        userName = userName,
                        needsYouCount = needsYouCount,
                        onOpenHub = { onSelectTab(HomeTab.Hub) },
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
                            onOpenPlugins = onOpenPlugins,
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
                            modifier = Modifier.testTag("dua_home_composer"),
                        )
                        Spacer(Modifier.height(4.dp))
                        HomeBottomNav(
                            selected = HomeTab.Dua,
                            onSelect = onSelectTab,
                            hasUnreadSpace = hasUnreadSpace,
                            hasTasksAttention = hasTasksAttention,
                        )
                    }
                }
            } else {
                /* ================= AGENT MODE =================
                 * The reference's chat-list home: badge + "Dua Gen AI" · plus, then filter + Search, then the scrolling list (hero
                 * card, Pinned, Chats) with the floating dock drawn OVER it.
                 * No composer. */
                // Chats top bar (canvas `Chats`): filter, search and Agents in one row.
                // The sidebar opens by a swipe from the left edge (and from Dua home's menu).
                ChatsHomeTopBar(
                    query = activeQuery,
                    onQueryChange = updateQuery,
                    filterActive = filterOn,
                    onOpenFilter = { filterSheetOpen = true },
                    onOpenAgents = { onSelectTab(HomeTab.Managed) },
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
                            onRequestRenameConversation = { item -> pendingRenameId = item.id },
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
                    ai.duagenai.design.core.designsystem.DuaAnimatedVisibility(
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
        val pendingRename = displayedConversations.firstOrNull { it.id == pendingRenameId }
            ?: loadedConversations.firstOrNull { it.id == pendingRenameId }
        pendingRename?.let { item ->
            ConversationRenameDialog(
                item = item,
                onDismiss = { pendingRenameId = null },
                onConfirm = { newTitle ->
                    pendingRenameId = null
                    onRenameConversation(item, newTitle)
                }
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
 * the sidebar and the right capsule holds Plugins and the profile, which opens
 * Settings. The Everything Hub is in the dock (owner decision 22 Dec 2026) and
 * Agents opens from the Agents chats top bar (owner decision 23 Dec 2026).
 */
@Composable
private fun DuaHomeTopBar(
    userName: String,
    onOpenDrawer: () -> Unit,
    onOpenPlugins: () -> Unit,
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

        DuaTopBarCapsule(modifier = Modifier.align(Alignment.CenterEnd)) {
            DuaTopBarCapsuleButton(
                contentDescription = stringResource(R.string.home_plugins),
                onClick = onOpenPlugins,
                modifier = Modifier.testTag("dua_home_top_plugins"),
            ) {
                Icon(
                    imageVector = DuaIcons.Puzzle,
                    contentDescription = null,
                    tint = ink,
                    modifier = Modifier.size(sizes.iconBase),
                )
            }
            DuaTopBarCapsuleButton(
                contentDescription = stringResource(R.string.dua_home_settings_cd),
                onClick = onOpenSettings,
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
 * line says how many ("2 tasks need you"); otherwise it is the hub's name under the tagline.
 * Bottom padding clears the composer and the floating dock.
 */
@Composable
internal fun DuaHomeCenter(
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
                // Clears the floating top bar and the floating composer + dock.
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
                verticalArrangement = Arrangement.spacedBy(spacing.smd),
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
                        modifier = Modifier.padding(horizontal = spacing.smd),
                    )
                }
                Spacer(Modifier.height(spacing.xs))
                val ink = if (needsYou) palette.accentText else palette.textPrimary
                Surface(
                    onClick = onOpenHub,
                    shape = CircleShape,
                    color = if (needsYou) palette.accentSoft else palette.bgSurface,
                    border = BorderStroke(sizes.strokeThin, palette.borderStrong),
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
                            imageVector = DuaIcons.ChevronRight,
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
 * The quick composer of Dua home (Dua-Duet `HomeScreen`) and the Everything Hub: the shared [ChatBar] with
 * the "Message Dua" hint, or the hub's own. Send hands the text to [onSend] and clears the
 * field; `+` opens Dua AI, where the attach sheet lives; Dictate fills the
 * field by voice; the empty-field Voice button opens Voice Live.
 */
@Composable
internal fun DuaHomeComposer(
    onSend: (String) -> Unit,
    onAttach: () -> Unit,
    onOpenVoiceLive: () -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
    placeholder: String = stringResource(R.string.dua_home_composer_hint),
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
        placeholder = placeholder,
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
        modifier = modifier,
    )
}

/**
 * Rename one conversation from the Home/Chats thread menu.
 * Save stays disabled for empty/whitespace-only or unchanged titles.
 */
@Composable
internal fun ConversationRenameDialog(item: ConversationItem, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    val spacing = LocalDuaGenAISpacing.current
    var title by rememberSaveable(item.id) { mutableStateOf(item.title) }
    val next = conversationRenameTitle(title, item.title)
    DuaAlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.xxl)
            .widthIn(max = 420.dp),
        title = { Text(stringResource(R.string.home_chat_rename_title)) },
        text = {
            DuaTextField(
                value = title,
                onValueChange = { title = it.take(MAX_CONVERSATION_TITLE_LENGTH) },
                singleLine = true,
                label = { Text(stringResource(R.string.home_chat_rename_label)) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { next?.let(onConfirm) }),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_chat_rename_field")
            )
        },
        confirmButton = {
            DuaButton(
                onClick = { next?.let(onConfirm) },
                enabled = next != null,
                modifier = Modifier
                    .minTouchTarget()
                    .testTag("home_chat_rename_save")
            ) {
                Text(stringResource(R.string.home_chat_rename_save))
            }
        },
        dismissButton = {
            DuaButton(
                variant = DuaButtonVariant.Outline,
                onClick = onDismiss,
                modifier = Modifier.minTouchTarget()
            ) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

/** Dua-Duet `HomeScreen`: the centre column is at most 520dp wide. */
private val DuaHomeCenterMaxWidth = 520.dp
