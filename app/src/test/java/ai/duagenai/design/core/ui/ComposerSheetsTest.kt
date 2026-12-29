package ai.duagenai.design.core.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.ReadingMode
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The compact agent-mode sheet: three segmented radio groups, each with its own selection. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ComposerSheetsTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var mode by mutableStateOf("Auto")
    private var thinking by mutableStateOf<String?>(null)
    private var reading by mutableStateOf(ReadingMode.Default)
    private var dark by mutableStateOf(false)

    private val modeCalls = mutableListOf<String>()
    private val thinkingCalls = mutableListOf<String?>()
    private val readingCalls = mutableListOf<ReadingMode>()

    private lateinit var modes: List<AgentModeOption>
    private lateinit var levels: List<AgentModeOption>

    private fun string(id: Int): String = compose.activity.getString(id)

    private fun option(
        id: String,
        label: Int,
        summary: Int,
    ) = AgentModeOption(id, string(label), string(summary))

    private fun show(withReadingMode: Boolean = true) {
        modes =
            listOf(
                option("Auto", R.string.chat_agent_mode_auto, R.string.chat_agent_mode_auto_summary),
                option("Instant", R.string.chat_agent_mode_instant, R.string.chat_agent_mode_instant_summary),
                option("Agentic", R.string.chat_agent_mode_agentic, R.string.chat_agent_mode_agentic_summary),
            )
        levels =
            listOf(
                option("", R.string.chat_thinking_level_auto, R.string.chat_thinking_level_auto_summary),
                option("low", R.string.chat_thinking_level_low, R.string.chat_thinking_level_low_summary),
                option("medium", R.string.chat_thinking_level_medium, R.string.chat_thinking_level_medium_summary),
                option("high", R.string.chat_thinking_level_high, R.string.chat_thinking_level_high_summary),
            )
        compose.setContent {
            DuaGenAITheme(darkTheme = dark) {
                if (withReadingMode) {
                    ComposerAgentModeSheet(
                        options = modes,
                        selected = mode,
                        onSelect = {
                            modeCalls += it
                            mode = it
                        },
                        onDismiss = {},
                        thinkingOptions = levels,
                        selectedThinkingLevel = thinking,
                        onSelectThinkingLevel = {
                            thinkingCalls += it
                            thinking = it
                        },
                        readingMode = reading,
                        onSelectReadingMode = {
                            readingCalls += it
                            reading = it
                        },
                    )
                } else {
                    ComposerAgentModeSheet(
                        options = modes,
                        selected = mode,
                        onSelect = { modeCalls += it },
                        onDismiss = {},
                        thinkingOptions = levels,
                        selectedThinkingLevel = thinking,
                        onSelectThinkingLevel = { thinkingCalls += it },
                    )
                }
            }
        }
        compose.waitForIdle()
    }

    private fun segment(label: String) = compose.onNodeWithContentDescription(label)

    private fun click(label: String) {
        segment(label).performScrollTo().performClick()
        compose.waitForIdle()
    }

    private fun assertSummary(
        options: List<AgentModeOption>,
        selectedId: String,
    ) {
        options.forEach { option ->
            if (option.id == selectedId) {
                compose.onNodeWithText(option.summary).assertIsDisplayed()
                segment(option.label).assertIsSelected()
            } else {
                compose.onNodeWithText(option.summary).assertDoesNotExist()
                segment(option.label).assertIsNotSelected()
            }
        }
    }

    @Test
    fun selectingAgentModeCallsBackAndUpdatesItsSummary() {
        show()
        assertSummary(modes, "Auto")
        for (option in listOf(modes[1], modes[2], modes[0])) {
            click(option.label)
            assertEquals(option.id, modeCalls.last())
            assertSummary(modes, option.id)
        }
        assertEquals(listOf("Instant", "Agentic", "Auto"), modeCalls)
        assertEquals(emptyList<String?>(), thinkingCalls)
        assertEquals(emptyList<ReadingMode>(), readingCalls)
    }

    @Test
    fun selectingThinkingLevelCallsBackAndUpdatesItsSummary() {
        show()
        assertSummary(levels, "")
        for (option in listOf(levels[1], levels[2], levels[3], levels[0])) {
            click(option.label)
            assertEquals(option.id.ifEmpty { null }, thinkingCalls.last())
            assertSummary(levels, option.id)
        }
        assertEquals(listOf("low", "medium", "high", null), thinkingCalls)
        assertEquals(emptyList<String>(), modeCalls)
        assertEquals(emptyList<ReadingMode>(), readingCalls)
        assertSummary(modes, "Auto")
    }

    @Test
    fun selectingReadingModeCallsBackWithEachMode() {
        show()
        val labels =
            listOf(
                ReadingMode.Compact to string(R.string.appearance_reading_compact),
                ReadingMode.Balanced to string(R.string.appearance_reading_balanced),
                ReadingMode.Calm to string(R.string.appearance_reading_calm),
            )
        compose
            .onNodeWithText(string(R.string.appearance_reading_mode))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Heading, Unit))
        segment(labels[1].second).assertIsSelected()
        for (chosen in listOf(labels[0], labels[2], labels[1])) {
            click(chosen.second)
            assertEquals(chosen.first, readingCalls.last())
            labels.forEach { other ->
                if (other.first == chosen.first) {
                    segment(other.second).assertIsSelected()
                } else {
                    segment(other.second).assertIsNotSelected()
                }
            }
        }
        assertEquals(listOf(ReadingMode.Compact, ReadingMode.Calm, ReadingMode.Balanced), readingCalls)
    }

    @Test
    fun readingModeIsHiddenWithoutItsCallback() {
        show(withReadingMode = false)
        compose.onNodeWithText(string(R.string.appearance_reading_mode)).assertDoesNotExist()
        for (id in listOf(
            R.string.appearance_reading_compact,
            R.string.appearance_reading_balanced,
            R.string.appearance_reading_calm,
        )) {
            segment(string(id)).assertDoesNotExist()
        }
        assertSummary(modes, "Auto")
        assertSummary(levels, "")
    }

    @Test
    fun everySegmentFitsANarrowPhoneInLightAndDark() {
        show()
        val labels =
            (modes + levels).map { it.label } +
                listOf(
                    R.string.appearance_reading_compact,
                    R.string.appearance_reading_balanced,
                    R.string.appearance_reading_calm,
                ).map { string(it) }
        for (isDark in listOf(false, true)) {
            dark = isDark
            for (index in levels.indices) {
                mode = modes[index % modes.size].id
                reading = ReadingMode.entries[index % ReadingMode.entries.size]
                thinking = levels[index].id.ifEmpty { null }
                compose.waitForIdle()
                labels.forEach { label ->
                    segment(label)
                        .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
                        .assertHeightIsAtLeast(48.dp)
                        .assertWidthIsAtLeast(48.dp)
                    val layouts = mutableListOf<TextLayoutResult>()
                    compose
                        .onNodeWithText(label, useUnmergedTree = true)
                        .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
                    val layout = layouts.single()
                    assertEquals("$label should stay on one line", 1, layout.lineCount)
                    assertFalse("$label is ellipsized", layout.isLineEllipsized(0))
                    assertEquals("$label is cut off", label.length, layout.getLineEnd(0, visibleEnd = true))
                }
            }
        }
    }
}
