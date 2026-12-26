package com.personal.tracker.backup

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.personal.tracker.TrackerApplication
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class BackupUi(
    val lastBackupAt: Long?,
    val canUndo: Boolean,
    val busy: Boolean = false,
    val message: String? = null,
    val toConfirm: BackupContents? = null,
)

class BackupViewModel(app: Application) : AndroidViewModel(app) {
    private val tracker = app as TrackerApplication
    private val backup = Backup(tracker.database)
    private val prefs = app.getSharedPreferences("backup", Context.MODE_PRIVATE)
    private val beforeRestore = File(app.filesDir, "before-restore.backup")
    private val files = app.contentResolver
    val copies = tracker.copies.state

    val ui = MutableStateFlow(BackupUi(prefs.getLong(LAST, 0).takeIf { it > 0 }, beforeRestore.exists()))

    fun save(uri: Uri) = work {
        val now = System.currentTimeMillis()
        (files.openOutputStream(uri, "wt") ?: throw IOException("Couldn't open the file.")).use { backup.write(it, now) }
        // Read it back, so "saved" means the file really can be restored.
        val check = open(uri)
        if (check.createdAt != now) throw IOException("The saved file couldn't be checked.")
        prefs.edit { putLong(LAST, now) }
        ui.update { it.copy(lastBackupAt = now, message = "Backup saved and checked: ${workouts(check.workouts)}.") }
    }

    fun choose(uri: Uri) = work { open(uri).let { found -> ui.update { it.copy(toConfirm = found) } } }

    fun restore() = work {
        val contents = ui.value.toConfirm ?: return@work
        ui.update { it.copy(toConfirm = null) }
        val temp = File(beforeRestore.path + ".tmp")
        temp.outputStream().use { backup.write(it, System.currentTimeMillis()) }
        backup.restore(contents)
        temp.renameTo(beforeRestore)
        tracker.restTimer.cancel()
        ui.update { it.copy(canUndo = true, message = "Restored ${workouts(contents.workouts)}.") }
    }

    fun undoRestore() = work {
        backup.restore(beforeRestore.inputStream().use(backup::read))
        beforeRestore.delete()
        tracker.restTimer.cancel()
        ui.update { it.copy(canUndo = false, message = "Your data from before the restore is back.") }
    }

    fun cancelRestore() = ui.update { it.copy(toConfirm = null) }

    private fun open(uri: Uri): BackupContents =
        (files.openInputStream(uri) ?: throw IOException("Couldn't open the file.")).use(backup::read)

    private fun work(block: suspend () -> Unit) {
        if (ui.value.busy) return
        ui.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { block() }
            } catch (e: IOException) {
                ui.update { it.copy(message = e.message ?: "Something went wrong. Nothing was changed.") }
            } catch (e: SecurityException) {
                ui.update { it.copy(message = "The app isn't allowed to use that file. Pick another place.") }
            } finally {
                ui.update { it.copy(busy = false) }
            }
        }
    }

    private companion object { const val LAST = "last_backup" }
}

internal fun workouts(n: Int) = if (n == 1) "1 workout" else "$n workouts"
