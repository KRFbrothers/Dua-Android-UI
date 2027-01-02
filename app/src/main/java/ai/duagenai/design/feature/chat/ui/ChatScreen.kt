package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.common.DUA_AI_TITLE
import ai.duagenai.design.core.common.DuaFeatures
import ai.duagenai.design.core.common.isOfficialAgentThread
import ai.duagenai.design.core.common.shownChatTitle
import ai.duagenai.design.core.data.ChatChannel
import ai.duagenai.design.core.data.ChatDataSource
import ai.duagenai.design.core.data.ChatTranscriptStore
import ai.duagenai.design.core.data.ConversationsDataSource
import ai.duagenai.design.core.data.SpaceSavedEvent
import ai.duagenai.design.core.data.isOfficialAgentId
import ai.duagenai.design.core.designsystem.DuaAnimatedVisibility
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.LocalGlassSource
import ai.duagenai.design.core.designsystem.LocalReadingMode
import ai.duagenai.design.core.designsystem.readingModeMetrics
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.model.AgentItem
import ai.duagenai.design.core.model.EngineRuntime
import ai.duagenai.design.core.model.MemoryItem
import ai.duagenai.design.core.model.Message
import ai.duagenai.design.core.model.ReadingMode
import ai.duagenai.design.core.model.SavedMessage
import ai.duagenai.design.core.model.SkillItem
import ai.duagenai.design.core.network.LocalIsOnline
import ai.duagenai.design.core.ui.AgentChatHeaderPill
import ai.duagenai.design.core.ui.ChatBar
import ai.duagenai.design.core.ui.ComposerSheet
import ai.duagenai.design.core.ui.DuaChip
import ai.duagenai.design.core.ui.DuaEmptyState
import ai.duagenai.design.core.ui.FailureCategory
import ai.duagenai.design.core.ui.ListErrorState
import ai.duagenai.design.core.ui.ListLoadingState
import ai.duagenai.design.core.ui.LocalMainChatChrome
import ai.duagenai.design.core.ui.LocalOpenCanvas
import ai.duagenai.design.core.ui.LocalThreadAgent
import ai.duagenai.design.core.ui.classifyFailureMessage
import ai.duagenai.design.core.ui.failureCauseFor
import ai.duagenai.design.core.ui.rememberDictation
import ai.duagenai.design.core.ui.replyAsPlainText
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.launch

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
 *  ComposerSkillsSheet / ConnectorsDialog; Mic triggers speech dictation; the
 *  trailing action morphs between Voice Live, Send, and Stop while Agent's
 *  reply is pending (`agentTyping`).
 *
 *  HEADERS — the two pinned agents
 *  -------------------------------
 *  EVERY agent thread (built-in or made, see [isAgentChatId]) gets the agent
 *  header pill ([AgentChatHeaderPill]): back · avatar + name + badge · More.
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
private fun Message.toSaved(): SavedMessage =
    SavedMessage(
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

/**
 * Pixel distance (in dp) scrolled up from the bottom of the chat list before
 * showing the scroll-to-bottom jump button.
 */
internal val SCROLL_TO_BOTTOM_THRESHOLD = 120.dp

/**
 * Returns true when the chat list is scrolled far enough above the bottom to
 * warrant showing the scroll-to-bottom jump button.
 *
 * Uses pixel distance from the bottom of the last item to [visibleEndOffset]
 * (the viewport end above `afterContentPadding`), so scrolling up inside a long
 * single assistant turn reliably triggers the button while staying hidden when
 * already at or near the bottom.
 */
internal fun shouldShowScrollToBottom(
    totalItemsCount: Int,
    lastVisibleItemIndex: Int?,
    lastVisibleItemEndOffset: Int,
    visibleEndOffset: Int,
    canScrollForward: Boolean,
    thresholdPx: Int,
): Boolean {
    if (totalItemsCount <= 0 || lastVisibleItemIndex == null || !canScrollForward) {
        return false
    }
    if (lastVisibleItemIndex < totalItemsCount - 1) {
        return true
    }
    val distanceFromBottomPx = lastVisibleItemEndOffset - visibleEndOffset
    return distanceFromBottomPx >= thresholdPx.coerceAtLeast(1)
}

/** Allocation-light [LazyListLayoutInfo] adapter for [shouldShowScrollToBottom]. */
internal fun shouldShowScrollToBottom(
    layoutInfo: LazyListLayoutInfo,
    canScrollForward: Boolean,
    thresholdPx: Int,
): Boolean {
    val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull() ?: return false
    return shouldShowScrollToBottom(
        totalItemsCount = layoutInfo.totalItemsCount,
        lastVisibleItemIndex = lastVisible.index,
        lastVisibleItemEndOffset = lastVisible.offset + lastVisible.size,
        visibleEndOffset = layoutInfo.viewportEndOffset - layoutInfo.afterContentPadding,
        canScrollForward = canScrollForward,
        thresholdPx = thresholdPx,
    )
}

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
    /** Picks a per-chat [EngineRuntime] override, or null to inherit the agent's default. */
    onSelectEngineRuntime: (EngineRuntime?) -> Unit = {},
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
    /** The Quick Skills sheet, drawn while it is open; null hides the skills icon. */
    quickSkillsSheet: (@Composable (onDismiss: () -> Unit) -> Unit)? = null,
    highlightText: String? = null,
    /** Appearance > Reading Mode: chat body text size and vertical spacing. */
    readingMode: ReadingMode = ReadingMode.Default,
    /** Changes the saved Reading Mode from the agent-mode sheet; null hides that choice. */
    onSelectReadingMode: ((ReadingMode) -> Unit)? = null,
    onLoadTaskHistory: () -> Unit = {},
    onStartNewTask: (String) -> Unit = {},
    onStartPlan: (String) -> Unit = {},
    onCancelPlan: (String) -> Unit = {},
    onOpenTasks: (() -> Unit)? = null,
    /** Rule-based suggestions for an empty chat (`DuaFeatures.ruleSuggestions`); empty keeps the fixed starters. */
    ruleSuggestions: List<RuleSuggestion> = emptyList(),
    /** The owner's channel this chat belongs to: while it is empty, [ChannelWelcome] takes the starters' place. */
    welcomeChannel: ChatChannel? = null,
    /** Opens a canvas card under Dua AI's reply: the artifact in Space, or Memory. Null draws the cards without a tap. */
    onOpenSpaceSave: ((SpaceSavedEvent) -> Unit)? = null,
    /** Sends one of Dua AI's quick replies (Duet touch guide 8-9) as the user's next message. */
    onQuickReply: (String) -> Unit = {},
    /** Signed out: opens sign in, and the chat can be neither read from the server nor written to. */
    onSignIn: (() -> Unit)? = null,
    onRateFeedback: (SavedMessage, String) -> Unit = { _, _ -> },
    onRegenerateMessage: (SavedMessage) -> Unit = {},
    onSendVoiceNote: (
        localPath: String,
        fileName: String,
        bytes: ByteArray,
        transcribeFailedMsg: String,
    ) -> Unit = { _, _, _, _ -> },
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
    onEnhancePrompt: (
        draft: String,
        emptyMsg: String,
        failedMsg: String,
        appliedMsg: String,
        onApply: (String) -> Unit,
    ) -> Unit = { _, _, _, _, _ -> },
) {
    val chatId = uiState.chatId
    val isGroup = uiState.isGroup
    val chatTitle = shownChatTitle(uiState.chatTitle, isGroup)
    val isOfficialAgent = uiState.isOfficialAgent
    val messages = uiState.messages
    val streamingMessage = uiState.streamingMessage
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
    val isOnline = LocalIsOnline.current
    val lastMessage = uiState.messages.lastOrNull()
    val lastUserMessage = lastMessage?.takeIf { it.who == SavedMessage.USER }
    val isInterruptedReply = showError && lastMessage?.who == SavedMessage.AGENT
    val retryOnBubble = showError && retryText.isNotEmpty() && lastUserMessage != null
    val showErrorBanner = showError
    val errorCause =
        if (showError) {
            val classified = classifyFailureMessage(errorText, retryable = retryText.isNotEmpty())
            if (!isOnline &&
                classified.category != FailureCategory.Auth &&
                classified.category != FailureCategory.SessionLimit
            ) {
                failureCauseFor(
                    category = FailureCategory.Offline,
                    detail = classified.detail,
                    retryable = classified.retryable,
                )
            } else {
                classified
            }
        } else {
            null
        }
    val editablePrompt =
        retryText.ifEmpty {
            uiState.messages
                .lastOrNull { it.who == SavedMessage.USER }
                ?.text
                .orEmpty()
        }
    val reconnectLabel =
        if (errorCause?.category == FailureCategory.Auth) {
            stringResource(
                if (onSignIn != null) R.string.action_sign_in else R.string.chat_reconnect_tool,
            )
        } else {
            null
        }
    val onReconnectAction: (() -> Unit)? =
        if (errorCause?.category == FailureCategory.Auth) {
            if (onSignIn != null) {
                onSignIn
            } else {
                {
                    onLoadConnectors()
                    sheet = ComposerSheet.Mcp
                }
            }
        } else {
            null
        }
    val mainChat = LocalMainChatChrome.current
    val threadAgent = LocalThreadAgent.current
    // The main screen has its own stand-in while signed out.
    val signedOut = onSignIn != null && mainChat == null
    // Today's work rests under today's heading: above the first message of today, or at the end before there is one.
    val dayStarts =
        remember(messages, mainChat != null) {
            chatDayStarts(messages, System.currentTimeMillis())
                // A chat that is all from today needs no heading; the main chat has today's work under it.
                .takeIf { starts -> mainChat != null || starts.values.any { it != ChatDay.Today } }
                .orEmpty()
        }
    val hasTodayWork = mainChat != null && (ruleSuggestions.isNotEmpty() || mainChat.workFailed)
    val todayWorkAtEnd =
        hasTodayWork && messages.isNotEmpty() && streamingMessage == null && ChatDay.Today !in dayStarts.values
    val skills = enabledSkillIds
    val toggleSkill = onToggleSkill

    val spacing = LocalDuaGenAISpacing.current
    val colors = DuaGenAITheme.colors
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val scrollToBottomThresholdPx =
        remember(density) {
            with(density) { SCROLL_TO_BOTTOM_THRESHOLD.roundToPx() }
        }
    // On the main screen a scroll up to older messages folds the dock into one circle beside the composer
    // (owner decision 28 Dec 2026). A tap on the circle, or the end of the chat, brings the dock back.
    var dockFolded by remember { mutableStateOf(false) }
    val foldDockOnScroll =
        remember(listState, scrollToBottomThresholdPx) {
            object : NestedScrollConnection {
                override fun onPostScroll(
                    consumed: Offset,
                    available: Offset,
                    source: NestedScrollSource,
                ): Offset {
                    // Only away from the end, so the room the dock gives up cannot itself reach the end.
                    val awayFromEnd =
                        consumed.y > 0f &&
                            shouldShowScrollToBottom(
                                layoutInfo = listState.layoutInfo,
                                canScrollForward = listState.canScrollForward,
                                thresholdPx = scrollToBottomThresholdPx,
                            )
                    if (awayFromEnd) dockFolded = true
                    return Offset.Zero
                }
            }
        }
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
    val enhanceEmptyMsg = stringResource(R.string.chat_enhance_empty)
    val enhanceFailedMsg = stringResource(R.string.chat_enhance_failed)
    val enhanceAppliedMsg = stringResource(R.string.chat_enhance_applied)
    val copyMessagesText: (List<SavedMessage>) -> Unit = { list ->
        val plain =
            list
                .joinToString("\n\n") {
                    // What the user typed stays as typed.
                    if (it.who == SavedMessage.AGENT) replyAsPlainText(it.text) else it.text
                }.trim()
        if (plain.isNotEmpty()) {
            context
                .getSystemService(android.content.ClipboardManager::class.java)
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
    val matchingIndices =
        remember(messages, searchNeedle) {
            if (searchNeedle.isEmpty()) {
                emptyList()
            } else {
                messages.indices.filter { messages[it].text.contains(searchNeedle, ignoreCase = true) }
            }
        }
    val focusedMatchIndex =
        matchingIndices.getOrNull(
            activeMatchPos.coerceIn(0, (matchingIndices.size - 1).coerceAtLeast(0)),
        )
    val comingSoon = stringResource(R.string.composer_coming_soon)
    val showComingSoon: () -> Unit = { onShowSnackbar(comingSoon) }
    val voiceNote = rememberChatVoiceNoteController(onShowSnackbar = onShowSnackbar)
    val voiceNoteSendEnabled = !uiState.isStreaming && !uiState.voiceNoteUploading
    val agentModeOptions = chatAgentModeOptions()
    val agentsById = remember(mentionAgents) { mentionAgents.associateBy { it.id } }
    val thinkingLevelOptions = chatThinkingLevelOptions()
    val attachments =
        rememberChatAttachmentLaunchers(
            onAddAttachment = onAddAttachment,
            onShowSnackbar = onShowSnackbar,
        )

    val dictateUnavailable = stringResource(R.string.voice_dictate_unavailable)
    val handleDictate =
        rememberDictation(
            onSpoken = { spoken ->
                val existing = draftState.text.toString()
                val merged = if (existing.isBlank()) spoken else "$existing $spoken"
                draftState.edit { replace(0, length, merged) }
            },
            onUnavailable = { onShowSnackbar(dictateUnavailable) },
        )

    // Not under yesterday's last reply, which today's work follows, nor while messages are being picked.
    val showFollowUps = uiState.offersFollowUps() && !todayWorkAtEnd && selectedIndices.isEmpty()
    // The list is the conversation plus any active streaming draft, pending approvals, plan cards,
    // error, and active typing/progress row.
    val rows =
        messages.size +
            (if (streamingMessage != null) 1 else 0) +
            pendingApprovals.size +
            uiState.pendingMemoryFacts.size +
            uiState.planCards.size +
            (if (uiState.spaceSaves.isNotEmpty()) 1 else 0) +
            (if (uiState.replySuggestions.isNotEmpty() && !agentTyping) 1 else 0) +
            (if (showFollowUps) 1 else 0) +
            (if (uiState.agentSuggestion != null && !agentTyping) 1 else 0) +
            (if (showErrorBanner) 1 else 0) +
            (if (todayWorkAtEnd) 1 else 0) +
            (if (agentTyping) 1 else 0)

    // Keep the newest message in view, but only while the reader is already at
    // the bottom. Keyed on the row count so it fires when a message is added
    // (and when the typing row or the error bubble appears), and on the end of a
    // reply, where the chips can take the typing row's place and leave the count
    // the same. A person who
    // scrolled up stays there until they send, retry, regenerate, create a task, or tap the
    // scroll-down button.
    var followBottom by remember(chatId) { mutableStateOf(true) }
    val currentOnRateFeedback by rememberUpdatedState(onRateFeedback)
    val currentOnRegenerateMessage by rememberUpdatedState(onRegenerateMessage)
    val currentCopyMessagesText by rememberUpdatedState(copyMessagesText)
    val currentOnResolveAudioSource by rememberUpdatedState(onResolveAudioSource)
    val currentOnTranscribeVoiceNote by rememberUpdatedState(onTranscribeVoiceNote)
    val currentRetry by rememberUpdatedState(retry)
    val rowActions =
        remember(chatId, voiceNote) {
            ChatMessageRowActions(
                onToggleSelected = { index ->
                    selectedIndices = if (index in selectedIndices) selectedIndices - index else selectedIndices + index
                },
                onOpenActions = { msg -> actionMessage = msg },
                onRateFeedback = { msg, rating -> currentOnRateFeedback(msg, rating) },
                onRegenerate = { msg ->
                    followBottom = true
                    currentOnRegenerateMessage(msg)
                },
                onCopyMessage = { msg -> currentCopyMessagesText(listOf(msg)) },
                onToggleAudio = { path -> voiceNote.toggleAudio(path, currentOnResolveAudioSource) },
                onTranscribeAudio = { path ->
                    currentOnTranscribeVoiceNote(path, voiceNote.voiceTranscribeFailedMsg)
                },
                onRetry = {
                    followBottom = true
                    currentRetry()
                },
            )
        }
    val duaName = stringResource(R.string.chat_writer_dua)
    val writerName: (SavedMessage) -> String = { msg ->
        val name = otherAgentId(msg)?.let { agentsById[it]?.name ?: msg.agentName }
        name?.takeIf { it.isNotBlank() } ?: duaName
    }
    val hasHeader: (SavedMessage, SavedMessage?) -> Boolean = { msg, previous ->
        showsWriter(
            message = msg,
            previous = previous,
            ownAgentId = threadAgent?.id,
            isGroup = isGroup,
            isMainChat = mainChat != null,
        )
    }
    val todayWork: @Composable () -> Unit = {
        TodayWork(
            work = ruleSuggestions,
            enabled = !agentTyping,
            onPick = { prompt ->
                followBottom = true
                onQuickReply(prompt)
            },
            onOpenTasks = onOpenTasks,
            onRetryLoad = { mainChat?.onRetryWork?.invoke() },
        )
    }
    LaunchedEffect(listState) {
        listState.interactionSource.interactions.collect {
            if (it is DragInteraction.Start) followBottom = false
        }
    }
    LaunchedEffect(listState) {
        snapshotFlow { !listState.isScrollInProgress && !listState.canScrollForward }
            .collect { atBottom ->
                if (atBottom) {
                    followBottom = true
                    dockFolded = false
                }
            }
    }
    // A new plan shows at the end of the thread, even when it was made from an older reply.
    val planning = uiState.planCards.any { it.phase == PlanCardPhase.Planning }
    LaunchedEffect(planning) { if (planning) followBottom = true }
    // A chat opens on its end: the first frame with messages is already drawn there. A scroll could only start
    // after the oldest messages were on the screen.
    var openedAtEnd by remember(chatId) { mutableStateOf(false) }
    if (!openedAtEnd && messages.isNotEmpty() && followBottom && highlightText.isNullOrBlank()) {
        SideEffect { listState.requestScrollToItem(rows - 1, SCROLL_TO_END_PX.toInt()) }
    }
    // A plan card also grows in place, when its steps arrive.
    LaunchedEffect(rows, errorText, agentTyping, uiState.replySuggestions, uiState.agentSuggestion, uiState.planCards) {
        if (rows > 0 && followBottom && highlightText.isNullOrBlank()) {
            if (openedAtEnd) listState.animateScrollToItem(rows - 1)
            listState.scrollBy(SCROLL_TO_END_PX)
            if (messages.isNotEmpty()) openedAtEnd = true
        }
    }
    LaunchedEffect(focusedMatchIndex, messages.size) {
        if (focusedMatchIndex != null && focusedMatchIndex in messages.indices) {
            followBottom = false
            listState.animateScrollToItem(focusedMatchIndex)
        }
    }
    // A streaming reply grows without adding a row.
    LaunchedEffect(
        streamingMessage?.text,
        streamingMessage?.thinking,
        messages.lastOrNull()?.text,
        liveThinking,
        progressStatus,
    ) {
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
    val openCanvas: ((String) -> Unit)? =
        remember(onOpenSpaceSave) {
            onOpenSpaceSave?.let { open ->
                { id: String -> open(SpaceSavedEvent(SpaceSavedEvent.Target.Artifact, id, "", "")) }
            }
        }
    CompositionLocalProvider(
        LocalOpenCanvas provides openCanvas,
        LocalReadingMode provides readingMode,
    ) {
        Scaffold(
            modifier =
                modifier
                    .nestedScroll(scrollBehavior.nestedScrollConnection)
                    .background(canvas),
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                // Every thread (Dua AI, agents, people, groups) uses the same
                // ChatTopBar: Back, the name in a glass pill, More. Only the name changes. The
                // band is a soft fade, so a message dims as it passes behind the glass.
                CompositionLocalProvider(LocalGlassSource provides glassSource) {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .chatBarScrim(
                                    canvas = canvas,
                                    // The search row's bare text reaches the band's edge, so it stays on solid colour.
                                    fadeInside =
                                        if (searchOpen) {
                                            0.dp
                                        } else {
                                            LocalDuaGenAISizes.current.touchTarget +
                                                spacing.lg
                                        },
                                    fadeOutside = spacing.md,
                                    solidTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding(),
                                ).testTag("chat_top_bar"),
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
                                onOpenWorkspace = onOpenWorkspace.takeIf { onOpenAgentProfile != null && !signedOut },
                                // Dua's name carries its check, in its own thread and in a chat with no name yet.
                                verified =
                                    (onOpenAgentProfile != null && isOfficialAgentThread(chatId)) ||
                                        (isOfficialAgent && !isGroup && chatTitle == DUA_AI_TITLE),
                                duaFace = !isGroup && (isOfficialAgent || isOfficialAgentThread(chatId)),
                                onToggleSearch =
                                    if (signedOut) {
                                        null
                                    } else {
                                        {
                                            searchOpen = !searchOpen
                                            if (!searchOpen) inChatQuery = ""
                                        }
                                    },
                                onOpenTaskHistory =
                                    if (isOfficialAgent && !signedOut) {
                                        {
                                            taskHistoryOpen = true
                                            onLoadTaskHistory()
                                        }
                                    } else {
                                        null
                                    },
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
                                        activeMatchPos =
                                            if (activeMatchPos <= 0) matchingIndices.lastIndex else activeMatchPos - 1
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
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .chatBarScrim(
                                    canvas = canvas,
                                    fadeInside = LocalDuaGenAISizes.current.touchTarget + spacing.lg,
                                    fadeOutside = spacing.md,
                                    atBottom = true,
                                ).testTag("chat_bottom_bar")
                                .windowInsetsPadding(
                                    WindowInsets.navigationBars.union(WindowInsets.ime),
                                ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        val isAgentChat = onOpenAgentProfile != null
                        val mentionPickerEverywhere = DuaFeatures.mentionPickerEverywhere
                        val showMentionSuggestions by remember(
                            draftState,
                            isOfficialAgent,
                            isAgentChat,
                            isGroup,
                            mentionPickerEverywhere,
                        ) {
                            derivedStateOf {
                                shouldShowMentionSuggestions(
                                    isOfficialAgent = isOfficialAgent,
                                    isAgentChat = isAgentChat,
                                    isGroup = isGroup,
                                    mentionPickerEverywhere = mentionPickerEverywhere,
                                    draft = draftState.text,
                                )
                            }
                        }
                        if (showMentionSuggestions) {
                            MentionSuggestions(
                                agents = mentionAgents,
                                draftState = draftState,
                            )
                        }
                        if (voiceNote.recordingVoiceNote || voiceNote.pendingVoiceNote != null ||
                            uiState.voiceNoteUploading
                        ) {
                            VoiceNoteRecorderBar(
                                seconds = voiceNote.recordingSeconds,
                                uploading = uiState.voiceNoteUploading,
                                sendEnabled = voiceNoteSendEnabled,
                                readyToSend = voiceNote.pendingVoiceNote != null && !voiceNote.recordingVoiceNote,
                                onCancel = voiceNote.cancelRecording,
                                onSend = {
                                    voiceNote.stopAndSend(uiState.isStreaming || uiState.voiceNoteUploading) {
                                        file,
                                        bytes,
                                        ->
                                        followBottom = true
                                        onSendVoiceNote(
                                            file.absolutePath,
                                            file.name,
                                            bytes,
                                            voiceNote.voiceTranscribeFailedMsg,
                                        )
                                    }
                                },
                            )
                        }
                        if (uiState.attachedMemories.isNotEmpty()) {
                            Row(
                                modifier =
                                    Modifier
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
                        val ime = WindowInsets.ime
                        val keyboardOpen by remember(ime, density) { derivedStateOf { ime.getBottom(density) > 0 } }
                        val showFoldedDock = mainChat != null && dockFolded && !keyboardOpen
                        val composerBottom =
                            when {
                                mainChat == null -> spacing.smd

                                // Where the dock's own lower edge was.
                                showFoldedDock -> spacing.s12

                                else -> spacing.xs
                            }
                        Row(
                            modifier = Modifier.solidBelowComposer(canvas, bottom = composerBottom, ease = spacing.lg),
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            DuaAnimatedVisibility(visible = showFoldedDock) {
                                Box(Modifier.padding(start = spacing.gutter, bottom = composerBottom)) {
                                    mainChat?.foldedDock?.invoke { dockFolded = false }
                                }
                            }
                            ChatBar(
                                state = draftState,
                                hasMessages = messages.isNotEmpty(),
                                enabled = !signedOut,
                                placeholder =
                                    when {
                                        signedOut -> {
                                            stringResource(R.string.main_chat_composer_signed_out)
                                        }

                                        threadAgent != null && messages.isEmpty() && !agentTyping -> {
                                            stringResource(R.string.chat_placeholder_agent, threadAgent.name)
                                        }

                                        else -> {
                                            ""
                                        }
                                    },
                                onSend = {
                                    followBottom = true
                                    send()
                                },
                                onAttachClick = { sheet = ComposerSheet.Plus },
                                onDictateClick = handleDictate,
                                onVoiceMessageClick = onOpenVoiceLive,
                                sending = agentTyping,
                                onStop = { stop() },
                                contextChips = contextChips,
                                attachmentThumbnails = uiState.attachmentThumbnails,
                                onDismissChip = onRemoveContextChip,
                                // Skills belong to agent threads (Dua AI or a made agent).
                                onSkillsClick =
                                    if (
                                        quickSkillsSheet != null &&
                                        (isOfficialAgent || onOpenAgentProfile != null)
                                    ) {
                                        { sheet = ComposerSheet.QuickSkills }
                                    } else {
                                        null
                                    },
                                // Dua AI picks Auto / Instant / Agentic (sent as
                                // `agentMode`); other threads have no feature behind it
                                // yet and say so on tap (owner's choice).
                                onAgentModeClick =
                                    if (isOfficialAgent) {
                                        { sheet = ComposerSheet.AgentMode }
                                    } else {
                                        showComingSoon
                                    },
                                agentModeLabel =
                                    agentModeOptions
                                        .firstOrNull { it.id == uiState.selectedMode }
                                        ?.label,
                                onEnhanceClick =
                                    if (isOfficialAgent) {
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
                                    } else {
                                        null
                                    },
                                enhancingPrompt = uiState.enhancingPrompt,
                                modifier = Modifier.weight(1f).padding(top = spacing.xs, bottom = composerBottom),
                            )
                        }
                        // The main screen keeps the dock under its composer; it hides itself for the keyboard.
                        if (mainChat != null) {
                            DuaAnimatedVisibility(visible = !dockFolded) { mainChat.dock() }
                        }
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
                modifier =
                    Modifier
                        .padding(
                            start = inner.calculateStartPadding(layoutDirection),
                            end = inner.calculateEndPadding(layoutDirection),
                        ).fillMaxSize()
                        .nestedScroll(foldDockOnScroll),
            ) {
                LazyColumn(
                    state = listState,
                    cacheWindow = cacheWindow,
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .hazeSource(glassSource)
                            .testTag("chat_list"),
                    // The screen gutter, so avatars and bubbles line up with the
                    // top bar and the composer.
                    contentPadding =
                        PaddingValues(
                            start = spacing.gutter,
                            end = spacing.gutter,
                            top = inner.calculateTopPadding() + spacing.md,
                            bottom = inner.calculateBottomPadding() + spacing.md,
                        ),
                    // The newest part of a chat rests on the composer, near the thumb, even when it is short.
                    verticalArrangement =
                        Arrangement.spacedBy(readingModeMetrics(readingMode).messageGap, Alignment.Bottom),
                ) {
                    if (messages.isEmpty() && streamingMessage == null && pendingApprovals.isEmpty() &&
                        uiState.planCards.isEmpty() &&
                        !agentTyping
                    ) {
                        // An honest empty thread: no scripted opener, first messages that send on a tap.
                        // A saved thread offers them only once its messages were really looked up.
                        item(key = "chat_empty") {
                            when {
                                signedOut -> {
                                    DuaEmptyState(
                                        title = stringResource(R.string.chat_signed_out_title),
                                        body = stringResource(R.string.chat_signed_out_body),
                                        actionLabel = stringResource(R.string.main_chat_sign_in),
                                        onAction = { onSignIn?.invoke() },
                                        actionTestTag = "chat_sign_in",
                                        bodyStyle = DuaGenAITextStyles.chatReply,
                                        modifier = Modifier.fillParentMaxHeight(),
                                    )
                                }

                                uiState.isLoadingHistory -> {
                                    ListLoadingState(
                                        contentDescription = stringResource(R.string.chat_history_loading),
                                        modifier = Modifier.fillMaxWidth(),
                                        testTag = "chat_history_loading",
                                        asMessages = true,
                                    )
                                }

                                uiState.historyLoadFailed -> {
                                    ListErrorState(
                                        message = stringResource(R.string.chat_history_load_failed),
                                        onRetry = onRetryHistory,
                                        retryContentDescription = stringResource(R.string.chat_history_retry_cd),
                                        signInContentDescription = stringResource(R.string.action_sign_in),
                                        modifier = Modifier.fillParentMaxHeight().fillMaxWidth(),
                                        testTag = "chat_history_error",
                                    )
                                }

                                welcomeChannel != null -> {
                                    ChannelWelcome(
                                        channel = welcomeChannel,
                                        onPick = { prompt ->
                                            followBottom = true
                                            onQuickReply(prompt)
                                        },
                                    )
                                }

                                hasTodayWork && ruleSuggestions.isNotEmpty() -> {
                                    Column(verticalArrangement = Arrangement.spacedBy(spacing.lg)) {
                                        ChatDayHeading(ChatDay.Today)
                                        todayWork()
                                    }
                                }

                                else -> {
                                    Column(verticalArrangement = Arrangement.spacedBy(spacing.lg)) {
                                        if (hasTodayWork) todayWork()
                                        ChatStarters(
                                            suggestions = ruleSuggestions,
                                            onPick = { prompt ->
                                                followBottom = true
                                                onQuickReply(prompt)
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                    itemsIndexed(messages, key = { _, m -> m.localId }) { index, msg ->
                        // With today's work under it, yesterday's last reply is an older one.
                        val isLatest = streamingMessage == null && index == messages.lastIndex && !todayWorkAtEnd
                        val msgId = msg.serverId
                        val audioPath = msg.audioPath
                        val row: @Composable () -> Unit = {
                            ChatMessageRow(
                                msg = msg,
                                state =
                                    ChatMessageRowState(
                                        index = index,
                                        isLatest = isLatest,
                                        isStreamingLatest = isLatest && uiState.isStreaming,
                                        isSearchMatch = index == focusedMatchIndex,
                                        selectionActive = selectedIndices.isNotEmpty(),
                                        isSelected = index in selectedIndices,
                                        showHeader = hasHeader(msg, messages.getOrNull(index - 1)),
                                        senderTitle = writerName(msg),
                                        senderAvatar = agentsById[msg.agentId]?.avatar,
                                        senderVerified = otherAgentId(msg) == null,
                                        showRetry = retryOnBubble && msg === lastUserMessage,
                                        failureCategory =
                                            if (retryOnBubble && msg === lastUserMessage) {
                                                errorCause?.category
                                            } else {
                                                null
                                            },
                                        feedbackRating = msgId?.let { uiState.feedbackRatings[it] },
                                        feedbackBusy = msgId != null && msgId in uiState.feedbackBusyIds,
                                        isPlayingAudio = audioPath != null && voiceNote.playingAudioPath == audioPath,
                                        audioTranscript = audioPath?.let { uiState.audioTranscripts[it] },
                                        transcribingAudio =
                                            audioPath != null && audioPath in uiState.transcribingAudioPaths,
                                    ),
                                actions = rowActions,
                            )
                        }
                        val day = dayStarts[index]
                        // One item per message, so an index in the list is still a message's index.
                        Column(verticalArrangement = Arrangement.spacedBy(spacing.lg)) {
                            if (day != null) ChatDayHeading(day)
                            if (day == ChatDay.Today && hasTodayWork) todayWork()
                            Box(Modifier.padding(horizontal = spacing.xs)) { row() }
                        }
                    }
                    if (todayWorkAtEnd) {
                        item(key = "today_work") {
                            Column(verticalArrangement = Arrangement.spacedBy(spacing.lg)) {
                                ChatDayHeading(ChatDay.Today)
                                todayWork()
                            }
                        }
                    }
                    if (streamingMessage != null) {
                        item(
                            key = "streaming_${streamingMessage.localId}",
                            contentType = "streaming_message",
                        ) {
                            Box(Modifier.padding(horizontal = spacing.xs)) {
                                ChatMessageRow(
                                    msg = streamingMessage,
                                    state =
                                        ChatMessageRowState(
                                            index = messages.size,
                                            isLatest = true,
                                            isStreamingLatest = uiState.isStreaming,
                                            isSearchMatch = false,
                                            selectionActive = selectedIndices.isNotEmpty(),
                                            isSelected = false,
                                            showHeader = hasHeader(streamingMessage, messages.lastOrNull()),
                                            senderTitle = writerName(streamingMessage),
                                            senderAvatar = agentsById[streamingMessage.agentId]?.avatar,
                                            senderVerified = otherAgentId(streamingMessage) == null,
                                            showRetry = false,
                                            feedbackRating = null,
                                            feedbackBusy = false,
                                            isPlayingAudio = false,
                                            audioTranscript = null,
                                            transcribingAudio = false,
                                        ),
                                    actions = rowActions,
                                )
                            }
                        }
                    }
                    chatTrailingItems(
                        uiState = uiState,
                        chatTitle = chatTitle,
                        draftState = draftState,
                        showErrorBanner = showErrorBanner,
                        showFollowUps = showFollowUps,
                        onApproveAction = onApproveAction,
                        onRejectAction = onRejectAction,
                        onSaveMemoryFact = onSaveMemoryFact,
                        onDismissMemoryFact = onDismissMemoryFact,
                        onStartPlan = onStartPlan,
                        onCancelPlan = onCancelPlan,
                        onOpenSpaceSave = onOpenSpaceSave,
                        onQuickReply = { reply ->
                            followBottom = true
                            onQuickReply(reply)
                        },
                        onRetry = {
                            followBottom = true
                            retry()
                        },
                        errorCause = errorCause,
                        isInterruptedReply = isInterruptedReply,
                        onEditPrompt =
                            if (editablePrompt.isNotBlank()) {
                                {
                                    draftState.edit { replace(0, length, editablePrompt) }
                                }
                            } else {
                                null
                            },
                        reconnectLabel = reconnectLabel,
                        onReconnect = onReconnectAction,
                    )
                }
                // Teamily's round "scroll to bottom" button. Shows once the reader
                // has scrolled up past SCROLL_TO_BOTTOM_THRESHOLD from the bottom of
                // the last item (including inside a single long assistant turn), and
                // stays hidden when at or near the bottom so it never covers bottom
                // controls.
                val showScrollDown by remember(listState, scrollToBottomThresholdPx) {
                    derivedStateOf {
                        shouldShowScrollToBottom(
                            layoutInfo = listState.layoutInfo,
                            canScrollForward = listState.canScrollForward,
                            thresholdPx = scrollToBottomThresholdPx,
                        )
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
                        modifier =
                            Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = spacing.gutter, bottom = inner.calculateBottomPadding() + spacing.smd),
                    )
                }
            }
        }
    }

    ChatComposerSheetsHost(
        sheet = sheet,
        onSheetChange = { sheet = it },
        uiState = uiState,
        draftState = draftState,
        agentModeOptions = agentModeOptions,
        thinkingLevelOptions = thinkingLevelOptions,
        enabledSkillIds = skills,
        onToggleSkill = toggleSkill,
        dynamicSkills = dynamicSkills,
        quickSkillsSheet = quickSkillsSheet,
        attachments = attachments,
        onOpenCreate = onOpenCreate,
        onOpenVoiceLive = onOpenVoiceLive,
        onStartVoiceNote = voiceNote.startRecording,
        onOpenAgentCatalog = onOpenAgentCatalog,
        onOpenAutomations = onOpenAutomations,
        onLoadConnectors = onLoadConnectors,
        onAddContextChip = onAddContextChip,
        onOpenAttachMemory = {
            onLoadAvailableMemories()
            attachMemoryOpen = true
        },
        onSelectMode = onSelectMode,
        onSelectThinkingLevel = onSelectThinkingLevel,
        onSelectEngineRuntime = onSelectEngineRuntime,
        onShowComingSoon = showComingSoon,
        readingMode = readingMode,
        onSelectReadingMode = onSelectReadingMode,
        onSignIn = onSignIn,
    )

    ChatThreadSheetsHost(
        uiState = uiState,
        taskHistoryOpen = taskHistoryOpen,
        onDismissTaskHistory = { taskHistoryOpen = false },
        actionMessage = actionMessage,
        onDismissActionMessage = { actionMessage = null },
        pinnedSheetOpen = pinnedSheetOpen,
        onDismissPinnedSheet = { pinnedSheetOpen = false },
        forwardMessagesPending = forwardMessagesPending,
        onDismissForwardMessages = { forwardMessagesPending = null },
        attachMemoryOpen = attachMemoryOpen,
        onDismissAttachMemory = { attachMemoryOpen = false },
        onStartNewTask = onStartNewTask,
        onOpenTasks = onOpenTasks,
        onCopyMessages = copyMessagesText,
        onTogglePinMessage = onTogglePinMessage,
        onRateFeedback = onRateFeedback,
        onSaveMessagesToSpace = onSaveMessagesToSpace,
        onSaveMessageToMemory = onSaveMessageToMemory,
        onOpenForwardPicker = openForwardPicker,
        onSelectMessageIndex = { selectedIndices = setOf(it) },
        onDeleteMessage = onDeleteMessage,
        onJumpToMessageIndex = { idx -> attachmentScope.launch { listState.animateScrollToItem(idx) } },
        onForwardMessages = onForwardMessages,
        onAttachMemory = onAttachMemory,
        onDetachMemory = onDetachMemory,
    )
}

/** The agent that wrote [message]; null for Dua, and for a reply whose agent the server did not say. */
private fun otherAgentId(message: SavedMessage): String? =
    message.agentId?.takeUnless { it.isBlank() || isOfficialAgentId(it) }

/**
 * Whether a reply shows its writer's face and name, once per run of the same writer's replies (owner decision
 * 30 Dec 2026): always in a group, else only when it is not [ownAgentId], the agent this chat belongs to. In a Dua
 * chat ([ownAgentId] null) Dua is named only right after another agent; on the main chat never.
 */
internal fun showsWriter(
    message: SavedMessage,
    previous: SavedMessage?,
    ownAgentId: String?,
    isGroup: Boolean,
    isMainChat: Boolean = false,
): Boolean {
    val writer = otherAgentId(message)
    val afterReply = previous?.who == SavedMessage.AGENT
    return when {
        message.who != SavedMessage.AGENT -> false
        afterReply && previous != null && otherAgentId(previous) == writer -> false
        isGroup -> true
        writer == null -> afterReply && ownAgentId == null && !isMainChat
        else -> writer != ownAgentId
    }
}
