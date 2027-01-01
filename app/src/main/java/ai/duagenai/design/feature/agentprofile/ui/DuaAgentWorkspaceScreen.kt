package ai.duagenai.design.feature.agentprofile.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.common.AGENT_CHAT_ID
import ai.duagenai.design.core.common.DUA_AI_TITLE
import ai.duagenai.design.core.common.formatChatTime
import ai.duagenai.design.core.common.shownChatTitle
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.model.ArtifactItem
import ai.duagenai.design.core.model.ConversationItem
import ai.duagenai.design.core.ui.AgentAvatar
import ai.duagenai.design.core.ui.AgentIcon
import ai.duagenai.design.core.ui.DuaCard
import ai.duagenai.design.core.ui.DuaIconButton
import ai.duagenai.design.core.ui.DuaIcons
import ai.duagenai.design.core.ui.DuaMark
import ai.duagenai.design.core.ui.DuaSearchField
import ai.duagenai.design.core.ui.chatRowSubtitle
import ai.duagenai.design.core.ui.minTouchTarget
import ai.duagenai.design.core.ui.rememberDuaHaptics
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

// ---------------------------------------------------------------------------
// 07  Agent workspace
// ---------------------------------------------------------------------------

enum class AgentWorkspaceDestination { Overview, Artifacts, NextActions }

/**
 * SVG 07 — Agent workspace matching official Teamily AI app parity.
 * The Manage grid has Overview, Artifacts and Next Actions; CHAT section displays active team conversations.
 */
@Composable
fun DuaAgentWorkspaceScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onOpen: (AgentWorkspaceDestination) -> Unit = {},
    agentName: String = DUA_AI_TITLE,
    agentId: String = AGENT_CHAT_ID,
    onAgentHome: () -> Unit = onBack,
    conversations: List<ConversationItem> = emptyList(),
    onOpenConversation: (chatId: String, title: String) -> Unit = { _, _ -> },
    tab: String = "hub",
    /** Opens Edit agent from the hub's pencil and the Overview's "Edit profile". Null hides the one and disables the other. */
    onOpenSettings: (() -> Unit)? = null,
    /** The agent's own avatar. Null on Dua AI keeps its default mark. */
    avatar: String? = null,
    artifacts: List<ArtifactItem>? = emptyList(),
    artifactsLoadError: String? = null,
    onRetryArtifacts: () -> Unit = {},
    onNewArtifact: () -> Unit = {},
    onOpenArtifact: (ArtifactItem) -> Unit = {},
) {
    val c = rememberAgentColors()
    val haptics = rememberDuaHaptics()
    if (tab != "hub") {
        val tabDefs =
            listOf(
                "overview" to stringResource(R.string.agent_overview_title),
                "artifacts" to stringResource(R.string.agent_artifacts_title),
            )
        var activeTab by rememberSaveable(tab) { mutableStateOf(tab) }
        val selectedIndex = tabDefs.indexOfFirst { it.first == activeTab }.coerceAtLeast(0)
        Column(modifier.fillMaxSize().background(c.body)) {
            AgentTop(c, hairline = false) {
                AgentAppBar(stringResource(R.string.agent_workspace_title), c, onBack, center = true) {
                    if (activeTab == "artifacts") {
                        DuaIconButton(
                            onClick = onNewArtifact,
                            contentDescription = stringResource(R.string.agent_artifacts_new),
                            primary = true,
                            modifier =
                                Modifier
                                    .align(Alignment.CenterEnd)
                                    .padding(end = 12.dp)
                                    .testTag("agent_artifacts_new"),
                        ) {
                            Icon(DuaIcons.Plus, contentDescription = null)
                        }
                    }
                }
            }
            SecondaryScrollableTabRow(
                selectedTabIndex = selectedIndex,
                containerColor = c.body,
                contentColor = c.primaryInk,
                edgePadding = 16.dp,
                indicator = {
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(selectedIndex, matchContentSize = false),
                        color = c.primaryInk,
                    )
                },
            ) {
                tabDefs.forEachIndexed { index, (tabKey, label) ->
                    val selected = index == selectedIndex
                    Tab(
                        selected = selected,
                        onClick = {
                            haptics.segmentTick()
                            activeTab = tabKey
                        },
                        selectedContentColor = c.primaryInk,
                        unselectedContentColor = c.ink2,
                        text = {
                            Text(
                                text = label,
                                style =
                                    if (selected) {
                                        DuaGenAITextStyles.filterChip
                                            .copy(fontWeight = FontWeight.SemiBold)
                                    } else {
                                        DuaGenAITextStyles.filterChip
                                    },
                            )
                        },
                    )
                }
            }
            when (activeTab) {
                "artifacts" -> {
                    DuaAgentArtifactsScreen(
                        modifier = Modifier.weight(1f),
                        onBack = onBack,
                        agentName = agentName,
                        artifacts = artifacts,
                        loadError = artifactsLoadError,
                        onRetry = onRetryArtifacts,
                        onNew = onNewArtifact,
                        onOpen = onOpenArtifact,
                        showTopBar = false,
                    )
                }

                else -> {
                    DuaAgentOverviewScreen(
                        modifier = Modifier.weight(1f),
                        onBack = onBack,
                        agentName = agentName,
                        agentId = agentId,
                        conversations = conversations,
                        onOpenConversation = onOpenConversation,
                        showTopBar = false,
                        // AgentItem carries no public URL, so this stays null and
                        // "View public profile" renders disabled instead of dead.
                        publicUrl = null,
                        onEditProfile = onOpenSettings,
                        avatar = avatar,
                    )
                }
            }
        }
        return
    }
    val tapToOpen = stringResource(R.string.home_tap_to_open)
    var query by rememberSaveable { mutableStateOf("") }
    val shown = conversations.filter { query.isBlank() || shownChatTitle(it).contains(query.trim(), ignoreCase = true) }
    Column(modifier.fillMaxSize().background(c.body)) {
        // Dua Warm: Back circle + centred title.
        Box(
            Modifier
                .fillMaxWidth()
                .background(c.topbar)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            DuaIconButton(
                onClick = onBack,
                contentDescription = stringResource(R.string.back),
                modifier = Modifier.align(Alignment.CenterStart),
            ) {
                Icon(
                    DuaIcons.ArrowLeft,
                    contentDescription = null,
                    tint = c.ink,
                    modifier = Modifier.size(LocalDuaGenAISizes.current.iconLg),
                )
            }
            Text(
                stringResource(R.string.agent_workspace_title),
                style = MaterialTheme.typography.titleLarge,
                color = c.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier =
                    Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 56.dp)
                        .semantics { heading() },
            )
            if (onOpenSettings != null) {
                DuaIconButton(
                    onClick = onOpenSettings,
                    contentDescription = stringResource(R.string.agent_settings_title),
                    modifier = Modifier.align(Alignment.CenterEnd),
                ) {
                    Icon(DuaIcons.Pencil, contentDescription = null, tint = c.ink, modifier = Modifier.size(20.dp))
                }
            }
        }
        LazyColumn(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .navigationBarsPadding(),
        ) {
            item(key = "workspace_header") {
                Column {
                    Spacer(Modifier.height(10.dp))
                    DuaCard(Modifier.padding(horizontal = 16.dp).fillMaxWidth()) {
                        Row(
                            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            AgentAvatar(
                                agentId,
                                avatar,
                                size = 44.dp,
                                contentDescription = stringResource(R.string.cd_avatar, agentName),
                            )
                            Column {
                                Text(
                                    agentName,
                                    style = DuaGenAITextStyles.heroTitle,
                                    color = c.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Row(
                                    Modifier.minTouchTarget().clickable(role = Role.Button, onClick = onAgentHome),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        stringResource(R.string.agent_workspace_home_link),
                                        style = DuaGenAITextStyles.button,
                                        color = c.primaryInk,
                                    )
                                    AgentIcon("arrow_up_right", 14.dp, c.primaryInk)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        stringResource(R.string.agent_workspace_manage),
                        style = DuaGenAITextStyles.kicker,
                        color = c.ink2,
                        modifier =
                            Modifier
                                .padding(start = 16.dp)
                                .semantics { heading() },
                    )
                    Spacer(Modifier.height(5.dp))
                    val tiles =
                        listOf(
                            Triple(
                                "bars",
                                stringResource(R.string.agent_overview_title),
                                AgentWorkspaceDestination.Overview,
                            ),
                            Triple(
                                "layers",
                                stringResource(R.string.agent_artifacts_title),
                                AgentWorkspaceDestination.Artifacts,
                            ),
                            Triple(
                                "check",
                                stringResource(R.string.next_actions_title),
                                AgentWorkspaceDestination.NextActions,
                            ),
                        )
                    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (rowTiles in tiles.chunked(3)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                for ((icon, label, dest) in rowTiles) {
                                    DuaCard(Modifier.weight(1f), onClick = { onOpen(dest) }) {
                                        Column(
                                            Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 72.dp)
                                                .padding(horizontal = 4.dp, vertical = 10.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement =
                                                Arrangement
                                                    .spacedBy(6.dp, Alignment.CenterVertically),
                                        ) {
                                            AgentIcon(icon, 24.dp, c.primaryInk)
                                            Text(
                                                label,
                                                style = DuaGenAITextStyles.sectionLabel,
                                                color = c.ink,
                                                textAlign = TextAlign.Center,
                                                maxLines = 2,
                                            )
                                        }
                                    }
                                }
                                // Keep tile widths equal on a short last row.
                                repeat(3 - rowTiles.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                        Text(
                            stringResource(R.string.agent_workspace_chat),
                            style = DuaGenAITextStyles.kicker,
                            color = c.ink2,
                        )
                        Text(
                            conversations.size.toString(),
                            style = DuaGenAITextStyles.meta,
                            color = c.ink2,
                            modifier = Modifier.align(Alignment.TopEnd),
                        )
                    }
                    Spacer(Modifier.height(5.dp))
                    DuaSearchField(
                        query = query,
                        onQueryChange = { query = it },
                        placeholder = stringResource(R.string.home_search_placeholder),
                        modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
                    )
                    Spacer(Modifier.height(6.dp))
                }
            }
            if (shown.isEmpty()) {
                item(key = "workspace_empty") {
                    Text(
                        stringResource(R.string.agent_no_conversations),
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.ink2,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 20.dp),
                    )
                }
            } else {
                items(shown, key = { it.id }) { row ->
                    ConversationRow(
                        c = c,
                        title = shownChatTitle(row),
                        subtitle = chatRowSubtitle(row, tapToOpen),
                        time = formatChatTime(row.lastMessageAt),
                        onClick = { onOpenConversation(row.id, row.title) },
                        avatar = {
                            DuaMark(
                                size = 40.dp,
                                contentDescription = stringResource(R.string.cd_avatar, shownChatTitle(row)),
                            )
                        },
                    )
                }
            }
        }
    }
}
