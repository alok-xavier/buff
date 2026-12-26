package com.personal.tracker

import android.provider.MediaStore.Downloads
import android.provider.MediaStore.MediaColumns
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.personal.tracker.backup.AutoCopy
import com.personal.tracker.backup.Backup
import com.personal.tracker.data.*
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AutoCopyTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val db = TrackerDatabase.inMemory(context)
    private val copies = AutoCopy(context, db, "TrackerTest")

    @After fun clean() {
        copies.names().forEach { (id, _) -> context.contentResolver.delete(Downloads.EXTERNAL_CONTENT_URI, "${MediaColumns._ID} = ?", arrayOf("$id")) }
        context.deleteSharedPreferences("copies-TrackerTest")
        db.close()
    }

    @Test fun keepsTheNewestFourteenAndEachCanBeRestored() = runBlocking {
        TrackerRepository(db).loadStartingData()
        val start = 1_798_000_000_000
        repeat(16) { copies.write(start + it * 60_000L) }
        assertFalse(copies.state.value.failed)
        assertEquals(start + 15 * 60_000L, copies.state.value.lastAt)
        assertTrue(copies.madeOn(Instant.ofEpochMilli(start).atZone(ZoneId.systemDefault()).toLocalDate()))
        val found = copies.names()
        assertEquals(14, found.size)
        found.forEachIndexed { i, (id, _) ->
            val file = Downloads.EXTERNAL_CONTENT_URI.buildUpon().appendPath("$id").build()
            val contents = context.contentResolver.openInputStream(file)!!.use(Backup(db)::read)
            assertEquals(start + (15 - i) * 60_000L, contents.createdAt)
            assertEquals(4, contents.workouts)
        }
    }
}
