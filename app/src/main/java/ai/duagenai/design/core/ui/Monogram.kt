package ai.duagenai.design.core.ui

/**
 * The letter or glyph shown when a user has no photo and no chosen look.
 *
 * `String.first()` is one UTF-16 unit, so a name that starts with an emoji
 * produced a lone surrogate and drew the replacement glyph. This returns the
 * first grapheme instead.
 */
object Monogram {
    /** The monogram for [name], or null when the name is blank. */
    fun initial(name: String?): String? {
        val trimmed = name?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        val end = clusterEnd(trimmed)
        return uppercaseFirstLetter(trimmed.substring(0, end))
    }

    /** Index just past the first grapheme. */
    private fun clusterEnd(s: String): Int {
        val first = s.codePointAt(0)
        var i = Character.charCount(first)

        // A flag is two regional indicators. The second is not a combining mark.
        if (isRegionalIndicator(first) && i < s.length && isRegionalIndicator(s.codePointAt(i))) {
            i += Character.charCount(s.codePointAt(i))
        }

        while (i < s.length) {
            val cp = s.codePointAt(i)
            when {
                isExtend(cp) -> {
                    i += Character.charCount(cp)
                }

                cp == ZWJ -> {
                    val after = i + 1
                    if (after >= s.length) {
                        i = after
                        break
                    }
                    val next = s.codePointAt(after)
                    // Only an emoji continues the cluster. A letter or a space does not.
                    if (!isPictograph(next)) {
                        i = after
                        break
                    }
                    i = after + Character.charCount(next)
                }

                else -> {
                    break
                }
            }
        }
        return i
    }

    private fun isExtend(cp: Int): Boolean =
        when {
            Character.getType(cp) == Character.NON_SPACING_MARK.toInt() -> true

            Character.getType(cp) == Character.ENCLOSING_MARK.toInt() -> true

            // Spacing vowel signs (Devanagari ा ी, and the same class in other scripts).
            Character.getType(cp) == Character.COMBINING_SPACING_MARK.toInt() -> true

            cp in 0xFE00..0xFE0F -> true

            cp in 0xE0100..0xE01EF -> true

            cp in 0x1F3FB..0x1F3FF -> true

            cp == 0x20E3 -> true

            cp in 0xE0020..0xE007F -> true

            else -> false
        }

    /** Emoji blocks a ZWJ sequence may continue into. Not a full Unicode property. */
    private fun isPictograph(cp: Int): Boolean =
        when (cp) {
            in 0x2600..0x27BF -> true
            in 0x1F300..0x1F5FF -> true
            in 0x1F600..0x1F64F -> true
            in 0x1F680..0x1F6FF -> true
            in 0x1F900..0x1F9FF -> true
            in 0x1FA70..0x1FAFF -> true
            else -> false
        }

    private fun isRegionalIndicator(cp: Int): Boolean = cp in 0x1F1E6..0x1F1FF

    /**
     * Uppercases one BMP letter. `String.uppercase()` turns "ß" into "SS",
     * which does not fit in the avatar circle.
     */
    private fun uppercaseFirstLetter(cluster: String): String {
        val first = cluster.codePointAt(0)
        if (!Character.isLetter(first) || Character.charCount(first) != 1) return cluster
        return cluster[0].uppercaseChar() + cluster.substring(1)
    }

    private const val ZWJ = 0x200D
}
