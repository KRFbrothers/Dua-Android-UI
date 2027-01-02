
@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package ai.duagenai.design.feature.memory.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.data.MemoryRepository
import ai.duagenai.design.core.data.MemoryUiState
import ai.duagenai.design.core.data.PROFILE_MEMORY_ID
import ai.duagenai.design.core.designsystem.DuaAnimatedVisibility
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.LocalGlassSource
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.model.ArtifactPane
import ai.duagenai.design.core.model.MemoryItem
import ai.duagenai.design.core.model.MemoryReorganizeResult
import ai.duagenai.design.core.model.MemoryVersion
import ai.duagenai.design.core.model.nextActionsFromMemoryBody
import ai.duagenai.design.core.ui.DuaAlertDialog
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.DuaIcons
import ai.duagenai.design.core.ui.DuaSegment
import ai.duagenai.design.core.ui.DuaSegmentedControl
import ai.duagenai.design.core.ui.DuaSheet
import ai.duagenai.design.core.ui.ScrollableCentered
import ai.duagenai.design.core.ui.SpaceActionSheet
import ai.duagenai.design.core.ui.SpaceListSkeleton
import ai.duagenai.design.core.ui.SpaceNewItemRequest
import ai.duagenai.design.core.ui.SpaceNewItemSheet
import ai.duagenai.design.core.ui.SpacePagingFooter
import ai.duagenai.design.core.ui.SpaceShell
import ai.duagenai.design.core.ui.UrlLauncher
import ai.duagenai.design.core.ui.rememberDuaHaptics
import ai.duagenai.design.core.ui.rememberUrlOpener
import android.content.ClipData
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.MutableCreationExtras
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.launch
import java.util.Locale
import ai.duagenai.design.feature.memory.ui.MemoryUiState as MemoryTabState

/* ============================================================================
 *  Space, the Memory tab (owner decision 1 Jan 2027: "Reference jaisa", Memory part)
 * ============================================================================
 *
 *  The same header as the Canvases tab, then the List | Graph switch. The list is three cards (My
 *  Profile, Next Actions, My Artifacts) over the memories in folding topics; the graph draws the same
 *  memories as named dots. A tap opens a memory's page ([MemoryPageScreen]) in place of the list;
 *  press and hold, and the page's 3-dot button, open its actions ([memoryActions]).
 *
 *  The data comes from [MemoryRepository], never from a list in this file. The screen draws exactly
 *  one of: the skeleton, the empty state, the no-match state, the list or the graph, or the error
 *  with the one action that can help.
 *
 *  Every colour comes from MaterialTheme.colorScheme or the theme palette, and every gap from
 *  LocalDuaGenAISpacing, so light and dark are both correct by construction.
 * ==========================================================================*/

/**
 * The category filters the chip row offers.
 *
 * [All] is the empty filter. Every other entry matches one memory `category`
 * exactly — the same human labels [MemoryItem.category] carries, so the chip set
 * cannot drift from the data without a compile-time-visible change here.
 *
 * [Task] and [Note] are real memory types the product will produce but that the
 * demo set has none of yet. They are here for the same two reasons the Artifacts
 * filter carries Link/Code: the filter set should cover the types the product
 * actually makes, and they are what makes the no-match panel REACHABLE — with
 * only the three populated categories every chip matched something and that
 * state could never be seen.
 */
enum class MemoryCategory(
    val label: String,
    @StringRes val labelRes: Int,
) {
    All("All", R.string.memory_category_all),
    Project("Project", R.string.memory_category_project),
    Preference("Preference", R.string.memory_category_preference),
    Finance("Finance", R.string.memory_category_finance),
    Task("Task", R.string.memory_category_task),
    Note("Note", R.string.memory_category_note),
    ;

    /** True when [item] passes this filter. */
    fun matches(item: MemoryItem): Boolean = this == All || item.category == label
}

/**
 * Where a memory actually goes when the user taps "Share".
 *
 * A `fun interface`, so a lambda is a sharer: `MemorySharer { text, url -> \u2026 }`.
 * The default implementation hands the payload to the platform's OWN share sheet
 * (an ACTION_SEND intent); a test supplies its own and observes the payload
 * without leaving the process \u2014 the same seam [UrlLauncher] gives the URL path.
 *
 * @param text the memory's text (title + summary). Never blank.
 * @param url the memory's source URL, or null when it has none. The default
 *   implementation appends it to the shared text when present.
 */
fun interface MemorySharer {
    fun share(
        text: String,
        url: String?,
    )
}

/**
 * The [MemorySharer] a composable should use.
 *
 * Defaults to the platform share sheet: an ACTION_SEND intent carrying the
 * memory's text (and its URL when it has one), launched through a chooser so the
 * user picks the target app. No new library \u2014 `Intent` is the platform. Pass
 * [sharer] to override it \u2014 that is the hook the tests use.
 */
@Composable
fun rememberMemorySharer(sharer: MemorySharer? = null): MemorySharer {
    val context = LocalContext.current
    val chooserTitle = stringResource(R.string.memory_share_cd)
    return remember(sharer, context, chooserTitle) {
        sharer ?: MemorySharer { text, url ->
            val body = if (url.isNullOrBlank()) text else "$text\n\n$url"
            val send =
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, body)
                }
            context.startActivity(Intent.createChooser(send, chooserTitle))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemoryScreen(
    repository: MemoryRepository,
    modifier: Modifier = Modifier,
    /**
     * How "Open link" opens a memory's web address.
     *
     * Kept as a plain `(String) -> Unit` so a test can observe the intent without
     * leaving the process. It is wrapped into a [UrlLauncher] and handed to the
     * shared [UrlOpener], the same helper the Canvases tab uses, so the two
     * screens cannot drift. Defaults to the platform handler.
     */
    onOpenInNewTab: ((String) -> Unit)? = null,
    /**
     * How "Share" hands the memory to the platform.
     *
     * Kept as a plain `(String, String?) -> Unit` (text, url) so a test can
     * observe the payload without leaving the process. It is wrapped into a
     * [MemorySharer]; the default is the platform's own share sheet (an
     * ACTION_SEND intent). No new library.
     */
    onShare: ((String, String?) -> Unit)? = null,
    /**
     * Opens the sign-in surface (Profile).
     *
     * A 401 is NOT retryable — tapping Retry on it can never succeed, because the
     * request will go out anonymous again. The error state therefore offers
     * "Sign in" instead of "Retry" when the failure is an auth failure.
     */
    onSignIn: () -> Unit = {},
    /** The app's bottom dock. The nav host passes the shared [HomeBottomNav]. */
    bottomBar: @Composable () -> Unit = {},
) {
    val viewModel: MemoryViewModel =
        viewModel(
            key = "memory:${System.identityHashCode(repository)}",
            factory = MemoryViewModel.Factory,
            extras =
                MutableCreationExtras().apply {
                    set(MemoryViewModel.REPOSITORY_KEY, repository)
                },
        )
    androidx.compose.runtime.LaunchedEffect(repository) {
        viewModel.bind(repository)
        repository.load()
    }
    MemoryRoute(
        viewModel = viewModel,
        modifier = modifier,
        onOpenInNewTab = onOpenInNewTab,
        onShare = onShare,
        onSignIn = onSignIn,
        bottomBar = bottomBar,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemoryScreen(
    uiState: MemoryTabState,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
    onQueryChange: (String) -> Unit = {},
    onCategoryChange: (MemoryCategory) -> Unit = {},
    onRefresh: () -> Unit = {},
    onRetry: () -> Unit = {},
    onDelete: (MemoryItem, String, String) -> Unit = { _, _, _ -> },
    onForget: (MemoryItem, String, String) -> Unit = { _, _, _ -> },
    onShowSnackbar: (String) -> Unit = {},
    onOpenInNewTab: ((String) -> Unit)? = null,
    onShare: ((String, String?) -> Unit)? = null,
    onSignIn: () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    onTopicChange: (String?) -> Unit = {},
    onTagChange: (String?) -> Unit = {},
    onSortByUpdatesChange: (Boolean) -> Unit = {},
    onOpenPage: (MemoryItem) -> Unit = {},
    onClosePage: () -> Unit = {},
    onSavePage: (MemoryItem, MemoryPageEdit, String) -> Unit = { _, _, _ -> },
    /** Runs a reorganize pass; the argument turns its result into the snackbar text. */
    onReorganize: ((MemoryReorganizeResult) -> String) -> Unit = {},
    onOpenHistory: (MemoryItem) -> Unit = {},
    onCloseHistory: () -> Unit = {},
    onRestoreVersion: (MemoryItem, MemoryVersion, String) -> Unit = { _, _, _ -> },
    /** The Space header's Artifact cell: back to the Artifact pane. */
    onSelectArtifact: () -> Unit = {},
    /** The `+` sheet's Make with Dua: starts a new chat. */
    onNew: () -> Unit = {},
    /** A template picked in the `+` sheet: starts a new chat with its prompt. Null hides the templates. */
    onTemplate: ((String) -> Unit)? = null,
    /** The header's menu circle: opens the Sidebar. Null hides it. */
    onOpenDrawer: (() -> Unit)? = null,
    /** Creates a new memory page from the Memory `+` button. */
    onCreatePage: ((title: String, topic: String, body: String, failureMessage: String) -> Unit)? = null,
    /** Clears any inline error from a failed create attempt when the create sheet opens or closes. */
    onClearCreatePageError: () -> Unit = {},
    /** Appends the next page (the Load more button and the bottom-of-list trigger). */
    onLoadMore: () -> Unit = {},
    /** The inline retry row after a failed next page. */
    onRetryLoadMore: () -> Unit = {},
    /** "Mark all memories read" in the press-and-hold actions; the argument is the failure snackbar text. */
    onMarkAllRead: (String) -> Unit = {},
    /** Opens the chat a memory came from; null hides "Open source chat". */
    onOpenSourceChat: ((MemoryItem) -> Unit)? = null,
    /** Opens the Next Actions screen; null opens the page Dua wrote instead. */
    onOpenNextActions: (() -> Unit)? = null,
    /** Opens My Artifacts; null hides its card. */
    onOpenMyArtifacts: (() -> Unit)? = null,
    /** False once it is known that there is nothing in My Artifacts yet. */
    hasArtifacts: Boolean = true,
) {
    val context = LocalContext.current
    val spacing = LocalDuaGenAISpacing.current
    val palette = teamilyPalette()
    val haptics = rememberDuaHaptics()
    // The share seam. The default is the platform share sheet; a test injects
    // its own to observe the payload.
    val memorySharer = rememberMemorySharer(onShare?.let { MemorySharer(it) })
    // The shared opener. The null/blank guard and the "did it open?" answer live
    // in UrlOpener, not here.
    val urlOpener = rememberUrlOpener(onOpenInNewTab?.let { launcher -> UrlLauncher(launcher) })
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val forgottenToastText = stringResource(R.string.memory_forgotten_toast)
    val forgetFailedToastText = stringResource(R.string.memory_forget_failed_toast)
    val deletedToastText = stringResource(R.string.memory_deleted_toast)
    val undoFailedToastText = stringResource(R.string.memory_undo_failed_toast)
    val markAllFailedText = stringResource(R.string.memory_mark_all_read_failed)
    val copiedText = stringResource(R.string.memory_copied_toast)
    val savedMessage = stringResource(R.string.memory_page_saved)
    val restoredMessage = stringResource(R.string.memory_history_restored)
    val exportedText = stringResource(R.string.memory_exported_md)
    val exportFailedText = stringResource(R.string.memory_export_md_failed)
    val updateDone = stringResource(R.string.memory_reorganize_done)
    val updateDoneNoAi = stringResource(R.string.memory_reorganize_done_no_ai)
    val isRefreshing = uiState.isRefreshing
    val all = uiState.memories
    val visible = uiState.visibleMemories
    val query = uiState.searchQuery

    // Ids, not items: a MemoryItem is not saveable, and the list has the newest copy of it.
    // Every way to delete or forget sets one of these, so each has ONE confirmation.
    var pendingDeleteId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingForgetId by rememberSaveable { mutableStateOf<String?>(null) }
    // The memory whose actions are open. Not saved: a rotation closes them.
    var actionsForId by remember { mutableStateOf<String?>(null) }
    // The memory that "Save as a file" is writing, while the system picker is open.
    var exportId by rememberSaveable { mutableStateOf<String?>(null) }
    // My Profile before Dua has written it: an empty page that offers Update.
    var blankProfileOpen by rememberSaveable { mutableStateOf(false) }
    var graph by rememberSaveable { mutableStateOf(false) }
    var foldedTopics by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var filterOpen by rememberSaveable { mutableStateOf(false) }
    var createOpen by rememberSaveable { mutableStateOf(false) }
    var lastCreateSuccessToken by rememberSaveable { mutableIntStateOf(uiState.createPageSuccessToken) }
    LaunchedEffect(uiState.createPageSuccessToken) {
        if (uiState.createPageSuccessToken != lastCreateSuccessToken) {
            lastCreateSuccessToken = uiState.createPageSuccessToken
            createOpen = false
        }
    }
    LaunchedEffect(createOpen) {
        if (createOpen) onClearCreatePageError()
    }
    var newItemOpen by rememberSaveable { mutableStateOf(false) }

    val exportLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")) { uri ->
            val item = all.firstOrNull { it.id == exportId }
            exportId = null
            if (uri == null || item == null) return@rememberLauncherForActivityResult
            val ok =
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(memoryMarkdown(item).toByteArray(Charsets.UTF_8))
                    } != null
                }.getOrDefault(false)
            onShowSnackbar(if (ok) exportedText else exportFailedText)
        }
    // Update wrote the profile while its empty page was open: go on with the real one.
    LaunchedEffect(blankProfileOpen, uiState.profilePage?.id) {
        val profile = uiState.profilePage
        if (blankProfileOpen && profile != null) {
            onOpenPage(profile)
            blankProfileOpen = false
        }
    }
    val profileTitle = stringResource(R.string.memory_card_profile)
    val opened = all.firstOrNull { it.id == uiState.openPageId }
    val page =
        opened ?: if (blankProfileOpen) {
            MemoryItem(
                id = PROFILE_MEMORY_ID,
                title = profileTitle,
                summary = "",
                timestamp = "",
                category = "profile",
            )
        } else {
            null
        }

    // New memory page picked in the Canvases tab's "+" sheet lands here.
    LaunchedEffect(SpaceNewItemRequest.pending) {
        if (SpaceNewItemRequest.take(SpaceNewItemRequest.Kind.MemoryPage) && onCreatePage != null) createOpen = true
    }
    if (newItemOpen) {
        SpaceNewItemSheet(
            onDismiss = { newItemOpen = false },
            onUpload = {
                SpaceNewItemRequest.pending = SpaceNewItemRequest.Kind.Upload
                onSelectArtifact()
            },
            onNewMemoryPage =
                if (onCreatePage != null) {
                    { createOpen = true }
                } else {
                    null
                },
            onMake = onNew,
            onTemplate = onTemplate,
        )
    }

    var dockVisible by remember { mutableStateOf(true) }
    val dockScrollConnection =
        remember {
            object : NestedScrollConnection {
                override fun onPreScroll(
                    available: Offset,
                    source: NestedScrollSource,
                ): Offset {
                    if (available.y < -8f) {
                        dockVisible = false
                    } else if (available.y > 8f) {
                        dockVisible = true
                    }
                    return Offset.Zero
                }
            }
        }
    // Kept here, not in the list, so Back from a page returns to the same place.
    val listState = rememberLazyListState()
    val glassSource = LocalGlassSource.current ?: rememberHazeState()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val listBottomPadding = 104.dp + navBarBottom

    // A memory opens as a full page in place of the list and the dock.
    if (page != null) {
        MemoryPageScreen(
            memory = page,
            saving = uiState.pageSaving,
            snackbarHostState = snackbarHostState,
            onBack = {
                blankProfileOpen = false
                onClosePage()
            },
            onSave = { edit -> onSavePage(page, edit, savedMessage) },
            modifier = modifier,
            history =
                MemoryPageHistory(
                    open = uiState.historyOpen,
                    loading = uiState.historyLoading,
                    versions = uiState.history,
                    restoring = uiState.restoring,
                ),
            onCloseHistory = onCloseHistory,
            onRestore = { version -> onRestoreVersion(page, version, restoredMessage) },
            onOpenMenu =
                if (opened != null) {
                    { actionsForId = opened.id }
                } else {
                    null
                },
            onUpdate = {
                onReorganize { result ->
                    String.format(
                        Locale.getDefault(),
                        if (result.aiSkipped) updateDoneNoAi else updateDone,
                        result.merged,
                        result.topicsRenamed + result.topicsAssigned,
                    )
                }
            },
            updating = uiState.reorganizing,
        )
    } else {
        // Read once per list: the New and Updated marks compare against it.
        val nowMs = remember(all) { System.currentTimeMillis() }
        // The open count on the Next Actions card comes from the page Dua wrote.
        val openActions =
            remember(uiState.nextActionsPage?.body) {
                nextActionsFromMemoryBody(uiState.nextActionsPage?.body.orEmpty()).count { !it.done }
            }
        val filtered = uiState.activeFilterCount > 0
        val unfiltered = query.isBlank() && !filtered
        val clearFilters = {
            onCategoryChange(MemoryCategory.All)
            onTopicChange(null)
            onTagChange(null)
            onSortByUpdatesChange(false)
        }
        val cards: @Composable () -> Unit = {
            MemoryShortcutCards(
                onProfile = { uiState.profilePage?.let(onOpenPage) ?: run { blankProfileOpen = true } },
                onNextActions = { onOpenNextActions?.invoke() ?: uiState.nextActionsPage?.let(onOpenPage) },
                onArtifacts = onOpenMyArtifacts,
                hasProfile = uiState.profilePage != null,
                openActions = openActions,
                hasArtifacts = hasArtifacts,
            )
        }
        val row: @Composable (MemoryItem) -> Unit = { memory ->
            MemoryRow(
                memory = memory,
                badge = memoryBadge(memory, nowMs),
                onOpen = { onOpenPage(memory) },
                onLongPress = { actionsForId = memory.id },
                onForget = { pendingForgetId = memory.id },
                onDelete = { pendingDeleteId = memory.id },
            )
        }
        Scaffold(
            modifier = modifier,
            containerColor = palette.memoryCanvas,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
        ) { inner ->
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(inner)
                        .nestedScroll(dockScrollConnection),
            ) {
                SpaceShell(
                    pane = ArtifactPane.Memory,
                    onSelectPane = { if (it == ArtifactPane.Artifact) onSelectArtifact() },
                    onNew = { newItemOpen = true },
                    onOpenDrawer = onOpenDrawer,
                    query = query,
                    onQueryChange = onQueryChange,
                    searchHint = stringResource(R.string.memory_search_placeholder),
                    filterActive = filtered,
                    filterCount = uiState.activeFilterCount,
                    // The graph has no filter of its own, but one that is already on stays in sight.
                    showFilter = !graph || filtered,
                    onOpenFilter = { filterOpen = true },
                    filterCd = stringResource(R.string.memory_filters_cd),
                    isRefreshing = isRefreshing,
                    onRefresh = onRefresh,
                    modifier = Modifier.fillMaxSize(),
                    viewToggle = {
                        DuaSegmentedControl(
                            segments =
                                listOf(
                                    DuaSegment(label = stringResource(R.string.memory_view_list), icon = DuaIcons.List),
                                    DuaSegment(
                                        label = stringResource(R.string.memory_view_graph),
                                        icon = DuaIcons.Network,
                                    ),
                                ),
                            selectedIndex = if (graph) 1 else 0,
                            onSelect = {
                                haptics.segmentTick()
                                graph = it == 1
                            },
                            role = Role.RadioButton,
                        )
                    },
                ) {
                    when (val s = uiState.loadState) {
                        is MemoryUiState.Loading -> {
                            SpaceListSkeleton(modifier = Modifier.fillMaxSize())
                        }

                        is MemoryUiState.Error -> {
                            ScrollableCentered {
                                MemoryError(
                                    onRetry = onRetry,
                                    // A 401/403 is not retryable, see ArtifactsScreen.
                                    retryable = s.retryable,
                                    onSignIn = onSignIn,
                                    ownerOnly = s.ownerOnly,
                                    modifier = Modifier.padding(horizontal = spacing.gutter),
                                )
                            }
                        }

                        is MemoryUiState.Loaded -> {
                            val listPadding =
                                PaddingValues(
                                    start = spacing.gutter,
                                    end = spacing.gutter,
                                    top = spacing.smd,
                                    bottom = listBottomPadding,
                                )
                            when {
                                // Nothing remembered yet: the cards still open their pages.
                                visible.isEmpty() && unfiltered -> {
                                    LazyColumn(
                                        modifier = Modifier.fillMaxSize().hazeSource(glassSource),
                                        contentPadding = listPadding,
                                    ) {
                                        item(key = "memory_shortcuts") { cards() }
                                        item(key = "memory_empty") {
                                            MemoryEmpty(
                                                onCreate =
                                                    if (onCreatePage != null) {
                                                        { createOpen = true }
                                                    } else {
                                                        null
                                                    },
                                            )
                                        }
                                    }
                                }

                                // The search or the filter hid everything: say so, with a way out,
                                // never a blank area that looks like a broken list.
                                visible.isEmpty() -> {
                                    ScrollableCentered {
                                        MemoryNoMatch(
                                            query = query,
                                            filtered = filtered,
                                            onClear = {
                                                onQueryChange("")
                                                clearFilters()
                                            },
                                            modifier = Modifier.padding(horizontal = spacing.gutter),
                                        )
                                    }
                                }

                                graph -> {
                                    MemoryGraphView(
                                        memories = visible,
                                        onOpenPage = onOpenPage,
                                        bottomPadding = listBottomPadding,
                                        contentModifier = Modifier.hazeSource(glassSource),
                                    )
                                }

                                else -> {
                                    val hasMore = uiState.paging.hasMore
                                    val groups =
                                        remember(visible, uiState.topics, unfiltered, hasMore) {
                                            memoryGroups(visible, uiState.topics, unfiltered, hasMore)
                                        }
                                    LazyColumn(
                                        state = listState,
                                        modifier = Modifier.fillMaxSize().hazeSource(glassSource),
                                        contentPadding = listPadding,
                                    ) {
                                        // The cards show only while nothing is filtered, so a search
                                        // result is never pushed down.
                                        if (unfiltered) {
                                            item(key = "memory_shortcuts") {
                                                Box(Modifier.padding(bottom = spacing.smd)) { cards() }
                                            }
                                        }
                                        if (uiState.sortByUpdates || groups.isEmpty()) {
                                            items(visible, key = { it.id }) { memory -> row(memory) }
                                        } else {
                                            groups.forEach { group ->
                                                // A search opens every topic, or its result could stay hidden.
                                                val expanded = query.isNotBlank() || group.topic !in foldedTopics
                                                item(key = "memory_topic:${group.topic}") {
                                                    MemoryGroupHeader(
                                                        topic = group.topic,
                                                        count = group.count,
                                                        expanded = expanded,
                                                        onToggle = {
                                                            foldedTopics =
                                                                if (group.topic in foldedTopics) {
                                                                    foldedTopics - group.topic
                                                                } else {
                                                                    foldedTopics + group.topic
                                                                }
                                                        },
                                                    )
                                                }
                                                if (expanded) {
                                                    items(group.memories, key = { it.id }) { memory -> row(memory) }
                                                }
                                            }
                                        }
                                        item(key = "memory_paging_footer") {
                                            SpacePagingFooter(
                                                paging = uiState.paging,
                                                loadedCount = all.size,
                                                onLoadMore = onLoadMore,
                                                onRetry = onRetryLoadMore,
                                                errorText = stringResource(R.string.memory_load_more_failed),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                // Subtle bottom scrim + floating frosted dock hiding on scroll down (matches HomeScreen).
                Box(
                    modifier =
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(104.dp)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, palette.memoryCanvas.copy(alpha = 0.92f)),
                                ),
                            ),
                )
                DuaAnimatedVisibility(
                    visible = dockVisible,
                    enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                    exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
                    modifier = Modifier.align(Alignment.BottomCenter),
                ) {
                    CompositionLocalProvider(LocalGlassSource provides glassSource) {
                        bottomBar()
                    }
                }
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier =
                        Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = 96.dp),
                )
            }
        }

        if (filterOpen) {
            DuaSheet(
                onDismissRequest = { filterOpen = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            ) {
                MemoryFilterSheet(
                    uiState = uiState,
                    onCategoryChange = onCategoryChange,
                    onTagChange = onTagChange,
                    onSortByUpdatesChange = onSortByUpdatesChange,
                    onClear = {
                        clearFilters()
                        filterOpen = false
                    },
                    onDone = { filterOpen = false },
                    // With more pages on the server, or a load on its way, the count is not known.
                    resultCount = visible.size.takeUnless { uiState.paging.hasMore || isRefreshing },
                )
            }
        }
    }

    all.firstOrNull { it.id == actionsForId }?.let { memory ->
        val onPage = memory.id == opened?.id
        SpaceActionSheet(
            title = memory.displayTitle,
            onDismiss = { actionsForId = null },
            actions =
                memoryActions(
                    memory = memory,
                    onOpenSourceChat =
                        if (onOpenSourceChat != null && !memory.sourceConversationId.isNullOrBlank()) {
                            { onOpenSourceChat(memory) }
                        } else {
                            null
                        },
                    onOpenLink =
                        if (memory.url.isNullOrBlank()) {
                            null
                        } else {
                            { urlOpener.open(memory.url) }
                        },
                    onCopy = {
                        scope.launch {
                            clipboard.setClipEntry(
                                ClipData.newPlainText(memory.displayTitle, memoryPlainText(memory)).toClipEntry(),
                            )
                        }
                        onShowSnackbar(copiedText)
                    },
                    onShare = { memorySharer.share(memoryPlainText(memory), memory.url) },
                    onSaveFile = {
                        exportId = memory.id
                        val slug =
                            memory.title
                                .lowercase()
                                .replace(Regex("[^a-z0-9]+"), "-")
                                .take(60)
                                .trim('-')
                                .ifBlank { "memory" }
                        exportLauncher.launch("$slug.md")
                    },
                    onVersions = {
                        if (!onPage) onOpenPage(memory)
                        onOpenHistory(memory)
                    },
                    onMarkAllRead =
                        if (!onPage && uiState.unreadCount > 0) {
                            { onMarkAllRead(markAllFailedText) }
                        } else {
                            null
                        },
                    onForget = { pendingForgetId = memory.id },
                    onDelete = { pendingDeleteId = memory.id },
                ),
        )
    }

    // Each confirmation closes the page first when it is open: its memory is about to go.
    all.firstOrNull { it.id == pendingDeleteId }?.let { memory ->
        MemoryConfirmDialog(
            title = stringResource(R.string.memory_delete_title),
            body = stringResource(R.string.memory_delete_body, memory.displayTitle),
            confirm = stringResource(R.string.action_delete),
            onDismiss = { pendingDeleteId = null },
            onConfirm = {
                pendingDeleteId = null
                if (memory.id == opened?.id) onClosePage()
                // The ONE delete + undo + failure flow, shared with Canvases: the
                // ViewModel deletes and the route shows the snackbar, with Undo only
                // when the delete worked.
                onDelete(memory, deletedToastText, undoFailedToastText)
            },
        )
    }
    all.firstOrNull { it.id == pendingForgetId }?.let { memory ->
        MemoryConfirmDialog(
            title = stringResource(R.string.memory_forget_title),
            body = stringResource(R.string.memory_forget_body, memory.displayTitle),
            confirm = stringResource(R.string.memory_forget),
            onDismiss = { pendingForgetId = null },
            onConfirm = {
                pendingForgetId = null
                if (memory.id == opened?.id) onClosePage()
                onForget(memory, forgottenToastText, forgetFailedToastText)
            },
        )
    }

    if (createOpen && onCreatePage != null) {
        val createFailedMsg = stringResource(R.string.memory_create_failed)
        val closeCreateSheet = {
            if (!uiState.creatingPage) {
                onClearCreatePageError()
                createOpen = false
            }
        }
        DuaSheet(
            onDismissRequest = closeCreateSheet,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            MemoryCreateSheetContent(
                onCancel = closeCreateSheet,
                onCreate = { title, topic, body ->
                    if (!uiState.creatingPage) {
                        onCreatePage(title, topic, body, createFailedMsg)
                    }
                },
                creating = uiState.creatingPage,
                error = uiState.createPageError,
            )
        }
    }
}

/** The one question before a memory is forgotten or deleted. */
@Composable
private fun MemoryConfirmDialog(
    title: String,
    body: String,
    confirm: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val haptics = rememberDuaHaptics()
    DuaAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = {
            DuaButton(
                variant = DuaButtonVariant.Destructive,
                onClick = {
                    haptics.reject()
                    onConfirm()
                },
            ) {
                Text(confirm)
            }
        },
        dismissButton = {
            DuaButton(variant = DuaButtonVariant.Outline, onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}
