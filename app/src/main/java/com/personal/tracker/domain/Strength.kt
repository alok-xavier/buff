package com.personal.tracker.domain

import com.personal.tracker.data.WeightMeaning
import java.time.LocalDate

/**
 * One number to compare sets of different weights and reps: about what you could lift once (Epley: weight × (1 + reps / 30)).
 * It is an estimate, good for following one exercise over time and not for picking a weight to try. Bodyweight sets use reps.
 */
fun strength(set: SetDraft): Double = when {
    set.weightKg == null -> set.reps.toDouble()
    set.reps <= 1 -> set.weightKg
    else -> set.weightKg * (1 + set.reps / 30.0)
}

data class StrengthPoint(val date: LocalDate, val value: Double, val set: SetDraft)

/** The strongest set of each day, oldest first. */
fun strengthPoints(sessions: List<SessionSets>): List<StrengthPoint> =
    sessions.filter { it.sets.isNotEmpty() }.groupBy { it.date }.map { (date, all) ->
        val best = all.flatMap { it.sets }.maxBy(::strength)
        StrengthPoint(LocalDate.parse(date), strength(best), best)
    }.sortedBy { it.date }

private const val WINDOW_WEEKS = 12L

/** Change from the first to the latest session of the last twelve weeks, or null with fewer than two of them. */
data class StrengthChange(val by: Double, val since: LocalDate)

fun strengthChange(points: List<StrengthPoint>): StrengthChange? {
    val last = points.lastOrNull() ?: return null
    val first = points.first { it.date >= last.date.minusWeeks(WINDOW_WEEKS) }
    return if (first == last) null else StrengthChange(last.value - first.value, first.date)
}

/** True when [set] beats everything logged before. The first ever session has nothing to beat. */
fun isNewBest(set: SetDraft, before: List<SetDraft>): Boolean = before.isNotEmpty() && strength(set) > before.maxOf(::strength) + 0.001
