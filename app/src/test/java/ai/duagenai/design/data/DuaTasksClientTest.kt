package ai.duagenai.design.data

import ai.duagenai.design.screens.DuaTaskState
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Tasks screen data: `GET /api/tasks` read through [RemoteAccountDataSource.fetchDuaTasks]. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class DuaTasksClientTest {

    private data class Call(val method: String, val url: String, val body: String?)

    private class FakeServer(private val answer: (Call) -> String) : HttpTransport {
        val calls = mutableListOf<Call>()
        override fun execute(method: String, url: String, body: String?, token: String?): String {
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

    private val listJson = """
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
    fun `fetchDuaTasks calls GET api tasks and maps every lifecycle status`() = runBlocking {
        val server = FakeServer { listJson }
        val source = RemoteAccountDataSource(JsonHttpClient(transport = server, tokenProvider = TokenStore.provider))

        val tasks = source.fetchDuaTasks()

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
    fun `RemoteTasksDataSource supports create start continue cancel and retry`() = runBlocking {
        val server = FakeServer { call ->
            when {
                call.url.endsWith("/api/tasks") && call.method == "POST" ->
                    """{"task":{"id":"t10","title":"Write doc","prompt":"Write doc","status":"waiting","lifecycleStatus":"queued","createdAtMs":10}}"""
                call.url.endsWith("/api/tasks/t10/start") ->
                    """{"task":{"id":"t10","title":"Write doc","prompt":"Write doc","status":"running","lifecycleStatus":"running","createdAtMs":10}}"""
                call.url.endsWith("/api/tasks/t10/continue") ->
                    """{"task":{"id":"t10","title":"Write doc","prompt":"Add summary","status":"waiting","lifecycleStatus":"queued","createdAtMs":10}}"""
                call.url.endsWith("/api/tasks/t10/cancel") ->
                    """{"task":{"id":"t10","title":"Write doc","status":"cancelled","lifecycleStatus":"stopped","createdAtMs":10}}"""
                call.url.endsWith("/api/tasks/t10/retry") ->
                    """{"task":{"id":"t10","title":"Write doc","status":"waiting","lifecycleStatus":"queued","createdAtMs":10}}"""
                else -> """{"tasks":[]}"""
            }
        }
        val tasks = RemoteTasksDataSource(JsonHttpClient(transport = server, tokenProvider = TokenStore.provider))
        assertEquals("t10", tasks.create(title = "Write doc", prompt = "Write doc", conversationId = "dua-ai").id)
        assertEquals(DuaTaskState.Running, tasks.start("t10").state)
        assertEquals(DuaTaskState.Queued, tasks.continueTask("t10", "Add summary").state)
        assertEquals(DuaTaskState.Stopped, tasks.cancel("t10").state)
        assertEquals(DuaTaskState.Queued, tasks.retry("t10").state)
        assertEquals(5, server.calls.size)
        assertEquals("POST", server.calls[0].method)
    }
}
