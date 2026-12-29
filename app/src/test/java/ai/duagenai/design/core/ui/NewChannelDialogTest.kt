package ai.duagenai.design.core.ui

import ai.duagenai.design.core.data.NewChatChannel
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Dua-Duet `NewChannelDialog` port: Create needs a name, the picker sets icon and colour, a failure shows. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h1400dp")
class NewChannelDialogTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun dialog(
        failed: Boolean = false,
        onCreate: (NewChatChannel) -> Unit = {},
    ) {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                NewChannelDialog(onDismiss = {}, onCreate = onCreate, failed = failed)
            }
        }
        compose.waitForIdle()
    }

    // A dialog is its own window; the semantics click is what the control publishes there.
    private fun click(tag: String) {
        compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }

    @Test
    fun createNeedsAName() {
        dialog()
        compose.onNodeWithTag("new_channel_create_button").assertIsNotEnabled()
        compose.onNodeWithTag("new_channel_name_input").performTextInput("Email checker")
        compose.onNodeWithTag("new_channel_create_button").assertIsEnabled()
    }

    @Test
    fun createSendsTheTrimmedDraftWithThePickedIconAndColour() {
        val made = mutableListOf<NewChatChannel>()
        dialog(onCreate = { made += it })
        compose.onNodeWithTag("new_channel_name_input").performTextInput("  Email checker ")
        click("new_channel_change_icon_button")
        click("channel_icon_mail")
        click("channel_color_blue")
        compose.onNodeWithTag("channel_icon_mail").assertIsSelected()
        compose.onNodeWithTag("channel_color_blue").assertIsSelected()
        compose.onNodeWithTag("new_channel_group_input").performTextInput(" Work ")
        compose.onNodeWithTag("new_channel_purpose_input").performTextInput("Important mails only")
        click("new_channel_create_button")
        assertEquals(
            listOf(
                NewChatChannel(
                    title = "Email checker",
                    group = "Work",
                    icon = "mail",
                    color = "blue",
                    subtitle = "Important mails only",
                ),
            ),
            made,
        )
    }

    @Test
    fun aBlankGroupIsNoGroup() {
        val made = mutableListOf<NewChatChannel>()
        dialog(onCreate = { made += it })
        compose.onNodeWithTag("new_channel_name_input").performTextInput("Trip")
        click("new_channel_create_button")
        assertEquals(listOf(NewChatChannel(title = "Trip")), made)
    }

    @Test
    fun aFailedCreateSaysSo() {
        dialog(failed = true)
        compose.onNodeWithTag("new_channel_error").assertExists()
    }
}
