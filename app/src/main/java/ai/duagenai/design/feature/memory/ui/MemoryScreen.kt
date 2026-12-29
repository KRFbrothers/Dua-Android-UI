
@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package ai.duagenai.design.feature.memory.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.data.MemoryRepository
import ai.duagenai.design.core.data.MemoryUiState
import ai.duagenai.design.core.designsystem.DuaAnimatedVisibility
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.LocalGlassSource
import ai.duagenai.design.core.designsystem.MaxContentWidth
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.model.ArtifactPane
import ai.duagenai.design.core.model.MemoryItem
import ai.duagenai.design.core.model.MemoryReorganizeResult
import ai.duagenai.design.core.model.MemoryVersion
import ai.duagenai.design.core.model.nextActionsFromMemoryBody
import ai.duagenai.design.core.ui.DuaAlertDialog
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.DuaEmptyState
import ai.duagenai.design.core.ui.DuaIcons
import ai.duagenai.design.core.ui.DuaSegment
import ai.duagenai.design.core.ui.DuaSegmentedControl
import ai.duagenai.design.core.ui.DuaSheet
import ai.duagenai.design.core.ui.DuaTextButton
import ai.duagenai.design.core.ui.ScrollableCentered
import ai.duagenai.design.core.ui.SpaceListSkeleton
import ai.duagenai.design.core.ui.SpaceNewItemRequest
import ai.duagenai.design.core.ui.SpaceNewItemSheet
import ai.duagenai.design.core.ui.SpacePagingFooter
import ai.duagenai.design.core.ui.SpaceShell
import ai.duagenai.design.core.ui.UrlLauncher
import ai.duagenai.design.core.ui.minTouchTarget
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.MutableCreationExtras
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.launch
import ai.duagenai.design.feature.memory.ui.MemoryUiState as MemoryTabState

/* ============================================================================
 *  Memory — M3 components used:
 *      Scaffold, TopAppBar, OutlinedTextField, FilterChip, LazyRow,
 *      Surface (cards), Text, LazyColumn, PullToRefreshBox,
 *      CircularProgressIndicator, Button
 *
 *  The bottom nav's Memory tab. It follows the same shell as Agents
 *  (Scaffold + TopAppBar, no bottom nav of its own) so the tab behaves like
 *  every other tab that has a screen.
 *
 *  FOUR STATES, ONE SCREEN
 *  -----------------------
 *  The data comes from [MemoryRepository], NOT from a hardcoded list in this
 *  file. The screen collects the repository's [MemoryUiState] and renders
 *  exactly one of:
 *
 *    • Loading -> a centred CircularProgressIndicator
 *    • Loaded, non-empty -> a LazyColumn of [MemoryCard]s, newest first
 *    • Loaded, empty     -> the original centred empty state, kept verbatim
 *    • Error   -> the message plus a Retry action
 *
 *  SEARCH + FILTER
 *  ---------------
 *  The same pattern the Artifacts screen uses, so the two filter surfaces read
 *  alike: a search field with a clear (X) button, a row of [FilterChip]s, and a
 *  no-match panel with a way out. Search and chip apply TOGETHER, and both are
 *  a VIEW over the loaded list (a derived `visible`), so the list and the filter
 *  can never disagree.
 *
 *  PULL-TO-REFRESH
 *  ---------------
 *  The list is wrapped in a [PullToRefreshBox] wired to the repository's
 *  [MemoryRepository.refresh], which re-runs the SAME `load()` path. The
 *  indicator is driven by `isRefreshing`, which is deliberately separate from
 *  the UI state, so the list stays visible under the indicator instead of being
 *  replaced by a spinner. The active search and chip are untouched by a refresh
 *  — they are screen state, not repository state.
 *
 *  SWIPE-TO-DELETE (this fix)
 *  --------------------------
 *  Every row is wrapped in a [SwipeToDismissBox], exactly the pattern the
 *  Artifacts grid uses. Dragging a row end-to-start reveals an error-tinted
 *  panel with a delete glyph; completing the swipe opens a confirmation dialog,
 *  and confirming calls [MemoryRepository.delete]. A snackbar then offers Undo,
 *  which restores the row through [MemoryRepository.add] — the same data source
 *  that removed it. The box never settles dismissed, so the row springs back and
 *  the dialog owns the decision: no ghost row, no jump.
 *
 *  The gesture only exists inside the loaded, non-empty branch, so it is
 *  automatically unavailable while loading or in error, and it works over a
 *  filtered list because it wraps the row, not the list.
 *
 *  LONG-PRESS CONTEXT MENU (this fix)
 *  ----------------------------------
 *  Long-pressing a row opens a Material 3 [DropdownMenu] anchored to it, with two
 *  actions: Open and Delete, the destructive one last behind a divider \u2014 the
 *  same pattern the Artifacts grid uses. Open hands the memory's URL to the
 *  SHARED [UrlOpener] (the one helper both screens use); when there is no URL it
 *  falls back to a detail dialog, so the tap is never a silent no-op. Delete sets
 *  the SAME `pendingDelete` the swipe sets, so both gestures share one
 *  confirmation and one repository call.
 *
 *  COPY TEXT (this fix)
 *  --------------------
 *  The detail dialog's actions row carries a "Copy text" button beside "Open
 *  source" (primary, filled) and "Close" (text). It is ALWAYS present \u2014 every
 *  memory has text \u2014 and copies the whole memory (title + summary) to the
 *  platform clipboard, then confirms with a "Copied" snackbar on the SAME host
 *  the undo flow uses, so the two read alike. The row wraps on a narrow phone
 *  rather than overflowing.
 *
 *  SHARE (this fix)
 *  ----------------
 *  The same actions row carries a "Share" button (tonal/outlined, beside "Copy
 *  text"). It hands the memory to the platform's OWN share sheet \u2014 an
 *  ACTION_SEND intent \u2014 with the memory's text, plus its URL when it has one.
 *  No new library and no custom share dialog: the platform chooser is the
 *  surface, exactly as [UrlOpener] leaves the browser to the platform. The
 *  intent is built behind a small injectable seam ([MemorySharer]) so a test can
 *  observe the payload without leaving the process.
 *
 *  Every colour comes from MaterialTheme.colorScheme / DuaGenAITheme.colors and
 *  every gap from LocalDuaGenAISpacing, so light and dark are both correct by
 *  construction — there is no hardcoded colour in this file.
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
     * How the context menu's "Open" opens a URL.
     *
     * Kept as a plain `(String) -> Unit` so a test can observe the intent without
     * leaving the process. It is wrapped into a [UrlLauncher] and handed to the
     * SHARED [UrlOpener] — the same helper the Artifacts context menu uses, so
     * the two screens cannot drift. Defaults to the platform handler.
     */
    onOpenInNewTab: ((String) -> Unit)? = null,
    /**
     * How the detail dialog's "Share" hands the memory to the platform.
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
    onToggleScope: (MemoryItem) -> Unit = {},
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
    /** The header's menu circle: opens the Sidebar. Null hides it. */
    onOpenDrawer: (() -> Unit)? = null,
    /** Opens the notifications inbox from the header bell; null hides the bell. */
    onOpenNotifications: (() -> Unit)? = null,
    /** Creates a new memory page from the Memory `+` button. */
    onCreatePage: ((title: String, topic: String, body: String, failureMessage: String) -> Unit)? = null,
    /** Appends the next page (the Load more button and the bottom-of-list trigger). */
    onLoadMore: () -> Unit = {},
    /** The inline retry row after a failed next page. */
    onRetryLoadMore: () -> Unit = {},
    /** Opening a memory: clears its NEW badge (`POST /api/memories/:id/read`). */
    onMarkRead: (MemoryItem) -> Unit = {},
    /** The Memory header's "Mark all memories read"; the argument is the failure snackbar text. */
    onMarkAllRead: (String) -> Unit = {},
    /** Opens the chat a memory came from; null hides "Open source chat". */
    onOpenSourceChat: ((MemoryItem) -> Unit)? = null,
) {
    // The share seam. The default is the platform share sheet; a test injects
    // its own to observe the payload.
    val memorySharer = rememberMemorySharer(onShare?.let { MemorySharer(it) })
    val deletedToastText = stringResource(R.string.memory_deleted_toast)
    val undoFailedToastText = stringResource(R.string.memory_undo_failed_toast)
    val forgottenToastText = stringResource(R.string.memory_forgotten_toast)
    val forgetFailedToastText = stringResource(R.string.memory_forget_failed_toast)
    // The memory page replaces the list in the same window while it is open.
    uiState.memories.firstOrNull { it.id == uiState.openPageId }?.let { page ->
        val context = LocalContext.current
        val savedMessage = stringResource(R.string.memory_page_saved)
        val restoredMessage = stringResource(R.string.memory_history_restored)
        val exportedMdMsg = stringResource(R.string.memory_exported_md)
        val exportMdFailedMsg = stringResource(R.string.memory_export_md_failed)
        val exportLauncher =
            rememberLauncherForActivityResult(
                ActivityResultContracts.CreateDocument("text/markdown"),
            ) { uri ->
                if (uri == null) return@rememberLauncherForActivityResult
                val ok =
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(memoryMarkdown(page).toByteArray(Charsets.UTF_8))
                        } != null
                    }.getOrDefault(false)
                onShowSnackbar(if (ok) exportedMdMsg else exportMdFailedMsg)
            }
        MemoryPageScreen(
            memory = page,
            saving = uiState.pageSaving,
            snackbarHostState = snackbarHostState,
            onBack = onClosePage,
            onSave = { edit -> onSavePage(page, edit, savedMessage) },
            modifier = modifier,
            history =
                MemoryPageHistory(
                    open = uiState.historyOpen,
                    loading = uiState.historyLoading,
                    versions = uiState.history,
                    restoring = uiState.restoring,
                ),
            onOpenHistory = { onOpenHistory(page) },
            onCloseHistory = onCloseHistory,
            onRestore = { version -> onRestoreVersion(page, version, restoredMessage) },
            onExport = {
                memorySharer.share(memoryMarkdown(page), page.url)
            },
            onSaveMarkdown = {
                val slug =
                    page.title
                        .lowercase()
                        .replace(Regex("[^a-z0-9]+"), "-")
                        .trim('-')
                        .ifBlank { "memory" }
                exportLauncher.launch("$slug.md")
            },
            onDelete = {
                onClosePage()
                onDelete(page, deletedToastText, undoFailedToastText)
            },
        )
        return
    }
    val spacing = LocalDuaGenAISpacing.current
    // Read once per composition: the New / Updated badges compare against it.
    val nowMs = remember(uiState.memories) { System.currentTimeMillis() }
    // The shared opener. The null/blank guard and the "did it open?" answer live
    // in UrlOpener, not here.
    val urlOpener = rememberUrlOpener(onOpenInNewTab?.let { launcher -> UrlLauncher(launcher) })
    val state = uiState.loadState
    val isRefreshing = uiState.isRefreshing
    val all = uiState.memories
    val visible = uiState.visibleMemories
    val query = uiState.searchQuery
    val category = uiState.category

    // The clipboard, for the detail dialog's "Copy text" action. The platform
    // service, not a new dependency.
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    // Which memory is awaiting delete confirmation, or null. The id is
    // rememberSaveable (MemoryItem is not a saveable type); the item is looked
    // up from the loaded list. BOTH the swipe and the menu's Delete set this,
    // so there is ONE confirmation path.
    var pendingDeleteId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingForgetId by rememberSaveable { mutableStateOf<String?>(null) }
    // The long-press context menu's subject, or null when the menu is closed.
    // Local UI state: the menu is a transient surface.
    var menuFor by remember { mutableStateOf<MemoryItem?>(null) }
    // The memory whose DETAIL dialog is open, or null. This is the fallback the
    // menu's "Open" uses when the memory has no URL to hand to the platform.
    var detailFor by remember { mutableStateOf<MemoryItem?>(null) }

    val palette = teamilyPalette()
    // List (shortcut cards + topic groups) or Overview (counts, Reorganize, graph).
    var overview by rememberSaveable { mutableStateOf(false) }
    var filterOpen by rememberSaveable { mutableStateOf(false) }
    var createOpen by rememberSaveable { mutableStateOf(false) }
    var newItemOpen by rememberSaveable { mutableStateOf(false) }
    // New memory page picked in the Artifact pane's "+" sheet lands here.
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
        )
    }
    // The open count on the Next Actions shortcut comes from the page Dua wrote.
    val openActions =
        remember(uiState.nextActionsPage?.body) {
            nextActionsFromMemoryBody(uiState.nextActionsPage?.body.orEmpty()).count { !it.done }
        }
    val unfiltered =
        query.isEmpty() && category == MemoryCategory.All &&
            uiState.topic == null && uiState.tag == null && !uiState.sortByUpdates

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
    val glassSource = LocalGlassSource.current ?: rememberHazeState()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val listBottomPadding = 104.dp + navBarBottom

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
                onOpenNotifications = onOpenNotifications,
                query = query,
                onQueryChange = onQueryChange,
                searchHint = stringResource(R.string.memory_search_placeholder),
                filterActive =
                    !(
                        category == MemoryCategory.All && uiState.topic == null && uiState.tag == null &&
                            !uiState.sortByUpdates
                    ),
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
                                    label = stringResource(R.string.memory_view_overview),
                                    icon = DuaIcons.Network,
                                ),
                            ),
                        selectedIndex = if (overview) 1 else 0,
                        onSelect = { overview = it == 1 },
                        role = Role.RadioButton,
                    )
                },
                subHeaderExtra = {
                    if (uiState.unreadCount > 0) {
                        MemoryUnreadHeader(unreadCount = uiState.unreadCount, onMarkAllRead = onMarkAllRead)
                    }
                },
            ) {
                when (val s = state) {
                    is MemoryUiState.Loading -> {
                        SpaceListSkeleton(modifier = Modifier.fillMaxSize())
                    }

                    is MemoryUiState.Error -> {
                        ScrollableCentered {
                            MemoryError(
                                message = s.message,
                                onRetry = onRetry,
                                // A 401/403 is not retryable — see ArtifactsScreen.
                                retryable = s.retryable,
                                onSignIn = onSignIn,
                                ownerOnly = s.ownerOnly,
                                modifier = Modifier.padding(horizontal = spacing.gutter),
                            )
                        }
                    }

                    is MemoryUiState.Loaded -> {
                        when {
                            // A fresh account: the original empty state, verbatim.
                            s.memories.isEmpty() -> {
                                ScrollableCentered {
                                    DuaEmptyState(
                                        title = stringResource(R.string.memory_empty_title),
                                        body = stringResource(R.string.memory_empty_body),
                                        modifier = Modifier.padding(horizontal = spacing.gutter),
                                        icon = {
                                            MemoryGlyph(
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(28.dp),
                                            )
                                        },
                                    )
                                }
                            }

                            // Overview: counts, Reorganize, the generated pages and the graph.
                            overview -> {
                                LazyColumn(
                                    modifier =
                                        Modifier
                                            .fillMaxSize()
                                            .hazeSource(glassSource),
                                    contentPadding =
                                        PaddingValues(
                                            start = spacing.gutter,
                                            end = spacing.gutter,
                                            top = spacing.gutter,
                                            bottom = listBottomPadding,
                                        ),
                                ) {
                                    item(key = "memory_overview") {
                                        MemoryOverview(
                                            uiState = uiState,
                                            onReorganize = onReorganize,
                                            onOpenPage = onOpenPage,
                                        )
                                    }
                                }
                            }

                            // The search + filter hid everything. An explicit
                            // panel with a way out — never a blank area that
                            // looks like a broken list.
                            visible.isEmpty() -> {
                                ScrollableCentered {
                                    MemoryNoMatch(
                                        onClear = {
                                            onQueryChange("")
                                            onCategoryChange(MemoryCategory.All)
                                            onTopicChange(null)
                                            onTagChange(null)
                                            onSortByUpdatesChange(false)
                                        },
                                        modifier = Modifier.padding(horizontal = spacing.gutter),
                                    )
                                }
                            }

                            else -> {
                                LazyColumn(
                                    modifier =
                                        Modifier
                                            .fillMaxSize()
                                            .hazeSource(glassSource),
                                    contentPadding =
                                        PaddingValues(
                                            start = spacing.gutter,
                                            end = spacing.gutter,
                                            top = spacing.lg,
                                            bottom = listBottomPadding,
                                        ),
                                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                                ) {
                                    // The two shortcut cards sit above the list only while
                                    // nothing is filtered, so a search result is never pushed down.
                                    if (unfiltered) {
                                        item(key = "memory_shortcuts") {
                                            MemoryShortcutCards(
                                                onProfile = {
                                                    uiState.profilePage?.let(onOpenPage) ?: run { overview = true }
                                                },
                                                onNextActions = {
                                                    uiState.nextActionsPage?.let(onOpenPage) ?: run { overview = true }
                                                },
                                                openActions = openActions,
                                            )
                                        }
                                    }
                                    if (uiState.topics.isNotEmpty()) {
                                        item(key = "memory_topics") {
                                            MemoryTopicStrip(uiState = uiState, onTopicChange = onTopicChange)
                                        }
                                    }
                                    items(visible, key = { it.id }) { memory ->
                                        SwipeToDeleteMemoryRow(
                                            memory = memory,
                                            badge = memoryBadge(memory, nowMs),
                                            onEditPage = {
                                                menuFor = null
                                                onMarkRead(memory)
                                                onOpenPage(memory)
                                            },
                                            onSwipeDelete = { pendingDeleteId = memory.id },
                                            menuOpen = menuFor?.id == memory.id,
                                            onOpenMenu = { menuFor = memory },
                                            onMenuDismiss = { menuFor = null },
                                            // Open: the SHARED helper first. A URL
                                            // goes to the platform; no URL falls back
                                            // to the detail dialog, so the tap is
                                            // never a silent no-op.
                                            onOpen = {
                                                menuFor = null
                                                onMarkRead(memory)
                                                if (!urlOpener.open(memory.url)) detailFor = memory
                                            },
                                            // Delete: the SAME pending-delete state
                                            // the swipe sets, so both gestures share
                                            // one confirmation and one repository call.
                                            onDelete = {
                                                menuFor = null
                                                pendingDeleteId = memory.id
                                            },
                                            onForget = {
                                                menuFor = null
                                                pendingForgetId = memory.id
                                            },
                                            onToggleScope = {
                                                menuFor = null
                                                onToggleScope(memory)
                                            },
                                            // A plain tap opens the detail dialog,
                                            // which is where the "Open source" button
                                            // lives when the memory has a URL.
                                            onOpenDetail = {
                                                onMarkRead(memory)
                                                detailFor = memory
                                            },
                                        )
                                    }
                                    item(key = "memory_paging_footer") {
                                        SpacePagingFooter(
                                            paging = uiState.paging,
                                            loadedCount = all.size,
                                            onLoadMore = onLoadMore,
                                            onRetry = onRetryLoadMore,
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

    // The filter sheet: the category chips and, when memories have topics, the
    // topic chips. A chip applies at once.
    if (filterOpen) {
        DuaSheet(onDismissRequest = { filterOpen = false }) {
            MemoryFilterSheet(
                uiState = uiState,
                onCategoryChange = onCategoryChange,
                onTagChange = onTagChange,
                onSortByUpdatesChange = onSortByUpdatesChange,
            )
        }
    }

    // The delete confirmation. Confirming calls the repository; the screen never
    // touches the list itself. This is the ONE delete path — the swipe is the
    // only way in, and it lands here.
    val pendingDelete = all.firstOrNull { it.id == pendingDeleteId }
    pendingDelete?.let { memory ->
        DuaAlertDialog(
            onDismissRequest = { pendingDeleteId = null },
            title = { Text(stringResource(R.string.memory_delete_title)) },
            text = { Text(stringResource(R.string.memory_delete_body, memory.title)) },
            confirmButton = {
                DuaButton(
                    variant = DuaButtonVariant.Destructive,
                    onClick = {
                        pendingDeleteId = null
                        // The ONE delete + undo + failure flow, shared with
                        // Artifacts: the ViewModel deletes and the route shows
                        // the snackbar, with Undo only when the delete worked.
                        onDelete(memory, "Memory deleted", "Could not restore the memory.")
                    },
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                DuaButton(variant = DuaButtonVariant.Outline, onClick = { pendingDeleteId = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    val pendingForget = all.firstOrNull { it.id == pendingForgetId }
    pendingForget?.let { memory ->
        val displayName = memory.text.ifBlank { memory.title }
        DuaAlertDialog(
            onDismissRequest = { pendingForgetId = null },
            title = { Text(stringResource(R.string.memory_forget_title)) },
            text = { Text(stringResource(R.string.memory_forget_body, displayName)) },
            confirmButton = {
                DuaButton(
                    variant = DuaButtonVariant.Destructive,
                    onClick = {
                        pendingForgetId = null
                        onForget(memory, forgottenToastText, forgetFailedToastText)
                    },
                ) {
                    Text(stringResource(R.string.memory_forget))
                }
            },
            dismissButton = {
                DuaButton(variant = DuaButtonVariant.Outline, onClick = { pendingForgetId = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    // The memory DETAIL dialog — the fallback the context menu's "Open" uses when
    // the memory has no URL to hand to the platform. It shows the whole memory
    // (title, full summary, category, timestamp) so "Open" always reveals
    // something rather than doing nothing. Every colour is a theme token.
    detailFor?.let { memory ->
        DuaAlertDialog(
            onDismissRequest = { detailFor = null },
            title = { Text(memory.title) },
            text = {
                Column {
                    Text(
                        text = memory.summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(spacing.md))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier =
                                Modifier
                                    .clip(DuaGenAITheme.shapes.pill)
                                    .background(DuaGenAITheme.colors.brandSoft)
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = memory.category,
                                style = DuaGenAITextStyles.eyebrow,
                                color = DuaGenAITheme.colors.onBrandSoft,
                            )
                        }
                        Spacer(Modifier.width(spacing.sm))
                        Text(
                            text = memoryRelativeTime(memory),
                            style = DuaGenAITextStyles.meta,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            confirmButton = {
                // "Open source" \u2014 shown ONLY when the memory actually has a URL.
                // With no URL there is nothing to open, so the button is absent
                // rather than a disabled or empty control (the task's rule). It
                // routes through the SHARED [UrlOpener], the same helper the
                // context menu's "Open" uses, so there is no second opening path.
                if (!memory.url.isNullOrBlank()) {
                    val openSourceCd = stringResource(R.string.memory_open_source_cd)
                    DuaButton(
                        onClick = {
                            // The helper guards null/blank itself; the check above
                            // is only about whether to DRAW the button.
                            urlOpener.open(memory.url)
                            detailFor = null
                        },
                        modifier =
                            Modifier
                                .minTouchTarget()
                                .semantics {
                                    contentDescription = openSourceCd
                                },
                    ) {
                        Text(stringResource(R.string.memory_action_open_source), style = DuaGenAITextStyles.button)
                    }
                }
            },
            dismissButton = {
                // "Copy text" — ALWAYS present, because every memory has text.
                // Tonal/outlined (the secondary action), beside the primary
                // "Open source" and the text "Close". It copies the whole
                // memory (title + summary) and confirms with the SAME snackbar
                // the undo flow uses, so the two read alike.
                val copiedText = stringResource(R.string.memory_copied_toast)
                val copyMemoryCd = stringResource(R.string.memory_copy_text_cd)
                val shareMemoryCd = stringResource(R.string.memory_share_cd)
                val scopeLabel =
                    stringResource(
                        if (memory.scope.startsWith("group")) {
                            R.string.memory_scope_make_global
                        } else {
                            R.string.memory_scope_make_group
                        },
                    )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs, Alignment.CenterVertically),
                ) {
                    DuaButton(
                        variant = DuaButtonVariant.Outline,
                        onClick = {
                            detailFor = null
                            onOpenPage(memory)
                        },
                        modifier =
                            Modifier
                                .minTouchTarget()
                                .testTag("memory_detail_edit_page"),
                    ) {
                        Text(stringResource(R.string.memory_action_edit_page), style = DuaGenAITextStyles.button)
                    }
                    DuaButton(
                        variant = DuaButtonVariant.Outline,
                        onClick = {
                            detailFor = null
                            onToggleScope(memory)
                        },
                        modifier =
                            Modifier
                                .minTouchTarget()
                                .testTag("memory_detail_toggle_scope"),
                    ) {
                        Text(scopeLabel, style = DuaGenAITextStyles.button)
                    }
                    DuaButton(
                        variant = DuaButtonVariant.Outline,
                        onClick = {
                            val textToCopy = memory.title + "\n\n" + memory.summary
                            scope.launch {
                                clipboard.setClipEntry(ClipData.newPlainText(memory.title, textToCopy).toClipEntry())
                            }
                            detailFor = null
                            onShowSnackbar(copiedText)
                        },
                        modifier =
                            Modifier
                                .minTouchTarget()
                                .semantics {
                                    contentDescription = copyMemoryCd
                                },
                    ) {
                        Text(stringResource(R.string.memory_action_copy_text), style = DuaGenAITextStyles.button)
                    }
                    // "Share" — the platform's OWN share sheet (an ACTION_SEND
                    // intent), beside "Copy text". Tonal/outlined, the same
                    // secondary weight as Copy text. It hands the memory's text
                    // (plus its URL when it has one) to the chooser; no custom
                    // share dialog and no new library.
                    DuaButton(
                        variant = DuaButtonVariant.Outline,
                        onClick = {
                            memorySharer.share(
                                text = memory.title + "\n\n" + memory.summary,
                                url = memory.url,
                            )
                            detailFor = null
                        },
                        modifier =
                            Modifier
                                .minTouchTarget()
                                .semantics {
                                    contentDescription = shareMemoryCd
                                },
                    ) {
                        Text(stringResource(R.string.memory_action_share), style = DuaGenAITextStyles.button)
                    }
                    if (onOpenSourceChat != null && !memory.sourceConversationId.isNullOrBlank()) {
                        DuaButton(
                            variant = DuaButtonVariant.Outline,
                            onClick = {
                                detailFor = null
                                onOpenSourceChat(memory)
                            },
                            modifier =
                                Modifier
                                    .minTouchTarget()
                                    .testTag("memory_open_source_chat"),
                        ) {
                            Text(stringResource(R.string.space_open_source_chat), style = DuaGenAITextStyles.button)
                        }
                    }
                    DuaButton(
                        variant = DuaButtonVariant.Destructive,
                        onClick = {
                            detailFor = null
                            pendingForgetId = memory.id
                        },
                        modifier =
                            Modifier
                                .minTouchTarget()
                                .testTag("memory_detail_forget"),
                    ) {
                        Text(stringResource(R.string.memory_forget), style = DuaGenAITextStyles.button)
                    }
                    DuaButton(
                        variant = DuaButtonVariant.Destructive,
                        onClick = {
                            // The same confirmation the swipe and the menu open.
                            detailFor = null
                            pendingDeleteId = memory.id
                        },
                        modifier =
                            Modifier
                                .minTouchTarget()
                                .testTag("memory_detail_delete"),
                    ) {
                        Text(stringResource(R.string.action_delete), style = DuaGenAITextStyles.button)
                    }
                    DuaTextButton(
                        onClick = { detailFor = null },
                        modifier = Modifier.minTouchTarget(),
                    ) {
                        Text(stringResource(R.string.memory_action_close))
                    }
                }
            },
        )
    }

    if (createOpen && onCreatePage != null) {
        val createFailedMsg = stringResource(R.string.memory_create_failed)
        ModalBottomSheet(
            onDismissRequest = { createOpen = false },
            sheetState =
                rememberBottomSheetState(
                    initialValue = SheetValue.Hidden,
                    enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
                ),
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            MemoryCreateSheetContent(
                onCancel = { createOpen = false },
                onCreate = { title, topic, body ->
                    createOpen = false
                    onCreatePage(title, topic, body, createFailedMsg)
                },
            )
        }
    }
}

/**
 * The Memory screen's own header row (Space Phase 1): how many memories are
 * unread and "Mark all memories read". It sits under the frozen Space header and
 * only shows while something is unread.
 */
@Composable
private fun MemoryUnreadHeader(
    unreadCount: Int,
    onMarkAllRead: (String) -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val failedText = stringResource(R.string.memory_mark_all_read_failed)
    Row(
        modifier =
            Modifier
                .widthIn(max = MaxContentWidth)
                .fillMaxWidth()
                .padding(horizontal = spacing.lg)
                .testTag("memory_unread_header"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = pluralStringResource(R.plurals.memory_unread_count, unreadCount, unreadCount),
            style = DuaGenAITextStyles.meta,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        DuaTextButton(
            onClick = { onMarkAllRead(failedText) },
            modifier =
                Modifier
                    .minTouchTarget()
                    .testTag("memory_mark_all_read"),
        ) {
            Text(text = stringResource(R.string.memory_mark_all_read), style = DuaGenAITextStyles.button)
        }
    }
}
