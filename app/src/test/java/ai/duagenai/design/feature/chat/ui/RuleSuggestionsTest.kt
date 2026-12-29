package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.model.DuaTaskState
import org.junit.Assert.assertEquals
import org.junit.Test

/** Rule-based suggestions for the empty Dua AI chat card: no model, only the owner's own data. */
class RuleSuggestionsTest {
    private fun task(
        id: String,
        state: DuaTaskState,
        at: Long,
        title: String = "Task $id",
    ) = DuaTask(id = id, title = title, state = state, createdAtMs = at)

    @Test
    fun failedThenWaitingThenTodayActionsNewestFirst() {
        val tasks =
            listOf(
                task("old-fail", DuaTaskState.Failed, at = 1),
                task("queued", DuaTaskState.Queued, at = 5),
                task("new-timeout", DuaTaskState.TimedOut, at = 9),
                task("done", DuaTaskState.Completed, at = 10),
                task("running", DuaTaskState.Running, at = 11),
            )
        val out = ruleSuggestions(tasks, todayActions = listOf("Call the bank"), max = 5)
        assertEquals(
            listOf(
                RuleSuggestion(RuleSuggestionKind.RetryTask, "Task new-timeout"),
                RuleSuggestion(RuleSuggestionKind.RetryTask, "Task old-fail"),
                RuleSuggestion(RuleSuggestionKind.StartTask, "Task queued"),
                RuleSuggestion(RuleSuggestionKind.TodayAction, "Call the bank"),
            ),
            out,
        )
    }

    @Test
    fun keepsAtMostThreeByDefault() {
        val tasks = (1..5).map { task("f$it", DuaTaskState.Failed, at = it.toLong()) }
        val out = ruleSuggestions(tasks, todayActions = listOf("Pay rent"))
        assertEquals(RULE_SUGGESTIONS_MAX, out.size)
        assertEquals(listOf("Task f5", "Task f4", "Task f3"), out.map { it.title })
    }

    @Test
    fun skipsBlankAndRepeatedTitlesAndTrimsThem() {
        val tasks =
            listOf(
                task("a", DuaTaskState.Failed, at = 3, title = "  Write report  "),
                task("b", DuaTaskState.Queued, at = 2, title = "write report"),
                task("c", DuaTaskState.Queued, at = 1, title = "   "),
            )
        val out = ruleSuggestions(tasks, todayActions = listOf("", "Write Report", "Book tickets"))
        assertEquals(
            listOf(
                RuleSuggestion(RuleSuggestionKind.RetryTask, "Write report"),
                RuleSuggestion(RuleSuggestionKind.TodayAction, "Book tickets"),
            ),
            out,
        )
    }

    @Test
    fun nothingToSuggestGivesAnEmptyList() {
        val tasks =
            listOf(
                task("done", DuaTaskState.Completed, at = 1),
                task("stopped", DuaTaskState.Stopped, at = 2),
                task("running", DuaTaskState.Running, at = 3),
            )
        assertEquals(emptyList<RuleSuggestion>(), ruleSuggestions(tasks, todayActions = emptyList()))
        assertEquals(emptyList<RuleSuggestion>(), ruleSuggestions(tasks, listOf("Pay rent"), max = 0))
    }
}
