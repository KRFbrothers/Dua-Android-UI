package ai.duagenai.design.feature.me.ui

import ai.duagenai.design.core.common.artifactTime
import ai.duagenai.design.core.ui.DuaDivider
import ai.duagenai.design.core.ui.DuaIcons
import ai.duagenai.design.core.common.DuaFeatures
import ai.duagenai.design.R
import ai.duagenai.design.core.model.AgentItem
import ai.duagenai.design.core.model.ArtifactItem
import ai.duagenai.design.core.model.ConversationItem
import ai.duagenai.design.core.ui.Monogram
import ai.duagenai.design.core.data.isOfficialAgentId
import android.content.Intent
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.ui.LocalProfileLook
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.ui.minTouchTarget
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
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
import ai.duagenai.design.core.ui.DuaAvatar
import ai.duagenai.design.core.ui.FlowPage
import ai.duagenai.design.core.common.AGENT_CHAT_ID
import ai.duagenai.design.core.ui.SettingsRow
import ai.duagenai.design.core.common.DUA_AI_TITLE
import ai.duagenai.design.core.common.DUA_AI_PINNED_SUBTITLE
import ai.duagenai.design.core.ui.FilterTabs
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
            title = conversation.title,
            subtitle = conversation.lastMessagePreview,
        )
    }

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
 * Me: the signed-in user's public profile (Dua Warm MeScreen). It opens on top
 * of another screen, so it has a Back button ([onBack]) and no dock. Followers, likes and posts have no backend
 * source yet, so the counts read 0 and the tabs show their empty card.
 */
@Composable
internal fun PublicProfileScreen(
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    displayName: String = "",
    username: String = "",
    agents: List<String> = emptyList(),
    photoPath: String? = null,
    onEditProfile: () -> Unit = {},
    /** Opens the notifications inbox from the bell; null hides the bell. */
    onOpenNotifications: (() -> Unit)? = null,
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
            IconButton(onClick = onBack, modifier = Modifier.testTag("me_back")) {
                Icon(DuaIcons.Back, contentDescription = stringResource(R.string.back))
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onOpenSettings) {
                Icon(Icons.Outlined.Settings, contentDescription = stringResource(R.string.settings_title))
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
            Spacer(Modifier.navigationBarsPadding().height(spacing.lg))
        }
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
