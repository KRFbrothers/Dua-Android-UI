package ai.duagenai.design.feature.settings.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.data.SkillsRepository
import ai.duagenai.design.core.designsystem.DuagenAIShapeTokens
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.LocalGlassSource
import ai.duagenai.design.core.designsystem.TeamilyMonoStyle
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.frostedChromeShadow
import ai.duagenai.design.core.designsystem.frostedGlass
import ai.duagenai.design.core.designsystem.rememberReduceMotion
import ai.duagenai.design.core.model.GeneratedSkillDraft
import ai.duagenai.design.core.model.PluginCategory
import ai.duagenai.design.core.model.PluginItem
import ai.duagenai.design.core.model.PluginType
import ai.duagenai.design.core.ui.CatalogFilterRow
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.DuaCard
import ai.duagenai.design.core.ui.DuaChip
import ai.duagenai.design.core.ui.DuaDivider
import ai.duagenai.design.core.ui.DuaIconButton
import ai.duagenai.design.core.ui.DuaIcons
import ai.duagenai.design.core.ui.DuaLoadingIndicator
import ai.duagenai.design.core.ui.DuaSearchField
import ai.duagenai.design.core.ui.DuaSegment
import ai.duagenai.design.core.ui.DuaSegmentedControl
import ai.duagenai.design.core.ui.DuaSheet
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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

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
        onPluginQueryChange = viewModel::onPluginQueryChange,
        onPluginCategorySelect = viewModel::onPluginCategorySelect,
        onConnectedPillClick = viewModel::onConnectedPillClick,
        onTogglePlugin = viewModel::togglePlugin,
        onSelectPlugin = viewModel::selectPlugin,
        onDismissPlugin = viewModel::dismissPlugin,
        onToggleMarquee = viewModel::toggleMarquee,
        onShuffleFeatured = viewModel::shuffleFeatured,
        onLoadMorePlugins = viewModel::loadMorePlugins,
        onRetryPlugins = viewModel::retryPlugins,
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
    onPluginQueryChange: (String) -> Unit = {},
    onPluginCategorySelect: (PluginCategory) -> Unit = {},
    onConnectedPillClick: () -> Unit = {},
    onTogglePlugin: (String) -> Unit = {},
    onSelectPlugin: (String) -> Unit = {},
    onDismissPlugin: () -> Unit = {},
    onToggleMarquee: () -> Unit = {},
    onShuffleFeatured: () -> Unit = {},
    onLoadMorePlugins: () -> Unit = {},
    onRetryPlugins: () -> Unit = {},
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

    val plugins = state.plugins
    val pluginsShown = plugins.availability == PluginsAvailability.Available
    val glassSource = LocalGlassSource.current ?: rememberHazeState()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        modifier = Modifier.testTag("skill_library_screen"),
    ) { innerPadding ->
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .navigationBarsPadding(),
            ) {
                // Room for the floating top chrome that is drawn over this column.
                Spacer(
                    Modifier
                        .statusBarsPadding()
                        .height(64.dp),
                )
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
                            .hazeSource(glassSource)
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
                            if (pluginsShown) {
                                PluginsHubContent(
                                    state = plugins,
                                    glassSource = glassSource,
                                    onCategorySelect = onPluginCategorySelect,
                                    onTogglePlugin = onTogglePlugin,
                                    onSelectPlugin = onSelectPlugin,
                                    onToggleMarquee = onToggleMarquee,
                                    onShuffle = onShuffleFeatured,
                                    onLoadMore = onLoadMorePlugins,
                                    onRetry = onRetryPlugins,
                                )
                            } else {
                                Column(
                                    modifier =
                                        Modifier
                                            .fillMaxSize()
                                            .hazeSource(glassSource),
                                ) {
                                    if (plugins.availability == PluginsAvailability.Unavailable) {
                                        DuaStatusMessage(
                                            text = stringResource(R.string.plugins_hub_not_available),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier =
                                                Modifier
                                                    .padding(horizontal = spacing.gutter, vertical = spacing.xs)
                                                    .testTag("plugins_not_available"),
                                        )
                                    }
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
                            }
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
                                modifier = Modifier.hazeSource(glassSource),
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
                                modifier = Modifier.hazeSource(glassSource),
                            )
                        }
                    }
                }
            }
            CompositionLocalProvider(LocalGlassSource provides glassSource) {
                PluginsTopChrome(
                    connectedCount = if (pluginsShown) plugins.connectedCount else null,
                    connectedSelected = plugins.category == PluginCategory.Connected,
                    onClose = onBack,
                    onConnectedClick = {
                        if (state.selectedTab != SkillLibraryTab.Browse) onSelectTab(SkillLibraryTab.Browse)
                        onConnectedPillClick()
                    },
                    modifier = Modifier.align(Alignment.TopCenter),
                )
                if (pluginsShown && state.selectedTab == SkillLibraryTab.Browse) {
                    PluginsSearchPill(
                        query = plugins.query,
                        onQueryChange = onPluginQueryChange,
                        modifier =
                            Modifier
                                .align(Alignment.BottomCenter)
                                .imePadding()
                                .navigationBarsPadding()
                                .padding(horizontal = spacing.gutter, vertical = spacing.md),
                    )
                }
            }
        }
    }

    val selectedPlugin = plugins.selected
    if (pluginsShown && selectedPlugin != null) {
        PluginDetailSheet(
            item = selectedPlugin,
            busy = selectedPlugin.id in plugins.busyIds,
            onDismiss = onDismissPlugin,
            onToggle = { onTogglePlugin(selectedPlugin.id) },
        )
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
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val scheme = MaterialTheme.colorScheme
    val uploadCd = stringResource(R.string.skill_library_upload_cd)
    val dashColor = scheme.outlineVariant

    Column(
        modifier =
            modifier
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
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val scheme = MaterialTheme.colorScheme
    val sendCd = stringResource(R.string.skill_library_create_send_cd)

    Column(
        modifier =
            modifier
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
                shape = TeamilyShapes.lg,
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

// ---------------------------------------------------------------------------------------------
// Plugins Hub: the Browse tab once GET /api/plugins answers. Until then, and when the server does
// not have it yet (404, 501, 503), the skill catalog above stays on screen.
// ---------------------------------------------------------------------------------------------

private const val MARQUEE_SPEED_DP_PER_SECOND = 24f

private val PLUGINS_FILTER_CHIPS =
    listOf(
        PluginCategory.All to R.string.plugins_hub_filter_all,
        PluginCategory.Connected to R.string.plugins_hub_filter_connected,
        PluginCategory.Pack to R.string.plugins_hub_filter_packs,
        PluginCategory.Connector to R.string.plugins_hub_filter_connectors,
        PluginCategory.Files to R.string.plugins_hub_filter_files,
    )

/** Lucide icon for a server [PluginItem.iconName]; unknown names fall back by plugin type. */
internal fun pluginIcon(item: PluginItem): ImageVector =
    when (item.iconName.trim().lowercase(Locale.US)) {
        "palette" -> DuaIcons.Palette
        "file-text" -> DuaIcons.FileText
        "hammer" -> DuaIcons.Hammer
        "plug" -> DuaIcons.Plug
        "package" -> DuaIcons.Package
        "search" -> DuaIcons.Search
        "sparkles" -> DuaIcons.Sparkles
        "puzzle" -> DuaIcons.Puzzle
        "wrench" -> DuaIcons.Wrench
        "globe" -> DuaIcons.Globe
        "code", "code-2" -> DuaIcons.Code2
        else -> if (item.type == PluginType.Connector) DuaIcons.Plug else DuaIcons.Package
    }

@Composable
private fun transportLabel(transport: String?): String =
    if (transport?.trim()?.lowercase(Locale.US) == "streamable-http") {
        stringResource(R.string.plugins_hub_transport_streamable_http)
    } else {
        stringResource(R.string.plugins_hub_transport_remote)
    }

@Composable
private fun pluginMetaLabel(item: PluginItem): String =
    if (item.type == PluginType.Pack) {
        pluralStringResource(R.plurals.plugins_hub_pack_meta, item.skillCount, item.skillCount)
    } else {
        stringResource(R.string.plugins_hub_connector_meta, transportLabel(item.transport))
    }

@Composable
private fun pluginActionLabel(item: PluginItem): String =
    when {
        item.type == PluginType.Connector && item.connected -> stringResource(R.string.plugins_hub_connected)
        item.type == PluginType.Connector -> stringResource(R.string.plugins_hub_connect)
        item.connected -> stringResource(R.string.plugins_hub_added)
        else -> stringResource(R.string.plugins_hub_add)
    }

@Composable
private fun pluginActionCd(item: PluginItem): String =
    when {
        item.type == PluginType.Connector && item.connected -> {
            stringResource(R.string.plugins_hub_disconnect_cd, item.title)
        }

        item.type == PluginType.Connector -> {
            stringResource(R.string.plugins_hub_connect_cd, item.title)
        }

        item.connected -> {
            stringResource(R.string.plugins_hub_remove_cd, item.title)
        }

        else -> {
            stringResource(R.string.plugins_hub_add_cd, item.title)
        }
    }

/** Floating frosted top chrome: a close circle on the left and the "<N> connected" pill on the right. */
@Composable
private fun PluginsTopChrome(
    connectedCount: Int?,
    connectedSelected: Boolean,
    onClose: () -> Unit,
    onConnectedClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = spacing.gutter, vertical = spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            onClick = onClose,
            shape = CircleShape,
            color = Color.Transparent,
            shadowElevation = 0.dp,
            modifier =
                Modifier
                    .frostedChromeShadow(CircleShape)
                    .frostedGlass(CircleShape)
                    .size(sizes.touchTarget)
                    .testTag("skill_library_back"),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = DuaIcons.X,
                    contentDescription = stringResource(R.string.plugins_hub_close_cd),
                    tint = scheme.onSurface,
                    modifier = Modifier.size(sizes.iconBase),
                )
            }
        }
        Spacer(Modifier.weight(1f))
        if (connectedCount != null) {
            val label =
                pluralStringResource(R.plurals.plugins_hub_connected_count, connectedCount, connectedCount)
            val cd = stringResource(R.string.plugins_hub_connected_cd, label)
            Surface(
                onClick = onConnectedClick,
                shape = CircleShape,
                color = Color.Transparent,
                border = if (connectedSelected) BorderStroke(spacing.xxs, scheme.primary) else null,
                shadowElevation = 0.dp,
                modifier =
                    Modifier
                        .frostedChromeShadow(CircleShape)
                        .frostedGlass(CircleShape)
                        .heightIn(min = sizes.touchTarget)
                        .semantics {
                            contentDescription = cd
                            selected = connectedSelected
                        }.testTag("plugins_connected_pill"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = spacing.lg),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    if (connectedSelected) {
                        Icon(
                            imageVector = DuaIcons.Check,
                            contentDescription = null,
                            tint = scheme.primary,
                            modifier = Modifier.size(sizes.avatarBadge).testTag("plugins_connected_pill_check"),
                        )
                    } else {
                        Box(
                            modifier =
                                Modifier
                                    .size(spacing.sm)
                                    .clip(CircleShape)
                                    .background(scheme.outline),
                        )
                    }
                    Text(
                        text = label,
                        style =
                            MaterialTheme.typography.labelLarge.copy(
                                fontWeight =
                                    if (connectedSelected) {
                                        FontWeight.Bold
                                    } else {
                                        MaterialTheme.typography.labelLarge.fontWeight
                                    },
                            ),
                        color = if (connectedSelected) scheme.primary else scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun PluginsHubContent(
    state: PluginsHubUiState,
    glassSource: HazeState,
    onCategorySelect: (PluginCategory) -> Unit,
    onTogglePlugin: (String) -> Unit,
    onSelectPlugin: (String) -> Unit,
    onToggleMarquee: () -> Unit,
    onShuffle: () -> Unit,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val reduceMotion = rememberReduceMotion()
    val listState = rememberLazyListState()

    LaunchedEffect(listState, state.hasMore, state.items.size) {
        snapshotFlow {
            listState.layoutInfo.visibleItemsInfo
                .lastOrNull()
                ?.index ?: -1
        }.distinctUntilChanged()
            .collect { lastVisible ->
                val total = listState.layoutInfo.totalItemsCount
                if (state.hasMore && total > 0 && lastVisible >= total - 4) {
                    onLoadMore()
                }
            }
    }

    LazyColumn(
        state = listState,
        contentPadding =
            PaddingValues(
                start = spacing.gutter,
                end = spacing.gutter,
                top = spacing.xs,
                bottom = 96.dp,
            ),
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
        modifier =
            Modifier
                .fillMaxSize()
                .testTag("plugins_hub_list"),
    ) {
        item(key = "plugins_header") {
            PluginsHeaderRow(
                playing = state.marqueePlaying && !reduceMotion,
                onToggleMarquee = onToggleMarquee,
                onShuffle = onShuffle,
                modifier = Modifier.hazeSource(glassSource),
            )
        }
        if (state.featured.isNotEmpty()) {
            item(key = "plugins_marquee") {
                PluginsMarquee(
                    items = state.featured,
                    playing = state.marqueePlaying,
                    reduceMotion = reduceMotion,
                    onOpen = onSelectPlugin,
                )
            }
        }
        item(key = "plugins_filters") {
            PluginsFilterChips(
                selected = state.category,
                onSelect = onCategorySelect,
                modifier = Modifier.hazeSource(glassSource),
            )
        }
        state.toggleError?.let { error ->
            item(key = "plugins_toggle_error") {
                DuaStatusMessage(
                    text = error.asString(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    liveRegionMode = LiveRegionMode.Assertive,
                    modifier = Modifier.hazeSource(glassSource),
                )
            }
        }
        item(key = "plugins_start_here") {
            Text(
                text = stringResource(R.string.plugins_hub_start_here),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier =
                    Modifier
                        .padding(top = spacing.sm)
                        .hazeSource(glassSource)
                        .semantics { heading() },
            )
        }
        if (state.loading && state.items.isEmpty()) {
            item(key = "plugins_loading") {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = spacing.lg)
                            .hazeSource(glassSource),
                    contentAlignment = Alignment.Center,
                ) {
                    DuaLoadingIndicator(
                        contentDescription = stringResource(R.string.plugins_hub_loading),
                    )
                }
            }
        }
        state.error?.let { error ->
            item(key = "plugins_error") {
                Column(
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                    modifier = Modifier.hazeSource(glassSource),
                ) {
                    DuaStatusMessage(
                        text = error.asString(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        liveRegionMode = LiveRegionMode.Assertive,
                    )
                    DuaTextButton(onClick = onRetry) {
                        Text(text = stringResource(R.string.plugins_hub_retry))
                    }
                }
            }
        }
        if (!state.loading && state.error == null && state.items.isEmpty()) {
            item(key = "plugins_empty") {
                Text(
                    text = stringResource(R.string.plugins_hub_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier =
                        Modifier
                            .padding(vertical = spacing.md)
                            .hazeSource(glassSource),
                )
            }
        }
        items(state.items, key = { "plugin_" + it.id }) { plugin ->
            PluginCard(
                item = plugin,
                busy = plugin.id in state.busyIds,
                onOpen = { onSelectPlugin(plugin.id) },
                onToggle = { onTogglePlugin(plugin.id) },
                modifier = Modifier.hazeSource(glassSource),
            )
        }
        if (state.loadingMore) {
            item(key = "plugins_loading_more") {
                Text(
                    text = stringResource(R.string.plugins_hub_loading_more),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier =
                        Modifier
                            .padding(vertical = spacing.sm)
                            .hazeSource(glassSource),
                )
            }
        }
        state.moreError?.let { error ->
            item(key = "plugins_more_error") {
                DuaStatusMessage(
                    text = error.asString(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    liveRegionMode = LiveRegionMode.Assertive,
                    modifier = Modifier.hazeSource(glassSource),
                )
            }
        }
    }
}

@Composable
private fun PluginsHeaderRow(
    playing: Boolean,
    onToggleMarquee: () -> Unit,
    onShuffle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.plugins_hub_title),
            style = MaterialTheme.typography.headlineMedium,
            color = scheme.onSurface,
            modifier =
                Modifier
                    .weight(1f)
                    .semantics { heading() },
        )
        Surface(
            shape = CircleShape,
            color = scheme.surface,
            border = BorderStroke(LocalDuaGenAISizes.current.strokeThin, scheme.outlineVariant),
            modifier = Modifier.testTag("plugins_marquee_controls"),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DuaIconButton(
                    onClick = onToggleMarquee,
                    contentDescription =
                        stringResource(
                            if (playing) R.string.plugins_hub_pause_cd else R.string.plugins_hub_play_cd,
                        ),
                    modifier = Modifier.testTag("plugins_marquee_toggle"),
                ) {
                    Icon(
                        imageVector = if (playing) DuaIcons.Pause else DuaIcons.Play,
                        contentDescription = null,
                        modifier = Modifier.size(LocalDuaGenAISizes.current.iconBase),
                    )
                }
                DuaIconButton(
                    onClick = onShuffle,
                    contentDescription = stringResource(R.string.plugins_hub_shuffle_cd),
                    modifier = Modifier.testTag("plugins_shuffle"),
                ) {
                    Icon(
                        imageVector = DuaIcons.Shuffle,
                        contentDescription = null,
                        modifier = Modifier.size(LocalDuaGenAISizes.current.iconBase),
                    )
                }
            }
        }
    }
}

/**
 * Two rows of featured plugin pills that drift sideways. The offset lives in a [MutableFloatState]
 * that only the draw phase reads ([graphicsLayer]), so moving it never recomposes the pills.
 * Under Reduce Motion, or when paused, it stays still and can be scrolled by hand.
 */
@Composable
private fun PluginsMarquee(
    items: List<PluginItem>,
    playing: Boolean,
    reduceMotion: Boolean,
    onOpen: (String) -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val density = LocalDensity.current
    val moving = playing && !reduceMotion && items.size > 1
    val offset = remember { mutableFloatStateOf(0f) }
    var copyWidthPx by remember { mutableIntStateOf(0) }
    val gapPx = with(density) { spacing.sm.toPx() }
    val speedPx = with(density) { MARQUEE_SPEED_DP_PER_SECOND.dp.toPx() }

    LaunchedEffect(moving, copyWidthPx) {
        if (!moving || copyWidthPx <= 0) return@LaunchedEffect
        val period = copyWidthPx + gapPx
        var last = 0L
        while (isActive) {
            withFrameNanos { now ->
                if (last != 0L) {
                    val step = (now - last) / 1_000_000_000f * speedPx
                    offset.floatValue = (offset.floatValue + step) % period
                }
                last = now
            }
        }
    }

    val top = remember(items) { items.filterIndexed { index, _ -> index % 2 == 0 } }
    val bottom = remember(items) { items.filterIndexed { index, _ -> index % 2 == 1 } }
    val manualScroll = rememberScrollState()
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .clipToBounds()
                .then(if (moving) Modifier else Modifier.horizontalScroll(manualScroll))
                .testTag(if (moving) "plugins_marquee_playing" else "plugins_marquee_paused"),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            modifier =
                Modifier.graphicsLayer {
                    translationX = if (moving) -offset.floatValue else 0f
                },
        ) {
            repeat(if (moving) 2 else 1) { copy ->
                Column(
                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                    modifier =
                        if (copy == 0) {
                            Modifier.onSizeChanged { copyWidthPx = it.width }
                        } else {
                            Modifier.clearAndSetSemantics {}
                        },
                ) {
                    MarqueeRow(items = top, onOpen = onOpen)
                    if (bottom.isNotEmpty()) {
                        MarqueeRow(items = bottom, onOpen = onOpen)
                    }
                }
            }
        }
    }
}

@Composable
private fun MarqueeRow(
    items: List<PluginItem>,
    onOpen: (String) -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
        items.forEach { plugin ->
            PluginMarqueePill(item = plugin, onClick = { onOpen(plugin.id) })
        }
    }
}

@Composable
private fun PluginMarqueePill(
    item: PluginItem,
    onClick: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    val cd = stringResource(R.string.plugins_hub_open_cd, item.title)
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = scheme.surface,
        border = BorderStroke(LocalDuaGenAISizes.current.strokeThin, scheme.outlineVariant),
        modifier =
            Modifier
                .heightIn(min = MinTouchTarget)
                .semantics { contentDescription = cd }
                .testTag("plugins_marquee_" + item.id),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = spacing.lg),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Icon(
                imageVector = pluginIcon(item),
                contentDescription = null,
                tint = if (item.connected) scheme.primary else scheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = item.title,
                style = MaterialTheme.typography.labelLarge,
                color = scheme.onSurface,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun PluginsFilterChips(
    selected: PluginCategory,
    onSelect: (PluginCategory) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .selectableGroup()
                .testTag("plugins_filter_chips"),
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        PLUGINS_FILTER_CHIPS.forEach { (category, labelRes) ->
            DuaChip(
                label = stringResource(labelRes),
                selected = category == selected,
                onClick = { onSelect(category) },
                role = Role.RadioButton,
                modifier = Modifier.testTag("plugins_filter_" + category.query),
            )
        }
    }
}

/** Matte plugin card: icon badge, title, 2-line description, meta tag and the state pill. */
@Composable
private fun PluginCard(
    item: PluginItem,
    busy: Boolean,
    onOpen: () -> Unit,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    val openCd = stringResource(R.string.plugins_hub_open_cd, item.title)
    Surface(
        onClick = onOpen,
        shape = TeamilyShapes.lg,
        color = scheme.surface,
        border = BorderStroke(LocalDuaGenAISizes.current.strokeThin, scheme.outlineVariant),
        modifier =
            modifier
                .fillMaxWidth()
                .semantics { contentDescription = openCd }
                .testTag("plugin_card_" + item.id),
    ) {
        Row(
            modifier = Modifier.padding(spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            PluginIconBadge(item = item)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (item.description.isNotBlank()) {
                    Text(
                        text = item.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                PluginMetaTag(text = pluginMetaLabel(item))
            }
            PluginActionPill(item = item, busy = busy, onToggle = onToggle)
        }
    }
}

@Composable
private fun PluginIconBadge(item: PluginItem) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = TeamilyShapes.md,
        color = scheme.surfaceVariant,
        modifier = Modifier.size(MinTouchTarget),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = pluginIcon(item),
                contentDescription = null,
                tint = scheme.onSurface,
                modifier = Modifier.size(LocalDuaGenAISizes.current.iconBase),
            )
        }
    }
}

@Composable
private fun PluginMetaTag(text: String) {
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = CircleShape,
        color = scheme.surfaceVariant,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.merge(TeamilyMonoStyle),
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = spacing.sm, vertical = spacing.xxs),
        )
    }
}

@Composable
private fun PluginActionPill(
    item: PluginItem,
    busy: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    val cd = pluginActionCd(item)
    Surface(
        onClick = onToggle,
        enabled = !busy,
        shape = CircleShape,
        color = if (item.connected) scheme.primaryContainer else scheme.surface,
        border =
            if (item.connected) {
                null
            } else {
                BorderStroke(LocalDuaGenAISizes.current.strokeThin, scheme.outline)
            },
        modifier =
            modifier
                .heightIn(min = MinTouchTarget)
                .semantics { contentDescription = cd }
                .testTag("plugin_toggle_" + item.id),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = spacing.lg),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            if (item.connected) {
                Icon(
                    imageVector = DuaIcons.Check,
                    contentDescription = null,
                    tint = scheme.onPrimaryContainer,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                text = pluginActionLabel(item),
                style = MaterialTheme.typography.labelLarge,
                color = if (item.connected) scheme.onPrimaryContainer else scheme.onSurface,
                maxLines = 1,
            )
        }
    }
}

/** Bottom floating frosted search pill. Typing goes to the ViewModel, which debounces the request. */
@Composable
private fun PluginsSearchPill(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val scheme = MaterialTheme.colorScheme
    val hint = stringResource(R.string.plugins_hub_search_hint)
    val textStyle = MaterialTheme.typography.bodyMedium
    val fieldState = rememberTextFieldState(initialText = query)
    val currentQuery by rememberUpdatedState(query)
    val currentOnQueryChange by rememberUpdatedState(onQueryChange)
    var lastEmittedQuery by remember { mutableStateOf(query) }

    LaunchedEffect(query) {
        if (query != lastEmittedQuery && fieldState.text.toString() != query) {
            fieldState.setTextAndPlaceCursorAtEnd(query)
        }
        lastEmittedQuery = query
    }
    LaunchedEffect(fieldState) {
        snapshotFlow { fieldState.text.toString() }
            .collect { newText ->
                lastEmittedQuery = newText
                if (newText != currentQuery) {
                    currentOnQueryChange(newText)
                }
            }
    }
    Surface(
        shape = CircleShape,
        color = Color.Transparent,
        shadowElevation = 0.dp,
        modifier =
            modifier
                .frostedChromeShadow(CircleShape)
                .frostedGlass(CircleShape)
                .heightIn(min = sizes.touchTarget),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = sizes.touchTarget)
                    .padding(start = spacing.lg, end = spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = DuaIcons.Search,
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(sizes.iconBase),
            )
            Spacer(Modifier.width(spacing.sm))
            BasicTextField(
                state = fieldState,
                lineLimits = TextFieldLineLimits.SingleLine,
                textStyle = textStyle.copy(color = scheme.onSurface),
                cursorBrush = SolidColor(scheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier =
                    Modifier
                        .weight(1f)
                        .semantics { contentDescription = hint }
                        .testTag("plugins_search"),
                decorator = { innerTextField ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (fieldState.text.isEmpty()) {
                            Text(
                                text = hint,
                                style = textStyle,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                        innerTextField()
                    }
                },
            )
            if (fieldState.text.isNotEmpty()) {
                DuaIconButton(
                    onClick = {
                        fieldState.clearText()
                        lastEmittedQuery = ""
                        onQueryChange("")
                    },
                    contentDescription = stringResource(R.string.plugins_hub_search_clear_cd),
                    modifier = Modifier.testTag("plugins_search_clear"),
                ) {
                    Icon(
                        imageVector = DuaIcons.X,
                        contentDescription = null,
                        modifier = Modifier.size(sizes.iconBase),
                    )
                }
            }
        }
    }
}

/** Plugin detail sheet: full description, included skills as mono chips, transport badge and the CTA. */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun PluginDetailSheet(
    item: PluginItem,
    busy: Boolean,
    onDismiss: () -> Unit,
    onToggle: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    DuaSheet(
        onDismissRequest = onDismiss,
        containerColor = scheme.surface,
        modifier = Modifier.testTag("plugin_detail_sheet"),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = spacing.gutter, vertical = spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                PluginIconBadge(item = item)
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = scheme.onSurface,
                    modifier =
                        Modifier
                            .weight(1f)
                            .semantics { heading() },
                )
            }
            if (item.description.isNotBlank()) {
                Text(
                    text = item.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                )
            }
            PluginMetaTag(
                text =
                    if (item.type == PluginType.Connector) {
                        stringResource(R.string.plugins_hub_security_connector, transportLabel(item.transport))
                    } else {
                        stringResource(R.string.plugins_hub_security_pack)
                    },
            )
            if (item.skills.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.plugins_hub_included_skills),
                    style = MaterialTheme.typography.titleSmall,
                    color = scheme.onSurface,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                    modifier = Modifier.testTag("plugin_detail_skills"),
                ) {
                    item.skills.forEach { skill ->
                        Surface(
                            shape = TeamilyShapes.xs,
                            color = scheme.surfaceVariant,
                            border = BorderStroke(LocalDuaGenAISizes.current.strokeThin, scheme.outlineVariant),
                        ) {
                            Text(
                                text = skill.slug,
                                style = MaterialTheme.typography.labelMedium.merge(TeamilyMonoStyle),
                                color = scheme.onSurface,
                                modifier =
                                    Modifier
                                        .padding(horizontal = spacing.sm, vertical = spacing.xs)
                                        .testTag("plugin_skill_chip_" + skill.slug),
                            )
                        }
                    }
                }
            }
            PluginActionPill(
                item = item,
                busy = busy,
                onToggle = onToggle,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .testTag("plugin_detail_cta"),
            )
            Spacer(Modifier.height(spacing.sm))
        }
    }
}
