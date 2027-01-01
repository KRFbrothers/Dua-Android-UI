package ai.duagenai.design.feature.artifacts.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.MaxContentWidth
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.SpaceFilterPill
import ai.duagenai.design.core.ui.SpaceSheetTitle
import ai.duagenai.design.core.ui.minTouchTarget
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics

/**
 * The Canvases filter sheet: what a canvas is, and who made it. A pick applies at once; Clear
 * resets both; Show closes the sheet and says how many canvases are left. [resultCount] is null
 * while that is not known, because the server has more pages.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FilterSheetContent(
    filter: ArtifactFilter,
    onFilterChange: (ArtifactFilter) -> Unit,
    onClear: () -> Unit,
    onDone: () -> Unit,
    sourceFilter: ArtifactSourceFilter = ArtifactSourceFilter.All,
    onSourceFilterChange: (ArtifactSourceFilter) -> Unit = {},
    resultCount: Int? = null,
) {
    val spacing = LocalDuaGenAISpacing.current

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier =
                Modifier
                    .widthIn(max = MaxContentWidth)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = spacing.s20)
                    .padding(bottom = spacing.lg),
        ) {
            SpaceSheetTitle(title = stringResource(R.string.artifacts_filter_title), onDismiss = onDone)
            SpaceFilterLabel(stringResource(R.string.artifacts_filter_by_type))
            FlowRow(
                modifier = Modifier.fillMaxWidth().testTag("artifacts_filter_types"),
                horizontalArrangement = Arrangement.spacedBy(spacing.smd),
            ) {
                ArtifactFilter.entries.forEach { entry ->
                    val label = stringResource(entry.labelRes)
                    // A distinct description per pill: the rows also carry their type as
                    // text, so a bare text match would be ambiguous.
                    SpaceFilterPill(
                        label = label,
                        contentDescription = stringResource(R.string.artifacts_filter_chip_cd, label),
                        selected = entry == filter,
                        role = Role.Checkbox,
                        onClick = { onFilterChange(entry) },
                    )
                }
            }
            SpaceFilterLabel(stringResource(R.string.artifacts_filter_by_source))
            // Single choice: a radio group, so TalkBack reads "Agent, radio button, selected".
            FlowRow(
                modifier = Modifier.fillMaxWidth().selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(spacing.smd),
            ) {
                ArtifactSourceFilter.entries.forEach { entry ->
                    val label = stringResource(entry.labelRes)
                    SpaceFilterPill(
                        label = label,
                        contentDescription = stringResource(R.string.artifacts_filter_source_chip_cd, label),
                        selected = entry == sourceFilter,
                        onClick = { onSourceFilterChange(entry) },
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = spacing.s12),
                horizontalArrangement = Arrangement.spacedBy(spacing.smd),
            ) {
                DuaButton(
                    onClick = onClear,
                    variant = DuaButtonVariant.Outline,
                    modifier = Modifier.weight(1f).minTouchTarget().testTag("artifacts_filter_clear"),
                ) {
                    Text(text = stringResource(R.string.artifacts_filter_clear))
                }
                DuaButton(
                    onClick = onDone,
                    modifier = Modifier.weight(1f).minTouchTarget().testTag("artifacts_filter_done"),
                ) {
                    Text(
                        text =
                            if (resultCount == null) {
                                stringResource(R.string.space_filter_show)
                            } else {
                                stringResource(R.string.space_filter_show_count, resultCount)
                            },
                    )
                }
            }
        }
    }
}

/** The small heading over a group of pills in a Space filter sheet. */
@Composable
internal fun SpaceFilterLabel(text: String) {
    Text(
        text = text,
        style = DuaGenAITextStyles.snippet,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = LocalDuaGenAISpacing.current.smd).semantics { heading() },
    )
}
