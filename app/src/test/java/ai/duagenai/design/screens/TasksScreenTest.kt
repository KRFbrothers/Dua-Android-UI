package ai.duagenai.design.screens

import org.junit.Assert.assertEquals
import org.junit.Test

/** The Today filter keeps only tasks created since the device's midnight. */
class TasksScreenTest {
    @Test
    fun todayKeepsOnlyTasksCreatedSinceMidnight() {
        val now = 1_800_000_000_000L
        val tasks = listOf(
            DuaTask("new", "new", DuaTaskState.Queued, createdAtMs = now - 1_000),
            DuaTask("old", "old", DuaTaskState.Queued, createdAtMs = now - 3 * 24 * 3_600_000L),
        )
        assertEquals(listOf("new"), tasks.createdToday(now).map { it.id })
    }
}
