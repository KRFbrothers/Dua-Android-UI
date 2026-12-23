package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.SavedMessage
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Messages scroll behind the chat's bars, are hidden there by a solid band, and come to rest clear of them. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class ChatTransparentBarsTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val draft = TextFieldState()
    private var state by mutableStateOf(ChatUiState(chatId = "dua-bars", chatTitle = "Dua AI", isOfficialAgent = true))
    private var canvas = Color.Unspecified

    private fun open(messages: List<SavedMessage>, dark: Boolean = false, streaming: Boolean = false) {
        state = state.copy(messages = messages, isStreaming = streaming)
        compose.setContent {
            DuaGenAITheme(darkTheme = dark) {
                canvas = MaterialTheme.colorScheme.background
                ChatScreen(
                    uiState = state,
                    draftState = draft,
                    snackbarHostState = SnackbarHostState(),
                )
            }
        }
        compose.waitForIdle()
    }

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

    private val longReply = (1..80).joinToString("\n") { "Line $it of a long reply that fills the whole card from edge to edge" }

    private fun modeChip() = compose.onNodeWithContentDescription("Agent mode").getUnclippedBoundsInRoot()

    /** The end of a reply swaps the typing row for the chips, so the row count does not change. */
    @Test
    fun theReplyChipsRestAboveTheComposer() {
        // The typing row shimmers without end, so the clock is stepped by hand while it shows.
        compose.mainClock.autoAdvance = false
        open(listOf(SavedMessage(SavedMessage.AGENT, longReply, "10:00", serverId = "m-1")), streaming = true)
        compose.mainClock.advanceTimeBy(1_000)
        compose.runOnIdle {
            state = state.copy(isStreaming = false, replySuggestions = listOf("Best street food", "Best time to visit", "Where to stay"))
        }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertTrue(tagged("chat_quick_replies").bottom <= modeChip().top)
    }

    /** The keyboard raises the composer the same way a longer draft does. */
    @Test
    fun theLastMessageStaysAboveAComposerThatGrows() {
        open((1..30).map { SavedMessage(SavedMessage.USER, "Message $it", "10:00") })
        val before = modeChip().top
        compose.runOnIdle { draft.edit { replace(0, length, "one\ntwo\nthree\nfour") } }
        compose.waitForIdle()
        assertTrue(modeChip().top < before)
        val last = compose.onNodeWithText("Message 30", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue(last.bottom <= modeChip().top)
    }

    @Test
    fun noTextReadsThroughTheBars() = assertBarsAreSolid(dark = false)

    @Test
    fun noTextReadsThroughTheBarsInDark() = assertBarsAreSolid(dark = true)

    private fun assertBarsAreSolid(dark: Boolean) {
        open(listOf(SavedMessage(SavedMessage.AGENT, longReply, "10:00", serverId = "m-1")), dark = dark)
        // At the end of the thread the reply runs behind the top bar, at the start behind the composer.
        val top = tagged("chat_top_bar")
        val besidePill = tagged("chat_name_pill").right + 12.dp
        assertCanvas(pixel(besidePill, (top.top + top.bottom) / 2))
        compose.onNodeWithTag("chat_list").performScrollToIndex(0)
        compose.waitForIdle()
        val chip = modeChip()
        assertNotEquals(canvas.toArgb(), pixel(300.dp, chip.top - 100.dp))
        assertCanvas(pixel(300.dp, (chip.top + chip.bottom) / 2))
    }

    /** Within a few steps, for the soft shadow of the buttons nearby. */
    private fun assertCanvas(actual: Int) {
        val wanted = canvas.toArgb()
        for (shift in listOf(0, 8, 16)) {
            assertEquals(((wanted shr shift) and 0xFF).toFloat(), ((actual shr shift) and 0xFF).toFloat(), 6f)
        }
    }

    private fun pixel(x: Dp, y: Dp): Int = compose.runOnIdle {
        val view = compose.activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0)
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        with(compose.density) { bitmap.getPixel(x.roundToPx(), y.roundToPx()) }
    }
}
