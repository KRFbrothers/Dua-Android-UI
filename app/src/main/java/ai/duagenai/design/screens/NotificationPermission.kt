package ai.duagenai.design.screens

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import ai.duagenai.design.feature.settings.ui.SettingsScreen
import ai.duagenai.design.feature.settings.ui.NotificationsScreen

/**
 * The `POST_NOTIFICATIONS` runtime grant, as one reusable hook.
 *
 * Why this file exists: `NotificationsScreen` persists three switches to
 * DataStore, but on Android 13 (API 33) and above the system drops every
 * notification until `POST_NOTIFICATIONS` is granted at runtime. Before this,
 * the permission was not even declared in `AndroidManifest.xml`, so the
 * switches saved a preference and nothing could ever be delivered.
 *
 * It lives here rather than inline in `SettingsScreen.kt` because that file is
 * already ~1,700 lines and the grant is a self-contained concern with its own
 * API-33 branch. `SettingsScreen.kt` calls [rememberNotificationPermission] and
 * nothing else changes.
 *
 * Below API 33 the permission does not exist, so [NotificationPermissionState.granted]
 * is true from the start and [NotificationPermissionState.request] is a no-op.
 * That keeps the call site free of version checks.
 */
@Composable
fun rememberNotificationPermission(): NotificationPermissionState {
    val context = LocalContext.current

    // True on API < 33 (no such permission) or when already granted.
    var granted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }

    // rememberSaveable so a rotation does not re-prompt. Android stops showing
    // the dialog after two denials, so a third launch would be a silent no-op
    // that still looks like the app is nagging.
    var asked by rememberSaveable { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { result -> granted = result }

    return NotificationPermissionState(
        granted = granted,
        request = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !granted && !asked) {
                asked = true
                launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        },
    )
}

/**
 * What [rememberNotificationPermission] returns.
 *
 * [granted] is the current answer, and is true on API < 33 where the permission
 * does not exist. [request] asks at most once per screen visit and is safe to
 * call unconditionally.
 */
class NotificationPermissionState(
    val granted: Boolean,
    val request: () -> Unit,
)

/**
 * Asks for the notification grant once, when the screen that controls
 * notifications opens.
 *
 * A separate composable rather than a `LaunchedEffect` at the call site so the
 * "ask on arrival" decision is stated once, next to the hook it belongs to.
 */
@Composable
fun RequestNotificationPermissionOnOpen(state: NotificationPermissionState) {
    LaunchedEffect(Unit) { state.request() }
}

/**
 * The `RECORD_AUDIO` runtime grant, as one reusable hook for Voice Live.
 *
 * Keeps [RuntimePermissionState.granted] in sync when the user returns from
 * system Settings (`ON_RESUME`), exposes an explicit [RuntimePermissionState.request]
 * for button taps, and guards the initial arrival prompt with `rememberSaveable`
 * so rotations do not nag the user.
 */
@Composable
fun rememberAudioPermission(): AudioPermissionState =
    rememberRuntimePermission(Manifest.permission.RECORD_AUDIO)

/**
 * The `CAMERA` runtime grant for Voice Live's camera vision mode. Asked only
 * when the user taps the camera toggle, never on arrival.
 */
@Composable
fun rememberCameraPermission(): RuntimePermissionState =
    rememberRuntimePermission(Manifest.permission.CAMERA)

@Composable
private fun rememberRuntimePermission(permission: String): RuntimePermissionState {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var granted by remember {
        mutableStateOf(
            context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED,
        )
    }
    var denied by rememberSaveable { mutableStateOf(false) }
    var askedOnOpen by rememberSaveable { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val nowGranted = context.checkSelfPermission(permission) ==
                    PackageManager.PERMISSION_GRANTED
                granted = nowGranted
                if (nowGranted) denied = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { result ->
        granted = result
        denied = !result
    }

    return RuntimePermissionState(
        granted = granted,
        denied = denied,
        request = {
            if (!granted) {
                askedOnOpen = true
                launcher.launch(permission)
            }
        },
        requestIfUnasked = {
            if (!granted && !askedOnOpen) {
                askedOnOpen = true
                launcher.launch(permission)
            }
        },
        openSettings = {
            val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(intent)
            } catch (_: ActivityNotFoundException) {
                // No Settings activity available (e.g., stripped test/OEM environment).
            }
        },
    )
}

/**
 * What [rememberAudioPermission] and [rememberCameraPermission] return.
 */
class RuntimePermissionState(
    val granted: Boolean,
    val denied: Boolean,
    val request: () -> Unit,
    val requestIfUnasked: () -> Unit,
    val openSettings: () -> Unit,
)

/** The original name, kept so existing callers compile unchanged. */
typealias AudioPermissionState = RuntimePermissionState

/**
 * Requests `RECORD_AUDIO` once when Voice Live opens if not yet granted.
 */
@Composable
fun RequestAudioPermissionOnOpen(state: AudioPermissionState) {
    LaunchedEffect(Unit) { state.requestIfUnasked() }
}
