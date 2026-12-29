package ai.duagenai.design.feature.agents.ui

import ai.duagenai.design.core.data.AGENT_KIND_PERSONAL
import ai.duagenai.design.core.data.AGENT_KIND_TEAM
import ai.duagenai.design.core.data.canCreateTeamAgents
import ai.duagenai.design.core.data.parseAgents
import ai.duagenai.design.core.data.parseSingleAgent
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.ui.AgentKindBadge
import ai.duagenai.design.feature.agentcatalog.ui.CreateAgentScreen
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Team agents (backend `kind` and `editable`): parsing, the owner check, the badge and the create switch. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class AgentKindTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `kind and editable are read from the agents list`() {
        val agents =
            parseAgents(
                """{"agents":[
              {"id":"dua-ai","name":"Dua AI","isOfficial":true},
              {"id":"agent_a","name":"Mine","kind":"personal","editable":true},
              {"id":"agent_t","name":"Shared","kind":"team","editable":false},
              {"id":"agent_old","name":"Older server"}
            ]}""",
            )
        assertFalse("official without the flag is not editable", agents[0].editable)
        assertEquals(AGENT_KIND_PERSONAL, agents[1].kind)
        assertTrue(agents[1].editable)
        assertTrue(agents[2].isTeam)
        assertFalse(agents[2].editable)
        assertEquals(AGENT_KIND_PERSONAL, agents[3].kind)
        assertTrue(agents[3].editable)
        assertEquals(AGENT_KIND_TEAM, parseSingleAgent("""{"agent":{"id":"x","name":"X","kind":"TEAM"}}""")?.kind)
    }

    @Test
    fun `the official agent is shown as Dua Gen AI unless the owner renamed it`() {
        val official = parseAgents("""{"agents":[{"id":"dua-ai","name":"Dua AI","isOfficial":true}]}""").single()
        val renamed = parseSingleAgent("""{"agent":{"id":"dua-ai","name":"Buddy","isOfficial":true}}""")
        val other = parseSingleAgent("""{"agent":{"id":"agent_a","name":"Dua AI"}}""")
        assertEquals("Dua Gen AI", official.name)
        assertEquals("Buddy", renamed?.name)
        assertEquals("Dua AI", other?.name)
    }

    @Test
    fun `only the account that may edit the official agent creates team agents`() {
        val friend = parseAgents("""{"agents":[{"id":"dua-ai","name":"Dua AI","isOfficial":true,"editable":false}]}""")
        val owner = parseAgents("""{"agents":[{"id":"dua-ai","name":"Dua AI","isOfficial":true,"editable":true}]}""")
        assertFalse(canCreateTeamAgents(friend))
        assertTrue(canCreateTeamAgents(owner))
        assertFalse(canCreateTeamAgents(emptyList()))
    }

    @Test
    fun `the badge says Team or Personal`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                Row {
                    AgentKindBadge(team = true)
                    AgentKindBadge(team = false)
                }
            }
        }
        compose.onNodeWithText("Team").assertIsDisplayed()
        compose.onNodeWithText("Personal").assertIsDisplayed()
    }

    @Test
    fun `without the owner callback there is no team switch`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) { CreateAgentScreen() }
        }
        compose.onNodeWithTag("create_agent_team").assertDoesNotExist()
    }

    @Test
    fun `the team switch sends Create to the team callback`() {
        var personal: String? = null
        var team: String? = null
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                CreateAgentScreen(
                    onCreate = { name, _, _, _ -> personal = name },
                    onCreateTeam = { name, _, _, _ -> team = name },
                )
            }
        }
        compose.onNodeWithTag("create_agent_name").performTextReplacement("Release desk")
        compose.onNodeWithTag("create_agent_team").performScrollTo().performClick()
        compose.onNodeWithText("Create").performClick()
        assertEquals("Release desk", team)
        assertNull(personal)
    }
}
