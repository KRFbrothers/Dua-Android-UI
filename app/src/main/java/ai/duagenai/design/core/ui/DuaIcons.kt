package ai.duagenai.design.core.ui

import ai.duagenai.design.R
import androidx.annotation.DrawableRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Search
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Single source of truth for shared UI icons in Dua Gen AI.
 *
 * Defaults to Material [Icons.Outlined] (with `AutoMirrored` variants for
 * directional glyphs) so navigation bars, headers, sheets and controls share
 * one consistent stroke weight across the app. Filled variants are reserved
 * for active/selected toggle states.
 *
 * The lowercase [DrawableRes] values are the Dua Warm vector drawables: render them with
 * `Icon(painterResource(DuaIcons.<name>), ...)` and a theme-role tint.
 */
object DuaIcons {
    val Add: ImageVector = Icons.Outlined.Add
    val Back: ImageVector = Icons.AutoMirrored.Outlined.ArrowBack
    val Close: ImageVector = Icons.Outlined.Close
    val ChevronDown: ImageVector = Icons.Outlined.KeyboardArrowDown
    val Send: ImageVector = Icons.AutoMirrored.Outlined.Send
    val Search: ImageVector = Icons.Outlined.Search
    val History: ImageVector = Icons.Outlined.History
    val MoreHoriz: ImageVector = Icons.Outlined.MoreHoriz

    // --- UI Controls (11) ---
    @DrawableRes val artifacts: Int = R.drawable.ic_dua_artifacts
    @DrawableRes val code: Int = R.drawable.ic_dua_code
    @DrawableRes val edit: Int = R.drawable.ic_dua_edit
    @DrawableRes val file: Int = R.drawable.ic_dua_file
    @DrawableRes val globe: Int = R.drawable.ic_dua_globe
    @DrawableRes val otherSignIn: Int = R.drawable.ic_dua_ic_other_sign_in
    @DrawableRes val passkey: Int = R.drawable.ic_dua_ic_passkey
    @DrawableRes val microphone: Int = R.drawable.ic_dua_microphone
    @DrawableRes val microphoneSlash: Int = R.drawable.ic_dua_microphone_slash
    @DrawableRes val pauseFilled: Int = R.drawable.ic_dua_pause_filled
    @DrawableRes val playFilled: Int = R.drawable.ic_dua_play_filled

    // --- Action Glyphs (3) ---
    @DrawableRes val answer: Int = R.drawable.ic_dua_answer
    @DrawableRes val answerVideo: Int = R.drawable.ic_dua_answer_video
    @DrawableRes val decline: Int = R.drawable.ic_dua_decline

    // --- Brand Mark (light #182B23 / drawable-night #F7F9F7) ---
    @DrawableRes val headerMark: Int = R.drawable.ic_dua_header_mark

    // --- Topic & Channel Icons (32) ---
    @DrawableRes val topicAllChannels: Int = R.drawable.ic_dua_topic_all_channels
    @DrawableRes val topicBag: Int = R.drawable.ic_dua_topic_bag
    @DrawableRes val topicBolt: Int = R.drawable.ic_dua_topic_bolt
    @DrawableRes val topicBook: Int = R.drawable.ic_dua_topic_book
    @DrawableRes val topicBox: Int = R.drawable.ic_dua_topic_box
    @DrawableRes val topicBriefcase: Int = R.drawable.ic_dua_topic_briefcase
    @DrawableRes val topicCalendar: Int = R.drawable.ic_dua_topic_calendar
    @DrawableRes val topicCar: Int = R.drawable.ic_dua_topic_car
    @DrawableRes val topicChart: Int = R.drawable.ic_dua_topic_chart
    @DrawableRes val topicChecklist: Int = R.drawable.ic_dua_topic_checklist
    @DrawableRes val topicCodeWindow: Int = R.drawable.ic_dua_topic_code_window
    @DrawableRes val topicDollarSign: Int = R.drawable.ic_dua_topic_dollar_sign
    @DrawableRes val topicEditOutline: Int = R.drawable.ic_dua_topic_edit_outline
    @DrawableRes val topicEmail: Int = R.drawable.ic_dua_topic_email
    @DrawableRes val topicFolder: Int = R.drawable.ic_dua_topic_folder
    @DrawableRes val topicFood: Int = R.drawable.ic_dua_topic_food
    @DrawableRes val topicGift: Int = R.drawable.ic_dua_topic_gift
    @DrawableRes val topicGlobeOutline: Int = R.drawable.ic_dua_topic_globe_outline
    @DrawableRes val topicHeart: Int = R.drawable.ic_dua_topic_heart
    @DrawableRes val topicHome: Int = R.drawable.ic_dua_topic_home
    @DrawableRes val topicMascot: Int = R.drawable.ic_dua_topic_mascot
    @DrawableRes val topicMegaphone: Int = R.drawable.ic_dua_topic_megaphone
    @DrawableRes val topicMovieCamera: Int = R.drawable.ic_dua_topic_movie_camera
    @DrawableRes val topicMusic: Int = R.drawable.ic_dua_topic_music
    @DrawableRes val topicPalette: Int = R.drawable.ic_dua_topic_palette
    @DrawableRes val topicPeople: Int = R.drawable.ic_dua_topic_people
    @DrawableRes val topicPlane: Int = R.drawable.ic_dua_topic_plane
    @DrawableRes val topicScales: Int = R.drawable.ic_dua_topic_scales
    @DrawableRes val topicSearch: Int = R.drawable.ic_dua_topic_search
    @DrawableRes val topicSlides: Int = R.drawable.ic_dua_topic_slides
    @DrawableRes val topicSprout: Int = R.drawable.ic_dua_topic_sprout
    @DrawableRes val topicStethoscope: Int = R.drawable.ic_dua_topic_stethoscope

    // --- Connector Logos (9; preserve brand colors with Color.Unspecified; tint Linear/Notion in dark mode) ---
    @DrawableRes val connectorChrome: Int = R.drawable.ic_dua_connector_chrome
    @DrawableRes val connectorGmail: Int = R.drawable.ic_dua_connector_gmail
    @DrawableRes val connectorGoogleCalendar: Int = R.drawable.ic_dua_connector_google_calendar
    @DrawableRes val connectorGoogleDrive: Int = R.drawable.ic_dua_connector_google_drive
    @DrawableRes val connectorLinear: Int = R.drawable.ic_dua_connector_linear
    @DrawableRes val connectorSalesforce: Int = R.drawable.ic_dua_connector_salesforce
    @DrawableRes val connectorNotion: Int = R.drawable.ic_dua_connector_notion
    @DrawableRes val connectorOutlook: Int = R.drawable.ic_dua_connector_outlook
    @DrawableRes val connectorSlack: Int = R.drawable.ic_dua_connector_slack
}
