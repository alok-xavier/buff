package com.personal.tracker.backup

import android.content.Context
import android.provider.MediaStore.Downloads
import android.provider.MediaStore.MediaColumns
import androidx.core.content.contentValuesOf
import androidx.core.content.edit
import com.personal.tracker.data.TrackerDatabase
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

data class CopyState(val lastAt: Long?, val failed: Boolean = false)

/**
 * Copies everything to Downloads/[folder] without being asked, because a backup that has to be remembered gets forgotten.
 * The files outlive the app: uninstalling it leaves them where they are.
 */
class AutoCopy(context: Context, db: TrackerDatabase, private val folder: String = "Buff") {
    private val backup = Backup(db)
    private val prefs = context.getSharedPreferences(if (folder == "Buff") "copies-Tracker" else "copies-$folder", Context.MODE_PRIVATE) // the app's first name; its copies from then stay in the folder Tracker
    private val files = context.contentResolver
    val state = MutableStateFlow(CopyState(prefs.getLong(LAST, 0).takeIf { it > 0 }))

    fun madeOn(day: LocalDate) = state.value.lastAt?.let { at(it).toLocalDate() == day } ?: false

    /** A copy counts only after it has been read back. Older ones go only once the new one is safe. */
    suspend fun write(now: Long = System.currentTimeMillis()) {
        try {
            val name = "$NAME${at(now).format(DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmmss"))}.backup"
            val file = files.insert(
                Downloads.EXTERNAL_CONTENT_URI,
                contentValuesOf(MediaColumns.DISPLAY_NAME to name, MediaColumns.MIME_TYPE to "application/octet-stream", MediaColumns.RELATIVE_PATH to "Download/$folder", MediaColumns.IS_PENDING to 1),
            ) ?: throw IOException("No place for the copy.")
            try {
                (files.openOutputStream(file, "wt") ?: throw IOException("Couldn't open the copy.")).use { backup.write(it, now) }
                val check = (files.openInputStream(file) ?: throw IOException("Couldn't open the copy.")).use(backup::read)
                if (check.createdAt != now) throw IOException("The copy couldn't be checked.")
                files.update(file, contentValuesOf(MediaColumns.IS_PENDING to 0), null, null)
            } catch (e: Exception) {
                files.delete(file, null, null)
                throw e
            }
            names().drop(KEEP).forEach { (id, _) -> files.delete(Downloads.EXTERNAL_CONTENT_URI, "${MediaColumns._ID} = ?", arrayOf("$id")) }
            prefs.edit { putLong(LAST, now) }
            state.value = CopyState(now)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            state.update { it.copy(failed = true) }
        }
    }

    /** This app's own automatic copies, newest first. Files the user saved are never listed, so never deleted. */
    fun names(): List<Pair<Long, String>> = files.query(
        Downloads.EXTERNAL_CONTENT_URI, arrayOf(MediaColumns._ID, MediaColumns.DISPLAY_NAME),
        "${MediaColumns.RELATIVE_PATH} = ? AND ${MediaColumns.DISPLAY_NAME} LIKE ?", arrayOf("Download/$folder/", "$NAME%"), "${MediaColumns.DISPLAY_NAME} DESC",
    )?.use { c -> List(c.count) { c.moveToPosition(it); c.getLong(0) to c.getString(1) } }.orEmpty()

    private fun at(time: Long) = Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault())

    private companion object {
        const val LAST = "last_copy"
        const val NAME = "buff-automatic-"
        const val KEEP = 14
    }
}
