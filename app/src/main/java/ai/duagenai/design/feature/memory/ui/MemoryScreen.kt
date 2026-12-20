@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package ai.duagenai.design.feature.memory.ui

import ai.duagenai.design.core.ui.DuaSheet
import ai.duagenai.design.core.ui.DuaAlertDialog
import ai.duagenai.design.core.ui.DuaDivider
import ai.duagenai.design.core.ui.DuaTextField
import ai.duagenai.design.core.model.MemoryItem
import ai.duagenai.design.core.model.MemoryReorganizeResult
import ai.duagenai.design.core.data.MemoryRepository
import ai.duagenai.design.core.data.MemoryUiState
import ai.duagenai.design.core.model.MemoryVersion
import ai.duagenai.design.feature.memory.ui.MemoryUiState as MemoryTabState
import ai.duagenai.design.R
import androidx.compose.ui.res.pluralStringResource
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.clickable

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.OutlinedButton
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.viewmodel.MutableCreationExtras
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.TeamilyStroke
import ai.duagenai.design.core.designsystem.teamilyPalette
import androidx.compose.foundation.layout.widthIn
import ai.duagenai.design.core.designsystem.MaxContentWidth
import ai.duagenai.design.core.ui.DuaEmptyState
import ai.duagenai.design.core.ui.UrlLauncher
import ai.duagenai.design.core.ui.minTouchTarget
import ai.duagenai.design.core.ui.rememberUrlOpener
import ai.duagenai.design.core.ui.DuaSegment
import ai.duagenai.design.core.ui.DuaSegmentedControl
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.DuaChip
import ai.duagenai.design.core.ui.DuaCard
import ai.duagenai.design.feature.search.ui.matches
import ai.duagenai.design.core.model.ArtifactPane
import ai.duagenai.design.core.ui.SpaceListSkeleton
import ai.duagenai.design.core.ui.SpaceOwnerOnlyState
import ai.duagenai.design.core.ui.SpacePagingFooter
import ai.duagenai.design.core.ui.SpaceShell
import ai.duagenai.design.feature.agentprofile.ui.matches
import ai.duagenai.design.core.ui.sampleMemories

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
enum class MemoryCategory(val label: String) {
    All("All"),
    Project("Project"),
    Preference("Preference"),
    Finance("Finance"),
    Task("Task"),
    Note("Note");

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
    fun share(text: String, url: String?)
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
    return remember(sharer, context) {
        sharer ?: MemorySharer { text, url ->
            val body = if (url.isNullOrBlank()) text else "$text\n\n$url"
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, body)
            }
            context.startActivity(Intent.createChooser(send, "Share memory"))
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
    val viewModel: MemoryViewModel = viewModel(
        key = "memory:${System.identityHashCode(repository)}",
        factory = MemoryViewModel.Factory,
        extras = MutableCreationExtras().apply {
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
    /** The Space header `+`: starts a new chat. */
    onNew: () -> Unit = {},
    /** The header's search circle: opens Global search. Null hides it. */
    onOpenSearch: (() -> Unit)? = null,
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
        val exportLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("text/markdown"),
        ) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            val ok = runCatching {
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
            history = MemoryPageHistory(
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
                val slug = page.title.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifBlank { "memory" }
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
    val clipboard = LocalClipboardManager.current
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
    // Topic groups the owner folded away, by topic name.
    var collapsed by rememberSaveable { mutableStateOf(emptyList<String>()) }
    val unfiltered = query.isEmpty() && category == MemoryCategory.All &&
        uiState.topic == null && uiState.tag == null && !uiState.sortByUpdates
    val otherTopic = stringResource(R.string.memory_group_other)

    Scaffold(
        modifier = modifier,
        containerColor = palette.memoryCanvas,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = bottomBar,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { inner ->
        SpaceShell(
            pane = ArtifactPane.Memory,
            onSelectPane = { if (it == ArtifactPane.Artifact) onSelectArtifact() },
            onNew = if (onCreatePage != null) { { createOpen = true } } else onNew,
            onOpenSearch = onOpenSearch,
            query = query,
            onQueryChange = onQueryChange,
            searchHint = stringResource(R.string.memory_search_placeholder),
            filterActive = !(category == MemoryCategory.All && uiState.topic == null && uiState.tag == null && !uiState.sortByUpdates),
            onOpenFilter = { filterOpen = true },
            filterCd = stringResource(R.string.memory_filters_cd),
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(inner),
            viewToggle = {
                DuaSegmentedControl(
                    segments = listOf(
                        DuaSegment(label = stringResource(R.string.memory_view_list), icon = Icons.AutoMirrored.Filled.ViewList),
                        DuaSegment(label = stringResource(R.string.memory_view_overview), icon = Icons.Filled.AccountTree),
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
                        MemoryLoading(modifier = Modifier.fillMaxSize())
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
                            s.memories.isEmpty() -> ScrollableCentered {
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

                            // Overview: counts, Reorganize, the generated pages and the graph.
                            overview -> LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(spacing.gutter),
                            ) {
                                item(key = "memory_overview") {
                                    MemoryOverview(
                                        uiState = uiState,
                                        onReorganize = onReorganize,
                                        onOpenPage = onOpenPage,
                                    )
                                }
                            }

                            // The search + filter hid everything. An explicit
                            // panel with a way out — never a blank area that
                            // looks like a broken list.
                            visible.isEmpty() -> ScrollableCentered {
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

                            else -> LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(
                                    start = spacing.gutter,
                                    end = spacing.gutter,
                                    top = spacing.lg,
                                    bottom = spacing.lg,
                                ),
                                verticalArrangement = Arrangement.spacedBy(spacing.sm),
                            ) {
                                // The four shortcut cards sit above the list only while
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
                                            onArtifacts = onSelectArtifact,
                                        )
                                    }
                                }
                                // Memories grouped by topic (most used topic first, blank under
                                // "Other"), or flat chronological order when "Recent updates" sort is on.
                                val groups = if (uiState.sortByUpdates) {
                                    listOf<Pair<String?, List<MemoryItem>>>(null to visible)
                                } else {
                                    visible.groupBy { it.topic.ifBlank { otherTopic } }
                                        .entries
                                        .sortedWith(
                                            compareBy<Map.Entry<String, List<MemoryItem>>> { it.key == otherTopic }
                                                .thenByDescending { it.value.size },
                                        )
                                        .map { it.key to it.value }
                                }
                                groups.forEach { (topic, members) ->
                                    val folded = topic != null && topic in collapsed
                                    if (topic != null) {
                                        item(key = "group:$topic") {
                                            MemoryTopicHeader(
                                                topic = topic,
                                                count = members.size,
                                                expanded = !folded,
                                                onToggle = {
                                                    collapsed = if (folded) collapsed - topic else collapsed + topic
                                                },
                                            )
                                        }
                                    }
                                    if (!folded) {
                                        items(members, key = { it.id }) { memory ->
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
                                                onLongPress = { menuFor = memory },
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
                                    }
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

    // The filter sheet: the category chips and, when memories have topics, the
    // topic chips. A chip applies at once.
    if (filterOpen) {
        DuaSheet(onDismissRequest = { filterOpen = false }) {
            MemoryFilterSheet(
                uiState = uiState,
                onCategoryChange = onCategoryChange,
                onTopicChange = onTopicChange,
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
                DuaButton(variant = DuaButtonVariant.Destructive,
                    onClick = {
                        pendingDeleteId = null
                        // The ONE delete + undo + failure flow, shared with
                        // Artifacts: the ViewModel deletes and the route shows
                        // the snackbar / Undo. Same contract as deleteWithUndo.
                        onDelete(memory, "Memory deleted", "Memory restore nahi ho payi.")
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
                            modifier = Modifier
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
                            text = memory.timestamp,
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
                        modifier = Modifier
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
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs, Alignment.CenterVertically),
                ) {
                    DuaButton(
                        variant = DuaButtonVariant.Outline,
                        onClick = {
                            clipboard.setText(AnnotatedString(memory.title + "\n\n" + memory.summary))
                            detailFor = null
                            onShowSnackbar(copiedText)
                        },
                        modifier = Modifier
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
                        modifier = Modifier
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
                            modifier = Modifier
                                .minTouchTarget()
                                .testTag("memory_open_source_chat"),
                        ) {
                            Text(stringResource(R.string.space_open_source_chat), style = DuaGenAITextStyles.button)
                        }
                    }
                    DuaButton(
                        variant = DuaButtonVariant.Destructive,
                        onClick = {
                            // The same confirmation the swipe and the menu open.
                            detailFor = null
                            pendingDeleteId = memory.id
                        },
                        modifier = Modifier
                            .minTouchTarget()
                            .testTag("memory_detail_delete"),
                    ) {
                        Text(stringResource(R.string.action_delete), style = DuaGenAITextStyles.button)
                    }
                    TextButton(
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
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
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
 * A new memory page, as Dua-Duet `MemoryEditorBottomSheet`: the title, the Title, Topic and
 * Notes fields, quick topic pills, then a Clay Create pill and an outlined Cancel. Duet's
 * memory type chips, Gemini organizer, tags and pinned context are not ported: a page here
 * has only a title, a topic and notes. Stateless so tests can drive it without the sheet window.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MemoryCreateSheetContent(
    onCancel: () -> Unit,
    onCreate: (title: String, topic: String, body: String) -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    var newTitle by rememberSaveable { mutableStateOf("") }
    var newTopic by rememberSaveable { mutableStateOf("") }
    var newBody by rememberSaveable { mutableStateOf("") }
    val topics = listOf(
        stringResource(R.string.memory_create_topic_work),
        stringResource(R.string.memory_create_topic_personal),
        stringResource(R.string.memory_create_topic_ideas),
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = spacing.s20)
            .padding(bottom = spacing.xxl)
            .testTag("memory_create_sheet"),
        verticalArrangement = Arrangement.spacedBy(spacing.s12),
    ) {
        Text(
            text = stringResource(R.string.memory_create_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        DuaTextField(
            value = newTitle,
            onValueChange = { newTitle = it.take(120) },
            singleLine = true,
            label = { Text(stringResource(R.string.memory_create_title_label)) },
            modifier = Modifier.fillMaxWidth().testTag("memory_create_title"),
        )
        DuaTextField(
            value = newBody,
            onValueChange = { newBody = it.take(4000) },
            minLines = 3,
            maxLines = 8,
            label = { Text(stringResource(R.string.memory_create_body_label)) },
            modifier = Modifier.fillMaxWidth().testTag("memory_create_body"),
        )
        Text(
            text = stringResource(R.string.memory_create_topic_heading),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(spacing.smd),
            verticalArrangement = Arrangement.spacedBy(spacing.smd),
        ) {
            topics.forEachIndexed { index, topic ->
                val selected = newTopic.equals(topic, ignoreCase = true)
                Surface(
                    onClick = { newTopic = if (selected) "" else topic },
                    shape = CircleShape,
                    color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .heightIn(min = sizes.touchTarget)
                        .semantics { this.selected = selected }
                        .testTag("memory_create_topic_pill_$index"),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.heightIn(min = sizes.touchTarget).padding(horizontal = spacing.s12),
                    ) {
                        Text(
                            text = topic,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
        DuaTextField(
            value = newTopic,
            onValueChange = { newTopic = it.take(40) },
            singleLine = true,
            label = { Text(stringResource(R.string.memory_create_topic_label)) },
            modifier = Modifier.fillMaxWidth().testTag("memory_create_topic"),
        )
        Button(
            onClick = { onCreate(newTitle, newTopic, newBody) },
            enabled = newTitle.isNotBlank(),
            shape = CircleShape,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = sizes.touchTarget)
                .testTag("memory_create_submit"),
        ) {
            Text(stringResource(R.string.memory_create_submit), style = MaterialTheme.typography.titleSmall)
        }
        OutlinedButton(
            onClick = onCancel,
            shape = CircleShape,
            border = BorderStroke(sizes.strokeThin, teamilyPalette().border),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = sizes.touchTarget)
                .testTag("memory_create_cancel"),
        ) {
            Text(stringResource(R.string.cancel), color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

/**
 * True when [item] matches [query].
 *
 * Matches the title, the summary and the category, case-insensitively — so any
 * of the ways a user might think of a memory finds it.
 */
private fun matchesMemoryScreenQuery(item: MemoryItem, query: String): Boolean {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return true
    return item.title.lowercase().contains(q) ||
        item.summary.lowercase().contains(q) ||
        item.category.lowercase().contains(q)
}

/**
 * Centres [content] in the content area AND keeps it scrollable.
 *
 * Pull-to-refresh is a nested-scroll gesture, so it only fires over a scrollable
 * child. The list is one; the empty / error / no-match states are not, so they
 * are wrapped here in a one-item LazyColumn whose item fills the viewport
 * (`fillParentMaxSize`). That gives the state its centred layout back while
 * still giving the gesture something to scroll.
 */
@Composable
private fun ScrollableCentered(content: @Composable () -> Unit) {
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item {
            Box(
                modifier = Modifier.fillParentMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                content()
            }
        }
    }
}

/** The first-load state: a centred spinner. */
@Composable
private fun MemoryLoading(modifier: Modifier = Modifier) {
    SpaceListSkeleton(modifier = modifier)
}

/** The error state: the message plus the action that can actually help. */
@Composable
private fun MemoryError(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    /**
     * Whether trying again could plausibly succeed.
     *
     * Comes from [ApiError.retryable] via the repository. A 401/403 is false, and
     * offering "Retry" for it was a dead button: the request goes out anonymous
     * again and fails identically. False shows "Sign in" instead.
     */
    retryable: Boolean = true,
    onSignIn: () -> Unit = {},
    /** A non-owner account: Space is owner-only, so the owner-only state shows instead (see ArtifactsScreen). */
    ownerOnly: Boolean = false,
) {
    val spacing = LocalDuaGenAISpacing.current
    if (ownerOnly) {
        SpaceOwnerOnlyState(modifier = modifier.testTag("space_owner_only")) {
            MemoryGlyph(
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(28.dp),
            )
        }
        return
    }
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            MemoryGlyph(
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(48.dp),
            )
            Spacer(Modifier.height(spacing.lg))
            Text(
                text = message,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(spacing.lg))
            DuaButton(
                onClick = if (retryable) onRetry else onSignIn,
            ) {
                Text(
                    text = stringResource(if (retryable) R.string.memory_retry else R.string.memory_sign_in),
                    style = DuaGenAITextStyles.button,
                )
            }
        }
    }
}

/**
 * One memory row, wrapped in a swipe-to-delete gesture and carrying a long-press
 * context menu.
 *
 * SWIPE — dragging the row from end to start reveals an error-tinted panel with a
 * delete glyph, and completing the swipe opens the delete confirmation. The box
 * is told never to settle dismissed (`confirmValueChange` returns false), so the
 * row springs back and the dialog owns the decision — no ghost row, no jump, and
 * nothing is destroyed by a stray swipe.
 *
 * LONG-PRESS (this fix) — pressing and holding the row opens a Material 3
 * [DropdownMenu] anchored to it, with two actions: Open and Delete, the
 * destructive one last behind a divider. This is the SAME pattern the Artifacts
 * grid uses, so the two surfaces read alike. The menu's Delete sets the same
 * `pendingDelete` the swipe sets, so both gestures share ONE confirmation and one
 * repository call — no duplicate delete logic.
 *
 * Both gestures only exist inside the loaded, non-empty branch, so they are
 * automatically unavailable while loading or in error. They wrap the ROW rather
 * than the list, so they keep working over a filtered/searched list.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun SwipeToDeleteMemoryRow(
    memory: MemoryItem,
    badge: MemoryBadge?,
    onEditPage: () -> Unit,
    onSwipeDelete: () -> Unit,
    menuOpen: Boolean,
    onLongPress: () -> Unit,
    onMenuDismiss: () -> Unit,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
    onForget: () -> Unit,
    onToggleScope: () -> Unit,
    onOpenDetail: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) onSwipeDelete()
            // Never settle dismissed: the confirmation dialog decides, and the
            // row must not leave a ghost behind.
            false
        },
    )

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = true,
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(DuaGenAITheme.shapes.card)
                    .background(MaterialTheme.colorScheme.errorContainer),
                contentAlignment = Alignment.CenterEnd,
            ) {
                MemoryDeleteGlyph(
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier
                        .padding(end = spacing.md)
                        .size(24.dp),
                )
            }
        },
    ) {
        // The row and its context menu share a Box, so the menu anchors to the
        // ROW the user pressed rather than to the screen. The menu is only
        // reachable from the loaded list, so it is automatically unavailable
        // while loading or in error.
        Box {
            MemoryCard(
                memory = memory,
                badge = badge,
                onLongPress = onLongPress,
                // A plain tap opens the DETAIL dialog — the same surface the
                // menu's URL-less "Open" falls back to. It is the one place the
                // "Open source" button lives, so a memory with a URL is reachable
                // by tap as well as by long-press.
                onClick = onOpenDetail,
                onForget = onForget,
            )
            MemoryContextMenu(
                memory = memory,
                expanded = menuOpen,
                onDismiss = onMenuDismiss,
                onOpen = onOpen,
                onDelete = onDelete,
                onForget = onForget,
                onToggleScope = onToggleScope,
                onEditPage = onEditPage,
            )
        }
    }
}

/**
 * The long-press context menu (this fix).
 *
 * Actions:
 *   • Open           -> hands the memory's URL to the SHARED [UrlOpener]
 *   • Toggle Scope   -> switch between Global and Group
 *   • ── divider ──
 *   • Delete         -> opens the SAME confirmation the swipe opens
 */
@Composable
private fun MemoryContextMenu(
    memory: MemoryItem,
    expanded: Boolean,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
    onForget: () -> Unit = {},
    onToggleScope: () -> Unit = {},
    onEditPage: () -> Unit = {},
) {
    val openCd = stringResource(R.string.memory_open_cd, memory.title)
    val editPageCd = stringResource(R.string.memory_edit_page_cd, memory.title)
    val deleteCd = stringResource(R.string.memory_delete_cd, memory.title)
    val forgetMenuCd = stringResource(R.string.memory_forget_menu_cd, memory.title)
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.memory_open), style = DuaGenAITextStyles.rowTitle) },
            onClick = onOpen,
            modifier = Modifier
                .minTouchTarget()
                .semantics { contentDescription = openCd },
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.memory_action_edit_page), style = DuaGenAITextStyles.rowTitle) },
            onClick = onEditPage,
            modifier = Modifier
                .minTouchTarget()
                .semantics { contentDescription = editPageCd },
        )
        val scopeLabel = if (memory.scope.startsWith("group")) "Make Global" else "Make Group"
        val scopeCd = stringResource(R.string.memory_scope_cd, scopeLabel, memory.title)
        DropdownMenuItem(
            text = { Text(scopeLabel, style = DuaGenAITextStyles.rowTitle) },
            onClick = {
                onToggleScope()
                onDismiss()
            },
            modifier = Modifier
                .minTouchTarget()
                .semantics { contentDescription = scopeCd },
        )
        // The destructive action is separated from the safe one, per M3.
        DuaDivider()
        DropdownMenuItem(
            text = {
                Text(
                    text = stringResource(R.string.memory_forget),
                    style = DuaGenAITextStyles.rowTitle,
                    color = MaterialTheme.colorScheme.error,
                )
            },
            onClick = onForget,
            modifier = Modifier
                .minTouchTarget()
                .semantics { contentDescription = forgetMenuCd },
        )
        DropdownMenuItem(
            text = {
                Text(
                    text = stringResource(R.string.action_delete),
                    style = DuaGenAITextStyles.rowTitle,
                    color = MaterialTheme.colorScheme.error,
                )
            },
            onClick = onDelete,
            modifier = Modifier
                .minTouchTarget()
                .semantics { contentDescription = deleteCd },
        )
    }
}

/**
 * The swipe panel's delete glyph: a bin with a lid, drawn with [Canvas].
 *
 * Same reason as [MemoryGlyph] — the kit ships `material-icons-core` only. It
 * takes a `tint`, never a literal colour.
 */
@Composable
private fun MemoryDeleteGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val bar = TeamilyStroke.icon.toPx()
        // Lid.
        drawLine(color = tint, start = Offset(w * 0.16f, h * 0.28f), end = Offset(w * 0.84f, h * 0.28f), strokeWidth = bar, cap = StrokeCap.Round)
        // Handle.
        drawLine(color = tint, start = Offset(w * 0.40f, h * 0.28f), end = Offset(w * 0.40f, h * 0.16f), strokeWidth = bar, cap = StrokeCap.Round)
        drawLine(color = tint, start = Offset(w * 0.60f, h * 0.28f), end = Offset(w * 0.60f, h * 0.16f), strokeWidth = bar, cap = StrokeCap.Round)
        drawLine(color = tint, start = Offset(w * 0.40f, h * 0.16f), end = Offset(w * 0.60f, h * 0.16f), strokeWidth = bar, cap = StrokeCap.Round)
        // Body.
        val p = Path().apply {
            moveTo(w * 0.24f, h * 0.28f)
            lineTo(w * 0.30f, h * 0.86f)
            lineTo(w * 0.70f, h * 0.86f)
            lineTo(w * 0.76f, h * 0.28f)
        }
        drawPath(path = p, color = tint, style = Stroke(width = bar, cap = StrokeCap.Round, join = StrokeJoin.Round))
        // Two ribs.
        drawLine(color = tint, start = Offset(w * 0.42f, h * 0.42f), end = Offset(w * 0.44f, h * 0.72f), strokeWidth = bar, cap = StrokeCap.Round)
        drawLine(color = tint, start = Offset(w * 0.58f, h * 0.42f), end = Offset(w * 0.56f, h * 0.72f), strokeWidth = bar, cap = StrokeCap.Round)
    }
}

/**
 * One memory, as a card.
 *
 * The layout is the kit's own row anatomy: a leading tinted tile (the category
 * indicator), a two-line text column, and the timestamp trailing. It reuses
 * `DuaGenAITheme.shapes.card`, `colors.brandSoft` / `onBrandSoft` and the shared
 * text styles, so it reads like the agent rows rather than like a new component.
 *
 * The card carries a LONG-PRESS (this fix) that opens the context menu, so it
 * uses `combinedClickable` rather than a plain `clickable` — the same choice the
 * Artifacts card makes. The row has no tap action of its own, so only the
 * long-press is wired.
 */
@OptIn(ExperimentalFoundationApi::class)
/**
 * The Memory overview: page and topic counts, the Reorganize button, and the Profile and Next
 * actions pages the reorganize pass writes from global memories. Tapping a page opens it in the
 * page editor like any other memory.
 */
@Composable
private fun MemoryOverview(
    uiState: MemoryTabState,
    onReorganize: ((MemoryReorganizeResult) -> String) -> Unit,
    onOpenPage: (MemoryItem) -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val done = stringResource(R.string.memory_reorganize_done)
    val doneNoAi = stringResource(R.string.memory_reorganize_done_no_ai)
    val reorganizeCd = stringResource(R.string.memory_reorganize_cd)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("memory_overview"),
        shape = TeamilyShapes.card,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, teamilyPalette().borderGradient),
    ) {
        Column(Modifier.padding(spacing.md), verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.memory_overview_title),
                        style = DuaGenAITextStyles.rowTitle,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.memory_overview_counts, uiState.pageCount, uiState.topics.size),
                        style = DuaGenAITextStyles.snippet,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                DuaButton(
                    variant = DuaButtonVariant.Outline,
                    onClick = {
                        onReorganize { result ->
                            val fixed = result.topicsRenamed + result.topicsAssigned
                            String.format(java.util.Locale.getDefault(), if (result.aiSkipped) doneNoAi else done, result.merged, fixed)
                        }
                    },
                    enabled = !uiState.reorganizing,
                    modifier = Modifier
                        .minTouchTarget()
                        .testTag("memory_reorganize")
                        .semantics { contentDescription = reorganizeCd },
                ) {
                    if (uiState.reorganizing) {
                        CircularProgressIndicator(modifier = Modifier.size(LocalDuaGenAISizes.current.iconBase), strokeWidth = 2.dp)
                    } else {
                        Text(stringResource(R.string.memory_reorganize))
                    }
                }
            }
            val profile = uiState.profilePage
            val nextActions = uiState.nextActionsPage
            if (profile == null && nextActions == null) {
                Text(
                    text = stringResource(R.string.memory_overview_hint),
                    style = DuaGenAITextStyles.snippet,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            profile?.let { MemoryOverviewPage(stringResource(R.string.memory_profile_title), it, onOpenPage) }
            nextActions?.let { MemoryOverviewPage(stringResource(R.string.memory_next_actions_title), it, onOpenPage) }
            MemoryGraphView(uiState.memories, onOpenPage)
        }
    }
}

/**
 * The memory graph: pages as dots on a circle, a line between two pages that share a topic or a tag.
 * A tap on a dot opens that page; the list below stays the accessible way to every page. Shown only
 * with two or more pages. Colours come from the theme.
 */
@Composable
private fun MemoryGraphView(memories: List<MemoryItem>, onOpenPage: (MemoryItem) -> Unit) {
    val graph = remember(memories) { memoryGraph(memories) }
    if (graph.nodes.size < 2) return
    val spacing = LocalDuaGenAISpacing.current
    val positions = remember(graph) { memoryGraphPositions(graph.nodes.size) }
    val lineColor = MaterialTheme.colorScheme.outlineVariant
    val dotColor = MaterialTheme.colorScheme.primary
    val cd = stringResource(R.string.memory_graph_cd, graph.nodes.size, graph.edges.size)
    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        Text(
            text = stringResource(R.string.memory_graph_title),
            style = DuaGenAITextStyles.rowTitle,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .testTag("memory_graph")
                .semantics { contentDescription = cd }
                .pointerInput(graph) {
                    detectTapGestures { tap ->
                        // The nearest dot within a 24dp reach (48dp wide) opens its page.
                        val reach = 24.dp.toPx()
                        val hit = positions.indices.minByOrNull { i ->
                            val dx = positions[i].first * size.width - tap.x
                            val dy = positions[i].second * size.height - tap.y
                            dx * dx + dy * dy
                        }?.takeIf { i ->
                            val dx = positions[i].first * size.width - tap.x
                            val dy = positions[i].second * size.height - tap.y
                            dx * dx + dy * dy <= reach * reach
                        }
                        if (hit != null) onOpenPage(graph.nodes[hit])
                    }
                },
        ) {
            fun at(i: Int) = Offset(positions[i].first * size.width, positions[i].second * size.height)
            graph.edges.forEach { (a, b) -> drawLine(lineColor, at(a), at(b), strokeWidth = 1.dp.toPx()) }
            graph.nodes.indices.forEach { i -> drawCircle(dotColor, radius = 4.dp.toPx(), center = at(i)) }
        }
        Text(
            text = stringResource(R.string.memory_graph_hint),
            style = DuaGenAITextStyles.snippet,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** One generated page in the overview: its heading and summary; a tap opens the page. */
@Composable
private fun MemoryOverviewPage(heading: String, page: MemoryItem, onOpenPage: (MemoryItem) -> Unit) {
    val spacing = LocalDuaGenAISpacing.current
    val openCd = stringResource(R.string.memory_overview_open_cd, heading)
    Surface(
        onClick = { onOpenPage(page) },
        modifier = Modifier
            .fillMaxWidth()
            .minTouchTarget()
            .testTag("memory_overview_page_${page.id}")
            .semantics { contentDescription = openCd },
        shape = DuaGenAITheme.shapes.pill,
        color = DuaGenAITheme.colors.brandSoft,
    ) {
        Column(Modifier.padding(horizontal = spacing.md, vertical = spacing.sm)) {
            Text(
                text = heading,
                style = DuaGenAITextStyles.rowTitle,
                color = DuaGenAITheme.colors.onBrandSoft,
            )
            if (page.summary.isNotBlank()) {
                Text(
                    text = page.summary,
                    style = DuaGenAITextStyles.snippet,
                    color = DuaGenAITheme.colors.onBrandSoft,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * One memory card (Dua-Duet `MemorySpaceItemCard`): the kind tile, the New / Updated
 * mark and the title, the summary, how Dua knows it, a meta line with the time and
 * the tags, and Forget. Opaque, so the swipe's delete panel only shows where the
 * card moved away.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MemoryCard(
    memory: MemoryItem,
    badge: MemoryBadge?,
    onLongPress: () -> Unit,
    onClick: () -> Unit,
    onForget: () -> Unit = {},
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    val displayTitle = memory.text.ifBlank { memory.title }
    val cardCd = stringResource(R.string.memory_card_cd, memory.title)
    val forgetCd = stringResource(R.string.memory_forget_cd, displayTitle)
    val chatSourceLabel = stringResource(R.string.memory_source_chat)
    val taskSourceLabel = stringResource(R.string.memory_source_task)
    val provenanceSummary = remember(memory.sourceType, memory.sourceLabel, memory.createdAt, memory.createdAtMs, memory.timestamp, chatSourceLabel, taskSourceLabel) {
        memoryProvenanceSummary(memory, chatLabel = chatSourceLabel, taskLabel = taskSourceLabel)
    }

    // Dua-Duet `MemorySpaceItemCard` (owner, 19 Dec 2026): a 20dp card with a hairline, the
    // 40dp kind tile beside the mark, the title and Forget, then the summary, how Dua knows it
    // and the meta line. Pin, Copy and Use in chat are not here:
    // the app has no backend for them yet.
    Surface(
        shape = DuaGenAITheme.shapes.card,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(sizes.strokeThin, palette.border),
        modifier = Modifier
            .fillMaxWidth()
            .clip(DuaGenAITheme.shapes.card)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongPress,
            )
            // A stable handle for the swipe gesture: the card's own text is
            // several nodes, so a test (and a screen reader) needs one node that
            // IS the card.
            .semantics { contentDescription = cardCd },
    ) {
    Column(
        modifier = Modifier.padding(start = spacing.s12, top = spacing.xs, end = spacing.xs, bottom = spacing.s12),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(MemoryKindTileSize)
                    .clip(TeamilyShapes.md)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Description,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(sizes.iconBase),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(spacing.xxs),
            ) {
                if (badge != null) {
                    Text(
                        text = stringResource(
                            when (badge) {
                                MemoryBadge.Unread -> R.string.memory_badge_unread
                                MemoryBadge.New -> R.string.memory_badge_new
                                MemoryBadge.Updated -> R.string.memory_badge_updated
                            },
                        ),
                        style = DuaGenAITextStyles.eyebrow,
                        color = palette.accentText,
                    )
                }
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            // Forget sits where Duet puts its pin circle, so the card stays one row shorter.
            TextButton(
                onClick = onForget,
                modifier = Modifier
                    .minTouchTarget()
                    .semantics { contentDescription = forgetCd }
                    .testTag("memory_forget_${memory.id}"),
            ) {
                Text(
                    text = stringResource(R.string.memory_forget),
                    style = DuaGenAITextStyles.button,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
        if (memory.summary.isNotBlank() && memory.summary != displayTitle) {
            Text(
                text = memory.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (provenanceSummary != null) {
            Text(
                text = stringResource(R.string.memory_how_dua_knows, provenanceSummary),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("memory_provenance_${memory.id}"),
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Outlined.Schedule,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(sizes.iconSection),
            )
            Spacer(Modifier.width(spacing.xs))
            // Time, category and tags as separate labels on one line.
            listOf(memoryRelativeTime(memory), memory.category)
                .plus(memory.tags.map { "#$it" })
                .filter { it.isNotBlank() }
                .forEachIndexed { index, label ->
                    if (index > 0) Spacer(Modifier.width(spacing.sm))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
        }
    }
    }
}

/** Dua-Duet memory card: a 40dp kind tile. */
private val MemoryKindTileSize = 40.dp

/**
 * The three Memory shortcut cards (approved Space Memory board): My Profile and
 * Next Actions open the pages the Reorganize pass writes, My Artifacts goes to
 * the Artifact pane.
 */
@Composable
private fun MemoryShortcutCards(
    onProfile: () -> Unit,
    onNextActions: () -> Unit,
    onArtifacts: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val palette = teamilyPalette()
    Column(
        modifier = Modifier.padding(bottom = spacing.lg),
        verticalArrangement = Arrangement.spacedBy(spacing.s12),
    ) {
        MemoryShortcutCard(
            title = stringResource(R.string.memory_card_profile),
            subtitle = stringResource(R.string.memory_card_profile_sub),
            icon = Icons.Outlined.AccountCircle,
            tile = palette.memoryTileProfile,
            ink = palette.memoryTileInk,
            onClick = onProfile,
        )
        MemoryShortcutCard(
            title = stringResource(R.string.memory_card_actions),
            subtitle = stringResource(R.string.memory_card_actions_sub),
            icon = Icons.Outlined.CalendarToday,
            tile = palette.memoryTileActions,
            ink = palette.memoryTileInkDark,
            onClick = onNextActions,
        )
        MemoryShortcutCard(
            title = stringResource(R.string.memory_card_artifacts),
            subtitle = stringResource(R.string.memory_card_artifacts_sub),
            icon = Icons.Outlined.Inventory2,
            tile = palette.memoryTileArtifacts,
            ink = palette.memoryTileInk,
            onClick = onArtifacts,
        )
    }
}

@Composable
private fun MemoryShortcutCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tile: Color,
    ink: Color,
    onClick: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    DuaCard(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = title },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = spacing.s12, vertical = spacing.lg),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(sizes.spaceTile)
                    .clip(TeamilyShapes.md)
                    .background(tile),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(sizes.iconXl))
            }
            Spacer(Modifier.width(spacing.s12))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = DuaGenAITextStyles.rowTitle.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = DuaGenAITextStyles.snippet,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            // The Dua Warm chevron: the card opens a page.
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(sizes.iconLg),
            )
        }
    }
}

/** A topic group's header: chevron, the topic in capitals and its count; a tap folds the group. */
@Composable
private fun MemoryTopicHeader(topic: String, count: Int, expanded: Boolean, onToggle: () -> Unit) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    val cd = pluralStringResource(R.plurals.memory_group_cd, count, topic, count)
    val state = stringResource(if (expanded) R.string.memory_group_expanded else R.string.memory_group_collapsed)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = sizes.touchTarget)
            .clickable(role = Role.Button, onClick = onToggle)
            .semantics {
                contentDescription = cd
                stateDescription = state
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (expanded) Icons.Filled.KeyboardArrowDown else Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = palette.memorySection,
            modifier = Modifier.size(sizes.iconSection),
        )
        Spacer(Modifier.width(spacing.xs))
        Text(
            text = topic,
            style = DuaGenAITextStyles.sectionLabel,
            color = palette.memorySection,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        Spacer(Modifier.width(spacing.sm))
        Text(
            text = count.toString(),
            style = DuaGenAITextStyles.sectionLabel,
            color = palette.memorySection,
        )
    }
}

/** The Memory filter sheet: category chips, then topic chips when memories have topics. */
private fun memoryMarkdown(page: MemoryItem): String = buildString {
    append("# ").append(page.title)
    if (page.topic.isNotBlank()) append("\nTopic: ").append(page.topic)
    if (page.tags.isNotEmpty()) append("\nTags: ").append(page.tags.joinToString(", "))
    val content = page.body.ifBlank { page.summary }
    if (content.isNotBlank()) append("\n\n").append(content)
}

@Composable
private fun MemoryFilterSheet(
    uiState: MemoryTabState,
    onCategoryChange: (MemoryCategory) -> Unit,
    onTopicChange: (String?) -> Unit,
    onTagChange: (String?) -> Unit,
    onSortByUpdatesChange: (Boolean) -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = spacing.gutter)
            .padding(bottom = spacing.lg)
            .testTag("memory_filter_sheet"),
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        Text(
            text = stringResource(R.string.memory_filters_title),
            style = DuaGenAITextStyles.rowTitle,
            color = MaterialTheme.colorScheme.onSurface,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
            MemoryCategory.entries.forEach { entry ->
                val filterCd = stringResource(R.string.memory_filter_cd, entry.label)
                DuaChip(
                    selected = entry == uiState.category,
                    onClick = { onCategoryChange(entry) },
                    // A distinct description per chip: the rows also carry
                    // their category as text ("Project").
                    modifier = Modifier
                        .semantics { contentDescription = filterCd },
                    label = entry.label,
                )
            }
        }
        if (uiState.topics.isNotEmpty()) {
            Text(
                text = stringResource(R.string.memory_filters_topic),
                style = DuaGenAITextStyles.eyebrow,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val allTopicsCd = stringResource(R.string.memory_topics_all_cd)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                DuaChip(
                    selected = uiState.topic == null,
                    onClick = { onTopicChange(null) },
                    modifier = Modifier
                        .semantics { contentDescription = allTopicsCd },
                    label = stringResource(R.string.memory_topics_all),
                )
                uiState.topics.forEach { entry ->
                    val topicCd = stringResource(R.string.memory_topic_cd, entry.topic)
                    DuaChip(
                        selected = uiState.topic == entry.topic,
                        onClick = { onTopicChange(if (uiState.topic == entry.topic) null else entry.topic) },
                        modifier = Modifier
                            .semantics { contentDescription = topicCd },
                        label = stringResource(R.string.memory_topic_chip, entry.topic, entry.count),
                    )
                }
            }
        }
        Text(
            text = stringResource(R.string.memory_filters_sort),
            style = DuaGenAITextStyles.eyebrow,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
            DuaChip(
                selected = uiState.sortByUpdates,
                onClick = { onSortByUpdatesChange(!uiState.sortByUpdates) },
                modifier = Modifier.testTag("memory_sort_updates_chip"),
                label = stringResource(R.string.memory_filter_recent_updates),
            )
        }
        if (uiState.availableTags.isNotEmpty()) {
            Text(
                text = stringResource(R.string.memory_filters_tags),
                style = DuaGenAITextStyles.eyebrow,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                uiState.availableTags.forEach { tag ->
                    val tagSelected = uiState.tag.equals(tag, ignoreCase = true)
                    DuaChip(
                        selected = tagSelected,
                        onClick = { onTagChange(if (tagSelected) null else tag) },
                        label = tag,
                    )
                }
            }
        }
    }
}

/**
 * The filtered-to-nothing state.
 *
 * When the search + chips hide every memory this panel replaces the list, and it
 * says WHY the area is empty plus the one tap that fixes it. This is the
 * difference between "no results" and a list that silently looks broken.
 */
@Composable
private fun MemoryNoMatch(onClear: () -> Unit, modifier: Modifier = Modifier) {
    val spacing = LocalDuaGenAISpacing.current
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            MemoryGlyph(
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(48.dp),
            )
            Spacer(Modifier.height(spacing.lg))
            Text(
                text = stringResource(R.string.memory_no_match),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(spacing.sm))
            Text(
                text = stringResource(R.string.memory_no_match_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(spacing.lg))
            DuaButton(
                variant = DuaButtonVariant.Outline,
                onClick = onClear,
                modifier = Modifier.minTouchTarget(),
            ) {
                Text(stringResource(R.string.memory_clear_filters), style = DuaGenAITextStyles.button)
            }
        }
    }
}

/**
 * The Memory glyph: a rounded card with three lines inside, stroke only.
 *
 * Drawn with [Canvas] rather than imported because the kit's icon set is
 * `material-icons-core` only — it has no memory glyph — and pulling
 * `material-icons-extended` for one shape would add a multi-megabyte
 * dependency. Same approach as the bottom nav's `TabGlyph`.
 */
@Composable
private fun MemoryGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = Stroke(width = TeamilyStroke.icon.toPx(), cap = StrokeCap.Round)
        val w = size.width
        val h = size.height

        // Outer card.
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.12f, h * 0.18f),
            size = Size(w * 0.76f, h * 0.64f),
            cornerRadius = CornerRadius(w * 0.12f, w * 0.12f),
            style = stroke,
        )

        // Three "remembered" lines.
        val lineStart = w * 0.28f
        val lineEnd = w * 0.72f
        listOf(0.38f, 0.50f, 0.62f).forEach { y ->
            drawLine(
                color = tint,
                start = Offset(lineStart, h * y),
                end = Offset(lineEnd, h * y),
                strokeWidth = TeamilyStroke.icon.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}

@Preview(name = "Memory — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun MemoryLight() = DuaGenAITheme(darkTheme = false) {
    MemoryScreen(repository = MemoryRepository(seed = sampleMemories, loadDelayMs = 0))
}

@Preview(name = "Memory — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun MemoryDark() = DuaGenAITheme(darkTheme = true) {
    MemoryScreen(repository = MemoryRepository(seed = sampleMemories, loadDelayMs = 0))
}

@Preview(name = "Memory — empty — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun MemoryEmpty() = DuaGenAITheme(darkTheme = false) {
    MemoryScreen(repository = MemoryRepository(seed = emptyList(), loadDelayMs = 0))
}

@Preview(name = "Memory — empty — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun MemoryEmptyDark() = DuaGenAITheme(darkTheme = true) {
    MemoryScreen(repository = MemoryRepository(seed = emptyList(), loadDelayMs = 0))
}

@Preview(name = "Memory — error — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun MemoryErrorPreview() = DuaGenAITheme(darkTheme = false) {
    MemoryScreen(repository = MemoryRepository(seed = sampleMemories, failOnLoad = true, loadDelayMs = 0))
}

@Preview(name = "Memory — error — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun MemoryErrorDark() = DuaGenAITheme(darkTheme = true) {
    MemoryScreen(repository = MemoryRepository(seed = sampleMemories, failOnLoad = true, loadDelayMs = 0))
}

/**
 * The Memory screen's own header row (Space Phase 1): how many memories are
 * unread and "Mark all memories read". It sits under the frozen Space header and
 * only shows while something is unread.
 */
@Composable
private fun MemoryUnreadHeader(unreadCount: Int, onMarkAllRead: (String) -> Unit) {
    val spacing = LocalDuaGenAISpacing.current
    val failedText = stringResource(R.string.memory_mark_all_read_failed)
    Row(
        modifier = Modifier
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
        TextButton(
            onClick = { onMarkAllRead(failedText) },
            modifier = Modifier
                .minTouchTarget()
                .testTag("memory_mark_all_read"),
        ) {
            Text(text = stringResource(R.string.memory_mark_all_read), style = DuaGenAITextStyles.button)
        }
    }
}

/** A memory's time as "5 min ago" from the server row time, else the server's own label. */
private fun memoryRelativeTime(memory: MemoryItem): String {
    val at = memory.updatedAtMs.takeIf { it > 0 } ?: memory.createdAtMs.takeIf { it > 0 } ?: return memory.timestamp
    return android.text.format.DateUtils.getRelativeTimeSpanString(
        at,
        System.currentTimeMillis(),
        android.text.format.DateUtils.MINUTE_IN_MILLIS,
    ).toString()
}

/**
 * Formats "how Dua knows this" (`<source> · <date>`) when the backend sent provenance fields,
 * or null on older backends without `source_type` / `source_label` so the line stays hidden.
 */
internal fun memoryProvenanceSummary(
    memory: MemoryItem,
    chatLabel: String = "Chat",
    taskLabel: String = "Task",
): String? {
    val kind = when (memory.sourceType) {
        "task" -> taskLabel
        "chat" -> chatLabel
        else -> ""
    }
    val label = memory.sourceLabel.trim()
    val source = when {
        kind.isNotEmpty() && label.isNotEmpty() -> "$kind \u00b7 $label"
        label.isNotEmpty() -> label
        kind.isNotEmpty() -> kind
        else -> return null
    }
    val date = formatMemoryProvenanceDate(memory.createdAt, memory.createdAtMs)
        .ifBlank { memory.timestamp.trim() }
    return if (date.isNotEmpty()) "$source \u00b7 $date" else source
}

private fun formatMemoryProvenanceDate(iso: String?, epochMs: Long): String {
    val date: Date? = when {
        !iso.isNullOrBlank() -> {
            // minSdk 24 SimpleDateFormat cannot parse fractional seconds, so strip them.
            val normalized = iso.trim().replace(Regex("\\.\\d+"), "").let {
                if (it.endsWith("Z")) it.dropLast(1) + "+00:00" else it
            }
            runCatching {
                SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }.parse(normalized)
            }.getOrNull() ?: runCatching {
                SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(iso.trim().take(10))
            }.getOrNull()
        }
        epochMs > 0L -> Date(epochMs)
        else -> null
    }
    return date?.let { SimpleDateFormat("d MMM yyyy", Locale.US).format(it) }.orEmpty()
}
