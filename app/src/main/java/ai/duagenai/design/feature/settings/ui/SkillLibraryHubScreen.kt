package ai.duagenai.design.feature.settings.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.data.SkillsRepository
import ai.duagenai.design.core.designsystem.DuagenAIShapeTokens
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.rememberReduceMotion
import ai.duagenai.design.core.model.GeneratedSkillDraft
import ai.duagenai.design.core.ui.CatalogFilterRow
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.DuaCard
import ai.duagenai.design.core.ui.DuaDivider
import ai.duagenai.design.core.ui.DuaIconButton
import ai.duagenai.design.core.ui.DuaIcons
import ai.duagenai.design.core.ui.DuaLoadingIndicator
import ai.duagenai.design.core.ui.DuaSearchField
import ai.duagenai.design.core.ui.DuaSegment
import ai.duagenai.design.core.ui.DuaSegmentedControl
import ai.duagenai.design.core.ui.DuaStatusMessage
import ai.duagenai.design.core.ui.DuaTextButton
import ai.duagenai.design.core.ui.DuaTextField
import ai.duagenai.design.core.ui.MinTouchTarget
import ai.duagenai.design.core.ui.QuickSkillRow
import ai.duagenai.design.core.ui.QuickSkillsUiState
import ai.duagenai.design.core.ui.SkillDetailSheet
import ai.duagenai.design.core.ui.UiText
import ai.duagenai.design.core.ui.catalogStatusItems
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class SkillStarterTemplate(
    val id: String,
    @param:StringRes val titleRes: Int,
    @param:StringRes val descriptionRes: Int,
    val icon: ImageVector,
)

private val SKILL_STARTER_TEMPLATES =
    listOf(
        SkillStarterTemplate(
            id = "roster",
            titleRes = R.string.skill_library_template_roster_title,
            descriptionRes = R.string.skill_library_template_roster_desc,
            icon = DuaIcons.Calendar,
        ),
        SkillStarterTemplate(
            id = "email",
            titleRes = R.string.skill_library_template_email_title,
            descriptionRes = R.string.skill_library_template_email_desc,
            icon = DuaIcons.FileText,
        ),
        SkillStarterTemplate(
            id = "code",
            titleRes = R.string.skill_library_template_code_title,
            descriptionRes = R.string.skill_library_template_code_desc,
            icon = DuaIcons.Code2,
        ),
        SkillStarterTemplate(
            id = "content",
            titleRes = R.string.skill_library_template_content_title,
            descriptionRes = R.string.skill_library_template_content_desc,
            icon = DuaIcons.Pencil,
        ),
        SkillStarterTemplate(
            id = "study",
            titleRes = R.string.skill_library_template_study_title,
            descriptionRes = R.string.skill_library_template_study_desc,
            icon = DuaIcons.BookOpen,
        ),
    )

@Composable
fun SkillLibraryRoute(
    skillsRepository: SkillsRepository,
    onBack: () -> Unit,
    onHandoffToChat: (String) -> Unit = {},
    viewModel: SkillLibraryViewModel = viewModel(),
) {
    LaunchedEffect(skillsRepository) { viewModel.bind(skillsRepository) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val pickPackageLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri == null) return@rememberLauncherForActivityResult
            scope.launch {
                val payload =
                    withContext(Dispatchers.IO) {
                        runCatching {
                            val bytes =
                                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                                    ?: return@runCatching null
                            val mime = context.contentResolver.getType(uri) ?: "application/zip"
                            val fileName = uri.lastPathSegment?.substringAfterLast('/') ?: "skill-package.zip"
                            Triple(fileName, Base64.encodeToString(bytes, Base64.NO_WRAP), mime)
                        }.getOrNull()
                    }
                if (payload == null) {
                    viewModel.onPackageReadError()
                } else {
                    viewModel.importPackage(
                        fileName = payload.first,
                        contentBase64 = payload.second,
                        mimeType = payload.third,
                    )
                }
            }
        }

    SkillLibraryScreen(
        state = state,
        onBack = onBack,
        onSelectTab = viewModel::selectTab,
        onQueryChange = viewModel::onQueryChange,
        onSelectCategory = viewModel::onCategorySelect,
        onToggleInstalledOnly = viewModel::onToggleInstalledOnly,
        onToggleSkill = viewModel::toggle,
        onSelectSkill = viewModel::selectSkill,
        onDismissDetail = viewModel::dismissDetail,
        onRetryDetail = viewModel::retryDetail,
        onLoadMore = viewModel::loadMore,
        onRetryCatalog = viewModel::reload,
        onPickPackage = { pickPackageLauncher.launch(arrayOf("application/zip", "application/octet-stream")) },
        onGitHubUrlChange = viewModel::onGitHubUrlChange,
        onImportGitHub = viewModel::importFromGitHub,
        onCreatePromptChange = viewModel::onCreatePromptChange,
        onApplyTemplate = viewModel::applyTemplate,
        onGenerateSkill = { viewModel.generateSkill(onFallbackToChat = onHandoffToChat) },
        onSaveGeneratedDraft = viewModel::saveGeneratedDraft,
        onContinueInChat = {
            val prompt = state.createPrompt.trim()
            if (prompt.isNotEmpty()) {
                onHandoffToChat(SkillLibraryViewModel.skillCreatorChatPrompt(prompt))
            }
        },
    )
}

@Composable
fun SkillLibraryScreen(
    state: SkillLibraryUiState,
    onBack: () -> Unit,
    onSelectTab: (SkillLibraryTab) -> Unit = {},
    onQueryChange: (String) -> Unit = {},
    onSelectCategory: (String) -> Unit = {},
    onToggleInstalledOnly: () -> Unit = {},
    onToggleSkill: (String) -> Unit = {},
    onSelectSkill: (String) -> Unit = {},
    onDismissDetail: () -> Unit = {},
    onRetryDetail: () -> Unit = {},
    onLoadMore: () -> Unit = {},
    onRetryCatalog: () -> Unit = {},
    onPickPackage: () -> Unit = {},
    onGitHubUrlChange: (String) -> Unit = {},
    onImportGitHub: () -> Unit = {},
    onCreatePromptChange: (String) -> Unit = {},
    onApplyTemplate: (String) -> Unit = {},
    onGenerateSkill: () -> Unit = {},
    onSaveGeneratedDraft: () -> Unit = {},
    onContinueInChat: () -> Unit = {},
) {
    val spacing = LocalDuaGenAISpacing.current
    val reduceMotion = rememberReduceMotion()
    val tabs =
        listOf(
            DuaSegment(
                label = stringResource(R.string.skill_library_tab_browse),
                testTag = "skill_library_tab_browse",
            ),
            DuaSegment(
                label = stringResource(R.string.skill_library_tab_upload),
                testTag = "skill_library_tab_upload",
            ),
            DuaSegment(
                label = stringResource(R.string.skill_library_tab_create),
                testTag = "skill_library_tab_create",
            ),
        )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        modifier = Modifier.testTag("skill_library_screen"),
    ) { innerPadding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .statusBarsPadding()
                    .navigationBarsPadding(),
        ) {
            SkillLibraryHeader(onBack = onBack)
            DuaSegmentedControl(
                segments = tabs,
                selectedIndex = state.selectedTab.ordinal,
                onSelect = { index ->
                    SkillLibraryTab.entries.getOrNull(index)?.let(onSelectTab)
                },
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.gutter, vertical = spacing.sm)
                        .testTag("skill_library_tabs"),
            )
            AnimatedContent(
                targetState = state.selectedTab,
                transitionSpec = {
                    val duration = if (reduceMotion) 0 else 160
                    fadeIn(tween(duration)) togetherWith fadeOut(tween(duration))
                },
                label = "skill_library_tab_content",
                modifier = Modifier.weight(1f),
            ) { tab ->
                when (tab) {
                    SkillLibraryTab.Browse -> {
                        SkillLibraryBrowseTab(
                            state = state.browse,
                            onQueryChange = onQueryChange,
                            onSelectCategory = onSelectCategory,
                            onToggleInstalledOnly = onToggleInstalledOnly,
                            onToggleSkill = onToggleSkill,
                            onSelectSkill = onSelectSkill,
                            onLoadMore = onLoadMore,
                            onRetry = onRetryCatalog,
                        )
                    }

                    SkillLibraryTab.Upload -> {
                        SkillLibraryUploadTab(
                            githubUrl = state.githubUrl,
                            busy = state.importBusy,
                            status = state.importStatus,
                            isError = state.importIsError,
                            onPickPackage = onPickPackage,
                            onGitHubUrlChange = onGitHubUrlChange,
                            onImportGitHub = onImportGitHub,
                        )
                    }

                    SkillLibraryTab.Create -> {
                        SkillLibraryCreateTab(
                            prompt = state.createPrompt,
                            busy = state.createBusy,
                            draft = state.generatedDraft,
                            saveBusy = state.saveBusy,
                            status = state.createStatus,
                            isError = state.createIsError,
                            onPromptChange = onCreatePromptChange,
                            onApplyTemplate = onApplyTemplate,
                            onGenerate = onGenerateSkill,
                            onSaveDraft = onSaveGeneratedDraft,
                            onContinueInChat = onContinueInChat,
                        )
                    }
                }
            }
        }
    }

    val selectedSlug = state.browse.selectedSkillSlug
    if (selectedSlug != null) {
        SkillDetailSheet(
            slug = selectedSlug,
            detail = state.browse.selectedSkillDetail,
            loading = state.browse.detailLoading,
            error = state.browse.detailError,
            added = state.browse.isAdded(selectedSlug),
            busy = selectedSlug in state.browse.busySlugs,
            readOnly = false,
            onDismiss = onDismissDetail,
            onRetry = onRetryDetail,
            onToggle = { onToggleSkill(selectedSlug) },
        )
    }
}

@Composable
private fun SkillLibraryHeader(onBack: () -> Unit) {
    val spacing = LocalDuaGenAISpacing.current
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(start = spacing.sm, end = spacing.gutter, top = spacing.sm, bottom = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DuaIconButton(
            onClick = onBack,
            contentDescription = stringResource(R.string.back),
            modifier = Modifier.testTag("skill_library_back"),
        ) {
            Icon(
                imageVector = DuaIcons.ArrowLeft,
                contentDescription = null,
                modifier = Modifier.size(LocalDuaGenAISizes.current.iconBase),
            )
        }
        Spacer(Modifier.width(spacing.xs))
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.skill_library_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = stringResource(R.string.skill_library_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SkillLibraryBrowseTab(
    state: QuickSkillsUiState,
    onQueryChange: (String) -> Unit,
    onSelectCategory: (String) -> Unit,
    onToggleInstalledOnly: () -> Unit,
    onToggleSkill: (String) -> Unit,
    onSelectSkill: (String) -> Unit,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val listState = rememberLazyListState()

    LaunchedEffect(listState, state.canLoadMore, state.items.size) {
        snapshotFlow {
            listState.layoutInfo.visibleItemsInfo
                .lastOrNull()
                ?.index ?: -1
        }.distinctUntilChanged()
            .collect { lastVisible ->
                if (state.canLoadMore && lastVisible >= state.items.lastIndex - 3 && state.items.isNotEmpty()) {
                    onLoadMore()
                }
            }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        DuaSearchField(
            query = state.query,
            onQueryChange = onQueryChange,
            placeholder = stringResource(R.string.skill_library_search_hint),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.gutter, vertical = spacing.xs),
            inputTestTag = "skill_library_search",
        )
        CatalogFilterRow(
            categories = state.categories,
            selectedCategory = state.selectedCategory,
            installedOnly = state.installedOnly,
            onSelectCategory = onSelectCategory,
            onToggleInstalledOnly = onToggleInstalledOnly,
        )
        state.toggleError?.let { error ->
            DuaStatusMessage(
                text = error.asString(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                liveRegionMode = LiveRegionMode.Assertive,
                modifier = Modifier.padding(horizontal = spacing.gutter, vertical = spacing.xs),
            )
        }
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(horizontal = spacing.gutter, vertical = spacing.sm),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .testTag("skill_library_browse_list"),
        ) {
            items(state.items, key = { it.slug }) { skill ->
                QuickSkillRow(
                    skill = skill,
                    added = state.isAdded(skill.slug),
                    busy = skill.slug in state.busySlugs,
                    readOnly = false,
                    onSelect = { onSelectSkill(skill.slug) },
                    onToggle = { onToggleSkill(skill.slug) },
                    maxDescriptionLines = 3,
                )
            }
            catalogStatusItems(state = state, onRetry = onRetry)
        }
    }
}

@Composable
private fun SkillLibraryUploadTab(
    githubUrl: String,
    busy: Boolean,
    status: UiText?,
    isError: Boolean,
    onPickPackage: () -> Unit,
    onGitHubUrlChange: (String) -> Unit,
    onImportGitHub: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val scheme = MaterialTheme.colorScheme
    val uploadCd = stringResource(R.string.skill_library_upload_cd)
    val dashColor = scheme.outlineVariant

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.gutter, vertical = spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.lg),
    ) {
        Surface(
            shape = DuagenAIShapeTokens.card,
            color = scheme.surface,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 148.dp)
                    .clip(DuagenAIShapeTokens.card)
                    .drawBehind {
                        val strokePx = sizes.strokeThin.toPx() * 1.5f
                        val radiusPx = 16.dp.toPx()
                        drawRoundRect(
                            color = dashColor,
                            cornerRadius = CornerRadius(radiusPx, radiusPx),
                            style =
                                Stroke(
                                    width = strokePx,
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f),
                                ),
                        )
                    }.clickable(enabled = !busy, role = Role.Button, onClick = onPickPackage)
                    .semantics { contentDescription = uploadCd }
                    .testTag("skill_library_upload_card"),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.lg, vertical = spacing.lg),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                Surface(
                    shape = CircleShape,
                    color = scheme.primaryContainer,
                    contentColor = scheme.onPrimaryContainer,
                    modifier = Modifier.size(MinTouchTarget),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = DuaIcons.CloudUpload,
                            contentDescription = null,
                            modifier = Modifier.size(sizes.iconBase),
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.skill_library_upload_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = scheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.skill_library_upload_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
        }

        SectionDividerLabel(text = stringResource(R.string.skill_library_or_github))

        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            DuaTextField(
                value = githubUrl,
                onValueChange = onGitHubUrlChange,
                enabled = !busy,
                singleLine = true,
                label = { Text(stringResource(R.string.skill_library_github_label)) },
                placeholder = { Text(stringResource(R.string.skill_library_github_placeholder)) },
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .testTag("skill_library_github_input"),
            )
            DuaButton(
                onClick = onImportGitHub,
                enabled = !busy && githubUrl.isNotBlank(),
                modifier =
                    Modifier
                        .align(Alignment.End)
                        .heightIn(min = MinTouchTarget)
                        .testTag("skill_library_import_button"),
            ) {
                Text(
                    text =
                        stringResource(
                            if (busy) R.string.skill_library_importing else R.string.skill_library_import_button,
                        ),
                    maxLines = 1,
                )
            }
        }

        status?.let { message ->
            DuaStatusMessage(
                text = message.asString(),
                style = MaterialTheme.typography.bodyMedium,
                color = if (isError) scheme.error else scheme.primary,
                liveRegionMode = if (isError) LiveRegionMode.Assertive else LiveRegionMode.Polite,
                modifier = Modifier.testTag("skill_library_import_status"),
            )
        }
    }
}

@Composable
private fun SkillLibraryCreateTab(
    prompt: String,
    busy: Boolean,
    draft: GeneratedSkillDraft?,
    saveBusy: Boolean,
    status: UiText?,
    isError: Boolean,
    onPromptChange: (String) -> Unit,
    onApplyTemplate: (String) -> Unit,
    onGenerate: () -> Unit,
    onSaveDraft: () -> Unit,
    onContinueInChat: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val scheme = MaterialTheme.colorScheme
    val sendCd = stringResource(R.string.skill_library_create_send_cd)

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.gutter, vertical = spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.lg),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            DuaTextField(
                value = prompt,
                onValueChange = onPromptChange,
                enabled = !busy,
                minLines = 4,
                maxLines = 6,
                label = { Text(stringResource(R.string.skill_library_create_label)) },
                placeholder = { Text(stringResource(R.string.skill_library_create_placeholder)) },
                shape = RoundedCornerShape(16.dp),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .testTag("skill_library_create_input"),
            )
            Surface(
                onClick = onGenerate,
                enabled = !busy && prompt.isNotBlank(),
                shape = CircleShape,
                color = if (!busy && prompt.isNotBlank()) scheme.primary else scheme.surfaceVariant,
                contentColor = if (!busy && prompt.isNotBlank()) scheme.onPrimary else scheme.onSurfaceVariant,
                modifier =
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(spacing.sm)
                        .size(MinTouchTarget)
                        .semantics { contentDescription = sendCd }
                        .testTag("skill_library_create_send"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (busy) {
                        DuaLoadingIndicator(
                            contentDescription = stringResource(R.string.skill_library_generating),
                            modifier = Modifier.size(20.dp),
                        )
                    } else {
                        Icon(
                            imageVector = DuaIcons.ArrowUp,
                            contentDescription = null,
                            modifier = Modifier.size(sizes.iconBase),
                        )
                    }
                }
            }
        }

        status?.let { message ->
            DuaStatusMessage(
                text = message.asString(),
                style = MaterialTheme.typography.bodyMedium,
                color = if (isError) scheme.error else scheme.primary,
                liveRegionMode = if (isError) LiveRegionMode.Assertive else LiveRegionMode.Polite,
                modifier = Modifier.testTag("skill_library_create_status"),
            )
        }

        if (draft != null) {
            GeneratedDraftCard(
                draft = draft,
                saveBusy = saveBusy,
                onSave = onSaveDraft,
            )
        }

        if (isError && prompt.isNotBlank()) {
            DuaTextButton(
                onClick = onContinueInChat,
                modifier =
                    Modifier
                        .heightIn(min = MinTouchTarget)
                        .testTag("skill_library_continue_chat"),
            ) {
                Text(stringResource(R.string.skill_library_continue_in_chat))
            }
        }

        SectionDividerLabel(text = stringResource(R.string.skill_library_or_template))

        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            for (template in SKILL_STARTER_TEMPLATES) {
                val title = stringResource(template.titleRes)
                val description = stringResource(template.descriptionRes)
                DuaCard(
                    onClick = { onApplyTemplate("$title: $description") },
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .testTag("skill_library_template_${template.id}"),
                ) {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = MinTouchTarget)
                                .padding(spacing.md),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = scheme.primaryContainer,
                            contentColor = scheme.onPrimaryContainer,
                            modifier = Modifier.size(36.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = template.icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        Spacer(Modifier.width(spacing.md))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleSmall,
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = description,
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(spacing.md))
    }
}

@Composable
private fun GeneratedDraftCard(
    draft: GeneratedSkillDraft,
    saveBusy: Boolean,
    onSave: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = DuagenAIShapeTokens.card,
        color = scheme.surface,
        border = BorderStroke(LocalDuaGenAISizes.current.strokeThin, scheme.outlineVariant),
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag("skill_library_generated_draft"),
    ) {
        Column(
            modifier = Modifier.padding(spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Text(
                text = draft.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
            )
            if (draft.summary.isNotBlank()) {
                Text(
                    text = draft.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
            if (draft.body.isNotBlank()) {
                Text(
                    text = draft.body,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurface,
                    maxLines = 6,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            DuaButton(
                onClick = onSave,
                enabled = !saveBusy,
                variant = DuaButtonVariant.Primary,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = MinTouchTarget)
                        .testTag("skill_library_save_draft"),
            ) {
                Text(
                    text =
                        stringResource(
                            if (saveBusy) R.string.skill_library_saving_skill else R.string.skill_library_save_skill,
                        ),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun SectionDividerLabel(text: String) {
    val spacing = LocalDuaGenAISpacing.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        DuaDivider(modifier = Modifier.weight(1f))
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        DuaDivider(modifier = Modifier.weight(1f))
    }
}
