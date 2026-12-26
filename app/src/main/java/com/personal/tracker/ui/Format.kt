package com.personal.tracker.ui

import com.personal.tracker.data.WeightMeaning
import com.personal.tracker.domain.SetDraft
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

fun kg(value: Double): String = if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()

fun WeightMeaning.unit() = when (this) {
    WeightMeaning.TOTAL -> "kg"
    WeightMeaning.PER_SIDE -> "kg per side"
    WeightMeaning.STACK -> "kg stack"
    WeightMeaning.BODYWEIGHT -> "bodyweight"
}

fun WeightMeaning.label() = when (this) {
    WeightMeaning.TOTAL -> "Total"
    WeightMeaning.PER_SIDE -> "Per side"
    WeightMeaning.STACK -> "Machine stack"
    WeightMeaning.BODYWEIGHT -> "Bodyweight"
}

fun SetDraft.text(meaning: WeightMeaning) =
    if (weightKg == null) "$reps reps" else "${kg(weightKg)} ${meaning.unit()} × $reps"

/** Short summary such as "40 × 10, 10; 45 × 8". */
fun summary(sets: List<SetDraft>): String {
    val groups = mutableListOf<Pair<Double?, MutableList<Int>>>()
    for (set in sets) {
        if (groups.isEmpty() || groups.last().first != set.weightKg) groups += set.weightKg to mutableListOf()
        groups.last().second += set.reps
    }
    return groups.joinToString("; ") { (weight, reps) ->
        if (weight == null) "${reps.joinToString()} reps" else "${kg(weight)} × ${reps.joinToString()}"
    }
}

fun niceDate(iso: String): String =
    LocalDate.parse(iso).format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH))

/** "today", "yesterday" or "on Fri 25 Dec", to follow a verb. */
fun whenWas(iso: String, today: LocalDate = LocalDate.now()): String = when (LocalDate.parse(iso)) {
    today -> "today"
    today.minusDays(1) -> "yesterday"
    else -> "on ${niceDate(iso)}"
}

fun parseWeight(text: String): Double? =
    text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it in 0.0..1000.0 }

fun parseReps(text: String): Int? = text.trim().toIntOrNull()?.takeIf { it in 1..200 }

fun com.personal.tracker.data.Slot.label() = if (this == com.personal.tracker.data.Slot.WAKE) "After waking" else "Before sleep"

fun com.personal.tracker.data.SkinStatus.label() = when (this) {
    com.personal.tracker.data.SkinStatus.DONE -> "Done"
    com.personal.tracker.data.SkinStatus.PARTLY -> "Partly done"
    com.personal.tracker.data.SkinStatus.SKIPPED -> "Skipped"
}
