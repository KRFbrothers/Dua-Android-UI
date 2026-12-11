package ai.duagenai.design.screens

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.ui.DuaOrbState
import ai.duagenai.design.data.ConversationItem
import ai.duagenai.design.data.ConversationsUiState
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Agent home's Dua AI orb FAB, hero card, voice entry, new chat, mode toggle, and search/empty states. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class HomeScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var duaAiOpens = 0
    private var voiceOpens = 0

    private fun home(dark: Boolean, orbState: DuaOrbState = DuaOrbState.Idle, orbExpanded: Boolean = false) {
        compose.setContent {
            DuaGenAITheme(darkTheme = dark) {
                HomeScreen(
                    mode = HomeMode.Agent,
                    onOpenDuaAiChat = { duaAiOpens++ },
                    onOpenVoiceLive = { voiceOpens++ },
                    orbState = orbState,
                    orbExpanded = orbExpanded,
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
        val store = ai.duagenai.design.data.ChatTranscriptStore()
        val uuid = "123e4567-e89b-12d3-a456-426614174000"
        store.setFailed(uuid, true)
        assertEquals(setOf(uuid), store.failedChats.value)
        store.setFailed(uuid, false)
        assertEquals(emptySet<String>(), store.failedChats.value)
    }

    @Test
    fun tapOnOrbOpensDuaAi() {
        home(dark = false)
        compose.onNodeWithTag("home_orb_fab").assertIsDisplayed().performClick()
        compose.waitForIdle()
        assertEquals(1, duaAiOpens)
        assertEquals(0, voiceOpens)
    }

    @Test
    fun longPressOnOrbOpensVoiceLive() {
        home(dark = false)
        compose.onNodeWithTag("home_orb_fab").performTouchInput { longClick() }
        compose.waitForIdle()
        assertEquals(0, duaAiOpens)
        assertEquals(1, voiceOpens)
    }

    @Test
    fun rendersInLightMode() {
        home(dark = false)
        compose.onNodeWithTag("home_hero_card").assertIsDisplayed()
        compose.onNodeWithTag("home_orb_fab").assertIsDisplayed()
    }

    @Test
    fun rendersInDarkModeWithExpandedPill() {
        home(dark = true, orbState = DuaOrbState.Thinking, orbExpanded = true)
        compose.onNodeWithTag("home_hero_card").assertIsDisplayed()
        compose.onNodeWithTag("home_orb_fab").assertIsDisplayed()
        compose.onNodeWithText("Thinking...", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun duaModeHasNoOrb() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) { HomeScreen(mode = HomeMode.Dua) }
        }
        compose.onNodeWithTag("home_orb_fab").assertDoesNotExist()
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
    fun `tapping voice entry in Dua mode triggers onOpenVoiceLive`() {
        var voiceOpened = false
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(
                    mode = HomeMode.Dua,
                    onOpenVoiceLive = { voiceOpened = true },
                )
            }
        }
        compose.waitForIdle()

        val voiceCd = compose.activity.getString(R.string.chat_voice_input_cd)
        compose.onNodeWithContentDescription(voiceCd)
            .assertIsDisplayed()
            .performClick()

        assertTrue(voiceOpened)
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
    fun `Dua home shows recent Dua AI threads and opens one`() {
        var opened: Pair<String, String>? = null

        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(
                    mode = HomeMode.Dua,
                    conversationsState = ConversationsUiState.Loaded(
                        listOf(
                            ConversationItem(id = "t1", title = "Trip plan", lastMessagePreview = "Day one is Goa"),
                            ConversationItem(id = "t2", title = "Other agent chat", agentId = "agent-x"),
                        ),
                    ),
                    onOpenListedChat = { id, title -> opened = id to title },
                )
            }
        }
        compose.waitForIdle()

        compose.onNodeWithText(compose.activity.getString(R.string.dua_home_recent_title)).assertIsDisplayed()
        compose.onNodeWithText("Other agent chat").assertDoesNotExist()
        compose.onNodeWithText("Trip plan").assertIsDisplayed().performClick()
        assertEquals("t1" to "Trip plan", opened)
    }

    @Test
    fun `Dua home hides the recent threads card when there are none`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(mode = HomeMode.Dua, conversationsState = ConversationsUiState.Loaded(emptyList()))
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText(compose.activity.getString(R.string.dua_home_recent_title)).assertDoesNotExist()
    }

    @Test
    fun `Dua home Today suggestion sends its sentence as a new Dua message`() {
        val sent = mutableListOf<String>()

        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(mode = HomeMode.Dua, onSendDuaMessage = { sent += it })
            }
        }
        compose.waitForIdle()

        compose.onNodeWithText(compose.activity.getString(R.string.dua_home_today_title)).performScrollTo().assertIsDisplayed()
        val sentence = compose.activity.getString(R.string.dua_home_today_first)
        compose.onNodeWithText(sentence).performScrollTo().performClick()
        assertEquals(listOf(sentence), sent)
    }

    @Test
    fun `Dua home pills and Make rail open their screens`() {
        var tasks = false
        var make = false
        var computers = false
        var voice = false
        val created = mutableListOf<String>()

        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(
                    mode = HomeMode.Dua,
                    onOpenTasks = { tasks = true },
                    onOpenMake = { make = true },
                    onOpenComputers = { computers = true },
                    onOpenVoiceLive = { voice = true },
                    onOpenCreate = { created += it },
                )
            }
        }
        compose.waitForIdle()

        compose.onNodeWithText(compose.activity.getString(R.string.dua_bar_tasks)).performClick()
        compose.onNodeWithText(compose.activity.getString(R.string.dua_bar_make)).performClick()
        compose.onNodeWithText(compose.activity.getString(R.string.dua_bar_computers)).performClick()
        compose.onNodeWithText(compose.activity.getString(R.string.dua_home_pill_voice)).performClick()
        assertTrue(tasks && make && computers && voice)

        compose.onNodeWithText(compose.activity.getString(R.string.dua_home_make_title)).assertIsDisplayed()
        compose.onNodeWithText(compose.activity.getString(R.string.quick_actions_document)).performClick()
        assertEquals(listOf("document"), created)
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

        compose.onNodeWithText(compose.activity.getString(R.string.home_tab_chats))
            .assertIsDisplayed()
            .performClick()

        assertEquals(listOf(HomeTab.Chats), selected)
    }

    @Test
    fun `Dua home top bar avatar opens Me and agents icon opens Agents`() {
        var meOpened = false
        val selected = mutableListOf<HomeTab>()

        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeScreen(
                    mode = HomeMode.Dua,
                    userName = "Fareed",
                    onOpenMe = { meOpened = true },
                    onSelectTab = { selected += it },
                )
            }
        }
        compose.waitForIdle()

        compose.onNodeWithContentDescription(compose.activity.getString(R.string.home_tab_me))
            .assertIsDisplayed()
            .performClick()
        assertTrue(meOpened)

        // The dock also has an "Agents" tab with a text label, so match the icon by description only.
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.home_tab_agents))
            .assertIsDisplayed()
            .performClick()
        assertEquals(listOf(HomeTab.Managed), selected)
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
}
