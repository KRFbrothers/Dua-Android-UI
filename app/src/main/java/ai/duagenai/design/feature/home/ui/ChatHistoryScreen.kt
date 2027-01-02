@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package ai.duagenai.design.feature.home.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.common.LocalFailedChatIds
import ai.duagenai.design.core.common.chatPreviewText
import ai.duagenai.design.core.common.formatChatTime
import ai.duagenai.design.core.common.shownChatTitle
import ai.duagenai.design.core.data.ConversationsUiState
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.MaxContentWidth
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.model.AgentItem
import ai.duagenai.design.core.model.ConversationItem
import ai.duagenai.design.core.ui.AgentAvatar
import ai.duagenai.design.core.ui.DuaIconButton
import ai.duagenai.design.core.ui.DuaIcons
import ai.duagenai.design.core.ui.fadeUnderTopRow
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay

/** Chat history: collects the same [HomeViewModel] as Agents chats, so a pin, a new name or a delete shows on both. */
@Composable
internal fun ChatHistoryRoute(
    viewModel: HomeViewModel,
    signedOut: Boolean,
    onBack: () -> Unit,
    onOpenChat: (chatId: String, title: String) -> Unit,
    onNewChat: () -> Unit,
    onSignIn: () -> Unit,
    onConversationDeleted: (String) -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val pinFailedMsg = stringResource(R.string.home_chat_pin_failed)
    val deleteFailedMsg = stringResource(R.string.home_chat_delete_failed)
    val renameFailedMsg = stringResource(R.string.home_chat_rename_failed)
    LaunchedEffect(viewModel) {
        viewModel.events.collect { message -> snackbarHostState.showSnackbar(message) }
    }
    ChatHistoryScreen(
        conversationsState = uiState.conversationsState,
        agents = uiState.agents,
        signedOut = signedOut,
        onBack = onBack,
        onOpenChat = onOpenChat,
        onNewChat = onNewChat,
        onRetry = viewModel::retry,
        onSignIn = onSignIn,
        isRefreshing = uiState.isRefreshing,
        onRefresh = viewModel::refresh,
        onSearchServer = viewModel::searchServer,
        onTogglePin = { item -> viewModel.togglePin(item, pinFailedMsg) },
        onDelete = { item -> viewModel.deleteConversation(item, deleteFailedMsg) { onConversationDeleted(item.id) } },
        onRename = { item, title -> viewModel.renameConversation(item, title, renameFailedMsg) },
        snackbarHostState = snackbarHostState,
    )
}

/**
 * Every chat with the owner's agents (owner decision 31 Dec 2026): pinned ones first, then by date. It opens from the
 * History circle on Agents chats, which shows one chat for each agent. Dua's own chats are not in it.
 */
@Composable
internal fun ChatHistoryScreen(
    conversationsState: ConversationsUiState,
    modifier: Modifier = Modifier,
    agents: List<AgentItem> = emptyList(),
    signedOut: Boolean = false,
    onBack: () -> Unit = {},
    onOpenChat: (chatId: String, title: String) -> Unit = { _, _ -> },
    /** The New chat button, and "Choose an agent" while there is no chat: the owner picks an agent next. */
    onNewChat: () -> Unit = {},
    onRetry: () -> Unit = {},
    onSignIn: () -> Unit = {},
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    /** Matches from the server, for chats older than the loaded ones. */
    onSearchServer: suspend (String) -> List<ConversationItem> = { emptyList() },
    onTogglePin: (ConversationItem) -> Unit = {},
    onDelete: (ConversationItem) -> Unit = {},
    onRename: (ConversationItem, String) -> Unit = { _, _ -> },
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    val spacing = LocalDuaGenAISpacing.current
    val canvas = teamilyPalette().bgCanvas
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(HomeFilter.All) }
    var pendingDeleteId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingRenameId by rememberSaveable { mutableStateOf<String?>(null) }
    var serverMatches by remember { mutableStateOf(emptyList<ConversationItem>()) }
    val searchServer by rememberUpdatedState(onSearchServer)
    LaunchedEffect(query) {
        serverMatches = emptyList()
        if (query.isNotBlank()) {
            delay(SEARCH_DEBOUNCE_MS)
            serverMatches = searchServer(query.trim())
        }
    }
    val loaded = (conversationsState as? ConversationsUiState.Loaded)?.conversations.orEmpty()
    val pool = remember(loaded, serverMatches) { (loaded + serverMatches).distinctBy { it.id } }
    val chats = remember(pool, query, filter, agents) { historyChats(pool, query, filter, agents) }
    val agentsById = remember(agents) { agents.associateBy { it.id } }
    val ready = !signedOut && conversationsState is ConversationsUiState.Loaded
    val hasChats = ready && historyChats(loaded, "", HomeFilter.All, agents).isNotEmpty()
    val closeSearch = {
        searching = false
        query = ""
    }
    BackHandler(enabled = searching, onBack = closeSearch)

    Box(modifier.fillMaxSize().background(canvas).statusBarsPadding(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = MaxContentWidth).fillMaxWidth().fillMaxHeight()) {
            ChatListTopBar(
                title = stringResource(R.string.chat_history_title),
                searching = searching,
                query = query,
                onQueryChange = { query = it },
                onOpenSearch = { searching = true },
                onCloseSearch = closeSearch,
                leading = { HistoryBackCircle(onBack) },
            )
            if (hasChats && !searching) HistoryFilterRow(filter = filter, onFilterChange = { filter = it })
            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = onRefresh,
                modifier = Modifier.weight(1f).fillMaxWidth().fadeUnderTopRow(canvas),
            ) {
                when {
                    !ready -> {
                        ChatListStatus(
                            conversationsState,
                            signedOut = signedOut,
                            onRetry = onRetry,
                            onSignIn = onSignIn,
                        )
                    }

                    !hasChats && query.isBlank() -> {
                        CenteredMessage(
                            title = stringResource(R.string.chat_history_empty_title),
                            body = stringResource(R.string.chat_history_empty_body),
                            action = stringResource(R.string.agents_chats_choose_agent),
                            onAction = onNewChat,
                            modifier = Modifier.testTag("chat_history_empty"),
                        )
                    }

                    chats.isEmpty() && query.isNotBlank() -> {
                        ChatsNoMatch(query)
                    }

                    chats.isEmpty() -> {
                        NoPinnedChats()
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize().testTag("chat_history_list"),
                            contentPadding = PaddingValues(bottom = spacing.s112),
                        ) {
                            items(chats, key = { it.id }) { item ->
                                HistoryRow(
                                    item = item,
                                    agent = agentsById[item.agentId],
                                    onOpenChat = onOpenChat,
                                    onTogglePin = { onTogglePin(item) },
                                    onRequestDelete = { pendingDeleteId = item.id },
                                    onRequestRename = { pendingRenameId = item.id },
                                )
                            }
                        }
                    }
                }
            }
        }
        if (hasChats) {
            Box(
                Modifier
                    .widthIn(max = MaxContentWidth)
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .imePadding(),
            ) {
                NewChatButton(
                    onClick = onNewChat,
                    modifier =
                        Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = spacing.homeGutter, bottom = spacing.lg),
                )
            }
        }
        ConversationDialogs(
            pendingDelete = pool.firstOrNull { it.id == pendingDeleteId },
            pendingRename = pool.firstOrNull { it.id == pendingRenameId },
            agents = agents,
            onDismissDelete = { pendingDeleteId = null },
            onDismissRename = { pendingRenameId = null },
            onDelete = onDelete,
            onRename = onRename,
        )
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = spacing.s112),
        )
    }
}

private const val SEARCH_DEBOUNCE_MS = 300L

@Composable
private fun HistoryBackCircle(onBack: () -> Unit) {
    DuaIconButton(
        onClick = onBack,
        contentDescription = stringResource(R.string.back),
        modifier = Modifier.testTag("chat_history_back"),
    ) {
        Icon(
            DuaIcons.ArrowLeft,
            contentDescription = null,
            modifier = Modifier.size(LocalDuaGenAISizes.current.iconLg),
        )
    }
}

/** What the list shows ("All" or "Pinned") and the funnel that changes it. */
@Composable
private fun HistoryFilterRow(
    filter: HomeFilter,
    onFilterChange: (HomeFilter) -> Unit,
) {
    val sizes = LocalDuaGenAISizes.current
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    val filterCd = stringResource(R.string.home_filter_title)
    var open by remember { mutableStateOf(false) }
    Row(
        // The funnel's 48dp circle ends past the gutter, so its glyph lines up with the pins and dates.
        modifier = Modifier.fillMaxWidth().padding(start = spacing.homeGutter, end = spacing.s3),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(filter.labelRes),
            style = DuaGenAITextStyles.listSection,
            color = scheme.onSurfaceVariant,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        Box {
            IconButton(
                onClick = { open = true },
                modifier =
                    Modifier
                        .size(sizes.touchTarget)
                        .testTag("chat_history_filter")
                        .semantics { contentDescription = filterCd },
            ) {
                Icon(
                    DuaIcons.Funnel,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(sizes.iconLg),
                )
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                HomeFilter.entries.forEach { choice ->
                    DropdownMenuItem(
                        text = { Text(stringResource(choice.labelRes)) },
                        trailingIcon = {
                            if (choice == filter) {
                                Icon(
                                    DuaIcons.Check,
                                    contentDescription = null,
                                    tint = scheme.onSurface,
                                    modifier = Modifier.size(sizes.iconBase),
                                )
                            }
                        },
                        onClick = {
                            open = false
                            onFilterChange(choice)
                        },
                        modifier =
                            Modifier
                                .testTag("chat_history_filter_${choice.name}")
                                .semantics { selected = choice == filter },
                    )
                }
            }
        }
    }
}

/** One line: the agent's face, the chat's name or its last message, and the pin or the date. */
@Composable
private fun HistoryRow(
    item: ConversationItem,
    agent: AgentItem?,
    onOpenChat: (chatId: String, title: String) -> Unit,
    onTogglePin: () -> Unit,
    onRequestDelete: () -> Unit,
    onRequestRename: () -> Unit,
) {
    val sizes = LocalDuaGenAISizes.current
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    val failed = item.id in LocalFailedChatIds.current
    val failedLabel = stringResource(R.string.chat_history_failed_label)
    val title = remember(item, agent) { historyRowTitle(item, agent) }
    val time = remember(item.lastMessageAt) { formatChatTime(item.lastMessageAt) }
    val end = if (item.pinned) stringResource(R.string.home_filter_pinned) else time
    // The face alone does not name the agent, so TalkBack hears it.
    val rowCd =
        if (failed) {
            stringResource(R.string.chat_history_row_failed_cd, title, agent?.name.orEmpty(), end, failedLabel)
        } else {
            stringResource(R.string.chat_history_row_cd, title, agent?.name.orEmpty(), end)
        }
    var menuOpen by remember { mutableStateOf(false) }
    Box {
        ChatPressRow(
            onClick = { onOpenChat(item.id, chatOpenTitle(item, agent)) },
            onLongClick = { menuOpen = true },
            held = menuOpen,
            minHeight = sizes.historyRowMin,
            modifier = Modifier.semantics { contentDescription = rowCd },
        ) {
            AgentAvatar(
                agentId = item.agentId,
                avatar = agent?.avatar,
                size = sizes.avatarHistory,
                contentDescription = null,
            )
            Spacer(Modifier.width(spacing.s12))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = DuaGenAITextStyles.chatRowTitle,
                    color = if (failed) scheme.error else scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (failed) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        modifier = Modifier.padding(top = spacing.xxs).testTag("chat_history_failed_${item.id}"),
                    ) {
                        Icon(
                            imageVector = DuaIcons.AlertCircle,
                            contentDescription = null,
                            tint = scheme.error,
                            modifier = Modifier.size(sizes.avatarBadge),
                        )
                        Text(
                            text = failedLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.error,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Spacer(Modifier.width(spacing.s12))
            if (item.pinned) {
                Icon(
                    DuaIcons.Pin,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(sizes.iconBase),
                )
            } else {
                Text(text = time, style = DuaGenAITextStyles.chatRowTime, color = scheme.onSurfaceVariant)
            }
        }
        ConversationMenu(
            expanded = menuOpen,
            onDismiss = { menuOpen = false },
            item = item,
            shareText = title,
            onTogglePin = onTogglePin,
            onRequestDelete = onRequestDelete,
            onRequestRename = onRequestRename,
        )
    }
}

/** The chat's own name, else its last message, else its agent's name. */
internal fun historyRowTitle(
    item: ConversationItem,
    agent: AgentItem?,
): String =
    if (hasOwnName(item, agent)) {
        shownChatTitle(item)
    } else {
        chatPreviewText(item.lastMessagePreview).ifBlank { agent?.name ?: shownChatTitle(item) }
    }

@Composable
private fun NoPinnedChats() {
    val spacing = LocalDuaGenAISpacing.current
    Column(Modifier.fillMaxWidth().padding(horizontal = spacing.homeGutter, vertical = spacing.s12)) {
        Text(
            text = stringResource(R.string.chat_history_no_pinned_title),
            style = DuaGenAITextStyles.chatRowName,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = stringResource(R.string.chat_history_no_pinned_body),
            style = DuaGenAITextStyles.supportingText,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun NewChatButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sizes = LocalDuaGenAISizes.current
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = TeamilyShapes.capsule,
        color = scheme.primary,
        contentColor = scheme.onPrimary,
        shadowElevation = sizes.chromeShadow,
        modifier = modifier.testTag("chat_history_new_chat"),
    ) {
        Row(
            modifier = Modifier.heightIn(min = sizes.historyRowMin).padding(horizontal = spacing.s20),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(DuaIcons.SquarePen, contentDescription = null, modifier = Modifier.size(sizes.iconBase))
            Spacer(Modifier.width(spacing.md))
            Text(stringResource(R.string.drawer_dest_new_chat), style = DuaGenAITextStyles.pillLabel, maxLines = 1)
        }
    }
}
