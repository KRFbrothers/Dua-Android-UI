package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.ui.ChatBlock
import ai.duagenai.design.core.ui.ChatMarkdown
import ai.duagenai.design.core.ui.parseChatBlocks
import ai.duagenai.design.core.ui.tableColumnWidths
import ai.duagenai.design.core.ui.withoutRulesAboveHeadings
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** How a reply looks: its headings, the room above them, and its tables. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ChatReplyLookTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun show(raw: String) =
        compose.setContent { DuaGenAITheme(darkTheme = false) { ChatMarkdown(raw, Modifier.width(350.dp)) } }

    private fun bounds(text: String) = compose.onNodeWithText(text).getUnclippedBoundsInRoot()

    @Test
    fun aBigHeadingIsTallerThanASmallOneAndHasMoreRoomAbove() {
        show("Intro\n\n## Big\nOne\n\n### Small\nTwo")
        assertTrue(bounds("Big").height > bounds("Small").height)
        val big = (bounds("Big").top - bounds("Intro").bottom).value
        val small = (bounds("Small").top - bounds("One").bottom).value
        assertTrue("big $big, small $small", big > small && small > (bounds("Two").top - bounds("Small").bottom).value)
    }

    @Test
    fun onlyARuleRightAboveAHeadingIsLeftOut() {
        val blocks = withoutRulesAboveHeadings(parseChatBlocks("One\n\n---\n\n## Head\nTwo\n\n---\n\nThree"))
        assertEquals(1, blocks.count { it == ChatBlock.Rule })
        assertEquals(1, blocks.indexOfFirst { it is ChatBlock.Heading })
    }

    @Test
    fun aSmallTableFitsTheReply() {
        show("| Din | Place | Best |\n|---|---|---|\n| 1 | North Goa | Chapora fort |\n| 2 | Panjim | Old streets |")
        val table = compose.onNodeWithTag("chat_table").assertIsDisplayed().getUnclippedBoundsInRoot()
        listOf("Best", "Chapora fort", "Old streets").forEach { assertTrue(it, bounds(it).right <= table.right) }
    }

    @Test
    fun aWideTableScrollsToItsLastColumn() {
        val head = (1..8).joinToString(" | ", "| ", " |") { "Column number $it" }
        show("$head\n${"|---".repeat(8)}|\n$head".replaceAfterLast("\n", head.replace("Column", "Cell")))
        compose.onNodeWithText("Cell number 8").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun columnsShareTheRoomThenWrapThenScroll() {
        assertEquals(listOf(100, 200), tableColumnWidths(listOf(50, 100), room = 300, least = 90))
        assertEquals(listOf(40, 260), tableColumnWidths(listOf(40, 900), room = 300, least = 90))
        assertEquals(listOf(180, 180, 180, 180), tableColumnWidths(List(4) { 900 }, room = 300, least = 90))
    }
}
