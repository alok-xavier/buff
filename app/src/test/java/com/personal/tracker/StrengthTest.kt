package com.personal.tracker

import com.personal.tracker.data.WeightMeaning.STACK
import com.personal.tracker.domain.*
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class StrengthTest {
    private fun day(date: String, vararg sets: SetDraft) = SessionSets(date, STACK, sets.toList())

    @Test fun moreRepsOrMoreWeightIsStronger() {
        assertEquals(40.0, strength(SetDraft(40.0, 1)), 0.0)
        assertTrue(strength(SetDraft(40.0, 10)) > strength(SetDraft(40.0, 8)))
        assertTrue("45 for 8 beats 40 for 10", strength(SetDraft(45.0, 8)) > strength(SetDraft(40.0, 10)))
        assertEquals(12.0, strength(SetDraft(null, 12)), 0.0)
    }

    @Test fun pointsRunOldestFirstWithTheStrongestSetOfEachDay() {
        val points = strengthPoints(listOf(day("2026-12-20", SetDraft(40.0, 12), SetDraft(45.0, 5)), day("2026-12-16"), day("2026-12-13", SetDraft(40.0, 8))))
        assertEquals(listOf("2026-12-13", "2026-12-20"), points.map { it.date.toString() })
        assertEquals(SetDraft(40.0, 12), points.last().set)
    }

    @Test fun changeLooksBackTwelveWeeksOnly() {
        assertNull(strengthChange(strengthPoints(listOf(day("2026-12-20", SetDraft(40.0, 10))))))
        val change = strengthChange(strengthPoints(listOf(day("2026-12-20", SetDraft(60.0, 1)), day("2026-11-01", SetDraft(50.0, 1)), day("2026-01-01", SetDraft(90.0, 1)))))!!
        assertEquals(10.0, change.by, 0.0)
        assertEquals(LocalDate.of(2026, 11, 1), change.since)
    }

    @Test fun newBestNeedsSomethingToBeat() {
        assertFalse(isNewBest(SetDraft(40.0, 10), emptyList()))
        assertFalse(isNewBest(SetDraft(40.0, 10), listOf(SetDraft(40.0, 10))))
        assertTrue(isNewBest(SetDraft(40.0, 11), listOf(SetDraft(40.0, 10))))
    }
}
