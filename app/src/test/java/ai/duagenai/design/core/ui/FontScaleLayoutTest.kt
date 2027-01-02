package ai.duagenai.design.core.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.feature.agentprofile.ui.ConversationRow
import ai.duagenai.design.feature.agentprofile.ui.DuaAgentOverviewScreen
import ai.duagenai.design.feature.agentprofile.ui.rememberAgentColors
import ai.duagenai.design.feature.home.ui.DuaAiHeroCard
import ai.duagenai.design.feature.login.ui.LoginRoute
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Verifies WCAG 2.2 SC 1.4.4 (Resize Text) layout behavior across all nine audited
 * component families at both 100% (1.0f) and 200% (2.0f) font scale.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h1400dp-xxhdpi")
class FontScaleLayoutTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Composable
    private fun ScaledTheme(
        fontScale: Float,
        content: @Composable () -> Unit,
    ) {
        val base = LocalDensity.current
        CompositionLocalProvider(
            LocalDensity provides Density(density = base.density, fontScale = fontScale),
        ) {
            DuaGenAITheme(darkTheme = false) {
                content()
            }
        }
    }

    private fun assertApprox(
        expected: Dp,
        actual: Dp,
        label: String,
        tolerance: Dp = 1.dp,
    ) {
        val diff = kotlin.math.abs((actual - expected).value)
        assertTrue(
            "$label expected ~$expected (±$tolerance) but was $actual",
            diff <= tolerance.value,
        )
    }

    private fun assertContainedVertically(
        outer: DpRect,
        inner: DpRect,
        label: String,
    ) {
        assertTrue(
            "$label top (${inner.top}) clipped above container top (${outer.top})",
            inner.top >= outer.top - 0.5.dp,
        )
        assertTrue(
            "$label bottom (${inner.bottom}) clipped below container bottom (${outer.bottom})",
            inner.bottom <= outer.bottom + 0.5.dp,
        )
    }

    private fun assertStackedWithoutOverlap(
        upper: DpRect,
        lower: DpRect,
        label: String,
    ) {
        assertTrue(
            "$label overlapped: upper.bottom (${upper.bottom}) > lower.top (${lower.top})",
            upper.bottom <= lower.top + 0.5.dp,
        )
    }

    // 1. DuaAiHeroCard
    @Test
    fun duaAiHeroCard_keeps72dpAtDefaultAndExpandsAt200Percent() {
        val subtitle = compose.activity.getString(R.string.dua_ai_hero_subtitle)
        var scale by mutableFloatStateOf(1.0f)
        compose.setContent {
            Box(Modifier.width(360.dp)) {
                ScaledTheme(scale) {
                    DuaAiHeroCard(onClick = {})
                }
            }
        }
        compose.waitForIdle()

        val card100 = compose.onNodeWithTag("home_hero_card").getUnclippedBoundsInRoot()
        assertApprox(72.dp, card100.height, "DuaAiHeroCard at 1.0f")

        scale = 2.0f
        compose.waitForIdle()

        val card200 = compose.onNodeWithTag("home_hero_card").getUnclippedBoundsInRoot()
        val title200 = compose.onNodeWithTag("home_hero_title", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val sub200 = compose.onNodeWithText(subtitle, useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue("DuaAiHeroCard should grow > 72.dp at 2.0f, was ${card200.height}", card200.height > 72.dp)
        assertStackedWithoutOverlap(title200, sub200, "DuaAiHeroCard title vs subtitle")
        assertContainedVertically(card200, title200, "DuaAiHeroCard title")
        assertContainedVertically(card200, sub200, "DuaAiHeroCard subtitle")
    }

    // 2. DuaSegmentedControl
    @Test
    fun duaSegmentedControl_keeps48dpAtDefaultAndExpandsAt200Percent() {
        val segments =
            listOf(
                DuaSegment(label = "Active", testTag = "seg_active"),
                DuaSegment(label = "Completed", testTag = "seg_completed"),
            )
        var scale by mutableFloatStateOf(1.0f)
        compose.setContent {
            Box(Modifier.width(240.dp)) {
                ScaledTheme(scale) {
                    DuaSegmentedControl(
                        segments = segments,
                        selectedIndex = 1,
                        onSelect = {},
                        modifier = Modifier.testTag("segmented_control"),
                    )
                }
            }
        }
        compose.waitForIdle()

        val bounds100 = compose.onNodeWithTag("segmented_control").getUnclippedBoundsInRoot()
        assertApprox(48.dp, bounds100.height, "DuaSegmentedControl at 1.0f")

        scale = 2.0f
        compose.waitForIdle()

        val bounds200 = compose.onNodeWithTag("segmented_control").getUnclippedBoundsInRoot()
        val textBounds = compose.onNodeWithText("Completed", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val cellBounds = compose.onNodeWithTag("seg_completed").getUnclippedBoundsInRoot()
        assertTrue(
            "DuaSegmentedControl should expand > 48.dp at 2.0f, was ${bounds200.height}",
            bounds200.height > 48.dp,
        )
        assertTrue("Segment touch target must remain >= 48.dp, was ${cellBounds.height}", cellBounds.height >= 48.dp)
        assertContainedVertically(bounds200, textBounds, "DuaSegmentedControl label")
    }

    // 3. DuaTitlePill
    @Test
    fun duaTitlePill_keepsMinHeightAtDefaultAndExpandsAt200Percent() {
        val title = "Dua Gen AI Personal Research Assistant"
        var scale by mutableFloatStateOf(1.0f)
        compose.setContent {
            Box(Modifier.width(160.dp)) {
                ScaledTheme(scale) {
                    DuaTitlePill(
                        modifier = Modifier.testTag("title_pill"),
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }
            }
        }
        compose.waitForIdle()

        val bounds100 = compose.onNodeWithTag("title_pill").getUnclippedBoundsInRoot()
        assertApprox(48.dp, bounds100.height, "DuaTitlePill at 1.0f")

        scale = 2.0f
        compose.waitForIdle()

        val bounds200 = compose.onNodeWithTag("title_pill").getUnclippedBoundsInRoot()
        val textBounds = compose.onNodeWithText(title, useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue(
            "DuaTitlePill should expand > 48.dp at 2.0f, was ${bounds200.height} (text=$textBounds)",
            bounds200.height > 48.dp,
        )
        assertContainedVertically(bounds200, textBounds, "DuaTitlePill label")
    }

    // 4. ComposerChip
    @Test
    fun composerChip_keeps48dpTouchTargetAtDefaultAndExpandsAt200Percent() {
        val promptsLabel = compose.activity.getString(R.string.chat_prompts_chip)
        var scale by mutableFloatStateOf(1.0f)
        compose.setContent {
            Box(Modifier.width(360.dp)) {
                ScaledTheme(scale) {
                    ChatBar(
                        value = "Hello",
                        onAgentModeClick = {},
                        onSkillsClick = {},
                    )
                }
            }
        }
        compose.waitForIdle()

        val chip100 = compose.onNodeWithText(promptsLabel).getUnclippedBoundsInRoot()
        assertApprox(48.dp, chip100.height, "ComposerChip touch target at 1.0f")

        scale = 2.0f
        compose.waitForIdle()

        val chip200 = compose.onNodeWithText(promptsLabel).getUnclippedBoundsInRoot()
        val label200 = compose.onNodeWithText(promptsLabel, useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue(
            "ComposerChip should remain >= 48.dp and grow beyond 40.dp inner cap at 2.0f, was ${chip200.height}",
            chip200.height >= 48.dp,
        )
        assertContainedVertically(chip200, label200, "ComposerChip label")
    }

    // 5. LoginScreen primary buttons
    @Test
    fun loginButtons_keep52dpAtDefaultAndExpandWithoutOverlapAt200Percent() {
        val googleText = compose.activity.getString(R.string.sign_in_google)
        val emailText = compose.activity.getString(R.string.login_email_action)
        var scale by mutableFloatStateOf(1.0f)

        compose.setContent {
            ScaledTheme(scale) {
                LoginRoute(onAuthenticated = {})
            }
        }
        compose.waitForIdle()

        val google100 = compose.onNodeWithTag("login_google_button").getUnclippedBoundsInRoot()
        val email100 = compose.onNodeWithTag("login_email_button").getUnclippedBoundsInRoot()
        assertApprox(52.dp, google100.height, "Google login button at 1.0f")
        assertApprox(52.dp, email100.height, "Email login button at 1.0f")

        scale = 2.0f
        compose.waitForIdle()

        val google200 = compose.onNodeWithTag("login_google_button").getUnclippedBoundsInRoot()
        val email200 = compose.onNodeWithTag("login_email_button").getUnclippedBoundsInRoot()
        val googleLabel = compose.onNodeWithText(googleText, useUnmergedTree = true).getUnclippedBoundsInRoot()
        val emailLabel = compose.onNodeWithText(emailText, useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue(
            "Google login button should expand > 52.dp at 2.0f, was ${google200.height}",
            google200.height > 52.dp,
        )
        assertTrue("Email login button should expand > 52.dp at 2.0f, was ${email200.height}", email200.height > 52.dp)
        assertContainedVertically(google200, googleLabel, "Google login button label")
        assertContainedVertically(email200, emailLabel, "Email login button label")
        assertStackedWithoutOverlap(google200, email200, "Google vs Email login buttons")
    }

    // 6. NewChannelDialog action buttons
    @Test
    fun newChannelDialogButtons_keep48dpAtDefaultAndExpandAt200Percent() {
        val changeIconText = compose.activity.getString(R.string.new_channel_change_icon)
        val cancelText = compose.activity.getString(R.string.new_channel_cancel)
        val createText = compose.activity.getString(R.string.new_channel_create)
        var scale by mutableFloatStateOf(1.0f)

        compose.setContent {
            ScaledTheme(scale) {
                NewChannelDialog(onDismiss = {}, onCreate = {})
            }
        }
        compose.waitForIdle()

        assertApprox(
            48.dp,
            compose.onNodeWithTag("new_channel_change_icon_button").getUnclippedBoundsInRoot().height,
            "Change Icon at 1.0f",
        )
        assertApprox(
            48.dp,
            compose.onNodeWithTag("new_channel_cancel_button").getUnclippedBoundsInRoot().height,
            "Cancel at 1.0f",
        )
        assertApprox(
            48.dp,
            compose.onNodeWithTag("new_channel_create_button").getUnclippedBoundsInRoot().height,
            "Create at 1.0f",
        )

        scale = 2.0f
        compose.waitForIdle()

        val changeBtn = compose.onNodeWithTag("new_channel_change_icon_button").getUnclippedBoundsInRoot()
        val cancelBtn = compose.onNodeWithTag("new_channel_cancel_button").getUnclippedBoundsInRoot()
        val createBtn = compose.onNodeWithTag("new_channel_create_button").getUnclippedBoundsInRoot()

        val changeLabel = compose.onNodeWithText(changeIconText, useUnmergedTree = true).getUnclippedBoundsInRoot()
        val cancelLabel = compose.onNodeWithText(cancelText, useUnmergedTree = true).getUnclippedBoundsInRoot()
        val createLabel = compose.onNodeWithText(createText, useUnmergedTree = true).getUnclippedBoundsInRoot()

        assertTrue(
            "Change Icon button must remain >= 48.dp at 2.0f, was ${changeBtn.height}",
            changeBtn.height >= 48.dp,
        )
        assertTrue("Cancel button must remain >= 48.dp at 2.0f, was ${cancelBtn.height}", cancelBtn.height >= 48.dp)
        assertTrue("Create button must remain >= 48.dp at 2.0f, was ${createBtn.height}", createBtn.height >= 48.dp)

        assertContainedVertically(changeBtn, changeLabel, "Change Icon label")
        assertContainedVertically(cancelBtn, cancelLabel, "Cancel label")
        assertContainedVertically(createBtn, createLabel, "Create label")
    }

    // 7. ConversationRow
    @Test
    fun conversationRow_keeps54dpAtDefaultAndStacksWithoutOverlapAt200Percent() {
        var scale by mutableFloatStateOf(1.0f)
        compose.setContent {
            Box(Modifier.width(360.dp).testTag("conversation_row")) {
                ScaledTheme(scale) {
                    ConversationRow(
                        c = rememberAgentColors(),
                        title = "Quarterly planning",
                        subtitle = "Summary of action items",
                        time = "10:15 AM",
                        onClick = {},
                        avatar = { DuaMark(size = 40.dp) },
                    )
                }
            }
        }
        compose.waitForIdle()

        val row100 = compose.onNodeWithTag("conversation_row").getUnclippedBoundsInRoot()
        assertApprox(54.dp, row100.height, "ConversationRow at 1.0f")

        scale = 2.0f
        compose.waitForIdle()

        val row200 = compose.onNodeWithTag("conversation_row").getUnclippedBoundsInRoot()
        val title200 = compose.onNodeWithText("Quarterly planning", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val subtitle200 =
            compose.onNodeWithText("Summary of action items", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue("ConversationRow should expand > 54.dp at 2.0f, was ${row200.height}", row200.height > 54.dp)
        assertStackedWithoutOverlap(title200, subtitle200, "ConversationRow title vs subtitle")
        assertContainedVertically(row200, title200, "ConversationRow title")
        assertContainedVertically(row200, subtitle200, "ConversationRow subtitle")
    }

    // 8. Agent Overview Card
    @Test
    fun agentOverviewCard_keeps208dpAtDefaultAndFlowsWithoutOverlapAt200Percent() {
        val idText = compose.activity.getString(R.string.agent_overview_id_not_set)
        val descText = compose.activity.getString(R.string.dua_ai_pinned_subtitle)
        val urlText = compose.activity.getString(R.string.agent_overview_url_not_set)
        val shareText = compose.activity.getString(R.string.agent_share)
        val editText = compose.activity.getString(R.string.agent_overview_edit_profile)
        val viewProfileText = compose.activity.getString(R.string.agent_overview_view_public_profile)
        var scale by mutableFloatStateOf(1.0f)

        compose.setContent {
            ScaledTheme(scale) {
                DuaAgentOverviewScreen(
                    agentName = "Research Agent",
                    onShare = {},
                    onEditProfile = {},
                    onViewPublicProfile = {},
                )
            }
        }
        compose.waitForIdle()

        val card100 = compose.onNodeWithTag("agent_overview_card").getUnclippedBoundsInRoot()
        assertApprox(208.dp, card100.height, "Agent Overview card at 1.0f")

        scale = 2.0f
        compose.waitForIdle()

        val card200 = compose.onNodeWithTag("agent_overview_card").getUnclippedBoundsInRoot()
        val idBounds = compose.onNodeWithText(idText, useUnmergedTree = true).getUnclippedBoundsInRoot()
        val nameBounds = compose.onNodeWithText("Research Agent", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val descBounds = compose.onNodeWithText(descText, useUnmergedTree = true).getUnclippedBoundsInRoot()
        val urlBounds = compose.onNodeWithText(urlText, useUnmergedTree = true).getUnclippedBoundsInRoot()
        val shareBounds = compose.onNodeWithText(shareText, useUnmergedTree = true).getUnclippedBoundsInRoot()
        val editBounds = compose.onNodeWithText(editText, useUnmergedTree = true).getUnclippedBoundsInRoot()
        val viewProfileBounds =
            compose.onNodeWithText(viewProfileText, useUnmergedTree = true).getUnclippedBoundsInRoot()

        assertTrue("Agent Overview card should expand > 208.dp at 2.0f, was ${card200.height}", card200.height > 208.dp)
        assertStackedWithoutOverlap(idBounds, nameBounds, "Overview ID vs Name")
        assertStackedWithoutOverlap(nameBounds, descBounds, "Overview Name vs Description")
        assertStackedWithoutOverlap(descBounds, urlBounds, "Overview Description vs URL")
        assertStackedWithoutOverlap(shareBounds, editBounds, "Overview Share vs Edit Profile")
        assertContainedVertically(card200, idBounds, "Overview ID")
        assertContainedVertically(card200, editBounds, "Overview Edit Profile")
        assertContainedVertically(card200, viewProfileBounds, "Overview View Public Profile")
    }

    // 9. Quick Actions sheet
    @Test
    fun quickActionSheet_tilesShareOneRowAtDefaultAndStandTwoInARowAt200Percent() {
        var scale by mutableFloatStateOf(1.0f)
        compose.setContent {
            Box(Modifier.width(360.dp)) {
                ScaledTheme(scale) {
                    QuickActionSheetContent(onOpenSkills = {}, onOpenMcp = {}, onDismiss = {})
                }
            }
        }
        compose.waitForIdle()

        fun bounds(label: String) = compose.onNodeWithContentDescription(label).getUnclippedBoundsInRoot()

        for (tile in listOf("Photos", "Videos", "Files")) {
            assertApprox(bounds("Camera").top, bounds(tile).top, "$tile at 1.0f")
        }
        assertApprox(88.dp, bounds("Camera").height, "Camera at 1.0f")
        assertApprox(60.dp, bounds("Create").height, "Create at 1.0f")
        assertStackedWithoutOverlap(bounds("Files"), bounds("Create"), "Files vs Create")

        scale = 2.0f
        compose.waitForIdle()

        assertApprox(bounds("Camera").top, bounds("Photos").top, "Photos at 2.0f")
        assertApprox(bounds("Videos").top, bounds("Files").top, "Files at 2.0f")
        assertStackedWithoutOverlap(bounds("Camera"), bounds("Videos"), "Camera vs Videos")
        val create = bounds("Create")
        val name = compose.onNodeWithText("Create", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val summary =
            compose.onNodeWithText("Image, document, slides", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertStackedWithoutOverlap(name, summary, "Create vs its line")
        assertContainedVertically(create, summary, "Create's line")
    }
}
