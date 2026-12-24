package ai.duagenai.design.feature.notifications.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.data.formatIsoTime
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.model.NotificationItem
import ai.duagenai.design.core.network.ApiError
import ai.duagenai.design.core.network.safeUserMessage
import ai.duagenai.design.core.ui.DuaCard
import ai.duagenai.design.core.ui.DuaChip
import ai.duagenai.design.core.ui.DuaDivider
import ai.duagenai.design.core.ui.DuaEmptyIcon
import ai.duagenai.design.core.ui.DuaEmptyState
import ai.duagenai.design.core.ui.DuaIconButton
import ai.duagenai.design.core.ui.DuaIcons
import ai.duagenai.design.core.ui.DuaLoadingIndicator
import ai.duagenai.design.core.ui.DuaStatusMessage
import ai.duagenai.design.core.ui.DuaTextButton
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Notifications inbox: back, title and mark-all-read,
 * All / Unread chips with the unread count, then Today and Earlier cards.
 * [load] is `GET /api/notifications`; [markRead] is
 * `PUT /api/notifications/{id}/read`, called for a tapped row and for each
 * unread row on mark-all-read. The rows turn read at once.
 * [openAction] gives what a tap on a row opens, or null when the notification
 * names no chat; a row that opens something shows a chevron. [markScope] must
 * outlive this screen when a tap leaves it, so the read call still finishes.
 */
@Composable
fun NotificationsInboxScreen(
    load: suspend () -> List<NotificationItem>,
    modifier: Modifier = Modifier,
    markRead: suspend (String) -> Boolean = { true },
    onBack: () -> Unit = {},
    today: String = utcToday(),
    openAction: (NotificationItem) -> (() -> Unit)? = { null },
    markScope: CoroutineScope = rememberCoroutineScope()
) {
    val scheme = MaterialTheme.colorScheme
    val space = LocalDuaGenAISpacing.current
    var items by remember { mutableStateOf<List<NotificationItem>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var reloads by remember { mutableIntStateOf(0) }
    var filter by rememberSaveable { mutableStateOf(NotificationFilter.All) }
    val snackbarHostState = remember { SnackbarHostState() }
    val snackbarScope = rememberCoroutineScope()
    val fallbackError = stringResource(R.string.space_notifications_error)
    val markReadFailed = stringResource(R.string.notifications_mark_read_failed)
    LaunchedEffect(reloads) {
        items = null
        error = null
        try {
            items = load()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d("NotificationsInboxScreen", "Failed to load notifications", e)
            error = e.safeUserMessage(fallbackError)
        }
    }

    fun markReadLocally(ids: Set<String>) {
        val currentItems = items ?: return
        val previousStatuses = currentItems
            .filter { it.id in ids }
            .associate { it.id to it.status }
        if (previousStatuses.isEmpty()) return
        items = currentItems.map { if (it.id in previousStatuses) it.copy(status = "read") else it }
        markScope.launch {
            val failedIds = mutableMapOf<String, String>()
            var failureMessage: String? = null
            for ((id, previousStatus) in previousStatuses) {
                val succeeded = try {
                    markRead(id)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (failureMessage == null) {
                        failureMessage = (e as? ApiError)?.userMessage?.takeIf { it.isNotBlank() } ?: markReadFailed
                    }
                    false
                }
                if (!succeeded) {
                    failedIds[id] = previousStatus
                    if (failureMessage == null) failureMessage = markReadFailed
                }
            }
            if (failedIds.isNotEmpty()) {
                items = items?.map { item ->
                    failedIds[item.id]?.let { previousStatus -> item.copy(status = previousStatus) } ?: item
                }
                val message = failureMessage ?: markReadFailed
                snackbarScope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(message)
                }
            }
        }
    }

    val list = items
    val unreadCount = list?.count { it.isUnread } ?: 0

    Box(
        modifier
            .fillMaxSize()
            .background(scheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("notifications_inbox")
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = space.lg, vertical = space.smd),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DuaIconButton(onClick = onBack, contentDescription = stringResource(R.string.back)) {
                    Icon(DuaIcons.Back, contentDescription = null)
                }
                Text(
                    stringResource(R.string.space_notifications_title),
                    style = DuaGenAITextStyles.innerTitle,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = space.s12)
                        .semantics { heading() }
                )
                DuaIconButton(
                    onClick = { list?.filter { it.isUnread }?.map { it.id }?.toSet()?.let(::markReadLocally) },
                    contentDescription = stringResource(R.string.notifications_mark_all_read_cd),
                    modifier = Modifier.testTag("notifications_mark_all")
                ) {
                    Icon(Icons.Filled.DoneAll, contentDescription = null)
                }
            }

            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = space.lg, vertical = space.xs),
                verticalArrangement = Arrangement.spacedBy(space.lg)
            ) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(space.smd)
                ) {
                    DuaChip(
                        label = stringResource(R.string.notifications_filter_all),
                        selected = filter == NotificationFilter.All,
                        onClick = { filter = NotificationFilter.All },
                        role = Role.RadioButton
                    )
                    DuaChip(
                        label = if (unreadCount > 0) {
                            stringResource(R.string.notifications_filter_unread_count, unreadCount)
                        } else {
                            stringResource(R.string.notifications_filter_unread)
                        },
                        selected = filter == NotificationFilter.Unread,
                        onClick = { filter = NotificationFilter.Unread },
                        role = Role.RadioButton,
                        modifier = Modifier.testTag("notifications_filter_unread")
                    )
                }

                when {
                    error != null -> Column(verticalArrangement = Arrangement.spacedBy(space.smd)) {
                        DuaStatusMessage(
                            text = error.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.error,
                            liveRegionMode = LiveRegionMode.Assertive
                        )
                        DuaTextButton(onClick = { reloads++ }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(stringResource(R.string.notifications_retry))
                        }
                    }

                    list == null -> Box(
                        Modifier.fillMaxWidth().padding(space.lg),
                        contentAlignment = Alignment.Center
                    ) {
                        DuaLoadingIndicator(contentDescription = stringResource(R.string.notifications_loading_cd))
                    }

                    else -> {
                        val shown = if (filter == NotificationFilter.Unread) list.filter { it.isUnread } else list
                        val (todayRows, earlierRows) = shown.partition { it.isFrom(today) }
                        if (shown.isEmpty()) {
                            DuaEmptyState(
                                title = stringResource(R.string.space_notifications_empty),
                                body = stringResource(R.string.space_notifications_empty_body),
                                icon = { DuaEmptyIcon(Icons.Outlined.Notifications) },
                                modifier = Modifier.testTag("notifications_empty")
                            )
                        }
                        listOf(R.string.notifications_today to todayRows, R.string.notifications_earlier to earlierRows)
                            .filter { it.second.isNotEmpty() }
                            .forEach { (label, rows) ->
                                Column(verticalArrangement = Arrangement.spacedBy(space.smd)) {
                                    Text(
                                        stringResource(label).uppercase(),
                                        style = DuaGenAITextStyles.eyebrow,
                                        color = scheme.onSurfaceVariant,
                                        modifier = Modifier
                                            .padding(horizontal = space.xs)
                                            .semantics { heading() }
                                    )
                                    DuaCard(Modifier.fillMaxWidth()) {
                                        Column {
                                            rows.forEachIndexed { index, item ->
                                                if (index > 0) DuaDivider()
                                                val open = openAction(item)
                                                NotificationRow(
                                                    item = item,
                                                    time = if (item.isFrom(today)) {
                                                        formatIsoTime(item.createdAt)
                                                    } else {
                                                        item.createdAt.take(
                                                            10
                                                        )
                                                    },
                                                    opens = open != null,
                                                    onClick = {
                                                        if (item.isUnread) markReadLocally(setOf(item.id))
                                                        open?.invoke()
                                                    }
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
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp)
        )
    }
}

@Composable
private fun NotificationRow(item: NotificationItem, time: String, opens: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val space = LocalDuaGenAISpacing.current
    val unread = item.isUnread
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = space.md, vertical = space.md)
            .testTag("notification_${item.id}"),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            Modifier
                .size(40.dp)
                .background(if (unread) scheme.primaryContainer else scheme.surfaceVariant, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Outlined.Notifications,
                contentDescription = null,
                tint = if (unread) teamilyPalette().accentText else scheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(Modifier.weight(1f).padding(start = space.md), verticalArrangement = Arrangement.spacedBy(space.xs)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    item.title,
                    style = DuaGenAITextStyles.pillLabel,
                    fontWeight = if (unread) FontWeight.SemiBold else FontWeight.Normal,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (time.isNotBlank()) {
                    Text(
                        time,
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = space.smd)
                    )
                }
                if (unread) {
                    val unreadCd = stringResource(R.string.notifications_unread_cd)
                    Box(
                        Modifier
                            .padding(start = space.xs)
                            .size(8.dp)
                            .background(scheme.primary, CircleShape)
                            .semantics { contentDescription = unreadCd }
                            .testTag("notification_unread_${item.id}")
                    )
                }
            }
            if (item.body.isNotBlank()) {
                Text(item.body, style = DuaGenAITextStyles.filterChip, color = scheme.onSurfaceVariant)
            }
        }
        if (opens) {
            Icon(
                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(start = space.xs)
                    .size(20.dp)
                    .align(Alignment.CenterVertically)
                    .testTag("notification_opens_${item.id}")
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun NotificationsInboxScreenPreview() {
    DuaGenAITheme(darkTheme = false) {
        NotificationsInboxScreen(
            load = {
                listOf(
                    NotificationItem("1", "Weekly design review", "Run finished.", "unread", "2026-12-07T09:00:00Z"),
                    NotificationItem("2", "Repo sync complete", "Indexed 42 files.", "read", "2026-12-05T09:00:00Z")
                )
            },
            today = "2026-12-07"
        )
    }
}
