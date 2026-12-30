package com.luxe.companion.kiosk

import android.app.Activity
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.provider.Settings
import android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
import kotlin.math.abs
import kotlin.math.log10

/**
 * Screen brightness for the dock, from the ambient light sensor (LTR579 on the Mi A2 Lite).
 *
 * Only the dock (device owner: no status bar, so no slider to reach) is driven all the time: a window brightness overrides
 * the system slider for as long as the app is in front. Any other phone keeps the brightness its owner set, slider and
 * adaptive brightness included; there only the shelf dims, never above that brightness, and the first touch gives it back.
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
    private var applied = Float.NaN
    private var dock = Kiosk.isOwner(activity)

    fun start() {
        dock = Kiosk.isOwner(activity)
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

    /** What the window asks for; `BRIGHTNESS_OVERRIDE_NONE` leaves the screen to the phone. */
    fun target(): Float {
        val t = (log10(lux + 1f) / 3f).coerceIn(0f, 1f)
        val dimmed = .03f + (.30f - .03f) * t
        return when {
            dock -> if (shelf) dimmed else .40f + (1f - .40f) * t
            shelf -> minOf(dimmed, own())
            else -> BRIGHTNESS_OVERRIDE_NONE
        }
    }

    /** The phone's own brightness, 0..1. Some makers count past 255: then it only reads as "bright", and the shelf dims as usual. */
    private fun own(): Float =
        (Settings.System.getInt(activity.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 255) / 255f).coerceIn(.01f, 1f)

    private fun apply(force: Boolean) {
        val b = target()
        if (!force && abs(b - applied) < .02f) return
        applied = b
        val lp = activity.window.attributes
        lp.screenBrightness = b
        activity.window.attributes = lp
    }
}
