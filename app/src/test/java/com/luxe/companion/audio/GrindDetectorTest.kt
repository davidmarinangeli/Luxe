package com.luxe.companion.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/** The grinder detector on made-up sounds: real grinder recordings will replace these (grind_*.wav). */
class GrindDetectorTest {
    private val rate = PumpProbe.RATE
    private val rnd = Random(1)

    private fun noise(seconds: Double, amp: Int) = ShortArray((seconds * rate).toInt()) { rnd.nextInt(-amp, amp + 1).toShort() }

    private fun run(vararg parts: ShortArray): List<Pair<Boolean, Double>> {
        val events = mutableListOf<Pair<Boolean, Double>>()
        val d = GrindDetector { on, sample -> events += on to sample / rate.toDouble() }
        parts.forEach { p -> p.toList().chunked(rate / 10).forEach { c -> d.feed(c.toShortArray(), c.size) } }
        return events
    }

    @Test fun aSteadyGrindIsHeardStartAndEnd() {
        val e = run(noise(3.0, 60), noise(8.0, 6000), noise(3.0, 60))
        assertEquals(2, e.size)
        assertTrue(e[0].first && !e[1].first)
        assertEquals(3.0, e[0].second, .3)
        assertEquals(11.0, e[1].second, .6)
    }

    @Test fun speechThatComesAndGoesIsNot() {
        // Loud bursts four times a second, like syllables.
        val talk = ShortArray(6 * rate) { i -> if ((i / (rate / 8)) % 2 == 0) rnd.nextInt(-6000, 6001).toShort() else rnd.nextInt(-60, 61).toShort() }
        assertTrue(run(noise(3.0, 60), talk, noise(2.0, 60)).none { it.first })
    }

    @Test fun thePumpHumIsNot() {
        val hum = ShortArray(8 * rate) { i -> (5000 * sin(2 * PI * 50 * i / rate) + rnd.nextInt(-60, 61)).toInt().toShort() }
        assertTrue(run(noise(3.0, 60), hum, noise(2.0, 60)).none { it.first })
    }

    @Test fun aSteadyMidBandSoundIsNot() {
        // A podcast or a voice in a loud room: steady and loud, but centred near 700 Hz, not in the burrs' treble.
        val mid = ShortArray(6 * rate) { i -> (5000 * sin(2 * PI * 700 * i / rate) + rnd.nextInt(-60, 61)).toInt().toShort() }
        assertTrue(run(noise(3.0, 60), mid, noise(2.0, 60)).none { it.first })
    }

    @Test fun rmsFrequencyOfATone() {
        val f = 2500.0
        val x = DoubleArray(rate) { 1000 * sin(2 * PI * f * it / rate) }
        val d = (1 until rate).sumOf { (x[it] - x[it - 1]).let { v -> v * v } }
        val e = (1 until rate).sumOf { x[it] * x[it] }
        assertEquals(f, GrindDetector.rmsHz(d, e), 20.0)
    }
}
