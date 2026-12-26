package com.personal.tracker.ui

import android.app.Application
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Color
import com.personal.tracker.domain.bestsIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.personal.tracker.R
import com.personal.tracker.TrackerApplication
import com.personal.tracker.data.*
import com.personal.tracker.domain.SessionSets
import com.personal.tracker.domain.SetDraft
import com.personal.tracker.domain.bestSet
import com.personal.tracker.domain.records
import com.personal.tracker.domain.strengthChange
import com.personal.tracker.domain.strengthPoints
import com.personal.tracker.number
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HistoryViewModel(app: Application) : AndroidViewModel(app) {
    private val repository = (app as TrackerApplication).repository

    /** Null until loaded, so an empty history is not shown by mistake. */
    val history: StateFlow<List<PastWorkout>?> =
        repository.history.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val readings = repository.readings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val food = repository.food.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun edit(block: suspend TrackerRepository.() -> Unit) {
        viewModelScope.launch { repository.block() }
    }
}

private enum class HistoryView { Workouts, Lifts, Muscles, Body }

private class Lift(val id: String, val name: String, val detail: String, val change: String)

/** Every exercise ever done, with the best set of its last session and how its strength has moved. */
private fun lifts(history: List<PastWorkout>) = history.flatMap { w -> w.exercises.map { w.workout.date to it } }.groupBy { it.second.row.item.exerciseId }.map { (id, done) ->
    val sessions = done.map { (date, past) -> SessionSets(date, past.row.item.weightMeaning, past.workingSets) }
    val last = sessions.firstOrNull { it.sets.isNotEmpty() }
    Lift(
        id, done.first().second.row.name, last?.let { "Last ${bestSet(it.sets)!!.text(it.meaning)}" }.orEmpty(),
        // The newest way of counting the weight only, the one the exercise is logged with now.
        records(sessions).firstOrNull()?.let { now -> strengthChange(strengthPoints(now.sessions))?.text(now.meaning) }.orEmpty(),
    )
}.sortedBy { it.name.lowercase() }

@Composable
fun HistoryScreen(modifier: Modifier, model: HistoryViewModel = viewModel()) {
    val loaded by model.history.collectAsStateWithLifecycle()
    // Kept here so that a page is where you left it after looking at one workout or lift.
    val pager = rememberPagerState { HistoryView.entries.size }
    val lists = HistoryView.entries.map { rememberLazyListState() }
    val scope = rememberCoroutineScope()
    val history = loaded ?: return Box(modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
    val readings by model.readings.collectAsStateWithLifecycle()
    var workoutId by rememberSaveable { mutableStateOf<String?>(null) }
    var exerciseId by rememberSaveable { mutableStateOf<String?>(null) }

    val lifts = remember(history) { lifts(history) }
    val past = history.find { it.workout.id == workoutId }
    Pages(past ?: exerciseId, key = { if (it is PastWorkout) it.workout.id else it }, depth = { if (it == null) 0 else 1 }) { open ->
        if (open is PastWorkout) WorkoutDetail(open, model, modifier) { workoutId = null }
        else if (open is String) ExerciseDetail(open, history, modifier) { exerciseId = null }
        else Column(modifier.fillMaxSize()) {
            Box(Modifier.padding(Edge, 10.dp, Edge, 12.dp)) { TabTitle("History") }
            Switcher(HistoryView.entries, HistoryView.entries[pager.currentPage], { it.name }, Modifier.padding(bottom = 6.dp), { pager.currentPage + pager.currentPageOffsetFraction }) { scope.launch { pager.animateScrollToPage(it.ordinal) } }
            HorizontalPager(pager, Modifier.weight(1f), beyondViewportPageCount = 1, verticalAlignment = Alignment.Top) { page -> HistoryPage(HistoryView.entries[page], lists[page], history, lifts, readings, model, { workoutId = it }) { exerciseId = it } }
        }
    }
}

@Composable
private fun HistoryPage(view: HistoryView, list: LazyListState, history: List<PastWorkout>, lifts: List<Lift>, readings: List<Reading>, model: HistoryViewModel, onWorkout: (String) -> Unit, onLift: (String) -> Unit) {
    val week = if (view == HistoryView.Muscles) rememberMuscleWeek(history) else null
    LazyColumn(Modifier.fillMaxSize().melt(), list, contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp)) {
        if (history.isEmpty() && (view == HistoryView.Workouts || view == HistoryView.Lifts)) item { Muted("Finished workouts will appear here.", Modifier.padding(horizontal = Edge)) }
        if (view == HistoryView.Muscles) {
            week?.let { muscleMap(it) }
        } else if (view == HistoryView.Body) {
            item { val food by model.food.collectAsStateWithLifecycle(); BodyLog(readings, food, model::edit) }
        } else if (view == HistoryView.Lifts) {
            items(lifts.chunked(2), key = { it.first().id }) { pair ->
                Row(Modifier.padding(horizontal = Edge, vertical = 5.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { LiftCard(it, Modifier.weight(1f).fillMaxHeight()) { onLift(it.id) } }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        } else if (history.isNotEmpty()) {
            item { FiveWeeks(history) }
            history.groupBy { it.workout.date.take(7) }.forEach { (month, workouts) ->
                item(key = month) { Heading(LocalDate.parse("$month-01").format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)), Modifier.padding(Edge, 20.dp, Edge, 6.dp)) }
                items(workouts, key = { it.workout.id }) { past ->
                    val some = past.exercises.isNotEmpty()
                    ListRow({ DateBlock(past.workout.date) }, past.dayName ?: "Workout", if (some) past.size() else past.workout.note, trail = { if (some) TrainedThumbnail(past, Modifier.flies("trained ${past.workout.id}")) }) { onWorkout(past.workout.id) }
                }
            }
        }
    }
}

/** One lift: the body doing it, with its last session and how its strength has moved. */
@Composable
private fun LiftCard(lift: Lift, modifier: Modifier, onClick: () -> Unit) = Column(modifier.clickable(onClick = onClick).card().padding(6.dp)) {
    Box {
        Thumbnail(lift.id, lift.name, Modifier.flies("lift ${lift.id}").fillMaxWidth().aspectRatio(1.2f))
        if (lift.change.isNotEmpty()) Text(lift.change, Modifier.align(Alignment.TopEnd).padding(6.dp).background(look.card, CircleShape).padding(9.dp, 3.dp), style = MaterialTheme.typography.labelMedium, color = if (lift.change.startsWith("Up")) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Text(lift.name, Modifier.padding(8.dp, 10.dp, 8.dp, 2.dp), style = MaterialTheme.typography.titleSmall)
    Text(lift.detail.replace(" × ", "\u00A0×\u00A0"), Modifier.padding(8.dp, 0.dp, 8.dp, 8.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** The last five weeks: what they add up to, then the days, Monday first. Trained days are lit; the others are only dates, not failures. */
@Composable
private fun FiveWeeks(history: List<PastWorkout>) {
    val today = LocalDate.now()
    val start = today.with(DayOfWeek.MONDAY).minusWeeks(4)
    val recent = remember(history, start) { history.filter { LocalDate.parse(it.workout.date) >= start } }
    val trained = remember(recent) { recent.map { it.workout.date }.toSet() }
    val sets = recent.sumOf { it.setCount }
    val bests = remember(history, start) { recent.sumOf { bestsIn(it, history).size } }
    Column(Modifier.padding(horizontal = Edge), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Stat("${trained.size}", if (trained.size == 1) "Workout" else "Workouts", R.drawable.ic_workout)
            Stat("$sets", if (sets == 1) "Set" else "Sets", R.drawable.ic_sets)
            Stat("$bests", if (bests == 1) "New best" else "New bests", R.drawable.ic_best)
        }
        Panel(Modifier.semantics(mergeDescendants = true) { contentDescription = "${trained.size} training days in the last five weeks" }, padding = PaddingValues(12.dp, 14.dp), gap = 5.dp) {
            Text("Last five weeks", Modifier.padding(start = 4.dp, bottom = 4.dp), style = MaterialTheme.typography.titleSmall)
            Row {
                listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEach { Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            repeat(5) { week ->
                Row {
                    repeat(7) { d ->
                        val day = start.plusDays(week * 7L + d)
                        val lit = day.toString() in trained
                        Box(Modifier.weight(1f).height(36.dp), Alignment.Center) {
                            if (lit) Box(Modifier.size(36.dp).background(look.action, CircleShape))
                            else if (day == today) Box(Modifier.size(36.dp).border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape))
                            if (day <= today) Text("${day.dayOfMonth}", style = number(15), color = if (lit) Color.White else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ListRow(lead: @Composable () -> Unit, title: String, detail: String, trail: @Composable () -> Unit = {}, onClick: () -> Unit) = CardRow(onClick = onClick) {
    lead()
    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        if (detail.isNotEmpty()) Muted(detail)
    }
    trail()
}

@Composable
private fun DateBlock(iso: String) {
    val (weekday, day) = niceDate(iso).split(" ")
    Column(Modifier.size(58.dp, 75.dp).background(look.raised, MaterialTheme.shapes.extraSmall), Arrangement.Center, Alignment.CenterHorizontally) {
        Text(day, style = number(26))
        Text(weekday, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun WorkoutDetail(past: PastWorkout, model: HistoryViewModel, modifier: Modifier, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    var editing by remember { mutableStateOf<Pair<PastExercise, SetEntry>?>(null) }
    var adding by remember { mutableStateOf<PastExercise?>(null) }
    var noting by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val title = "${past.dayName ?: "Workout"}, ${niceDate(past.workout.date)}"

    LazyColumn(modifier.fillMaxSize().melt(), contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Column(Modifier.padding(horizontal = Edge)) {
                PageTitle(past.dayName ?: "Workout", onBack, niceDate(past.workout.date))
                Muted(listOfNotNull(past.size().takeIf { past.setCount > 0 }, past.workout.note.ifEmpty { null }).joinToString("\n"))
            }
            if (past.exercises.isNotEmpty()) {
                TrainedBody(past, Modifier.flies("trained ${past.workout.id}").fillMaxWidth().aspectRatio(BODY_WIDTH / BODY_HEIGHT))
                Muted("Tap a set to change it.", Modifier.padding(horizontal = Edge))
            }
        }
        items(past.exercises, key = { it.row.item.id }) { exercise ->
            val item = exercise.row.item
            Panel(Modifier.padding(horizontal = Edge), padding = PaddingValues(10.dp)) {
                Row(Modifier.padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Thumbnail(item.exerciseId, exercise.row.name)
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(exercise.row.name, style = MaterialTheme.typography.titleMedium)
                        if (item.pain) Text("Pain or discomfort noted", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                        if (item.note.isNotEmpty()) Muted(item.note)
                    }
                    IconAction(R.drawable.ic_plus, "Add a missed set of ${exercise.row.name}") { adding = exercise }
                }
                SetRows(exercise.sets, item.weightMeaning) { editing = exercise to it }
            }
        }
        item {
            Row(Modifier.padding(horizontal = 8.dp)) {
                Link({ noting = true }) { Text(if (past.workout.note.isEmpty()) "Add note" else "Edit note") }
                Spacer(Modifier.weight(1f))
                Link({ deleting = true }) { Text("Delete workout", color = MaterialTheme.colorScheme.error) }
            }
        }
    }

    editing?.let { (exercise, set) ->
        SetDialog(
            "Edit set", exercise.row.item.weightMeaning, SetDraft(set.weightKg, set.reps), set,
            onDelete = { model.edit { deleteSet(set.id) }; editing = null },
            onDismiss = { editing = null },
        ) { draft, type, reserve ->
            model.edit { editSet(set.id, draft, type, reserve) }
            editing = null
        }
    }
    adding?.let { exercise ->
        val last = exercise.sets.last()
        SetDialog("Add set", exercise.row.item.weightMeaning, SetDraft(last.weightKg, last.reps), onDismiss = { adding = null }) { draft, _, _ ->
            model.edit { logSet(exercise.row.item.id, draft, SetType.WORKING) }
            adding = null
        }
    }
    if (noting) {
        var note by remember { mutableStateOf(past.workout.note) }
        AlertDialog(
            onDismissRequest = { noting = false },
            title = { Text("Workout note") },
            text = { OutlinedTextField(note, { note = it }, label = { Text("Note") }) },
            confirmButton = { Link({ noting = false; model.edit { setWorkoutNote(past.workout.id, note) } }) { Text("Save") } },
            dismissButton = { Link({ noting = false }) { Text("Cancel") } },
        )
    }
    if (deleting) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text("Delete this workout?") },
            text = { Text("$title and its ${past.setCount} sets will be removed. This can't be undone.") },
            confirmButton = { Link({ deleting = false; model.edit { deleteWorkout(past.workout.id) }; onBack() }) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { Link({ deleting = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun ExerciseDetail(exerciseId: String, history: List<PastWorkout>, modifier: Modifier, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val past = history.flatMap { workout -> workout.exercises.filter { it.row.item.exerciseId == exerciseId }.map { workout.workout.date to it } }
    val name = past.firstOrNull()?.second?.row?.name
    var showGuide by remember { mutableStateOf(false) }
    if (showGuide) GuideSheet(exerciseId, name.orEmpty()) { showGuide = false }
    val records = records(past.map { (date, it) -> SessionSets(date, it.row.item.weightMeaning, it.workingSets) })
    LazyColumn(modifier.fillMaxSize().melt(), contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Column(Modifier.padding(horizontal = Edge)) { PageTitle(name ?: "No sessions left", onBack) }
            WideFilm(exerciseId, 290.dp, flies = "lift $exerciseId") { showGuide = true }
        }
        items(records, key = { it.meaning }) { record ->
            Column(Modifier.padding(horizontal = Edge), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Panel { StrengthTrend(record) }
                Panel(gap = 10.dp) {
                    Heading("Sessions")
                    Muted("Heaviest set: ${record.best.text(record.meaning)}")
                    record.sessions.forEach { session ->
                        HorizontalDivider()
                        Row {
                            Text(niceDate(session.date), Modifier.width(104.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(summary(session.sets), Modifier.weight(1f), style = number(16))
                        }
                    }
                }
            }
        }
    }
}

/** Logged sets, numbered with warm-ups apart. Shared by the workout and history screens. */
@Composable
internal fun SetRows(sets: List<SetEntry>, meaning: WeightMeaning, onEdit: (SetEntry) -> Unit) {
    var working = 0
    sets.forEach { set ->
        HorizontalDivider()
        val label = if (set.type == SetType.WARM_UP) "Warm-up" else "Set ${++working}"
        Row(Modifier.fillMaxWidth().clickable(onClickLabel = "Edit") { onEdit(set) }.heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.padding(start = 6.dp).width(82.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(SetDraft(set.weightKg, set.reps).text(meaning) + (set.repsInReserve?.let { ", $it left" } ?: ""), Modifier.weight(1f), style = number(18))
        }
    }
}
