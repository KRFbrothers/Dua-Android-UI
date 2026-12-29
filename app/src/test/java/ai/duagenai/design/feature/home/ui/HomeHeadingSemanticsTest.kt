package ai.duagenai.design.feature.home.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.data.ConversationsUiState
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.ConversationItem
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Verifies heading semantics and preserved interactive roles on HomeScreen and EverythingHubScreen headers. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class HomeHeadingSemanticsTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val isHeadingMatcher = SemanticsMatcher.expectValue(SemanticsProperties.Heading, Unit)
    private val isButtonMatcher = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
    private val hasClickAction = SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick)

    @Test
    fun collapsibleSectionHeadersExposeHeadingButtonAndExpandedState() {
        val expandedState = compose.activity.getString(R.string.home_section_expanded)
        val collapsedState = compose.activity.getString(R.string.home_section_collapsed)
        val conversations =
            listOf(
                ConversationItem(id = "c1", title = "Alpha thread", pinned = true),
                ConversationItem(id = "c2", title = "Regular thread", pinned = false),
            )
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                AgentHomeList(
                    conversationsState = ConversationsUiState.Loaded(conversations),
                    filteredConversations = conversations,
                )
            }
        }
        compose.waitForIdle()

        val pinnedHeader = compose.onNode(hasText("Pinned", substring = true))
        pinnedHeader
            .assert(isHeadingMatcher)
            .assert(isButtonMatcher)
            .assert(hasClickAction)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, expandedState))

        pinnedHeader.performClick()
        compose.waitForIdle()
        pinnedHeader.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, collapsedState))

        val chatsHeader = compose.onNode(hasText("Chats", substring = true))
        chatsHeader
            .assert(isHeadingMatcher)
            .assert(isButtonMatcher)
            .assert(hasClickAction)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, expandedState))
    }

    @Test
    fun homeFilterSheetTitleExposesHeading() {
        val title = compose.activity.getString(R.string.home_filter_title)
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                HomeFilterSheetContent(
                    filter = HomeFilter.All,
                    onFilterChange = {},
                    onClear = {},
                    onDone = {},
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText(title).assert(isHeadingMatcher)
    }

    @Test
    fun everythingHubTitleAndClickableSectionHeadersExposeHeading() {
        var openedTasks = 0
        var openedSpace = 0
        val hubTitle = compose.activity.getString(R.string.everything_hub_title)
        val allTasksTitle = compose.activity.getString(R.string.channel_hub_all_tasks)
        val canvasesTitle = compose.activity.getString(R.string.channel_hub_artifacts)
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                EverythingHubScreen(
                    tasks = emptyList(),
                    onBack = {},
                    onOpenTasks = { openedTasks++ },
                    onOpenTask = {},
                    onOpenArtifact = {},
                    onOpenSearch = {},
                    onOpenSpace = { openedSpace++ },
                    onOpenAgents = {},
                    onAsk = {},
                    onAttach = {},
                    onOpenVoiceLive = {},
                    bottomBar = {},
                )
            }
        }
        compose.waitForIdle()

        compose.onNodeWithText(hubTitle).assert(isHeadingMatcher)

        val allTasksNode = compose.onNode(hasText(allTasksTitle, substring = true))
        allTasksNode
            .assert(isHeadingMatcher)
            .assert(isButtonMatcher)
            .assert(hasClickAction)
            .performClick()

        val canvasesNode = compose.onNode(hasText(canvasesTitle, substring = true))
        canvasesNode
            .assert(isHeadingMatcher)
            .assert(isButtonMatcher)
            .assert(hasClickAction)
            .performClick()

        compose.waitForIdle()
        assertEquals(1, openedTasks)
        assertEquals(1, openedSpace)
    }
}
