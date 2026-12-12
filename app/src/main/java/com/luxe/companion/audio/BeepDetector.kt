package com.luxe.companion.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10

/**
 * Hears the machine's beep. Measured on the owner's recordings (2026-12-12): a pure tone at 4065 Hz,
 * 35–45 dB over its neighbours at 3900 and 4250 Hz, about 0.46–0.5 s long. The grinder ends its dose with
 * one beep (it starts ~60 ms before the motor stops); the frother ends with three, 1 s apart. Grinder noise,
 * steam and voices are flat across those three frequencies, so the tone stands out even over them.
 *
 * Every [HOP] samples (40 ms) it runs Goertzel at the tone and at both neighbours. A frame is "tone" when
 * the tone is [RATIO_DB] over the louder neighbour and [RISE_DB] over the tone band's own floor (the quieter
 * fifth of the last 4 s heard without a beep). [ON_FRAMES] tone frames in a row start a beep; [OFF_FRAMES]
 * without end it. Beeps from [MIN_BEEP_S] to [MAX_BEEP_S] are reported with the samples where they began
 * and ended.
 */
class BeepDetector(
    private val rate: Int = PumpProbe.RATE,
    private val onBeep: (startSample: Long, endSample: Long) -> Unit,
) : MicDetector {
    private val tone = Goertzel(TONE_HZ, rate)
    private val low = Goertzel(TONE_HZ - SIDE_HZ, rate)
    private val high = Goertzel(TONE_HZ + SIDE_HZ, rate)
    private val hop = rate * HOP_MS / 1000
    private var count = 0
    private var total = 0L
    private val history = ArrayDeque<Double>()
    private var floor = Double.NaN
    private var beeping = false
    private var streak = 0
    private var start = 0L

    /** dB of the tone band over its floor in the last frame, for a live meter (read from any thread). */
    @Volatile var overFloor = 0.0
        private set

    /** Beeps heard so far (read from any thread). */
    @Volatile var beeps = 0
        private set

    override fun feed(buf: ShortArray, n: Int) {
        for (i in 0 until n) {
            val x = buf[i].toDouble()
            tone.add(x); low.add(x); high.add(x)
            total++
            if (++count == hop) {
                frame()
                count = 0
            }
        }
    }

    private fun frame() {
        val t = 10 * log10(tone.power() + 1)
        val side = 10 * log10(maxOf(low.power(), high.power()) + 1)
        tone.reset(); low.reset(); high.reset()
        if (!beeping) {
            history.addLast(t)
            if (history.size > FLOOR_FRAMES) history.removeFirst()
            floor = history.sorted()[history.size / 5]
        }
        overFloor = if (floor.isNaN()) 0.0 else t - floor
        val isTone = t - side > RATIO_DB && (floor.isNaN() || t - floor > RISE_DB)
        streak = if (isTone != beeping) streak + 1 else 0
        if (!beeping && streak >= ON_FRAMES) {
            beeping = true
            streak = 0
            start = total - ON_FRAMES * hop
        } else if (beeping && streak >= OFF_FRAMES) {
            beeping = false
            streak = 0
            val end = total - OFF_FRAMES * hop
            val s = (end - start).toDouble() / rate
            if (s in MIN_BEEP_S..MAX_BEEP_S) {
                beeps++
                onBeep(start, end)
            }
        }
    }

    /** Power of one frequency over the samples added since the last reset. */
    private class Goertzel(hz: Double, rate: Int) {
        private val k = 2 * cos(2 * PI * hz / rate)
        private var s1 = 0.0
        private var s2 = 0.0
        private var n = 0
        fun add(x: Double) {
            val s = x + k * s1 - s2
            s2 = s1
            s1 = s
            n++
        }
        fun power(): Double = if (n == 0) 0.0 else (s1 * s1 + s2 * s2 - k * s1 * s2) / n
        fun reset() { s1 = 0.0; s2 = 0.0; n = 0 }
    }

    companion object {
        const val TONE_HZ = 4065.0
        const val SIDE_HZ = 165.0
        const val HOP_MS = 40
        const val RATIO_DB = 20.0
        const val RISE_DB = 15.0
        const val ON_FRAMES = 3
        const val OFF_FRAMES = 2
        /** The room's floor at the tone: the quieter fifth of the last 4 s. */
        private const val FLOOR_FRAMES = 100
        const val MIN_BEEP_S = 0.2
        const val MAX_BEEP_S = 1.5
        /** The frother's end: three beeps, about a second apart. */
        const val FROTH_END_BEEPS = 3
    }
}
