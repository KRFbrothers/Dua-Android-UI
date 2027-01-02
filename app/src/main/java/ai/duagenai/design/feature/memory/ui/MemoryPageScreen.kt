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
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.model.MemoryItem
import ai.duagenai.design.core.model.MemoryVersion
import ai.duagenai.design.core.ui.DuaAlertDialog
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.DuaCard
import ai.duagenai.design.core.ui.DuaDivider
import ai.duagenai.design.core.ui.DuaEmptyState
import ai.duagenai.design.core.ui.DuaIconButton
import ai.duagenai.design.core.ui.DuaIcons
import ai.duagenai.design.core.ui.DuaLoadingIndicator
import ai.duagenai.design.core.ui.DuaSubScreenTopBar
import ai.duagenai.design.core.ui.DuaTextField
import ai.duagenai.design.core.ui.minTouchTarget
import ai.duagenai.design.core.ui.rememberDuaHaptics
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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

/**
 * True when the user has unsaved edits on the memory page, including unparseable tag input that
 * cannot be saved yet.
 */
internal fun hasMemoryPageUnsavedChanges(
    item: MemoryItem,
    body: String,
    tagsText: String,
    topic: String,
): Boolean {
    if (body != item.body) return true
    if (cleanMemoryTopic(topic) != item.topic) return true
    val initialTagsText = item.tags.joinToString(", ")
    if (tagsText == initialTagsText) return false
    val parsedTags = parseMemoryTags(tagsText)
    return parsedTags == null || parsedTags != item.tags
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

/** What of the page is open for a change: nothing, its topic or its tags. */
private enum class PageField { None, Topic, Tags }

/**
 * One memory as a page (owner decision 1 Jan 2027): when it changed and where it came from, its name
 * and summary, its topic and tags as pills, then the text the owner writes. It replaces the Memory
 * list in the same window, and Back closes it without saving. Save stays off until there is a valid
 * change ([memoryPageEdit]) and while a save runs; a failure keeps everything typed on screen.
 *
 * A page Dua writes (My Profile, Next Actions) is read, not edited: Update asks Dua to write it again.
 */
@Composable
fun MemoryPageScreen(
    memory: MemoryItem,
    saving: Boolean,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onSave: (MemoryPageEdit) -> Unit,
    modifier: Modifier = Modifier,
    history: MemoryPageHistory = MemoryPageHistory(),
    onCloseHistory: () -> Unit = {},
    onRestore: (MemoryVersion) -> Unit = {},
    /** Opens the page's actions; null hides the 3-dot button. */
    onOpenMenu: (() -> Unit)? = null,
    /** Asks Dua to write its pages again; only a page Dua writes shows it. */
    onUpdate: (() -> Unit)? = null,
    updating: Boolean = false,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val haptics = rememberDuaHaptics()
    val readOnly =
        memory.id == PROFILE_MEMORY_ID ||
            memory.id == NEXT_ACTIONS_MEMORY_ID ||
            memory.category == "profile" ||
            memory.category == "next_actions"
    var topic by rememberSaveable(memory.id) { mutableStateOf(memory.topic) }
    var tagsText by rememberSaveable(memory.id) { mutableStateOf(memory.tags.joinToString(", ")) }
    var body by rememberSaveable(memory.id) { mutableStateOf(memory.body) }
    var showDiscardDialog by rememberSaveable(memory.id) { mutableStateOf(false) }
    val edit = if (readOnly) null else memoryPageEdit(memory, body, tagsText, topic)
    val dirty = !readOnly && hasMemoryPageUnsavedChanges(memory, body, tagsText, topic)
    val requestBack: () -> Unit = {
        when {
            history.open -> onCloseHistory()
            dirty -> showDiscardDialog = true
            else -> onBack()
        }
    }

    // Back from the history returns to the page, with everything typed still there;
    // Back from a dirty editor asks before discarding unsaved edits.
    BackHandler(onBack = requestBack)

    Scaffold(
        modifier = modifier.testTag("memory_page"),
        containerColor = teamilyPalette().memoryCanvas,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            DuaSubScreenTopBar(
                title =
                    when {
                        history.open -> stringResource(R.string.memory_history_title)
                        memory.id == PROFILE_MEMORY_ID -> stringResource(R.string.memory_card_profile)
                        readOnly -> memory.title
                        else -> stringResource(R.string.artifacts_pane_memory)
                    },
                onBack = requestBack,
                backTestTag = "memory_back_button",
                backContentDescription =
                    stringResource(
                        if (history.open) R.string.memory_history_back_cd else R.string.memory_page_back_cd,
                    ),
                action = {
                    if (!history.open) {
                        Row(
                            modifier = Modifier.align(Alignment.CenterEnd),
                            horizontalArrangement = Arrangement.spacedBy(spacing.smd),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (!readOnly) {
                                DuaButton(
                                    onClick = {
                                        edit?.let {
                                            haptics.confirm()
                                            onSave(it)
                                        }
                                    },
                                    enabled = edit != null && !saving,
                                    modifier = Modifier.minTouchTarget().testTag("memory_page_save"),
                                ) {
                                    Text(stringResource(R.string.memory_page_save))
                                }
                            } else if (onUpdate != null) {
                                MemoryUpdateButton(
                                    updating = updating,
                                    onClick = {
                                        haptics.confirm()
                                        onUpdate()
                                    },
                                )
                            }
                            if (onOpenMenu != null) {
                                DuaIconButton(
                                    onClick = onOpenMenu,
                                    contentDescription = stringResource(R.string.artifacts_more_cd),
                                    modifier = Modifier.testTag("memory_page_menu"),
                                ) {
                                    Icon(
                                        DuaIcons.MoreHorizontal,
                                        contentDescription = null,
                                        modifier = Modifier.size(sizes.iconBase),
                                    )
                                }
                            }
                        }
                    }
                },
            )
        },
    ) { inner ->
        Box(
            modifier = Modifier.fillMaxSize().padding(inner),
            contentAlignment = Alignment.TopCenter,
        ) {
            if (history.open) {
                MemoryHistoryPane(
                    history = history,
                    onRestore = { version ->
                        haptics.confirm()
                        onRestore(version)
                    },
                )
                return@Box
            }
            Column(
                modifier =
                    Modifier
                        .widthIn(max = MaxContentWidth)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .imePadding()
                        .padding(horizontal = spacing.gutter, vertical = spacing.smd),
            ) {
                Text(
                    text = memoryPageDateLine(memory, writtenByDua = readOnly),
                    style = DuaGenAITextStyles.snippet,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("memory_page_updated"),
                )
                if (readOnly) {
                    MemoryReadOnlyBody(memory)
                } else {
                    MemoryPageEditor(
                        memory = memory,
                        topic = topic,
                        onTopicChange = { topic = it.take(MemoryPageRules.TOPIC_MAX) },
                        tagsText = tagsText,
                        onTagsChange = {
                            tagsText = it.take(MemoryPageRules.TAGS_MAX * (MemoryPageRules.TAG_MAX + 2))
                        },
                        body = body,
                        onBodyChange = { body = it.take(MemoryPageRules.BODY_MAX) },
                    )
                }
            }
        }
    }

    if (showDiscardDialog) {
        DuaAlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text(stringResource(R.string.memory_discard_title)) },
            text = { Text(stringResource(R.string.memory_discard_body)) },
            confirmButton = {
                DuaButton(
                    variant = DuaButtonVariant.Destructive,
                    onClick = {
                        haptics.reject()
                        showDiscardDialog = false
                        onBack()
                    },
                    modifier = Modifier.testTag("memory_discard_confirm"),
                ) {
                    Text(stringResource(R.string.memory_discard_confirm))
                }
            },
            dismissButton = {
                DuaButton(
                    variant = DuaButtonVariant.Outline,
                    onClick = { showDiscardDialog = false },
                    modifier = Modifier.testTag("memory_discard_keep_editing"),
                ) {
                    Text(stringResource(R.string.memory_discard_keep_editing))
                }
            },
        )
    }
}

/** "Updated 29 Dec · learned from a chat", or "… · written by Dua" on a page Dua writes. */
@Composable
private fun memoryPageDateLine(
    memory: MemoryItem,
    writtenByDua: Boolean,
): String {
    val at = memoryChangedAt(memory)
    val updated =
        when {
            at == null -> {
                stringResource(R.string.memory_page_updated_recently)
            }

            memoryIsToday(at) -> {
                stringResource(R.string.memory_page_updated_today, memoryTimeOf(at))
            }

            else -> {
                stringResource(R.string.memory_page_updated, memoryTimeOf(at))
            }
        }
    val source =
        when {
            writtenByDua -> stringResource(R.string.memory_page_by_dua)
            memory.sourceType == "chat" -> stringResource(R.string.memory_page_from_chat)
            memory.sourceType == "task" -> stringResource(R.string.memory_page_from_task)
            else -> null
        }
    return listOfNotNull(updated, source).joinToString(stringResource(R.string.meta_separator))
}

@Composable
private fun MemoryUpdateButton(
    updating: Boolean,
    onClick: () -> Unit,
) {
    val cd = stringResource(R.string.memory_reorganize_cd)
    DuaButton(
        variant = DuaButtonVariant.Tonal,
        onClick = onClick,
        enabled = !updating,
        modifier =
            Modifier
                .minTouchTarget()
                .testTag("memory_reorganize")
                .semantics { contentDescription = cd },
    ) {
        if (updating) {
            DuaLoadingIndicator(
                contentDescription = stringResource(R.string.memory_updating_cd),
                modifier = Modifier.size(LocalDuaGenAISizes.current.iconBase),
            )
        } else {
            Text(stringResource(R.string.memory_reorganize))
        }
    }
}

/** The name, the summary, the topic and tag pills, and the text. A tap on a pill opens its field. */
@Composable
private fun MemoryPageEditor(
    memory: MemoryItem,
    topic: String,
    onTopicChange: (String) -> Unit,
    tagsText: String,
    onTagsChange: (String) -> Unit,
    body: String,
    onBodyChange: (String) -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    val parsedTags = parseMemoryTags(tagsText)
    var open by rememberSaveable(memory.id) { mutableStateOf(PageField.None) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(open) { if (open != PageField.None) focus.requestFocus() }
    Text(
        text = memory.displayTitle,
        style = DuaGenAITextStyles.heroHeading.copy(fontWeight = FontWeight.SemiBold),
        color = scheme.onSurface,
        modifier =
            Modifier
                .padding(top = spacing.md)
                .testTag("memory_page_title")
                .semantics { heading() },
    )
    memory.summaryUnderName?.let { summary ->
        Text(
            text = summary,
            style = DuaGenAITextStyles.chatRowTitle,
            color = scheme.onSurfaceVariant,
            modifier = Modifier.padding(top = spacing.sm).testTag("memory_page_summary"),
        )
    }
    if (open == PageField.Topic) {
        DuaTextField(
            value = topic,
            onValueChange = onTopicChange,
            singleLine = true,
            label = { Text(stringResource(R.string.memory_page_topic_label)) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { open = PageField.None }),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(top = spacing.md)
                    .focusRequester(focus)
                    .testTag("memory_page_topic"),
        )
    } else {
        Row(
            modifier = Modifier.padding(top = spacing.md),
            horizontalArrangement = Arrangement.spacedBy(spacing.smd),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.memory_page_topic_label),
                style = DuaGenAITextStyles.supportingText,
                color = scheme.onSurfaceVariant,
            )
            MemoryPill(
                text = topic.ifBlank { stringResource(R.string.memory_page_add_topic) },
                add = topic.isBlank(),
                onClick = { open = PageField.Topic },
                modifier = Modifier.testTag("memory_page_topic_pill"),
            )
        }
    }
    // A tag that cannot be saved keeps the field open, because its error is under it.
    if (open == PageField.Tags || parsedTags == null) {
        DuaTextField(
            value = tagsText,
            onValueChange = onTagsChange,
            singleLine = true,
            isError = parsedTags == null,
            label = { Text(stringResource(R.string.memory_page_tags_label)) },
            supportingText = {
                if (parsedTags == null) Text(stringResource(R.string.memory_page_tags_error))
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { open = PageField.None }),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(top = spacing.sm)
                    .focusRequester(focus)
                    .testTag("memory_page_tags"),
        )
    } else {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.smd)) {
            parsedTags.forEach { tag ->
                MemoryPill("#$tag", onClick = { open = PageField.Tags })
            }
            MemoryPill(
                text = stringResource(R.string.memory_page_add_tag),
                add = true,
                onClick = { open = PageField.Tags },
                modifier = Modifier.testTag("memory_page_add_tag"),
            )
        }
    }
    DuaDivider(Modifier.padding(top = spacing.md, bottom = spacing.lg))
    val bodyCd = stringResource(R.string.memory_page_body_label)
    BasicTextField(
        value = body,
        onValueChange = onBodyChange,
        textStyle = DuaGenAITextStyles.chatReply.copy(color = scheme.onSurface),
        cursorBrush = SolidColor(scheme.primary),
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = MemoryBodyMinHeight)
                .testTag("memory_page_body")
                .semantics { contentDescription = bodyCd },
        decorationBox = { field ->
            Box {
                if (body.isEmpty()) {
                    Text(
                        text = stringResource(R.string.memory_page_body_hint),
                        style = DuaGenAITextStyles.chatReply,
                        color = scheme.onSurfaceVariant,
                    )
                }
                field()
            }
        },
    )
    // The count shows only once the limit is near.
    if (body.length > MemoryPageRules.BODY_MAX * 9 / 10) {
        Text(
            text = stringResource(R.string.memory_page_body_count, body.length, MemoryPageRules.BODY_MAX),
            style = DuaGenAITextStyles.snippet,
            color = scheme.onSurfaceVariant,
        )
    }
}

/** The text's tap area, so a tap under a short text still opens the keyboard. */
private val MemoryBodyMinHeight = 240.dp

/** A topic or a tag: accent-soft, or a dashed edge for one that is still to be added. */
@Composable
private fun MemoryPill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    add: Boolean = false,
) {
    val spacing = LocalDuaGenAISpacing.current
    val sizes = LocalDuaGenAISizes.current
    val palette = teamilyPalette()
    val edge = palette.borderStrong
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .heightIn(min = sizes.touchTarget)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onClick),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier =
                Modifier
                    .heightIn(min = sizes.segmentPill)
                    .clip(CircleShape)
                    .then(
                        if (add) {
                            Modifier.drawBehind {
                                val stroke = sizes.strokeThin.toPx()
                                drawRoundRect(
                                    color = edge,
                                    topLeft = Offset(stroke / 2, stroke / 2),
                                    size = Size(size.width - stroke, size.height - stroke),
                                    cornerRadius = CornerRadius(size.height / 2),
                                    style =
                                        Stroke(
                                            width = stroke,
                                            pathEffect =
                                                PathEffect.dashPathEffect(
                                                    floatArrayOf(4.dp.toPx(), 3.dp.toPx()),
                                                ),
                                        ),
                                )
                            }
                        } else {
                            Modifier.background(palette.accentSoft)
                        },
                    ).padding(horizontal = spacing.lg, vertical = spacing.xs),
        ) {
            Text(
                text = text,
                style = DuaGenAITextStyles.supportingText,
                color = if (add) MaterialTheme.colorScheme.onSurfaceVariant else palette.accentText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** One part of a page Dua writes: its `## ` heading (null before the first one) and its text. */
internal data class MemoryPageSection(
    val heading: String?,
    val text: String,
)

/**
 * Splits a page body at its `## ` headings, one part per heading. Markdown bullets ("- ", "* ") read as "• "; empty parts are dropped.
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
 * My Profile and Next Actions as Dua wrote them: each `## ` part is a heading with its points under
 * it, then how to change what the page says.
 */
@Composable
private fun MemoryReadOnlyBody(memory: MemoryItem) {
    val spacing = LocalDuaGenAISpacing.current
    val scheme = MaterialTheme.colorScheme
    // A page with a summary and no text yet still says something.
    val sections = memoryPageSections(memory.body.ifBlank { memory.summary })
    if (sections.isEmpty()) {
        DuaEmptyState(
            title = stringResource(R.string.memory_page_empty_title),
            body = stringResource(R.string.memory_page_empty_body),
            modifier = Modifier.testTag("memory_page_empty"),
        )
        return
    }
    Column(modifier = Modifier.fillMaxWidth().testTag("memory_page_readonly")) {
        sections.forEachIndexed { index, section ->
            Column(
                modifier = Modifier.padding(top = spacing.lg).testTag("memory_page_section_$index"),
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                if (section.heading != null) {
                    Text(
                        text = section.heading,
                        style = DuaGenAITextStyles.innerTitle,
                        color = scheme.onSurface,
                        modifier = Modifier.semantics { heading() },
                    )
                }
                section.text.lines().filter { it.isNotBlank() }.forEach { line ->
                    Text(
                        text = line,
                        // A long point wraps under its own words, not under its dot.
                        style = DuaGenAITextStyles.chatReply.copy(textIndent = TextIndent(restLine = BulletIndent)),
                        color = scheme.onSurface,
                    )
                }
            }
        }
        Text(
            text = stringResource(R.string.memory_readonly_note),
            style = DuaGenAITextStyles.supportingText,
            color = scheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = spacing.lg),
        )
    }
}

private val BulletIndent = 12.sp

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
