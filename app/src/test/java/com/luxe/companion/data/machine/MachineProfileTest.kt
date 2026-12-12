package com.luxe.companion.data.machine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MachineProfileTest {
    @Test fun essentialOmitsColdBrewSingleAndHotWater() {
        val p = MachineProfile(MachineModel.ES501, MachineRegion.EU_UK)
        assertFalse(p.hasSingleBasket)
        assertFalse(p.hasColdBrew)
        assertFalse(p.hasColdPressed)
        assertFalse(p.hasHotWater)
        assertFalse(p.hasIntegratedTamper)
        assertFalse(p.hasRistrettoLungo)
        assertEquals(setOf(Froth.THIN, Froth.THICK), p.frothPresets)
        assertEquals(50.0, p.mainsHz, 0.01)

        val espressoIds = MachineFacts.drinksIn(Category.ESPRESSO, p).map { it.id }
        assertFalse("espresso_single" in espressoIds)
        assertTrue("espresso_double" in espressoIds)
        assertFalse("ristretto_double" in espressoIds)

        val coldIds = MachineFacts.drinksIn(Category.COLD, p).map { it.id }
        assertTrue("filter_over_ice" in coldIds)
        assertFalse("filter_cold_brew" in coldIds)
        assertFalse("cold_pressed_double" in coldIds)
        assertEquals("espresso_double", MachineFacts.defaultDrink(p).id)
    }

    @Test fun premierEuVsUsDifferences() {
        val eu = MachineProfile(MachineModel.ES601, MachineRegion.EU_UK)
        assertTrue(eu.hasSingleBasket)
        assertTrue(eu.hasHotWater)
        assertTrue(eu.hasColdBrew)
        assertFalse(eu.hasIntegratedTamper)
        assertEquals(50.0, eu.mainsHz, 0.01)
        assertEquals(235, eu.jugMaxMl)

        val us = MachineProfile(MachineModel.ES601, MachineRegion.US_CA)
        assertFalse(us.hasSingleBasket)
        assertFalse(us.hasHotWater)
        assertEquals(60.0, us.mainsHz, 0.01)
        assertTrue(us.useOz)

        val usWithSingle = us.copy(singleBasketOverride = true)
        assertTrue(usWithSingle.hasSingleBasket)
    }

    @Test fun proSupportsLeverTamperRistrettoLungoExtraThickAndXlJug() {
        val pro = MachineProfile(MachineModel.ES701, MachineRegion.US_CA)
        assertTrue(pro.hasSingleBasket)
        assertTrue(pro.hasHotWater)
        assertTrue(pro.hasIntegratedTamper)
        assertTrue(pro.hasRistrettoLungo)
        assertTrue(Froth.EXTRA_THICK in pro.frothPresets)
        assertEquals(355, pro.jugMaxMl)
        assertEquals(60.0, pro.mainsHz, 0.01)

        val espressoIds = MachineFacts.drinksIn(Category.ESPRESSO, pro).map { it.id }
        assertTrue("ristretto_double" in espressoIds)
        assertTrue("lungo_double" in espressoIds)
    }

    @Test fun appPrefsDefaultsAndParsing() {
        val empty = emptyMap<String, String>()
        assertFalse(AppPrefs.audioProbeSaveOn(empty))
        assertTrue(AppPrefs.audioPumpOn(empty))
        assertTrue(AppPrefs.shelfOn(empty))
        assertEquals(10, AppPrefs.shelfMinutes(empty))

        val parsed = AppPrefs.profile(mapOf(AppPrefs.MODEL to "es701", AppPrefs.REGION to "us"))
        assertEquals(MachineModel.ES701, parsed.model)
        assertEquals(MachineRegion.US_CA, parsed.region)
    }
}
