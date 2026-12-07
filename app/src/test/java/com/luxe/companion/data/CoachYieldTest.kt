package com.luxe.companion.data

import com.luxe.companion.data.db.ShotEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoachYieldTest {
    private fun shot(at: Long, y: Double?, drink: String = "espresso_single", dots: Int = 2) = ShotEntity(
        atMillis = at, drinkId = drink, beanId = 1, grindUsed = 12, grindRec = 12, strengthDots = dots,
        brewTemp = "M", seconds = 38.0, firstDripSeconds = null, yieldMl = y,
    )

    @Test fun noUsualBeforeThreeWeighedShots() {
        val h = listOf(shot(1, 27.0), shot(2, null), shot(3, 28.0))
        assertNull(Coach.usualYield(h, "espresso_single", 2))
    }

    @Test fun usualIsMedianOfSameDrinkAndStrength() {
        val h = listOf(shot(1, 27.0), shot(2, 29.0), shot(3, 28.0), shot(4, 40.0, dots = 1), shot(5, 45.0, drink = "espresso_double"))
        assertEquals(28.0, Coach.usualYield(h, "espresso_single", 2)!!, 1e-9)
    }

    @Test fun overPresetIsNotFlaggedWithoutUsual() {
        // The owner's single pours 27 g+ for a 22.5 ml preset: no warning on the first shots.
        val r = Coach.read(shot(10, 27.5))
        assertNull(r.yield)
        assertFalse(Coach.advise(shot(10, 27.5), Taste.SOUR, emptyList(), null, null, null).notes.contains(CoachNote.OVER_YIELD))
    }

    @Test fun wellUnderPresetIsFlaggedWithoutUsual() {
        assertEquals(Level.LOW, Coach.read(shot(10, 17.0)).yield)
    }

    @Test fun judgedAgainstUsualOnceKnown() {
        val h = listOf(shot(1, 27.0), shot(2, 28.0), shot(3, 27.5))
        assertEquals(Level.OK, Coach.read(shot(10, 28.0), h).yield)
        val high = Coach.read(shot(10, 33.0), h)
        assertEquals(Level.HIGH, high.yield)
        assertEquals(27.5, high.usualG!!, 1e-9)
        assertEquals(Level.LOW, Coach.read(shot(10, 22.5), h).yield)
    }

    @Test fun laterShotsDoNotCountForTheUsual() {
        val h = listOf(shot(1, 27.0), shot(20, 28.0), shot(30, 27.5))
        assertNull(Coach.read(shot(10, 28.0), h).usualG)
    }

    @Test fun swingsAroundOwnMedian() {
        assertTrue(Coach.yieldSwings(listOf(shot(4, 34.0), shot(3, 27.0), shot(2, 20.0))))
        assertFalse(Coach.yieldSwings(listOf(shot(4, 28.0), shot(3, 27.0), shot(2, 29.0))))
    }
}
