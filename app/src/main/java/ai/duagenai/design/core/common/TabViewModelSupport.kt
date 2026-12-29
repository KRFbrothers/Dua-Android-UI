package ai.duagenai.design.core.common

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras

/** [SavedStateHandle] when there is one, else an in-memory map. */
internal class Handle(
    private val handle: SavedStateHandle?,
) {
    private val local = HashMap<String, Any?>()

    @Suppress("UNCHECKED_CAST")
    operator fun <T> get(key: String): T? = if (handle != null) handle[key] else local[key] as T?

    operator fun <T> set(
        key: String,
        value: T?,
    ) {
        if (handle != null) handle[key] = value else local[key] = value
    }
}

internal fun CreationExtras.savedStateOrNull(): SavedStateHandle? =
    try {
        createSavedStateHandle()
    } catch (_: IllegalArgumentException) {
        null
    } catch (_: IllegalStateException) {
        null
    }
