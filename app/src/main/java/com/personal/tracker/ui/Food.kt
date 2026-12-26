package com.personal.tracker.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.personal.tracker.R
import com.personal.tracker.data.FoodEntry
import com.personal.tracker.data.Reading
import com.personal.tracker.data.ReadingKind
import com.personal.tracker.data.TrackerRepository
import com.personal.tracker.domain.*
import com.personal.tracker.number
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/** Something the screen asks to be written down. */
internal typealias Edit = (suspend TrackerRepository.() -> Unit) -> Unit

private fun kcal(value: Int) = "%,d kcal".format(Locale.ENGLISH, value)

private fun Meal.amounts() = "$proteinG g" + (kcal?.let { ", ${kcal(it)}" } ?: "")

/** The food day it is now. Looked at again every minute, because it changes while the app lies open. */
@Composable
internal fun rememberFoodDay(food: List<FoodEntry>): LocalDate {
    val now by produceState(System.currentTimeMillis()) { while (true) { delay(60_000); value = System.currentTimeMillis() } }
    return remember(food, now) { foodDay(food, maxOf(now, food.firstOrNull()?.at ?: 0), ZoneId.systemDefault()) }
}

/** How much of a goal is reached. It fills like the bar of a muscle that works. */
@Composable
internal fun Ring(part: Float, size: Dp, width: Dp, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit = {}) {
    val at by animateFloatAsState(part.coerceIn(0f, 1f), spring(dampingRatio = .72f, stiffness = 110f), label = "ring")
    val by = look
    Box(modifier.size(size), Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = width.toPx()
            val box = Size(this.size.width - w, this.size.height - w)
            val from = Offset(w / 2, w / 2)
            drawArc(by.raised, 0f, 360f, false, from, box, style = Stroke(w))
            if (at > .004f) {
                if (!by.light) drawArc(by.glow.copy(alpha = .28f), -90f, 360 * at, false, from, box, style = Stroke(w * 1.9f, cap = StrokeCap.Round))
                drawArc(by.working, -90f, 360 * at, false, from, box, style = Stroke(w, cap = StrokeCap.Round))
            }
        }
        content()
    }
}

/** On the start page: today's protein, and the way to add food. */
@Composable
internal fun FoodPill(food: List<FoodEntry>, readings: List<Reading>, modifier: Modifier, onClick: () -> Unit) {
    val day = rememberFoodDay(food)
    val eaten = food.filter { it.date == day.toString() }.sumOf { it.proteinG }
    val goal = proteinGoal(readings, LocalDate.now())
    Row(modifier.height(46.dp).clickable(role = Role.Button, onClick = onClick).card(CircleShape).padding(horizontal = 14.dp).semantics(mergeDescendants = true) {
        contentDescription = if (eaten == 0) "Log food" else "Protein today $eaten" + (goal?.let { " of $it" } ?: "") + " grams. Add food"
    }, Arrangement.spacedBy(9.dp), Alignment.CenterVertically) {
        Ring(if (goal == null) 0f else eaten / goal.toFloat(), 22.dp, 4.dp)
        Fitted(if (eaten == 0) "Log food" else if (goal == null) "$eaten g protein" else "$eaten of $goal g", MaterialTheme.typography.labelLarge)
    }
}

/** Adds up protein, and calories where they are known. One tap for what you often eat; anything else is typed or comes from an AI app. */
@Composable
internal fun FoodPage(food: List<FoodEntry>, readings: List<Reading>, edit: Edit) {
    val context = LocalContext.current
    val touch = LocalHapticFeedback.current
    val clipboard = context.getSystemService(ClipboardManager::class.java)
    val now = rememberFoodDay(food)
    val latest = maxOf(now, LocalDate.now())
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    val day = chosen?.let(LocalDate::parse) ?: now
    val eaten = food.filter { it.date == day.toString() }
    val protein = eaten.sumOf { it.proteinG }
    val calories = eaten.mapNotNull { it.kcal }.sum()
    val goal = proteinGoal(readings, LocalDate.now())
    var writing by remember { mutableStateOf<Writing?>(null) }
    var settingGoal by remember { mutableStateOf(false) }
    var explaining by rememberSaveable { mutableStateOf(false) }
    var said by rememberSaveable { mutableStateOf<String?>(null) }
    fun add(meal: Meal) {
        touch.performHapticFeedback(HapticFeedbackType.Confirm)
        val on = chosen?.let(LocalDate::parse)
        edit { logFood(meal, on) }
    }

    writing?.let { w ->
        MealDialog(w, { writing = null }) { meal ->
            writing = null
            if (w.id == null) add(meal) else edit { changeFood(w.id, meal) }
        }
    }
    if (settingGoal) GoalDialog(goal, proteinFromWeight(readings, LocalDate.now()), { settingGoal = false }) { edit { logReading(ReadingKind.PROTEIN_GOAL, it.toDouble()) }; settingGoal = false }

    Column(Modifier.padding(horizontal = Edge), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Panel(padding = PaddingValues(14.dp, 14.dp, 8.dp, 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Ring(if (goal == null) 0f else protein / goal.toFloat(), 138.dp, 13.dp) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Rolling("$protein", number(44))
                        Muted(if (goal == null) "g protein" else "of $goal g")
                    }
                }
                Column(Modifier.weight(1f).padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (day == now) "Today" else shortDate(day), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, maxLines = 1)
                        Step("Earlier day", back = true) { chosen = day.minusDays(1).toString() }
                        Step("Later day", enabled = day < latest) { chosen = day.plusDays(1).takeIf { it != now }?.toString() }
                    }
                    Text(when { goal == null -> "No goal yet"; protein >= goal -> "Goal reached"; else -> "${goal - protein} g to go" }, style = MaterialTheme.typography.headlineSmall)
                    Muted(if (eaten.isEmpty()) "Nothing logged" else if (eaten.all { it.kcal == null }) "Calories unknown" else kcal(calories) + if (eaten.any { it.kcal == null }) " or more" else "")
                    Link({ settingGoal = true }, contentPadding = PaddingValues(0.dp)) { Text(if (goal == null) "Set a goal" else "Change goal") }
                }
            }
        }
        if (goal == null) Muted("Log your body weight once and the app works out a goal, or set one yourself.")
        remember(food, day) { usualFoods(food, day) }.chunked(2).forEach { pair ->
            Row(Modifier.height(IntrinsicSize.Min), Arrangement.spacedBy(8.dp)) {
                pair.forEach { meal ->
                    Row(Modifier.weight(1f).fillMaxHeight().heightIn(min = 50.dp).clickable(role = Role.Button, onClickLabel = "Add") { add(meal) }.card(MaterialTheme.shapes.medium).padding(13.dp, 6.dp).semantics(mergeDescendants = true) {}, Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                        Text(meal.name, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text("${meal.proteinG} g", style = number(16), color = MaterialTheme.colorScheme.secondary)
                    }
                }
            }
        }
        Row(Modifier.padding(top = 2.dp).height(IntrinsicSize.Min), Arrangement.spacedBy(8.dp)) {
            SideButton("Type it in", Modifier.weight(1f).fillMaxHeight()) { writing = Writing() }
            SideButton("Paste from AI", Modifier.weight(1f).fillMaxHeight()) {
                val meal = readMeal(clipboard.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty())
                if (meal != null) { said = null; writing = Writing(meal = meal) } else { said = "No meal in what you copied. Copy the AI app's whole answer, with the last line, and try again."; explaining = true }
            }
        }
        Link({ explaining = !explaining; said = null }, Modifier.align(Alignment.CenterHorizontally)) { Text(if (explaining) "Close" else "Estimate a meal from a photo") }
        val help = remember { BringIntoViewRequester() }
        LaunchedEffect(explaining, said) { if (explaining) { delay(260); help.bringIntoView() } } // it opens below the edge of the screen
        AnimatedVisibility(explaining, Modifier.bringIntoViewRequester(help)) { PhotoHelp(clipboard, said) }
        if (eaten.isNotEmpty()) Panel(padding = PaddingValues(16.dp, 6.dp, 6.dp, 6.dp)) {
            eaten.forEachIndexed { i, item ->
                if (i > 0) HorizontalDivider(Modifier.padding(end = 10.dp))
                Row(Modifier.heightIn(min = 52.dp).clickable(onClickLabel = "Change") { writing = Writing(item.id, Meal(item.name, item.proteinG, item.kcal)) }, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(item.name.ifBlank { "Food" }, style = MaterialTheme.typography.titleSmall)
                        item.kcal?.let { Muted(kcal(it)) }
                    }
                    Text("${item.proteinG} g", style = number(20))
                    IconButton({ edit { deleteFood(item.id) } }) { Icon(painterResource(R.drawable.ic_close), "Remove ${item.name}", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.outline) }
                }
            }
        }
    }
}

/** One day back or on. */
@Composable
private fun Step(label: String, back: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) =
    IconButton(onClick, Modifier.size(40.dp), enabled) { Icon(painterResource(R.drawable.ic_next), label, Modifier.size(20.dp).rotate(if (back) 180f else 0f), tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) .8f else .2f)) }

@Composable
private fun PhotoHelp(clipboard: ClipboardManager, said: String?) {
    val context = LocalContext.current
    var copied by rememberSaveable { mutableStateOf(false) }
    Panel(gap = 10.dp) {
        said?.let { Notice(it) }
        Text("Let an AI app estimate it", style = MaterialTheme.typography.titleLarge)
        Muted("Send the prompt once, in a new chat, and keep that chat for food. After that, send it each meal as a photo or in a few words, copy the answer and tap Paste from AI.")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            MainButton(if (copied) "Copied" else "Copy prompt", Modifier.weight(1f)) { clipboard.setPrimaryClip(ClipData.newPlainText("Meal prompt", MEAL_PROMPT)); copied = true }
            SideButton("Share") { context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, MEAL_PROMPT), "Send the prompt to")) }
        }
        Muted("Photos hide oil and depth, and AI apps tend to guess protein too low. Adding a weight helps, such as \"200 g chicken\".")
    }
}

/** What the dialog is about: an entry to change, a meal to check, or something new. */
private data class Writing(val id: String? = null, val meal: Meal? = null)

@Composable
private fun MealDialog(writing: Writing, onDismiss: () -> Unit, onSave: (Meal) -> Unit) {
    var name by rememberSaveable { mutableStateOf(writing.meal?.name.orEmpty()) }
    var protein by rememberSaveable { mutableStateOf(writing.meal?.proteinG?.toString().orEmpty()) }
    var calories by rememberSaveable { mutableStateOf(writing.meal?.kcal?.toString().orEmpty()) }
    val grams = parseWeight(protein)?.roundToInt()?.takeIf { it in PROTEIN_RANGE }
    val energy = calories.trim().replace(",", "").toIntOrNull()?.takeIf { it in KCAL_RANGE }
    val badEnergy = calories.isNotBlank() && energy == null
    val number = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (writing.id != null) "Change it" else if (writing.meal != null) "Add this meal?" else "Add food") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it.take(NAME_LENGTH) }, label = { Text("Name, for one tap next time") }, singleLine = true, keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(protein, { protein = it }, Modifier.weight(1f), label = { Text("Protein, g") }, singleLine = true, isError = protein.isNotBlank() && grams == null, keyboardOptions = number)
                    OutlinedTextField(calories, { calories = it }, Modifier.weight(1f), label = { Text("Calories") }, placeholder = { Text("Optional") }, singleLine = true, isError = badEnergy, keyboardOptions = number)
                }
                if (protein.isNotBlank() && grams == null) Muted("Protein goes up to ${PROTEIN_RANGE.last} g.") else if (badEnergy) Muted("Calories go up to ${KCAL_RANGE.last}.")
            }
        },
        confirmButton = { Link({ onSave(Meal(name, grams!!, energy)) }, enabled = grams != null && !badEnergy) { Text(if (writing.id != null) "Save" else "Add") } },
        dismissButton = { Link(onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun GoalDialog(goal: Int?, fromWeight: Int?, onDismiss: () -> Unit, onSave: (Int) -> Unit) {
    var text by rememberSaveable { mutableStateOf(goal?.toString().orEmpty()) }
    val value = text.trim().toIntOrNull()?.takeIf { it in 30..300 }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Protein a day") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(text, { text = it }, label = { Text("g") }, singleLine = true, isError = text.isNotEmpty() && value == null, supportingText = if (text.isNotEmpty() && value == null) ({ Text("Enter 30 to 300.") }) else null, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                Muted(if (fromWeight == null) "For building muscle, about 1.8 g for each kilo you weigh is plenty." else "For building muscle, about 1.8 g for each kilo you weigh is plenty. For you that's $fromWeight g, and it follows your weight.")
                if (fromWeight != null && goal != fromWeight) Link({ onSave(0) }, contentPadding = PaddingValues(0.dp)) { Text("Use $fromWeight g") }
            }
        },
        confirmButton = { Link({ if (value == fromWeight) onSave(0) else onSave(value!!) }, enabled = value != null) { Text("Set") } },
        dismissButton = { Link(onDismiss) { Text("Cancel") } },
    )
}

/** Protein day by day, and what the calories did to the weight. For the History tab. */
@Composable
internal fun FoodTrend(food: List<FoodEntry>, readings: List<Reading>, onAdd: () -> Unit) {
    val today = rememberFoodDay(food)
    val all = remember(food) { foodDays(food).associateBy { it.date } }
    val days = remember(all, today) { (13L downTo 0L).map { ago -> today.minusDays(ago).let { all[it] ?: FoodDay(it, 0, null) } } }
    var picked by remember(today) { mutableIntStateOf(days.lastIndex) }
    val goal = proteinGoal(readings, LocalDate.now())
    Panel(gap = 6.dp) {
        Heading("Protein")
        if (food.isEmpty()) Muted("Log what you eat and the app adds up your protein. Your days show here, and after two weeks also what your calories do to your weight.")
        else {
            val shown = days[picked]
            Row {
                Text("${shown.proteinG}", Modifier.alignByBaseline(), style = number(42))
                Muted("g", Modifier.alignByBaseline().padding(start = 6.dp))
            }
            Muted(listOfNotNull(if (shown.date == today) "Today so far" else niceDate(shown.date.toString()), shown.kcal?.let(::kcal) ?: "nothing logged".takeIf { shown.date !in all }).joinToString(", "))
            DayBars(days, goal, picked) { picked = it }
            val whole = days.filter { it.date < today && it.date in all }.takeLast(7)
            if (whole.isNotEmpty()) Text("${whole.map { it.proteinG }.average().roundToInt()} g a day on average" + if (goal != null) ", goal reached on ${whole.count { it.proteinG >= goal }} of ${whole.size} days" else "", style = MaterialTheme.typography.titleMedium)
            val energy = remember(food, readings, today) { energy(food, readings, today) }
            Muted(if (energy == null) "Log calories and your weight for about two weeks, and the app shows here how your weight answers to them." else energy.text())
        }
        SideButton("Log food", Modifier.fillMaxWidth().padding(top = 6.dp), onClick = onAdd)
    }
}

internal fun Energy.text(): String {
    val change = when { abs(kgPerWeek) < .05 -> "Your weight stayed the same"; kgPerWeek > 0 -> "You gained ${kg(kgPerWeek)} kg a week"; else -> "You lost ${kg(-kgPerWeek)} kg a week" }
    val hint = when { kgPerWeek < slow -> ", so a bit more food would help"; kgPerWeek > fast -> ", so you could eat a bit less"; else -> ", so keep eating like this" }
    return "$change on about ${kcal(kcal)} a day. For building muscle, ${kg(slow)} to ${kg(fast)} kg a week is a good pace$hint."
}

/** Two weeks of days as bars, with a line for the goal. */
@Composable
private fun DayBars(days: List<FoodDay>, goal: Int?, picked: Int, onPick: (Int) -> Unit) {
    val bar = look.working
    val quiet = MaterialTheme.colorScheme.outlineVariant
    val mark = MaterialTheme.colorScheme.onSurfaceVariant
    val label = MaterialTheme.typography.labelMedium.copy(color = mark)
    val measurer = rememberTextMeasurer()
    val grown = remember { Animatable(0f) }
    LaunchedEffect(Unit) { grown.animateTo(1f, tween(800, 100, EaseOutCubic)) }
    val high = maxOf(days.maxOf { it.proteinG }, goal ?: 0, 60) * 1.08f
    val current by rememberUpdatedState(onPick)
    fun near(x: Float, left: Float, width: Float) = ((x - left) / width * days.size).toInt().coerceIn(0, days.lastIndex)
    Canvas(
        Modifier.fillMaxWidth().height(150.dp).padding(vertical = 8.dp)
            .semantics { contentDescription = "Protein of the last ${days.size} days. " + days.filter { it.proteinG > 0 }.joinToString { "${niceDate(it.date.toString())} ${it.proteinG} grams" } }
            .pointerInput(days) { detectTapGestures { current(near(it.x, GUTTER.toPx(), size.width - GUTTER.toPx())) } }
            .pointerInput(days) { detectHorizontalDragGestures { change, _ -> current(near(change.position.x, GUTTER.toPx(), size.width - GUTTER.toPx())) } },
    ) {
        val left = GUTTER.toPx()
        val width = size.width - left
        val bottom = size.height - 24.dp.toPx()
        val slot = width / days.size
        val w = minOf(slot - 4.dp.toPx(), 14.dp.toPx())
        drawLine(quiet, Offset(left, bottom), Offset(left + width, bottom), 1.dp.toPx())
        days.forEachIndexed { i, day ->
            val h = day.proteinG / high * bottom * grown.value
            val x = left + slot * i + (slot - w) / 2
            if (h > 0) drawRoundRect(bar.copy(alpha = if (i == picked) 1f else .5f), Offset(x, bottom - h), Size(w, h), CornerRadius(minOf(4.dp.toPx(), h)))
            else if (i == picked) drawCircle(bar, 3.dp.toPx(), Offset(x + w / 2, bottom))
        }
        if (goal != null) {
            val y = bottom - goal / high * bottom
            drawLine(mark.copy(alpha = .7f), Offset(left, y), Offset(left + width, y), 1.5.dp.toPx())
            measurer.measure("$goal", label).let { drawText(it, topLeft = Offset(0f, y - it.size.height / 2f)) }
        }
        val start = measurer.measure(shortDate(days.first().date), label)
        val end = measurer.measure(shortDate(days.last().date), label)
        drawText(start, topLeft = Offset(left, size.height - start.size.height))
        drawText(end, topLeft = Offset(left + width - end.size.width, size.height - end.size.height))
    }
}

private val GUTTER = 34.dp
