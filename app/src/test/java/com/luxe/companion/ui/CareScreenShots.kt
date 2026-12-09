package com.luxe.companion.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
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
import com.luxe.companion.data.db.SettingEntity
import com.luxe.companion.ui.components.luxeBackground
import com.luxe.companion.ui.screens.CareKeys
import com.luxe.companion.ui.screens.CareScreen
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
import java.time.LocalDate

/**
 * Care with every card at its tallest (dates logged) and the app/update row, both themes.
 * Only with -Pshots: ./gradlew testDebugUnitTest -Pshots → app/build/shots/care_*.png.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [29], qualifiers = "w829dp-h393dp-land-xhdpi")
class CareScreenShots {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val out = System.getProperty("luxe.shots")?.let { File(it) }

    @Test fun care() {
        assumeTrue(out != null)
        out!!.mkdirs()
        val app = ApplicationProvider.getApplicationContext<Application>()
        val day = LocalDate.now().minusDays(12).toEpochDay().toString()
        runBlocking {
            LuxeDatabase.get(app).dao().putAll(
                listOf(
                    SettingEntity(CareKeys.FILTER, day),
                    SettingEntity(CareKeys.CLEAN, day),
                    SettingEntity(CareKeys.DESCALE, day),
                    SettingEntity(CareKeys.HD, "3"),
                ),
            )
        }
        val vm = LuxeViewModel(app)
        val light = androidx.compose.runtime.mutableStateOf(false)
        rule.mainClock.autoAdvance = false
        rule.setContent {
            LuxeTheme(light.value) {
                Box(Modifier.size(829.dp, 393.dp).luxeBackground(if (light.value) NordicLight else DarkSteel).padding(start = 82.dp, top = 16.dp, end = 20.dp, bottom = 16.dp)) {
                    CareScreen(vm)
                }
            }
        }
        for (l in listOf(false, true)) {
            light.value = l
            androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
            repeat(25) { Thread.sleep(60); rule.mainClock.advanceTimeByFrame() }
            rule.mainClock.advanceTimeBy(1500)
            val view = rule.activity.window.decorView
            val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            rule.runOnUiThread { view.draw(Canvas(bmp)) }
            File(out, "care_${if (l) "light" else "dark"}.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
