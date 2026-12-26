package com.personal.tracker

import com.personal.tracker.domain.alike
import org.junit.Assert.assertEquals
import org.junit.Test

class AlikeTest {
    private val all = listOf("Deadlift" to listOf("Glutes", "Hamstrings", "Lower back"), "Leg curl" to listOf("Hamstrings"), "Leg press" to listOf("Quads", "Glutes"), "Mine" to emptyList())

    @Test fun closestMatchComesFirst() {
        val (same, others) = alike(listOf("Hamstrings"), all)
        assertEquals(listOf("Leg curl", "Deadlift"), same.map { it.first })
        assertEquals(listOf("Leg press", "Mine"), others.map { it.first })
        assertEquals(listOf("Leg press", "Deadlift"), alike(listOf("Quads", "Glutes"), all).first.map { it.first })
    }

    @Test fun withoutMusclesTheOrderStays() = assertEquals(all, alike(emptyList(), all).second)
}
