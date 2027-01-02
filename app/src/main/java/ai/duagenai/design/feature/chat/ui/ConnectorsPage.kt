package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.data.AppConnectorItem
import ai.duagenai.design.core.data.disconnectAppConnector
import ai.duagenai.design.core.data.fetchAppConnectors
import ai.duagenai.design.core.data.startAppConnectorOAuth
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuagenAIShapeTokens
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.LocalGlassSource
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.ui.DuaEmptyState
import ai.duagenai.design.core.ui.DuaIcons
import ai.duagenai.design.core.ui.FlowPage
import ai.duagenai.design.core.ui.minTouchTarget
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import kotlinx.coroutines.launch

/**
 * Quick Actions > Connectors on the whole screen. Shows the 9 real app connectors
 * (Web search built-in, GitHub, Google, Gmail, Drive, Docs, Sheets, Calendar, Slides),
 * any operator-configured MCP servers, and the Built-in tools page.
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
    var appConnectors by remember { mutableStateOf<List<AppConnectorItem>>(emptyList()) }
    var busyAppId by remember { mutableStateOf<String?>(null) }
    var actionError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    val connectErrorMsg = stringResource(R.string.connectors_connect_error)
    val disconnectErrorMsg = stringResource(R.string.connectors_disconnect_error)

    suspend fun refreshAppConnectors() {
        appConnectors =
            try {
                fetchAppConnectors()
            } catch (_: Exception) {
                emptyList()
            }
    }

    LaunchedEffect(load) {
        if (load == ConnectorsLoadState.Loaded) {
            refreshAppConnectors()
        }
    }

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
                    appConnectors = appConnectors,
                    busyAppId = busyAppId,
                    actionError = actionError,
                    load = load,
                    onRetry = {
                        actionError = null
                        onRetry()
                        scope.launch { refreshAppConnectors() }
                    },
                    onSignIn = onSignIn,
                    onConnectApp = { appId ->
                        if (busyAppId == null) {
                            actionError = null
                            busyAppId = appId
                            scope.launch {
                                try {
                                    val authUrl = startAppConnectorOAuth(appId)
                                    if (authUrl.startsWith("https://")) {
                                        uriHandler.openUri(authUrl)
                                    } else {
                                        actionError = connectErrorMsg
                                    }
                                } catch (_: Exception) {
                                    actionError = connectErrorMsg
                                } finally {
                                    busyAppId = null
                                }
                            }
                        }
                    },
                    onDisconnectApp = { appId ->
                        if (busyAppId == null) {
                            actionError = null
                            busyAppId = appId
                            scope.launch {
                                try {
                                    if (disconnectAppConnector(appId)) {
                                        refreshAppConnectors()
                                    } else {
                                        actionError = disconnectErrorMsg
                                    }
                                } catch (_: Exception) {
                                    actionError = disconnectErrorMsg
                                } finally {
                                    busyAppId = null
                                }
                            }
                        }
                    },
                    onOpenBuiltIn = { builtInOpen = true },
                    onBack = onBack,
                )
            }
        }
    }
}

private class AppConnectorSpec(
    val id: String,
    val icon: ImageVector,
    @StringRes val title: Int,
    @StringRes val summary: Int,
    val builtIn: Boolean = false,
)

private val AppConnectorSpecs =
    listOf(
        AppConnectorSpec(
            "web_search",
            DuaIcons.Search,
            R.string.connectors_app_web_search,
            R.string.connectors_app_web_search_summary,
            builtIn = true,
        ),
        AppConnectorSpec(
            "github",
            DuaIcons.Code2,
            R.string.connectors_app_github,
            R.string.connectors_app_github_summary,
        ),
        AppConnectorSpec(
            "google",
            DuaIcons.Globe,
            R.string.connectors_app_google,
            R.string.connectors_app_google_summary,
        ),
        AppConnectorSpec(
            "gmail",
            DuaIcons.AtSign,
            R.string.connectors_app_gmail,
            R.string.connectors_app_gmail_summary,
        ),
        AppConnectorSpec(
            "google_drive",
            DuaIcons.CloudUpload,
            R.string.connectors_app_drive,
            R.string.connectors_app_drive_summary,
        ),
        AppConnectorSpec(
            "google_docs",
            DuaIcons.FileText,
            R.string.connectors_app_docs,
            R.string.connectors_app_docs_summary,
        ),
        AppConnectorSpec(
            "google_sheets",
            DuaIcons.Layers,
            R.string.connectors_app_sheets,
            R.string.connectors_app_sheets_summary,
        ),
        AppConnectorSpec(
            "google_calendar",
            DuaIcons.Calendar,
            R.string.connectors_app_calendar,
            R.string.connectors_app_calendar_summary,
        ),
        AppConnectorSpec(
            "google_slides",
            DuaIcons.Presentation,
            R.string.connectors_app_slides,
            R.string.connectors_app_slides_summary,
        ),
    )

/** The 9 apps with live OAuth status, any MCP servers from the engine, and the Built-in tools card. */
@Composable
internal fun ConnectorsPage(
    connectors: List<String>,
    load: ConnectorsLoadState,
    onRetry: () -> Unit,
    /** Null hides the signed-out button. */
    onSignIn: (() -> Unit)?,
    onOpenBuiltIn: () -> Unit,
    onBack: () -> Unit,
    appConnectors: List<AppConnectorItem> = emptyList(),
    busyAppId: String? = null,
    actionError: String? = null,
    onConnectApp: (String) -> Unit = {},
    onDisconnectApp: (String) -> Unit = {},
) {
    val byId = remember(appConnectors) { appConnectors.associateBy { it.id } }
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
                PageIntro(stringResource(R.string.connectors_intro))
                if (actionError != null) {
                    Text(
                        text = actionError,
                        style = DuaGenAITextStyles.supportingText,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(bottom = LocalDuaGenAISpacing.current.sm),
                    )
                }
                Text(
                    text = stringResource(R.string.connectors_apps_heading),
                    style = DuaGenAITextStyles.eyebrow,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = LocalDuaGenAISpacing.current.sm),
                )
                AppConnectorSpecs.forEachIndexed { index, spec ->
                    if (index > 0) HorizontalDivider(color = teamilyPalette().border)
                    val remote = byId[spec.id]
                    val isBuiltIn = spec.builtIn || remote?.status == "builtin"
                    val isConnected = isBuiltIn || (remote?.status == "connected")
                    val isConfigured = isBuiltIn || (remote?.configured == true)
                    val summaryText =
                        if (!isBuiltIn && isConnected && !remote?.accountLabel.isNullOrBlank()) {
                            "${stringResource(R.string.connectors_status_connected)} · ${remote?.accountLabel}"
                        } else {
                            stringResource(spec.summary)
                        }
                    ToolRow(
                        icon = spec.icon,
                        title = stringResource(spec.title),
                        summary = summaryText,
                        trailing = {
                            when {
                                busyAppId == spec.id -> {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }

                                isBuiltIn -> {
                                    Text(
                                        text = stringResource(R.string.connectors_status_builtin),
                                        style = DuaGenAITextStyles.supportingText,
                                        color = teamilyPalette().accentText,
                                    )
                                }

                                isConnected -> {
                                    TextButton(
                                        onClick = { onDisconnectApp(spec.id) },
                                        modifier = Modifier.minTouchTarget(),
                                    ) {
                                        Text(stringResource(R.string.connectors_action_disconnect))
                                    }
                                }

                                isConfigured -> {
                                    TextButton(
                                        onClick = { onConnectApp(spec.id) },
                                        modifier = Modifier.minTouchTarget(),
                                    ) {
                                        Text(stringResource(R.string.connectors_action_connect))
                                    }
                                }

                                else -> {
                                    Text(
                                        text = stringResource(R.string.connectors_status_setup_needed),
                                        style = DuaGenAITextStyles.supportingText,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        },
                    )
                }
                if (connectors.isNotEmpty()) {
                    HorizontalDivider(
                        color = teamilyPalette().border,
                        modifier = Modifier.padding(top = LocalDuaGenAISpacing.current.md),
                    )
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
