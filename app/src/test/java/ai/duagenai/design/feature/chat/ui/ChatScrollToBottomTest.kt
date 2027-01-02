package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.SavedMessage
import androidx.activity.ComponentActivity
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Unit tests for the pixel-accurate scroll-to-bottom visibility calculation. */
class ChatScrollToBottomCalculationTest {
    private val thresholdPx = 360

    @Test
    fun emptyListHidesButton() {
        assertFalse(
            shouldShowScrollToBottom(
                totalItemsCount = 0,
                lastVisibleItemIndex = null,
                lastVisibleItemEndOffset = 0,
                visibleEndOffset = 800,
                canScrollForward = false,
                thresholdPx = thresholdPx,
            ),
        )
    }

    @Test
    fun noVisibleItemsHidesButton() {
        assertFalse(
            shouldShowScrollToBottom(
                totalItemsCount = 5,
                lastVisibleItemIndex = null,
                lastVisibleItemEndOffset = 0,
                visibleEndOffset = 800,
                canScrollForward = true,
                thresholdPx = thresholdPx,
            ),
        )
    }

    @Test
    fun shortListFittingInViewportHidesButton() {
        assertFalse(
            shouldShowScrollToBottom(
                totalItemsCount = 2,
                lastVisibleItemIndex = 1,
                lastVisibleItemEndOffset = 420,
                visibleEndOffset = 800,
                canScrollForward = false,
                thresholdPx = thresholdPx,
            ),
        )
    }

    @Test
    fun atBottomStateHidesButton() {
        assertFalse(
            shouldShowScrollToBottom(
                totalItemsCount = 10,
                lastVisibleItemIndex = 9,
                lastVisibleItemEndOffset = 800,
                visibleEndOffset = 800,
                canScrollForward = false,
                thresholdPx = thresholdPx,
            ),
        )
    }

    @Test
    fun slightlyScrolledUpBelowThresholdHidesButton() {
        assertFalse(
            shouldShowScrollToBottom(
                totalItemsCount = 2,
                lastVisibleItemIndex = 1,
                lastVisibleItemEndOffset = 800 + thresholdPx - 1,
                visibleEndOffset = 800,
                canScrollForward = true,
                thresholdPx = thresholdPx,
            ),
        )
    }

    @Test
    fun exactThresholdBoundaryShowsButton() {
        assertTrue(
            shouldShowScrollToBottom(
                totalItemsCount = 2,
                lastVisibleItemIndex = 1,
                lastVisibleItemEndOffset = 800 + thresholdPx,
                visibleEndOffset = 800,
                canScrollForward = true,
                thresholdPx = thresholdPx,
            ),
        )
    }

    @Test
    fun longSingleAssistantTurnScrolledPartwayUpShowsButton() {
        // Single item (or 2 items) where the last item is 2400px tall and still visible,
        // scrolled up 900px from the bottom.
        assertTrue(
            shouldShowScrollToBottom(
                totalItemsCount = 1,
                lastVisibleItemIndex = 0,
                lastVisibleItemEndOffset = 1700,
                visibleEndOffset = 800,
                canScrollForward = true,
                thresholdPx = thresholdPx,
            ),
        )
        assertTrue(
            shouldShowScrollToBottom(
                totalItemsCount = 2,
                lastVisibleItemIndex = 1,
                lastVisibleItemEndOffset = 1700,
                visibleEndOffset = 800,
                canScrollForward = true,
                thresholdPx = thresholdPx,
            ),
        )
    }

    @Test
    fun offScreenTrailingItemShowsButton() {
        assertTrue(
            shouldShowScrollToBottom(
                totalItemsCount = 2,
                lastVisibleItemIndex = 0,
                lastVisibleItemEndOffset = 650,
                visibleEndOffset = 800,
                canScrollForward = true,
                thresholdPx = thresholdPx,
            ),
        )
    }

    @Test
    fun cannotScrollForwardAlwaysHidesButton() {
        assertFalse(
            shouldShowScrollToBottom(
                totalItemsCount = 2,
                lastVisibleItemIndex = 1,
                lastVisibleItemEndOffset = 1700,
                visibleEndOffset = 800,
                canScrollForward = false,
                thresholdPx = thresholdPx,
            ),
        )
    }

    @Test
    fun nonPositiveThresholdClampsToAtLeastOnePixel() {
        assertFalse(
            shouldShowScrollToBottom(
                totalItemsCount = 1,
                lastVisibleItemIndex = 0,
                lastVisibleItemEndOffset = 800,
                visibleEndOffset = 800,
                canScrollForward = true,
                thresholdPx = 0,
            ),
        )
        assertTrue(
            shouldShowScrollToBottom(
                totalItemsCount = 1,
                lastVisibleItemIndex = 0,
                lastVisibleItemEndOffset = 801,
                visibleEndOffset = 800,
                canScrollForward = true,
                thresholdPx = 0,
            ),
        )
    }
}

/** Compose UI verification that [ChatScreen] shows and hides the scroll-to-bottom button accurately. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class ChatScrollToBottomUiTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun scrollButton() =
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.chat_scroll_bottom_cd))

    @Test
    fun emptyAndShortChatsHideScrollToBottomButton() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ChatScreen(
                    uiState =
                        ChatUiState(
                            chatId = "dua-short",
                            chatTitle = "Dua AI",
                            messages =
                                listOf(
                                    SavedMessage(SavedMessage.USER, "Hello", "10:00"),
                                    SavedMessage(SavedMessage.AGENT, "Hi there!", "10:01"),
                                ),
                            isOfficialAgent = true,
                        ),
                    draftState = TextFieldState(),
                    snackbarHostState = SnackbarHostState(),
                )
            }
        }
        compose.waitForIdle()
        scrollButton().assertDoesNotExist()
    }

    @Test
    fun longSingleAssistantTurnShowsButtonWhenScrolledUpAndHidesAfterTap() {
        val longReply =
            (1..80).joinToString("\n\n") { idx ->
                "Section $idx: Detailed explanation paragraph with enough content to span multiple lines in the chat view."
            }
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ChatScreen(
                    uiState =
                        ChatUiState(
                            chatId = "dua-long-turn",
                            chatTitle = "Dua AI",
                            messages =
                                listOf(
                                    SavedMessage(SavedMessage.USER, "Explain everything in detail.", "10:00"),
                                    SavedMessage(SavedMessage.AGENT, longReply, "10:01"),
                                ),
                            isOfficialAgent = true,
                        ),
                    draftState = TextFieldState(),
                    snackbarHostState = SnackbarHostState(),
                )
            }
        }
        compose.waitForIdle()
        // Initial launch auto-scrolls to the bottom; button must stay hidden.
        scrollButton().assertDoesNotExist()

        // Swipe down (scroll up) inside the single long assistant turn.
        compose.onNodeWithTag("chat_list").performTouchInput {
            swipeDown(startY = top + 120f, endY = bottom - 120f)
        }
        compose.waitForIdle()
        scrollButton().assertIsDisplayed()

        // Tapping the button jumps back to the bottom and hides it again.
        scrollButton().performClick()
        compose.waitForIdle()
        scrollButton().assertDoesNotExist()
    }

    @Test
    fun aSavedChatOpensOnItsNewestMessageWithoutShowingTheOldestFirst() {
        val loading =
            ChatUiState(
                chatId = "dua-saved",
                chatTitle = "Dua AI",
                isLoadingHistory = true,
                isOfficialAgent = true,
            )
        var uiState by mutableStateOf(loading)
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ChatScreen(
                    uiState = uiState,
                    draftState = TextFieldState(),
                    snackbarHostState = SnackbarHostState(),
                )
            }
        }
        compose.waitForIdle()

        // The messages arrive, and the clock stops at the first frame that draws any of them: a scroll has had no
        // time to run, so what is on the screen then is what the owner sees first.
        compose.mainClock.autoAdvance = false
        compose.runOnUiThread {
            uiState =
                loading.copy(
                    isLoadingHistory = false,
                    messages =
                        (1..60).map { n ->
                            SavedMessage(
                                if (n % 2 == 1) SavedMessage.USER else SavedMessage.AGENT,
                                "Message number $n",
                                "10:00",
                            )
                        },
                )
        }
        var firstSeen = messagesOnScreen()
        var frames = 0
        while (firstSeen.isEmpty() && frames < 30) {
            compose.mainClock.advanceTimeByFrame()
            firstSeen = messagesOnScreen()
            frames++
        }

        assertTrue("No message was drawn in $frames frames", firstSeen.isNotEmpty())
        assertFalse("The oldest message came first: $firstSeen", "Message number 1" in firstSeen)
        assertTrue("The newest message is missing: $firstSeen", "Message number 60" in firstSeen)
    }

    /** The texts of the messages with any part inside the window; the list also keeps some composed outside it. */
    private fun messagesOnScreen(): List<String> =
        compose
            .onAllNodes(hasText("Message number", substring = true), useUnmergedTree = true)
            .fetchSemanticsNodes()
            .filter { it.boundsInRoot.height > 0f }
            .flatMap { node -> node.config[SemanticsProperties.Text].map { it.text } }
}
