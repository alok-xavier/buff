@file:OptIn(ExperimentalLayoutApi::class)

package com.personal.tracker.ui

import com.personal.tracker.Edition
import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.personal.tracker.R
import com.personal.tracker.TrackerApplication
import com.personal.tracker.data.*
import com.personal.tracker.domain.HowTo
import com.personal.tracker.domain.PlannedStep
import com.personal.tracker.domain.RoutineStep
import com.personal.tracker.domain.howToApply
import com.personal.tracker.number
import java.time.LocalDate
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SkinViewModel(app: Application) : AndroidViewModel(app) {
    private val repository = (app as TrackerApplication).skin
    val state: StateFlow<SkinState?> = repository.state.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val products = repository.products.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val steps = repository.steps.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun edit(block: suspend SkinRepository.() -> Unit) {
        viewModelScope.launch { repository.block() }
    }
}

private enum class SkinPage { Today, Log, Products }

@Composable
fun SkinScreen(modifier: Modifier, model: SkinViewModel = viewModel()) {
    val loaded by model.state.collectAsStateWithLifecycle()
    val state = loaded ?: return Box(modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
    var page by rememberSaveable { mutableStateOf(SkinPage.Today) }
    Pages(page, key = { it }, depth = { if (it == SkinPage.Today) 0 else 1 }) { shown -> when (shown) {
        SkinPage.Today -> Today(state, model, modifier, { page = SkinPage.Log }, { page = SkinPage.Products })
        SkinPage.Log -> SkinLogScreen(state, model, modifier) { page = SkinPage.Today }
        SkinPage.Products -> ProductsScreen(model, modifier) { page = SkinPage.Today }
    } }
}

@Composable
private fun Today(state: SkinState, model: SkinViewModel, modifier: Modifier, onLog: () -> Unit, onProducts: () -> Unit) {
    // Switches and a picked slot only last until something is logged.
    val newest = state.logs.firstOrNull()?.log?.id
    var picked by rememberSaveable(newest) { mutableStateOf<Slot?>(null) }
    var choices by remember(newest, picked) { mutableStateOf(emptyMap<String, Boolean>()) }
    // The entry just made stays in view, so tapping on finds no button. Leaving the page or the app moves on to what comes next.
    var just by remember { mutableStateOf<String?>(null) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { just = null }
    var again by remember(newest, picked) { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    var showHow by remember { mutableStateOf(false) }
    val made = state.logs.firstOrNull { it.log.id == just }
    val slot = picked ?: made?.log?.slot ?: if (state.finished) state.logs.first().log.slot else state.next
    val entry = if (again) null else made?.takeIf { it.log.slot == slot } ?: state.logged(slot)
    val plan = state.plan(slot, choices)

    fun toggle(step: PlannedStep) {
        val rivals = plan.filter { com.personal.tracker.domain.conflict(it.step, step.step) }.map { it.step.id }
        // Switching one of a pair on replaces the other, which stays free to come back.
        choices = choices - rivals.toSet() + (step.step.id to !step.on)
    }

    Column(modifier.fillMaxSize()) {
        LazyColumn(Modifier.weight(1f).melt(), contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                Row(Modifier.padding(Edge, 10.dp, Edge, 12.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Muted(if (state.finished) "Done for today" else if (slot == state.next || entry != null) "Next: ${state.next.label().lowercase()}" else "Your pick")
                        TabTitle("Skincare")
                    }
                    PillButton("Products", icon = R.drawable.ic_skin, onClick = onProducts)
                    RoundButton(R.drawable.ic_history, "Skincare log", onClick = onLog)
                }
                Switcher(Slot.entries, slot, { it.label() }) { if (it != slot) { picked = it; just = null } }
                Column(Modifier.padding(Edge, 10.dp, Edge, 0.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FourWeeks(state)
                    if (entry == null) state.notes(slot, plan).forEach { Notice(it) }
                    else LoggedCard(entry, onUndo = { just = null; model.edit { deleteLog(entry.log.id) } }, onAgain = { again = true })
                }
            }
            if (entry == null) Area.entries.forEach { area ->
                val steps = plan.filter { it.step.area == area }
                if (steps.isNotEmpty()) {
                    item {
                        Row(Modifier.padding(Edge, 14.dp, Edge, 2.dp).heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
                            Heading(area.label(), Modifier.weight(1f))
                            if (area == plan.first().step.area) Link({ showHow = true }, Modifier.offset(x = 12.dp)) { Text("How to apply") }
                        }
                    }
                    items(steps, key = { it.step.id }) { StepRow(it) { toggle(it) } }
                }
            }
            if (entry == null && plan.isEmpty()) item { Panel(Modifier.padding(Edge)) { Muted("Nothing here yet. Add products to this slot under Products.") } }
            item { Extras(state, model) { checking = true } }
        }
        // The bar stays when there is nothing to press, or the next quick tap would land on whatever slid into its place.
        Row(Modifier.padding(horizontal = Edge, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            fun log(skipped: Boolean) {
                val with = choices
                val second = again
                model.edit { log(slot, with, skipped = skipped, again = second)?.let { just = it } }
            }
            if (entry == null) SideButton("Skip", Modifier.weight(1f).height(56.dp)) { log(true) }
            MainButton(if (entry == null) "Done" else "Logged", Modifier.weight(2.4f), entry == null && plan.any { it.on }) { log(false) }
        }
    }
    if (showHow) HowToSheet(slot, plan.filter { it.on }.map { it.step }) { showHow = false }
    if (checking) CheckDialog(state.checks.firstOrNull { it.date == state.today.toString() }, { checking = false }) { d, o, i, b ->
        checking = false
        model.edit { check(d, o, i, b) }
    }
}

/** Stands where the steps were once a slot is logged. */
@Composable
private fun LoggedCard(entry: LoggedSlot, onUndo: () -> Unit, onAgain: () -> Unit) = Panel(gap = 6.dp) {
    Heading(entry.log.status.label())
    if (entry.products.isNotEmpty()) Text(entry.products.joinToString("\n") { it.name })
    Muted("Logged for ${niceDate(entry.log.date)}. Log it again only if you slept twice.")
    Row(Modifier.padding(top = 6.dp), Arrangement.spacedBy(8.dp)) {
        SideButton("Undo", Modifier.weight(1f), onClick = onUndo)
        SideButton("Log again", Modifier.weight(1f), onClick = onAgain)
    }
}

private fun Area.label() = if (this == Area.FACE) "Face" else "Hands"

/** What goes on now, in order, and how. Hair comes last because it isn't tied to a slot. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HowToSheet(slot: Slot, steps: List<RoutineStep>, onDismiss: () -> Unit) =
    ModalBottomSheet(onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.surface) {
        LazyColumn(Modifier.fillMaxHeight(), contentPadding = PaddingValues(Edge, 0.dp, Edge, 28.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { Text(slot.label(), style = MaterialTheme.typography.headlineLarge) }
            itemsIndexed(steps) { i, step -> Panel { HowToRow("${i + 1}", if (step.area == Area.HANDS) "${step.name}, hands" else step.name, howToApply(step.kind, step.active)) } }
            Edition.hair?.let { item { Panel { HowToRow(null, "Hair solution", it) } } }
            item { Muted("General guidance, not medical advice. If your product's label says something else, follow the label.") }
        }
    }

@Composable
private fun HowToRow(place: String?, name: String, how: HowTo) = Row {
    if (place != null) Text(place, Modifier.width(30.dp).alignByBaseline(), style = number(22), color = MaterialTheme.colorScheme.secondary)
    Column(Modifier.weight(1f).alignByBaseline(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(name, style = MaterialTheme.typography.titleLarge)
        how.lines.forEach { Text(it) }
        Muted(how.source)
    }
}

@Composable
private fun StepRow(planned: PlannedStep, onToggle: () -> Unit) {
    val step = planned.step
    CardRow {
        Row(Modifier.toggleable(planned.on, enabled = !planned.blocked, role = Role.Checkbox) { onToggle() }.heightIn(min = 46.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Check(planned.on)
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(step.name, style = MaterialTheme.typography.titleMedium, color = if (planned.on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
                listOfNotNull(step.detail.ifEmpty { null }, planned.why).takeIf { it.isNotEmpty() }?.let { Muted(it.joinToString(". ")) }
            }
        }
    }
}

/** 28 days, oldest first: top half After waking, bottom half Before sleep. Skipped and unlogged look equally quiet. */
@Composable
private fun FourWeeks(state: SkinState) {
    val byDay = state.logs.groupBy { it.log.date }
    val done = state.logs.count { it.log.status != SkinStatus.SKIPPED && LocalDate.parse(it.log.date) > state.today.minusDays(28) }
    Panel(Modifier.semantics(mergeDescendants = true) { contentDescription = "$done slots logged in the last 28 days" }, gap = 10.dp) {
        Row {
            Text("Last four weeks", Modifier.weight(1f).alignByBaseline(), style = MaterialTheme.typography.titleSmall)
            Muted("$done of 56", Modifier.alignByBaseline())
        }
        Row(Modifier.fillMaxWidth().height(44.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            for (back in 27 downTo 0) {
                val logs = byDay[state.today.minusDays(back.toLong()).toString()].orEmpty()
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Slot.entries.forEach { slot ->
                        val status = logs.filter { it.log.slot == slot }.minOfOrNull { it.log.status }
                        val color = when (status) {
                            SkinStatus.DONE -> look.working
                            SkinStatus.PARTLY -> look.working.copy(alpha = .45f)
                            else -> look.raised
                        }
                        Box(Modifier.weight(1f).fillMaxWidth().background(color, CircleShape))
                    }
                }
            }
        }
        Row {
            Text(niceDate(state.today.minusDays(27).toString()), Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Today", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Extras(state: SkinState, model: SkinViewModel, onCheck: () -> Unit) = Column(Modifier.padding(Edge, 18.dp, Edge, 0.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    val hair = state.hair.firstOrNull()
    if (Edition.hair != null) ExtraRow("Hair solution", hair?.let { "Last used ${niceDate(it.date)}" } ?: "Not logged yet") {
        if (hair?.date == state.today.toString()) Link({ model.edit { deleteHair(hair.id) } }) { Text("Undo") }
        else SideButton("Hair done") { model.edit { logHair() } }
    }
    val check = state.checks.firstOrNull()
    ExtraRow("Skin check-in", check?.let { "${niceDate(it.date)}: ${it.words()}" } ?: "Optional, takes a few seconds") {
        SideButton(if (check?.date == state.today.toString()) "Change" else "Check in", onClick = onCheck)
    }
    if (check != null && check.irritation == 2) Muted("If irritation stays strong or keeps coming back, see a dermatologist.")
}

@Composable
private fun ExtraRow(title: String, detail: String, action: @Composable () -> Unit) = Row(Modifier.fillMaxWidth().card().padding(16.dp, 12.dp, 12.dp, 12.dp), verticalAlignment = Alignment.CenterVertically) {
    Column(Modifier.weight(1f).padding(end = 10.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Muted(detail)
    }
    action()
}

private val levels = listOf("None", "Mild", "Strong")

internal fun SkinCheck.words(): String = listOf("dryness" to dryness, "oiliness" to oiliness, "irritation" to irritation, "breakouts" to breakouts)
    .filter { it.second > 0 }.joinToString { "${levels[it.second].lowercase()} ${it.first}" }.ifEmpty { "all clear" }

@Composable
private fun CheckDialog(start: SkinCheck?, onDismiss: () -> Unit, onSave: (Int, Int, Int, Int) -> Unit) {
    val names = listOf("Dryness", "Oiliness", "Irritation", "Breakouts")
    val values = remember { mutableStateListOf(start?.dryness ?: 0, start?.oiliness ?: 0, start?.irritation ?: 0, start?.breakouts ?: 0) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("How is your skin?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                names.forEachIndexed { i, name ->
                    Text(name, color = MaterialTheme.colorScheme.onSurface)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        levels.forEachIndexed { n, level -> FilterChip(values[i] == n, { values[i] = n }, { Text(level) }, Modifier.semantics { contentDescription = "$name: $level" }) }
                    }
                }
                if (values[2] == 2) Muted("Treatments will pause for this day and the next two. Cleanser, moisturiser and sunscreen stay.")
            }
        },
        confirmButton = { Link({ onSave(values[0], values[1], values[2], values[3]) }) { Text("Save") } },
        dismissButton = { Link(onDismiss) { Text("Cancel") } },
    )
}
