package com.personal.tracker

import com.personal.tracker.data.*
import com.personal.tracker.domain.*
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class SkinPlanTest {
    private fun step(name: String, active: Active = Active.NONE, area: Area = Area.FACE, perWeek: Int? = null, later: Int? = null, from: String? = null, rotate: String? = null, optional: Boolean = false, kind: ProductKind = ProductKind.TREATMENT) =
        RoutineStep(name, name, name, Slot.SLEEP, area, "", kind, active, optional, perWeek, later, from?.let(LocalDate::parse), rotate)
    private fun d(text: String) = LocalDate.parse("2026-$text")
    private fun on(plan: List<PlannedStep>) = plan.filter { it.on }.map { it.step.name }

    private val retinal = step("retinal", Active.RETINOID, perWeek = 1, later = 2, from = "2026-12-31")
    private val azelaic = step("azelaic", Active.AZELAIC)
    private val cream = step("cream", kind = ProductKind.MOISTURISER)
    private val glycolic = step("glycolic", Active.EXFOLIATING_ACID, Area.HANDS, perWeek = 2)
    private val kojic = step("kojic", Active.KOJIC, Area.HANDS)
    private val night = listOf(cream, retinal, azelaic, glycolic, kojic)

    @Test fun retinalOnceAWeekUntilTheEndOfDecemberThenTwice() {
        assertEquals(d("12-23"), nextAllowed(retinal, listOf(Use("retinal", d("12-16"))), d("12-17")))
        // Used on the 29th: once a week would mean 5 Jan, but from the 31st twice a week applies.
        assertEquals(d("12-31"), nextAllowed(retinal, listOf(Use("retinal", d("12-29"))), d("12-30")))
        val twice = listOf(Use("retinal", d("12-31")), Use("retinal", LocalDate.parse("2027-01-02")))
        assertEquals(LocalDate.parse("2027-01-07"), nextAllowed(retinal, twice, LocalDate.parse("2027-01-03")))
    }

    @Test fun neverTwoNightsRunningEvenWhenAllowedOften() {
        val often = step("x", perWeek = 6)
        assertEquals(d("12-12"), nextAllowed(often, listOf(Use("x", d("12-10"))), d("12-11")))
    }

    @Test fun aSkippedNightJustMovesIt() {
        val uses = listOf(Use("retinal", d("12-16")))
        assertTrue("retinal" in on(planSlot(night, uses, d("12-23"), null)))
        assertTrue("retinal" in on(planSlot(night, uses, d("12-25"), null)))
    }

    @Test fun retinalReplacesAzelaicAcidOnTheFaceButHandsAreSeparate() {
        assertEquals(listOf("cream", "retinal", "glycolic"), on(planSlot(night, emptyList(), d("12-24"), null)))
        val after = listOf(Use("retinal", d("12-24")), Use("glycolic", d("12-24")))
        assertEquals(listOf("cream", "azelaic", "kojic"), on(planSlot(night, after, d("12-25"), null)))
    }

    @Test fun switchingRetinalOffBringsAzelaicAcidBackAndNeverBoth() {
        assertEquals(listOf("cream", "azelaic", "glycolic"), on(planSlot(night, emptyList(), d("12-24"), null, mapOf("retinal" to false))))
        assertEquals(listOf("cream", "azelaic", "glycolic"), on(planSlot(night, emptyList(), d("12-24"), null, mapOf("azelaic" to true))))
        val blocked = planSlot(night, listOf(Use("retinal", d("12-23"))), d("12-24"), null, mapOf("retinal" to true)).first { it.step == retinal }
        assertTrue(blocked.blocked && !blocked.on)
    }

    @Test fun rotationTakesTheOneUsedLongestAgo() {
        val a = step("a", rotate = "r"); val b = step("b", rotate = "r")
        assertEquals(listOf("b"), on(planSlot(listOf(a, b), listOf(Use("a", d("12-20"))), d("12-21"), null)))
        assertEquals(listOf("a"), on(planSlot(listOf(a, b), listOf(Use("a", d("12-20")), Use("b", d("12-21"))), d("12-22"), null)))
    }

    @Test fun irritatedSkinGetsMoisturiserOnly() {
        assertEquals(listOf("cream"), on(planSlot(night, emptyList(), d("12-24"), d("12-26"))))
        assertEquals(3, on(planSlot(night, emptyList(), d("12-27"), d("12-26"))).size)
    }

    @Test fun missingSunscreenIsPointedOut() {
        val sun = step("sun", kind = ProductKind.SUNSCREEN)
        assertEquals(1, skinNotes(Slot.WAKE, planSlot(listOf(sun), emptyList(), d("12-24"), null, mapOf("sun" to false)), false).size)
        assertEquals(0, skinNotes(Slot.WAKE, planSlot(listOf(sun), emptyList(), d("12-24"), null), false).size)
        assertEquals(1, skinNotes(Slot.WAKE, planSlot(listOf(sun), emptyList(), d("12-24"), null), true).size)
    }
}
