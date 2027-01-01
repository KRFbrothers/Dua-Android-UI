package ai.duagenai.design.core.ui

import ai.duagenai.design.core.data.ConversationsUiState
import ai.duagenai.design.core.data.SkillsUiState
import ai.duagenai.design.core.model.AgentItem
import ai.duagenai.design.core.model.AgentTriggerItem
import ai.duagenai.design.core.model.AgentsTab
import ai.duagenai.design.core.model.ArtifactItem
import ai.duagenai.design.core.model.AutomationsNotice
import ai.duagenai.design.core.model.ConversationItem
import ai.duagenai.design.core.model.EngineRuntime
import ai.duagenai.design.core.model.MemoryItem
import ai.duagenai.design.core.model.PagingState
import ai.duagenai.design.core.model.ReadingMode
import ai.duagenai.design.core.model.ScheduleChannel
import ai.duagenai.design.core.model.SkillItem
import ai.duagenai.design.core.model.TeamCreateRequest
import kotlinx.coroutines.flow.StateFlow
import ai.duagenai.design.core.data.AgentsUiState as AgentsLoadState
import ai.duagenai.design.core.data.ArtifactsUiState as ArtifactsLoadState
import ai.duagenai.design.core.data.MemoryUiState as MemoryLoadState

/** Cross-feature read-only slice of Settings state. */
interface SharedSettingsState {
    /** Appearance > Reading Mode; Balanced unless the owner picked another. */
    val readingMode: ReadingMode get() = ReadingMode.Default

    val profilePhotoPath: String?
    val replyLanguage: String?
    val autoAgent: Boolean

    /** Whether Voice Live requests Gemini Live Duplex 1 (English Beta). False by default. */
    val duplexBetaEnabled: Boolean get() = false

    val profileName: String
    val profileUsername: String
    val mutedAgents: Set<String>
    val pinnedAgents: Set<String>

    /** Per-agent default [EngineRuntime] stored locally (missing entries mean [EngineRuntime.AUTO]). */
    val agentEngineRuntimes: Map<String, EngineRuntime> get() = emptyMap()
}

/** Cross-feature port to the app-scoped Settings ViewModel. */
interface SharedSettings {
    val uiState: StateFlow<SharedSettingsState>

    fun setReplyLanguage(language: String?)

    /** Saves whether Voice Live should request Gemini Live Duplex 1 (English Beta). */
    fun setDuplexBetaEnabled(enabled: Boolean) {}

    /** Saves Appearance > Reading Mode, the same choice the chat's agent-mode sheet changes. */
    fun setReadingMode(mode: ReadingMode) {}

    fun setAgentMuted(
        agentId: String,
        on: Boolean,
    )

    fun setAgentPinned(
        agentId: String,
        on: Boolean,
    )

    /** Saves an agent's default [EngineRuntime]; [EngineRuntime.AUTO] clears the override. */
    fun setAgentEngineRuntime(
        agentId: String,
        runtime: EngineRuntime,
    ) {}

    fun forgetAgent(agentId: String)
}

/** Cross-feature read-only slice of Home conversations state. */
interface SharedConversationsState {
    val conversationsState: ConversationsUiState
    val conversations: List<ConversationItem>
}

/** Cross-feature port to the app-scoped Home conversations ViewModel. */
interface SharedConversations {
    val uiState: StateFlow<SharedConversationsState>

    fun retry()
}

/** Cross-feature read-only slice of Artifacts (Space) state. */
interface SharedArtifactsState {
    val loadState: ArtifactsLoadState
    val artifacts: List<ArtifactItem>
    val searchQuery: String
    val activeFilterCount: Int
    val hasUnreadSpace: Boolean
}

/** Cross-feature port to the app-scoped Artifacts ViewModel. */
interface SharedArtifacts {
    val uiState: StateFlow<SharedArtifactsState>

    fun retry()

    fun requestOpenArtifact(id: String)
}

/** Cross-feature read-only slice of Memory state. */
interface SharedMemoryState {
    val loadState: MemoryLoadState
    val memories: List<MemoryItem>
    val isRefreshing: Boolean
    val searchQuery: String
    val topic: String?
    val paging: PagingState
    val unreadCount: Int
    val nextActionsPage: MemoryItem?
}

/** Cross-feature port to the app-scoped Memory ViewModel. */
interface SharedMemory {
    val uiState: StateFlow<SharedMemoryState>

    fun retry()

    fun retryLoadMore()

    fun setQuery(query: String)

    fun setTopic(topic: String?)

    fun openPage(
        id: String,
        markReadFailed: String = "",
    )

    fun editPageBody(
        id: String,
        changedMessage: String,
        edit: (MemoryItem) -> String?,
        onFinished: (String?) -> Unit,
    )
}

/** Cross-feature read-only slice of Agents state. */
interface SharedAgentsState {
    val loadState: AgentsLoadState
    val agents: List<AgentItem>
    val teams: AgentTeamsState
    val skillsState: SkillsUiState?
    val skills: List<SkillItem>?
    val triggerBusy: Boolean
    val triggerSaveToken: Int
        get() = 0
    val automationsNotice: AutomationsNotice?
    val automationsError: UiText?
    val scheduleAgentId: String?
    val scheduleDraft: String?
    val scheduleChannel: ScheduleChannel?
    val allTriggers: List<AgentTriggerItem>?
    val allTriggersError: UiText?
}

/** Cross-feature port to the app-scoped Agents ViewModel. */
interface SharedAgents {
    val uiState: StateFlow<SharedAgentsState>

    fun retry()

    fun retrySkills()

    fun selectTab(tab: AgentsTab)

    fun loadTeams()

    fun createTeam(request: TeamCreateRequest)

    fun teamTaken()

    fun teamErrorShown()

    fun ensureSchedulesLoaded()

    fun loadAllTriggers()

    fun openScheduleForChannel(
        channelId: String,
        title: String,
    )

    fun clearScheduleDraft()

    fun clearAutomationsError() {}

    fun saveTrigger(
        existing: AgentTriggerItem?,
        cron: String,
        prompt: String,
        enabled: Boolean,
    )

    fun setTriggerEnabled(
        trigger: AgentTriggerItem,
        enabled: Boolean,
    )

    fun runTrigger(trigger: AgentTriggerItem)

    fun deleteTrigger(trigger: AgentTriggerItem)
}
