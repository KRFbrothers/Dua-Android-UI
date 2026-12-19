package ai.duagenai.design.core.ui

import ai.duagenai.design.R
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.TeamilySansFontFamily
import ai.duagenai.design.core.designsystem.teamilyPalette
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.CapturedAnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The chat composer, shaped as Dua-Duet `DuaComposerBar` (owner decision
 * 19 Dec 2026): one 58dp frosted capsule with a hairline and a soft lift,
 * holding `+` · optional agent-mode chip · the field (growing to 7 lines) ·
 * optional prompt-enhance wand · Dictate · Voice / Send / Stop. Send is a
 * Brand Clay circle; Voice and Stop are action-ink circles.
 *
 * The Skills sparkle sits where Dua-Duet has its Thinking toggle, right after
 * `+`. Every control keeps a 48dp target; the agent-mode chip only shows when
 * the field still keeps room, so a narrow phone never squeezes a button. While
 * a reply streams, a wavy progress line runs along the capsule's top.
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
    onDismissChip: (String) -> Unit = {},
    /** Non-null shows the Skills sparkle after `+`; it opens the Quick Skills sheet. */
    onSkillsClick: (() -> Unit)? = null,
    /** Non-null shows the agent-mode chip after `+`. */
    onAgentModeClick: (() -> Unit)? = null,
    /** Non-null shows the prompt-enhance wand when text is present and idle. */
    onEnhanceClick: (() -> Unit)? = null,
    enhancingPrompt: Boolean = false,
    /** The agent-mode chip's text (Auto, Instant, Agentic); null shows "Auto". */
    agentModeLabel: String? = null,
) {
    val palette = teamilyPalette()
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
    val hasSendableContent = hasText || contextChips.isNotEmpty()
    val canSend = enabled && hasSendableContent && !sending
    val showStop = sending && onStop != null

    // Enter sends while the draft is one line; once it wraps or holds a
    // newline, Enter adds a line and the Send button sends.
    var lineCount by remember(state) { mutableIntStateOf(1) }
    val isMultiLine = lineCount > 1 || state.text.contains('\n')

    val scrollState = rememberScrollState()
    var isFocused by remember { mutableStateOf(false) }

    val resolvedPlaceholder = when {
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

    val bodyStyle = DuaGenAITextStyles.bubble.copy(
        fontFamily = TeamilySansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    )

    val fieldContent: @Composable (Modifier) -> Unit = { fieldModifier ->
            BasicTextField(
                state = state,
                modifier = fieldModifier
                    .onFocusChanged { isFocused = it.isFocused },
                enabled = enabled,
                scrollState = scrollState,
                textStyle = bodyStyle.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                    lineHeightStyle = LineHeightStyle(
                        alignment = LineHeightStyle.Alignment.Center,
                        trim = LineHeightStyle.Trim.None,
                        mode = LineHeightStyle.Mode.PerLine,
                    ),
                ),
                lineLimits = TextFieldLineLimits.MultiLine(
                    minHeightInLines = 1,
                    maxHeightInLines = 7,
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(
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
                        modifier = Modifier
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

    val modeChip: @Composable () -> Unit = chip@{
        val onModeClick = onAgentModeClick ?: return@chip
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .clip(CircleShape)
                                .clickable(enabled = enabled, role = Role.Button, onClick = onModeClick)
                                .semantics { contentDescription = agentModeCd }
                                .padding(horizontal = 4.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(
                                modifier = Modifier
                                    .height(32.dp)
                                    .clip(CircleShape)
                                    .background(palette.composerChip)
                                    .padding(start = 10.dp, end = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = modeLabel,
                                    style = bodyStyle.copy(fontSize = 15.sp),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                )
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }

    }

    val trailingControl: @Composable () -> Unit = {
                    val actionSource = remember { MutableInteractionSource() }
                    val trailing = when {
                        showStop -> TrailingAction.Stop
                        hasSendableContent -> TrailingAction.Send
                        else -> TrailingAction.Voice
                    }
                    AnimatedContent(
                        targetState = trailing,
                        transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(150)) },
                        label = "PrimaryActionTransition",
                    ) { target ->
                        val (cd, clickEnabled, onClick) = when (target) {
                            TrailingAction.Stop -> Triple(
                                stopCd,
                                true,
                                {
                                    haptics.reject()
                                    onStop?.invoke()
                                    Unit
                                },
                            )
                            TrailingAction.Send -> Triple(sendCd, canSend, { handleSend() })
                            TrailingAction.Voice -> Triple(
                                voiceCd,
                                enabled,
                                {
                                    haptics.virtualKey()
                                    onVoiceMessageClick()
                                },
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(
                                    enabled = clickEnabled,
                                    interactionSource = actionSource,
                                    indication = null,
                                    role = Role.Button,
                                    onClick = onClick,
                                )
                                .semantics { contentDescription = cd },
                            contentAlignment = Alignment.Center,
                        ) {
                            val (fill, ink, glyph) = when (target) {
                                TrailingAction.Stop -> Triple(
                                    palette.actionBlack,
                                    palette.onAction,
                                    Icons.Rounded.Stop,
                                )
                                TrailingAction.Send -> Triple(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.onPrimary,
                                    Icons.AutoMirrored.Rounded.Send,
                                )
                                TrailingAction.Voice -> Triple(
                                    palette.actionBlack,
                                    palette.onAction,
                                    Icons.Rounded.GraphicEq,
                                )
                            }
                            Box(
                                modifier = Modifier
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
                icon = Icons.Outlined.AutoFixHigh,
                contentDescription = enhanceCd,
                enabled = enabled && !enhancingPrompt,
                onClick = {
                    haptics.virtualKey()
                    onEnhanceClick()
                },
            )
        }
    }

    Surface(
        modifier = modifier
            .imePadding()
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
        shape = CircleShape,
        color = palette.bgGlass,
        border = BorderStroke(LocalDuaGenAISizes.current.strokeThin, palette.border),
        shadowElevation = LocalDuaGenAISizes.current.chromeShadow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow)),
        ) {
            AnimatedVisibility(
                visible = sending,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                LinearWavyProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(TeamilyShapes.sheetTop),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = Color.Transparent,
                )
            }

            CapturedAnimatedVisibility(
                visible = contextChips.isNotEmpty(),
                enter = fadeIn() + expandVertically(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(start = 16.dp, end = 16.dp, top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    contextChips.forEach { chipText ->
                        val removeCd = stringResource(R.string.chat_remove_chip_cd, chipText)
                        Surface(
                            onClick = { onDismissChip(chipText) },
                            enabled = enabled,
                            shape = TeamilyShapes.md,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                            modifier = Modifier.semantics { contentDescription = removeCd },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AttachFile,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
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
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }

            BoxWithConstraints(Modifier.fillMaxWidth().padding(4.dp)) {
            val touch = 48.dp
            val buttons = 2 + // `+` and the trailing action
                (if (onSkillsClick != null) 1 else 0) +
                (if (!sending) 1 else 0) +
                (if (!sending && onEnhanceClick != null && hasText) 1 else 0)
            // The chip (~100dp) joins only while the field keeps 96dp.
            val showAgentMode = onAgentModeClick != null &&
                touch * buttons + 100.dp + 96.dp <= maxWidth
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ComposerIconButton(
                    icon = Icons.Rounded.Add,
                    contentDescription = attachCd,
                    enabled = enabled,
                    onClick = {
                        haptics.virtualKey()
                        onAttachClick()
                    },
                    iconSize = 21.dp,
                )
                if (onSkillsClick != null) {
                    ComposerIconButton(
                        icon = Icons.Outlined.AutoAwesome,
                        contentDescription = skillsCd,
                        enabled = enabled,
                        onClick = onSkillsClick,
                        iconSize = 18.dp,
                    )
                }
                if (showAgentMode) modeChip()
                fieldContent(
                    Modifier
                        .weight(1f)
                        .heightIn(max = 188.dp)
                        .padding(horizontal = 4.dp),
                )
                enhanceButton()
                if (!sending) {
                    ComposerIconButton(
                        icon = Icons.Outlined.Mic,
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

/** One 48dp toolbar button with a bare glyph, as in the Teamily composer. */
@Composable
private fun ComposerIconButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
    iconSize: Dp = 22.dp,
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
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
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) currentOnSpoken(spoken)
        }
    }
    return remember(launcher, prompt) {
        {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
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
private fun ChatBarLightIdleEmptyPreview() = DuaGenAITheme(darkTheme = false) {
    Box(Modifier.padding(vertical = 16.dp)) {
        ChatBar(value = "", hasMessages = false)
    }
}

@Preview(name = "Light Typing (Single-line)", showBackground = true)
@Composable
private fun ChatBarLightTypingSingleLinePreview() = DuaGenAITheme(darkTheme = false) {
    Box(Modifier.padding(vertical = 16.dp)) {
        ChatBar(value = "P1+P2+P3 ek hi PR me fix karo", hasMessages = true)
    }
}

@Preview(name = "Light Multi-Line Expanded (6+ lines)", showBackground = true)
@Composable
private fun ChatBarLightMultiLineExpandedPreview() = DuaGenAITheme(darkTheme = false) {
    val sampleText = """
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
private fun ChatBarDarkIdleEmptyPreview() = DuaGenAITheme(darkTheme = true) {
    Box(Modifier.padding(vertical = 16.dp)) {
        ChatBar(value = "", hasMessages = false)
    }
}
