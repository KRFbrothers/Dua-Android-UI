package ai.duagenai.design.core.data

import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.model.DuaTaskState
import ai.duagenai.design.core.model.DuaTaskStepState
import ai.duagenai.design.core.network.ApiConfig
import ai.duagenai.design.core.network.HttpTransport
import ai.duagenai.design.core.network.JsonHttpClient
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Tasks screen data: `GET /api/tasks` read through [RemoteTasksDataSource.fetchAll]. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class DuaTasksClientTest {
    /** The Tasks dock dot: only a task the owner has to start or retry lights it. */
    @Test
    fun `task attention lights for queued failed and timed out tasks only`() {
        fun task(state: DuaTaskState) = DuaTask(id = state.name, title = state.name, state = state, createdAtMs = 0L)
        val needs = DuaTaskState.entries.filter { taskNeedsOwner(task(it)) }
        assertEquals(listOf(DuaTaskState.Queued, DuaTaskState.Failed, DuaTaskState.TimedOut), needs)
        try {
            TaskAttention.update(listOf(task(DuaTaskState.Completed), task(DuaTaskState.Running)))
            assertFalse(TaskAttention.needsOwner.value)
            TaskAttention.update(listOf(task(DuaTaskState.Completed), task(DuaTaskState.Failed)))
            assertTrue(TaskAttention.needsOwner.value)
            TaskAttention.clear()
            assertFalse(TaskAttention.needsOwner.value)
        } finally {
            TaskAttention.clear()
        }
    }

    /** The server copies a task's title from the prompt, which can be a reply's Markdown cut at 80 characters. */
    @Test
    fun `a task title is plain text and its prompt stays as written`() {
        val body =
            JSONObject()
                .put(
                    "tasks",
                    org.json
                        .JSONArray()
                        .put(
                            JSONObject()
                                .put("id", "t1")
                                .put("title", "**TL;DR:** Pack **light")
                                .put("prompt", "**TL;DR:** Pack **light**"),
                        ),
                )
        val task = parseDuaTasks(body.toString()).single()
        assertEquals("TL;DR: Pack light", task.title)
        assertEquals("**TL;DR:** Pack **light**", task.prompt)
    }

    private data class Call(
        val method: String,
        val url: String,
        val body: String?,
    )

    private class FakeServer(
        private val answer: (Call) -> String,
    ) : HttpTransport {
        val calls = mutableListOf<Call>()

        override fun execute(
            method: String,
            url: String,
            body: String?,
            token: String?,
        ): String {
            val call = Call(method, url, body)
            calls += call
            return answer(call)
        }
    }

    @Before
    fun setUp() {
        ApiConfig.overrideBaseUrl = "https://api.example"
        TokenStore.clear()
    }

    @After
    fun tearDown() {
        ApiConfig.overrideBaseUrl = null
        TokenStore.clear()
    }

    private val listJson =
        """
        {"tasks":[
          {"id":"t1","title":"Plan the trip","prompt":"plan","status":"waiting","lifecycleStatus":"queued","createdAtMs":1800000000000,"error":null},
          {"id":"t2","title":"","prompt":"Summarise the PR","status":"running","lifecycleStatus":"running","createdAtMs":1800000001000},
          {"id":"t3","title":"Done one","status":"completed","lifecycleStatus":"completed","createdAtMs":1},
          {"id":"t4","title":"Too long","status":"failed","lifecycleStatus":"timed_out","error":"This task reached its 10 minute limit.","createdAtMs":2},
          {"id":"t5","title":"Stopped one","status":"cancelled","lifecycleStatus":"stopped","createdAtMs":3},
          {"id":"t6","title":"Old row","status":"cancelled","createdAtMs":4},
          {"id":"t7","title":"Broke","status":"failed","lifecycleStatus":"failed","error":"Engine said no.","createdAtMs":5},
          {"title":"No id is skipped","lifecycleStatus":"queued"}
        ]}
        """.trimIndent()

    @Test
    fun `fetchAll calls GET api tasks and maps every lifecycle status`() =
        runBlocking {
            val server = FakeServer { listJson }
            val source =
                RemoteTasksDataSource(JsonHttpClient(transport = server, tokenProvider = TokenStore.provider))

            val tasks = source.fetchAll()

            assertEquals(1, server.calls.size)
            assertEquals("GET", server.calls[0].method)
            assertEquals("https://api.example/api/tasks", server.calls[0].url)
            assertEquals(listOf("t1", "t2", "t3", "t4", "t5", "t6", "t7"), tasks.map { it.id })
            assertEquals(
                listOf(
                    DuaTaskState.Queued,
                    DuaTaskState.Running,
                    DuaTaskState.Completed,
                    DuaTaskState.TimedOut,
                    DuaTaskState.Stopped,
                    DuaTaskState.Stopped,
                    DuaTaskState.Failed,
                ),
                tasks.map { it.state },
            )
            assertEquals("Summarise the PR", tasks[1].title)
            assertEquals(1_800_000_000_000L, tasks[0].createdAtMs)
            assertNull(tasks[0].error)
            assertEquals("This task reached its 10 minute limit.", tasks[3].error)
        }

    @Test
    fun `an empty list is an empty list`() {
        assertEquals(emptyList<Any>(), parseDuaTasks("""{"tasks":[]}"""))
    }

    @Test
    fun `a task keeps step titles and an empty plan stays empty`() {
        val withSteps =
            parseSingleDuaTask(
                """{"task":{"id":"t","title":"Trip","status":"waiting","lifecycleStatus":"queued","createdAtMs":1,"steps":[{"title":"Look up trains","status":"pending"},{"agent":"checker","title":""}]}}""",
            )
        assertEquals(listOf("Look up trains", "checker"), withSteps?.steps)
        val noSteps =
            parseSingleDuaTask(
                """{"task":{"id":"t2","title":"Trip","status":"waiting","lifecycleStatus":"queued","createdAtMs":1}}""",
            )
        assertEquals(emptyList<String>(), noSteps?.steps)
    }

    @Test
    fun `fetchOne reads GET api tasks id`() =
        runBlocking {
            val server =
                FakeServer {
                    """{"task":{"id":"t10","title":"Write doc","status":"waiting","lifecycleStatus":"queued","createdAtMs":10,"steps":[{"title":"Research"},{"title":"Write"}]}}"""
                }
            val tasks = RemoteTasksDataSource(JsonHttpClient(transport = server, tokenProvider = TokenStore.provider))

            val task = tasks.fetchOne("t10")

            assertEquals("GET", server.calls.single().method)
            assertEquals("https://api.example/api/tasks/t10", server.calls.single().url)
            assertEquals(listOf("Research", "Write"), task.steps)
            assertEquals(DuaTaskState.Queued, task.state)
        }

    @Test
    fun `RemoteTasksDataSource supports create start continue cancel and retry`() =
        runBlocking {
            val server =
                FakeServer { call ->
                    when {
                        call.url.endsWith("/api/tasks") && call.method == "POST" -> {
                            """{"task":{"id":"t10","title":"Write doc","prompt":"Write doc","status":"waiting","lifecycleStatus":"queued","createdAtMs":10}}"""
                        }

                        call.url.endsWith("/api/tasks/t10/start") -> {
                            """{"task":{"id":"t10","title":"Write doc","prompt":"Write doc","status":"running","lifecycleStatus":"running","createdAtMs":10}}"""
                        }

                        call.url.endsWith("/api/tasks/t10/continue") -> {
                            """{"task":{"id":"t10","title":"Write doc","prompt":"Add summary","status":"waiting","lifecycleStatus":"queued","createdAtMs":10}}"""
                        }

                        call.url.endsWith("/api/tasks/t10/cancel") -> {
                            """{"task":{"id":"t10","title":"Write doc","status":"cancelled","lifecycleStatus":"stopped","createdAtMs":10}}"""
                        }

                        call.url.endsWith("/api/tasks/t10/retry") -> {
                            """{"task":{"id":"t10","title":"Write doc","status":"waiting","lifecycleStatus":"queued","createdAtMs":10}}"""
                        }

                        else -> {
                            """{"tasks":[]}"""
                        }
                    }
                }
            val tasks = RemoteTasksDataSource(JsonHttpClient(transport = server, tokenProvider = TokenStore.provider))
            assertEquals("t10", tasks.create(prompt = "Write doc", requestId = "req-10").id)
            assertEquals(DuaTaskState.Running, tasks.start("t10").state)
            assertEquals(DuaTaskState.Queued, tasks.continueTask("t10").state)
            assertEquals(DuaTaskState.Stopped, tasks.cancel("t10").state)
            assertEquals(DuaTaskState.Queued, tasks.retry("t10").state)
            assertEquals(5, server.calls.size)
            assertEquals("POST", server.calls[0].method)
        }

    @Test
    fun `a task made in a channel sends and keeps the channel id`() =
        runBlocking {
            val server =
                FakeServer { call ->
                    val chat = JSONObject(call.body!!).opt("conversationId") ?: JSONObject.NULL
                    val task =
                        JSONObject()
                            .put("id", "t1")
                            .put("title", "Pack")
                            .put("conversationId", chat)
                    JSONObject().put("task", task).toString()
                }
            val tasks = RemoteTasksDataSource(JsonHttpClient(transport = server, tokenProvider = TokenStore.provider))
            assertEquals("c1", tasks.create("Pack", conversationId = "c1").conversationId)
            assertEquals(null, tasks.create("Pack").conversationId)
            assertFalse(JSONObject(server.calls[1].body!!).has("conversationId"))
        }

    @Test
    fun `workflow execution parser and RemoteWorkflowsDataSource support list, cancel, and retry`() =
        runBlocking {
            val runsJson =
                """
                {"runs":[
                  {"id":"run_1","workflowId":"wf_daily","title":"Morning brief","status":"running","attempt":2,"cancelRequested":false,"createdAt":"2026-12-13T08:00:00Z"},
                  {"id":"run_2","workflowId":"wf_daily","title":"Morning brief","status":"failed","attempt":1,"error":"Timeout"}
                ]}
                """.trimIndent()
            val parsed = parseWorkflowExecutions(runsJson)
            assertEquals(2, parsed.size)
            assertEquals("run_1", parsed[0].id)
            assertEquals("running", parsed[0].status)
            assertEquals(2, parsed[0].attempt)
            assertEquals("Timeout", parsed[1].error)

            val server =
                FakeServer { call ->
                    when {
                        call.url.endsWith("/api/workflow-executions") && call.method == "GET" -> {
                            runsJson
                        }

                        call.url.endsWith("/api/workflow-executions/run_1/cancel") -> {
                            """{"run":{"id":"run_1","workflowId":"wf_daily","title":"Morning brief","status":"cancelled","attempt":2,"cancelRequested":true}}"""
                        }

                        call.url.endsWith("/api/workflow-executions/run_2/retry") -> {
                            """{"run":{"id":"run_2","workflowId":"wf_daily","title":"Morning brief","status":"queued","attempt":2}}"""
                        }

                        else -> {
                            """{"runs":[]}"""
                        }
                    }
                }
            val workflows =
                RemoteWorkflowsDataSource(JsonHttpClient(transport = server, tokenProvider = TokenStore.provider))
            assertEquals(2, workflows.fetchExecutions().size)
            val cancelled = workflows.cancel("run_1", expectedAttempt = 2)
            assertEquals("cancelled", cancelled.status)
            assertEquals(2, JSONObject(server.calls[1].body!!).getInt("expectedAttempt"))
            val retried = workflows.retry("run_2", expectedAttempt = 1)
            assertEquals("queued", retried.status)
            assertEquals(2, retried.attempt)
            assertEquals(1, JSONObject(server.calls[2].body!!).getInt("expectedAttempt"))
        }

    /** A completed task carries its document as `artifact: { title, text, mime }`, with no id or link. */
    @Test
    fun aCompletedTaskKeepsItsWrittenResult() {
        val done =
            parseSingleDuaTask(
                """{"task":{"id":"t1","title":"Trip","lifecycleStatus":"completed","artifact":{"title":"Trip","text":"# Plan\nDay one","mime":"text/markdown"}}}""",
            )
        assertEquals("# Plan\nDay one", done?.result)
        val waiting =
            parseSingleDuaTask("""{"task":{"id":"t2","title":"Trip","lifecycleStatus":"queued","artifact":null}}""")
        assertEquals("", waiting?.result)
    }

    @Test
    fun aTaskKeepsWhatEachStepWrote() {
        val task =
            parseSingleDuaTask(
                """{"task":{"id":"t1","title":"Trip","steps":[{"title":"Find","status":"completed","output":"**Goa**\nis warm"},{"status":"completed","output":"no title"},{"title":"Write","status":"pending","output":""},{"title":"Old"}]}}""",
            )
        assertEquals(listOf("Find", "Write", "Old"), task?.steps)
        // A step without a title is left out, and its text with it, so the two lists stay in step.
        assertEquals(listOf("**Goa**\nis warm", "", ""), task?.stepOutputs)
    }

    @Test
    fun aTaskKeepsTheStateOfEachStepAndItsTimes() {
        val running =
            parseSingleDuaTask(
                """{"task":{"id":"t1","title":"Trip","lifecycleStatus":"running","startedAtMs":7,"finishedAtMs":null,"steps":[{"title":"Find","status":"completed"},{"title":"Check","status":"failed"},{"title":"Pick","status":"skipped"},{"title":"Write","status":"pending"}]}}""",
            )
        assertEquals(
            listOf(
                DuaTaskStepState.Completed,
                DuaTaskStepState.Failed,
                DuaTaskStepState.Skipped,
                DuaTaskStepState.Pending,
            ),
            running?.stepStates,
        )
        assertEquals(7L, running?.startedAtMs)
        assertEquals(0L, running?.endedAtMs)
        val stopped =
            parseSingleDuaTask(
                """{"task":{"id":"t2","title":"Trip","lifecycleStatus":"stopped","finishedAtMs":null,"stoppedAtMs":9}}""",
            )
        assertEquals(9L, stopped?.endedAtMs)
    }
}
