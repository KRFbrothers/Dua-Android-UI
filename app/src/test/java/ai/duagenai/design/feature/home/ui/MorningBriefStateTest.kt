package ai.duagenai.design.feature.home.ui

import ai.duagenai.design.core.model.LatestMorningBrief
import ai.duagenai.design.core.model.MorningBriefStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class MorningBriefStateTest {

    @Test
    fun missingBriefIsNoneYet() {
        assertEquals(MorningBriefState.NoneYet, resolveMorningBriefState(null))
    }

    @Test
    fun failedStatusIsFailed() {
        val brief = LatestMorningBrief(text = "failed", status = MorningBriefStatus.Failed)

        assertEquals(MorningBriefState.Failed, resolveMorningBriefState(brief))
    }

    @Test
    fun blankBriefIsNoneYet() {
        val brief = LatestMorningBrief(text = "  ", status = MorningBriefStatus.Ok)

        assertEquals(MorningBriefState.NoneYet, resolveMorningBriefState(brief))
    }

    @Test
    fun readyBriefIsTrimmedAndKeepsItsTimestamp() {
        val brief = LatestMorningBrief(
            text = "  A real morning brief  ",
            status = MorningBriefStatus.Ok,
            createdAt = "  2026-12-16T05:30:00Z  ",
        )

        assertEquals(
            MorningBriefState.Ready("A real morning brief", "2026-12-16T05:30:00Z"),
            resolveMorningBriefState(brief),
        )
    }
}