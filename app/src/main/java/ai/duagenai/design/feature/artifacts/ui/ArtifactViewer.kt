package ai.duagenai.design.feature.artifacts.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.common.formatChatTime
import ai.duagenai.design.core.common.parseIsoTimestamp
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuagenAIShapeTokens
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.MaxContentWidth
import ai.duagenai.design.core.designsystem.TeamilyMonoStyle
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.model.ArtifactItem
import ai.duagenai.design.core.model.ArtifactVersionItem
import ai.duagenai.design.core.network.safeUserMessage
import ai.duagenai.design.core.ui.ChatMarkdown
import ai.duagenai.design.core.ui.DuaAlertDialog
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.DuaDivider
import ai.duagenai.design.core.ui.DuaIconButton
import ai.duagenai.design.core.ui.DuaIcons
import ai.duagenai.design.core.ui.DuaLoadingIndicator
import ai.duagenai.design.core.ui.DuaSegment
import ai.duagenai.design.core.ui.DuaSegmentedControl
import ai.duagenai.design.core.ui.DuaSheet
import ai.duagenai.design.core.ui.DuaStatusMessage
import ai.duagenai.design.core.ui.DuaSubScreenTopBar
import ai.duagenai.design.core.ui.DuaTextButton
import ai.duagenai.design.core.ui.DuaTextField
import ai.duagenai.design.core.ui.SpaceAction
import ai.duagenai.design.core.ui.SpaceActionSheet
import ai.duagenai.design.core.ui.SpaceSheetTitle
import ai.duagenai.design.core.ui.UrlOpener
import ai.duagenai.design.core.ui.minTouchTarget
import ai.duagenai.design.core.ui.rememberUrlOpener
import android.text.format.DateUtils
import android.util.Log
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * Maximum character length persisted in [rememberSaveable] for the viewer's text fields
 * (~128 KB in UTF-16) so large HTML/document artifacts never trigger Android's
 * Binder TransactionTooLargeException on configuration change.
 */
internal const val MAX_SAVEABLE_TEXT_CHARS = 64 * 1024

internal val BoundedStringSaver: Saver<String, String> =
    Saver(
        save = { value -> if (value.length <= MAX_SAVEABLE_TEXT_CHARS) value else "" },
        restore = { it },
    )

/** What the viewer shows of a page made of HTML. */
private const val VIEW_PAGE = 0
private const val VIEW_CODE = 1

/**
 * One canvas opened as a full page, with no dock (owner decision 1 Jan 2027; it was a sheet).
 *
 * The bar holds Back, the title and a 3-dot menu with Edit, Copy, Share, the file, the source chat
 * and Delete. An HTML canvas opens as the page itself with Code beside it; every other type shows
 * its own text. Under it, "Version 3 · Today" opens the versions, and "Ask for a change" asks the
 * AI for a new one.
 */
@Composable
internal fun ArtifactViewer(
    artifact: ArtifactItem,
    onDismiss: () -> Unit,
    onFetchVersions: suspend () -> List<ArtifactVersionItem>,
    onRevise: suspend (String) -> Pair<ArtifactItem, ArtifactVersionItem>?,
    modifier: Modifier = Modifier,
    /** Saves a manual content edit without invoking AI. */
    onEdit: suspend (String) -> Pair<ArtifactItem, ArtifactVersionItem>? = { null },
    /** Restores a previous versionId by creating a new latest version. */
    onRestoreVersion: suspend (String) -> Pair<ArtifactItem, ArtifactVersionItem>? = { null },
    /** Opens the stored file; true when a link was opened. Null when the canvas has no file. */
    onOpenFile: (suspend () -> Boolean)? = null,
    /** Opens the canvas's own web address in the browser. Null when it has none. */
    onOpenLink: (() -> Unit)? = null,
    /** Downloads the canvas file when available. */
    onDownload: (() -> Unit)? = null,
    /** Shares the canvas, receiving the shown version's content when loaded and non-blank. */
    onShare: ((String?) -> Unit)? = null,
    /** Opens the chat the canvas came from; null when it has none. */
    onOpenSourceChat: (() -> Unit)? = null,
    /** Asks for the delete confirmation; null hides Delete. */
    onDelete: (() -> Unit)? = null,
    /** True when it was opened by "Versions" in the press-and-hold sheet. */
    startWithVersions: Boolean = false,
    /** Opens explicit user-gesture https:// links tapped inside the page. */
    urlOpener: UrlOpener = rememberUrlOpener(),
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val scheme = MaterialTheme.colorScheme
    val palette = teamilyPalette()
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var versions by remember { mutableStateOf<List<ArtifactVersionItem>>(emptyList()) }
    // Which version's content the viewer shows; null shows the newest.
    var shownVersionId by rememberSaveable(artifact.id) { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var instructionText by rememberSaveable(artifact.id, stateSaver = BoundedStringSaver) { mutableStateOf("") }
    var isSubmitting by remember { mutableStateOf(false) }
    var isEditing by rememberSaveable(artifact.id) { mutableStateOf(false) }
    var draftContent by rememberSaveable(artifact.id, stateSaver = BoundedStringSaver) { mutableStateOf("") }
    var copied by remember(artifact.id) { mutableStateOf(false) }
    var view by rememberSaveable(artifact.id) { mutableIntStateOf(VIEW_PAGE) }
    var menuOpen by remember { mutableStateOf(false) }
    var versionsOpen by rememberSaveable(artifact.id) { mutableStateOf(startWithVersions) }
    // A failed fetch, edit, restore or revise lands here and is shown on the page.
    var errorText by remember { mutableStateOf<String?>(null) }
    val shown = versions.firstOrNull { it.id == shownVersionId } ?: versions.firstOrNull()
    val activeContent = shown?.content?.takeIf { it.isNotBlank() }

    LaunchedEffect(shown?.id) { copied = false }
    val loadFailedText = stringResource(R.string.artifacts_versions_failed)
    val reviseFailedText = stringResource(R.string.artifacts_revise_failed)
    val editFailedText = stringResource(R.string.artifacts_edit_failed)
    val restoreFailedText = stringResource(R.string.artifacts_restore_failed)
    val fileFailedText = stringResource(R.string.artifacts_open_file_failed)

    LaunchedEffect(artifact.id) {
        isLoading = true
        errorText = null
        versions =
            try {
                onFetchVersions()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.d("ArtifactViewer", "Failed to load artifact versions", e)
                errorText = e.safeUserMessage(loadFailedText)
                emptyList()
            }
        isLoading = false
    }

    // One write at a time: it makes a new version, shows it, and then runs [onDone].
    fun write(
        failedText: String,
        onDone: () -> Unit,
        block: suspend () -> Pair<ArtifactItem, ArtifactVersionItem>?,
    ) {
        if (isSubmitting) return
        isSubmitting = true
        errorText = null
        scope.launch {
            try {
                if (block() == null) {
                    errorText = failedText
                } else {
                    onDone()
                    shownVersionId = null
                    versions = onFetchVersions()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.d("ArtifactViewer", "Failed to write an artifact version", e)
                errorText = e.safeUserMessage(failedText)
            } finally {
                isSubmitting = false
            }
        }
    }

    fun openFile(open: suspend () -> Boolean) {
        scope.launch { if (!open()) errorText = fileFailedText }
    }

    // Back leaves the edit first, then the canvas.
    BackHandler {
        if (isEditing) {
            isEditing = false
        } else {
            onDismiss()
        }
    }

    val isHtml = shown != null && isHtmlArtifact(artifact.kind, artifact.type, shown.content)
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(palette.listCanvas)
                .navigationBarsPadding()
                .imePadding()
                .testTag("artifact_viewer"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        DuaSubScreenTopBar(
            title = artifact.title,
            onBack = onDismiss,
            backTestTag = "artifact_viewer_back",
            action = {
                DuaIconButton(
                    onClick = { menuOpen = true },
                    contentDescription = stringResource(R.string.artifacts_more_cd),
                    modifier = Modifier.align(Alignment.CenterEnd).testTag("artifact_viewer_menu"),
                ) {
                    Icon(
                        DuaIcons.MoreHorizontal,
                        contentDescription = null,
                        modifier = Modifier.size(sizes.iconBase),
                    )
                }
            },
        )
        Column(
            modifier =
                Modifier
                    .widthIn(max = MaxContentWidth)
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = spacing.gutter),
            verticalArrangement = Arrangement.spacedBy(spacing.smd),
        ) {
            if (isHtml && !isEditing) {
                DuaSegmentedControl(
                    segments =
                        listOf(
                            DuaSegment(label = stringResource(R.string.artifacts_view_page)),
                            DuaSegment(label = stringResource(R.string.artifacts_view_code)),
                        ),
                    selectedIndex = view,
                    onSelect = { view = it },
                    role = Role.RadioButton,
                    modifier = Modifier.fillMaxWidth().testTag("artifact_view_toggle"),
                )
            }
            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                when {
                    isLoading -> {
                        DuaLoadingIndicator(
                            contentDescription = stringResource(R.string.artifacts_versions_loading_cd),
                            color = palette.accentText,
                            modifier = Modifier.align(Alignment.Center).size(sizes.iconXl),
                        )
                    }

                    isEditing && shown != null -> {
                        DuaTextField(
                            value = draftContent,
                            onValueChange = { draftContent = it },
                            modifier = Modifier.fillMaxSize().testTag("artifact_edit_field"),
                            label = { Text(stringResource(R.string.artifacts_edit_label)) },
                        )
                    }

                    else -> {
                        ArtifactContent(
                            artifact = artifact,
                            content = shown?.content.orEmpty(),
                            isHtml = isHtml,
                            showCode = view == VIEW_CODE,
                            urlOpener = urlOpener,
                            onOpenFile = onOpenFile?.let { open -> { openFile(open) } },
                        )
                    }
                }
            }
            if (copied) {
                DuaStatusMessage(
                    text = stringResource(R.string.artifacts_copied),
                    style = DuaGenAITextStyles.snippet,
                    color = palette.accentText,
                    liveRegionMode = LiveRegionMode.Polite,
                    modifier = Modifier.testTag("artifact_copied"),
                )
            }
            errorText?.let { message ->
                DuaStatusMessage(
                    text = message,
                    style = DuaGenAITextStyles.snippet,
                    color = scheme.error,
                    liveRegionMode = LiveRegionMode.Assertive,
                )
            }
            if (isEditing) {
                ArtifactEditButtons(
                    canSave = draftContent.isNotBlank() && !isSubmitting,
                    onCancel = { isEditing = false },
                    onSave = {
                        write(failedText = editFailedText, onDone = { isEditing = false }) { onEdit(draftContent) }
                    },
                )
            } else {
                if (shown != null) {
                    // Its label starts inside the button's padding, so it is pulled out to the page's edge.
                    DuaTextButton(
                        onClick = { versionsOpen = true },
                        modifier =
                            Modifier
                                .minTouchTarget()
                                .offset(x = -spacing.s12)
                                .testTag("artifact_versions_button"),
                    ) {
                        Text(text = versionLabel(shown), style = DuaGenAITextStyles.pillLabel)
                    }
                }
                AskForChangeField(
                    value = instructionText,
                    onValueChange = { instructionText = it },
                    isSending = isSubmitting,
                    onSend = {
                        val instruction = instructionText.trim()
                        write(failedText = reviseFailedText, onDone = { instructionText = "" }) {
                            onRevise(instruction)
                        }
                    },
                    modifier = Modifier.padding(bottom = spacing.s12),
                )
            }
        }
    }

    if (menuOpen) {
        SpaceActionSheet(
            title = artifact.title,
            onDismiss = { menuOpen = false },
            actions =
                listOfNotNull(
                    if (shown == null || isEditing) {
                        null
                    } else {
                        SpaceAction(
                            icon = DuaIcons.SquarePen,
                            label = stringResource(R.string.artifacts_edit_action),
                            tag = "artifact_edit",
                            onClick = {
                                draftContent = shown.content
                                isEditing = true
                            },
                        )
                    },
                    activeContent?.let { text ->
                        SpaceAction(
                            icon = DuaIcons.Copy,
                            label = stringResource(R.string.artifacts_copy_action),
                            tag = "artifact_copy",
                            onClick = {
                                clipboard.setText(AnnotatedString(text))
                                copied = true
                            },
                        )
                    },
                    onShare?.let { share ->
                        SpaceAction(
                            icon = DuaIcons.Share2,
                            label = stringResource(R.string.artifacts_action_share),
                            tag = "artifact_share",
                            onClick = { share(activeContent) },
                        )
                    },
                    onOpenFile?.let { open ->
                        SpaceAction(
                            icon = DuaIcons.FileText,
                            label = stringResource(R.string.artifacts_open_file),
                            tag = "artifact_open_file",
                            onClick = { openFile(open) },
                        )
                    },
                    onOpenLink?.let { open ->
                        SpaceAction(
                            icon = DuaIcons.ExternalLink,
                            label = stringResource(R.string.artifacts_open_in_new_tab),
                            tag = "artifact_open_link",
                            onClick = open,
                        )
                    },
                    onDownload?.let { download ->
                        SpaceAction(
                            icon = DuaIcons.Download,
                            label = stringResource(R.string.artifacts_action_download),
                            tag = "artifact_download_file",
                            onClick = download,
                        )
                    },
                    onOpenSourceChat?.let { openChat ->
                        SpaceAction(
                            icon = DuaIcons.MessageSquare,
                            label = stringResource(R.string.space_open_source_chat),
                            tag = "artifact_open_source_chat",
                            onClick = openChat,
                        )
                    },
                    onDelete?.let { delete ->
                        SpaceAction(
                            icon = DuaIcons.Trash2,
                            label = stringResource(R.string.action_delete),
                            tag = "artifact_viewer_delete",
                            destructive = true,
                            onClick = delete,
                        )
                    },
                ),
        )
    }

    if (versionsOpen && !isLoading) {
        ArtifactVersionsSheet(
            versions = versions,
            shownId = shown?.id,
            canRestore = !isSubmitting,
            onDismiss = { versionsOpen = false },
            onShow = {
                versionsOpen = false
                isEditing = false
                shownVersionId = it
            },
            onRestore = { versionId ->
                versionsOpen = false
                isEditing = false
                write(failedText = restoreFailedText, onDone = {}) { onRestoreVersion(versionId) }
            },
        )
    }
}

/** What a canvas holds: the page, its code, its text, its picture, or the way to its file. */
@Composable
private fun ArtifactContent(
    artifact: ArtifactItem,
    content: String,
    isHtml: Boolean,
    showCode: Boolean,
    urlOpener: UrlOpener,
    onOpenFile: (() -> Unit)?,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    val card =
        Modifier
            .fillMaxSize()
            .clip(DuagenAIShapeTokens.card)
            .background(scheme.surface)
            .border(LocalDuaGenAISizes.current.strokeThin, teamilyPalette().border, DuagenAIShapeTokens.card)
    if (isHtml && !showCode) {
        Box(modifier = card) {
            ArtifactPage(
                html = content,
                fitWidth = artifact.kind == "slides" || artifact.type.equals("Slides", ignoreCase = true),
                urlOpener = urlOpener,
            )
        }
        return
    }
    if (content.isBlank()) {
        Column(
            modifier = card.padding(spacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.lg, Alignment.CenterVertically),
        ) {
            if (artifact.thumbnailUrl != null) {
                ArtifactThumbnail(
                    artifact = artifact,
                    large = true,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                )
            } else {
                Text(
                    text = stringResource(R.string.artifacts_content_empty),
                    style = DuaGenAITextStyles.supportingText,
                    color = scheme.onSurfaceVariant,
                )
            }
            if (onOpenFile != null) {
                DuaButton(
                    onClick = onOpenFile,
                    variant = DuaButtonVariant.Outline,
                    modifier = Modifier.testTag("artifact_open_file_button"),
                ) {
                    Text(text = stringResource(R.string.artifacts_open_file))
                }
            }
        }
        return
    }
    Box(
        modifier =
            card
                .verticalScroll(rememberScrollState())
                .padding(spacing.lg)
                .testTag("artifact_content"),
    ) {
        SelectionContainer {
            if (isHtml || isCodeArtifact(artifact.kind, artifact.type)) {
                Text(
                    text = content,
                    style = DuaGenAITextStyles.snippet.merge(TeamilyMonoStyle),
                    color = scheme.onSurface,
                    softWrap = false,
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                )
            } else {
                ChatMarkdown(raw = content, urlOpener = urlOpener)
            }
        }
    }
}

/**
 * An HTML canvas as the page it is, locked down by [lockDownArtifactWebView]: no script, file,
 * storage or network. Slides are zoomed out to fit their width ([fitWidth]); pinch zooms any page.
 */
@Composable
private fun ArtifactPage(
    html: String,
    fitWidth: Boolean,
    urlOpener: UrlOpener,
) {
    val currentUrlOpener by rememberUpdatedState(urlOpener)
    AndroidView(
        factory = { context ->
            WebView(context).apply {
                lockDownArtifactWebView(settings)
                settings.builtInZoomControls = true
                settings.displayZoomControls = false
                webViewClient = createArtifactWebViewClient { url -> currentUrlOpener.open(url) }
            }
        },
        update = { webView ->
            webView.settings.useWideViewPort = fitWidth
            webView.settings.loadWithOverviewMode = fitWidth
            // Typing in the field below must not load the page again.
            if (webView.tag != html) {
                webView.tag = html
                webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
            }
        },
        onRelease = { it.destroy() },
        modifier = Modifier.fillMaxSize().testTag("artifact_webview"),
    )
}

/** Cancel and Save under the text while it is edited by hand. */
@Composable
private fun ArtifactEditButtons(
    canSave: Boolean,
    onCancel: () -> Unit,
    onSave: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = spacing.s12),
        horizontalArrangement = Arrangement.spacedBy(spacing.smd),
    ) {
        DuaButton(
            onClick = onCancel,
            variant = DuaButtonVariant.Outline,
            modifier = Modifier.weight(1f).minTouchTarget().testTag("artifact_edit_cancel"),
        ) {
            Text(text = stringResource(R.string.action_cancel))
        }
        DuaButton(
            onClick = onSave,
            enabled = canSave,
            modifier = Modifier.weight(1f).minTouchTarget().testTag("artifact_edit_save"),
        ) {
            Text(text = stringResource(R.string.artifacts_edit_save))
        }
    }
}

/** The pill under a canvas: what should change, and Send. */
@Composable
private fun AskForChangeField(
    value: String,
    onValueChange: (String) -> Unit,
    isSending: Boolean,
    onSend: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val scheme = MaterialTheme.colorScheme
    val palette = teamilyPalette()
    val hint = stringResource(R.string.artifacts_revise_hint)
    val canSend = value.isNotBlank() && !isSending
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = TeamilyShapes.card,
        color = palette.searchFill,
        border = BorderStroke(sizes.strokeThin, palette.border),
    ) {
        Row(
            modifier = Modifier.padding(start = spacing.lg, end = spacing.xxs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                enabled = !isSending,
                maxLines = 4,
                textStyle = DuaGenAITextStyles.chatRowTitle.copy(color = scheme.onSurface),
                cursorBrush = SolidColor(scheme.primary),
                modifier =
                    Modifier
                        .weight(1f)
                        .padding(vertical = spacing.s14)
                        .testTag("artifact_revise_field")
                        .semantics { contentDescription = hint },
                decorationBox = { field ->
                    if (value.isEmpty()) {
                        Text(
                            text = hint,
                            style = DuaGenAITextStyles.chatRowTitle,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                    field()
                },
            )
            IconButton(
                onClick = onSend,
                enabled = canSend,
                modifier = Modifier.minTouchTarget().testTag("artifact_revise_send"),
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(sizes.chipHeight)
                            .clip(CircleShape)
                            .background(if (canSend) scheme.primary else scheme.surfaceVariant),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isSending) {
                        DuaLoadingIndicator(
                            contentDescription = stringResource(R.string.artifacts_revise_sending_cd),
                            color = palette.accentText,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(sizes.iconBase),
                        )
                    } else {
                        Icon(
                            DuaIcons.ArrowUp,
                            contentDescription = stringResource(R.string.artifacts_revise_action),
                            tint = if (canSend) scheme.onPrimary else scheme.onSurfaceVariant,
                            modifier = Modifier.size(sizes.iconBase),
                        )
                    }
                }
            }
        }
    }
}

/** "Version 3 · Today", or "Version 3" when the server gave no time. */
@Composable
private fun versionLabel(version: ArtifactVersionItem): String {
    val name = stringResource(R.string.artifacts_version_label, version.versionNum)
    val isToday =
        remember(version.createdAt) {
            parseIsoTimestamp(version.createdAt)?.let { DateUtils.isToday(it.time) } == true
        }
    val date =
        when {
            version.createdAt.isBlank() -> ""
            isToday -> stringResource(R.string.notifications_today)
            else -> remember(version.createdAt) { formatChatTime(version.createdAt) }
        }
    return listOf(name, date).filter { it.isNotBlank() }.joinToString(stringResource(R.string.meta_separator))
}

/** Every version of a canvas: a tap shows one, Restore makes it the newest again. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ArtifactVersionsSheet(
    versions: List<ArtifactVersionItem>,
    shownId: String?,
    canRestore: Boolean,
    onDismiss: () -> Unit,
    onShow: (String) -> Unit,
    onRestore: (String) -> Unit,
) {
    DuaSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        ArtifactVersionsSheetContent(versions, shownId, canRestore, onDismiss, onShow, onRestore)
    }
}

/** [ArtifactVersionsSheet] without its window, so a test can drive it. */
@Composable
internal fun ArtifactVersionsSheetContent(
    versions: List<ArtifactVersionItem>,
    shownId: String?,
    canRestore: Boolean,
    onDismiss: () -> Unit,
    onShow: (String) -> Unit,
    onRestore: (String) -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    val palette = teamilyPalette()
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = spacing.s20, end = spacing.s20, bottom = spacing.xxl),
    ) {
        SpaceSheetTitle(title = stringResource(R.string.artifacts_versions_title), onDismiss = onDismiss)
        if (versions.isEmpty()) {
            Text(
                text = stringResource(R.string.artifacts_no_versions),
                style = DuaGenAITextStyles.supportingText,
                color = scheme.onSurfaceVariant,
            )
            return@Column
        }
        Column(modifier = Modifier.fillMaxWidth().selectableGroup()) {
            versions.forEachIndexed { index, version ->
                val isShown = version.id == shownId
                val showCd = stringResource(R.string.artifacts_show_version_cd, version.versionNum)
                if (index > 0) DuaDivider()
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .minTouchTarget()
                            .selectable(
                                selected = isShown,
                                role = Role.RadioButton,
                                onClick = { onShow(version.id) },
                            ).semantics { contentDescription = showCd }
                            .padding(vertical = spacing.s12),
                    horizontalArrangement = Arrangement.spacedBy(spacing.s12),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = versionLabel(version),
                            style = DuaGenAITextStyles.chatRowName,
                            color = if (isShown) palette.accentText else scheme.onSurface,
                        )
                        version.promptNote?.takeIf { it.isNotBlank() }?.let { note ->
                            Text(
                                text = note,
                                style = DuaGenAITextStyles.supportingText,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (isShown) {
                        Text(
                            text = stringResource(R.string.artifacts_version_showing),
                            style = DuaGenAITextStyles.pillLabel,
                            color = palette.accentText,
                        )
                    }
                    // The newest one is already what the canvas is.
                    if (index > 0) {
                        DuaButton(
                            onClick = { onRestore(version.id) },
                            variant = DuaButtonVariant.Outline,
                            enabled = canRestore,
                            modifier = Modifier.testTag("artifact_restore_${version.versionNum}"),
                        ) {
                            Text(text = stringResource(R.string.artifacts_restore_version))
                        }
                    }
                }
            }
        }
        if (versions.size > 1) {
            Text(
                text = stringResource(R.string.artifacts_restore_note),
                style = DuaGenAITextStyles.snippet,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(top = spacing.s12),
            )
        }
    }
}

/**
 * The title Rename would save, or null when Save must stay off: the trimmed
 * input must be 1 to 200 characters and differ from the current title.
 */
internal fun artifactRenameTitle(
    input: String,
    current: String,
): String? {
    val trimmed = input.trim()
    return trimmed.takeIf { it.isNotEmpty() && it.length <= 200 && it != current }
}

/**
 * Rename one artifact. Save is enabled for 1 to 200 characters that differ from
 * the current title; the server trims and stores it (`PUT /api/artifacts/:id`).
 */
@Composable
internal fun ArtifactRenameDialog(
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
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .testTag("artifact_rename_field"),
            )
        },
        confirmButton = {
            DuaButton(
                onClick = { next?.let(onConfirm) },
                enabled = next != null,
                modifier =
                    Modifier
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
