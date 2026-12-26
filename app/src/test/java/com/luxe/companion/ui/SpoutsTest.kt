package com.luxe.companion.ui

import com.luxe.companion.data.machine.CommunityAdvice
import com.luxe.companion.data.machine.MachineFacts
import com.luxe.companion.ui.components.Spouts
import com.luxe.companion.ui.components.glassOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** The coffee leaves the two spouts of the picture (owner, 2026-12-26: it fell from the empty space between them) and lands in the glass. */
class SpoutsTest {
    @Test fun `streams start at the spouts and stay in every glass`() {
        val drinks = MachineFacts.DRINKS + CommunityAdvice.RECIPES
        assertTrue(drinks.size > 40)
        listOf(Spouts.Dock, Spouts.Upright).forEach { s ->
            // The openings sit left and right of the glass at the same distance.
            assertEquals(s.cx - s.left, s.right - s.cx, 2f)
            drinks.forEach { d ->
                val g = glassOf(d)
                listOf(s.left, s.right).forEach { x ->
                    val f = s.fall(g, x)
                    assertEquals(x, f.x, 0f)
                    assertTrue(d.id, s.y < s.floor - g.h * s.scale)
                    for (n in 0..50) {
                        val t = n / 50f
                        fun at(a: Float, b: Float, c: Float) = (1 - t) * (1 - t) * a + 2 * t * (1 - t) * b + t * t * c
                        val up = (s.floor - at(f.y, f.bend, f.end)) / s.scale
                        if (up <= g.h) assertTrue("${d.id} at $up", abs(at(f.x, f.x, f.inX) - s.cx) / s.scale < g.inside(up))
                    }
                }
            }
        }
    }
}
