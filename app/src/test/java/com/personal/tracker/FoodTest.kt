package com.personal.tracker

import com.personal.tracker.data.FoodEntry
import com.personal.tracker.data.Reading
import com.personal.tracker.data.ReadingKind
import com.personal.tracker.data.Stamps
import com.personal.tracker.domain.*
import com.personal.tracker.ui.text
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test

class FoodTest {
    private val zone: ZoneId = ZoneOffset.ofHoursMinutes(5, 30)
    private fun at(text: String) = LocalDateTime.parse("2026-12-$text").atZone(zone).toInstant().toEpochMilli()
    private var n = 0
    private fun eat(at: Long, date: String, protein: Int = 20, kcal: Int? = 200, name: String = "Food") = FoodEntry("${n++}", name, protein, kcal, at, date, Stamps(0, 0))

    /** Logs one meal after another, each on the day the app would choose, and returns those days. */
    private fun days(vararg meals: String): List<Int> {
        val eaten = mutableListOf<FoodEntry>()
        return meals.map { meal -> foodDay(eaten, at(meal), zone).also { eaten += eat(at(meal), "$it") }.dayOfMonth }
    }

    @Test fun anOrdinaryDayEndsWithSleep() = assertEquals(listOf(20, 20, 20, 21, 21, 22), days("20T08:30", "20T13:00", "20T21:30", "21T07:30", "21T20:00", "22T08:00"))

    @Test fun aNightShiftStaysOneDayPastMidnight() = assertEquals(listOf(20, 20, 20, 20, 21, 21), days("20T17:00", "20T22:00", "21T02:30", "21T08:30", "21T17:00", "22T03:00"))

    @Test fun mealsMissingFromAShiftDoNotSplitIt() = assertEquals(listOf(20, 20, 20, 21), days("20T17:00", "21T02:30", "21T08:00", "21T16:30"))

    @Test fun aShortNightStillEndsTheDay() = assertEquals(listOf(20, 20, 20, 21), days("20T08:00", "20T19:00", "21T00:30", "21T06:45"))

    @Test fun oneMealADayIsOneDayEach() = assertEquals(listOf(20, 21, 22), days("20T22:00", "21T07:30", "22T09:00"))

    @Test fun aSnackAfterMidnightBelongsToTheEvening() = assertEquals(listOf(20, 20, 20, 21), days("20T09:00", "20T20:00", "21T00:40", "21T10:00"))

    @Test fun aLongAfternoonWithoutFoodIsNotANight() = assertEquals(listOf(20, 20, 20), days("20T12:00", "20T13:00", "20T22:30"))

    @Test fun turningTheDayAroundNeverUsesADateTwice() = assertEquals(listOf(20, 20, 20, 21, 21), days("20T00:30", "20T06:00", "20T13:00", "20T22:30", "21T03:00"))

    @Test fun daysWithoutFoodAreSkipped() = assertEquals(listOf(20, 24), days("20T12:00", "24T09:00"))

    @Test fun aDayCannotLastForever() = assertEquals(listOf(20, 20, 20, 20, 20, 21), days("20T08:00", "20T13:00", "20T18:00", "20T23:00", "21T04:00", "21T08:30"))

    @Test fun withoutFoodItIsTheDateOnTheCalendar() = assertEquals(LocalDate.parse("2026-12-25"), foodDay(emptyList(), at("25T01:00"), zone))

    @Test fun unknownCaloriesMakeTheSumUnknown() {
        val sums = foodDays(listOf(eat(3, "2026-12-21", 30, null), eat(2, "2026-12-21", 10, 100), eat(1, "2026-12-20", 25, 300), eat(0, "2026-12-20", 5, 50)))
        assertEquals(listOf(30 to 350, 40 to null), sums.map { it.proteinG to it.kcal })
        assertEquals(listOf(20, 21), sums.map { it.date.dayOfMonth })
    }

    private val today = LocalDate.parse("2026-12-25")
    private fun weight(daysAgo: Long, kg: Double) = Reading("w$daysAgo", ReadingKind.BODY_WEIGHT, kg, -daysAgo, "${today.minusDays(daysAgo)}", Stamps(0, 0))
    private fun goal(daysAgo: Long, grams: Double) = Reading("g$daysAgo", ReadingKind.PROTEIN_GOAL, grams, -daysAgo, "${today.minusDays(daysAgo)}", Stamps(0, 0))

    @Test fun theGoalFollowsTheWeightUntilOneIsSet() {
        assertNull(proteinGoal(emptyList(), today))
        assertEquals(130, proteinGoal(listOf(weight(0, 73.0), weight(1, 72.6)), today))
        assertEquals(145, proteinGoal(listOf(weight(40, 80.0)), today)) // an old weight is better than none
        assertEquals(150, proteinGoal(listOf(weight(0, 73.0), goal(3, 150.0)), today))
        assertEquals(130, proteinGoal(listOf(weight(0, 73.0), goal(3, 150.0), goal(1, 0.0)), today)) // back to the weight
    }

    @Test fun usualFoodsComeFirstAsTheyWereLastTime() {
        val eaten = listOf(eat(9, "2026-12-24", 50, 500, "Chicken rice"), eat(8, "2026-12-23", 27, 130, "whey "), eat(7, "2026-12-22", 24, 120, "Whey"), eat(6, "2026-12-22", 9, null, ""), eat(1, "2026-09-01", 9, 90, "Old cake"))
        val offered = usualFoods(eaten, today)
        assertEquals(listOf(Meal("whey", 27, 130), Meal("Chicken rice", 50, 500), Meal("Whey, 1 scoop", 24, 120)), offered.take(3))
        assertEquals(8, offered.size)
        assertTrue(offered.none { it.name == "Old cake" || it.name.isBlank() })
        // A common food that was logged is offered once.
        assertEquals(1, usualFoods(listOf(eat(1, "2026-12-24", 12, 140, "2 eggs")), today).count { it.name == "2 eggs" })
    }

    private fun twoWeeks(kcal: Int?, skip: Int = 0) = (1L..14L).drop(skip).map { eat(-it, "${today.minusDays(it)}", 120, kcal) }
    private fun weights(before: Double, now: Double) = (0L..2L).map { weight(it, now) } + (14L..16L).map { weight(it, before) }

    @Test fun caloriesAreSetAgainstTheWeight() {
        assertEquals(Energy(2400, .3, .2, .4), energy(twoWeeks(2410), weights(72.0, 72.6), today))
        assertEquals("You gained 0.3 kg a week on about 2,400 kcal a day. For building muscle, 0.2 to 0.4 kg a week is a good pace, so keep eating like this.", energy(twoWeeks(2410), weights(72.0, 72.6), today)!!.text())
        assertTrue("so a bit more food would help" in energy(twoWeeks(2000), weights(72.6, 72.0), today)!!.text())
        assertTrue("You lost 0.3 kg" in energy(twoWeeks(2000), weights(72.6, 72.0), today)!!.text())
        assertTrue("so you could eat a bit less" in energy(twoWeeks(3200), weights(72.0, 74.0), today)!!.text())
    }

    @Test fun tooLittleDataSaysNothing() {
        assertNull(energy(twoWeeks(null), weights(72.0, 72.6), today))
        assertNull(energy(twoWeeks(2400, skip = 5), weights(72.0, 72.6), today))
        assertNull(energy(twoWeeks(2400), listOf(weight(0, 72.0), weight(14, 71.0)), today))
        // What's eaten today isn't a whole day yet.
        assertEquals(2400, energy(twoWeeks(2400) + eat(5, "$today", 20, 100), weights(72.0, 72.6), today)!!.kcal)
    }

    @Test fun readsAPastedAnswer() {
        assertEquals(Meal("Chicken rice bowl", 42, 650), readMeal("Chicken 150 g, 46 g, 250 kcal\n\nFOOD: Chicken rice bowl | PROTEIN: 42 g | CALORIES: 650 kcal"))
        assertEquals(Meal("Big thali", 38, 1250), readMeal("**FOOD: Big thali | PROTEIN: ~37.6 g | CALORIES: 1,250 kcal**"))
        assertEquals(Meal("Dosa", 9, 1050), readMeal("`Food: Dosa | Protein: 8,6 g | Calories: ≈ 1.050 kcal`"))
        assertEquals(Meal("Wrap", 30, 550), readMeal("FOOD: Wrap | PROTEIN: 28-32 g | CALORIES: 500 to 600 kcal"))
        assertEquals(Meal("Second", 20, 300), readMeal("FOOD: First | PROTEIN: 10 g | CALORIES: 100 kcal\nFOOD: Second | PROTEIN: 20 g | CALORIES: 300 kcal"))
        assertEquals(40, readMeal("FOOD: ${"long ".repeat(20)}| PROTEIN: 10 g | CALORIES: 100 kcal")!!.name.length)
    }

    @Test fun whatIsNoMealIsRefused() {
        assertNull(readMeal(MEAL_PROMPT))
        assertNull(readMeal(""))
        assertNull(readMeal("Ready. Send me your first meal."))
        assertNull(readMeal("FOOD: Whale | PROTEIN: 9000 g | CALORIES: 100 kcal"))
        assertEquals(Meal("Feast", 90, null), readMeal("FOOD: Feast | PROTEIN: 90 g | CALORIES: 99,000 kcal")) // an impossible number is left out, not believed
    }
}
