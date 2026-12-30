package com.luxe.companion.kiosk

import android.app.Application
import android.content.Intent
import android.os.BatteryManager
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The battery on the shelf (issue #63): there at once, and it follows the phone. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29], application = Application::class)
class BatteryTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun reading(level: Int, scale: Int = 100, plugged: Int = 0) = Intent(Intent.ACTION_BATTERY_CHANGED)
        .putExtra(BatteryManager.EXTRA_LEVEL, level).putExtra(BatteryManager.EXTRA_SCALE, scale).putExtra(BatteryManager.EXTRA_PLUGGED, plugged)

    @Test fun `the level is counted against the phone's own scale`() {
        assertEquals(Battery(78, false), Battery.of(reading(78)))
        assertEquals(Battery(50, true), Battery.of(reading(100, 200, BatteryManager.BATTERY_PLUGGED_USB)))
    }

    @Test fun `a phone that does not say shows nothing`() {
        assertNull(Battery.of(null))
        assertNull(Battery.of(Intent(Intent.ACTION_BATTERY_CHANGED)))
        assertNull(Battery.of(reading(50, 0)))
    }

    @Suppress("DEPRECATION")
    @Test fun `it is there at once and follows the phone`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        app.sendStickyBroadcast(reading(80, plugged = BatteryManager.BATTERY_PLUGGED_AC))
        var seen: Battery? = null
        rule.setContent { seen = rememberBattery() }
        rule.waitForIdle()
        assertEquals(Battery(80, true), seen)
        app.sendStickyBroadcast(reading(79))
        rule.waitForIdle()
        assertEquals(Battery(79, false), seen)
    }
}
