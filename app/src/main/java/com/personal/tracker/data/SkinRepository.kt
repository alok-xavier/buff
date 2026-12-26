package com.personal.tracker.data

import androidx.room.withTransaction
import com.personal.tracker.domain.PlannedStep
import com.personal.tracker.domain.RoutineStep
import com.personal.tracker.domain.Use
import com.personal.tracker.domain.planSlot
import com.personal.tracker.domain.skinNotes
import java.time.Clock
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow

data class LoggedSlot(val log: SkinLog, val products: List<SkinUse>)

data class SkinState(
    val next: Slot,
    val steps: List<RoutineStep>,
    /** Newest first. */
    val logs: List<LoggedSlot>,
    val checks: List<SkinCheck>,
    val hair: List<HairLog>,
    val restUntil: LocalDate?,
    val today: LocalDate,
) {
    private val uses = logs.flatMap { slot -> slot.products.map { Use(it.productId, LocalDate.parse(slot.log.date)) } }

    /** Before sleep belongs to the day that After waking started; anything else belongs to today. */
    fun dateFor(slot: Slot): LocalDate {
        val last = logs.firstOrNull()?.log
        return if (slot == Slot.SLEEP && last?.slot == Slot.WAKE && next == Slot.SLEEP) LocalDate.parse(last.date) else today
    }

    /** The entry [slot] already has for its day. Before sleep is still open for as long as it's what comes next. */
    fun logged(slot: Slot): LoggedSlot? =
        if (slot == Slot.SLEEP && next == Slot.SLEEP) null else dateFor(slot).toString().let { day -> logs.firstOrNull { it.log.slot == slot && it.log.date == day } }

    /** Nothing is left to log until tomorrow. */
    val finished get() = logged(next) != null

    fun plan(slot: Slot, choices: Map<String, Boolean> = emptyMap()): List<PlannedStep> =
        planSlot(steps.filter { it.slot == slot }, uses, dateFor(slot), restUntil, choices)

    fun notes(slot: Slot, plan: List<PlannedStep>): List<String> {
        val retinoids = steps.filter { it.active == Active.RETINOID }.map { it.productId }.toSet()
        val lastSleep = logs.firstOrNull()?.takeIf { it.log.slot == Slot.SLEEP && LocalDate.parse(it.log.date) >= today.minusDays(2) }
        return skinNotes(slot, plan, lastSleep?.products.orEmpty().any { it.productId in retinoids })
    }
}

class SkinRepository(private val db: TrackerDatabase, private val clock: Clock = Clock.systemDefaultZone()) {
    private val dao = db.skin()

    private fun today() = LocalDate.now(clock)
    private fun newId() = UUID.randomUUID().toString()
    private fun stamps() = clock.millis().let { Stamps(it, it) }
    private fun Stamps.touched() = copy(updatedAt = clock.millis())
    private fun Stamps.deleted() = clock.millis().let { copy(updatedAt = it, deletedAt = it) }

    val products: Flow<List<SkinProduct>> = dao.products()
    val steps: Flow<List<SkinStepRow>> = dao.steps()

    /** Notices a new day while the app stays open. */
    private val time = flow { while (true) { emit(today() to clock.millis() / STALE_CHECK); delay(60_000) } }.distinctUntilChanged()

    private val logged = combine(dao.logs(), dao.uses()) { logs, uses ->
        val byLog = uses.groupBy { it.logId }
        logs.map { LoggedSlot(it, byLog[it.id].orEmpty()) }
    }

    val state: Flow<SkinState> = combine(combine(dao.steps(), logged, ::Pair), dao.checks(), dao.hair(), time) { (rows, logs), checks, hair, (today, _) ->
        val last = logs.firstOrNull()?.log
        // After a day and a half without a log, a sleep has clearly been missed, so start a new day.
        val awake = last?.slot == Slot.WAKE && clock.millis() - last.loggedAt < 36 * HOUR
        SkinState(
            next = if (awake) Slot.SLEEP else Slot.WAKE,
            steps = rows.map { it.toStep() },
            logs = logs, checks = checks, hair = hair,
            // Skin that burns or peels gets only the gentle products, for this day and the next two.
            restUntil = checks.filter { it.irritation == 2 }.maxOfOrNull { LocalDate.parse(it.date) }?.plusDays(2)?.takeIf { it >= today },
            today = today,
        )
    }

    private fun SkinStepRow.toStep() = RoutineStep(
        item.id, item.productId, name, item.slot, item.area, item.detail, kind, active, item.optional,
        item.perWeek, item.laterPerWeek, item.laterFrom?.let(LocalDate::parse), item.rotate,
    )

    /**
     * Logs a slot with the products really used. Everything switched on means Done, otherwise Partly done.
     * A slot has one entry a day, so when it is already logged this adds nothing and returns null. [again] is for a day with two sleeps.
     */
    suspend fun log(slot: Slot, choices: Map<String, Boolean> = emptyMap(), note: String = "", skipped: Boolean = false, again: Boolean = false): String? = db.withTransaction {
        val state = state.first()
        val now = clock.millis()
        val doubleTap = state.logs.firstOrNull()?.log?.let { it.slot == slot && now - it.loggedAt < 1_000 } ?: false
        if (doubleTap || !again && state.logged(slot) != null) return@withTransaction null
        val date = state.dateFor(slot).toString()
        // After waking, filled in just after Before sleep, goes in front of it. Otherwise the app would ask for that sleep a second time.
        val sleep = state.logs.firstOrNull { it.log.slot == Slot.SLEEP && it.log.date == date }?.log?.takeIf { slot == Slot.WAKE && !again && now - it.loggedAt < 3 * HOUR }
        val plan = state.plan(slot, choices)
        val used = if (skipped) emptyList() else plan.filter { it.on }
        val usual = state.plan(slot)
        val status = when {
            used.isEmpty() -> SkinStatus.SKIPPED
            usual.any { it.on && !it.step.optional && used.none { u -> u.step.id == it.step.id || u.step.rotate != null && u.step.rotate == it.step.rotate } } &&
                used.size < usual.count { it.on } -> SkinStatus.PARTLY
            else -> SkinStatus.DONE
        }
        val id = newId()
        dao.addLogs(listOf(SkinLog(id, date, slot, status, note.trim(), sleep?.let { it.loggedAt - 1 } ?: now, stamps())))
        dao.addUses(used.map { SkinUse(newId(), id, it.step.productId, it.step.name) })
        id
    }

    /** For the widget: a second tap on a screen that has not refreshed yet must not log the following slot too. */
    suspend fun logFromWidget(slot: Slot, skipped: Boolean) = db.withTransaction {
        val state = state.first()
        val last = state.logs.firstOrNull()?.log
        if (state.next == slot && (last == null || clock.millis() - last.loggedAt > 5_000)) log(slot, skipped = skipped)
    }

    suspend fun editLog(id: String, date: LocalDate, status: SkinStatus, note: String) = db.withTransaction {
        dao.log(id)?.let { dao.update(it.copy(date = date.toString(), status = status, note = note.trim(), stamps = it.stamps.touched())) }
    }

    suspend fun deleteLog(id: String) = db.withTransaction { dao.log(id)?.let { dao.update(it.copy(stamps = it.stamps.deleted())) } }

    /** Once a day. */
    suspend fun logHair() = db.withTransaction { if (dao.hair().first().none { it.date == today().toString() }) dao.add(HairLog(newId(), today().toString(), clock.millis(), stamps())) }

    suspend fun deleteHair(id: String) = db.withTransaction { dao.hair(id)?.let { dao.update(it.copy(stamps = it.stamps.deleted())) } }

    /** One check-in a day; a second one replaces the first. */
    suspend fun check(dryness: Int, oiliness: Int, irritation: Int, breakouts: Int, note: String = "") = db.withTransaction {
        val old = dao.checkOn(today().toString())
        if (old == null) dao.add(SkinCheck(newId(), today().toString(), dryness, oiliness, irritation, breakouts, note.trim(), stamps()))
        else dao.update(old.copy(dryness = dryness, oiliness = oiliness, irritation = irritation, breakouts = breakouts, note = note.trim(), stamps = old.stamps.touched()))
    }

    /** An empty id adds a product. */
    suspend fun saveProduct(product: SkinProduct): String = db.withTransaction {
        val old = dao.product(product.id)
        if (old == null) newId().also { dao.addProducts(listOf(product.copy(id = it, stamps = stamps()))) }
        else product.id.also { dao.update(product.copy(stamps = old.stamps.touched())) }
    }

    suspend fun deleteProduct(id: String) = db.withTransaction {
        dao.steps().first().filter { it.item.productId == id }.forEach { deleteStep(it.item.id) }
        dao.product(id)?.let { dao.update(it.copy(stamps = it.stamps.deleted())) }
    }

    suspend fun addStep(productId: String, slot: Slot, area: Area) = db.withTransaction {
        val rows = dao.steps().first().filter { it.item.slot == slot }
        if (rows.none { it.item.productId == productId && it.item.area == area }) {
            // Retinoids and acids start slowly: once a week until the user says otherwise.
            val strong = dao.product(productId)!!.active in setOf(Active.RETINOID, Active.EXFOLIATING_ACID)
            val position = (rows.maxOfOrNull { it.item.position } ?: -1) + 1
            dao.addSteps(listOf(SkinStep(newId(), productId, slot, area, "", position, false, if (strong) 1 else null, null, null, null, stamps())))
        }
    }

    /** Changing how often clears a planned later change, which would otherwise override the new choice. */
    suspend fun editStep(id: String, perWeek: Int?, optional: Boolean) = db.withTransaction {
        dao.step(id)?.let {
            val same = it.perWeek == perWeek
            dao.update(it.copy(perWeek = perWeek, laterPerWeek = it.laterPerWeek.takeIf { same }, laterFrom = it.laterFrom.takeIf { same }, optional = optional, stamps = it.stamps.touched()))
        }
    }

    suspend fun moveStep(id: String, by: Int) = db.withTransaction {
        val step = dao.step(id) ?: return@withTransaction
        val all = dao.steps().first().map { it.item }.filter { it.slot == step.slot }.toMutableList()
        val from = all.indexOfFirst { it.id == id }
        if (from < 0 || from + by !in all.indices) return@withTransaction
        all.add(from + by, all.removeAt(from))
        all.forEachIndexed { i, it -> if (it.position != i) dao.update(it.copy(position = i, stamps = it.stamps.touched())) }
    }

    suspend fun deleteStep(id: String) = db.withTransaction { dao.step(id)?.let { dao.update(it.copy(stamps = it.stamps.deleted())) } }

    suspend fun loadStartingData() = db.withTransaction { if (dao.productCount() == 0) StartingSkin.load(dao, clock.millis(), clock.zone) }

    private companion object {
        const val HOUR = 3_600_000L
        const val STALE_CHECK = HOUR
    }
}
