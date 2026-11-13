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
}
