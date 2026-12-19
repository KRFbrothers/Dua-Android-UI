package ai.duagenai.design.feature.home.ui

import androidx.compose.ui.test.assertContentDescriptionEquals
import org.robolectric.Shadows.shadowOf
import androidx.compose.ui.test.longClick
import android.content.Intent
import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.common.DuaFeatures
import ai.duagenai.design.core.model.AgentTriggerItem
import ai.duagenai.design.core.model.ConversationItem
import ai.duagenai.design.core.data.ConversationsUiState
import ai.duagenai.design.core.model.LatestMorningBrief
import ai.duagenai.design.core.model.MorningBriefStatus
import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import ai.duagenai.design.core.common.formatChatTime
import ai.duagenai.design.core.common.chatPreviewText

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
    fun theStoreMarksAFailedChatUnderBothItsIds() {
        val store = ai.duagenai.design.core.data.ChatTranscriptStore()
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

        compose.onNodeWithTag("home_hero_card")
            .assertIsDisplayed()
            .performClick()

        assertTrue(opened)
    }

    @Test
    fun `Dua home Morning brief Start my day sends prompt and Reply to Dua opens Dua AI`() {
        val sent = mutableListOf<String>()
        var duaAiOpened = false
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(
                    mode = HomeMode.Dua,
                    userName = "Fareed",
                    onSendDuaMessage = { sent += it },
                    onOpenDuaAiChat = { duaAiOpened = true },
                )
            }
        }
        compose.waitForIdle()

        compose.onNodeWithTag("dua_home_morning_brief").assertIsDisplayed()
        compose.onNodeWithText(compose.activity.getString(R.string.dua_home_start_day))
            .assertIsDisplayed()
            .performClick()
        assertEquals(listOf(compose.activity.getString(R.string.dua_home_start_day_prompt)), sent)

        compose.onNodeWithText(compose.activity.getString(R.string.dua_home_reply_dua))
            .assertIsDisplayed()
            .performClick()
        assertTrue(duaAiOpened)
    }

    @Test
    fun `Dua home Smart Pill orb opens Dua AI on tap and Voice Live on hold`() {
        var chat = 0
        var voice = 0
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(
                    mode = HomeMode.Dua,
                    onOpenDuaAiChat = { chat++ },
                    onOpenVoiceLive = { voice++ },
                )
            }
        }
        compose.waitForIdle()

        val orb = compose.onNodeWithTag("home_smart_pill_orb").assertIsDisplayed()
        orb.performClick()
        compose.waitForIdle()
        assertEquals(1, chat)
        assertEquals(0, voice)

        orb.performTouchInput {
            down(center)
            advanceEventTime(600)
            up()
        }
        compose.waitForIdle()
        assertEquals(1, chat)
        assertEquals(1, voice)
    }

    @Test
    fun `Chats home has no Smart Pill orb`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(mode = HomeMode.Agent)
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("home_smart_pill_orb").assertDoesNotExist()
    }

    @Test
    fun `chat row menu shares the chat and shows Rename as soon`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(
                    mode = HomeMode.Agent,
                    conversationsState = ConversationsUiState.Loaded(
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

        // Rename: no backend route yet, so it says "Jaldi aa raha hai".
        compose.onNodeWithText("Trip plan").performTouchInput { longClick() }
        compose.waitForIdle()
        compose.onNodeWithText(compose.activity.getString(R.string.drawer_soon_tag)).assertIsDisplayed()
        compose.onNodeWithText(compose.activity.getString(R.string.home_chat_rename)).performClick()
        compose.waitForIdle()
        compose.onNodeWithText(compose.activity.getString(R.string.composer_coming_soon)).assertIsDisplayed()
    }

    @Test
    fun `tapping empty state new chat button triggers onNewChat`() {
        var newChatTriggered = false
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(
                    mode = HomeMode.Agent,
                    conversationsState = ConversationsUiState.Loaded(emptyList()),
                    onNewChat = { newChatTriggered = true },
                )
            }
        }
        compose.waitForIdle()

        val actionLabel = compose.activity.getString(R.string.home_empty_chats_action)
        compose.onNodeWithTag("home_empty_chats_state").assertIsDisplayed()
        compose.onNodeWithText(actionLabel)
            .assertIsDisplayed()
            .performClick()
        compose.waitForIdle()

        assertTrue(newChatTriggered)
    }

    @Test
    fun `Dua home renders Morning brief, Jump back in, Today and Suggests in dark mode without agent chats`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = true) {
                HomeScreen(
                    mode = HomeMode.Dua,
                    userName = "Fareed",
                    conversationsState = ConversationsUiState.Loaded(
                        listOf(
                            ConversationItem(id = "t2", title = "Other agent chat", agentId = "agent-x"),
                        ),
                    ),
                )
            }
        }
        compose.waitForIdle()

        compose.onNodeWithText("Other agent chat").assertDoesNotExist()
        compose.onNodeWithTag("dua_home_morning_brief").assertIsDisplayed()
        compose.onNodeWithText(compose.activity.getString(R.string.dua_home_jump_back_in)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(compose.activity.getString(R.string.dua_home_today_title)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(compose.activity.getString(R.string.dua_home_suggests_title)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `Dua home Morning brief items open Tasks, Schedule and Code`() {
        var tasks = false
        var schedule = false
        var code = false

        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(
                    mode = HomeMode.Dua,
                    onOpenTasks = { tasks = true },
                    onOpenSchedule = { schedule = true },
                    onOpenCode = { code = true },
                )
            }
        }
        compose.waitForIdle()

        compose.onNodeWithText(compose.activity.getString(R.string.dua_home_brief_item_tasks)).performScrollTo().performClick()
        compose.onNodeWithText(compose.activity.getString(R.string.dua_home_brief_item_schedule)).performScrollTo().performClick()
        compose.onNodeWithText(compose.activity.getString(R.string.dua_home_brief_item_code)).performScrollTo().performClick()
        assertTrue(tasks && schedule && code)
    }

    @Test
    fun `Dua home Jump back in tiles, Today link and Suggests Try it open their screens`() {
        var tasks = false
        var schedule = 0
        var make = 0
        var code = false

        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(
                    mode = HomeMode.Dua,
                    onOpenTasks = { tasks = true },
                    onOpenSchedule = { schedule += 1 },
                    onOpenMake = { make += 1 },
                    onOpenCode = { code = true },
                )
            }
        }
        compose.waitForIdle()

        compose.onAllNodesWithText(compose.activity.getString(R.string.dua_bar_tasks)).onLast().performScrollTo().performClick()
        compose.onAllNodesWithText(compose.activity.getString(R.string.schedule_title)).onLast().performScrollTo().performClick()
        // Scroll the bottom of the sheet into view so Row 2 (Make/Code) sit clear of the floating dock.
        compose.onNodeWithText(compose.activity.getString(R.string.dua_home_try_it)).performScrollTo()
        compose.onAllNodesWithText(compose.activity.getString(R.string.dua_bar_make)).onLast().performScrollTo().performClick()
        compose.onAllNodesWithText(compose.activity.getString(R.string.drawer_dest_code)).onLast().performScrollTo().performClick()
        assertTrue("tasks", tasks)
        assertEquals("schedule", 1, schedule)
        assertEquals("make", 1, make)
        assertTrue("code", code)

        compose.onNodeWithText(compose.activity.getString(R.string.dua_home_see_schedule)).performScrollTo().performClick()
        // Swipe to the bottom so the 112dp feed inset lifts Try it clear of the floating dock.
        compose.onNodeWithTag("dua_home_feed").performTouchInput { swipeUp() }
        compose.onNodeWithText(compose.activity.getString(R.string.dua_home_try_it)).performClick()
        assertEquals(2, schedule)
        assertEquals(2, make)
    }

    @Test
    fun `tapping Chats tab on Dua home triggers onSelectTab with Chats`() {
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

        // The dock is icon-only (Dua-Duet), so the tab is found by its tag and name.
        compose.onNodeWithTag(homeDockTag(HomeTab.Chats))
            .assertContentDescriptionEquals(compose.activity.getString(R.string.home_tab_chats))
            .assertIsDisplayed()
            .performClick()

        assertEquals(listOf(HomeTab.Chats), selected)
    }

    @Test
    fun `Dua home top bar opens drawer, Dua AI, Search, Space and Settings`() {
        var drawerOpened = false
        var settingsOpened = false
        var duaAiOpened = false
        var searchOpened = false
        val selected = mutableListOf<HomeTab>()

        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(
                    mode = HomeMode.Dua,
                    userName = "Fareed",
                    onOpenDrawer = { drawerOpened = true },
                    onOpenSettings = { settingsOpened = true },
                    onOpenDuaAiChat = { duaAiOpened = true },
                    onOpenSearch = { searchOpened = true },
                    onSelectTab = { selected += it },
                )
            }
        }
        compose.waitForIdle()

        compose.onNodeWithContentDescription(compose.activity.getString(R.string.dua_home_orb_cd))
            .assertIsDisplayed()
            .performClick()
        assertTrue(duaAiOpened)

        compose.onNodeWithContentDescription(compose.activity.getString(R.string.dua_home_search_cd))
            .assertIsDisplayed()
            .performClick()
        assertTrue(searchOpened)

        compose.onNodeWithContentDescription(compose.activity.getString(R.string.dua_home_space_cd))
            .assertIsDisplayed()
            .performClick()
        assertEquals(listOf(HomeTab.Space), selected)

        compose.onNodeWithContentDescription(compose.activity.getString(R.string.home_open_menu_cd))
            .assertIsDisplayed()
            .performClick()
        assertTrue(drawerOpened)

        compose.onNodeWithContentDescription(compose.activity.getString(R.string.dua_home_settings_cd))
            .assertIsDisplayed()
            .performClick()
        assertTrue(settingsOpened)
    }

    @Test
    fun `search filters conversations and shows clearable no match state`() {
        val sampleConversations = listOf(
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

        compose.onNodeWithTag("home_search_input").performTextInput("zzzz")
        compose.waitForIdle()
        compose.onNodeWithTag("home_no_match_state").assertIsDisplayed()
        compose.onNodeWithText("Sprint planning").assertDoesNotExist()

        compose.onNodeWithTag("home_clear_filter_button").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Sprint planning").assertIsDisplayed()
        compose.onNodeWithTag("home_no_match_state").assertDoesNotExist()
    }

    @Test
    fun `Dua home hides Morning brief rows and Suggests card by default`() {
        DuaFeatures.resetForTests()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(mode = HomeMode.Dua, userName = "Fareed")
            }
        }
        compose.waitForIdle()

        compose.onNodeWithTag("dua_home_morning_brief").assertIsDisplayed()
        compose.onNodeWithTag("dua_home_brief_time").assertIsDisplayed()
        compose.onNodeWithText(compose.activity.getString(R.string.dua_home_brief_signed_out)).assertIsDisplayed()
        compose.onNodeWithText(compose.activity.getString(R.string.dua_home_jump_back_in)).performScrollTo().assertIsDisplayed()

        compose.onNodeWithText(compose.activity.getString(R.string.dua_home_brief_item_tasks)).assertDoesNotExist()
        compose.onNodeWithText(compose.activity.getString(R.string.dua_home_brief_item_schedule)).assertDoesNotExist()
        compose.onNodeWithText(compose.activity.getString(R.string.dua_home_suggests_title)).assertDoesNotExist()
        compose.onNodeWithText(compose.activity.getString(R.string.dua_home_suggests_body)).assertDoesNotExist()
    }

    @Test
    fun `Dua home shows a loading message while the Morning brief is being fetched`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(mode = HomeMode.Dua, latestBrief = MorningBriefState.Loading)
            }
        }

        compose.onNodeWithTag("dua_home_brief_summary").assertTextEquals(
            compose.activity.getString(R.string.dua_home_brief_summary),
        )
    }

    @Test
    fun `Dua home Morning brief shows real brief text and made at time while keeping rows hidden`() {
        DuaFeatures.resetForTests()
        val briefText = "Check backups failed in last 24h.\nShip PR task is still waiting."
        val trigger = AgentTriggerItem("t1", "dua-ai", cronExpr = "0 11 * * *", prompt = "Morning brief", enabled = true)
        val viewModel = HomeViewModel()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeRoute(
                    viewModel = viewModel,
                    loadBriefTriggers = { listOf(trigger) },
                    loadLatestBrief = {
                        LatestMorningBrief(
                            text = briefText,
                            status = MorningBriefStatus.Ok,
                            createdAt = "2026-12-14T05:30:05.000Z",
                        )
                    },
                )
            }
        }
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasText(briefText)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("dua_home_brief_summary").assertTextEquals(briefText)
        val expectedTime = formatChatTime("2026-12-14T05:30:05.000Z")
        compose.onNodeWithTag("dua_home_brief_time").assertTextEquals(
            compose.activity.getString(R.string.dua_home_brief_subtitle_made_at, expectedTime),
        )
        compose.onNodeWithText(compose.activity.getString(R.string.dua_home_brief_item_tasks)).assertDoesNotExist()
    }

    @Test
    fun `Dua home Morning brief explains when no brief exists yet`() {
        DuaFeatures.resetForTests()
        val trigger = AgentTriggerItem("t1", "dua-ai", cronExpr = "0 11 * * *", prompt = "Morning brief", enabled = true)
        val viewModel = HomeViewModel()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeRoute(
                    viewModel = viewModel,
                    loadBriefTriggers = { listOf(trigger) },
                    loadLatestBrief = { null },
                )
            }
        }
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasText("From Dua AI \u00b7 11:00 AM")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("dua_home_brief_summary").assertTextEquals(
            compose.activity.getString(R.string.dua_home_brief_none_yet),
        )
        compose.onNodeWithTag("dua_home_brief_time").assertTextEquals("From Dua AI \u00b7 11:00 AM")
    }

    @Test
    fun `Dua home Morning brief explains when latest brief failed`() {
        DuaFeatures.resetForTests()
        val trigger = AgentTriggerItem("t1", "dua-ai", cronExpr = "0 11 * * *", prompt = "Morning brief", enabled = true)
        val viewModel = HomeViewModel()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeRoute(
                    viewModel = viewModel,
                    loadBriefTriggers = { listOf(trigger) },
                    loadLatestBrief = {
                        LatestMorningBrief(
                            text = "brief failed",
                            status = MorningBriefStatus.Failed,
                            createdAt = "2026-12-14T05:30:05.000Z",
                        )
                    },
                )
            }
        }
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasText("From Dua AI \u00b7 11:00 AM")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("dua_home_brief_summary").assertTextEquals(
            compose.activity.getString(R.string.dua_home_brief_failed),
        )
        compose.onNodeWithText("brief failed").assertDoesNotExist()
        compose.onNodeWithTag("dua_home_brief_time").assertTextEquals("From Dua AI \u00b7 11:00 AM")
    }

    @Test
    fun `Dua home Morning brief reports request errors honestly`() {
        DuaFeatures.resetForTests()
        val viewModel = HomeViewModel()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeRoute(
                    viewModel = viewModel,
                    loadLatestBrief = { throw IllegalStateException("request failed") },
                )
            }
        }
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithText(compose.activity.getString(R.string.dua_home_brief_failed))
                .fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun `Dua home reloads the brief when sign-in state changes`() {
        DuaFeatures.resetForTests()
        val loader = mutableStateOf<(suspend () -> LatestMorningBrief?)?>(null)
        val viewModel = HomeViewModel()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeRoute(viewModel = viewModel, loadLatestBrief = loader.value)
            }
        }
        compose.onNodeWithTag("dua_home_brief_summary").assertTextEquals(
            compose.activity.getString(R.string.dua_home_brief_signed_out),
        )

        compose.runOnIdle {
            loader.value = {
                LatestMorningBrief(text = "Loaded after sign in", status = MorningBriefStatus.Ok)
            }
        }
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithText("Loaded after sign in").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun `Chats home hero card scrolls up with the conversation list`() {
        val many = (1..20).map { idx ->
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

        val initialTop = compose.onNodeWithTag("home_hero_card").fetchSemanticsNode().boundsInRoot.top
        compose.onNodeWithTag("home_pull_to_refresh").performTouchInput { swipeUp() }
        compose.waitForIdle()

        val nodesAfter = compose.onAllNodes(androidx.compose.ui.test.hasTestTag("home_hero_card")).fetchSemanticsNodes()
        assertTrue(nodesAfter.isEmpty() || nodesAfter.first().boundsInRoot.top < initialTop)
    }
}
