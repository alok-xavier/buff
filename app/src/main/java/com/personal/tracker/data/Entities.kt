package com.personal.tracker.data

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** What the logged number stands for. Values with different meanings are never compared or added up. */
enum class WeightMeaning { TOTAL, PER_SIDE, STACK, BODYWEIGHT }

enum class SetType { WARM_UP, WORKING }

/** Times are epoch milliseconds. Deleting only sets [deletedAt], so a later sync can tell "deleted" from "never had". */
data class Stamps(val createdAt: Long, val updatedAt: Long, val deletedAt: Long? = null)

/**
 * What an exercise the user added trains: body map names, joined with commas.
 * Empty for the starting exercises, whose muscles come with their guide.
 */
data class Trains(
    @ColumnInfo(defaultValue = "") val mainMuscles: String = "",
    @ColumnInfo(defaultValue = "") val helperMuscles: String = "",
) {
    constructor(main: Collection<String>, helpers: Collection<String>) : this(main.joinToString(","), helpers.joinToString(","))

    val main get() = mainMuscles.split(',').filter(String::isNotEmpty)
    val helpers get() = helperMuscles.split(',').filter(String::isNotEmpty)
}

@Entity(tableName = "exercise")
data class Exercise(
    @PrimaryKey val id: String,
    val name: String,
    val weightMeaning: WeightMeaning,
    val weightStepKg: Double,
    @Embedded val stamps: Stamps,
    @Embedded val trains: Trains = Trains(),
    /** The empty bar, for exercises logged as a total. 0 when there is none. */
    @ColumnInfo(defaultValue = "20") val barKg: Double = 20.0,
    /** How the user sets up this machine, such as "seat 4". Theirs, so it stays from one workout to the next. */
    @ColumnInfo(defaultValue = "") val settings: String = "",
) {
    val weight get() = WeightInfo(weightMeaning, weightStepKg, barKg)
}

/** How an exercise's weight is counted, everywhere it's used. */
data class WeightInfo(val meaning: WeightMeaning = WeightMeaning.STACK, val stepKg: Double = 5.0, val barKg: Double = 20.0)

@Entity(tableName = "split_day")
data class SplitDay(
    @PrimaryKey val id: String,
    val name: String,
    val position: Int,
    @Embedded val stamps: Stamps,
)

@Entity(
    tableName = "split_exercise",
    foreignKeys = [
        ForeignKey(entity = SplitDay::class, parentColumns = ["id"], childColumns = ["dayId"]),
        ForeignKey(entity = Exercise::class, parentColumns = ["id"], childColumns = ["exerciseId"]),
    ],
    indices = [Index("dayId"), Index("exerciseId")],
)
data class SplitExercise(
    @PrimaryKey val id: String,
    val dayId: String,
    val exerciseId: String,
    val position: Int,
    @Embedded val target: Target,
    @Embedded val stamps: Stamps,
)

data class Target(val sets: Int, val repMin: Int, val repMax: Int, val restSeconds: Int)

/** [date] is the local day the workout started (yyyy-MM-dd) and never changes, even past midnight. */
@Entity(
    tableName = "workout",
    foreignKeys = [ForeignKey(entity = SplitDay::class, parentColumns = ["id"], childColumns = ["dayId"])],
    indices = [Index("dayId"), Index("date")],
)
data class Workout(
    @PrimaryKey val id: String,
    val dayId: String?,
    val date: String,
    val startedAt: Long,
    val finishedAt: Long?,
    val note: String,
    @Embedded val stamps: Stamps,
)

/**
 * One exercise within one workout. The target and [weightMeaning] are copied here,
 * so later edits to the split or exercise do not rewrite past logs.
 */
@Entity(
    tableName = "workout_exercise",
    foreignKeys = [
        ForeignKey(entity = Workout::class, parentColumns = ["id"], childColumns = ["workoutId"]),
        ForeignKey(entity = Exercise::class, parentColumns = ["id"], childColumns = ["exerciseId"]),
    ],
    indices = [Index("workoutId"), Index("exerciseId")],
)
data class WorkoutExercise(
    @PrimaryKey val id: String,
    val workoutId: String,
    val exerciseId: String,
    val position: Int,
    val weightMeaning: WeightMeaning,
    @Embedded val target: Target,
    val note: String,
    val pain: Boolean,
    @Embedded val stamps: Stamps,
)

@Entity(
    tableName = "set_entry",
    foreignKeys = [
        ForeignKey(entity = WorkoutExercise::class, parentColumns = ["id"], childColumns = ["workoutExerciseId"]),
    ],
    indices = [Index("workoutExerciseId")],
)
data class SetEntry(
    @PrimaryKey val id: String,
    val workoutExerciseId: String,
    val position: Int,
    val weightKg: Double?,
    val reps: Int,
    val type: SetType,
    val repsInReserve: Int?,
    @Embedded val stamps: Stamps,
)

/** One accepted line of a coach's plan. [usedIn] is the workout exercise it became, so plans can be compared with what was done. */
@Entity(
    tableName = "plan_item",
    foreignKeys = [ForeignKey(entity = Exercise::class, parentColumns = ["id"], childColumns = ["exerciseId"])],
    indices = [Index("exerciseId"), Index("usedIn")],
)
data class PlanItem(
    @PrimaryKey val id: String,
    val exerciseId: String,
    val weightMeaning: WeightMeaning,
    val weightKg: Double?,
    val sets: Int,
    val repMin: Int,
    val repMax: Int,
    val reason: String,
    val usedIn: String?,
    @Embedded val stamps: Stamps,
)

/** Weight in kilograms, fat in percent, the goal in grams. */
enum class ReadingKind { BODY_WEIGHT, BODY_FAT, PROTEIN_GOAL }

/** One number the user noted about their body. [date] is the local day it was noted, as in a workout. */
@Entity(tableName = "reading", indices = [Index("kind", "at")])
data class Reading(
    @PrimaryKey val id: String,
    val kind: ReadingKind,
    val value: Double,
    val at: Long,
    val date: String,
    @Embedded val stamps: Stamps,
)

/** Something eaten. [date] is the day it counts for, which ends with sleep and not at midnight. */
@Entity(tableName = "food_entry", indices = [Index("date")])
data class FoodEntry(
    @PrimaryKey val id: String,
    val name: String,
    val proteinG: Int,
    /** Null when it isn't known. */
    val kcal: Int?,
    val at: Long,
    val date: String,
    @Embedded val stamps: Stamps,
)
