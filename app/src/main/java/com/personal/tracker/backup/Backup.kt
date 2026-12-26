package com.personal.tracker.backup

import android.database.Cursor
import androidx.room.withTransaction
import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.sqlite.db.SupportSQLiteDatabase
import com.personal.tracker.data.StartingData
import com.personal.tracker.data.TrackerDatabase
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import org.json.JSONException
import org.json.JSONObject
import org.json.JSONArray

class BadBackupException(message: String, cause: Throwable? = null) : IOException(message, cause)

/** A backup that has been read and checked, but not applied. */
class BackupContents internal constructor(internal val json: JSONObject) {
    val createdAt: Long = json.getLong("createdAt")
    val workouts: Int = json.getJSONObject("tables").getJSONArray("workout").let { rows ->
        (0 until rows.length()).count { rows.getJSONObject(it).isNull("deletedAt") }
    }
}

/**
 * One zip file holding every table as JSON, so new tables are included automatically
 * and photos can be added beside it later.
 */
class Backup(private val db: TrackerDatabase) {
    suspend fun write(out: OutputStream, now: Long) {
        val json = db.withTransaction {
            val sql = db.openHelper.writableDatabase
            JSONObject()
                .put("format", FORMAT)
                .put("schemaVersion", sql.version)
                .put("createdAt", now)
                .put("tables", JSONObject().apply { tables(sql).forEach { put(it, readTable(sql, it)) } })
        }
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry(DATA))
            zip.write(json.toString().toByteArray())
            zip.closeEntry()
        }
    }

    fun read(input: InputStream): BackupContents {
        val json = try {
            ZipInputStream(input).use { zip ->
                var text: String? = null
                // Reading each entry to its end also verifies its checksum.
                generateSequence { zip.nextEntry }.forEach { if (it.name == DATA) text = zip.readBytes().decodeToString() }
                JSONObject(text ?: throw BadBackupException("This isn't a backup of this app."))
            }
        } catch (e: BadBackupException) {
            throw e
        } catch (e: Exception) {
            throw BadBackupException("This file is damaged or isn't a backup of this app.", e)
        }
        val sql = db.openHelper.readableDatabase
        if (json.optInt("format") > FORMAT || json.optInt("schemaVersion") > sql.version) {
            throw BadBackupException("This backup comes from a newer version of the app.")
        }
        val saved = json.optJSONObject("tables")
        if (json.optInt("format") < 1 || saved == null || REQUIRED.any { saved.optJSONArray(it) == null }) {
            throw BadBackupException("This backup is incomplete.")
        }
        return try { BackupContents(json) } catch (e: JSONException) { throw BadBackupException("This backup is incomplete.", e) }
    }

    /** Replaces everything in one step: if any row is refused, the current data stays as it was. */
    suspend fun restore(contents: BackupContents) {
        try {
            db.withTransaction {
                val sql = db.openHelper.writableDatabase
                sql.execSQL("PRAGMA defer_foreign_keys = ON")
                val saved = contents.json.getJSONObject("tables")
                val current = tables(sql)
                // A table the backup has never heard of keeps its rows, so an older backup can't wipe newer features.
                current.filter { saved.has(it) }.forEach { sql.execSQL("DELETE FROM `$it`") }
                current.forEach { table -> saved.optJSONArray(table)?.let { insert(sql, table, it) } }
                if (contents.json.optInt("schemaVersion") < 8) StartingData.rename(sql)
                sql.query("PRAGMA foreign_key_check").use { if (it.count > 0) throw BadBackupException("This backup is incomplete.") }
            }
        } catch (e: BadBackupException) {
            throw e
        } catch (e: Exception) {
            throw BadBackupException("This backup couldn't be restored. Your data is unchanged.", e)
        }
    }

    private fun tables(sql: SupportSQLiteDatabase): List<String> =
        sql.query("SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%' AND name NOT LIKE 'room_%' AND name != 'android_metadata' ORDER BY name")
            .use { c -> List(c.count) { c.moveToPosition(it); c.getString(0) } }

    private fun readTable(sql: SupportSQLiteDatabase, table: String) = JSONArray().apply {
        sql.query("SELECT * FROM `$table`").use { c ->
            while (c.moveToNext()) {
                put(JSONObject().apply {
                    c.columnNames.forEachIndexed { i, column ->
                        put(column, when (c.getType(i)) {
                            Cursor.FIELD_TYPE_NULL -> JSONObject.NULL
                            Cursor.FIELD_TYPE_INTEGER -> c.getLong(i)
                            Cursor.FIELD_TYPE_FLOAT -> c.getDouble(i)
                            else -> c.getString(i)
                        })
                    }
                })
            }
        }
    }

    private fun insert(sql: SupportSQLiteDatabase, table: String, rows: JSONArray) {
        val columns = sql.query(SimpleSQLiteQuery("SELECT * FROM `$table` LIMIT 0")).use { it.columnNames.toList() }
        for (n in 0 until rows.length()) {
            val row = rows.getJSONObject(n)
            // Column names come from our own table, never from the file.
            val used = columns.filter(row::has)
            sql.execSQL(
                "INSERT INTO `$table` (${used.joinToString { "`$it`" }}) VALUES (${used.joinToString { "?" }})",
                used.map { if (row.isNull(it)) null else row.get(it) }.toTypedArray(),
            )
        }
    }

    private companion object {
        const val FORMAT = 1
        const val DATA = "tracker.json"
        val REQUIRED = listOf("exercise", "split_day", "split_exercise", "workout", "workout_exercise", "set_entry")
    }
}
