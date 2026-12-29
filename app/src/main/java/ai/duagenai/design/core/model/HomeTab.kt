package ai.duagenai.design.core.model

import ai.duagenai.design.R
import androidx.annotation.StringRes

/**
 * The home destinations (owner decision 28 Dec 2026): the dock capsule holds
 * Chats ([Dua]), Agents chats ([Chats]) and [Space]; the dock circle is
 * [Computers]; [Managed] (Agents) is the robot button in the Agents chats top
 * bar, not a dock tab. The Everything Hub opens from the Sidebar.
 */
enum class HomeTab(
    @param:StringRes val labelRes: Int,
) {
    /** The Dua AI home (greeting, composer), labelled "Chats". Same route as [Chats]; the mode tells them apart. */
    Dua(R.string.home_tab_dua),

    /** The agent chats list, labelled "Agents chats". */
    Chats(R.string.home_tab_chats),

    /** Space, with its Canvases and Memory panes; its route is still `artifacts`. */
    Space(R.string.home_tab_space),

    /** The owner's linked computers: the dock's circle. */
    Computers(R.string.dua_bar_computers),

    /** The Agents screen, opened from the Agents chats top bar's robot button. */
    Managed(R.string.home_tab_agents),
}
