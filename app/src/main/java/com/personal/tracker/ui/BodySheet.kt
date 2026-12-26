package com.personal.tracker.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.personal.tracker.data.FoodEntry
import com.personal.tracker.data.Reading
import com.personal.tracker.data.ReadingKind
import com.personal.tracker.domain.*
import com.personal.tracker.number
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** What the sheet of the day can log. */
internal enum class Daily(val title: String) { Food("Food"), Weight("Body weight"), Fat("Body fat") }

/** Logs what belongs to the day rather than to a workout: food, body weight and, about once a week, body fat. Opens on [open]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DailySheet(readings: List<Reading>, food: List<FoodEntry>, open: Daily, onDismiss: () -> Unit, edit: Edit) {
    var page by rememberSaveable { mutableStateOf(open) }
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val touch = LocalHapticFeedback.current
    fun save(kind: ReadingKind, value: Double) {
        touch.performHapticFeedback(HapticFeedbackType.Confirm)
        edit { logReading(kind, value) }
        scope.launch { sheet.hide() }.invokeOnCompletion { onDismiss() }
    }
    ModalBottomSheet(onDismiss, sheetState = sheet, containerColor = MaterialTheme.colorScheme.surface) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
            Switcher(Daily.entries, page, { it.title }) { page = it }
            AnimatedContent(page, transitionSpec = { sideways(targetState > initialState) }, label = "page") { shown ->
                Column(Modifier.padding(top = 14.dp)) {
                    when (shown) {
                        Daily.Food -> FoodPage(food, readings, edit)
                        Daily.Weight -> WeightPage(readings, { page = Daily.Fat }) { save(ReadingKind.BODY_WEIGHT, it) }
                        Daily.Fat -> FatPage(readings) { save(ReadingKind.BODY_FAT, it) }
                    }
                }
            }
        }
    }
}

internal fun ReadingKind.title() = if (this == ReadingKind.BODY_FAT) "Body fat" else "Body weight"

@Composable
private fun WeightPage(readings: List<Reading>, onFat: () -> Unit, onSave: (Double) -> Unit) {
    val today = LocalDate.now()
    val mine = readings.filter { it.kind == ReadingKind.BODY_WEIGHT }
    val logged = mine.firstOrNull { it.date == today.toString() }
    var value by rememberSaveable { mutableStateOf(mine.firstOrNull()?.value) }
    BigNumber("Body weight", value, "kg", 30.0..200.0) { value = it }
    Dial("Body weight in kilograms", value ?: 70.0, 30, 200, 10) { value = it }
    Column(Modifier.padding(Edge, 14.dp, Edge, 0.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val before = mine.firstOrNull { it.date != today.toString() }
        if (before == null) Muted("Slide to your weight, or tap the number to type it. Weigh yourself at the same point in your day, such as after waking.")
        else Muted("${kg(before.value)} kg ${whenWas(before.date, today)}." + (weekAverage(mine, today)?.let { " Average of the last 7 days ${kg(it)} kg." } ?: ""))
        MainButton(value?.let { (if (logged == null) "Save " else "Change to ") + "${kg(it)} kg" } ?: "Save", Modifier.fillMaxWidth(), enabled = value != null) { value?.let(onSave) }
        if (bodyFatDue(readings, today)) Link(onFat, Modifier.align(Alignment.CenterHorizontally)) {
            val last = readings.firstOrNull { it.kind == ReadingKind.BODY_FAT }
            Text(if (last == null) "Estimate your body fat too" else "Body fat was ${ChronoUnit.DAYS.between(LocalDate.parse(last.date), today)} days ago. Do it now")
        }
    }
}

@Composable
private fun FatPage(readings: List<Reading>, onSave: (Double) -> Unit) {
    val context = LocalContext.current
    val today = LocalDate.now()
    val last = readings.firstOrNull { it.kind == ReadingKind.BODY_FAT }
    var value by rememberSaveable { mutableStateOf(last?.value) }
    var said by rememberSaveable { mutableStateOf<String?>(null) }
    var copied by rememberSaveable { mutableStateOf(false) }
    val prefs = remember { context.getSharedPreferences("body", Context.MODE_PRIVATE) }
    var table by remember { mutableStateOf(prefs.getString("table", null)) }
    val clipboard = context.getSystemService(ClipboardManager::class.java)
    Column(Modifier.padding(horizontal = Edge), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Panel(gap = 10.dp) {
            Text("1. Ask an AI app with a photo of you", style = MaterialTheme.typography.titleLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Muted("Compare me with", Modifier.weight(1f))
                listOf("Men", "Women").forEach { name -> FilterChip(table == name, { table = name; copied = false; prefs.edit().putString("table", name).apply() }, { Text(name) }) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                MainButton(if (copied) "Copied" else "Copy prompt", Modifier.weight(1f), enabled = table != null) {
                    clipboard.setPrimaryClip(ClipData.newPlainText("Body fat prompt", bodyFatPrompt(table == "Men")))
                    copied = true
                }
                if (table != null) SideButton("Share") { context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, bodyFatPrompt(table == "Men")), "Send the prompt to")) }
            }
            Muted(if (copied) "Start a new chat in Claude, ChatGPT or Gemini, add the photo, paste and send." else "Same spot, same light, after you wake up. Stand relaxed, stomach and chest uncovered. Your face can stay out of it.")
        }
        Panel(gap = 10.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Text("2. Bring its answer back", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
              SideButton("Paste") {
                val text = clipboard.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                val found = readBodyFat(text)
                if (found != null) value = found
                said = if (found != null) null else readRetake(text)?.let { "It asks for another photo: $it" } ?: "No result in what you copied. Copy the whole answer, with the last line, and try again."
              }
            }
            said?.let { Notice(it) }
        }
    }
    BigNumber("Body fat", value, "%", 3.0..60.0, Modifier.padding(top = 8.dp)) { value = it }
    Dial("Body fat in percent", value ?: 20.0, 3, 60, 2) { value = it }
    Column(Modifier.padding(Edge, 14.dp, Edge, 0.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        MainButton(value?.let { "Save ${kg(it)}%" } ?: "Save", Modifier.fillMaxWidth(), enabled = value != null) { value?.let(onSave) }
        Muted((last?.let { "${kg(it.value)}% ${whenWas(it.date, today)}. " } ?: "") + "An estimate can be a few points off, so use the same app every time and watch the direction. The photo goes to that app, never to this one.")
    }
}

/** The number being set. A tap opens the keyboard. */
@Composable
private fun BigNumber(name: String, value: Double?, unit: String, allowed: ClosedRange<Double>, modifier: Modifier = Modifier, onChange: (Double) -> Unit) {
    var typing by remember { mutableStateOf(false) }
    if (typing) NumberDialog(name, unit, value, allowed, { typing = false }) { onChange(it); typing = false }
    Row(modifier.fillMaxWidth().clickable(onClickLabel = "Type a number") { typing = true }.semantics(mergeDescendants = true) {}, Arrangement.Center) {
        Text(value?.let { "%.1f".format(java.util.Locale.ENGLISH, it) } ?: "–", Modifier.alignByBaseline(), style = number(68))
        Text(unit, Modifier.alignByBaseline().padding(start = 6.dp), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun NumberDialog(name: String, unit: String, last: Double?, allowed: ClosedRange<Double>, onDismiss: () -> Unit, onSave: (Double) -> Unit) {
    var text by remember { mutableStateOf(last?.let(::kg).orEmpty()) }
    val value = parseWeight(text)?.takeIf { it in allowed }
    val wrong = text.isNotEmpty() && value == null
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(name) },
        text = {
            OutlinedTextField(text, { text = it }, label = { Text(unit) }, singleLine = true, isError = wrong,
                supportingText = if (wrong) ({ Text("Enter ${kg(allowed.start)} to ${kg(allowed.endInclusive)}.") }) else null, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
        },
        confirmButton = { Link({ onSave(value!!) }, enabled = value != null) { Text("Set") } },
        dismissButton = { Link(onDismiss) { Text("Cancel") } },
    )
}

/**
 * The drum of a weighing scale, turned by a finger. It rolls on when flicked, settles on a mark and ticks in the hand.
 * It runs from [low] to [high] with [per] marks to each whole number.
 */
@Composable
internal fun Dial(name: String, value: Double, low: Int, high: Int, per: Int, onChange: (Double) -> Unit) {
    val last = ((high - low) * per).toFloat()
    fun mark(of: Double) = ((of - low) * per).toFloat().coerceIn(0f, last)
    fun worth(at: Int) = tenths(low + at / per.toDouble())
    var at by remember { mutableFloatStateOf(mark(value)) }
    var rolling by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()
    val touch = LocalHapticFeedback.current
    val change by rememberUpdatedState(onChange)
    fun turn(to: Float) {
        val before = at.roundToInt()
        at = to.coerceIn(0f, last)
        val now = at.roundToInt()
        if (now != before) { touch.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick); change(worth(now)) }
    }
    // A typed or pasted number turns the drum too.
    LaunchedEffect(value) { if (rolling?.isActive != true && mark(value).roundToInt() != at.roundToInt()) animate(at, mark(value), animationSpec = spring(dampingRatio = .85f, stiffness = 120f)) { v, _ -> at = v } }
    val gap = with(LocalDensity.current) { (if (per > 5) 11 else 20).dp.toPx() }
    val colors = look
    val ink = MaterialTheme.colorScheme.onSurface
    val style = number(17).copy(color = ink)
    val measurer = rememberTextMeasurer(64)
    Canvas(
        Modifier.fillMaxWidth().height(96.dp)
            .semantics { contentDescription = name; progressBarRangeInfo = ProgressBarRangeInfo(value.toFloat(), low.toFloat()..high.toFloat(), last.toInt() - 1); setProgress { change(worth(mark(it.toDouble()).roundToInt())); true } }
            .draggable(
                rememberDraggableState { turn(at - it / gap) }, Orientation.Horizontal, startDragImmediately = rolling?.isActive == true, onDragStarted = { rolling?.cancel() },
                onDragStopped = { speed ->
                    rolling = scope.launch {
                        AnimationState(at, -speed / gap).animateDecay(exponentialDecay(frictionMultiplier = 1.6f)) { turn(this.value); if (at == 0f || at == last) cancelAnimation() }
                        animate(at, at.roundToInt().toFloat(), animationSpec = spring(stiffness = 500f)) { v, _ -> at = v }
                    }
                },
            ),
    ) {
        val r = size.width * .52f
        val mid = size.width / 2
        val top = 10.dp.toPx()
        val reach = (r * PI / 2 / gap).toInt()
        for (i in (at.toInt() - reach).coerceAtLeast(0)..(at.toInt() + reach + 1).coerceAtMost(last.toInt())) {
            val angle = (i - at) * gap / r
            if (abs(angle) > 1.45f) continue
            val x = mid + r * sin(angle)
            val near = cos(angle)
            val whole = i % per == 0
            val length = (if (whole) 34 else if (per == 10 && i % 5 == 0) 25 else 16).dp.toPx()
            drawLine(ink.copy(alpha = near.pow(3) * if (whole) .85f else .4f), Offset(x, top), Offset(x, top + length), (if (whole) 2.2f else 1.5f).dp.toPx() * near.coerceAtLeast(.4f), StrokeCap.Round)
            if (whole) measurer.measure("${low + i / per}", style).let { drawText(it, topLeft = Offset(x - it.size.width / 2f, top + 42.dp.toPx()), alpha = near.pow(4)) }
        }
        val tall = 40.dp.toPx()
        drawLine(colors.glow.copy(alpha = .22f), Offset(mid, top - 4.dp.toPx()), Offset(mid, top + tall), 11.dp.toPx(), StrokeCap.Round)
        drawLine(colors.working, Offset(mid, top - 4.dp.toPx()), Offset(mid, top + tall), 3.5.dp.toPx(), StrokeCap.Round)
    }
}
