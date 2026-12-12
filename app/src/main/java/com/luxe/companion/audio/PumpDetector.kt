package com.luxe.companion.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10

/**
 * Hears the machine's pump. The pump hums at the AC mains frequency (50 Hz in EU/UK, 60 Hz in US/CA),
 * about 40 dB above a quiet kitchen and still clear of a podcast playing next to it (tuned on recorded
 * shots, `tools/dock/audio/`). Voices and phone speakers carry almost nothing at 50–60 Hz.
 *
 * Every 100 ms it looks at the last 200 ms: power at [mainsHz] against its neighbours
 * ([mainsHz] ± 15 Hz, so broadband noise does not count) and against the room's own hum floor.
 * Three frames in a row switch it on or off. Events are reported with the sample where the change began.
 */
class PumpDetector(
    private val mainsHz: Double = DEFAULT_MAINS_HZ,
    private val onChange: (on: Boolean, sample: Long) -> Unit,
) : MicDetector {
    /** Ring buffer of the last WIN samples; [head] is the oldest. */
    private val window = ShortArray(WIN)
    private var head = 0
    private var filled = 0
    private var sinceHop = 0
    private var total = 0L
    private val hann = DoubleArray(WIN) { 0.5 - 0.5 * cos(2 * PI * it / (WIN - 1)) }
    private val history = ArrayDeque<Double>()
    private var floor = 0.0
    var on = false
        private set
    private var streak = 0

    /** dB of the 50 Hz hum over the room's floor in the last frame, for a live meter (read from any thread). */
    @Volatile var overFloor = 0.0
        private set

    /** Feed raw samples as they arrive from the microphone. */
    override fun feed(buf: ShortArray, n: Int) {
        for (i in 0 until n) {
            window[head] = buf[i]
            head = (head + 1) % WIN
            if (filled < WIN) filled++
            total++
            if (filled == WIN && ++sinceHop >= HOP) { sinceHop = 0; frame() }
        }
    }

    private fun frame() {
        val p = db(goertzel(mainsHz))
        val side = db((goertzel(mainsHz - SIDE_OFFSET_HZ) + goertzel(mainsHz + SIDE_OFFSET_HZ)) / 2)
        if (!on) {
            history.addLast(p)
            if (history.size > 100) history.removeFirst()
            floor = history.sorted()[history.size / 10]
        }
        overFloor = p - floor
        val loud = p > floor + RISE_DB && p - side > TONE_DB
        streak = if (loud != on) streak + 1 else 0
        if (streak >= FRAMES) {
            on = loud
            streak = 0
            // The change began about FRAMES hops before now, plus half a window.
            onChange(on, (total - FRAMES * HOP - WIN / 2).coerceAtLeast(0))
        }
    }

    private fun goertzel(f: Double): Double {
        val k = 2 * cos(2 * PI * f / PumpProbe.RATE)
        var s1 = 0.0
        var s2 = 0.0
        for (i in 0 until WIN) {
            val s0 = window[(head + i) % WIN] * hann[i] + k * s1 - s2
            s2 = s1
            s1 = s0
        }
        return s1 * s1 + s2 * s2 - k * s1 * s2
    }

    private fun db(v: Double) = 10 * log10(v + 1)

    companion object {
        const val DEFAULT_MAINS_HZ = 50.0
        private const val SIDE_OFFSET_HZ = 15.0
        private const val HOP = PumpProbe.RATE / 10
        private const val WIN = HOP * 2
        private const val FRAMES = 3
        /** Above the room's 50 Hz floor. The pump measured ~40 dB over it. */
        private const val RISE_DB = 18.0
        /** 50 Hz above its neighbours: a hum, not a thump or broadband noise. */
        private const val TONE_DB = 10.0
    }
}
