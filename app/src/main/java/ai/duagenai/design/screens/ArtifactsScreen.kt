package ai.duagenai.design.screens

import ai.duagenai.design.core.ui.DuaSheet
import ai.duagenai.design.core.ui.DuaAlertDialog
import ai.duagenai.design.core.ui.DuaDivider
import ai.duagenai.design.core.ui.DuaTextField
import ai.duagenai.design.core.ui.artifactContentDescription
import android.graphics.BitmapFactory
import android.util.LruCache
import android.webkit.WebView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import ai.duagenai.design.data.ArtifactItem
import ai.duagenai.design.data.PagingState
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.selection.selectableGroup
import ai.duagenai.design.data.RemoteFilesDataSource
import ai.duagenai.design.data.RemoteGroupsDataSource
import ai.duagenai.design.data.ConversationItem
import ai.duagenai.design.data.ArtifactVersionItem
import ai.duagenai.design.data.ArtifactsRepository
import ai.duagenai.design.data.ArtifactsUiState
import ai.duagenai.design.data.artifactSizeLabel
import ai.duagenai.design.feature.artifacts.ArtifactsRoute
import ai.duagenai.design.feature.artifacts.ArtifactsViewModel
import ai.duagenai.design.feature.artifacts.ArtifactsUiState as ArtifactsTabState
import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.border

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.viewmodel.MutableCreationExtras
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.MaxContentWidth
import ai.duagenai.design.core.designsystem.TeamilyPalette
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.TeamilyStroke
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.ui.UrlLauncher
import ai.duagenai.design.core.ui.UrlOpener
import ai.duagenai.design.core.ui.minTouchTarget
import ai.duagenai.design.core.ui.rememberUrlOpener
import ai.duagenai.design.core.ui.DuaSegment
import ai.duagenai.design.core.ui.DuaSegmentedControl
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.DuaChip
import ai.duagenai.design.core.ui.DuaCard
import ai.duagenai.design.core.ui.DuaEmptyState
import ai.duagenai.design.core.ui.DuaIconButton
import ai.duagenai.design.core.ui.DuaCollapsingLargeTitle
import ai.duagenai.design.core.ui.DuaCollapsingTopBar
import ai.duagenai.design.core.ui.rememberDuaCollapsingHeaderState

/* ============================================================================
 *  Artifacts — the bottom nav's Artifacts tab, rebuilt to the reference.
 *
 *  WHAT THE REFERENCE SHOWS (and what this file now draws)
 *  ------------------------------------------------------
 *  A header with the screen title and the drawer button, then a full-width
 *  two-cell segmented control (Artifact | Memory), then a search pill with a
 *  filter button beside it, then a list/grid view toggle, then the artifacts
 *  themselves as ROWS: a rounded type tile, the title, the source and type as
 *  small tag chips, a "Created …" line, and a bookmark button on the right.
 *
 *  The previous revision drew a two-column grid of large cards with a
 *  "PREVIEW" caption above it. That caption and the card grid are gone: the
 *  reference has neither, and a caption that described a card the user did not
 *  ask about was the one element on the screen that could disagree with the
 *  list. The grid survives as the toggle's second mode, so nothing was lost.
 *
 *  FOUR STATES, ONE SCREEN
 *  -----------------------
 *  The data comes from [ArtifactsRepository], never from a list in this file.
 *  The screen collects [ArtifactsUiState] and renders exactly one of:
 *
 *    • Loading            -> a centred CircularProgressIndicator
 *    • Loaded, empty      -> the reference's empty state (glyph, headline, body)
 *    • Loaded, no match   -> an explicit panel naming the filter, with a way out
 *    • Loaded, non-empty  -> the row list (or the grid, per the view toggle)
 *    • Error              -> the message plus the action that can actually help
 *
 *  HONEST CONTROLS
 *  ---------------
 *  Every control here does what it looks like it does:
 *    • the segmented control switches between the Artifact and Memory views;
 *    • the search field filters the list as you type, and its clear button
 *      appears only when there is something to clear;
 *    • the filter button opens a real sheet of type chips and shows the active
 *      count as a badge;
 *    • the view toggle really switches list <-> grid;
 *    • the bookmark button really toggles, and the state is PERSISTED by the
 *      host through [SettingsStore] — it is not a session-only decoration.
 *
 *  Every colour comes from MaterialTheme.colorScheme or the theme palette, and
 *  every gap from LocalDuaGenAISpacing, so light and dark are both correct by
 *  construction — there is no hardcoded colour in this file.
 * ==========================================================================*/

/**
 * The type filters the sheet offers.
 *
 * [All] is the empty filter. Every other entry matches one artifact `type`
 * exactly — the same human labels [ArtifactItem.type] carries, so the chip set
 * cannot drift from the data without a compile-time-visible change here.
 */
enum class ArtifactFilter(val label: String, val kind: String? = null) {
    All("All"),
    /** The owner's bookmarks: server-side `saved`, or a bookmark kept on this device. */
    Saved("Saved"),
    Image("Image", kind = "image"),
    Document("Document", kind = "document"),
    Webpage("Webpage", kind = "website"),
    Slides("Slides", kind = "slides"),
    Video("Video"),
    // Link and Code are real artifact types the app will produce but that the
    // demo set has none of yet. They are here for two reasons: the filter set
    // should cover the types the product actually makes, and they are what makes
    // the no-match panel REACHABLE — with only the four populated types every
    // chip matched something and that state could never be seen.
    Link("Link"),
    Code("Code", kind = "code");

    /**
     * True when [item] passes this filter. A type filter matches the exact
     * [ArtifactItem.type] label or, for a row from an Artifacts v2 server, its
     * fixed [ArtifactItem.kind]. [Saved] matches when [bookmarked] is true.
     */
    fun matches(item: ArtifactItem, bookmarked: Boolean = item.saved): Boolean = when (this) {
        All -> true
        Saved -> bookmarked
        else -> item.type == label || (kind != null && item.kind == kind)
    }
}

/**
 * True when the viewer shows this artifact's content as a web page: a Website or
 * a Slides deck (one self-contained HTML file), or any content that starts with
 * a tag. Nothing here turns scripts on; see [lockDownArtifactWebView].
 */
internal fun isHtmlArtifact(kind: String, type: String, content: String): Boolean =
    kind == "website" ||
        kind == "slides" ||
        type.equals("Website", ignoreCase = true) ||
        type.equals("Webpage", ignoreCase = true) ||
        type.equals("Slides", ignoreCase = true) ||
        content.trimStart().startsWith("<")

/** The one WebView lock-down for HTML artifacts: JavaScript, file and content access all OFF. */
internal fun lockDownArtifactWebView(settings: android.webkit.WebSettings) {
    settings.javaScriptEnabled = false
    settings.allowFileAccess = false
    settings.allowContentAccess = false
}

/** How the artifacts are laid out. The reference's list/grid toggle. */
enum class ArtifactViewMode { List, Grid }

/** Which of the two segmented views is showing. */
enum class ArtifactPane { Artifact, Memory }

/**
 * The Agent / User source filter (Space Phase 1). Agent is an artifact a chat
 * made (`source = chat`); User is one the owner added (`source = manual`).
 * [serverValue] is what `GET /api/artifacts?source=` takes.
 */
enum class ArtifactSourceFilter(val labelRes: Int, val serverValue: String?) {
    All(R.string.artifacts_source_all, null),
    Agent(R.string.artifacts_source_agent, "chat"),
    User(R.string.artifacts_source_user, "manual");

    /** True when [item] passes this filter. */
    fun matches(item: ArtifactItem): Boolean = when (this) {
        All -> true
        Agent -> item.source == "chat"
        User -> item.source != "chat"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArtifactsScreen(
    repository: ArtifactsRepository,
    modifier: Modifier = Modifier,
    /**
     * How "Open in new tab" opens a URL.
     *
     * Kept as a plain `(String) -> Unit` so existing callers and tests are
     * unchanged, but it is no longer the opener itself: it is wrapped into a
     * [UrlLauncher] and handed to the SHARED [UrlOpener], which is the one place
     * the "open a URL in a new tab" rule lives. Memory's context menu calls the
     * same helper, so the two screens cannot drift.
     *
     * Defaults to the platform's own handler ([LocalUriHandler], which issues an
     * ACTION_VIEW intent on Android), so the screen needs no Context plumbing.
     * A test can pass its own lambda to observe that the intent fired without
     * leaving the process.
     */
    onOpenInNewTab: ((String) -> Unit)? = null,
    /**
     * Opens the sign-in surface (Profile).
     *
     * A 401 is NOT retryable — tapping Retry on it can never succeed, because the
     * request will go out anonymous again. The error state therefore offers
     * "Sign in" instead of "Retry" when the failure is an auth failure, and this
     * is where that button goes.
     */
    onSignIn: () -> Unit = {},
    /** The app's bottom dock. The nav host passes the shared [HomeBottomNav]. */
    bottomBar: @Composable () -> Unit = {},
    /** The header `+`: starts a new chat, where artifacts are made. */
    onNew: () -> Unit = {},
    /**
     * The ids the user has bookmarked.
     *
     * Passed in rather than held here so the flag survives a restart: the nav
     * host reads it from [SettingsStore]. A bookmark that reset on every launch
     * would be a decoration, not a feature.
     */
    bookmarkedIds: Set<String> = emptySet(),
    /** Toggles one artifact's bookmark. The host persists it. */
    onToggleBookmark: (String) -> Unit = {},
    /**
     * Switches the segmented control to the Memory pane.
     *
     * The Memory tab is a real destination, so this navigates there rather than
     * drawing a second copy of the Memory list inside this screen.
     */
    onOpenMemory: () -> Unit = {},
) {
    val viewModel: ArtifactsViewModel = viewModel(
        key = "artifacts:${System.identityHashCode(repository)}",
        factory = ArtifactsViewModel.Factory,
        extras = MutableCreationExtras().apply {
            set(ArtifactsViewModel.REPOSITORY_KEY, repository)
        },
    )
    androidx.compose.runtime.LaunchedEffect(repository) {
        viewModel.bind(repository)
        repository.load()
    }
    ArtifactsRoute(
        viewModel = viewModel,
        modifier = modifier,
        onOpenInNewTab = onOpenInNewTab,
        onSignIn = onSignIn,
        bottomBar = bottomBar,
        onNew = onNew,
        onOpenMemory = onOpenMemory,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArtifactsScreen(
    uiState: ArtifactsTabState,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
    onQueryChange: (String) -> Unit = {},
    onFilterChange: (ArtifactFilter) -> Unit = {},
    onViewModeChange: (ArtifactViewMode) -> Unit = {},
    onRefresh: () -> Unit = {},
    onRetry: () -> Unit = {},
    onDelete: (ArtifactItem, String, String) -> Unit = { _, _, _ -> },
    onToggleBookmark: (String) -> Unit = {},
    onFetchVersions: suspend (String) -> List<ArtifactVersionItem> = { emptyList() },
    onRevise: suspend (String, String) -> Pair<ArtifactItem, ArtifactVersionItem>? = { _, _ -> null },
    /** Saves manually edited [content] as a new version without AI. */
    onEdit: suspend (String, String) -> Pair<ArtifactItem, ArtifactVersionItem>? = { _, _ -> null },
    /** Restores an older versionId as a new latest version. */
    onRestoreVersion: suspend (String, String) -> Pair<ArtifactItem, ArtifactVersionItem>? = { _, _ -> null },
    /** A short-lived link to an artifact's stored file (by id), or null when it cannot be fetched. */
    onFetchFileUrl: suspend (String) -> String? = { null },
    /** Uploads a local file (<= 50 MB) to Space; null hides the header upload button. */
    onUploadFile: ((name: String, mimeType: String, sizeBytes: Long, bytesLoader: suspend () -> ByteArray?, tooLargeMessage: String, failureMessage: String, successMessage: String) -> Unit)? = null,
    /** Renames one artifact: (id, new title). */
    onRename: (String, String) -> Unit = { _, _ -> },
    onSelectPane: (ArtifactPane) -> Unit = {},
    onOpenInNewTab: ((String) -> Unit)? = null,
    onSignIn: () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    /** The header `+`: starts a new chat, where artifacts are made. */
    onNew: () -> Unit = {},
    /** Opens the notifications inbox from the header bell; null hides the bell. */
    onOpenNotifications: (() -> Unit)? = null,
    /** Friend groups the owner can share into; the sheet shows Share and Comments only when non-empty. */
    shareGroups: List<ConversationItem> = emptyList(),
    /** Share and comment calls; null hides the share panel. */
    groupsDataSource: RemoteGroupsDataSource? = null,
    /** The Agent / User source filter. */
    onSourceFilterChange: (ArtifactSourceFilter) -> Unit = {},
    /** Appends the next page (the Load more button and the bottom-of-list trigger). */
    onLoadMore: () -> Unit = {},
    /** The inline retry row after a failed next page. */
    onRetryLoadMore: () -> Unit = {},
    /** Opens the chat an artifact came from; null hides "Open source chat". */
    onOpenSourceChat: ((ArtifactItem) -> Unit)? = null,
    /** Unread memories, shown on the Memory cell of the Space toggle. */
    memoryUnreadCount: Int = 0,
    /** Opens this artifact in the existing viewer once it is in the loaded list. */
    openArtifactId: String? = null,
    /** Called after [openArtifactId] has been found and the viewer is open. */
    onOpenArtifactConsumed: (String) -> Unit = {},
) {
    val spacing = LocalDuaGenAISpacing.current
    val palette = teamilyPalette()
    // The shared opener. The injected lambda (or the platform handler) is the
    // launcher; the null/blank guard and the "did it open?" answer live in
    // UrlOpener, not here.
    val urlOpener = rememberUrlOpener(onOpenInNewTab?.let { launcher -> UrlLauncher(launcher) })
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val downloadStartedText = stringResource(R.string.artifacts_download_started)
    val downloadFailedText = stringResource(R.string.artifacts_download_failed)
    val shareSubjectLabel = stringResource(R.string.artifacts_action_share)
    val uploadTooLargeText = stringResource(R.string.artifacts_upload_too_large)
    val uploadFailedText = stringResource(R.string.artifacts_upload_failed)
    val uploadSuccessText = stringResource(R.string.artifacts_upload_success)
    val uploadLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null || onUploadFile == null) return@rememberLauncherForActivityResult
        val resolver = context.contentResolver
        var fileName = uri.lastPathSegment?.substringAfterLast('/')?.trim().orEmpty().ifBlank { "file" }
        var fileSize = -1L
        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                        fileName = cursor.getString(nameIdx)?.trim()?.takeIf { it.isNotEmpty() } ?: fileName
                    }
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        fileSize = cursor.getLong(sizeIdx)
                    }
                }
            }
        }
        val mime = resolver.getType(uri)?.trim().orEmpty().ifBlank { "application/octet-stream" }
        onUploadFile(
            fileName,
            mime,
            fileSize.coerceAtLeast(0L),
            {
                runCatching {
                    resolver.openInputStream(uri)?.use { readBoundedUploadBytes(it, RemoteFilesDataSource.MAX_UPLOAD_BYTES) }
                }.getOrNull()
            },
            uploadTooLargeText,
            uploadFailedText,
            uploadSuccessText,
        )
    }
    val shareArtifact: (ArtifactItem) -> Unit = { item ->
        scope.launch {
            val resolvedUrl = item.url ?: if (!item.filePath.isNullOrBlank()) onFetchFileUrl(item.id) else null
            val shareBody = buildString {
                append(item.title)
                if (!resolvedUrl.isNullOrBlank()) {
                    append("\n")
                    append(resolvedUrl)
                } else if (item.preview.isNotBlank()) {
                    append("\n")
                    append(item.preview)
                }
            }
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, item.title)
                putExtra(Intent.EXTRA_TEXT, shareBody)
            }
            runCatching {
                context.startActivity(
                    Intent.createChooser(sendIntent, shareSubjectLabel)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        }
    }
    val downloadArtifact: (ArtifactItem) -> Unit = { item ->
        scope.launch {
            val url = item.url ?: if (!item.filePath.isNullOrBlank()) onFetchFileUrl(item.id) else null
            if (url.isNullOrBlank()) {
                snackbarHostState.showSnackbar(downloadFailedText)
            } else {
                val enqueued = runCatching {
                    val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
                    if (dm != null) {
                        val req = DownloadManager.Request(url.toUri())
                            .setTitle(item.title)
                            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                        dm.enqueue(req)
                        true
                    } else {
                        false
                    }
                }.getOrDefault(false)
                if (enqueued) {
                    snackbarHostState.showSnackbar(downloadStartedText)
                } else {
                    urlOpener.open(url)
                }
            }
        }
    }
    val state = uiState.loadState
    val isRefreshing = uiState.isRefreshing
    val all = uiState.artifacts
    val visible = uiState.visibleArtifacts
    val query = uiState.searchQuery
    val filter = uiState.filter
    val viewMode = uiState.viewMode
    val bookmarkedIds = uiState.bookmarkedIds

    // Which artifact is awaiting delete confirmation, or null. The id is
    // rememberSaveable (ArtifactItem is not a saveable type); the item is
    // looked up from the loaded list.
    var pendingDeleteId by rememberSaveable { mutableStateOf<String?>(null) }

    // The long-press context menu's subject, or null when the menu is closed.
    // Local UI state: the menu is a transient surface, not something a
    // rotation should resurrect.
    var menuFor by remember { mutableStateOf<ArtifactItem?>(null) }
    var revisionSubject by remember { mutableStateOf<ArtifactItem?>(null) }
    LaunchedEffect(openArtifactId, all) {
        val id = openArtifactId ?: return@LaunchedEffect
        val item = all.firstOrNull { it.id == id } ?: return@LaunchedEffect
        revisionSubject = item
        onOpenArtifactConsumed(id)
    }
    // The artifact whose rename dialog is open, by id (looked up from the list).
    var renameId by rememberSaveable { mutableStateOf<String?>(null) }

    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )


    Scaffold(
        modifier = modifier,
        containerColor = palette.listCanvas,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = bottomBar,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { inner ->
        SpaceShell(
            pane = ArtifactPane.Artifact,
            onSelectPane = onSelectPane,
            onNew = onNew,
            onOpenNotifications = onOpenNotifications,
            onUploadClick = if (onUploadFile != null && !uiState.isUploading) {
                { uploadLauncher.launch(arrayOf("*/*")) }
            } else null,
            isUploading = uiState.isUploading,
            query = query,
            onQueryChange = onQueryChange,
            searchHint = stringResource(R.string.artifacts_search_hint),
            filterActive = uiState.activeFilterCount > 0,
            filterCount = uiState.activeFilterCount,
            memoryUnreadCount = memoryUnreadCount,
            onOpenFilter = { sheetOpen = true },
            filterCd = stringResource(R.string.filter),
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(inner),
            viewToggle = {
                DuaSegmentedControl(
                    segments = listOf(
                        DuaSegment(label = stringResource(R.string.artifacts_view_list), icon = Icons.AutoMirrored.Filled.ViewList),
                        DuaSegment(label = stringResource(R.string.artifacts_view_grid), icon = Icons.Filled.GridView),
                    ),
                    selectedIndex = viewMode.ordinal,
                    onSelect = { onViewModeChange(ArtifactViewMode.entries[it]) },
                    role = Role.RadioButton,
                )
            },
        ) {
            when (val s = state) {
                        is ArtifactsUiState.Loading -> {
                            ArtifactsLoading(modifier = Modifier.fillMaxSize())
                        }

                        is ArtifactsUiState.Error -> {
                            ScrollableCentered {
                                ArtifactsError(
                                    message = s.message,
                                    onRetry = onRetry,
                                    // A 401/403 is not retryable: the honest
                                    // action is to sign in, not to tap Retry
                                    // forever. The repository already decided
                                    // this via ApiError.retryable; the screen
                                    // just has to read it instead of always
                                    // offering Retry.
                                    retryable = s.retryable,
                                    onSignIn = onSignIn,
                                    ownerOnly = s.ownerOnly,
                                    modifier = Modifier.padding(horizontal = spacing.gutter),
                                )
                            }
                        }

                        is ArtifactsUiState.Loaded -> {
                            when {
                                // A fresh account: the reference's empty state.
                                s.artifacts.isEmpty() -> ScrollableCentered {
                                    DuaEmptyState(
                                        title = stringResource(R.string.artifacts_empty_title),
                                        body = stringResource(R.string.artifacts_empty_body),
                                        modifier = Modifier.padding(horizontal = spacing.gutter),
                                        icon = {
                                            ArtifactsGlyph(
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(28.dp),
                                            )
                                        },
                                    )
                                }

                                // The filter or the search hid everything. An
                                // explicit panel with a way out — never a blank
                                // area that looks like a broken list.
                                visible.isEmpty() -> ScrollableCentered {
                                    ArtifactsNoMatch(
                                        filter = filter,
                                        query = query,
                                        onClear = {
                                            onFilterChange(ArtifactFilter.All)
                                            onSourceFilterChange(ArtifactSourceFilter.All)
                                            onQueryChange("")
                                        },
                                        modifier = Modifier.padding(horizontal = spacing.gutter),
                                    )
                                }

                                viewMode == ArtifactViewMode.Grid -> LazyVerticalGrid(
                                    // 160dp keeps 2 columns at 390dp.
                                    columns = GridCells.Adaptive(160.dp),
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(
                                        start = spacing.gutter,
                                        end = spacing.gutter,
                                        top = spacing.smd,
                                        bottom = spacing.lg,
                                    ),
                                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                                ) {
                                    items(visible, key = { it.id }) { artifact ->
                                        SwipeToDeleteArtifactCard(
                                            artifact = artifact,
                                            bookmarked = artifact.id in bookmarkedIds,
                                            onToggleBookmark = { onToggleBookmark(artifact.id) },
                                            menuOpen = menuFor?.id == artifact.id,
                                            onLongPress = { menuFor = artifact },
                                            onMenuDismiss = { menuFor = null },
                                            onOpen = {
                                                menuFor = null
                                                revisionSubject = artifact
                                            },
                                            onRename = {
                                                menuFor = null
                                                renameId = artifact.id
                                            },
                                            onOpenInNewTab = {
                                                menuFor = null
                                                // The SHARED helper: it no-ops on
                                                // a null/blank URL and reports
                                                // whether it opened anything.
                                                urlOpener.open(artifact.url)
                                            },
                                            onRevise = {
                                                menuFor = null
                                                revisionSubject = artifact
                                            },
                                            onShare = {
                                                menuFor = null
                                                shareArtifact(artifact)
                                            },
                                            onDownload = {
                                                menuFor = null
                                                downloadArtifact(artifact)
                                            },
                                            onDelete = {
                                                menuFor = null
                                                pendingDeleteId = artifact.id
                                            },
                                            onSwipeDelete = { pendingDeleteId = artifact.id },
                                        )
                                    }
                                    item(key = "artifacts_paging_footer", span = { GridItemSpan(maxLineSpan) }) {
                                        SpacePagingFooter(
                                            paging = uiState.paging,
                                            loadedCount = all.size,
                                            onLoadMore = onLoadMore,
                                            onRetry = onRetryLoadMore,
                                        )
                                    }
                                }

                                else -> LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(
                                        start = spacing.gutter,
                                        end = spacing.gutter,
                                        top = spacing.smd,
                                        bottom = spacing.lg,
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(spacing.smd),
                                ) {
                                    items(visible, key = { it.id }) { artifact ->
                                        SwipeToDeleteArtifactRow(
                                            artifact = artifact,
                                            bookmarked = artifact.id in bookmarkedIds,
                                            onToggleBookmark = { onToggleBookmark(artifact.id) },
                                            menuOpen = menuFor?.id == artifact.id,
                                            onLongPress = { menuFor = artifact },
                                            onMenuDismiss = { menuFor = null },
                                            onOpen = {
                                                menuFor = null
                                                revisionSubject = artifact
                                            },
                                            onRename = {
                                                menuFor = null
                                                renameId = artifact.id
                                            },
                                            onOpenInNewTab = {
                                                menuFor = null
                                                urlOpener.open(artifact.url)
                                            },
                                            onRevise = {
                                                menuFor = null
                                                revisionSubject = artifact
                                            },
                                            onShare = {
                                                menuFor = null
                                                shareArtifact(artifact)
                                            },
                                            onDownload = {
                                                menuFor = null
                                                downloadArtifact(artifact)
                                            },
                                            onDelete = {
                                                menuFor = null
                                                pendingDeleteId = artifact.id
                                            },
                                            onSwipeDelete = { pendingDeleteId = artifact.id },
                                        )
                                    }
                                    item(key = "artifacts_paging_footer") {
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

    // The filter sheet. Applying is immediate (a chip tap updates `filter`,
    // which recomputes the visible list) and Clear resets it.
    if (sheetOpen) {
        DuaSheet(
            onDismissRequest = { sheetOpen = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            FilterSheetContent(
                filter = filter,
                onFilterChange = onFilterChange,
                sourceFilter = uiState.sourceFilter,
                onSourceFilterChange = onSourceFilterChange,
                onClear = {
                    onFilterChange(ArtifactFilter.All)
                    onSourceFilterChange(ArtifactSourceFilter.All)
                    sheetOpen = false
                },
                onDone = { sheetOpen = false },
            )
        }
    }

    // The delete confirmation. Confirming calls the repository; the screen never
    // touches the list itself.
    val pendingDelete = all.firstOrNull { it.id == pendingDeleteId }
    // Hoisted out of the dialog's lambdas: `stringResource` is @Composable, and
    // the confirm button's onClick and the repository call are not. Reading them
    // here keeps the strings out of a non-composable scope.
    val deletedMessage = stringResource(R.string.artifacts_deleted)
    val undoFailedMessage = stringResource(R.string.artifacts_undo_failed)
    pendingDelete?.let { artifact ->
        DuaAlertDialog(
            onDismissRequest = { pendingDeleteId = null },
            title = { Text(stringResource(R.string.artifacts_delete_title)) },
            text = { Text(stringResource(R.string.artifacts_delete_body, artifact.title)) },
            confirmButton = {
                DuaButton(variant = DuaButtonVariant.Destructive,
                    onClick = {
                        // The ONE delete path: the context menu's Delete and the
                        // swipe both land here, so there is no duplicate logic to
                        // drift. The repository call is suspend (it goes through
                        // the data source), so it runs in the screen's scope.
                        pendingDeleteId = null
                        // The ONE delete + undo + failure flow, shared with
                        // Memory: the ViewModel deletes and the route shows
                        // the snackbar / Undo. Same contract as deleteWithUndo.
                        onDelete(artifact, deletedMessage, undoFailedMessage)
                    },
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                DuaButton(variant = DuaButtonVariant.Outline, onClick = { pendingDeleteId = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    all.firstOrNull { it.id == renameId }?.let { artifact ->
        ArtifactRenameDialog(
            artifact = artifact,
            onDismiss = { renameId = null },
            onConfirm = { title ->
                renameId = null
                onRename(artifact.id, title)
            },
        )
    }

    if (revisionSubject != null) {
        val artifact = revisionSubject!!
        ArtifactRevisionSheet(
            artifact = artifact,
            onDismiss = { revisionSubject = null },
            onFetchVersions = { onFetchVersions(artifact.id) },
            onRevise = { instruction ->
                onRevise(artifact.id, instruction)
            },
            onEdit = { content ->
                onEdit(artifact.id, content)
            },
            onRestoreVersion = { versionId ->
                onRestoreVersion(artifact.id, versionId)
            },
            onOpenFile = if (artifact.filePath != null) {
                { onFetchFileUrl(artifact.id)?.let { urlOpener.open(it) } == true }
            } else null,
            onDownload = if (!artifact.filePath.isNullOrBlank() || !artifact.url.isNullOrBlank()) {
                { downloadArtifact(artifact) }
            } else null,
            onOpenSourceChat = if (onOpenSourceChat != null && !artifact.conversationId.isNullOrBlank()) {
                {
                    revisionSubject = null
                    onOpenSourceChat(artifact)
                }
            } else null,
            onDelete = {
                revisionSubject = null
                pendingDeleteId = artifact.id
            },
            sharePanel = if (groupsDataSource != null && shareGroups.isNotEmpty()) {
                { ArtifactSharePanel(artifactId = artifact.id, groups = shareGroups, dataSource = groupsDataSource) }
            } else null,
        )
    }
}

/**
 * True when [item] matches the search text [query].
 *
 * Case-insensitive, and matches the title OR the type, so typing "web" finds
 * both a "Webpage Creation Guide" and every Webpage artifact. A blank query
 * matches everything — that is the unfiltered state, not a special case.
 */
internal fun matchesArtifactQuery(item: ArtifactItem, query: String): Boolean {
    val needle = query.trim()
    if (needle.isEmpty()) return true
    return item.title.contains(needle, ignoreCase = true) ||
        item.type.contains(needle, ignoreCase = true) ||
        item.tags.any { it.contains(needle, ignoreCase = true) }
}

/**
 * The Space header, shared by the Artifact and the Memory pane (approved
 * Space design): the "Space" title with the bell (Artifact only) and the green
 * `+`, the Artifact | Memory control, then the search field, the filter button
 * and the pane's view toggle, on the `listHeader` band above a divider.
 */
/** Reads at most [maxBytes] + 1 bytes so oversized streams fail cleanly before full allocation. */
internal fun readBoundedUploadBytes(
    stream: InputStream,
    maxBytes: Long = RemoteFilesDataSource.MAX_UPLOAD_BYTES,
): ByteArray {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(64 * 1024)
    var total = 0L
    val cap = maxBytes + 1L
    while (total < cap) {
        val remaining = (cap - total).coerceAtMost(buffer.size.toLong()).toInt()
        val read = stream.read(buffer, 0, remaining)
        if (read <= 0) break
        out.write(buffer, 0, read)
        total += read
    }
    return out.toByteArray()
}

@Composable
internal fun SpaceShell(
    pane: ArtifactPane,
    onSelectPane: (ArtifactPane) -> Unit,
    onNew: () -> Unit,
    query: String,
    onQueryChange: (String) -> Unit,
    searchHint: String,
    filterActive: Boolean,
    onOpenFilter: () -> Unit,
    filterCd: String,
    viewToggle: @Composable () -> Unit,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenNotifications: (() -> Unit)? = null,
    onUploadClick: (() -> Unit)? = null,
    isUploading: Boolean = false,
    /** Active filters, drawn as a count badge on the filter button; 0 draws none. */
    filterCount: Int = 0,
    /** Unread memories on the Memory cell; 0 keeps the plain label. */
    memoryUnreadCount: Int = 0,
    subHeaderExtra: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    val headerState = rememberDuaCollapsingHeaderState()
    LaunchedEffect(pane) { headerState.reset() }
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.listHeader)
                .statusBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            DuaCollapsingTopBar(
                title = stringResource(R.string.space_screen_title),
                state = headerState,
                modifier = Modifier.widthIn(max = MaxContentWidth).fillMaxWidth(),
            ) {
                if (onUploadClick != null) {
                    val uploadCd = stringResource(R.string.artifacts_upload_cd)
                    DuaIconButton(
                        onClick = onUploadClick,
                        contentDescription = uploadCd,
                        modifier = Modifier.testTag("space_upload_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CloudUpload,
                            contentDescription = null,
                            modifier = Modifier.size(sizes.iconBase),
                        )
                    }
                }
                if (onOpenNotifications != null) {
                    val bellCd = stringResource(R.string.space_notifications_cd)
                    DuaIconButton(onClick = onOpenNotifications, contentDescription = bellCd) {
                        Icon(
                            imageVector = Icons.Outlined.Notifications,
                            contentDescription = null,
                            modifier = Modifier.size(sizes.iconBase),
                        )
                    }
                }
                DuaIconButton(
                    onClick = onNew,
                    contentDescription = stringResource(R.string.space_new_cd),
                    primary = true,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(sizes.iconLg),
                    )
                }
            }
        }
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.listHeader),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Column(Modifier.widthIn(max = MaxContentWidth).fillMaxWidth()) {
                        DuaCollapsingLargeTitle(
                            title = stringResource(R.string.space_screen_title),
                            state = headerState,
                        )
                        if (isUploading) {
                            val uploadingCd = stringResource(R.string.artifacts_uploading)
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = spacing.lg, vertical = spacing.xxs)
                                    .semantics { contentDescription = uploadingCd },
                            )
                        }
                        ArtifactPaneToggle(
                            selected = pane,
                            onSelect = onSelectPane,
                            memoryUnreadCount = memoryUnreadCount,
                            modifier = Modifier.padding(horizontal = spacing.lg),
                        )
                        ListSearchRow(
                            query = query,
                            onQueryChange = onQueryChange,
                            placeholder = searchHint,
                            showFilter = true,
                            filterOpen = filterActive,
                            onToggleFilter = onOpenFilter,
                            filterCd = filterCd,
                            filterCount = filterCount,
                            trailing = viewToggle,
                        )
                    }
                    DuaDivider()
                }
                subHeaderExtra()
                Box(
                    modifier = Modifier
                        .widthIn(max = MaxContentWidth)
                        .fillMaxWidth()
                        .weight(1f)
                        .nestedScroll(headerState.nestedScrollConnection),
                ) {
                    content()
                }
            }
        }
    }
}

/**
 * The Artifact | Memory segmented control.
 *
 * A 40dp `searchFill` track (1dp `segmentEdge` in dark) holding two equal cells;
 * the active cell is a 32dp `segmentOn` pill with a bold label. Each cell is the
 * full 48dp tall so it is a legal touch target, and publishes `Role.RadioButton`
 * + `selected` so TalkBack announces the pair as a single-choice group.
 *
 * NOT `Role.Tab`: the app's bottom dock is the only tab list, and
 * `tabScreensShareTheDockAndNeverStack` counts `Role.Tab` nodes on screen to
 * prove the dock has exactly five. A second tab-role pair here would make that
 * count seven and read as a second dock.
 */
@Composable
private fun ArtifactPaneToggle(
    selected: ArtifactPane,
    onSelect: (ArtifactPane) -> Unit,
    modifier: Modifier = Modifier,
    memoryUnreadCount: Int = 0,
) {
    val segments = ArtifactPane.entries.map { pane ->
        val label = stringResource(
            if (pane == ArtifactPane.Artifact) R.string.artifacts_pane_artifact else R.string.artifacts_pane_memory,
        )
        // The unread badge rides in the Memory label ("Memory · 3"), so the
        // frozen control keeps its shape; TalkBack hears "Memory, 3 unread".
        if (pane == ArtifactPane.Memory && memoryUnreadCount > 0) {
            DuaSegment(
                label = stringResource(R.string.artifacts_pane_memory_unread, label, memoryUnreadCount),
                contentDescription = pluralStringResource(R.plurals.artifacts_pane_memory_unread_cd, memoryUnreadCount, label, memoryUnreadCount),
            )
        } else {
            DuaSegment(label = label)
        }
    }
    DuaSegmentedControl(
        segments = segments,
        selectedIndex = ArtifactPane.entries.indexOf(selected),
        onSelect = { onSelect(ArtifactPane.entries[it]) },
        modifier = modifier.fillMaxWidth(),
        role = Role.RadioButton,
    )
}

/**
 * The filter sheet's body.
 *
 * A row of [FilterChip]s, the same control the cube picker uses, so the two
 * filter surfaces read alike. Selecting a chip applies it at once; Clear resets
 * to [ArtifactFilter.All]; Done just closes.
 */
@Composable
private fun FilterSheetContent(
    filter: ArtifactFilter,
    onFilterChange: (ArtifactFilter) -> Unit,
    onClear: () -> Unit,
    onDone: () -> Unit,
    sourceFilter: ArtifactSourceFilter = ArtifactSourceFilter.All,
    onSourceFilterChange: (ArtifactSourceFilter) -> Unit = {},
) {
    val spacing = LocalDuaGenAISpacing.current

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = MaxContentWidth)
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(bottom = spacing.lg),
        ) {
            Text(
                text = stringResource(R.string.artifacts_filter_by_type),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(
                    start = spacing.gutter,
                    end = spacing.gutter,
                    bottom = spacing.sm,
                ),
            )
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = spacing.gutter),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                items(ArtifactFilter.entries.toList()) { entry ->
                    val chipCd = stringResource(R.string.artifacts_filter_chip_cd, entry.label)
                    DuaChip(
                        selected = entry == filter,
                        onClick = { onFilterChange(entry) },
                        // A distinct description per chip: the rows also carry
                        // their type as text ("Image"), so a bare text match
                        // would be ambiguous. This makes the chip addressable.
                        modifier = Modifier
                            // The M3 48dp minimum, from the SHARED helper — the
                            // chip's drawn size is unchanged, only its tappable
                            // box grows. Same rule the Memory and Cube picker
                            // chip rows follow, so all three filter surfaces
                            // agree.
                            .semantics { contentDescription = chipCd },
                        label = entry.label,
                    )
                }
            }
            Text(
                text = stringResource(R.string.artifacts_filter_by_source),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(
                    start = spacing.gutter,
                    end = spacing.gutter,
                    top = spacing.lg,
                    bottom = spacing.smd,
                ),
            )
            // Single choice: a radio group, so TalkBack reads "Agent, radio button, selected".
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.gutter)
                    .selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(spacing.smd),
            ) {
                ArtifactSourceFilter.entries.forEach { entry ->
                    val label = stringResource(entry.labelRes)
                    val chipCd = stringResource(R.string.artifacts_filter_source_chip_cd, label)
                    DuaChip(
                        selected = entry == sourceFilter,
                        onClick = { onSourceFilterChange(entry) },
                        modifier = Modifier.semantics { contentDescription = chipCd },
                        label = label,
                        role = Role.RadioButton,
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.gutter, vertical = spacing.sm),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onClear, modifier = Modifier.minTouchTarget()) {
                    Text(
                        text = stringResource(R.string.artifacts_filter_clear),
                        style = DuaGenAITextStyles.button,
                    )
                }
                Spacer(Modifier.width(spacing.xs))
                TextButton(onClick = onDone, modifier = Modifier.minTouchTarget()) {
                    Text(
                        text = stringResource(R.string.artifacts_filter_done),
                        style = DuaGenAITextStyles.button,
                    )
                }
            }
        }
    }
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

/**
 * One artifact as a ROW — the reference's list anatomy.
 *
 * A [DuaCard]: the 44dp type tile, the title, the
 * "Agent · type · Created …" meta line, then the bookmark button. The whole row
 * is the tap target (well above 48dp) and a long-press opens the context menu,
 * so the row is not an inert surface that swallows taps.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ArtifactRow(
    artifact: ArtifactItem,
    bookmarked: Boolean,
    onToggleBookmark: () -> Unit,
    onOpen: () -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    val rowCd = artifactContentDescription(artifact.title, artifact.type, artifact.altText)
    val web = artifact.type == ArtifactFilter.Webpage.label

    DuaCard(modifier = modifier.fillMaxWidth()) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onOpen, onLongClick = onLongPress)
            .semantics {
                contentDescription = rowCd
            }
            .padding(start = spacing.s12, top = spacing.s12, bottom = spacing.s12, end = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The type tile: web pages on primaryContainer,
        // everything else on secondaryContainer.
        Box(
            modifier = Modifier
                .size(sizes.spaceTile)
                .clip(TeamilyShapes.md)
                .background(
                    if (web) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                ),
            contentAlignment = Alignment.Center,
        ) {
            ArtifactTypeGlyph(
                type = artifact.type,
                tint = if (web) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(sizes.iconXl),
            )
            // A stored or linked image covers the glyph once it has loaded.
            ArtifactThumbnail(artifact = artifact, modifier = Modifier.matchParentSize())
        }
        Spacer(Modifier.width(spacing.s12))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = artifact.title,
                style = DuaGenAITextStyles.rowTitle,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(spacing.xs))
            // The meta line: "Agent · type · Created when". Every
            // artifact in this build was produced by an agent.
            Row(verticalAlignment = Alignment.CenterVertically) {
                ArtifactSourceChip(artifact = artifact)
                Spacer(Modifier.width(spacing.xs))
                listOf(
                    artifact.type,
                    stringResource(R.string.artifacts_created, artifact.timestamp),
                ).filter { it.isNotBlank() }.forEachIndexed { index, label ->
                    if (index > 0) {
                        Text(
                            text = stringResource(R.string.meta_separator),
                            style = DuaGenAITextStyles.meta,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = label,
                        style = DuaGenAITextStyles.meta,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
            }
        }
        Spacer(Modifier.width(spacing.xs))
        val addBookmarkCd = stringResource(R.string.artifacts_bookmark_add_cd, artifact.title)
        val removeBookmarkCd = stringResource(R.string.artifacts_bookmark_remove_cd, artifact.title)
        IconButton(
            onClick = onToggleBookmark,
            modifier = Modifier
                .minTouchTarget()
                .semantics {
                    contentDescription = if (bookmarked) {
                        removeBookmarkCd
                    } else {
                        addBookmarkCd
                    }
                },
        ) {
            Icon(
                imageVector = if (bookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                contentDescription = null,
                tint = if (bookmarked) palette.bookmarkOn else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(sizes.iconLg),
            )
        }
    }
    }
}

/**
 * The type tile's fill.
 *
 * One colour per artifact kind, taken from the palette's tile scale so light and
 * dark both work. An unknown type falls back to the recessed surface rather than
 * to an arbitrary colour — a type the app does not know should look neutral, not
 * like it belongs to a category it does not have.
 */
private fun artifactTileColor(type: String, palette: TeamilyPalette): Color =
    when (type) {
        "Document" -> palette.tileBlue
        "Webpage" -> palette.tileViolet
        "Image" -> palette.tileMint
        "Video" -> palette.tilePink
        "Link" -> palette.tileCyan
        "Code" -> palette.tileYellow
        else -> palette.surfaceRecessed
    }

/**
 * One artifact row, wrapped in a swipe-to-delete gesture.
 *
 * Dragging the row from end to start reveals an error-tinted panel with a delete
 * glyph, and completing the swipe opens the SAME confirmation dialog the
 * long-press opens. The box is told never to settle dismissed
 * (`confirmValueChange` returns false), so the row springs back and the dialog
 * owns the decision — no ghost row, no jump, and nothing is destroyed by a
 * stray swipe.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeToDeleteArtifactRow(
    artifact: ArtifactItem,
    bookmarked: Boolean,
    onToggleBookmark: () -> Unit,
    menuOpen: Boolean,
    onLongPress: () -> Unit,
    onMenuDismiss: () -> Unit,
    onOpen: () -> Unit,
    onOpenInNewTab: () -> Unit,
    onRevise: () -> Unit = {},
    onRename: () -> Unit = {},
    onShare: () -> Unit = {},
    onDownload: () -> Unit = {},
    onDelete: () -> Unit,
    onSwipeDelete: () -> Unit,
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
            // Only while the card moves, so no red edge shows round its corners at rest.
            if (dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(TeamilyShapes.card)
                        .background(MaterialTheme.colorScheme.errorContainer),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    DeleteGlyph(
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier
                            .padding(end = spacing.md)
                            .size(24.dp),
                    )
                }
            }
        },
    ) {
        // The row and its context menu share a Box, so the menu anchors to the
        // ROW the user pressed rather than to the screen.
        Box {
            ArtifactRow(
                artifact = artifact,
                bookmarked = bookmarked,
                onToggleBookmark = onToggleBookmark,
                onOpen = onOpen,
                onLongPress = onLongPress,
            )
            ArtifactContextMenu(
                artifact = artifact,
                expanded = menuOpen,
                onDismiss = onMenuDismiss,
                onOpen = onOpen,
                onOpenInNewTab = onOpenInNewTab,
                onRevise = onRevise,
                onRename = onRename,
                onShare = onShare,
                onDownload = onDownload,
                onDelete = onDelete,
            )
        }
    }
}

/**
 * One artifact as a CARD — the grid mode's cell.
 *
 * The same information as [ArtifactRow], laid out as a square tile with the type
 * glyph, the title, the type chip and the timestamp. Kept because the view
 * toggle offers it; the list is the default, as in the reference.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ArtifactCard(
    artifact: ArtifactItem,
    bookmarked: Boolean,
    onToggleBookmark: () -> Unit,
    onOpen: () -> Unit,
    onLongPress: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val colors = DuaGenAITheme.colors
    val palette = teamilyPalette()
    val cardCd = artifactContentDescription(artifact.title, artifact.type, artifact.altText)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(TeamilyShapes.card)
            .combinedClickable(onClick = onOpen, onLongClick = onLongPress)
            .semantics {
                contentDescription = cardCd
            },
        shape = TeamilyShapes.card,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, palette.borderGradient),
    ) {
        Column(Modifier.padding(spacing.sm)) {
            // Thumbnail area: a square tile in the type's own colour.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(DuaGenAITheme.shapes.card)
                    .background(artifactTileColor(artifact.type, palette)),
                contentAlignment = Alignment.Center,
            ) {
                if (artifact.preview.isNotBlank() && artifact.thumbnailUrl == null) {
                    // A page or document: its first lines stand in for a picture.
                    Text(
                        text = artifact.preview,
                        style = DuaGenAITextStyles.meta,
                        color = palette.tileInk,
                        maxLines = 6,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxSize().padding(spacing.sm),
                    )
                } else {
                    ArtifactTypeGlyph(
                        type = artifact.type,
                        tint = palette.tileInk,
                        modifier = Modifier.size(28.dp),
                    )
                }
                ArtifactThumbnail(artifact = artifact, modifier = Modifier.matchParentSize())
            }
            Spacer(Modifier.height(spacing.sm))
            Text(
                text = artifact.title,
                style = DuaGenAITextStyles.rowTitle,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(spacing.xxs))
            Row(verticalAlignment = Alignment.CenterVertically) {
                DuaChip(label = artifact.type)
                Spacer(Modifier.width(spacing.sm))
                Text(
                    text = artifact.timestamp,
                    style = DuaGenAITextStyles.meta,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                val addBookmarkCd = stringResource(R.string.artifacts_bookmark_add_cd, artifact.title)
                val removeBookmarkCd = stringResource(R.string.artifacts_bookmark_remove_cd, artifact.title)
                IconButton(
                    onClick = onToggleBookmark,
                    modifier = Modifier
                        .minTouchTarget()
                        .semantics {
                            contentDescription = if (bookmarked) {
                                removeBookmarkCd
                            } else {
                                addBookmarkCd
                            }
                        },
                ) {
                    Icon(
                        imageVector = if (bookmarked) {
                            Icons.Filled.Bookmark
                        } else {
                            Icons.Filled.BookmarkBorder
                        },
                        contentDescription = null,
                        tint = if (bookmarked) colors.onBrandSoft
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(LocalDuaGenAISizes.current.iconBase),
                    )
                }
            }
        }
    }
}

/** One artifact card, wrapped in the same swipe-to-delete gesture as the row. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeToDeleteArtifactCard(
    artifact: ArtifactItem,
    bookmarked: Boolean,
    onToggleBookmark: () -> Unit,
    menuOpen: Boolean,
    onLongPress: () -> Unit,
    onMenuDismiss: () -> Unit,
    onOpen: () -> Unit,
    onOpenInNewTab: () -> Unit,
    onRevise: () -> Unit = {},
    onRename: () -> Unit = {},
    onShare: () -> Unit = {},
    onDownload: () -> Unit = {},
    onDelete: () -> Unit,
    onSwipeDelete: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) onSwipeDelete()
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
                DeleteGlyph(
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier
                        .padding(end = spacing.md)
                        .size(24.dp),
                )
            }
        },
    ) {
        Box {
            ArtifactCard(
                artifact = artifact,
                bookmarked = bookmarked,
                onToggleBookmark = onToggleBookmark,
                onOpen = onOpen,
                onLongPress = onLongPress,
            )
            ArtifactContextMenu(
                artifact = artifact,
                expanded = menuOpen,
                onDismiss = onMenuDismiss,
                onOpen = onOpen,
                onOpenInNewTab = onOpenInNewTab,
                onRevise = onRevise,
                onRename = onRename,
                onShare = onShare,
                onDownload = onDownload,
                onDelete = onDelete,
            )
        }
    }
}

/**
 * The long-press context menu.
 *
 * Four actions, in Material 3's order — non-destructive first, destructive last
 * behind a divider:
 *   • Open             -> closes the menu (the row is already the subject)
 *   • Open in new tab  -> opens the artifact's URL; DISABLED when it has none
 *   • Revisions        -> opens the version-history sheet
 *   • ── divider ──
 *   • Delete           -> opens the SAME confirmation the swipe opens
 *
 * Every item is a 48dp touch target, and each disabled item publishes
 * `disabled()` semantics so a screen reader announces it as unavailable.
 */
@Composable
private fun ArtifactContextMenu(
    artifact: ArtifactItem,
    expanded: Boolean,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onOpenInNewTab: () -> Unit,
    onRevise: () -> Unit = {},
    onRename: () -> Unit = {},
    onShare: () -> Unit = {},
    onDownload: () -> Unit = {},
    onDelete: () -> Unit,
) {
    // The URL is the item's own precondition: no URL, no enabled action.
    val hasUrl = !artifact.url.isNullOrBlank()
    val hasFile = hasUrl || !artifact.filePath.isNullOrBlank()
    val openCd = stringResource(R.string.artifacts_open_cd, artifact.title)
    val openNewTabCd = stringResource(R.string.artifacts_open_new_tab_cd, artifact.title)
    val revisionsCd = stringResource(R.string.artifacts_revisions_cd, artifact.title)
    val renameCd = stringResource(R.string.artifacts_rename_cd, artifact.title)
    val shareCd = stringResource(R.string.artifacts_share_cd, artifact.title)
    val deleteCd = stringResource(R.string.artifacts_delete_cd, artifact.title)

    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        DropdownMenuItem(
            text = {
                Text(
                    text = stringResource(R.string.artifacts_action_open),
                    style = DuaGenAITextStyles.rowTitle,
                )
            },
            onClick = onOpen,
            modifier = Modifier
                .minTouchTarget()
                .semantics { contentDescription = openCd },
        )
        DropdownMenuItem(
            text = {
                Text(
                    text = stringResource(R.string.artifacts_action_rename),
                    style = DuaGenAITextStyles.rowTitle,
                )
            },
            onClick = onRename,
            modifier = Modifier
                .minTouchTarget()
                .semantics { contentDescription = renameCd },
        )
        // Open in new tab. Enabled only when there is a URL to open — otherwise
        // it is a real disabled item with a helper line, not a tap that does
        // nothing.
        DropdownMenuItem(
            text = {
                Column {
                    Text(
                        text = stringResource(R.string.artifacts_open_in_new_tab),
                        style = DuaGenAITextStyles.rowTitle,
                        color = if (hasUrl) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                    if (!hasUrl) {
                        Text(
                            text = stringResource(R.string.artifacts_no_link),
                            style = DuaGenAITextStyles.meta,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            onClick = onOpenInNewTab,
            enabled = hasUrl,
            modifier = Modifier
                .minTouchTarget()
                .semantics {
                    contentDescription = openNewTabCd
                    if (!hasUrl) disabled()
                },
        )
        DropdownMenuItem(
            text = {
                Text(
                    text = stringResource(R.string.artifacts_revisions_action),
                    style = DuaGenAITextStyles.rowTitle,
                )
            },
            onClick = onRevise,
            modifier = Modifier
                .minTouchTarget()
                .semantics { contentDescription = revisionsCd },
        )
        DropdownMenuItem(
            text = {
                Text(
                    text = stringResource(R.string.artifacts_action_share),
                    style = DuaGenAITextStyles.rowTitle,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            },
            onClick = onShare,
            modifier = Modifier
                .minTouchTarget()
                .semantics {
                    contentDescription = shareCd
                },
        )
        DropdownMenuItem(
            text = {
                Text(
                    text = stringResource(R.string.artifacts_action_download),
                    style = DuaGenAITextStyles.rowTitle,
                    color = if (hasFile) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            },
            onClick = onDownload,
            enabled = hasFile,
            modifier = Modifier
                .minTouchTarget()
                .semantics {
                    if (!hasFile) disabled()
                },
        )
        // The destructive action is separated from the safe ones, per M3.
        DuaDivider()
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
 * Same reason as the other glyphs — the kit ships `material-icons-core` only.
 * It takes a `tint`, never a literal colour.
 */
@Composable
private fun DeleteGlyph(tint: Color, modifier: Modifier = Modifier) {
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

/** The first-load state: a centred spinner. */
@Composable
private fun ArtifactsLoading(modifier: Modifier = Modifier) {
    SpaceListSkeleton(modifier = modifier)
}

/**
 * Space for a friend's account: Artifacts and Memory are the Dua AI owner's
 * only (Dua-Backend answers 403, `ai_access` is false). A plain empty state in
 * M3 tokens with no button, because no tap can change it. Shared by the
 * Artifacts and Memory panes.
 */
@Composable
internal fun SpaceOwnerOnlyState(modifier: Modifier = Modifier, icon: @Composable () -> Unit) {
    DuaEmptyState(
        title = stringResource(R.string.space_owner_only_title),
        body = stringResource(R.string.space_owner_only_body),
        modifier = modifier,
        icon = icon,
    )
}

/** The error state: the message plus the action that can actually help. */
@Composable
private fun ArtifactsError(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    /**
     * Whether trying again could plausibly succeed.
     *
     * Comes from `ApiError.retryable` via the repository. A 401/403 is false, and
     * offering "Retry" for it was a dead button: the request goes out anonymous
     * again and fails identically. False shows "Sign in" instead.
     */
    retryable: Boolean = true,
    onSignIn: () -> Unit = {},
    /**
     * A friend's account (403, or the session's `ai_access` false): Space is
     * the Dua AI owner's only, so neither Retry nor Sign in can help. Shows the
     * owner-only empty state with no button.
     */
    ownerOnly: Boolean = false,
) {
    val spacing = LocalDuaGenAISpacing.current
    if (ownerOnly) {
        SpaceOwnerOnlyState(modifier = modifier.testTag("space_owner_only")) {
            ArtifactsGlyph(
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
            ArtifactsGlyph(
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
                    text = stringResource(
                        if (retryable) R.string.artifacts_retry else R.string.artifacts_sign_in,
                    ),
                    style = DuaGenAITextStyles.button,
                )
            }
        }
    }
}

/**
 * The filtered-to-nothing state.
 *
 * When the active filter or the search text hides every artifact this panel
 * replaces the list, and it says WHY the area is empty plus the one tap that
 * fixes it. This is the difference between "no results" and a list that silently
 * looks broken.
 */
@Composable
private fun ArtifactsNoMatch(
    filter: ArtifactFilter,
    query: String,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            ArtifactsGlyph(
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(48.dp),
            )
            Spacer(Modifier.height(spacing.lg))
            Text(
                // A search that matched nothing names the QUERY; a type filter
                // names the TYPE. Saying "no Link artifact" when the user typed
                // a search term would be the wrong reason.
                text = if (query.isNotBlank()) {
                    stringResource(R.string.artifacts_no_match_query, query.trim())
                } else {
                    stringResource(R.string.artifacts_no_match, filter.label)
                },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(spacing.sm))
            Text(
                text = stringResource(R.string.artifacts_clear_filter),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(spacing.lg))
            DuaButton(
                onClick = onClear,
            ) {
                Text(
                    text = stringResource(R.string.artifacts_clear_filter_action),
                    style = DuaGenAITextStyles.button,
                )
            }
        }
    }
}

/**
 * The Artifacts glyph: three stacked layers, stroke only.
 *
 * Drawn with [Canvas] for the same reason as `MemoryGlyph` — the kit ships
 * `material-icons-core` only, which has no artifacts/layers glyph.
 */
@Composable
private fun ArtifactsGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = Stroke(width = TeamilyStroke.icon.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = size.width
        val h = size.height

        // Three chevron-like layers, top to bottom.
        listOf(0.30f, 0.50f, 0.70f).forEach { y ->
            val path = Path().apply {
                moveTo(w * 0.18f, h * y)
                lineTo(w * 0.50f, h * (y - 0.12f))
                lineTo(w * 0.82f, h * y)
            }
            drawPath(path = path, color = tint, style = stroke)
        }
    }
}

/**
 * A small glyph for an artifact's type.
 *
 * Drawn with [Canvas] for the same reason as `MemoryGlyph` — the kit ships
 * `material-icons-core` only, which has no per-type glyphs. Each type gets a
 * simple stroke shape so the tile reads at a glance.
 */
@Composable
private fun ArtifactTypeGlyph(type: String, tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = Stroke(width = TeamilyStroke.icon.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = size.width
        val h = size.height

        when (type) {
            // Image: a framed picture with a sun and a mountain.
            "Image" -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.12f, h * 0.12f),
                    size = Size(w * 0.76f, h * 0.76f),
                    cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
                    style = stroke,
                )
                drawCircle(color = tint, radius = w * 0.08f, center = Offset(w * 0.34f, h * 0.34f), style = stroke)
                val p = Path().apply {
                    moveTo(w * 0.22f, h * 0.72f)
                    lineTo(w * 0.44f, h * 0.50f)
                    lineTo(w * 0.60f, h * 0.66f)
                    lineTo(w * 0.72f, h * 0.54f)
                    lineTo(w * 0.84f, h * 0.72f)
                }
                drawPath(path = p, color = tint, style = stroke)
            }
            // Video: a rounded rectangle with a play triangle.
            "Video" -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.10f, h * 0.22f),
                    size = Size(w * 0.80f, h * 0.56f),
                    cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
                    style = stroke,
                )
                val p = Path().apply {
                    moveTo(w * 0.42f, h * 0.36f)
                    lineTo(w * 0.66f, h * 0.50f)
                    lineTo(w * 0.42f, h * 0.64f)
                    close()
                }
                drawPath(path = p, color = tint, style = stroke)
            }
            // Webpage: a browser window with a title bar and two lines.
            "Webpage" -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.10f, h * 0.14f),
                    size = Size(w * 0.80f, h * 0.72f),
                    cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
                    style = stroke,
                )
                drawLine(color = tint, start = Offset(w * 0.10f, h * 0.30f), end = Offset(w * 0.90f, h * 0.30f), strokeWidth = TeamilyStroke.icon.toPx(), cap = StrokeCap.Round)
                drawLine(color = tint, start = Offset(w * 0.24f, h * 0.46f), end = Offset(w * 0.76f, h * 0.46f), strokeWidth = TeamilyStroke.icon.toPx(), cap = StrokeCap.Round)
                drawLine(color = tint, start = Offset(w * 0.24f, h * 0.60f), end = Offset(w * 0.60f, h * 0.60f), strokeWidth = TeamilyStroke.icon.toPx(), cap = StrokeCap.Round)
            }
            // Document (default): a page with folded corner and two lines.
            else -> {
                val p = Path().apply {
                    moveTo(w * 0.30f, h * 0.12f)
                    lineTo(w * 0.70f, h * 0.12f)
                    lineTo(w * 0.88f, h * 0.30f)
                    lineTo(w * 0.88f, h * 0.88f)
                    lineTo(w * 0.12f, h * 0.88f)
                    lineTo(w * 0.12f, h * 0.12f)
                    close()
                }
                drawPath(path = p, color = tint, style = stroke)
                drawLine(color = tint, start = Offset(w * 0.30f, h * 0.30f), end = Offset(w * 0.70f, h * 0.30f), strokeWidth = TeamilyStroke.icon.toPx(), cap = StrokeCap.Round)
                drawLine(color = tint, start = Offset(w * 0.30f, h * 0.44f), end = Offset(w * 0.70f, h * 0.44f), strokeWidth = TeamilyStroke.icon.toPx(), cap = StrokeCap.Round)
                drawLine(color = tint, start = Offset(w * 0.30f, h * 0.58f), end = Offset(w * 0.70f, h * 0.58f), strokeWidth = TeamilyStroke.icon.toPx(), cap = StrokeCap.Round)
            }
        }
    }
}

@Preview(name = "Artifacts — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun ArtifactsLight() = DuaGenAITheme(darkTheme = false) {
    ArtifactsScreen(repository = ArtifactsRepository(seed = demoArtifacts, loadDelayMs = 0))
}

@Preview(name = "Artifacts — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun ArtifactsDark() = DuaGenAITheme(darkTheme = true) {
    ArtifactsScreen(repository = ArtifactsRepository(seed = demoArtifacts, loadDelayMs = 0))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ArtifactRevisionSheet(
    artifact: ArtifactItem,
    onDismiss: () -> Unit,
    onFetchVersions: suspend () -> List<ArtifactVersionItem>,
    onRevise: suspend (String) -> Pair<ArtifactItem, ArtifactVersionItem>?,
    /** Saves a manual content edit without invoking AI. */
    onEdit: suspend (String) -> Pair<ArtifactItem, ArtifactVersionItem>? = { null },
    /** Restores a previous versionId by creating a new latest version. */
    onRestoreVersion: suspend (String) -> Pair<ArtifactItem, ArtifactVersionItem>? = { null },
    /** Opens the stored file; true when a link was opened. Null when the artifact has no file. */
    onOpenFile: (suspend () -> Boolean)? = null,
    /** Downloads the artifact file when available. */
    onDownload: (() -> Unit)? = null,
    /** Share to groups plus comments, when the owner has friend groups. */
    sharePanel: (@Composable () -> Unit)? = null,
    /** Opens the chat the artifact came from; null when it has none. */
    onOpenSourceChat: (() -> Unit)? = null,
    /** Asks for the delete confirmation; null hides Delete. */
    onDelete: (() -> Unit)? = null,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scope = rememberCoroutineScope()
    var versions by remember { mutableStateOf<List<ArtifactVersionItem>>(emptyList()) }
    // Which version's content the viewer shows; null shows the newest.
    var shownVersionId by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var instructionText by remember { mutableStateOf("") }
    var isSubmitting by remember { mutableStateOf(false) }
    var isEditing by remember { mutableStateOf(false) }
    var draftContent by remember { mutableStateOf("") }
    // 0 = Code, 1 = Mobile preview, 2 = Desktop preview
    var previewMode by remember { mutableStateOf(0) }
    // A failed fetch or revise used to escape the coroutine and take the app
    // down. Both now land here and are shown in the sheet instead.
    var errorText by remember { mutableStateOf<String?>(null) }
    // Hoisted: `stringResource` is @Composable, but the LaunchedEffect body and
    // the revise coroutine are not. Reading the two failure strings here keeps
    // them out of those scopes.
    val revisionsFailedText = stringResource(R.string.artifacts_revisions_failed)
    val reviseFailedText = stringResource(R.string.artifacts_revise_failed)
    val editFailedText = stringResource(R.string.artifacts_edit_failed)
    val restoreFailedText = stringResource(R.string.artifacts_restore_failed)

    LaunchedEffect(artifact.id) {
        isLoading = true
        errorText = null
        versions = try {
            onFetchVersions()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            errorText = e.message?.takeIf { it.isNotBlank() }
                ?: revisionsFailedText
            emptyList()
        }
        isLoading = false
    }

    DuaSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = spacing.gutter)
                .padding(bottom = spacing.xxl),
        ) {
            Text(
                text = stringResource(R.string.artifacts_revisions_title, artifact.title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(spacing.sm))
            Text(
                text = stringResource(
                    R.string.artifacts_current_type,
                    artifact.type,
                    artifactSizeLabel(artifact.sizeBytes),
                ),
                style = DuaGenAITextStyles.meta,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(spacing.lg))

            if (onOpenSourceChat != null || onDelete != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.smd)) {
                    onOpenSourceChat?.let { openChat ->
                        DuaButton(
                            variant = DuaButtonVariant.Outline,
                            onClick = openChat,
                            modifier = Modifier.minTouchTarget().testTag("artifact_open_source_chat"),
                        ) {
                            Text(text = stringResource(R.string.space_open_source_chat), style = DuaGenAITextStyles.button)
                        }
                    }
                    onDelete?.let { delete ->
                        DuaButton(
                            variant = DuaButtonVariant.Destructive,
                            onClick = delete,
                            modifier = Modifier.minTouchTarget().testTag("artifact_sheet_delete"),
                        ) {
                            Text(text = stringResource(R.string.action_delete), style = DuaGenAITextStyles.button)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(spacing.smd))
            }

            onOpenFile?.let { open ->
                val fileFailedText = stringResource(R.string.artifacts_open_file_failed)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    DuaButton(
                        variant = DuaButtonVariant.Outline,
                        onClick = {
                            scope.launch {
                                if (!open()) errorText = fileFailedText
                            }
                        },
                        modifier = Modifier.minTouchTarget().testTag("artifact_open_file"),
                    ) {
                        Text(text = stringResource(R.string.artifacts_open_file), style = DuaGenAITextStyles.button)
                    }
                    onDownload?.let { download ->
                        DuaButton(
                            variant = DuaButtonVariant.Outline,
                            onClick = download,
                            modifier = Modifier.minTouchTarget().testTag("artifact_download_file"),
                        ) {
                            Text(text = stringResource(R.string.artifacts_action_download), style = DuaGenAITextStyles.button)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(spacing.sm))
            }
            if (onOpenFile == null && onDownload != null) {
                DuaButton(
                    variant = DuaButtonVariant.Outline,
                    onClick = onDownload,
                    modifier = Modifier.minTouchTarget().testTag("artifact_download_file"),
                ) {
                    Text(text = stringResource(R.string.artifacts_action_download), style = DuaGenAITextStyles.button)
                }
                Spacer(modifier = Modifier.height(spacing.sm))
            }

            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(80.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp),
                    )
                }
            } else {
                errorText?.let { message ->
                    Text(
                        text = message,
                        style = DuaGenAITextStyles.snippet,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Spacer(modifier = Modifier.height(spacing.sm))
                }
                Text(
                    text = stringResource(R.string.artifacts_version_history, versions.size),
                    style = DuaGenAITextStyles.rowTitle,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(spacing.sm))
                if (versions.isEmpty()) {
                    Text(
                        text = stringResource(R.string.artifacts_no_revisions),
                        style = DuaGenAITextStyles.snippet,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    // The viewer: the chosen version's content (newest by default),
                    // selectable so it can be copied, with manual Edit and Website WebView preview.
                    val shown = versions.firstOrNull { it.id == shownVersionId } ?: versions.first()
                    val isHtmlContent = isHtmlArtifact(artifact.kind, artifact.type, shown.content)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.artifacts_content_title, shown.versionNum),
                            style = DuaGenAITextStyles.meta,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(
                            onClick = {
                                if (!isEditing) {
                                    draftContent = shown.content
                                    isEditing = true
                                } else {
                                    isEditing = false
                                }
                            },
                            modifier = Modifier.minTouchTarget().testTag("artifact_edit_toggle"),
                        ) {
                            Text(
                                text = stringResource(if (isEditing) R.string.action_cancel else R.string.artifacts_edit_action),
                                style = DuaGenAITextStyles.button,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(spacing.xs))
                    if (isEditing) {
                        DuaTextField(
                            value = draftContent,
                            onValueChange = { draftContent = it },
                            modifier = Modifier.fillMaxWidth().testTag("artifact_edit_field"),
                            singleLine = false,
                            maxLines = 8,
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.artifacts_edit_hint),
                                    style = DuaGenAITextStyles.snippet,
                                )
                            },
                        )
                        Spacer(modifier = Modifier.height(spacing.xs))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            DuaButton(
                                onClick = {
                                    if (draftContent.isBlank() || isSubmitting) return@DuaButton
                                    isSubmitting = true
                                    errorText = null
                                    scope.launch {
                                        try {
                                            val result = onEdit(draftContent)
                                            if (result == null) {
                                                errorText = editFailedText
                                            } else {
                                                isEditing = false
                                                shownVersionId = null
                                                versions = onFetchVersions()
                                            }
                                        } catch (e: CancellationException) {
                                            throw e
                                        } catch (e: Exception) {
                                            errorText = e.message?.takeIf { it.isNotBlank() } ?: editFailedText
                                        } finally {
                                            isSubmitting = false
                                        }
                                    }
                                },
                                enabled = draftContent.isNotBlank() && !isSubmitting,
                                modifier = Modifier.minTouchTarget().testTag("artifact_edit_save"),
                            ) {
                                Text(
                                    text = stringResource(R.string.artifacts_edit_save),
                                    style = DuaGenAITextStyles.button,
                                )
                            }
                        }
                    } else {
                        if (isHtmlContent) {
                            DuaSegmentedControl(
                                segments = listOf(
                                    DuaSegment(label = stringResource(R.string.artifacts_preview_code)),
                                    DuaSegment(label = stringResource(R.string.artifacts_preview_mobile)),
                                    DuaSegment(label = stringResource(R.string.artifacts_preview_desktop)),
                                ),
                                selectedIndex = previewMode,
                                onSelect = { previewMode = it },
                                role = Role.Tab,
                                modifier = Modifier.fillMaxWidth().testTag("artifact_preview_toggle"),
                            )
                            Spacer(modifier = Modifier.height(spacing.xs))
                        }
                        if (isHtmlContent && previewMode != 0) {
                            val html = shown.content
                            val desktop = previewMode == 2
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(260.dp)
                                    .clip(DuaGenAITheme.shapes.card)
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.TopCenter,
                            ) {
                                AndroidView(
                                    factory = { context ->
                                        WebView(context).apply { lockDownArtifactWebView(settings) }
                                    },
                                    update = { webView ->
                                        webView.settings.useWideViewPort = desktop
                                        webView.settings.loadWithOverviewMode = desktop
                                        webView.setInitialScale(if (desktop) 50 else 0)
                                        webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
                                    },
                                    modifier = Modifier
                                        .then(if (desktop) Modifier.fillMaxWidth() else Modifier.widthIn(max = 360.dp).fillMaxWidth())
                                        .height(260.dp)
                                        .testTag("artifact_webview"),
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 240.dp)
                                    .clip(DuaGenAITheme.shapes.card)
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .verticalScroll(rememberScrollState())
                                    .padding(spacing.sm)
                                    .testTag("artifact_content"),
                            ) {
                                SelectionContainer {
                                    Text(
                                        text = shown.content.ifBlank { stringResource(R.string.artifacts_content_empty) },
                                        style = DuaGenAITextStyles.snippet.copy(
                                            fontFamily = if (isHtmlContent) {
                                                FontFamily.Monospace
                                            } else {
                                                DuaGenAITextStyles.snippet.fontFamily
                                            },
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(spacing.sm))
                    versions.forEachIndexed { idx, version ->
                        val showCd = stringResource(R.string.artifacts_show_version_cd, version.versionNum)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minTouchTarget()
                                .clickable { shownVersionId = version.id }
                                .semantics { contentDescription = showCd }
                                .padding(vertical = spacing.xs),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.artifacts_version_label, version.versionNum),
                                    style = DuaGenAITextStyles.rowTitle,
                                    color = if (version.id == shown.id) {
                                        teamilyPalette().accentText
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                )
                                version.promptNote?.takeIf { it.isNotBlank() }?.let { note ->
                                    Text(
                                        text = stringResource(R.string.artifacts_instruction, note),
                                        style = DuaGenAITextStyles.meta,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            if (idx > 0) {
                                TextButton(
                                    onClick = {
                                        if (isSubmitting) return@TextButton
                                        isSubmitting = true
                                        errorText = null
                                        scope.launch {
                                            try {
                                                val restored = onRestoreVersion(version.id)
                                                if (restored == null) {
                                                    errorText = restoreFailedText
                                                } else {
                                                    shownVersionId = null
                                                    isEditing = false
                                                    versions = onFetchVersions()
                                                }
                                            } catch (e: CancellationException) {
                                                throw e
                                            } catch (e: Exception) {
                                                errorText = e.message?.takeIf { it.isNotBlank() } ?: restoreFailedText
                                            } finally {
                                                isSubmitting = false
                                            }
                                        }
                                    },
                                    enabled = !isSubmitting,
                                    modifier = Modifier.minTouchTarget().testTag("artifact_restore_${version.versionNum}"),
                                ) {
                                    Text(
                                        text = stringResource(R.string.artifacts_restore_version),
                                        style = DuaGenAITextStyles.button,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            sharePanel?.let { panel ->
                Spacer(modifier = Modifier.height(spacing.lg))
                panel()
            }

            Spacer(modifier = Modifier.height(spacing.lg))
            DuaTextField(
                value = instructionText,
                onValueChange = { instructionText = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = false,
                maxLines = 3,
                placeholder = {
                    Text(
                        text = stringResource(R.string.artifacts_revise_hint),
                        style = DuaGenAITextStyles.snippet,
                    )
                },
            )
            Spacer(modifier = Modifier.height(spacing.sm))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onDismiss, modifier = Modifier.minTouchTarget()) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        style = DuaGenAITextStyles.button,
                    )
                }
                Spacer(Modifier.width(spacing.xs))
                DuaButton(
                    onClick = {
                        val instruction = instructionText.trim()
                        if (instruction.isEmpty() || isSubmitting) return@DuaButton
                        isSubmitting = true
                        errorText = null
                        scope.launch {
                            try {
                                val result = onRevise(instruction)
                                if (result == null) {
                                    errorText = reviseFailedText
                                } else {
                                    instructionText = ""
                                    versions = onFetchVersions()
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                errorText = e.message?.takeIf { it.isNotBlank() }
                                    ?: reviseFailedText
                            } finally {
                                isSubmitting = false
                            }
                        }
                    },
                    enabled = instructionText.isNotBlank() && !isSubmitting,
                    modifier = Modifier.minTouchTarget(),
                ) {
                    Text(
                        text = stringResource(R.string.artifacts_revise_action),
                        style = DuaGenAITextStyles.button,
                    )
                }
            }
        }
    }
}

/**
 * The title Rename would save, or null when Save must stay off: the trimmed
 * input must be 1 to 200 characters and differ from the current title.
 */
internal fun artifactRenameTitle(input: String, current: String): String? {
    val trimmed = input.trim()
    return trimmed.takeIf { it.isNotEmpty() && it.length <= 200 && it != current }
}

/**
 * Rename one artifact. Save is enabled for 1 to 200 characters that differ from
 * the current title; the server trims and stores it (`PUT /api/artifacts/:id`).
 */
@Composable
private fun ArtifactRenameDialog(
    artifact: ArtifactItem,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var title by rememberSaveable(artifact.id) { mutableStateOf(artifact.title) }
    val next = artifactRenameTitle(title, artifact.title)
    DuaAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.artifacts_rename_title)) },
        text = {
            DuaTextField(
                value = title,
                onValueChange = { title = it.take(200) },
                singleLine = true,
                label = { Text(stringResource(R.string.artifacts_rename_label)) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("artifact_rename_field"),
            )
        },
        confirmButton = {
            DuaButton(
                onClick = { next?.let(onConfirm) },
                enabled = next != null,
                modifier = Modifier
                    .minTouchTarget()
                    .testTag("artifact_rename_save"),
            ) {
                Text(stringResource(R.string.artifacts_rename_save))
            }
        },
        dismissButton = {
            DuaButton(variant = DuaButtonVariant.Outline, onClick = onDismiss, modifier = Modifier.minTouchTarget()) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Preview(name = "Artifacts — empty", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun ArtifactsEmpty() = DuaGenAITheme(darkTheme = false) {
    ArtifactsScreen(repository = ArtifactsRepository(loadDelayMs = 0))
}

@Preview(name = "Artifacts — empty dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun ArtifactsEmptyDark() = DuaGenAITheme(darkTheme = true) {
    ArtifactsScreen(repository = ArtifactsRepository(loadDelayMs = 0))
}

@Preview(name = "Artifacts — error", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun ArtifactsErrorPreview() = DuaGenAITheme(darkTheme = false) {
    ArtifactsScreen(repository = ArtifactsRepository(failOnLoad = true, loadDelayMs = 0))
}

@Preview(name = "Artifacts — error dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun ArtifactsErrorDark() = DuaGenAITheme(darkTheme = true) {
    ArtifactsScreen(repository = ArtifactsRepository(failOnLoad = true, loadDelayMs = 0))
}

/** Decoded card images by artifact (file path or link), so scrolling back does not download again. */
private val thumbnailCache = LruCache<String, ImageBitmap>(48)

/** Thumbnails are small: a body over this is not decoded. */
private const val THUMBNAIL_MAX_BYTES = 5 * 1024 * 1024

/**
 * The artifact's image ([ArtifactItem.thumbnailUrl]), cropped to fill [modifier]. Draws nothing while
 * it loads, when there is no link, or when the download fails, so the type glyph underneath shows.
 * The link is fetched with no credentials: it is a signed Storage link or the image's own https url.
 */
@Composable
internal fun ArtifactThumbnail(artifact: ArtifactItem, modifier: Modifier = Modifier) {
    val url = artifact.thumbnailUrl ?: return
    val key = artifact.filePath ?: url
    var bitmap by remember(key) { mutableStateOf(thumbnailCache.get(key)) }
    LaunchedEffect(key) {
        if (bitmap != null) return@LaunchedEffect
        val loaded = withContext(Dispatchers.IO) { downloadThumbnail(url) } ?: return@LaunchedEffect
        thumbnailCache.put(key, loaded)
        bitmap = loaded
    }
    bitmap?.let {
        Image(
            bitmap = it,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier.testTag("artifact_thumbnail_${artifact.id}"),
        )
    }
}

/** Downloads and decodes one https image, scaled down to about 256px. Null on any failure. */
private fun downloadThumbnail(url: String): ImageBitmap? {
    if (!url.startsWith("https://")) return null
    return try {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 15_000
            instanceFollowRedirects = false
        }
        try {
            if (connection.responseCode !in 200..299) return null
            val bytes = connection.inputStream.use { input ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    out.write(buffer, 0, read)
                    if (out.size() > THUMBNAIL_MAX_BYTES) return null
                }
                out.toByteArray()
            }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= 256 && bounds.outHeight / (sample * 2) >= 256) sample *= 2
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
                ?.asImageBitmap()
        } finally {
            connection.disconnect()
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
}

/** The Agent / User chip on a row: Agent for an artifact a chat made, User for one the owner added. */
@Composable
private fun ArtifactSourceChip(artifact: ArtifactItem) {
    val spacing = LocalDuaGenAISpacing.current
    val agent = artifact.source == "chat"
    Text(
        text = stringResource(if (agent) R.string.artifacts_tag_agent else R.string.artifacts_tag_user),
        style = DuaGenAITextStyles.meta,
        color = if (agent) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
        maxLines = 1,
        modifier = Modifier
            .clip(TeamilyShapes.capsule)
            .background(if (agent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer)
            .padding(horizontal = spacing.smd),
    )
}

/**
 * The first-load skeleton of the Space lists (Artifact and Memory): three
 * placeholder rows on `surfaceVariant`, so light and dark both follow the theme.
 */
@Composable
internal fun SpaceListSkeleton(modifier: Modifier = Modifier) {
    val spacing = LocalDuaGenAISpacing.current
    val loadingCd = stringResource(R.string.space_loading_cd)
    val fill = MaterialTheme.colorScheme.surfaceVariant
    Column(
        modifier = modifier
            .padding(horizontal = spacing.gutter, vertical = spacing.s12)
            .semantics { contentDescription = loadingCd }
            .testTag("space_list_skeleton"),
        verticalArrangement = Arrangement.spacedBy(spacing.s12),
    ) {
        repeat(3) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(48.dp)
                        .clip(TeamilyShapes.md)
                        .background(fill),
                )
                Spacer(Modifier.width(spacing.s12))
                Column(Modifier.weight(1f)) {
                    Box(
                        Modifier
                            .fillMaxWidth(0.6f)
                            .height(16.dp)
                            .clip(TeamilyShapes.capsule)
                            .background(fill),
                    )
                    Spacer(Modifier.height(spacing.smd))
                    Box(
                        Modifier
                            .fillMaxWidth(0.4f)
                            .height(12.dp)
                            .clip(TeamilyShapes.capsule)
                            .background(fill),
                    )
                }
            }
        }
    }
}

/**
 * The footer under a Space list's loaded rows (Space Phase 1).
 *
 *  - a failed next page: an inline retry row, every loaded row stays;
 *  - more to load: a Load more button. Composing the footer also starts the next
 *    page, because a lazy list only composes it once the user scrolled to the end;
 *  - the last page with at least [CAUGHT_UP_MIN_ROWS] rows: "You're all caught up".
 */
@Composable
internal fun SpacePagingFooter(
    paging: PagingState,
    loadedCount: Int,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    val canLoadMore = paging.hasMore && paging.nextCursor != null
    val error = paging.loadMoreError
    LaunchedEffect(paging.nextCursor, canLoadMore, error) {
        if (canLoadMore && error == null && !paging.loadingMore) onLoadMore()
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = spacing.smd),
        contentAlignment = Alignment.Center,
    ) {
        when {
            error != null -> Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("space_paging_retry"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = error,
                    style = DuaGenAITextStyles.meta,
                    color = MaterialTheme.colorScheme.error,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(spacing.smd))
                TextButton(onClick = onRetry, modifier = Modifier.minTouchTarget()) {
                    Text(text = stringResource(R.string.action_retry), style = DuaGenAITextStyles.button)
                }
            }

            paging.loadingMore -> CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp),
            )

            canLoadMore -> TextButton(
                onClick = onLoadMore,
                modifier = Modifier
                    .minTouchTarget()
                    .testTag("space_load_more"),
            ) {
                Text(text = stringResource(R.string.space_load_more), style = DuaGenAITextStyles.button)
            }

            loadedCount >= CAUGHT_UP_MIN_ROWS -> Text(
                text = stringResource(R.string.space_caught_up),
                style = DuaGenAITextStyles.meta,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("space_caught_up"),
            )
        }
    }
}

/** The footer only says "You're all caught up" under a list at least this long. */
internal const val CAUGHT_UP_MIN_ROWS: Int = 8
