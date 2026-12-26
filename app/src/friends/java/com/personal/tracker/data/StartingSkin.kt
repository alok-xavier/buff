package com.personal.tracker.data

import java.time.ZoneId

/** A plain routine to begin with: nothing that could irritate skin, and no brands. */
object StartingSkin {
    private fun id(key: String) = "start-skin-$key"

    @Suppress("UNUSED_PARAMETER") // the debug edition needs the zone
    suspend fun load(dao: SkinDao, now: Long, zone: ZoneId) {
        val stamps = Stamps(now, now)
        fun product(key: String, name: String, kind: ProductKind) = SkinProduct(id(key), name, "", kind, Active.NONE, "", "", null, null, stamps)
        fun step(key: String, slot: Slot, position: Int, detail: String = "") =
            SkinStep("start-step-${slot.name.lowercase()}-$key", id(key), slot, Area.FACE, detail, position, false, null, null, null, null, stamps)
        dao.addProducts(listOf(product("cleanser", "Cleanser", ProductKind.CLEANSER), product("moisturiser", "Moisturiser", ProductKind.MOISTURISER), product("sunscreen", "Sunscreen", ProductKind.SUNSCREEN)))
        dao.addSteps(
            listOf(
                step("cleanser", Slot.WAKE, 0), step("moisturiser", Slot.WAKE, 1), step("sunscreen", Slot.WAKE, 2, "Face, neck and hands"),
                step("cleanser", Slot.SLEEP, 0), step("moisturiser", Slot.SLEEP, 1),
            ),
        )
    }
}
