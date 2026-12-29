package ai.duagenai.design.core.designsystem

import ai.duagenai.design.core.ui.DuaMenuCircle
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/**
 * What lies under a glass button must not show through it: the button's own shadow did, as a patch.
 * A software canvas draws no elevation shadow, so a loud colour behind the button stands in for it.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class FrostedChromeBaseTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun screenPixels(): Bitmap {
        compose.waitForIdle()
        return compose.runOnIdle {
            val view = compose.activity.findViewById<ViewGroup>(android.R.id.content)
            Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
        }
    }

    private fun assertNothingShowsThrough(
        dark: Boolean,
        palette: TeamilyPalette,
    ) {
        compose.setContent {
            DuaGenAITheme(darkTheme = dark) {
                Box(Modifier.fillMaxSize().background(Color.Red), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(96.dp).frostedChromeShadow(CircleShape).background(palette.bgGlass, CircleShape))
                }
            }
        }
        val pixels = screenPixels()
        assertEquals(Color.Red.toArgb(), pixels.getPixel(2, 2))
        val expected = palette.bgGlass.compositeOver(palette.bgCanvas).toArgb()
        val centre = pixels.getPixel(pixels.width / 2, pixels.height / 2)
        for (shift in listOf(16, 8, 0)) {
            val gap = abs((expected shr shift and 0xFF) - (centre shr shift and 0xFF))
            assertEquals("channel $shift of the button's centre", 0f, gap.toFloat(), 2f)
        }
    }

    @Test
    fun lightGlassCoversWhatIsUnderIt() = assertNothingShowsThrough(dark = false, palette = TeamilyLightPalette)

    /** On the dark canvas the shadow is not visible, so a glass button without its rim melts into it. */
    @Test
    fun darkMenuCircleHasALighterEdge() {
        compose.setContent {
            DuaGenAITheme(darkTheme = true) {
                Box(
                    Modifier.fillMaxSize().background(TeamilyDarkPalette.bgCanvas),
                    contentAlignment = Alignment.Center,
                ) {
                    DuaMenuCircle(onClick = {})
                }
            }
        }
        val pixels = screenPixels()
        val y = pixels.height / 2

        fun green(x: Int) = pixels.getPixel(x, y) shr 8 and 0xFF

        val canvas = green(2)
        val edge = (0 until pixels.width).first { green(it) > canvas + 2 }
        val rim = (edge..edge + 3).maxOf { green(it) }
        assertTrue("rim $rim, fill ${green(edge + 6)}", rim >= green(edge + 6) + 8)
    }

    @Test
    fun darkGlassCoversWhatIsUnderIt() = assertNothingShowsThrough(dark = true, palette = TeamilyDarkPalette)
}
