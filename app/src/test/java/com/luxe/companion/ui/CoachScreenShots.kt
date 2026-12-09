package com.luxe.companion.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.data.db.LuxeDatabase
import com.luxe.companion.data.db.PuckEntity
import com.luxe.companion.data.db.ShotEntity
import com.luxe.companion.ui.components.luxeBackground
import com.luxe.companion.ui.screens.CoachScreen
import com.luxe.companion.ui.theme.DarkSteel
import com.luxe.companion.ui.theme.LuxeTheme
import com.luxe.companion.ui.theme.NordicLight
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * The coach for a shot with an after-brew puck photo (channeled, sour → "sistema il puck"), both themes.
 * Only with -Pshots: ./gradlew testDebugUnitTest -Pshots → app/build/shots/coach_puck_*.png.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [29], qualifiers = "w829dp-h393dp-land-xhdpi")
class CoachScreenShots {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val out = System.getProperty("luxe.shots")?.let { File(it) }

    @Test fun puckInTheSummary() {
        assumeTrue(out != null)
        out!!.mkdirs()
        val app = ApplicationProvider.getApplicationContext<Application>()
        // A stand-in puck photo: a dark disc with a pale crack.
        val photo = File(app.filesDir, "puck_test.jpg")
        Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888).also { b ->
            val cv = Canvas(b)
            cv.drawColor(Color.rgb(60, 60, 62))
            cv.drawCircle(200f, 200f, 170f, Paint().apply { color = Color.rgb(74, 52, 38) })
            cv.drawLine(140f, 120f, 250f, 290f, Paint().apply { color = Color.rgb(150, 120, 90); strokeWidth = 8f })
            photo.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        }
        val dao = LuxeDatabase.get(app).dao()
        val id = runBlocking {
            val shotId = dao.insertShot(
                ShotEntity(
                    atMillis = System.currentTimeMillis(), drinkId = "espresso_single", beanId = null, grindUsed = 12, grindRec = 12,
                    strengthDots = 2, brewTemp = "M", seconds = 31.0, firstDripSeconds = 14.0, yieldMl = 27.5, taste = "sour", mainStartS = 10.4,
                ),
            )
            dao.insertPuck(
                PuckEntity(
                    atMillis = System.currentTimeMillis(), shotId = shotId, stage = "after", path = photo.path,
                    verdict = "Channeling evidente", checks = "!Crepa da ore 11 a ore 5\n+Puck compatto", source = "gemini", issue = "channeling",
                ),
            )
            shotId
        }
        val vm = LuxeViewModel(app)
        val light = androidx.compose.runtime.mutableStateOf(false)
        rule.mainClock.autoAdvance = false
        rule.setContent {
            LuxeTheme(light.value) {
                Box(Modifier.size(829.dp, 393.dp).luxeBackground(if (light.value) NordicLight else DarkSteel).padding(start = 82.dp, top = 16.dp, end = 20.dp, bottom = 16.dp)) {
                    CoachScreen(vm, id, {}, {})
                }
            }
        }
        for (l in listOf(false, true)) {
            light.value = l
            androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
            // Room answers on its own threads: let the flows land, then the advice animates in.
            repeat(25) { Thread.sleep(60); rule.mainClock.advanceTimeByFrame() }
            rule.mainClock.advanceTimeBy(1500)
            val view = rule.activity.window.decorView
            val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            rule.runOnUiThread { view.draw(Canvas(bmp)) }
            File(out, "coach_puck_${if (l) "light" else "dark"}.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
