package com.luxe.companion.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxe.companion.ui.screens.ShotCount
import com.luxe.companion.ui.theme.LocalLuxe
import com.luxe.companion.ui.theme.LuxeTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** The running seconds with their movement on: the tenths stand still while the seconds change (with -Pshots it also saves the frames). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [29], qualifiers = "w393dp-h200dp-mdpi")
class ShotCountTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun film(from: Double, to: Double, tag: String): List<Pair<Float, Float>> {
        rule.mainClock.autoAdvance = false
        var v by mutableStateOf(from)
        rule.setContent {
            LuxeTheme(true) { Box(Modifier.size(393.dp, 200.dp).background(LocalLuxe.current.bg0).padding(10.dp)) { ShotCount(v, 120.sp, LocalLuxe.current.ink, calm = false) } }
        }
        rule.mainClock.advanceTimeBy(1_000)
        val dir = System.getProperty("luxe.shots")?.let { File(it, "count").apply { mkdirs() } }
        val at = mutableListOf<Pair<Float, Float>>()
        var t = from
        var n = 0
        while (t < to) {
            t += .032
            v = kotlin.math.floor(t * 10 + 1e-6) / 10 + .001
            Snapshot.sendApplyNotifications()
            rule.mainClock.advanceTimeBy(32)
            val tenth = rule.onNodeWithText(".${kotlin.math.floor(v * 10).toInt() % 10} s").getUnclippedBoundsInRoot()
            at += tenth.left.value to tenth.top.value
            if (dir != null) {
                val view = rule.activity.window.decorView
                val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
                rule.runOnUiThread { view.draw(Canvas(bmp)) }
                File(dir, "${tag}_%03d.png".format(n)).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
            n++
        }
        return at
    }

    @Test fun `the tenths stand still while the seconds roll`() {
        val at = film(1.7, 3.5, "a")
        println("AT " + at)
        assertEquals(1, at.distinct().size)
    }

    @Test fun `a second figure comes in once`() {
        val at = film(9.7, 11.6, "b")
        println("AT " + at)
        assertEquals(2, at.map { it.first }.distinct().size)
        assertEquals(1, at.map { it.second }.distinct().size)
    }
}
