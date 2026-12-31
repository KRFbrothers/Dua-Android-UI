@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package ai.duagenai.design.feature.home.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.common.DUA_AI_TITLE
import ai.duagenai.design.core.common.LocalFailedChatIds
import ai.duagenai.design.core.common.chatPreviewText
import ai.duagenai.design.core.common.formatChatTime
import ai.duagenai.design.core.common.hasDefaultChatTitle
import ai.duagenai.design.core.common.shownChatTitle
import ai.duagenai.design.core.data.ConversationsUiState
import ai.duagenai.design.core.data.isOfficialAgentId
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuagenAIShapeTokens
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.rememberReduceMotion
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.designsystem.teamilyPressScale
import ai.duagenai.design.core.model.AgentItem
import ai.duagenai.design.core.model.ConversationItem
import ai.duagenai.design.core.ui.AgentAvatar
import ai.duagenai.design.core.ui.DuaEmptyState
import ai.duagenai.design.core.ui.DuaIconButton
import ai.duagenai.design.core.ui.DuaIcons
import ai.duagenai.design.core.ui.DuaMark
import ai.duagenai.design.core.ui.DuaSearchField
import ai.duagenai.design.core.ui.ListErrorState
import ai.duagenai.design.core.ui.ListLoadingState
import ai.duagenai.design.core.ui.VerifiedCheck
import android.content.Intent
import androidx.annotation.StringRes
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset

/**
 * The top row of Agents chats and of Chat history: one circle, the [title] and the search circle, or Back with the
 * search field while [searching]. [leading] is the circle before the title, [trailing] what follows the search circle.
 */
@Composable
internal fun ChatListTopBar(
    title: String,
    searching: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onCloseSearch: () -> Unit,
    modifier: Modifier = Modifier,
    leading: @Composable () -> Unit,
    trailing: @Composable () -> Unit = {},
) {
    val sizes = LocalDuaGenAISizes.current
    val spacing = LocalDuaGenAISpacing.current
    val searchCd = stringResource(R.string.agents_chats_search)
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = spacing.homeGutter, vertical = spacing.smd),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.smd),
    ) {
        if (searching) {
            val focus = remember { FocusRequester() }
            DuaIconButton(
                onClick = onCloseSearch,
                contentDescription = stringResource(R.string.back),
                modifier = Modifier.testTag("home_search_close"),
            ) {
                Icon(DuaIcons.ArrowLeft, contentDescription = null, modifier = Modifier.size(sizes.iconLg))
            }
            DuaSearchField(
                query = query,
                onQueryChange = onQueryChange,
                placeholder = searchCd,
                modifier = Modifier.weight(1f),
                inputTestTag = "home_search_input",
                clearTestTag = "home_search_clear",
                inputModifier = Modifier.focusRequester(focus),
                outlined = true,
            )
            LaunchedEffect(Unit) { focus.requestFocus() }
        } else {
            leading()
            Text(
                text = title,
                style = DuaGenAITextStyles.innerTitle,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier =
                    Modifier
                        .weight(1f)
                        .padding(start = spacing.xs)
                        .semantics { heading() },
            )
            DuaIconButton(
                onClick = onOpenSearch,
                contentDescription = searchCd,
                modifier = Modifier.testTag("home_search_open"),
            ) {
                Icon(DuaIcons.Search, contentDescription = null, modifier = Modifier.size(sizes.iconBase))
            }
            trailing()
        }
    }
}

/**
 * Agents chats' top bar (owner decision 31 Dec 2026): Chat history, the title, search and the Agents circle. The
 * Sidebar opens by a swipe from the left edge (`gesturesEnabled` in `DuaGenAINavHost`) and from Dua home's menu.
 */
@Composable
internal fun ChatsHomeTopBar(
    searching: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onCloseSearch: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenAgents: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sizes = LocalDuaGenAISizes.current
    ChatListTopBar(
        title = stringResource(R.string.home_tab_chats),
        searching = searching,
        query = query,
        onQueryChange = onQueryChange,
        onOpenSearch = onOpenSearch,
        onCloseSearch = onCloseSearch,
        modifier = modifier,
        leading = {
            DuaIconButton(
                onClick = onOpenHistory,
                contentDescription = stringResource(R.string.chat_history_title),
                modifier = Modifier.testTag("chats_home_history"),
            ) {
                Icon(DuaIcons.History, contentDescription = null, modifier = Modifier.size(sizes.iconLg))
            }
        },
        trailing = {
            DuaIconButton(
                onClick = onOpenAgents,
                contentDescription = stringResource(R.string.home_tab_agents),
                modifier = Modifier.testTag("chats_home_agents"),
            ) {
                PrototypeAgentsGlyph(tint = teamilyPalette().textPrimary, modifier = Modifier.size(sizes.iconBase))
            }
        },
    )
}

/**
 * Dua's row: its mark, name and verified check. It is the only Dua row, it stays under the top bar while the chats
 * scroll, and nothing takes its place (owner decision 31 Dec 2026). It shows no time, because the server sends none.
 */
@Composable
internal fun DuaAiHeroCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sizes = LocalDuaGenAISizes.current
    val title = stringResource(R.string.dua_ai_title)
    val subtitle = stringResource(R.string.dua_ai_hero_subtitle)
    val rowCd = stringResource(R.string.home_hero_cd, title, subtitle)
    ChatRow(
        title = title,
        subtitle = subtitle,
        onClick = onClick,
        modifier = modifier.testTag("home_hero_card").semantics { contentDescription = rowCd },
        titleModifier = Modifier.testTag("home_hero_title"),
        verified = true,
    ) {
        DuaMark(size = sizes.avatarChat)
    }
}

/**
 * One chat: the face, the name on up to two lines with its time, and one line under it. The press area is inset, so
 * the face starts on the 16dp gutter and the highlight keeps its round corners.
 */
@Composable
private fun ChatRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    titleModifier: Modifier = Modifier,
    time: String = "",
    verified: Boolean = false,
    failed: Boolean = false,
    held: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    face: @Composable () -> Unit,
) {
    val sizes = LocalDuaGenAISizes.current
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    ChatPressRow(
        onClick = onClick,
        onLongClick = onLongClick,
        held = held,
        minHeight = sizes.chatRowMin,
        modifier = modifier,
    ) {
        face()
        Spacer(Modifier.width(spacing.s12))
        Column(Modifier.weight(1f).padding(vertical = spacing.s12)) {
            Row {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        style = DuaGenAITextStyles.chatRowName,
                        color = scheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = titleModifier.weight(1f, fill = false),
                    )
                    if (verified) {
                        Spacer(Modifier.width(spacing.sm))
                        VerifiedCheck()
                    }
                }
                if (time.isNotEmpty()) {
                    Spacer(Modifier.width(spacing.md))
                    Text(text = time, style = DuaGenAITextStyles.chatRowTime, color = scheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(spacing.s3))
            Text(
                text = subtitle,
                style = DuaGenAITextStyles.supportingText,
                color = if (failed) scheme.error else scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** The tap and press-and-hold area of a chat row, 8dp in from the screen edge and tinted while its menu is open. */
@Composable
internal fun ChatPressRow(
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    held: Boolean,
    minHeight: Dp,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val interactionSource = remember { MutableInteractionSource() }
    val haptic = LocalHapticFeedback.current
    val tint = MaterialTheme.colorScheme.onSurface.copy(alpha = HELD_ROW_ALPHA)
    val hold: (() -> Unit)? =
        onLongClick?.let { open ->
            {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                open()
            }
        }
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.smd)
                .teamilyPressScale(interactionSource, rememberReduceMotion())
                .clip(DuagenAIShapeTokens.field)
                .then(if (held) Modifier.background(tint) else Modifier)
                .combinedClickable(
                    interactionSource = interactionSource,
                    indication = LocalIndication.current,
                    role = Role.Button,
                    onLongClick = hold,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onClick()
                    },
                ).heightIn(min = minHeight)
                .padding(horizontal = spacing.homeGutter - spacing.smd),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

private const val HELD_ROW_ALPHA = 0.08f

/** A list section's plain label: "Pinned", "Chats". */
@Composable
internal fun ChatSectionLabel(text: String) {
    val spacing = LocalDuaGenAISpacing.current
    Text(
        text = text,
        style = DuaGenAITextStyles.listSection,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier =
            Modifier
                .padding(start = spacing.homeGutter, end = spacing.homeGutter, top = spacing.s12, bottom = spacing.xs)
                .semantics { heading() },
    )
}

/** What a chat list shows in place of its rows: asking for a sign-in, loading, or failed with Retry. */
@Composable
internal fun ChatListStatus(
    state: ConversationsUiState,
    signedOut: Boolean,
    onRetry: () -> Unit,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when {
        signedOut -> {
            CenteredMessage(
                title = stringResource(R.string.agents_chats_signed_out_title),
                body = stringResource(R.string.agents_chats_signed_out_body),
                action = stringResource(R.string.main_chat_sign_in),
                onAction = onSignIn,
                modifier = modifier.testTag("home_chats_signed_out"),
            )
        }

        state is ConversationsUiState.Loading -> {
            ListLoadingState(
                contentDescription = stringResource(R.string.conversations_loading_cd),
                modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                testTag = "home_conversations_loading",
            )
        }

        state is ConversationsUiState.Error -> {
            Column(modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                ChatSectionLabel(stringResource(R.string.home_section_chats))
                ListErrorState(
                    message = state.message,
                    onRetry = onRetry,
                    retryable = state.retryable,
                    onSignIn = onSignIn,
                    retryContentDescription = stringResource(R.string.conversations_retry_cd),
                    signInContentDescription = stringResource(R.string.conversations_sign_in_cd),
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "home_conversations_error",
                    inline = true,
                )
            }
        }
    }
}

/** A title, a line and one button in the middle of the page. It scrolls, so pull to refresh and large text work. */
@Composable
internal fun CenteredMessage(
    title: String,
    body: String,
    action: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        DuaEmptyState(
            title = title,
            body = body,
            modifier = Modifier.verticalScroll(rememberScrollState()),
            actionLabel = action,
            onAction = onAction,
            bodyStyle = DuaGenAITextStyles.chatReply,
        )
    }
}

/** Nothing matches the search. */
@Composable
internal fun ChatsNoMatch(
    query: String,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.homeGutter, vertical = spacing.s12)
                .testTag("home_no_match_state"),
    ) {
        Text(
            text = stringResource(R.string.home_no_match_query, query.trim()),
            style = DuaGenAITextStyles.chatRowName,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(spacing.xs))
        Text(
            text = stringResource(R.string.home_no_match_hint),
            style = DuaGenAITextStyles.supportingText,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * The chats under Dua's row: Pinned, then Chats, with no counts and nothing to fold (owner decision 31 Dec 2026).
 * An agent shows its newest and its pinned chats ([latestAgentChats]); the rest are in Chat history. A search lists
 * every match.
 */
@Composable
internal fun AgentHomeList(
    modifier: Modifier = Modifier,
    conversationsState: ConversationsUiState = ConversationsUiState.Loaded(emptyList()),
    filteredConversations: List<ConversationItem> =
        (conversationsState as? ConversationsUiState.Loaded)
            ?.conversations
            .orEmpty(),
    agents: List<AgentItem> = emptyList(),
    signedOut: Boolean = false,
    activeQuery: String = "",
    onOpenListedChat: (chatId: String, title: String) -> Unit = { _, _ -> },
    onTogglePinConversation: (ConversationItem) -> Unit = {},
    onRequestDeleteConversation: (ConversationItem) -> Unit = {},
    onRequestRenameConversation: (ConversationItem) -> Unit = {},
    /** The empty state's "Choose an agent" button. */
    onChooseAgent: () -> Unit = {},
    onRetry: () -> Unit = {},
    onSignIn: () -> Unit = {},
) {
    val spacing = LocalDuaGenAISpacing.current
    val agentsById = remember(agents) { agents.associateBy { it.id } }
    val searching = activeQuery.isNotBlank()
    val chats =
        remember(filteredConversations, agentsById, searching) {
            if (searching) filteredConversations else latestAgentChats(filteredConversations, agentsById.keys)
        }

    if (signedOut || conversationsState !is ConversationsUiState.Loaded) {
        ChatListStatus(
            state = conversationsState,
            signedOut = signedOut,
            onRetry = onRetry,
            onSignIn = onSignIn,
            modifier = modifier,
        )
        return
    }
    if (chats.isEmpty()) {
        if (searching) {
            ChatsNoMatch(query = activeQuery, modifier = modifier)
        } else {
            CenteredMessage(
                title = stringResource(R.string.agents_chats_empty_title),
                body = stringResource(R.string.agents_chats_empty_body),
                action = stringResource(R.string.agents_chats_choose_agent),
                onAction = onChooseAgent,
                modifier = modifier.padding(bottom = spacing.s112).testTag("home_empty_chats_state"),
            )
        }
        return
    }

    val row: @Composable (ConversationItem) -> Unit = { item ->
        ListedConversationRow(
            item = item,
            agent = agentsById[item.agentId],
            onOpenListedChat = onOpenListedChat,
            onTogglePin = { onTogglePinConversation(item) },
            onRequestDelete = { onRequestDeleteConversation(item) },
            onRequestRename = { onRequestRenameConversation(item) },
        )
    }
    LazyColumn(
        state = rememberLazyListState(),
        cacheWindow = remember { LazyLayoutCacheWindow(aheadFraction = 0.5f, behindFraction = 0.5f) },
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = spacing.s112),
    ) {
        if (searching) {
            items(chats, key = { it.id }) { row(it) }
        } else {
            val (pinned, others) = chats.partition { it.pinned }
            section(R.string.home_section_pinned, pinned, row)
            section(R.string.home_section_chats, others, row)
        }
    }
}

private fun LazyListScope.section(
    @StringRes labelRes: Int,
    chats: List<ConversationItem>,
    row: @Composable (ConversationItem) -> Unit,
) {
    if (chats.isEmpty()) return
    item(key = "home_section_$labelRes") { ChatSectionLabel(stringResource(labelRes)) }
    items(chats, key = { it.id }) { row(it) }
}

@Composable
private fun ListedConversationRow(
    item: ConversationItem,
    agent: AgentItem?,
    onOpenListedChat: (chatId: String, title: String) -> Unit,
    onTogglePin: () -> Unit,
    onRequestDelete: () -> Unit,
    onRequestRename: () -> Unit,
) {
    val sizes = LocalDuaGenAISizes.current
    val failed = item.id in LocalFailedChatIds.current
    val failedText = stringResource(R.string.home_last_message_failed)
    val emptyText = stringResource(R.string.home_tap_to_open)
    val (title, subtitle) =
        remember(item, agent, failed, failedText, emptyText) {
            homeChatRowText(item, failed = failed, failedText = failedText, emptyText = emptyText, agent = agent)
        }
    val time = remember(item.lastMessageAt) { formatChatTime(item.lastMessageAt) }
    var menuOpen by remember { mutableStateOf(false) }
    Box {
        ChatRow(
            title = title,
            subtitle = subtitle,
            time = time,
            failed = failed,
            held = menuOpen,
            onClick = { onOpenListedChat(item.id, chatOpenTitle(item, agent)) },
            onLongClick = { menuOpen = true },
        ) {
            AgentAvatar(
                agentId = item.agentId,
                avatar = agent?.avatar,
                size = sizes.avatarChat,
                contentDescription = null,
            )
        }
        ConversationMenu(
            expanded = menuOpen,
            onDismiss = { menuOpen = false },
            item = item,
            shareText = if (subtitle.isBlank()) title else "$title\n\n$subtitle",
            onTogglePin = onTogglePin,
            onRequestDelete = onRequestDelete,
            onRequestRename = onRequestRename,
        )
    }
}

/** A chat's press-and-hold menu, on Agents chats and in Chat history: Pin, Share, Rename and Delete. */
@Composable
internal fun ConversationMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    item: ConversationItem,
    shareText: String,
    onTogglePin: () -> Unit,
    onRequestDelete: () -> Unit,
    onRequestRename: () -> Unit,
) {
    val sizes = LocalDuaGenAISizes.current
    val spacing = LocalDuaGenAISpacing.current
    val context = LocalContext.current
    val shareChooserTitle = stringResource(R.string.home_chat_share_chooser)
    val share = {
        // The platform share sheet: the chat's title and its latest line.
        val send =
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, shareText)
            }
        context.startActivity(Intent.createChooser(send, shareChooserTitle))
    }
    val pick = { action: () -> Unit ->
        onDismiss()
        action()
    }
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        // Under the name, clear of the face.
        offset = DpOffset(x = spacing.homeGutter + sizes.avatarChat + spacing.s12, y = -spacing.xxl),
    ) {
        ChatMenuAction(
            icon = DuaIcons.Pin,
            label = if (item.pinned) R.string.home_chat_unpin else R.string.home_chat_pin,
            onClick = { pick(onTogglePin) },
        )
        ChatMenuAction(icon = DuaIcons.Share2, label = R.string.home_chat_share, onClick = { pick(share) })
        ChatMenuAction(icon = DuaIcons.Pencil, label = R.string.home_chat_rename, onClick = { pick(onRequestRename) })
        ChatMenuAction(
            icon = DuaIcons.Trash2,
            label = R.string.home_chat_delete,
            destructive = true,
            onClick = { pick(onRequestDelete) },
        )
    }
}

@Composable
private fun ChatMenuAction(
    icon: ImageVector,
    @StringRes label: Int,
    onClick: () -> Unit,
    destructive: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    DropdownMenuItem(
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (destructive) scheme.error else scheme.onSurfaceVariant,
                modifier = Modifier.size(LocalDuaGenAISizes.current.iconBase),
            )
        },
        text = { Text(stringResource(label), color = if (destructive) scheme.error else scheme.onSurface) },
        onClick = onClick,
    )
}

/**
 * Every chat started from "+" is saved with the same title, "Dua"
 * ([DUA_AI_TITLE]), so the list read "Dua, Dua, Dua" and the chats could not
 * be told apart. Such a row shows its message or its agent instead.
 */
internal fun hasDefaultChatTitle(item: ConversationItem): Boolean = hasDefaultChatTitle(item.title, item.isGroup)

/** The owner gave this chat a name: neither the title every chat starts with nor its agent's name. */
internal fun hasOwnName(
    item: ConversationItem,
    agent: AgentItem?,
): Boolean = !hasDefaultChatTitle(item) && item.title.trim() != agent?.name?.trim()

/** The name a chat opens under: its own, or its agent's while it has none. */
internal fun chatOpenTitle(
    item: ConversationItem,
    agent: AgentItem?,
): String = if (agent != null && !hasOwnName(item, agent)) agent.name else item.title

/**
 * A row's title and second line, without Compose, so tests can call it. A chat with an agent shows the agent's name;
 * one the owner renamed shows that name and the agent before the message. With no known agent (still loading, or
 * deleted) the chat's own title or message stands in.
 */
internal fun homeChatRowText(
    item: ConversationItem,
    failed: Boolean,
    failedText: String,
    emptyText: String,
    agent: AgentItem? = null,
): Pair<String, String> {
    val preview = chatPreviewText(item.lastMessagePreview)
    if (agent != null) {
        val own = hasOwnName(item, agent)
        val line = preview.ifBlank { emptyText }
        return (if (own) shownChatTitle(item) else agent.name) to
            when {
                failed -> failedText
                own -> "${agent.name} \u00b7 $line"
                else -> line
            }
    }
    val title = shownChatTitle(item).ifBlank { DUA_AI_TITLE }
    return when {
        failed -> {
            title to failedText
        }

        hasDefaultChatTitle(item) && preview.isNotBlank() -> {
            preview to
                if (isOfficialAgentId(item.agentId)) DUA_AI_TITLE else emptyText
        }

        else -> {
            title to preview.ifBlank { emptyText }
        }
    }
}

@Composable
internal fun homeChatRowTitle(
    item: ConversationItem,
    agent: AgentItem? = null,
): String = homeChatRowText(item, item.id in LocalFailedChatIds.current, "", "", agent).first
