package ai.duagenai.design.core.common

/** Masks a stored token for UI preview while keeping its prefix/suffix identifiable. */
internal fun maskBearerToken(token: String): String {
    val clean = token.trim()
    if (clean.length <= 8) return "••••"
    return "${clean.take(4)}••••${clean.takeLast(4)}"
}
