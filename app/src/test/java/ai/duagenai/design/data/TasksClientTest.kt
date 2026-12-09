package ai.duagenai.design.data

import ai.duagenai.design.screens.createdToday
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The `/api/tasks` JSON from API_CONTRACT.md maps to [DuaTask], and the Today filter uses the device day. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class TasksClientTest {

    private val body = """
        {"tasks":[
          {"id":"a1","title":"","prompt":"Plan the offsite","status":"waiting","lifecycleStatus":"queued","createdAtMs":1000,"error":null},
          {"id":"b2","title":"Flights","prompt":"Book flights","status":"failed","lifecycleStatus":"timed_out","createdAtMs":2000,"error":"This task reached its 10 minute limit."}
        ]}
    """.trimIndent()

    @Test
    fun parsesTheTaskList() {
        val tasks = DuaTask.parseList(body)
        assertEquals(2, tasks.size)
        assertEquals("Plan the offsite", tasks[0].title)
        assertEquals(DuaTaskState.Queued, tasks[0].state)
        assertNull(tasks[0].error)
        assertEquals(DuaTaskState.TimedOut, tasks[1].state)
        assertEquals("This task reached its 10 minute limit.", tasks[1].error)
    }

    @Test
    fun parsesOneTask() {
        val task = DuaTask.parseOne("""{"task":{"id":"c3","title":"T","prompt":"p","lifecycleStatus":"running","createdAtMs":5}}""")
        assertEquals(DuaTaskState.Running, task.state)
    }

    @Test
    fun todayKeepsOnlyTasksCreatedSinceMidnight() {
        val now = 1_800_000_000_000L
        val tasks = listOf(
            DuaTask("new", "new", "", DuaTaskState.Queued, createdAtMs = now - 1_000),
            DuaTask("old", "old", "", DuaTaskState.Queued, createdAtMs = now - 3 * 24 * 3_600_000L),
        )
        assertEquals(listOf("new"), tasks.createdToday(now).map { it.id })
    }
}
