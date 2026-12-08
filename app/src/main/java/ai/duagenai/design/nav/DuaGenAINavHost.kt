package ai.duagenai.design.nav

import ai.duagenai.design.screens.LocalFailedChatIds
import androidx.compose.runtime.collectAsState
import android.net.Uri
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.testTag
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.ui.DuaOrbDefaults
import ai.duagenai.design.core.ui.DuaOrbState
import ai.duagenai.design.core.ui.EmeraldParticleOrb
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import ai.duagenai.design.DuaGenAIApplication
import ai.duagenai.design.R
import ai.duagenai.design.feature.agents.AgentsRoute
import ai.duagenai.design.feature.agents.AgentsTab
import ai.duagenai.design.feature.agents.AgentsViewModel
import ai.duagenai.design.feature.artifacts.ArtifactsRoute
import ai.duagenai.design.feature.artifacts.ArtifactsViewModel
import ai.duagenai.design.feature.chat.ChatRoute
import ai.duagenai.design.feature.home.HomeRoute
import ai.duagenai.design.feature.home.HomeViewModel
import ai.duagenai.design.feature.memory.MemoryRoute
import ai.duagenai.design.feature.memory.MemoryViewModel
import ai.duagenai.design.feature.settings.AppearanceRoute
import ai.duagenai.design.feature.settings.NotificationsRoute
import ai.duagenai.design.feature.settings.ProfileRoute
import ai.duagenai.design.feature.settings.SettingsRoute
import ai.duagenai.design.feature.settings.SettingsUiEvent
import ai.duagenai.design.feature.settings.SettingsViewModel
import ai.duagenai.design.feature.settings.StorageRoute
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.HasDefaultViewModelProviderFactory
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.MutableCreationExtras
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import ai.duagenai.design.cube.AgentSilhouette
import ai.duagenai.design.cube.AgentSwatch
import ai.duagenai.design.cube.CreateAgentScreen
import ai.duagenai.design.data.AgentItem
import ai.duagenai.design.data.AgentsRepository
import ai.duagenai.design.data.WriteResult
import ai.duagenai.design.data.ArtifactItem
import ai.duagenai.design.data.ArtifactsRepository
import ai.duagenai.design.data.ArtifactsUiState
import ai.duagenai.design.data.canCreateTeamAgents
import ai.duagenai.design.data.AGENT_KIND_PERSONAL
import ai.duagenai.design.data.AGENT_KIND_TEAM
import ai.duagenai.design.data.OFFICIAL_AGENT_ID
import ai.duagenai.design.screens.isOfficialAgentThread
import ai.duagenai.design.core.ui.rememberUrlOpener
import ai.duagenai.design.data.ChatTranscriptStore
import ai.duagenai.design.data.ConversationItem
import ai.duagenai.design.data.ConversationsRepository
import ai.duagenai.design.data.ConversationsUiState
import ai.duagenai.design.data.isOfficialAgentId
import ai.duagenai.design.data.MemoryItem
import ai.duagenai.design.data.MemoryRepository
import ai.duagenai.design.data.RemoteAgentsDataSource
import ai.duagenai.design.data.RemoteArtifactsDataSource
import ai.duagenai.design.data.RemoteConversationsDataSource
import ai.duagenai.design.data.RemoteMemoryDataSource
import ai.duagenai.design.data.RemoteSkillsDataSource
import ai.duagenai.design.data.SettingsStore
import ai.duagenai.design.data.SkillsRepository
import ai.duagenai.design.data.TokenStore
import ai.duagenai.design.data.RemoteAccountDataSource
import ai.duagenai.design.data.RemoteGroupsDataSource
import ai.duagenai.design.screens.FriendGroupScreen
import ai.duagenai.design.screens.FriendGroupsScreen
import ai.duagenai.design.screens.PublicProfileScreen
import android.widget.Toast
import ai.duagenai.design.screens.AGENT_CHAT_ID
import ai.duagenai.design.screens.DUA_AI_TITLE
import ai.duagenai.design.screens.DiscoverScreen
import ai.duagenai.design.core.ui.DrawerDestination
import ai.duagenai.design.screens.AgentWorkspaceDestination
import ai.duagenai.design.screens.DuaAgentApiScreen
import ai.duagenai.design.screens.DuaAgentArtifactsScreen
import ai.duagenai.design.screens.DuaAgentConnectAppScreen
import ai.duagenai.design.screens.DuaAgentLiveSitesScreen
import ai.duagenai.design.screens.DuaAgentMailScreen
import ai.duagenai.design.screens.DuaAgentNewGroupScreen
import ai.duagenai.design.screens.DuaAgentOverviewScreen
import ai.duagenai.design.screens.DuaAgentProfileScreen
import ai.duagenai.design.screens.DuaAgentWorkspaceScreen
import ai.duagenai.design.screens.ChatRow
import ai.duagenai.design.core.ui.DuaAgentSkills
import ai.duagenai.design.screens.GROUP_CHAT_PREFIX
import ai.duagenai.design.screens.isAgentChatId
import ai.duagenai.design.screens.isGroupChatId
import ai.duagenai.design.screens.isUserMadeAgent
import ai.duagenai.design.screens.HomeMode
import ai.duagenai.design.screens.HomeTab
import ai.duagenai.design.screens.HomeBottomNav
import ai.duagenai.design.screens.AddConnectorScreen
import ai.duagenai.design.screens.ChannelsScreen
import ai.duagenai.design.screens.ConnectorsScreen
import ai.duagenai.design.screens.CreateKindScreen
import ai.duagenai.design.screens.DEFAULT_CHANNEL_STATE
import ai.duagenai.design.screens.DEFAULT_CONNECTOR_STATE
import ai.duagenai.design.screens.LanguageScreen
import ai.duagenai.design.screens.LoginScreen
import ai.duagenai.design.screens.ProfileListScreen
import ai.duagenai.design.screens.RuntimesScreen
import ai.duagenai.design.core.ui.SidebarDrawer
import ai.duagenai.design.screens.SkillConfigScreen
import ai.duagenai.design.feature.voice.VoiceLiveRoute
import ai.duagenai.design.screens.SkillLibraryScreen
import ai.duagenai.design.data.RemoteBuildApi
import ai.duagenai.design.data.RemoteImagineApi
import ai.duagenai.design.screens.AgentCatalogScreen
import ai.duagenai.design.screens.AgentTeamsPane
import ai.duagenai.design.screens.decodeChannels
import ai.duagenai.design.screens.decodeConnectors
import ai.duagenai.design.screens.encodeChannels
import ai.duagenai.design.screens.encodeConnectors
import ai.duagenai.design.screens.linesOf
import ai.duagenai.design.screens.madeAgentLine
import ai.duagenai.design.screens.withMadeAgentIds
import ai.duagenai.design.screens.withoutMadeAgent
import ai.duagenai.design.screens.plusLine
import ai.duagenai.design.screens.profileAgentRows
import ai.duagenai.design.screens.profileArtifactRows
import ai.duagenai.design.screens.profileChatRows
import ai.duagenai.design.screens.APP_LANGUAGES
import ai.duagenai.design.screens.CatalogApp
import ai.duagenai.design.screens.ConnectorRow
import ai.duagenai.design.screens.ThemeMode
import ai.duagenai.design.screens.demoArtifacts
import ai.duagenai.design.screens.sampleMemories
import ai.duagenai.design.screens.MeetingNotesScreen
import ai.duagenai.design.screens.sampleMeetingNote
import ai.duagenai.design.screens.NextActionsScreen
import ai.duagenai.design.screens.NotificationsInboxScreen
import ai.duagenai.design.screens.SearchCommand
import ai.duagenai.design.screens.SearchKind
import ai.duagenai.design.screens.SearchResult
import ai.duagenai.design.screens.SearchScreen
import ai.duagenai.design.screens.sampleNextActions
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.rememberReduceMotion
import kotlinx.coroutines.launch

/* ============================================================================
 *  Dua Gen AI — navigation
 *
 *  The kit shipped seven screens as standalone composables with no host, so
 *  "Change cube" on Profile had nowhere to go. This is the minimal wiring:
 *  Navigation Compose (the library the screens were already written against),
 *  one NavHost, and ONE CubeStore instance hoisted here.
 *
 *  Why the store lives here and not in each screen:
 *      `CubeStore.selected` is a single Flow. Collecting it once at the host and
 *      passing the id down means Profile, Home's top bar, the drawer footer and
 *      the picker all read the same value — there is no second copy that can
 *      drift. Saving writes the store, the Flow emits, and every screen that
 *      takes `cubeId` recomposes on its own. No manual refresh, no event bus.
 *
 *  THE NEW SHELL — sidebar drawer
 *  ------------------------------
 *  Home's hamburger opens [SidebarDrawer]. The drawer is hosted here with M3's
 *  [ModalNavigationDrawer], which supplies the scrim, the swipe-to-dismiss and
 *  the open/close animation. That is the existing M3 pattern, so no custom
 *  animation code and no new navigation framework is introduced.
 *
 *  The drawer state is hoisted here rather than inside HomeScreen because the
 *  drawer is a sibling of the NavHost, not a child of Home: it must be able to
 *  cover the whole app surface, and it must survive a Home recomposition.
 *
 *  The Dua | Agent mode is also hoisted here, with `rememberSaveable`, so a
 *  configuration change (rotation, dark-mode toggle) does not silently reset the
 *  user's chosen mode.
 *
 *  What is deliberately NOT here:
 *      Chat, Agents and Discover do not take the saved cube. Chat derives its
 *      cube from the `chatId` it opens; Agents/Discover carry a per-entity cube.
 *      Changing the avatar therefore never rewrites a conversation or an agent.
 *
 *  Chat is reached from a DRAWER HISTORY ROW, never from the bottom bar: the row
 *  passes its `chatId` and `name` into `chat/{chatId}?title={title}`, and
 *  ChatScreen derives its cube from that id with the same
 *  `CubeCatalog.forEntity` the row used. Back pops to Home.
 *
 *  SETTINGS is reached from the DRAWER FOOTER AVATAR. The route and its
 *  `SettingsScreen` destination already existed; the avatar now navigates
 *  there through the same `navController.navigate(...)` every other
 *  destination uses — no new route, no new screen. PROFILE is reached via
 *  Settings → Edit profile or the Me tab's avatar. Back from Settings pops to whatever opened
 *  the drawer, which is Home in the normal flow.
 *
 *  Why not from Home: Dua's home is deliberately empty (Dua is a chatbot, not an
 *  agent host), so it draws no chat list. The drawer's history section is the
 *  one place conversations are listed, and until real chats exist it renders
 *  the honest empty state — no sample rows.
 * ==========================================================================*/

/** Every destination, in one place so a typo cannot silently create a new route. */
object DuaGenAIRoutes {
    const val HOME = "home"
    const val AGENTS = "agents"
    const val DISCOVER = "discover"
    const val MEMORY = "memory"
    const val ARTIFACTS = "artifacts"
    /** The Space surface: Artifacts | Memory in one shell, plus the Memory graph (v43 kit). */
    const val SPACE = SPACE_ROUTE
    const val PROFILE = "profile"
    /** The Me tab: the user's public profile (Teamily layout, no dock). */
    const val ME = "me"
    const val SETTINGS = "settings"
    /** Settings → Friend groups (Phase 2). */
    const val FRIEND_GROUPS = "friend_groups"
    const val LOGIN = "login"
    const val APPEARANCE = "appearance"
    const val STORAGE = "storage"
    const val NOTIFICATIONS = "notifications"
    /** The notifications inbox (Stitch "Notifications"), opened from the Space and Me bells. */
    const val NOTIFICATION_INBOX = "notifications/inbox"
    const val PROFILE_CHATS = "profile/chats"
    const val PROFILE_AGENTS = "profile/agents"
    const val PROFILE_ARTIFACTS = "profile/artifacts"
    const val SETTINGS_CONNECTORS = "settings/connectors"
    const val SETTINGS_ADD_CONNECTOR = "settings/connectors/add"
    const val SETTINGS_RUNTIMES = "settings/runtimes"
    const val SETTINGS_LANGUAGE = "settings/language"
    const val SETTINGS_CHANNELS = "settings/channels"
    const val SETTINGS_SKILLS = "settings/skills"
    /** Skill Library: browse / upload / create / installed. `readOnly` is a friend's agent. */
    const val SKILL_LIBRARY = "skills/library?readOnly={readOnly}"
    /** Agent catalog: ready-made agents with a Chat button (`/api/agents/catalog`). */
    const val AGENT_CATALOG = "agents/catalog"

    fun skillLibrary(readOnly: Boolean = false): String = "skills/library?readOnly=$readOnly"
    const val VOICE_LIVE = "voice/live"
    /** Search over chats, agents and Space, opened from the drawer header. */
    const val SEARCH = "search"
    const val CREATE = "create/{kind}"

    fun create(kind: String): String = "create/${Uri.encode(kind)}"

    // Agent profile & workspace (approved SVG set 01..13), reused
    // for EVERY agent: each route carries the agent's chat id and display
    // name. Both default to Dua AI, so Dua AI behaves consistently across tabs.
    private const val AGENT_ARGS = "?agentId={agentId}&name={name}"
    const val AGENT_PROFILE = "agent/profile$AGENT_ARGS"
    const val AGENT_CONNECT_APP = "agent/connect_app$AGENT_ARGS"
    const val AGENT_WORKSPACE = "agent/workspace$AGENT_ARGS"
    const val AGENT_OVERVIEW = "agent/overview$AGENT_ARGS"
    const val AGENT_ARTIFACTS = "agent/artifacts$AGENT_ARGS"
    const val AGENT_API = "agent/api$AGENT_ARGS"
    const val AGENT_LIVE_SITES = "agent/live_sites$AGENT_ARGS"
    const val AGENT_MAIL = "agent/mail$AGENT_ARGS"
    const val AGENT_NEW_GROUP = "agent/new_group$AGENT_ARGS"
    const val MEETING_NOTES = "agent/meeting_notes$AGENT_ARGS"
    const val NEXT_ACTIONS = "agent/next_actions$AGENT_ARGS"

    /**
     * Builds one of the AGENT_* routes for [agentId] / [name]. Both are
     * URL-encoded, like [chat], because a name can hold `/`, `?` or `&`.
     */
    fun agent(route: String): String = agent(route, AGENT_CHAT_ID, DUA_AI_TITLE)
    fun agent(route: String, agentId: String): String = agent(route, agentId, DUA_AI_TITLE)
    fun agent(route: String, agentId: String, name: String): String {
        val base = route.substringBefore('?')
        return "$base?agentId=${Uri.encode(agentId)}&name=${Uri.encode(name)}"
    }
    /** Create Agent: opened only from Agent home's plus menu. */
    const val CREATE_AGENT = "agent/create"

    /**
     * `chat/{chatId}?title={title}&message={message}` — the title is optional
     * and display-only; `message` is a NEW thread's first message (Dua home's
     * composer), sent once by ChatScreen.
     */
    const val CHAT = "chat/{chatId}?title={title}&message={message}"

    /**
     * Builds a chat route.
     *
     * The title is URL-encoded because a chat name can contain `/`, `?` or a
     * space, any of which would otherwise split the path and break the match.
     * The cube is never derived from the title — only from [chatId] — so a
     * rename cannot change a conversation's avatar.
     */
    fun chat(chatId: String, title: String, message: String? = null): String =
        "chat/${Uri.encode(chatId)}?title=${Uri.encode(title)}" +
            if (message.isNullOrBlank()) "" else "&message=${Uri.encode(message)}"

    /** Title of a new Dua thread started from Dua home's composer. */
    const val DUA_THREAD_TITLE = "Dua"

    /** A fresh, never-reused chat id for a new Dua thread. */
    fun newDuaChatId(): String = "dua-${java.util.UUID.randomUUID()}"
}

/** The `agentId` / `name` arguments every AGENT_* route declares (Dua AI by default). */
private val agentArguments = listOf(
    navArgument("agentId") {
        type = NavType.StringType
        defaultValue = AGENT_CHAT_ID
    },
    navArgument("name") {
        type = NavType.StringType
        defaultValue = DUA_AI_TITLE
    },
)

private fun NavBackStackEntry.agentId(): String =
    arguments?.getString("agentId").orEmpty().ifBlank { AGENT_CHAT_ID }

private fun NavBackStackEntry.agentName(): String =
    arguments?.getString("name").orEmpty().ifBlank { DUA_AI_TITLE }

/**
 * The dock tab a route belongs to, or null when the route is not one of the
 * five tab destinations. Home is the Chats tab.
 */
internal fun homeTabFor(route: String?): HomeTab? = when (route) {
    DuaGenAIRoutes.HOME -> HomeTab.Chats
    DuaGenAIRoutes.AGENTS -> HomeTab.Managed
    DuaGenAIRoutes.DISCOVER -> HomeTab.Discover
    // The Space tab is the artifact library: same route, same screen, new name.
    DuaGenAIRoutes.ARTIFACTS -> HomeTab.Space
    DuaGenAIRoutes.SPACE -> HomeTab.Space
    // The Me tab is the public profile; Edit profile (PROFILE) is pushed from it.
    DuaGenAIRoutes.ME -> HomeTab.Me
    else -> null
}

/**
 * Bottom-dock navigation, the M3 pattern: Chats pops back to Home; any other
 * tab replaces whatever tab sits above Home (popUpTo Home, saving its state),
 * is single-top, and restores its saved state. The stack is therefore never
 * deeper than Home + one tab, and Back from a tab returns Home.
 */
internal fun NavController.navigateToTab(tab: HomeTab) {
    val route = when (tab) {
        HomeTab.Chats -> {
            popBackStack(DuaGenAIRoutes.HOME, inclusive = false)
            return
        }
        HomeTab.Managed -> DuaGenAIRoutes.AGENTS
        HomeTab.Discover -> DuaGenAIRoutes.DISCOVER
        HomeTab.Space -> DuaGenAIRoutes.ARTIFACTS
        HomeTab.Me -> DuaGenAIRoutes.ME
    }
    navigate(route) {
        popUpTo(DuaGenAIRoutes.HOME) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/**
 * The app's single navigation graph, wrapped in the sidebar drawer.
 *
 * @param navController hoisted so a caller (a test, a deep link) can drive it.
 */
@Composable
@Suppress("ComposableCallWithoutComposePlugin")
fun DuaGenAINavHost(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
    /**
     * Seed for the signed-out in-memory source.
     *
     * EMPTY by default, and that is the production behaviour: a build must never
     * ship fake rows. It exists as a parameter so a test (or a `@Preview`) can
     * supply fixtures and exercise the loaded grid without a backend. Nothing in
     * `app/src/main` passes a non-empty value.
     */
    signedOutArtifacts: List<ArtifactItem> = emptyList(),
    /** Seed for the signed-out in-memory Memory source. Empty by default. */
    signedOutMemories: List<MemoryItem> = emptyList(),
    /**
     * Test seam: when set, the host uses this conversations repository instead
     * of building one from [TokenStore]. Production never passes it.
     */
    conversationsRepositoryOverride: ConversationsRepository? = null,
    /** Account calls (name sync); a test passes one with a fake transport. */
    accountDataSourceOverride: RemoteAccountDataSource? = null,
    /** Test seam for the agents repository. Production never passes it. */
    agentsRepositoryOverride: AgentsRepository? = null,
    /** Test seam for the skills repository. Production never passes it. */
    skillsRepositoryOverride: SkillsRepository? = null,
) {
    val context = LocalContext.current
    // The app-scoped dependencies (Phase 1 DI). Null under `@Preview` and any
    // host whose Application is not DuaGenAIApplication; every use below then
    // falls back to building the dependency here, exactly as before.
    val container = remember(context) { (context.applicationContext as? DuaGenAIApplication)?.containerOrNull }
    val settings = remember(context, container) {
        container?.settingsStore ?: SettingsStore(context.applicationContext)
    }
    val accountDataSource = remember(accountDataSourceOverride, container) {
        accountDataSourceOverride ?: container?.accountDataSource ?: RemoteAccountDataSource()
    }
    val groupsDataSource = remember { RemoteGroupsDataSource() }
    val nameSyncFailedText = stringResource(R.string.profile_name_sync_failed)
    val agentTeamDefaultTitle = stringResource(R.string.agent_team_default_title)
    // The Artifacts data source. Created once here and passed into the screen,
    // so the screen holds no data of its own.
    //
    // WHICH SOURCE: the live backend when a session token exists, the in-memory
    // source otherwise. Without a token the live service answers 401 anyway, so
    // the signed-out state is an honest EMPTY list rather than fake rows.
    //
    // THE KEY IS OBSERVABLE STATE, NOT A PLAIN VAR.
    // This used to be `val sessionToken = TokenStore.token` with
    // `remember(sessionToken)`. `TokenStore.token` was a plain `@Volatile var`,
    // which Compose cannot observe — so signing in would NOT have recomposed
    // this function and the app would have stayed on the demo source until the
    // next process start. `TokenStore.session` is a StateFlow, collected here,
    // so a sign-in rebuilds both repositories immediately.
    val sessionToken by TokenStore.session.collectAsStateWithLifecycle()
    //
    // The container owns the production repositories and rebuilds them when the
    // token changes, the same contract as `remember(sessionToken)`. A non-empty
    // signed-out seed (tests, previews) still gets its own repository here.
    val artifactsRepository = remember(sessionToken, signedOutArtifacts, container) {
        container?.takeIf { signedOutArtifacts.isEmpty() }?.artifactsRepository ?: ArtifactsRepository(
            dataSource = if (sessionToken != null) RemoteArtifactsDataSource() else null,
            // Signed out: no fake rows. The empty state is the truth.
            seed = signedOutArtifacts,
        )
    }
    // The Memory data source, the same shape as the Artifacts one: created once
    // here and passed down, so the screen holds no data of its own and
    // pull-to-refresh has a `load()` to re-run.
    val memoryRepository = remember(sessionToken, signedOutMemories, container) {
        container?.takeIf { signedOutMemories.isEmpty() }?.memoryRepository ?: MemoryRepository(
            dataSource = if (sessionToken != null) RemoteMemoryDataSource() else null,
            seed = signedOutMemories,
        )
    }
    val builtConversationsRepository = remember(sessionToken, container) {
        container?.conversationsRepository ?: ConversationsRepository(
            dataSource = if (sessionToken != null) RemoteConversationsDataSource() else null,
        )
    }
    val conversationsRepository = conversationsRepositoryOverride ?: builtConversationsRepository
    val builtAgentsRepository = remember(sessionToken, container) {
        container?.agentsRepository ?: AgentsRepository(
            dataSource = if (sessionToken != null) RemoteAgentsDataSource() else null,
        )
    }
    val agentsRepository = agentsRepositoryOverride ?: builtAgentsRepository
    val builtSkillsRepository = remember(sessionToken, container) {
        container?.skillsRepository ?: SkillsRepository(
            dataSource = if (sessionToken != null) RemoteSkillsDataSource() else null,
        )
    }
    val skillsRepository = skillsRepositoryOverride ?: builtSkillsRepository

    // Phase 3: the four tab ViewModels are activity-scoped (same owner as this
    // host and as ChatTranscriptStore) so the drawer, the dock's Space dot and
    // the tab screens share one snapshot. [bind] is called whenever Phase 1
    // hands us a new repository after a sign-in or sign-out.
    val tabFactory = remember(context) {
        (context.applicationContext as? DuaGenAIApplication)?.containerOrNull?.viewModelFactory
    }
    val homeViewModel: HomeViewModel = viewModel(factory = tabFactory ?: HomeViewModel.Factory)
    val agentsViewModel: AgentsViewModel = viewModel(factory = tabFactory ?: AgentsViewModel.Factory)
    val memoryViewModel: MemoryViewModel = viewModel(factory = tabFactory ?: MemoryViewModel.Factory)
    val tabOwner = checkNotNull(LocalViewModelStoreOwner.current)
    val tabExtras = MutableCreationExtras(
        if (tabOwner is HasDefaultViewModelProviderFactory) {
            tabOwner.defaultViewModelCreationExtras
        } else {
            CreationExtras.Empty
        },
    ).apply { set(ArtifactsViewModel.SETTINGS_KEY, settings) }
    val artifactsViewModel: ArtifactsViewModel = viewModel(
        factory = tabFactory ?: ArtifactsViewModel.Factory,
        extras = tabExtras,
    )
    val settingsViewModel: SettingsViewModel = viewModel(
        factory = tabFactory ?: SettingsViewModel.Factory,
    )
    LaunchedEffect(settings, accountDataSource) {
        settingsViewModel.bind(
            settings = settings,
            account = accountDataSource,
            clearSession = { TokenStore.clearEncryptedToken(context.applicationContext) },
            isSignedIn = { TokenStore.isSignedIn },
        )
    }
    LaunchedEffect(conversationsRepository) {
        homeViewModel.bind(conversationsRepository)
        conversationsRepository.load()
    }
    LaunchedEffect(agentsRepository) {
        agentsViewModel.bindAgents(agentsRepository)
        homeViewModel.bindAgents(agentsRepository)
        agentsRepository.load()
    }
    LaunchedEffect(skillsRepository) {
        agentsViewModel.bindSkills(skillsRepository)
        skillsRepository.load()
    }
    LaunchedEffect(artifactsRepository) {
        artifactsViewModel.bind(artifactsRepository)
        artifactsRepository.load()
    }

    val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()
    val conversationsState = homeState.conversationsState
    val conversations = homeState.conversations
    val mode = homeState.mode

    val agentsTabState by agentsViewModel.uiState.collectAsStateWithLifecycle()
    val remoteAgents = agentsTabState.agents
    val remoteSkills = agentsTabState.skills

    val artifactsTabState by artifactsViewModel.uiState.collectAsStateWithLifecycle()
    val hasUnreadSpace = artifactsTabState.hasUnreadSpace

    val scope = rememberCoroutineScope()
    val retryConversations: () -> Unit = homeViewModel::retry
    val openSignIn: () -> Unit = { navController.navigate(DuaGenAIRoutes.SETTINGS) }
    // ONE transcript store for every thread, scoped to the host (not to a
    // chat's back-stack entry), so an agent profile's "Clear Chat History"
    // clears the same transcript the thread shows.
    val transcriptStore: ChatTranscriptStore = viewModel()

    // Settings / Profile / Appearance / Notifications / Storage, collected once
    // from the activity-scoped ViewModel so the drawer, the theme wrapper and
    // every settings destination share one snapshot.
    val settingsState by settingsViewModel.uiState.collectAsStateWithLifecycle()
    val themeMode = settingsState.themeMode
    val profilePhotoPath = settingsState.profilePhotoPath
    val mutedAgents = settingsState.mutedAgents
    val pinnedAgents = settingsState.pinnedAgents
    val profileName = settingsState.profileName
    val profileUsername = settingsState.profileUsername

    LaunchedEffect(settingsViewModel) {
        settingsViewModel.events.collect { event ->
            when (event) {
                is SettingsUiEvent.ShowMessage ->
                    Toast.makeText(context, event.message, Toast.LENGTH_SHORT).show()
                SettingsUiEvent.SignedOut ->
                    navController.navigate(DuaGenAIRoutes.HOME) {
                        popUpTo(DuaGenAIRoutes.HOME) { inclusive = true }
                        launchSingleTop = true
                    }
            }
        }
    }

    // Drawer state — hoisted so the drawer can cover the whole app surface and
    // survive a Home recomposition. `rememberDrawerState` is M3's own holder; it
    // carries the animation and the swipe gesture.
    val drawerState = rememberDrawerState(DrawerValue.Closed)

    // The app launches into Dua home (greeting, starters, composer, pill).
    // Dua home's top bar has the Dua | Agent switch; from Agent home the
    // drawer's Dua | Agent toggle (TalkBack: "Switch to Dua mode") switches back.
// The thread composer's agent tools — which Dua AI skills are on and
    // whether MCP tools are enabled. Hoisted here (not per thread) so the choice
    // is one app-wide setting every thread's composer reads. Default: all five
    // skills on, MCP on. Persisted, so it survives rotation and a restart.
    var enabledSkillsRaw by rememberPersistedString("enabled_skills", DuaAgentSkills.ids.joinToString(","))
    val enabledSkills: List<String> = enabledSkillsRaw.split(',').filter { it.isNotEmpty() }
    val setEnabledSkills: (List<String>) -> Unit = { enabledSkillsRaw = it.joinToString(",") }
    var mcpEnabledRaw by rememberPersistedString("mcp_enabled", "1")
    val mcpEnabled: Boolean = mcpEnabledRaw == "1"

    // Which bottom-nav item is highlighted. DERIVED from the current back
    // stack entry, not stored: the dock can never claim a tab the NavHost is
    // not showing (the old stored value stayed on Discover/Memory/Artifacts
    // after Back to Home). Off the five tab routes it falls back to Chats.
    val backStackEntry by navController.currentBackStackEntryAsState()
    val selectedTab = homeTabFor(backStackEntry?.destination?.route) ?: HomeTab.Chats
    // The one dock, shared by Home (Agent mode) and the four tab screens.
    // On these tabs the Dua orb sits above the dock as a plain orb (no pill,
    // so it covers no content); Home shows the Ask Dua pill instead (owner's
    // choice, 7 Dec 2026). Tap opens Dua AI, hold opens Voice Live.
    val tabDock: @Composable () -> Unit = {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.End,
        ) {
            EmeraldParticleOrb(
                state = DuaOrbState.Idle,
                onClick = {
                    navController.navigate(DuaGenAIRoutes.chat(AGENT_CHAT_ID, DUA_AI_TITLE))
                },
                onLongClick = { navController.navigate(DuaGenAIRoutes.VOICE_LIVE) },
                size = DuaOrbDefaults.FabSize,
                modifier = Modifier
                    .padding(
                        end = LocalDuaGenAISpacing.current.homeGutter,
                        bottom = LocalDuaGenAISpacing.current.smd,
                    )
                    .testTag("tab_orb_fab"),
            )
            HomeBottomNav(
                selected = selectedTab,
                onSelect = { tab -> navController.navigateToTab(tab) },
                // The Me tab shows the user's own photo, the same one the Profile
                // screen shows. Null draws the panda mark.
                userPhotoPath = profilePhotoPath,
                // The Space dot. It was drawn but never fed, so it could not appear.
                hasUnreadSpace = hasUnreadSpace,
            )
        }
    }

    // Agents the user made in Create Agent. Newline-separated so
    // rememberSaveable can keep them.
    var madeAgents by rememberPersistedString("made_agents", "")
    // A madeAgents string restored from an older build has lines without a
    // stable id: write their derived ids in once, so they never shift again.
    LaunchedEffect(madeAgents) {
        val migrated = withMadeAgentIds(madeAgents)
        if (migrated != madeAgents) madeAgents = migrated
    }
    var connectorState by rememberPersistedString("connector_state", DEFAULT_CONNECTOR_STATE)
    var recentConnectors by rememberPersistedString("recent_connectors", "")
    var channelState by rememberPersistedString("channel_state", DEFAULT_CHANNEL_STATE)
    var languageId by rememberPersistedString("language_id", "en")
    val connectors = decodeConnectors(connectorState)
    val channels = decodeChannels(channelState)
    val languageLabel = APP_LANGUAGES.firstOrNull { it.id == languageId }?.label ?: "English"

    // The drawer highlights no row (ChatGPT style), so no selection is derived.

    val isDark = when (themeMode) {
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
        ThemeMode.System -> isSystemInDarkTheme()
    }

    DuaGenAITheme(darkTheme = isDark) {
    val layoutDirection = if (languageId == "ar") LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(
        LocalLayoutDirection provides layoutDirection,
    ) {
    ModalNavigationDrawer(
        modifier = modifier,
        drawerState = drawerState,
        // The scrim is M3's own; tapping it closes the drawer, which is the
        // "scrim tap par band hota hai" behaviour, for free. Agent home has no
        // menu button (Teamily's header is logo · name · plus only), so there
        // a swipe from the left edge opens the drawer too.
        gesturesEnabled = drawerState.isOpen ||
            (mode == HomeMode.Agent && backStackEntry?.destination?.route == DuaGenAIRoutes.HOME),
        drawerContent = {
            SidebarDrawer(
                // No hardcoded identity: the avatar only says "Signed in" /
                // "Not signed in" until a real session supplies a name.
                signedIn = sessionToken != null,
                mode = mode,
                photoPath = profilePhotoPath,
                // The SAME list Home renders — one source, so a history row and
                // its Home row can never disagree about a name or a cube.
                history = remember(conversations) {
                    conversations.map { ChatRow(it.id, it.title) }
                },
                historyState = conversationsState,
                onRetryHistory = retryConversations,
                onSignIn = openSignIn,
                onSelect = { destination ->
                    scope.launch { drawerState.close() }
                    when (destination) {
                        // New chat (the drawer's green "Chat" pill) returns to the list. A real app would create
                        // a conversation here; the kit has no such screen.
                        DrawerDestination.NewChat -> navController.navigate(DuaGenAIRoutes.HOME) {
                            popUpTo(DuaGenAIRoutes.HOME) { inclusive = true }
                            launchSingleTop = true
                        }
                        DrawerDestination.FriendGroups ->
                            navController.navigate(DuaGenAIRoutes.FRIEND_GROUPS) { launchSingleTop = true }
                        // Library / Images / Computer / Videos have no screen
                        // yet. The drawer answers them itself with the "Jaldi
                        // aa raha hai" snackbar and never calls onSelect.
                        DrawerDestination.Library,
                        DrawerDestination.Images,
                        DrawerDestination.Computer,
                        DrawerDestination.Videos -> Unit
                    }
                },
                // The Dua | Agent toggle under the drawer title. A segment tap
                // closes the drawer and opens THAT mode's home. Agent home has
                // no pill, so this is its way back to Dua.
                onModeChange = { target ->
                    scope.launch { drawerState.close() }
                    homeViewModel.setMode(target)
                    navController.navigate(DuaGenAIRoutes.HOME) {
                        popUpTo(DuaGenAIRoutes.HOME) { inclusive = true }
                        launchSingleTop = true
                    }
                },
                onOpenChat = { chatId, title ->
                    scope.launch { drawerState.close() }
                    navController.navigate(DuaGenAIRoutes.chat(chatId, title))
                },
                // The drawer footer's avatar opens SETTINGS. Profile is
                // reached only via Settings → Edit profile. The drawer
                // closes first, exactly like a history row, so the destination
                // is revealed in the pain area rather than behind the sheet.
                onOpenProfile = {
                    scope.launch { drawerState.close() }
                    navController.navigate(DuaGenAIRoutes.SETTINGS)
                },
                onOpenSearch = {
                    scope.launch { drawerState.close() }
                    navController.navigate(DuaGenAIRoutes.SEARCH) { launchSingleTop = true }
                },
            )
        },
    ) {
        val failedChatIds by transcriptStore.failedChats.collectAsState()
        val navGraph: NavGraphBuilder.() -> Unit = {
            composable(DuaGenAIRoutes.HOME) {
                HomeRoute(
                    viewModel = homeViewModel,
                    onOpenDrawer = { scope.launch { drawerState.open() } },
                    // Dua home's composer: every Send starts a NEW Dua thread
                    // (fresh chat id) carrying that first message.
                    onSendDuaMessage = { text ->
                        navController.navigate(
                            DuaGenAIRoutes.chat(
                                DuaGenAIRoutes.newDuaChatId(),
                                DuaGenAIRoutes.DUA_THREAD_TITLE,
                                message = text,
                            ),
                        )
                    },
                    // The top bar's right button is a gear in Dua mode and a plus
                    // in Agent mode, so the two callbacks are separate.
                    // Dua home's + sheet: Create tiles open the same create
                    // route a thread's + sheet uses.
                    onOpenCreate = { kind -> navController.navigate(DuaGenAIRoutes.create(kind)) },
                    onOpenVoiceLive = { navController.navigate(DuaGenAIRoutes.VOICE_LIVE) },
                    onOpenSettings = { navController.navigate(DuaGenAIRoutes.SETTINGS) },
                    onNewChat = { navController.navigate(DuaGenAIRoutes.HOME) },
                    // Every tab has a destination (see [navigateToTab]).
                    // `HomeTab.Managed` is shown as "Agents" and opens the
                    // agents route. Home is the Chats tab.
                    onSelectTab = { tab -> navController.navigateToTab(tab) },
                    selectedTab = selectedTab,
                    userPhotoPath = profilePhotoPath,
                    // Home's own dock is a second HomeBottomNav, so it needs the
                    // same flag or the dot would appear on four tabs and not here.
                    hasUnreadSpace = hasUnreadSpace,
                    // Both the hero card and the pinned "Dua AI" row open the
                    // single official Dua AI engine thread ([AGENT_CHAT_ID]).
                    // The listed chats below use the same chat route as the drawer.
                    onOpenDuaAiChat = {
                        navController.navigate(
                            DuaGenAIRoutes.chat(AGENT_CHAT_ID, DUA_AI_TITLE),
                        )
                    },
                    onOpenListedChat = { chatId, title ->
                        navController.navigate(DuaGenAIRoutes.chat(chatId, title))
                    },
                    onSignIn = openSignIn,
                    onCreateAgent = { navController.navigate(DuaGenAIRoutes.CREATE_AGENT) },
                    onNewGroup = { navController.navigate(DuaGenAIRoutes.agent(DuaGenAIRoutes.AGENT_NEW_GROUP)) },
                )
            }

            composable(DuaGenAIRoutes.PROFILE) {
                ProfileRoute(
                    viewModel = settingsViewModel,
                    nameSyncFailedMessage = nameSyncFailedText,
                    onBack = { navController.popBackStack() },
                    chatCount = profileChatRows().size,
                    agentCount = profileAgentRows(linesOf(madeAgents)).size,
                    artifactCount = profileArtifactRows().size,
                    onOpenChats = { navController.navigate(DuaGenAIRoutes.PROFILE_CHATS) },
                    onOpenAgents = { navController.navigate(DuaGenAIRoutes.PROFILE_AGENTS) },
                    onOpenArtifacts = { navController.navigate(DuaGenAIRoutes.PROFILE_ARTIFACTS) },
                )
            }

            // The Me tab. A pushed-style screen with a back arrow and no dock,
            // per the approved Penpot "Me" board.
            composable(DuaGenAIRoutes.ME) {
                PublicProfileScreen(
                    onBack = { navController.popBackStack() },
                    onOpenSettings = { navController.navigate(DuaGenAIRoutes.SETTINGS) },
                    displayName = profileName,
                    username = profileUsername,
                    agents = remoteAgents.map { it.name },
                    photoPath = profilePhotoPath,
                    onEditProfile = { navController.navigate(DuaGenAIRoutes.PROFILE) },
                    onOpenContacts = { navController.navigate(DuaGenAIRoutes.FRIEND_GROUPS) },
                    onOpenNotifications = { navController.navigate(DuaGenAIRoutes.NOTIFICATION_INBOX) },
                )
            }

            composable(DuaGenAIRoutes.PROFILE_CHATS) {
                val rows = profileChatRows()
                ProfileListScreen(
                    title = "Chats",
                    kicker = "Conversations",
                    rows = rows,
                    onBack = { navController.popBackStack() },
                    onOpenRow = { row ->
                        navController.navigate(DuaGenAIRoutes.chat(row.id, row.title))
                    },
                )
            }
            composable(DuaGenAIRoutes.PROFILE_AGENTS) {
                ProfileListScreen(
                    title = "Agents",
                    kicker = "Your agents",
                    rows = profileAgentRows(linesOf(madeAgents)),
                    onBack = { navController.popBackStack() },
                    onOpenRow = { row ->
                        navController.navigate(DuaGenAIRoutes.chat(row.id, row.title))
                    },
                )
            }
            composable(DuaGenAIRoutes.PROFILE_ARTIFACTS) {
                ProfileListScreen(
                    title = "Artifacts",
                    kicker = "Saved outputs",
                    rows = profileArtifactRows(),
                    onBack = { navController.popBackStack() },
                    onOpenRow = { _ -> },
                )
            }

            composable(DuaGenAIRoutes.APPEARANCE) {
                AppearanceRoute(
                    viewModel = settingsViewModel,
                    onBack = { navController.popBackStack() },
                )
            }

            composable(DuaGenAIRoutes.STORAGE) {
                StorageRoute(
                    viewModel = settingsViewModel,
                    onBack = { navController.popBackStack() },
                )
            }

            composable(DuaGenAIRoutes.NOTIFICATIONS) {
                NotificationsRoute(
                    viewModel = settingsViewModel,
                    onBack = { navController.popBackStack() },
                )
            }

            composable(DuaGenAIRoutes.CREATE_AGENT) {
                // Team agents: only the Dua AI owner (the account that may edit
                // the official agent) sees the switch; the backend checks it too.
                val createAgent = { team: Boolean ->
                    { name: String, silhouette: AgentSilhouette, swatch: AgentSwatch, description: String, prompt: String ->
                        scope.launch {
                            agentsRepository.add(
                                AgentItem(
                                    id = "agent_${java.util.UUID.randomUUID()}",
                                    name = name,
                                    description = description.ifBlank { "Custom Agent ($name)" },
                                    systemPrompt = prompt,
                                    mode = "agent",
                                    icon = silhouette.name,
                                    color = swatch.name,
                                    kind = if (team) AGENT_KIND_TEAM else AGENT_KIND_PERSONAL,
                                )
                            )
                        }
                        madeAgents = plusLine(
                            withMadeAgentIds(madeAgents),
                            madeAgentLine(name, silhouette.name, swatch.name),
                        )
                        // Land on the Agents list; Back from there returns to
                        // Agent home, not to a filled-in form.
                        navController.navigate(DuaGenAIRoutes.PROFILE_AGENTS) {
                            popUpTo(DuaGenAIRoutes.CREATE_AGENT) { inclusive = true }
                        }
                        Unit
                    }
                }
                CreateAgentScreen(
                    onGeneratePrompt = { description, name -> agentsRepository.generatePrompt(description, name) },
                    onCreate = createAgent(false),
                    onCreateTeam = if (canCreateTeamAgents(remoteAgents)) createAgent(true) else null,
                    onCancel = { navController.popBackStack() },
                )
            }

            composable(
                route = DuaGenAIRoutes.CHAT,
                arguments = listOf(
                    navArgument("chatId") { type = NavType.StringType },
                    navArgument("title") {
                        type = NavType.StringType
                        defaultValue = ""
                    },
                    navArgument("message") {
                        type = NavType.StringType
                        defaultValue = ""
                    },
                ),
            ) { entry ->
                val chatId = entry.arguments?.getString("chatId").orEmpty()
                val title = entry.arguments?.getString("title").orEmpty()
                val firstMessage = entry.arguments?.getString("message").orEmpty()
                val shownTitle = title.ifBlank { stringResource(R.string.chat_default_title) }
                val friendGroup = (conversationsState as? ConversationsUiState.Loaded)
                    ?.conversations?.firstOrNull { it.id == chatId }?.takeIf { it.isFriendGroup }
                // A friend group (Phase 2) opens the group screen, not the AI chat.
                if (friendGroup != null) {
                    FriendGroupScreen(
                        conversationId = chatId,
                        title = friendGroup.title,
                        dataSource = groupsDataSource,
                        onBack = { navController.popBackStack() },
                        onLeft = {
                            scope.launch { conversationsRepository.refresh() }
                            navController.popBackStack()
                        },
                    )
                } else ChatRoute(
                    chatId = chatId,
                    initialMessage = firstMessage.ifBlank { null },
                    // A new thread saved on the server appears in History.
                    onConversationSaved = { scope.launch { conversationsRepository.refresh() } },
                    // A saved Dua AI conversation opened from History stays on the engine.
                    isDuaAiConversation = isOfficialAgentId(
                        (conversationsState as? ConversationsUiState.Loaded)
                            ?.conversations?.firstOrNull { it.id == chatId }?.agentId,
                    ),
                    chatTitle = shownTitle,
                    // A group the user made is not an agent: its header must not
                    // claim "Agent · always on".
                    isGroup = isGroupChatId(chatId),
                    // Back returns to whatever opened the thread — Home, in the
                    // normal flow. popBackStack() is a no-op if the stack is
                    // empty, so a deep link into a chat cannot crash on back.
                    onBack = { navController.popBackStack() },
                    enabledSkillIds = enabledSkills.toSet(),
                    onToggleSkill = { id ->
                        setEnabledSkills(
                            if (id in enabledSkills) enabledSkills - id else enabledSkills + id,
                        )
                    },
                    mcpEnabled = mcpEnabled,
                    onToggleMcp = { mcpEnabledRaw = if (it) "1" else "0" },
                    dynamicSkills = remoteSkills,
                    transcriptStore = transcriptStore,
                    // EVERY agent thread has a profile: the header pill's avatar
                    // and name open THIS agent's profile; Invite its New Group.
                    onOpenAgentProfile = if (isAgentChatId(chatId)) {
                        { navController.navigate(DuaGenAIRoutes.agent(DuaGenAIRoutes.AGENT_PROFILE, chatId, shownTitle)) }
                    } else null,
                    onInvite = {
                        navController.navigate(DuaGenAIRoutes.agent(DuaGenAIRoutes.AGENT_NEW_GROUP, chatId, shownTitle))
                    },
                    onOpenCreate = { kind ->
                        navController.navigate(DuaGenAIRoutes.create(kind))
                    },
                    onOpenVoiceLive = { navController.navigate(DuaGenAIRoutes.VOICE_LIVE) },
                    onOpenAutomations = {
                        agentsViewModel.selectTab(AgentsTab.Automations)
                        navController.navigateToTab(HomeTab.Managed)
                    },
                    onOpenDiscover = { navController.navigateToTab(HomeTab.Discover) },
                    mentionAgents = remoteAgents.filterNot { it.isOfficial || isOfficialAgentId(it.id) },
                    skillsRepository = skillsRepository,
                    onOpenSkillLibrary = { navController.navigate(DuaGenAIRoutes.skillLibrary()) },
                )
            }

            composable(
                route = DuaGenAIRoutes.SKILL_LIBRARY,
                arguments = listOf(
                    navArgument("readOnly") {
                        type = NavType.BoolType
                        defaultValue = false
                    },
                ),
            ) { entry ->
                SkillLibraryScreen(
                    repository = skillsRepository,
                    isReadOnly = entry.arguments?.getBoolean("readOnly") ?: false,
                    onBack = { navController.popBackStack() },
                )
            }

            composable(DuaGenAIRoutes.FRIEND_GROUPS) {
                FriendGroupsScreen(
                    groups = (conversationsState as? ConversationsUiState.Loaded)
                        ?.conversations?.filter { it.isFriendGroup }.orEmpty(),
                    loading = conversationsState is ConversationsUiState.Loading,
                    loadError = (conversationsState as? ConversationsUiState.Error)?.message,
                    onRetry = retryConversations,
                    onBack = { navController.popBackStack() },
                    onOpenGroup = { group -> navController.navigate(DuaGenAIRoutes.chat(group.id, group.title)) },
                    onCreateGroup = { name ->
                        val group = groupsDataSource.create(name)
                        // The chat route opens the group screen only once the list knows the row.
                        conversationsRepository.refresh()
                        group
                    },
                )
            }

            // --- Agent profile & workspace (any agent: id + name in the route) ---
            composable(DuaGenAIRoutes.AGENT_PROFILE, arguments = agentArguments) { entry ->
                val id = entry.agentId()
                val name = entry.agentName()
                fun go(route: String) = navController.navigate(DuaGenAIRoutes.agent(route, id, name))
                // 02 (scrolled), 03 (more sheet), 04/05 (expanded) are states of
                // this one screen, not separate routes.
                DuaAgentProfileScreen(
                    agentId = id,
                    agentName = name,
                    onBack = { navController.popBackStack() },
                    onOpenWorkspace = { go(DuaGenAIRoutes.AGENT_WORKSPACE) },
                    onOpenOverview = { go(DuaGenAIRoutes.AGENT_OVERVIEW) },
                    onOpenNewGroup = { go(DuaGenAIRoutes.AGENT_NEW_GROUP) },
                    onOpenConnectApp = { go(DuaGenAIRoutes.AGENT_CONNECT_APP) },
                    onOpenVoiceCall = { navController.navigate(DuaGenAIRoutes.VOICE_LIVE) },
                    muted = id in mutedAgents,
                    onMutedChange = { on -> settingsViewModel.setAgentMuted(id, on) },
                    pinned = id in pinnedAgents,
                    onPinnedChange = { on -> settingsViewModel.setAgentPinned(id, on) },
                    skillsList = remoteSkills.orEmpty(),
                    onAddSkill = { navController.navigate(DuaGenAIRoutes.SETTINGS_SKILLS) },
                    onClearHistory = { transcriptStore.clear(id) },
                    // A team agent a friend sees is read only (`editable: false`): no delete.
                    canDelete = isUserMadeAgent(id) && remoteAgents.firstOrNull { it.id == id }?.editable != false,
                    // The agent's own bot. Dua AI keeps its panda until its owner picks a look.
                    avatar = remoteAgents.firstOrNull { it.id == id }?.let { if (it.isOfficial) it.avatar else it.avatarOrDefault },
                    canEditLook = remoteAgents.firstOrNull { it.id == id }?.editable == true,
                    onSaveLook = { look ->
                        val agent = remoteAgents.firstOrNull { it.id == id }
                        agent != null && agentsRepository.update(agent.copy(avatar = look)) is WriteResult.Success
                    },
                    onDelete = {
                        // Only made agents reach here: drop ITS line (by stable
                        // id, so no other agent shifts), its transcript and its
                        // flags, then return to Home.
                        scope.launch { agentsRepository.delete(id) }
                        madeAgents = withoutMadeAgent(madeAgents, id)
                        transcriptStore.clear(id)
                        settingsViewModel.forgetAgent(id)
                        navController.popBackStack(DuaGenAIRoutes.HOME, inclusive = false)
                    },
                )
            }
            composable(DuaGenAIRoutes.AGENT_CONNECT_APP, arguments = agentArguments) {
                DuaAgentConnectAppScreen(
                    onClose = { navController.popBackStack() },
                    // Connecting an app is configured in Settings > Connectors.
                    onConnect = { navController.navigate(DuaGenAIRoutes.SETTINGS_CONNECTORS) },
                )
            }
            composable(DuaGenAIRoutes.AGENT_WORKSPACE, arguments = agentArguments) { entry ->
                val id = entry.agentId()
                val name = entry.agentName()
                DuaAgentWorkspaceScreen(
                    conversations = conversations,
                    onOpenConversation = { chatId, title ->
                        navController.navigate(DuaGenAIRoutes.chat(chatId, title))
                    },
                    agentId = id,
                    agentName = name,
                    onBack = { navController.popBackStack() },
                    onOpen = { dest ->
                        navController.navigate(
                            DuaGenAIRoutes.agent(
                                when (dest) {
                                    AgentWorkspaceDestination.Overview -> DuaGenAIRoutes.AGENT_OVERVIEW
                                    AgentWorkspaceDestination.Channels -> DuaGenAIRoutes.AGENT_CONNECT_APP
                                    AgentWorkspaceDestination.LiveSites -> DuaGenAIRoutes.AGENT_LIVE_SITES
                                    AgentWorkspaceDestination.Mail -> DuaGenAIRoutes.AGENT_MAIL
                                    AgentWorkspaceDestination.Artifacts -> DuaGenAIRoutes.AGENT_ARTIFACTS
                                    AgentWorkspaceDestination.AgentApi -> DuaGenAIRoutes.AGENT_API
                                    AgentWorkspaceDestination.MeetingNotes -> DuaGenAIRoutes.MEETING_NOTES
                                    AgentWorkspaceDestination.NextActions -> DuaGenAIRoutes.NEXT_ACTIONS
                                },
                                id,
                                name,
                            ),
                        )
                    },
                )
            }
            composable(DuaGenAIRoutes.MEETING_NOTES, arguments = agentArguments) {
                // No meetings API yet: the screen shows the labelled sample meeting.
                val askPrompt = stringResource(R.string.meeting_notes_ask_prompt, sampleMeetingNote.title)
                MeetingNotesScreen(
                    note = sampleMeetingNote,
                    onBack = { navController.popBackStack() },
                    onAskDua = {
                        navController.navigate(
                            DuaGenAIRoutes.chat(DuaGenAIRoutes.newDuaChatId(), DuaGenAIRoutes.DUA_THREAD_TITLE, askPrompt),
                        )
                    },
                )
            }
            composable(DuaGenAIRoutes.NOTIFICATION_INBOX) {
                NotificationsInboxScreen(
                    load = accountDataSource::fetchNotifications,
                    markRead = accountDataSource::markNotificationRead,
                    onBack = { navController.popBackStack() },
                )
            }
            composable(DuaGenAIRoutes.SEARCH) {
                val chatMeta = stringResource(R.string.search_meta_chat)
                val agentMeta = stringResource(R.string.search_meta_agent)
                val spaceMeta = stringResource(R.string.search_meta_space)
                val artifacts = (artifactsTabState.loadState as? ArtifactsUiState.Loaded)?.artifacts.orEmpty()
                val results = remember(conversations, remoteAgents, artifacts, chatMeta, agentMeta, spaceMeta) {
                    conversations.map { SearchResult(it.id, SearchKind.Chat, it.title, it.lastMessagePreview.ifBlank { chatMeta }) } +
                        remoteAgents.map { SearchResult(it.id, SearchKind.Agent, it.name, it.description.ifBlank { agentMeta }) } +
                        artifacts.map { SearchResult(it.id, SearchKind.Space, it.title, spaceMeta.format(it.kind.ifBlank { it.type })) }
                }
                val urlOpener = rememberUrlOpener()
                SearchScreen(
                    results = results,
                    onBack = { navController.popBackStack() },
                    onCommand = { command ->
                        when (command) {
                            SearchCommand.NewChat -> navController.navigate(
                                DuaGenAIRoutes.chat(DuaGenAIRoutes.newDuaChatId(), DuaGenAIRoutes.DUA_THREAD_TITLE),
                            )
                            SearchCommand.VoiceLive -> navController.navigate(DuaGenAIRoutes.VOICE_LIVE)
                            SearchCommand.CreateAgent -> navController.navigate(DuaGenAIRoutes.CREATE_AGENT)
                        }
                    },
                    onOpen = { result ->
                        when (result.kind) {
                            SearchKind.Chat, SearchKind.Agent ->
                                navController.navigate(DuaGenAIRoutes.chat(result.id, result.title))
                            // A Space item opens its link; one without a link opens the Space tab.
                            SearchKind.Space -> if (!urlOpener.open(artifacts.firstOrNull { it.id == result.id }?.url)) {
                                navController.navigate(DuaGenAIRoutes.ARTIFACTS) { launchSingleTop = true }
                            }
                        }
                    },
                )
            }
            composable(DuaGenAIRoutes.NEXT_ACTIONS, arguments = agentArguments) {
                // No actions API yet: the screen shows the labelled sample actions.
                val addPrompt = stringResource(R.string.next_actions_add_prompt)
                NextActionsScreen(
                    actions = sampleNextActions,
                    isSample = true,
                    onBack = { navController.popBackStack() },
                    onAdd = {
                        navController.navigate(
                            DuaGenAIRoutes.chat(DuaGenAIRoutes.newDuaChatId(), DuaGenAIRoutes.DUA_THREAD_TITLE, addPrompt),
                        )
                    },
                )
            }
            composable(DuaGenAIRoutes.AGENT_OVERVIEW, arguments = agentArguments) { entry ->
                DuaAgentOverviewScreen(
                    conversations = conversations,
                    onOpenConversation = { chatId, title ->
                        navController.navigate(DuaGenAIRoutes.chat(chatId, title))
                    },
                    agentId = entry.agentId(),
                    agentName = entry.agentName(),
                    onBack = { navController.popBackStack() },
                )
            }
            composable(DuaGenAIRoutes.AGENT_ARTIFACTS, arguments = agentArguments) { entry ->
                val id = entry.agentId()
                // The official agent's route id is the local thread id; its artifacts carry OFFICIAL_AGENT_ID.
                val owner = if (isOfficialAgentThread(id)) OFFICIAL_AGENT_ID else id
                val load = artifactsTabState.loadState
                val urlOpener = rememberUrlOpener()
                val newPrompt = stringResource(R.string.agent_artifacts_new_prompt)
                DuaAgentArtifactsScreen(
                    agentName = entry.agentName(),
                    artifacts = (load as? ArtifactsUiState.Loaded)?.artifacts?.filter { it.agentId == owner },
                    loadError = (load as? ArtifactsUiState.Error)?.message,
                    onRetry = artifactsViewModel::retry,
                    onBack = { navController.popBackStack() },
                    onNew = {
                        navController.navigate(
                            DuaGenAIRoutes.chat(DuaGenAIRoutes.newDuaChatId(), DuaGenAIRoutes.DUA_THREAD_TITLE, newPrompt),
                        )
                    },
                    onOpen = { artifact ->
                        val chatId = artifact.conversationId
                        if (!urlOpener.open(artifact.url) && chatId != null) {
                            navController.navigate(DuaGenAIRoutes.chat(chatId, artifact.title))
                        }
                    },
                )
            }
            composable(DuaGenAIRoutes.AGENT_API, arguments = agentArguments) { entry ->
                DuaAgentApiScreen(agentName = entry.agentName(), onBack = { navController.popBackStack() })
            }
            composable(DuaGenAIRoutes.AGENT_LIVE_SITES, arguments = agentArguments) { entry ->
                DuaAgentLiveSitesScreen(agentName = entry.agentName(), onBack = { navController.popBackStack() })
            }
            composable(DuaGenAIRoutes.AGENT_MAIL, arguments = agentArguments) {
                DuaAgentMailScreen(onBack = { navController.popBackStack() })
            }
            composable(DuaGenAIRoutes.AGENT_NEW_GROUP, arguments = agentArguments) { entry ->
                DuaAgentNewGroupScreen(
                    agentId = entry.agentId(),
                    agentName = entry.agentName(),
                    onClose = { navController.popBackStack() },
                    onCreate = { typedName ->
                        // The name the user typed, or the old default when they
                        // left the field empty (it is labelled Optional).
                        val title = typedName.ifBlank { agentTeamDefaultTitle }
                        // Prefixed, so the chat header can tell a group from an
                        // agent without guessing from what the id is NOT.
                        val newGroupId = GROUP_CHAT_PREFIX + java.util.UUID.randomUUID().toString()
                        scope.launch {
                            conversationsRepository.add(
                                ConversationItem(
                                    id = newGroupId,
                                    title = title,
                                    isGroup = true,
                                )
                            )
                        }
                        navController.popBackStack()
                        navController.navigate(DuaGenAIRoutes.chat(newGroupId, title))
                    },
                )
            }

            // The four tab screens carry the same dock as Home, so the user
            // can always switch tabs; Back from any of them returns Home.
            // Agents: each card opens that agent's thread on the shared chat route.
            composable(DuaGenAIRoutes.AGENTS) {
                AgentsRoute(
                    viewModel = agentsViewModel,
                    onSignIn = openSignIn,
                    onCreateAgent = { navController.navigate(DuaGenAIRoutes.CREATE_AGENT) },
                    bottomBar = tabDock,
                    onOpenChat = { chatId, title ->
                        navController.navigate(DuaGenAIRoutes.chat(chatId, title))
                    },
                    onBrowseCatalog = { navController.navigate(DuaGenAIRoutes.AGENT_CATALOG) },
                    teamsPane = { query, padding ->
                        AgentTeamsPane(
                            repository = agentsRepository,
                            query = query,
                            contentPadding = padding,
                            onOpenChat = { chatId, title ->
                                // A new team is a saved conversation; History picks it up on refresh.
                                scope.launch { conversationsRepository.refresh() }
                                navController.navigate(DuaGenAIRoutes.chat(chatId, title))
                            },
                            loadCircle = { groupsDataSource.circle() },
                            loadAccountId = { groupsDataSource.accountId() },
                        )
                    },
                )
            }
            composable(DuaGenAIRoutes.AGENT_CATALOG) {
                AgentCatalogScreen(
                    repository = agentsRepository,
                    onBack = { navController.popBackStack() },
                    onOpenChat = { chatId, title ->
                        // A new team is a saved conversation; History picks it up on refresh.
                        scope.launch { conversationsRepository.refresh() }
                        navController.navigate(DuaGenAIRoutes.chat(chatId, title)) {
                            popUpTo(DuaGenAIRoutes.AGENT_CATALOG) { inclusive = true }
                        }
                    },
                    loadCircle = { groupsDataSource.circle() },
                    loadAccountId = { groupsDataSource.accountId() },
                )
            }
            composable(DuaGenAIRoutes.DISCOVER) {
                val artifactsLoad = artifactsTabState.loadState
                DiscoverScreen(
                    bottomBar = tabDock,
                    // Feeds shows the owner's own artifacts (owner's choice,
                    // 5 Dec 2026: the backend has no public posts feed).
                    artifacts = (artifactsLoad as? ArtifactsUiState.Loaded)?.artifacts,
                    artifactsError = (artifactsLoad as? ArtifactsUiState.Error)?.message,
                    onRetryArtifacts = artifactsViewModel::retry,
                    catalogRepository = agentsRepository,
                    onOpenChat = { chatId, title ->
                        navController.navigate(DuaGenAIRoutes.chat(chatId, title))
                    },
                    // The header + starts a NEW Dua thread (fresh id), where
                    // artifacts are made.
                    onNewChat = {
                        navController.navigate(
                            DuaGenAIRoutes.chat(DuaGenAIRoutes.newDuaChatId(), DuaGenAIRoutes.DUA_THREAD_TITLE),
                        )
                    },
                    onFetchVersions = artifactsViewModel::fetchVersions,
                    onRevise = artifactsViewModel::reviseArtifact,
                    onFetchFileUrl = artifactsViewModel::fileUrl,
                )
            }
            // Memory is no longer a dock tab (the reference dock is Chats /
            // Agents / Discover / Space / Me), but it is still a real
            // destination: the Space screen's Artifact | Memory segmented
            // control navigates here. It is registered as a plain route, so
            // Back from it returns to Space.
            composable(DuaGenAIRoutes.MEMORY) {
                MemoryRoute(
                    viewModel = memoryViewModel,
                    repository = memoryRepository,
                    // A 401 is not retryable: the honest action is to sign in,
                    // not to tap Retry forever. Sign in lives only in Settings.
                    onSignIn = { navController.navigate(DuaGenAIRoutes.SETTINGS) },
                    bottomBar = tabDock,
                    // The Space header's Artifact cell returns to the Artifact pane.
                    onSelectArtifact = {
                        if (!navController.popBackStack(DuaGenAIRoutes.ARTIFACTS, inclusive = false)) {
                            navController.navigate(DuaGenAIRoutes.ARTIFACTS)
                        }
                    },
                    onNew = {
                        navController.navigate(
                            DuaGenAIRoutes.chat(DuaGenAIRoutes.newDuaChatId(), DuaGenAIRoutes.DUA_THREAD_TITLE),
                        )
                    },
                )
            }
            // The Space shell (v43 kit): the SAME repositories the ARTIFACTS and
            // MEMORY routes use, so the two surfaces always show the same data.
            composable(DuaGenAIRoutes.SPACE) {
                SpaceDestination(
                    artifactsRepository = artifactsRepository,
                    memoryRepository = memoryRepository,
                    onSignIn = { navController.navigate(DuaGenAIRoutes.SETTINGS) },
                    bottomBar = tabDock,
                    onNew = {
                        navController.navigate(
                            DuaGenAIRoutes.chat(DuaGenAIRoutes.newDuaChatId(), DuaGenAIRoutes.DUA_THREAD_TITLE),
                        )
                    },
                )
            }
            composable(DuaGenAIRoutes.ARTIFACTS) {
                ArtifactsRoute(
                    viewModel = artifactsViewModel,
                    onSignIn = { navController.navigate(DuaGenAIRoutes.SETTINGS) },
                    bottomBar = tabDock,
                    // The Space header + starts a NEW Dua thread, where artifacts are made.
                    onNew = {
                        navController.navigate(
                            DuaGenAIRoutes.chat(DuaGenAIRoutes.newDuaChatId(), DuaGenAIRoutes.DUA_THREAD_TITLE),
                        )
                    },
                    // The bell opens the notifications inbox (GET /api/notifications).
                    onOpenNotifications = { navController.navigate(DuaGenAIRoutes.NOTIFICATION_INBOX) },
                    // The segmented control's Memory cell is a real destination,
                    // so it navigates there instead of drawing a second copy of
                    // the Memory list inside this screen. Memory no longer has a
                    // dock tab, so it is reached from here.
                    onOpenMemory = { navController.navigate(DuaGenAIRoutes.MEMORY) },
                    // Step 6: the owner shares an artifact into a friend group they are in.
                    shareGroups = (conversationsState as? ConversationsUiState.Loaded)
                        ?.conversations?.filter { it.isFriendGroup }.orEmpty(),
                    groupsDataSource = groupsDataSource,
                )
            }
            composable(DuaGenAIRoutes.SETTINGS) {
                SettingsRoute(
                    viewModel = settingsViewModel,
                    accountDataSource = accountDataSource,
                    connectorSummary = "${connectors.count { it.connected }}/${connectors.size}",
                    languageLabel = languageLabel,
                    onOpenProfile = { navController.navigate(DuaGenAIRoutes.PROFILE) },
                    onOpenLogin = { navController.navigate(DuaGenAIRoutes.LOGIN) },
                    onBack = { navController.popBackStack() },
                    onOpenConnectors = { navController.navigate(DuaGenAIRoutes.SETTINGS_CONNECTORS) },
                    onOpenRuntimes = { navController.navigate(DuaGenAIRoutes.SETTINGS_RUNTIMES) },
                    onOpenSkills = { navController.navigate(DuaGenAIRoutes.SETTINGS_SKILLS) },
                    onOpenLanguage = { navController.navigate(DuaGenAIRoutes.SETTINGS_LANGUAGE) },
                    onOpenChannels = { navController.navigate(DuaGenAIRoutes.SETTINGS_CHANNELS) },
                    onOpenAgentApi = { navController.navigate(DuaGenAIRoutes.agent(DuaGenAIRoutes.AGENT_API)) },
                    onOpenFriendGroups = { navController.navigate(DuaGenAIRoutes.FRIEND_GROUPS) },
                    onOpenAppearance = { navController.navigate(DuaGenAIRoutes.APPEARANCE) },
                    onOpenStorage = { navController.navigate(DuaGenAIRoutes.STORAGE) },
                    onOpenNotifications = { navController.navigate(DuaGenAIRoutes.NOTIFICATIONS) },
                )
            }
            composable(DuaGenAIRoutes.LOGIN) {
                LoginScreen(
                    onBack = { navController.popBackStack() },
                    onAuthenticated = { navController.popBackStack() },
                )
            }
            composable(DuaGenAIRoutes.SETTINGS_CONNECTORS) {
                ConnectorsScreen(
                    rows = connectors,
                    onChange = { connectorState = encodeConnectors(it) },
                    onAdd = { navController.navigate(DuaGenAIRoutes.SETTINGS_ADD_CONNECTOR) },
                    onBack = { navController.popBackStack() },
                )
            }
            composable(DuaGenAIRoutes.SETTINGS_ADD_CONNECTOR) {
                AddConnectorScreen(
                    already = connectors.map { it.key }.toSet(),
                    recentKeys = linesOf(recentConnectors),
                    onAdd = { app: CatalogApp ->
                        if (connectors.none { it.key == app.key }) {
                            connectorState = encodeConnectors(
                                connectors + ConnectorRow(
                                    app.key, app.label, app.subtitle, true,
                                ),
                            )
                        }
                        val next = listOf(app.key) + linesOf(recentConnectors).filter { it != app.key }
                        recentConnectors = next.take(10).joinToString("\n")
                    },
                    onBack = { navController.popBackStack() },
                )
            }
            composable(DuaGenAIRoutes.SETTINGS_RUNTIMES) {
                RuntimesScreen(onBack = { navController.popBackStack() })
            }
            composable(DuaGenAIRoutes.SETTINGS_LANGUAGE) {
                LanguageScreen(
                    selectedId = languageId,
                    onSelect = { languageId = it },
                    onBack = { navController.popBackStack() },
                )
            }
            composable(DuaGenAIRoutes.SETTINGS_CHANNELS) {
                ChannelsScreen(
                    rows = channels,
                    onChange = { channelState = encodeChannels(it) },
                    onBack = { navController.popBackStack() },
                )
            }
            composable(DuaGenAIRoutes.SETTINGS_SKILLS) {
                SkillConfigScreen(
                    enabledIds = enabledSkills.toSet(),
                    onToggle = { id ->
                        setEnabledSkills(if (id in enabledSkills) enabledSkills - id else enabledSkills + id)
                    },
                    onBack = { navController.popBackStack() },
                )
            }
            composable(
                route = DuaGenAIRoutes.CREATE,
                arguments = listOf(navArgument("kind") { type = NavType.StringType }),
            ) { entry ->
                CreateKindScreen(
                    kind = entry.arguments?.getString("kind").orEmpty(),
                    onBack = { navController.popBackStack() },
                    signedIn = sessionToken != null,
                    onBanao = { prompt -> artifactsRepository.createDocument(prompt) },
                    onOpenLibrary = { navController.navigateToTab(HomeTab.Space) },
                    onSignIn = { navController.navigate(DuaGenAIRoutes.SETTINGS) },
                    imagine = remember(sessionToken) { if (sessionToken != null) RemoteImagineApi() else null },
                    build = remember(sessionToken) { if (sessionToken != null) RemoteBuildApi() else null },
                )
            }
            composable(DuaGenAIRoutes.VOICE_LIVE) {
                VoiceLiveRoute(
                    onBack = { navController.popBackStack() },
                    signedIn = sessionToken != null,
                    userName = profileName,
                )
            }
        }

        val isRobolectric = runCatching {
            Class.forName("org.robolectric.Robolectric")
        }.isSuccess
        val reduceMotion = rememberReduceMotion()

        CompositionLocalProvider(LocalFailedChatIds provides failedChatIds) {
            if (isRobolectric) {
                NavHost(
                    navController = navController,
                    startDestination = DuaGenAIRoutes.HOME,
                    modifier = Modifier.fillMaxSize(),
                    builder = navGraph,
                )
            } else {
                NavHost(
                    navController = navController,
                    startDestination = DuaGenAIRoutes.HOME,
                    modifier = Modifier.fillMaxSize(),
                    enterTransition = {
                        if (reduceMotion) {
                            EnterTransition.None
                        } else {
                            slideIntoContainer(
                                towards = AnimatedContentTransitionScope.SlideDirection.Start,
                                animationSpec = tween(250),
                            ) + fadeIn(animationSpec = tween(250))
                        }
                    },
                    exitTransition = {
                        if (reduceMotion) {
                            ExitTransition.None
                        } else {
                            slideOutOfContainer(
                                towards = AnimatedContentTransitionScope.SlideDirection.Start,
                                animationSpec = tween(250),
                            ) + fadeOut(animationSpec = tween(250))
                        }
                    },
                    popEnterTransition = {
                        if (reduceMotion) {
                            EnterTransition.None
                        } else {
                            slideIntoContainer(
                                towards = AnimatedContentTransitionScope.SlideDirection.End,
                                animationSpec = tween(250),
                            ) + fadeIn(animationSpec = tween(250))
                        }
                    },
                    popExitTransition = {
                        if (reduceMotion) {
                            ExitTransition.None
                        } else {
                            slideOutOfContainer(
                                towards = AnimatedContentTransitionScope.SlideDirection.End,
                                animationSpec = tween(250),
                            ) + fadeOut(animationSpec = tween(250))
                        }
                    },
                    builder = navGraph,
                )
            }
        }
    }
    }
    }
}


@Preview(name = "DuaGenAI nav host — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
@Suppress("ComposableCallWithoutComposePlugin")
private fun DuaGenAINavHostLight() {
    DuaGenAITheme(darkTheme = false) {
        DuaGenAINavHost(
            signedOutArtifacts = demoArtifacts,
            signedOutMemories = sampleMemories,
        )
    }
}

@Preview(name = "DuaGenAI nav host — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
@Suppress("ComposableCallWithoutComposePlugin")
private fun DuaGenAINavHostDark() {
    DuaGenAITheme(darkTheme = true) {
        DuaGenAINavHost(
            signedOutArtifacts = demoArtifacts,
            signedOutMemories = sampleMemories,
        )
    }
}


