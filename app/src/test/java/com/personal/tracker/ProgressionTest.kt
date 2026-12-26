package com.personal.tracker

import com.personal.tracker.data.Target
import com.personal.tracker.domain.*
import org.junit.Assert.*
import org.junit.Test

class ProgressionTest {
    private val target = Target(3, 8, 12, 90)
    private fun last(vararg reps: Int) = reps.map { SetDraft(40.0, it) }
    private val row = KnownExercise("r", "Row", 5.0, true, 40.0, false)
    private fun check(weight: Double?, known: KnownExercise = row, name: String = "Row") = checkPlan(listOf(PlanLine(name, weight, 3, 8, 12, "")), listOf(known)).single()

    @Test fun heavierOnlyWhenEverySetReachedTheTop() {
        assertEquals(SetDraft(45.0, 8), progress(last(12, 12, 12), target, 5.0, false, false)!!.draft)
        assertNull(progress(last(12, 12, 11), target, 5.0, false, false)!!.draft)
        assertNull(progress(last(12, 12), target, 5.0, false, false)!!.draft)
    }

    @Test fun painOrALongBreakNeverGoesHeavier() {
        assertNull(progress(last(12, 12, 12), target, 5.0, true, false)!!.draft)
        // Stuck: a step lighter, unless reps are to spare or it hurt.
        assertEquals(SetDraft(35.0, 12), progress(last(9, 9, 9), target, 5.0, false, false, stuck = true)!!.draft)
        assertEquals(SetDraft(45.0, 8), progress(last(9, 9, 9), target, 5.0, false, false, spare = true, stuck = true)!!.draft)
        assertNull(progress(last(9, 9, 9), target, 5.0, true, false, stuck = true)!!.draft)
        // Reps to spare bring the step forward, but never past pain.
        assertEquals(SetDraft(45.0, 8), progress(last(9, 9, 9), target, 5.0, false, false, spare = true)!!.draft)
        assertNull(progress(last(9, 9, 9), target, 5.0, true, false, spare = true)!!.draft)
        assertNull(progress(last(12, 12, 12), target, 5.0, false, true))
        assertEquals(40.0, check(45.0, row.copy(pain = true)).line.weightKg!!, 0.0)
    }

    @Test fun planLimits() {
        assertNull(check(45.0).warning)
        assertNotNull(check(50.0).warning)
        assertEquals(40.0, check(43.0).line.weightKg!!, 0.0)
        assertEquals(12.5, check(12.5, row.copy(stepKg = 5.0, lastTopKg = 12.5)).line.weightKg!!, 0.0)
        assertNotNull(check(20.0, name = "Unknown lift").blocked)
        assertNotNull(check(null).blocked)
        assertNotNull(check(10.0, row.copy(name = "Behind-the-neck press"), "Behind-the-neck press").blocked)
        assertNull(check(10.0, row.copy(hasWeight = false, lastTopKg = null)).line.weightKg)
    }
}
