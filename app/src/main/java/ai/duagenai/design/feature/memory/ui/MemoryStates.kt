@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package ai.duagenai.design.feature.memory.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.TeamilyStroke
import ai.duagenai.design.core.ui.DuaEmptyState
import ai.duagenai.design.core.ui.SpaceErrorState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource

/** The error state: what failed plus the action that can actually help. */
@Composable
internal fun MemoryError(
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
    SpaceErrorState(
        title = stringResource(R.string.memory_load_failed_title),
        onRetry = onRetry,
        modifier = modifier,
        retryable = retryable,
        onSignIn = onSignIn,
        ownerOnly = ownerOnly,
    ) { glyphModifier ->
        MemoryGlyph(
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = glyphModifier,
        )
    }
}

/**
 * The filtered-to-nothing state: it names the search that hid every memory, and the one button that
 * clears it, so it never looks like a broken list.
 */
@Composable
internal fun MemoryNoMatch(
    query: String,
    filtered: Boolean,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val words = query.trim()
    DuaEmptyState(
        title = stringResource(R.string.memory_no_match),
        body =
            if (words.isEmpty()) {
                stringResource(R.string.artifacts_no_match_filter)
            } else {
                stringResource(R.string.artifacts_no_match_query, words)
            },
        modifier = modifier,
        actionLabel =
            stringResource(
                when {
                    words.isEmpty() -> R.string.artifacts_clear_filter_action
                    filtered -> R.string.artifacts_clear_both_action
                    else -> R.string.artifacts_clear_search_action
                },
            ),
        onAction = onClear,
    )
}

/** Nothing remembered yet, under the three cards. [onCreate] is null where a page cannot be made. */
@Composable
internal fun MemoryEmpty(onCreate: (() -> Unit)?) {
    DuaEmptyState(
        title = stringResource(R.string.memory_empty_title),
        body = stringResource(R.string.memory_empty_body),
        actionLabel = onCreate?.let { stringResource(R.string.space_new_memory_title) },
        onAction = { onCreate?.invoke() },
    )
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
internal fun MemoryGlyph(
    tint: Color,
    modifier: Modifier = Modifier,
) {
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
