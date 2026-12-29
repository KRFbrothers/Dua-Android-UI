@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package ai.duagenai.design.feature.settings.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.data.RuntimeProbe
import ai.duagenai.design.core.data.RuntimeStatus
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.model.SkillItem
import ai.duagenai.design.core.ui.DuaAlertDialog
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.DuaChip
import ai.duagenai.design.core.ui.DuaDivider
import ai.duagenai.design.core.ui.DuaIcons
import ai.duagenai.design.core.ui.DuaSearchField
import ai.duagenai.design.core.ui.DuaSwitch
import ai.duagenai.design.core.ui.DuaSwitchRow
import ai.duagenai.design.core.ui.DuaTextButton
import ai.duagenai.design.core.ui.FlowPage
import ai.duagenai.design.core.ui.ListLoad
import ai.duagenai.design.core.ui.ListLoadStatus
import ai.duagenai.design.core.ui.SettingsRow
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/* ============================================================================
 *  Live flows from index (1).html that the nav host did not have yet:
 *  profile stat lists, the public profile, consolidated settings, and the
 *  eight Create screens. Colours are the existing theme, except the eight
 *  Create tiles, which keep the product colours the HTML names for them.
 * ==========================================================================*/

/** One Settings directory row; top level because Compose cannot lower a local class used inside a composable lambda. */
private class DirRow(
    val group: String,
    val title: String,
    val subtitle: String = "",
    val trailing: String = "",
    val danger: Boolean = false,
    val checked: Boolean? = null,
    val icon: ImageVector? = null,
    val onClick: () -> Unit = {},
)

@Composable
internal fun SettingsDirectory(
    themeLabel: String,
    notificationsLabel: String,
    onOpenRuntimes: () -> Unit,
    onOpenSkills: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenNotifications: () -> Unit,
    /** Shows the one "Sign out" row. Only true while a session exists. */
    signedIn: Boolean,
    /** Persisted task-completion notification toggle. */
    taskCompletionAlerts: Boolean = true,
    onToggleTaskCompletionAlerts: (Boolean) -> Unit = {},
    /** Persisted "Choose agents automatically" toggle. */
    autoAgent: Boolean = true,
    onToggleAutoAgent: (Boolean) -> Unit = {},
    /** Confirmed sign-out: the caller ends the server session and goes Home. */
    onSignOut: () -> Unit,
    /** App-bar search icon focuses this field. */
    searchFocusRequester: FocusRequester? = null,
) {
    val spacing = LocalDuaGenAISpacing.current
    var query by rememberSaveable { mutableStateOf("") }
    var confirmSignOut by rememberSaveable { mutableStateOf(false) }
    val needle = query.trim().lowercase()

    val groupAi = stringResource(R.string.settings_group_ai)
    val groupPreferences = stringResource(R.string.settings_group_preferences)
    val groupProfile = stringResource(R.string.settings_group_profile)
    val rows =
        listOfNotNull(
            DirRow(
                groupAi,
                stringResource(R.string.runtimes_title),
                stringResource(R.string.runtimes_settings_subtitle),
                icon = DuaIcons.Monitor,
                onClick = onOpenRuntimes,
            ),
            DirRow(
                groupAi,
                stringResource(R.string.settings_row_skill_config),
                stringResource(R.string.skill_config_settings_subtitle),
                icon = DuaIcons.Wrench,
                onClick = onOpenSkills,
            ),
            DirRow(
                groupAi,
                stringResource(R.string.settings_row_auto_agent),
                stringResource(R.string.settings_auto_agent_subtitle),
                checked = autoAgent,
                onClick = { onToggleAutoAgent(!autoAgent) },
            ),
            DirRow(
                groupPreferences,
                stringResource(R.string.settings_row_task_alerts),
                checked = taskCompletionAlerts,
                onClick = { onToggleTaskCompletionAlerts(!taskCompletionAlerts) },
            ),
            DirRow(
                groupProfile,
                stringResource(R.string.appearance_title),
                trailing = themeLabel,
                icon = DuaIcons.Moon,
                onClick = onOpenAppearance,
            ),
            DirRow(
                groupProfile,
                stringResource(R.string.notifications_title),
                trailing = notificationsLabel,
                icon = DuaIcons.Bell,
                onClick = onOpenNotifications,
            ),
            // THE one Sign out in the app. Signed out there is nothing to end,
            // so the row is absent and Settings → Sign in is the way in.
            if (signedIn) {
                DirRow(
                    // Its own card under the groups, with no label.
                    "",
                    stringResource(R.string.settings_sign_out_label),
                    stringResource(R.string.settings_sign_out_row_subtitle),
                    danger = true,
                    icon = DuaIcons.LogOut,
                    onClick = { confirmSignOut = true },
                )
            } else {
                null
            },
        )
    val visible =
        rows.filter { row ->
            needle.isEmpty() ||
                row.group.lowercase().contains(needle) ||
                row.title.lowercase().contains(needle) ||
                row.subtitle.lowercase().contains(needle)
        }

    val settingsSearch = stringResource(R.string.settings_search)
    // Dua-Duet's settings search: the shared search pill.
    DuaSearchField(
        query = query,
        onQueryChange = { query = it },
        placeholder = settingsSearch,
        modifier = Modifier.fillMaxWidth(),
        inputTestTag = "settings_search_input",
        inputModifier = if (searchFocusRequester != null) Modifier.focusRequester(searchFocusRequester) else Modifier,
    )
    if (visible.isEmpty()) {
        Text(
            text = stringResource(R.string.flow_no_match),
            style = DuaGenAITextStyles.rowTitle,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = stringResource(R.string.flow_no_match_hint),
            style = DuaGenAITextStyles.snippet,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    } else {
        // Dua-Duet `SettingsScreen` groups: a grey label over one muted 22dp
        // card (`SettingsDuetCard`), its rows split by hairline dividers.
        for ((group, groupRows) in visible.groupBy { it.group }) {
            if (group.isNotEmpty()) {
                Text(
                    text = group,
                    style = DuaGenAITextStyles.snippet,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier =
                        Modifier
                            .padding(top = spacing.sm, start = spacing.xs)
                            .semantics { heading() },
                )
            }
            SettingsDuetCard(Modifier.testTag("settings_group_${group.filter { it.isLetter() }.lowercase()}")) {
                Column {
                    groupRows.forEachIndexed { index, row ->
                        if (index > 0) {
                            DuaDivider()
                        }
                        if (row.checked != null) {
                            DuaSwitchRow(
                                title = row.title,
                                checked = row.checked,
                                onCheckedChange = { row.onClick() },
                                summary = row.subtitle.ifBlank { null },
                                contentPadding = PaddingValues(horizontal = spacing.lg, vertical = spacing.s12),
                            )
                        } else {
                            val trailing = row.trailing
                            SettingsRow(
                                title = row.title,
                                subtitle =
                                    if (trailing.isBlank()) {
                                        row.subtitle.ifBlank { " " }
                                    } else {
                                        if (row.subtitle.isBlank()) trailing else "${row.subtitle} · $trailing"
                                    },
                                icon = row.icon,
                                onClick = row.onClick,
                                titleColor = if (row.danger) MaterialTheme.colorScheme.error else Color.Unspecified,
                            )
                        }
                    }
                }
            }
        }
    }

    if (confirmSignOut) {
        DuaAlertDialog(
            onDismissRequest = { confirmSignOut = false },
            title = { Text(stringResource(R.string.settings_sign_out_title)) },
            text = {
                Text(
                    stringResource(R.string.settings_sign_out_body),
                )
            },
            confirmButton = {
                DuaButton(onClick = {
                    confirmSignOut = false
                    onSignOut()
                }) { Text(stringResource(R.string.settings_sign_out_label)) }
            },
            dismissButton = {
                DuaButton(variant = DuaButtonVariant.Outline, onClick = {
                    confirmSignOut = false
                }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

/**
 * Runtimes — the two backend checks.
 *
 * Every row used to end in `· Ready`, a literal in a string template. Nothing
 * had asked. The backends (Node API, Python engine) are services the app really
 * calls, so their status is asked for and shown as the answer that came back.
 */
@Composable
internal fun RuntimesScreen(
    onBack: () -> Unit,
    /** Injected by a test; the real probe by default. */
    probe: RuntimeProbe = remember { RuntimeProbe() },
) {
    val spacing = LocalDuaGenAISpacing.current
    val scope = rememberCoroutineScope()
    var apiStatus by remember { mutableStateOf<RuntimeStatus?>(null) }
    var engineStatus by remember { mutableStateOf<RuntimeStatus?>(null) }
    var checking by remember { mutableStateOf(false) }

    fun check() {
        if (checking) return
        checking = true
        apiStatus = null
        engineStatus = null
        scope.launch {
            // Sequential, not parallel: two cold Cloud Run services at once is
            // the one case where the phone's radio is the bottleneck, and the
            // screen shows both answers together anyway.
            apiStatus = probe.probeApi()
            engineStatus = probe.probeEngine()
            checking = false
        }
    }

    LaunchedEffect(Unit) { check() }

    FlowPage(title = stringResource(R.string.runtimes_title), onBack = onBack) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(bottom = spacing.xxl),
        ) {
            Note(stringResource(R.string.runtimes_intro))

            SectionLabel(stringResource(R.string.runtimes_backends_label))
            Note(stringResource(R.string.runtimes_backends_note))
            BackendRow(
                title = stringResource(R.string.runtimes_api_title),
                subtitle = stringResource(R.string.runtimes_api_subtitle),
                status = apiStatus,
                checking = checking,
            )
            BackendRow(
                title = stringResource(R.string.runtimes_engine_title),
                subtitle = stringResource(R.string.runtimes_engine_subtitle),
                status = engineStatus,
                checking = checking,
            )
            Row(
                Modifier.fillMaxWidth().padding(horizontal = spacing.gutter, vertical = spacing.sm),
                horizontalArrangement = Arrangement.End,
            ) {
                DuaTextButton(onClick = { check() }, enabled = !checking) {
                    Text(stringResource(R.string.runtimes_recheck))
                }
            }
        }
    }
}

/**
 * A backend row: its name, what it serves, and the status the probe returned.
 *
 * The status is a separate line rather than a suffix on the subtitle, because a
 * failure sentence ("Not ready · supabase failed") is longer than a word and
 * would be truncated inside a one-line subtitle.
 */
@Composable
private fun BackendRow(
    title: String,
    subtitle: String,
    status: RuntimeStatus?,
    checking: Boolean,
) {
    val spacing = LocalDuaGenAISpacing.current
    val (label, detail, tint) =
        when {
            checking || status == null -> {
                Triple(
                    stringResource(R.string.runtimes_checking),
                    null,
                    MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            status is RuntimeStatus.Ready -> {
                Triple(
                    stringResource(R.string.runtimes_ready),
                    status.detail,
                    teamilyPalette().accentText,
                )
            }

            status is RuntimeStatus.NotReady -> {
                Triple(
                    stringResource(R.string.runtimes_not_ready),
                    status.detail,
                    MaterialTheme.colorScheme.error,
                )
            }

            status is RuntimeStatus.Unreachable -> {
                Triple(
                    stringResource(R.string.runtimes_unreachable),
                    status.detail,
                    MaterialTheme.colorScheme.error,
                )
            }

            else -> {
                Triple(
                    stringResource(R.string.runtimes_not_reported),
                    null,
                    MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    Column(Modifier.fillMaxWidth().padding(horizontal = spacing.gutter, vertical = spacing.sm)) {
        Text(
            text = title,
            style = DuaGenAITextStyles.rowTitle,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = subtitle,
            style = DuaGenAITextStyles.snippet,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = if (detail.isNullOrBlank()) label else "$label · $detail",
            style = DuaGenAITextStyles.meta,
            color = tint,
        )
    }
}

internal data class AdkBuiltInTool(
    val id: String,
    @StringRes val nameRes: Int,
    @StringRes val descriptionRes: Int,
    val enabled: Boolean = true,
)

private val DEFAULT_ADK_TOOLS =
    listOf(
        AdkBuiltInTool("google_search", R.string.adk_tool_google_search_name, R.string.adk_tool_google_search_desc),
        AdkBuiltInTool("fetch_url", R.string.adk_tool_fetch_url_name, R.string.adk_tool_fetch_url_desc),
        AdkBuiltInTool("run_python", R.string.adk_tool_run_python_name, R.string.adk_tool_run_python_desc),
        AdkBuiltInTool("generate_image", R.string.adk_tool_generate_image_name, R.string.adk_tool_generate_image_desc),
        AdkBuiltInTool("remember", R.string.adk_tool_remember_name, R.string.adk_tool_remember_desc),
        AdkBuiltInTool("recall", R.string.adk_tool_recall_name, R.string.adk_tool_recall_desc),
        AdkBuiltInTool(
            "search_documents",
            R.string.adk_tool_search_documents_name,
            R.string.adk_tool_search_documents_desc,
        ),
    )

@Composable
internal fun SkillConfigScreen(
    enabledIds: Set<String>,
    onToggle: (String) -> Unit,
    onBack: () -> Unit,
    skills: List<SkillItem> = emptyList(),
    /** Where [skills] stands: no persona count and no "No skills yet" until it is Loaded. */
    load: ListLoad = ListLoad.Loaded,
    onRetry: () -> Unit = {},
    onSignIn: () -> Unit = {},
) {
    val spacing = LocalDuaGenAISpacing.current
    val palette = teamilyPalette()

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableIntStateOf(0) } // 0: All, 1: Personas, 2: Built-in

    val selectedCategoryIndex = selectedCategory.coerceAtMost(2)
    val categories =
        buildList {
            add(stringResource(R.string.skills_tab_all))
            add(
                if (load ==
                    ListLoad.Loaded
                ) {
                    stringResource(R.string.skills_tab_personas_count, skills.size)
                } else {
                    stringResource(R.string.skills_tab_personas)
                },
            )
            add(stringResource(R.string.skills_tab_built_in, DEFAULT_ADK_TOOLS.size))
        }

    val query = searchQuery.trim().lowercase()

    FlowPage(title = stringResource(R.string.skills_config_title), onBack = onBack) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = spacing.xxl),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            // Hero Status & Summary Card
            Surface(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.gutter, vertical = spacing.sm),
                shape = TeamilyShapes.lg,
                color = palette.cardSummaryColor,
                border = BorderStroke(1.dp, palette.heroCardBorder),
            ) {
                Column(
                    modifier = Modifier.padding(spacing.md),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        ) {
                            Icon(
                                DuaIcons.SlidersHorizontal,
                                contentDescription = null,
                                tint = palette.primaryInk,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = stringResource(R.string.capability_engine_title),
                                style = DuaGenAITextStyles.rowTitle,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        val activeCount = enabledIds.size
                        if (load == ListLoad.Loaded) {
                            Surface(
                                shape = TeamilyShapes.md,
                                color = palette.primarySoft,
                            ) {
                                Text(
                                    text =
                                        pluralStringResource(
                                            R.plurals.capability_active_count,
                                            activeCount,
                                            activeCount,
                                        ),
                                    style = DuaGenAITextStyles.meta,
                                    color = palette.primaryInk,
                                    modifier = Modifier.padding(horizontal = spacing.sm, vertical = spacing.xxs),
                                )
                            }
                        }
                    }
                    Text(
                        text = stringResource(R.string.capability_engine_body),
                        style = DuaGenAITextStyles.snippet,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Search Bar
            DuaSearchField(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = stringResource(R.string.skills_search_hint),
                modifier = Modifier.fillMaxWidth().padding(horizontal = spacing.gutter),
                inputTestTag = "skills_search",
            )

            // Category Filter Chips
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = spacing.gutter),
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                categories.forEachIndexed { index, label ->
                    DuaChip(
                        selected = selectedCategoryIndex == index,
                        onClick = { selectedCategory = index },
                        label = label,
                    )
                }
            }

            // Section 1: Personas (Server Skills)
            if (selectedCategoryIndex == 0 || selectedCategoryIndex == 1) {
                val matchingSkills =
                    skills.filter {
                        query.isEmpty() || it.title.lowercase().contains(query) ||
                            it.summary.lowercase().contains(query)
                    }

                if (load != ListLoad.Loaded) {
                    SectionLabel(stringResource(R.string.skills_personas_section))
                    ListLoadStatus(
                        load = load,
                        loadingText = stringResource(R.string.skills_loading),
                        retryContentDescription = stringResource(R.string.skills_retry_cd),
                        onRetry = onRetry,
                        onSignIn = onSignIn,
                        tag = "skills",
                    )
                } else if (matchingSkills.isNotEmpty()) {
                    SectionLabel(stringResource(R.string.skills_personas_section))
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = spacing.gutter),
                        verticalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        for (skill in matchingSkills) {
                            val on = skill.id in enabledIds
                            val personaCd = stringResource(R.string.skills_persona_cd, skill.title)
                            Surface(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .toggleable(
                                            value = on,
                                            role = Role.Switch,
                                            onValueChange = { onToggle(skill.id) },
                                        ).semantics { contentDescription = personaCd },
                                shape = TeamilyShapes.md,
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, if (on) palette.accentText else palette.border),
                            ) {
                                Row(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .sizeIn(minHeight = 48.dp)
                                            .padding(horizontal = spacing.md, vertical = spacing.sm),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(spacing.md),
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color =
                                            if (on) palette.primarySoft else MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                DuaIcons.Bot,
                                                contentDescription = null,
                                                tint =
                                                    if (on) {
                                                        palette.primaryInk
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    },
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    }
                                    Column(Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                                        ) {
                                            Text(
                                                text = skill.title,
                                                style = DuaGenAITextStyles.rowTitle,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            if (on) {
                                                Surface(
                                                    shape = TeamilyShapes.xs,
                                                    color = palette.primarySoft,
                                                ) {
                                                    Text(
                                                        text = stringResource(R.string.capability_active),
                                                        style = DuaGenAITextStyles.meta,
                                                        color = palette.primaryInk,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = skill.summary,
                                            style = DuaGenAITextStyles.snippet,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    DuaSwitch(checked = on, onCheckedChange = null)
                                }
                            }
                        }
                    }
                } else if (selectedCategoryIndex == 1 || skills.isEmpty()) {
                    SectionLabel(stringResource(R.string.skills_personas_section))
                    Text(
                        text =
                            stringResource(
                                if (skills.isEmpty()) R.string.agent_skills_empty_title else R.string.search_empty,
                            ),
                        style = DuaGenAITextStyles.snippet,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = spacing.gutter),
                    )
                }
            }

            // Section 2: Built-in ADK Tools
            if (selectedCategoryIndex == 0 || selectedCategoryIndex == 2) {
                val resolvedTools =
                    DEFAULT_ADK_TOOLS.map { tool ->
                        Triple(tool, stringResource(tool.nameRes), stringResource(tool.descriptionRes))
                    }
                val matchingTools =
                    resolvedTools.filter { (_, name, description) ->
                        query.isEmpty() || name.lowercase().contains(query) || description.lowercase().contains(query)
                    }

                if (matchingTools.isNotEmpty()) {
                    SectionLabel(stringResource(R.string.skills_native_tools_section))
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = spacing.gutter),
                        verticalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        for ((_, name, description) in matchingTools) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = TeamilyShapes.md,
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, palette.border),
                            ) {
                                Row(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .sizeIn(minHeight = 48.dp)
                                            .padding(horizontal = spacing.md, vertical = spacing.sm),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(spacing.md),
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                DuaIcons.Code2,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    }
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            text = name,
                                            style = DuaGenAITextStyles.rowTitle,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = description,
                                            style = DuaGenAITextStyles.snippet,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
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

@Composable
private fun Note(text: String) {
    val spacing = LocalDuaGenAISpacing.current
    Text(
        text = text,
        style = DuaGenAITextStyles.snippet,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = spacing.gutter, vertical = spacing.sm),
    )
}

@Composable
private fun SectionLabel(text: String) {
    val spacing = LocalDuaGenAISpacing.current
    Text(
        text = text.uppercase(),
        style = DuaGenAITextStyles.eyebrow,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier =
            Modifier.padding(
                start = spacing.gutter,
                end = spacing.gutter,
                top = spacing.md,
                bottom = spacing.xs,
            ),
    )
}

@Preview(name = "Runtimes — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun RuntimesLight() = DuaGenAITheme(darkTheme = false) { RuntimesScreen(onBack = {}) }

@Preview(name = "Runtimes — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun RuntimesDark() = DuaGenAITheme(darkTheme = true) { RuntimesScreen(onBack = {}) }

@Preview(name = "Skill config — light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun SkillConfigLight() =
    DuaGenAITheme(darkTheme = false) {
        SkillConfigScreen(enabledIds = emptySet(), onToggle = {}, onBack = {})
    }

@Preview(name = "Skill config — dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun SkillConfigDark() =
    DuaGenAITheme(darkTheme = true) {
        SkillConfigScreen(enabledIds = emptySet(), onToggle = {}, onBack = {})
    }
