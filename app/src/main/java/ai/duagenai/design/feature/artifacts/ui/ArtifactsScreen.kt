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
import ai.duagenai.design.core.ui.SpaceActionSheet
import ai.duagenai.design.core.ui.SpaceListSkeleton
import ai.duagenai.design.core.ui.SpaceNewItemRequest
import ai.duagenai.design.core.ui.SpaceNewItemSheet
import ai.duagenai.design.core.ui.SpacePagingFooter
import ai.duagenai.design.core.ui.SpaceShell
import ai.duagenai.design.core.ui.SpaceSwipeToDeleteBox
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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
 *  Space, the Canvases tab (owner decision 1 Jan 2027: "Reference jaisa", Canvases part)
 * ============================================================================
 *
 *  A header (menu, "Space", "+"), the Canvases | Memory switch, search with the filter and the
 *  List | Previews switch, then the canvases as rows or as big cards, one per line. A tap opens a
 *  canvas as a full page ([ArtifactViewer]); press and hold opens its actions ([artifactActions]).
 *
 *  The data comes from [ArtifactsRepository], never from a list in this file. The screen draws
 *  exactly one of: the skeleton, the empty state, the no-match state, the list, or the error with
 *  the one action that can help.
 *
 *  Every colour comes from MaterialTheme.colorScheme or the theme palette, and every gap from
 *  LocalDuaGenAISpacing, so light and dark are both correct by construction.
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

    /** The pinned canvases, shown as "Pinned": server-side `saved`, or a bookmark kept on this device. */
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
 * when non-blank (for example, the full loaded version in [ArtifactViewer]),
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

/** How the canvases are laid out: rows, or big preview cards (the Previews view, [Grid]). */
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
    /** A template picked in the `+` sheet: starts a new chat with its prompt. Null hides the templates. */
    onTemplate: ((String) -> Unit)? = null,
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
    /** Set on My Artifacts ([MyArtifactsPage]), which shows the same canvases without the tab around them. */
    onLeaveMyArtifacts: (() -> Unit)? = null,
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
    val plainList = viewMode == ArtifactViewMode.List && uiState.activeFilterCount == 0 && query.isBlank()
    val (pinned, unpinned) =
        remember(visible, bookmarkedIds, plainList) { splitPinned(visible, bookmarkedIds, plainList) }

    // Which artifact is awaiting delete confirmation, or null. The id is
    // rememberSaveable (ArtifactItem is not a saveable type); the item is
    // looked up from the loaded list.
    var pendingDeleteId by rememberSaveable { mutableStateOf<String?>(null) }

    // The canvas whose press-and-hold actions are open, by id. Not saved: a rotation closes them.
    var actionsForId by remember { mutableStateOf<String?>(null) }
    // The canvas open as a full page, by id (looked up from the list).
    var viewedId by rememberSaveable { mutableStateOf<String?>(null) }
    // True when "Versions" in the press-and-hold actions opened it.
    var viewedFromVersions by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(openArtifactId, all) {
        val id = openArtifactId ?: return@LaunchedEffect
        val item = all.firstOrNull { it.id == id } ?: return@LaunchedEffect
        viewedId = item.id
        viewedFromVersions = false
        onOpenArtifactConsumed(id)
    }
    // The artifact whose rename dialog is open, by id (looked up from the list).
    var renameId by rememberSaveable { mutableStateOf<String?>(null) }

    /** Opens the chat [item] came from, or null when it came from none. */
    fun sourceChatOf(item: ArtifactItem): (() -> Unit)? {
        val open = onOpenSourceChat ?: return null
        if (item.conversationId.isNullOrBlank()) return null
        return {
            viewedId = null
            open(item)
        }
    }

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
    // Kept here, not in the lists, so Back from a canvas returns to the same place.
    val rowsState = rememberLazyListState()
    val cardsState = rememberLazyListState()
    val glassSource = LocalGlassSource.current ?: rememberHazeState()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val listBottomPadding = 104.dp + navBarBottom

    // A canvas opens as a full page in place of the list and the dock.
    val viewed = all.firstOrNull { it.id == viewedId }
    if (viewed != null) {
        Box(modifier = modifier.fillMaxSize()) {
            ArtifactViewer(
                artifact = viewed,
                startWithVersions = viewedFromVersions,
                onDismiss = { viewedId = null },
                onFetchVersions = { onFetchVersions(viewed.id) },
                onRevise = { instruction -> onRevise(viewed.id, instruction) },
                onEdit = { content -> onEdit(viewed.id, content) },
                onRestoreVersion = { versionId -> onRestoreVersion(viewed.id, versionId) },
                onOpenFile =
                    if (viewed.filePath != null) {
                        { onFetchFileUrl(viewed.id)?.let { urlOpener.open(it) } == true }
                    } else {
                        null
                    },
                onOpenLink =
                    if (!viewed.url.isNullOrBlank()) {
                        { urlOpener.open(viewed.url) }
                    } else {
                        null
                    },
                onDownload =
                    if (!viewed.filePath.isNullOrBlank() || !viewed.url.isNullOrBlank()) {
                        { downloadArtifact(viewed) }
                    } else {
                        null
                    },
                onShare = { content -> shareArtifact(viewed, content) },
                onOpenSourceChat = sourceChatOf(viewed),
                // The page stays open until the delete is confirmed; then its canvas is gone.
                onDelete = { pendingDeleteId = viewed.id },
                urlOpener = urlOpener,
            )
            SnackbarHost(
                hostState = snackbarHostState,
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(bottom = 72.dp),
            )
        }
    } else if (onLeaveMyArtifacts != null) {
        MyArtifactsPage(
            uiState = uiState,
            snackbarHostState = snackbarHostState,
            listState = cardsState,
            onBack = onLeaveMyArtifacts,
            onFilterChange = onFilterChange,
            onRefresh = onRefresh,
            onRetry = onRetry,
            onSignIn = onSignIn,
            onLoadMore = onLoadMore,
            onRetryLoadMore = onRetryLoadMore,
            onToggleBookmark = onToggleBookmark,
            onOpen = {
                viewedFromVersions = false
                viewedId = it
            },
            onLongPress = { actionsForId = it },
            onDelete = { pendingDeleteId = it },
            modifier = modifier,
        )
    } else {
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
                    onOpenDrawer = onOpenDrawer,
                    query = query,
                    onQueryChange = onQueryChange,
                    searchHint = stringResource(R.string.artifacts_search_hint),
                    filterActive = uiState.activeFilterCount > 0,
                    filterCount = uiState.activeFilterCount,
                    memoryUnreadCount = memoryUnreadCount,
                    onOpenFilter = { sheetOpen = true },
                    filterCd = stringResource(R.string.filter),
                    subHeaderExtra = { uiState.upload?.let { ArtifactUploadRow(it) } },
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
                                            filtered = uiState.activeFilterCount > 0,
                                            onClear = {
                                                onFilterChange(ArtifactFilter.All)
                                                onSourceFilterChange(ArtifactSourceFilter.All)
                                                onQueryChange("")
                                            },
                                            modifier = Modifier.padding(horizontal = spacing.gutter),
                                        )
                                    }
                                }

                                else -> {
                                    val previews = viewMode == ArtifactViewMode.Grid
                                    LazyColumn(
                                        state = if (previews) cardsState else rowsState,
                                        modifier =
                                            Modifier
                                                .fillMaxSize()
                                                .hazeSource(glassSource),
                                        contentPadding =
                                            PaddingValues(
                                                start = spacing.gutter,
                                                end = spacing.gutter,
                                                top = if (previews) spacing.smd else spacing.xxxs,
                                                bottom = listBottomPadding,
                                            ),
                                        verticalArrangement =
                                            if (previews) Arrangement.spacedBy(spacing.s12) else Arrangement.Top,
                                    ) {
                                        // Always there in the List view, so pinning at the top of the list shows
                                        // at once and does not open above what is on screen.
                                        if (!previews) {
                                            item(key = "artifacts_pinned") {
                                                if (pinned.isEmpty()) {
                                                    Spacer(Modifier.height(spacing.xxxs))
                                                } else {
                                                    PinnedArtifacts(
                                                        pinned = pinned,
                                                        moreBelow = unpinned.isNotEmpty(),
                                                        onUnpin = onToggleBookmark,
                                                        onOpen = {
                                                            viewedFromVersions = false
                                                            viewedId = it
                                                        },
                                                        onLongPress = { actionsForId = it },
                                                    )
                                                }
                                            }
                                        }
                                        items(unpinned, key = { it.id }) { artifact ->
                                            val bookmarked = artifact.id in bookmarkedIds
                                            val open = {
                                                viewedFromVersions = false
                                                viewedId = artifact.id
                                            }
                                            SpaceSwipeToDeleteBox(onSwipeDelete = { pendingDeleteId = artifact.id }) {
                                                if (previews) {
                                                    ArtifactCard(
                                                        artifact = artifact,
                                                        bookmarked = bookmarked,
                                                        onToggleBookmark = { onToggleBookmark(artifact.id) },
                                                        onOpen = open,
                                                        onLongPress = { actionsForId = artifact.id },
                                                    )
                                                } else {
                                                    ArtifactRow(
                                                        artifact = artifact,
                                                        bookmarked = bookmarked,
                                                        onToggleBookmark = { onToggleBookmark(artifact.id) },
                                                        onOpen = open,
                                                        onLongPress = { actionsForId = artifact.id },
                                                    )
                                                }
                                            }
                                        }
                                        item(key = "artifacts_paging_footer") {
                                            SpacePagingFooter(
                                                paging = uiState.paging,
                                                loadedCount = all.size,
                                                onLoadMore = onLoadMore,
                                                onRetry = onRetryLoadMore,
                                                errorText = stringResource(R.string.artifacts_load_more_failed),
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
                // With more pages on the server, or a load on its way, the count is not known.
                resultCount = visible.size.takeUnless { uiState.paging.hasMore || isRefreshing },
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
                        // Undo brings the canvas back to the list, not to its page.
                        viewedId = null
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

    all.firstOrNull { it.id == actionsForId }?.let { artifact ->
        SpaceActionSheet(
            title = artifact.title,
            onDismiss = { actionsForId = null },
            actions =
                artifactActions(
                    artifact = artifact,
                    bookmarked = artifact.id in bookmarkedIds,
                    onToggleBookmark = { onToggleBookmark(artifact.id) },
                    onRename = { renameId = artifact.id },
                    onShare = { shareArtifact(artifact) },
                    onDownload = { downloadArtifact(artifact) },
                    onVersions = {
                        viewedFromVersions = true
                        viewedId = artifact.id
                    },
                    onOpenSourceChat = sourceChatOf(artifact),
                    onDelete = { pendingDeleteId = artifact.id },
                ),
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
