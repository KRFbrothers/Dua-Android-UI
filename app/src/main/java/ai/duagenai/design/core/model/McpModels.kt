package ai.duagenai.design.core.model

import java.net.URL

/** One tool a server reported, as it described itself. */
data class McpToolInfo(
    val name: String,
    val description: String = "",
)

/**
 * The outcome of asking one server for its tools.
 *
 * Three cases, and the screen renders each differently on purpose: a count, a
 * retryable error, or the plain statement that this transport cannot be probed
 * on a phone. None of them is a guess.
 */
sealed interface McpDiscoveryResult {

    /** The server answered and listed these tools. May be empty \u2014 that is a real answer. */
    data class Found(val tools: List<McpToolInfo>) : McpDiscoveryResult

    /**
     * The server could not be asked, or answered with an error.
     *
     * @param message a short sentence safe to show. Never a stack trace, a URL
     *   or a token.
     * @param retryable whether asking again could plausibly work. A 5xx or a
     *   timeout is retryable; a malformed endpoint is not.
     */
    data class Failed(val message: String, val retryable: Boolean) : McpDiscoveryResult

    /**
     * This transport cannot be probed from the app at all.
     *
     * Only `stdio` today: it is a child process, and Android cannot start one.
     * Distinct from [Failed] because retrying will never help and the screen
     * must not offer a Retry that cannot succeed.
     */
    data object Unsupported : McpDiscoveryResult
}
