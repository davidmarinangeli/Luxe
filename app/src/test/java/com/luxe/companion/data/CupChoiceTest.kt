package com.luxe.companion.data

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

/** The same cases as web/src/cupchoice.test.ts. */
class CupChoiceTest {
    private var kept: String? = null

    /** One opening of the app: what is stored stays. */
    private fun opening(see: Boolean = false): Boolean {
        val n = CupNudge()
        val due = n.due(kept) { kept = it }
        assertEquals(due, n.due(kept) { kept = it })
        if (due) n.said(false) { kept = it }
        assertEquals(false, n.due(kept) { kept = it })
        if (see) n.said(true) { kept = it }
        return due
    }

    @After fun clear() = CupChoice.sync(emptyMap())

    @Test fun `the cup says it can be tapped on the first, third and fifth opening, then no more`() =
        assertEquals(listOf(true, false, true, false, true, false, false, false, false), List(9) { opening() })

    @Test fun `never again once the cups were seen`() {
        assertEquals(listOf(true, false), listOf(opening(), opening(see = true)))
        assertEquals(List(4) { false }, List(4) { opening() })
    }

    @Test fun `a drink's own cup, then the one for every drink, then the glass`() {
        CupChoice.sync(mapOf("cup" to "drip", "cup.espresso_single" to "steel", "cup.recipe_latte" to "unknown", "theme" to "dark"))
        assertEquals(listOf(Cup.STEEL, Cup.DRIP, Cup.DRIP), listOf("espresso_single", "recipe_latte", "espresso_double").map(CupChoice::of))
        assertEquals(listOf("cup.espresso_single"), CupChoice.pick(null, Cup.PAPER))
        assertEquals(Cup.PAPER, CupChoice.of("espresso_single"))
        CupChoice.sync(emptyMap())
        assertEquals(Cup.GLASS, CupChoice.of("espresso_single"))
    }
}
