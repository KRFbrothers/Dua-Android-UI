package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.common.chatPreviewText
import ai.duagenai.design.core.common.shownChatTitle
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.designsystem.withTabularNumbers
import ai.duagenai.design.core.model.AgentItem
import ai.duagenai.design.core.model.EngineRuntime
import ai.duagenai.design.core.model.MemoryItem
import ai.duagenai.design.core.model.ReadingMode
import ai.duagenai.design.core.model.SavedMessage
import ai.duagenai.design.core.model.SkillItem
import ai.duagenai.design.core.ui.AgentModeOption
import ai.duagenai.design.core.ui.ComposerAgentModeSheet
import ai.duagenai.design.core.ui.ComposerMcpSheet
import ai.duagenai.design.core.ui.ComposerPlusSheet
import ai.duagenai.design.core.ui.ComposerSheet
import ai.duagenai.design.core.ui.ComposerSkillsSheet
import ai.duagenai.design.core.ui.DuaIconButton
import ai.duagenai.design.core.ui.DuaIcons
import ai.duagenai.design.core.ui.DuaSearchField
import ai.duagenai.design.core.ui.DuaSegment
import ai.duagenai.design.core.ui.DuaSegmentedControl
import ai.duagenai.design.core.ui.DuaSheet
import ai.duagenai.design.core.ui.DuaTextButton
import ai.duagenai.design.core.ui.minTouchTarget
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
internal fun VoiceNoteRecorderBar(
    seconds: Int,
    uploading: Boolean,
    sendEnabled: Boolean,
    readyToSend: Boolean,
    onCancel: () -> Unit,
    onSend: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    val mm = seconds / 60
    val ss = seconds % 60
    val formatted = String.format(java.util.Locale.US, "%02d:%02d", mm, ss)
    Surface(
        shape = TeamilyShapes.card,
        color = scheme.surfaceContainerLow,
        border = BorderStroke(1.dp, scheme.outlineVariant),
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.md, vertical = spacing.xs),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.sm, vertical = spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(
                onClick = onCancel,
                enabled = !uploading,
                modifier = Modifier.minTouchTarget(),
            ) {
                Icon(
                    imageVector = DuaIcons.X,
                    contentDescription = stringResource(R.string.voice_note_cancel_cd),
                    tint = scheme.onSurfaceVariant,
                )
            }
            Text(
                text =
                    when {
                        uploading -> stringResource(R.string.artifacts_uploading)
                        readyToSend -> stringResource(R.string.voice_note_ready, formatted)
                        else -> stringResource(R.string.voice_note_recording, formatted)
                    },
                style = DuaGenAITextStyles.rowTitle.withTabularNumbers(),
                color = scheme.onSurface,
            )
            DuaIconButton(
                onClick = onSend,
                primary = true,
                enabled = sendEnabled && !uploading,
                contentDescription = stringResource(R.string.voice_note_send_cd),
            ) {
                Icon(
                    imageVector = DuaIcons.ArrowUp,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

/**
 * A 44dp round button with a double chevron in a 48dp target: jumps to the
 * newest message, as the shared [DuaIconButton].
 */
@Composable
internal fun ScrollToBottomButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    DuaIconButton(
        onClick = onClick,
        contentDescription = stringResource(R.string.chat_scroll_bottom_cd),
        modifier = modifier,
    ) {
        Icon(DuaIcons.ChevronsDown, contentDescription = null, modifier = Modifier.size(24.dp))
    }
}

/**
 * How strong [chatBarScrim] is, from clear at its messages' side (0) to its full strength (1). Behind a control's
 * text it is 0.9 or more, so a message is only sensed there. Only the status bar's own strip is solid.
 */
internal val CHAT_BAR_FADE = listOf(0f to 0f, 0.25f to 0.82f, 0.5f to 0.94f, 1f to 0.97f)

/**
 * The scrim behind the chat's top bar, or its composer with [atBottom]: strongest at the screen's or keyboard's edge.
 * It fades along [CHAT_BAR_FADE] from [fadeInside] within the band, one row of controls, to clear [fadeOutside] past
 * it, where the first or last message rests. With no [fadeInside] the whole band is solid. The top [solidTop], the
 * status bar, hides messages fully, so none shows through the clock; that eases into the fade over [fadeOutside].
 */
internal fun Modifier.chatBarScrim(
    canvas: Color,
    fadeInside: Dp,
    fadeOutside: Dp,
    atBottom: Boolean = false,
    solidTop: Dp = 0.dp,
): Modifier =
    drawBehind {
        val solid = if (atBottom) fadeInside.toPx() else size.height - fadeInside.toPx()
        val clear = if (atBottom) -fadeOutside.toPx() else size.height + fadeOutside.toPx()
        val fade = if (fadeInside > 0.dp) CHAT_BAR_FADE else listOf(0f to 0f, 1f to 1f)
        val stops = fade.map { (at, alpha) -> at to canvas.copy(alpha = alpha) }
        drawRect(
            // The stops run from the messages' side, so the gradient does too: upwards behind the top bar.
            brush = Brush.verticalGradient(*stops.toTypedArray(), startY = clear, endY = solid),
            topLeft = Offset(0f, if (atBottom) clear else 0f),
            size = Size(size.width, size.height + fadeOutside.toPx()),
        )
        if (solidTop > 0.dp) {
            val eased = (solidTop + fadeOutside).toPx()
            drawRect(
                brush =
                    Brush.verticalGradient(
                        0f to canvas,
                        solidTop.toPx() / eased to canvas,
                        1f to canvas.copy(alpha = 0f),
                        startY = 0f,
                        endY = eased,
                    ),
                size = Size(size.width, eased),
            )
        }
    }

/**
 * Hides messages fully under the composer's row, whose controls end [bottom] above its own lower edge: solid canvas
 * from there to the screen's edge, behind the dock too, eased in over [ease] so no line shows beside the capsule.
 */
internal fun Modifier.solidBelowComposer(
    canvas: Color,
    bottom: Dp,
    ease: Dp,
): Modifier =
    drawBehind {
        val solid = size.height - bottom.toPx()
        val clear = solid - ease.toPx()
        drawRect(
            brush = Brush.verticalGradient(0f to canvas.copy(alpha = 0f), 1f to canvas, startY = clear, endY = solid),
            topLeft = Offset(0f, clear),
            // Past the screen's edge on any phone; the window cuts it there.
            size = Size(size.width, SOLID_BELOW_COMPOSER.toPx()),
        )
    }

/** Taller than the dock and any keyboard, so [solidBelowComposer] reaches the screen's edge. */
private val SOLID_BELOW_COMPOSER = 2_000.dp

@Composable
internal fun InChatSearchBar(
    query: String,
    matchCount: Int,
    activeIndex: Int,
    onQueryChange: (String) -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.gutter, vertical = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        DuaSearchField(
            query = query,
            onQueryChange = onQueryChange,
            placeholder = stringResource(R.string.chat_search_hint),
            modifier = Modifier.weight(1f),
            inputTestTag = "in_chat_search_field",
        )
        if (query.isNotBlank()) {
            Text(
                text =
                    if (matchCount == 0) {
                        stringResource(R.string.chat_search_no_match)
                    } else {
                        stringResource(R.string.chat_search_count, activeIndex + 1, matchCount)
                    },
                style = DuaGenAITextStyles.meta.withTabularNumbers(),
                color = scheme.onSurfaceVariant,
                maxLines = 1,
            )
            DuaIconButton(onClick = onPrev, contentDescription = stringResource(R.string.chat_search_prev_cd)) {
                Icon(DuaIcons.ChevronUp, contentDescription = null, modifier = Modifier.size(20.dp))
            }
            DuaIconButton(onClick = onNext, contentDescription = stringResource(R.string.chat_search_next_cd)) {
                Icon(DuaIcons.ChevronDown, contentDescription = null, modifier = Modifier.size(20.dp))
            }
        }
        DuaIconButton(onClick = onClose, contentDescription = stringResource(R.string.chat_search_close_cd)) {
            Icon(DuaIcons.X, contentDescription = null, modifier = Modifier.size(20.dp))
        }
    }
}

/**
 * The "@" picker (Dua AI thread): while the cursor sits right after an `@` token, a row of the user's agents whose
 * mention tag starts with what was typed. A tap swaps the token for `@Tag ` so one Send asks that agent.
 */
@Composable
internal fun MentionSuggestions(
    agents: List<AgentItem>,
    draftState: TextFieldState,
) {
    val spacing = LocalDuaGenAISpacing.current
    val query = mentionQueryAt(draftState.text.toString(), draftState.selection.start)?.second ?: return
    val tags =
        agents
            .map { agentMentionTag(it.name, it.id) }
            .distinct()
            .filter { it.startsWith(query, ignoreCase = true) }
            .take(8)
    if (tags.isEmpty()) return
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = spacing.gutter),
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        tags.forEach { tag ->
            Surface(
                onClick = {
                    val applied =
                        applyAgentMention(
                            draftState.text.toString(),
                            draftState.selection.start,
                            tag,
                        )
                    if (applied != null) {
                        val (next, cursor) = applied
                        draftState.edit {
                            replace(0, length, next)
                            selection = TextRange(cursor)
                        }
                    }
                },
                shape = TeamilyShapes.card,
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.minTouchTarget(),
            ) {
                Text(
                    text = stringResource(R.string.chat_mention_tag, tag),
                    style = DuaGenAITextStyles.rowTitle,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.sm),
                )
            }
        }
    }
}

@Composable
internal fun MultiSelectMessageBar(
    count: Int,
    onCancel: () -> Unit,
    onCopy: () -> Unit,
    onSaveToSpace: () -> Unit,
    onForward: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    Surface(
        color = scheme.surfaceContainerHigh,
        modifier =
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .testTag("chat_multiselect_bar"),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.sm, vertical = spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onCancel, modifier = Modifier.minTouchTarget()) {
                    Icon(
                        imageVector = DuaIcons.X,
                        contentDescription = stringResource(R.string.chat_select_cancel_cd),
                    )
                }
                Text(
                    text =
                        androidx.compose.ui.res
                            .pluralStringResource(R.plurals.chat_selected_count, count, count),
                    style = DuaGenAITextStyles.rowTitle.withTabularNumbers(),
                    color = scheme.onSurface,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onCopy, modifier = Modifier.minTouchTarget()) {
                    Icon(
                        imageVector = DuaIcons.Copy,
                        contentDescription = stringResource(R.string.chat_action_copy),
                    )
                }
                IconButton(onClick = onSaveToSpace, modifier = Modifier.minTouchTarget()) {
                    Icon(
                        imageVector = DuaIcons.Bookmark,
                        contentDescription = stringResource(R.string.chat_action_save_space),
                    )
                }
                IconButton(onClick = onForward, modifier = Modifier.minTouchTarget()) {
                    Icon(
                        imageVector = DuaIcons.ArrowUp,
                        contentDescription = stringResource(R.string.chat_action_forward),
                    )
                }
            }
        }
    }
}

@Composable
internal fun PinnedMessagesBanner(
    count: Int,
    preview: String,
    onClick: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        color = scheme.surfaceContainerLow,
        border = BorderStroke(1.dp, scheme.outlineVariant),
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.md, vertical = spacing.xs)
                .minTouchTarget()
                .testTag("chat_pinned_banner"),
        shape = TeamilyShapes.card,
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.md, vertical = spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Icon(
                imageVector = DuaIcons.Pin,
                contentDescription = null,
                tint = teamilyPalette().accentText,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text =
                    androidx.compose.ui.res.pluralStringResource(
                        R.plurals.chat_pinned_banner,
                        count,
                        count,
                        preview.replace('\n', ' ').trim().take(60),
                    ),
                style = DuaGenAITextStyles.meta,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun MessageActionsSheet(
    msg: SavedMessage,
    isPinned: Boolean,
    pinBusy: Boolean,
    onDismiss: () -> Unit,
    onCopy: () -> Unit,
    onShare: (() -> Unit)? = null,
    onTogglePin: (() -> Unit)?,
    rating: String?,
    feedbackBusy: Boolean,
    onFeedback: ((String) -> Unit)?,
    onSaveToSpace: () -> Unit,
    onSaveToMemory: (() -> Unit)? = null,
    onCreateTask: (() -> Unit)? = null,
    onForward: () -> Unit,
    onSelect: (() -> Unit)?,
    onDelete: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    DuaSheet(onDismissRequest = onDismiss) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = spacing.gutter, vertical = spacing.md)
                    .windowInsetsPadding(WindowInsets.navigationBars),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            Text(
                text = remember(msg.text) { chatPreviewText(msg.text) },
                style = DuaGenAITextStyles.meta,
                color = scheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = spacing.xs),
            )
            MessageActionRow(
                icon = DuaIcons.Copy,
                label = stringResource(R.string.chat_action_copy),
                onClick = onCopy,
            )
            if (onShare != null) {
                MessageActionRow(
                    icon = DuaIcons.Share2,
                    label = stringResource(R.string.chat_action_share),
                    onClick = onShare,
                )
            }
            if (onFeedback != null) {
                MessageActionRow(
                    icon = if (rating == "up") DuaIcons.ThumbsUpFilled else DuaIcons.ThumbsUp,
                    label = stringResource(R.string.chat_feedback_up_cd),
                    tint = if (rating == "up") teamilyPalette().accentText else scheme.onSurface,
                    enabled = !feedbackBusy,
                    onClick = { onFeedback("up") },
                )
                MessageActionRow(
                    icon = if (rating == "down") DuaIcons.ThumbsDownFilled else DuaIcons.ThumbsDown,
                    label = stringResource(R.string.chat_feedback_down_cd),
                    tint = if (rating == "down") scheme.error else scheme.onSurface,
                    enabled = !feedbackBusy,
                    onClick = { onFeedback("down") },
                )
            }
            if (onTogglePin != null) {
                MessageActionRow(
                    icon = DuaIcons.Pin,
                    label = stringResource(if (isPinned) R.string.chat_action_unpin else R.string.chat_action_pin),
                    enabled = !pinBusy,
                    onClick = onTogglePin,
                )
            }
            MessageActionRow(
                icon = DuaIcons.Bookmark,
                label = stringResource(R.string.chat_action_save_space),
                onClick = onSaveToSpace,
            )
            if (onSaveToMemory != null) {
                MessageActionRow(
                    icon = DuaIcons.Brain,
                    label = stringResource(R.string.chat_action_save_memory),
                    onClick = onSaveToMemory,
                )
            }
            if (onCreateTask != null) {
                MessageActionRow(
                    icon = DuaIcons.ListPlus,
                    label = stringResource(R.string.chat_action_create_task),
                    onClick = onCreateTask,
                )
            }
            MessageActionRow(
                icon = DuaIcons.ArrowUp,
                label = stringResource(R.string.chat_action_forward),
                onClick = onForward,
            )
            if (onSelect != null) {
                MessageActionRow(
                    icon = DuaIcons.CheckCircle2,
                    label = stringResource(R.string.chat_action_select),
                    onClick = onSelect,
                )
            }
            MessageActionRow(
                icon = DuaIcons.Trash2,
                label = stringResource(R.string.chat_action_delete),
                tint = scheme.error,
                onClick = onDelete,
            )
        }
    }
}

@Composable
private fun MessageActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = TeamilyShapes.card,
        color = Color.Transparent,
        modifier = Modifier.fillMaxWidth().minTouchTarget(),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.sm, vertical = spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            Text(text = label, style = DuaGenAITextStyles.rowTitle, color = tint)
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun PinnedMessagesSheet(
    pinned: List<SavedMessage>,
    onDismiss: () -> Unit,
    onJump: (SavedMessage) -> Unit,
    onUnpin: (SavedMessage) -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    DuaSheet(onDismissRequest = onDismiss) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.gutter, vertical = spacing.md)
                    .windowInsetsPadding(WindowInsets.navigationBars),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Text(
                text = stringResource(R.string.chat_pinned_sheet_title),
                style = DuaGenAITextStyles.cardTitle,
                color = scheme.onSurface,
                modifier = Modifier.semantics { heading() },
            )
            pinned.forEach { msg ->
                Surface(
                    onClick = { onJump(msg) },
                    shape = TeamilyShapes.card,
                    color = scheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, scheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth().minTouchTarget(),
                ) {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = spacing.md, vertical = spacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = msg.text.replace('\n', ' ').trim(),
                            style = DuaGenAITextStyles.snippet,
                            color = scheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        DuaTextButton(onClick = { onUnpin(msg) }, modifier = Modifier.minTouchTarget()) {
                            Text(stringResource(R.string.chat_action_unpin))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun ForwardTargetsSheet(
    targets: List<ai.duagenai.design.core.model.ConversationItem>,
    canChooseMode: Boolean = false,
    onDismiss: () -> Unit,
    onPick: (ai.duagenai.design.core.model.ConversationItem, Boolean) -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    var combine by remember { mutableStateOf(true) }
    DuaSheet(onDismissRequest = onDismiss) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.gutter, vertical = spacing.md)
                    .windowInsetsPadding(WindowInsets.navigationBars),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Text(
                text = stringResource(R.string.chat_forward_title),
                style = DuaGenAITextStyles.cardTitle,
                color = scheme.onSurface,
                modifier = Modifier.semantics { heading() },
            )
            if (canChooseMode) {
                DuaSegmentedControl(
                    segments =
                        listOf(
                            DuaSegment(label = stringResource(R.string.chat_forward_mode_combine)),
                            DuaSegment(label = stringResource(R.string.chat_forward_mode_one_by_one)),
                        ),
                    selectedIndex = if (combine) 0 else 1,
                    onSelect = { combine = it == 0 },
                    role = androidx.compose.ui.semantics.Role.RadioButton,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (targets.isEmpty()) {
                Text(
                    text = stringResource(R.string.chat_forward_empty),
                    style = DuaGenAITextStyles.meta,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = spacing.md),
                )
            } else {
                targets.take(20).forEach { target ->
                    Surface(
                        onClick = { onPick(target, combine) },
                        shape = TeamilyShapes.card,
                        color = scheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, scheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth().minTouchTarget(),
                    ) {
                        Text(
                            text = shownChatTitle(target),
                            style = DuaGenAITextStyles.rowTitle,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.md),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun MemoryPickerSheet(
    memories: List<MemoryItem>,
    attachedIds: Set<String>,
    onToggleMemory: (MemoryItem, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    var query by remember { mutableStateOf("") }
    val filtered =
        remember(memories, query) {
            val needle = query.trim()
            if (needle.isEmpty()) {
                memories
            } else {
                memories.filter {
                    it.title.contains(needle, ignoreCase = true) ||
                        it.summary.contains(needle, ignoreCase = true) ||
                        it.topic.contains(needle, ignoreCase = true)
                }
            }
        }
    DuaSheet(onDismissRequest = onDismiss) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.gutter, vertical = spacing.md)
                    .windowInsetsPadding(WindowInsets.navigationBars),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Text(
                text = stringResource(R.string.chat_attach_memory_title),
                style = DuaGenAITextStyles.cardTitle,
                color = scheme.onSurface,
                modifier = Modifier.semantics { heading() },
            )
            DuaSearchField(
                query = query,
                onQueryChange = { query = it },
                placeholder = stringResource(R.string.chat_attach_memory_search),
                modifier = Modifier.fillMaxWidth(),
            )
            if (filtered.isEmpty()) {
                Text(
                    text = stringResource(R.string.chat_attach_memory_empty),
                    style = DuaGenAITextStyles.meta,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = spacing.md),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    items(filtered, key = { it.id }) { memory ->
                        val attached = memory.id in attachedIds
                        Surface(
                            onClick = { onToggleMemory(memory, attached) },
                            shape = TeamilyShapes.card,
                            color = if (attached) scheme.primaryContainer else scheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, if (attached) scheme.primary else scheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth().minTouchTarget().testTag("attach_memory_${memory.id}"),
                        ) {
                            Row(
                                modifier =
                                    Modifier.fillMaxWidth().padding(
                                        horizontal = spacing.md,
                                        vertical = spacing.sm,
                                    ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = memory.title,
                                        style = DuaGenAITextStyles.rowTitle,
                                        color = scheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val preview = memory.summary.ifBlank { memory.body }
                                    if (preview.isNotBlank()) {
                                        Text(
                                            text = preview,
                                            style = DuaGenAITextStyles.meta,
                                            color = scheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                if (attached) {
                                    Icon(
                                        imageVector = DuaIcons.Check,
                                        contentDescription = null,
                                        tint = teamilyPalette().accentText,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun chatAgentModeOptions(): List<AgentModeOption> =
    listOf(
        AgentModeOption(
            ChatModes.AUTO,
            stringResource(R.string.chat_agent_mode_auto),
            stringResource(R.string.chat_agent_mode_auto_summary),
        ),
        AgentModeOption(
            ChatModes.INSTANT,
            stringResource(R.string.chat_agent_mode_instant),
            stringResource(R.string.chat_agent_mode_instant_summary),
        ),
        AgentModeOption(
            ChatModes.AGENTIC,
            stringResource(R.string.chat_agent_mode_agentic),
            stringResource(R.string.chat_agent_mode_agentic_summary),
        ),
    )

@Composable
internal fun chatThinkingLevelOptions(): List<AgentModeOption> =
    listOf(
        AgentModeOption(
            "",
            stringResource(R.string.chat_thinking_level_auto),
            stringResource(R.string.chat_thinking_level_auto_summary),
        ),
        AgentModeOption(
            ChatThinkingLevels.LOW,
            stringResource(R.string.chat_thinking_level_low),
            stringResource(R.string.chat_thinking_level_low_summary),
        ),
        AgentModeOption(
            ChatThinkingLevels.MEDIUM,
            stringResource(R.string.chat_thinking_level_medium),
            stringResource(R.string.chat_thinking_level_medium_summary),
        ),
        AgentModeOption(
            ChatThinkingLevels.HIGH,
            stringResource(R.string.chat_thinking_level_high),
            stringResource(R.string.chat_thinking_level_high_summary),
        ),
    )

@Composable
internal fun ChatComposerSheetsHost(
    sheet: ComposerSheet,
    onSheetChange: (ComposerSheet) -> Unit,
    uiState: ChatUiState,
    draftState: TextFieldState,
    agentModeOptions: List<AgentModeOption>,
    thinkingLevelOptions: List<AgentModeOption>,
    enabledSkillIds: Set<String>,
    onToggleSkill: (String) -> Unit,
    dynamicSkills: List<SkillItem>?,
    quickSkillsSheet: (@Composable (onDismiss: () -> Unit) -> Unit)?,
    attachments: ChatAttachmentLaunchers,
    onOpenCreate: ((String) -> Unit)?,
    onOpenVoiceLive: () -> Unit,
    onStartVoiceNote: () -> Unit,
    onOpenAgentCatalog: () -> Unit,
    onOpenAutomations: () -> Unit,
    onLoadConnectors: () -> Unit,
    onAddContextChip: (String) -> Unit,
    onOpenAttachMemory: () -> Unit,
    onSelectMode: (String) -> Unit,
    onSelectThinkingLevel: (String?) -> Unit,
    onShowComingSoon: () -> Unit,
    onSelectEngineRuntime: (EngineRuntime?) -> Unit = {},
    readingMode: ReadingMode = ReadingMode.Default,
    onSelectReadingMode: ((ReadingMode) -> Unit)? = null,
) {
    val automatePrompts =
        mapOf(
            "meeting_reminder" to stringResource(R.string.quick_actions_prompt_meeting_reminder),
            "daily_brief" to stringResource(R.string.quick_actions_prompt_daily_brief),
            "expert_research" to stringResource(R.string.quick_actions_prompt_expert_research),
            "drive_goal" to stringResource(R.string.quick_actions_prompt_drive_goal),
        )
    val contextLabels =
        mapOf(
            "memory" to stringResource(R.string.quick_actions_memory),
            "recall" to stringResource(R.string.quick_actions_recall),
        )
    LaunchedEffect(sheet) { if (sheet == ComposerSheet.Mcp) onLoadConnectors() }
    when (sheet) {
        ComposerSheet.Plus -> {
            ComposerPlusSheet(
                onOpenSkills = { onSheetChange(ComposerSheet.Skills) },
                onOpenMcp = { onSheetChange(ComposerSheet.Mcp) },
                onDismiss = { onSheetChange(ComposerSheet.None) },
                onOpenCreate = { key ->
                    onSheetChange(ComposerSheet.None)
                    onOpenCreate?.invoke(key)
                },
                onUpload = {
                    onSheetChange(ComposerSheet.None)
                    attachments.launchDocumentPicker()
                },
                onPhotos = {
                    onSheetChange(ComposerSheet.None)
                    attachments.launchPhotoPicker()
                },
                onCamera = {
                    onSheetChange(ComposerSheet.None)
                    attachments.launchCameraCapture()
                },
                onVideos = {
                    onSheetChange(ComposerSheet.None)
                    attachments.launchVideoPicker()
                },
                onVoiceCall = {
                    onSheetChange(ComposerSheet.None)
                    onOpenVoiceLive()
                },
                onVoiceNote = {
                    onSheetChange(ComposerSheet.None)
                    onStartVoiceNote()
                },
                onExploreMore = {
                    onSheetChange(ComposerSheet.None)
                    onOpenAgentCatalog()
                },
                onAllAutomations = {
                    onSheetChange(ComposerSheet.None)
                    onOpenAutomations()
                },
                onAutomate = { key ->
                    onSheetChange(ComposerSheet.None)
                    val prompt = automatePrompts[key]
                    if (prompt != null) {
                        draftState.edit { replace(0, length, prompt) }
                    } else {
                        onShowComingSoon()
                    }
                },
                onContext =
                    if (uiState.isOfficialAgent) {
                        { key ->
                            onSheetChange(ComposerSheet.None)
                            val chip = contextLabels[key]
                            // Memory / Recall reach Dua AI's engine only (`contextActions`); elsewhere they would do nothing.
                            if (chip != null) {
                                if (chip !in uiState.contextChips) onAddContextChip(chip)
                            } else {
                                onShowComingSoon()
                            }
                        }
                    } else {
                        null
                    },
                onAttachMemory =
                    if (uiState.isOfficialAgent) {
                        {
                            onSheetChange(ComposerSheet.None)
                            onOpenAttachMemory()
                        }
                    } else {
                        null
                    },
            )
        }

        ComposerSheet.Skills -> {
            ComposerSkillsSheet(
                enabledSkillIds = enabledSkillIds,
                onToggleSkill = onToggleSkill,
                onDismiss = { onSheetChange(ComposerSheet.None) },
                skills = dynamicSkills ?: uiState.remoteSkills,
            )
        }

        ComposerSheet.QuickSkills -> {
            quickSkillsSheet?.invoke { onSheetChange(ComposerSheet.None) }
        }

        ComposerSheet.Mcp -> {
            ComposerMcpSheet(
                connectors = uiState.connectors.orEmpty(),
                emptyNote =
                    stringResource(
                        when (uiState.connectorsLoadState) {
                            ConnectorsLoadState.SignedOut -> R.string.plugins_sign_in

                            ConnectorsLoadState.Failed -> R.string.plugins_load_failed

                            ConnectorsLoadState.Idle,
                            ConnectorsLoadState.Loading,
                            -> R.string.plugins_loading

                            ConnectorsLoadState.Loaded -> R.string.mcp_none_configured
                        },
                    ),
                onRetry =
                    if (uiState.connectorsLoadState == ConnectorsLoadState.Failed) {
                        onLoadConnectors
                    } else {
                        null
                    },
                onDismiss = { onSheetChange(ComposerSheet.None) },
            )
        }

        ComposerSheet.AgentMode -> {
            ComposerAgentModeSheet(
                options = agentModeOptions,
                selected = uiState.selectedMode,
                onSelect = { mode ->
                    onSheetChange(ComposerSheet.None)
                    onSelectMode(mode)
                },
                onDismiss = { onSheetChange(ComposerSheet.None) },
                thinkingOptions = thinkingLevelOptions,
                selectedThinkingLevel = uiState.selectedThinkingLevel,
                onSelectThinkingLevel = onSelectThinkingLevel,
                selectedEngineRuntime = uiState.effectiveEngineRuntime,
                onSelectEngineRuntime = { runtime -> onSelectEngineRuntime(runtime) },
                readingMode = readingMode,
                onSelectReadingMode = onSelectReadingMode,
            )
        }

        ComposerSheet.None -> {
            Unit
        }
    }
}
