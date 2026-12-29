package ai.duagenai.design.core.ui

import ai.duagenai.design.core.common.DuaFeatures
import ai.duagenai.design.core.common.circle
import ai.duagenai.design.core.data.ChatChannel
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Button
import androidx.compose.material3.DrawerValue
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
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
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
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
@Config(sdk = [34])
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
    ) {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                CompositionLocalProvider(LocalTasksAttention provides tasksAttention) {
                    SidebarDrawer(
                        signedIn = true,
                        onSelect = onSelect,
                        onOpenProfile = {},
                        userName = "Asha",
                        channels = channels,
                        onOpenChannel = onOpenChannel,
                        onNewChannel = onNewChannel,
                        onOpenEverything = onOpenEverything,
                    )
                }
            }
        }
    }

    @Test
    fun `drawer lists the canvas rows and no history or search`() {
        drawer()
        compose.onNodeWithTag("drawer_title").assertTextEquals("Dua Gen AI")
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Make"))
        compose.onNodeWithText("Make").assertExists()
        // Computers is in the dock (owner decision 28 Dec 2026).
        compose.onNodeWithText("Computers").assertDoesNotExist()
        // Tasks have one way in, the Everything Hub (owner decision 22 Dec 2026).
        compose.onNodeWithText("Tasks").assertDoesNotExist()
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
    fun `the channel tree shows Everything on top, then channels and their group`() {
        drawer(channels = channels)
        compose.onNodeWithTag("drawer_channel_everything").assertExists()
        compose.onNodeWithText("Tasks and canvases").assertExists()
        compose.onNodeWithText("Email checker").assertExists()
        compose.onNodeWithText("Important mails only").assertExists()
        compose.onNodeWithTag("drawer_channel_group_Work").assertTextEquals("WORK")
        compose.onNodeWithText("Design").assertExists()
        compose.onNodeWithText("Coding").assertExists()
        // The rows sit below the channels in the same LazyColumn.
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Make"))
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

    @Test
    fun `the Everything card opens the hub and its arrow folds the channels away`() {
        var opened = 0
        drawer(channels = channels, onOpenEverything = { opened++ })
        compose.onNodeWithTag("drawer_channel_everything").performClick()
        compose.waitForIdle()
        assertEquals(1, opened)
        compose.onNodeWithText("Email checker").assertExists()

        compose.onNodeWithTag("drawer_channels_fold").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("3 channels hidden").assertExists()
        compose.onNodeWithText("Email checker").assertDoesNotExist()
        compose.onNodeWithTag("drawer_channels_fold").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Email checker").assertExists()
        assertEquals(1, opened)
    }

    /** The Everything Hub is not in the dock, so its card says when a task waits for the owner. */
    @Test
    fun `the Everything card has a dot while a task needs the owner`() {
        drawer(channels = channels, tasksAttention = true)
        compose.onNodeWithTag("drawer_everything_dot", useUnmergedTree = true).assertExists()
        compose.onNodeWithContentDescription("Everything, Needs you").assertExists()
    }

    @Test
    fun `the New channel row ends the channel tree`() {
        var asked = 0
        drawer(channels = channels, onNewChannel = { asked++ })
        // The row sits below the small test window; its own click action is what a tap runs.
        compose
            .onNodeWithTag("drawer_new_channel_button")
            .assertTextEquals("New channel")
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(1, asked)
    }

    @Test
    fun `without channels only the Everything card is left, and it still opens the hub`() {
        var opened = 0
        drawer(onOpenEverything = { opened++ })
        compose.onNodeWithTag("drawer_channel_everything").performClick()
        compose.waitForIdle()
        assertEquals(1, opened)
        compose.onNodeWithTag("drawer_everything_dot", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("drawer_channels_fold").assertDoesNotExist()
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
}
