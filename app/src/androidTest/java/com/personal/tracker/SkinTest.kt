package com.personal.tracker

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.personal.tracker.backup.Backup
import com.personal.tracker.data.*
import java.io.ByteArrayOutputStream
import java.time.*
import java.util.zip.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SkinTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val db = TrackerDatabase.inMemory(context)
    private var time = LocalDateTime.of(2026, 12, 24, 16, 0)
    private val clock = object : Clock() {
        override fun getZone(): ZoneId = this@SkinTest.zone
        override fun withZone(z: ZoneId): Clock = this
        override fun instant(): Instant = time.atZone(this@SkinTest.zone).toInstant()
    }
    private val skin = SkinRepository(db, clock)

    @After fun close() = db.close()

    private suspend fun state() = skin.state.first()
    private suspend fun last() = state().logs.first()

    @Test fun aDayPastMidnightKeepsItsDateAndMovesOn() = runBlocking {
        skin.loadStartingData(); skin.loadStartingData()
        assertEquals(1, state().logs.size)
        assertEquals(Slot.WAKE, state().next)
        skin.log(Slot.WAKE)
        assertEquals("2026-12-24", last().log.date)
        assertEquals(SkinStatus.DONE, last().log.status)
        assertEquals(Slot.SLEEP, state().next)
        time = LocalDateTime.of(2026, 12, 25, 8, 30)
        skin.log(Slot.SLEEP)
        assertEquals("before sleep after midnight belongs to the day it started", "2026-12-24", last().log.date)
        assertEquals(listOf("Cleanser", "Retinal", "Moisturiser", "Hand cream"), last().products.map { it.name })
        assertEquals(Slot.WAKE, state().next)
        time = LocalDateTime.of(2026, 12, 25, 16, 0)
        assertTrue(state().notes(Slot.WAKE, state().plan(Slot.WAKE)).single().contains("sunscreen"))
        skin.log(Slot.WAKE)
        assertEquals("2026-12-25", last().log.date)
        assertEquals(listOf("Cleanser", "Azelaic acid", "Moisturiser", "Hand cream"), state().plan(Slot.SLEEP).filter { it.on }.map { it.step.name })
    }

    @Test fun partlySkippedDeleteAndMissedSleep() = runBlocking {
        skin.loadStartingData()
        val cleanser = state().steps.first { it.slot == Slot.WAKE && it.name == "Cleanser" }.id
        val id = skin.log(Slot.WAKE, mapOf(cleanser to false))!!
        assertEquals(SkinStatus.PARTLY, last().log.status)
        time = time.plusHours(40)
        assertEquals("a missed sleep does not hold up the next day", Slot.WAKE, state().next)
        skin.log(Slot.WAKE, skipped = true)
        assertEquals(SkinStatus.SKIPPED, last().log.status)
        assertTrue(last().products.isEmpty())
        skin.deleteLog(id)
        assertEquals(2, state().logs.size)
    }

    @Test fun widgetDoubleTapLogsOnce() = runBlocking {
        skin.loadStartingData()
        skin.logFromWidget(Slot.WAKE, false); skin.logFromWidget(Slot.WAKE, false); skin.logFromWidget(Slot.SLEEP, false)
        assertEquals(2, state().logs.size)
        time = time.plusMinutes(5)
        skin.logFromWidget(Slot.SLEEP, false)
        assertEquals(3, state().logs.size)
        assertTrue(state().finished)
        time = time.plusMinutes(5)
        skin.logFromWidget(Slot.WAKE, false)
        assertEquals("both slots of the day are logged", 3, state().logs.size)
        time = time.plusDays(1)
        skin.logFromWidget(Slot.WAKE, false)
        assertEquals("a new day is open again", 4, state().logs.size)
    }

    @Test fun tappingDoneAllDayLogsEachSlotOnce() = runBlocking {
        skin.loadStartingData()
        repeat(10) { skin.log(state().next); time = time.plusSeconds(20) }
        assertEquals(listOf(Slot.SLEEP, Slot.WAKE), state().logs.filter { it.log.date == "2026-12-24" }.map { it.log.slot })
        assertNull(skin.log(Slot.SLEEP)); assertNull(skin.log(Slot.WAKE, skipped = true))
        skin.logHair(); skin.logHair()
        assertEquals(1, state().hair.size)
        time = LocalDateTime.of(2026, 12, 25, 16, 0)
        assertFalse(state().finished)
        assertNotNull(skin.log(Slot.WAKE))
    }

    @Test fun aDoubleTapAfterMidnightLogsOneSleep() = runBlocking {
        skin.loadStartingData(); skin.log(Slot.WAKE)
        time = LocalDateTime.of(2026, 12, 25, 8, 30)
        assertNotNull(skin.log(Slot.SLEEP)); assertNull(skin.log(Slot.SLEEP))
        assertEquals("2026-12-24", last().log.date)
    }

    @Test fun twoSleepsInOneDayCanBothBeLogged() = runBlocking {
        skin.loadStartingData()
        time = LocalDateTime.of(2026, 12, 24, 0, 30); skin.log(Slot.WAKE)
        time = LocalDateTime.of(2026, 12, 24, 15, 0); skin.log(Slot.SLEEP)
        time = LocalDateTime.of(2026, 12, 24, 23, 0)
        assertNull(skin.log(Slot.WAKE)); assertNotNull(skin.log(Slot.WAKE, again = true)); assertNull("a double tap", skin.log(Slot.WAKE, again = true))
        assertEquals(Slot.SLEEP, state().next)
        time = LocalDateTime.of(2026, 12, 25, 13, 0)
        assertNotNull("the second sleep needs no extra question", skin.log(Slot.SLEEP))
        assertEquals("2026-12-24", last().log.date)
        assertEquals(Slot.WAKE, state().next)
        assertFalse(state().finished)
    }

    @Test fun wakingFilledInAfterSleepDoesNotAskForThatSleepAgain() = runBlocking {
        skin.loadStartingData()
        skin.log(Slot.SLEEP); time = time.plusMinutes(1); skin.log(Slot.WAKE)
        assertEquals(listOf(Slot.SLEEP, Slot.WAKE), state().logs.take(2).map { it.log.slot })
        assertTrue(state().finished)
        skin.deleteLog(state().logs[1].log.id)
        assertFalse(state().finished)
        assertNotNull(skin.log(Slot.WAKE))
        assertTrue(state().finished)
        // Waking for real, hours after a sleep that was logged for the same date, opens a new sleep.
        skin.deleteLog(state().logs[1].log.id); time = time.plusHours(7); skin.log(Slot.WAKE)
        assertEquals(Slot.SLEEP, state().next)
    }

    @Test fun strongIrritationRestsTheSkin() = runBlocking {
        skin.loadStartingData()
        skin.check(0, 0, 2, 0)
        assertEquals(listOf("Cleanser", "Moisturiser", "Hand cream"), state().plan(Slot.SLEEP).filter { it.on }.map { it.step.name })
        skin.check(0, 0, 0, 0)
        assertEquals(1, state().checks.size)
        assertNull(state().restUntil)
    }

    /** Builds a real version 1 file from its saved description, then opens it with today's app code. */
    @Test fun updatingKeepsTheWorkoutLog() = runBlocking {
        context.deleteDatabase("migrate.db")
        val schema = JSONObject(InstrumentationRegistry.getInstrumentation().context.assets.open("com.personal.tracker.data.TrackerDatabase/1.json").use { it.readBytes().decodeToString() }).getJSONObject("database")
        SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath("migrate.db").apply { parentFile!!.mkdirs() }, null).use { old ->
            val tables = schema.getJSONArray("entities")
            for (t in 0 until tables.length()) {
                val table = tables.getJSONObject(t)
                fun sql(from: JSONObject) = from.getString("createSql").replace("\${TABLE_NAME}", table.getString("tableName"))
                old.execSQL(sql(table))
                table.optJSONArray("indices")?.let { list -> for (n in 0 until list.length()) old.execSQL(sql(list.getJSONObject(n))) }
            }
            schema.getJSONArray("setupQueries").let { list -> for (n in 0 until list.length()) old.execSQL(list.getString(n)) }
            old.execSQL("INSERT INTO exercise (id, name, weightMeaning, weightStepKg, createdAt, updatedAt) VALUES ('a', 'Row', 'STACK', 5, 1, 1), " +
                "('start-ex-squat-machine', 'Squat machine', 'PER_SIDE', 5, 1, 1), ('start-ex-hamstring-curl', 'My curl', 'STACK', 5, 1, 1)")
            old.version = 1
        }
        val new = Room.databaseBuilder(context, TrackerDatabase::class.java, "migrate.db").build()
        assertEquals("Row", new.dao().exercise("a")!!.name)
        assertEquals("the new name, under the id the sets point to", "Smith machine squat", new.dao().exercise("start-ex-squat-machine")!!.name)
        assertEquals("a name they chose stays", "My curl", new.dao().exercise("start-ex-hamstring-curl")!!.name)
        SkinRepository(new, clock).run { loadStartingData(); log(Slot.WAKE); assertEquals(2, state.first().logs.size) }
        new.close()
        context.deleteDatabase("migrate.db")
        Unit
    }

    @Test fun backupHoldsSkincareAndAnOldBackupLeavesItAlone() = runBlocking {
        TrackerRepository(db, clock).loadStartingData(); skin.loadStartingData(); skin.log(Slot.WAKE); skin.logHair(); skin.check(1, 0, 0, 1)
        val bytes = ByteArrayOutputStream().also { Backup(db).write(it, 5) }.toByteArray()
        val before = state()
        skin.logHair(); skin.deleteLog(last().log.id)
        Backup(db).run { restore(read(bytes.inputStream())) }
        assertEquals(before, state())
        val json = JSONObject(ZipInputStream(bytes.inputStream()).use { it.nextEntry; it.readBytes().decodeToString() }).put("schemaVersion", 1)
        json.getJSONObject("tables").getJSONArray("exercise").let { all -> (0 until all.length()).map(all::getJSONObject).first { it["id"] == "start-ex-ab-crunches" }.put("name", "Ab crunches") }
        json.getJSONObject("tables").run { keys().asSequence().toList().filter { it.startsWith("skin") || it.startsWith("hair") }.forEach(::remove) }
        val old = ByteArrayOutputStream().also { o -> ZipOutputStream(o).use { it.putNextEntry(ZipEntry("tracker.json")); it.write(json.toString().toByteArray()) } }.toByteArray()
        Backup(db).run { restore(read(old.inputStream())) }
        assertEquals("Cable crunch", db.dao().exercise("start-ex-ab-crunches")!!.name)
        assertEquals(before, state())
    }
}
