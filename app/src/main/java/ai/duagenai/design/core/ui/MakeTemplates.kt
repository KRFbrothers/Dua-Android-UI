package ai.duagenai.design.core.ui

import ai.duagenai.design.R
import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector

/** One starter template on the Make screen and in the Space "+" sheet: its title, one line about it, and the chat prompt it opens. */
data class MakeTemplate(
    val id: String,
    val icon: ImageVector,
    @StringRes val titleRes: Int,
    @StringRes val bodyRes: Int,
    @StringRes val promptRes: Int,
)

val MakeTemplates =
    listOf(
        MakeTemplate(
            "weekly_plan",
            DuaIcons.Calendar,
            R.string.make_template_weekly_title,
            R.string.make_template_weekly_body,
            R.string.make_template_weekly_prompt,
        ),
        MakeTemplate(
            "meeting_brief",
            DuaIcons.Users,
            R.string.make_template_meeting_title,
            R.string.make_template_meeting_body,
            R.string.make_template_meeting_prompt,
        ),
        MakeTemplate(
            "trip_itinerary",
            DuaIcons.MapPin,
            R.string.make_template_trip_title,
            R.string.make_template_trip_body,
            R.string.make_template_trip_prompt,
        ),
    )
