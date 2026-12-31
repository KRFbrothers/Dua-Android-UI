package ai.duagenai.design.core.common

import ai.duagenai.design.core.data.OFFICIAL_AGENT_ID

/** Chat id prefix of an agent the user made with Agent home's Create Agent. */
const val MADE_AGENT_PREFIX = "made_agent_"

/**
 * Prefix of a group the user created from New Group.
 *
 * EXPLICIT, not inferred. A group used to be a bare `UUID.randomUUID()`, which
 * meant "is this a group?" could only be answered as "it is not an agent and
 * not a person" — a proxy that silently mislabels the next id format someone
 * introduces. The prefix makes the question answerable in one comparison.
 */
const val GROUP_CHAT_PREFIX = "group_"

/** Prefix of a new chat with one of the owner's agents; a UUID follows, so one agent can have several chats. */
const val AGENT_CHAT_PREFIX = "agent_"

internal fun circle(
    cx: Float,
    cy: Float,
    r: Float,
) = "M${cx - r} ${cy}a$r $r 0 1 0 ${2 * r} 0a$r $r 0 1 0 ${-2 * r} 0z"

internal fun rrect(
    x: Float,
    y: Float,
    w: Float,
    h: Float,
    r: Float,
) =
    "M${x + r} ${y}h${w - 2 * r}a$r $r 0 0 1 $r ${r}v${h - 2 * r}a$r $r 0 0 1 ${-r} ${r}h${-(w - 2 * r)}a$r $r 0 0 1 ${-r} ${-r}v${-(h - 2 * r)}a$r $r 0 0 1 $r ${-r}z"

/**
 * Built-in agent threads. Groups, people and Dua threads are NOT agents, so
 * they keep the plain chat header. The legacy curated chat ids stay mapped
 * even though nothing lists them any more: a thread opened by one (an old
 * link, a test) keeps the agent header it always had.
 */
internal val BUILT_IN_AGENT_IDS: Set<String> =
    setOf(
        AGENT_CHAT_ID,
        OFFICIAL_AGENT_ID,
        "chat_webpage_developer",
        "chat_slides_assistant",
        "chat_market_research",
        "chat_accounting_assistant",
    )

/** True for an agent's thread (built-in or user-made). */
fun isAgentChatId(chatId: String): Boolean = chatId.startsWith(MADE_AGENT_PREFIX) || chatId in BUILT_IN_AGENT_IDS

/** Whether [chatId] is a group the user created (New Group), not an agent. */
fun isGroupChatId(chatId: String): Boolean = chatId.startsWith(GROUP_CHAT_PREFIX)
