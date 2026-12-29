package ai.duagenai.design.feature.agentprofile.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.TeamilyShapes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

// ---------------------------------------------------------------------------
// Previews — light + dark for each approved SVG (390 × 844)
// ---------------------------------------------------------------------------

@Preview(name = "Agent 01 · Profile — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun Agent01ProfileLight() = DuaGenAITheme(darkTheme = false) { DuaAgentProfileScreen() }

@Preview(name = "Agent 01 · Profile — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun Agent01ProfileDark() = DuaGenAITheme(darkTheme = true) { DuaAgentProfileScreen() }

@Preview(name = "Agent 02 · Profile scrolled — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun Agent02ProfileScrolledLight() =
    DuaGenAITheme(darkTheme = false) { DuaAgentProfileScreen(initialScrollToEnd = true) }

@Preview(name = "Agent 02 · Profile scrolled — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun Agent02ProfileScrolledDark() =
    DuaGenAITheme(darkTheme = true) { DuaAgentProfileScreen(initialScrollToEnd = true) }

@Preview(name = "Agent 03 · More sheet — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun Agent03MoreSheetLight() =
    DuaGenAITheme(darkTheme = false) { DuaAgentProfileScreen(initialSheetOpen = true) }

@Preview(name = "Agent 03 · More sheet — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun Agent03MoreSheetDark() = DuaGenAITheme(darkTheme = true) { DuaAgentProfileScreen(initialSheetOpen = true) }

@Preview(name = "Agent 04 · Skills expanded — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun Agent04SkillsExpandedLight() =
    DuaGenAITheme(darkTheme = false) { DuaAgentProfileScreen(initialSkillsExpanded = true, initialScrollToEnd = true) }

@Preview(name = "Agent 04 · Skills expanded — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun Agent04SkillsExpandedDark() =
    DuaGenAITheme(darkTheme = true) { DuaAgentProfileScreen(initialSkillsExpanded = true, initialScrollToEnd = true) }

@Preview(name = "Agent 07 · Agent workspace — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun Agent07AgentWorkspaceLight() = DuaGenAITheme(darkTheme = false) { DuaAgentWorkspaceScreen() }

@Preview(name = "Agent 07 · Agent workspace — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun Agent07AgentWorkspaceDark() = DuaGenAITheme(darkTheme = true) { DuaAgentWorkspaceScreen() }

@Preview(name = "Agent 08 · Overview — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun Agent08OverviewLight() = DuaGenAITheme(darkTheme = false) { DuaAgentOverviewScreen() }

@Preview(name = "Agent 08 · Overview — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun Agent08OverviewDark() = DuaGenAITheme(darkTheme = true) { DuaAgentOverviewScreen() }

@Preview(name = "Agent 09 · Artifacts — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun Agent09ArtifactsLight() = DuaGenAITheme(darkTheme = false) { DuaAgentArtifactsScreen() }

@Preview(name = "Agent 09 · Artifacts — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun Agent09ArtifactsDark() = DuaGenAITheme(darkTheme = true) { DuaAgentArtifactsScreen() }

@Preview(name = "tap48 — light", showBackground = true)
@Composable
private fun Tap48Preview() =
    DuaGenAITheme(darkTheme = false) {
        val c = rememberAgentColors()
        Box(
            modifier =
                Modifier
                    .background(c.body)
                    .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier =
                    Modifier
                        .tap48(
                            onClick = {},
                            visual =
                                Modifier
                                    .height(36.dp)
                                    .clip(TeamilyShapes.capsule)
                                    .background(c.plusFill),
                            label = stringResource(R.string.create_agent_action),
                        ).padding(horizontal = 18.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(R.string.create_agent_action),
                    style = DuaGenAITextStyles.heroTitle,
                    color = c.plusIcon,
                )
            }
        }
    }
