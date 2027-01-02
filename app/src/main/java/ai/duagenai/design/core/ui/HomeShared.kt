package ai.duagenai.design.core.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.common.LocalFailedChatIds
import ai.duagenai.design.core.common.chatPreviewText
import ai.duagenai.design.core.data.AgentsUiState
import ai.duagenai.design.core.data.ArtifactsUiState
import ai.duagenai.design.core.data.ConversationsUiState
import ai.duagenai.design.core.data.MemoryUiState
import ai.duagenai.design.core.data.SkillsUiState
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuagenAIShapeTokens
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.model.ConversationItem
import ai.duagenai.design.core.model.EngineRuntime
import ai.duagenai.design.core.model.isCheckerFailure
import ai.duagenai.design.core.model.withoutCheckerVerdict
import ai.duagenai.design.core.network.LocalIsOnline
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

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
        val p =
            Path().apply {
                moveTo(w * 0.28f, h * 0.52f)
                lineTo(w * 0.44f, h * 0.67f)
                lineTo(w * 0.72f, h * 0.36f)
            }
        drawPath(
            p,
            color = palette.accentContrast,
            style = Stroke(width = sizes.strokeThin.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

/**
 * The capsule search field (`surface-card` with a hairline) used by the Agents
 * header, plus an optional round sliders button ([showFilter]). The field is a real input: it live-filters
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
    /** Space draws the filter as a plain icon, accent while a filter is on, with no circle round it. */
    plainFilter: Boolean = false,
) {
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    val spacing = LocalDuaGenAISpacing.current
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(
                    start = spacing.lg,
                    end =
                        if (trailing != null) {
                            spacing.lg
                        } else if (showFilter) {
                            spacing.s12
                        } else {
                            spacing.lg
                        },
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
            // The shared round icon button, or a plain icon ([plainFilter]), tinted while on.
            val filterButton: @Composable () -> Unit = {
                if (plainFilter) {
                    PlainFilterButton(onClick = onToggleFilter, contentDescription = filterCd, on = filterOpen)
                } else {
                    DuaIconButton(onClick = onToggleFilter, contentDescription = filterCd, selected = filterOpen) {
                        Icon(
                            DuaIcons.SlidersHorizontal,
                            contentDescription = null,
                            modifier = Modifier.size(sizes.iconBase),
                        )
                    }
                }
            }
            if (filterCount > 0) {
                androidx.compose.material3.BadgedBox(
                    badge = {
                        androidx.compose.material3.Badge(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier =
                                Modifier
                                    .then(
                                        // The plain icon is drawn inside its 48dp box, so the count comes in to it.
                                        if (plainFilter) {
                                            Modifier.offset(x = -spacing.smd, y = spacing.sm)
                                        } else {
                                            Modifier
                                        },
                                    ).testTag("filter_count_badge"),
                        ) {
                            Text(text = filterCount.toString())
                        }
                    },
                ) { filterButton() }
            } else {
                filterButton()
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(spacing.xs))
            trailing()
        }
    }
}

/** The filter as a plain icon in its 48dp touch box, accent while a filter is on. */
@Composable
private fun PlainFilterButton(
    onClick: () -> Unit,
    contentDescription: String,
    on: Boolean,
) {
    IconButton(
        onClick = onClick,
        modifier =
            Modifier
                .minTouchTarget()
                .semantics {
                    this.contentDescription = contentDescription
                    if (on) selected = true
                },
    ) {
        Icon(
            DuaIcons.SlidersHorizontal,
            contentDescription = null,
            tint = if (on) teamilyPalette().accentText else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(LocalDuaGenAISizes.current.iconLg),
        )
    }
}

/** A small pill: "Team" in primaryContainer for a shared team agent, "Personal" in surfaceVariant. */
@Composable
internal fun AgentKindBadge(
    team: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val spacing = LocalDuaGenAISpacing.current
    Text(
        text = stringResource(if (team) R.string.agent_kind_team else R.string.agent_kind_personal),
        style = MaterialTheme.typography.labelSmall,
        color = if (team) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
        maxLines = 1,
        modifier =
            modifier
                .background(if (team) scheme.primaryContainer else scheme.surfaceVariant, CircleShape)
                .padding(horizontal = spacing.smd, vertical = spacing.xxs)
                .testTag(if (team) "agent_kind_team" else "agent_kind_personal"),
    )
}

/** Compact tonal pill showing a non-AUTO default [EngineRuntime] on an agent card. */
@Composable
internal fun EngineRuntimeBadge(
    runtime: EngineRuntime,
    modifier: Modifier = Modifier,
) {
    if (runtime == EngineRuntime.AUTO) return
    val scheme = MaterialTheme.colorScheme
    val spacing = LocalDuaGenAISpacing.current
    val label = engineRuntimeLabel(runtime)
    val cd = stringResource(R.string.agent_runtime_badge_cd, label)
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = scheme.onSecondaryContainer,
        maxLines = 1,
        modifier =
            modifier
                .background(scheme.secondaryContainer, CircleShape)
                .padding(horizontal = spacing.smd, vertical = spacing.xxs)
                .semantics { contentDescription = cd }
                .testTag("agent_runtime_badge_${runtime.apiValue}"),
    )
}

/** Where a list's load stands, so an empty list is never shown as "nothing here" before it has loaded. */
@Immutable
sealed interface ListLoad {
    data object Loading : ListLoad

    data object Loaded : ListLoad

    /** The load failed. [retryable] false means Sign in is offered instead of Retry. */
    data class Failed(
        val message: String,
        val retryable: Boolean = true,
        val cause: FailureCause? = null,
    ) : ListLoad
}

internal fun ConversationsUiState.listLoad(): ListLoad =
    when (this) {
        is ConversationsUiState.Loading -> ListLoad.Loading
        is ConversationsUiState.Loaded -> ListLoad.Loaded
        is ConversationsUiState.Error -> ListLoad.Failed(message, retryable)
    }

internal fun AgentsUiState.listLoad(): ListLoad =
    when (this) {
        is AgentsUiState.Loading -> ListLoad.Loading
        is AgentsUiState.Loaded -> ListLoad.Loaded
        is AgentsUiState.Error -> ListLoad.Failed(message, retryable)
    }

internal fun ArtifactsUiState.listLoad(): ListLoad =
    when (this) {
        is ArtifactsUiState.Loading -> ListLoad.Loading
        is ArtifactsUiState.Loaded -> ListLoad.Loaded
        is ArtifactsUiState.Error -> ListLoad.Failed(message, retryable)
    }

internal fun MemoryUiState.listLoad(): ListLoad =
    when (this) {
        is MemoryUiState.Loading -> ListLoad.Loading
        is MemoryUiState.Loaded -> ListLoad.Loaded
        is MemoryUiState.Error -> ListLoad.Failed(message, retryable)
    }

internal fun SkillsUiState.listLoad(): ListLoad =
    when (this) {
        is SkillsUiState.Loading -> ListLoad.Loading
        is SkillsUiState.Loaded -> ListLoad.Loaded
        is SkillsUiState.Error -> ListLoad.Failed(message, retryable)
    }

/**
 * [ListLoadingState] or [ListErrorState] for [load], tagged `<tag>_loading` and
 * `<tag>_error`; nothing once the list has loaded.
 */
@Composable
internal fun ListLoadStatus(
    load: ListLoad,
    loadingText: String,
    retryContentDescription: String,
    onRetry: () -> Unit,
    onSignIn: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
) {
    when (load) {
        ListLoad.Loaded -> {
            Unit
        }

        ListLoad.Loading -> {
            ListLoadingState(
                contentDescription = loadingText,
                modifier = modifier.fillMaxWidth(),
                testTag = "${tag}_loading",
            )
        }

        is ListLoad.Failed -> {
            ListErrorState(
                message = load.message,
                onRetry = onRetry,
                retryContentDescription = retryContentDescription,
                signInContentDescription = stringResource(R.string.action_sign_in),
                modifier = modifier.fillMaxWidth(),
                retryable = load.retryable,
                onSignIn = onSignIn,
                testTag = "${tag}_error",
                cause = load.cause,
            )
        }
    }
}

/** The first-load state, announced to TalkBack: placeholder rows, or a chat's placeholder messages ([asMessages]). */
@Composable
internal fun ListLoadingState(
    contentDescription: String,
    modifier: Modifier = Modifier,
    testTag: String? = null,
    asMessages: Boolean = false,
) {
    Box(
        modifier =
            modifier
                .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
                .semantics {
                    this.contentDescription = contentDescription
                    liveRegion = LiveRegionMode.Polite
                },
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = LocalDuaGenAISpacing.current.lg),
        ) {
            if (asMessages) {
                SkeletonMessages()
            } else {
                SkeletonRowWidths.forEach { (title, line) -> SkeletonRow(title, line) }
            }
            Text(
                text = contentDescription,
                style = DuaGenAITextStyles.snippet,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = LocalDuaGenAISpacing.current.s12)
                        .clearAndSetSemantics {},
            )
        }
    }
}

/** Title and second-line widths of the placeholder rows, as fractions of the row. */
private val SkeletonRowWidths = listOf(0.55f to 0.80f, 0.45f to 0.70f, 0.60f to 0.75f, 0.50f to 0.65f)

/** Two placeholder turns: the owner's bubble on the right, then the lines of a reply. */
@Composable
private fun SkeletonMessages() {
    val scheme = MaterialTheme.colorScheme
    val turns = listOf((232.dp to 48.dp) to listOf(0.88f, 0.94f, 0.56f), (276.dp to 72.dp) to listOf(0.92f, 0.70f))
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(LocalDuaGenAISpacing.current.s14)) {
        turns.forEach { (bubble, lines) ->
            Box(
                Modifier
                    .align(Alignment.End)
                    .size(width = bubble.first, height = bubble.second)
                    .background(teamilyPalette().userBubble, DuagenAIShapeTokens.chatBubble),
            )
            lines.forEach { width ->
                Box(Modifier.fillMaxWidth(width).height(12.dp).background(scheme.outlineVariant, CircleShape))
            }
        }
    }
}

/** One placeholder row: a 40dp circle and two hairline-coloured bars. */
@Composable
private fun SkeletonRow(
    titleWidth: Float,
    lineWidth: Float,
) {
    val spacing = LocalDuaGenAISpacing.current
    val fill = MaterialTheme.colorScheme.outlineVariant
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = spacing.s12),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.s12),
    ) {
        Box(Modifier.size(40.dp).background(fill, CircleShape))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            Box(Modifier.fillMaxWidth(titleWidth).height(12.dp).background(fill, CircleShape))
            Box(Modifier.fillMaxWidth(lineWidth).height(10.dp).background(fill, CircleShape))
        }
    }
}

/**
 * The error state: categorized failure cause and [failureGlyph] plus Retry, or Sign in when a
 * retry cannot help (the same 401/403 rule Artifacts and Memory use).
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
    /** Set at the start, as a quiet line with a tonal button, where the rest of the page still works. */
    inline: Boolean = false,
    /** Structured failure cause; when null, classified from [message] and [retryable]. */
    cause: FailureCause? = null,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val scheme = MaterialTheme.colorScheme
    val actionCd = if (retryable) retryContentDescription else signInContentDescription
    val resolvedCause = cause ?: classifyFailureMessage(message = message, retryable = retryable)
    val causeBody = stringResource(resolvedCause.messageRes)
    val headline = message.trim().ifEmpty { causeBody }
    val showCauseBody = causeBody.isNotBlank() && !causeBody.equals(headline, ignoreCase = true)
    val glyph = failureGlyph(resolvedCause.category)
    val isOnline = LocalIsOnline.current
    val currentOnRetry by rememberUpdatedState(onRetry)
    var wasOffline by remember { mutableStateOf(!isOnline) }
    LaunchedEffect(isOnline, retryable) {
        if (!isOnline) {
            wasOffline = true
        } else if (wasOffline) {
            wasOffline = false
            if (retryable) {
                currentOnRetry()
            }
        }
    }
    Box(
        modifier =
            modifier
                .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
                .semantics { liveRegion = LiveRegionMode.Polite },
        contentAlignment = if (inline) Alignment.TopStart else Alignment.Center,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = spacing.gutter),
            horizontalAlignment = if (inline) Alignment.Start else Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            if (inline) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = glyph,
                        contentDescription = null,
                        tint = scheme.error,
                        modifier = Modifier.size(sizes.iconBase).testTag("list_error_glyph"),
                    )
                    DuaStatusMessage(
                        text = headline,
                        style = DuaGenAITextStyles.chatRowTitle,
                        color = scheme.onSurfaceVariant,
                        textAlign = TextAlign.Start,
                        liveRegionMode = LiveRegionMode.Assertive,
                    )
                }
            } else {
                Icon(
                    imageVector = glyph,
                    contentDescription = null,
                    tint = scheme.error,
                    modifier = Modifier.size(sizes.iconXl).testTag("list_error_glyph"),
                )
                Spacer(Modifier.height(spacing.smd))
                DuaStatusMessage(
                    text = headline,
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onBackground,
                    textAlign = TextAlign.Center,
                    liveRegionMode = LiveRegionMode.Assertive,
                )
            }
            if (showCauseBody) {
                Spacer(Modifier.height(spacing.xs))
                Text(
                    text = causeBody,
                    style = DuaGenAITextStyles.supportingText,
                    color = scheme.onSurfaceVariant,
                    textAlign = if (inline) TextAlign.Start else TextAlign.Center,
                    modifier = Modifier.testTag("list_error_cause"),
                )
            }
            Spacer(Modifier.height(if (inline) spacing.s12 else spacing.lg))
            DuaButton(
                variant = if (inline) DuaButtonVariant.Tonal else DuaButtonVariant.Primary,
                onClick = if (retryable) onRetry else onSignIn,
                modifier =
                    Modifier
                        .minTouchTarget()
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = actionCd },
            ) {
                Text(
                    text =
                        stringResource(
                            if (retryable) R.string.action_retry else R.string.action_sign_in,
                        ),
                    style = DuaGenAITextStyles.button,
                )
            }
        }
    }
}

@Composable
internal fun chatRowSubtitle(
    item: ConversationItem,
    emptyText: String,
): String =
    if (item.id in LocalFailedChatIds.current) {
        stringResource(R.string.home_last_message_failed)
    } else {
        chatPreviewText(item.lastMessagePreview).ifBlank { emptyText }
    }

/** Why a task stopped, in words for the owner: the Checker's "VERDICT: fail" line is for the engine only. */
@Composable
internal fun taskErrorText(error: String): String {
    val reason = withoutCheckerVerdict(error)
    return if (reason.isEmpty() && isCheckerFailure(error)) stringResource(R.string.tasks_checker_failed) else reason
}
