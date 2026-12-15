package com.luxe.companion.data

import com.luxe.companion.data.db.ShotEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The owner's Doi Inthanon shots from the dock's log (2026-12-12 to 12-15): balanced at 15–20 s of main run,
 * which the community 25–30 s window called "too fast" every time. Once two balanced shots exist, the time is
 * judged against them.
 */
class CoachTrustTest {
    private fun shot(id: Long, total: Double, mainStart: Double?, y: Double?, taste: String?, bean: Long = 3, drink: String = "espresso_single", dose: Double? = null) =
        ShotEntity(
            id = id, atMillis = id * 1000, drinkId = drink, beanId = bean, grindUsed = 15, grindRec = 14, strengthDots = 2,
            brewTemp = "M", seconds = total, firstDripSeconds = null, yieldMl = y, taste = taste, mainStartS = mainStart, doseG = dose,
        )

    private val log = listOf(
        shot(29, 31.9, 16.4, 36.0, "sour"),
        shot(30, 31.9, 16.9, 33.0, "balanced"), // 15.0 s
        shot(31, 29.5, 11.2, 40.0, "sour"),
        shot(35, 36.6, 16.8, null, "balanced"), // 19.8 s
        shot(37, 30.7, 12.0, null, "balanced"), // 18.7 s
    )

    @Test fun noBandBeforeTwoBalancedShots() {
        assertNull(Coach.timeBand(log, 3, "espresso_single", before = 35_000))
        // Before the band exists the community window still applies: 15 s reads as fast.
        assertEquals(Level.LOW, Coach.read(shot(31, 29.5, 11.2, 40.0, "sour"), log).time)
    }

    @Test fun bandIsTheBalancedRangeWidened() {
        val b = Coach.timeBand(log, 3, "espresso_single")!!
        assertEquals(15.0 - Coach.BAND_MARGIN_S, b.start, 1e-6)
        assertEquals(19.8 + Coach.BAND_MARGIN_S, b.endInclusive, 1e-6)
    }

    @Test fun aShotLikeTheBalancedOnesIsOnTime() {
        val next = shot(38, 31.7, 12.0, 36.0, "bitter") // 19.7 s, as the balanced ones
        val r = Coach.read(next, log)
        assertEquals(Level.OK, r.time)
        assertEquals(15.0 - Coach.BAND_MARGIN_S, r.timeLow, 1e-6)
    }

    @Test fun otherCoffeesAndDrinksDoNotCount() {
        val other = log.map { it.copy(beanId = 2) }
        assertNull(Coach.timeBand(other, 3, "espresso_single"))
        assertNull(Coach.timeBand(log, 3, "espresso_double"))
    }

    @Test fun americanoHasNoTime() {
        val a = shot(36, 14.4, 0.0, 82.0, "balanced", drink = "americano_single")
        assertNull(Coach.read(a, log).time)
    }

    @Test fun ratioFromWeighedDoseElseNominal() {
        val weighed = Coach.read(shot(40, 31.0, 12.0, 34.0, "balanced", dose = 8.5), log)
        assertEquals(4.0, weighed.ratio!!, 1e-6)
        val nominal = Coach.read(shot(41, 31.0, 12.0, 36.0, "balanced"), log)
        assertEquals(4.0, nominal.ratio!!, 1e-6) // 36 / 9
    }
}
