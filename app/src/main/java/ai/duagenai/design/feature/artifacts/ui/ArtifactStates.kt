package ai.duagenai.design.feature.artifacts.ui

import androidx.compose.ui.platform.testTag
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.TeamilyStroke
import ai.duagenai.design.core.ui.DuaButton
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
internal fun ArtifactsLoading(modifier: Modifier = Modifier) {
    SpaceListSkeleton(modifier = modifier)
}

/** The error state: the message plus the action that can actually help. */
@Composable
internal fun ArtifactsError(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    /**
     * Whether trying again could plausibly succeed.
     *
     * Comes from `ApiError.retryable` via the repository. A 401/403 is false, and
     * offering "Retry" for it was a dead button: the request goes out anonymous
     * again and fails identically. False shows "Sign in" instead.
     */
    retryable: Boolean = true,
    onSignIn: () -> Unit = {},
    /**
     * A non-owner account (403, or the session's `ai_access` false): Space is
     * the Dua AI owner's only, so neither Retry nor Sign in can help. Shows the
     * owner-only empty state with no button.
     */
    ownerOnly: Boolean = false,
) {
    val spacing = LocalDuaGenAISpacing.current
    if (ownerOnly) {
        SpaceOwnerOnlyState(modifier = modifier.testTag("space_owner_only")) {
            ArtifactsGlyph(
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
            ArtifactsGlyph(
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
                    text = stringResource(
                        if (retryable) R.string.artifacts_retry else R.string.artifacts_sign_in,
                    ),
                    style = DuaGenAITextStyles.button,
                )
            }
        }
    }
}

/**
 * The filtered-to-nothing state.
 *
 * When the active filter or the search text hides every artifact this panel
 * replaces the list, and it says WHY the area is empty plus the one tap that
 * fixes it. This is the difference between "no results" and a list that silently
 * looks broken.
 */
@Composable
internal fun ArtifactsNoMatch(
    filter: ArtifactFilter,
    query: String,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            ArtifactsGlyph(
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(48.dp),
            )
            Spacer(Modifier.height(spacing.lg))
            Text(
                // A search that matched nothing names the QUERY; a type filter
                // names the TYPE. Saying "no Link canvas" when the user typed
                // a search term would be the wrong reason.
                text = if (query.isNotBlank()) {
                    stringResource(R.string.artifacts_no_match_query, query.trim())
                } else {
                    stringResource(R.string.artifacts_no_match, filter.label)
                },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(spacing.sm))
            Text(
                text = stringResource(R.string.artifacts_clear_filter),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(spacing.lg))
            DuaButton(
                onClick = onClear,
            ) {
                Text(
                    text = stringResource(R.string.artifacts_clear_filter_action),
                    style = DuaGenAITextStyles.button,
                )
            }
        }
    }
}

/**
 * The Artifacts glyph: three stacked layers, stroke only.
 *
 * Drawn with [Canvas] for the same reason as `MemoryGlyph` — the kit ships
 * `material-icons-core` only, which has no artifacts/layers glyph.
 */
@Composable
internal fun ArtifactsGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = Stroke(width = TeamilyStroke.icon.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = size.width
        val h = size.height

        // Three chevron-like layers, top to bottom.
        listOf(0.30f, 0.50f, 0.70f).forEach { y ->
            val path = Path().apply {
                moveTo(w * 0.18f, h * y)
                lineTo(w * 0.50f, h * (y - 0.12f))
                lineTo(w * 0.82f, h * y)
            }
            drawPath(path = path, color = tint, style = stroke)
        }
    }
}
