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
