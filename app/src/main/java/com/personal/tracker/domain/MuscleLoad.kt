package com.personal.tracker.domain

import java.time.LocalDate

/** A common weekly aim for building muscle. The map is at full brightness here; more sets don't make it brighter. */
const val FULL_SETS = 10.0
const val LOAD_DAYS = 7L

data class Trained(val date: LocalDate, val exercise: String, val sets: Int, val primary: List<String>, val secondary: List<String>)

/** [from] lists exercises with the sets each gave this muscle, most first. */
data class MuscleLoad(val muscle: String, val sets: Double, val from: List<Pair<String, Double>>, val lastTrained: LocalDate?)

/** Working sets per muscle over the last seven days, today included. A muscle that only helps gets half a set. Least trained first. */
fun muscleLoad(muscles: List<String>, trained: List<Trained>, today: LocalDate): List<MuscleLoad> = muscles.map { muscle ->
    val mine = trained.filter { it.sets > 0 && (muscle in it.primary || muscle in it.secondary) }
    fun share(t: Trained) = if (muscle in t.primary) t.sets.toDouble() else t.sets / 2.0
    val from = mine.filter { it.date > today.minusDays(LOAD_DAYS) && it.date <= today }
        .groupBy { it.exercise }.map { (name, all) -> name to all.sumOf(::share) }.sortedByDescending { it.second }
    // Helping sets don't count as "trained" here, or a muscle that is never the target would look looked after.
    MuscleLoad(muscle, from.sumOf { it.second }, from, mine.filter { muscle in it.primary }.maxOfOrNull { it.date })
}.sortedBy { it.sets }
