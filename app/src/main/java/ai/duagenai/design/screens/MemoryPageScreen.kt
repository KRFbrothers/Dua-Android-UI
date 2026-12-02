package ai.duagenai.design.screens

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.MaxContentWidth
import ai.duagenai.design.core.ui.minTouchTarget
import ai.duagenai.design.data.MemoryItem
import ai.duagenai.design.data.MemoryPageRules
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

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
) {
    val spacing = LocalDuaGenAISpacing.current
    var topic by rememberSaveable(memory.id) { mutableStateOf(memory.topic) }
    var tagsText by rememberSaveable(memory.id) { mutableStateOf(memory.tags.joinToString(", ")) }
    var body by rememberSaveable(memory.id) { mutableStateOf(memory.body) }
    val parsedTags = parseMemoryTags(tagsText)
    val edit = memoryPageEdit(memory, body, tagsText, topic)

    BackHandler(onBack = onBack)

    Scaffold(
        modifier = modifier.testTag("memory_page"),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = memory.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.minTouchTarget()) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.memory_page_back_cd),
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                },
                actions = {
                    TextButton(
                        onClick = { edit?.let(onSave) },
                        enabled = edit != null && !saving,
                        modifier = Modifier
                            .minTouchTarget()
                            .testTag("memory_page_save"),
                    ) {
                        Text(stringResource(R.string.memory_page_save), style = DuaGenAITextStyles.button)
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
            Column(
                modifier = Modifier
                    .widthIn(max = MaxContentWidth)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .imePadding()
                    .padding(horizontal = spacing.gutter, vertical = spacing.sm),
                verticalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                if (memory.summary.isNotBlank()) {
                    Text(
                        text = memory.summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedTextField(
                    value = topic,
                    onValueChange = { topic = it.take(MemoryPageRules.TOPIC_MAX) },
                    singleLine = true,
                    label = { Text(stringResource(R.string.memory_page_topic_label)) },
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
                                style = DuaGenAITextStyles.eyebrow,
                                color = DuaGenAITheme.colors.onBrandSoft,
                                modifier = Modifier
                                    .clip(DuaGenAITheme.shapes.pill)
                                    .background(DuaGenAITheme.colors.brandSoft)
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
