package ai.duagenai.design.feature.notifications.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.NotificationItem
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Notifications inbox: Today / Earlier groups, unread filter, mark read, errors. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class NotificationsInboxScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val items = listOf(
        NotificationItem("n1", "Weekly design review", "Run finished.", "unread", "2026-12-07T09:15:00Z"),
        NotificationItem("n2", "Dua replied in Q3 Roadmap", "Drafted the timeline.", "read", "2026-12-07T08:00:00Z"),
        NotificationItem("n3", "Repo sync complete", "Indexed 42 files.", "unread", "2026-12-05T10:00:00Z"),
    )
    private val marked = mutableListOf<String>()

    private fun screen(load: suspend () -> List<NotificationItem> = { items }) {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                NotificationsInboxScreen(load = load, markRead = { marked += it; true }, today = "2026-12-07")
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun groupsTodayAndEarlierWithTheUnreadCount() {
        screen()
        compose.onNodeWithText("Today").assertIsDisplayed()
        compose.onNodeWithText("Unread · 2").assertIsDisplayed()
        compose.onNodeWithText("09:15").assertIsDisplayed()
        compose.onNodeWithText("Earlier").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("2026-12-05").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun unreadChipHidesReadRows() {
        screen()
        compose.onNodeWithTag("notifications_filter_unread").performClick()
        compose.onNodeWithText("Dua replied in Q3 Roadmap").assertDoesNotExist()
        compose.onNodeWithText("Weekly design review").assertIsDisplayed()
    }

    @Test
    fun tappingAndMarkAllMarkRowsRead() {
        screen()
        compose.onNodeWithTag("notification_n1").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("notification_unread_n1").assertDoesNotExist()
        assertEquals(listOf("n1"), marked)
        compose.onNodeWithTag("notifications_mark_all").performClick()
        compose.waitForIdle()
        assertEquals(listOf("n1", "n3"), marked)
        compose.onNodeWithText("Unread").assertIsDisplayed()
    }

    @Test
    fun aFailedLoadShowsRetry() {
        screen(load = { error("Server down") })
        compose.onNodeWithText("Server down").assertIsDisplayed()
        compose.onNodeWithText("Retry").assertIsDisplayed()
    }

    @Test
    fun helpersReadStatusAndDay() {
        assertTrue(items[0].isUnread)
        assertFalse(items[1].isUnread)
        assertTrue(items[0].isFrom("2026-12-07"))
        assertFalse(items[2].isFrom("2026-12-07"))
    }
}
