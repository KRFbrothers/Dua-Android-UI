package ai.duagenai.design.core.common

import androidx.annotation.VisibleForTesting

/* ============================================================================
 *  Dua Gen AI — parts of the app hidden for now (owner decision, 14 Dec 2026)
 *
 *  The keep/cut/add review ("Dua Gen AI: kya hatayein, kya rakhein, kya
 *  jodein") found screens that only show a demo, a "coming soon" note or
 *  numbers that are not real. The owner chose to HIDE them, not delete them:
 *  every flag below only removes the way IN (a Sidebar row, a tile, a button,
 *  a Settings row). The screens, their nav entries and the backend stay, so a
 *  part comes back by flipping its flag to `true`.
 *
 *  Each flag is `false` in the app, except [websiteTile], [slidesTile],
 *  [agentTeamsTab], [agentsInlineSearch] and [agentsCatalogInline], which are on. Unit tests that still exercise a hidden
 *  screen call [showAllForTests] in `@Before` and [resetForTests] in `@After`.
 * ==========================================================================*/
object DuaFeatures {
    /** The Code screen: Sidebar row, Jump back in tile, Morning brief row. */
    var code: Boolean = false
        private set

    /** Sidebar Library, Images, Videos and Meetings rows (each only said "Soon"). */
    var soonRows: Boolean = false
        private set

    /** Create tiles that never generate anything: slides, spreadsheet, music, 3D model. */
    var demoCreateTiles: Boolean = false
        private set

    /** Agent workspace Mail, API and Live Sites (coming soon or empty), and Settings "Agent API". */
    var agentMailApiSites: Boolean = false
        private set

    /** Connectors kept only on the phone: Settings Connectors, agent "Connect app" and workspace Channels. */
    var demoConnectors: Boolean = false
        private set

    /** Settings "Channels for Dua AI" (switches with nothing behind them). */
    var channels: Boolean = false
        private set

    /** Settings Storage (fixed 3.2 GB / 15 GB numbers). */
    var storage: Boolean = false
        private set

    /** Settings Language, Show Link Previews and Message folding (they change nothing). */
    var noEffectSettings: Boolean = false
        private set

    /** Me: following, followers and likes counts, and the Posts / Favorites / Likes tabs (always 0 and empty). */
    var socialProfile: Boolean = false
        private set

    /** The Profile plan pill and Demo badge; no plan is available from the backend. */
    var profilePlanPill: Boolean = false
        private set

    /** The sandbox-runtimes section, whose version and capacity claims are not verified. */
    var runtimeSandbox: Boolean = false
        private set

    /** Native Engine Tools switches; their state is not sent to the server. */
    var engineToolSwitches: Boolean = false
        private set

    /** The local-only MCP Servers section and its add flow in Skill Configuration. */
    var skillConfigMcp: Boolean = false
        private set

    /** The on/off switch in the chat MCP sheet (it never reaches the server). The tool list stays. */
    var mcpToggle: Boolean = false
        private set

    /** @mention suggestions in agent and team chats; the Dua AI picker remains available. */
    var mentionPickerEverywhere: Boolean = false
        private set

    /** Morning brief quick-action rows inside the card (Tasks, Schedule, Code). */
    var briefRows: Boolean = false
        private set

    /** The "Dua AI suggests" section and card on Dua home (fixed copy for now). */
    var homeSuggests: Boolean = false
        private set

    /**
     * The Connectors row on the agent profile. Hidden: it showed a fixed "2 apps connected" and
     * GitHub/Agent switches that changed nothing.
     */
    var agentConnectorsRow: Boolean = false
        private set

    /**
     * The "New Group" entry points (agent profile action and the Chats + menu). Hidden: the screen
     * they open lists a fixed set of agents, not the owner's real ones.
     */
    var createGroup: Boolean = false
        private set

    /**
     * The Agent Teams sub-tab on the Agents screen and the catalog's Teams chip. On since the
     * team templates were seeded (15 Dec 2026). Off hides both again;
     * [ai.duagenai.design.feature.agents.ui.AgentsTab.Teams] and the Teams pane stay.
     */
    var agentTeamsTab: Boolean = true
        private set

    /**
     * The "Search agents" field under the Agents sub-tabs, with the sort toggle on its right.
     * While it shows, the Agents top bar has no search circle. Off brings the old top bar back.
     */
    var agentsInlineSearch: Boolean = true
        private set

    /**
     * The "Ready-made agents" section (catalog agents not installed yet) under the user's own
     * agents. While it shows, the old "Browse ready-made agents" box is hidden. Off brings the box back.
     */
    var agentsCatalogInline: Boolean = true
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

    /** Shows every hidden part, so tests written for those screens keep testing them. */
    @VisibleForTesting
    fun showAllForTests() {
        setAll(true)
        websiteTile = true
        slidesTile = true
    }

    /**
     * Back to the app's defaults. Hidden flags go off. The Website and Slides tiles, the Agent
     * Teams tab, the inline Agents search and the inline ready-made agents stay on.
     */
    @VisibleForTesting
    fun resetForTests() {
        setAll(false)
        websiteTile = true
        slidesTile = true
        agentTeamsTab = true
        agentsInlineSearch = true
        agentsCatalogInline = true
    }

    /** Hides or shows only the Agent Teams tab and the catalog Teams chip. [resetForTests] turns it back on. */
    @VisibleForTesting
    fun setAgentTeamsTabForTests(shown: Boolean) {
        agentTeamsTab = shown
    }

    /** Turns only the inline Agents search on or off. [resetForTests] turns it back on. */
    @VisibleForTesting
    fun setAgentsInlineSearchForTests(shown: Boolean) {
        agentsInlineSearch = shown
    }

    /** Turns only the inline ready-made agents section on or off. [resetForTests] turns it back on. */
    @VisibleForTesting
    fun setAgentsCatalogInlineForTests(shown: Boolean) {
        agentsCatalogInline = shown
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

    /** Hides or shows only the Slides tile. [resetForTests] turns it back on. */
    @VisibleForTesting
    fun setSlidesTileForTests(shown: Boolean) {
        slidesTile = shown
    }

    private fun setAll(shown: Boolean) {
        code = shown
        soonRows = shown
        demoCreateTiles = shown
        agentMailApiSites = shown
        demoConnectors = shown
        channels = shown
        storage = shown
        noEffectSettings = shown
        socialProfile = shown
        profilePlanPill = shown
        runtimeSandbox = shown
        engineToolSwitches = shown
        skillConfigMcp = shown
        mcpToggle = shown
        mentionPickerEverywhere = shown
        briefRows = shown
        homeSuggests = shown
        agentConnectorsRow = shown
        createGroup = shown
        agentTeamsTab = shown
        agentsInlineSearch = shown
        agentsCatalogInline = shown
        agentKindBadge = shown
    }
}
