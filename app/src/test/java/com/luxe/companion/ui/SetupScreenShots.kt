package com.luxe.companion.ui

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.luxe.companion.ui.components.luxeBackground
import com.luxe.companion.ui.screens.SetupScreen
import com.luxe.companion.ui.theme.DarkSteel
import com.luxe.companion.ui.theme.LuxeTheme
import com.luxe.companion.ui.theme.NordicLight
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Renders every step of the first-time setup guide to PNG, both themes, at a few points of the
 * animation loop. Only with -Pshots: ./gradlew testDebugUnitTest -Pshots → app/build/shots/.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [29], qualifiers = "w829dp-h393dp-land-xhdpi")
class SetupScreenShots {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val out = System.getProperty("luxe.shots")?.let { File(it) }

    @Test fun allSteps() {
        assumeTrue(out != null)
        out!!.mkdirs()
        val lightState = androidx.compose.runtime.mutableStateOf(false)
        val stepState = mutableStep(0)
        val settings = mapOf("care.hd" to "2")
        rule.mainClock.autoAdvance = false
        rule.setContent {
            val light = lightState.value
            LuxeTheme(light) {
                androidx.compose.runtime.key(stepState.intValue, lightState.value) {
                    // The NavHost area: 829 dp minus the rail and paddings.
                    Box(Modifier.size(829.dp, 393.dp).luxeBackground(if (light) NordicLight else DarkSteel).padding(start = 82.dp, top = 16.dp, end = 20.dp, bottom = 16.dp)) {
                        SetupScreen(settings, { _, _ -> }, {}, {}, startAt = stepState.intValue)
                    }
                }
            }
        }
        for (light in listOf(false, true)) for (i in 0 until 13) {
            val theme = if (light) "light" else "dark"
            lightState.value = light
            stepState.intValue = i
            rule.mainClock.advanceTimeByFrame()
            var at = 0L
            for (ms in listOf(1600L, 3000L)) {
                rule.mainClock.advanceTimeBy(ms - at)
                at = ms
                val view = rule.activity.window.decorView
                val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
                rule.runOnUiThread { view.draw(android.graphics.Canvas(bmp)) }
                File(out, "setup_${theme}_%02d_%d.png".format(i, ms)).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
    }

    /** Frames of a few scenes for an animated preview: app/build/shots/motion/s{NN}_{frame}.png. */
    @Test fun motion() {
        assumeTrue(out != null)
        val dir = File(out, "motion").apply { mkdirs() }
        val stepState = mutableStep(0)
        rule.mainClock.autoAdvance = false
        rule.setContent {
            LuxeTheme(false) {
                androidx.compose.runtime.key(stepState.intValue) {
                    Box(Modifier.size(829.dp, 393.dp).luxeBackground(DarkSteel).padding(start = 82.dp, top = 16.dp, end = 20.dp, bottom = 16.dp)) {
                        SetupScreen(mapOf("care.hd" to "2"), { _, _ -> }, {}, {}, startAt = stepState.intValue)
                    }
                }
            }
        }
        for (i in listOf(0, 4, 8, 10, 11, 12)) {
            stepState.intValue = i
            rule.mainClock.advanceTimeByFrame()
            for (f in 0 until 45) {
                rule.mainClock.advanceTimeBy(100L)
                val view = rule.activity.window.decorView
                val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
                rule.runOnUiThread { view.draw(android.graphics.Canvas(bmp)) }
                File(dir, "s%02d_%02d.png".format(i, f)).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
    }

    private fun mutableStep(v: Int) = androidx.compose.runtime.mutableIntStateOf(v)
}
