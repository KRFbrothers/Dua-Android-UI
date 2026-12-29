package ai.duagenai.design.core.data

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.AgentItem
import ai.duagenai.design.core.model.AgentLook
import ai.duagenai.design.core.ui.AVATAR_PICTURE_MAX_SIDE_PX
import ai.duagenai.design.core.ui.DuaAvatar
import ai.duagenai.design.core.ui.cachedAvatarPicture
import ai.duagenai.design.core.ui.clearAvatarPictureCache
import ai.duagenai.design.core.ui.decodeAvatarPicture
import android.graphics.Bitmap
import android.graphics.Color
import android.util.Base64
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream

/** Agent avatars: the `look:` value, how agents carry it from the backend, and that the avatar draws. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class AgentAvatarTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun clearCache() {
        clearAvatarPictureCache()
    }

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
        val agents =
            parseAgents(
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
        assertEquals(
            "look:wow.cyan",
            parseSingleAgent("""{"agent":{"id":"x","name":"X","avatar":"look:wow.cyan"}}""")?.avatar,
        )
    }

    @Test
    fun `the avatar draws a look and survives an unreadable picture`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaAvatar(
                    seed = "a",
                    size = 48.dp,
                    avatar = "look:wow.pink.crown.shades.chart",
                    modifier = Modifier.testTag("look"),
                )
                DuaAvatar(
                    seed = "b",
                    size = 48.dp,
                    avatar = "data:image/png;base64,not-a-picture",
                    modifier = Modifier.testTag("broken"),
                )
            }
        }
        compose.onNodeWithTag("look").assertIsDisplayed()
        compose.onNodeWithTag("broken").assertIsDisplayed()
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `decodeAvatarPicture downsamples oversized base64 images to bounded dimensions`() {
        val dataUri = encodeTestPngDataUri(width = 1024, height = 1024)

        val decoded = decodeAvatarPicture(dataUri)

        assertNotNull(decoded)
        assertTrue(
            "Expected width <= $AVATAR_PICTURE_MAX_SIDE_PX but got ${decoded!!.width}",
            decoded.width <= AVATAR_PICTURE_MAX_SIDE_PX,
        )
        assertTrue(
            "Expected height <= $AVATAR_PICTURE_MAX_SIDE_PX but got ${decoded.height}",
            decoded.height <= AVATAR_PICTURE_MAX_SIDE_PX,
        )
        val fullResBytes = 1024L * 1024L * 4L
        val decodedBytes = decoded.width.toLong() * decoded.height.toLong() * 4L
        assertTrue(
            "Expected downsampled byte count ($decodedBytes) to be much smaller than full-res ($fullResBytes)",
            decodedBytes <= fullResBytes / 16L,
        )
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `decodeAvatarPicture returns null for malformed or missing base64 payloads`() {
        assertNull(decodeAvatarPicture(null))
        assertNull(decodeAvatarPicture(""))
        assertNull(decodeAvatarPicture("data:image/png"))
        assertNull(decodeAvatarPicture("data:image/png;base64,"))
        assertNull(decodeAvatarPicture("data:image/png;base64,not-a-picture"))
        assertNull(
            decodeAvatarPicture(
                "data:image/png;base64,${Base64.encodeToString("plain text".toByteArray(), Base64.NO_WRAP)}",
            ),
        )
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `DuaAvatar decodes base64 pictures off the main thread and reuses LruCache entries`() {
        val dataUri = encodeTestPngDataUri(width = 512, height = 512)
        val brokenUri = "data:image/png;base64,not-a-picture"
        var showSecond by mutableStateOf(false)
        assertNull(cachedAvatarPicture(dataUri))

        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                Column {
                    DuaAvatar(seed = "img-1", size = 48.dp, avatar = dataUri, modifier = Modifier.testTag("pic-1"))
                    if (showSecond) {
                        DuaAvatar(seed = "img-2", size = 48.dp, avatar = dataUri, modifier = Modifier.testTag("pic-2"))
                    }
                    DuaAvatar(seed = "bad", size = 48.dp, avatar = brokenUri, modifier = Modifier.testTag("pic-bad"))
                }
            }
        }

        compose.waitUntil(timeoutMillis = 5_000) { cachedAvatarPicture(dataUri) != null }
        val cached = cachedAvatarPicture(dataUri)
        assertNotNull(cached)
        assertTrue(cached!!.width <= AVATAR_PICTURE_MAX_SIDE_PX)
        assertTrue(cached.height <= AVATAR_PICTURE_MAX_SIDE_PX)
        assertNull(cachedAvatarPicture(brokenUri))

        compose.onNodeWithTag("pic-1").assertIsDisplayed()
        compose.onNodeWithTag("pic-bad").assertIsDisplayed()

        // Composing a second avatar with the same key reuses the cached ImageBitmap instance.
        showSecond = true
        compose.waitForIdle()
        compose.onNodeWithTag("pic-2").assertIsDisplayed()
        assertSame(cached, cachedAvatarPicture(dataUri))
    }

    private fun encodeTestPngDataUri(
        width: Int,
        height: Int,
    ): String {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.rgb(8, 124, 69))
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        bitmap.recycle()
        return "data:image/png;base64,${Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)}"
    }
}
