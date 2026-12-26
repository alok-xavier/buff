package com.personal.tracker

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.personal.tracker.data.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StorageTest {
    private val db = TrackerDatabase.inMemory(InstrumentationRegistry.getInstrumentation().targetContext)
    private val dao = db.dao()
    private val stamps = Stamps(1, 1)
    private val target = Target(3, 8, 12, 90)

    @After fun close() = db.close()

    private suspend fun session(n: Int, meaning: WeightMeaning, weight: Double?, reps: Int, type: SetType = SetType.WORKING) {
        dao.addExercises(listOf(Exercise("press", "Chest press", WeightMeaning.PER_SIDE, 2.5, stamps)))
        dao.addWorkouts(listOf(Workout("w$n", null, "2026-12-0$n", n.toLong(), n + 1L, "", stamps)))
        dao.addWorkoutExercises(listOf(WorkoutExercise("we$n", "w$n", "press", 0, meaning, target, "", false, stamps)))
        dao.addSets(listOf(SetEntry("s$n", "we$n", 0, weight, reps, type, null, stamps)))
    }

    @Test fun savesAndReadsBackEverything() = runBlocking {
        session(1, WeightMeaning.PER_SIDE, 12.5, 10)
        val row = dao.workoutExercises("w1").first().single()
        assertEquals("Chest press", row.name)
        assertEquals(target, row.item.target)
        assertEquals(12.5, dao.sets("w1").first().single().weightKg!!, 0.0)
    }

    @Test fun volumeNeverMixesWeightMeanings() = runBlocking {
        session(1, WeightMeaning.PER_SIDE, 10.0, 10)
        session(2, WeightMeaning.STACK, 40.0, 10)
        session(3, WeightMeaning.TOTAL, 30.0, 10)
        session(4, WeightMeaning.BODYWEIGHT, null, 15)
        val volume = dao.volumeByMeaning("press").associate { it.meaning to it.volumeKg }
        assertEquals(mapOf(WeightMeaning.PER_SIDE to 200.0, WeightMeaning.STACK to 400.0, WeightMeaning.TOTAL to 300.0), volume)
    }

    @Test fun lastSetsMatchMeaningAndSkipWarmUps() = runBlocking {
        session(1, WeightMeaning.PER_SIDE, 10.0, 10)
        session(2, WeightMeaning.STACK, 40.0, 9)
        session(3, WeightMeaning.PER_SIDE, 5.0, 15, SetType.WARM_UP)
        assertEquals(listOf(10.0), dao.lastWorkingSets("press", WeightMeaning.PER_SIDE, "").map { it.weightKg })
        assertEquals(listOf(40.0), dao.lastWorkingSets("press", WeightMeaning.STACK, "").map { it.weightKg })
        assertTrue(dao.lastWorkingSets("press", WeightMeaning.STACK, "w2").isEmpty())
    }

    @Test fun deletedSetsDisappearButStayRecorded() = runBlocking {
        session(1, WeightMeaning.STACK, 40.0, 10)
        dao.update(dao.set("s1")!!.copy(stamps = Stamps(1, 5, 5)))
        assertTrue(dao.sets("w1").first().isEmpty())
        assertEquals(5L, dao.set("s1")!!.stamps.deletedAt)
    }
}
