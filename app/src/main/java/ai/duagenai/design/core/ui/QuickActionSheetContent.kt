package ai.duagenai.design.core.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.common.DuaFeatures
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuagenAIShapeTokens
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.MaxContentWidth
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.designsystem.teamilyPalette
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** What the quick actions sheet shows: its first page, or what is inside its Create, Automate or Memory row. */
private enum class QuickActionPage(
    @StringRes val titleRes: Int,
) {
    Main(R.string.quick_actions_title),
    Create(R.string.quick_actions_create),
    Automate(R.string.quick_actions_automate),
    Memory(R.string.quick_actions_memory),
}

/**
 * The quick actions (owner pick, 2 Jan 2027): four tiles to attach something, then a list of rows. Create,
 * Automate and Memory open inside the same sheet; Back returns to the first page. Memory shows only when
 * [onContext] or [onAttachMemory] is set.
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
                        .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
            ) {
                when (page) {
                    QuickActionPage.Main -> {
                        QuickActionTiles(
                            listOf(
                                QuickActionTileItem(DuaIcons.Camera, R.string.quick_actions_camera, onCamera),
                                QuickActionTileItem(DuaIcons.Images, R.string.quick_actions_photos, onPhotos),
                                QuickActionTileItem(DuaIcons.Film, R.string.quick_actions_videos, onVideos),
                                QuickActionTileItem(DuaIcons.Paperclip, R.string.quick_actions_upload, onUpload),
                            ),
                        )
                        QuickActionRow(
                            DuaIcons.Sparkles,
                            R.string.quick_actions_create,
                            R.string.quick_actions_create_summary,
                            { page = QuickActionPage.Create },
                            opensPage = true,
                        )
                        QuickActionRow(
                            DuaIcons.Target,
                            R.string.quick_actions_automate,
                            R.string.quick_actions_automate_summary,
                            { page = QuickActionPage.Automate },
                            opensPage = true,
                        )
                        QuickActionRow(
                            DuaIcons.Puzzle,
                            R.string.quick_actions_skills,
                            R.string.quick_actions_skills_summary,
                            onOpenSkills,
                            opensPage = true,
                        )
                        QuickActionRow(
                            DuaIcons.Link,
                            R.string.quick_actions_connectors,
                            R.string.quick_actions_connectors_summary,
                            onOpenMcp,
                            opensPage = true,
                        )
                        if (onContext != null || onAttachMemory != null) {
                            QuickActionRow(
                                DuaIcons.BookOpen,
                                R.string.quick_actions_memory,
                                R.string.quick_actions_memory_summary,
                                { page = QuickActionPage.Memory },
                                opensPage = true,
                            )
                        }
                        QuickActionRow(
                            DuaIcons.Phone,
                            R.string.quick_actions_voice_call,
                            R.string.quick_actions_voice_call_summary,
                            onVoiceCall,
                        )
                        QuickActionRow(
                            DuaIcons.Mic,
                            R.string.quick_actions_voice_note,
                            R.string.quick_actions_voice_note_summary,
                            onVoiceNote,
                        )
                    }

                    QuickActionPage.Create -> {
                        QuickActionPageHeader(
                            pageTitle,
                            toMain,
                            stringResource(R.string.quick_actions_explore_more),
                            onExploreMore,
                        )
                        val onPick = { kind: String ->
                            onDismiss()
                            onOpenCreate(kind)
                        }
                        QuickActionRow(
                            DuaIcons.Image,
                            R.string.quick_actions_image,
                            R.string.quick_actions_image_summary,
                            { onPick("image") },
                        )
                        QuickActionRow(
                            DuaIcons.FileText,
                            R.string.quick_actions_document,
                            R.string.quick_actions_document_summary,
                            { onPick("document") },
                        )
                        // Website and Slides each make one private item and have their own flag.
                        if (DuaFeatures.websiteTile) {
                            QuickActionRow(
                                DuaIcons.Globe,
                                R.string.quick_actions_website,
                                R.string.quick_actions_website_summary,
                                { onPick("website") },
                            )
                        }
                        if (DuaFeatures.slidesTile) {
                            QuickActionRow(
                                DuaIcons.Presentation,
                                R.string.quick_actions_slides,
                                R.string.quick_actions_slides_summary,
                                { onPick("slides") },
                            )
                        }
                        QuickActionRow(
                            DuaIcons.Film,
                            R.string.quick_actions_video,
                            R.string.quick_actions_video_summary,
                            { onPick("video") },
                        )
                        QuickActionRow(
                            DuaIcons.Code2,
                            R.string.quick_actions_build,
                            R.string.quick_actions_build_summary,
                            { onPick("build") },
                        )
                    }

                    QuickActionPage.Automate -> {
                        QuickActionPageHeader(
                            pageTitle,
                            toMain,
                            stringResource(R.string.quick_actions_all_automations),
                            onAllAutomations,
                        )
                        QuickActionRow(
                            DuaIcons.Bell,
                            R.string.quick_actions_meeting_reminder,
                            R.string.quick_actions_meeting_reminder_summary,
                            { onAutomate("meeting_reminder") },
                        )
                        QuickActionRow(
                            DuaIcons.FileText,
                            R.string.quick_actions_daily_brief,
                            R.string.quick_actions_daily_brief_summary,
                            { onAutomate("daily_brief") },
                        )
                        QuickActionRow(
                            DuaIcons.Microscope,
                            R.string.quick_actions_expert_research,
                            R.string.quick_actions_expert_research_summary,
                            { onAutomate("expert_research") },
                        )
                        QuickActionRow(
                            DuaIcons.Target,
                            R.string.quick_actions_drive_goal,
                            R.string.quick_actions_drive_goal_summary,
                            { onAutomate("drive_goal") },
                        )
                    }

                    QuickActionPage.Memory -> {
                        QuickActionPageHeader(pageTitle, toMain)
                        if (onContext != null) {
                            QuickActionRow(
                                DuaIcons.BookOpen,
                                R.string.quick_actions_memory,
                                R.string.quick_actions_remember_summary,
                                { onContext("memory") },
                            )
                            QuickActionRow(
                                DuaIcons.Brain,
                                R.string.quick_actions_recall,
                                R.string.quick_actions_recall_summary,
                                { onContext("recall") },
                            )
                        }
                        if (onAttachMemory != null) {
                            QuickActionRow(
                                DuaIcons.Paperclip,
                                R.string.quick_actions_attach_memory,
                                R.string.quick_actions_attach_memory_summary,
                                onAttachMemory,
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

/** Above this font scale the tiles stand two in a row and a page's link gets a line of its own, so no word is cut. */
private const val MAX_ONE_LINE_SCALE = 1.3f

@Composable
private fun needsTwoLines(): Boolean = LocalDensity.current.fontScale > MAX_ONE_LINE_SCALE

/** Back, the page's name and an optional link to the full list. */
@Composable
private fun QuickActionPageHeader(
    title: String,
    onBack: () -> Unit,
    moreLabel: String? = null,
    onMore: () -> Unit = {},
) {
    val stacked = needsTwoLines()
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Moved out by its own inset, so the arrow starts where the row icons start.
            IconButton(onClick = onBack, modifier = Modifier.offset(x = (-12).dp).size(48.dp)) {
                Icon(
                    imageVector = DuaIcons.ArrowLeft,
                    contentDescription = stringResource(R.string.back),
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(LocalDuaGenAISizes.current.iconXl),
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            if (moreLabel != null && !stacked) QuickActionMoreLink(moreLabel, onMore)
        }
        if (moreLabel != null && stacked) QuickActionMoreLink(moreLabel, onMore, Modifier.align(Alignment.End))
    }
}

@Composable
private fun QuickActionMoreLink(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ink = teamilyPalette().accentText
    Row(
        modifier =
            modifier
                .heightIn(min = 48.dp)
                .clip(TeamilyShapes.xs)
                .clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, style = MaterialTheme.typography.titleSmall, color = ink)
        Spacer(Modifier.width(4.dp))
        Icon(
            imageVector = DuaIcons.ChevronRight,
            contentDescription = null,
            tint = ink,
            modifier = Modifier.size(16.dp),
        )
    }
}

private class QuickActionTileItem(
    val icon: ImageVector,
    @StringRes val labelRes: Int,
    val onClick: () -> Unit,
)

/** What can be attached: four tiles in one row, or two in a row when the text is very large. */
@Composable
private fun QuickActionTiles(items: List<QuickActionTileItem>) {
    Column(
        modifier = Modifier.padding(bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items.chunked(if (needsTwoLines()) 2 else items.size).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                rowItems.forEach { QuickActionTile(it, Modifier.weight(1f)) }
            }
        }
    }
}

/** An icon over its name, both centred. */
@Composable
private fun QuickActionTile(
    item: QuickActionTileItem,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val label = stringResource(item.labelRes)
    Column(
        modifier =
            modifier
                .heightIn(min = 88.dp)
                .clip(TeamilyShapes.segmentSingle)
                .background(colors.surfaceContainerHigh)
                .clickable(role = Role.Button, onClick = item.onClick)
                .semantics { contentDescription = label }
                .padding(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = item.icon,
            contentDescription = null,
            tint = colors.primary,
            modifier = Modifier.size(LocalDuaGenAISizes.current.iconXl),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** An icon, a name and one line on what it does. [opensPage] adds the arrow of a row that leads to another page. */
@Composable
private fun QuickActionRow(
    icon: ImageVector,
    @StringRes labelRes: Int,
    @StringRes summaryRes: Int,
    onClick: () -> Unit,
    opensPage: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val palette = teamilyPalette()
    val sizes = LocalDuaGenAISizes.current
    val label = stringResource(labelRes)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(DuagenAIShapeTokens.row)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics { contentDescription = label }
                .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                Modifier
                    .size(sizes.spaceTile)
                    .clip(DuagenAIShapeTokens.iconTile)
                    .background(palette.accentSoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = palette.accentText, modifier = Modifier.size(sizes.iconBase))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = label,
                style = DuaGenAITextStyles.chatRowName,
                color = colors.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(summaryRes),
                style = DuaGenAITextStyles.supportingText,
                color = colors.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (opensPage) {
            Icon(
                imageVector = DuaIcons.ChevronRight,
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(sizes.iconBase),
            )
        }
    }
}
