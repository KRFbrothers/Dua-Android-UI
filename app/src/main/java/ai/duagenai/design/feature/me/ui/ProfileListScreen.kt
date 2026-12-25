package ai.duagenai.design.feature.me.ui

import ai.duagenai.design.core.common.artifactTime
import ai.duagenai.design.core.ui.DuaIcons
import ai.duagenai.design.R
import ai.duagenai.design.core.model.AgentItem
import ai.duagenai.design.core.model.ArtifactItem
import ai.duagenai.design.core.model.ConversationItem
import ai.duagenai.design.core.ui.Monogram
import ai.duagenai.design.core.data.isOfficialAgentId
import android.content.Intent
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuagenAIShapeTokens
import ai.duagenai.design.core.ui.LocalProfileLook
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.ui.minTouchTarget
import androidx.compose.ui.text.font.FontWeight
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.ui.DuaAvatar
import ai.duagenai.design.core.ui.FlowPage
import ai.duagenai.design.core.common.AGENT_CHAT_ID
import ai.duagenai.design.core.ui.SettingsRow
import ai.duagenai.design.core.common.DUA_AI_TITLE
import ai.duagenai.design.core.common.shownChatTitle
import ai.duagenai.design.core.common.DUA_AI_PINNED_SUBTITLE
import ai.duagenai.design.core.common.MADE_AGENT_PREFIX

internal data class ProfileListRow(
    val id: String,
    val title: String,
    val subtitle: String,
    val meta: String = "",
)

/** The Profile "Chats" list from the real conversation list. */
internal fun profileChatRows(conversations: List<ConversationItem>): List<ProfileListRow> =
    conversations.map { conversation ->
        ProfileListRow(
            id = conversation.id,
            title = shownChatTitle(conversation),
            subtitle = conversation.lastMessagePreview,
        )
    }

/**
 * The Profile "Agents" list: the single official pinned agent ([DUA_AI_TITLE])
 * plus the agents the user really made in Create Agent. The sample guild chats
 * that used to fill this list are gone — they were not the user's agents.
 */
internal fun profileAgentRows(
    created: List<String>,
    fallbackSubtitle: String = "",
): List<ProfileListRow> = buildList {
    add(ProfileListRow(AGENT_CHAT_ID, DUA_AI_TITLE, DUA_AI_PINNED_SUBTITLE))
    created.forEachIndexed { index, line ->
        add(ProfileListRow(madeAgentId(line, index), madeAgentName(line), fallbackSubtitle))
    }
}

/**
 * The Profile "Agents" list from the server roster: user-made agents only, excluding Dua AI.
 */
@JvmName("profileAgentRowsFromServer")
internal fun profileAgentRows(
    agents: List<AgentItem>,
    fallbackSubtitle: String = "",
): List<ProfileListRow> =
    agents
        .filterNot { it.isOfficial || isOfficialAgentId(it.id) }
        .map { agent ->
            ProfileListRow(
                id = agent.id,
                title = agent.name,
                subtitle = agent.description.ifBlank { fallbackSubtitle },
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

/** The Profile "Artifacts" list from the shared Artifacts screen data. */
internal fun profileArtifactRows(artifacts: List<ArtifactItem>): List<ProfileListRow> =
    artifacts.map { artifact ->
        ProfileListRow(
            id = artifact.id,
            title = artifact.title,
            subtitle = artifact.type,
            meta = artifactTime(artifact),
        )
    }

internal fun linesOf(raw: String): List<String> =
    raw.split('\n').map { it.trim() }.filter { it.isNotEmpty() }

internal fun plusLine(raw: String, line: String): String =
    if (raw.isBlank()) line else "$raw\n$line"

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
 * Me: the signed-in user's public profile (Dua Warm MeScreen) and what the app can do. It opens on top
 * of another screen, so it has a Back button ([onBack]) and no dock.
 */
@Composable
internal fun PublicProfileScreen(
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    displayName: String = "",
    username: String = "",
    photoPath: String? = null,
    onEditProfile: () -> Unit = {},
    /** Opens the notifications inbox from the bell; null hides the bell. */
    onOpenNotifications: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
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
            IconButton(onClick = onBack, modifier = Modifier.testTag("me_back")) {
                Icon(
                    DuaIcons.ArrowLeft,
                    contentDescription = stringResource(R.string.back),
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onOpenSettings) {
                Icon(
                    DuaIcons.Settings,
                    contentDescription = stringResource(R.string.settings_title),
                    tint = MaterialTheme.colorScheme.onBackground,
                )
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
                                    DuaIcons.User,
                                    contentDescription = null,
                                    tint = teamilyPalette().accentText,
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
                        modifier = Modifier.semantics { heading() },
                    )
                    Spacer(Modifier.height(spacing.xs))
                    Text(
                        text = stringResource(R.string.app_name),
                        style = DuaGenAITextStyles.snippet,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (onOpenNotifications != null) {
                    IconButton(onClick = onOpenNotifications) {
                        Icon(
                            DuaIcons.Bell,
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
                        DuaIcons.Share2,
                        contentDescription = shareTitle,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(sizes.iconBase),
                    )
                }
            }
            Text(
                text = stringResource(R.string.public_profile_about_heading),
                modifier = Modifier
                    .padding(start = spacing.lg, end = spacing.lg, top = spacing.lg + spacing.smd)
                    .semantics { heading() },
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = stringResource(R.string.public_profile_about_intro),
                modifier = Modifier.padding(horizontal = spacing.lg, vertical = spacing.xs),
                style = DuaGenAITextStyles.snippet,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            aboutItems.forEach { item -> AboutRow(item) }
            Spacer(Modifier.navigationBarsPadding().height(spacing.lg))
        }
    }
}

private data class AboutItem(
    val icon: ImageVector,
    @param:StringRes val title: Int,
    @param:StringRes val body: Int
)

/** What the app can do today. A feature that goes away takes its line here with it. */
private val aboutItems = listOf(
    AboutItem(DuaIcons.MessageSquare, R.string.public_profile_about_chat, R.string.public_profile_about_chat_body),
    AboutItem(DuaIcons.Mic, R.string.public_profile_about_voice, R.string.public_profile_about_voice_body),
    AboutItem(DuaIcons.FileText, R.string.public_profile_about_make, R.string.public_profile_about_make_body),
    AboutItem(DuaIcons.Brain, R.string.public_profile_about_memory, R.string.public_profile_about_memory_body),
    AboutItem(DuaIcons.Calendar, R.string.public_profile_about_schedule, R.string.public_profile_about_schedule_body),
    AboutItem(DuaIcons.Bot, R.string.public_profile_about_agents, R.string.public_profile_about_agents_body)
)

/** One line of "What you can do": it is read, not tapped. */
@Composable
private fun AboutRow(item: AboutItem) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.lg, vertical = spacing.smd)
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(sizes.controlButton)
                .background(palette.primarySoft, DuagenAIShapeTokens.iconTile),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                item.icon,
                contentDescription = null,
                tint = palette.accentText,
                modifier = Modifier.size(sizes.iconBase)
            )
        }
        Spacer(Modifier.width(spacing.s12))
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(item.title),
                style = DuaGenAITextStyles.cardTitle,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = stringResource(item.body),
                style = DuaGenAITextStyles.snippet,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Preview(name = "Profile list — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun ProfileListLight() = DuaGenAITheme(darkTheme = false) {
    ProfileListScreen(
        title = "Chats",
        rows = profileChatRows(emptyList()),
        onBack = {},
        onOpenRow = {},
    )
}

@Preview(name = "Profile list — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun ProfileListDark() = DuaGenAITheme(darkTheme = true) {
    ProfileListScreen(
        title = "Chats",
        rows = profileChatRows(emptyList()),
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
