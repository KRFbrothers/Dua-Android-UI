package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.readingModeMetrics
import ai.duagenai.design.core.model.ReadingMode
import ai.duagenai.design.core.model.SavedMessage
import ai.duagenai.design.core.network.LocalIsOnline
import ai.duagenai.design.core.ui.LocalMainChatChrome
import ai.duagenai.design.core.ui.MainChatChrome
import androidx.activity.ComponentActivity
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.util.TimeZone

/** The main chat, "Today first" (owner decision 29 Dec 2026): today's work, plain replies and one error per failure. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class MainChatHomeTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val now = System.currentTimeMillis()
    private val yesterday = now - DAY_MS
    private val question = SavedMessage(SavedMessage.USER, "How is the launch?", "10:00", sentAtMs = yesterday)
    private val answer =
        SavedMessage(SavedMessage.AGENT, "It is on track.", "10:01", serverId = "m-1", sentAtMs = yesterday)
    private val work =
        listOf(
            RuleSuggestion(RuleSuggestionKind.RetryTask, "Write report"),
            RuleSuggestion(RuleSuggestionKind.TodayAction, "Pay rent"),
        )

    private var state by mutableStateOf(ChatUiState(chatId = "dua-main", chatTitle = "Everything"))
    private val sent = mutableListOf<String>()
    private var online by mutableStateOf(true)
    private var openedTasks = 0
    private var retriedWork = 0

    private fun open(
        messages: List<SavedMessage> = emptyList(),
        work: List<RuleSuggestion> = emptyList(),
        workFailed: Boolean = false,
        main: Boolean = true,
    ) {
        state = state.copy(messages = messages)
        val chrome =
            MainChatChrome(
                onOpenDrawer = {},
                dock = {},
                foldedDock = {},
                workFailed = workFailed,
                onRetryWork = { retriedWork++ },
            )
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                CompositionLocalProvider(
                    LocalMainChatChrome provides chrome.takeIf { main },
                    LocalIsOnline provides online,
                ) {
                    ChatScreen(
                        uiState = state,
                        draftState = TextFieldState(),
                        snackbarHostState = SnackbarHostState(),
                        ruleSuggestions = work,
                        onQuickReply = { sent += it },
                        onOpenTasks = { openedTasks++ },
                    )
                }
            }
        }
        compose.waitForIdle()
    }

    private fun top(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true).getUnclippedBoundsInRoot().top

    private fun textTop(text: String) =
        compose.onNodeWithText(text, useUnmergedTree = true).getUnclippedBoundsInRoot().top

    private fun count(tag: String) = compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().size

    @Test
    fun todaysWorkRestsBelowYesterdaysChatAndSendsItsPrompt() {
        open(listOf(question, answer), work)
        compose.onNodeWithText("Dua Workspace").assertIsDisplayed()
        compose.onNodeWithText("2 things for today", useUnmergedTree = true).assertIsDisplayed()
        assertTrue(textTop("Yesterday") < textTop("It is on track."))
        assertTrue(textTop("It is on track.") < textTop("Today"))
        assertTrue(textTop("Today") < top("today_work"))
        // Yesterday's reply is an older one now, so it has no action row.
        assertEquals(0, count("chat_feedback_copy"))

        compose.onNodeWithContentDescription("Retry: Write report").performClick()
        assertEquals(listOf("My task \"Write report\" did not finish. Help me find out why and try it again."), sent)
        compose.onNodeWithTag("today_work_all_tasks").performClick()
        assertEquals(1, openedTasks)
    }

    @Test
    fun todaysMessagesGoOnBelowTheCard() {
        val today = SavedMessage(SavedMessage.USER, "Help with the report", "09:00", sentAtMs = now)
        open(listOf(question, answer, today), work)
        assertTrue(textTop("Today") < top("today_work"))
        assertTrue(top("today_work") < textTop("Help with the report"))
        assertEquals(1, count("today_work"))
    }

    @Test
    fun theCardWaitsWhileDuaWrites() {
        state = state.copy(isStreaming = true)
        // The composer's progress line runs without end, so the clock stands still.
        compose.mainClock.autoAdvance = false
        open(listOf(question.copy(sentAtMs = now)), work)
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithTag("today_work_action_0").assertIsNotEnabled()
    }

    @Test
    fun aRepliesTextIsPlainAndAPressAndHoldOpensTheMenuOfAnOlderOne() {
        open(listOf(question, answer), work)
        assertEquals(0, count("chat_message_more"))
        assertEquals(0, count("chat_user_message_more"))
        compose.onNodeWithText("It is on track.", useUnmergedTree = true).performTouchInput { longClick() }
        compose.waitForIdle()
        compose.onNodeWithText("Forward", useUnmergedTree = true).assertExists()
    }

    @Test
    fun theLatestReplyKeepsItsActions() {
        open(listOf(question, answer))
        assertEquals(0, count("today_work"))
        assertEquals(1, count("chat_feedback_copy"))
        assertEquals(1, count("chat_message_more"))
    }

    @Test
    fun aFailedSendIsSaidOnceOnTheMessage() {
        state = state.copy(errorMessage = "Something went wrong with this reply. Tap Retry.", failedPrompt = "Hi")
        open(listOf(question))
        assertEquals(1, count("chat_retry_failed"))
        assertEquals(0, count("chat_error_banner"))
    }

    /** Offline the message says why it waits; once the internet is back the same line offers the retry again. */
    @Test
    fun aFailedSendWithNoInternetSaysSoUntilTheInternetIsBack() {
        val offline = "No internet. Your message hasn't been sent."
        online = false
        state = state.copy(errorMessage = "Something went wrong with this reply. Tap Retry.", failedPrompt = "Hi")
        open(listOf(question))
        compose.onNodeWithText("How is the launch?", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText(offline, useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Not sent · Tap to retry", useUnmergedTree = true).assertDoesNotExist()

        online = true
        compose.waitForIdle()
        compose.onNodeWithText(offline, useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithText("Not sent · Tap to retry", useUnmergedTree = true).assertIsDisplayed()
    }

    /** The message went, so nothing is marked "Not sent"; the line under the half reply says what happened. */
    @Test
    fun aReplyThatStoppedHalfwayHasItsOwnLine() {
        state = state.copy(errorMessage = "The reply stopped before it finished. Please try again.")
        open(listOf(question, answer))
        assertEquals(0, count("chat_retry_failed"))
        assertEquals(1, count("chat_error_banner"))
    }

    @Test
    fun workThatCouldNotLoadSaysSoAndRetries() {
        open(listOf(question, answer), workFailed = true)
        compose.onNodeWithText("Today's work could not load.").assertIsDisplayed()
        compose.onNodeWithContentDescription("Retry loading today's work").performClick()
        assertEquals(1, retriedWork)
    }

    @Test
    fun anEmptyMainChatOffersFourStartersOrTodaysWork() {
        open()
        compose.onNodeWithTag("chat_starter_0").performClick()
        assertEquals(listOf("Summarize my priorities and suggest next steps."), sent)
        compose.onNodeWithTag("chat_starter_3").assertIsDisplayed()
    }

    @Test
    fun aFirstChatWithWorkOpensOnTheCard() {
        open(work = work)
        compose.onNodeWithTag("today_work").assertIsDisplayed()
        assertEquals(0, count("chat_starters"))
    }

    /** Owner decision 30 Dec 2026: only today's work, the menu and the dock belong to the main chat alone. */
    @Test
    fun aChatOnTopOfTheMainScreenLooksTheSameWithoutTodaysWork() {
        open(listOf(question, answer), work, main = false)
        assertEquals(1, count("chat_plain_reply"))
        assertEquals(0, count("today_work"))
        assertEquals(1, count("chat_day_heading"))
        assertEquals(0, count("chat_user_message_more"))
        // The chat's name, in the top bar only.
        assertEquals(1, compose.onAllNodesWithText("Everything", useUnmergedTree = true).fetchSemanticsNodes().size)
    }

    @Test
    fun aChatThatIsAllFromTodayHasNoDayHeading() {
        open(listOf(question.copy(sentAtMs = now), answer.copy(sentAtMs = now)), main = false)
        assertEquals(0, count("chat_day_heading"))
    }

    @Test
    fun aFailedSendInAChatOnTopIsSaidOnceToo() {
        state = state.copy(errorMessage = "Something went wrong with this reply. Tap Retry.", failedPrompt = "Hi")
        open(listOf(question), main = false)
        assertEquals(1, count("chat_retry_failed"))
        assertEquals(0, count("chat_error_banner"))
    }

    /** As on the final boards: 16sp text on 24sp lines, in the owner's message and in the reply. */
    @Test
    fun messageTextIsSixteenOnTwentyFour() {
        open(listOf(question, answer))
        for (text in listOf("How is the launch?", "It is on track.")) {
            val layouts = mutableListOf<TextLayoutResult>()
            compose
                .onNodeWithText(text, useUnmergedTree = true)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            val style = layouts.single().layoutInput.style
            assertEquals(text, 16.sp, style.fontSize)
            assertEquals(text, 24.sp, style.lineHeight)
        }
    }

    /** As on the final boards; Compact stays tighter, and Calm never tighter than Balanced. */
    @Test
    fun messagesAreSixteenApart() {
        lateinit var gaps: Map<ReadingMode, Dp>
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                gaps = ReadingMode.entries.associateWith { readingModeMetrics(it).messageGap }
            }
        }
        compose.waitForIdle()
        assertEquals(16.dp, gaps.getValue(ReadingMode.Balanced))
        assertTrue(gaps.getValue(ReadingMode.Compact) < gaps.getValue(ReadingMode.Balanced))
        assertTrue(gaps.getValue(ReadingMode.Calm) >= gaps.getValue(ReadingMode.Balanced))
    }

    @Test
    fun daysAreNamedAsSeenInTheOwnersZone() {
        val india = TimeZone.getTimeZone("Asia/Kolkata")
        // Tuesday 29 Dec 2026, 21:53 in India.
        val at = 1_798_561_380_000L
        val hour = 3_600_000L
        assertEquals(ChatDay.Today, chatDay(at - 21 * hour, at, india))
        assertEquals(ChatDay.Yesterday, chatDay(at - 22 * hour, at, india))
        assertEquals(ChatDay.Named("Sunday"), chatDay(at - 2 * DAY_MS, at, india))
        assertEquals(ChatDay.Named("22 December"), chatDay(at - 7 * DAY_MS, at, india))
        assertEquals(ChatDay.Named("29 December 2025"), chatDay(at - 365 * DAY_MS, at, india))
        // A phone whose clock runs behind.
        assertEquals(ChatDay.Today, chatDay(at + hour, at, india))
    }

    @Test
    fun aMessageWithNoTimeStaysInTheDayBeforeIt() {
        val unknown = SavedMessage(SavedMessage.USER, "Hi", "")
        val messages = listOf(unknown, question, unknown.copy(localId = "b"), question.copy(sentAtMs = now))
        assertEquals(mapOf(1 to ChatDay.Yesterday, 3 to ChatDay.Today), chatDayStarts(messages, now))
        assertEquals(emptyMap<Int, ChatDay>(), chatDayStarts(listOf(unknown), now))
    }

    private companion object {
        const val DAY_MS = 86_400_000L
    }
}
