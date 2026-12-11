package com.luxe.companion.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.ColorDrawable
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.luxe.companion.data.machine.MachineFacts
import com.luxe.companion.ui.components.DrinkGlass
import com.luxe.companion.ui.components.glassOf
import com.luxe.companion.ui.theme.LuxeTheme
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Big transparent renders of the drink glasses, for design canvases. Only with -Pshots. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [29], qualifiers = "w400dp-h400dp-xhdpi")
class GlassRender {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val out = System.getProperty("luxe.shots")?.let { File(it, "glass") }

    @Test fun glasses() {
        assumeTrue(out != null)
        out!!.mkdirs()
        var id by mutableStateOf("recipe_cafe_au_lait")
        rule.runOnUiThread { rule.activity.window.setBackgroundDrawable(ColorDrawable(0)) }
        rule.mainClock.autoAdvance = false
        rule.setContent {
            LuxeTheme(false) {
                Box(Modifier.size(400.dp), contentAlignment = Alignment.BottomCenter) {
                    androidx.compose.runtime.key(id) {
                        val spec = glassOf(MachineFacts.drink(id)!!)
                        val scale = minOf(300f / spec.h, 300f / spec.outerW)
                        DrinkGlass(spec, scale, Modifier.padding(bottom = 30.dp), pour = false)
                    }
                }
            }
        }
        for (d in listOf("recipe_cafe_au_lait", "recipe_flat_white", "recipe_cappuccino", "recipe_latte", "recipe_cold_brew_foam", "recipe_hot_cocoa", "cr_matcha_cloud", "cr_brown_sugar", "filter_classic", "espresso_single")) {
            id = d
            androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
            repeat(20) { Thread.sleep(40); rule.mainClock.advanceTimeByFrame() }
            rule.mainClock.advanceTimeBy(1200)
            val view = rule.activity.window.decorView
            val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            bmp.eraseColor(0)
            rule.runOnUiThread { view.draw(Canvas(bmp)) }
            File(out, "$d.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
