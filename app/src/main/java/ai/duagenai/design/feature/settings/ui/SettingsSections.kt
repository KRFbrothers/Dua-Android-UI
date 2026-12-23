@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package ai.duagenai.design.feature.settings.ui

import ai.duagenai.design.core.ui.DuaTextButton
import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.DuaAlertDialog
import ai.duagenai.design.core.ui.DuaDivider
import ai.duagenai.design.core.common.DuaFeatures
import ai.duagenai.design.core.ui.DuaTextField
import ai.duagenai.design.R
import ai.duagenai.design.core.model.McpDiscoveryResult
import ai.duagenai.design.core.data.McpToolDiscovery
import ai.duagenai.design.core.model.McpToolInfo
import ai.duagenai.design.core.data.RuntimeProbe
import ai.duagenai.design.core.data.RuntimeStatus
import ai.duagenai.design.core.model.SkillItem
import ai.duagenai.design.core.auth.TokenStore
import androidx.compose.foundation.Image

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Api
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import ai.duagenai.design.core.ui.DuaIcons
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.platform.testTag
import ai.duagenai.design.core.ui.DuaSearchField
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.teamilyPalette
import kotlinx.coroutines.launch
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.ui.DuaSwitchRow
import ai.duagenai.design.core.ui.DuaSwitch
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaChip
import ai.duagenai.design.core.ui.FlowPage
import ai.duagenai.design.core.ui.ListLoad
import ai.duagenai.design.core.ui.ListLoadStatus
import ai.duagenai.design.core.model.Message
import ai.duagenai.design.core.ui.SettingsRow

/* ============================================================================
 *  Live flows from index (1).html that the nav host did not have yet:
 *  profile stat lists, the public profile, consolidated settings, and the
 *  eight Create screens. Colours are the existing theme, except the eight
 *  Create tiles, which keep the product colours the HTML names for them.
 * ==========================================================================*/

internal data class ConnectorRow(
    val key: String,
    val label: String,
    val subtitle: String,
    val connected: Boolean,
)

internal data class CatalogApp(val key: String, val label: String, val subtitle: String)

/**
 * The connectors list a fresh install starts with: every row disconnected.
 *
 * An earlier revision shipped GitHub and Notion with `connected = true`, so a
 * device that had never run an OAuth flow told the user it already had two
 * accounts linked. Nothing in this module can complete an OAuth handshake, so
 * there is no state a fresh install could honestly inherit from the server.
 * The rows are the apps that *can* be added; none of them is live, and the
 * count Settings shows is now `0/5` instead of `2/5`.
 */
internal fun connectorLogoRes(key: String): Pair<Int, Boolean>? = when (key.lowercase()) {
    "chrome" -> DuaIcons.connectorChrome to false
    "gmail" -> DuaIcons.connectorGmail to false
    "calendar", "google_calendar" -> DuaIcons.connectorGoogleCalendar to false
    "drive", "google_drive" -> DuaIcons.connectorGoogleDrive to false
    "linear" -> DuaIcons.connectorLinear to true
    "salesforce", "mark_salesforce" -> DuaIcons.connectorSalesforce to false
    "notion" -> DuaIcons.connectorNotion to true
    "outlook" -> DuaIcons.connectorOutlook to false
    "slack" -> DuaIcons.connectorSlack to false
    else -> null
}

internal fun defaultConnectors(): List<ConnectorRow> = listOf(
    ConnectorRow("github", "GitHub", "Repos, pull requests, issues", false),
    ConnectorRow("notion", "Notion", "Pages and databases", false),
    ConnectorRow("drive", "Google Drive", "Files an agent can read", false),
    ConnectorRow("gmail", "Gmail", "Read and draft mail", false),
    ConnectorRow("slack", "Slack", "Channels and messages", false),
)

internal val CONNECTOR_CATALOG = listOf(
    CatalogApp("figma", "Figma", "Design files and comments"),
    CatalogApp("linear", "Linear", "Issues and projects"),
    CatalogApp("jira", "Jira", "Tickets and sprints"),
    CatalogApp("calendar", "Google Calendar", "Events and availability"),
    CatalogApp("dropbox", "Dropbox", "Files an agent can read"),
    CatalogApp("discord", "Discord", "Servers and channels"),
    CatalogApp("telegram", "Telegram", "Chats and messages"),
    CatalogApp("postgres", "Postgres", "Read-only database access"),
)

internal fun encodeConnectors(rows: List<ConnectorRow>): String =
    rows.joinToString("\n") { "${it.key}\t${it.label}\t${it.subtitle}\t${if (it.connected) 1 else 0}" }

internal fun decodeConnectors(raw: String): List<ConnectorRow> =
    if (raw.isBlank()) defaultConnectors()
    else raw.lineSequence().filter { it.isNotBlank() }.map { line ->
        val p = line.split('\t')
        ConnectorRow(
            key = p.getOrElse(0) { "" },
            label = p.getOrElse(1) { "" },
            subtitle = p.getOrElse(2) { "" },
            connected = p.getOrElse(3) { "0" } == "1",
        )
    }.filter { it.key.isNotEmpty() }.toList()

internal val DEFAULT_CONNECTOR_STATE: String = encodeConnectors(defaultConnectors())

/**
 * One reachable-channel row.
 *
 * The model carries no activity at all: no `whenLabel`, no `unread`, no
 * `fresh` flag. Those three fields used to be part of this class and were
 * filled with invented values ("2m", "18m", 3 unread, 1 unread, 2 unread) on
 * a device that had never received a message. Removing the fields removes the
 * possibility of the fabrication coming back, rather than zeroing it once.
 *
 * `on` is the user's own switch on this device, which is all this screen can
 * honestly report.
 */
internal data class ChannelRow(
    val key: String,
    val label: String,
    val subtitle: String,
    val on: Boolean,
)

/**
 * The channels a fresh install starts with: every one switched off.
 *
 * WhatsApp, Telegram and Agent API used to start `on = true` with invented
 * last-message times and unread badges, so the screen claimed three live
 * channels and six unread messages on a device with no channel connected.
 */
internal fun defaultChannels(): List<ChannelRow> = listOf(
    ChannelRow("whatsapp", "WhatsApp", "Dua Gen AI on your personal number", false),
    ChannelRow("telegram", "Telegram", "Messages through a bot handle", false),
    ChannelRow("slack", "Slack", "Mentions in workspace channels", false),
    ChannelRow("email", "Email", "The agent's own inbox address", false),
    ChannelRow("web", "Web widget", "A chat box embedded in a website", false),
    ChannelRow("api", "Agent API", "Direct calls from your own apps", false),
)

internal fun encodeChannels(rows: List<ChannelRow>): String =
    rows.joinToString("\n") { "${it.key}\t${it.label}\t${it.subtitle}\t${if (it.on) 1 else 0}" }

/**
 * Reads rows written in the current four-field shape and in the older
 * seven-field shape, so a state string saved by a build before the activity
 * fields were dropped still restores instead of resetting. The old
 * `whenLabel`/`unread`/`fresh` columns are read and discarded: their values
 * were invented, so carrying them forward would preserve the lie.
 */
internal fun decodeChannels(raw: String): List<ChannelRow> {
    if (raw.isBlank()) return defaultChannels()
    val own = defaultChannels().associate { it.key to it.subtitle }
    return raw.lineSequence().filter { it.isNotBlank() }.map { line ->
        val p = line.split('\t')
        ChannelRow(
            key = p.getOrElse(0) { "" },
            label = p.getOrElse(1) { "" },
            // The app's own words win over the saved copy, which may be old.
            subtitle = own[p[0]] ?: p.getOrElse(2) { "" },
            on = p.getOrElse(3) { "0" } == "1",
        )
    }.filter { it.key.isNotEmpty() }.toList()
}

internal val DEFAULT_CHANNEL_STATE: String = encodeChannels(defaultChannels())

internal data class LanguageOption(val id: String, val label: String, val subtitle: String)

internal val APP_LANGUAGES = listOf(
    LanguageOption("en", "English", "App and replies in English"),
    LanguageOption("hi", "Hinglish", "Hindi + English mix"),
    LanguageOption("hi-in", "हिन्दी", "पूरा हिंदी में"),
    LanguageOption("ar", "العربية", "Right-to-left layout"),
    LanguageOption("zh", "中文", "简体中文"),
)

/** One Settings directory row; top level because Compose cannot lower a local class used inside a composable lambda. */
private class DirRow(
    val group: String,
    val title: String,
    val subtitle: String = "",
    val trailing: String = "",
    val danger: Boolean = false,
    val checked: Boolean? = null,
    val icon: ImageVector? = null,
    val onClick: () -> Unit = {},
)

@Composable
internal fun SettingsDirectory(
    connectorSummary: String,
    languageLabel: String,
    themeLabel: String,
    storageLabel: String,
    notificationsLabel: String,
    onOpenConnectors: () -> Unit,
    onOpenRuntimes: () -> Unit,
    onOpenSkills: () -> Unit,
    onOpenLanguage: () -> Unit,
    onOpenChannels: () -> Unit,
    onOpenAgentApi: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenStorage: () -> Unit,
    onOpenNotifications: () -> Unit,
    /** Shows the one "Sign out" row. Only true while a session exists. */
    signedIn: Boolean,
    /** Persisted task-completion notification toggle. */
    taskCompletionAlerts: Boolean = true,
    onToggleTaskCompletionAlerts: (Boolean) -> Unit = {},
    /** Confirmed sign-out: the caller ends the server session and goes Home. */
    onSignOut: () -> Unit,
    /** App-bar search icon focuses this field. */
    searchFocusRequester: FocusRequester? = null,
) {
    val spacing = LocalDuaGenAISpacing.current
    var query by rememberSaveable { mutableStateOf("") }
    var linkPreviews by rememberSaveable { mutableStateOf(true) }
    var folding by rememberSaveable { mutableStateOf("Off") }
    var confirmSignOut by rememberSaveable { mutableStateOf(false) }
    val needle = query.trim().lowercase()

    val groupAi = stringResource(R.string.settings_group_ai)
    val groupPreferences = stringResource(R.string.settings_group_preferences)
    val groupProfile = stringResource(R.string.settings_group_profile)
    val rows = listOfNotNull(
        // Rows whose screens are only a demo are hidden for now (DuaFeatures, owner decision 14 Dec 2026).
        if (DuaFeatures.demoConnectors) DirRow(groupAi, stringResource(R.string.connectors_title), "Third-party accounts your agents can use", connectorSummary, icon = Icons.Outlined.Extension, onClick = onOpenConnectors) else null,
        DirRow(groupAi, stringResource(R.string.runtimes_title), stringResource(R.string.runtimes_settings_subtitle), icon = Icons.Outlined.Computer, onClick = onOpenRuntimes),
        DirRow(groupAi, stringResource(R.string.settings_row_skill_config), stringResource(R.string.skill_config_settings_subtitle), icon = Icons.Outlined.Build, onClick = onOpenSkills),
        if (DuaFeatures.noEffectSettings) DirRow(groupAi, "Language", trailing = languageLabel, icon = Icons.Outlined.Language, onClick = onOpenLanguage) else null,
        if (DuaFeatures.channels) DirRow(groupAi, "Channels for Dua Gen AI", "Where Dua Gen AI can be reached", icon = Icons.AutoMirrored.Outlined.Chat, onClick = onOpenChannels) else null,
        if (DuaFeatures.agentMailApiSites) DirRow(groupAi, "Agent API", "Who can reach your agents from outside Dua Gen AI", icon = Icons.Outlined.Api, onClick = onOpenAgentApi) else null,
        if (DuaFeatures.noEffectSettings) DirRow(groupPreferences, "Show Link Previews", checked = linkPreviews, onClick = { linkPreviews = !linkPreviews }) else null,
        DirRow(groupPreferences, stringResource(R.string.settings_row_task_alerts), checked = taskCompletionAlerts, onClick = { onToggleTaskCompletionAlerts(!taskCompletionAlerts) }),
        if (DuaFeatures.noEffectSettings) DirRow(groupPreferences, "Message folding", trailing = folding, onClick = { folding = if (folding == "Off") "On" else "Off" }) else null,
        DirRow(groupProfile, stringResource(R.string.appearance_title), trailing = themeLabel, icon = Icons.Filled.DarkMode, onClick = onOpenAppearance),
        if (DuaFeatures.storage) DirRow(groupProfile, "Storage", trailing = storageLabel, icon = Icons.Outlined.Storage, onClick = onOpenStorage) else null,
        DirRow(groupProfile, stringResource(R.string.notifications_title), trailing = notificationsLabel, icon = Icons.Outlined.Notifications, onClick = onOpenNotifications),
        // THE one Sign out in the app. Signed out there is nothing to end,
        // so the row is absent and Settings → Sign in is the way in.
        if (signedIn) {
            DirRow(
                // Its own card under the groups, with no label.
                "",
                SETTINGS_SIGN_OUT_LABEL,
                stringResource(R.string.settings_sign_out_row_subtitle),
                danger = true,
                icon = Icons.AutoMirrored.Outlined.Logout,
                onClick = { confirmSignOut = true },
            )
        } else {
            null
        },
    )
    val visible = rows.filter { row ->
        needle.isEmpty() ||
            row.group.lowercase().contains(needle) ||
            row.title.lowercase().contains(needle) ||
            row.subtitle.lowercase().contains(needle)
    }

    val settingsSearch = stringResource(R.string.settings_search)
    // Dua-Duet's settings search: the shared search pill.
    DuaSearchField(
        query = query,
        onQueryChange = { query = it },
        placeholder = settingsSearch,
        modifier = Modifier.fillMaxWidth(),
        inputTestTag = "settings_search_input",
        inputModifier = if (searchFocusRequester != null) Modifier.focusRequester(searchFocusRequester) else Modifier,
    )
    if (visible.isEmpty()) {
        Text(
            text = stringResource(R.string.flow_no_match),
            style = DuaGenAITextStyles.rowTitle,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = stringResource(R.string.flow_no_match_hint),
            style = DuaGenAITextStyles.snippet,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    } else {
        // Dua-Duet `SettingsScreen` groups: a grey label over one muted 22dp
        // card (`SettingsDuetCard`), its rows split by hairline dividers.
        for ((group, groupRows) in visible.groupBy { it.group }) {
            if (group.isNotEmpty()) Text(
                text = group,
                style = DuaGenAITextStyles.snippet,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(top = spacing.sm, start = spacing.xs)
                    .semantics { heading() },
            )
            SettingsDuetCard(Modifier.testTag("settings_group_${group.filter { it.isLetter() }.lowercase()}")) {
            Column {
            groupRows.forEachIndexed { index, row ->
            if (index > 0) {
                DuaDivider()
            }
            if (row.checked != null) {
                DuaSwitchRow(
                    title = row.title,
                    checked = row.checked,
                    onCheckedChange = { row.onClick() },
                    contentPadding = PaddingValues(horizontal = spacing.lg, vertical = spacing.s12),
                )
            } else {
                val trailing = row.trailing
                SettingsRow(
                    title = row.title,
                    subtitle = if (trailing.isBlank()) row.subtitle.ifBlank { " " } else {
                        if (row.subtitle.isBlank()) trailing else "${row.subtitle} · $trailing"
                    },
                    icon = row.icon,
                    onClick = row.onClick,
                    titleColor = if (row.danger) MaterialTheme.colorScheme.error else Color.Unspecified,
                )
            }
            }
            }
            }
        }
    }

    if (confirmSignOut) {
        DuaAlertDialog(
            onDismissRequest = { confirmSignOut = false },
            title = { Text(stringResource(R.string.settings_sign_out_title)) },
            text = {
                Text(
                    stringResource(R.string.settings_sign_out_body),
                )
            },
            confirmButton = {
                DuaButton(onClick = {
                    confirmSignOut = false
                    onSignOut()
                }) { Text(SETTINGS_SIGN_OUT_LABEL) }
            },
            dismissButton = {
                DuaButton(variant = DuaButtonVariant.Outline, onClick = { confirmSignOut = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

@Composable
internal fun ConnectorsScreen(
    rows: List<ConnectorRow>,
    onChange: (List<ConnectorRow>) -> Unit,
    onAdd: () -> Unit,
    onBack: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val palette = teamilyPalette()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var confirm by rememberSaveable { mutableStateOf(false) }
    val connected = rows.count { it.connected }
    FlowPage(title = stringResource(R.string.connectors_title), onBack = onBack, snackbar = snackbar) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = spacing.xxl),
        ) {
            Note(stringResource(R.string.connectors_intro))
            if (connected == 0) {
                Note(stringResource(R.string.connectors_none_connected))
            }
            for ((index, row) in rows.withIndex()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.gutter, vertical = spacing.xs),
                    shape = TeamilyShapes.dialog,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .sizeIn(minHeight = 48.dp)
                            .padding(horizontal = spacing.lg, vertical = spacing.md),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, palette.border),
                            modifier = Modifier.size(48.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                val logo = connectorLogoRes(row.key)
                                if (logo != null) {
                                    val (resId, isMono) = logo
                                    Icon(
                                        painter = painterResource(resId),
                                        contentDescription = null,
                                        tint = if (isMono) MaterialTheme.colorScheme.onSurface else Color.Unspecified,
                                        modifier = Modifier.size(22.dp),
                                    )
                                } else {
                                    Icon(
                                        Icons.Outlined.Extension,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                        }
                        Column(
                            Modifier
                                .weight(1f)
                                .padding(horizontal = spacing.md),
                        ) {
                            Text(
                                text = row.label,
                                style = DuaGenAITextStyles.rowTitle,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = row.subtitle,
                                style = DuaGenAITextStyles.snippet,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        val connectLabel = stringResource(
                            if (row.connected) R.string.connectors_connected else R.string.connectors_connect,
                        )
                        Surface(
                            modifier = Modifier
                                .sizeIn(minHeight = 48.dp)
                                .clip(DuaGenAITheme.shapes.pill)
                                .clickable {
                                    onChange(rows.mapIndexed { i, item ->
                                        if (i == index) item.copy(connected = !item.connected) else item
                                    })
                                }
                                .semantics { contentDescription = connectLabel },
                            shape = DuaGenAITheme.shapes.pill,
                            color = if (row.connected) {
                                palette.primarySoft
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.sm),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                            ) {
                                Icon(
                                    if (row.connected) Icons.Outlined.LinkOff else Icons.Outlined.Language,
                                    contentDescription = null,
                                    tint = if (row.connected) palette.primaryInk else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = connectLabel,
                                    style = DuaGenAITextStyles.button,
                                    color = if (row.connected) palette.primaryInk else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }
            SettingsRow(title = stringResource(R.string.connectors_add), subtitle = stringResource(R.string.connectors_add_subtitle), icon = null, onClick = onAdd)
            if (connected > 0) {
                SettingsRow(
                    title = stringResource(R.string.connectors_disconnect_all),
                    subtitle = pluralStringResource(R.plurals.connectors_apps_connected, connected, connected),
                    icon = null,
                    onClick = { confirm = true },
                    titleColor = MaterialTheme.colorScheme.error,
                )
            }
            Note(stringResource(R.string.connectors_device_note))
        }
    }
    if (confirm) {
        DuaAlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text(stringResource(R.string.connectors_disconnect_all_title)) },
            text = {
                Text(
                    pluralStringResource(R.plurals.connectors_disconnect_all_body, connected, connected),
                )
            },
            confirmButton = {
                val snackbarMessage = stringResource(R.string.connectors_disconnected_snackbar)
                val undoLabel = stringResource(R.string.undo)
                DuaButton(variant = DuaButtonVariant.Destructive, onClick = {
                    confirm = false
                    val snapshot = rows
                    onChange(rows.map { it.copy(connected = false) })
                    scope.launch {
                        val result = snackbar.showSnackbar(
                            message = snackbarMessage,
                            actionLabel = undoLabel,
                            duration = SnackbarDuration.Short,
                        )
                        if (result == SnackbarResult.ActionPerformed) onChange(snapshot)
                    }
                }) { Text(stringResource(R.string.connectors_disconnect_all)) }
            },
            dismissButton = {
                DuaButton(variant = DuaButtonVariant.Outline, onClick = { confirm = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

@Composable
internal fun AddConnectorScreen(
    already: Set<String>,
    recentKeys: List<String>,
    onAdd: (CatalogApp) -> Unit,
    onBack: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    var query by rememberSaveable { mutableStateOf("") }
    val needle = query.trim().lowercase()
    val catalog = CONNECTOR_CATALOG.filter { app ->
        needle.isEmpty() || app.label.lowercase().contains(needle) || app.subtitle.lowercase().contains(needle)
    }
    val recent = recentKeys.mapNotNull { key -> catalog.firstOrNull { it.key == key } }
    val rest = catalog.filter { app -> recent.none { it.key == app.key } }
    FlowPage(title = stringResource(R.string.connectors_add), onBack = onBack) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = spacing.xxl),
        ) {
            Note(stringResource(R.string.connectors_add_pick_note))
            DuaTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.gutter),
                singleLine = true,
                placeholder = { Text(stringResource(R.string.connectors_search_apps)) },
            )
            if (recent.isNotEmpty()) {
                SectionLabel(stringResource(R.string.connectors_recently_used))
                for (app in recent) CatalogRow(app, already.contains(app.key)) { onAdd(app) }
            }
            SectionLabel(
                if (recent.isEmpty()) stringResource(R.string.connectors_suggested_apps)
                else stringResource(R.string.connectors_all_apps),
            )
            for (app in rest) CatalogRow(app, already.contains(app.key)) { onAdd(app) }
            Note(stringResource(R.string.connectors_oauth_note))
        }
    }
}

@Composable
private fun CatalogRow(app: CatalogApp, connected: Boolean, onAdd: () -> Unit) {
    SettingsRow(
        title = app.label,
        subtitle = if (connected) stringResource(R.string.connectors_connected) else app.subtitle,
        icon = null,
        onClick = if (connected) null else onAdd,
        enabled = !connected,
    )
}

/**
 * Runtimes — the two backend checks and the optional sandbox information.
 *
 * WHY THIS SCREEN CHANGED
 * -----------------------
 * Every row used to end in `· Ready`, a literal in a string template. Nothing
 * had asked. The screen therefore claimed a healthy environment on a plane, on
 * a dead backend, and on a build pointed at a host that does not exist.
 *
 * The two halves are now kept apart on purpose:
 *
 *  - **Sandbox runtimes** (Python, Node.js, Chromium) are inside the agent's
 *    execution environment. No endpoint reports them and the app cannot see
 *    inside a sandbox, so they carry their documented version and NO status.
 *    [RuntimeStatus.NotReported] is the honest answer, not `Ready`.
 *  - **Backends** (Node API, Python engine) are services the app really calls,
 *    so their status is asked for and shown as the answer that came back.
 */
@Composable
internal fun RuntimesScreen(
    onBack: () -> Unit,
    /** Injected by a test; the real probe by default. */
    probe: RuntimeProbe = remember { RuntimeProbe() },
) {
    val spacing = LocalDuaGenAISpacing.current
    val scope = rememberCoroutineScope()
    var apiStatus by remember { mutableStateOf<RuntimeStatus?>(null) }
    var engineStatus by remember { mutableStateOf<RuntimeStatus?>(null) }
    var checking by remember { mutableStateOf(false) }

    fun check() {
        if (checking) return
        checking = true
        apiStatus = null
        engineStatus = null
        scope.launch {
            // Sequential, not parallel: two cold Cloud Run services at once is
            // the one case where the phone's radio is the bottleneck, and the
            // screen shows both answers together anyway.
            apiStatus = probe.probeApi()
            engineStatus = probe.probeEngine()
            checking = false
        }
    }

    LaunchedEffect(Unit) { check() }

    FlowPage(title = stringResource(R.string.runtimes_title), onBack = onBack) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(bottom = spacing.xxl),
        ) {
            Note(stringResource(R.string.runtimes_intro))

            SectionLabel(stringResource(R.string.runtimes_backends_label))
            Note(stringResource(R.string.runtimes_backends_note))
            BackendRow(
                title = stringResource(R.string.runtimes_api_title),
                subtitle = stringResource(R.string.runtimes_api_subtitle),
                status = apiStatus,
                checking = checking,
            )
            BackendRow(
                title = stringResource(R.string.runtimes_engine_title),
                subtitle = stringResource(R.string.runtimes_engine_subtitle),
                status = engineStatus,
                checking = checking,
            )
            Row(
                Modifier.fillMaxWidth().padding(horizontal = spacing.gutter, vertical = spacing.sm),
                horizontalArrangement = Arrangement.End,
            ) {
                DuaTextButton(onClick = { check() }, enabled = !checking) {
                    Text(stringResource(R.string.runtimes_recheck))
                }
            }

            if (DuaFeatures.runtimeSandbox) {
                SectionLabel(stringResource(R.string.runtimes_sandbox_label))
                SandboxRow(
                    stringResource(R.string.runtimes_python_title),
                    stringResource(R.string.runtimes_python_subtitle),
                    "3.11",
                )
                SandboxRow(
                    stringResource(R.string.runtimes_node_title),
                    stringResource(R.string.runtimes_node_subtitle),
                    "20.x",
                )
                SandboxRow(
                    stringResource(R.string.runtimes_chromium_title),
                    stringResource(R.string.runtimes_chromium_subtitle),
                    "120+",
                )
                Note(stringResource(R.string.runtimes_sandbox_versions_note))
                Note(stringResource(R.string.runtimes_sandbox_note))
            }
        }
    }
}

/**
 * A backend row: its name, what it serves, and the status the probe returned.
 *
 * The status is a separate line rather than a suffix on the subtitle, because a
 * failure sentence ("Ready nahi · supabase fail") is longer than a word and
 * would be truncated inside a one-line subtitle.
 */
@Composable
private fun BackendRow(
    title: String,
    subtitle: String,
    status: RuntimeStatus?,
    checking: Boolean,
) {
    val spacing = LocalDuaGenAISpacing.current
    val (label, detail, tint) = when {
        checking || status == null -> Triple(
            stringResource(R.string.runtimes_checking),
            null,
            MaterialTheme.colorScheme.onSurfaceVariant,
        )
        status is RuntimeStatus.Ready -> Triple(
            stringResource(R.string.runtimes_ready),
            status.detail,
            teamilyPalette().accentText,
        )
        status is RuntimeStatus.NotReady -> Triple(
            stringResource(R.string.runtimes_not_ready),
            status.detail,
            MaterialTheme.colorScheme.error,
        )
        status is RuntimeStatus.Unreachable -> Triple(
            stringResource(R.string.runtimes_unreachable),
            status.detail,
            MaterialTheme.colorScheme.error,
        )
        else -> Triple(
            stringResource(R.string.runtimes_not_reported),
            null,
            MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = spacing.gutter, vertical = spacing.sm)) {
        Text(
            text = title,
            style = DuaGenAITextStyles.rowTitle,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = subtitle,
            style = DuaGenAITextStyles.snippet,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = if (detail.isNullOrBlank()) label else "$label · $detail",
            style = DuaGenAITextStyles.meta,
            color = tint,
        )
    }
}

/**
 * A sandbox runtime row: name, what it is for, and the image's version.
 *
 * No status word. Nothing measures these, and a green `Ready` here was the
 * defect this screen was fixed for.
 */
@Composable
private fun SandboxRow(title: String, subtitle: String, version: String) {
    SettingsRow(
        title = title,
        subtitle = "$subtitle · $version",
        icon = null,
        onClick = null,
        enabled = false,
    )
}

@Composable
internal fun LanguageScreen(
    selectedId: String,
    onSelect: (String) -> Unit,
    onBack: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    FlowPage(title = stringResource(R.string.language_title), onBack = onBack) {
        Column(
            Modifier
                .selectableGroup()
                .verticalScroll(rememberScrollState())
                .padding(bottom = spacing.xxl),
        ) {
            Note(stringResource(R.string.language_note_replies))
            for (option in APP_LANGUAGES) {
                val selected = option.id == selectedId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .sizeIn(minHeight = 48.dp)
                        .selectable(selected = selected, role = Role.RadioButton, onClick = { onSelect(option.id) })
                        .padding(horizontal = spacing.gutter, vertical = spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = selected, onClick = null)
                    Spacer(Modifier.width(spacing.md))
                    Column {
                        Text(option.label, style = DuaGenAITextStyles.rowTitle, color = MaterialTheme.colorScheme.onSurface)
                        Text(option.subtitle, style = DuaGenAITextStyles.snippet, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Note(stringResource(R.string.language_note_rtl))
        }
    }
}

@Composable
internal fun ChannelsScreen(
    rows: List<ChannelRow>,
    onChange: (List<ChannelRow>) -> Unit,
    onBack: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val connectedCount = rows.count { it.on }
    FlowPage(title = stringResource(R.string.channels_title), onBack = onBack) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(bottom = spacing.xxl),
        ) {
            Note(stringResource(R.string.channels_note_intro))
            if (connectedCount == 0) {
                Note(stringResource(R.string.channels_none_connected))
            }
            for (row in rows) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .sizeIn(minHeight = 48.dp)
                        .padding(horizontal = spacing.sm, vertical = spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Filled.DragHandle,
                        contentDescription = stringResource(R.string.flows_reorder_cd, row.label),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(48.dp)
                            .pointerInput(row.key) {
                                var accum = 0f
                                detectDragGesturesAfterLongPress(
                                    onDragEnd = { accum = 0f },
                                    onDragCancel = { accum = 0f },
                                    onDrag = { change, drag ->
                                        change.consume()
                                        accum += drag.y
                                        val step = 56.dp.toPx()
                                        val list = rows
                                        val from = list.indexOfFirst { it.key == row.key }
                                        if (from >= 0 && accum > step && from < list.lastIndex) {
                                            onChange(list.moved(from, from + 1))
                                            accum = 0f
                                        } else if (accum < -step && from > 0) {
                                            onChange(list.moved(from, from - 1))
                                            accum = 0f
                                        }
                                    },
                                )
                            },
                    )
                    Column(Modifier.weight(1f)) {
                        Text(row.label, style = DuaGenAITextStyles.rowTitle, color = MaterialTheme.colorScheme.onSurface)
                        Text(row.subtitle, style = DuaGenAITextStyles.snippet, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    DuaSwitch(
                        checked = row.on,
                        onCheckedChange = { on ->
                            onChange(rows.map { if (it.key == row.key) it.copy(on = on) else it })
                        },
                        contentDescription = row.label,
                    )
                }
            }
            Note(stringResource(R.string.channels_note_unverified))
        }
    }
}

internal data class McpServerItem(
    val id: String,
    val name: String,
    val command: String,
    val transport: String,
    val enabled: Boolean,
    val toolCount: Int,
)

/**
 * The transient outcome of asking one MCP server for its tools.
 *
 * Deliberately NOT saved: a probe is a live fact about a connection, and a
 * restored "Found 7 tools" from a previous session would be a claim about a
 * connection that is no longer open. The COUNT is persisted (in
 * [McpServerItem.toolCount]) because it is the server's own answer; the state
 * of the last attempt is not.
 */
private sealed interface McpProbeState {
    /** The request is in flight. */
    data object Probing : McpProbeState

    /** The server answered with this tool list. May be empty — that is an answer. */
    data class Found(val tools: List<McpToolInfo>) : McpProbeState

    /** The server could not be asked, or answered with an error. */
    data class Failed(val message: String, val retryable: Boolean) : McpProbeState

    /** This transport cannot be probed from the app (a `stdio` child process). */
    data object Unsupported : McpProbeState
}

/**
 * [McpServerItem] is a plain data class, not `Parcelable`/`Serializable`, so
 * `rememberSaveable` cannot put it in the saved-state `Bundle` — doing that
 * throws inside `SaveableStateRegistry` on Activity recreation (rotation,
 * process-death restore, dark-mode toggle).
 *
 * This saver flattens the list to primitives, which the registry can store.
 * The alternative — plain `remember` — would stop the crash but silently drop
 * the user's added/disabled MCP servers on every rotation, so the state is
 * kept and only the encoding changes.
 */
internal val McpServerListSaver: Saver<List<McpServerItem>, Any> = listSaver(
    save = { servers ->
        servers.flatMap { server ->
            listOf(
                server.id,
                server.name,
                server.command,
                server.transport,
                server.enabled.toString(),
                server.toolCount.toString(),
            )
        }
    },
    restore = { flat ->
        flat.chunked(MCP_SERVER_FIELDS).mapNotNull { fields ->
            if (fields.size != MCP_SERVER_FIELDS) return@mapNotNull null
            McpServerItem(
                id = fields[0],
                name = fields[1],
                command = fields[2],
                transport = fields[3],
                enabled = fields[4].toBooleanStrictOrNull() ?: true,
                toolCount = fields[5].toIntOrNull() ?: 0,
            )
        }
    },
)

/** Fields [McpServerListSaver] writes per server; restore chunks by this. */
private const val MCP_SERVER_FIELDS = 6

internal data class AdkBuiltInTool(
    val id: String,
    val name: String,
    val description: String,
    val enabled: Boolean = true,
)

private val DEFAULT_ADK_TOOLS = listOf(
    AdkBuiltInTool("google_search", "Google Search", "Live real-time web search and information retrieval"),
    AdkBuiltInTool("fetch_url", "Web Page Reader", "Extract markdown content from public web pages"),
    AdkBuiltInTool("run_python", "Python Sandbox", "Run dynamic calculations, data transforms and scripts"),
    AdkBuiltInTool("generate_image", "Image Studio", "Generate visuals and edit UI assets from text prompts"),
    AdkBuiltInTool("remember", "Vector Memory", "Persist conversational facts to long-term memory"),
    AdkBuiltInTool("recall", "Memory Recall", "Query relevant user context from past sessions"),
    AdkBuiltInTool("search_documents", "Document Index", "Search workspace reference documents and manuals"),
)

/**
 * The MCP servers a fresh install starts with: none.
 *
 * An earlier revision seeded three servers that do not exist on the device or
 * on any backend — "SQLite Explorer" (`sqlite3 memory.db`), "REA Agents"
 * (`npx rea-agents`) and "WebMCP Hub" (`http://localhost:3000/sse`) — each
 * with an invented tool count (4, 12, 3). Nothing in this module can start a
 * stdio process or reach an SSE endpoint, so a seeded row could only ever be
 * a claim about a connection that was never made. The list now starts empty
 * and only holds servers the user adds themselves.
 */
private val DEFAULT_MCP_SERVERS: List<McpServerItem> = emptyList()

@Composable
internal fun SkillConfigScreen(
    enabledIds: Set<String>,
    onToggle: (String) -> Unit,
    onBack: () -> Unit,
    skills: List<SkillItem> = emptyList(),
    /** Where [skills] stands: no persona count and no "No skills yet" until it is Loaded. */
    load: ListLoad = ListLoad.Loaded,
    onRetry: () -> Unit = {},
    onSignIn: () -> Unit = {},
) {
    val spacing = LocalDuaGenAISpacing.current
    val palette = teamilyPalette()

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableIntStateOf(0) } // 0: All, 1: Personas, 2: Built-in, 3: MCP
    var activeTools by rememberSaveable { mutableStateOf(DEFAULT_ADK_TOOLS.map { it.id }.toSet()) }
    var mcpServers by rememberSaveable(stateSaver = McpServerListSaver) {
        mutableStateOf(DEFAULT_MCP_SERVERS)
    }
    var showAddMcpDialog by rememberSaveable { mutableStateOf(false) }

    val selectedCategoryIndex = if (DuaFeatures.skillConfigMcp) selectedCategory else selectedCategory.coerceAtMost(2)
    val categories = buildList {
        add(stringResource(R.string.skills_tab_all))
        add(if (load == ListLoad.Loaded) stringResource(R.string.skills_tab_personas_count, skills.size) else stringResource(R.string.skills_tab_personas))
        add(stringResource(R.string.skills_tab_built_in, DEFAULT_ADK_TOOLS.size))
        if (DuaFeatures.skillConfigMcp) add("MCP Servers (${mcpServers.size})")
    }

    val query = searchQuery.trim().lowercase()

    // ---- Live tool discovery -------------------------------------------------
    //
    // The tool count on a server row is now something the server TOLD us, not a
    // number this screen invented. `mcpProbes` holds the transient outcome of
    // asking (in flight / found / failed / cannot be probed); the count itself
    // is written back into `mcpServers`, so it survives rotation through
    // [McpServerListSaver] while the probe state does not need to.
    // The token seam is wired here, not left at its anonymous default: an
    // auth-gated MCP server refuses the `initialize` handshake without it, and
    // the failure then looks like a broken server rather than a missing token.
    val discovery = remember { McpToolDiscovery(tokenProvider = TokenStore.provider) }
    val scope = rememberCoroutineScope()
    var mcpProbes by remember { mutableStateOf<Map<String, McpProbeState>>(emptyMap()) }

    fun probe(server: McpServerItem) {
        mcpProbes = mcpProbes + (server.id to McpProbeState.Probing)
        scope.launch {
            val result = discovery.discover(server.transport, server.command)
            mcpProbes = mcpProbes + (
                server.id to when (result) {
                    is McpDiscoveryResult.Found -> McpProbeState.Found(result.tools)
                    is McpDiscoveryResult.Failed -> McpProbeState.Failed(result.message, result.retryable)
                    McpDiscoveryResult.Unsupported -> McpProbeState.Unsupported
                }
                )
            // Only a real answer updates the persisted count. A failure leaves
            // the previous number alone rather than resetting it to zero, which
            // would look like "this server has no tools".
            if (result is McpDiscoveryResult.Found) {
                mcpServers = mcpServers.map {
                    if (it.id == server.id) it.copy(toolCount = result.tools.size) else it
                }
            }
        }
    }

    FlowPage(title = stringResource(R.string.skills_config_title), onBack = onBack) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = spacing.xxl),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            // Hero Status & Summary Card
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.gutter, vertical = spacing.sm),
                shape = TeamilyShapes.lg,
                color = palette.cardSummaryColor,
                border = BorderStroke(1.dp, palette.heroCardBorder),
            ) {
                Column(
                    modifier = Modifier.padding(spacing.md),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        ) {
                            Icon(
                                Icons.Outlined.Tune,
                                contentDescription = null,
                                tint = palette.primaryInk,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = stringResource(R.string.capability_engine_title),
                                style = DuaGenAITextStyles.rowTitle,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        val activeCount = enabledIds.size + (if (DuaFeatures.engineToolSwitches) activeTools.size else 0)
                        if (load == ListLoad.Loaded) Surface(
                            shape = TeamilyShapes.md,
                            color = palette.primarySoft,
                        ) {
                            Text(
                                text = pluralStringResource(R.plurals.capability_active_count, activeCount, activeCount),
                                style = DuaGenAITextStyles.meta,
                                color = palette.primaryInk,
                                modifier = Modifier.padding(horizontal = spacing.sm, vertical = spacing.xxs),
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.capability_engine_body),
                        style = DuaGenAITextStyles.snippet,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Search Bar
            val skillsSearchCd = stringResource(R.string.skills_search_cd)
            DuaTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.gutter)
                    .height(48.dp)
                    .semantics { contentDescription = skillsSearchCd },
                placeholder = { Text(stringResource(R.string.skills_search_hint)) },
                leadingIcon = {
                    Icon(
                        Icons.Filled.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(DuaIcons.Close, contentDescription = stringResource(R.string.skills_clear_search_cd))
                        }
                    }
                },
                singleLine = true,
                shape = TeamilyShapes.dialog,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            )

            // Category Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = spacing.gutter),
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                categories.forEachIndexed { index, label ->
                    DuaChip(
                        selected = selectedCategoryIndex == index,
                        onClick = { selectedCategory = index },
                        label = label,
                    )
                }
            }

            // Section 1: Personas (Server Skills)
            if (selectedCategoryIndex == 0 || selectedCategoryIndex == 1) {
                val matchingSkills = skills.filter {
                    query.isEmpty() || it.title.lowercase().contains(query) || it.summary.lowercase().contains(query)
                }

                if (load != ListLoad.Loaded) {
                    SectionLabel(stringResource(R.string.skills_personas_section))
                    ListLoadStatus(
                        load = load,
                        loadingText = stringResource(R.string.skills_loading),
                        retryContentDescription = stringResource(R.string.skills_retry_cd),
                        onRetry = onRetry,
                        onSignIn = onSignIn,
                        tag = "skills",
                    )
                } else if (matchingSkills.isNotEmpty()) {
                    SectionLabel(stringResource(R.string.skills_personas_section))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = spacing.gutter),
                        verticalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        for (skill in matchingSkills) {
                            val on = skill.id in enabledIds
                            val personaCd = stringResource(R.string.skills_persona_cd, skill.title)
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .toggleable(
                                        value = on,
                                        role = Role.Switch,
                                        onValueChange = { onToggle(skill.id) },
                                    )
                                    .semantics { contentDescription = personaCd },
                                shape = TeamilyShapes.md,
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, if (on) palette.primaryInk.copy(alpha = 0.5f) else palette.border),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .sizeIn(minHeight = 48.dp)
                                        .padding(horizontal = spacing.md, vertical = spacing.sm),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(spacing.md),
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = if (on) palette.primarySoft else MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                Icons.Outlined.SmartToy,
                                                contentDescription = null,
                                                tint = if (on) palette.primaryInk else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    }
                                    Column(Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                                        ) {
                                            Text(
                                                text = skill.title,
                                                style = DuaGenAITextStyles.rowTitle,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            if (on) {
                                                Surface(
                                                    shape = TeamilyShapes.xs,
                                                    color = palette.primarySoft,
                                                ) {
                                                    Text(
                                                        text = stringResource(R.string.capability_active),
                                                        style = DuaGenAITextStyles.meta,
                                                        color = palette.primaryInk,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = skill.summary,
                                            style = DuaGenAITextStyles.snippet,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    DuaSwitch(checked = on, onCheckedChange = null)
                                }
                            }
                        }
                    }
                } else if (selectedCategoryIndex == 1 || skills.isEmpty()) {
                    SectionLabel(stringResource(R.string.skills_personas_section))
                    Text(
                        text = stringResource(if (skills.isEmpty()) R.string.agent_skills_empty_title else R.string.search_empty),
                        style = DuaGenAITextStyles.snippet,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = spacing.gutter),
                    )
                }
            }

            // Section 2: Built-in ADK Tools
            if (selectedCategoryIndex == 0 || selectedCategoryIndex == 2) {
                val matchingTools = DEFAULT_ADK_TOOLS.filter {
                    query.isEmpty() || it.name.lowercase().contains(query) || it.description.lowercase().contains(query)
                }

                if (matchingTools.isNotEmpty()) {
                    SectionLabel("Native Engine Tools")
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = spacing.gutter),
                        verticalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        for (tool in matchingTools) {
                            val on = tool.id in activeTools
                            val toolCd = stringResource(R.string.skills_tool_cd, tool.name)
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(
                                        if (DuaFeatures.engineToolSwitches) {
                                            Modifier
                                                .toggleable(
                                                    value = on,
                                                    role = Role.Switch,
                                                    onValueChange = {
                                                        activeTools = if (on) activeTools - tool.id else activeTools + tool.id
                                                    },
                                                )
                                                .semantics { contentDescription = toolCd }
                                        } else {
                                            Modifier
                                        },
                                    ),
                                shape = TeamilyShapes.md,
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, palette.border),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .sizeIn(minHeight = 48.dp)
                                        .padding(horizontal = spacing.md, vertical = spacing.sm),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(spacing.md),
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                Icons.Outlined.Code,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    }
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            text = tool.name,
                                            style = DuaGenAITextStyles.rowTitle,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = tool.description,
                                            style = DuaGenAITextStyles.snippet,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    if (DuaFeatures.engineToolSwitches) {
                                        DuaSwitch(checked = on, onCheckedChange = null)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Section 3: Model Context Protocol (MCP) Servers
            if (DuaFeatures.skillConfigMcp && (selectedCategoryIndex == 0 || selectedCategoryIndex == 3)) {
                val matchingServers = mcpServers.filter {
                    query.isEmpty() || it.name.lowercase().contains(query) || it.command.lowercase().contains(query)
                }

                SectionLabel("Model Context Protocol (MCP) Servers")
                if (matchingServers.isEmpty()) {
                    Note(
                        if (mcpServers.isEmpty()) stringResource(R.string.mcp_none_configured_hint)
                        else stringResource(R.string.flow_no_match),
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.gutter),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    for (server in matchingServers) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = TeamilyShapes.dialog,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .sizeIn(minHeight = 48.dp)
                                    .padding(horizontal = spacing.md, vertical = spacing.sm),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(spacing.md),
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (server.enabled) palette.primarySoft else MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Outlined.Dns,
                                            contentDescription = null,
                                            tint = if (server.enabled) palette.primaryInk else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }
                                }
                                Column(Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                                    ) {
                                        Text(
                                            text = server.name,
                                            style = DuaGenAITextStyles.rowTitle,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        val probeState = mcpProbes[server.id]
                                        val knownCount = when (probeState) {
                                            is McpProbeState.Found -> probeState.tools.size
                                            else -> server.toolCount
                                        }
                                        if (knownCount > 0) {
                                            Surface(
                                                shape = TeamilyShapes.xs,
                                                color = MaterialTheme.colorScheme.surfaceVariant,
                                            ) {
                                                Text(
                                                    text = pluralStringResource(R.plurals.mcp_tool_count, knownCount, knownCount),
                                                    style = DuaGenAITextStyles.meta,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = stringResource(R.string.mcp_server_command, server.transport.uppercase(), server.command),
                                        style = DuaGenAITextStyles.snippet,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    // The probe outcome, in words. A failure says
                                    // what went wrong; a stdio server says it
                                    // cannot be probed at all. Neither is a
                                    // number we made up.
                                    when (val outcome = mcpProbes[server.id]) {
                                        McpProbeState.Probing -> Text(
                                            text = stringResource(R.string.mcp_probing),
                                            style = DuaGenAITextStyles.meta,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        is McpProbeState.Failed -> Text(
                                            text = outcome.message,
                                            style = DuaGenAITextStyles.meta,
                                            color = MaterialTheme.colorScheme.error,
                                        )
                                        McpProbeState.Unsupported -> Text(
                                            text = stringResource(R.string.mcp_probe_unsupported),
                                            style = DuaGenAITextStyles.meta,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        is McpProbeState.Found -> if (outcome.tools.isEmpty()) {
                                            Text(
                                                text = stringResource(R.string.mcp_tools_none),
                                                style = DuaGenAITextStyles.meta,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        null -> Unit
                                    }
                                }
                                IconButton(
                                    onClick = { probe(server) },
                                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                                ) {
                                    Icon(
                                        Icons.Outlined.Refresh,
                                        contentDescription = stringResource(R.string.mcp_discover_tools),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                DuaSwitch(
                                    checked = server.enabled,
                                    onCheckedChange = { checked ->
                                        mcpServers = mcpServers.map { if (it.id == server.id) it.copy(enabled = checked) else it }
                                    },
                                )
                            }
                        }
                    }

                    // Add MCP Server Action Button
                    val addMcpCd = stringResource(R.string.mcp_dialog_title)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = { showAddMcpDialog = true })
                            .semantics { contentDescription = addMcpCd },
                        shape = TeamilyShapes.dialog,
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, palette.border),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .sizeIn(minHeight = 48.dp)
                                .padding(spacing.md),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                DuaIcons.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(spacing.xs))
                            Text(
                                text = stringResource(R.string.mcp_add_server),
                                style = DuaGenAITextStyles.rowTitle,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
                Note(stringResource(R.string.mcp_configured_note))
            }
        }
    }

    if (DuaFeatures.skillConfigMcp && showAddMcpDialog) {
        var serverName by rememberSaveable { mutableStateOf("") }
        var serverCommand by rememberSaveable { mutableStateOf("") }
        var serverTransport by rememberSaveable { mutableStateOf("stdio") }

        DuaAlertDialog(
            onDismissRequest = { showAddMcpDialog = false },
            title = { Text(stringResource(R.string.mcp_dialog_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    DuaTextField(
                        value = serverName,
                        onValueChange = { serverName = it },
                        label = { Text(stringResource(R.string.mcp_dialog_name_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    DuaTextField(
                        value = serverCommand,
                        onValueChange = { serverCommand = it },
                        label = { Text(stringResource(R.string.mcp_dialog_command_label)) },
                        placeholder = { Text(stringResource(R.string.mcp_dialog_command_placeholder)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                DuaButton(
                    enabled = serverName.isNotBlank() && serverCommand.isNotBlank(),
                    onClick = {
                        val newServer = McpServerItem(
                            id = serverName.lowercase().replace(" ", "-"),
                            name = serverName.trim(),
                            command = serverCommand.trim(),
                            transport = serverTransport,
                            enabled = true,
                            // 0 means "not known yet": the chip is hidden rather
                            // than claiming the server exposes exactly one tool.
                            // [probe] below replaces it with the real count as
                            // soon as the server answers.
                            toolCount = 0,
                        )
                        mcpServers = mcpServers + newServer
                        showAddMcpDialog = false
                        probe(newServer)
                    },
                ) {
                    Text(stringResource(R.string.mcp_dialog_confirm))
                }
            },
            dismissButton = {
                DuaButton(variant = DuaButtonVariant.Outline, onClick = { showAddMcpDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun Note(text: String) {
    val spacing = LocalDuaGenAISpacing.current
    Text(
        text = text,
        style = DuaGenAITextStyles.snippet,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = spacing.gutter, vertical = spacing.sm),
    )
}

@Composable
private fun SectionLabel(text: String) {
    val spacing = LocalDuaGenAISpacing.current
    Text(
        text = text.uppercase(),
        style = DuaGenAITextStyles.eyebrow,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(
            start = spacing.gutter,
            end = spacing.gutter,
            top = spacing.md,
            bottom = spacing.xs,
        ),
    )
}

private fun <T> List<T>.moved(from: Int, to: Int): List<T> {
    if (from !in indices || to !in indices || from == to) return this
    val copy = toMutableList()
    val item = copy.removeAt(from)
    copy.add(to, item)
    return copy
}

@Preview(name = "Connectors — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun ConnectorsLight() = DuaGenAITheme(darkTheme = false) {
    ConnectorsScreen(rows = defaultConnectors(), onChange = {}, onAdd = {}, onBack = {})
}

@Preview(name = "Connectors — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun ConnectorsDark() = DuaGenAITheme(darkTheme = true) {
    ConnectorsScreen(rows = defaultConnectors(), onChange = {}, onAdd = {}, onBack = {})
}

@Preview(name = "Add connector — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun AddConnectorLight() = DuaGenAITheme(darkTheme = false) {
    AddConnectorScreen(already = emptySet(), recentKeys = emptyList(), onAdd = {}, onBack = {})
}

@Preview(name = "Add connector — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun AddConnectorDark() = DuaGenAITheme(darkTheme = true) {
    AddConnectorScreen(already = emptySet(), recentKeys = emptyList(), onAdd = {}, onBack = {})
}

@Preview(name = "Runtimes — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun RuntimesLight() = DuaGenAITheme(darkTheme = false) { RuntimesScreen(onBack = {}) }

@Preview(name = "Runtimes — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun RuntimesDark() = DuaGenAITheme(darkTheme = true) { RuntimesScreen(onBack = {}) }

@Preview(name = "Language — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun LanguageLight() = DuaGenAITheme(darkTheme = false) {
    LanguageScreen(selectedId = "en", onSelect = {}, onBack = {})
}

@Preview(name = "Language — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun LanguageDark() = DuaGenAITheme(darkTheme = true) {
    LanguageScreen(selectedId = "en", onSelect = {}, onBack = {})
}

@Preview(name = "Channels — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun ChannelsLight() = DuaGenAITheme(darkTheme = false) {
    ChannelsScreen(rows = defaultChannels(), onChange = {}, onBack = {})
}

@Preview(name = "Channels — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun ChannelsDark() = DuaGenAITheme(darkTheme = true) {
    ChannelsScreen(rows = defaultChannels(), onChange = {}, onBack = {})
}

@Preview(name = "Skill config — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun SkillConfigLight() = DuaGenAITheme(darkTheme = false) {
    SkillConfigScreen(enabledIds = emptySet(), onToggle = {}, onBack = {})
}

@Preview(name = "Skill config — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun SkillConfigDark() = DuaGenAITheme(darkTheme = true) {
    SkillConfigScreen(enabledIds = emptySet(), onToggle = {}, onBack = {})
}
