package ai.duagenai.design.core.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.frostedChromeShadow
import ai.duagenai.design.core.designsystem.frostedGlass
import ai.duagenai.design.core.designsystem.rememberReduceMotion
import ai.duagenai.design.core.designsystem.teamilyPalette
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.CapturedAnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The chat composer ("Dua app design (Dua Warm)"): one frosted capsule holding `+` ·
 * the field (growing to 7 lines) · optional prompt-enhance wand · Dictate ·
 * Voice / Send / Stop. Send is the primary accent circle
 * (`MaterialTheme.colorScheme.primary`); Voice and Stop are action-ink circles.
 *
 * The agent-mode chip and the Prompts chip sit in a row above the capsule, only
 * while the field holds text; an empty composer is the capsule alone. Every
 * control keeps a 48dp target. While a reply streams, a short progress line runs
 * inside the capsule's top, centred so it stays clear of the round ends. When
 * the draft spans multiple lines or holds context chips, the capsule corners
 * soften to the card radius (22dp).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ChatBar(
    state: TextFieldState,
    modifier: Modifier = Modifier,
    hasMessages: Boolean = false,
    onSend: () -> Unit = {},
    placeholder: String = "",
    enabled: Boolean = true,
    onAttachClick: () -> Unit = {},
    onDictateClick: () -> Unit = {},
    onVoiceMessageClick: () -> Unit = {},
    voiceContentDescription: String? = null,
    /** A reply is in flight. With [onStop] the trailing control becomes Stop. */
    sending: Boolean = false,
    onStop: (() -> Unit)? = null,
    contextChips: List<String> = emptyList(),
    attachmentThumbnails: Map<String, ImageBitmap> = emptyMap(),
    onDismissChip: (String) -> Unit = {},
    /** Non-null shows the Prompts chip above the bar while there is text; it opens the Quick Skills sheet. */
    onSkillsClick: (() -> Unit)? = null,
    /** Non-null shows the agent-mode chip above the bar while there is text. */
    onAgentModeClick: (() -> Unit)? = null,
    /** Non-null shows the prompt-enhance wand when text is present and idle. */
    onEnhanceClick: (() -> Unit)? = null,
    enhancingPrompt: Boolean = false,
    /** The agent-mode chip's text (Auto, Instant, Agentic); null shows "Auto". */
    agentModeLabel: String? = null,
) {
    val palette = teamilyPalette()
    val reduceMotion = rememberReduceMotion()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val haptics = rememberDuaHaptics()

    val attachCd = stringResource(R.string.chat_attach_cd)
    val dictateCd = stringResource(R.string.chat_dictate_cd)
    val sendCd = stringResource(R.string.chat_send_cd)
    val stopCd = stringResource(R.string.chat_stop_cd)
    val skillsCd = stringResource(R.string.skill_library_open_cd)
    val agentModeCd = stringResource(R.string.chat_agent_mode_cd)
    val modeLabel = agentModeLabel ?: stringResource(R.string.chat_agent_mode_auto)
    val enhanceCd = stringResource(R.string.chat_enhance_prompt_cd)
    val voiceCd = voiceContentDescription ?: stringResource(R.string.voice_note_cd)

    val hasText by remember(state) {
        computedStateOf { state.text.isNotBlank() }
    }
    val hasNewline by remember(state) {
        computedStateOf { state.text.contains('\n') }
    }
    val hasSendableContent = hasText || contextChips.isNotEmpty()
    val canSend = enabled && hasSendableContent && !sending
    val showStop = sending && onStop != null

    // Enter sends while the draft is one line; once it wraps or holds a
    // newline, Enter adds a line and the Send button sends.
    var lineCount by remember(state) { mutableIntStateOf(1) }
    val isMultiLine = lineCount > 1 || hasNewline

    val scrollState = rememberScrollState()
    var isFocused by remember { mutableStateOf(false) }

    val inputCd = placeholder.ifBlank { stringResource(R.string.chat_input_cd) }
    val resolvedPlaceholder =
        when {
            placeholder.isNotBlank() -> placeholder
            !hasMessages && !sending && isFocused -> stringResource(R.string.chat_placeholder_empty_focused)
            !hasMessages && !sending -> stringResource(R.string.chat_placeholder_empty)
            else -> stringResource(R.string.chat_placeholder_active)
        }

    fun handleSend() {
        if (!canSend) return
        haptics.confirm()
        onSend()
        focusManager.clearFocus()
        keyboardController?.hide()
    }

    val bodyStyle = DuaGenAITextStyles.chatRowTitle

    val fieldContent: @Composable (Modifier) -> Unit = { fieldModifier ->
        BasicTextField(
            state = state,
            modifier =
                fieldModifier
                    .semantics { contentDescription = inputCd }
                    .onFocusChanged { isFocused = it.isFocused },
            enabled = enabled,
            scrollState = scrollState,
            textStyle =
                bodyStyle.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                    lineHeightStyle =
                        LineHeightStyle(
                            alignment = LineHeightStyle.Alignment.Center,
                            trim = LineHeightStyle.Trim.None,
                            mode = LineHeightStyle.Mode.PerLine,
                        ),
                ),
            lineLimits =
                TextFieldLineLimits.MultiLine(
                    minHeightInLines = 1,
                    maxHeightInLines = 7,
                ),
            // The accent ink, not primary: primary is 2.6:1 on the dark glass.
            cursorBrush = SolidColor(palette.accentText),
            keyboardOptions =
                KeyboardOptions(
                    imeAction = if (isMultiLine) ImeAction.Default else ImeAction.Send,
                ),
            onKeyboardAction = { handleSend() },
            onTextLayout = { getResult ->
                getResult()?.let { lineCount = it.lineCount }
            },
            decorator = { innerTextField ->
                // A 48dp-tall box, so a tap anywhere on the first row
                // lands in the field and places the cursor.
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (state.text.isEmpty()) {
                        Text(
                            text = resolvedPlaceholder,
                            style = bodyStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    innerTextField()
                }
            },
        )
    }

    val trailingControl: @Composable () -> Unit = {
        val actionSource = remember { MutableInteractionSource() }
        val trailing =
            when {
                showStop -> TrailingAction.Stop
                hasSendableContent -> TrailingAction.Send
                else -> TrailingAction.Voice
            }
        AnimatedContent(
            targetState = trailing,
            transitionSpec = {
                if (reduceMotion) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    fadeIn(tween(150)) togetherWith fadeOut(tween(150))
                }
            },
            label = "PrimaryActionTransition",
        ) { target ->
            val (cd, clickEnabled, onClick) =
                when (target) {
                    TrailingAction.Stop -> {
                        Triple(
                            stopCd,
                            true,
                            {
                                haptics.reject()
                                onStop?.invoke()
                                Unit
                            },
                        )
                    }

                    TrailingAction.Send -> {
                        Triple(sendCd, canSend, { handleSend() })
                    }

                    TrailingAction.Voice -> {
                        Triple(
                            voiceCd,
                            enabled,
                            {
                                haptics.virtualKey()
                                onVoiceMessageClick()
                            },
                        )
                    }
                }
            Box(
                modifier =
                    Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(
                            enabled = clickEnabled,
                            interactionSource = actionSource,
                            indication = null,
                            role = Role.Button,
                            onClick = onClick,
                        ).semantics { contentDescription = cd },
                contentAlignment = Alignment.Center,
            ) {
                val (fill, ink, glyph) =
                    when (target) {
                        TrailingAction.Stop -> {
                            Triple(
                                palette.actionBlack,
                                palette.onAction,
                                DuaIcons.Square,
                            )
                        }

                        TrailingAction.Send -> {
                            Triple(
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.onPrimary,
                                DuaIcons.ArrowUp,
                            )
                        }

                        // Off, it is a faded glyph like its neighbours, with no solid circle that asks for a tap.
                        TrailingAction.Voice -> {
                            Triple(
                                if (enabled) palette.actionBlack else Color.Transparent,
                                if (enabled) palette.onAction else composerIconTint(enabled = false),
                                DuaIcons.AudioLines,
                            )
                        }
                    }
                Box(
                    modifier =
                        Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(fill)
                            .indication(actionSource, LocalIndication.current),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = glyph,
                        contentDescription = null,
                        tint = ink,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }

    val enhanceButton: @Composable () -> Unit = {
        if (!sending && onEnhanceClick != null && hasText) {
            ComposerIconButton(
                icon = DuaIcons.WandSparkles,
                contentDescription = enhanceCd,
                enabled = enabled && !enhancingPrompt,
                faded = !enabled,
                onClick = {
                    haptics.virtualKey()
                    onEnhanceClick()
                },
            )
        }
    }

    Column(modifier = modifier.imePadding().fillMaxWidth()) {
        AnimatedVisibility(
            visible = hasText && (onAgentModeClick != null || onSkillsClick != null),
            enter = if (reduceMotion) EnterTransition.None else fadeIn() + expandVertically(),
            exit = if (reduceMotion) ExitTransition.None else fadeOut() + shrinkVertically(),
        ) {
            Row(
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (onAgentModeClick != null) {
                    ComposerChip(
                        label = modeLabel,
                        contentDescription = agentModeCd,
                        enabled = enabled,
                        onClick = {
                            haptics.virtualKey()
                            onAgentModeClick()
                        },
                        trailingIcon = DuaIcons.ChevronDown,
                    )
                }
                if (onSkillsClick != null) {
                    ComposerChip(
                        label = stringResource(R.string.chat_prompts_chip),
                        contentDescription = skillsCd,
                        enabled = enabled,
                        onClick = {
                            haptics.virtualKey()
                            onSkillsClick()
                        },
                        leadingIcon = DuaIcons.Sparkles,
                        accent = true,
                    )
                }
            }
        }
        val expandCorners = isMultiLine || contextChips.isNotEmpty()
        val cornerRadius by animateDpAsState(
            targetValue = if (expandCorners) 22.dp else 29.dp,
            animationSpec = if (reduceMotion) snap() else spring(stiffness = Spring.StiffnessMediumLow),
            label = "ComposerCornerRadius",
        )
        val composerShape = RoundedCornerShape(cornerRadius)
        Surface(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = LocalDuaGenAISpacing.current.gutter)
                    .testTag("chat_bar_capsule")
                    .frostedChromeShadow(composerShape)
                    .frostedGlass(composerShape),
            shape = composerShape,
            color = Color.Transparent,
            shadowElevation = 0.dp,
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .animateContentSize(
                            if (reduceMotion) snap() else spring(stiffness = Spring.StiffnessMediumLow),
                        ),
            ) {
                AnimatedVisibility(
                    visible = sending,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                    enter = if (reduceMotion) EnterTransition.None else expandVertically() + fadeIn(),
                    exit = if (reduceMotion) ExitTransition.None else shrinkVertically() + fadeOut(),
                ) {
                    // A third of the width, centred, so it stays clear of the rounded corners.
                    Box(
                        modifier =
                            Modifier
                                .padding(top = LocalDuaGenAISpacing.current.xs)
                                .fillMaxWidth(1f / 3f)
                                .testTag("chat_bar_streaming_line"),
                    ) {
                        if (reduceMotion) {
                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(CircleShape)
                                        .background(palette.accentText),
                            )
                        } else {
                            LinearWavyProgressIndicator(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(CircleShape),
                                color = palette.accentText,
                                trackColor = Color.Transparent,
                            )
                        }
                    }
                }

                CapturedAnimatedVisibility(
                    visible = contextChips.isNotEmpty(),
                    enter = if (reduceMotion) EnterTransition.None else fadeIn() + expandVertically(),
                    exit = if (reduceMotion) ExitTransition.None else shrinkVertically() + fadeOut(),
                ) {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(start = 16.dp, end = 16.dp, top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        contextChips.forEach { chipText ->
                            val removeCd = stringResource(R.string.chat_remove_chip_cd, chipText)
                            val thumbnail = attachmentThumbnails[chipText]
                            if (thumbnail != null) {
                                val removeInteraction = remember { MutableInteractionSource() }
                                Box(
                                    modifier =
                                        Modifier
                                            .size(64.dp)
                                            .testTag("chat_attachment_thumbnail"),
                                ) {
                                    Surface(
                                        shape = TeamilyShapes.md,
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        border = BorderStroke(1.dp, palette.borderStrong),
                                        modifier = Modifier.fillMaxSize(),
                                    ) {
                                        Image(
                                            bitmap = thumbnail,
                                            contentDescription = chipText,
                                            contentScale = ContentScale.Crop,
                                            modifier =
                                                Modifier
                                                    .fillMaxSize()
                                                    .clip(TeamilyShapes.md),
                                        )
                                    }
                                    Box(
                                        modifier =
                                            Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(4.dp)
                                                .touchTarget48(
                                                    Modifier
                                                        .clickable(
                                                            enabled = enabled,
                                                            interactionSource = removeInteraction,
                                                            indication = null,
                                                            role = Role.Button,
                                                            onClick = {
                                                                haptics.virtualKey()
                                                                onDismissChip(chipText)
                                                            },
                                                        ).semantics { contentDescription = removeCd },
                                                ).size(22.dp)
                                                .clip(CircleShape)
                                                .background(palette.actionBlack)
                                                .indication(removeInteraction, LocalIndication.current),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = DuaIcons.X,
                                            contentDescription = null,
                                            tint = palette.onAction,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                }
                            } else {
                                Surface(
                                    onClick = {
                                        haptics.virtualKey()
                                        onDismissChip(chipText)
                                    },
                                    enabled = enabled,
                                    shape = TeamilyShapes.md,
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    border = BorderStroke(1.dp, palette.borderStrong),
                                    modifier = Modifier.semantics { contentDescription = removeCd },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            imageVector = DuaIcons.Paperclip,
                                            contentDescription = null,
                                            tint = palette.accentText,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = chipText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Icon(
                                            imageVector = DuaIcons.X,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(4.dp)
                            .heightIn(min = 50.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    ComposerIconButton(
                        icon = DuaIcons.Plus,
                        contentDescription = attachCd,
                        enabled = enabled,
                        onClick = {
                            haptics.virtualKey()
                            onAttachClick()
                        },
                        iconSize = 21.dp,
                    )
                    fieldContent(
                        Modifier
                            .weight(1f)
                            .heightIn(max = 188.dp)
                            .padding(horizontal = 4.dp),
                    )
                    enhanceButton()
                    if (!sending) {
                        ComposerIconButton(
                            icon = DuaIcons.Mic,
                            contentDescription = dictateCd,
                            enabled = enabled,
                            onClick = {
                                haptics.virtualKey()
                                onDictateClick()
                            },
                            iconSize = 20.dp,
                        )
                    }
                    trailingControl()
                }
            }
        }
    }
}

/** One 40dp pill above the composer (48dp touch): the agent mode or the saved prompts. */
@Composable
private fun ComposerChip(
    label: String,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    accent: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val ink = if (accent) teamilyPalette().accentText else scheme.onSurface
    Box(
        modifier =
            Modifier
                .heightIn(min = 48.dp)
                .clip(CircleShape)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier =
                Modifier
                    .heightIn(min = 40.dp)
                    .background(scheme.surface, CircleShape)
                    .border(1.dp, scheme.outline, CircleShape)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (leadingIcon != null) {
                Icon(leadingIcon, contentDescription = null, tint = ink, modifier = Modifier.size(16.dp))
            }
            Text(text = label, style = MaterialTheme.typography.bodySmall, color = ink)
            if (trailingIcon != null) {
                Icon(trailingIcon, contentDescription = null, tint = ink, modifier = Modifier.size(16.dp))
            }
        }
    }
}

/** A composer icon's ink, faded while the composer is off (Material's 38% for disabled content). */
@Composable
private fun composerIconTint(enabled: Boolean): Color =
    MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.38f)

/** One 48dp toolbar button with a bare glyph, as in the Teamily composer. */
@Composable
private fun ComposerIconButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
    iconSize: Dp = 22.dp,
    faded: Boolean = !enabled,
) {
    Box(
        modifier =
            Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = composerIconTint(enabled = !faded),
            modifier = Modifier.size(iconSize),
        )
    }
}

/**
 * String-controlled overload for callers holding external string state and previews.
 */
@Composable
fun ChatBar(
    value: String,
    modifier: Modifier = Modifier,
    onValueChange: (String) -> Unit = {},
    hasMessages: Boolean = false,
    onSend: () -> Unit = {},
    placeholder: String = "",
    enabled: Boolean = true,
    onAttachClick: () -> Unit = {},
    onDictateClick: () -> Unit = {},
    onVoiceMessageClick: () -> Unit = {},
    voiceContentDescription: String? = null,
    sending: Boolean = false,
    onStop: (() -> Unit)? = null,
    contextChips: List<String> = emptyList(),
    attachmentThumbnails: Map<String, ImageBitmap> = emptyMap(),
    onDismissChip: (String) -> Unit = {},
    onSkillsClick: (() -> Unit)? = null,
    onAgentModeClick: (() -> Unit)? = null,
) {
    val state = rememberTextFieldState(initialText = value)
    val currentValue by rememberUpdatedState(value)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    var lastEmittedValue by remember { mutableStateOf(value) }

    LaunchedEffect(value) {
        if (value != lastEmittedValue && state.text.toString() != value) {
            state.edit { replace(0, length, value) }
        }
        lastEmittedValue = value
    }
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }
            .collect { newText ->
                lastEmittedValue = newText
                if (newText != currentValue) {
                    currentOnValueChange(newText)
                }
            }
    }
    ChatBar(
        state = state,
        hasMessages = hasMessages,
        onSend = onSend,
        placeholder = placeholder,
        enabled = enabled,
        onAttachClick = onAttachClick,
        onDictateClick = onDictateClick,
        onVoiceMessageClick = onVoiceMessageClick,
        voiceContentDescription = voiceContentDescription,
        modifier = modifier,
        sending = sending,
        onStop = onStop,
        contextChips = contextChips,
        attachmentThumbnails = attachmentThumbnails,
        onDismissChip = onDismissChip,
        onSkillsClick = onSkillsClick,
        onAgentModeClick = onAgentModeClick,
    )
}

/**
 * Speech-to-text for a composer's Dictate button, shared by the chat thread and
 * Dua home. Returns the action to run on tap: it opens the system recognizer,
 * hands the first result to [onSpoken], and calls [onUnavailable] when the phone
 * has no recognizer.
 */
@Composable
fun rememberDictation(
    onSpoken: (String) -> Unit,
    onUnavailable: () -> Unit,
): () -> Unit {
    val prompt = stringResource(R.string.voice_dictate_prompt)
    val currentOnSpoken by rememberUpdatedState(onSpoken)
    val currentOnUnavailable by rememberUpdatedState(onUnavailable)
    val launcher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.StartActivityForResult(),
        ) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
                if (!spoken.isNullOrBlank()) currentOnSpoken(spoken)
            }
        }
    return remember(launcher, prompt) {
        {
            val intent =
                Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_PROMPT, prompt)
                }
            try {
                launcher.launch(intent)
            } catch (_: ActivityNotFoundException) {
                currentOnUnavailable()
            } catch (_: Exception) {
                currentOnUnavailable()
            }
        }
    }
}

/** The chat bar's single trailing control. */
private enum class TrailingAction { Voice, Send, Stop }

@Preview(name = "Light Idle (Empty)", showBackground = true)
@Composable
private fun ChatBarLightIdleEmptyPreview() =
    DuaGenAITheme(darkTheme = false) {
        Box(Modifier.padding(vertical = 16.dp)) {
            ChatBar(value = "", hasMessages = false)
        }
    }

@Preview(name = "Light Streaming", showBackground = true)
@Composable
private fun ChatBarLightStreamingPreview() =
    DuaGenAITheme(darkTheme = false) {
        Box(Modifier.padding(vertical = 16.dp)) {
            ChatBar(value = "", hasMessages = true, sending = true)
        }
    }

@Preview(name = "Dark Streaming", showBackground = true)
@Composable
private fun ChatBarDarkStreamingPreview() =
    DuaGenAITheme(darkTheme = true) {
        Box(Modifier.padding(vertical = 16.dp)) {
            ChatBar(value = "", hasMessages = true, sending = true)
        }
    }

@Preview(name = "Light Typing (Single-line)", showBackground = true)
@Composable
private fun ChatBarLightTypingSingleLinePreview() =
    DuaGenAITheme(darkTheme = false) {
        Box(Modifier.padding(vertical = 16.dp)) {
            ChatBar(value = "Fix P1, P2 and P3 in one PR", hasMessages = true)
        }
    }

@Preview(name = "Light Multi-Line Expanded (6+ lines)", showBackground = true)
@Composable
private fun ChatBarLightMultiLineExpandedPreview() =
    DuaGenAITheme(darkTheme = false) {
        val sampleText =
            """
            governance_proposal.md
            docs/pipeline/AI_backgrounds.md
            (already drafted earlier)
            /docs/proposals/
            PROPOSAL_SAMPLE.md
            Tell me which of these to prepare and whether you'll create the repo (then I'll push) or want the raw files to upload yourself.
            """.trimIndent()
        Box(Modifier.padding(vertical = 16.dp)) {
            ChatBar(value = sampleText, hasMessages = true)
        }
    }

@Preview(name = "Dark Idle (Empty)", showBackground = true)
@Composable
private fun ChatBarDarkIdleEmptyPreview() =
    DuaGenAITheme(darkTheme = true) {
        Box(Modifier.padding(vertical = 16.dp)) {
            ChatBar(value = "", hasMessages = false)
        }
    }
