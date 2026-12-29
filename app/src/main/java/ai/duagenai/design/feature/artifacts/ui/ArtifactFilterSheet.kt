package ai.duagenai.design.feature.artifacts.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.MaxContentWidth
import ai.duagenai.design.core.designsystem.teamilyPalette
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight

/**
 * The filter sheet's body, in the Dua-Duet sheet look: a large title, type and source pills
 * (the picked one in the ink fill, the rest muted), then an outlined Clear and a Clay Done
 * pill. Selecting a pill applies it at once; Clear resets both filters; Done just closes.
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
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier =
                Modifier
                    .widthIn(max = MaxContentWidth)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = spacing.s20)
                    .padding(bottom = spacing.xxl),
            verticalArrangement = Arrangement.spacedBy(spacing.s12),
        ) {
            Text(
                text = stringResource(R.string.artifacts_filter_by_type),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() },
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth().testTag("artifacts_filter_types"),
                horizontalArrangement = Arrangement.spacedBy(spacing.smd),
                verticalArrangement = Arrangement.spacedBy(spacing.smd),
            ) {
                ArtifactFilter.entries.forEach { entry ->
                    val label = stringResource(entry.labelRes)
                    // A distinct description per pill: the rows also carry their type as
                    // text ("Image"), so a bare text match would be ambiguous.
                    ArtifactFilterPill(
                        label = label,
                        contentDescription = stringResource(R.string.artifacts_filter_chip_cd, label),
                        selected = entry == filter,
                        role = Role.Checkbox,
                        onClick = { onFilterChange(entry) },
                    )
                }
            }
            Text(
                text = stringResource(R.string.artifacts_filter_by_source),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = spacing.xs),
            )
            // Single choice: a radio group, so TalkBack reads "Agent, radio button, selected".
            FlowRow(
                modifier = Modifier.fillMaxWidth().selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(spacing.smd),
                verticalArrangement = Arrangement.spacedBy(spacing.smd),
            ) {
                ArtifactSourceFilter.entries.forEach { entry ->
                    val label = stringResource(entry.labelRes)
                    ArtifactFilterPill(
                        label = label,
                        contentDescription = stringResource(R.string.artifacts_filter_source_chip_cd, label),
                        selected = entry == sourceFilter,
                        role = Role.RadioButton,
                        onClick = { onSourceFilterChange(entry) },
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = spacing.sm),
                horizontalArrangement = Arrangement.spacedBy(spacing.smd),
            ) {
                OutlinedButton(
                    onClick = onClear,
                    shape = CircleShape,
                    border = BorderStroke(sizes.strokeThin, teamilyPalette().border),
                    modifier =
                        Modifier
                            .weight(1f)
                            .heightIn(min = sizes.touchTarget)
                            .testTag("artifacts_filter_clear"),
                ) {
                    Text(
                        text = stringResource(R.string.artifacts_filter_clear),
                        style = DuaGenAITextStyles.button,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Button(
                    onClick = onDone,
                    shape = CircleShape,
                    modifier =
                        Modifier
                            .weight(1f)
                            .heightIn(min = sizes.touchTarget)
                            .testTag("artifacts_filter_done"),
                ) {
                    Text(
                        text = stringResource(R.string.artifacts_filter_done),
                        style = DuaGenAITextStyles.button,
                    )
                }
            }
        }
    }
}

/** One Dua-Duet filter pill: 48dp capsule, ink fill when picked, muted otherwise. */
@Composable
private fun ArtifactFilterPill(
    label: String,
    contentDescription: String,
    selected: Boolean,
    role: Role,
    onClick: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val scheme = MaterialTheme.colorScheme
    val interactionModifier =
        if (role == Role.Checkbox) {
            Modifier.toggleable(value = selected, role = Role.Checkbox, onValueChange = { onClick() })
        } else {
            Modifier.selectable(selected = selected, role = role, onClick = onClick)
        }
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier
                .heightIn(min = sizes.touchTarget)
                .clip(CircleShape)
                .background(if (selected) scheme.onSurface else scheme.surfaceVariant)
                .then(interactionModifier)
                .semantics { this.contentDescription = contentDescription }
                .padding(horizontal = spacing.s14),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = if (selected) scheme.surface else scheme.onSurface,
            maxLines = 1,
        )
    }
}
