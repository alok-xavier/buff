package com.personal.tracker

import com.personal.tracker.domain.SetDraft
import com.personal.tracker.domain.plates
import com.personal.tracker.domain.warmUps
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WarmUpTest {
    @Test fun platesAreTheFewestThatFit() {
        assertEquals(listOf(20.0), plates(20.0))
        assertEquals(listOf(10.0, 2.5), plates(12.5))
        assertEquals(listOf(20.0, 20.0, 5.0, 2.5), plates(47.5))
        assertNull(plates(0.0))
        assertNull(plates(11.0))
        assertNull(plates(-5.0))
    }

    @Test fun rampsUpToTheWorkingWeight() {
        assertEquals(listOf(SetDraft(20.0, 8), SetDraft(30.0, 4)), warmUps(40.0, 5.0, big = true, fresh = true, lowestKg = 20.0))
        assertEquals(listOf(SetDraft(15.0, 8), SetDraft(25.0, 4)), warmUps(35.0, 5.0, big = true, fresh = true))
        assertEquals(listOf(SetDraft(10.0, 6)), warmUps(20.0, 5.0, big = true, fresh = false))
        assertEquals(emptyList<SetDraft>(), warmUps(50.0, 5.0, big = false, fresh = false))
    }

    @Test fun lightWeightsNeedNoFakeWarmUp() {
        assertEquals(emptyList<SetDraft>(), warmUps(5.0, 5.0, big = true, fresh = true))
        assertEquals(emptyList<SetDraft>(), warmUps(20.0, 5.0, big = true, fresh = true, lowestKg = 20.0))
        assertEquals(emptyList<SetDraft>(), warmUps(null, 5.0, big = true, fresh = true))
        // Never the same weight twice, and never as heavy as the working set.
        assertEquals(listOf(SetDraft(20.0, 8)), warmUps(25.0, 5.0, big = true, fresh = true, lowestKg = 20.0))
    }
}
