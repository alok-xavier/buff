package com.personal.tracker

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.personal.tracker.data.*
import com.personal.tracker.data.Target
import com.personal.tracker.coach.*
import com.personal.tracker.domain.Meal
import com.personal.tracker.domain.SetDraft
import com.personal.tracker.domain.bestsIn
import com.personal.tracker.domain.checkPlan
import java.time.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RepositoryTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val db = TrackerDatabase.inMemory(InstrumentationRegistry.getInstrumentation().targetContext)
    private val dao = db.dao()
    private var time = LocalDateTime.of(2026, 12, 24, 20, 0)
    private val clock = object : Clock() {
        override fun getZone(): ZoneId = this@RepositoryTest.zone
        override fun withZone(z: ZoneId): Clock = this
        override fun instant(): Instant = time.atZone(this@RepositoryTest.zone).toInstant()
    }
    private val repo = TrackerRepository(db, clock)

    @After fun close() = db.close()

    private fun count(table: String) = db.query("SELECT COUNT(*) FROM $table", null).use { it.moveToFirst(); it.getInt(0) }
    private fun counts() = listOf("exercise", "split_day", "split_exercise", "workout", "workout_exercise", "set_entry").map(::count)
    private suspend fun suggested() = repo.home.first().let { h -> h.days.find { it.day.id == h.suggestedDayId }!!.day.name }
    private suspend fun open() = repo.openWorkout.first()!!
    private suspend fun ex(name: String) = open().exercises.first { it.row.name == name }

    @Test fun startingDataLoadsOnce() = runBlocking {
        repo.loadStartingData()
        // The sample log: 19 entries = 1 bare session + 18 exercises, 42 sets.
        assertEquals(listOf(22, 3, 18, 4, 18, 42), counts())
        StartingData.load(dao, 99, zone)
        assertEquals(listOf(22, 3, 18, 4, 18, 42), counts())
        val curls = dao.lastWorkingSets(StartingData.exerciseId("Dumbbell curl"), WeightMeaning.PER_SIDE, "")
        assertEquals(listOf(10.0 to 10, 10.0 to 9, 10.0 to 8), curls.map { it.weightKg to it.reps })
    }

    @Test fun suggestsByOrderHoweverManyDaysPass() = runBlocking {
        repo.loadStartingData()
        // The last sample session (22 Dec) was a pull day.
        assertEquals("Legs", suggested())
        time = time.plusDays(9)
        assertEquals("Legs", suggested())
        assertFalse(repo.home.first().afterLongGap)
        time = time.plusDays(5)
        assertTrue(repo.home.first().afterLongGap)
    }

    @Test fun emptyWorkoutDoesNotMoveTheSplitOn() = runBlocking {
        repo.loadStartingData()
        repo.finishWorkout(repo.startWorkout(StartingData.dayId("Push")))
        assertEquals("Legs", suggested())
        repo.startWorkout(StartingData.dayId("Legs"))
        // A pull exercise on leg day still counts as leg day.
        repo.addExercise(open().workout.id, StartingData.exerciseId("Face pull"))
        repo.logSet(ex("Face pull").id, SetDraft(40.0, 10), SetType.WORKING)
        repo.finishWorkout(open().workout.id)
        assertEquals("Push", suggested())
    }

    @Test fun workoutPastMidnightKeepsItsDate() = runBlocking {
        repo.loadStartingData()
        time = LocalDateTime.of(2026, 12, 24, 23, 30)
        val id = repo.startWorkout(StartingData.dayId("Push"))
        time = time.plusHours(1)
        repo.logSet(ex("Cable fly").id, SetDraft(20.0, 8), SetType.WORKING)
        repo.finishWorkout(id)
        assertEquals("2026-12-24", dao.workout(id)!!.date)
    }

    @Test fun prefillsFromLastSessionAndGoesLighterAfterGap() = runBlocking {
        repo.loadStartingData()
        repo.startWorkout(StartingData.dayId("Push"))
        assertEquals(SetDraft(50.0, 10), ex("Incline bench press").draft)
        repo.finishWorkout(open().workout.id)
        time = time.plusDays(20)
        repo.startWorkout(StartingData.dayId("Push"))
        assertEquals(SetDraft(45.0, 10), ex("Incline bench press").draft)
    }

    @Test fun repsLeftOverBringTheNextStepForward() = runBlocking {
        repo.loadStartingData()
        suspend fun session(left: Int?): SetDraft? {
            repo.startWorkout(StartingData.dayId("Push"))
            val item = ex("Cable fly").row.item
            repeat(2) { repo.logSet(item.id, SetDraft(20.0, 9), SetType.WORKING) }
            for (set in ex("Cable fly").sets) repo.editSet(set.id, SetDraft(20.0, 9), SetType.WORKING, left)
            repo.finishWorkout(open().workout.id)
            time = time.plusDays(3)
            repo.startWorkout(StartingData.dayId("Push"))
            val suggested = ex("Cable fly").hint!!.draft
            repo.finishWorkout(open().workout.id)
            return suggested
        }
        assertNull(session(1))
        assertTrue("reps left in the last set: 1" in planRequest(repo.split.first(), repo.history.first(), "2026-12-24"))
        assertEquals(SetDraft(25.0, 8), session(3))
    }

    @Test fun machineSettingsStayForTheNextWorkout() = runBlocking {
        repo.loadStartingData()
        repo.startWorkout(StartingData.dayId("Push"))
        repo.setSettings(ex("Shoulder press machine").id, " Seat 4 ")
        repo.finishWorkout(open().workout.id)
        repo.startWorkout(StartingData.dayId("Push"))
        assertEquals("Seat 4", ex("Shoulder press machine").row.settings)
        assertEquals("", ex("Cable fly").row.settings)
    }

    @Test fun aLiftWithoutProgressGetsALighterDay() = runBlocking {
        repo.loadStartingData()
        suspend fun session(kg: Double, reps: Int): SetDraft? {
            repo.startWorkout(StartingData.dayId("Push"))
            val suggested = ex("Triceps pushdown").hint!!.draft
            repeat(3) { repo.logSet(ex("Triceps pushdown").id, SetDraft(kg, reps), SetType.WORKING) }
            repo.finishWorkout(open().workout.id)
            time = time.plusDays(4)
            return suggested
        }
        repeat(4) { session(60.0, 9) }
        assertEquals(SetDraft(55.0, 12), session(55.0, 11))
        assertNull(session(60.0, 9))
    }

    @Test fun swapKeepsSetsAlreadyLogged() = runBlocking {
        repo.loadStartingData()
        repo.startWorkout(StartingData.dayId("Pull"))
        val smith = StartingData.exerciseId("Smith machine deadlift")
        repo.swapExercise(ex("Deadlift").id, smith)
        assertEquals("Smith machine deadlift", open().exercises.first().row.name)
        assertEquals(6, open().exercises.size)
        repo.logSet(ex("Face pull").id, SetDraft(40.0, 10), SetType.WORKING)
        repo.swapExercise(ex("Face pull").id, StartingData.exerciseId("Cable pulldown"))
        assertEquals(1, ex("Face pull").sets.size)
        assertEquals(7, open().exercises.size)
    }

    @Test fun changingWeightMeaningLeavesHistoryAlone() = runBlocking {
        repo.loadStartingData()
        repo.startWorkout(StartingData.dayId("Push"))
        repo.setWeightInfo(ex("Triceps pushdown").id, WeightInfo(WeightMeaning.PER_SIDE, 2.5))
        assertEquals(WeightMeaning.PER_SIDE, ex("Triceps pushdown").row.item.weightMeaning)
        assertTrue(ex("Triceps pushdown").lastSession.isEmpty())
        assertEquals(4, dao.lastWorkingSets(StartingData.exerciseId("Triceps pushdown"), WeightMeaning.STACK, "").size)
    }

    @Test fun historyShowsSampleAndNewSessions() = runBlocking {
        repo.loadStartingData()
        assertEquals(listOf("2026-12-22", "2026-12-20", "2026-12-17", "2026-12-14"), repo.history.first().map { it.workout.date })
        assertEquals(listOf(15, 15, 12, 0), repo.history.first().map { it.setCount })
        repo.startWorkout(StartingData.dayId("Legs"))
        repo.logSet(ex("Leg press").id, SetDraft(40.0, 10), SetType.WORKING)
        assertEquals("open workout is not history yet", 4, repo.history.first().size)
        repo.finishWorkout(open().workout.id)
        val newest = repo.history.first().first()
        assertEquals("Legs", newest.dayName)
        assertEquals(listOf("Leg press"), newest.exercises.map { it.row.name })
        repo.deleteWorkout(newest.workout.id)
        assertEquals(4, repo.history.first().size)
        assertEquals("deleting puts the split back", "Legs", suggested())
    }

    @Test fun splitEditsChangeTheNextWorkoutOnly() = runBlocking {
        repo.loadStartingData()
        val before = repo.history.first()
        val legs = StartingData.dayId("Legs")
        suspend fun names() = repo.split.first().first { it.day.id == legs }.exercises.map { it.name }
        suspend fun id(name: String) = repo.split.first().first { it.day.id == legs }.exercises.first { it.name == name }.item.id
        repo.startWorkout(legs)
        val target = Target(4, 6, 10, 200)
        repo.editSplitExercise(id("Smith machine squat"), target, WeightInfo(WeightMeaning.TOTAL, 10.0, 15.0))
        repo.removeFromSplit(id("Cable crunch"))
        repo.moveInSplit(id("Leg press"), -1)
        repo.moveInSplit(id("Leg press"), -1)
        repo.addToSplit(legs, StartingData.exerciseId("Face pull"))
        repo.addToSplit(legs, StartingData.exerciseId("Face pull"))
        assertEquals(listOf("Leg press", "Smith machine squat", "Seated hamstring curl", "Quad extension", "Calf raise on leg press", "Face pull"), names())

        assertEquals("a workout already begun keeps its plan", Target(3, 8, 12, 150), ex("Smith machine squat").row.item.target)
        assertEquals(WeightMeaning.PER_SIDE, ex("Smith machine squat").row.item.weightMeaning)
        repo.finishWorkout(open().workout.id)

        repo.startWorkout(legs)
        assertEquals(names(), open().exercises.map { it.row.name })
        assertEquals(target, ex("Smith machine squat").row.item.target)
        assertEquals(WeightMeaning.TOTAL, ex("Smith machine squat").row.item.weightMeaning)
        repo.finishWorkout(open().workout.id)
        // The step is a setting of the machine, not part of what was logged.
        fun List<PastWorkout>.logged() = map { w -> w.workout to w.exercises.map { it.row.item to it.sets } }
        assertEquals(before.logged(), repo.history.first().logged())
    }

    @Test fun readingsAreOneADayAndReachThePlanText() = runBlocking {
        repo.loadStartingData()
        repo.logReading(ReadingKind.BODY_WEIGHT, 72.0)
        repo.logReading(ReadingKind.BODY_FAT, 18.0)
        time = time.plusDays(1)
        repo.logReading(ReadingKind.BODY_WEIGHT, 75.0)
        repo.logReading(ReadingKind.BODY_WEIGHT, 73.0) // a second one on the same day corrects the first
        val weights = repo.readings.first().filter { it.kind == ReadingKind.BODY_WEIGHT }
        assertEquals(listOf(73.0, 72.0), weights.map { it.value })
        assertEquals(3, count("reading"))
        val day = weights.first().date
        val text = planRequest(repo.split.first(), repo.history.first(), day, repo.readings.first())
        assertTrue(text, "My body weight, 7-day averages, newest first: week to $day: 72.5 kg\n" in text && "newest first: ${weights.last().date}: 18%\n" in text)
        assertFalse("My body" in planRequest(repo.split.first(), repo.history.first(), day))
        repo.deleteReading(weights.first().id)
        assertEquals(listOf(72.0), repo.readings.first().filter { it.kind == ReadingKind.BODY_WEIGHT }.map { it.value })
        repo.logReading(ReadingKind.BODY_WEIGHT, 73.5) // a deleted one doesn't come back to life
        assertEquals(4, count("reading"))
    }

    @Test fun theRequestSaysWhatThePersonWrote() = runBlocking {
        repo.loadStartingData()
        fun text(about: String) = runBlocking { planRequest(repo.split.first(), repo.history.first(), "2026-12-25", about = about) }
        assertTrue("\nAbout me: Bad knee, twice a week.\n" in text(" Bad knee, twice a week. "))
        assertFalse("About me" in text(" "))
    }

    /** What somebody sees who opens the app for the first time: exercises and a split, but no log. */
    @Test fun withoutAnyHistoryAWorkoutStillWorks() = runBlocking {
        repo.loadStartingData()
        repo.history.first().forEach { repo.deleteWorkout(it.workout.id) }
        val home = repo.home.first()
        assertNull(home.lastWorkout)
        assertFalse(home.afterLongGap)
        assertEquals(StartingData.dayId("Push"), home.suggestedDayId)
        repo.startWorkout(home.suggestedDayId!!)
        val first = open().exercises.first()
        repo.logSet(first.id, SetDraft(20.0, 10), SetType.WORKING)
        repo.finishWorkout(open().workout.id)
        assertEquals("Pull", suggested())
        assertEquals(1, repo.history.first().size)
        assertTrue("Push" in planRequest(repo.split.first(), repo.history.first(), "2026-12-25"))
    }

    @Test fun foodCountsForTheDayUntilSleep() = runBlocking {
        repo.loadStartingData()
        time = LocalDateTime.of(2026, 12, 24, 17, 0)
        val day = time.toLocalDate()
        suspend fun days() = repo.food.first().map { it.proteinG to it.date }
        repo.logFood(Meal(" Whey ", 24, 120))
        time = time.plusHours(9) // two in the morning, still the same day
        repo.logFood(Meal("Rice bowl", 30, 600))
        assertEquals(listOf(30 to "$day", 24 to "$day"), days())
        time = time.plusHours(16) // after sleeping
        repo.logFood(Meal("Eggs", 12))
        repo.logFood(Meal("Milk", 8), day) // forgotten the day before
        assertEquals(setOf(12 to "${day.plusDays(1)}", 30 to "$day", 24 to "$day", 8 to "$day"), days().toSet())
        repo.logFood(Meal("Dal", 18)) // the late entry doesn't pull today back
        assertEquals("${day.plusDays(1)}", repo.food.first().single { it.name == "Dal" }.date)
        val whey = repo.food.first().single { it.name == "Whey" }
        repo.changeFood(whey.id, Meal("Whey", 27, 130))
        assertEquals(27, repo.food.first().single { it.id == whey.id }.proteinG)
        val text = planRequest(repo.split.first(), repo.history.first(), "${day.plusDays(1)}", emptyList(), repo.food.first())
        assertTrue(text, "on the one day I logged in the last two weeks, average per day: 65 g protein\n" in text)
        repo.deleteFood(whey.id)
        assertEquals(4, repo.food.first().size)
        assertEquals(5, count("food_entry"))
    }

    @Test fun aFirstSessionCountsAsNewBest() = runBlocking {
        repo.loadStartingData()
        repo.startWorkout(StartingData.dayId("Push"))
        repo.logSet(ex("Incline bench press").id, SetDraft(55.0, 10), SetType.WORKING)
        repo.finishWorkout(open().workout.id)
        val history = repo.history.first()
        assertEquals(listOf("Incline bench press"), bestsIn(history.first(), history).map { it.first.row.name })
    }

    @Test fun shortSessionLeavesExercisesOutForTodayOnly() = runBlocking {
        repo.loadStartingData()
        repo.startWorkout(StartingData.dayId("Push"), mapOf(StartingData.exerciseId("Incline bench press") to 2, StartingData.exerciseId("Cable fly") to 0))
        assertEquals(5, open().exercises.size)
        assertEquals(2, ex("Incline bench press").row.item.target.sets)
        assertEquals(3, ex("Triceps pushdown").row.item.target.sets)
        val push = repo.split.first().first { it.day.name == "Push" }
        assertEquals(6 to 3, push.exercises.size to push.exercises.first().item.target.sets)
    }

    @Test fun ownExerciseKeepsItsMusclesAndNames() = runBlocking {
        repo.loadStartingData()
        val id = repo.createExercise(" Leg abduction ", Trains(listOf("Glutes"), listOf("Quads", "Hamstrings")), WeightInfo(WeightMeaning.PER_SIDE, 2.5))
        suspend fun saved() = repo.exercises.first().first { it.id == id }
        assertEquals("Leg abduction", saved().name)
        assertEquals(listOf("Glutes") to listOf("Quads", "Hamstrings"), saved().trains.main to saved().trains.helpers)
        assertEquals(WeightMeaning.PER_SIDE to 2.5, saved().weightMeaning to saved().weightStepKg)
        repo.changeExercise(id, "Hip abduction", Trains(listOf("Glutes"), emptyList()))
        assertEquals("Hip abduction" to emptyList<String>(), saved().name to saved().trains.helpers)
        // A name that is already used, or no name, leaves the old one.
        repo.changeExercise(id, "deadlift", saved().trains)
        repo.changeExercise(id, " ", saved().trains)
        assertEquals("Hip abduction", saved().name)
        assertEquals(id, repo.createExercise("hip abduction"))
    }

    @Test fun daysCanBeAddedMovedAndDeleted() = runBlocking {
        repo.loadStartingData()
        val arms = repo.addDay(" Arms ")
        repo.moveDay(arms, -1)
        assertEquals(listOf("Push", "Pull", "Arms", "Legs"), repo.split.first().map { it.day.name })
        assertEquals("Arms", suggested())
        repo.deleteDay(arms)
        repo.deleteDay(StartingData.dayId("Pull"))
        assertEquals("history keeps the deleted day name", "Pull", repo.history.first().first().dayName)
        assertEquals("continues after the last remaining day trained", "Push", suggested())
        repo.deleteDay(StartingData.dayId("Push"))
        repo.deleteDay(StartingData.dayId("Legs"))
        assertEquals(listOf("Legs"), repo.split.first().map { it.day.name })
    }

    private val reply = """Sure! Here is why {roughly}.
        {"summary": "Steady week", "plan": [
          {"exercise": "leg press", "weight_kg": 40, "sets": 4, "rep_min": 6, "rep_max": 10, "reason": "New lift"},
          {"exercise": "Quad extension", "weight_kg": 57, "sets": 3, "rep_min": 8, "rep_max": 12, "reason": "Up"},
          {"exercise": "Behind-the-neck press", "weight_kg": 10, "sets": 3, "rep_min": 8, "rep_max": 12, "reason": "x"}]}
        Good luck!"""

    @Test fun acceptedPlanBecomesTheNextTargetsOnce() = runBlocking {
        repo.loadStartingData()
        val lines = checkPlan(readPlan(reply)!!.lines, repo.knownExercises())
        assertEquals(listOf(null, null, Edition.OFF_LIMITS), lines.map { it.blocked })
        assertEquals("57 is not on the stack", 55.0, lines[1].line.weightKg!!, 0.0)
        repo.savePlan(lines)
        assertEquals(listOf("Leg press", "Quad extension"), repo.activePlan.first().map { it.name })
        val legs = StartingData.dayId("Legs")
        repo.startWorkout(legs)
        repo.finishWorkout(open().workout.id)
        assertEquals("a discarded workout gives the plan back", 2, repo.activePlan.first().size)
        repo.startWorkout(legs)
        assertEquals(Target(4, 6, 10, 150), ex("Leg press").row.item.target)
        assertEquals(SetDraft(40.0, 6), ex("Leg press").draft)
        repeat(4) { repo.logSet(ex("Leg press").id, ex("Leg press").draft, SetType.WORKING) }
        assertEquals(listOf("Quad extension"), repo.activePlan.first().map { it.name })
        repo.finishWorkout(open().workout.id)
        repo.startWorkout(legs)
        assertEquals("used once, then the split applies again", Target(3, 8, 12, 150), ex("Leg press").row.item.target)
        assertEquals(55.0, ex("Quad extension").draft.weightKg!!, 0.0)
    }

    @Test fun requestHoldsNoSkincareAndIsNotMistakenForAPlan() = runBlocking {
        repo.loadStartingData()
        val text = planRequest(repo.split.first(), repo.history.first(), "2026-12-24")
        assertTrue("Quad extension: 45 × 12; 50 × 10; 55 × 8 (kg stack)" in text)
        assertFalse(Regex("retinal|skin", RegexOption.IGNORE_CASE).containsMatchIn(text))
        assertNull(readPlan(text))
        assertNull(readPlan("hello"))
    }

    @Test fun newBestIsShownOnlyWhenEarlierSessionsAreBeaten() = runBlocking {
        repo.loadStartingData()
        repo.startWorkout(StartingData.dayId("Legs"))
        repo.logSet(ex("Leg press").id, SetDraft(100.0, 10), SetType.WORKING)
        assertNull("nothing to beat yet", ex("Leg press").newBest)
        repo.logSet(ex("Quad extension").id, SetDraft(45.0, 5), SetType.WORKING)
        assertNull(ex("Quad extension").newBest)
        repo.logSet(ex("Quad extension").id, SetDraft(100.0, 12), SetType.WARM_UP)
        assertNull("warm-ups don't count", ex("Quad extension").newBest)
        repo.logSet(ex("Quad extension").id, SetDraft(60.0, 10), SetType.WORKING)
        assertEquals(SetDraft(60.0, 10), ex("Quad extension").newBest)
    }
}
