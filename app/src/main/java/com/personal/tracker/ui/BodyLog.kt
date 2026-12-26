package com.personal.tracker.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.personal.tracker.R
import com.personal.tracker.data.FoodEntry
import com.personal.tracker.data.Reading
import com.personal.tracker.data.ReadingKind
import com.personal.tracker.domain.fatAndLean
import com.personal.tracker.domain.tenths
import com.personal.tracker.domain.weekAverage
import com.personal.tracker.number
import java.time.LocalDate
import kotlin.math.abs

/** Body weight, food and body fat over time, for the History tab. */
@Composable
internal fun BodyLog(readings: List<Reading>, food: List<FoodEntry>, edit: Edit) {
    var adding by rememberSaveable { mutableStateOf<Daily?>(null) }
    val onDelete = { reading: Reading -> edit { deleteReading(reading.id) } }
    val today = LocalDate.now()
    val weights = readings.filter { it.kind == ReadingKind.BODY_WEIGHT }
    Column(Modifier.padding(horizontal = Edge), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Trend(
            ReadingKind.BODY_WEIGHT, weights, "kg", onAdd = { adding = Daily.Weight }, onDelete = onDelete,
            empty = "Weigh yourself every day at the same point, such as after waking. The line follows the 7-day average, so one odd morning doesn't matter.",
            sum = weekAverage(weights, today)?.let { now ->
                val by = weekAverage(weights, today.minusDays(7))?.let { tenths(now - it) }
                "${kg(now)} kg on average this week" + when { by == null -> ""; abs(by) < .05 -> ", the same as last week"; else -> ", ${kg(abs(by))} ${if (by > 0) "more" else "less"} than last week" }
            },
        )
        FoodTrend(food, readings) { adding = Daily.Food }
        Trend(
            ReadingKind.BODY_FAT, readings.filter { it.kind == ReadingKind.BODY_FAT }, "%", onAdd = { adding = Daily.Fat }, onDelete = onDelete,
            empty = "Once a week, ask an AI app to estimate it from a photo. You get a prompt to copy, and the number is kept here beside your weight.",
            sum = readings.firstOrNull { it.kind == ReadingKind.BODY_FAT }?.let { fat ->
                weekAverage(weights, LocalDate.parse(fat.date))?.let { weight -> fatAndLean(weight, fat.value).let { (fatKg, rest) -> "At ${kg(weight)} kg that's about $fatKg kg of fat and $rest kg of everything else" } }
            },
        )
    }
    adding?.let { DailySheet(readings, food, it, { adding = null }, edit) }
}

@Composable
private fun Trend(kind: ReadingKind, readings: List<Reading>, unit: String, onAdd: () -> Unit, onDelete: (Reading) -> Unit, empty: String, sum: String?) {
    val points = remember(readings) { readings.sortedBy { it.at }.takeLast(120) }
    // Single days jump about, so with enough of them the line is the average and the days are dots.
    val average = remember(points) { if (kind == ReadingKind.BODY_WEIGHT && points.size >= 4) points.map { r -> LocalDate.parse(r.date).let { Dated(it, weekAverage(readings, it)!!) } } else null }
    var picked by remember(points) { mutableIntStateOf(points.lastIndex) }
    var all by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Reading?>(null) }
    fun text(value: Double) = "${kg(value)}${if (unit == "%") "%" else " $unit"}"
    deleting?.let { reading ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete this entry?") },
            text = { Text("${kind.title()} ${text(reading.value)} on ${niceDate(reading.date)}. This can't be undone.") },
            confirmButton = { Link({ onDelete(reading); deleting = null }) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { Link({ deleting = null }) { Text("Keep") } },
        )
    }
    Panel(gap = 6.dp) {
        Heading(kind.title())
        val shown = points.getOrNull(picked)
        if (shown == null) Muted(empty) else {
            Row {
                Text(kg(shown.value), Modifier.alignByBaseline(), style = number(42))
                Muted(unit, Modifier.alignByBaseline().padding(start = 6.dp))
            }
            Muted(listOfNotNull(niceDate(shown.date), average?.getOrNull(picked)?.let { "7-day average ${text(it.value)}" }).joinToString(", "))
            if (points.size > 1) LineChart(points.map { Dated(LocalDate.parse(it.date), it.value) }, picked, average) { picked = it }
            sum?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
        }
        SideButton(if (kind == ReadingKind.BODY_FAT) "Log body fat" else "Log body weight", Modifier.fillMaxWidth().padding(top = 6.dp), onClick = onAdd)
        points.asReversed().take(if (all) 120 else 4).forEachIndexed { i, reading ->
            if (i > 0) HorizontalDivider()
            Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(niceDate(reading.date), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Text(text(reading.value), style = number(20))
                IconButton({ deleting = reading }, Modifier.offset(x = 14.dp)) { Icon(painterResource(R.drawable.ic_close), "Delete the entry of ${niceDate(reading.date)}", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.outline) }
            }
        }
        if (points.size > 4) Link({ all = !all }, contentPadding = PaddingValues(0.dp)) { Text(if (all) "Show fewer" else "Show all ${points.size}") }
    }
}
