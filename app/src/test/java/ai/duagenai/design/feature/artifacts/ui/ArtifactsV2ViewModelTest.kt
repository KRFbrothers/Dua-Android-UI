package ai.duagenai.design.feature.artifacts.ui

import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.core.data.ArtifactsDataSource
import ai.duagenai.design.core.data.ArtifactsRepository
import ai.duagenai.design.core.data.InMemoryArtifactsDataSource
import ai.duagenai.design.core.data.RemoteFilesDataSource
import ai.duagenai.design.core.model.ArtifactItem
import ai.duagenai.design.core.network.ApiConfig
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.network.CursorPage
import ai.duagenai.design.core.network.HttpTransport
import ai.duagenai.design.core.network.JsonHttpClient
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import ai.duagenai.design.core.data.ArtifactsUiState as ArtifactsLoadState

/** Artifacts v2 in the Space tab ViewModel: server bookmarks, the Saved filter, kind filters and rename. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class ArtifactsV2ViewModelTest {
    private val dispatcher: TestDispatcher = StandardTestDispatcher()
    private val viewModelStore = ViewModelStore()
    private var created = 0

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
        Dispatchers.resetMain()
    }

    private inline fun <reified T : ViewModel> remember(crossinline create: () -> T): T {
        val factory = viewModelFactory { initializer { create() } }
        return ViewModelProvider(viewModelStore, factory)["vm-${created++}", T::class.java]
    }

    private val seed =
        listOf(
            ArtifactItem(
                id = "web",
                title = "Bakery Landing",
                type = "Website",
                timestamp = "",
                sizeBytes = 1,
                kind = "website",
                source = "chat",
            ),
            ArtifactItem(
                id = "doc",
                title = "Weekly report",
                type = "Document",
                timestamp = "",
                sizeBytes = 1,
                kind = "document",
                saved = true,
            ),
            ArtifactItem(id = "old", title = "Old notes", type = "Document", timestamp = "", sizeBytes = 1),
        )

    @Test
    fun `profile selection requests the existing Space viewer to open the artifact`() =
        runTest(dispatcher) {
            val repository = ArtifactsRepository(seed = seed, loadDelayMs = 0)
            val vm = remember { ArtifactsViewModel(initialRepository = repository) }

            vm.requestOpenArtifact("web")
            assertEquals("web", repository.pendingOpenId.value)

            vm.consumeOpenArtifact("web")
            assertEquals(null, repository.pendingOpenId.value)
        }

    @Test
    fun `server saved rows are bookmarked and the Saved filter shows only them`() =
        runTest(dispatcher) {
            val vm =
                remember { ArtifactsViewModel(initialRepository = ArtifactsRepository(seed = seed, loadDelayMs = 0)) }
            vm.retry()
            advanceUntilIdle()
            assertEquals(setOf("doc"), vm.uiState.value.bookmarkedIds)
            vm.setFilter(ArtifactFilter.Saved)
            assertEquals(
                listOf("doc"),
                vm.uiState.value.visibleArtifacts
                    .map { it.id },
            )

            vm.toggleBookmark("web")
            advanceUntilIdle()
            assertEquals(setOf("doc", "web"), vm.uiState.value.bookmarkedIds)
            assertEquals(
                listOf("web", "doc"),
                vm.uiState.value.visibleArtifacts
                    .map { it.id },
            )
            assertTrue(
                vm.uiState.value.artifacts
                    .first { it.id == "web" }
                    .saved,
            )

            vm.toggleBookmark("doc")
            advanceUntilIdle()
            assertEquals(
                listOf("web"),
                vm.uiState.value.visibleArtifacts
                    .map { it.id },
            )
        }

    @Test
    fun `a type filter matches the v2 kind as well as the old type label`() =
        runTest(dispatcher) {
            val vm =
                remember { ArtifactsViewModel(initialRepository = ArtifactsRepository(seed = seed, loadDelayMs = 0)) }
            vm.retry()
            advanceUntilIdle()
            // "Website" is not the old "Webpage" label, but its kind is website.
            vm.setFilter(ArtifactFilter.Webpage)
            assertEquals(
                listOf("web"),
                vm.uiState.value.visibleArtifacts
                    .map { it.id },
            )
            vm.setFilter(ArtifactFilter.Document)
            assertEquals(
                listOf("doc", "old"),
                vm.uiState.value.visibleArtifacts
                    .map { it.id },
            )
        }

    @Test
    fun `rename updates the row, and a refused rename shows a snackbar`() =
        runTest(dispatcher) {
            val vm =
                remember { ArtifactsViewModel(initialRepository = ArtifactsRepository(seed = seed, loadDelayMs = 0)) }
            vm.retry()
            advanceUntilIdle()
            vm.rename("web", "Bread page")
            advanceUntilIdle()
            assertEquals(
                "Bread page",
                vm.uiState.value.artifacts
                    .first { it.id == "web" }
                    .title,
            )

            vm.rename("web", "   ")
            advanceUntilIdle()
            val event = vm.events.first()
            assertTrue(event is ArtifactsUiEvent.ShowSnackbar)
            assertEquals(
                "Bread page",
                vm.uiState.value.artifacts
                    .first { it.id == "web" }
                    .title,
            )
        }

    /** A server without PUT (older backend): every update is refused. */
    private class NoUpdateSource(
        private val inner: InMemoryArtifactsDataSource,
    ) : ArtifactsDataSource by inner {
        override suspend fun update(
            id: String,
            title: String?,
            saved: Boolean?,
        ): ArtifactItem = throw ApiError(status = 405, retryable = false, userMessage = "Method not allowed.")
    }

    @Test
    fun `when the server refuses, the bookmark still flips on this device and says so`() =
        runTest(dispatcher) {
            val repo =
                ArtifactsRepository(
                    dataSource = NoUpdateSource(InMemoryArtifactsDataSource(seed = seed, loadDelayMs = 0)),
                )
            val vm = remember { ArtifactsViewModel(initialRepository = repo) }
            vm.retry()
            advanceUntilIdle()
            vm.toggleBookmark("old", syncFailedMessage = "Bookmark saved on this phone only.")
            advanceUntilIdle()
            assertTrue("old" in vm.uiState.value.bookmarkedIds)
            assertFalse(
                vm.uiState.value.artifacts
                    .first { it.id == "old" }
                    .saved,
            )
            assertEquals(ArtifactsUiEvent.ShowSnackbar("Bookmark saved on this phone only."), vm.events.first())
        }

    @Test
    fun `uploadFile rejects files over 50 MB and uploads smaller files cleanly`() =
        runTest(dispatcher) {
            ApiConfig.overrideBaseUrl = "https://api.example"
            TokenStore.clear()
            try {
                var putSize = 0
                val transport =
                    HttpTransport { method, url, _, _ ->
                        if (method == "POST" && url.endsWith("/api/files/sign")) {
                            """{"path":"u1/report.pdf","uploadUrl":"https://proj.supabase.co/upload","headers":{"x-test":"1"},"kind":"document","mimeType":"application/pdf"}"""
                        } else {
                            "{}"
                        }
                    }
                val files =
                    RemoteFilesDataSource(
                        client = JsonHttpClient(transport = transport, tokenProvider = TokenStore.provider),
                        putUploader = { _, _, bytes -> putSize = bytes.size },
                    )
                val repo = ArtifactsRepository(seed = seed, loadDelayMs = 0)
                val vm = remember { ArtifactsViewModel(initialRepository = repo, filesDataSource = files) }
                vm.retry()
                advanceUntilIdle()

                vm.uploadFile(
                    name = "huge.zip",
                    mimeType = "application/zip",
                    sizeBytes = RemoteFilesDataSource.MAX_UPLOAD_BYTES + 1L,
                    bytesLoader = { error("Should not load oversized file") },
                    tooLargeMessage = "Too large",
                    failureMessage = "Failed",
                    successMessage = "Uploaded",
                )
                advanceUntilIdle()
                assertEquals(ArtifactsUiEvent.ShowSnackbar("Too large", longDuration = true), vm.events.first())

                vm.uploadFile(
                    name = "report.pdf",
                    mimeType = "application/pdf",
                    sizeBytes = 6L,
                    bytesLoader = { byteArrayOf(1, 2, 3, 4, 5, 6) },
                    tooLargeMessage = "Too large",
                    failureMessage = "Failed",
                    successMessage = "Uploaded",
                )
                var ticks = 0
                while (ticks < 200 &&
                    vm.uiState.value.artifacts
                        .none { it.title == "report.pdf" }
                ) {
                    advanceUntilIdle()
                    Thread.sleep(10)
                    ticks++
                }
                advanceUntilIdle()
                assertEquals(6, putSize)
                assertFalse(vm.uiState.value.isUploading)
                val added =
                    vm.uiState.value.artifacts
                        .first { it.title == "report.pdf" }
                assertEquals("u1/report.pdf", added.filePath)
                assertEquals("document", added.kind)

                // Bounded stream reader stops at maxBytes + 1 so multi-MB oversized files never load in full.
                val oversized = ByteArray(100_000) { 7 }
                val bounded = readBoundedUploadBytes(oversized.inputStream(), maxBytes = 1_024L)
                assertEquals(1_025, bounded.size)
                val exact = readBoundedUploadBytes(ByteArray(512) { 3 }.inputStream(), maxBytes = 1_024L)
                assertEquals(512, exact.size)
            } finally {
                ApiConfig.overrideBaseUrl = null
                TokenStore.clear()
            }
        }

    // ------------------------------------------------------------ Space Phase 1

    /** A server that is there but failing (503): every update fails, retryably. */
    private class FlakyUpdateSource(
        private val inner: InMemoryArtifactsDataSource,
    ) : ArtifactsDataSource by inner {
        override suspend fun update(
            id: String,
            title: String?,
            saved: Boolean?,
        ): ArtifactItem = throw ApiError(status = 503, retryable = true, userMessage = "Server busy.")
    }

    @Test
    fun `a failed bookmark rolls back the optimistic flip and shows a snackbar`() =
        runTest(dispatcher) {
            val repo =
                ArtifactsRepository(
                    dataSource = FlakyUpdateSource(InMemoryArtifactsDataSource(seed = seed, loadDelayMs = 0)),
                )
            val vm = remember { ArtifactsViewModel(initialRepository = repo) }
            vm.retry()
            advanceUntilIdle()

            vm.toggleBookmark("old", syncFailedMessage = "Sirf phone par.", failedMessage = "Bookmark save nahi hua.")
            advanceUntilIdle()
            assertFalse("old" in vm.uiState.value.bookmarkedIds)
            assertFalse(
                vm.uiState.value.artifacts
                    .first { it.id == "old" }
                    .saved,
            )
            assertEquals(ArtifactsUiEvent.ShowSnackbar("Bookmark save nahi hua."), vm.events.first())

            // Removing a server bookmark that fails puts it back.
            vm.toggleBookmark("doc", failedMessage = "Bookmark save nahi hua.")
            advanceUntilIdle()
            assertTrue("doc" in vm.uiState.value.bookmarkedIds)
            assertTrue(
                vm.uiState.value.artifacts
                    .first { it.id == "doc" }
                    .saved,
            )
        }

    @Test
    fun `the source filter keeps Agent or User rows and counts as an active filter`() =
        runTest(dispatcher) {
            val vm =
                remember { ArtifactsViewModel(initialRepository = ArtifactsRepository(seed = seed, loadDelayMs = 0)) }
            vm.retry()
            advanceUntilIdle()
            assertEquals(0, vm.uiState.value.activeFilterCount)

            vm.setSourceFilter(ArtifactSourceFilter.Agent)
            assertEquals(
                listOf("web"),
                vm.uiState.value.visibleArtifacts
                    .map { it.id },
            )
            assertEquals(1, vm.uiState.value.activeFilterCount)

            vm.setSourceFilter(ArtifactSourceFilter.User)
            vm.setFilter(ArtifactFilter.Document)
            assertEquals(
                listOf("doc", "old"),
                vm.uiState.value.visibleArtifacts
                    .map { it.id },
            )
            assertEquals(2, vm.uiState.value.activeFilterCount)
        }

    @Test
    fun `My Artifacts keeps what the agents made and gives the tab its own filters back`() =
        runTest(dispatcher) {
            val vm =
                remember { ArtifactsViewModel(initialRepository = ArtifactsRepository(seed = seed, loadDelayMs = 0)) }
            vm.retry()
            advanceUntilIdle()
            vm.setQuery("o")
            vm.setFilter(ArtifactFilter.Document)
            val before = vm.uiState.value

            vm.openMyArtifacts()
            assertEquals(
                listOf("web"),
                vm.uiState.value.visibleArtifacts
                    .map { it.id },
            )
            // A kind picked there is its own, also when the page is composed again.
            vm.setFilter(ArtifactFilter.Slides)
            vm.openMyArtifacts()
            assertEquals(ArtifactFilter.Slides, vm.uiState.value.filter)

            vm.closeMyArtifacts()
            vm.closeMyArtifacts()
            val after = vm.uiState.value
            assertEquals("o", after.searchQuery)
            assertEquals(ArtifactFilter.Document, after.filter)
            assertEquals(ArtifactSourceFilter.All, after.sourceFilter)
            assertEquals(before.visibleArtifacts, after.visibleArtifacts)
        }

    @Test
    fun `revise, edit, and restore update uiState in place without extra loads or Loading flicker`() =
        runTest(dispatcher) {
            val repo = ArtifactsRepository(seed = seed, loadDelayMs = 0)
            val vm = remember { ArtifactsViewModel(initialRepository = repo) }
            vm.retry()
            advanceUntilIdle()
            val loadsBefore = repo.loadCount

            val observedLoadStates = mutableListOf<ArtifactsLoadState>()
            val collector =
                launch(UnconfinedTestDispatcher(testScheduler)) {
                    vm.uiState.collect { observedLoadStates += it.loadState }
                }
            try {
                val revised = vm.reviseArtifact("web", "Add menu")
                advanceUntilIdle()
                assertTrue(revised != null)

                val edited = vm.editArtifact("web", "<h1>Edited</h1>")
                advanceUntilIdle()
                assertTrue(edited != null)

                val restored = vm.restoreArtifactVersion("web", revised!!.second.id)
                advanceUntilIdle()
                assertTrue(restored != null)
            } finally {
                collector.cancel()
            }

            assertEquals(loadsBefore, repo.loadCount)
            assertFalse(
                "In-place artifact mutations must not emit Loading",
                observedLoadStates.any { it is ArtifactsLoadState.Loading },
            )
            assertEquals(
                listOf("web", "doc", "old"),
                vm.uiState.value.artifacts
                    .map { it.id },
            )
        }

    @Test
    fun `changing filter while refresh is in flight settles on latest server query without stale overwrite`() =
        runTest(dispatcher) {
            val seenTypes = mutableListOf<String?>()
            val firstEntered = CompletableDeferred<Unit>()
            val releaseFirst = CompletableDeferred<Unit>()
            val inner = InMemoryArtifactsDataSource(seed = emptyList(), loadDelayMs = 0L)
            val serverSource =
                object : ArtifactsDataSource by inner {
                    override val supportsServerQuery: Boolean = true

                    override suspend fun getArtifacts(
                        q: String?,
                        type: String?,
                        source: String?,
                        bookmarked: Boolean?,
                        cursor: String?,
                        limit: Int,
                    ): CursorPage<ArtifactItem> {
                        seenTypes += type
                        if (seenTypes.size == 1) {
                            firstEntered.complete(Unit)
                            releaseFirst.await()
                            val allRow =
                                ArtifactItem(
                                    id = "all_row",
                                    title = "All",
                                    type = "Document",
                                    timestamp = "",
                                    sizeBytes = 1,
                                )
                            return CursorPage(items = listOf(allRow))
                        }
                        val docRow =
                            ArtifactItem(
                                id = "doc_row",
                                title = "Doc",
                                type = "Document",
                                timestamp = "",
                                sizeBytes = 1,
                                kind = "document",
                            )
                        return CursorPage(items = listOf(docRow))
                    }
                }
            val repo = ArtifactsRepository(dataSource = serverSource)
            val vm = remember { ArtifactsViewModel(initialRepository = repo) }

            vm.refresh()
            advanceUntilIdle()
            assertTrue(firstEntered.isCompleted)

            vm.setFilter(ArtifactFilter.Document)
            advanceUntilIdle()

            releaseFirst.complete(Unit)
            advanceUntilIdle()

            assertEquals(listOf(null, "document"), seenTypes)
            assertEquals(
                listOf("doc_row"),
                vm.uiState.value.artifacts
                    .map { it.id },
            )
            assertFalse(vm.uiState.value.isRefreshing)
        }
}
