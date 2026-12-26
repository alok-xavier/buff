package com.personal.tracker.ui

import com.personal.tracker.domain.FULL_SETS
import com.personal.tracker.domain.Trained
import com.personal.tracker.domain.muscleLoad
import java.time.LocalDate
import android.app.Application
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.personal.tracker.R
import com.personal.tracker.TrackerApplication
import com.personal.tracker.data.*
import com.personal.tracker.data.Target
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SplitViewModel(app: Application) : AndroidViewModel(app) {
    private val repository = (app as TrackerApplication).repository
    val split = repository.split.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val exercises = repository.exercises.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun edit(block: suspend TrackerRepository.() -> Unit) {
        viewModelScope.launch { repository.block() }
    }
}

private fun rest(seconds: Int) = "rest %d:%02d".format(seconds / 60, seconds % 60)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SplitScreen(modifier: Modifier, model: SplitViewModel = viewModel()) {
    val split by model.split.collectAsStateWithLifecycle()
    var dayId by rememberSaveable { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<SplitExerciseRow?>(null) }
    var ordering by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    var addingDay by remember { mutableStateOf(false) }
    var editingDay by remember { mutableStateOf(false) }
    val plan = split.find { it.day.id == dayId } ?: split.firstOrNull()
        ?: return Box(modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }

    LazyColumn(modifier.fillMaxSize().melt(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Row(Modifier.padding(Edge, 10.dp, Edge, 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { TabTitle("Split") }
                PillButton("Edit day") { editingDay = true }
            }
            Switcher(split, plan, { it.day.name }) { dayId = it.day.id }
            Muted("Tap an exercise to change it. Changes apply from the next workout you start.", Modifier.padding(Edge, 10.dp, Edge, 6.dp))
        }
        itemsIndexed(plan.exercises, key = { _, row -> row.item.id }) { i, row ->
            CardRow(onClick = { editing = row }, action = "Edit") {
                    Thumbnail(row.item.exerciseId, row.name)
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(row.name, style = MaterialTheme.typography.titleMedium)
                        Muted("${row.item.target.text()}, ${rest(row.item.target.restSeconds)}")
                    }
                    if (ordering) {
                        IconAction(R.drawable.ic_up, "Move ${row.name} up", i > 0) { model.edit { moveInSplit(row.item.id, -1) } }
                        IconAction(R.drawable.ic_down, "Move ${row.name} down", i < plan.exercises.lastIndex) { model.edit { moveInSplit(row.item.id, 1) } }
                    }
            }
        }
        item {
            FlowRow(Modifier.padding(Edge, 8.dp), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
                PillButton("Add exercise", icon = R.drawable.ic_plus) { picking = true }
                if (plan.exercises.size > 1) PillButton(if (ordering) "Done moving" else "Change order") { ordering = !ordering }
                PillButton("Add day") { addingDay = true }
            }
        }
        item { Round(split) }
    }

    editing?.let { row ->
        TargetDialog(row, onDismiss = { editing = null }, onRemove = { model.edit { removeFromSplit(row.item.id) }; editing = null }) { target, weight ->
            model.edit { editSplitExercise(row.item.id, target, weight) }
            editing = null
        }
    }
    if (picking) {
        val all by model.exercises.collectAsStateWithLifecycle()
        val used = plan.exercises.map { it.item.exerciseId }.toSet()
        PickExercise("Add to ${plan.day.name}", all, { picking = false }, used) { chosen ->
            picking = false
            model.edit { addToSplit(plan.day.id, chosen()) }
        }
    }
    if (addingDay) {
        DayDialog("New day", "", onDismiss = { addingDay = false }) { name ->
            addingDay = false
            model.edit { dayId = addDay(name) }
        }
    }
    if (editingDay) {
        val index = split.indexOf(plan)
        DayDialog(
            "Edit day", plan.day.name, onDismiss = { editingDay = false },
            extra = {
                Row {
                    Link({ model.edit { moveDay(plan.day.id, -1) } }, enabled = index > 0) { Text("Earlier") }
                    Link({ model.edit { moveDay(plan.day.id, 1) } }, enabled = index < split.lastIndex) { Text("Later") }
                }
                Muted("Order: ${split.joinToString() { it.day.name }}")
                if (split.size > 1) {
                    Link({ editingDay = false; model.edit { deleteDay(plan.day.id) } }) { Text("Delete day", color = MaterialTheme.colorScheme.error) }
                    Muted("Past workouts stay in History.")
                }
            },
        ) { name ->
            editingDay = false
            model.edit { renameDay(plan.day.id, name) }
        }
    }
}

/** What the whole split trains when every day is done once, so a muscle that gets too little shows before weeks go by. */
@Composable
private fun Round(split: List<DayPlan>) {
    val body = rememberBodyMap() ?: return
    val own = LocalExercises.current
    val loads = remember(split, body, own) {
        val today = LocalDate.now()
        muscleLoad(body.muscles, split.flatMap { it.exercises }.mapNotNull { row -> body.trains(row.item.exerciseId, own)?.let { (main, help) -> Trained(today, row.name, row.item.target.sets, main, help) } }, today)
    }
    if (loads.all { it.sets == 0.0 }) return
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    Column(Modifier.padding(top = 18.dp)) {
        Heading("One round of your split", Modifier.padding(horizontal = Edge))
        Muted("Every day done once, which is roughly your week. Stronger colour means more sets, up to 10. Tap a muscle for its number.", Modifier.padding(Edge, 4.dp, Edge, 6.dp))
        Box(Modifier.fillMaxWidth()) {
            Bodies(loads.associate { it.muscle to (it.sets / FULL_SETS).coerceAtMost(1.0).toFloat() }, Modifier.fillMaxWidth().aspectRatio(BODY_WIDTH / BODY_HEIGHT), selected, description = "What one round of the split trains. The fewest sets are named below.") { selected = if (it == selected) null else it }
        }
        Panel(Modifier.padding(horizontal = Edge, vertical = 8.dp).heightIn(min = 90.dp), gap = 4.dp) {
            val shown = loads.find { it.muscle == selected }
            Text(if (shown == null) "Fewest sets" else "${shown.muscle}, ${kg(shown.sets)} sets", style = MaterialTheme.typography.titleLarge)
            Muted(if (shown == null) loads.take(4).joinToString { "${it.muscle} ${kg(it.sets)}" } else shown.from.joinToString { (name, n) -> "$name ${kg(n)}" }.ifEmpty { "Nothing in your split trains it." })
        }
    }
}

@Composable
private fun DayDialog(title: String, start: String, onDismiss: () -> Unit, extra: @Composable ColumnScope.() -> Unit = {}, onSave: (String) -> Unit) {
    var name by remember { mutableStateOf(start) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Day name") }, singleLine = true)
                extra()
            }
        },
        confirmButton = { Link({ onSave(name) }, enabled = name.isNotBlank()) { Text("Save") } },
        dismissButton = { Link(onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun TargetDialog(row: SplitExerciseRow, onDismiss: () -> Unit, onRemove: () -> Unit, onSave: (Target, WeightInfo) -> Unit) {
    val start = row.item.target
    var sets by remember { mutableStateOf(start.sets.toString()) }
    var repMin by remember { mutableStateOf(start.repMin.toString()) }
    var repMax by remember { mutableStateOf(start.repMax.toString()) }
    var rest by remember { mutableIntStateOf(start.restSeconds) }
    var weight by remember { mutableStateOf(row.weight) }
    val setCount = sets.toIntOrNull()?.takeIf { it in 1..20 }
    val low = parseReps(repMin)
    val high = parseReps(repMax)
    val rangeOk = low != null && high != null && low <= high
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(row.name) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberField("Sets", sets, setCount == null, Modifier.weight(1f)) { sets = it }
                    NumberField("Min reps", repMin, !rangeOk, Modifier.weight(1f)) { repMin = it }
                    NumberField("Max reps", repMax, !rangeOk, Modifier.weight(1f)) { repMax = it }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(rest(rest).replaceFirstChar(Char::uppercase), Modifier.weight(1f))
                    Link({ rest -= 15 }, enabled = rest > 15) { Text("−15 s") }
                    Link({ rest += 15 }, enabled = rest < 600) { Text("+15 s") }
                }
                WeightSettings(weight, true) { weight = it }
                Link(onRemove) { Text("Remove from this day", color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            Link({ onSave(Target(setCount!!, low!!, high!!, rest), weight) }, enabled = setCount != null && rangeOk) { Text("Save") }
        },
        dismissButton = { Link(onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun NumberField(label: String, value: String, error: Boolean, modifier: Modifier, onChange: (String) -> Unit) =
    OutlinedTextField(value, onChange, modifier, label = { Text(label, maxLines = 1) }, singleLine = true, isError = error,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
