package ai.duagenai.design.nav

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.edit
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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
 * agents the user made. Every read and write is guarded off the main thread; a
 * broken prefs file falls back to [default].
 */
@Composable
internal fun rememberPersistedString(
    key: String,
    default: String,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
): MutableState<String> {
    val context = LocalContext.current.applicationContext
    val backingState = rememberSaveable(key) { mutableStateOf(default) }
    val hasHydrated = rememberSaveable(key) { mutableStateOf(false) }
    val dirtyBeforeHydration = rememberSaveable(key) { mutableStateOf(false) }
    val lastPersisted = rememberSaveable(key) { mutableStateOf<String?>(null) }

    LaunchedEffect(key, context, ioDispatcher) {
        if (hasHydrated.value) return@LaunchedEffect
        val stored =
            withContext(ioDispatcher) {
                runCatching {
                    context
                        .getSharedPreferences(LOCAL_UI_STATE_FILE, Context.MODE_PRIVATE)
                        .getString(key, null)
                }.getOrNull()
            }
        val diskValue = stored ?: default
        lastPersisted.value = diskValue
        if (!dirtyBeforeHydration.value) {
            backingState.value = diskValue
        }
        hasHydrated.value = true
    }

    LaunchedEffect(key, context, ioDispatcher, hasHydrated.value, backingState.value) {
        if (!hasHydrated.value) return@LaunchedEffect
        val targetValue = backingState.value
        if (targetValue == lastPersisted.value) return@LaunchedEffect
        val persisted =
            withContext(ioDispatcher) {
                runCatching {
                    val prefs = context.getSharedPreferences(LOCAL_UI_STATE_FILE, Context.MODE_PRIVATE)
                    prefs.edit {
                        if (targetValue == default) remove(key) else putString(key, targetValue)
                    }
                }.isSuccess
            }
        if (persisted) {
            lastPersisted.value = targetValue
        }
    }

    return remember(key, backingState, hasHydrated, dirtyBeforeHydration) {
        object : MutableState<String> {
            override var value: String
                get() = backingState.value
                set(newValue) {
                    if (!hasHydrated.value) {
                        dirtyBeforeHydration.value = true
                    }
                    backingState.value = newValue
                }

            override fun component1(): String = value

            override fun component2(): (String) -> Unit = { value = it }
        }
    }
}
