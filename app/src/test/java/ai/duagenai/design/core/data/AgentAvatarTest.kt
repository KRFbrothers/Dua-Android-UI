package ai.duagenai.design.core.data

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.ui.DuaAvatar
import androidx.activity.ComponentActivity
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import ai.duagenai.design.core.model.AgentLook
import ai.duagenai.design.core.model.AgentItem

/** Agent avatars: the `look:` value, how agents carry it from the backend, and that the avatar draws. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class AgentAvatarTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `a look encodes and parses back to itself`() {
        val look = AgentLook("wow", "pink", "crown", "shades", "chart")
        assertEquals("look:wow.pink.crown.shades.chart", look.encode())
        assertEquals(look, AgentLook.parse(look.encode()))
    }

    @Test
    fun `an unknown or missing part falls back to the default of its group`() {
        val look = AgentLook.parse("look:grumpy.sky")
        assertNotNull(look)
        assertEquals(AgentLook.MOODS.first(), look!!.mood)
        assertEquals("sky", look.background)
        assertEquals(AgentLook.HEADWEAR.first(), look.headwear)
    }

    @Test
    fun `only look values parse as a look`() {
        assertNull(AgentLook.parse(null))
        assertNull(AgentLook.parse(""))
        assertNull(AgentLook.parse("data:image/webp;base64,AAAA"))
        assertTrue(AgentLook.isPicture("data:image/webp;base64,AAAA"))
        assertFalse(AgentLook.isPicture("look:smile"))
    }

    @Test
    fun `every default look encodes to a value the backend accepts`() {
        val backend = Regex("^look:[a-z0-9_-]{1,24}(\\.[a-z0-9_-]{1,24}){0,7}$")
        for (seed in listOf("research", "new-agent", "Dua AI", "x", "agent_42")) {
            val look = AgentLook.fromSeed(seed)
            assertTrue(look.encode(), backend.matches(look.encode()))
        }
    }

    @Test
    fun `the same agent id always gets the same default look`() {
        assertEquals(AgentLook.fromSeed("research"), AgentLook.fromSeed("research"))
        assertEquals(AgentItem(id = "research", name = "R").avatarOrDefault, AgentLook.fromSeed("research").encode())
        assertEquals("look:calm.mint", AgentItem(id = "x", name = "X", avatar = "look:calm.mint").avatarOrDefault)
    }

    @Test
    fun `agents carry the avatar from the backend and an empty one means none`() {
        val agents = parseAgents(
            """{"agents":[
              {"id":"a","name":"A","avatar":"look:smile.pink.beret.none.coffee"},
              {"id":"b","name":"B","avatar":""},
              {"id":"c","name":"C","avatar":null},
              {"id":"d","name":"D"}
            ]}""",
        )
        assertEquals("look:smile.pink.beret.none.coffee", agents[0].avatar)
        assertNull(agents[1].avatar)
        assertNull(agents[2].avatar)
        assertNull(agents[3].avatar)
        assertEquals("look:wow.cyan", parseSingleAgent("""{"agent":{"id":"x","name":"X","avatar":"look:wow.cyan"}}""")?.avatar)
    }

    @Test
    fun `the avatar draws a look and survives an unreadable picture`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaAvatar(seed = "a", size = 48.dp, avatar = "look:wow.pink.crown.shades.chart", modifier = Modifier.testTag("look"))
                DuaAvatar(seed = "b", size = 48.dp, avatar = "data:image/png;base64,not-a-picture", modifier = Modifier.testTag("broken"))
            }
        }
        compose.onNodeWithTag("look").assertIsDisplayed()
        compose.onNodeWithTag("broken").assertIsDisplayed()
    }
}
