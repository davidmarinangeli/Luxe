package com.luxe.companion.data.machine

import com.luxe.companion.R

/**
 * Community layer (ninja_luxe_es601eu_reddit_guide.md). Optional advice only:
 * the manual gives no shot-time targets, so anything from here must be shown
 * with a "community" label and must never override MachineFacts.
 */
object CommunityAdvice {
    /** Total shot time window in seconds, espresso only. */
    const val SHOT_MIN_S = 25
    const val SHOT_MAX_S = 30

    /** Community recipes (section 5 of the guide). Shown under their own "Community" pill. */
    private fun r(id: String, name: Int, froth: Froth?) = Drink(id, name, Category.COMMUNITY, DrinkKind.RECIPE, froth = froth)

    val RECIPES: List<Drink> = listOf(
        r("cr_matcha_cloud", R.string.drink_cr_matcha_cloud, Froth.COLD_FOAM),
        r("cr_matcha_hot", R.string.drink_cr_matcha_hot, Froth.STEAMED),
        r("cr_matcha_iced", R.string.drink_cr_matcha_iced, Froth.COLD_FOAM),
        r("cr_brown_sugar", R.string.drink_cr_brown_sugar, null),
        r("cr_sweet_cream", R.string.drink_cr_sweet_cream, Froth.COLD_FOAM),
        r("cr_ice_cubes", R.string.drink_cr_ice_cubes, null),
    )
}
