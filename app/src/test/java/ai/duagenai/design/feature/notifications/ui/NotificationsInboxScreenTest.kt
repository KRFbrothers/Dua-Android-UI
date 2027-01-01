package ai.duagenai.design.feature.notifications.ui

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.model.ConversationItem
import ai.duagenai.design.core.model.NotificationItem
import ai.duagenai.design.feature.notifications.navigation.notificationChat
import ai.duagenai.design.nav.DuaNavKey
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.util.Date
import java.util.TimeZone

/** Notifications inbox: Today / Earlier groups, unread filter, mark read, errors. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class NotificationsInboxScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val items =
        listOf(
            NotificationItem("n1", "Weekly design review", "Run finished.", "unread", "2026-12-07T09:15:00Z"),
            NotificationItem(
                "n2",
                "Dua replied in Q3 Roadmap",
                "Drafted the timeline.",
                "read",
                "2026-12-07T08:00:00Z",
            ),
            NotificationItem("n3", "Repo sync complete", "Indexed 42 files.", "unread", "2026-12-05T10:00:00Z"),
        )
    private val marked = mutableListOf<String>()

    private val utc = TimeZone.getTimeZone("UTC")
    private val ist = TimeZone.getTimeZone("Asia/Kolkata")

    private fun screen(
        load: suspend () -> List<NotificationItem> = { items },
        zone: TimeZone = utc,
        today: String = "2026-12-07",
    ) {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                NotificationsInboxScreen(
                    load = load,
                    markRead = {
                        marked += it
                        true
                    },
                    zone = zone,
                    today = today,
                )
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun groupsTodayAndEarlierWithTheUnreadCount() {
        screen()
        compose.onNodeWithText("TODAY").assertIsDisplayed()
        compose.onNodeWithText("Unread · 2").assertIsDisplayed()
        compose.onNodeWithText("9:15 AM").assertIsDisplayed()
        compose.onNodeWithText("EARLIER").performScrollTo().assertIsDisplayed()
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
        compose.onNodeWithText("Could not load notifications.").assertIsDisplayed()
        compose.onNodeWithText("Server down").assertDoesNotExist()
        compose.onNodeWithText("Retry").assertIsDisplayed()
    }

    @Test
    fun helpersReadStatusAndDay() {
        assertTrue(items[0].isUnread)
        assertFalse(items[1].isUnread)
        assertTrue(items[0].isFrom("2026-12-07", utc))
        assertFalse(items[2].isFrom("2026-12-07", utc))
    }

    @Test
    fun istEarlyMorningBoundaryGroupsPreviousUtcDayAsTodayAndFormatsLocalTime() {
        // 2026-12-07T20:00:00Z == 2026-12-08 01:30 AM IST (inside 00:00–05:30 IST window).
        val nowAt0130Ist = Date(1796673600000L)
        val todayIst = localToday(now = nowAt0130Ist, zone = ist)
        assertEquals("2026-12-08", todayIst)

        // 2026-12-07T19:30:00Z == 2026-12-08 01:00 AM IST -> Today in IST, previous day in UTC.
        val earlyMorningIst =
            NotificationItem("n_ist_today", "Midnight summary", "Done.", "unread", "2026-12-07T19:30:00Z")
        // 2026-12-07T18:00:00Z == 2026-12-07 11:30 PM IST -> Earlier in IST, same day in UTC.
        val lateNightIst =
            NotificationItem("n_ist_earlier", "Late report", "Done.", "read", "2026-12-07T18:00:00Z")
        // 2026-12-05T19:30:00Z == 2026-12-06 01:00 AM IST -> Earlier date shifts to 2026-12-06 in IST.
        val earlierUtcCrossDay =
            NotificationItem("n_ist_older", "Older sync", "Done.", "read", "2026-12-05T19:30:00Z")

        assertTrue(earlyMorningIst.isFrom(todayIst, ist))
        assertFalse(lateNightIst.isFrom(todayIst, ist))
        assertFalse(earlierUtcCrossDay.isFrom(todayIst, ist))

        assertEquals("1:00 AM", formatNotificationTime(earlyMorningIst.createdAt, isToday = true, zone = ist))
        assertEquals("2026-12-07", formatNotificationTime(lateNightIst.createdAt, isToday = false, zone = ist))
        assertEquals("2026-12-06", formatNotificationTime(earlierUtcCrossDay.createdAt, isToday = false, zone = ist))
    }

    @Test
    fun inboxRendersIstLocalClockAndTodayGroupingBetweenMidnightAnd0530Ist() {
        val nowAt0130Ist = Date(1796673600000L) // 2026-12-07T20:00:00Z == 2026-12-08 01:30 AM IST
        val todayIst = localToday(now = nowAt0130Ist, zone = ist)
        val boundaryItems =
            listOf(
                NotificationItem("n1", "Early IST alert", "Ran at 1 AM IST.", "unread", "2026-12-07T19:30:00Z"),
                NotificationItem("n2", "Late IST alert", "Ran at 11:30 PM IST.", "read", "2026-12-07T18:00:00Z"),
            )
        screen(load = { boundaryItems }, zone = ist, today = todayIst)

        compose.onNodeWithText("TODAY").assertIsDisplayed()
        compose.onNodeWithText("1:00 AM").assertIsDisplayed()
        compose.onNodeWithText("19:30").assertDoesNotExist()
        compose.onNodeWithText("EARLIER").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("2026-12-07").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun tappingARowThatNamesAChatMarksItReadAndOpensIt() {
        val opened = mutableListOf<String>()
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                NotificationsInboxScreen(
                    load = { items },
                    markRead = {
                        marked += it
                        true
                    },
                    today = "2026-12-07",
                    openAction = { item -> if (item.id == "n1") ({ opened += item.id }) else null },
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("notification_opens_n1", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("notification_opens_n2", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("notification_n1").performClick()
        compose.waitForIdle()
        assertEquals(listOf("n1"), opened)
        assertEquals(listOf("n1"), marked)
    }

    /** Until the owner reads it, the backend stores the delivery state, not "unread". */
    @Test
    fun aDeliveredNotificationIsUnreadUntilItIsRead() {
        listOf("sent", "pending", "failed").forEach { assertTrue(it, items[0].copy(status = it).isUnread) }
        assertFalse(items[0].copy(status = "read").isUnread)
    }

    @Test
    fun aNotificationOpensItsOwnChat() {
        val id = "11111111-2222-3333-4444-555555555555"
        val run = items[0].copy(conversationId = id, agentId = "dua-ai")
        val chats = listOf(ConversationItem(id = id, title = "Email checker"))
        assertEquals(DuaNavKey.Chat("dua-$id", "Email checker"), notificationChat(run, chats))
        assertEquals("dua-$id", notificationChat(run, emptyList())?.chatId)
        assertEquals(DuaNavKey.Chat(id, "Email checker"), notificationChat(run.copy(agentId = "a1"), chats))
        assertNull(notificationChat(run.copy(conversationId = null), chats))
        assertNull(notificationChat(run.copy(conversationId = "../x"), chats))
    }

    @Test
    fun failedMarkReadFalseRevertsUnreadStatusAndShowsSnackbar() {
        val sentItem = NotificationItem("n1", "Weekly design review", "Run finished.", "sent", "2026-12-07T09:15:00Z")
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                NotificationsInboxScreen(
                    load = { listOf(sentItem) },
                    markRead = { false },
                    today = "2026-12-07",
                )
            }
        }
        compose.waitForIdle()

        compose.onNodeWithTag("notification_n1").performClick()
        compose.waitForIdle()

        compose.onNodeWithTag("notification_unread_n1", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Unread · 1").assertIsDisplayed()
        compose.onNodeWithText("Could not update notification. Try again.").assertIsDisplayed()
    }

    @Test
    fun failedMarkReadExceptionRevertsUnreadStatusAndShowsSnackbar() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                NotificationsInboxScreen(
                    load = { items },
                    markRead = { throw IllegalStateException("offline") },
                    today = "2026-12-07",
                )
            }
        }
        compose.waitForIdle()

        compose.onNodeWithTag("notification_n1").performClick()
        compose.waitForIdle()

        compose.onNodeWithTag("notification_unread_n1", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Unread · 2").assertIsDisplayed()
        compose.onNodeWithText("Could not update notification. Try again.").assertIsDisplayed()
    }

    @Test
    fun markAllReadPartialFailureRevertsOnlyFailedItemsAndShowsSnackbar() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                NotificationsInboxScreen(
                    load = { items },
                    markRead = { id -> id == "n1" },
                    today = "2026-12-07",
                )
            }
        }
        compose.waitForIdle()

        compose.onNodeWithTag("notifications_mark_all").performClick()
        compose.waitForIdle()

        compose.onNodeWithTag("notification_unread_n1", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("notification_unread_n3", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Unread · 1").assertIsDisplayed()
        compose.onNodeWithText("Could not update notification. Try again.").assertIsDisplayed()
    }

    @Test
    fun markReadCancellationExceptionIsNotSwallowedAsErrorSnackbar() {
        val markScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        try {
            compose.setContent {
                DuaGenAITheme(darkTheme = false) {
                    NotificationsInboxScreen(
                        load = { items },
                        markRead = { throw CancellationException("cancelled") },
                        today = "2026-12-07",
                        markScope = markScope,
                    )
                }
            }
            compose.waitForIdle()

            compose.onNodeWithTag("notification_n1").performClick()
            compose.waitForIdle()

            compose.onNodeWithText("Could not update notification. Try again.").assertDoesNotExist()
        } finally {
            markScope.cancel()
        }
    }
}
