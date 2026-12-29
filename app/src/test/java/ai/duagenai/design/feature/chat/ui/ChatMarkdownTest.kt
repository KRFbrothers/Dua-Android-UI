package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.core.common.formatChatMarkdown
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.ui.ChatBlock
import ai.duagenai.design.core.ui.ChatBlockCache
import ai.duagenai.design.core.ui.ChatMarkdown
import ai.duagenai.design.core.ui.ChatTextPart
import ai.duagenai.design.core.ui.LocalOpenCanvas
import ai.duagenai.design.core.ui.LocalOpenChannel
import ai.duagenai.design.core.ui.ReplySource
import ai.duagenai.design.core.ui.UrlLauncher
import ai.duagenai.design.core.ui.UrlOpener
import ai.duagenai.design.core.ui.chatTextParts
import ai.duagenai.design.core.ui.parseChatBlocks
import ai.duagenai.design.core.ui.splitReplySources
import android.content.ClipboardManager
import androidx.activity.ComponentActivity
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performFirstLinkClick
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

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
        val raw =
            "## Title ##\nIntro\n```kotlin\n# not a heading\n| a | b |\n|---|---|\n```\n" +
                "| K | V |\n|:--|--:|\n| x \\| y | `1` |\n| short |\n\n---\nEnd"
        assertEquals(
            listOf(
                ChatBlock.Heading(2, "Title"),
                ChatBlock.Text("Intro"),
                ChatBlock.Code("# not a heading\n| a | b |\n|---|---|", "kotlin"),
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
        assertEquals(listOf(ChatBlock.Code("val x = 1", "kotlin")), parseChatBlocks("```kotlin\nval x = 1"))
        assertEquals(
            listOf(ChatBlock.Code("print(1)", "python")),
            parseChatBlocks("```  python linenums=1 title=\"demo.py\"\nprint(1)\n```"),
        )
    }

    @Test
    fun `list items keep their depth and get a bullet per level`() {
        assertEquals(
            listOf(
                ChatTextPart(0, null, "Mumbai:"),
                ChatTextPart(1, "•", "**Local & Dabbawale:**"),
                ChatTextPart(2, "◦", "Trains\nevery day"),
                ChatTextPart(3, "▪", "Fast"),
                ChatTextPart(2, "◦", "Dabbawale"),
                ChatTextPart(1, "•", "City"),
                ChatTextPart(0, null, "Next\n\nstep"),
                ChatTextPart(1, "1.", "Go"),
                ChatTextPart(2, "◦", "By train"),
            ),
            chatTextParts(
                "Mumbai:\n* **Local & Dabbawale:**\n  * Trains\n    every day\n    - Fast\n" +
                    "  * Dabbawale\n\n* City\n\n" +
                    "Next\n\nstep\n1. Go\n   - By train",
            ),
        )
    }

    @Test
    fun `text without a list stays one untouched part`() {
        listOf("\nHello\n\nthere\n", "2026. was a year", "*italic* only", "-5 degrees").forEach {
            assertEquals(listOf(ChatTextPart(0, null, it)), chatTextParts(it))
        }
    }

    @Test
    fun `a nested item is drawn 16dp further in`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) { ChatMarkdown(raw = "* Parent\n  * Child\n    * Grandchild") }
        }

        fun left(text: String) =
            compose
                .onNodeWithText(text)
                .getUnclippedBoundsInRoot()
                .left.value
        assertEquals(16f, left("Child") - left("Parent"), 0.6f)
        assertEquals(16f, left("Grandchild") - left("Child"), 0.6f)
        listOf("•", "◦", "▪").forEach { compose.onNodeWithText(it).assertExists() }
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

    /** Duet inline link: `[title](dua://canvas/<id>)` opens that canvas in the app, never the browser. */
    @Test
    fun `a canvas link opens the canvas by id`() {
        val opened = mutableListOf<String>()
        val web = mutableListOf<String>()
        val styled =
            formatChatMarkdown("Saved **[Trip plan](dua://canvas/art_1)** for you.", onOpenCanvas = { opened += it }) {
                web += it
            }
        assertEquals("Saved Trip plan for you.", styled.text)
        val annotation = styled.getLinkAnnotations(0, styled.length).single()
        assertEquals("Trip plan", styled.text.substring(annotation.start, annotation.end))
        (annotation.item as LinkAnnotation.Clickable).linkInteractionListener!!.onClick(annotation.item)
        assertEquals(listOf("art_1"), opened)
        assertTrue(web.isEmpty())
        // No canvas opener: the title alone, not the raw markdown. A bad id stays literal.
        val plain = formatChatMarkdown("[Trip plan](dua://canvas/art_1)") {}
        assertEquals("Trip plan", plain.text)
        assertTrue(plain.getLinkAnnotations(0, plain.length).isEmpty())
        assertEquals("[x](dua://canvas/a b)", formatChatMarkdown("[x](dua://canvas/a b)", onOpenCanvas = {}) {}.text)
        assertEquals("[x](dua://other/art_1)", formatChatMarkdown("[x](dua://other/art_1)", onOpenCanvas = {}) {}.text)
    }

    @Test
    fun `a channel link opens the channel by id`() {
        val id = "11111111-2222-4333-8444-555555555555"
        val opened = mutableListOf<String>()
        val web = mutableListOf<String>()
        val styled =
            formatChatMarkdown(
                "Done. [Open in Email checker](dua://channel/$id)",
                onOpenChannel = { opened += it },
            ) { web += it }
        assertEquals("Done. Open in Email checker", styled.text)
        val annotation = styled.getLinkAnnotations(0, styled.length).single()
        (annotation.item as LinkAnnotation.Clickable).linkInteractionListener!!.onClick(annotation.item)
        assertEquals(listOf(id), opened)
        assertTrue(web.isEmpty())
        // No channel opener: the label alone. A malformed id stays literal.
        val plain = formatChatMarkdown("[Open in Email checker](dua://channel/$id)") {}
        assertEquals("Open in Email checker", plain.text)
        assertTrue(plain.getLinkAnnotations(0, plain.length).isEmpty())
        assertEquals("[x](dua://channel/abc)", formatChatMarkdown("[x](dua://channel/abc)", onOpenChannel = {}) {}.text)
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

    @Test
    fun `the source list at the end leaves the text with its number name and link`() {
        val raw = "It is an app [1].\n\nSources:\n[1] github.com\nhttps://a.b/long\n\n[2]\nhttps://c.d/x"
        val (reply, sources) = splitReplySources(raw)
        assertEquals("It is an app [1].", reply)
        assertEquals(
            listOf(ReplySource("1", "github.com", "https://a.b/long"), ReplySource("2", "c.d", "https://c.d/x")),
            sources,
        )
    }

    @Test
    fun `a source list that is unfinished or not safe to open stays text`() {
        listOf(
            "No list here",
            "Hi\n\nSources:\n",
            "Hi\n\nSources:\n[1] github.com",
            "Hi\n\nSources:\n[1] github.com\nhttp://a.b/c",
            "Hi\n\nSources:\nmy own notes",
            "Hi\n\nSources:\n[1] a.b\nhttps://a.b/c\n\nMore text after it",
        ).forEach { raw -> assertEquals(raw to emptyList<ReplySource>(), splitReplySources(raw)) }
    }

    @Test
    fun `a source shows as a chip without its link and a tap opens the page`() {
        val opened = mutableListOf<String>()
        compose.setContent {
            DuaGenAITheme(darkTheme = true) {
                ChatMarkdown(
                    raw = "It is an app.\n\nSources:\n[1] github.com\nhttps://a.b/long",
                    urlOpener = UrlOpener(UrlLauncher { opened += it }),
                )
            }
        }
        compose.onNodeWithText("It is an app.").assertIsDisplayed()
        compose.onNodeWithText("https://a.b/long", substring = true).assertDoesNotExist()
        compose.onNodeWithTag("chat_source").assertContentDescriptionEquals("Source 1, github.com").performClick()
        compose.runOnIdle { assertEquals(listOf("https://a.b/long"), opened) }
    }

    @Test
    fun `code block header shows fence language and copies snippet with timed confirmation`() {
        val snippet = "fun greet() = println(\"hi\")"
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                SelectionContainer {
                    ChatMarkdown(raw = "```kotlin title=\"Main.kt\"\n$snippet\n```")
                }
            }
        }
        compose.onNodeWithTag("chat_code").assertIsDisplayed()
        compose.onNodeWithTag("chat_code_language").assertIsDisplayed().assertTextEquals("kotlin")
        compose.onNodeWithText(snippet).assertIsDisplayed()

        val copyButton = compose.onNodeWithTag("chat_code_copy")
        copyButton.assertIsDisplayed().assertContentDescriptionEquals("Copy code")
        val bounds = copyButton.getUnclippedBoundsInRoot()
        assertTrue("expected copy target width >= 48dp, was ${bounds.width}", bounds.width.value >= 47.5f)
        assertTrue("expected copy target height >= 48dp, was ${bounds.height}", bounds.height.value >= 47.5f)

        copyButton.performClick()
        compose.runOnIdle {
            val clipboard = compose.activity.getSystemService(ClipboardManager::class.java)
            assertTrue("expected clipboard to have primary clip", clipboard.hasPrimaryClip())
            assertEquals(
                snippet,
                clipboard.primaryClip
                    ?.getItemAt(0)
                    ?.text
                    ?.toString(),
            )
        }
        copyButton.assertContentDescriptionEquals("Copied")

        compose.mainClock.advanceTimeBy(2_100L)
        compose.waitForIdle()
        copyButton.assertContentDescriptionEquals("Copy code")
    }

    @Test
    fun `code block without fence language shows fallback label`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = true) {
                ChatMarkdown(raw = "```\necho ok\n```")
            }
        }
        compose.onNodeWithTag("chat_code_language").assertIsDisplayed().assertTextEquals("Code")
        compose.onNodeWithText("echo ok").assertIsDisplayed()
    }

    @Test
    fun `incremental ChatBlockCache matches one-pass parseChatBlocks and formatChatMarkdown across streamed reply`() {
        val channelId = "11111111-2222-4333-8444-555555555555"
        val reply =
            buildString {
                append("# Launch Plan\n")
                append("First paragraph with **bold**, *italic*, `code`, and unclosed [brackets [everywhere.\n\n")
                append("Second paragraph with [Docs](https://example.com/docs), ")
                append("[Trip](dua://canvas/art_42), and [Open](dua://channel/$channelId).\n\n")
                append("```kotlin\n")
                append("val items = listOf(\"[a\", \"[b\")\n")
                append("println(items)\n")
                append("```\n\n")
                append("| Metric | Target |\n")
                append("| --- | --- |\n")
                append("| Latency | < 50ms |\n")
                append("| Drops | 0 |\n\n")
                append("---\n")
                append("Final paragraph with plain [status] and [unclosed bracket.")
            }

        val cache = ChatBlockCache()
        for (end in 0..reply.length) {
            val prefix = reply.take(end)
            assertEquals("mismatch at prefix length $end", parseChatBlocks(prefix), cache.parse(prefix))
        }

        val finalIncremental = cache.parse(reply)
        val finalOnePass = parseChatBlocks(reply)
        assertEquals(finalOnePass, finalIncremental)

        val openCanvas: (String) -> Unit = {}
        val openChannel: (String) -> Unit = {}
        val openLink: (String) -> Unit = {}
        finalOnePass.zip(finalIncremental).forEach { (expected, actual) ->
            if (expected is ChatBlock.Text && actual is ChatBlock.Text) {
                val expectedStyled =
                    formatChatMarkdown(
                        expected.raw,
                        onOpenCanvas = openCanvas,
                        onOpenChannel = openChannel,
                        onOpenLink = openLink,
                    )
                val actualStyled =
                    formatChatMarkdown(
                        actual.raw,
                        onOpenCanvas = openCanvas,
                        onOpenChannel = openChannel,
                        onOpenLink = openLink,
                    )
                assertEquals(expectedStyled.text, actualStyled.text)
                assertEquals(expectedStyled.spanStyles, actualStyled.spanStyles)
                assertEquals(
                    expectedStyled.getLinkAnnotations(0, expectedStyled.length).map {
                        Triple(it.start, it.end, (it.item as LinkAnnotation.Clickable).tag)
                    },
                    actualStyled.getLinkAnnotations(0, actualStyled.length).map {
                        Triple(it.start, it.end, (it.item as LinkAnnotation.Clickable).tag)
                    },
                )
            }
        }
    }

    @Test
    fun `streamed 4000-char markdown benchmark cuts parse time by at least 75 percent`() {
        val reply =
            buildString {
                repeat(14) { section ->
                    append("## Section $section\n")
                    append(
                        "Paragraph $section with **bold**, *italic*, `inlineCode()`, unclosed [bracket [notes, and [link](https://example.com/$section).\n",
                    )
                    append("- Bullet item $section with [status] tag and details about streaming performance.\n")
                    append("- Second item $section with more text to keep realistic paragraph length.\n\n")
                    if (section % 3 == 0) {
                        append("```kotlin\nfun step$section(x: Int) = x * 2 // [note\n```\n\n")
                    } else if (section % 3 == 1) {
                        append("| Col A | Col B |\n| --- | --- |\n| val $section | ok |\n\n")
                    } else {
                        append("---\n\n")
                    }
                }
            }
        assertTrue("reply should be >= 4000 chars, was ${reply.length}", reply.length >= 4_000)

        val chunkSize = 20
        val prefixes =
            (chunkSize..reply.length step chunkSize).map { reply.substring(0, it) } +
                if (reply.length % chunkSize != 0) listOf(reply) else emptyList()

        fun runUncached(): List<ChatBlock> {
            var last: List<ChatBlock> = emptyList()
            for (prefix in prefixes) {
                val blocks = parseChatBlocks(prefix)
                for (block in blocks) {
                    when (block) {
                        is ChatBlock.Text -> {
                            chatTextParts(block.raw).forEach { formatChatMarkdown(it.text) {} }
                        }

                        is ChatBlock.Heading -> {
                            formatChatMarkdown(block.raw) {}
                        }

                        is ChatBlock.Table -> {
                            (listOf(block.header) + block.rows).flatten().forEach {
                                formatChatMarkdown(it) {}
                            }
                        }

                        is ChatBlock.Code, ChatBlock.Rule -> {
                            Unit
                        }
                    }
                }
                last = blocks
            }
            return last
        }

        fun runIncremental(): List<ChatBlock> {
            val cache = ChatBlockCache()
            val formattedBlocks = HashMap<ChatBlock, Unit>()
            var last: List<ChatBlock> = emptyList()
            for (prefix in prefixes) {
                val blocks = cache.parse(prefix)
                for (block in blocks) {
                    if (formattedBlocks.putIfAbsent(block, Unit) == null) {
                        when (block) {
                            is ChatBlock.Text -> {
                                chatTextParts(block.raw).forEach { formatChatMarkdown(it.text) {} }
                            }

                            is ChatBlock.Heading -> {
                                formatChatMarkdown(block.raw) {}
                            }

                            is ChatBlock.Table -> {
                                (listOf(block.header) + block.rows).flatten().forEach {
                                    formatChatMarkdown(it) {}
                                }
                            }

                            is ChatBlock.Code, ChatBlock.Rule -> {
                                Unit
                            }
                        }
                    }
                }
                last = blocks
            }
            return last
        }

        // Warm up JIT.
        assertEquals(runUncached(), runIncremental())

        val iterations = 5
        val uncachedStart = System.nanoTime()
        repeat(iterations) { runUncached() }
        val uncachedNs = (System.nanoTime() - uncachedStart) / iterations

        val incrementalStart = System.nanoTime()
        repeat(iterations) { runIncremental() }
        val incrementalNs = (System.nanoTime() - incrementalStart) / iterations

        val reductionPct = ((uncachedNs - incrementalNs).toDouble() / uncachedNs) * 100.0
        println(
            "BENCHMARK_MARKDOWN_4K: chars=${reply.length} chunks=${prefixes.size} " +
                "uncachedMs=${"%.2f".format(uncachedNs / 1e6)} cachedMs=${"%.2f".format(incrementalNs / 1e6)} " +
                "reduction=${"%.1f".format(reductionPct)}%",
        )
        assertTrue(
            "expected >= 75% parse time reduction, got ${"%.1f".format(reductionPct)}% " +
                "(uncached=${uncachedNs / 1e6}ms, cached=${incrementalNs / 1e6}ms)",
            reductionPct >= 75.0,
        )
    }

    @Test
    fun `swapping channel canvas and url handlers keeps cached blocks and dispatches to latest handler`() {
        val channelId = "11111111-2222-4333-8444-555555555555"
        val raw =
            "# Heading [Open canvas](dua://canvas/art_1)\n" +
                "Body [Open channel](dua://channel/$channelId)\n" +
                "| Col |\n| --- |\n| [Docs](https://example.com/docs) |"

        val firstChannelHits = mutableListOf<String>()
        val secondChannelHits = mutableListOf<String>()
        val firstCanvasHits = mutableListOf<String>()
        val secondCanvasHits = mutableListOf<String>()
        val firstUrlHits = mutableListOf<String>()
        val secondUrlHits = mutableListOf<String>()

        val channelHandlerState =
            androidx.compose.runtime.mutableStateOf<((String) -> Unit)?>(
                { firstChannelHits += it },
            )
        val canvasHandlerState =
            androidx.compose.runtime.mutableStateOf<((String) -> Unit)?>(
                { firstCanvasHits += it },
            )
        val urlOpenerState =
            androidx.compose.runtime.mutableStateOf(
                UrlOpener(UrlLauncher { firstUrlHits += it }),
            )

        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalOpenChannel provides channelHandlerState.value,
                    LocalOpenCanvas provides canvasHandlerState.value,
                ) {
                    ChatMarkdown(raw = raw, urlOpener = urlOpenerState.value)
                }
            }
        }

        fun annotatedFor(text: String) =
            compose
                .onNodeWithText(text, substring = true)
                .fetchSemanticsNode()
                .config[androidx.compose.ui.semantics.SemanticsProperties.Text]
                .single()

        val initialHeading = annotatedFor("Heading Open canvas")
        val initialBody = annotatedFor("Body Open channel")
        val initialCell = annotatedFor("Docs")

        compose.runOnUiThread {
            channelHandlerState.value = { secondChannelHits += it }
            canvasHandlerState.value = { secondCanvasHits += it }
            urlOpenerState.value = UrlOpener(UrlLauncher { secondUrlHits += it })
        }
        compose.waitForIdle()

        org.junit.Assert.assertSame(initialHeading, annotatedFor("Heading Open canvas"))
        org.junit.Assert.assertSame(initialBody, annotatedFor("Body Open channel"))
        org.junit.Assert.assertSame(initialCell, annotatedFor("Docs"))

        compose.onNodeWithText("Heading Open canvas").performFirstLinkClick()
        compose.onNodeWithText("Body Open channel").performFirstLinkClick()
        compose.onNodeWithText("Docs").performFirstLinkClick()

        compose.runOnIdle {
            assertTrue(firstCanvasHits.isEmpty())
            assertTrue(firstChannelHits.isEmpty())
            assertTrue(firstUrlHits.isEmpty())
            assertEquals(listOf("art_1"), secondCanvasHits)
            assertEquals(listOf(channelId), secondChannelHits)
            assertEquals(listOf("https://example.com/docs"), secondUrlHits)
        }
    }

    @Test
    fun `toggling channel and canvas handlers between null and non-null updates link annotations`() {
        val channelId = "11111111-2222-4333-8444-555555555555"
        val raw =
            "# [Canvas head](dua://canvas/art_2)\n" +
                "Visit [Channel body](dua://channel/$channelId)\n" +
                "| Link |\n| --- |\n| [Table canvas](dua://canvas/art_3) |"

        val canvasHits = mutableListOf<String>()
        val channelHits = mutableListOf<String>()
        val channelHandlerState = androidx.compose.runtime.mutableStateOf<((String) -> Unit)?>(null)
        val canvasHandlerState = androidx.compose.runtime.mutableStateOf<((String) -> Unit)?>(null)

        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalOpenChannel provides channelHandlerState.value,
                    LocalOpenCanvas provides canvasHandlerState.value,
                ) {
                    ChatMarkdown(raw = raw)
                }
            }
        }

        fun annotatedFor(text: String) =
            compose
                .onNodeWithText(text, substring = true)
                .fetchSemanticsNode()
                .config[androidx.compose.ui.semantics.SemanticsProperties.Text]
                .single()

        val plainHeading = annotatedFor("Canvas head")
        val plainBody = annotatedFor("Visit Channel body")
        val plainCell = annotatedFor("Table canvas")
        assertTrue(plainHeading.getLinkAnnotations(0, plainHeading.length).isEmpty())
        assertTrue(plainBody.getLinkAnnotations(0, plainBody.length).isEmpty())
        assertTrue(plainCell.getLinkAnnotations(0, plainCell.length).isEmpty())

        compose.runOnUiThread {
            canvasHandlerState.value = { canvasHits += it }
            channelHandlerState.value = { channelHits += it }
        }
        compose.waitForIdle()

        val linkedHeading = annotatedFor("Canvas head")
        val linkedBody = annotatedFor("Visit Channel body")
        val linkedCell = annotatedFor("Table canvas")
        org.junit.Assert.assertNotSame(plainHeading, linkedHeading)
        org.junit.Assert.assertNotSame(plainBody, linkedBody)
        org.junit.Assert.assertNotSame(plainCell, linkedCell)
        assertEquals(1, linkedHeading.getLinkAnnotations(0, linkedHeading.length).size)
        assertEquals(1, linkedBody.getLinkAnnotations(0, linkedBody.length).size)
        assertEquals(1, linkedCell.getLinkAnnotations(0, linkedCell.length).size)

        compose.onNodeWithText("Canvas head").performFirstLinkClick()
        compose.onNodeWithText("Visit Channel body").performFirstLinkClick()
        compose.onNodeWithText("Table canvas").performFirstLinkClick()

        compose.runOnIdle {
            assertEquals(listOf("art_2", "art_3"), canvasHits)
            assertEquals(listOf(channelId), channelHits)
        }

        compose.runOnUiThread {
            canvasHandlerState.value = null
            channelHandlerState.value = null
        }
        compose.waitForIdle()

        val clearedHeading = annotatedFor("Canvas head")
        val clearedBody = annotatedFor("Visit Channel body")
        val clearedCell = annotatedFor("Table canvas")
        assertTrue(clearedHeading.getLinkAnnotations(0, clearedHeading.length).isEmpty())
        assertTrue(clearedBody.getLinkAnnotations(0, clearedBody.length).isEmpty())
        assertTrue(clearedCell.getLinkAnnotations(0, clearedCell.length).isEmpty())
    }
}
