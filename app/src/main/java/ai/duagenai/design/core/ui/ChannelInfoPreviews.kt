package ai.duagenai.design.core.ui

import ai.duagenai.design.core.data.ChannelRule
import ai.duagenai.design.core.data.ChatChannel
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview

@Preview(name = "Everything hub", showBackground = true, widthDp = 411, heightDp = 891)
@Composable
private fun ChannelInfoPreview() =
    DuaGenAITheme(darkTheme = false) {
        ChannelInfoContent(
            channel = ChatChannel(id = "e", title = "Everything", icon = "everything", everything = true),
            rules =
                ChannelRulesState.Loaded(
                    listOf(
                        ChannelRule("1", "Only important mails, skip ads"),
                        ChannelRule("2", "Update me every morning at 8"),
                    ),
                ),
            deleteFailed = false,
            onDeleteRule = {},
            onRetry = {},
        )
    }
