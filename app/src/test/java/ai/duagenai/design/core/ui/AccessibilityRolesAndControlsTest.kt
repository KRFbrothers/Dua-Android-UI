package ai.duagenai.design.core.ui

import ai.duagenai.design.core.data.ChatChannel
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.model.ArtifactItem
import ai.duagenai.design.core.model.ArtifactVersionItem
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.model.DuaTaskState
import ai.duagenai.design.core.model.MemoryItem
import ai.duagenai.design.core.model.SavedMessage
import ai.duagenai.design.feature.agentprofile.ui.ConversationRow
import ai.duagenai.design.feature.agentprofile.ui.agentColors
import ai.duagenai.design.feature.artifacts.ui.ArtifactCard
import ai.duagenai.design.feature.artifacts.ui.ArtifactFilter
import ai.duagenai.design.feature.artifacts.ui.ArtifactRow
import ai.duagenai.design.feature.artifacts.ui.ArtifactSourceFilter
import ai.duagenai.design.feature.artifacts.ui.ArtifactVersionsSheetContent
import ai.duagenai.design.feature.artifacts.ui.FilterSheetContent
import ai.duagenai.design.feature.chat.ui.AgentBubble
import ai.duagenai.design.feature.chat.ui.UserBubble
import ai.duagenai.design.feature.home.ui.EverythingHubScreen
import ai.duagenai.design.feature.make.ui.DuaMakeScreen
import ai.duagenai.design.feature.memory.ui.MemoryCard
import ai.duagenai.design.feature.search.ui.SearchScreen
import ai.duagenai.design.feature.tasks.ui.DuaTasksScreen
import ai.duagenai.design.feature.tasks.ui.TasksLoad
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Semantics unit tests for shared controls, custom clickable rows/cards,
 * long-press labels, tab/radio groups, and non-duplicated content descriptions.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h1400dp")
class AccessibilityRolesAndControlsTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun hasRole(expected: Role) = SemanticsMatcher.expectValue(SemanticsProperties.Role, expected)

    private fun hasLongClickLabel(expected: String) =
        SemanticsMatcher("onLongClickLabel == '$expected'") { node ->
            node.config.getOrNull(SemanticsActions.OnLongClick)?.label == expected
        }

    @Test
    fun duaChipUsesToggleableForCheckboxSelectableForTabAndRadioAndClickableForButton() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                Column {
                    DuaChip(
                        label = "Saved",
                        selected = true,
                        onClick = {},
                        role = Role.Checkbox,
                        modifier = Modifier.testTag("chip_checkbox_on"),
                    )
                    DuaChip(
                        label = "Images",
                        selected = false,
                        onClick = {},
                        role = Role.Checkbox,
                        modifier = Modifier.testTag("chip_checkbox_off"),
                    )
                    DuaChip(
                        label = "All",
                        selected = true,
                        onClick = {},
                        role = Role.Tab,
                        modifier = Modifier.testTag("chip_tab"),
                    )
                    DuaChip(
                        label = "Agent",
                        selected = true,
                        onClick = {},
                        role = Role.RadioButton,
                        modifier = Modifier.testTag("chip_radio"),
                    )
                    DuaChip(
                        label = "Reply",
                        selected = false,
                        onClick = {},
                        role = Role.Button,
                        modifier = Modifier.testTag("chip_button"),
                    )
                }
            }
        }

        val checkboxOn = compose.onNodeWithTag("chip_checkbox_on")
        checkboxOn.assert(hasRole(Role.Checkbox)).assertIsOn()
        assertNull(checkboxOn.fetchSemanticsNode().config.getOrNull(SemanticsProperties.Selected))

        compose
            .onNodeWithTag("chip_checkbox_off")
            .assert(hasRole(Role.Checkbox))
            .assertIsOff()

        compose
            .onNodeWithTag("chip_tab")
            .assert(hasRole(Role.Tab))
            .assertIsSelected()

        compose
            .onNodeWithTag("chip_radio")
            .assert(hasRole(Role.RadioButton))
            .assertIsSelected()

        compose
            .onNodeWithTag("chip_button")
            .assert(hasRole(Role.Button))
    }

    @Test
    fun duaSwitchRowExposesSwitchRoleWithoutDuplicateContentDescription() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaSwitchRow(
                    title = "Notifications",
                    summary = "Daily digest",
                    checked = true,
                    onCheckedChange = {},
                    modifier = Modifier.testTag("switch_row"),
                )
            }
        }

        val node = compose.onNodeWithTag("switch_row")
        node.assert(hasRole(Role.Switch)).assertIsOn()
        val config = node.fetchSemanticsNode().config
        assertNull(config.getOrNull(SemanticsProperties.ContentDescription))
        assertEquals(
            listOf("Notifications", "Daily digest"),
            config.getOrNull(SemanticsProperties.Text)?.map { it.text },
        )
    }

    @Test
    fun hubResolvedSectionOmitsDuplicateIconCdAndTaskRowHasButtonRole() {
        val task = DuaTask(id = "r1", title = "Ship release", state = DuaTaskState.Completed, createdAtMs = 1)
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HubResolvedSection(
                    tasks = listOf(task),
                    onTaskClick = {},
                    headerTag = "resolved_header",
                    itemTagPrefix = "resolved_item_",
                )
            }
        }

        val header = compose.onNodeWithTag("resolved_header")
        header.assert(hasRole(Role.Button))
        assertNull(header.fetchSemanticsNode().config.getOrNull(SemanticsProperties.ContentDescription))
        compose
            .onNodeWithTag("resolved_header", useUnmergedTree = true)
            .assert(!hasAnyDescendant(hasContentDescription("Collapse resolved tasks")))

        compose.onNodeWithTag("resolved_item_r1").assert(hasRole(Role.Button))
    }

    @Test
    fun makeTemplateCardDecorativeAddIconHasNoRedundantContentDescription() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaMakeScreen(
                    artifacts = emptyList(),
                    onBack = {},
                    onTemplate = {},
                    onArtifact = {},
                    onNewArtifact = {},
                )
            }
        }

        compose
            .onNode(hasContentDescription("Use template:", substring = true), useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun channelInfoHubRowsAndCardsExposeButtonRole() {
        val task = DuaTask(id = "t1", title = "Audit inbox", state = DuaTaskState.Failed, createdAtMs = 1)
        val artifact =
            ArtifactItem(
                id = "a1",
                title = "Notes",
                type = "document",
                timestamp = "",
                sizeBytes = 0,
                conversationId = "c1",
            )
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ChannelInfoContent(
                    channel = ChatChannel(id = "c1", title = "Work"),
                    rules = ChannelRulesState.Loaded(emptyList()),
                    deleteFailed = false,
                    onDeleteRule = {},
                    onRetry = {},
                    tasks = listOf(task),
                    artifacts = listOf(artifact),
                    onOpenTasks = {},
                    onOpenTask = {},
                    onOpenArtifact = {},
                    onAskChannel = {},
                )
            }
        }

        compose.onNodeWithTag("channel_hub_all_tasks").assert(hasRole(Role.Button))
        compose.onNodeWithTag("channel_hub_ask_composer").assert(hasRole(Role.Button))
        compose.onNodeWithTag("channel_hub_task_t1").assert(hasRole(Role.Button))
        compose.onNodeWithTag("channel_hub_artifact_a1").assert(hasRole(Role.Button))
    }

    @Test
    fun everythingHubClickableRowsAndCardsExposeButtonRole() {
        val task = DuaTask(id = "t1", title = "Review PR", state = DuaTaskState.Failed, createdAtMs = 1)
        val artifact = ArtifactItem(id = "a1", title = "Roadmap", type = "document", timestamp = "1h", sizeBytes = 10)
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                EverythingHubScreen(
                    tasks = listOf(task),
                    onBack = {},
                    onOpenTasks = {},
                    onOpenTask = {},
                    onOpenArtifact = {},
                    onOpenSearch = {},
                    onOpenSpace = {},
                    onOpenAgents = {},
                    onAsk = {},
                    onAttach = {},
                    onOpenVoiceLive = {},
                    bottomBar = {},
                    artifacts = listOf(artifact),
                )
            }
        }

        compose.onNodeWithText("All tasks").assert(hasRole(Role.Button))
        compose.onNodeWithText("Canvases").assert(hasRole(Role.Button))
        compose.onNodeWithText("Agents").assert(hasRole(Role.Button))
        compose.onNodeWithText("Review PR").assert(hasRole(Role.Button))
        compose.onNodeWithText("Roadmap").assert(hasRole(Role.Button))
    }

    @Test
    fun tasksRowAndConversationRowExposeButtonRole() {
        val task = DuaTask(id = "t42", title = "Prepare deck", state = DuaTaskState.Queued, createdAtMs = 1)
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                Column {
                    ConversationRow(
                        c = agentColors(teamilyPalette(), dark = false),
                        title = "Morning check-in",
                        subtitle = "Summary ready",
                        time = "9:00",
                        onClick = {},
                        avatar = { Box(Modifier.size(36.dp)) },
                    )
                    DuaTasksScreen(
                        load = TasksLoad.Loaded(listOf(task)),
                        onRetry = {},
                        onAdd = {},
                        onBack = {},
                    )
                }
            }
        }

        compose.onNodeWithText("Morning check-in").assert(hasRole(Role.Button))
        compose.onNodeWithTag("task_row_t42").assert(hasRole(Role.Button))
    }

    @Test
    fun artifactFilterSheetUsesToggleableForTypesAndSelectableForSource() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                FilterSheetContent(
                    filter = ArtifactFilter.Image,
                    onFilterChange = {},
                    sourceFilter = ArtifactSourceFilter.Agent,
                    onSourceFilterChange = {},
                    onClear = {},
                    onDone = {},
                )
            }
        }

        val checkedType = compose.onNodeWithContentDescription("Filter: Images")
        checkedType
            .assert(hasRole(Role.Checkbox))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.On))
        assertNull(checkedType.fetchSemanticsNode().config.getOrNull(SemanticsProperties.Selected))

        compose
            .onNodeWithContentDescription("Filter: All")
            .assert(hasRole(Role.Checkbox))
            .assertIsOff()

        compose
            .onNodeWithContentDescription("Source: Agent")
            .assert(hasRole(Role.RadioButton))
            .assertIsSelected()
    }

    @Test
    fun artifactVersionsExposeRadioButtonAndSelectedStateInSelectableGroup() {
        val versions =
            listOf(
                ArtifactVersionItem(id = "v2", artifactId = "a1", versionNum = 2, content = "Latest"),
                ArtifactVersionItem(id = "v1", artifactId = "a1", versionNum = 1, content = "Initial"),
            )
        compose.setContent {
            var shown by remember { mutableStateOf("v2") }
            DuaGenAITheme(darkTheme = false) {
                ArtifactVersionsSheetContent(
                    versions = versions,
                    shownId = shown,
                    canRestore = true,
                    onDismiss = {},
                    onShow = { shown = it },
                    onRestore = {},
                )
            }
        }
        compose.waitForIdle()

        val v2 = compose.onNodeWithContentDescription("Show version 2")
        val v1 = compose.onNodeWithContentDescription("Show version 1")
        v2.assert(hasRole(Role.RadioButton)).assertIsSelected()
        v1.assert(hasRole(Role.RadioButton)).assertIsNotSelected()

        val parentConfig = v2.fetchSemanticsNode().parent?.config
        assertEquals(Unit, parentConfig?.getOrNull(SemanticsProperties.SelectableGroup))

        v1.performClick()
        compose.waitForIdle()
        v1.assertIsSelected()
        v2.assertIsNotSelected()
    }

    @Test
    fun combinedClickableArtifactsMemoryAndChatBubblesExposeButtonRoleAndLongClickLabel() {
        val artifact =
            ArtifactItem(id = "a1", title = "Launch plan", type = "document", timestamp = "1h", sizeBytes = 128)
        val memory =
            MemoryItem(
                id = "m1",
                title = "Coffee preference",
                summary = "Oat latte",
                timestamp = "1h",
                category = "preference",
            )
        val agentMsg = SavedMessage(who = "agent", text = "Here is the draft.", time = "10:00")
        val userMsg = SavedMessage(who = "me", text = "Please refine it.", time = "10:01")

        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                Column {
                    ArtifactRow(
                        artifact = artifact,
                        bookmarked = false,
                        onToggleBookmark = {},
                        onOpen = {},
                        onLongPress = {},
                    )
                    ArtifactCard(
                        artifact = artifact.copy(id = "a2", title = "Deck"),
                        bookmarked = false,
                        onToggleBookmark = {},
                        onOpen = {},
                        onLongPress = {},
                    )
                    MemoryCard(
                        memory = memory,
                        badge = null,
                        menuOpen = false,
                        onOpenMenu = {},
                        onMenuDismiss = {},
                        onOpen = {},
                        onEditPage = {},
                        onToggleScope = {},
                        onForget = {},
                        onDelete = {},
                        onClick = {},
                    )
                    AgentBubble(
                        msg = agentMsg,
                        title = "Dua Gen AI",
                        onRowClick = {},
                        onMoreClick = {},
                    )
                    UserBubble(
                        msg = userMsg,
                        onRowClick = {},
                        onMoreClick = {},
                    )
                }
            }
        }

        compose
            .onNodeWithContentDescription("Launch plan, document")
            .assert(hasRole(Role.Button))
            .assert(hasLongClickLabel("Open artifact options"))

        compose
            .onNodeWithContentDescription("Deck, document")
            .assert(hasRole(Role.Button))
            .assert(hasLongClickLabel("Open artifact options"))

        compose
            .onNodeWithContentDescription("Memory: Coffee preference")
            .assert(hasRole(Role.Button))
            .assert(hasLongClickLabel("Open memory options"))

        compose
            .onNodeWithText("Here is the draft.")
            .assert(hasRole(Role.Button))
            .assert(hasLongClickLabel("Open message options"))

        compose
            .onNodeWithText("Please refine it.")
            .assert(hasRole(Role.Button))
            .assert(hasLongClickLabel("Open message options"))
    }

    @Test
    fun searchScopeTabsExposeSelectableGroupAndTabRole() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                SearchScreen(results = emptyList())
            }
        }

        val tabsRow = compose.onNodeWithTag("search_tabs")
        assertEquals(Unit, tabsRow.fetchSemanticsNode().config.getOrNull(SemanticsProperties.SelectableGroup))

        compose
            .onNodeWithTag("global_search_scope_all")
            .assert(hasRole(Role.Tab))
            .assertIsSelected()

        compose
            .onNodeWithTag("global_search_scope_agents")
            .assert(hasRole(Role.Tab))
            .assertIsNotSelected()
    }
}
