package ai.duagenai.design.core.ui

import ai.duagenai.design.core.data.ChatChannel
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.PagingState
import ai.duagenai.design.feature.agentprofile.ui.DuaAgentArtifactsScreen
import ai.duagenai.design.feature.login.ui.LoginRoute
import ai.duagenai.design.feature.voice.ui.VoiceLivePhase
import ai.duagenai.design.feature.voice.ui.VoiceLiveScreen
import ai.duagenai.design.feature.voice.ui.VoiceLiveUiState
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Verifies WCAG 2.2 SC 4.1.3 (`LiveRegion`) and SC 1.1.1 (`ContentDescription`)
 * semantics on [DuaStatusMessage], [DuaLoadingIndicator], shared `core/ui`
 * helpers, and key feature screens.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h1400dp")
class DuaStatusAndLoadingPrimitivesTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val politeLiveRegion =
        SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)

    private val assertiveLiveRegion =
        SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Assertive)

    private val hasNonBlankContentDescription =
        SemanticsMatcher("has non-blank ContentDescription") { node ->
            val values = node.config.getOrElse(SemanticsProperties.ContentDescription) { emptyList() }
            values.any { it.isNotBlank() }
        }

    @Test
    fun `DuaStatusMessage defaults to Polite live region and supports Assertive`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaStatusMessage(text = "Syncing changes")
            }
        }
        compose.onNodeWithText("Syncing changes").assert(politeLiveRegion)
    }

    @Test
    fun `DuaStatusMessage exposes Assertive live region when requested`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaStatusMessage(
                    text = "Sign-in failed",
                    liveRegionMode = LiveRegionMode.Assertive,
                )
            }
        }
        compose.onNodeWithText("Sign-in failed").assert(assertiveLiveRegion)
    }

    @Test
    fun `DuaLoadingIndicator exposes non-blank contentDescription and Polite live region`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaLoadingIndicator(
                    contentDescription = "Loading items",
                    modifier = Modifier.testTag("test_spinner"),
                )
            }
        }
        compose
            .onNodeWithTag("test_spinner")
            .assert(hasNonBlankContentDescription)
            .assert(politeLiveRegion)
        compose.onNodeWithContentDescription("Loading items").assert(politeLiveRegion)
    }

    @Test
    fun `HomeShared ListLoadingState and ListErrorState expose Polite and Assertive live regions`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                Column {
                    ListLoadingState(contentDescription = "Loading chats", testTag = "list_loading")
                    ListErrorState(
                        message = "Could not load chats",
                        onRetry = {},
                        retryContentDescription = "Retry",
                        signInContentDescription = "Sign in",
                    )
                }
            }
        }
        compose
            .onNodeWithTag("list_loading")
            .assert(hasNonBlankContentDescription)
            .assert(politeLiveRegion)
        compose.onNodeWithText("Could not load chats").assert(assertiveLiveRegion)
    }

    @Test
    fun `SpaceShared skeleton and paging footer expose liveRegion and spinner contentDescription`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                Column {
                    SpaceListSkeleton()
                    SpacePagingFooter(
                        paging = PagingState(hasMore = true, nextCursor = "c1", loadingMore = true),
                        loadedCount = 10,
                        onLoadMore = {},
                        onRetry = {},
                    )
                    SpacePagingFooter(
                        paging = PagingState(hasMore = true, nextCursor = "c2", loadMoreError = "Network failed"),
                        loadedCount = 10,
                        onLoadMore = {},
                        onRetry = {},
                    )
                }
            }
        }
        compose
            .onNodeWithTag("space_list_skeleton")
            .assert(hasNonBlankContentDescription)
            .assert(politeLiveRegion)
        compose
            .onNodeWithContentDescription("Loading more items")
            .assert(hasNonBlankContentDescription)
            .assert(politeLiveRegion)
        compose.onNodeWithText("Network failed").assert(politeLiveRegion)
    }

    @Test
    fun `AgentCatalogShared and QuickSkillsSheet rows expose spinner labels and Assertive errors`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                Column {
                    AgentCatalogLoadingRow()
                    AgentCatalogErrorRow(message = "Catalog unavailable", onRetry = {})
                    LoadingRow()
                    ErrorRow(message = "Skills unavailable", onRetry = {})
                }
            }
        }
        compose
            .onNodeWithContentDescription("Loading agents")
            .assert(hasNonBlankContentDescription)
            .assert(politeLiveRegion)
        compose.onNodeWithText("Catalog unavailable").assert(assertiveLiveRegion)
        compose
            .onNodeWithContentDescription("Loading skills")
            .assert(hasNonBlankContentDescription)
            .assert(politeLiveRegion)
        compose.onNodeWithText("Skills unavailable").assert(assertiveLiveRegion)
    }

    @Test
    fun `ChannelInfoContent exposes loading spinner descriptions and Assertive errors`() {
        val channel =
            ChatChannel(
                id = "c1",
                title = "Work",
                group = "General",
                icon = "mail",
                color = "blue",
                subtitle = "Updates",
            )
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ChannelInfoContent(
                    channel = channel,
                    rules = ChannelRulesState.Loading,
                    deleteFailed = true,
                    onDeleteRule = {},
                    onRetry = {},
                    schedules = null,
                    onManageSchedules = {},
                )
            }
        }
        compose
            .onNodeWithTag("channel_info_loading")
            .assert(hasNonBlankContentDescription)
            .assert(politeLiveRegion)
        compose
            .onNodeWithTag("channel_info_schedules_loading")
            .assert(hasNonBlankContentDescription)
            .assert(politeLiveRegion)
        compose.onNodeWithTag("channel_info_delete_failed").assert(assertiveLiveRegion)
    }

    @Test
    fun `LoginScreen validation error exposes Assertive live region`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) { LoginRoute() }
        }
        compose.onNodeWithTag("login_advanced_toggle").performClick()
        compose.onNodeWithTag("login_submit_button").performClick()
        compose.onNodeWithTag("login_error_text").assert(assertiveLiveRegion)
    }

    @Test
    fun `VoiceLiveScreen status is Polite and camera permission error is Assertive`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                VoiceLiveScreen(
                    onBack = {},
                    uiState = VoiceLiveUiState(phase = VoiceLivePhase.Connecting),
                    signedIn = true,
                    audioPermission =
                        AudioPermissionState(
                            granted = true,
                            denied = false,
                            request = {},
                            requestIfUnasked = {},
                            openSettings = {},
                        ),
                    cameraPermissionDenied = true,
                )
            }
        }
        compose.onNodeWithTag("voice_live_status").assert(politeLiveRegion)
        compose
            .onNodeWithText("Allow camera access to use camera vision.")
            .assert(assertiveLiveRegion)
    }

    @Test
    fun `DuaAgentArtifactsScreen loading indicator exposes contentDescription and Polite live region`() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                DuaAgentArtifactsScreen(
                    agentName = "Dua",
                    artifacts = null,
                    onBack = {},
                    onOpen = {},
                    onNew = {},
                )
            }
        }
        compose
            .onNodeWithContentDescription("Loading canvases")
            .assert(hasNonBlankContentDescription)
            .assert(politeLiveRegion)
    }
}
