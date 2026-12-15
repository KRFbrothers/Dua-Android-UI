package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.ui.UrlLauncher
import ai.duagenai.design.core.ui.UrlOpener
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performFirstLinkClick
import androidx.compose.ui.text.LinkAnnotation
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import ai.duagenai.design.core.common.formatChatMarkdown

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class ChatMarkdownTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun links(raw: String): List<String> {
        val styled = formatChatMarkdown(raw) {}
        return styled.getLinkAnnotations(0, styled.length).map { (it.item as LinkAnnotation.Clickable).tag }
    }

    @Test
    fun `plain text stays one untouched block`() {
        val raw = "\nHello\n\n* a | b\n1. c\n#notaheading\n"
        assertEquals(listOf(ChatBlock.Text(raw)), parseChatBlocks(raw))
    }

    @Test
    fun `headings code tables and rules become blocks in order`() {
        val raw = "## Title ##\nIntro\n```kotlin\n# not a heading\n| a | b |\n|---|---|\n```\n" +
            "| K | V |\n|:--|--:|\n| x \\| y | `1` |\n| short |\n\n---\nEnd"
        assertEquals(
            listOf(
                ChatBlock.Heading(2, "Title"),
                ChatBlock.Text("Intro"),
                ChatBlock.Code("# not a heading\n| a | b |\n|---|---|"),
                ChatBlock.Table(listOf("K", "V"), listOf(listOf("x | y", "`1`"), listOf("short", ""))),
                ChatBlock.Rule,
                ChatBlock.Text("End"),
            ),
            parseChatBlocks(raw),
        )
    }

    @Test
    fun `every streamed prefix parses and a table waits for its divider`() {
        val raw = "# T\n| a | b |\n|---|---|\n| 1 | 2 |\n```js\ncode\n```\n[x](https://a.b/c) **bold"
        for (end in 0..raw.length) {
            parseChatBlocks(raw.take(end)).forEach { if (it is ChatBlock.Text) formatChatMarkdown(it.raw) {} }
        }
        assertEquals(listOf(ChatBlock.Text("| a | b |")), parseChatBlocks("| a | b |"))
        assertEquals(listOf(ChatBlock.Code("half")), parseChatBlocks("```\nhalf"))
    }

    @Test
    fun `only https links are tappable`() {
        assertEquals(listOf("https://a.b/c_(d)"), links("[x](https://a.b/c_(d))"))
        assertEquals(listOf("https://a.b/c"), links("(see https://a.b/c)."))
        assertEquals(listOf("https://a.b"), links("**[x](https://a.b)**"))
        listOf("http://a.b", "javascript:alert(1)", "intent://x", "file:///x").forEach {
            assertTrue(it, links("[x]($it)").isEmpty())
            assertEquals("[x]($it)", formatChatMarkdown("[x]($it)") {}.text)
        }
        assertTrue("no links without a handler", formatChatMarkdown("https://a.b").getLinkAnnotations(0, 11).isEmpty())
    }

    @Test
    fun `blocks are drawn and a link reaches the opener`() {
        val opened = mutableListOf<String>()
        compose.setContent {
            DuaGenAITheme(darkTheme = true) {
                ChatMarkdown(
                    raw = "# Head\n| K | V |\n|---|---|\n| one | two |\n```\nval x = 1\n```\n[Open](https://a.b/c)",
                    urlOpener = UrlOpener(UrlLauncher { opened += it }),
                )
            }
        }
        compose.onNodeWithText("Head").assertIsDisplayed()
        compose.onNodeWithTag("chat_table").assertIsDisplayed()
        compose.onNodeWithText("one").assertIsDisplayed()
        compose.onNodeWithText("val x = 1").assertIsDisplayed()
        compose.onNodeWithText("Open").performFirstLinkClick()
        compose.runOnIdle { assertEquals(listOf("https://a.b/c"), opened) }
    }
}
