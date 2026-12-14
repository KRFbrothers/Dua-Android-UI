package ai.duagenai.design.screens

import ai.duagenai.design.core.ui.DuaDivider
import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.DuaCard
import ai.duagenai.design.core.ui.DuaIconButton
import ai.duagenai.design.feature.voice.AudioNotePlayer
import ai.duagenai.design.feature.voice.AudioNoteRecorder
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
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
    /** Local recorded audio path for real playback when recorded in [MeetingNotesScreen]. */
    val audioPath: String? = null,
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

private val ACTION_LINE_HINTS = listOf(
    "todo", "action", "will ", "need to", "should ", "must ",
    "share ", "send ", "fix ", "write ", "update ", "create ", "review ", "follow up",
)

/** Converts a transcribed meeting recording into structured highlights and action items. */
internal fun meetingNoteFromTranscript(
    transcript: String,
    durationSeconds: Int,
    title: String,
    meta: String,
    audioPath: String? = null,
): MeetingNote {
    val safeDuration = durationSeconds.coerceAtLeast(1)
    val sentences = transcript.split(Regex("[\\n.!?]+"))
        .map { it.trim() }
        .filter { it.isNotBlank() }
    val highlights = if (sentences.isEmpty()) {
        listOf(MeetingHighlight(0, "Speaker", transcript.trim().ifBlank { title }))
    } else {
        sentences.take(12).mapIndexed { index, text ->
            val at = if (sentences.size <= 1) 0 else (index * safeDuration) / sentences.size
            MeetingHighlight(atSeconds = at, speaker = "Speaker", text = text)
        }
    }
    val actionItems = sentences.filter { line ->
        val lower = line.lowercase()
        ACTION_LINE_HINTS.any { hint -> lower.contains(hint) }
    }.take(8).mapIndexed { idx, text ->
        MeetingActionItem(id = "rec_${idx + 1}", text = text)
    }
    return MeetingNote(
        title = title,
        meta = meta,
        durationSeconds = safeDuration,
        actionItems = actionItems,
        highlights = highlights,
        isSample = false,
        audioPath = audioPath,
    )
}

/**
 * Meeting Notes: optional local audio recording -> transcribe, playback card, the action items as
 * checkboxes, and the transcript highlights. Checking an item is local state;
 * [onAskDua] opens a Dua chat about the active meeting.
 */
@Composable
fun MeetingNotesScreen(
    note: MeetingNote,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onAskDua: (MeetingNote) -> Unit = {},
    onRecordTranscribeAndSummarize: (suspend (localPath: String, fileName: String, bytes: ByteArray, durationSeconds: Int) -> MeetingNote?)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val space = LocalDuaGenAISpacing.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var recordedNote by remember(note) { mutableStateOf<MeetingNote?>(null) }
    val activeNote = recordedNote ?: note
    val done: SnapshotStateMap<String, Boolean> = remember(activeNote) {
        activeNote.actionItems.map { it.id to it.done }.toMutableStateMap()
    }
    var playing by rememberSaveable(activeNote.title, activeNote.audioPath) { mutableStateOf(false) }
    var position by rememberSaveable(activeNote.title, activeNote.audioPath) { mutableIntStateOf(0) }
    var recording by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableIntStateOf(0) }
    var transcribing by remember { mutableStateOf(false) }
    var recorderError by remember { mutableStateOf<String?>(null) }
    val recorder = remember(context) { AudioNoteRecorder(context.cacheDir) }
    val player = remember { AudioNotePlayer() }
    val recordFailedText = stringResource(R.string.meeting_notes_record_failed)
    val transcribeFailedText = stringResource(R.string.meeting_notes_transcribe_failed)

    fun startRecording() {
        recorderError = null
        player.stop()
        playing = false
        if (recorder.start(context)) {
            recordingSeconds = 0
            recording = true
        } else {
            recorderError = recordFailedText
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) startRecording() else recorderError = recordFailedText
    }

    DisposableEffect(Unit) {
        onDispose {
            recorder.cancel()
            player.stop()
        }
    }
    LaunchedEffect(recording) {
        if (recording) {
            recordingSeconds = 0
            while (recording) {
                delay(1_000)
                recordingSeconds += 1
            }
        }
    }
    LaunchedEffect(playing, activeNote) {
        while (playing && position < activeNote.durationSeconds) {
            delay(1_000)
            position += 1
        }
        if (position >= activeNote.durationSeconds) playing = false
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
                onClick = { onAskDua(activeNote) },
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
            if (onRecordTranscribeAndSummarize != null) {
                DuaCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(space.lg), verticalArrangement = Arrangement.spacedBy(space.sm)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(space.md),
                        ) {
                            Icon(
                                imageVector = if (recording) Icons.Filled.Stop else Icons.Outlined.Mic,
                                contentDescription = null,
                                tint = if (recording) scheme.error else scheme.primary,
                            )
                            Text(
                                text = when {
                                    transcribing -> stringResource(R.string.meeting_notes_transcribing)
                                    recording -> stringResource(R.string.meeting_notes_recording, meetingClock(recordingSeconds))
                                    else -> stringResource(R.string.meeting_notes_record)
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = scheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            DuaButton(
                                variant = if (recording) DuaButtonVariant.Destructive else DuaButtonVariant.Primary,
                                enabled = !transcribing,
                                onClick = {
                                    if (!recording) {
                                        val granted = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.RECORD_AUDIO,
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (granted) startRecording()
                                        else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    } else {
                                        val capturedDuration = recordingSeconds.coerceAtLeast(1)
                                        recording = false
                                        val stopped = recorder.stop()
                                        if (stopped == null) {
                                            recorderError = recordFailedText
                                        } else {
                                            val (file, bytes) = stopped
                                            transcribing = true
                                            recorderError = null
                                            scope.launch {
                                                try {
                                                    val created = onRecordTranscribeAndSummarize(
                                                        file.absolutePath,
                                                        file.name,
                                                        bytes,
                                                        capturedDuration,
                                                    )
                                                    if (created != null) {
                                                        recordedNote = created
                                                        position = 0
                                                        playing = false
                                                    } else {
                                                        recorderError = transcribeFailedText
                                                    }
                                                } catch (e: CancellationException) {
                                                    throw e
                                                } catch (e: Exception) {
                                                    recorderError = e.message?.takeIf { it.isNotBlank() } ?: transcribeFailedText
                                                } finally {
                                                    transcribing = false
                                                }
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier.testTag("meeting_record_toggle"),
                            ) {
                                Text(
                                    stringResource(
                                        if (recording) R.string.meeting_notes_stop else R.string.meeting_notes_record,
                                    ),
                                )
                            }
                        }
                        if (transcribing) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                        recorderError?.let { err ->
                            Text(err, style = MaterialTheme.typography.bodySmall, color = scheme.error)
                        }
                    }
                }
            }

            PlaybackCard(
                note = activeNote,
                playing = playing,
                position = position,
                onTogglePlay = {
                    val audio = activeNote.audioPath
                    if (audio != null) {
                        if (playing) {
                            player.stop()
                            playing = false
                        } else {
                            if (position >= activeNote.durationSeconds) position = 0
                            playing = true
                            player.play(audio) { playing = false }
                        }
                    } else {
                        if (position >= activeNote.durationSeconds) position = 0
                        playing = !playing
                    }
                },
            )

            if (activeNote.actionItems.isNotEmpty()) {
                SectionCard(stringResource(R.string.meeting_notes_action_items)) {
                    activeNote.actionItems.forEach { item ->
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
            }

            SectionCard(stringResource(R.string.meeting_notes_highlights)) {
                activeNote.highlights.forEachIndexed { index, highlight ->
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
