package ai.duagenai.design.core.model

import ai.duagenai.design.core.common.AGENT_CHAT_ID
import ai.duagenai.design.core.common.DUA_AI_PINNED_SUBTITLE
import ai.duagenai.design.core.common.DUA_AI_TITLE
import ai.duagenai.design.core.common.MADE_AGENT_PREFIX
import ai.duagenai.design.core.common.artifactTime
import ai.duagenai.design.core.common.shownChatTitle
import ai.duagenai.design.core.data.isOfficialAgentId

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
): List<ProfileListRow> =
    buildList {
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
    MADE_AGENT_PREFIX + "u" +
        java.util.UUID
            .randomUUID()
            .toString()
            .replace("-", "")
            .take(12)

/**
 * The stable id of a `madeAgents` line. A line saved before ids existed has
 * none, so it gets the id it always had (`made_agent_<index>`) — deterministic,
 * and [withMadeAgentIds] writes it into the line once, so it never shifts.
 */
internal fun madeAgentId(
    line: String,
    index: Int,
): String =
    line
        .split('\t')
        .getOrNull(3)
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
        ?: "$MADE_AGENT_PREFIX$index"

/**
 * Migrates a `madeAgents` string: every line without an id gets its derived
 * [madeAgentId] written in. Lines that already carry one are unchanged, so
 * this is idempotent. Run it before any edit that could reorder lines.
 */
internal fun withMadeAgentIds(raw: String): String =
    linesOf(raw)
        .mapIndexed { index, line ->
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
internal fun withoutMadeAgent(
    raw: String,
    id: String,
): String =
    linesOf(withMadeAgentIds(raw))
        .filterIndexed { index, line -> madeAgentId(line, index) != id }
        .joinToString("\n")

/** The display name of a `madeAgents` line. */
internal fun madeAgentName(line: String): String = line.substringBefore('\t').trim()

/** The stored shape key of a `madeAgents` line, or null for a bare name. */
internal fun madeAgentShapeKey(line: String): String? =
    line
        .split('\t')
        .getOrNull(1)
        ?.trim()
        ?.takeIf { it.isNotEmpty() }

/** The stored colour key of a `madeAgents` line, or null for a bare name. */
internal fun madeAgentColorKey(line: String): String? =
    line
        .split('\t')
        .getOrNull(2)
        ?.trim()
        ?.takeIf { it.isNotEmpty() }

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

internal fun linesOf(raw: String): List<String> = raw.split('\n').map { it.trim() }.filter { it.isNotEmpty() }

internal fun plusLine(
    raw: String,
    line: String,
): String = if (raw.isBlank()) line else "$raw\n$line"
