package ai.duagenai.design.core.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.common.cronSummaryText
import ai.duagenai.design.core.data.ChannelRule
import ai.duagenai.design.core.data.ChatChannel
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.TeamilySansFontFamily
import ai.duagenai.design.core.designsystem.rememberReduceMotion
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.model.AgentTriggerItem
import ai.duagenai.design.core.model.ArtifactItem
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.model.DuaTaskState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Search
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** What Channel info shows under "Saved rules". */
sealed interface ChannelRulesState {
    data object Loading : ChannelRulesState
    data object Failed : ChannelRulesState
    data class Loaded(val rules: List<ChannelRule>) : ChannelRulesState
}

// Strict 7-step size scale for the Everything Channel Hub (12 / 13 / 14 / 15 / 16 / 17 / 26.sp).
private val HubSize12 = 12.sp
private val HubSize13 = 13.sp
private val HubSize14 = 14.sp
private val HubSize15 = 15.sp
private val HubSize16 = 16.sp
private val HubSize17 = 17.sp
private val HubSize26 = 26.sp

private val TopBarHeight = 52.dp
private val MorphThresholdDp = 84.dp
private val HeroOrbSize = 78.dp
private val MiniOrbSize = 28.dp
private val CollapsedPillWidth = 146.dp
private val CollapsedPillHeight = 48.dp
private val HubCardRadius = 12.dp
private val HubSectionGap = 20.dp
private val HubScrollBottomPadding = 256.dp
private const val DetentSettleDelayMs = 160L

private fun smoothstepProgress(value: Float): Float {
    val t = value.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/**
 * Channel info / Everything Channel Hub, opened from a channel chat's name pill.
 * Shows the live 180-dot Wave-Fold 3D Orb with single shared-element scroll morph,
 * collapsible Important tasks, All tasks row, horizontal Artifacts strip,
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
    tasks: List<DuaTask> = emptyList(),
    artifacts: List<ArtifactItem> = emptyList(),
    onOpenSearch: (() -> Unit)? = null,
    onOpenTasks: (() -> Unit)? = null,
    onOpenArtifacts: (() -> Unit)? = null,
    onOpenArtifact: ((ArtifactItem) -> Unit)? = null,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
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
            onOpenArtifacts = onOpenArtifacts,
            onOpenArtifact = onOpenArtifact,
            onAskChannel = onDismiss,
        )
    }
}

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
    /** Live open tasks for the collapsible Important section. */
    tasks: List<DuaTask> = emptyList(),
    /** Live artifacts for the horizontal preview strip. */
    artifacts: List<ArtifactItem> = emptyList(),
    /** Closes the hub (Back circle in the top bar). */
    onBack: (() -> Unit)? = null,
    /** Opens Global Search (Search circle in the top bar). */
    onOpenSearch: (() -> Unit)? = null,
    /** Opens the Tasks screen (All tasks row / Important card). */
    onOpenTasks: (() -> Unit)? = null,
    /** Opens the Space / Artifacts tab ("See all"). */
    onOpenArtifacts: (() -> Unit)? = null,
    /** Opens one artifact preview card. */
    onOpenArtifact: ((ArtifactItem) -> Unit)? = null,
    /** Taps the bottom "Ask about <channel>" frosted composer pill. */
    onAskChannel: (() -> Unit)? = null,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    val scheme = MaterialTheme.colorScheme
    val reduceMotion = rememberReduceMotion()
    val density = LocalDensity.current

    val scrollState = rememberScrollState()
    val isDragged by scrollState.interactionSource.collectIsDraggedAsState()
    val morphThresholdPx = with(density) { MorphThresholdDp.toPx() }

    val rawProgress by remember {
        derivedStateOf {
            if (morphThresholdPx <= 0f) 0f else (scrollState.value / morphThresholdPx).coerceIn(0f, 1f)
        }
    }
    val progress by remember { derivedStateOf { smoothstepProgress(rawProgress) } }

    // Velocity-safe detent snap: only snap after drag ends + 160ms settle delay.
    LaunchedEffect(isDragged, scrollState.isScrollInProgress, reduceMotion) {
        if (reduceMotion || isDragged || scrollState.isScrollInProgress) return@LaunchedEffect
        val current = scrollState.value
        val threshold = morphThresholdPx.roundToInt()
        if (current in (threshold * 0.08f).roundToInt()..(threshold * 0.92f).roundToInt()) {
            delay(DetentSettleDelayMs)
            val target = if (scrollState.value < threshold / 2) 0 else threshold
            scrollState.animateScrollTo(target, tween(durationMillis = 220))
        }
    }

    val channelTitle = channel.title.ifBlank { stringResource(R.string.drawer_channel_untitled) }
    val openTasks = remember(tasks) {
        tasks.filter { it.state != DuaTaskState.Completed && it.state != DuaTaskState.Stopped }
            .sortedWith(
                compareBy<DuaTask> {
                    when (it.state) {
                        DuaTaskState.Failed, DuaTaskState.TimedOut -> 0
                        DuaTaskState.Running -> 1
                        else -> 2
                    }
                }.thenByDescending { it.createdAtMs },
            )
    }
    val resolvedTasks = remember(tasks) {
        tasks.filter { it.state == DuaTaskState.Completed }
            .sortedByDescending { it.createdAtMs }
    }
    var importantExpanded by remember { mutableStateOf(true) }
    var resolvedExpanded by remember { mutableStateOf(true) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.bgCanvas)
            .testTag("channel_info"),
    ) {
        // Scrollable body
        Column(
            modifier = Modifier
                .fillMaxWidth()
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
            val meta = listOfNotNull(channel.group?.takeIf { it.isNotBlank() }, channel.subtitle.takeIf { it.isNotBlank() })
            if (meta.isNotEmpty() || channel.everything) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    if (meta.isNotEmpty()) {
                        Text(
                            text = meta.joinToString(stringResource(R.string.meta_separator)),
                            fontFamily = TeamilySansFontFamily,
                            fontSize = HubSize13,
                            color = palette.textSecondary,
                            textAlign = TextAlign.Center,
                        )
                    }
                    if (channel.everything) {
                        Text(
                            text = stringResource(R.string.channel_info_everything_note),
                            fontFamily = TeamilySansFontFamily,
                            fontSize = HubSize13,
                            color = palette.textSecondary,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            // Important · N collapsible section (inline chevron + muted count, flat task items)
            Column(verticalArrangement = Arrangement.spacedBy(spacing.smd)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = sizes.touchTarget)
                        .clickable(
                            role = Role.Button,
                            onClickLabel = stringResource(
                                if (importantExpanded) R.string.channel_hub_collapse_cd else R.string.channel_hub_expand_cd,
                            ),
                        ) { importantExpanded = !importantExpanded }
                        .semantics { heading() }
                        .testTag("channel_hub_important_header"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = palette.textPrimary)) {
                                append(stringResource(R.string.channel_hub_important))
                            }
                            withStyle(SpanStyle(fontWeight = FontWeight.Medium, color = palette.textSecondary)) {
                                append(stringResource(R.string.meta_separator))
                                append(openTasks.size.toString())
                            }
                        },
                        fontFamily = TeamilySansFontFamily,
                        fontSize = HubSize15,
                    )
                    Icon(
                        imageVector = if (importantExpanded) Icons.Outlined.ExpandMore else Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = stringResource(
                            if (importantExpanded) R.string.channel_hub_collapse_cd else R.string.channel_hub_expand_cd,
                        ),
                        tint = palette.textSecondary,
                        modifier = Modifier.size(18.dp),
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
                            fontFamily = TeamilySansFontFamily,
                            fontSize = HubSize14,
                            color = palette.textSecondary,
                            modifier = Modifier.padding(vertical = spacing.xs).testTag("channel_hub_important_empty"),
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(spacing.md)) {
                            openTasks.take(2).forEach { task ->
                                ImportantTaskItem(
                                    task = task,
                                    onClick = { onOpenTasks?.invoke() },
                                )
                            }
                        }
                    }
                }

                // "All tasks >" compact navigation row
                Surface(
                    shape = RoundedCornerShape(HubCardRadius),
                    color = palette.bgSurface,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = sizes.touchTarget)
                        .clickable(enabled = onOpenTasks != null) { onOpenTasks?.invoke() }
                        .testTag("channel_hub_all_tasks"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = spacing.lg, vertical = spacing.smd),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.channel_hub_all_tasks),
                            fontFamily = TeamilySansFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = HubSize15,
                            color = palette.textPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = null,
                            tint = palette.textSecondary,
                        )
                    }
                }

                // Collapsible Resolved · N section (live Completed tasks)
                if (resolvedTasks.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = sizes.touchTarget)
                            .clickable(
                                role = Role.Button,
                                onClickLabel = stringResource(
                                    if (resolvedExpanded) R.string.channel_hub_collapse_resolved_cd else R.string.channel_hub_expand_resolved_cd,
                                ),
                            ) { resolvedExpanded = !resolvedExpanded }
                            .semantics { heading() }
                            .testTag("channel_hub_resolved_header"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = buildAnnotatedString {
                                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = palette.textPrimary)) {
                                    append(stringResource(R.string.channel_hub_resolved))
                                }
                                withStyle(SpanStyle(fontWeight = FontWeight.Medium, color = palette.textSecondary)) {
                                    append(stringResource(R.string.meta_separator))
                                    append(resolvedTasks.size.toString())
                                }
                            },
                            fontFamily = TeamilySansFontFamily,
                            fontSize = HubSize15,
                        )
                        Icon(
                            imageVector = if (resolvedExpanded) Icons.Outlined.ExpandMore else Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = stringResource(
                                if (resolvedExpanded) R.string.channel_hub_collapse_resolved_cd else R.string.channel_hub_expand_resolved_cd,
                            ),
                            tint = palette.textSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    AnimatedVisibility(
                        visible = resolvedExpanded,
                        enter = if (reduceMotion) fadeIn(tween(0)) else expandVertically() + fadeIn(),
                        exit = if (reduceMotion) fadeOut(tween(0)) else shrinkVertically() + fadeOut(),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                            resolvedTasks.take(3).forEach { task ->
                                ResolvedTaskItem(task = task, onClick = { onOpenTasks?.invoke() })
                            }
                        }
                    }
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
                        fontFamily = TeamilySansFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = HubSize17,
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f).semantics { heading() },
                    )
                    if (artifacts.isNotEmpty() && onOpenArtifacts != null) {
                        TextButton(
                            onClick = onOpenArtifacts,
                            modifier = Modifier.defaultMinSize(minHeight = sizes.touchTarget),
                        ) {
                            Text(
                                text = stringResource(R.string.channel_hub_see_all, artifacts.size),
                                fontFamily = TeamilySansFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = HubSize14,
                                color = palette.textSecondary,
                            )
                        }
                    }
                }
                if (artifacts.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(HubCardRadius),
                        color = palette.bgSurface,
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier.fillMaxWidth().testTag("channel_hub_artifacts_empty"),
                    ) {
                        Text(
                            text = stringResource(R.string.channel_hub_artifacts_empty),
                            fontFamily = TeamilySansFontFamily,
                            fontSize = HubSize14,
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
                        items(artifacts.take(10), key = { it.id }) { artifact ->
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
                    ChannelRulesState.Loading -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(modifier = Modifier.size(sizes.iconXl).testTag("channel_info_loading"))
                    }
                    ChannelRulesState.Failed -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.channel_info_rules_failed),
                            fontFamily = TeamilySansFontFamily,
                            fontSize = HubSize14,
                            color = scheme.error,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = onRetry, modifier = Modifier.testTag("channel_info_retry")) {
                            Text(stringResource(R.string.channel_info_retry))
                        }
                    }
                    is ChannelRulesState.Loaded -> if (rules.rules.isEmpty()) {
                        Text(
                            text = stringResource(R.string.channel_info_rules_empty),
                            fontFamily = TeamilySansFontFamily,
                            fontSize = HubSize14,
                            color = palette.textSecondary,
                            modifier = Modifier.testTag("channel_info_rules_empty"),
                        )
                    } else {
                        ChannelInfoCard {
                            rules.rules.forEachIndexed { index, rule ->
                                if (index > 0) HorizontalDivider(color = palette.border)
                                RuleRow(rule = rule, onDelete = { onDeleteRule(rule) })
                            }
                        }
                    }
                }
                if (deleteFailed) {
                    Text(
                        text = stringResource(R.string.channel_info_delete_failed),
                        fontFamily = TeamilySansFontFamily,
                        fontSize = HubSize14,
                        color = scheme.error,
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
                        schedules == null -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(modifier = Modifier.size(sizes.iconXl).testTag("channel_info_schedules_loading"))
                        }
                        schedules.isEmpty() -> Text(
                            text = stringResource(R.string.channel_info_schedules_empty),
                            fontFamily = TeamilySansFontFamily,
                            fontSize = HubSize14,
                            color = palette.textSecondary,
                            modifier = Modifier.testTag("channel_info_schedules_empty"),
                        )
                        else -> ChannelInfoCard {
                            schedules.forEachIndexed { index, trigger ->
                                if (index > 0) HorizontalDivider(color = palette.border)
                                ScheduleRow(trigger)
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = onManageSchedules,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, palette.borderStrong ?: palette.border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = sizes.touchTarget)
                            .testTag("channel_info_manage_schedules"),
                    ) {
                        Text(
                            text = stringResource(R.string.channel_info_manage_schedules),
                            fontFamily = TeamilySansFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = HubSize14,
                            color = palette.textPrimary,
                        )
                    }
                }
            }
        }

        // Fixed top chrome + single shared-element morphing hero Orb
        val heroOrbCurrentSize = lerp(HeroOrbSize, MiniOrbSize, progress)
        val heroTitleSize = lerp(HubSize26, HubSize15, progress)
        val orbTopOffset = lerp(52.dp, 18.dp, progress)
        val collapsedPillAlpha = ((progress - 0.55f) / 0.45f).coerceIn(0f, 1f)
        val expandedTitleAlpha = (1f - progress * 1.4f).coerceIn(0f, 1f)

        val topScrim = Brush.verticalGradient(
            0.0f to palette.bgCanvas.copy(alpha = 0.90f),
            0.52f to palette.bgCanvas.copy(alpha = 0.56f),
            0.84f to palette.bgCanvas.copy(alpha = 0.14f),
            1.0f to Color.Transparent,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(TopBarHeight + 132.dp * (1f - progress))
                .background(topScrim)
                .align(Alignment.TopCenter)
                .testTag("channel_info_hero"),
        ) {
            // Top bar row: frosted glass Back & Search circles (48dp min touch targets)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(TopBarHeight)
                    .padding(horizontal = spacing.md, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(
                    shape = CircleShape,
                    color = palette.bgGlass,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.size(sizes.touchTarget),
                ) {
                    IconButton(
                        onClick = { onBack?.invoke() },
                        enabled = onBack != null,
                        modifier = Modifier.size(sizes.touchTarget).testTag("channel_hub_back"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.channel_hub_back_cd),
                            tint = palette.textPrimary,
                        )
                    }
                }

                // Collapsed dead-center frosted capsule background (fades in smoothly as morph finishes)
                Surface(
                    shape = CircleShape,
                    color = palette.bgGlass,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier
                        .size(width = CollapsedPillWidth, height = CollapsedPillHeight)
                        .graphicsLayer { alpha = collapsedPillAlpha },
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(start = 34.dp, end = 12.dp)) {
                        Text(
                            text = channelTitle,
                            fontFamily = TeamilySansFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = HubSize15,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = palette.bgGlass,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.size(sizes.touchTarget),
                ) {
                    IconButton(
                        onClick = { onOpenSearch?.invoke() },
                        enabled = onOpenSearch != null,
                        modifier = Modifier.size(sizes.touchTarget).testTag("channel_hub_search"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = stringResource(R.string.channel_hub_search_cd),
                            tint = palette.textPrimary,
                        )
                    }
                }
            }

            // Single shared-element live 180-dot Wave-Fold 3D Orb (NO double-Orb overlap)
            val orbCenterShiftX = lerp(0.dp, (-44).dp, progress)
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset {
                        IntOffset(
                            x = orbCenterShiftX.roundToPx(),
                            y = orbTopOffset.roundToPx(),
                        )
                    },
            ) {
                DuaWaveFoldOrb(
                    orbSize = heroOrbCurrentSize,
                    state = DuaSmartOrbState.IDLE,
                    showAmbientHalo = progress < 0.5f,
                    isCompact = progress > 0.5f,
                )
            }

            // Expanded title centered beneath the Orb (fades out cleanly before pill takes over)
            if (expandedTitleAlpha > 0.02f) {
                Text(
                    text = channelTitle,
                    fontFamily = TeamilySansFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = heroTitleSize,
                    color = palette.textPrimary,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset { IntOffset(0, (orbTopOffset + heroOrbCurrentSize + 10.dp).roundToPx()) }
                        .alpha(expandedTitleAlpha)
                        .testTag("channel_info_title"),
                )
            }
        }

        // Bottom floating frosted "Ask about <channel>" composer pill with soft scrim and 1dp borderStrong outline
        val bottomScrim = Brush.verticalGradient(
            0.0f to Color.Transparent,
            0.35f to palette.bgCanvas.copy(alpha = 0.30f),
            1.0f to palette.bgCanvas.copy(alpha = 0.84f),
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(bottomScrim)
                .navigationBarsPadding()
                .padding(start = spacing.s20, end = spacing.s20, top = spacing.md, bottom = spacing.md),
        ) {
            Surface(
                shape = CircleShape,
                color = palette.bgGlass,
                border = BorderStroke(1.dp, palette.borderStrong ?: palette.border),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = sizes.touchTarget)
                    .clickable(enabled = onAskChannel != null) { onAskChannel?.invoke() }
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
                        fontFamily = TeamilySansFontFamily,
                        fontSize = HubSize15,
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

@Composable
private fun ImportantTaskItem(
    task: DuaTask,
    onClick: () -> Unit,
) {
    val palette = teamilyPalette()
    val spacing = LocalDuaGenAISpacing.current
    val statusRes = when (task.state) {
        DuaTaskState.Queued -> R.string.channel_hub_status_queued
        DuaTaskState.Running -> R.string.channel_hub_status_running
        DuaTaskState.Failed -> R.string.channel_hub_status_failed
        DuaTaskState.TimedOut -> R.string.channel_hub_status_timed_out
        DuaTaskState.Completed -> R.string.channel_hub_status_ready
        DuaTaskState.Stopped -> R.string.channel_hub_status_stopped
    }
    val caption = task.error?.takeIf { it.isNotBlank() }
        ?: task.thoughtsSummary.takeIf { it.isNotBlank() }
        ?: task.prompt
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp)
            .testTag("channel_hub_task_${task.id}"),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier.padding(top = 2.dp).size(18.dp),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(
                progress = { if (task.state == DuaTaskState.Running) 0.65f else 1f },
                strokeWidth = 2.dp,
                color = palette.accent,
                trackColor = palette.border,
                modifier = Modifier.size(16.dp),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = task.title,
                fontFamily = TeamilySansFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = HubSize14,
                color = palette.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = palette.accentSoft,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .background(palette.accent, CircleShape),
                        )
                        Text(
                            text = stringResource(statusRes),
                            fontFamily = TeamilySansFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = HubSize12,
                            color = palette.accentText,
                        )
                    }
                }
                if (task.steps.isNotEmpty()) {
                    Text(
                        text = task.steps.first(),
                        fontFamily = TeamilySansFontFamily,
                        fontSize = HubSize12,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (caption.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(HubCardRadius),
                    color = palette.bgSurface,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(spacing.md),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = task.title,
                            fontFamily = TeamilySansFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = HubSize13,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = caption,
                            fontFamily = TeamilySansFontFamily,
                            fontSize = HubSize12,
                            color = palette.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ResolvedTaskItem(
    task: DuaTask,
    onClick: () -> Unit,
) {
    val palette = teamilyPalette()
    val meta = task.thoughtsSummary.takeIf { it.isNotBlank() } ?: task.prompt
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp)
            .testTag("channel_hub_resolved_${task.id}"),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = Icons.Outlined.CheckCircle,
            contentDescription = null,
            tint = palette.accentText,
            modifier = Modifier.padding(top = 2.dp).size(18.dp),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = task.title,
                fontFamily = TeamilySansFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = HubSize14,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (meta.isNotBlank()) {
                Text(
                    text = meta,
                    fontFamily = TeamilySansFontFamily,
                    fontSize = HubSize12,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ArtifactMiniCard(
    artifact: ArtifactItem,
    onClick: () -> Unit,
) {
    val palette = teamilyPalette()
    val spacing = LocalDuaGenAISpacing.current
    val tag = artifact.kind.ifBlank { artifact.type }.uppercase().take(12)
    Column(
        modifier = Modifier
            .width(156.dp)
            .clickable(onClick = onClick)
            .testTag("channel_hub_artifact_${artifact.id}"),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(HubCardRadius),
            color = palette.bgSurface,
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier.fillMaxWidth().height(96.dp),
        ) {
            Column(
                modifier = Modifier.padding(spacing.md),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = palette.accentSoft,
                ) {
                    Text(
                        text = tag,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = HubSize12,
                        color = palette.accentText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                if (artifact.preview.isNotBlank()) {
                    Text(
                        text = artifact.preview,
                        fontFamily = TeamilySansFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = HubSize12,
                        color = palette.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = artifact.title,
            fontFamily = TeamilySansFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = HubSize14,
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = artifact.type + if (artifact.timestamp.isNotBlank()) stringResource(R.string.meta_separator) + artifact.timestamp else "",
            fontFamily = TeamilySansFontFamily,
            fontSize = HubSize12,
            color = palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** A Dua-Duet hub section title: "Saved rules · 2" once the count is known. */
@Composable
private fun ChannelInfoSectionTitle(title: String, count: Int?) {
    Text(
        text = if (count != null) title + stringResource(R.string.meta_separator) + count else title,
        fontFamily = TeamilySansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = HubSize16,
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

/** One schedule of the channel: what Dua does, when, and whether it is on. */
@Composable
private fun ScheduleRow(trigger: AgentTriggerItem) {
    val spacing = LocalDuaGenAISpacing.current
    val palette = teamilyPalette()
    Box(Modifier.fillMaxWidth().testTag("channel_schedule_${trigger.id}")) {
        Row(
            modifier = Modifier.padding(horizontal = spacing.lg, vertical = spacing.s12),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.smd),
        ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = trigger.prompt.trim().ifEmpty { stringResource(R.string.schedule_untitled) },
                fontFamily = TeamilySansFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = HubSize14,
                color = palette.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = cronSummaryText(trigger.cronExpr),
                fontFamily = TeamilySansFontFamily,
                fontSize = HubSize12,
                color = palette.textSecondary,
            )
        }
            Surface(
                shape = CircleShape,
                color = if (trigger.enabled) palette.accentSoft else MaterialTheme.colorScheme.surfaceVariant,
            ) {
                Text(
                    text = stringResource(if (trigger.enabled) R.string.automation_status_active else R.string.automation_status_paused),
                    fontFamily = TeamilySansFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = HubSize12,
                    color = if (trigger.enabled) palette.accentText else palette.textSecondary,
                    modifier = Modifier.padding(horizontal = spacing.smd, vertical = spacing.xxs),
                )
            }
        }
    }
}

/** One saved rule: its text in a hairline card, and Delete. */
@Composable
private fun RuleRow(rule: ChannelRule, onDelete: () -> Unit) {
    val spacing = LocalDuaGenAISpacing.current
    val palette = teamilyPalette()
    Box(Modifier.fillMaxWidth().testTag("channel_rule_${rule.id}")) {
        Row(
            modifier = Modifier.padding(start = spacing.lg, top = spacing.xs, bottom = spacing.xs, end = spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = rule.rule,
                fontFamily = TeamilySansFontFamily,
                fontSize = HubSize14,
                color = palette.textPrimary,
                modifier = Modifier.weight(1f).padding(vertical = spacing.smd),
            )
            IconButton(onClick = onDelete, modifier = Modifier.testTag("channel_rule_delete_${rule.id}")) {
                Icon(
                    Icons.Outlined.Delete,
                    contentDescription = stringResource(R.string.channel_info_delete_rule_cd, rule.rule),
                    tint = palette.textSecondary,
                )
            }
        }
    }
}

@Preview(name = "Everything hub", showBackground = true, widthDp = 411, heightDp = 891)
@Composable
private fun ChannelInfoPreview() = DuaGenAITheme(darkTheme = false) {
    ChannelInfoContent(
        channel = ChatChannel(id = "e", title = "Everything", icon = "everything", everything = true),
        rules = ChannelRulesState.Loaded(
            listOf(ChannelRule("1", "Only important mails, skip ads"), ChannelRule("2", "Update me every morning at 8")),
        ),
        deleteFailed = false,
        onDeleteRule = {},
        onRetry = {},
    )
}
