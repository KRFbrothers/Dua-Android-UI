package ai.duagenai.design.core.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.data.ChatChannel
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Verifies TalkBack heading semantics on shared core/ui sheets, drawer, dialog, and title pill. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class HeadingSemanticsTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val isHeadingMatcher = SemanticsMatcher.expectValue(SemanticsProperties.Heading, Unit)
    private val isNotHeadingMatcher = SemanticsMatcher.keyNotDefined(SemanticsProperties.Heading)

    @Test
    fun composerMcpSheetExposesHeadingOnTitleAndSectionLabel() {
        val title = compose.activity.getString(R.string.mcp_tools_title)
        val section = compose.activity.getString(R.string.mcp_capabilities_section)
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ComposerMcpSheet(onDismiss = {})
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText(title).assert(isHeadingMatcher)
        compose.onNodeWithText(section).assert(isHeadingMatcher)
    }

    @Test
    fun composerMcpSheetRendersEmptyNoteAndTriggersRetry() {
        val emptyNote = compose.activity.getString(R.string.plugins_load_failed)
        val retryLabel = compose.activity.getString(R.string.action_retry)
        var retries = 0
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ComposerMcpSheet(
                    connectors = emptyList(),
                    emptyNote = emptyNote,
                    onRetry = { retries++ },
                    onDismiss = {},
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText(emptyNote).assertIsDisplayed()
        compose.onNodeWithText(retryLabel).assertIsDisplayed().performClick()
        assertEquals(1, retries)
    }

    @Test
    fun composerAgentModeSheetExposesHeadingOnTitleAndThinkingLevel() {
        val title = compose.activity.getString(R.string.chat_agent_mode_cd)
        val thinking = compose.activity.getString(R.string.chat_thinking_level_cd)
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ComposerAgentModeSheet(
                    options = listOf(AgentModeOption("auto", "Auto", "Balanced")),
                    selected = "auto",
                    onSelect = {},
                    onDismiss = {},
                    thinkingOptions = listOf(AgentModeOption("high", "High", "Deep reasoning")),
                    selectedThinkingLevel = "high",
                    onSelectThinkingLevel = {},
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText(title).assert(isHeadingMatcher)
        compose.onNodeWithText(thinking).assert(isHeadingMatcher)
    }

    @Test
    fun composerChatInfoSheetExposesHeadingOnTitleAndReplyLanguage() {
        val title = compose.activity.getString(R.string.chat_info_title)
        val section = compose.activity.getString(R.string.chat_reply_language)
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ComposerChatInfoSheet(
                    options = listOf(AgentModeOption("", "Auto", "Follow your language")),
                    selectedLanguage = null,
                    onSelectLanguage = {},
                    onDismiss = {},
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText(title).assert(isHeadingMatcher)
        compose.onNodeWithText(section).assert(isHeadingMatcher)
    }

    @Test
    fun quickActionSheetContentNamesItsPaneAndExposesAHeadingOnEveryPage() {
        val title = compose.activity.getString(R.string.quick_actions_title)
        val back = compose.activity.getString(R.string.back)
        val pages =
            listOf(
                compose.activity.getString(R.string.quick_actions_create),
                compose.activity.getString(R.string.quick_actions_automate),
                compose.activity.getString(R.string.quick_actions_memory),
            )
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                QuickActionSheetContent(
                    onOpenSkills = {},
                    onOpenMcp = {},
                    onDismiss = {},
                )
            }
        }
        compose.waitForIdle()
        pages.forEach { page ->
            compose.onNode(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, title)).assertExists()
            compose.onNodeWithContentDescription(page).performScrollTo().performClick()
            compose.waitForIdle()
            compose.onNode(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, page)).assertExists()
            compose.onNode(hasText(page) and isHeadingMatcher).assertExists()
            compose.onNodeWithContentDescription(back).performClick()
            compose.waitForIdle()
        }
    }

    @Test
    fun quickSkillsSheetExposesHeadingOnTitle() {
        val title = compose.activity.getString(R.string.quick_skills_title)
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                QuickSkillsSheet(state = QuickSkillsUiState(), onDismiss = {})
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText(title).assert(isHeadingMatcher)
    }

    @Test
    fun sidebarDrawerExposesHeadingOnTitleAndChannelGroupLabel() {
        val channels =
            listOf(
                ChatChannel(id = "e1", title = "Everything", icon = "everything", everything = true),
                ChatChannel(id = "d1", title = "Design", icon = "design", group = "Work"),
            )
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                SidebarDrawer(
                    signedIn = true,
                    onSelect = {},
                    onOpenProfile = {},
                    userName = "Asha",
                    channels = channels,
                    onOpenChannel = {},
                    onNewChannel = {},
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("drawer_title").assert(isHeadingMatcher)
        compose.onNodeWithTag("drawer_channel_group_Work").assert(isHeadingMatcher)
    }

    @Test
    fun newChannelDialogExposesHeadingOnTitle() {
        val title = compose.activity.getString(R.string.new_channel_title)
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                NewChannelDialog(
                    saving = false,
                    failed = false,
                    onDismiss = {},
                    onCreate = {},
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText(title).assert(isHeadingMatcher)
    }

    @Test
    fun duaTitlePillExposesHeadingOnlyWhenNonInteractiveAndOptedIn() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaTitlePill(isHeading = true) {
                    Text("Static Header")
                }
                DuaTitlePill(onClick = {}, isHeading = true) {
                    Text("Interactive Header")
                }
            }
        }
        compose.waitForIdle()
        compose.onNode(hasText("Static Header")).assert(isHeadingMatcher)
        compose
            .onNode(hasText("Interactive Header"))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assert(isNotHeadingMatcher)
    }
}
