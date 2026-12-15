package ai.duagenai.design.core.common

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

internal fun circle(cx: Float, cy: Float, r: Float) =
    "M${cx - r} ${cy}a$r $r 0 1 0 ${2 * r} 0a$r $r 0 1 0 ${-2 * r} 0z"

internal fun rrect(x: Float, y: Float, w: Float, h: Float, r: Float) =
    "M${x + r} ${y}h${w - 2 * r}a$r $r 0 0 1 $r ${r}v${h - 2 * r}a$r $r 0 0 1 ${-r} ${r}h${-(w - 2 * r)}a$r $r 0 0 1 ${-r} ${-r}v${-(h - 2 * r)}a$r $r 0 0 1 $r ${-r}z"
