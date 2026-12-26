package com.personal.tracker.ui

import androidx.core.content.edit
import com.personal.tracker.Edition
import android.app.Application
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.personal.tracker.R
import com.personal.tracker.TrackerApplication
import com.personal.tracker.number
import com.personal.tracker.coach.planRequest
import com.personal.tracker.coach.readPlan
import com.personal.tracker.domain.CheckedLine
import com.personal.tracker.domain.checkPlan
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class Review(val summary: String, val lines: List<CheckedLine>, val accepted: Set<Int>)

class CoachViewModel(app: Application) : AndroidViewModel(app) {
    private val repository = (app as TrackerApplication).repository
    val plan = repository.activePlan.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val review = MutableStateFlow<Review?>(null)
    val message = MutableStateFlow<String?>(null)
    private val prefs = app.getSharedPreferences("plan", Context.MODE_PRIVATE)

    /** What the AI app should know about the person. Kept as it is typed. */
    val about = MutableStateFlow(prefs.getString("about", null) ?: Edition.ABOUT)
    fun tell(text: String) { about.value = text; prefs.edit { putString("about", text) } }

    fun request(onReady: (String) -> Unit) {
        viewModelScope.launch { onReady(planRequest(repository.split.first(), repository.history.first(), LocalDate.now().toString(), repository.readings.first(), repository.food.first(), about.value)) }
    }

    fun read(text: String) {
        viewModelScope.launch {
            val reply = readPlan(text)
            message.value = if (reply == null) "No plan found in what you copied. Copy the whole reply, including the last block, and try again." else null
            review.value = reply?.let {
                val lines = checkPlan(it.lines, repository.knownExercises())
                Review(it.summary, lines, lines.indices.filter { i -> lines[i].blocked == null && lines[i].warning == null }.toSet())
            }
        }
    }

    fun toggle(i: Int) = review.update { it?.copy(accepted = if (i in it.accepted) it.accepted - i else it.accepted + i) }

    fun nudge(i: Int, steps: Int) = review.update { now ->
        now?.copy(lines = now.lines.mapIndexed { n, line ->
            val weight = line.line.weightKg
            val known = line.known
            if (n != i || weight == null || known == null) return@mapIndexed line
            val most = if (known.pain) known.lastTopKg else null
            val changed = (weight + steps * known.stepKg).coerceAtLeast(minOf(weight, known.stepKg))
            line.copy(line = line.line.copy(weightKg = if (most != null) minOf(changed, most) else changed))
        })
    }

    fun save() {
        val now = review.value ?: return
        viewModelScope.launch {
            repository.savePlan(now.lines.filterIndexed { i, _ -> i in now.accepted })
            review.value = null
            message.value = "Plan saved. It's used the next time you start each exercise."
        }
    }

    fun clearPlan() { viewModelScope.launch { repository.clearPlan(); message.value = "Plan removed. Suggestions go back to the built-in rules." } }
}

@Composable
fun CoachScreen(modifier: Modifier, onBack: () -> Unit, model: CoachViewModel = viewModel()) {
    val review by model.review.collectAsStateWithLifecycle()
    val message by model.message.collectAsStateWithLifecycle()
    val plan by model.plan.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val back = { if (review != null) model.review.value = null else onBack() }
    BackHandler(onBack = back)
    LazyColumn(modifier.fillMaxSize().melt(), contentPadding = PaddingValues(Edge, 6.dp, Edge, 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            PageTitle(if (review == null) "Plan with AI" else "Check the plan", back)
        }
        val now = review
        if (now == null) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    message?.let { Notice(it) }
                  Panel(gap = 12.dp) {
                    Text("1. Send your recent workouts to an AI app", style = MaterialTheme.typography.titleLarge)
                    val about by model.about.collectAsStateWithLifecycle()
                    OutlinedTextField(about, model::tell, Modifier.fillMaxWidth(), label = { Text("About you") }, placeholder = { Text("Your goal, how long you've trained, days a week, anything to avoid") }, maxLines = 6, shape = MaterialTheme.shapes.medium)
                    MainButton("Send", Modifier.fillMaxWidth()) {
                        model.request { text ->
                            context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Send to"))
                        }
                    }
                    Muted("Pick Claude, ChatGPT or another AI app in the list. The message has what you wrote above, your split, up to 9 recent workouts, and the body weight, body fat, protein and calories you logged. No skincare.")
                  }
                  Panel(gap = 12.dp) {
                    Text("2. Copy the whole reply, come back and paste it", style = MaterialTheme.typography.titleLarge)
                    SideButton("Paste the reply", Modifier.fillMaxWidth()) {
                        val clip = context.getSystemService(ClipboardManager::class.java).primaryClip
                        model.read(clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty())
                    }
                    Muted("You approve every change before it's used.")
                  }
                }
            }
            if (plan.isNotEmpty()) {
                item { Heading("Waiting to be used", Modifier.padding(top = 12.dp)) }
                items(plan, key = { it.item.id }) { row ->
                    Panel(padding = PaddingValues(16.dp, 12.dp)) {
                        Text(row.name, style = MaterialTheme.typography.titleMedium)
                        val p = row.item
                        Muted(listOfNotNull(p.weightKg?.let { "${kg(it)} ${p.weightMeaning.unit()}" }, "${p.sets} sets of ${p.repMin}–${p.repMax}").joinToString(", "))
                    }
                }
                item { Link(model::clearPlan, contentPadding = PaddingValues(0.dp)) { Text("Remove this plan", color = MaterialTheme.colorScheme.error) } }
            }
        } else {
            if (now.summary.isNotEmpty()) item { Text(now.summary) }
            itemsIndexed(now.lines) { i, line ->
                Panel(padding = PaddingValues(6.dp, 8.dp), lit = i in now.accepted) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(i in now.accepted, { model.toggle(i) }, enabled = line.blocked == null)
                        Column(Modifier.weight(1f).padding(start = 8.dp)) {
                            Text(line.known?.name ?: line.line.exercise, style = MaterialTheme.typography.titleMedium)
                            Muted("${line.line.sets} sets of ${line.line.repMin}–${line.line.repMax}" + (line.known?.lastTopKg?.let { ", last ${kg(it)} kg" } ?: ""))
                        }
                        line.line.weightKg?.takeIf { line.blocked == null }?.let { weight ->
                            Link({ model.nudge(i, -1) }, Modifier.size(44.dp), contentPadding = PaddingValues(0.dp)) { Icon(painterResource(R.drawable.ic_minus), "Less") }
                            Text("${kg(weight)} kg", style = number(22))
                            Link({ model.nudge(i, 1) }, Modifier.size(44.dp), contentPadding = PaddingValues(0.dp)) { Icon(painterResource(R.drawable.ic_plus), "More") }
                        }
                    }
                    Column(Modifier.padding(start = 56.dp, bottom = 10.dp)) {
                        if (line.line.reason.isNotEmpty()) Muted(line.line.reason)
                        (line.blocked ?: line.warning)?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
                    }
                }
            }
            item { MainButton("Use ${now.accepted.size} of ${now.lines.size}", Modifier.fillMaxWidth(), now.accepted.isNotEmpty(), model::save) }
        }
    }
}
