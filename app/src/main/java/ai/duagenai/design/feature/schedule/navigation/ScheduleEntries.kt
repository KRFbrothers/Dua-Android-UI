package ai.duagenai.design.feature.schedule.navigation

import ai.duagenai.design.R
import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.core.model.AutomationsNotice
import ai.duagenai.design.core.ui.SharedAgents
import ai.duagenai.design.feature.schedule.ui.ScheduleRoute
import ai.duagenai.design.feature.schedule.ui.ScheduleViewModel
import ai.duagenai.design.nav.DuaNavKey
import ai.duagenai.design.nav.DuaNavigator
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey

/** Registers the schedule entries (moved unchanged from MainTabEntries.kt). */
internal fun EntryProviderScope<NavKey>.scheduleEntries(
    navigator: DuaNavigator,
    agentsViewModel: SharedAgents,
) {
    entry<DuaNavKey.Schedule> {
        // Signed in: the shared schedule list (every agent, or the one Automations opened).
        // Signed out: no call, and the screen stays empty.
        val sessionToken by TokenStore.session.collectAsStateWithLifecycle()
        val agentsState by agentsViewModel.uiState.collectAsStateWithLifecycle()
        val signedIn = sessionToken != null
        val scheduleAgentIds = agentsState.agents.map { it.id }
        LaunchedEffect(sessionToken, scheduleAgentIds) {
            if (signedIn) agentsViewModel.ensureSchedulesLoaded()
        }
        val all = agentsState.allTriggers
        val filterId = agentsState.scheduleAgentId
        val channel = agentsState.scheduleChannel
        val shown =
            when {
                all == null -> null

                // Opened from Channel info: only that channel's schedules.
                channel != null -> all.filter { it.conversationId == channel.id }

                filterId == null -> all

                else -> all.filter { it.agentId == filterId }
            }
        val banner =
            agentsState.automationsError?.asString() ?: when (agentsState.automationsNotice) {
                AutomationsNotice.Saved -> stringResource(R.string.automation_notice_saved)
                AutomationsNotice.Deleted -> stringResource(R.string.automation_notice_deleted)
                AutomationsNotice.Ran -> stringResource(R.string.automation_notice_ran)
                null -> channel?.let { stringResource(R.string.schedule_channel_banner, it.title) }
            }
        val scheduleViewModel: ScheduleViewModel = viewModel(factory = ScheduleViewModel.factory())
        remember(scheduleViewModel) {
            scheduleViewModel.prepareInitial(loadEnabled = false)
            scheduleViewModel
        }
        ScheduleRoute(
            viewModel = scheduleViewModel,
            onBack = navigator::popBack,
            sharedTriggers = if (signedIn) shown else null,
            sharedLoading = signedIn && shown == null && agentsState.allTriggersError == null,
            sharedError = if (signedIn && shown == null) agentsState.allTriggersError?.asString() else null,
            onSetEnabled = if (signedIn) agentsViewModel::setTriggerEnabled else null,
            onSave = if (signedIn) agentsViewModel::saveTrigger else null,
            onRun = if (signedIn) agentsViewModel::runTrigger else null,
            onDelete = if (signedIn) agentsViewModel::deleteTrigger else null,
            busy = agentsState.triggerBusy,
            saveError = agentsState.automationsError?.asString(),
            saveSuccessToken = agentsState.triggerSaveToken,
            onClearSaveError = agentsViewModel::clearAutomationsError,
            draftPrompt = agentsState.scheduleDraft,
            onDraftConsumed = agentsViewModel::clearScheduleDraft,
            onRetryShared = agentsViewModel::loadAllTriggers,
            banner = banner,
        )
    }
}
