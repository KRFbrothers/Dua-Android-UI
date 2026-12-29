package ai.duagenai.design.core.ui

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.res.stringResource

/**
 * Text carried from ViewModels, UI events, or pure helpers to the UI layer without holding an
 * Android [Context]. Resolves to a localized [String] in Compose via [asString] or in a coroutine
 * via [asString] with a [Context].
 */
@Immutable
sealed interface UiText {
    /** Text supplied dynamically (for example, a server `ApiError.userMessage`). */
    @Immutable
    data class DynamicString(
        val value: String,
    ) : UiText

    /** A `strings.xml` resource ID with optional format arguments. */
    @Immutable
    data class StringResource(
        @StringRes val resId: Int,
        val args: List<Any> = emptyList(),
    ) : UiText {
        constructor(
            @StringRes resId: Int,
            firstArg: Any,
            vararg moreArgs: Any,
        ) :
            this(
                resId,
                buildList(1 + moreArgs.size) {
                    add(firstArg)
                    addAll(moreArgs)
                },
            )
    }

    @Composable
    fun asString(): String =
        when (this) {
            is DynamicString -> {
                value
            }

            is StringResource -> {
                if (args.isEmpty()) {
                    stringResource(resId)
                } else {
                    stringResource(resId, *args.toTypedArray())
                }
            }
        }

    fun asString(context: Context): String =
        when (this) {
            is DynamicString -> {
                value
            }

            is StringResource -> {
                if (args.isEmpty()) {
                    context.getString(resId)
                } else {
                    context.getString(resId, *args.toTypedArray())
                }
            }
        }
}
