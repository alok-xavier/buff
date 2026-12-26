package com.personal.tracker.coach

import com.personal.tracker.Edition
import com.personal.tracker.data.DayPlan
import com.personal.tracker.data.FoodEntry
import com.personal.tracker.data.PastWorkout
import com.personal.tracker.data.Reading
import com.personal.tracker.data.ReadingKind
import com.personal.tracker.data.SetType
import com.personal.tracker.data.WeightMeaning
import com.personal.tracker.domain.PlanLine
import com.personal.tracker.domain.foodDays
import com.personal.tracker.domain.weekAverage
import com.personal.tracker.ui.kg
import com.personal.tracker.ui.summary
import com.personal.tracker.ui.unit
import java.time.LocalDate
import kotlin.math.roundToInt
import org.json.JSONException
import org.json.JSONObject

data class PlanReply(val summary: String, val lines: List<PlanLine>)

/** The message shared with an AI app. It holds workouts, body weight, body fat and daily protein and calories: no skincare or hair treatment. */
fun planRequest(split: List<DayPlan>, history: List<PastWorkout>, today: String, readings: List<Reading> = emptyList(), food: List<FoodEntry> = emptyList(), about: String = Edition.ABOUT): String = buildString {
    appendLine("Please plan my next week of lifting.")
    appendLine()
    if (about.isNotBlank()) appendLine("About me: ${about.trim()}")
    appendLine("Today is $today.")
    appendLine()
    appendLine("My split (sets x reps, what the weight means, smallest weight jump):")
    split.forEach { day ->
        appendLine("${day.day.name}:")
        day.exercises.forEach { row ->
            val t = row.item.target
            val step = if (row.weightMeaning == WeightMeaning.BODYWEIGHT) "" else ", jumps of ${kg(row.weightStepKg)} kg"
            appendLine("- ${row.name}: ${t.sets} x ${t.repMin}-${t.repMax}, ${row.weightMeaning.unit()}$step")
        }
    }
    appendLine()
    appendLine("My last sessions, newest first (weight × reps):")
    history.take(9).forEach { workout ->
        appendLine("${workout.workout.date} ${workout.dayName ?: "Workout"}")
        workout.exercises.filter { it.workingSets.isNotEmpty() }.forEach { past ->
            val left = past.sets.last { it.type == SetType.WORKING }.repsInReserve?.let { ", reps left in the last set: ${if (it == 4) "4 or more" else "$it"}" }.orEmpty()
            val pain = if (past.row.item.pain) " [pain or discomfort]" else ""
            appendLine("- ${past.row.name}: ${summary(past.workingSets)} (${past.row.item.weightMeaning.unit()})$left$pain")
        }
    }
    val weights = readings.filter { it.kind == ReadingKind.BODY_WEIGHT }
    // Weighed daily, so whole weeks say more than single mornings.
    (0L..4L).mapNotNull { week -> LocalDate.parse(today).minusDays(week * 7).let { end -> weekAverage(weights, end)?.let { "week to $end: ${kg(it)} kg" } } }.ifNotEmpty {
        appendLine()
        appendLine("My body weight, 7-day averages, newest first: ${joinToString()}")
    }
    readings.filter { it.kind == ReadingKind.BODY_FAT }.take(5).ifNotEmpty {
        appendLine()
        appendLine("My body fat, estimated from photos and only roughly right, newest first: ${joinToString { "${it.date}: ${kg(it.value)}%" }}")
    }
    foodDays(food).filter { it.date < LocalDate.parse(today) && it.date >= LocalDate.parse(today).minusDays(14) }.ifNotEmpty {
        val kcal = mapNotNull { it.kcal }
        appendLine()
        appendLine("My food on the ${if (size == 1) "one day" else "$size days"} I logged in the last two weeks, average per day: ${map { it.proteinG }.average().roundToInt()} g protein" + (if (kcal.isEmpty()) "" else ", about ${kcal.average().roundToInt()} kcal"))
    }
    appendLine()
    appendLine("Rules: use only exercise names from my lists, spelled the same. Raise a weight by at most one jump, and only when I reached the top of the rep range on every set or had 3 or more reps left in the last set. Never raise an exercise marked with pain. Give each reason in one short sentence.")
    appendLine()
    appendLine("Explain briefly, then end with one block in exactly this format so my app can read it:")
    append("""{"summary": "...", "plan": [{"exercise": "Leg press", "weight_kg": 40, "sets": 3, "rep_min": 8, "rep_max": 12, "reason": "..."}]}""")
}

private fun <T> List<T>.ifNotEmpty(block: List<T>.() -> Unit) { if (isNotEmpty()) block() }

/** Finds the plan inside a pasted reply, whatever text surrounds it. Null when there is none. */
fun readPlan(text: String): PlanReply? {
    // Try each opening brace, last first: the plan comes at the end, and a copied request contains only the example.
    val clean = text.replace('“', '"').replace('”', '"').replace('\u00a0', ' ')
    val end = clean.lastIndexOf('}')
    var start = clean.indexOf('{')
    while (start in 0 until end) {
        try {
            val json = JSONObject(clean.substring(start, end + 1))
            val items = json.optJSONArray("plan")
            if (items != null) {
                return PlanReply(json.optString("summary"), List(items.length()) { items.optJSONObject(it) }.filterNotNull().map { item ->
                    PlanLine(
                        item.optString("exercise"), item.optDouble("weight_kg").takeUnless(Double::isNaN), item.optInt("sets"),
                        item.optInt("rep_min"), item.optInt("rep_max"), item.optString("reason"),
                    )
                }).takeIf { it.lines.isNotEmpty() && !it.lines.all { line -> line.reason == "..." } }
            }
        } catch (_: JSONException) { }
        start = clean.indexOf('{', start + 1)
    }
    return null
}
