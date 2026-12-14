package ai.duagenai.design.screens

import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.DuaAlertDialog
import ai.duagenai.design.core.designsystem.TeamilyShapes
import ai.duagenai.design.core.ui.DuaTextField
import ai.duagenai.design.R
import ai.duagenai.design.data.ARTIFACT_COMMENT_MAX
import ai.duagenai.design.data.ApiError
import ai.duagenai.design.data.ArtifactComment
import ai.duagenai.design.data.CircleProfile
import ai.duagenai.design.data.ConversationItem
import ai.duagenai.design.data.GroupMembers
import ai.duagenai.design.data.GroupMessage
import ai.duagenai.design.data.RemoteGroupsDataSource
import ai.duagenai.design.data.RemoteInvitesDataSource
import ai.duagenai.design.data.SharedArtifact
import ai.duagenai.design.data.SharedArtifactView
import ai.duagenai.design.core.ui.minTouchTarget
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.text.selection.SelectionContainer
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.teamilyPalette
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import ai.duagenai.design.core.ui.DuaIconButton
import ai.duagenai.design.core.ui.DuaSubScreenTopBar
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import ai.duagenai.design.core.ui.DuaButton

/** How often an open group checks for new messages (Phase 4 adds push). */
private const val GROUP_REFRESH_MS = 5_000L

/** Runs a best-effort suspend call without swallowing coroutine cancellation. */
private suspend inline fun <T> bestEffort(block: () -> T): T? = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}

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
    /** True while the group list is still loading: show progress, not "no groups". */
    loading: Boolean = false,
    /** Set when the list failed to load: show the message and a Retry button. */
    loadError: String? = null,
    onRetry: () -> Unit = {},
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
            DuaSubScreenTopBar(
                title = stringResource(R.string.friend_groups_title),
                onBack = onBack,
                backContentDescription = stringResource(R.string.friend_groups_back),
                action = {
                    DuaIconButton(
                        onClick = { creating = true },
                        contentDescription = stringResource(R.string.friend_groups_new),
                        modifier = Modifier.align(Alignment.CenterEnd).testTag("friend_groups_new"),
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null)
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            if (groups.isEmpty() && loading) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(spacing.gutter),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.md),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text(
                            text = stringResource(R.string.friend_groups_loading),
                            style = DuaGenAITextStyles.meta,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else if (groups.isEmpty() && loadError != null) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(spacing.gutter),
                        verticalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        Text(
                            text = loadError.ifBlank { stringResource(R.string.friend_groups_load_failed) },
                            style = DuaGenAITextStyles.meta,
                            color = MaterialTheme.colorScheme.error,
                        )
                        DuaButton(onClick = onRetry, modifier = Modifier.minTouchTarget()) {
                            Text(stringResource(R.string.action_retry))
                        }
                    }
                }
            } else if (groups.isEmpty()) {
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
        DuaAlertDialog(
            onDismissRequest = { if (!busy) creating = false },
            title = { Text(stringResource(R.string.friend_groups_new)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    DuaTextField(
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
                DuaButton(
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
                DuaButton(variant = DuaButtonVariant.Outline, enabled = !busy, onClick = { creating = false }) { Text(stringResource(R.string.action_cancel)) }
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
fun FriendsListScreen(
    dataSource: RemoteGroupsDataSource,
    signedIn: Boolean,
    onBack: () -> Unit,
    onOpenDm: (ConversationItem) -> Unit,
    onConversationSaved: () -> Unit = {},
) {
    val spacing = LocalDuaGenAISpacing.current
    val scope = rememberCoroutineScope()
    var friends by remember { mutableStateOf<List<CircleProfile>>(emptyList()) }
    var loading by remember { mutableStateOf(signedIn) }
    var busyUserId by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val dmFailedText = stringResource(R.string.friends_dm_failed)
    val loadFailedText = stringResource(R.string.friend_groups_load_failed)

    LaunchedEffect(signedIn) {
        if (!signedIn) {
            loading = false
            friends = emptyList()
            return@LaunchedEffect
        }
        loading = true
        error = null
        try {
            val myId = bestEffort { dataSource.accountId() }
            val circle = dataSource.circle()
            friends = if (myId != null) circle.filterNot { it.userId == myId } else circle
        } catch (e: CancellationException) {
            throw e
        } catch (e: ApiError) {
            error = e.userMessage
        } catch (_: Exception) {
            error = loadFailedText
        } finally {
            loading = false
        }
    }

    Scaffold(
        topBar = {
            DuaSubScreenTopBar(
                title = stringResource(R.string.friends_title),
                onBack = onBack,
                backContentDescription = stringResource(R.string.back),
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            item {
                Text(
                    text = stringResource(if (signedIn) R.string.friends_subtitle else R.string.friends_sign_in),
                    style = DuaGenAITextStyles.meta,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = spacing.gutter, vertical = spacing.sm),
                )
            }
            if (loading) {
                item {
                    Box(Modifier.fillMaxWidth().padding(spacing.gutter), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                    }
                }
            } else if (error != null) {
                item {
                    Text(
                        text = error.orEmpty(),
                        style = DuaGenAITextStyles.meta,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = spacing.gutter),
                    )
                }
            } else if (signedIn && friends.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.friends_empty),
                        style = DuaGenAITextStyles.meta,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = spacing.gutter),
                    )
                }
            }
            items(friends, key = { it.userId }) { friend ->
                val busy = busyUserId == friend.userId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clickable(enabled = !busy) {
                            busyUserId = friend.userId
                            error = null
                            scope.launch {
                                try {
                                    val dm = dataSource.openOrCreateDm(friend.userId)
                                    onConversationSaved()
                                    onOpenDm(dm.copy(title = friend.displayName.ifBlank { dm.title }))
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: ApiError) {
                                    error = e.userMessage
                                } catch (_: Exception) {
                                    error = dmFailedText
                                } finally {
                                    busyUserId = null
                                }
                            }
                        }
                        .padding(horizontal = spacing.gutter, vertical = spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.md),
                ) {
                    Icon(Icons.Outlined.Group, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = friend.displayName.ifBlank { friend.userId },
                        style = DuaGenAITextStyles.rowTitle,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = stringResource(R.string.friends_chat_action),
                        style = DuaGenAITextStyles.button,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FriendGroupScreen(
    conversationId: String,
    title: String,
    dataSource: RemoteGroupsDataSource,
    onBack: () -> Unit,
    /** After this account left the group. */
    onLeft: () -> Unit = onBack,
    isDirectMessage: Boolean = false,
    onOpenDm: ((ConversationItem) -> Unit)? = null,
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
    var currentTitle by rememberSaveable(conversationId) { mutableStateOf(title) }
    var showMembers by rememberSaveable { mutableStateOf(false) }
    // In-window panes, not dialogs: the group's shared artifacts, and one opened.
    var showShared by rememberSaveable { mutableStateOf(false) }
    var openShared by remember { mutableStateOf<SharedArtifact?>(null) }
    val listState = rememberLazyListState()
    val noConnection = stringResource(R.string.sign_in_no_connection)
    val youLabel = stringResource(R.string.friend_group_you)
    val someoneLabel = stringResource(R.string.friend_group_someone)
    val aiLabel = stringResource(R.string.friend_group_ai)

    suspend fun reload() {
        try {
            messages = dataSource.messages(conversationId)
            if (!isDirectMessage) {
                members = dataSource.members(conversationId)
            }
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
        bestEffort { dataSource.accountId() }?.let { me = it }
        bestEffort { dataSource.circle() }?.let { circle = it }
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

    fun back() {
        when {
            openShared != null -> openShared = null
            showShared -> showShared = false
            else -> onBack()
        }
    }
    BackHandler(enabled = showShared || openShared != null) { back() }

    Scaffold(
        topBar = {
            DuaSubScreenTopBar(
                title = currentTitle,
                onBack = ::back,
                backContentDescription = stringResource(R.string.friend_groups_back),
                action = {
                    if (!isDirectMessage) {
                        Row(
                            modifier = Modifier.align(Alignment.CenterEnd),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            DuaIconButton(
                                onClick = { showShared = true },
                                contentDescription = stringResource(R.string.friend_group_shared_artifacts),
                                modifier = Modifier.testTag("friend_group_shared"),
                            ) {
                                Icon(Icons.Outlined.Folder, contentDescription = null)
                            }
                            DuaIconButton(
                                onClick = { showMembers = true },
                                contentDescription = stringResource(R.string.friend_group_members),
                                modifier = Modifier.testTag("friend_group_members"),
                            ) {
                                Icon(Icons.Outlined.Group, contentDescription = null)
                            }
                        }
                    }
                },
            )
        },
    ) { padding ->
        val shownShared = openShared
        if (shownShared != null) {
            SharedArtifactPane(
                shared = shownShared,
                dataSource = dataSource,
                nameOf = ::nameOf,
                modifier = Modifier.fillMaxSize().padding(padding).imePadding(),
            )
            return@Scaffold
        }
        if (showShared) {
            SharedArtifactsPane(
                conversationId = conversationId,
                dataSource = dataSource,
                nameOf = ::nameOf,
                onOpen = { openShared = it },
                modifier = Modifier.fillMaxSize().padding(padding),
            )
            return@Scaffold
        }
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
                            shape = TeamilyShapes.lg,
                            color = if (mine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.widthIn(max = 320.dp),
                        ) {
                            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                if (!mine) {
                                    Text(sender, style = DuaGenAITextStyles.eyebrow, color = teamilyPalette().accentText)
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
                DuaTextField(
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

    if (showMembers && !isDirectMessage) {
        GroupMembersDialog(
            conversationId = conversationId,
            dataSource = dataSource,
            members = members,
            circle = circle,
            me = me,
            nameOf = ::nameOf,
            currentTitle = currentTitle,
            onRenamed = { updated -> currentTitle = updated },
            onChanged = { scope.launch { reload() } },
            onLeft = {
                showMembers = false
                onLeft()
            },
            onOpenDm = onOpenDm?.let { open ->
                { dm ->
                    showMembers = false
                    open(dm)
                }
            },
            onDismiss = { showMembers = false },
        )
    }
}

/**
 * Who is in the group. The owner can rename, invite, add/remove members,
 * or disband; a member can leave.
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
    currentTitle: String = "",
    onRenamed: (String) -> Unit = {},
    onOpenDm: ((ConversationItem) -> Unit)? = null,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var statusNotice by remember { mutableStateOf<String?>(null) }
    var titleDraft by rememberSaveable(conversationId, currentTitle) { mutableStateOf(currentTitle) }
    var confirmDisband by remember { mutableStateOf(false) }
    var selectedMemberId by remember { mutableStateOf<String?>(null) }
    val noConnection = stringResource(R.string.sign_in_no_connection)
    val inviteClipLabel = stringResource(R.string.friend_group_invite_external)
    val isOwner = members != null && me != null && members.ownerId == me
    val inGroup = members?.let { setOf(it.ownerId) + it.memberIds }.orEmpty()

    fun launchCall(action: suspend () -> Unit) {
        busy = true
        error = null
        statusNotice = null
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

    DuaAlertDialog(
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
                    if (isOwner) {
                        Text(
                            text = stringResource(R.string.friend_group_rename),
                            style = DuaGenAITextStyles.eyebrow,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        ) {
                            DuaTextField(
                                value = titleDraft,
                                onValueChange = { titleDraft = it.take(200) },
                                modifier = Modifier.weight(1f).testTag("friend_group_rename_field"),
                                placeholder = { Text(stringResource(R.string.friend_group_rename_hint)) },
                                singleLine = true,
                            )
                            TextButton(
                                enabled = !busy && titleDraft.trim().isNotEmpty() && titleDraft.trim() != currentTitle.trim(),
                                onClick = {
                                    val clean = titleDraft.trim()
                                    launchCall {
                                        val updated = dataSource.rename(conversationId, clean)
                                        onRenamed(updated.title)
                                        onChanged()
                                    }
                                },
                                modifier = Modifier.minTouchTarget().testTag("friend_group_rename_save"),
                            ) {
                                Text(stringResource(R.string.friend_group_save_name))
                            }
                        }
                    }
                    MemberRow(
                        name = nameOf(members.ownerId),
                        badge = stringResource(R.string.friend_group_owner_badge),
                        onClick = { selectedMemberId = members.ownerId },
                        modifier = Modifier.testTag("friend_group_member_${members.ownerId}"),
                    )
                    members.memberIds.forEach { userId ->
                        MemberRow(
                            name = nameOf(userId),
                            onClick = { selectedMemberId = userId },
                            modifier = Modifier.testTag("friend_group_member_$userId"),
                        ) {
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
                    if (isOwner) {
                        val inviteCopiedTemplate = stringResource(R.string.friend_group_invite_created)
                        DuaButton(
                            variant = DuaButtonVariant.Outline,
                            enabled = !busy,
                            onClick = {
                                launchCall {
                                    val created = RemoteInvitesDataSource().create()
                                    context.getSystemService(android.content.ClipboardManager::class.java)
                                        ?.setPrimaryClip(android.content.ClipData.newPlainText(inviteClipLabel, created.code))
                                    statusNotice = String.format(inviteCopiedTemplate, created.code)
                                }
                            },
                            modifier = Modifier.fillMaxWidth().minTouchTarget().testTag("friend_group_invite_external"),
                        ) { Text(stringResource(R.string.friend_group_invite_external)) }

                        DuaButton(
                            variant = DuaButtonVariant.Destructive,
                            enabled = !busy,
                            onClick = { confirmDisband = true },
                            modifier = Modifier.fillMaxWidth().minTouchTarget().testTag("friend_group_disband"),
                        ) { Text(stringResource(R.string.friend_group_disband)) }
                    }
                    if (!isOwner && me != null) {
                        DuaButton(
                            enabled = !busy,
                            onClick = {
                                launchCall {
                                    dataSource.removeMember(conversationId, me)
                                    onLeft()
                                }
                            },
                            modifier = Modifier.fillMaxWidth().minTouchTarget().testTag("friend_group_leave"),
                        ) { Text(stringResource(R.string.friend_group_leave)) }
                    }
                }
                statusNotice?.let { Text(it, style = DuaGenAITextStyles.meta, color = teamilyPalette().accentText) }
                error?.let { Text(it, style = DuaGenAITextStyles.meta, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            DuaButton(onClick = onDismiss) { Text(stringResource(R.string.friend_circle_done)) }
        },
    )

    if (confirmDisband) {
        DuaAlertDialog(
            onDismissRequest = { confirmDisband = false },
            title = { Text(stringResource(R.string.friend_group_disband_confirm_title)) },
            text = { Text(stringResource(R.string.friend_group_disband_confirm_body)) },
            confirmButton = {
                DuaButton(
                    variant = DuaButtonVariant.Destructive,
                    enabled = !busy,
                    onClick = {
                        confirmDisband = false
                        launchCall {
                            dataSource.disband(conversationId)
                            onLeft()
                        }
                    },
                    modifier = Modifier.testTag("friend_group_disband_confirm"),
                ) { Text(stringResource(R.string.friend_group_disband)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDisband = false }, modifier = Modifier.minTouchTarget()) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    val cardMemberId = selectedMemberId
    if (cardMemberId != null && members != null) {
        val cardIsOwner = cardMemberId == members.ownerId
        val cardName = nameOf(cardMemberId)
        val dmFailedText = stringResource(R.string.friend_group_member_dm_failed)
        DuaAlertDialog(
            onDismissRequest = { selectedMemberId = null },
            title = { Text(cardName) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    Text(
                        text = stringResource(
                            if (cardIsOwner) R.string.friend_group_member_owner_role else R.string.friend_group_member_role,
                        ),
                        style = DuaGenAITextStyles.snippet,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    error?.let {
                        Text(it, style = DuaGenAITextStyles.meta, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    if (isOwner && !cardIsOwner) {
                        TextButton(
                            enabled = !busy,
                            onClick = {
                                selectedMemberId = null
                                launchCall {
                                    dataSource.removeMember(conversationId, cardMemberId)
                                    onChanged()
                                }
                            },
                            modifier = Modifier.minTouchTarget(),
                        ) { Text(stringResource(R.string.friend_circle_remove)) }
                    }
                    if (onOpenDm != null && cardMemberId != me) {
                        DuaButton(
                            enabled = !busy,
                            onClick = {
                                busy = true
                                error = null
                                scope.launch {
                                    try {
                                        val dm = dataSource.openOrCreateDm(cardMemberId)
                                        selectedMemberId = null
                                        onOpenDm(dm.copy(title = cardName.ifBlank { dm.title }))
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (e: ApiError) {
                                        error = e.userMessage.ifBlank { dmFailedText }
                                    } catch (_: Exception) {
                                        error = dmFailedText
                                    } finally {
                                        busy = false
                                    }
                                }
                            },
                            modifier = Modifier.minTouchTarget().testTag("friend_group_member_message"),
                        ) { Text(stringResource(R.string.friend_group_member_message)) }
                    } else {
                        TextButton(
                            onClick = { selectedMemberId = null },
                            modifier = Modifier.minTouchTarget(),
                        ) { Text(stringResource(R.string.friend_circle_done)) }
                    }
                }
            },
        )
    }
}

@Composable
private fun MemberRow(
    name: String,
    modifier: Modifier = Modifier,
    badge: String? = null,
    onClick: (() -> Unit)? = null,
    action: @Composable () -> Unit = {},
) {
    val profileCd = if (onClick != null) stringResource(R.string.friend_group_member_profile_cd, name) else null
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .then(
                if (onClick != null) {
                    Modifier
                        .clickable(role = Role.Button, onClick = onClick)
                        .semantics { if (profileCd != null) contentDescription = profileCd }
                } else {
                    Modifier
                },
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(name, style = DuaGenAITextStyles.snippet, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        if (badge != null) {
            Text(badge, style = DuaGenAITextStyles.meta, color = teamilyPalette().accentText)
        }
        action()
    }
}

/** The artifacts shared into one group, newest share first. Tapping one opens it. */
@Composable
internal fun SharedArtifactsPane(
    conversationId: String,
    dataSource: RemoteGroupsDataSource,
    nameOf: (String?) -> String,
    onOpen: (SharedArtifact) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    var items by remember { mutableStateOf<List<SharedArtifact>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val noConnection = stringResource(R.string.sign_in_no_connection)
    LaunchedEffect(conversationId) {
        try {
            items = dataSource.groupArtifacts(conversationId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: ApiError) {
            error = e.userMessage
        } catch (e: Exception) {
            error = noConnection
        }
    }
    LazyColumn(modifier = modifier.testTag("friend_group_shared_list"), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        item {
            Text(
                text = stringResource(R.string.friend_group_shared_artifacts),
                style = DuaGenAITextStyles.eyebrow,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = spacing.gutter, vertical = spacing.sm),
            )
        }
        error?.let { message ->
            item { Text(message, style = DuaGenAITextStyles.meta, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = spacing.gutter)) }
        }
        val list = items
        if (list == null && error == null) {
            item { CircularProgressIndicator(Modifier.padding(spacing.gutter)) }
        } else if (list != null && list.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.friend_group_shared_empty),
                    style = DuaGenAITextStyles.meta,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(spacing.gutter),
                )
            }
        }
        items(list.orEmpty(), key = { "${it.ownerId}/${it.artifact.id}" }) { shared ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Button) { onOpen(shared) }
                    .padding(horizontal = spacing.gutter, vertical = spacing.sm)
                    .testTag("friend_group_shared_${shared.artifact.id}"),
            ) {
                Text(shared.artifact.title, style = DuaGenAITextStyles.rowTitle, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                Text(
                    text = stringResource(R.string.friend_group_shared_by, nameOf(shared.ownerId), shared.artifact.type),
                    style = DuaGenAITextStyles.meta,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** One shared artifact: its newest content (read-only) and the comments under it. */
@Composable
internal fun SharedArtifactPane(
    shared: SharedArtifact,
    dataSource: RemoteGroupsDataSource,
    nameOf: (String?) -> String,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalDuaGenAISpacing.current
    var view by remember { mutableStateOf<SharedArtifactView?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val noConnection = stringResource(R.string.sign_in_no_connection)
    LaunchedEffect(shared.ownerId, shared.artifact.id) {
        try {
            view = dataSource.viewArtifact(shared.artifact.id, shared.ownerId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: ApiError) {
            error = e.userMessage
        } catch (e: Exception) {
            error = noConnection
        }
    }
    Column(modifier.verticalScroll(rememberScrollState()).padding(horizontal = spacing.gutter, vertical = spacing.sm)) {
        Text(shared.artifact.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        Text(
            text = stringResource(R.string.friend_group_shared_by, nameOf(shared.ownerId), shared.artifact.type),
            style = DuaGenAITextStyles.meta,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        error?.let { Text(it, style = DuaGenAITextStyles.meta, color = MaterialTheme.colorScheme.error) }
        val shown = view
        if (shown == null && error == null) {
            CircularProgressIndicator(Modifier.padding(spacing.sm))
        } else if (shown != null) {
            Surface(
                shape = TeamilyShapes.md,
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(vertical = spacing.sm),
            ) {
                SelectionContainer {
                    Text(
                        text = shown.content?.takeIf { it.isNotBlank() } ?: stringResource(R.string.artifacts_content_empty),
                        style = DuaGenAITextStyles.snippet,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(spacing.sm).testTag("friend_group_shared_content"),
                    )
                }
            }
        }
        ArtifactCommentsSection(
            artifactId = shared.artifact.id,
            ownerId = shared.ownerId,
            viewerIsOwner = shared.mine,
            dataSource = dataSource,
            nameOf = nameOf,
        )
    }
}

/**
 * The owner's share controls inside the artifact sheet: one checkbox per
 * friend group (ticked = shared), then the comments on the artifact.
 */
@Composable
internal fun ArtifactSharePanel(
    artifactId: String,
    groups: List<ConversationItem>,
    dataSource: RemoteGroupsDataSource,
) {
    val scope = rememberCoroutineScope()
    var sharedInto by remember(artifactId) { mutableStateOf<Set<String>?>(null) }
    var circle by remember { mutableStateOf<List<CircleProfile>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val noConnection = stringResource(R.string.sign_in_no_connection)
    val youLabel = stringResource(R.string.friend_group_you)
    val someoneLabel = stringResource(R.string.friend_group_someone)
    LaunchedEffect(artifactId) {
        bestEffort { dataSource.circle() }?.let { circle = it }
        try {
            sharedInto = dataSource.artifactShares(artifactId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: ApiError) {
            error = e.userMessage
        } catch (e: Exception) {
            error = noConnection
        }
    }
    Column(Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.artifacts_share_title),
            style = DuaGenAITextStyles.rowTitle,
            color = MaterialTheme.colorScheme.onSurface,
        )
        error?.let { Text(it, style = DuaGenAITextStyles.meta, color = MaterialTheme.colorScheme.error) }
        val current = sharedInto
        groups.forEach { group ->
            val isShared = current?.contains(group.id) == true
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(enabled = current != null && !busy, role = Role.Checkbox) {
                        busy = true
                        error = null
                        scope.launch {
                            try {
                                if (isShared) dataSource.unshareArtifact(artifactId, group.id) else dataSource.shareArtifact(artifactId, group.id)
                                sharedInto = if (isShared) current.orEmpty() - group.id else current.orEmpty() + group.id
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
                    .testTag("artifact_share_${group.id}"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = isShared, onCheckedChange = null)
                Text(group.title, style = DuaGenAITextStyles.snippet, color = MaterialTheme.colorScheme.onSurface)
            }
        }
        ArtifactCommentsSection(
            artifactId = artifactId,
            ownerId = null,
            viewerIsOwner = true,
            dataSource = dataSource,
            nameOf = { id ->
                circle.firstOrNull { it.userId == id }?.displayName?.takeIf { it.isNotBlank() } ?: someoneLabel
            },
            mineLabel = youLabel,
        )
    }
}

/**
 * Comments on one artifact, oldest first, with a composer. The author deletes
 * their own comment; the artifact's owner ([viewerIsOwner]) deletes any.
 * [ownerId] null means the caller's own artifact.
 */
@Composable
internal fun ArtifactCommentsSection(
    artifactId: String,
    ownerId: String?,
    viewerIsOwner: Boolean,
    dataSource: RemoteGroupsDataSource,
    nameOf: (String?) -> String,
    mineLabel: String? = null,
) {
    val spacing = LocalDuaGenAISpacing.current
    val scope = rememberCoroutineScope()
    var comments by remember(artifactId, ownerId) { mutableStateOf<List<ArtifactComment>>(emptyList()) }
    var draft by rememberSaveable(artifactId) { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val noConnection = stringResource(R.string.sign_in_no_connection)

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

    LaunchedEffect(artifactId, ownerId) {
        try {
            comments = dataSource.artifactComments(artifactId, ownerId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: ApiError) {
            error = e.userMessage
        } catch (e: Exception) {
            error = noConnection
        }
    }

    Column(Modifier.fillMaxWidth().padding(top = spacing.sm), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        Text(
            text = stringResource(R.string.artifact_comments_title, comments.size),
            style = DuaGenAITextStyles.rowTitle,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (comments.isEmpty()) {
            Text(
                text = stringResource(R.string.artifact_comments_empty),
                style = DuaGenAITextStyles.meta,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        comments.forEach { comment ->
            Row(Modifier.fillMaxWidth().testTag("artifact_comment_${comment.id}"), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = if (comment.mine && mineLabel != null) mineLabel else nameOf(comment.authorId),
                        style = DuaGenAITextStyles.eyebrow,
                        color = teamilyPalette().accentText,
                    )
                    Text(comment.body, style = DuaGenAITextStyles.snippet, color = MaterialTheme.colorScheme.onSurface)
                }
                if (comment.mine || viewerIsOwner) {
                    IconButton(
                        enabled = !busy,
                        onClick = {
                            launchCall {
                                dataSource.deleteArtifactComment(artifactId, ownerId, comment.id)
                                comments = comments.filterNot { it.id == comment.id }
                            }
                        },
                        modifier = Modifier.minTouchTarget().testTag("artifact_comment_delete_${comment.id}"),
                    ) {
                        Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.artifact_comment_delete))
                    }
                }
            }
        }
        error?.let { Text(it, style = DuaGenAITextStyles.meta, color = MaterialTheme.colorScheme.error) }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            DuaTextField(
                value = draft,
                onValueChange = { draft = it.take(ARTIFACT_COMMENT_MAX) },
                modifier = Modifier.weight(1f).testTag("artifact_comment_composer"),
                placeholder = { Text(stringResource(R.string.artifact_comment_placeholder)) },
                maxLines = 4,
            )
            IconButton(
                enabled = !busy && draft.isNotBlank(),
                onClick = {
                    val text = draft.trim()
                    launchCall {
                        comments = comments + dataSource.addArtifactComment(artifactId, ownerId, text)
                        draft = ""
                    }
                },
                modifier = Modifier.minTouchTarget().testTag("artifact_comment_send"),
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = stringResource(R.string.artifact_comment_send))
            }
        }
    }
}
