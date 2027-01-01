package ai.duagenai.design.core.data

import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.model.DuaTaskState
import ai.duagenai.design.core.network.ApiError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

/**
 * Runs a started task to its end. The server's `start` only marks a task running, and each `continue` call runs one
 * step, so something has to keep calling it: without that the task sat still until its 10 minute limit.
 *
 * It lives as long as the app's process, so a task goes on when its screen is left. When the process ends the steps
 * stop, and [run] picks the task up again the next time All tasks or its chat loads it.
 */
class DuaTaskRunner(
    private val tasks: DuaTasksClient,
    private val scope: CoroutineScope,
    /** Whose tasks these are; a run ends when it changes. */
    private val sessionKey: () -> String? = { TokenStore.sessionKey.value },
) {
    private val _updates = MutableSharedFlow<DuaTask>(extraBufferCapacity = UPDATE_BUFFER)

    /** Each task this runner changed, as the server last returned it. */
    val updates: SharedFlow<DuaTask> = _updates.asSharedFlow()

    private val runs = HashMap<String, Job>()

    /** Starts a waiting task and runs its steps. The answer comes back at once, while the steps go on. */
    suspend fun start(taskId: String): DuaTask =
        tasks.start(taskId).also {
            // An older run may still be waiting to read this task again; the new one takes its place.
            stopRun(taskId)
            publish(it)
            run(it)
        }

    /** Retry on the server only makes a failed task wait again, so this starts it too. */
    suspend fun retry(taskId: String): DuaTask {
        publish(tasks.retry(taskId))
        return start(taskId)
    }

    /** Stops a waiting or running task. */
    suspend fun cancel(taskId: String): DuaTask =
        tasks.cancel(taskId).also {
            stopRun(taskId)
            publish(it)
        }

    private fun stopRun(taskId: String) {
        synchronized(runs) { runs.remove(taskId) }?.cancel()
    }

    /** Runs what is left of [task]. Does nothing when it is not running, or when a run is already on it. */
    fun run(task: DuaTask) {
        if (task.state != DuaTaskState.Running) return
        synchronized(runs) {
            if (runs[task.id]?.isActive == true) return
            val job = scope.launch(start = CoroutineStart.LAZY) { runSteps(task) }
            runs[task.id] = job
            job.start()
        }
    }

    private suspend fun runSteps(first: DuaTask) {
        val owner = sessionKey()
        var task = first
        var stalls = 0
        while (task.state == DuaTaskState.Running && stalls <= MAX_STALLS && sessionKey() == owner) {
            var timedOut = false
            val next =
                try {
                    tasks.continueTask(task.id)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (!worthAnotherTry(e)) return
                    timedOut = (e as? ApiError)?.timedOut == true
                    null
                }
            currentCoroutineContext().ensureActive()
            if (sessionKey() != owner) return
            if (next != null) publish(next)
            if (next != null && (next.state != DuaTaskState.Running || next.stepStates != task.stepStates)) {
                task = next
                stalls = 0
                continue
            }
            // No step finished: the call failed, or another call is on this task. Wait, then read where it stands.
            stalls += 1
            // A step may outlive our read timeout, so give it time to end before asking for another one.
            delay(if (timedOut) SLOW_STEP_WAIT_MS else minOf(stalls * STALL_WAIT_MS, MAX_STALL_WAIT_MS))
            if (sessionKey() != owner) return
            task = readAgain(task)
        }
    }

    /** The task as the server has it now, or [task] when it cannot be read. */
    private suspend fun readAgain(task: DuaTask): DuaTask {
        val now =
            try {
                tasks.fetchOne(task.id)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                return task
            }
        currentCoroutineContext().ensureActive()
        if (now != task) publish(now)
        return now
    }

    /** A 409 means the task is busy or already over, and [readAgain] tells which. Other refusals are final. */
    private fun worthAnotherTry(e: Exception): Boolean {
        val error = e as? ApiError ?: return false
        return error.retryable || error.status == CONFLICT
    }

    private fun publish(task: DuaTask) {
        TaskAttention.replace(task)
        _updates.tryEmit(task)
    }

    companion object {
        private const val UPDATE_BUFFER = 64
        private const val CONFLICT = 409
        private const val STALL_WAIT_MS = 5_000L
        private const val MAX_STALL_WAIT_MS = 30_000L
        private const val SLOW_STEP_WAIT_MS = 15_000L

        /** Together these waits outlast the server's 10 minute limit, which ends the task by itself. */
        private const val MAX_STALLS = 25

        /** The app's one runner, so two screens never run the same task twice. */
        val shared: DuaTaskRunner by lazy {
            DuaTaskRunner(RemoteTasksDataSource(), CoroutineScope(SupervisorJob() + Dispatchers.Default))
        }
    }
}
