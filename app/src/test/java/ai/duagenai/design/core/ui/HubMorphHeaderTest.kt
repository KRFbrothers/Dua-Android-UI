package ai.duagenai.design.core.ui

import ai.duagenai.design.core.data.ChannelRule
import ai.duagenai.design.core.data.ChatChannel
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.ArtifactItem
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.model.DuaTaskState
import ai.duagenai.design.core.model.HomeTab
import ai.duagenai.design.feature.home.ui.EverythingHubScreen
import ai.duagenai.design.feature.home.ui.HomeBottomNav
import ai.duagenai.design.feature.home.ui.HubTasksLoad
import ai.duagenai.design.feature.home.ui.hubCollapseRange
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Regression tests for the shared draw-phase [HubMorphHeader] used by [EverythingHubScreen] and
 * [ChannelInfoContent]. Verifies zero root body recompositions during scroll, constant 78dp orbSize,
 * discrete fold crossings, zero scrim relayouts, and collapsed pill clickability gating.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class HubMorphHeaderTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private data class OrbInvocation(
        val orbSize: Dp,
        val showAmbientHalo: Boolean,
        val isCompact: Boolean,
    )

    @Test
    fun hubMorphHeaderEverythingSpecHasZeroRootRecompositionsAndConstantOrbSize() {
        val progress = mutableFloatStateOf(0f)
        var parentCompositions = 0
        val orbInvocations = mutableListOf<OrbInvocation>()
        var pillClicks = 0

        compose.setContent {
            parentCompositions++
            DuaGenAITheme(darkTheme = false) {
                Box(Modifier.fillMaxSize()) {
                    HubMorphHeader(
                        title = "Everything",
                        progressProvider = { progress.floatValue },
                        spec = rememberEverythingHubHeaderSpec(),
                        onBack = {},
                        onOpenSearch = {},
                        backContentDescription = "Back",
                        searchContentDescription = "Search",
                        onCollapsedPillClick = { pillClicks++ },
                        heroTestTag = "test_hero",
                        scrimTestTag = "test_scrim",
                        pillTestTag = "test_pill",
                        orbContainerTestTag = "test_orb_container",
                        orbContent = { orbSize, showAmbientHalo, isCompact ->
                            SideEffect {
                                orbInvocations += OrbInvocation(orbSize, showAmbientHalo, isCompact)
                            }
                        },
                    )
                }
            }
        }
        compose.waitForIdle()

        val initialParentCompositions = parentCompositions
        val initialScrimSize = compose.onNodeWithTag("test_scrim").fetchSemanticsNode().size
        val initialOrbContainerSize = compose.onNodeWithTag("test_orb_container").fetchSemanticsNode().size

        // Hidden pill must not exist in semantics tree (never intercepts pointer events).
        compose.onNodeWithTag("test_pill").assertDoesNotExist()

        // Sweep full collapse (0 -> 1) and expand (1 -> 0) in fine steps.
        val steps =
            listOf(
                0.1f,
                0.2f,
                0.3f,
                0.4f,
                0.49f,
                0.51f,
                0.6f,
                0.7f,
                0.8f,
                0.9f,
                1.0f,
                0.9f,
                0.8f,
                0.7f,
                0.6f,
                0.51f,
                0.49f,
                0.3f,
                0.1f,
                0.0f,
            )
        for (step in steps) {
            compose.runOnIdle { progress.floatValue = step }
            compose.waitForIdle()
            assertEquals(
                "Scrim layout size must not change during scroll (step=$step)",
                initialScrimSize,
                compose.onNodeWithTag("test_scrim").fetchSemanticsNode().size,
            )
            assertEquals(
                "Orb container layout size must stay fixed during scroll (step=$step)",
                initialOrbContainerSize,
                compose.onNodeWithTag("test_orb_container").fetchSemanticsNode().size,
            )
        }

        val recompositionsDuringSweep = parentCompositions - initialParentCompositions
        println(
            "METRIC HubMorphHeader(Everything) parent recompositions across ${steps.size} scroll steps: $recompositionsDuringSweep",
        )
        println(
            "METRIC HubMorphHeader(Everything) orb recompositions across ${steps.size} scroll steps: ${orbInvocations.size - 1}",
        )

        assertEquals("Parent must not recompose during scroll", 0, recompositionsDuringSweep)
        assertTrue("Orb must be composed at least once", orbInvocations.isNotEmpty())
        assertTrue(
            "Orb size must remain constant at 78.dp, got: ${orbInvocations.map { it.orbSize }}",
            orbInvocations.all { it.orbSize == HubMorphOrbSize },
        )
        // Initial composition + 1 fold crossing down + 1 fold crossing up = 3 invocations total.
        assertEquals(
            "Orb should recompose at most once per fold crossing (initial + down + up = 3)",
            3,
            orbInvocations.size,
        )
        assertEquals(
            listOf(
                OrbInvocation(78.dp, showAmbientHalo = true, isCompact = false),
                OrbInvocation(78.dp, showAmbientHalo = false, isCompact = true),
                OrbInvocation(78.dp, showAmbientHalo = true, isCompact = false),
            ),
            orbInvocations,
        )

        // Verify collapsed pill becomes clickable only past threshold.
        compose.runOnIdle { progress.floatValue = 0.9f }
        compose.waitForIdle()
        compose.onNodeWithTag("test_pill").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(1, pillClicks)
    }

    @Test
    fun hubMorphHeaderChannelSpecHasZeroRootRecompositionsAndConstantOrbSize() {
        val progress = mutableFloatStateOf(0f)
        var parentCompositions = 0
        val orbInvocations = mutableListOf<OrbInvocation>()

        compose.setContent {
            parentCompositions++
            DuaGenAITheme(darkTheme = false) {
                Box(Modifier.fillMaxSize()) {
                    HubMorphHeader(
                        title = "Email checker",
                        progressProvider = { progress.floatValue },
                        spec = rememberChannelInfoHeaderSpec(),
                        onBack = null,
                        onOpenSearch = null,
                        backContentDescription = "Back",
                        searchContentDescription = "Search",
                        heroTestTag = "channel_info_hero",
                        titleTestTag = "channel_info_title",
                        backTestTag = "channel_hub_back",
                        searchTestTag = "channel_hub_search",
                        scrimTestTag = "channel_scrim",
                        pillTestTag = "channel_pill",
                        orbContent = { orbSize, showAmbientHalo, isCompact ->
                            SideEffect {
                                orbInvocations += OrbInvocation(orbSize, showAmbientHalo, isCompact)
                            }
                        },
                    )
                }
            }
        }
        compose.waitForIdle()

        // Null callbacks keep buttons disabled.
        compose.onNodeWithTag("channel_hub_back").assertIsNotEnabled()
        compose.onNodeWithTag("channel_hub_search").assertIsNotEnabled()
        // Non-clickable pill must not have OnClick semantics.
        assertFalse(
            SemanticsActions.OnClick in compose.onNodeWithTag("channel_pill").fetchSemanticsNode().config,
        )

        val initialParentCompositions = parentCompositions
        val initialScrimSize = compose.onNodeWithTag("channel_scrim").fetchSemanticsNode().size

        val steps = listOf(0.15f, 0.35f, 0.49f, 0.55f, 0.75f, 1.0f, 0.75f, 0.45f, 0.0f)
        for (step in steps) {
            compose.runOnIdle { progress.floatValue = step }
            compose.waitForIdle()
            assertEquals(initialScrimSize, compose.onNodeWithTag("channel_scrim").fetchSemanticsNode().size)
        }

        val recompositionsDuringSweep = parentCompositions - initialParentCompositions
        println(
            "METRIC HubMorphHeader(ChannelInfo) parent recompositions across ${steps.size} scroll steps: $recompositionsDuringSweep",
        )
        println(
            "METRIC HubMorphHeader(ChannelInfo) orb recompositions across ${steps.size} scroll steps: ${orbInvocations.size - 1}",
        )

        assertEquals(0, recompositionsDuringSweep)
        assertTrue(orbInvocations.all { it.orbSize == HubMorphOrbSize })
        assertEquals(3, orbInvocations.size)
    }

    @Test
    fun everythingHubScreenScrollsWithZeroRootBodyRecompositionsAndPillReturnsToTop() {
        var rootBodyCompositions = 0
        val tasks =
            (1..3).map {
                DuaTask(id = "f$it", title = "Task f$it", state = DuaTaskState.Failed, createdAtMs = it.toLong())
            } +
                (4..6).map {
                    DuaTask(id = "d$it", title = "Task d$it", state = DuaTaskState.Completed, createdAtMs = it.toLong())
                }

        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                EverythingHubScreen(
                    tasks = tasks,
                    tasksLoad = HubTasksLoad.Loaded,
                    artifacts =
                        listOf(
                            ArtifactItem(
                                id = "a1",
                                title = "Trip plan",
                                type = "Doc",
                                timestamp = "2 d ago",
                                sizeBytes = 0L,
                            ),
                        ),
                    onBack = {},
                    onOpenTasks = {},
                    onOpenTask = {},
                    onOpenArtifact = {},
                    onOpenSearch = {},
                    onOpenSpace = {},
                    onOpenAgents = {},
                    onAsk = {},
                    onAttach = {},
                    onOpenVoiceLive = {},
                    bottomBar = {
                        // Invoked directly inside EverythingHubScreen's root Box scope: any root
                        // recomposition during scroll will increment this counter.
                        rootBodyCompositions++
                        HomeBottomNav(selected = null, onSelect = {})
                    },
                )
            }
        }
        compose.waitForIdle()

        val baselineCompositions = rootBodyCompositions
        val scroll = compose.onNodeWithTag("everything_hub_scroll")

        fun axis() = scroll.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
        val fold = with(compose.density) { 110.dp.roundToPx() }
        val range = hubCollapseRange(fold, axis().maxValue().toInt())
        assertTrue("EverythingHubScreen must scroll for this test", range > 4)

        // Collapsed pill is hidden at rest.
        compose.onNodeWithTag("everything_hub_collapsed_pill").assertDoesNotExist()

        // Scroll down past collapse range.
        scroll.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, range.toFloat()) }
        compose.waitForIdle()
        assertTrue("Scroll should advance past collapse range", axis().value() >= range - 1f)

        // Collapsed pill is now visible and clickable; tapping it scrolls back to top.
        compose.onNodeWithTag("everything_hub_collapsed_pill").assertExists()
        compose.onNodeWithTag("everything_hub_collapsed_pill").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(0f, axis().value(), 1f)
        compose.onNodeWithTag("everything_hub_collapsed_pill").assertDoesNotExist()

        val rootRecompositionsDuringScroll = rootBodyCompositions - baselineCompositions
        println(
            "METRIC EverythingHubScreen root body recompositions during full collapse+expand scroll: $rootRecompositionsDuringScroll",
        )
        assertEquals(
            "EverythingHubScreen root body must not recompose during scroll",
            0,
            rootRecompositionsDuringScroll,
        )
    }

    @Test
    fun channelInfoContentKeepsConstantHeroLayoutSizeAndPreservesDetentSnapOnScroll() {
        val tasks =
            (1..4).map {
                DuaTask(id = "t$it", title = "Task $it", state = DuaTaskState.Running, createdAtMs = it.toLong())
            } +
                (5..7).map {
                    DuaTask(id = "c$it", title = "Done $it", state = DuaTaskState.Completed, createdAtMs = it.toLong())
                }
        val rules = (1..8).map { ChannelRule(id = "r$it", rule = "Rule number $it for this channel") }

        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                ChannelInfoContent(
                    channel = ChatChannel(id = "c1", title = "Email checker", subtitle = "Important mails"),
                    rules = ChannelRulesState.Loaded(rules),
                    deleteFailed = false,
                    onDeleteRule = {},
                    onRetry = {},
                    tasks = tasks,
                    onBack = {},
                    onOpenSearch = {},
                )
            }
        }
        compose.waitForIdle()

        compose.onNodeWithTag("channel_hub_back").assertIsEnabled()
        compose.onNodeWithTag("channel_hub_search").assertIsEnabled()
        val initialHeroSize = compose.onNodeWithTag("channel_info_hero").fetchSemanticsNode().size

        val scroll = compose.onNode(hasScrollAction())

        fun axis() = scroll.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
        val thresholdPx = with(compose.density) { 84.dp.toPx() }
        assertTrue("ChannelInfoContent must scroll past threshold", axis().maxValue() > thresholdPx)

        // Scroll past 65% of morph threshold -> detent snap should settle to thresholdPx, and hero layout height must stay constant.
        scroll.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, thresholdPx * 0.65f) }
        compose.mainClock.advanceTimeBy(500L)
        compose.waitForIdle()
        assertEquals(thresholdPx, axis().value(), 2f)
        assertEquals(
            "channel_info_hero layout size must remain constant during scroll (no scrim relayout)",
            initialHeroSize,
            compose.onNodeWithTag("channel_info_hero").fetchSemanticsNode().size,
        )

        // Scroll back to 25% of threshold -> detent snap should settle back to 0.
        scroll.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, -thresholdPx * 0.75f) }
        compose.mainClock.advanceTimeBy(500L)
        compose.waitForIdle()
        assertEquals(0f, axis().value(), 2f)
        assertEquals(initialHeroSize, compose.onNodeWithTag("channel_info_hero").fetchSemanticsNode().size)
    }

    @Test
    fun channelInfoHeaderSpecEnablesFrostedGlassChrome() {
        var channelSpec: HubMorphHeaderSpec? = null

        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                channelSpec = rememberChannelInfoHeaderSpec()
            }
        }
        compose.waitForIdle()

        assertTrue(
            "Channel Hub header spec must enable frosted glass chrome",
            requireNotNull(channelSpec).useFrostedGlassChrome,
        )
    }
}
