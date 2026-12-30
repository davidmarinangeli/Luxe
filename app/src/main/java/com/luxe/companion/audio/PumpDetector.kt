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
 *
 * A phone that cuts the bass (an iPhone's microphone may, everything under 200 Hz) loses that hum, but not the pump's
 * own overtones: every multiple of the mains frequency from the 4th to the 12th stands 15-45 dB over the room. So they
 * count too, odd and even ones together: a voice or a note has only a few of them. They start a run the hum does not
 * show, and hold one the hum shows badly. Tuned on 45 pump runs recorded on the dock (2026-12-30), whole and with the bass
 * cut away: `npm run replay:pump` in web/.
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
    /** Frames in a row in which the overtones alone would start a run. */
    private var toneStreak = 0
    /** Level of each overtone in the last 100 frames without a pump, and their floors. */
    private val toneHistory = ArrayDeque<DoubleArray>()
    private val toneFloor = DoubleArray(TONES)
    /** While on: the overtones' level, falling slowly, and the most the hum has stood over its floor. */
    private var toneLevel = 0.0
    private var humPeak = 0.0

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
        val hum = p > floor + RISE_DB && p - side > TONE_DB

        val tones = DoubleArray(TONES) { db(goertzel(mainsHz * (it + FIRST_TONE))) }
        if (!on) {
            toneHistory.addLast(tones)
            if (toneHistory.size > 100) toneHistory.removeFirst()
            for (i in 0 until TONES) toneFloor[i] = toneHistory.map { it[i] }.sorted()[toneHistory.size / 10]
        }
        var odd = 0
        var even = 0
        var held = 0
        for (i in 0 until TONES) {
            val f = mainsHz * (i + FIRST_TONE)
            val rise = tones[i] - toneFloor[i]
            if (rise <= HOLD_RISE_DB) continue
            val clear = tones[i] - db((goertzel(f - SIDE_OFFSET_HZ) + goertzel(f + SIDE_OFFSET_HZ)) / 2)
            if (clear > HOLD_CLEAR_DB) held++
            if (rise > OVER_RISE_DB && clear > OVER_CLEAR_DB) { if ((i + FIRST_TONE) % 2 == 1) odd++ else even++ }
        }
        val level = tones.average()
        val overtones = odd >= 2 && even >= 2
        overFloor = if (overtones || on && held >= HOLD_TONES) maxOf(p - floor, level - toneFloor.average()) else p - floor

        if (!on) {
            streak = if (hum) streak + 1 else 0
            toneStreak = if (overtones) toneStreak + 1 else 0
            if (streak < FRAMES && toneStreak < FRAMES) return
            humPeak = if (streak >= FRAMES) p - floor else 0.0
            toneLevel = level
        } else {
            val holding = held >= HOLD_TONES && level > toneLevel - FALL_DB
            if (holding) toneLevel = maxOf(toneLevel - DECAY_DB, level)
            humPeak = maxOf(humPeak, p - floor)
            // A hum this clear says by itself when the pump stops; the overtones ring on for a second.
            streak = if (hum || holding && humPeak < SURE_DB) 0 else streak + 1
            if (streak < FRAMES) return
        }
        on = !on
        streak = 0
        toneStreak = 0
        // The change began about FRAMES hops before now, plus half a window.
        onChange(on, (total - FRAMES * HOP - WIN / 2).coerceAtLeast(0))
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
        /** A hum that has stood this far over the floor decides alone when the run ends. */
        private const val SURE_DB = 33.0

        /** The overtones: 4 to 12 times the mains frequency (200-600 Hz in Europe). */
        private const val FIRST_TONE = 4
        private const val TONES = 9
        /** An overtone that starts a run: over its own floor, and over its neighbours. Two odd and two even ones do. */
        private const val OVER_RISE_DB = 12.0
        private const val OVER_CLEAR_DB = 8.0
        /** One that keeps a run going, and how many it takes. */
        private const val HOLD_RISE_DB = 9.0
        private const val HOLD_CLEAR_DB = 4.0
        private const val HOLD_TONES = 2
        /** The run is over once all of them together fall this far under their level, which itself sinks 1 dB a second. */
        private const val FALL_DB = 12.0
        private const val DECAY_DB = 0.1
    }
}
