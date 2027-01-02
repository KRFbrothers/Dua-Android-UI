package ai.duagenai.design.feature.create.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.data.BuildApi
import ai.duagenai.design.core.data.ImageAltText
import ai.duagenai.design.core.data.ImagineApi
import ai.duagenai.design.core.data.WriteResult
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.TeamilyLightPalette
import ai.duagenai.design.core.designsystem.TeamilyMarks
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.model.BuildProposal
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaIcons
import ai.duagenai.design.core.ui.DuaStatusMessage
import ai.duagenai.design.core.ui.DuaTextButton
import ai.duagenai.design.core.ui.DuaTextField
import ai.duagenai.design.core.ui.FlowPage
import ai.duagenai.design.core.ui.imageAltText
import ai.duagenai.design.core.ui.rememberUrlOpener
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.MutableCreationExtras
import androidx.lifecycle.viewmodel.compose.viewModel

internal data class CreateTile(
    val key: String,
    @StringRes val titleRes: Int,
    @StringRes val headlineRes: Int,
    @StringRes val subtitleRes: Int,
    @StringRes val placeholderRes: Int,
    val stepResIds: List<Int>,
    val icon: ImageVector,
    /** Category accent colour applied to the icon only. Null uses the theme's onSurface. */
    val color: Color?,
)

internal val CREATE_TILES =
    listOf(
        CreateTile(
            key = "website",
            titleRes = R.string.create_website_title,
            headlineRes = R.string.create_website_headline,
            subtitleRes = R.string.create_website_subtitle,
            placeholderRes = R.string.create_website_placeholder,
            stepResIds =
                listOf(
                    R.string.create_website_step_topic,
                    R.string.create_website_step_look,
                    R.string.create_website_step_space,
                ),
            icon = DuaIcons.Globe,
            color = TeamilyMarks.tileWebsite,
        ),
        CreateTile(
            key = "document",
            titleRes = R.string.create_document_title,
            headlineRes = R.string.create_document_headline,
            subtitleRes = R.string.create_document_subtitle,
            placeholderRes = R.string.create_document_placeholder,
            stepResIds =
                listOf(
                    R.string.create_document_step_topic,
                    R.string.create_document_step_outline,
                    R.string.create_document_step_library,
                ),
            icon = DuaIcons.FileText,
            color = null,
        ),
        CreateTile(
            key = "slides",
            titleRes = R.string.create_slides_title,
            headlineRes = R.string.create_slides_headline,
            subtitleRes = R.string.create_slides_subtitle,
            placeholderRes = R.string.create_slides_placeholder,
            stepResIds =
                listOf(
                    R.string.create_slides_step_topic,
                    R.string.create_slides_step_look,
                    R.string.create_slides_step_space,
                ),
            icon = DuaIcons.Presentation,
            color = TeamilyMarks.tileSlides,
        ),
        CreateTile(
            key = "build",
            titleRes = R.string.create_build_title,
            headlineRes = R.string.create_build_headline,
            subtitleRes = R.string.create_build_subtitle,
            placeholderRes = R.string.create_build_placeholder,
            stepResIds =
                listOf(
                    R.string.create_build_step_repo,
                    R.string.create_build_step_propose,
                    R.string.create_build_step_pr,
                ),
            icon = DuaIcons.Code2,
            color = TeamilyMarks.tileSheet,
        ),
        CreateTile(
            key = "image",
            titleRes = R.string.create_image_title,
            headlineRes = R.string.create_image_headline,
            subtitleRes = R.string.create_image_subtitle,
            placeholderRes = R.string.create_image_placeholder,
            stepResIds =
                listOf(
                    R.string.create_image_step_scene,
                    R.string.create_image_step_ratio,
                    R.string.create_image_step_gallery,
                ),
            icon = DuaIcons.Image,
            color = TeamilyMarks.tileImage,
        ),
        CreateTile(
            key = "video",
            titleRes = R.string.create_video_title,
            headlineRes = R.string.create_video_headline,
            subtitleRes = R.string.create_video_subtitle,
            placeholderRes = R.string.create_video_placeholder,
            stepResIds =
                listOf(
                    R.string.create_video_step_prompt,
                    R.string.create_video_step_duration,
                    R.string.create_video_step_clip,
                ),
            icon = DuaIcons.Film,
            color = TeamilyMarks.tileVideo,
        ),
    )

internal fun createTile(key: String): CreateTile = CREATE_TILES.firstOrNull { it.key == key } ?: CREATE_TILES.first()

internal fun createKindSubtitleColor(colorScheme: ColorScheme): Color = colorScheme.onSurface

internal fun createKindIconTint(
    tile: CreateTile,
    colorScheme: ColorScheme,
): Color =
    if (tile.key == "slides" && colorScheme.background.luminance() >= 0.5f) {
        TeamilyLightPalette.warning
    } else {
        tile.color ?: colorScheme.onSurface
    }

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
    if (onBanao == null && imagine == null && build == null) {
        CreateKindScreen(
            kind = kind,
            uiState = CreateStudioUiState(),
            onBack = onBack,
            signedIn = signedIn,
            onOpenLibrary = onOpenLibrary,
            onSignIn = onSignIn,
        )
        return
    }
    val extras =
        MutableCreationExtras().apply {
            if (imagine != null) set(CreateStudioViewModel.IMAGINE_API_KEY, imagine)
            if (build != null) set(CreateStudioViewModel.BUILD_API_KEY, build)
        }
    val viewModelKey =
        listOf(
            "create_studio",
            kind,
            System.identityHashCode(onBanao),
            System.identityHashCode(imagine),
            System.identityHashCode(build),
        ).joinToString(":")
    val viewModel: CreateStudioViewModel =
        viewModel(
            key = viewModelKey,
            factory = CreateStudioViewModel.Factory,
            extras = extras,
        )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOnOpenLibrary by rememberUpdatedState(onOpenLibrary)
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                CreateStudioUiEvent.OpenLibrary -> currentOnOpenLibrary()
            }
        }
    }
    CreateKindScreen(
        kind = kind,
        uiState = uiState,
        onBack = onBack,
        signedIn = signedIn,
        onCreateArtifact = onBanao?.let { action -> { prompt -> viewModel.createArtifact(prompt, action) } },
        onBuildAsk = build?.let { { repo, req, fallback -> viewModel.askBuild(repo, req, fallback) } },
        onBuildCreatePr = build?.let { { proposal, fallback -> viewModel.createBuildPullRequest(proposal, fallback) } },
        onGenerateImage = imagine?.let { { prompt, fallback -> viewModel.generateImage(prompt, fallback) } },
        onGenerateVideo = imagine?.let { { prompt, fallback -> viewModel.generateVideo(prompt, fallback) } },
        onOpenLibrary = onOpenLibrary,
        onSignIn = onSignIn,
    )
}

@Composable
internal fun CreateKindScreen(
    kind: String,
    uiState: CreateStudioUiState,
    onBack: () -> Unit,
    signedIn: Boolean = false,
    onCreateArtifact: ((String) -> Unit)? = null,
    onBuildAsk: ((repository: String, request: String, fallbackError: String) -> Unit)? = null,
    onBuildCreatePr: ((proposal: BuildProposal, fallbackError: String) -> Unit)? = null,
    onGenerateImage: ((prompt: String, fallbackError: String) -> Unit)? = null,
    onGenerateVideo: ((prompt: String, fallbackError: String) -> Unit)? = null,
    onOpenLibrary: () -> Unit = {},
    onSignIn: () -> Unit = {},
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val tile = createTile(kind)
    val promptCd = stringResource(R.string.create_prompt_cd, stringResource(tile.headlineRes))
    val colorScheme = MaterialTheme.colorScheme
    val iconTint = createKindIconTint(tile, colorScheme)
    val subtitleColor = createKindSubtitleColor(colorScheme)
    var draft by rememberSaveable(kind) { mutableStateOf("") }
    FlowPage(title = stringResource(tile.titleRes), onBack = onBack) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.gutter, vertical = spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.smd),
            ) {
                Icon(
                    imageVector = tile.icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(sizes.iconBase),
                )
                Text(
                    text = stringResource(tile.subtitleRes),
                    style = DuaGenAITextStyles.rowTitle,
                    color = subtitleColor,
                    modifier = Modifier.weight(1f).testTag("create_kind_subtitle"),
                )
            }
            DuaTextField(
                value = draft,
                onValueChange = { draft = it },
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = promptCd }
                        .testTag("create_kind_prompt"),
                label = { Text(promptCd) },
                placeholder = { Text(stringResource(tile.placeholderRes)) },
                minLines = 4,
            )
            Text(
                text = stringResource(R.string.create_how_it_works),
                style = DuaGenAITextStyles.eyebrow,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            for ((index, stepRes) in tile.stepResIds.withIndex()) {
                Text(
                    text = stringResource(R.string.create_step, index + 1, stringResource(stepRes)),
                    style = DuaGenAITextStyles.snippet,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            if ((kind == "document" || kind == "website" || kind == "slides") && onCreateArtifact != null) {
                if (!signedIn) {
                    Text(
                        text =
                            stringResource(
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
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .sizeIn(minHeight = 48.dp),
                    ) {
                        Text(stringResource(R.string.sign_in_title))
                    }
                } else {
                    val banaoLabel = stringResource(R.string.create_document_banao)
                    DuaButton(
                        onClick = { onCreateArtifact(draft) },
                        enabled = draft.isNotBlank() && !uiState.busy,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .sizeIn(minHeight = 48.dp)
                                .semantics { contentDescription = banaoLabel },
                    ) {
                        Text(
                            stringResource(
                                if (uiState.busy) R.string.create_document_writing else R.string.create_document_banao,
                            ),
                        )
                    }
                    val docError = uiState.error
                    if (docError != null) {
                        DuaStatusMessage(
                            text = docError,
                            style = DuaGenAITextStyles.meta,
                            color = MaterialTheme.colorScheme.error,
                            liveRegionMode = LiveRegionMode.Assertive,
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.create_document_save_hint),
                            style = DuaGenAITextStyles.meta,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else if (kind == "build" && onBuildAsk != null && onBuildCreatePr != null) {
                BuildStudioPanel(
                    request = draft,
                    signedIn = signedIn,
                    uiState = uiState,
                    onAsk = onBuildAsk,
                    onCreatePr = onBuildCreatePr,
                    onSignIn = onSignIn,
                )
            } else if (kind == "image" && onGenerateImage != null) {
                ImagineStudioPanel(
                    prompt = draft,
                    signedIn = signedIn,
                    uiState = uiState,
                    onGenerate = onGenerateImage,
                    onOpenLibrary = onOpenLibrary,
                    onSignIn = onSignIn,
                )
            } else if (kind == "video" && onGenerateVideo != null) {
                ImagineVideoStudioPanel(
                    prompt = draft,
                    signedIn = signedIn,
                    uiState = uiState,
                    onGenerate = onGenerateVideo,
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
    uiState: CreateStudioUiState,
    onAsk: (repository: String, request: String, fallbackError: String) -> Unit,
    onCreatePr: (proposal: BuildProposal, fallbackError: String) -> Unit,
    onSignIn: () -> Unit,
) {
    val opener = rememberUrlOpener()
    var repository by rememberSaveable { mutableStateOf("") }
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
        onClick = { onAsk(repository, request, failed) },
        enabled = request.isNotBlank() && BuildApi.isValidRepository(repository) && !uiState.busy,
        modifier = Modifier.fillMaxWidth().sizeIn(minHeight = 48.dp).semantics { contentDescription = askLabel },
    ) {
        Text(stringResource(if (uiState.busy) R.string.build_asking else R.string.build_ask))
    }
    uiState.reply?.let { current ->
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
                Text(
                    text = proposal.summary,
                    style = DuaGenAITextStyles.meta,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            for (file in proposal.files) {
                Text(
                    text =
                        stringResource(
                            R.string.build_file_line,
                            file.action,
                            file.path,
                            file.additions,
                            file.deletions,
                        ),
                    style = DuaGenAITextStyles.meta,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            val done = uiState.pullRequest
            if (done == null) {
                DuaButton(
                    onClick = { onCreatePr(proposal, failed) },
                    enabled = !uiState.busy,
                    modifier = Modifier.fillMaxWidth().sizeIn(minHeight = 48.dp),
                ) {
                    Text(stringResource(if (uiState.busy) R.string.build_creating_pr else R.string.build_create_pr))
                }
            } else {
                DuaTextButton(onClick = { opener.open(done.url) }, modifier = Modifier.sizeIn(minHeight = 48.dp)) {
                    Text(stringResource(R.string.build_open_pr, "#${done.number}"))
                }
            }
        }
    }
    val buildError = uiState.error
    if (buildError != null) {
        DuaStatusMessage(
            text = buildError,
            style = DuaGenAITextStyles.meta,
            color = MaterialTheme.colorScheme.error,
            liveRegionMode = LiveRegionMode.Assertive,
        )
    } else {
        Text(
            text = stringResource(R.string.build_hint),
            style = DuaGenAITextStyles.meta,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Imagine Studio: one tap generates an image; the server also saves it to Artifacts. */
@Composable
private fun ImagineStudioPanel(
    prompt: String,
    signedIn: Boolean,
    uiState: CreateStudioUiState,
    onGenerate: (prompt: String, fallbackError: String) -> Unit,
    onOpenLibrary: () -> Unit,
    onSignIn: () -> Unit,
) {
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
        onClick = { onGenerate(prompt, failed) },
        enabled = prompt.isNotBlank() && !uiState.busy,
        modifier =
            Modifier
                .fillMaxWidth()
                .sizeIn(minHeight = 48.dp)
                .semantics { contentDescription = label },
    ) {
        Text(stringResource(if (uiState.busy) R.string.imagine_generating else R.string.imagine_generate))
    }
    val shown = uiState.picture
    if (shown != null) {
        val alt = imageAltText(ImageAltText.resolve(serverAlt = null, prompt = uiState.picturePrompt, title = null))
        Image(
            bitmap = shown,
            contentDescription = alt,
            modifier = Modifier.fillMaxWidth(),
            contentScale = ContentScale.Fit,
        )
        DuaTextButton(onClick = onOpenLibrary, modifier = Modifier.sizeIn(minHeight = 48.dp)) {
            Text(stringResource(R.string.imagine_open_library))
        }
    }
    val imagineError = uiState.error
    if (imagineError != null) {
        DuaStatusMessage(
            text = imagineError,
            style = DuaGenAITextStyles.meta,
            color = MaterialTheme.colorScheme.error,
            liveRegionMode = LiveRegionMode.Assertive,
        )
    } else {
        Text(
            text = stringResource(R.string.imagine_save_hint),
            style = DuaGenAITextStyles.meta,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Imagine Video Studio: queues video generation via POST /api/imagine/video and polls status. */
@Composable
private fun ImagineVideoStudioPanel(
    prompt: String,
    signedIn: Boolean,
    uiState: CreateStudioUiState,
    onGenerate: (prompt: String, fallbackError: String) -> Unit,
    onOpenLibrary: () -> Unit,
    onSignIn: () -> Unit,
) {
    val opener = rememberUrlOpener()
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
        onClick = { onGenerate(prompt, failed) },
        enabled = prompt.isNotBlank() && !uiState.busy,
        modifier =
            Modifier
                .fillMaxWidth()
                .sizeIn(minHeight = 48.dp)
                .semantics { contentDescription = generateLabel },
    ) {
        val label =
            if (uiState.busy) {
                val pct =
                    uiState.progress
                        ?.takeIf { it > 0 }
                        ?.let { " ($it%)" }
                        .orEmpty()
                stringResource(R.string.create_video_generating) + pct
            } else {
                generateLabel
            }
        Text(label)
    }
    uiState.videoUrl?.let { url ->
        DuaStatusMessage(
            text = stringResource(R.string.create_video_ready),
            style = DuaGenAITextStyles.rowTitle,
            color = teamilyPalette().accentText,
            liveRegionMode = LiveRegionMode.Polite,
        )
        DuaButton(
            onClick = { opener.open(url) },
            modifier = Modifier.fillMaxWidth().sizeIn(minHeight = 48.dp),
        ) {
            Text(stringResource(R.string.create_video_open))
        }
        DuaTextButton(onClick = onOpenLibrary, modifier = Modifier.sizeIn(minHeight = 48.dp)) {
            Text(stringResource(R.string.imagine_open_library))
        }
    }
    val videoError = uiState.error
    if (videoError != null) {
        DuaStatusMessage(
            text = videoError,
            style = DuaGenAITextStyles.meta,
            color = MaterialTheme.colorScheme.error,
            liveRegionMode = LiveRegionMode.Assertive,
        )
    } else {
        Text(
            text = stringResource(R.string.imagine_save_hint),
            style = DuaGenAITextStyles.meta,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Preview(name = "Create — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun CreateKindLight() =
    DuaGenAITheme(darkTheme = false) {
        CreateKindScreen(kind = "image", onBack = {})
    }

@Preview(name = "Create — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun CreateKindDark() =
    DuaGenAITheme(darkTheme = true) {
        CreateKindScreen(kind = "image", onBack = {})
    }
