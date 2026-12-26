package com.personal.tracker

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.personal.tracker.backup.*
import com.personal.tracker.data.*
import com.personal.tracker.domain.Meal
import com.personal.tracker.domain.SetDraft
import java.io.ByteArrayOutputStream
import java.util.zip.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BackupTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val old = TrackerDatabase.inMemory(context)
    private val clean = TrackerDatabase.inMemory(context)

    @After fun close() { old.close(); clean.close() }

    /** Every value of every row, so nothing can go missing unnoticed. */
    private fun dump(db: TrackerDatabase) = listOf("exercise", "split_day", "split_exercise", "workout", "workout_exercise", "set_entry", "reading", "food_entry").associateWith { t ->
        db.query("SELECT * FROM $t ORDER BY id", null).use { c -> List(c.count) { r -> c.moveToPosition(r); c.columnNames.indices.map { "${c.getType(it)}:${c.getString(it)}" } } }
    }

    private suspend fun fill(db: TrackerDatabase) = TrackerRepository(db).apply {
        loadStartingData()
        startWorkout(StartingData.dayId("Legs"))
        val first = openWorkout.first()!!.exercises.first()
        setNote(first.id, "Knee \"tight\", ठीक है 💪\nline two")
        logSet(first.id, SetDraft(22.5, 9), SetType.WARM_UP)
        deleteSet(logSet(first.id, SetDraft(20.0, 9), SetType.WORKING))
        createExercise("Hip abduction", Trains(listOf("Glutes"), listOf("Quads")), WeightInfo(WeightMeaning.TOTAL, 2.5, 15.0))
        logReading(ReadingKind.BODY_FAT, 17.5)
        logFood(Meal("Dal, 1 bowl", 18, 230))
        logFood(Meal("Whey", 24))
    }

    private suspend fun bytes(db: TrackerDatabase) = ByteArrayOutputStream().also { Backup(db).write(it, 5) }.toByteArray()
    private fun zip(json: String) = ByteArrayOutputStream().also { o -> ZipOutputStream(o).use { it.putNextEntry(ZipEntry("tracker.json")); it.write(json.toByteArray()) } }.toByteArray()
    private fun unzip(b: ByteArray) = ZipInputStream(b.inputStream()).use { it.nextEntry; it.readBytes().decodeToString() }

    @Test fun cleanInstallGetsEveryRecordBack() = runBlocking {
        fill(old)
        TrackerRepository(clean).loadStartingData()
        Backup(clean).run { restore(read(bytes(old).inputStream())) }
        assertEquals(dump(old), dump(clean))
        assertEquals(5, Backup(clean).read(bytes(old).inputStream()).workouts)
    }

    @Test fun screensUpdateAfterRestore() = runBlocking {
        fill(old)
        val repo = TrackerRepository(clean)
        assertNull(repo.openWorkout.first())
        Backup(clean).run { restore(read(bytes(old).inputStream())) }
        assertEquals(22.5, repo.openWorkout.first()!!.exercises.first().sets.single().weightKg!!, 0.0)
    }

    @Test fun badFilesAreRefusedAndChangeNothing() = runBlocking {
        fill(clean)
        val before = dump(clean)
        val good = bytes(clean)
        val json = unzip(good)
        val bad = listOf(
            "not a zip".toByteArray(), ByteArray(0), zip("{}"), zip("[1"), good.copyOf(good.size / 2),
            zip(json.replace(Regex("\"schemaVersion\":\\d+"), "\"schemaVersion\":99")),
            // Rows pointing at an exercise that isn't in the file.
            zip(json.replace("\"exerciseId\":\"start-ex-leg-press\"", "\"exerciseId\":\"gone\"")),
            // A required value missing halfway through.
            zip(json.replaceFirst("\"reps\":8", "\"reps\":null")),
        )
        bad.forEachIndexed { i, file ->
            try {
                Backup(clean).run { restore(read(file.inputStream())) }
                fail("File $i was accepted")
            } catch (expected: BadBackupException) { }
            assertEquals("File $i changed data", before, dump(clean))
        }
    }
}
