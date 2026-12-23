package ai.duagenai.design.feature.agentprofile.ui

import ai.duagenai.design.core.model.ConversationItem
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.MaterialTheme
import ai.duagenai.design.core.ui.AgentAvatar
import ai.duagenai.design.core.ui.rememberUrlOpener
import ai.duagenai.design.core.designsystem.TeamilyShapes
import androidx.compose.material3.Text
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import ai.duagenai.design.core.ui.DuaMark
import ai.duagenai.design.R
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.ui.AgentIcon
import ai.duagenai.design.core.common.AGENT_CHAT_ID
import ai.duagenai.design.core.common.DUA_AI_TITLE
import ai.duagenai.design.core.common.shownChatTitle
import ai.duagenai.design.core.ui.chatRowSubtitle
import ai.duagenai.design.core.common.formatChatTime
import ai.duagenai.design.core.common.isOfficialAgentThread

// ---------------------------------------------------------------------------
// 08  Overview
// ---------------------------------------------------------------------------

/**
 * SVG 08 — Overview, for any agent: [agentId] picks the avatar and
 * [agentName] fills the card and "Pick up where … left off".
 */
@Composable
fun DuaAgentOverviewScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    agentName: String = DUA_AI_TITLE,
    agentId: String = AGENT_CHAT_ID,
    conversations: List<ConversationItem> = emptyList(),
    onOpenConversation: (chatId: String, title: String) -> Unit = { _, _ -> },
    showTopBar: Boolean = true,
    /**
     * The agent's public URL, when the backend has one. Null (the only value
     * the app can supply today — `AgentItem` carries no URL field) leaves
     * "View public profile" disabled rather than opening a dead end.
     */
    publicUrl: String? = null,
    onShare: (() -> Unit)? = null,
    /** Opens Edit agent (avatar, name, description). Null disables "Edit profile". */
    onEditProfile: (() -> Unit)? = null,
    onViewPublicProfile: (() -> Unit)? = null,
    /** The agent's own avatar. Null on Dua AI keeps its default mark. */
    avatar: String? = null,
) {
    val description = if (isOfficialAgentThread(agentId)) {
        stringResource(R.string.dua_ai_pinned_subtitle)
    } else {
        stringResource(R.string.agent_overview_description, agentName)
    }
    val tapToOpen = stringResource(R.string.home_tap_to_open)
    val c = rememberAgentColors()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val urlOpener = rememberUrlOpener()
    val shareText = stringResource(R.string.agent_share_text, agentName)
    val shareTitle = stringResource(R.string.agent_share)
    val shareFailedMsg = stringResource(R.string.agent_share_failed)
    // Share is the one action that needs no destination: the platform share
    // sheet is always available, so it is never disabled.
    val handleShare = onShare ?: {
        launchAgentShare(
            context = context,
            shareTitle = shareTitle,
            shareText = shareText,
            shareFailedMsg = shareFailedMsg,
            onError = { msg ->
                scope.launch {
                    snackbar.currentSnackbarData?.dismiss()
                    snackbar.showSnackbar(msg)
                }
            },
        )
    }
    val viewUrl = publicUrl?.takeIf { it.isNotBlank() }
    val canViewPublicProfile = onViewPublicProfile != null || viewUrl != null
    val handleViewPublicProfile: () -> Unit = onViewPublicProfile ?: {
        viewUrl?.let { urlOpener.open(it) }
    }
    val editEnabled = onEditProfile != null
    Box(modifier.fillMaxSize().background(c.body)) {
        Column(Modifier.fillMaxSize()) {
            if (showTopBar) {
                AgentTop(c, subtitle = stringResource(R.string.agent_overview_subtitle)) {
                    AgentAppBar(stringResource(R.string.agent_overview_title), c, onBack, center = true, icon = "bars")
                }
            }
            LazyColumn(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .navigationBarsPadding(),
            ) {
                item(key = "overview_header") {
                Column {
                Spacer(Modifier.height(15.dp))
                Box(
                    Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(208.dp).clip(TeamilyShapes.card)
                        .background(c.chrome).border(1.dp, c.border, TeamilyShapes.card),
                ) {
                    AgentAvatar(agentId, avatar, size = 52.dp, contentDescription = stringResource(R.string.cd_avatar, agentName), modifier = Modifier.offset(16.dp, 16.dp))
                    Text(stringResource(R.string.agent_overview_id_not_set), style = MaterialTheme.typography.bodySmall, color = c.ink2, modifier = Modifier.offset(80.dp, 14.dp))
                    Text(
                        agentName, style = MaterialTheme.typography.titleLarge, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.offset(80.dp, 36.dp).padding(end = 96.dp),
                    )
                    Text(
                        description, style = MaterialTheme.typography.bodyMedium, color = c.ink2, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.offset(y = 80.dp).fillMaxWidth().padding(horizontal = 16.dp),
                    )
                    Row(Modifier.offset(16.dp, 116.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(viewUrl ?: stringResource(R.string.agent_overview_url_not_set), style = MaterialTheme.typography.bodySmall, color = c.ink2)
                        AgentIcon("copy", 14.dp, c.ink2, Modifier.offset(y = 1.dp))
                    }
                    Box(
                        // Share sits 8dp above Edit / View public profile, so its 48dp
                        // box grows 2dp more upward and meets theirs without overlap.
                        Modifier.align(Alignment.TopEnd).padding(top = 108.dp, end = 16.dp).tap48(
                            handleShare,
                            Modifier.size(96.dp, 36.dp).clip(TeamilyShapes.capsule).background(c.body)
                                .border(1.dp, c.border, TeamilyShapes.capsule),
                            label = shareTitle,
                            shiftUp = 2.dp,
                        ),
                    ) {
                        AgentIcon("share", 20.dp, c.ink, Modifier.offset(14.dp, 8.dp))
                        Text(stringResource(R.string.agent_share), style = MaterialTheme.typography.titleSmall, color = c.ink, modifier = Modifier.offset(38.dp, 8.dp))
                    }
                    Row(
                        Modifier.offset(y = 152.dp).fillMaxWidth().padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(Modifier.weight(145.36f)) {
                            Row(
                                Modifier.tap48(
                                    { onEditProfile?.invoke() },
                                    Modifier.fillMaxWidth().height(40.dp).clip(TeamilyShapes.card)
                                        .background(c.button).alpha(if (editEnabled) 1f else 0.38f),
                                    label = stringResource(R.string.agent_overview_edit_profile),
                                    enabled = editEnabled,
                                ),
                                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AgentIcon("pencil", 18.dp, c.buttonInk)
                                Text(stringResource(R.string.agent_overview_edit_profile), style = DuaGenAITextStyles.button, color = c.buttonInk, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Box(Modifier.weight(170.64f)) {
                            Row(
                                Modifier.tap48(
                                    handleViewPublicProfile,
                                    Modifier.fillMaxWidth().height(40.dp).clip(TeamilyShapes.card)
                                        .border(1.25.dp, c.ink, TeamilyShapes.card).alpha(if (canViewPublicProfile) 1f else 0.38f),
                                    label = stringResource(R.string.agent_overview_view_public_profile),
                                    enabled = canViewPublicProfile,
                                ),
                                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AgentIcon("arrow_up_right", 16.dp, c.ink)
                                Text(stringResource(R.string.agent_overview_view_public_profile), style = DuaGenAITextStyles.button, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
                Text(
                    stringResource(R.string.agent_overview_pick_up, agentName), style = MaterialTheme.typography.titleLarge, color = c.ink,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .semantics { heading() },
                )
                Spacer(Modifier.height(8.dp))
                }
                }
                if (conversations.isEmpty()) {
                    item(key = "overview_empty") {
                        Text(
                            stringResource(R.string.agent_no_conversations), style = MaterialTheme.typography.bodyMedium, color = c.ink2,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 20.dp),
                        )
                    }
                } else {
                    items(conversations, key = { it.id }) { row ->
                        ConversationRow(
                            c = c,
                            title = shownChatTitle(row),
                            subtitle = chatRowSubtitle(row, tapToOpen),
                            time = formatChatTime(row.lastMessageAt),
                            onClick = { onOpenConversation(row.id, row.title) },
                            avatar = { DuaMark(size = 40.dp, contentDescription = stringResource(R.string.cd_avatar, shownChatTitle(row))) },
                        )
                    }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
    }
}
