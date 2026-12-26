package com.personal.tracker.domain

import com.personal.tracker.data.Target

private const val SET_SECONDS = 40
private const val CHANGEOVER_SECONDS = 90

/** Rough length of a session, to the nearest five minutes: the sets, the rests and getting to the next machine. */
fun minutes(targets: List<Target>): Int {
    val seconds = targets.sumOf { it.sets * (SET_SECONDS + it.restSeconds) + CHANGEOVER_SECONDS }
    return (seconds / 300.0).let(Math::round).toInt() * 5
}

/**
 * The session when time is short: how many sets to do of each exercise, 0 to leave it out.
 * Keeps the first exercise for each main muscle, in the day's own order and at most four, with the big first lift whole and two sets of the rest.
 * Based on the review "No Time to Lift?" (Iversen 2021, PMC8449772): put lifts that train a lot of muscle first, and a few hard sets
 * a week for each muscle still build it. [mainMuscles] is empty for an exercise whose muscles aren't known, which counts as a new one.
 */
fun shortSession(plan: List<Pair<Int, List<String>>>): List<Int> {
    val covered = mutableSetOf<String>()
    var kept = 0
    return plan.map { (sets, mainMuscles) ->
        if (kept == 4 || mainMuscles.isNotEmpty() && covered.containsAll(mainMuscles)) return@map 0
        covered += mainMuscles
        minOf(sets, if (kept++ == 0) 3 else 2)
    }
}
