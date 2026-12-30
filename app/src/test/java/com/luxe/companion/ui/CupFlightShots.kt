package com.luxe.companion.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.test.core.app.ApplicationProvider
import com.luxe.companion.data.Cup
import com.luxe.companion.data.machine.MachineFacts
import com.luxe.companion.ui.components.CoffeeScene
import com.luxe.companion.ui.components.Skins
import com.luxe.companion.ui.components.Spot
import com.luxe.companion.ui.components.glassOf
import com.luxe.companion.ui.components.sceneDrink
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.data.machine.Drink
import com.luxe.companion.ui.components.AppFrame
import com.luxe.companion.ui.components.Leaving
import com.luxe.companion.ui.components.LocalLeaving
import com.luxe.companion.ui.components.LocalPortrait
import com.luxe.companion.ui.screens.CupScreen
import com.luxe.companion.ui.screens.StartScreen
import com.luxe.companion.ui.theme.LuxeTheme
import org.robolectric.Shadows
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Every cup turned a quarter at a time, and how long a turning cup takes to paint. Only with -Pshots → app/build/shots/cups_turned.png. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [29])
class CupFlightShots {
    @Test fun turned() {
        val out = System.getProperty("luxe.shots")?.let(::File)
        assumeTrue(out != null)
        Skins.assets = ApplicationProvider.getApplicationContext<android.app.Application>().assets
        val cell = 170; val sheet = Bitmap.createBitmap(cell * 9, cell * 18, Bitmap.Config.ARGB_8888); val c = Canvas(sheet); c.drawColor(0xFF24282C.toInt())
        val spec = glassOf(MachineFacts.drink("espresso_double")!!)
        for ((j, cup) in Cup.entries.withIndex()) {
            val drink = sceneDrink(spec.copy(cup = cup), brown = false)
            val scene = CoffeeScene(170f, 170f, 1f, true, snow = false, spot = Spot(85f, 150f, 110f), drink = drink, bare = true, turns = true).apply { still() }
            var ns = 0L
            val warm = Canvas(Bitmap.createBitmap(cell, cell, Bitmap.Config.ARGB_8888)); repeat(80) { scene.spin = it * .1f; scene.draw(warm) }
            for (i in 0 until 8) {
                scene.spin = i * Math.PI.toFloat() / 4
                val t = System.nanoTime()
                c.save(); c.translate(i * cell.toFloat(), j * cell.toFloat()); scene.draw(c); c.restore()
                if (i > 1) ns += System.nanoTime() - t
            }
            println("${cup.key}: ${ns / 6 / 1000} µs a frame")
            val stands = CoffeeScene(170f, 170f, 1f, true, snow = false, spot = Spot(85f, 150f, 110f), drink = drink, bare = true).apply { still() }
            c.save(); c.translate(8 * cell.toFloat(), j * cell.toFloat()); stands.draw(c); c.restore()
        }
        out!!.mkdirs()
        File(out, "cups_turned.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}

/**
 * The whole way as a film, one picture every 40 ms: the hint, a tap on the cup, the drip mug taken from its shelf, used, and back under the
 * spouts. Only with -Pfilm → app/build/shots/film/{phone,dock}_<n>.jpg.
 */
abstract class CupTravel(private val portrait: Boolean) {
    @get:org.junit.Rule val rule = createAndroidComposeRule<ComponentActivity>()

    protected fun film(device: String) {
        val out = System.getProperty("luxe.film")?.let { File(it, "film") }
        assumeTrue(out != null)
        out!!.mkdirs(); out.listFiles()!!.filter { it.name.startsWith(device) }.forEach { it.delete() }
        val vm = LuxeViewModel(ApplicationProvider.getApplicationContext())
        com.luxe.companion.data.CupChoice.sync(emptyMap())
        var cup by mutableStateOf<Drink?>(null)
        rule.mainClock.autoAdvance = false
        rule.setContent {
            val leaving = remember { Leaving() }
            CompositionLocalProvider(LocalPortrait provides portrait, LocalLeaving provides leaving) {
                LuxeTheme(System.getProperty("luxe.light") == "1") {
                    AppFrame(false, true, if (portrait) PaddingValues(top = 28.dp) else PaddingValues(start = 32.dp), onBack = leaving.back, menu = null) {
                        cup.let { if (it == null) StartScreen(vm, {}, {}, {}, {}, {}, onCup = { d -> cup = d }) else CupScreen(vm, it, { cup = null }) }
                    }
                }
            }
        }
        var n = 0
        fun roll(ms: Int) = repeat(ms / 40) {
            rule.mainClock.advanceTimeBy(40); Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            val v = rule.activity.window.decorView; val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
            rule.runOnUiThread { v.draw(Canvas(b)) }
            File(out, "%s_%03d.jpg".format(device, n++)).outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 80, it) }
        }
        fun settle() = repeat(12) { Thread.sleep(40); Shadows.shadowOf(android.os.Looper.getMainLooper()).idle(); rule.mainClock.advanceTimeByFrame() }
        settle(); rule.mainClock.advanceTimeBy(1500); roll(200)
        rule.onNodeWithContentDescription("Change cup").performClick()
        repeat(40) { if (cup == null) settle() }
        println("opened at $n")
        roll(1200)
        println("taken at $n")
        rule.onNodeWithContentDescription("Drip").performClick(); Thread.sleep(300)
        roll(1900)
        println("used at $n")
        rule.onNodeWithText("Use this cup").performClick()
        roll(960); Thread.sleep(400); roll(600)
    }
}

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [29], qualifiers = "w393dp-h852dp-port-hdpi")
class CupTravelPhone : CupTravel(true) { @Test fun film() = film("phone") }

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [29], qualifiers = "w829dp-h393dp-land-hdpi")
class CupTravelDock : CupTravel(false) { @Test fun film() = film("dock") }
