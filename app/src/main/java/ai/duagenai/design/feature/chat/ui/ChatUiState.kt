package ai.duagenai.design.feature.chat.ui

import ai.duagenai.design.core.data.AgentSuggestion
import ai.duagenai.design.core.data.ChatProgressEvent
import ai.duagenai.design.core.data.OFFICIAL_AGENT_ID
import ai.duagenai.design.core.data.PendingAgentApproval
import ai.duagenai.design.core.data.REPLY_LANGUAGES
import ai.duagenai.design.core.data.SpaceSavedEvent
import ai.duagenai.design.core.model.AgentItem
import ai.duagenai.design.core.model.DuaTask
import ai.duagenai.design.core.model.DuaTaskState
import ai.duagenai.design.core.model.EngineRuntime
import ai.duagenai.design.core.model.SavedMessage
import ai.duagenai.design.core.model.SkillItem
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import java.util.Locale

/**
 * Everything the chat thread draws, as one immutable snapshot.
 *
 * Produced only by [ChatViewModel] (a `MutableStateFlow<ChatUiState>`) and read
 * by the stateless `ChatScreen`. Unidirectional data flow: the screen renders
 * this and sends user intents back as lambdas; it never mutates it.
 *
 * @property streamingMessage the active in-flight assistant reply being streamed,
 *   kept separate from committed [messages] so token flushes do not copy the
 *   historical transcript or emit on [ChatTranscriptStore.threads].
 * @property isStreaming true while the reply stream is active: the typing
 *   bubble shows before text arrives and the composer's trailing control is Stop.
 * @property liveThinking Dua AI's thought summary streamed so far for the
 *   pending reply (`thinking` events), shown open above the typing bubble.
 *   It moves onto the reply bubble with the first text chunk.
 * @property liveSteps the engine's tool-loop `progress` steps for the pending
 *   reply, one entry per step id (a later event for the same id replaces it;
 *   the `wait` keepalive is never kept). They sit above the thoughts in the
 *   Thought card ([liveCardText]) and move onto the reply bubble with the
 *   first text chunk.
 * @property selectedMode one of [ChatModes]. The Dua AI composer's mode chip
 *   shows and picks it, and a Dua AI send carries it as `agentMode`
 *   ([ChatModes.wireValue]); other threads do not send it.
 * @property selectedThinkingLevel one of [ChatThinkingLevels], or null when
 *   the user has not picked a level (the default). A chosen value goes out as
 *   `thinkingLevel` on a Dua AI engine send; otherwise the server decides.
 * @property failedPrompt the user prompt the error bubble's Retry resends, or
 *   null when the failure is not retryable (or there is no failure).
 * @property errorMessage the error bubble's sentence (from `strings.xml` or a
 *   safe server message), or null when there is no failure.
 * @property isOfficialAgent the Dua AI thread (home or a saved Dua AI
 *   conversation): drives the header badge and the engine routing.
 * @property remoteSkills the signed-in user's skills for the Skills sheet, or null until fetched.
 */
@Immutable
data class ChatUiState(
    val chatId: String,
    val chatTitle: String,
    val isGroup: Boolean = false,
    val messages: List<SavedMessage> = emptyList(),
    val streamingMessage: SavedMessage? = null,
    val isStreaming: Boolean = false,
    val progressStatus: String? = null,
    val skillProgress: SkillProgressState? = null,
    val liveThinking: String = "",
    val liveSteps: List<ChatProgressEvent> = emptyList(),
    val pendingApprovals: List<PendingAgentApproval> = emptyList(),
    /** A saved thread's messages are on their way: an empty thread shows a loading state, not "No messages yet". */
    val isLoadingHistory: Boolean = false,
    /** They could not be loaded: an empty thread says so and offers Retry. */
    val historyLoadFailed: Boolean = false,
    val selectedMode: String = ChatModes.AUTO,
    val selectedThinkingLevel: String? = null,
    /** Per-chat override picked in the Auto sheet; null inherits [agentDefaultEngineRuntime]. */
    val selectedEngineRuntime: EngineRuntime? = null,
    /** Saved default runtime for this agent from SettingsStore. */
    val agentDefaultEngineRuntime: EngineRuntime = EngineRuntime.AUTO,
    val contextChips: List<String> = emptyList(),
    /** In-memory thumbnail previews for pending image/camera attachments, keyed by chip label. Never saved in SavedStateHandle. */
    val attachmentThumbnails: Map<String, ImageBitmap> = emptyMap(),
    val failedPrompt: String? = null,
    val errorMessage: String? = null,
    val isOfficialAgent: Boolean = false,
    val remoteSkills: List<SkillItem>? = null,
    /** Dua AI's suggested agent after its last reply (Dua AI threads only), until the next send. */
    val agentSuggestion: AgentSuggestion? = null,
    /** Facts Dua AI's `remember` proposed, each shown as a "Save to Memory?" card until Save or Not now. */
    val pendingMemoryFacts: List<String> = emptyList(),
    /** Facts whose Save is in flight (the card's button is disabled). */
    val savingMemoryFacts: Set<String> = emptySet(),
    /**
     * What Dua AI saved to Space in its last reply (`space_artifact_saved` /
     * `space_memory_saved`), each shown as a canvas card
     * until the next send. Dua AI threads only.
     */
    val spaceSaves: List<SpaceSavedEvent> = emptyList(),
    /**
     * Dua AI's quick replies under its last answer (engine `reply_suggestions`), shown as
     * chips until the next send; a tap sends that text. Dua AI threads only.
     */
    val replySuggestions: List<String> = emptyList(),
    /**
     * The last canvas Dua AI saved in this chat, for the context header under the
     * top bar (Duet touch guide 5). Unlike [spaceSaves] it stays across sends;
     * it is not stored, so a reopened chat shows it again after the next save.
     */
    val contextCanvas: SpaceSavedEvent? = null,
    /** MCP server names the engine has configured; null until loaded. */
    val connectors: List<String>? = null,
    /** Explicit load state for [connectors] in the MCP sheet. */
    val connectorsLoadState: ConnectorsLoadState = ConnectorsLoadState.Idle,
    /** The chat info drawer's reply language (one of [ChatReplyLanguages.all]); null = follow the user's language. */
    val replyLanguage: String? = null,
    /** Settings > "Choose agents automatically": Dua AI may hand a message to one of the owner's agents. */
    val autoAgent: Boolean = true,
    /** Server-saved rating (`"up"`, `"down"`) keyed by message [SavedMessage.serverId]. */
    val feedbackRatings: Map<String, String> = emptyMap(),
    /** Message IDs whose feedback submission is currently in flight. */
    val feedbackBusyIds: Set<String> = emptySet(),
    /** Recent owner tasks loaded for the chat header Task History drawer. */
    val taskHistory: List<DuaTask> = emptyList(),
    val taskHistoryLoading: Boolean = false,
    /** Audio voice-note transcripts keyed by audioPath, plus in-flight keys and upload indicator. */
    val audioTranscripts: Map<String, String> = emptyMap(),
    val transcribingAudioPaths: Set<String> = emptySet(),
    val voiceNoteUploading: Boolean = false,
    /** Pinned messages in this conversation, newest pin first. */
    val pinnedMessages: List<SavedMessage> = emptyList(),
    val pinBusyIds: Set<String> = emptySet(),
    /** Available conversations to forward messages to. */
    val forwardTargets: List<ai.duagenai.design.core.model.ConversationItem> = emptyList(),
    /** Memories explicitly attached to the upcoming message (`data.memory`). */
    val attachedMemories: List<ai.duagenai.design.core.model.MemoryItem> = emptyList(),
    /** Owner's loaded memories available for picking into [attachedMemories]. */
    val availableMemories: List<ai.duagenai.design.core.model.MemoryItem> = emptyList(),
    /** True while `POST /api/memories/enhance-prompt` is in flight. */
    val enhancingPrompt: Boolean = false,
    /** Plan cards for tasks this chat created. State comes from the task row. */
    val planCards: List<PlanCardUi> = emptyList(),
) {
    /** The error bubble shows only while no reply is pending. */
    val showError: Boolean get() = !errorMessage.isNullOrEmpty() && !isStreaming

    /** Active runtime for this chat: per-chat override if picked, otherwise the agent's saved default. */
    val effectiveEngineRuntime: EngineRuntime get() = selectedEngineRuntime ?: agentDefaultEngineRuntime
}

/** Explicit load state for the chat MCP sheet's configured connectors. */
enum class ConnectorsLoadState { Idle, SignedOut, Loading, Loaded, Failed }

/** What a chat plan card is showing. Matches the task, except Planning which is local. */
enum class PlanCardPhase { Planning, Ready, Running, Done, Failed, Cancelled }

/** Same cap as the backend task step limit (`MAX_STEPS` in `tasks.mjs`). */
const val PLAN_CARD_STEP_LIMIT = 12

/** One plan card in the Dua AI chat. [key] stays stable; [taskId] arrives once create returns. */
@Immutable
data class PlanCardUi(
    val key: String,
    val taskId: String?,
    val title: String,
    val steps: List<String>,
    val phase: PlanCardPhase,
    val busy: Boolean = false,
)

/** What the chat is doing, for the context header: answering, waiting for the owner, or done. */
enum class ChatContextStatus { Working, NeedsInput, Ready }

/** Working while a reply streams; Needs input while an approval or a ready plan waits; Ready otherwise. */
fun chatContextStatus(state: ChatUiState): ChatContextStatus =
    when {
        state.isStreaming -> ChatContextStatus.Working

        state.pendingApprovals.any { it.resolutionStatus == null } ||
            state.planCards.any { it.phase == PlanCardPhase.Ready } -> ChatContextStatus.NeedsInput

        else -> ChatContextStatus.Ready
    }

/** At most [PLAN_CARD_STEP_LIMIT] step titles, in order. */
fun visiblePlanSteps(steps: List<String>): List<String> = steps.take(PLAN_CARD_STEP_LIMIT)

/** Card state from a saved task. A waiting task is Ready, even when it has no steps. */
fun planCardFromTask(
    task: DuaTask,
    key: String = task.id,
): PlanCardUi =
    PlanCardUi(
        key = key,
        taskId = task.id,
        title = task.title,
        steps = visiblePlanSteps(task.steps),
        phase =
            when (task.state) {
                DuaTaskState.Queued -> PlanCardPhase.Ready
                DuaTaskState.Running -> PlanCardPhase.Running
                DuaTaskState.Completed -> PlanCardPhase.Done
                DuaTaskState.Failed, DuaTaskState.TimedOut -> PlanCardPhase.Failed
                DuaTaskState.Stopped -> PlanCardPhase.Cancelled
            },
    )

/**
 * The composer text that brings [suggestion]'s agent in: its @mention (the
 * name without spaces, which Dua-Backend `parseMentions` matches) followed by
 * [question], the user's last message, so one Send asks that agent the same thing.
 */
fun agentMentionDraft(
    suggestion: AgentSuggestion,
    question: String,
): String =
    listOf("@${agentMentionTag(suggestion.agentName, suggestion.agentId)}", question.trim())
        .filter { it.isNotEmpty() }
        .joinToString(" ")

/** The ASCII text after `@` that Dua-Backend `parseMentions` matches for an agent. */
fun agentMentionTag(
    name: String,
    id: String,
): String {
    val nameTag = name.filter(::isAsciiMentionCharacter)
    return if (nameTag.any(::isAsciiLetter)) nameTag else id.filter(::isAsciiMentionCharacter)
}

/**
 * The `@` token the cursor sits right after, as (index of the `@`, text typed after it), or null.
 * Same start rule as [mentionsOtherAgent]: the `@` starts the text or follows a space or punctuation.
 */
fun mentionQueryAt(
    text: String,
    cursor: Int,
): Pair<Int, String>? {
    val end = cursor.coerceIn(0, text.length)
    val match = MENTION_TAIL.find(text.substring(0, end)) ?: return null
    val query = match.groupValues[1]
    return (end - query.length - 1) to query
}

/** [text] with the `@` token ending at [cursor] replaced by `@tag ` and the new cursor position. */
fun applyAgentMention(
    text: String,
    cursor: Int,
    tag: String,
): Pair<String, Int>? {
    val (start, _) = mentionQueryAt(text, cursor) ?: return null
    val end = cursor.coerceIn(0, text.length)
    val inserted = "@$tag "
    return (text.substring(0, start) + inserted + text.substring(end)) to (start + inserted.length)
}

private val MENTION_TAIL = Regex("""(?:^|[\s,.;:!?()\[\]{}'"`])@([a-zA-Z0-9_-]*)$""")

/** True when [text] mentions an actual, non-official agent by id or name. */
fun mentionsOtherAgent(
    text: String,
    mentionAgents: List<AgentItem>,
): Boolean {
    val availableTags =
        mentionAgents
            .asSequence()
            .filterNot { it.isOfficial || it.id == OFFICIAL_AGENT_ID }
            .flatMap { sequenceOf(it.id, it.name) }
            .map(::normalizedMentionTag)
            .filter { it.isNotEmpty() }
            .toSet()
    return MENTION.findAll(text).any { match ->
        normalizedMentionTag(match.groupValues[1]) in availableTags
    }
}

/** Whether this thread can show the picker, while respecting the backend's three-mention limit. */
fun shouldShowMentionSuggestions(
    isOfficialAgent: Boolean,
    isAgentChat: Boolean,
    isGroup: Boolean,
    mentionPickerEverywhere: Boolean,
    draft: CharSequence,
): Boolean {
    val enabledForThread = isOfficialAgent || (mentionPickerEverywhere && (isAgentChat || isGroup))
    return enabledForThread && MENTION.findAll(draft).count() < CHAT_MENTION_MAX
}

private fun normalizedMentionTag(value: String): String =
    value.lowercase(Locale.ROOT).filter { isAsciiLetter(it) || it in '0'..'9' }

private fun isAsciiMentionCharacter(char: Char): Boolean =
    isAsciiLetter(char) || char in '0'..'9' || char == '-' || char == '_'

private fun isAsciiLetter(char: Char): Boolean = char in 'a'..'z' || char in 'A'..'Z'

private val MENTION = Regex("""(?:^|[\s,.;:!?()\[\]{}'"`])@([a-zA-Z0-9][a-zA-Z0-9_-]*)""")
private const val CHAT_MENTION_MAX = 3

/** The chat modes [ChatUiState.selectedMode] can hold. */
object ChatModes {
    const val AUTO = "Auto"
    const val INSTANT = "Instant"
    const val AGENTIC = "Agentic"
    val all: List<String> = listOf(AUTO, INSTANT, AGENTIC)

    /** The engine's `agentMode` value for [mode] (Dua-Backend `AGENT_MODES`); unknown falls back to `auto`. */
    fun wireValue(mode: String): String =
        when (mode) {
            INSTANT -> "instant"
            AGENTIC -> "agentic"
            else -> "auto"
        }
}

/** The Thought card's text: the engine's progress steps as a list, then the thought summary. */
fun thoughtCardText(
    steps: List<ChatProgressEvent>,
    thoughts: String,
): String {
    val list = steps.joinToString("\n") { "- ${it.label}" }
    val thought = thoughts.trim()
    return when {
        list.isEmpty() -> thoughts
        thought.isEmpty() -> list
        else -> "$list\n\n$thought"
    }
}

/** What the live Thought card shows right now. */
val ChatUiState.liveCardText: String get() = thoughtCardText(liveSteps, liveThinking)

/**
 * The thinking levels [ChatUiState.selectedThinkingLevel] can hold, matching
 * the engine's `thinkingLevel` (`low`, `medium`, `high`; Dua-Backend PR #128).
 * Null (the default) means the user has not picked one, so the key is omitted
 * and the server decides.
 */
object ChatThinkingLevels {
    const val LOW = "low"
    const val MEDIUM = "medium"
    const val HIGH = "high"
    val all: List<String> = listOf(LOW, MEDIUM, HIGH)

    /** The engine's `thinkingLevel` for [level], or null when none is chosen. */
    fun wireValue(level: String?): String? = level.takeIf { it in all }
}

/**
 * The reply languages the chat info drawer offers, matching the engine's `REPLY_LANGUAGES`
 * (Dua-Backend `app.py`). A fixed list, never free text. Null means the reply follows the user's language.
 */
object ChatReplyLanguages {
    val all: List<String> = REPLY_LANGUAGES

    /** The engine's `replyLanguage` for [language], or null when none is chosen. */
    fun wireValue(language: String?): String? = language.takeIf { it in all }
}

/**
 * One-time side effects. Sent through a `Channel(BUFFERED)` and read with
 * `receiveAsFlow()`, so each event is delivered once and never replays after a
 * rotation (unlike state, which a new collector always re-reads).
 */
sealed interface ChatUiEvent {
    data class ShowSnackbar(
        val message: String,
    ) : ChatUiEvent

    /** Dua saved [rule] for this channel (engine `channel_rule_saved`); the route says "Rule saved". */
    data class RuleSaved(
        val rule: String,
    ) : ChatUiEvent
}

/**
 * Re-exported from `core/data` so existing `feature/chat` callers keep the same symbol
 * while [ai.duagenai.design.core.data.ChatTranscriptStore] caches staged attachments
 * without depending on `feature/chat`.
 */
typealias ChatAttachment = ai.duagenai.design.core.data.ChatAttachment

/** Why a rule-based suggestion is on the empty Dua AI chat card ([ruleSuggestions]). */
enum class RuleSuggestionKind { RetryTask, StartTask, TodayAction }

/** One rule-based suggestion: its rule and the task or next action title it names. */
@Immutable
data class RuleSuggestion(
    val kind: RuleSuggestionKind,
    val title: String,
)

/** Most rule-based suggestions on the empty chat card. */
const val RULE_SUGGESTIONS_MAX = 3

/**
 * Suggestions from simple rules on the owner's own data, with no model call
 * (`DuaFeatures.ruleSuggestions`): first a failed or timed-out task (Retry), then a
 * waiting task (Start), each newest first, then today's open Next Actions in page order.
 * Blank and repeated titles are skipped; at most [max] come back.
 */
internal fun ruleSuggestions(
    tasks: List<DuaTask>,
    todayActions: List<String>,
    max: Int = RULE_SUGGESTIONS_MAX,
): List<RuleSuggestion> {
    val newest = tasks.sortedByDescending { it.createdAtMs }
    val candidates =
        newest
            .filter { it.state == DuaTaskState.Failed || it.state == DuaTaskState.TimedOut }
            .map { RuleSuggestion(RuleSuggestionKind.RetryTask, it.title) } +
            newest
                .filter { it.state == DuaTaskState.Queued }
                .map { RuleSuggestion(RuleSuggestionKind.StartTask, it.title) } +
            todayActions.map { RuleSuggestion(RuleSuggestionKind.TodayAction, it) }
    val seen = mutableSetOf<String>()
    return candidates
        .map { it.copy(title = it.title.trim()) }
        .filter { it.title.isNotEmpty() && seen.add(it.title.lowercase(Locale.ROOT)) }
        .take(max.coerceAtLeast(0))
}

/** Live progressive skill discovery state emitted via SSE `progress` events during a chat turn. */
enum class SkillProgressState {
    Searching,
    Loading,
}

/**
 * Resolves the active [SkillProgressState] from an SSE `progress` event.
 * Detects `step == "skills"` or labels matching "Searching skills…" / "Loading skill…",
 * and clears cleanly on "Dua: done", "Writing the answer…", or terminal states.
 */
internal fun resolveSkillProgress(
    current: SkillProgressState?,
    event: ChatProgressEvent,
): SkillProgressState? {
    val step = event.step.trim().lowercase(Locale.US)
    val label = event.label.trim().lowercase(Locale.US)
    val state = event.state.trim().lowercase(Locale.US)
    val isTerminal = state == "done" || state == "failed" || state == "skipped"
    if (isTerminal && (step == "skills" || label.contains("done") || label.contains("skill"))) {
        return null
    }
    if (label.contains("writing the answer") || label.endsWith(": done") || label == "done" ||
        step == "answer" || step == "writing"
    ) {
        return null
    }
    return when {
        label.contains("loading skill") -> SkillProgressState.Loading
        label.contains("searching skills") -> SkillProgressState.Searching
        step == "skills" -> if (isTerminal) null else (current ?: SkillProgressState.Searching)
        else -> current
    }
}
