package ai.duagenai.design.nav

import android.content.Context
import androidx.core.content.edit
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext

/** SharedPreferences file for UI choices that must outlive the process. */
internal const val LOCAL_UI_STATE_FILE = "dua_local_ui_state"

/** Account-scoped keys in [LOCAL_UI_STATE_FILE] that must be wiped on sign-out or account switch. */
internal val ACCOUNT_SCOPED_LOCAL_UI_KEYS = listOf("main_channel", "enabled_skills")

/** Removes all account-scoped keys from [LOCAL_UI_STATE_FILE]. */
internal fun clearAccountLocalUiState(context: Context) {
    val prefs = context.applicationContext.getSharedPreferences(LOCAL_UI_STATE_FILE, Context.MODE_PRIVATE)
    prefs.edit(commit = true) {
        ACCOUNT_SCOPED_LOCAL_UI_KEYS.forEach { remove(it) }
    }
}

/**
 * Like `rememberSaveable { mutableStateOf(default) }`, but the value also lives
 * in SharedPreferences, so it survives the app being closed and reopened (not
 * only rotation). Used for the device-local choices the NavHost used to lose on
 * every restart: connectors, channels, language, composer skills / MCP and the
 * agents the user made. Every read and write is guarded, a broken prefs file
 * falls back to [default].
 */
@Composable
internal fun rememberPersistedString(key: String, default: String): MutableState<String> {
    val context = LocalContext.current.applicationContext
    val prefs = remember(context) { context.getSharedPreferences(LOCAL_UI_STATE_FILE, Context.MODE_PRIVATE) }
    val state = rememberSaveable(key) {
        mutableStateOf(runCatching { prefs.getString(key, null) }.getOrNull() ?: default)
    }
    LaunchedEffect(key, state.value) {
        runCatching {
            prefs.edit {
                if (state.value == default) remove(key) else putString(key, state.value)
            }
        }
    }
    return state
}
