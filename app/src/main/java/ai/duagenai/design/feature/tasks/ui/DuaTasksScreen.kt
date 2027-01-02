package ai.duagenai.design.feature.tasks.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.data.taskNeedsOwner
import ai.duagenai.design.core.designsystem.DuaAnimatedVisibility
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.DuagenAIShapeTokens
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.LocalGlassSource
import ai.duagenai.design.core.designsystem.frostedChromeShadow
import ai.duagenai.design.core.designsystem.frostedGlass
import ai.duagenai.design.core.designsystem.rememberReduceMotion
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.model.DuaTaskState
import ai.duagenai.design.core.model.DuaTaskStepState
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaEmptyState
import ai.duagenai.design.core.ui.DuaIconButton
import ai.duagenai.design.core.ui.DuaIcons
import ai.duagenai.design.core.ui.DuaLoadingIndicator
import ai.duagenai.design.core.ui.DuaSearchField
import ai.duagenai.design.core.ui.DuaSheet
import ai.duagenai.design.core.ui.DuaTextField
import ai.duagenai.design.core.ui.ListErrorState
import ai.duagenai.design.core.ui.fadeUnderTopRow
import ai.duagenai.design.core.ui.minTouchTarget
import ai.duagenai.design.core.ui.rememberDuaHaptics
import ai.duagenai.design.core.ui.taskErrorText
import ai.duagenai.design.core.ui.taskStateIcon
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

/** Action available from a task card row. */
enum class DuaTaskAction { Start, Cancel, Retry }

/** What the list shows. */
sealed interface TasksLoad {
    data object Loading : TasksLoad

    data class Loaded(
        val tasks: List<DuaTask>,
    ) : TasksLoad

    data class Failed(
        val message: String,
    ) : TasksLoad

    data object SignedOut : TasksLoad
}

/**
 * All tasks, opened from the Everything Hub (owner decision 22 Dec 2026), as one clean list (owner decision
 * 31 Dec 2026): Back, the title and a search circle; Active or Done; under Active what needs the owner, then what is
 * running, each row with one labelled button; and the add box above the dock. Stateless; [TasksRoute] feeds it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DuaTasksScreen(
    load: TasksLoad,
    onRetry: () -> Unit,
    onAdd: (String) -> Unit,
    modifier: Modifier = Modifier,
    nowMs: Long = System.currentTimeMillis(),
    adding: Boolean = false,
    addError: String? = null,
    addSuccessToken: Int = 0,
    onClearAddError: () -> Unit = {},
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
    refreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    busyTaskIds: Set<String> = emptySet(),
    onTaskAction: ((DuaTask, DuaTaskAction) -> Unit)? = null,
    onOpenStudio: ((DuaTask) -> Unit)? = null,
    /** The home dock under the quick-add bar. */
    bottomBar: (@Composable () -> Unit)? = null,
    onBack: () -> Unit = {},
    onSignIn: () -> Unit = {},
    /** A task to open on its page as soon as it is loaded ([TaskOpenRequest]). */
    openTaskRequest: String? = null,
    onOpenTaskRequestHandled: () -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    val draftState = rememberTextFieldState()
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var view by rememberSaveable { mutableStateOf(TasksView.Active) }
    // The New task sheet, opened from the add box's "+".
    var newTaskOpen by rememberSaveable { mutableStateOf(false) }
    var lastAddSuccessToken by rememberSaveable { mutableIntStateOf(addSuccessToken) }
    LaunchedEffect(addSuccessToken) {
        if (addSuccessToken != lastAddSuccessToken) {
            lastAddSuccessToken = addSuccessToken
            draftState.clearText()
            newTaskOpen = false
        }
    }
    // The task whose page is open; the page reads the live task from [load].
    var openTaskId by rememberSaveable { mutableStateOf<String?>(null) }
    // The task another screen opened, such as Everything or Global search: its Back returns there, not to this list.
    var outsideTaskId by rememberSaveable { mutableStateOf<String?>(null) }
    // A task asked for from outside: open its page once the list has it.
    LaunchedEffect(openTaskRequest, load) {
        val requested = openTaskRequest ?: return@LaunchedEffect
        val loaded = load as? TasksLoad.Loaded ?: return@LaunchedEffect
        if (loaded.tasks.any { it.id == requested }) {
            openTaskId = requested
            outsideTaskId = requested
        }
        onOpenTaskRequestHandled()
    }
    val closeSearch = {
        searching = false
        query = ""
    }
    val signedOut = load is TasksLoad.SignedOut
    BackHandler(enabled = searching, onBack = closeSearch)
    // A new task is waiting, so show the list it lands in.
    val add: (String) -> Unit = { prompt ->
        view = TasksView.Active
        onAdd(prompt)
    }

    fun submit() {
        val text = draftState.text.toString().trim()
        if (text.isNotEmpty() && !adding) {
            add(text)
        }
    }
    var dockVisible by remember { mutableStateOf(true) }
    val dockScrollConnection =
        remember {
            object : NestedScrollConnection {
                override fun onPreScroll(
                    available: Offset,
                    source: NestedScrollSource,
                ): Offset {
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
    val bottomScrim =
        remember(scheme.background) {
            Brush.verticalGradient(
                0f to Color.Transparent,
                0.35f to scheme.background.copy(alpha = 0.30f),
                1f to scheme.background.copy(alpha = 0.92f),
            )
        }
    val openTask = openTaskId?.let { id -> (load as? TasksLoad.Loaded)?.tasks?.firstOrNull { it.id == id } }
    // Kept so the page still has its task while it fades out.
    var shownTask by remember { mutableStateOf(openTask) }
    LaunchedEffect(openTask) { if (openTask != null) shownTask = openTask }
    Box(modifier.fillMaxSize().background(scheme.background)) {
        // Under an open task the list keeps its place, but a screen reader must not reach it.
        val behindPage = if (openTask != null) Modifier.clearAndSetSemantics {} else Modifier
        Column(
            Modifier
                .fillMaxSize()
                .then(behindPage)
                .statusBarsPadding()
                .imePadding(),
        ) {
            TasksTopBar(
                searching = searching && !signedOut,
                query = query,
                onQueryChange = { query = it },
                onOpenSearch = { searching = true }.takeUnless { signedOut },
                onCloseSearch = closeSearch,
                onBack = onBack,
            )
            if (!searching && !signedOut) TasksViewTabs(view = view, onViewChange = { view = it })
            Box(Modifier.weight(1f).fillMaxWidth().nestedScroll(dockScrollConnection)) {
                Box(Modifier.fillMaxSize().hazeSource(glassSource).fadeUnderTopRow(scheme.background)) {
                    if (load is TasksLoad.Loaded) {
                        PullToRefreshBox(
                            isRefreshing = refreshing,
                            onRefresh = onRefresh,
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            LoadedTasks(
                                tasks = load.tasks,
                                view = view.takeUnless { searching },
                                query = query,
                                nowMs = nowMs,
                                bottomPadding = listBottomPadding,
                                onListGone = { dockVisible = true },
                            ) { task ->
                                TaskRow(
                                    task = task,
                                    nowMs = nowMs,
                                    busy = task.id in busyTaskIds,
                                    onAction =
                                        onTaskAction?.let { handler ->
                                            { action -> handler(task, action) }
                                        },
                                    onOpen = { openTaskId = task.id },
                                )
                            }
                        }
                    } else {
                        TasksStatus(
                            load = load,
                            bottomPadding = listBottomPadding,
                            onRetry = onRetry,
                            onSignIn = onSignIn,
                        )
                    }
                }
                Column(
                    modifier =
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(bottomScrim)
                            .padding(top = LocalDuaGenAISpacing.current.s12),
                ) {
                    if (!searching && !signedOut) {
                        CompositionLocalProvider(LocalGlassSource provides glassSource) {
                            Surface(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 8.dp)
                                        .frostedChromeShadow(CircleShape)
                                        .frostedGlass(CircleShape),
                                shape = CircleShape,
                                color = Color.Transparent,
                                shadowElevation = 0.dp,
                            ) {
                                Row(
                                    Modifier.padding(start = 4.dp, end = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        Modifier
                                            .size(48.dp)
                                            .clickable(role = Role.Button, enabled = !adding) {
                                                onClearAddError()
                                                newTaskOpen = true
                                            }.testTag("tasks_new_sheet_button"),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            DuaIcons.Plus,
                                            contentDescription = stringResource(R.string.tasks_new_sheet_cd),
                                            tint = scheme.onSurface,
                                        )
                                    }
                                    val addFieldCd = stringResource(R.string.tasks_add_field_cd)
                                    BasicTextField(
                                        state = draftState,
                                        modifier =
                                            Modifier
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
                                                contentAlignment = Alignment.CenterStart,
                                            ) {
                                                if (draftState.text.isEmpty()) {
                                                    Text(
                                                        stringResource(R.string.tasks_add_hint),
                                                        style = MaterialTheme.typography.bodyLarge,
                                                        color = scheme.onSurfaceVariant,
                                                    )
                                                }
                                                inner()
                                            }
                                        },
                                    )
                                    if (draftState.text.isNotBlank() || (adding && !newTaskOpen)) {
                                        Box(
                                            Modifier
                                                .size(48.dp)
                                                .clickable(role = Role.Button, enabled = !adding, onClick = ::submit)
                                                .testTag("tasks_add_send"),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (adding && !newTaskOpen) {
                                                DuaLoadingIndicator(
                                                    contentDescription = stringResource(R.string.tasks_creating_cd),
                                                    modifier = Modifier.size(LocalDuaGenAISizes.current.iconBase),
                                                )
                                            } else {
                                                Icon(
                                                    DuaIcons.ArrowUp,
                                                    contentDescription = stringResource(R.string.tasks_add_send_cd),
                                                    tint = teamilyPalette().accentText,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    // The dock and this gap trade places at the same pace, so the add box glides and never jumps.
                    DuaAnimatedVisibility(
                        visible = bottomBar == null || !dockVisible,
                        enter = expandVertically(expandFrom = Alignment.Top),
                        exit = shrinkVertically(shrinkTowards = Alignment.Top),
                    ) {
                        Spacer(Modifier.navigationBarsPadding())
                    }
                    bottomBar?.let { bar ->
                        DuaAnimatedVisibility(
                            visible = dockVisible,
                            enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                            exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
                        ) {
                            CompositionLocalProvider(LocalGlassSource provides glassSource) {
                                bar()
                            }
                        }
                    }
                }
            }
        }
        // Before the snackbar, so a failed Start, Stop or Retry is still told on the page.
        DuaAnimatedVisibility(
            visible = openTask != null,
            enter = fadeIn() + slideInVertically { it / 12 },
            exit = fadeOut() + slideOutVertically { it / 12 },
        ) {
            (openTask ?: shownTask)?.let { task ->
                TaskPage(
                    task = task,
                    nowMs = nowMs,
                    busy = task.id in busyTaskIds,
                    onAction = onTaskAction?.let { handler -> { action -> handler(task, action) } },
                    onOpenStudio = onOpenStudio?.let { handler -> { handler(task) } },
                    // The page stays up while the screen leaves, so the list never flashes past.
                    onDismiss = { if (task.id == outsideTaskId) onBack() else openTaskId = null },
                )
            }
        }
        SnackbarHost(
            snackbar,
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = if (bottomBar != null) 164.dp else 88.dp),
        )
        if (newTaskOpen) {
            val closeNewTaskSheet = {
                if (!adding) {
                    onClearAddError()
                    newTaskOpen = false
                }
            }
            DuaSheet(
                onDismissRequest = closeNewTaskSheet,
                sheetState =
                    rememberBottomSheetState(
                        initialValue = SheetValue.Hidden,
                        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
                    ),
            ) {
                NewTaskSheetContent(
                    initialTitle = draftState.text.toString(),
                    adding = adding,
                    error = addError,
                    onClose = closeNewTaskSheet,
                    onCreate = { prompt -> add(prompt) },
                )
            }
        }
    }
}

internal const val TASK_PROMPT_MAX = 4000

/** The prompt a new task is created with: the title, then the details after a blank line. */
internal fun newTaskPrompt(
    title: String,
    details: String,
): String {
    val t = title.trim()
    val d = details.trim()
    return (if (d.isEmpty()) t else "$t\n\n$d").take(TASK_PROMPT_MAX)
}

/**
 * A new task: "New task" with a Close circle, the title and the optional details, a line that says when it runs,
 * then Create task. A task is one prompt for Dua, which [newTaskPrompt] builds. Stateless so tests can drive it
 * without the sheet window.
 */
@Composable
internal fun NewTaskSheetContent(
    initialTitle: String,
    adding: Boolean,
    onClose: () -> Unit,
    onCreate: (String) -> Unit,
    error: String? = null,
    heading: String = stringResource(R.string.tasks_new_sheet_title),
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    var title by rememberSaveable { mutableStateOf(initialTitle) }
    var details by rememberSaveable { mutableStateOf("") }
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.s20)
                .padding(bottom = spacing.xxl)
                .testTag("task_create_sheet"),
        verticalArrangement = Arrangement.spacedBy(spacing.s14),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = heading,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            Box(
                Modifier
                    .size(sizes.touchTarget)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, enabled = !adding, onClick = onClose)
                    .testTag("task_create_close"),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    DuaIcons.X,
                    contentDescription = stringResource(R.string.tasks_new_sheet_close_cd),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        DuaTextField(
            value = title,
            onValueChange = { title = it.take(TASK_PROMPT_MAX) },
            enabled = !adding,
            maxLines = 2,
            label = { Text(stringResource(R.string.tasks_new_sheet_title_label)) },
            placeholder = { Text(stringResource(R.string.tasks_new_sheet_title_hint)) },
            modifier = Modifier.fillMaxWidth().testTag("task_create_title_input"),
        )
        DuaTextField(
            value = details,
            onValueChange = { details = it.take(TASK_PROMPT_MAX) },
            enabled = !adding,
            minLines = 3,
            maxLines = 6,
            label = { Text(stringResource(R.string.tasks_new_sheet_details_label)) },
            placeholder = { Text(stringResource(R.string.tasks_new_sheet_details_hint)) },
            modifier = Modifier.fillMaxWidth().testTag("task_create_summary_input"),
        )
        Text(
            stringResource(R.string.tasks_new_sheet_note),
            style = DuaGenAITextStyles.snippet,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (!error.isNullOrBlank()) {
            Text(
                text = error,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .semantics { liveRegion = LiveRegionMode.Assertive }
                        .testTag("task_create_error"),
            )
        }
        DuaButton(
            onClick = { onCreate(newTaskPrompt(title, details)) },
            enabled = title.isNotBlank() && !adding,
            modifier = Modifier.fillMaxWidth().heightIn(min = sizes.touchTarget).testTag("task_create_submit"),
        ) {
            if (adding) {
                DuaLoadingIndicator(
                    contentDescription = stringResource(R.string.tasks_creating_cd),
                    modifier = Modifier.size(sizes.iconBase),
                )
            } else {
                Text(stringResource(R.string.tasks_new_sheet_create))
            }
        }
    }
}

/** The loaded tasks of [view], or every match of [query] from both halves when [view] is null (a search). */
@Composable
private fun LoadedTasks(
    tasks: List<DuaTask>,
    view: TasksView?,
    query: String,
    nowMs: Long,
    bottomPadding: Dp,
    onListGone: () -> Unit,
    row: @Composable (DuaTask) -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val shown = remember(tasks, view, query) { filterTasks(tasks, query, view) }
    var canWaitOpen by rememberSaveable { mutableStateOf(false) }
    if (shown.isEmpty()) {
        // Scrollable, so a pull still refreshes.
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = bottomPadding)) {
            when {
                query.isNotBlank() -> {
                    TasksNoMatch(query)
                }

                view == TasksView.Done -> {
                    TasksNote(stringResource(R.string.tasks_done_empty))
                }

                tasks.isNotEmpty() -> {
                    TasksNote(stringResource(R.string.tasks_active_empty))
                }

                else -> {
                    DuaEmptyState(
                        title = stringResource(R.string.tasks_empty_title),
                        body = stringResource(R.string.tasks_empty),
                        modifier = Modifier.testTag("tasks_empty"),
                        bodyStyle = DuaGenAITextStyles.chatReply,
                    )
                }
            }
        }
        return
    }
    // Only the list scrolls a hidden dock back in, so the dock returns when the list goes.
    val currentOnListGone by rememberUpdatedState(onListGone)
    DisposableEffect(Unit) {
        onDispose { currentOnListGone() }
    }
    val sections = if (view == TasksView.Active) buildTaskSections(shown, nowMs) else emptyList()
    val canWaitAt = sections.indexOfFirst { it.key == CAN_WAIT_KEY }
    val onlyOlderWait = canWaitAt >= 0 && sections.none { it.key == NEEDS_YOU_KEY }
    val listState = rememberLazyListState()
    val reduceMotion = rememberReduceMotion()
    // "See them" opens the older tasks and brings them into view, once the opened rows are laid out.
    var goToCanWait by remember { mutableStateOf(false) }
    LaunchedEffect(goToCanWait) {
        if (!goToCanWait) return@LaunchedEffect
        withFrameNanos { }
        if (canWaitAt >= 0) {
            val header = (if (onlyOlderWait) 1 else 0) + sections.take(canWaitAt).sumOf { it.tasks.size + 1 }
            if (reduceMotion) listState.scrollToItem(header) else listState.animateScrollToItem(header)
        }
        goToCanWait = false
    }
    LazyColumn(
        Modifier.fillMaxSize().testTag("tasks_list"),
        state = listState,
        contentPadding =
            PaddingValues(top = if (view == TasksView.Active) 0.dp else spacing.smd, bottom = bottomPadding),
    ) {
        if (view == TasksView.Active) {
            if (onlyOlderWait) {
                item(key = "nothing_new") {
                    if (canWaitOpen) {
                        TasksNote(stringResource(R.string.tasks_nothing_new))
                    } else {
                        NothingNewCard(sections[canWaitAt].tasks.size) {
                            canWaitOpen = true
                            goToCanWait = true
                        }
                    }
                }
            }
            sections.forEach { section ->
                val folds = section.key == CAN_WAIT_KEY
                item(key = "section_${section.key}") {
                    if (folds) {
                        CanWaitHeader(section.tasks.size, canWaitOpen) { canWaitOpen = !canWaitOpen }
                    } else {
                        TaskSectionLabel(stringResource(section.titleRes))
                    }
                }
                if (!folds || canWaitOpen) items(section.tasks, key = { it.id }) { row(it) }
            }
        } else {
            items(shown, key = { it.id }) { row(it) }
        }
    }
}

/** What stands in for the tasks: loading, failed with Retry, or signed out. */
@Composable
private fun TasksStatus(
    load: TasksLoad,
    bottomPadding: Dp,
    onRetry: () -> Unit,
    onSignIn: () -> Unit,
) {
    val scroll = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = bottomPadding)
    when (load) {
        TasksLoad.Loading -> {
            TasksSkeleton(scroll)
        }

        is TasksLoad.Failed -> {
            Column(scroll) {
                TaskSectionLabel(stringResource(R.string.tasks_title))
                ListErrorState(
                    message = load.message,
                    onRetry = onRetry,
                    retryContentDescription = stringResource(R.string.tasks_retry_cd),
                    signInContentDescription = stringResource(R.string.main_chat_sign_in),
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "tasks_load_failed",
                    inline = true,
                )
            }
        }

        TasksLoad.SignedOut -> {
            Column(scroll.testTag("tasks_signed_out"), verticalArrangement = Arrangement.Center) {
                DuaEmptyState(
                    title = stringResource(R.string.tasks_signed_out_title),
                    body = stringResource(R.string.tasks_signed_out_body),
                    actionLabel = stringResource(R.string.main_chat_sign_in),
                    onAction = onSignIn,
                    actionTestTag = "tasks_sign_in_button",
                    bodyStyle = DuaGenAITextStyles.chatReply,
                )
            }
        }

        is TasksLoad.Loaded -> {
            Unit
        }
    }
}

/** Placeholder rows in the shape of [TaskRow]. */
@Composable
private fun TasksSkeleton(modifier: Modifier = Modifier) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val fill = MaterialTheme.colorScheme.outlineVariant
    val loadingCd = stringResource(R.string.everything_hub_tasks_loading)
    Column(
        modifier
            .padding(horizontal = spacing.homeGutter, vertical = spacing.s12)
            .testTag("tasks_loading")
            .semantics {
                contentDescription = loadingCd
                liveRegion = LiveRegionMode.Polite
            },
    ) {
        SkeletonWidths.forEach { (title, line) ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = spacing.s14),
                horizontalArrangement = Arrangement.spacedBy(spacing.s14),
            ) {
                Box(Modifier.size(sizes.iconBase).background(fill, CircleShape))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.md)) {
                    Box(Modifier.fillMaxWidth(title).height(12.dp).background(fill, CircleShape))
                    Box(Modifier.fillMaxWidth(line).height(10.dp).background(fill, CircleShape))
                }
                Box(Modifier.size(TaskPillWidth, sizes.segmentPill).background(fill, CircleShape))
            }
        }
    }
}

/** Title and second-line widths of the placeholder rows, as fractions of the room beside the button. */
private val SkeletonWidths = listOf(0.80f to 0.55f, 0.62f to 0.45f, 0.86f to 0.60f, 0.70f to 0.50f, 0.78f to 0.55f)

/** One quiet line where a half of the list has nothing. */
@Composable
private fun TasksNote(text: String) {
    Text(
        text,
        style = DuaGenAITextStyles.chatRowTitle,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(LocalDuaGenAISpacing.current.homeGutter),
    )
}

@Composable
private fun TasksNoMatch(query: String) {
    val spacing = LocalDuaGenAISpacing.current
    Column(
        Modifier.padding(horizontal = spacing.homeGutter, vertical = spacing.s12).testTag("tasks_no_match"),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        Text(
            stringResource(R.string.tasks_no_match, query.trim()),
            style = DuaGenAITextStyles.chatRowName,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            stringResource(R.string.home_no_match_hint),
            style = DuaGenAITextStyles.supportingText,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** "Needs you" or "Working now": a plain grey heading that does not fold. */
@Composable
private fun TaskSectionLabel(text: String) {
    val spacing = LocalDuaGenAISpacing.current
    Text(
        text,
        style = DuaGenAITextStyles.listSection,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier =
            Modifier
                .padding(horizontal = spacing.homeGutter)
                .padding(top = spacing.s14, bottom = spacing.sm)
                .semantics { heading() },
    )
}

/**
 * One task: its state's icon, the name, where it stands with its time, why it stopped, and one labelled button
 * ([TaskRunPill]). With large text the button goes under the words. A tap opens [TaskPage].
 */
@Composable
internal fun TaskRow(
    task: DuaTask,
    nowMs: Long,
    busy: Boolean = false,
    onAction: ((DuaTaskAction) -> Unit)? = null,
    onOpen: () -> Unit = {},
    /** Room at each side, outside and inside the tap area; 0 where the page has its own gutter. */
    inset: Dp = LocalDuaGenAISpacing.current.smd,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val scheme = MaterialTheme.colorScheme
    val failed = task.didNotFinish()
    val openCd = stringResource(R.string.tasks_row_open_cd, task.title)
    val pillBelow = LocalDensity.current.fontScale >= LARGE_TEXT_SCALE
    val pill: (@Composable () -> Unit)? =
        if (onAction != null && task.rowAction() != null) {
            { TaskRunPill(task, busy, onAction, testTag = "task_run_button_${task.id}") }
        } else {
            null
        }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = inset)
            .clip(DuagenAIShapeTokens.field)
            .clickable(role = Role.Button, onClickLabel = openCd, onClick = onOpen)
            .testTag("task_row_${task.id}")
            .padding(horizontal = inset),
    ) {
        Icon(
            taskRowIcon(task.state),
            contentDescription = null,
            tint = taskRowTint(task.state),
            modifier = Modifier.padding(top = spacing.s12).size(sizes.iconBase),
        )
        Column(
            Modifier.weight(1f).padding(start = spacing.s14, top = spacing.s12, bottom = spacing.s12),
            verticalArrangement = Arrangement.spacedBy(spacing.xxs),
        ) {
            Text(
                task.title,
                style = DuaGenAITextStyles.chatRowName,
                color = scheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                taskStatusLine(task, nowMs),
                style = DuaGenAITextStyles.supportingText,
                color = if (failed) teamilyPalette().danger else scheme.onSurfaceVariant,
            )
            if (failed && !task.error.isNullOrBlank()) {
                Text(
                    taskErrorText(task.error),
                    style = DuaGenAITextStyles.supportingText,
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (pillBelow) pill?.invoke()
        }
        if (!pillBelow && pill != null) {
            Box(Modifier.padding(start = spacing.s12, top = spacing.smd)) { pill() }
        }
    }
}

/** From this text size on, a row's button goes under its words. */
private const val LARGE_TEXT_SCALE = 1.3f

/** One headed group of the Active list. */
internal data class TaskSection(
    val key: String,
    @param:StringRes val titleRes: Int,
    val tasks: List<DuaTask>,
)

internal const val NEEDS_YOU_KEY = "needs_you"
internal const val CAN_WAIT_KEY = "can_wait"

/**
 * What needs the owner (did not finish, or waits for Start), then what is running, then what needs the owner but is
 * older ([canWait]); an empty group is left out. A running task is never under "Can wait".
 */
internal fun buildTaskSections(
    tasks: List<DuaTask>,
    nowMs: Long,
): List<TaskSection> {
    val (forOwner, working) = tasks.partition(::taskNeedsOwner)
    val (older, needsYou) = forOwner.partition { it.canWait(nowMs) }
    return listOf(
        TaskSection(NEEDS_YOU_KEY, R.string.tasks_section_needs_you, needsYou),
        TaskSection("working", R.string.tasks_section_working, working),
        TaskSection(CAN_WAIT_KEY, R.string.tasks_section_can_wait, older),
    ).filter { it.tasks.isNotEmpty() }
}

/** Whether the task ended without its result: it failed or ran out of time. */
internal fun DuaTask.didNotFinish(): Boolean = state == DuaTaskState.Failed || state == DuaTaskState.TimedOut

/** A task's one row button. The server refuses Retry on a stopped task, so that one has none. */
private fun DuaTask.rowAction(): DuaTaskAction? =
    when (state) {
        DuaTaskState.Queued -> DuaTaskAction.Start
        DuaTaskState.Running -> DuaTaskAction.Cancel
        DuaTaskState.Failed, DuaTaskState.TimedOut -> DuaTaskAction.Retry
        DuaTaskState.Completed, DuaTaskState.Stopped -> null
    }

/** The state's icon on this screen: a waiting task has a clock, the rest are the shared ones. */
internal fun taskRowIcon(state: DuaTaskState): ImageVector =
    if (state == DuaTaskState.Queued) DuaIcons.Clock else taskStateIcon(state)

@Composable
internal fun taskRowTint(state: DuaTaskState): Color {
    val palette = teamilyPalette()
    return when (state) {
        DuaTaskState.Failed, DuaTaskState.TimedOut -> palette.danger
        DuaTaskState.Running, DuaTaskState.Completed -> palette.accentText
        DuaTaskState.Queued, DuaTaskState.Stopped -> palette.textSecondary
    }
}

/** The labelled Start, Stop or Retry pill: 36dp tall in a 48dp touch area, with a spinner while the call runs. */
@Composable
private fun TaskRunPill(
    task: DuaTask,
    busy: Boolean,
    onAction: (DuaTaskAction) -> Unit,
    testTag: String,
) {
    val action = task.rowAction() ?: return
    val haptics = rememberDuaHaptics()
    val palette = teamilyPalette()
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val stop = action == DuaTaskAction.Cancel
    val ink = if (stop) palette.textPrimary else palette.accentText
    val (label, cd) =
        when (action) {
            DuaTaskAction.Start -> R.string.tasks_action_start to R.string.home_pulse_start_cd
            DuaTaskAction.Cancel -> R.string.tasks_action_stop to R.string.home_pulse_stop_cd
            DuaTaskAction.Retry -> R.string.tasks_detail_retry to R.string.home_pulse_retry_cd
        }
    val description = stringResource(cd, task.title)
    Surface(
        onClick = {
            when (action) {
                DuaTaskAction.Start, DuaTaskAction.Retry -> haptics.confirm()
                DuaTaskAction.Cancel -> haptics.reject()
            }
            onAction(action)
        },
        enabled = !busy,
        shape = CircleShape,
        color = if (stop) Color.Transparent else palette.accentSoft,
        border = if (stop) BorderStroke(sizes.strokeThin, palette.borderStrong) else null,
        modifier =
            Modifier
                .minTouchTarget()
                .widthIn(min = TaskPillWidth)
                .heightIn(min = sizes.segmentPill)
                .testTag(testTag)
                .semantics { contentDescription = description },
    ) {
        Box(Modifier.padding(horizontal = spacing.s14, vertical = spacing.xs), contentAlignment = Alignment.Center) {
            // The label keeps its room under the spinner, so the button does not change size.
            Text(
                stringResource(label),
                style = DuaGenAITextStyles.pillLabel,
                color = if (busy) Color.Transparent else ink,
            )
            if (busy) {
                DuaLoadingIndicator(
                    contentDescription = stringResource(R.string.tasks_action_busy_cd),
                    modifier = Modifier.size(spacing.lg),
                    strokeWidth = sizes.strokeThin * 2,
                    color = ink,
                )
            }
        }
    }
}

private val TaskPillWidth = 76.dp

/** Where a task stands, in plain words with its time: "Working \u00b7 step 2 of 3", "Done \u00b7 1d ago". */
@Composable
internal fun taskStatusLine(
    task: DuaTask,
    nowMs: Long,
): String =
    when (task.state) {
        DuaTaskState.Queued -> {
            val waiting = stringResource(R.string.tasks_line_waiting)
            if (task.createdAtMs > 0L) {
                stringResource(R.string.tasks_line_added, waiting, taskAgo(task.createdAtMs, nowMs))
            } else {
                waiting
            }
        }

        DuaTaskState.Running -> {
            val working = stringResource(R.string.tasks_line_working)
            if (task.steps.isEmpty()) {
                working
            } else {
                stringResource(R.string.tasks_line_step, working, currentStep(task) + 1, task.steps.size)
            }
        }

        DuaTaskState.Completed -> {
            endedLine(R.string.tasks_status_done, task, nowMs)
        }

        DuaTaskState.Stopped -> {
            endedLine(R.string.tasks_status_stopped, task, nowMs)
        }

        DuaTaskState.Failed, DuaTaskState.TimedOut -> {
            endedLine(R.string.tasks_line_unfinished, task, nowMs)
        }
    }

@Composable
private fun endedLine(
    @StringRes label: Int,
    task: DuaTask,
    nowMs: Long,
): String {
    val words = stringResource(label)
    // An older row can come without its end time; then no time shows.
    return if (task.endedAtMs > 0L) {
        stringResource(R.string.tasks_line_time, words, taskAgo(task.endedAtMs, nowMs))
    } else {
        words
    }
}

/** The step a running task is on: the first one that has not ended, counted from 0. */
internal fun currentStep(task: DuaTask): Int {
    val pending = task.stepStates.indexOf(DuaTaskStepState.Pending)
    return if (pending >= 0) pending else (task.steps.size - 1).coerceAtLeast(0)
}

/** "now", "5m ago", "4h ago" or "2d ago". */
@Composable
internal fun taskAgo(
    atMs: Long,
    nowMs: Long,
): String {
    val minutes = ((nowMs - atMs) / 60_000L).coerceAtLeast(0)
    val age =
        when {
            minutes < 1 -> return stringResource(R.string.tasks_age_now)
            minutes < 60 -> stringResource(R.string.tasks_age_minutes, minutes.toInt())
            minutes < 60 * 24 -> stringResource(R.string.tasks_age_hours, (minutes / 60).toInt())
            else -> stringResource(R.string.tasks_age_days, (minutes / (60 * 24)).toInt())
        }
    return stringResource(R.string.tasks_age_ago, age)
}

/** The All tasks top row: Back, the title and the search circle, or Back with the search field while [searching]. */
@Composable
private fun TasksTopBar(
    searching: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    /** Null while signed out, when there is nothing to search. */
    onOpenSearch: (() -> Unit)?,
    onCloseSearch: () -> Unit,
    onBack: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = spacing.homeGutter, vertical = spacing.smd),
        horizontalArrangement = Arrangement.spacedBy(spacing.smd),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DuaIconButton(
            onClick = if (searching) onCloseSearch else onBack,
            contentDescription = stringResource(R.string.back),
            modifier = Modifier.testTag("tasks_back_button"),
        ) {
            Icon(DuaIcons.ArrowLeft, contentDescription = null, modifier = Modifier.size(sizes.iconLg))
        }
        if (searching) {
            val focus = remember { FocusRequester() }
            DuaSearchField(
                query = query,
                onQueryChange = onQueryChange,
                placeholder = stringResource(R.string.tasks_search_hint),
                modifier = Modifier.weight(1f),
                inputTestTag = "tasks_search_input",
                clearTestTag = "tasks_search_clear",
                inputModifier = Modifier.focusRequester(focus),
                outlined = true,
            )
            LaunchedEffect(Unit) { focus.requestFocus() }
        } else {
            Text(
                text = stringResource(R.string.channel_hub_all_tasks),
                style = DuaGenAITextStyles.innerTitle,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier =
                    Modifier
                        .weight(1f)
                        .padding(start = spacing.xs)
                        .testTag("tasks_screen_title")
                        .semantics { heading() },
            )
            if (onOpenSearch != null) {
                DuaIconButton(
                    onClick = onOpenSearch,
                    contentDescription = stringResource(R.string.tasks_search_hint),
                    modifier = Modifier.testTag("tasks_search_open"),
                ) {
                    Icon(DuaIcons.Search, contentDescription = null, modifier = Modifier.size(sizes.iconBase))
                }
            }
        }
    }
}

private const val PREVIEW_NOW_MS = 1_766_350_000_000L

private val previewTasks =
    listOf(
        DuaTask(
            id = "preview-failed",
            title = "Sync weekly release notes",
            state = DuaTaskState.Failed,
            createdAtMs = PREVIEW_NOW_MS - 40 * 60_000L,
            endedAtMs = PREVIEW_NOW_MS - 12 * 60_000L,
            error = "Dua AI's AI engine is not reachable. Try again.",
        ),
        DuaTask(
            id = "preview-running",
            title = "Audit Tasks screen contrast ratios",
            state = DuaTaskState.Running,
            createdAtMs = PREVIEW_NOW_MS - 45 * 60_000L,
            startedAtMs = PREVIEW_NOW_MS - 4 * 60_000L,
            steps = listOf("Read the colours", "Check every button", "Write the report"),
            stepStates =
                listOf(DuaTaskStepState.Completed, DuaTaskStepState.Pending, DuaTaskStepState.Pending),
        ),
        DuaTask(
            id = "preview-queued-1",
            title = "Draft morning summary for Monday",
            state = DuaTaskState.Queued,
            createdAtMs = PREVIEW_NOW_MS - 3 * 60 * 60_000L,
        ),
        DuaTask(
            id = "preview-queued-2",
            title = "Prepare slide outline for project update",
            state = DuaTaskState.Queued,
            createdAtMs = PREVIEW_NOW_MS - 26 * 60 * 60_000L,
        ),
        DuaTask(
            id = "preview-older",
            title = "Rename canvases by topic",
            state = DuaTaskState.Queued,
            createdAtMs = PREVIEW_NOW_MS - 2 * CAN_WAIT_AFTER_MS,
        ),
    )

@Preview(name = "Tasks — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun DuaTasksScreenLightPreview() {
    DuaGenAITheme(darkTheme = false) {
        DuaTasksScreen(
            load = TasksLoad.Loaded(previewTasks),
            onRetry = {},
            onAdd = {},
            nowMs = PREVIEW_NOW_MS,
            onTaskAction = { _, _ -> },
        )
    }
}

@Preview(name = "Tasks — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun DuaTasksScreenDarkPreview() {
    DuaGenAITheme(darkTheme = true) {
        DuaTasksScreen(
            load = TasksLoad.Loaded(previewTasks),
            onRetry = {},
            onAdd = {},
            nowMs = PREVIEW_NOW_MS,
            onTaskAction = { _, _ -> },
        )
    }
}
