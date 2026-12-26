package com.personal.tracker.domain

import com.personal.tracker.data.Active
import com.personal.tracker.data.ProductKind

/** How to put a product on, and who says so. */
data class HowTo(val lines: List<String>, val source: String)

private const val AAD = "American Academy of Dermatology"

/** General advice for the kind of product. The user's own label comes first, and the page says so. */
fun howToApply(kind: ProductKind, active: Active): HowTo = when (kind) {
    ProductKind.CLEANSER -> HowTo(listOf("Lukewarm water and your fingertips, no scrubbing.", "Pat dry gently."), "$AAD, and a dermatologist on Today.com")
    ProductKind.MOISTURISER -> HowTo(listOf("After treatments, so they reach the skin first."), AAD)
    ProductKind.SUNSCREEN -> HowTo(
        listOf("At least a teaspoon for your face: two lines, the length of your index and middle fingers.", "On dry skin, 15 minutes before you go out.", "Again every two hours outdoors, and after sweating."), AAD,
    )
    ProductKind.TREATMENT -> when (active) {
        // The advice is written for tretinoin, a stronger relative of retinal.
        Active.RETINOID -> HowTo(
            listOf(
                "Let your skin dry fully after washing.", "A pea-sized amount, in a thin layer.", "Keep it out of your eyes, the corners of your nose and your mouth, and off sunburned skin.",
                "Protect your skin from the sun by day, with sunscreen.",
            ), "MedlinePlus and dermatologists, for tretinoin, a stronger relative",
        )
        Active.EXFOLIATING_ACID -> HowTo(listOf("It makes skin burn more easily. Wear sunscreen there while you use it and for a week after you stop."), "FDA, on glycolic and similar acids")
        Active.AZELAIC -> HowTo(
            listOf("A thin layer on clean, dry skin.", "Mild stinging that passes is common. If it's strong or stays, stop and ask a pharmacist.", "Not on sore skin, or near your eyes, nostrils or mouth."), "UK patient leaflet for azelaic acid",
        )
        else -> HowTo(listOf("Straight after cleansing, before anything creamy."), AAD)
    }
}
