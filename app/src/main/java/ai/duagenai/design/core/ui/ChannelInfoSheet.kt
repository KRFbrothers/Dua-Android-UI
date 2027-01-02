package ai.duagenai.design.core.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.data.ChannelRule
import ai.duagenai.design.core.data.ChatChannel
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.LocalGlassSource
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.frostedChromeShadow
import ai.duagenai.design.core.designsystem.frostedGlass
import ai.duagenai.design.core.designsystem.rememberReduceMotion
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.designsystem.withTabularNumbers
import ai.duagenai.design.core.model.AgentTriggerItem
import ai.duagenai.design.core.model.ArtifactItem
import ai.duagenai.design.core.model.DuaTask
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** What Channel info shows under "Saved rules". */
sealed interface ChannelRulesState {
    data object Loading : ChannelRulesState

    data object Failed : ChannelRulesState

    data class Loaded(
        val rules: List<ChannelRule>,
    ) : ChannelRulesState
}

private val TopBarHeight = 52.dp
private val MorphThresholdDp = 84.dp
private val MiniOrbSize = 28.dp
private val HubSectionGap = 20.dp
private val HubScrollBottomPadding = 256.dp
private const val DETENT_SETTLE_DELAY_MS = 160L

private fun smoothstepProgress(value: Float): Float {
    val t = value.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/**
 * Channel info / Everything Channel Hub, opened from a channel chat's name pill.
 * Shows the live 180-dot Wave-Fold 3D Orb with single shared-element scroll morph,
 * collapsible Important tasks and All tasks row (or the channel's own tasks), horizontal Artifacts strip,
 * Saved rules, Schedules, and a floating frosted composer pill.
 * There is no system-prompt box (owner decision, 19 Dec 2026): a rule is added by asking Dua in the chat.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChannelInfoSheet(
    channel: ChatChannel,
    rules: ChannelRulesState,
    deleteFailed: Boolean,
    onDeleteRule: (ChannelRule) -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    schedules: List<AgentTriggerItem>? = null,
    onManageSchedules: (() -> Unit)? = null,
    tasks: List<DuaTask>? = emptyList(),
    artifacts: List<ArtifactItem> = emptyList(),
    onOpenSearch: (() -> Unit)? = null,
    onOpenTasks: (() -> Unit)? = null,
    onOpenTask: ((DuaTask) -> Unit)? = null,
    onOpenArtifacts: (() -> Unit)? = null,
    onOpenArtifact: ((ArtifactItem) -> Unit)? = null,
    channelTasks: (@Composable () -> Unit)? = null,
    delete: ChannelDelete? = null,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState =
            rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            ),
        containerColor = teamilyPalette().bgCanvas,
        dragHandle = null,
    ) {
        ChannelInfoContent(
            channel = channel,
            rules = rules,
            deleteFailed = deleteFailed,
            onDeleteRule = onDeleteRule,
            onRetry = onRetry,
            schedules = schedules,
            onManageSchedules = onManageSchedules,
            tasks = tasks,
            artifacts = artifacts,
            onBack = onDismiss,
            onOpenSearch = onOpenSearch,
            onOpenTasks = onOpenTasks,
            onOpenTask = onOpenTask,
            onOpenArtifacts = onOpenArtifacts,
            onOpenArtifact = onOpenArtifact,
            onAskChannel = onDismiss,
            channelTasks = channelTasks,
            delete = delete,
        )
    }
}

/** The canvases [channel]'s hub shows: its own conversation's, or every one for Everything. */
internal fun channelArtifacts(
    channel: ChatChannel,
    artifacts: List<ArtifactItem>,
): List<ArtifactItem> =
    if (channel.everything) artifacts else artifacts.filter { it.conversationId.equals(channel.id, ignoreCase = true) }

/** The hub's content, stateless so tests can drive it without the sheet window. */
@Composable
fun ChannelInfoContent(
    channel: ChatChannel,
    rules: ChannelRulesState,
    deleteFailed: Boolean,
    onDeleteRule: (ChannelRule) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    /** This channel's schedules (Dua AI triggers with its conversation); null while they load. */
    schedules: List<AgentTriggerItem>? = null,
    /** Opens the Schedule screen for this channel; null (signed out) hides the Schedules part. */
    onManageSchedules: (() -> Unit)? = null,
    /** Live open tasks for the collapsible Important section; null hides the task lists and keeps the All tasks row. */
    tasks: List<DuaTask>? = emptyList(),
    /** Live artifacts for the horizontal preview strip. */
    artifacts: List<ArtifactItem> = emptyList(),
    /** Closes the hub (Back circle in the top bar). */
    onBack: (() -> Unit)? = null,
    /** Opens Global Search (Search circle in the top bar). */
    onOpenSearch: (() -> Unit)? = null,
    /** Opens the Tasks screen (All tasks row). */
    onOpenTasks: (() -> Unit)? = null,
    /** Opens one task (an Important or Resolved row). */
    onOpenTask: ((DuaTask) -> Unit)? = null,
    /** Opens the Space / Artifacts tab ("See all"); null lists every artifact in the strip instead. */
    onOpenArtifacts: (() -> Unit)? = null,
    /** Opens one artifact preview card. */
    onOpenArtifact: ((ArtifactItem) -> Unit)? = null,
    /** Taps the bottom "Ask about <channel>" frosted composer pill. */
    onAskChannel: (() -> Unit)? = null,
    /** The channel's own tasks, in place of the Important, All tasks and Resolved parts. */
    channelTasks: (@Composable () -> Unit)? = null,
    /** Deletes the channel; null (signed out, or Everything) hides the button. */
    delete: ChannelDelete? = null,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    val scheme = MaterialTheme.colorScheme
    val reduceMotion = rememberReduceMotion()
    val density = LocalDensity.current

    val scrollState = rememberScrollState()
    var pendingDeleteRule by remember { mutableStateOf<ChannelRule?>(null) }
    val morphThresholdPx = with(density) { MorphThresholdDp.toPx() }
    val headerProgressProvider =
        remember(scrollState, morphThresholdPx) {
            {
                val raw = if (morphThresholdPx <= 0f) 0f else (scrollState.value / morphThresholdPx).coerceIn(0f, 1f)
                smoothstepProgress(raw)
            }
        }

    // Velocity-safe detent snap: only snap after drag ends + 160ms settle delay.
    // Drag and scroll state are collected inside LaunchedEffect so root composition never reads them.
    LaunchedEffect(scrollState, morphThresholdPx, reduceMotion) {
        val draggedFlow = MutableStateFlow(false)
        val dragJob =
            launch {
                val activeDrags = mutableListOf<DragInteraction.Start>()
                scrollState.interactionSource.interactions.collect { interaction ->
                    when (interaction) {
                        is DragInteraction.Start -> activeDrags.add(interaction)
                        is DragInteraction.Stop -> activeDrags.remove(interaction.start)
                        is DragInteraction.Cancel -> activeDrags.remove(interaction.start)
                    }
                    draggedFlow.value = activeDrags.isNotEmpty()
                }
            }
        try {
            var settleJob: Job? = null
            combine(draggedFlow, snapshotFlow { scrollState.isScrollInProgress }) { dragged, scrolling ->
                dragged || scrolling
            }.distinctUntilChanged().collect { active ->
                if (active) {
                    if (draggedFlow.value) settleJob?.cancel()
                    return@collect
                }
                val current = scrollState.value
                val threshold = morphThresholdPx.roundToInt()
                if (current in (threshold * 0.08f).roundToInt()..(threshold * 0.92f).roundToInt()) {
                    settleJob?.cancel()
                    settleJob =
                        launch {
                            delay(DETENT_SETTLE_DELAY_MS)
                            if (draggedFlow.value || scrollState.isScrollInProgress) return@launch
                            val target = if (scrollState.value < threshold / 2) 0 else threshold
                            // Reduced motion jumps instead of gliding, so the header never rests half folded.
                            if (reduceMotion) {
                                scrollState.scrollTo(target)
                            } else {
                                scrollState
                                    .animateScrollTo(target, tween(durationMillis = 220))
                            }
                        }
                }
            }
        } finally {
            dragJob.cancel()
        }
    }

    val channelTitle = channel.title.ifBlank { stringResource(R.string.drawer_channel_untitled) }
    val openTasks = remember(tasks) { hubOpenTasks(tasks.orEmpty()) }
    val resolvedTasks = remember(tasks) { hubResolvedTasks(tasks.orEmpty()) }
    var importantExpanded by remember { mutableStateOf(true) }

    val glassSource = LocalGlassSource.current ?: rememberHazeState()
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .background(palette.bgCanvas)
                .testTag("channel_info"),
    ) {
        // Scrollable body
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .hazeSource(glassSource)
                    .verticalScroll(scrollState)
                    .padding(
                        start = spacing.s20,
                        end = spacing.s20,
                        top = TopBarHeight + 132.dp,
                        bottom = HubScrollBottomPadding,
                    ),
            verticalArrangement = Arrangement.spacedBy(HubSectionGap),
        ) {
            // Optional subtitle/meta and Everything explanation
            val meta =
                listOfNotNull(channel.group?.takeIf { it.isNotBlank() }, channel.subtitle.takeIf { it.isNotBlank() })
            if (meta.isNotEmpty() || channel.everything) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    if (meta.isNotEmpty()) {
                        Text(
                            text = meta.joinToString(stringResource(R.string.meta_separator)),
                            style = DuaGenAITextStyles.snippet,
                            color = palette.textSecondary,
                            textAlign = TextAlign.Center,
                        )
                    }
                    if (channel.everything) {
                        Text(
                            text = stringResource(R.string.channel_info_everything_note),
                            style = DuaGenAITextStyles.snippet,
                            color = palette.textSecondary,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            // Important · N collapsible section (inline chevron + muted count, flat task items)
            channelTasks?.invoke()
            if (channelTasks == null) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.smd)) {
                    if (tasks != null) {
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = sizes.touchTarget)
                                    .clickable(
                                        role = Role.Button,
                                        onClickLabel =
                                            stringResource(
                                                if (importantExpanded) {
                                                    R.string.channel_hub_collapse_cd
                                                } else {
                                                    R.string.channel_hub_expand_cd
                                                },
                                            ),
                                    ) { importantExpanded = !importantExpanded }
                                    .semantics { heading() }
                                    .testTag("channel_hub_important_header"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.smd),
                        ) {
                            Text(
                                text =
                                    buildAnnotatedString {
                                        withStyle(
                                            SpanStyle(fontWeight = FontWeight.SemiBold, color = palette.textPrimary),
                                        ) {
                                            append(stringResource(R.string.channel_hub_important))
                                        }
                                        withStyle(
                                            SpanStyle(fontWeight = FontWeight.Medium, color = palette.textSecondary),
                                        ) {
                                            append(stringResource(R.string.meta_separator))
                                            append(openTasks.size.toString())
                                        }
                                    },
                                style = MaterialTheme.typography.bodyLarge.withTabularNumbers(),
                            )
                            Icon(
                                imageVector = if (importantExpanded) DuaIcons.ChevronDown else DuaIcons.ChevronRight,
                                contentDescription =
                                    stringResource(
                                        if (importantExpanded) {
                                            R.string.channel_hub_collapse_cd
                                        } else {
                                            R.string.channel_hub_expand_cd
                                        },
                                    ),
                                tint = palette.textSecondary,
                                modifier = Modifier.size(sizes.iconBase),
                            )
                        }

                        AnimatedVisibility(
                            visible = importantExpanded,
                            enter = if (reduceMotion) fadeIn(tween(0)) else expandVertically() + fadeIn(),
                            exit = if (reduceMotion) fadeOut(tween(0)) else shrinkVertically() + fadeOut(),
                        ) {
                            if (openTasks.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.channel_hub_important_empty),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textSecondary,
                                    modifier =
                                        Modifier
                                            .padding(vertical = spacing.xs)
                                            .testTag("channel_hub_important_empty"),
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(spacing.md)) {
                                    openTasks.take(2).forEach { task ->
                                        ImportantTaskItem(
                                            task = task,
                                            onClick = { onOpenTask?.invoke(task) ?: onOpenTasks?.invoke() },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // "All tasks >" compact navigation row
                    Surface(
                        shape = TeamilyShapes.md,
                        color = palette.bgSurface,
                        border = BorderStroke(1.dp, palette.border),
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = sizes.touchTarget)
                                .clickable(enabled = onOpenTasks != null, role = Role.Button) { onOpenTasks?.invoke() }
                                .testTag("channel_hub_all_tasks"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = spacing.lg, vertical = spacing.smd),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.channel_hub_all_tasks),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = palette.textPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(
                                imageVector = DuaIcons.ChevronRight,
                                contentDescription = null,
                                tint = palette.textSecondary,
                            )
                        }
                    }

                    // Collapsible Resolved · N section (live Completed tasks), shared with the Home Everything Hub
                    HubResolvedSection(
                        tasks = resolvedTasks,
                        onTaskClick = { task -> onOpenTask?.invoke(task) ?: onOpenTasks?.invoke() },
                        headerTag = "channel_hub_resolved_header",
                        itemTagPrefix = "channel_hub_resolved_",
                    )
                }
            }

            // Artifacts horizontal strip (muted "See all N")
            Column(verticalArrangement = Arrangement.spacedBy(spacing.smd)) {
                Row(
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = sizes.touchTarget),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.channel_hub_artifacts),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f).semantics { heading() },
                    )
                    if (artifacts.isNotEmpty() && onOpenArtifacts != null) {
                        DuaTextButton(
                            onClick = onOpenArtifacts,
                            modifier = Modifier.defaultMinSize(minHeight = sizes.touchTarget),
                        ) {
                            Text(
                                text = stringResource(R.string.channel_hub_see_all, artifacts.size),
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.textSecondary,
                            )
                        }
                    }
                }
                if (artifacts.isEmpty()) {
                    Surface(
                        shape = TeamilyShapes.md,
                        color = palette.bgSurface,
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier.fillMaxWidth().testTag("channel_hub_artifacts_empty"),
                    ) {
                        Text(
                            text = stringResource(R.string.channel_hub_artifacts_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary,
                            modifier = Modifier.padding(spacing.lg),
                        )
                    }
                } else {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(spacing.smd),
                        contentPadding = PaddingValues(end = spacing.sm),
                        modifier = Modifier.testTag("channel_hub_artifacts_row"),
                    ) {
                        items(
                            if (onOpenArtifacts != null) artifacts.take(HUB_ARTIFACT_LIMIT) else artifacts,
                            key = { it.id },
                        ) { artifact ->
                            ArtifactMiniCard(
                                artifact = artifact,
                                onClick = { onOpenArtifact?.invoke(artifact) ?: onOpenArtifacts?.invoke() },
                            )
                        }
                    }
                }
            }

            // Saved rules · N
            Column(verticalArrangement = Arrangement.spacedBy(spacing.smd)) {
                ChannelInfoSectionTitle(
                    title = stringResource(R.string.channel_info_rules),
                    count = (rules as? ChannelRulesState.Loaded)?.rules?.size,
                )
                when (rules) {
                    ChannelRulesState.Loading -> {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            DuaLoadingIndicator(
                                contentDescription = stringResource(R.string.channel_info_rules_loading_cd),
                                modifier = Modifier.size(sizes.iconXl).testTag("channel_info_loading"),
                            )
                        }
                    }

                    ChannelRulesState.Failed -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            DuaStatusMessage(
                                text = stringResource(R.string.channel_info_rules_failed),
                                style = MaterialTheme.typography.bodyMedium,
                                color = scheme.error,
                                liveRegionMode = LiveRegionMode.Assertive,
                                modifier = Modifier.weight(1f),
                            )
                            DuaTextButton(onClick = onRetry, modifier = Modifier.testTag("channel_info_retry")) {
                                Text(stringResource(R.string.channel_info_retry))
                            }
                        }
                    }

                    is ChannelRulesState.Loaded -> {
                        if (rules.rules.isEmpty()) {
                            Text(
                                text = stringResource(R.string.channel_info_rules_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary,
                                modifier = Modifier.testTag("channel_info_rules_empty"),
                            )
                        } else {
                            ChannelInfoCard {
                                rules.rules.forEachIndexed { index, rule ->
                                    if (index > 0) HorizontalDivider(color = palette.border)
                                    RuleRow(rule = rule, onDelete = { pendingDeleteRule = rule })
                                }
                            }
                        }
                    }
                }
                if (deleteFailed) {
                    DuaStatusMessage(
                        text = stringResource(R.string.channel_info_delete_failed),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.error,
                        liveRegionMode = LiveRegionMode.Assertive,
                        modifier = Modifier.testTag("channel_info_delete_failed"),
                    )
                }
            }

            // Schedules · N
            if (onManageSchedules != null) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.smd)) {
                    ChannelInfoSectionTitle(
                        title = stringResource(R.string.channel_info_schedules),
                        count = schedules?.size,
                    )
                    when {
                        schedules == null -> {
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                DuaLoadingIndicator(
                                    contentDescription = stringResource(R.string.channel_info_schedules_loading_cd),
                                    modifier = Modifier.size(sizes.iconXl).testTag("channel_info_schedules_loading"),
                                )
                            }
                        }

                        schedules.isEmpty() -> {
                            Text(
                                text = stringResource(R.string.channel_info_schedules_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary,
                                modifier = Modifier.testTag("channel_info_schedules_empty"),
                            )
                        }

                        else -> {
                            ChannelInfoCard {
                                schedules.forEachIndexed { index, trigger ->
                                    if (index > 0) HorizontalDivider(color = palette.border)
                                    ScheduleRow(trigger)
                                }
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = onManageSchedules,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, palette.borderStrong),
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = sizes.touchTarget)
                                .testTag("channel_info_manage_schedules"),
                    ) {
                        Text(
                            text = stringResource(R.string.channel_info_manage_schedules),
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.textPrimary,
                        )
                    }
                }
            }

            delete?.let { DeleteChannelButton(onClick = it.onAsk) }
        }

        // Fixed top chrome + single shared-element morphing hero Orb
        val headerSpec = rememberChannelInfoHeaderSpec()
        CompositionLocalProvider(LocalGlassSource provides glassSource) {
            HubMorphHeader(
                title = channelTitle,
                progressProvider = headerProgressProvider,
                spec = headerSpec,
                onBack = onBack,
                onOpenSearch = onOpenSearch,
                backContentDescription = stringResource(R.string.channel_hub_back_cd),
                searchContentDescription = stringResource(R.string.channel_hub_search_cd),
                heroTestTag = "channel_info_hero",
                titleTestTag = "channel_info_title",
                backTestTag = "channel_hub_back",
                searchTestTag = "channel_hub_search",
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }

        // Bottom floating frosted "Ask about <channel>" composer pill with soft scrim and specular glass rim
        val bottomScrim =
            remember(palette.bgCanvas) {
                Brush.verticalGradient(
                    0.0f to Color.Transparent,
                    0.35f to palette.bgCanvas.copy(alpha = 0.30f),
                    1.0f to palette.bgCanvas.copy(alpha = 0.84f),
                )
            }
        CompositionLocalProvider(LocalGlassSource provides glassSource) {
            Box(
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(bottomScrim)
                        .navigationBarsPadding()
                        .padding(start = spacing.s20, end = spacing.s20, top = spacing.md, bottom = spacing.md),
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.Transparent,
                    shadowElevation = 0.dp,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = sizes.touchTarget)
                            .frostedChromeShadow(CircleShape)
                            .frostedGlass(CircleShape)
                            .clickable(enabled = onAskChannel != null, role = Role.Button) { onAskChannel?.invoke() }
                            .testTag("channel_hub_ask_composer"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.smd),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.smd),
                    ) {
                        DuaWaveFoldOrb(
                            orbSize = MiniOrbSize,
                            state = DuaSmartOrbState.IDLE,
                            showAmbientHalo = false,
                            isCompact = true,
                        )
                        Text(
                            text = stringResource(R.string.channel_hub_ask_hint, channelTitle),
                            style = MaterialTheme.typography.bodyLarge,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }

    delete?.let { DeleteChannelDialog(channelTitle = channelTitle, delete = it) }
    pendingDeleteRule?.let { rule ->
        DuaAlertDialog(
            onDismissRequest = { pendingDeleteRule = null },
            title = { Text(stringResource(R.string.channel_info_delete_rule_title)) },
            text = { Text(stringResource(R.string.channel_info_delete_rule_body, rule.rule)) },
            confirmButton = {
                DuaButton(
                    variant = DuaButtonVariant.Destructive,
                    onClick = {
                        pendingDeleteRule = null
                        onDeleteRule(rule)
                    },
                    modifier = Modifier.testTag("channel_rule_delete_confirm"),
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                DuaButton(
                    variant = DuaButtonVariant.Outline,
                    onClick = { pendingDeleteRule = null },
                    modifier = Modifier.testTag("channel_rule_delete_cancel"),
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

/** A Dua-Duet hub section title: "Saved rules · 2" once the count is known. */
@Composable
private fun ChannelInfoSectionTitle(
    title: String,
    count: Int?,
) {
    Text(
        text = if (count != null) title + stringResource(R.string.meta_separator) + count else title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = teamilyPalette().textPrimary,
        modifier = Modifier.padding(top = LocalDuaGenAISpacing.current.sm).semantics { heading() },
    )
}

/** The hub's list card: white, 22dp, with a hairline, rows split by hairlines. */
@Composable
private fun ChannelInfoCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, teamilyPalette().border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(content = content)
    }
}
