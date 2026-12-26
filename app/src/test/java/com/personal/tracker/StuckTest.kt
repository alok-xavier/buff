package com.personal.tracker

import com.personal.tracker.domain.SetDraft
import com.personal.tracker.domain.hasSpareReps
import com.personal.tracker.domain.isStuck
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StuckTest {
    private fun session(kg: Double?, vararg reps: Int) = reps.map { SetDraft(kg, it) }

    @Test fun fourSessionsWithoutABetterSet() {
        assertTrue(isStuck(List(4) { session(40.0, 9, 8) }))
        assertTrue(isStuck(listOf(session(35.0, 12), session(40.0, 9), session(40.0, 9), session(40.0, 8), session(40.0, 9))))
        assertFalse(isStuck(List(3) { session(40.0, 9) }))
        assertFalse(isStuck(listOf(session(40.0, 9), session(40.0, 9), session(40.0, 10), session(40.0, 9))))
    }

    @Test fun theLastSetDecidesWhetherRepsWereSpare() {
        assertTrue(hasSpareReps(listOf(9 to null, 9 to 3), 8))
        assertTrue(hasSpareReps(listOf(9 to 4, 9 to 3), 8))
        assertFalse(hasSpareReps(listOf(9 to 3, 9 to null), 8))
        assertFalse(hasSpareReps(listOf(9 to 1, 9 to 3), 8))
        assertFalse(hasSpareReps(listOf(7 to 3, 9 to 3), 8))
        assertFalse(hasSpareReps(emptyList(), 8))
    }

    @Test fun goingLighterStartsTheCountAgain() =
        assertFalse(isStuck(List(4) { session(40.0, 9) } + listOf(session(35.0, 12), session(40.0, 9), session(40.0, 9), session(40.0, 9))))
}
