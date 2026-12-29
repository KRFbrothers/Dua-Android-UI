package ai.duagenai.design.feature.nextactions.ui

import ai.duagenai.design.core.data.NEXT_ACTIONS_MEMORY_ID
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.MemoryItem
import ai.duagenai.design.core.model.PagingState
import ai.duagenai.design.core.ui.ListLoad
import ai.duagenai.design.feature.memory.ui.MemoryUiState
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import ai.duagenai.design.core.data.MemoryUiState as MemoryLoadState

/** Next Actions says "All caught up" only when every memory has loaded and none is a next action. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class NextActionsLoadTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun loadOf(
        state: MemoryUiState,
        signedIn: Boolean = true,
    ) = nextActionsLoad(state, signedIn, signInText = "sign in", partialText = "partial")

    private val loaded = MemoryUiState(loadState = MemoryLoadState.Loaded(emptyList()))

    @Test
    fun theLoadFollowsTheMemoryState() {
        assertEquals(ListLoad.Loading, loadOf(MemoryUiState()))
        assertEquals(
            ListLoad.Failed("no network", retryable = true),
            loadOf(MemoryUiState(loadState = MemoryLoadState.Error("no network"))),
        )
        assertEquals(ListLoad.Loaded, loadOf(loaded))
        assertEquals(ListLoad.Failed("sign in", retryable = false), loadOf(loaded, signedIn = false))
    }

    @Test
    fun aMissingPageInAPartialListIsNotCalledEmpty() {
        val partial = ListLoad.Failed("partial")
        assertEquals(partial, loadOf(loaded.copy(searchQuery = "gym")))
        assertEquals(partial, loadOf(loaded.copy(topic = "Work")))
        assertEquals(partial, loadOf(loaded.copy(paging = PagingState(nextCursor = "c", hasMore = true))))
        assertEquals(ListLoad.Loading, loadOf(loaded.copy(isRefreshing = true)))
        val page = MemoryItem(NEXT_ACTIONS_MEMORY_ID, "Next actions", "", "", "next_actions")
        assertEquals(ListLoad.Loaded, loadOf(loaded.copy(memories = listOf(page), topic = "Work")))
    }

    @Test
    fun loadingDoesNotSayAllCaughtUp() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) { NextActionsScreen(actions = emptyList(), load = ListLoad.Loading) }
        }
        compose.onNodeWithTag("next_actions_loading").assertExists()
        compose.onNodeWithTag("next_actions_empty").assertDoesNotExist()
    }

    @Test
    fun anErrorShowsItsMessageAndRetry() {
        var retries = 0
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                NextActionsScreen(actions = emptyList(), load = ListLoad.Failed("no network"), onRetry = { retries++ })
            }
        }
        compose.onNodeWithText("no network").assertExists()
        compose.onNodeWithTag("next_actions_empty").assertDoesNotExist()
        compose
            .onNodeWithContentDescription("Retry loading next actions")
            .performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(1, retries)
    }

    @Test
    fun signedOutOffersSignIn() {
        var signIns = 0
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                NextActionsScreen(
                    actions = emptyList(),
                    load = ListLoad.Failed("Sign in to see your next actions.", retryable = false),
                    onSignIn = { signIns++ },
                )
            }
        }
        compose.onNodeWithContentDescription("Sign in").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(1, signIns)
    }
}
