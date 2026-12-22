package com.luxe.companion.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.luxe.companion.BrewSetup
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.GemState
import com.luxe.companion.gemini.Cause
import com.luxe.companion.gemini.Change
import com.luxe.companion.gemini.Lever
import com.luxe.companion.gemini.ShotReading
import com.luxe.companion.gemini.Tip
import com.luxe.companion.TimerPhase
import com.luxe.companion.data.db.BeanEntity
import com.luxe.companion.data.db.LuxeDatabase
import com.luxe.companion.data.db.PuckEntity
import com.luxe.companion.data.db.SettingEntity
import com.luxe.companion.data.db.ShotEntity
import com.luxe.companion.data.machine.BrewTemp
import com.luxe.companion.data.machine.MachineFacts
import com.luxe.companion.data.machine.Strength
import com.luxe.companion.ui.components.GuestRail
import com.luxe.companion.ui.components.NavRail
import com.luxe.companion.ui.components.Section
import com.luxe.companion.ui.components.luxeBackground
import com.luxe.companion.ui.screens.BeansScreen
import com.luxe.companion.ui.screens.BrewScreen
import com.luxe.companion.ui.screens.CareScreen
import com.luxe.companion.ui.screens.CoachScreen
import com.luxe.companion.ui.screens.LogScreen
import com.luxe.companion.ui.screens.MainScreen
import com.luxe.companion.ui.screens.MyDrinkScreen
import com.luxe.companion.ui.screens.MyPage
import com.luxe.companion.ui.screens.PuckScreen
import com.luxe.companion.ui.screens.RecipeScreen
import com.luxe.companion.ui.screens.SetupScreen
import com.luxe.companion.ui.screens.ShelfScreen
import com.luxe.companion.ui.screens.TimerScreen
import com.luxe.companion.ui.theme.DarkSteel
import com.luxe.companion.ui.theme.LuxeTheme
import com.luxe.companion.ui.theme.NordicLight
import kotlinx.coroutines.runBlocking
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import com.luxe.companion.ui.components.LocalScale
import com.luxe.companion.ui.components.ScaleOpen
import com.luxe.companion.ui.components.ScaleUi
import com.luxe.companion.ui.theme.LocalAppLocale
import com.luxe.companion.ui.theme.LocalMicGranted

/** The two scale proposals on the app's real screens, in Italian (2026-12-22): app/build/shots/scale_<name>_<theme>.png. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [29], qualifiers = "it-rIT-w829dp-h393dp-land-xhdpi")
class ScaleProposalShots {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val out = System.getProperty("luxe.shots")?.let { File(it) }

    @Test fun proposals() {
        assumeTrue(out != null)
        out!!.mkdirs()
        val app = ApplicationProvider.getApplicationContext<Application>()
        val dao = LuxeDatabase.get(app).dao()
        val now = System.currentTimeMillis()
        runBlocking {
            val bean = dao.insertBean(BeanEntity(name = "Doi Inthanon", roastEpochDay = LocalDate.now().minusDays(21).toEpochDay(), active = true))
            repeat(5) { i ->
                dao.insertShot(ShotEntity(atMillis = now - (6 - i) * 43_200_000L, drinkId = "espresso_single", beanId = bean, grindUsed = 13, grindRec = 12,
                    strengthDots = 2, brewTemp = "M", seconds = 30.0 + i, firstDripSeconds = 13.5, yieldMl = 34.0, taste = "balanced", mainStartS = 10.4))
            }
            dao.put(SettingEntity("grind.mine.$bean.espresso_single", "13"))
            dao.put(SettingEntity("grind.rec.$bean.espresso_single", "12"))
        }
        val vm = LuxeViewModel(app)
        val single = MachineFacts.drink("espresso_single")!!
        fun set(name: String, v: Any?, type: Class<*>) =
            LuxeViewModel::class.java.getDeclaredMethod(name, type).apply { isAccessible = true }.invoke(vm, v)
        fun shot(done: Boolean) {
            vm.startTimerFor(BrewSetup(single, 13, 12, Strength.TWO, BrewTemp.M))
            set("setPhase", if (done) TimerPhase.DONE else TimerPhase.RUNNING, TimerPhase::class.java)
            set("setElapsedS", if (done) 33.1 else 25.6, Double::class.javaPrimitiveType!!)
            set("setFirstDripS", 12.8, java.lang.Double::class.java)
            set("setMainStartS", 10.4, java.lang.Double::class.java)
            if (done) { set("setYieldMl", 34.2, Double::class.javaPrimitiveType!!) }
        }
        fun ui(name: String): ScaleUi? {
            val b = name.startsWith("b_")
            return when (name.substring(2)) {
                "grind", "open" -> ScaleUi(b, if (name == "b_open") "Caffè" else "Dose", 8.9, 9.0)
                "run" -> ScaleUi(b, "In tazza", 21.4, 34.0, note = "1,4 g/s\nDi solito 34 g")
                "done" -> ScaleUi(b, "In tazza", 34.2, 34.0, note = "Da 8,9 g di caffè, 1:3,8\nCome al solito")
                "pour" -> ScaleUi(b, "Latte", 32.0, 50.0, "ml")
                else -> null
            }
        }
        var screen by mutableStateOf("n_grind")
        var light by mutableStateOf(false)
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(
                LocalMicGranted provides true, LocalAppLocale provides java.util.Locale.ITALY,
                LocalScale provides if (screen.startsWith("n_")) null else ui(screen),
            ) {
                LuxeTheme(light) {
                    Box(Modifier.size(829.dp, 393.dp).luxeBackground(if (light) NordicLight else DarkSteel)) {
                        Row {
                            NavRail(Section.DRINKS, emptyMap()) {}
                            Box(Modifier.weight(1f).fillMaxHeight().padding(start = 10.dp, top = 16.dp, end = 20.dp, bottom = 16.dp)) {
                                key(screen) {
                                    when (screen.substring(2)) {
                                        "grind", "open" -> BrewScreen(vm, single, {}, {}, startStep = 2)
                                        "run", "done" -> vm.setup?.let { TimerScreen(vm, it, {}, {}) }
                                        "pour" -> RecipeScreen(vm, MachineFacts.drink("cr_cortado")!!, {}, {}, startStep = 4)
                                    }
                                }
                            }
                        }
                        if (screen == "b_open") ScaleOpen(ui(screen)!!)
                    }
                }
            }
        }
        for (l in listOf(false, true)) {
            light = l
            for (s in listOf("n_grind", "n_run", "n_done", "n_pour", "a_grind", "a_run", "a_done", "a_pour", "b_grind", "b_run", "b_done", "b_pour", "b_open")) {
                if (s.endsWith("run") || s.endsWith("done")) rule.runOnUiThread { shot(s.endsWith("done")) }
                screen = s
                androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
                repeat(25) { Thread.sleep(40); rule.mainClock.advanceTimeByFrame() }
                rule.mainClock.advanceTimeBy(2500)
                val view = rule.activity.window.decorView
                val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
                rule.runOnUiThread { view.draw(Canvas(bmp)) }
                File(out, "scale_${s}_${if (light) "light" else "dark"}.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
    }
}
