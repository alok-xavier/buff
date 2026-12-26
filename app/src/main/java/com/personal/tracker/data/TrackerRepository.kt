package com.personal.tracker.data

import androidx.room.withTransaction
import com.personal.tracker.domain.CheckedLine
import com.personal.tracker.domain.Hint
import com.personal.tracker.domain.KnownExercise
import com.personal.tracker.domain.Meal
import com.personal.tracker.domain.SetDraft
import com.personal.tracker.domain.foodDay
import com.personal.tracker.domain.hasSpareReps
import com.personal.tracker.domain.isNewBest
import com.personal.tracker.domain.isStuck
import com.personal.tracker.domain.progress
import com.personal.tracker.domain.strength
import com.personal.tracker.domain.isAfterLongGap
import com.personal.tracker.domain.nextDay
import com.personal.tracker.domain.nextDraft
import java.time.Clock
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf

data class DayPlan(val day: SplitDay, val exercises: List<SplitExerciseRow>)

data class Home(val days: List<DayPlan>, val suggestedDayId: String?, val lastWorkout: Workout?, val afterLongGap: Boolean)

data class ExerciseInWorkout(
    val row: WorkoutExerciseRow,
    val sets: List<SetEntry>,
    val lastSession: List<SetDraft>,
    val draft: SetDraft,
    val hint: Hint? = null,
    /** Today's strongest set, when it beats every earlier session. */
    val newBest: SetDraft? = null,
) {
    val id get() = row.item.id
    val workingSets get() = sets.filter { it.type == SetType.WORKING }
    val isDone get() = workingSets.size >= row.item.target.sets
}

data class OpenWorkout(val workout: Workout, val dayName: String?, val afterLongGap: Boolean, val exercises: List<ExerciseInWorkout>)

data class PastExercise(val row: WorkoutExerciseRow, val sets: List<SetEntry>) {
    val workingSets get() = sets.filter { it.type == SetType.WORKING }.map { SetDraft(it.weightKg, it.reps) }
}

data class PastWorkout(val workout: Workout, val dayName: String?, val exercises: List<PastExercise>) {
    val setCount get() = exercises.sumOf { it.sets.size }
}

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class TrackerRepository(private val db: TrackerDatabase, private val clock: Clock = Clock.systemDefaultZone()) {
    private val dao = db.dao()

    private fun now() = clock.millis()
    private fun today() = LocalDate.now(clock)
    private fun newId() = UUID.randomUUID().toString()
    private fun stamps() = now().let { Stamps(it, it) }
    private fun Stamps.touched() = copy(updatedAt = now())
    private fun Stamps.deleted() = now().let { copy(updatedAt = it, deletedAt = it) }

    val exercises: Flow<List<Exercise>> = dao.exercises()

    val home: Flow<Home> = combine(dao.days(), dao.splitExercises(), dao.workouts()) { days, items, workouts ->
        val done = workouts.filter { it.finishedAt != null }
        val lastDay = days.find { day -> day.id == done.firstOrNull { w -> days.any { it.id == w.dayId } }?.dayId }
        Home(
            days = days.map { day -> DayPlan(day, items.filter { it.item.dayId == day.id }) },
            suggestedDayId = nextDay(days, lastDay)?.id,
            lastWorkout = done.firstOrNull(),
            afterLongGap = isAfterLongGap(done.firstOrNull()?.let { LocalDate.parse(it.date) }, today()),
        )
    }

    val openWorkout: Flow<OpenWorkout?> = dao.openWorkout().flatMapLatest { workout ->
        if (workout == null) return@flatMapLatest flowOf(null)
        combine(dao.workoutExercises(workout.id), dao.sets(workout.id), dao.allDays(), dao.waitingPlan()) { rows, sets, days, _ ->
            val previous = dao.previousWorkoutDate(workout.startedAt, workout.id)?.let(LocalDate::parse)
            val gap = isAfterLongGap(previous, LocalDate.parse(workout.date))
            OpenWorkout(workout, days.find { it.id == workout.dayId }?.name, gap, rows.map { row ->
                val item = row.item
                val mine = sets.filter { it.workoutExerciseId == item.id }
                val before = dao.lastWorkingSets(item.exerciseId, item.weightMeaning, workout.id)
                val last = before.map { SetDraft(it.weightKg, it.reps) }
                val spare = hasSpareReps(before.map { it.reps to it.repsInReserve }, item.target.repMin)
                val logged = mine.filter { it.type == SetType.WORKING }.map { SetDraft(it.weightKg, it.reps) }
                val plan = dao.planFor(item.id)?.takeIf { it.weightMeaning == item.weightMeaning }
                val follow = if (plan == null) last else List(plan.sets) { SetDraft(plan.weightKg, plan.repMin) }
                val earlier = dao.earlierWorkingSets(item.exerciseId, item.weightMeaning, workout.id)
                val stuck = isStuck(earlier.groupBy { it.workoutExerciseId }.values.map { sets -> sets.map { SetDraft(it.weightKg, it.reps) } })
                val hint = if (plan != null) Hint("Plan: " + plan.reason.ifEmpty { "follow today's target." }, null)
                else progress(last, item.target, row.weightStepKg, dao.painLastTime(item.exerciseId, workout.id) == true, gap, spare, stuck)
                ExerciseInWorkout(row, mine, last, nextDraft(follow, logged, item.weightMeaning, row.weightStepKg, item.target.repMin, gap, if (item.weightMeaning == WeightMeaning.TOTAL && row.barKg > 0) row.barKg else row.weightStepKg), hint,
                    logged.maxByOrNull(::strength)?.takeIf { best -> isNewBest(best, earlier.map { SetDraft(it.weightKg, it.reps) }) })
            })
        }
    }

    /** Finished workouts, newest first. Planned exercises that were never done are left out. */
    val history: Flow<List<PastWorkout>> =
        combine(dao.workouts(), dao.allWorkoutExercises(), dao.allSets(), dao.allDays()) { workouts, rows, sets, days ->
            val setsByExercise = sets.groupBy { it.workoutExerciseId }
            val rowsByWorkout = rows.groupBy { it.item.workoutId }
            workouts.filter { it.finishedAt != null }.map { workout ->
                PastWorkout(
                    workout,
                    days.find { it.id == workout.dayId }?.name,
                    rowsByWorkout[workout.id].orEmpty().mapNotNull { row ->
                        setsByExercise[row.item.id]?.let { PastExercise(row, it) }
                    },
                )
            }
        }

    /** Body weight and body fat, newest first. */
    val readings: Flow<List<Reading>> = dao.readings()

    /** One number a day of each kind: a second one corrects the first. */
    suspend fun logReading(kind: ReadingKind, value: Double) = db.withTransaction {
        val same = dao.reading(kind, today().toString())
        if (same == null) dao.add(Reading(newId(), kind, value, now(), today().toString(), stamps())) else dao.update(same.copy(value = value, at = now(), stamps = same.stamps.touched()))
    }

    suspend fun deleteReading(id: String) = db.withTransaction { dao.reading(id)?.let { dao.update(it.copy(stamps = it.stamps.deleted())) } }

    /** Everything eaten, newest first. */
    val food: Flow<List<FoodEntry>> = dao.food()

    /** Adds [meal] to [day], or to the day it is now. */
    suspend fun logFood(meal: Meal, day: LocalDate? = null) = db.withTransaction {
        val eaten = dao.food().first()
        val current = foodDay(eaten, now(), clock.zone)
        val date = day ?: current
        // A meal added later takes a place in its own day, so it doesn't look like something eaten just now.
        val at = if (date >= current) now() else eaten.firstOrNull { it.date == date.toString() }?.let { it.at + 1 } ?: date.atTime(12, 0).atZone(clock.zone).toInstant().toEpochMilli()
        dao.add(FoodEntry(newId(), meal.name.trim(), meal.proteinG, meal.kcal, at, date.toString(), stamps()))
    }

    suspend fun changeFood(id: String, meal: Meal) = db.withTransaction {
        dao.food(id)?.let { dao.update(it.copy(name = meal.name.trim(), proteinG = meal.proteinG, kcal = meal.kcal, stamps = it.stamps.touched())) }
    }

    suspend fun deleteFood(id: String) = db.withTransaction { dao.food(id)?.let { dao.update(it.copy(stamps = it.stamps.deleted())) } }

    suspend fun deleteWorkout(id: String) = db.withTransaction {
        dao.workout(id)?.let { dao.update(it.copy(stamps = it.stamps.deleted())) }
    }

    suspend fun setWorkoutNote(id: String, note: String) = db.withTransaction {
        dao.workout(id)?.let { dao.update(it.copy(note = note.trim(), stamps = it.stamps.touched())) }
    }

    val activePlan: Flow<List<PlanRow>> = dao.waitingPlan()

    /** What a plan may use, and the numbers its limits are measured against. */
    suspend fun knownExercises(): List<KnownExercise> = dao.exercises().first().map { e ->
        val top = dao.lastWorkingSets(e.id, e.weightMeaning, "").mapNotNull { it.weightKg }.maxOrNull()
        KnownExercise(e.id, e.name, e.weightStepKg, e.weightMeaning != WeightMeaning.BODYWEIGHT, top, dao.painLastTime(e.id, "") == true)
    }

    /** Replaces whatever was still waiting from an earlier plan. */
    suspend fun savePlan(lines: List<CheckedLine>) = db.withTransaction {
        clearPlan()
        dao.add(lines.filter { it.blocked == null && it.known != null }.map {
            val exercise = dao.exercise(it.known!!.id)!!
            PlanItem(newId(), exercise.id, exercise.weightMeaning, it.line.weightKg, it.line.sets, it.line.repMin, it.line.repMax, it.line.reason.trim(), null, stamps())
        })
    }

    suspend fun clearPlan() = db.withTransaction { dao.waitingPlan().first().forEach { dao.update(it.item.copy(stamps = it.item.stamps.deleted())) } }

    // Split editing. Workouts copy their targets when started, so none of this touches a workout already begun.

    val split: Flow<List<DayPlan>> = combine(dao.days(), dao.splitExercises()) { days, items ->
        days.map { day -> DayPlan(day, items.filter { it.item.dayId == day.id }) }
    }

    suspend fun addDay(name: String): String = db.withTransaction {
        val position = (dao.days().first().maxOfOrNull { it.position } ?: -1) + 1
        SplitDay(newId(), name.trim(), position, stamps()).also { dao.addDays(listOf(it)) }.id
    }

    suspend fun renameDay(id: String, name: String) = db.withTransaction {
        dao.day(id)?.let { dao.update(it.copy(name = name.trim(), stamps = it.stamps.touched())) }
    }

    /** The last remaining day can not be deleted: there would be nothing left to train. */
    suspend fun deleteDay(id: String) = db.withTransaction {
        if (dao.days().first().size > 1) dao.day(id)?.let { dao.update(it.copy(stamps = it.stamps.deleted())) }
    }

    suspend fun moveDay(id: String, by: Int) = db.withTransaction {
        moved(dao.days().first(), by) { it.id == id }.forEachIndexed { i, day ->
            if (day.position != i) dao.update(day.copy(position = i, stamps = day.stamps.touched()))
        }
    }

    private suspend fun dayItems(dayId: String) = dao.splitExercises().first().map { it.item }.filter { it.dayId == dayId }

    suspend fun addToSplit(dayId: String, exerciseId: String) = db.withTransaction {
        val items = dayItems(dayId)
        if (items.none { it.exerciseId == exerciseId }) {
            val target = StartingData.defaultTarget(dao.exercise(exerciseId)!!.name)
            dao.addSplitExercises(listOf(SplitExercise(newId(), dayId, exerciseId, (items.maxOfOrNull { it.position } ?: -1) + 1, target, stamps())))
        }
    }

    suspend fun removeFromSplit(id: String) = db.withTransaction {
        dao.splitExercise(id)?.let { dao.update(it.copy(stamps = it.stamps.deleted())) }
    }

    suspend fun moveInSplit(id: String, by: Int) = db.withTransaction {
        val item = dao.splitExercise(id) ?: return@withTransaction
        moved(dayItems(item.dayId), by) { it.id == id }.forEachIndexed { i, it ->
            if (it.position != i) dao.update(it.copy(position = i, stamps = it.stamps.touched()))
        }
    }

    private fun <T> moved(items: List<T>, by: Int, match: (T) -> Boolean): List<T> {
        val from = items.indexOfFirst(match)
        val to = from + by
        return if (from < 0 || to !in items.indices) items else items.toMutableList().apply { add(to, removeAt(from)) }
    }

    /** The target belongs to this split day; the weight settings belong to the exercise everywhere. */
    suspend fun editSplitExercise(id: String, target: Target, weight: WeightInfo) = db.withTransaction {
        val item = dao.splitExercise(id) ?: return@withTransaction
        dao.update(item.copy(target = target, stamps = item.stamps.touched()))
        val exercise = dao.exercise(item.exerciseId)!!
        if (exercise.weight != weight) dao.update(exercise.with(weight))
    }

    private fun Exercise.with(weight: WeightInfo) = copy(weightMeaning = weight.meaning, weightStepKg = weight.stepKg, barKg = weight.barKg, stamps = stamps.touched())

    suspend fun loadStartingData() = db.withTransaction {
        if (dao.exerciseCount() == 0) StartingData.load(dao, now(), clock.zone)
    }

    /** [sets] shortens the day: at most that many sets of each exercise by id, and none of those with 0. */
    suspend fun startWorkout(dayId: String, sets: Map<String, Int> = emptyMap()): String = db.withTransaction {
        dao.openWorkout().first()?.let { return@withTransaction it.id }
        val id = newId()
        dao.addWorkouts(listOf(Workout(id, dayId, today().toString(), now(), null, "", stamps())))
        val planned = dao.splitExercises().first().filter { it.item.dayId == dayId && sets[it.item.exerciseId] != 0 }
        planned.forEachIndexed { i, row -> addToWorkout(id, row.item.exerciseId, i, row.item.target, sets[row.item.exerciseId] ?: Int.MAX_VALUE) }
        id
    }

    private suspend fun addToWorkout(workoutId: String, exerciseId: String, position: Int, target: Target, mostSets: Int = Int.MAX_VALUE) {
        val meaning = dao.exercise(exerciseId)!!.weightMeaning
        val id = newId()
        val plan = dao.waitingPlan().first().map { it.item }.find { it.exerciseId == exerciseId && it.weightMeaning == meaning }
        val planned = if (plan == null) target else target.copy(sets = plan.sets, repMin = plan.repMin, repMax = plan.repMax)
        val today = planned.copy(sets = minOf(planned.sets, mostSets))
        dao.addWorkoutExercises(listOf(WorkoutExercise(id, workoutId, exerciseId, position, meaning, today, "", false, stamps())))
        if (plan != null) dao.update(plan.copy(usedIn = id, stamps = plan.stamps.touched()))
    }

    suspend fun addExercise(workoutId: String, exerciseId: String) = db.withTransaction {
        addToWorkout(workoutId, exerciseId, dao.nextExercisePosition(workoutId), StartingData.defaultTarget(dao.exercise(exerciseId)!!.name))
    }

    /** Creates the exercise, or returns the existing one with that name. */
    suspend fun createExercise(name: String, trains: Trains = Trains(), weight: WeightInfo = WeightInfo()): String = db.withTransaction {
        dao.exerciseNamed(name.trim())?.id
            ?: Exercise(newId(), name.trim(), weight.meaning, weight.stepKg, stamps(), trains, weight.barKg).also { dao.addExercises(listOf(it)) }.id
    }

    /** Past workouts show the new name and count for the new muscles. A name another exercise has is not taken. */
    suspend fun changeExercise(id: String, name: String, trains: Trains) = db.withTransaction {
        val exercise = dao.exercise(id) ?: return@withTransaction
        val other = dao.exerciseNamed(name.trim())
        dao.update(exercise.copy(name = if (name.isBlank() || other != null && other.id != id) exercise.name else name.trim(), trains = trains, stamps = exercise.stamps.touched()))
    }

    /** Swaps in another exercise. Sets already logged stay with the exercise they were done on. */
    suspend fun swapExercise(workoutExerciseId: String, exerciseId: String) = db.withTransaction {
        val old = dao.workoutExercise(workoutExerciseId)!!
        val hasSets = dao.sets(old.workoutId).first().any { it.workoutExerciseId == old.id }
        if (hasSets) {
            addToWorkout(old.workoutId, exerciseId, dao.nextExercisePosition(old.workoutId), old.target)
        } else {
            dao.update(old.copy(stamps = old.stamps.deleted()))
            addToWorkout(old.workoutId, exerciseId, old.position, old.target)
        }
    }

    suspend fun removeExercise(workoutExerciseId: String) = editExercise(workoutExerciseId) { it.copy(stamps = it.stamps.deleted()) }

    suspend fun setNote(workoutExerciseId: String, note: String) = editExercise(workoutExerciseId) { it.copy(note = note.trim()) }

    suspend fun setPain(workoutExerciseId: String, pain: Boolean) = editExercise(workoutExerciseId) { it.copy(pain = pain) }

    private suspend fun editExercise(id: String, change: (WorkoutExercise) -> WorkoutExercise) = db.withTransaction {
        dao.workoutExercise(id)?.let { old -> dao.update(change(old.copy(stamps = old.stamps.touched()))) }
    }

    /** Kept with the exercise, so every later workout shows it. */
    suspend fun setSettings(workoutExerciseId: String, settings: String) = db.withTransaction {
        val exercise = dao.exercise(dao.workoutExercise(workoutExerciseId)!!.exerciseId)!!
        dao.update(exercise.copy(settings = settings.trim(), stamps = exercise.stamps.touched()))
    }

    /** Changes this workout and future ones; earlier workouts keep the meaning they were logged with. */
    suspend fun setWeightInfo(workoutExerciseId: String, weight: WeightInfo) = db.withTransaction {
        val item = dao.workoutExercise(workoutExerciseId)!!
        val exercise = dao.exercise(item.exerciseId)!!
        dao.update(exercise.with(weight))
        dao.update(item.copy(weightMeaning = weight.meaning, stamps = item.stamps.touched()))
    }

    suspend fun logSet(workoutExerciseId: String, draft: SetDraft, type: SetType): String = db.withTransaction {
        val id = newId()
        dao.addSets(listOf(SetEntry(id, workoutExerciseId, dao.nextSetPosition(workoutExerciseId), draft.weightKg, draft.reps, type, null, stamps())))
        id
    }

    suspend fun editSet(id: String, draft: SetDraft, type: SetType, repsInReserve: Int?) = db.withTransaction {
        dao.set(id)?.let {
            dao.update(it.copy(weightKg = draft.weightKg, reps = draft.reps, type = type, repsInReserve = repsInReserve, stamps = it.stamps.touched()))
        }
    }

    suspend fun deleteSet(id: String) = db.withTransaction { dao.set(id)?.let { dao.update(it.copy(stamps = it.stamps.deleted())) } }

    /** Finishes the workout. One with no sets is discarded, so it does not move the split on. */
    suspend fun finishWorkout(id: String) = db.withTransaction {
        val workout = dao.workout(id) ?: return@withTransaction
        val sets = dao.sets(id).first()
        dao.update(
            if (sets.isEmpty()) workout.copy(stamps = workout.stamps.deleted())
            else workout.copy(finishedAt = now(), stamps = workout.stamps.touched()),
        )
    }
}
