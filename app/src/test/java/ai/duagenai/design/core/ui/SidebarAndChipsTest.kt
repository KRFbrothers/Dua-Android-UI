package ai.duagenai.design.core.ui

import ai.duagenai.design.core.common.DuaFeatures
import ai.duagenai.design.core.common.circle
import ai.duagenai.design.core.data.ChatChannel
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Button
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Screen files that had no test of their own (audit M7): the drawer rows
 * and footer, the quick-action chips, and the two 48dp touch-target helpers
 * (AGENTS.md 6.13).
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class SidebarAndChipsTest {
    // These tests exercise parts hidden for now in the app (owner decision 14 Dec 2026),
    // so every hidden part is shown here; DuaFeaturesTest checks the app defaults.
    @Before
    fun showHiddenParts() = DuaFeatures.showAllForTests()

    @After
    fun resetHiddenParts() = DuaFeatures.resetForTests()

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun drawer(
        onSelect: (DrawerDestination) -> Unit = {},
        channels: List<ChatChannel> = emptyList(),
        onOpenChannel: (ChatChannel) -> Unit = {},
        onNewChannel: () -> Unit = {},
        onOpenEverything: () -> Unit = {},
        tasksAttention: Boolean = false,
        signedIn: Boolean = true,
        channelsLoadEnded: Boolean = false,
        onRetryChannels: () -> Unit = {},
        onSignIn: () -> Unit = {},
    ) {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                CompositionLocalProvider(LocalTasksAttention provides tasksAttention) {
                    SidebarDrawer(
                        signedIn = signedIn,
                        onSelect = onSelect,
                        onOpenProfile = {},
                        userName = "Asha",
                        channels = channels,
                        onOpenChannel = onOpenChannel,
                        onNewChannel = onNewChannel,
                        onOpenEverything = onOpenEverything,
                        channelsLoadEnded = channelsLoadEnded,
                        onRetryChannels = onRetryChannels,
                        onSignIn = onSignIn,
                    )
                }
            }
        }
    }

    @Test
    fun `drawer lists the canvas rows and no history or search`() {
        drawer()
        compose.onNodeWithTag("drawer_title").assertTextEquals("Dua")
        // Everything, then the places, top to bottom (owner decisions 30 Dec 2026 and 2 Jan 2027).
        val tops =
            listOf("Everything", "Tasks", "Next Actions", "Schedule", "Notifications", "Make", "Channels").map {
                compose
                    .onNodeWithText(it)
                    .fetchSemanticsNode()
                    .boundsInRoot.top
            }
        assertEquals(tops.sorted(), tops)
        // Computers is in the dock (owner decision 28 Dec 2026).
        compose.onNodeWithText("Computers").assertDoesNotExist()
        compose.onNodeWithText("Friend groups").assertDoesNotExist()
        compose.onNodeWithText("HISTORY").assertDoesNotExist()
        compose.onNodeWithText("No conversations yet").assertDoesNotExist()
        compose.onNodeWithContentDescription("Search").assertDoesNotExist()
        compose.onNodeWithText("Me").assertDoesNotExist()
    }

    @Test
    fun `the footer avatar opens Me and the circle starts a new chat`() {
        val picked = mutableListOf<DrawerDestination>()
        drawer(onSelect = { picked += it })
        compose.onNodeWithText("A").assertExists()
        compose.onNodeWithContentDescription("Open Me").performClick()
        compose.onNodeWithContentDescription("Start a new chat").performClick()
        compose.waitForIdle()
        assertEquals(listOf(DrawerDestination.Me, DrawerDestination.NewChat), picked)
    }

    private val channels =
        listOf(
            ChatChannel(id = "e1", title = "Everything", icon = "everything", everything = true),
            ChatChannel(
                id = "m1",
                title = "Email checker",
                icon = "mail",
                color = "blue",
                subtitle = "Important mails only",
            ),
            ChatChannel(id = "d1", title = "Design", icon = "design", group = "Work"),
            ChatChannel(id = "c1", title = "Coding", icon = "code", group = "Work"),
        )

    @Test
    fun `the list shows Everything on top, then channels and their group`() {
        drawer(channels = channels)
        compose.onNodeWithTag("drawer_channel_everything").assertExists()
        compose.onNodeWithText("Tasks and canvases").assertExists()
        compose.onNodeWithText("Email checker").assertExists()
        compose.onNodeWithText("Important mails only").assertExists()
        compose.onNodeWithTag("drawer_channel_group_Work").assertTextEquals("Work")
        compose.onNodeWithText("Design").assertExists()
        compose.onNodeWithText("Coding").assertExists()
        compose.onNodeWithText("Make").assertExists()
    }

    @Test
    fun `a channel row opens that channel and Everything has no chat button`() {
        val opened = mutableListOf<String>()
        drawer(channels = channels, onOpenChannel = { opened += it.id })
        compose.onNodeWithTag("drawer_channel_d1").performClick()
        compose.onNodeWithTag("drawer_open_everything").assertDoesNotExist()
        compose.onNodeWithContentDescription("Open Everything chat").assertDoesNotExist()
        compose.waitForIdle()
        assertEquals(listOf("d1"), opened)
    }

    /** The arrow that folded the channels away is gone (owner decision 30 Dec 2026). */
    @Test
    fun `the Everything row opens the hub and the channels never fold away`() {
        var opened = 0
        drawer(channels = channels, onOpenEverything = { opened++ })
        compose.onNodeWithTag("drawer_channel_everything").performClick()
        compose.waitForIdle()
        assertEquals(1, opened)
        compose.onNodeWithTag("drawer_channels_fold").assertDoesNotExist()
        compose.onNodeWithText("Email checker").assertExists()
    }

    /** The dot is on Tasks alone, not on Everything as well (owner decision 2 Jan 2027). */
    @Test
    fun `the Tasks row has a dot while a task needs the owner`() {
        drawer(channels = channels, tasksAttention = true)
        compose.onAllNodesWithTag("drawer_tasks_dot", useUnmergedTree = true).assertCountEquals(1)
        compose.onNodeWithContentDescription("Tasks, Needs you").assertExists()
        compose.onNodeWithTag("drawer_channel_everything").assertContentDescriptionEquals("Everything")
    }

    @Test
    fun `the plus beside Channels makes a new channel`() {
        var asked = 0
        drawer(channels = channels, onNewChannel = { asked++ })
        compose
            .onNodeWithTag("drawer_new_channel_button")
            .assertContentDescriptionEquals("New channel")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        compose.waitForIdle()
        assertEquals(1, asked)
    }

    @Test
    fun `without channels there is no plus, and Everything still opens the hub`() {
        var opened = 0
        drawer(onOpenEverything = { opened++ })
        compose.onNodeWithTag("drawer_channel_everything").performClick()
        compose.waitForIdle()
        assertEquals(1, opened)
        compose.onNodeWithTag("drawer_tasks_dot", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("drawer_new_channel_button").assertDoesNotExist()
    }

    @Test
    fun `Make selects, and the deleted Code and Soon rows are gone`() {
        val picked = mutableListOf<DrawerDestination>()
        drawer(onSelect = { picked += it })
        compose.onNodeWithText("Make").performClick()
        compose.waitForIdle()
        assertEquals(listOf(DrawerDestination.Make), picked)
        listOf("Code", "Library", "Images", "Videos", "Meetings").forEach {
            compose.onNodeWithText(it).assertDoesNotExist()
        }
    }

    @Test
    fun `touchTarget48 gives a 48dp tap box without changing the drawn size`() {
        compose.setContent {
            Box(Modifier.testTag("parent")) {
                Box(
                    Modifier
                        .touchTarget48(Modifier.testTag("tap").clickable {})
                        .size(20.dp),
                )
            }
        }
        // The parent still lays out the 20dp control...
        compose.onNodeWithTag("parent").assertWidthIsEqualTo(20.dp).assertHeightIsEqualTo(20.dp)
        // ...while the tappable node is at least 48 x 48.
        compose.onNodeWithTag("tap").assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun `closed SidebarHost hides drawer from semantics and blocks Tab focus into drawer`() {
        val firstRequester = FocusRequester()
        lateinit var focusManager: FocusManager
        lateinit var inputModeManager: InputModeManager
        var drawerHasFocus = false

        compose.setContent {
            focusManager = LocalFocusManager.current
            inputModeManager = LocalInputModeManager.current
            val drawerState = rememberDrawerState(DrawerValue.Closed)
            DuaGenAITheme(darkTheme = false) {
                SidebarHost(
                    drawerState = drawerState,
                    gesturesEnabled = true,
                    drawerContent = {
                        Box(Modifier.onFocusChanged { drawerHasFocus = it.hasFocus }) {
                            SidebarDrawer(
                                signedIn = true,
                                onSelect = {},
                                onOpenProfile = {},
                                userName = "Asha",
                            )
                        }
                    },
                ) {
                    Column {
                        Button(
                            onClick = {},
                            modifier = Modifier.testTag("main_first").focusRequester(firstRequester),
                        ) { Text("First") }
                        Button(
                            onClick = {},
                            modifier = Modifier.testTag("main_second"),
                        ) { Text("Second") }
                    }
                }
            }
        }
        compose.waitForIdle()

        // Closed drawer subtree is hidden from the active accessibility semantics tree.
        assertTrue(compose.onAllNodesWithTag("drawer_title").fetchSemanticsNodes().isEmpty())
        assertTrue(compose.onAllNodesWithTag("drawer_me").fetchSemanticsNodes().isEmpty())
        assertTrue(compose.onAllNodesWithContentDescription("Start a new chat").fetchSemanticsNodes().isEmpty())

        // Tabbing through main content never enters the closed drawer.
        compose.runOnIdle {
            inputModeManager.requestInputMode(InputMode.Keyboard)
            firstRequester.requestFocus()
        }
        compose.onNodeWithTag("main_first").assertIsFocused()
        repeat(6) {
            compose.runOnIdle { focusManager.moveFocus(FocusDirection.Next) }
            assertFalse("Closed drawer must never receive keyboard focus", drawerHasFocus)
        }
    }

    @Test
    fun `open SidebarHost hides background content, focuses drawer, and confines Tab focus`() {
        val triggerRequester = FocusRequester()
        lateinit var focusManager: FocusManager
        lateinit var inputModeManager: InputModeManager
        lateinit var scope: CoroutineScope
        lateinit var drawerState: androidx.compose.material3.DrawerState
        var drawerHasFocus = false
        var mainHasFocus = false

        compose.setContent {
            focusManager = LocalFocusManager.current
            inputModeManager = LocalInputModeManager.current
            scope = rememberCoroutineScope()
            drawerState = rememberDrawerState(DrawerValue.Closed)
            DuaGenAITheme(darkTheme = false) {
                SidebarHost(
                    drawerState = drawerState,
                    gesturesEnabled = true,
                    drawerContent = {
                        Box(Modifier.onFocusChanged { drawerHasFocus = it.hasFocus }) {
                            SidebarDrawer(
                                signedIn = true,
                                onSelect = {},
                                onOpenProfile = {},
                                userName = "Asha",
                            )
                        }
                    },
                ) {
                    Column(Modifier.onFocusChanged { mainHasFocus = it.hasFocus }) {
                        Button(
                            onClick = {},
                            modifier = Modifier.testTag("main_trigger").focusRequester(triggerRequester),
                        ) { Text("Open") }
                        Button(
                            onClick = {},
                            modifier = Modifier.testTag("main_other"),
                        ) { Text("Other") }
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.runOnIdle {
            inputModeManager.requestInputMode(InputMode.Keyboard)
            triggerRequester.requestFocus()
        }
        compose.onNodeWithTag("main_trigger").assertIsFocused()

        compose.runOnIdle { scope.launch { drawerState.open() } }
        compose.waitForIdle()

        assertTrue(drawerState.isOpen)
        // Background content is hidden from the active semantics tree while drawer & close strip remain reachable.
        assertTrue(compose.onAllNodesWithTag("main_trigger").fetchSemanticsNodes().isEmpty())
        assertTrue(compose.onAllNodesWithTag("main_other").fetchSemanticsNodes().isEmpty())
        compose.onNodeWithTag("drawer_title").assertExists()
        compose.onNodeWithTag("drawer_me").assertExists()
        compose.onNodeWithContentDescription("Close navigation menu").assertExists()

        // Focus moved into the drawer and never leaks back to background content on Tab.
        assertTrue("Opening SidebarHost must move focus into drawer", drawerHasFocus)
        assertFalse("Background content must not hold focus while drawer is open", mainHasFocus)
        repeat(8) {
            compose.runOnIdle { focusManager.moveFocus(FocusDirection.Next) }
            assertFalse("Background content must never receive Tab focus while drawer is open", mainHasFocus)
        }
    }

    /** After a touch, focus on the content would land in its text field and open the soft keyboard. */
    @Test
    fun `closing the Sidebar by touch does not focus a text field`() {
        lateinit var inputModeManager: InputModeManager
        lateinit var scope: CoroutineScope
        lateinit var drawerState: androidx.compose.material3.DrawerState
        var fieldFocused = false
        compose.setContent {
            inputModeManager = LocalInputModeManager.current
            scope = rememberCoroutineScope()
            drawerState = rememberDrawerState(DrawerValue.Closed)
            DuaGenAITheme(darkTheme = false) {
                SidebarHost(
                    drawerState = drawerState,
                    gesturesEnabled = true,
                    drawerContent = { SidebarDrawer(signedIn = true, onSelect = {}, onOpenProfile = {}) },
                ) {
                    BasicTextField(
                        state = rememberTextFieldState(),
                        modifier = Modifier.onFocusChanged { fieldFocused = it.isFocused },
                    )
                }
            }
        }
        compose.waitForIdle()
        assertEquals(InputMode.Touch, inputModeManager.inputMode)

        compose.runOnIdle { scope.launch { drawerState.open() } }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Close navigation menu").performClick()
        compose.waitForIdle()
        assertTrue(drawerState.isClosed)
        assertFalse("the text field must not take focus", fieldFocused)
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `SidebarHost Back and Escape close the drawer and restore focus to main content`() {
        val triggerRequester = FocusRequester()
        lateinit var inputModeManager: InputModeManager
        lateinit var scope: CoroutineScope
        lateinit var drawerState: androidx.compose.material3.DrawerState

        compose.setContent {
            inputModeManager = LocalInputModeManager.current
            scope = rememberCoroutineScope()
            drawerState = rememberDrawerState(DrawerValue.Closed)
            DuaGenAITheme(darkTheme = false) {
                SidebarHost(
                    drawerState = drawerState,
                    gesturesEnabled = true,
                    drawerContent = {
                        SidebarDrawer(
                            signedIn = true,
                            onSelect = {},
                            onOpenProfile = {},
                            userName = "Asha",
                        )
                    },
                ) {
                    Column {
                        Button(
                            onClick = {},
                            modifier = Modifier.testTag("main_trigger").focusRequester(triggerRequester),
                        ) { Text("Open") }
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.runOnIdle {
            inputModeManager.requestInputMode(InputMode.Keyboard)
            triggerRequester.requestFocus()
        }
        compose.onNodeWithTag("main_trigger").assertIsFocused()

        // Open, then dismiss with system Back -> focus restores to main_trigger.
        compose.runOnIdle { scope.launch { drawerState.open() } }
        compose.waitForIdle()
        assertTrue(drawerState.isOpen)
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        assertTrue(drawerState.isClosed)
        compose.onNodeWithTag("main_trigger").assertIsFocused()

        // Open again, then dismiss with Escape -> focus restores to main_trigger.
        compose.runOnIdle { scope.launch { drawerState.open() } }
        compose.waitForIdle()
        assertTrue(drawerState.isOpen)
        compose.onRoot().performKeyInput { pressKey(Key.Escape) }
        compose.waitForIdle()
        assertTrue(drawerState.isClosed)
        compose.onNodeWithTag("main_trigger").assertIsFocused()
    }

    @Test
    fun `Tasks, Next Actions, Schedule and Notifications select their places`() {
        val picked = mutableListOf<DrawerDestination>()
        drawer(onSelect = { picked += it })
        listOf("Tasks", "Next Actions", "Schedule", "Notifications").forEach {
            compose.onNodeWithText(it).performClick()
        }
        compose.waitForIdle()
        assertEquals(
            listOf(
                DrawerDestination.Tasks,
                DrawerDestination.NextActions,
                DrawerDestination.Schedule,
                DrawerDestination.Notifications,
            ),
            picked,
        )
    }

    @Test
    fun `the first read of the channels shows placeholders, not an empty list`() {
        drawer()
        compose.onNodeWithContentDescription("Loading channels…").assertExists()
        compose.onNodeWithTag("drawer_channels_error").assertDoesNotExist()
        compose.onNodeWithTag("drawer_channels_empty").assertDoesNotExist()
    }

    @Test
    fun `channels that could not load say so and Retry reads them again`() {
        var retried = 0
        drawer(channelsLoadEnded = true, onRetryChannels = { retried++ })
        compose.onNodeWithText("Your channels could not load.").assertExists()
        compose.onNodeWithTag("drawer_channels_loading").assertDoesNotExist()
        compose.onNodeWithContentDescription("Retry loading channels").performClick()
        compose.waitForIdle()
        assertEquals(1, retried)
    }

    @Test
    fun `signed out the channels give way to Go to sign in`() {
        var asked = 0
        drawer(signedIn = false, channelsLoadEnded = true, onSignIn = { asked++ })
        compose.onNodeWithText("Your channels show here once you sign in.").assertExists()
        compose.onNodeWithTag("drawer_channels_error").assertDoesNotExist()
        compose.onNodeWithTag("drawer_new_channel_button").assertDoesNotExist()
        compose.onNodeWithText("Go to sign in").performClick()
        compose.waitForIdle()
        assertEquals(1, asked)
    }

    @Test
    fun `with only Everything the owner is told how to make the first channel`() {
        drawer(channels = channels.take(1), channelsLoadEnded = true)
        compose.onNodeWithText("No channels yet. Tap + to make the first one.").assertExists()
        compose.onNodeWithTag("drawer_new_channel_button").assertExists()
    }

    /** Rows that scroll away end under the name pill, never beside it. */
    @Test
    fun `scrolled rows stay below the name pill`() {
        val many = channels + List(20) { ChatChannel(id = "x$it", title = "Channel $it") }
        drawer(channels = many)
        val pill = compose.onNodeWithTag("drawer_title").fetchSemanticsNode().boundsInRoot
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Channel 19"))
        compose.onNodeWithText("Channel 19").assertExists()
        val list = compose.onNode(hasScrollToNodeAction()).fetchSemanticsNode().boundsInRoot
        assertTrue("the list must start at or below the pill", list.top >= pill.bottom)
    }

    @Test
    fun `channelTint meets WCAG AA non-text contrast in light theme`() = assertChannelTintContrast(darkTheme = false)

    @Test
    fun `channelTint meets WCAG AA non-text contrast in dark theme`() = assertChannelTintContrast(darkTheme = true)

    private fun assertChannelTintContrast(darkTheme: Boolean) {
        val resolved = LinkedHashMap<String, Color>()
        var unknownTint: Color? = null
        var capturedScheme: ColorScheme? = null
        compose.setContent {
            DuaGenAITheme(darkTheme = darkTheme) {
                capturedScheme = MaterialTheme.colorScheme
                CHANNEL_COLOR_KEYS.forEach { key ->
                    resolved[key] = channelTint(key)
                }
                unknownTint = channelTint("unknown")
            }
        }
        compose.waitForIdle()
        val colorScheme = requireNotNull(capturedScheme)
        assertEquals(
            "darkTheme=$darkTheme unknown key falls back to onSurfaceVariant",
            colorScheme.onSurfaceVariant,
            unknownTint,
        )
        assertNotEquals(
            "darkTheme=$darkTheme green stays distinct from clay",
            resolved.getValue("clay"),
            resolved.getValue("green"),
        )
        for (key in CHANNEL_COLOR_KEYS) {
            val tint = resolved.getValue(key)
            val pillBg = tint.copy(alpha = CHANNEL_TILE_ALPHA).compositeOver(colorScheme.background)
            val pillContrast = contrastRatio(tint, pillBg)
            assertTrue(
                "darkTheme=$darkTheme key=$key pill contrast=$pillContrast below 3.0:1",
                pillContrast >= 3.0f,
            )
            val surfaceContrast = contrastRatio(tint, colorScheme.surface)
            assertTrue(
                "darkTheme=$darkTheme key=$key surface contrast=$surfaceContrast below 3.0:1",
                surfaceContrast >= 3.0f,
            )
        }
    }

    private fun contrastRatio(
        first: Color,
        second: Color,
    ): Float {
        val (low, high) = listOf(first.luminance(), second.luminance()).sorted()
        return (high + 0.05f) / (low + 0.05f)
    }
}
