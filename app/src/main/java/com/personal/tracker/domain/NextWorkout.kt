package com.personal.tracker.domain

import com.personal.tracker.data.WeightMeaning
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.floor

const val LONG_GAP_DAYS = 14L
private const val AFTER_GAP_FACTOR = 0.9

data class SetDraft(val weightKg: Double?, val reps: Int)

/** The split day after the last one trained. Only the order matters, never the calendar. */
fun <T> nextDay(days: List<T>, lastTrained: T?): T? =
    if (days.isEmpty()) null else days[(days.indexOf(lastTrained) + 1) % days.size]

fun isAfterLongGap(previous: LocalDate?, today: LocalDate): Boolean =
    previous != null && ChronoUnit.DAYS.between(previous, today) >= LONG_GAP_DAYS

/** About 10% lighter, rounded down to a whole number of weight steps but never below one step. */
fun lighter(weightKg: Double, stepKg: Double): Double =
    minOf(weightKg, maxOf(stepKg, floor(weightKg * AFTER_GAP_FACTOR / stepKg) * stepKg))

/**
 * What to pre-fill for the next working set.
 * Follows last session set by set, unless today's weight already moved away from it.
 * An exercise done for the first time starts at [firstKg], such as the empty bar.
 */
fun nextDraft(
    lastSession: List<SetDraft>,
    today: List<SetDraft>,
    meaning: WeightMeaning,
    stepKg: Double,
    repMin: Int,
    afterLongGap: Boolean,
    firstKg: Double = stepKg,
): SetDraft {
    val plan = lastSession.map {
        if (afterLongGap && it.weightKg != null) it.copy(weightKg = lighter(it.weightKg, stepKg)) else it
    }
    fun planned(index: Int) = plan.getOrNull(index) ?: plan.lastOrNull()
    val previous = today.lastOrNull()
    val expected = planned(today.lastIndex.coerceAtLeast(0))
    return when {
        previous != null && (expected == null || previous.weightKg != expected.weightKg) -> previous
        else -> planned(today.size)
    } ?: SetDraft(if (meaning == WeightMeaning.BODYWEIGHT) null else firstKg, repMin)
}
