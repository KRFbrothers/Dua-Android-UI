package ai.duagenai.design.core.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import androidx.activity.ComponentActivity
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Text-only buttons use the accent text colour, which stays readable on a card in both themes. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class DuaTextButtonTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `the dark label is emerald and readable on a card`() = assertLabel(true, Color(0xFF52C488))

    @Test
    fun `the light label is forest green and readable on a card`() = assertLabel(false, Color(0xFF14452F))

    private fun assertLabel(
        dark: Boolean,
        expected: Color,
    ) {
        var label = Color.Unspecified
        var card = Color.Unspecified
        compose.setContent {
            DuaGenAITheme(darkTheme = dark) {
                card = MaterialTheme.colorScheme.surface
                DuaTextButton(onClick = {}) {
                    label = LocalContentColor.current
                    Text("Done")
                }
            }
        }
        compose.runOnIdle {
            assertEquals(expected, label)
            val (low, high) = listOf(label.luminance(), card.luminance()).sorted()
            assertTrue((high + 0.05f) / (low + 0.05f) >= 4.5f)
        }
    }
}
