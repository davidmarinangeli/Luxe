package com.luxe.companion.data

import com.luxe.companion.data.machine.CommunityAdvice
import com.luxe.companion.data.machine.MachineFacts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** My inventory: what the Menu hides and what the unlock view offers. */
class PantryTest {
    private fun d(id: String) = MachineFacts.drink(id)!!

    @Test fun absentKeysFallBackToMilkAndIce() {
        assertEquals(setOf(Ingredient.MILK, Ingredient.ICE), Pantry.have(emptyMap()))
        assertEquals(setOf(Ingredient.ICE), Pantry.have(mapOf("inv.milk" to "0")))
    }

    @Test fun anyMilkWillDo() {
        val oatOnly = Pantry.have(mapOf("inv.milk" to "0", "inv.oat" to "1"))
        assertTrue(Pantry.missing(d("recipe_cappuccino"), oatOnly).isEmpty())
        assertFalse(Pantry.missing(d("recipe_cappuccino"), emptySet()).isEmpty())
    }

    @Test fun mochaTakesSauceOrCocoa() {
        val have = setOf(Ingredient.MILK, Ingredient.COCOA)
        assertTrue(Pantry.missing(d("cr_mocha"), have).isEmpty())
    }

    @Test fun unlocksRankByDrinksAndSkipTwoAway() {
        val have = setOf(Ingredient.MILK, Ingredient.ICE)
        val drinks = MachineFacts.drinksIn(com.luxe.companion.data.machine.Category.RECIPES) + CommunityAdvice.RECIPES
        val u = Pantry.unlocks(drinks, have)
        assertTrue(u.zipWithNext().all { (a, b) -> a.second.size >= b.second.size })
        // Caramel macchiato needs vanilla AND caramel: two away, in neither list.
        assertTrue(u.none { (_, ds) -> ds.any { it.id == "cr_caramel_macchiato" } })
        assertTrue(u.any { (i, ds) -> i == Ingredient.TONIC && ds.map { it.id } == listOf("cr_espresso_tonic") })
    }

    @Test fun everyRecipeHasAKindAndSource() {
        for (r in CommunityAdvice.RECIPES + MachineFacts.drinksIn(com.luxe.companion.data.machine.Category.RECIPES)) {
            Pantry.kind(r); Pantry.source(r)
        }
        assertEquals(RecipeSource.MANUAL, Pantry.source(d("recipe_latte")))
        assertEquals(RecipeSource.NINJA, Pantry.source(d("cr_oatmeal_cookie")))
        assertEquals(MenuKind.NO_COFFEE, Pantry.kind(d("cr_london_fog")))
        // The machine's own drinks sit beside the recipes.
        assertEquals(MenuKind.ESPRESSO, Pantry.kind(d("americano_double")))
        assertEquals(MenuKind.ICED, Pantry.kind(d("filter_cold_brew")))
        assertEquals(MenuKind.FILTER, Pantry.kind(d("filter_classic")))
        assertEquals(MenuKind.FROTH, Pantry.kind(d("froth_thick")))
    }

    @Test fun finishedOffersTheStepsIngredient() {
        assertEquals(listOf(Ingredient.HONEY, Ingredient.CINNAMON), Pantry.usedAt(d("cr_honey_cinnamon"), 0).flatMap { it.alts.toList() })
    }

    private val recipes = MachineFacts.drinksIn(com.luxe.companion.data.machine.Category.RECIPES) + CommunityAdvice.RECIPES

    @Test fun menuStartsOnEveryRecipeUntilTheInventoryIsTouched() {
        assertTrue(Pantry.showAll(emptyMap()))
        assertFalse(Pantry.showAll(mapOf("inv.oat" to "1")))
        assertTrue(Pantry.showAll(mapOf("inv.oat" to "1", "menu.all" to "1")))
        assertFalse(Pantry.showAll(mapOf("menu.all" to "0")))
    }

    @Test fun groupsHoldEveryRecipeOnceTheNearestFirst() {
        val have = Pantry.have(emptyMap())
        val groups = Pantry.groups(recipes, have)
        assertEquals(recipes.map { it.id }.sorted(), groups.flatMap { it.second }.map { it.id }.sorted())
        for ((_, ds) in groups) assertTrue(ds.map { Pantry.missing(it, have).size }.zipWithNext().all { (a, b) -> a <= b })
        // Nothing of one's own yet: "Yours" (its New drink cell) waits at the end.
        assertEquals(MenuKind.MINE, groups.last().first)
    }
}
