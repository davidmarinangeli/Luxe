package com.luxe.scalelab

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Every screen as PNG: ./gradlew :scalelab:testDebugUnitTest -Pshots → scalelab/build/shots/. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h740dp-xhdpi", application = Application::class)
class LabShots {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val out = System.getProperty("luxe.shots")?.let { File(it) }

    @Test fun screens() {
        assumeTrue(out != null)
        out!!.mkdirs()
        fun d(n: String?, rssi: Int, vararg s: String) = Heard("AA:BB:CC:DD:EE:%02X".format(-rssi), n, rssi, s.toList(), true, 0)
        val live = LabState(Screen.TESTS, link = Link.READY, messages = 214)
        val all = listOf(
            "intro" to (LabState() to null),
            "blocked" to (LabState() to Blocked.LOCATION),
            "scan" to (LabState(Screen.SCAN, listOf(d("Kitchen Scale", -44, "fff0"), d("LE-Bose QC35", -58), d(null, -70), d("[TV] Samsung Soggiorno", -88))) to null),
            "zero" to (live to null),
            "minus" to (live.copy(step = 6, reading = -212.3) to null),
            "unit" to (live.copy(step = 7, reading = 212.3) to null),
            "pour" to (live.copy(step = 8, reading = 0.0) to null),
            "off" to (live.copy(step = 9, reading = 0.0) to null),
            "silent" to (live.copy(messages = 0, silent = true) to null),
            "lost" to (live.copy(step = 4, link = Link.LOST) to null),
            "end" to (LabState(Screen.END, link = Link.READY, messages = 1840, weighed = 9, solved = true) to null),
        )
        val shown = mutableStateOf(all.first())
        rule.setContent { key(shown.value.first) { LabApp(shown.value.second.first, shown.value.second.second, Actions()) } }
        for (s in all) {
            shown.value = s
            rule.waitForIdle()
            shot(s.first)
        }
        rule.onNodeWithText("Comandi avanzati").performClick()
        rule.waitForIdle()
        shot("end_advanced")
    }

    private fun shot(name: String) {
        val view = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { view.draw(Canvas(bmp)) }
        File(out, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
