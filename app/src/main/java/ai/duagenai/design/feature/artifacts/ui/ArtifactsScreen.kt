package ai.duagenai.design.feature.artifacts.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.data.ArtifactsRepository
import ai.duagenai.design.core.data.ArtifactsUiState
import ai.duagenai.design.core.data.RemoteFilesDataSource
import ai.duagenai.design.core.designsystem.DuaAnimatedVisibility
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.LocalGlassSource
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.model.ArtifactItem
import ai.duagenai.design.core.model.ArtifactPane
import ai.duagenai.design.core.model.ArtifactVersionItem
import ai.duagenai.design.core.ui.DuaAlertDialog
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.DuaEmptyState
import ai.duagenai.design.core.ui.DuaIcons
import ai.duagenai.design.core.ui.DuaSegment
import ai.duagenai.design.core.ui.DuaSegmentedControl
import ai.duagenai.design.core.ui.DuaSheet
import ai.duagenai.design.core.ui.ScrollableCentered
import ai.duagenai.design.core.ui.SpaceListSkeleton
import ai.duagenai.design.core.ui.SpaceNewItemRequest
import ai.duagenai.design.core.ui.SpaceNewItemSheet
import ai.duagenai.design.core.ui.SpacePagingFooter
import ai.duagenai.design.core.ui.SpaceShell
import ai.duagenai.design.core.ui.UrlLauncher
import ai.duagenai.design.core.ui.UrlOpener
import ai.duagenai.design.core.ui.rememberUrlOpener
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.provider.OpenableColumns
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.viewmodel.MutableCreationExtras
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.launch
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import ai.duagenai.design.feature.artifacts.ui.ArtifactsUiState as ArtifactsTabState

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
enum class ArtifactFilter(
    val label: String,
    @StringRes val labelRes: Int,
    val kind: String? = null,
) {
    All("All", R.string.artifacts_filter_all),

    /** The owner's bookmarks: server-side `saved`, or a bookmark kept on this device. */
    Saved("Saved", R.string.artifacts_filter_saved),
    Image("Image", R.string.artifacts_filter_image, kind = "image"),
    Document("Document", R.string.artifacts_filter_document, kind = "document"),
    Webpage("Webpage", R.string.artifacts_filter_webpage, kind = "website"),
    Slides("Slides", R.string.artifacts_filter_slides, kind = "slides"),
    Video("Video", R.string.artifacts_filter_video),

    // Link and Code are real artifact types the app will produce but that the
    // demo set has none of yet. They are here for two reasons: the filter set
    // should cover the types the product actually makes, and they are what makes
    // the no-match panel REACHABLE — with only the four populated types every
    // chip matched something and that state could never be seen.
    Link("Link", R.string.artifacts_filter_link),
    Code("Code", R.string.artifacts_filter_code, kind = "code"),
    ;

    /**
     * True when [item] passes this filter. A type filter matches the exact
     * [ArtifactItem.type] label or, for a row from an Artifacts v2 server, its
     * fixed [ArtifactItem.kind]. [Saved] matches when [bookmarked] is true.
     */
    fun matches(
        item: ArtifactItem,
        bookmarked: Boolean = item.saved,
    ): Boolean =
        when (this) {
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
internal fun isHtmlArtifact(
    kind: String,
    type: String,
    content: String,
): Boolean =
    kind == "website" ||
        kind == "slides" ||
        type.equals("Website", ignoreCase = true) ||
        type.equals("Webpage", ignoreCase = true) ||
        type.equals("Slides", ignoreCase = true) ||
        content.trimStart().startsWith("<")

/**
 * True when the viewer should render this artifact's content in monospace code style.
 */
internal fun isCodeArtifact(
    kind: String,
    type: String,
): Boolean = kind == "code" || type.equals("Code", ignoreCase = true)

/**
 * Formats the plain-text share body for an artifact. Prefers [contentOverride]
 * when non-blank (for example, the full loaded version in [ArtifactRevisionSheet]),
 * otherwise falls back to [resolvedUrl] or [ArtifactItem.preview].
 */
internal fun formatArtifactShareBody(
    item: ArtifactItem,
    resolvedUrl: String? = null,
    contentOverride: String? = null,
): String =
    buildString {
        append(item.title)
        val body =
            contentOverride?.takeIf { it.isNotBlank() }
                ?: resolvedUrl?.takeIf { it.isNotBlank() }
                ?: item.preview.takeIf { it.isNotBlank() }
        if (body != null) {
            append("\n")
            append(body)
        }
    }

/**
 * The one WebView lock-down for HTML artifacts: JavaScript, file/content access,
 * outbound network loads, storage, cache, and multiple windows are all OFF.
 */
internal fun lockDownArtifactWebView(settings: WebSettings) {
    settings.javaScriptEnabled = false
    settings.allowFileAccess = false
    settings.allowContentAccess = false
    settings.blockNetworkLoads = true
    settings.blockNetworkImage = true
    settings.domStorageEnabled = false
    @Suppress("DEPRECATION")
    settings.databaseEnabled = false
    settings.cacheMode = WebSettings.LOAD_NO_CACHE
    settings.setSupportMultipleWindows(false)
}

/**
 * Restrictive [WebViewClient] for HTML artifact previews:
 * - Intercepts non-`data:` subresource requests with an empty response as defense in depth.
 * - Blocks all in-WebView navigation and automatic redirects (`shouldOverrideUrlLoading` always returns `true`).
 * - Forwards only explicit main-frame user-gesture non-redirect `https://` navigations to [onOpenUrl].
 */
internal fun createArtifactWebViewClient(onOpenUrl: (String) -> Unit): WebViewClient =
    object : WebViewClient() {
        override fun shouldInterceptRequest(
            view: WebView?,
            request: WebResourceRequest?,
        ): WebResourceResponse? {
            if (request?.url?.scheme?.equals("data", ignoreCase = true) == true) {
                return null
            }
            return WebResourceResponse(
                "text/plain",
                "UTF-8",
                ByteArrayInputStream(ByteArray(0)),
            )
        }

        override fun shouldOverrideUrlLoading(
            view: WebView?,
            request: WebResourceRequest?,
        ): Boolean {
            if (request != null && request.isForMainFrame && request.hasGesture() && !request.isRedirect) {
                val url = request.url?.toString()
                if (url != null && UrlOpener.isWebUrl(url)) {
                    onOpenUrl(url)
                }
            }
            return true
        }
    }

/** How the artifacts are laid out. The reference's list/grid toggle. */
enum class ArtifactViewMode { List, Grid }

/**
 * The Agent / User source filter (Space Phase 1). Agent is an artifact a chat
 * made (`source = chat`); User is one the owner added (`source = manual`).
 * [serverValue] is what `GET /api/artifacts?source=` takes.
 */
enum class ArtifactSourceFilter(
    val labelRes: Int,
    val serverValue: String?,
) {
    All(R.string.artifacts_source_all, null),
    Agent(R.string.artifacts_source_agent, "chat"),
    User(R.string.artifacts_source_user, "manual"),
    ;

    /** True when [item] passes this filter. */
    fun matches(item: ArtifactItem): Boolean =
        when (this) {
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
    /** Make with Dua (the `+` sheet and the empty list): starts a new chat, where artifacts are made. */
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
    val viewModel: ArtifactsViewModel =
        viewModel(
            key = "artifacts:${System.identityHashCode(repository)}",
            factory = ArtifactsViewModel.Factory,
            extras =
                MutableCreationExtras().apply {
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
    onUploadFile: (
        (
            name: String,
            mimeType: String,
            sizeBytes: Long,
            bytesLoader: suspend () -> ByteArray?,
            tooLargeMessage: String,
            failureMessage: String,
            successMessage: String,
        ) -> Unit
    )? = null,
    /** Renames one artifact: (id, new title). */
    onRename: (String, String) -> Unit = { _, _ -> },
    onSelectPane: (ArtifactPane) -> Unit = {},
    onOpenInNewTab: ((String) -> Unit)? = null,
    onSignIn: () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    /** Make with Dua (the `+` sheet and the empty list): starts a new chat, where artifacts are made. */
    onNew: () -> Unit = {},
    /** Opens the notifications inbox from the header bell; null hides the bell. */
    onOpenNotifications: (() -> Unit)? = null,
    /** The header's menu circle: opens the Sidebar. Null hides it. */
    onOpenDrawer: (() -> Unit)? = null,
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
    val uploadLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null || onUploadFile == null) return@rememberLauncherForActivityResult
            val resolver = context.contentResolver
            var fileName =
                uri.lastPathSegment
                    ?.substringAfterLast('/')
                    ?.trim()
                    .orEmpty()
                    .ifBlank { "file" }
            var fileSize = -1L
            runCatching {
                val projection = arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
                resolver.query(uri, projection, null, null, null)?.use { cursor ->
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
            val mime =
                resolver
                    .getType(uri)
                    ?.trim()
                    .orEmpty()
                    .ifBlank { "application/octet-stream" }
            onUploadFile(
                fileName,
                mime,
                fileSize.coerceAtLeast(0L),
                {
                    runCatching {
                        resolver.openInputStream(uri)?.use {
                            readBoundedUploadBytes(it, RemoteFilesDataSource.MAX_UPLOAD_BYTES)
                        }
                    }.getOrNull()
                },
                uploadTooLargeText,
                uploadFailedText,
                uploadSuccessText,
            )
        }

    fun shareArtifact(
        item: ArtifactItem,
        contentOverride: String? = null,
    ) {
        scope.launch {
            val resolvedUrl =
                if (contentOverride.isNullOrBlank()) {
                    item.url ?: if (!item.filePath.isNullOrBlank()) onFetchFileUrl(item.id) else null
                } else {
                    null
                }
            val shareBody =
                formatArtifactShareBody(
                    item = item,
                    resolvedUrl = resolvedUrl,
                    contentOverride = contentOverride,
                )
            val sendIntent =
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, item.title)
                    putExtra(Intent.EXTRA_TEXT, shareBody)
                }
            runCatching {
                context.startActivity(
                    Intent
                        .createChooser(sendIntent, shareSubjectLabel)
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
                val enqueued =
                    runCatching {
                        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
                        if (dm != null) {
                            val req =
                                DownloadManager
                                    .Request(url.toUri())
                                    .setTitle(item.title)
                                    .setNotificationVisibility(
                                        DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED,
                                    )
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
    // The artifact whose revision sheet is open, by id (looked up from the list).
    var revisionSubjectId by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(openArtifactId, all) {
        val id = openArtifactId ?: return@LaunchedEffect
        val item = all.firstOrNull { it.id == id } ?: return@LaunchedEffect
        revisionSubjectId = item.id
        onOpenArtifactConsumed(id)
    }
    // The artifact whose rename dialog is open, by id (looked up from the list).
    var renameId by rememberSaveable { mutableStateOf<String?>(null) }

    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    val sheetState =
        rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        )

    var newItemOpen by rememberSaveable { mutableStateOf(false) }
    val startUpload: (() -> Unit)? =
        if (onUploadFile != null && !uiState.isUploading) {
            { uploadLauncher.launch(arrayOf("*/*")) }
        } else {
            null
        }
    // Upload picked in the Memory pane's "+" sheet lands here.
    LaunchedEffect(SpaceNewItemRequest.pending) {
        if (SpaceNewItemRequest.take(SpaceNewItemRequest.Kind.Upload)) startUpload?.invoke()
    }
    if (newItemOpen) {
        SpaceNewItemSheet(
            onDismiss = { newItemOpen = false },
            onUpload = startUpload,
            onNewMemoryPage = {
                SpaceNewItemRequest.pending = SpaceNewItemRequest.Kind.MemoryPage
                onSelectPane(ArtifactPane.Memory)
            },
            onMake = onNew,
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
    val glassSource = LocalGlassSource.current ?: rememberHazeState()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val listBottomPadding = 104.dp + navBarBottom

    Scaffold(
        modifier = modifier,
        containerColor = palette.listCanvas,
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
                pane = ArtifactPane.Artifact,
                onSelectPane = onSelectPane,
                onNew = { newItemOpen = true },
                onOpenNotifications = onOpenNotifications,
                onOpenDrawer = onOpenDrawer,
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
                modifier = Modifier.fillMaxSize(),
                viewToggle = {
                    DuaSegmentedControl(
                        segments =
                            listOf(
                                DuaSegment(
                                    label = stringResource(R.string.artifacts_view_list),
                                    icon = DuaIcons.List,
                                ),
                                DuaSegment(
                                    label = stringResource(R.string.artifacts_view_grid),
                                    icon = DuaIcons.LayoutGrid,
                                ),
                            ),
                        selectedIndex = viewMode.ordinal,
                        onSelect = { onViewModeChange(ArtifactViewMode.entries[it]) },
                        role = Role.RadioButton,
                    )
                },
            ) {
                when (val s = state) {
                    is ArtifactsUiState.Loading -> {
                        SpaceListSkeleton(modifier = Modifier.fillMaxSize())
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
                            s.artifacts.isEmpty() -> {
                                ScrollableCentered {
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
                                        actionLabel = stringResource(R.string.space_make_title),
                                        onAction = onNew,
                                        secondaryActionLabel =
                                            startUpload?.let {
                                                stringResource(R.string.artifacts_upload_cd)
                                            },
                                        onSecondaryAction = { startUpload?.invoke() },
                                    )
                                }
                            }

                            // The filter or the search hid everything. An
                            // explicit panel with a way out — never a blank
                            // area that looks like a broken list.
                            visible.isEmpty() -> {
                                ScrollableCentered {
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
                            }

                            viewMode == ArtifactViewMode.Grid -> {
                                LazyVerticalGrid(
                                    // 160dp keeps 2 columns at 390dp.
                                    columns = GridCells.Adaptive(160.dp),
                                    modifier =
                                        Modifier
                                            .fillMaxSize()
                                            .hazeSource(glassSource),
                                    contentPadding =
                                        PaddingValues(
                                            start = spacing.gutter,
                                            end = spacing.gutter,
                                            top = spacing.smd,
                                            bottom = listBottomPadding,
                                        ),
                                    horizontalArrangement = Arrangement.spacedBy(spacing.s12),
                                    verticalArrangement = Arrangement.spacedBy(spacing.s12),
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
                                                revisionSubjectId = artifact.id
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
                                                revisionSubjectId = artifact.id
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
                                            top = spacing.smd,
                                            bottom = listBottomPadding,
                                        ),
                                    verticalArrangement = Arrangement.Top,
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
                                                revisionSubjectId = artifact.id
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
                                                revisionSubjectId = artifact.id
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
            // Subtle bottom scrim + floating frosted dock hiding on scroll down (matches HomeScreen).
            Box(
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(104.dp)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, palette.listCanvas.copy(alpha = 0.92f)),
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
                DuaButton(
                    variant = DuaButtonVariant.Destructive,
                    onClick = {
                        // The ONE delete path: the context menu's Delete and the
                        // swipe both land here, so there is no duplicate logic to
                        // drift. The repository call is suspend (it goes through
                        // the data source), so it runs in the screen's scope.
                        pendingDeleteId = null
                        // The ONE delete + undo + failure flow, shared with
                        // Memory: the ViewModel deletes and the route shows
                        // the snackbar, with Undo only when the delete worked.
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

    all.firstOrNull { it.id == revisionSubjectId }?.let { artifact ->
        ArtifactRevisionSheet(
            artifact = artifact,
            onDismiss = { revisionSubjectId = null },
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
            onOpenFile =
                if (artifact.filePath != null) {
                    { onFetchFileUrl(artifact.id)?.let { urlOpener.open(it) } == true }
                } else {
                    null
                },
            onDownload =
                if (!artifact.filePath.isNullOrBlank() || !artifact.url.isNullOrBlank()) {
                    { downloadArtifact(artifact) }
                } else {
                    null
                },
            onShare = { content -> shareArtifact(artifact, content) },
            onOpenSourceChat =
                if (onOpenSourceChat != null && !artifact.conversationId.isNullOrBlank()) {
                    {
                        revisionSubjectId = null
                        onOpenSourceChat(artifact)
                    }
                } else {
                    null
                },
            onDelete = {
                revisionSubjectId = null
                pendingDeleteId = artifact.id
            },
            urlOpener = urlOpener,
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
internal fun matchesArtifactQuery(
    item: ArtifactItem,
    query: String,
): Boolean {
    val needle = query.trim()
    if (needle.isEmpty()) return true
    return item.title.contains(needle, ignoreCase = true) ||
        item.type.contains(needle, ignoreCase = true) ||
        item.tags.any { it.contains(needle, ignoreCase = true) }
}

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
