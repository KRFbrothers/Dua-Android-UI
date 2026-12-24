package ai.duagenai.design.feature.agentcatalog.ui

import ai.duagenai.design.core.data.AgentsDataSource
import ai.duagenai.design.core.data.AgentsRepository
import ai.duagenai.design.core.data.InMemoryAgentsDataSource
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.TeamTemplate
import ai.duagenai.design.core.model.TeamTemplateAgent
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Dua-Duet `MultiAgentTeamCard`: Create pill, "N agents" roster toggle and tag pills. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class TeamTemplateCardDuetTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private class Source(private val inner: InMemoryAgentsDataSource = InMemoryAgentsDataSource()) : AgentsDataSource by inner {
        override suspend fun fetchTeamTemplates(): List<TeamTemplate> = listOf(
            TeamTemplate(
                slug = "launch-crew",
                name = "Launch crew",
                description = "Plan and ship a launch",
                category = "marketing",
                tags = listOf("launch"),
                agents = listOf(TeamTemplateAgent("copy-writer", "Copy Writer"), TeamTemplateAgent("budget-coach", "Budget Coach")),
            ),
            TeamTemplate(
                slug = "broken-team",
                name = "Broken team",
                agents = listOf(TeamTemplateAgent("gone", "Gone", available = false)),
            ),
        )
    }

    @Test
    fun theRosterPillShowsTheAgentsInOrderAndCreateCalls() {
        val created = mutableListOf<String>()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                TeamTemplatesList(repository = AgentsRepository(Source()), onCreate = { created += it.slug })
            }
        }
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasTestTag("team_template_card_launch-crew")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("2 agents", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("launch", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("team_roster_launch-crew").assertDoesNotExist()

        compose.onNodeWithTag("team_roster_toggle_launch-crew").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithTag("team_roster_launch-crew").assertExists()
        compose.onNodeWithText("1. Copy Writer", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("2. Budget Coach", useUnmergedTree = true).assertExists()

        compose.onNodeWithTag("team_create_broken-team").assertIsNotEnabled()
        compose.onNodeWithTag("team_create_launch-crew").assertIsEnabled().performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(listOf("launch-crew"), created)
    }

    @Test
    fun theCategoryStripFiltersTheCards() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                TeamTemplatesList(repository = AgentsRepository(Source()), onCreate = {})
            }
        }
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasTestTag("team_template_card_launch-crew")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("team_dept_chip_all").assertIsSelected()
        compose.onNodeWithTag("team_template_card_broken-team").assertExists()

        compose.onNodeWithTag("team_dept_chip_marketing").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithTag("team_dept_chip_marketing").assertIsSelected()
        compose.onNodeWithTag("team_template_card_launch-crew").assertExists()
        compose.onNodeWithTag("team_template_card_broken-team").assertDoesNotExist()

        compose.onNodeWithTag("team_dept_chip_all").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithTag("team_template_card_broken-team").assertExists()
    }
}
