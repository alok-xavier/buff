package com.personal.tracker.data

import java.time.LocalDate
import java.time.ZoneId

/** An invented routine that needs every rule: products that take turns, one limited to some nights, and a pair that can't share a night. */
object StartingSkin {
    private class P(val key: String, val name: String, val kind: ProductKind, val active: Active = Active.NONE)

    private val products = listOf(
        P("cleanser", "Cleanser", ProductKind.CLEANSER),
        P("niacinamide", "Niacinamide", ProductKind.TREATMENT, Active.NIACINAMIDE),
        P("vitamin-c", "Vitamin C", ProductKind.TREATMENT, Active.VITAMIN_C),
        P("moisturiser", "Moisturiser", ProductKind.MOISTURISER),
        P("sunscreen", "Sunscreen", ProductKind.SUNSCREEN),
        P("retinal", "Retinal", ProductKind.TREATMENT, Active.RETINOID),
        P("azelaic", "Azelaic acid", ProductKind.TREATMENT, Active.AZELAIC),
        P("hand-cream", "Hand cream", ProductKind.MOISTURISER),
    )

    fun productId(key: String) = "start-skin-$key"

    suspend fun load(dao: SkinDao, now: Long, zone: ZoneId) {
        val stamps = Stamps(now, now)
        fun step(key: String, slot: Slot, position: Int, area: Area = Area.FACE, detail: String = "", optional: Boolean = false, perWeek: Int? = null, rotate: String? = null) =
            SkinStep("start-step-${slot.name.lowercase()}-$key", productId(key), slot, area, detail, position, optional, perWeek, null, null, rotate, stamps)
        dao.addProducts(products.map { SkinProduct(productId(it.key), it.name, "", it.kind, it.active, "", "", null, null, stamps) })
        dao.addSteps(
            listOf(
                step("cleanser", Slot.WAKE, 0),
                step("niacinamide", Slot.WAKE, 1, rotate = "wake-serum"),
                step("vitamin-c", Slot.WAKE, 2, rotate = "wake-serum"),
                step("moisturiser", Slot.WAKE, 3, optional = true),
                step("sunscreen", Slot.WAKE, 4, detail = "Face, neck and hands"),
                step("cleanser", Slot.SLEEP, 0),
                step("retinal", Slot.SLEEP, 1, perWeek = 2),
                step("azelaic", Slot.SLEEP, 2),
                step("moisturiser", Slot.SLEEP, 3),
                step("hand-cream", Slot.SLEEP, 4, Area.HANDS),
            ),
        )
        val at = LocalDate.parse(LAST).atTime(22, 0).atZone(zone).toInstant().toEpochMilli()
        dao.addLogs(listOf(SkinLog("start-skinlog-$LAST", LAST, Slot.SLEEP, SkinStatus.DONE, "Sample entry", at, stamps)))
        dao.addUses(listOf(SkinUse("start-skinlog-$LAST-0", "start-skinlog-$LAST", productId("retinal"), "Retinal")))
    }

    private const val LAST = "2026-12-18"
}
