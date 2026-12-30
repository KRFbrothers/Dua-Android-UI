package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalGlassSource
import ai.duagenai.design.core.model.HomeTab
import ai.duagenai.design.core.model.SavedMessage
import ai.duagenai.design.core.ui.LocalMainChatChrome
import ai.duagenai.design.core.ui.MainChatChrome
import ai.duagenai.design.feature.home.ui.HomeBottomNav
import ai.duagenai.design.feature.home.ui.HomeDockFolded
import ai.duagenai.design.feature.home.ui.homeDockTag
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.WindowInsets
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.chrisbanes.haze.HazeState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/** Messages scroll behind the chat's bars, hidden by the top one and dimmed by the composer, and rest clear of them. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class ChatTransparentBarsTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val draft = TextFieldState()
    private var state by mutableStateOf(ChatUiState(chatId = "dua-bars", chatTitle = "Dua AI", isOfficialAgent = true))
    private val plainGlass = HazeState(initialBlurEnabled = false)
    private var canvas = Color.Unspecified
    private var chrome: MainChatChrome? = null

    private fun open(
        messages: List<SavedMessage>,
        dark: Boolean = false,
        streaming: Boolean = false,
    ) {
        state = state.copy(messages = messages, isStreaming = streaming)
        compose.setContent {
            DuaGenAITheme(darkTheme = dark) {
                canvas = MaterialTheme.colorScheme.background
                Chat()
            }
        }
        compose.waitForIdle()
    }

    /**
     * The chat with the glass's plain fill, as below Android 12. [strongestInk] draws on a software canvas, where
     * the blur has no hardware layer to run on; every place it measures lies outside the glass.
     */
    @Composable
    private fun Chat() {
        CompositionLocalProvider(LocalGlassSource provides plainGlass, LocalMainChatChrome provides chrome) {
            ChatScreen(uiState = state, draftState = draft, snackbarHostState = SnackbarHostState())
        }
    }

    /** The mode chip these tests measure from shows only while there is text. */
    private fun type(text: String) = draft.edit { replace(0, length, text) }

    private fun tagged(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true).getUnclippedBoundsInRoot()

    @Test
    fun theListReachesBehindBothBars() {
        open(listOf(SavedMessage(SavedMessage.USER, "Plan my trip", "10:00")))
        val root = compose.onRoot().getUnclippedBoundsInRoot()
        assertEquals(root.top.value, tagged("chat_list").top.value, 0.6f)
        assertEquals(root.bottom.value, tagged("chat_list").bottom.value, 0.6f)
    }

    @Test
    fun theFirstMessageRestsBelowTheTopBar() {
        open(listOf(SavedMessage(SavedMessage.USER, "Plan my trip", "10:00")))
        assertTrue(tagged("chat_user_pill").top >= tagged("chat_top_bar").bottom)
    }

    @Test
    fun theLastMessageRestsAboveTheComposer() {
        open((1..30).map { SavedMessage(SavedMessage.USER, "Message $it", "10:00") })
        val last = compose.onNodeWithText("Message 30", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue(last.bottom <= tagged("chat_bottom_bar").top)
    }

    private val longReply =
        (1..80).joinToString("\n") { "Line $it of a long reply that fills the whole card from edge to edge" }

    private fun modeChip() = compose.onNodeWithContentDescription("Agent mode").getUnclippedBoundsInRoot()

    /** On the main screen, reading older messages folds the dock into a circle beside the composer. */
    @Test
    fun theMainScreensDockFoldsWhileOlderMessagesAreRead() {
        chrome =
            MainChatChrome(
                onOpenDrawer = {},
                dock = { HomeBottomNav(selected = HomeTab.Dua, onSelect = {}) },
                foldedDock = { onOpen -> HomeDockFolded(onClick = onOpen) },
            )
        open((1..30).map { SavedMessage(SavedMessage.USER, "Message $it", "10:00") })
        val dock = compose.onNodeWithTag(homeDockTag(HomeTab.Space))
        val folded = compose.onNodeWithTag("home_dock_folded")
        dock.assertIsDisplayed()
        folded.assertDoesNotExist()
        val openBar = tagged("chat_bar_capsule")

        fun readOlder() {
            compose.onNodeWithTag("chat_list").performTouchInput {
                swipeDown(startY = height * 0.3f, endY = height * 0.7f)
            }
            compose.waitForIdle()
        }
        readOlder()
        dock.assertDoesNotExist()
        folded.assertIsDisplayed()
        val foldedBar = tagged("chat_bar_capsule")
        assertTrue("the composer moves down into the dock's place", foldedBar.top > openBar.top)
        assertTrue("the circle sits beside the composer", tagged("home_dock_folded").right <= foldedBar.left)

        // A tap brings the dock back and leaves the messages where they were.
        folded.performClick()
        compose.waitForIdle()
        dock.assertIsDisplayed()
        folded.assertDoesNotExist()
        compose.onNodeWithContentDescription("Scroll to bottom").assertIsDisplayed()

        // So does the end of the chat.
        readOlder()
        folded.assertIsDisplayed()
        compose.onNodeWithContentDescription("Scroll to bottom").performClick()
        compose.waitForIdle()
        dock.assertIsDisplayed()
        folded.assertDoesNotExist()
        val last = compose.onNodeWithText("Message 30", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue(last.bottom <= tagged("chat_bar_capsule").top)
    }

    /** A chat opened on top of the main screen has no dock, so nothing folds beside its composer. */
    @Test
    fun aPushedChatHasNoFoldedDock() {
        open((1..30).map { SavedMessage(SavedMessage.USER, "Message $it", "10:00") })
        compose.onNodeWithTag("chat_list").performTouchInput { swipeDown(startY = height * 0.3f, endY = height * 0.7f) }
        compose.waitForIdle()
        compose.onNodeWithTag("home_dock_folded").assertDoesNotExist()
    }

    /** The end of a reply swaps the typing row for the chips, so the row count does not change. */
    @Test
    fun theReplyChipsRestAboveTheComposer() {
        // The typing row shimmers without end, so the clock is stepped by hand while it shows.
        compose.mainClock.autoAdvance = false
        type("Plan")
        open(listOf(SavedMessage(SavedMessage.AGENT, longReply, "10:00", serverId = "m-1")), streaming = true)
        compose.mainClock.advanceTimeBy(1_000)
        compose.runOnIdle {
            state =
                state.copy(
                    isStreaming = false,
                    replySuggestions = listOf("Best street food", "Best time to visit", "Where to stay"),
                )
        }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertTrue(tagged("chat_quick_replies").bottom <= modeChip().top)
    }

    /** A new plan card comes into view from anywhere in the thread, and stays whole when its steps arrive. */
    @Test
    fun aNewPlanCardRestsAboveTheComposer() {
        type("Plan")
        open((1..30).map { SavedMessage(SavedMessage.USER, "Message $it", "10:00") })
        compose.onNodeWithTag("chat_list").performTouchInput { swipeDown(startY = height * 0.3f, endY = height * 0.7f) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Scroll to bottom").assertIsDisplayed()

        // The planning card spins without end, so the clock is stepped by hand while it shows.
        compose.mainClock.autoAdvance = false
        val plan =
            PlanCardUi(key = "k", taskId = null, title = "Trip", steps = emptyList(), phase = PlanCardPhase.Planning)
        compose.runOnIdle { state = state.copy(planCards = listOf(plan)) }
        // Each stop delivers the new state and lays the list out, as every frame does on a phone.
        repeat(20) {
            compose.waitForIdle()
            compose.mainClock.advanceTimeBy(100)
        }
        assertTrue(tagged("plan_card").bottom <= modeChip().top)

        compose.runOnIdle {
            state =
                state.copy(
                    planCards =
                        listOf(
                            plan
                                .copy(
                                    taskId = "t",
                                    steps = listOf("Research", "Check", "Write"),
                                    phase = PlanCardPhase.Ready,
                                ),
                        ),
                )
        }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        compose.onNodeWithTag("plan_card_start").assertIsDisplayed()
        assertTrue(tagged("plan_card").bottom <= modeChip().top)
    }

    /** The keyboard raises the composer the same way a longer draft does. */
    @Test
    fun theLastMessageStaysAboveAComposerThatGrows() {
        type("one")
        open((1..30).map { SavedMessage(SavedMessage.USER, "Message $it", "10:00") })
        val before = modeChip().top
        compose.runOnIdle { draft.edit { replace(0, length, "one\ntwo\nthree\nfour") } }
        compose.waitForIdle()
        assertTrue(modeChip().top < before)
        val last = compose.onNodeWithText("Message 30", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue(last.bottom <= modeChip().top)
    }

    @Test
    fun theLatestReplysActionsRestAboveTheComposer() {
        type("Plan")
        open(listOf(SavedMessage(SavedMessage.AGENT, longReply, "10:00", serverId = "m-1")))
        assertTrue(tagged("chat_feedback_copy").bottom <= modeChip().top)
    }

    /** Clearing the draft takes the chips' row with it: no empty gap, and the thread's end follows. */
    @Test
    fun anEmptyComposerIsOneCapsuleWithNoGapAboveIt() {
        open((1..30).map { SavedMessage(SavedMessage.USER, "Message $it", "10:00") })

        fun lastBottom() =
            compose.onNodeWithText("Message 30", useUnmergedTree = true).getUnclippedBoundsInRoot().bottom
        val barTop = tagged("chat_bottom_bar").top
        val end = lastBottom()
        assertTrue(tagged("chat_bar_capsule").top - barTop <= 8.dp)
        assertTrue(end <= barTop)

        compose.runOnIdle { type("Plan") }
        compose.waitForIdle()
        assertTrue(tagged("chat_bottom_bar").top < barTop)
        assertTrue(lastBottom() <= tagged("chat_bottom_bar").top)

        compose.runOnIdle { type("") }
        compose.waitForIdle()
        assertEquals(barTop.value, tagged("chat_bottom_bar").top.value, 0.6f)
        assertEquals(end.value, lastBottom().value, 0.6f)
    }

    /** With the keyboard open the capsule sits on it, and the last message still rests above the bar. */
    @Test
    fun theComposerSitsOnTheKeyboard() {
        state = state.copy(messages = (1..30).map { SavedMessage(SavedMessage.USER, "Message $it", "10:00") })
        val keyboard =
            WindowInsetsCompat
                .Builder()
                .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, KEYBOARD))
                .setVisible(WindowInsetsCompat.Type.ime(), true)
                .build()
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.WindowInsets(keyboard)) {
                DuaGenAITheme(darkTheme = false) {
                    Chat()
                }
            }
        }
        compose.waitForIdle()
        // The list fills the screen, so its bottom is the screen's. The override adds a second root.
        val gap = tagged("chat_list").bottom - tagged("chat_bar_capsule").bottom
        assertTrue("capsule is $gap from the bottom", gap >= KEYBOARD.dp && gap <= (KEYBOARD + 16).dp)
        val last = compose.onNodeWithText("Message 30", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue(last.bottom <= tagged("chat_bottom_bar").top)
    }

    /** Clear where the messages rest, strong behind the controls' text, and never a solid slab. */
    @Test
    fun theFadeIsSoftAndNeverSolid() {
        val alphas = CHAT_BAR_FADE.map { it.second }
        assertEquals(0f, alphas.first(), 0f)
        assertEquals(alphas.sorted(), alphas)
        assertTrue(CHAT_BAR_FADE.first { it.first == 0.5f }.second >= 0.8f)
        assertTrue(alphas.last() < 1f)
    }

    @Test
    fun textIsOnlySensedBehindTheBars() = assertTextIsDimmedBehindTheBars(dark = false)

    @Test
    fun textIsOnlySensedBehindTheBarsInDark() = assertTextIsDimmedBehindTheBars(dark = true)

    @Test
    fun noTextShowsBehindTheStatusBar() = assertNoTextBehindTheStatusBar(dark = false)

    @Test
    fun noTextShowsBehindTheStatusBarInDark() = assertNoTextBehindTheStatusBar(dark = true)

    /** The clock and battery sit on plain canvas, even with a long reply scrolled up behind them. */
    private fun assertNoTextBehindTheStatusBar(dark: Boolean) {
        state = state.copy(messages = listOf(SavedMessage(SavedMessage.AGENT, longReply, "10:00", serverId = "m-1")))
        // One pixel is one dp on this test's screen.
        val statusBar =
            WindowInsetsCompat
                .Builder()
                .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, STATUS_BAR, 0, 0))
                .build()
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.WindowInsets(statusBar)) {
                DuaGenAITheme(darkTheme = dark) {
                    canvas = MaterialTheme.colorScheme.background
                    Chat()
                }
            }
        }
        compose.waitForIdle()
        // The pill sits below the status bar, so the override reached the chat.
        assertTrue(tagged("chat_name_pill").top >= STATUS_BAR.dp)
        assertEquals(0, strongestInk(200.dp, (STATUS_BAR / 2).dp, reach = (STATUS_BAR / 2).dp))
        // The reply does run up there, and none of it shows beside the name either (owner decision 30 Dec 2026).
        assertTrue(tagged("chat_plain_reply").top < 0.dp)
        val pill = tagged("chat_name_pill")
        assertEquals(0, strongestInk(pill.right + 12.dp, (pill.top + pill.bottom) / 2, reach = 16.dp))
        // Just past the bar it reads as usual, so the fade is short.
        assertTrue(strongestInk(200.dp, tagged("chat_top_bar").bottom + 32.dp, reach = 16.dp) > DIMMED * 2)
    }

    @Test
    fun noTextShowsUnderTheComposer() = assertNoTextUnderTheComposer(dark = false)

    @Test
    fun noTextShowsUnderTheComposerInDark() = assertNoTextUnderTheComposer(dark = true)

    /** The strip between the composer and the screen's edge is plain canvas, though the reply runs on behind it. */
    private fun assertNoTextUnderTheComposer(dark: Boolean) {
        state = state.copy(messages = listOf(SavedMessage(SavedMessage.AGENT, longReply, "10:00", serverId = "m-1")))
        val navigationBar =
            WindowInsetsCompat
                .Builder()
                .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, NAVIGATION_BAR))
                .build()
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.WindowInsets(navigationBar)) {
                DuaGenAITheme(darkTheme = dark) {
                    canvas = MaterialTheme.colorScheme.background
                    Chat()
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("chat_list").performScrollToIndex(0)
        compose.waitForIdle()
        val edge = tagged("chat_list").bottom
        assertTrue(edge - tagged("chat_bar_capsule").bottom >= NAVIGATION_BAR.dp)
        assertTrue(tagged("chat_plain_reply").bottom > edge)
        assertEquals(0, strongestInk(60.dp, edge - (NAVIGATION_BAR / 4).dp, reach = (NAVIGATION_BAR / 4).dp))
    }

    private fun assertTextIsDimmedBehindTheBars(dark: Boolean) {
        type("Plan")
        open(listOf(SavedMessage(SavedMessage.AGENT, longReply, "10:00", serverId = "m-1")), dark = dark)
        // At the end of the thread the reply runs behind the top bar, at the start behind the composer.
        val bar = tagged("chat_top_bar")
        val middle = (bar.top + bar.bottom) / 2
        assertTrue(strongestInk(tagged("chat_name_pill").right + 12.dp, middle) <= DIMMED)
        compose.onNodeWithTag("chat_list").performScrollToIndex(0)
        compose.waitForIdle()
        val chip = modeChip()
        assertTrue(strongestInk(200.dp, chip.top - 100.dp, reach = 12.dp) > DIMMED * 2)
        assertTrue(strongestInk(300.dp, (chip.top + chip.bottom) / 2) <= DIMMED)
    }

    /** The furthest any colour channel is from the canvas, in a box 24dp wide and [reach] above and below [middle]. */
    private fun strongestInk(
        left: Dp,
        middle: Dp,
        reach: Dp = 6.dp,
    ): Int =
        compose.runOnIdle {
            val view = compose.activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0)
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            val wanted = canvas.toArgb()
            with(compose.density) {
                (left.roundToPx() until (left + 24.dp).roundToPx()).maxOf { x ->
                    ((middle - reach).roundToPx() until (middle + reach).roundToPx()).maxOf { y ->
                        val pixel = bitmap.getPixel(x, y)
                        listOf(0, 8, 16).maxOf { abs(((wanted shr it) and 0xFF) - ((pixel shr it) and 0xFF)) }
                    }
                }
            }
        }

    private companion object {
        /** Full ink is about 200 steps from the canvas; behind a bar's controls at most a quarter of that is left. */
        const val DIMMED = 50

        const val STATUS_BAR = 40
        const val NAVIGATION_BAR = 60
        const val KEYBOARD = 300
    }
}
