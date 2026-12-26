package com.personal.tracker.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.personal.tracker.data.Exercise
import com.personal.tracker.data.PastWorkout
import com.personal.tracker.domain.*
import com.personal.tracker.guide.BodyMap
import com.personal.tracker.guide.BodyPictures
import com.personal.tracker.guide.Guides
import com.personal.tracker.number
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What the last seven days did for each muscle, least trained first, and which one was tapped. */
internal class MuscleWeek(val loads: List<MuscleLoad>, val uncounted: List<String>, val body: BodyMap, val own: Map<String, Exercise>, val today: LocalDate, private val chosen: MutableState<String?>) {
    val selected get() = chosen.value
    var guideFor by mutableStateOf<Exercise?>(null)

    fun tap(muscle: String) { chosen.value = if (muscle == chosen.value) null else muscle }
}

@Composable
internal fun rememberMuscleWeek(history: List<PastWorkout>): MuscleWeek? {
    val own = LocalExercises.current
    val chosen = rememberSaveable { mutableStateOf<String?>(null) }
    val body = rememberBodyMap() ?: return null
    val today = LocalDate.now()
    val week = remember(history, body, own, today) {
        val loads = muscleLoad(body.muscles, history.flatMap { past ->
            past.exercises.mapNotNull { e -> body.trains(e.row.item.exerciseId, own)?.let { (main, help) -> Trained(LocalDate.parse(past.workout.date), e.row.name, e.workingSets.size, main, help) } }
        }, today)
        val uncounted = history.filter { LocalDate.parse(it.workout.date) > today.minusDays(LOAD_DAYS) }.flatMap { it.exercises }
            .filter { body.trains(it.row.item.exerciseId, own) == null && it.workingSets.isNotEmpty() }.map { it.row.name }.distinct()
        MuscleWeek(loads, uncounted, body, own, today, chosen)
    }
    week.guideFor?.let { GuideSheet(it.id, it.name) { week.guideFor = null } }
    return week
}

/** The body lit by the week, then every muscle with its sets. Rows are only built once they're in sight, so swiping to this page stays smooth. */
internal fun LazyListScope.muscleMap(week: MuscleWeek) {
    item(key = "body") {
        Muted("Last 7 days. Tap a muscle to see what trained it.", Modifier.padding(Edge, 4.dp, Edge, 0.dp))
        Box(Modifier.fillMaxWidth()) {
            Bodies(
                week.loads.associate { it.muscle to (it.sets / FULL_SETS).coerceAtMost(1.0).toFloat() }, Modifier.fillMaxWidth().aspectRatio(BODY_WIDTH / BODY_HEIGHT), week.selected,
                description = "Front and back of the body. The list below has the same numbers.", onTap = week::tap,
            )
            Text("Front", Modifier.align(Alignment.BottomStart).padding(Edge, 10.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Back", Modifier.align(Alignment.BottomEnd).padding(Edge, 10.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val shown = week.loads.find { it.muscle == week.selected }
        Panel(Modifier.padding(horizontal = Edge, vertical = 8.dp).heightIn(min = 90.dp), gap = 6.dp) {
            if (shown == null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("0", style = number(16))
                    Box(Modifier.padding(horizontal = 10.dp).weight(1f).height(8.dp).background(Brush.horizontalGradient(listOf(look.working.copy(alpha = .12f), look.working)), CircleShape))
                    Text("10 or more sets", style = number(16))
                }
                Muted("A main muscle gets a whole set, a helper half. About 10 a week is a common aim for growth.")
            } else {
                Text("${shown.muscle}, ${sets(shown.sets)}", style = MaterialTheme.typography.titleLarge)
                Muted(if (shown.from.isEmpty()) lastTrained(shown.lastTrained, week.today) else shown.from.joinToString { (name, n) -> "$name ${kg(n)}" })
            }
        }
        Heading("Least trained first", Modifier.padding(Edge, 16.dp, Edge, 2.dp))
        Muted("Tap one for exercises that train it.", Modifier.padding(Edge, 0.dp, Edge, 6.dp))
    }
    items(week.loads, key = { it.muscle }) { load ->
        Panel(Modifier.padding(horizontal = Edge, vertical = 4.dp), lit = load.muscle == week.selected, padding = PaddingValues(16.dp, 10.dp), gap = 8.dp, onClick = { week.tap(load.muscle) }, action = "Show exercises for it") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(load.muscle, style = MaterialTheme.typography.titleMedium)
                    Muted(lastTrained(load.lastTrained, week.today))
                }
                Text(kg(load.sets), style = number(24), color = if (load.sets == 0.0) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
            }
            // How far it is to ten sets.
            val full = look.working
            Box(Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(look.raised)) { Box(Modifier.fillMaxWidth((load.sets / FULL_SETS).coerceIn(0.0, 1.0).toFloat()).fillMaxHeight().background(full, CircleShape)) }
        }
        // As a main muscle only: that's what moves its number by a whole set.
        if (load.muscle == week.selected) week.own.values.mapNotNull { e -> week.body.trains(e.id, week.own)?.takeIf { load.muscle in it.first }?.let { e to (it.first - load.muscle + it.second) } }.sortedBy { it.first.name.lowercase() }.forEach { (exercise, others) ->
            ListRow(
                { Thumbnail(exercise.id, exercise.name) }, exercise.name, if (others.isEmpty()) "Only this muscle" else "Also ${others.joinToString().lowercase()}",
                trail = { Text("How to", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary) },
            ) { week.guideFor = exercise }
        }
    }
    if (week.uncounted.isNotEmpty()) item(key = "uncounted") { Muted("Not counted: ${week.uncounted.joinToString()}. Open it under Lifts and tap its picture to choose its muscles.", Modifier.padding(Edge, 14.dp)) }
}

private fun sets(n: Double) = if (n == 1.0) "1 set" else "${kg(n)} sets"

private fun lastTrained(date: LocalDate?, today: LocalDate) = when (val days = date?.let { ChronoUnit.DAYS.between(it, today) }) {
    null -> "Not a main muscle in any logged workout"
    0L -> "Main muscle today"
    1L -> "Main muscle yesterday"
    else -> "Main muscle $days days ago"
}

@Composable
internal fun rememberBodyMap(): BodyMap? {
    val context = LocalContext.current
    return produceState<BodyMap?>(null) { value = withContext(Dispatchers.IO) { Guides.bodyMap(context) } }.value
}

/** Main muscles, then helpers. Null for an exercise the user added without choosing any. */
internal fun BodyMap.trains(id: String, own: Map<String, Exercise>): Pair<List<String>, List<String>>? =
    exercises[id] ?: own[id]?.trains?.takeIf { it.main.isNotEmpty() }?.let { it.main to it.helpers }

@Composable
internal fun rememberBodyPictures(small: Boolean): BodyPictures? {
    val context = LocalContext.current
    val light = look.light
    return produceState(BodyPictures.cached(small, light), light) { value = BodyPictures.cached(small, light) ?: withContext(Dispatchers.IO) { BodyPictures.load(context, small, light) } }.value
}

/** Front and back of the body, as large as it fits. [heat] runs from 0 to 1; [helping] muscles take the helpers' colour. */
@Composable
internal fun Bodies(heat: Map<String, Float>, modifier: Modifier, selected: String? = null, helping: Collection<String> = emptyList(), description: String = "", onTap: ((String) -> Unit)? = null) {
    val body = rememberBodyPictures(small = false)
    val tapped by rememberUpdatedState(onTap)
    val line = MaterialTheme.colorScheme.onSurface.toArgb()
    val outline = remember(body, selected) { selected?.let { body?.outline(it, line) } }
    Canvas(
        modifier.semantics { contentDescription = description }.then(if (onTap == null) Modifier else Modifier.pointerInput(body) {
            detectTapGestures { at ->
                val k = minOf(size.width / BODY_WIDTH, size.height / BODY_HEIGHT)
                body?.muscleAt((at.x - (size.width - BODY_WIDTH * k) / 2) / k, (at.y - (size.height - BODY_HEIGHT * k) / 2) / k)?.let { tapped?.invoke(it) }
            }
        }),
    ) { if (body != null) bodies(body, heat, helping, outline) }
}

/** How hard each muscle works in [work], exercise ids with their sets, next to the one that works hardest. */
internal fun BodyMap.heat(work: List<Pair<String, Int>>, own: Map<String, Exercise>): Map<String, Float> {
    val today = LocalDate.now()
    val loads = muscleLoad(muscles, work.mapNotNull { (id, sets) -> trains(id, own)?.let { (main, help) -> Trained(today, id, sets, main, help) } }, today)
    val most = loads.maxOf { it.sets }
    return if (most == 0.0) emptyMap() else loads.associate { it.muscle to (it.sets / most).toFloat() }
}

/** The same body as a still picture, for lists and widgets. */
internal fun BodyPictures.picture(heat: Map<String, Float>, width: Int): ImageBitmap = ImageBitmap(width, (width * BODY_HEIGHT / BODY_WIDTH).toInt()).also { image ->
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(image), Size(image.width.toFloat(), image.height.toFloat())) { bodies(this@picture, heat) }
}

/** The size the body pictures were made at. */
internal const val BODY_WIDTH = 1088f
internal const val BODY_HEIGHT = 908f

private fun DrawScope.bodies(body: BodyPictures, heat: Map<String, Float>, helping: Collection<String> = emptyList(), outline: ImageBitmap? = null) {
    val k = minOf(size.width / BODY_WIDTH, size.height / BODY_HEIGHT)
    fun put(image: ImageBitmap, x: Int, y: Int, by: Int, alpha: Float = 1f, filter: ColorFilter? = null) = withTransform({
        translate((size.width - BODY_WIDTH * k) / 2 + x * k, (size.height - BODY_HEIGHT * k) / 2 + y * k)
        scale(k * by, k * by, Offset.Zero)
    }) { drawImage(image, alpha = alpha, colorFilter = filter) }
    put(body.base, 0, 0, body.by)
    helping.forEach { muscle -> body.lit[muscle]?.forEach { if (body.light) put(it.image, it.x, it.y, body.by, .42f) else put(it.image, it.x, it.y, body.by, .8f, Helps) } }
    // The brightest go on last, so their glow falls over their neighbours. Less work is a paler blue by day and a darker orange, like an ember, at night.
    heat.entries.filter { it.value > 0 && it.key !in helping }.sortedBy { it.value }.forEach { (muscle, warmth) ->
        val light = .34f + .66f * warmth.coerceAtMost(1f)
        if (body.light) body.lit[muscle]?.forEach { put(it.image, it.x, it.y, body.by, (warmth * 7f).coerceAtMost(.24f + .76f * warmth.coerceAtMost(1f))) }
        else body.lit[muscle]?.forEach { put(it.image, it.x, it.y, body.by, (warmth * 7f).coerceAtMost(1f), ColorFilter.colorMatrix(ColorMatrix().apply { setToScale(light, light, light, 1f) })) }
    }
    outline?.let { put(it, 0, 0, 1) }
}

private val Helps = ColorFilter.colorMatrix(ColorMatrix().apply { setToScale(.62f, .74f, .9f, 1f) })
