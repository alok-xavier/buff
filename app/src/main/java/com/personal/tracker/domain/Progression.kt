package com.personal.tracker.domain

import com.personal.tracker.Edition
import com.personal.tracker.data.Target
import kotlin.math.abs

/** [draft] is null when there is nothing to change on screen. */
data class Hint(val text: String, val draft: SetDraft?)

/** Built-in coach: add reps up to the top of the range, then one weight step. [spare] means the sets stopped well short, so the step comes early. Used when there is no plan. */
fun progress(last: List<SetDraft>, target: Target, stepKg: Double, painLastTime: Boolean, afterLongGap: Boolean, spare: Boolean = false, stuck: Boolean = false): Hint? {
    if (last.isEmpty()) return Hint("First time here. Start light and add weight until the last two reps are hard.", null)
    if (afterLongGap) return null
    if (painLastTime) return Hint("Pain was noted last time, so don't go heavier.", null)
    val top = last.maxOf { it.weightKg ?: 0.0 }
    val atTop = last.filter { (it.weightKg ?: 0.0) == top }
    val full = atTop.size >= target.sets && atTop.all { it.reps >= target.repMax }
    if (!full && spare && last[0].weightKg != null) return Hint("You had $SPARE or more reps left last time. Go one step heavier.", SetDraft(top + stepKg, target.repMin))
    if (!full && stuck && last[0].weightKg != null && top > stepKg) return Hint("$STUCK_AFTER sessions at this weight without a better set. Go one step lighter for clean, full reps, then build back up.", SetDraft(top - stepKg, target.repMax))
    if (!full) return Hint("Aim for one more rep than last time.", null)
    if (last[0].weightKg == null) return Hint("Every set reached ${target.repMax} reps. Try a slower lowering.", null)
    return Hint("Every set reached ${target.repMax} reps. Go one step heavier.", SetDraft(top + stepKg, target.repMin))
}

private const val SPARE = 3

/** From each set's reps and reps left. The last set is the hardest, so its answer counts; the others only when they were answered. */
fun hasSpareReps(sets: List<Pair<Int, Int?>>, repMin: Int): Boolean =
    (sets.lastOrNull()?.second ?: 0) >= SPARE && sets.all { (reps, left) -> reps >= repMin && (left == null || left >= SPARE) }

private const val STUCK_AFTER = 4

/**
 * True when the last few of [sessions], oldest first, all used the same top weight and none beat the first of them.
 * Going lighter changes the weight, so the advice isn't repeated while building back up.
 */
fun isStuck(sessions: List<List<SetDraft>>): Boolean {
    val recent = sessions.filter { it.isNotEmpty() }.takeLast(STUCK_AFTER)
    if (recent.size < STUCK_AFTER || recent.map { sets -> sets.maxOf { it.weightKg ?: 0.0 } }.distinct().size > 1) return false
    val best = recent.map { it.maxOf(::strength) }
    return best.drop(1).all { it <= best[0] }
}

data class KnownExercise(val id: String, val name: String, val stepKg: Double, val hasWeight: Boolean, val lastTopKg: Double?, val pain: Boolean)

/** What a coach asked for, before any check. */
data class PlanLine(val exercise: String, val weightKg: Double?, val sets: Int, val repMin: Int, val repMax: Int, val reason: String)

/** After the checks. [warning] items need the user's own tick; [blocked] ones can not be accepted. */
data class CheckedLine(val line: PlanLine, val known: KnownExercise?, val warning: String? = null, val blocked: String? = null)

/** The limits every plan must pass, whoever wrote it. */
fun checkPlan(lines: List<PlanLine>, exercises: List<KnownExercise>): List<CheckedLine> {
    val seen = mutableSetOf<String>()
    return lines.map { line ->
        val known = exercises.find { it.name.equals(line.exercise.trim(), ignoreCase = true) }
        fun no(why: String) = CheckedLine(line, known, blocked = why)
        when {
            Edition.offLimits?.containsMatchIn(line.exercise) == true -> no(Edition.OFF_LIMITS)
            known == null -> no("Not one of your exercises, so it's only an idea.")
            !seen.add(known.id) -> no("Listed twice. Only the first is used.")
            line.sets !in 1..10 || line.repMin !in 1..50 || line.repMax !in line.repMin..50 -> no("The sets or reps don't make sense.")
            !known.hasWeight -> CheckedLine(line.copy(weightKg = null), known)
            line.weightKg == null || line.weightKg <= 0 || line.weightKg > 500 -> no("No usable weight given.")
            else -> {
                val fits = fit(line.weightKg, known)
                val last = known.lastTopKg
                when {
                    known.pain && last != null && fits > last -> CheckedLine(line.copy(weightKg = last), known, "Pain was noted last time, so the weight stays the same.")
                    last != null && fits > last + known.stepKg + 0.001 -> CheckedLine(line.copy(weightKg = fits), known, "More than one step heavier than last time.")
                    last == null -> CheckedLine(line.copy(weightKg = fits), known, "You haven't logged this yet, so the weight is a guess.")
                    abs(fits - line.weightKg) > 0.001 -> CheckedLine(line.copy(weightKg = fits), known, "Rounded down to a weight the machine has.")
                    else -> CheckedLine(line, known)
                }
            }
        }
    }
}

/** Weights reachable from the last one in whole steps, rounded down. */
private fun fit(weight: Double, known: KnownExercise): Double {
    val base = known.lastTopKg ?: 0.0
    val fitted = base + kotlin.math.floor((weight - base) / known.stepKg + 0.0001) * known.stepKg
    return if (fitted > 0) fitted else minOf(weight, known.stepKg)
}
