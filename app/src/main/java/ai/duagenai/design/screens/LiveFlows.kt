@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package ai.duagenai.design.screens

import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.DuaAlertDialog
import ai.duagenai.design.core.ui.DuaDivider
import ai.duagenai.design.core.ui.DuaFeatures
import ai.duagenai.design.core.ui.DuaTextField
import ai.duagenai.design.core.ui.imageAltText
import ai.duagenai.design.R
import ai.duagenai.design.core.ui.rememberUrlOpener
import ai.duagenai.design.data.AgentItem
import ai.duagenai.design.data.ApiError
import ai.duagenai.design.data.ImageAltText
import ai.duagenai.design.data.BuildApi
import ai.duagenai.design.duaavatar.Monogram
import ai.duagenai.design.data.BuildPullRequest
import ai.duagenai.design.data.BuildReply
import ai.duagenai.design.data.ImagineApi
import ai.duagenai.design.data.McpDiscoveryResult
import ai.duagenai.design.data.McpToolDiscovery
import ai.duagenai.design.data.McpToolInfo
import ai.duagenai.design.data.RuntimeProbe
import ai.duagenai.design.data.RuntimeStatus
import ai.duagenai.design.data.SkillItem
import ai.duagenai.design.data.TokenStore
import ai.duagenai.design.data.WriteResult
import ai.duagenai.design.data.isOfficialAgentId
import android.content.Intent
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Menu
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import ai.duagenai.design.core.ui.DuaSubScreenTopBar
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.duaavatar.LocalProfileLook
import ai.duagenai.design.core.designsystem.TeamilyMarks
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.teamilyPalette
import kotlinx.coroutines.launch
import ai.duagenai.design.core.ui.minTouchTarget
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.PathEffect
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.ui.DuaSwitchRow
import ai.duagenai.design.core.ui.DuaSwitch
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaChip
import ai.duagenai.design.core.ui.DuaAvatar

/* ============================================================================
 *  Live flows from index (1).html that the nav host did not have yet:
 *  profile stat lists, the public profile, consolidated settings, and the
 *  eight Create screens. Colours are the existing theme, except the eight
 *  Create tiles, which keep the product colours the HTML names for them.
 * ==========================================================================*/

internal data class ProfileListRow(
    val id: String,
    val title: String,
    val subtitle: String,
    val meta: String = "",
)

/**
 * The Profile "Chats" list. No fake conversations: empty until real chats
 * exist, so the screen renders its honest empty state.
 */
internal fun profileChatRows(): List<ProfileListRow> = emptyList()

/**
 * The Profile "Agents" list: the single official pinned agent ([DUA_AI_TITLE])
 * plus the agents the user really made in Create Agent. The sample guild chats
 * that used to fill this list are gone — they were not the user's agents.
 */
internal fun profileAgentRows(created: List<String>): List<ProfileListRow> = buildList {
    add(ProfileListRow(AGENT_CHAT_ID, DUA_AI_TITLE, DUA_AI_PINNED_SUBTITLE))
    created.forEachIndexed { index, line ->
        add(ProfileListRow(madeAgentId(line, index), madeAgentName(line), "Your agent"))
    }
}

/**
 * The Profile "Agents" list from the server roster: user-made agents only, excluding Dua AI.
 */
@JvmName("profileAgentRowsFromServer")
internal fun profileAgentRows(agents: List<AgentItem>): List<ProfileListRow> =
    agents
        .filterNot { it.isOfficial || isOfficialAgentId(it.id) }
        .map { agent ->
            ProfileListRow(
                id = agent.id,
                title = agent.name,
                subtitle = agent.description.ifBlank { "Your agent" },
            )
        }

/**
 * One `madeAgents` line: `name<TAB>shape<TAB>color<TAB>id`. The list stays a
 * newline-separated String so rememberSaveable keeps it as before; a line from
 * before Create Agent (a bare name) still reads back as that name.
 *
 * The id is STABLE: it is chosen once when the agent is made and never
 * depends on the line's position, so deleting one agent cannot hand its
 * transcript / Mute / Pin to the next one. [id] defaults to a fresh one.
 */
internal fun madeAgentLine(
    name: String,
    shapeKey: String,
    colorKey: String,
    id: String = newMadeAgentId(),
): String {
    val clean = name.replace('\t', ' ').replace('\n', ' ').trim()
    return "$clean\t$shapeKey\t$colorKey\t$id"
}

/** A fresh made-agent id. The `u` keeps it apart from legacy `made_agent_<index>` ids. */
internal fun newMadeAgentId(): String =
    MADE_AGENT_PREFIX + "u" + java.util.UUID.randomUUID().toString().replace("-", "").take(12)

/**
 * The stable id of a `madeAgents` line. A line saved before ids existed has
 * none, so it gets the id it always had (`made_agent_<index>`) — deterministic,
 * and [withMadeAgentIds] writes it into the line once, so it never shifts.
 */
internal fun madeAgentId(line: String, index: Int): String =
    line.split('\t').getOrNull(3)?.trim()?.takeIf { it.isNotEmpty() }
        ?: "$MADE_AGENT_PREFIX$index"

/**
 * Migrates a `madeAgents` string: every line without an id gets its derived
 * [madeAgentId] written in. Lines that already carry one are unchanged, so
 * this is idempotent. Run it before any edit that could reorder lines.
 */
internal fun withMadeAgentIds(raw: String): String =
    linesOf(raw).mapIndexed { index, line ->
        val parts = line.split('\t')
        if (parts.getOrNull(3)?.trim().isNullOrEmpty()) {
            madeAgentLine(
                madeAgentName(line),
                madeAgentShapeKey(line).orEmpty(),
                madeAgentColorKey(line).orEmpty(),
                madeAgentId(line, index),
            )
        } else {
            line
        }
    }.joinToString("\n")

/** [raw] without the made agent whose stable id is [id]; other lines untouched. */
internal fun withoutMadeAgent(raw: String, id: String): String =
    linesOf(withMadeAgentIds(raw))
        .filterIndexed { index, line -> madeAgentId(line, index) != id }
        .joinToString("\n")

/** The display name of a `madeAgents` line. */
internal fun madeAgentName(line: String): String = line.substringBefore('\t').trim()

/** The stored shape key of a `madeAgents` line, or null for a bare name. */
internal fun madeAgentShapeKey(line: String): String? =
    line.split('\t').getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }

/** The stored colour key of a `madeAgents` line, or null for a bare name. */
internal fun madeAgentColorKey(line: String): String? =
    line.split('\t').getOrNull(2)?.trim()?.takeIf { it.isNotEmpty() }

/**
 * The Profile "Artifacts" list. The fabrication that invented "New artifact N"
 * entries is gone, so until a real save exists this stays empty.
 */
internal fun profileArtifactRows(): List<ProfileListRow> = emptyList()

internal fun linesOf(raw: String): List<String> =
    raw.split('\n').map { it.trim() }.filter { it.isNotEmpty() }

internal fun plusLine(raw: String, line: String): String =
    if (raw.isBlank()) line else "$raw\n$line"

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
    ChannelRow("whatsapp", "WhatsApp", "Personal number pe Dua AI", false),
    ChannelRow("telegram", "Telegram", "Bot handle se messages", false),
    ChannelRow("slack", "Slack", "Workspace channels me mention", false),
    ChannelRow("email", "Email", "Agent ka apna inbox address", false),
    ChannelRow("web", "Web widget", "Website pe embed chat box", false),
    ChannelRow("api", "Agent API", "Apne apps se direct calls", false),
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
internal fun decodeChannels(raw: String): List<ChannelRow> =
    if (raw.isBlank()) defaultChannels()
    else raw.lineSequence().filter { it.isNotBlank() }.map { line ->
        val p = line.split('\t')
        ChannelRow(
            key = p.getOrElse(0) { "" },
            label = p.getOrElse(1) { "" },
            subtitle = p.getOrElse(2) { "" },
            on = p.getOrElse(3) { "0" } == "1",
        )
    }.filter { it.key.isNotEmpty() }.toList()

internal val DEFAULT_CHANNEL_STATE: String = encodeChannels(defaultChannels())

internal data class LanguageOption(val id: String, val label: String, val subtitle: String)

internal val APP_LANGUAGES = listOf(
    LanguageOption("en", "English", "App aur replies English me"),
    LanguageOption("hi", "Hinglish", "Hindi + English mix"),
    LanguageOption("hi-in", "हिन्दी", "पूरा हिंदी में"),
    LanguageOption("ar", "العربية", "Right-to-left layout"),
    LanguageOption("zh", "中文", "简体中文"),
)

internal data class CreateTile(
    val key: String,
    val title: String,
    val headline: String,
    val subtitle: String,
    val placeholder: String,
    val steps: List<String>,
    /** Product colour from the HTML tile. Null uses the theme's onSurface. */
    val color: Color?,
    val pro: Boolean = false,
)

internal val CREATE_TILES = listOf(
    CreateTile(
        "website", "Website", "Website banao",
        "Landing page, portfolio ya microsite — ek prompt se.",
        "Kaisi website chahiye? Sections, tone aur colour bata do…",
        listOf("Topic aur sections likho", "Rang aur tone chuno", "Page Space mein khulega"),
        TeamilyMarks.tileWebsite,
    ),
    CreateTile(
        "document", "Document", "Document likho",
        "Report, brief ya notes — editable doc ke roop me.",
        "Kis baare me likhna hai? Audience aur length bata do…",
        listOf("Topic aur audience do", "Outline review karo", "Doc library me khul jayega"),
        null,
    ),
    CreateTile(
        "slides", "Slides", "Slides banao",
        "Deck ya pitch — poore slides, template ke saath.",
        "Kitne slides chahiye aur kis topic par?…",
        listOf("Story aur slide count do", "Template choose karo", "Deck preview me khulega"),
        TeamilyMarks.tileSlides,
    ),
    CreateTile(
        "spreadsheet", "Spreadsheet", "Spreadsheet banao",
        "Tables, budget, tracker — formulas ke saath.",
        "Kaunse columns chahiye? Data ka source bata do…",
        listOf("Columns aur rows define karo", "Formulas add karo", "Excel file download hogi"),
        TeamilyMarks.tileSheet,
    ),
    CreateTile(
        "build", "Build", "Code badlo",
        "Apni GitHub repo me change likhwao. PR tum approve karoge.",
        "Repo me kya badalna hai? File ya feature bata do…",
        listOf("Repo (owner/naam) likho", "Dua files padhkar change propose karega", "Tum review karke Create PR dabao"),
        TeamilyMarks.tileSheet,
    ),
    CreateTile(
        "image", "Image", "Image banao",
        "Illustration, banner ya icon — prompt se.",
        "Kya dikhana hai? Style, mood aur ratio bata do…",
        listOf("Scene aur style likho", "Ratio chuno", "Image gallery me milegi"),
        TeamilyMarks.tileImage,
    ),
    CreateTile(
        "video", "Video", "Video banao",
        "Chhote clips — text ya reference image se.",
        "Kya ho raha hai clip me? Camera aur mood bata do…",
        listOf("Prompt ya reference image do", "Duration aur ratio chuno", "Clip render hoke milega"),
        TeamilyMarks.tileVideo,
        pro = true,
    ),
    CreateTile(
        "music", "Music", "Music banao",
        "Songs ya instrumental — genre aur mood se.",
        "Genre, mood aur tempo bata do. Lyrics chahiye?…",
        listOf("Genre aur mood likho", "Instrumental ya vocals?", "Audio file milegi"),
        TeamilyMarks.tileMusic,
    ),
    CreateTile(
        "model", "3D model", "3D model banao",
        "Props aur characters — text ya image se.",
        "Kya banana hai? Style aur detail level bata do…",
        listOf("Object aur style likho", "Polygon budget chuno", "GLB / FBX milega"),
        TeamilyMarks.tileModel,
    ),
)

internal fun createTile(key: String): CreateTile =
    CREATE_TILES.firstOrNull { it.key == key } ?: CREATE_TILES.first()

@Composable
internal fun ProfileListScreen(
    title: String,
    rows: List<ProfileListRow>,
    onBack: () -> Unit,
    onOpenRow: (ProfileListRow) -> Unit,
) {
    FlowPage(title = title, onBack = onBack) {
        if (rows.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = LocalDuaGenAISpacing.current.gutter, vertical = 48.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.flow_empty_title),
                    style = DuaGenAITextStyles.rowTitle,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.height(LocalDuaGenAISpacing.current.xs))
                Text(
                    text = stringResource(R.string.flow_empty_body),
                    style = DuaGenAITextStyles.snippet,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(
                    top = LocalDuaGenAISpacing.current.sm,
                    bottom = LocalDuaGenAISpacing.current.xxl,
                ),
            ) {
                items(rows, key = { it.id }) { row ->
                    SettingsRow(
                        title = row.title,
                        subtitle = if (row.meta.isBlank()) row.subtitle else "${row.subtitle} · ${row.meta}",
                        icon = null,
                        onClick = { onOpenRow(row) },
                    )
                }
            }
        }
    }
}

/**
 * The Me tab: the signed-in user's public profile (Dua Warm MeScreen). A tab
 * screen: no back arrow, the 5-tab dock ([bottomBar]) sits under it with Me
 * selected. Followers, likes and posts have no backend
 * source yet, so the counts read 0 and the tabs show their empty card.
 */
@Composable
internal fun PublicProfileScreen(
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    bottomBar: @Composable () -> Unit = {},
    displayName: String = "",
    username: String = "",
    agents: List<String> = emptyList(),
    photoPath: String? = null,
    onEditProfile: () -> Unit = {},
    onOpenContacts: () -> Unit = {},
    /** Opens the notifications inbox from the bell; null hides the bell. */
    onOpenNotifications: (() -> Unit)? = null,
    /** Opens My Friends (1:1 circle DMs). Null hides the shortcut. */
    onOpenFriends: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    val tabs = listOf(
        stringResource(R.string.public_profile_tab_posts),
        stringResource(R.string.public_profile_tab_favorites),
        stringResource(R.string.public_profile_tab_likes),
    )
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val empty = when (tab) {
        1 -> stringResource(R.string.public_profile_empty_favorites)
        2 -> stringResource(R.string.public_profile_empty_likes)
        else -> stringResource(R.string.public_profile_empty_posts)
    }
    val profileHandle = displayName.ifBlank { username.ifBlank { stringResource(R.string.app_name) } }
    val shareTitle = stringResource(R.string.public_profile_share)
    val editCd = stringResource(R.string.public_profile_edit_cd)
    Column(
        modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.xs, vertical = spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onOpenSettings) {
                Icon(Icons.Filled.Menu, contentDescription = stringResource(R.string.settings_title))
            }
        }
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = spacing.lg, end = spacing.xs, top = spacing.smd),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .minTouchTarget()
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClickLabel = editCd, onClick = onEditProfile),
                    contentAlignment = Alignment.Center,
                ) {
                    val initial = Monogram.initial(displayName)
                    if (photoPath != null || LocalProfileLook.current != null) {
                        // The photo, or the avatar look chosen in Profile: the same face the dock shows.
                        DuaAvatar(
                            photoPath = photoPath,
                            size = sizes.listCardMin,
                            contentDescription = editCd,
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(sizes.listCardMin)
                                .clip(CircleShape)
                                .background(palette.primarySoft)
                                .semantics { contentDescription = editCd },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (initial != null) {
                                Text(
                                    text = initial,
                                    style = DuaGenAITextStyles.screenTitle,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.accentText,
                                )
                            } else {
                                Icon(
                                    Icons.Outlined.Person,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(sizes.iconXxl),
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.width(spacing.lg))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = displayName.ifBlank { stringResource(R.string.profile_not_signed_in) },
                        style = DuaGenAITextStyles.screenTitle,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(spacing.xs))
                    Text(
                        text = stringResource(R.string.app_name),
                        style = DuaGenAITextStyles.snippet,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                // Friends and contacts are hidden for now (DuaFeatures.friends, owner decision 14 Dec 2026).
                if (onOpenFriends != null && DuaFeatures.friends) {
                    IconButton(onClick = onOpenFriends) {
                        Icon(
                            Icons.Outlined.Person,
                            contentDescription = stringResource(R.string.me_contacts_friends),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(sizes.iconBase),
                        )
                    }
                }
                if (DuaFeatures.friends) {
                    IconButton(onClick = onOpenContacts) {
                        Icon(
                            Icons.Outlined.Group,
                            contentDescription = stringResource(R.string.public_profile_contacts_cd),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(sizes.iconBase),
                        )
                    }
                }
                if (onOpenNotifications != null) {
                    IconButton(onClick = onOpenNotifications) {
                        Icon(
                            Icons.Outlined.Notifications,
                            contentDescription = stringResource(R.string.space_notifications_cd),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(sizes.iconBase),
                        )
                    }
                }
                IconButton(
                    onClick = {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, profileHandle)
                        }
                        runCatching {
                            context.startActivity(
                                Intent.createChooser(send, shareTitle).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                    },
                ) {
                    Icon(
                        Icons.Outlined.Share,
                        contentDescription = shareTitle,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(sizes.iconBase),
                    )
                }
            }
            // Follower counts and post tabs are a demo with no real data, hidden for now
            // (DuaFeatures.socialProfile, owner decision 14 Dec 2026).
            if (DuaFeatures.socialProfile) {
                Spacer(Modifier.height(spacing.lg))
                Row(Modifier.fillMaxWidth().padding(horizontal = spacing.lg)) {
                    PublicStat("0", stringResource(R.string.public_profile_following), Modifier.weight(1f))
                    PublicStat("0", stringResource(R.string.public_profile_followers), Modifier.weight(1f))
                    PublicStat("0", stringResource(R.string.public_profile_likes_saves), Modifier.weight(1f))
                }
                Spacer(Modifier.height(spacing.smd))
                FilterTabs(labels = tabs, selectedIndex = tab, onSelect = { tab = it }, fillWidth = true)
                DuaDivider()
                PublicEmptyCard(
                    text = empty,
                    modifier = Modifier.padding(horizontal = spacing.lg, vertical = spacing.lg + spacing.smd),
                )
                DuaDivider(modifier = Modifier.padding(horizontal = spacing.lg))
            }
            Text(
                text = stringResource(R.string.public_profile_agents_heading),
                modifier = Modifier.padding(start = spacing.lg, end = spacing.lg, top = spacing.lg + spacing.smd),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(spacing.md))
            if (agents.isEmpty()) {
                Text(
                    text = stringResource(R.string.public_profile_no_agents),
                    modifier = Modifier.padding(horizontal = spacing.lg),
                    style = DuaGenAITextStyles.snippet,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                agents.forEach { name -> PublicAgentRow(name) }
            }
            Spacer(Modifier.height(spacing.lg))
        }
        bottomBar()
    }
}

@Composable
private fun PublicStat(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = DuaGenAITextStyles.cardTitle.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = label,
            style = DuaGenAITextStyles.snippet,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

/**
 * The profile tab's empty state: a 24dp rounded surface card
 * with a dashed outlineVariant edge.
 */
@Composable
private fun PublicEmptyCard(text: String, modifier: Modifier = Modifier) {
    val sizes = LocalDuaGenAISizes.current
    val shape = TeamilyShapes.sheet
    val edge = MaterialTheme.colorScheme.outlineVariant
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(PublicEmptyCardHeight)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .drawBehind {
                val stroke = sizes.strokeThin.toPx()
                val radius = shape.topStart.toPx(size, this)
                drawRoundRect(
                    color = edge,
                    topLeft = Offset(stroke / 2, stroke / 2),
                    size = Size(size.width - stroke, size.height - stroke),
                    cornerRadius = CornerRadius(radius, radius),
                    style = Stroke(
                        width = stroke,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())),
                    ),
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, style = DuaGenAITextStyles.snippet, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private val PublicEmptyCardHeight = 200.dp

@Composable
private fun PublicAgentRow(name: String) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = sizes.touchTarget)
            .padding(horizontal = spacing.lg, vertical = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DuaAvatar(seed = name, size = sizes.controlButton)
        Spacer(Modifier.width(spacing.s12))
        Text(
            text = name,
            style = DuaGenAITextStyles.cardTitle.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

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

    val rows = listOfNotNull(
        // Rows whose screens are only a demo are hidden for now (DuaFeatures, owner decision 14 Dec 2026).
        if (DuaFeatures.demoConnectors) DirRow("AI & Agent Setup", stringResource(R.string.connectors_title), "Third-party accounts your agents can use", connectorSummary, icon = Icons.Outlined.Extension, onClick = onOpenConnectors) else null,
        DirRow("AI & Agent Setup", "Runtimes", "Python 3.11, Node 20, Chromium", icon = Icons.Outlined.Computer, onClick = onOpenRuntimes),
        DirRow("AI & Agent Setup", "Skill Configuration", icon = Icons.Outlined.Build, onClick = onOpenSkills),
        if (DuaFeatures.noEffectSettings) DirRow("AI & Agent Setup", "Language", trailing = languageLabel, icon = Icons.Outlined.Language, onClick = onOpenLanguage) else null,
        if (DuaFeatures.channels) DirRow("AI & Agent Setup", "Channels for Dua AI", "Where Dua AI can be reached", icon = Icons.AutoMirrored.Outlined.Chat, onClick = onOpenChannels) else null,
        if (DuaFeatures.agentMailApiSites) DirRow("AI & Agent Setup", "Agent API", "Who can reach your agents from outside Dua Gen AI", icon = Icons.Outlined.Api, onClick = onOpenAgentApi) else null,
        if (DuaFeatures.noEffectSettings) DirRow("Preferences & Security", "Show Link Previews", checked = linkPreviews, onClick = { linkPreviews = !linkPreviews }) else null,
        DirRow("Preferences & Security", "Task completion alerts", checked = taskCompletionAlerts, onClick = { onToggleTaskCompletionAlerts(!taskCompletionAlerts) }),
        if (DuaFeatures.noEffectSettings) DirRow("Preferences & Security", "Message folding", trailing = folding, onClick = { folding = if (folding == "Off") "On" else "Off" }) else null,
        DirRow("Profile & Device", "Appearance", trailing = themeLabel, icon = Icons.Filled.DarkMode, onClick = onOpenAppearance),
        if (DuaFeatures.storage) DirRow("Profile & Device", "Storage", trailing = storageLabel, icon = Icons.Outlined.Storage, onClick = onOpenStorage) else null,
        DirRow("Profile & Device", "Notifications", trailing = notificationsLabel, icon = Icons.Outlined.Notifications, onClick = onOpenNotifications),
        // THE one Sign out in the app. Signed out there is nothing to end,
        // so the row is absent and Settings → Sign in is the way in.
        if (signedIn) {
            DirRow(
                "Profile & Device",
                SETTINGS_SIGN_OUT_LABEL,
                "Aap is device se sign out ho jayenge",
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
    DuaTextField(
        value = query,
        onValueChange = { query = it },
        modifier = Modifier
            .fillMaxWidth()
            .then(if (searchFocusRequester != null) Modifier.focusRequester(searchFocusRequester) else Modifier)
            .semantics { contentDescription = settingsSearch },
        singleLine = true,
        placeholder = { Text(settingsSearch) },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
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
        // the Settings screen: each group is a label over one outlined surface
        // card, its rows split by hairline dividers.
        for ((group, groupRows) in visible.groupBy { it.group }) {
            Text(
                text = group,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = spacing.sm, start = spacing.xs),
            )
            Surface(
                shape = TeamilyShapes.sheet,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth(),
            ) {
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
                    contentPadding = PaddingValues(spacing.md),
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
                            modifier = Modifier.size(48.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Outlined.Extension,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp),
                                )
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
 * Runtimes — what the sandbox image ships, and what the two backends say.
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
                TextButton(onClick = { check() }, enabled = !checking) {
                    Text(stringResource(R.string.runtimes_recheck))
                }
            }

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

    val categories = listOf("All", "Personas (${skills.size})", "Built-in (${DEFAULT_ADK_TOOLS.size})", "MCP Servers (${mcpServers.size})")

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
                        val activeCount = enabledIds.size + activeTools.size
                        Surface(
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
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.skills_clear_search_cd))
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
                        selected = selectedCategory == index,
                        onClick = { selectedCategory = index },
                        label = label,
                    )
                }
            }

            // Section 1: Personas (Server Skills)
            if (selectedCategory == 0 || selectedCategory == 1) {
                val matchingSkills = skills.filter {
                    query.isEmpty() || it.title.lowercase().contains(query) || it.summary.lowercase().contains(query)
                }

                if (matchingSkills.isNotEmpty()) {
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
                } else if (selectedCategory == 1 || skills.isEmpty()) {
                    SectionLabel(stringResource(R.string.skills_personas_section))
                    Text(
                        text = stringResource(R.string.agent_skills_empty_title),
                        style = DuaGenAITextStyles.snippet,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = spacing.gutter),
                    )
                }
            }

            // Section 2: Built-in ADK Tools
            if (selectedCategory == 0 || selectedCategory == 2) {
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
                                    .toggleable(
                                        value = on,
                                        role = Role.Switch,
                                        onValueChange = {
                                            activeTools = if (on) activeTools - tool.id else activeTools + tool.id
                                        },
                                    )
                                    .semantics { contentDescription = toolCd },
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
                                    DuaSwitch(checked = on, onCheckedChange = null)
                                }
                            }
                        }
                    }
                }
            }

            // Section 3: Model Context Protocol (MCP) Servers
            if (selectedCategory == 0 || selectedCategory == 3) {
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
                                Icons.Filled.Add,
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
            }

            Note(stringResource(R.string.mcp_configured_note))
        }
    }

    if (showAddMcpDialog) {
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
internal fun CreateKindScreen(
    kind: String,
    onBack: () -> Unit,
    signedIn: Boolean = false,
    onBanao: (suspend (String) -> WriteResult)? = null,
    onOpenLibrary: () -> Unit = {},
    onSignIn: () -> Unit = {},
    imagine: ImagineApi? = null,
    build: BuildApi? = null,
) {
    val spacing = LocalDuaGenAISpacing.current
    val tile = createTile(kind)
    val promptCd = stringResource(R.string.create_prompt_cd, tile.headline)
    val ink = tile.color ?: MaterialTheme.colorScheme.onSurface
    var draft by rememberSaveable(kind) { mutableStateOf("") }
    var busy by remember(kind) { mutableStateOf(false) }
    var error by remember(kind) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    FlowPage(title = tile.title, onBack = onBack) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.gutter, vertical = spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            Text(text = tile.subtitle, style = DuaGenAITextStyles.rowTitle, color = ink)
            DuaTextField(
                value = draft,
                onValueChange = { draft = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = promptCd },
                placeholder = { Text(tile.placeholder) },
                minLines = 4,
            )
            Text(
                text = stringResource(R.string.create_how_it_works),
                style = DuaGenAITextStyles.eyebrow,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val steps = if (kind == "website") {
                listOf(
                    stringResource(R.string.create_website_step_topic),
                    stringResource(R.string.create_website_step_look),
                    stringResource(R.string.create_website_step_space),
                )
            } else if (kind == "slides") {
                listOf(
                    stringResource(R.string.create_slides_step_topic),
                    stringResource(R.string.create_slides_step_look),
                    stringResource(R.string.create_slides_step_space),
                )
            } else {
                tile.steps
            }
            for ((index, step) in steps.withIndex()) {
                Text(
                    text = stringResource(R.string.create_step, index + 1, step),
                    style = DuaGenAITextStyles.snippet,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            if ((kind == "document" || kind == "website" || kind == "slides") && onBanao != null) {
                if (!signedIn) {
                    Text(
                        text = stringResource(
                            when (kind) {
                                "website" -> R.string.create_website_sign_in
                                "slides" -> R.string.create_slides_sign_in
                                else -> R.string.create_document_sign_in
                            },
                        ),
                        style = DuaGenAITextStyles.meta,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    DuaButton(
                        onClick = onSignIn,
                        modifier = Modifier
                            .fillMaxWidth()
                            .sizeIn(minHeight = 48.dp),
                    ) {
                        Text(stringResource(R.string.sign_in_title))
                    }
                } else {
                    val banaoLabel = stringResource(R.string.create_document_banao)
                    DuaButton(
                        onClick = {
                            val topic = draft.trim()
                            if (topic.isEmpty() || busy) return@DuaButton
                            busy = true
                            error = null
                            scope.launch {
                                val result = onBanao(topic)
                                busy = false
                                when (result) {
                                    WriteResult.Success -> onOpenLibrary()
                                    is WriteResult.Failure -> error = result.message
                                }
                            }
                        },
                        enabled = draft.isNotBlank() && !busy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .sizeIn(minHeight = 48.dp)
                            .semantics { contentDescription = banaoLabel },
                    ) {
                        Text(stringResource(if (busy) R.string.create_document_writing else R.string.create_document_banao))
                    }
                    Text(
                        text = error ?: stringResource(R.string.create_document_save_hint),
                        style = DuaGenAITextStyles.meta,
                        color = if (error == null) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                    )
                }
            } else if (kind == "build" && build != null) {
                BuildStudioPanel(
                    request = draft,
                    signedIn = signedIn,
                    build = build,
                    onSignIn = onSignIn,
                )
            } else if (kind == "image" && imagine != null) {
                ImagineStudioPanel(
                    prompt = draft,
                    signedIn = signedIn,
                    imagine = imagine,
                    onOpenLibrary = onOpenLibrary,
                    onSignIn = onSignIn,
                )
            } else if (kind == "video" && imagine != null) {
                ImagineVideoStudioPanel(
                    prompt = draft,
                    signedIn = signedIn,
                    imagine = imagine,
                    onOpenLibrary = onOpenLibrary,
                    onSignIn = onSignIn,
                )
            } else {
                Text(
                    text = stringResource(R.string.create_navigation_only),
                    style = DuaGenAITextStyles.meta,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Build Studio: ask about one repo, review the proposal, then (and only then) create a draft PR. */
@Composable
private fun BuildStudioPanel(
    request: String,
    signedIn: Boolean,
    build: BuildApi,
    onSignIn: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val opener = rememberUrlOpener()
    var repository by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var reply by remember { mutableStateOf<BuildReply?>(null) }
    var pullRequest by remember { mutableStateOf<BuildPullRequest?>(null) }
    val failed = stringResource(R.string.build_failed)
    if (!signedIn) {
        Text(
            text = stringResource(R.string.build_sign_in),
            style = DuaGenAITextStyles.meta,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        DuaButton(onClick = onSignIn, modifier = Modifier.fillMaxWidth().sizeIn(minHeight = 48.dp)) {
            Text(stringResource(R.string.sign_in_title))
        }
        return
    }
    val repoCd = stringResource(R.string.build_repo_cd)
    DuaTextField(
        value = repository,
        onValueChange = { repository = it.trim() },
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = repoCd },
        label = { Text(stringResource(R.string.build_repo_label)) },
        singleLine = true,
        isError = repository.isNotEmpty() && !BuildApi.isValidRepository(repository),
    )
    val askLabel = stringResource(R.string.build_ask)
    DuaButton(
        onClick = {
            val text = request.trim()
            if (text.isEmpty() || busy) return@DuaButton
            busy = true
            error = null
            reply = null
            pullRequest = null
            scope.launch {
                try {
                    reply = build.ask(repository.trim(), text.take(BuildApi.MAX_REQUEST_CHARS))
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    error = (e as? ApiError)?.userMessage ?: failed
                } finally {
                    busy = false
                }
            }
        },
        enabled = request.isNotBlank() && BuildApi.isValidRepository(repository) && !busy,
        modifier = Modifier.fillMaxWidth().sizeIn(minHeight = 48.dp).semantics { contentDescription = askLabel },
    ) {
        Text(stringResource(if (busy) R.string.build_asking else R.string.build_ask))
    }
    reply?.let { current ->
        if (current.text.isNotBlank()) {
            Text(text = current.text, style = DuaGenAITextStyles.snippet, color = MaterialTheme.colorScheme.onSurface)
        }
        current.proposal?.let { proposal ->
            Text(
                text = stringResource(R.string.build_proposal_heading, proposal.title),
                style = DuaGenAITextStyles.rowTitle,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (proposal.summary.isNotBlank()) {
                Text(text = proposal.summary, style = DuaGenAITextStyles.meta, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            for (file in proposal.files) {
                Text(
                    text = stringResource(R.string.build_file_line, file.action, file.path, file.additions, file.deletions),
                    style = DuaGenAITextStyles.meta,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            val done = pullRequest
            if (done == null) {
                DuaButton(
                    onClick = {
                        if (busy) return@DuaButton
                        busy = true
                        error = null
                        scope.launch {
                            try {
                                pullRequest = build.createPullRequest(proposal, proposal.title)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                error = (e as? ApiError)?.userMessage ?: failed
                            } finally {
                                busy = false
                            }
                        }
                    },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth().sizeIn(minHeight = 48.dp),
                ) {
                    Text(stringResource(if (busy) R.string.build_creating_pr else R.string.build_create_pr))
                }
            } else {
                TextButton(onClick = { opener.open(done.url) }, modifier = Modifier.sizeIn(minHeight = 48.dp)) {
                    Text(stringResource(R.string.build_open_pr, "#${done.number}"))
                }
            }
        }
    }
    Text(
        text = error ?: stringResource(R.string.build_hint),
        style = DuaGenAITextStyles.meta,
        color = if (error == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
    )
}

/** Imagine Studio: one tap generates an image; the server also saves it to Artifacts. */
@Composable
private fun ImagineStudioPanel(
    prompt: String,
    signedIn: Boolean,
    imagine: ImagineApi,
    onOpenLibrary: () -> Unit,
    onSignIn: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var picture by remember { mutableStateOf<ImageBitmap?>(null) }
    var picturePrompt by remember { mutableStateOf<String?>(null) }
    val failed = stringResource(R.string.imagine_failed)
    if (!signedIn) {
        Text(
            text = stringResource(R.string.imagine_sign_in),
            style = DuaGenAITextStyles.meta,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        DuaButton(onClick = onSignIn, modifier = Modifier.fillMaxWidth().sizeIn(minHeight = 48.dp)) {
            Text(stringResource(R.string.sign_in_title))
        }
        return
    }
    val label = stringResource(R.string.imagine_generate)
    DuaButton(
        onClick = {
            val text = prompt.trim()
            if (text.isEmpty() || busy) return@DuaButton
            busy = true
            error = null
            scope.launch {
                try {
                    val image = imagine.generateImage(text.take(ImagineApi.MAX_PROMPT_CHARS))
                    val bytes = imagine.download(image.url)
                    val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    if (bitmap == null) {
                        error = failed
                    } else {
                        picture = bitmap.asImageBitmap()
                        picturePrompt = text.take(ImagineApi.MAX_PROMPT_CHARS)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    error = (e as? ApiError)?.userMessage ?: failed
                } finally {
                    busy = false
                }
            }
        },
        enabled = prompt.isNotBlank() && !busy,
        modifier = Modifier
            .fillMaxWidth()
            .sizeIn(minHeight = 48.dp)
            .semantics { contentDescription = label },
    ) {
        Text(stringResource(if (busy) R.string.imagine_generating else R.string.imagine_generate))
    }
    val shown = picture
    if (shown != null) {
        val alt = imageAltText(ImageAltText.resolve(serverAlt = null, prompt = picturePrompt, title = null))
        Image(
            bitmap = shown,
            contentDescription = alt,
            modifier = Modifier.fillMaxWidth(),
            contentScale = ContentScale.Fit,
        )
        TextButton(onClick = onOpenLibrary, modifier = Modifier.sizeIn(minHeight = 48.dp)) {
            Text(stringResource(R.string.imagine_open_library))
        }
    }
    Text(
        text = error ?: stringResource(R.string.imagine_save_hint),
        style = DuaGenAITextStyles.meta,
        color = if (error == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
    )
}

/** Imagine Video Studio: queues video generation via POST /api/imagine/video and polls status. */
@Composable
private fun ImagineVideoStudioPanel(
    prompt: String,
    signedIn: Boolean,
    imagine: ImagineApi,
    onOpenLibrary: () -> Unit,
    onSignIn: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val opener = rememberUrlOpener()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var videoUrl by remember { mutableStateOf<String?>(null) }
    var progress by remember { mutableStateOf<Int?>(null) }
    val failed = stringResource(R.string.create_video_failed)
    if (!signedIn) {
        Text(
            text = stringResource(R.string.imagine_sign_in),
            style = DuaGenAITextStyles.meta,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        DuaButton(onClick = onSignIn, modifier = Modifier.fillMaxWidth().sizeIn(minHeight = 48.dp)) {
            Text(stringResource(R.string.sign_in_title))
        }
        return
    }
    val generateLabel = stringResource(R.string.create_video_generate)
    DuaButton(
        onClick = {
            val text = prompt.trim()
            if (text.isEmpty() || busy) return@DuaButton
            busy = true
            error = null
            videoUrl = null
            progress = 0
            scope.launch {
                try {
                    val job = imagine.generateVideo(text.take(ImagineApi.MAX_PROMPT_CHARS))
                    var currentStatus = imagine.pollVideoStatus(job.jobId)
                    progress = currentStatus.progress
                    var attempts = 0
                    while (
                        currentStatus.videoUrl.isNullOrBlank() &&
                        currentStatus.status !in setOf("succeeded", "completed", "failed", "error") &&
                        attempts < 40
                    ) {
                        attempts += 1
                        delay(currentStatus.pollAfterSeconds.coerceIn(1, 15) * 1000L)
                        currentStatus = imagine.pollVideoStatus(job.jobId)
                        progress = currentStatus.progress
                    }
                    val resolvedUrl = currentStatus.videoUrl
                    if (!resolvedUrl.isNullOrBlank()) {
                        videoUrl = resolvedUrl
                    } else {
                        error = failed
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    error = (e as? ApiError)?.userMessage ?: failed
                } finally {
                    busy = false
                }
            }
        },
        enabled = prompt.isNotBlank() && !busy,
        modifier = Modifier
            .fillMaxWidth()
            .sizeIn(minHeight = 48.dp)
            .semantics { contentDescription = generateLabel },
    ) {
        val label = if (busy) {
            val pct = progress?.takeIf { it > 0 }?.let { " ($it%)" }.orEmpty()
            stringResource(R.string.create_video_generating) + pct
        } else {
            generateLabel
        }
        Text(label)
    }
    videoUrl?.let { url ->
        Text(
            text = stringResource(R.string.create_video_ready),
            style = DuaGenAITextStyles.rowTitle,
            color = MaterialTheme.colorScheme.primary,
        )
        DuaButton(
            onClick = { opener.open(url) },
            modifier = Modifier.fillMaxWidth().sizeIn(minHeight = 48.dp),
        ) {
            Text(stringResource(R.string.create_video_open))
        }
        TextButton(onClick = onOpenLibrary, modifier = Modifier.sizeIn(minHeight = 48.dp)) {
            Text(stringResource(R.string.imagine_open_library))
        }
    }
    Text(
        text = error ?: stringResource(R.string.imagine_save_hint),
        style = DuaGenAITextStyles.meta,
        color = if (error == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
    )
}

@Composable
private fun FlowPage(
    title: String,
    onBack: () -> Unit,
    snackbar: SnackbarHostState? = null,
    content: @Composable () -> Unit,
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { if (snackbar != null) SnackbarHost(snackbar) },
        topBar = {
            DuaSubScreenTopBar(title = title, onBack = onBack)
        },
        content = { inner ->
            Box(Modifier.fillMaxSize().padding(inner)) { content() }
        },
    )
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

@Preview(name = "Profile list — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun ProfileListLight() = DuaGenAITheme(darkTheme = false) {
    ProfileListScreen(
        title = "Chats",
        rows = profileChatRows(),
        onBack = {},
        onOpenRow = {},
    )
}

@Preview(name = "Profile list — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun ProfileListDark() = DuaGenAITheme(darkTheme = true) {
    ProfileListScreen(
        title = "Chats",
        rows = profileChatRows(),
        onBack = {},
        onOpenRow = {},
    )
}

@Preview(name = "Public profile — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun PublicProfileLight() = DuaGenAITheme(darkTheme = false) {
    PublicProfileScreen(onOpenSettings = {})
}

@Preview(name = "Public profile — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun PublicProfileDark() = DuaGenAITheme(darkTheme = true) {
    PublicProfileScreen(onOpenSettings = {})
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

@Preview(name = "Create — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun CreateKindLight() = DuaGenAITheme(darkTheme = false) {
    CreateKindScreen(kind = "image", onBack = {})
}

@Preview(name = "Create — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun CreateKindDark() = DuaGenAITheme(darkTheme = true) {
    CreateKindScreen(kind = "image", onBack = {})
}
