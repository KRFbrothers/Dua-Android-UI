package ai.duagenai.design.core.model

/**
 * The three theme choices, in the order the product model lists them.
 *
 * [label] is the exact string the Profile row's subtitle shows, so the row and
 * this screen can never disagree about what "System default" means.
 */
enum class ThemeMode(
    val label: String,
) {
    System("System default"),
    Light("Light"),
    Dark("Dark"),
}

/**
 * How dense chat text reads, in the order the Appearance screen lists them.
 *
 * [Balanced] is the chat as it is today. [Compact] tightens line height and
 * spacing for scanning code and builder replies; [Calm] loosens both and grows
 * the body a little for long reading. The sizes live in
 * `ReadingModeMetrics` (`core/designsystem/DuaGenAITheme.kt`).
 */
enum class ReadingMode {
    Compact,
    Balanced,
    Calm,
    ;

    companion object {
        /** The mode a fresh install, or an unknown stored value, reads as. */
        val Default = Balanced

        /** The stored name, or [Default] when it is missing or unknown. */
        fun fromStored(raw: String?): ReadingMode = entries.firstOrNull { it.name == raw } ?: Default
    }
}

/**
 * The three notification switches, in the order the product model lists them.
 *
 * [id] is the stable key the host persists against; [label] is what the row
 * shows. Keeping the id separate from the label means a copy change never
 * rewrites a stored preference.
 */
enum class NotificationSetting(
    val id: String,
    val label: String,
) {
    Push("push", "Push notifications"),
    TaskUpdates("task_updates", "Task updates"),
    WeeklySummary("weekly_summary", "Weekly summary"),
}

/** The default state: everything on except the weekly summary. */
val defaultNotificationState: Map<NotificationSetting, Boolean> =
    mapOf(
        NotificationSetting.Push to true,
        NotificationSetting.TaskUpdates to true,
        NotificationSetting.WeeklySummary to false,
    )
