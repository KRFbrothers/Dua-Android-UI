package ai.duagenai.design.feature.home.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.data.TaskAttention
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.TeamilyDarkPalette
import ai.duagenai.design.core.designsystem.TeamilyLightPalette
import ai.duagenai.design.core.model.ArtifactItem
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.model.DuaTaskState
import ai.duagenai.design.core.ui.hubTaskStatus
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The Everything Hub tells the truth: Back closes it, a failed read is not "nothing urgent", a failed task is not green. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class EverythingHubStatesTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @After
    fun clearTasks() = TaskAttention.clear()

    private fun string(id: Int) = compose.activity.getString(id)

    private fun openHub() {
        compose.waitForIdle()
        compose.onNodeWithTag("dua_home_top_pill").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithTag("everything_hub_overlay").assertExists()
    }

    @Test
    fun thePhonesBackClosesTheHubAndKeepsTheApp() {
        compose.setContent { DuaGenAITheme(darkTheme = false) { HomeScreen(mode = HomeMode.Dua) } }
        openHub()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        compose.onNodeWithTag("everything_hub_overlay").assertDoesNotExist()
        assertFalse(compose.activity.isFinishing)
    }

    @Test
    fun theOpenHubSurvivesRecreation() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent { DuaGenAITheme(darkTheme = false) { HomeScreen(mode = HomeMode.Dua) } }
        openHub()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("everything_hub_overlay").assertExists()
    }

    @Test
    fun onlyAFinishedReadSaysNothingUrgent() {
        var load by mutableStateOf(HubTasksLoad.Loading)
        var retries = 0
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(
                    mode = HomeMode.Dua,
                    hubTasks = emptyList(),
                    hubTasksLoad = load,
                    onRetryHubTasks = { retries++ },
                )
            }
        }
        openHub()
        val empty = string(R.string.everything_hub_important_empty)
        compose.onNodeWithTag("everything_hub_tasks_loading").assertExists()
        compose.onNodeWithText(empty).assertDoesNotExist()

        load = HubTasksLoad.Failed
        compose.waitForIdle()
        compose.onNodeWithTag("everything_hub_tasks_loading").assertDoesNotExist()
        compose.onNodeWithText(string(R.string.tasks_load_error)).assertExists()
        compose.onNodeWithText(empty).assertDoesNotExist()
        compose.onNodeWithContentDescription(string(R.string.everything_hub_tasks_retry_cd))
            .performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(1, retries)

        load = HubTasksLoad.Loaded
        compose.waitForIdle()
        compose.onNodeWithTag("everything_hub_tasks_error").assertDoesNotExist()
        compose.onNodeWithText(empty).assertExists()
    }

    @Test
    fun aFailedRefreshKeepsTheTasksAlreadyShown() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(
                    mode = HomeMode.Dua,
                    hubTasks = listOf(DuaTask(id = "q", title = "Plan the week", state = DuaTaskState.Queued, createdAtMs = 1)),
                    hubTasksLoad = HubTasksLoad.Failed,
                )
            }
        }
        openHub()
        compose.onNodeWithTag("everything_hub_tasks_error").assertExists()
        compose.onNodeWithText("Plan the week").assertExists()
    }

    @Test
    fun tasksCountAsReadOnlyAfterAnUpdate() {
        TaskAttention.clear()
        assertFalse(TaskAttention.loaded.value)
        TaskAttention.update(emptyList())
        assertTrue(TaskAttention.loaded.value)
        TaskAttention.clear()
        assertFalse(TaskAttention.loaded.value)
    }

    @Test
    fun theHubsSendButtonIsNamedSendOnceThereIsText() {
        val sent = mutableListOf<String>()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) { HomeScreen(mode = HomeMode.Dua, onSendDuaMessage = { sent += it }) }
        }
        openHub()
        val inHub = hasAnyAncestor(hasTestTag("everything_hub_overlay"))
        compose.onNode(hasContentDescription(string(R.string.voice_note_cd)) and inHub).assertExists()
        compose.onNode(hasSetTextAction() and inHub).performTextInput("What is left today?")
        compose.waitForIdle()
        compose.onNode(hasContentDescription(string(R.string.voice_note_cd)) and inHub).assertDoesNotExist()
        compose.onNode(hasContentDescription(string(R.string.chat_send_cd)) and inHub)
            .performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(listOf("What is left today?"), sent)
    }

    @Test
    fun failedAndTimedOutAreNeverGreenAndEveryPillIsReadable() {
        for (palette in listOf(TeamilyLightPalette, TeamilyDarkPalette)) {
            val running = hubTaskStatus(DuaTaskState.Running, palette)
            val failed = hubTaskStatus(DuaTaskState.Failed, palette)
            val timedOut = hubTaskStatus(DuaTaskState.TimedOut, palette)
            assertEquals(palette.dangerInk, failed.ink)
            assertEquals(palette.warning, timedOut.ink)
            for (bad in listOf(failed, timedOut)) {
                assertNotEquals(running.ink, bad.ink)
                assertNotEquals(running.fill, bad.fill)
                assertNotEquals(running.icon, bad.icon)
            }
            for (state in DuaTaskState.entries) {
                val status = hubTaskStatus(state, palette)
                assertTrue("$state: ${contrast(status.ink, status.fill)}", contrast(status.ink, status.fill) >= 4.5f)
            }
        }
    }

    private fun task(id: String, state: DuaTaskState, at: Long) =
        DuaTask(id = id, title = "Task $id", state = state, createdAtMs = at)

    private fun quantity(id: Int, n: Int) = compose.activity.resources.getQuantityString(id, n, n)

    @Test
    fun homeSaysHowManyTasksNeedTheOwnerAndOpensTheHub() {
        var needsYou by mutableStateOf(0)
        compose.setContent {
            DuaGenAITheme(darkTheme = false) { HomeScreen(mode = HomeMode.Dua, pulseNeedsYouCount = needsYou) }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("home_open_hub").assertTextEquals(string(R.string.everything_hub_open))
        needsYou = 2
        compose.waitForIdle()
        compose.onNodeWithTag("home_open_hub").assertTextEquals(quantity(R.plurals.dua_home_needs_you, 2))
        compose.onNodeWithTag("home_open_hub").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithTag("everything_hub_overlay").assertExists()
    }

    /** Important is the top three that need the owner; a running task and the rest are counted in All tasks. */
    @Test
    fun importantListsOnlyTheTopThreeThatNeedTheOwner() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(
                    mode = HomeMode.Dua,
                    hubTasks = listOf(
                        task("run", DuaTaskState.Running, 9),
                        task("q1", DuaTaskState.Queued, 1),
                        task("q2", DuaTaskState.Queued, 2),
                        task("q3", DuaTaskState.Queued, 3),
                        task("bad", DuaTaskState.Failed, 0),
                    ),
                )
            }
        }
        openHub()
        for (shown in listOf("bad", "q3", "q2")) compose.onNodeWithText("Task $shown").assertExists()
        for (hidden in listOf("q1", "run")) compose.onNodeWithText("Task $hidden").assertDoesNotExist()
        compose.onNodeWithText("· 4").assertExists()
        compose.onNodeWithText(quantity(R.plurals.everything_hub_open_count, 5)).assertExists()
    }

    @Test
    fun hubTapsOpenTheTappedItemAndSearchOpensSearch() {
        val opened = mutableListOf<String>()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(
                    mode = HomeMode.Dua,
                    hubTasks = listOf(task("f", DuaTaskState.Failed, 1)),
                    hubArtifacts = listOf(ArtifactItem(id = "a7", title = "Trip plan", type = "Doc", timestamp = "2 d ago", sizeBytes = 0L)),
                    onOpenTasks = { opened += "tasks" },
                    onSelectTab = { opened += "tab" },
                    onOpenTask = { opened += "task:${it.id}" },
                    onOpenArtifact = { opened += "artifact:$it" },
                    onOpenSearch = { opened += "search" },
                )
            }
        }
        openHub()
        compose.onNodeWithText("Task f").performSemanticsAction(SemanticsActions.OnClick)
        openHub()
        compose.onNodeWithText("Trip plan").performSemanticsAction(SemanticsActions.OnClick)
        openHub()
        compose.onNodeWithContentDescription(string(R.string.everything_hub_search_cd))
            .performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(listOf("task:f", "artifact:a7", "search"), opened)
        compose.onNodeWithTag("everything_hub_overlay").assertDoesNotExist()
    }

    @Test
    fun theImportantHeaderSaysWhetherItIsExpanded() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(mode = HomeMode.Dua, hubTasks = listOf(task("f", DuaTaskState.Failed, 1)))
            }
        }
        openHub()
        val header = compose.onNodeWithTag("everything_hub_important_header")
        header.assert(hasStateDescription(string(R.string.home_section_expanded)))
        compose.onNodeWithText("Task f").assertExists()
        header.performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        header.assert(hasStateDescription(string(R.string.home_section_collapsed)))
        compose.onNodeWithText("Task f").assertDoesNotExist()
    }

    /** The composer's capsule starts where the dock does (ChatBar insets its capsule 8dp). */
    @Test
    fun theComposerLinesUpWithTheDock() {
        compose.setContent { DuaGenAITheme(darkTheme = false) { HomeScreen(mode = HomeMode.Dua) } }
        compose.waitForIdle()
        val capsuleLeft = compose.onNodeWithTag("dua_home_composer").getUnclippedBoundsInRoot().left + 8.dp
        // The first tab sits 6dp inside the dock's capsule.
        val dockLeft = compose.onNodeWithTag(homeDockTag(HomeTab.Dua)).getUnclippedBoundsInRoot().left - 6.dp
        assertEquals(dockLeft.value, capsuleLeft.value, 0.5f)
    }

    @Test
    fun theKeyboardsSendKeySendsTheHubsText() {
        val sent = mutableListOf<String>()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) { HomeScreen(mode = HomeMode.Dua, onSendDuaMessage = { sent += it }) }
        }
        openHub()
        val field = compose.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag("everything_hub_overlay")))
        field.performTextInput("What is left today?")
        field.performImeAction()
        compose.waitForIdle()
        assertEquals(listOf("What is left today?"), sent)
    }

    /** A short hub scrolls less than the full fold distance; its header must still finish folding. */
    @Test
    fun theHeaderFoldsFullyWhenTheHubIsShort() {
        assertEquals(78, hubCollapseRange(collapsePx = 110, maxScroll = 78))
        assertEquals(110, hubCollapseRange(collapsePx = 110, maxScroll = 900))
        assertEquals(0, hubCollapseRange(collapsePx = 110, maxScroll = 0))
    }

    @Test
    fun aStoppedScrollSettlesAtTheNearerEnd() {
        assertEquals(0, hubSettleTarget(scroll = 30, range = 110))
        assertEquals(110, hubSettleTarget(scroll = 78, range = 110))
        listOf(0, 110, 400).forEach { assertEquals(null, hubSettleTarget(scroll = it, range = 110)) }
        assertEquals(null, hubSettleTarget(scroll = 0, range = 0))
    }

    @Test
    fun theHubHeaderNeverRestsHalfFolded() {
        // An empty hub fits this 891dp screen and cannot scroll, so this one is full.
        val tasks = (1..3).map { task("f$it", DuaTaskState.Failed, it.toLong()) } +
            (4..6).map { task("d$it", DuaTaskState.Completed, it.toLong()) }
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(
                    mode = HomeMode.Dua,
                    hubTasks = tasks,
                    hubArtifacts = listOf(ArtifactItem(id = "a7", title = "Trip plan", type = "Doc", timestamp = "2 d ago", sizeBytes = 0L)),
                )
            }
        }
        openHub()
        val hub = compose.onNodeWithTag("everything_hub_scroll")
        fun axis() = hub.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
        val fold = with(compose.density) { 110.dp.roundToPx() }
        val range = hubCollapseRange(fold, axis().maxValue().toInt())
        assertTrue("the hub must scroll for this test", range > 4)

        hub.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, range * 0.75f) }
        compose.waitForIdle()
        assertEquals(range.toFloat(), axis().value(), 1f)

        hub.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, -range * 0.75f) }
        compose.waitForIdle()
        assertEquals(0f, axis().value(), 1f)
    }

    private fun contrast(a: Color, b: Color): Float {
        val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
        return (light + 0.05f) / (dark + 0.05f)
    }
}
