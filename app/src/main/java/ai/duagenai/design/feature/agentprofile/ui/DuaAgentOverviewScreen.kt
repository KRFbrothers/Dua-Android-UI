package ai.duagenai.design.feature.agentprofile.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.common.AGENT_CHAT_ID
import ai.duagenai.design.core.common.DUA_AI_TITLE
import ai.duagenai.design.core.common.formatChatTime
import ai.duagenai.design.core.common.isOfficialAgentThread
import ai.duagenai.design.core.common.shownChatTitle
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.model.ConversationItem
import ai.duagenai.design.core.ui.AgentAvatar
import ai.duagenai.design.core.ui.AgentIcon
import ai.duagenai.design.core.ui.DuaMark
import ai.duagenai.design.core.ui.chatRowSubtitle
import ai.duagenai.design.core.ui.rememberUrlOpener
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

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
    val description =
        if (isOfficialAgentThread(agentId)) {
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
    val handleShare =
        onShare ?: {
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
    val handleViewPublicProfile: () -> Unit =
        onViewPublicProfile ?: {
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
                        Column(
                            modifier =
                                Modifier
                                    .padding(horizontal = 16.dp)
                                    .fillMaxWidth()
                                    .heightIn(min = 208.dp)
                                    .testTag("agent_overview_card")
                                    .clip(TeamilyShapes.card)
                                    .background(c.chrome)
                                    .border(1.dp, c.border, TeamilyShapes.card)
                                    .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AgentAvatar(
                                    agentId,
                                    avatar,
                                    size = 52.dp,
                                    contentDescription = stringResource(R.string.cd_avatar, agentName),
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.agent_overview_id_not_set),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.ink2,
                                    )
                                    Text(
                                        text = agentName,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = c.ink,
                                    )
                                }
                            }
                            Text(
                                text = description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.ink2,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = viewUrl ?: stringResource(R.string.agent_overview_url_not_set),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.ink2,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    AgentIcon("copy", 14.dp, c.ink2)
                                }
                                Row(
                                    modifier =
                                        Modifier.tap48(
                                            handleShare,
                                            Modifier
                                                .widthIn(min = 96.dp)
                                                .heightIn(min = 36.dp)
                                                .clip(TeamilyShapes.capsule)
                                                .background(c.recessed)
                                                .border(1.dp, c.border, TeamilyShapes.capsule)
                                                .padding(horizontal = 14.dp, vertical = 6.dp),
                                            label = shareTitle,
                                        ),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    AgentIcon("share", 20.dp, c.ink)
                                    Text(
                                        text = stringResource(R.string.agent_share),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = c.ink,
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(Modifier.weight(145.36f)) {
                                    Row(
                                        Modifier.tap48(
                                            { onEditProfile?.invoke() },
                                            Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 40.dp)
                                                .clip(TeamilyShapes.card)
                                                .background(c.button)
                                                .alpha(if (editEnabled) 1f else 0.38f)
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            label = stringResource(R.string.agent_overview_edit_profile),
                                            enabled = editEnabled,
                                        ),
                                        horizontalArrangement =
                                            Arrangement
                                                .spacedBy(6.dp, Alignment.CenterHorizontally),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        AgentIcon("pencil", 18.dp, c.buttonInk)
                                        Text(
                                            text = stringResource(R.string.agent_overview_edit_profile),
                                            style = DuaGenAITextStyles.button,
                                            color = c.buttonInk,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                                Box(Modifier.weight(170.64f)) {
                                    Row(
                                        Modifier.tap48(
                                            handleViewPublicProfile,
                                            Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 40.dp)
                                                .clip(TeamilyShapes.card)
                                                .border(1.25.dp, c.ink, TeamilyShapes.card)
                                                .alpha(if (canViewPublicProfile) 1f else 0.38f)
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            label = stringResource(R.string.agent_overview_view_public_profile),
                                            enabled = canViewPublicProfile,
                                        ),
                                        horizontalArrangement =
                                            Arrangement
                                                .spacedBy(6.dp, Alignment.CenterHorizontally),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        AgentIcon("arrow_up_right", 16.dp, c.ink)
                                        Text(
                                            text = stringResource(R.string.agent_overview_view_public_profile),
                                            style = DuaGenAITextStyles.button,
                                            color = c.ink,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(20.dp))
                        Text(
                            stringResource(R.string.agent_overview_pick_up, agentName),
                            style = MaterialTheme.typography.titleLarge,
                            color = c.ink,
                            modifier =
                                Modifier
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
                            stringResource(R.string.agent_no_conversations),
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.ink2,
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
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
    }
}
