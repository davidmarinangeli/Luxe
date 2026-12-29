package com.luxe.companion.kiosk

import android.app.Activity
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.provider.Settings
import android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Only the dock's screen belongs to the app; on any other phone the brightness slider has the last word. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29], application = android.app.Application::class)
class DockLightTest {
    private val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
    private val window get() = activity.window.attributes.screenBrightness

    private fun phoneAt(steps: Int) = Settings.System.putInt(activity.contentResolver, Settings.System.SCREEN_BRIGHTNESS, steps)

    private fun makeDock() = shadowOf(activity.getSystemService(DevicePolicyManager::class.java))
        .setDeviceOwner(ComponentName(activity, DockAdminReceiver::class.java))

    @Test fun `a phone in use keeps its own brightness`() {
        DockLight(activity).start()
        assertEquals(BRIGHTNESS_OVERRIDE_NONE, window, 0f)
    }

    @Test fun `the shelf dims a phone and a touch gives its brightness back`() {
        phoneAt(200)
        val light = DockLight(activity).apply { start() }
        light.shelf = true
        assertTrue("shelf at $window", window in .03f.. .30f)
        light.shelf = false
        assertEquals(BRIGHTNESS_OVERRIDE_NONE, window, 0f)
    }

    @Test fun `the shelf is never brighter than the phone was`() {
        phoneAt(10)
        DockLight(activity).apply { start() }.shelf = true
        assertEquals(10 / 255f, window, .001f)
    }

    @Test fun `the dock still follows the room`() {
        makeDock()
        val light = DockLight(activity).apply { start() }
        assertTrue("in use at $window", window in .40f..1f)
        light.shelf = true
        assertTrue("shelf at $window", window in .03f.. .30f)
    }
}
