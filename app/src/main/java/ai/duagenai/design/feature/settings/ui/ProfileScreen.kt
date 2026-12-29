package ai.duagenai.design.feature.settings.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.ui.DuaAlertDialog
import ai.duagenai.design.core.ui.DuaAvatar
import ai.duagenai.design.core.ui.DuaButton
import ai.duagenai.design.core.ui.DuaButtonVariant
import ai.duagenai.design.core.ui.DuaIcons
import ai.duagenai.design.core.ui.DuaSheet
import ai.duagenai.design.core.ui.DuaSubScreenTopBar
import ai.duagenai.design.core.ui.DuaTextField
import ai.duagenai.design.core.ui.SegmentedItemPosition
import ai.duagenai.design.core.ui.SettingsRow
import android.Manifest
import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

// ---------------------------------------------------------------------------
// Profile & shared Settings rows
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    modifier: Modifier = Modifier,
    photoPath: String? = null,
    photoVersion: Long = 0L,
    displayName: String = "",
    about: String = "",
    username: String = "",
    phone: String = "",
    links: String = "",
    onBack: () -> Unit = {},
    onPhotoChosen: (Bitmap) -> Unit = {},
    /**
     * A Photo Picker result. The caller decodes and saves it off the main
     * thread (SettingsStore.saveProfilePhotoFromUri) and returns false when
     * the image could not be read.
     */
    onPhotoUriChosen: suspend (Uri) -> Boolean = { true },
    onClearPhoto: () -> Unit = {},
    hasLook: Boolean = false,
    onSaveName: (String) -> Unit = {},
    onSaveAbout: (String) -> Unit = {},
    onSaveUsername: (String) -> Unit = {},
    onSavePhone: (String) -> Unit = {},
    onSaveLinks: (String) -> Unit = {},
    location: String = "",
    gender: String = "",
    tags: String = "",
    onSaveLocation: (String) -> Unit = {},
    onSaveGender: (String) -> Unit = {},
    onSaveTags: (String) -> Unit = {},
    /** Drives the plan pill only (FREE vs PRO). Sign in lives on Settings. */
    signedIn: Boolean = false,
    chatCount: Int = 128,
    agentCount: Int = 4,
    artifactCount: Int = 37,
    onOpenChats: () -> Unit = {},
    onOpenAgents: () -> Unit = {},
    onOpenArtifacts: () -> Unit = {},
    /** The app's bottom dock. The nav host passes the shared [HomeBottomNav]. */
    bottomBar: @Composable () -> Unit = {},
) {
    val spacing = LocalDuaGenAISpacing.current
    val colors = DuaGenAITheme.colors
    val context = LocalContext.current
    var showPictureSheet by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val cameraDeniedMsg = stringResource(R.string.profile_camera_denied)
    val cameraMissingMsg = stringResource(R.string.profile_camera_unavailable)
    val photoFailedMsg = stringResource(R.string.profile_photo_failed)

    fun toast(msg: String) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(msg)
        }
    }

    val photoLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.TakePicturePreview(),
        ) { bitmap ->
            if (bitmap != null) {
                onPhotoChosen(bitmap)
                showPictureSheet = false
            }
        }
    val permissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission(),
        ) { granted ->
            if (!granted) {
                toast(cameraDeniedMsg)
                return@rememberLauncherForActivityResult
            }
            try {
                photoLauncher.launch(null)
            } catch (_: ActivityNotFoundException) {
                toast(cameraMissingMsg)
            }
        }
    val galleryLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.PickVisualMedia(),
        ) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            showPictureSheet = false
            scope.launch {
                if (!onPhotoUriChosen(uri)) toast(photoFailedMsg)
            }
        }

    fun launchCamera() {
        val granted =
            context.checkSelfPermission(Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        if (!granted) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
            return
        }
        try {
            photoLauncher.launch(null)
        } catch (_: ActivityNotFoundException) {
            toast(cameraMissingMsg)
        }
    }

    val notSet = stringResource(R.string.profile_not_set)
    val reserveUsername = stringResource(R.string.profile_reserve_username)

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = bottomBar,
        topBar = {
            DuaSubScreenTopBar(
                title = stringResource(R.string.profile_title),
                onBack = onBack,
            )
        },
    ) { inner ->
        LazyColumn(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(inner),
            contentPadding =
                PaddingValues(
                    start = spacing.gutter,
                    end = spacing.gutter,
                    bottom = spacing.xxl,
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            item {
                Box(
                    modifier =
                        Modifier
                            .padding(top = spacing.md)
                            .size(148.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    DuaAvatar(
                        photoPath = photoPath,
                        photoVersion = photoVersion,
                        size = 120.dp,
                        contentDescription =
                            if (photoPath != null) {
                                stringResource(R.string.profile_photo_cd)
                            } else {
                                stringResource(R.string.profile_avatar_cd)
                            },
                    )
                    SmallFloatingActionButton(
                        onClick = { showPictureSheet = true },
                        modifier = Modifier.align(Alignment.BottomEnd),
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ) {
                        Icon(
                            DuaIcons.Camera,
                            contentDescription = stringResource(R.string.profile_change_picture),
                        )
                    }
                }
            }
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    val nameValue = displayName.ifBlank { notSet }
                    SettingsRow(
                        title = stringResource(R.string.profile_field_name),
                        subtitle = nameValue,
                        icon = DuaIcons.User,
                        onClick = { editing = "name" },
                        position = SegmentedItemPosition.First,
                    )
                    SettingsRow(
                        title = stringResource(R.string.profile_field_about),
                        subtitle = about.ifBlank { notSet },
                        icon = DuaIcons.Info,
                        onClick = { editing = "about" },
                        position = SegmentedItemPosition.Middle,
                    )
                    val usernameEmpty = username.isBlank()
                    SettingsRow(
                        title = stringResource(R.string.profile_field_username),
                        subtitle = if (usernameEmpty) reserveUsername else username,
                        icon = DuaIcons.AtSign,
                        onClick = { editing = "username" },
                        subtitleColor =
                            if (usernameEmpty) {
                                teamilyPalette().accentText
                            } else {
                                Color.Unspecified
                            },
                        position = SegmentedItemPosition.Middle,
                    )
                    SettingsRow(
                        title = stringResource(R.string.profile_field_phone),
                        subtitle = phone.ifBlank { notSet },
                        icon = DuaIcons.Phone,
                        onClick = { editing = "phone" },
                        position = SegmentedItemPosition.Middle,
                    )
                    SettingsRow(
                        title = stringResource(R.string.profile_field_links),
                        subtitle = links.ifBlank { notSet },
                        icon = DuaIcons.Link,
                        onClick = { editing = "links" },
                        position = SegmentedItemPosition.Middle,
                    )
                    SettingsRow(
                        title = stringResource(R.string.profile_field_location),
                        subtitle = location.ifBlank { notSet },
                        icon = DuaIcons.MapPin,
                        onClick = { editing = "location" },
                        position = SegmentedItemPosition.Middle,
                    )
                    SettingsRow(
                        title = stringResource(R.string.profile_field_gender),
                        subtitle = gender.ifBlank { notSet },
                        icon = DuaIcons.User,
                        onClick = { editing = "gender" },
                        position = SegmentedItemPosition.Middle,
                    )
                    SettingsRow(
                        title = stringResource(R.string.profile_field_tags),
                        subtitle = tags.ifBlank { stringResource(R.string.profile_tags_hint) },
                        icon = DuaIcons.Tag,
                        onClick = { editing = "tags" },
                        position = SegmentedItemPosition.Last,
                    )
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.md)) {
                    StatTile(
                        chatCount.toString(),
                        stringResource(R.string.profile_stat_chats),
                        Modifier.weight(1f),
                        onOpenChats,
                    )
                    StatTile(
                        agentCount.toString(),
                        stringResource(R.string.profile_stat_agents),
                        Modifier.weight(1f),
                        onOpenAgents,
                    )
                    StatTile(
                        artifactCount.toString(),
                        stringResource(R.string.profile_stat_artifacts),
                        Modifier.weight(1f),
                        onOpenArtifacts,
                    )
                }
            }
        }
    }

    if (showPictureSheet) {
        ProfilePictureSheet(
            hasPhoto = photoPath != null || hasLook,
            onDismiss = { showPictureSheet = false },
            onCamera = { launchCamera() },
            onGallery = {
                galleryLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                )
            },
            onDelete = {
                onClearPhoto()
                showPictureSheet = false
            },
        )
    }

    val field = editing
    if (field != null) {
        val (title, value, type, save) =
            when (field) {
                "about" -> {
                    FieldEdit(
                        stringResource(R.string.profile_field_about),
                        about,
                        KeyboardType.Text,
                        onSaveAbout,
                    )
                }

                "username" -> {
                    FieldEdit(
                        stringResource(R.string.profile_field_username),
                        username,
                        KeyboardType.Text,
                        onSaveUsername,
                    )
                }

                "phone" -> {
                    FieldEdit(
                        stringResource(R.string.profile_field_phone),
                        phone,
                        KeyboardType.Phone,
                        onSavePhone,
                    )
                }

                "links" -> {
                    FieldEdit(
                        stringResource(R.string.profile_field_links),
                        links,
                        KeyboardType.Uri,
                        onSaveLinks,
                    )
                }

                "location" -> {
                    FieldEdit(
                        stringResource(R.string.profile_field_location),
                        location,
                        KeyboardType.Text,
                        onSaveLocation,
                    )
                }

                "gender" -> {
                    FieldEdit(
                        stringResource(R.string.profile_field_gender),
                        gender,
                        KeyboardType.Text,
                        onSaveGender,
                    )
                }

                "tags" -> {
                    FieldEdit(
                        stringResource(R.string.profile_field_tags),
                        tags,
                        KeyboardType.Text,
                        onSaveTags,
                    )
                }

                else -> {
                    FieldEdit(
                        stringResource(R.string.profile_field_name),
                        displayName,
                        KeyboardType.Text,
                        onSaveName,
                    )
                }
            }
        ProfileFieldDialog(
            title = title,
            initial = value,
            keyboardType = type,
            onDismiss = { editing = null },
            onSave = { next ->
                save(next)
                editing = null
            },
        )
    }
}

private data class FieldEdit(
    val title: String,
    val value: String,
    val keyboardType: KeyboardType,
    val save: (String) -> Unit,
)

@Composable
internal fun ProfileFieldInput(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    DuaTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth().testTag("profile_field_input"),
        singleLine = true,
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
    )
}

@Composable
private fun ProfileFieldDialog(
    title: String,
    initial: String,
    keyboardType: KeyboardType,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var text by rememberSaveable(initial) { mutableStateOf(initial) }
    DuaAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            ProfileFieldInput(
                label = title,
                value = text,
                onValueChange = { text = it },
                keyboardType = keyboardType,
            )
        },
        confirmButton = {
            DuaButton(onClick = { onSave(text) }) {
                Text(stringResource(R.string.profile_save))
            }
        },
        dismissButton = {
            DuaButton(variant = DuaButtonVariant.Outline, onClick = onDismiss) {
                Text(stringResource(R.string.profile_cancel))
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ProfilePictureSheet(
    hasPhoto: Boolean,
    onDismiss: () -> Unit,
    onCamera: () -> Unit,
    onGallery: () -> Unit,
    onDelete: () -> Unit,
) {
    val spacing = LocalDuaGenAISpacing.current
    DuaSheet(
        onDismissRequest = onDismiss,
        sheetState =
            rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            ),
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = null,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = spacing.xxl),
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(
                        DuaIcons.X,
                        contentDescription = stringResource(R.string.profile_picture_close),
                    )
                }
                Text(
                    text = stringResource(R.string.profile_picture_sheet_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                )
                IconButton(onClick = onDelete, enabled = hasPhoto) {
                    Icon(
                        DuaIcons.Trash2,
                        contentDescription = stringResource(R.string.profile_picture_delete),
                    )
                }
            }
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.gutter),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                SettingsRow(
                    title = stringResource(R.string.profile_picture_camera),
                    subtitle = " ",
                    icon = DuaIcons.Camera,
                    onClick = onCamera,
                    position = SegmentedItemPosition.First,
                )
                SettingsRow(
                    title = stringResource(R.string.profile_picture_gallery),
                    subtitle = " ",
                    icon = DuaIcons.Image,
                    onClick = onGallery,
                    position = SegmentedItemPosition.Last,
                )
            }
        }
    }
}

@Composable
private fun StatTile(
    number: String,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
) {
    val spacing = LocalDuaGenAISpacing.current
    Surface(
        modifier = modifier.clickable(role = Role.Button, onClick = onClick),
        shape = DuaGenAITheme.shapes.statTile,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier.padding(vertical = spacing.md),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = number,
                style = DuaGenAITextStyles.statNumber,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = label,
                style = DuaGenAITextStyles.kicker,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
