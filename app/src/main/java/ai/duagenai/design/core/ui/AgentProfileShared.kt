package ai.duagenai.design.core.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.common.circle
import ai.duagenai.design.core.common.isOfficialAgentThread
import ai.duagenai.design.core.common.rrect
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.TeamilyMarks
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.model.AgentItem
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The agent the open chat belongs to, when it is one the owner made; null in a Dua AI chat. */
val LocalThreadAgent = staticCompositionLocalOf<AgentItem?> { null }

/** What the app's main screen (the Everything chat) has that a pushed chat has not: the Sidebar menu and the dock. */
class MainChatChrome(
    val onOpenDrawer: () -> Unit,
    val dock: @Composable () -> Unit,
    /** What the dock folds into beside the composer while older messages are read; its tap brings the dock back. */
    val foldedDock: @Composable (onOpen: () -> Unit) -> Unit,
    /** The owner's tasks could not load, and [onRetryWork] reads them again. */
    val workFailed: Boolean = false,
    val onRetryWork: () -> Unit = {},
)

/** Set around the chat that is the main screen; null in every chat opened on top of it. */
val LocalMainChatChrome = staticCompositionLocalOf<MainChatChrome?> { null }

/** The face beside a chat's name and replies: the thread agent's own avatar, or the Dua mark. */
@Composable
fun ThreadMark(
    size: Dp,
    contentDescription: String,
) {
    val agent = LocalThreadAgent.current
    if (agent == null) {
        DuaMark(size = size, contentDescription = contentDescription)
    } else {
        DuaAvatar(size = size, seed = agent.id, avatar = agent.avatarOrDefault, contentDescription = contentDescription)
    }
}

/** An agent's face: its saved [avatar], the Dua mark for Dua AI while it has none, else the look made from its id. */
@Composable
fun AgentAvatar(
    agentId: String,
    avatar: String?,
    size: Dp,
    contentDescription: String?,
    modifier: Modifier = Modifier,
) {
    if (avatar == null && isOfficialAgentThread(agentId)) {
        DuaMark(size = size, contentDescription = contentDescription, modifier = modifier)
    } else {
        DuaAvatar(
            size = size,
            seed = agentId,
            avatar = avatar,
            contentDescription = contentDescription,
            modifier = modifier,
        )
    }
}

/**
 * An agent thread's header, following the approved Chat design: ONE
 * 56dp pill, 16dp from the screen edges, glass fill with a 1dp
 * hairline rim. Inside: back · 32dp avatar + bold name (+ verified) ·
 * the 3-dot button. Tapping the avatar or name opens that agent's profile;
 * the 3-dot button opens its workspace. Every control keeps a 48dp target.
 */
@Composable
fun AgentChatHeaderPill(
    agentId: String,
    name: String,
    onBack: () -> Unit,
    onOpenProfile: (() -> Unit)?,
    /** This agent's workspace, behind the 3-dot button. Null (people, groups) leaves it out. */
    onOpenWorkspace: (() -> Unit)?,
    modifier: Modifier = Modifier,
    verified: Boolean = isOfficialAgentThread(agentId),
    onToggleSearch: (() -> Unit)? = null,
    /** Dua threads only: Task history, in the 3-dot menu. */
    onOpenTaskHistory: (() -> Unit)? = null,
) {
    val palette = teamilyPalette()
    val backLabel = stringResource(R.string.back)
    val profileLabel = stringResource(R.string.agent_open_profile, name)
    val workspaceLabel = stringResource(R.string.agent_action_workspace)
    val ink = MaterialTheme.colorScheme.onSurface

    // Dua Warm ChatTopBar: Back circle, name pill with the mascot, More circle.
    // The `surface-card` pieces carry a hairline; the 44dp visuals sit in 48dp
    // tap targets.
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val mainChat = LocalMainChatChrome.current
        if (mainChat != null) {
            DuaMenuCircle(onClick = mainChat.onOpenDrawer)
        } else {
            DuaIconButton(onClick = onBack, contentDescription = backLabel) {
                Icon(DuaIcons.ArrowLeft, contentDescription = null, tint = ink, modifier = Modifier.size(22.dp))
            }
        }
        // Name pill: one tap target that opens the agent's profile. It grows with the
        // name up to the space left of the buttons, so a long name is not cut early, and a
        // short one sits centred with the same gap on both sides.
        // The main chat is simply "Dua": plain text beside the menu, with the same tap (owner decision 29 Dec 2026).
        if (mainChat != null) {
            MainChatTitle(
                onClick = onOpenProfile,
                onClickLabel = profileLabel,
                modifier = Modifier.weight(1f).testTag("chat_name_pill"),
            )
        } else {
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                DuaTitlePill(
                    modifier = Modifier.testTag("chat_name_pill"),
                    onClick = onOpenProfile,
                    onClickLabel = profileLabel,
                    floating = true,
                ) {
                    ThreadMark(size = 24.dp, contentDescription = stringResource(R.string.cd_avatar, name))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (verified) {
                        Spacer(Modifier.width(4.dp))
                        VerifiedCheck()
                    }
                }
            }
        }
        if (onToggleSearch != null) {
            DuaIconButton(
                onClick = onToggleSearch,
                contentDescription = stringResource(R.string.chat_search_cd),
            ) {
                Icon(DuaIcons.Search, contentDescription = null, tint = ink, modifier = Modifier.size(22.dp))
            }
        }
        // A Dua thread has two more actions, so they share a menu and the name keeps its room.
        // Another agent has only its workspace, which the 3-dot button opens directly.
        // Invite (New Group) and Chat info (reply language) live on the agent's profile.
        if (onOpenTaskHistory != null) {
            HeaderMoreMenu(ink = ink, onOpenTaskHistory = onOpenTaskHistory, onOpenWorkspace = onOpenWorkspace)
        } else if (onOpenWorkspace != null) {
            DuaIconButton(onClick = onOpenWorkspace, contentDescription = workspaceLabel) {
                Icon(DuaIcons.MoreHorizontal, contentDescription = null, tint = ink, modifier = Modifier.size(22.dp))
            }
        }
    }
}

/** The main chat's name in its top bar, a heading; a tap opens Channel info when there is one. */
@Composable
internal fun MainChatTitle(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
) {
    Box(
        modifier =
            modifier
                .heightIn(min = LocalDuaGenAISizes.current.touchTarget)
                .then(
                    if (onClick == null) {
                        Modifier
                    } else {
                        Modifier.clickable(onClickLabel = onClickLabel, role = Role.Button, onClick = onClick)
                    },
                ).padding(horizontal = 4.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = stringResource(R.string.main_chat_title),
            style = DuaGenAITextStyles.innerTitle,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.semantics { heading() },
        )
    }
}

/** A Dua thread's 3-dot button: Task history and, when there is one, the agent's workspace. */
@Composable
private fun HeaderMoreMenu(
    ink: Color,
    onOpenTaskHistory: () -> Unit,
    onOpenWorkspace: (() -> Unit)?,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        DuaIconButton(onClick = { open = true }, contentDescription = stringResource(R.string.tasks_detail_more_cd)) {
            Icon(DuaIcons.MoreHorizontal, contentDescription = null, tint = ink, modifier = Modifier.size(22.dp))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.chat_task_history_title)) },
                onClick = {
                    open = false
                    onOpenTaskHistory()
                },
            )
            if (onOpenWorkspace != null) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.agent_action_workspace)) },
                    onClick = {
                        open = false
                        onOpenWorkspace()
                    },
                )
            }
        }
    }
}

@Preview(name = "AgentChatHeaderPill · short — light", showBackground = true, widthDp = 390)
@Composable
private fun AgentChatHeaderPillShortLightPreview() =
    DuaGenAITheme(darkTheme = false) {
        AgentChatHeaderPill(
            agentId = "agent_dua",
            name = "Dua",
            onBack = {},
            onOpenProfile = {},
            onOpenWorkspace = {},
        )
    }

@Preview(name = "AgentChatHeaderPill · long — dark", showBackground = true, widthDp = 390)
@Composable
private fun AgentChatHeaderPillLongDarkPreview() =
    DuaGenAITheme(darkTheme = true) {
        AgentChatHeaderPill(
            agentId = "agent_dua",
            name = "Dua Gen AI Enterprise Assistant",
            onBack = {},
            onOpenProfile = {},
            onOpenWorkspace = {},
        )
    }

private class Part(
    val d: String,
    val filled: Boolean = false,
)

private val ICONS: Map<String, List<Part>> =
    mapOf(
        "back" to listOf(Part("M15 6l-6 6 6 6")),
        "close" to listOf(Part("M6 6l12 12M18 6L6 18")),
        "more" to
            listOf(
                Part(circle(6f, 12f, 1.4f), true),
                Part(circle(12f, 12f, 1.4f), true),
                Part(circle(18f, 12f, 1.4f), true),
            ),
        "robot" to
            listOf(
                Part("M12 3.2v3.4"),
                Part(rrect(5f, 6.6f, 14f, 12.2f, 2.6f)),
                Part("M9.4 11.4v2.4M14.6 11.4v2.4M3.2 12.2v2.4M20.8 12.2v2.4"),
            ),
        "workspace" to
            listOf(
                Part(rrect(4f, 6.5f, 16f, 12.5f, 2.2f)),
                Part("M 9 6.5 V 4.5 a 1 1 0 0 1 1 -1 h 4 a 1 1 0 0 1 1 1 v 2"),
                Part("M 4 10.5 h 16"),
                Part("M 10 13.5 v 2.5 M 14 13.5 v 2.5"),
            ),
        "idcard" to
            listOf(
                Part(rrect(4f, 5.5f, 16f, 13f, 2.2f)),
                Part(circle(9.2f, 11.2f, 2.1f)),
                Part("M13.2 10.2h5.2M13.2 13.4h4.2"),
            ),
        "search" to listOf(Part(circle(11f, 11f, 6.2f)), Part("M20 20l-3.4-3.4")),
        "phone" to
            listOf(
                Part(
                    "M 8.2 4.8 h 2.2 l 1.2 3.2 -1.6 1.2 a 11 11 0 0 0 5.6 5.6 l 1.2 -1.6 3.2 1.2 v 2.2 c 0 .9 -.7 1.7 -1.6 1.8 -7.2 .6 -13.2 -5.4 -12.6 -12.6 .1 -.9 .9 -1.6 1.8 -1.6 z",
                ),
            ),
        "chev_right" to listOf(Part("M10 6l6 6-6 6")),
        "chev_down" to listOf(Part("M6 9l6 6 6-6")),
        "chev_up" to listOf(Part("M6 15l6-6 6 6")),
        "translate" to
            listOf(
                Part("M4.5 6.5h10.5M9.75 6.5V5.2M7.2 6.5c.3 3.4 2.4 6.4 5.4 8"),
                Part("M12.8 9.2c-.8 2.2-2.4 4.2-4.6 5.6"),
                Part("M13.6 13.2h6.2M16.7 13.2l-3 6.3M16.7 13.2l3 6.3M14.6 17.4h4.2"),
            ),
        "puzzle" to
            listOf(
                Part(
                    "M 8.2 4.8 h 2.6 c 0 1.5 1.2 2.4 2.4 2.4 S 15.6 6.3 15.6 4.8 h 2.2 A 1.6 1.6 0 0 1 19.4 6.4 v 2.4 c -1.5 0 -2.4 1.1 -2.4 2.3 s .9 2.3 2.4 2.3 v 2.4 a 1.6 1.6 0 0 1 -1.6 1.6 h -2.4 c 0 -1.5 -1.1 -2.4 -2.3 -2.4 s -2.3 .9 -2.3 2.4 H 8.2 A 1.6 1.6 0 0 1 6.6 17.4 v -2.2 c 1.5 0 2.4 -1.2 2.4 -2.4 S 8.1 10.4 6.6 10.4 V 8 A 1.6 1.6 0 0 1 8.2 6.4 z",
                ),
            ),
        "bell" to
            listOf(
                Part("M 6.5 16.2 V 11 a 5.5 5.5 0 0 1 11 0 v 5.2 l 1.2 1.6 H 5.3 z"),
                Part("M 10 18.8 a 2 2 0 0 0 4 0"),
            ),
        "pin" to
            listOf(
                Part("M13.92 2.8l7.2 7.2-2.7 1.35-3.6 4.05v3.15L5.22 9.15h3.15l4.05-3.6z"),
                Part("M9.6 14.2l-6.3 6.3"),
            ),
        "share" to
            listOf(
                Part(circle(6.5f, 12f, 2.2f)),
                Part(circle(17f, 6.8f, 2.2f)),
                Part(circle(17f, 17.2f, 2.2f)),
                Part("M8.5 11.1l4.6-3.1M8.5 12.9l4.6 3.1"),
            ),
        "pencil" to listOf(Part("M13.2 5.2l5.6 5.6-10.2 10.2H3v-5.6z"), Part("M11.4 7l5.6 5.6")),
        "arrow_up_right" to listOf(Part("M8 16L16 8M9.5 8H16v6.5")),
        "copy" to listOf(Part(rrect(8.2f, 8.2f, 11f, 11f, 1.8f)), Part(rrect(4.8f, 4.8f, 11f, 11f, 1.8f))),
        "layers" to
            listOf(
                Part("M12 3.4l8.6 4.3-8.6 4.3-8.6-4.3z"),
                Part("M3.4 12.2l8.6 4.3 8.6-4.3M3.4 16.2l8.6 4.3 8.6-4.3"),
            ),
        "book" to
            listOf(
                Part(
                    "M5 5.2c1.8-.8 3.8-.8 5.8 0v13.2c-2-.8-4-.8-5.8 0zM13.2 5.2c1.8-.8 3.8-.8 5.8 0v13.2c-2-.8-4-.8-5.8 0z",
                ),
                Part("M12 5.2v13.2"),
            ),
        "bolt" to listOf(Part("M13.2 3.5L6.5 13.2h5.2L10.8 20.5l6.8-9.8h-5.2z")),
        "trash" to
            listOf(
                Part("M4.5 7h15M9.5 7V4.8h5V7"),
                Part("M6.5 7l.9 12.2a1.6 1.6 0 0 0 1.6 1.5h6a1.6 1.6 0 0 0 1.6-1.5L17.5 7"),
                Part("M10.2 10.8v6M13.8 10.8v6"),
            ),
        "eraser" to listOf(Part("M5.2 14.2l6.4-6.4 7.2 7.2-4.2 4.2H8.2z"), Part("M9.4 10l4.8 4.8")),
        "bars" to listOf(Part("M6 16.8V11.2M12 16.8V6.5M18 16.8V9.2")),
        "check" to listOf(Part("M5.5 12.2l4.2 4.2 8.8-9")),
        "star" to listOf(Part("M12 4.2l2.1 4.4 4.8.6-3.5 3.4.9 4.8L12 15.2 7.7 17.4l.9-4.8-3.5-3.4 4.8-.6z")),
    )

private val iconCache = HashMap<String, ImageVector>()

private fun agentVector(
    name: String,
    strokeWidth: Float = 1.75f,
): ImageVector =
    iconCache.getOrPut("$name@$strokeWidth") {
        val b =
            ImageVector.Builder(
                name = name,
                defaultWidth = 24.dp,
                defaultHeight = 24.dp,
                viewportWidth = 24f,
                viewportHeight = 24f,
            )
        for (part in ICONS.getValue(name)) {
            if (part.filled) {
                b.addPath(pathData = addPathNodes(part.d), fill = SolidColor(TeamilyMarks.ink))
            } else {
                b.addPath(
                    pathData = addPathNodes(part.d),
                    stroke = SolidColor(TeamilyMarks.ink),
                    strokeLineWidth = strokeWidth,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }
        }
        b.build()
    }

@Composable
internal fun AgentIcon(
    name: String,
    size: Dp,
    tint: Color,
    modifier: Modifier = Modifier,
    strokeWidth: Float = 1.75f,
) {
    Icon(
        imageVector = agentVector(name, strokeWidth),
        contentDescription = null,
        modifier = modifier.size(size),
        tint = tint,
    )
}
