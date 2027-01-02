package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.FloatingChatColors
import ai.duagenai.design.core.designsystem.FloatingChatTone
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.frostedChromeShadow
import ai.duagenai.design.core.designsystem.rememberReduceMotion
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.ui.ChatMarkdown
import ai.duagenai.design.core.ui.DuaIcons
import ai.duagenai.design.core.ui.rememberDuaHaptics
import ai.duagenai.design.core.ui.touchTarget48
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp

private val CardWidth = 168.dp
private val CardHeight = 240.dp

/** The card draws the chat itself, this much smaller. */
private const val MINIATURE_SCALE = 0.6f

/** The card shows only the end of a long answer, so a live one stays cheap to draw. */
private const val MINIATURE_CHARS = 1500

/**
 * The chats that go on after they were left, as one card above the composer (owner
 * decision 24 Dec 2026). Its colour tells the state. X never ends the work: it hides
 * the card behind a tab on the screen edge, and only a finished chat goes away.
 */
@Composable
internal fun FloatingChats(
    chats: List<FloatingChat>,
    onOpen: (FloatingChat) -> Unit,
    onStop: (String) -> Unit,
    onDismiss: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var hidden by rememberSaveable { mutableStateOf(false) }
    var pickedId by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(chats.isEmpty()) {
        if (chats.isEmpty()) {
            hidden = false
            pickedId = null
        }
    }
    if (chats.isEmpty() || WindowInsets.ime.getBottom(LocalDensity.current) > 0) return

    val spacing = LocalDuaGenAISpacing.current
    val reduceMotion = rememberReduceMotion()
    val index = chats.indexOfFirst { it.chatId == pickedId }.coerceAtLeast(0)
    val chat = chats[index]
    AnimatedContent(
        targetState = hidden,
        transitionSpec = {
            if (reduceMotion) {
                EnterTransition.None togetherWith ExitTransition.None
            } else {
                slideInHorizontally { it } togetherWith slideOutHorizontally { it }
            }
        },
        contentAlignment = Alignment.BottomEnd,
        label = "floating chats",
        modifier =
            modifier
                .navigationBarsPadding()
                .padding(bottom = spacing.s146),
    ) { asTab ->
        if (asTab) {
            FloatingChatTab(status = chats.first().status, count = chats.size, onShow = { hidden = false })
        } else {
            FloatingChatCard(
                chat = chat,
                position = index + 1,
                count = chats.size,
                onOpen = { onOpen(chat) },
                onStop = { onStop(chat.chatId) },
                onClose = { if (chat.status.isRunning) hidden = true else onDismiss(chat.chatId) },
                onNext = { pickedId = chats[(index + 1) % chats.size].chatId },
                modifier = Modifier.padding(end = spacing.gutter),
            )
        }
    }
}

@Composable
private fun FloatingChatStatus.tone(): FloatingChatTone =
    when (this) {
        FloatingChatStatus.NeedsYou -> FloatingChatColors.needsYou
        FloatingChatStatus.Failed -> FloatingChatColors.failed
        FloatingChatStatus.Working -> FloatingChatColors.working
        FloatingChatStatus.Ready -> FloatingChatColors.ready
    }

@Composable
private fun FloatingChatStatus.label(): String =
    stringResource(
        when (this) {
            FloatingChatStatus.NeedsYou -> R.string.floating_chat_needs_you
            FloatingChatStatus.Failed -> R.string.floating_chat_failed
            FloatingChatStatus.Working -> R.string.floating_chat_working
            FloatingChatStatus.Ready -> R.string.floating_chat_ready
        },
    )

internal fun FloatingChatStatus.tabIcon(): ImageVector =
    when (this) {
        FloatingChatStatus.Working -> DuaIcons.RefreshCw
        FloatingChatStatus.NeedsYou -> DuaIcons.Bell
        FloatingChatStatus.Ready -> DuaIcons.CheckCircle2
        FloatingChatStatus.Failed -> DuaIcons.AlertCircle
    }

@StringRes
internal fun FloatingChatStatus.tabLabelRes(): Int =
    when (this) {
        FloatingChatStatus.Working -> R.string.floating_chat_working
        FloatingChatStatus.NeedsYou -> R.string.floating_chat_needs_you
        FloatingChatStatus.Ready -> R.string.floating_chat_tab_ready
        FloatingChatStatus.Failed -> R.string.floating_chat_tab_failed
    }

@Composable
private fun FloatingChatCard(
    chat: FloatingChat,
    position: Int,
    count: Int,
    onOpen: () -> Unit,
    onStop: () -> Unit,
    onClose: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val haptics = rememberDuaHaptics()
    val tone = chat.status.tone()
    val shape = TeamilyShapes.card
    val openLabel = stringResource(R.string.floating_chat_open)
    Column(
        modifier =
            modifier
                .size(CardWidth, CardHeight)
                .frostedChromeShadow(shape, sizes.pillShadow)
                .clip(shape)
                .background(tone.fill)
                .clickable(onClickLabel = openLabel, role = Role.Button, onClick = onOpen)
                .testTag("floating_chat_card"),
    ) {
        Row(
            modifier = Modifier.padding(start = spacing.smd, top = spacing.smd, end = spacing.smd),
            horizontalArrangement = Arrangement.spacedBy(spacing.smd),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val closeLabel =
                stringResource(
                    if (chat.status.isRunning) R.string.floating_chat_hide else R.string.floating_chat_dismiss,
                )
            Box(
                modifier =
                    Modifier
                        .touchTarget48(
                            Modifier
                                .clickable(
                                    interactionSource = null,
                                    indication = null,
                                    role = Role.Button,
                                    onClick = onClose,
                                ).semantics { contentDescription = closeLabel },
                        ).size(sizes.iconXxl)
                        .background(FloatingChatColors.control, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                CardIcon(DuaIcons.X, FloatingChatColors.onControl)
            }
            CardText(chat.status.label(), tone.ink)
        }
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(sizes.segmentPill)
                    .padding(horizontal = spacing.md),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val action =
                if (chat.status == FloatingChatStatus.NeedsYou) {
                    stringResource(R.string.floating_chat_answer)
                } else {
                    openLabel
                }
            CardText(action, tone.ink, Modifier.weight(1f, fill = false))
            if (chat.status.isRunning) {
                Row(
                    modifier =
                        Modifier
                            .touchTarget48(
                                Modifier.clickable(
                                    interactionSource = null,
                                    indication = null,
                                    role = Role.Button,
                                    onClick = {
                                        haptics.reject()
                                        onStop()
                                    },
                                ),
                            ).background(FloatingChatColors.control, CircleShape)
                            .padding(horizontal = spacing.smd, vertical = spacing.xs)
                            .testTag("floating_chat_stop"),
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CardIcon(DuaIcons.Square, FloatingChatColors.onControl)
                    CardText(stringResource(R.string.chat_stop_cd), FloatingChatColors.onControl)
                }
            }
        }
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(start = spacing.xxs, end = spacing.xxs, bottom = spacing.xxs)
                    .clip(shape.copy(topStart = CornerSize(0.dp), topEnd = CornerSize(0.dp)))
                    .background(teamilyPalette().bgSurface),
        ) {
            Column(
                modifier =
                    Modifier
                        .weight(1f)
                        .padding(start = spacing.smd, end = spacing.smd, top = spacing.smd),
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                Box(Modifier.weight(1f, fill = false)) {
                    ChatMiniature(chat.text)
                    // Links in the small copy must not catch the tap that opens the chat.
                    Box(
                        Modifier
                            .matchParentSize()
                            .clearAndSetSemantics {}
                            .clickable(interactionSource = null, indication = null, onClick = onOpen),
                    )
                }
                chat.progress?.let { step ->
                    Text(
                        text = step.ifBlank { stringResource(R.string.chat_thinking) },
                        style = MaterialTheme.typography.bodySmall,
                        color = teamilyPalette().textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(
                modifier =
                    Modifier
                        .padding(spacing.sm)
                        .testTag("floating_chat_name")
                        .fillMaxWidth()
                        .background(FloatingChatColors.control, CircleShape)
                        .padding(horizontal = spacing.md, vertical = spacing.sm),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CardIcon(DuaIcons.MessageSquare, FloatingChatColors.onControl)
                CardText(chat.name, FloatingChatColors.onControl, Modifier.weight(1f))
                if (count > 1) {
                    val nextLabel = stringResource(R.string.floating_chat_next, position, count)
                    Row(
                        modifier =
                            Modifier.touchTarget48(
                                Modifier
                                    .clickable(
                                        interactionSource = null,
                                        indication = null,
                                        role = Role.Button,
                                        onClick = onNext,
                                    ).clearAndSetSemantics { contentDescription = nextLabel },
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CardText(
                            stringResource(R.string.floating_chat_position, position, count),
                            FloatingChatColors.onControl,
                        )
                        CardIcon(DuaIcons.ChevronRight, FloatingChatColors.onControl)
                    }
                }
            }
        }
    }
}

/** The end of the chat's last message, drawn like the chat draws it but smaller. TalkBack skips it. */
@Composable
private fun ChatMiniature(text: String) {
    val density = LocalDensity.current
    val end =
        if (text.length <= MINIATURE_CHARS) {
            text
        } else {
            text.takeLast(MINIATURE_CHARS).let { it.substringAfter("\n\n", missingDelimiterValue = it) }
        }
    Box(
        Modifier
            .fillMaxWidth()
            .clip(TeamilyShapes.tag)
            .clearAndSetSemantics { testTag = "floating_chat_text" }
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
                val height = minOf(placeable.height, constraints.maxHeight)
                layout(constraints.maxWidth, height) {
                    // From the top while it fits, then follow the newest lines.
                    placeable.place(0, height - placeable.height)
                }
            },
    ) {
        CompositionLocalProvider(
            LocalDensity provides Density(density.density * MINIATURE_SCALE, density.fontScale),
        ) {
            ChatMarkdown(end)
        }
    }
}

/** The hidden card: a tab on the screen edge in the most urgent chat's colour, with icon, count and state. */
@Composable
private fun FloatingChatTab(
    status: FloatingChatStatus,
    count: Int,
    onShow: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val tone = status.tone()
    val shape = TeamilyShapes.card.copy(topEnd = CornerSize(0.dp), bottomEnd = CornerSize(0.dp))
    val showLabel = stringResource(R.string.floating_chat_show, count, status.label())
    Box(
        modifier =
            Modifier
                .widthIn(min = sizes.touchTarget)
                .heightIn(min = CardHeight)
                .testTag("floating_chat_tab")
                .clickable(interactionSource = null, indication = null, role = Role.Button, onClick = onShow)
                .clearAndSetSemantics { contentDescription = showLabel },
        contentAlignment = Alignment.CenterEnd,
    ) {
        Column(
            modifier =
                Modifier
                    .widthIn(min = sizes.touchTarget, max = CardWidth)
                    .heightIn(min = CardHeight)
                    .frostedChromeShadow(shape, sizes.pillShadow)
                    .background(tone.fill, shape)
                    .padding(horizontal = spacing.smd, vertical = spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.smd, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = DuaIcons.ChevronRight,
                contentDescription = null,
                tint = tone.ink,
                modifier =
                    Modifier
                        .size(sizes.iconBase)
                        .rotate(180f),
            )
            Icon(
                imageVector = status.tabIcon(),
                contentDescription = null,
                tint = tone.ink,
                modifier = Modifier.size(sizes.iconBase),
            )
            CardText(count.toString(), tone.ink)
            Text(
                text = stringResource(status.tabLabelRes()),
                style = MaterialTheme.typography.labelMedium,
                color = tone.ink,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CardIcon(
    icon: ImageVector,
    tint: Color,
) {
    Icon(
        imageVector = icon,
        contentDescription = null,
        tint = tint,
        modifier = Modifier.size(LocalDuaGenAISizes.current.avatarBadge),
    )
}

@Composable
private fun CardText(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = DuaGenAITextStyles.button,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

@Preview(name = "Floating chat, needs you", widthDp = 200, heightDp = 420)
@Composable
private fun FloatingChatNeedsYouPreview() {
    FloatingChatPreview(FloatingChatStatus.NeedsYou, dark = false)
}

@Preview(name = "Floating chat, working, dark", widthDp = 200, heightDp = 420)
@Composable
private fun FloatingChatWorkingPreview() {
    FloatingChatPreview(FloatingChatStatus.Working, dark = true)
}

@Composable
private fun FloatingChatPreview(
    status: FloatingChatStatus,
    dark: Boolean,
) {
    DuaGenAITheme(darkTheme = dark) {
        FloatingChats(
            chats =
                listOf(
                    FloatingChat("chat_1", null, "Weekly plan", status, "**Monday:** gym.\n\nShall I book it?"),
                ),
            onOpen = {},
            onStop = {},
            onDismiss = {},
        )
    }
}
