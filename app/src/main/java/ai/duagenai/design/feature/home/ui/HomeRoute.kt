package ai.duagenai.design.feature.home.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.model.AgentTriggerItem
import ai.duagenai.design.core.model.LatestMorningBrief
import ai.duagenai.design.core.data.OFFICIAL_AGENT_ID
import ai.duagenai.design.core.common.MorningBriefTime
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.common.TodaySchedule
import ai.duagenai.design.core.model.countOpenTasks
import ai.duagenai.design.core.common.pickMorningBrief
import ai.duagenai.design.core.common.pickTodaySchedule
import ai.duagenai.design.core.common.todayCronDay
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.CancellationException

/**
 * Home destination: collects [HomeViewModel.uiState] and renders [HomeScreen].
 *
 * Navigation, the dock, the profile photo and Space-unread stay with the host
 * (they are not Home business logic). [viewModel] is typically the
 * activity-scoped instance the host also hands the drawer, so mode and the
 * conversation list cannot drift.
 */
@Composable
fun HomeRoute(
    viewModel: HomeViewModel,
    modifier: Modifier = Modifier,
    onOpenDrawer: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenSearch: () -> Unit = {},
    onOpenMe: () -> Unit = {},
    onNewChat: () -> Unit = {},
    onSelectTab: (HomeTab) -> Unit = {},
    onOpenDuaAiChat: () -> Unit = {},
    onOpenListedChat: (chatId: String, title: String) -> Unit = { _, _ -> },
    onSendDuaMessage: (String) -> Unit = {},
    onOpenCreate: (String) -> Unit = {},
    onOpenVoiceLive: () -> Unit = {},
    onOpenTasks: () -> Unit = {},
    onOpenSchedule: () -> Unit = {},
    onOpenMake: () -> Unit = {},
    onOpenCode: () -> Unit = {},
    onCreateAgent: () -> Unit = {},
    onNewGroup: () -> Unit = {},
    hasUnreadSpace: Boolean = false,
    userPhotoPath: String? = null,
    userName: String = "",
    onSignIn: () -> Unit = {},
    /** Signed in: reads Dua AI's schedules for the Morning brief time and the Today card. Null (signed out) shows nothing scheduled. */
    loadBriefTriggers: (suspend () -> List<AgentTriggerItem>)? = null,
    /**
     * Signed in: the Morning brief time and the Today card read [sharedTriggers]
     * (Dua AI only) from the same list the Schedule screen edits.
     */
    useSharedSchedules: Boolean = false,
    sharedTriggers: List<AgentTriggerItem>? = null,
    sharedSchedulesLoading: Boolean = false,
    sharedSchedulesFailed: Boolean = false,
    /** Signed in: reads the latest generated Morning brief from `GET /api/brief/latest`. Null shows the signed-out state. */
    loadLatestBrief: (suspend () -> LatestMorningBrief?)? = null,
    /** Signed in: reads the owner's tasks for the Tasks tile count. Null (signed out) keeps the plain subtitle. */
    loadTasks: (suspend () -> List<DuaTask>)? = null,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val pinFailedMsg = stringResource(R.string.home_chat_pin_failed)
    val deleteFailedMsg = stringResource(R.string.home_chat_delete_failed)
    LaunchedEffect(viewModel) {
        viewModel.events.collect { message -> snackbarHostState.showSnackbar(message) }
    }
    val scheduleSignedIn = !useSharedSchedules && loadBriefTriggers != null
    val signedIn = loadLatestBrief != null
    val latestBriefLoader by rememberUpdatedState(loadLatestBrief)
    var morningBrief by remember(scheduleSignedIn) {
        mutableStateOf<MorningBriefTime>(if (scheduleSignedIn) MorningBriefTime.Unknown else MorningBriefTime.NotScheduled)
    }
    var latestBrief by remember(signedIn) {
        mutableStateOf<MorningBriefState>(if (signedIn) MorningBriefState.Loading else MorningBriefState.SignedOut)
    }
    var today by remember(scheduleSignedIn) {
        mutableStateOf<TodaySchedule>(if (scheduleSignedIn) TodaySchedule.Loading else TodaySchedule.Loaded(emptyList()))
    }
    if (loadBriefTriggers != null && !useSharedSchedules) {
        LaunchedEffect(scheduleSignedIn) {
            // One read of Dua AI's schedules feeds both the Morning brief time and the Today card.
            try {
                val triggers = loadBriefTriggers()
                morningBrief = pickMorningBrief(triggers)?.let { MorningBriefTime.At(it) } ?: MorningBriefTime.NotScheduled
                today = TodaySchedule.Loaded(pickTodaySchedule(triggers, todayCronDay()))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                morningBrief = MorningBriefTime.Unknown
                today = TodaySchedule.Failed
            }
        }
    }
    LaunchedEffect(signedIn) {
        val loader = latestBriefLoader
        if (loader == null) {
            latestBrief = MorningBriefState.SignedOut
        } else {
            latestBrief = MorningBriefState.Loading
            latestBrief = try {
                resolveMorningBriefState(loader())
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                MorningBriefState.Failed
            }
        }
    }
    val duaTriggers = sharedTriggers.orEmpty().filter { it.agentId == OFFICIAL_AGENT_ID }
    val shownBrief = if (useSharedSchedules) {
        when {
            sharedSchedulesFailed && sharedTriggers == null -> MorningBriefTime.Unknown
            sharedSchedulesLoading && sharedTriggers == null -> MorningBriefTime.Unknown
            else -> pickMorningBrief(duaTriggers)?.let { MorningBriefTime.At(it) } ?: MorningBriefTime.NotScheduled
        }
    } else {
        morningBrief
    }
    val shownToday = if (useSharedSchedules) {
        when {
            sharedSchedulesFailed && sharedTriggers == null -> TodaySchedule.Failed
            sharedSchedulesLoading && sharedTriggers == null -> TodaySchedule.Loading
            else -> TodaySchedule.Loaded(pickTodaySchedule(duaTriggers, todayCronDay()))
        }
    } else {
        today
    }
    var openTasks by remember(loadTasks != null) { mutableStateOf<Int?>(null) }
    if (loadTasks != null) {
        LaunchedEffect(true) {
            openTasks = try {
                countOpenTasks(loadTasks())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
        }
    }
    HomeScreen(
        modifier = modifier,
        onOpenDrawer = onOpenDrawer,
        onOpenSettings = onOpenSettings,
        onOpenSearch = onOpenSearch,
        mode = uiState.mode,
        onOpenMe = onOpenMe,
        onNewChat = onNewChat,
        onSelectTab = onSelectTab,
        onOpenDuaAiChat = onOpenDuaAiChat,
        onOpenListedChat = onOpenListedChat,
        onSendDuaMessage = onSendDuaMessage,
        onOpenCreate = onOpenCreate,
        onOpenVoiceLive = onOpenVoiceLive,
        onOpenTasks = onOpenTasks,
        onOpenSchedule = onOpenSchedule,
        onOpenMake = onOpenMake,
        onOpenCode = onOpenCode,
        morningBrief = shownBrief,
        latestBrief = latestBrief,
        today = shownToday,
        openTasks = openTasks,
        onCreateAgent = onCreateAgent,
        onNewGroup = onNewGroup,
        searchQuery = uiState.searchQuery,
        onSearchQueryChange = viewModel::setSearchQuery,
        filter = uiState.filter,
        onFilterChange = viewModel::setFilter,
        visibleConversations = uiState.visibleConversations,
        hasUnreadSpace = hasUnreadSpace,
        userPhotoPath = userPhotoPath,
        userName = userName,
        conversations = uiState.conversations,
        conversationsState = uiState.conversationsState,
        onRetryConversations = viewModel::retry,
        onSignIn = onSignIn,
        isRefreshing = uiState.isRefreshing,
        onRefresh = viewModel::refresh,
        onTogglePinConversation = { item -> viewModel.togglePin(item, pinFailedMsg) },
        onDeleteConversation = { item -> viewModel.deleteConversation(item, deleteFailedMsg) },
        snackbarHostState = snackbarHostState,
    )
}
