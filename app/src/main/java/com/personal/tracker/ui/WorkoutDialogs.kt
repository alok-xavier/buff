package com.personal.tracker.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.personal.tracker.data.*
import com.personal.tracker.domain.SetDraft
import com.personal.tracker.domain.alike

/** Types exact numbers. With [set] given it edits a logged set, including its type and effort. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SetDialog(
    title: String,
    meaning: WeightMeaning,
    start: SetDraft,
    set: SetEntry? = null,
    onDelete: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onSave: (SetDraft, SetType, Int?) -> Unit,
) {
    var weight by remember { mutableStateOf(start.weightKg?.let(::kg).orEmpty()) }
    var reps by remember { mutableStateOf(start.reps.toString()) }
    var type by remember { mutableStateOf(set?.type ?: SetType.WORKING) }
    var reserve by remember { mutableStateOf(set?.repsInReserve) }
    val hasWeight = meaning != WeightMeaning.BODYWEIGHT
    val weightValue = parseWeight(weight)
    val repsValue = parseReps(reps)
    val valid = repsValue != null && (!hasWeight || weightValue != null)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (hasWeight) {
                    OutlinedTextField(weight, { weight = it }, label = { Text("Weight (${meaning.unit()})") }, singleLine = true,
                        isError = weightValue == null, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                }
                OutlinedTextField(reps, { reps = it }, label = { Text("Reps") }, singleLine = true,
                    isError = repsValue == null, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                if (set != null) {
                    Text("Reps you had left (optional)")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (0..4).forEach { n -> FilterChip(reserve == n, { reserve = if (reserve == n) null else n }, { Text(if (n == 4) "4+" else "$n") }) }
                    }
                    FilterChip(type == SetType.WARM_UP, { type = if (type == SetType.WARM_UP) SetType.WORKING else SetType.WARM_UP }, { Text("Warm-up set") })
                }
                if (onDelete != null) Link(onDelete) { Text("Delete set", color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = { Link({ onSave(SetDraft(weightValue.takeIf { hasWeight }, repsValue!!), type, reserve) }, enabled = valid) { Text("Save") } },
        dismissButton = { Link(onDismiss) { Text("Cancel") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OptionsDialog(
    exercise: ExerciseInWorkout,
    onDismiss: () -> Unit,
    onSwap: () -> Unit,
    onRemove: () -> Unit,
    onSave: (note: String, pain: Boolean, weight: WeightInfo, settings: String) -> Unit,
) {
    var settings by remember { mutableStateOf(exercise.row.settings) }
    var note by remember { mutableStateOf(exercise.row.item.note) }
    var pain by remember { mutableStateOf(exercise.row.item.pain) }
    var weight by remember { mutableStateOf(exercise.row.weight) }
    // Once sets exist, changing the meaning would silently reinterpret them.
    val canChangeMeaning = exercise.sets.isEmpty()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(exercise.row.name) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Link(onSwap, Modifier.offset(x = (-12).dp)) { Text("Machine taken? Swap") }
                    if (exercise.sets.isEmpty()) Link(onRemove) { Text("Remove", color = MaterialTheme.colorScheme.error) }
                }
                OutlinedTextField(settings, { settings = it }, label = { Text("Your machine settings") }, placeholder = { Text("Seat 4, back pad 2") }, supportingText = { Text("Shown every time you do this exercise") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(note, { note = it }, label = { Text("Note for today") }, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Pain or discomfort", Modifier.weight(1f))
                    Switch(pain, { pain = it })
                }
                WeightSettings(weight, canChangeMeaning) { weight = it }
            }
        },
        confirmButton = { Link({ onSave(note, pain, weight, settings) }) { Text("Save") } },
        dismissButton = { Link(onDismiss) { Text("Cancel") } },
    )
}

/**
 * Hands back how to get the chosen exercise's id: an existing one, or one the user has just described.
 * With [like], for when a machine is taken, exercises that train the same muscles come first.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PickExercise(title: String, all: List<Exercise>, onDismiss: () -> Unit, hidden: Set<String> = emptySet(), like: String? = null, today: Set<String> = emptySet(), onPick: (suspend TrackerRepository.() -> String) -> Unit) {
    var query by remember { mutableStateOf("") }
    var creating by remember { mutableStateOf(false) }
    val name = query.trim()
    if (creating) return OwnExerciseSheet(name, onDismiss = onDismiss) { newName, trains, weight -> onPick { createExercise(newName, trains, weight) } }
    val body = rememberBodyMap()
    val own = LocalExercises.current
    val found = all.filter { it.id !in hidden && it.id != like && it.name.contains(name, ignoreCase = true) }
    val main = like?.let { body?.trains(it, own)?.first }.orEmpty()
    val (same, others) = remember(found, main, body) { found.map { it to (body?.trains(it.id, own)?.first.orEmpty()) }.let { list -> alike(main, list) } }
    ModalBottomSheet(onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.surface) {
        LazyColumn(Modifier.fillMaxHeight(), contentPadding = PaddingValues(bottom = 28.dp)) {
            item {
              Column(Modifier.padding(horizontal = Edge)) {
                Text(title, style = MaterialTheme.typography.headlineLarge)
                OutlinedTextField(query, { query = it }, label = { Text("Search or type a new name") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 8.dp))
                if (name.isNotEmpty() && all.none { it.name.equals(name, ignoreCase = true) }) {
                    PillButton("Create “$name”", Modifier.padding(bottom = 6.dp), com.personal.tracker.R.drawable.ic_plus) { creating = true }
                }
              }
            }
            if (same.isNotEmpty()) {
                item { Heading("Trains the same", Modifier.padding(Edge, 8.dp, Edge, 4.dp)) }
                items(same, key = { it.first.id }) { (exercise, muscles) -> PickRow(exercise, muscles, exercise.id in today) { onPick { exercise.id } } }
                if (others.isNotEmpty()) item { Heading("Everything else", Modifier.padding(Edge, 16.dp, Edge, 4.dp)) }
            }
            items(others, key = { it.first.id }) { (exercise, muscles) -> PickRow(exercise, muscles, exercise.id in today) { onPick { exercise.id } } }
        }
    }
}

@Composable
private fun PickRow(exercise: Exercise, muscles: List<String>, today: Boolean, onClick: () -> Unit) = CardRow(onClick = onClick) {
    Thumbnail(exercise.id, exercise.name)
    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
        Text(exercise.name, style = MaterialTheme.typography.titleMedium)
        if (muscles.isNotEmpty()) Muted(muscles.joinToString().lowercase().replaceFirstChar(Char::uppercase))
        if (today) Muted("Already in today’s workout")
    }
}

/** What an exercise's number means and how finely its weight can be set. Emits into the caller's column. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WeightSettings(weight: WeightInfo, canChangeMeaning: Boolean, onChange: (WeightInfo) -> Unit) {
    Text("The weight number means")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        WeightMeaning.entries.forEach { FilterChip(weight.meaning == it, { onChange(weight.copy(meaning = it)) }, { Text(it.label()) }, enabled = canChangeMeaning) }
    }
    if (!canChangeMeaning) Muted("Locked for today because sets are already logged.")
    if (weight.meaning == WeightMeaning.TOTAL) {
        Text("Weight of the empty bar")
        Choices(listOf(0.0, 10.0, 15.0, 20.0), weight.barKg, { if (it == 0.0) "No bar" else "${kg(it)} kg" }) { onChange(weight.copy(barKg = it)) }
    }
    if (weight.meaning != WeightMeaning.BODYWEIGHT) {
        Text("Smallest weight jump")
        Choices(listOf(1.0, 2.5, 5.0, 10.0), weight.stepKg, { "${kg(it)} kg" }) { onChange(weight.copy(stepKg = it)) }
    }
}

/** Usual amounts plus the one in use, so an unusual one still shows. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Choices(usual: List<Double>, chosen: Double, label: (Double) -> String, onPick: (Double) -> Unit) = FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    (usual + chosen).distinct().sorted().forEach { FilterChip(chosen == it, { onPick(it) }, { Text(label(it)) }) }
}
