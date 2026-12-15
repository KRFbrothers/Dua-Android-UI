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
import ai.duagenai.design.core.ui.DuaAlertDialog
import ai.duagenai.design.core.ui.DuaAvatar
import ai.duagenai.design.core.ui.DuaBadgedAvatar
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.DuaChip
import ai.duagenai.design.core.ui.DuaDivider
import ai.duagenai.design.core.ui.DuaEmptyIcon
import ai.duagenai.design.core.ui.DuaEmptyState
import ai.duagenai.design.core.ui.DuaFeatures
import ai.duagenai.design.core.ui.DuaIconButton
import ai.duagenai.design.core.ui.DuaSearchField
import ai.duagenai.design.core.ui.DuaSheet
import ai.duagenai.design.core.ui.minTouchTarget
import ai.duagenai.design.core.ui.rememberDuaHaptics
import ai.duagenai.design.data.ConversationItem
import ai.duagenai.design.data.ConversationsUiState
import ai.duagenai.design.data.LatestMorningBrief
import ai.duagenai.design.data.MorningBriefStatus
import ai.duagenai.design.duaavatar.DuaMark
import ai.duagenai.design.feature.home.HomeFilter
import ai.duagenai.design.feature.home.visibleHomeConversations
import ai.duagenai.design.feature.home.visibleHomeFilters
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
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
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
import androidx.compose.runtime.compositionLocalOf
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.toUpperCase
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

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
 *      • bottom: floating capsule dock drawn over the list, as in the reference.
 *        Discover is omitted while `DuaFeatures.discoverTab` is false.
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
    /** Bottom navigation. Only Chats / Managed / Discover have screens. */
    onSelectTab: (HomeTab) -> Unit = {},
    /**
     * Opens Dua AI's thread. Used by the Morning brief's "Reply to Dua" button
     * in Dua mode and the hero card in Chats mode.
     */
    onOpenDuaAiChat: () -> Unit = {},
    /**
     * Opens one of the chat rows. Each row already has a stable id; the
     * host uses the same chat route as the drawer history.
     */
    @Suppress("UNUSED_PARAMETER")
    onOpenListedChat: (chatId: String, title: String) -> Unit = { _, _ -> },
    /**
     * Starts a new Dua thread with the given prompt (used by "Start my day").
     */
    onSendDuaMessage: (String) -> Unit = {},
    @Suppress("UNUSED_PARAMETER")
    onOpenCreate: (String) -> Unit = {},
    @Suppress("UNUSED_PARAMETER")
    onOpenVoiceLive: () -> Unit = {},
    /** Dua home's Jump back in tiles and Morning brief rows: each opens its screen. */
    onOpenTasks: () -> Unit = {},
    onOpenSchedule: () -> Unit = {},
    onOpenMake: () -> Unit = {},
    onOpenCode: () -> Unit = {},
    onOpenComputers: () -> Unit = {},
    /** The time line on the Morning brief card. Signed out starts as not scheduled. */
    morningBrief: MorningBriefTime = MorningBriefTime.NotScheduled,
    /** Real Morning brief content + generated time from `GET /api/brief/latest`. */
    latestBrief: MorningBriefState = MorningBriefState.Fallback,
    /** The rows on the Today card. Signed out starts empty. */
    today: TodaySchedule = TodaySchedule.Loaded(emptyList()),
    /** Tasks waiting or running, for the Tasks tile. Null (signed out, loading or failed) keeps the plain subtitle. */
    openTasks: Int? = null,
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
                /* ================= DUA MODE (`Main.dc.html`) =================
                 * Top bar: sidebar menu circle · settings gear circle.
                 * Sheet: date + greeting, Morning brief card, Jump back in grid
                 * (Tasks, Schedule, Make, Code, Computers), Today schedule card,
                 * Dua AI suggests (Make) card, with the floating dock
                 * overlaid at the bottom. Discover is omitted while
                 * `DuaFeatures.discoverTab` is false. */
                DuaHomeTopBar(
                    onOpenDrawer = onOpenDrawer,
                    onOpenSettings = onOpenSettings,
                )
                val startDayPrompt = stringResource(R.string.dua_home_start_day_prompt)
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .shadow(elevation = 2.dp, shape = TeamilyShapes.sheetTop)
                        .clip(TeamilyShapes.sheetTop)
                        .background(palette.bgSurface, TeamilyShapes.sheetTop),
                ) {
                    DuaHomeFeed(
                        userName = userName,
                        onStartMyDay = { onSendDuaMessage(startDayPrompt) },
                        onReplyToDua = onOpenDuaAiChat,
                        onOpenTasks = onOpenTasks,
                        onOpenSchedule = onOpenSchedule,
                        onOpenMake = onOpenMake,
                        onOpenCode = onOpenCode,
                        onOpenComputers = onOpenComputers,
                        morningBrief = morningBrief,
                        latestBrief = latestBrief,
                        today = today,
                        openTasks = openTasks,
                        modifier = Modifier.fillMaxSize(),
                    )
                    HomeBottomNav(
                        selected = HomeTab.Dua,
                        onSelect = onSelectTab,
                        hasUnreadSpace = hasUnreadSpace,
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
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
                                onTogglePinConversation = onTogglePinConversation,
                                onRequestDeleteConversation = { item -> pendingDeleteId = item.id },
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
 * Dua home's top bar (`Main.dc.html`): the sidebar circle on the left and the
 * settings gear circle on the right, sitting directly on the canvas background.
 */
@Composable
private fun DuaHomeTopBar(
    onOpenDrawer: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val sizes = LocalDuaGenAISizes.current
    val spacing = LocalDuaGenAISpacing.current
    val ink = MaterialTheme.colorScheme.onSurface

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.gutter, vertical = spacing.s12),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DuaIconButton(
            onClick = onOpenDrawer,
            contentDescription = stringResource(R.string.home_open_menu_cd),
        ) {
            DuaSidebarMenuGlyph(tint = ink, modifier = Modifier.size(sizes.iconBase))
        }
        DuaIconButton(
            onClick = onOpenSettings,
            contentDescription = stringResource(R.string.dua_home_settings_cd),
        ) {
            Icon(
                Icons.Outlined.Settings,
                contentDescription = null,
                tint = ink,
                modifier = Modifier.size(sizes.iconBase),
            )
        }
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
 *  Discover is omitted while `DuaFeatures.discoverTab` is false.
 * ==========================================================================*/

/** Official pinned agent identity (Dua AI). Copy in UI reads from `strings.xml`. */
internal const val DUA_AI_TITLE = "Dua AI"
/** Mirrors `R.string.dua_ai_hero_subtitle`; the UI reads the resource. */
internal const val DUA_AI_HERO_SUBTITLE = "The official agent of Dua Gen AI"
internal const val DUA_AI_PINNED_SUBTITLE = "I'm Dua AI \u2014 the official agent of Dua Gen AI"

private val DuaHomeCardShape = RoundedCornerShape(22.dp)

/** What the home Morning brief card displays as its body and timestamp. */
sealed interface MorningBriefState {
    /** Loading, signed out, missing brief, or failed generation: shows `dua_home_brief_summary`. */
    data object Fallback : MorningBriefState

    /** Latest brief (`ok` or `empty`) generated at [createdAt]. */
    data class Ready(val text: String, val createdAt: String = "") : MorningBriefState
}

/** Maps a fetched brief into [MorningBriefState]; failed, blank, or missing briefs keep [MorningBriefState.Fallback]. */
fun resolveMorningBriefState(brief: LatestMorningBrief?): MorningBriefState {
    if (brief == null) return MorningBriefState.Fallback
    if (brief.status == MorningBriefStatus.Failed || brief.status == MorningBriefStatus.Unknown) {
        return MorningBriefState.Fallback
    }
    val text = brief.text.trim()
    if (text.isEmpty()) return MorningBriefState.Fallback
    return MorningBriefState.Ready(text = text, createdAt = brief.createdAt.trim())
}

/**
 * Dua home's sheet feed (`Main.dc.html`): date + greeting, Morning brief card,
 * Jump back in grid (Tasks, Schedule, Make, Code, Computers), Today schedule
 * card, and Dua AI suggests card. Bottom padding clears the floating dock.
 */
@Composable
private fun DuaHomeFeed(
    userName: String,
    onStartMyDay: () -> Unit,
    onReplyToDua: () -> Unit,
    onOpenTasks: () -> Unit,
    onOpenSchedule: () -> Unit,
    onOpenMake: () -> Unit,
    onOpenCode: () -> Unit,
    onOpenComputers: () -> Unit,
    morningBrief: MorningBriefTime,
    latestBrief: MorningBriefState,
    today: TodaySchedule,
    openTasks: Int?,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    Column(
        modifier = modifier
            .testTag("dua_home_feed")
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(
                start = spacing.homeGutter,
                end = spacing.homeGutter,
                top = spacing.xxl,
                bottom = spacing.s112,
            ),
        verticalArrangement = Arrangement.spacedBy(spacing.s20),
    ) {
        DuaGreetingHeader(userName = userName)
        DuaMorningBriefCard(
            onOpenTasks = onOpenTasks,
            onOpenSchedule = onOpenSchedule,
            onOpenCode = onOpenCode,
            onStartMyDay = onStartMyDay,
            onReplyToDua = onReplyToDua,
            morningBrief = morningBrief,
            latestBrief = latestBrief,
        )
        DuaHomeSectionHeader(title = stringResource(R.string.dua_home_jump_back_in))
        DuaJumpBackInGrid(
            openTasks = openTasks,
            today = today,
            onOpenTasks = onOpenTasks,
            onOpenSchedule = onOpenSchedule,
            onOpenMake = onOpenMake,
            onOpenCode = onOpenCode,
            onOpenComputers = onOpenComputers,
        )
        DuaHomeSectionHeader(
            title = stringResource(R.string.dua_home_today_title),
            actionLabel = stringResource(R.string.dua_home_see_schedule),
            onAction = onOpenSchedule,
        )
        DuaTodayCard(today = today, onOpenSchedule = onOpenSchedule)
        // The Dua AI suggests card is hidden for now (DuaFeatures.homeSuggests, owner decision 14 Dec 2026).
        if (DuaFeatures.homeSuggests) {
            DuaHomeSectionHeader(title = stringResource(R.string.dua_home_suggests_title))
            DuaSuggestsCard(onTryIt = onOpenMake)
        }
    }
}

@Composable
private fun DuaGreetingHeader(userName: String) {
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    val locales = LocalConfiguration.current.locales
    val locale = if (locales.isEmpty) Locale.US else locales[0]
    val todayLabel = remember(locale) {
        SimpleDateFormat("EEEE, d MMMM", locale).format(Date())
    }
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
    Column(
        modifier = Modifier.padding(horizontal = spacing.xs),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        Text(
            text = todayLabel,
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 13.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = scheme.onSurfaceVariant,
        )
        Text(
            text = greeting,
            style = MaterialTheme.typography.headlineLarge.copy(
                fontSize = 30.sp,
                lineHeight = 36.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.6).sp,
            ),
            color = scheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
    }
}

@Composable
private fun DuaMorningBriefCard(
    onOpenTasks: () -> Unit,
    onOpenSchedule: () -> Unit,
    onOpenCode: () -> Unit,
    onStartMyDay: () -> Unit,
    onReplyToDua: () -> Unit,
    morningBrief: MorningBriefTime,
    latestBrief: MorningBriefState = MorningBriefState.Fallback,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dua_home_morning_brief"),
        shape = DuaHomeCardShape,
        color = palette.accentSoft,
    ) {
        Column(
            modifier = Modifier.padding(spacing.s20),
            verticalArrangement = Arrangement.spacedBy(spacing.s14),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(TeamilyShapes.md)
                        .background(palette.accent),
                    contentAlignment = Alignment.Center,
                ) {
                    DuaSparkleMark(
                        color = TeamilyMarks.paper,
                        modifier = Modifier.size(sizes.iconBase),
                    )
                }
                Column {
                    Text(
                        text = stringResource(R.string.dua_home_brief_title),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = scheme.onSurface,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        text = when {
                            latestBrief is MorningBriefState.Ready && latestBrief.createdAt.isNotBlank() ->
                                stringResource(
                                    R.string.dua_home_brief_subtitle_made_at,
                                    formatChatTime(latestBrief.createdAt),
                                )
                            else -> when (morningBrief) {
                                MorningBriefTime.Unknown -> stringResource(R.string.dua_home_brief_subtitle_unknown)
                                MorningBriefTime.NotScheduled -> stringResource(R.string.dua_home_brief_subtitle_none)
                                is MorningBriefTime.At -> stringResource(R.string.dua_home_brief_subtitle_at, briefWhenText(morningBrief.trigger))
                            }
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clickable(role = Role.Button, onClick = onOpenSchedule)
                            .testTag("dua_home_brief_time"),
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                text = when (latestBrief) {
                    is MorningBriefState.Ready -> latestBrief.text
                    MorningBriefState.Fallback -> stringResource(R.string.dua_home_brief_summary)
                },
                modifier = Modifier.testTag("dua_home_brief_summary"),
                style = MaterialTheme.typography.bodyLarge,
                color = scheme.onSurface,
            )
            // Brief quick-action rows copy the Jump back in tiles and are hidden for now
            // (DuaFeatures.briefRows, owner decision 14 Dec 2026). Time, summary and CTAs stay.
            if (DuaFeatures.briefRows) {
                val dotTint = if (DuaGenAITheme.isDark) palette.accentText else palette.accent
                val items = listOfNotNull(
                    Triple(stringResource(R.string.dua_home_brief_item_tasks), stringResource(R.string.dua_bar_tasks), onOpenTasks),
                    Triple(stringResource(R.string.dua_home_brief_item_schedule), stringResource(R.string.schedule_title), onOpenSchedule),
                    // Code is hidden for now (DuaFeatures.code, owner decision 14 Dec 2026).
                    if (DuaFeatures.code) {
                        Triple(stringResource(R.string.dua_home_brief_item_code), stringResource(R.string.drawer_dest_code), onOpenCode)
                    } else {
                        null
                    },
                )
                Column(verticalArrangement = Arrangement.spacedBy(spacing.smd)) {
                    items.forEach { (label, tag, onClick) ->
                        Surface(
                            onClick = onClick,
                            shape = TeamilyShapes.lg,
                            color = palette.bgSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = sizes.touchTarget),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = spacing.s14, vertical = spacing.s12),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(spacing.s12),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(spacing.smd)
                                        .clip(CircleShape)
                                        .background(dotTint),
                                )
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = scheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = tag,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.smd),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    onClick = onStartMyDay,
                    shape = TeamilyShapes.capsule,
                    color = palette.accent,
                    modifier = Modifier.heightIn(min = sizes.touchTarget),
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = spacing.s20, vertical = spacing.s12),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.dua_home_start_day),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = TeamilyMarks.paper,
                            maxLines = 1,
                        )
                    }
                }
                Surface(
                    onClick = onReplyToDua,
                    shape = TeamilyShapes.capsule,
                    color = palette.bgSurface,
                    border = BorderStroke(sizes.strokeThin, palette.listCardEdge),
                    modifier = Modifier.heightIn(min = sizes.touchTarget),
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = spacing.s12),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.dua_home_reply_dua),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                            color = scheme.onSurface,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/** Four-point sparkle matching `Main.dc.html`'s Morning brief badge. */
@Composable
private fun DuaSparkleMark(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.50f, h * 0.125f)
            lineTo(w * 0.575f, h * 0.342f)
            lineTo(w * 0.792f, h * 0.417f)
            lineTo(w * 0.575f, h * 0.492f)
            lineTo(w * 0.50f, h * 0.708f)
            lineTo(w * 0.425f, h * 0.492f)
            lineTo(w * 0.208f, h * 0.417f)
            lineTo(w * 0.425f, h * 0.342f)
            close()
        }
        drawPath(path = path, color = color)
    }
}

@Composable
private fun DuaHomeSectionHeader(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val spacing = LocalDuaGenAISpacing.current
    val palette = teamilyPalette()
    val scheme = MaterialTheme.colorScheme
    val linkTint = if (DuaGenAITheme.isDark) palette.accentText else palette.primaryInk
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = spacing.xs, end = spacing.xs, top = spacing.xs),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f, fill = false)
                .semantics { heading() },
        )
        if (actionLabel != null && onAction != null) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = linkTint,
                modifier = Modifier
                    .clip(TeamilyShapes.xs)
                    .clickable(role = Role.Button, onClick = onAction)
                    .minTouchTarget()
                    .padding(horizontal = spacing.xs, vertical = spacing.sm),
            )
        }
    }
}

@Composable
private fun DuaJumpBackInGrid(
    openTasks: Int?,
    today: TodaySchedule,
    onOpenTasks: () -> Unit,
    onOpenSchedule: () -> Unit,
    onOpenMake: () -> Unit,
    onOpenCode: () -> Unit,
    onOpenComputers: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    val scheme = MaterialTheme.colorScheme
    val iconTint = if (DuaGenAITheme.isDark) palette.accentText else palette.accent
    val iconShape = RoundedCornerShape(14.dp)

    Column(verticalArrangement = Arrangement.spacedBy(spacing.md)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            DuaJumpBackInTile(
                icon = Icons.Outlined.CheckBox,
                title = stringResource(R.string.dua_bar_tasks),
                subtitle = when {
                    openTasks == null -> stringResource(R.string.dua_home_tile_tasks_sub)
                    openTasks == 0 -> stringResource(R.string.dua_home_tile_tasks_none)
                    else -> pluralStringResource(R.plurals.dua_home_tile_tasks_open, openTasks, openTasks)
                },
                iconTint = iconTint,
                iconShape = iconShape,
                onClick = onOpenTasks,
                modifier = Modifier.weight(1f),
            )
            DuaJumpBackInTile(
                icon = Icons.Outlined.CalendarMonth,
                title = stringResource(R.string.schedule_title),
                subtitle = when {
                    today !is TodaySchedule.Loaded -> stringResource(R.string.dua_home_tile_schedule_sub)
                    today.items.isEmpty() -> stringResource(R.string.dua_home_tile_schedule_none)
                    else -> pluralStringResource(R.plurals.dua_home_tile_schedule_today, today.items.size, today.items.size)
                },
                iconTint = iconTint,
                iconShape = iconShape,
                onClick = onOpenSchedule,
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            DuaJumpBackInTile(
                icon = Icons.Outlined.Edit,
                title = stringResource(R.string.dua_bar_make),
                subtitle = stringResource(R.string.dua_home_tile_make_sub),
                iconTint = iconTint,
                iconShape = iconShape,
                onClick = onOpenMake,
                modifier = Modifier.weight(1f),
            )
            // Code and Computers are hidden for now (DuaFeatures, owner decision 14 Dec 2026).
            if (DuaFeatures.code) {
                DuaJumpBackInTile(
                    icon = Icons.Outlined.Code,
                    title = stringResource(R.string.drawer_dest_code),
                    subtitle = stringResource(R.string.dua_home_tile_code_sub),
                    iconTint = iconTint,
                    iconShape = iconShape,
                    onClick = onOpenCode,
                    modifier = Modifier.weight(1f),
                )
            } else {
                // Keeps Make the same width as the tiles above it.
                Spacer(Modifier.weight(1f))
            }
        }
        if (DuaFeatures.computers) Surface(
            onClick = onOpenComputers,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 76.dp),
            shape = DuaHomeCardShape,
            color = palette.navTabFill,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(spacing.lg),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.s14),
            ) {
                Box(
                    modifier = Modifier
                        .size(sizes.avatarList)
                        .clip(iconShape)
                        .background(palette.accentSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Outlined.Computer,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(sizes.iconLg),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                ) {
                    Text(
                        text = stringResource(R.string.dua_bar_computers),
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(R.string.dua_home_tile_computers_sub),
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(sizes.iconBase),
                )
            }
        }
    }
}

@Composable
private fun DuaJumpBackInTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    iconTint: Color,
    iconShape: RoundedCornerShape,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 112.dp),
        shape = DuaHomeCardShape,
        color = palette.navTabFill,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 112.dp)
                .padding(spacing.lg),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier = Modifier
                    .size(sizes.avatarList)
                    .clip(iconShape)
                    .background(palette.accentSoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(sizes.iconLg),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun DuaTodayCard(today: TodaySchedule, onOpenSchedule: () -> Unit) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    val scheme = MaterialTheme.colorScheme
    // Each row is (time, title). A row with an empty time is a one-line status message.
    val untitled = stringResource(R.string.schedule_untitled)
    val rows: List<Pair<String, String>> = when (today) {
        TodaySchedule.Loading -> listOf("" to stringResource(R.string.dua_home_today_loading))
        TodaySchedule.Failed -> listOf("" to stringResource(R.string.dua_home_today_failed))
        is TodaySchedule.Loaded ->
            if (today.items.isEmpty()) {
                listOf("" to stringResource(R.string.dua_home_today_none))
            } else {
                today.items.map { item ->
                    formatClock12(item.hour, item.minute) to item.trigger.prompt.trim().ifEmpty { untitled }
                }
            }
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = DuaHomeCardShape,
        color = palette.bgSurface,
        border = BorderStroke(sizes.strokeThin, palette.listCardEdge),
    ) {
        Column(modifier = Modifier.padding(horizontal = spacing.lg, vertical = spacing.sm)) {
            rows.forEachIndexed { index, (time, title) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dua_home_today_row")
                        .clickable(role = Role.Button, onClick = onOpenSchedule)
                        .heightIn(min = sizes.touchTarget)
                        .padding(vertical = spacing.s12),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.s14),
                ) {
                    if (time.isNotEmpty()) Text(
                        text = time,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        modifier = Modifier.width(64.dp),
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (time.isNotEmpty()) scheme.onSurface else scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (index < rows.lastIndex) {
                    HorizontalDivider(color = palette.listCardEdge)
                }
            }
        }
    }
}

@Composable
private fun DuaSuggestsCard(onTryIt: () -> Unit) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    val scheme = MaterialTheme.colorScheme
    val labelTint = if (DuaGenAITheme.isDark) palette.accentText else palette.primaryInk
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = DuaHomeCardShape,
        color = palette.navTabFill,
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(spacing.s12),
        ) {
            Text(
                text = stringResource(R.string.dua_bar_make).toUpperCase(LocalLocale.current),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.4.sp,
                ),
                color = labelTint,
            )
            Text(
                text = stringResource(R.string.dua_home_suggests_body),
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                ),
                color = scheme.onSurface,
            )
            Surface(
                onClick = onTryIt,
                shape = TeamilyShapes.capsule,
                color = palette.bgSurface,
                border = BorderStroke(sizes.strokeThin, palette.listCardEdge),
                modifier = Modifier.heightIn(min = sizes.touchTarget),
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = spacing.s12),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.dua_home_try_it),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                        color = scheme.onSurface,
                    )
                }
            }
        }
    }
}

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
                items(visibleHomeFilters()) { entry ->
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
    onTogglePinConversation: (ConversationItem) -> Unit = {},
    onRequestDeleteConversation: (ConversationItem) -> Unit = {},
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
                    onTogglePinConversation = onTogglePinConversation,
                    onRequestDeleteConversation = onRequestDeleteConversation,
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
) {
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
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
            if (item.mine) {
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

/**
 * The floating bottom dock: a detached capsule (16dp side margin) on
 * `surfaceContainerLow` with a 1dp `outline` rim and no shadow, as in the
 * Dua Warm LabeledBottomBar. Draws every [HomeTab] except Discover while
 * [DuaFeatures.discoverTab] is false, so the default dock is Dua, Chats,
 * Agents and Space. The active tab sits in a `navTabFill` block with a 1dp
 * outline, every tab uses `onSurface`.
 *
 * Internal so the nav host can hand the SAME dock to the tab screens
 * (Agents, Discover when the flag is on, Memory, Artifacts) through their
 * `bottomBar` slot.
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
            // `selectableGroup()` makes the tabs that are showing one tab list
            // for TalkBack (the HTML preview's role="tablist"). Discover is
            // left out while the flag is off, so the list is four tabs.
            modifier = Modifier.padding(horizontal = spacing.sm, vertical = spacing.xs).selectableGroup(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HomeTab.entries.forEach { tab ->
                if (tab == HomeTab.Discover && !DuaFeatures.discoverTab) return@forEach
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
    /** Active filters, drawn as a small count badge on the filter button; 0 draws none. */
    filterCount: Int = 0,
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
            if (filterCount > 0) {
                androidx.compose.material3.BadgedBox(
                    badge = {
                        androidx.compose.material3.Badge(modifier = Modifier.testTag("filter_count_badge")) {
                            Text(text = filterCount.toString())
                        }
                    },
                ) {
                    DuaIconButton(onClick = onToggleFilter, contentDescription = filterCd, selected = filterOpen) {
                        Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(sizes.iconBase))
                    }
                }
            } else {
                DuaIconButton(onClick = onToggleFilter, contentDescription = filterCd, selected = filterOpen) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(sizes.iconBase))
                }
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
