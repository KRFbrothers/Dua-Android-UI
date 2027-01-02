package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuagenAIShapeTokens
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.LocalGlassSource
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.ui.DuaEmptyState
import ai.duagenai.design.core.ui.DuaIcons
import ai.duagenai.design.core.ui.FlowPage
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat

/**
 * Quick Actions > Connectors on the whole screen (owner decision 2 Jan 2027). Back goes from Built-in tools to
 * Connectors, then to the chat.
 */
@Composable
internal fun ConnectorsDialog(
    connectors: List<String>,
    load: ConnectorsLoadState,
    onRetry: () -> Unit,
    onSignIn: (() -> Unit)?,
    onClose: () -> Unit,
) {
    var builtInOpen by rememberSaveable { mutableStateOf(false) }
    val onBack = { if (builtInOpen) builtInOpen = false else onClose() }
    Dialog(
        onDismissRequest = onBack,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val view = LocalView.current
        val lightBars = MaterialTheme.colorScheme.background.luminance() > 0.5f
        SideEffect {
            val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = lightBars
                isAppearanceLightNavigationBars = lightBars
            }
        }
        // The chat's glass belongs to the window underneath.
        CompositionLocalProvider(LocalGlassSource provides null) {
            if (builtInOpen) {
                BuiltInToolsPage(onBack = onBack)
            } else {
                ConnectorsPage(
                    connectors = connectors,
                    load = load,
                    onRetry = onRetry,
                    onSignIn = onSignIn,
                    onOpenBuiltIn = { builtInOpen = true },
                    onBack = onBack,
                )
            }
        }
    }
}

/** The connected apps by name, as the server gives them, over the card that opens Built-in tools. */
@Composable
internal fun ConnectorsPage(
    connectors: List<String>,
    load: ConnectorsLoadState,
    onRetry: () -> Unit,
    /** Null hides the signed-out button. */
    onSignIn: (() -> Unit)?,
    onOpenBuiltIn: () -> Unit,
    onBack: () -> Unit,
) {
    PageColumn(title = stringResource(R.string.quick_actions_connectors), onBack = onBack) {
        when (load) {
            ConnectorsLoadState.Idle,
            ConnectorsLoadState.Loading,
            -> {
                ConnectorsSkeleton()
            }

            ConnectorsLoadState.SignedOut -> {
                DuaEmptyState(
                    title = stringResource(R.string.connectors_signed_out_title),
                    body = stringResource(R.string.connectors_signed_out_body),
                    actionLabel = if (onSignIn != null) stringResource(R.string.action_sign_in) else null,
                    onAction = { onSignIn?.invoke() },
                )
            }

            ConnectorsLoadState.Failed -> {
                DuaEmptyState(
                    title = stringResource(R.string.connectors_failed_title),
                    body = stringResource(R.string.connectors_failed_body),
                    actionLabel = stringResource(R.string.action_retry),
                    onAction = onRetry,
                )
            }

            ConnectorsLoadState.Loaded -> {
                if (connectors.isEmpty()) {
                    DuaEmptyState(
                        title = stringResource(R.string.connectors_empty_title),
                        body = stringResource(R.string.connectors_empty_body),
                    )
                } else {
                    PageIntro(stringResource(R.string.connectors_intro))
                    connectors.forEachIndexed { index, name ->
                        if (index > 0) HorizontalDivider(color = teamilyPalette().border)
                        ToolRow(icon = DuaIcons.Plug, title = name)
                    }
                }
            }
        }
        BuiltInToolsCard(onClick = onOpenBuiltIn)
    }
}

/** What Dua can do without any connected app, in plain words. */
@Composable
internal fun BuiltInToolsPage(onBack: () -> Unit) {
    PageColumn(title = stringResource(R.string.connectors_built_in_title), onBack = onBack) {
        PageIntro(stringResource(R.string.connectors_built_in_intro))
        BuiltInTools.forEachIndexed { index, tool ->
            if (index > 0) HorizontalDivider(color = teamilyPalette().border)
            ToolRow(icon = tool.icon, title = stringResource(tool.title), summary = stringResource(tool.summary))
        }
    }
}

private class BuiltInTool(
    val icon: ImageVector,
    @StringRes val title: Int,
    @StringRes val summary: Int,
)

/** The engine's tools; Memory stands for both `remember` and `recall`. */
private val BuiltInTools =
    listOf(
        BuiltInTool(DuaIcons.Search, R.string.connectors_tool_search, R.string.connectors_tool_search_summary),
        BuiltInTool(DuaIcons.Globe, R.string.connectors_tool_web_page, R.string.connectors_tool_web_page_summary),
        BuiltInTool(DuaIcons.Image, R.string.connectors_tool_images, R.string.connectors_tool_images_summary),
        BuiltInTool(
            DuaIcons.Calculator,
            R.string.connectors_tool_calculations,
            R.string.connectors_tool_calculations_summary,
        ),
        BuiltInTool(DuaIcons.Brain, R.string.connectors_tool_memory, R.string.connectors_tool_memory_summary),
        BuiltInTool(DuaIcons.FileText, R.string.connectors_tool_documents, R.string.connectors_tool_documents_summary),
    )

@Composable
private fun PageColumn(
    title: String,
    onBack: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    FlowPage(title = title, onBack = onBack) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = spacing.gutter, end = spacing.gutter, bottom = spacing.xxl),
            content = content,
        )
    }
}

@Composable
private fun PageIntro(text: String) {
    Text(
        text = text,
        style = DuaGenAITextStyles.supportingText,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = LocalDuaGenAISpacing.current.smd),
    )
}

@Composable
private fun ToolRow(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    summary: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val spacing = LocalDuaGenAISpacing.current
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = LocalDuaGenAISizes.current.chatRowMin)
                .padding(vertical = spacing.s12)
                .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(spacing.s12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ToolTile(icon)
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = DuaGenAITextStyles.chatRowName,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (summary != null) {
                Text(
                    text = summary,
                    style = DuaGenAITextStyles.supportingText,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        trailing?.invoke()
    }
}

@Composable
private fun ToolTile(icon: ImageVector) {
    val palette = teamilyPalette()
    val sizes = LocalDuaGenAISizes.current
    Box(
        modifier =
            Modifier
                .size(sizes.spaceTile)
                .clip(DuagenAIShapeTokens.iconTile)
                .background(palette.accentSoft),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = palette.accentText, modifier = Modifier.size(sizes.iconBase))
    }
}

@Composable
private fun BuiltInToolsCard(onClick: () -> Unit) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    Surface(
        onClick = onClick,
        shape = DuagenAIShapeTokens.card,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(sizes.strokeThin, teamilyPalette().border),
        modifier = Modifier.padding(top = spacing.lg).fillMaxWidth().semantics { role = Role.Button },
    ) {
        ToolRow(
            icon = DuaIcons.Package,
            title = stringResource(R.string.connectors_built_in_title),
            summary = stringResource(R.string.connectors_built_in_summary),
            modifier = Modifier.padding(horizontal = spacing.s14),
        ) {
            Icon(
                DuaIcons.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(sizes.iconBase),
            )
        }
    }
}

/** Three rows with the place of the tile and of the name while the apps load. */
@Composable
private fun ConnectorsSkeleton() {
    val sizes = LocalDuaGenAISizes.current
    val spacing = LocalDuaGenAISpacing.current
    val loadingCd = stringResource(R.string.connectors_loading_cd)
    val fill = MaterialTheme.colorScheme.surfaceVariant
    Column(
        Modifier
            .semantics {
                contentDescription = loadingCd
                liveRegion = LiveRegionMode.Polite
            }.testTag("connectors_skeleton"),
    ) {
        listOf(0.4f, 0.55f, 0.3f).forEach { width ->
            Row(
                modifier = Modifier.heightIn(min = sizes.chatRowMin),
                horizontalArrangement = Arrangement.spacedBy(spacing.s12),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(sizes.spaceTile).clip(DuagenAIShapeTokens.iconTile).background(fill))
                Box(Modifier.weight(1f)) {
                    Box(
                        Modifier
                            .fillMaxWidth(width)
                            .height(spacing.s14)
                            .clip(DuagenAIShapeTokens.iconTile)
                            .background(fill),
                    )
                }
            }
        }
    }
}
