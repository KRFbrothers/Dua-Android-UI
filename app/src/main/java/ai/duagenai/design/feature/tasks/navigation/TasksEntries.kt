package ai.duagenai.design.feature.tasks.navigation

import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.core.data.RemoteTasksDataSource
import ai.duagenai.design.core.data.TaskOpenRequest
import ai.duagenai.design.core.data.createTaskWithoutStarting
import ai.duagenai.design.core.ui.rememberUrlOpener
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

/** Registers All tasks, which the Everything Hub opens; it keeps the shared [tabDock]. */
internal fun EntryProviderScope<NavKey>.tasksEntries(
    navigator: DuaNavigator,
    tabDock: @Composable () -> Unit = {},
    userName: String = "",
    openSignIn: () -> Unit = { navigator.navigate(DuaNavKey.Login, singleTop = true) },
) {
    entry<DuaNavKey.Tasks> {
        // Signed in: the owner's saved tasks from `/api/tasks*`. Signed out: show an inline sign-in prompt.
        val sessionToken by TokenStore.session.collectAsStateWithLifecycle()
        val tasksSource = remember { RemoteTasksDataSource() }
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
            onOpenSearch = { navigator.navigate(DuaNavKey.Search, singleTop = true) },
            onAskDua = { navigator.openNewDuaChat() },
            onOpenSettings = { navigator.navigate(DuaNavKey.Settings) },
            onSignIn = openSignIn,
            signedOut = signedOut,
            userName = userName,
            load = if (sessionToken != null) tasksSource::fetchAll else null,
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
                    { task, action ->
                        when (action) {
                            DuaTaskAction.Start -> tasksSource.start(task.id)
                            DuaTaskAction.Continue -> tasksSource.continueTask(task.id)
                            DuaTaskAction.Cancel -> tasksSource.cancel(task.id)
                            DuaTaskAction.Retry -> tasksSource.retry(task.id)
                        }
                    }
                } else {
                    null
                },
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
