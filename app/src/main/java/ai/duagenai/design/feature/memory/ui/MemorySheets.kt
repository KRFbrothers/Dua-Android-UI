@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package ai.duagenai.design.feature.memory.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.ui.DuaChip
import ai.duagenai.design.core.ui.DuaTextField
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import ai.duagenai.design.feature.memory.ui.MemoryUiState as MemoryTabState

/**
 * A new memory page, as Dua-Duet `MemoryEditorBottomSheet`: the title, the Title, Topic and
 * Notes fields, quick topic pills, then a Clay Create pill and an outlined Cancel. Duet's
 * memory type chips, Gemini organizer, tags and pinned context are not ported: a page here
 * has only a title, a topic and notes. Stateless so tests can drive it without the sheet window.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MemoryCreateSheetContent(
    onCancel: () -> Unit,
    onCreate: (title: String, topic: String, body: String) -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    var newTitle by rememberSaveable { mutableStateOf("") }
    var newTopic by rememberSaveable { mutableStateOf("") }
    var newBody by rememberSaveable { mutableStateOf("") }
    val topics =
        listOf(
            stringResource(R.string.memory_create_topic_work),
            stringResource(R.string.memory_create_topic_personal),
            stringResource(R.string.memory_create_topic_ideas),
        )
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.s20)
                .padding(bottom = spacing.xxl)
                .testTag("memory_create_sheet"),
        verticalArrangement = Arrangement.spacedBy(spacing.s12),
    ) {
        Text(
            text = stringResource(R.string.memory_create_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        DuaTextField(
            value = newTitle,
            onValueChange = { newTitle = it.take(120) },
            singleLine = true,
            label = { Text(stringResource(R.string.memory_create_title_label)) },
            modifier = Modifier.fillMaxWidth().testTag("memory_create_title"),
        )
        DuaTextField(
            value = newBody,
            onValueChange = { newBody = it.take(4000) },
            minLines = 3,
            maxLines = 8,
            label = { Text(stringResource(R.string.memory_create_body_label)) },
            modifier = Modifier.fillMaxWidth().testTag("memory_create_body"),
        )
        Text(
            text = stringResource(R.string.memory_create_topic_heading),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(spacing.smd),
            verticalArrangement = Arrangement.spacedBy(spacing.smd),
        ) {
            topics.forEachIndexed { index, topic ->
                val selected = newTopic.equals(topic, ignoreCase = true)
                Surface(
                    onClick = { newTopic = if (selected) "" else topic },
                    shape = CircleShape,
                    color =
                        if (selected) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                    modifier =
                        Modifier
                            .heightIn(min = sizes.touchTarget)
                            .semantics { this.selected = selected }
                            .testTag("memory_create_topic_pill_$index"),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.heightIn(min = sizes.touchTarget).padding(horizontal = spacing.s12),
                    ) {
                        Text(
                            text = topic,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color =
                                if (selected) {
                                    MaterialTheme.colorScheme.surface
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                        )
                    }
                }
            }
        }
        DuaTextField(
            value = newTopic,
            onValueChange = { newTopic = it.take(40) },
            singleLine = true,
            label = { Text(stringResource(R.string.memory_create_topic_label)) },
            modifier = Modifier.fillMaxWidth().testTag("memory_create_topic"),
        )
        Button(
            onClick = { onCreate(newTitle, newTopic, newBody) },
            enabled = newTitle.isNotBlank(),
            shape = CircleShape,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = sizes.touchTarget)
                    .testTag("memory_create_submit"),
        ) {
            Text(stringResource(R.string.memory_create_submit), style = MaterialTheme.typography.titleSmall)
        }
        OutlinedButton(
            onClick = onCancel,
            shape = CircleShape,
            border = BorderStroke(sizes.strokeThin, teamilyPalette().border),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = sizes.touchTarget)
                    .testTag("memory_create_cancel"),
        ) {
            Text(stringResource(R.string.cancel), color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
internal fun MemoryFilterSheet(
    uiState: MemoryTabState,
    onCategoryChange: (MemoryCategory) -> Unit,
    onTagChange: (String?) -> Unit,
    onSortByUpdatesChange: (Boolean) -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = spacing.gutter)
                .padding(bottom = spacing.lg)
                .testTag("memory_filter_sheet"),
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        Text(
            text = stringResource(R.string.memory_filters_title),
            style = DuaGenAITextStyles.rowTitle,
            color = MaterialTheme.colorScheme.onSurface,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
            MemoryCategory.entries.forEach { entry ->
                val label = stringResource(entry.labelRes)
                val filterCd = stringResource(R.string.memory_filter_cd, label)
                DuaChip(
                    selected = entry == uiState.category,
                    onClick = { onCategoryChange(entry) },
                    // A distinct description per chip: the rows also carry
                    // their category as text ("Project").
                    modifier =
                        Modifier
                            .semantics { contentDescription = filterCd },
                    label = label,
                )
            }
        }
        Text(
            text = stringResource(R.string.memory_filters_sort),
            style = DuaGenAITextStyles.eyebrow,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
            DuaChip(
                selected = uiState.sortByUpdates,
                onClick = { onSortByUpdatesChange(!uiState.sortByUpdates) },
                modifier = Modifier.testTag("memory_sort_updates_chip"),
                label = stringResource(R.string.memory_filter_recent_updates),
            )
        }
        if (uiState.availableTags.isNotEmpty()) {
            Text(
                text = stringResource(R.string.memory_filters_tags),
                style = DuaGenAITextStyles.eyebrow,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                uiState.availableTags.forEach { tag ->
                    val tagSelected = uiState.tag.equals(tag, ignoreCase = true)
                    DuaChip(
                        selected = tagSelected,
                        onClick = { onTagChange(if (tagSelected) null else tag) },
                        label = tag,
                    )
                }
            }
        }
    }
}
