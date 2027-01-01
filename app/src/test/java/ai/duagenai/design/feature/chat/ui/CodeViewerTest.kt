package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.ui.ChatMarkdown
import android.content.ClipboardManager
import androidx.activity.ComponentActivity
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A reply's code on the whole screen: opened from its box, wrapped at first, copied as written. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class CodeViewerTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val longLine = "val message = \"" + "one more word ".repeat(12) + "\""
    private val code = "fun greet() {\n\n    $longLine\n}"

    private fun open(dark: Boolean = false) {
        compose.setContent {
            DuaGenAITheme(darkTheme = dark) {
                // As in a chat bubble, whose text can be selected.
                SelectionContainer { ChatMarkdown(raw = "```kotlin\n$code\n```") }
            }
        }
        compose.onNodeWithContentDescription("Open code full screen").performClick()
        compose.waitForIdle()
    }

    private fun longLineHeight() =
        compose
            .onNodeWithText("    $longLine")
            .getUnclippedBoundsInRoot()
            .height.value

    @Test
    fun theBoxOpensItsCodeAndCloseGoesBack() {
        open()
        compose.onNodeWithTag("code_viewer").assertIsDisplayed()
        compose.onNodeWithTag("code_viewer_language").assertTextEquals("kotlin")
        compose.onNodeWithText("4 lines").assertIsDisplayed()
        compose.onNodeWithText("fun greet() {").assertIsDisplayed()

        compose.onNodeWithTag("code_viewer_close").assertContentDescriptionEquals("Close code").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("code_viewer").assertDoesNotExist()
        compose.onNodeWithTag("chat_code").assertIsDisplayed()
    }

    // Real text widths: without them every letter measures one pixel and no line is ever too long.
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun aLongLineWrapsUntilWrapLinesIsTurnedOff() {
        open()
        compose.onNodeWithTag("code_viewer_wrap").assertIsOn()
        val wrapped = longLineHeight()

        compose.onNodeWithTag("code_viewer_wrap").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("code_viewer_wrap").assertIsOff()
        val straight = longLineHeight()
        assertTrue("expected more than one row, was $wrapped against $straight", wrapped > straight * 1.5f)
    }

    @Test
    fun copyTakesTheCodeWithoutTheLineNumbers() {
        open(dark = true)
        compose.onNodeWithTag("code_viewer_copy").assertContentDescriptionEquals("Copy code").performClick()
        compose.runOnIdle {
            val clipboard = compose.activity.getSystemService(ClipboardManager::class.java)
            assertEquals(
                code,
                clipboard.primaryClip
                    ?.getItemAt(0)
                    ?.text
                    ?.toString(),
            )
        }
        compose.onNodeWithTag("code_viewer_copy").assertContentDescriptionEquals("Copied")
    }

    @Test
    fun theOpenButtonIsBigEnoughToTap() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) { ChatMarkdown(raw = "```\necho ok\n```") }
        }
        val bounds = compose.onNodeWithTag("chat_code_open").getUnclippedBoundsInRoot()
        assertTrue("was ${bounds.width} by ${bounds.height}", minOf(bounds.width, bounds.height).value >= 47.5f)
    }
}
