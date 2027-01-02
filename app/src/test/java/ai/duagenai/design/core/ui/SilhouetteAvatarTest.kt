package ai.duagenai.design.core.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.TeamilyDarkPalette
import ai.duagenai.design.core.designsystem.TeamilyLightPalette
import ai.duagenai.design.core.designsystem.TeamilyMarks
import ai.duagenai.design.core.designsystem.teamilyPalette
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Verifies [SilhouetteAvatar] defers its blink animation read to the draw phase and handles visual edge cases. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class SilhouetteAvatarTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `blink animation does not recompose SilhouetteAvatar across a full cycle`() {
        var compositions = 0
        compose.mainClock.autoAdvance = false
        try {
            compose.setContent {
                DuaGenAITheme {
                    SilhouetteAvatar(
                        silhouette = AgentSilhouette.DEFAULT,
                        fill = AgentSwatch.DEFAULT.color(teamilyPalette()),
                        size = AVATAR_SIZE_DP.dp,
                        shape = RectangleShape,
                        contentDescription = AVATAR_CD,
                        showEyes = true,
                        animateMorph = false,
                        modifier = Modifier.countCompositions { compositions++ },
                    )
                }
            }
            compose.mainClock.advanceTimeByFrame()
            assertEquals(1, compositions)

            // Step through the static hold, the blink window (3300..3540ms), and past the 3600ms cycle.
            val stepMs = 60L
            var elapsedMs = 0L
            while (elapsedMs < BLINK_CYCLE_MS + stepMs * 4) {
                compose.mainClock.advanceTimeBy(stepMs)
                compose.mainClock.advanceTimeByFrame()
                elapsedMs += stepMs
            }

            assertEquals(1, compositions)
            compose.onNodeWithContentDescription(AVATAR_CD).assertIsDisplayed()
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }

    @Test
    fun `renders without error when showEyes is false`() {
        compose.setContent {
            DuaGenAITheme {
                SilhouetteAvatar(
                    silhouette = AgentSilhouette.Pebble,
                    fill = AgentSwatch.Mint.color(teamilyPalette()),
                    size = AVATAR_SIZE_DP.dp,
                    shape = RectangleShape,
                    contentDescription = AVATAR_CD,
                    showEyes = false,
                    animateMorph = false,
                )
            }
        }
        compose.onNodeWithContentDescription(AVATAR_CD).assertIsDisplayed()
    }

    @Test
    fun `renders without error when reduced motion is enabled`() {
        val resolver = compose.activity.contentResolver
        val previous =
            Settings.Global.getFloat(
                resolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            )
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        try {
            compose.setContent {
                DuaGenAITheme {
                    SilhouetteAvatar(
                        silhouette = AgentSilhouette.Cloud,
                        fill = AgentSwatch.Cyan.color(teamilyPalette()),
                        size = AVATAR_SIZE_DP.dp,
                        shape = RectangleShape,
                        contentDescription = AVATAR_CD,
                        showEyes = true,
                        animateMorph = false,
                    )
                }
            }
            compose.onNodeWithContentDescription(AVATAR_CD).assertIsDisplayed()
        } finally {
            Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, previous)
        }
    }

    @Test
    fun `renders without error with light and dark fill colors`() {
        compose.mainClock.autoAdvance = false
        try {
            compose.setContent {
                DuaGenAITheme {
                    val palette = teamilyPalette()
                    SilhouetteAvatar(
                        silhouette = AgentSilhouette.Circle,
                        fill = AgentSwatch.Yellow.color(palette),
                        size = AVATAR_SIZE_DP.dp,
                        shape = RectangleShape,
                        contentDescription = LIGHT_AVATAR_CD,
                        showEyes = true,
                        animateMorph = false,
                    )
                    SilhouetteAvatar(
                        silhouette = AgentSilhouette.Hexagon,
                        fill = AgentSwatch.Mono.color(palette),
                        size = AVATAR_SIZE_DP.dp,
                        shape = RectangleShape,
                        contentDescription = DARK_AVATAR_CD,
                        showEyes = true,
                        animateMorph = false,
                    )
                }
            }
            compose.mainClock.advanceTimeByFrame()
            compose.onNodeWithContentDescription(LIGHT_AVATAR_CD).assertIsDisplayed()
            compose.onNodeWithContentDescription(DARK_AVATAR_CD).assertIsDisplayed()
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }

    @Test
    fun `silhouetteEyeColor meets WCAG AA non-text contrast for all swatches in light and dark palettes`() {
        val palettes = listOf("light" to TeamilyLightPalette, "dark" to TeamilyDarkPalette)
        for ((mode, palette) in palettes) {
            assertEquals(
                "$mode Cyan uses dark eyes",
                TeamilyLightPalette.tileInk,
                silhouetteEyeColor(AgentSwatch.Cyan.color(palette)),
            )
            assertEquals(
                "$mode Violet keeps white eyes",
                TeamilyMarks.paper,
                silhouetteEyeColor(AgentSwatch.Violet.color(palette)),
            )
            for (swatch in AgentSwatch.entries) {
                val fill = swatch.color(palette)
                val eye = silhouetteEyeColor(fill)
                val (low, high) = listOf(eye.luminance(), fill.luminance()).sorted()
                val ratio = (high + 0.05f) / (low + 0.05f)
                assertTrue(
                    "$mode swatch=${swatch.name} eye contrast=$ratio below 3.0:1",
                    ratio >= 3.0f,
                )
            }
        }
    }

    private companion object {
        const val AVATAR_SIZE_DP = 64
        const val BLINK_CYCLE_MS = 3600L
        const val AVATAR_CD = "Avatar"
        const val LIGHT_AVATAR_CD = "Light avatar"
        const val DARK_AVATAR_CD = "Dark avatar"
    }
}

private fun Modifier.countCompositions(onComposed: () -> Unit): Modifier =
    this.then(CompositionCounterElement(onComposed))

private class CompositionCounterElement(
    private val onComposed: () -> Unit,
) : ModifierNodeElement<CompositionCounterNode>() {
    override fun create(): CompositionCounterNode {
        onComposed()
        return CompositionCounterNode()
    }

    override fun update(node: CompositionCounterNode) {
        onComposed()
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "countCompositions"
    }

    // Returning false forces Layout's SetModifier to call update() on every recomposition of the
    // host composable, while draw-only invalidations never invoke SetModifier.
    override fun equals(other: Any?): Boolean = false

    override fun hashCode(): Int = System.identityHashCode(this)
}

private class CompositionCounterNode : Modifier.Node()
