@file:OptIn(ExperimentalLayoutApi::class)

package com.personal.tracker.ui

import androidx.compose.ui.platform.LocalDensity
import com.personal.tracker.domain.warmUps
import com.personal.tracker.domain.minutes
import com.personal.tracker.domain.plates
import com.personal.tracker.domain.shortSession
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.Canvas
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.personal.tracker.R
import com.personal.tracker.data.*
import com.personal.tracker.data.Target
import com.personal.tracker.domain.SetDraft
import com.personal.tracker.number
import java.time.LocalDate
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun WorkoutScreen(modifier: Modifier = Modifier, model: WorkoutViewModel = viewModel()) {
    val ui by model.ui.collectAsStateWithLifecycle()
    // Asked alongside the start, never before it: without it only the locked-screen alert is lost.
    val askForNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    var showBackup by rememberSaveable { mutableStateOf(false) }
    var showPlan by rememberSaveable { mutableStateOf(false) }
    val history by model.history.collectAsStateWithLifecycle()
    val readings by model.readings.collectAsStateWithLifecycle()
    val food by model.food.collectAsStateWithLifecycle()
    val finished by model.finished.collectAsStateWithLifecycle()
    // A workout without sets is dropped, so it never appears here.
    val page = if (showPlan) Front.Plan else if (showBackup) Front.Settings else history.find { it.workout.id == finished }?.let { Front.Finished(it) } ?: Front.Training(ui)
    Pages(page, key = { if (it is Front.Training) it.state::class else it::class }, depth = { if (it is Front.Training && it.state !is WorkoutUi.Active) 0 else 1 }) { shown -> when (shown) {
        Front.Plan -> CoachScreen(modifier, onBack = { showPlan = false })
        Front.Settings -> BackupScreen(modifier, onBack = { showBackup = false })
        is Front.Finished -> FinishPage(shown.past, history, modifier) { model.finished.value = null }
        is Front.Training -> when (val state = shown.state) {
        WorkoutUi.Loading -> Box(modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
        is WorkoutUi.Choose -> ChooseDay(state.home, readings, food, modifier, model::edit, onBackup = { showBackup = true }, onPlan = { showPlan = true }) { day, sets ->
            model.edit { startWorkout(day, sets) }
            askForNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        is WorkoutUi.Active -> ActiveWorkout(state.workout, model, modifier)
        }
    } }
}

/** What the Workout tab can show. */
private sealed interface Front {
    data object Plan : Front
    data object Settings : Front
    data class Finished(val past: PastWorkout) : Front
    data class Training(val state: WorkoutUi) : Front
}

@Composable
private fun ChooseDay(home: Home, readings: List<Reading>, food: List<FoodEntry>, modifier: Modifier, edit: Edit, onBackup: () -> Unit, onPlan: () -> Unit, onStart: (String, Map<String, Int>) -> Unit) {
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    var guideFor by remember { mutableStateOf<SplitExerciseRow?>(null) }
    var logging by rememberSaveable { mutableStateOf<Daily?>(null) }
    logging?.let { DailySheet(readings, food, it, { logging = null }, edit) }
    val plan = home.days.find { it.day.id == (picked ?: home.suggestedDayId) } ?: home.days.first()
    val scope = rememberCoroutineScope()
    val list = rememberLazyListState()
    var showing by rememberSaveable(plan.day.id) { mutableIntStateOf(0) }
    var length by rememberSaveable { mutableStateOf(Length.Full) }
    val body = rememberBodyMap()
    val own = LocalExercises.current
    val full = plan.exercises.map { it.item.target }
    val short = remember(plan, body, own) { shortSession(plan.exercises.map { it.item.target.sets to body?.trains(it.item.exerciseId, own)?.first.orEmpty() }) }
    val today = if (length == Length.Full) full else full.mapIndexed { i, target -> target.copy(sets = short[i]) }
    fun time(of: Length) = minutes(if (of == Length.Full) full else full.mapIndexed { i, target -> target.copy(sets = short[i]) }.filter { it.sets > 0 })
    Column(modifier.fillMaxSize()) {
        LazyColumn(Modifier.weight(1f).melt(), list, contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                Row(Modifier.padding(Edge, 10.dp, Edge, 0.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Muted(niceDate(LocalDate.now().toString()))
                        TabTitle("${plan.day.name} day")
                    }
                    PillButton("Plan", icon = R.drawable.ic_plan, onClick = onPlan)
                    RoundButton(R.drawable.ic_settings, "Look, backup and widgets", onClick = onBackup)
                }
                Column(Modifier.padding(Edge, 8.dp, Edge, 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val last = home.lastWorkout?.let { last -> "last trained ${home.days.find { it.day.id == last.dayId }?.day?.name ?: "a workout"} ${whenWas(last.date)}" }
                    Muted(if (plan.day.id == home.suggestedDayId) listOfNotNull("Next in your split", last).joinToString(", ") else "Not next in your split, but you can do it today")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FoodPill(food, readings, Modifier.weight(1f)) { logging = Daily.Food }
                        val weight = readings.firstOrNull { it.kind == ReadingKind.BODY_WEIGHT && it.date == LocalDate.now().toString() }
                        PillButton(if (weight == null) "Weigh in" else "${kg(weight.value)} kg", Modifier.weight(1f).semantics { contentDescription = if (weight == null) "Log today's body weight" else "Body weight today ${kg(weight.value)} kilograms. Change" }, R.drawable.ic_scale) { logging = Daily.Weight }
                    }
                    if (home.lastWorkout == null) Panel {
                        Text("Welcome to Buff", style = MaterialTheme.typography.titleMedium)
                        Muted("This is a push, pull, legs split to start with. Make it fit you and your gym in the Split tab. What you log stays on this phone.")
                    }
                    if (home.afterLongGap) Notice("It's been two weeks or more. Starting weights will be about 10% lighter.")
                }
                Switcher(home.days, plan, { it.day.name }) { picked = it.day.id }
            }
            if (plan.exercises.isEmpty()) {
                item { Panel(Modifier.padding(Edge)) { Muted("This day has no exercises yet. Add some in the Split tab.") } }
            } else {
                item {
                    (plan.exercises.getOrNull(showing) ?: plan.exercises.first()).let { row -> WideFilm(row.item.exerciseId, 234.dp) { guideFor = row } }
                    if (short != full.map { it.sets }) Switcher(Length.entries, length, { "${it.name}, ${time(it)} min" }, Modifier.padding(top = 4.dp, bottom = 8.dp)) { length = it }
                }
                itemsIndexed(plan.exercises, key = { _, row -> row.item.id }) { i, row ->
                    val shown = i == showing
                    val out = today[i].sets == 0
                    CardRow(lit = shown, action = "Show", onClick = {
                        showing = i
                        if (list.firstVisibleItemIndex >= FILM) scope.launch { list.animateScrollToItem(FILM) } // bring the film back if it was scrolled away
                    }) {
                        Thumbnail(row.item.exerciseId, row.name, Modifier.size(62.dp, 52.dp))
                        Text(row.name, Modifier.weight(1f).padding(horizontal = 12.dp), style = MaterialTheme.typography.titleMedium, color = if (out) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface)
                        if (out) Text("Left out", Modifier.padding(end = 8.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.outline)
                        else Text(today[i].short(), Modifier.padding(end = 8.dp), style = number(16), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        val count = today.count { it.sets > 0 }
        StartBar("Start ${plan.day.name}", "${if (count == 1) "1 exercise" else "$count exercises"}, about ${time(length)} min", Modifier.padding(horizontal = Edge, vertical = 2.dp), enabled = plan.exercises.isNotEmpty()) {
            onStart(plan.day.id, if (length == Length.Full) emptyMap() else plan.exercises.mapIndexed { i, row -> row.item.exerciseId to short[i] }.toMap())
        }
    }
    guideFor?.let { GuideSheet(it.item.exerciseId, it.name) { guideFor = null } }
}

/** The film's place in the list above. */
private const val FILM = 1

/** Short is for days with little time: one exercise for each main muscle. */
private enum class Length { Full, Short }

private fun Target.short() = "$sets × $repMin–$repMax"

internal fun Target.text() = "$sets sets of $repMin–$repMax"

@Composable
private fun ActiveWorkout(open: OpenWorkout, model: WorkoutViewModel, modifier: Modifier) {
    val drafts by model.drafts.collectAsStateWithLifecycle()
    var expanded by rememberSaveable(open.workout.id) { mutableStateOf(open.exercises.firstOrNull { !it.isDone }?.id) }
    // After a swap or removal the opened card is gone, so open the next unfinished one.
    val shown = expanded?.let { id -> if (open.exercises.any { it.id == id }) id else open.exercises.firstOrNull { !it.isDone }?.id }
    var editingSet by remember { mutableStateOf<Pair<ExerciseInWorkout, SetEntry>?>(null) }
    var typing by remember { mutableStateOf<ExerciseInWorkout?>(null) }
    var options by remember { mutableStateOf<ExerciseInWorkout?>(null) }
    var picking by remember { mutableStateOf<Picking?>(null) }
    var guideFor by remember { mutableStateOf<ExerciseInWorkout?>(null) }
    var finishing by remember { mutableStateOf(false) }

    // The opened exercise starts at the top, so its film, sets and weights fit on one screen.
    val list = rememberLazyListState()
    val current = open.exercises.find { it.id == shown }
    // Once a set is logged the film moves up out of the way, so the table stays in view beside the rest timer.
    val film = with(LocalDensity.current) { FilmHeight.roundToPx() }
    LaunchedEffect(shown, current?.sets?.isEmpty()) {
        val at = open.exercises.indexOfFirst { it.id == shown }
        if (at >= 0) list.animateScrollToItem(at + if (open.afterLongGap) 1 else 0, if (current?.sets?.isEmpty() == false) film else 0)
    }
    val touch = LocalHapticFeedback.current
    fun log(exercise: ExerciseInWorkout, type: SetType, draft: SetDraft = drafts[exercise.id] ?: exercise.draft) {
        touch.performHapticFeedback(HapticFeedbackType.Confirm)
        model.log(exercise, draft, type)
    }
    val body = rememberBodyMap()
    val own = LocalExercises.current
    fun warmUpsLeft(exercise: ExerciseInWorkout): List<SetDraft> {
        if (exercise.workingSets.isNotEmpty() || body == null) return emptyList()
        val worked = open.exercises.filter { it.workingSets.isNotEmpty() }.flatMap { body.trains(it.row.item.exerciseId, own)?.let { (main, help) -> main + help }.orEmpty() }
        val main = body.trains(exercise.row.item.exerciseId, own)?.first.orEmpty()
        val weight = exercise.row.weight
        return warmUps((drafts[exercise.id] ?: exercise.draft).weightKg, weight.stepKg, exercise.row.item.target.restSeconds >= 120, main.none { it in worked }, if (weight.meaning == WeightMeaning.TOTAL) weight.barKg else 0.0)
            .drop(exercise.sets.size)
    }

    Column(modifier.fillMaxSize()) {
        Column(Modifier.padding(start = Edge, end = Edge, top = 8.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Column(Modifier.weight(1f)) {
                TabTitle(open.dayName ?: "Workout")
                val minutes by produceState(0L, open.workout.startedAt) {
                    while (true) {
                        value = (System.currentTimeMillis() - open.workout.startedAt) / 60_000
                        delay(10_000)
                    }
                }
                Muted("${open.exercises.count { it.isDone }} of ${open.exercises.size} done" + if (minutes in 1..300) ", $minutes min" else "")
              }
                PillButton("Finish", icon = R.drawable.ic_check) { finishing = true }
            }
            Progress(open.exercises)
        }
        LazyColumn(Modifier.weight(1f).melt(18.dp), list, contentPadding = PaddingValues(bottom = 18.dp)) {
            if (open.afterLongGap) item { Column(Modifier.padding(Edge, 0.dp, Edge, 14.dp)) { Notice("First session after a break, so weights start about 10% lighter.") } }
            items(open.exercises, key = { it.id }) { exercise ->
                Box(Modifier.animateItem()) { ExerciseRow(
                    exercise = exercise,
                    draft = drafts[exercise.id] ?: exercise.draft,
                    expanded = shown == exercise.id,
                    onExpand = { expanded = it },
                    onDraft = { model.setDraft(exercise.id, it) },
                    warmUps = if (shown == exercise.id) warmUpsLeft(exercise) else emptyList(),
                    onLog = { log(exercise, it) },
                    onWarmUp = { log(exercise, SetType.WARM_UP, it) },
                    onEditSet = { editingSet = exercise to it },
                    onOptions = { options = exercise },
                    onGuide = { guideFor = exercise },
                ) }
            }
            item { PillButton("Add exercise", Modifier.padding(Edge, 8.dp), R.drawable.ic_plus) { picking = Picking.Add } }
        }
        val latest = open.exercises.flatMap { it.sets }.maxByOrNull { it.stamps.createdAt }?.takeIf { it.type == SetType.WORKING && it.repsInReserve == null }
        RestBar(model) {
            if (latest != null) RepsLeft { left -> model.edit { editSet(latest.id, SetDraft(latest.weightKg, latest.reps), latest.type, left) } }
        }
        if (current != null) {
            val next = open.exercises.let { all -> all.drop(all.indexOf(current) + 1).firstOrNull { !it.isDone } ?: all.firstOrNull { !it.isDone } }
            Dock(current, drafts[current.id] ?: current.draft, { model.setDraft(current.id, it) }, { typing = current }) {
                val wide = Modifier.fillMaxWidth()
                if (!current.isDone) MainButton("Log set ${current.workingSets.size + 1}", wide) { log(current, SetType.WORKING) }
                else if (next != null) MainButton("Next: ${next.row.name}", wide) { expanded = next.id }
                else MainButton("Finish workout", wide) { finishing = true }
            }
        }
    }

    guideFor?.let { GuideSheet(it.row.item.exerciseId, it.row.name) { guideFor = null } }
    typing?.let { exercise ->
        SetDialog("Next set", exercise.row.item.weightMeaning, drafts[exercise.id] ?: exercise.draft, onDismiss = { typing = null }) { draft, _, _ ->
            model.setDraft(exercise.id, draft)
            typing = null
        }
    }
    editingSet?.let { (exercise, set) ->
        SetDialog(
            "Edit set", exercise.row.item.weightMeaning, SetDraft(set.weightKg, set.reps), set,
            onDelete = { model.edit { deleteSet(set.id) }; editingSet = null },
            onDismiss = { editingSet = null },
        ) { draft, type, reserve ->
            model.edit { editSet(set.id, draft, type, reserve) }
            editingSet = null
        }
    }
    options?.let { exercise ->
        OptionsDialog(
            exercise,
            onDismiss = { options = null },
            onSwap = { options = null; picking = Picking.Swap(exercise.id) },
            onRemove = { options = null; model.edit { removeExercise(exercise.id) } },
        ) { note, pain, weight, settings ->
            options = null
            model.edit {
                setNote(exercise.id, note)
                setPain(exercise.id, pain)
                if (settings.trim() != exercise.row.settings) setSettings(exercise.id, settings)
                if (weight != exercise.row.weight) setWeightInfo(exercise.id, weight)
            }
        }
    }
    picking?.let { mode ->
        val all by model.exercises.collectAsStateWithLifecycle()
        PickExercise(if (mode is Picking.Swap) "Swap for" else "Add exercise", all, { picking = null }, like = (mode as? Picking.Swap)?.let { swap -> open.exercises.find { it.id == swap.id }?.row?.item?.exerciseId }, today = open.exercises.map { it.row.item.exerciseId }.toSet()) { chosen ->
            picking = null
            model.edit {
                val exerciseId = chosen()
                if (mode is Picking.Swap) swapExercise(mode.id, exerciseId) else addExercise(open.workout.id, exerciseId)
            }
        }
    }
    if (finishing) {
        val sets = open.exercises.sumOf { it.sets.size }
        AlertDialog(
            onDismissRequest = { finishing = false },
            title = { Text(if (sets == 0) "Discard workout?" else "Finish workout?") },
            text = { Text(if (sets == 0) "No sets are logged, so nothing will be saved." else if (sets == 1) "1 set logged." else "$sets sets logged.") },
            confirmButton = { Link({ finishing = false; model.finish(open.workout.id) }) { Text(if (sets == 0) "Discard" else "Finish") } },
            dismissButton = { Link({ finishing = false }) { Text("Keep going") } },
        )
    }
}

private sealed interface Picking {
    data object Add : Picking
    data class Swap(val id: String) : Picking
}

@Composable
private fun ExerciseRow(
    exercise: ExerciseInWorkout,
    draft: SetDraft,
    expanded: Boolean,
    onExpand: (String?) -> Unit,
    onDraft: (SetDraft) -> Unit,
    warmUps: List<SetDraft>,
    onLog: (SetType) -> Unit,
    onWarmUp: (SetDraft) -> Unit,
    onEditSet: (SetEntry) -> Unit,
    onOptions: () -> Unit,
    onGuide: () -> Unit,
) {
    val item = exercise.row.item
    val target = item.target
    if (!expanded) {
        CardRow(onClick = { onExpand(exercise.id) }) {
            Thumbnail(item.exerciseId, exercise.row.name)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(exercise.row.name, style = MaterialTheme.typography.titleMedium)
                Muted(if (exercise.sets.isEmpty()) target.text() else summary(exercise.workingSets.map { SetDraft(it.weightKg, it.reps) }))
                if (item.pain) Text("Pain or discomfort noted", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }
            if (exercise.isDone) Box(Modifier.padding(end = 8.dp).size(30.dp).background(look.action, CircleShape), Alignment.Center) { Icon(painterResource(R.drawable.ic_check), "Done", Modifier.size(18.dp), tint = Color.White) }
            else Text("${exercise.workingSets.size}/${target.sets}", Modifier.padding(end = 10.dp), style = number(17), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    val guide = rememberGuide(item.exerciseId)
    Column(Modifier.rises()) {
        WideFilm(
            item.exerciseId, FilmHeight, onGuide = onGuide,
            corner = { platesEachSide(exercise.row.weight, guide?.plates == true, draft.weightKg)?.let { PlateStack(it, Modifier.align(Alignment.TopEnd).padding(Edge, 6.dp)) } },
        )
        Column(Modifier.fillMaxWidth().clickable(onClickLabel = "Close") { onExpand(null) }.padding(Edge, 8.dp, Edge, 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(exercise.row.name, style = MaterialTheme.typography.headlineMedium)
            guide?.let { Text(it.think, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            if (exercise.row.settings.isNotEmpty()) Text(exercise.row.settings, style = MaterialTheme.typography.titleMedium)
            exercise.newBest?.let { Text("New best: ${it.text(item.weightMeaning)}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.secondary) }
            if (item.pain) Text("Pain or discomfort noted", color = MaterialTheme.colorScheme.error)
            if (item.note.isNotEmpty()) Muted(item.note)
        }
        SetTable(exercise, warmUps, onWarmUp, onEditSet)
        exercise.hint?.takeIf { !exercise.isDone }?.let { hint ->
            Row(Modifier.padding(start = Edge, end = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Muted(hint.text, Modifier.weight(1f))
                if (hint.draft?.weightKg != null && hint.draft.weightKg != draft.weightKg) Link({ onDraft(hint.draft) }) { Text("Use ${kg(hint.draft.weightKg)} kg") }
            }
        }
        Row(Modifier.fillMaxWidth().padding(8.dp, 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            if (warmUps.isEmpty()) Link({ onLog(if (exercise.isDone) SetType.WORKING else SetType.WARM_UP) }) { Text(if (exercise.isDone) "Log an extra set" else "Log warm-up") } else Spacer(Modifier)
            Link(onOptions) { Text("Seat, note, swap") }
        }
    }
}

private val FilmHeight = 180.dp

/** One segment per planned set, grouped by exercise, filling as sets are logged. */
@Composable
private fun Progress(exercises: List<ExerciseInWorkout>) = Row(Modifier.fillMaxWidth().height(5.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    exercises.forEach { exercise ->
        val sets = exercise.row.item.target.sets
        Row(Modifier.weight(sets.toFloat()), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            repeat(sets) { i ->
                    val full by animateFloatAsState(if (i < exercise.workingSets.size) 1f else 0f, spring(dampingRatio = .8f, stiffness = 200f), label = "set")
                    val lit = look.working
                    Box(Modifier.weight(1f).fillMaxHeight().background(MaterialTheme.colorScheme.outlineVariant, CircleShape).drawBehind { if (full > 0f) drawRoundRect(lit, size = Size(size.width * full.coerceAtMost(1f), size.height), cornerRadius = CornerRadius(size.height / 2)) })
            }
        }
    }
}

/** The logbook page: last time beside today, set by set. The lit row is the one to do now. Tap a logged set to change it. */
@Composable
private fun SetTable(exercise: ExerciseInWorkout, warmUps: List<SetDraft>, onWarmUp: (SetDraft) -> Unit, onEdit: (SetEntry) -> Unit) = Panel(Modifier.padding(horizontal = Edge), padding = PaddingValues(6.dp)) {
    fun text(set: SetDraft?) = when {
        set == null -> "–"
        set.weightKg == null -> "${set.reps}"
        else -> "${kg(set.weightKg)} × ${set.reps}"
    }
    val head = MaterialTheme.typography.labelMedium
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.padding(12.dp, 6.dp)) {
        Text(exercise.row.item.target.let { "${it.repMin}–${it.repMax} reps" }, Modifier.weight(1f), style = head, color = quiet)
        Text("Last time", Modifier.weight(1.2f), style = head, color = quiet)
        Text("Today", Modifier.weight(1.2f), style = head, color = quiet)
    }
    var working = 0
    exercise.sets.forEach { set ->
        val warmUp = set.type == SetType.WARM_UP
        if (!warmUp) working++
        SetRow(if (warmUp) "Warm-up" else "$working", if (warmUp) "" else text(exercise.lastSession.getOrNull(working - 1)), text(SetDraft(set.weightKg, set.reps)), false, set.repsInReserve) { onEdit(set) }
    }
    warmUps.firstOrNull()?.let { next ->
        Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Muted("Warm-up", Modifier.weight(1f))
            Row(Modifier.weight(2.4f), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(text(next), style = number(20))
                Muted(if (warmUps.size > 1) "then ${text(warmUps[1])}" else "", Modifier.weight(1f))
                Link({ onWarmUp(next) }, Modifier.offset(x = 12.dp)) { Text("Log") }
            }
        }
    }
    for (n in working + 1..exercise.row.item.target.sets) SetRow("$n", text(exercise.lastSession.getOrNull(n - 1)), "", n == working + 1, onEdit = null)
}

@Composable
private fun SetRow(label: String, last: String, today: String, now: Boolean, left: Int? = null, onEdit: (() -> Unit)?) {
    val back by animateColorAsState(if (now) look.raised else look.card, label = "row")
        Row(Modifier.clip(MaterialTheme.shapes.extraSmall).background(back).then(if (onEdit == null) Modifier else Modifier.clickable(onClickLabel = "Edit", onClick = onEdit)).heightIn(min = 44.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), style = if (label.length > 2) MaterialTheme.typography.bodyMedium else number(20), color = if (now) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
            Text(last, Modifier.weight(1.2f), style = number(20), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.weight(1.2f), verticalAlignment = Alignment.CenterVertically) {
                Text(today, style = number(20))
                if (left != null) Text("$left left", Modifier.padding(start = 8.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
}

/** Asked while resting, about the set just done: one tap, or ignore it. Reps to spare at the end mean the weight can go up. */
@Composable
private fun RepsLeft(onPick: (Int) -> Unit) = Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
    Text("Reps left?", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
    for (n in 0..4) {
        Box(
            Modifier.size(40.dp).clickable { onPick(n) }.background(look.raised, CircleShape).semantics { contentDescription = if (n == 4) "4 or more reps left" else "$n reps left" },
            Alignment.Center,
        ) { Text(if (n == 4) "4+" else "$n", style = number(17)) }
    }
}

/** The plates on one side for this weight, or null when plates have nothing to do with it. */
private fun platesEachSide(weight: WeightInfo, plateMachine: Boolean, kg: Double?): List<Double>? = when {
    kg == null -> null
    weight.meaning == WeightMeaning.TOTAL && weight.barKg > 0 -> plates((kg - weight.barKg) / 2)
    weight.meaning == WeightMeaning.PER_SIDE && plateMachine -> plates(kg)
    else -> null
}

/** One end of the bar, loaded. Heavier plates stand taller and thicker, as on the rack. */
@Composable
private fun PlateStack(plates: List<Double>, modifier: Modifier) = Column(modifier.semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(5.dp)) {
    val edge = MaterialTheme.colorScheme.secondary
    val fill = MaterialTheme.colorScheme.secondaryContainer
    Canvas(Modifier.size(64.dp, 34.dp)) {
        val line = 1.2.dp.toPx()
        val mid = size.height / 2
        drawLine(edge, Offset(0f, mid), Offset(size.width, mid), 3.dp.toPx())
        var x = 10.dp.toPx()
        drawRect(edge, Offset(x - 4.dp.toPx(), mid - 5.dp.toPx()), Size(3.dp.toPx(), 10.dp.toPx()))
        for (plate in plates) {
            val part = (plate / 20).toFloat()
            val at = Offset(x, mid - size.height * (.36f + .64f * part) / 2)
            val area = Size((4 + 4 * part).dp.toPx(), size.height * (.36f + .64f * part))
            drawRoundRect(fill, at, area, CornerRadius(1.5.dp.toPx()))
            drawRoundRect(edge, at, area, CornerRadius(1.5.dp.toPx()), Stroke(line))
            x += area.width + 1.5.dp.toPx()
        }
    }
    Text(plates.joinToString(" + ", transform = ::kg), style = number(16))
    Text("on each side", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Weight, reps and the next step, always under the thumb wherever the list is scrolled to. */
@Composable
private fun Dock(exercise: ExerciseInWorkout, draft: SetDraft, onDraft: (SetDraft) -> Unit, onType: () -> Unit, action: @Composable () -> Unit) = Column(
    Modifier.padding(horizontal = 10.dp).card(MaterialTheme.shapes.extraLarge).padding(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
) {
    val step = exercise.row.weightStepKg
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        if (draft.weightKg != null) {
            Stepper("weight", kg(draft.weightKg), exercise.row.item.weightMeaning.unit(), Modifier.weight(1.15f), onType,
                { onDraft(draft.copy(weightKg = maxOf(0.0, draft.weightKg - step))) }, { onDraft(draft.copy(weightKg = draft.weightKg + step)) })
        }
        Stepper("reps", draft.reps.toString(), "reps", Modifier.weight(1f), onType,
            { onDraft(draft.copy(reps = maxOf(1, draft.reps - 1))) }, { onDraft(draft.copy(reps = draft.reps + 1)) })
    }
    action()
}

@Composable
private fun Stepper(label: String, value: String, unit: String, modifier: Modifier, onType: () -> Unit, onLess: () -> Unit, onMore: () -> Unit) =
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        StepButton(R.drawable.ic_minus, "Less $label", onLess)
        Column(Modifier.weight(1f).clickable(onClickLabel = "Type a number", onClick = onType), horizontalAlignment = Alignment.CenterHorizontally) {
            Rolling(value, number(when (value.length) { in 0..3 -> 36; 4 -> 29; else -> 24 }))
            // Shrinks rather than losing "side", which would change what the number means.
            val size = MaterialTheme.typography.labelSmall.fontSize
            Text(unit, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false, autoSize = TextAutoSize.StepBased(minFontSize = size * .6f, maxFontSize = size))
        }
        StepButton(R.drawable.ic_plus, "More $label", onMore)
    }

@Composable
private fun StepButton(icon: Int, label: String, onClick: () -> Unit) =
    Box(Modifier.size(48.dp).clickable(onClickLabel = label, onClick = onClick).background(look.raised, CircleShape), Alignment.Center) { Icon(painterResource(icon), label, tint = MaterialTheme.colorScheme.onSurface) }

@Composable
private fun RestBar(model: WorkoutViewModel, below: @Composable () -> Unit) {
    val endsAt by model.timer.endsAt.collectAsStateWithLifecycle()
    // The last rest stays readable while the bar folds away.
    val kept = remember { longArrayOf(0) }
    endsAt?.let { kept[0] = it }
    AnimatedVisibility(endsAt != null, enter = expandVertically(spring(dampingRatio = .8f, stiffness = 380f)) + fadeIn(), exit = shrinkVertically() + fadeOut()) { Resting(model, kept[0], below) }
}

@Composable
private fun Resting(model: WorkoutViewModel, end: Long, below: @Composable () -> Unit) {
    val left = remember(end) { mutableLongStateOf(end - System.currentTimeMillis()) }
    LaunchedEffect(end) {
        while (true) {
            left.longValue = end - System.currentTimeMillis()
            delay(50)
        }
    }
    val seconds by remember(end) { derivedStateOf { (maxOf(0, left.longValue) + 999) / 1000 } }
    val full = MaterialTheme.colorScheme.secondaryContainer
    // The lit part runs out with the rest, so a glance is enough. Only the drawing follows it, twenty times a second.
    Column(Modifier.padding(horizontal = 10.dp).padding(bottom = 8.dp)) {
        Row(
            Modifier.card(CircleShape).drawBehind { drawRect(full, size = Size(size.width * (left.longValue.toFloat() / (end - model.timer.startedAt).coerceAtLeast(1)).coerceIn(0f, 1f), size.height)) }.fillMaxWidth().padding(6.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(42.dp).background(look.action, CircleShape), Alignment.Center) { Icon(painterResource(R.drawable.ic_timer), null, Modifier.size(22.dp), tint = Color.White) }
            Text("Rest %d:%02d".format(seconds / 60, seconds % 60), Modifier.weight(1f).padding(start = 12.dp), style = number(22))
            Link({ model.timer.extend(30) }) { Text("+30 s") }
            Link({ model.timer.cancel() }) { Text("Skip") }
        }
        below()
    }
}
