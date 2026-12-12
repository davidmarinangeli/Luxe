package com.luxe.companion.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Runs the detector on the recorded shots in tools/dock/audio (git-ignored, so the test skips
 * when they are missing). Expected pump edges were read off the spectrogram, 2026-11-12.
 */
class PumpDetectorTest {
    private fun events(name: String): List<Pair<Boolean, Double>> {
        val f = File("../tools/dock/audio/$name.wav")
        assumeTrue("recording $name not present", f.exists())
        val bytes = f.readBytes()
        val pcm = ByteBuffer.wrap(bytes, 44, bytes.size - 44).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        val all = ShortArray(pcm.remaining()).also { pcm.get(it) }
        val out = mutableListOf<Pair<Boolean, Double>>()
        val d = PumpDetector { on, sample -> out += on to sample / 16000.0 }
        // Feed in the same 100 ms chunks the phone reads.
        var i = 0
        while (i < all.size) {
            val n = minOf(1600, all.size - i)
            d.feed(all.copyOfRange(i, i + n), n)
            i += n
        }
        println("$name: $out")
        return out
    }

    private fun check(name: String, expected: List<Double>) {
        val e = events(name)
        assertEquals("on/off count", expected.size, e.size)
        e.forEachIndexed { k, (on, t) ->
            assertEquals(k % 2 == 0, on)
            assertTrue("edge $k at $t, expected ${expected[k]}", kotlin.math.abs(t - expected[k]) < 0.4)
        }
    }

    @Test fun quietShot() = check("shot_1794517138240", listOf(9.8, 11.1, 20.1, 49.7))

    @Test fun podcastShot() = check("shot_1794519261147", listOf(22.6, 24.0, 32.4, 55.9))

    @Test fun synthetic60HzPumpDetected() {
        val rate = PumpProbe.RATE
        val out = mutableListOf<Pair<Boolean, Double>>()
        val d = PumpDetector(mainsHz = 60.0) { on, sample -> out += on to sample / rate.toDouble() }
        val totalSamples = rate * 6 // 2 s quiet, 2 s 60 Hz hum, 2 s quiet
        val all = ShortArray(totalSamples) { i ->
            val t = i / rate.toDouble()
            val noise = ((i * 1103515245 + 12345) ushr 16 and 0x1F) - 16
            val hum = if (t in 2.0..4.0) (8000.0 * kotlin.math.sin(2.0 * kotlin.math.PI * 60.0 * t)).toInt() else 0
            (noise + hum).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        var i = 0
        while (i < all.size) {
            val n = minOf(1600, all.size - i)
            d.feed(all.copyOfRange(i, i + n), n)
            i += n
        }
        assertEquals("expected one on + one off event", 2, out.size)
        assertTrue(out[0].first)
        assertTrue(!out[1].first)
        assertTrue("on near 2.0 s, got ${out[0].second}", kotlin.math.abs(out[0].second - 2.0) < 0.4)
        assertTrue("off near 4.0 s, got ${out[1].second}", kotlin.math.abs(out[1].second - 4.0) < 0.4)
    }
}
