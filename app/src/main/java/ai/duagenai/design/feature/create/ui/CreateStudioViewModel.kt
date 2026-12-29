package ai.duagenai.design.feature.create.ui

import ai.duagenai.design.core.data.ArtifactsRepository
import ai.duagenai.design.core.data.BuildApi
import ai.duagenai.design.core.data.ImagineApi
import ai.duagenai.design.core.data.RemoteBuildApi
import ai.duagenai.design.core.data.RemoteImagineApi
import ai.duagenai.design.core.data.WriteResult
import ai.duagenai.design.core.model.BuildProposal
import ai.duagenai.design.core.model.BuildPullRequest
import ai.duagenai.design.core.model.BuildReply
import ai.duagenai.design.core.network.ApiError
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * UI state for Create Studio panels (Build, Imagine image, Imagine video, and document/website/slides).
 * Retained inside [CreateStudioViewModel] so active jobs and outputs survive configuration changes.
 */
data class CreateStudioUiState(
    val busy: Boolean = false,
    val error: String? = null,
    val reply: BuildReply? = null,
    val pullRequest: BuildPullRequest? = null,
    val picture: ImageBitmap? = null,
    val picturePrompt: String? = null,
    val videoUrl: String? = null,
    val progress: Int? = null,
    val jobId: String? = null,
)

/** One-time events emitted by [CreateStudioViewModel]. */
sealed interface CreateStudioUiEvent {
    data object OpenLibrary : CreateStudioUiEvent
}

private const val MAX_VIDEO_POLL_ATTEMPTS = 40
private val TERMINAL_VIDEO_STATUSES = setOf("succeeded", "completed", "failed", "error")

/**
 * Owns Create Studio coroutines and generated outputs in [viewModelScope] so device rotation
 * or display setting changes never cancel active jobs or drop completed results.
 */
class CreateStudioViewModel(
    private val imagineApi: ImagineApi = RemoteImagineApi(),
    private val buildApi: BuildApi = RemoteBuildApi(),
    artifactsRepository: ArtifactsRepository? = null,
    private val decodeImage: suspend (ByteArray) -> ImageBitmap? = { bytes ->
        withContext(Dispatchers.Default) {
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }
    },
) : ViewModel() {
    private var artifactsRepository: ArtifactsRepository? = artifactsRepository

    private val _uiState = MutableStateFlow(CreateStudioUiState())
    val uiState: StateFlow<CreateStudioUiState> = _uiState.asStateFlow()

    private val _events = Channel<CreateStudioUiEvent>(Channel.BUFFERED)
    val events: Flow<CreateStudioUiEvent> = _events.receiveAsFlow()

    /** Binds the active session's [ArtifactsRepository] so document creation never uses a stale instance. */
    fun bind(artifactsRepository: ArtifactsRepository) {
        this.artifactsRepository = artifactsRepository
    }

    /** Creates a document, website, or slides artifact through the bound [ArtifactsRepository]. */
    fun createArtifact(
        kind: String,
        prompt: String,
        websiteFailed: String,
        slidesFailed: String,
    ) {
        val repo = artifactsRepository ?: return
        createArtifact(prompt) { topic ->
            when (kind) {
                "website" -> repo.createWebsite(topic, websiteFailed)
                "slides" -> repo.createSlides(topic, slidesFailed)
                else -> repo.createDocument(topic)
            }
        }
    }

    /** Runs a document/website/slides creation action in [viewModelScope]. */
    fun createArtifact(
        prompt: String,
        action: suspend (String) -> WriteResult,
    ) {
        val topic = prompt.trim()
        if (topic.isEmpty() || _uiState.value.busy) return
        _uiState.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            try {
                when (val result = action(topic)) {
                    WriteResult.Success -> _events.send(CreateStudioUiEvent.OpenLibrary)
                    is WriteResult.Failure -> _uiState.update { it.copy(error = result.message) }
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                _uiState.update { it.copy(busy = false) }
            }
        }
    }

    /** Asks Build Studio about [repository] and retains the proposal reply across rotation. */
    fun askBuild(
        repository: String,
        request: String,
        fallbackError: String,
    ) {
        val text = request.trim()
        val repo = repository.trim()
        if (text.isEmpty() || !BuildApi.isValidRepository(repo) || _uiState.value.busy) return
        _uiState.update {
            it.copy(
                busy = true,
                error = null,
                reply = null,
                pullRequest = null,
            )
        }
        viewModelScope.launch {
            try {
                val result = buildApi.ask(repo, text.take(BuildApi.MAX_REQUEST_CHARS))
                _uiState.update { it.copy(reply = result) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(error = (e as? ApiError)?.userMessage ?: fallbackError) }
            } finally {
                _uiState.update { it.copy(busy = false) }
            }
        }
    }

    /** Creates a draft pull request from an approved [BuildProposal]. */
    fun createBuildPullRequest(
        proposal: BuildProposal,
        fallbackError: String,
    ) {
        if (_uiState.value.busy) return
        _uiState.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            try {
                val pr = buildApi.createPullRequest(proposal, proposal.title)
                _uiState.update { it.copy(pullRequest = pr) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(error = (e as? ApiError)?.userMessage ?: fallbackError) }
            } finally {
                _uiState.update { it.copy(busy = false) }
            }
        }
    }

    /** Generates an image, downloads its signed bytes, and decodes the preview in [viewModelScope]. */
    fun generateImage(
        prompt: String,
        fallbackError: String,
    ) {
        val text = prompt.trim()
        if (text.isEmpty() || _uiState.value.busy) return
        _uiState.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            try {
                val boundedPrompt = text.take(ImagineApi.MAX_PROMPT_CHARS)
                val image = imagineApi.generateImage(boundedPrompt)
                val bytes = imagineApi.download(image.url)
                val decoded = decodeImage(bytes)
                if (decoded == null) {
                    _uiState.update { it.copy(error = fallbackError) }
                } else {
                    _uiState.update { it.copy(picture = decoded, picturePrompt = boundedPrompt) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(error = (e as? ApiError)?.userMessage ?: fallbackError) }
            } finally {
                _uiState.update { it.copy(busy = false) }
            }
        }
    }

    /** Queues video generation and polls status up to 40 attempts in [viewModelScope]. */
    fun generateVideo(
        prompt: String,
        fallbackError: String,
    ) {
        val text = prompt.trim()
        if (text.isEmpty() || _uiState.value.busy) return
        _uiState.update {
            it.copy(
                busy = true,
                error = null,
                videoUrl = null,
                progress = 0,
                jobId = null,
            )
        }
        viewModelScope.launch {
            try {
                val job = imagineApi.generateVideo(text.take(ImagineApi.MAX_PROMPT_CHARS))
                _uiState.update { it.copy(jobId = job.jobId) }
                var currentStatus = imagineApi.pollVideoStatus(job.jobId)
                _uiState.update { it.copy(progress = currentStatus.progress) }
                var attempts = 0
                while (
                    currentStatus.videoUrl.isNullOrBlank() &&
                    currentStatus.status !in TERMINAL_VIDEO_STATUSES &&
                    attempts < MAX_VIDEO_POLL_ATTEMPTS
                ) {
                    attempts += 1
                    delay(currentStatus.pollAfterSeconds.coerceIn(1, 15) * 1000L)
                    currentStatus = imagineApi.pollVideoStatus(job.jobId)
                    _uiState.update { it.copy(progress = currentStatus.progress) }
                }
                val resolvedUrl = currentStatus.videoUrl
                if (!resolvedUrl.isNullOrBlank()) {
                    _uiState.update { it.copy(videoUrl = resolvedUrl) }
                } else {
                    _uiState.update { it.copy(error = fallbackError) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(error = (e as? ApiError)?.userMessage ?: fallbackError) }
            } finally {
                _uiState.update { it.copy(busy = false) }
            }
        }
    }

    companion object {
        val IMAGINE_API_KEY = object : CreationExtras.Key<ImagineApi> {}
        val BUILD_API_KEY = object : CreationExtras.Key<BuildApi> {}
        val ARTIFACTS_REPOSITORY_KEY = object : CreationExtras.Key<ArtifactsRepository> {}

        fun create(extras: CreationExtras): CreateStudioViewModel =
            CreateStudioViewModel(
                imagineApi = extras[IMAGINE_API_KEY] ?: RemoteImagineApi(),
                buildApi = extras[BUILD_API_KEY] ?: RemoteBuildApi(),
                artifactsRepository = extras[ARTIFACTS_REPOSITORY_KEY],
            )

        val Factory: ViewModelProvider.Factory =
            viewModelFactory {
                initializer { create(this) }
            }
    }
}
