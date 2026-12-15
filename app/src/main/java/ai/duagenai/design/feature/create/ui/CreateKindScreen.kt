package ai.duagenai.design.feature.create.ui

import ai.duagenai.design.core.ui.DuaTextField
import ai.duagenai.design.core.ui.imageAltText
import ai.duagenai.design.R
import ai.duagenai.design.core.ui.rememberUrlOpener
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.data.ImageAltText
import ai.duagenai.design.core.data.BuildApi
import ai.duagenai.design.core.model.BuildPullRequest
import ai.duagenai.design.core.model.BuildReply
import ai.duagenai.design.core.data.ImagineApi
import ai.duagenai.design.core.data.WriteResult
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.TeamilyMarks
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import kotlinx.coroutines.launch
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.FlowPage

internal data class CreateTile(
    val key: String,
    val title: String,
    val headline: String,
    val subtitle: String,
    val placeholder: String,
    val steps: List<String>,
    /** Product colour from the HTML tile. Null uses the theme's onSurface. */
    val color: Color?,
    val pro: Boolean = false,
)

internal val CREATE_TILES = listOf(
    CreateTile(
        "website", "Website", "Website banao",
        "Landing page, portfolio ya microsite — ek prompt se.",
        "Kaisi website chahiye? Sections, tone aur colour bata do…",
        listOf("Topic aur sections likho", "Rang aur tone chuno", "Page Space mein khulega"),
        TeamilyMarks.tileWebsite,
    ),
    CreateTile(
        "document", "Document", "Document likho",
        "Report, brief ya notes — editable doc ke roop me.",
        "Kis baare me likhna hai? Audience aur length bata do…",
        listOf("Topic aur audience do", "Outline review karo", "Doc library me khul jayega"),
        null,
    ),
    CreateTile(
        "slides", "Slides", "Slides banao",
        "Deck ya pitch — poore slides, template ke saath.",
        "Kitne slides chahiye aur kis topic par?…",
        listOf("Story aur slide count do", "Template choose karo", "Deck preview me khulega"),
        TeamilyMarks.tileSlides,
    ),
    CreateTile(
        "spreadsheet", "Spreadsheet", "Spreadsheet banao",
        "Tables, budget, tracker — formulas ke saath.",
        "Kaunse columns chahiye? Data ka source bata do…",
        listOf("Columns aur rows define karo", "Formulas add karo", "Excel file download hogi"),
        TeamilyMarks.tileSheet,
    ),
    CreateTile(
        "build", "Build", "Code badlo",
        "Apni GitHub repo me change likhwao. PR tum approve karoge.",
        "Repo me kya badalna hai? File ya feature bata do…",
        listOf("Repo (owner/naam) likho", "Dua files padhkar change propose karega", "Tum review karke Create PR dabao"),
        TeamilyMarks.tileSheet,
    ),
    CreateTile(
        "image", "Image", "Image banao",
        "Illustration, banner ya icon — prompt se.",
        "Kya dikhana hai? Style, mood aur ratio bata do…",
        listOf("Scene aur style likho", "Ratio chuno", "Image gallery me milegi"),
        TeamilyMarks.tileImage,
    ),
    CreateTile(
        "video", "Video", "Video banao",
        "Chhote clips — text ya reference image se.",
        "Kya ho raha hai clip me? Camera aur mood bata do…",
        listOf("Prompt ya reference image do", "Duration aur ratio chuno", "Clip render hoke milega"),
        TeamilyMarks.tileVideo,
        pro = true,
    ),
    CreateTile(
        "music", "Music", "Music banao",
        "Songs ya instrumental — genre aur mood se.",
        "Genre, mood aur tempo bata do. Lyrics chahiye?…",
        listOf("Genre aur mood likho", "Instrumental ya vocals?", "Audio file milegi"),
        TeamilyMarks.tileMusic,
    ),
    CreateTile(
        "model", "3D model", "3D model banao",
        "Props aur characters — text ya image se.",
        "Kya banana hai? Style aur detail level bata do…",
        listOf("Object aur style likho", "Polygon budget chuno", "GLB / FBX milega"),
        TeamilyMarks.tileModel,
    ),
)

internal fun createTile(key: String): CreateTile =
    CREATE_TILES.firstOrNull { it.key == key } ?: CREATE_TILES.first()

@Composable
internal fun CreateKindScreen(
    kind: String,
    onBack: () -> Unit,
    signedIn: Boolean = false,
    onBanao: (suspend (String) -> WriteResult)? = null,
    onOpenLibrary: () -> Unit = {},
    onSignIn: () -> Unit = {},
    imagine: ImagineApi? = null,
    build: BuildApi? = null,
) {
    val spacing = LocalDuaGenAISpacing.current
    val tile = createTile(kind)
    val promptCd = stringResource(R.string.create_prompt_cd, tile.headline)
    val ink = tile.color ?: MaterialTheme.colorScheme.onSurface
    var draft by rememberSaveable(kind) { mutableStateOf("") }
    var busy by remember(kind) { mutableStateOf(false) }
    var error by remember(kind) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    FlowPage(title = tile.title, onBack = onBack) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.gutter, vertical = spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            Text(text = tile.subtitle, style = DuaGenAITextStyles.rowTitle, color = ink)
            DuaTextField(
                value = draft,
                onValueChange = { draft = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = promptCd },
                placeholder = { Text(tile.placeholder) },
                minLines = 4,
            )
            Text(
                text = stringResource(R.string.create_how_it_works),
                style = DuaGenAITextStyles.eyebrow,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val steps = if (kind == "website") {
                listOf(
                    stringResource(R.string.create_website_step_topic),
                    stringResource(R.string.create_website_step_look),
                    stringResource(R.string.create_website_step_space),
                )
            } else if (kind == "slides") {
                listOf(
                    stringResource(R.string.create_slides_step_topic),
                    stringResource(R.string.create_slides_step_look),
                    stringResource(R.string.create_slides_step_space),
                )
            } else {
                tile.steps
            }
            for ((index, step) in steps.withIndex()) {
                Text(
                    text = stringResource(R.string.create_step, index + 1, step),
                    style = DuaGenAITextStyles.snippet,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            if ((kind == "document" || kind == "website" || kind == "slides") && onBanao != null) {
                if (!signedIn) {
                    Text(
                        text = stringResource(
                            when (kind) {
                                "website" -> R.string.create_website_sign_in
                                "slides" -> R.string.create_slides_sign_in
                                else -> R.string.create_document_sign_in
                            },
                        ),
                        style = DuaGenAITextStyles.meta,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    DuaButton(
                        onClick = onSignIn,
                        modifier = Modifier
                            .fillMaxWidth()
                            .sizeIn(minHeight = 48.dp),
                    ) {
                        Text(stringResource(R.string.sign_in_title))
                    }
                } else {
                    val banaoLabel = stringResource(R.string.create_document_banao)
                    DuaButton(
                        onClick = {
                            val topic = draft.trim()
                            if (topic.isEmpty() || busy) return@DuaButton
                            busy = true
                            error = null
                            scope.launch {
                                val result = onBanao(topic)
                                busy = false
                                when (result) {
                                    WriteResult.Success -> onOpenLibrary()
                                    is WriteResult.Failure -> error = result.message
                                }
                            }
                        },
                        enabled = draft.isNotBlank() && !busy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .sizeIn(minHeight = 48.dp)
                            .semantics { contentDescription = banaoLabel },
                    ) {
                        Text(stringResource(if (busy) R.string.create_document_writing else R.string.create_document_banao))
                    }
                    Text(
                        text = error ?: stringResource(R.string.create_document_save_hint),
                        style = DuaGenAITextStyles.meta,
                        color = if (error == null) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                    )
                }
            } else if (kind == "build" && build != null) {
                BuildStudioPanel(
                    request = draft,
                    signedIn = signedIn,
                    build = build,
                    onSignIn = onSignIn,
                )
            } else if (kind == "image" && imagine != null) {
                ImagineStudioPanel(
                    prompt = draft,
                    signedIn = signedIn,
                    imagine = imagine,
                    onOpenLibrary = onOpenLibrary,
                    onSignIn = onSignIn,
                )
            } else if (kind == "video" && imagine != null) {
                ImagineVideoStudioPanel(
                    prompt = draft,
                    signedIn = signedIn,
                    imagine = imagine,
                    onOpenLibrary = onOpenLibrary,
                    onSignIn = onSignIn,
                )
            } else {
                Text(
                    text = stringResource(R.string.create_navigation_only),
                    style = DuaGenAITextStyles.meta,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Build Studio: ask about one repo, review the proposal, then (and only then) create a draft PR. */
@Composable
private fun BuildStudioPanel(
    request: String,
    signedIn: Boolean,
    build: BuildApi,
    onSignIn: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val opener = rememberUrlOpener()
    var repository by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var reply by remember { mutableStateOf<BuildReply?>(null) }
    var pullRequest by remember { mutableStateOf<BuildPullRequest?>(null) }
    val failed = stringResource(R.string.build_failed)
    if (!signedIn) {
        Text(
            text = stringResource(R.string.build_sign_in),
            style = DuaGenAITextStyles.meta,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        DuaButton(onClick = onSignIn, modifier = Modifier.fillMaxWidth().sizeIn(minHeight = 48.dp)) {
            Text(stringResource(R.string.sign_in_title))
        }
        return
    }
    val repoCd = stringResource(R.string.build_repo_cd)
    DuaTextField(
        value = repository,
        onValueChange = { repository = it.trim() },
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = repoCd },
        label = { Text(stringResource(R.string.build_repo_label)) },
        singleLine = true,
        isError = repository.isNotEmpty() && !BuildApi.isValidRepository(repository),
    )
    val askLabel = stringResource(R.string.build_ask)
    DuaButton(
        onClick = {
            val text = request.trim()
            if (text.isEmpty() || busy) return@DuaButton
            busy = true
            error = null
            reply = null
            pullRequest = null
            scope.launch {
                try {
                    reply = build.ask(repository.trim(), text.take(BuildApi.MAX_REQUEST_CHARS))
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    error = (e as? ApiError)?.userMessage ?: failed
                } finally {
                    busy = false
                }
            }
        },
        enabled = request.isNotBlank() && BuildApi.isValidRepository(repository) && !busy,
        modifier = Modifier.fillMaxWidth().sizeIn(minHeight = 48.dp).semantics { contentDescription = askLabel },
    ) {
        Text(stringResource(if (busy) R.string.build_asking else R.string.build_ask))
    }
    reply?.let { current ->
        if (current.text.isNotBlank()) {
            Text(text = current.text, style = DuaGenAITextStyles.snippet, color = MaterialTheme.colorScheme.onSurface)
        }
        current.proposal?.let { proposal ->
            Text(
                text = stringResource(R.string.build_proposal_heading, proposal.title),
                style = DuaGenAITextStyles.rowTitle,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (proposal.summary.isNotBlank()) {
                Text(text = proposal.summary, style = DuaGenAITextStyles.meta, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            for (file in proposal.files) {
                Text(
                    text = stringResource(R.string.build_file_line, file.action, file.path, file.additions, file.deletions),
                    style = DuaGenAITextStyles.meta,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            val done = pullRequest
            if (done == null) {
                DuaButton(
                    onClick = {
                        if (busy) return@DuaButton
                        busy = true
                        error = null
                        scope.launch {
                            try {
                                pullRequest = build.createPullRequest(proposal, proposal.title)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                error = (e as? ApiError)?.userMessage ?: failed
                            } finally {
                                busy = false
                            }
                        }
                    },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth().sizeIn(minHeight = 48.dp),
                ) {
                    Text(stringResource(if (busy) R.string.build_creating_pr else R.string.build_create_pr))
                }
            } else {
                TextButton(onClick = { opener.open(done.url) }, modifier = Modifier.sizeIn(minHeight = 48.dp)) {
                    Text(stringResource(R.string.build_open_pr, "#${done.number}"))
                }
            }
        }
    }
    Text(
        text = error ?: stringResource(R.string.build_hint),
        style = DuaGenAITextStyles.meta,
        color = if (error == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
    )
}

/** Imagine Studio: one tap generates an image; the server also saves it to Artifacts. */
@Composable
private fun ImagineStudioPanel(
    prompt: String,
    signedIn: Boolean,
    imagine: ImagineApi,
    onOpenLibrary: () -> Unit,
    onSignIn: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var picture by remember { mutableStateOf<ImageBitmap?>(null) }
    var picturePrompt by remember { mutableStateOf<String?>(null) }
    val failed = stringResource(R.string.imagine_failed)
    if (!signedIn) {
        Text(
            text = stringResource(R.string.imagine_sign_in),
            style = DuaGenAITextStyles.meta,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        DuaButton(onClick = onSignIn, modifier = Modifier.fillMaxWidth().sizeIn(minHeight = 48.dp)) {
            Text(stringResource(R.string.sign_in_title))
        }
        return
    }
    val label = stringResource(R.string.imagine_generate)
    DuaButton(
        onClick = {
            val text = prompt.trim()
            if (text.isEmpty() || busy) return@DuaButton
            busy = true
            error = null
            scope.launch {
                try {
                    val image = imagine.generateImage(text.take(ImagineApi.MAX_PROMPT_CHARS))
                    val bytes = imagine.download(image.url)
                    val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    if (bitmap == null) {
                        error = failed
                    } else {
                        picture = bitmap.asImageBitmap()
                        picturePrompt = text.take(ImagineApi.MAX_PROMPT_CHARS)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    error = (e as? ApiError)?.userMessage ?: failed
                } finally {
                    busy = false
                }
            }
        },
        enabled = prompt.isNotBlank() && !busy,
        modifier = Modifier
            .fillMaxWidth()
            .sizeIn(minHeight = 48.dp)
            .semantics { contentDescription = label },
    ) {
        Text(stringResource(if (busy) R.string.imagine_generating else R.string.imagine_generate))
    }
    val shown = picture
    if (shown != null) {
        val alt = imageAltText(ImageAltText.resolve(serverAlt = null, prompt = picturePrompt, title = null))
        Image(
            bitmap = shown,
            contentDescription = alt,
            modifier = Modifier.fillMaxWidth(),
            contentScale = ContentScale.Fit,
        )
        TextButton(onClick = onOpenLibrary, modifier = Modifier.sizeIn(minHeight = 48.dp)) {
            Text(stringResource(R.string.imagine_open_library))
        }
    }
    Text(
        text = error ?: stringResource(R.string.imagine_save_hint),
        style = DuaGenAITextStyles.meta,
        color = if (error == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
    )
}

/** Imagine Video Studio: queues video generation via POST /api/imagine/video and polls status. */
@Composable
private fun ImagineVideoStudioPanel(
    prompt: String,
    signedIn: Boolean,
    imagine: ImagineApi,
    onOpenLibrary: () -> Unit,
    onSignIn: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val opener = rememberUrlOpener()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var videoUrl by remember { mutableStateOf<String?>(null) }
    var progress by remember { mutableStateOf<Int?>(null) }
    val failed = stringResource(R.string.create_video_failed)
    if (!signedIn) {
        Text(
            text = stringResource(R.string.imagine_sign_in),
            style = DuaGenAITextStyles.meta,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        DuaButton(onClick = onSignIn, modifier = Modifier.fillMaxWidth().sizeIn(minHeight = 48.dp)) {
            Text(stringResource(R.string.sign_in_title))
        }
        return
    }
    val generateLabel = stringResource(R.string.create_video_generate)
    DuaButton(
        onClick = {
            val text = prompt.trim()
            if (text.isEmpty() || busy) return@DuaButton
            busy = true
            error = null
            videoUrl = null
            progress = 0
            scope.launch {
                try {
                    val job = imagine.generateVideo(text.take(ImagineApi.MAX_PROMPT_CHARS))
                    var currentStatus = imagine.pollVideoStatus(job.jobId)
                    progress = currentStatus.progress
                    var attempts = 0
                    while (
                        currentStatus.videoUrl.isNullOrBlank() &&
                        currentStatus.status !in setOf("succeeded", "completed", "failed", "error") &&
                        attempts < 40
                    ) {
                        attempts += 1
                        delay(currentStatus.pollAfterSeconds.coerceIn(1, 15) * 1000L)
                        currentStatus = imagine.pollVideoStatus(job.jobId)
                        progress = currentStatus.progress
                    }
                    val resolvedUrl = currentStatus.videoUrl
                    if (!resolvedUrl.isNullOrBlank()) {
                        videoUrl = resolvedUrl
                    } else {
                        error = failed
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    error = (e as? ApiError)?.userMessage ?: failed
                } finally {
                    busy = false
                }
            }
        },
        enabled = prompt.isNotBlank() && !busy,
        modifier = Modifier
            .fillMaxWidth()
            .sizeIn(minHeight = 48.dp)
            .semantics { contentDescription = generateLabel },
    ) {
        val label = if (busy) {
            val pct = progress?.takeIf { it > 0 }?.let { " ($it%)" }.orEmpty()
            stringResource(R.string.create_video_generating) + pct
        } else {
            generateLabel
        }
        Text(label)
    }
    videoUrl?.let { url ->
        Text(
            text = stringResource(R.string.create_video_ready),
            style = DuaGenAITextStyles.rowTitle,
            color = MaterialTheme.colorScheme.primary,
        )
        DuaButton(
            onClick = { opener.open(url) },
            modifier = Modifier.fillMaxWidth().sizeIn(minHeight = 48.dp),
        ) {
            Text(stringResource(R.string.create_video_open))
        }
        TextButton(onClick = onOpenLibrary, modifier = Modifier.sizeIn(minHeight = 48.dp)) {
            Text(stringResource(R.string.imagine_open_library))
        }
    }
    Text(
        text = error ?: stringResource(R.string.imagine_save_hint),
        style = DuaGenAITextStyles.meta,
        color = if (error == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
    )
}

@Preview(name = "Create — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun CreateKindLight() = DuaGenAITheme(darkTheme = false) {
    CreateKindScreen(kind = "image", onBack = {})
}

@Preview(name = "Create — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun CreateKindDark() = DuaGenAITheme(darkTheme = true) {
    CreateKindScreen(kind = "image", onBack = {})
}
