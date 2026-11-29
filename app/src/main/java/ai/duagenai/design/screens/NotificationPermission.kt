package ai.duagenai.design.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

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
