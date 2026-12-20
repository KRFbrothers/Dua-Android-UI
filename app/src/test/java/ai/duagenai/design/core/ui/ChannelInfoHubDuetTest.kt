package ai.duagenai.design.core.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.data.ChannelRule
import ai.duagenai.design.core.data.ChatChannel
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Channel info in the Dua-Duet ChannelHub look: the hero and the counted rules section. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h1400dp")
class ChannelInfoHubDuetTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun theHeroAndTheCountedRulesSectionShow() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ChannelInfoContent(
                    channel = ChatChannel(id = "c1", title = "Email checker", icon = "mail", color = "blue"),
                    rules = ChannelRulesState.Loaded(
                        listOf(ChannelRule("r1", "Only important mails"), ChannelRule("r2", "Update me at 8")),
                    ),
                    deleteFailed = false,
                    onDeleteRule = {},
                    onRetry = {},
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("channel_info_hero").assertExists()
        compose.onNodeWithText("Saved rules · 2").assertExists()
        compose.onNodeWithTag("channel_rule_r2").assertExists()
    }
}
