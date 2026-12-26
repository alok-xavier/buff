package com.personal.tracker.domain

import com.personal.tracker.data.Reading
import com.personal.tracker.data.ReadingKind
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

/** Body weight moves by a kilo or so from one day to the next, so the app compares weeks: the mean of the seven days that end on [day]. */
fun weekAverage(readings: List<Reading>, day: LocalDate): Double? =
    readings.filter { r -> LocalDate.parse(r.date).let { it <= day && it > day.minusDays(7) } }.map { it.value }.takeIf { it.isNotEmpty() }?.average()?.let(::tenths)

fun tenths(value: Double) = (value * 10).roundToInt() / 10.0

/** Body fat changes slowly and an estimate is rough, so once a week is enough. */
const val BODY_FAT_EVERY = 7L

/** Whether it's time for a new body fat estimate. */
fun bodyFatDue(readings: List<Reading>, today: LocalDate): Boolean =
    readings.filter { it.kind == ReadingKind.BODY_FAT }.maxOfOrNull { LocalDate.parse(it.date) }?.let { ChronoUnit.DAYS.between(it, today) >= BODY_FAT_EVERY } ?: true

/** Kilos of fat and of everything else, from a weight and a body fat percentage. */
fun fatAndLean(weightKg: Double, percent: Double): Pair<Int, Int> = (weightKg * percent / 100).roundToInt().let { it to (weightKg.roundToInt() - it) }

private val MEN = listOf(
    8 to "every stomach muscle sharp while relaxed, veins on the lower stomach, lines across the chest and thighs",
    12 to "stomach muscles easy to see, the lowest pair faint, a clear gap between shoulder and arm, veins on the arms",
    15 to "upper stomach muscles visible, lower stomach smooth, some veins on the forearms",
    18 to "only a faint line down the middle of the stomach, straight waist, shoulders still stand out from the arms",
    21 to "flat, smooth stomach with no lines, a little soft at the sides",
    25 to "soft, slightly rounded stomach, small rolls at the waist, lower edge of the chest soft",
    30 to "stomach stands out further than the chest, clear rolls at the waist, soft arms and thighs",
    36 to "large round stomach that hangs a little, thick rolls at the waist and back",
)

private val WOMEN = listOf(
    15 to "stomach muscles sharp while relaxed, veins on the arms, lines across the thighs",
    19 to "upper stomach muscles visible, clear gap between shoulder and arm, slim hips",
    23 to "flat stomach with a faint line down the middle, shoulders still stand out from the arms",
    27 to "flat, smooth stomach with no lines, soft hips and thighs",
    31 to "soft, slightly rounded stomach, full hips and thighs, soft upper arms",
    36 to "rounded stomach, small rolls at the waist and back",
    42 to "large round stomach, thick rolls at the waist, back and upper arms",
)

/**
 * What to paste into an AI app next to a photo. Scoring fixed areas against a fixed table and then doing a sum keeps the answer about the
 * same for the same photo; asked freely, such an app gives a new number every time.
 */
fun bodyFatPrompt(men: Boolean): String = buildString {
    appendLine("Estimate my body fat percentage from the photo I attach. I'm an adult and I do this every week to follow the change, so the same photo should always give the same number. Follow these steps exactly. Don't start from a guess, and don't adjust the result at the end.")
    appendLine()
    appendLine("1. Check the photo. You need me from neck to thighs, standing relaxed, with stomach and chest uncovered, in even light. If that's not what you see, answer only RETAKE: and what to change.")
    appendLine()
    appendLine("2. Judge five areas one at a time: A stomach, B waist and sides, C chest, D shoulders and arms, E thighs. For each, pick the row that fits it best and note its number. If an area is truly between two rows, take the number halfway. Skip an area you can't see.")
    (if (men) MEN else WOMEN).forEach { (percent, looks) -> appendLine("   $percent: $looks") }
    appendLine()
    appendLine("3. Leave out everything that isn't fat: size of the muscles, tan, body hair, posture, camera angle, and anything I told you about my weight, age or earlier results.")
    appendLine()
    appendLine("4. Work out (2 × A + B + C + D + E) ÷ 6 and round to the nearest half. If you skipped areas, divide by the number of parts you used.")
    appendLine()
    appendLine("Answer with the number for each area and a few words why, then the sum. No advice and no other remarks about my body. End with one line in exactly this form, so my app can read it:")
    append("BODY FAT: [result]%")
}

private val RESULT = Regex("""body\s*fat[^0-9%\n]{0,40}(?:(\d{1,2}(?:[.,]\d+)?)\s*%?\s*(?:-|–|—|to)\s*)?(\d{1,2}(?:[.,]\d+)?)\s*%""", RegexOption.IGNORE_CASE)

/** The number in a pasted answer, wherever it stands; the middle of a range. Null when there is none, as in the prompt itself. */
fun readBodyFat(text: String): Double? = RESULT.findAll(text.replace('\u00a0', ' ')).lastOrNull()?.let { found ->
    val (low, high) = found.destructured.toList().map { it.replace(',', '.').toDoubleOrNull() }
    high?.let { if (low == null) it else (low + it) / 2 }?.let(::tenths)?.takeIf { it in 3.0..60.0 }
}

/** What the AI app wants changed about the photo, when it answered that instead of a number. */
fun readRetake(text: String): String? = Regex("""^\W*RETAKE\W+(.+)""", RegexOption.MULTILINE).find(text)?.groupValues?.get(1)?.trim()?.trimEnd('*')?.takeIf { it.isNotEmpty() && !it.startsWith("and what to change") }
