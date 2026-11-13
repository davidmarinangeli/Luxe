package com.luxe.companion.kiosk

import android.app.Activity
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.abs
import kotlin.math.log10

/**
 * Screen brightness for the dock, from the ambient light sensor (LTR579 on the Mi A2 Lite).
 * The window brightness overrides the system slider while the app is in front.
 *
 * Window brightness is linear in backlight steps (0..255 on this panel). Curves, on
 * t = log10(lux + 1) / 3, so 0 lux → 0, ~30 lux (evening lamp) → .5, 1000 lux → 1:
 * - in use: 0.40 → 1.00 (102 → 255 steps): always clearly bright, full sun-proof by day;
 * - shelf:  0.03 → 0.30 (8 → 77 steps): a faint clock in the dark, readable by day.
 */
class DockLight(private val activity: Activity) : SensorEventListener {
    private val sm = activity.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val sensor: Sensor? = sm.getDefaultSensor(Sensor.TYPE_LIGHT)

    /** Smoothed lux; starts as a dim room until the first reading arrives. */
    var lux = 30f
        private set
    private var hasReading = false
    var shelf = false
        set(value) {
            field = value
            apply(force = true)
        }
    private var applied = -1f

    fun start() {
        sensor?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL) }
        apply(force = true)
    }

    fun stop() = sm.unregisterListener(this)

    override fun onSensorChanged(e: SensorEvent) {
        val v = e.values[0].coerceAtLeast(0f)
        // Fast when it gets brighter (lights on), slow when it gets darker (a hand passing by).
        lux = if (!hasReading) v else lux + (v - lux) * (if (v > lux) .5f else .15f)
        hasReading = true
        apply(force = false)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    fun target(): Float {
        val t = (log10(lux + 1f) / 3f).coerceIn(0f, 1f)
        return if (shelf) .03f + (.30f - .03f) * t else .40f + (1f - .40f) * t
    }

    private fun apply(force: Boolean) {
        val b = target()
        if (!force && abs(b - applied) < .02f) return
        applied = b
        val lp = activity.window.attributes
        lp.screenBrightness = b
        activity.window.attributes = lp
    }
}
