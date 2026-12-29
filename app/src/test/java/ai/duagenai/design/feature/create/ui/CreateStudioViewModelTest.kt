package ai.duagenai.design.feature.create.ui

import ai.duagenai.design.core.data.BuildApi
import ai.duagenai.design.core.data.ImagineApi
import ai.duagenai.design.core.data.WriteResult
import ai.duagenai.design.core.model.BuildFileChange
import ai.duagenai.design.core.model.BuildProposal
import ai.duagenai.design.core.model.BuildPullRequest
import ai.duagenai.design.core.model.BuildReply
import ai.duagenai.design.core.model.ImagineImage
import ai.duagenai.design.core.model.ImagineVideoJob
import ai.duagenai.design.core.model.ImagineVideoStatus
import ai.duagenai.design.core.network.ApiError
import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Unit tests for [CreateStudioViewModel]: Build, Imagine, Video polling, document creation, errors, and cancellation. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class CreateStudioViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val store = ViewModelStore()

    private class FakeBuildApi : BuildApi {
        var nextReply: BuildReply = BuildReply("Looks good.", sampleProposal())
        var nextPr: BuildPullRequest = BuildPullRequest("https://github.com/owner/repo/pull/42", 42, existing = false)
        var failAsk: Exception? = null
        var failPr: Exception? = null
        var askCalls = 0
        var prCalls = 0

        override suspend fun ask(
            repository: String,
            request: String,
        ): BuildReply {
            askCalls += 1
            failAsk?.let { throw it }
            return nextReply
        }

        override suspend fun createPullRequest(
            proposal: BuildProposal,
            title: String,
        ): BuildPullRequest {
            prCalls += 1
            failPr?.let { throw it }
            return nextPr
        }
    }

    private class FakeImagineApi : ImagineApi {
        var nextImage = ImagineImage("https://cdn.example/img.png", "image/png")
        var nextBytes = byteArrayOf(1, 2, 3, 4)
        var failImage: Exception? = null
        var nextVideoJob = ImagineVideoJob(jobId = "vid-123", status = "pending", pollAfterSeconds = 2)
        var pollResponses = ArrayDeque<ImagineVideoStatus>()
        var failVideo: Exception? = null
        var pollCalls = 0

        override suspend fun generateImage(
            prompt: String,
            aspectRatio: String,
        ): ImagineImage {
            failImage?.let { throw it }
            return nextImage
        }

        override suspend fun download(url: String): ByteArray {
            failImage?.let { throw it }
            return nextBytes
        }

        override suspend fun generateVideo(
            prompt: String,
            duration: Int,
            aspectRatio: String,
            resolution: String,
        ): ImagineVideoJob {
            failVideo?.let { throw it }
            return nextVideoJob
        }

        override suspend fun pollVideoStatus(jobId: String): ImagineVideoStatus {
            pollCalls += 1
            failVideo?.let { throw it }
            return if (pollResponses.size > 1) {
                pollResponses.removeFirst()
            } else {
                pollResponses.firstOrNull()
                    ?: ImagineVideoStatus(status = "pending", progress = 10, pollAfterSeconds = 2)
            }
        }
    }

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() {
        store.clear()
        Dispatchers.resetMain()
    }

    private fun createViewModel(
        imagineApi: ImagineApi = FakeImagineApi(),
        buildApi: BuildApi = FakeBuildApi(),
        decodeImage: suspend (ByteArray) -> ImageBitmap? = {
            Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888).asImageBitmap()
        },
    ): CreateStudioViewModel {
        val factory =
            viewModelFactory {
                initializer {
                    CreateStudioViewModel(
                        imagineApi = imagineApi,
                        buildApi = buildApi,
                        decodeImage = decodeImage,
                    )
                }
            }
        return ViewModelProvider(store, factory)[CreateStudioViewModel::class.java]
    }

    @Test
    fun askBuildRetainsProposalAndCreatePrRetainsLink() =
        runTest(dispatcher) {
            val build = FakeBuildApi()
            val vm = createViewModel(buildApi = build)

            vm.askBuild("owner/repo", "Add README section", "Build failed")
            advanceUntilIdle()

            assertFalse(vm.uiState.value.busy)
            assertNull(vm.uiState.value.error)
            assertEquals(build.nextReply, vm.uiState.value.reply)
            assertNull(vm.uiState.value.pullRequest)

            val proposal =
                requireNotNull(
                    vm.uiState.value.reply
                        ?.proposal,
                )
            vm.createBuildPullRequest(proposal, "PR failed")
            advanceUntilIdle()

            assertFalse(vm.uiState.value.busy)
            assertNull(vm.uiState.value.error)
            assertEquals(build.nextReply, vm.uiState.value.reply)
            assertEquals(build.nextPr, vm.uiState.value.pullRequest)
            assertEquals(1, build.askCalls)
            assertEquals(1, build.prCalls)
        }

    @Test
    fun askBuildAndCreatePrHandleApiErrorFallbackAndValidation() =
        runTest(dispatcher) {
            val build = FakeBuildApi()
            val vm = createViewModel(buildApi = build)

            // Invalid repo and blank request are ignored without hitting the API.
            vm.askBuild("invalid-repo", "Change code", "Build failed")
            vm.askBuild("owner/repo", "   ", "Build failed")
            advanceUntilIdle()
            assertEquals(0, build.askCalls)

            // ApiError surfaces its safe userMessage.
            build.failAsk = ApiError(status = 403, retryable = false, userMessage = "Owner only.")
            vm.askBuild("owner/repo", "Update app", "Build failed")
            advanceUntilIdle()
            assertEquals("Owner only.", vm.uiState.value.error)
            assertFalse(vm.uiState.value.busy)

            // Non-ApiError falls back to the provided localized fallback string.
            build.failAsk = IllegalStateException("internal stack")
            vm.askBuild("owner/repo", "Update app", "Build failed")
            advanceUntilIdle()
            assertEquals("Build failed", vm.uiState.value.error)

            // PR creation error handling.
            build.failPr = ApiError(status = 422, retryable = false, userMessage = "Branch exists.")
            vm.createBuildPullRequest(sampleProposal(), "PR failed")
            advanceUntilIdle()
            assertEquals("Branch exists.", vm.uiState.value.error)
            assertNull(vm.uiState.value.pullRequest)
        }

    @Test
    fun generateImageDecodesAndRetainsPictureAndPrompt() =
        runTest(dispatcher) {
            val bitmap = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888).asImageBitmap()
            val imagine = FakeImagineApi()
            val vm = createViewModel(imagineApi = imagine, decodeImage = { bitmap })

            vm.generateImage("  sunset over mountains  ", "Imagine failed")
            advanceUntilIdle()

            assertFalse(vm.uiState.value.busy)
            assertNull(vm.uiState.value.error)
            assertSame(bitmap, vm.uiState.value.picture)
            assertEquals("sunset over mountains", vm.uiState.value.picturePrompt)
        }

    @Test
    fun generateImageHandlesDecodeFailureAndApiError() =
        runTest(dispatcher) {
            val imagine = FakeImagineApi()
            val vm = createViewModel(imagineApi = imagine, decodeImage = { null })

            vm.generateImage("cat in space", "Could not decode image.")
            advanceUntilIdle()

            assertFalse(vm.uiState.value.busy)
            assertNull(vm.uiState.value.picture)
            assertEquals("Could not decode image.", vm.uiState.value.error)

            imagine.failImage = ApiError(status = 429, retryable = true, userMessage = "Rate limited.")
            vm.generateImage("cat in space", "Could not decode image.")
            advanceUntilIdle()
            assertEquals("Rate limited.", vm.uiState.value.error)
        }

    @Test
    fun generateVideoPollsUntilReadyAndRetainsJobIdProgressAndUrl() =
        runTest(dispatcher) {
            val imagine =
                FakeImagineApi().apply {
                    pollResponses.addLast(ImagineVideoStatus(status = "running", progress = 25, pollAfterSeconds = 2))
                    pollResponses.addLast(ImagineVideoStatus(status = "running", progress = 70, pollAfterSeconds = 2))
                    pollResponses.addLast(
                        ImagineVideoStatus(
                            status = "succeeded",
                            progress = 100,
                            pollAfterSeconds = 2,
                            videoUrl = "https://cdn.example/clip.mp4",
                        ),
                    )
                }
            val vm = createViewModel(imagineApi = imagine)

            vm.generateVideo("drone shot of coast", "Video failed")
            runCurrent()

            assertTrue(vm.uiState.value.busy)
            assertEquals("vid-123", vm.uiState.value.jobId)
            assertEquals(25, vm.uiState.value.progress)
            assertNull(vm.uiState.value.videoUrl)

            advanceTimeBy(2_000L)
            runCurrent()
            assertTrue(vm.uiState.value.busy)
            assertEquals(70, vm.uiState.value.progress)

            advanceTimeBy(2_000L)
            advanceUntilIdle()
            assertFalse(vm.uiState.value.busy)
            assertNull(vm.uiState.value.error)
            assertEquals("vid-123", vm.uiState.value.jobId)
            assertEquals(100, vm.uiState.value.progress)
            assertEquals("https://cdn.example/clip.mp4", vm.uiState.value.videoUrl)
            assertEquals(3, imagine.pollCalls)
        }

    @Test
    fun generateVideoStopsOnFailureStatusAndSetsFallbackError() =
        runTest(dispatcher) {
            val imagine =
                FakeImagineApi().apply {
                    pollResponses.addLast(ImagineVideoStatus(status = "failed", progress = 40, pollAfterSeconds = 2))
                }
            val vm = createViewModel(imagineApi = imagine)

            vm.generateVideo("clip", "Video failed")
            advanceUntilIdle()

            assertFalse(vm.uiState.value.busy)
            assertNull(vm.uiState.value.videoUrl)
            assertEquals("Video failed", vm.uiState.value.error)
            assertEquals(1, imagine.pollCalls)
        }

    @Test
    fun generateVideoCancellationIsSafeWhenViewModelCleared() =
        runTest(dispatcher) {
            val imagine =
                FakeImagineApi().apply {
                    pollResponses.addLast(ImagineVideoStatus(status = "running", progress = 15, pollAfterSeconds = 3))
                }
            val vm = createViewModel(imagineApi = imagine)

            vm.generateVideo("long render", "Video failed")
            runCurrent()

            assertTrue(vm.uiState.value.busy)
            assertEquals("vid-123", vm.uiState.value.jobId)
            val pollsBeforeClear = imagine.pollCalls
            assertEquals(1, pollsBeforeClear)

            // Clearing the ViewModelStore cancels viewModelScope cleanly mid-poll.
            store.clear()
            advanceTimeBy(30_000L)
            advanceUntilIdle()

            assertEquals(pollsBeforeClear, imagine.pollCalls)
            assertFalse(vm.uiState.value.busy)
        }

    @Test
    fun createArtifactEmitsOpenLibraryOnSuccessAndErrorOnFailure() =
        runTest(dispatcher) {
            val vm = createViewModel()

            vm.createArtifact("  project brief  ") { topic ->
                assertEquals("project brief", topic)
                WriteResult.Success
            }
            advanceUntilIdle()

            assertFalse(vm.uiState.value.busy)
            assertNull(vm.uiState.value.error)
            assertEquals(CreateStudioUiEvent.OpenLibrary, vm.events.first())

            vm.createArtifact("project brief") { WriteResult.Failure("Could not save document.") }
            advanceUntilIdle()

            assertFalse(vm.uiState.value.busy)
            assertEquals("Could not save document.", vm.uiState.value.error)
            assertNotNull(vm.uiState.value.error)
        }
}

private fun sampleProposal() =
    BuildProposal(
        id = "prop-1",
        repository = "owner/repo",
        baseBranch = "main",
        branch = "feat/readme",
        title = "Add README section",
        summary = "Adds usage notes.",
        files =
            listOf(
                BuildFileChange(
                    path = "README.md",
                    action = "update",
                    content = "# Notes",
                    baseSha = "abc",
                    additions = 5,
                    deletions = 1,
                ),
            ),
    )
