@file:OptIn(
    kotlin.ExperimentalStdlibApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class,
)

package ai.duagenai.design.feature.home.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.common.DUA_AI_TITLE
import ai.duagenai.design.core.common.LocalFailedChatIds
import ai.duagenai.design.core.common.chatPreviewText
import ai.duagenai.design.core.common.formatChatTime
import ai.duagenai.design.core.common.hasDefaultChatTitle
import ai.duagenai.design.core.common.shownChatTitle
import ai.duagenai.design.core.data.ConversationsUiState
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
import ai.duagenai.design.core.model.ConversationItem
import ai.duagenai.design.core.ui.DuaBadgedAvatar
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.DuaChip
import ai.duagenai.design.core.ui.DuaDivider
import ai.duagenai.design.core.ui.DuaEmptyIcon
import ai.duagenai.design.core.ui.DuaEmptyState
import ai.duagenai.design.core.ui.DuaIconButton
import ai.duagenai.design.core.ui.DuaIcons
import ai.duagenai.design.core.ui.DuaMark
import ai.duagenai.design.core.ui.DuaSearchField
import ai.duagenai.design.core.ui.DuaTextButton
import ai.duagenai.design.core.ui.FilterBarsGlyph
import ai.duagenai.design.core.ui.ListErrorState
import ai.duagenai.design.core.ui.ListLoadingState
import ai.duagenai.design.core.ui.VerifiedCheck
import ai.duagenai.design.core.ui.minTouchTarget
import ai.duagenai.design.nav.DUA_THREAD_TITLE
import android.content.Intent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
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
import androidx.compose.ui.text.style.TextOverflow

/**
 * Chats home's top bar (canvas `Chats`): a 48dp circular filter button, the
 * full-width pill search bar and the Agents circle in one row. There is no
 * menu circle or name pill here; the sidebar opens by a swipe from the left
 * edge (`gesturesEnabled` in `DuaGenAINavHost`) and from Dua home's menu.
 *
 * FILTER — opens [HomeFilterSheetContent]; the active state (`filter != All`)
 * uses `brandSoft` / `onBrandSoft` and publishes `selected`.
 * SEARCH — live title/preview filter with a 48dp clear button when non-empty.
 * AGENTS — opens the Agents screen, whose own "+" creates an agent (owner decision 23 Dec 2026).
 */
@Composable
internal fun ChatsHomeTopBar(
    modifier: Modifier = Modifier,
    query: String = "",
    onQueryChange: (String) -> Unit = {},
    filterActive: Boolean = false,
    onOpenFilter: () -> Unit = {},
    onOpenAgents: () -> Unit = {},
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

        DuaIconButton(
            onClick = onOpenAgents,
            contentDescription = stringResource(R.string.home_tab_agents),
            modifier = Modifier.testTag("chats_home_agents"),
        ) {
            PrototypeAgentsGlyph(tint = palette.textPrimary, modifier = Modifier.size(sizes.iconBase))
        }
    }
}

@Composable
internal fun HomeFilterSheetContent(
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
            modifier =
                Modifier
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
                modifier =
                    Modifier
                        .padding(
                            start = spacing.gutter,
                            end = spacing.gutter,
                            bottom = spacing.sm,
                        ).semantics { heading() },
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
                        modifier =
                            Modifier
                                .semantics { contentDescription = chipCd },
                        label = label,
                    )
                }
            }
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.gutter, vertical = spacing.sm),
                horizontalArrangement = Arrangement.End,
            ) {
                DuaTextButton(onClick = onClear, modifier = Modifier.minTouchTarget()) {
                    Text(
                        text = stringResource(R.string.artifacts_filter_clear),
                        style = DuaGenAITextStyles.button,
                    )
                }
                Spacer(Modifier.width(spacing.xs))
                DuaTextButton(onClick = onDone, modifier = Modifier.minTouchTarget()) {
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
        modifier =
            modifier
                .fillMaxWidth()
                .testTag("home_no_match_state"),
    ) {
        Text(
            text =
                if (query.isNotBlank()) {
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
            modifier =
                Modifier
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
 * A flat `cardHeroColor` tint with the card corners, a hairline border, no
 * shadow, and the press scale. At least 75dp tall, on the same gutter as the
 * search row above it. The 40dp avatar is the default mark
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
        modifier =
            modifier
                .fillMaxWidth()
                // At least 75dp; grows vertically when font scale increases.
                .heightIn(min = sizes.heroMin)
                .testTag("home_hero_card")
                .teamilyPressScale(interactionSource, rememberReduceMotion())
                .clip(heroShape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = LocalIndication.current,
                    role = Role.Button,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onClick()
                    },
                ).semantics {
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
    val baseModifier =
        modifier
            .fillMaxWidth()
            .teamilyPressScale(interactionSource, rememberReduceMotion())
    val clickModifier =
        if (onLongClick != null) {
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
    val rowModifier =
        clickModifier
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
        animationSpec = TeamilyMotion.tweenOrSnap(reduceMotion, TeamilyMotion.DURATION_SMALL),
        label = "chevron",
    )
    Row(
        modifier =
            Modifier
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
                    heading()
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
                    val p =
                        Path().apply {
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
                    drawLine(
                        ink,
                        Offset(w * 0.40f, h * 0.60f),
                        Offset(w * 0.12f, h * 0.88f),
                        stroke.width,
                        StrokeCap.Round,
                    )
                }

                // A round speech bubble with a tail.
                SectionIcon.Chat -> {
                    drawCircle(ink, radius = w * 0.40f, center = Offset(w * 0.52f, h * 0.48f), style = stroke)
                    drawLine(
                        ink,
                        Offset(w * 0.22f, h * 0.72f),
                        Offset(w * 0.12f, h * 0.90f),
                        stroke.width,
                        StrokeCap.Round,
                    )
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
            val p =
                Path().apply {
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
internal fun AgentHomeList(
    modifier: Modifier = Modifier,
    onOpenDuaAiChat: () -> Unit = {},
    conversationsState: ConversationsUiState = ConversationsUiState.Loaded(emptyList()),
    filteredConversations: List<ConversationItem> =
        (conversationsState as? ConversationsUiState.Loaded)
            ?.conversations
            .orEmpty(),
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
    val heroModifier =
        Modifier.padding(
            start = spacing.homeGutter,
            end = spacing.homeGutter,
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
            modifier =
                modifier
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
                val emptyMod =
                    Modifier.padding(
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
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = spacing.homeGutter, vertical = spacing.xxl),
                            contentAlignment = Alignment.Center,
                        ) {
                            DuaEmptyState(
                                title = stringResource(R.string.agent_no_conversations),
                                body = stringResource(R.string.home_empty_chats_body),
                                modifier = Modifier.testTag("home_empty_chats_state"),
                                icon = { DuaEmptyIcon(DuaIcons.Home) },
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
                            emptyText = tapToOpen,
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
    emptyText: String,
    onOpen: () -> Unit,
    onTogglePin: () -> Unit,
    onRequestDelete: () -> Unit,
    onRequestRename: () -> Unit = {},
) {
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    val context = LocalContext.current
    val shareChooserTitle = stringResource(R.string.home_chat_share_chooser)
    val failed = item.id in LocalFailedChatIds.current
    val failedText = stringResource(R.string.home_last_message_failed)
    val (title, subtitle) =
        remember(item.title, item.isGroup, item.lastMessagePreview, failed, failedText, emptyText) {
            homeChatRowText(item, failed = failed, failedText = failedText, emptyText = emptyText)
        }
    val time = remember(item.lastMessageAt) { formatChatTime(item.lastMessageAt) }
    var menuOpen by remember { mutableStateOf(false) }
    Box {
        CanvasChatRow(
            title = title,
            subtitle = subtitle,
            time = time,
            onClick = onOpen,
            onLongClick = { menuOpen = true },
        ) {
            DuaBadgedAvatar(
                ring = TeamilyMarks.paper,
                miniBadge = false,
                size = sizes.avatarList,
            ) {
                DuaMark(
                    size = sizes.avatarList,
                    contentDescription = shownChatTitle(item),
                )
            }
        }
        DropdownMenu(
            expanded = menuOpen,
            onDismissRequest = { menuOpen = false },
        ) {
            DropdownMenuItem(
                leadingIcon = {
                    Icon(
                        imageVector = DuaIcons.Pin,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(sizes.iconBase),
                    )
                },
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
                leadingIcon = {
                    Icon(
                        imageVector = DuaIcons.Share2,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(sizes.iconBase),
                    )
                },
                text = { Text(stringResource(R.string.home_chat_share)) },
                onClick = {
                    menuOpen = false
                    // The platform share sheet: the chat's title and its latest line.
                    val body = if (subtitle.isBlank()) title else "$title\n\n$subtitle"
                    val send =
                        Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, body)
                        }
                    context.startActivity(Intent.createChooser(send, shareChooserTitle))
                },
            )
            DropdownMenuItem(
                leadingIcon = {
                    Icon(
                        imageVector = DuaIcons.Pencil,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(sizes.iconBase),
                    )
                },
                text = { Text(stringResource(R.string.home_chat_rename)) },
                onClick = {
                    menuOpen = false
                    onRequestRename()
                },
            )
            DropdownMenuItem(
                leadingIcon = {
                    Icon(
                        imageVector = DuaIcons.Trash2,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(sizes.iconBase),
                    )
                },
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
                        emptyText = tapToOpen,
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
                modifier =
                    Modifier
                        .padding(
                            start = dividerInset,
                            end = dividerInset,
                            top = spacing.sm,
                            bottom = spacing.xxs,
                        ).testTag("home_section_divider"),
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
 * Every chat started from "+" is saved with the same title, "Dua"
 * ([DUA_THREAD_TITLE]), so the Home list read "Dua, Dua, Dua" and the chats
 * could not be told apart. Such a row shows its message as the title and the
 * agent name ([DUA_AI_TITLE]) under it. Named chats, groups and teams keep their title.
 */
internal fun hasDefaultChatTitle(item: ConversationItem): Boolean = hasDefaultChatTitle(item.title, item.isGroup)

/** The Home row's title and subtitle, without Compose, so tests can call it. */
internal fun homeChatRowText(
    item: ConversationItem,
    failed: Boolean,
    failedText: String,
    emptyText: String,
): Pair<String, String> {
    val preview = chatPreviewText(item.lastMessagePreview)
    val title = shownChatTitle(item).ifBlank { DUA_AI_TITLE }
    return when {
        failed -> title to failedText
        hasDefaultChatTitle(item) && preview.isNotBlank() -> preview to DUA_AI_TITLE
        else -> title to preview.ifBlank { emptyText }
    }
}

@Composable
internal fun homeChatRowTitle(item: ConversationItem): String =
    homeChatRowText(item, item.id in LocalFailedChatIds.current, "", "").first
