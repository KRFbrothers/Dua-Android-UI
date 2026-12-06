package ai.duagenai.design.screens

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.MaxContentWidth
import ai.duagenai.design.core.ui.minTouchTarget
import ai.duagenai.design.data.MemoryItem
import ai.duagenai.design.data.MemoryPageRules
import ai.duagenai.design.data.MemoryVersion
import ai.duagenai.design.data.cleanMemoryTopic
import ai.duagenai.design.data.parseMemoryTags
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.DuaCard
import ai.duagenai.design.core.ui.DuaIconButton
import ai.duagenai.design.core.ui.duaFieldColors
import ai.duagenai.design.core.designsystem.TeamilyShapes
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.font.FontWeight

/** What Save on the memory page sends: the whole body, the parsed tags and the cleaned topic. */
data class MemoryPageEdit(val body: String, val tags: List<String>, val topic: String)

/**
 * What Save on the memory page would send, or null while Save must stay off: the tags must parse
 * ([parseMemoryTags]), the body must fit [MemoryPageRules.BODY_MAX], and something must differ from
 * [item]. The topic is cleaned the way the server cleans it, so spacing alone is not a change.
 */
internal fun memoryPageEdit(item: MemoryItem, body: String, tagsText: String, topic: String): MemoryPageEdit? {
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
    if (editedAtMs <= 0) "" else java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT, java.text.DateFormat.SHORT)
        .format(java.util.Date(editedAtMs))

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
) {
    val spacing = LocalDuaGenAISpacing.current
    var topic by rememberSaveable(memory.id) { mutableStateOf(memory.topic) }
    var tagsText by rememberSaveable(memory.id) { mutableStateOf(memory.tags.joinToString(", ")) }
    var body by rememberSaveable(memory.id) { mutableStateOf(memory.body) }
    val parsedTags = parseMemoryTags(tagsText)
    val edit = memoryPageEdit(memory, body, tagsText, topic)

    // Back from the history returns to the editor, with everything typed still there.
    BackHandler(onBack = if (history.open) onCloseHistory else onBack)

    Scaffold(
        modifier = modifier.testTag("memory_page"),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = memory.title,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    DuaIconButton(
                        onClick = if (history.open) onCloseHistory else onBack,
                        contentDescription = stringResource(if (history.open) R.string.memory_history_back_cd else R.string.memory_page_back_cd),
                        modifier = Modifier.padding(start = spacing.xs),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    if (!history.open) {
                        TextButton(
                            onClick = onOpenHistory,
                            modifier = Modifier
                                .minTouchTarget()
                                .testTag("memory_page_history"),
                        ) {
                            Text(stringResource(R.string.memory_page_history), style = DuaGenAITextStyles.button)
                        }
                        TextButton(
                            onClick = { edit?.let(onSave) },
                            enabled = edit != null && !saving,
                            modifier = Modifier
                                .minTouchTarget()
                                .testTag("memory_page_save"),
                        ) {
                            Text(stringResource(R.string.memory_page_save), style = DuaGenAITextStyles.button)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { inner ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner),
            contentAlignment = Alignment.TopCenter,
        ) {
            if (history.open) {
                MemoryHistoryPane(history = history, onRestore = onRestore)
                return@Box
            }
            Column(
                modifier = Modifier
                    .widthIn(max = MaxContentWidth)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .imePadding()
                    .padding(horizontal = spacing.gutter, vertical = spacing.sm),
                verticalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                // Stitch "Space Memory Detail": a summary card with the memory tile.
                if (memory.summary.isNotBlank()) {
                    DuaCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(spacing.lg),
                            horizontalArrangement = Arrangement.spacedBy(spacing.md),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(TeamilyShapes.md)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Outlined.Psychology,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                            Text(
                                text = memory.summary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
                DuaCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(spacing.lg),
                        verticalArrangement = Arrangement.spacedBy(spacing.md),
                    ) {
                    OutlinedTextField(
                        value = topic,
                        onValueChange = { topic = it.take(MemoryPageRules.TOPIC_MAX) },
                        singleLine = true,
                        label = { Text(stringResource(R.string.memory_page_topic_label)) },
                        shape = TeamilyShapes.card,
                        colors = duaFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("memory_page_topic"),
                    )
                    OutlinedTextField(
                        value = tagsText,
                        onValueChange = { tagsText = it.take(MemoryPageRules.TAGS_MAX * (MemoryPageRules.TAG_MAX + 2)) },
                        singleLine = true,
                        isError = parsedTags == null,
                        label = { Text(stringResource(R.string.memory_page_tags_label)) },
                        shape = TeamilyShapes.card,
                        colors = duaFieldColors(),
                        supportingText = {
                            if (parsedTags == null) Text(stringResource(R.string.memory_page_tags_error))
                        },
                        modifier = Modifier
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
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer)
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it.take(MemoryPageRules.BODY_MAX) },
                        minLines = 10,
                        label = { Text(stringResource(R.string.memory_page_body_label)) },
                        shape = TeamilyShapes.card,
                        colors = duaFieldColors(),
                        supportingText = {
                            Text(stringResource(R.string.memory_page_body_count, body.length, MemoryPageRules.BODY_MAX))
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("memory_page_body"),
                    )
                    }
                }
            }
        }
    }
}

/** The page's earlier versions, newest first, each with Restore. Shown in place of the editor. */
@Composable
private fun MemoryHistoryPane(history: MemoryPageHistory, onRestore: (MemoryVersion) -> Unit) {
    val spacing = LocalDuaGenAISpacing.current
    Column(
        modifier = Modifier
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
            history.loading -> Text(
                text = stringResource(R.string.memory_history_loading),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            history.versions.isEmpty() -> Text(
                text = stringResource(R.string.memory_history_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            else -> history.versions.forEach { version ->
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
                        val restoreCd = stringResource(R.string.memory_history_restore_cd, time.ifEmpty { version.id.toString() })
                        DuaButton(
                            variant = DuaButtonVariant.Outline,
                            onClick = { onRestore(version) },
                            enabled = !history.restoring,
                            modifier = Modifier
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
