package com.personal.tracker.data

import androidx.sqlite.db.SupportSQLiteDatabase
import com.personal.tracker.Edition
import com.personal.tracker.data.WeightMeaning.PER_SIDE
import com.personal.tracker.data.WeightMeaning.STACK
import com.personal.tracker.data.WeightMeaning.TOTAL
import java.time.LocalDate
import java.time.ZoneId

/** One session from before the app. Weights are in kg; null means body weight only. */
class PastEntry(val exercise: String, val meaning: WeightMeaning, val note: String, vararg val sets: Pair<Double?, Int>)
class PastSession(val date: String, val day: String, val note: String, vararg val entries: PastEntry)

/** The exercises and the split everyone starts with. The log of earlier sessions comes from [Edition]. */
object StartingData {
    private class Ex(val name: String, val meaning: WeightMeaning, val step: Double)

    // Defaults, which the user can change for their own gym.
    private val catalogue = listOf(
        Ex("Incline bench press", TOTAL, 5.0),
        Ex("Shoulder press machine", STACK, 5.0),
        Ex("Seated chest press machine", PER_SIDE, 2.5),
        Ex("Cable fly", PER_SIDE, 5.0),
        Ex("Dumbbell lateral raise", PER_SIDE, 2.5),
        Ex("Triceps pushdown", STACK, 5.0),
        Ex("Deadlift", TOTAL, 5.0),
        Ex("Lat pulldown machine", STACK, 5.0),
        Ex("Seated cable row", STACK, 5.0),
        Ex("Face pull", STACK, 5.0),
        Ex("Dumbbell curl", PER_SIDE, 2.5),
        Ex("Hammer curl", STACK, 5.0),
        Ex("Smith machine squat", PER_SIDE, 5.0),
        Ex("Leg press", PER_SIDE, 5.0),
        Ex("Seated hamstring curl", STACK, 5.0),
        Ex("Quad extension", STACK, 5.0),
        Ex("Calf raise on leg press", PER_SIDE, 5.0),
        Ex("Cable crunch", STACK, 5.0),
        Ex("Smith machine deadlift", TOTAL, 5.0),
        Ex("Dumbbell Romanian deadlift", PER_SIDE, 2.5),
        Ex("Lateral raise machine", STACK, 5.0),
        Ex("Cable pulldown", STACK, 5.0),
    )

    private val split = listOf(
        "Push" to listOf(
            "Incline bench press" to 3, "Shoulder press machine" to 3, "Seated chest press machine" to 3,
            "Cable fly" to 2, "Dumbbell lateral raise" to 3, "Triceps pushdown" to 3,
        ),
        "Pull" to listOf(
            "Deadlift" to 3, "Lat pulldown machine" to 3, "Seated cable row" to 3,
            "Face pull" to 2, "Dumbbell curl" to 3, "Hammer curl" to 2,
        ),
        "Legs" to listOf(
            "Smith machine squat" to 3, "Leg press" to 3, "Seated hamstring curl" to 3,
            "Quad extension" to 2, "Calf raise on leg press" to 3, "Cable crunch" to 3,
        ),
    )
    private val longRest = setOf("Incline bench press", "Deadlift", "Smith machine deadlift", "Smith machine squat", "Leg press")

    /** Three exercises have been renamed. New name to old; their ids, and so their pictures, keep the old one. */
    private val renamed = mapOf("Smith machine squat" to "Squat machine", "Seated hamstring curl" to "Hamstring curl", "Cable crunch" to "Ab crunches")

    /** Brings data from before version 8 up to those names. A name the user chose stays. */
    fun rename(sql: SupportSQLiteDatabase) = renamed.forEach { (new, old) ->
        sql.execSQL("UPDATE exercise SET name = ? WHERE id = ? AND name = ? AND NOT EXISTS (SELECT 1 FROM exercise WHERE name = ? COLLATE NOCASE)", arrayOf(new, exerciseId(new), old, new))
    }

    private fun slug(name: String) = name.lowercase().replace(' ', '-')
    fun exerciseId(name: String) = "start-ex-${slug(renamed[name] ?: name)}"
    fun dayId(name: String) = "start-day-${slug(name)}"

    fun defaultTarget(name: String, sets: Int = 3) =
        if (name == "Deadlift") Target(sets, 5, 8, 150) else Target(sets, 8, 12, if (name in longRest) 150 else 90)

    /** Fixed ids plus insert-or-ignore: running this again adds nothing and never undoes the user's edits. */
    suspend fun load(dao: TrackerDao, now: Long, zone: ZoneId) {
        val stamps = Stamps(now, now)
        dao.addExercises(catalogue.map { Exercise(exerciseId(it.name), it.name, it.meaning, it.step, stamps) })
        dao.addDays(split.mapIndexed { i, (day, _) -> SplitDay(dayId(day), day, i, stamps) })
        dao.addSplitExercises(
            split.flatMap { (day, items) ->
                items.mapIndexed { i, (name, sets) ->
                    SplitExercise("start-split-${slug(day)}-${slug(name)}", dayId(day), exerciseId(name), i, defaultTarget(name, sets), stamps)
                }
            },
        )
        for (session in Edition.log) {
            val workoutId = "start-w-${session.date}"
            // These sessions have no clock times, so noon stands in.
            val at = LocalDate.parse(session.date).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
            dao.addWorkouts(listOf(Workout(workoutId, dayId(session.day), session.date, at, at, session.note, stamps)))
            session.entries.forEachIndexed { i, entry ->
                val id = "$workoutId-$i"
                dao.addWorkoutExercises(
                    listOf(WorkoutExercise(id, workoutId, exerciseId(entry.exercise), i, entry.meaning, defaultTarget(entry.exercise), entry.note, false, stamps)),
                )
                dao.addSets(entry.sets.mapIndexed { n, (kg, reps) -> SetEntry("$id-$n", id, n, kg, reps, SetType.WORKING, null, stamps) })
            }
        }
    }
}
