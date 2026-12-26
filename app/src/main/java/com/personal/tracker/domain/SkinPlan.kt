package com.personal.tracker.domain

import com.personal.tracker.Edition
import com.personal.tracker.data.Active
import com.personal.tracker.data.Area
import com.personal.tracker.data.ProductKind
import com.personal.tracker.data.Slot
import java.time.LocalDate
import java.time.temporal.ChronoUnit.DAYS

data class RoutineStep(
    val id: String,
    val productId: String,
    val name: String,
    val slot: Slot,
    val area: Area,
    val detail: String,
    val kind: ProductKind,
    val active: Active,
    val optional: Boolean,
    val perWeek: Int?,
    val laterPerWeek: Int?,
    val laterFrom: LocalDate?,
    val rotate: String?,
)

data class Use(val productId: String, val date: LocalDate)

/** [blocked] steps can not be switched on: a spacing rule or resting skin forbids it. */
data class PlannedStep(val step: RoutineStep, val on: Boolean, val why: String?, val blocked: Boolean = false)

fun RoutineStep.timesPerWeek(on: LocalDate): Int? = if (laterFrom != null && laterPerWeek != null && on >= laterFrom) laterPerWeek else perWeek

/** First day from [from] on which a limited product may be used: never two days running, never over its weekly count. */
fun nextAllowed(step: RoutineStep, uses: List<Use>, from: LocalDate): LocalDate {
    val used = uses.filter { it.productId == step.productId }.map { it.date }.distinct()
    var day = from
    while (true) {
        val limit = step.timesPerWeek(day) ?: return day
        val tooSoon = used.any { kotlin.math.abs(DAYS.between(it, day)) < 2 }
        val thisWeek = used.count { it <= day && DAYS.between(it, day) < 7 }
        if (limit >= 1 && !tooSoon && thisWeek < limit) return day
        if (DAYS.between(from, day) > 60) return day
        day = day.plusDays(1)
    }
}

private val cautioned = setOf(
    setOf(Active.RETINOID, Active.EXFOLIATING_ACID), setOf(Active.RETINOID, Active.AZELAIC), setOf(Active.RETINOID, Active.VITAMIN_C),
    setOf(Active.EXFOLIATING_ACID, Active.KOJIC), setOf(Active.EXFOLIATING_ACID, Active.VITAMIN_C), setOf(Active.EXFOLIATING_ACID, Active.AZELAIC),
)

/** Pairs kept out of the same slot on the same area. Face and hands are judged separately. */
fun conflict(a: RoutineStep, b: RoutineStep): Boolean =
    a.id != b.id && a.slot == b.slot && a.area == b.area && (setOf(a.active, b.active) in cautioned || (a.rotate != null && a.rotate == b.rotate))

/**
 * What to use in this slot. [choices] are the user's own switches by step id.
 * Priority: the user's switches, then products limited to certain days, then whichever was used longest ago.
 */
fun planSlot(steps: List<RoutineStep>, uses: List<Use>, date: LocalDate, restUntil: LocalDate?, choices: Map<String, Boolean> = emptyMap()): List<PlannedStep> {
    val resting = restUntil != null && date <= restUntil
    val blocked = steps.mapNotNull { step ->
        if (resting && step.kind == ProductKind.TREATMENT) return@mapNotNull step.id to "Resting your skin until ${shortDate(restUntil)}"
        val next = nextAllowed(step, uses, date)
        if (next > date) step.id to "Next: ${shortDate(next)}" else null
    }.toMap()
    val lastUse = { step: RoutineStep -> uses.filter { it.productId == step.productId }.maxOfOrNull { it.date } ?: LocalDate.MIN }
    val chosen = mutableListOf<RoutineStep>()
    steps.filter { it.id !in blocked && (choices[it.id] ?: !it.optional) }
        .sortedWith(compareBy({ choices[it.id] != true }, { it.timesPerWeek(date) == null }, lastUse))
        .forEach { step -> if (chosen.none { conflict(it, step) }) chosen += step }
    return steps.map { step ->
        val rival = chosen.firstOrNull { conflict(it, step) }
        PlannedStep(
            step, step in chosen, blocked = step.id in blocked,
            why = when {
                step.id in blocked -> blocked[step.id]
                step in chosen -> null
                rival != null && rival.rotate != null && rival.rotate == step.rotate -> "Takes turns, next time"
                rival != null -> "Not together with ${rival.name}"
                step.optional && choices[step.id] == null -> "Optional"
                else -> null
            },
        )
    }
}

/** Fixed reminders that depend only on what was logged, never on an AI. */
fun skinNotes(slot: Slot, plan: List<PlannedStep>, retinoidLastSleep: Boolean): List<String> = buildList {
    if (slot == Slot.WAKE) {
        if (plan.none { it.on && it.step.kind == ProductKind.SUNSCREEN }) add(Edition.NO_SUNSCREEN)
        else if (retinoidLastSleep) add("You used a retinoid last time, so sunscreen matters more today.")
    }
}

private val months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
fun shortDate(date: LocalDate) = "${date.dayOfMonth} ${months[date.monthValue - 1]}"
