package com.personal.tracker

import com.personal.tracker.data.Target
import com.personal.tracker.domain.minutes
import com.personal.tracker.domain.shortSession
import org.junit.Assert.assertEquals
import org.junit.Test

class ShortSessionTest {
    @Test fun keepsOneExerciseForEachMainMuscle() {
        val push = listOf(4 to listOf("Chest"), 3 to listOf("Front shoulders", "Side shoulders"), 3 to listOf("Chest"), 2 to listOf("Chest"), 3 to listOf("Side shoulders"), 1 to listOf("Triceps"))
        assertEquals(listOf(3, 2, 0, 0, 0, 1), shortSession(push))
    }

    @Test fun keepsWhatItDoesNotKnow() {
        assertEquals(listOf(3, 2, 2), shortSession(listOf(3 to emptyList(), 3 to emptyList(), 3 to listOf("Abs"))))
        assertEquals(emptyList<Int>(), shortSession(emptyList()))
    }

    @Test fun stopsAtFourExercises() {
        assertEquals(listOf(3, 2, 2, 2, 0), shortSession(listOf("Glutes", "Lats", "Upper back", "Rear shoulders", "Biceps").map { 3 to listOf(it) }))
    }

    @Test fun addsUpSetsRestsAndChangeovers() {
        assertEquals(0, minutes(emptyList()))
        // 3 × (40 + 150) + 90 = 660 seconds, 3 × (40 + 90) + 90 = 480 seconds: 19 minutes.
        assertEquals(20, minutes(listOf(Target(3, 8, 12, 150), Target(3, 8, 12, 90))))
    }
}
