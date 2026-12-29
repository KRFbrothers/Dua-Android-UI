package ai.duagenai.design.feature.memory.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.data.MemoryPageRules
import ai.duagenai.design.core.data.NEXT_ACTIONS_MEMORY_ID
import ai.duagenai.design.core.data.PROFILE_MEMORY_ID
import ai.duagenai.design.core.data.cleanMemoryTopic
import ai.duagenai.design.core.data.parseMemoryTags
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.MaxContentWidth
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.frostedChromeShadow
import ai.duagenai.design.core.designsystem.frostedGlass
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.model.MemoryItem
import ai.duagenai.design.core.model.MemoryVersion
import ai.duagenai.design.core.ui.DuaAlertDialog
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.DuaCard
import ai.duagenai.design.core.ui.DuaDivider
import ai.duagenai.design.core.ui.DuaIconButton
import ai.duagenai.design.core.ui.DuaIcons
import ai.duagenai.design.core.ui.DuaTextButton
import ai.duagenai.design.core.ui.DuaTextField
import ai.duagenai.design.core.ui.minTouchTarget
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** What Save on the memory page sends: the whole body, the parsed tags and the cleaned topic. */
data class MemoryPageEdit(
    val body: String,
    val tags: List<String>,
    val topic: String,
)

/**
 * What Save on the memory page would send, or null while Save must stay off: the tags must parse
 * ([parseMemoryTags]), the body must fit [MemoryPageRules.BODY_MAX], and something must differ from
 * [item]. The topic is cleaned the way the server cleans it, so spacing alone is not a change.
 */
internal fun memoryPageEdit(
    item: MemoryItem,
    body: String,
    tagsText: String,
    topic: String,
): MemoryPageEdit? {
    val tags = parseMemoryTags(tagsText) ?: return null
    if (body.length > MemoryPageRules.BODY_MAX) return null
    val cleanTopic = cleanMemoryTopic(topic)
    val edit = MemoryPageEdit(body = body, tags = tags, topic = cleanTopic)
    val unchanged = body == item.body && tags == item.tags && cleanTopic == item.topic
    return if (unchanged) null else edit
}

/** The page's edit history as the screen shows it: whether it is open, loading, its versions, and a restore in flight. */
data class MemoryPageHistory(
    val open: Boolean = false,
    val loading: Boolean = false,
    val versions: List<MemoryVersion> = emptyList(),
    val restoring: Boolean = false,
)

/** A version's save time for the history list, in the device's short date and time format; "" when unknown. */
internal fun memoryVersionTime(editedAtMs: Long): String =
    if (editedAtMs <= 0) {
        ""
    } else {
        java.text.DateFormat
            .getDateTimeInstance(java.text.DateFormat.SHORT, java.text.DateFormat.SHORT)
            .format(java.util.Date(editedAtMs))
    }

/**
 * One memory as a page: its topic, tags and a markdown body the owner writes. It replaces the
 * Memory list in the same window (not a dialog), and Back or the top bar arrow closes it without
 * saving. Save stays off until there is a valid change ([memoryPageEdit]); while a save runs it is
 * off too, and a failure keeps everything typed on screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemoryPageScreen(
    memory: MemoryItem,
    saving: Boolean,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onSave: (MemoryPageEdit) -> Unit,
    modifier: Modifier = Modifier,
    history: MemoryPageHistory = MemoryPageHistory(),
    onOpenHistory: () -> Unit = {},
    onCloseHistory: () -> Unit = {},
    onRestore: (MemoryVersion) -> Unit = {},
    onExport: (() -> Unit)? = null,
    onSaveMarkdown: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
) {
    val spacing = LocalDuaGenAISpacing.current
    val readOnly =
        memory.id == PROFILE_MEMORY_ID ||
            memory.id == NEXT_ACTIONS_MEMORY_ID ||
            memory.category == "profile" ||
            memory.category == "next_actions"
    var topic by rememberSaveable(memory.id) { mutableStateOf(memory.topic) }
    var tagsText by rememberSaveable(memory.id) { mutableStateOf(memory.tags.joinToString(", ")) }
    var body by rememberSaveable(memory.id) { mutableStateOf(memory.body) }
    var confirmDelete by rememberSaveable(memory.id) { mutableStateOf(false) }
    val parsedTags = parseMemoryTags(tagsText)
    val edit = if (readOnly) null else memoryPageEdit(memory, body, tagsText, topic)

    // Back from the history returns to the editor, with everything typed still there.
    BackHandler(onBack = if (history.open) onCloseHistory else onBack)

    Scaffold(
        modifier = modifier.testTag("memory_page"),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column(Modifier.statusBarsPadding()) {
                MemoryDetailHeader(
                    title = memory.title,
                    onBack = if (history.open) onCloseHistory else onBack,
                    backContentDescription =
                        stringResource(
                            if (history.open) R.string.memory_history_back_cd else R.string.memory_page_back_cd,
                        ),
                ) {
                    if (!history.open) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (onSaveMarkdown != null) {
                                DuaIconButton(
                                    onClick = onSaveMarkdown,
                                    contentDescription = stringResource(R.string.memory_export_md_action),
                                    modifier = Modifier.testTag("memory_page_export_md"),
                                ) {
                                    Icon(DuaIcons.Download, contentDescription = null)
                                }
                            }
                            if (onExport != null) {
                                DuaIconButton(
                                    onClick = onExport,
                                    contentDescription = stringResource(R.string.memory_export_action),
                                ) {
                                    Icon(DuaIcons.Share2, contentDescription = null)
                                }
                            }
                            if (onDelete != null && !readOnly) {
                                DuaIconButton(
                                    onClick = { confirmDelete = true },
                                    contentDescription = stringResource(R.string.action_delete),
                                ) {
                                    Icon(DuaIcons.Trash2, contentDescription = null)
                                }
                            }
                            if (!readOnly) {
                                DuaTextButton(
                                    onClick = { edit?.let(onSave) },
                                    enabled = edit != null && !saving,
                                    modifier =
                                        Modifier
                                            .minTouchTarget()
                                            .testTag("memory_page_save"),
                                ) {
                                    Text(stringResource(R.string.memory_page_save), style = DuaGenAITextStyles.button)
                                }
                            }
                        }
                    }
                }
                DuaDivider()
                if (!history.open) MemoryUpdatedSubbar(memory, onOpenHistory)
            }
        },
    ) { inner ->
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(inner),
            contentAlignment = Alignment.TopCenter,
        ) {
            if (history.open) {
                MemoryHistoryPane(history = history, onRestore = onRestore)
                return@Box
            }
            Column(
                modifier =
                    Modifier
                        .widthIn(max = MaxContentWidth)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .imePadding()
                        .padding(horizontal = spacing.gutter, vertical = spacing.sm),
                verticalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                // The summary in a muted 22dp card with a hairline.
                if (memory.summary.isNotBlank()) {
                    Surface(
                        shape = TeamilyShapes.card,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(LocalDuaGenAISizes.current.strokeThin, teamilyPalette().border),
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .testTag("memory_page_summary"),
                    ) {
                        Row(
                            modifier = Modifier.padding(spacing.lg),
                            horizontalArrangement = Arrangement.spacedBy(spacing.md),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier =
                                    Modifier
                                        .size(36.dp)
                                        .clip(TeamilyShapes.md)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    DuaIcons.Brain,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                            Text(
                                text = memory.summary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
                if (readOnly) {
                    Text(
                        text = stringResource(R.string.memory_readonly_note),
                        style = DuaGenAITextStyles.eyebrow,
                        color = teamilyPalette().accentText,
                        modifier = Modifier.padding(horizontal = spacing.xs),
                    )
                }
                // Dua-Duet `MyProfileDetailScreen`: a page Dua writes is read, not edited.
                if (readOnly) {
                    MemoryReadOnlyBody(memory)
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(spacing.md),
                    ) {
                        DuaTextField(
                            value = topic,
                            onValueChange = { if (!readOnly) topic = it.take(MemoryPageRules.TOPIC_MAX) },
                            enabled = !readOnly,
                            singleLine = true,
                            label = { Text(stringResource(R.string.memory_page_topic_label)) },
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .testTag("memory_page_topic"),
                        )
                        DuaTextField(
                            value = tagsText,
                            onValueChange = {
                                if (!readOnly) {
                                    tagsText =
                                        it.take(MemoryPageRules.TAGS_MAX * (MemoryPageRules.TAG_MAX + 2))
                                }
                            },
                            enabled = !readOnly,
                            singleLine = true,
                            isError = parsedTags == null,
                            label = { Text(stringResource(R.string.memory_page_tags_label)) },
                            supportingText = {
                                if (parsedTags == null) Text(stringResource(R.string.memory_page_tags_error))
                            },
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .testTag("memory_page_tags"),
                        )
                        if (!parsedTags.isNullOrEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                                verticalArrangement = Arrangement.spacedBy(spacing.xs),
                            ) {
                                parsedTags.forEach { tag ->
                                    Text(
                                        text = tag,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier =
                                            Modifier
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primaryContainer)
                                                .padding(horizontal = 8.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        }
                        DuaTextField(
                            value = body,
                            onValueChange = { if (!readOnly) body = it.take(MemoryPageRules.BODY_MAX) },
                            enabled = !readOnly,
                            minLines = 10,
                            label = { Text(stringResource(R.string.memory_page_body_label)) },
                            supportingText = {
                                Text(
                                    stringResource(
                                        R.string.memory_page_body_count,
                                        body.length,
                                        MemoryPageRules.BODY_MAX,
                                    ),
                                )
                            },
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .testTag("memory_page_body"),
                        )
                    }
                }
            }
        }
    }
    if (confirmDelete && onDelete != null) {
        DuaAlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.memory_delete_title)) },
            text = { Text(stringResource(R.string.memory_delete_body, memory.title)) },
            confirmButton = {
                DuaButton(
                    variant = DuaButtonVariant.Destructive,
                    onClick = {
                        confirmDelete = false
                        onDelete()
                    },
                ) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = {
                DuaButton(variant = DuaButtonVariant.Outline, onClick = { confirmDelete = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

/**
 * The page header: a 48dp Back circle, the page title beside it and the page's actions
 * on the right.
 */
@Composable
private fun MemoryDetailHeader(
    title: String,
    onBack: () -> Unit,
    backContentDescription: String,
    actions: @Composable () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.s12, vertical = spacing.smd),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            onClick = onBack,
            shape = CircleShape,
            color = Color.Transparent,
            modifier =
                Modifier
                    .size(sizes.touchTarget)
                    .frostedChromeShadow(CircleShape)
                    .frostedGlass(CircleShape)
                    .testTag("memory_back_button")
                    .semantics { contentDescription = backContentDescription },
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    DuaIcons.ArrowLeft,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        Text(
            text = title,
            style = DuaGenAITextStyles.innerTitle,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier =
                Modifier
                    .weight(1f)
                    .padding(horizontal = spacing.smd)
                    .testTag("memory_page_title")
                    .semantics { heading() },
        )
        actions()
    }
}

/** One part of a page Dua writes: its `## ` heading (null before the first one) and its text. */
internal data class MemoryPageSection(
    val heading: String?,
    val text: String,
)

/**
 * Splits a page body at its `## ` headings, as Dua-Duet `MyProfileDetailScreen` shows one
 * titled block per entry. Markdown bullets ("- ", "* ") read as "• "; empty parts are dropped.
 */
internal fun memoryPageSections(body: String): List<MemoryPageSection> {
    val sections = mutableListOf<MemoryPageSection>()
    var heading: String? = null
    val lines = mutableListOf<String>()

    fun flush() {
        val text = lines.joinToString("\n").trim()
        if (heading != null || text.isNotEmpty()) sections += MemoryPageSection(heading, text)
        lines.clear()
    }
    for (raw in body.lines()) {
        val line = raw.trimEnd()
        if (line.startsWith("## ") || line.startsWith("# ")) {
            flush()
            heading = line.trimStart('#').trim()
        } else {
            val trimmed = line.trimStart()
            lines +=
                when {
                    !trimmed.startsWith("- ") && !trimmed.startsWith("* ") -> line

                    // A next action's tick box, as Next Actions saves it.
                    trimmed.startsWith("[x] ", startIndex = 2, ignoreCase = true) -> "✓ " + trimmed.drop(6)

                    trimmed.startsWith("[ ] ", startIndex = 2) -> "• " + trimmed.drop(6)

                    else -> "• " + trimmed.drop(2)
                }
        }
    }
    flush()
    return sections
}

/**
 * Dua-Duet `MyProfileDetailScreen` body for My Profile and Next Actions: the page title large,
 * then each part as a heading over a muted block with a bar on its left. An empty page shows
 * Duet's `MemoryDetailEmptyCard`.
 */
@Composable
private fun MemoryReadOnlyBody(memory: MemoryItem) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val scheme = MaterialTheme.colorScheme
    val sections = memoryPageSections(memory.body)
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag("memory_page_readonly"),
        verticalArrangement = Arrangement.spacedBy(spacing.lg),
    ) {
        Text(
            text = memory.title,
            style = DuaGenAITextStyles.screenTitle,
            color = scheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        if (sections.isEmpty()) {
            Surface(
                shape = TeamilyShapes.lg,
                color = scheme.surfaceVariant,
                border = BorderStroke(sizes.strokeThin, teamilyPalette().border),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .testTag("memory_page_empty"),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = spacing.s20, vertical = spacing.xxl),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(spacing.smd),
                ) {
                    Icon(
                        DuaIcons.Brain,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(sizes.iconXl),
                    )
                    Text(
                        text = stringResource(R.string.memory_page_empty_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = scheme.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = stringResource(R.string.memory_page_empty_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
        val blockShape = MaterialTheme.shapes.large.copy(topStart = CornerSize(0), bottomStart = CornerSize(0))
        sections.forEachIndexed { index, section ->
            Column(
                modifier = Modifier.testTag("memory_page_section_$index"),
                verticalArrangement = Arrangement.spacedBy(spacing.smd),
            ) {
                if (section.heading != null) {
                    Text(
                        text = section.heading,
                        style = MaterialTheme.typography.titleLarge,
                        color = scheme.onSurface,
                        modifier = Modifier.semantics { heading() },
                    )
                }
                if (section.text.isNotEmpty()) {
                    Surface(
                        shape = blockShape,
                        color = scheme.surfaceVariant.copy(alpha = 0.75f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
                            Box(
                                modifier =
                                    Modifier
                                        .width(spacing.xs - spacing.xxs / 2)
                                        .fillMaxHeight()
                                        .background(scheme.onSurfaceVariant.copy(alpha = 0.45f)),
                            )
                            Text(
                                text = section.text,
                                style = MaterialTheme.typography.bodyLarge,
                                color = scheme.onSurface,
                                modifier = Modifier.padding(spacing.s14),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Dua-Duet `UpdatedTimestampSubbar`: "Updated 5 min ago" on a muted strip under the header. */
@Composable
private fun MemoryUpdatedSubbar(
    memory: MemoryItem,
    onOpenHistory: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val at = memory.updatedAtMs.takeIf { it > 0 } ?: memory.createdAtMs.takeIf { it > 0 }
    val label =
        if (at != null) {
            stringResource(
                R.string.memory_page_updated,
                android.text.format.DateUtils
                    .getRelativeTimeSpanString(
                        at,
                        System.currentTimeMillis(),
                        android.text.format.DateUtils.MINUTE_IN_MILLIS,
                    ).toString(),
            )
        } else {
            stringResource(R.string.memory_page_updated_recently)
        }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                .padding(start = spacing.lg, end = spacing.xs)
                .testTag("memory_page_updated"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        DuaTextButton(
            onClick = onOpenHistory,
            modifier =
                Modifier
                    .minTouchTarget()
                    .testTag("memory_page_history"),
        ) {
            Text(
                stringResource(R.string.memory_page_history),
                style = DuaGenAITextStyles.sectionLabel,
                color = teamilyPalette().accentText,
            )
        }
    }
    DuaDivider()
}

/** The page's earlier versions, newest first, each with Restore. Shown in place of the editor. */
@Composable
private fun MemoryHistoryPane(
    history: MemoryPageHistory,
    onRestore: (MemoryVersion) -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    Column(
        modifier =
            Modifier
                .widthIn(max = MaxContentWidth)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.gutter, vertical = spacing.sm)
                .testTag("memory_history"),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        Text(
            text = stringResource(R.string.memory_history_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        when {
            history.loading -> {
                Text(
                    text = stringResource(R.string.memory_history_loading),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            history.versions.isEmpty() -> {
                Text(
                    text = stringResource(R.string.memory_history_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            else -> {
                history.versions.forEach { version ->
                    val time = memoryVersionTime(version.editedAtMs)
                    DuaCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(spacing.lg),
                            verticalArrangement = Arrangement.spacedBy(spacing.xs),
                        ) {
                            if (time.isNotEmpty()) {
                                Text(
                                    text = stringResource(R.string.memory_history_saved_at, time),
                                    style = DuaGenAITextStyles.eyebrow,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = version.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val meta = listOf(version.topic).filter { it.isNotBlank() } + version.tags
                            if (meta.isNotEmpty()) {
                                Text(
                                    text = meta.joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = version.body.ifBlank { stringResource(R.string.memory_history_empty_body) },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val restoreCd =
                                stringResource(
                                    R.string.memory_history_restore_cd,
                                    time.ifEmpty { version.id.toString() },
                                )
                            DuaButton(
                                variant = DuaButtonVariant.Outline,
                                onClick = { onRestore(version) },
                                enabled = !history.restoring,
                                modifier =
                                    Modifier
                                        .minTouchTarget()
                                        .testTag("memory_history_restore_${version.id}")
                                        .semantics { contentDescription = restoreCd },
                            ) {
                                Text(stringResource(R.string.memory_history_restore), style = DuaGenAITextStyles.button)
                            }
                        }
                    }
                }
            }
        }
    }
}
