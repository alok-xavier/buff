package com.personal.tracker.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** The strong colour marks the muscles doing the work, the pale one those that help. Same colours as on the body. */
@Composable
fun Muscles(main: List<String>, helpers: List<String>) = Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    MuscleLine(look.working, "Works", main)
    if (helpers.isNotEmpty()) MuscleLine(look.helping, "Helps", helpers)
}

@Composable
private fun MuscleLine(color: Color, label: String, names: List<String>) = Row {
    Box(Modifier.padding(top = 6.dp).size(9.dp).background(color, CircleShape))
    Text(label, Modifier.padding(start = 8.dp).width(50.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(names.joinToString().lowercase().replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.bodyMedium)
}

/** How to do an exercise. A sheet, so the workout underneath keeps its place. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuideSheet(exerciseId: String, name: String, onDismiss: () -> Unit) {
    LocalExercises.current[exerciseId]?.takeIf { it.isOwn }?.let { return OwnExerciseGuide(it, onDismiss) }
    val guide = rememberGuide(exerciseId)
    val turns = LocalStage.current.works
    ModalBottomSheet(onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.surface) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Text(name, Modifier.padding(horizontal = Edge), style = MaterialTheme.typography.headlineLarge)
            Film3D(exerciseId, small = false, Modifier.padding(top = 14.dp).fillMaxWidth().height(if (turns) 520.dp else 300.dp))
            if (turns) Muted("Drag to turn, tap to pause", Modifier.padding(Edge, 10.dp, Edge, 0.dp))
            Column(Modifier.padding(start = Edge, end = Edge, top = 16.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (guide == null) return@Column
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(guide.think, style = MaterialTheme.typography.headlineMedium)
                    Text(guide.feel, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Panel(Modifier.padding(top = 6.dp)) { Muscles(guide.primary, guide.secondary) }
                Section("Set up") { guide.setup.forEachIndexed { i, line -> Item("${i + 1}", line) } }
                Section("Do") { guide.cues.forEach { Item("•", it) } }
                Section("Breathe") { Text(guide.breathe) }
                Section("Avoid") { guide.avoid.forEach { Item("•", it) } }
                guide.elsewhere?.let { (where, fix) ->
                    Section("Feel it somewhere else?") {
                        Text(where, fontWeight = FontWeight.SemiBold)
                        Text(fix)
                    }
                }
                if (guide.tips.isNotEmpty()) Section("Worth trying") { guide.tips.forEach { if (guide.tips.size > 1) Item("•", it) else Text(it) } }
                Surface(color = MaterialTheme.colorScheme.errorContainer, contentColor = MaterialTheme.colorScheme.onErrorContainer, shape = MaterialTheme.shapes.medium) {
                    Text("Stop if ${guide.stop}.", Modifier.fillMaxWidth().padding(16.dp))
                }
                Muted("General guidance, not medical advice.")
                Muted(BODY_CREDIT)
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) = Panel(gap = 6.dp) {
    Text(title, style = MaterialTheme.typography.titleLarge)
    content()
}

@Composable
private fun Item(mark: String, text: String) = Row(verticalAlignment = Alignment.Top) {
    Text(mark, Modifier.width(22.dp), color = MaterialTheme.colorScheme.secondary)
    Text(text)
}
