package com.luxe.companion.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos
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

    /** Hiss through a one-pole filter: its RMS frequency is [hz], like a grinder on a phone that hears less treble. */
    private fun dulled(seconds: Double, amp: Int, hz: Double): ShortArray {
        val keep = cos(2 * PI * hz / rate)
        var y = 0.0
        return ShortArray((seconds * rate).toInt()) { y = keep * y + (1 - keep) * rnd.nextInt(-amp, amp + 1); y.toInt().toShort() }
    }

    @Test fun aGrindOnAPhoneWithLessTrebleIsHeardFromItsStart() {
        // Issue #24: a real grind is 1.6-2.9 kHz on the dock; a duller phone puts all of it under the 2 kHz gate.
        val e = run(noise(3.0, 60), dulled(8.0, 20000, 1700.0), noise(3.0, 60))
        assertEquals(listOf(true, false), e.map { it.first })
        assertEquals(3.0, e[0].second, .4)
        assertEquals(11.0, e[1].second, .6)
    }

    @Test fun aDullNoiseMustBeLevelForTwoSeconds() {
        // Too short, then coming and going: neither is a grinder.
        assertTrue(run(noise(3.0, 60), dulled(1.3, 20000, 1700.0), noise(3.0, 60)).none { it.first })
        val swell = Array(12) { dulled(.4, if (it % 2 == 0) 20000 else 6000, 1700.0) }
        assertTrue(run(noise(3.0, 60), *swell, noise(2.0, 60)).none { it.first })
    }

    @Test fun aGrinderAlreadyRunningIsReportedWhenItStops() {
        // Issue #24: the step opened late, so the grinder is the floor and nothing rises over it.
        for (hz in listOf(1700.0, 3000.0)) for (room in listOf(0.0, .5)) {
            val e = run(noise(room, 60), dulled(6.0, 20000, hz), noise(4.0, 60))
            assertEquals("$hz Hz after $room s", listOf(true, false), e.map { it.first })
            assertEquals(room, e[0].second, .5)
            assertEquals(room + 6.0, e[1].second, .3)
        }
    }

    @Test fun aSecondGrindAfterALateStartIsHeardToo() {
        val e = run(noise(5.0, 6000), noise(4.0, 60), noise(5.0, 6000), noise(3.0, 60))
        assertEquals(listOf(true, false, true, false), e.map { it.first })
        assertEquals(9.0, e[2].second, .3)
    }

    @Test fun aRoomThatStaysOrStopsLateIsNotAGrind() {
        // A fan that never stops, one that stops after half a minute, a hum of voices that stops, a noise under 2 s.
        assertTrue(run(noise(40.0, 6000)).isEmpty())
        assertTrue(run(noise(33.0, 6000), noise(3.0, 60)).isEmpty())
        assertTrue(run(dulled(6.0, 20000, 700.0), noise(3.0, 60)).isEmpty())
        assertTrue(run(noise(1.2, 6000), noise(6.0, 60)).isEmpty())
    }

    @Test fun aMissIsKeptWithItsReason() {
        // Issue #24: a loud steady sound that fails the treble gate is logged as "dull", with no start.
        val mid = ShortArray(6 * rate) { i -> (5000 * sin(2 * PI * 700 * i / rate) + rnd.nextInt(-60, 61)).toInt().toShort() }
        val d = GrindDetector { _, _ -> }
        listOf(noise(3.0, 60), mid, noise(2.0, 60)).forEach { p -> p.toList().chunked(rate / 10).forEach { c -> d.feed(c.toShortArray(), c.size) } }
        assertEquals(1, d.misses.size)
        val m = d.misses[0]
        assertEquals(3.0, m.startSample / rate.toDouble(), .3)
        assertTrue((m.reasons["dull"] ?: 0) > 40)
        assertTrue(!m.thenOn && m.maxOver > GrindDetector.RISE_DB)
    }

    @Test fun aGrindsBuildUpIsMarkedAsThenOn() {
        val d = GrindDetector { _, _ -> }
        listOf(noise(3.0, 60), noise(8.0, 6000), noise(3.0, 60)).forEach { p -> p.toList().chunked(rate / 10).forEach { c -> d.feed(c.toShortArray(), c.size) } }
        assertTrue(d.misses.all { it.thenOn })
        assertEquals(1, d.floorsAtOn.size)
    }

    @Test fun rmsFrequencyOfATone() {
        val f = 2500.0
        val x = DoubleArray(rate) { 1000 * sin(2 * PI * f * it / rate) }
        val d = (1 until rate).sumOf { (x[it] - x[it - 1]).let { v -> v * v } }
        val e = (1 until rate).sumOf { x[it] * x[it] }
        assertEquals(f, GrindDetector.rmsHz(d, e), 20.0)
    }
}
