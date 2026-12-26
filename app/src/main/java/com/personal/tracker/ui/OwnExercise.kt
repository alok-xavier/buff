package com.personal.tracker.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.personal.tracker.data.Exercise
import com.personal.tracker.data.Trains
import com.personal.tracker.data.WeightInfo

/** Lets every screen below look up what the user's own exercises train. */
@Composable
internal fun WithExercises(model: WorkoutViewModel = viewModel(), content: @Composable () -> Unit) {
    val all by model.exercises.collectAsStateWithLifecycle()
    CompositionLocalProvider(LocalExercises provides remember(all) { all.associateBy { it.id } }, content = content)
}

/** The guide page of an exercise the user added: its muscles, and a way to change them. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OwnExerciseGuide(exercise: Exercise, onDismiss: () -> Unit, model: WorkoutViewModel = viewModel()) {
    var editing by remember { mutableStateOf(exercise.trains.main.isEmpty()) }
    if (editing) {
        return OwnExerciseSheet(exercise.name, exercise, onDismiss) { name, trains, _ ->
            model.edit { changeExercise(exercise.id, name, trains) }
            onDismiss()
        }
    }
    ModalBottomSheet(onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.surface) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Text(exercise.name, Modifier.padding(horizontal = Edge), style = MaterialTheme.typography.headlineLarge)
            Box(Modifier.padding(top = 14.dp).fillMaxWidth()) { OwnFilm(exercise.trains, Modifier.fillMaxWidth().aspectRatio(BODY_WIDTH / BODY_HEIGHT)) }
            Column(Modifier.padding(Edge, 18.dp, Edge, 28.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Panel { Muscles(exercise.trains.main, exercise.trains.helpers) }
                Muted("You added this one, so it has no form guide.")
                SideButton("Change name or muscles", Modifier.fillMaxWidth()) { editing = true }
            }
        }
    }
}

private enum class Role(val label: String) { Main("Main"), Helps("Helps") }

/** Describes an exercise the user adds, or edits one when [existing] is given. Muscles are chosen by tapping the body or the names under it. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun OwnExerciseSheet(startName: String, existing: Exercise? = null, onDismiss: () -> Unit, onSave: (String, Trains, WeightInfo) -> Unit) {
    var name by remember { mutableStateOf(startName) }
    var main by remember { mutableStateOf(existing?.trains?.main.orEmpty()) }
    var helpers by remember { mutableStateOf(existing?.trains?.helpers.orEmpty()) }
    var role by remember { mutableStateOf(Role.Main) }
    var weight by remember { mutableStateOf(existing?.weight ?: WeightInfo()) }
    val taken = LocalExercises.current.values.any { it.id != existing?.id && it.name.equals(name.trim(), ignoreCase = true) }
    val body = rememberBodyMap()
    fun toggle(muscle: String) {
        if (role == Role.Main) { main = if (muscle in main) main - muscle else main + muscle; helpers = helpers - muscle }
        else { helpers = if (muscle in helpers) helpers - muscle else helpers + muscle; main = main - muscle }
    }
    ModalBottomSheet(onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.surface) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Column(Modifier.padding(horizontal = Edge), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(if (existing == null) "New exercise" else "Edit exercise", style = MaterialTheme.typography.headlineLarge)
                OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Name") }, singleLine = true, isError = taken,
                    supportingText = if (taken) ({ Text("You already have an exercise with this name.") }) else null)
                Text("What does it train?", style = MaterialTheme.typography.titleLarge)
            }
            Switcher(Role.entries, role, { it.label }, Modifier.padding(top = 10.dp)) { role = it }
            Box(Modifier.fillMaxWidth().aspectRatio(BODY_WIDTH / BODY_HEIGHT)) {
                Bodies(main.associateWith { .9f }, Modifier.fillMaxSize(), helping = helpers, description = "Front and back of the body. The names below do the same.", onTap = ::toggle)
            }
            Column(Modifier.padding(Edge, 14.dp, Edge, 28.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    body?.muscles?.sorted()?.forEach { muscle ->
                        FilterChip(muscle in if (role == Role.Main) main else helpers, { toggle(muscle) }, { Text(muscle) })
                    }
                }
                if (existing == null) WeightSettings(weight, true) { weight = it }
                MainButton("Save", Modifier.fillMaxWidth(), enabled = name.isNotBlank() && !taken) { onSave(name, Trains(main, helpers), weight) }
                if (main.isEmpty()) Muted("Without a main muscle it won't count in the muscle map. You can add one later.")
            }
        }
    }
}
