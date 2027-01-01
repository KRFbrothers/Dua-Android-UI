package ai.duagenai.design.feature.artifacts.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.TeamilyStroke
import ai.duagenai.design.core.ui.DuaEmptyState
import ai.duagenai.design.core.ui.SpaceErrorState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow

/** The error state: what failed plus the action that can actually help. */
@Composable
internal fun ArtifactsError(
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
    SpaceErrorState(
        title = stringResource(R.string.artifacts_load_failed_title),
        onRetry = onRetry,
        modifier = modifier,
        retryable = retryable,
        onSignIn = onSignIn,
        ownerOnly = ownerOnly,
    ) { glyphModifier ->
        ArtifactsGlyph(
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = glyphModifier,
        )
    }
}

/**
 * The filtered-to-nothing state: it names the search and the type that hid every canvas, and the
 * one button that clears them, so it never looks like a broken list.
 */
@Composable
internal fun ArtifactsNoMatch(
    filter: ArtifactFilter,
    query: String,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
    filtered: Boolean = filter != ArtifactFilter.All,
) {
    val words = query.trim()
    val type = stringResource(filter.labelRes)
    DuaEmptyState(
        title = stringResource(R.string.artifacts_no_match_title),
        body =
            when {
                words.isEmpty() && filter == ArtifactFilter.All -> {
                    stringResource(R.string.artifacts_no_match_filter)
                }

                words.isEmpty() -> {
                    stringResource(R.string.artifacts_no_match_type, type)
                }

                filter == ArtifactFilter.All -> {
                    stringResource(R.string.artifacts_no_match_query, words)
                }

                else -> {
                    stringResource(R.string.artifacts_no_match_query_type, words, type)
                }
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

/** The file on its way to Space, above the list: its name, how much is sent, and a bar. */
@Composable
internal fun ArtifactUploadRow(
    upload: ArtifactUpload,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .testTag("artifacts_upload_row")
                .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
                .padding(horizontal = spacing.gutter, vertical = spacing.smd),
        verticalArrangement = Arrangement.spacedBy(spacing.s12),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.s12)) {
            Text(
                text = stringResource(R.string.artifacts_uploading_name, upload.name),
                style = DuaGenAITextStyles.chatRowTitle,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(R.string.artifacts_uploading_percent, (upload.progress * 100).toInt()),
                style = DuaGenAITextStyles.supportingText,
                color = scheme.onSurfaceVariant,
                // The bar speaks the progress; the number would be read out at every step.
                modifier = Modifier.clearAndSetSemantics {},
            )
        }
        LinearProgressIndicator(progress = { upload.progress }, modifier = Modifier.fillMaxWidth())
    }
}

/**
 * The Artifacts glyph: three stacked layers, stroke only.
 *
 * Drawn with [Canvas] for the same reason as `MemoryGlyph` — the kit ships
 * `material-icons-core` only, which has no artifacts/layers glyph.
 */
@Composable
internal fun ArtifactsGlyph(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val stroke = Stroke(width = TeamilyStroke.icon.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = size.width
        val h = size.height

        // Three chevron-like layers, top to bottom.
        listOf(0.30f, 0.50f, 0.70f).forEach { y ->
            val path =
                Path().apply {
                    moveTo(w * 0.18f, h * y)
                    lineTo(w * 0.50f, h * (y - 0.12f))
                    lineTo(w * 0.82f, h * y)
                }
            drawPath(path = path, color = tint, style = stroke)
        }
    }
}
