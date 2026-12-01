package ai.duagenai.design.screens

import ai.duagenai.design.R
import ai.duagenai.design.data.ApiError
import ai.duagenai.design.data.CircleProfile
import ai.duagenai.design.data.ConversationItem
import ai.duagenai.design.data.GroupMembers
import ai.duagenai.design.data.GroupMessage
import ai.duagenai.design.data.RemoteGroupsDataSource
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** How often an open group checks for new messages (Phase 4 adds push). */
private const val GROUP_REFRESH_MS = 5_000L

/**
 * Settings → Friend groups: the friend groups this account owns or was added
 * to, and a button to start a new one.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FriendGroupsScreen(
    groups: List<ConversationItem>,
    onBack: () -> Unit,
    onOpenGroup: (ConversationItem) -> Unit,
    /** Creates the group on the server and returns it, or throws. */
    onCreateGroup: suspend (String) -> ConversationItem,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scope = rememberCoroutineScope()
    var creating by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val failedText = stringResource(R.string.friend_groups_create_failed)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.friend_groups_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.friend_groups_back))
                    }
                },
                actions = {
                    IconButton(onClick = { creating = true }, modifier = Modifier.testTag("friend_groups_new")) {
                        Icon(Icons.Outlined.Add, contentDescription = stringResource(R.string.friend_groups_new))
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            if (groups.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.friend_groups_empty),
                        style = DuaGenAITextStyles.meta,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(spacing.gutter),
                    )
                }
            }
            items(groups, key = { it.id }) { group ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clickable(role = Role.Button) { onOpenGroup(group) }
                        .padding(horizontal = spacing.gutter),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.Group, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(Modifier.padding(start = spacing.md).weight(1f)) {
                        Text(group.title, style = DuaGenAITextStyles.rowTitle, color = MaterialTheme.colorScheme.onSurface)
                        Text(
                            text = group.lastMessagePreview.ifBlank {
                                stringResource(if (group.mine) R.string.friend_groups_yours else R.string.friend_groups_shared)
                            },
                            style = DuaGenAITextStyles.snippet,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }

    if (creating) {
        AlertDialog(
            onDismissRequest = { if (!busy) creating = false },
            title = { Text(stringResource(R.string.friend_groups_new)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = {
                            name = it.take(200)
                            error = null
                        },
                        singleLine = true,
                        enabled = !busy,
                        label = { Text(stringResource(R.string.friend_groups_name_label)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    error?.let { Text(it, style = DuaGenAITextStyles.meta, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !busy && name.isNotBlank(),
                    onClick = {
                        busy = true
                        scope.launch {
                            try {
                                val group = onCreateGroup(name.trim())
                                creating = false
                                name = ""
                                onOpenGroup(group)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: ApiError) {
                                error = e.userMessage
                            } catch (e: Exception) {
                                error = failedText
                            } finally {
                                busy = false
                            }
                        }
                    },
                ) { Text(stringResource(R.string.friend_groups_create)) }
            },
            dismissButton = {
                TextButton(enabled = !busy, onClick = { creating = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

/**
 * A friend group: everyone's messages with the sender's name, a composer, and
 * the members sheet. It reloads every [GROUP_REFRESH_MS] while open.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FriendGroupScreen(
    conversationId: String,
    title: String,
    dataSource: RemoteGroupsDataSource,
    onBack: () -> Unit,
    /** After this account left the group. */
    onLeft: () -> Unit = onBack,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scope = rememberCoroutineScope()
    var messages by remember { mutableStateOf<List<GroupMessage>>(emptyList()) }
    var members by remember { mutableStateOf<GroupMembers?>(null) }
    var circle by remember { mutableStateOf<List<CircleProfile>>(emptyList()) }
    var me by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var draft by rememberSaveable { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var showMembers by rememberSaveable { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val noConnection = stringResource(R.string.sign_in_no_connection)
    val youLabel = stringResource(R.string.friend_group_you)
    val someoneLabel = stringResource(R.string.friend_group_someone)
    val aiLabel = stringResource(R.string.friend_group_ai)

    suspend fun reload() {
        try {
            messages = dataSource.messages(conversationId)
            members = dataSource.members(conversationId)
            error = null
        } catch (e: CancellationException) {
            throw e
        } catch (e: ApiError) {
            error = e.userMessage
        } catch (e: Exception) {
            error = noConnection
        }
    }

    LaunchedEffect(conversationId) {
        runCatching { me = dataSource.accountId() }
        runCatching { circle = dataSource.circle() }
        while (true) {
            reload()
            delay(GROUP_REFRESH_MS)
        }
    }
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }

    fun nameOf(userId: String?): String {
        val id = userId ?: members?.ownerId
        if (id != null && id == me) return youLabel
        return circle.firstOrNull { it.userId == id }?.displayName?.takeIf { it.isNotBlank() } ?: someoneLabel
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.friend_groups_back))
                    }
                },
                actions = {
                    IconButton(onClick = { showMembers = true }, modifier = Modifier.testTag("friend_group_members")) {
                        Icon(Icons.Outlined.Group, contentDescription = stringResource(R.string.friend_group_members))
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding()) {
            error?.let {
                Text(
                    text = it,
                    style = DuaGenAITextStyles.meta,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = spacing.gutter, vertical = spacing.sm),
                )
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                if (messages.isEmpty() && error == null) {
                    item {
                        Text(
                            text = stringResource(R.string.friend_group_empty),
                            style = DuaGenAITextStyles.meta,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(spacing.gutter),
                        )
                    }
                }
                items(messages, key = { it.id }) { message ->
                    val mine = message.role == "user" && (message.senderId ?: members?.ownerId) == me
                    val sender = if (message.role == "user") nameOf(message.senderId) else aiLabel
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = spacing.gutter),
                        contentAlignment = if (mine) Alignment.CenterEnd else Alignment.CenterStart,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (mine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.widthIn(max = 320.dp),
                        ) {
                            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                if (!mine) {
                                    Text(sender, style = DuaGenAITextStyles.eyebrow, color = MaterialTheme.colorScheme.primary)
                                }
                                Text(message.content, style = DuaGenAITextStyles.snippet, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(4000) },
                    modifier = Modifier.weight(1f).testTag("friend_group_composer"),
                    placeholder = { Text(stringResource(R.string.friend_group_placeholder)) },
                    maxLines = 4,
                )
                IconButton(
                    enabled = !sending && draft.isNotBlank(),
                    onClick = {
                        val text = draft.trim()
                        sending = true
                        scope.launch {
                            try {
                                val sent = dataSource.send(conversationId, text)
                                messages = messages + sent
                                draft = ""
                                error = null
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: ApiError) {
                                error = e.userMessage
                            } catch (e: Exception) {
                                error = noConnection
                            } finally {
                                sending = false
                            }
                        }
                    },
                    modifier = Modifier.testTag("friend_group_send"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = stringResource(R.string.friend_group_send))
                }
            }
        }
    }

    if (showMembers) {
        GroupMembersDialog(
            conversationId = conversationId,
            dataSource = dataSource,
            members = members,
            circle = circle,
            me = me,
            nameOf = ::nameOf,
            onChanged = { scope.launch { reload() } },
            onLeft = {
                showMembers = false
                onLeft()
            },
            onDismiss = { showMembers = false },
        )
    }
}

/**
 * Who is in the group. The owner can add anyone from the friend circle and
 * remove members; a member can leave.
 */
@Composable
internal fun GroupMembersDialog(
    conversationId: String,
    dataSource: RemoteGroupsDataSource,
    members: GroupMembers?,
    circle: List<CircleProfile>,
    me: String?,
    nameOf: (String?) -> String,
    onChanged: () -> Unit,
    onLeft: () -> Unit,
    onDismiss: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val noConnection = stringResource(R.string.sign_in_no_connection)
    val isOwner = members != null && me != null && members.ownerId == me
    val inGroup = members?.let { setOf(it.ownerId) + it.memberIds }.orEmpty()

    fun launchCall(action: suspend () -> Unit) {
        busy = true
        error = null
        scope.launch {
            try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiError) {
                error = e.userMessage
            } catch (e: Exception) {
                error = noConnection
            } finally {
                busy = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.friend_group_members)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                if (members == null) {
                    CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
                } else {
                    MemberRow(name = nameOf(members.ownerId), badge = stringResource(R.string.friend_group_owner_badge))
                    members.memberIds.forEach { userId ->
                        MemberRow(name = nameOf(userId)) {
                            if (isOwner) {
                                TextButton(enabled = !busy, onClick = {
                                    launchCall {
                                        dataSource.removeMember(conversationId, userId)
                                        onChanged()
                                    }
                                }) { Text(stringResource(R.string.friend_circle_remove)) }
                            }
                        }
                    }
                    val addable = circle.filter { it.userId !in inGroup }
                    if (isOwner && addable.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.friend_group_add_title),
                            style = DuaGenAITextStyles.eyebrow,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        addable.forEach { person ->
                            MemberRow(name = person.displayName.ifBlank { nameOf(person.userId) }) {
                                TextButton(
                                    enabled = !busy,
                                    onClick = {
                                        launchCall {
                                            dataSource.addMember(conversationId, person.userId)
                                            onChanged()
                                        }
                                    },
                                    modifier = Modifier.testTag("friend_group_add_${person.userId}"),
                                ) { Text(stringResource(R.string.friend_group_add)) }
                            }
                        }
                    }
                    if (!isOwner && me != null) {
                        Button(
                            enabled = !busy,
                            onClick = {
                                launchCall {
                                    dataSource.removeMember(conversationId, me)
                                    onLeft()
                                }
                            },
                            modifier = Modifier.fillMaxWidth().testTag("friend_group_leave"),
                        ) { Text(stringResource(R.string.friend_group_leave)) }
                    }
                }
                error?.let { Text(it, style = DuaGenAITextStyles.meta, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.friend_circle_done)) }
        },
    )
}

@Composable
private fun MemberRow(name: String, badge: String? = null, action: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(name, style = DuaGenAITextStyles.snippet, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        if (badge != null) {
            Text(badge, style = DuaGenAITextStyles.meta, color = MaterialTheme.colorScheme.primary)
        }
        action()
    }
}
