package ai.duagenai.design.core.data

import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.model.DuaTaskState
import ai.duagenai.design.core.model.DuaTaskStepState
import ai.duagenai.design.core.network.ApiError
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** The runner keeps calling `continue`, one step at a time, until the task ends. */
@OptIn(ExperimentalCoroutinesApi::class)
class DuaTaskRunnerTest {
    /** A server with one task, whose [onContinue] can answer in place of running a step. */
    private class FakeServer(
        private val stepCount: Int = 3,
        state: DuaTaskState = DuaTaskState.Queued,
        private val onContinue: suspend (call: Int) -> Unit = {},
    ) : DuaTasksClient {
        val calls = mutableListOf<String>()
        var task =
            DuaTask(
                id = "t",
                title = "Trip",
                state = state,
                createdAtMs = 1L,
                steps = List(stepCount) { "Step $it" },
                stepStates = List(stepCount) { DuaTaskStepState.Pending },
            )

        fun count(call: String) = calls.count { it == call }

        override suspend fun fetchAll(): List<DuaTask> = listOf(task)

        override suspend fun fetchOne(taskId: String): DuaTask = task.also { calls += "get" }

        override suspend fun create(
            prompt: String,
            requestId: String,
            conversationId: String?,
        ): DuaTask = error("unused")

        override suspend fun start(taskId: String): DuaTask {
            calls += "start"
            return task.copy(state = DuaTaskState.Running).also { task = it }
        }

        override suspend fun continueTask(taskId: String): DuaTask {
            calls += "continue"
            onContinue(count("continue"))
            val done = task.stepStates.count { it == DuaTaskStepState.Completed } + 1
            task =
                task.copy(
                    state = if (done == stepCount) DuaTaskState.Completed else DuaTaskState.Running,
                    stepStates =
                        List(stepCount) {
                            if (it < done) DuaTaskStepState.Completed else DuaTaskStepState.Pending
                        },
                )
            return task
        }

        override suspend fun cancel(taskId: String): DuaTask {
            calls += "cancel"
            return task.copy(state = DuaTaskState.Stopped).also { task = it }
        }

        override suspend fun retry(taskId: String): DuaTask {
            calls += "retry"
            return task.copy(state = DuaTaskState.Queued).also { task = it }
        }
    }

    private fun TestScope.runner(
        server: FakeServer,
        sessionKey: () -> String? = { "owner" },
    ) = DuaTaskRunner(server, backgroundScope, sessionKey)

    @Test
    fun startRunsEveryStepAndTellsTheScreensAfterEach() =
        runTest {
            val server = FakeServer()
            val runner = runner(server)
            val seen = mutableListOf<DuaTask>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { runner.updates.toList(seen) }

            assertEquals(DuaTaskState.Running, runner.start("t").state)
            advanceUntilIdle()
            runCurrent()

            assertEquals(listOf("start", "continue", "continue", "continue"), server.calls)
            assertEquals(
                listOf(0, 1, 2, 3),
                seen.map { task -> task.stepStates.count { it == DuaTaskStepState.Completed } },
            )
            assertEquals(DuaTaskState.Completed, seen.last().state)
        }

    @Test
    fun retryStartsTheTaskAgain() =
        runTest {
            val server = FakeServer(stepCount = 1, state = DuaTaskState.Failed)
            runner(server).retry("t")
            runCurrent()
            assertEquals(listOf("retry", "start", "continue"), server.calls)
        }

    @Test
    fun aTaskAlreadyRunningIsNotRunTwiceAndAWaitingOneIsLeftAlone() =
        runTest {
            val server = FakeServer(state = DuaTaskState.Running) { awaitCancellation() }
            val runner = runner(server)
            runner.run(server.task)
            runner.run(server.task)
            runner.run(server.task.copy(id = "waiting", state = DuaTaskState.Queued))
            runCurrent()
            assertEquals(listOf("continue"), server.calls)
        }

    @Test
    fun cancelEndsTheRun() =
        runTest {
            val server = FakeServer { awaitCancellation() }
            val runner = runner(server)
            runner.start("t")
            runCurrent()
            assertEquals(DuaTaskState.Stopped, runner.cancel("t").state)
            testScheduler.advanceTimeBy(60_000)
            runCurrent()
            assertEquals(listOf("start", "continue", "cancel"), server.calls)
        }

    /** A step that outlives the read timeout, or a busy answer, is waited for and read again, not given up. */
    @Test
    fun aSlowOrBusyStepIsReadAgainAndTheRunGoesOn() =
        runTest {
            val server =
                FakeServer(stepCount = 1) { call ->
                    if (call == 1) throw ApiError.forReadTimeout("Continue task")
                    if (call == 2) throw ApiError.forStatus(409, "Continue task")
                }
            runner(server).start("t")
            testScheduler.advanceTimeBy(60_000)
            runCurrent()
            assertEquals(listOf("start", "continue", "get", "continue", "get", "continue"), server.calls)
            assertEquals(DuaTaskState.Completed, server.task.state)
        }

    @Test
    fun aRefusalOrASignOutEndsTheRun() =
        runTest {
            val refused = FakeServer { throw ApiError.forStatus(403, "Continue task") }
            runner(refused).start("t")
            var owner: String? = "owner"
            val signedOut = FakeServer { owner = null }
            runner(signedOut) { owner }.start("t")
            testScheduler.advanceTimeBy(60_000)
            runCurrent()
            assertEquals(1, refused.count("continue"))
            assertEquals(1, signedOut.count("continue"))
        }

    /** A step costs money, so a server that keeps answering without progress is not asked for ever. */
    @Test
    fun aRunThatMakesNoProgressStops() =
        runTest {
            val server = FakeServer(state = DuaTaskState.Running) { throw ApiError.forNetworkFailure("Continue task") }
            runner(server).run(server.task)
            testScheduler.advanceTimeBy(60 * 60_000)
            runCurrent()
            assertEquals(26, server.count("continue"))
        }
}
