package ai.duagenai.design.nav

/* ============================================================================
 *  The Space route constant — pure, so it is testable
 *
 *  WHY THIS FILE EXISTS
 *  --------------------
 *  [SpaceDestination] needs Compose, so it cannot be compiled in a plain-JVM
 *  test. The route constant does not, and it is the part with a real rule behind
 *  it: it must be DISTINCT from the artifacts route. Keeping the constant in its
 *  own pure file lets [SpaceNavTest] pin that rule without Compose.
 * ==========================================================================*/

/**
 * The Space route.
 *
 * A NEW constant, deliberately not reusing `ARTIFACTS`: the Artifacts route must
 * keep rendering the standalone Artifacts screen (the dock's old behaviour and
 * the existing tests), while Space renders the shell. Reusing the constant would
 * silently change what the Artifacts route shows.
 */
const val SPACE_ROUTE = "space"
