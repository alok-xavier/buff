package com.personal.tracker.domain

import com.personal.tracker.data.WeightMeaning

/** One exercise in one session. */
data class SessionSets(val date: String, val meaning: WeightMeaning, val sets: List<SetDraft>)

/** All sessions of an exercise that were logged with the same weight meaning, newest first. */
data class ExerciseRecord(val meaning: WeightMeaning, val best: SetDraft, val sessions: List<SessionSets>)

/** Heaviest set, with reps breaking ties. Bodyweight sets have no weight, so most reps wins. */
fun bestSet(sets: List<SetDraft>): SetDraft? =
    sets.maxWithOrNull(compareBy<SetDraft>({ it.weightKg ?: 0.0 }, { it.reps }))

/** Splits by weight meaning first: 20 kg per side is never ranked against a 40 kg stack. */
fun records(newestFirst: List<SessionSets>): List<ExerciseRecord> =
    newestFirst.filter { it.sets.isNotEmpty() }.groupBy { it.meaning }
        .map { (meaning, sessions) -> ExerciseRecord(meaning, bestSet(sessions.flatMap { it.sets })!!, sessions) }
