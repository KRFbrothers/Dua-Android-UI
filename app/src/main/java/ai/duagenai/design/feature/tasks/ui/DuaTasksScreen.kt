package ai.duagenai.design.feature.tasks.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.data.TaskAttention
import ai.duagenai.design.core.designsystem.DuaAnimatedVisibility
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.LocalGlassSource
import ai.duagenai.design.core.designsystem.frostedChromeShadow
import ai.duagenai.design.core.designsystem.frostedGlass
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.designsystem.withTabularNumbers
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.model.DuaTaskState
import ai.duagenai.design.core.network.safeUserMessage
import ai.duagenai.design.core.ui.DuaEmptyIcon
import ai.duagenai.design.core.ui.DuaEmptyState
import ai.duagenai.design.core.ui.DuaIconButton
import ai.duagenai.design.core.ui.DuaIcons
import ai.duagenai.design.core.ui.DuaLoadingIndicator
import ai.duagenai.design.core.ui.DuaProfileMonogram
import ai.duagenai.design.core.ui.DuaSearchField
import ai.duagenai.design.core.ui.DuaSheet
import ai.duagenai.design.core.ui.DuaStatusMessage
import ai.duagenai.design.core.ui.DuaTextButton
import ai.duagenai.design.core.ui.DuaTextField
import ai.duagenai.design.core.ui.DuaTopBarCapsule
import ai.duagenai.design.core.ui.DuaTopBarCapsuleButton
import ai.duagenai.design.core.ui.minTouchTarget
import android.util.Log
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import java.util.Calendar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Action available from a task card row. */
enum class DuaTaskAction { Start, Continue, Cancel, Retry }

/** The Tasks screen's scope: every task, or the ones created today. */
enum class TasksFilter { All, Today }

/** What the list below the filter shows. */
sealed interface TasksLoad {
    data object Loading : TasksLoad

    data class Loaded(val tasks: List<DuaTask>) : TasksLoad

    data class Failed(val message: String) : TasksLoad

    data object SignedOut : TasksLoad
}

/** Tasks that were created today (the device's calendar day) for the Today filter. */
internal fun List<DuaTask>.createdToday(nowMs: Long): List<DuaTask> {
    val start = Calendar.getInstance().apply {
        timeInMillis = nowMs
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    return filter { it.createdAtMs >= start }
}

/**
 * All tasks, opened from the Everything Hub (owner decision 22 Dec 2026): Back, the
 * title, and a capsule with Global search and the profile (Settings). Under it
 * Active / Done, Today and search, one row per task (status icon, title, age,
 * status line), and a quick-add bar above the keyboard. Stateless; [DuaTasksRoute] feeds it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DuaTasksScreen(
    load: TasksLoad,
    filter: TasksFilter,
    onFilterChange: (TasksFilter) -> Unit,
    onRetry: () -> Unit,
    onAdd: (String) -> Unit,
    modifier: Modifier = Modifier,
    nowMs: Long = System.currentTimeMillis(),
    adding: Boolean = false,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
    busyTaskIds: Set<String> = emptySet(),
    onTaskAction: ((DuaTask, DuaTaskAction) -> Unit)? = null,
    onOpenStudio: ((DuaTask) -> Unit)? = null,
    /** The home dock under the quick-add bar. */
    bottomBar: (@Composable () -> Unit)? = null,
    onBack: () -> Unit = {},
    onOpenSearch: () -> Unit = {},
    /** The empty list's Ask Dua: opens a new Dua chat. */
    onAskDua: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onSignIn: () -> Unit = {},
    /** The owner's name, for the profile initial in the top bar. */
    userName: String = "",
    /** A task to open in its detail sheet as soon as it is loaded ([TaskOpenRequest]). */
    openTaskRequest: String? = null,
    onOpenTaskRequestHandled: () -> Unit = {}
) {
    val scheme = MaterialTheme.colorScheme
    val draftState = rememberTextFieldState()
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var view by rememberSaveable { mutableStateOf(TasksView.Active) }
    // Dua-Duet `collapsedSectionKeys`: groups the owner folded away.
    var collapsed by remember { mutableStateOf<Set<String>>(emptySet()) }
    // Dua-Duet `CreateTaskBottomSheet`, opened from the quick-add bar's "+".
    var newTaskOpen by rememberSaveable { mutableStateOf(false) }
    // The task whose Dua-Duet detail sheet is open; the sheet reads the live task from [load].
    var openTaskId by rememberSaveable { mutableStateOf<String?>(null) }
    // A task asked for from outside (Global search): open its sheet once the list has it.
    LaunchedEffect(openTaskRequest, load) {
        val requested = openTaskRequest ?: return@LaunchedEffect
        val loaded = load as? TasksLoad.Loaded ?: return@LaunchedEffect
        if (loaded.tasks.any { it.id == requested }) openTaskId = requested
        onOpenTaskRequestHandled()
    }
    val resetFilters = {
        query = ""
        onFilterChange(TasksFilter.All)
    }
    // A new task is waiting, so show the list it lands in.
    val add: (String) -> Unit = { prompt ->
        view = TasksView.Active
        onAdd(prompt)
    }

    fun submit() {
        val text = draftState.text.toString().trim()
        if (text.isNotEmpty() && !adding) {
            add(text)
            draftState.clearText()
        }
    }
    var dockVisible by remember { mutableStateOf(true) }
    val dockScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < -8f) {
                    dockVisible = false
                } else if (available.y > 8f) {
                    dockVisible = true
                }
                return Offset.Zero
            }
        }
    }
    val glassSource = LocalGlassSource.current ?: rememberHazeState()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val listBottomPadding = (if (bottomBar != null) 168.dp else 88.dp) + navBarBottom
    val bottomScrim = remember(scheme.background) {
        Brush.verticalGradient(
            0f to Color.Transparent,
            0.35f to scheme.background.copy(alpha = 0.30f),
            1f to scheme.background.copy(alpha = 0.92f)
        )
    }
    Box(modifier.fillMaxSize().background(scheme.background)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
            TasksTopBar(
                userName = userName,
                onBack = onBack,
                onOpenSearch = onOpenSearch,
                onOpenSettings = onOpenSettings
            )
            TasksFilterHeader(
                view = view,
                onViewChange = { view = it },
                todayOnly = filter == TasksFilter.Today,
                onTodayOnlyChange = { onFilterChange(if (it) TasksFilter.Today else TasksFilter.All) },
                searchOpen = searchOpen,
                onToggleSearch = {
                    searchOpen = !searchOpen
                    if (!searchOpen) query = ""
                }
            )
            DuaAnimatedVisibility(visible = searchOpen) {
                DuaSearchField(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = stringResource(R.string.tasks_search_hint),
                    inputTestTag = "tasks_search_input",
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = LocalDuaGenAISpacing.current.homeGutter,
                            vertical = LocalDuaGenAISpacing.current.sm
                        )
                )
            }
            Box(Modifier.weight(1f).fillMaxWidth().nestedScroll(dockScrollConnection)) {
                Box(Modifier.fillMaxSize().hazeSource(glassSource)) {
                    when (load) {
                        TasksLoad.Loading -> DuaLoadingIndicator(
                            contentDescription = stringResource(R.string.everything_hub_tasks_loading),
                            modifier = Modifier.align(Alignment.Center)
                        )

                        is TasksLoad.Failed -> Column(
                            Modifier.align(Alignment.Center).padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            DuaStatusMessage(
                                text = load.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = scheme.onSurfaceVariant,
                                liveRegionMode = LiveRegionMode.Assertive
                            )
                            DuaTextButton(onClick = onRetry, modifier = Modifier.sizeIn(minHeight = 48.dp)) {
                                Text(stringResource(R.string.tasks_retry), color = teamilyPalette().accentText)
                            }
                        }

                        TasksLoad.SignedOut -> Column(
                            Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .testTag("tasks_signed_out"),
                            verticalArrangement = Arrangement.Center
                        ) {
                            DuaEmptyState(
                                title = stringResource(R.string.tasks_signed_out_title),
                                body = stringResource(R.string.tasks_signed_out_body),
                                actionLabel = stringResource(R.string.action_sign_in),
                                onAction = onSignIn,
                                actionTestTag = "tasks_sign_in_button",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minTouchTarget()
                                    .padding(LocalDuaGenAISpacing.current.xxl),
                                icon = { DuaEmptyIcon(DuaIcons.ListChecks) }
                            )
                        }

                        is TasksLoad.Loaded -> {
                            val scoped = if (filter == TasksFilter.Today) load.tasks.createdToday(nowMs) else load.tasks
                            val shown = filterTasks(scoped, query, view)
                            if (shown.isEmpty() && (query.isNotBlank() || filter == TasksFilter.Today)) {
                                // Search or Today hides them all; offer Reset.
                                Column(
                                    Modifier.align(Alignment.Center).padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        stringResource(R.string.tasks_no_match),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = scheme.onSurfaceVariant
                                    )
                                    DuaTextButton(
                                        onClick = resetFilters,
                                        modifier = Modifier
                                            .sizeIn(minHeight = 48.dp)
                                            .testTag("tasks_empty_reset_button")
                                    ) {
                                        Text(
                                            stringResource(R.string.tasks_reset_defaults),
                                            color = teamilyPalette().accentText
                                        )
                                    }
                                }
                            } else if (shown.isEmpty() && load.tasks.isNotEmpty()) {
                                Text(
                                    stringResource(
                                        if (view ==
                                            TasksView.Active
                                        ) {
                                            R.string.tasks_active_empty
                                        } else {
                                            R.string.tasks_done_empty
                                        }
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = scheme.onSurfaceVariant,
                                    modifier = Modifier.align(Alignment.Center).padding(24.dp)
                                )
                            } else if (shown.isEmpty()) {
                                Column(
                                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    DuaEmptyState(
                                        title = stringResource(R.string.tasks_empty_title),
                                        body = stringResource(R.string.tasks_empty),
                                        actionLabel = stringResource(R.string.tasks_empty_action),
                                        onAction = onAskDua,
                                        modifier = Modifier.fillMaxWidth().padding(LocalDuaGenAISpacing.current.xxl),
                                        icon = { DuaEmptyIcon(DuaIcons.ListChecks) }
                                    )
                                }
                            } else {
                                val sections = buildTaskSections(shown)
                                // Only the list scrolls a hidden dock back in, so the dock returns when the list goes.
                                DisposableEffect(Unit) {
                                    onDispose { dockVisible = true }
                                }
                                LazyColumn(
                                    Modifier.fillMaxSize().testTag("tasks_list"),
                                    verticalArrangement = Arrangement.spacedBy(LocalDuaGenAISpacing.current.xs),
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                                        start = LocalDuaGenAISpacing.current.homeGutter,
                                        end = LocalDuaGenAISpacing.current.homeGutter,
                                        top = LocalDuaGenAISpacing.current.smd,
                                        bottom = listBottomPadding
                                    )
                                ) {
                                    sections.forEach { section ->
                                        val expanded = section.key !in collapsed
                                        item(key = "section_${section.key}") {
                                            TaskGroupHeader(
                                                section = section,
                                                expanded = expanded,
                                                onToggle = {
                                                    collapsed = if (expanded) {
                                                        collapsed + section.key
                                                    } else {
                                                        collapsed - section.key
                                                    }
                                                }
                                            )
                                        }
                                        if (expanded) {
                                            items(section.tasks, key = { it.id }) { task ->
                                                TaskRow(
                                                    task = task,
                                                    nowMs = nowMs,
                                                    busy = task.id in busyTaskIds,
                                                    onAction = onTaskAction?.let { handler ->
                                                        { action -> handler(task, action) }
                                                    },
                                                    onOpen = { openTaskId = task.id }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(bottomScrim)
                        .padding(top = LocalDuaGenAISpacing.current.s12)
                ) {
                    CompositionLocalProvider(LocalGlassSource provides glassSource) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                                .frostedChromeShadow(CircleShape)
                                .frostedGlass(CircleShape),
                            shape = CircleShape,
                            color = Color.Transparent,
                            shadowElevation = 0.dp
                        ) {
                            Row(
                                Modifier.padding(start = 4.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    Modifier
                                        .size(48.dp)
                                        .clickable(role = Role.Button, enabled = !adding) { newTaskOpen = true }
                                        .testTag("tasks_new_sheet_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        DuaIcons.Plus,
                                        contentDescription = stringResource(R.string.tasks_new_sheet_cd),
                                        tint = scheme.onSurface
                                    )
                                }
                                val addFieldCd = stringResource(R.string.tasks_add_field_cd)
                                BasicTextField(
                                    state = draftState,
                                    modifier = Modifier
                                        .weight(1f)
                                        .semantics { contentDescription = addFieldCd }
                                        .testTag("tasks_add_field"),
                                    inputTransformation = InputTransformation.maxLengthTrim(TASK_PROMPT_MAX),
                                    lineLimits = TextFieldLineLimits.SingleLine,
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface),
                                    cursorBrush = SolidColor(scheme.primary),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                    onKeyboardAction = { submit() },
                                    decorator = { inner ->
                                        Box(
                                            Modifier.sizeIn(minHeight = 48.dp),
                                            contentAlignment = Alignment.CenterStart
                                        ) {
                                            if (draftState.text.isEmpty()) {
                                                Text(
                                                    stringResource(R.string.tasks_add_hint),
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    color = scheme.onSurfaceVariant
                                                )
                                            }
                                            inner()
                                        }
                                    }
                                )
                                Box(
                                    Modifier
                                        .size(48.dp)
                                        .clickable(
                                            role = Role.Button,
                                            enabled = draftState.text.isNotBlank() && !adding,
                                            onClick = ::submit
                                        )
                                        .testTag("tasks_add_send"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        DuaIcons.ArrowUp,
                                        contentDescription = stringResource(R.string.tasks_add_send_cd),
                                        tint = if (draftState.text.isNotBlank() &&
                                            !adding
                                        ) {
                                            teamilyPalette().accentText
                                        } else {
                                            scheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                        }
                    }
                    // The dock and this gap trade places at the same pace, so the add box glides and never jumps.
                    DuaAnimatedVisibility(
                        visible = bottomBar == null || !dockVisible,
                        enter = expandVertically(expandFrom = Alignment.Top),
                        exit = shrinkVertically(shrinkTowards = Alignment.Top)
                    ) {
                        Spacer(Modifier.navigationBarsPadding())
                    }
                    bottomBar?.let { bar ->
                        DuaAnimatedVisibility(
                            visible = dockVisible,
                            enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                            exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut()
                        ) {
                            CompositionLocalProvider(LocalGlassSource provides glassSource) {
                                bar()
                            }
                        }
                    }
                }
            }
        }
        SnackbarHost(
            snackbar,
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = if (bottomBar != null) 164.dp else 88.dp)
        )
        if (newTaskOpen) {
            DuaSheet(
                onDismissRequest = { newTaskOpen = false },
                sheetState = rememberBottomSheetState(
                    initialValue = SheetValue.Hidden,
                    enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
                )
            ) {
                NewTaskSheetContent(
                    initialTitle = draftState.text.toString(),
                    adding = adding,
                    onClose = { newTaskOpen = false },
                    onCreate = { prompt ->
                        add(prompt)
                        draftState.clearText()
                        newTaskOpen = false
                    }
                )
            }
        }
        val openTask = openTaskId?.let { id -> (load as? TasksLoad.Loaded)?.tasks?.firstOrNull { it.id == id } }
        if (openTask != null) {
            TaskDetailSheet(
                task = openTask,
                nowMs = nowMs,
                busy = openTask.id in busyTaskIds,
                onAction = onTaskAction?.let { handler -> { action -> handler(openTask, action) } },
                onOpenStudio = onOpenStudio?.let { handler -> { handler(openTask) } },
                onDismiss = { openTaskId = null }
            )
        }
    }
}

internal const val TASK_PROMPT_MAX = 4000

/** The prompt a new task is created with: the title, then the details after a blank line. */
internal fun newTaskPrompt(title: String, details: String): String {
    val t = title.trim()
    val d = details.trim()
    return (if (d.isEmpty()) t else "$t\n\n$d").take(TASK_PROMPT_MAX)
}

/**
 * A new task, as Dua-Duet `CreateTaskBottomSheet`: "New task" with a Close circle, the title and
 * the optional details, then a green Create task pill. Duet's priority, status, assignee, channel
 * and attachment sections are not ported: a task here is one prompt for Dua AI, which
 * [newTaskPrompt] builds. Stateless so tests can drive it without the sheet window.
 */
@Composable
internal fun NewTaskSheetContent(
    initialTitle: String,
    adding: Boolean,
    onClose: () -> Unit,
    onCreate: (String) -> Unit
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    var title by rememberSaveable { mutableStateOf(initialTitle) }
    var details by rememberSaveable { mutableStateOf("") }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = spacing.s20)
            .padding(bottom = spacing.xxl)
            .testTag("task_create_sheet"),
        verticalArrangement = Arrangement.spacedBy(spacing.s14)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.tasks_new_sheet_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f).semantics { heading() }
            )
            Box(
                Modifier
                    .size(sizes.touchTarget)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onClose)
                    .testTag("task_create_close"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    DuaIcons.X,
                    contentDescription = stringResource(R.string.tasks_new_sheet_close_cd),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        DuaTextField(
            value = title,
            onValueChange = { title = it.take(TASK_PROMPT_MAX) },
            maxLines = 2,
            label = { Text(stringResource(R.string.tasks_new_sheet_title_label)) },
            placeholder = { Text(stringResource(R.string.tasks_new_sheet_title_hint)) },
            modifier = Modifier.fillMaxWidth().testTag("task_create_title_input")
        )
        DuaTextField(
            value = details,
            onValueChange = { details = it.take(TASK_PROMPT_MAX) },
            minLines = 3,
            maxLines = 6,
            label = { Text(stringResource(R.string.tasks_new_sheet_details_label)) },
            placeholder = { Text(stringResource(R.string.tasks_new_sheet_details_hint)) },
            modifier = Modifier.fillMaxWidth().testTag("task_create_summary_input")
        )
        Button(
            onClick = { onCreate(newTaskPrompt(title, details)) },
            enabled = title.isNotBlank() && !adding,
            shape = CircleShape,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = sizes.touchTarget)
                .testTag("task_create_submit")
        ) {
            Text(stringResource(R.string.tasks_new_sheet_create), style = MaterialTheme.typography.titleSmall)
        }
    }
}

/**
 * One task as Dua-Duet `TaskRowItem`: the state glyph in a 48dp ring, the title
 * (struck through when done) and its age, the state in its colour with the
 * summary or error after a dot, and the run circle ([TaskRunCircle]) at the end.
 * A tap opens [TaskDetailSheet], which holds Continue and Open Studio.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TaskRow(
    task: DuaTask,
    nowMs: Long,
    busy: Boolean = false,
    onAction: ((DuaTaskAction) -> Unit)? = null,
    onOpen: () -> Unit = {}
) {
    val palette = teamilyPalette()
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val scheme = MaterialTheme.colorScheme
    val done = task.state == DuaTaskState.Completed
    val label = taskStateLabel(task.state)
    val stateTint = when (task.state) {
        DuaTaskState.Failed, DuaTaskState.TimedOut -> palette.danger
        DuaTaskState.Running -> palette.accentText
        else -> palette.textSecondary
    }
    val note = task.error?.takeIf { it.isNotBlank() } ?: task.thoughtsSummary
    val openCd = stringResource(R.string.tasks_row_open_cd, task.title)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(role = Role.Button, onClickLabel = openCd, onClick = onOpen)
            .testTag("task_row_${task.id}")
            .padding(vertical = spacing.sm)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.smd),
            verticalAlignment = Alignment.Top
        ) {
            Box(Modifier.size(sizes.touchTarget), contentAlignment = Alignment.Center) {
                Icon(
                    taskStateIcon(task.state),
                    contentDescription = null,
                    tint = stateTint,
                    modifier = Modifier.size(sizes.iconBase)
                )
            }
            Column(
                Modifier.weight(1f).padding(top = spacing.smd),
                verticalArrangement = Arrangement.spacedBy(spacing.xs)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        task.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Normal,
                            textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None
                        ),
                        color = if (done) palette.textSecondary else palette.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        taskAge(task.createdAtMs, nowMs),
                        style = MaterialTheme.typography.bodySmall.withTabularNumbers(),
                        color = palette.textSecondary,
                        modifier = Modifier.padding(start = spacing.md)
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(label, style = MaterialTheme.typography.bodyMedium, color = stateTint, maxLines = 1)
                    if (note.isNotBlank()) {
                        Text(
                            stringResource(R.string.tasks_row_note, note),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = spacing.sm)
                        )
                    }
                }
            }
            if (onAction != null) {
                TaskRunCircle(task, busy, onAction, testTag = "task_run_button_${task.id}")
            }
        }
    }
}

/** One group of the list: the tasks in one [state]. */
internal data class TaskSection(val key: String, val state: DuaTaskState, val tasks: List<DuaTask>)

/** Dua-Duet `buildTaskSections`: one group per state, in the list's order. */
internal fun buildTaskSections(tasks: List<DuaTask>): List<TaskSection> =
    tasks.groupBy { it.state }.map { (state, group) -> TaskSection(state.name.lowercase(), state, group) }

/** Dua-Duet `TaskGroupHeader`: "Queued · 3" and a chevron that folds the group. */
@Composable
private fun TaskGroupHeader(section: TaskSection, expanded: Boolean, onToggle: () -> Unit) {
    val palette = teamilyPalette()
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val title = taskStateLabel(section.state)
    val toggleCd =
        stringResource(if (expanded) R.string.tasks_group_collapse_cd else R.string.tasks_group_expand_cd, title)
    Row(
        Modifier
            .heightIn(min = sizes.touchTarget)
            .clip(MaterialTheme.shapes.medium)
            .clickable(role = Role.Button, onClick = onToggle)
            .semantics(mergeDescendants = true) {
                heading()
                contentDescription = toggleCd
            }
            .testTag("tasks_group_${section.key}")
            .padding(horizontal = spacing.smd),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.sm)
    ) {
        Text(
            stringResource(R.string.tasks_group_header, title, section.tasks.size),
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textSecondary
        )
        Icon(
            if (expanded) DuaIcons.ChevronDown else DuaIcons.ChevronUp,
            contentDescription = null,
            tint = palette.textSecondary,
            modifier = Modifier.size(sizes.iconChevron)
        )
    }
}

/**
 * The round Start (queued), Stop (running) or Retry (failed, stopped or timed
 * out) button of a task row. A done task has none.
 */
@Composable
internal fun TaskRunCircle(
    task: DuaTask,
    busy: Boolean,
    onAction: (DuaTaskAction) -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val palette = teamilyPalette()
    val sizes = LocalDuaGenAISizes.current
    val running = task.state == DuaTaskState.Running
    val action = when (task.state) {
        DuaTaskState.Queued -> DuaTaskAction.Start
        DuaTaskState.Running -> DuaTaskAction.Cancel
        DuaTaskState.Failed, DuaTaskState.TimedOut, DuaTaskState.Stopped -> DuaTaskAction.Retry
        DuaTaskState.Completed -> return
    }
    val description = when (action) {
        DuaTaskAction.Start -> stringResource(R.string.home_pulse_start_cd, task.title)
        DuaTaskAction.Cancel -> stringResource(R.string.home_pulse_stop_cd, task.title)
        else -> stringResource(R.string.home_pulse_retry_cd, task.title)
    }
    Surface(
        onClick = { if (!busy) onAction(action) },
        enabled = !busy,
        shape = CircleShape,
        // Stop is quiet: a muted circle with the strong edge and an ink square.
        color = if (running) MaterialTheme.colorScheme.surfaceVariant else palette.accentSoft,
        border = if (running) BorderStroke(sizes.strokeThin, palette.borderStrong) else null,
        modifier = modifier
            .size(sizes.touchTarget)
            .testTag(testTag)
            .semantics { contentDescription = description }
    ) {
        Box(contentAlignment = Alignment.Center) {
            when {
                busy -> DuaLoadingIndicator(
                    contentDescription = stringResource(R.string.tasks_action_busy_cd),
                    modifier = Modifier.size(sizes.searchIcon),
                    strokeWidth = sizes.strokeThin * 2,
                    color = palette.accentText
                )

                running -> Icon(
                    DuaIcons.Square,
                    contentDescription = null,
                    tint = palette.textPrimary,
                    modifier = Modifier.size(sizes.iconBase)
                )

                else -> Icon(
                    imageVector = if (action == DuaTaskAction.Retry) DuaIcons.RotateCcw else DuaIcons.Play,
                    contentDescription = null,
                    tint = palette.accentText,
                    modifier = Modifier.size(sizes.iconBase)
                )
            }
        }
    }
}

/** "now", "5m", "4h" or "2d": how long ago the task was created. */
@Composable
internal fun taskAge(createdAtMs: Long, nowMs: Long): String {
    val minutes = ((nowMs - createdAtMs) / 60_000L).coerceAtLeast(0)
    return when {
        minutes < 1 -> stringResource(R.string.tasks_age_now)
        minutes < 60 -> stringResource(R.string.tasks_age_minutes, minutes.toInt())
        minutes < 60 * 24 -> stringResource(R.string.tasks_age_hours, (minutes / 60).toInt())
        else -> stringResource(R.string.tasks_age_days, (minutes / (60 * 24)).toInt())
    }
}

/**
 * The Tasks screen. With [load] (the nav host passes `GET /api/tasks`) the list shows the owner's saved
 * Dua AI tasks, with a spinner while loading and Try again on a failure. Without [load] (previews) the
 * list starts empty. Signed-in quick-add calls [onCreateTask], which creates the task and leaves it
 * waiting. The owner starts it from the row. Signed out, quick-add stays in memory for this visit only.
 */
@Composable
fun DuaTasksRoute(
    modifier: Modifier = Modifier,
    load: (suspend () -> List<DuaTask>)? = null,
    onCreateTask: (suspend (String) -> DuaTask)? = null,
    onAction: (suspend (DuaTask, DuaTaskAction) -> DuaTask)? = null,
    onOpenStudio: ((DuaTask) -> Unit)? = null,
    bottomBar: (@Composable () -> Unit)? = null,
    onBack: () -> Unit = {},
    onOpenSearch: () -> Unit = {},
    /** The empty list's Ask Dua: opens a new Dua chat. */
    onAskDua: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onSignIn: () -> Unit = {},
    signedOut: Boolean = false,
    userName: String = "",
    openTaskRequest: String? = null,
    onOpenTaskRequestHandled: () -> Unit = {}
) {
    var localTasks by remember { mutableStateOf<List<DuaTask>>(emptyList()) }
    var remote by remember {
        mutableStateOf<TasksLoad>(
            when {
                signedOut -> TasksLoad.SignedOut
                load == null -> TasksLoad.Loaded(emptyList())
                else -> TasksLoad.Loading
            }
        )
    }
    var reloads by remember { mutableIntStateOf(0) }
    var adding by remember { mutableStateOf(false) }
    var busyIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var filter by rememberSaveable { mutableStateOf(TasksFilter.All) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val fallbackError = stringResource(R.string.tasks_load_error)
    val actionFailed = stringResource(R.string.tasks_action_failed)
    val createdMsg = stringResource(R.string.tasks_created)
    LaunchedEffect(signedOut, load != null, reloads) {
        if (signedOut) {
            remote = TasksLoad.SignedOut
        } else if (load != null) {
            remote = TasksLoad.Loading
            remote = try {
                TasksLoad.Loaded(load())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.d("DuaTasksScreen", "Failed to load tasks", e)
                TasksLoad.Failed(e.safeUserMessage(fallbackError))
            }
        }
    }
    // Every load and action keeps the dock's hub dot in step (signed in only).
    if (!signedOut && load != null) {
        val loaded = (remote as? TasksLoad.Loaded)?.tasks
        LaunchedEffect(loaded) { loaded?.let(TaskAttention::update) }
    }
    val shown = when (val current = remote) {
        is TasksLoad.Loaded -> TasksLoad.Loaded(localTasks + current.tasks)
        else -> current
    }
    DuaTasksScreen(
        load = shown,
        filter = filter,
        onFilterChange = { filter = it },
        onRetry = { reloads++ },
        onBack = onBack,
        onOpenSearch = onOpenSearch,
        onAskDua = onAskDua,
        onOpenSettings = onOpenSettings,
        onSignIn = onSignIn,
        userName = userName,
        openTaskRequest = openTaskRequest,
        onOpenTaskRequestHandled = onOpenTaskRequestHandled,
        adding = adding,
        snackbar = snackbar,
        busyTaskIds = busyIds,
        onOpenStudio = onOpenStudio,
        bottomBar = bottomBar,
        onTaskAction = if (onAction != null) {
            { task, action ->
                scope.launch {
                    busyIds = busyIds + task.id
                    try {
                        val updated = onAction(task, action)
                        val cur = remote
                        if (cur is TasksLoad.Loaded) {
                            remote = TasksLoad.Loaded(cur.tasks.map { if (it.id == updated.id) updated else it })
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.d("DuaTasksScreen", "Task action failed", e)
                        snackbar.showSnackbar(e.safeUserMessage(actionFailed))
                    } finally {
                        busyIds = busyIds - task.id
                    }
                }
            }
        } else {
            null
        },
        onAdd = { prompt ->
            if (onCreateTask != null) {
                scope.launch {
                    adding = true
                    try {
                        val task = onCreateTask(prompt)
                        val cur = remote
                        remote = if (cur is TasksLoad.Loaded) {
                            TasksLoad.Loaded(listOf(task) + cur.tasks.filterNot { it.id == task.id })
                        } else {
                            TasksLoad.Loaded(listOf(task))
                        }
                        snackbar.showSnackbar(createdMsg)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.d("DuaTasksScreen", "Failed to create task", e)
                        snackbar.showSnackbar(e.safeUserMessage(actionFailed))
                    } finally {
                        adding = false
                    }
                }
            } else {
                localTasks =
                    listOf(
                        DuaTask(
                            id = "local-${localTasks.size}-${System.nanoTime()}",
                            title = prompt,
                            state = DuaTaskState.Queued,
                            createdAtMs = System.currentTimeMillis()
                        )
                    ) +
                    localTasks
            }
        },
        modifier = modifier
    )
}

/**
 * The All tasks top bar: Back (to the Everything Hub), the title beside it, and a
 * capsule with Global search and the profile.
 */
@Composable
private fun TasksTopBar(userName: String, onBack: () -> Unit, onOpenSearch: () -> Unit, onOpenSettings: () -> Unit) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val ink = teamilyPalette().textPrimary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.homeGutter, vertical = spacing.smd),
        horizontalArrangement = Arrangement.spacedBy(spacing.smd),
        verticalAlignment = Alignment.CenterVertically
    ) {
        DuaIconButton(
            onClick = onBack,
            contentDescription = stringResource(R.string.back),
            modifier = Modifier.testTag("tasks_back_button")
        ) {
            Icon(DuaIcons.ArrowLeft, contentDescription = null, modifier = Modifier.size(sizes.iconBase))
        }
        Text(
            text = stringResource(R.string.channel_hub_all_tasks),
            style = DuaGenAITextStyles.screenTitle,
            color = ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(start = spacing.xs)
                .testTag("tasks_screen_title")
                .semantics { heading() }
        )
        DuaTopBarCapsule {
            DuaTopBarCapsuleButton(
                contentDescription = stringResource(R.string.tasks_search_cd),
                onClick = onOpenSearch,
                modifier = Modifier.testTag("tasks_global_search_button")
            ) {
                Icon(
                    DuaIcons.Search,
                    contentDescription = null,
                    tint = ink,
                    modifier = Modifier.size(sizes.iconBase)
                )
            }
            DuaTopBarCapsuleButton(
                contentDescription = stringResource(R.string.dua_home_settings_cd),
                onClick = onOpenSettings,
                modifier = Modifier.testTag("tasks_profile_button")
            ) {
                DuaProfileMonogram(userName = userName)
            }
        }
    }
}

/** A task state's icon, shared by the task rows and the filter chips. */
internal fun taskStateIcon(state: DuaTaskState): ImageVector = when (state) {
    DuaTaskState.Queued -> DuaIcons.Circle
    DuaTaskState.Running -> DuaIcons.RefreshCw
    DuaTaskState.Completed -> DuaIcons.CheckCircle2
    DuaTaskState.Failed -> DuaIcons.AlertCircle
    DuaTaskState.Stopped -> DuaIcons.Ban
    DuaTaskState.TimedOut -> DuaIcons.AlertCircle
}

/** A task state's name ("Queued", "Done"...). */
@Composable
internal fun taskStateLabel(state: DuaTaskState): String = stringResource(
    when (state) {
        DuaTaskState.Queued -> R.string.tasks_status_queued
        DuaTaskState.Running -> R.string.tasks_status_running
        DuaTaskState.Completed -> R.string.tasks_status_done
        DuaTaskState.Failed -> R.string.tasks_status_failed
        DuaTaskState.Stopped -> R.string.tasks_status_stopped
        DuaTaskState.TimedOut -> R.string.tasks_status_timed_out
    }
)

/** Dua-Duet `TaskStatusGlyph`: the state's icon at chip size, read out by the label beside it. */
@Composable
internal fun TaskStateGlyph(state: DuaTaskState) {
    Icon(
        taskStateIcon(state),
        contentDescription = null,
        tint = teamilyPalette().accentText,
        modifier = Modifier.size(LocalDuaGenAISizes.current.iconChevron)
    )
}

private const val PREVIEW_NOW_MS = 1_766_350_000_000L

private val previewTasks = listOf(
    DuaTask(
        id = "preview-failed",
        title = "Sync weekly release notes",
        state = DuaTaskState.Failed,
        createdAtMs = PREVIEW_NOW_MS - 12 * 60_000L,
        error = "GitHub token expired. Reconnect in Settings."
    ),
    DuaTask(
        id = "preview-running",
        title = "Audit Tasks screen contrast ratios",
        state = DuaTaskState.Running,
        createdAtMs = PREVIEW_NOW_MS - 45 * 60_000L,
        thoughtsSummary = "Checking light and dark tokens against WCAG AA.",
        steps = listOf("Read palette tokens", "Check chip states", "Verify row typography")
    ),
    DuaTask(
        id = "preview-queued-1",
        title = "Draft morning summary for Monday",
        state = DuaTaskState.Queued,
        createdAtMs = PREVIEW_NOW_MS - 3 * 60 * 60_000L,
        thoughtsSummary = "Pull open tasks and yesterday's notes."
    ),
    DuaTask(
        id = "preview-queued-2",
        title = "Prepare slide outline for project update",
        state = DuaTaskState.Queued,
        createdAtMs = PREVIEW_NOW_MS - 26 * 60 * 60_000L
    )
)

@Preview(name = "Tasks — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun DuaTasksScreenLightPreview() {
    DuaGenAITheme(darkTheme = false) {
        DuaTasksScreen(
            load = TasksLoad.Loaded(previewTasks),
            filter = TasksFilter.All,
            onFilterChange = {},
            onRetry = {},
            onAdd = {},
            nowMs = PREVIEW_NOW_MS,
            userName = "Fareed",
            onTaskAction = { _, _ -> }
        )
    }
}

@Preview(name = "Tasks — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun DuaTasksScreenDarkPreview() {
    DuaGenAITheme(darkTheme = true) {
        DuaTasksScreen(
            load = TasksLoad.Loaded(previewTasks),
            filter = TasksFilter.All,
            onFilterChange = {},
            onRetry = {},
            onAdd = {},
            nowMs = PREVIEW_NOW_MS,
            userName = "Fareed",
            onTaskAction = { _, _ -> }
        )
    }
}
