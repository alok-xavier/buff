package com.personal.tracker.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOutCubic
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.personal.tracker.data.WeightMeaning
import com.personal.tracker.domain.*
import com.personal.tracker.number
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/** "Up 4 kg", "Down 2 reps" or "Same". Rounded, because it compares estimates. */
fun StrengthChange.text(meaning: WeightMeaning): String {
    val n = abs(by).roundToInt()
    val unit = if (meaning == WeightMeaning.BODYWEIGHT) (if (n == 1) "rep" else "reps") else "kg"
    return when { n == 0 -> "Same"; by > 0 -> "Up $n $unit"; else -> "Down $n $unit" }
}

/** Strength over time for one exercise. Touch a point to read that day; the sessions below hold the same numbers. */
@Composable
internal fun StrengthTrend(record: ExerciseRecord) {
    val points = remember(record) { strengthPoints(record.sessions) }
    var picked by remember(points) { mutableIntStateOf(points.lastIndex) }
    val point = points.getOrNull(picked) ?: return
    val bodyweight = record.meaning == WeightMeaning.BODYWEIGHT
    val change = strengthChange(points)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Muted(if (bodyweight) "Most reps in a set" else "Estimated one-rep max")
        Row {
            Text("${point.value.roundToInt()}", Modifier.alignByBaseline(), style = number(44))
            Muted(if (bodyweight) "reps" else record.meaning.unit(), Modifier.alignByBaseline().padding(start = 6.dp))
        }
        Muted("${niceDate(point.date.toString())}, from ${point.set.text(record.meaning)}")
        if (change == null) {
            Muted("The line starts with your second session.", Modifier.padding(top = 6.dp))
            return@Column
        }
        LineChart(points.map { Dated(it.date, it.value) }, picked) { picked = it }
        Text("${change.text(record.meaning)} since ${niceDate(change.since.toString())}", style = MaterialTheme.typography.titleMedium)
        if (!bodyweight) Muted("Worked out from your weight and reps. Good for seeing the direction, not for choosing a weight to try.")
    }
}

internal data class Dated(val date: LocalDate, val value: Double)

/** One line over time, drawn from left to right when it appears. With an [average] the line follows that and [points] are dots around it. */
@Composable
internal fun LineChart(points: List<Dated>, picked: Int, average: List<Dated>? = null, onPick: (Int) -> Unit) {
    val line = look.working
    val under = Brush.verticalGradient(listOf(line.copy(alpha = .28f), line.copy(alpha = 0f)))
    val quiet = MaterialTheme.colorScheme.outlineVariant
    val day = MaterialTheme.colorScheme.outline
    val ground = look.card
    val label = MaterialTheme.typography.labelMedium.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val measurer = rememberTextMeasurer()
    val first = points.first().date
    val days = ChronoUnit.DAYS.between(first, points.last().date).coerceAtLeast(1)
    val step = tick(points.maxOf { it.value } - points.minOf { it.value })
    val low = floor(points.minOf { it.value } / step) * step
    val high = maxOf(ceil(points.maxOf { it.value } / step) * step, low + step)
    val drawn = remember { Animatable(0f) }
    LaunchedEffect(Unit) { drawn.animateTo(1f, tween(900, 120, EaseInOutCubic)) }
    // The marker travels along the line to the day that was touched.
    val spot by animateFloatAsState(picked.toFloat(), spring(dampingRatio = .85f, stiffness = 500f), label = "spot")
    val current by rememberUpdatedState(onPick)
    fun near(x: Float, left: Float, width: Float) = points.indices.minBy { abs(left + width * ChronoUnit.DAYS.between(first, points[it].date) / days - x) }
    Canvas(
        Modifier.fillMaxWidth().height(170.dp).padding(vertical = 8.dp)
            .semantics { contentDescription = "Line of ${points.size} entries. They are listed below." }
            .pointerInput(points) { detectTapGestures { current(near(it.x, GUTTER.toPx(), size.width - GUTTER.toPx() - 8.dp.toPx())) } }
            .pointerInput(points) { detectHorizontalDragGestures { change, _ -> current(near(change.position.x, GUTTER.toPx(), size.width - GUTTER.toPx() - 8.dp.toPx())) } },
    ) {
        val left = GUTTER.toPx()
        val width = size.width - left - 8.dp.toPx()
        val top = 8.dp.toPx()
        val bottom = size.height - 24.dp.toPx()
        fun y(value: Double) = (bottom - (value - low) / (high - low) * (bottom - top)).toFloat()
        fun at(p: Dated) = Offset(left + width * ChronoUnit.DAYS.between(first, p.date) / days, y(p.value))
        var mark = low
        while (mark <= high + step / 10) {
            drawLine(quiet, Offset(left, y(mark)), Offset(left + width, y(mark)), 1.dp.toPx())
            val text = measurer.measure("${mark.roundToInt()}", label)
            drawText(text, topLeft = Offset(0f, y(mark) - text.size.height / 2f))
            mark += step
        }
        val places = points.map(::at)
        val along = average?.map(::at) ?: places
        val i = spot.toInt().coerceIn(0, places.lastIndex)
        val now = lerp(places[i], places[(i + 1).coerceAtMost(places.lastIndex)], (spot - i).coerceIn(0f, 1f))
        clipRect(right = left + (width + 16.dp.toPx()) * drawn.value) {
            drawLine(line.copy(alpha = .45f), Offset(now.x, top), Offset(now.x, bottom), 1.dp.toPx())
            drawPath(Path().apply { moveTo(along.first().x, bottom); along.forEach { lineTo(it.x, it.y) }; lineTo(along.last().x, bottom); close() }, under)
            drawPath(Path().apply { along.forEachIndexed { n, p -> if (n == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) } }, line, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            if (average != null) places.forEach { drawCircle(day, 2.dp.toPx(), it) }
            else if (places.size <= 20) places.forEach { drawCircle(ground, 5.5.dp.toPx(), it); drawCircle(line, 3.5.dp.toPx(), it) }
            drawCircle(line.copy(alpha = .25f), 13.dp.toPx(), now)
            drawCircle(ground, 8.dp.toPx(), now)
            drawCircle(line, 6.dp.toPx(), now)
        }
        val start = measurer.measure(shortDate(first), label)
        val end = measurer.measure(shortDate(points.last().date), label)
        drawText(start, topLeft = Offset(left, size.height - start.size.height))
        drawText(end, topLeft = Offset(left + width - end.size.width, size.height - end.size.height))
    }
}

private val GUTTER = 34.dp

/** A round distance between grid lines that gives two to four of them. */
private fun tick(range: Double): Double = listOf(1.0, 2.0, 5.0, 10.0, 20.0, 50.0, 100.0).firstOrNull { range / it <= 3 } ?: 200.0
