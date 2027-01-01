package ai.duagenai.design.core.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.common.DuaFeatures
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.MaxContentWidth
import ai.duagenai.design.core.designsystem.TeamilyShapes
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** What the quick actions sheet shows: its tiles, or what is inside the Create, Automate or Memory tile. */
private enum class QuickActionPage(
    @StringRes val titleRes: Int,
) {
    Main(R.string.quick_actions_title),
    Create(R.string.quick_actions_create),
    Automate(R.string.quick_actions_automate),
    Memory(R.string.quick_actions_memory),
}

/**
 * The quick actions as tiles (owner pick, 27 Dec 2026). Create, Automate and Memory open inside the same sheet;
 * Back returns to the tiles. Memory shows only when [onContext] or [onAttachMemory] is set.
 */
@Composable
fun QuickActionSheetContent(
    onOpenSkills: () -> Unit,
    onOpenMcp: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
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
    var page by rememberSaveable { mutableStateOf(QuickActionPage.Main) }
    val toMain = { page = QuickActionPage.Main }
    BackHandler(enabled = page != QuickActionPage.Main, onBack = toMain)

    val pageTitle = stringResource(page.titleRes)
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier =
                Modifier
                    .widthIn(max = MaxContentWidth)
                    .fillMaxWidth()
                    .semantics { paneTitle = pageTitle },
        ) {
            QuickActionHandle(onDismiss)
            Column(
                modifier =
                    Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when (page) {
                    QuickActionPage.Main -> {
                        QuickActionTileRow {
                            QuickActionTile(
                                DuaIcons.Phone,
                                stringResource(R.string.quick_actions_voice_call),
                                onVoiceCall,
                                Modifier.weight(1f),
                                summary = stringResource(R.string.quick_actions_voice_call_summary),
                                prominent = true,
                            )
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                QuickActionTileRow {
                                    QuickActionTile(
                                        DuaIcons.Camera,
                                        stringResource(R.string.quick_actions_camera),
                                        onCamera,
                                        Modifier.weight(1f),
                                    )
                                    QuickActionTile(
                                        DuaIcons.Images,
                                        stringResource(R.string.quick_actions_photos),
                                        onPhotos,
                                        Modifier.weight(1f),
                                    )
                                }
                                QuickActionTileRow {
                                    QuickActionTile(
                                        DuaIcons.Film,
                                        stringResource(R.string.quick_actions_videos),
                                        onVideos,
                                        Modifier.weight(1f),
                                    )
                                    QuickActionTile(
                                        DuaIcons.Paperclip,
                                        stringResource(R.string.quick_actions_upload),
                                        onUpload,
                                        Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                        QuickActionTileRow {
                            QuickActionTile(
                                DuaIcons.Sparkles,
                                stringResource(R.string.quick_actions_create),
                                { page = QuickActionPage.Create },
                                Modifier.weight(1f),
                                summary = stringResource(R.string.quick_actions_create_summary),
                            )
                            QuickActionTile(
                                DuaIcons.Target,
                                stringResource(R.string.quick_actions_automate),
                                { page = QuickActionPage.Automate },
                                Modifier.weight(1f),
                                summary = stringResource(R.string.quick_actions_automate_summary),
                            )
                        }
                        QuickActionTileRow {
                            QuickActionTile(
                                DuaIcons.Puzzle,
                                stringResource(R.string.quick_actions_skills),
                                onOpenSkills,
                                Modifier.weight(1f),
                                summary = stringResource(R.string.quick_actions_skills_summary),
                            )
                            QuickActionTile(
                                DuaIcons.Link,
                                stringResource(R.string.quick_actions_connectors),
                                onOpenMcp,
                                Modifier.weight(1f),
                                summary = stringResource(R.string.quick_actions_connectors_summary),
                            )
                        }
                        QuickActionTileRow {
                            if (onContext != null || onAttachMemory != null) {
                                QuickActionTile(
                                    DuaIcons.BookOpen,
                                    stringResource(R.string.quick_actions_memory),
                                    { page = QuickActionPage.Memory },
                                    Modifier.weight(1f),
                                    summary = stringResource(R.string.quick_actions_memory_summary),
                                )
                            }
                            QuickActionTile(
                                DuaIcons.Mic,
                                stringResource(R.string.quick_actions_voice_note),
                                onVoiceNote,
                                Modifier.weight(1f),
                                summary = stringResource(R.string.quick_actions_voice_note_summary),
                            )
                        }
                    }

                    QuickActionPage.Create -> {
                        QuickActionPageHeader(
                            pageTitle,
                            toMain,
                            stringResource(R.string.quick_actions_explore_more),
                            onExploreMore,
                        )

                        // Website and Slides each make one private item and have their own flag.
                        val website = DuaFeatures.websiteTile
                        val slides = DuaFeatures.slidesTile
                        QuickActionTileGrid(
                            listOfNotNull(
                                QuickActionItem(DuaIcons.Image, R.string.quick_actions_image, "image"),
                                QuickActionItem(DuaIcons.FileText, R.string.quick_actions_document, "document"),
                                QuickActionItem(DuaIcons.Globe, R.string.quick_actions_website, "website")
                                    .takeIf { website },
                                QuickActionItem(DuaIcons.Presentation, R.string.quick_actions_slides, "slides")
                                    .takeIf { slides },
                                QuickActionItem(DuaIcons.Film, R.string.quick_actions_video, "video"),
                                QuickActionItem(DuaIcons.Code2, R.string.quick_actions_build, "build"),
                            ),
                            columns = 3,
                        ) { kind ->
                            onDismiss()
                            onOpenCreate(kind)
                        }
                    }

                    QuickActionPage.Automate -> {
                        QuickActionPageHeader(
                            pageTitle,
                            toMain,
                            stringResource(R.string.quick_actions_all_automations),
                            onAllAutomations,
                        )
                        QuickActionTileGrid(
                            listOf(
                                QuickActionItem(
                                    DuaIcons.Bell,
                                    R.string.quick_actions_meeting_reminder,
                                    "meeting_reminder",
                                ),
                                QuickActionItem(DuaIcons.FileText, R.string.quick_actions_daily_brief, "daily_brief"),
                                QuickActionItem(
                                    DuaIcons.Microscope,
                                    R.string.quick_actions_expert_research,
                                    "expert_research",
                                ),
                                QuickActionItem(DuaIcons.Target, R.string.quick_actions_drive_goal, "drive_goal"),
                            ),
                            columns = 2,
                            onPick = onAutomate,
                        )
                    }

                    QuickActionPage.Memory -> {
                        QuickActionPageHeader(pageTitle, toMain)
                        if (onContext != null) {
                            QuickActionTileGrid(
                                listOf(
                                    QuickActionItem(DuaIcons.BookOpen, R.string.quick_actions_memory, "memory"),
                                    QuickActionItem(DuaIcons.Brain, R.string.quick_actions_recall, "recall"),
                                ),
                                columns = 2,
                                onPick = onContext,
                            )
                        }
                        if (onAttachMemory != null) {
                            QuickActionTile(
                                DuaIcons.Paperclip,
                                stringResource(R.string.quick_actions_attach_memory),
                                onAttachMemory,
                                Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** The short bar on top. The sheet is dragged by its whole surface; TalkBack closes the sheet from here. */
@Composable
private fun QuickActionHandle(onDismiss: () -> Unit) {
    val closeLabel = stringResource(R.string.quick_actions_close_cd)
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(32.dp)
                .semantics {
                    contentDescription = closeLabel
                    onClick {
                        onDismiss()
                        true
                    }
                },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(width = 36.dp, height = 4.dp)
                .clip(TeamilyShapes.capsule)
                .background(MaterialTheme.colorScheme.outlineVariant),
        )
    }
}

/** Back, the page's name and an optional link to the full list. */
@Composable
private fun QuickActionPageHeader(
    title: String,
    onBack: () -> Unit,
    moreLabel: String? = null,
    onMore: () -> Unit = {},
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = DuaIcons.ArrowLeft,
                contentDescription = stringResource(R.string.back),
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(LocalDuaGenAISizes.current.iconLg),
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier =
                Modifier
                    .weight(1f)
                    .padding(start = 4.dp)
                    .semantics { heading() },
        )
        if (moreLabel != null) {
            Row(
                modifier =
                    Modifier
                        .heightIn(min = 48.dp)
                        .clip(TeamilyShapes.xs)
                        .clickable(role = Role.Button, onClick = onMore)
                        .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = moreLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = DuaIcons.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

/** One tile on a page of the sheet; [key] is what its tap reports. */
private data class QuickActionItem(
    val icon: ImageVector,
    @StringRes val labelRes: Int,
    val key: String,
)

@Composable
private fun QuickActionTileGrid(
    items: List<QuickActionItem>,
    columns: Int,
    onPick: (String) -> Unit,
) {
    items.chunked(columns).forEach { rowItems ->
        QuickActionTileRow {
            rowItems.forEach { item ->
                QuickActionTile(
                    item.icon,
                    stringResource(item.labelRes),
                    { onPick(item.key) },
                    Modifier.weight(1f),
                )
            }
            repeat(columns - rowItems.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

/** Tiles side by side, all as tall as the tallest one, so large text never leaves them uneven. */
@Composable
private fun QuickActionTileRow(content: @Composable RowScope.() -> Unit) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

/** An icon over a label and an optional [summary]. The [prominent] tile is filled with the accent colour. */
@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    prominent: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier =
            modifier
                .fillMaxHeight()
                .heightIn(min = 92.dp)
                .clip(TeamilyShapes.segmentSingle)
                .background(if (prominent) colors.primary else colors.surfaceContainerHigh)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics { contentDescription = label }
                .padding(12.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (prominent) colors.onPrimary else colors.primary,
            modifier = Modifier.size(24.dp),
        )
        Column(Modifier.padding(top = 8.dp)) {
            Text(
                text = label,
                style = if (prominent) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyMedium,
                color = if (prominent) colors.onPrimary else colors.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (summary != null) {
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (prominent) colors.onPrimary else colors.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
