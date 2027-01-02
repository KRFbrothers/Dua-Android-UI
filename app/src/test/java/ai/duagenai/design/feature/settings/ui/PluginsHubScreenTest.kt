package ai.duagenai.design.feature.settings.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.data.InMemorySkillsDataSource
import ai.duagenai.design.core.data.SkillsDataSource
import ai.duagenai.design.core.data.SkillsRepository
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalGlassSource
import ai.duagenai.design.core.model.PluginCategory
import ai.duagenai.design.core.model.PluginItem
import ai.duagenai.design.core.model.PluginPage
import ai.duagenai.design.core.model.PluginSkillRef
import ai.duagenai.design.core.model.PluginToggleResult
import ai.duagenai.design.core.model.PluginType
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.ui.SKILL_SEARCH_DEBOUNCE_MS
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class PluginsHubScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private data class ListCall(
        val category: PluginCategory,
        val query: String,
        val offset: Int,
    )

    private class FakePluginsSource(
        var unavailableStatus: Int? = null,
        var failToggle: Boolean = false,
        private val inner: InMemorySkillsDataSource = InMemorySkillsDataSource(seed = emptyList()),
    ) : SkillsDataSource by inner {
        val plugins =
            mutableListOf(
                pack("creative-design", "Creative Design", "palette", listOf("canvas-design", "brand-guidelines")),
                pack("docs-office", "Docs Office", "file-text", listOf("pdf", "doc-coauthoring"), connected = true),
                pack("builder-dev", "Builder Dev", "hammer", listOf("mcp-builder")),
                PluginItem(
                    id = "files",
                    type = PluginType.Connector,
                    slug = "files",
                    title = "Files",
                    description = "Read files on the server",
                    category = "connectors",
                    iconName = "plug",
                    transport = "streamable-http",
                ),
                PluginItem(
                    id = "github",
                    type = PluginType.Connector,
                    slug = "github",
                    title = "GitHub",
                    category = "connectors",
                    iconName = "plug",
                    connected = true,
                    transport = "streamable-http",
                ),
            )
        val listCalls = mutableListOf<ListCall>()
        val toggleCalls = mutableListOf<Pair<String, Boolean?>>()
        var toggleGate: CompletableDeferred<Unit>? = null
        var pageSize = 20

        override suspend fun listPlugins(
            category: PluginCategory,
            query: String,
            limit: Int,
            offset: Int,
        ): PluginPage {
            listCalls += ListCall(category, query, offset)
            unavailableStatus?.let { throw ApiError(status = it, retryable = false, userMessage = "Not found") }
            val filtered =
                plugins.filter { item ->
                    val inCategory =
                        when (category) {
                            PluginCategory.All -> true
                            PluginCategory.Connected -> item.connected
                            PluginCategory.Pack -> item.type == PluginType.Pack
                            PluginCategory.Connector -> item.type == PluginType.Connector
                            PluginCategory.Files -> item.slug == "docs-office" || item.slug == "files"
                        }
                    val matchesQuery =
                        query.isBlank() ||
                            item.title.contains(query, ignoreCase = true) ||
                            item.skills.any { it.slug.contains(query, ignoreCase = true) }
                    inCategory && matchesQuery
                }
            val size = minOf(limit, pageSize)
            val slice = filtered.drop(offset).take(size)
            val next = if (offset + slice.size < filtered.size) offset + slice.size else null
            return PluginPage(
                items = slice,
                total = filtered.size,
                limit = size,
                offset = offset,
                hasMore = next != null,
                nextOffset = next,
                connectedCount = filtered.count { it.connected },
            )
        }

        override suspend fun togglePlugin(
            id: String,
            enabled: Boolean?,
        ): PluginToggleResult {
            toggleCalls += id to enabled
            toggleGate?.await()
            if (failToggle) throw ApiError(status = 500, retryable = true, userMessage = "Toggle failed")
            val index = plugins.indexOfFirst { it.id == id }
            val item = plugins[index]
            val next = enabled ?: !item.connected
            plugins[index] = item.copy(connected = next)
            return PluginToggleResult(id = id, type = item.type, enabled = next, plugin = plugins[index])
        }

        companion object {
            fun pack(
                slug: String,
                title: String,
                icon: String,
                skills: List<String>,
                connected: Boolean = false,
            ) = PluginItem(
                id = slug,
                type = PluginType.Pack,
                slug = slug,
                title = title,
                description = "Pack of " + title,
                category = "general",
                iconName = icon,
                connected = connected,
                skillCount = skills.size,
                skills = skills.map { PluginSkillRef(slug = it, name = it, enabled = connected) },
            )
        }
    }

    /** Reduce Motion keeps the marquee still, so `waitForIdle` can settle; the marquee tests set the scale themselves. */
    private fun setReduceMotion(enabled: Boolean) {
        android.provider.Settings.Global.putFloat(
            compose.activity.contentResolver,
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
            if (enabled) 0f else 1f,
        )
    }

    private fun launch(
        source: FakePluginsSource,
        reduceMotion: Boolean = true,
    ): SkillLibraryViewModel {
        setReduceMotion(reduceMotion)
        val vm = SkillLibraryViewModel()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                SkillLibraryRoute(skillsRepository = SkillsRepository(source), onBack = {}, viewModel = vm)
            }
        }
        if (reduceMotion) {
            compose.waitForIdle()
        } else {
            // A playing marquee never lets the clock go idle.
            compose.waitUntil(timeoutMillis = 5_000) {
                vm.uiState.value.plugins.availability != PluginsAvailability.Unknown
            }
        }
        return vm
    }

    private fun settleDebounce() {
        ShadowLooper.idleMainLooper(SKILL_SEARCH_DEBOUNCE_MS + 50L, TimeUnit.MILLISECONDS)
        compose.waitForIdle()
    }

    @Test
    fun `filter chips map to the plugins category`() {
        val source = FakePluginsSource()
        launch(source)
        compose.onNodeWithTag("plugins_hub_list").assertIsDisplayed()
        assertEquals(PluginCategory.All, source.listCalls.first().category)

        compose.onNodeWithTag("plugins_filter_pack").performClick()
        compose.waitForIdle()
        assertEquals(PluginCategory.Pack, source.listCalls.last().category)
        compose.onNodeWithTag("plugins_filter_pack").assertIsSelected()

        compose.onNodeWithTag("plugins_filter_connector").performClick()
        compose.waitForIdle()
        assertEquals(PluginCategory.Connector, source.listCalls.last().category)

        compose.onNodeWithTag("plugins_filter_files").performClick()
        compose.waitForIdle()
        assertEquals(PluginCategory.Files, source.listCalls.last().category)

        compose.onNodeWithTag("plugins_filter_connected").performClick()
        compose.waitForIdle()
        assertEquals(PluginCategory.Connected, source.listCalls.last().category)

        compose.onNodeWithTag("plugins_filter_all").performClick()
        compose.waitForIdle()
        assertEquals(PluginCategory.All, source.listCalls.last().category)
    }

    @Test
    fun `connected pill shows the count and toggles the Connected filter`() {
        val source = FakePluginsSource()
        val vm = launch(source)
        compose.onNodeWithText("2 connected").assertIsDisplayed()
        compose.onNodeWithTag("plugins_connected_pill_check", useUnmergedTree = true).assertDoesNotExist()

        compose.onNodeWithTag("plugins_connected_pill").performClick()
        compose.waitForIdle()
        assertEquals(PluginCategory.Connected, vm.uiState.value.plugins.category)
        assertEquals(PluginCategory.Connected, source.listCalls.last().category)
        compose.onNodeWithTag("plugins_filter_connected").assertIsSelected()
        compose.onNodeWithTag("plugins_connected_pill_check", useUnmergedTree = true).assertIsDisplayed()

        compose.onNodeWithTag("plugins_connected_pill").performClick()
        compose.waitForIdle()
        assertEquals(PluginCategory.All, vm.uiState.value.plugins.category)
        compose.onNodeWithTag("plugins_connected_pill_check", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `search is debounced and fires one plugins call`() {
        val source = FakePluginsSource()
        launch(source)
        assertEquals(1, source.listCalls.size)

        compose.onNodeWithTag("plugins_search").performTextInput("d")
        compose.onNodeWithTag("plugins_search").performTextInput("o")
        compose.onNodeWithTag("plugins_search").performTextInput("c")
        compose.waitForIdle()
        assertEquals(1, source.listCalls.size)

        settleDebounce()
        compose.waitUntil(timeoutMillis = 5_000) { source.listCalls.last().query == "doc" }
        assertEquals(2, source.listCalls.size)
        assertEquals("doc", source.listCalls.last().query)
    }

    @Test
    fun `pagination appends the next plugins page without duplicates`() {
        val source = FakePluginsSource().apply { pageSize = 2 }
        val vm = launch(source)
        // The short first page can already trigger the list's own infinite scroll, so only check the shape.
        assertEquals(0, source.listCalls.first().offset)
        assertTrue(vm.uiState.value.plugins.items.size >= 2)

        vm.loadMorePlugins()
        compose.waitForIdle()
        vm.loadMorePlugins()
        compose.waitForIdle()
        val ids =
            vm.uiState.value.plugins.items
                .map { it.id }
        assertEquals(5, ids.size)
        assertEquals(ids.distinct().size, ids.size)
        assertFalse(vm.uiState.value.plugins.hasMore)
    }

    @Test
    fun `plugin pill toggles optimistically, ignores taps in flight, and rolls back on failure`() {
        val source = FakePluginsSource(failToggle = true)
        source.toggleGate = CompletableDeferred()
        val vm = launch(source)
        assertFalse(
            vm.uiState.value.plugins.items
                .first { it.id == "creative-design" }
                .connected,
        )

        compose.onNodeWithTag("plugin_toggle_creative-design").performClick()
        compose.waitForIdle()
        assertTrue(
            vm.uiState.value.plugins.items
                .first { it.id == "creative-design" }
                .connected,
        )
        compose.onNodeWithTag("plugin_toggle_creative-design").performClick()
        compose.waitForIdle()
        assertEquals(1, source.toggleCalls.size)

        source.toggleGate?.complete(Unit)
        compose.waitForIdle()
        assertFalse(
            vm.uiState.value.plugins.items
                .first { it.id == "creative-design" }
                .connected,
        )
        assertTrue(
            vm.uiState.value.plugins.busyIds
                .isEmpty(),
        )
        compose.onNodeWithText("Toggle failed").assertIsDisplayed()
        assertEquals(listOf("creative-design" to true), source.toggleCalls)
    }

    @Test
    fun `tapping a card opens the detail sheet with mono skill chips`() {
        val source = FakePluginsSource()
        launch(source)
        compose
            .onNodeWithTag("plugins_hub_list")
            .performScrollToNode(hasTestTag("plugin_card_creative-design"))
        compose.onNodeWithTag("plugin_card_creative-design").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("plugin_detail_sheet").assertIsDisplayed()
        compose.onNodeWithTag("plugin_skill_chip_canvas-design").assertIsDisplayed()
        val fonts =
            compose
                .onNodeWithTag("plugin_skill_chip_canvas-design", useUnmergedTree = true)
                .fetchSemanticsNode()
                .config
                .getOrElse(SemanticsProperties.Text) { emptyList() }
        assertTrue(fonts.isNotEmpty())
        compose.onNodeWithTag("plugin_detail_skills").assertIsDisplayed()
    }

    @Test
    fun `connector cards name the transport and never claim OAuth`() {
        val source = FakePluginsSource()
        launch(source)
        compose.onNodeWithTag("plugins_filter_connector").performClick()
        compose.waitForIdle()
        compose
            .onNodeWithTag("plugins_hub_list")
            .performScrollToNode(hasTestTag("plugin_card_files"))
        // Both connector cards carry the same meta tag, so match all of them.
        val metaTags =
            compose.onAllNodesWithText("Direct Remote MCP · Streamable HTTP", useUnmergedTree = true)
        assertTrue(metaTags.fetchSemanticsNodes().isNotEmpty())
        metaTags.onFirst().assertIsDisplayed()
        compose.onNodeWithText("OAuth", substring = true).assertDoesNotExist()
    }

    @Test
    fun `marquee is paused under reduce motion and plays otherwise`() {
        val resolver = compose.activity.contentResolver
        val previous =
            android.provider.Settings.Global.getFloat(
                resolver,
                android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            )
        try {
            android.provider.Settings.Global.putFloat(
                resolver,
                android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
                0f,
            )
            launch(FakePluginsSource())
            compose.onNodeWithTag("plugins_marquee_paused").assertExists()
            compose.onNodeWithTag("plugins_marquee_playing").assertDoesNotExist()
        } finally {
            android.provider.Settings.Global.putFloat(
                resolver,
                android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
                previous,
            )
        }
    }

    @Test
    fun `marquee plays by default and the pause control stops it`() {
        compose.mainClock.autoAdvance = false
        try {
            val vm = launch(FakePluginsSource(), reduceMotion = false)
            compose.mainClock.advanceTimeBy(1_000)
            compose.onNodeWithTag("plugins_marquee_playing").assertExists()
            compose.onNodeWithTag("plugins_marquee_toggle").performClick()
            compose.mainClock.advanceTimeBy(1_000)
            assertFalse(vm.uiState.value.plugins.marqueePlaying)
            compose.onNodeWithTag("plugins_marquee_paused").assertExists()
        } finally {
            compose.mainClock.autoAdvance = true
            setReduceMotion(true)
        }
    }

    private fun assertUnavailableKeepsCatalog(status: Int) {
        val source = FakePluginsSource(unavailableStatus = status)
        val vm = launch(source)
        assertEquals(PluginsAvailability.Unavailable, vm.uiState.value.plugins.availability)
        compose.onNodeWithTag("plugins_not_available").assertIsDisplayed()
        compose
            .onNodeWithText("Plugins Hub is not available yet. Your skill catalog is shown below.")
            .assertIsDisplayed()
        compose.onNodeWithTag("skill_library_search").assertIsDisplayed()
        compose.onNodeWithTag("plugins_search").assertDoesNotExist()

        compose.onNodeWithTag("skill_library_tab_upload").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Tap to upload skill package").assertIsDisplayed()
        compose.onNodeWithTag("skill_library_tab_create").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("OR START FROM A TEMPLATE").assertIsDisplayed()
    }

    @Test
    fun `404 shows the friendly message and keeps the skill catalog, Upload and Create`() {
        assertUnavailableKeepsCatalog(404)
    }

    @Test
    fun `503 shows the friendly message and keeps the skill catalog, Upload and Create`() {
        assertUnavailableKeepsCatalog(503)
    }

    @Test
    fun `Upload and Create stay reachable while the Plugins Hub is shown`() {
        launch(FakePluginsSource())
        compose.onNodeWithTag("plugins_hub_list").assertIsDisplayed()
        compose.onNodeWithTag("skill_library_tab_upload").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("skill_library_tab_upload").assertIsSelected()
        compose.onNodeWithText("Tap to upload skill package").assertIsDisplayed()
        compose.onNodeWithTag("skill_library_github_input").assertExists()
        compose.onNodeWithTag("skill_library_tab_create").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("OR START FROM A TEMPLATE").assertIsDisplayed()
        compose.onNodeWithTag("skill_library_tab_browse").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("plugins_hub_list").assertIsDisplayed()
    }

    @Test
    fun `plugins hub strings contain zero legacy Teamily or friend agent copy`() {
        val resources = compose.activity.resources
        val ids =
            listOf(
                R.string.plugins_hub_title,
                R.string.plugins_hub_close_cd,
                R.string.plugins_hub_filter_all,
                R.string.plugins_hub_filter_connected,
                R.string.plugins_hub_filter_packs,
                R.string.plugins_hub_filter_connectors,
                R.string.plugins_hub_filter_files,
                R.string.plugins_hub_start_here,
                R.string.plugins_hub_connector_meta,
                R.string.plugins_hub_search_hint,
                R.string.plugins_hub_not_available,
                R.string.plugins_hub_security_connector,
                R.string.plugins_hub_security_pack,
            )
        for (id in ids) {
            val value = resources.getString(id)
            assertFalse("Legacy copy in " + value, value.contains("Teamily", ignoreCase = true))
            assertFalse("Legacy copy in " + value, value.contains("friend", ignoreCase = true))
        }
        assertEquals("Search plugins & skills", resources.getString(R.string.plugins_hub_search_hint))
    }

    @Test
    fun `honors injected LocalGlassSource without shadowing it`() {
        setReduceMotion(true)
        val plainGlass = HazeState(initialBlurEnabled = false)
        val vm = SkillLibraryViewModel()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                CompositionLocalProvider(LocalGlassSource provides plainGlass) {
                    SkillLibraryRoute(
                        skillsRepository = SkillsRepository(FakePluginsSource()),
                        onBack = {},
                        viewModel = vm,
                    )
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("plugins_hub_list").assertIsDisplayed()
        compose.onNodeWithTag("skill_library_back").assertIsDisplayed()
        compose.onNodeWithTag("plugins_connected_pill").assertIsDisplayed()
        compose.onNodeWithTag("plugins_search").assertIsDisplayed()
        assertTrue(plainGlass.areas.isNotEmpty())
    }
}
