package ai.duagenai.design.screens

import ai.duagenai.design.core.ui.DuaDivider
import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.ui.DuaCard
import ai.duagenai.design.core.ui.DuaIconButton
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.runtime.toMutableStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** One action item pulled out of a meeting. */
data class MeetingActionItem(val id: String, val text: String, val done: Boolean = false)

/** One transcript highlight: where it was said, who said it, and what. */
data class MeetingHighlight(val atSeconds: Int, val speaker: String, val text: String)

/** A meeting's notes: the recording summary, its action items and transcript highlights. */
data class MeetingNote(
    val title: String,
    val meta: String,
    val durationSeconds: Int,
    val actionItems: List<MeetingActionItem>,
    val highlights: List<MeetingHighlight>,
    /** True for the built-in sample shown until meetings come from the backend. */
    val isSample: Boolean = false,
)

/**
 * The sample meeting the Meeting Notes screen shows while there is no meetings
 * API. It is marked [MeetingNote.isSample], so the screen labels it "Sample" and
 * never presents it as the user's own meeting.
 */
val sampleMeetingNote = MeetingNote(
    title = "Weekly Design & Release Sync",
    meta = "Today · 24m · 4 participants",
    durationSeconds = 24 * 60,
    actionItems = listOf(
        MeetingActionItem("a1", "Share the updated Space designs with the team"),
        MeetingActionItem("a2", "Fix the voice reconnect bug before release"),
        MeetingActionItem("a3", "Write release notes for version 1.1", done = true),
    ),
    highlights = listOf(
        MeetingHighlight(252, "Dua", "Release is on track; two bugs are left in voice."),
        MeetingHighlight(611, "Fareed", "Space needs the new folder view before launch."),
        MeetingHighlight(1104, "Dua", "Next sync moves to Monday morning."),
    ),
    isSample = true,
)

/** `m:ss` for a position in seconds. */
internal fun meetingClock(seconds: Int): String = "%d:%02d".format(seconds / 60, seconds % 60)

/**
 * Meeting Notes (Stitch "Meeting Notes"): a playback card, the action items as
 * checkboxes, and the transcript highlights. Checking an item is local state;
 * [onAskDua] opens a Dua chat about this meeting.
 */
@Composable
fun MeetingNotesScreen(
    note: MeetingNote,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onAskDua: (MeetingNote) -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    val space = LocalDuaGenAISpacing.current
    val done: SnapshotStateMap<String, Boolean> = remember(note) {
        note.actionItems.map { it.id to it.done }.toMutableStateMap()
    }
    var playing by rememberSaveable(note.title) { mutableStateOf(false) }
    var position by rememberSaveable(note.title) { mutableIntStateOf(0) }
    LaunchedEffect(playing) {
        while (playing && position < note.durationSeconds) {
            delay(1_000)
            position += 1
        }
        if (position >= note.durationSeconds) playing = false
    }

    Column(
        modifier
            .fillMaxSize()
            .background(scheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = space.lg, vertical = space.smd),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DuaIconButton(onClick = onBack, contentDescription = stringResource(R.string.back)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
            }
            Text(
                stringResource(R.string.meeting_notes_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = scheme.onSurface,
                modifier = Modifier.weight(1f).padding(horizontal = space.md),
            )
            DuaIconButton(
                onClick = { onAskDua(note) },
                contentDescription = stringResource(R.string.meeting_notes_ask_dua),
                modifier = Modifier.testTag("meeting_ask_dua"),
            ) {
                Icon(Icons.Outlined.AutoAwesome, contentDescription = null)
            }
        }

        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = space.lg, vertical = space.smd),
            verticalArrangement = Arrangement.spacedBy(space.lg),
        ) {
            PlaybackCard(
                note = note,
                playing = playing,
                position = position,
                onTogglePlay = {
                    if (position >= note.durationSeconds) position = 0
                    playing = !playing
                },
            )

            SectionCard(stringResource(R.string.meeting_notes_action_items)) {
                note.actionItems.forEach { item ->
                    val checked = done[item.id] == true
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .toggleable(value = checked, role = Role.Checkbox) { done[item.id] = it }
                            .testTag("meeting_action_${item.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = checked, onCheckedChange = null)
                        Text(
                            item.text,
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (checked) scheme.onSurfaceVariant else scheme.onSurface,
                            textDecoration = if (checked) TextDecoration.LineThrough else null,
                            modifier = Modifier.padding(start = space.md),
                        )
                    }
                }
            }

            SectionCard(stringResource(R.string.meeting_notes_highlights)) {
                note.highlights.forEachIndexed { index, highlight ->
                    if (index > 0) DuaDivider()
                    Column(
                        Modifier.padding(vertical = space.md),
                        verticalArrangement = Arrangement.spacedBy(space.xs),
                    ) {
                        Text(
                            stringResource(
                                R.string.meeting_notes_highlight_label,
                                meetingClock(highlight.atSeconds),
                                highlight.speaker,
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = FontFamily.Monospace,
                            color = scheme.primary,
                        )
                        Text(
                            highlight.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaybackCard(
    note: MeetingNote,
    playing: Boolean,
    position: Int,
    onTogglePlay: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val space = LocalDuaGenAISpacing.current
    DuaCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(space.lg), verticalArrangement = Arrangement.spacedBy(space.md)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(space.xs)) {
                    if (note.isSample) {
                        Box(
                            Modifier
                                .background(scheme.primaryContainer, CircleShape)
                                .padding(horizontal = space.smd, vertical = space.xxs),
                        ) {
                            Text(
                                stringResource(R.string.meeting_notes_sample),
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onPrimaryContainer,
                            )
                        }
                    }
                    Text(
                        note.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = scheme.onSurface,
                    )
                    Text(note.meta, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                }
                DuaIconButton(
                    onClick = onTogglePlay,
                    contentDescription = stringResource(
                        if (playing) R.string.meeting_notes_pause else R.string.meeting_notes_play,
                    ),
                    primary = true,
                    modifier = Modifier.testTag("meeting_play"),
                ) {
                    Icon(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, contentDescription = null)
                }
            }
            LinearProgressIndicator(
                progress = { if (note.durationSeconds == 0) 0f else position.toFloat() / note.durationSeconds },
                modifier = Modifier.fillMaxWidth(),
                color = scheme.primary,
                trackColor = scheme.surfaceVariant,
                drawStopIndicator = {},
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    meetingClock(position),
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = FontFamily.Monospace,
                    color = scheme.onSurfaceVariant,
                )
                Text(
                    meetingClock(note.durationSeconds),
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = FontFamily.Monospace,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    val space = LocalDuaGenAISpacing.current
    DuaCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = space.lg, vertical = space.md)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(vertical = space.smd),
            )
            content()
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun MeetingNotesScreenPreview() {
    DuaGenAITheme(darkTheme = false) {
        MeetingNotesScreen(note = sampleMeetingNote)
    }
}
