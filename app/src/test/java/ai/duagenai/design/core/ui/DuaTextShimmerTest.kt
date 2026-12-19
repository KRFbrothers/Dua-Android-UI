package ai.duagenai.design.core.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The shimmer label ported from Dua-Duet keeps its text and is a polite live region. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class DuaTextShimmerTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val politeLiveRegion =
        SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)

    @Test
    fun `sweep label shows its text as a polite live region`() {
        compose.setContent { DuaGenAITheme { DuaTextShimmer(text = LABEL) } }
        compose.onNodeWithText(LABEL).assert(politeLiveRegion)
    }

    private companion object {
        const val LABEL = "Thinking"
    }
}
