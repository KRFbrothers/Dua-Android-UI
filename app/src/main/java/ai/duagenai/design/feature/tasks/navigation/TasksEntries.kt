package ai.duagenai.design.feature.tasks.navigation

import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.core.data.ChatChannel
import ai.duagenai.design.core.data.DuaTaskRunner
import ai.duagenai.design.core.data.RemoteTasksDataSource
import ai.duagenai.design.core.data.TaskOpenRequest
import ai.duagenai.design.core.data.createTaskWithoutStarting
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.ui.rememberUrlOpener
import ai.duagenai.design.feature.tasks.ui.ChannelTasksRoute
import ai.duagenai.design.feature.tasks.ui.DuaTaskAction
import ai.duagenai.design.feature.tasks.ui.TasksRoute
import ai.duagenai.design.feature.tasks.ui.TasksViewModel
import ai.duagenai.design.nav.DuaNavKey
import ai.duagenai.design.nav.DuaNavigator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey

/** Registers All tasks, which the Sidebar and the Everything Hub open; it keeps the shared [tabDock]. */
internal fun EntryProviderScope<NavKey>.tasksEntries(
    navigator: DuaNavigator,
    tabDock: @Composable () -> Unit = {},
    openSignIn: () -> Unit = { navigator.navigate(DuaNavKey.Login, singleTop = true) },
) {
    entry<DuaNavKey.Tasks> {
        // Signed in: the owner's saved tasks from `/api/tasks*`. Signed out: show an inline sign-in prompt.
        val sessionToken by TokenStore.session.collectAsStateWithLifecycle()
        val tasksSource = remember { RemoteTasksDataSource() }
        val taskRunner = DuaTaskRunner.shared
        val urlOpener = rememberUrlOpener()
        val openTaskRequest by TaskOpenRequest.taskId.collectAsStateWithLifecycle()
        val signedOut = sessionToken == null
        val tasksViewModel: TasksViewModel = viewModel(factory = TasksViewModel.factory())
        remember(tasksViewModel) {
            tasksViewModel.prepareInitial(signedOut = signedOut, remoteEnabled = !signedOut)
            tasksViewModel
        }
        TasksRoute(
            viewModel = tasksViewModel,
            bottomBar = tabDock,
            onBack = navigator::popBack,
            onSignIn = openSignIn,
            signedOut = signedOut,
            load =
                if (sessionToken != null) {
                    // A task whose steps stopped when the app was closed goes on from here.
                    { tasksSource.fetchAll().onEach(taskRunner::run) }
                } else {
                    null
                },
            onCreateTask =
                if (sessionToken != null) {
                    { prompt ->
                        createTaskWithoutStarting(tasksSource, prompt)
                    }
                } else {
                    null
                },
            onAction =
                if (sessionToken != null) {
                    { task, action -> taskRunner.act(task, action) }
                } else {
                    null
                },
            taskUpdates = taskRunner.updates,
            onOpenStudio = { task ->
                if (!urlOpener.open(task.artifactUrl)) {
                    navigator.navigate(DuaNavKey.Artifacts, singleTop = true)
                }
            },
            openTaskRequest = openTaskRequest,
            onOpenTaskRequestHandled = TaskOpenRequest::consume,
        )
    }
}

private suspend fun DuaTaskRunner.act(
    task: DuaTask,
    action: DuaTaskAction,
): DuaTask =
    when (action) {
        DuaTaskAction.Start -> start(task.id)
        DuaTaskAction.Cancel -> cancel(task.id)
        DuaTaskAction.Retry -> retry(task.id)
    }

/** The tasks of [channel] on its Channel info, for a signed-in owner. It makes the same calls as All tasks. */
@Composable
internal fun ChannelTasks(
    channel: ChatChannel,
    onOpenTask: (DuaTask) -> Unit,
) {
    val tasksSource = remember { RemoteTasksDataSource() }
    val taskRunner = DuaTaskRunner.shared
    ChannelTasksRoute(
        viewModel = viewModel(key = "channel_tasks_${channel.id}", factory = TasksViewModel.factory()),
        channel = channel,
        load = { tasksSource.fetchAll().onEach(taskRunner::run) },
        onCreateTask = { prompt -> createTaskWithoutStarting(tasksSource, prompt, channel.id) },
        onAction = { task, action -> taskRunner.act(task, action) },
        taskUpdates = taskRunner.updates,
        onOpenTask = onOpenTask,
    )
}
