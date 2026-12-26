package com.personal.tracker.ui

import com.personal.tracker.Edition
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.personal.tracker.Appearance
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.glance.appwidget.GlanceAppWidgetManager
import com.personal.tracker.widget.SkinWidgetReceiver
import com.personal.tracker.widget.WorkoutWidgetReceiver
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.personal.tracker.backup.workouts
import com.personal.tracker.backup.BackupViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun niceTime(at: Long) =
    Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.ENGLISH))

/** How the app looks, copies of its data, and its widgets. */
@Composable
fun BackupScreen(modifier: Modifier, onBack: () -> Unit, model: BackupViewModel = viewModel()) {
    BackHandler(onBack = onBack)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val ui by model.ui.collectAsStateWithLifecycle()
    val copies by model.copies.collectAsStateWithLifecycle()
    // A generic type keeps the ".backup" ending; "application/zip" would add ".zip".
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { it?.let(model::save) }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(model::choose) }
    var appearance by remember { mutableStateOf(Appearance.chosen(context)) }
    Column(modifier.fillMaxSize().melt().verticalScroll(rememberScrollState()).padding(top = 6.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.padding(horizontal = Edge)) { PageTitle("Settings", onBack) }
        Heading("Look", Modifier.padding(horizontal = Edge))
        Switcher(Appearance.entries, appearance, { it.label }) { appearance = it; it.use(context) }
        Heading("Backup", Modifier.padding(Edge, 14.dp, Edge, 0.dp))
        Panel(Modifier.padding(horizontal = Edge), gap = 8.dp) {
            Text("On this phone", style = MaterialTheme.typography.titleLarge)
            Text("After every workout the app saves a copy by itself, in the Buff folder of your Downloads. It keeps the last 14, even if you uninstall the app." + Edition.OLDER_COPIES)
            Muted(copies.lastAt?.let { "Last copy: ${niceTime(it)}" } ?: "No copy yet.")
            if (copies.failed) Notice("The latest copy couldn't be saved. Check that the phone has free space, or save a backup below.")
        }
        Panel(Modifier.padding(horizontal = Edge), gap = 8.dp) {
            Text("Somewhere else", style = MaterialTheme.typography.titleLarge)
            Text("In case you lose the phone, save a backup off it now and then, for example in Google Drive.")
            Muted(ui.lastBackupAt?.let { "Last backup: ${niceTime(it)}" } ?: "No backup yet.")
            MainButton("Save a backup", Modifier.fillMaxWidth(), !ui.busy) { save.launch("buff-${LocalDate.now()}.backup") }
            SideButton("Restore from a file", Modifier.fillMaxWidth(), !ui.busy) { open.launch(arrayOf("*/*")) }
            if (ui.canUndo) Link(model::undoRestore, enabled = !ui.busy) { Text("Undo last restore") }
            if (ui.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            ui.message?.let { Notice(it) }
            Muted("These files aren't locked. Anyone who has one can read your workout and skincare history.")
        }
        Heading("Home screen widgets", Modifier.padding(Edge, 14.dp, Edge, 0.dp))
        Panel(Modifier.padding(horizontal = Edge), gap = 8.dp) {
            Muted("They update silently and never notify you.")
            SideButton("Add workout widget", Modifier.fillMaxWidth()) { scope.launch { GlanceAppWidgetManager(context).requestPinGlanceAppWidget(WorkoutWidgetReceiver::class.java) } }
            SideButton("Add skincare widget", Modifier.fillMaxWidth()) { scope.launch { GlanceAppWidgetManager(context).requestPinGlanceAppWidget(SkinWidgetReceiver::class.java) } }
        }
    }
    ui.toConfirm?.let { found ->
        AlertDialog(
            onDismissRequest = model::cancelRestore,
            title = { Text("Replace everything?") },
            text = { Text("This backup is from ${niceTime(found.createdAt)} and has ${workouts(found.workouts)}. It replaces all data in the app now. You can undo this afterwards.") },
            confirmButton = { Link(model::restore) { Text("Restore") } },
            dismissButton = { Link(model::cancelRestore) { Text("Cancel") } },
        )
    }
}
