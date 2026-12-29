package ai.duagenai.design.feature.home.ui

import ai.duagenai.design.core.data.ConversationsUiState
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.ArtifactItem
import ai.duagenai.design.core.model.ConversationItem
import ai.duagenai.design.core.model.DuaTask
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.tooling.preview.Preview

@Preview(name = "Home Dua — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun HomeDuaLight() = DuaGenAITheme(darkTheme = false) { HomeScreen(mode = HomeMode.Dua) }

@Preview(name = "Home Dua — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun HomeDuaDark() = DuaGenAITheme(darkTheme = true) { HomeScreen(mode = HomeMode.Dua) }

private fun previewEverythingHubTasks(): List<DuaTask> =
    listOf(
        DuaTask(
            id = "p1",
            title = "Review all Dua app screens on the canvas",
            state = ai.duagenai.design.core.model.DuaTaskState.Running,
            createdAtMs = 0L,
            thoughtsSummary = "48 screens audited across Light & Warm Dark modes with frosted sage chrome.",
        ),
        DuaTask(
            id = "p2",
            title = "Verify Dua Warm 5 token contrast ratios",
            state = ai.duagenai.design.core.model.DuaTaskState.Queued,
            createdAtMs = 0L,
            thoughtsSummary = "Primary #087C45, accent ink #066A3B / #A2E4B6 checked against WCAG AA.",
        ),
        DuaTask(
            id = "p3",
            title = "Polish frosted dock & top bar rim gradients",
            state = ai.duagenai.design.core.model.DuaTaskState.Completed,
            createdAtMs = 0L,
            thoughtsSummary = "145-degree specular rim border and ambient shadow applied cleanly.",
        ),
        DuaTask(
            id = "p4",
            title = "Sync header mark SVG across light and dark",
            state = ai.duagenai.design.core.model.DuaTaskState.Queued,
            createdAtMs = 0L,
            thoughtsSummary = "Light #182B23 and Dark #F7F9F7 assets ready in Stitch export.",
        ),
        DuaTask(
            id = "p5",
            title = "Audit Tasks, Agents Chats, and Space screens",
            state = ai.duagenai.design.core.model.DuaTaskState.Queued,
            createdAtMs = 0L,
            thoughtsSummary = "Compare layout spacing, card radii, and search fields against prototype.",
        ),
    )

private fun previewEverythingHubArtifacts(): List<ArtifactItem> =
    listOf(
        ArtifactItem(
            id = "a1",
            title = "Dua app design",
            type = "Design",
            timestamp = "4 hr ago",
            sizeBytes = 0L,
            preview = "Light + Warm Dark",
        ),
        ArtifactItem(
            id = "a2",
            title = "Dua token sheet",
            type = "Sheet",
            timestamp = "1 wk ago",
            sizeBytes = 0L,
            preview = "Token matrix",
        ),
        ArtifactItem(
            id = "a3",
            title = "Design spec",
            type = "Doc",
            timestamp = "2 d ago",
            sizeBytes = 0L,
            preview = "Dua Warm 5",
        ),
    )

@Composable
private fun EverythingHubPreview() =
    EverythingHubScreen(
        tasks = previewEverythingHubTasks(),
        artifacts = previewEverythingHubArtifacts(),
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
        bottomBar = { HomeBottomNav(selected = null, onSelect = {}) },
    )

@Preview(name = "Everything Hub — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun EverythingHubLight() = DuaGenAITheme(darkTheme = false) { EverythingHubPreview() }

@Preview(name = "Everything Hub — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun EverythingHubDark() = DuaGenAITheme(darkTheme = true) { EverythingHubPreview() }

@Preview(name = "Home Agent — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun HomeAgentLight() =
    DuaGenAITheme(darkTheme = false) {
        HomeScreen(mode = HomeMode.Agent)
    }

@Preview(name = "Home Agent — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun HomeAgentDark() =
    DuaGenAITheme(darkTheme = true) {
        HomeScreen(mode = HomeMode.Agent)
    }

private val previewAgentConversations =
    listOf(
        ConversationItem(
            id = "c1",
            title = "Weekend trip planner",
            agentId = "travel-agent",
            pinned = true,
            lastMessagePreview = "Saved the itinerary and train options to Space.",
            lastMessageAt = "2m",
        ),
        ConversationItem(
            id = "c2",
            title = "Release notes draft",
            agentId = "writer-agent",
            lastMessagePreview = "Summarized PRs merged since v1.0.",
            lastMessageAt = "1h",
        ),
        ConversationItem(
            id = "c3",
            title = "Design token audit",
            agentId = "design-agent",
            lastMessagePreview = "Checked frosted glass rim opacity across light & dark.",
            lastMessageAt = "Yesterday",
        ),
    )

@Preview(name = "Home Agent — populated — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun HomeAgentPopulatedLight() =
    DuaGenAITheme(darkTheme = false) {
        HomeScreen(
            mode = HomeMode.Agent,
            conversationsState = ConversationsUiState.Loaded(previewAgentConversations),
        )
    }

@Preview(name = "Home Agent — populated — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun HomeAgentPopulatedDark() =
    DuaGenAITheme(darkTheme = true) {
        HomeScreen(
            mode = HomeMode.Agent,
            conversationsState = ConversationsUiState.Loaded(previewAgentConversations),
        )
    }

@Preview(name = "Home Agent — loading — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun HomeAgentLoadingLight() =
    DuaGenAITheme(darkTheme = false) {
        HomeScreen(mode = HomeMode.Agent, conversationsState = ConversationsUiState.Loading)
    }

@Preview(name = "Home Agent — loading — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun HomeAgentLoadingDark() =
    DuaGenAITheme(darkTheme = true) {
        HomeScreen(mode = HomeMode.Agent, conversationsState = ConversationsUiState.Loading)
    }

@Preview(name = "Home Agent — error — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun HomeAgentErrorLight() =
    DuaGenAITheme(darkTheme = false) {
        HomeScreen(
            mode = HomeMode.Agent,
            conversationsState = ConversationsUiState.Error("Could not load conversations."),
        )
    }

@Preview(name = "Home Agent — error — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun HomeAgentErrorDark() =
    DuaGenAITheme(darkTheme = true) {
        HomeScreen(
            mode = HomeMode.Agent,
            conversationsState = ConversationsUiState.Error("Could not load conversations."),
        )
    }
