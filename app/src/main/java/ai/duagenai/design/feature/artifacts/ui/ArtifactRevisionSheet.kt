package ai.duagenai.design.feature.artifacts.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.data.artifactSizeLabel
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.TeamilyMonoStyle
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.model.ArtifactItem
import ai.duagenai.design.core.model.ArtifactVersionItem
import ai.duagenai.design.core.network.safeUserMessage
import ai.duagenai.design.core.ui.ChatMarkdown
import ai.duagenai.design.core.ui.DuaAlertDialog
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.DuaLoadingIndicator
import ai.duagenai.design.core.ui.DuaSegment
import ai.duagenai.design.core.ui.DuaSegmentedControl
import ai.duagenai.design.core.ui.DuaSheet
import ai.duagenai.design.core.ui.DuaStatusMessage
import ai.duagenai.design.core.ui.DuaTextButton
import ai.duagenai.design.core.ui.DuaTextField
import ai.duagenai.design.core.ui.UrlOpener
import ai.duagenai.design.core.ui.minTouchTarget
import ai.duagenai.design.core.ui.rememberUrlOpener
import android.util.Log
import android.webkit.WebView
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * Maximum character length persisted in [rememberSaveable] for sheet text fields
 * (~128 KB in UTF-16) so large HTML/document artifacts never trigger Android's
 * Binder TransactionTooLargeException on configuration change.
 */
internal const val MAX_SAVEABLE_TEXT_CHARS = 64 * 1024

internal val BoundedStringSaver: Saver<String, String> =
    Saver(
        save = { value -> if (value.length <= MAX_SAVEABLE_TEXT_CHARS) value else "" },
        restore = { it },
    )

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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
    /** Shares the artifact, receiving the active version's content when loaded and non-blank. */
    onShare: ((String?) -> Unit)? = null,
    /** Opens the chat the artifact came from; null when it has none. */
    onOpenSourceChat: (() -> Unit)? = null,
    /** Asks for the delete confirmation; null hides Delete. */
    onDelete: (() -> Unit)? = null,
    /** Opens explicit user-gesture https:// links tapped inside the HTML preview. */
    urlOpener: UrlOpener = rememberUrlOpener(),
) {
    val spacing = LocalDuaGenAISpacing.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val currentUrlOpener by rememberUpdatedState(urlOpener)
    var versions by remember { mutableStateOf<List<ArtifactVersionItem>>(emptyList()) }
    // Which version's content the viewer shows; null shows the newest.
    var shownVersionId by rememberSaveable(artifact.id) { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var instructionText by rememberSaveable(artifact.id, stateSaver = BoundedStringSaver) { mutableStateOf("") }
    var isSubmitting by remember { mutableStateOf(false) }
    var isEditing by rememberSaveable(artifact.id) { mutableStateOf(false) }
    var draftContent by rememberSaveable(artifact.id, stateSaver = BoundedStringSaver) { mutableStateOf("") }
    var copied by remember(artifact.id) { mutableStateOf(false) }
    var isExpanded by remember(artifact.id) { mutableStateOf(false) }
    // 0 = Code, 1 = Mobile preview, 2 = Desktop preview
    var previewMode by rememberSaveable(artifact.id) { mutableIntStateOf(0) }
    // A failed fetch or revise used to escape the coroutine and take the app
    // down. Both now land here and are shown in the sheet instead.
    var errorText by remember { mutableStateOf<String?>(null) }
    val shown = versions.firstOrNull { it.id == shownVersionId } ?: versions.firstOrNull()
    val activeContent = shown?.content?.takeIf { it.isNotBlank() }

    LaunchedEffect(shown?.id) {
        copied = false
    }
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
        versions =
            try {
                onFetchVersions()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.d("ArtifactRevisionSheet", "Failed to load artifact versions", e)
                errorText = e.safeUserMessage(revisionsFailedText)
                emptyList()
            }
        isLoading = false
    }

    DuaSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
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
                text =
                    stringResource(
                        R.string.artifacts_current_type,
                        artifact.type,
                        artifactSizeLabel(artifact.sizeBytes),
                    ),
                style = DuaGenAITextStyles.meta,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(spacing.lg))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(spacing.smd),
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                DuaButton(
                    variant = DuaButtonVariant.Outline,
                    onClick = {
                        val contentToCopy = activeContent ?: return@DuaButton
                        clipboard.setText(AnnotatedString(contentToCopy))
                        copied = true
                    },
                    enabled = !isLoading && activeContent != null,
                    modifier = Modifier.minTouchTarget().testTag("artifact_copy"),
                ) {
                    Text(text = stringResource(R.string.artifacts_copy_action), style = DuaGenAITextStyles.button)
                }
                onShare?.let { share ->
                    DuaButton(
                        variant = DuaButtonVariant.Outline,
                        onClick = { share(activeContent) },
                        modifier = Modifier.minTouchTarget().testTag("artifact_share"),
                    ) {
                        Text(text = stringResource(R.string.artifacts_action_share), style = DuaGenAITextStyles.button)
                    }
                }
                onOpenSourceChat?.let { openChat ->
                    DuaButton(
                        variant = DuaButtonVariant.Outline,
                        onClick = openChat,
                        modifier = Modifier.minTouchTarget().testTag("artifact_open_source_chat"),
                    ) {
                        Text(
                            text = stringResource(R.string.space_open_source_chat),
                            style = DuaGenAITextStyles.button,
                        )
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
            if (copied) {
                Spacer(modifier = Modifier.height(spacing.xs))
                DuaStatusMessage(
                    text = stringResource(R.string.artifacts_copied),
                    style = DuaGenAITextStyles.meta,
                    color = teamilyPalette().accentText,
                    liveRegionMode = LiveRegionMode.Polite,
                    modifier = Modifier.testTag("artifact_copied"),
                )
            }
            Spacer(modifier = Modifier.height(spacing.smd))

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
                            Text(
                                text = stringResource(R.string.artifacts_action_download),
                                style = DuaGenAITextStyles.button,
                            )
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
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(80.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    DuaLoadingIndicator(
                        contentDescription = stringResource(R.string.artifacts_revisions_loading_cd),
                        color = teamilyPalette().accentText,
                        modifier = Modifier.size(24.dp),
                    )
                }
            } else {
                errorText?.let { message ->
                    DuaStatusMessage(
                        text = message,
                        style = DuaGenAITextStyles.snippet,
                        color = MaterialTheme.colorScheme.error,
                        liveRegionMode = LiveRegionMode.Assertive,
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
                } else if (shown != null) {
                    // The viewer: the chosen version's content (newest by default),
                    // selectable so it can be copied, with manual Edit, Expand, and Website WebView preview.
                    val isHtmlContent = isHtmlArtifact(artifact.kind, artifact.type, shown.content)
                    val isCodeContent = isCodeArtifact(artifact.kind, artifact.type)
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
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (!isEditing && !(isHtmlContent && previewMode != 0)) {
                                DuaTextButton(
                                    onClick = { isExpanded = !isExpanded },
                                    modifier = Modifier.minTouchTarget().testTag("artifact_expand_toggle"),
                                ) {
                                    Text(
                                        text =
                                            stringResource(
                                                if (isExpanded) {
                                                    R.string.artifacts_collapse_action
                                                } else {
                                                    R.string.artifacts_expand_action
                                                },
                                            ),
                                        style = DuaGenAITextStyles.button,
                                    )
                                }
                            }
                            DuaTextButton(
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
                                    text =
                                        stringResource(
                                            if (isEditing) R.string.action_cancel else R.string.artifacts_edit_action,
                                        ),
                                    style = DuaGenAITextStyles.button,
                                )
                            }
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
                            label = { Text(stringResource(R.string.artifacts_edit_label)) },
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
                                            Log.d("ArtifactRevisionSheet", "Failed to save artifact edit", e)
                                            errorText = e.safeUserMessage(editFailedText)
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
                                segments =
                                    listOf(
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
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .height(260.dp)
                                        .clip(DuaGenAITheme.shapes.card)
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.TopCenter,
                            ) {
                                AndroidView(
                                    factory = { context ->
                                        WebView(context).apply {
                                            lockDownArtifactWebView(settings)
                                            webViewClient =
                                                createArtifactWebViewClient { url ->
                                                    currentUrlOpener.open(url)
                                                }
                                        }
                                    },
                                    update = { webView ->
                                        webView.settings.useWideViewPort = desktop
                                        webView.settings.loadWithOverviewMode = desktop
                                        webView.setInitialScale(if (desktop) 50 else 0)
                                        webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
                                    },
                                    modifier =
                                        Modifier
                                            .then(
                                                if (desktop) {
                                                    Modifier.fillMaxWidth()
                                                } else {
                                                    Modifier.widthIn(max = 360.dp).fillMaxWidth()
                                                },
                                            ).height(260.dp)
                                            .testTag("artifact_webview"),
                                )
                            }
                        } else {
                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = if (isExpanded) 520.dp else 240.dp)
                                        .clip(DuaGenAITheme.shapes.card)
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .verticalScroll(rememberScrollState())
                                        .padding(spacing.sm)
                                        .testTag("artifact_content"),
                            ) {
                                SelectionContainer {
                                    if (shown.content.isBlank()) {
                                        Text(
                                            text = stringResource(R.string.artifacts_content_empty),
                                            style = DuaGenAITextStyles.snippet,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    } else if (isHtmlContent || isCodeContent) {
                                        Text(
                                            text = shown.content,
                                            style = DuaGenAITextStyles.snippet.merge(TeamilyMonoStyle),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            softWrap = false,
                                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        )
                                    } else {
                                        ChatMarkdown(
                                            raw = shown.content,
                                            urlOpener = currentUrlOpener,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(spacing.sm))
                    Column(modifier = Modifier.fillMaxWidth().selectableGroup()) {
                        versions.forEachIndexed { idx, version ->
                            val isShown = version.id == shown.id
                            val showCd = stringResource(R.string.artifacts_show_version_cd, version.versionNum)
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .minTouchTarget()
                                        .selectable(
                                            selected = isShown,
                                            role = Role.RadioButton,
                                            onClick = { shownVersionId = version.id },
                                        ).semantics { contentDescription = showCd }
                                        .padding(vertical = spacing.xs),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.artifacts_version_label, version.versionNum),
                                        style = DuaGenAITextStyles.rowTitle,
                                        color =
                                            if (version.id == shown.id) {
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
                                    DuaTextButton(
                                        onClick = {
                                            if (isSubmitting) return@DuaTextButton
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
                                                    Log.d(
                                                        "ArtifactRevisionSheet",
                                                        "Failed to restore artifact version",
                                                        e,
                                                    )
                                                    errorText = e.safeUserMessage(restoreFailedText)
                                                } finally {
                                                    isSubmitting = false
                                                }
                                            }
                                        },
                                        enabled = !isSubmitting,
                                        modifier =
                                            Modifier.minTouchTarget().testTag(
                                                "artifact_restore_${version.versionNum}",
                                            ),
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
            }

            Spacer(modifier = Modifier.height(spacing.lg))
            DuaTextField(
                value = instructionText,
                onValueChange = { instructionText = it },
                modifier = Modifier.fillMaxWidth().testTag("artifact_revise_field"),
                singleLine = false,
                maxLines = 3,
                label = { Text(stringResource(R.string.artifacts_revise_label)) },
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
                DuaTextButton(onClick = onDismiss, modifier = Modifier.minTouchTarget()) {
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
                                Log.d("ArtifactRevisionSheet", "Failed to revise artifact", e)
                                errorText = e.safeUserMessage(reviseFailedText)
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
