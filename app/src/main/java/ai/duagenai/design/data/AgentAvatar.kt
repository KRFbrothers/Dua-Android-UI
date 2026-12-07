package ai.duagenai.design.data

/**
 * A character look for an agent avatar: the Dua Bot with a mood, a background tint, headwear, eyewear
 * and one handheld item. It travels as one backend string, `look:<mood>.<background>.<headwear>.<eyewear>.<item>`
 * (`dua_agents.avatar`), or an agent carries a small picture as a `data:image/...;base64,...` value instead.
 * A key this build does not know falls back to that group's default, so a newer look still draws.
 */
data class AgentLook(
    val mood: String = MOODS.first(),
    val background: String = BACKGROUNDS.first(),
    val headwear: String = HEADWEAR.first(),
    val eyewear: String = EYEWEAR.first(),
    val item: String = ITEMS.first(),
) {
    /** The value `POST` / `PUT /api/agents` stores for this look. */
    fun encode(): String = "$LOOK_PREFIX$mood.$background.$headwear.$eyewear.$item"

    companion object {
        const val LOOK_PREFIX = "look:"
        const val PICTURE_PREFIX = "data:image/"

        val MOODS = listOf("smile", "calm", "wow")
        val BACKGROUNDS = listOf("mint", "pink", "cyan", "cream", "lilac", "sky")
        val HEADWEAR = listOf("none", "beret", "headset", "crown")
        val EYEWEAR = listOf("none", "round", "shades")
        val ITEMS = listOf("none", "coffee", "chart", "laptop")

        /** The ready-made looks of the builder's Presets tab: key to look. */
        val PRESETS: List<Pair<String, AgentLook>> = listOf(
            "designer" to AgentLook("smile", "pink", "beret", "none", "coffee"),
            "developer" to AgentLook("calm", "cyan", "headset", "none", "laptop"),
            "product" to AgentLook("wow", "mint", "none", "round", "chart"),
            "leader" to AgentLook("smile", "cream", "crown", "none", "none"),
        )

        /** The look in [raw], or null when [raw] is not a `look:` value (empty, a picture or anything else). */
        fun parse(raw: String?): AgentLook? {
            if (raw == null || !raw.startsWith(LOOK_PREFIX)) return null
            val parts = raw.removePrefix(LOOK_PREFIX).split('.')
            fun pick(index: Int, allowed: List<String>) = parts.getOrNull(index)?.takeIf { it in allowed } ?: allowed.first()
            return AgentLook(
                mood = pick(0, MOODS),
                background = pick(1, BACKGROUNDS),
                headwear = pick(2, HEADWEAR),
                eyewear = pick(3, EYEWEAR),
                item = pick(4, ITEMS),
            )
        }

        /** A stable look for an agent that never picked one, so the same agent always draws the same bot. */
        fun fromSeed(seed: String): AgentLook {
            val h = seed.hashCode()
            fun pick(shift: Int, allowed: List<String>) = allowed[Math.floorMod(h ushr shift, allowed.size)]
            return AgentLook(
                mood = pick(0, MOODS),
                background = pick(3, BACKGROUNDS),
                headwear = HEADWEAR.first(),
                eyewear = EYEWEAR.first(),
                item = ITEMS.first(),
            )
        }

        /** True for a small picture value (`data:image/...`). */
        fun isPicture(raw: String?): Boolean = raw != null && raw.startsWith(PICTURE_PREFIX)
    }
}
