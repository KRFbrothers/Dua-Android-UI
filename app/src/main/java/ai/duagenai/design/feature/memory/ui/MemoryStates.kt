@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package ai.duagenai.design.feature.memory.ui

import ai.duagenai.design.R
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.TeamilyStroke
import ai.duagenai.design.core.ui.minTouchTarget
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.SpaceListSkeleton
import ai.duagenai.design.core.ui.SpaceOwnerOnlyState

/**
 * Centres [content] in the content area AND keeps it scrollable.
 *
 * Pull-to-refresh is a nested-scroll gesture, so it only fires over a scrollable
 * child. The list is one; the empty / error / no-match states are not, so they
 * are wrapped here in a one-item LazyColumn whose item fills the viewport
 * (`fillParentMaxSize`). That gives the state its centred layout back while
 * still giving the gesture something to scroll.
 */
@Composable
internal fun ScrollableCentered(content: @Composable () -> Unit) {
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item {
            Box(
                modifier = Modifier.fillParentMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                content()
            }
        }
    }
}

/** The first-load state: a centred spinner. */
@Composable
internal fun MemoryLoading(modifier: Modifier = Modifier) {
    SpaceListSkeleton(modifier = modifier)
}

/** The error state: the message plus the action that can actually help. */
@Composable
internal fun MemoryError(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    /**
     * Whether trying again could plausibly succeed.
     *
     * Comes from [ApiError.retryable] via the repository. A 401/403 is false, and
     * offering "Retry" for it was a dead button: the request goes out anonymous
     * again and fails identically. False shows "Sign in" instead.
     */
    retryable: Boolean = true,
    onSignIn: () -> Unit = {},
    /** A non-owner account: Space is owner-only, so the owner-only state shows instead (see ArtifactsScreen). */
    ownerOnly: Boolean = false,
) {
    val spacing = LocalDuaGenAISpacing.current
    if (ownerOnly) {
        SpaceOwnerOnlyState(modifier = modifier.testTag("space_owner_only")) {
            MemoryGlyph(
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(28.dp),
            )
        }
        return
    }
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            MemoryGlyph(
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(48.dp),
            )
            Spacer(Modifier.height(spacing.lg))
            Text(
                text = message,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(spacing.lg))
            DuaButton(
                onClick = if (retryable) onRetry else onSignIn,
            ) {
                Text(
                    text = stringResource(if (retryable) R.string.memory_retry else R.string.memory_sign_in),
                    style = DuaGenAITextStyles.button,
                )
            }
        }
    }
}

/**
 * The filtered-to-nothing state.
 *
 * When the search + chips hide every memory this panel replaces the list, and it
 * says WHY the area is empty plus the one tap that fixes it. This is the
 * difference between "no results" and a list that silently looks broken.
 */
@Composable
internal fun MemoryNoMatch(onClear: () -> Unit, modifier: Modifier = Modifier) {
    val spacing = LocalDuaGenAISpacing.current
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            MemoryGlyph(
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(48.dp),
            )
            Spacer(Modifier.height(spacing.lg))
            Text(
                text = stringResource(R.string.memory_no_match),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(spacing.sm))
            Text(
                text = stringResource(R.string.memory_no_match_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(spacing.lg))
            DuaButton(
                variant = DuaButtonVariant.Outline,
                onClick = onClear,
                modifier = Modifier.minTouchTarget(),
            ) {
                Text(stringResource(R.string.memory_clear_filters), style = DuaGenAITextStyles.button)
            }
        }
    }
}

/**
 * The Memory glyph: a rounded card with three lines inside, stroke only.
 *
 * Drawn with [Canvas] rather than imported because the kit's icon set is
 * `material-icons-core` only — it has no memory glyph — and pulling
 * `material-icons-extended` for one shape would add a multi-megabyte
 * dependency. Same approach as the bottom nav's `TabGlyph`.
 */
@Composable
internal fun MemoryGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = Stroke(width = TeamilyStroke.icon.toPx(), cap = StrokeCap.Round)
        val w = size.width
        val h = size.height

        // Outer card.
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.12f, h * 0.18f),
            size = Size(w * 0.76f, h * 0.64f),
            cornerRadius = CornerRadius(w * 0.12f, w * 0.12f),
            style = stroke,
        )

        // Three "remembered" lines.
        val lineStart = w * 0.28f
        val lineEnd = w * 0.72f
        listOf(0.38f, 0.50f, 0.62f).forEach { y ->
            drawLine(
                color = tint,
                start = Offset(lineStart, h * y),
                end = Offset(lineEnd, h * y),
                strokeWidth = TeamilyStroke.icon.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}
