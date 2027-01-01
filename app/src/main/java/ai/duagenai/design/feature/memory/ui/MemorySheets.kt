@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package ai.duagenai.design.feature.memory.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.data.MemoryPageRules
import ai.duagenai.design.core.data.isGeneratedPage
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.MaxContentWidth
import ai.duagenai.design.core.model.MemoryItem
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.DuaIcons
import ai.duagenai.design.core.ui.DuaLoadingIndicator
import ai.duagenai.design.core.ui.DuaTextField
import ai.duagenai.design.core.ui.SpaceAction
import ai.duagenai.design.core.ui.SpaceFilterLabel
import ai.duagenai.design.core.ui.SpaceFilterPill
import ai.duagenai.design.core.ui.SpaceSheetTitle
import ai.duagenai.design.core.ui.minTouchTarget
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import ai.duagenai.design.feature.memory.ui.MemoryUiState as MemoryTabState

/**
 * A new memory page: Title, Notes and a topic that may stay empty, then Create. "New topic" opens a
 * field for a name that is not among the pills. Stateless so tests can drive it without the sheet window.
 */
@Composable
internal fun MemoryCreateSheetContent(
    onCancel: () -> Unit,
    onCreate: (title: String, topic: String, body: String) -> Unit,
    creating: Boolean = false,
    error: String? = null,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    var newTitle by rememberSaveable { mutableStateOf("") }
    var newTopic by rememberSaveable { mutableStateOf("") }
    var newBody by rememberSaveable { mutableStateOf("") }
    // The pill that is on, or -1. The last one, New topic, takes its topic from the field.
    var picked by rememberSaveable { mutableIntStateOf(-1) }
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
                .padding(bottom = spacing.lg)
                .testTag("memory_create_sheet"),
    ) {
        SpaceSheetTitle(
            title = stringResource(R.string.memory_create_title),
            onDismiss = { if (!creating) onCancel() },
        )
        Column(verticalArrangement = Arrangement.spacedBy(spacing.s12)) {
            DuaTextField(
                value = newTitle,
                onValueChange = { newTitle = it.take(120) },
                enabled = !creating,
                singleLine = true,
                label = { Text(stringResource(R.string.memory_create_title_label)) },
                modifier = Modifier.fillMaxWidth().testTag("memory_create_title"),
            )
            DuaTextField(
                value = newBody,
                onValueChange = { newBody = it.take(4000) },
                enabled = !creating,
                minLines = 3,
                maxLines = 8,
                label = { Text(stringResource(R.string.memory_create_body_label)) },
                modifier = Modifier.fillMaxWidth().testTag("memory_create_body"),
            )
        }
        SpaceFilterLabel(stringResource(R.string.memory_create_topic_label))
        FlowRow(
            modifier = Modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(spacing.smd),
        ) {
            (topics + stringResource(R.string.memory_create_topic_new)).forEachIndexed { index, topic ->
                SpaceFilterPill(
                    label = topic,
                    selected = picked == index,
                    // A second tap takes the topic off again.
                    onClick = {
                        if (!creating) {
                            picked = if (picked == index) -1 else index
                            newTopic = topics.getOrNull(picked).orEmpty()
                        }
                    },
                    modifier = Modifier.testTag("memory_create_topic_pill_$index"),
                )
            }
        }
        if (picked == topics.size) {
            DuaTextField(
                value = newTopic,
                onValueChange = { newTopic = it.take(MemoryPageRules.TOPIC_MAX) },
                enabled = !creating,
                singleLine = true,
                label = { Text(stringResource(R.string.memory_page_topic_label)) },
                modifier = Modifier.fillMaxWidth().padding(top = spacing.sm).testTag("memory_create_topic"),
            )
        }
        if (!error.isNullOrBlank()) {
            Text(
                text = error,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(top = spacing.sm)
                        .semantics { liveRegion = LiveRegionMode.Assertive }
                        .testTag("memory_create_error"),
            )
        }
        DuaButton(
            onClick = { onCreate(newTitle, newTopic, newBody) },
            enabled = newTitle.isNotBlank() && !creating,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(top = spacing.s12)
                    .minTouchTarget()
                    .testTag("memory_create_submit"),
        ) {
            if (creating) {
                DuaLoadingIndicator(
                    contentDescription = stringResource(R.string.memory_creating_cd),
                    modifier = Modifier.size(sizes.iconBase),
                )
            } else {
                Text(stringResource(R.string.memory_create_submit))
            }
        }
    }
}

/**
 * The Memory filter sheet: the kind, the tags and the order. A pick applies at once; Clear resets
 * them; Show closes the sheet and says how many memories are left. [resultCount] is null while that
 * is not known, because the server has more pages.
 */
@Composable
internal fun MemoryFilterSheet(
    uiState: MemoryTabState,
    onCategoryChange: (MemoryCategory) -> Unit,
    onTagChange: (String?) -> Unit,
    onSortByUpdatesChange: (Boolean) -> Unit,
    onClear: () -> Unit,
    onDone: () -> Unit,
    resultCount: Int?,
) {
    val spacing = LocalDuaGenAISpacing.current
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier =
                Modifier
                    .widthIn(max = MaxContentWidth)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = spacing.s20)
                    .padding(bottom = spacing.lg)
                    .testTag("memory_filter_sheet"),
        ) {
            SpaceSheetTitle(title = stringResource(R.string.memory_filters_title), onDismiss = onDone)
            SpaceFilterLabel(stringResource(R.string.memory_filters_kind))
            FlowRow(
                modifier = Modifier.fillMaxWidth().selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(spacing.smd),
            ) {
                MemoryCategory.entries.forEach { entry ->
                    val label = stringResource(entry.labelRes)
                    SpaceFilterPill(
                        label = label,
                        contentDescription = stringResource(R.string.memory_filter_cd, label),
                        selected = entry == uiState.category,
                        onClick = { onCategoryChange(entry) },
                    )
                }
            }
            if (uiState.availableTags.isNotEmpty()) {
                SpaceFilterLabel(stringResource(R.string.memory_filters_tags))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.smd)) {
                    uiState.availableTags.forEach { tag ->
                        val on = uiState.tag.equals(tag, ignoreCase = true)
                        SpaceFilterPill(
                            label = tag,
                            selected = on,
                            role = Role.Checkbox,
                            onClick = { onTagChange(if (on) null else tag) },
                        )
                    }
                }
            }
            SpaceFilterLabel(stringResource(R.string.memory_filters_sort))
            FlowRow(
                modifier = Modifier.fillMaxWidth().selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(spacing.smd),
            ) {
                SpaceFilterPill(
                    label = stringResource(R.string.memory_filter_by_topic),
                    selected = !uiState.sortByUpdates,
                    onClick = { onSortByUpdatesChange(false) },
                    modifier = Modifier.testTag("memory_sort_topic_chip"),
                )
                SpaceFilterPill(
                    label = stringResource(R.string.memory_filter_recent_updates),
                    selected = uiState.sortByUpdates,
                    onClick = { onSortByUpdatesChange(true) },
                    modifier = Modifier.testTag("memory_sort_updates_chip"),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = spacing.s12),
                horizontalArrangement = Arrangement.spacedBy(spacing.smd),
            ) {
                DuaButton(
                    onClick = onClear,
                    variant = DuaButtonVariant.Outline,
                    modifier = Modifier.weight(1f).minTouchTarget().testTag("memory_filter_clear"),
                ) {
                    Text(stringResource(R.string.artifacts_filter_clear))
                }
                DuaButton(
                    onClick = onDone,
                    modifier = Modifier.weight(1f).minTouchTarget().testTag("memory_filter_done"),
                ) {
                    Text(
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

/**
 * Everything that can be done with a memory, for a `SpaceActionSheet`: press and hold on its row, and
 * the 3-dot menu of its page. An action that cannot work is left out. A page Dua writes cannot be
 * forgotten, deleted or moved to a group, because the next Update writes it again.
 */
@Composable
internal fun memoryActions(
    memory: MemoryItem,
    onOpenSourceChat: (() -> Unit)?,
    /** Opens the memory's own web address; null when it has none. */
    onOpenLink: (() -> Unit)?,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onSaveFile: () -> Unit,
    onVersions: () -> Unit,
    onToggleScope: () -> Unit,
    /** Null while nothing is unread, and on the page's own menu. */
    onMarkAllRead: (() -> Unit)?,
    onForget: () -> Unit,
    onDelete: () -> Unit,
): List<SpaceAction> {
    val own = !memory.isGeneratedPage
    val scopeLabel = memoryScopeLabel(memory)
    return listOfNotNull(
        onOpenSourceChat?.let {
            SpaceAction(
                icon = DuaIcons.MessageSquare,
                label = stringResource(R.string.space_open_source_chat),
                body =
                    memoryProvenanceSummary(
                        memory,
                        chatLabel = stringResource(R.string.memory_source_chat),
                        taskLabel = stringResource(R.string.memory_source_task),
                    ),
                tag = "memory_action_source_chat",
                onClick = it,
            )
        },
        onOpenLink?.let {
            SpaceAction(
                icon = DuaIcons.ExternalLink,
                label = stringResource(R.string.memory_action_open_link),
                contentDescription = stringResource(R.string.memory_open_source_cd),
                tag = "memory_action_link",
                onClick = it,
            )
        },
        SpaceAction(
            icon = DuaIcons.Copy,
            label = stringResource(R.string.memory_action_copy_text),
            contentDescription = stringResource(R.string.memory_copy_text_cd),
            tag = "memory_action_copy",
            onClick = onCopy,
        ),
        SpaceAction(
            icon = DuaIcons.Share2,
            label = stringResource(R.string.memory_action_share),
            contentDescription = stringResource(R.string.memory_share_cd),
            tag = "memory_action_share",
            onClick = onShare,
        ),
        SpaceAction(
            icon = DuaIcons.Download,
            label = stringResource(R.string.memory_action_save_file),
            tag = "memory_action_save_file",
            onClick = onSaveFile,
        ),
        SpaceAction(
            icon = DuaIcons.History,
            label = stringResource(R.string.memory_history_title),
            tag = "memory_action_history",
            onClick = onVersions,
        ),
        if (own) {
            SpaceAction(
                icon = DuaIcons.Users,
                label = scopeLabel,
                contentDescription = stringResource(R.string.memory_scope_cd, scopeLabel, memory.title),
                tag = "memory_action_scope",
                onClick = onToggleScope,
            )
        } else {
            null
        },
        onMarkAllRead?.let {
            SpaceAction(
                icon = DuaIcons.Check,
                label = stringResource(R.string.memory_mark_all_read),
                tag = "memory_mark_all_read",
                onClick = it,
            )
        },
        if (own) {
            SpaceAction(
                icon = DuaIcons.EyeOff,
                label = stringResource(R.string.memory_forget),
                body = stringResource(R.string.memory_forget_hint),
                tag = "memory_action_forget",
                destructive = true,
                onClick = onForget,
            )
        } else {
            null
        },
        if (own) {
            SpaceAction(
                icon = DuaIcons.Trash2,
                label = stringResource(R.string.action_delete),
                body = stringResource(R.string.memory_delete_hint),
                contentDescription = stringResource(R.string.memory_delete_cd, memory.title),
                tag = "memory_action_delete",
                destructive = true,
                onClick = onDelete,
            )
        } else {
            null
        },
    )
}
