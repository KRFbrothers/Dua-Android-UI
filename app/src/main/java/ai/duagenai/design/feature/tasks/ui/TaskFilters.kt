package ai.duagenai.design.feature.tasks.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.model.DuaTaskState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow

/** Dua-Duet `TaskSortOption`, without Priority: the app's tasks have no priority. */
enum class TaskSort { Status, Recent }

/** Dua-Duet `DEFAULT_ACTIVE_STATUSES`: the open tasks. Done and Stopped show only when picked. */
internal val DEFAULT_TASK_STATES: Set<DuaTaskState> =
    setOf(DuaTaskState.Queued, DuaTaskState.Running, DuaTaskState.Failed, DuaTaskState.TimedOut)

/** Dua-Duet `statusRank`: what needs the owner first, then work in flight, then finished work. */
private fun stateRank(state: DuaTaskState): Int = when (state) {
    DuaTaskState.Failed, DuaTaskState.TimedOut -> 0
    DuaTaskState.Queued -> 1
    DuaTaskState.Running -> 2
    DuaTaskState.Stopped -> 3
    DuaTaskState.Completed -> 4
}

/**
 * Dua-Duet `filteredTasks`: keeps the tasks whose state is in [states] and whose
 * title, prompt, summary or error holds [query], then sorts them by [sort]
 * (newest first inside a state).
 */
internal fun filterAndSortTasks(
    tasks: List<DuaTask>,
    query: String,
    states: Set<DuaTaskState>,
    sort: TaskSort,
): List<DuaTask> {
    val q = query.trim()
    val kept = tasks.filter { task ->
        task.state in states && (
            q.isEmpty() ||
                task.title.contains(q, ignoreCase = true) ||
                task.prompt.contains(q, ignoreCase = true) ||
                task.thoughtsSummary.contains(q, ignoreCase = true) ||
                task.error.orEmpty().contains(q, ignoreCase = true)
            )
    }
    return when (sort) {
        TaskSort.Recent -> kept.sortedByDescending { it.createdAtMs }
        TaskSort.Status -> kept.sortedWith(compareBy<DuaTask> { stateRank(it.state) }.thenByDescending { it.createdAtMs })
    }
}

/**
 * Dua-Duet `quickToggleStatus` (a chip): from the default set a chip shows only
 * its state; after that it adds or removes it, and removing the last one goes
 * back to the default.
 */
internal fun quickToggleState(current: Set<DuaTaskState>, state: DuaTaskState): Set<DuaTaskState> = when {
    current == DEFAULT_TASK_STATES -> setOf(state)
    state in current -> (current - state).ifEmpty { DEFAULT_TASK_STATES }
    else -> current + state
}

/** Dua-Duet `dropdownToggleStatus` (the filter menu): a plain checkbox. */
internal fun menuToggleState(current: Set<DuaTaskState>, state: DuaTaskState): Set<DuaTaskState> =
    if (state in current) current - state else current + state

/**
 * Dua-Duet `TasksScreen` sub-header: the scope title with its menu (All tasks or
 * Today, where Duet picks a channel; the app's tasks have no channel), then the
 * search toggle and the sort-and-filter circle with its menu.
 */
@Composable
internal fun TasksFilterHeader(
    scope: TasksFilter,
    onScopeChange: (TasksFilter) -> Unit,
    searchOpen: Boolean,
    onToggleSearch: () -> Unit,
    sort: TaskSort,
    onSortChange: (TaskSort) -> Unit,
    states: Set<DuaTaskState>,
    onMenuToggleState: (DuaTaskState) -> Unit,
    hasCustomFilter: Boolean,
    onReset: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    var scopeMenu by remember { mutableStateOf(false) }
    var filterMenu by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.homeGutter, vertical = spacing.xs),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            val scopeCd = stringResource(R.string.tasks_scope_cd)
            Row(
                modifier = Modifier
                    .heightIn(min = sizes.touchTarget)
                    .clip(MaterialTheme.shapes.medium)
                    .clickable(role = Role.Button) { scopeMenu = true }
                    .semantics { contentDescription = scopeCd }
                    .testTag("tasks_scope_trigger")
                    .padding(horizontal = spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                Text(
                    text = stringResource(scopeLabel(scope)),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Normal),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(sizes.iconBase))
            }
            DropdownMenu(
                expanded = scopeMenu,
                onDismissRequest = { scopeMenu = false },
                containerColor = MaterialTheme.colorScheme.surface,
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier.testTag("tasks_scope_menu"),
            ) {
                TasksFilter.entries.forEach { option ->
                    TasksMenuRow(
                        checked = option == scope,
                        label = stringResource(scopeLabel(option)),
                        onClick = {
                            onScopeChange(option)
                            scopeMenu = false
                        },
                        modifier = Modifier.testTag("tasks_scope_${option.name.lowercase()}"),
                    )
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            TasksCircleButton(
                contentDescription = stringResource(if (searchOpen) R.string.tasks_search_close_cd else R.string.tasks_search_tasks_cd),
                onClick = onToggleSearch,
                modifier = Modifier.testTag("tasks_search_toggle_button"),
            ) {
                Icon(
                    if (searchOpen) Icons.Rounded.Close else Icons.Rounded.Search,
                    contentDescription = null,
                    tint = palette.textPrimary,
                    modifier = Modifier.size(sizes.iconBase),
                )
            }
            Box {
                TasksCircleButton(
                    contentDescription = stringResource(R.string.tasks_filter_cd),
                    onClick = { filterMenu = true },
                    modifier = Modifier.testTag("tasks_filter_dropdown_trigger"),
                ) {
                    Icon(Icons.Rounded.FilterList, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(sizes.iconBase))
                    if (hasCustomFilter) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = spacing.md, end = spacing.md)
                                .size(spacing.smd)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .testTag("tasks_filter_dot"),
                        )
                    }
                }
                DropdownMenu(
                    expanded = filterMenu,
                    onDismissRequest = { filterMenu = false },
                    containerColor = MaterialTheme.colorScheme.surface,
                    shape = MaterialTheme.shapes.extraLarge,
                    modifier = Modifier.testTag("tasks_filter_dropdown"),
                ) {
                    TasksMenuHeading(stringResource(R.string.tasks_sort_by))
                    TaskSort.entries.forEach { option ->
                        TasksMenuRow(
                            checked = option == sort,
                            label = stringResource(sortLabel(option)),
                            onClick = { onSortChange(option) },
                            modifier = Modifier.testTag("tasks_sort_${option.name.lowercase()}"),
                        )
                    }
                    HorizontalDivider(color = palette.border, modifier = Modifier.padding(vertical = spacing.xs))
                    TasksMenuHeading(stringResource(R.string.tasks_status_tags))
                    DuaTaskState.entries.forEach { state ->
                        TasksMenuRow(
                            checked = state in states,
                            label = taskStateLabel(state),
                            onClick = { onMenuToggleState(state) },
                            modifier = Modifier.testTag("tasks_status_filter_${state.name.lowercase()}"),
                            leading = { TaskStateGlyph(state) },
                        )
                    }
                    HorizontalDivider(color = palette.border, modifier = Modifier.padding(vertical = spacing.xs))
                    TasksMenuRow(
                        checked = false,
                        label = stringResource(R.string.tasks_reset_defaults),
                        onClick = {
                            onReset()
                            filterMenu = false
                        },
                        modifier = Modifier.testTag("tasks_reset_defaults"),
                    )
                }
            }
        }
    }
}

/** Dua-Duet `TaskFilterChipsBar`: Reset (when a filter is on), the sort chip, then one chip per state. */
@Composable
internal fun TaskFilterChipsBar(
    sort: TaskSort,
    states: Set<DuaTaskState>,
    hasCustomFilter: Boolean,
    onCycleSort: () -> Unit,
    onQuickToggleState: (DuaTaskState) -> Unit,
    onReset: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    val customStates = states != DEFAULT_TASK_STATES
    val chipColors = FilterChipDefaults.filterChipColors(
        containerColor = palette.bgSurface,
        labelColor = palette.textPrimary,
        iconColor = palette.textSecondary,
        selectedContainerColor = palette.accentSoft,
        selectedLabelColor = palette.accentText,
        selectedLeadingIconColor = palette.accentText,
    )
    // A scrolling Row, not a LazyRow: every chip stays in the semantics tree for TalkBack.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = spacing.homeGutter, vertical = spacing.xs)
            .testTag("tasks_filter_chips"),
        horizontalArrangement = Arrangement.spacedBy(spacing.smd),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (hasCustomFilter) {
            run {
                FilterChip(
                    selected = false,
                    onClick = onReset,
                    label = { Text(stringResource(R.string.tasks_reset), style = DuaGenAITextStyles.filterChip) },
                    leadingIcon = { Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(sizes.iconChevron)) },
                    shape = CircleShape,
                    colors = chipColors,
                    border = BorderStroke(sizes.strokeThin, palette.borderStrong),
                    modifier = Modifier.height(sizes.chipHeight).testTag("tasks_chip_reset"),
                )
            }
        }
        run {
            val moved = sort != TaskSort.Status
            FilterChip(
                selected = moved,
                onClick = onCycleSort,
                label = {
                    Text(
                        stringResource(R.string.tasks_sort_label, stringResource(sortLabel(sort))),
                        style = DuaGenAITextStyles.filterChip,
                        fontWeight = FontWeight.SemiBold,
                    )
                },
                leadingIcon = { Icon(Icons.Rounded.SwapVert, contentDescription = null, modifier = Modifier.size(sizes.iconChevron)) },
                shape = CircleShape,
                // The list is always sorted by something, so this chip always looks picked.
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = palette.accentSoft,
                    labelColor = palette.accentText,
                    iconColor = palette.accentText,
                    selectedContainerColor = palette.accentSoft,
                    selectedLabelColor = palette.accentText,
                    selectedLeadingIconColor = palette.accentText,
                ),
                border = BorderStroke(sizes.strokeThin, palette.accent.copy(alpha = 0.45f)),
                modifier = Modifier.height(sizes.chipHeight).testTag("tasks_sort_cycle_chip"),
            )
        }
        DuaTaskState.entries.forEach { state ->
            val selected = customStates && state in states
            FilterChip(
                selected = selected,
                onClick = { onQuickToggleState(state) },
                label = {
                    Text(
                        taskStateLabel(state),
                        style = DuaGenAITextStyles.filterChip,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    )
                },
                leadingIcon = { TaskStateGlyph(state) },
                shape = CircleShape,
                colors = chipColors,
                border = BorderStroke(sizes.strokeThin, if (selected) palette.accent.copy(alpha = 0.45f) else palette.borderStrong),
                modifier = Modifier.height(sizes.chipHeight).testTag("tasks_chip_status_${state.name.lowercase()}"),
            )
        }
    }
}

@Composable
private fun TasksCircleButton(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .size(LocalDuaGenAISizes.current.touchTarget)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
        content = content,
    )
}

@Composable
private fun TasksMenuHeading(text: String) {
    val spacing = LocalDuaGenAISpacing.current
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = teamilyPalette().textSecondary,
        modifier = Modifier.padding(horizontal = spacing.s20, vertical = spacing.smd),
    )
}

@Composable
private fun TasksMenuRow(
    checked: Boolean,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val ink = teamilyPalette().textPrimary
    val selectedCd = stringResource(R.string.tasks_selected_cd)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = sizes.touchTarget)
            .clickable(onClick = onClick)
            .padding(horizontal = spacing.s20, vertical = spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.s12),
    ) {
        Box(Modifier.size(sizes.iconBase), contentAlignment = Alignment.Center) {
            if (checked) Icon(Icons.Rounded.Check, contentDescription = selectedCd, tint = ink, modifier = Modifier.size(sizes.iconBase))
        }
        leading?.invoke()
        Text(text = label, style = MaterialTheme.typography.bodyLarge, color = ink)
    }
}

private fun scopeLabel(scope: TasksFilter): Int = when (scope) {
    TasksFilter.All -> R.string.tasks_scope_all
    TasksFilter.Today -> R.string.tasks_filter_today
}

private fun sortLabel(sort: TaskSort): Int = when (sort) {
    TaskSort.Status -> R.string.tasks_sort_status
    TaskSort.Recent -> R.string.tasks_sort_recent
}
