package com.luxe.companion.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Test

/** The picture goes with the sentence: the same table as in web/src/guidesteps.test.ts. */
class GuidePicsTest {
    private fun of(k: String, milky: Boolean = false) = picsOf(k, froth = false, jug = false, milky = milky)

    @Test
    fun aButtonIsShownWhereItIsNamed() {
        assertEquals(listOf(Pic.SIZE), of("gs_filter_size"))
        assertEquals(listOf(Pic.DOTS), of("gs_filter_strength"))
        assertEquals(listOf(Pic.WHEEL, Pic.PANEL), of("gs_filter_grind"))
        assertEquals(listOf(Pic.TURN, Pic.START), of("gs_filter_brew"))
        assertEquals(listOf(Pic.START), of("gs_hw_go"))
    }

    @Test
    fun theJugPoursOnlyOnceThereIsMilkInIt() {
        assertEquals(listOf(Pic.POUR), of("cs_ice_milk"))
        assertEquals(listOf(Pic.POUR), of("rs_pour", milky = true))
        assertEquals(listOf(Pic.CUP), of("cs_chai_pour"))
        assertEquals(listOf(Pic.CUP), of("cs_af_glass"))
    }
}
