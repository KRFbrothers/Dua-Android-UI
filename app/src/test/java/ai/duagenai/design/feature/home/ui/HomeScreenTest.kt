package ai.duagenai.design.feature.home.ui

import androidx.compose.ui.test.assertContentDescriptionEquals
import org.robolectric.Shadows.shadowOf
import androidx.compose.ui.test.longClick
import android.content.Intent
import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.common.DuaFeatures
import ai.duagenai.design.core.model.ConversationItem
import ai.duagenai.design.core.data.ConversationsUiState
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
    fun `Dua home composer opens Dua AI from plus and Voice Live from the mic`() {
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
    fun `Dua home renders the clean canvas in dark mode without agent chats`() {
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
        compose.onNodeWithTag("dua_home_top_pill").assertIsDisplayed()
        compose.onNodeWithTag("dua_home_center").assertIsDisplayed()
        compose.onNodeWithTag("dua_home_composer").assertIsDisplayed()
        // The canvas has the greeting and the line into the Everything Hub, but no Pulse or prompt chips.
        compose.onNodeWithTag("home_greeting_title").assertIsDisplayed()
        compose.onNodeWithText("Fareed", substring = true).assertIsDisplayed()
        compose.onNodeWithTag("home_open_hub").assertIsDisplayed()
        compose.onNodeWithTag("home_smart_prompts").assertDoesNotExist()
        compose.onNodeWithTag("dua_home_morning_brief").assertDoesNotExist()
    }

    @Test
    fun `tapping the Agents chats circle on Dua home triggers onSelectTab with Chats`() {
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
        compose.onNodeWithTag(homeDockTag(HomeTab.Chats))
            .assertContentDescriptionEquals(compose.activity.getString(R.string.home_tab_chats))
            .assertIsDisplayed()
            .performClick()

        assertEquals(listOf(HomeTab.Chats), selected)
    }

    /** With no text beside its icon, Agents chats is a circle; every tab still has its name for TalkBack. */
    @Test
    fun theDockIsIconsOnlyAndKeepsItsNames() {
        compose.setContent { DuaGenAITheme(darkTheme = false) { HomeScreen(mode = HomeMode.Dua) } }
        compose.waitForIdle()
        val agents = compose.onNodeWithTag(homeDockTag(HomeTab.Chats)).getUnclippedBoundsInRoot()
        assertEquals((agents.bottom - agents.top).value, (agents.right - agents.left).value, 0.5f)
        listOf(HomeTab.Dua, HomeTab.Tasks, HomeTab.Space, HomeTab.Chats).forEach { tab ->
            compose.onNodeWithTag(homeDockTag(tab))
                .assertContentDescriptionEquals(compose.activity.getString(tab.labelRes))
        }
    }

    @Test
    fun `Dua home top bar opens drawer, Everything Hub, Agents and Settings`() {
        var drawerOpened = false
        var settingsOpened = false
        val selected = mutableListOf<HomeTab>()

        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(
                    mode = HomeMode.Dua,
                    userName = "Fareed",
                    onOpenDrawer = { drawerOpened = true },
                    onOpenSettings = { settingsOpened = true },
                    onSelectTab = { selected += it },
                )
            }
        }
        compose.waitForIdle()

        // Agents (3) sits in the right capsule, no longer in the dock.
        compose.onNodeWithTag("dua_home_top_agents")
            .assertContentDescriptionEquals(compose.activity.getString(R.string.home_tab_agents))
            .assertIsDisplayed()
            .performClick()
        assertEquals(listOf(HomeTab.Managed), selected)

        compose.onNodeWithContentDescription(compose.activity.getString(R.string.home_open_menu_cd))
            .assertIsDisplayed()
            .performClick()
        assertTrue(drawerOpened)

        compose.onNodeWithContentDescription(compose.activity.getString(R.string.dua_home_settings_cd))
            .assertIsDisplayed()
            .performClick()
        assertTrue(settingsOpened)

        // The centre orb opens the Everything Hub over home, so it is tapped last.
        compose.onNodeWithTag("dua_home_top_pill")
            .assertContentDescriptionEquals(compose.activity.getString(R.string.everything_hub_open))
            .assertIsDisplayed()
            .performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("everything_hub_overlay").assertIsDisplayed()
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
