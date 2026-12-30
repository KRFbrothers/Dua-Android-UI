package ai.duagenai.design.core.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.TeamilyMotion
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.teamilyPalette
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties

/**
 * Shared empty state for a screen with no content: a 72dp accent-soft circle with
 * the glyph, a title, body text and, when [actionLabel] is given, the accent call to
 * action with an optional outlined second one. The one empty state for every list
 * screen; never show it while the list is still loading.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DuaEmptyState(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    icon: (@Composable () -> Unit)? = null,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
    actionTestTag: String? = null,
    secondaryActionLabel: String? = null,
    onSecondaryAction: () -> Unit = {},
    bodyStyle: TextStyle = MaterialTheme.typography.bodyMedium,
) {
    val spacing = LocalDuaGenAISpacing.current
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.xxxl, vertical = spacing.huge),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Box(
                modifier =
                    Modifier
                        .size(LocalDuaGenAISizes.current.emptyIconCircle)
                        .clip(CircleShape)
                        .background(teamilyPalette().accentSoft),
                contentAlignment = Alignment.Center,
            ) { icon() }
            Spacer(Modifier.height(spacing.lg))
        }
        Text(
            text = title,
            style = DuaGenAITextStyles.innerTitle,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(spacing.smd))
        Text(
            text = body,
            style = bodyStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 270.dp),
        )
        if (actionLabel != null) {
            Spacer(Modifier.height(spacing.xxl))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(spacing.s12, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(spacing.smd),
            ) {
                DuaButton(
                    onClick = onAction,
                    modifier = if (actionTestTag != null) Modifier.testTag(actionTestTag) else Modifier,
                ) {
                    Text(
                        text = actionLabel,
                        style = DuaGenAITextStyles.cardTitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (secondaryActionLabel != null) {
                    DuaButton(onClick = onSecondaryAction, variant = DuaButtonVariant.Outline) {
                        Text(
                            text = secondaryActionLabel,
                            style = DuaGenAITextStyles.cardTitle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/** The glyph slot of [DuaEmptyState] for a plain vector icon, tinted `accent-brand-text`. */
@Composable
fun DuaEmptyIcon(imageVector: ImageVector) {
    Icon(
        imageVector = imageVector,
        contentDescription = null,
        tint = teamilyPalette().accentText,
        modifier = Modifier.size(28.dp),
    )
}

/**
 * Shared dialog: a 28dp surface panel for one question that needs an answer,
 * with a `titleLarge` [title] and `bodyMedium` supporting [text]. One dialog for the whole app, so
 * every confirm, rename and sign-in box looks the same.
 */
@Composable
fun DuaAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    properties: DialogProperties = DialogProperties(),
) {
    val scheme = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = confirmButton,
        modifier = modifier,
        dismissButton = dismissButton,
        title =
            title?.let { t ->
                { ProvideTextStyle(MaterialTheme.typography.titleLarge) { t() } }
            },
        text =
            text?.let { body ->
                { ProvideTextStyle(MaterialTheme.typography.bodyMedium) { body() } }
            },
        shape = TeamilyShapes.dialog,
        containerColor = scheme.surface,
        tonalElevation = 0.dp,
        titleContentColor = scheme.onSurface,
        textContentColor = scheme.onSurfaceVariant,
        properties = properties,
    )
}

/**
 * Shared modal bottom sheet with 28dp top corners and a tonal grabber. It has no border: one on
 * [modifier] stays at the top of the screen while the sheet slides down, a stray line over the page.
 * [containerColor] is only for the settings sheet, which sits on canvas.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DuaSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden),
    containerColor: Color = MaterialTheme.colorScheme.surface,
    dragHandle: (@Composable () -> Unit)? = {
        BottomSheetDefaults.DragHandle(color = teamilyPalette().border)
    },
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        shape = TeamilyShapes.sheetTop,
        containerColor = containerColor,
        dragHandle = dragHandle,
        content = content,
    )
}

/**
 * Shared dynamic status or error message with required [LiveRegionMode] semantics
 * (WCAG 2.2 SC 4.1.3). Defaults to [LiveRegionMode.Polite] for routine status updates;
 * callers pass [LiveRegionMode.Assertive] for blocking errors so TalkBack announces
 * them immediately without moving accessibility focus.
 */
@Composable
fun DuaStatusMessage(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    textAlign: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    liveRegionMode: LiveRegionMode = LiveRegionMode.Polite,
) {
    Text(
        text = text,
        style = style,
        color = color,
        textAlign = textAlign,
        maxLines = maxLines,
        overflow = overflow,
        modifier = modifier.semantics { liveRegion = liveRegionMode },
    )
}

/**
 * Shared loading spinner wrapping [CircularProgressIndicator] with a required
 * localized [contentDescription] (WCAG 2.2 SC 1.1.1) and [LiveRegionMode.Polite]
 * semantics (WCAG 2.2 SC 4.1.3) so TalkBack announces active loading without
 * interrupting ongoing speech or moving focus.
 */
@Composable
fun DuaLoadingIndicator(
    contentDescription: String,
    modifier: Modifier = Modifier,
    color: Color = ProgressIndicatorDefaults.circularColor,
    strokeWidth: Dp = ProgressIndicatorDefaults.CircularStrokeWidth,
    trackColor: Color = ProgressIndicatorDefaults.circularIndeterminateTrackColor,
) {
    CircularProgressIndicator(
        modifier =
            modifier.semantics {
                this.contentDescription = contentDescription
                liveRegion = LiveRegionMode.Polite
            },
        color = color,
        strokeWidth = strokeWidth,
        trackColor = trackColor,
    )
}

/**
 * Slim, non-blocking offline status banner rendered at the top of `DuaGenAINavHost`
 * when device connectivity is lost. Uses Dua Warm semantic warning tokens
 * ([teamilyPalette] `warningSoft` fill and `warning` ink), respects [reduceMotion],
 * and announces politely via [LiveRegionMode.Polite].
 */
@Composable
fun OfflineStatusBanner(
    visible: Boolean,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier,
) {
    val palette = teamilyPalette()
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val bannerMessage = stringResource(R.string.offline_banner_message)
    val bannerState = stringResource(R.string.offline_banner_state)

    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter =
            if (reduceMotion) {
                EnterTransition.None
            } else {
                expandVertically(animationSpec = tween(TeamilyMotion.DURATION_SMALL)) +
                    fadeIn(animationSpec = tween(TeamilyMotion.DURATION_SMALL))
            },
        exit =
            if (reduceMotion) {
                ExitTransition.None
            } else {
                shrinkVertically(animationSpec = tween(TeamilyMotion.DURATION_SMALL)) +
                    fadeOut(animationSpec = tween(TeamilyMotion.DURATION_SMALL))
            },
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(palette.warningSoft)
                    .statusBarsPadding()
                    .padding(horizontal = spacing.lg, vertical = spacing.sm)
                    .testTag("offline_status_banner")
                    .semantics(mergeDescendants = true) {
                        liveRegion = LiveRegionMode.Polite
                        stateDescription = bannerState
                    },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = DuaIcons.WifiOff,
                contentDescription = null,
                tint = palette.warning,
                modifier = Modifier.size(sizes.searchIcon),
            )
            Spacer(Modifier.width(spacing.smd))
            Text(
                text = bannerMessage,
                style = MaterialTheme.typography.labelMedium,
                color = palette.warning,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
