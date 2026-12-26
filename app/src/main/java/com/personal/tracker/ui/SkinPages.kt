@file:OptIn(ExperimentalLayoutApi::class)

package com.personal.tracker.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personal.tracker.R
import com.personal.tracker.data.*
import com.personal.tracker.domain.shortDate
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
internal fun SkinLogScreen(state: SkinState, model: SkinViewModel, modifier: Modifier, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    var editing by remember { mutableStateOf<LoggedSlot?>(null) }
    LazyColumn(modifier.fillMaxSize().melt(), contentPadding = PaddingValues(Edge, 6.dp, Edge, 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            PageTitle("Skincare log", onBack)
        }
        if (state.logs.isEmpty()) item { Muted("Slots you log will appear here.") }
        items(state.logs, key = { it.log.id }) { entry ->
            Panel(padding = PaddingValues(16.dp, 12.dp), onClick = { editing = entry }, action = "Edit") {
                Row(Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text("${niceDate(entry.log.date)}, ${entry.log.slot.label().lowercase()}", style = MaterialTheme.typography.titleMedium)
                        if (entry.products.isNotEmpty()) Muted(entry.products.joinToString { it.name })
                        if (entry.log.note.isNotEmpty()) Muted(entry.log.note)
                    }
                    Text(entry.log.status.label(), style = MaterialTheme.typography.titleSmall, color = if (entry.log.status == SkinStatus.SKIPPED) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.secondary)
                }
            }
        }
        if (state.hair.isNotEmpty()) item { Panel(gap = 4.dp) { Text("Hair solution", style = MaterialTheme.typography.titleLarge); Muted(state.hair.take(30).joinToString { niceDate(it.date) }) } }
        if (state.checks.isNotEmpty()) item {
            Panel(gap = 4.dp) {
                Text("Check-ins", style = MaterialTheme.typography.titleLarge)
                state.checks.take(30).forEach { Muted("${niceDate(it.date)}: ${it.words()}") }
            }
        }
    }
    editing?.let { entry ->
        var date by remember { mutableStateOf(LocalDate.parse(entry.log.date)) }
        var status by remember { mutableStateOf(entry.log.status) }
        var note by remember { mutableStateOf(entry.log.note) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(entry.log.slot.label()) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(niceDate(date.toString()), Modifier.weight(1f))
                        Link({ date = date.minusDays(1) }) { Text("Earlier") }
                        Link({ date = date.plusDays(1) }, enabled = date < state.today) { Text("Later") }
                    }
                    // Skipped means nothing was used, so it can't be swapped with the others afterwards.
                    if (entry.products.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(SkinStatus.DONE, SkinStatus.PARTLY).forEach { FilterChip(status == it, { status = it }, { Text(it.label()) }) }
                    }
                    OutlinedTextField(note, { note = it }, label = { Text("Note") })
                    Link({ model.edit { deleteLog(entry.log.id) }; editing = null }) { Text("Delete entry", color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = { Link({ model.edit { editLog(entry.log.id, date, status, note) }; editing = null }) { Text("Save") } },
            dismissButton = { Link({ editing = null }) { Text("Cancel") } },
        )
    }
}

private fun often(perWeek: Int?) = when (perWeek) { null -> "Every time"; 1 -> "Once a week"; else -> "$perWeek times a week" }

@Composable
internal fun ProductsScreen(model: SkinViewModel, modifier: Modifier, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val products by model.products.collectAsStateWithLifecycle()
    val steps by model.steps.collectAsStateWithLifecycle()
    var product by remember { mutableStateOf<SkinProduct?>(null) }
    var step by remember { mutableStateOf<SkinStepRow?>(null) }
    var addTo by remember { mutableStateOf<Slot?>(null) }
    var ordering by remember { mutableStateOf<Slot?>(null) }

    LazyColumn(modifier.fillMaxSize().melt(), contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp)) {
        item {
          Box(Modifier.padding(horizontal = Edge)) {
            PageTitle("Routine", onBack)
          }
        }
        Slot.entries.forEach { slot ->
            val mine = steps.filter { it.item.slot == slot }
            item { Heading(slot.label(), Modifier.padding(Edge, 14.dp, Edge, 4.dp)) }
            items(mine, key = { it.item.id }) { row ->
                CardRow(onClick = { step = row }, action = "Edit") {
                    Column(Modifier.weight(1f).padding(8.dp, 4.dp)) {
                        Text(row.name, style = MaterialTheme.typography.titleMedium)
                        val item = row.item
                        Muted(listOfNotNull(
                            if (item.area == Area.HANDS) "Hands" else null,
                            if (item.rotate != null) "Takes turns" else if (item.optional) "Optional" else often(item.perWeek),
                            item.laterFrom?.let { "${often(item.laterPerWeek).lowercase()} from ${shortDate(LocalDate.parse(it))}" },
                        ).joinToString(", "))
                    }
                    if (ordering == slot) {
                        IconAction(R.drawable.ic_up, "Move ${row.name} up", row != mine.first()) { model.edit { moveStep(row.item.id, -1) } }
                        IconAction(R.drawable.ic_down, "Move ${row.name} down", row != mine.last()) { model.edit { moveStep(row.item.id, 1) } }
                    }
                }
            }
            item {
                Row(Modifier.padding(horizontal = 8.dp)) {
                    Link({ addTo = slot }) { Text("Add to ${slot.label().lowercase()}") }
                    if (mine.size > 1) Link({ ordering = if (ordering == slot) null else slot }) { Text(if (ordering == slot) "Done moving" else "Change order") }
                }
            }
        }
        item {
            Heading("Products", Modifier.padding(Edge, 18.dp, Edge, 0.dp))
            Muted("Tap one to add its brand, ingredients and dates.", Modifier.padding(Edge, 2.dp, Edge, 6.dp))
        }
        items(products, key = { "p" + it.id }) { item ->
            CardRow(onClick = { product = item }, action = "Edit") {
                Column(Modifier.weight(1f).padding(8.dp, 4.dp)) {
                    Text(item.name, style = MaterialTheme.typography.titleMedium)
                    val expired = item.expiresOn?.let { LocalDate.parse(it) < LocalDate.now() } == true
                    if (expired) Text("Expired ${shortDate(LocalDate.parse(item.expiresOn!!))}", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    Muted(listOfNotNull(item.brand.ifEmpty { null }, item.kind.label(), item.openedOn?.let { "opened ${shortDate(LocalDate.parse(it))}" }).joinToString(", "))
                }
            }
        }
        item { PillButton("Add product", Modifier.padding(Edge, 8.dp), R.drawable.ic_plus) { product = SkinProduct("", "", "", ProductKind.TREATMENT, Active.NONE, "", "", null, null, Stamps(0, 0)) } }
    }

    product?.let { start -> ProductDialog(start, { product = null }, { model.edit { deleteProduct(start.id) }; product = null }) { model.edit { saveProduct(it) }; product = null } }
    step?.let { row -> StepDialog(row, { step = null }, { model.edit { deleteStep(row.item.id) }; step = null }) { perWeek, optional -> model.edit { editStep(row.item.id, perWeek, optional) }; step = null } }
    addTo?.let { slot ->
        var area by remember { mutableStateOf(Area.FACE) }
        AlertDialog(
            onDismissRequest = { addTo = null },
            title = { Text("Add to ${slot.label().lowercase()}") },
            text = {
                Column {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Area.entries.forEach { FilterChip(area == it, { area = it }, { Text(if (it == Area.FACE) "Face" else "Hands") }) } }
                    LazyColumn(Modifier.heightIn(max = 340.dp)) {
                        items(products.filter { p -> steps.none { it.item.slot == slot && it.item.area == area && it.item.productId == p.id } }, key = { it.id }) { p ->
                            Text(p.name, Modifier.fillMaxWidth().clickable { model.edit { addStep(p.id, slot, area) }; addTo = null }.padding(vertical = 14.dp))
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { Link({ addTo = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun StepDialog(row: SkinStepRow, onDismiss: () -> Unit, onRemove: () -> Unit, onSave: (Int?, Boolean) -> Unit) {
    var perWeek by remember { mutableStateOf(row.item.perWeek) }
    var optional by remember { mutableStateOf(row.item.optional) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(row.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("How often")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf(null, 1, 2, 3).forEach { FilterChip(perWeek == it, { perWeek = it }, { Text(often(it)) }) } }
                if (perWeek != null) Muted("Never two days in a row. If you skip a day, it moves to the next one.")
                if (perWeek == null && row.active in setOf(Active.RETINOID, Active.EXFOLIATING_ACID)) Text("Using this every time often irritates skin. Two or three times a week is a common ceiling to start with.", color = MaterialTheme.colorScheme.error)
                row.item.laterFrom?.let { Muted("Changes to ${often(row.item.laterPerWeek).lowercase()} on ${shortDate(LocalDate.parse(it))}. Picking a different answer above cancels that.") }
                Row(verticalAlignment = Alignment.CenterVertically) { Text("Optional", Modifier.weight(1f)); Switch(optional, { optional = it }) }
                Link(onRemove) { Text("Remove from routine", color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = { Link({ onSave(perWeek, optional) }) { Text("Save") } },
        dismissButton = { Link(onDismiss) { Text("Cancel") } },
    )
}

private fun ProductKind.label() = when (this) {
    ProductKind.CLEANSER -> "Cleanser"
    ProductKind.TREATMENT -> "Treatment"
    ProductKind.MOISTURISER -> "Moisturiser"
    ProductKind.SUNSCREEN -> "Sunscreen"
}

private fun Active.label() = when (this) {
    Active.NONE -> "None of these"
    Active.RETINOID -> "Retinal or retinol"
    Active.EXFOLIATING_ACID -> "Glycolic, lactic or salicylic acid"
    Active.AZELAIC -> "Azelaic or tranexamic acid"
    Active.VITAMIN_C -> "Vitamin C"
    Active.NIACINAMIDE -> "Niacinamide"
    Active.KOJIC -> "Kojic acid"
}

@Composable
private fun ProductDialog(start: SkinProduct, onDismiss: () -> Unit, onDelete: () -> Unit, onSave: (SkinProduct) -> Unit) {
    var p by remember { mutableStateOf(start) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (start.id.isEmpty()) "New product" else start.name) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(p.name, { p = p.copy(name = it) }, label = { Text("Name") }, singleLine = true)
                OutlinedTextField(p.brand, { p = p.copy(brand = it) }, label = { Text("Brand") }, singleLine = true)
                Text("Type")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { ProductKind.entries.forEach { FilterChip(p.kind == it, { p = p.copy(kind = it) }, { Text(it.label()) }) } }
                Text("Main active, used to keep clashing products apart")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Active.entries.forEach { FilterChip(p.active == it, { p = p.copy(active = it) }, { Text(it.label()) }) } }
                OutlinedTextField(p.ingredients, { p = p.copy(ingredients = it) }, label = { Text("Key ingredients") })
                OutlinedTextField(p.directions, { p = p.copy(directions = it) }, label = { Text("Directions") })
                DateField("Opened", p.openedOn) { p = p.copy(openedOn = it) }
                DateField("Expires", p.expiresOn) { p = p.copy(expiresOn = it) }
                if (start.id.isNotEmpty()) Link(onDelete) { Text("Delete product", color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = { Link({ onSave(p.copy(name = p.name.trim(), brand = p.brand.trim())) }, enabled = p.name.isNotBlank()) { Text("Save") } },
        dismissButton = { Link(onDismiss) { Text("Cancel") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateField(label: String, value: String?, onChange: (String?) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(if (value == null) "$label: not set" else "$label: ${LocalDate.parse(value).let { "${shortDate(it)} ${it.year}" }}", Modifier.weight(1f))
        if (value != null) Link({ onChange(null) }) { Text("Clear") }
        Link({ picking = true }) { Text("Set") }
    }
    if (picking) {
        // The picker works in UTC days, so convert in UTC both ways.
        val picker = rememberDatePickerState((value?.let(LocalDate::parse) ?: LocalDate.now()).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = { Link({ picking = false; picker.selectedDateMillis?.let { onChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString()) } }) { Text("Set") } },
            dismissButton = { Link({ picking = false }) { Text("Cancel") } },
        ) { DatePicker(picker) }
    }
}
