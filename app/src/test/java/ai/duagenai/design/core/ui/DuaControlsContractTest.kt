package ai.duagenai.design.core.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.TeamilyDarkPalette
import ai.duagenai.design.core.designsystem.TeamilyLightPalette
import ai.duagenai.design.core.designsystem.TeamilyPalette
import ai.duagenai.design.core.designsystem.teamilyPalette
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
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
 * Verifies the shared surface and border contracts for [DuaCard] and [DuaButtonVariant.Tonal]:
 * - [DuaCard] fills with `teamilyPalette().cardFill` in both themes (for clickable and static cards).
 * - [DuaButtonVariant.Tonal] draws a 1dp `scheme.outline` (`borderStrong`) border stroke that keeps
 *   >= 3.0:1 boundary contrast on dark `#232629` cards.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class DuaControlsContractTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun screenPixels(): Bitmap {
        compose.waitForIdle()
        return compose.runOnIdle {
            val view = compose.activity.findViewById<ViewGroup>(android.R.id.content)
            Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
        }
    }

    private fun colorsClose(
        expected: Int,
        actual: Int,
        tolerance: Int = 4,
    ): Boolean =
        listOf(16, 8, 0).all { shift ->
            abs(((expected shr shift) and 0xFF) - ((actual shr shift) and 0xFF)) <= tolerance
        }

    private fun contrastRatio(
        a: Color,
        b: Color,
    ): Float {
        val (low, high) = listOf(a.luminance(), b.luminance()).sorted()
        return (high + 0.05f) / (low + 0.05f)
    }

    private fun assertDuaCardUsesCardFill(
        dark: Boolean,
        clickable: Boolean,
        palette: TeamilyPalette,
    ) {
        compose.setContent {
            DuaGenAITheme(darkTheme = dark) {
                Box(
                    modifier = Modifier.fillMaxSize().background(teamilyPalette().bgCanvas),
                    contentAlignment = Alignment.Center,
                ) {
                    DuaCard(
                        modifier = Modifier.size(width = 180.dp, height = 96.dp).testTag("contract_dua_card"),
                        onClick = if (clickable) ({}) else null,
                    ) {
                        Box(Modifier.fillMaxSize())
                    }
                }
            }
        }
        val pixels = screenPixels()
        val bounds = compose.onNodeWithTag("contract_dua_card").fetchSemanticsNode().boundsInRoot
        val cx = ((bounds.left + bounds.right) / 2f).toInt()
        val cy = ((bounds.top + bounds.bottom) / 2f).toInt()
        assertEquals(palette.cardFill.toArgb(), pixels.getPixel(cx, cy))
    }

    @Test
    fun duaCard_dark_staticUsesCardFill() =
        assertDuaCardUsesCardFill(dark = true, clickable = false, palette = TeamilyDarkPalette)

    @Test
    fun duaCard_dark_clickableUsesCardFill() =
        assertDuaCardUsesCardFill(dark = true, clickable = true, palette = TeamilyDarkPalette)

    @Test
    fun duaCard_light_staticUsesCardFill() =
        assertDuaCardUsesCardFill(dark = false, clickable = false, palette = TeamilyLightPalette)

    @Test
    fun duaCard_light_clickableUsesCardFill() =
        assertDuaCardUsesCardFill(dark = false, clickable = true, palette = TeamilyLightPalette)

    private fun assertTonalButtonDrawsOutlineBorderOnCard(
        dark: Boolean,
        palette: TeamilyPalette,
    ) {
        compose.setContent {
            DuaGenAITheme(darkTheme = dark) {
                Box(
                    modifier = Modifier.fillMaxSize().background(teamilyPalette().bgCanvas),
                    contentAlignment = Alignment.Center,
                ) {
                    DuaCard(modifier = Modifier.size(width = 240.dp, height = 120.dp)) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            DuaButton(
                                onClick = {},
                                variant = DuaButtonVariant.Tonal,
                                modifier = Modifier.size(width = 140.dp, height = 48.dp).testTag("contract_tonal_btn"),
                            ) {
                                Text("Added")
                            }
                        }
                    }
                }
            }
        }
        val pixels = screenPixels()
        val bounds = compose.onNodeWithTag("contract_tonal_btn").fetchSemanticsNode().boundsInRoot
        val midX = ((bounds.left + bounds.right) / 2f).toInt()
        val startY = (bounds.top - 2f).toInt().coerceAtLeast(0)
        val endY = (bounds.top + 3f).toInt().coerceAtMost(pixels.height - 1)
        val expectedBorder = palette.borderStrong.toArgb()
        val hasBorderPixel = (startY..endY).any { y -> colorsClose(expectedBorder, pixels.getPixel(midX, y)) }
        assertTrue(
            "Expected Tonal button top edge ($startY..$endY at x=$midX) to contain outline border $expectedBorder",
            hasBorderPixel,
        )
        assertTrue(
            "borderStrong must meet >= 3.0:1 boundary contrast against cardFill",
            contrastRatio(palette.borderStrong, palette.cardFill) >= 3.0f,
        )
    }

    @Test
    fun tonalButton_dark_drawsOutlineBorderOnCardFill() =
        assertTonalButtonDrawsOutlineBorderOnCard(dark = true, palette = TeamilyDarkPalette)

    @Test
    fun tonalButton_light_drawsOutlineBorderOnCardFill() =
        assertTonalButtonDrawsOutlineBorderOnCard(dark = false, palette = TeamilyLightPalette)
}
