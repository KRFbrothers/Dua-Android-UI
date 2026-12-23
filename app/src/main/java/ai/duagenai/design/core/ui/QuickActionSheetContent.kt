package ai.duagenai.design.core.ui

import ai.duagenai.design.core.designsystem.TeamilyShapes
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Biotech
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.CoPresent
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.TeamilyMarks
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.MaxContentWidth
import ai.duagenai.design.core.common.DuaFeatures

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
    onContext: (String) -> Unit = { onDismiss() },
    onAttachMemory: (() -> Unit)? = null,
    onExploreMore: () -> Unit = onDismiss,
    onAllAutomations: () -> Unit = onDismiss,
) {
    val spacing = LocalDuaGenAISpacing.current
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = MaxContentWidth)
                .fillMaxWidth(),
        ) {
            // Header (sticky at top of sheet): Centered "Quick Actions" title (titleLarge, onSurface) + far-right ✕ close IconButton (48.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.gutter, vertical = 4.dp),
            ) {
                Text(
                    text = stringResource(R.string.quick_actions_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .semantics { heading() },
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .align(Alignment.CenterEnd),
                ) {
                    Icon(
                        imageVector = DuaIcons.Close,
                        contentDescription = stringResource(R.string.quick_actions_close_cd),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // Scrollable Body (verticalScroll, navigationBarsPadding() at bottom)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = spacing.gutter)
                    .navigationBarsPadding()
                    .padding(bottom = spacing.lg),
            ) {
                // 1. Agent tools (2-column row, 48.dp min-height clickable rows with 22.dp outlined icon + 12.dp gap + label)
                Text(
                    text = stringResource(R.string.quick_actions_agent_tools),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .padding(bottom = 8.dp)
                        .semantics { heading() },
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    QuickActionRowItem(
                        icon = Icons.Outlined.Extension,
                        label = stringResource(R.string.quick_actions_skills),
                        onClick = onOpenSkills,
                        modifier = Modifier.weight(1f),
                    )
                    QuickActionRowItem(
                        icon = Icons.Outlined.Link,
                        label = stringResource(R.string.quick_actions_connectors),
                        onClick = onOpenMcp,
                        modifier = Modifier.weight(1f),
                    )
                }

                DuaDivider(modifier = Modifier.padding(vertical = 16.dp))

                // 2. Frequently used (2-column grid, 5 items)
                Text(
                    text = stringResource(R.string.quick_actions_frequently_used),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .padding(bottom = 8.dp)
                        .semantics { heading() },
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    QuickActionRowItem(
                        icon = Icons.Outlined.AttachFile,
                        label = stringResource(R.string.quick_actions_upload),
                        onClick = onUpload,
                        modifier = Modifier.weight(1f),
                    )
                    QuickActionRowItem(
                        icon = Icons.Outlined.PhotoLibrary,
                        label = stringResource(R.string.quick_actions_photos),
                        onClick = onPhotos,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    QuickActionRowItem(
                        icon = Icons.Outlined.PhotoCamera,
                        label = stringResource(R.string.quick_actions_camera),
                        onClick = onCamera,
                        modifier = Modifier.weight(1f),
                    )
                    QuickActionRowItem(
                        icon = Icons.Outlined.Movie,
                        label = stringResource(R.string.quick_actions_videos),
                        onClick = onVideos,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    QuickActionRowItem(
                        icon = Icons.Outlined.Phone,
                        label = stringResource(R.string.quick_actions_voice_call),
                        onClick = onVoiceCall,
                        modifier = Modifier.weight(1f),
                    )
                    QuickActionRowItem(
                        icon = Icons.Outlined.Mic,
                        label = stringResource(R.string.quick_actions_voice_note),
                        onClick = onVoiceNote,
                        modifier = Modifier.weight(1f),
                    )
                }

                DuaDivider(modifier = Modifier.padding(vertical = 16.dp))

                // 3. Create (Header left "Create", header right "Explore more >")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.quick_actions_create),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { heading() },
                    )
                    Row(
                        modifier = Modifier
                            .sizeIn(minHeight = 48.dp)
                            .clip(TeamilyShapes.tag)
                            .clickable(role = Role.Button, onClick = onExploreMore),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.quick_actions_explore_more),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Outlined.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }

                // 4-column icon-above-label grid (48.dp+ hit area per tile). Website makes
                // one private page (DuaFeatures.websiteTile, on by default) and Slides makes
                // one private deck (DuaFeatures.slidesTile, on by default). The demo
                // Spreadsheet, Music and 3D model tiles were deleted (owner, 19 Dec 2026).
                val website = DuaFeatures.websiteTile
                val slides = DuaFeatures.slidesTile
                val createTiles = listOfNotNull(
                    CreateTileSpec(Icons.Outlined.Public, R.string.quick_actions_website, TeamilyMarks.tileWebsite, "website").takeIf { website },
                    CreateTileSpec(Icons.Outlined.Description, R.string.quick_actions_document, MaterialTheme.colorScheme.onSurfaceVariant, "document"),
                    CreateTileSpec(Icons.Outlined.CoPresent, R.string.quick_actions_slides, TeamilyMarks.tileSlides, "slides").takeIf { slides },
                    CreateTileSpec(Icons.Outlined.Image, R.string.quick_actions_image, TeamilyMarks.tileImage, "image"),
                    CreateTileSpec(Icons.Outlined.PhotoCamera, R.string.quick_actions_video, TeamilyMarks.tileVideo, "video", isPro = true),
                    CreateTileSpec(Icons.Outlined.Code, R.string.quick_actions_build, TeamilyMarks.tileSheet, "build"),
                )
                createTiles.chunked(4).forEachIndexed { rowIndex, rowTiles ->
                    if (rowIndex > 0) Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        rowTiles.forEach { tile ->
                            QuickActionCreateTile(
                                icon = tile.icon,
                                label = stringResource(tile.labelRes),
                                iconTint = tile.iconTint,
                                isPro = tile.isPro,
                                onClick = {
                                    onDismiss()
                                    onOpenCreate(tile.kind)
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        repeat(4 - rowTiles.size) { Spacer(Modifier.weight(1f)) }
                    }
                }

                DuaDivider(modifier = Modifier.padding(vertical = 16.dp))

                // 4. Automate (Header left "Automate", header right "All automations >")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.quick_actions_automate),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { heading() },
                    )
                    Row(
                        modifier = Modifier
                            .sizeIn(minHeight = 48.dp)
                            .clip(TeamilyShapes.tag)
                            .clickable(role = Role.Button, onClick = onAllAutomations),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.quick_actions_all_automations),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Outlined.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    QuickActionRowItem(
                        icon = Icons.Outlined.Notifications,
                        label = stringResource(R.string.quick_actions_meeting_reminder),
                        onClick = { onAutomate("meeting_reminder") },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    QuickActionRowItem(
                        icon = Icons.AutoMirrored.Outlined.Article,
                        label = stringResource(R.string.quick_actions_daily_brief),
                        onClick = { onAutomate("daily_brief") },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    QuickActionRowItem(
                        icon = Icons.Outlined.Biotech,
                        label = stringResource(R.string.quick_actions_expert_research),
                        onClick = { onAutomate("expert_research") },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    QuickActionRowItem(
                        icon = Icons.Outlined.TrackChanges,
                        label = stringResource(R.string.quick_actions_drive_goal),
                        onClick = { onAutomate("drive_goal") },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }

                DuaDivider(modifier = Modifier.padding(vertical = 16.dp))

                // 5. Context (2-column row, 2 items)
                Text(
                    text = stringResource(R.string.quick_actions_context),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .padding(bottom = 8.dp)
                        .semantics { heading() },
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    QuickActionRowItem(
                        icon = Icons.AutoMirrored.Outlined.MenuBook,
                        label = stringResource(R.string.quick_actions_memory),
                        onClick = { onContext("memory") },
                        modifier = Modifier.weight(1f),
                    )
                    QuickActionRowItem(
                        icon = Icons.Outlined.Psychology,
                        label = stringResource(R.string.quick_actions_recall),
                        onClick = { onContext("recall") },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (onAttachMemory != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    QuickActionRowItem(
                        icon = Icons.Outlined.AttachFile,
                        label = stringResource(R.string.quick_actions_attach_memory),
                        onClick = onAttachMemory,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickActionRowItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconTint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
) {
    Row(
        modifier = modifier
            .sizeIn(minHeight = 48.dp)
            .clip(TeamilyShapes.xs)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label }
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = maxLines,
            overflow = overflow,
        )
    }
}

/** One tile in the Create grid of the quick actions sheet. */
private data class CreateTileSpec(
    val icon: ImageVector,
    @StringRes val labelRes: Int,
    val iconTint: Color,
    val kind: String,
    val isPro: Boolean = false,
)

@Composable
private fun QuickActionCreateTile(
    icon: ImageVector,
    label: String,
    iconTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isPro: Boolean = false,
) {
    Column(
        modifier = modifier
            .sizeIn(minHeight = 64.dp)
            .clip(TeamilyShapes.xs)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label }
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(28.dp),
            )
            if (isPro) {
                Surface(
                    shape = TeamilyShapes.xs,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 16.dp, y = (-4).dp),
                ) {
                    Text(
                        text = stringResource(R.string.quick_actions_pro),
                        style = DuaGenAITextStyles.kicker,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
