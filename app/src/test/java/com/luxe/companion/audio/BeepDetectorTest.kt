package com.luxe.companion.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * The owner's recordings of 2026-12-12 (tools/dock/audio, git-ignored: the test skips without them).
 * Beep starts read off the spectrogram: grinder 4.56 s (one), frother 94.4 / 95.4 / 96.4 s (three).
 */
class BeepDetectorTest {
    /** 16-bit mono PCM from a WAV, wherever its "data" chunk sits. */
    private fun pcm(f: File): ShortArray {
        val b = ByteBuffer.wrap(f.readBytes()).order(ByteOrder.LITTLE_ENDIAN)
        var p = 12
        while (p + 8 <= b.limit()) {
            val id = String(ByteArray(4) { b.get(p + it) })
            val len = b.getInt(p + 4)
            if (id == "data") {
                val s = ByteBuffer.wrap(b.array(), p + 8, len).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                return ShortArray(s.remaining()).also { s.get(it) }
            }
            p += 8 + len + (len and 1)
        }
        error("no data chunk in $f")
    }

    private fun run(all: ShortArray): List<Pair<Double, Double>> {
        val out = mutableListOf<Pair<Double, Double>>()
        val d = BeepDetector { a, b -> out += a / 16000.0 to b / 16000.0 }
        var i = 0
        while (i < all.size) {
            val n = minOf(1600, all.size - i)
            d.feed(all.copyOfRange(i, i + n), n)
            i += n
        }
        return out
    }

    private fun recording(name: String): List<Pair<Double, Double>> {
        val f = File("../tools/dock/audio/$name.wav")
        assumeTrue("recording $name not present", f.exists())
        return run(pcm(f)).also { println("$name: $it") }
    }

    private fun check(found: List<Pair<Double, Double>>, starts: List<Double>) {
        assertEquals("beeps $found", starts.size, found.size)
        found.zip(starts).forEach { (got, want) ->
            assertTrue("beep at ${got.first}, expected $want", abs(got.first - want) < 0.15)
        }
    }

    @Test fun grinderEndsWithOneBeep() = check(recording("beep_grind_1212"), listOf(4.56))

    @Test fun frotherEndsWithThreeBeeps() = check(recording("beep_froth_1212"), listOf(94.4, 95.4, 96.4))

    @Test fun syntheticToneInNoise() {
        val rnd = java.util.Random(7)
        val all = ShortArray(16000 * 4) { i ->
            val t = i / 16000.0
            val noise = rnd.nextGaussian() * 3000
            val beep = if (t in 2.0..2.5) 6000 * sin(2 * PI * 4065 * t) else 0.0
            (noise + beep).toInt().coerceIn(-32768, 32767).toShort()
        }
        check(run(all), listOf(2.0))
    }

    @Test fun noiseAloneIsQuiet() {
        val rnd = java.util.Random(3)
        val all = ShortArray(16000 * 6) { (rnd.nextGaussian() * 8000).toInt().coerceIn(-32768, 32767).toShort() }
        assertEquals(emptyList<Pair<Double, Double>>(), run(all))
    }
}
