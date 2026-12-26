package com.personal.tracker

import com.personal.tracker.data.Reading
import com.personal.tracker.data.ReadingKind
import com.personal.tracker.data.Stamps
import com.personal.tracker.domain.*
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class BodyReadingsTest {
    private val today = LocalDate.parse("2026-12-25")
    private fun reading(daysAgo: Long, value: Double, kind: ReadingKind = ReadingKind.BODY_WEIGHT) = Reading("$kind$daysAgo", kind, value, -daysAgo, today.minusDays(daysAgo).toString(), Stamps(0, 0))

    @Test fun averageCoversTheSevenDaysThatEndOnTheDay() {
        val days = listOf(reading(0, 73.0), reading(6, 72.0), reading(7, 90.0))
        assertEquals(72.5, weekAverage(days, today)!!, 0.0)
        assertEquals(81.0, weekAverage(days, today.minusDays(1))!!, 0.0) // the 73.0 of the next day doesn't count yet
        assertNull(weekAverage(days, today.minusDays(20)))
        assertEquals(72.3, weekAverage(listOf(reading(0, 72.0), reading(1, 72.4), reading(2, 72.4)), today)!!, 0.0)
    }

    @Test fun bodyFatIsDueAfterAWeek() {
        assertTrue(bodyFatDue(listOf(reading(0, 72.0)), today))
        assertFalse(bodyFatDue(listOf(reading(6, 18.0, ReadingKind.BODY_FAT)), today))
        assertTrue(bodyFatDue(listOf(reading(7, 18.0, ReadingKind.BODY_FAT)), today))
        assertFalse(bodyFatDue(listOf(reading(7, 18.0, ReadingKind.BODY_FAT), reading(2, 17.5, ReadingKind.BODY_FAT)), today))
    }

    @Test fun fatAndTheRestAddUpToTheWeight() = assertEquals(13 to 59, fatAndLean(72.4, 17.5))

    @Test fun findsTheNumberInAnAnswer() {
        assertEquals(17.5, readBodyFat("A 18, B 18, C 15...\n(2 × 18 + 18 + 15 + 18 + 18) ÷ 6 = 17.5\n\nBODY FAT: 17.5%")!!, 0.0)
        assertEquals(17.5, readBodyFat("**BODY FAT: 17.5%**")!!, 0.0)
        assertEquals(17.5, readBodyFat("BODY FAT: **17,5 %**")!!, 0.0)
        assertEquals(18.0, readBodyFat("Body fat: ~18%")!!, 0.0)
        assertEquals(17.0, readBodyFat("Your body fat percentage is about 16–18%.")!!, 0.0)
        assertEquals(17.0, readBodyFat("BODY FAT: 16% to 18%")!!, 0.0)
        assertEquals("the last line counts", 15.5, readBodyFat("Body fat 20% looks different.\nBODY FAT: 15.5%")!!, 0.0)
    }

    @Test fun ignoresWhatIsNotAnAnswer() {
        assertNull(readBodyFat(bodyFatPrompt(men = true)))
        assertNull(readBodyFat(bodyFatPrompt(men = false)))
        for (text in listOf("", "Hello", "Your weight went up 3%", "BODY FAT: unknown", "BODY FAT: 95%", "BODY FAT: 0%")) assertNull(text, readBodyFat(text))
    }

    @Test fun passesOnThatAnotherPhotoIsNeeded() {
        assertEquals("your shirt hides the stomach.", readRetake("RETAKE: your shirt hides the stomach."))
        assertEquals("more light", readRetake("**RETAKE:** more light**"))
        assertNull(readRetake("BODY FAT: 17.5%"))
        assertNull(readRetake(bodyFatPrompt(men = true)))
    }

    @Test fun promptAsksForOneFixedLineAndUsesTheChosenTable() {
        for (men in listOf(true, false)) bodyFatPrompt(men).let {
            assertTrue(it.endsWith("BODY FAT: [result]%"))
            assertTrue("RETAKE:" in it && "same photo should always give the same number" in it)
        }
        assertNotEquals(bodyFatPrompt(true), bodyFatPrompt(false))
    }
}
