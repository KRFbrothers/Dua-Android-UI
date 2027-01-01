package ai.duagenai.design.core.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.TeamilyPalette
import ai.duagenai.design.core.designsystem.frostedChromeShadow
import ai.duagenai.design.core.designsystem.frostedGlass
import ai.duagenai.design.core.designsystem.rememberReduceMotion
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.designsystem.withTabularNumbers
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp

// Shared building blocks of the two Everything Hubs: the Home Everything Hub (EverythingHubScreen in
// feature/home/ui/HomeScreen.kt) and the Channel Hub (ChannelInfoContent in core/ui/ChannelInfoSheet.kt).

/** How many artifact cards a hub's horizontal Artifacts row shows. */
internal const val HUB_ARTIFACT_LIMIT = 10

/** How many resolved tasks a hub's Resolved section lists. */
private const val HUB_RESOLVED_LIMIT = 3

/** A hub's open tasks: not Completed or Stopped, Failed or Timed out first, then Running, then the rest; newest first. */
internal fun hubOpenTasks(tasks: List<DuaTask>): List<DuaTask> =
    tasks
        .filter { it.state != DuaTaskState.Completed && it.state != DuaTaskState.Stopped }
        .sortedWith(
            compareBy<DuaTask> {
                when (it.state) {
                    DuaTaskState.Failed, DuaTaskState.TimedOut -> 0
                    DuaTaskState.Running -> 1
                    else -> 2
                }
            }.thenByDescending { it.createdAtMs },
        )

/** A hub's resolved tasks: Completed only, newest first. */
internal fun hubResolvedTasks(tasks: List<DuaTask>): List<DuaTask> =
    tasks
        .filter { it.state == DuaTaskState.Completed }
        .sortedByDescending { it.createdAtMs }

/** The icon and pill colours of one task state in both hubs. */
internal data class HubTaskStatus(
    val icon: ImageVector,
    val ink: Color,
    val fill: Color,
)

/** Green only for a task that runs or is done; red for Failed, amber for Timed out, neutral for the rest. */
internal fun hubTaskStatus(
    state: DuaTaskState,
    palette: TeamilyPalette,
): HubTaskStatus =
    when (state) {
        DuaTaskState.Running -> HubTaskStatus(DuaIcons.RefreshCw, palette.accentText, palette.accentSoft)
        DuaTaskState.Completed -> HubTaskStatus(DuaIcons.CheckCircle2, palette.accentText, palette.accentSoft)
        DuaTaskState.Failed -> HubTaskStatus(DuaIcons.AlertCircle, palette.dangerInk, palette.dangerSoft)
        DuaTaskState.TimedOut -> HubTaskStatus(DuaIcons.Clock, palette.warning, palette.warningSoft)
        DuaTaskState.Queued -> HubTaskStatus(DuaIcons.Circle, palette.textSecondary, palette.surfaceRecessed)
        DuaTaskState.Stopped -> HubTaskStatus(DuaIcons.Ban, palette.textSecondary, palette.surfaceRecessed)
    }

/** The 20dp state icon that leads a hub's task row; the pill beside it says the state in words. */
@Composable
internal fun HubTaskStateIcon(
    state: DuaTaskState,
    modifier: Modifier = Modifier,
) {
    val status = hubTaskStatus(state, teamilyPalette())
    Icon(
        imageVector = status.icon,
        contentDescription = null,
        tint = status.ink,
        modifier =
            modifier
                .size(LocalDuaGenAISizes.current.iconBase)
                .testTag("hub_task_state_${state.name.lowercase()}"),
    )
}

/**
 * The collapsible "Resolved · N" section both hubs draw under All tasks: a 48dp header that expands or
 * collapses the list, then up to [HUB_RESOLVED_LIMIT] resolved tasks. Draws nothing when [tasks] is empty.
 * [headerTag] and [itemTagPrefix] keep each hub's own test tags.
 */
@Composable
internal fun HubResolvedSection(
    tasks: List<DuaTask>,
    onTaskClick: (DuaTask) -> Unit,
    headerTag: String,
    itemTagPrefix: String,
) {
    if (tasks.isEmpty()) return
    val palette = teamilyPalette()
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val reduceMotion = rememberReduceMotion()
    var expanded by remember { mutableStateOf(true) }
    val toggleLabel =
        stringResource(
            if (expanded) R.string.channel_hub_collapse_resolved_cd else R.string.channel_hub_expand_resolved_cd,
        )
    Column {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = sizes.touchTarget)
                    .clickable(role = Role.Button, onClickLabel = toggleLabel) { expanded = !expanded }
                    .semantics { heading() }
                    .testTag(headerTag),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.smd),
        ) {
            Text(
                text =
                    buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = palette.textPrimary)) {
                            append(stringResource(R.string.channel_hub_resolved))
                        }
                        withStyle(SpanStyle(fontWeight = FontWeight.Medium, color = palette.textSecondary)) {
                            append(stringResource(R.string.meta_separator))
                            append(tasks.size.toString())
                        }
                    },
                style = MaterialTheme.typography.bodyLarge.withTabularNumbers(),
            )
            Icon(
                imageVector = if (expanded) DuaIcons.ChevronDown else DuaIcons.ChevronRight,
                contentDescription = null,
                tint = palette.textSecondary,
                modifier = Modifier.size(sizes.iconBase),
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = if (reduceMotion) fadeIn(tween(0)) else expandVertically() + fadeIn(),
            exit = if (reduceMotion) fadeOut(tween(0)) else shrinkVertically() + fadeOut(),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.smd)) {
                tasks.take(HUB_RESOLVED_LIMIT).forEach { task ->
                    HubResolvedTaskRow(
                        task = task,
                        onClick = { onTaskClick(task) },
                        modifier = Modifier.testTag(itemTagPrefix + task.id),
                    )
                }
            }
        }
    }
}

/** One resolved task row: a check circle, the title, and its summary or prompt; at least 48dp tall. */
@Composable
private fun HubResolvedTaskRow(
    task: DuaTask,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = teamilyPalette()
    val meta = task.thoughtsSummary.takeIf { it.isNotBlank() } ?: task.prompt
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(LocalDuaGenAISpacing.current.s12),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = DuaIcons.CheckCircle2,
            contentDescription = null,
            tint = palette.accentText,
            modifier = Modifier.size(LocalDuaGenAISizes.current.iconBase),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = task.title,
                style = MaterialTheme.typography.titleSmall,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (meta.isNotBlank()) {
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Fixed layout size of the morphing hero orb so [DuaWaveFoldOrb] never rebuilds brushes per scroll frame. */
internal val HubMorphOrbSize: Dp = 78.dp

/** Draw-phase scale factor that shrinks [HubMorphOrbSize] to 28dp inside `graphicsLayer`. */
internal const val HUB_MORPH_ORB_COLLAPSED_SCALE: Float = 28f / 78f

/**
 * Per-screen visual and motion configuration for [HubMorphHeader].
 * Preserves each hub's exact scrim heights, button chrome, orb path, pill curve, and title morph.
 */
@Immutable
internal data class HubMorphHeaderSpec(
    val expandedScrimHeight: Dp,
    val collapsedScrimHeight: Dp,
    val scrimMidStop1: Float,
    val scrimMidStop2: Float,
    val topBarHeight: Dp?,
    val topBarHorizontalPadding: Dp,
    val topBarVerticalPadding: Dp,
    val useFrostedGlassChrome: Boolean,
    val collapsedPillWidth: Dp,
    val collapsedPillHeight: Dp,
    val collapsedPillTopPadding: Dp,
    val showTitleInsideCollapsedPill: Boolean,
    val pillFadeStart: Float,
    val pillMinScale: Float,
    val orbCollapseEnd: Float,
    val orbInitialTopPadding: Dp,
    val orbCollapsedTxDp: Float,
    val orbCollapsedTyDp: Float,
    val compactStrictGreaterThanHalf: Boolean,
    val expandedTitleStyle: TextStyle,
    val expandedTitleTopPadding: Dp,
    val titleCollapsedTxDp: Float,
    val titleCollapsedTyDp: Float,
    val titleCollapsedScale: Float,
    val expandedTitleTransformOrigin: TransformOrigin,
    val fadeOutExpandedTitle: Boolean,
) {
    fun orbProgress(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        return if (orbCollapseEnd >= 1f) p else (p / orbCollapseEnd).coerceIn(0f, 1f)
    }

    fun pillAlpha(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        val span = (1f - pillFadeStart).coerceAtLeast(0.001f)
        return ((p - pillFadeStart) / span).coerceIn(0f, 1f)
    }

    fun pillScale(alpha: Float): Float = lerp(pillMinScale, 1f, alpha)

    fun expandedTitleAlpha(progress: Float): Float =
        if (fadeOutExpandedTitle) (1f - progress.coerceIn(0f, 1f) * 1.4f).coerceIn(0f, 1f) else 1f

    fun showAmbientHalo(progress: Float): Boolean = progress.coerceIn(0f, 1f) < 0.5f

    fun isOrbCompact(progress: Float): Boolean {
        val p = progress.coerceIn(0f, 1f)
        return if (compactStrictGreaterThanHalf) p > 0.5f else p >= 0.5f
    }
}

/** Visual spec matching `EverythingHubScreen`. */
@Composable
internal fun rememberEverythingHubHeaderSpec(): HubMorphHeaderSpec {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val titleStyle = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.SemiBold)
    return remember(spacing, sizes, titleStyle) {
        HubMorphHeaderSpec(
            expandedScrimHeight = 176.dp,
            collapsedScrimHeight = 96.dp,
            scrimMidStop1 = 0.55f,
            scrimMidStop2 = 0.85f,
            topBarHeight = null,
            topBarHorizontalPadding = spacing.homeGutter,
            topBarVerticalPadding = spacing.s12,
            useFrostedGlassChrome = true,
            collapsedPillWidth = 152.dp,
            collapsedPillHeight = sizes.touchTarget,
            collapsedPillTopPadding = spacing.s12,
            showTitleInsideCollapsedPill = false,
            pillFadeStart = 0.75f,
            pillMinScale = 0.92f,
            orbCollapseEnd = 0.6f,
            orbInitialTopPadding = 51.dp,
            orbCollapsedTxDp = -44f,
            orbCollapsedTyDp = -54f,
            compactStrictGreaterThanHalf = false,
            expandedTitleStyle = titleStyle,
            expandedTitleTopPadding = 132.dp,
            titleCollapsedTxDp = 16f,
            titleCollapsedTyDp = -112f,
            titleCollapsedScale = 0.68f,
            expandedTitleTransformOrigin = TransformOrigin.Center,
            fadeOutExpandedTitle = false,
        )
    }
}

/** Visual spec matching `ChannelInfoContent`. */
@Composable
internal fun rememberChannelInfoHeaderSpec(): HubMorphHeaderSpec {
    val spacing = LocalDuaGenAISpacing.current
    val expandedTitleStyle = DuaGenAITextStyles.heroHeading
    val collapsedFontSize = MaterialTheme.typography.bodyLarge.fontSize.value
    val expandedFontSize = expandedTitleStyle.fontSize.value
    val collapsedScale = if (expandedFontSize > 0f) collapsedFontSize / expandedFontSize else 1f
    return remember(spacing, expandedTitleStyle, collapsedScale) {
        HubMorphHeaderSpec(
            expandedScrimHeight = 52.dp + 132.dp,
            collapsedScrimHeight = 52.dp,
            scrimMidStop1 = 0.52f,
            scrimMidStop2 = 0.84f,
            topBarHeight = 52.dp,
            topBarHorizontalPadding = spacing.md,
            topBarVerticalPadding = 2.dp,
            useFrostedGlassChrome = false,
            collapsedPillWidth = 146.dp,
            collapsedPillHeight = 48.dp,
            collapsedPillTopPadding = 2.dp,
            showTitleInsideCollapsedPill = true,
            pillFadeStart = 0.55f,
            pillMinScale = 1f,
            orbCollapseEnd = 1f,
            orbInitialTopPadding = 52.dp,
            orbCollapsedTxDp = -44f,
            // Translates the fixed 78dp orb center from 52dp top (91dp center) to 18dp top at 28dp visual size (32dp center).
            orbCollapsedTyDp = -59f,
            compactStrictGreaterThanHalf = true,
            expandedTitleStyle = expandedTitleStyle,
            expandedTitleTopPadding = 140.dp,
            titleCollapsedTxDp = 0f,
            titleCollapsedTyDp = -84f,
            titleCollapsedScale = collapsedScale,
            expandedTitleTransformOrigin = TransformOrigin(0.5f, 0f),
            fadeOutExpandedTitle = true,
        )
    }
}

/**
 * Shared draw-phase morphing header used by both the Home Everything Hub (`EverythingHubScreen`) and
 * the Channel Hub (`ChannelInfoContent`).
 *
 * Reads [progressProvider] only inside draw-phase `graphicsLayer` blocks and discrete boolean
 * `derivedStateOf` threshold gates so continuous scrolling causes zero root recompositions, zero
 * scrim relayouts/brush reallocations, and keeps [DuaWaveFoldOrb] at a constant [HubMorphOrbSize].
 */
@Composable
internal fun HubMorphHeader(
    title: String,
    progressProvider: () -> Float,
    spec: HubMorphHeaderSpec,
    onBack: (() -> Unit)?,
    onOpenSearch: (() -> Unit)?,
    backContentDescription: String,
    searchContentDescription: String,
    modifier: Modifier = Modifier,
    onCollapsedPillClick: (() -> Unit)? = null,
    heroTestTag: String? = null,
    titleTestTag: String? = null,
    backTestTag: String? = null,
    searchTestTag: String? = null,
    pillTestTag: String? = null,
    scrimTestTag: String? = null,
    orbContainerTestTag: String? = null,
    orbContent: @Composable (
        orbSize: Dp,
        showAmbientHalo: Boolean,
        isCompact: Boolean,
    ) -> Unit = { orbSize, showAmbientHalo, isCompact ->
        DuaWaveFoldOrb(
            orbSize = orbSize,
            state = DuaSmartOrbState.IDLE,
            showAmbientHalo = showAmbientHalo,
            isCompact = isCompact,
        )
    },
) {
    val palette = teamilyPalette()
    val sizes = LocalDuaGenAISizes.current
    val chromeBorder =
        if (spec.useFrostedGlassChrome) {
            null
        } else {
            BorderStroke(1.dp, palette.border)
        }
    val topScrim =
        remember(palette.bgCanvas, spec.scrimMidStop1, spec.scrimMidStop2) {
            Brush.verticalGradient(
                0.0f to palette.bgCanvas.copy(alpha = 0.90f),
                spec.scrimMidStop1 to palette.bgCanvas.copy(alpha = 0.56f),
                spec.scrimMidStop2 to palette.bgCanvas.copy(alpha = 0.14f),
                1.0f to Color.Transparent,
            )
        }
    val collapsedScrimRatio =
        remember(spec.expandedScrimHeight, spec.collapsedScrimHeight) {
            if (spec.expandedScrimHeight.value > 0f) {
                (spec.collapsedScrimHeight.value / spec.expandedScrimHeight.value).coerceIn(0f, 1f)
            } else {
                1f
            }
        }

    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .height(spec.expandedScrimHeight)
                .then(if (heroTestTag != null) Modifier.testTag(heroTestTag) else Modifier),
    ) {
        // Cached top scrim scaled in the draw phase around top-center (zero relayouts, zero brush reallocations).
        Box(
            modifier =
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(spec.expandedScrimHeight)
                    .then(if (scrimTestTag != null) Modifier.testTag(scrimTestTag) else Modifier)
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(0.5f, 0f)
                        val p = progressProvider().coerceIn(0f, 1f)
                        scaleY = lerp(1f, collapsedScrimRatio, p)
                    }.background(topScrim),
        )

        // Back and Search frosted circles pinned on top corners.
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .then(if (spec.topBarHeight != null) Modifier.height(spec.topBarHeight) else Modifier)
                    .padding(horizontal = spec.topBarHorizontalPadding, vertical = spec.topBarVerticalPadding),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HubChromeIconButton(
                icon = DuaIcons.ArrowLeft,
                contentDescription = backContentDescription,
                onClick = onBack,
                border = chromeBorder,
                useFrostedGlassChrome = spec.useFrostedGlassChrome,
                testTag = backTestTag,
                iconSize = LocalDuaGenAISizes.current.iconLg,
            )
            HubChromeIconButton(
                icon = DuaIcons.Search,
                contentDescription = searchContentDescription,
                onClick = onOpenSearch,
                border = chromeBorder,
                useFrostedGlassChrome = spec.useFrostedGlassChrome,
                testTag = searchTestTag,
            )
        }

        // Collapsed frosted center pill (isolated so clickability threshold flips never recompose the header).
        HubCollapsedPill(
            title = title,
            progressProvider = progressProvider,
            spec = spec,
            border = chromeBorder,
            onClick = onCollapsedPillClick,
            testTag = pillTestTag,
            modifier =
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = spec.collapsedPillTopPadding),
        )

        // Single shared-element Dua Orb: fixed 78dp layout size scaled & translated inside graphicsLayer.
        HubMorphOrb(
            progressProvider = progressProvider,
            spec = spec,
            orbContent = orbContent,
            modifier =
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = spec.orbInitialTopPadding)
                    .then(if (orbContainerTestTag != null) Modifier.testTag(orbContainerTestTag) else Modifier),
        )

        // Expanded title: fixed text style animated entirely inside graphicsLayer.
        Text(
            text = title,
            style = spec.expandedTitleStyle,
            color = palette.textPrimary,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier =
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = spec.expandedTitleTopPadding)
                    .semantics { heading() }
                    .graphicsLayer {
                        val p = progressProvider().coerceIn(0f, 1f)
                        transformOrigin = spec.expandedTitleTransformOrigin
                        translationX = (spec.titleCollapsedTxDp * p).dp.toPx()
                        translationY = (spec.titleCollapsedTyDp * p).dp.toPx()
                        val scale = lerp(1f, spec.titleCollapsedScale, p)
                        scaleX = scale
                        scaleY = scale
                        alpha = spec.expandedTitleAlpha(p)
                    }.then(if (titleTestTag != null) Modifier.testTag(titleTestTag) else Modifier),
        )
    }
}

@Composable
private fun HubChromeIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: (() -> Unit)?,
    border: BorderStroke?,
    useFrostedGlassChrome: Boolean,
    testTag: String?,
    iconSize: Dp = LocalDuaGenAISizes.current.iconBase,
) {
    val palette = teamilyPalette()
    val sizes = LocalDuaGenAISizes.current
    if (useFrostedGlassChrome) {
        Surface(
            onClick = { onClick?.invoke() },
            enabled = onClick != null,
            shape = CircleShape,
            color = Color.Transparent,
            border = border,
            shadowElevation = 0.dp,
            modifier =
                Modifier
                    .frostedChromeShadow(CircleShape)
                    .frostedGlass(CircleShape)
                    .size(sizes.touchTarget)
                    .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = palette.textPrimary,
                    modifier = Modifier.size(iconSize),
                )
            }
        }
    } else {
        Surface(
            shape = CircleShape,
            color = palette.bgGlass,
            border = border,
            modifier = Modifier.size(sizes.touchTarget),
        ) {
            IconButton(
                onClick = { onClick?.invoke() },
                enabled = onClick != null,
                modifier =
                    Modifier
                        .size(sizes.touchTarget)
                        .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = palette.textPrimary,
                    modifier = Modifier.size(iconSize),
                )
            }
        }
    }
}

@Composable
private fun HubCollapsedPill(
    title: String,
    progressProvider: () -> Float,
    spec: HubMorphHeaderSpec,
    border: BorderStroke?,
    onClick: (() -> Unit)?,
    testTag: String?,
    modifier: Modifier = Modifier,
) {
    val palette = teamilyPalette()
    val fill = if (spec.useFrostedGlassChrome) Color.Transparent else palette.bgGlass
    val baseModifier =
        modifier
            .width(spec.collapsedPillWidth)
            .height(spec.collapsedPillHeight)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .graphicsLayer {
                val a = spec.pillAlpha(progressProvider())
                val s = spec.pillScale(a)
                alpha = a
                scaleX = s
                scaleY = s
            }
            // Inside the layer, so the shadow and its base fade with the pill.
            .then(
                if (spec.useFrostedGlassChrome) {
                    Modifier.frostedChromeShadow(CircleShape).frostedGlass(CircleShape)
                } else {
                    Modifier
                },
            )

    if (onClick != null) {
        // Gate clickable pill on discrete threshold crossing so hidden pill never intercepts pointer events.
        val isPillClickable by remember(progressProvider, spec) {
            derivedStateOf { spec.pillAlpha(progressProvider()) > 0.01f }
        }
        if (isPillClickable) {
            Surface(
                onClick = onClick,
                shape = CircleShape,
                color = fill,
                border = border,
                shadowElevation = 0.dp,
                modifier = baseModifier,
            ) {
                HubCollapsedPillContent(title = title, showTitle = spec.showTitleInsideCollapsedPill)
            }
        }
    } else {
        Surface(
            shape = CircleShape,
            color = fill,
            border = border,
            shadowElevation = 0.dp,
            modifier = baseModifier,
        ) {
            HubCollapsedPillContent(title = title, showTitle = spec.showTitleInsideCollapsedPill)
        }
    }
}

@Composable
private fun HubCollapsedPillContent(
    title: String,
    showTitle: Boolean,
) {
    if (!showTitle) return
    val palette = teamilyPalette()
    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(start = 34.dp, end = 12.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun HubMorphOrb(
    progressProvider: () -> Float,
    spec: HubMorphHeaderSpec,
    orbContent: @Composable (orbSize: Dp, showAmbientHalo: Boolean, isCompact: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val showAmbientHalo by remember(progressProvider, spec) {
        derivedStateOf { spec.showAmbientHalo(progressProvider()) }
    }
    val isCompact by remember(progressProvider, spec) {
        derivedStateOf { spec.isOrbCompact(progressProvider()) }
    }
    Box(
        modifier =
            modifier
                .size(HubMorphOrbSize)
                .graphicsLayer {
                    val p = spec.orbProgress(progressProvider())
                    val scale = lerp(1f, HUB_MORPH_ORB_COLLAPSED_SCALE, p)
                    scaleX = scale
                    scaleY = scale
                    translationX = (spec.orbCollapsedTxDp * p).dp.toPx()
                    translationY = (spec.orbCollapsedTyDp * p).dp.toPx()
                },
        contentAlignment = Alignment.Center,
    ) {
        orbContent(HubMorphOrbSize, showAmbientHalo, isCompact)
    }
}
