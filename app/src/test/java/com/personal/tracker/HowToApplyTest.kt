package com.personal.tracker

import com.personal.tracker.data.Active
import com.personal.tracker.data.ProductKind
import com.personal.tracker.domain.howToApply
import org.junit.Assert.assertTrue
import org.junit.Test

class HowToApplyTest {
    @Test fun everyKindOfProductHasAdviceWithASource() {
        for (kind in ProductKind.entries) for (active in Active.entries) howToApply(kind, active).let { assertTrue("$kind $active", it.lines.isNotEmpty() && it.source.isNotEmpty()) }
    }

    @Test fun productsThatMakeSkinBurnSaySo() {
        for (active in listOf(Active.RETINOID, Active.EXFOLIATING_ACID)) assertTrue(howToApply(ProductKind.TREATMENT, active).lines.any { "sunscreen" in it })
    }
}
