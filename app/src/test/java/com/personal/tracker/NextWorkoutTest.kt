package com.personal.tracker

import com.personal.tracker.data.WeightMeaning.BODYWEIGHT
import com.personal.tracker.data.WeightMeaning.STACK
import com.personal.tracker.data.WeightMeaning.TOTAL
import com.personal.tracker.domain.*
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class NextWorkoutTest {
    private val days = listOf("Push", "Pull", "Legs")
    private fun draft(last: List<SetDraft>, today: List<SetDraft> = emptyList(), gap: Boolean = false) =
        nextDraft(last, today, STACK, 5.0, 8, gap)

    @Test fun followsSplitOrder() {
        assertEquals("Pull", nextDay(days, "Push"))
        assertEquals("Push", nextDay(days, "Legs"))
        assertEquals("Push", nextDay(days, null))
        assertNull(nextDay(emptyList<String>(), null))
    }

    @Test fun longGapStartsAtFourteenDays() {
        val today = LocalDate.of(2027, 1, 4)
        assertFalse(isAfterLongGap(today.minusDays(13), today))
        assertTrue(isAfterLongGap(today.minusDays(14), today))
        assertFalse(isAfterLongGap(null, today))
    }

    @Test fun lighterWeightsAreOnesTheMachineHas() {
        assertEquals(35.0, lighter(40.0, 5.0), 0.0)
        assertEquals(10.0, lighter(12.5, 2.5), 0.0)
        assertEquals(5.0, lighter(5.0, 5.0), 0.0)
        assertEquals(2.5, lighter(2.5, 5.0), 0.0)
    }

    @Test fun prefillFollowsLastSessionSetBySet() {
        val last = listOf(SetDraft(20.0, 10), SetDraft(25.0, 8))
        assertEquals(last[0], draft(last))
        assertEquals(last[1], draft(last, listOf(SetDraft(20.0, 9))))
        assertEquals(last[1], draft(last, listOf(SetDraft(20.0, 10), SetDraft(25.0, 8))))
    }

    @Test fun prefillFollowsTodayOnceTheWeightChanges() {
        val last = listOf(SetDraft(20.0, 10), SetDraft(20.0, 10))
        assertEquals(SetDraft(25.0, 7), draft(last, listOf(SetDraft(25.0, 7))))
    }

    @Test fun prefillIsLighterAfterLongGap() =
        assertEquals(SetDraft(35.0, 10), draft(listOf(SetDraft(40.0, 10)), gap = true))

    @Test fun firstEverSetUsesDefaults() {
        assertEquals(SetDraft(5.0, 8), draft(emptyList()))
        assertEquals(SetDraft(null, 8), nextDraft(emptyList(), emptyList(), BODYWEIGHT, 5.0, 8, false))
        assertEquals(SetDraft(20.0, 5), nextDraft(emptyList(), emptyList(), TOTAL, 5.0, 5, false, firstKg = 20.0))
    }

    @Test fun bestSetIsHeaviestThenMostReps() {
        assertEquals(SetDraft(25.0, 9), bestSet(listOf(SetDraft(20.0, 15), SetDraft(25.0, 8), SetDraft(25.0, 9))))
        assertEquals(SetDraft(null, 20), bestSet(listOf(SetDraft(null, 12), SetDraft(null, 20))))
    }

    @Test fun recordsKeepWeightMeaningsApart() {
        val found = records(listOf(
            SessionSets("2026-12-20", STACK, listOf(SetDraft(40.0, 12))),
            SessionSets("2026-12-17", STACK, emptyList()),
            SessionSets("2026-12-15", BODYWEIGHT, listOf(SetDraft(null, 15))),
        ))
        assertEquals(listOf(STACK to SetDraft(40.0, 12), BODYWEIGHT to SetDraft(null, 15)), found.map { it.meaning to it.best })
        assertEquals(1, found.first().sessions.size)
    }
}
