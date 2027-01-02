package ai.duagenai.design.feature.home.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.common.DuaFeatures
import ai.duagenai.design.core.common.LocalFailedChatIds
import ai.duagenai.design.core.common.artifactTime
import ai.duagenai.design.core.common.chatPreviewText
import ai.duagenai.design.core.common.formatChatMarkdown
import ai.duagenai.design.core.common.formatChatTime
import ai.duagenai.design.core.data.ConversationsUiState
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.AgentItem
import ai.duagenai.design.core.model.ArtifactItem
import ai.duagenai.design.core.model.ConversationItem
import ai.duagenai.design.core.model.HomeTab
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Chats and Dua home: hero card, voice entry, new chat, mode toggle, and search/empty states. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class HomeScreenTest {
    // These tests exercise parts hidden for now in the app (owner decision 14 Dec 2026),
    // so every hidden part is shown here; DuaFeaturesTest checks the app defaults.
    @Before
    fun showHiddenParts() = DuaFeatures.showAllForTests()

    @After
    fun resetHiddenParts() = DuaFeatures.resetForTests()

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun home(dark: Boolean) {
        compose.setContent {
            DuaGenAITheme(darkTheme = dark) {
                HomeScreen(
                    mode = HomeMode.Agent,
                )
            }
        }
    }

    @Test
    fun chatRowTimeIsShortAndPreviewHasNoMarkdown() {
        val utc = java.util.TimeZone.getTimeZone("UTC")
        val now = java.util.Date(1796672400000L) // 2026-12-07T19:40:00Z
        assertEquals("7:29 PM", formatChatTime("2026-12-07T19:29:48.830326+00:00", now, utc))
        assertEquals("2 Dec", formatChatTime("2026-12-02T12:25:43Z", now, utc))
        assertEquals("3 Jan 2025", formatChatTime("2025-01-03T08:00:00+00:00", now, utc))
        assertEquals("", formatChatTime("", now, utc))
        assertEquals("TL;DR: done now", chatPreviewText("## **TL;DR:** done\n`now`"))
    }

    @Test
    fun formatChatTimeAndArtifactTimeHandleOffsetsZonesAndMalformedInputs() {
        val utc = java.util.TimeZone.getTimeZone("UTC")
        val kolkata = java.util.TimeZone.getTimeZone("Asia/Kolkata")
        val now = java.util.Date(1796672400000L) // 2026-12-07T19:40:00Z

        // Same day in UTC, next day in Asia/Kolkata (+05:30 -> 2026-12-08 01:10 AM).
        assertEquals("7:29 PM", formatChatTime("2026-12-07T19:29:48.830326+00:00", now, utc))
        assertEquals("12:59 AM", formatChatTime("2026-12-07T19:29:48.830326+00:00", now, kolkata))
        // Non-UTC ISO offset & fractional seconds.
        assertEquals("7:29 PM", formatChatTime("2026-12-08T00:59:48.123456+05:30", now, utc))
        // Different day this year vs previous year, verifying zone switching does not leak state.
        assertEquals("7 Dec", formatChatTime("2026-12-07T18:29:00Z", now, kolkata))
        assertEquals("6:29 PM", formatChatTime("2026-12-07T18:29:00Z", now, utc))
        assertEquals("31 Dec 2025", formatChatTime("2025-12-31T23:59:59.999Z", now, utc))
        assertEquals("1 Jan", formatChatTime("2025-12-31T23:59:59.999Z", now, kolkata))
        // Malformed inputs pass through unchanged.
        assertEquals("not-a-timestamp", formatChatTime("not-a-timestamp", now, utc))
        assertEquals("Yesterday", formatChatTime("Yesterday", now, utc))

        // artifactTime delegates to formatChatTime and suppresses stale "Just now".
        val withCreatedAt =
            ArtifactItem(
                id = "a1",
                title = "Spec",
                type = "Doc",
                timestamp = "Just now",
                sizeBytes = 1,
                createdAt = "2026-12-07T19:29:48.500Z",
            )
        assertEquals("7:29 PM", artifactTime(withCreatedAt, now, utc))
        val staleJustNow =
            ArtifactItem(id = "a2", title = "Spec", type = "Doc", timestamp = "Just now", sizeBytes = 1, createdAt = "")
        assertEquals("", artifactTime(staleJustNow, now, utc))
        val fallbackLabel =
            ArtifactItem(id = "a3", title = "Spec", type = "Doc", timestamp = "2 Dec", sizeBytes = 1, createdAt = "")
        assertEquals("2 Dec", artifactTime(fallbackLabel, now, utc))
    }

    @Test
    fun chatPreviewTextMatchesFormatChatMarkdownPlainText() {
        val channelUuid = "123e4567-e89b-12d3-a456-426614174000"
        val samples =
            listOf(
                "## **TL;DR:** done\n`now`",
                "> * **Heading:** use `code` and *nested **bold** text*\n- second line",
                "Hello — 2 * 3 and 2*3*4 and *.kt",
                "Saved **[Trip plan](dua://canvas/art_1)** for you.",
                "See [Open in Email](dua://channel/$channelUuid) and [bad](dua://canvas/a b)",
                "Web [link](https://example.com) and https://example.com/a",
                "```kotlin\nval x = 1\n```\n**unclosed bold",
                "### Heading\n> Quote\n* bullet\n- dash",
                "",
            )
        val blockMarkRegex = Regex("^(#{1,6}|>)\\s+")
        samples.forEach { raw ->
            val noBlockMarks = raw.lineSequence().joinToString(" ") { it.trim().replace(blockMarkRegex, "") }
            val expected =
                formatChatMarkdown(noBlockMarks)
                    .text
                    .replace("```", "")
                    .replace("**", "")
                    .trim()
            assertEquals("Parity mismatch for: $raw", expected, chatPreviewText(raw))
        }

        // Verify homeChatRowText preserves preview formatting and fallback behavior.
        val item =
            ConversationItem(
                id = "c-md",
                title = "Dua",
                lastMessagePreview = "## **Plan:** 2 * 3 with [Spec](dua://canvas/art_1)",
            )
        assertEquals(
            "Plan: 2 * 3 with Spec" to "Dua",
            homeChatRowText(item, failed = false, failedText = "Failed", emptyText = "Tap to open"),
        )
    }

    @Test
    fun benchmarkRowFormattingBatchOf1000Rows() {
        val utc = java.util.TimeZone.getTimeZone("UTC")
        val now = java.util.Date(1796672400000L)
        val channelUuid = "123e4567-e89b-12d3-a456-426614174000"
        val rows =
            List(1_000) { i ->
                ConversationItem(
                    id = "c-$i",
                    title = if (i % 3 == 0) "Dua" else "Conversation $i",
                    lastMessagePreview =
                        "## **Summary $i:** *check* `code_$i` (2 * 3) " +
                            "[Doc](dua://canvas/art_$i) [Ch](dua://channel/$channelUuid)",
                    lastMessageAt =
                        when (i % 3) {
                            0 -> "2026-12-07T19:29:48.830326+00:00"
                            1 -> "2026-12-02T12:25:43.120Z"
                            else -> "2025-01-03T08:00:00+00:00"
                        },
                )
            }
        // Warm up once before timing.
        rows.take(50).forEach { item ->
            homeChatRowText(item, failed = false, failedText = "Failed", emptyText = "Tap to open")
            formatChatTime(item.lastMessageAt, now, utc)
        }
        val startNs = System.nanoTime()
        var checksum = 0
        rows.forEach { item ->
            val (title, subtitle) =
                homeChatRowText(
                    item,
                    failed = false,
                    failedText = "Failed",
                    emptyText = "Tap to open",
                )
            val time = formatChatTime(item.lastMessageAt, now, utc)
            checksum += title.length + subtitle.length + time.length
        }
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000.0
        println("BENCHMARK_HOME_1000_ROWS_MS=$elapsedMs checksum=$checksum")
        assertTrue(checksum > 0)
    }

    @Test
    fun theStoreMarksAFailedChatUnderBothItsIds() {
        val store =
            ai.duagenai.design.core.data
                .ChatTranscriptStore()
        val uuid = "123e4567-e89b-12d3-a456-426614174000"
        store.setFailed(uuid, true)
        assertEquals(setOf(uuid), store.failedChats.value)
        store.setFailed(uuid, false)
        assertEquals(emptySet<String>(), store.failedChats.value)
    }

    @Test
    fun rendersInLightMode() {
        home(dark = false)
        compose.onNodeWithTag("home_hero_card").assertIsDisplayed()
    }

    @Test
    fun rendersInDarkMode() {
        home(dark = true)
        compose.onNodeWithTag("home_hero_card").assertIsDisplayed()
    }

    @Test
    fun `tapping Dua AI hero card triggers onOpenDuaAiChat`() {
        var opened = false
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(
                    mode = HomeMode.Agent,
                    conversationsState = ConversationsUiState.Loaded(emptyList()),
                    onOpenDuaAiChat = { opened = true },
                )
            }
        }
        compose.waitForIdle()

        compose
            .onNodeWithTag("home_hero_card")
            .assertIsDisplayed()
            .performClick()

        assertTrue(opened)
    }

    @Test
    fun `Dua home composer opens Dua AI from plus and Voice Live from the mic`() {
        var chat = 0
        var voice = 0
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(
                    mode = HomeMode.Dua,
                    // Signed out the composer is off (owner decision 29 Dec 2026).
                    mainChatLoad = MainChatLoad.Failed,
                    onOpenDuaAiChat = { chat++ },
                    onOpenVoiceLive = { voice++ },
                )
            }
        }
        compose.waitForIdle()

        compose.onNodeWithContentDescription("Attach").assertIsDisplayed().performClick()
        compose.waitForIdle()
        assertEquals(1, chat)
        assertEquals(0, voice)

        compose.onNodeWithContentDescription("Voice message").assertIsDisplayed().performClick()
        compose.waitForIdle()
        assertEquals(1, chat)
        assertEquals(1, voice)
    }

    @Test
    fun `Chats home has no Dua orb`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(mode = HomeMode.Agent)
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("dua_home_top_pill").assertDoesNotExist()
    }

    @Test
    fun `chat row menu shares the chat and renames through validation dialog`() {
        val renamed = mutableListOf<Pair<String, String>>()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(
                    mode = HomeMode.Agent,
                    conversationsState =
                        ConversationsUiState.Loaded(
                            listOf(
                                ConversationItem(
                                    id = "c1",
                                    title = "Trip plan",
                                    // Dua AI chats never show in the Chats list, so use another agent.
                                    agentId = "writer-agent",
                                    lastMessagePreview = "Book the train",
                                ),
                            ),
                        ),
                    onRenameConversation = { item, newTitle -> renamed += item.id to newTitle },
                )
            }
        }
        compose.waitForIdle()

        // Share: the platform share sheet with the chat's title.
        compose.onNodeWithText("Trip plan").performTouchInput { longClick() }
        compose.waitForIdle()
        compose.onNodeWithText(compose.activity.getString(R.string.home_chat_share)).performClick()
        compose.waitForIdle()
        val chooser = shadowOf(compose.activity).nextStartedActivity
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        @Suppress("DEPRECATION")
        val send = chooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!
        assertEquals(Intent.ACTION_SEND, send.action)
        assertTrue(send.getStringExtra(Intent.EXTRA_TEXT)!!.startsWith("Trip plan"))

        // Rename: opens dialog without "Soon" tag.
        compose.onNodeWithText("Trip plan").performTouchInput { longClick() }
        compose.waitForIdle()
        compose.onNodeWithText("Soon").assertDoesNotExist()
        compose.onNodeWithText(compose.activity.getString(R.string.home_chat_rename)).performClick()
        compose.onNodeWithText(compose.activity.getString(R.string.home_chat_rename_title)).assertIsDisplayed()
        compose.onNodeWithTag("home_chat_rename_save").assertIsNotEnabled()
        compose.onNodeWithTag("home_chat_rename_field").performTextReplacement("   ")
        compose.onNodeWithTag("home_chat_rename_save").assertIsNotEnabled()
        compose.onNodeWithTag("home_chat_rename_field").performTextReplacement("  Summer rail plan  ")
        compose.onNodeWithTag("home_chat_rename_save").assertIsEnabled().performClick()

        assertEquals(listOf("c1" to "Summer rail plan"), renamed)
    }

    @Test
    fun `ConversationRenameDialog validates empty and unchanged titles and emits trimmed title`() {
        val renamed = mutableListOf<String>()
        val item = ConversationItem(id = "c1", title = "Trip plan", agentId = "writer-agent")
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ConversationRenameDialog(
                    item = item,
                    onDismiss = {},
                    onConfirm = { renamed += it },
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText(compose.activity.getString(R.string.home_chat_rename_title)).assertIsDisplayed()
        compose.onNodeWithTag("home_chat_rename_save").assertIsNotEnabled()
        compose.onNodeWithTag("home_chat_rename_field").performTextReplacement("   ")
        compose.onNodeWithTag("home_chat_rename_save").assertIsNotEnabled()
        compose.onNodeWithTag("home_chat_rename_field").performTextReplacement("  Summer rail plan  ")
        compose.onNodeWithTag("home_chat_rename_save").assertIsEnabled().performClick()
        assertEquals(listOf("Summer rail plan"), renamed)
    }

    @Test
    fun `conversationRenameTitle trims valid names and rejects blank, unchanged, or overlong input`() {
        assertEquals("Q4 roadmap", conversationRenameTitle("  Q4 roadmap  ", "Roadmap"))
        assertNull(conversationRenameTitle("", "Roadmap"))
        assertNull(conversationRenameTitle("   \t\n ", "Roadmap"))
        assertNull(conversationRenameTitle("Roadmap", "Roadmap"))
        assertNull(conversationRenameTitle("  Roadmap  ", "Roadmap"))
        val max = "a".repeat(MAX_CONVERSATION_TITLE_LENGTH)
        assertEquals(max, conversationRenameTitle(max, "Roadmap"))
        assertNull(conversationRenameTitle("a".repeat(MAX_CONVERSATION_TITLE_LENGTH + 1), "Roadmap"))
    }

    @Test
    fun `the empty state opens Agents to choose one`() {
        val selected = mutableListOf<HomeTab>()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(
                    mode = HomeMode.Agent,
                    conversationsState = ConversationsUiState.Loaded(emptyList()),
                    onSelectTab = { selected += it },
                )
            }
        }
        compose.waitForIdle()

        compose
            .onNodeWithText(compose.activity.getString(R.string.agents_chats_choose_agent))
            .assertIsDisplayed()
            .performClick()
        compose.waitForIdle()

        assertEquals(listOf(HomeTab.Managed), selected)
    }

    @Test
    fun `Dua home renders the clean canvas in dark mode without agent chats`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = true) {
                HomeScreen(
                    mode = HomeMode.Dua,
                    conversationsState =
                        ConversationsUiState.Loaded(
                            listOf(
                                ConversationItem(id = "t2", title = "Other agent chat", agentId = "agent-x"),
                            ),
                        ),
                )
            }
        }
        compose.waitForIdle()

        compose.onNodeWithText("Other agent chat").assertDoesNotExist()
        compose.onNodeWithTag("dua_home_center").assertIsDisplayed()
        compose.onNodeWithTag("dua_home_composer").assertIsDisplayed()
        // The greeting home is removed (owner decision 24 Dec 2026); signed out, the main screen asks for a sign-in.
        compose.onNodeWithTag("home_greeting_title").assertDoesNotExist()
        compose.onNodeWithTag("home_open_hub").assertDoesNotExist()
        compose.onNodeWithTag("main_chat_sign_in").assertIsDisplayed()
        compose.onNodeWithTag("home_smart_prompts").assertDoesNotExist()
        compose.onNodeWithTag("dua_home_morning_brief").assertDoesNotExist()
    }

    @Test
    fun `tapping Agents chats in the dock on Dua home triggers onSelectTab with Chats`() {
        val selected = mutableListOf<HomeTab>()

        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(
                    mode = HomeMode.Dua,
                    onSelectTab = { selected += it },
                )
            }
        }
        compose.waitForIdle()

        // The dock draws icons only, so the tab is found by its tag and its TalkBack name.
        compose
            .onNodeWithTag(homeDockTag(HomeTab.Chats))
            .assertContentDescriptionEquals(compose.activity.getString(R.string.home_tab_chats))
            .assertIsDisplayed()
            .performClick()

        assertEquals(listOf(HomeTab.Chats), selected)
    }

    /**
     * With no text beside its icon, Computers is a 60dp circle; every tab meets the 48dp touch floor and keeps its
     * TalkBack name.
     */
    @Test
    fun theDockIsIconsOnlyAndKeepsItsNames() {
        compose.setContent { DuaGenAITheme(darkTheme = false) { HomeScreen(mode = HomeMode.Dua) } }
        compose.waitForIdle()
        val computers = compose.onNodeWithTag(homeDockTag(HomeTab.Computers)).getUnclippedBoundsInRoot()
        assertEquals(60f, (computers.bottom - computers.top).value, 0.5f)
        assertEquals((computers.bottom - computers.top).value, (computers.right - computers.left).value, 0.5f)
        listOf(HomeTab.Dua, HomeTab.Chats, HomeTab.Space, HomeTab.Computers).forEach { tab ->
            val node =
                compose
                    .onNodeWithTag(homeDockTag(tab))
                    .assertContentDescriptionEquals(compose.activity.getString(tab.labelRes))
                    .assert(hasAnyAncestor(SemanticsMatcher.keyIsDefined(SemanticsProperties.SelectableGroup)))
            val bounds = node.getUnclippedBoundsInRoot()
            val height = bounds.bottom - bounds.top
            assertTrue("Dock tab $tab height was $height, expected >= 48.dp", height >= 48.dp)
        }
    }

    /** The greeting home's Plugins and Settings are gone (owner decision 24 Dec 2026); menu and dock stay. */
    @Test
    fun `the main screen stand-in opens the drawer and Computers, with no Plugins or Settings`() {
        var drawerOpened = false
        val selected = mutableListOf<HomeTab>()

        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(
                    mode = HomeMode.Dua,
                    onOpenDrawer = { drawerOpened = true },
                    onSelectTab = { selected += it },
                )
            }
        }
        compose.waitForIdle()

        compose.onNodeWithTag("dua_home_top_agents").assertDoesNotExist()
        compose.onNodeWithTag("dua_home_top_plugins").assertDoesNotExist()
        compose
            .onNodeWithContentDescription("Open settings and profile")
            .assertDoesNotExist()
        compose
            .onNodeWithContentDescription(compose.activity.getString(R.string.home_open_menu_cd))
            .assertIsDisplayed()
            .performClick()
        assertTrue(drawerOpened)

        // No centre orb: the Everything Hub opens from the Sidebar (owner decision 28 Dec 2026).
        compose.onNodeWithTag("dua_home_top_pill").assertDoesNotExist()
        compose.onNodeWithTag(homeDockTag(HomeTab.Computers)).performClick()
        assertEquals(listOf(HomeTab.Computers), selected)
    }

    /** Until the Everything chat can open, the main screen says why and offers the way on. */
    @Test
    fun `the main screen says when its chat is opening, failed or needs a sign-in`() {
        var load by mutableStateOf(MainChatLoad.Loading)
        var retries = 0
        var signIns = 0
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(
                    mode = HomeMode.Dua,
                    mainChatLoad = load,
                    onRetryMainChat = { retries++ },
                    onSignIn = { signIns++ },
                )
            }
        }
        compose.onNodeWithTag("main_chat_loading").assertIsDisplayed()

        load = MainChatLoad.Failed
        compose.waitForIdle()
        compose.onNodeWithTag("main_chat_loading").assertDoesNotExist()
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.main_chat_retry_cd)).performClick()
        assertEquals(1, retries)

        load = MainChatLoad.SignedOut
        compose.waitForIdle()
        compose.onNodeWithTag("main_chat_error").assertDoesNotExist()
        val layouts = mutableListOf<TextLayoutResult>()
        compose
            .onNodeWithText(compose.activity.getString(R.string.main_chat_signed_out_body))
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertEquals(
            16.sp,
            layouts
                .single()
                .layoutInput.style.fontSize,
        )
        compose.onNodeWithTag("main_chat_sign_in").performClick()
        assertEquals(1, signIns)
    }

    /** Signed out the message box is off; while the chat only failed to open, it still starts a new Dua chat. */
    @Test
    fun `the main screen composer sends only when signed in`() {
        var load by mutableStateOf(MainChatLoad.SignedOut)
        val sent = mutableListOf<String>()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(mode = HomeMode.Dua, mainChatLoad = load, onSendDuaMessage = { sent += it })
            }
        }
        val attach = compose.activity.getString(R.string.chat_attach_cd)
        compose
            .onNodeWithText(compose.activity.getString(R.string.main_chat_composer_signed_out), useUnmergedTree = true)
            .assertIsDisplayed()
        compose.onNodeWithContentDescription(attach).assertIsNotEnabled()

        load = MainChatLoad.Failed
        compose.waitForIdle()
        compose.onNodeWithContentDescription(attach).assertIsEnabled()
        compose.onNode(hasSetTextAction()).performTextInput("Plan my week")
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.chat_send_cd)).performClick()
        assertEquals(listOf("Plan my week"), sent)
    }

    @Test
    fun `search filters conversations and Back clears a search with no match`() {
        val sampleConversations =
            listOf(
                ConversationItem(
                    id = "c1",
                    title = "Sprint planning",
                    agentId = "writer-agent",
                    lastMessagePreview = "Backlog review",
                ),
            )
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(
                    mode = HomeMode.Agent,
                    conversationsState = ConversationsUiState.Loaded(sampleConversations),
                )
            }
        }
        compose.waitForIdle()

        compose.onNodeWithText("Sprint planning").assertIsDisplayed()

        compose.onNodeWithTag("home_search_open").performClick()
        compose.onNodeWithTag("home_search_input").performTextInput("zzzz")
        compose.waitForIdle()
        compose.onNodeWithTag("home_no_match_state").assertIsDisplayed()
        compose.onNodeWithText("Sprint planning").assertDoesNotExist()

        compose.onNodeWithTag("home_search_close").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Sprint planning").assertIsDisplayed()
        compose.onNodeWithTag("home_no_match_state").assertDoesNotExist()
    }

    /** Owner decision 31 Dec 2026: Dua's row stays at the top while the chats scroll under it. */
    @Test
    fun `Dua's row stays in place while the chats scroll`() {
        val many =
            (1..20).map { idx ->
                ConversationItem(
                    id = "c-$idx",
                    title = "Conversation $idx",
                    agentId = "writer-agent",
                    lastMessagePreview = "Preview $idx",
                )
            }
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(
                    mode = HomeMode.Agent,
                    conversationsState = ConversationsUiState.Loaded(many),
                )
            }
        }
        compose.waitForIdle()

        val before = compose.onNodeWithTag("home_hero_card").getUnclippedBoundsInRoot()
        compose.onNodeWithTag("home_pull_to_refresh").performTouchInput { swipeUp() }
        compose.waitForIdle()

        compose.onNodeWithText("Conversation 1").assertDoesNotExist()
        compose.onNodeWithTag("home_hero_card").assertIsDisplayed()
        assertEquals(
            before.top.value,
            compose
                .onNodeWithTag("home_hero_card")
                .getUnclippedBoundsInRoot()
                .top.value,
            0.5f,
        )
    }

    @Test
    fun `failed chat in ChatHistoryScreen shows failed indicator and TalkBack status`() {
        val failedItem =
            ConversationItem(
                id = "c-failed",
                title = "Broken reply",
                agentId = "writer-agent",
                lastMessagePreview = "Hello",
            )
        val okItem =
            ConversationItem(
                id = "c-ok",
                title = "Healthy reply",
                agentId = "writer-agent",
                lastMessagePreview = "Done",
            )
        val agent = AgentItem(id = "writer-agent", name = "Writer", description = "Writes")
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                CompositionLocalProvider(LocalFailedChatIds provides setOf("c-failed")) {
                    ChatHistoryScreen(
                        conversationsState = ConversationsUiState.Loaded(listOf(failedItem, okItem)),
                        agents = listOf(agent),
                    )
                }
            }
        }
        compose.waitForIdle()

        compose.onNodeWithTag("chat_history_failed_c-failed", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithTag("chat_history_failed_c-ok", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithContentDescription("Failed", substring = true).assertIsDisplayed()
    }
}
