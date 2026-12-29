package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.core.common.ReplyChartPoint
import ai.duagenai.design.core.common.chatPreviewText
import ai.duagenai.design.core.common.parseReplyChart
import ai.duagenai.design.core.common.replyChartsAsText
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.ui.ChatMarkdown
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class ChatChartTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun json(
        points: String = """["Mon",400],["Tue",1700.5]""",
        type: String = "bar",
        title: String = "Spending",
    ) = """{"type":"$type","title":"$title","unit":"₹","points":[$points]}"""

    private fun fence(body: String) = "```dua-chart\n$body\n```"

    private fun show(raw: String) = compose.setContent { DuaGenAITheme { ChatMarkdown(raw) } }

    @Test
    fun `a chart is read with its title unit and points`() {
        val chart = parseReplyChart(json())!!
        assertFalse(chart.isLine)
        assertEquals("Spending", chart.title)
        assertEquals(listOf(ReplyChartPoint("Mon", 400.0), ReplyChartPoint("Tue", 1700.5)), chart.points)
        assertEquals("₹1,700.5", chart.format(1700.5))
        assertTrue(chart.isDrawable)
        assertTrue(parseReplyChart(json(type = "line"))!!.isLine)
        assertEquals("5 km", chart.copy(unit = "km").format(5.0))
        assertEquals("40%", chart.copy(unit = "%").format(40.0))
    }

    @Test
    fun `what is not a chart is refused`() {
        listOf(
            "",
            "not json",
            json(type = "pie"),
            json(points = """["Mon",400]"""),
            json(points = """["Mon","400"],["Tue",1]"""),
            json(points = """["",400],["Tue",1]"""),
            json(points = """["Mon",1e300],["Tue",1]"""),
            json(points = "1,2"),
            """{"type":"bar"}""",
        ).forEach { assertNull(it, parseReplyChart(it)) }
    }

    @Test
    fun `a negative number or a thirteenth point is not drawable`() {
        fun points(count: Int) = (1..count).joinToString(",") { """["P$it",$it]""" }
        assertTrue(parseReplyChart(json(points = points(12)))!!.isDrawable)
        assertFalse(parseReplyChart(json(points = points(13)))!!.isDrawable)
        assertFalse(parseReplyChart(json(points = """["Mon",-4],["Tue",1]"""))!!.isDrawable)
    }

    @Test
    fun `bars show every name and number between the reply's text`() {
        show("Before\n${fence(json())}\nAfter")
        compose.onNodeWithTag("chat_chart").assertIsDisplayed()
        listOf("Before", "Spending", "After").forEach { compose.onNodeWithText(it).assertIsDisplayed() }
        listOf("Mon", "₹400", "Tue", "₹1,700.5").forEach {
            compose.onNodeWithText(it, useUnmergedTree = true).assertIsDisplayed()
        }
        compose.onNodeWithTag("chat_code").assertDoesNotExist()
    }

    @Test
    fun `a line tells TalkBack every number`() {
        show(fence(json(type = "line", points = """["Jan",3],["Feb",0],["Mar",2]""")))
        compose
            .onNodeWithTag("chat_chart_line")
            .assertIsDisplayed()
            .assertContentDescriptionEquals("Spending\nJan: ₹3\nFeb: ₹0\nMar: ₹2")
    }

    @Test
    fun `all zero values are drawn without a crash`() {
        show(fence(json(points = """["Mon",0],["Tue",0]""")) + "\n" + fence(json("""["A",0],["B",0]""", "line")))
        compose.onNodeWithText("Mon", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithTag("chat_chart_line").assertIsDisplayed()
    }

    @Test
    fun `a negative number shows as a table`() {
        show(fence(json(points = """["Mon",-4],["Tue",1]""")))
        compose.onNodeWithTag("chat_table").assertIsDisplayed()
        compose.onNodeWithText("₹-4").assertIsDisplayed()
        compose.onNodeWithTag("chat_chart").assertDoesNotExist()
    }

    @Test
    fun `a chart still being written is one quiet line`() {
        show("```dua-chart\n{\"type\":\"bar\",\"poi")
        compose.onNodeWithTag("chat_chart_incomplete").assertIsDisplayed()
        compose.onNodeWithTag("chat_code").assertDoesNotExist()
    }

    @Test
    fun `JSON the app cannot read stays visible as code`() {
        show(fence(json(type = "pie")))
        compose.onNodeWithTag("chat_code").assertIsDisplayed()
    }

    @Test
    fun `copy gives plain lines and keeps what it cannot read`() {
        assertEquals(
            "Before\nSpending\nMon: ₹400\nTue: ₹1,700.5\nAfter",
            replyChartsAsText("Before\n${fence(json())}\nAfter"),
        )
        val broken = fence(json(type = "pie"))
        assertEquals(broken, replyChartsAsText(broken))
        val code = "```kotlin\nval x = 1\n```"
        assertEquals(code, replyChartsAsText(code))
    }

    @Test
    fun `a chat row shows the title and never the JSON`() {
        assertEquals("Here: Spending Done", chatPreviewText("Here:\n${fence(json())}\nDone"))
        assertEquals("Here: Spending", chatPreviewText("Here:\n" + fence(json()).take(50)))
    }
}
