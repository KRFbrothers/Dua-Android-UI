package ai.duagenai.design.feature.agentprofile.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.common.AGENT_CHAT_ID
import ai.duagenai.design.core.common.DUA_AI_TITLE
import ai.duagenai.design.core.common.briefWhenText
import ai.duagenai.design.core.common.formatLastRunAt
import ai.duagenai.design.core.common.isOfficialAgentThread
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.model.AgentInstructionItem
import ai.duagenai.design.core.model.AgentTriggerItem
import ai.duagenai.design.core.model.SkillItem
import ai.duagenai.design.core.ui.AgentAvatar
import ai.duagenai.design.core.ui.AgentIcon
import ai.duagenai.design.core.ui.ComposerChatInfoSheet
import ai.duagenai.design.core.ui.DuaAlertDialog
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.DuaCard
import ai.duagenai.design.core.ui.DuaIconButton
import ai.duagenai.design.core.ui.DuaIcons
import ai.duagenai.design.core.ui.DuaLoadingIndicator
import ai.duagenai.design.core.ui.DuaSheet
import ai.duagenai.design.core.ui.DuaTitlePill
import ai.duagenai.design.core.ui.VerifiedCheck
import ai.duagenai.design.core.ui.replyLanguageOptions
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * Agent profile — SVG 01 (top), 02 (scrolled), 03 (more-sheet), 04 (Skills
 * open) and 05 (Connectors open). ONE screen for every agent: [agentId] picks
 * the avatar and [agentName] the title. The `initial*` parameters exist so
 * previews and tests can open each frame directly; the app passes none of them.
 *
 * Action pill (reference order): robot → Agent workspace · id card → Overview
 * (the full profile) · person+ → New Group · ⋯ → more-sheet (Share, Clear Chat
 * History, Delete agent).
 *
 * Mute / Pin are hoisted when the caller passes their handlers (the nav host
 * keeps them per agent); otherwise the screen keeps its own copy (previews).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DuaAgentProfileScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onOpenWorkspace: () -> Unit = {},
    /** Opens Live Voice. */
    onOpenVoiceCall: () -> Unit = {},
    agentName: String = DUA_AI_TITLE,
    agentId: String = AGENT_CHAT_ID,
    onOpenOverview: () -> Unit = {},
    skillsList: List<SkillItem> = emptyList(),
    /** Dua AI's reply language (null = follow the user's language). */
    replyLanguage: String? = null,
    /** Non-null only on Dua AI: shows the Chat info row (reply language) and saves the choice. */
    onReplyLanguageChange: ((String?) -> Unit)? = null,
    /** The agent's saved instructions / system prompt. */
    systemPrompt: String = "",
    instructionsList: List<AgentInstructionItem> = emptyList(),
    instructionsLoading: Boolean = false,
    instructionsError: String? = null,
    onRetryInstructions: () -> Unit = {},
    triggersList: List<AgentTriggerItem> = emptyList(),
    triggersLoading: Boolean = false,
    triggersError: String? = null,
    onRetryTriggers: () -> Unit = {},
    onAddSkill: () -> Unit = {},
    onRunTrigger: (String) -> Unit = {},
    runningTriggerId: String? = null,
    triggerNotice: String? = null,
    onConsumeTriggerNotice: () -> Unit = {},
    muted: Boolean = false,
    onMutedChange: ((Boolean) -> Unit)? = null,
    pinned: Boolean = false,
    onPinnedChange: ((Boolean) -> Unit)? = null,
    /** Clear Chat History, after the confirm dialog. */
    onClearHistory: () -> Unit = {},
    clearingHistory: Boolean = false,
    /** Delete agent, after the confirm dialog. Only called when [canDelete]. */
    canDelete: Boolean = isUserMadeAgent(agentId),
    onDelete: () -> Unit = {},
    deletingAgent: Boolean = false,
    initialSkillsExpanded: Boolean = false,
    initialSheetOpen: Boolean = false,
    initialScrollToEnd: Boolean = false,
    scrollState: ScrollState = rememberScrollState(),
    /** The agent's own avatar (`look:` value or small picture). Null on Dua AI keeps its default mark. */
    avatar: String? = null,
    /** True when this account may edit the agent (one it owns, or Dua AI for its owner). */
    canEditLook: Boolean = false,
    /** Opens Edit agent (avatar, name, description) from the avatar's edit badge. */
    onOpenSettings: () -> Unit = {},
) {
    val c = rememberAgentColors()
    var chatInfoSheet by rememberSaveable { mutableStateOf(false) }
    var skills by rememberSaveable { mutableStateOf(initialSkillsExpanded) }
    var sheet by rememberSaveable { mutableStateOf(initialSheetOpen) }
    // "clear" / "delete" while its confirm dialog is up.
    var confirm by rememberSaveable { mutableStateOf<String?>(null) }
    val toggles = remember { mutableStateMapOf<String, Boolean>() }

    fun on(key: String) = toggles[key] == true
    val isMuted = if (onMutedChange != null) muted else on("mute")
    val setMuted: (Boolean) -> Unit = onMutedChange ?: { toggles["mute"] = it }
    val isPinned = if (onPinnedChange != null) pinned else on("pin")
    val setPinned: (Boolean) -> Unit = onPinnedChange ?: { toggles["pin"] = it }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val shareFailedMsg = stringResource(R.string.agent_share_failed)
    val shareText = stringResource(R.string.agent_share_text, agentName)
    val shareTitle = stringResource(R.string.agent_share)

    fun toast(msg: String) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(msg)
        }
    }
    if (initialScrollToEnd) LaunchedEffect(Unit) { scrollState.scrollTo(scrollState.maxValue) }
    LaunchedEffect(triggerNotice) {
        val msg = triggerNotice ?: return@LaunchedEffect
        toast(msg)
        onConsumeTriggerNotice()
    }
    val titleInk = if (sheet) c.dim else c.ink

    Box(modifier.fillMaxSize().background(c.body)) {
        Column(Modifier.fillMaxSize()) {
            // Dua Warm top bar: Back circle + name pill.
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(c.topbar)
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DuaIconButton(onClick = onBack, contentDescription = stringResource(R.string.back)) {
                    Icon(
                        DuaIcons.ArrowLeft,
                        contentDescription = null,
                        tint = titleInk,
                        modifier = Modifier.size(LocalDuaGenAISizes.current.iconLg),
                    )
                }
                Spacer(Modifier.width(8.dp))
                DuaTitlePill(modifier = Modifier.weight(1f, fill = false), isHeading = true) {
                    Text(
                        text = agentName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = titleInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .navigationBarsPadding(),
            ) {
                // Dua Warm AgentProfileScreen header: centred avatar (edit badge when the
                // look can change), name + AI chip, and a muted capsule of four round actions.
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .background(c.body)
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box {
                        AgentAvatar(
                            agentId,
                            avatar,
                            size = 96.dp,
                            contentDescription = stringResource(R.string.cd_avatar, agentName),
                        )
                        if (canEditLook) {
                            DuaIconButton(
                                onClick = onOpenSettings,
                                contentDescription = stringResource(R.string.agent_settings_title),
                                modifier = Modifier.align(Alignment.BottomEnd).offset(x = 8.dp, y = 8.dp),
                            ) {
                                Icon(
                                    DuaIcons.Pencil,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            agentName,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = titleInk,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier =
                                Modifier
                                    .weight(1f, fill = false)
                                    .semantics { heading() },
                        )
                        if (isOfficialAgentThread(agentId)) VerifiedCheck()
                        Text(
                            stringResource(R.string.agent_ai_badge),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier =
                                Modifier
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                    Row(
                        modifier =
                            Modifier
                                .clip(CircleShape)
                                .background(c.recessed)
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val actions =
                            listOf<Triple<String, String, () -> Unit>>(
                                Triple("robot", stringResource(R.string.agent_action_workspace), onOpenWorkspace),
                                Triple("idcard", stringResource(R.string.agent_action_full_profile), onOpenOverview),
                                Triple("more", stringResource(R.string.agent_action_more), { sheet = true }),
                            )
                        for ((icon, label, action) in actions) {
                            Box(
                                Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable(role = Role.Button, onClick = action)
                                    .semantics { contentDescription = label },
                                contentAlignment = Alignment.Center,
                            ) { AgentIcon(icon, 24.dp, MaterialTheme.colorScheme.onSurface) }
                        }
                    }
                }
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .background(c.body)
                            .padding(top = 10.dp, bottom = 40.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // One surface-card with hairline; every row is a muted tile + label (Dua Warm AgentProfileScreen).
                    DuaCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                            ProfileRow(
                                c,
                                "phone",
                                stringResource(R.string.agent_voice_call),
                                trail = Trail.ChevRight,
                                onClick = onOpenVoiceCall,
                            )
                            val skillCount = skillsList.size
                            ProfileRow(
                                c,
                                "puzzle",
                                stringResource(R.string.agent_skills),
                                subtitle = pluralStringResource(R.plurals.agent_skills_active, skillCount, skillCount),
                                trail = if (skills) Trail.ChevUp else Trail.ChevDown,
                                onClick = { skills = !skills },
                            )
                            if (skills) {
                                Column(
                                    Modifier.fillMaxWidth().padding(start = 64.dp, top = 4.dp, bottom = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    if (skillsList.isNotEmpty()) {
                                        for (item in skillsList) {
                                            Column {
                                                Text(
                                                    item.name,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = c.ink,
                                                )
                                                Text(
                                                    item.description,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = c.ink2,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    } else {
                                        Column {
                                            Text(
                                                stringResource(R.string.agent_skills_empty_title),
                                                style = MaterialTheme.typography.titleSmall,
                                                color = c.ink,
                                            )
                                            Text(
                                                stringResource(R.string.agent_skills_empty_body),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = c.ink2,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    DuaButton(
                                        onClick = onAddSkill,
                                        modifier = Modifier.fillMaxWidth(),
                                        variant = DuaButtonVariant.Outline,
                                    ) { Text(stringResource(R.string.agent_add_skill), maxLines = 1) }
                                }
                            }
                            if (onReplyLanguageChange != null) {
                                ProfileRow(
                                    c,
                                    "translate",
                                    stringResource(R.string.chat_info_title),
                                    subtitle =
                                        stringResource(R.string.chat_reply_language) + ": " +
                                            (replyLanguage ?: stringResource(R.string.chat_reply_language_auto)),
                                    trail = Trail.ChevRight,
                                    onClick = { chatInfoSheet = true },
                                )
                            }
                            ProfileRow(
                                c,
                                "bell",
                                stringResource(R.string.agent_mute),
                                trail = Trail.Toggle,
                                checked = isMuted,
                                onToggle = setMuted,
                            )
                            ProfileRow(
                                c,
                                "pin",
                                stringResource(R.string.agent_pin),
                                trail = Trail.Toggle,
                                checked = isPinned,
                                onToggle = setPinned,
                            )
                        }
                    }
                    DuaCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                        val trimmedSystemPrompt = systemPrompt.trim()
                        val hasSystemPrompt = trimmedSystemPrompt.isNotEmpty()
                        val totalInstructionsCount = instructionsList.size + if (hasSystemPrompt) 1 else 0
                        Column(
                            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ProfileRow(
                                c,
                                "book",
                                stringResource(R.string.agent_instructions_title),
                                subtitle =
                                    if (!instructionsLoading && instructionsError == null &&
                                        totalInstructionsCount > 0
                                    ) {
                                        pluralStringResource(
                                            R.plurals.agent_instructions_count,
                                            totalInstructionsCount,
                                            totalInstructionsCount,
                                        )
                                    } else {
                                        null
                                    },
                            )
                            if (hasSystemPrompt) {
                                Text(
                                    text = trimmedSystemPrompt,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = c.ink,
                                    modifier = Modifier.testTag("agent_profile_system_prompt"),
                                )
                            }
                            when {
                                instructionsLoading -> {
                                    Box(
                                        Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        DuaLoadingIndicator(
                                            contentDescription = stringResource(R.string.agent_instructions_loading_cd),
                                            modifier = Modifier.size(LocalDuaGenAISizes.current.iconXl),
                                        )
                                    }
                                }

                                instructionsError != null -> {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(instructionsError, style = DuaGenAITextStyles.snippet, color = c.dangerInk)
                                        DuaButton(onClick = onRetryInstructions, variant = DuaButtonVariant.Outline) {
                                            Text(stringResource(R.string.action_retry), maxLines = 1)
                                        }
                                    }
                                }

                                instructionsList.isEmpty() && !hasSystemPrompt -> {
                                    Text(
                                        stringResource(R.string.agent_instructions_empty),
                                        style = DuaGenAITextStyles.snippet,
                                        color = c.ink2,
                                    )
                                }

                                instructionsList.isNotEmpty() -> {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (hasSystemPrompt) Hairline(c)
                                        instructionsList.forEachIndexed { index, item ->
                                            if (index > 0) Hairline(c)
                                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    text = item.instruction,
                                                    style =
                                                        if (item.isActive) {
                                                            MaterialTheme.typography.bodyMedium.copy(
                                                                fontWeight = FontWeight.SemiBold,
                                                            )
                                                        } else {
                                                            MaterialTheme.typography.bodyMedium
                                                        },
                                                    color = if (item.isActive) c.ink else c.ink2,
                                                )
                                                if (!item.isActive) {
                                                    Text(
                                                        text = stringResource(R.string.agent_instruction_inactive),
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = c.ink2,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    DuaCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                        Column(
                            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ProfileRow(
                                c,
                                "bolt",
                                stringResource(R.string.agent_triggers_title),
                                subtitle =
                                    if (!triggersLoading && triggersError == null && triggersList.isNotEmpty()) {
                                        pluralStringResource(
                                            R.plurals.agent_triggers_count,
                                            triggersList.size,
                                            triggersList.size,
                                        )
                                    } else {
                                        null
                                    },
                            )
                            when {
                                triggersLoading -> {
                                    Box(
                                        Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        DuaLoadingIndicator(
                                            contentDescription = stringResource(R.string.agent_triggers_loading_cd),
                                            modifier = Modifier.size(LocalDuaGenAISizes.current.iconXl),
                                        )
                                    }
                                }

                                triggersError != null -> {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(triggersError, style = DuaGenAITextStyles.snippet, color = c.dangerInk)
                                        DuaButton(onClick = onRetryTriggers, variant = DuaButtonVariant.Outline) {
                                            Text(stringResource(R.string.action_retry), maxLines = 1)
                                        }
                                    }
                                }

                                triggersList.isEmpty() -> {
                                    Text(
                                        stringResource(R.string.agent_triggers_empty),
                                        style = DuaGenAITextStyles.snippet,
                                        color = c.ink2,
                                    )
                                }

                                else -> {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        triggersList.forEachIndexed { index, trigger ->
                                            if (index > 0) Hairline(c)
                                            val title =
                                                trigger.prompt.ifBlank { stringResource(R.string.schedule_untitled) }
                                            val whenText = briefWhenText(trigger)
                                            val pausedLabel = stringResource(R.string.agent_trigger_paused)
                                            val lastRunLabel =
                                                trigger.lastRunAt?.takeIf { it.isNotBlank() }?.let { raw ->
                                                    stringResource(
                                                        R.string.automations_last_run,
                                                        formatLastRunAt(raw) ?: raw,
                                                    )
                                                }
                                            val subtitle =
                                                buildString {
                                                    append(whenText)
                                                    if (!trigger.enabled) {
                                                        append(" · ")
                                                        append(pausedLabel)
                                                    }
                                                    if (lastRunLabel != null) {
                                                        append(" · ")
                                                        append(lastRunLabel)
                                                    }
                                                }
                                            val runLabel = stringResource(R.string.agent_trigger_run)
                                            val runCd = stringResource(R.string.agent_trigger_run_cd, title)
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            ) {
                                                Column(
                                                    Modifier.weight(1f),
                                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                                ) {
                                                    Text(
                                                        text = title,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        color = c.ink,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    Text(
                                                        text = subtitle,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = c.ink2,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                                DuaButton(
                                                    onClick = { onRunTrigger(trigger.id) },
                                                    enabled = runningTriggerId == null,
                                                    variant = DuaButtonVariant.Outline,
                                                    modifier =
                                                        Modifier
                                                            .testTag("trigger_run_${trigger.id}")
                                                            .semantics { contentDescription = runCd },
                                                ) {
                                                    Text(runLabel, maxLines = 1)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (sheet) {
            DuaSheet(
                onDismissRequest = { sheet = false },
                sheetState =
                    rememberBottomSheetState(
                        initialValue = SheetValue.Hidden,
                        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
                    ),
                containerColor = c.sheet,
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(bottom = 24.dp),
                ) {
                    val items =
                        listOf<Triple<String, String, Color>>(
                            Triple("share", stringResource(R.string.agent_share), c.ink),
                            Triple("eraser", stringResource(R.string.agent_clear_history), c.dangerInk),
                            Triple("trash", stringResource(R.string.agent_delete), c.dangerInk),
                        )
                    items.forEachIndexed { i, (icon, label, ink) ->
                        // Built-in agents cannot be deleted, and destructive actions are
                        // disabled while an in-flight clear or delete request is running.
                        val enabled =
                            when (i) {
                                1 -> !clearingHistory && !deletingAgent
                                2 -> canDelete && !deletingAgent && !clearingHistory
                                else -> true
                            }
                        val rowInk = if (enabled) ink else ink.copy(alpha = 0.38f)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .clickable(enabled = enabled, role = Role.Button) {
                                    if (!enabled) return@clickable
                                    sheet = false
                                    when (i) {
                                        0 -> {
                                            launchAgentShare(
                                                context = context,
                                                shareTitle = shareTitle,
                                                shareText = shareText,
                                                shareFailedMsg = shareFailedMsg,
                                                onError = ::toast,
                                            )
                                        }

                                        1 -> {
                                            confirm = "clear"
                                        }

                                        else -> {
                                            confirm = "delete"
                                        }
                                    }
                                }.padding(horizontal = 24.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            AgentIcon(icon, 24.dp, rowInk)
                            Text(label, style = DuaGenAITextStyles.chatRowTitle, color = rowInk)
                        }
                    }
                }
            }
        }
        if (chatInfoSheet && onReplyLanguageChange != null) {
            ComposerChatInfoSheet(
                options = replyLanguageOptions(),
                selectedLanguage = replyLanguage,
                onSelectLanguage = { language ->
                    chatInfoSheet = false
                    onReplyLanguageChange(language)
                },
                onDismiss = { chatInfoSheet = false },
            )
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp))
    }

    when (confirm) {
        "clear" -> {
            DuaAlertDialog(
                onDismissRequest = { confirm = null },
                title = { Text(stringResource(R.string.agent_clear_confirm_title)) },
                text = { Text(stringResource(R.string.agent_clear_confirm_body)) },
                confirmButton = {
                    DuaButton(
                        variant = DuaButtonVariant.Destructive,
                        enabled = !clearingHistory && !deletingAgent,
                        onClick = {
                            confirm = null
                            onClearHistory()
                        },
                    ) { Text(stringResource(R.string.agent_clear_confirm)) }
                },
                dismissButton = {
                    DuaButton(variant = DuaButtonVariant.Outline, onClick = {
                        confirm = null
                    }) { Text(stringResource(R.string.profile_cancel)) }
                },
            )
        }

        "delete" -> {
            DuaAlertDialog(
                onDismissRequest = { confirm = null },
                title = { Text(stringResource(R.string.agent_delete_confirm_title, agentName)) },
                text = { Text(stringResource(R.string.agent_delete_confirm_body)) },
                confirmButton = {
                    DuaButton(
                        variant = DuaButtonVariant.Destructive,
                        enabled = !deletingAgent && !clearingHistory,
                        onClick = {
                            confirm = null
                            onDelete()
                        },
                    ) { Text(stringResource(R.string.agent_delete_confirm)) }
                },
                dismissButton = {
                    DuaButton(variant = DuaButtonVariant.Outline, onClick = {
                        confirm = null
                    }) { Text(stringResource(R.string.profile_cancel)) }
                },
            )
        }
    }
}
