package ai.duagenai.design.feature.tasks.ui

import ai.duagenai.design.core.data.DuaTasksClient
import ai.duagenai.design.core.data.createTaskWithoutStarting
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.model.DuaTaskState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The Today filter keeps only tasks created since the device's midnight. */
class TasksScreenTest {
    @Test
    fun todayKeepsOnlyTasksCreatedSinceMidnight() {
        val now = 1_800_000_000_000L
        val tasks =
            listOf(
                DuaTask("new", "new", DuaTaskState.Queued, createdAtMs = now - 1_000),
                DuaTask("old", "old", DuaTaskState.Queued, createdAtMs = now - 3 * 24 * 3_600_000L),
            )
        assertEquals(listOf("new"), tasks.createdToday(now).map { it.id })
    }

    @Test
    fun quickAddCreatesAWaitingTaskAndDoesNotStartIt() =
        runBlocking {
            var starts = 0
            val client =
                object : DuaTasksClient {
                    override suspend fun fetchAll(): List<DuaTask> = emptyList()

                    override suspend fun fetchOne(taskId: String): DuaTask = error("fetch")

                    override suspend fun create(
                        prompt: String,
                        requestId: String,
                    ): DuaTask = DuaTask(id = "new", title = prompt, state = DuaTaskState.Queued, createdAtMs = 1L)

                    override suspend fun start(taskId: String): DuaTask {
                        starts += 1
                        error("start")
                    }

                    override suspend fun cancel(taskId: String): DuaTask = error("cancel")
                }

            val task = createTaskWithoutStarting(client, "Write the notes")

            assertEquals("new", task.id)
            assertEquals(DuaTaskState.Queued, task.state)
            assertEquals(0, starts)
        }

    @Test
    fun tasksScreenQuickAddDoesNotCallStart() {
        val source = tasksEntriesSource()
        assertTrue("TasksEntries.kt was not found from ${System.getProperty("user.dir")}", source.isNotEmpty())
        val block = source.substringAfter("entry<DuaNavKey.Tasks>").substringBefore("entry<DuaNavKey.Search>")
        val create = block.substringAfter("onCreateTask").substringBefore("onAction")
        assertTrue(create.contains("createTaskWithoutStarting("))
        assertFalse(create.contains(".start("))
    }

    private fun tasksEntriesSource(): String {
        var dir = File(System.getProperty("user.dir"))
        repeat(5) {
            val candidates =
                listOf(
                    File(dir, "app/src/main/java/ai/duagenai/design/feature/tasks/navigation/TasksEntries.kt"),
                    File(dir, "src/main/java/ai/duagenai/design/feature/tasks/navigation/TasksEntries.kt"),
                )
            candidates.firstOrNull { it.isFile }?.let { return it.readText() }
            dir = dir.parentFile ?: return ""
        }
        return ""
    }
}
