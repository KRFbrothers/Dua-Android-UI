package ai.duagenai.design.feature.settings.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.DuagenAIShapeTokens
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.MaxContentWidth
import ai.duagenai.design.core.designsystem.TeamilyMonoStyle
import ai.duagenai.design.core.designsystem.readingModeMetrics
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.model.ReadingMode
import ai.duagenai.design.core.model.ThemeMode
import ai.duagenai.design.core.ui.DuaDivider
import ai.duagenai.design.core.ui.DuaSegment
import ai.duagenai.design.core.ui.DuaSegmentedControl
import ai.duagenai.design.core.ui.DuaSubScreenTopBar
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp

// ---------------------------------------------------------------------------
// Appearance
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceScreen(
    modifier: Modifier = Modifier,
    selected: ThemeMode = ThemeMode.System,
    onSelect: (ThemeMode) -> Unit = {},
    readingMode: ReadingMode = ReadingMode.Default,
    onReadingModeSelect: (ReadingMode) -> Unit = {},
    onBack: () -> Unit = {},
) {
    val spacing = LocalDuaGenAISpacing.current
    val colors = DuaGenAITheme.colors

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            DuaSubScreenTopBar(
                title = stringResource(R.string.appearance_title),
                onBack = onBack,
            )
        },
    ) { inner ->
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(inner),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier =
                    Modifier
                        .widthIn(max = MaxContentWidth)
                        .fillMaxSize(),
                contentPadding =
                    PaddingValues(
                        start = spacing.gutter,
                        end = spacing.gutter,
                        top = spacing.sm,
                        bottom = spacing.xxl,
                    ),
                verticalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = DuaGenAITheme.shapes.card,
                        color = MaterialTheme.colorScheme.surface,
                    ) {
                        Column(Modifier.selectableGroup()) {
                            ThemeMode.values().forEachIndexed { index, mode ->
                                if (index > 0) DuaDivider()
                                ThemeRow(
                                    mode = mode,
                                    selected = mode == selected,
                                    onClick = { onSelect(mode) },
                                )
                            }
                        }
                    }
                }
                item {
                    ReadingModePreview(readingMode = readingMode)
                }
                item {
                    ReadingModeSelector(
                        selected = readingMode,
                        onSelect = onReadingModeSelect,
                    )
                }
                item {
                    Text(
                        text = stringResource(R.string.appearance_system_hint),
                        style = DuaGenAITextStyles.snippet,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/**
 * One theme choice.
 *
 * The whole row is the touch target (48dp+), not just the radio, so a tap
 * anywhere on the row selects it — the same affordance the Profile rows have.
 */
@Composable
private fun ThemeRow(
    mode: ThemeMode,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .sizeIn(minHeight = 48.dp)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                .padding(horizontal = spacing.md, vertical = spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
        )
        Spacer(Modifier.width(spacing.sm))
        Text(
            text = mode.label,
            style = DuaGenAITextStyles.rowTitle,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/**
 * A live, matte preview of the chat: one short Dua AI reply card with an inline
 * code token, and one short user bubble. It follows [readingMode] and the
 * current light or dark theme. Flat `surface` with a 1dp hairline: no glass, no shadow.
 */
@Composable
private fun ReadingModePreview(
    readingMode: ReadingMode,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    val metrics = readingModeMetrics(readingMode)
    val previewCd = stringResource(R.string.appearance_preview_cd)
    val reply =
        buildAnnotatedString {
            append(stringResource(R.string.appearance_preview_reply_before))
            withStyle(metrics.replyBody.merge(TeamilyMonoStyle).toSpanStyle()) {
                append(stringResource(R.string.appearance_preview_reply_code))
            }
            append(stringResource(R.string.appearance_preview_reply_after))
        }
    Surface(
        modifier =
            modifier
                .fillMaxWidth()
                .semantics { contentDescription = previewCd },
        shape = DuaGenAITheme.shapes.card,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(sizes.strokeThin, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(metrics.messageGap),
        ) {
            Text(
                text = stringResource(R.string.appearance_preview_title),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = DuagenAIShapeTokens.chatBubble,
                color = palette.bgSurface,
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(sizes.strokeThin, palette.border),
            ) {
                Text(
                    text = reply,
                    style = metrics.replyBody,
                    modifier = Modifier.padding(metrics.cardPadding),
                )
            }
            Surface(
                modifier = Modifier.align(Alignment.End).widthIn(max = 320.dp),
                shape = DuagenAIShapeTokens.chatBubble,
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ) {
                Text(
                    text = stringResource(R.string.appearance_preview_user),
                    style = metrics.userBody,
                    modifier = Modifier.padding(horizontal = spacing.lg, vertical = spacing.s12),
                )
            }
        }
    }
}

/** The Reading Mode choices (Compact / Balanced / Calm) as one segmented pill row of radio buttons. */
@Composable
private fun ReadingModeSelector(
    selected: ReadingMode,
    onSelect: (ReadingMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    val modes = ReadingMode.entries
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = DuaGenAITheme.shapes.card,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier.padding(spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Text(
                text = stringResource(R.string.appearance_reading_mode),
                style = DuaGenAITextStyles.rowTitle,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = spacing.xs),
            )
            DuaSegmentedControl(
                segments =
                    modes.map { mode ->
                        DuaSegment(label = stringResource(mode.labelRes()))
                    },
                selectedIndex = modes.indexOf(selected),
                onSelect = { index -> onSelect(modes[index]) },
                modifier = Modifier.fillMaxWidth(),
                role = Role.RadioButton,
            )
        }
    }
}

private fun ReadingMode.labelRes(): Int =
    when (this) {
        ReadingMode.Compact -> R.string.appearance_reading_compact
        ReadingMode.Balanced -> R.string.appearance_reading_balanced
        ReadingMode.Calm -> R.string.appearance_reading_calm
    }
