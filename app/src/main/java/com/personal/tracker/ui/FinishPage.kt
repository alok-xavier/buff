package com.personal.tracker.ui

import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOutCubic
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.clip
import com.personal.tracker.R
import com.personal.tracker.data.PastWorkout
import com.personal.tracker.domain.bestsIn
import com.personal.tracker.guide.BodyPictures
import com.personal.tracker.number
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** "15 sets in 62 min". Imported workouts have no times. */
internal fun PastWorkout.size() = listOfNotNull(if (setCount == 1) "1 set" else "$setCount sets", minutes()?.let { "$it min" }).joinToString(" in ")

internal fun PastWorkout.minutes() = workout.finishedAt?.let { (it - workout.startedAt) / 60_000 }?.takeIf { it in 1..300 }

/** The muscles one workout trained. The one with the most sets is brightest. With [lightUp] they come on slowly, for a workout just finished. */
@Composable
internal fun TrainedBody(past: PastWorkout, modifier: Modifier, lightUp: Boolean = false) = Box(modifier) {
    val body = rememberBodyMap() ?: return@Box
    val own = LocalExercises.current
    val heat = remember(past, body, own) { body.heat(past.exercises.map { it.row.item.exerciseId to it.workingSets.size }, own) }
    val on = remember { Animatable(if (lightUp) 0f else 1f) }
    LaunchedEffect(Unit) { on.animateTo(1f, tween(1400, 500, EaseInOutCubic)) }
    Bodies(if (on.value == 1f) heat else heat.mapValues { it.value * on.value }, Modifier.fillMaxSize(), description = "Trained: ${heat.filterValues { it > 0 }.keys.joinToString()}")
}

private val thumbnails = LruCache<Pair<Boolean, Map<String, Float>>, ImageBitmap>(24)

/** The same, small, for lists. Workouts that trained alike share one picture. */
@Composable
internal fun TrainedThumbnail(past: PastWorkout, modifier: Modifier = Modifier) = Box(modifier.size(90.dp, 75.dp).clip(MaterialTheme.shapes.extraSmall).background(look.ground)) {
    val body = rememberBodyMap() ?: return@Box
    val own = LocalExercises.current
    val context = LocalContext.current
    val width = with(LocalDensity.current) { 90.dp.roundToPx() }
    val heat = remember(past, body, own) { body.heat(past.exercises.map { it.row.item.exerciseId to it.workingSets.size }, own) }
    val light = look.light
    val key = light to heat
    val picture by produceState(thumbnails[key], key) { value = thumbnails[key] ?: withContext(Dispatchers.IO) { BodyPictures.load(context, small = true, light).picture(heat, width) }.also { thumbnails.put(key, it) } }
    picture?.let { Image(it, "Trained: ${heat.filterValues { n -> n > 0 }.keys.joinToString()}", Modifier.fillMaxSize()) }
}

/** What the workout just finished did: the muscles it lit and any new bests. */
@Composable
internal fun FinishPage(past: PastWorkout, history: List<PastWorkout>, modifier: Modifier, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val bests = remember(past, history) { bestsIn(past, history) }
    Column(modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).melt(18.dp).verticalScroll(rememberScrollState())) {
            Text("${past.dayName ?: "Workout"} done", Modifier.rises().padding(Edge, 18.dp, Edge, 12.dp), style = MaterialTheme.typography.displaySmall)
            Row(Modifier.rises(after = 90).padding(horizontal = Edge), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Stat("${countUp(past.setCount, 200)}", if (past.setCount == 1) "Set" else "Sets", R.drawable.ic_sets)
                past.minutes()?.let { Stat("${countUp(it.toInt(), 320)}", if (it == 1L) "Minute" else "Minutes", R.drawable.ic_timer) }
                Stat("${countUp(bests.size, 440)}", if (bests.size == 1) "New best" else "New bests", R.drawable.ic_best)
            }
            TrainedBody(past, Modifier.fillMaxWidth().aspectRatio(BODY_WIDTH / BODY_HEIGHT), lightUp = true)
            Column(Modifier.padding(Edge, 8.dp, Edge, 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (bests.isNotEmpty()) Panel(Modifier.rises(after = 700)) {
                    Heading(if (bests.size == 1) "New best" else "New bests", Modifier.padding(bottom = 6.dp))
                    bests.forEachIndexed { i, (exercise, set) ->
                        if (i > 0) HorizontalDivider()
                        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                            Text(exercise.row.name, Modifier.weight(1f).alignByBaseline(), style = MaterialTheme.typography.titleMedium)
                            Text(set.text(exercise.row.item.weightMeaning), Modifier.alignByBaseline(), style = number(18))
                        }
                    }
                }
            }
        }
        MainButton("Close", Modifier.fillMaxWidth().padding(Edge, 10.dp), onClick = onClose)
    }
}
