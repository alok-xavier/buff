package com.personal.tracker.domain

private val PLATES = listOf(20.0, 15.0, 10.0, 5.0, 2.5)

/** Which plates make this weight, heaviest first. Null when ordinary plates can't make it. */
fun plates(kg: Double): List<Double>? {
    if (kg <= 0) return null
    var left = kg
    val used = PLATES.flatMap { plate -> List((left / plate).toInt()) { plate }.also { left -= it.sum() } }
    return used.takeIf { left == 0.0 }
}

/**
 * Lighter sets that lead up to [workingKg]. Only the exercise itself is used to warm up (Iversen 2021, "No Time to Lift?", PMC8449772).
 * How many and how heavy is gym convention, not science: two for a big lift on fresh muscles, one when only one of those is true, otherwise none.
 * [lowestKg] is what can't be taken off, such as the bar.
 */
fun warmUps(workingKg: Double?, stepKg: Double, big: Boolean, fresh: Boolean, lowestKg: Double = 0.0): List<SetDraft> {
    if (workingKg == null || stepKg <= 0) return emptyList()
    val ramp = when {
        big && fresh -> listOf(.5 to 8, .75 to 4)
        big || fresh -> listOf(.6 to 6)
        else -> emptyList()
    }
    return ramp.map { (part, reps) -> SetDraft(maxOf(lowestKg, Math.floor(workingKg * part / stepKg) * stepKg), reps) }
        .filter { it.weightKg!! > 0 && it.weightKg < workingKg }.distinctBy { it.weightKg }
}
