package ai.duagenai.design.core.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.data.REPLY_LANGUAGES
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.MaxContentWidth
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.model.EngineRuntime
import ai.duagenai.design.core.model.ReadingMode
import ai.duagenai.design.core.model.SkillItem
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/* ============================================================================
 *  Composer sheets — Attach (+), Skills and Agent mode
 *
 *  The three ModalBottomSheets the live thread composer opens (see
 *  `ChatBar` in ChatBar.kt). They reuse the kit's existing sheet recipe
 *  (ArtifactsScreen's filter sheet: ModalBottomSheet on `colorScheme.surface`,
 *  `titleMedium` heading, gutter padding) and the Notifications row recipe
 *  (48dp+ row, label + M3 Switch) — no new visual language, no new colour.
 *
 *  DATA, NOT COPY
 *  --------------
 *  • Skills are loaded from the server (`GET /api/skills`); no hardcoded list
 *    is shipped by the client.
 *  • Connectors is a page of its own (`feature/chat/ui/ConnectorsPage.kt`).
 * ==========================================================================*/

/** Which composer sheet is open. Stored by name so `rememberSaveable` can keep it. */
enum class ComposerSheet { None, Plus, Skills, Mcp, QuickSkills, AgentMode }

/**
 * The Quick Action sheet: [QuickActionSheetContent] on a floating surface, 8dp off the screen's edges, so the
 * sheet itself is transparent and has no handle of its own.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickActionSheet(
    onOpenSkills: () -> Unit,
    onOpenMcp: () -> Unit,
    onDismiss: () -> Unit,
    onOpenCreate: (String) -> Unit = {},
    onUpload: () -> Unit = onDismiss,
    onPhotos: () -> Unit = onDismiss,
    onCamera: () -> Unit = onDismiss,
    onVideos: () -> Unit = onDismiss,
    onVoiceCall: () -> Unit = onDismiss,
    onVoiceNote: () -> Unit = onDismiss,
    onAutomate: (String) -> Unit = { onDismiss() },
    onContext: ((String) -> Unit)? = { onDismiss() },
    onAttachMemory: (() -> Unit)? = null,
    onExploreMore: () -> Unit = onDismiss,
    onAllAutomations: () -> Unit = onDismiss,
) {
    DuaSheet(
        onDismissRequest = onDismiss,
        sheetState =
            rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            ),
        containerColor = Color.Transparent,
        dragHandle = null,
    ) {
        Surface(
            modifier =
                Modifier
                    .navigationBarsPadding()
                    .padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
            shape = TeamilyShapes.hero,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            QuickActionSheetContent(
                onOpenSkills = onOpenSkills,
                onOpenMcp = onOpenMcp,
                onDismiss = onDismiss,
                onOpenCreate = onOpenCreate,
                onUpload = onUpload,
                onPhotos = onPhotos,
                onCamera = onCamera,
                onVideos = onVideos,
                onVoiceCall = onVoiceCall,
                onVoiceNote = onVoiceNote,
                onAutomate = onAutomate,
                onContext = onContext,
                onAttachMemory = onAttachMemory,
                onExploreMore = onExploreMore,
                onAllAutomations = onAllAutomations,
            )
        }
    }
}

/**
 * Backward compatibility alias for [QuickActionSheet].
 */
@Composable
fun ComposerPlusSheet(
    onOpenSkills: () -> Unit,
    onOpenMcp: () -> Unit,
    onDismiss: () -> Unit,
    onOpenCreate: (String) -> Unit = {},
    onUpload: () -> Unit = onDismiss,
    onPhotos: () -> Unit = onDismiss,
    onCamera: () -> Unit = onDismiss,
    onVideos: () -> Unit = onDismiss,
    onVoiceCall: () -> Unit = onDismiss,
    onVoiceNote: () -> Unit = onDismiss,
    onAutomate: (String) -> Unit = { onDismiss() },
    onContext: ((String) -> Unit)? = { onDismiss() },
    onAttachMemory: (() -> Unit)? = null,
    onExploreMore: () -> Unit = onDismiss,
    onAllAutomations: () -> Unit = onDismiss,
) = QuickActionSheet(
    onOpenSkills = onOpenSkills,
    onOpenMcp = onOpenMcp,
    onDismiss = onDismiss,
    onOpenCreate = onOpenCreate,
    onUpload = onUpload,
    onPhotos = onPhotos,
    onCamera = onCamera,
    onVideos = onVideos,
    onVoiceCall = onVoiceCall,
    onVoiceNote = onVoiceNote,
    onAutomate = onAutomate,
    onContext = onContext,
    onAttachMemory = onAttachMemory,
    onExploreMore = onExploreMore,
    onAllAutomations = onAllAutomations,
)

/** The Skills sheet: one 48dp+ switch row per Dua AI skill. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComposerSkillsSheet(
    enabledSkillIds: Set<String>,
    onToggleSkill: (String) -> Unit,
    onDismiss: () -> Unit,
    skills: List<SkillItem>? = null,
) {
    val spacing = LocalDuaGenAISpacing.current
    val haptics = rememberDuaHaptics()
    DuaSheet(
        onDismissRequest = onDismiss,
        sheetState =
            rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            ),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        SheetColumn(title = stringResource(R.string.composer_skills_sheet_title)) {
            if (!skills.isNullOrEmpty()) {
                skills.forEach { skill ->
                    DuaSwitchRow(
                        title = skill.title,
                        checked = skill.id in enabledSkillIds,
                        onCheckedChange = { checked ->
                            haptics.toggle(checked)
                            onToggleSkill(skill.id)
                        },
                        summary = skill.summary.ifBlank { null },
                        contentPadding = PaddingValues(horizontal = spacing.gutter, vertical = spacing.sm),
                    )
                }
            } else {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = spacing.gutter, vertical = spacing.md),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    Text(
                        text = stringResource(R.string.agent_skills_empty_title),
                        style = DuaGenAITextStyles.rowTitle,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.agent_skills_empty_body),
                        style = DuaGenAITextStyles.snippet,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** One row of the agent-mode sheet: the wire [id], its [label] and a one-line [summary]. */
data class AgentModeOption(
    val id: String,
    val label: String,
    val summary: String,
)

/**
 * The agent-mode sheet (Teamily's Auto / Instant / Agentic picker): one 48dp+
 * radio segment per [options] entry, [selected] checked, and the selected
 * option's summary below. A tap selects and closes.
 *
 * When [thinkingOptions] is not empty, a second "Thinking level" radio group
 * sits under the mode list (zip Low / Medium / High, plus Automatic). A tap
 * on a level keeps the sheet open so the mode can still be changed in the
 * same open. When [onSelectReadingMode] is set, a Reading Mode group follows
 * and also keeps the sheet open.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComposerAgentModeSheet(
    options: List<AgentModeOption>,
    selected: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
    selectedEngineRuntime: EngineRuntime? = null,
    onSelectEngineRuntime: ((EngineRuntime) -> Unit)? = null,
    thinkingOptions: List<AgentModeOption> = emptyList(),
    selectedThinkingLevel: String? = null,
    onSelectThinkingLevel: (String?) -> Unit = {},
    readingMode: ReadingMode = ReadingMode.Default,
    onSelectReadingMode: ((ReadingMode) -> Unit)? = null,
) {
    val spacing = LocalDuaGenAISpacing.current
    val haptics = rememberDuaHaptics()
    DuaSheet(
        onDismissRequest = onDismiss,
        sheetState =
            rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            ),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        SheetColumn(title = stringResource(R.string.chat_agent_mode_cd)) {
            AgentModeOptionSegments(options = options, selected = selected, onSelect = onSelect)
            if (onSelectEngineRuntime != null) {
                EngineRuntimeSection(
                    selected = selectedEngineRuntime ?: EngineRuntime.AUTO,
                    onSelect = onSelectEngineRuntime,
                    modifier = Modifier.padding(top = spacing.md),
                )
            }
            if (thinkingOptions.isNotEmpty()) {
                Row(
                    modifier =
                        Modifier.padding(
                            start = spacing.gutter,
                            end = spacing.gutter,
                            top = spacing.md,
                            bottom = spacing.xs,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = DuaIcons.Brain,
                        contentDescription = null,
                        tint = teamilyPalette().accentText,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(spacing.sm))
                    Text(
                        text = stringResource(R.string.chat_thinking_level_cd),
                        style = DuaGenAITextStyles.eyebrow,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.semantics { heading() },
                    )
                }
                AgentModeOptionSegments(
                    options = thinkingOptions,
                    selected = selectedThinkingLevel.orEmpty(),
                    onSelect = { id -> onSelectThinkingLevel(id.takeIf { it.isNotEmpty() }) },
                )
            }
            if (onSelectReadingMode != null) {
                val modes = ReadingMode.entries
                Text(
                    text = stringResource(R.string.appearance_reading_mode),
                    style = DuaGenAITextStyles.eyebrow,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier =
                        Modifier
                            .padding(
                                start = spacing.gutter,
                                end = spacing.gutter,
                                top = spacing.lg,
                                bottom = spacing.xs,
                            ).semantics { heading() },
                )
                DuaSegmentedControl(
                    segments =
                        modes.map { mode ->
                            DuaSegment(
                                label =
                                    stringResource(
                                        when (mode) {
                                            ReadingMode.Compact -> R.string.appearance_reading_compact
                                            ReadingMode.Balanced -> R.string.appearance_reading_balanced
                                            ReadingMode.Calm -> R.string.appearance_reading_calm
                                        },
                                    ),
                            )
                        },
                    selectedIndex = modes.indexOf(readingMode),
                    onSelect = { index ->
                        haptics.segmentTick()
                        onSelectReadingMode(modes[index])
                    },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = spacing.gutter),
                    role = Role.RadioButton,
                )
            }
        }
    }
}

/** One selectable radio group of [AgentModeOption] segments, with the selected option's summary below. */
@Composable
private fun AgentModeOptionSegments(
    options: List<AgentModeOption>,
    selected: String,
    onSelect: (String) -> Unit,
    horizontalPadding: Boolean = true,
) {
    val spacing = LocalDuaGenAISpacing.current
    val haptics = rememberDuaHaptics()
    val selectedIndex = options.indexOfFirst { it.id == selected }
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .then(if (horizontalPadding) Modifier.padding(horizontal = spacing.gutter) else Modifier),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        DuaSegmentedControl(
            segments = options.map { DuaSegment(label = it.label) },
            selectedIndex = selectedIndex,
            onSelect = { index ->
                haptics.segmentTick()
                onSelect(options[index].id)
            },
            modifier = Modifier.fillMaxWidth(),
            role = Role.RadioButton,
            compactLabelPadding = options.size >= 4,
        )
        val summary = options.getOrNull(selectedIndex)?.summary
        if (!summary.isNullOrEmpty()) {
            Text(
                text = summary,
                style = DuaGenAITextStyles.snippet,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Localized short label for [runtime] (`Auto`, `LangGraph`, `Mastra`, `MAF`). */
@Composable
fun engineRuntimeLabel(runtime: EngineRuntime): String =
    stringResource(
        when (runtime) {
            EngineRuntime.AUTO -> R.string.chat_engine_auto
            EngineRuntime.LANGGRAPH -> R.string.chat_engine_langgraph
            EngineRuntime.MASTRA -> R.string.chat_engine_mastra
            EngineRuntime.MAF -> R.string.chat_engine_maf
        },
    )

/** Radio options for the 4-pill Engine runtime selector. */
@Composable
fun engineRuntimeOptions(): List<AgentModeOption> =
    EngineRuntime.entries.map { runtime ->
        val label = engineRuntimeLabel(runtime)
        val summary =
            if (runtime == EngineRuntime.AUTO) {
                stringResource(R.string.chat_engine_auto_summary)
            } else {
                stringResource(R.string.chat_engine_lab_summary, label)
            }
        AgentModeOption(id = runtime.apiValue, label = label, summary = summary)
    }

/**
 * Reusable 4-pill Engine runtime selector (`Auto | LangGraph | Mastra | MAF`) with
 * the Lucide `Cpu` header and dynamic routing subtitle. Reuses [AgentModeOptionSegments]
 * and [DuaSegmentedControl] (48dp touch target, radio semantics).
 */
@Composable
fun EngineRuntimeSection(
    selected: EngineRuntime,
    onSelect: (EngineRuntime) -> Unit,
    modifier: Modifier = Modifier,
    horizontalPadding: Boolean = true,
) {
    val spacing = LocalDuaGenAISpacing.current
    val options = engineRuntimeOptions()
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier =
                Modifier.padding(
                    start = if (horizontalPadding) spacing.gutter else 0.dp,
                    end = if (horizontalPadding) spacing.gutter else 0.dp,
                    bottom = spacing.xs,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = DuaIcons.Cpu,
                contentDescription = null,
                tint = teamilyPalette().accentText,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(spacing.sm))
            Text(
                text = stringResource(R.string.chat_engine_title),
                style = DuaGenAITextStyles.eyebrow,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { heading() },
            )
        }
        AgentModeOptionSegments(
            options = options,
            selected = selected.apiValue,
            onSelect = { apiValue -> onSelect(EngineRuntime.fromApiValue(apiValue)) },
            horizontalPadding = horizontalPadding,
        )
    }
}

/** One selectable radio group of [AgentModeOption] rows (48dp+ touch target). */
@Composable
private fun AgentModeOptionRows(
    options: List<AgentModeOption>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val haptics = rememberDuaHaptics()
    Column(Modifier.selectableGroup()) {
        options.forEach { option ->
            val isSelected = option.id == selected
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .sizeIn(minHeight = 48.dp)
                        .selectable(
                            selected = isSelected,
                            role = Role.RadioButton,
                            onClick = {
                                haptics.segmentTick()
                                onSelect(option.id)
                            },
                        ).padding(horizontal = spacing.gutter, vertical = spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = isSelected, onClick = null)
                Spacer(Modifier.width(spacing.md))
                Column {
                    Text(
                        text = option.label,
                        style = DuaGenAITextStyles.rowTitle,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = option.summary,
                        style = DuaGenAITextStyles.snippet,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** The reply-language choices: Auto (follow the user's language, empty id) then the engine's fixed list. */
@Composable
fun replyLanguageOptions(): List<AgentModeOption> =
    listOf(
        AgentModeOption(
            "",
            stringResource(R.string.chat_reply_language_auto),
            stringResource(R.string.chat_reply_language_auto_summary),
        ),
    ) + REPLY_LANGUAGES.map { AgentModeOption(it, it, "") }

/**
 * The chat info drawer (Dua AI thread): a bottom sheet with the "Reply language" choice. The first row,
 * Auto (empty id), follows the language the user writes in; the others ask the engine to reply in that language.
 * A tap selects and closes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComposerChatInfoSheet(
    options: List<AgentModeOption>,
    selectedLanguage: String?,
    onSelectLanguage: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    DuaSheet(
        onDismissRequest = onDismiss,
        sheetState =
            rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            ),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        SheetColumn(title = stringResource(R.string.chat_info_title)) {
            SheetSectionLabel(stringResource(R.string.chat_reply_language))
            AgentModeOptionRows(
                options = options,
                selected = selectedLanguage.orEmpty(),
                onSelect = { id -> onSelectLanguage(id.takeIf { it.isNotEmpty() }) },
            )
        }
    }
}

// ---------------------------------------------------------------- pieces

@Composable
private fun SheetColumn(
    title: String,
    content: @Composable () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier =
                Modifier
                    .widthIn(max = MaxContentWidth)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(bottom = spacing.lg),
        ) {
            // Same heading recipe as the Artifacts filter sheet.
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier =
                    Modifier
                        .padding(start = spacing.gutter, end = spacing.gutter, bottom = spacing.sm)
                        .semantics { heading() },
            )
            content()
        }
    }
}

@Composable
private fun SheetSectionLabel(text: String) {
    val spacing = LocalDuaGenAISpacing.current
    Text(
        text = text,
        style = DuaGenAITextStyles.eyebrow,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier =
            Modifier
                .padding(
                    start = spacing.gutter,
                    end = spacing.gutter,
                    top = spacing.md,
                    bottom = spacing.xs,
                ).semantics { heading() },
    )
}
