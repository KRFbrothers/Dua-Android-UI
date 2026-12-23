package ai.duagenai.design.feature.home.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.common.artifactTime
import ai.duagenai.design.core.data.taskNeedsOwner
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.MaxContentWidth
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.frostedChromeShadow
import ai.duagenai.design.core.designsystem.frostedGlassBorder
import ai.duagenai.design.core.designsystem.rememberReduceMotion
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.designsystem.withTabularNumbers
import ai.duagenai.design.core.model.ArtifactItem
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.ui.DuaSmartOrbState
import ai.duagenai.design.core.ui.DuaWaveFoldOrb
import ai.duagenai.design.core.ui.HUB_ARTIFACT_LIMIT
import ai.duagenai.design.core.ui.HubResolvedSection
import ai.duagenai.design.core.ui.HubTaskStateIcon
import ai.duagenai.design.core.ui.ListErrorState
import ai.duagenai.design.core.ui.ListLoadingState
import ai.duagenai.design.core.ui.hubOpenTasks
import ai.duagenai.design.core.ui.hubResolvedTasks
import ai.duagenai.design.core.ui.hubTaskStatus
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** Maps a live artifact to the Everything Hub's preview card, with the Channel Hub's tag and meta. */
private fun ArtifactItem.toEverythingHubArtifact(metaSeparator: String): EverythingHubArtifact = EverythingHubArtifact(
    id = id,
    tag = kind.ifBlank { type }.uppercase().take(12),
    caption = preview.lineSequence().firstOrNull { it.isNotBlank() }?.trim().orEmpty(),
    title = title,
    meta = listOf(type, artifactTime(this)).filter { it.isNotBlank() }.joinToString(metaSeparator),
)

private data class EverythingHubArtifact(
    val id: String,
    val tag: String,
    val caption: String,
    val title: String,
    val meta: String,
)

/**
 * How far the Everything Hub scrolls, in px, to fold its header: [collapsePx], or all of [maxScroll] when the
 * content is shorter than that, so the header can always finish folding.
 */
internal fun hubCollapseRange(collapsePx: Int, maxScroll: Int): Int = minOf(collapsePx, maxScroll)

/** Where a scroll that stops at [scroll] settles: the nearer end of [range], or null when the header is at rest. */
internal fun hubSettleTarget(scroll: Int, range: Int): Int? = when {
    scroll <= 0 || scroll >= range -> null
    scroll * 2 < range -> 0
    else -> range
}

/**
 * The Everything Hub tab, where all task work starts, matching `01_home_dua_mode_light/code.html` (`.view-hub`):
 * frosted Back/Search circles, scroll-morphing Dua Orb + "Everything" title,
 * collapsible Important section (the top tasks that need the owner) with status pills & mini doc preview cards,
 * All tasks shortcut with the open count, horizontal Canvases row, Agents card,
 * and bottom "Ask about Everything" composer above the shared dock ([bottomBar]).
 */
@Composable
internal fun EverythingHubScreen(
    /**
     * All of the owner's tasks. The first [HUB_IMPORTANT_LIMIT] that need the owner are listed under Important, the
     * open ones are counted in All tasks, and the Completed ones are under Resolved.
     */
    tasks: List<DuaTask>,
    onBack: () -> Unit,
    onOpenTasks: () -> Unit,
    onOpenTask: (DuaTask) -> Unit,
    onOpenArtifact: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSpace: () -> Unit,
    onOpenAgents: () -> Unit,
    onAsk: (String) -> Unit,
    onAttach: () -> Unit,
    onOpenVoiceLive: () -> Unit,
    bottomBar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    /** The owner's artifacts, newest first as the Space list returns them. */
    artifacts: List<ArtifactItem> = emptyList(),
    /** Whether [tasks] has been read, so the hub never says "Nothing urgent" about a list it could not load. */
    tasksLoad: HubTasksLoad = HubTasksLoad.Loaded,
    onRetryTasks: () -> Unit = {},
) {
    val palette = teamilyPalette()
    val sizes = LocalDuaGenAISizes.current
    val spacing = LocalDuaGenAISpacing.current
    val openTasks = remember(tasks) { hubOpenTasks(tasks) }
    val importantTasks = remember(openTasks) { openTasks.filter(::taskNeedsOwner) }
    val resolvedTasks = remember(tasks) { hubResolvedTasks(tasks) }
    val metaSeparator = stringResource(R.string.meta_separator)
    val artifactCards = remember(artifacts, metaSeparator) {
        artifacts.take(HUB_ARTIFACT_LIMIT).map { it.toEverythingHubArtifact(metaSeparator) }
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val scrollState = rememberScrollState()
    var importantExpanded by remember { mutableStateOf(true) }

    // Continuous 0..1 collapse progress matching .morph-header in code.html.
    val collapsePx = with(androidx.compose.ui.platform.LocalDensity.current) { 110.dp.roundToPx() }
    val collapse by remember(collapsePx) {
        derivedStateOf {
            val range = hubCollapseRange(collapsePx, scrollState.maxValue)
            if (range <= 0) 0f else (scrollState.value.toFloat() / range).coerceIn(0f, 1f)
        }
    }
    // The header rests open or folded, never half way.
    val reduceMotion = rememberReduceMotion()
    LaunchedEffect(scrollState, collapsePx, reduceMotion) {
        snapshotFlow { scrollState.isScrollInProgress to scrollState.maxValue }.collect { (scrolling, max) ->
            val target = if (scrolling) null else hubSettleTarget(scrollState.value, hubCollapseRange(collapsePx, max))
            // Its own job: a drag cancels the settle, not this collector.
            if (target != null) {
                launch { if (reduceMotion) scrollState.scrollTo(target) else scrollState.animateScrollTo(target) }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.bgCanvas)
            .statusBarsPadding()
            .wrapContentWidth(Alignment.CenterHorizontally)
            .widthIn(max = MaxContentWidth)
            .fillMaxSize()
            .testTag("everything_hub_screen"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .testTag("everything_hub_scroll")
                .verticalScroll(scrollState)
                .navigationBarsPadding()
                .padding(horizontal = spacing.homeGutter)
                // The bottom clears the composer and the dock.
                .padding(top = 184.dp, bottom = 176.dp),
            verticalArrangement = Arrangement.spacedBy(spacing.lg),
        ) {
            // Important · N accordion
            val importantState = stringResource(
                if (importantExpanded) R.string.home_section_expanded else R.string.home_section_collapsed,
            )
            val importantToggleLabel = stringResource(
                if (importantExpanded) R.string.channel_hub_collapse_cd else R.string.channel_hub_expand_cd,
            )
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = sizes.touchTarget)
                        .clickable(role = Role.Button, onClickLabel = importantToggleLabel) {
                            importantExpanded = !importantExpanded
                        }
                        .semantics {
                            heading()
                            stateDescription = importantState
                        }
                        .testTag("everything_hub_important_header"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.smd),
                ) {
                    Text(
                        text = stringResource(R.string.channel_hub_important),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                    )
                    // No count for a list that is not read yet: "0" would be a guess.
                    if (tasksLoad == HubTasksLoad.Loaded || importantTasks.isNotEmpty()) {
                        Text(
                            text = "· ${importantTasks.size}",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textSecondary,
                        )
                    }
                    Icon(
                        imageVector = if (importantExpanded) Icons.Outlined.KeyboardArrowDown else Icons.Outlined.KeyboardArrowRight,
                        contentDescription = null,
                        tint = palette.textSecondary,
                        modifier = Modifier.size(sizes.iconBase),
                    )
                }
                androidx.compose.animation.AnimatedVisibility(visible = importantExpanded) {
                    if (importantTasks.isEmpty() && tasksLoad == HubTasksLoad.Loading) {
                        ListLoadingState(
                            contentDescription = stringResource(R.string.everything_hub_tasks_loading),
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "everything_hub_tasks_loading",
                        )
                    } else if (importantTasks.isEmpty() && tasksLoad == HubTasksLoad.Loaded) {
                        Text(
                            text = stringResource(R.string.everything_hub_important_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary,
                            modifier = Modifier.padding(top = spacing.xs),
                        )
                    } else {
                        Column(
                            modifier = Modifier.padding(top = spacing.xs),
                            verticalArrangement = Arrangement.spacedBy(spacing.s12),
                        ) {
                            // Tasks from an earlier load stay below the error.
                            if (tasksLoad == HubTasksLoad.Failed) {
                                ListErrorState(
                                    message = stringResource(R.string.tasks_load_error),
                                    onRetry = onRetryTasks,
                                    retryContentDescription = stringResource(R.string.everything_hub_tasks_retry_cd),
                                    signInContentDescription = stringResource(R.string.action_sign_in),
                                    modifier = Modifier.fillMaxWidth(),
                                    testTag = "everything_hub_tasks_error",
                                )
                            }
                            importantTasks.take(HUB_IMPORTANT_LIMIT).forEach { task ->
                                EverythingHubTaskRow(
                                    task = task,
                                    onClick = { onOpenTask(task) },
                                )
                            }
                        }
                    }
                }
            }

            // All tasks row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = sizes.touchTarget)
                    .clickable(role = Role.Button, onClick = onOpenTasks)
                    .semantics { heading() },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.channel_hub_all_tasks),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                )
                Text(
                    // No number until the list is read, as in the Important header.
                    text = if (tasksLoad == HubTasksLoad.Loaded || openTasks.isNotEmpty()) {
                        pluralStringResource(R.plurals.everything_hub_open_count, openTasks.size, openTasks.size)
                    } else {
                        stringResource(R.string.everything_hub_open_tasks)
                    },
                    style = MaterialTheme.typography.bodyMedium.withTabularNumbers(),
                    color = palette.textSecondary,
                )
            }

            // Collapsible Resolved · N section, the same shared section as the Channel Hub
            HubResolvedSection(
                tasks = resolvedTasks,
                onTaskClick = onOpenTask,
                headerTag = "everything_hub_resolved_section",
                itemTagPrefix = "everything_hub_resolved_",
            )

            // Canvases header + horizontal card row (.artifacts-row)
            Column(verticalArrangement = Arrangement.spacedBy(spacing.smd)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = sizes.touchTarget)
                        .clickable(role = Role.Button, onClick = onOpenSpace)
                        .semantics { heading() },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.channel_hub_artifacts),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                    )
                    Text(
                        text = stringResource(R.string.everything_hub_see_all),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                    )
                }
                if (artifactCards.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(spacing.s12),
                        contentPadding = PaddingValues(end = spacing.xs),
                    ) {
                        items(artifactCards, key = { it.id }) { item ->
                            EverythingHubArtifactCard(
                                artifact = item,
                                onClick = { onOpenArtifact(item.id) },
                            )
                        }
                    }
                }
            }

            // Agents card (.settings-group)
            Surface(
                shape = TeamilyShapes.card,
                color = palette.bgSurface,
                border = BorderStroke(sizes.strokeThin, palette.border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clickable(onClick = onOpenAgents)
                        .padding(horizontal = spacing.lg),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.s12),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.SmartToy,
                            contentDescription = null,
                            tint = palette.textPrimary,
                            modifier = Modifier.size(sizes.iconBase),
                        )
                        Text(
                            text = stringResource(R.string.home_tab_agents),
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                            color = palette.textPrimary,
                        )
                    }
                    Icon(
                        imageVector = Icons.Outlined.KeyboardArrowRight,
                        contentDescription = null,
                        tint = palette.textSecondary,
                        modifier = Modifier.size(sizes.iconBase),
                    )
                }
            }
        }

        // Top floating scrim + Back/Search circles + shared-element morphing Orb/Title -> frosted pill
        val hubScope = rememberCoroutineScope()
        val density = androidx.compose.ui.platform.LocalDensity.current
        // The orb reaches the pill first and the title follows, so they never cross; the pill fades in last.
        val orbCollapse = (collapse / 0.6f).coerceIn(0f, 1f)
        val pillAlpha = ((collapse - 0.75f) / 0.25f).coerceIn(0f, 1f)
        val pillScale = 0.92f + 0.08f * pillAlpha
        val orbTxPx = with(density) { (-44f * orbCollapse).dp.toPx() }
        val orbTyPx = with(density) { (-54f * orbCollapse).dp.toPx() }
        val titleTxPx = with(density) { (16f * collapse).dp.toPx() }
        val titleTyPx = with(density) { (-112f * collapse).dp.toPx() }
        val morphOrbSize = androidx.compose.ui.unit.lerp(78.dp, 28.dp, orbCollapse)
        val morphTitleScale = 1f - 0.32f * collapse

        // The fade behind the header shrinks with it, so the first section is not dimmed.
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(androidx.compose.ui.unit.lerp(176.dp, 96.dp, collapse))
                .background(
                    Brush.verticalGradient(
                        0f to palette.bgCanvas.copy(alpha = 0.90f),
                        0.55f to palette.bgCanvas.copy(alpha = 0.56f),
                        0.85f to palette.bgCanvas.copy(alpha = 0.14f),
                        1f to Color.Transparent,
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(176.dp),
        ) {
            // Back and Search frosted circles (always pinned on top corners)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.homeGutter, vertical = spacing.s12),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    onClick = onBack,
                    shape = CircleShape,
                    color = palette.bgGlass,
                    border = frostedGlassBorder(sizes.strokeThin),
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .frostedChromeShadow(CircleShape)
                        .size(sizes.touchTarget),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.everything_hub_back_cd),
                            tint = palette.textPrimary,
                            modifier = Modifier.size(sizes.iconBase),
                        )
                    }
                }
                Surface(
                    onClick = onOpenSearch,
                    shape = CircleShape,
                    color = palette.bgGlass,
                    border = frostedGlassBorder(sizes.strokeThin),
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .frostedChromeShadow(CircleShape)
                        .size(sizes.touchTarget),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = stringResource(R.string.everything_hub_search_cd),
                            tint = palette.textPrimary,
                            modifier = Modifier.size(sizes.iconBase),
                        )
                    }
                }
            }

            // Collapsed frosted center pill background (fades in between Back & Search)
            if (pillAlpha > 0.01f) {
                Surface(
                    onClick = { hubScope.launch { scrollState.animateScrollTo(0) } },
                    shape = CircleShape,
                    color = palette.bgGlass,
                    border = frostedGlassBorder(sizes.strokeThin),
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = spacing.s12)
                        .width(152.dp)
                        .height(sizes.touchTarget)
                        .frostedChromeShadow(CircleShape)
                        .graphicsLayer {
                            alpha = pillAlpha
                            scaleX = pillScale
                            scaleY = pillScale
                        },
                ) {}
            }

            // Single shared-element Dua Orb: centered 78dp -> 28dp left inside pill
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 51.dp)
                    .size(78.dp)
                    .graphicsLayer {
                        translationX = orbTxPx
                        translationY = orbTyPx
                    },
                contentAlignment = Alignment.Center,
            ) {
                DuaWaveFoldOrb(
                    orbSize = morphOrbSize,
                    state = DuaSmartOrbState.IDLE,
                    showAmbientHalo = collapse < 0.5f,
                    isCompact = collapse >= 0.5f,
                )
            }

            // Single shared-element "Everything" title: centered large -> compact right of orb in pill
            Text(
                text = stringResource(R.string.everything_hub_title),
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 132.dp)
                    .semantics { heading() }
                    .graphicsLayer {
                        translationX = titleTxPx
                        translationY = titleTyPx
                        scaleX = morphTitleScale
                        scaleY = morphTitleScale
                    },
            )
        }

        // Bottom frosted "Ask about Everything" composer, then the dock, laid out as on Dua home
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.35f to palette.bgCanvas.copy(alpha = 0.30f),
                        1f to palette.bgCanvas.copy(alpha = 0.82f),
                    ),
                )
                .padding(top = spacing.s12),
        ) {
            DuaHomeComposer(
                onSend = onAsk,
                onAttach = onAttach,
                onOpenVoiceLive = onOpenVoiceLive,
                snackbarHostState = snackbarHostState,
                modifier = Modifier.testTag("everything_hub_composer"),
                placeholder = stringResource(R.string.everything_hub_ask_hint),
            )
            Spacer(Modifier.height(4.dp))
            bottomBar()
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = spacing.s146),
        )
    }
}

/** How far the read of the Everything Hub's tasks got. */
enum class HubTasksLoad { Loading, Loaded, Failed }

/** How many tasks that need the owner the Everything Hub lists; All tasks has the rest. */
private const val HUB_IMPORTANT_LIMIT = 3

@Composable
private fun EverythingHubTaskRow(
    task: DuaTask,
    onClick: () -> Unit,
) {
    val palette = teamilyPalette()
    val spacing = LocalDuaGenAISpacing.current
    val status = hubTaskStatus(task.state, palette)
    val stateLabel = when (task.state) {
        ai.duagenai.design.core.model.DuaTaskState.Running -> stringResource(R.string.everything_hub_state_running)
        ai.duagenai.design.core.model.DuaTaskState.Queued -> stringResource(R.string.everything_hub_state_queued)
        ai.duagenai.design.core.model.DuaTaskState.Completed -> stringResource(R.string.everything_hub_state_completed)
        ai.duagenai.design.core.model.DuaTaskState.Failed -> stringResource(R.string.everything_hub_state_failed)
        ai.duagenai.design.core.model.DuaTaskState.Stopped -> stringResource(R.string.everything_hub_state_stopped)
        ai.duagenai.design.core.model.DuaTaskState.TimedOut -> stringResource(R.string.everything_hub_state_timed_out)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(spacing.s12),
        verticalAlignment = Alignment.Top,
    ) {
        // The state's icon and colour, so a failed task never looks like a healthy one.
        HubTaskStateIcon(task.state)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            Text(
                text = task.title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            // Inline status pill (.status-pill-inline)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.smd),
            ) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(status.fill)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(status.ink),
                    )
                    Text(
                        text = stateLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = status.ink,
                    )
                }
            }
            // Mini doc preview card (.mini-doc-preview)
            val detail = task.error ?: task.thoughtsSummary.takeIf { it.isNotBlank() }
            if (!detail.isNullOrBlank()) {
                Surface(
                    shape = TeamilyShapes.md,
                    color = palette.bgSurface,
                    border = BorderStroke(LocalDuaGenAISizes.current.strokeThin, palette.border),
                    modifier = Modifier
                        .padding(top = spacing.xs)
                        .widthIn(max = 264.dp),
                ) {
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun EverythingHubArtifactCard(
    artifact: EverythingHubArtifact,
    onClick: () -> Unit,
) {
    val palette = teamilyPalette()
    Column(
        modifier = Modifier
            .width(156.dp)
            .clickable(onClick = onClick),
    ) {
        Surface(
            shape = TeamilyShapes.md,
            color = palette.bgSurface,
            border = BorderStroke(LocalDuaGenAISizes.current.strokeThin, palette.borderStrong ?: palette.border),
            modifier = Modifier
                .fillMaxWidth()
                .height(96.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(palette.accentSoft)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = artifact.tag,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.accentText,
                        maxLines = 1,
                    )
                }
                Text(
                    text = artifact.caption,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                    color = palette.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = artifact.title,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = artifact.meta,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
