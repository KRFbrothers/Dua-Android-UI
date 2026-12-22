package ai.duagenai.design.feature.search.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The 40dp scope pills keep a 48dp touch target (AGENTS.md 6.13). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class SearchPillTouchTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun everyScopePillIsAtLeast48dpTall() {
        compose.setContent { DuaGenAITheme(darkTheme = false) { SearchScreen(results = emptyList()) } }
        SearchScope.entries.forEach {
            compose.onNodeWithTag("global_search_scope_${it.name.lowercase()}").assertHeightIsAtLeast(48.dp)
        }
    }
}
