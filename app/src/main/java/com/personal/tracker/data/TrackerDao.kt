package com.personal.tracker.data

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class SplitExerciseRow(@Embedded val item: SplitExercise, val name: String, val weightMeaning: WeightMeaning, val weightStepKg: Double, val barKg: Double) {
    val weight get() = WeightInfo(weightMeaning, weightStepKg, barKg)
}

data class WorkoutExerciseRow(@Embedded val item: WorkoutExercise, val name: String, val weightStepKg: Double, val barKg: Double, val settings: String = "") {
    val weight get() = WeightInfo(item.weightMeaning, weightStepKg, barKg)
}

data class PlanRow(@Embedded val item: PlanItem, val name: String)

/** A plan line waits until sets are logged with it, so a discarded workout or swapped exercise gives it back. */
private const val WAITING =
    "p.deletedAt IS NULL AND (p.usedIn IS NULL OR NOT EXISTS (SELECT 1 FROM set_entry s JOIN workout_exercise w ON w.id = s.workoutExerciseId " +
        "JOIN workout o ON o.id = w.workoutId WHERE w.id = p.usedIn AND s.deletedAt IS NULL AND w.deletedAt IS NULL AND o.deletedAt IS NULL))"

data class VolumeRow(val meaning: WeightMeaning, val volumeKg: Double)

@Dao
interface TrackerDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun addExercises(items: List<Exercise>)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun addDays(items: List<SplitDay>)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun addSplitExercises(items: List<SplitExercise>)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun addWorkouts(items: List<Workout>)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun addWorkoutExercises(items: List<WorkoutExercise>)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun addSets(items: List<SetEntry>)

    @Update suspend fun update(item: Exercise)
    @Update suspend fun update(item: SplitDay)
    @Update suspend fun update(item: SplitExercise)
    @Update suspend fun update(item: Workout)
    @Update suspend fun update(item: WorkoutExercise)
    @Update suspend fun update(item: SetEntry)

    @Query("SELECT * FROM exercise WHERE deletedAt IS NULL ORDER BY name COLLATE NOCASE")
    fun exercises(): Flow<List<Exercise>>

    @Query("SELECT * FROM exercise WHERE id = :id") suspend fun exercise(id: String): Exercise?

    @Query("SELECT * FROM exercise WHERE deletedAt IS NULL AND name = :name COLLATE NOCASE LIMIT 1")
    suspend fun exerciseNamed(name: String): Exercise?

    @Query("SELECT * FROM split_day WHERE deletedAt IS NULL ORDER BY position")
    fun days(): Flow<List<SplitDay>>

    /** Includes deleted days, so past workouts keep their names. */
    @Query("SELECT * FROM split_day") fun allDays(): Flow<List<SplitDay>>

    @Query("SELECT * FROM split_day WHERE id = :id") suspend fun day(id: String): SplitDay?

    @Query("SELECT * FROM split_exercise WHERE id = :id") suspend fun splitExercise(id: String): SplitExercise?

    @Query(
        "SELECT s.*, e.name, e.weightMeaning, e.weightStepKg, e.barKg FROM split_exercise s JOIN exercise e ON e.id = s.exerciseId " +
            "WHERE s.deletedAt IS NULL ORDER BY s.position",
    )
    fun splitExercises(): Flow<List<SplitExerciseRow>>

    @Query("SELECT * FROM workout WHERE deletedAt IS NULL ORDER BY startedAt DESC, id DESC")
    fun workouts(): Flow<List<Workout>>

    @Query("SELECT * FROM workout WHERE id = :id") suspend fun workout(id: String): Workout?

    @Query("SELECT * FROM workout WHERE deletedAt IS NULL AND finishedAt IS NULL ORDER BY startedAt DESC LIMIT 1")
    fun openWorkout(): Flow<Workout?>

    @Query(
        "SELECT w.*, e.name, e.weightStepKg, e.barKg, e.settings FROM workout_exercise w JOIN exercise e ON e.id = w.exerciseId " +
            "WHERE w.workoutId = :workoutId AND w.deletedAt IS NULL ORDER BY w.position",
    )
    fun workoutExercises(workoutId: String): Flow<List<WorkoutExerciseRow>>

    @Query("SELECT * FROM workout_exercise WHERE id = :id") suspend fun workoutExercise(id: String): WorkoutExercise?

    @Query(
        "SELECT s.* FROM set_entry s JOIN workout_exercise w ON w.id = s.workoutExerciseId " +
            "WHERE w.workoutId = :workoutId AND w.deletedAt IS NULL AND s.deletedAt IS NULL ORDER BY s.position",
    )
    fun sets(workoutId: String): Flow<List<SetEntry>>

    @Query("SELECT * FROM set_entry WHERE id = :id") suspend fun set(id: String): SetEntry?

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM set_entry WHERE workoutExerciseId = :workoutExerciseId")
    suspend fun nextSetPosition(workoutExerciseId: String): Int

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM workout_exercise WHERE workoutId = :workoutId")
    suspend fun nextExercisePosition(workoutId: String): Int

    @Query(
        "SELECT w.*, e.name, e.weightStepKg, e.barKg, e.settings FROM workout_exercise w JOIN exercise e ON e.id = w.exerciseId " +
            "WHERE w.deletedAt IS NULL ORDER BY w.position",
    )
    fun allWorkoutExercises(): Flow<List<WorkoutExerciseRow>>

    @Query("SELECT * FROM set_entry WHERE deletedAt IS NULL ORDER BY position")
    fun allSets(): Flow<List<SetEntry>>

    /** Working sets from the latest earlier session of this exercise whose weight means the same thing. */
    @Query(
        """
        SELECT s.* FROM set_entry s WHERE s.deletedAt IS NULL AND s.type = 'WORKING' AND s.workoutExerciseId = (
            SELECT we.id FROM workout_exercise we JOIN workout w ON w.id = we.workoutId
            WHERE we.exerciseId = :exerciseId AND we.weightMeaning = :meaning AND w.id != :exceptWorkoutId
              AND we.deletedAt IS NULL AND w.deletedAt IS NULL
              AND EXISTS (SELECT 1 FROM set_entry x WHERE x.workoutExerciseId = we.id
                          AND x.deletedAt IS NULL AND x.type = 'WORKING')
            ORDER BY w.startedAt DESC, we.position DESC LIMIT 1)
        ORDER BY s.position
        """,
    )
    suspend fun lastWorkingSets(exerciseId: String, meaning: WeightMeaning, exceptWorkoutId: String): List<SetEntry>

    /** Every earlier working set of this exercise whose weight means the same thing, oldest first. */
    @Query(
        "SELECT s.* FROM set_entry s JOIN workout_exercise we ON we.id = s.workoutExerciseId JOIN workout w ON w.id = we.workoutId " +
            "WHERE we.exerciseId = :exerciseId AND we.weightMeaning = :meaning AND w.id != :exceptWorkoutId AND s.type = 'WORKING' " +
            "AND s.deletedAt IS NULL AND we.deletedAt IS NULL AND w.deletedAt IS NULL ORDER BY w.startedAt, we.position, s.position",
    )
    suspend fun earlierWorkingSets(exerciseId: String, meaning: WeightMeaning, exceptWorkoutId: String): List<SetEntry>

    @Query(
        """
        SELECT we.weightMeaning AS meaning,
               SUM(s.weightKg * s.reps * CASE we.weightMeaning WHEN 'PER_SIDE' THEN 2 ELSE 1 END) AS volumeKg
        FROM set_entry s JOIN workout_exercise we ON we.id = s.workoutExerciseId
        JOIN workout w ON w.id = we.workoutId
        WHERE we.exerciseId = :exerciseId AND s.type = 'WORKING' AND s.weightKg IS NOT NULL
          AND s.deletedAt IS NULL AND we.deletedAt IS NULL AND w.deletedAt IS NULL
        GROUP BY we.weightMeaning ORDER BY we.weightMeaning
        """,
    )
    suspend fun volumeByMeaning(exerciseId: String): List<VolumeRow>

    @Query("SELECT date FROM workout WHERE deletedAt IS NULL AND id != :exceptId AND startedAt <= :before ORDER BY startedAt DESC LIMIT 1")
    suspend fun previousWorkoutDate(before: Long, exceptId: String): String?

    @Insert suspend fun add(items: List<PlanItem>)
    @Update suspend fun update(item: PlanItem)

    @Query("SELECT p.*, e.name FROM plan_item p JOIN exercise e ON e.id = p.exerciseId WHERE $WAITING ORDER BY p.rowid")
    fun waitingPlan(): Flow<List<PlanRow>>

    @Query("SELECT * FROM plan_item WHERE usedIn = :workoutExerciseId AND deletedAt IS NULL LIMIT 1")
    suspend fun planFor(workoutExerciseId: String): PlanItem?

    /** Whether pain was noted the last time this exercise was done. */
    @Query(
        "SELECT we.pain FROM workout_exercise we JOIN workout w ON w.id = we.workoutId WHERE we.exerciseId = :exerciseId AND w.id != :exceptWorkoutId " +
            "AND we.deletedAt IS NULL AND w.deletedAt IS NULL AND (we.pain OR EXISTS (SELECT 1 FROM set_entry s WHERE s.workoutExerciseId = we.id AND s.deletedAt IS NULL)) " +
            "ORDER BY w.startedAt DESC LIMIT 1",
    )
    suspend fun painLastTime(exerciseId: String, exceptWorkoutId: String): Boolean?

    @Insert suspend fun add(item: Reading)
    @Update suspend fun update(item: Reading)
    @Query("SELECT * FROM reading WHERE id = :id") suspend fun reading(id: String): Reading?
    @Query("SELECT * FROM reading WHERE kind = :kind AND date = :date AND deletedAt IS NULL ORDER BY at DESC LIMIT 1") suspend fun reading(kind: ReadingKind, date: String): Reading?
    @Query("SELECT * FROM reading WHERE deletedAt IS NULL ORDER BY at DESC") fun readings(): Flow<List<Reading>>

    @Insert suspend fun add(item: FoodEntry)
    @Update suspend fun update(item: FoodEntry)
    @Query("SELECT * FROM food_entry WHERE id = :id") suspend fun food(id: String): FoodEntry?
    @Query("SELECT * FROM food_entry WHERE deletedAt IS NULL ORDER BY at DESC") fun food(): Flow<List<FoodEntry>>

    @Query("SELECT COUNT(*) FROM exercise") suspend fun exerciseCount(): Int
}
