package ai.duagenai.design.core.data

import ai.duagenai.design.core.model.AltSource
import ai.duagenai.design.core.model.ImageAlt

/**
 * What the client can honestly say about a generated image.
 *
 * The client has not seen the pixels, so it must not invent a description.
 * A server description wins, then the prompt that was sent, then a title.
 * The prompt is a request, not a claim about the result.
 */

object ImageAltText {
    /** Longest description we will announce, before the ellipsis. */
    const val MAX_CHARS = 200

    fun resolve(
        serverAlt: String?,
        prompt: String?,
        title: String?,
    ): ImageAlt {
        clean(serverAlt)?.let { return ImageAlt(AltSource.SERVER, it) }
        clean(prompt)?.let { return ImageAlt(AltSource.PROMPT, it) }
        clean(title)?.let { return ImageAlt(AltSource.TITLE, it) }
        return ImageAlt(AltSource.NONE, "")
    }

    /**
     * One line, no control characters, capped on a word boundary.
     * Null when nothing readable is left, including the literal "null".
     */
    fun clean(raw: String?): String? {
        if (raw == null) return null
        val flat =
            buildString(raw.length) {
                var pendingSpace = false
                for (ch in raw) {
                    when {
                        ch.isWhitespace() -> {
                            if (isNotEmpty()) pendingSpace = true
                        }

                        ch.isISOControl() -> {
                            Unit
                        }

                        else -> {
                            if (pendingSpace) {
                                append(' ')
                                pendingSpace = false
                            }
                            append(ch)
                        }
                    }
                }
            }.trim()
        if (flat.isEmpty() || flat.equals("null", ignoreCase = true)) return null
        if (flat.length <= MAX_CHARS) return flat

        var cut = MAX_CHARS
        if (Character.isHighSurrogate(flat[cut - 1])) cut -= 1
        val head = flat.substring(0, cut)
        val atWord = head.lastIndexOf(' ')
        val body = if (atWord > MAX_CHARS / 2) head.substring(0, atWord) else head
        return body.trimEnd().trimEnd(',', ';', ':', '.', '-', '\u2014') + "\u2026"
    }
}
