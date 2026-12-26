package ai.duagenai.design.core.common

import androidx.annotation.VisibleForTesting

/* ============================================================================
 *  Dua Gen AI — parts of the app hidden for now (owner decision, 14 Dec 2026)
 *
 *  A flag only removes the way IN, so a part comes back by flipping its flag to
 *  `true`. The demo-only screens (agent Mail, API, Live Sites, Connect App and
 *  New Group; Settings Connectors, Channels, Language and Storage) and the other
 *  demo parts were deleted instead (owner, 23 Dec 2026), so they have no flag.
 *
 *  Each flag is `false` in the app, except [websiteTile], [slidesTile],
 *  [agentTeamsTab] and [ruleSuggestions], which are on. Unit tests that still exercise a hidden
 *  part call [showAllForTests] in `@Before` and [resetForTests] in `@After`.
 * ==========================================================================*/
object DuaFeatures {
    /** @mention suggestions in agent and team chats; the Dua AI picker remains available. */
    var mentionPickerEverywhere: Boolean = false
        private set

    /**
     * The Agent Teams sub-tab on the Agents screen. On since the team templates were seeded
     * (15 Dec 2026). Off hides it again;
     * [ai.duagenai.design.feature.agents.ui.AgentsTab.Teams] and the Teams pane stay.
     */
    var agentTeamsTab: Boolean = true
        private set

    /** The Personal / Team badge next to the name on an Agents card. Hidden so the name gets the full width. */
    var agentKindBadge: Boolean = false
        private set

    /** The Website create tile. It makes one private page. On by default. */
    var websiteTile: Boolean = true
        private set

    /** The Slides create tile. It makes one private slide deck. On by default. */
    var slidesTile: Boolean = true
        private set

    /**
     * Rule-based suggestions on an empty Dua AI chat: failed or timed-out tasks, waiting tasks and
     * today's open Next Actions take the place of the fixed starter pills. No model call. On since
     * the owner's "Switch PR banao" (26 Dec 2026); off brings the four fixed starters back.
     */
    var ruleSuggestions: Boolean = true
        private set

    /** Shows every hidden part, so tests written for those screens keep testing them. */
    @VisibleForTesting
    fun showAllForTests() {
        setAll(true)
        websiteTile = true
        slidesTile = true
    }

    /**
     * Back to the app's defaults. Hidden flags go off. The Website and Slides tiles and the
     * Agent Teams tab stay on.
     */
    @VisibleForTesting
    fun resetForTests() {
        setAll(false)
        websiteTile = true
        slidesTile = true
        agentTeamsTab = true
        ruleSuggestions = true
    }

    /** Hides or shows only the Agent Teams tab. [resetForTests] turns it back on. */
    @VisibleForTesting
    fun setAgentTeamsTabForTests(shown: Boolean) {
        agentTeamsTab = shown
    }

    /** Shows or hides only the Personal / Team badge on Agents cards. [resetForTests] hides it. */
    @VisibleForTesting
    fun setAgentKindBadgeForTests(shown: Boolean) {
        agentKindBadge = shown
    }

    /** Hides or shows only the Website tile. [resetForTests] turns it back on. */
    @VisibleForTesting
    fun setWebsiteTileForTests(shown: Boolean) {
        websiteTile = shown
    }

    /** Shows or hides only the rule-based suggestions. [resetForTests] turns them back on. */
    @VisibleForTesting
    fun setRuleSuggestionsForTests(shown: Boolean) {
        ruleSuggestions = shown
    }

    /** Hides or shows only the Slides tile. [resetForTests] turns it back on. */
    @VisibleForTesting
    fun setSlidesTileForTests(shown: Boolean) {
        slidesTile = shown
    }

    private fun setAll(shown: Boolean) {
        mentionPickerEverywhere = shown
        agentTeamsTab = shown
        agentKindBadge = shown
        ruleSuggestions = shown
    }
}
