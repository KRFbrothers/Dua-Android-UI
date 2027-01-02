package ai.duagenai.design.feature.tasks.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.data.ChatChannel
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.designsystem.withTabularNumbers
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.ui.DuaIcons
import ai.duagenai.design.core.ui.DuaLoadingIndicator
import ai.duagenai.design.core.ui.DuaSheet
import ai.duagenai.design.core.ui.DuaStatusMessage
import ai.duagenai.design.core.ui.DuaTextButton
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/** The tasks made in the channel [channelId]. One made elsewhere, or before the server kept its chat, is left out. */
internal fun channelTasks(
    tasks: List<DuaTask>,
    channelId: String,
): List<DuaTask> = tasks.filter { it.conversationId.equals(channelId, ignoreCase = true) }

/**
 * Collects [TasksViewModel] and feeds [ChannelTasksSection] on a channel's Channel info (owner decision 2 Jan 2027).
 * [load] reads every task, as All tasks does, so the tasks other screens share stay whole; the section shows its own.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ChannelTasksRoute(
    viewModel: TasksViewModel,
    channel: ChatChannel,
    load: suspend () -> List<DuaTask>,
    onCreateTask: suspend (String) -> DuaTask,
    onAction: suspend (DuaTask, DuaTaskAction) -> DuaTask,
    onOpenTask: (DuaTask) -> Unit,
    taskUpdates: Flow<DuaTask> = emptyFlow(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val currentLoad by rememberUpdatedState(load)
    val actionFailed by rememberUpdatedState(stringResource(R.string.tasks_action_failed))
    var newTaskOpen by rememberSaveable { mutableStateOf(false) }
    var actionError by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(viewModel, state.reloadToken) { viewModel.sync(signedOut = false) { currentLoad() } }
    LaunchedEffect(viewModel, taskUpdates) { taskUpdates.collect(viewModel::onTaskUpdate) }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                TasksUiEvent.Created -> newTaskOpen = false

                // The open sheet says itself why a task could not be created.
                is TasksUiEvent.ActionFailed -> if (!newTaskOpen) actionError = event.message ?: actionFailed

                is TasksUiEvent.RefreshFailed -> Unit
            }
        }
    }
    ChannelTasksSection(
        channelId = channel.id,
        load = state.shown,
        onRetry = viewModel::retry,
        onAdd = {
            viewModel.clearAddError()
            actionError = null
            newTaskOpen = true
        },
        onTaskAction = { task, action ->
            actionError = null
            viewModel.runAction(task, action, onAction)
        },
        onOpenTask = onOpenTask,
        busyTaskIds = state.busyTaskIds,
        actionError = actionError,
    )
    if (newTaskOpen) {
        val close: () -> Unit = { if (!state.adding) newTaskOpen = false }
        DuaSheet(
            onDismissRequest = close,
            sheetState =
                rememberBottomSheetState(
                    initialValue = SheetValue.Hidden,
                    enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
                ),
        ) {
            NewTaskSheetContent(
                initialTitle = "",
                adding = state.adding,
                error = state.addError?.asString(),
                onClose = close,
                onCreate = { prompt -> viewModel.add(prompt, onCreateTask) },
                heading =
                    stringResource(
                        R.string.channel_tasks_new_title,
                        channel.title.ifBlank { stringResource(R.string.drawer_channel_untitled) },
                    ),
            )
        }
    }
}

/**
 * "Tasks · 3" on a channel's page: the rows of All tasks for this channel, what needs the owner first, then what
 * is running; "Add a task"; and the finished ones folded under "Done · 2".
 */
@Composable
internal fun ChannelTasksSection(
    channelId: String,
    load: TasksLoad,
    onRetry: () -> Unit,
    onAdd: () -> Unit,
    onTaskAction: (DuaTask, DuaTaskAction) -> Unit,
    onOpenTask: (DuaTask) -> Unit,
    busyTaskIds: Set<String> = emptySet(),
    actionError: String? = null,
    nowMs: Long = System.currentTimeMillis(),
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    val tasks = remember(load, channelId) { (load as? TasksLoad.Loaded)?.let { channelTasks(it.tasks, channelId) } }
    val open = remember(tasks) { filterTasks(tasks.orEmpty(), "", TasksView.Active) }
    val done = remember(tasks) { filterTasks(tasks.orEmpty(), "", TasksView.Done) }
    var doneOpen by rememberSaveable { mutableStateOf(false) }
    val row: @Composable (DuaTask) -> Unit = { task ->
        TaskRow(
            task = task,
            nowMs = nowMs,
            busy = task.id in busyTaskIds,
            onAction = { action -> onTaskAction(task, action) },
            onOpen = { onOpenTask(task) },
            inset = 0.dp,
        )
    }
    Column(Modifier.fillMaxWidth().testTag("channel_tasks")) {
        Row(Modifier.heightIn(min = sizes.touchTarget), verticalAlignment = Alignment.CenterVertically) {
            CountedTitle(stringResource(R.string.tasks_title), open.size, Modifier.semantics { heading() })
        }
        when {
            load is TasksLoad.Loading -> {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    DuaLoadingIndicator(
                        contentDescription = stringResource(R.string.channel_tasks_loading_cd),
                        modifier = Modifier.size(sizes.iconXl).testTag("channel_tasks_loading"),
                    )
                }
            }

            tasks == null -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DuaStatusMessage(
                        text =
                            (load as? TasksLoad.Failed)?.message?.ifBlank { null }
                                ?: stringResource(R.string.tasks_load_error),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        liveRegionMode = LiveRegionMode.Assertive,
                        modifier = Modifier.weight(1f),
                    )
                    DuaTextButton(onClick = onRetry, modifier = Modifier.testTag("channel_tasks_retry")) {
                        Text(stringResource(R.string.tasks_detail_retry))
                    }
                }
            }

            else -> {
                if (tasks.isEmpty()) {
                    Text(
                        stringResource(R.string.channel_tasks_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                        modifier = Modifier.padding(bottom = spacing.smd).testTag("channel_tasks_empty"),
                    )
                }
                open.forEach { row(it) }
                if (actionError != null) {
                    DuaStatusMessage(
                        text = actionError,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        liveRegionMode = LiveRegionMode.Assertive,
                        modifier = Modifier.testTag("channel_tasks_error"),
                    )
                }
                OutlinedButton(
                    onClick = onAdd,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, palette.borderStrong),
                    modifier =
                        Modifier
                            .padding(top = spacing.smd)
                            .fillMaxWidth()
                            .heightIn(min = sizes.touchTarget)
                            .testTag("channel_tasks_add"),
                ) {
                    Icon(
                        DuaIcons.Plus,
                        contentDescription = null,
                        tint = palette.textPrimary,
                        modifier = Modifier.size(sizes.iconBase),
                    )
                    Text(
                        stringResource(R.string.channel_tasks_add),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textPrimary,
                        modifier = Modifier.padding(start = spacing.smd),
                    )
                }
                if (done.isNotEmpty()) {
                    val toggleLabel =
                        stringResource(
                            if (doneOpen) R.string.channel_tasks_done_hide_cd else R.string.channel_tasks_done_show_cd,
                        )
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = sizes.touchTarget)
                            .clickable(role = Role.Button, onClickLabel = toggleLabel) { doneOpen = !doneOpen }
                            .testTag("channel_tasks_done"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CountedTitle(stringResource(R.string.tasks_status_done), done.size, Modifier.weight(1f))
                        Icon(
                            if (doneOpen) DuaIcons.ChevronDown else DuaIcons.ChevronRight,
                            contentDescription = null,
                            tint = palette.textSecondary,
                            modifier = Modifier.size(sizes.iconBase),
                        )
                    }
                    if (doneOpen) done.forEach { row(it) }
                }
            }
        }
    }
}

/** A title with its count after it in grey; no count when it is 0. */
@Composable
private fun CountedTitle(
    title: String,
    count: Int,
    modifier: Modifier = Modifier,
) {
    val palette = teamilyPalette()
    val separator = stringResource(R.string.meta_separator)
    Text(
        text =
            buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(title) }
                if (count > 0) withStyle(SpanStyle(color = palette.textSecondary)) { append(separator + count) }
            },
        style = MaterialTheme.typography.titleMedium.withTabularNumbers(),
        color = palette.textPrimary,
        modifier = modifier,
    )
}
