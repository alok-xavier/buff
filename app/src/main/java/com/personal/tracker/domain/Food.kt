package com.personal.tracker.domain

import com.personal.tracker.data.FoodEntry
import com.personal.tracker.data.Reading
import com.personal.tracker.data.ReadingKind
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

/** Something to eat, with what's in it. Calories may be unknown. */
data class Meal(val name: String, val proteinG: Int, val kcal: Int? = null)

/** What one day adds up to. [kcal] is null when any part of it is unknown, because half a sum would mislead. */
data class FoodDay(val date: LocalDate, val proteinG: Int, val kcal: Int?)

private const val HOUR = 3_600_000L

private fun Long.day(zone: ZoneId) = Instant.ofEpochMilli(this).atZone(zone).toLocalDate()

/**
 * The day that food eaten [now] counts for. It ends with sleep and not at midnight, because for someone who is
 * up late the meal at two in the morning belongs with the one before it. Sleep shows as a long time without food.
 */
fun foodDay(entries: List<FoodEntry>, now: Long, zone: ZoneId): LocalDate {
    val calendar = now.day(zone)
    val last = entries.filter { it.at <= now }.maxByOrNull { it.at } ?: return calendar
    val day = LocalDate.parse(last.date)
    val gap = now - last.at
    val awake = now - entries.filter { it.date == last.date }.minOf { it.at }
    val slept = awake >= 24 * HOUR || (awake >= 20 * HOUR && gap >= 6 * HOUR) || (awake >= 14 * HOUR && gap >= 7 * HOUR) ||
        // Too few meals to tell how long the day has been. Then a new date means a new day, except before five in the morning, when you are more likely still up.
        (gap >= 9 * HOUR && calendar > day && Instant.ofEpochMilli(now).atZone(zone).hour >= 5)
    return if (slept) maxOf(calendar, day.plusDays(1)) else day
}

/** Each day with food, oldest first. */
fun foodDays(entries: List<FoodEntry>): List<FoodDay> = entries.groupBy { it.date }.map { (date, eaten) ->
    FoodDay(LocalDate.parse(date), eaten.sumOf { it.proteinG }, if (eaten.any { it.kcal == null }) null else eaten.sumOf { it.kcal!! })
}.sortedBy { it.date }

/** Grams of protein a day for each kilo of body weight. Trials with lifters find little extra above 1.6; this leaves some room. */
private const val PROTEIN_PER_KG = 1.8

/** What the body weight asks for, to the nearest 5 g. Null until there is a weight. */
fun proteinFromWeight(readings: List<Reading>, today: LocalDate): Int? {
    val weights = readings.filter { it.kind == ReadingKind.BODY_WEIGHT }
    return (weekAverage(weights, today) ?: weights.maxByOrNull { it.at }?.value)?.let { (it * PROTEIN_PER_KG / 5).roundToInt() * 5 }
}

/** The goal the user set, or else the one from the body weight. A goal of 0 means "work it out again". */
fun proteinGoal(readings: List<Reading>, today: LocalDate): Int? =
    readings.filter { it.kind == ReadingKind.PROTEIN_GOAL }.maxByOrNull { it.at }?.value?.roundToInt()?.takeIf { it > 0 } ?: proteinFromWeight(readings, today)

/** Offered until there are enough foods of one's own. Usual values for the cooked or ready food. */
private val COMMON = listOf(
    Meal("Whey, 1 scoop", 24, 120), Meal("2 eggs", 12, 145), Meal("Chicken breast, 150 g", 46, 250), Meal("Milk, 250 ml", 8, 155),
    Meal("Greek yogurt, 150 g", 15, 110), Meal("Paneer, 100 g", 18, 300), Meal("Dal, 1 bowl", 18, 230), Meal("Rice, 1 bowl", 5, 260),
)

/** What to offer for one tap: the foods logged most in the last 60 days, each as it was last time, then common ones. */
fun usualFoods(entries: List<FoodEntry>, today: LocalDate, count: Int = 8): List<Meal> {
    val since = today.minusDays(60).toString()
    val own = entries.filter { it.date >= since && it.name.isNotBlank() }.groupBy { it.name.trim().lowercase() }.values
        .sortedWith(compareByDescending<List<FoodEntry>> { it.size }.thenByDescending { same -> same.maxOf { it.at } })
        .map { same -> same.maxBy { it.at }.let { Meal(it.name.trim(), it.proteinG, it.kcal) } }
    return (own + COMMON.filter { c -> own.none { it.name.equals(c.name, ignoreCase = true) } }).take(count)
}

/** What the calories did to the weight: [kgPerWeek] on [kcal] a day, beside the pace at which mostly muscle is gained. */
data class Energy(val kcal: Int, val kgPerWeek: Double, val slow: Double, val fast: Double)

/**
 * Compares two weeks of eating with the weight before and after. No formula knows how much someone burns, but the scale does.
 * Null until 10 of the last 14 whole days have calories and both weeks have three weigh-ins.
 */
fun energy(entries: List<FoodEntry>, readings: List<Reading>, today: LocalDate): Energy? {
    val eaten = foodDays(entries).filter { it.date < today && it.date >= today.minusDays(14) }.mapNotNull { it.kcal }
    val weights = readings.filter { it.kind == ReadingKind.BODY_WEIGHT }
    fun week(end: LocalDate) = weights.filter { r -> LocalDate.parse(r.date).let { it <= end && it > end.minusDays(7) } }.takeIf { it.size >= 3 }?.map { it.value }?.average()
    if (eaten.size < 10) return null
    val now = week(today) ?: return null
    val before = week(today.minusDays(14)) ?: return null
    return Energy((eaten.average() / 50).roundToInt() * 50, tenths((now - before) / 2), tenths(now * .0025), tenths(now * .005))
}

/** For a chat that is kept: sent once, then every meal follows as a photo or a few words. */
val MEAL_PROMPT = """
I log what I eat. In this chat I'll send you meals, one at a time, as a photo or in a few words, sometimes with a weight or a portion. For each meal, estimate protein and calories like this:

1. List every food in it, including oil, butter, sauces and drinks.
2. Give each food a weight in grams as served. If I told you a weight, use it. Otherwise measure against the plate, cutlery or a hand in the photo. Look at how deep the food is as well as how wide. Estimates from photos usually come out too low, above all for protein, so don't round down to be safe.
3. Multiply by the usual values per 100 g for that food as served, and add up.
4. If something can't be seen, such as the filling of a wrap, take the most likely one and say so in a few words. Don't ask me questions.

Answer with one short line for each food (weight, protein, calories) and no advice. End with one line in exactly this form, so my app can read it:
FOOD: [short name of the meal] | PROTEIN: [number] g | CALORIES: [number] kcal

If this message comes without a meal, just answer that you're ready.
""".trim()

private const val AMOUNT = """[~≈\s]*(\d[\d,.]*)(?:\s*(?:-|–|—|to)\s*(\d[\d,.]*))?"""
private val MEAL = Regex("""FOOD:\s*(.+?)\s*\|\s*PROTEIN:$AMOUNT\s*g?\s*\|\s*CALORIES:$AMOUNT""", RegexOption.IGNORE_CASE)

/** The meal in a pasted answer; the last one when there are several, and the middle of a range. Null when there is none, as in the prompt itself. */
fun readMeal(text: String): Meal? = MEAL.findAll(text.replace('\u00a0', ' ').replace("*", "").replace("`", "")).lastOrNull()?.let { found ->
    // "1,250" and "1.250" are thousands, "32,5" and "32.5" are not.
    fun number(part: Int) = found.groupValues[part].trimEnd('.', ',').takeIf { it.isNotEmpty() }?.replace(Regex("""[.,](?=\d{3}(\D|$))"""), "")?.replace(',', '.')?.toDoubleOrNull()
    fun middle(part: Int) = number(part)?.let { low -> ((low + (number(part + 1) ?: low)) / 2).roundToInt() }
    val protein = middle(2)?.takeIf { it in PROTEIN_RANGE } ?: return null
    Meal(found.groupValues[1].trim().take(NAME_LENGTH), protein, middle(4)?.takeIf { it in KCAL_RANGE })
}

const val NAME_LENGTH = 40
val PROTEIN_RANGE = 0..300
val KCAL_RANGE = 0..5000
