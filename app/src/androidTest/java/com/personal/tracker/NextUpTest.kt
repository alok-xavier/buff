package com.personal.tracker

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.personal.tracker.data.*
import com.personal.tracker.domain.SetDraft
import com.personal.tracker.timer.NextUp
import com.personal.tracker.timer.nextUp
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NextUpTest {
    private val db = TrackerDatabase.inMemory(InstrumentationRegistry.getInstrumentation().targetContext)

    /** Moves on with every look, so sets have an order. */
    private var time = 1_798_000_000_000
    private val clock = object : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId?) = this
        override fun instant(): Instant = Instant.ofEpochMilli(time++)
    }
    private val repo = TrackerRepository(db, clock)

    @After fun close() = db.close()

    @Test fun followsTheWorkoutToItsEnd() = runBlocking {
        repo.loadStartingData()
        repo.startWorkout(StartingData.dayId("Legs"))
        suspend fun open() = repo.openWorkout.first()!!
        suspend fun next(typed: Map<String, SetDraft> = emptyMap()) = open().nextUp(typed)
        assertNull("Nothing logged yet", next())

        val (first, second) = open().exercises
        repo.logSet(first.id, SetDraft(10.0, 8), SetType.WARM_UP)
        next()!!.let { assertEquals(first.id, it.id); assertFalse(it.canLog); assertEquals("Warm-up done", it.text) }

        repo.logSet(first.id, SetDraft(20.0, 8), SetType.WORKING)
        val typed = next(mapOf(first.id to SetDraft(22.5, 9)))!!
        assertTrue(typed.canLog)
        assertEquals("Set 2 of ${first.row.item.target.sets}, 22.5 kg per side × 9", typed.text)
        assertEquals("Survives being remembered", typed, NextUp.fromJson(typed.toJson()))

        repeat(first.row.item.target.sets - 1) { repo.logSet(first.id, SetDraft(20.0, 8), SetType.WORKING) }
        next()!!.let { assertEquals(second.id, it.id); assertEquals(1, it.number); assertFalse(it.canLog) }

        for (exercise in open().exercises) repeat(exercise.row.item.target.sets - exercise.workingSets.size) { repo.logSet(exercise.id, SetDraft(5.0, 8), SetType.WORKING) }
        assertNull("All done", next())
    }
}
