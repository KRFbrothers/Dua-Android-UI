package ai.duagenai.design.screens

import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.ui.DuaFeatures
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Meeting Notes: the sample is labelled, items check off, play toggles, Ask Dua fires. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class MeetingNotesScreenTest {

    // These tests exercise parts hidden for now in the app (owner decision 14 Dec 2026),
    // so every hidden part is shown here; DuaFeaturesTest checks the app defaults.
    @Before
    fun showHiddenParts() = DuaFeatures.showAllForTests()

    @After
    fun resetHiddenParts() = DuaFeatures.resetForTests()

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val asked = mutableListOf<MeetingNote>()

    private fun screen() {
        compose.setContent {
            DuaGenAITheme(darkTheme = false) {
                MeetingNotesScreen(note = sampleMeetingNote, onAskDua = { asked += it })
            }
        }
    }

    @Test
    fun showsTheLabelledSampleAndTogglesPlayAndItems() {
        screen()
        compose.onNodeWithText("Weekly Design & Release Sync").assertIsDisplayed()
        compose.onNodeWithText("Sample").assertIsDisplayed()

        compose.onNodeWithContentDescription("Play recording").performClick()
        compose.onNodeWithContentDescription("Pause recording").assertExists()

        compose.onNodeWithTag("meeting_action_a1").performScrollTo().assertIsOff().performClick()
        compose.onNodeWithTag("meeting_action_a1").assertIsOn()
        compose.onNodeWithTag("meeting_action_a3").performScrollTo().assertIsOn()
    }

    @Test
    fun askDuaPassesTheMeeting() {
        screen()
        compose.onNodeWithTag("meeting_ask_dua").performClick()
        assertEquals(listOf(sampleMeetingNote), asked)
    }

    @Test
    fun clockFormatsMinutesAndSeconds() {
        assertEquals("4:12", meetingClock(252))
        assertEquals("24:00", meetingClock(1440))
    }

    @Test
    fun meetingNoteFromTranscriptExtractsHighlightsAndActionItems() {
        val parsed = meetingNoteFromTranscript(
            transcript = "Design is frozen today. We should share the build with testers. Fix the audio timer before release.",
            durationSeconds = 90,
            title = "Recorded Meeting",
            meta = "Recorded · 1:30",
            audioPath = "/tmp/m1.m4a",
        )
        assertEquals(3, parsed.highlights.size)
        assertEquals(listOf("We should share the build with testers", "Fix the audio timer before release"), parsed.actionItems.map { it.text })
        assertEquals("/tmp/m1.m4a", parsed.audioPath)
        assertEquals(false, parsed.isSample)
    }
}
