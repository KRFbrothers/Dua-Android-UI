package ai.duagenai.design.core.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.LocalGlassSource
import ai.duagenai.design.core.designsystem.TeamilyMonoStyle
import ai.duagenai.design.core.designsystem.teamilyPalette
import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.LocalPinnableContainer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import kotlinx.coroutines.delay

private const val CODE_COPY_RESET_MS = 2_000L

/** Copy for a piece of code: [copied] holds for two seconds after [copy]. */
internal class CodeCopy(
    val copied: Boolean,
    val copy: () -> Unit,
)

@Composable
internal fun rememberCodeCopy(text: String): CodeCopy {
    val context = LocalContext.current
    val clipLabel = stringResource(R.string.chat_code_fallback_label)
    var copied by remember(text) { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(CODE_COPY_RESET_MS)
            copied = false
        }
    }
    return CodeCopy(copied) {
        context
            .getSystemService(ClipboardManager::class.java)
            ?.setPrimaryClip(ClipData.newPlainText(clipLabel, text))
        copied = true
    }
}

/**
 * A reply's code on the whole screen (owner decision 2 Jan 2027): numbered lines that wrap until Wrap lines is turned
 * off, then scroll sideways together. Copy takes the code as written, without the numbers.
 */
@Composable
internal fun CodeViewer(
    language: String,
    code: String,
    onClose: () -> Unit,
) {
    // The code opens from a row of the chat list. A reply can scroll that row away, which would close this page.
    val row = LocalPinnableContainer.current
    DisposableEffect(row) {
        val pin = row?.pin()
        onDispose { pin?.release() }
    }
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    val lines = remember(code) { code.trimEnd('\n').lines() }
    var wrap by rememberSaveable { mutableStateOf(true) }
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val view = LocalView.current
        val lightBars = scheme.background.luminance() > 0.5f
        SideEffect {
            val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = lightBars
                isAppearanceLightNavigationBars = lightBars
            }
        }
        // The chat's glass and text selection belong to the window underneath.
        CompositionLocalProvider(LocalGlassSource provides null) {
            DisableSelection {
                Column(
                    Modifier
                        .fillMaxSize()
                        .background(scheme.background)
                        .safeDrawingPadding()
                        .padding(horizontal = spacing.homeGutter, vertical = spacing.smd)
                        .testTag("code_viewer"),
                    verticalArrangement = Arrangement.spacedBy(spacing.s12),
                ) {
                    CodeViewerTopBar(language, lines.size, onClose)
                    DuaCard(Modifier.fillMaxWidth().weight(1f)) { CodeLines(lines, wrap) }
                    CodeViewerActions(code, wrap) { wrap = it }
                }
            }
        }
    }
}

@Composable
private fun CodeViewerTopBar(
    language: String,
    lineCount: Int,
    onClose: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        horizontalArrangement = Arrangement.spacedBy(LocalDuaGenAISpacing.current.s12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DuaIconButton(
            onClick = onClose,
            contentDescription = stringResource(R.string.chat_code_close_cd),
            modifier = Modifier.testTag("code_viewer_close"),
        ) {
            Icon(DuaIcons.X, contentDescription = null, modifier = Modifier.size(LocalDuaGenAISizes.current.iconLg))
        }
        Column(Modifier.weight(1f)) {
            Text(
                language,
                style = DuaGenAITextStyles.innerTitle,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("code_viewer_language").semantics { heading() },
            )
            Text(
                pluralStringResource(R.plurals.chat_code_lines, lineCount, lineCount),
                style = DuaGenAITextStyles.snippet,
                color = scheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CodeLines(
    lines: List<String>,
    wrap: Boolean,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    val digits = lines.size.toString().length
    val sideways = rememberScrollState()
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .then(if (wrap) Modifier else Modifier.horizontalScroll(sideways))
            .padding(horizontal = spacing.s14, vertical = spacing.s12)
            .testTag("code_viewer_lines"),
        verticalArrangement = Arrangement.spacedBy(spacing.xxs),
    ) {
        lines.forEachIndexed { index, line ->
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.s12)) {
                Text(
                    (index + 1).toString().padStart(digits),
                    style = DuaGenAITextStyles.snippet.merge(TeamilyMonoStyle),
                    color = scheme.onSurfaceVariant,
                    softWrap = false,
                    modifier = Modifier.alignByBaseline().clearAndSetSemantics {},
                )
                Text(
                    line,
                    style = DuaGenAITextStyles.supportingText.merge(TeamilyMonoStyle),
                    color = scheme.onSurface,
                    softWrap = wrap,
                    modifier = Modifier.alignByBaseline(),
                )
            }
        }
    }
}

/** Wrap lines and Copy, side by side in reach of the thumb. */
@Composable
private fun CodeViewerActions(
    code: String,
    wrap: Boolean,
    onWrapChange: (Boolean) -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    val copy = rememberCodeCopy(code)
    val copyCd = stringResource(if (copy.copied) R.string.chat_copied_short else R.string.chat_code_copy_cd)
    Row(horizontalArrangement = Arrangement.spacedBy(spacing.s12)) {
        Surface(
            checked = wrap,
            onCheckedChange = onWrapChange,
            modifier = Modifier.weight(1f).heightIn(min = sizes.touchTarget).testTag("code_viewer_wrap"),
            shape = CircleShape,
            color = if (wrap) palette.accentSoft else Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = BorderStroke(sizes.strokeThin, palette.borderStrong),
        ) {
            Row(
                Modifier.heightIn(min = sizes.touchTarget).padding(horizontal = spacing.s14),
                horizontalArrangement = Arrangement.spacedBy(spacing.smd, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    if (wrap) DuaIcons.Check else DuaIcons.WrapText,
                    contentDescription = null,
                    modifier = Modifier.size(sizes.iconBase),
                )
                Text(stringResource(R.string.chat_code_wrap), style = DuaGenAITextStyles.pillLabel)
            }
        }
        DuaButton(
            onClick = copy.copy,
            modifier =
                Modifier
                    .weight(1f)
                    .heightIn(min = sizes.touchTarget)
                    .testTag("code_viewer_copy")
                    .semantics { contentDescription = copyCd },
        ) {
            Icon(
                if (copy.copied) DuaIcons.Check else DuaIcons.Copy,
                contentDescription = null,
                modifier = Modifier.padding(end = spacing.smd).size(sizes.iconBase),
            )
            Text(stringResource(if (copy.copied) R.string.chat_copied_short else R.string.chat_action_copy))
        }
    }
}
