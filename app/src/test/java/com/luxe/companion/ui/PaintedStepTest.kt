package com.luxe.companion.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.test.core.app.ApplicationProvider
import com.luxe.companion.data.machine.MachineFacts
import com.luxe.companion.ui.components.PAINTED
import com.luxe.companion.ui.components.Painting
import com.luxe.companion.ui.components.Spots
import com.luxe.companion.ui.components.sceneDrink
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The guide's pictures: everything the web exports to painted.json can be drawn here, and any drink fits under the spouts. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [29])
class PaintedStepTest {
    private fun shades(b: Bitmap) = (0 until b.width step 7).flatMap { x -> (0 until b.height step 7).map { y -> b.getPixel(x, y) } }.toSet().size

    @Test
    fun everyPictureIsDrawn() {
        for ((art, beats) in PAINTED) for (beat in 0 until beats) for (dark in listOf(true, false)) for (upright in listOf(true, false)) {
            val p = Painting.load(ApplicationProvider.getApplicationContext(), "$art$beat", dark)
            val b = Bitmap.createBitmap(if (upright) 200 else 260, if (upright) 220 else 170, Bitmap.Config.ARGB_8888)
            val c = Canvas(b)
            p.drawStill(c, b.width.toFloat(), b.height.toFloat(), upright, 15, null)
            for (t in listOf(null, 0f, .7f, 2.5f)) p.drawMoving(c, b.width.toFloat(), b.height.toFloat(), upright, t)
            assertTrue("$art$beat", shades(b) > 60)
        }
    }

    @Test
    fun everyDrinkStandsUnderTheSpouts() {
        for (d in MachineFacts.DRINKS + com.luxe.companion.data.machine.CommunityAdvice.RECIPES) for ((portrait, w, h) in listOf(Triple(true, 360f, 398f), Triple(false, 829f, 339f))) {
            val s = Spots.shot(portrait)(w, h)
            assertTrue("${d.id} is taller than the screen", s.y - s.unit * sceneDrink(d).h - s.unit * .3f > 0)
        }
    }
}
