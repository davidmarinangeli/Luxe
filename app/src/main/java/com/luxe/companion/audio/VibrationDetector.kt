package com.luxe.companion.audio

import kotlin.math.log10
import kotlin.math.sqrt

/**
 * Feels the machine's pump through the accelerometer. The dock phone stands on the machine, so the
 * vibratory pump shakes it: on the first two recorded shots (2026-12-15, Mi A2 Lite, BMI120 at 202 Hz)
 * vibration rose ~34–35 dB while the pump ran, as much as the mic's 50 Hz hum, in a quiet and a noisy
 * kitchen alike. It needs no permission and hears no voices.
 *
 * Every 100 ms (by the sensor's timestamps) it takes the spread (standard deviation) of the
 * acceleration's magnitude within that frame: gravity and slow tilts are constant over 100 ms and drop
 * out, and a jolt leaves nothing behind in the next frame (a running mean did: a knocked cup rang on
 * for half a second). In dB, it is compared with the room's floor (the quieter tenth of the last 10 s while off). [FRAMES] frames in
 * a row over [RISE_DB] switch it on; as many under it switch it off. Events carry the timestamp (ns,
 * the sensor's clock) where the change began. Thresholds are first guesses from those two shots:
 * replay recordings with `tools/dock/vibe_edges.py` before trusting it with the timer.
 */
class VibrationDetector(private val onChange: (on: Boolean, atNs: Long) -> Unit) {
    private var started = false
    private var frameStartNs = 0L
    private var sum = 0.0
    private var sumSq = 0.0
    private var count = 0
    private val history = ArrayDeque<Double>()
    private var floor = Double.NaN
    var on = false
        private set
    private var streak = 0

    /** dB of vibration over the floor in the last frame, for a meter (read from any thread). */
    @Volatile var overFloor = 0.0
        private set

    /** One accelerometer reading (m/s²) with its timestamp in ns. */
    fun feed(tNs: Long, x: Float, y: Float, z: Float) {
        // Offset by g so the sums stay small and the variance keeps its precision.
        val m = sqrt((x * x + y * y + z * z).toDouble()) - G
        if (!started) { started = true; frameStartNs = tNs }
        if (tNs - frameStartNs >= HOP_NS) {
            frame(tNs)
            frameStartNs = tNs
            sum = 0.0
            sumSq = 0.0
            count = 0
        }
        sum += m
        sumSq += m * m
        count++
    }

    private fun frame(tNs: Long) {
        if (count < 2) return
        val mean = sum / count
        val sd = sqrt((sumSq / count - mean * mean).coerceAtLeast(0.0))
        // dB of milli-g; +1e-3 keeps log10 finite on a perfectly still sensor.
        val db = 20 * log10(sd / G * 1000 + 1e-3)
        if (!on) {
            history.addLast(db)
            if (history.size > FLOOR_FRAMES) history.removeFirst()
            floor = history.sorted()[history.size / 10]
        }
        overFloor = db - floor
        // Until a second of quiet has been seen there is no floor to rise over.
        val loud = history.size >= MIN_FLOOR_FRAMES && db > floor + RISE_DB
        streak = if (loud != on) streak + 1 else 0
        if (streak >= FRAMES) {
            on = loud
            streak = 0
            // The change began about FRAMES hops before this frame's end.
            onChange(on, tNs - FRAMES * HOP_NS)
        }
    }

    companion object {
        private const val G = 9.80665
        private const val HOP_NS = 100_000_000L
        private const val FRAMES = 3
        private const val FLOOR_FRAMES = 100
        private const val MIN_FLOOR_FRAMES = 10
        /** Over the floor; the pump measured ~34 dB over it. */
        const val RISE_DB = 15.0
    }
}
