package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.core.common.AGENT_CHAT_ID
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.Message
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import kotlinx.coroutines.launch

/**
 * PREVIEW-ONLY fixture for Agent's thread — the conversation the pinned card
 * opens, written to Agent's role from the product model: the user asks for
 * work, Agent reports what it did across the agents it manages.
 *
 * It seeds nothing in the real app: [ChatScreen] starts every thread empty
 * and only the @Previews pass this list, so a design preview shows a
 * conversation instead of a blank canvas.
 */
internal val agentThread =
    listOf(
        Message.User(
            "I need the Q3 launch handled across our workspace agents.",
            "9:31 AM",
        ),
        Message.Agent(
            "I've split that across three agents. Welcome to your workspace! Task tracking, research, and documentation pipelines are active.",
            "9:31 AM",
        ),
        Message.User("Can you monitor the project goals and keep the team updated?", "9:33 AM"),
        Message.Agent(
            "Workspace monitoring is active. I will track progress and deliver updates directly to this channel.",
            "9:34 AM",
        ),
    )

/** PREVIEW-ONLY fixture for an ordinary thread. See [agentThread]. */
internal val sampleThread =
    listOf(
        Message.User(
            "Hello! What tools and capabilities are available in this workspace?",
            "9:38 AM",
        ),
        Message.Agent(
            "Welcome to your workspace agent! You can create documents, websites, code, and automate workflows via the + menu.",
            "9:38 AM",
        ),
        Message.User("Can we integrate our team skills and MCP tools here?", "9:40 AM"),
        Message.Agent(
            "Yes, Skills and MCP Tools are fully integrated and accessible directly from the composer below.",
            "9:41 AM",
        ),
    )

@Preview(name = "Chat — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun ChatLight() =
    DuaGenAITheme(darkTheme = false) {
        ChatScreen(chatId = SAMPLE_CHAT_ID, chatTitle = "Webpage Developer", seed = sampleThread)
    }

@Preview(name = "Chat — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun ChatDark() =
    DuaGenAITheme(darkTheme = true) {
        ChatScreen(chatId = SAMPLE_CHAT_ID, chatTitle = "Webpage Developer", seed = sampleThread)
    }

@Preview(name = "Agent chat — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun AgentChatLight() =
    DuaGenAITheme(darkTheme = false) {
        ChatScreen(chatId = AGENT_CHAT_ID, chatTitle = AGENT_CHAT_TITLE, seed = agentThread)
    }

@Preview(name = "Agent chat — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun AgentChatDark() =
    DuaGenAITheme(darkTheme = true) {
        ChatScreen(chatId = AGENT_CHAT_ID, chatTitle = AGENT_CHAT_TITLE, seed = agentThread)
    }

@Preview(name = "Chat Empty State — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun ChatEmptyStateLightPreview() =
    DuaGenAITheme(darkTheme = false) {
        ChatScreen(chatId = SAMPLE_CHAT_ID, chatTitle = "Webpage Developer", seed = emptyList())
    }

@Preview(name = "Chat Empty State — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun ChatEmptyStateDarkPreview() =
    DuaGenAITheme(darkTheme = true) {
        ChatScreen(chatId = SAMPLE_CHAT_ID, chatTitle = "Webpage Developer", seed = emptyList())
    }
