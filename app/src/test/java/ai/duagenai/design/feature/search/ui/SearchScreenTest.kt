package ai.duagenai.design.feature.search.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.common.DuaFeatures
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.TeamilyDarkPalette
import ai.duagenai.design.core.designsystem.TeamilyLightPalette
import ai.duagenai.design.core.model.ArtifactItem
import ai.duagenai.design.feature.agentprofile.ui.matches
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Search: quick commands, scope chips, typed filtering and opening a result. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class SearchScreenTest {
    // These tests exercise parts hidden for now in the app (owner decision 14 Dec 2026),
    // so every hidden part is shown here; DuaFeaturesTest checks the app defaults.
    @Before
    fun showHiddenParts() = DuaFeatures.showAllForTests()

    @After
    fun resetHiddenParts() = DuaFeatures.resetForTests()

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val results =
        listOf(
            SearchResult("c1", SearchKind.Chat, "Roadmap planning", "Chat"),
            SearchResult("a1", SearchKind.Agent, "Research helper", "Agent"),
            SearchResult("s1", SearchKind.Space, "Launch brief", "Space · document"),
        )
    private val commands = mutableListOf<SearchCommand>()
    private val opened = mutableListOf<SearchResult>()

    private fun screen() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                SearchScreen(results = results, onCommand = { commands += it }, onOpen = { opened += it })
            }
        }
    }

    @Test
    fun showsQuickCommandsAndEveryRecentItem() {
        screen()
        compose.onNodeWithText("QUICK ACTIONS (3)").assertIsDisplayed()
        // The taller Dua-Duet header pushes Recent below the default test screen's fold.
        compose.onNodeWithText("RECENT (3)").performScrollTo().assertIsDisplayed()
        results.forEach { compose.onNodeWithText(it.title).performScrollTo().assertIsDisplayed() }
        compose.onNodeWithTag("search_cmd_VoiceLive").performScrollTo().performClick()
        assertEquals(listOf(SearchCommand.VoiceLive), commands)
    }

    @Test
    fun agentsChipKeepsOnlyAgents() {
        screen()
        compose.onNodeWithText("Agents").performClick()
        compose.onNodeWithText("Research helper").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Roadmap planning").assertDoesNotExist()
        compose.onNodeWithText("Launch brief").assertDoesNotExist()
    }

    @Test
    fun typingFiltersAndHidesQuickCommands() {
        screen()
        compose.onNodeWithTag("search_field").performTextInput("launch")
        compose.onNodeWithTag("search_section_Commands").assertDoesNotExist()
        compose.onNodeWithTag("search_section_Artifacts").assertIsDisplayed()
        compose.onNodeWithTag("search_result_Space_s1").performScrollTo().performClick()
        assertEquals(listOf("s1"), opened.map { it.id })
        compose.onNodeWithTag("search_field").performTextInput("zzz")
        compose.onNodeWithTag("search_empty").assertIsDisplayed()
    }

    @Test
    fun clearButtonClearsSearchFieldAndRestoresQuickCommands() {
        screen()
        compose.onNodeWithTag("search_field").performTextInput("launch")
        compose.onNodeWithTag("search_section_Commands").assertDoesNotExist()

        val clearCd = compose.activity.getString(R.string.home_search_clear_cd)
        compose.onNodeWithContentDescription(clearCd).performClick()
        compose.waitForIdle()

        compose.onNodeWithText("QUICK ACTIONS (3)").assertIsDisplayed()
    }

    /** A document is in Artifacts, Files and Docs; the All tab still shows it once. */
    @Test
    fun theAllTabShowsACanvasOnce() {
        val doc =
            SearchResult(
                "d1",
                SearchKind.Space,
                "Notes",
                scopes = setOf(SearchScope.Artifacts, SearchScope.Files, SearchScope.Docs),
            )
        compose.setContent { DuaGenAITheme(darkTheme = false) { SearchScreen(results = listOf(doc)) } }
        compose.onNodeWithTag("search_field").performTextInput("not")
        compose.onNodeWithTag("search_section_Artifacts").assertIsDisplayed()
        compose.onNodeWithTag("search_section_Files").assertDoesNotExist()
        compose.onNodeWithTag("search_section_Docs").assertDoesNotExist()
    }

    @Test
    fun matchesChecksScopeAndText() {
        val chat = results[0]
        assertTrue(chat.matches("", SearchScope.All))
        assertTrue(chat.matches("ROADMAP", SearchScope.Chats))
        assertFalse(chat.matches("roadmap", SearchScope.Agents))
        assertFalse(chat.matches("brief", SearchScope.All))
    }

    @Test
    fun viewAllOpensThatKindsTab() {
        screen()
        compose.onNodeWithTag("search_field").performTextInput("r")
        compose.onNodeWithTag("search_section_Agents").assertIsDisplayed()
        compose
            .onNode(hasText("View all") and hasAnyAncestor(hasTestTag("search_section_Agents")))
            .performScrollTo()
            .performClick()
        compose.onNodeWithTag("search_section_Agents").assertDoesNotExist()
        compose.onNodeWithText("Research helper").assertIsDisplayed()
        compose.onNodeWithText("Roadmap planning").assertDoesNotExist()
    }

    @Test
    fun artifactScopesFollowFileAndKind() {
        fun item(
            type: String,
            kind: String = "",
            filePath: String? = null,
        ) = ArtifactItem(
            id = "x",
            title = "t",
            type = type,
            timestamp = "",
            sizeBytes = 0,
            kind = kind,
            filePath = filePath,
        )
        assertEquals(setOf(SearchScope.Artifacts), item("Webpage", kind = "website").searchScopes())
        assertEquals(
            setOf(SearchScope.Artifacts, SearchScope.Files, SearchScope.Docs),
            item("Document", kind = "document", filePath = "u/a.md").searchScopes(),
        )
        assertEquals(setOf(SearchScope.Artifacts, SearchScope.Media), item("Image", kind = "image").searchScopes())
        assertEquals(setOf(SearchScope.Artifacts, SearchScope.Links), item("Link").searchScopes())
        val doc = SearchResult("d1", SearchKind.Space, "Notes", scopes = setOf(SearchScope.Artifacts, SearchScope.Docs))
        assertTrue(doc.matches("notes", SearchScope.Docs))
        assertFalse(doc.matches("notes", SearchScope.Media))
    }

    @Test
    fun highlightMarksEveryCaseInsensitiveMatch() {
        val mark = SpanStyle(background = Color.Green)
        val text = highlightMatches("MCP setup for mcp", "mcp", mark)
        assertEquals("MCP setup for mcp", text.text)
        assertEquals(listOf(0 to 3, 14 to 17), text.spanStyles.map { it.start to it.end })
        assertTrue(highlightMatches("abc", " ", mark).spanStyles.isEmpty())
    }

    @Test
    fun highlightHandlesSpecialRegexCharsEmptyQueriesAndNoMatchesSafely() {
        val mark = searchHighlightSpanStyle(TeamilyLightPalette)

        // Special regex metacharacters are matched literally without throwing or over-matching.
        val regexText = "Price is $100.00 (USD) for [a-z]+ and c++? Yes!"
        val literal = highlightMatches(regexText, "[a-z]+", mark)
        assertEquals(regexText, literal.text)
        assertEquals(listOf(27 to 33), literal.spanStyles.map { it.start to it.end })

        val parens = highlightMatches(regexText, "(usd)", mark)
        assertEquals(listOf(17 to 22), parens.spanStyles.map { it.start to it.end })

        val pluses = highlightMatches(regexText, "C++?", mark)
        assertEquals(listOf(38 to 42), pluses.spanStyles.map { it.start to it.end })

        // Empty, blank, and non-matching queries return untouched text with no spans.
        assertTrue(highlightMatches(regexText, "", mark).spanStyles.isEmpty())
        assertTrue(highlightMatches(regexText, "   \t  ", mark).spanStyles.isEmpty())
        assertTrue(highlightMatches(regexText, "not-present", mark).spanStyles.isEmpty())
    }

    @Test
    fun snippetWindowCentersLateMatchesAndHighlightsThem() {
        val mark = searchHighlightSpanStyle(TeamilyDarkPalette)
        val longSnippet =
            "We discussed deployment architecture and timeline milestones before agreeing on the Quiet Luxury launch checklist."

        // Early match keeps the original start without a leading ellipsis.
        val early = highlightSnippet(longSnippet, "deployment", mark)
        assertEquals(longSnippet, early.text)
        assertEquals(listOf(13 to 23), early.spanStyles.map { it.start to it.end })

        // Late match windows around the match with a leading ellipsis and accurate span bounds.
        val late = highlightSnippet(longSnippet, "LAUNCH", mark)
        assertTrue(late.text.startsWith("\u2026"))
        assertEquals(1, late.spanStyles.size)
        val span = late.spanStyles.single()
        assertEquals("launch", late.text.substring(span.start, span.end))
        assertEquals(mark, span.item)

        // Highlight tokens use theme accentText + accentSoft + SemiBold in both themes.
        val lightStyle = searchHighlightSpanStyle(TeamilyLightPalette)
        assertEquals(TeamilyLightPalette.accentText, lightStyle.color)
        assertEquals(TeamilyLightPalette.accentSoft, lightStyle.background)
        assertEquals(FontWeight.SemiBold, lightStyle.fontWeight)

        val darkStyle = searchHighlightSpanStyle(TeamilyDarkPalette)
        assertEquals(TeamilyDarkPalette.accentText, darkStyle.color)
        assertEquals(TeamilyDarkPalette.accentSoft, darkStyle.background)
        assertEquals(FontWeight.SemiBold, darkStyle.fontWeight)
    }

    @Test
    fun singlePassFilterAndCountsMatchReferenceAcrossAllScopes() {
        val mixed =
            listOf(
                SearchResult("c1", SearchKind.Chat, "Launch plan", "Chat"),
                SearchResult(
                    id = "msg_c1_0",
                    kind = SearchKind.Chat,
                    title = "Launch plan",
                    meta = "Discuss launch timeline",
                    scopes = setOf(SearchScope.Messages, SearchScope.Chats),
                    conversationId = "c1",
                ),
                SearchResult("t1", SearchKind.Task, "Prepare launch checklist", "Running"),
                SearchResult("a1", SearchKind.Agent, "Launch strategist", "Agent"),
                SearchResult("m1", SearchKind.Memory, "Q4 launch notes", "Memory"),
                SearchResult(
                    id = "s_doc",
                    kind = SearchKind.Space,
                    title = "Launch brief.md",
                    meta = "Space · document",
                    scopes = setOf(SearchScope.Artifacts, SearchScope.Files, SearchScope.Docs),
                ),
                SearchResult(
                    id = "s_media",
                    kind = SearchKind.Space,
                    title = "Launch banner.png",
                    meta = "Space · image",
                    scopes = setOf(SearchScope.Artifacts, SearchScope.Files, SearchScope.Media),
                ),
                SearchResult(
                    id = "s_link",
                    kind = SearchKind.Space,
                    title = "Launch portal",
                    meta = "Space · link",
                    scopes = setOf(SearchScope.Artifacts, SearchScope.Links),
                ),
                SearchResult("c2", SearchKind.Chat, "Unrelated topic", "Chat"),
            )

        val q = "  LAUNCH  ".trim()
        val pass = filterAndCountSearchResults(mixed, q)

        // Compare against reference SearchResult.matches across all 11 SearchScope entries.
        SearchScope.entries.forEach { scope ->
            val expectedRows = mixed.filter { it.matches(q, scope) }
            val actualRows =
                if (scope == SearchScope.All) {
                    pass.textMatched
                } else {
                    pass.textMatched.filter { scope in it.scopes }
                }
            assertEquals("Mismatch in rows for $scope", expectedRows, actualRows)
            assertEquals("Mismatch in count for $scope", expectedRows.size, pass.counts[scope])
        }

        // Verify multi-scope items incremented each of their scopes once and All once.
        assertEquals(8, pass.counts[SearchScope.All])
        assertEquals(2, pass.counts[SearchScope.Chats])
        assertEquals(1, pass.counts[SearchScope.Messages])
        assertEquals(1, pass.counts[SearchScope.Tasks])
        assertEquals(1, pass.counts[SearchScope.Agents])
        assertEquals(1, pass.counts[SearchScope.Memory])
        assertEquals(3, pass.counts[SearchScope.Artifacts])
        assertEquals(2, pass.counts[SearchScope.Files])
        assertEquals(1, pass.counts[SearchScope.Docs])
        assertEquals(1, pass.counts[SearchScope.Media])
        assertEquals(1, pass.counts[SearchScope.Links])
    }

    @Test
    fun blankQuerySkipsScanAndReturnsEmptyCounts() {
        val pass = filterAndCountSearchResults(results, "")
        assertTrue(pass.textMatched === results)
        assertTrue(pass.counts.isEmpty())
    }

    @Test
    fun groupAllSectionsFollowsAllOrderAndHandlesMultiScopeItems() {
        val chat = SearchResult("c1", SearchKind.Chat, "Chat", "meta")
        val msg =
            SearchResult(
                "m1",
                SearchKind.Chat,
                "Chat",
                "hello",
                scopes = setOf(SearchScope.Messages, SearchScope.Chats),
            )
        val task = SearchResult("t1", SearchKind.Task, "Task", "meta")
        val doc =
            SearchResult(
                "s1",
                SearchKind.Space,
                "Doc",
                "meta",
                scopes =
                    setOf(
                        SearchScope.Artifacts,
                        SearchScope.Files,
                        SearchScope.Docs,
                        SearchScope.Media,
                        SearchScope.Links,
                    ),
            )

        val grouped = groupAllSections(listOf(doc, chat, msg, task))

        assertEquals(
            listOf(SearchScope.Tasks, SearchScope.Chats, SearchScope.Messages, SearchScope.Artifacts),
            grouped.map { it.first },
        )
        assertEquals(listOf(task), grouped[0].second)
        assertEquals(listOf(chat, msg), grouped[1].second)
        assertEquals(listOf(msg), grouped[2].second)
        assertEquals(listOf(doc), grouped[3].second)
        assertTrue(groupAllSections(emptyList()).isEmpty())
    }

    @Test
    fun duplicateKindAndIdItemsGetUniqueKeysAndRenderSafely() {
        val duplicates =
            listOf(
                SearchResult("dup", SearchKind.Chat, "First chat", "Chat"),
                SearchResult("dup", SearchKind.Chat, "Second chat", "Chat"),
                SearchResult("dup#1", SearchKind.Chat, "Third chat", "Chat"),
            )
        val keys = searchItemKeys(duplicates)
        assertEquals(duplicates.size, keys.toSet().size)
        assertEquals("Chat_dup", keys[0])

        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                SearchScreen(results = duplicates)
            }
        }
        compose.onNodeWithText("Chats").performClick()
        compose.onNodeWithText("First chat").assertIsDisplayed()
        compose.onNodeWithText("Second chat").assertIsDisplayed()
        compose.onNodeWithText("Third chat").assertIsDisplayed()
    }

    @Test
    fun singlePassRegressionAndBenchmarkOverFiveThousandItems() {
        val corpus =
            List(5_000) { i ->
                when (i % 6) {
                    0 -> {
                        SearchResult("c$i", SearchKind.Chat, "Roadmap chat $i", "Discussion $i")
                    }

                    1 -> {
                        SearchResult(
                            "msg_$i",
                            SearchKind.Chat,
                            "Roadmap chat $i",
                            "Message body about launch $i",
                            scopes = setOf(SearchScope.Messages, SearchScope.Chats),
                        )
                    }

                    2 -> {
                        SearchResult("a$i", SearchKind.Agent, "Research agent $i", "Helps with launch $i")
                    }

                    3 -> {
                        SearchResult(
                            "s$i",
                            SearchKind.Space,
                            "Launch doc $i.md",
                            "Space · document",
                            scopes = setOf(SearchScope.Artifacts, SearchScope.Files, SearchScope.Docs),
                        )
                    }

                    4 -> {
                        SearchResult("t$i", SearchKind.Task, "Task launch $i", "Running")
                    }

                    else -> {
                        SearchResult("m$i", SearchKind.Memory, "Memory note $i", "Launch summary")
                    }
                }
            }
        val query = "launch"
        val allOrderScopes =
            listOf(
                SearchScope.Tasks,
                SearchScope.Agents,
                SearchScope.Chats,
                SearchScope.Messages,
                SearchScope.Memory,
                SearchScope.Artifacts,
            )

        // Warm-up
        repeat(3) {
            filterAndCountSearchResults(corpus, query)
            SearchScope.entries.associateWith { option -> corpus.count { it.matches(query, option) } }
        }

        val iterations = 10
        var legacyShown: List<SearchResult> = emptyList()
        var legacyCounts: Map<SearchScope, Int> = emptyMap()
        var legacySections: List<Pair<SearchScope, List<SearchResult>>> = emptyList()
        val legacyStartNs = System.nanoTime()
        repeat(iterations) {
            legacyShown = corpus.filter { it.matches(query, SearchScope.All) }
            legacyCounts = SearchScope.entries.associateWith { option -> corpus.count { it.matches(query, option) } }
            legacySections =
                allOrderScopes.mapNotNull { section ->
                    val inSection = legacyShown.filter { section in it.scopes }
                    if (inSection.isNotEmpty()) section to inSection else null
                }
        }
        val legacyAvgMs = (System.nanoTime() - legacyStartNs) / (iterations * 1_000_000.0)

        var singlePass = SearchFilterPass(emptyList(), emptyMap())
        var singleSections: List<Pair<SearchScope, List<SearchResult>>> = emptyList()
        val singleStartNs = System.nanoTime()
        repeat(iterations) {
            singlePass = filterAndCountSearchResults(corpus, query)
            singleSections = groupAllSections(singlePass.textMatched)
        }
        val singleAvgMs = (System.nanoTime() - singleStartNs) / (iterations * 1_000_000.0)

        assertEquals(legacyShown, singlePass.textMatched)
        assertEquals(legacyCounts, singlePass.counts)
        assertEquals(legacySections, singleSections)
        println(
            "SearchScreen 5,000-item benchmark: legacy=%.3f ms/keystroke, singlePass=%.3f ms/keystroke (%.2fx faster)"
                .format(legacyAvgMs, singleAvgMs, if (singleAvgMs > 0.0) legacyAvgMs / singleAvgMs else 0.0),
        )
    }
}
