package com.personal.tracker.domain

import com.personal.tracker.data.PastExercise
import com.personal.tracker.data.PastWorkout

/** The exercises in [past] whose strongest set beat every earlier session, with that set. Weights are only compared when they mean the same. */
fun bestsIn(past: PastWorkout, history: List<PastWorkout>): List<Pair<PastExercise, SetDraft>> = past.exercises.mapNotNull { exercise ->
    val best = exercise.workingSets.maxByOrNull(::strength) ?: return@mapNotNull null
    val earlier = history.filter { it.workout.startedAt < past.workout.startedAt }.flatMap { it.exercises }
        .filter { it.row.item.exerciseId == exercise.row.item.exerciseId && it.row.item.weightMeaning == exercise.row.item.weightMeaning }.flatMap { it.workingSets }
    if (isNewBest(best, earlier)) exercise to best else null
}
