package com.personal.tracker

import com.personal.tracker.domain.*
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class MuscleLoadTest {
    private val today = LocalDate.of(2026, 12, 24)
    private fun bench(daysAgo: Long, sets: Int = 3) = Trained(today.minusDays(daysAgo), "Bench", sets, listOf("Chest"), listOf("Triceps"))
    private fun load(vararg trained: Trained) = muscleLoad(listOf("Chest", "Triceps", "Quads"), trained.toList(), today).associateBy { it.muscle }

    @Test fun mainMusclesCountWholeSetsAndHelpersHalf() {
        val found = load(bench(0), Trained(today, "Pushdown", 4, listOf("Triceps"), emptyList()))
        assertEquals(3.0, found["Chest"]!!.sets, 0.0)
        assertEquals(5.5, found["Triceps"]!!.sets, 0.0)
        assertEquals(listOf("Pushdown" to 4.0, "Bench" to 1.5), found["Triceps"]!!.from)
        assertEquals(0.0, found["Quads"]!!.sets, 0.0)
    }

    @Test fun onlyTheLastSevenDaysCount() {
        assertEquals(3.0, load(bench(6))["Chest"]!!.sets, 0.0)
        val old = load(bench(7))["Chest"]!!
        assertEquals(0.0, old.sets, 0.0)
        assertEquals(today.minusDays(7), old.lastTrained)
    }

    @Test fun helpingIsNotTraining() {
        assertNull(load(bench(1))["Triceps"]!!.lastTrained)
        assertNull(load(bench(1, sets = 0))["Chest"]!!.lastTrained)
    }

    @Test fun leastTrainedComesFirst() =
        assertEquals(listOf("Quads", "Triceps", "Chest"), muscleLoad(listOf("Chest", "Triceps", "Quads"), listOf(bench(1)), today).map { it.muscle })
}
